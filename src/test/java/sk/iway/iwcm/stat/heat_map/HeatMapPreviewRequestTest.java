package sk.iway.iwcm.stat.heat_map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.users.UsersDB;

/** Verifies normalized preview parameters and separate requests initiated by preview JavaScript. */
class HeatMapPreviewRequestTest {

    /** A nested JSP receives its own query parameters, never the values supplied on the preview URL. */
    @Test
    void exposesOnlyTheCurrentIncludeParametersAndSelectedDocument() {
        MockHttpServletRequest original = new MockHttpServletRequest();
        original.addParameter("qID", "999");
        original.addParameter("showResults", "true");
        HeatMapPreviewRequest preview = new HeatMapPreviewRequest(original, 48204);
        assertNull(preview.getParameter("qID"));

        original.setDispatcherType(DispatcherType.INCLUDE);
        original.setAttribute(RequestDispatcher.INCLUDE_QUERY_STRING, "qID=1&docid=42&label=prv%C3%A1+vo%C4%BEba&label=A%26B");
        assertEquals("1", preview.getParameter("qID"));
        assertArrayEquals(new String[] { "1" }, preview.getParameterValues("qID"));
        assertEquals("48204", preview.getParameter("docid"));
        assertEquals("docid=48204", preview.getQueryString());
        assertArrayEquals(new String[] { "prvá voľba", "A&B" }, preview.getParameterMap().get("label"));
        assertNull(preview.getParameter("showResults"));
        assertEquals(List.of("docid", "qID", "label"), Collections.list(preview.getParameterNames()));

        original.setAttribute(RequestDispatcher.INCLUDE_QUERY_STRING, "qID=2");
        assertEquals("2", preview.getParameter("qID"));
        assertNull(preview.getParameter("label"));
        original.removeAttribute(RequestDispatcher.INCLUDE_QUERY_STRING);
        assertEquals(List.of("docid"), Collections.list(preview.getParameterNames()));
    }

    /** A preview uses the standard domain selected in the administration session. */
    @Test
    void resolvesDomainFromTheAdministrationSession() {
        MockHttpServletRequest original = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("preview.editorDomainName", "editor.example");
        original.setSession(session);
        HeatMapPreviewRequest request = new HeatMapPreviewRequest(original, 123);
        request.setAttribute("heatMapPreview", Boolean.TRUE);

        assertEquals("editor.example", DocDB.getDomain("admin.example", request));
        assertEquals("editor.example", session.getAttribute("preview.editorDomainName"));
    }

    /** An asynchronous statistics request is suppressed only for an authenticated statistics preview. */
    @Test
    void recognizesAuthenticatedPreviewReferrerIncludingContextPath() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/cms");
        request.addHeader("Referer", "https://admin.example/cms" + HeatMapPreviewRequest.PREVIEW_PATH + "?docId=123");
        Identity user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        when(user.isEnabledItem("cmp_stat")).thenReturn(true);

        try (MockedStatic<Tools> tools = mockStatic(Tools.class);
                MockedStatic<UsersDB> users = mockStatic(UsersDB.class)) {
            tools.when(() -> Tools.getServerName(request, false)).thenReturn("admin.example");
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);

            assertTrue(HeatMapPreviewRequest.isPreviewReferrer(request));
            when(user.isEnabledItem("cmp_stat")).thenReturn(false);
            assertFalse(HeatMapPreviewRequest.isPreviewReferrer(request));
            when(user.isEnabledItem("cmp_stat")).thenReturn(true);
            when(user.isAdmin()).thenReturn(false);
            assertFalse(HeatMapPreviewRequest.isPreviewReferrer(request));
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(null);
            assertFalse(HeatMapPreviewRequest.isPreviewReferrer(request));
        }
    }

    /** Missing, malformed, foreign-host, and non-preview referrers remain ordinary statistics traffic. */
    @Test
    void ignoresOtherReferrers() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertFalse(HeatMapPreviewRequest.isPreviewReferrer(request));
        try (MockedStatic<Tools> tools = mockStatic(Tools.class)) {
            tools.when(() -> Tools.getServerName(request, false)).thenReturn("admin.example");
            for (String referer : List.of("not a URI", HeatMapPreviewRequest.PREVIEW_PATH,
                    "https://other.example" + HeatMapPreviewRequest.PREVIEW_PATH,
                    "https://admin.example/public-page.html")) {
                request.removeHeader("Referer");
                request.addHeader("Referer", referer);
                assertFalse(HeatMapPreviewRequest.isPreviewReferrer(request), referer);
            }
        }
    }
}
