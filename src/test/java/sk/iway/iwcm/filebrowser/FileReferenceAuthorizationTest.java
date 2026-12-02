package sk.iway.iwcm.filebrowser;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.file.*;
import java.sql.*;
import java.util.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mock.web.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.*;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.gallery.GalleryDB;
import sk.iway.iwcm.i18n.*;
import sk.iway.iwcm.io.*;
import sk.iway.iwcm.search.SearchService;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.elfinder.*;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Real rename, reference enumeration, disk IO and editor predicates; explicit dummy SQL boundaries. */
class FileReferenceAuthorizationTest {
    enum Entry { SERVICE, CONTROLLER, ELFINDER }
    private static final String OLD = "/files/a/old.txt", NEW = "/files/a/new.txt";
    private static final String SELECT = "SELECT doc_id FROM documents WHERE data LIKE ?";
    private static final String UPDATE = "UPDATE documents SET data=?, data_asc=?, sync_status=1 WHERE doc_id=?";
    @TempDir Path scratch;
    private Path fs;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final Map<Integer, Map<String, Object>> rows = new TreeMap<>();
    private Map<Integer, Map<String, Object>> expectedRows;
    private Map<String, String> expectedFs;
    private final Set<String> allowedFiles = new TreeSet<>(), fileWrites = new TreeSet<>();
    private final Set<Integer> allowedPages = new TreeSet<>(), pageWrites = new TreeSet<>();
    private final Set<Integer> inaccessible = new HashSet<>();
    private final List<Integer> selectedIds = new ArrayList<>();
    private final List<MultigroupMapping> mappings = new ArrayList<>();
    private final List<String> effects = new ArrayList<>();
    private Identity actor;
    private MockHttpServletRequest request;
    private DocDB docs;
    private boolean renameResult = true, referenceSql, failUpdate, zeroUpdate, missingSource, checkAccess = true;
    private int failOnPage;
    private String activeFile;

    private static AssertionError forbidden(Object call) { return new AssertionError("Unexpected bootstrap or hook: " + call); }
    private <T extends AutoCloseable> T keep(T value) { isolation.add(value); return value; }

