package sk.iway.iwcm.editor.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.*;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveEntity;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveRepository;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Shared authorization cases for repository doubles and real EclipseLink commit/reload. */
abstract class GroupSchedulerAccessContract {
    private static final String ACCESS_ERROR = "components.file_archiv.file_rename.nemate_pravo_na_tuto_editaciu";
    protected GroupSchedulerDtoRepository repository;
    protected GroupSchedulerRestController controller;
    protected MockHttpServletRequest request;
    private final List<AutoCloseable> resources = new ArrayList<>();
    private final Map<Integer, GroupDetails> groups = new LinkedHashMap<>();
    private final Map<Integer, List<GroupsApproveEntity>> assignments = new LinkedHashMap<>();
    private Identity user;
    private Map<Long, String> before;

    protected abstract void openRepository();
    protected abstract List<GroupSchedulerDto> committedRows();
    protected abstract void closeRepository();

    protected <T extends AutoCloseable> T keep(T resource) {
        resources.add(resource);
        return resource;
    }

    @BeforeEach
    void setUp() {
        keep(mockStatic(DBPool.class, call -> {
            throw new AssertionError("Default DBPool is forbidden: " + call.getMethod().getName());
        }));
        var constants = keep(mockStatic(Constants.class));
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f081-dummy");
        keep(mockStatic(InitServlet.class));
        keep(mockStatic(Adminlog.class));
        keep(mockStatic(WebjetEventPublisher.class));
        keep(mockStatic(DocDB.class));
        var groupsStatic = keep(mockStatic(GroupsDB.class, CALLS_REAL_METHODS));
        GroupsDB groupsDB = mock(GroupsDB.class);
        groupsStatic.when(GroupsDB::getInstance).thenReturn(groupsDB);
        for (int id : new int[] {1, 11, 12}) {
            GroupDetails group = new GroupDetails();
            group.setGroupId(id);
            group.setParentGroupId(id == 1 ? 0 : 1);
            group.setDomainName(id == 12 ? "b.example.invalid" : "a.example.invalid");
            groups.put(id, group);
        }
        when(groupsDB.getGroupsAll()).thenThrow(new AssertionError("Scheduler reads must not enumerate the folder tree"));
        when(groupsDB.getGroup(anyInt())).thenAnswer(call -> groups.get(call.<Integer>getArgument(0)));
        when(groupsDB.getParents(anyInt())).thenReturn("1");
        user = mock(Identity.class);
        when(user.getUserId()).thenReturn(42);
        when(user.getEditableGroups(true)).thenReturn("11");
        when(user.isAdmin()).thenReturn(true);
        when(user.isAuthorized()).thenReturn(true);
        when(user.isEnabledItem("menuWebpages")).thenReturn(true);
        var users = keep(mockStatic(UsersDB.class));
        users.when(() -> UsersDB.getUserCached(42)).thenReturn(user);
        users.when(() -> UsersDB.getCurrentUser(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(user);
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        var props = keep(mockStatic(Prop.class));
        props.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
        request = new MockHttpServletRequest();
        request.setParameter("groupId", "11");
        request.setParameter("selectType", "plannedChanges");
        GroupsApproveRepository approvals = mock(GroupsApproveRepository.class);
        when(approvals.findByGroup(any())).thenAnswer(call -> assignments.getOrDefault(
            call.<GroupDetails>getArgument(0).getGroupId(), List.of()));
        openRepository();
        controller = new GroupSchedulerRestController(repository, new ApproveService(approvals, null, request)) {
            @Override public Identity getUser() { return user; }
            @Override public Prop getProp() { return prop; }
        };
        controller.setRequest(request);
        before = state(fixtures());
    }

    @AfterEach
    void tearDown() throws Exception {
        try { closeRepository(); }
        finally {
            for (int i = resources.size() - 1; i >= 0; i--) resources.get(i).close();
        }
    }

    /** List, search and export require one explicit authorized folder, with no fallback to the whole tree. */
    @ParameterizedTest
    @CsvSource({"all,false,''", "all,true,''", "search,false,''", "search,true,''",
        "all,false,11", "all,true,11", "search,false,11", "search,true,11",
        "all,false,12", "all,true,12", "search,false,12", "search,true,12",
        "all,false,999", "search,true,999", "all,true,invalid", "search,false,invalid",
        "all,false,-1", "search,true,-1", "all,true,0", "search,false,0"})
    void scopesListSearchAndExport(String route, boolean export, String groupId) {
        if (groupId.isEmpty()) request.removeParameter("groupId");
        else request.setParameter("groupId", groupId);
        request.setParameter("export", Boolean.toString(export));
        Page<GroupSchedulerDto> result = read(route, Map.of());
        assertIds(result, groupId.equals("11") ? List.of(1L, 3L, 7L) : List.of());
        assertEquals(before, state(committedRows()));
    }

    /** A search-column filter cannot replace the required query groupId or widen its folder context. */
    @ParameterizedTest
    @CsvSource({"false,false,12", "true,false,12", "false,true,12", "true,true,12",
        "false,true,11", "true,true,11"})
    void cannotReplaceScopeWithSearchColumn(boolean export, boolean omitGroupId, String searchGroupId) {
        if (omitGroupId) request.removeParameter("groupId");
        request.setParameter("export", Boolean.toString(export));
        assertIds(read("search", Map.of("searchGroupId", searchGroupId)), List.of());
        assertEquals(before, state(committedRows()));
    }

    /** A global editor also needs an explicit folder; its broad authority does not enable a global scheduler list. */
    @ParameterizedTest
    @CsvSource({"all,false", "all,true", "search,false", "search,true"})
    void requiresFolderForGlobalEditor(String route, boolean export) {
        when(user.getEditableGroups(true)).thenReturn("");
        request.removeParameter("groupId");
        request.setParameter("export", Boolean.toString(export));
        assertIds(read(route, Map.of()), List.of());
        assertEquals(before, state(committedRows()));
    }

    /** An explicitly empty query parameter is also an invalid folder context. */
    @Test
    void rejectsEmptyFolderParameter() {
        request.setParameter("groupId", "");
        assertIds(read("all", Map.of()), List.of());
        assertIds(read("search", Map.of()), List.of());
        assertEquals(before, state(committedRows()));
    }

    /** Planned changes still include past non-null dates, while history contains only null dates. */
    @Test
    void preservesSelectTypesAndFailsClosedForInvalidSelection() {
        assertIds(read("all", Map.of()), List.of(1L, 3L, 7L));
        request.setParameter("selectType", "changeHistory");
        assertIds(read("search", Map.of()), List.of(4L));
        request.setParameter("selectType", "invalid");
        assertIds(read("all", Map.of()), List.of());
        request.removeParameter("selectType");
        assertIds(read("search", Map.of()), List.of());
        assertEquals(before, state(committedRows()));
    }

    /** Direct detail ignores a forged folder and rejects missing records and missing current folders. */
    @ParameterizedTest
    @ValueSource(longs = {2, 5, 6, 999})
    void rejectsForeignOrUnavailableDetail(long id) {
        request.setParameter("groupId", "11");
        assertEquals(ACCESS_ERROR, assertThrows(RuntimeException.class, () -> controller.getOne(id)).getMessage());
        assertEquals(before, state(committedRows()));
    }

    /** Both delete routes check the stored folder and date, never the supplied future date or folder A. */
    @ParameterizedTest
    @CsvSource({"false,1,true", "true,1,true", "false,2,false", "true,2,false",
        "false,3,false", "true,3,false", "false,4,false", "true,4,false",
        "false,5,false", "true,5,false", "false,6,false", "true,6,false",
        "false,999,false", "true,999,false"})
    void checksStoredTargetOnBothDeleteRoutes(boolean editor, long id, boolean allowed) {
        request.setParameter("groupId", "11");
        if (allowed) {
            assertEquals(id, controller.getOne(id).getId());
            cancel(editor, id, submitted(id));
        } else assertEquals(id == 3 || id == 4 ? "admin.cong_editor.youCanOnlyDeleteFutureRecords" : ACCESS_ERROR,
            assertThrows(RuntimeException.class, () -> cancel(editor, id, submitted(id))).getMessage());
        Map<Long, String> expected = new LinkedHashMap<>(before);
        if (allowed) expected.remove(id);
        assertEquals(expected, state(committedRows()));
    }

    /** Global editors and explicit folder/root approvers retain authority outside editableGroups, without ownership rules. */
    @ParameterizedTest
    @CsvSource({"false,global,0", "true,global,0", "false,12,0", "true,12,0",
        "false,1,0", "true,1,0", "false,12,3", "true,12,3"})
    void preservesEditorAndApproverExceptions(boolean editor, String scope, int mode) {
        if (scope.equals("global")) when(user.getEditableGroups(true)).thenReturn("");
        else assign(Integer.parseInt(scope), mode);
        request.setParameter("groupId", "12");
        assertIds(read("all", Map.of()), List.of(2L));
        assertIds(read("search", Map.of()), List.of(2L));
        assertEquals(12, controller.getOne(2).getGroupId());
        // A deliberately wrong submitted folder/date cannot prevent cancellation of the authorized stored future row.
        GroupSchedulerDto input = submitted(2);
        input.setGroupId(999);
        input.setWhenToPublish(null);
        cancel(editor, 2, input);
        Map<Long, String> expected = new LinkedHashMap<>(before);
        expected.remove(2L);
        assertEquals(expected, state(committedRows()));
    }

    /** A self-approval exemption on the folder or its parent grants no access to another editor's changes. */
    @ParameterizedTest
    @ValueSource(ints = {11, 1})
    void selfApprovalExemptionDoesNotGrantSchedulerAccessOutsideEditableFolders(int assignmentGroupId) {
        when(user.getEditableGroups(true)).thenReturn("12");
        assign(assignmentGroupId, UsersDB.APPROVE_NONE);
        assertIds(read("all", Map.of()), List.of());
        request.setParameter("selectType", "changeHistory");
        assertIds(read("search", Map.of()), List.of());
        assertEquals(ACCESS_ERROR, assertThrows(RuntimeException.class, () -> controller.getOne(4)).getMessage());
        assertEquals(ACCESS_ERROR, assertThrows(RuntimeException.class, () -> cancel(false, 1, submitted(1))).getMessage());
        assertEquals(ACCESS_ERROR, assertThrows(RuntimeException.class, () -> cancel(true, 1, submitted(1))).getMessage());
        assertEquals(before, state(committedRows()));
    }

    /** Notification-only, disabled and unrelated approvers cannot borrow authority from a previous evaluation. */
    @ParameterizedTest
    @CsvSource({"11,0,true", "12,1,true", "12,0,false"})
    void rejectsNonApproversWithoutStateCarryover(int groupId, int mode, boolean authorized) {
        assign(groupId, mode);
        when(user.isAuthorized()).thenReturn(authorized);
        controller.getOne(1);
        assertIds(read("search", Map.of("searchGroupId", "12")), List.of());
        assertThrows(RuntimeException.class, () -> controller.getOne(2));
        assertThrows(RuntimeException.class, () -> cancel(true, 2, submitted(2)));
        assertEquals(before, state(committedRows()));
    }

    /** Moving a current folder out of the editable tree removes authority even if the snapshot says A. */
    @Test
    void usesCurrentFolderHierarchy() {
        when(user.getEditableGroups(true)).thenReturn("1");
        groups.get(11).setParentGroupId(20);
        // GroupsDB's real editable helper obtains the current parents from its cache.
        GroupsDB groupsDB = GroupsDB.getInstance();
        when(groupsDB.getParents(11)).thenReturn("20");
        assertThrows(RuntimeException.class, () -> controller.getOne(1));
        assertThrows(RuntimeException.class, () -> cancel(false, 1, submitted(1)));
        assertEquals(before, state(committedRows()));
    }

    /** An empty permitted scope produces no rows, and low-level cancellation also fails before persistence. */
    @Test
    void rejectsEmptyScopeAndDirectDelete() {
        when(user.getEditableGroups(true)).thenReturn("999");
        assertIds(read("all", Map.of()), List.of());
        assertIds(read("search", Map.of()), List.of());
        assertEquals(ACCESS_ERROR, assertThrows(RuntimeException.class,
            () -> controller.deleteItem(submitted(2), 2)).getMessage());
        assertEquals(before, state(committedRows()));
    }

    /** Create/edit remain disabled and path/body identity mismatches cannot redirect cancellation. */
    @Test
    void preservesWriteAndIdentityGuards() {
        assertThrows(RuntimeException.class, () -> controller.beforeSave(submitted(1)));
        assertThrows(RuntimeException.class, () -> controller.delete(1, submitted(2)));
        assertThrows(RuntimeException.class, () -> controller.deleteItem(submitted(1), 999));
        assertEquals(before, state(committedRows()));
    }

    private void assign(int groupId, int mode) {
        GroupsApproveEntity assignment = new GroupsApproveEntity();
        assignment.setUserId(42L);
        assignment.setApproveMode(mode);
        assignments.put(groupId, List.of(assignment));
    }

    private Page<GroupSchedulerDto> read(String route, Map<String, String> params) {
        return route.equals("all") ? controller.getAll(PageRequest.of(0, 20))
            : controller.findByColumns(params, PageRequest.of(0, 20), new GroupSchedulerDto());
    }

    private void assertIds(Page<GroupSchedulerDto> result, List<Long> expected) {
        assertEquals(expected, result.getContent().stream().map(GroupSchedulerDto::getId).sorted().toList());
        assertEquals(expected.size(), result.getTotalElements());
        if (!expected.contains(2L)) {
            assertTrue(result.getContent().stream().noneMatch(row -> row.getGroupName().contains("SECRET-B")
                || row.getHtmlHead().contains("SECRET-B")));
        }
    }

    private void cancel(boolean editor, long id, GroupSchedulerDto input) {
        if (editor) {
            DatatableRequest<Long, GroupSchedulerDto> data = new DatatableRequest<>();
            data.setAction("remove");
            data.setData(Map.of(id, input));
            assertNull(controller.handleEditor(request, data).getBody().getError());
        } else assertEquals(true, controller.delete(id, input).getBody().get("result"));
    }

    protected static List<GroupSchedulerDto> fixtures() {
        List<GroupSchedulerDto> rows = new ArrayList<>();
        for (long id = 1; id <= 7; id++) {
            GroupSchedulerDto row = submitted(id);
            row.setGroupId(id == 2 ? 12 : id == 5 ? 999 : 11);
            if (id == 6) row.setGroupId(null);
            row.setUserId(987);
            row.setUserFullName("Dummy author");
            row.setGroupName(id == 2 ? "SECRET-B" : "Dummy " + id);
            row.setHtmlHead(row.getGroupName() + " content");
            row.setSaveDate(new Date(1_800_000_000_000L));
            if (id == 3) row.setWhenToPublish(new Date(1_000L));
            if (id == 4) row.setWhenToPublish(null);
            rows.add(row);
        }
        return rows;
    }

    private static GroupSchedulerDto submitted(long id) {
        GroupSchedulerDto row = new GroupSchedulerDto();
        row.setId(id);
        row.setGroupId(11);
        row.setWhenToPublish(new Date(4_000_000_000_000L));
        return row;
    }

    private static Map<Long, String> state(List<GroupSchedulerDto> rows) {
        Map<Long, String> state = new LinkedHashMap<>();
        for (GroupSchedulerDto row : rows) state.put(row.getId(), row.getGroupId() + ":" + (row.getWhenToPublish() == null ? null : row.getWhenToPublish().getTime())
            + ":" + row.getHtmlHead() + ":" + row.getGroupName() + ":" + row.getUserId());
        return state;
    }
}
