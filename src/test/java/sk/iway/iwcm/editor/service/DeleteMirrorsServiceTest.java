package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.components.structuremirroring.DocMirroringServiceV9;
import sk.iway.iwcm.components.structuremirroring.GroupMirroringServiceV9;
import sk.iway.iwcm.components.structuremirroring.MirroringService;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.editor.rest.DeleteMirrorsResult;
import tools.jackson.databind.json.JsonMapper;

/** Tests mirror warnings, access checks and the optional file preview in the delete dialog. */
class DeleteMirrorsServiceTest {
    private static final String DOMAIN = "autotest.example";
    private static final int SYNC_ID = 500;

    private final Identity user = mock(Identity.class);
    private final EditorService editor = mock(EditorService.class);
    private final DocDB documents = mock(DocDB.class);
    private final GroupsDB groups = mock(GroupsDB.class);
    private final PageMediaCleanup cleanup = mock(PageMediaCleanup.class);
    private final DeleteMirrorsService service = new DeleteMirrorsService(editor, cleanup);

    private MockedStatic<DocDB> documentAccess;
    private MockedStatic<GroupsDB> groupAccess;
    private MockedStatic<DocMirroringServiceV9> pageMirrors;
    private MockedStatic<GroupMirroringServiceV9> folderMirrors;
    private MockedStatic<MirroringService> mirroring;
    private MockedStatic<InitServlet> installation;

    @BeforeEach
    void setUp() {
        documentAccess = mockStatic(DocDB.class);
        groupAccess = mockStatic(GroupsDB.class);
        pageMirrors = mockStatic(DocMirroringServiceV9.class);
        folderMirrors = mockStatic(GroupMirroringServiceV9.class);
        mirroring = mockStatic(MirroringService.class);
        installation = mockStatic(InitServlet.class);
        documentAccess.when(DocDB::getInstance).thenReturn(documents);
        groupAccess.when(GroupsDB::getInstance).thenReturn(groups);
    }

    @AfterEach
    void tearDown() {
        installation.close();
        mirroring.close();
        folderMirrors.close();
        pageMirrors.close();
        groupAccess.close();
        documentAccess.close();
    }

    /** Returns unique additional mirrors and warns about inaccessible targets without exposing their paths. */
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void previewsAdditionalMirrors(boolean folders) {
        addItem(10, true);
        addItem(11, true);
        addItem(12, true);
        addItem(13, false);
        setMirrors(10, 11, 12, 12, 13);
        setMirrors(11, 10, 12, 13);

        DeleteMirrorsResult result = preview(folders, List.of(10, 11));

        assertEquals(List.of(folders ? 12 : pageId(12)), result.getItems().stream().map(DeleteMirrorsResult.Item::getId).toList());
        DeleteMirrorsResult.Item visible = result.getItems().get(0);
        assertEquals(folders ? "/autotest-folder-12" : "/autotest-folder-12/autotest-page-1012", visible.getFullPath());
        assertEquals(DOMAIN, visible.getDomainName());
        assertTrue(result.isHiddenMirrors());
    }

