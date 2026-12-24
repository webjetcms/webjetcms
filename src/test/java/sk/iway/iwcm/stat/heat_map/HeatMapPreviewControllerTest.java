package sk.iway.iwcm.stat.heat_map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.server.ResponseStatusException;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.controller.StripesRequestWrapper;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.components.news.NewsActionBean;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.stat.heat_map.HeatMapHistoryService.PreviewSelection;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Verifies preview isolation from the page editor and untrusted history parameters. */
class HeatMapPreviewControllerTest extends BaseWebjetTest {

    /** Stripes binds the JSP's own include parameters without exposing the preview URL to the component. */
    @Test
    void bindsNewsParametersOnlyDuringTheInclude() throws Exception {
        HeatMapHistoryService history = mock(HeatMapHistoryService.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        MockHttpServletRequest request = previewRequest(dispatcher);
        request.addParameter("template", "untrusted");
        request.addParameter("historyid", "999");
        StripesRequestWrapper adminRequest = new StripesRequestWrapper(request);
        MockHttpServletResponse response = new MockHttpServletResponse();
        DocDetails document = mock(DocDetails.class);
        when(document.getVirtualPath()).thenReturn("/articles.html");
        when(history.resolve(adminRequest, 10, null, null)).thenReturn(
                new PreviewSelection(7, 100L, "history", false, List.of(), new HeatMapHistoryService.ReportRange(1, 101), document));
        try (MockedStatic<TemplatesDB> templates = mockStatic(TemplatesDB.class);
                MockedStatic<SetCharacterEncodingFilter> context = mockStatic(SetCharacterEncodingFilter.class)) {
            templates.when(TemplatesDB::getInstance).thenReturn(mock(TemplatesDB.class));
            context.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(new RequestBean());
            new HeatMapPreviewController(history).preview(10, null, null, adminRequest, response);
        }

        ArgumentCaptor<HttpServletRequest> forwarded = ArgumentCaptor.forClass(HttpServletRequest.class);
        verify(dispatcher).forward(forwarded.capture(), same(response));
        HttpServletRequest preview = forwarded.getValue();
        preview.setAttribute("includePageParams", "template=articles, groupIds=12+34");
        ActionBeanContext context = new ActionBeanContext();
        context.setRequest(preview);
        NewsActionBean news = new NewsActionBean();
        news.setContext(context);
        assertNull(preview.getParameter("template"));
        news.prepareIncludeRequestWrapper();
        assertEquals("articles", preview.getParameter("template"));
        assertArrayEquals(new String[] { "12", "34" }, preview.getParameterMap().get("groupIds"));
        assertEquals("10", preview.getParameter("docid"));
        assertNull(preview.getParameter("historyid"));
        news.removeIncludeRequestWrapper();
        assertEquals(List.of("docid"), Collections.list(preview.getParameterNames()));
        assertEquals("untrusted", adminRequest.getParameter("template"));
    }

    private static MockHttpServletRequest previewRequest(RequestDispatcher dispatcher) {
        return new MockHttpServletRequest("GET", HeatMapPreviewRequest.PREVIEW_PATH) {
            @Override
            public RequestDispatcher getRequestDispatcher(String path) {
                assertEquals("/showdoc.do", path);
                return dispatcher;
            }
        };
    }

    /** Preview content comes from the history service while the existing domain and editor session survive. */
    @Test
    void preparesOnlyRequestScopedPreviewState() throws Exception {
        HeatMapHistoryService history = mock(HeatMapHistoryService.class);
        HeatMapPreviewController controller = new HeatMapPreviewController(history);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        MockHttpServletRequest request = previewRequest(dispatcher);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockHttpSession session = new MockHttpSession();
        Object editorDraft = new Object();
        session.setAttribute("ShowdocAction.showDocData", editorDraft);
        session.setAttribute("preview.editorDomainName", "public.example");
        session.setAttribute("lng", "sk");
        request.setSession(session);
        request.setCookies(new Cookie("lng", "sk"));
        doAnswer(call -> {
            PageLng.setUserLng(call.getArgument(0), response, "en");
            return null;
        }).when(dispatcher).forward(any(), same(response));
        request.addParameter("historyid", "999");
        request.addParameter("domain", "untrusted.example");
        request.addParameter("docid", "456");
        request.addParameter("inlineEditorAdmin", "true");
        request.addParameter("NO_WJTOOLBAR", "false");

        DocDetails document = mock(DocDetails.class);
        when(document.getVirtualPath()).thenReturn("/historical-page.html");
        when(document.getGroupId()).thenReturn(5);
        when(history.resolve(request, 123, "period", null)).thenReturn(
                new PreviewSelection(7, 100L, "history", false, List.of(), new HeatMapHistoryService.ReportRange(1, 101), document));
        RequestBean requestBean = new RequestBean();
        requestBean.setDomain("public.example");

        try (MockedStatic<TemplatesDB> templates = mockStatic(TemplatesDB.class);
                MockedStatic<SetCharacterEncodingFilter> context = mockStatic(SetCharacterEncodingFilter.class)) {
            templates.when(TemplatesDB::getInstance).thenReturn(mock(TemplatesDB.class));
            context.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(requestBean);

            controller.preview(123, "period", null, request, response);
        }

        ArgumentCaptor<ServletRequest> forwarded = ArgumentCaptor.forClass(ServletRequest.class);
        verify(dispatcher).forward(forwarded.capture(), same(response));
        HttpServletRequest preview = (HttpServletRequest) forwarded.getValue();
        assertEquals("en", PageLng.getUserLng(preview));
        assertEquals("en", preview.getLocale().getLanguage());
        assertEquals("sk", session.getAttribute("lng"));
        assertNull(response.getCookie("lng"));
        assertEquals("123", preview.getParameter("docid"));
        assertEquals(List.of("docid"), Collections.list(preview.getParameterNames()));
        assertEquals(1, preview.getParameterMap().size());
        assertArrayEquals(new String[] {"123"}, preview.getParameterValues("docid"));
        assertNull(preview.getParameter("historyid"));
        assertNull(preview.getParameter("inlineEditorAdmin"));
        assertNull(preview.getParameter("NO_WJTOOLBAR"));

        assertSame(document, request.getAttribute("ShowdocAction.showDocData"));
        assertEquals(Boolean.TRUE, request.getAttribute("heatMapPreview"));
        assertEquals(Boolean.TRUE, request.getAttribute("isPreview"));
        assertEquals(Boolean.TRUE, request.getAttribute("NO_WJTOOLBAR"));
        assertEquals("/historical-page.html", request.getAttribute("path_filter_orig_path"));
        assertEquals("/historical-page.html", request.getAttribute("heatMapPreviewBasePath"));
        assertEquals("123", request.getAttribute("docid"));
        assertEquals(123, requestBean.getDocId());
        assertEquals(5, requestBean.getGroupId());
        assertEquals("public.example", requestBean.getDomain());
        assertEquals("docid=123", requestBean.getQueryString());
        assertSame(preview, requestBean.getRequest());
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertSame(editorDraft, session.getAttribute("ShowdocAction.showDocData"));
        assertEquals("public.example", session.getAttribute("preview.editorDomainName"));
        assertNull(session.getAttribute("NO_WJTOOLBAR"));
        verify(history).resolve(request, 123, "period", null);
    }

    /** A known unavailable revision returns a non-cacheable 404 without activating a preview. */
    @Test
    void refusesUnavailablePreviewWithoutCreatingSession() {
        HeatMapHistoryService history = mock(HeatMapHistoryService.class);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(history.resolve(request, 123, "period", null)).thenReturn(
                new PreviewSelection(7, 100L, "unavailable", false, List.of(), new HeatMapHistoryService.ReportRange(1, 101), null));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> new HeatMapPreviewController(history).preview(123, "period", null, request, response));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertNull(request.getSession(false));
        assertFalse(Boolean.TRUE.equals(request.getAttribute("heatMapPreview")));
    }
}
