package sk.iway.iwcm.filebrowser;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Modifier;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.stream.Stream;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.*;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.*;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.*;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.i18n.*;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.io.JarPackaging;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Real service, folder policy and controller dispatch with strict bootstrap and hook boundaries. */
class FilePropertiesWriteTest {
    enum Entry { SERVICE, CONTROLLER }
    protected record Row(String fileName, String link, int atrId, String text, Integer number, Boolean flag) { }
    protected static final String DELETE = "DELETE FROM file_atr WHERE link=?";
    protected static final String INSERT = "INSERT INTO file_atr (file_name, link, atr_id, value_string, value_int, value_bool) VALUES (?, ?, ?, ?, ?, ?)";
    @TempDir Path root;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    protected final List<Row> rows = new ArrayList<>();
    private List<Row> expectedRows;
    private Map<String, String> expectedFiles;
    protected final List<String> effects = new ArrayList<>();
    protected final List<List<Object>> sqlCalls = new ArrayList<>();
    protected boolean allowEffects;
    private boolean defaultDisableUpload, showOnlyWritable;
    private String defaultFolders = "";
    private Identity actor;
    protected MockHttpServletRequest request;
    private EditForm form;
    private EditorForm indexedForm;
    private boolean indexPresent, updateReferences, allowGet;
    private String expectedDir, expectedName, expectedOriginal;

    private <T extends AutoCloseable> T keep(T value) { isolation.add(value); return value; }
    private static AssertionError forbidden(Object method) { return new AssertionError("Unexpected entry: " + method); }
    private void effect(String name) { assertTrue(allowEffects, "Entry before authorization: " + name); effects.add(name); }