    /** Both previews must expose the history setting even when there are no additional mirrors. */
    @ParameterizedTest
    @CsvSource({"false, false", "false, true", "true, false", "true, true"})
    void reportsHistorySettingInPreview(boolean folders, boolean historyDisabled) {
        addItem(10, true);
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getBoolean("editorDisableHistory")).thenReturn(historyDisabled);
            var response = JsonMapper.builder().build().valueToTree(preview(folders, List.of(10)));
            assertEquals(historyDisabled, response.required("historyDisabled").booleanValue());
        }
    }

    /** Disabled mirroring produces an empty preview without a warning. */
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void ignoresDisabledMirroring(boolean folders) {
        addItem(10, true);
        addItem(11, true);
        setMirrors(10, 11);
        mirroring.when(() -> MirroringService.isEnabled(10)).thenReturn(false);

        DeleteMirrorsResult result = preview(folders, List.of(10));

        assertTrue(result.getItems().isEmpty());
        assertFalse(result.isHiddenMirrors());
    }

    /** A user cannot preview deletion of a source they cannot edit. */
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void rejectsInaccessibleSource(boolean folders) {
        addItem(10, false);
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> preview(folders, List.of(10)));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    /** A media lookup failure preserves the mirror warning but fails an explicit request for the file list. */
    @Test
    void mediaFailureStillShowsMirrorsAndAllowsPageOnlyDeletion() {
        addItem(10, true);
        addItem(11, true);
        setMirrors(10, 11);
        when(editor.canChooseFileCleanup(any())).thenThrow(new IllegalStateException("Media history unavailable"));

        DeleteMirrorsResult result = preview(false, List.of(10));
        assertFalse(result.isPageFileCleanupAvailable());
        assertEquals(pageId(11), result.getItems().get(0).getId());
        assertThrows(IllegalStateException.class, () -> service.getPageFiles(List.of(pageId(10)), user));
    }

    /** An inaccessible page aborts the scan. An accessible selection contributes each eligible page once. */
    @Test
    void previewsFilesOnlyForEligibleSelectedPages() throws Exception {
        addItem(10, true);
        addItem(11, true);
        addItem(12, false);
        DocDetails eligible = documents.getBasicDocDetails(pageId(10), false);
        when(editor.canChooseFileCleanup(eligible)).thenReturn(true);

        assertThrows(ResponseStatusException.class, () -> service.getPageFiles(List.of(pageId(10), pageId(12)), user));
        verifyNoInteractions(cleanup);
        service.getPageFiles(List.of(pageId(10), pageId(11), pageId(10)), user);
        verify(cleanup).preview(List.of(eligible), user);
    }

    /** Eligible pages respect both values of the site's default cleanup choice. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void usesConfiguredCleanupDefaultForEligiblePages(boolean checked) {
        addItem(10, true);
        when(editor.canChooseFileCleanup(documents.getBasicDocDetails(pageId(10), false))).thenReturn(true);
        try (var config = mockStatic(Constants.class)) {
            config.when(() -> Constants.getBoolean("editorDeleteUnusedPageFilesDefault")).thenReturn(checked);
            assertEquals(checked, preview(false, List.of(10)).isPageFileCleanupDefaultChecked());
        }
    }

    /** A newly saved page can be listed before the node processing the preview has cached it. */
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void checksPageAccessOnCacheMiss(boolean accessible) {
        addItem(10, accessible);
        int docId = pageId(10);
        DocDetails savedPage = documents.getBasicDocDetails(docId, false);
        when(documents.getBasicDocDetails(docId, false)).thenReturn(null);
        when(documents.getDoc(docId, -1, false)).thenReturn(savedPage);

        if (accessible) {
            assertTrue(service.getPageMirrors(List.of(docId), user).getItems().isEmpty());
        } else {
            var error = assertThrows(ResponseStatusException.class, () -> service.getPageMirrors(List.of(docId), user));
            assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        }
    }

    private DeleteMirrorsResult preview(boolean folders, List<Integer> ids) {
        return folders ? service.getGroupMirrors(ids, user) : service.getPageMirrors(ids.stream().map(DeleteMirrorsServiceTest::pageId).toList(), user);
    }

    // Keep page IDs distinct from folder IDs to catch lookups using the wrong identifier.
    private static int pageId(int groupId) {
        return 1000 + groupId;
    }

    private void addItem(int id, boolean accessible) {
        GroupDetails folder = new GroupDetails();
        folder.setGroupId(id);
        folder.setDomainName(DOMAIN);
        folder.setFullPath("/autotest-folder-" + id);
        when(groups.getGroup(id)).thenReturn(folder);
        when(groups.getDomain(id)).thenReturn(DOMAIN);
        groupAccess.when(() -> GroupsDB.isGroupEditable(user, id)).thenReturn(accessible);

        DocDetails page = new DocDetails();
        page.setDocId(pageId(id));
        page.setGroupId(id);
        page.setFullPath(folder.getFullPath() + "/autotest-page-" + pageId(id));
        when(documents.getBasicDocDetails(pageId(id), false)).thenReturn(page);
        when(editor.isPageEditable(user, page, true)).thenReturn(accessible);
        pageMirrors.when(() -> DocMirroringServiceV9.getSyncId(pageId(id))).thenReturn(SYNC_ID);
        folderMirrors.when(() -> GroupMirroringServiceV9.getSyncId(id)).thenReturn(SYNC_ID);
        mirroring.when(() -> MirroringService.isEnabled(id)).thenReturn(true);
    }

    private void setMirrors(int sourceId, Integer... ids) {
        List<DocDetails> pages = Arrays.stream(ids).map(id -> documents.getBasicDocDetails(pageId(id), false)).toList();
        List<GroupDetails> folders = Arrays.stream(ids).map(groups::getGroup).toList();
        pageMirrors.when(() -> DocMirroringServiceV9.getDocBySyncId(SYNC_ID, pageId(sourceId))).thenReturn(pages);
        folderMirrors.when(() -> GroupMirroringServiceV9.getGroupsBySyncId(SYNC_ID, sourceId)).thenReturn(folders);
    }
}
