package sk.iway.iwcm.components.file_archiv;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.Errors;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.admin.upload.AdminUploadServlet;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.users.UsersDB;

/** Shared history-insertion regressions with real disk files and replaceable persistence. */
abstract class FileArchiveMoveBehindContract {
    @TempDir Path root;
    protected FileArchiveRepository repository;
    protected final List<AutoCloseable> resources = new ArrayList<>();
    private Identity user;
    private Prop prop;
    private FileArchiveRestController controller;
    private MockHttpServletRequest request;
    private MockedStatic<CloudToolsForCore> domains;
    private MockedStatic<Constants> constants;
    private Map<Long, String> before;
    private Map<String, String> filesBefore;

    protected abstract void openRepository();
    protected abstract List<FileArchivatorBean> committedRows();
    protected abstract void closeRepository();

    @BeforeEach
    void setUp() throws Exception {
        constants = keep(mockStatic(Constants.class));
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("dummy");
        constants.when(() -> Constants.getBoolean("fileArchivCanEdit")).thenReturn(true);
        keep(mockStatic(InitServlet.class));
        domains = keep(mockStatic(CloudToolsForCore.class));
        domains.when(CloudToolsForCore::getDomainId).thenReturn(3);
        keep(mockStatic(DBPool.class, call -> {
            throw new AssertionError("Default DBPool access is forbidden in this fixture: " + call.getMethod().getName());
        }));
        keep(mockStatic(Tools.class, call -> {
            if (call.getMethod().getName().equals("getRealPath")) {
                String path = call.getArgument(0);
                return root.resolve(path.replaceFirst("^/", "")).toString();
            }
            if (call.getMethod().getName().equals("getSpringBean")) return null;
            return call.callRealMethod();
        }));
        keep(mockStatic(Adminlog.class));
        keep(mockStatic(FileIndexerTools.class));
        keep(mockStatic(UsersDB.class));
        var kit = keep(mockStatic(FileArchivatorKit.class, CALLS_REAL_METHODS));
        kit.when(FileArchivatorKit::deleteFileArchiveCache).thenAnswer(call -> null);
        kit.when(() -> FileArchivatorKit.existsPathInDB(anyString())).thenReturn(false);
        var fs = keep(mockStatic(IwcmFsDB.class, CALLS_REAL_METHODS));
        fs.when(() -> IwcmFsDB.saveFileHistory(any(), anyBoolean())).thenReturn(true);
        prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        when(prop.getText(anyString(), anyString())).thenAnswer(call -> call.getArgument(0));
        when(prop.getTextWithParams(anyString(), any(String[].class))).thenAnswer(call -> call.getArgument(0));
        var props = keep(mockStatic(Prop.class));
        props.when(Prop::getInstance).thenReturn(prop);
        user = mock(Identity.class);
        when(user.isEnabledItem(anyString())).thenReturn(true);
        when(user.isFolderWritable("/files/archiv/a/")).thenReturn(true);
        when(user.getUserId()).thenReturn(987);
        Files.writeString(root.resolve("upload.pdf"), "dummy historical content");
        var upload = keep(mockStatic(AdminUploadServlet.class));
        upload.when(() -> AdminUploadServlet.getTempFilePath("dummy-upload")).thenReturn(root.resolve("upload.pdf").toString());
        upload.when(() -> AdminUploadServlet.getOriginalFileName("dummy-upload")).thenReturn("inserted.pdf");
        openRepository();
        var archiveDb = keep(mockStatic(FileArchivatorDB.class));
        FileArchivatorDB db = mock(FileArchivatorDB.class);
        archiveDb.when(FileArchivatorDB::getInstance).thenReturn(db);
        when(db.getById(anyLong())).thenAnswer(call -> repository.findFirstByIdAndDomainId(call.getArgument(0), 3).orElse(null));
        request = new MockHttpServletRequest();
        controller = spy(new FileArchiveRestController(repository));
        controller.setRequest(request);
        doReturn(user).when(controller).getUser();
        doReturn(prop).when(controller).getProp();
        doAnswer(call -> repository.findFirstByIdAndDomainId(call.getArgument(0), CloudToolsForCore.getDomainId()).orElse(null))
            .when(controller).getOne(anyLong());
        before = state(committedRows());
        filesBefore = fileState();
    }

    @AfterEach
    void tearDown() throws Exception {
        try { closeRepository(); }
        finally {
            for (int i = resources.size() - 1; i >= 0; i--) resources.get(i).close();
        }
    }

    protected <T extends AutoCloseable> T keep(T resource) {
        resources.add(resource);
        return resource;
    }