    @BeforeEach
    void isolate() throws Exception {
        // First boundary, before application bootstrap, any connection delegate, MVC or validation factory.
        keep(mockStatic(DBPool.class, call -> {
            effect("connection");
            assertEquals("getConnection", call.getMethod().getName());
            assertArrayEquals(new Class<?>[]{jakarta.servlet.http.HttpServletRequest.class}, call.getMethod().getParameterTypes());
            assertSame(request, call.getArgument(0));
            return openApplicationConnection();
        }));
        keep(mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getArray" -> "FileBrowserTools.forbiddenSymbols".equals(call.getArgument(0))
                ? new String[] {"@", "#", "+", "{", "}", "="} : new String[0];
            case "getBoolean" -> switch ((String) call.getArgument(0)) {
                case "defaultDisableUpload" -> defaultDisableUpload;
                case "fbrowserShowOnlyWritableFolders" -> showOnlyWritable;
                default -> false;
            };
            case "getInt" -> 0;
            case "getInstallName" -> "f021-dummy";
            case "getStringExecuteMacro" -> defaultFolders;
            case "getString" -> switch ((String) call.getArgument(0)) {
                case "iwfs_timeInCache" -> "15";
                case "iwfs_blockSize" -> "1024";
                default -> "";
            };
            default -> throw forbidden(call.getMethod());
        }));
        keep(mockStatic(InitServlet.class, call -> {
            if (Set.of("isTypeCloud", "isWebjetInitialized").contains(call.getMethod().getName())) return false;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(GroupsDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(UsersDB.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return call.callRealMethod();
            if (call.getMethod().getName().equals("isFolderWritable")) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        Modules modules = mock(Modules.class, call -> {
            if (call.getMethod().getName().equals("isAllowedForDomain")) return true;
            assertEquals("isAvailable", call.getMethod().getName());
            assertEquals("menuFbrowser", call.getArgument(0)); return true;
        });
        keep(mockStatic(Modules.class, call -> {
            assertEquals("getInstance", call.getMethod().getName()); return modules;
        }));
        keep(mockStatic(sk.iway.iwcm.Logger.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(Prop.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(PropDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(ConfDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(Cache.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(PathFilter.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(FileIndexerTools.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(FileIndexer.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(SendMail.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(WebjetEventPublisher.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(Adminlog.class, call -> {
            effect("audit");
            assertEquals("add", call.getMethod().getName());
            assertArrayEquals(new Object[]{Adminlog.TYPE_FILE_EDIT,
                "Rename file: oldUrl=" + expectedDir + "/" + expectedOriginal + " newUrl=" + expectedDir + "/" + expectedName, -1, -1}, call.getArguments());
            return null;
        }));
        keep(mockStatic(Tools.class, call -> {
            String name = call.getMethod().getName();
            if (Set.of("isEmpty", "isNotEmpty", "replace", "removeNbsp", "getIntValue", "URLEncode", "sessionGetAttribute").contains(name)) return call.callRealMethod();
            if (name.equals("getRealPath")) {
                effect("path");
                String path = call.getArgument(0);
                assertEquals(effects.stream().filter("path"::equals).count() == 1 ? expectedDir : expectedDir + "/" + expectedName, path);
                return root + path; // Preserve the exact input, including trailing slashes.
            }
            if (name.equals("renameFile")) {
                effect("rename");
                assertArrayEquals(new Object[]{root + expectedDir + "/" + expectedOriginal,
                    root + expectedDir + "/" + expectedName}, call.getArguments());
                return call.callRealMethod();
            }
            if (name.equals("formatFileSize")) { assertEquals(7L, (long) call.getArgument(0)); return "7 B"; }
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(IwcmFsDB.class, call -> switch (call.getMethod().getName()) {
            case "getVirtualPath" -> { assertTrue(((String) call.getArgument(0)).startsWith(root.toString())); yield "/dummy"; }
            case "useDBStorage" -> false;
            default -> throw forbidden(call.getMethod());
        }));
        keep(mockStatic(JarPackaging.class, call -> {
            if (call.getMethod().getName().equals("isJarPackaging")) return false;
            throw forbidden(call.getMethod());
        }));
        DocDB docs = mock(DocDB.class, call -> {
            effect("doc:" + call.getMethod().getName());
            if (call.getMethod().getName().equals("getDocIdFromURLImpl")) {
                String old = expectedDir + "/" + expectedOriginal;
                assertEquals(effects.stream().filter("doc:getDocIdFromURLImpl"::equals).count() == 1 ? old + ".html" : old.replace(".", "-") + ".html", call.getArgument(0));
                assertNull(call.getArgument(1)); return indexPresent ? 501 : -1;
            }
            if (call.getMethod().getName().equals("replaceTextAll")) {
                assertTrue(updateReferences);
                assertArrayEquals(new Object[]{expectedDir + "/" + expectedOriginal, expectedDir + "/" + expectedName, actor}, call.getArguments());
                return List.of();
            }
            throw forbidden(call.getMethod());
        });
        keep(mockStatic(DocDB.class, call -> {
            effect("doc-instance"); assertEquals("getInstance", call.getMethod().getName()); return docs;
        }));
        keep(mockStatic(EditorDB.class, call -> {
            effect("editor:" + call.getMethod().getName());
            assertTrue(indexPresent);
            switch (call.getMethod().getName()) {
                case "getEditorForm":
                    assertArrayEquals(new Object[]{request, 501, -1, -1}, call.getArguments());
                    indexedForm = new EditorForm(); return indexedForm;
                case "saveEditorForm":
                    assertSame(indexedForm, call.getArgument(0)); assertSame(request, call.getArgument(1));
                    assertEquals(expectedName, indexedForm.getTitle());
                    assertEquals(expectedName + " (7 B)", indexedForm.getNavbar());
                    assertEquals(expectedDir + "/" + expectedName + ".html", indexedForm.getVirtualPath());
                    assertEquals(expectedDir + "/" + expectedName, indexedForm.getExternalLink());
                    assertEquals(42, indexedForm.getAuthorId()); assertEquals("1", indexedForm.getPublish()); return 501;
                case "cleanSessionData": assertSame(request, call.getArgument(0)); return null;
                default: throw forbidden(call.getMethod());
            }
        }));
        keep(mockStatic(FileTools.class, call -> {
            effect("reference:" + call.getMethod().getName());
            assertTrue(updateReferences); assertEquals("getFileUsage", call.getMethod().getName());
            assertArrayEquals(new Object[]{expectedDir + "/" + expectedOriginal, actor}, call.getArguments());
            return List.of(); // F-022 foreign reference mutations are deliberately outside this fixture.
        }));
        keep(mockStatic(EditorToolsForCore.class, call -> {
            assertTrue(allowGet); assertEquals("fillEditFormFromFile", call.getMethod().getName());
            assertArrayEquals(new Object[]{"/files/a", "old.txt", false, actor}, call.getArguments());
            return form;
        }));
        keep(mockStatic(FileAtrDB.class, call -> {
            if (call.getMethod().getName().equals("getAtributes")) {
                assertTrue(allowGet); assertArrayEquals(new Object[]{"/files/a/old.txt", request}, call.getArguments()); return List.of();
            }
            effect("attribute-definition"); assertEquals("getAtrDef", call.getMethod().getName());
            assertSame(request, call.getArgument(1));
            int id = call.getArgument(0);
            if (id == 6) return null;
            FileAtrBean bean = new FileAtrBean(); bean.setAtrId(id);
            bean.setAtrType(id == 2 ? FileAtrDB.TYPE_INT : id == 3 || id == 4 ? FileAtrDB.TYPE_BOOL : FileAtrDB.TYPE_STRING);
            return bean;
        }));
        actor = new Identity(); actor.setUserId(42); actor.setAdmin(true);
        actor.setDisabledItemsTable(new HashMap<>()); actor.setWritableFolders("/files/a/");
        assertTrue(actor.isEnabledItem("menuFbrowser"));
        request = new MockHttpServletRequest(); request.getSession().setAttribute(Constants.USER_KEY, actor); request.setParameter("prop", "yes");
        request.setParameter("atr_1", "dummy text"); request.setParameter("atr_2", "007");
        request.setParameter("atr_3", "YES"); request.setParameter("atr_4", "no");
        request.setParameter("atr_5", ""); request.setParameter("atr_6", "unknown definition");
        form = form("/files/b", "old.txt", "New Name.txt");
        for (String dir : List.of("/files/a", "/files/b", "/files/a/child", "/files/ab", "/unrelated")) {
            Files.createDirectories(root.resolve(dir.substring(1)));
            Files.writeString(root.resolve(dir.substring(1) + "/old.txt"), "bytes-A");
            Files.writeString(root.resolve(dir.substring(1) + "/keep.txt"), "untouched " + dir);
            for (String slash : List.of("/", "//", "///")) {
                for (String file : List.of("old.txt", "new-name.txt", "Same Name.TXT")) {
                    rows.add(new Row(file, dir + slash + file, 1, "before " + dir, 19, true));
                    rows.add(new Row(file, dir + slash + file, 9, "keep extra", 23, false));
                }
            }
        }
        expectedRows = new ArrayList<>(rows); expectedFiles = fileSnapshot();
        openStore();
    }

    protected void openStore() throws Exception { }
    protected void closeStore() throws Exception { }
    protected List<Row> reloadRows() throws Exception { return new ArrayList<>(rows); }

    /** JDBC double records exact SQL and parameters; only the subclass proves persistence. */
    protected Connection openApplicationConnection() throws Exception {
        return mock(Connection.class, call -> {
            if (call.getMethod().getName().equals("close")) return null;
            assertEquals("prepareStatement", call.getMethod().getName());
            String sql = call.getArgument(0); assertTrue(sql.equals(DELETE) || sql.equals(INSERT));
            Map<Integer, Object> values = new TreeMap<>();
            return mock(PreparedStatement.class, statement -> {
                String name = statement.getMethod().getName();
                if (name.startsWith("set")) { values.put(statement.getArgument(0), name.equals("setNull") ? null : statement.getArgument(1)); return null; }
                if (name.equals("close")) return null;
                assertEquals("execute", name);
                List<Object> args = new ArrayList<>(values.values()); recordSql(sql, args);
                if (sql.equals(DELETE)) rows.removeIf(row -> row.link().equals(args.get(0)));
                else rows.add(new Row((String) args.get(0), (String) args.get(1), (Integer) args.get(2), (String) args.get(3), (Integer) args.get(4), (Boolean) args.get(5)));
                return false;
            });
        });
    }
    protected void recordSql(String sql, List<Object> args) {
        effect("sql"); List<Object> call = new ArrayList<>(); call.add(sql); call.addAll(args); sqlCalls.add(call);
    }
    private static List<Row> sorted(List<Row> list) {
        return list.stream().sorted(Comparator.comparing(Row::link).thenComparingInt(Row::atrId)).toList();
    }
    private Map<String, String> fileSnapshot() throws Exception {
        Map<String, String> snapshot = new TreeMap<>();
        try (var paths = Files.walk(root)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) snapshot.put(root.relativize(path).toString(), Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
        }
        return snapshot;
    }
    private static Map<String, Object> snapshot(EditForm value) throws Exception {
        Map<String, Object> fields = new TreeMap<>();
        for (var field : EditForm.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true); Object item = field.get(value);
            if (item instanceof int[] array) item = Arrays.toString(array);
            if (item instanceof String[] array) item = Arrays.toString(array);
            fields.put(field.getName(), item);
        }
        return fields;
    }
    private static EditForm form(String dir, String original, String name) {
        EditForm value = new EditForm(); value.setDir(dir); value.setOrigFile(original); value.setFile(name);
        value.setData("dummy body"); value.setOrigDir("dummy original directory"); value.setPasswordProtected(new int[]{31, 32});
        value.setIndexFulltext(true); value.setLogonDocId(81); value.setSelectedFilesToDelete(new String[]{"keep.txt"});
        return value;
    }
    private String save(Entry entry) {
        return entry == Entry.SERVICE ? FileBrowserService.saveFile(form, request)
            : new FbrowserController().executeSave(form, request, new MockHttpServletResponse());
    }
    private void denied(Entry entry) throws Exception {
        var before = snapshot(form);
        assertEquals("redirect:/403", save(entry));
        assertEquals(before, snapshot(form)); assertTrue(effects.isEmpty()); assertTrue(sqlCalls.isEmpty());
    }
    private void permit(String dir, String original, String name, boolean rename) throws Exception {
        allowEffects = true; expectedDir = dir; expectedOriginal = original; expectedName = name;
        String link = dir + "/" + name;
        expectedRows.removeIf(row -> row.link().equals(link));
        expectedRows.addAll(List.of(new Row(name, link, 1, "dummy text", null, null), new Row(name, link, 2, "7", 7, null),
            new Row(name, link, 3, null, null, true), new Row(name, link, 4, null, null, false)));
        if (rename) {
            String oldPath = root.relativize(Path.of(root + dir + "/" + original)).toString();
            String newPath = root.relativize(Path.of(root + dir + "/" + name)).toString();
            expectedFiles.put(newPath, expectedFiles.remove(oldPath));
        }
    }
    private void assertSql() {
        int connection = effects.indexOf("connection");
        assertEquals(List.of("connection", "sql", "attribute-definition", "sql", "attribute-definition", "sql",
            "attribute-definition", "sql", "attribute-definition", "sql", "attribute-definition", "attribute-definition"),
            effects.subList(connection, effects.size()));
        String link = expectedDir + "/" + expectedName;
        assertEquals(List.of(List.of(DELETE, link), Arrays.asList(INSERT, expectedName, link, 1, "dummy text", null, null),
            Arrays.asList(INSERT, expectedName, link, 2, "7", 7, null), Arrays.asList(INSERT, expectedName, link, 3, null, null, true),
            Arrays.asList(INSERT, expectedName, link, 4, null, null, false)), sqlCalls);
    }
    @AfterEach
    void release() throws Exception {
        try {
            if (expectedRows != null) assertEquals(sorted(expectedRows), sorted(reloadRows()), "All metadata fields and unrelated rows after commit/reload");
            if (expectedFiles != null) assertEquals(expectedFiles, fileSnapshot(), "All scratch file bytes");
        } finally {
            try { closeStore(); }
            finally { for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close(); }
        }
    }

    static Stream<Arguments> deniedCases() {
        return Arrays.stream(Entry.values()).flatMap(entry -> Stream.of("/files/b", "/files/b/", "/files/b//")
            .flatMap(dir -> Stream.of("New Name.txt", "old.txt", "").flatMap(name -> Stream.of("yes", "no").map(prop -> Arguments.of(entry, dir, name, prop)))));
    }
    @ParameterizedTest @MethodSource("deniedCases")
    void forbiddenFolderStopsBeforeAnyMutation(Entry entry, String dir, String name, String prop) throws Exception {
        form.setDir(dir); form.setFile(name); request.setParameter("prop", prop); request.setParameter("zmenNazov", "1"); denied(entry);
    }
    static Stream<Arguments> permittedCases() {
        return Arrays.stream(Entry.values()).flatMap(entry -> Stream.of("/files/a", "/files/a/", "/files/a//")
            .flatMap(dir -> Stream.of("rename", "same", "metadata").map(mode -> Arguments.of(entry, dir, mode))));
    }
    @ParameterizedTest @MethodSource("permittedCases")
    void allowedFolderRetainsExactWorkflow(Entry entry, String dir, String mode) throws Exception {
        boolean rename = mode.equals("rename");
        String name = mode.equals("same") ? "Same Name.TXT" : "New Name.txt";
        String original = mode.equals("same") ? name : "old.txt";
        form.setDir(dir); form.setFile(name); form.setOrigFile(original);
        if (mode.equals("metadata")) request.removeParameter("prop");
        var before = snapshot(form);
        String resultName = mode.equals("same") ? name : "new-name.txt";
        permit(dir, original, resultName, rename);
        assertEquals("redirect:/admin/fbrowser/fileprop/?dir=" + Tools.URLEncode(dir) + "&file=" + Tools.URLEncode(resultName)
            + (mode.equals("metadata") ? "" : "&prop=yes") + (rename ? "&refresh=yes" : "") + "&saved=true", save(entry));
        before.put("file", resultName); assertEquals(before, snapshot(form)); assertSql();
        if (rename) assertEquals(List.of("path", "rename", "audit", "doc-instance", "doc:getDocIdFromURLImpl", "doc:getDocIdFromURLImpl"), effects.subList(0, 6));
        else assertEquals("connection", effects.get(0));
    }
    static Stream<Arguments> policies() {
        return Stream.of(
            Arguments.of("/files/a/", "/files/a", false, false, "", true),
            Arguments.of("/files/a", "/files/a", false, false, "", false),
            Arguments.of("/files/a/", "/files/a/child", false, false, "", false),
            Arguments.of("/files/a/+", "/files/a/child", false, false, "", true),
            Arguments.of("/files/a*", "/files/a/child", false, false, "", true),
            Arguments.of("/files/a/*", "/files/ab", false, false, "", false),
            Arguments.of("*", "/files/b", true, false, "", true),
            Arguments.of("", "/files/b", false, false, "", true),
            Arguments.of(null, "/files/b", true, false, "", false),
            Arguments.of("", "/files/b", false, true, "/files/a/", false),
            Arguments.of(null, "/files/a", true, true, "/files/a/", true),
            Arguments.of("/files/a/\n/files/b/", "/files/b", true, false, "", true),
            Arguments.of("/files/A/", "/files/a", false, false, "", false),
            Arguments.of("/files/a/", null, false, false, "", true),
            Arguments.of("*", null, true, false, "", false),
            Arguments.of("/files/a/", "", false, false, "", false),
            Arguments.of("*", "", true, false, "", true),
            Arguments.of("*", "/files/../b", false, false, "", false),
            Arguments.of("*", "/files/a%", false, false, "", false));
    }
    @ParameterizedTest @MethodSource("policies")
    void usesExistingFolderPolicy(String rights, String dir, boolean disable, boolean only, String defaults, boolean permitted) throws Exception {
        actor.setWritableFolders(rights); defaultDisableUpload = disable; showOnlyWritable = only; defaultFolders = defaults;
        form.setDir(dir); form.setFile("old.txt");
        assertEquals(permitted, actor.isFolderWritable(dir));
        if (!permitted) denied(Entry.CONTROLLER);
        else { permit(dir, "old.txt", "old.txt", false); assertTrue(save(Entry.CONTROLLER).endsWith("&saved=true")); assertSql(); }
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void rechecksCurrentRightsAfterEdit(Entry entry) throws Exception {
        allowGet = true; form.setDir("/files/a"); request.setParameter("file", "old.txt");
        assertEquals("/admin/fbrowser_prop", new FbrowserController().executeEdit("/files/a", new ExtendedModelMap(), request, new MockHttpServletResponse()));
        actor.setWritableFolders("/files/b/"); denied(entry);
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void missingAndNonAdminIdentityKeepLoginRefusal(Entry entry) throws Exception {
        actor.setAdmin(false); var before = snapshot(form);
        assertEquals("redirect:/admin/logon/", save(entry)); actor = null; request.getSession().removeAttribute(Constants.USER_KEY);
        assertEquals("redirect:/admin/logon/", save(entry));
        assertEquals(before, snapshot(form)); assertTrue(effects.isEmpty());
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void nullNewNameInForbiddenFolderIsRefusedBeforeComparison(Entry entry) throws Exception {
        form.setFile(null); denied(entry);
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void missingOriginalAndEmptyNameKeepNewFileFallback(Entry entry) throws Exception {
        form.setDir("/files/a"); form.setOrigFile(null); form.setFile(null);
        permit("/files/a", null, "new.html", false);
        assertTrue(save(entry).endsWith("&prop=yes&refresh=yes&saved=true")); assertEquals("new.html", form.getFile()); assertSql();
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void permittedNullNameWithOriginalKeepsExistingFailure(Entry entry) {
        form.setDir("/files/a"); form.setFile(null);
        assertThrows(NullPointerException.class, () -> save(entry)); assertTrue(effects.isEmpty());
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void renameKeepsIndexAndReferenceHookInputs(Entry entry) throws Exception {
        form.setDir("/files/a/"); indexPresent = true; updateReferences = true; request.setParameter("zmenNazov", "1");
        permit("/files/a/", "old.txt", "new-name.txt", true); save(entry); assertSql();
        assertEquals(List.of("path", "rename", "audit", "doc-instance", "doc:getDocIdFromURLImpl", "path",
            "editor:getEditorForm", "editor:saveEditorForm", "editor:cleanSessionData", "reference:getFileUsage", "doc:replaceTextAll"), effects.subList(0, 11));
        assertEquals(List.of(), request.getAttribute("replacedPages"));
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void missingRequestKeepsLoginRefusal(Entry entry) throws Exception {
        var before = snapshot(form); request = null;
        assertEquals("redirect:/admin/logon/", save(entry));
        assertEquals(before, snapshot(form)); assertTrue(effects.isEmpty());
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void missingFormRetainsExistingDirectCallFailure(Entry entry) {
        form = null;
        assertThrows(NullPointerException.class, () -> save(entry)); assertTrue(effects.isEmpty());
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void emptyOriginalAndNameKeepNewFileFallback(Entry entry) throws Exception {
        form.setDir("/files/a"); form.setOrigFile(""); form.setFile("");
        permit("/files/a", "", "new.html", false);
        assertTrue(save(entry).endsWith("&prop=yes&refresh=yes&saved=true")); assertEquals("new.html", form.getFile()); assertSql();
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void newlyGrantedRightsAreUsedOnTheNextSave(Entry entry) throws Exception {
        denied(entry); actor.setWritableFolders("/files/a/\n/files/b/");
        form.setFile("old.txt"); permit("/files/b", "old.txt", "old.txt", false);
        assertTrue(save(entry).endsWith("&saved=true")); assertSql();
    }
    @Test
    void mvcPermittedRenameUsesOriginalWorkflow() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new FbrowserController()).build();
        permit("/files/a", "old.txt", "new-name.txt", true);
        var builder = post("/admin/fbrowser/fileprop/").sessionAttr(Constants.USER_KEY, actor).param("dir", "/files/a").param("origFile", "old.txt").param("file", "New Name.txt");
        request.getParameterMap().forEach(builder::param);
        var result = mvc.perform(builder.with(boundRequest -> { request = boundRequest; return boundRequest; })).andReturn();
        assertEquals(302, result.getResponse().getStatus());
        assertEquals("/admin/fbrowser/fileprop/?dir=%2Ffiles%2Fa&file=new-name.txt&prop=yes&refresh=yes&saved=true", result.getResponse().getRedirectedUrl());
        assertSql();
    }
    @Test
    void getRefusesSameFolderWithoutEnrichment() {
        assertEquals("redirect:/403", new FbrowserController().executeEdit("/files/b", new ExtendedModelMap(), request, new MockHttpServletResponse()));
        assertTrue(effects.isEmpty());
    }
    @Test
    void mvcBindingDispatchesToRealControllerAndService() throws Exception {
        // Standalone MVC with an injected identity; no login, method-security proxy or CSRF claim.
        FbrowserController controller = spy(new FbrowserController());
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        var result = mvc.perform(post("/admin/fbrowser/fileprop/").sessionAttr(Constants.USER_KEY, actor).param("dir", "/files/b")
            .param("origFile", "old.txt").param("file", "New Name.txt").param("prop", "yes").param("atr_1", "forbidden"))
            .andReturn();
        assertEquals("/403", result.getResponse().getRedirectedUrl());
        ArgumentCaptor<EditForm> formArgument = ArgumentCaptor.forClass(EditForm.class);
        verify(controller).executeSave(formArgument.capture(), any(), any());
        EditForm bound = formArgument.getValue();
        assertEquals("New Name.txt", bound.getFile()); assertEquals("old.txt", bound.getOrigFile()); assertEquals("/files/b", bound.getDir());
        assertTrue(effects.isEmpty());
    }
}
