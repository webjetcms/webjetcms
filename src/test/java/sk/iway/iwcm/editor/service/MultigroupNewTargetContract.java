package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.components.seo.rest.PageKeywordsService;
import sk.iway.iwcm.*;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.components.structuremirroring.DocMirroringServiceV9;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.doc.attributes.jpa.DocAtrDefEntity;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Real facade/multigroup decisions with isolated legacy writes, also exercised with committed storage. */
abstract class MultigroupNewTargetContract {
    private static final List<AutoCloseable> isolation = new ArrayList<>();
    private static MockedStatic<Constants> constants;
    private static MockedStatic<DocDB> docs;
    private static MockedStatic<GroupsDB> folders;
    private static MockedStatic<MultigroupMappingDB> mappings;
    private static MockedStatic<UsersDB> users;
    private static MockedStatic<DocMirroringServiceV9> mirroring;
    private static MockedStatic<WebjetEventPublisher> events;
    private static MockedStatic<SendMail> mail;
    private static MockedStatic<Adminlog> audit;
    private static MockedStatic<TemplatesDB> templates;
    private DocDB cache;
    private GroupsDB groups;
    private Identity actor;
    private EditorService editor;
    private MediaService media;
    private MultigroupService multigroup;
    private EditorFacade facade;
    private MockHttpServletRequest request;

    protected abstract void openStore();
    protected abstract void closeStore();
    protected abstract List<DocDetails> pages();
    protected abstract void savePage(DocDetails page);
    protected abstract void deletePage(int id);
    protected abstract List<Integer> slaveIds(int masterId);
    protected abstract int masterId(int id);
    protected abstract void removeMapping(int docId);
    protected abstract void addMapping(int id, int masterId, boolean redirect);
    protected abstract boolean redirect(int id);
    protected abstract int defaultPage(int groupId);
    protected abstract void setDefaultPage(int groupId, int docId);
    protected abstract void saveAttributes(int docId);
    protected abstract Map<String, String> snapshot();

    /** Install all fallback and bootstrap blockers before an integration subclass creates its factory. */
    @BeforeAll
    static void isolateRuntime() {
        isolation.add(mockStatic(DBPool.class, call -> {
            throw new AssertionError("Default DBPool forbidden: " + call.getMethod().getName());
        }));
        constants = mockStatic(Constants.class); isolation.add(constants);
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f011-dummy");
        isolation.add(mockStatic(InitServlet.class));
        audit = mockStatic(Adminlog.class); isolation.add(audit);
        docs = mockStatic(DocDB.class); isolation.add(docs);
        folders = mockStatic(GroupsDB.class); isolation.add(folders);
        users = mockStatic(UsersDB.class); isolation.add(users);
        mappings = mockStatic(MultigroupMappingDB.class); isolation.add(mappings);
        mirroring = mockStatic(DocMirroringServiceV9.class); isolation.add(mirroring);
        events = mockStatic(WebjetEventPublisher.class); isolation.add(events);
        mail = mockStatic(SendMail.class); isolation.add(mail);
        isolation.add(mockStatic(PlannedAccess.class));
        templates = mockStatic(TemplatesDB.class); isolation.add(templates);
        isolation.add(mockStatic(GroupsService.class));
        isolation.add(mockStatic(EditorFacade.class));
    }

    @AfterAll
    static void releaseRuntime() throws Exception {
        for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        isolation.clear();
    }