    /** A different thread in the same domain is rejected before directory/file creation or any save. */
    @ParameterizedTest
    @CsvSource({"21,-1", "22,-1", "21,21", "22,21", "999,-1", "31,-1", "0,-1"})
    void rejectsUnrelatedMissingAndForeignAnchors(int anchor, long forgedReference) throws Exception {
        FileArchivatorBean input = input(11, anchor, forgedReference);
        RuntimeException failure = assertThrows(RuntimeException.class, () -> controller.editItem(input, 11));
        assertEquals(anchor == 21 || anchor == 22 ? "components.file_archiv.action_not_allowed"
            : "components.file_archiv.not_found_archiv_record", failure.getMessage());
        assertUnchanged();
    }

    /** The service reloads the edited record even when called without the editor merge. */
    @Test
    void serviceIgnoresSubmittedReference() throws Exception {
        FileArchivatorBean input = repository.findFirstByIdAndDomainId(11L, 3).orElseThrow();
        input.setReferenceId(21);
        input.setEditorFields(input(11, 22, 21).getEditorFields());
        assertEquals("components.file_archiv.action_not_allowed", new FileArchiveService(user, prop, input, repository).saveFile());
        assertUnchanged();
    }

    /** An absent selection fails validation and cannot write if the service is called afterwards. */
    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {-1, 0})
    void rejectsMissingSelection(Integer anchor) throws Exception {
        FileArchivatorBean input = input(11, 0, -1);
        input.getEditorFields().setSaveAfterId(anchor);
        Errors errors = mock(Errors.class);
        controller.validateEditor(request, editRequest(), user, errors, 11L, input);
        verify(errors).rejectValue(eq("errorField.editorFields.saveAfterSelect"), eq(""), any());
        assertEquals("components.file_archiv.not_found_archiv_record", assertThrows(RuntimeException.class,
            () -> controller.editItem(input, 11)).getMessage());
        assertUnchanged();
    }

    /** Both permitted anchors keep the main document and move only later history down by one. */
    @ParameterizedTest
    @CsvSource({"11,11,3,2", "11,12,3,3", "41,41,1,2", "41,42,1,3"})
    void insertsIntoOwnHistory(long edited, int anchor, int domain, int expectedOrder) throws Exception {
        domains.when(CloudToolsForCore::getDomainId).thenReturn(domain);
        FileArchivatorBean saved = controller.editItem(input(edited, anchor, 21), edited);
        List<FileArchivatorBean> rows = committedRows();
        assertEquals(before.size() + 1, rows.size());
        FileArchivatorBean inserted = rows.stream().filter(row -> !before.containsKey(row.getId())).findFirst().orElseThrow();
        assertEquals(edited, inserted.getReferenceId());
        assertEquals(expectedOrder, inserted.getOrderId());
        assertEquals(domain, inserted.getDomainId());
        assertEquals(inserted.getId(), saved.getId());
        for (FileArchivatorBean row : rows) {
            if (row.getId().equals(inserted.getId())) continue;
            if (row.getReferenceId() == edited && row.getOrderId() > expectedOrder) row.setOrderId(row.getOrderId() - 1);
            assertEquals(before.get(row.getId()), state(List.of(row)).get(row.getId()), "Original record " + row.getId());
        }
        assertEquals("dummy historical content", Files.readString(root.resolve("files/archiv/a/inserted.pdf")));
        Map<String, String> expectedFiles = new TreeMap<>(filesBefore);
        expectedFiles.put("files/archiv/a/inserted.pdf", "dummy historical content");
        assertEquals(expectedFiles, fileState());
    }

    /** Editor validation and the subsequent write each merge a forged reference into a server-loaded row. */
    @Test
    void validationCannotRedirectTheSubsequentSave() throws Exception {
        FileArchivatorBean input = input(11, 22, 21);
        FileArchivatorBean loaded = repository.findFirstByIdAndDomainId(11L, 3).orElseThrow();
        doReturn(loaded).when(controller).getOne(11L);
        DatatableRequest<Long, FileArchivatorBean> target = new DatatableRequest<>();
        target.setAction("edit");
        Errors errors = mock(Errors.class);
        controller.validateEditor(request, target, user, errors, 11L, input);
        assertEquals(-1L, loaded.getReferenceId(), "Validation must preserve the server-loaded thread");
        verifyNoInteractions(errors);
        assertThrows(RuntimeException.class, () -> controller.editItem(input, 11));
        assertEquals(-1L, loaded.getReferenceId(), "Write merge must preserve the server-loaded thread");
        assertUnchanged();
    }

    /** Existing edit/module/advanced permissions and the edit feature flag still gate the write. */
    @ParameterizedTest
    @ValueSource(strings = {"cmp_file_archiv", "cmp_fileArchiv_edit_del_rollback", "cmp_fileArchiv_advanced_settings", "fileArchivCanEdit"})
    void preservesWritePermissionChecks(String permission) throws Exception {
        if (permission.equals("fileArchivCanEdit")) constants.when(() -> Constants.getBoolean(permission)).thenReturn(false);
        else when(user.isEnabledItem(permission)).thenReturn(false);
        assertEquals("admin.operationPermissionDenied", assertThrows(RuntimeException.class,
            () -> controller.editItem(input(11, 11, -1), 11)).getMessage());
        assertUnchanged();
    }

    /** Validation retains the folder-write and same-extension checks before the history save. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void preservesFolderAndTypeValidation(boolean wrongType) throws Exception {
        if (wrongType) {
            // The temporary file key remains valid; only the uploaded filename changes.
            FileArchivatorBean stored = repository.findFirstByIdAndDomainId(11L, 3).orElseThrow();
            stored.setFileName("main.txt");
            FileArchivatorDB db = FileArchivatorDB.getInstance();
            when(db.getById(11L)).thenReturn(stored);
        } else when(user.isFolderWritable("/files/archiv/a/")).thenReturn(false);
        Errors errors = mock(Errors.class);
        if (wrongType) {
            controller.validateEditor(request, editRequest(), user, errors, 11L, input(11, 11, -1));
            verify(errors).rejectValue(eq("errorField.editorFields.file"), eq(""), any());
        } else assertEquals("components.elfinder.commands.upload.error", assertThrows(RuntimeException.class,
            () -> controller.validateEditor(request, editRequest(), user, errors, 11L, input(11, 11, -1))).getMessage());
        assertUnchanged();
    }

    private DatatableRequest<Long, FileArchivatorBean> editRequest() {
        DatatableRequest<Long, FileArchivatorBean> result = new DatatableRequest<>();
        result.setAction("edit");
        return result;
    }

    private void assertUnchanged() throws Exception {
        assertEquals(before, state(committedRows()));
        assertEquals(filesBefore, fileState(), "No persistent destination or changed original file");
    }

    private Map<String, String> fileState() throws Exception {
        Map<String, String> result = new TreeMap<>();
        try (var paths = Files.walk(root)) {
            for (Path path : paths.filter(Files::isRegularFile).toList())
                result.put(root.relativize(path).toString(), Files.readString(path));
        }
        return result;
    }

    private static Map<Long, String> state(List<FileArchivatorBean> rows) {
        Map<Long, String> result = new TreeMap<>();
        for (FileArchivatorBean row : rows) result.put(row.getId(), row.getReferenceId() + ":" + row.getOrderId()
            + ":" + row.getFilePath() + ":" + row.getFileName() + ":" + row.getDomainId());
        return result;
    }

    private FileArchivatorBean input(long id, int anchor, long reference) {
        FileArchivatorBean input = new FileArchivatorBean();
        input.setId(id);
        input.setReferenceId(reference);
        FileArchivatorEditorFields fields = new FileArchivatorEditorFields();
        fields.setFile("dummy-upload");
        fields.setDir("/files/archiv/a/");
        fields.setUploadType("history_version");
        fields.setSaveAfterId(anchor);
        fields.setUploadRedundantFile(true);
        input.setEditorFields(fields);
        return input;
    }

    protected List<FileArchivatorBean> fixtures() throws Exception {
        List<FileArchivatorBean> rows = new ArrayList<>();
        for (long id : new long[] {11, 12, 13, 21, 22, 31, 41, 42}) {
            FileArchivatorBean row = new FileArchivatorBean();
            row.setId(id);
            row.setReferenceId(id == 12 || id == 13 ? 11 : id == 22 ? 21 : id == 42 ? 41 : -1);
            row.setOrderId(id == 12 || id == 22 || id == 42 ? 2 : id == 13 ? 3 : -1);
            row.setDomainId(id == 31 ? 4 : id >= 41 ? 1 : 3);
            row.setFilePath(id == 21 || id == 22 ? "files/archiv/b/" : "files/archiv/a/");
            row.setFileName("main" + id + ".pdf");
            row.setVirtualFileName("Dummy " + id);
            row.setDateInsert(new Date(1700000000000L));
            row.setShowFile(false);
            Path file = root.resolve(row.getFilePath() + row.getFileName());
            Files.createDirectories(file.getParent());
            Files.writeString(file, "original " + id);
            rows.add(row);
        }
        return rows;
    }
}
