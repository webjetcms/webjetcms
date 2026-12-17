package sk.iway.iwcm.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext;
import org.thymeleaf.templateresolver.FileTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.admin.layout.LayoutBean;
import sk.iway.iwcm.admin.layout.LayoutService;
import sk.iway.iwcm.admin.layout.MenuService;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.system.stripes.CSRF;
import sk.iway.iwcm.users.devices.AdminLoginLocation;
import sk.iway.iwcm.users.UsersDB;

class AdminPageFragmentsTest {
    private static final String APP = "/apps/tooltip/admin/";
    private static final String APP_VIEW = "admin/v9/dist/views/apps/default";
    private static final String AUDIT = "/admin/v9/apps/audit-search/";
    private static final String AUDIT_VIEW = "admin/v9/dist/views/apps/audit-search";

    /** Exercises both canonical handlers, including their common permission and redirect handling. */
    @Test
    void negotiatesOnlyListedAndAuthorizedPages() throws Exception {
        try (var files = mockStatic(FileTools.class);
             var constants = mockStatic(Constants.class);
             var permissions = mockStatic(MenuService.class);
             var users = mockStatic(UsersDB.class);
             var events = mockStatic(WebjetEventPublisher.class);
             var layouts = mockConstruction(LayoutService.class)) {
            files.when(() -> FileTools.readFileContent("/admin/v9/dist/fragment-routes.txt", "UTF-8"))
                    .thenReturn(APP + "\n" + AUDIT);
            files.when(() -> FileTools.isFile("/apps/tooltip/admin/index.html")).thenReturn(true);
            files.when(() -> FileTools.isFile("/apps/tooltip/admin/tooltip.js")).thenReturn(true);
            files.when(() -> FileTools.isFile("/" + AUDIT_VIEW + ".html")).thenReturn(true);
            files.when(() -> FileTools.isFile("/apps/customer/admin/index.html")).thenReturn(true);
            constants.when(() -> Constants.getArray("adminFragmentRoutes")).thenReturn(new String[0]);
            Identity editor = mock(Identity.class);
            users.when(() -> UsersDB.getCurrentUser(any(HttpServletRequest.class))).thenReturn(editor);
            permissions.when(() -> MenuService.getPerms(APP)).thenReturn("cmp_tooltip");

            var mvc = MockMvcBuilders.standaloneSetup(new ThymeleafAdminController()).build();
            mvc.perform(get(APP))
                    .andExpect(view().name(APP_VIEW))
                    .andExpect(header().string("Vary", AdminPageFragments.HEADER))
                    .andExpect(header().doesNotExist(AdminPageFragments.HEADER))
                    .andExpect(model().attribute("adminFragmentRoutes", Set.of(APP, AUDIT)));
            mvc.perform(get(AUDIT).header(AdminPageFragments.HEADER, "main"))
                    .andExpect(view().name(AdminPageFragments.VIEW))
                    .andExpect(model().attribute("adminFragmentView", AUDIT_VIEW));
            mvc.perform(get(APP).header(AdminPageFragments.HEADER, "main"))
                    .andExpect(header().string(AdminPageFragments.HEADER, "main"))
                    .andExpect(model().attribute("appIncludePath", "apps/tooltip/admin/index.html"))
                    .andExpect(model().attribute("appIncludePathJs", "/apps/tooltip/admin/tooltip.js"))
                    .andExpect(model().attribute("adminFragmentView", APP_VIEW));
            mvc.perform(get("/apps/customer/admin/").header(AdminPageFragments.HEADER, "main"))
                    .andExpect(view().name(APP_VIEW))
                    .andExpect(header().doesNotExist(AdminPageFragments.HEADER));
            mvc.perform(get("/apps/customer/admin/missing/").header(AdminPageFragments.HEADER, "main"))
                    .andExpect(status().isNotFound())
                    .andExpect(header().doesNotExist(AdminPageFragments.HEADER));

            when(editor.isDisabledItem("cmp_tooltip")).thenReturn(true);
            for (String page : Set.of(APP, APP + "index/", APP + "index.html")) {
                mvc.perform(get(page).header(AdminPageFragments.HEADER, "main"))
                        .andExpect(redirectedUrl("/admin/403.jsp"))
                        .andExpect(header().doesNotExist(AdminPageFragments.HEADER));
            }
        }
    }

