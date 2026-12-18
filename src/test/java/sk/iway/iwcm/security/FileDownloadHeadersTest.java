package sk.iway.iwcm.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletMapping;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.DelegatingServletOutputStream;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.web.header.HeaderWriterFilter;
import org.springframework.security.web.header.writers.CacheControlHeadersWriter;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.common.MultipartFileSender;
import sk.iway.iwcm.components.domainRedirects.DomainRedirectDB;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GetProtectedFileServlet;
import sk.iway.iwcm.doc.PlannedAssetPaths;
import sk.iway.iwcm.editor.ThumbServlet;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;

/** Protected downloads retain cache protection, access checks and conditional response behavior. */
class FileDownloadHeadersTest {

    private static final String FILE_URL = "/files/protected/document.txt";
    private static final String PLANNED_FOLDER = PlannedAssetPaths.ROOT + "42/files/";
    private static final String PLANNED_FILE_URL = PLANNED_FOLDER + "a+b%20c.txt";
    private static final String CONTENT = "confidential document";

    @TempDir
    Path root;

    private ServletContext originalContext;
    private Path file;

    @BeforeEach
    void setUp() throws Exception {
        originalContext = Constants.getServletContext();
        Constants.setServletContext(new MockServletContext() {
            @Override
            public String getRealPath(String path) {
                return root.resolve(path.substring(1)).toString();
            }
        });
        file = root.resolve(FILE_URL.substring(1));
        Files.createDirectories(file.getParent());
        Files.writeString(file, CONTENT);
        Path plannedFile = root.resolve(PLANNED_FOLDER.substring(1)).resolve("a+b c.txt");
        Files.createDirectories(plannedFile.getParent());
        Files.writeString(plannedFile, CONTENT);
    }

    @AfterEach
    void tearDown() {
        Constants.setServletContext(originalContext);
    }

    /** Ordinary and planned files preserve cache headers for full, range and conditional requests. */
    @ParameterizedTest
    @CsvSource({
        "false, '', '', 200, confidential document",
        "false, Range, bytes=2-5, 206, nfid",
        "false, If-None-Match, document.txt, 304, ''",
        "true, '', '', 200, confidential document",
        "true, Range, bytes=2-5, 206, nfid",
        "true, If-None-Match, a+b c.txt, 304, ''"
    })
    void protectedDownloadsOverrideEarlierCacheHeaders(boolean planned, String header, String value, int status, String body)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", planned ? PLANNED_FILE_URL : FILE_URL);
        if (header.isEmpty() == false) request.addHeader(header, value);
        Identity user = new Identity();
        user.setAdmin(true);
        user.setWritableFolders("/files/");
        request.getSession().setAttribute(Constants.USER_KEY, user);
        request.getSession().setAttribute("afterLogonRedirect", "/original-destination/");

        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setHeader("Cache-Control", "max-age=3600");
        response.setHeader("Pragma", "");
        response.setDateHeader("Expires", System.currentTimeMillis() + 3600000);

        try (MockedStatic<DocDB> documents = mockStatic(DocDB.class)) {
            documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            new GetProtectedFileServlet().doGet(request, response);
            if (planned) documents.verifyNoInteractions();
        }

