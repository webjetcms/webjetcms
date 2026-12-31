package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import jakarta.validation.ConstraintViolationException;

import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.components.seo.rest.PageKeywordsService;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.components.basket.rest.ProductListRestController;
import sk.iway.iwcm.components.basket.rest.ProductListService;
import sk.iway.iwcm.doc.DebugTimer;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.DocHistory;
import sk.iway.iwcm.doc.DocHistoryRepository;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.MultigroupMapping;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.doc.PlannedAccess;
import sk.iway.iwcm.doc.PlannedChangesService;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.doc.attributes.jpa.DocAtrDefEntity;
import sk.iway.iwcm.doc.attributes.jpa.DocAtrDefRepository;
import sk.iway.iwcm.doc.attributes.jpa.DocAtrEntity;
import sk.iway.iwcm.doc.attributes.jpa.DocAtrRepository;
import sk.iway.iwcm.editor.DocNoteDB;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.rest.GroupsRestController;
import sk.iway.iwcm.editor.rest.ParentGroupsResult;
import sk.iway.iwcm.editor.rest.WebpagesDatatable;
import sk.iway.iwcm.editor.rest.WebpagesRestController;
import sk.iway.iwcm.editor.util.EditorUtils;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.spirit.MediaDB;
import sk.iway.spirit.model.Media;

/** Checks authorization against stored pages independently of submitted destinations. */
class EditorSavePermissionsTest {
    private EditorService editor;
    private final PageKeywordsService phrases = mock(PageKeywordsService.class);
    private final DocAtrDefRepository definitions = mock(DocAtrDefRepository.class);
    private Identity user;
    private DocDB documents;
    private GroupsDB groups;
    private DocDetails original;
    @AutoClose private MockedStatic<GroupsDB> groupAccess;
    @AutoClose private MockedStatic<DocDB> docAccess;
    @AutoClose private MockedStatic<MultigroupMappingDB> mappings;
    @AutoClose private MockedStatic<Constants> constants;

    @BeforeEach
    void setUp() {
        user = mock(Identity.class);
        when(user.getUserId()).thenReturn(7);
        when(user.isEnabledItem(anyString())).thenReturn(true);
        when(user.getEditableGroups(true)).thenReturn("25");
        when(user.getEditablePages()).thenReturn("");
        documents = mock(DocDB.class);
        groups = mock(GroupsDB.class);
        for (int id : new int[] {10, 25, 26}) {
            GroupDetails group = new GroupDetails();
            group.setGroupId(id);
            when(groups.getGroup(id)).thenReturn(group);
        }
        when(groups.getParents(10)).thenReturn("1");
        when(groups.getParents(25)).thenReturn("1");
        when(groups.getParents(26)).thenReturn("25,1");
        original = page(42, 10);
        when(documents.getDoc(42, -1, false)).thenReturn(original);

        groupAccess = mockStatic(GroupsDB.class, CALLS_REAL_METHODS);
        groupAccess.when(GroupsDB::getInstance).thenReturn(groups);
        docAccess = mockStatic(DocDB.class);
        docAccess.when(DocDB::getInstance).thenReturn(documents);
        mappings = mockStatic(MultigroupMappingDB.class);
        constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
        constants.when(() -> Constants.getString("webpagesFunctionsPerms")).thenReturn("menuWebpages");
        constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(false);

        editor = new EditorService();
        ReflectionTestUtils.setField(editor, "pageKeywords", phrases);
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        ReflectionTestUtils.setField(editor, "docAtrDefRepository", definitions);
        ReflectionTestUtils.setField(editor, "currentUser", user);
        ReflectionTestUtils.setField(editor, "docDB", documents);
        ReflectionTestUtils.setField(editor, "groupsDB", groups);
        ReflectionTestUtils.setField(editor, "prop", prop);
    }

    /** A permitted destination cannot grant access to a foreign page, even for a draft. */
    @Test
    void rejectsForeignPageBeforeEventsOrPersistence() {
        DocDetails submitted = page(42, 25);
        DocDetailsRepository pages = mock(DocDetailsRepository.class);
        DocHistoryRepository history = mock(DocHistoryRepository.class);
        ReflectionTestUtils.setField(editor, "docRepo", pages);
        ReflectionTestUtils.setField(editor, "historyRepo", history);
        try (var events = mockStatic(WebjetEventPublisher.class)) {
            assertThrows(RuntimeException.class, () -> editor.saveEditedDoc(submitted));
            verifyNoInteractions(pages, history);
            events.verifyNoInteractions();
        }
        assertEquals(10, original.getGroupId());
        assertEquals("autotest original", original.getTitle());
    }

    private static DocAtrDefEntity attribute(long definitionId, Long valueId, Integer docId) {
        var definition = new DocAtrDefEntity();
        definition.setId(definitionId);
        var value = new DocAtrEntity();
        value.setId(valueId);
        value.setDocId(docId);
        value.setValueString("Updated");
        definition.setDocAtrEntityFirst(value);
        return definition;
    }

    /** A forged owner, foreign value, mismatched definition or unknown domain attribute must abort the whole save. */
    @ParameterizedTest
    @CsvSource({"3,501,99", "3,502,42", "3,502,", "3,,99", "4,501,42", "5,,42"})
    void rejectsForeignAttributesBeforeSaving(long definitionId, Long valueId, Integer docId) {
        when(user.getEditableGroups(true)).thenReturn("10");
        var stored = attribute(3, 501L, 42);
        stored.setDocAtrEntities(List.of(stored.getDocAtrEntityFirst()));
        var submitted = page(42, 10);
        submitted.setEditorFields(new DocEditorFields());
        submitted.getEditorFields().setAttrs(List.of(attribute(3, 501L, 42), attribute(definitionId, valueId, docId)));
        try (var cloud = mockStatic(CloudToolsForCore.class); var events = mockStatic(WebjetEventPublisher.class)) {
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(9);
            when(definitions.findAllByDocId(42, 9)).thenReturn(List.of(stored, attribute(4, null, null)));
            var error = assertThrows(ResponseStatusException.class, () -> editor.saveEditedDoc(submitted));
            assertEquals(400, error.getStatusCode().value());
            events.verifyNoInteractions();
        }
    }

