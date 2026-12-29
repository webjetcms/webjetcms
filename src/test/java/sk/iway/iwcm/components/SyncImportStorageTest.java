package sk.iway.iwcm.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.GZIPOutputStream;

import jakarta.servlet.ServletContext;
import jakarta.servlet.descriptor.JspConfigDescriptor;
import jakarta.servlet.jsp.JspFactory;

import org.apache.commons.compress.archivers.ArchiveEntry;
import org.apache.commons.compress.archivers.ArchiveOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.fileupload2.core.FileItem;
import org.apache.jasper.runtime.JspFactoryImpl;
import org.apache.jasper.servlet.JasperInitializer;
import org.apache.jasper.servlet.JspServlet;
import org.apache.tomcat.SimpleInstanceManager;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.s3.S3Storage;
import sk.iway.iwcm.sync.export.SyncExportStorage;
import sk.iway.iwcm.sync.export.SyncFileRollback;
import sk.iway.iwcm.system.multidomain.DomainRequestBeanScope;
import sk.iway.iwcm.system.stripes.CSRF;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.SerializingMockHttpSession;

@Isolated
class SyncImportStorageTest extends BaseWebjetTest {
    private static final String IMPORT_JSP = "/components/sync/import_result.jsp";
    private static final String COMPARE_JSP = "/components/sync/file_compare.jsp";

    @TempDir
    Path temp;

    private Path webRoot;
    private Path storage;
    private ServletContext previousContext;
    private String previousStorage;

    @BeforeEach
    void setUp() throws IOException {
        webRoot = Files.createDirectory(temp.resolve("web"));
        storage = temp.resolve("private sync");
        previousContext = Constants.getServletContext();
        previousStorage = Constants.getString("syncExportStorageDir");
        Constants.setServletContext(new MockServletContext(webRoot.toUri().toString()));
        Constants.setString("syncExportStorageDir", storage.toString());
    }

    @AfterEach
    void restoreConstants() {
        Constants.setString("syncExportStorageDir", previousStorage);
        Constants.setServletContext(previousContext);
    }

    @ParameterizedTest
    @ValueSource(strings = { "zip", "tgz" })
    void extractsOutsideWebRootRegardlessOfUploadName(String format) throws IOException {
        var session = new MockHttpSession();
        Path victim = Files.createDirectory(webRoot.resolve("victim_" + format));
        Path marker = Files.writeString(victim.resolve("marker.txt"), "keep");
        FileItem<?> archive = archive("%2e%2e%2fvictim." + format, format, "content",
                "../unexpected.txt", "%2e%2e/unexpected.txt", "docs/file.txt");
        var upload = SyncImportStorage.start(session, archive, null);
        Path file = storage.resolve("import-files-" + upload.id()).resolve("docs/file.txt");

        assertEquals(1, upload.files().size());
        assertEquals("/docs/file.txt", upload.files().get(0).path());
        assertEquals("content", Files.readString(file));
        assertEquals(Files.getLastModifiedTime(file).toMillis(), upload.files().get(0).lastModified());
        assertEquals("keep", Files.readString(marker));
        assertFalse(Files.exists(storage.resolve("unexpected.txt")));
        assertFalse(Files.exists(webRoot.resolve("docs")));
        assertFalse(Files.exists(webRoot.resolve("files")));
        assertThrows(IOException.class, () -> SyncImportStorage.source(upload.id(), "/../victim_" + format + "/marker.txt"));
        assertThrows(IOException.class, () -> SyncImportStorage.source(upload.id(), "/%2e%2e/marker.txt"));
    }

