package sk.iway.iwcm.system.elfinder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Modifier;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
    protected final Map<Long, FolderPropertiesEntity> rows = new LinkedHashMap<>();
    protected FolderPropertiesRepository repository;
    protected final List<List<String>> repositoryCalls = new ArrayList<>();
    protected Identity actor;
    protected MockHttpServletRequest request;
    private MockedStatic<Tools> tools;
    private MockedStatic<UsersDB> users;
    private MockedStatic<FsService> fsUsers;
    private Prop prop;
    private Map<Long, Map<String, Object>> before;
    protected List<Long> removed = List.of();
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
        String[] paths = {"/files/a", "/files/a/", "/files/a/child", "/files/a/child/deep", "/files/ab", "/files/ab/child",
            "/files/ab/child/deep", "/unrelated", "/files/a_", "/files/a_/child", "/files/ax", "/files/ax/child",
            "/files/a_b", "/files/a_b/child", "/files/a%b", "/files/a%b/child", "/files/axxb", "/files/axxb/child",
            "/files/a!b", "/files/a!b/child", "/files/a\\b", "/files/a\\b/child", "/", "/files/Mixed", "/files/Mixed/child",
            "/files/mixedSibling", "/files/a ", "/files/a /child",
            "/files/a[bc]", "/files/a[bc]/", "/files/a[bc]/child", "/files/a[bc]/child/deep",
            "/files/a[bc]sibling", "/files/a[bc]sibling/child", "/files/ac", "/files/ac/child", "/files/ac/child/deep",
            "/files/a[b-c]", "/files/a[b-c]/child", "/files/a[", "/files/a[/child", "/files/a]", "/files/a]/child",
            "/files/a[[b]]", "/files/a[[b]]/child", "/files/[bc]/a", "/files/[bc]/a/child",
            "/files/b/a", "/files/b/a/child", "/files/c/a", "/files/c/a/child",
            "/files/a[bc]_", "/files/a[bc]_/child"};
        for (int i = 0; i < paths.length; i++) {
            var row = new FolderPropertiesEntity();
            row.setId((long) i + 1); row.setDirUrl(paths[i]); row.setIndexFullText(i % 2 == 0);
            row.setLogonDocId(1000 + i); row.setPasswordProtected("dummy-groups-" + i);
            rows.put(row.getId(), row);
        }
        before = snapshot(rows.values());
        openRepository();
    }

    protected void openRepository() {
        repository = mock(FolderPropertiesRepository.class, call -> {
            assertEquals("deleteByPathOrDescendants", call.getMethod().getName());
            String exact = call.getArgument(0), pattern = call.getArgument(1);
            recordCall(exact, pattern);
            rows.values().removeIf(row -> like(row.getDirUrl().toLowerCase(Locale.ROOT), exact)
                || like(row.getDirUrl().toLowerCase(Locale.ROOT), pattern));
            return null;
        });
    }

    protected void recordCall(String exact, String pattern) {
        repositoryCalls.add(List.of(exact, pattern)); lifecycle.add("delete-properties");
    }
    protected Collection<FolderPropertiesEntity> reloadedRows() { return rows.values(); }
    protected void closeRepository() { }

    @AfterEach
    void release() throws Exception {
        try {
            var expected = new LinkedHashMap<>(before);
            removed.forEach(expected::remove);
            assertEquals(expected, snapshot(reloadedRows()), "Exact remaining IDs and every entity field after cleanup");
        } finally {
            try { closeRepository(); }
            finally {
                Constants.DB_TYPE = previousDbType;
                for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/files/a", "/files/a/", "/files/a//"})
    void exactTargetAndDescendantsOnly(String path) {
        assertTrue(actor.isFolderWritable(path));
        assertFalse(actor.isFolderWritable("/files/ab"));
        assertFalse(actor.isFolderWritable("/files/a/child"), "F-027 descendant policy remains outside cleanup");
        FolderPropertiesService.deleteFolderProperties(path, request);
        removed = List.of(1L, 2L, 3L, 4L);
        assertEquals(List.of(List.of("/files/a", "/files/a/%")), repositoryCalls);
    }

    @Test
    void permittedUnderscoreIsLiteral() {
        assertFalse(FileBrowserTools.hasForbiddenSymbol("/files/a_"));
        FolderPropertiesService.deleteFolderProperties("/files/a_", request);
        removed = List.of(9L, 10L);
        assertEquals(List.of(List.of("/files/a!_", "/files/a!_/%")), repositoryCalls);
    }

    static Stream<Arguments> bracketPaths() {
        List<Arguments> paths = List.of(
            Arguments.of("/files/a[bc]", "/files/a[bc]", "/files/a![bc]", List.of(29L, 30L, 31L, 32L)),
            Arguments.of("/files/a[b-c]", "/files/a[b-c]", "/files/a![b-c]", List.of(38L, 39L)),
            Arguments.of("/files/a[", "/files/a[", "/files/a![", List.of(40L, 41L)),
            Arguments.of("/files/a]", "/files/a]", "/files/a]", List.of(42L, 43L)),
            Arguments.of("/files/a[[b]]", "/files/a[[b]]", "/files/a![![b]]", List.of(44L, 45L)),
            Arguments.of("/files/[bc]/a", "/files/[bc]/a", "/files/![bc]/a", List.of(46L, 47L)),
            Arguments.of("/files/a[bc]_", "/files/a[bc]!_", "/files/a![bc]!_", List.of(52L, 53L))
        );
        return Stream.of(Constants.DB_MSSQL, Constants.DB_MYSQL, Constants.DB_ORACLE, Constants.DB_PGSQL)
            .flatMap(type -> paths.stream().flatMap(path -> Stream.of("", "/").map(suffix ->
                Arguments.of(type, path.get()[0], path.get()[1], path.get()[2], path.get()[3], suffix))));
    }

    /** Checks exact bound patterns for each DB type; this does not execute a SQL Server or Oracle engine. */
    @ParameterizedTest
    @MethodSource("bracketPaths")
    void bracketsAreLiteralWithoutAddingInvalidEscapesToOtherDatabases(int dbType, String path,
            String standardPattern, String sqlServerPattern, List<Long> expectedIds, String suffix) {
        Constants.DB_TYPE = dbType;
        actor.setWritableFolders("/files/\n" + path + "/");
        assertFalse(FileBrowserTools.hasForbiddenSymbol(path));
        assertTrue(actor.isFolderWritable(path + suffix));
        assertFalse(actor.isFolderWritable("/files/ab"));
        FolderPropertiesService.deleteFolderProperties(path + suffix, request);
        removed = expectedIds;
        String expectedPattern = dbType == Constants.DB_MSSQL ? sqlServerPattern : standardPattern;
        assertEquals(List.of(List.of(expectedPattern, expectedPattern + "/%")), repositoryCalls);
    }

    @Test
    void trailingSpaceIsPartOfTheFolderName() {
        actor.setWritableFolders("/files/*");
        assertTrue(actor.isFolderWritable("/files/a "));
        FolderPropertiesService.deleteFolderProperties("/files/a ", request);
        removed = List.of(27L, 28L);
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
    @ValueSource(strings = {"/files/a%b", "/files/a!b", "/files/a\\b"})
    void defensiveServicePatternEscapingWithInjectedPermission(String path) {
        // These are service robustness cases, not claims of accepted current elFinder names.
        actor = mock(Identity.class);
        when(actor.isFolderWritable(path)).thenReturn(true);
        FolderPropertiesService.deleteFolderProperties(path, request);
        if (path.contains("%")) { removed = List.of(15L, 16L); assertEquals("/files/a!%b/%", repositoryCalls.get(0).get(1)); }
        else if (path.contains("!")) { removed = List.of(19L, 20L); assertEquals("/files/a!!b/%", repositoryCalls.get(0).get(1)); }
        else { removed = List.of(21L, 22L); assertEquals("/files/a\\b/%", repositoryCalls.get(0).get(1)); }
        assertEquals(repositoryCalls.get(0).get(1).substring(0, repositoryCalls.get(0).get(1).length() - 2), repositoryCalls.get(0).get(0));
        verify(actor).isFolderWritable(path);
        verifyNoMoreInteractions(actor);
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
    void deniedTargetLeavesEveryRecordUnchanged() {
        FolderPropertiesService.deleteFolderProperties("/files/ab", request);
        assertNoCleanup();
    }

    @Test
    void rootRetainsItsSingleSlashPrefix() {
        FolderPropertiesService.deleteFolderProperties("/", request);
        removed = before.keySet().stream().toList();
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
            removed = List.of(1L, 2L, 3L, 4L);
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

    private static boolean like(String value, String pattern) {
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '!') regex.append(Pattern.quote(String.valueOf(pattern.charAt(++i))));
            else if (c == '%') regex.append(".*");
            else if (c == '_') regex.append('.');
            else regex.append(Pattern.quote(String.valueOf(c)));
        }
        return value.matches(regex.append('$').toString());
    }

    protected static Map<Long, Map<String, Object>> snapshot(Collection<FolderPropertiesEntity> entities) throws Exception {
        var result = new TreeMap<Long, Map<String, Object>>();
        for (var row : entities) {
            Map<String, Object> fields = new TreeMap<>();
            for (var field : FolderPropertiesEntity.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true); fields.put(field.getName(), field.get(row));
            }
            result.put(row.getId(), fields);
        }
        return result;
    }
}
