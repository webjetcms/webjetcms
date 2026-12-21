package sk.iway.iwcm.stat.heat_map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesGroupBean;
import sk.iway.iwcm.doc.TemplatesGroupDB;
import sk.iway.iwcm.stat.BrowserDetector;
import sk.iway.iwcm.stat.StatisticsMode;

/** Exercises the untrusted cookie boundary independently of the destination page. */
class HeatMapTrackingServiceTest {
    private static final String ID = "0123456789abcdef0123456789abcdef";
    private static final String NAME = HeatMapTrackingService.COOKIE_PREFIX + ID;
    private static final long NOW = 1789387200L;

    /** New cookies retain the source viewport and reject impossible normalized coordinates. */
    @Test
    void acceptsContainerCoordinatesAlongsidePendingV1Cookies() {
        HeatMapEvent event = HeatMapTrackingService.parseCookie(NAME, "v2.123.1369." + NOW + ".487.350.1140", NOW);
        assertNotNull(event);
        assertEquals(1369, event.viewportWidth());
        assertEquals(487, event.x());
        assertEquals(350, event.y());
        assertNotNull(HeatMapTrackingService.parseCookie(NAME, "v2.123.390." + NOW + ".42.350.0", NOW));
        assertNotNull(HeatMapTrackingService.parseCookie(NAME, "v1.123.1369." + NOW + ".602.350", NOW));
        assertNull(HeatMapTrackingService.parseCookie(NAME, "v2.123.390." + NOW + ".42.350.1140", NOW));
        assertNull(HeatMapTrackingService.parseCookie(NAME, "v2.123.1369." + NOW + ".1141.350.1140", NOW));
    }

    /** Invalid identifiers, coordinates, widths, timestamps, versions and oversized values are rejected. */
    @Test
    void validatesEveryCookieFieldAndAge() {
        assertEquals(new HeatMapEvent(ID, 123, 390, NOW, 42, 2500),
                HeatMapTrackingService.parseCookie(NAME, "v1.123.390." + NOW + ".42.2500", NOW));
        for (String value : new String[] { "v2.123.390." + NOW + ".42.2500", "v1.0.390." + NOW + ".42.2500",
                "v1.123.0." + NOW + ".42.2500", "v1.123.16385." + NOW + ".42.2500",
                "v1.123.390." + NOW + ".-1.2500", "v1.123.390." + NOW + ".1.1000001",
                "v1.2147483648.390." + NOW + ".1.1", "v1.123.390." + NOW + ".2147483648.1",
                "v1.123.390." + (NOW - 86401) + ".1.1", "v1.123.390." + (NOW + 301) + ".1.1",
                "v1.123.390." + NOW + ".1.1.extra", "x".repeat(129) }) {
            assertNull(HeatMapTrackingService.parseCookie(NAME, value, NOW), value);
        }
        assertNull(HeatMapTrackingService.parseCookie(NAME.toUpperCase(), "v1.123.390." + NOW + ".1.1", NOW));
        assertNull(HeatMapTrackingService.parseCookie(HeatMapTrackingService.COOKIE_PREFIX + "invalid-id", "v1.123.390." + NOW + ".1.1", NOW));
        assertNull(HeatMapTrackingService.parseCookie(null, "v1.123.390." + NOW + ".1.1", NOW));
        assertNull(HeatMapTrackingService.parseCookie(NAME, null, NOW));
    }

    /** Automatic processing cannot insert a second copy after a legacy JSP has emitted the tracker. */
    @Test
    void injectsOnceInCompleteHtmlOnly() {
        String script = "<script id=\"wj-heatmap-tracker\" src=\"/tracker.js\"></script>";
        String html = "<!doctype html><html><head><title>İstanbul</title></head><body>Page</BODY></html>";
        String result = HeatMapTrackingService.insertBeforeBodyEnd(html, script);
        assertEquals(html.replace("</BODY>", script + "</BODY>"), result);
        assertEquals(result, HeatMapTrackingService.insertBeforeBodyEnd(result, script));
        assertEquals("fragment", HeatMapTrackingService.insertBeforeBodyEnd("fragment", script));
    }

