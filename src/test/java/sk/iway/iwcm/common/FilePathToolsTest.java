package sk.iway.iwcm.common;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.ai.rest.AiTempFileRemover;
import sk.iway.iwcm.components.ai.rest.AiTempFileStorage;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.io.FileHistoryBean;
import sk.iway.iwcm.io.FileHistoryDB;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.IwcmInputStream;
import sk.iway.iwcm.io.IwcmOutputStream;
import sk.iway.iwcm.stat.heat_map.HeatMapCleaner;
import sk.iway.iwcm.sync.export.SyncExportStorage;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Verifies the documented domain folders using real CMS file writes, reads and HTTP responses. */
@Execution(ExecutionMode.SAME_THREAD)
class FilePathToolsTest extends BaseWebjetTest {
    @TempDir Path root;
    private Path webroot;
    private final Map<String, String> previous = new HashMap<>();
    private String originalBase;
    private String originalInstallName;
    private RequestBean originalRequest;

    @BeforeEach
    void configure() throws Exception {
        root = root.toRealPath();
        webroot = Files.createDirectory(root.resolve("webapp"));
        originalBase = System.getProperty("webjetTestBasepath");
        System.setProperty("webjetTestBasepath", webroot.toString());
        originalInstallName = Constants.getInstallName();
        originalRequest = SetCharacterEncodingFilter.getCurrentRequestBean();
        for (String name : new String[] {"multiDomainEnabled", "enableStaticFilesExternalDir", "cloudStaticFilesDir",
                "s3Enabled", "iwfs_useDB", "iwfs_useVersioning", "fileHistoryPath"}) {
            previous.put(name, Constants.getString(name));
        }
        Constants.setBoolean("multiDomainEnabled", true);
        Constants.setBoolean("enableStaticFilesExternalDir", true);
        Constants.setBoolean("s3Enabled", false);
        Constants.setBoolean("iwfs_useDB", false);
        Constants.setBoolean("iwfs_useVersioning", false);
        IwcmFsDB.init();
    }

    @AfterEach
    void restore() {
        SetCharacterEncodingFilter.setCurrentRequestBean(originalRequest);
        Constants.setInstallName(originalInstallName);
        if (originalBase == null) System.clearProperty("webjetTestBasepath");
        else System.setProperty("webjetTestBasepath", originalBase);
        previous.forEach(Constants::setString);
        IwcmFsDB.init();
    }

