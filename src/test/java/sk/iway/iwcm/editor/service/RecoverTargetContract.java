package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.util.*;
import java.util.stream.Stream;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.*;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveEntity;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveRepository;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.rest.GroupSchedulerDto;
import sk.iway.iwcm.editor.rest.GroupSchedulerDtoRepository;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.events.*;
import sk.iway.iwcm.users.UserBasicDto;
import sk.iway.iwcm.users.UsersDB;

/** Exercises real recover and permission decisions; storage is detached or committed in a disposable schema. */
abstract class RecoverTargetContract {
    private static final List<AutoCloseable> isolation = new ArrayList<>();
    private static MockedStatic<Constants> constants;
    protected static MockedStatic<DocDB> docs;
    private static MockedStatic<GroupsDB> folders;
    private static MockedStatic<UsersDB> users;
    private static MockedStatic<MultigroupMappingDB> mappings;
    private static MockedStatic<Prop> props;
    private static MockedStatic<Tools> tools;
    private static MockedStatic<Adminlog> audit;
    private static MockedStatic<SendMail> mail;
    private static MockedStatic<WebjetEventPublisher> events;
    protected static SqlConnection sqlConnection;
    protected static int sqlConnections;
    protected DocDetailsRepository documents;
    protected DocHistoryRepository histories;
    protected GroupSchedulerDtoRepository schedules;
    private DocDB cache;
    private GroupsDB groups;
    private Identity actor;
    private EditorService editor;
    private GroupsService groupService;
    private EditorFacade facade;
    private GroupsApproveRepository assignments;
    private GroupDetails submittedGroup;
    protected final List<String> sql = new ArrayList<>();

    @FunctionalInterface
    protected interface SqlConnection { Connection open() throws Exception; }
    protected abstract void openStore();
    protected abstract void closeStore();
    protected abstract List<DocDetails> pages();
    protected abstract List<DocHistory> historyRows();
    protected abstract List<GroupSchedulerDto> schedulerRows();
    protected abstract List<GroupDetails> groupRows();
    protected abstract void fixture(String change);
    protected abstract Map<String, String> snapshot();

