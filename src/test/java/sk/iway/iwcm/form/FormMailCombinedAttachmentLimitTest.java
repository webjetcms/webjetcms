package sk.iway.iwcm.form;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.apache.commons.fileupload2.core.DiskFileItem;
import org.apache.commons.fileupload2.core.DiskFileItemFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsEntity;
import sk.iway.iwcm.components.form_settings.jpa.FormSettingsRepository;
import sk.iway.iwcm.components.form_settings.rest.FormSettingsService;
import sk.iway.iwcm.components.upload.XhrFileUploadService;
import sk.iway.iwcm.components.upload.XhrFileUploadServlet;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.JarPackaging;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.upload.UploadedFile;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises the classic FormMail decision and real scratch files without a CMS/DB bootstrap. */
class FormMailCombinedAttachmentLimitTest {
    @TempDir Path scratch;
    private Path fs;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final List<UploadedFile> multipart = new ArrayList<>();
    private final List<String> mutations = new ArrayList<>();
    private final List<Map<Integer, Object>> inserts = new ArrayList<>();
    private FormSettingsEntity settings;
    private XhrFileUploadService xhr;
    private boolean allowSave;
    private String savedFiles;
    private boolean failSettingsLoad;

    private static AssertionError forbidden(Object call) {
        return new AssertionError("Unexpected bootstrap or storage hook: " + call);
    }

    private <T extends AutoCloseable> T keep(T value) { isolation.add(value); return value; }

