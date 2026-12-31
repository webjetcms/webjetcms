package sk.iway.iwcm.components.proxy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import sk.iway.iwcm.Constants;

class ProxyByHttpClient4ForwardTest {

    @Test
    void allowsLocalSearchAjaxComponent() {
        assertTrue(ProxyByHttpClient4.isAllowedWjForwardPath("/components/search/ajax.jsp"));
        String custom = "/components/client/search/ajax-result.jsp";
        assertFalse(ProxyByHttpClient4.isAllowedWjForwardPath(custom));
        String original = Constants.getString("proxyAllowedForwardPaths");
        try {
            Constants.setString("proxyAllowedForwardPaths", original + ", " + custom + ", /WEB-INF/classes/text.properties");
            assertTrue(ProxyByHttpClient4.isAllowedWjForwardPath(custom));
            assertFalse(ProxyByHttpClient4.isAllowedWjForwardPath("/WEB-INF/classes/text.properties"));
        } finally {
            Constants.setString("proxyAllowedForwardPaths", original);
        }
    }

    @Test
    void rejectsQueryAndPathEscapes() {
        assertFalse(ProxyByHttpClient4.isAllowedWjForwardPath("/components/search/ajax.jsp?next=.jsp"));
        assertFalse(ProxyByHttpClient4.isAllowedWjForwardPath("/components/search/../../admin/ajax.jsp"));
        assertFalse(ProxyByHttpClient4.isAllowedWjForwardPath("/components/search/%2e%2e/admin/ajax.jsp"));
        assertFalse(ProxyByHttpClient4.isAllowedWjForwardPath("/components/search\\ajax.jsp"));
        assertFalse(ProxyByHttpClient4.isAllowedWjForwardPath("/components//search/ajax.jsp"));
        assertFalse(ProxyByHttpClient4.isAllowedWjForwardPath("/admin/search/ajax.jsp"));
    }
}
