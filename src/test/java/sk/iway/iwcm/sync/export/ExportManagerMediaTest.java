package sk.iway.iwcm.sync.export;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.TypedQuery;
import jakarta.servlet.jsp.JspWriter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.spirit.model.Media;

/** Covers access checks, publication and download of page exports and rollback snapshots. */
class ExportManagerMediaTest {
    private static Identity syncAdmin(MockHttpServletRequest request) {
        Identity admin = mock(Identity.class);
        when(admin.isAdmin()).thenReturn(true);
        when(admin.isEnabledItem("cmp_sync")).thenReturn(true);
        request.getSession().setAttribute(Constants.USER_KEY, admin);
        return admin;
    }

    @Test
    void isolatesUploadsAndAcceptsOnlyTheOriginalFoldersImportId(@TempDir Path storage) throws IOException {
        Identity admin = syncAdmin(new MockHttpServletRequest());
        var archive = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(archive)) {
            zip.putNextEntry(new ZipEntry("groups.xml"));
        }
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class)) {
            constants.when(() -> Constants.getStringExecuteMacro("syncExportStorageDir")).thenReturn(storage.toString());
            var cache = mock(GroupsDB.class);
            groups.when(GroupsDB::getInstance).thenReturn(cache);
            when(cache.getGroup(anyInt())).thenReturn(new GroupDetails());
            groups.when(() -> GroupsDB.isGroupEditable(eq(admin), anyInt())).thenReturn(true);

            String first = SyncImportStorage.unpack(admin, 42, new ByteArrayInputStream(archive.toByteArray()));
            String second = SyncImportStorage.unpack(admin, 42, new ByteArrayInputStream(archive.toByteArray()));
            assertNotEquals(first, second);
            Path directory = SyncImportStorage.findDirectory(admin, 42, first);
            assertTrue(Files.isRegularFile(directory.resolve("groups.xml")));
            assertNull(SyncImportStorage.findDirectory(admin, 42, directory.toString()));
            assertNull(SyncImportStorage.findDirectory(admin, 43, first));
            assertThrows(IOException.class, () -> SyncImportStorage.unpack(admin, 42, InputStream.nullInputStream()));
            try (var directories = Files.list(storage)) {
                assertEquals(2, directories.count());
            }
            when(admin.isEnabledItem("cmp_sync")).thenReturn(false);
            assertNull(SyncImportStorage.findDirectory(admin, 42, first));
        }
    }

    /**
     * Verifies the progress link, repeat downloads and legacy group-based export against the same ZIP.
     * @param storage private export root
     * @throws Exception if the fixture or servlet fails
     */
    @Test
    void downloadsOnlyCompletedExportsFromAnAuthorizedFolder(@TempDir Path storage) throws Exception {
        var request = new MockHttpServletRequest();
        request.setContextPath("/cms");
        var admin = syncAdmin(request);
        var cache = mock(GroupsDB.class);
        String id = UUID.randomUUID().toString();
        String filename = "cloud-" + LocalDate.now() + "-42-domain-1.zip";
        Path directory = Files.createDirectories(storage.resolve(id));
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class)) {
            constants.when(() -> Constants.getStringExecuteMacro("syncExportStorageDir")).thenReturn(storage.toString());
            constants.when(Constants::getInstallName).thenReturn("cloud");
            groups.when(GroupsDB::getInstance).thenReturn(cache);
            when(cache.getGroup(42)).thenReturn(new GroupDetails());
            groups.when(() -> GroupsDB.isGroupEditable(admin, 42)).thenReturn(true);
            request.setParameter("exportId", id);
            var servlet = new ExportSyncServlet();
            Files.writeString(directory.resolve("export.part"), "unfinished");
            var missing = new MockHttpServletResponse();
            servlet.doGet(request, missing);
            assertEquals(404, missing.getStatus());

            byte[] data = {1, 2, 3};
            Path stored = Files.write(directory.resolve("d1-g42-" + filename), data);
            ExportManager.create(request, request.getSession()).exportGroup(42);
            assertEquals("/cms/export.sync?exportId=" + id, request.getAttribute("zipfile"));
            assertEquals(filename, request.getAttribute("zipFileName"));
            var response = new MockHttpServletResponse();
            servlet.doGet(request, response);
            assertEquals(200, response.getStatus());
            assertEquals("application/zip", response.getContentType());
            assertEquals(filename, org.springframework.http.ContentDisposition.parse(response.getHeader("Content-Disposition")).getFilename());
            assertArrayEquals(data, response.getContentAsByteArray());
            var retry = new MockHttpServletResponse();
            servlet.doGet(request, retry);
            assertEquals(200, retry.getStatus());
            assertArrayEquals(data, retry.getContentAsByteArray());
            verify(cache, never()).getGroupsTree(42, true, true);

            request.removeParameter("exportId");
            request.setParameter("remoteGroupId", "42");
            var legacy = new MockHttpServletResponse();
            servlet.doGet(request, legacy);
            assertArrayEquals(data, legacy.getContentAsByteArray());

            request.setParameter("exportId", id);
            assertNull(SyncExportStorage.findArchive(admin, "not-an-export-id"));
            assertNull(SyncExportStorage.findArchive(admin, UUID.randomUUID().toString()));
            Path moved = Files.move(stored, directory.resolve("d2-g42-" + filename));
            var otherDomain = new MockHttpServletResponse();
            servlet.doGet(request, otherDomain);
            assertEquals(403, otherDomain.getStatus());
            Files.move(moved, directory.resolve("d1-g43-" + filename));
            var otherFolder = new MockHttpServletResponse();
            servlet.doGet(request, otherFolder);
            assertEquals(403, otherFolder.getStatus());
            Files.move(directory.resolve("d1-g43-" + filename), stored);
            groups.when(() -> GroupsDB.isGroupEditable(admin, 42)).thenReturn(false);
            var denied = new MockHttpServletResponse();
            servlet.doGet(request, denied);
            assertEquals(403, denied.getStatus());
            request.getSession().removeAttribute(Constants.USER_KEY);
            denied = new MockHttpServletResponse();
            servlet.doGet(request, denied);
            assertEquals(403, denied.getStatus());
        }
    }

    /** Verifies that folder access requires synchronization permission in the active domain. */
    @Test
    void requiresSyncPermissionAndTheFoldersCurrentDomain() {
        var request = new MockHttpServletRequest();
        Identity admin = syncAdmin(request);
        var cache = mock(GroupsDB.class);
        when(cache.getGroup(42)).thenReturn(new GroupDetails());
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class);
             var domains = mockStatic(CloudToolsForCore.class)) {
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
            groups.when(GroupsDB::getInstance).thenReturn(cache);
            groups.when(() -> GroupsDB.isGroupEditable(admin, 42)).thenReturn(true);
            domains.when(() -> CloudToolsForCore.getDomainIdForGroup(42)).thenReturn(7);
            domains.when(CloudToolsForCore::getDomainId).thenReturn(9);
            assertFalse(SyncExportStorage.canAccess(admin, 42));
            assertFalse(SyncExportStorage.canAccess(admin, 0));
            domains.when(CloudToolsForCore::getDomainId).thenReturn(7);
            assertTrue(SyncExportStorage.canAccess(admin, 42));
            when(admin.isEnabledItem("cmp_sync")).thenReturn(false);
            assertFalse(SyncExportStorage.canAccess(admin, 42));
        }
    }

    /**
     * Keeps a previously exported archive and rollback history bound to the original domain
     * when the folder moves between domains that share a media partition.
     * @param storage shared private export directory
     * @throws Exception if the fixture or archive lookup fails
     */
    @Test
    void keepsOriginalDomainWhenFolderMoves(@TempDir Path storage) throws Exception {
        Identity admin = syncAdmin(new MockHttpServletRequest());
        var cache = mock(GroupsDB.class);
        String id = UUID.randomUUID().toString();
        Path directory = Files.createDirectory(storage.resolve(id));
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class);
             var domains = mockStatic(CloudToolsForCore.class)) {
            constants.when(() -> Constants.getStringExecuteMacro("syncExportStorageDir")).thenReturn(storage.toString());
            constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
            groups.when(GroupsDB::getInstance).thenReturn(cache);
            groups.when(() -> GroupsDB.isGroupEditable(admin, 42)).thenReturn(true);
            when(cache.getGroup(42)).thenReturn(new GroupDetails());
            when(cache.getDomain(42)).thenReturn("first.example");
            domains.when(CloudToolsForCore::getDomainName).thenReturn("first.example");
            groups.when(() -> GroupsDB.getDomainId("first.example")).thenReturn(7);
            Files.createFile(directory.resolve("d7-g42-web.zip"));
            SyncExportStorage.writeRollback(42, "{}");
            assertEquals("web.zip", SyncExportStorage.findArchive(admin, id).downloadName());

            when(cache.getDomain(42)).thenReturn("second.example");
            domains.when(CloudToolsForCore::getDomainName).thenReturn("second.example");
            groups.when(() -> GroupsDB.getDomainId("second.example")).thenReturn(9);
            assertTrue(SyncExportStorage.canAccess(admin, 42));
            assertThrows(java.nio.file.AccessDeniedException.class, () -> SyncExportStorage.findArchive(admin, id));
            try (var snapshots = Files.list(SyncExportStorage.rollbackDirectory())) {
                assertFalse(snapshots.anyMatch(path -> SyncExportStorage.rollbackNames(42).matcher(path.getFileName().toString()).matches()));
            }
        }
    }

    /**
     * Verifies that snapshots written in the same second coexist and can be listed alongside migrated history.
     * @param storage private export root
     * @throws Exception if a snapshot cannot be created or read
     */
    @Test
    void keepsRollbackVersionsSeparateAndAcceptsMigratedNames(@TempDir Path storage) throws Exception {
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getStringExecuteMacro("syncExportStorageDir")).thenReturn(storage.toString());
            assertEquals(storage.resolve("rollback"), SyncExportStorage.rollbackDirectory());
            SyncExportStorage.writeRollback(42, "first");
            SyncExportStorage.writeRollback(42, "second");
            try (var files = Files.list(SyncExportStorage.rollbackDirectory())) {
                var versions = files.toList();
                assertEquals(2, versions.size());
                assertNotEquals(Files.readString(versions.get(0)), Files.readString(versions.get(1)));
                for (Path version : versions) assertTrue(SyncExportStorage.rollbackNames(42).matcher(version.getFileName().toString()).matches());
            }
            assertTrue(SyncExportStorage.rollbackNames(42).matcher("d1-g42_01-01-2024_12-00-00.json").matches());
            assertFalse(SyncExportStorage.rollbackNames(43).matcher("d1-g42_01-01-2024_12-00-00.json").matches());
        }
    }

    @Test
    void stopsBeforeExportingWhenTheFoldersDomainIsUnknown(@TempDir Path webRoot) {
        var servletContext = new MockServletContext(webRoot.toUri().toString());
        var request = new MockHttpServletRequest(servletContext);
        var admin = syncAdmin(request);
        var cache = mock(GroupsDB.class);
        when(cache.getDomain(42)).thenReturn("unmapped.example");

        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class)) {
            constants.when(Constants::getServletContext).thenReturn(servletContext);
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
            when(cache.getGroup(42)).thenReturn(new GroupDetails());
            groups.when(GroupsDB::getInstance).thenReturn(cache);
            groups.when(() -> GroupsDB.isGroupEditable(admin, 42)).thenReturn(true);
            groups.when(() -> GroupsDB.getDomainId("unmapped.example")).thenReturn(-1);
            var exporter = ExportManager.create(request, request.getSession());

            assertThrows(IllegalStateException.class, () -> exporter.exportGroup(42));
            assertNull(request.getAttribute("zipfile"));
            verify(cache, never()).getGroupsTree(42, true, true);
        }
    }

    @Test
    void failsBeforeWritingArchiveWhenPageMediaQueryFails(@TempDir Path webRoot) throws Exception {
        var servletContext = new MockServletContext(webRoot.toUri().toString());
        var request = new MockHttpServletRequest(servletContext);
        var session = request.getSession();
        var admin = syncAdmin(request);
        var entityManager = mock(EntityManager.class);
        @SuppressWarnings("unchecked")
        TypedQuery<Media> query = mock(TypedQuery.class, RETURNS_SELF);
        var databaseFailure = new PersistenceException("Media query failed");
        when(entityManager.createQuery(anyString(), eq(Media.class))).thenReturn(query);
        when(query.getResultList()).thenThrow(databaseFailure);
        GroupDetails folder = new GroupDetails();
        folder.setGroupId(42);
        var groupCache = mock(GroupsDB.class);
        when(groupCache.getGroupsTree(42, true, true)).thenReturn(List.of(folder));
        var connection = mock(Connection.class);
        var statement = mock(PreparedStatement.class);
        var rows = mock(ResultSet.class);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true, false);
        when(rows.getInt("doc_id")).thenReturn(123);

        var writer = mock(JspWriter.class);
        var prop = mock(Prop.class);
        var errorMessage = "The archive could not be created because the page media could not be read.";
        when(prop.getText("components.sync.errorReadingMediaForExport")).thenReturn(errorMessage);

        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class);
             var pool = mockStatic(DBPool.class);
             var jpa = mockStatic(JpaTools.class);
             var messages = mockStatic(Prop.class)) {
            constants.when(Constants::getServletContext).thenReturn(servletContext);
            constants.when(Constants::getInstallName).thenReturn("test");
            constants.when(() -> Constants.getStringExecuteMacro("syncExportStorageDir")).thenReturn(webRoot.toString());
            when(groupCache.getGroup(42)).thenReturn(folder);
            groups.when(GroupsDB::getInstance).thenReturn(groupCache);
            groups.when(() -> GroupsDB.isGroupEditable(admin, 42)).thenReturn(true);
            pool.when(DBPool::getConnectionReadUncommited).thenReturn(connection);
            jpa.when(JpaTools::getEntityManager).thenReturn(entityManager);
            messages.when(() -> Prop.getInstance(request)).thenReturn(prop);
            var exporter = ExportManager.create(request, session);
            exporter.setOut(writer);

            IOException failure = assertThrows(IOException.class, () -> exporter.exportGroup(42));

            assertSame(databaseFailure, failure.getCause());
            assertNull(request.getAttribute("zipfile"));
            verify(writer).println(contains(errorMessage));
            verify(entityManager).close();
            try (var files = Files.walk(webRoot)) {
                assertFalse(files.anyMatch(Files::isRegularFile));
            }
        }
    }
}
