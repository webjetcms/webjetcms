package sk.iway.iwcm.editor.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BeanPropertyBindingResult;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.components.seo.rest.PageKeywordsService;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupEditorField;
import sk.iway.iwcm.doc.GroupPublisher;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.service.DeleteRequestContext;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.settings.customfields.rest.CustomFieldsService;
import sk.iway.iwcm.system.spring.DatatableExceptionHandlerV2;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;
import tools.jackson.databind.json.JsonMapper;

/** Verifies folder permissions, hierarchy checks and default pages for direct and DataTable Editor saves. */
class GroupsRestControllerHierarchyTest {
    private static final int FOLDER_ID = 10;
    private static final int ORIGINAL_PARENT = 1;
    private static final String PARENT_FIELD = "errorField.editorFields.parentGroupDetails";
    @AutoClose private static final ValidatorFactory validators = Validation.buildDefaultValidatorFactory();

    private final GroupsDB groups = mock(GroupsDB.class);
    private final Identity user = mock(Identity.class);
    private final Map<Integer, GroupDetails> tree = new HashMap<>();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final EditorFacade editor = mock(EditorFacade.class);
    private final GroupsRestController controller = new GroupsRestController(null, null, editor, mock(ApproveService.class), null);

    @AutoClose private final MockedStatic<GroupsDB> groupAccess = mockStatic(GroupsDB.class);
    @AutoClose private final MockedStatic<Prop> translations = mockStatic(Prop.class);
    @AutoClose private final MockedStatic<InitServlet> deployment = mockStatic(InitServlet.class);
    @AutoClose private final MockedStatic<WebjetEventPublisher> events = mockStatic(WebjetEventPublisher.class);

    @BeforeEach
    void setUp() {
        groupAccess.when(GroupsDB::getInstance).thenReturn(groups);
        groupAccess.when(() -> GroupsDB.isGroupEditable(eq(user), anyInt())).thenReturn(true);
        groupAccess.when(() -> GroupsDB.sanitizeGroupName(anyString(), anyBoolean())).thenCallRealMethod();
        when(groups.getGroupNamePath(FOLDER_ID)).thenReturn("/Folder");
        when(groups.getGroup(anyInt())).thenAnswer(call -> tree.get(call.<Integer>getArgument(0)));
        tree.put(ORIGINAL_PARENT, folder(ORIGINAL_PARENT, 0));
        tree.put(FOLDER_ID, folder(FOLDER_ID, ORIGINAL_PARENT));
        // The deepest descendant is beyond the former 50-parent validation limit.
        for (int id = FOLDER_ID + 1; id <= 65; id++) tree.put(id, folder(id, id - 1));
        // This separate branch already contains a cycle.
        tree.put(80, folder(80, 81));
        tree.put(81, folder(81, 80));
        tree.put(90, folder(90, 0));
        // Folder 91 points to a missing parent.
        tree.put(91, folder(91, 92));

        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        translations.when(Prop::getInstance).thenReturn(prop);
        translations.when(() -> Prop.getInstance(request)).thenReturn(prop);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        controller.setRequest(request);
        controller.setValidator(validators.getValidator());
    }

    /** Both entry points reject an invalid destination before the cached folder or its database row changes. */
    @ParameterizedTest
    @CsvSource({
        "-1, editor.parent_group_error_missing",
        "10, editor.parent_group_error_same_folder",
        "11, editor.parent_group_error_child_folder",
        "65, editor.parent_group_error_child_folder",
        "80, editor.parent_group_error_cycle",
        "91, editor.parent_group_error_missing",
        "92, editor.parent_group_error_missing"
    })
    void rejectsInvalidMove(int newParent, String errorKey) {
        GroupDetails submitted = submittedMove(newParent);
        var fieldError = validateInEditor(submitted).getFieldError(PARENT_FIELD);
        assertNotNull(fieldError);
        assertEquals(errorKey, fieldError.getDefaultMessage());

        var failure = assertThrows(ConstraintViolationException.class, () -> controller.edit(FOLDER_ID, submitted));
        assertEquals(errorKey, failure.getMessage());
        assertEquals(ORIGINAL_PARENT, tree.get(FOLDER_ID).getParentGroupId());
        verify(groups, never()).setGroup(any(), anyBoolean());
    }

