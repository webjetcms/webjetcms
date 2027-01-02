package sk.iway.iwcm.editor.appstore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.editor.appstore.AppManager.Category;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;

/** Tests how the app picker selects categories, featured apps and previews for the current domain. */
class AppStoreCategoryTest {

    private static final String PREFIX = "components.appstore.category.";

    private static List<AppBean> apps(String... itemKeys) {
        return Arrays.stream(itemKeys).map(itemKey -> {
            AppBean app = new AppBean("sk");
            app.setItemKey(itemKey);
            return app;
        }).toList();
    }

    private static Category category(String id, Set<String> members, String... featured) {
        return new Category(id, "apps", Integer.MAX_VALUE, members, List.of(featured));
    }

    /** Categories may overlap, but each features only its first two distinct visible choices in configured order. */
    @Test
    void sortsOverlappingCategoriesAndFeaturesOnlyVisibleMembersInConfiguredOrder() {
        var visible = apps("gallery", "video", "calendar", "calendar", "map", "");
        visible.get(0).setNameKey("gallery.title");
        visible.get(3).setVariant("news");
        var definitions = Map.of(
            PREFIX + "media.apps", " gallery, video, gallery, calendar:news, hidden, ",
            PREFIX + "media.featured", "hidden, map, video, video, calendar:news, gallery",
            PREFIX + "media.icon", "camera", PREFIX + "media.order", "10",
            PREFIX + "events.apps", "calendar,gallery", PREFIX + "events.order", "20",
            PREFIX + "events.featured", "gallery", PREFIX + "old.apps", "gallery.title",
            PREFIX + "other.featured", "gallery, ,map"
        );
        assertEquals(List.of(
            new Category("media", "camera", 10, Set.of("gallery", "video", "calendar:news"), List.of("video", "calendar:news")),
            new Category("events", "apps", 20, Set.of("calendar", "gallery"), List.of("gallery")),
            category("other", Set.of("map", ""), "map")
        ), AppManager.resolveCategories(definitions, visible));
        assertTrue(AppManager.resolveCategories(definitions, List.of()).isEmpty());
    }

    /** Changing or disabling a category moves unassigned apps to Other, even with invalid or reserved settings. */
    @Test
    void updatesMembershipAndIgnoresInvalidOrReservedSettings() {
        var visible = apps("first", "second");
        var definitions = new HashMap<>(Map.of(
            PREFIX + "discover.apps", "first", PREFIX + "all.apps", "first", PREFIX + "other.apps", "first",
            PREFIX + "unknown.label", "first", "unrelated.portfolio.apps", "first", PREFIX + "bad id.apps", "first",
            PREFIX + "custom.icon", "extra classes", PREFIX + "custom.order", "unsorted",
            PREFIX + "custom.featured", "-", PREFIX + "another.apps", "first"
        ));
        var another = category("another", Set.of("first"));
        definitions.put(PREFIX + "custom.apps", "first");
        assertEquals(List.of(another, category("custom", Set.of("first")), category("other", Set.of("second"))),
            AppManager.resolveCategories(definitions, visible));
        definitions.put(PREFIX + "custom.apps", "second");
        assertEquals(List.of(another, category("custom", Set.of("second"))), AppManager.resolveCategories(definitions, visible));
        for (String disabled : List.of("", "-")) {
            definitions.put(PREFIX + "custom.apps", disabled);
            assertEquals(List.of(another, category("other", Set.of("second"))), AppManager.resolveCategories(definitions, visible));
        }
    }

    /** A shared module key still grants category membership but cannot identify a unique featured app. */
    @Test
    void duplicateModuleKeysKeepMembershipButCannotBeFeatured() {
        var visible = apps("legacy", "legacy", "gallery", "video");
        visible.get(0).setComponentClickAction("editor_a");
        visible.get(1).setComponentClickAction("editor_b");
        String keys = "legacy,gallery,video";
        for (String id : List.of("media", "other")) {
            var definitions = Map.of(PREFIX + id + ".apps", keys, PREFIX + id + ".featured", keys);
            var expected = List.of(category(id, Set.of("legacy", "gallery", "video"), "gallery", "video"));
            assertEquals(expected, AppManager.resolveCategories(definitions, visible));
            assertEquals(expected, AppManager.resolveCategories(definitions,
                List.of(visible.get(1), visible.get(0), visible.get(2), visible.get(3))));
        }
    }

