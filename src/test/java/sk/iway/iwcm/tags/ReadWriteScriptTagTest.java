package sk.iway.iwcm.tags;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockPageContext;

import sk.iway.iwcm.Constants;

class ReadWriteScriptTagTest {

    /** The script is emitted for everyone, and only allowed addresses see its source JSP. */
    @ParameterizedTest
    @CsvSource({"192.0.2.5, true", "192.0.2.50, false"})
    void showsScriptSourceOnlyToAllowedAddresses(String remoteIp, boolean allowed) throws Exception {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteIp);
        request.setParameter("_writePerfStat", "true");
        var response = new MockHttpServletResponse();
        var page = spy(new MockPageContext(request.getServletContext(), request, response));
        doReturn(this).when(page).getPage();

        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            config.when(() -> Constants.getString("serverMonitoringEnableIPs")).thenReturn("192.0.2.5");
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