    @BeforeEach
    void setup() throws Exception {
        // First WebJET operation, before any factory, cache, container or default-pool bootstrap.
        keep(mockStatic(DBPool.class, call -> {
            assertEquals("getConnection", call.getMethod().getName());
            assertEquals(1, call.getArguments().length);
            if (call.getMethod().getParameterTypes()[0] == jakarta.servlet.http.HttpServletRequest.class) {
                assertSame(request, call.getArgument(0));
                return attributeConnection();
            }
            assertEquals(String.class, call.getMethod().getParameterTypes()[0]);
            assertNull(call.getArgument(0));
            assertTrue(referenceSql, "No default pool: only the explicit reference SQL double is allowed");
            return documentConnection();
        }));
        fs = Files.createDirectory(scratch.resolve("fs"));
        keep(mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getArray" -> "FileBrowserTools.forbiddenSymbols".equals(call.getArgument(0))
                ? new String[] {"@", "#", "+", "{", "}", "="} : new String[0];
            case "getInstallName" -> "f022-dummy";
            case "getBoolean" -> Set.of("defaultDisableUpload", "adminCheckUserGroups").contains(call.getArgument(0)) &&
                (!call.getArgument(0).equals("adminCheckUserGroups") || checkAccess);
            case "getInt" -> 0;
            case "getString" -> switch ((String) call.getArgument(0)) {
                case "webpagesFunctionsPerms" -> "admin|editableGroupsNotEmpty";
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
        keep(mockStatic(UsersDB.class, call -> {
            if (Set.of("getCurrentUser", "isFolderWritable", "checkUserPerms").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        Modules modules = mock(Modules.class, call -> {
            assertTrue(Set.of("isAvailable", "isAllowedForDomain").contains(call.getMethod().getName())); return true;
        });
        keep(mockStatic(Modules.class, call -> { assertEquals("getInstance", call.getMethod().getName()); return modules; }));
        GroupsDB groups = mock(GroupsDB.class, call -> {
            if (call.getMethod().getName().equals("getParents")) return "";
            throw forbidden(call.getMethod());
        });
        keep(mockStatic(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> groups;
            case "isGroupEditable" -> call.callRealMethod();
            default -> throw forbidden(call.getMethod());
        }));
        // The old implementation constructs selected-page records itself. Keep those as dummy doubles too.
        keep(mockConstruction(DocDetails.class, (doc, context) -> {
            Map<String, Object> state = new HashMap<>();
            doAnswer(call -> { state.put("id", call.getArgument(0)); return null; }).when(doc).setDocId(anyInt());
            doAnswer(call -> { state.put("title", call.getArgument(0)); return null; }).when(doc).setTitle(anyString());
            doAnswer(call -> { state.put("data", call.getArgument(0)); return null; }).when(doc).setData(anyString());
            when(doc.getDocId()).thenAnswer(call -> state.get("id"));
            when(doc.getTitle()).thenAnswer(call -> state.get("title"));
            when(doc.getData()).thenAnswer(call -> state.get("data"));
        }));
        docs = mock(DocDB.class, call -> switch (call.getMethod().getName()) {
            case "getDocIdFromURLImpl" -> -1; // The independent index double is absent.
            case "getDoc" -> {
                assertEquals(3, call.getArguments().length);
                assertEquals(-1, (int) call.getArgument(1)); assertEquals(false, call.getArgument(2));
                yield page((Integer) call.getArgument(0));
            }
            case "getBasicDocDetails" -> page((Integer) call.getArgument(0));
            case "replaceTextAll" -> {
                assertEquals(OLD, call.getArgument(0)); assertEquals(NEW, call.getArgument(1));
                if (call.getArguments().length == 3 && call.getArgument(2) != null) assertSame(actor, call.getArgument(2));
                effects.add("replace-pages"); referenceSql = true;
                try { yield call.callRealMethod(); } finally { referenceSql = false; }
            }
            default -> throw forbidden(call.getMethod());
        });
        keep(mockStatic(DocDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> docs;
            case "canAccess" -> !inaccessible.contains(((DocDetails) call.getArgument(0)).getDocId());
            default -> throw forbidden(call.getMethod());
        }));
        keep(mockStatic(MultigroupMappingDB.class, call -> {
            assertEquals("getSlaveMappings", call.getMethod().getName()); return mappings;
        }));
        keep(mockStatic(EditorService.class, call -> {
            if (call.getMethod().getName().equals("hasPagePermission")) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(EditorDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(TemplatesDB.class, call -> { throw forbidden(call.getMethod()); }));
        Prop prop = mock(Prop.class);
        when(prop.getText("components.file_archiv.rename_error")).thenReturn("Rename failed");
        keep(mockStatic(Prop.class, call -> {
            assertEquals("getInstance", call.getMethod().getName());
            assertSame(request, call.getArgument(0));
            return prop;
        }));
        keep(mockStatic(PropDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(ConfDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(Cache.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(FileIndexer.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(FileIndexerTools.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(WebjetEventPublisher.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(SendMail.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(GalleryDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(PkeyGenerator.class, call -> { throw forbidden(call.getMethod()); }));
        keep(mockStatic(Adminlog.class, call -> {
            assertEquals("add", call.getMethod().getName());
            assertArrayEquals(new Object[]{Adminlog.TYPE_FILE_EDIT, "Rename file: oldUrl=" + OLD + " newUrl=" + NEW, -1, -1}, call.getArguments());
            effects.add("rename-audit"); return null;
        }));
        keep(mockStatic(sk.iway.iwcm.Logger.class, call -> {
            if (Set.of("debug", "println").contains(call.getMethod().getName())) return null;
            if (call.getMethod().getName().equals("error")) {
                if (missingSource) { assertEquals(Tools.class, call.getArgument(0)); assertTrue(((String) call.getArgument(1)).contains("neexistuje")); return null; }
                if (failUpdate || failOnPage > 0) { assertInstanceOf(SQLException.class, call.getArgument(call.getArguments().length - 1)); return null; }
            }
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(PathFilter.class, call -> {
            if (call.getMethod().getName().equals("getCustomPath")) return "";
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(DB.class, call -> {
            // Legacy baseline only: dummy strings, without the unrelated HTML/crypto pipeline.
            if (call.getMethod().getName().equals("getDbString")) return ((ResultSet) call.getArgument(0)).getString((String) call.getArgument(1));
            if (Set.of("internationalToEnglish", "prepareString", "setClob").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(DocTools.class, call -> {
            if (Set.of("removeChars", "removeCharsImpl", "removeCharsDir", "removeCharsDirImpl").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(Tools.class, call -> {
            String name = call.getMethod().getName();
            if (name.equals("getRealPath")) {
                String path = call.getArgument(0); assertTrue(path.startsWith("/")); return fs + path;
            }
            if (name.equals("renameFile")) {
                assertArrayEquals(new Object[]{fs + OLD, fs + NEW}, call.getArguments());
                effects.add("rename"); return renameResult && (boolean) call.callRealMethod();
            }
            if (Set.of("isEmpty", "isNotEmpty", "replace", "removeNbsp", "getIntValue", "getTokens", "getTokensInt", "URLEncode", "sessionGetAttribute").contains(name)) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(FileTools.class, call -> {
            String name = call.getMethod().getName();
            if (name.equals("saveFileContent")) {
                String path = call.getArgument(0);
                assertTrue(allowedFiles.contains(path), "Unauthorized file write entry: " + path);
                assertEquals(Files.readString(fs.resolve(path.substring(1))).replace(OLD, NEW), call.getArgument(1));
                activeFile = path;
                try {
                    Object result = call.callRealMethod();
                    if (call.getArguments().length == 2) { assertEquals(true, result); fileWrites.add(path); }
                    return result;
                } finally { if (call.getArguments().length == 2) activeFile = null; }
            }
            if (name.equals("getFileUsage")) {
                assertArrayEquals(new Object[]{OLD, actor}, call.getArguments()); effects.add("usage");
            }
            if (Set.of("getFileUsage", "dirRekurzia", "readFileContent", "symlinkReplaceToRootPath").contains(name)) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(SearchService.class, call -> {
            assertEquals("searchTextAll", call.getMethod().getName());
            assertArrayEquals(new Object[]{OLD, "docs", -1, actor}, call.getArguments()); return List.of();
        }));
        keep(mockStatic(IwcmFsDB.class, call -> switch (call.getMethod().getName()) {
            case "getVirtualPath" -> {
                String path = call.getArgument(0); assertTrue(path.startsWith(fs.toString())); yield path.substring(fs.toString().length());
            }
            case "useDBStorage", "useVersioning" -> false;
            case "saveFileHistory" -> {
                assertNotNull(activeFile); assertTrue(allowedFiles.contains(activeFile), "Unauthorized history entry"); yield false;
            }
            default -> throw forbidden(call.getMethod());
        }));
        keep(mockStatic(JarPackaging.class, call -> {
            assertEquals("isJarPackaging", call.getMethod().getName()); return false;
        }));
        actor = new Identity(); actor.setUserId(22); actor.setAdmin(true); actor.setValid(true);
        actor.setDisabledItemsTable(new HashMap<>()); actor.setWritableFolders("/files/a/\n/templates/a/"); actor.setEditableGroups("10");
        newRequest();
        for (String dir : List.of("files/a/child", "files/b", "files/ab", "images", "templates/a", "templates/b", "components/f022-dummy", "unrelated/empty")) Files.createDirectories(fs.resolve(dir));
        Files.writeString(fs.resolve("files/a/old.txt"), "source bytes\u0000");
        for (String path : List.of("/files/a/ref.html", "/files/a/child/ref.html", "/files/b/ref.html", "/files/ab/ref.html", "/templates/a/ref.html", "/templates/b/ref.html")) Files.writeString(fs.resolve(path.substring(1)), "before " + OLD + " after\n");
        Files.write(fs.resolve("unrelated/sentinel.bin"), new byte[]{0, -1, 8, 0, 42});
        addPage(1, 10, OLD); addPage(2, 20, OLD); addPage(3, 30, "unrelated \u0000 data");
        selectedIds.addAll(List.of(1, 2)); resetExpected();
    }

    private void newRequest() {
        request = new MockHttpServletRequest(); request.getSession().setAttribute(Constants.USER_KEY, actor);
        request.setParameter("prop", "yes"); request.setParameter("zmenNazov", "1");
    }
    private void addPage(int id, int group, String data) {
        Map<String, Object> row = new TreeMap<>();
        row.put("doc_id", id); row.put("group_id", group); row.put("title", "dummy-" + id); row.put("data", data);
        row.put("data_asc", "original asc " + id); row.put("sync_status", 7); row.put("domain_name", id == 1 ? "a.invalid" : "b.invalid"); row.put("unrelated_column", "all bytes \u0000 \u20ac " + id);
        rows.put(id, row);
    }
    private DocDetails page(int id) {
        var row = rows.get(id); if (row == null) return null;
        String[] data = {(String) row.get("data")};
        return mock(DocDetails.class, call -> switch (call.getMethod().getName()) {
            case "getDocId" -> id;
            case "getGroupId" -> row.get("group_id");
            case "getTitle" -> row.get("title");
            case "getData" -> data[0];
            case "setData" -> { data[0] = call.getArgument(0); yield null; }
            default -> throw forbidden(call.getMethod());
        });
    }
    private Connection attributeConnection() {
        return mock(Connection.class, call -> {
            if (call.getMethod().getName().equals("close")) return null;
            assertEquals("prepareStatement", call.getMethod().getName());
            assertEquals("DELETE FROM file_atr WHERE link=?", call.getArgument(0));
            return mock(PreparedStatement.class, ps -> {
                if (ps.getMethod().getName().equals("close")) return null;
                if (ps.getMethod().getName().equals("setString")) { assertEquals(1, (int) ps.getArgument(0)); assertEquals(NEW, ps.getArgument(1)); return null; }
                assertEquals("execute", ps.getMethod().getName()); effects.add("metadata"); return false;
            });
        });
    }
    private Connection documentConnection() {
        return mock(Connection.class, call -> {
            if (call.getMethod().getName().equals("close")) return null;
            assertEquals("prepareStatement", call.getMethod().getName());
            String sql = call.getArgument(0); assertTrue(sql.equals(SELECT) || sql.equals(UPDATE) || sql.equals("SELECT * FROM documents WHERE data LIKE ?"));
            Map<Integer, Object> params = new TreeMap<>();
            return mock(PreparedStatement.class, ps -> {
                String name = ps.getMethod().getName();
                if (name.startsWith("set")) { params.put(ps.getArgument(0), ps.getArgument(1)); return null; }
                if (name.equals("close")) return null;
                if (name.equals("executeQuery")) {
                    assertEquals(Map.of(1, "%" + OLD + "%"), params);
                    int[] position = {-1};
                    return mock(ResultSet.class, rs -> {
                        String op = rs.getMethod().getName();
                        if (op.equals("close")) return null;
                        if (op.equals("next")) return ++position[0] < selectedIds.size();
                        int id = selectedIds.get(position[0]);
                        if (op.equals("getInt")) { assertEquals("doc_id", rs.getArgument(0)); return id; }
                        if (op.equals("getString")) return rows.get(id).get((String) rs.getArgument(0));
                        throw forbidden(rs.getMethod());
                    });
                }
                assertEquals("executeUpdate", name); assertEquals(UPDATE, sql);
                int id = (Integer) params.get(3);
                assertTrue(allowedPages.contains(id), "Unauthorized document write entry: " + id);
                var row = rows.get(id); String changed = ((String) row.get("data")).replace(OLD, NEW);
                assertEquals(changed, params.get(1)); assertEquals(DB.internationalToEnglish(changed).toLowerCase(), params.get(2));
                if (failUpdate || id == failOnPage) throw new SQLException("dummy failed update");
                if (zeroUpdate) return 0;
                row.put("data", params.get(1)); row.put("data_asc", params.get(2)); row.put("sync_status", 1); pageWrites.add(id); return 1;
            });
        });
    }
    private Map<String, String> snapshot() throws Exception {
        Map<String, String> result = new TreeMap<>();
        try (var paths = Files.walk(fs)) {
            for (Path path : paths.toList()) {
                assertFalse(Files.isSymbolicLink(path));
                result.put(fs.relativize(path).toString(), Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) ? "directory" : "file:" + Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
            }
        }
        return result;
    }
    private void resetExpected() throws Exception {
        expectedFs = snapshot(); expectedRows = new TreeMap<>(); rows.forEach((id, row) -> expectedRows.put(id, new TreeMap<>(row)));
    }
    private void expectRename() { expectedFs.put("files/a/new.txt", expectedFs.remove("files/a/old.txt")); }
    private void expectReferences(Set<String> files, Set<Integer> pages) throws Exception {
        allowedFiles.addAll(files); allowedPages.addAll(pages);
        for (String path : files) expectedFs.put(path.substring(1), "file:" + Base64.getEncoder().encodeToString(Files.readString(fs.resolve(path.substring(1))).replace(OLD, NEW).getBytes(Constants.FILE_ENCODING)));
        if (!failUpdate && !zeroUpdate) for (int id : pages) {
            if (id == failOnPage) continue;
            var row = expectedRows.get(id); String changed = ((String) row.get("data")).replace(OLD, NEW);
            row.put("data", changed); row.put("data_asc", DB.internationalToEnglish(changed).toLowerCase()); row.put("sync_status", 1);
        }
    }
    private void save(Entry entry) {
        if (entry == Entry.ELFINDER) {
            FilePropertiesDTO dto = new FilePropertiesDTO(); dto.setDirPath("/files/a"); dto.setOriginalFileName("old.txt"); dto.setFileName("new.txt");
            if (!renameResult || missingSource) {
                var error = assertThrows(IllegalStateException.class, () -> FilePropertiesService.saveFile(dto, request, actor));
                assertEquals("Rename failed", error.getMessage());
                return;
            }
            assertSame(dto, FilePropertiesService.saveFile(dto, request, UsersDB.getCurrentUser(request))); assertEquals("new.txt", dto.getFileName());
        } else {
            EditForm form = new EditForm(); form.setDir("/files/a"); form.setOrigFile("old.txt"); form.setFile("new.txt");
            String result = entry == Entry.SERVICE ? FileBrowserService.saveFile(form, request) : new FbrowserController().executeSave(form, request, new MockHttpServletResponse());
            if (!renameResult || missingSource) assertEquals("redirect:/403", result);
            else assertEquals("redirect:/admin/fbrowser/fileprop/?dir=%2Ffiles%2Fa&file=new.txt&prop=yes&refresh=yes&saved=true", result);
        }
    }
    @SuppressWarnings("unchecked")
    private void assertReplaced(Integer... ids) {
        List<DocDetails> actual = (List<DocDetails>) request.getAttribute("replacedPages");
        assertNotNull(actual); assertEquals(Arrays.asList(ids), actual.stream().map(DocDetails::getDocId).toList());
        for (DocDetails doc : actual) { assertEquals("dummy-" + doc.getDocId(), doc.getTitle()); assertEquals(expectedRows.get(doc.getDocId()).get("data"), doc.getData()); }
    }
    @AfterEach
    void cleanup() throws Exception {
        try {
            if (expectedFs != null) assertEquals(expectedFs, snapshot(), "Existence, type and every byte of the entire fixture tree");
            if (expectedRows != null) assertEquals(expectedRows, rows, "Every column of every dummy row, including unrelated sentinels");
        } finally { for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close(); }
    }

    @ParameterizedTest @EnumSource(Entry.class)
    void changesOnlyAuthorizedReferences(Entry entry) throws Exception {
        expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of(1));
        save(entry); assertReplaced(1); assertEquals(allowedFiles, fileWrites); assertEquals(allowedPages, pageWrites);
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void foreignFileNeverEntersWrite(Entry entry) throws Exception {
        actor.setWritableFolders("/files/a/");
        for (String path : List.of("files/a/ref.html", "templates/a/ref.html")) Files.writeString(fs.resolve(path), "no match");
        selectedIds.clear(); resetExpected(); expectRename(); save(entry); assertReplaced(); assertTrue(fileWrites.isEmpty()); assertTrue(pageWrites.isEmpty());
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void foreignDocumentNeverEntersWrite(Entry entry) throws Exception {
        try (var paths = Files.walk(fs)) { for (Path path : paths.filter(Files::isRegularFile).toList()) if (path.endsWith("ref.html")) Files.writeString(path, "no match"); }
        selectedIds.clear(); selectedIds.add(2); resetExpected(); expectRename(); save(entry); assertReplaced(); assertTrue(fileWrites.isEmpty()); assertTrue(pageWrites.isEmpty());
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void failedRenameSkipsAllReferenceWork(Entry entry) {
        renameResult = false; save(entry); assertNull(request.getAttribute("replacedPages")); assertFalse(effects.contains("usage")); assertFalse(effects.contains("replace-pages"));
        verifyNoInteractions(docs);
        assertEquals(List.of("rename"), effects);
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void realMissingSourceRenameSkipsAllReferenceWork(Entry entry) throws Exception {
        Files.delete(fs.resolve("files/a/old.txt")); missingSource = true; resetExpected();
        save(entry); assertNull(request.getAttribute("replacedPages")); assertFalse(effects.contains("usage")); assertFalse(effects.contains("replace-pages"));
        verifyNoInteractions(docs);
        assertEquals(List.of("rename"), effects);
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void disabledReplacementPreservesAllReferences(Entry entry) {
        request.removeParameter("zmenNazov"); expectRename(); save(entry); assertNull(request.getAttribute("replacedPages")); assertFalse(effects.contains("usage")); assertFalse(effects.contains("replace-pages"));
    }
    @Test
    void elfinderSavesAttributesWhenNameIsUnchanged() throws Exception {
        Files.move(fs.resolve("files/a/old.txt"), fs.resolve("files/a/new.txt"));
        resetExpected();
        FilePropertiesDTO dto = new FilePropertiesDTO();
        dto.setDirPath("/files/a");
        dto.setOriginalFileName("new.txt");
        dto.setFileName("new.txt");
        assertSame(dto, FilePropertiesService.saveFile(dto, request, actor));
        assertEquals(List.of("metadata"), effects);
        verifyNoInteractions(docs);
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void emptyMatchesReturnEmptyReplacedPages(Entry entry) throws Exception {
        try (var paths = Files.walk(fs)) { for (Path p : paths.filter(Files::isRegularFile).toList()) if (p.endsWith("ref.html")) Files.writeString(p, "no match"); }
        selectedIds.clear(); resetExpected(); expectRename(); save(entry); assertReplaced(); assertTrue(fileWrites.isEmpty()); assertTrue(pageWrites.isEmpty());
    }
    @ParameterizedTest @EnumSource(Entry.class)
    void globalAdministratorRetainsAllTargets(Entry entry) throws Exception {
        actor.setWritableFolders("*"); actor.setEditableGroups("");
        expectRename(); expectReferences(Set.of("/files/a/ref.html", "/files/a/child/ref.html", "/files/b/ref.html", "/files/ab/ref.html", "/templates/a/ref.html", "/templates/b/ref.html"), Set.of(1, 2));
        save(entry); assertReplaced(1, 2); assertEquals(allowedFiles, fileWrites); assertEquals(allowedPages, pageWrites);
    }
    @Test
    void rightsAreRecheckedOnTheNextRequest() throws Exception {
        expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of(1)); save(Entry.CONTROLLER); assertReplaced(1);
        Files.move(fs.resolve("files/a/new.txt"), fs.resolve("files/a/old.txt"));
        Files.writeString(fs.resolve("files/a/ref.html"), "before " + OLD + " after\n");
        Files.writeString(fs.resolve("templates/a/ref.html"), "before " + OLD + " after\n");
        rows.get(1).put("data", OLD);
        actor.setWritableFolders("/files/a/"); actor.setEditableGroups("30"); newRequest();
        allowedFiles.clear(); allowedPages.clear(); fileWrites.clear(); pageWrites.clear(); resetExpected(); expectRename(); expectReferences(Set.of("/files/a/ref.html"), Set.of());
        save(Entry.CONTROLLER); assertReplaced(); assertEquals(Set.of("/files/a/ref.html"), fileWrites); assertTrue(pageWrites.isEmpty());
    }
    @Test
    void newlyGrantedRightsApplyOnTheNextRequest() throws Exception {
        actor.setWritableFolders("/files/a/"); actor.setEditableGroups("30");
        expectRename(); expectReferences(Set.of("/files/a/ref.html"), Set.of()); save(Entry.CONTROLLER); assertReplaced();
        Files.move(fs.resolve("files/a/new.txt"), fs.resolve("files/a/old.txt"));
        actor.setWritableFolders("/files/a/\n/templates/a/"); actor.setEditableGroups("10"); newRequest();
        allowedFiles.clear(); allowedPages.clear(); fileWrites.clear(); pageWrites.clear(); resetExpected(); expectRename();
        expectReferences(Set.of("/templates/a/ref.html"), Set.of(1)); save(Entry.CONTROLLER); assertReplaced(1);
        assertEquals(Set.of("/templates/a/ref.html"), fileWrites); assertEquals(Set.of(1), pageWrites);
    }
    @Test
    void storedFolderIsReloadedAfterAMove() throws Exception {
        rows.get(1).put("group_id", 20); resetExpected();
        expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of()); save(Entry.CONTROLLER); assertReplaced();
    }
    @Test
    void explicitPageExceptionRemainsEditable() throws Exception {
        actor.setEditablePages("2"); expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of(1, 2)); save(Entry.SERVICE); assertReplaced(1, 2);
    }
    @Test
    void multigroupPermissionUsesStoredSlaveGroup() throws Exception {
        MultigroupMapping mapping = mock(MultigroupMapping.class); when(mapping.getDocId()).thenReturn(1); mappings.add(mapping);
        expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of(1, 2)); save(Entry.SERVICE); assertReplaced(1, 2);
    }
    @Test
    void pageSaveDenialPreventsDocumentWrites() throws Exception {
        actor.getDisabledItemsTable().put("pageSave", "pageSave");
        expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of()); save(Entry.SERVICE); assertReplaced();
    }
    @Test
    void accessGroupDenialOverridesAnEditableFolder() throws Exception {
        inaccessible.add(1); expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of()); save(Entry.SERVICE); assertReplaced();
    }
    @Test
    void sharedGlobalGroupScopePreservesTheExistingException() throws Exception {
        actor.setEditableGroups(""); checkAccess = false; inaccessible.add(1);
        expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of(1, 2)); save(Entry.SERVICE); assertReplaced(1, 2);
    }
    @Test
    void aMissingStoredDocumentAndStaleMatchAreSkipped() throws Exception {
        rows.remove(2); rows.get(1).put("data", "changed since selection"); resetExpected();
        expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of()); save(Entry.SERVICE); assertReplaced();
    }
    @Test
    void failedUpdateIsNotReportedAsReplaced() throws Exception {
        failUpdate = true; expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of(1)); save(Entry.SERVICE); assertReplaced(); assertTrue(pageWrites.isEmpty());
    }
    @Test
    void aLaterFailureReportsOnlyEarlierSuccessfulWrites() throws Exception {
        actor.setEditableGroups(""); failOnPage = 2;
        expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of(1, 2)); save(Entry.SERVICE); assertReplaced(1); assertEquals(Set.of(1), pageWrites);
    }
    @Test
    void zeroAffectedRowsAreNotReportedAsReplaced() throws Exception {
        zeroUpdate = true; expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of(1)); save(Entry.SERVICE); assertReplaced(); assertTrue(pageWrites.isEmpty());
    }
    @Test
    void missingOrNonAdminActorCannotUseTheDocumentHelper() {
        assertTrue(docs.replaceTextAll(OLD, NEW, null).isEmpty()); actor.setAdmin(false); assertTrue(docs.replaceTextAll(OLD, NEW, actor).isEmpty());
    }
    @Test
    void postBindingReturnsTheExactRedirectAndOnlyAuthorizedChanges() throws Exception {
        // Servlet simulation with an injected session, not socket HTTP or a full login/security/CSRF test.
        var mvc = MockMvcBuilders.standaloneSetup(new FbrowserController()).build();
        expectRename(); expectReferences(Set.of("/files/a/ref.html", "/templates/a/ref.html"), Set.of(1));
        var response = mvc.perform(post("/admin/fbrowser/fileprop/").sessionAttr(Constants.USER_KEY, actor)
            .param("dir", "/files/a").param("origFile", "old.txt").param("file", "new.txt").param("prop", "yes").param("zmenNazov", "1")
            .with(value -> { request = value; return value; })).andReturn().getResponse();
        assertEquals(302, response.getStatus());
        assertEquals("/admin/fbrowser/fileprop/?dir=%2Ffiles%2Fa&file=new.txt&prop=yes&refresh=yes&saved=true", response.getRedirectedUrl()); assertReplaced(1);
    }
}
