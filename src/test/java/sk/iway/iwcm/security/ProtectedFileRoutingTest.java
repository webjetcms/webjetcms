package sk.iway.iwcm.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalAnswers.answerVoid;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletMapping;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.components.domainRedirects.DomainRedirectDB;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GetProtectedFileServlet;
import sk.iway.iwcm.doc.ProtectedFileAccess;
import sk.iway.iwcm.filebrowser.EditForm;
import sk.iway.iwcm.io.FileCache;
import sk.iway.iwcm.stat.StatDB;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;

/** Checks deployment mappings and routes protected downloads through the filter and servlet using mock requests. */
class ProtectedFileRoutingTest {

    /**
     * Verifies that the path after the alias retains its case and separators.
     * @param path decoded request path
     * @param expected path used for permission checks
     */
    @ParameterizedTest
    @CsvSource({
        "/FILES/Shop/Protected/users/Anna/Invoice.PDF, /files/protected/users/Anna/Invoice.PDF",
        "/files/shop/protected/, /files/protected/",
        "/files/shop/protected, /files/shop/protected",
        "/files/protected/protected/note.txt, /files/protected/protected/note.txt",
        "/files/shop/public/catalog.pdf, /files/shop/public/catalog.pdf"
    })
    void mapsAliasForPermissionChecks(String path, String expected) {
        try (var config = mockStatic(Constants.class)) {
            config.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
            assertEquals(expected, ProtectedFileAccess.removeDomainAlias(path));
        }
    }

    /** Checks the filter and named servlet registration used by direct downloads. */
    @Test
    void registersProtectedDownloadRoutes() throws Exception {
        var descriptor = DocumentBuilderFactory.newDefaultInstance().newDocumentBuilder()
                .parse(Path.of("src/main/webapp/WEB-INF/web.xml").toFile());
        var xpath = XPathFactory.newInstance().newXPath();
        assertEquals(PathFilter.class.getName(), xpath.evaluate("//filter[filter-name='Virtual Path Filter']/filter-class", descriptor));
        assertEquals("/*", xpath.evaluate("//filter-mapping[filter-name='Virtual Path Filter']/url-pattern", descriptor));
        assertEquals(GetProtectedFileServlet.class.getName(), xpath.evaluate("//servlet[servlet-name='GetProtectedFile']/servlet-class", descriptor));
        assertEquals("/files/protected/*", xpath.evaluate("//servlet-mapping[servlet-name='GetProtectedFile']/url-pattern", descriptor));
    }