    /** Both documented storage roots isolate domain files while sharing /shared and web application assets. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void separatesFilesBetweenDomains(boolean useFileRoot) throws Exception {
        Path storage = useFileRoot ? webroot.resolve("static-files") : root.resolve("external-static-files");
        Constants.setString("cloudStaticFilesDir", useFileRoot
            ? "{FILE_ROOT}static-files" : storage + File.separator);
        for (String path : new String[] {"/files/reports/document.txt", "/images/gallery/photo.png", "/WEB-INF/imgcache/photo.png"}) {
            selectDomain("WWW.Alpha.Example");
            IwcmFile alpha = write(path, "alpha content");
            Path alphaPath = storage.resolve("alpha.example" + path);
            assertEquals(alphaPath, Path.of(alpha.getPath()));
            assertEquals("alpha content", Files.readString(alphaPath));

            selectDomain("beta.example");
            assertFalse(IwcmFile.fromVirtualPath(path).exists(), path);
            IwcmFile beta = write(path, "beta content");
            Path betaPath = storage.resolve("beta.example" + path);
            assertEquals(betaPath, Path.of(beta.getPath()));
            assertContent(path, "beta content");

            selectDomain("alpha.example");
            assertContent(path, "alpha content");
            write(path, "alpha updated");
            assertContent(path, "alpha updated");
            assertEquals("beta content", Files.readString(betaPath));
            assertTrue(IwcmFile.fromVirtualPath(path).delete(), path);
            assertFalse(Files.exists(alphaPath), path);

            selectDomain("beta.example");
            assertContent(path, "beta content");
            assertFalse(Files.exists(webroot.resolve(path.substring(1))), path);
        }

        String path = "/shared/document.txt";
        selectDomain("alpha.example");
        IwcmFile alpha = write(path, "shared content");
        assertEquals(storage.resolve("shared/shared/document.txt"), Path.of(alpha.getPath()));

        selectDomain("beta.example");
        assertEquals(alpha.getPath(), IwcmFile.fromVirtualPath(path).getPath());
        assertContent(path, "shared content");
        write(path, "shared updated");

        selectDomain("alpha.example");
        assertContent(path, "shared updated");

        for (String asset : new String[] {"/css/site.css", "/jscripts/site.js", "/templates/site/layout.html"}) {
            selectDomain("alpha.example");
            assertEquals(webroot.resolve(asset.substring(1)), Path.of(Tools.getRealPath(asset)));
            selectDomain("beta.example");
            assertEquals(webroot.resolve(asset.substring(1)), Path.of(Tools.getRealPath(asset)));
        }
    }

    /** Cloud uploads use the current domain's temporary directory only when external storage is configured. */
    @Test
    void isolatesCloudTemporaryUploadsByDomain() throws Exception {
        Constants.setInstallName("cloud");
        selectDomain("www.alpha.example");
        Constants.setString("cloudStaticFilesDir", "");
        assertEquals(webroot.resolve("WEB-INF/tmp"), Path.of(Tools.getRealPath("/WEB-INF/tmp/")));

        Path storage = root.resolve("external-static-files");
        Constants.setString("cloudStaticFilesDir", storage + File.separator);
        Path alphaTmp = storage.resolve("a/l/p/alpha.example/WEB-INF/tmp");
        assertEquals(alphaTmp, Path.of(Tools.getRealPath("/WEB-INF/tmp/")));
        String path = "/WEB-INF/tmp/upload/chunk.part";
        write(path, "alpha");
        assertEquals("alpha", Files.readString(alphaTmp.resolve("upload/chunk.part")));
        assertFalse(Files.exists(webroot.resolve("WEB-INF/tmp")));

        selectDomain("beta.example");
        assertFalse(IwcmFile.fromVirtualPath(path).exists());
        assertEquals(storage.resolve("b/e/t/beta.example/WEB-INF/tmp/upload"), Path.of(Tools.getRealPath("WEB-INF/tmp/upload")));
    }

    /** Scheduled cleanup must find the same temporary files as requests, even without a request domain. */
    @ParameterizedTest
    @CsvSource({"true, true", "false, true", "true, false"})
    void cleansTemporaryImagesWithoutARequest(boolean multiDomain, boolean external) throws Exception {
        Constants.setInstallName("cloud");
        Constants.setBoolean("multiDomainEnabled", multiDomain);
        Path storage = root.resolve("external");
        Constants.setString("cloudStaticFilesDir", external ? storage + File.separator : "");
        List<String> domains = List.of("www.alpha.example", "beta.example", "unused.example");
        Instant expired = Instant.now().minus(25, ChronoUnit.HOURS);
        List<Path> oldFiles = new ArrayList<>();
        List<Path> recentFiles = new ArrayList<>();
        for (String domain : domains) {
            if ("unused.example".equals(domain)) continue;
            selectDomain(domain);
            Path heat = Files.createDirectories(Path.of(Tools.getRealPath("/WEB-INF/tmp/heat_map/")));
            Path ai = AiTempFileStorage.getFileFolder();
            Path tile = Files.createTempFile(heat, "tile_", ".png");
            oldFiles.add(Files.setLastModifiedTime(tile, FileTime.from(expired)));
            oldFiles.add(Files.createTempFile(ai, "tmp-ai-img-" + expired.toEpochMilli() + "-", ".png"));
            recentFiles.add(Files.createTempFile(heat, "tile_", ".png"));
            recentFiles.add(Files.createTempFile(ai, AiTempFileStorage.newImageBatchPrefix(), ".png"));
        }

        SetCharacterEncodingFilter.setCurrentRequestBean(null);
        try (var groups = mockStatic(GroupsDB.class); var exports = mockStatic(SyncExportStorage.class)) {
            if (multiDomain && external) {
                GroupsDB db = mock(GroupsDB.class);
                groups.when(GroupsDB::getInstance).thenReturn(db);
                when(db.getAllDomainsList()).thenReturn(domains);
            }
            HeatMapCleaner.main(new String[0]);
            AiTempFileRemover.main(new String[0]);
            exports.verify(() -> SyncExportStorage.removeOldExports(24));
            if (!multiDomain || !external) groups.verifyNoInteractions();
        }
        assertNull(SetCharacterEncodingFilter.getCurrentRequestBean());
        for (Path path : oldFiles) assertFalse(Files.exists(path), path.toString());
        for (Path path : recentFiles) assertTrue(Files.isRegularFile(path), path.toString());
        assertFalse(Files.exists(storage.resolve("u/n/k/unknown")));
        assertFalse(Files.exists(storage.resolve("u/n/u/unused.example")));
    }