    @Test
    void failedExtractionDiscardsPartialWorkspaceAndPreservesCurrentImport() throws IOException {
        var session = new MockHttpSession();
        var active = SyncImportStorage.start(session, archive("ok.zip", "zip", "original"), null);
        FileItem<?> broken = archive("broken.zip", "zip", "partial", "docs/file.txt", "docs/file.txt/child");

        assertThrows(IOException.class, () -> SyncImportStorage.start(session, broken, null));

        try (var workspaces = Files.list(storage)) {
            assertEquals(1, workspaces.count());
        }
        Path file = SyncImportStorage.preview(session, active.id().toString(), "/docs/file.txt");
        assertEquals("original", Files.readString(file));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void staleConfirmationLeavesNewerImportAvailable(boolean serialized) throws IOException {
        MockHttpSession session = serialized ? new SerializingMockHttpSession() : new MockHttpSession();
        UUID first = SyncImportStorage.start(session, archive("first.zip", "zip", "first"), null).id();
        Path firstFile = SyncImportStorage.source(first, "/docs/file.txt");
        assertEquals("first", Files.readString(firstFile));

        UUID second = SyncImportStorage.start(session, archive("second.zip", "zip", "second"), null).id();
        assertFalse(Files.exists(firstFile));
        assertNull(SyncImportStorage.confirm(session, first.toString()));
        assertNull(SyncImportStorage.confirm(session, null));
        assertNull(SyncImportStorage.confirm(session, "invalid"));
        assertThrows(IOException.class, () -> SyncImportStorage.preview(session, first.toString(), "/docs/file.txt"));
        assertFalse(Files.exists(webRoot.resolve("docs/file.txt")));

        UUID confirmed = SyncImportStorage.confirm(session, second.toString());
        assertEquals(second, confirmed);
        assertEquals("second", Files.readString(SyncImportStorage.source(confirmed, "/docs/file.txt")));
        assertTrue(SyncImportStorage.clear(confirmed));
        assertNull(SyncImportStorage.confirm(session, second.toString()));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void switchingDomainsKeepsPendingImportsSeparateInOneSession(boolean serialized) throws IOException {
        MockHttpSession session = serialized ? new SerializingMockHttpSession() : new MockHttpSession();
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class);
             var firstDomain = DomainRequestBeanScope.open("first.example")) {
            constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
            groups.when(() -> GroupsDB.getDomainId("first.example")).thenReturn(11);
            groups.when(() -> GroupsDB.getDomainId("second.example")).thenReturn(22);

            UUID first = SyncImportStorage.start(session, archive("first.zip", "zip", "first"), null).id();
            UUID second;
            try (var secondDomain = DomainRequestBeanScope.open("second.example")) {
                assertThrows(IOException.class, () -> SyncImportStorage.preview(session, first.toString(), "/docs/file.txt"));
                assertNull(SyncImportStorage.confirm(session, first.toString()));
                second = SyncImportStorage.start(session, archive("second.zip", "zip", "second"), null).id();
            }

            assertEquals("first", Files.readString(SyncImportStorage.preview(session, first.toString(), "/docs/file.txt")));
            assertEquals(first, SyncImportStorage.confirm(session, first.toString()));
            assertNull(SyncImportStorage.confirm(session, first.toString()));
            try (var secondDomain = DomainRequestBeanScope.open("second.example")) {
                assertEquals(second, SyncImportStorage.confirm(session, second.toString()));
            }
        }
    }

    @Test
    void cleanupExpiresOnlyAbandonedFileImports() throws IOException {
        var session = new MockHttpSession();
        UUID expired = SyncImportStorage.start(session, archive("old.zip", "zip", "old"), null).id();
        UUID recent = SyncImportStorage.start(new MockHttpSession(), archive("new.tgz", "tgz", "new"), null).id();
        Path workspace = storage.resolve("import-files-" + expired);
        Path unrelated = Files.createDirectory(storage.resolve("import-files-manual"));
        FileTime old = FileTime.from(Instant.now().minus(25, ChronoUnit.HOURS));
        Files.setLastModifiedTime(workspace, old);
        Files.setLastModifiedTime(unrelated, old);
        Files.setLastModifiedTime(SyncImportStorage.source(recent, "/docs/file.txt"), old);

        SyncExportStorage.removeOldExports(24);

        assertFalse(Files.exists(workspace));
        assertTrue(Files.isDirectory(unrelated));
        assertEquals("new", Files.readString(SyncImportStorage.source(recent, "/docs/file.txt")));
        assertNull(SyncImportStorage.confirm(session, expired.toString()));
    }