    /** Renders the compiled product templates when the admin frontend has been built in this checkout. */
    @Test
    void rendersJustTheSelectedContentAndItsAssets() {
        String webapp = "src/main/webapp/";
        Assumptions.assumeTrue(Files.isRegularFile(Path.of(webapp + AdminPageFragments.VIEW + ".html")),
                "Requires compiled admin Pug templates");
        try (StaticApplicationContext spring = new StaticApplicationContext();
             var layoutConstants = mockStatic(LayoutBean.class)) {
            spring.refresh();
            var request = new MockHttpServletRequest();
            var web = JakartaServletWebApplication.buildApplication(request.getServletContext());
            var context = new WebContext(web.buildExchange(request, new MockHttpServletResponse()), Locale.ENGLISH);
            context.setVariable(ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME,
                    new ThymeleafEvaluationContext(spring, null));
            var layout = mock(LayoutBean.class, RETURNS_DEEP_STUBS);
            when(layout.getMenu()).thenReturn(List.of());
            when(layout.getHeader().getCurrentDomain()).thenReturn("example.test");
            when(layout.getLngWebjet()).thenReturn("sk");
            context.setVariable("layout", layout);
            context.setVariable("layoutService", mock(LayoutService.class));
            context.setVariable("adminFragmentRequest", true);
            context.setVariable("adminFragmentSupported", true);
            var resolver = new FileTemplateResolver();
            resolver.setPrefix(webapp);
            resolver.setSuffix(".html");
            var engine = new SpringTemplateEngine();
            engine.setTemplateResolver(resolver);
            engine.setTemplateEngineMessageSource(spring);

            context.setVariable("adminFragmentView", APP_VIEW);
            context.setVariable("appIncludePath", "apps/tooltip/admin/index.html");
            context.setVariable("appIncludePathJs", "/apps/example/admin/example.js");
            String html = engine.process(AdminPageFragments.VIEW, context);
            var document = Jsoup.parseBodyFragment(html);
            assertEquals(1, document.body().childrenSize());
            var main = document.body().child(0);
            assertEquals("main", main.tagName());
            assertEquals("example.test", main.attr("data-wj-domain"));
            assertEquals("sk", main.attr("data-wj-language"));
            assertNotNull(document.selectFirst("main#main-content[data-wj-fragment=main] #tooltipDataTable"));
            assertNotNull(document.selectFirst("script[data-wj-app-module]"));
            assertFalse(html.contains("<head"));
            assertTrue(document.select("script[src], .ly-header, .ly-sidebar").isEmpty());
            assertMainMatchesFullPage(engine, context, main);

            context.setVariable("adminFragmentView", "admin/v9/dist/views/apps/gallery");
            context.removeVariable("appIncludePathJs");
            var gallery = Jsoup.parseBodyFragment(engine.process(AdminPageFragments.VIEW, context));
            assertEquals(1, gallery.select("script[data-wj-page-script=gallery][src]").size());
            assertTrue(gallery.select("script[src*=/dist/js/]:not([data-wj-page-script])").isEmpty());
            assertMainMatchesFullPage(engine, context, gallery.expectFirst("main#main-content"));

            when(layout.getCustomAdminJavascript()).thenReturn("/components/example/admin/script.js");
            context.setVariable("adminFragmentRequest", false);
            var customized = Jsoup.parse(engine.process(APP_VIEW, context));
            assertNotNull(customized.selectFirst("head script[src='/components/example/admin/script.js']"));
            assertFalse(customized.expectFirst("main#main-content").hasAttr("data-wj-fragment"));
        }
    }

    /** Page bundles live in the document head on full loads and travel with the main element on fragment loads. */
    private static void assertMainMatchesFullPage(SpringTemplateEngine engine, WebContext context, Element fragmentMain) {
        String view = (String) context.getVariable("adminFragmentView");
        context.setVariable("adminFragmentRequest", false);
        var document = Jsoup.parse(engine.process(view, context));
        context.setVariable("adminFragmentRequest", true);
        assertNotNull(document.selectFirst(".ly-header"));
        assertNotNull(document.selectFirst(".ly-sidebar"));
        var content = fragmentMain.clone();
        content.select("script[data-wj-page-script], script[data-wj-app-module]").remove();
        assertEquals(document.expectFirst("main#main-content").outerHtml(), content.outerHtml(), view);
    }

    /** Fragment loads reuse the document's identity and leave one-time session tasks to the next full load. */
    @Test
    void fragmentLayoutBuildsOnlyThePageContext() {
        var request = new MockHttpServletRequest();
        Identity editor = mock(Identity.class);
        when(editor.isAdmin()).thenReturn(true);
        try (var users = mockStatic(UsersDB.class);
             var prop = mockStatic(Prop.class);
             var domains = mockStatic(CloudToolsForCore.class);
             var installation = mockStatic(InitServlet.class);
             var csrf = mockStatic(CSRF.class);
             var loginLocation = mockStatic(AdminLoginLocation.class)) {
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(editor);
            prop.when(() -> Prop.getLngForJavascript(request)).thenReturn("cs");
            domains.when(CloudToolsForCore::getDomainName).thenReturn("example.test");
            installation.when(InitServlet::isTypeCloud).thenReturn(true);

            var layout = new LayoutService(request, true).getLayoutBean();
            assertEquals(editor, layout.getUser());
            assertEquals("cz", layout.getLngWebjet());
            assertEquals("example.test", layout.getHeader().getCurrentDomain());
            assertNull(layout.getMenu());
            assertNull(layout.getSystemInfo());
            assertNull(layout.getHeader().getDomains());
            csrf.verifyNoInteractions();
            loginLocation.verifyNoInteractions();
        }
    }

    /** Customer opt-in is limited to the application's page namespace and includes its index aliases. */
    @Test
    void customerPagesUseExactRoutes() {
        var fragments = new AdminPageFragments(AUDIT);
        var routes = fragments.routes(new String[]{"/apps/contact/admin/", "/admin/logoff.do", "/apps/contact/admin/*"});
        assertEquals(Set.of(AUDIT, "/apps/contact/admin/", "/apps/contact/admin/index/", "/apps/contact/admin/index.html"), routes);
    }
}
