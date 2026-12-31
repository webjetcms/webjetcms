package sk.iway.iwcm.tags;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.function.Consumer;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockPageContext;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.stat.BrowserDetector;
import sk.iway.iwcm.stat.StatDB;
import sk.iway.iwcm.system.ConstantsV9;
import sk.iway.iwcm.system.spring.components.SpringContext;

/** Verifies shared-cache behavior when resolving and dispatching JSP includes. */
class WriteTagCacheTest {
    private static String defaults;

    @BeforeAll
    static void configureSiteOverride() {
        ConstantsV9.clearValuesWebJet9();
        defaults = Constants.getString("componentsNotCacheable");
        Constants.setString("componentsNotCacheable", defaults + ",/site/profile/view-en.jsp");
    }

    @AfterAll
    static void restoreExclusions() {
        Constants.setString("componentsNotCacheable", defaults);
    }

    /** Untrusted diagnostic flags leave both session-specific rendering and public cache hits intact. */
    @ParameterizedTest
    @CsvSource({
        "/components/user/logon.jsp, /components/site/user/logon-en.jsp, true",
        "/components/user/change_password.jsp, /components/user/change_password.jsp, true",
        "/components/reservation/room_list.jsp, /components/reservation/room_list.jsp, true",
        "/components/profile/view.jsp, /components/site/profile/view-en.jsp, true",
        "/components/news/news.jsp, /components/news/news.jsp, false"
    })
    void rendersSessionSpecificForms(String original, String resolved, boolean excluded) throws Exception {
        assertCacheBehavior("!INCLUDE(" + original + ", cacheMinutes=5)!", resolved, excluded, request -> {
            request.setParameter("_writePerfStat", "true");
            request.setParameter("_disableCache", "true");
        });
    }

    /** Static news filters can be shared, but request filters and subsequent pages must render per visitor. */
    @ParameterizedTest
    @CsvSource({
        "search[docid_in], , true",
        "search.docid_in, 1, true",
        "search[title_co], 1, true",
        ", 2, true",
        ", 1, false",
        ", , false"
    })
    void respectsNewsFiltersAndPaging(String searchParameter, String pageNumber, boolean excluded) throws Exception {
        String path = "/components/news/news-velocity.jsp";
        String include = "!INCLUDE(" + path + ", filter[DOCID_in]=\"14,16\", cacheMinutes=5)!";
        assertCacheBehavior(include, path, excluded, request -> {
            if (searchParameter != null) request.setParameter(searchParameter, "16");
            if (pageNumber != null) request.setParameter("page", pageNumber);
        });
    }

    /** Review boundaries are scoped to one response and never enter the shared component cache. */
    @ParameterizedTest
    @CsvSource({
        "/components/video/video_player.jsp, video",
        "/components/app-social_icon/social_icon.jsp, social",
        "/components/news/news.jsp, app"
    })
    void marksEachReviewInstance(String path, String kind) throws Exception {
        String include = "!INCLUDE(" + path + ", cacheMinutes=5)!";
        assertCacheBehavior(include.repeat(2), path, true, request -> {
            request.setAttribute("isPreview", true);
            request.setAttribute(WriteTag.REVIEW_ID, "snapshot");
        }, kind);
    }

    private void assertCacheBehavior(String include, String resolved, boolean excluded,
            Consumer<MockHttpServletRequest> configureRequest) throws Exception {
        assertCacheBehavior(include, resolved, excluded, configureRequest, null);
    }

    private void assertCacheBehavior(String include, String resolved, boolean excluded,
            Consumer<MockHttpServletRequest> configureRequest, String reviewKind) throws Exception {
        var cache = mock(Cache.class);
        when(cache.getObject(startsWith("writeTag_!INCLUDE("))).thenReturn("Cached form");
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
                var caches = mockStatic(Cache.class); var files = mockStatic(FileTools.class);
                var spring = mockStatic(SpringContext.class); var docs = mockStatic(DocTools.class);
                var props = mockStatic(Prop.class)) {
            config.when(() -> Constants.getString("serverDebugEnableIPs")).thenReturn("192.0.2.5");
            caches.when(Cache::getInstance).thenReturn(cache);
            files.when(() -> FileTools.exists(resolved)).thenReturn(true);
            spring.when(SpringContext::getApplicationContext).thenReturn(mock(ApplicationContext.class));
            docs.when(() -> DocTools.updateCodes(isNull(), any(), anyInt(), any(), any()))
                .thenAnswer(call -> call.getArgument(1));
            RequestDispatcher dispatcher = mock(RequestDispatcher.class);
            doAnswer(call -> {
                HttpServletRequest visitor = call.getArgument(0);
                ServletResponse output = call.getArgument(1);
                output.getWriter().write((String) visitor.getSession().getAttribute("form"));
                return null;
            }).when(dispatcher).include(any(), any());

            for (String form : new String[] {"Alice's form", "Bob's form"}) {
                var request = spy(new MockHttpServletRequest());
                request.setRemoteAddr("192.0.2.50");
                configureRequest.accept(request);
                request.setAttribute("path_filter_orig_path", "/test-page/");
                request.setAttribute("PageLng", "en");
                request.getSession().setAttribute("templateInstallName", "site");
                request.getSession().setAttribute(StatDB.BROWSER_DETECTOR, mock(BrowserDetector.class));
                request.getSession().setAttribute("form", form);
                doReturn(dispatcher).when(request).getRequestDispatcher(resolved);
                var page = new MockPageContext(request.getServletContext(), request, new MockHttpServletResponse());
                WriteTag.writeText(include, page, "doc_data");
                String expected = excluded ? form : "Cached form";
                if (reviewKind != null) {
                    String marker = "wj-review:snapshot:" + reviewKind + "-";
                    expected = "<!--" + marker + "1-->" + form + "<!--/" + marker + "1-->"
                             + "<!--" + marker + "2-->" + form + "<!--/" + marker + "2-->";
                }
                assertEquals(expected, page.getContentAsString());
            }
            verify(cache, times(excluded ? 0 : 2)).getObject(startsWith("writeTag_!INCLUDE("));
            verify(cache, never()).setObjectSeconds(startsWith("writeTag_!INCLUDE("), any(), anyInt(), anyBoolean());
        }
    }
}
