package sk.iway.iwcm.io.s3;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Verifies routing boundaries independently of the S3 server. */
class S3PathTest extends BaseWebjetTest {
    private final Map<String, String> previous = new HashMap<>();
    private String previousBase;
    @TempDir Path webroot;

    @BeforeEach
    void configure() {
        previousBase = System.getProperty("webjetTestBasepath");
        System.setProperty("webjetTestBasepath", webroot.toString());
        for (String name : new String[] {"s3Enabled", "s3UseForDirs", "multiDomainEnabled", "enableStaticFilesExternalDir", "cloudStaticFilesDir"}) {
            previous.put(name, Constants.getString(name));
        }
        Constants.setBoolean("s3Enabled", true);
        Constants.setBoolean("multiDomainEnabled", false);
        Constants.setString("cloudStaticFilesDir", "");
        Constants.setString("s3UseForDirs", "/files,/images/,/shared,/WEB-INF/imgcache/,/WEB-INF/formfiles/");
    }

    @AfterEach
    void restore() {
        previous.forEach(Constants::setString);
        if (previousBase == null) System.clearProperty("webjetTestBasepath");
        else System.setProperty("webjetTestBasepath", previousBase);
    }

    @Test
    void createsOnlyLocalParentsAndMakesAnExistingS3DirectoryVisible() throws Exception {
        Constants.setString("s3UseForDirs", "/files/customer/assets,/files/customer/assets/nested/more,/images");
        Path parent = webroot.resolve("files/customer");
        try (var storageFactory = mockStatic(S3Storage.class)) {
            Constants.setBoolean("s3Enabled", false);
            S3Path.createLocalParentDirectories();
            assertFalse(Files.exists(parent));

            Constants.setBoolean("s3Enabled", true);
            S3Path.createLocalParentDirectories();
            Files.writeString(parent.resolve("local.txt"), "keep");
            S3Path.createLocalParentDirectories();
            storageFactory.verifyNoInteractions();
            assertEquals("keep", Files.readString(parent.resolve("local.txt")));
            assertFalse(Files.exists(parent.resolve("assets")));
            assertFalse(Files.exists(webroot.resolve("images")));

            S3Storage storage = mock(S3Storage.class);
            storageFactory.when(S3Storage::getInstance).thenReturn(storage);
            String key = "defaulthost/files/customer/assets";
            when(storage.metadata(key)).thenReturn(new S3Storage.Metadata(key, true, 0, 0, ""));
            IwcmFile[] customers = IwcmFile.fromVirtualPath("/files").listFiles();
            assertEquals(1, customers.length);
            assertEquals("customer", customers[0].getName());
            IwcmFile[] assets = customers[0].listFiles(IwcmFile::isDirectory);
            assertEquals(1, assets.length);
            assertEquals("assets", assets[0].getName());
            assertTrue(assets[0].isS3());
        }
    }