    @BeforeEach
    void setUp() {
        docs.reset(); folders.reset(); users.reset(); mappings.reset(); mirroring.reset(); events.reset(); mail.reset(); audit.reset(); templates.reset();
        constants.when(() -> Constants.getString("webpagesFunctionsPerms")).thenReturn("menuWebpages|cmp_news");
        cache = mock(DocDB.class);
        groups = mock(GroupsDB.class);
        docs.when(DocDB::getInstance).thenReturn(cache);
        docs.when(() -> DocDB.getInstance(true)).thenReturn(cache);
        folders.when(GroupsDB::getInstance).thenReturn(groups);
        folders.when(() -> GroupsDB.isGroupEditable(any(), anyInt())).thenCallRealMethod();
        users.when(() -> UsersDB.checkUserPerms(any(), anyString())).thenCallRealMethod();
        actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(42);
        when(actor.getEditableGroups(true)).thenReturn("11");
        when(actor.getEditablePages()).thenReturn("");
        when(actor.isEnabledItem("menuWebpages")).thenReturn(true);
        users.when(() -> UsersDB.getCurrentUser(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(actor);
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        editor = spy(new EditorService());
        ReflectionTestUtils.setField(editor, "pageKeywords", mock(PageKeywordsService.class));
        ReflectionTestUtils.setField(editor, "currentUser", actor);
        ReflectionTestUtils.setField(editor, "docDB", cache);
        ReflectionTestUtils.setField(editor, "groupsDB", groups);
        ReflectionTestUtils.setField(editor, "prop", prop);
        openStore();
        when(groups.getGroup(anyInt())).thenAnswer(call -> {
            int id = call.getArgument(0);
            if (!List.of(11, 22, 23, 33, 44).contains(id)) return null;
            GroupDetails group = folder(id);
            group.setDefaultDocId(defaultPage(id));
            return group;
        });
        when(groups.getParents(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) == 23 ? "33,0" : "0");
        doAnswer(call -> {
            GroupDetails group = call.getArgument(0);
            setDefaultPage(group.getGroupId(), group.getDefaultDocId());
            return true;
        }).when(groups).setGroup(any(), eq(true), anyBoolean());
        when(cache.getBasicDocDetails(anyInt(), anyBoolean())).thenAnswer(call -> findPage(call.getArgument(0)));
        when(cache.getDoc(anyInt(), eq(-1), anyBoolean())).thenAnswer(call -> findPage(call.getArgument(0)));
        mappings.when(() -> MultigroupMappingDB.getSlaveDocIds(anyInt())).thenAnswer(call -> slaveIds(call.getArgument(0)));
        mappings.when(() -> MultigroupMappingDB.getMasterDocId(anyInt())).thenAnswer(call -> masterId(call.getArgument(0)));
        mappings.when(() -> MultigroupMappingDB.getSlaveMappings(anyInt())).thenAnswer(call ->
            slaveIds(call.getArgument(0)).stream().map(id -> {
                MultigroupMapping link = new MultigroupMapping(); link.setDocId(id); return link;
            }).toList());
        mappings.when(() -> MultigroupMappingDB.deleteSlaves(anyInt())).thenAnswer(call -> {
            slaveIds(call.getArgument(0)).forEach(this::removeMapping);
            return null;
        });
        mappings.when(() -> MultigroupMappingDB.deleteSlaveDocFromMapping(anyInt())).thenAnswer(call -> {
            removeMapping(call.getArgument(0));
            return null;
        });
        mappings.when(() -> MultigroupMappingDB.newMultigroupMapping(anyInt(), anyInt(), anyBoolean())).thenAnswer(call -> {
            addMapping(call.getArgument(0), call.getArgument(1), call.getArgument(2)); return null;
        });
        docs.when(() -> DocDB.saveDoc(any())).thenAnswer(call -> { savePage(call.getArgument(0)); return true; });
        docs.when(() -> DocDB.deleteDoc(anyInt(), any(), eq(false))).thenAnswer(call -> { deletePage(call.getArgument(0)); return true; });
        // Only the caller and multigroup decision are under test; the full main-save workflow is a double.
        doAnswer(call -> {
            DocDetails page = call.getArgument(0);
            editor.checkSavePermissions(actor, page);
            savePage(page);
            return -1;
        }).when(editor).saveEditedDoc(any());
        doAnswer(call -> findPage(call.getArgument(0))).when(editor).getDoc(anyInt(), anyInt());
        doAnswer(call -> { saveAttributes(call.<DocDetails>getArgument(0).getDocId()); return null; })
            .when(editor).saveAttrs(any(), any(), anyBoolean());
        media = mock(MediaService.class);
        request = new MockHttpServletRequest();
        request.setServerName("dummy.example.invalid");
        multigroup = new MultigroupService(request, editor);
        facade = new EditorFacade(editor, multigroup, media, mock(GroupsService.class), request);
    }

    @AfterEach
    void tearDown() { closeStore(); }

    static Stream<Arguments> deniedCases() {
        return Stream.of("foreign", "mixed-first", "mixed-last", "missing", "zero", "negative", "null-entry",
            "page-grant", "via-slave", "new-master", "spoofed-folder", "missing-old-copy")
            .flatMap(mode -> Stream.of(Arguments.of(mode, false), Arguments.of(mode, true)));
    }

    /** Every new target is checked before any main/slave write, independent of order and page grants. */
    @ParameterizedTest
    @MethodSource("deniedCases")
    void rejectsBeforeAllWrites(String mode, boolean throughFacade) {
        DocDetails submitted = submission(101, 11, 33, 44, 22);
        switch (mode) {
            case "mixed-first" -> { when(actor.getEditableGroups(true)).thenReturn("11,33"); copies(submitted, 22, 23, 33, 44); }
            case "mixed-last" -> { when(actor.getEditableGroups(true)).thenReturn("11,33"); copies(submitted, 23, 33, 44, 22); }
            case "missing" -> { when(actor.getEditableGroups(true)).thenReturn(""); copies(submitted, 33, 44, 999); }
            case "zero" -> copies(submitted, 33, 44, 0);
            case "negative" -> copies(submitted, 33, 44, -1);
            case "null-entry" -> submitted.getEditorFields().setGroupCopyDetails(Arrays.asList(folder(33), null));
            case "page-grant" -> {
                when(actor.getEditableGroups(true)).thenReturn("33");
                when(actor.getEditablePages()).thenReturn("101,303");
            }
            case "via-slave" -> { when(actor.getEditableGroups(true)).thenReturn("33"); if (throughFacade) submitted.setDocId(201); }
            case "new-master" -> submitted.setDocId(-1);
            case "spoofed-folder" -> {
                GroupDetails fake = folder(22); fake.setParentGroupId(11); fake.setFullPath("/Allowed/Fake");
                submitted.getEditorFields().setGroupCopyDetails(List.of(fake));
            }
            case "missing-old-copy" -> { deletePage(201); copies(submitted, 33); }
            default -> { }
        }
        // The source itself is permitted. A separate explicit page grant never authorizes a new folder.
        if (!mode.equals("new-master")) assertTrue(editor.isPageEditable(actor, findPage(101), false));
        Map<String, String> before = snapshot();
        clearInvocations(editor, cache, groups, media);
        RuntimeException denial = assertThrows(RuntimeException.class, () -> run(submitted, throughFacade, false));
        assertEquals("admin.editPage.error", denial.getMessage());
        assertEquals(before, snapshot());
        verify(editor, never()).saveEditedDoc(any());
        verify(editor, never()).saveAttrs(any(), any(), anyBoolean());
        verifyNoInteractions(media);
        verify(groups, never()).setGroup(any(), anyBoolean(), anyBoolean());
        verify(cache, never()).updateInternalCaches(anyInt());
        verify(cache, never()).forceRefreshMasterSlaveMappings();
        docs.verify(() -> DocDB.getInstance(true), never());
        docs.verify(() -> DocDB.saveDoc(any()), never());
        docs.verify(() -> DocDB.deleteDoc(anyInt(), any(), anyBoolean()), never());
        mappings.verify(() -> MultigroupMappingDB.deleteSlaves(anyInt()), never());
        mappings.verify(() -> MultigroupMappingDB.newMultigroupMapping(anyInt(), anyInt(), anyBoolean()), never());
        mirroring.verifyNoInteractions(); events.verifyNoInteractions(); mail.verifyNoInteractions();
        audit.verifyNoInteractions(); templates.verifyNoInteractions();
        assertEquals(List.of(), Collections.list(request.getAttributeNames()));
    }

    static Stream<Arguments> permittedCases() {
        return Stream.of("direct", "inherited", "global", "via-slave", "existing-shared", "omit-shared", "duplicates", "new-master")
            .flatMap(mode -> Stream.of(Arguments.of(mode, false), Arguments.of(mode, true)));
    }

    /** Folder inheritance/global scope and existing shared content retain their established behavior. */
    @ParameterizedTest
    @MethodSource("permittedCases")
    void preservesPermittedCreationAndSharedCopies(String mode, boolean redirect) {
        when(actor.getEditableGroups(true)).thenReturn("11,33");
        DocDetails submitted = submission(101, 11, 33, 44, 23);
        if (mode.equals("direct")) when(actor.getEditableGroups(true)).thenReturn("11,23");
        if (mode.equals("global")) when(actor.getEditableGroups(true)).thenReturn("");
        if (mode.equals("via-slave")) { when(actor.getEditableGroups(true)).thenReturn("33"); submitted.setDocId(201); }
        if (mode.equals("existing-shared")) { when(actor.getEditableGroups(true)).thenReturn("33"); submitted.setDocId(201); copies(submitted, 33, 44); }
        if (mode.equals("omit-shared")) copies(submitted, 33);
        if (mode.equals("duplicates")) copies(submitted, 33, 44, 23, 23);
        if (mode.equals("new-master")) { submitted.setDocId(-1); copies(submitted, 23); }
        DocDetails unrelated = findPage(303);
        Map<String, String> before = snapshot();
        int responseId = submitted.getDocId();
        DocDetails saved = run(submitted, true, redirect);
        int master = mode.equals("new-master") ? saved.getDocId() : 101;
        assertEquals(responseId > 0 ? responseId : master, saved.getDocId());
        assertEquals("updated", findPage(master).getTitle());
        assertEquals(11, findPage(master).getGroupId());
        assertEquals(unrelated.getTitle(), findPage(303).getTitle());
        assertEquals(unrelated.getData(), findPage(303).getData());
        assertEquals(22, findPage(303).getGroupId());
        assertEquals(before.get("page:303"), snapshot().get("page:303"));
        if (!List.of("existing-shared", "omit-shared").contains(mode)) {
            List<DocDetails> added = pages().stream().filter(page -> page.getGroupId() == 23).toList();
            assertEquals(1, added.size());
            int id = added.get(0).getDocId();
            assertEquals(master, masterId(id));
            assertEquals(redirect, redirect(id));
            assertEquals("updated", added.get(0).getTitle());
            assertEquals(id, defaultPage(23));
            assertEquals("updated-attrs", snapshot().get("attrs:" + id));
            verify(cache).updateInternalCaches(id);
        }
        Map<String, String> after = snapshot();
        for (var entry : before.entrySet()) {
            if (!List.of("page:101", "page:201", "page:202", "attrs:101", "attrs:201", "attrs:202",
                    "mapping:201", "mapping:202", "group:23").contains(entry.getKey())) {
                assertEquals(entry.getValue(), after.get(entry.getKey()), entry.getKey());
            }
        }
        if (mode.equals("omit-shared")) {
            assertNull(findPage(202));
            assertEquals(List.of(201), slaveIds(101));
        }
        else if (!mode.equals("new-master")) assertEquals(101, masterId(202));
        if (mode.equals("new-master")) {
            assertEquals(before.get("page:101"), snapshot().get("page:101"));
            assertEquals(101, masterId(201));
            assertEquals(101, masterId(202));
        }
    }

    /** An editable folder alone does not authorize creating a linked page in either editor. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsNewCopyWithoutAddPageBeforeSavingMaster(boolean toolRequest) {
        when(actor.getEditableGroups(true)).thenReturn("11,33");
        when(actor.isDisabledItem("addPage")).thenReturn(true);
        DocDetails submitted = submission(101, 11, 33, 44, 23);
        Map<String, String> before = snapshot();
        try (var tools = mockStatic(AiToolService.class)) {
            tools.when(() -> AiToolService.isToolRequest(request)).thenReturn(toolRequest);
            var denial = assertThrows(RuntimeException.class, () -> run(submitted, true, false));
            assertEquals("admin.addPage.addPageDisabled.error", denial.getMessage());
        }
        verify(editor, never()).saveEditedDoc(any());
        docs.verify(() -> DocDB.saveDoc(any()), never());
        assertEquals(before, snapshot());
    }

    /** Editing content still synchronizes existing linked pages without the addPage permission. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void synchronizesExistingCopiesWithoutAddPage(boolean toolRequest) {
        when(actor.isDisabledItem("addPage")).thenReturn(true);
        DocDetails submitted = submission(101, 11, 33, 44);
        try (var tools = mockStatic(AiToolService.class)) {
            tools.when(() -> AiToolService.isToolRequest(request)).thenReturn(toolRequest);
            run(submitted, true, false);
        }
        assertEquals(List.of(201, 202), slaveIds(101));
        for (int id : List.of(101, 201, 202)) {
            assertEquals("<p>updated</p>", findPage(id).getData());
        }
    }

    /** Multiple deleted copies can share a trash folder. Its presence in the form must not affect their links. */
    @ParameterizedTest
    @CsvSource({"false, listed", "true, listed", "false, omitted", "true, omitted", "false, all", "true, all"})
    void preservesTrashedCopiesOnSave(boolean toolRequest, String mode) {
        when(groups.isInTrash(44)).thenReturn(true);
        addMapping(405, 101, true);
        boolean allTrashed = mode.equals("all");
        when(groups.isInTrash(33)).thenReturn(allTrashed);
        DocDetails submitted = submission(101, 11, 33);
        submitted.setAvailable(true);
        if (mode.equals("listed")) copies(submitted, 33, 44, 44);
        if (allTrashed) copies(submitted);
        Map<String, String> before = snapshot();

        try (var tools = mockStatic(AiToolService.class)) {
            tools.when(() -> AiToolService.isToolRequest(request)).thenReturn(toolRequest);
            run(submitted, true, true);
        }

        assertEquals("<p>updated</p>", findPage(101).getData());
        assertEquals(List.of(201, 202, 405), slaveIds(101));
        if (!allTrashed) {
            assertEquals("<p>updated</p>", findPage(201).getData());
            assertTrue(findPage(201).isAvailable());
        }
        Map<String, String> after = snapshot();
        for (int id : allTrashed ? List.of(201, 202, 405) : List.of(202, 405)) {
            assertFalse(findPage(id).isAvailable());
            for (String prefix : List.of("page:", "attrs:", "mapping:")) {
                assertEquals(before.get(prefix + id), after.get(prefix + id), prefix + id);
            }
            verify(cache, never()).updateInternalCaches(id);
            mirroring.verify(() -> DocMirroringServiceV9.getSyncId(id), never());
        }
        docs.verify(() -> DocDB.saveDoc(any()), times(allTrashed ? 0 : 1));
        docs.verify(() -> DocDB.deleteDoc(anyInt(), any(), anyBoolean()), never());
    }

    /** A restored copy participates in the next update without creating a replacement. */
    @Test
    void synchronizesRestoredCopyAgain() {
        when(groups.isInTrash(44)).thenReturn(true);
        run(submission(101, 11, 33), true, false);
        assertEquals(101, masterId(202));
        assertEquals("<p>dummy 202</p>", findPage(202).getData());

        DocDetails restored = findPage(202);
        restored.setGroupId(23);
        savePage(restored);
        when(actor.isDisabledItem("addPage")).thenReturn(true);
        run(submission(101, 11, 33, 23), true, false);
        assertEquals(List.of(201, 202), slaveIds(101));
        assertEquals("<p>updated</p>", findPage(202).getData());
    }

    /** A trash folder may appear in an existing link but cannot be a new copy destination. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsNewCopyInTrashBeforeSavingMaster(boolean toolRequest) {
        when(actor.getEditableGroups(true)).thenReturn("");
        when(groups.isInTrash(23)).thenReturn(true);
        DocDetails submitted = submission(101, 11, 33, 44, 23);
        Map<String, String> before = snapshot();
        try (var tools = mockStatic(AiToolService.class)) {
            tools.when(() -> AiToolService.isToolRequest(request)).thenReturn(toolRequest);
            var failure = assertThrows(RuntimeException.class, () -> run(submitted, true, false));
            assertEquals("admin.editPage.error", failure.getMessage());
        }
        verify(editor, never()).saveEditedDoc(any());
        assertEquals(before, snapshot());
    }

    /** Removing one or all assignments would permanently delete copies, even on a draft save. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void toolCannotRemoveLinkedCopies(boolean removeAll) {
        DocDetails submitted = submission(101, 11, 33);
        if (removeAll) copies(submitted);
        Map<String, String> before = snapshot();
        try (var tools = mockStatic(AiToolService.class)) {
            tools.when(() -> AiToolService.isToolRequest(request)).thenReturn(true);
            var rejected = assertThrows(ResponseStatusException.class, () -> run(submitted, true, false));
            assertEquals(409, rejected.getStatusCode().value());
            verify(editor, never()).saveEditedDoc(any());
            assertEquals(before, snapshot());
        }
    }

    /** Tools can still edit content and add an authorized destination while retaining both linked copies. */
    @Test
    void toolCanKeepAndAddLinkedCopies() {
        when(actor.getEditableGroups(true)).thenReturn("11,33");
        try (var tools = mockStatic(AiToolService.class)) {
            tools.when(() -> AiToolService.isToolRequest(request)).thenReturn(true);
            var submitted = submission(101, 11, 33, 44, 23);
            run(submitted, true, false);
            assertEquals(101, masterId(201));
            assertEquals(101, masterId(202));
            assertEquals(3, slaveIds(101).size());
        }
    }

    /** Omitted copy data and an explicitly direct edit do not create any slave targets. */
    @Test
    void preservesAbsentCopyListAndDirectEditing() {
        DocDetails submitted = submission(101, 11, 22);
        facade.setIgnoreMultigroupMapping(true);
        run(submitted, true, false);
        assertEquals(List.of(201, 202), slaveIds(101));
        assertEquals(0, pages().stream().filter(page -> page.getGroupId() == 23).count());
        copies(submitted);
        submitted.getEditorFields().setGroupCopyDetails(null);
        facade.setIgnoreMultigroupMapping(false);
        run(submitted, true, false);
        assertEquals(List.of(201, 202), slaveIds(101));
    }

    private DocDetails run(DocDetails submitted, boolean throughFacade, boolean redirect) {
        constants.when(() -> Constants.getBoolean("multigroupRedirectSlavesToMaster")).thenReturn(redirect);
        // Keep field conversion real; isolate only the response's unrelated editor bootstrap.
        try (var fields = mockConstruction(DocEditorFields.class, withSettings().defaultAnswer(CALLS_REAL_METHODS),
                (mock, context) -> doNothing().when(mock).fromDocDetails(any(), anyBoolean(), anyBoolean()))) {
            if (throughFacade) return facade.save(submitted);
            multigroup.multigroupHandleSlaves(submitted, submitted.getDocId(), submitted.getEditorFields().getGroupCopyDetails(), redirect);
            return submitted;
        }
    }

    private DocDetails findPage(int id) { return pages().stream().filter(page -> page.getDocId() == id).findFirst().orElse(null); }

    private static DocDetails submission(int id, int group, int... copies) {
        DocDetails page = page(id, group);
        page.setTitle("updated"); page.setData("<p>updated</p>");
        DocEditorFields fields = new DocEditorFields();
        fields.setGroupDetails(folder(group)); fields.setAttrs(List.of(new DocAtrDefEntity()));
        page.setEditorFields(fields); copies(page, copies);
        return page;
    }

    private static void copies(DocDetails page, int... groups) {
        page.getEditorFields().setGroupCopyDetails(Arrays.stream(groups).mapToObj(MultigroupNewTargetContract::folder).toList());
    }

    protected static GroupDetails folder(int id) {
        GroupDetails group = new GroupDetails(); group.setGroupId(id); group.setNavbar("");
        group.setFullPath("/Dummy"); group.setParentGroupId(id == 23 ? 33 : 0);
        group.setDomainName(id == 44 ? "shared.example.invalid" : "dummy.example.invalid");
        return group;
    }

    protected static DocDetails page(int id, int group) {
        DocDetails page = new DocDetails(); page.setDocId(id); page.setGroupId(group);
        page.setTitle("dummy " + id); page.setData("<p>dummy " + id + "</p>");
        page.setVirtualPath("/dummy-" + id + ".html"); page.setSortPriority(10); page.setSyncId(-1);
        return page;
    }

    protected static DocDetails copy(DocDetails source) {
        DocDetails result = page(source.getDocId(), source.getGroupId());
        result.setTitle(source.getTitle()); result.setData(source.getData()); result.setVirtualPath(source.getVirtualPath());
        result.setAvailable(source.isAvailable());
        result.setExternalLink(source.getExternalLink()); result.setSortPriority(source.getSortPriority());
        return result;
    }
}
