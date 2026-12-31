package sk.iway.iwcm.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.components.domainRedirects.DomainRedirectDB;
import sk.iway.iwcm.components.monitoring.rest.MonitoringManager;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.io.FileHistoryDB;
import sk.iway.iwcm.rest.PublicRestPaths;
import sk.iway.iwcm.test.BaseWebjetTest;

import java.lang.reflect.Method;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * JUnit tests for PathFilter security fixes.
 * Verifies that path blocking and path safety checks work correctly.
 * Uses reflection to test private methods isPathBlocked and isPathSafe.
 */
@Execution(ExecutionMode.SAME_THREAD)
class PathFilterSecurityTest extends BaseWebjetTest {

    private static final String[] JSP_FILE_EXTENSIONS = {
        "jsp", "jspx", "jspf", "jsw", "jsv", "jspa", "jhtml", "tag", "tagx", "tagf"
    };

    private Method isPathBlockedMethod;
    private Method isPathSafeMethod;
    private Method isUploadPathBlockedMethod;
    private Method isUploadRequestBlockedMethod;
    private Method checkAccessToAdminMethod;

    public PathFilterSecurityTest() throws Exception {
        // Get private methods via reflection
        isPathBlockedMethod = PathFilter.class.getDeclaredMethod("isPathBlocked", String.class);
        isPathBlockedMethod.setAccessible(true);
        isPathSafeMethod = PathFilter.class.getDeclaredMethod("isPathSafe", String.class);
        isPathSafeMethod.setAccessible(true);
        isUploadPathBlockedMethod = PathFilter.class.getDeclaredMethod("isJspFromStaticFiles", String.class);
        isUploadPathBlockedMethod.setAccessible(true);
        isUploadRequestBlockedMethod = PathFilter.class.getDeclaredMethod("isJspFromStaticFiles", String.class, String.class);
        isUploadRequestBlockedMethod.setAccessible(true);
        checkAccessToAdminMethod = PathFilter.class.getDeclaredMethod("checkAccessToAdmin", String.class,
            HttpServletRequest.class, HttpServletResponse.class);
        checkAccessToAdminMethod.setAccessible(true);
    }

    /** Older custom lists must allow the exact login endpoints while keeping other admin URLs protected. */
    @Test
    void loginEndpointsRemainAccessibleWithCustomAllowAdminUrls() throws Exception {
        String original = Constants.getString("allowAdminUrls");
        String[] configurations = { original, "^/admin/logon/$", "/admin/logon.do",
            "^/admin/logon/$,^/admin/logon/device/$", "^/admin/logon/$,^/admin/logon/location/$" };
        try {
            for (String configured : configurations) {
                Constants.setString("allowAdminUrls", configured);
                for (String method : new String[] { "GET", "POST" }) {
                    assertTrue(isAdminUrlAccessible("/admin/logon/device/", method, "http://localhost/admin/logon/"), configured);
                    assertTrue(isAdminUrlAccessible("/admin/logon/location/", method, "http://localhost/admin/logon/"), configured);
                    assertFalse(isAdminUrlAccessible("/admin/v9/", method, "http://localhost/admin/logon/"));
                    assertFalse(isAdminUrlAccessible("/admin/rest/security/login-events", method, "http://localhost/admin/logon/"));
                    assertFalse(isAdminUrlAccessible("/admin/logon/device/extra/", method, "http://localhost/admin/logon/"));
                    assertFalse(isAdminUrlAccessible("/admin/logon/location/extra/", method, "http://localhost/admin/logon/"));
                }
                assertEquals(configured, Constants.getString("allowAdminUrls"), "Compatibility additions must not change the configured value");
            }
        } finally {
            Constants.setString("allowAdminUrls", original);
        }
    }

    /** Compatibility additions must still reject login requests from an untrusted referrer. */
    @Test
    void loginEndpointCompatibilityRetainsReferrerChecks() throws Exception {
        String originalUrls = Constants.getString("allowAdminUrls");
        String originalReferrers = Constants.getString("xsrfReferers");
        try (MockedStatic<Adminlog> audit = mockStatic(Adminlog.class)) {
            Constants.setString("allowAdminUrls", "^/admin/logon/$");
            Constants.setString("xsrfReferers", "localhost");
            for (String path : new String[] { "/admin/logon/device/", "/admin/logon/location/" }) {
                assertTrue(isAdminUrlAccessible(path, "POST", "http://localhost/admin/logon/"));
                assertFalse(isAdminUrlAccessible(path, "POST", "https://untrusted.example/"));
            }
        } finally {
            Constants.setString("allowAdminUrls", originalUrls);
            Constants.setString("xsrfReferers", originalReferrers);
        }
    }