    /** Block all legacy pools before factories; only SimpleQuery may receive the explicit scratch connection. */
    @BeforeAll
    static void isolateRuntime() {
        isolation.add(mockStatic(DBPool.class, call -> {
            boolean simpleQuery = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                frame.getClassName().equals("sk.iway.iwcm.database.SimpleQuery")));
            if (simpleQuery && call.getMethod().getName().equals("getConnection") &&
                    Arrays.equals(call.getArguments(), new Object[] {"iwcm"}) && sqlConnection != null) {
                sqlConnections++;
                return sqlConnection.open();
            }
            throw new AssertionError("Default DBPool forbidden: " + call.getMethod().getName());
        }));
        constants = mockStatic(Constants.class); isolation.add(constants);
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f103-dummy");
        isolation.add(mockStatic(InitServlet.class));
        audit = mockStatic(Adminlog.class); isolation.add(audit);
        docs = mockStatic(DocDB.class); isolation.add(docs);
        folders = mockStatic(GroupsDB.class); isolation.add(folders);
        users = mockStatic(UsersDB.class); isolation.add(users);
        mappings = mockStatic(MultigroupMappingDB.class); isolation.add(mappings);
        props = mockStatic(Prop.class); isolation.add(props);
        tools = mockStatic(Tools.class, CALLS_REAL_METHODS); isolation.add(tools);
        mail = mockStatic(SendMail.class); isolation.add(mail);
        events = mockStatic(WebjetEventPublisher.class); isolation.add(events);
        isolation.add(mockStatic(TemplatesDB.class));
        isolation.add(mockStatic(PlannedAccess.class));
    }

    @AfterAll
    static void releaseRuntime() throws Exception {
        sqlConnection = null;
        for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        isolation.clear();
    }

    @BeforeEach
    void setUp() {
        docs.reset(); folders.reset(); users.reset(); mappings.reset(); events.reset(); audit.reset(); mail.reset();
        sql.clear(); sqlConnections = 0;
        constants.when(() -> Constants.getString("webpagesFunctionsPerms")).thenReturn("menuWebpages|cmp_news");
        constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(false);
        cache = mock(DocDB.class);
        groups = mock(GroupsDB.class);
        DocDBForTest.stubInstances(docs, cache);
        docs.when(() -> DocDB.getInstance(true)).thenReturn(cache);
        folders.when(GroupsDB::getInstance).thenReturn(groups);
        folders.when(() -> GroupsDB.getInstance(true)).thenReturn(groups);
        folders.when(() -> GroupsDB.isGroupEditable(any(), anyInt())).thenCallRealMethod();
        users.when(() -> UsersDB.checkUserPerms(any(), anyString())).thenCallRealMethod();
        actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(42);
        when(actor.isAdmin()).thenReturn(true);
        when(actor.isAuthorized()).thenReturn(true);
        when(actor.isEnabledItem("menuWebpages")).thenReturn(true);
        when(actor.getEditableGroups(true)).thenReturn("11,44");
        when(actor.getEditablePages()).thenReturn("");
        users.when(() -> UsersDB.getCurrentUser(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(actor);
        users.when(() -> UsersDB.getUserCached(42)).thenReturn(actor);
        Identity other = new Identity(); other.setUserId(57); other.setAdmin(true); other.setAuthorized(true);
        users.when(() -> UsersDB.getUserCached(57)).thenReturn(other);
        Prop prop = mock(Prop.class, call -> call.getMethod().getReturnType() == String.class
            ? call.getArgument(0) : RETURNS_DEFAULTS.answer(call));
        props.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
        openStore();
        when(groups.getGroup(anyInt())).thenAnswer(call -> groupRows().stream()
            .filter(row -> row.getGroupId() == call.<Integer>getArgument(0)).findFirst().orElse(null));
        when(groups.getTrashGroup()).thenAnswer(call -> group(11));
        when(groups.getParents(anyInt())).thenAnswer(call -> switch (call.<Integer>getArgument(0)) {
            case 22 -> "33,0"; case 44 -> "11,0"; case 45 -> "44,11,0"; default -> "0";
        });
        when(groups.getGroupsTree(44, true, true)).thenAnswer(call -> List.of(group(44), group(45)));
        when(groups.getGroupNamePath(anyInt())).thenReturn("/Dummy");
        when(cache.getDocLink(anyInt(), nullable(String.class), isNull())).thenReturn("/dummy.html");
        when(cache.getBasicDocDetails(anyInt(), anyBoolean())).thenAnswer(call -> pageById(call.getArgument(0)));
        tools.when(() -> Tools.getSpringBean("docHistoryRepository", DocHistoryRepository.class)).thenReturn(histories);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("dummy.example.invalid");
        request.setParameter("groupId", "66"); request.setParameter("parentGroupId", "66");
        assignments = mock(GroupsApproveRepository.class);
        ApproveService approval = new ApproveService(assignments, histories, request);
        editor = new EditorService();
        ReflectionTestUtils.setField(editor, "currentUser", actor);
        ReflectionTestUtils.setField(editor, "docRepo", documents);
        ReflectionTestUtils.setField(editor, "historyRepo", histories);
        ReflectionTestUtils.setField(editor, "docDB", cache);
        ReflectionTestUtils.setField(editor, "groupsDB", groups);
        ReflectionTestUtils.setField(editor, "prop", prop);
        ReflectionTestUtils.setField(editor, "approveService", approval);
        groupService = new GroupsService(schedules, approval, request);
        facade = new EditorFacade(editor, mock(MultigroupService.class), mock(MediaService.class), groupService, request);
        submittedGroup = group(44);
    }

    @AfterEach
    void tearDown() { closeStore(); sqlConnection = null; }

    private static Stream<Arguments> cases(String commonCase, String... serviceOnly) {
        return Stream.concat(Stream.of("service", "silent", "facade").map(entry -> Arguments.of(commonCase, entry)),
            Stream.of(serviceOnly).map(mode -> Arguments.of(mode, "service")));
    }

    static Stream<Arguments> deniedPages() {
        return cases("target", "explicit-target", "shared-target", "source", "delete", "save", "module",
            "missing-page", "no-history", "missing-target", "non-trash", "trash-target", "approval", "source-access-group");
    }

    /** An authorized trash source never grants a forbidden historical folder; denial precedes every effect. */
    @ParameterizedTest @MethodSource("deniedPages")
    void refusesPageBeforeEffects(String mode, String entry) {
        switch (mode) {
            case "explicit-target" -> when(actor.getEditablePages()).thenReturn("101");
            case "shared-target" -> { scope("11,66"); sharedPageGrant(); }
            case "source" -> scope("22");
            case "delete" -> { scope("11,22"); when(actor.isDisabledItem("deletePage")).thenReturn(true); }
            case "save" -> { scope("11,22"); when(actor.isDisabledItem("pageSave")).thenReturn(true); }
            case "module" -> { scope("11,22"); when(actor.isEnabledItem("menuWebpages")).thenReturn(false); }
            case "missing-page", "no-history", "missing-target" -> { scope("11,22"); fixture(mode); }
            case "non-trash" -> { scope("66,22"); fixture(mode); }
            case "trash-target" -> { scope("11,22"); when(groups.isInTrash(22)).thenReturn(true); }
            case "approval" -> { scope("11,22"); approver(57); }
            case "source-access-group" -> {
                scope("11,22"); constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(true);
                docs.when(() -> DocDB.canAccess(any(), eq(actor), eq(true))).thenReturn(false);
            }
            default -> { }
        }
        if (List.of("target", "explicit-target", "shared-target").contains(mode)) {
            assertTrue(editor.isPageEditable(actor, pageById(101), false));
            assertFalse(GroupsDB.isGroupEditable(actor, 22));
            if (!mode.equals("target")) assertTrue(editor.isPageEditable(actor, page(101,22), false),
                "The explicit/shared page grant must be effective even at B, without granting B itself");
        }
        Map<String, String> before = snapshot();
        clearInvocations(documents, histories, schedules, groups, cache);
        if (List.of("source", "delete", "save", "module", "source-access-group", "missing-page").contains(mode)) {
            RuntimeException ex = assertThrows(RuntimeException.class, () -> recoverPage(entry));
            assertTrue(List.of("admin.editPage.error", "admin.delete.deletePageDisabled.error", "error.userNotLogged",
                "DocDetails doesn't exists.").contains(ex.getMessage()), ex.toString());
        } else assertFalse(recoverPage(entry));
        assertNoEffects(before);
        if (List.of("target", "explicit-target", "shared-target", "approval").contains(mode))
            assertFalse(editor.getNotify().isEmpty());
    }

    /** A page deleted with its folder must be restored through the folder. */
    @Test
    void refusesPageInsideDeletedFolder() {
        var before = snapshot();
        assertFalse(editor.recoverWebpageFromTrash(301));
        assertNoEffects(before);
    }

    static Stream<Arguments> allowedPages() {
        return cases("direct", "inherited", "global", "explicit-source", "shared-source", "shared-module",
            "access-groups", "self-approval", "own-latest");
    }

    /** Direct, inherited, global and shared source permissions retain history content and the correct identity. */
    @ParameterizedTest @MethodSource("allowedPages")
    void restoresOwnPageToHistoricalFolder(String mode, String entry) {
        scope("11,22");
        switch (mode) {
            case "inherited" -> scope("11,33");
            case "global" -> scope("");
            case "explicit-source" -> { scope("22"); when(actor.getEditablePages()).thenReturn("101"); }
            case "shared-source" -> { scope("22,66"); sharedPageGrant(); }
            case "shared-module" -> {
                when(actor.isEnabledItem("menuWebpages")).thenReturn(false); when(actor.isEnabledItem("cmp_news")).thenReturn(true);
            }
            case "access-groups" -> {
                constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(true);
                docs.when(() -> DocDB.canAccess(any(), eq(actor), eq(true))).thenReturn(true);
            }
            case "self-approval" -> approver(42);
            case "own-latest" -> fixture(mode);
            default -> { }
        }
        Map<String, String> before = snapshot();
        List<WebjetEventType> published = observeEvents(before, false);
        assertTrue(recoverPage(entry));
        assertOtherRows(before, Set.of("d101"));
        DocDetails recovered = pageById(101);
        assertEquals(22, recovered.getGroupId());
        assertEquals(mode.equals("own-latest") ? "Own latest" : "Own actual", recovered.getData());
        assertEquals("Historical title", recovered.getTitle());
        assertTrue(recovered.isAvailable());
        verify(documents).save(argThat(row -> row.getDocId() == 101 && row.getGroupId() == 22));
        verify(histories).findMaxHistoryId(101, true);
        if (mode.equals("own-latest")) verify(histories).findMaxHistoryId(101);
        else verify(histories, never()).findMaxHistoryId(101);
        assertEquals(entry.equals("silent") ? List.of() : List.of(WebjetEventType.ON_RECOVER, WebjetEventType.AFTER_RECOVER), published);
        docs.verify(() -> DocDB.getInstance(true)); folders.verify(() -> GroupsDB.getInstance(true));
        audit.verify(() -> Adminlog.add(eq(Adminlog.TYPE_PAGE_UPDATE), anyString(), eq(101), eq(0)));
        mail.verifyNoInteractions();
        assertTrue(sql.isEmpty()); assertEquals(0, sqlConnections);
    }

    static Stream<Arguments> deniedFolders() { return cases("target", "source", "approval", "non-trash"); }

    /** Folder target and approval denials leave the input, subtree and all persisted rows untouched. */
    @ParameterizedTest @MethodSource("deniedFolders")
    void refusesFolderBeforeEventsAndSql(String mode, String entry) {
        switch (mode) {
            case "source" -> scope("22");
            case "approval" -> { scope("44,22"); approver(57); }
            case "non-trash" -> submittedGroup.setFullPath("/Live");
            default -> { }
        }
        if (mode.equals("target")) {
            assertTrue(GroupsDB.isGroupEditable(actor, 44));
            assertFalse(GroupsDB.isGroupEditable(actor, 22));
        }
        Map<String, String> before = snapshot();
        clearInvocations(documents, histories, schedules, groups, cache);
        assertFalse(recoverFolder(entry));
        assertEquals(11, submittedGroup.getParentGroupId());
        assertNoEffects(before);
    }

    /** A stale folder from the cache cannot trigger a success notice or restore its former subtree. */
    @Test
    void missingFolderAtUpdateDoesNotReportSuccess() {
        scope("44,22");
        fixture("missing-folder");
        var before = snapshot();
        var published = observeEvents(before, true);
        assertFalse(recoverFolder("facade"));
        assertEquals(List.of(WebjetEventType.ON_RECOVER), published);
        assertEquals(before, snapshot());
        assertEquals(11, submittedGroup.getParentGroupId());
        assertTrue(facade.getNotify().isEmpty());
        verify(groups, never()).getGroupsTree(anyInt(), anyBoolean(), anyBoolean());
        docs.verify(() -> DocDB.updateFileNameField(anyInt()), never());
    }

    static Stream<Arguments> allowedFolders() {
        return cases("direct", "inherited", "global", "self-approval", "no-folder-history", "missing-parent", "trash-parent", "root-parent");
    }

    /** Existing parents require scope, while the documented unresolved root fallback stays compatible. */
    @ParameterizedTest @MethodSource("allowedFolders")
    void restoresFolderAndAvailability(String mode, String entry) {
        scope("44,22");
        boolean root = List.of("no-folder-history", "missing-parent", "trash-parent", "root-parent").contains(mode);
        switch (mode) {
            case "inherited" -> scope("44,33");
            case "global" -> scope("");
            case "self-approval" -> approver(42);
            case "no-folder-history", "missing-parent", "trash-parent", "root-parent" -> { scope("44"); fixture(mode); }
            default -> { }
        }
        Map<String, String> before = snapshot();
        List<WebjetEventType> published = observeEvents(before, true);
        assertTrue(recoverFolder(entry));
        assertOtherRows(before, Set.of("g44", "d301", "d302", "d303"));
        assertEquals(root ? 0 : 22, group(44).getParentGroupId());
        assertEquals(root ? 0 : 22, submittedGroup.getParentGroupId());
        assertTrue(pageById(301).isAvailable());
        assertFalse(pageById(302).isAvailable());
        assertTrue(pageById(303).isAvailable());
        assertEquals("Current 301", pageById(301).getData());
        verify(schedules).findFirstByGroupIdAndWhenToPublishNullOrderBySaveDateDesc(44L);
        verify(documents, never()).save(any());
        assertEquals(entry.equals("silent") ? List.of() : List.of(WebjetEventType.ON_RECOVER, WebjetEventType.AFTER_RECOVER), published);
        docs.verify(() -> DocDB.updateFileNameField(44));
        docs.verify(() -> DocDB.getInstance(true)); folders.verify(() -> GroupsDB.getInstance(true));
        mail.verifyNoInteractions(); audit.verifyNoInteractions();
        if (sql.isEmpty()) assertEquals(4, sqlConnections, "Production SimpleQuery connections");
        else {
            assertEquals(4, sql.size());
            assertEquals("UPDATE groups SET parent_group_id=? WHERE group_id=?", sql.get(0));
        }
    }

    private void assertNoEffects(Map<String, String> before) {
        assertEquals(before, snapshot());
        events.verifyNoInteractions(); mail.verifyNoInteractions(); audit.verifyNoInteractions();
        verify(documents, never()).save(any()); verify(histories, never()).save(any()); verify(schedules, never()).save(any());
        verify(groups, never()).getGroupsTree(anyInt(), anyBoolean(), anyBoolean());
        verify(histories, never()).findByDocIdInActual(any());
        docs.verify(() -> DocDB.getInstance(true), never()); folders.verify(() -> GroupsDB.getInstance(true), never());
        docs.verify(() -> DocDB.updateFileNameField(anyInt()), never());
        verify(cache, never()).updateInternalCaches(anyInt()); verify(cache, never()).publishDocHistory(any());
        assertTrue(sql.isEmpty(), sql.toString()); assertEquals(0, sqlConnections);
    }

    private List<WebjetEventType> observeEvents(Map<String, String> before, boolean folder) {
        List<WebjetEventType> published = new ArrayList<>();
        events.when(() -> WebjetEventPublisher.publishEvent(any())).thenAnswer(call -> {
            WebjetEvent<?> event = call.getArgument(0);
            if (event.getEventType() == WebjetEventType.ON_RECOVER) assertEquals(before, snapshot());
            if (!folder) {
                DocDetails payload = assertInstanceOf(DocDetails.class, event.getSource());
                assertEquals(101, payload.getDocId()); assertEquals(22, payload.getGroupId());
                assertTrue(payload.isAvailable());
            } else assertEquals(44, assertInstanceOf(GroupDetails.class, event.getSource()).getGroupId());
            published.add(event.getEventType()); return null;
        });
        return published;
    }

    private void assertOtherRows(Map<String, String> before, Set<String> changed) {
        Map<String, String> after = snapshot();
        assertEquals(before.keySet(), after.keySet());
        before.forEach((key, value) -> { if (!changed.contains(key)) assertEquals(value, after.get(key), key); });
    }

    private boolean recoverPage(String entry) {
        if (entry.equals("facade")) {
            DocDetails submitted = page(101, 66); submitted.setData("Client input");
            return facade.recoverWebpageFromTrash(submitted);
        }
        return editor.recoverWebpageFromTrash(101, !entry.equals("silent"));
    }

    private boolean recoverFolder(String entry) {
        return entry.equals("facade") ? facade.recoverGroupFromTrash(submittedGroup, actor)
            : groupService.recoverGroupFromTrash(submittedGroup, actor, !entry.equals("silent"));
    }

    private void scope(String value) { when(actor.getEditableGroups(true)).thenReturn(value); }
    private void sharedPageGrant() {
        MultigroupMapping mapping = new MultigroupMapping(); mapping.setDocId(404);
        mappings.when(() -> MultigroupMappingDB.getSlaveMappings(101)).thenReturn(List.of(mapping));
    }
    private void approver(int id) {
        GroupsApproveEntity assignment = new GroupsApproveEntity(); assignment.setUserId((long) id);
        assignment.setApproveMode(UsersDB.APPROVE_APPROVE);
        when(assignments.findByGroup(any())).thenAnswer(call ->
            call.<GroupDetails>getArgument(0).getGroupId() == 22 ? List.of(assignment) : List.of());
    }
    protected DocDetails pageById(int id) { return pages().stream().filter(row -> row.getDocId() == id).findFirst().orElse(null); }
    protected GroupDetails group(int id) { return groupRows().stream().filter(row -> row.getGroupId() == id).findFirst().orElse(null); }

    protected static DocDetails page(int id, int group) {
        DocDetails row = new DocDetails(); row.setDocId(id); row.setGroupId(group); row.setTitle("Current title");
        row.setData("Current " + id); row.setAvailable(false); row.setVirtualPath("/dummy-" + id + ".html"); row.setSyncStatus(1); return row;
    }
    protected static DocHistory history(int id, int doc, int group, boolean actual, boolean available, String data) {
        DocHistory row = new DocHistory(); row.setId((long) id); row.setDocId(doc); row.setGroupId(group);
        row.setTitle("Historical title"); row.setData(data); row.setActual(actual); row.setAvailable(available);
        row.setSaveDate(new Date(id * 1000L)); row.setAuthorId(57); row.setSyncStatus(1);
        row.setVirtualPath("/historical-" + doc + ".html");
        UserBasicDto author = new UserBasicDto(); author.setUserId(57); row.setUserDetails(author); return row;
    }
    protected static List<DocDetails> initialPages() {
        return List.of(page(101,11), page(202,66), page(301,44), page(302,45), page(303,45), page(404,66));
    }
    protected static List<DocHistory> initialHistories() {
        return List.of(history(7,101,22,true,true,"Own actual"), history(8,101,22,false,true,"Own latest"),
            history(900,202,66,true,true,"Foreign"), history(9,301,44,true,true,"Subtree actual"),
            history(10,302,45,false,false,"Subtree latest"));
    }
    protected static List<GroupDetails> initialGroups() {
        return List.of(folder(11,0,"/Trash"), folder(22,33,"/B"), folder(33,0,"/Allowed ancestor"),
            folder(44,11,"/Trash/G"), folder(45,44,"/Trash/G/Child"), folder(66,0,"/Other"));
    }
    protected static GroupDetails folder(int id, int parent, String path) {
        GroupDetails row = new GroupDetails(); row.setGroupId(id); row.setParentGroupId(parent); row.setFullPath(path);
        row.setGroupName("Dummy " + id); row.setDomainName("dummy.example.invalid"); return row;
    }
    protected static List<GroupSchedulerDto> initialSchedules() {
        List<GroupSchedulerDto> rows = new ArrayList<>();
        for (int[] ids : new int[][] {{6,44,66},{7,44,22},{900,66,66},{901,44,66}}) {
            GroupSchedulerDto row = new GroupSchedulerDto(); row.setId((long) ids[0]); row.setGroupId(ids[1]);
            row.setParentGroupId(ids[2]); row.setSaveDate(new Date(ids[0]*1000L));
            if (ids[0] == 901) row.setWhenToPublish(new Date(2000000000000L)); rows.add(row);
        }
        return rows;
    }
}