    /** The editor and AI use the resolved master, including for new values without a row ID. */
    @ParameterizedTest
    @CsvSource({"42,501,42,false,false", "43,501,42,true,false", "42,,,true,false", "43,501,,false,false",
                "-1,502,99,false,false", "-1,502,99,true,false", "42,501,42,false,true"})
    void savesAttributesOnResolvedPage(int pageId, Long valueId, Integer docId, boolean tool, boolean clean) {
        when(user.getEditableGroups(true)).thenReturn("10");
        groups.getGroup(10).setFullPath("/Products");
        constants.when(() -> Constants.getBoolean("editorDisableHistory")).thenReturn(true);
        constants.when(() -> Constants.getBoolean("attrAlwaysCleanOnSave")).thenReturn(clean);
        var values = mock(DocAtrRepository.class);
        var pages = mock(DocDetailsRepository.class);
        var request = new MockHttpServletRequest();
        var copies = mock(MultigroupService.class);
        when(copies.getMasterDocId(43)).thenReturn(42);
        when(documents.getDoc(42, -1, true)).thenReturn(original);
        when(pages.getGroupId(42)).thenReturn(10L);
        when(pages.save(any())).thenReturn(original);
        ReflectionTestUtils.setField(editor, "docAtrRepository", values);
        ReflectionTestUtils.setField(editor, "docRepo", pages);
        ReflectionTestUtils.setField(editor, "request", request);
        ReflectionTestUtils.setField(editor, "approveService", mock(ApproveService.class));
        ReflectionTestUtils.setField(editor, "docNoteDB", mock(DocNoteDB.class));
        var service = spy(editor);
        doNothing().when(service).setVirtualPath(any());
        doReturn(original).when(service).getDoc(42, -1);
        var facade = new EditorFacade(service, copies, mock(MediaService.class), null, request);
        var stored = attribute(3, 501L, 42);
        stored.setDocAtrEntities(pageId < 1 || valueId == null ? List.of() : List.of(stored.getDocAtrEntityFirst()));
        var attr = attribute(3, valueId, docId);
        var value = attr.getDocAtrEntityFirst();
        value.setAtrDef(new DocAtrDefEntity());
        var submitted = page(pageId, 10);
        submitted.setDocLink("/sample.html");
        submitted.setEditorFields(new DocEditorFields());
        submitted.getEditorFields().setGroupDetails(groups.getGroup(10));
        submitted.getEditorFields().setAttrs(List.of(attr));
        try (var events = mockStatic(WebjetEventPublisher.class); var access = mockStatic(PlannedAccess.class);
             var tools = mockStatic(AiToolService.class); var utils = mockStatic(EditorUtils.class);
             var cloud = mockStatic(CloudToolsForCore.class); var groupService = mockStatic(GroupsService.class);
             var approval = mockStatic(EditorFacade.class); var responseFields = mockConstruction(DocEditorFields.class)) {
            tools.when(() -> AiToolService.isToolRequest(request, WebpagesRestController.class)).thenReturn(tool);
            cloud.when(CloudToolsForCore::getDomainId).thenReturn(9);
            when(definitions.findAllByDocId(pageId < 1 ? -1 : 42, 9)).thenReturn(List.of(stored));
            utils.when(() -> EditorUtils.getCleanBody(anyString())).thenCallRealMethod();
            facade.save(submitted);
            verify(values, times(clean ? 1 : 0)).deleteAllByDocId(42);
            verify(values).save(value);
            assertSame(stored, value.getAtrDef());
            assertEquals(42, value.getDocId());
            assertEquals(pageId < 1 || clean ? null : valueId, value.getId());
            assertEquals("Updated", value.getValueString());
        }
    }

    private EditorService editorForUpdate(DocDetailsRepository pages, DocHistoryRepository history, ApproveService approval) {
        when(user.getEditableGroups(true)).thenReturn("10");
        when(pages.getGroupId(42)).thenReturn(10L);
        ReflectionTestUtils.setField(editor, "request", new MockHttpServletRequest());
        ReflectionTestUtils.setField(editor, "docRepo", pages);
        ReflectionTestUtils.setField(editor, "historyRepo", history);
        ReflectionTestUtils.setField(editor, "approveService", approval);
        ReflectionTestUtils.setField(editor, "docNoteDB", mock(DocNoteDB.class));
        EditorService service = spy(editor);
        doNothing().when(service).setVirtualPath(any());
        return service;
    }

    private static DocHistory scheduledRevision(DocHistoryRepository history) {
        var scheduled = new DocHistory();
        scheduled.setId(456L);
        scheduled.setDocId(42);
        scheduled.setGroupId(10);
        scheduled.setDocLink("/sample.html");
        scheduled.setPublishStart(System.currentTimeMillis() + 3_600_000L);
        scheduled.setPublicable(true);
        when(history.findById(456L)).thenReturn(Optional.of(scheduled));
        when(history.findByDocIdAndPublishStartDateBetween(eq(42), any(), any())).thenReturn(List.of(scheduled));
        when(history.findByDocIdAndPublicableTrueOrderByIdDesc(42)).thenReturn(List.of(scheduled));
        when(history.saveAndFlush(any(DocHistory.class))).thenAnswer(call -> {
            DocHistory revision = call.getArgument(0);
            revision.setId(457L);
            return revision;
        });
        return scheduled;
    }

    /** A draft with an inherited scheduling flag must leave the active plan and its media untouched. */
    @Test
    void rejectsWorkCopyOfPlannedRevision() {
        var pages = mock(DocDetailsRepository.class);
        var history = mock(DocHistoryRepository.class);
        var approval = mock(ApproveService.class);
        var service = editorForUpdate(pages, history, approval);
        var scheduled = scheduledRevision(history);
        var plans = mock(PlannedChangesService.class);
        when(plans.activeHistory(42)).thenReturn(scheduled.getId());
        var submitted = service.getDoc(42, 456);
        submitted.setHistoryId(456);
        submitted.setData("<p>Unfinished</p>");
        var fields = submitted.getEditorFields();
        fields.setGroupDetails(groups.getGroup(10));
        fields.setRequestPublish(false);
        fields.toDocDetails(submitted);
        assertTrue(submitted.isPublishAfterStart());

        try (var events = mockStatic(WebjetEventPublisher.class); var access = mockStatic(PlannedAccess.class);
             var planning = mockStatic(PlannedChangesService.class); var facade = mockStatic(EditorFacade.class);
             var utils = mockStatic(EditorUtils.class); var cloud = mockStatic(CloudToolsForCore.class)) {
            access.when(PlannedAccess::enabled).thenReturn(true);
            planning.when(PlannedChangesService::getInstance).thenReturn(plans);
            utils.when(() -> EditorUtils.getCleanBody(anyString())).thenCallRealMethod();
            var error = assertThrows(ResponseStatusException.class, () -> service.saveEditedDoc(submitted));
            assertEquals(409, error.getStatusCode().value());
            assertEquals("planned.workCopyConflict", error.getReason());
        }
        assertTrue(scheduled.getPublicable());
        verifyNoInteractions(approval);
        verify(history, never()).saveAndFlush(any());
        verify(history, never()).save(any());
        verify(plans, never()).prepareSave(any(), any());
        verify(plans, never()).completeSave(any());
        verify(pages, never()).save(any());
        verify(documents, never()).readPagesToPublic();
    }