    private boolean isAdminUrlAccessible(String path, String method, String referrer) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI(path);
        request.setMethod(method);
        request.addHeader("Referer", referrer);
        return (Boolean) checkAccessToAdminMethod.invoke(new PathFilter(), path, request, new MockHttpServletResponse());
    }

    /** Log-level changes, performance details and cache bypass require a debug IP and a trusted Referer. */
    @ParameterizedTest
    @CsvSource({
        "192.0.2.5, https://trusted.example/admin/, trusted.example, 1",
        "192.0.2.50, https://trusted.example/admin/, trusted.example, 0",
        "192.0.2.5, , trusted.example, 0",
        "192.0.2.5, '   ', trusted.example, 0",
        "192.0.2.5, https://untrusted.example/, trusted.example, 0",
        "192.0.2.5, invalid, 'trusted.example, ,other.example', 0",
        "192.0.2.5, https://trusted.example/admin/, '', 0",
        "192.0.2.5, https://trusted.example/admin/, -, 0"
    })
    void diagnosticsRequireDebugAddressAndTrustedReferer(
            String remoteIp, String referer, String xsrfReferers, int expectedChanges) throws Exception {
        String path = "/catalog/diagnostic-settings.html";
        var request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        request.setRemoteAddr(remoteIp);
        request.setParameter("_logLevel", "debug");
        request.setParameter("_writePerfStat", "true");
        request.setParameter("_disableCache", "true");
        if (referer != null) request.addHeader("Referer", referer);
        var response = new MockHttpServletResponse();
        var chain = mock(FilterChain.class);

        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var logs = mockStatic(Logger.class);
             var audit = mockStatic(Adminlog.class);
             var documents = mockStatic(DocDB.class);
             var redirects = mockStatic(DomainRedirectDB.class)) {
            config.when(() -> Constants.getString("serverMonitoringEnableIPs")).thenReturn("192.0.2.50");
            config.when(() -> Constants.getString("serverDebugEnableIPs")).thenReturn("192.0.2.5");
            config.when(() -> Constants.getString("xsrfReferers")).thenReturn(xsrfReferers);
            documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));

            new PathFilter().doFilter(request, response, chain);

            logs.verify(() -> Logger.setWJLogLevel("debug"), times(expectedChanges));
            boolean allowed = expectedChanges == 1;
            assertEquals(allowed, MonitoringManager.isWritePerfStatEnabled(request));
            assertEquals(allowed, MonitoringManager.isCacheBypassEnabled(request));
            verify(chain).doFilter(request, response);
        }
    }

    @Test
    void defaultXsrfReferersAllowOnlyExpectedPixlrAndGoogleDomains() {
        String referers = Constants.getString("xsrfReferers");
        assertFalse(referers.contains("%pixlr.com"));
        assertFalse(referers.contains("%.google.%"));
        assertTrue(isTrustedReferer("localhost"));
        assertAllowedAndRejectedReferers();
    }

    @Test
    void legacyXsrfReferersAreExpandedOnlyForTheCurrentCheck() {
        String original = Constants.getString("xsrfReferers");
        String legacy = " %pixlr.com ,client.example, %.google.% ";
        try {
            Constants.setString("xsrfReferers", legacy);
            assertAllowedAndRejectedReferers();
            assertTrue(isTrustedReferer("client.example"));
            assertEquals(legacy, Constants.getString("xsrfReferers"));
        } finally {
            Constants.setString("xsrfReferers", original);
        }
    }

    @Test
    void customXsrfReferersDoNotInheritExtraDomains() {
        String original = Constants.getString("xsrfReferers");
        try (MockedStatic<Adminlog> log = mockStatic(Adminlog.class)) {
            Constants.setString("xsrfReferers", "%pixlr.com.example,%.google.sk");
            assertTrue(isTrustedReferer("editor.pixlr.com.example"));
            assertTrue(isTrustedReferer("www.google.sk"));
            assertFalse(isTrustedReferer("pixlr.com"));
            assertFalse(isTrustedReferer("www.google.cz"));
        } finally {
            Constants.setString("xsrfReferers", original);
        }
    }

    private void assertAllowedAndRejectedReferers() {
        assertTrue(isTrustedReferer("pixlr.com"));
        assertTrue(isTrustedReferer("editor.pixlr.com"));
        for (String suffix : new String[]{"com", "sk", "cz", "at", "hu", "pl", "de", "com.ua"}) {
            assertTrue(isTrustedReferer("www.google." + suffix), suffix);
        }
        try (MockedStatic<Adminlog> log = mockStatic(Adminlog.class)) {
            assertFalse(isTrustedReferer("evilpixlr.com"));
            assertFalse(isTrustedReferer("x.google.attacker.example"));
            assertFalse(isTrustedReferer("www.google.fr"));
        }
    }

    private boolean isTrustedReferer(String host) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/test/");
        request.addHeader("Referer", "https://" + host + "/");
        return PathFilter.checkWebAccess(request, request.getRequestURI());
    }

    // --- Tests for isPathBlocked ---

    @Test
    void testIsPathBlocked_NullPath() throws Exception {
        assertFalse((Boolean) isPathBlockedMethod.invoke(null, (String) null),
            "null path should not be blocked");
    }

    @Test
    void testIsPathBlocked_EmptyPath() throws Exception {
        assertFalse((Boolean) isPathBlockedMethod.invoke(null, ""),
            "empty path should not be blocked");
    }

    @Test
    void testIsPathBlocked_NormalPathsNotBlocked() throws Exception {
        assertFalse((Boolean) isPathBlockedMethod.invoke(null, "/admin/documents/"),
            "Normal admin path should not be blocked");
        assertFalse((Boolean) isPathBlockedMethod.invoke(null, "/showdoc.do?docid=123"),
            "Normal document path should not be blocked");
        assertFalse((Boolean) isPathBlockedMethod.invoke(null, "/components/gallery/"),
            "Normal component path should not be blocked");
    }

    @Test
    void testIsPathBlocked_WhenBlockedPathsConfigured() throws Exception {
        // Set blocked paths via Constants
        Constants.setString("pathFilterBlockedPaths", ".git,.env,wp-config");

        try {
            assertTrue((Boolean) isPathBlockedMethod.invoke(null, "/admin/.git/HEAD"),
                "Path containing .git should be blocked");
            assertTrue((Boolean) isPathBlockedMethod.invoke(null, "/.env"),
                "Path containing .env should be blocked");

            assertFalse((Boolean) isPathBlockedMethod.invoke(null, "/admin/documents/"),
                "Normal path should not be blocked");
        } finally {
            PathFilter.resetBlockedPaths();
        }
    }

    // --- Tests for isPathSafe ---

    @Test
    void testIsPathSafe_NullPath() throws Exception {
        assertTrue((Boolean) isPathSafeMethod.invoke(null, (String) null),
            "null path should be considered safe");
    }

    @Test
    void testIsPathSafe_EmptyPath() throws Exception {
        assertTrue((Boolean) isPathSafeMethod.invoke(null, ""),
            "empty path should be considered safe");
    }

    @Test
    void testIsPathSafe_NormalPaths() throws Exception {
        assertTrue((Boolean) isPathSafeMethod.invoke(null, "/admin/documents/"),
            "Normal path should be safe");
        assertTrue((Boolean) isPathSafeMethod.invoke(null, "/showdoc.do?docid=123"),
            "Normal query string path should be safe");
        assertTrue((Boolean) isPathSafeMethod.invoke(null, "/components/gallery/image.jpg"),
            "Normal component path should be safe");
    }

    @Test
    void testIsPathSafe_PathWithSingleQuoteBlocked() throws Exception {
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/admin/doc'"),
            "Path with single quote should be blocked");
    }

    @Test
    void testIsPathSafe_PathWithDoubleQuoteBlocked() throws Exception {
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/admin/doc\""),
            "Path with double quote should be blocked");
    }

    @Test
    void testIsPathSafe_PathWithCarriageReturnBlocked() throws Exception {
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/admin/doc\r"),
            "Path with carriage return should be blocked");
    }

    @Test
    void testIsPathSafe_PathWithNewLineBlocked() throws Exception {
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/admin/doc\n"),
            "Path with newline should be blocked");
    }

    @Test
    void testIsPathSafe_CRLFAttackPatternsBlocked() throws Exception {
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/admin/doc%0D"),
            "Path with %0D should be blocked (CRLF attack)");
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/admin/doc%0A"),
            "Path with %0A should be blocked (CRLF attack)");
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/admin/doc%0d"),
            "Path with %0d should be blocked (CRLF attack)");
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/admin/doc%0a"),
            "Path with %0a should be blocked (CRLF attack)");
    }

    @Test
    void testIsPathSafe_PathTraversalBlocked() throws Exception {
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/admin/../../etc/passwd"),
            "Path traversal with ../ should be blocked");
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/files/.."),
            "The final parent directory segment should also be blocked");
    }

    /** Path checks decode unreserved ASCII and preserve the spelling of the other URL escapes. */
    @ParameterizedTest
    @CsvSource({
        "/%63atalog/, /catalog/",
        "/%63atalog/Price%2dList%2Epdf, /catalog/Price-List.pdf",
        "/%63atalog/cena%2B%C4%BE%2b.pdf, /catalog/cena%2B%C4%BE%2b.pdf",
        "/%63atalog/a%2Fb%3Bc%2564%20.pdf, /catalog/a%2Fb%3Bc%2564%20.pdf",
        "/catalog/year=2026.html, /catalog/year=2026.html"
    })
    void normalizesOnlyUnreservedAsciiForPathChecks(String requestedPath, String expected) throws Exception {
        Method normalize = PathFilter.class.getDeclaredMethod("normalizePathForChecks", String.class);
        normalize.setAccessible(true);

        assertEquals(expected, normalize.invoke(null, requestedPath));
    }

    /** Both header filters apply the same rules to equivalent URLs while keeping the requested path. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void appliesHeadersToEquivalentPaths(boolean originAllowed) throws Exception {
        String path = "/catalog/icon.svg";
        String allowedOrigin = "https://allowed.example";
        String origin = originAllowed ? allowedOrigin : "https://unlisted.example";
        String svgPolicy = "default-src 'none'";
        var requestBean = new RequestBean();
        requestBean.setHeaderOrigin(origin);

        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var encoding = mockStatic(SetCharacterEncodingFilter.class, CALLS_REAL_METHODS);
             var docs = mockStatic(DocDB.class);
             var redirects = mockStatic(DomainRedirectDB.class)) {
            config.when(() -> Constants.getString("responseHeaders")).thenReturn("/catalog/:X-Test-Header:matched");
            config.when(() -> Constants.getString("xRobotsTagUrls")).thenReturn("/catalog/*.svg");
            config.when(() -> Constants.getStringExecuteMacro("xRobotsTagValue")).thenReturn("noindex");
            config.when(() -> Constants.getString("accessControlAllowOriginUrls")).thenReturn("/catalog/*.svg");
            config.when(() -> Constants.getString("accessControlAllowedOrigins")).thenReturn(allowedOrigin);
            config.when(() -> Constants.getStringExecuteMacro("accessControlAllowOriginValue")).thenReturn(allowedOrigin);
            config.when(() -> Constants.getStringExecuteMacro("accessControlAllowMethods")).thenReturn("GET,OPTIONS");
            config.when(() -> Constants.getStringExecuteMacro("contentSecurityPolicySvg")).thenReturn(svgPolicy);
            config.when(() -> Constants.getString("contentSecurityPolicy")).thenReturn("default-src 'self'");
            encoding.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(requestBean);
            docs.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            PathFilter.resetResponseHeaders();

            for (String url : List.of(path, "/%63atalog/icon.sv%67")) {
                var request = new MockHttpServletRequest("GET", "/cms" + url);
                request.setContextPath("/cms");
                request.setServletPath(path);
                request.addHeader("Origin", origin);

                var commonHeaders = new MockHttpServletResponse();
                SetCharacterEncodingFilter.setCommonHeaders(commonHeaders, request);
                assertEquals(svgPolicy, commonHeaders.getHeader("Content-Security-Policy"), url);

                var pathHeaders = new MockHttpServletResponse();
                var chain = mock(FilterChain.class);
                new PathFilter().doFilter(request, pathHeaders, chain);
                verify(chain).doFilter(request, pathHeaders);
                assertEquals("matched", pathHeaders.getHeader("X-Test-Header"), url);
                assertEquals("noindex", pathHeaders.getHeader("X-Robots-Tag"), url);
                assertEquals(url, PathFilter.getOrigPath(request));

                for (MockHttpServletResponse response : List.of(commonHeaders, pathHeaders)) {
                    assertEquals(originAllowed ? allowedOrigin : null, response.getHeader("Access-Control-Allow-Origin"), url);
                    assertEquals(originAllowed ? "GET,OPTIONS" : null, response.getHeader("Access-Control-Allow-Methods"), url);
                }

                SetCharacterEncodingFilter.setCommonHeaders(pathHeaders, request);
                assertEquals(svgPolicy, pathHeaders.getHeader("Content-Security-Policy"), url);
            }
        } finally {
            PathFilter.resetResponseHeaders();
        }
    }

    static Stream<Arguments> blockedUrls() {
        Stream.Builder<Arguments> cases = Stream.builder();
        cases.add(Arguments.of("/catalog/document.pdf", "/%63atalog/document.pdf", "/catalog/document.pdf"));
        for (String path : List.of("/rest/v1/documents/50124", "/rest/v1/headless/navigation")) {
            String rule = path.substring(0, path.lastIndexOf('/'));
            String alias = PublicRestPaths.legacyPath(path);
            cases.add(Arguments.of(PublicRestPaths.legacyPath(rule), path, path));
            cases.add(Arguments.of(rule, alias, alias));
        }
        return cases.build();
    }

    /** The filter matches the configured rule and keeps the requested URL for its callers. */
    @ParameterizedTest
    @MethodSource("blockedUrls")
    void appliesBlockedPathRuleWithoutChangingOriginalUrl(String blocked, String url, String servletPath) throws Exception {
        String configuredPaths = Constants.getString("pathFilterBlockedPaths");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", url);
        request.setServletPath(servletPath);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        try {
            Constants.setString("pathFilterBlockedPaths", blocked);
            PathFilter.resetBlockedPaths();

            new PathFilter().doFilter(request, response, chain);

            assertEquals(404, response.getStatus());
            assertEquals(request.getRequestURI(), PathFilter.getOrigPath(request));
            verifyNoInteractions(chain);
        } finally {
            Constants.setString("pathFilterBlockedPaths", configuredPaths);
            PathFilter.resetBlockedPaths();
        }
    }

    /** Both mappings enforce the same CSRF rule, whichever spelling is configured. */
    @Test
    void retainsConfiguredCsrfRequirement() throws Exception {
        String path = "/rest/v1/headless/news";
        List<String> urls = List.of(path, PublicRestPaths.legacyPath(path));
        String oldRules = Constants.getString("csrfRequiredUrls");
        try {
            Method check = PathFilter.class.getDeclaredMethod("checkCSRFToken", String.class, String.class, HttpServletRequest.class);
            check.setAccessible(true);
            for (String rule : urls) {
                Constants.setString("csrfRequiredUrls", rule + "!");
                for (String url : urls) {
                    assertFalse((Boolean) check.invoke(new PathFilter(), url, url, new MockHttpServletRequest("POST", url)));
                }
            }
        } finally {
            Constants.setString("csrfRequiredUrls", oldRules);
        }
    }

    /** Direct component calls are rejected for both spellings of the same path. */
    @ParameterizedTest
    @ValueSource(strings = { "/components/path-filter-fixture/view.jsp", "/%63omponents/path-filter-fixture/view.jsp" })
    void rejectsDirectComponentCalls(String requestedPath) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", requestedPath);
        request.setServletPath("/components/path-filter-fixture/view.jsp");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        try (MockedStatic<Adminlog> audit = mockStatic(Adminlog.class)) {
            new PathFilter().doFilter(request, response, chain);
            assertEquals(403, response.getStatus());
            verifyNoInteractions(chain);
        }
    }

    /** A legacy project exception must still respect the administration restriction. */
    @Test
    void retiredAnswerPageRequiresAdminAccess() {
        String path = "/components/qa/admin_answer.jsp";
        String original = Constants.getString("componentsDirectCallExceptions");
        try (var audit = mockStatic(Adminlog.class)) {
            Constants.setString("componentsDirectCallExceptions", path + "!");
            assertFalse(PathFilter.checkWebAccess(new MockHttpServletRequest("GET", path), path));
        } finally {
            Constants.setString("componentsDirectCallExceptions", original);
        }
    }

    /** A virtual page is looked up by its normalized path while links can use the original URL. */
    @Test
    void looksUpVirtualPageByNormalizedPath() throws Exception {
        String path = "/archiv/~rok.html";
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/archiv/%7Erok.html");
        request.setServletPath(path);
        MockHttpServletResponse response = new MockHttpServletResponse();
        DocDB docDB = mock(DocDB.class);

        try (MockedStatic<DocDB> documents = mockStatic(DocDB.class)) {
            documents.when(DocDB::getInstance).thenReturn(docDB);
            documents.when(() -> DocDB.getDomain(request)).thenReturn("localhost");

            new PathFilter().doFilter(request, response, mock(FilterChain.class));

            verify(docDB).getVirtualPathDocId(path, "localhost");
            assertEquals(request.getRequestURI(), PathFilter.getOrigPath(request));
        }
    }

    /** A submitted action can only forward the request to the public login handler. */
    @ParameterizedTest
    @CsvSource({ "/usrlogon.do, /usrlogon.struts", "/sample-public-action.do,", "'/usrlogon.do '," })
    void forwardsOnlyTheExactPublicLoginAction(String action, String expectedForward) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/showdoc.do");
        request.setServletPath("/showdoc.do");
        request.addHeader("Referer", "http://localhost/showdoc.do");
        request.setParameter("doShowdocAction", action);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        new PathFilter().doFilter(request, response, chain);

        assertEquals(expectedForward, response.getForwardedUrl());
        if (expectedForward == null) verify(chain).doFilter(request, response);
        else verifyNoInteractions(chain);
    }

    /** A single redirect fixes dots, repeated slashes, or both, and preserves the context and query. */
    @ParameterizedTest
    @ValueSource(strings = { "/cms/files/price%20list%2ev2%2Epdf", "/cms/files//price%20list.v2.pdf",
        "/cms//files//////price%20list%2ev2%2Epdf" })
    void redirectsToNormalizedPath(String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setContextPath("/cms");
        request.setQueryString("version=1%2E0&folder=a//b");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        new PathFilter().doFilter(request, response, chain);

        assertEquals(302, response.getStatus());
        assertEquals("/cms/files/price%20list.v2.pdf?version=1%2E0&folder=a//b", response.getHeader("Location"));
        verifyNoInteractions(chain);
    }

    /** Other methods and unsafe redirect targets must stop at the filter. */
    @ParameterizedTest
    @CsvSource({ "POST, /files/document%2epdf", "HEAD, /files/document%2epdf", "PUT, /files/document%2epdf",
        "POST, /files//document.pdf", "POST, /files//document%2epdf", "GET, /files//%2e/document.pdf",
        "GET, /files/.%2E", "GET, //example.org/document%2Epdf", "GET, /files/price%09list%2Epdf" })
    void rejectsUnsafePathRedirects(String method, String path) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        try (MockedStatic<Adminlog> audit = mockStatic(Adminlog.class)) {
            new PathFilter().doFilter(new MockHttpServletRequest(method, path), response, chain);
        }
        assertEquals(403, response.getStatus());
        assertNull(response.getHeader("Location"));
        verifyNoInteractions(chain);
    }

    @Test
    void testIsPathSafe_BackslashBlocked() throws Exception {
        assertFalse((Boolean) isPathSafeMethod.invoke(null, "/admin/doc\\file"),
            "Path with backslash should be blocked");
    }

    // --- Tests for JSP/Jasper files under upload roots ---

    @Test
    void testIsUploadPathBlocked_BlocksJSPFamily() throws Exception {
        String[] uploadRoots = { "/images/", "/files/", "/shared/" };

        for (String uploadRoot : uploadRoots) {
            for (String extension : JSP_FILE_EXTENSIONS) {
                String path = uploadRoot + "shell." + extension;
                assertTrue((Boolean) isUploadPathBlockedMethod.invoke(null, path),
                    path + " should be blocked");
            }
        }

        assertTrue((Boolean) isUploadPathBlockedMethod.invoke(null, "/files/shell.JsPx"),
            "JSP-family checks should be case-insensitive");
    }

    @Test
    void testIsUploadPathBlocked_DoesNotBlockOtherFileTypes() throws Exception {
        assertFalse((Boolean) isUploadPathBlockedMethod.invoke(null, "/images/photo.jpg"));
        assertFalse((Boolean) isUploadPathBlockedMethod.invoke(null, "/files/download.png"));
        assertFalse((Boolean) isUploadPathBlockedMethod.invoke(null, "/shared/application.css"));
        assertFalse((Boolean) isUploadPathBlockedMethod.invoke(null, "/components/shell.txt"));
    }

    @Test
    void testIsUploadPathBlocked_PreservesDirectoryBlocking() throws Exception {
        assertTrue((Boolean) isUploadPathBlockedMethod.invoke(null, "/images/gallery/"));
        assertTrue((Boolean) isUploadPathBlockedMethod.invoke(null, "/files/docs/"));
        assertTrue((Boolean) isUploadPathBlockedMethod.invoke(null, "/shared/data/"));
    }

    @Test
    void testIsUploadRequestBlocked_UsesDecodedServletPath() throws Exception {
        assertTrue((Boolean) isUploadRequestBlockedMethod.invoke(
            null, "/files/shell%2ejspx", "/files/shell.jspx"),
            "The decoded servlet path should block an encoded JSPX extension");
        assertFalse((Boolean) isUploadRequestBlockedMethod.invoke(
            null, "/files/document%2epdf", "/files/document.pdf"),
            "The extension check must distinguish PDF from a forbidden file type");
    }

    // --- Tests for resetBlockedPaths ---

    @Test
    void testResetBlockedPaths_ClearsConfiguration() {
        // Set blocked paths
        Constants.setString("pathFilterBlockedPaths", ".git,.env");

        // Reset
        PathFilter.resetBlockedPaths();

        // The reset simply clears the cached array - verify it doesn't throw
        assertDoesNotThrow(PathFilter::resetBlockedPaths,
            "resetBlockedPaths should not throw");
    }

    @ParameterizedTest
    @CsvSource({
        "GET,file,1,,false,false",
        "GET,file,1,Trident/7.0,false,false",
        "GET,file,1,,true,true",
        "GET,file,0,,false,false",
        "POST,file,1,,false,false",
        "GET,put,1,,false,false",
        "GET,mkfile,1,,false,false",
        "GET,mkdir,1,,false,false",
        "GET,rm,1,,false,false",
        "GET,zipdl,1,,false,false",
        "GET,zipdl,1,,true,true",
        "POST,put,1,,false,false",
        "POST,put,0,,true,true"
    })
    void elfinderRequiresTrustedReferer(String method, String command, String download, String userAgent,
                                       boolean sameOrigin, boolean allowed) throws Exception {
        String path = "/admin/elfinder-connector/";
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        request.setParameter("cmd", command);
        request.setParameter("download", download);
        if (userAgent != null) request.addHeader("User-Agent", userAgent);
        if (sameOrigin) request.addHeader("Referer", "http://localhost/admin/v9/files/index/");
        Identity user = new Identity();
        user.setAdmin(true);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        try (MockedStatic<Adminlog> log = mockStatic(Adminlog.class)) {
            filterWithoutDomainRedirects(request, response, chain);
        }

        if (allowed) {
            assertEquals(200, response.getStatus());
            assertNull(response.getForwardedUrl());
            verify(chain).doFilter(request, response);
        } else {
            assertEquals(403, response.getStatus());
            assertEquals("/403.jsp", response.getForwardedUrl());
            verifyNoInteractions(chain);
        }
    }

    @ParameterizedTest
    @CsvSource({
        "/files/admin/example.js,/files/admin/example.js.jsp,404,/404.jsp",
        "/images/admin/example.html,/images/admin/example.html.jsp,404,/404.jsp",
        "/shared/admin/example.js,/shared/admin/example.js.jsp,404,/404.jsp",
        "/sh%61red/admin/example.js,/shared/admin/example.js.jsp,404,/404.jsp",
        "/legacy-autotest/example.php,/legacy-autotest/example.jsp,200,",
        "/legacy-autotest/example.asp,/legacy-autotest/example.jsp,200,",
        "/admin/scripts/jquery.js,/admin/scripts/jquery.js.jsp,200,/admin/scripts/jquery.js.jsp"
    })
    void jspAliasRouting(String path, String target, int status, String expected, @TempDir Path root) throws Exception {
        String previous = System.getProperty("webjetTestBasepath");
        try {
            System.setProperty("webjetTestBasepath", root.toString());
            Path placeholder = root.resolve(target.substring(1));
            Files.createDirectories(placeholder.getParent());
            Files.createFile(placeholder);
            MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
            request.setServletPath(URI.create(path).getPath());
            if (path.startsWith("/admin/")) {
                Identity user = new Identity();
                user.setAdmin(true);
                request.getSession().setAttribute(Constants.USER_KEY, user);
            }
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);
            filterWithoutDomainRedirects(request, response, chain);
            assertEquals(status, response.getStatus());
            assertEquals(expected, response.getForwardedUrl());
            if (expected == null) verify(chain).doFilter(request, response);
            else verifyNoInteractions(chain);
        } finally {
            if (previous == null) System.clearProperty("webjetTestBasepath");
            else System.setProperty("webjetTestBasepath", previous);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/legacy-autotest/example.php", "/legacy-autotest/example.asp"})
    void legacyVirtualPathsForwardToExistingPage(String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        int originalLinkType = Constants.getInt("linkType");
        boolean originalForward = Constants.getBoolean("forwardVirtualPath");
        try (MockedStatic<DocDB> docs = mockStatic(DocDB.class)) {
            // Exercise the extension-specific rule with general forwarding disabled.
            Constants.setInt("linkType", Constants.LINK_TYPE_DOCID);
            Constants.setBoolean("forwardVirtualPath", false);
            DocDB db = mock(DocDB.class);
            docs.when(DocDB::getInstance).thenReturn(db);
            docs.when(() -> DocDB.getDomain(request)).thenReturn("localhost");
            when(db.getVirtualPathDocId(path, "localhost")).thenReturn(42);
            when(db.getDocLink(42, request)).thenReturn(path);

            filterWithoutDomainRedirects(request, response, chain);

            assertEquals(200, response.getStatus());
            assertEquals("42", request.getAttribute("docid"));
            assertEquals("/showdoc.do?docid=42", response.getForwardedUrl());
            verifyNoInteractions(chain);
        } finally {
            Constants.setInt("linkType", originalLinkType);
            Constants.setBoolean("forwardVirtualPath", originalForward);
        }
    }

    private void filterWithoutDomainRedirects(MockHttpServletRequest request, MockHttpServletResponse response,
                                              FilterChain chain) throws Exception {
        // translate() returns null without initializing the JPA redirect table.
        try (MockedStatic<DomainRedirectDB> redirects = mockStatic(DomainRedirectDB.class)) {
            new PathFilter().doFilter(request, response, chain);
        }
    }

    @Test
    void historyDownloadPassesSessionUserToSecuredOverloadAndReturns404WhenRejected() throws Exception {
        String path = "/images/file-history-security-test-does-not-exist/file.txt";
        int historyId = 987654321;
        Identity user = new Identity();
        user.setAdmin(true);
        user.setWritableFolders("/images/*");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI(path);
        request.addHeader("Referer", "http://localhost/admin/v9/elfinder/");
        request.setParameter("fHistoryId", String.valueOf(historyId));
        request.getSession().setAttribute(Constants.USER_KEY, user);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        try (MockedStatic<FileHistoryDB> history = mockStatic(FileHistoryDB.class)) {
            history.when(() -> FileHistoryDB.sendFileFromHistory(path, historyId, user, response))
                .thenReturn(false);

            filterWithoutDomainRedirects(request, response, chain);

            assertEquals(404, response.getStatus());
            history.verify(() -> FileHistoryDB.sendFileFromHistory(path, historyId, user, response));
            verifyNoInteractions(chain);
        }
    }
}