    /** Exercises the named forward with a real file, including the anonymous login and denial responses. */
    @ParameterizedTest
    @CsvSource({"site, anna, 200", "site, , 200", "site, bea, 403", "other, anna, 404"})
    void routesDirectAliasDownloads(String alias, String login, int status, @TempDir Path root) throws Exception {
        String path = "/files/" + alias + "/protected/users/anna/sample file.js";
        Path file = root.resolve(path.substring(1));
        Files.createDirectories(file.getParent());
        Files.writeString(file, "sample file");
        var context = new MockServletContext(root.toUri().toString());
        var dispatcher = mock(RequestDispatcher.class);
        var servlet = new GetProtectedFileServlet();
        doAnswer(answerVoid((ServletRequest req, ServletResponse res) -> servlet.service(req, res)))
                .when(dispatcher).forward(any(), any());
        context.registerNamedDispatcher("GetProtectedFile", dispatcher);

        var request = new MockHttpServletRequest(context, "GET", "/cms" + path.replace(" ", "%20"));
        request.setContextPath("/cms");
        request.setServletPath(path);
        if (login != null) {
            var user = new Identity();
            user.setLoginName(login);
            request.getSession().setAttribute(Constants.USER_KEY, user);
        }
        var response = new MockHttpServletResponse();
        var chain = mock(FilterChain.class);
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var docs = mockStatic(DocDB.class);
             var aliases = mockStatic(MultiDomainFilter.class);
             var redirects = mockStatic(DomainRedirectDB.class)) {
            config.when(Constants::getServletContext).thenReturn(context);
            config.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
            docs.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            docs.when(() -> DocDB.getDomain(request)).thenReturn("site.example");
            aliases.when(() -> MultiDomainFilter.getDomainAlias("site.example")).thenReturn("site");
            new PathFilter().doFilter(request, response, chain);
        }
        verifyNoInteractions(chain);
        assertEquals(status, response.getStatus());
        if (login == null) {
            assertEquals("/components/user/logon.jsp?permsDenied=true", response.getForwardedUrl());
            assertEquals(path.replace(" ", "%20"), request.getSession().getAttribute("afterLogonRedirect"));
        }
        boolean served = login != null && status == 200;
        assertEquals(served ? "sample file" : "", response.getContentAsString());
        if (served) assertTrue(response.getHeader("Cache-Control").contains("no-store"));
    }

    /** Ordinary paths and alias-shaped paths on single-domain installations continue along the filter chain. */
    @ParameterizedTest
    @CsvSource({"true, /files/site/public/sample.txt", "false, /files/site/protected/sample.txt"})
    void delegatesOrdinaryPaths(boolean multiDomain, String path) throws Exception {
        var request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        var chain = new MockFilterChain();
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var docs = mockStatic(DocDB.class);
             var redirects = mockStatic(DomainRedirectDB.class)) {
            config.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(multiDomain);
            docs.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            new PathFilter().doFilter(request, new MockHttpServletResponse(), chain);
        }
        assertSame(request, chain.getRequest());
    }

    /** Checks that the filter and download servlet record the same document once per request. */
    @Test
    void recordsOneViewPerProtectedDownloadRequest(@TempDir Path root) throws Exception {
        String path = "/files/protected/sample.pdf";
        int docId = 42;
        Path file = root.resolve(path.substring(1));
        Files.createDirectories(file.getParent());
        Files.writeString(file, "file content");
        var context = new MockServletContext(root.toUri().toString());
        var session = new MockHttpSession(context);
        var user = new Identity();
        session.setAttribute(Constants.USER_KEY, user);
        var mapping = mock(HttpServletMapping.class);
        when(mapping.getServletName()).thenReturn("GetProtectedFile");
        var docDB = mock(DocDB.class);
        var document = mock(DocDetails.class);
        when(docDB.getDocIdFromURLImpl(path + ".html", null)).thenReturn(docId);
        when(docDB.getBasicDocDetails(docId, false)).thenReturn(document);
        when(document.isAvailable()).thenReturn(true);

        Object previousPermissions = ReflectionTestUtils.getField(PathFilter.class, "passwordProtected");
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var docs = mockStatic(DocDB.class);
             var redirects = mockStatic(DomainRedirectDB.class);
             var stats = mockStatic(StatDB.class)) {
            config.when(Constants::getServletContext).thenReturn(context);
            docs.when(DocDB::getInstance).thenReturn(docDB);
            docs.when(() -> DocDB.canAccess(document, user, true)).thenReturn(true);
            ReflectionTestUtils.setField(PathFilter.class, "passwordProtected", Map.of());

            for (int i = 0; i < 2; i++) {
                var request = new MockHttpServletRequest(context, "GET", path);
                request.setServletPath("/files/protected");
                request.setPathInfo("/sample.pdf");
                request.setHttpServletMapping(mapping);
                request.setSession(session);
                var response = new MockHttpServletResponse();
                new PathFilter().doFilter(request, response, new MockFilterChain(new GetProtectedFileServlet()));

                assertEquals(200, response.getStatus());
                assertEquals("file content", response.getContentAsString());
                stats.verify(() -> StatDB.add(session, request, null, docId));
            }
            verify(docDB, times(4)).getDocIdFromURLImpl(path + ".html", null);
            docs.verify(() -> DocDB.canAccess(document, user, true), times(4));
        } finally {
            ReflectionTestUtils.setField(PathFilter.class, "passwordProtected", previousPermissions);
        }
    }

    /** Checks folder and indexed-document permissions before disk and cache reads. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void checksPermissionsBeforeReadingFileOrCache(boolean encodedDocumentKey, @TempDir Path root) throws Exception {
        String directory = "/files/Žiadosti+prílohy";
        String filePath = directory + "/sample.pdf";
        String url = new URI(null, null, filePath, null).toASCIIString();
        String documentKey = (encodedDocumentKey ? url : filePath) + ".html";
        Path file = root.resolve(filePath.substring(1));
        Files.createDirectories(file.getParent());
        Files.writeString(file, "file content");
        var context = new MockServletContext(root.toUri().toString());
        var permissions = new EditForm();
        permissions.setPasswordProtectedString("42");
        var docDB = mock(DocDB.class);
        var document = mock(DocDetails.class);
        when(docDB.getDocIdFromURLImpl(documentKey, null)).thenReturn(42);
        when(docDB.getBasicDocDetails(42, false)).thenReturn(document);
        when(document.isAvailable()).thenReturn(true);

        Object previousPermissions = ReflectionTestUtils.getField(PathFilter.class, "passwordProtected");
        Object previousCacheSeconds = ReflectionTestUtils.getField(PathFilter.class, "cacheStaticContentSeconds");
        Object previousCacheSuffixes = ReflectionTestUtils.getField(PathFilter.class, "cacheStaticContentSuffixes");
        boolean previousFileCache = FileCache.useFileCache();
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var docs = mockStatic(DocDB.class);
             var redirects = mockStatic(DomainRedirectDB.class);
             var stats = mockStatic(StatDB.class)) {
            config.when(Constants::getServletContext).thenReturn(context);
            config.when(() -> Constants.getBoolean("cacheStaticContentForAdmin")).thenReturn(true);
            docs.when(DocDB::getInstance).thenReturn(docDB);
            docs.when(() -> DocDB.canAccess(eq(document), any(), eq(true))).thenReturn(true);
            ReflectionTestUtils.setField(PathFilter.class, "passwordProtected", Map.of(directory, permissions));
            ReflectionTestUtils.setField(PathFilter.class, "cacheStaticContentSeconds", 60);
            ReflectionTestUtils.setField(PathFilter.class, "cacheStaticContentSuffixes", new String[]{".pdf"});
            FileCache.setUseFileCache(true);

            assertDirectoryDownloadDenied(context, url);
            assertFalse(FileCache.isInCache(filePath));
            var fromDisk = downloadFromDirectory(context, url, filePath, "42");
            assertEquals(200, fromDisk.getStatus());
            assertEquals("file content", fromDisk.getContentAsString());
            assertTrue(FileCache.isInCache(filePath));

            FileCache.setObject(filePath, "cached content".getBytes(StandardCharsets.UTF_8));
            var fromCache = downloadFromDirectory(context, url, filePath, "42");
            assertEquals(200, fromCache.getStatus());
            assertEquals("cached content", fromCache.getContentAsString());
            assertDirectoryDownloadDenied(context, url);

            ReflectionTestUtils.setField(PathFilter.class, "passwordProtected", Map.of());
            docs.when(() -> DocDB.canAccess(eq(document), any(), eq(true))).thenReturn(false);
            var denied = downloadFromDirectory(context, url, filePath, "43");
            assertEquals(403, denied.getStatus());
            assertEquals("", denied.getContentAsString());

            verify(docDB, atLeastOnce()).getDocIdFromURLImpl(documentKey, null);
        } finally {
            Cache.getInstance().removeObject(FileCache.FILE_CACHE_PREFIX + filePath + file.toFile().lastModified(), false);
            FileCache.setUseFileCache(previousFileCache);
            ReflectionTestUtils.setField(PathFilter.class, "cacheStaticContentSuffixes", previousCacheSuffixes);
            ReflectionTestUtils.setField(PathFilter.class, "cacheStaticContentSeconds", previousCacheSeconds);
            ReflectionTestUtils.setField(PathFilter.class, "passwordProtected", previousPermissions);
        }
    }

    private void assertDirectoryDownloadDenied(MockServletContext context, String url) throws Exception {
        var nonMember = downloadFromDirectory(context, url, URI.create(url).getPath(), "43");
        assertEquals(403, nonMember.getStatus());
        assertEquals("", nonMember.getContentAsString());
        var anonymous = downloadFromDirectory(context, url, URI.create(url).getPath(), null);
        assertEquals("/components/user/logon.jsp?permsDenied=true", anonymous.getForwardedUrl());
        assertEquals("", anonymous.getContentAsString());
    }

    private MockHttpServletResponse downloadFromDirectory(MockServletContext context, String url, String filePath, String groups) throws Exception {
        var request = new MockHttpServletRequest(context, "GET", "/cms" + url);
        request.setContextPath("/cms");
        request.setServletPath(filePath);
        if (groups != null) {
            var user = new Identity();
            user.setUserGroupsIds(groups);
            request.getSession().setAttribute(Constants.USER_KEY, user);
        }
        var chain = mock(FilterChain.class);
        var response = new MockHttpServletResponse();
        new PathFilter().doFilter(request, response, chain);
        verifyNoInteractions(chain);
        return response;
    }
}