    /** An ordinary draft preserves the plan. Explicit scheduling may replace it, subject to approval. */
    @ParameterizedTest
    @CsvSource(useHeadersInDisplayName = true, textBlock = """
        requestPublish, publishAfterStart, requiresApproval, plannedPublishing
        false,          true,              true,             false
        false,          true,              false,            false
        false,          false,             false,            false
        true,           true,              true,             false
        true,           true,              false,            false
        false,          false,             false,            true
        true,           true,              true,             true
        true,           true,              false,            true
        """)
    void preservesScheduleWhenSavingWorkCopy(boolean requestPublish, boolean publishAfterStart, boolean requiresApproval,
                                            boolean plannedPublishing) {
        var pages = mock(DocDetailsRepository.class);
        var history = mock(DocHistoryRepository.class);
        var approval = mock(ApproveService.class);
        var service = editorForUpdate(pages, history, approval);
        doAnswer(call -> {
            when(approval.needApprove()).thenReturn(requiresApproval);
            return null;
        }).when(approval).loadApproveTables(10);
        when(approval.getApproveUserIds()).thenReturn("9");

        var scheduled = scheduledRevision(history);
        if (requiresApproval) scheduled.setAwaitingApprove(",9,");
        var plans = spy(new PlannedChangesService(pages, history, null));
        doNothing().when(plans).prepareSave(any(), any());

        var submitted = page(42, 10);
        // With protected assets, a separate draft starts from the live page.
        submitted.setHistoryId(plannedPublishing && !requestPublish ? -1 : scheduled.getHistoryId());
        submitted.setDocLink("/sample.html");
        long start = scheduled.getPublishStart();
        if (plannedPublishing && requestPublish) start += 3_600_000L;
        submitted.setPublishStart(start);
        var fields = new DocEditorFields();
        fields.setGroupDetails(groups.getGroup(10));
        fields.setRequestPublish(requestPublish);
        fields.setPublishAfterStart(publishAfterStart);
        submitted.setEditorFields(fields);
        fields.toDocDetails(submitted);

        submitted.getEditorFields().setSeoKeyphrases(List.of("autotest"));
        when(phrases.prepare(eq(submitted), eq(10), any())).thenReturn(List.of("autotest"));
        try (var events = mockStatic(WebjetEventPublisher.class); var access = mockStatic(PlannedAccess.class);
             var planning = mockStatic(PlannedChangesService.class);
             var facade = mockStatic(EditorFacade.class); var utils = mockStatic(EditorUtils.class);
             var cloud = mockStatic(CloudToolsForCore.class)) {
            access.when(PlannedAccess::enabled).thenReturn(plannedPublishing);
            planning.when(PlannedChangesService::getInstance).thenReturn(plans);
            utils.when(() -> EditorUtils.getCleanBody(anyString())).thenCallRealMethod();
            assertEquals(457, service.saveEditedDoc(submitted));
        }

        var saved = ArgumentCaptor.forClass(DocHistory.class);
        verify(history).saveAndFlush(saved.capture());
        var revision = saved.getValue();
        verify(phrases).sync(submitted, 10, List.of("autotest"));
        assertEquals(start, revision.getPublishStart());
        assertFalse(revision.getActual());
        assertEquals(requestPublish, revision.getPublicable());
        assertEquals(requestPublish, revision.isPublishAfterStart());
        assertEquals(requestPublish, fields.isPublishAfterStart());
        assertEquals(requestPublish && requiresApproval ? ",9," : null, revision.getAwaitingApprove());
        assertEquals(!requestPublish, scheduled.getPublicable());
        verify(history, times(requestPublish ? 1 : 0)).save(scheduled);
        assertEquals(!requestPublish, service.isPageSavedAsWorkVersion());
        verify(pages, never()).save(any());
    }

    /** A draft, approval request or future revision must not rename the live folder. */
    @ParameterizedTest
    @ValueSource(strings = {"draft", "approval", "scheduled", "publish", "sync-disabled"})
    void syncsFolderTitleOnlyOnPublication(String mode) {
        var pages = mock(DocDetailsRepository.class);
        var history = mock(DocHistoryRepository.class);
        var approval = mock(ApproveService.class);
        var service = editorForUpdate(pages, history, approval);
        when(approval.needApprove()).thenReturn(mode.equals("approval"));
        when(approval.getApproveUserIds()).thenReturn("9");
        when(history.saveAndFlush(any(DocHistory.class))).thenAnswer(call -> {
            DocHistory revision = call.getArgument(0);
            revision.setId(123L);
            if (mode.equals("approval")) assertEquals(",9,", revision.getAwaitingApprove());
            return revision;
        });
        DocDetails submitted = page(42, 10);
        submitted.setTitle("New title");
        submitted.setDocLink("/sample.html");
        submitted.setEditorFields(new DocEditorFields());
        submitted.getEditorFields().setRequestPublish(!mode.equals("draft"));
        submitted.setPublishAfterStart(mode.equals("scheduled"));
        if (submitted.isPublishAfterStart()) submitted.setPublishStart(System.currentTimeMillis() + 60000);

        submitted.getEditorFields().setSeoKeyphrases(List.of("autotest"));
        when(phrases.prepare(eq(submitted), eq(10), any())).thenReturn(List.of("autotest"));
        try (var events = mockStatic(WebjetEventPublisher.class); var access = mockStatic(PlannedAccess.class);
             var facade = mockStatic(EditorFacade.class); var utils = mockStatic(EditorUtils.class);
             var cloud = mockStatic(CloudToolsForCore.class); var groupService = mockStatic(GroupsService.class)) {
            utils.when(() -> EditorUtils.getCleanBody(anyString())).thenCallRealMethod();
            groupService.when(() -> GroupsService.canSyncTitle(42, 10)).thenReturn(!mode.equals("sync-disabled"));
            assertEquals(123, service.saveEditedDoc(submitted));
            boolean publish = mode.equals("publish") || mode.equals("sync-disabled");
            verify(pages, times(publish ? 1 : 0)).save(submitted);
            verify(phrases).sync(submitted, 10, List.of("autotest"));
            docAccess.verify(() -> DocDB.changeGroupTitle(10, 42, "New title"), times(mode.equals("publish") ? 1 : 0));
            assertEquals(mode.equals("publish"), service.isForceReload());
        }
    }

