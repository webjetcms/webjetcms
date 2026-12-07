package sk.iway.iwcm.system.spring.webjet_component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.PageParams;
import sk.iway.iwcm.components.WebjetComponentInterface;
import sk.iway.iwcm.test.BaseWebjetTest;

class WebjetComponentParserCacheTest extends BaseWebjetTest {

    /** Timings and cache bypass both require an allowed IP and a trusted Referer. */
    @ParameterizedTest
    @CsvSource({
        "192.0.2.5, https://trusted.example/, true",
        "192.0.2.50, https://trusted.example/, false",
        "192.0.2.5, , false"
    })
    void diagnosticFlagsRequireTrustedDebugRequest(String remoteIp, String referer, boolean allowed) throws Exception {
        String beanName = "sk.iway.demo8.DemoComponent";
        String include = "!INCLUDE(" + beanName + ", cacheMinutes=&quot;5&quot;, testId=&quot;" + UUID.randomUUID() + "&quot;)!";
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.setRemoteAddr(remoteIp);
        request.setParameter("_writePerfStat", "true");
        request.setParameter("_disableCache", "true");
        if (referer != null) request.addHeader("Referer", referer);

        var component = mock(WebjetComponentInterface.class);
        var context = mock(ApplicationContext.class);
        when(context.containsBean(beanName)).thenReturn(true);
        when(context.getBean(beanName, WebjetComponentInterface.class)).thenReturn(component);
        var resolver = mock(WebjetComponentResolver.class);
        when(resolver.render(eq(request), eq(response), eq(component), any(PageParams.class))).thenReturn("Fresh");
        var parser = new WebjetComponentParser();
        ReflectionTestUtils.setField(parser, "context", context);
        ReflectionTestUtils.setField(parser, "componentResolver", resolver);

        String cacheKey = "writeTag_" + include.substring(0, include.length() - 2) + " ;" + PageLng.getUserLng(request);
        Cache cache = Cache.getInstance();
        cache.setObjectSeconds(cacheKey, "Cached", 120, false);
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            config.when(() -> Constants.getString("serverMonitoringEnableIPs")).thenReturn("192.0.2.50");
            config.when(() -> Constants.getString("serverDebugEnableIPs")).thenReturn("192.0.2.5");
            config.when(() -> Constants.getString("xsrfReferers")).thenReturn("trusted.example");
            String result = parser.parse(request, response, include);
            if (allowed) {
                assertTrue(result.startsWith("Fresh\nPerfStat: "), result);
                assertTrue(response.getHeader("Cache-Control").contains("no-store"));
                assertEquals("Cached", cache.getObject(cacheKey));

                cache.removeObject(cacheKey);
                request.removeParameter("_disableCache");
                assertTrue(parser.parse(request, response, include).contains("PerfStat: "));
                assertNull(cache.getObject(cacheKey));
            } else {
                assertEquals("Cached", result);
                assertFalse(response.containsHeader("Cache-Control"));
                verify(resolver, never()).render(eq(request), eq(response), eq(component), any(PageParams.class));
            }
        } finally {
            cache.removeObject(cacheKey);
        }
    }

    @Test
    void previewRendersComponentInsteadOfCachedWriteTagPlaceholder() throws Exception {
        String include = "!INCLUDE(sk.iway.demo8.DemoComponent, cacheMinutes=&quot;5&quot;, testId=&quot;"
                + UUID.randomUUID() + "&quot;)!";
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        WebjetComponentInterface component = mock(WebjetComponentInterface.class);
        ApplicationContext context = mock(ApplicationContext.class);
        when(context.containsBean("sk.iway.demo8.DemoComponent")).thenReturn(true);
        when(context.getBean("sk.iway.demo8.DemoComponent", WebjetComponentInterface.class)).thenReturn(component);
        WebjetComponentResolver resolver = mock(WebjetComponentResolver.class);
        when(resolver.render(eq(request), eq(response), eq(component), any(PageParams.class)))
                .thenReturn("<p>Rendered app</p>");

        WebjetComponentParser parser = new WebjetComponentParser();
        ReflectionTestUtils.setField(parser, "context", context);
        ReflectionTestUtils.setField(parser, "componentResolver", resolver);

        // WriteTag stores its temporary placeholder under this same key.
        String cacheKey = "writeTag_" + include.substring(0, include.length() - 2)
                + " ;" + PageLng.getUserLng(request);
        Cache cache = Cache.getInstance();
        String placeholder = "<!-- caching data, try reload -->";
        cache.setObjectSeconds(cacheKey, placeholder, 120, false);
        try {
            assertEquals(placeholder, parser.parse(request, response, include));
            verify(resolver, never()).render(eq(request), eq(response), eq(component), any(PageParams.class));

            request.setAttribute("isPreview", Boolean.TRUE);
            assertEquals("<p>Rendered app</p>", parser.parse(request, response, include));
            verify(resolver).render(eq(request), eq(response), eq(component), any(PageParams.class));
            assertEquals(placeholder, cache.getObject(cacheKey));
        } finally {
            cache.removeObject(cacheKey);
        }
    }
}