    private MockHttpSession initJsp(JspServlet jsp, Identity user) throws Exception {
        Path texts = Path.of("src/main/webapp/WEB-INF/classes/text-webjet9.properties");
        Files.copy(texts, Files.createDirectories(webRoot.resolve("WEB-INF/classes")).resolve(texts.getFileName()));
        when(user.isAdmin()).thenReturn(true);
        when(user.getUserId()).thenReturn(41);
        when(user.isValid()).thenReturn(true);
        when(user.isEnabledItem("cmp_sync")).thenReturn(true);

        var web = new MockServletContext(Path.of("src/main/webapp").toUri().toString(), new DefaultResourceLoader()) {
            @Override public JspConfigDescriptor getJspConfigDescriptor() { return null; }
        };
        var session = new MockHttpSession(web);
        session.setAttribute(Constants.USER_KEY, user);
        JspFactory.setDefaultFactory(new JspFactoryImpl());
        web.setAttribute(ServletContext.TEMPDIR, Files.createDirectory(temp.resolve("jasper")).toFile());
        web.setAttribute("org.apache.tomcat.InstanceManager", new SimpleInstanceManager());
        StandardJarScanner scanner = new StandardJarScanner();
        scanner.setScanManifest(false);
        web.setAttribute("org.apache.tomcat.JarScanner", scanner);
        new JasperInitializer().onStartup(Set.of(), web);
        jsp.init(new MockServletConfig(web, "jsp"));
        return session;
    }