    @BeforeEach
    void setup() throws Exception {
        // This is the first WebJET operation. No default pool or factory may bootstrap.
        keep(Mockito.mockStatic(DBPool.class, call -> {
            if (call.getMethod().getName().equals("getConnection") && call.getArguments().length == 1
                    && call.getArgument(0) instanceof jakarta.servlet.http.HttpServletRequest) {
                mutation("save");
                return connection(); // Explicit JDBC double, never a pool connection.
            }
            throw forbidden(call.getMethod());
        }));
        fs = Files.createDirectory(scratch.resolve("fs"));
        // Include an existing target and an unrelated temp file so snapshot checks detect collateral
        // overwrites or cleanup, as well as unexpected creation of a new attachment destination.
        Files.createDirectories(fs.resolve("WEB-INF/formfiles"));
        Files.createDirectories(fs.resolve("WEB-INF/tmp"));
        Files.createDirectories(fs.resolve("multipart"));
        Files.write(fs.resolve("WEB-INF/formfiles/43_first.txt"), new byte[] {9, 8, 7});
        Files.write(fs.resolve("WEB-INF/tmp/unrelated.bin"), new byte[] {3, 2, 1});
        // Make configuration, identity, content and cache lookups explicit doubles. None may bootstrap
        // an existing CMS database while the real form code and file predicates execute below.
        keep(Mockito.mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getString" -> "useSMTPServer".equals(call.getArgument(0)) ? "true" : "";
            case "getBoolean" -> false;
            case "getLong" -> 1L; // Mail-only limit must not reject an otherwise permitted submission.
            case "getInt" -> 0;
            case "getArray" -> new String[0];
            case "getInstallName" -> "f043-dummy";
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(UsersDB.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(GroupsDB.class, call -> { throw forbidden(call.getMethod()); }));
        DocDB docs = Mockito.mock(DocDB.class, call -> { throw forbidden(call.getMethod()); });
        keep(Mockito.mockStatic(DocDB.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return docs;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(TemplatesDB.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return Mockito.mock(TemplatesDB.class);
            throw forbidden(call.getMethod());
        }));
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
        keep(Mockito.mockStatic(Adminlog.class, call -> { mutation("audit"); return null; }));
        keep(Mockito.mockStatic(Logger.class));
        keep(Mockito.mockStatic(RequestBean.class, call -> {
            if (Set.of("addAllowedParameter", "addParameter", "addError").contains(call.getMethod().getName())) return null;
            if (call.getMethod().getName().equals("isAdminLogged")) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(SetCharacterEncodingFilter.class, call -> switch (call.getMethod().getName()) {
            case "getEncoding" -> "UTF-8";
            case "getCurrentRequestBean" -> null;
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(PageLng.class, call -> {
            if (Set.of("getUserLng", "getUserLngIso").contains(call.getMethod().getName())) return "en";
            throw forbidden(call.getMethod());
        }));
        // Feed dummy stored settings through the real restriction mapper. This exercises the server's
        // policy selection without treating a mocked repository result as a DB commit/reload proof.
        settings = new FormSettingsEntity();
        settings.setFormName("f043_dummy");
        settings.setForward("/ok");
        settings.setForwardFail("/failed?dummy=1");
        settings.setAllowedExtensions("txt,png");
        settings.setMaxSizeInKilobytes(1);
        settings.setMaxCombinedSizeInKilobytes(1L);
        FormSettingsRepository repository = Mockito.mock(FormSettingsRepository.class, call -> {
            if (call.getMethod().getName().equals("findByFormNameAndDomainId")) {
                assertEquals("f043_dummy", call.getArgument(0));
                return settings;
            }
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(FormSettingsService.class, call -> switch (call.getMethod().getName()) {
            case "loadEntity" -> settings;
            case "load" -> {
                if (failSettingsLoad) throw new IllegalStateException("dummy settings failure");
                yield Map.of("forward", settings.getForward(), "forwardFail", settings.getForwardFail());
            }
            case "getFileRestriction" -> call.callRealMethod();
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(FormDB.class, call -> {
            if (Set.of("isThereFileRestrictionFor", "getFileRestrictionFor").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(sk.iway.iwcm.common.CloudToolsForCore.class, call -> switch (call.getMethod().getName()) {
            case "getDomainId" -> 1;
            case "getDomainIdSqlWhere" -> "";
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(Tools.class, call -> {
            String name = call.getMethod().getName();
            if (name.equals("getServerName")) return "f043.invalid";
            if (name.equals("getSpringBean")) {
                assertEquals("formSettingsRepository", call.getArgument(0));
                return repository;
            }
            if (name.equals("getRealPath")) return fs.resolve(((String) call.getArgument(0)).replaceFirst("^/", "")).toString();
            // Only pure helpers used by this classic form and the real upload/type predicates.
            if (Set.of("isEmpty", "isNotEmpty", "getTokens", "replace", "getRequestParameter", "escapeHtml",
                    "getIntValue", "getStringValue", "getParameter", "htmlToText", "safeLongToInt", "removeNbsp").contains(name)) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(DB.class, call -> {
            if (call.getMethod().getName().equals("internationalToEnglish")) return call.callRealMethod();
            if (call.getMethod().getName().equals("setClob")) {
                ((PreparedStatement) call.getArgument(0)).setString(call.getArgument(1), call.getArgument(2));
                return null;
            }
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(PathFilter.class, call -> {
            if (call.getMethod().getName().equals("getRealPath")) return Tools.getRealPath(call.getArgument(0));
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(DocTools.class, call -> {
            if (Set.of("removeChars", "removeCharsDir", "removeCharsDirImpl").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(FileTools.class, call -> {
            String name = call.getMethod().getName();
            if (Set.of("isFileAllowedForUpload", "isFileTypeForbiddenForUpload", "getFileExtension", "formatFileSize",
                    "formatFileSizeFromKb", "getFormatFileSize", "isFile").contains(name)) return call.callRealMethod();
            if (name.equals("symlinkReplaceToRootPath")) return call.getArgument(0);
            if (name.equals("moveFile")) { mutation("move"); return call.callRealMethod(); }
            throw forbidden(call.getMethod());
        }));
        // Use real disk streams/copy/move, with DB/JAR storage disabled. Persistent hook entries are
        // recorded before delegation so refusals fail before they can mutate any target or history.
        keep(Mockito.mockStatic(IwcmFsDB.class, call -> switch (call.getMethod().getName()) {
            case "getVirtualPath" -> ((String) call.getArgument(0)).substring(fs.toString().length());
            case "useDBStorage", "useVersioning" -> false;
            case "writeFiletoDest" -> { mutation("copy"); yield call.callRealMethod(); }
            case "saveFileHistory" -> { mutation("history"); yield false; }
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(JarPackaging.class, call -> {
            if (call.getMethod().getName().equals("isJarPackaging")) return false;
            throw forbidden(call.getMethod());
        }));
        // Make even tiny parser payloads use our own disk repository so rollback is observable.
        var factoryBuilder = DiskFileItemFactory.builder().setPath(fs.resolve("multipart")).setBufferSize(0);
        keep(Mockito.mockStatic(DiskFileItemFactory.class, call -> {
            if (call.getMethod().getName().equals("builder")) return factoryBuilder;
            throw forbidden(call.getMethod());
        }));
        xhr = new XhrFileUploadService();
        keep(Mockito.mockStatic(XhrFileUploadServlet.class, call -> {
            if (call.getMethod().getName().equals("getService")) return xhr;
            throw forbidden(call.getMethod());
        }));
    }

    private void mutation(String name) {
        // This also stops the old-code negative control at its first save entry, before any write.
        mutations.add(name);
        assertTrue(allowSave, "Persistent operation entered on refusal: " + name);
    }

    /** The successful branch records JDBC arguments but performs no SQL, commit, factory or DB access. */
    private Connection connection() {
        return Mockito.mock(Connection.class, call -> {
            if (call.getMethod().getName().equals("close")) return null;
            if (!call.getMethod().getName().equals("prepareStatement")) throw forbidden(call.getMethod());
            String sql = call.getArgument(0);
            Map<Integer, Object> parameters = new TreeMap<>();
            return Mockito.mock(PreparedStatement.class, statement -> switch (statement.getMethod().getName()) {
                case "setString", "setInt", "setTimestamp" -> { parameters.put(statement.getArgument(0), statement.getArgument(1)); yield null; }
                case "executeQuery" -> {
                    ResultSet rs = Mockito.mock(ResultSet.class);
                    Mockito.when(rs.next()).thenReturn(true, false);
                    Mockito.when(rs.getInt("id")).thenReturn(43);
                    yield rs;
                }
                case "execute" -> {
                    if (sql.startsWith("INSERT")) inserts.add(new TreeMap<>(parameters));
                    if (sql.startsWith("UPDATE forms SET files")) savedFiles = (String) parameters.get(1);
                    yield true;
                }
                case "close" -> null;
                default -> throw forbidden(statement.getMethod());
            });
        });
    }

    private IwcmRequest request() {
        MockHttpServletRequest raw = new MockHttpServletRequest();
        raw.setMethod("POST");
        raw.setRequestURI("/formmail.do");
        raw.addParameter("savedb", "f043_dummy");
        raw.addParameter("fields", "message");
        raw.addParameter("message", "dummy submission");
        raw.addParameter("forceTextPlain", "true");
        raw.addParameter("forward", "/ok");
        raw.addParameter("forwardFail", "/failed?dummy=1");
        return new IwcmRequest(raw);
    }

    private UploadedFile multipart(String name, byte[] bytes, boolean falseSize) throws Exception {
        DiskFileItem item = DiskFileItem.builder().setPath(fs.resolve("multipart")).setBufferSize(0)
            .setFieldName("attachment").setFileName(name).get();
        try (var out = item.getOutputStream()) { out.write(bytes); }
        UploadedFile file = new UploadedFile(item);
        // Deliberately under-report metadata: acceptance must still depend on the full disk stream.
        if (falseSize) { file = Mockito.spy(file); Mockito.doReturn(1).when(file).getFileSize(); }
        multipart.add(file);
        return file;
    }

    private String xhr(String key, String name, byte[] bytes) throws Exception {
        Path dir = Files.createDirectory(fs.resolve("WEB-INF/tmp/" + key));
        Files.write(dir.resolve("final_" + name.replace(".", "__upload__dummy.")), bytes);
        return key;
    }

    private static byte[] payload(int size) {
        byte[] bytes = new byte[size];
        for (int i = 0; i < size; i++) bytes[i] = (byte) (i * 31 + 17);
        return bytes;
    }

    private Map<String, String> snapshot() throws Exception {
        // Compare every directory and every file byte, including temp sources and unrelated sentinels.
        // Checking only the intended output would miss a partial write or an overly broad cleanup.
        Map<String, String> result = new TreeMap<>();
        try (Stream<Path> paths = Files.walk(fs)) {
            for (Path path : paths.toList()) {
                assertFalse(Files.isSymbolicLink(path));
                result.put(fs.relativize(path).toString(), Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
                    ? "directory" : "file:" + Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
            }
        }
        return result;
    }

    private void verify(IwcmRequest request, boolean accepted, Map<String, String> before, Map<String, byte[]> outputs,
                        List<String> movedKeys) throws Exception {
        allowSave = accepted;
        String forward = FormMailAction.saveForm(request, Map.of("attachment", multipart), multipart, null);
        verifyResult(request, forward, accepted, before, outputs, movedKeys);
    }

    private void verifyResult(IwcmRequest request, String forward, boolean accepted, Map<String, String> before,
                              Map<String, byte[]> outputs, List<String> movedKeys) throws Exception {
        assertEquals(accepted ? "/ok?formsend=true" : "/failed?dummy=1&formfail=bad_file", forward);
        if (!accepted) {
            // A refusal must leave both persistence seams and the entire scratch tree untouched.
            assertEquals(List.of(), mutations);
            assertEquals(List.of(), inserts);
            assertNull(request.getAttribute("formMailFormFormId"));
            assertEquals(before, snapshot());
        } else {
            // Verify exact JDBC arguments and exact FS changes; the JDBC double performs no real SQL.
            assertEquals(1, inserts.size());
            assertEquals("f043_dummy", inserts.get(0).get(1));
            assertEquals("message~dummy submission", inserts.get(0).get(2));
            assertEquals("message: dummy submission\n", inserts.get(0).get(4));
            assertEquals("43", request.getAttribute("formMailFormFormId"));
            Map<String, String> expected = new TreeMap<>(before);
            for (String key : movedKeys) expected.keySet().removeIf(path -> path.startsWith("WEB-INF/tmp/" + key + "/"));
            outputs.forEach((name, bytes) -> expected.put("WEB-INF/formfiles/43_" + name,
                "file:" + Base64.getEncoder().encodeToString(bytes)));
            assertEquals(expected, snapshot());
            assertEquals(outputs.keySet(), Set.of(savedFiles.split(",")) .stream().map(name -> name.substring(3)).collect(java.util.stream.Collectors.toSet()));
            assertEquals(movedKeys.size(), mutations.stream().filter("move"::equals).count());
        }
    }

    static Stream<Arguments> limits() {
        // Run one byte-boundary matrix for both inputs and their combination, including unlimited
        // and overflowing KiB configurations. All payloads remain small enough for a bounded test.
        return Stream.of("multipart", "xhr", "mixed").flatMap(mode -> Stream.of(
            Arguments.of(mode, 1L, 700, 325, false), Arguments.of(mode, 1L, 700, 324, true),
            Arguments.of(mode, 1L, 700, 200, true), Arguments.of(mode, 0L, 700, 325, true),
            Arguments.of(mode, Long.MAX_VALUE, 700, 325, true)));
    }

    @ParameterizedTest(name = "{0}, KiB={1}, bytes={2}+{3}, accepted={4}")
    @MethodSource("limits")
    void combinedActualBytes(String mode, long limit, int first, int second, boolean accepted) throws Exception {
        settings.setMaxCombinedSizeInKilobytes(limit);
        IwcmRequest request = request();
        List<String> keys = new ArrayList<>();
        if (!mode.equals("xhr")) multipart("first.txt", payload(first), true);
        else keys.add(xhr("first", "first.txt", payload(first)));
        if (mode.equals("multipart")) multipart("second.txt", payload(second), true);
        else keys.add(xhr("second", "second.txt", payload(second)));
        if (!keys.isEmpty()) {
            request.setParameter("Multiupload.formElementName", "upload");
            request.setParameter("upload", String.join(";", keys));
        }
        verify(request, accepted, snapshot(), Map.of("first.txt", payload(first), "second.txt", payload(second)), keys);
    }

    static Stream<Arguments> entryPoints() {
        return Stream.of("multipart", "xhr", "mixed").flatMap(mode -> Stream.of(Arguments.of(mode, false), Arguments.of(mode, true)));
    }

    @ParameterizedTest @MethodSource("entryPoints")
    void executeParsesMultipartAndCleansUpItsOwnItems(String mode, boolean accepted) throws Exception {
        // Exercise the actual parser and servlet method directly. This is not a socket HTTP or login test.
        IwcmRequest request = request();
        MockHttpServletRequest raw = (MockHttpServletRequest) request.getRequest();
        List<String> moved = new ArrayList<>();
        byte[] first = payload(700);
        byte[] second = payload(accepted ? 324 : 325);
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        if (mode.equals("xhr")) {
            moved.add(xhr("first", "first.txt", first));
            raw.setContentType("application/x-www-form-urlencoded");
        } else {
            body.write(("--f043boundary\r\nContent-Disposition: form-data; name=\"attachment\"; filename=\"first.txt\"\r\nContent-Type: text/plain\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            body.write(first);
            body.write("\r\n".getBytes(StandardCharsets.US_ASCII));
            raw.setContentType("multipart/form-data; boundary=f043boundary");
        }
        if (mode.equals("multipart")) {
            body.write(("--f043boundary\r\nContent-Disposition: form-data; name=\"attachment\"; filename=\"second.txt\"\r\nContent-Type: text/plain\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            body.write(second);
            body.write("\r\n".getBytes(StandardCharsets.US_ASCII));
        } else moved.add(xhr("second", "second.txt", second));
        body.write("--f043boundary--\r\n".getBytes(StandardCharsets.US_ASCII));
        raw.setContent(body.toByteArray());
        if (!moved.isEmpty()) {
            request.setParameter("Multiupload.formElementName", "upload");
            request.setParameter("upload", String.join(";", moved));
        }
        Map<String, String> before = snapshot();
        MockHttpServletResponse response = new MockHttpServletResponse();
        allowSave = accepted;
        FormMailAction.execute(request, response);
        verifyResult(request, response.getRedirectedUrl(), accepted, before,
            Map.of("first.txt", first, "second.txt", second), moved);
    }

    @Test void repeatedKeysAndFieldsAreMovedAndCountedOnce() throws Exception {
        IwcmRequest request = request();
        xhr("first", "first.txt", payload(700));
        request.setParameterValues("Multiupload.formElementName", new String[] {"upload", "upload", "other"});
        request.setParameterValues("upload", new String[] {"", " ;first;first; "});
        request.setParameter("other", "first");
        verify(request, true, snapshot(), Map.of("first.txt", payload(700)), List.of("first"));
    }

    @Test void repeatedMultipartOccurrencesCountEachAcceptedCopy() throws Exception {
        UploadedFile file = multipart("first.txt", payload(600), true);
        multipart.add(file);
        verify(request(), false, snapshot(), Map.of(), List.of());
        multipart.remove(1);
    }

    static Stream<Arguments> invalidKeys() {
        return Stream.of("unknown", "missing", "directory", "lookup-error").map(Arguments::of);
    }

    @ParameterizedTest @MethodSource("invalidKeys")
    void invalidKeyRejectsBeforeSaveAndPreservesAllTempFiles(String kind) throws Exception {
        IwcmRequest request = request();
        xhr("first", "first.txt", payload(100));
        if (kind.equals("missing")) Files.createDirectory(fs.resolve("WEB-INF/tmp/missing"));
        if (kind.equals("directory")) Files.createDirectories(fs.resolve("WEB-INF/tmp/directory/final_bad.txt"));
        if (kind.equals("lookup-error")) {
            xhr = Mockito.spy(xhr);
            Mockito.doThrow(new IllegalStateException("dummy lookup failure")).when(xhr).getTempFilePath(kind);
        }
        request.setParameter("Multiupload.formElementName", "upload");
        request.setParameter("upload", "first;" + kind);
        verify(request, false, snapshot(), Map.of(), List.of());
    }

    @Test void missingOptionalUploadFieldAddsNoAttachment() throws Exception {
        IwcmRequest request = request();
        request.setParameter("Multiupload.formElementName", "missingField");
        multipart("first.txt", payload(100), false);
        verify(request, true, snapshot(), Map.of("first.txt", payload(100)), List.of());
    }

    @Test void individualExtensionStillRejectsWithUnlimitedCombinedLimit() throws Exception {
        settings.setMaxCombinedSizeInKilobytes(0L);
        multipart("first.pdf", payload(10), false);
        verify(request(), false, snapshot(), Map.of(), List.of());
    }

    @Test void individualSizeStillRejects() throws Exception {
        settings.setMaxCombinedSizeInKilobytes(0L);
        multipart("first.txt", payload(2048), false);
        verify(request(), false, snapshot(), Map.of(), List.of());
    }

    @Test void individualImageDimensionsStillReject() throws Exception {
        settings.setMaxCombinedSizeInKilobytes(0L);
        settings.setPictureWidth(1);
        var image = new java.awt.image.BufferedImage(2, 1, java.awt.image.BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", bytes);
        multipart("first.png", bytes.toByteArray(), false);
        verify(request(), false, snapshot(), Map.of(), List.of());
    }

    @Test void xhrIndividualExtensionStillRejects() throws Exception {
        IwcmRequest request = request();
        xhr("first", "first.pdf", payload(10));
        request.setParameter("Multiupload.formElementName", "upload");
        request.setParameter("upload", "first");
        verify(request, false, snapshot(), Map.of(), List.of());
    }

    @Test void readFailureClosesStreamAndDoesNotWrite() throws Exception {
        UploadedFile file = multipart("first.txt", payload(100), false);
        UploadedFile broken = Mockito.spy(file);
        boolean[] closed = {false};
        Mockito.doReturn(new InputStream() {
            @Override public int read() throws IOException { throw new IOException("dummy read failure"); }
            @Override public void close() { closed[0] = true; }
        }).when(broken).getInputStream();
        multipart.set(0, broken);
        verify(request(), false, snapshot(), Map.of(), List.of());
        assertTrue(closed[0]);
    }

    @Test void excludedMultipartEntriesDoNotConsumeCombinedBudget() throws Exception {
        multipart.add(null);
        multipart("", payload(1000), false);
        multipart("first.exe", payload(1000), false);
        multipart("first.txt", payload(100), false);
        verify(request(), true, snapshot(), Map.of("first.txt", payload(100)), List.of());
        multipart.remove(0);
    }

    @Test void multipartParserFailureCannotAcceptPartialSubmission() throws Exception {
        IwcmRequest request = request();
        MockHttpServletRequest raw = (MockHttpServletRequest) request.getRequest();
        raw.setContentType("multipart/form-data"); // Missing boundary is a parser failure, not an empty form.
        raw.setContent(payload(10));
        Map<String, String> before = snapshot();
        MockHttpServletResponse response = new MockHttpServletResponse();
        FormMailAction.execute(request, response);
        verifyResult(request, response.getRedirectedUrl(), false, before, Map.of(), List.of());
    }

    @Test void executeCleansParserItemsWhenSettingsLoadFails() throws Exception {
        IwcmRequest request = request();
        MockHttpServletRequest raw = (MockHttpServletRequest) request.getRequest();
        raw.setContentType("multipart/form-data; boundary=f043boundary");
        raw.setContent(("--f043boundary\r\nContent-Disposition: form-data; name=\"attachment\"; filename=\"first.txt\"\r\n\r\ndummy\r\n--f043boundary--\r\n").getBytes(StandardCharsets.US_ASCII));
        failSettingsLoad = true;
        Map<String, String> before = snapshot();
        assertThrows(IllegalStateException.class, () -> FormMailAction.execute(request, new MockHttpServletResponse()));
        assertEquals(before, snapshot());
        assertTrue(mutations.isEmpty());
    }

    @Test void preexistingInvalidFilesCannotReachSaveOrHooks() throws Exception {
        IwcmRequest request = request();
        request.setAttribute("invalidFiles", true);
        multipart("first.txt", payload(100), false);
        verify(request, false, snapshot(), Map.of(), List.of());
    }

    @Test void conversionAndAdditionNeverWrap() throws Exception {
        assertEquals(0, FormMailAction.combinedLimitInBytes(0));
        assertEquals(0, FormMailAction.combinedLimitInBytes(-1));
        assertEquals(1024, FormMailAction.combinedLimitInBytes(1));
        assertEquals(Long.MAX_VALUE - 1023, FormMailAction.combinedLimitInBytes(Long.MAX_VALUE / 1024));
        assertEquals(Long.MAX_VALUE, FormMailAction.combinedLimitInBytes(Long.MAX_VALUE / 1024 + 1));
        assertThrows(IOException.class, () -> FormMailAction.countAttachmentBytes(new ByteArrayInputStream(new byte[] {1}), Long.MAX_VALUE, Long.MAX_VALUE));
    }

    @AfterEach
    void cleanup() throws Exception {
        try {
            // Destroy only uploads created by this fixture; JUnit owns removal of this test's @TempDir.
            for (UploadedFile file : multipart) if (file != null) file.destroy();
            if (fs != null) try (Stream<Path> paths = Files.walk(fs.resolve("multipart"))) { assertEquals(1, paths.count()); }
        } finally {
            for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        }
    }
}
