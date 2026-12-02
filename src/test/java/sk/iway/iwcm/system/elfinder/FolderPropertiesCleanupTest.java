package sk.iway.iwcm.system.elfinder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.*;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;

import cn.bluejoe.elfinder.controller.executors.RmCommandExecutor;
import cn.bluejoe.elfinder.service.FsItem;
import cn.bluejoe.elfinder.service.FsSecurityChecker;
import cn.bluejoe.elfinder.service.FsVolume;
import sk.iway.iwcm.*;
import sk.iway.iwcm.common.FileBrowserTools;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Real cleanup service and rm dispatch; only identity/bootstrap, storage and side effects are adapted. */
class FolderPropertiesCleanupTest {
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private FolderPropertiesRepository repository;
    private final List<List<String>> repositoryCalls = new ArrayList<>();
    private Identity actor;
    private MockHttpServletRequest request;
    private MockedStatic<Tools> tools;
    private MockedStatic<UsersDB> users;
    private MockedStatic<FsService> fsUsers;
    private Prop prop;
    private final List<String> lifecycle = new ArrayList<>();
    private int previousDbType;

    private <T extends AutoCloseable> T keep(T mock) { isolation.add(mock); return mock; }
    private static AssertionError forbidden(Object method) { return new AssertionError("Unexpected entry: " + method); }