    /** Publishing template content refreshes the templates once, including under a language root. */
    @ParameterizedTest
    @CsvSource({
        "/Slovensky/System/Footer, /sk/system/footer.html, true, 1",
        "/System/Footer, /system/footer.html, true, 1",
        "/System/Footer, /system/footer.html, false, 0",
        "/Footer, /system/footer.html, true, 1",
        "/System, /footer.html, true, 1",
        "/Slovensky/system, /footer.html, true, 1",
        "/Slovensky/Systems/Footer, /sk/systems/footer.html, true, 0"
    })
    void refreshesTemplatesOnPublication(String path, String url, boolean publish, int refreshes) {
        var history = mock(DocHistoryRepository.class);
        var service = editorForUpdate(mock(DocDetailsRepository.class), history, mock(ApproveService.class));
        var revision = new DocHistory();
        revision.setId(123L);
        when(history.saveAndFlush(any())).thenReturn(revision);
        var folder = groups.getGroup(10);
        folder.setFullPath(path);
        var submitted = page(42, 10);
        submitted.setGenerateUrlFromTitle(false);
        submitted.setVirtualPath(url);
        submitted.setDocLink(url);
        submitted.setEditorFields(new DocEditorFields());
        submitted.getEditorFields().setGroupDetails(folder);
        submitted.getEditorFields().setRequestPublish(publish);
        doReturn(submitted).when(service).getDoc(42, 123);
        var facade = new EditorFacade(service, mock(MultigroupService.class), null, null, new MockHttpServletRequest());

        try (var events = mockStatic(WebjetEventPublisher.class); var access = mockStatic(PlannedAccess.class);
             var utils = mockStatic(EditorUtils.class); var cloud = mockStatic(CloudToolsForCore.class);
             var templates = mockStatic(TemplatesDB.class); var sync = mockStatic(GroupsService.class);
             var responseFields = mockConstruction(DocEditorFields.class)) {
            templates.when(() -> TemplatesDB.isTemplatePage(anyInt(), anyString())).thenCallRealMethod();
            utils.when(() -> EditorUtils.getCleanBody(anyString())).thenCallRealMethod();
            facade.save(submitted);
            templates.verify(() -> TemplatesDB.getInstance(true), times(refreshes));
        }
    }

    /** A proposed move must not make an existing page the destination's landing page before publication. */
    @ParameterizedTest
    @CsvSource({"42, draft, -1, -1", "42, approval, -1, -1", "42, scheduled, -1, -1",
                "42, publish, -1, 42", "42, publish, 60, 60", "-1, draft, -1, 43", "-1, publish, -1, 43"})
    void assignsDefaultPageOnlyOnInsertOrPublication(int docId, String mode, int initialDefault, int expectedDefault) {
        var pages = mock(DocDetailsRepository.class);
        var history = mock(DocHistoryRepository.class);
        var approval = mock(ApproveService.class);
        var service = editorForUpdate(pages, history, approval);
        when(user.getEditableGroups(true)).thenReturn("10,25");
        when(approval.needApprove()).thenReturn(mode.equals("approval"));
        when(approval.getApproveUserIds()).thenReturn("9");
        var folder = groups.getGroup(25);
        folder.setFullPath("/Target");
        folder.setDefaultDocId(initialDefault);
        when(documents.getBasicDocDetails(60, false)).thenReturn(page(60, 25));
        var saved = page(docId < 1 ? 43 : docId, 25);
        when(pages.save(any())).thenReturn(saved);
        when(history.saveAndFlush(any(DocHistory.class))).thenAnswer(call -> {
            DocHistory revision = call.getArgument(0);
            assertEquals(25, revision.getGroupId());
            revision.setId(123L);
            return revision;
        });
        doReturn(saved).when(service).getDoc(saved.getDocId(), 123);
        var request = new MockHttpServletRequest();
        var facade = new EditorFacade(service, new MultigroupService(request, service), mock(MediaService.class), null, request);
        var submitted = page(docId, 10);
        submitted.setDocLink("/sample.html");
        var fields = new DocEditorFields();
        fields.setGroupDetails(folder);
        fields.setRequestPublish(!mode.equals("draft"));
        fields.setPublishAfterStart(mode.equals("scheduled"));
        if (fields.isPublishAfterStart()) submitted.setPublishStart(System.currentTimeMillis() + 60000);
        submitted.setEditorFields(fields);

        try (var events = mockStatic(WebjetEventPublisher.class); var access = mockStatic(PlannedAccess.class);
             var flags = mockStatic(EditorFacade.class); var utils = mockStatic(EditorUtils.class);
             var cloud = mockStatic(CloudToolsForCore.class); var groupService = mockStatic(GroupsService.class);
             var responseFields = mockConstruction(DocEditorFields.class)) {
            utils.when(() -> EditorUtils.getCleanBody(anyString())).thenCallRealMethod();
            facade.save(submitted);
            verify(pages, times(docId < 1 || mode.equals("publish") ? 1 : 0)).save(submitted);
            assertEquals(expectedDefault, folder.getDefaultDocId());
            verify(groups, times(initialDefault == expectedDefault ? 0 : 1)).setGroup(folder, true, true);
        }
    }

