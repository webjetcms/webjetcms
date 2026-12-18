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

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.components.ai.rest.AiTempFileRemover;
import sk.iway.iwcm.components.ai.rest.AiTempFileStorage;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;

/** Verifies scheduled cleanup against the on-disk export and rollback layouts. */
class SyncExportCleanupTest {

    /**
     * Expires completed exports and entire import directories across domains while preserving rollback history.
     * @param temp isolated filesystem root for the scheduled job
     * @throws Exception if the fixture cannot be created or inspected
     */
    @Test
    void cronExpiresCompletedZipsAndUnpackedImports(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("private");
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
            constants.when(() -> Constants.getStringExecuteMacro("syncExportStorageDir")).thenReturn(root.toString());
            Identity admin = mock(Identity.class);
            when(admin.getUserId()).thenReturn(41);
            when(admin.isAdmin()).thenReturn(true);
            when(admin.isEnabledItem("menuConfig")).thenReturn(true);
            String expiredId = SyncImportStorage.storeConfiguration(admin, InputStream.nullInputStream());
            Path expiredConfig = SyncImportStorage.findConfiguration(admin, expiredId).getParent();
            Files.setLastModifiedTime(expiredConfig, Files.getLastModifiedTime(expired));
            String recentId = SyncImportStorage.storeConfiguration(admin, InputStream.nullInputStream());
            Path recentConfig = SyncImportStorage.findConfiguration(admin, recentId);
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

    /** Checks that a domain override cannot redirect exports away from the scheduled job's directory. */
    @Test
    void usesInstallationSettingEvenWhenDomainOverridesAreEnabled() {
        String key = "syncExportStorageDir";
        String domain = "export-storage-test.example";
        String override = domain + "-" + key;
        String originalSetting = Constants.getString(key);
        RequestBean request = new RequestBean();
        request.setDomain(domain);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
             var requests = mockStatic(SetCharacterEncodingFilter.class);
             var domains = mockStatic(MultiDomainFilter.class)) {
            constants.when(Constants::isConstantsAliasSearch).thenReturn(true);
            requests.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(request);
            domains.when(() -> MultiDomainFilter.getDomainAlias(domain)).thenReturn(domain);
            Constants.setString(override, "/domain-specific/export-storage-test");
            try {
                assertEquals(originalSetting, Constants.getString(key));
            } finally {
                Constants.deleteConstant(override);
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

    private static Path oldFile(Path directory, String name) throws IOException {
        Path file = Files.createFile(Files.createDirectories(directory).resolve(name));
        return Files.setLastModifiedTime(file, FileTime.from(Instant.now().minus(25, ChronoUnit.HOURS)));
    }
}