    @Test
    void jspPreviewsComparesAndConfirmsOnlyTheCurrentSessionUpload() throws Exception {
        Path existing = Files.writeString(Files.createDirectory(webRoot.resolve("docs")).resolve("file.txt"), "original");
        Path marker = Files.writeString(Files.createDirectory(temp.resolve("forged")).resolve("marker.txt"), "keep");
        Identity user = mock(Identity.class);
        when(user.getWritableFolders()).thenReturn("/docs/*");
        JspFactory previousFactory = JspFactory.getDefaultFactory();
        JspServlet jsp = new JspServlet();
        try {
            var session = initJsp(jsp, user);
            var web = session.getServletContext();

            var exportSetup = request(session, "/components/sync/export_setup.jsp");
            exportSetup.setParameter("inIframe", "1");
            var exportForm = Jsoup.parse(render(jsp, exportSetup).getContentAsString()).select("form[name=exportFilesForm]");
            assertEquals("/components/sync/export_result.jsp?__setf=1", exportForm.attr("action"));
            String exportToken = exportForm.select("input[name=__token]").val();
            assertFalse(exportToken.isEmpty());

            var export = request(session, "/components/sync/export_result.jsp");
            export.setParameter("path", "manual");
            export.setParameter("manualPath", "/docs");
            export.setParameter("format", "zip");
            export.setParameter("filter", "none");
            export.setParameter("nodeType", "admin");
            assertEquals(403, render(jsp, export).getStatus());
            export.setParameter("__token", "invalid");
            assertEquals(403, render(jsp, export).getStatus());

            var exportGet = new MockHttpServletRequest(web, "GET", "/components/sync/export_result.jsp");
            exportGet.setServletPath("/components/sync/export_result.jsp");
            exportGet.setSession(session);
            exportGet.setParameter("__token", exportToken);
            assertEquals(403, render(jsp, exportGet).getStatus());

            export.setParameter("__token", exportToken);
            String exported = render(jsp, export).getContentAsString();
            assertTrue(exported.contains("/export.sync?fileExportId="), exported);
            assertFalse(exported.contains(storage.toString()));
            assertEquals(403, render(jsp, export).getStatus());
            export.setParameter("__token", Jsoup.parse(exported).select("input[name=__token]").val());
            export.setParameter("format", "tgz");
            assertTrue(render(jsp, export).getContentAsString().contains("/export.sync?fileExportId="));

            var upload = request(session, IMPORT_JSP);
            upload.setAttribute("MultipartWrapper.files", Map.of("archive", archive("normal.zip", "zip", "replacement")));
            var result = render(jsp, upload);
            assertEquals(200, result.getStatus(), result.getRedirectedUrl());
            assertNull(result.getForwardedUrl());
            String html = result.getContentAsString();
            var form = Jsoup.parse(html);
            String id = form.select("input[name=importId]").val();
            assertFalse(id.isEmpty(), html);
            Path workspace = storage.resolve("import-files-" + UUID.fromString(id));
            assertTrue(Files.isRegularFile(workspace.resolve("docs/file.txt")));
            assertEquals("/docs/file.txt", form.select("input[name=selectedFiles]").val());
            assertTrue(form.select("input[name=tmpDir]").isEmpty());
            assertEquals(COMPARE_JSP + "?importId=" + id + "&file=%2Fdocs%2Ffile.txt&compare=true",
                    form.select("a:contains(Porovnaj)").attr("href"));
            assertFalse(html.contains(storage.toString()));
            assertFalse(html.contains("import-files-"));
            assertEquals("original", Files.readString(existing));

            var preview = request(session, COMPARE_JSP);
            preview.setParameter("importId", id);
            preview.setParameter("file", "/docs/file.txt");
            assertEquals("replacement", render(jsp, preview).getContentAsString());
            var other = new MockHttpSession(web);
            other.setAttribute(Constants.USER_KEY, user);
            preview.setSession(other);
            assertEquals(404, render(jsp, preview).getStatus());
            preview.setSession(session);
            when(user.getWritableFolders()).thenReturn("/images/*");
            assertEquals(403, render(jsp, preview).getStatus());
            when(user.getWritableFolders()).thenReturn("/docs/*");
            preview.setParameter("compare", "true");
            String comparison = render(jsp, preview).getContentAsString();
            assertTrue(comparison.contains("original"));
            assertTrue(comparison.contains("replacement"));

            var confirm = request(session, IMPORT_JSP);
            confirm.setParameter("import", "y");
            confirm.setParameter("importId", id);
            confirm.setParameter("backup", "y");
            confirm.setParameter("tmpDir", marker.getParent().toString());
            confirm.setParameter("selectedFiles", "/docs/file.txt");
            assertTrue(render(jsp, confirm).getContentAsString().contains("Successfully imported"));
            assertEquals("replacement", Files.readString(existing));
            assertEquals("keep", Files.readString(marker));
            assertFalse(Files.exists(workspace));
            assertEquals(404, render(jsp, preview).getStatus());

            when(user.getWritableFolders()).thenReturn("");
            String version = SyncFileRollback.versions(user).get(0).id();
            var setup = request(session, "/components/sync/export_setup.jsp");
            setup.setParameter("inIframe", "1");
            var rollback = Jsoup.parse(render(jsp, setup).getContentAsString()).select("form[name=rollbackFilesForm]");
            assertEquals(version, rollback.select("input[name=rollback]").val());
            var restore = request(session, "/components/sync/rollback_result.jsp");
            restore.setParameter("__token", rollback.select("input[name=__token]").val());
            String noSelection = render(jsp, restore).getContentAsString();
            restore.setParameter("rollback", version);
            assertEquals(403, render(jsp, restore).getStatus());
            restore.setParameter("__token", Jsoup.parse(noSelection).select("input[name=__token]").val());
            assertEquals(200, render(jsp, restore).getStatus());
            assertEquals("original", Files.readString(existing));
            assertTrue(SyncFileRollback.versions(user).isEmpty());
        } finally {
            jsp.destroy();
            JspFactory.setDefaultFactory(previousFactory);
        }
    }