    /** A failed cleanup must not prevent the next domain from running or replace the caller's request. */
    @Test
    void restoresRequestAndContinuesAfterCleanupFailure() throws IOException {
        Constants.setString("cloudStaticFilesDir", root.resolve("external") + File.separator);
        selectDomain("caller.example");
        RequestBean caller = SetCharacterEncodingFilter.getCurrentRequestBean();
        List<String> cleaned = new ArrayList<>();
        try (var groups = mockStatic(GroupsDB.class)) {
            GroupsDB db = mock(GroupsDB.class);
            groups.when(GroupsDB::getInstance).thenReturn(db);
            when(db.getAllDomainsList()).thenReturn(List.of("alpha.example", "beta.example"));
            FilePathTools.runTempFileCleanup(() -> {
                String domain = CloudToolsForCore.getDomainName();
                if ("alpha.example".equals(domain)) throw new IOException("Simulated cleanup failure");
                cleaned.add(domain);
            });
        }
        assertEquals(List.of("beta.example"), cleaned);
        assertSame(caller, SetCharacterEncodingFilter.getCurrentRequestBean());
    }

    /** The default history directory follows domain storage even without database partitioning. */
    @ParameterizedTest
    @CsvSource({
        "webjet, true, alpha.example",
        "cloud, true, a/l/p/alpha.example",
        "webjet, false, defaulthost"
    })
    void mapsHistoryInBothDirections(String installName, boolean multiDomain, String folder) throws Exception {
        Constants.setInstallName(installName);
        Constants.setBoolean("multiDomainEnabled", multiDomain);
        Constants.setBoolean("enableStaticFilesExternalDir", false);
        if (multiDomain) selectDomain("www.alpha.example");
        else SetCharacterEncodingFilter.setCurrentRequestBean(null);
        String history = "/WEB-INF/libfilehistory";
        Constants.setString("cloudStaticFilesDir", "");
        assertEquals(webroot.resolve("WEB-INF/libfilehistory"), Path.of(Tools.getRealPath(history + "/")));

        Path storage = root.resolve("external");
        Constants.setString("cloudStaticFilesDir", storage + File.separator);
        Path directory = storage.resolve(folder).resolve("WEB-INF/libfilehistory");
        assertEquals(directory, Path.of(Tools.getRealPath(history)));
        assertEquals(directory, Path.of(Tools.getRealPath(history + "/")));
        assertEquals(history, IwcmFsDB.getVirtualPath(directory.toString()));
        write(history + "/images/123", "revision");
        assertEquals("revision", Files.readString(directory.resolve("images/123")));
        assertFalse(Files.exists(webroot.resolve("WEB-INF/libfilehistory")));
        assertFalse(FilePathTools.isExternalDir(history + "-backup/images/123"));
    }

    /** Custom history paths keep their existing storage mapping, including subdirectories of the default root. */
    @ParameterizedTest
    @ValueSource(strings = {"/history/", "/WEB-INF/libfilehistory/custom/"})
    void preservesCustomHistoryDirectory(String history) {
        Constants.setString("cloudStaticFilesDir", root.resolve("external") + File.separator);
        Constants.setString("fileHistoryPath", history);
        selectDomain("alpha.example");
        String path = history + "images/123";
        assertEquals(webroot.resolve(path.substring(1)), Path.of(Tools.getRealPath(path)));
    }

    /** A background write without a selected domain cannot leave a revision in a shared unknown folder. */
    @Test
    void requiresDomainForExternalMultiDomainHistory() throws Exception {
        Constants.setString("cloudStaticFilesDir", root.resolve("external") + File.separator);
        selectDomain("alpha.example");
        IwcmFile file = write("/images/logo.txt", "alpha");
        SetCharacterEncodingFilter.setCurrentRequestBean(null);
        Constants.setBoolean("iwfs_useVersioning", true);
        try (var databases = mockConstruction(FileHistoryDB.class)) {
            assertFalse(IwcmFsDB.saveFileHistory(file, false));
            assertTrue(databases.constructed().isEmpty());
            assertFalse(Files.exists(root.resolve("external/unknown")));
        }
    }