    /** A new draft can be stored without history. Approval and scheduled publication always need a revision. */
    @ParameterizedTest
    @CsvSource({"42, publish, true", "42, draft, false", "42, approval, false", "42, scheduled, false",
                "-1, publish, true", "-1, draft, true", "-1, approval, false", "-1, scheduled, false"})
    void savesPagesWithoutHistory(int docId, String mode, boolean shouldSave) {
        constants.when(() -> Constants.getBoolean("editorDisableHistory")).thenReturn(true);
        var pages = mock(DocDetailsRepository.class);
        var history = mock(DocHistoryRepository.class);
        var approval = mock(ApproveService.class);
        var service = editorForUpdate(pages, history, approval);
        when(approval.needApprove()).thenReturn(mode.equals("approval"));
        if (docId < 1) when(pages.save(any(DocDetails.class))).thenReturn(original);
        DocDetails submitted = page(docId, 10);
        submitted.setAvailable(true);
        submitted.setDocLink("/sample.html");
        submitted.setEditorFields(new DocEditorFields());
        submitted.getEditorFields().setRequestPublish(!mode.equals("draft"));
        submitted.setPublishAfterStart(mode.equals("scheduled"));
        if (submitted.isPublishAfterStart()) submitted.setPublishStart(System.currentTimeMillis() + 60000);

        submitted.getEditorFields().setSeoKeyphrases(List.of("autotest"));
        when(phrases.prepare(eq(submitted), eq(10), any())).thenReturn(List.of("autotest"));
        try (var events = mockStatic(WebjetEventPublisher.class); var access = mockStatic(PlannedAccess.class);
             var facade = mockStatic(EditorFacade.class); var utils = mockStatic(EditorUtils.class);
             var cloud = mockStatic(CloudToolsForCore.class); var groupService = mockStatic(GroupsService.class)) {
            utils.when(() -> EditorUtils.getCleanBody(anyString())).thenCallRealMethod();
            if (!shouldSave) {
                var error = assertThrows(ResponseStatusException.class, () -> service.saveEditedDoc(submitted));
                assertEquals(400, error.getStatusCode().value());
                assertEquals("editor.historyRequired", error.getReason());
                verify(pages, never()).save(any());
                verify(phrases, never()).sync(any(), anyInt(), any());
                verify(approval, never()).sendEmails(any(), anyInt(), any());
            } else {
                service.saveEditedDoc(submitted);
                verify(pages).save(submitted);
                verify(phrases).sync(argThat(doc -> doc.getDocId() > 0), eq(10), eq(List.of("autotest")));
                assertEquals(mode.equals("publish"), submitted.isAvailable());
            }
            verifyNoInteractions(history, definitions);
            assertEquals(shouldSave && mode.equals("draft"), service.isPageSavedAsWorkVersion());
        }
    }

    /** A folder can use a shared template but cannot make an unrelated or restricted page a template. */
    @ParameterizedTest
    @CsvSource({"10, true, true, true", "26, true, true, false", "999, true, true, false",
                "10, false, true, false", "10, true, false, false"})
    void copiesOnlyEligibleNewPageTemplates(int templatesGroupId, boolean available, boolean canAccess, boolean copied) {
        EditorService service = spy(editor);
        doReturn(groups.getGroup(templatesGroupId)).when(groups).getTemplatesGroup();
        constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(true);
        docAccess.when(() -> DocDB.canAccess(original, user, true)).thenReturn(canAccess);
        GroupDetails folder = groups.getGroup(25);
        folder.setTempId(4);
        folder.setNewPageDocIdTemplate(1);
        original.setDocId(1);
        original.setAvailable(available);
        original.setData("<section>Template content</section>");
        original.setSyncId(500);
        original.setSyncStatus(2);
        doReturn(original).when(service).getDoc(1, -1);
        doReturn(false).when(service).setSortPriority(any(), any());
        try (var defaults = mockStatic(WebpagesService.class); var facade = mockStatic(EditorFacade.class)) {
            DocDetails page = service.prepareNewDocForEditor(-1, folder);
            assertEquals(-1, page.getDocId());
            assertEquals(25, page.getGroupId());
            assertEquals(4, page.getTempId());
            assertEquals(copied ? original.getData() : "<p>&nbsp;</p>", page.getData());
            assertEquals(0, page.getSyncId());
            assertEquals(0, page.getSyncStatus());
            assertEquals(1, original.getDocId());
            assertEquals(10, original.getGroupId());
            assertEquals(500, original.getSyncId());
            assertEquals(2, original.getSyncStatus());
        }
    }

    /** Preparing a named-tool page leaves temporary media and the open editor's preview domain intact. */
    @Test
    void preparingPagePreservesOpenEditor() {
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute("preview.editorDomainName", "original.example");
        groups.getGroup(25).setDomainName("folder.example");
        var saves = mock(EditorService.class);
        DocDetails defaults = page(-1, 25);
        defaults.setEditorFields(new DocEditorFields());
        when(saves.prepareNewDocForEditor(-1, groups.getGroup(25))).thenReturn(defaults);
        var media = mock(MediaService.class);
        var facade = new EditorFacade(saves, null, media, null, request);
        try (var tools = mockStatic(AiToolService.class)) {
            tools.when(() -> AiToolService.isToolRequest(request, WebpagesRestController.class)).thenReturn(true);
            facade.getDocForEditor(-1, -1, 25);
            assertFalse(defaults.getEditorFields().isRequestPublish());
            verifyNoInteractions(media);
            assertEquals("original.example", request.getSession().getAttribute("preview.editorDomainName"));
        }
        facade.getDocForEditor(-1, -1, 25);
        verify(media).deleteTempMedia();
        assertEquals("folder.example", request.getSession().getAttribute("preview.editorDomainName"));
    }