    @Test
    void jspReportsS3MetadataFailuresWithoutImportingUncheckedFiles() throws Exception {
        Path existing = Files.writeString(Files.createDirectory(webRoot.resolve("docs")).resolve("file.txt"), "original");
        var s3 = mock(S3Storage.class);
        var failure = new UncheckedIOException(new IOException("S3 list failed"));
        when(s3.metadata(anyString())).thenThrow(failure);
        JspFactory previousFactory = JspFactory.getDefaultFactory();
        JspServlet jsp = new JspServlet();
        try (var config = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var factory = mockStatic(S3Storage.class)) {
            config.when(() -> Constants.getBoolean("s3Enabled")).thenReturn(true);
            config.when(() -> Constants.getArray("s3UseForDirs")).thenReturn(new String[] {"/files"});
            factory.when(S3Storage::getInstance).thenReturn(s3);
            var session = initJsp(jsp, mock(Identity.class));
            var archive = archive("files.zip", "zip", "replacement", "docs/file.txt", "files/report.pdf");
            var confirm = request(session, IMPORT_JSP);
            confirm.setParameter("import", "y");
            confirm.setParameter("selectedFiles", new String[] {"/docs/file.txt", "/files/report.pdf"});
            var prop = Prop.getInstance(confirm);
            String importFailed = prop.getText("components.sync.export-import.importFailed");

            var id = SyncImportStorage.start(session, archive, null).id();
            confirm.setParameter("importId", id.toString());
            String result = render(jsp, confirm).getContentAsString();
            assertTrue(result.contains(importFailed), result);
            assertTrue(result.contains(prop.getText("components.sync.export-import.cleanupDone")), result);
            assertFalse(result.contains("Successfully imported"));
            assertEquals("original", Files.readString(existing));
            assertFalse(Files.exists(storage.resolve("import-files-" + id)));

            // The first lookup passes validation. The next one fails while building the backup.
            doReturn(null).doThrow(failure).when(s3).metadata(anyString());
            confirm.setParameter("importId", SyncImportStorage.start(session, archive, null).id().toString());
            confirm.setParameter("backup", "y");
            result = render(jsp, confirm).getContentAsString();
            assertTrue(result.contains(prop.getText("components.sync.export-import.backupFailed")), result);
            assertEquals("original", Files.readString(existing));

            var upload = request(session, IMPORT_JSP);
            upload.setAttribute("MultipartWrapper.files", Map.of("archive", archive));
            String preview = render(jsp, upload).getContentAsString();
            assertTrue(preview.contains(importFailed), preview);
            assertTrue(Jsoup.parse(preview).select("form[name=conflictFilesForm]").isEmpty());

            var export = request(session, "/components/sync/export_result.jsp");
            export.setParameter("__token", CSRF.getCsrfToken(session, true));
            export.setParameter("path", "manual");
            export.setParameter("manualPath", "/files/report.pdf");
            export.setParameter("format", "zip");
            export.setParameter("filter", "none");
            export.setParameter("nodeType", "admin");
            String exported = render(jsp, export).getContentAsString();
            assertTrue(exported.contains(prop.getText("components.sync.export-import.exportFailed")), exported);
            assertFalse(exported.contains("/export.sync?fileExportId="));
        } finally {
            jsp.destroy();
            JspFactory.setDefaultFactory(previousFactory);
        }
    }

    private MockHttpServletRequest request(MockHttpSession session, String path) {
        String method = path.endsWith("_result.jsp") ? "POST" : "GET";
        var request = new MockHttpServletRequest(session.getServletContext(), method, path);
        request.setServletPath(path);
        request.setSession(session);
        return request;
    }

    private MockHttpServletResponse render(JspServlet jsp, MockHttpServletRequest request) throws Exception {
        var response = new MockHttpServletResponse();
        jsp.service(request, response);
        return response;
    }

    private FileItem<?> archive(String uploadName, String format, String content, String... names) throws IOException {
        Path source = Files.writeString(temp.resolve("source.txt"), content);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ArchiveOutputStream<?> output = "zip".equals(format) ? new ZipArchiveOutputStream(bytes)
                : new TarArchiveOutputStream(new GZIPOutputStream(bytes))) {
            if (names.length == 0) names = new String[] { "docs/file.txt" };
            for (String name : names) writeEntry(output, source, name);
        }
        FileItem<?> item = mock(FileItem.class);
        when(item.getName()).thenReturn(uploadName);
        when(item.getSize()).thenReturn((long) bytes.size());
        when(item.getInputStream()).thenAnswer(call -> new ByteArrayInputStream(bytes.toByteArray()));
        return item;
    }

    private <E extends ArchiveEntry> void writeEntry(ArchiveOutputStream<E> output, Path source, String name) throws IOException {
        output.putArchiveEntry(output.createArchiveEntry(source, name));
        Files.copy(source, output);
        output.closeArchiveEntry();
    }
}