    /** An unrelated folder and the root are both valid destinations for a permitted move. */
    @ParameterizedTest
    @ValueSource(ints = {90, 0})
    void savesValidMove(int newParent) {
        assertSavedMove(submittedMove(newParent), newParent);
    }

    /** Invalid plans must fail both Editor validation and direct saves without changing the live folder. */
    @ParameterizedTest
    @ValueSource(strings = {"missing", "past", "seconds"})
    void rejectsInvalidFolderPublicationDate(String date) {
        var submitted = submittedMove(90);
        var fields = submitted.getEditorFields();
        fields.setPublishPlan(true);
        if ("past".equals(date)) fields.setPublishDate(new Date(System.currentTimeMillis() - 60000));
        if ("seconds".equals(date)) fields.setPublishDate(new Date((System.currentTimeMillis() + 60000) / 1000));

        var error = validateInEditor(submitted).getFieldError("errorField.editorFields.publishDate");
        assertNotNull(error);
        assertEquals("groupedit.scheduler.futureDate", error.getDefaultMessage());
        try (var publisher = mockStatic(GroupPublisher.class)) {
            var failure = assertThrows(ConstraintViolationException.class, () -> controller.edit(FOLDER_ID, submitted));
            assertEquals(error.getDefaultMessage(), failure.getMessage());
            publisher.verifyNoInteractions();
        }
        assertEquals(ORIGINAL_PARENT, tree.get(FOLDER_ID).getParentGroupId());
        verify(groups, never()).setGroup(any(), anyBoolean());
    }

    /** A duplicate still carries a positive source ID when the Editor validates a create batch. */
    @ParameterizedTest
    @ValueSource(ints = {-1, FOLDER_ID})
    void rejectsPlannedFolderCreationAndDuplication(int sourceId) {
        var submitted = submittedMove(ORIGINAL_PARENT);
        submitted.setGroupId(sourceId);
        submitted.getEditorFields().setPublishPlan(true);
        submitted.getEditorFields().setPublishDate(new Date(System.currentTimeMillis() + 60000));
        var error = validateInEditor(submitted, "create").getFieldError("errorField.editorFields.publishPlan");
        assertNotNull(error);
        assertEquals("groupedit.scheduler.editOnly", error.getDefaultMessage());
        try (var publisher = mockStatic(GroupPublisher.class)) {
            var failure = assertThrows(ConstraintViolationException.class, () -> controller.add(submitted));
            assertEquals(error.getDefaultMessage(), failure.getMessage());
            publisher.verifyNoInteractions();
        }
        verify(groups, never()).setGroup(any(), anyBoolean(), anyBoolean());
    }

