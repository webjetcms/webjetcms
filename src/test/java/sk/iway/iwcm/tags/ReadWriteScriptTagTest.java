package sk.iway.iwcm.tags;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockPageContext;

import sk.iway.iwcm.Constants;

class ReadWriteScriptTagTest {

    /** A replayed cluster message produces the same URL version, including messages from older nodes. */
    @Test
    void acceptsNumericVersionsAndLegacyClusterTimestamps() {
        long original = CombineTag.getVersion();
        try {
            long legacyTimestamp = 1_798_000_000_000L;
            CombineTag.setVersion(legacyTimestamp);
            long legacyVersion = CombineTag.getVersion();
            assertTrue(Long.toString(legacyVersion).matches("[1-9][0-9]{8}"));
            CombineTag.resetVersion();
            long newVersion = CombineTag.getVersion();
            assertTrue(Long.toString(newVersion).matches("[1-9][0-9]{8}"));
            CombineTag.setVersion(legacyTimestamp);
            assertEquals(legacyVersion, CombineTag.getVersion());
            CombineTag.setVersion(newVersion);
            assertEquals(newVersion, CombineTag.getVersion());
        } finally {
            CombineTag.setVersion(original);
        }
    }

    /** Combined CSS and JavaScript URLs carry the current node version. */
    @ParameterizedTest
    @CsvSource({"css, /assets/test.css", "js, /assets/test.js"})
    void rendersNodeVersionInBundleUrl(String type, String path) throws Exception {
        var request = new MockHttpServletRequest();
        var page = new MockPageContext(request.getServletContext(), request, new MockHttpServletResponse());
        var asset = new ReadWriteScriptTag();
        asset.setPageContext(page);
        asset.setMode("combined");
        if ("css".equals(type)) asset.setHref(path);
        else asset.setSrc(path);
        asset.doEndTag();
        var flush = new ReadWriteScriptTag();
        flush.setPageContext(page);
        flush.setFlush(type);
        flush.doStartTag();
        String html = page.getContentAsString();
        assertTrue(html.contains("&amp;v=" + CombineTag.getVersion() + ("css".equals(type) ? "\"" : "&amp;")), html);
    }

    /** The script is emitted for everyone, while its source JSP requires an allowed IP and Referer. */
    @ParameterizedTest
    @CsvSource({"192.0.2.5, https://trusted.example/, true", "192.0.2.50, https://trusted.example/, false", "192.0.2.5, , false"})
    void showsScriptSourceOnlyToTrustedRequests(String remoteIp, String referer, boolean allowed) throws Exception {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteIp);
        request.setParameter("_writePerfStat", "true");
        if (referer != null) request.addHeader("Referer", referer);
        var response = new MockHttpServletResponse();
        var page = spy(new MockPageContext(request.getServletContext(), request, response));
        doReturn(this).when(page).getPage();

        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            config.when(() -> Constants.getString("serverDebugEnableIPs")).thenReturn("192.0.2.5");
            config.when(() -> Constants.getString("xsrfReferers")).thenReturn("trusted.example");
            var tag = new ReadWriteScriptTag();
            tag.setPageContext(page);
            tag.setSrc("/assets/test.js");
            tag.doStartTag();
            tag.doEndTag();
        }

        String html = page.getContentAsString();
        assertTrue(html.contains("src=\"/assets/test.js\""));
        assertEquals(allowed, html.contains("included from:"));
        assertEquals(allowed, response.containsHeader("Cache-Control"));
    }
}