    /** Versioning saves one copy per change, restores it only in its domain and leaves legacy files untouched. */
    @Test
    void savesAndRestoresHistoryInTheSelectedDomain() throws Exception {
        Path storage = root.resolve("external");
        Constants.setString("cloudStaticFilesDir", storage + File.separator);
        Constants.setBoolean("iwfs_useVersioning", true);
        String path = "/images/logo.txt";
        String history = "/WEB-INF/libfilehistory/images/";
        Path legacy = webroot.resolve("WEB-INF/libfilehistory/images/1");
        Files.createDirectories(legacy.getParent());
        Files.writeString(legacy, "legacy");
        Identity user = new Identity();
        user.setAdmin(true);
        user.setWritableFolders("/images/*");
        var revisions = new ArrayList<FileHistoryBean>();
        try (var groups = mockStatic(GroupsDB.class);
             var databases = mockConstruction(FileHistoryDB.class, (db, context) ->
                 when(db.save(any(FileHistoryBean.class))).thenAnswer(call -> {
                     FileHistoryBean revision = call.getArgument(0);
                     revision.setId(revisions.size() + 1);
                     revisions.add(revision);
                     return true;
                 }))) {
            groups.when(() -> GroupsDB.getDomainId("alpha.example")).thenReturn(11);
            groups.when(() -> GroupsDB.getDomainId("beta.example")).thenReturn(22);
            selectDomain("alpha.example");
            assertFalse(IwcmFile.fromVirtualPath(history + "1").exists());
            IwcmFile original = write(path, "alpha");
            assertEquals(1, revisions.size());
            assertEquals(11, revisions.get(0).getDomainId());
            assertEquals(history, revisions.get(0).getHistoryPath());
            assertEquals("alpha", Files.readString(storage.resolve("alpha.example" + history + "1")));

            selectDomain("beta.example");
            assertFalse(IwcmFile.fromVirtualPath(history + "1").exists());
            assertNull(FileHistoryDB.getFileHistorySourceFile(path, history, 1, 11, user));
            write(path, "beta");
            assertEquals("beta", Files.readString(storage.resolve("beta.example" + history + "2")));

            selectDomain("alpha.example");
            Files.writeString(Path.of(original.getPath()), "changed");
            IwcmFile source = FileHistoryDB.getFileHistorySourceFile(path, history, 1, 11, user);
            assertNotNull(source);
            assertTrue(FileTools.copyFile(source, original));
            assertEquals("alpha", Files.readString(Path.of(original.getPath())));
            assertEquals("beta", Files.readString(storage.resolve("beta.example/images/logo.txt")));
            assertEquals("legacy", Files.readString(legacy));
            assertEquals(3, revisions.size());
        }
    }

    private void selectDomain(String domain) {
        RequestBean request = new RequestBean();
        request.setDomain(domain);
        SetCharacterEncodingFilter.setCurrentRequestBean(request);
    }

    private IwcmFile write(String path, String content) throws Exception {
        IwcmFile file = IwcmFile.fromVirtualPath(path);
        assertEquals(path, file.getVirtualPath());
        IwcmFile parent = file.getParentFile();
        assertTrue(parent.isDirectory() || parent.mkdirs());
        try (IwcmOutputStream output = new IwcmOutputStream(file)) {
            output.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    private void assertContent(String path, String expected) throws Exception {
        byte[] bytes = expected.getBytes(StandardCharsets.UTF_8);
        try (IwcmInputStream input = new IwcmInputStream(path, true)) {
            assertArrayEquals(bytes, input.readAllBytes(), path);
        }
        MockHttpServletRequest request = new MockHttpServletRequest(Constants.getServletContext(), "GET", path);
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertTrue(FilePathTools.writeFileOut(path, request, response), path);
        assertEquals(200, response.getStatus(), path);
        assertArrayEquals(bytes, response.getContentAsByteArray(), path);
    }
}