    @Test
    void initializesOnlyEligibleS3RootsInTheirDomainNamespaces() {
        Constants.setString("s3UseForDirs", "/images,/shared,/admin,/WEB-INF/tmp");
        Constants.setBoolean("multiDomainEnabled", true);
        Constants.setBoolean("enableStaticFilesExternalDir", true);
        var originalRequest = SetCharacterEncodingFilter.getCurrentRequestBean();
        GroupsDB groups = mock(GroupsDB.class);
        when(groups.getAllDomainsList()).thenReturn(List.of("www.alpha.example", "beta.example"));
        S3Storage storage = mock(S3Storage.class);
        try (var groupFactory = mockStatic(GroupsDB.class); var storageFactory = mockStatic(S3Storage.class)) {
            groupFactory.when(GroupsDB::getInstance).thenReturn(groups);
            storageFactory.when(S3Storage::getInstance).thenReturn(storage);
            when(storage.mkdirs(org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
            Constants.setBoolean("s3Enabled", false);
            S3Path.initializeDirectories();
            storageFactory.verifyNoInteractions();
            groupFactory.verifyNoInteractions();

            Constants.setBoolean("s3Enabled", true);
            S3Path.initializeDirectories();
            verify(storage).mkdirs("alpha.example/images");
            verify(storage).mkdirs("beta.example/images");
            verify(storage).mkdirs("shared/shared");
            verifyNoMoreInteractions(storage);
        }
        assertSame(originalRequest, SetCharacterEncodingFilter.getCurrentRequestBean());
    }

    @Test
    void preservesConflictingFilesAndContinuesWithOtherRoots() throws Exception {
        Constants.setString("s3UseForDirs", "/reports/archive,/files/customer/assets");
        Path reports = Files.writeString(webroot.resolve("reports"), "existing file");
        S3Path.createLocalParentDirectories();
        assertEquals("existing file", Files.readString(reports));
        assertTrue(Files.isDirectory(webroot.resolve("files/customer")));
    }

    @Test
    void createsExternalParentsForEachDomainAndTheSharedFolder() {
        Path storage = webroot.resolve("external");
        Constants.setString("cloudStaticFilesDir", storage + File.separator);
        Constants.setBoolean("multiDomainEnabled", true);
        Constants.setBoolean("enableStaticFilesExternalDir", true);
        Constants.setString("s3UseForDirs", "/files/customer/assets,/shared/team/assets");
        var originalRequest = SetCharacterEncodingFilter.getCurrentRequestBean();
        GroupsDB groups = mock(GroupsDB.class);
        when(groups.getAllDomainsList()).thenReturn(List.of("www.alpha.example", "beta.example"));
        try (var groupFactory = mockStatic(GroupsDB.class)) {
            groupFactory.when(GroupsDB::getInstance).thenReturn(groups);
            S3Path.createLocalParentDirectories();
        }
        assertTrue(Files.isDirectory(storage.resolve("alpha.example/files/customer")));
        assertTrue(Files.isDirectory(storage.resolve("beta.example/files/customer")));
        assertTrue(Files.isDirectory(storage.resolve("shared/shared/team")));
        assertFalse(Files.exists(storage.resolve("unknown")));
        assertSame(originalRequest, SetCharacterEncodingFilter.getCurrentRequestBean());
    }

    /** Both the directory itself and its descendants select S3. */
    @ParameterizedTest
    @ValueSource(strings = {"/files", "/files/", "/files/žltý súbor.pdf", "/images//gallery/test.png", "/WEB-INF/formfiles/test.pdf"})
    void routesConfiguredDirectories(String path) { assertTrue(S3Path.usesS3(path)); }

    /** Similar prefixes and executable or temporary resources never select S3. */
    @ParameterizedTest
    @ValueSource(strings = {"/files-other/a", "/images2/a", "/files/test.JSP", "/files/test.jspx", "/files/test.class", "/admin/a", "/WEB-INF/tmp/chunk"})
    void excludesOtherResources(String path) { assertFalse(S3Path.usesS3(path)); }

    /** Traversal must not cross a configured storage boundary. */
    @ParameterizedTest
    @ValueSource(strings = {"/files/../secret", "/files/./test", "/files/..\\secret"})
    void rejectsTraversal(String path) { assertThrows(IllegalArgumentException.class, () -> S3Path.usesS3(path)); }

    /** Disabled storage does not resolve a domain or require connection settings. */
    @Test
    void disabledStorageStaysLocal() {
        Constants.setBoolean("s3Enabled", false);
        assertFalse(S3Path.usesS3("/files/test"));
        assertFalse(S3Path.usesS3(null));
    }

    /** All paths use the default prefix unless both domain settings are enabled. */
    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false"})
    void usesDefaultNamespace(boolean multiDomain, boolean externalDirs) {
        Constants.setBoolean("multiDomainEnabled", multiDomain);
        Constants.setBoolean("enableStaticFilesExternalDir", externalDirs);
        assertEquals("defaulthost/", S3Path.namespace("/files/test"));
        assertEquals("defaulthost/", S3Path.namespace("/shared/test"));
        assertEquals("defaulthost/", S3Path.namespace("/WEB-INF/imgcache/shared/test"));
    }
}
