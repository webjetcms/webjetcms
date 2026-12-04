package sk.iway.iwcm.system.elfinder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.JarPackaging;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Real servlet/command/volume/folder policy and disk deletion, with strict bootstrap and effect boundaries. */
class RecursiveRmPermissionTest {
    @TempDir Path scratch;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final List<String> effects = new ArrayList<>();
    private final Map<IwcmFile, IwcmFile> delegates = new IdentityHashMap<>();
    private Path fsRoot;
    private Identity actor;
    private MockHttpSession session;
    private RequestBean requestBean;
    private FsService service;
    private boolean allowEffects;
    private String unreadableDirectory;
    private boolean throwOnList;
    private String failedDelete;
    private Map<String, String> before;
    private final List<Throwable> reportedErrors = new ArrayList<>();
    private MockedStatic<DBPool> pool;

    private <T extends AutoCloseable> T keep(T value) { isolation.add(value); return value; }
    private static AssertionError forbidden(Object method) { return new AssertionError("Unexpected entry: " + method); }

    @BeforeEach
    void isolate() throws Exception {
        // First operation, before any service/factory/container or configuration bootstrap.
        pool = keep(mockStatic(DBPool.class, call -> { throw forbidden(call.getMethod()); }));
        fsRoot = Files.createDirectory(scratch.resolve("fs"));
        keep(mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getArray" -> new String[0];
            case "getBoolean" -> "defaultDisableUpload".equals(call.getArgument(0));
            case "getString", "getStringExecuteMacro" -> "";
            case "getInstallName" -> "f027-dummy";
            default -> throw forbidden(call.getMethod());
        }));
        keep(mockStatic(InitServlet.class, call -> {
            if (Set.of("isTypeCloud", "isWebjetInitialized").contains(call.getMethod().getName())) return false;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(UsersDB.class, call -> {
            if (Set.of("getCurrentUser", "isFolderWritable").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        Modules modules = mock(Modules.class, call -> {
            if (Set.of("isAvailable", "isAllowedForDomain").contains(call.getMethod().getName())) return true;
            throw forbidden(call.getMethod());
        });
        keep(mockStatic(Modules.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return modules;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(GroupsDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(DocDB.class, call -> { throw forbidden(call.getMethod()); }));
        Prop prop = mock(Prop.class, call -> {
            if (call.getMethod().getName().equals("getText")) {
                assertEquals("components.elfinder.commands.rm.error", call.getArgument(0));
                return "denied: " + call.getArgument(1);
            }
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
        keep(mockStatic(FileIndexer.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(SendMail.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(WebjetEventPublisher.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(Logger.class, call -> {
            if (call.getMethod().getName().equals("error")) {
                reportedErrors.add(call.getArgument(0));
                return null;
            }
            if (call.getMethod().getName().equals("debug")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(Tools.class, call -> {
            if (Set.of("isEmpty", "isNotEmpty", "replace", "getNow", "getIntValue", "sessionGetAttribute").contains(call.getMethod().getName()))
                return call.callRealMethod();
            if (call.getMethod().getName().equals("getRealPath")) {
                String path = call.getArgument(0);
                Path physical = fsRoot.resolve(path.replaceFirst("^/+", "")).normalize();
                assertTrue(physical.startsWith(fsRoot));
                return physical.toString();
            }
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(IwcmFsDB.class, call -> switch (call.getMethod().getName()) {
            case "getVirtualPath" -> call.callRealMethod();
            case "useDBStorage", "useVersioning" -> false;
            default -> throw forbidden(call.getMethod());
        }));
        keep(mockStatic(JarPackaging.class, call -> {
            if (call.getMethod().getName().equals("isJarPackaging")) return false;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(FileTools.class, call -> {
            if (call.getMethod().getName().equals("deleteDirTree")) {
                effect("tree:" + ((IwcmFile) call.getArgument(0)).getVirtualPath());
                return call.callRealMethod();
            }
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(FileIndexerTools.class, call -> {
            assertEquals("deleteIndexedFile", call.getMethod().getName());
            effect("index:" + call.getArgument(0));
            return null;
        }));
        keep(mockStatic(Adminlog.class, call -> {
            assertEquals("add", call.getMethod().getName());
            assertEquals(Adminlog.TYPE_FILE_DELETE, (int) call.getArgument(0));
            assertEquals(-1, (int) call.getArgument(2));
            assertEquals(-1, (int) call.getArgument(3));
            effect("audit:" + call.getArgument(1));
            return null;
        }));
        keep(mockStatic(FolderPropertiesService.class, call -> {
            assertEquals("deleteFolderProperties", call.getMethod().getName());
            assertSame(session, ((MockHttpServletRequest) call.getArgument(1)).getSession());
            effect("cleanup:" + call.getArgument(0));
            return null;
        }));
        // Observe every delete while delegating to actual IwcmFile methods and File.delete on scratch disk.
        keep(mockConstruction(IwcmFile.class, context -> withSettings().defaultAnswer(call -> {
            IwcmFile real = delegates.get(call.getMock());
            assertNotNull(real, "Missing real disk delegate");
            if (call.getMethod().getName().equals("delete")) {
                effect("delete:" + real.getVirtualPath());
                if (real.getVirtualPath().equals(failedDelete)) return false;
            }
            if (call.getMethod().getName().equals("listFiles") && real.getVirtualPath().equals(unreadableDirectory)) {
                if (throwOnList) throw new SecurityException("dummy list failure");
                return null;
            }
            try { return call.getMethod().invoke(real, call.getArguments()); }
            catch (InvocationTargetException failure) { throw failure.getCause(); }
        }), (file, context) -> {
            List<?> args = context.arguments();
            IwcmFile real;
            if (args.size() == 2 && args.get(0) instanceof IwcmFile parent) real = new IwcmFile(parent, (String) args.get(1));
            else if (args.size() == 2) real = new IwcmFile((String) args.get(0), (String) args.get(1));
            else if (args.get(0) instanceof File physical) real = new IwcmFile(physical);
            else real = new IwcmFile((String) args.get(0));
            delegates.put(file, real);
        }));
        actor = new Identity();
        actor.setUserId(27); actor.setAdmin(true);
        actor.setDisabledItemsTable(new HashMap<>());
        actor.setWritableFolders("/files/\n/files/a/");
        session = new MockHttpSession(); session.setAttribute(Constants.USER_KEY, actor);
        requestBean = new RequestBean(); requestBean.setUserId(27);
        keep(mockStatic(SetCharacterEncodingFilter.class, call -> {
            if (call.getMethod().getName().equals("getCurrentRequestBean")) return requestBean;
            throw forbidden(call.getMethod());
        }));
        // Mount only our disk fixture; hashing, fromHash and security checks remain real.
        var volume = new IwcmFsVolume("dummy", new IwcmFile(fsRoot.toString()));
        service = mock(FsService.class, CALLS_REAL_METHODS);
        service._volumes = new cn.bluejoe.elfinder.service.FsVolume[]{volume};
        service._volumeIds = Map.of(volume, "iwcm_1");
        service._securityChecker = new FsSecurityCheckerChain();
        keep(mockConstruction(StaticFsServiceFactory.class, withSettings().defaultAnswer(call -> {
            assertEquals("getFileService", call.getMethod().getName());
            return service;
        })));
        write("/files/a/top.txt", new byte[]{0, 1, 2, (byte) 255});
        write("/files/a/public/pub.txt", new byte[]{3, 4, 5});
        write("/files/a/private/secret.txt", new byte[]{6, 7});
        write("/files/a/private/deep/secret.bin", new byte[]{8, 0, 9});
        Files.createDirectories(path("/files/a/empty"));
        write("/files/ab/keep.bin", new byte[]{10, 11});
        write("/files/b/keep.txt", new byte[]{12});
        write("/unrelated/keep.txt", new byte[]{13});
        write("/images/keep.txt", new byte[]{14});
        before = snapshot();
    }

    @AfterEach
    void release() throws Exception {
        try { pool.verifyNoInteractions(); }
        finally { for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close(); }
    }

    private void effect(String entry) {
        effects.add(entry);
        assertTrue(allowEffects, "Destructive hook entered on refusal: " + entry);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "/", "//"})
    void exactTargetAndParentRejectTheEntireTreeBeforeAnyEffect(String suffix) throws Exception {
        actor.setWritableFolders("/files/\n/files/a/\n/files/a/public/\n/files/a/empty/");
        assertTrue(actor.isFolderWritable("/files/a"));
        assertFalse(actor.isFolderWritable("/files/a/private"));
        refused("/files/a" + suffix);
    }

    @Test
    void deeperDeniedDirectoryAndEmptyDeniedDirectoryAlsoBlockEverything() throws Exception {
        actor.setWritableFolders("/files/\n/files/a/\n/files/a/public/\n/files/a/private/\n/files/a/empty/");
        refused("/files/a");
        actor.setWritableFolders(actor.getWritableFolders() + "\n/files/a/private/deep/");
        actor.setWritableFolders(actor.getWritableFolders().replace("/files/a/empty/", ""));
        refused("/files/a");
    }

    static Stream<Arguments> recursiveRights() {
        return Stream.of("/files/a/+", "/files/a/*", "/files/a+", "/files/a*", "/files/+", "*")
            .flatMap(right -> Stream.of("", "/", "//").map(suffix -> Arguments.of(right, suffix)));
    }

    @ParameterizedTest
    @MethodSource("recursiveRights")
    void recursivePermissionDeletesOnlyTheSelectedTree(String right, String suffix) throws Exception {
        actor.setWritableFolders("*".equals(right) ? right : "/files/\n" + right);
        permitted("/files/a" + suffix, "/files/a", true);
    }

    @Test
    void enumeratedExactDirectoryRightsCoverFilesWithoutInventingFileRights() throws Exception {
        actor.setWritableFolders("/files/\n/files/a/\n/files/a/public/\n/files/a/private/\n/files/a/private/deep/\n/files/a/empty/");
        assertFalse(actor.isFolderWritable("/files/a/top.txt"), "Direct-file guard remains a separate existing contract");
        permitted("/files/a", "/files/a", true);
    }

    @Test
    void exactEmptyDirectoryAndFilesOnlyDirectoryArePermitted() throws Exception {
        actor.setWritableFolders("/files/a/\n/files/a/empty/");
        permitted("/files/a/empty", "/files/a/empty", true);
        effects.clear();
        actor.setWritableFolders("/files/a/\n/files/a/public/");
        permitted("/files/a/public/", "/files/a/public", true);
    }

    @Test
    void directFileKeepsBothExistingItemAndParentChecks() throws Exception {
        refused("/files/a/top.txt");
        actor.setWritableFolders("/files/a/top.txt/");
        refused("/files/a/top.txt");
        actor.setWritableFolders("/files/a/\n/files/a/top.txt/");
        permitted("/files/a/top.txt", "/files/a/top.txt", false);
    }

    @Test
    void directFileWithRecursiveRightWorksWithDirectoryDeleteDisabled() throws Exception {
        actor.getDisabledItemsTable().put("fbrowser_delete_directory", "disabled");
        actor.setWritableFolders("/files/a/*");
        permitted("/files/a/top.txt", "/files/a/top.txt", false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/files/", "/files/a/", "/files/a", "/files/ab/*", "/files/A/*", ""})
    void insufficientSelectedOrParentRightsKeepTheWholeFixture(String rights) throws Exception {
        actor.setWritableFolders(rights);
        refused("/files/a");
    }

    @Test
    void rightsAreReadAgainBetweenDispatches() throws Exception {
        refused("/files/a");
        actor.setWritableFolders("/files/\n/files/a/*");
        permitted("/files/a", "/files/a", true);
        effects.clear(); allowEffects = false;
        write("/files/a/private/second.bin", new byte[]{32, 33});
        before = snapshot();
        actor.setWritableFolders("/files/\n/files/a/");
        refused("/files/a");
    }

    @Test
    void directoryDeletePermissionIsReadAgainBetweenDispatches() throws Exception {
        actor.setWritableFolders("/files/*");
        actor.getDisabledItemsTable().put("fbrowser_delete_directory", "disabled");
        refused("/files/a");
        actor.getDisabledItemsTable().clear();
        permitted("/files/a", "/files/a", true);
    }

    @Test
    void multipleTargetsKeepExistingIndependentResultsWithoutTouchingTheDeniedTree() throws Exception {
        actor.setWritableFolders("/files/\n/files/a/\n/files/b/*"); allowEffects = true;
        var json = json(dispatch(hash("/files/a"), hash("/files/b")));
        assertEquals("denied: a", json.getString("error"));
        assertEquals(List.of(hash("/files/b")), json.getJSONArray("removed").toList());
        var expected = new TreeMap<>(before);
        expected.keySet().removeIf(p -> p.equals("/files/b") || p.startsWith("/files/b/"));
        assertEquals(expected, snapshot());
        assertEquals(List.of("tree:/files/b", "tree:/files/b", "delete:/files/b/keep.txt",
            "index:/files/b/keep.txt", "delete:/files/b", "audit:elfinder deleteFolder, path=/files/b deleted=true",
            "cleanup:/files/b"), effects);
    }

    static Stream<Arguments> directoryDeleteRights() {
        return Stream.of(Arguments.of("normal", false), Arguments.of("mytempfolder", true),
            Arguments.of("a-tempfolder-123", true), Arguments.of("TEMPFOLDER", false),
            Arguments.of("tempfolder-parent/normal", false));
    }

    @ParameterizedTest
    @MethodSource("directoryDeleteRights")
    void disabledDirectoryDeleteRetainsItsBasenameException(String name, boolean permitted) throws Exception {
        String target = "/files/" + name;
        write(target + "/nested/file.bin", new byte[]{41, 42}); before = snapshot();
        actor.setWritableFolders("/files/*");
        actor.getDisabledItemsTable().put("fbrowser_delete_directory", "disabled");
        if (permitted) permitted(target, target, true); else refused(target);
    }

    @Test
    void tempfolderDoesNotBypassDescendantWritePermissionOrRootGuard() throws Exception {
        write("/files/tempfolder/private/keep.bin", new byte[]{43}); before = snapshot();
        actor.getDisabledItemsTable().put("fbrowser_delete_directory", "disabled");
        actor.setWritableFolders("/files/\n/files/tempfolder/");
        refused("/files/tempfolder");
        actor.setWritableFolders("*"); actor.getDisabledItemsTable().clear();
        refused("/");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void failedListingIsStoppedBeforeAnyEffect(boolean throwsException) throws Exception {
        actor.setWritableFolders("/files/*");
        unreadableDirectory = "/files/a/private/deep"; throwOnList = throwsException;
        if (!throwsException) refused("/files/a");
        else {
            assertEquals("", dispatch(hash("/files/a")).getContentAsString());
            assertEquals(1, reportedErrors.size());
            assertInstanceOf(SecurityException.class, reportedErrors.get(0));
            assertUntouched();
        }
    }

    @Test
    void missingFileRetainsFailedDeleteIndexAndAuditWithoutCleanup() throws Exception {
        actor.setWritableFolders("/files/*"); allowEffects = true;
        JSONObject json = json(dispatch(hash("/files/missing.txt")));
        assertEquals(0, json.getJSONArray("removed").length());
        assertEquals("denied: missing.txt", json.getString("error"));
        assertEquals(List.of("delete:/files/missing.txt", "index:/files/missing.txt",
            "audit:elfinder deleteFile, path=/files/missing.txt deleted=false"), effects);
        assertEquals(before, snapshot());
    }

    @ParameterizedTest
    @ValueSource(strings = {"absent-targets", "empty-targets", "unknown-hash", "forbidden-path"})
    void invalidInputsRetainExistingServletResults(String input) throws Exception {
        String[] targets = switch (input) {
            case "absent-targets" -> null;
            case "empty-targets" -> new String[0];
            case "unknown-hash" -> new String[]{"unknown"};
            default -> new String[]{hash("/files/../a")};
        };
        var response = dispatch(targets);
        assertEquals(200, response.getStatus());
        if (input.equals("empty-targets")) assertEquals(0, json(response).getJSONArray("removed").length());
        else {
            assertEquals("", response.getContentAsString());
            assertEquals(1, reportedErrors.size());
            assertInstanceOf(NullPointerException.class, reportedErrors.get(0));
        }
        assertUntouched();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void servletRequiresAnAdministrator(boolean publicUser) throws Exception {
        if (publicUser) actor.setAdmin(false); else session.removeAttribute(Constants.USER_KEY);
        assertEquals(401, dispatch(hash("/files/a")).getStatus()); assertUntouched();
    }

    @Test
    void failedDiskDeleteDoesNotClaimStorageAtomicity() throws Exception {
        actor.setWritableFolders("/files/*"); allowEffects = true;
        failedDelete = "/files/a/private/deep/secret.bin";
        var json = json(dispatch(hash("/files/a")));
        assertTrue(json.has("error")); assertEquals(0, json.getJSONArray("removed").length());
        var expected = new TreeMap<>(before);
        expected.keySet().removeIf(p -> p.startsWith("/files/a/") && !Set.of("/files/a/private",
            "/files/a/private/deep", failedDelete).contains(p));
        assertEquals(expected, snapshot());
        assertFalse(effects.stream().anyMatch(e -> e.startsWith("cleanup:")));
        assertEquals("audit:elfinder deleteFolder, path=/files/a deleted=false", effects.get(effects.size() - 1));
    }

    private MockHttpServletResponse dispatch(String... targets) throws Exception {
        var request = new MockHttpServletRequest(session.getServletContext());
        request.setMethod("POST"); request.setSession(session); request.setParameter("cmd", "rm");
        if (targets != null) request.setParameter("targets[]", targets);
        requestBean.setRequest(request);
        var response = new MockHttpServletResponse();
        new ElfinderServlet().service(request, response);
        return response;
    }

    private String hash(String path) { return FsService.getHash(path); }
    private JSONObject json(MockHttpServletResponse response) throws Exception {
        assertEquals(200, response.getStatus());
        assertEquals("text/html; charset=UTF-8", response.getContentType());
        return new JSONObject(response.getContentAsString());
    }
    private void assertUntouched() throws Exception { assertTrue(effects.isEmpty()); assertEquals(before, snapshot()); }
    private void refused(String path) throws Exception {
        var json = json(dispatch(hash(path)));
        assertEquals(0, json.getJSONArray("removed").length());
        assertTrue(json.has("error")); assertUntouched();
    }
    private void permitted(String input, String target, boolean directory) throws Exception {
        var previous = snapshot(); allowEffects = true;
        var json = json(dispatch(hash(input)));
        assertFalse(json.has("error"));
        assertEquals(List.of(hash(target)), json.getJSONArray("removed").toList());
        var expected = new TreeMap<>(previous);
        expected.keySet().removeIf(p -> p.equals(target) || p.startsWith(target + "/"));
        assertEquals(expected, snapshot(), "Existence, type and every byte of all remaining files");
        var deleted = previous.keySet().stream().filter(p -> !expected.containsKey(p)).sorted().toList();
        assertEquals(deleted, effects.stream().filter(e -> e.startsWith("delete:")).map(e -> e.substring(7)).sorted().toList());
        var indexed = deleted.stream().filter(p -> previous.get(p).startsWith("file:") && p.startsWith("/files")).sorted().toList();
        assertEquals(indexed, effects.stream().filter(e -> e.startsWith("index:")).map(e -> e.substring(6)).sorted().toList());
        String audit = "audit:elfinder delete" + (directory ? "Folder" : "File") + ", path=" + target + " deleted=true";
        assertEquals(List.of(audit), effects.stream().filter(e -> e.startsWith("audit:")).toList());
        assertEquals(directory ? List.of("cleanup:" + target) : List.of(), effects.stream().filter(e -> e.startsWith("cleanup:")).toList());
        assertEquals(directory ? "cleanup:" + target : audit, effects.get(effects.size() - 1));
    }
    private Path path(String virtual) { return fsRoot.resolve(virtual.substring(1)); }
    private void write(String virtual, byte[] bytes) throws Exception { Files.createDirectories(path(virtual).getParent()); Files.write(path(virtual), bytes); }
    private Map<String, String> snapshot() throws Exception {
        var result = new TreeMap<String, String>();
        try (var paths = Files.walk(fsRoot)) {
            for (Path path : paths.toList()) {
                String name = "/" + fsRoot.relativize(path).toString();
                assertFalse(Files.isSymbolicLink(path));
                result.put(name, Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) ? "directory"
                    : "file:" + Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
            }
        }
        return result;
    }
}
