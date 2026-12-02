package sk.iway.iwcm.admin.upload;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import org.json.JSONObject;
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
import org.springframework.mock.web.MockPart;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.common.FilePathTools;
import sk.iway.iwcm.common.UploadFileTools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.JarPackaging;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.system.stripes.MultipartWrapper;
import sk.iway.iwcm.users.UsersDB;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises real byte counting and disk staging with dummy identity and strict storage isolation. */
class AdminUploadByteLimitTest {
    @TempDir Path scratch;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final List<String> hooks = new ArrayList<>();
    private final List<String> keys = new ArrayList<>();
    private Path fs;
    private MockHttpSession session;
    private Identity actor;
    private boolean allowPublish;
    private String basicLimit = "1";

    private static AssertionError forbidden(Object call) {
        return new AssertionError("Unexpected bootstrap or storage hook: " + call);
    }

    private <T extends AutoCloseable> T keep(T mock) {
        isolation.add(mock);
        return mock;
    }

    @BeforeEach
    void setup() throws Exception {
        openIsolation(true);
    }

    private void openIsolation(boolean createFiles) throws Exception {
        // Install this before any WebJET, factory or container bootstrap.
        keep(Mockito.mockStatic(DBPool.class, call -> { throw forbidden(call.getMethod()); }));
        fs = scratch.toRealPath().resolve("fs");
        if (createFiles) {
            // Include an existing destination and an unrelated temp file so cleanup is checked for collateral changes.
            Files.createDirectories(fs.resolve("WEB-INF/tmp"));
            Files.createDirectories(fs.resolve("files/a"));
            Files.write(fs.resolve("files/a/test.txt"), new byte[] {7, 8, 9});
            Files.write(fs.resolve("WEB-INF/tmp/unrelated.bin"), new byte[] {5, 4, 3});
        }
        MockServletContext context = new MockServletContext() {
            @Override public String getRealPath(String path) { return fs.toString(); }
        };
        keep(Mockito.mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getServletContext" -> context;
            case "getArray" -> new String[0];
            case "getBoolean" -> "defaultDisableUpload".equals(call.getArgument(0));
            case "getInstallName" -> "f019-dummy";
            case "getString" -> {
                String key = call.getArgument(0);
                if (key.startsWith("FCKConfig.UploadMaxSize[Basic]")) yield basicLimit;
                if (key.startsWith("FCKConfig.UploadMaxSize[Default]")) yield "0";
                if (key.startsWith("FCKConfig.UploadFileTypes")) yield "txt,png";
                yield "";
            }
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(UsersDB.class, call -> {
            if (Set.of("getCurrentUser", "isFolderWritable").contains(call.getMethod().getName()))
                return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(InitServlet.class, call -> {
            if (Set.of("isTypeCloud", "isWebjetInitialized").contains(call.getMethod().getName())) return false;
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
        // Real identity/folder and upload-limit predicates run above these strict storage boundaries.
        // Any unexpected database or configuration-cache fallback must fail rather than load a local profile.
        keep(Mockito.mockStatic(GroupsDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(DocDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(ConfDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Cache.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(PropDB.class, call -> { throw forbidden(call.getMethod()); }));
        Prop prop = Mockito.mock(Prop.class, call -> {
            if (call.getMethod().getName().equals("getText")) return call.getArgument(0);
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return prop;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(FileIndexer.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(FileIndexerTools.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(WebjetEventPublisher.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(SendMail.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Logger.class));
        keep(Mockito.mockStatic(Adminlog.class, call -> {
            publishHook("audit");
            return null;
        }));
        keep(Mockito.mockStatic(FilePathTools.class, call -> {
            if (call.getMethod().getName().equals("isExternalDir")) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(FileTools.class, call -> {
            String name = call.getMethod().getName();
            if (name.equals("symlinkReplaceToRootPath")) return call.getArgument(0);
            if (Set.of("getFileExtension", "isFileTypeForbiddenForUpload", "isFile").contains(name)) return call.callRealMethod();
            if (Set.of("copyFile", "moveFile").contains(name)) {
                publishHook(name);
                return call.callRealMethod();
            }
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(DB.class, call -> {
            if (call.getMethod().getName().equals("internationalToEnglish")) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(DocTools.class, call -> {
            if (Set.of("removeCharsDir", "removeCharsDirImpl").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        // Keep real disk streams and file operations, while making DB/JAR storage and history explicit test seams.
        keep(Mockito.mockStatic(IwcmFsDB.class, call -> switch (call.getMethod().getName()) {
            case "getVirtualPath" -> ((String) call.getArgument(0)).substring(fs.toString().length());
            case "useDBStorage", "useVersioning" -> false;
            case "saveFileHistory" -> { publishHook("history"); yield false; }
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(JarPackaging.class, call -> {
            if (call.getMethod().getName().equals("isJarPackaging")) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(MultipartWrapper.class, call -> {
            if (call.getMethod().getName().equals("slowdownUpload")) return null;
            throw forbidden(call.getMethod());
        }));
        // Archive and post-upload processing stop at their entry points; refusals must never reach them.
        keep(Mockito.mockStatic(FileArchiveUploadService.class, call -> switch (call.getMethod().getName()) {
            case "validateArchiveUploadPermission" -> null;
            case "normalizeArchiveFolder" -> call.getArgument(0);
            case "saveNewArchiveFile", "overwriteArchiveFile", "uploadNewArchiveFileVersion" -> {
                publishHook("archive");
                yield null;
            }
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockConstruction(UploadService.class, (service, construction) -> {
            publishHook("UploadService");
            if (construction.arguments().size() == 4) {
                // Only the move is real; production gallery/index processing remains isolated.
                AdminUploadServlet.moveAndReplaceFile((String) construction.arguments().get(0),
                    (String) construction.arguments().get(1), (String) construction.arguments().get(2));
            }
            Mockito.when(service.getAddedUrls()).thenReturn(Set.of());
            Mockito.when(service.getRemovedUrls()).thenReturn(Set.of());
        }));
        actor = new Identity();
        actor.setUserId(19);
        actor.setAdmin(true);
        actor.setValid(true);
        actor.setWritableFolders("/files/a/*");
        actor.setDisabledItemsTable(new TreeMap<>(Map.of("editor_unlimited_upload", "disabled")));
        session = new MockHttpSession(context);
        session.setAttribute(Constants.USER_KEY, actor);
        if (createFiles) assertEquals(1024, UploadFileTools.getUploadMaxSize(actor, "file"));
    }

    private void publishHook(String name) {
        // A refusal fails at the first mutation entry, before the real copy/move or any downstream hook runs.
        hooks.add(name);
        assertTrue(allowPublish, "Publication hook entered on refusal: " + name);
    }

    private MockHttpServletRequest request(int chunk, int chunks, boolean direct, String type, byte[] bytes) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        request.setMethod("POST");
        request.setRequestURI("/admin/upload/chunk");
        request.addParameter("name", "test.txt");
        request.addParameter("destinationFolder", "/files/a/");
        request.addParameter("writeDirectlyToDestination", Boolean.toString(direct));
        request.addParameter("overwriteMode", "overwrite");
        request.addParameter("uploadType", type);
        request.addParameter("dzchunkindex", Integer.toString(chunk));
        request.addParameter("dztotalchunkcount", Integer.toString(chunks));
        request.addParameter("dztotalfilesize", "1");
        request.addHeader("Content-Length", "1");
        // Deliberately lie about Part.getSize() as well: only reading the stream proves its size.
        request.addPart(new MockPart("file", "test.txt", bytes) {
            @Override public long getSize() { return 1; }
        });
        return request;
    }

    private JSONObject upload(MockHttpServletRequest request, int status) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new AdminUploadServlet().doPost(request, response);
        assertEquals(status, response.getStatus(), response.getContentAsString());
        JSONObject json = new JSONObject(response.getContentAsString());
        if (json.has("key")) keys.add(json.getString("key"));
        return json;
    }

    private JSONObject uploadPart(String uploadId, int chunk, int chunks, byte[] bytes) throws Exception {
        MockHttpServletRequest part = request(chunk, chunks, false, "file", bytes);
        part.addParameter("dzuuid", uploadId);
        return upload(part, 200);
    }

    private byte[] payload(int size) {
        byte[] bytes = new byte[size];
        for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) (i * 31);
        return bytes;
    }

    private Map<String, String> snapshot() throws Exception {
        // Compare file types and every byte across the whole fixture tree, not just the requested destination.
        Map<String, String> result = new TreeMap<>();
        try (var paths = Files.walk(fs)) {
            for (Path path : paths.toList()) {
                String value = Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) ? "directory"
                    : "file:" + Base64.getEncoder().encodeToString(Files.readAllBytes(path));
                result.put(fs.relativize(path).toString(), value);
            }
        }
        return result;
    }

    private void assertRefused(JSONObject json, Map<String, String> before) throws Exception {
        assertFalse(json.getBoolean("success"), json.toString());
        assertTrue(json.has("error"));
        assertFalse(json.has("key"));
        assertNull(session.getAttribute("partialUploadFile-test.txt"));
        assertEquals(before, snapshot());
        assertEquals(List.of(), hooks);
    }

    /** Active limits apply before a new target, overwrite, staged upload or archive callback. */
    @ParameterizedTest
    @CsvSource({"true,file,true", "true,file,false", "false,file,true", "true,fileArchive,true", "false,fileArchive,true"})
    void rejectsOversizedPart(boolean direct, String type, boolean existing) throws Exception {
        if (!existing) Files.delete(fs.resolve("files/a/test.txt"));
        Map<String, String> before = snapshot();
        assertRefused(upload(request(0, 1, direct, type, payload(1025)), 413), before);
    }

    /** The cumulative count includes earlier chunks even when every individual part is small. */
    @ParameterizedTest
    @CsvSource({"true,file", "false,file", "true,fileArchive"})
    void rejectsAggregateAndCleansAllChunks(boolean direct, String type) throws Exception {
        Map<String, String> before = snapshot();
        assertTrue(upload(request(0, 2, direct, type, payload(700)), 200).getBoolean("success"));
        assertArrayEquals(new byte[] {7, 8, 9}, Files.readAllBytes(fs.resolve("files/a/test.txt")));
        assertEquals(700, ((PartialUploadHolder) session.getAttribute("partialUploadFile-test.txt")).getReceivedBytes());
        assertRefused(upload(request(1, 2, direct, type, payload(325)), 413), before);
    }

    /** Exact-limit and smaller files preserve all bytes through both single and chunk flows. */
    @ParameterizedTest
    @CsvSource({"1,1024,true", "2,1024,true", "1,917,true", "2,917,true", "1,1024,false", "2,917,false", "0,1024,true"})
    void acceptsBoundedUpload(int chunks, int size, boolean direct) throws Exception {
        Map<String, String> before = snapshot();
        byte[] bytes = payload(size);
        allowPublish = true;
        JSONObject result;
        if (chunks == 2) {
            assertTrue(upload(request(0, 2, direct, "file", Arrays.copyOfRange(bytes, 0, 400)), 200).getBoolean("success"));
            result = upload(request(1, 2, direct, "file", Arrays.copyOfRange(bytes, 400, size)), 200);
        } else result = upload(request(0, chunks, direct, "file", bytes), 200);
        assertTrue(result.getBoolean("success"), result.toString());
        Path stored = direct ? fs.resolve("files/a/test.txt") : Path.of(AdminUploadServlet.getTempFilePath(result.getString("key")));
        assertArrayEquals(bytes, Files.readAllBytes(stored));
        before.put(fs.relativize(stored).toString(), "file:" + Base64.getEncoder().encodeToString(bytes));
        assertEquals(before, snapshot());
        assertNull(session.getAttribute("partialUploadFile-test.txt"));
        try (var paths = Files.list(fs.resolve("WEB-INF/tmp"))) {
            assertEquals(direct ? 1 : 2, paths.count());
        }
    }

    /** Default and explicit unlimited permission retain their existing zero-limit behavior. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void acceptsUnlimitedProfiles(boolean permission) throws Exception {
        Map<String, String> before = snapshot();
        if (permission) actor.removeDisabledItem("editor_unlimited_upload");
        else actor.addDisabledItem("editorMiniEdit");
        assertEquals(0, UploadFileTools.getUploadMaxSize(actor, "file"));
        allowPublish = true;
        assertTrue(upload(request(0, 1, true, "file", payload(1025)), 200).getBoolean("success"));
        assertArrayEquals(payload(1025), Files.readAllBytes(fs.resolve("files/a/test.txt")));
        before.put("files/a/test.txt", "file:" + Base64.getEncoder().encodeToString(payload(1025)));
        assertEquals(before, snapshot());
    }

    /** Duplicate, skipped, negative and inconsistent indexes cannot bypass accumulation. */
    @ParameterizedTest
    @CsvSource({"0,3", "2,3", "1,4", "-1,3", "1,-1"})
    void rejectsInvalidContinuation(int chunk, int chunks) throws Exception {
        Map<String, String> before = snapshot();
        upload(request(0, 3, true, "file", payload(400)), 200);
        assertRefused(upload(request(chunk, chunks, true, "file", payload(1)), 400), before);
    }

    /** A new selection can finish while an older transfer of the same name still has chunks in flight. */
    @Test
    void restartsSameFileAfterInterruption() throws Exception {
        Map<String, String> before = snapshot();
        String abandoned = UUID.randomUUID().toString();
        String restarted = UUID.randomUUID().toString();

        uploadPart(abandoned, 0, 3, payload(1023));
        uploadPart(restarted, 0, 2, new byte[] {2, 3});
        uploadPart(abandoned, 1, 3, new byte[] {1});
        JSONObject result = uploadPart(restarted, 1, 2, new byte[] {4});
        Path stored = Path.of(AdminUploadServlet.getTempFilePath(result.getString("key")));
        byte[] expected = {2, 3, 4};
        assertArrayEquals(expected, Files.readAllBytes(stored));

        AdminUploadServlet.cleanupSessionUploads(session);
        before.put(fs.relativize(stored).toString(), "file:" + Base64.getEncoder().encodeToString(expected));
        assertEquals(before, snapshot(), "Only the completed upload survives session cleanup");
    }

    @Test
    void rejectsContinuationWithoutSessionState() throws Exception {
        Map<String, String> before = snapshot();
        assertRefused(upload(request(1, 2, true, "file", payload(1)), 400), before);
    }

    /** A read failure cleans only this upload and permits a fresh subsequent upload. */
    @Test
    void readFailureCleansPartialState() throws Exception {
        Map<String, String> before = snapshot();
        upload(request(0, 2, true, "file", payload(400)), 200);
        MockHttpServletRequest request = Mockito.spy(request(1, 2, true, "file", new byte[0]));
        Mockito.doReturn(new MockPart("file", "test.txt", new byte[0]) {
            @Override public InputStream getInputStream() throws IOException { throw new IOException("dummy read failure"); }
        }).when(request).getPart("file");
        assertRefused(upload(request, 400), before);
        allowPublish = true;
        assertTrue(upload(request(0, 1, true, "file", payload(100)), 200).getBoolean("success"));
    }

    /** Reassembly rechecks disk bytes before opening any persistent destination. */
    @Test
    void changedStoredChunkCannotPublish() throws Exception {
        Map<String, String> before = snapshot();
        upload(request(0, 2, true, "file", payload(400)), 200);
        PartialUploadHolder holder = (PartialUploadHolder) session.getAttribute("partialUploadFile-test.txt");
        Files.write(Path.of(holder.getPartPaths().get(0)), payload(1024));
        assertRefused(upload(request(1, 2, true, "file", payload(1)), 413), before);
    }

    /** A lowered current limit is enforced for overwrite, keepboth and archive conflict requests. */
    @ParameterizedTest
    @CsvSource({"false,file", "true,file", "false,fileArchive", "true,fileArchive"})
    void conflictUsesActualStoredSize(boolean keepBoth, String type) throws Exception {
        Map<String, String> before = snapshot();
        basicLimit = "2";
        JSONObject staged = upload(request(0, 1, false, type, payload(1025)), 200);
        basicLimit = "1";
        MockHttpServletRequest request = request(0, 1, false, type, new byte[0]);
        request.setRequestURI("/admin/upload/overwrite");
        AdminUploadController controller = new AdminUploadController();
        String key = staged.getString("key");
        JSONObject result = new JSONObject(keepBoth
            ? controller.keepboth(key, "/files/a/", "test.txt", type, request)
            : controller.overwrite(key, "/files/a/", "test.txt", type, request));
        assertFalse(result.getBoolean("success"));
        assertEquals(before, snapshot());
        assertNull(AdminUploadServlet.getTempFilePath(key));
        assertEquals(List.of(), hooks);
    }

    @Test
    void conflictRefusalNeverDeletesPublishedTarget() throws Exception {
        basicLimit = "2";
        allowPublish = true;
        String key = upload(request(0, 1, true, "file", payload(1025)), 200).getString("key");
        basicLimit = "1";
        allowPublish = false;
        hooks.clear();
        Map<String, String> before = snapshot();
        JSONObject result = new JSONObject(new AdminUploadController().overwrite(key, "/files/a/", "test.txt", "file",
            request(0, 1, false, "file", new byte[0])));
        assertFalse(result.getBoolean("success"));
        assertEquals(before, snapshot());
        assertEquals(List.of(), hooks);
    }

    /** Permitted conflict resolution reaches the move adapter with the complete bounded file. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void conflictAcceptsBoundedFile(boolean keepBoth) throws Exception {
        String key = upload(request(0, 1, false, "file", payload(1024)), 200).getString("key");
        allowPublish = true;
        AdminUploadController controller = new AdminUploadController();
        MockHttpServletRequest request = request(0, 1, false, "file", new byte[0]);
        JSONObject result = new JSONObject(keepBoth
            ? controller.keepboth(key, "/files/a/", "test.txt", "file", request)
            : controller.overwrite(key, "/files/a/", "test.txt", "file", request));
        assertTrue(result.getBoolean("success"), result.toString());
        assertArrayEquals(payload(1024), Files.readAllBytes(fs.resolve("files/a/" + (keepBoth ? "test-1.txt" : "test.txt"))));
        if (keepBoth) assertArrayEquals(new byte[] {7, 8, 9}, Files.readAllBytes(fs.resolve("files/a/test.txt")));
    }

    /** Malformed editor content remains staged and cannot truncate the existing destination. */
    @Test
    void invalidBase64KeepsDestinationAndCleansStaging() throws Exception {
        Map<String, String> before = snapshot();
        MockHttpServletRequest request = request(0, 1, true, "file", new byte[] {'!'});
        request.addParameter("encoding", "base64");
        assertRefused(upload(request, 200), before);
    }

    /** The raw Base64 transport is bounded before image decoding or any write hook. */
    @Test
    void oversizedBase64CannotReachDecoder() throws Exception {
        Map<String, String> before = snapshot();
        MockHttpServletRequest request = request(0, 1, true, "image", payload(1025));
        request.addParameter("encoding", "base64");
        assertRefused(upload(request, 413), before);
    }

    /** Small PNG editor uploads still preserve every encoded image byte after staged validation. */
    @Test
    void validBase64PngPreservesBytes() throws Exception {
        var png = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", png);
        MockHttpServletRequest request = request(0, 1, true, "image", Base64.getEncoder().encode(png.toByteArray()));
        request.setParameter("name", "image.png");
        request.addParameter("encoding", "base64");
        allowPublish = true;
        assertTrue(upload(request, 200).getBoolean("success"));
        assertArrayEquals(png.toByteArray(), Files.readAllBytes(fs.resolve("files/a/image.png")));
        try (var paths = Files.list(fs.resolve("WEB-INF/tmp"))) { assertEquals(1, paths.count()); }
    }

    /** Both absent parts and container-side multipart failures discard earlier chunks. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void containerFailureCleansSession(boolean missing) throws Exception {
        Map<String, String> before = snapshot();
        upload(request(0, 2, true, "file", payload(400)), 200);
        MockHttpServletRequest request = Mockito.spy(request(1, 2, true, "file", new byte[0]));
        if (missing) Mockito.doReturn(null).when(request).getPart("file");
        else Mockito.doThrow(new IllegalStateException("dummy multipart failure")).when(request).getPart("file");
        assertRefused(upload(request, 400), before);
    }

    /** Real loopback HTTP and Tomcat multipart parsing, with a dummy session identity inserted by a test filter. */
    @ParameterizedTest
    @CsvSource({"1025,false,false,413", "1025,true,false,413", "1024,true,false,200", "917,false,false,200", "1025,false,true,200"})
    void socketHttpUsesActualMultipartBytes(int size, boolean chunked, boolean unlimited, int expectedStatus) throws Exception {
        Map<String, String> before = snapshot();
        Path containerParts = Files.createDirectory(scratch.resolve("container-parts"));
        org.apache.catalina.startup.Tomcat tomcat = new org.apache.catalina.startup.Tomcat();
        tomcat.setBaseDir(scratch.resolve("tomcat").toString());
        tomcat.setPort(0);
        tomcat.getConnector().setProperty("address", "127.0.0.1");
        tomcat.getConnector().setProperty("maxThreads", "2");
        tomcat.getConnector().setProperty("minSpareThreads", "1");
        var context = tomcat.addContext("", Files.createDirectory(scratch.resolve("web")).toString());
        context.setParentClassLoader(getClass().getClassLoader());
        var servlet = org.apache.catalina.startup.Tomcat.addServlet(context, "upload", new AdminUploadServlet());
        // Disable container size quotas here so a 413 proves the application limit, with all Part files in scratch.
        servlet.setMultipartConfigElement(new jakarta.servlet.MultipartConfigElement(containerParts.toString(), -1, -1, 0));
        context.addServletMappingDecoded("/admin/upload/chunk", "upload");
        var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var definition = new org.apache.tomcat.util.descriptor.web.FilterDef();
        definition.setFilterName("dummy-identity-and-isolation");
        definition.setFilter((incoming, outgoing, chain) -> {
            AdminUploadByteLimitTest worker = new AdminUploadByteLimitTest();
            worker.scratch = scratch;
            worker.allowPublish = expectedStatus == 200;
            try {
                // Mockito static mocks are thread-local: install all blockers on the request thread too.
                worker.openIsolation(false);
                if (unlimited) worker.actor.removeDisabledItem("editor_unlimited_upload");
                // Inject a dummy admin only for this local servlet fixture; this does not exercise the login/security chain.
                ((jakarta.servlet.http.HttpServletRequest) incoming).getSession()
                    .setAttribute(Constants.USER_KEY, worker.actor);
                chain.doFilter(incoming, outgoing);
                if (incoming.getParameter("dzchunkindex").equals(Integer.toString(Integer.parseInt(incoming.getParameter("dztotalchunkcount")) - 1))) {
                    assertNull(((jakarta.servlet.http.HttpServletRequest) incoming).getSession()
                        .getAttribute("partialUploadFile-test.txt"), "Final HTTP request must remove the real session state");
                }
            } catch (Throwable error) {
                failure.set(error);
                throw new jakarta.servlet.ServletException(error);
            } finally {
                synchronized (hooks) { hooks.addAll(worker.hooks); }
                try { worker.close(); }
                catch (Exception error) { failure.set(error); }
            }
        });
        context.addFilterDef(definition);
        var mapping = new org.apache.tomcat.util.descriptor.web.FilterMap();
        mapping.setFilterName(definition.getFilterName());
        mapping.addURLPattern("/*");
        context.addFilterMap(mapping);
        SocketResult result;
        try {
            tomcat.start();
            int port = tomcat.getConnector().getLocalPort();
            if (chunked) {
                SocketResult first = postMultipart(port, payload(700), 0, 2, null);
                assertEquals(200, first.status(), first.body());
                assertTrue(new JSONObject(first.body()).getBoolean("success"));
                result = postMultipart(port, Arrays.copyOfRange(payload(size), 700, size), 1, 2, first.cookie());
            } else result = postMultipart(port, payload(size), 0, 1, null);
        } finally {
            tomcat.stop();
            tomcat.destroy();
        }
        assertNull(failure.get(), () -> String.valueOf(failure.get()));
        assertEquals(expectedStatus, result.status(), result.body());
        JSONObject json = new JSONObject(result.body());
        System.out.println("F019_SOCKET_HTTP status=" + result.status() + " response=" + result.body());
        if (expectedStatus == 413) {
            assertRefused(json, before);
        } else {
            assertTrue(json.getBoolean("success"), result.body());
            keys.add(json.getString("key"));
            byte[] expected = payload(size);
            if (chunked) {
                byte[] prefix = payload(700);
                System.arraycopy(prefix, 0, expected, 0, prefix.length);
            }
            assertArrayEquals(expected, Files.readAllBytes(fs.resolve("files/a/test.txt")));
            before.put("files/a/test.txt", "file:" + Base64.getEncoder().encodeToString(expected));
            assertEquals(before, snapshot());
        }
        try (var files = Files.list(containerParts)) {
            assertEquals(0, files.count(), "Tomcat's multipart files must also be removed");
        }
    }

    private record SocketResult(int status, String body, String cookie) {}

    private SocketResult postMultipart(int port, byte[] bytes, int chunk, int chunks, String cookie) throws Exception {
        String query = "?name=test.txt&destinationFolder=/files/a/&writeDirectlyToDestination=true"
            + "&overwriteMode=overwrite&uploadType=file&dztotalfilesize=1&dzchunkindex=" + chunk + "&dztotalchunkcount=" + chunks;
        java.net.HttpURLConnection connection = (java.net.HttpURLConnection)
            java.net.URI.create("http://127.0.0.1:" + port + "/admin/upload/chunk" + query).toURL().openConnection();
        connection.setConnectTimeout(2000);
        connection.setReadTimeout(10000);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=f019-dummy-boundary");
        if (cookie != null) connection.setRequestProperty("Cookie", cookie);
        byte[] prefix = ("--f019-dummy-boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"test.txt\"\r\n"
            + "Content-Type: application/octet-stream\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        byte[] suffix = "\r\n--f019-dummy-boundary--\r\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        // Send an honest HTTP body length but an understated dztotalfilesize to reproduce the original trust error.
        connection.setFixedLengthStreamingMode(prefix.length + bytes.length + suffix.length);
        try {
            try (var output = connection.getOutputStream()) {
                output.write(prefix);
                output.write(bytes);
                output.write(suffix);
            }
            int status = connection.getResponseCode();
            String sessionCookie = connection.getHeaderField("Set-Cookie");
            try (var input = status >= 400 ? connection.getErrorStream() : connection.getInputStream()) {
                return new SocketResult(status, new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8),
                    sessionCookie == null ? cookie : sessionCookie.split(";")[0]);
            }
        } finally {
            connection.disconnect();
        }
    }

    /** An unrelated validation error must not introduce a new way to discard a staged upload. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void conflictValidationFailurePreservesStagedUpload(boolean missingAdmin) throws Exception {
        String key = upload(request(0, 1, false, "file", payload(917)), 200).getString("key");
        Map<String, String> before = snapshot();
        String stored = AdminUploadServlet.getTempFilePath(key);
        if (missingAdmin) actor.setAdmin(false);
        JSONObject result = new JSONObject(new AdminUploadController().overwrite(key,
            missingAdmin ? "/files/a/" : "/templates/", "test.txt", "file", request(0, 1, false, "file", new byte[0])));
        assertFalse(result.getBoolean("success"));
        assertEquals(before, snapshot());
        assertEquals(stored, AdminUploadServlet.getTempFilePath(key));
        assertEquals(List.of(), hooks);
    }

    /** The overflow branch is tested with a one-byte stream rather than a large payload. */
    @Test
    void counterCannotOverflow() throws Exception {
        var method = AdminUploadServlet.class.getDeclaredMethod("copyWithinLimit", InputStream.class,
            java.io.OutputStream.class, long.class, long.class);
        method.setAccessible(true);
        var output = new java.io.ByteArrayOutputStream();
        var error = assertThrows(java.lang.reflect.InvocationTargetException.class,
            () -> method.invoke(null, new ByteArrayInputStream(new byte[] {1}), output, Long.MAX_VALUE, 0L));
        assertInstanceOf(IOException.class, error.getCause());
        assertEquals(0, output.size());
    }

    @AfterEach
    void close() throws Exception {
        try {
            for (String key : keys) AdminUploadServlet.discardUnpublishedUpload(key);
        } finally {
            for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        }
    }
}
