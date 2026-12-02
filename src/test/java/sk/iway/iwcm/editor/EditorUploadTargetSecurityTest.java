package sk.iway.iwcm.editor;

import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.AdminTools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.common.FilePathTools;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.rest.EditorUpload;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.gallery.GalleryDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.JarPackaging;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

import static org.junit.jupiter.api.Assertions.*;

/** Direct controller/action regression with real editor/folder predicates and a private disk tree. */
class EditorUploadTargetSecurityTest {
    private static final byte[] PNG = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jRZkAAAAASUVORK5CYII=");
    @TempDir Path scratch;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final List<String> effects = new ArrayList<>();
    private final Map<Integer, DocDetails> pages = new TreeMap<>();
    private final Map<Integer, GroupDetails> folders = new TreeMap<>();
    private Path fs;
    private Identity actor;
    private MockHttpSession session;
    private boolean virtual, pageFolders, allowEffects, access = true, cloud, gallery;
    private String imagesRoot = "/images", alias = "";
    private int counter;

    private static AssertionError forbidden(Object call) {
        return new AssertionError("Unexpected bootstrap or hook: " + call);
    }

    private <T extends AutoCloseable> T keep(T mock) { isolation.add(mock); return mock; }

    @BeforeEach
    void setup() throws Exception {
        // This is the first WebJET operation, before every factory or application bootstrap.
        keep(Mockito.mockStatic(DBPool.class, call -> { throw forbidden(call.getMethod()); }));
        fs = Files.createDirectory(scratch.resolve("fs"));
        MockServletContext context = new MockServletContext() {
            @Override public String getRealPath(String path) { assertEquals("/", path); return fs.toString(); }
        };
        keep(Mockito.mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getServletContext" -> context;
            case "getArray" -> new String[0];
            case "getInt" -> 100;
            case "getInstallName" -> "f018-dummy";
            case "getBoolean" -> switch ((String) call.getArgument(0)) {
                case "galleryUploadDirVirtualPath" -> virtual;
                case "elfinderCreateFolderForPages" -> pageFolders;
                case "defaultDisableUpload", "adminCheckUserGroups", "imageAlwaysCreateGalleryBean" -> true;
                default -> false;
            };
            case "getString" -> {
                String key = call.getArgument(0);
                if (key.equals("imagesRootDir")) yield imagesRoot;
                if (key.equals("webpagesFunctionsPerms")) yield "admin|editableGroupsNotEmpty";
                if (key.startsWith("FCKConfig.UploadMaxSize")) yield "1";
                if (key.startsWith("FCKConfig.UploadFileTypes")) yield "png,jpg";
                if (key.equals("editorPageExtension")) yield ".html";
                if (key.equals("iwfs_timeInCache")) yield "15";
                if (key.equals("iwfs_blockSize")) yield "1024";
                yield "";
            }
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(InitServlet.class, call -> {
            if (call.getMethod().getName().equals("isTypeCloud")) return cloud;
            if (call.getMethod().getName().equals("isWebjetInitialized")) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(CloudToolsForCore.class, call -> {
            if (call.getMethod().getName().equals("getRootGroupIds")) return "10";
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(UsersDB.class, call -> {
            if (Set.of("checkUserPerms", "isFolderWritable").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        Modules modules = Mockito.mock(Modules.class, call -> {
            if (Set.of("isAvailable", "isAllowedForDomain").contains(call.getMethod().getName())) return true;
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Modules.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return modules;
            throw forbidden(call.getMethod());
        }));
        GroupsDB groups = Mockito.mock(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getGroup" -> folders.get((Integer) call.getArgument(0));
            case "getParents" -> "";
            case "getURLPath" -> (Integer) call.getArgument(0) == 10 ? "/a" : "/b";
            default -> throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> groups;
            case "isGroupEditable" -> call.callRealMethod();
            default -> throw forbidden(call.getMethod());
        }));
        DocDB docs = Mockito.mock(DocDB.class, call -> {
            if (call.getMethod().getName().equals("getDoc")) {
                assertEquals(3, call.getArguments().length);
                assertEquals(-1, (int) call.getArgument(1));
                assertEquals(false, call.getArgument(2));
                return pages.get((Integer) call.getArgument(0));
            }
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(DocDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> docs;
            case "canAccess" -> access;
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(MultigroupMappingDB.class, call -> {
            if (call.getMethod().getName().equals("getSlaveMappings")) return List.of();
            throw forbidden(call.getMethod());
        }));
        // Only new-page URL allocation is a pure dummy seam; the authorization predicates stay real.
        keep(Mockito.mockStatic(EditorService.class, call -> {
            if (call.getMethod().getName().equals("hasPagePermission")) return call.callRealMethod();
            if (call.getMethod().getName().equals("computeVirtualPathForNewPage")) {
                DocDetails page = call.getArgument(0);
                page.setVirtualPath("/a/new-page.html");
                return -1;
            }
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(TemplatesDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(ConfDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Cache.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(PropDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Prop.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(FileIndexer.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(FileIndexerTools.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(WebjetEventPublisher.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(SendMail.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Logger.class, call -> {
            if (call.getMethod().getName().equals("debug")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(AdminTools.class, call -> {
            if (call.getMethod().getName().equals("getDomainNameFileAliasAppend")) return alias;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(FilePathTools.class, call -> {
            if (Set.of("isExternalDir", "isExternalDirs").contains(call.getMethod().getName())) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(DB.class, call -> {
            if (Set.of("internationalToEnglish", "prepareString").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(DocTools.class, call -> {
            if (Set.of("removeCharsDir", "removeCharsDirImpl", "removeChars", "removeCharsImpl").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(FileTools.class, call -> switch (call.getMethod().getName()) {
            case "symlinkReplaceToRootPath" -> call.getArgument(0);
            case "getFileExtension" -> call.callRealMethod();
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(IwcmFsDB.class, call -> switch (call.getMethod().getName()) {
            case "getVirtualPath" -> ((String) call.getArgument(0)).substring(fs.toString().length());
            case "useDBStorage", "useVersioning" -> false;
            case "writeFiletoDest" -> {
                // Stop the negative control before the first physical write, including either overload.
                if (call.getArguments().length == 3) effect("write");
                yield call.callRealMethod();
            }
            case "saveFileHistory" -> { effect("history"); yield false; }
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(JarPackaging.class, call -> {
            if (call.getMethod().getName().equals("isJarPackaging")) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(PkeyGenerator.class, call -> {
            assertEquals("getNextValue", call.getMethod().getName());
            assertEquals("ckeditor_upload_counter", call.getArgument(0));
            effect("counter");
            return ++counter;
        }));
        keep(Mockito.mockStatic(Adminlog.class, call -> { effect("audit"); return null; }));
        keep(Mockito.mockStatic(GalleryDB.class, call -> switch (call.getMethod().getName()) {
            case "isGalleryFolder" -> { effect("gallery-check"); yield gallery; }
            case "resizePicture", "setImage" -> { effect(call.getMethod().getName()); yield null; }
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(UploadFileAction.class, call -> {
            if (call.getMethod().getName().equals("reflectionLoader")) { effect("reflection"); return null; }
            return call.callRealMethod();
        }));
        actor = new Identity();
        actor.setUserId(18);
        actor.setAdmin(true);
        actor.setValid(true);
        actor.setEditableGroups("10");
        actor.setWritableFolders("/images/a/*");
        actor.setDisabledItemsTable(new TreeMap<>(Map.of("editor_unlimited_upload", "disabled")));
        session = new MockHttpSession(context);
        session.setAttribute(Constants.USER_KEY, actor);
        session.setAttribute("unrelated", new TreeMap<>(Map.of("binary", new byte[] {0, 1, -1}, "text", "sentinel")));
        pages.put(101, page(101, 10, "/a/stored.html"));
        pages.put(202, page(202, 20, "/b/foreign.html"));
        for (int id : List.of(10, 20)) {
            GroupDetails group = Mockito.mock(GroupDetails.class, call -> {
                if (call.getMethod().getName().equals("getDefaultDocId")) return -1;
                throw forbidden(call.getMethod());
            });
            folders.put(id, group);
        }
        Files.createDirectories(fs.resolve("images/a"));
        Files.createDirectories(fs.resolve("images/b"));
        Files.createDirectories(fs.resolve("unrelated/empty"));
        Files.write(fs.resolve("images/a/sentinel.bin"), new byte[] {3, 2, 1});
        Files.write(fs.resolve("images/b/sentinel.bin"), new byte[] {-1, 0, -2});
        Files.write(fs.resolve("unrelated/sentinel.bin"), new byte[] {7, -8, 9});
    }

    private DocDetails page(int id, int folder, String url) {
        return Mockito.mock(DocDetails.class, call -> switch (call.getMethod().getName()) {
            case "getDocId" -> id;
            case "getGroupId" -> folder;
            case "getVirtualPath" -> url;
            case "getTitle" -> "Stored title";
            default -> throw forbidden(call.getMethod());
        });
    }

    private void effect(String name) {
        effects.add(name);
        assertTrue(allowEffects, "Mutation entry on refusal: " + name);
    }

    private MockHttpServletRequest request(int doc, int group) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        request.setMethod("POST");
        request.setRequestURI("/admin/web-pages/upload/");
        if (doc != Integer.MIN_VALUE) request.setParameter("docId", Integer.toString(doc));
        if (group != Integer.MIN_VALUE) request.setParameter("groupId", Integer.toString(group));
        request.setParameter("title", "Client supplied title");
        return request;
    }

    private MockHttpServletResponse upload(MockHttpServletRequest request, String name) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new EditorUpload().submit(new MockMultipartFile("uploadFile", name, "image/png", PNG), request, response);
        return response;
    }

    private Map<String, String> sessionState() throws Exception {
        Map<String, String> result = new TreeMap<>();
        result.put("session.id", session.getId());
        result.put("session.created", Long.toString(session.getCreationTime()));
        result.put("session.accessed", Long.toString(session.getLastAccessedTime()));
        result.put("session.timeout", Integer.toString(session.getMaxInactiveInterval()));
        result.put("session.new", Boolean.toString(session.isNew()));
        for (String name : Collections.list(session.getAttributeNames())) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ObjectOutputStream out = new ObjectOutputStream(bytes)) { out.writeObject(session.getAttribute(name)); }
            result.put(name, Base64.getEncoder().encodeToString(bytes.toByteArray()));
        }
        // Serialization omits these fields: require every transient identity field to remain null as well.
        for (Class<?> type = actor.getClass(); type != Object.class; type = type.getSuperclass()) {
            for (var field : type.getDeclaredFields()) {
                if (!Modifier.isTransient(field.getModifiers()) || Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true);
                assertNull(field.get(actor), field.toString());
                result.put("identity.transient." + type.getName() + "." + field.getName(), "null");
            }
        }
        return result;
    }

    private Map<String, String> tree() throws Exception {
        Map<String, String> result = new TreeMap<>();
        try (var paths = Files.walk(fs)) {
            for (Path path : paths.toList()) {
                assertFalse(Files.isSymbolicLink(path));
                result.put(fs.relativize(path).toString(), Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
                    ? "directory" : "file:" + Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
            }
        }
        return result;
    }

    private void refused(int doc, int group) throws Exception { refused(request(doc, group)); }

    private void refused(MockHttpServletRequest request) throws Exception {
        allowEffects = false;
        effects.clear();
        Map<String, String> before = tree(), state = sessionState();
        // Exercise both the pasted-image counter path and a filename going straight to the write.
        for (String filename : List.of("image.png", "picture.png")) {
            MockHttpServletResponse response = upload(request, filename);
            assertEquals(403, response.getStatus());
            assertEquals("", response.getContentAsString());
        }
        assertEquals(List.of(), effects);
        assertEquals(state, sessionState());
        assertEquals(before, tree());
    }

    private void accepted(MockHttpServletRequest request, String dir, String original, String name, boolean usesCounter) throws Exception {
        allowEffects = true;
        effects.clear();
        Map<String, String> expected = tree(), state = sessionState();
        MockHttpServletResponse response = upload(request, original);
        String url = request.getContextPath() + dir + "/" + name;
        assertEquals(200, response.getStatus());
        assertEquals("{\"fileName\":\"" + name + "\",\"uploaded\":1,\"url\":\"" + url.replace("/", "\\/") +
            "\",\"error\":{\"number\":201,\"message\":\"A file with the same name is already available. The uploaded file was renamed to \\\"847(2).jpg\\\".\"}}",
            response.getContentAsString());
        Path stored = fs.resolve(dir.substring(1)).resolve(name);
        assertArrayEquals(PNG, Files.readAllBytes(stored));
        for (Path p = stored.getParent(); p.startsWith(fs); p = p.getParent()) expected.put(fs.relativize(p).toString(), "directory");
        expected.put(fs.relativize(stored).toString(), "file:" + Base64.getEncoder().encodeToString(PNG));
        assertEquals(expected, tree());
        assertEquals(state, sessionState());
        List<String> expectedEffects = new ArrayList<>();
        if (usesCounter) expectedEffects.add("counter");
        expectedEffects.addAll(List.of("write", "history", "audit", "gallery-check", gallery ? "resizePicture" : "setImage", "reflection"));
        assertEquals(expectedEffects, effects);
    }

    @ParameterizedTest @CsvSource({"true,true", "true,false", "false,true", "false,false"})
    void rejectsForeignPageAndMixedForeignDoc(boolean v, boolean p) throws Exception {
        virtual = v; pageFolders = p;
        refused(202, 20);
        refused(202, 10);
    }

    @ParameterizedTest @CsvSource({"true,true", "true,false", "false,true", "false,false"})
    void rejectsForeignNewFolderAndMissingTargets(boolean v, boolean p) throws Exception {
        virtual = v; pageFolders = p;
        for (int[] ids : new int[][] {{-1,20}, {-1,999}, {999,10}, {-1,-1}, {Integer.MIN_VALUE,Integer.MIN_VALUE}}) refused(ids[0],ids[1]);
        folders.remove(10);
        refused(101, 10);
    }

    @ParameterizedTest @CsvSource({"true,true", "true,false", "false,true", "false,false"})
    void acceptsStoredPageAndNewFolder(boolean v, boolean p) throws Exception {
        virtual = v; pageFolders = p;
        accepted(request(101,10), v || p ? "/images/a/stored" : "/images/a", "image.png", "image-1.png", true);
        gallery = true;
        accepted(request(-1,10), p ? "/images/a/new-page" : "/images/a", "picture.png", "picture.png", false);
    }

    @ParameterizedTest @ValueSource(booleans = {true,false})
    void resolvesMixedIdsAccordingToActualPathBranch(boolean v) throws Exception {
        virtual = v;
        if (v) accepted(request(101,20), "/images/a/stored", "image.png", "image-1.png", true);
        else refused(101,20);
        pages.put(101,page(101,10,""));
        refused(101,20); // Empty virtual URL uses the group branch, even when the switch is enabled.
    }

    @ParameterizedTest @ValueSource(booleans = {true,false})
    void rejectsDerivedDirectoryBeforeCounterOrWrite(boolean v) throws Exception {
        virtual = v;
        actor.setWritableFolders("/images/b/*");
        refused(101,10);
        actor.setWritableFolders("/images/ab/*");
        refused(-1,10);
    }

    @ParameterizedTest @ValueSource(booleans = {true,false})
    void rechecksRightsAndStoredPageOnEveryRequest(boolean v) throws Exception {
        virtual = v;
        accepted(request(101,10), v ? "/images/a/stored" : "/images/a", "image.png", "image-1.png", true);
        actor.setWritableFolders("/images/b/*"); refused(101,10);
        actor.setWritableFolders("/images/a/*"); actor.setEditableGroups("20"); refused(101,10);
        actor.setEditableGroups("10"); actor.addDisabledItem("pageSave"); refused(101,10);
        actor.removeDisabledItem("pageSave"); pages.put(101,page(101,20,"/b/moved.html")); refused(101,10);
    }

    @ParameterizedTest @ValueSource(booleans = {true,false})
    void preservesGlobalAndExplicitPageExceptions(boolean v) throws Exception {
        virtual = v;
        actor.setEditableGroups(""); actor.setWritableFolders("*");
        accepted(request(202,20), v ? "/images/b/foreign" : "/images/b", "picture.png", "picture.png", false);
        actor.setEditableGroups("10"); actor.setEditablePages("202");
        accepted(request(202,20), v ? "/images/b/foreign" : "/images/b", "second.png", "second.png", false);
    }

    @Test void honorsAccessGroupAddPermissionAndCloudRoots() throws Exception {
        access = false; refused(101,10);
        access = true; actor.addDisabledItem("addPage"); refused(-1,10);
        actor.removeDisabledItem("addPage"); actor.setEditableGroups(""); cloud = true;
        refused(-1,20);
        accepted(request(-1,10), "/images/a", "image.png", "image-1.png", true);
    }

    @Test void checksContextAdjustedDirectoryAndConfiguredRoot() throws Exception {
        virtual = true; imagesRoot = "/assets";
        pages.put(101,page(101,10,"/cms/a/stored.html"));
        MockHttpServletRequest req = request(101,10); req.setContextPath("/cms");
        refused(req);
        actor.setWritableFolders("/assets/a/stored/");
        accepted(req,"/assets/a/stored","image.png","image-1.png",true);
    }

    @Test void honorsDomainAliasAndExactFolderRules() throws Exception {
        alias = "/shared";
        refused(101,10);
        actor.setWritableFolders("/images/shared/a/");
        accepted(request(101,10),"/images/shared/a","image.png","image-1.png",true);
        pageFolders = true; refused(101,10);
    }

    @Test void preservesTypeAndSizeRules() throws Exception {
        MockHttpServletRequest typeRequest = request(101,10), req = request(101,10);
        Map<String, String> before = tree(), state = sessionState();
        MockHttpServletResponse type = upload(typeRequest,"invalid.txt");
        assertEquals("",type.getContentAsString()); assertEquals(List.of(),effects);
        assertFalse(UploadFileAction.isFileAllowed("ckeditor",new MockMultipartFile("uploadFile","picture.png","image/png",new byte[1025]),actor,req,1025L));
        assertEquals("fileSize",req.getAttribute("permissionDenied"));
        assertEquals(before, tree()); assertEquals(state, sessionState());
    }

    @Test void preservesCollisionRenameAndEveryExistingByte() throws Exception {
        accepted(request(101,10),"/images/a","picture.png","picture.png",false);
        accepted(request(101,10),"/images/a","picture.png","1_picture.png",true);
    }

    @Test void acceptsZeroNewPageIdAndEmptyStoredVirtualPath() throws Exception {
        virtual = true;
        accepted(request(0,10),"/images/a","zero.png","zero.png",false);
        pages.put(101,page(101,10,""));
        accepted(request(101,10),"/images/a","fallback.png","fallback.png",false);
    }

    @AfterEach void cleanup() throws Exception {
        for (int i = isolation.size()-1; i >= 0; i--) isolation.get(i).close();
    }
}
