package sk.iway.iwcm.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletMapping;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;

import io.minio.GetObjectResponse;
import okhttp3.Headers;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.domainRedirects.DomainRedirectDB;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GetProtectedFileServlet;
import sk.iway.iwcm.io.FileCache;
import sk.iway.iwcm.io.FileHistoryBean;
import sk.iway.iwcm.io.FileHistoryDB;
import sk.iway.iwcm.io.s3.S3Storage;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UsersDB;

/** Verifies protected-file authorization before direct S3, external-directory and cache serving. */
@Execution(ExecutionMode.SAME_THREAD)
class PathFilterProtectedFilesTest extends BaseWebjetTest {
    private static final String FILE_URL = "/files/protected/users/alice/%C5%BElt%C3%BD%20dokument.png";
    private static final String CONTENT = "confidential document";

    @TempDir Path root;
    private final Map<String, String> previous = new HashMap<>();
    private final S3Storage storage = mock(S3Storage.class);
    private ServletContext originalContext;
    private Object originalProtectedDirs;
    private MockedStatic<DocDB> documents;
    private MockedStatic<DomainRedirectDB> redirects;
    private MockedStatic<S3Storage> s3;
    private MockedStatic<FileCache> cache;

    @BeforeEach
    void configure() throws Exception {
        for (String name : new String[] {"s3Enabled", "s3UseForDirs", "multiDomainEnabled", "cloudStaticFilesDir",
                "enableStaticFilesExternalDir", "cacheStaticContentForAdmin", "fileAccessDeniedDocId"}) {
            previous.put(name, Constants.getString(name));
        }
        Constants.setBoolean("multiDomainEnabled", false);
        Constants.setString("s3UseForDirs", "/files");
        Constants.setBoolean("cacheStaticContentForAdmin", true);
        Constants.setInt("fileAccessDeniedDocId", 0);
        originalContext = Constants.getServletContext();
        Constants.setServletContext(new MockServletContext() {
            @Override
            public String getRealPath(String path) { return root.resolve(path.substring(1)).toString(); }
        });
        originalProtectedDirs = ReflectionTestUtils.getField(PathFilter.class, "passwordProtected");
        ReflectionTestUtils.setField(PathFilter.class, "passwordProtected", new HashMap<>());
        documents = mockStatic(DocDB.class);
        documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
        redirects = mockStatic(DomainRedirectDB.class);
        s3 = mockStatic(S3Storage.class);
        s3.when(S3Storage::getInstance).thenReturn(storage);
        cache = mockStatic(FileCache.class);
        cache.when(() -> FileCache.getObject(anyString())).thenReturn(CONTENT.getBytes(StandardCharsets.UTF_8));
        String key = "defaulthost" + Tools.URLDecode(FILE_URL);
        when(storage.metadata(key)).thenReturn(new S3Storage.Metadata(key, false, CONTENT.length(), 1000, "test-etag"));
        Headers headers = new Headers.Builder().add("Content-Length", String.valueOf(CONTENT.length()))
                .add("Last-Modified", "Thu, 01 Jan 1970 00:00:01 GMT").add("ETag", "\"test-etag\"").build();
        when(storage.openObject(key, 0, null, null)).thenAnswer(invocation -> new GetObjectResponse(headers,
                "test", "", key, new ByteArrayInputStream(CONTENT.getBytes(StandardCharsets.UTF_8))));
    }

    @AfterEach
    void restore() {
        cache.close();
        s3.close();
        redirects.close();
        documents.close();
        ReflectionTestUtils.setField(PathFilter.class, "passwordProtected", originalProtectedDirs);
        Constants.setServletContext(originalContext);
        previous.forEach(Constants::setString);
    }

    /** Encoded or container-normalized prefix aliases cannot reach any file-serving backend. */
    @ParameterizedTest
    @ValueSource(strings = {"local", "external", "s3", "cache"})
    void rejectsProtectedPrefixAliases(String backend) throws Exception {
        configureBackend(backend);
        for (String user : new String[] {"anonymous", "bob"}) {
            for (String prefix : new String[] {"/files/%70rotected", "/%66iles/protected", "/files/other/%2e%2e/protected"}) {
                String url = prefix + FILE_URL.substring("/files/protected".length());
                MockHttpServletRequest request = request(url, user);
                if (prefix.startsWith("/%66")) {
                    request.addHeader("If-None-Match", "*");
                    request.addHeader("Range", "bytes=0-3");
                }
                MockHttpServletResponse response = new MockHttpServletResponse();
                FilterChain chain = mock(FilterChain.class);

                new PathFilter().doFilter(request, response, chain);

                assertEquals(404, response.getStatus(), user + ": " + url);
                assertEquals("", response.getContentAsString());
                assertEquals("no-store, no-cache, must-revalidate, max-age=0", response.getHeader("Cache-Control"));
                assertNull(response.getHeader("ETag"));
                verifyNoInteractions(chain, storage);
                cache.verifyNoInteractions();
            }
        }
    }

