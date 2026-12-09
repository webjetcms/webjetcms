package sk.iway.iwcm.components.monitoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Date;
import java.util.Set;

import jakarta.servlet.ServletContext;
import jakarta.servlet.descriptor.JspConfigDescriptor;
import jakarta.servlet.jsp.JspFactory;
import org.apache.jasper.runtime.JspFactoryImpl;
import org.apache.jasper.servlet.JasperInitializer;
import org.apache.jasper.servlet.JspServlet;
import org.apache.tomcat.SimpleInstanceManager;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Exercises the public monitoring pages with their real, compiled JSP access checks. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitoringJspAccessTest extends BaseWebjetTest {
    private final MockServletContext web = new MockServletContext(
            Path.of("src/main/webapp").toUri().toString(), new DefaultResourceLoader()) {
        @Override public JspConfigDescriptor getJspConfigDescriptor() {
            return null;
        }
    };
    private final JspServlet jsp = new JspServlet();
    private JspFactory previousFactory;

    @BeforeAll
    void startJasper(@TempDir Path scratch) throws Exception {
        previousFactory = JspFactory.getDefaultFactory();
        JspFactory.setDefaultFactory(new JspFactoryImpl());
        web.setAttribute(ServletContext.TEMPDIR, scratch.toFile());
        web.setAttribute("org.apache.tomcat.InstanceManager", new SimpleInstanceManager());
        StandardJarScanner scanner = new StandardJarScanner();
        scanner.setScanClassPath(false);
        web.setAttribute("org.apache.tomcat.JarScanner", scanner);
        new JasperInitializer().onStartup(Set.of(), web);
        jsp.init(new MockServletConfig(web, "jsp"));
    }

    @AfterAll
    void stopJasper() {
        jsp.destroy();
        JspFactory.setDefaultFactory(previousFactory);
    }

    /** A configuration edit takes effect even for an IP previously allowed by the same JSP instance. */
    @ParameterizedTest
    @CsvSource({"/components/server_monitoring/monitor.jsp,OK", "/admin/mem.jsp,java.runtime.name"})
    void checksCurrentAddressesAndPrefixesOnEveryRequest(String path, String allowedContent) throws Exception {
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var startup = mockStatic(InitServlet.class);
             var templates = mockStatic(TemplatesDB.class);
             var pool = mockStatic(DBPool.class)) {
            config.when(() -> Constants.getInt("monitorTestDocId")).thenReturn(0);
            startup.when(InitServlet::isWebjetInitialized).thenReturn(true);
            startup.when(InitServlet::getServerStartDatetime).thenReturn(new Date(0));
            TemplatesDB templatesDB = mock(TemplatesDB.class);
            when(templatesDB.getTemplates()).thenReturn(Collections.nCopies(3, new TemplateDetails()));
            templates.when(TemplatesDB::getInstance).thenReturn(templatesDB);
            pool.when(DBPool::getInstance).thenReturn(mock(DBPool.class));

            config.when(() -> Constants.getString("serverMonitoringEnableIPs")).thenReturn("192.168.");
            assertAllowed(path, "192.168.1.50", allowedContent);
            config.when(() -> Constants.getString("serverMonitoringEnableIPs")).thenReturn("192.168.1.5, ,2001:db8::5");
            assertDenied(path, "192.168.1.50");
            assertAllowed(path, "192.168.1.5", allowedContent);
            assertDenied(path, "2001:db8::50");
            assertAllowed(path, "2001:db8::5", allowedContent);
            config.when(() -> Constants.getString("serverMonitoringEnableIPs")).thenReturn("");
            assertDenied(path, "192.168.1.5");
            config.when(() -> Constants.getString("restAllowedIpAddresses")).thenReturn("*");
            assertDenied(path, "192.168.1.5");
            config.when(() -> Constants.getString("serverMonitoringEnableIPs")).thenReturn("*");
            assertDenied(path, "192.168.1.5");
        }
    }

    /** Monitoring probes can read the page, but only debug clients can change its behavior. */
    @ParameterizedTest
    @CsvSource({"printTrace, '', http-equiv='refresh', false", "gc, true, AFTER GC, true", "finalize, true, AFTER Finalize, true"})
    void memoryPageUsesSeparateDebugAddresses(String parameter, String value, String marker, boolean presentWhenAllowed) throws Exception {
        String path = "/admin/mem.jsp";
        String remoteIp = "192.0.2.5";
        var request = new MockHttpServletRequest(web, "GET", path);
        request.setRemoteAddr(remoteIp);
        request.setServletPath(path);
        request.setParameter(parameter, value);

        assertEquals("", Constants.getString("serverDebugEnableIPs"));
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var pool = mockStatic(DBPool.class)) {
            pool.when(DBPool::getInstance).thenReturn(mock(DBPool.class));
            config.when(() -> Constants.getString("serverMonitoringEnableIPs")).thenReturn(remoteIp);
            var probe = render(request);
            assertEquals(200, probe.getStatus());
            assertEquals(!presentWhenAllowed, probe.getContentAsString().contains(marker));

            config.when(() -> Constants.getString("serverDebugEnableIPs")).thenReturn(remoteIp);
            var debug = render(request);
            assertEquals(200, debug.getStatus());
            assertEquals(presentWhenAllowed, debug.getContentAsString().contains(marker));

            config.when(() -> Constants.getString("serverMonitoringEnableIPs")).thenReturn("");
            assertEquals(403, render(request).getStatus());
        }
    }

    /** Administrators with monitoring permission can view memory details from outside the IP allowlist. */
    @Test
    void memoryDetailsRequireMonitoringPermission() throws Exception {
        String path = "/admin/meminfo.jsp";
        String remoteIp = "192.0.2.5";
        Identity admin = mock(Identity.class);
        when(admin.isValid()).thenReturn(true);
        when(admin.isAdmin()).thenReturn(true);

        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            config.when(() -> Constants.getString("serverMonitoringEnableIPs")).thenReturn("");

            assertEquals("/admin/logon.jsp", render(path, remoteIp).getForwardedUrl());
            assertEquals("/admin/403.jsp", render(path, remoteIp, admin).getRedirectedUrl());

            when(admin.isEnabledItem("cmp_server_monitoring")).thenReturn(true);
            var allowed = render(path, remoteIp, admin);
            assertEquals(200, allowed.getStatus());
            assertTrue(allowed.getContentAsString().contains("Heap Memory summary"));
        }
    }

    private MockHttpServletResponse render(String path, String remoteIp) throws Exception {
        return render(path, remoteIp, null);
    }

    private MockHttpServletResponse render(String path, String remoteIp, Identity user) throws Exception {
        var request = new MockHttpServletRequest(web, "GET", path);
        request.setServletPath(path);
        request.setRemoteAddr(remoteIp);
        if (user != null) request.getSession().setAttribute(Constants.USER_KEY, user);
        return render(request);
    }

    private MockHttpServletResponse render(MockHttpServletRequest request) throws Exception {
        var response = new MockHttpServletResponse();
        jsp.service(request, response);
        return response;
    }

    private void assertAllowed(String path, String remoteIp, String expectedContent) throws Exception {
        var response = render(path, remoteIp);
        assertEquals(200, response.getStatus());
        assertTrue(response.getContentAsString().contains(expectedContent));
        assertTrue(response.getHeader("Cache-Control").contains("no-store"));
    }

    private void assertDenied(String path, String remoteIp) throws Exception {
        var response = render(path, remoteIp);
        assertEquals(403, response.getStatus());
        assertEquals("/403.jsp", response.getIncludedUrl());
    }
}
