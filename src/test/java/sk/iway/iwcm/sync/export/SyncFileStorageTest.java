package sk.iway.iwcm.sync.export;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import jakarta.mail.internet.MimeMultipart;
import jakarta.servlet.ServletContext;

import org.apache.commons.compress.archivers.ArchiveInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveInputStream;
import org.json.JSONArray;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.test.BaseWebjetTest;

@Isolated
class SyncFileStorageTest extends BaseWebjetTest {
    @TempDir Path temp;
    private ServletContext previousContext;
    private String previousRoot;
    private Path web;
    private Path storage;
    private Path original;
    private Identity admin;

    @BeforeEach
    void prepare() throws IOException {
        web = Files.createDirectory(temp.resolve("web"));
        storage = temp.resolve("private sync");
        original = Files.writeString(Files.createDirectory(web.resolve("docs")).resolve("file.txt"), "original");
        previousContext = Constants.getServletContext();
        previousRoot = Constants.getString("syncExportStorageDir");
        Constants.setServletContext(new MockServletContext(web.toUri().toString()));
        Constants.setString("syncExportStorageDir", storage.toString());
        admin = mock(Identity.class);
        when(admin.isAdmin()).thenReturn(true);
        when(admin.getUserId()).thenReturn(41);
        when(admin.isEnabledItem("cmp_sync")).thenReturn(true);
    }

    @AfterEach
    void restore() {
        Constants.setString("syncExportStorageDir", previousRoot);
        Constants.setServletContext(previousContext);
    }

    @ParameterizedTest
    @CsvSource({"zip,zip,application/zip", "tgz,tgz,application/gzip", "snapshot,json,application/json"})
    void downloadsAndExpiresOnlyTheSelectedExport(String format, String extension, String type) throws Exception {
        var archive = SyncFileExport.create(admin, format, List.of("/docs"), null, null, null, null);
        assertEquals(storage.resolve(archive.id()), archive.path().getParent());
        assertTrue(archive.downloadName().endsWith("." + extension));
        assertEquals(archive, SyncFileExport.find(admin, archive.id()));
        var response = download(archive.id());
        assertEquals(200, response.getStatus());
        assertEquals(type, response.getContentType());
        assertTrue(response.getHeader("Content-Disposition").contains(archive.downloadName()));
        assertArrayEquals(Files.readAllBytes(archive.path()), response.getContentAsByteArray());
        MimeMultipart parts = new MimeMultipart();
        SendMail.attFile(archive.path().toString(), archive.downloadName(), parts);
        assertEquals(1, parts.getCount());
        try (var attachment = parts.getBodyPart(0).getInputStream()) {
            assertArrayEquals(response.getContentAsByteArray(), attachment.readAllBytes());
        }
        if (format.equals("snapshot")) {
            var item = new JSONArray(Files.readString(archive.path())).getJSONObject(0);
            assertEquals("/docs/file.txt", item.getString("path"));
            assertEquals(Files.size(original), item.getLong("size"));
        } else {
            var input = new ByteArrayInputStream(response.getContentAsByteArray());
            try (ArchiveInputStream<?> entries = format.equals("zip") ? new ZipArchiveInputStream(input)
                    : new TarArchiveInputStream(new GZIPInputStream(input))) {
                assertEquals("docs/file.txt", entries.getNextEntry().getName());
                assertEquals("original", new String(entries.readAllBytes(), StandardCharsets.UTF_8));
                assertNull(entries.getNextEntry());
            }
        }

        when(admin.getUserId()).thenReturn(42);
        assertEquals(404, download(archive.id()).getStatus());
        when(admin.getUserId()).thenReturn(41);
        when(admin.isEnabledItem("cmp_sync")).thenReturn(false);
        assertEquals(403, download(archive.id()).getStatus());
        when(admin.isEnabledItem("cmp_sync")).thenReturn(true);
        try (var cloud = mockStatic(CloudToolsForCore.class)) {
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(2);
            assertNull(SyncFileExport.find(admin, archive.id()));
        }

        var recent = SyncFileExport.create(admin, format, List.of("/docs/file.txt"), null, null, null, null);
        Files.setLastModifiedTime(archive.path(), old());
        SyncExportStorage.removeOldExports(24);
        assertFalse(Files.exists(archive.path().getParent()));
        assertTrue(Files.isRegularFile(recent.path()));
        assertEquals(404, download(archive.id()).getStatus());
    }

    @Test
    void tgzExportPreservesPathsLongerThan100Bytes() throws IOException {
        String path = "docs/" + "report-".repeat(15) + "2026.txt";
        Files.writeString(web.resolve(path), "long path content");

        var archive = SyncFileExport.create(admin, "tgz", List.of("/" + path), null, null, null, null);
        try (var input = Files.newInputStream(archive.path());
             var entries = new TarArchiveInputStream(new GZIPInputStream(input))) {
            assertEquals(path, entries.getNextEntry().getName());
            assertEquals("long path content", new String(entries.readAllBytes(), StandardCharsets.UTF_8));
            assertNull(entries.getNextEntry());
        }
    }

    private MockHttpServletResponse download(String id) throws IOException {
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute(Constants.USER_KEY, admin);
        request.setParameter("fileExportId", id);
        var response = new MockHttpServletResponse();
        ExportSync.getExportZip(null, request, response);
        return response;
    }