    /** Unrelated cookies and previews cause no database or configuration lookup. */
    @Test
    void ignoresRequestsWithoutEventsAndPreviews() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/public.html");
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.setCookies(new Cookie("ordinary", "value"));
        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<HeatMapStorage> storage = mockStatic(HeatMapStorage.class)) {
            HeatMapTrackingService.receiveCookies(request, response);
            request.setCookies(new Cookie(NAME, "v1.123.390." + NOW + ".1.1"));
            request.setAttribute(HeatMapTrackingService.PREVIEW_ATTRIBUTE, true);
            HeatMapTrackingService.receiveCookies(request, response);
            constants.verifyNoInteractions();
            storage.verifyNoInteractions();
            assertEquals(0, response.getCookies().length);
        }
    }

    /** Consent withdrawal discards only received event cookies and never reaches storage. */
    @Test
    void clearsReceivedEventsAfterConsentWithdrawal() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/destination.html");
        request.setCookies(new Cookie(NAME, "v1.123.390." + NOW + ".1.1"), new Cookie("ordinary", "value"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<HeatMapStorage> storage = mockStatic(HeatMapStorage.class)) {
            constants.when(() -> Constants.getString("gdprCookieName")).thenReturn("consent");
            HeatMapTrackingService.receiveCookies(request, response);
            storage.verifyNoInteractions();
            assertEquals(1, response.getCookies().length);
            Cookie cleared = response.getCookies()[0];
            assertEquals(NAME, cleared.getName());
            assertEquals(0, cleared.getMaxAge());
            assertEquals("/", cleared.getPath());
            assertEquals("Lax", cleared.getAttribute("SameSite"));
            assertNull(cleared.getDomain());
        }
    }

    /** Source-page policy decides collection even when the destination is untracked; foreign domains are rejected. */
    @Test
    void validatesSourceAndHostThenConsumesRequestOnlyOnce() {
        long now = System.currentTimeMillis() / 1000;
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/apps/public/untracked.html");
        request.setServerName("public.example");
        request.setCookies(new Cookie(NAME, "v1.123.390." + now + ".42.2500"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        DocDetails document = mock(DocDetails.class);
        when(document.getGroupId()).thenReturn(5);
        when(document.isAvailable()).thenReturn(true);
        DocDB docs = mock(DocDB.class);
        when(docs.getBasicDocDetails(123, false)).thenReturn(document);
        GroupDetails group = mock(GroupDetails.class);
        when(group.getDomainName()).thenReturn("PUBLIC.EXAMPLE");
        GroupsDB groups = mock(GroupsDB.class);
        when(groups.getGroup(5)).thenReturn(group);
        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<BrowserDetector> browsers = mockStatic(BrowserDetector.class);
                MockedStatic<DocDB> docLookup = mockStatic(DocDB.class);
                MockedStatic<GroupsDB> groupLookup = mockStatic(GroupsDB.class);
                MockedStatic<StatisticsMode> modes = mockStatic(StatisticsMode.class);
                MockedStatic<HeatMapStorage> storage = mockStatic(HeatMapStorage.class)) {
            constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
            constants.when(() -> Constants.getBoolean("gdprAllowAllCookies")).thenReturn(true);
            constants.when(() -> Constants.getBoolean("statEnableClickTracking")).thenReturn(true);
            browsers.when(() -> BrowserDetector.isStatIpAllowedFast(request)).thenReturn(true);
            docLookup.when(DocDB::getInstance).thenReturn(docs);
            groupLookup.when(GroupsDB::getInstance).thenReturn(groups);
            modes.when(() -> StatisticsMode.forDocument(document)).thenReturn(StatisticsMode.HEATMAP);
            HeatMapTrackingService.receiveCookies(request, response);
            HeatMapTrackingService.receiveCookies(request, response);
            storage.verify(() -> HeatMapStorage.record(new HeatMapEvent(ID, 123, 390, now, 42, 2500), "PUBLIC.EXAMPLE"));
            assertEquals(1, response.getCookies().length);
            MockHttpServletRequest other = new MockHttpServletRequest("GET", "/untracked.html");
            other.setServerName("other.example");
            other.setCookies(request.getCookies());
            browsers.when(() -> BrowserDetector.isStatIpAllowedFast(other)).thenReturn(true);
            HeatMapTrackingService.receiveCookies(other, new MockHttpServletResponse());
            storage.verifyNoMoreInteractions();

            MockHttpServletRequest excluded = new MockHttpServletRequest("GET", "/untracked.html");
            excluded.setServerName("public.example");
            excluded.setCookies(request.getCookies());
            MockHttpServletResponse excludedResponse = new MockHttpServletResponse();
            HeatMapTrackingService.receiveCookies(excluded, excludedResponse);
            storage.verifyNoMoreInteractions();
            assertEquals(1, excludedResponse.getCookies().length, "Excluded IP events are discarded");

            storage.clearInvocations();
            MockHttpServletRequest overflow = new MockHttpServletRequest("GET", "/public.html");
            overflow.setServerName("public.example");
            Cookie[] queue = new Cookie[18];
            for (int index = 0; index < queue.length; index++) {
                queue[index] = new Cookie(HeatMapTrackingService.COOKIE_PREFIX + String.format("%032x", index),
                        "v1.123.390." + (now - 18 + index) + ".42.2500");
            }
            overflow.setCookies(queue);
            browsers.when(() -> BrowserDetector.isStatIpAllowedFast(overflow)).thenReturn(true);
            MockHttpServletResponse overflowResponse = new MockHttpServletResponse();
            HeatMapTrackingService.receiveCookies(overflow, overflowResponse);
            storage.verify(() -> HeatMapStorage.record(any(HeatMapEvent.class), eq("PUBLIC.EXAMPLE")), times(16));
            storage.verify(() -> HeatMapStorage.record(new HeatMapEvent(String.format("%032x", 0), 123, 390,
                    now - 18, 42, 2500), "PUBLIC.EXAMPLE"), never());
            storage.verify(() -> HeatMapStorage.record(new HeatMapEvent(String.format("%032x", 17), 123, 390,
                    now - 1, 42, 2500), "PUBLIC.EXAMPLE"));
            assertEquals(18, overflowResponse.getCookies().length, "Only received cookie names are expired");

            storage.clearInvocations();
            when(group.getDomainName()).thenReturn("");
            for (boolean multidomainEnabled : new boolean[] { true, false }) {
                constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(multidomainEnabled);
                MockHttpServletRequest unscoped = new MockHttpServletRequest("GET", "/destination.html");
                unscoped.setServerName("public.example");
                unscoped.setCookies(request.getCookies());
                browsers.when(() -> BrowserDetector.isStatIpAllowedFast(unscoped)).thenReturn(true);
                HeatMapTrackingService.receiveCookies(unscoped, new MockHttpServletResponse());
                storage.verify(() -> HeatMapStorage.record(new HeatMapEvent(ID, 123, 390, now, 42, 2500), ""),
                        times(multidomainEnabled ? 0 : 1));
            }
            storage.verifyNoMoreInteractions();
        }
    }

    /** Bootstrap stays cache-safe across IPs and is suppressed for remaps, previews and disabled pages. */
    @Test
    void keepsBootstrapCacheSafeAndSuppressesItInPreview() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/page.html");
        request.setAttribute("doc_id", 123);
        BrowserDetector browser = mock(BrowserDetector.class);
        try (MockedStatic<BrowserDetector> browsers = mockStatic(BrowserDetector.class);
                MockedStatic<StatisticsMode> modes = mockStatic(StatisticsMode.class);
                MockedStatic<Constants> constants = mockStatic(Constants.class)) {
            browsers.when(() -> BrowserDetector.getInstance(request)).thenReturn(browser);
            modes.when(() -> StatisticsMode.forDocument(123)).thenReturn(StatisticsMode.HEATMAP);
            constants.when(() -> Constants.getString("statHeatMapMainContainerSelector")).thenReturn("[data-name=\"A&B\"]");
            String excludedIpBootstrap = HeatMapTrackingService.bootstrap(request);
            browsers.when(() -> BrowserDetector.isStatIpAllowedFast(request)).thenReturn(true);
            String script = HeatMapTrackingService.bootstrap(request);
            assertEquals(excludedIpBootstrap, script);
            assertTrue(script.contains("src=\"/components/stat/heat-map-tracker.js\""));
            assertTrue(script.contains("data-doc-id=\"123\""));
            assertTrue(script.contains("type=\"module\""));
            assertTrue(script.contains("data-container-selector=\"[data-name=&quot;A&amp;B&quot;]\""));

            DocDetails original = new DocDetails();
            original.setDocId(456);
            request.setAttribute("remapDocOriginal", original);
            assertFalse(HeatMapTrackingService.isEnabledForRequest(request));
            assertEquals("", HeatMapTrackingService.bootstrap(request));
            request.removeAttribute("remapDocOriginal");
            assertEquals(script, HeatMapTrackingService.bootstrap(request));

            request.setAttribute(HeatMapTrackingService.TEMPLATE_SELECTOR_ATTRIBUTE, "#article");
            assertTrue(HeatMapTrackingService.bootstrap(request).contains("data-container-selector=\"#article\""));
            request.setAttribute(HeatMapTrackingService.PREVIEW_ATTRIBUTE, true);
            assertEquals("", HeatMapTrackingService.bootstrap(request));
            request.removeAttribute(HeatMapTrackingService.PREVIEW_ATTRIBUTE);
            modes.when(() -> StatisticsMode.forDocument(123)).thenReturn(StatisticsMode.OFF);
            assertEquals("", HeatMapTrackingService.bootstrap(request));
        }
    }

    /** A blank template selector inherits its group selector and then the site configuration. */
    @Test
    void inheritsContainerSelectorFromTemplateGroupAndConfiguration() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        TemplateDetails template = new TemplateDetails();
        template.setTemplatesGroupId(12L);
        TemplatesGroupBean group = new TemplatesGroupBean();
        group.setHeatMapContainerSelector("  #content  ");
        TemplatesGroupDB groups = mock(TemplatesGroupDB.class);
        when(groups.getByIdCached(12L)).thenReturn(group);
        try (MockedStatic<TemplatesGroupDB> groupLookup = mockStatic(TemplatesGroupDB.class);
                MockedStatic<Constants> constants = mockStatic(Constants.class)) {
            groupLookup.when(TemplatesGroupDB::getInstance).thenReturn(groups);
            constants.when(() -> Constants.getString("statHeatMapMainContainerSelector")).thenReturn(".container");

            template.setHeatMapContainerSelector("  #article  ");
            HeatMapTrackingService.setTemplateContainerSelector(request, template);
            assertEquals("#article", HeatMapTrackingService.containerSelector(request));
            groupLookup.verifyNoInteractions();

            template.setHeatMapContainerSelector("   ");
            HeatMapTrackingService.setTemplateContainerSelector(request, template);
            assertEquals("#content", HeatMapTrackingService.templateContainerSelector(request));
            assertEquals("#content", HeatMapTrackingService.containerSelector(request));

            group.setHeatMapContainerSelector("   ");
            HeatMapTrackingService.setTemplateContainerSelector(request, template);
            assertEquals("", HeatMapTrackingService.templateContainerSelector(request));
            assertEquals(".container", HeatMapTrackingService.containerSelector(request));

            template.setTemplatesGroupId(13L);
            HeatMapTrackingService.setTemplateContainerSelector(request, template);
            assertEquals(".container", HeatMapTrackingService.containerSelector(request));
        }
    }
}
