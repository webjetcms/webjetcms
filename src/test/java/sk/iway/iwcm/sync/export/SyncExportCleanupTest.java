package sk.iway.iwcm.sync.export;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.components.ai.rest.AiTempFileRemover;
import sk.iway.iwcm.components.ai.rest.AiTempFileStorage;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Verifies the shared storage configuration and scheduled cleanup of imports and exports. */
class SyncExportCleanupTest extends BaseWebjetTest {

    /**
     * Expires completed exports and entire import directories across domains while preserving rollback history.
     * @param temp isolated filesystem root for the scheduled job
     * @throws Exception if the fixture cannot be created or inspected
     */
    @Test
    void cronExpiresCompletedZipsAndUnpackedImports(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("WEB-INF/tmp/sync-export");
        Path expired = oldFile(root.resolve(UUID.randomUUID().toString()), "d1-g42-site.zip");
        Path fileArchive = oldFile(root.resolve(UUID.randomUUID().toString()), "d2-file_archiv_export_site.zip");
        Path recent = Files.createFile(Files.createDirectories(root.resolve(UUID.randomUUID().toString())).resolve("d1-g42-new.zip"));
        Path unfinished = oldFile(root.resolve(UUID.randomUUID().toString()), "export.part");
        Path rollback = oldFile(root.resolve("rollback"), "d1-g42_01-01-2024_12-00-00.json");
        Path unrelated = oldFile(root.resolve("manual"), "keep.zip");
        Path outside = oldFile(temp.resolve("outside"), "d1-g42-outside.zip");
        Files.createSymbolicLink(root.resolve(UUID.randomUUID().toString()), outside.getParent());
        Path mixed = oldFile(root.resolve(UUID.randomUUID().toString()), "d2-g43-old.zip");
        Path note = oldFile(mixed.getParent(), "unrelated.zip");
        Path expiredImport = root.resolve("import-d2-g43-" + UUID.randomUUID());
        oldFile(expiredImport.resolve("content/nested"), "image.png");
        Files.createSymbolicLink(expiredImport.resolve("linked"), outside.getParent());
        Files.setLastModifiedTime(expiredImport, Files.getLastModifiedTime(expired));
        Path archiveImport = root.resolve("import-archive-d2-u41-" + UUID.randomUUID());
        oldFile(archiveImport.resolve("manuals"), "guide.pdf");
        Files.setLastModifiedTime(archiveImport, Files.getLastModifiedTime(expired));
        Path recentArchiveImport = oldFile(root.resolve("import-archive-d1-u42-" + UUID.randomUUID()), "guide.pdf");
        Path recentImport = oldFile(root.resolve("import-d1-g42-" + UUID.randomUUID()), "groups.xml");
        Path manual = oldFile(root.resolve("import-d1-g42-manual"), "groups.xml");
        Files.setLastModifiedTime(manual.getParent(), Files.getLastModifiedTime(expired));

        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var groups = mockStatic(GroupsDB.class);
             var images = mockStatic(AiTempFileStorage.class)) {
            constants.when(() -> Constants.getStringNoDomainAlias("cloudStaticFilesDir")).thenReturn(temp.toString());
            Identity admin = mock(Identity.class);
            when(admin.getUserId()).thenReturn(41);
            when(admin.isAdmin()).thenReturn(true);
            when(admin.isEnabledItem("menuConfig")).thenReturn(true);
            String expiredId = SyncImportStorage.storeConfiguration(admin, InputStream.nullInputStream());
            Path expiredConfig = SyncImportStorage.findConfiguration(admin, expiredId).getParent();
            Files.setLastModifiedTime(expiredConfig, Files.getLastModifiedTime(expired));
            String recentId = SyncImportStorage.storeConfiguration(admin, InputStream.nullInputStream());
            Path recentConfig = SyncImportStorage.findConfiguration(admin, recentId);
            assertEquals(root.resolve("import-config-" + recentId + "/u41.xml"), recentConfig);
            assertEquals(root.resolve("rollback"), SyncExportStorage.rollbackDirectory());
            Path manualConfig = oldFile(root.resolve("import-config-manual"), "settings.xml");
            Files.setLastModifiedTime(manualConfig.getParent(), Files.getLastModifiedTime(expired));
            AiTempFileRemover.main(new String[0]);
            AiTempFileRemover.main(new String[0]);
            groups.verifyNoInteractions();
            images.verify(() -> AiTempFileStorage.removeOldTempFiles(24), times(2));
            assertFalse(Files.exists(expired.getParent()));
            assertFalse(Files.exists(fileArchive.getParent()));
            assertFalse(Files.exists(mixed));
            assertFalse(Files.exists(expiredImport));
            assertFalse(Files.exists(archiveImport));
            assertTrue(Files.isRegularFile(recentArchiveImport));
            assertFalse(Files.exists(expiredConfig));
            assertNull(SyncImportStorage.findConfiguration(admin, expiredId));
            for (Path retained : List.of(recent, unfinished, rollback, unrelated, outside, note, recentImport, manual, recentConfig, manualConfig)) {
                assertTrue(Files.isRegularFile(retained), retained.toString());
            }
        }
    }

    /** Automatic storage follows the installation root, while explicit settings retain their original meaning. */
    @Test
    void resolvesAutomaticAndExplicitRoots(@TempDir Path temp) throws IOException {
        Path web = Files.createDirectory(temp.resolve("web")).toRealPath();
        Path external = Files.createDirectory(temp.resolve("external"));
        Path local = web.resolve("WEB-INF/tmp/sync-export");
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(Constants::getServletContext).thenReturn(webContext(web));
            assertEquals("auto", Constants.getString("syncExportStorageDir"));
            constants.when(() -> Constants.getStringNoDomainAlias("cloudStaticFilesDir")).thenReturn("");
            assertEquals(local, SyncExportStorage.storageRoot());

            Files.createDirectory(web.resolve("static-files"));
            constants.when(() -> Constants.getStringNoDomainAlias("cloudStaticFilesDir")).thenReturn("{FILE_ROOT}static-files/");
            assertEquals(web.resolve("static-files/WEB-INF/tmp/sync-export"), SyncExportStorage.storageRoot());

            constants.when(() -> Constants.getStringNoDomainAlias("cloudStaticFilesDir")).thenReturn(external + "/");
            assertEquals(external.resolve("WEB-INF/tmp/sync-export"), SyncExportStorage.storageRoot());
            constants.when(() -> Constants.getString("syncExportStorageDir")).thenReturn("{ROOT_PATH}WEB-INF/tmp/sync-export/");
            assertEquals(local, SyncExportStorage.storageRoot());
            constants.when(() -> Constants.getString("syncExportStorageDir")).thenReturn(temp.resolve("custom").toString());
            assertEquals(temp.resolve("custom"), SyncExportStorage.storageRoot());
        }
    }

    /** Missing or invalid external storage must never redirect a write into the application. */
    @Test
    void rejectsUnavailableAutomaticStorage(@TempDir Path temp) throws IOException {
        Path web = Files.createDirectory(temp.resolve("web"));
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(Constants::getServletContext).thenReturn(webContext(web));
            for (String root : List.of(temp.resolve("missing").toString(), Files.createFile(temp.resolve("file")).toString(),
                    "relative/", temp + "/{DOMAIN_NAME}/")) {
                constants.when(() -> Constants.getStringNoDomainAlias("cloudStaticFilesDir")).thenReturn(root);
                assertThrows(IOException.class, () -> SyncExportStorage.writeRollback(42, "history"), root);
            }
            assertFalse(Files.exists(web.resolve("WEB-INF")));
            assertFalse(Files.exists(temp.resolve("missing")));
        }
    }

    /** Checks that a domain override cannot redirect exports away from the scheduled job's directory. */
    @Test
    void usesInstallationSettingEvenWhenDomainOverridesAreEnabled(@TempDir Path temp) throws IOException {
        String key = "syncExportStorageDir";
        String domain = "export-storage-test.example";
        String override = domain + "-" + key;
        RequestBean request = new RequestBean();
        request.setDomain(domain);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var requests = mockStatic(SetCharacterEncodingFilter.class);
             var domains = mockStatic(MultiDomainFilter.class)) {
            constants.when(Constants::isConstantsAliasSearch).thenReturn(true);
            constants.when(() -> Constants.getStringNoDomainAlias("cloudStaticFilesDir")).thenReturn(temp.toString());
            requests.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(request);
            domains.when(() -> MultiDomainFilter.getDomainAlias(domain)).thenReturn(domain);
            Constants.setString(override, "/domain-specific/export-storage-test");
            Constants.setString(domain + "-cloudStaticFilesDir", temp.resolve("domain").toString());
            try {
                assertEquals("auto", Constants.getString(key));
                assertEquals(temp.resolve("domain").toString(), Constants.getString("cloudStaticFilesDir"));
                Path root = SyncExportStorage.storageRoot();
                assertEquals(temp.resolve("WEB-INF/tmp/sync-export"), root);
                requests.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(null);
                assertEquals(root, SyncExportStorage.storageRoot());
            } finally {
                Constants.deleteConstant(override);
                Constants.deleteConstant(domain + "-cloudStaticFilesDir");
            }
        }
    }

    /** A request-dependent storage root would point the scheduled job at a different directory. */
    @Test
    void rejectsRequestDependentStorageRoot() {
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getString("syncExportStorageDir")).thenReturn("/private/{DOMAIN_NAME}/exports");
            assertThrows(IOException.class, SyncExportStorage::storageRoot);
        }
    }

    private static MockServletContext webContext(Path web) {
        return new MockServletContext() {
            @Override public String getRealPath(String path) { return web.toString(); }
        };
    }

    private static Path oldFile(Path directory, String name) throws IOException {
        Path file = Files.createFile(Files.createDirectories(directory).resolve(name));
        return Files.setLastModifiedTime(file, FileTime.from(Instant.now().minus(25, ChronoUnit.HOURS)));
    }
}