    /** A second request by the same editor must submit a new page in the same folder for approval. */
    @Test
    void folderApprovalDoesNotCarryOverToTheNextRequest() {
        var pages = mock(DocDetailsRepository.class);
        var history = mock(DocHistoryRepository.class);
        var approval = mock(ApproveService.class);
        var service = editorForUpdate(pages, history, approval);
        when(approval.needApprove()).thenReturn(true);
        when(approval.getApproveUserIds()).thenReturn("9");
        when(pages.save(any())).thenReturn(page(43, 10));
        when(history.saveAndFlush(any(DocHistory.class))).thenAnswer(call -> {
            DocHistory revision = call.getArgument(0);
            revision.setId(123L);
            return revision;
        });
        var submitted = page(-1, 10);
        submitted.setDocLink("/sample.html");
        submitted.setAvailable(true);
        submitted.setEditorFields(new DocEditorFields());
        submitted.getEditorFields().setRequestPublish(true);

        var previous = SetCharacterEncodingFilter.getCurrentRequestBean();
        try (var events = mockStatic(WebjetEventPublisher.class); var access = mockStatic(PlannedAccess.class);
             var utils = mockStatic(EditorUtils.class); var cloud = mockStatic(CloudToolsForCore.class)) {
            utils.when(() -> EditorUtils.getCleanBody(anyString())).thenCallRealMethod();
            startEditorRequest();
            EditorFacade.setSkipApproving(10);
            assertTrue(EditorFacade.isSkipApproving(10));
            assertFalse(EditorFacade.isSkipApproving(25));

            startEditorRequest();
            service.saveEditedDoc(submitted);

            var revision = ArgumentCaptor.forClass(DocHistory.class);
            verify(history).saveAndFlush(revision.capture());
            assertEquals(",9,", revision.getValue().getAwaitingApprove());
            assertFalse(submitted.isAvailable());
            assertFalse(service.isPageSavedToPublic());
        } finally {
            SetCharacterEncodingFilter.setCurrentRequestBean(previous);
        }
    }

    /** A later save in the same request needs its own approval, even when default page creation failed. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void defaultPageApprovalEndsWithCreation(boolean saveFails) {
        var folder = groups.getGroup(10);
        folder.setGroupName("News");
        folder.setFullPath("/News");
        var saves = mock(EditorService.class);
        var multigroup = mock(MultigroupService.class);
        var facade = new EditorFacade(saves, multigroup, null, null, new MockHttpServletRequest());
        var defaultPage = stubNewPageSave(saves, folder, 82);
        when(saves.prepareNewDocForEditor(-1, folder)).thenReturn(defaultPage);
        var previous = SetCharacterEncodingFilter.getCurrentRequestBean();
        try (var responseFields = mockConstruction(DocEditorFields.class)) {
            startEditorRequest();
            EditorFacade.setSkipApproving(10);
            if (saveFails) {
                doThrow(new IllegalStateException()).when(saves).saveEditedDoc(defaultPage);
                assertThrows(IllegalStateException.class, () -> facade.createEmptyWebPage(folder, null));
            } else {
                assertEquals(82, facade.createEmptyWebPage(folder, null).getDocId());
                verify(multigroup).setDefaultDocId(10, 82, false);
            }
            assertFalse(EditorFacade.isSkipApproving(10));
        } finally {
            SetCharacterEncodingFilter.setCurrentRequestBean(previous);
        }
    }

    private void startEditorRequest() {
        var request = new RequestBean();
        request.setUserId(user.getUserId());
        SetCharacterEncodingFilter.setCurrentRequestBean(request);
    }

    /** A folder's default page leaves temporary attachments for the editor who added them to a new page. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void folderPageLeavesMediaForDraft(boolean folderTool) {
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute(Constants.USER_KEY, user);
        var saves = mock(EditorService.class);
        var facade = new EditorFacade(saves, mock(MultigroupService.class), new MediaService(null, request), null, request);
        GroupDetails folder = groups.getGroup(26);
        folder.setGroupName("Archive");
        folder.setFullPath("/Archive");
        groups.getGroup(25).setFullPath("/News");
        DocDetails draft = stubNewPageSave(saves, groups.getGroup(25), 81);
        DocDetails folderPage = stubNewPageSave(saves, folder, 82);
        when(saves.prepareNewDocForEditor(-1, folder)).thenReturn(folderPage);

        Media attachment = new Media();
        attachment.setMediaFkTableName("documents_temp");
        attachment.setMediaFkId(user.getUserId());
        try (var approval = mockStatic(EditorFacade.class); var responseFields = mockConstruction(DocEditorFields.class);
                var mediaRows = mockStatic(MediaDB.class); var mediaWrites = mockConstruction(MediaDB.class)) {
            mediaRows.when(() -> MediaDB.getMedia(request.getSession(), "documents_temp", user.getUserId(), null, 0, false))
                .thenReturn(List.of(attachment));

            try (var tools = mockStatic(AiToolService.class)) {
                tools.when(() -> AiToolService.isToolRequest(request, GroupsRestController.class)).thenReturn(folderTool);
                assertEquals(82, facade.createEmptyWebPage(folder, null).getDocId());
            }
            mediaRows.verifyNoInteractions();

            assertEquals(81, facade.save(draft).getDocId());
            assertEquals("documents", attachment.getMediaFkTableName());
            assertEquals(81, attachment.getMediaFkId());
            verify(mediaWrites.constructed().get(0)).save(attachment);
        }
    }

    /** The incomplete editor payload from a draft create is rejected before touching the editor or media. */
    @Test
    void rejectsMissingEditorDestinationBeforeSaving() {
        EditorService saves = mock(EditorService.class);
        EditorFacade facade = new EditorFacade(saves, null, null, null, null);
        DocDetails doc = page(-1, 25);
        for (DocEditorFields fields : new DocEditorFields[] {null, new DocEditorFields()}) {
            doc.setEditorFields(fields);
            assertEquals(400, assertThrows(ResponseStatusException.class, () -> facade.save(doc)).getStatusCode().value());
        }
        verifyNoInteractions(saves);
    }

    /** A new editor page reaches JPA without its temporary ID and uses the ID from that insert. */
    @Test
    void persistsNewPageWithGeneratedId() {
        DocDetails draft = page(-1, 25);
        var pages = mock(DocDetailsRepository.class);
        ReflectionTestUtils.setField(editor, "docRepo", pages);
        when(pages.save(draft)).thenAnswer(call -> {
            assertEquals(0, draft.getDocId());
            return page(88, 25);
        });
        ReflectionTestUtils.invokeMethod(editor, "docSave", draft, true, mock(DebugTimer.class));
        assertEquals(88, draft.getDocId());
        verify(pages).save(draft);
        verifyNoMoreInteractions(pages);
    }

    /** A page-specific grant authorizes editing in place, but not moving into another restricted folder. */
    @Test
    void separatesPageGrantsFromDestinationPermissions() {
        when(user.getEditablePages()).thenReturn("42");
        assertDoesNotThrow(() -> editor.checkSavePermissions(user, page(42, 10)));
        assertDoesNotThrow(() -> editor.checkSavePermissions(user, page(42, 25)));
        original.setGroupId(25);
        assertThrows(RuntimeException.class, () -> editor.checkSavePermissions(user, page(42, 10)));
    }

