package sk.iway.iwcm.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.components.proxy.ProxyDB;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.SerializingMockHttpSession;

/** Verifies PDF rendering, language isolation and stylesheet filtering. */
class PdfToolsTest extends BaseWebjetTest {

    /** A translated PDF must not change the language seen by another tab sharing the session. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rendersPageLanguageWithoutChangingVisitorLanguage(boolean serialized) throws Exception {
        MockHttpSession session = serialized ? new SerializingMockHttpSession() : new MockHttpSession();
        session.setAttribute("lng", "sk");
        MockHttpServletRequest request = spy(new MockHttpServletRequest("GET", "/topdf/page.pdf"));
        request.setSession(session);
        request.setCookies(new Cookie("lng", "sk"));
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(request.getRequestDispatcher("/showdoc.do")).thenReturn(dispatcher);
        doAnswer(call -> {
            HttpServletRequest page = call.getArgument(0);
            HttpServletResponse response = call.getArgument(1);
            PageLng.setUserLng(page, response, "en");
            assertEquals("sk", session.getAttribute("lng"));
            response.getWriter().write("<html><body>Language " + Prop.getLng(page, false) + "</body></html>");
            return null;
        }).when(dispatcher).forward(any(), any());
        DocDB db = mock(DocDB.class);
        DocDetails doc = new DocDetails();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (var context = SetCharacterEncodingFilter.openIsolatedDataContext(null);
                var docs = mockStatic(DocDB.class); var spam = mockStatic(SpamProtection.class)) {
            docs.when(DocDB::getInstance).thenReturn(db);
            when(db.getDoc(57)).thenReturn(doc);
            docs.when(() -> DocDB.isPageVisibleToUser(doc, null)).thenReturn(true);
            spam.when(() -> SpamProtection.canPost(eq("HtmlToPdfAction"), anyString(), same(request))).thenReturn(true);
            assertTrue(PdfTools.getPdfVersion(57, request, output));
        }
        assertNull(request.getAttribute(PageLng.REQUEST_ONLY));
        try (PDDocument pdf = Loader.loadPDF(output.toByteArray())) {
            assertTrue(new PDFTextStripper().getText(pdf).contains("Language en"));
        }
        MockHttpServletRequest next = new MockHttpServletRequest("GET", "/rest/");
        next.setSession(session);
        next.setCookies(new Cookie("lng", "sk"));
        assertEquals("sk", PageLng.getUserLng(next));
    }

    /** The print filter must leave a cookie-only preference intact, even if rendering fails. */
    @Test
    void printFilterDoesNotCreateSessionLanguage() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/en/page.html");
        request.setParameter("_printAsPdf", "true");
        request.setCookies(new Cookie("lng", "sk"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        ProxyDB proxy = mock(ProxyDB.class);
        try (var context = SetCharacterEncodingFilter.openIsolatedDataContext(null);
                var init = mockStatic(InitServlet.class); var proxies = mockStatic(ProxyDB.class)) {
            init.when(InitServlet::isWebjetInitialized).thenReturn(true);
            proxies.when(ProxyDB::getInstance).thenReturn(proxy);
            IOException failure = assertThrows(IOException.class, () ->
                new SetCharacterEncodingFilter().doFilterInternal(request, response, (req, res) -> {
                    PageLng.setUserLng((HttpServletRequest) req, (HttpServletResponse) res, "en");
                    assertEquals("en", PageLng.getUserLng(request));
                    assertEquals("en", SetCharacterEncodingFilter.getCurrentRequestBean().getLng());
                    throw new IOException("Rendering failed");
                }));
            assertEquals("Rendering failed", failure.getMessage());
        }
        assertNull(request.getSession().getAttribute("lng"));
        assertNull(response.getCookie("lng"));
    }

    /** Ordinary navigation still updates both persisted preferences. */
    @Test
    void regularPageUpdatesVisitorLanguage() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/en/page.html");
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.getSession().setAttribute("lng", "sk");
        try (var context = SetCharacterEncodingFilter.openIsolatedDataContext(null)) {
            PageLng.setUserLng(request, response, "en");
        }
        assertEquals("en", request.getSession().getAttribute("lng"));
        assertEquals("en", response.getCookie("lng").getValue());
    }

    /** Removes complete excluded style blocks, including multiline CSS and BOM characters. */
    @Test
    void excludesStylesWithoutPrintingTheirContents() throws IOException {
        String html = "<html><head><style type='text/css'>\uFEFF\n"
            + ".first { color: red; }\n</style>"
            + "<STYLE media=\"screen\">\n.second { color: blue; }\n</STYLE>"
            + "</head><body><p>Submitted answer</p></body></html>";

        String text = renderText(html, new MockHttpServletRequest());

        assertTrue(text.contains("Submitted answer"));
        assertFalse(text.contains(".first"));
        assertFalse(text.contains(".second"));
        assertFalse(text.contains("\uFEFF"));
    }

    /** Keeps print and all-media styles active during PDF rendering. */
    @ParameterizedTest
    @ValueSource(strings = {"print", "all"})
    void appliesPrintStyles(String media) throws IOException {
        String html = "<html><head><style media=\"" + media + "\">"
            + ".hidden { display: none; }</style></head><body>"
            + "<p>Submitted answer</p><p class='hidden'>Hidden content</p></body></html>";

        String text = renderText(html, new MockHttpServletRequest());

        assertTrue(text.contains("Submitted answer"));
        assertFalse(text.contains("Hidden content"));
        assertFalse(text.contains(".hidden"));
    }

    /** Preserves screen styles when the caller explicitly requests screen rendering. */
    @Test
    void appliesStylesInScreenMode() throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("screen", "true");
        String html = "<html><head><style>.hidden { display: none; }</style></head>"
            + "<body><p>Submitted answer</p><p class='hidden'>Hidden content</p></body></html>";

        String text = renderText(html, request);

        assertTrue(text.contains("Submitted answer"));
        assertFalse(text.contains("Hidden content"));
    }

    private String renderText(String html, MockHttpServletRequest request) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PdfTools.renderHtmlCode(html, output, request, null, false);
        try (PDDocument document = Loader.loadPDF(output.toByteArray())) {
            return new PDFTextStripper().getText(document);
        }
    }
}