    /** Domain overrides can inherit membership from another language without leaking into a different domain. */
    @Test
    void appliesOnlyTheCurrentDomainsCategoryOverridesAcrossLanguages() {
        var sk = mock(Prop.class);
        var en = mock(Prop.class);
        String shop = "shop-" + PREFIX;
        String domain = "example.org-" + PREFIX;
        when(sk.getTextStartingWith(shop)).thenReturn(Map.of(shop + "media.apps", "gallery,video", shop + "media.featured", "gallery"));
        when(en.getTextStartingWith(shop)).thenReturn(Map.of(shop + "media.featured", "video"));
        when(en.getTextStartingWith(domain)).thenReturn(Map.of(domain + "events.apps", "calendar"));
        when(en.getTextStartingWith(PREFIX)).thenReturn(Map.of(PREFIX + "media.apps", "gallery", PREFIX + "media.featured", "gallery"));
        var apps = apps("gallery", "video", "calendar");
        var request = new RequestBean();
        try (var config = mockStatic(Constants.class);
             var requests = mockStatic(SetCharacterEncodingFilter.class);
             var domains = mockStatic(MultiDomainFilter.class);
             var props = mockStatic(Prop.class)) {
            config.when(Constants::isConstantsAliasSearch).thenReturn(true);
            config.when(() -> Constants.getString("defaultLanguage")).thenReturn("en");
            requests.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(request);
            domains.when(() -> MultiDomainFilter.getDomainAlias("shop.example.org")).thenReturn("shop");
            props.when(() -> Prop.getInstance("sk")).thenReturn(sk);
            props.when(() -> Prop.getInstance("en")).thenReturn(en);

            request.setDomain("shop.example.org");
            assertEquals(List.of(category("media", Set.of("gallery", "video"), "video"), category("other", Set.of("calendar"))),
                AppManager.getCategories(apps));
            request.setDomain("example.org");
            var media = category("media", Set.of("gallery"), "gallery");
            assertEquals(List.of(category("events", Set.of("calendar")), media, category("other", Set.of("video"))),
                AppManager.getCategories(apps));
            config.when(Constants::isConstantsAliasSearch).thenReturn(false);
            assertEquals(List.of(media, category("other", Set.of("video", "calendar"))), AppManager.getCategories(apps));
        }
    }

    /** A configured domain list accepts case differences and rejects partial or missing hostnames. */
    @Test
    void matchesWholeDomainsBeforeIncludingAppsInThePicker() {
        AppBean app = new AppBean("sk");
        assertTrue(app.isAllowedForDomain("example.org"));
        app.setDomainName("catalog.example.com, Shop.Example.org");
        assertTrue(app.isAllowedForDomain("catalog.example.com"));
        assertTrue(app.isAllowedForDomain("shop.example.org"));
        assertFalse(app.isAllowedForDomain("example.org"));
        assertFalse(app.isAllowedForDomain("shop.example"));
        assertFalse(app.isAllowedForDomain(null));
        assertFalse(app.isAllowedForDomain(""));
    }

    /** The picker receives an empty gallery when the app has no artwork. */
    @Test
    void appWithoutArtworkHasNoPreview() {
        assertTrue(new AppBean("sk").getGalleryImages().isEmpty());
    }

    /** Reopening a JSP editor uses its own guide, even for an explicit editor URL with parameters. */
    @Test
    void matchesHelpToTheRegisteredEditorPath() {
        var request = new MockHttpServletRequest();
        var visible = apps("cmp_basket", "cmp_custom");
        AppBean basket = visible.get(0);
        basket.setComponentClickAction("basket");
        basket.setHelpLink("/redactor/apps/basket/README");
        AppBean custom = visible.get(1);
        custom.setComponentClickAction("/components/shop/editor.jsp?type=list");
        custom.setHelpLink("/redactor/apps/eshop/invoice/README");
        assertEquals("/components/basket/editor_component.jsp?docId=57", basket.getEditorUrl("?docId=57"));
        assertEquals(custom.getComponentClickAction(), custom.getEditorUrl("?docId=57"));

        try (var manager = mockStatic(AppManager.class)) {
            manager.when(() -> AppManager.getAppsList(request)).thenReturn(visible);
            manager.when(() -> AppManager.getJspEditorHelpLink(request)).thenCallRealMethod();
            request.setAttribute("path_filter_orig_path", "/components/basket/editor_component.jsp");
            assertEquals(basket.getHelpLink(), AppManager.getJspEditorHelpLink(request));
            request.setAttribute("path_filter_orig_path", "/components/shop/editor.jsp");
            assertEquals(custom.getHelpLink(), AppManager.getJspEditorHelpLink(request));
            request.setAttribute("path_filter_orig_path", "/components/shop/editor.jspx");
            assertEquals("", AppManager.getJspEditorHelpLink(request));
        }
    }
}