    /** Inherited folder grants still allow ordinary edits and moves between permitted folders. */
    @Test
    void preservesInheritedFolderPermissions() {
        original.setGroupId(26);
        assertDoesNotThrow(() -> editor.checkSavePermissions(user, page(42, 26)));
        assertDoesNotThrow(() -> editor.checkSavePermissions(user, page(42, 25)));
    }

    /** Moving into Trash or its subfolders must go through deletion even when the editor may delete pages. */
    @ParameterizedTest
    @CsvSource({"25,true", "26,false"})
    void rejectsMovesIntoTrash(int groupId, boolean deleteDisabled) {
        when(user.getEditableGroups(true)).thenReturn("10,25");
        when(user.isDisabledItem("deletePage")).thenReturn(deleteDisabled);
        when(groups.isInTrash(groupId)).thenReturn(true);
        var error = assertThrows(ResponseStatusException.class, () -> editor.checkSavePermissions(user, page(42, groupId)));
        assertEquals(400, error.getStatusCode().value());
    }

    /** Creation checks a real destination; empty and nonexistent IDs cannot use the legacy group fallback. */
    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 999})
    void rejectsInvalidDestination(int groupId) {
        when(user.getEditablePages()).thenReturn("42");
        assertThrows(RuntimeException.class, () -> editor.checkSavePermissions(user, page(42, groupId)));
        assertThrows(RuntimeException.class, () -> editor.checkSavePermissions(user, page(-1, groupId)));
    }

    /** Creation and page-save permissions remain separate. */
    @Test
    void preservesOperationPermissionsAndRejectsMissingPages() {
        assertDoesNotThrow(() -> editor.checkSavePermissions(user, page(-1, 25)));
        when(user.isDisabledItem("addPage")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> editor.checkSavePermissions(user, page(-1, 25)));
        when(user.isDisabledItem("pageSave")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> editor.checkSavePermissions(user, page(42, 25)));
        when(user.isDisabledItem("pageSave")).thenReturn(false);
        assertThrows(RuntimeException.class, () -> editor.checkSavePermissions(user, page(999, 25)));
        assertThrows(RuntimeException.class, () -> editor.checkSavePermissions(null, page(42, 25)));
    }

    /** A submitted access-group change cannot bypass the stored page's access restrictions. */
    @Test
    void checksStoredAccessGroups() {
        original.setGroupId(25);
        original.setPasswordProtected("99");
        DocDetails submitted = page(42, 25);
        constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(true);
        docAccess.when(() -> DocDB.canAccess(submitted, user, true)).thenReturn(true);
        assertThrows(RuntimeException.class, () -> editor.checkSavePermissions(user, submitted));
        docAccess.verify(() -> DocDB.canAccess(original, user, true));
    }

    /** Editing a linked master via an authorized copy retains the established multigroup permission. */
    @Test
    void preservesLinkedPageEditingWithoutAllowingUnauthorizedMoves() {
        MultigroupMapping mapping = new MultigroupMapping();
        mapping.setDocId(43);
        mappings.when(() -> MultigroupMappingDB.getSlaveMappings(42)).thenReturn(List.of(mapping));
        when(documents.getBasicDocDetails(43, true)).thenReturn(page(43, 25));
        assertDoesNotThrow(() -> editor.checkSavePermissions(user, page(42, 10)));
        assertThrows(RuntimeException.class, () -> editor.checkSavePermissions(user, page(42, 999)));
    }

    /** REST access uses stored scope in both deployment modes and does not require save permission for reading. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void checksRestAccessAgainstStoredPage(boolean cloud) {
        var controller = mock(WebpagesRestController.class, CALLS_REAL_METHODS);
        var folders = mock(GroupsRestController.class, CALLS_REAL_METHODS);
        doReturn(user).when(controller).getUser();
        doReturn(user).when(folders).getUser();
        when(documents.getBasicDocDetails(42, false)).thenReturn(original);
        when(documents.getBasicDocDetails(43, false)).thenReturn(page(43, 10));
        when(user.getEditablePages()).thenReturn("43");
        try (var deployment = mockStatic(InitServlet.class)) {
            deployment.when(InitServlet::isTypeCloud).thenReturn(cloud);
            groups.getGroup(10).setDomainName(CloudToolsForCore.getDomainName());
            assertFalse(controller.checkItemPerms(page(42, 25), 42L));
            assertFalse(controller.checkItemPerms(page(999, 25), 999L));
            assertFalse(controller.exists(42));
            assertHiddenLocation(controller.parentGroups(42));
            assertFalse(folders.exists(10));
            for (int id : List.of(-1, 0, 999)) {
                assertFalse(controller.exists(id));
                assertHiddenLocation(controller.parentGroups(id));
                assertFalse(folders.exists(id));
            }
            assertEquals(!cloud, controller.exists(43));
            original.setGroupId(25);
            groups.getGroup(25).setDomainName(CloudToolsForCore.getDomainName());
            when(user.isDisabledItem("pageSave")).thenReturn(true);
            assertTrue(controller.checkItemPerms(page(42, 10), 42L));
            assertTrue(controller.exists(42));
            assertTrue(folders.exists(25));
            groups.getGroup(25).setDomainName("other.example");
            assertEquals(!cloud, controller.exists(42));
            assertEquals(!cloud, folders.exists(25));
            if (cloud) assertHiddenLocation(controller.parentGroups(42));
        }
    }

    /** The tree receives the full path for an accessible page, including across domains outside MultiWeb. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void returnsAccessiblePageLocation(boolean cloud) {
        var controller = mock(WebpagesRestController.class, CALLS_REAL_METHODS);
        doReturn(user).when(controller).getUser();
        GroupDetails parent = groups.getGroup(25);
        GroupDetails folder = groups.getGroup(26);
        parent.setFullPath("/News");
        folder.setFullPath("/News/Local");
        when(documents.getBasicDocDetails(42, false)).thenReturn(page(42, 26));
        when(groups.getParentGroups(26)).thenReturn(List.of(folder, parent));
        constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
        try (var deployment = mockStatic(InitServlet.class); var translations = mockStatic(Prop.class)) {
            deployment.when(InitServlet::isTypeCloud).thenReturn(cloud);
            Prop prop = mock(Prop.class);
            translations.when(() -> Prop.getInstance(nullable(String.class))).thenReturn(prop);
            when(prop.getText("config.trash_dir")).thenReturn("/Trash");
            String domain = cloud ? CloudToolsForCore.getDomainName() : "other.example";
            folder.setDomainName(domain);
            ParentGroupsResult location = controller.parentGroups(42);
            assertTrue(location.isFound());
            assertEquals(domain, location.getDomain());
            assertEquals(List.of(25, 26), location.getParents());
            assertEquals(ParentGroupsResult.JsTreeTab.FOLDER, location.getTab());
        }
    }

    /** Filtered folder searches return only editable direct children of the requested parent. */
    @ParameterizedTest
    @CsvSource({"8,,true", ",8,true", "8,8,true", "8,9,false", "9,8,false"})
    void searchesOnlyAccessibleChildren(String tempId, String userGroupId, boolean matches) {
        var candidates = List.of(groups.getGroup(10), groups.getGroup(25), groups.getGroup(26));
        for (GroupDetails folder : candidates) {
            folder.setParentGroupId(folder.getGroupId() == 26 ? 25 : 1);
            folder.setTempId(8);
            folder.setPasswordProtected("8");
        }
        when(groups.getGroupsAll()).thenReturn(candidates);
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute(Constants.USER_KEY, user);
        request.setParameter("groupId", "1");
        if (tempId != null) request.setParameter("tempId", tempId);
        if (userGroupId != null) request.setParameter("userGroupId", userGroupId);
        var controller = new GroupsRestController(null, null, null, null, null);
        controller.setRequest(request);
        try (var tools = mockStatic(AiToolService.class); var translations = mockStatic(Prop.class)) {
            tools.when(() -> AiToolService.isToolRequest(request, GroupsRestController.class)).thenReturn(true);
            assertEquals(matches ? List.of(groups.getGroup(25)) : List.of(), controller.getAllItems(Pageable.unpaged()).getContent());
        }
    }

    /** Category creation reaches the action handler without a selected product, but still requires a user. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void dispatchesCategoryCreationWithoutSelectedProduct(boolean cloud) {
        try (var deployment = mockStatic(InitServlet.class);
                var products = mockStatic(ProductListService.class)) {
            deployment.when(InitServlet::isTypeCloud).thenReturn(cloud);
            EditorFacade facade = mock(EditorFacade.class);
            ProductListRestController controller = spy(new ProductListRestController(mock(DocDetailsRepository.class), facade, null));
            doReturn(user).when(controller).getUser();
            Prop prop = mock(Prop.class);
            when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
            doReturn(prop).when(controller).getProp();
            String customData = "{\"groupId\":\"25\",\"newGroupName\":\"autotest category\"}";
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setParameter("customData", customData);
            doReturn(request).when(controller).getRequest();
            products.when(() -> ProductListService.addProductGroup(user, customData, facade))
                .thenReturn(ProductListService.AddingStatus.SUCCESS);

            var response = controller.action("addProductGroup", new Long[] {-1L});
            assertNotNull(response.getBody());
            assertNull(response.getBody().getError());

            doReturn(null).when(controller).getUser();
            assertThrows(ConstraintViolationException.class,
                () -> controller.action("addProductGroup", new Long[] {-1L}));
            products.verify(() -> ProductListService.addProductGroup(user, customData, facade));
            products.verifyNoMoreInteractions();
            verify(controller, never()).getOneItem(anyLong());
        }
    }

    /** Only the no-selection sentinel may omit a record; missing records and users remain unauthorized. */
    @Test
    void rejectsMissingRecordsAndUsers() {
        WebpagesDatatable controller = mock(WebpagesDatatable.class, CALLS_REAL_METHODS);
        doReturn(user).when(controller).getUser();
        for (Long id : new Long[] {null, -2L, 0L, 42L, 999L}) {
            assertFalse(controller.checkItemPerms(null, id));
        }
        doReturn(null).when(controller).getUser();
        assertFalse(controller.checkItemPerms(null, -1L));
        assertFalse(controller.checkItemPerms(page(-1, 25), -1L));
        assertFalse(controller.checkItemPerms(page(42, 25), 42L));
    }

    /** Modules sharing the page editor retain their own entry permissions without menuWebpages. */
    @ParameterizedTest
    @ValueSource(strings = {"menuWebpages", "cmp_blog", "cmp_blog_admin", "cmp_news", "cmp_abtesting", "cmp_basket"})
    void preservesSharedEditorModulePermissions(String permission) {
        constants.when(() -> Constants.getString("webpagesFunctionsPerms"))
            .thenReturn("menuWebpages|cmp_blog|cmp_blog_admin|cmp_news|cmp_abtesting|cmp_basket");
        when(user.isEnabledItem(anyString())).thenReturn(false);
        original.setGroupId(25);
        assertFalse(EditorService.hasPagePermission(user, original));
        when(user.isEnabledItem(permission)).thenReturn(true);
        assertTrue(EditorService.hasPagePermission(user, original));
        assertDoesNotThrow(() -> editor.checkSavePermissions(user, page(42, 25)));

        // Product imports resubmit the loaded fields, including any empty phrase list.
        var fields = new DocEditorFields();
        editor.loadKeyphrases(original, fields);
        verify(phrases, "menuWebpages".equals(permission) ? times(1) : never()).load(original, fields);
    }

    private static void assertHiddenLocation(ParentGroupsResult location) {
        assertFalse(location.isFound());
        assertNull(location.getDomain());
        assertNull(location.getParents());
        assertNull(location.getTab());
    }

    private static DocDetails stubNewPageSave(EditorService saves, GroupDetails folder, int savedId) {
        DocDetails doc = page(-1, folder.getGroupId());
        DocEditorFields fields = new DocEditorFields();
        fields.setGroupDetails(folder);
        doc.setEditorFields(fields);
        when(saves.saveEditedDoc(doc)).thenAnswer(call -> {
            doc.setDocId(savedId);
            return -1;
        });
        when(saves.getDoc(savedId, -1)).thenReturn(doc);
        return doc;
    }

    private static DocDetails page(int id, int groupId) {
        DocDetails doc = new DocDetails();
        doc.setDocId(id);
        doc.setGroupId(groupId);
        doc.setTitle("autotest original");
        doc.setData("<p>autotest original content</p>");
        return doc;
    }
}
