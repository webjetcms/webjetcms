package sk.iway.iwcm.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.components.domainRedirects.DomainRedirectDB;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.io.FileHistoryDB;
import sk.iway.iwcm.test.BaseWebjetTest;

import java.lang.reflect.Method;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import jakarta.servlet.FilterChain;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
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
            "Safe encoded file extensions should remain accessible");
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