        assertEquals(status, response.getStatus());
        assertEquals(body, response.getContentAsString());
        assertEquals(planned ? "/original-destination/" : FILE_URL, request.getSession().getAttribute("afterLogonRedirect"));
        assertNull(response.getHeader("X-Robots-Tag"));
        assertNoCache(response);
    }

    /** Login returns to the requested file or thumbnail with its URL encoding and query intact. */
    @ParameterizedTest
    @ValueSource(strings = {"", "/thumb"})
    void preservesEncodedDownloadUrlForLogin(String prefix) throws Exception {
        String path = prefix + "/files/protected/ponuka%20%22jar%22%20%26%20leto.png";
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/cms" + path);
        request.setContextPath("/cms");
        request.setAttribute("path_filter_orig_path", path);
        request.setQueryString("w=30&h=20");
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (MockedStatic<DocDB> documents = mockStatic(DocDB.class)) {
            documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            if (prefix.isEmpty()) new GetProtectedFileServlet().doGet(request, response);
            else new ThumbServlet().doGet(request, response);
        }
        assertEquals("/components/user/logon.jsp?permsDenied=true", response.getForwardedUrl());
        assertEquals(path + "?w=30&h=20", request.getSession().getAttribute("afterLogonRedirect"));
    }

    /** Missing planned files and directories return an empty 404 without forwarding to the error page. */
    @ParameterizedTest
    @ValueSource(strings = {"missing.txt", ""})
    void plannedDownloadsRejectMissingFilesAndDirectories(String name) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", PLANNED_FOLDER + name);
        Identity user = new Identity();
        user.setAdmin(true);
        user.setWritableFolders("/files/");
        request.getSession().setAttribute(Constants.USER_KEY, user);
        request.getSession().setAttribute("afterLogonRedirect", "/original-destination/");
        MockHttpServletResponse response = new MockHttpServletResponse();

        try (MockedStatic<DocDB> documents = mockStatic(DocDB.class)) {
            new GetProtectedFileServlet().doGet(request, response);
            documents.verifyNoInteractions();
        }

        assertEquals(404, response.getStatus());
        assertEquals("", response.getContentAsString());
        assertNull(response.getForwardedUrl());
        assertEquals("/original-destination/", request.getSession().getAttribute("afterLogonRedirect"));
        assertNull(response.getHeader("X-Robots-Tag"));
        assertNoCache(response);
    }

    /** Unauthorized visitors receive the same private 404 for existing and missing planned files. */
    @ParameterizedTest
    @CsvSource({
        "anonymous, a+b%20c.txt", "anonymous, missing.txt",
        "visitor, a+b%20c.txt", "visitor, missing.txt",
        "restrictedAdmin, a+b%20c.txt", "restrictedAdmin, missing.txt"
    })
    void plannedDownloadsCheckAccessBeforeConditionalResponses(String role, String name) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", PLANNED_FOLDER + name);
        request.addHeader("If-None-Match", "*");
        request.addHeader("Range", "bytes=2-5");
        if ("anonymous".equals(role) == false) {
            Identity user = new Identity();
            user.setAdmin("restrictedAdmin".equals(role));
            user.setWritableFolders("/images/other/");
            request.getSession().setAttribute(Constants.USER_KEY, user);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();

        try (MockedStatic<DocDB> documents = mockStatic(DocDB.class)) {
            new GetProtectedFileServlet().doGet(request, response);
            documents.verifyNoInteractions();
        }

        assertEquals(404, response.getStatus());
        assertEquals("", response.getContentAsString());
        assertNull(response.getForwardedUrl());
        assertNull(response.getHeader("ETag"));
        assertNull(request.getSession().getAttribute("afterLogonRedirect"));
        assertNull(response.getHeader("X-Robots-Tag"));
        assertNoCache(response);
    }

    /** The decoded owner folder and filename control both direct downloads and warm thumbnail cache hits. */
    @ParameterizedTest
    @CsvSource({"false, anna, 200", "true, anna, 200", "false, ann, 403", "true, ann, 403"})
    void checksOwnerForOriginalAndCachedThumbnail(boolean thumbnail, String login, int status) throws Exception {
        String sourcePath = "/files/protected/users/anna/leták+1 foto.png";
        Path source = root.resolve(sourcePath.substring(1));
        Files.createDirectories(source.getParent());
        Files.writeString(source, CONTENT);
        Files.setLastModifiedTime(source, FileTime.fromMillis(1000));
        Path cached = Path.of(ThumbServlet.getImagePathCache(root.resolve("WEB-INF/imgcache" + sourcePath).toString(),
            30, 20, -1, false, "ffffff", -1));
        Files.createDirectories(cached.getParent());
        Files.writeString(cached, "cached thumbnail");

        String url = (thumbnail ? "/thumb" : "") + "/files/protected/users/%61nna/let%C3%A1k+1%20foto.png";
        MockHttpServletRequest request = new MockHttpServletRequest("GET", url);
        request.setAttribute("path_filter_orig_path", url);
        request.setParameter("w", "30");
        request.setParameter("h", "20");
        Identity user = new Identity();
        user.setLoginName(login);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (MockedStatic<DocDB> documents = mockStatic(DocDB.class)) {
            documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            if (thumbnail) new ThumbServlet().doGet(request, response);
            else new GetProtectedFileServlet().doGet(request, response);
        }

        assertEquals(status, response.getStatus());
        String expectedBody = thumbnail ? "cached thumbnail" : CONTENT;
        assertEquals(status == 200 ? expectedBody : "", response.getContentAsString());
        assertNoCache(response);
    }

    /** Group-folder permissions are evaluated after decoding the path. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void checksProtectedGroupMembership(boolean member) throws Exception {
        Path source = root.resolve("files/protected/editors/note.txt");
        Files.createDirectories(source.getParent());
        Files.writeString(source, CONTENT);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/files/protected/%65ditors/note.txt");
        UserGroupsDB groups = mock(UserGroupsDB.class);
        UserGroupDetails editors = new UserGroupDetails();
        editors.setUserGroupId(7);
        editors.setUserGroupName("Editors");
        when(groups.getUserGroupDirName("editors")).thenReturn(editors);
        request.getServletContext().setAttribute(Constants.A_USER_GROUPS_DB + "iwcm", groups);
        Identity user = new Identity();
        if (member) user.setUserGroupsIds("7");
        request.getSession().setAttribute(Constants.USER_KEY, user);
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (var documents = mockStatic(DocDB.class)) {
            documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            new GetProtectedFileServlet().doGet(request, response);
        }
        assertEquals(member ? 200 : 403, response.getStatus());
        assertEquals(member ? CONTENT : "", response.getContentAsString());
        assertNoCache(response);
    }

    /** A file with a static handler must still reach the protected servlet for authorization. */
    @Test
    void filterDelegatesProtectedStaticFilesToTheirServlet() throws Exception {
        String path = "/files/protected/example.js";
        Files.writeString(root.resolve(path.substring(1)), CONTENT);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServletPath("/files/protected");
        HttpServletMapping mapping = mock(HttpServletMapping.class);
        when(mapping.getServletName()).thenReturn("GetProtectedFile");
        request.setHttpServletMapping(mapping);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        try (var redirects = mockStatic(DomainRedirectDB.class); var documents = mockStatic(DocDB.class)) {
            documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            new PathFilter().doFilter(request, response, chain);
            verify(mapping).getServletName();
        }
        verify(chain).doFilter(request, response);
        assertEquals("", response.getContentAsString());
    }

    /** Both missing-image settings require permission on the replacement before reading it. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void checksReplacementImagePermissions(boolean legacy) throws Exception {
        String key = legacy ? "thumbServletMissingImg_/images/" : "thumbServletMissingImg";
        String previous = Constants.getString(key);
        String target = "files/protected/users/anna/photo.png";
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/thumb/images/missing.png");
        request.setAttribute("path_filter_orig_path", request.getRequestURI());
        Identity visitor = new Identity();
        visitor.setLoginName("visitor");
        request.getSession().setAttribute(Constants.USER_KEY, visitor);
        MockHttpServletResponse response = new MockHttpServletResponse();
        try (MockedStatic<DocDB> documents = mockStatic(DocDB.class)) {
            documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            Constants.setString(key, legacy ? target : "/images/|/" + target);
            new ThumbServlet().doGet(request, response);
        } finally {
            Constants.setString(key, previous);
        }
        assertEquals(403, response.getStatus());
        assertEquals("", response.getContentAsString());
        assertNoCache(response);
    }

    /** Ambiguous file paths are rejected by the servlet even when invoked directly. */
    @ParameterizedTest
    @ValueSource(strings = {"./note.txt", "%2e%2e/note.txt", "a%3Fb.txt", "a*b.txt", "bad%name.txt", "a%2520b.txt"})
    void rejectsAmbiguousPathsBeforeLookingUpFolderPermissions(String suffix) throws Exception {
        for (String prefix : new String[] {"", "/thumb"}) {
            String url = prefix + "/files/protected/" + suffix;
            MockHttpServletRequest request = new MockHttpServletRequest("GET", url);
            request.setAttribute("path_filter_orig_path", url);
            MockHttpServletResponse response = new MockHttpServletResponse();
            try (MockedStatic<DocDB> documents = mockStatic(DocDB.class)) {
                if (prefix.isEmpty()) new GetProtectedFileServlet().doGet(request, response);
                else new ThumbServlet().doGet(request, response);
                documents.verifyNoInteractions();
            }
            assertEquals(404, response.getStatus());
            assertEquals("", response.getContentAsString());
            assertNoCache(response);
        }
    }

    private static void assertNoCache(MockHttpServletResponse response) {
        assertEquals("no-store, no-cache, must-revalidate, max-age=0", response.getHeader("Cache-Control"));
        assertEquals("no-cache", response.getHeader("Pragma"));
        assertEquals(0, response.getDateHeader("Expires"));
    }

    /** An input-open failure must leave full and range responses available for an error status. */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "bytes=2-5")
    void failedDownloadDoesNotCommitSuccess(String range) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", FILE_URL);
        if (range != null) request.addHeader("Range", range);
        MockHttpServletResponse response = new MockHttpServletResponse() {
            @Override public ServletOutputStream getOutputStream() {
                return new DelegatingServletOutputStream(super.getOutputStream()) {
                    @Override public void close() throws IOException { super.close(); setCommitted(true); }
                };
            }
        };
        IwcmFile source = new IwcmFile(file) {
            @Override public String getPath() { return root.resolve("missing.txt").toString(); }
        };
        assertThrows(IOException.class, () -> MultipartFileSender.fromFile(source).with(request).with(response).serveResource());
        assertFalse(response.isCommitted());
        response.reset();
        response.sendError(503);
        assertEquals(503, response.getStatus());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "bytes=2-5")
    void springWritesCacheHeadersBeforeSmallDownloadIsCommitted(String range) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/files/document.txt");
        if (range != null) request.addHeader("Range", range);
        CompletingResponse response = new CompletingResponse();
        HeaderWriterFilter filter = new HeaderWriterFilter(List.of(new CacheControlHeadersWriter()));

        filter.doFilter(request, response, (req, res) -> {
            try {
                MultipartFileSender.fromFile(new IwcmFile(file))
                    .with((HttpServletRequest) req)
                    .with((HttpServletResponse) res)
                    .serveResource();
            } catch (Exception ex) {
                throw new jakarta.servlet.ServletException(ex);
            }
        });

        assertEquals(range == null ? 200 : 206, response.getStatus());
        assertEquals(range == null ? CONTENT.length() : 4, response.getContentLengthLong());
        assertEquals("no-cache, no-store, max-age=0, must-revalidate", response.cacheControlAtCompletion);
        assertTrue(response.isCommitted());
    }

    /**
     * Captures cache protection when the last body byte is written. A plain Spring mock
     * does not commit at Content-Length and would also accept headers written too late.
     */
    private static class CompletingResponse extends MockHttpServletResponse {
        private String cacheControlAtCompletion;

        @Override
        public ServletOutputStream getOutputStream() {
            return new DelegatingServletOutputStream(super.getOutputStream()) {
                @Override
                public void write(int value) throws IOException {
                    super.write(value);
                    if (getContentLengthLong() > 0 && getContentAsByteArray().length == getContentLengthLong()) {
                        cacheControlAtCompletion = getHeader("Cache-Control");
                        setCommitted(true);
                    }
                }
            };
        }
    }
}