    /** A history parameter from a non-admin follows the normal protected download permissions on every backend. */
    @ParameterizedTest
    @ValueSource(strings = {"local", "external", "s3", "cache"})
    void delegatesProtectedDownloadsToAuthorizationServlet(String backend) throws Exception {
        configureBackend(backend);
        for (String user : new String[] {"anonymous", "bob", "alice"}) {
            clearInvocations(storage);
            MockHttpServletRequest request = request(FILE_URL, user);
            request.setParameter("fHistoryId", "1");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);
            doAnswer(invocation -> {
                new GetProtectedFileServlet().doGet((HttpServletRequest) invocation.getArgument(0),
                        (HttpServletResponse) invocation.getArgument(1));
                return null;
            }).when(chain).doFilter(request, response);

            new PathFilter().doFilter(request, response, chain);

            verify(chain).doFilter(request, response);
            if ("alice".equals(user)) {
                assertEquals(200, response.getStatus(), user);
                assertEquals(CONTENT, response.getContentAsString());
                assertEquals("no-store, no-cache, must-revalidate, max-age=0", response.getHeader("Cache-Control"));
            } else {
                assertEquals("", response.getContentAsString(), user);
                if ("bob".equals(user)) assertEquals(403, response.getStatus());
                else assertEquals("/components/user/logon.jsp?permsDenied=true", response.getForwardedUrl());
                verifyNoInteractions(storage);
            }
            cache.verifyNoInteractions();
        }
    }

    /** A protected download returns the selected revision, or the current file when no revision is requested. */
    @ParameterizedTest
    @ValueSource(strings = {"local", "s3"})
    void downloadsSelectedProtectedFileRevision(String backend) throws Exception {
        configureBackend(backend);
        MockHttpServletRequest request = request(FILE_URL, "alice");
        Identity user = UsersDB.getCurrentUser(request);
        user.setAdmin(true);
        user.setWritableFolders("/files/protected/users/alice/*");

        FileHistoryBean revision = new FileHistoryBean();
        revision.setFileUrl(Tools.URLDecode(FILE_URL));
        revision.setDomainId(CloudToolsForCore.getDomainId());
        revision.setHistoryPath(Constants.getString("fileHistoryPath") + "/files/protected/users/alice/");
        byte[] archivedContent = "previous document".getBytes(StandardCharsets.UTF_8);
        Path archivedFile = Path.of(Tools.getRealPath(revision.getHistoryPath() + "1"));
        Files.createDirectories(archivedFile.getParent());
        Files.write(archivedFile, archivedContent);

        GetProtectedFileServlet servlet = new GetProtectedFileServlet();
        MockHttpServletResponse current = new MockHttpServletResponse();
        servlet.doGet(request, current);
        assertArrayEquals(CONTENT.getBytes(StandardCharsets.UTF_8), current.getContentAsByteArray());

        try (MockedConstruction<FileHistoryDB> history = mockConstruction(FileHistoryDB.class,
                (db, context) -> when(db.getById(1)).thenReturn(revision))) {
            request.setParameter("fHistoryId", "1");
            MockHttpServletResponse archived = new MockHttpServletResponse();
            servlet.doGet(request, archived);
            assertEquals(200, archived.getStatus());
            assertArrayEquals(archivedContent, archived.getContentAsByteArray());

            request.setParameter("fHistoryId", "2");
            MockHttpServletResponse missing = new MockHttpServletResponse();
            servlet.doGet(request, missing);
            assertEquals(404, missing.getStatus());
            assertEquals(0, missing.getContentAsByteArray().length);
        }
    }

    /** S3 routing must leave source authorization to the servlet selected by the container. */
    @ParameterizedTest
    @ValueSource(strings = {"GetProtectedFile", "thumbServlet"})
    void delegatesMappedFileRequestsBeforeReadingS3(String servletName) throws Exception {
        configureBackend("s3");
        String path = "/files/sample.png";
        MockHttpServletRequest request = request(path, "anonymous");
        request.setServletPath(path);
        request.setPathInfo(null);
        HttpServletMapping mapping = mock(HttpServletMapping.class);
        when(mapping.getServletName()).thenReturn(servletName);
        request.setHttpServletMapping(mapping);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        new PathFilter().doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verifyNoInteractions(storage);
        cache.verifyNoInteractions();
        assertEquals("", response.getContentAsString());
    }

    private void configureBackend(String backend) throws Exception {
        Constants.setBoolean("s3Enabled", "s3".equals(backend));
        Constants.setBoolean("enableStaticFilesExternalDir", "external".equals(backend));
        Constants.setString("cloudStaticFilesDir", "external".equals(backend) ? root.resolve("external") + "/" : "");
        cache.when(FileCache::useFileCache).thenReturn("cache".equals(backend));
        if (!"s3".equals(backend)) {
            Path file = Path.of(Tools.getRealPath(FILE_URL));
            Files.createDirectories(file.getParent());
            Files.writeString(file, CONTENT);
        }
    }

    private MockHttpServletRequest request(String url, String login) {
        MockHttpServletRequest request = new MockHttpServletRequest(Constants.getServletContext(), "GET", "/cms" + url);
        request.setContextPath("/cms");
        request.setServletPath("/files/protected");
        request.setPathInfo(Tools.URLDecode(FILE_URL.substring("/files/protected".length())));
        if (!"anonymous".equals(login)) {
            Identity user = new Identity();
            user.setLoginName(login);
            request.getSession().setAttribute(Constants.USER_KEY, user);
        }
        return request;
    }
}