    @BeforeEach
    void isolate() throws Exception {
        // Install before any application bootstrap or JPA/validation factory, including in subclasses.
        keep(mockStatic(DBPool.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getArray" -> new String[0];
            case "getBoolean" -> false;
            case "getInt" -> 0;
            case "getInstallName" -> "f028-dummy";
            case "getString", "getStringExecuteMacro" -> "";
            default -> throw forbidden(call.getMethod());
        }));
        previousDbType = Constants.DB_TYPE;
        Constants.DB_TYPE = Constants.DB_MYSQL;
        keep(mockStatic(InitServlet.class, call -> {
            if (Set.of("isTypeCloud", "isWebjetInitialized").contains(call.getMethod().getName())) return false;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(GroupsDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(DocDB.class, call -> { throw forbidden(call.getMethod()); }));
        users = keep(mockStatic(UsersDB.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return actor;
            if (call.getMethod().getName().equals("isFolderWritable")) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        prop = mock(Prop.class, call -> {
            if (call.getMethod().getName().equals("getText")) return "dummy denied";
            throw forbidden(call.getMethod());
        });
        keep(mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return prop;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(PropDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(ConfDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(Cache.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(PathFilter.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(Adminlog.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(FileIndexerTools.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(FileIndexer.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(SendMail.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(WebjetEventPublisher.class, call -> { throw forbidden(call.getMethod()); }));
        tools = keep(mockStatic(Tools.class, call -> {
            if (Set.of("isEmpty", "replace").contains(call.getMethod().getName())) return call.callRealMethod();
            if (call.getMethod().getName().equals("getSpringBean")) {
                assertArrayEquals(new Object[]{"folderPropertiesRepository", FolderPropertiesRepository.class}, call.getArguments());
                lifecycle.add("repository");
                return repository;
            }
            throw forbidden(call.getMethod());
        }));
        fsUsers = keep(mockStatic(FsService.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return actor;
            throw forbidden(call.getMethod());
        }));
        actor = new Identity();
        actor.setUserId(42);
        actor.setAdmin(true);
        actor.setWritableFolders("/files/\n/files/a/\n/files/a_/\n/\n/files/mixed/\n/files/Mixed/");
        request = new MockHttpServletRequest();
        repository = mock(FolderPropertiesRepository.class, call -> {
            assertEquals("deleteByPathOrDescendants", call.getMethod().getName());
            repositoryCalls.add(List.of(call.getArgument(0), call.getArgument(1)));
            lifecycle.add("delete-properties");
            return null;
        });
    }

    @AfterEach
    void release() throws Exception {
        Constants.DB_TYPE = previousDbType;
        for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/files/a", "/files/a/", "/files/a//"})
    void exactTargetAndDescendantsOnly(String path) {
        assertTrue(actor.isFolderWritable(path));
        assertFalse(actor.isFolderWritable("/files/ab"));
        assertFalse(actor.isFolderWritable("/files/a/child"), "F-027 descendant policy remains outside cleanup");
        FolderPropertiesService.deleteFolderProperties(path, request);

        assertEquals(List.of(List.of("/files/a", "/files/a/%")), repositoryCalls);
    }

    @Test
    void permittedUnderscoreIsLiteral() {
        assertFalse(FileBrowserTools.hasForbiddenSymbol("/files/a_"));
        FolderPropertiesService.deleteFolderProperties("/files/a_", request);

        assertEquals(List.of(List.of("/files/a!_", "/files/a!_/%")), repositoryCalls);
    }

    /** SQL Server alone treats the opening bracket as a LIKE metacharacter. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void escapesBracketsOnlyOnSqlServer(boolean sqlServer) {
        Constants.DB_TYPE = sqlServer ? Constants.DB_MSSQL : Constants.DB_MYSQL;
        String path = "/files/a[bc]_";
        actor.setWritableFolders(path + "/");
        FolderPropertiesService.deleteFolderProperties(path, request);
        String exact = sqlServer ? "/files/a![bc]!_" : "/files/a[bc]!_";
        assertEquals(List.of(List.of(exact, exact + "/%")), repositoryCalls);
    }

    @Test
    void trailingSpaceIsPartOfTheFolderName() {
        actor.setWritableFolders("/files/*");
        assertTrue(actor.isFolderWritable("/files/a "));
        FolderPropertiesService.deleteFolderProperties("/files/a ", request);

        assertEquals(List.of(List.of("/files/a ", "/files/a /%")), repositoryCalls);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/files/a%b", "/files/a!b"})
    void currentPermissionPolicyRejectsForbiddenPatternCharacters(String path) {
        assertTrue(FileBrowserTools.hasForbiddenSymbol(path));
        assertFalse(actor.isFolderWritable(path));
        FolderPropertiesService.deleteFolderProperties(path, request);
        assertNoCleanup();
    }

    @ParameterizedTest
    @CsvSource({"/files/a%b,/files/a!%b", "/files/a!b,/files/a!!b", "/files/a\\b,/files/a\\b"})
    void escapesLiteralPatternCharacters(String path, String exact) {
        actor = mock(Identity.class);
        when(actor.isFolderWritable(path)).thenReturn(true);
        FolderPropertiesService.deleteFolderProperties(path, request);
        assertEquals(List.of(List.of(exact, exact + "/%")), repositoryCalls);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void blankInputDoesNotLookUpIdentityOrRepository(String path) {
        FolderPropertiesService.deleteFolderProperties(path, request);
        users.verifyNoInteractions();
        assertNoCleanup();
    }

    @Test
    void deniedTargetNeverReachesRepository() {
        FolderPropertiesService.deleteFolderProperties("/files/ab", request);
        assertNoCleanup();
    }

    @Test
    void rootRetainsItsSingleSlashPrefix() {
        FolderPropertiesService.deleteFolderProperties("/", request);

        assertEquals(List.of(List.of("/", "/%")), repositoryCalls);
    }

    @ParameterizedTest
    @ValueSource(strings = {"success", "failed-delete", "denied-item", "denied-parent", "file", "denied-service"})
    void rmDispatchPreservesDeleteAndPermissionConditions(String scenario) throws Exception {
        var fs = mock(cn.bluejoe.elfinder.service.FsService.class);
        var volume = mock(FsVolume.class);
        var item = mock(FsItem.class);
        var parent = mock(FsItem.class);
        var checker = mock(FsSecurityChecker.class);
        when(fs.fromHash("dummy-a")).thenReturn(item);
        when(fs.getHash(item)).thenReturn("dummy-a");
        when(fs.getSecurityChecker()).thenReturn(checker);
        when(item.getVolume()).thenReturn(volume); when(parent.getVolume()).thenReturn(volume);
        when(volume.getParent(item)).thenReturn(parent);
        when(volume.getPath(parent)).thenReturn("denied-parent".equals(scenario) ? "/denied" : "/files");
        when(volume.getPath(item)).thenReturn("denied-service".equals(scenario) ? "/files/ab" : "/files/a");
        when(volume.getName(item)).thenReturn("dummy-a");
        when(volume.isFolder(item)).thenReturn(!"file".equals(scenario));
        when(checker.isWritable(fs, item)).thenReturn(!"denied-item".equals(scenario));
        when(volume.deleteFolder(item)).thenAnswer(call -> { lifecycle.add("delete-folder"); return !"failed-delete".equals(scenario); });
        when(volume.deleteFile(item)).thenAnswer(call -> { lifecycle.add("delete-file"); return true; });
        request.setParameter("targets[]", "dummy-a");
        JSONObject result = new JSONObject();
        new RmCommandExecutor().execute(fs, request, null, result);
        boolean success = Set.of("success", "file", "denied-service").contains(scenario);
        assertEquals(success ? List.of("dummy-a") : List.of(), Arrays.asList((Object[]) result.get("removed")));
        assertEquals(!success, result.has("error"));
        if ("success".equals(scenario)) {

            assertEquals(List.of(List.of("/files/a", "/files/a/%")), repositoryCalls);
            assertEquals(List.of("delete-folder", "repository", "delete-properties"), lifecycle);
        } else {
            assertNoCleanup();
            verify(volume, times("denied-service".equals(scenario) ? 1 : 0)).getPath(item);
        }
        verify(volume, times(Set.of("success", "failed-delete", "denied-service").contains(scenario) ? 1 : 0)).deleteFolder(item);
        verify(volume, times("file".equals(scenario) ? 1 : 0)).deleteFile(item);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/files/a_", "/files/a_/", "/files/a\\child"})
    void volumeAndFsItemRetainSupportedPathShape(String rawPath) throws Exception {
        var volume = mock(IwcmFsVolume.class, CALLS_REAL_METHODS);
        var file = mock(sk.iway.iwcm.io.IwcmFile.class);
        var root = mock(sk.iway.iwcm.io.IwcmFile.class);
        var item = mock(FsItem.class);
        volume._rootDir = root;
        doReturn(file).when(volume).asFile(item);
        when(root.getAbsolutePath()).thenReturn("/dummy-root/");
        when(file.getAbsolutePath()).thenReturn("/dummy-root" + rawPath);
        when(item.getVolume()).thenReturn(volume);
        var fs = mock(cn.bluejoe.elfinder.service.FsService.class);
        assertEquals(rawPath.replace('\\', '/'), new cn.bluejoe.elfinder.controller.executor.FsItemEx(item, fs).getPath());
        assertNoCleanup();
    }

    private void assertNoCleanup() {
        assertTrue(repositoryCalls.isEmpty());
        assertFalse(lifecycle.contains("repository"));
        verifyNoInteractions(repository);
    }
}