    @Test
    void iwfsAcceptsExtensionlessFileDestinationsButRejectsExistingDirectories() throws IOException {
        try (var iwfs = mockStatic(IwcmFsDB.class)) {
            iwfs.when(() -> IwcmFsDB.getVirtualPath(anyString())).thenCallRealMethod();
            iwfs.when(() -> IwcmFsDB.useDBStorage(startsWith("/files/"))).thenReturn(true);
            iwfs.when(IwcmFsDB::getFatIdTable).thenReturn(Map.of("/files/docs", 1, "/files/LICENSE", 2));
            iwfs.when(IwcmFsDB::getModifiedTable).thenReturn(Map.of("/files/docs", 0L, "/files/LICENSE", 123L));

            var readme = SyncExportStorage.fileDestination(admin, "/files/README");
            assertTrue(readme.isRemote());
            assertFalse(readme.exists());
            assertTrue(SyncExportStorage.fileDestination(admin, "/files/LICENSE").isFile());
            assertThrows(IOException.class, () -> SyncExportStorage.fileDestination(admin, "/files/docs"));
        }
    }

    @Test
    void entireSiteExportSkipsPrivateStorageInsideWebRoot() throws IOException {
        Constants.setString("syncExportStorageDir", "{ROOT_PATH}WEB-INF/tmp/sync-export");
        SyncFileRollback.create(admin, List.of("/docs/file.txt"));
        assertThrows(IOException.class, () -> SyncExportStorage.fileDestination(admin, "/WEB-INF/tmp/sync-export/rollback/new.txt"));
        var archive = SyncFileExport.create(admin, "snapshot", List.of("/"), null, null, null, null);
        var items = new JSONArray(Files.readString(archive.path()));
        assertEquals(1, items.length());
        assertEquals("/docs/file.txt", items.getJSONObject(0).getString("path"));
        assertNull(SyncFileExport.create(admin, "zip", List.of("/WEB-INF/tmp/sync-export"), null, null, null, null));
    }

    @Test
    void cleanupPreservesOldBackupsAndManifestsUntilSuccessfulRollback() throws IOException {
        Path root = storage.resolve("rollback/files-d1");
        String migrated = "31-12-2020_23-59-59";
        Path legacy = Files.createDirectories(root.resolve(migrated + "/docs"));
        Files.writeString(legacy.resolve("file.txt"), "legacy");
        Files.writeString(root.resolve(migrated + ".json"), "[]");

        SyncFileRollback.create(admin, List.of("/docs/file.txt", "/docs/new.txt"));
        Files.writeString(original, "replacement");
        Path added = Files.writeString(web.resolve("docs/new.txt"), "new");
        var versions = SyncFileRollback.versions(admin);
        assertEquals(2, versions.size());
        String latest = versions.get(1).id();
        assertNull(SyncFileRollback.restore(admin, migrated));
        assertNull(SyncFileRollback.restore(admin, root.resolve(latest).toString()));
        try (var paths = Files.walk(storage.resolve("rollback"))) {
            for (Path path : paths.toList()) Files.setLastModifiedTime(path, old());
        }
        SyncExportStorage.removeOldExports(24);
        SyncExportStorage.removeOldExports(24);
        assertEquals("original", Files.readString(root.resolve(latest + "/docs/file.txt")));
        assertTrue(Files.readString(root.resolve(latest + ".json")).contains("/docs/new.txt"));
        assertEquals(2, SyncFileRollback.versions(admin).size());

        when(admin.getWritableFolders()).thenReturn("/docs/*");
        assertThrows(AccessDeniedException.class, () -> SyncFileRollback.restore(admin, latest));
        when(admin.getWritableFolders()).thenReturn("");
        try (var cloud = mockStatic(CloudToolsForCore.class)) {
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(2);
            assertTrue(SyncFileRollback.versions(admin).isEmpty());
            assertNull(SyncFileRollback.restore(admin, latest));
        }
        assertEquals(new SyncFileRollback.Result(1, 1), SyncFileRollback.restore(admin, latest));
        assertEquals("original", Files.readString(original));
        assertFalse(Files.exists(added));
        assertFalse(Files.exists(root.resolve(latest)));
        assertFalse(Files.exists(root.resolve(latest + ".json")));
        assertEquals(new SyncFileRollback.Result(1, 0), SyncFileRollback.restore(admin, migrated));
        assertEquals("legacy", Files.readString(original));
    }

    @Test
    void failedRestoreLeavesBackupForRetry() throws IOException {
        SyncFileRollback.create(admin, List.of("/docs/file.txt"));
        String id = SyncFileRollback.versions(admin).get(0).id();
        Files.move(original, web.resolve("moved.txt"));
        Files.createDirectory(original);
        assertThrows(IOException.class, () -> SyncFileRollback.restore(admin, id));
        assertEquals(id, SyncFileRollback.versions(admin).get(0).id());
        Files.delete(original);
        assertEquals(new SyncFileRollback.Result(1, 0), SyncFileRollback.restore(admin, id));
        assertEquals("original", Files.readString(original));
    }

    private static FileTime old() {
        return FileTime.from(Instant.now().minus(30, ChronoUnit.DAYS));
    }
}
