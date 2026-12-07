package sk.iway.iwcm.tags;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.Map;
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
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Exercises the administration asset and permission checks through the compiled JSPs. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AdminCombineJspTest extends BaseWebjetTest {
    private static final String COMBINE = "/admin/scripts/combine.jsp";
    private static final String CLONE_STRUCTURE = "/components/clone_structure/clone_structure.jsp";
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

    private MockHttpServletResponse render(String path, Map<String, String> parameters, Identity user) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(web, "GET", path);
        request.setServletPath(path);
        parameters.forEach(request::setParameter);
        if (user != null) request.getSession().setAttribute(Constants.USER_KEY, user);
        MockHttpServletResponse response = new MockHttpServletResponse();
        jsp.service(request, response);
        return response;
    }

    /** A rejected selector produces no asset output, cache headers or includes. */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"adminUnknownSet", "/fixture.css", "/fixture.jsp", "adminJqueryJs,/fixture.js"})
    void rejectsUnregisteredSets(String set) throws Exception {
        var response = render(COMBINE, set == null ? Map.of() : Map.of("set", set), null);
        assertEquals(404, response.getStatus());
        assertTrue(response.getContentAsString().isBlank());
        assertNull(response.getHeader("Cache-Control"));
        assertTrue(response.getIncludedUrls().isEmpty());
    }

    /** Login bundles remain available to a fresh session. */
    @Test
    void servesLoginAssets() throws Exception {
        var js = render(COMBINE, Map.of("set", "adminJqueryJs"), null);
        assertEquals(200, js.getStatus());
        assertTrue(js.getContentAsString().contains("jQuery v"));
        var css = render(COMBINE, Map.of("set", "adminStandardCssWj9", "t", "css"), null);
        assertEquals(200, css.getStatus());
        assertTrue(css.getContentAsString().contains(".modal-dialog"));
    }

    /** The asset list for the Page Builder still includes its server-defined dynamic script. */
    @Test
    void includesPageBuilderScript() throws Exception {
        Identity admin = mock(Identity.class);
        when(admin.isValid()).thenReturn(true);
        when(admin.isAdmin()).thenReturn(true);
        var response = render(COMBINE, Map.of("set", "adminInlineJs"), admin);
        assertTrue(response.getIncludedUrls().contains("/admin/webpages/page-builder/scripts/ninja-page-builder.js.jsp"));
    }

    /** Configuration and the tag's uncombined file list retain their distinct contracts. */
    @Test
    void resolvesConfiguredSetsAndPreservesUncombinedPaths() {
        String paths = "/theme/base.css,/theme/layout.css";
        try (var config = mockStatic(Constants.class)) {
            config.when(() -> Constants.getString("combine-adminTheme")).thenReturn(paths);
            assertEquals(paths, CombineTag.getNamedSetFiles("adminTheme"));
            assertEquals(paths, CombineTag.getFiles(paths));
        }
    }

    /** A configured localized asset uses the JavaScript locale or the installation default. */
    @Test
    void localizesConfiguredSets() throws Exception {
        String file = "/admin/skins/webjet8/assets/global/plugins/bootstrap-datepicker/js/locales/bootstrap-datepicker.USERLANG.js";
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            config.when(() -> Constants.getString("combine-adminDatepicker")).thenReturn(file);
            config.when(() -> Constants.getString("defaultLanguage")).thenReturn("sk");
            var czech = render(COMBINE, Map.of("set", "adminDatepicker", "lng", "cz"), null);
            assertTrue(czech.getContentAsString().contains("bootstrap-datepicker.cs.js"));
            var fallback = render(COMBINE, Map.of("set", "adminDatepicker", "lng", "s,"), null);
            assertTrue(fallback.getContentAsString().contains("bootstrap-datepicker.sk.js"));
        }
    }

    /** Both protected pages stop at login before rendering their contents. */
    @ParameterizedTest
    @ValueSource(strings = {CLONE_STRUCTURE, "/admin/meminfo.jsp"})
    void requiresLogin(String path) throws Exception {
        var response = render(path, Map.of(), null);
        assertEquals("/admin/logon.jsp", response.getForwardedUrl());
        assertTrue(response.getContentAsString().isBlank());
    }

    /** An administrator without the clone permission is refused before the dialog loads. */
    @Test
    void requiresClonePermission() throws Exception {
        Identity admin = mock(Identity.class);
        when(admin.isValid()).thenReturn(true);
        when(admin.isAdmin()).thenReturn(true);
        var response = render(CLONE_STRUCTURE, Map.of(), admin);
        assertEquals("/admin/403.jsp", response.getRedirectedUrl());
        assertTrue(response.getIncludedUrls().isEmpty());
    }
}