    /** The ordinary Editor returns a field error before the valid first row can change the live folder. */
    @Test
    void rejectsEntireEditorBatchForMissingPublicationDate() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new DatatableExceptionHandlerV2()).build();
        var body = """
            {"action":"edit","data":{
              "10":{"groupId":10,"groupName":"First","navbarName":"First","editorFields":{
                "parentGroupDetails":{"groupId":1},"defaultDocDetails":{"docId":0},"useDefaultLogonPage":true}},
              "90":{"groupId":90,"groupName":"Second","navbarName":"Second","editorFields":{
                "parentGroupDetails":{"groupId":1},"defaultDocDetails":{"docId":0},"useDefaultLogonPage":true,"publishPlan":true}}
            }}
            """;
        var prop = Prop.getInstance();
        translations.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
        try (var customFields = mockStatic(CustomFieldsService.class); var publisher = mockStatic(GroupPublisher.class)) {
            var response = mvc.perform(MockMvcRequestBuilders.post("/admin/rest/groups/editor")
                    .session((MockHttpSession) request.getSession()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andReturn().getResponse();
            var error = JsonMapper.builder().build().readTree(response.getContentAsByteArray()).at("/fieldErrors/0");
            assertEquals("editorFields.publishDate", error.path("name").asString());
            assertEquals("groupedit.scheduler.futureDate", error.path("status").asString());
            publisher.verifyNoInteractions();
        }
        verify(groups, never()).setGroup(any(), anyBoolean());
        assertEquals("Folder 10", tree.get(FOLDER_ID).getGroupName());
    }

    /** A date that expires during the save must not cause a live write or a silent success. */
    @Test
    void rejectsFolderPlanThatExpiresBeforeScheduling() {
        var submitted = submittedMove(90);
        var date = mock(Date.class);
        when(date.getTime()).thenReturn(System.currentTimeMillis() + 60000, 0L);
        submitted.getEditorFields().setPublishPlan(true);
        submitted.getEditorFields().setPublishDate(date);
        try (var publisher = mockStatic(GroupPublisher.class); var documents = mockStatic(DocDB.class, RETURNS_MOCKS)) {
            var failure = assertThrows(ConstraintViolationException.class, () -> controller.edit(FOLDER_ID, submitted));
            assertEquals("groupedit.scheduler.futureDate", failure.getMessage());
            publisher.verifyNoInteractions();
        }
        verify(groups, never()).setGroup(any(), anyBoolean());
        assertEquals(ORIGINAL_PARENT, tree.get(FOLDER_ID).getParentGroupId());
    }

    /** A valid plan writes only the scheduled version, even when moving a folder. */
    @Test
    void schedulesFolderChangeWithoutMovingLiveFolder() {
        var submitted = submittedMove(90);
        var date = new Date(System.currentTimeMillis() + 60000);
        submitted.getEditorFields().setPublishPlan(true);
        submitted.getEditorFields().setPublishDate(date);
        assertFalse(validateInEditor(submitted).hasErrors());
        try (var publisher = mockStatic(GroupPublisher.class); var documents = mockStatic(DocDB.class, RETURNS_MOCKS)) {
            publisher.when(() -> GroupPublisher.addRecord(any(), eq(date), anyInt())).thenReturn(true);
            controller.edit(FOLDER_ID, submitted);
            publisher.verify(() -> GroupPublisher.addRecord(argThat(folder -> folder.getParentGroupId() == 90), eq(date), anyInt()));
        }
        assertEquals(ORIGINAL_PARENT, tree.get(FOLDER_ID).getParentGroupId());
        verify(groups, never()).setGroup(any(), anyBoolean());
    }

    /** An old date on its own does not turn an ordinary edit into a scheduled change. */
    @Test
    void ignoresDateWhenFolderPlanIsDisabled() {
        var submitted = submittedMove(90);
        submitted.getEditorFields().setPublishDate(new Date(0));
        assertSavedMove(submitted, 90);
    }

    /** A tool rename keeps omitted access lists and only clears an explicitly empty list. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        11,22 | {}                            | 11,22
        11,22 | {"permisions":[]}             | 22
        11,22 | {"emails":[]}                 | 11
        11,22 | {"permisions":[33]}           | 33,22
        11,22 | {"emails":[44]}               | 11,44
        11,22 | {"permisions":[],"emails":[]} |
        99    | {}                            | 99
        99    | {"emails":[]}                 | 99
        99    | {"permisions":[]}             | 99
        99    | {"emails":[99]}               | 99
        99    | {"permisions":[99]}           | 99
        99    | {"permisions":[],"emails":[]} |
        """)
    void folderToolPreservesOmittedAccessGroups(String originalGroups, String accessFields, String expectedGroups) {
        try (var tools = mockStatic(AiToolService.class); var users = mockStatic(UserGroupsDB.class)) {
            stubFolderToolWithSelectors(tools);
            var userGroups = mock(UserGroupsDB.class);
            users.when(UserGroupsDB::getInstance).thenReturn(userGroups);
            var email = new UserGroupDetails();
            email.setUserGroupType(UserGroupDetails.TYPE_EMAIL);
            when(userGroups.getUserGroup(11)).thenReturn(new UserGroupDetails());
            when(userGroups.getUserGroup(22)).thenReturn(email);
            GroupDetails stored = tree.get(FOLDER_ID);
            stored.setPasswordProtected(originalGroups);
            GroupDetails submitted = submittedMove(ORIGINAL_PARENT);
            submitted.setGroupName("Renamed");
            tools.when(() -> AiToolService.submittedRow(request, FOLDER_ID)).thenReturn(
                    Map.of("groupName", submitted.getGroupName(), "navbarName", submitted.getNavbarName()));
            JsonMapper.builder().build().readerForUpdating(submitted.getEditorFields()).readValue(accessFields);

            assertSavedMove(submitted, ORIGINAL_PARENT);
            assertEquals("Renamed", stored.getGroupName());
            assertEquals(expectedGroups, stored.getPasswordProtected());
            assertEquals(expectedGroups, submitted.getPasswordProtected());
        }
    }

    /** A default logon page needs no selector, while a custom selection must survive the save. */
    @ParameterizedTest
    @ValueSource(ints = {0, 35})
    void savesFolderToolLogonChoice(int logonPageId) {
        try (var tools = mockStatic(AiToolService.class)) {
            stubFolderToolWithSelectors(tools);
            GroupDetails submitted = submittedMove(0);
            if (logonPageId > 0) {
                tools.when(() -> AiToolService.hasSubmittedField(request, FOLDER_ID, "editorFields.logonPage.docId")).thenReturn(true);
                var logonPage = new DocDetails();
                logonPage.setDocId(logonPageId);
                submitted.getEditorFields().setUseDefaultLogonPage(false);
                submitted.getEditorFields().setLogonPage(logonPage);
            }
            assertSavedMove(submitted, 0);
            assertEquals(logonPageId, tree.get(FOLDER_ID).getLogonPageDocId());
        }
    }

    /** A remove row needs no editor fields and a cascade can already have removed the target. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void folderToolRemovalDoesNotRequireEditorFields(boolean removedByParent) {
        try (var tools = mockStatic(AiToolService.class); var deletions = mockStatic(DeleteRequestContext.class)) {
            when(user.getEditableGroups()).thenReturn("1");
            GroupDetails trash = folder(99, 0);
            when(groups.getTrashGroup()).thenReturn(trash);
            tools.when(() -> AiToolService.isToolRequest(request, GroupsRestController.class)).thenReturn(true);
            var row = new GroupDetails();
            assertFalse(validateInEditor(row, "remove").hasErrors());
            assertEquals(FOLDER_ID, row.getGroupId());

            if (removedByParent) {
                tree.remove(FOLDER_ID);
                deletions.when(() -> DeleteRequestContext.isDeleted(GroupDetails.class, FOLDER_ID)).thenReturn(true);
            }
            groupAccess.when(() -> GroupsDB.deleteGroup(FOLDER_ID, request)).thenReturn(true);
            assertEquals(true, controller.delete(FOLDER_ID, new GroupDetails()).getBody().get("result"));
            groupAccess.verify(() -> GroupsDB.deleteGroup(FOLDER_ID, request), removedByParent ? never() : times(1));
        }
    }

    /** A permitted parent in the request cannot grant access to the folder being deleted. */
    @Test
    void deletionRequiresAccessToStoredFolder() {
        groupAccess.when(() -> GroupsDB.isGroupEditable(user, FOLDER_ID)).thenReturn(false);
        var submitted = folder(FOLDER_ID, ORIGINAL_PARENT);

        var failure = assertThrows(RuntimeException.class, () -> controller.delete(FOLDER_ID, submitted));
        assertEquals("admin.editor_dir.dontHavePermsForThisDir", failure.getMessage());
        groupAccess.verify(() -> GroupsDB.deleteGroup(anyInt(), any()), never());
    }

    /** Folder access alone does not grant the edit and delete permissions. */
    @ParameterizedTest
    @CsvSource({"deleteDir, admin.delete.deleteDirDisabled.error", "editDir, admin.editor_dir.dontHavePermsForThisDir"})
    void deletionRequiresBothPermissions(String disabled, String message) {
        when(user.isDisabledItem(disabled)).thenReturn(true);
        var submitted = folder(FOLDER_ID, 0);

        var failure = assertThrows(RuntimeException.class, () -> controller.delete(FOLDER_ID, submitted));
        assertEquals(message, failure.getMessage());
        groupAccess.verify(() -> GroupsDB.deleteGroup(anyInt(), any()), never());
    }

    /** The checked folder and the deletion target must be the same existing record. */
    @ParameterizedTest
    @CsvSource({"10, 90", "999, 999"})
    void deletionRejectsMismatchedOrMissingFolder(int pathId, int bodyId) {
        when(user.getUserId()).thenReturn(1);
        var submitted = folder(bodyId, ORIGINAL_PARENT);

        assertEquals(false, controller.delete(pathId, submitted).getBody().get("result"));
        groupAccess.verify(() -> GroupsDB.deleteGroup(anyInt(), any()), never());
    }

    /** Only deletion ignores the submitted parent. An actual move still requires access to the root. */
    @Test
    void restrictedEditorCannotMoveFolderToRoot() {
        when(user.getEditableGroups()).thenReturn("1");
        var move = submittedMove(0);

        var failure = assertThrows(RuntimeException.class, () -> controller.edit(FOLDER_ID, move));
        assertEquals("admin.editor_dir.dontHavePermsForThisDir", failure.getMessage());
        assertEquals(ORIGINAL_PARENT, tree.get(FOLDER_ID).getParentGroupId());
        verify(groups, never()).setGroup(any(), anyBoolean());
    }

    /** Only an automatic page defers history until the new default page ID is assigned. */
    @ParameterizedTest
    @CsvSource({
        "0,   true,  true,  true",
        "0,   true,  false, false",
        "0,   false, true,  false",
        "123, true,  true,  false",
        "123, true,  false, false"
    })
    void createsBlankPageOnlyWhenAllowed(int docId, boolean automatic, boolean canAddPage, boolean expectPage) {
        try (var tools = mockStatic(AiToolService.class); var documents = mockStatic(DocDB.class, RETURNS_MOCKS);
             var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            stubFolderToolWithSelectors(tools);
            constants.when(() -> Constants.getBoolean("groupCreateBlankWebpageAfterCreate")).thenReturn(automatic);
            when(user.getUserId()).thenReturn(1);
            when(user.isDisabledItem("addPage")).thenReturn(!canAddPage);
            when(groups.setGroup(any(), eq(true), eq(!expectPage))).thenAnswer(call -> {
                GroupDetails saved = call.getArgument(0);
                assertEquals(docId, saved.getDefaultDocId());
                saved.setGroupId(100);
                return true;
            });
            var folder = submittedMove(ORIGINAL_PARENT);
            folder.setGroupId(0);
            folder.getEditorFields().getDefaultDocDetails().setDocId(docId);

            var result = controller.add(folder).getBody();
            assertEquals(docId, result.getDefaultDocId());
            assertEquals(docId, result.getEditorFields().getDefaultDocDetails().getDocId());
            verify(editor, expectPage ? times(1) : never()).createEmptyWebPage(any(), isNull());
        }
    }

    /** A permitted blank page shares the folder approval and its single history record. */
    @Test
    void includesNewDefaultPageInFolderApproval() {
        try (var documents = mockStatic(DocDB.class, RETURNS_MOCKS); var facade = mockStatic(EditorFacade.class);
             var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getBoolean("groupCreateBlankWebpageAfterCreate")).thenReturn(true);
            when(user.getUserId()).thenReturn(1);
            var approval = mock(ApproveService.class);
            when(approval.needApprove()).thenReturn(true);
            var repository = mock(GroupSchedulerDtoRepository.class);
            when(repository.save(any(GroupSchedulerDto.class))).thenAnswer(call -> call.getArgument(0));
            var pendingController = new GroupsRestController(repository, null, editor, approval, null);
            pendingController.setRequest(request);
            when(groups.setGroup(any(), eq(true), eq(false))).thenAnswer(call -> {
                GroupDetails saved = call.getArgument(0);
                assertTrue(saved.isInternal());
                saved.setGroupId(100);
                return true;
            });
            var page = new DocDetails();
            page.setDocId(123);
            when(editor.createEmptyWebPage(any(), isNull())).thenReturn(page);
            var folder = submittedMove(ORIGINAL_PARENT);
            folder.setGroupId(0);

            pendingController.insertItem(folder);
            facade.verify(() -> EditorFacade.setSkipApproving(100));
            verify(repository).save(argThat(row -> row.getGroupId() == 100 && row.getDefaultDocId() == 123));
        }
    }

    /** A new domain can initialize its System folders without creating any pages. */
    @Test
    void createsSystemFoldersWithoutAddPage() {
        try (var documents = mockStatic(DocDB.class, RETURNS_MOCKS);
             var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getBoolean("groupCreateBlankWebpageAfterCreate")).thenReturn(true);
            constants.when(() -> Constants.getBoolean("templatesUseDomainLocalSystemFolder")).thenReturn(true);
            constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(false);
            when(user.getUserId()).thenReturn(1);
            when(user.isDisabledItem("addPage")).thenReturn(true);
            groupAccess.when(() -> GroupsDB.getInstance(true)).thenReturn(groups);
            when(groups.setGroup(any(), eq(true), eq(true))).thenAnswer(call -> {
                GroupDetails saved = call.getArgument(0);
                saved.setGroupId(100 + tree.size());
                tree.put(saved.getGroupId(), saved);
                return true;
            });
            var root = submittedMove(0);
            root.setGroupId(0);
            root.setDomainName("new-domain.invalid");

            controller.insertItem(root);
            // Root, System, headers, footers and menu each need their own history entry.
            verify(groups, times(5)).setGroup(any(), eq(true), eq(true));
            verifyNoInteractions(editor);
        }
    }

    /** Page creation permission never grants permission to create the folder itself. */
    @Test
    void rejectsCreationWithoutAddSubdir() {
        when(user.isDisabledItem("addSubdir")).thenReturn(true);
        var folder = submittedMove(ORIGINAL_PARENT);
        folder.setGroupId(0);

        var failure = assertThrows(RuntimeException.class, () -> controller.insertItem(folder));
        assertEquals("admin.editor_dir.dontHavePermsForThisDir", failure.getMessage());
        verify(groups, never()).setGroup(any(), anyBoolean(), anyBoolean());
        verifyNoInteractions(editor);
    }

    /** Approval works without a page and only publishes a default page owned by the new folder. */
    @ParameterizedTest
    @ValueSource(ints = {FOLDER_ID, ORIGINAL_PARENT, 0})
    void approvesOnlyDefaultPageInNewFolder(int pageGroupId) {
        try (var documents = mockStatic(DocDB.class, RETURNS_MOCKS); var mail = mockStatic(SendMail.class);
             var users = mockStatic(UsersDB.class)) {
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);
            var page = new DocDetails();
            page.setDocId(123);
            page.setGroupId(pageGroupId);
            var docDB = mock(DocDB.class);
            documents.when(DocDB::getInstance).thenReturn(docDB);
            when(docDB.getDoc(123)).thenReturn(page);
            var folder = tree.get(FOLDER_ID);
            folder.setDefaultDocId(pageGroupId == 0 ? 0 : 123);
            var pending = GroupSchedulerDtoMapper.INSTANCE.groupToGroupSchedulerDto(folder);
            pending.setUserId(1);
            var repository = mock(GroupSchedulerDtoRepository.class);
            when(repository.save(pending)).thenReturn(pending);
            when(repository.countByGroupId(FOLDER_ID)).thenReturn(1);
            request.setParameter("approveAction", "approve");
            when(groups.publishGroupChange(any(), eq(false))).thenReturn(true);
            var service = new ApproveService(mock(GroupsApproveRepository.class), null, request);

            assertTrue(service.approveGroupAction(pending, repository, groups).getFirst());
            assertEquals(pageGroupId == FOLDER_ID, page.isAvailable());
            documents.verify(() -> DocDB.saveDoc(any(DocDetails.class)), pageGroupId == FOLDER_ID ? times(1) : never());
        }
    }

    /** A failed keyword update must not leave an already renamed folder awaiting approval. */
    @Test
    void completesFolderApprovalWhenKeywordRenameFails() {
        try (var documents = mockStatic(DocDB.class); var mail = mockStatic(SendMail.class);
             var users = mockStatic(UsersDB.class); var seo = mockStatic(PageKeywordsService.class)) {
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);
            when(user.getUserId()).thenReturn(42);
            request.setParameter("approveAction", "approve");
            var pending = GroupSchedulerDtoMapper.INSTANCE.groupToGroupSchedulerDto(tree.get(ORIGINAL_PARENT));
            pending.setUserId(1);
            pending.setAwaitingApprove(",42,");
            pending.setDomainName("new.invalid");
            var repository = mock(GroupSchedulerDtoRepository.class);
            when(repository.save(pending)).thenReturn(pending);
            when(groups.publishGroupChange(any(), eq(false))).thenCallRealMethod();
            when(groups.setGroup(any(), eq(true), eq(false))).thenReturn(true);
            when(groups.getDomain(ORIGINAL_PARENT)).thenReturn("old.invalid", "new.invalid");
            var phrases = mock(PageKeywordsService.class);
            seo.when(PageKeywordsService::getInstance).thenReturn(phrases);
            doThrow(new IllegalStateException("SEO unavailable")).when(phrases).renameDomain("old.invalid", "new.invalid");

            var service = new ApproveService(mock(GroupsApproveRepository.class), null, request);
            assertTrue(service.approveGroupAction(pending, repository, groups).getFirst());
            verify(phrases).renameDomain("old.invalid", "new.invalid");
            verify(repository).save(pending);
            assertNull(pending.getAwaitingApprove());
            assertEquals(42, pending.getApprovedBy());
        }
    }

    /** A tool cannot attach a new folder to an existing set of mirrors. */
    @Test
    void folderToolCreateIgnoresSubmittedSyncId() {
        try (var tools = mockStatic(AiToolService.class); var documents = mockStatic(DocDB.class, RETURNS_MOCKS)) {
            stubFolderToolWithSelectors(tools);
            when(user.getUserId()).thenReturn(1);
            var folder = submittedMove(ORIGINAL_PARENT);
            folder.setGroupId(0);
            folder.setSyncId(42);
            expectIndependentFolderInsert();

            assertEquals(123, controller.add(folder).getBody().getGroupId());
        }
    }

    /** Even a full editor record with a stale syncId must keep the stored mapping. */
    @ParameterizedTest
    @ValueSource(ints = {0, 97})
    void folderToolEditPreservesStoredSyncId(int submittedSyncId) {
        try (var tools = mockStatic(AiToolService.class)) {
            stubFolderToolWithSelectors(tools);
            tree.get(FOLDER_ID).setSyncId(42);
            var submitted = submittedMove(ORIGINAL_PARENT);
            submitted.setSyncId(submittedSyncId);
            tools.when(() -> AiToolService.submittedRow(request, FOLDER_ID)).thenReturn(Map.of("syncId", submittedSyncId));

            assertSavedMove(submitted, ORIGINAL_PARENT);
            assertEquals(42, tree.get(FOLDER_ID).getSyncId());
        }
    }

    /** A duplicate needs its own folder ID and mirroring group, regardless of who submitted the Editor row. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void duplicationClearsSourceAndMirroringIdsBeforeSaving(boolean toolRequest) {
        try (var tools = mockStatic(AiToolService.class); var documents = mockStatic(DocDB.class)) {
            if (toolRequest) stubFolderToolWithSelectors(tools);
            documents.when(DocDB::getInstance).thenReturn(mock(DocDB.class));
            when(user.getUserId()).thenReturn(1);
            tree.get(FOLDER_ID).setSyncId(42);
            var source = submittedMove(ORIGINAL_PARENT);
            source.setGroupName("Copy");
            source.setSyncId(42);
            assertFalse(validateInEditor(source, "create").hasErrors());
            var batch = new DatatableRequest<Long, GroupDetails>();
            batch.setAction("create");
            batch.setData(Map.of((long) FOLDER_ID, source));
            expectIndependentFolderInsert();

            var result = controller.handleEditor(request, batch).getBody();
            assertEquals(123, result.getData().get(0).getGroupId());
            assertEquals("Folder " + FOLDER_ID, tree.get(FOLDER_ID).getGroupName());
            assertEquals(42, tree.get(FOLDER_ID).getSyncId());
        }
    }

    private void expectIndependentFolderInsert() {
        when(groups.setGroup(any(GroupDetails.class), eq(true), anyBoolean())).thenAnswer(call -> {
            GroupDetails saved = call.getArgument(0);
            assertTrue(saved.getGroupId() <= 0);
            assertEquals(0, saved.getSyncId());
            saved.setGroupId(123);
            return true;
        });
    }

    private void stubFolderToolWithSelectors(MockedStatic<AiToolService> tools) {
        tools.when(() -> AiToolService.isToolRequest(request, GroupsRestController.class)).thenReturn(true);
        tools.when(() -> AiToolService.hasSubmittedField(request, FOLDER_ID, "editorFields.parentGroupDetails.groupId")).thenReturn(true);
        tools.when(() -> AiToolService.hasSubmittedField(request, FOLDER_ID, "editorFields.defaultDocDetails.docId")).thenReturn(true);
    }

    private void assertSavedMove(GroupDetails submitted, int newParent) {
        assertFalse(validateInEditor(submitted).hasErrors());

        GroupDetails cached = tree.get(FOLDER_ID);
        when(groups.setGroup(cached, true)).thenReturn(true);
        // Copying editor fields also reads the folder's document and URL getters.
        try (var documents = mockStatic(DocDB.class)) {
            DocDB docDb = mock(DocDB.class);
            documents.when(DocDB::getInstance).thenReturn(docDb);
            assertEquals(200, controller.edit(FOLDER_ID, submitted).getStatusCode().value());
        }
        verify(groups).setGroup(cached, true);
        assertEquals(newParent, cached.getParentGroupId());
    }

    private BeanPropertyBindingResult validateInEditor(GroupDetails submitted) {
        return validateInEditor(submitted, "edit");
    }

    private BeanPropertyBindingResult validateInEditor(GroupDetails submitted, String action) {
        var edit = new DatatableRequest<Long, GroupDetails>();
        edit.setAction(action);
        edit.setErrorField(submitted);
        var errors = new BeanPropertyBindingResult(edit, "editor");
        long rowId = edit.isInsert() ? submitted.getGroupId() : FOLDER_ID;
        controller.validateEditor(request, edit, user, errors, rowId, submitted);
        return errors;
    }

    private GroupDetails submittedMove(int parentId) {
        GroupDetails submitted = folder(FOLDER_ID, ORIGINAL_PARENT);
        GroupEditorField fields = new GroupEditorField();
        fields.setParentGroupDetails(folder(parentId, 0));
        fields.setDefaultDocDetails(new DocDetails());
        fields.setUseDefaultLogonPage(true);
        submitted.setEditorFields(fields);
        return submitted;
    }

    private static GroupDetails folder(int id, int parentId) {
        var group = new GroupDetails();
        group.setGroupId(id);
        group.setParentGroupId(parentId);
        group.setGroupName("Folder " + id);
        group.setNavbarName(group.getGroupName());
        return group;
    }
}
