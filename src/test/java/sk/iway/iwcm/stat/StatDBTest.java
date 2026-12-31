package sk.iway.iwcm.stat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.test.BaseWebjetTest;

class StatDBTest extends BaseWebjetTest {

    private static final int PAGE = 101;
    private static final int UNMEASURED = 202;
    private static final int HEATMAP = 303;

    private record View(int docId, int previousDocId) { }

    /** A refresh is ignored, but returning from an unmeasured page is a new view. */
    @Test
    void distinguishesRefreshFromReturnViaUnmeasuredPage() {
        assertEquals(List.of(new View(PAGE, -1), new View(PAGE, UNMEASURED)),
                navigate(PAGE, PAGE, UNMEASURED, PAGE));
    }

    /** An unmeasured page is the source of the next view even before the first measurement. */
    @Test
    void retainsUnmeasuredLandingPage() {
        assertEquals(List.of(new View(PAGE, UNMEASURED)), navigate(UNMEASURED, PAGE));
    }

    /** Repeated unmeasured views do not create a direct transition between measured pages. */
    @Test
    void keepsActualSourceForHeatMapPage() {
        assertEquals(List.of(new View(PAGE, -1), new View(HEATMAP, UNMEASURED), new View(PAGE, HEATMAP)),
                navigate(PAGE, UNMEASURED, UNMEASURED, HEATMAP, PAGE));
    }

    private List<View> navigate(int... pages) {
        MockHttpSession session = new MockHttpSession();
        BrowserDetector browser = mock(BrowserDetector.class);
        when(browser.isStatIpAllowed()).thenReturn(true);
        when(browser.isStatUserAgentAllowed()).thenReturn(true);
        SessionHolder holder = mock(SessionHolder.class);
        List<View> views = new ArrayList<>();
        try (var constants = mockStatic(Constants.class);
                var modes = mockStatic(StatisticsMode.class);
                var pool = mockStatic(DBPool.class);
                var browsers = mockStatic(BrowserDetector.class);
                var holders = mockStatic(SessionHolder.class);
                var stats = mockStatic(StatDB.class)) {
            constants.when(() -> Constants.getString("statMode")).thenReturn("new");
            modes.when(() -> StatisticsMode.forDocument(PAGE)).thenReturn(StatisticsMode.STATISTICS);
            modes.when(() -> StatisticsMode.forDocument(UNMEASURED)).thenReturn(StatisticsMode.OFF);
            modes.when(() -> StatisticsMode.forDocument(HEATMAP)).thenReturn(StatisticsMode.HEATMAP);
            pool.when(() -> DBPool.getDBName(any(HttpServletRequest.class))).thenReturn("test");
            browsers.when(() -> BrowserDetector.getInstance(any(HttpServletRequest.class))).thenReturn(browser);
            holders.when(SessionHolder::getInstance).thenReturn(holder);
            stats.when(() -> StatDB.add(eq(session), any(), any(), anyInt())).thenCallRealMethod();
            stats.when(() -> StatDB.addStatViews(eq(session), any(), any(), anyInt(), anyInt(), eq(browser)))
                    .thenAnswer(call -> {
                        views.add(new View(call.getArgument(3), call.getArgument(4)));
                        return null;
                    });

            for (int page : pages) {
                var request = new MockHttpServletRequest();
                request.setSession(session);
                request.setAttribute("group_id", "42");
                Object lastTime = session.getAttribute("stat_last_time");
                StatDB.add(session, request, new MockHttpServletResponse(), page);
                if (page == UNMEASURED) assertSame(lastTime, session.getAttribute("stat_last_time"));
            }
            assertEquals("test", session.getAttribute("serverName"));
            return views;
        }
    }

    /** Banners still need the bot flag on unmeasured pages, without starting statistics collection. */
    @ParameterizedTest
    @CsvSource({
        "Mozilla/5.0 (compatible; ExampleBot/1.0), bot, true",
        "Mozilla/5.0 (Windows NT 10.0), bot, false",
        "ExampleCrawler, bot, true",
        ", bot, true",
        "Mozilla/5.0 (compatible; ExampleBot/1.0), '', false"
    })
    void identifiesBotsOnUnmeasuredPages(String userAgent, String disabled, boolean bot) {
        var request = new MockHttpServletRequest();
        if (userAgent != null) request.addHeader("User-Agent", userAgent);
        var session = request.getSession();
        session.setMaxInactiveInterval(1800);
        try (var modes = mockStatic(StatisticsMode.class);
                var constants = mockStatic(Constants.class)) {
            constants.when(() -> Constants.getString("statMode")).thenReturn("new");
            constants.when(() -> Constants.getString("statDisableUserAgent")).thenReturn(disabled);
            modes.when(() -> StatisticsMode.forDocument(UNMEASURED)).thenReturn(StatisticsMode.OFF);

            StatDB.add(session, request, new MockHttpServletResponse(), UNMEASURED);

            assertEquals(bot ? "true" : null, request.getAttribute("StatDB.isSearchEngine"));
            assertEquals(bot ? 20 : 1800, session.getMaxInactiveInterval());
            assertEquals(UNMEASURED, session.getAttribute("stat_last_doc_id"));
            assertNull(session.getAttribute("stat_last_time"));
            assertNull(session.getAttribute(StatDB.BROWSER_DETECTOR));
        }
    }

    /** Requests excluded from statistics entirely must not change the previous page. */
    @ParameterizedTest
    @ValueSource(strings = {"heatMapPreview", "dmail", "none"})
    void preservesNavigationForExcludedRequests(String exclusion) {
        var request = new MockHttpServletRequest();
        var session = request.getSession();
        session.setAttribute("stat_last_doc_id", PAGE);
        if ("heatMapPreview".equals(exclusion)) request.setAttribute("heatMapPreview", true);
        if ("dmail".equals(exclusion)) request.addHeader("dmail", "true");
        try (var modes = mockStatic(StatisticsMode.class);
                var constants = mockStatic(Constants.class)) {
            constants.when(() -> Constants.getString("statMode")).thenReturn("none".equals(exclusion) ? "none" : "new");
            modes.when(() -> StatisticsMode.forDocument(UNMEASURED)).thenReturn(StatisticsMode.OFF);
            StatDB.add(session, request, new MockHttpServletResponse(), UNMEASURED);
            assertEquals(PAGE, session.getAttribute("stat_last_doc_id"));
            assertNull(session.getAttribute("stat_last_time"));
        }
    }

    @ParameterizedTest
    @CsvSource(value ={
        "https://example.com/path;jsessionid=12345?param=value, https://example.com/path?param=value",
        "/path;jsessionid=12345?param=value, /path?param=value",
        "https://example.com/path?param=value, https://example.com/path?param=value",
        "/path?param=value, /path?param=value",
        "/path/aaa, /path/aaa",
        "https://example.com/path;jsessionid=12345, https://example.com/path",
        "/path;jsessionid=12345, /path",
        "/path/;jsessionid=12345, /path/",
        "'', ''",
        ", ",
        "null, null",
    }, nullValues = {"null"}, emptyValue = "")
    void testRemoveJsessionId(String url, String expected) {
        String result = StatDB.removeJsessionId(url);
        assertEquals(expected, result);
    }

}
