package sk.iway.iwcm.editor.approve;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.util.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.ProcessItemAction;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.*;

/** Actual controller reads and predicates, with isolated identity, folder caches and external hooks. */
abstract class WebApproveAssignmentContract {
    private static final List<AutoCloseable> isolation = new ArrayList<>();
    private static MockedStatic<DocDB> docs;
    private static MockedStatic<GroupsDB> folders;
    private static MockedStatic<UsersDB> users;
    private static MockedStatic<CloudToolsForCore> cloud;
    private static MockedStatic<Adminlog> audit;
    private static MockedStatic<SendMail> mail;
    private static MockedStatic<WebjetEventPublisher> events;
    @FunctionalInterface protected interface SqlConnection { Connection open() throws Exception; }
    protected static SqlConnection sqlConnection;
    protected DocHistoryRepository histories;
    private WebApproveRestController controller;
    private Identity actor;
    private DocDB docCache;
    private GroupsDB groupCache;
    private boolean missingUser;
    private final Map<Integer, GroupDetails> groups = new LinkedHashMap<>();
    private final List<String> processed = new ArrayList<>();
    private final List<AutoCloseable> perTest = new ArrayList<>();

    protected abstract void openStore();
    protected abstract void closeStore();
    protected abstract Map<String, String> snapshot();

    /** Deny every fallback pool before factory creation, allowing only this controller's scratch SELECT. */
    @BeforeAll static void isolateRuntime() {
        isolation.add(mockStatic(DBPool.class, call -> {
            boolean approvalRead = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                frame.getClassName().equals(WebApproveRestController.class.getName()) && frame.getMethodName().equals("getPredicates")));
            if (sqlConnection != null && approvalRead && call.getMethod().getName().equals("getConnection") &&
                    Arrays.equals(call.getArguments(), new Object[] {"iwcm"})) return sqlConnection.open();
            throw new AssertionError("Default DBPool forbidden: " + call.getMethod().getName());
        }));
        var constants = mockStatic(Constants.class); isolation.add(constants);
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f076-dummy");
        isolation.add(mockStatic(InitServlet.class));
        docs = mockStatic(DocDB.class); isolation.add(docs);
        folders = mockStatic(GroupsDB.class); isolation.add(folders);
        users = mockStatic(UsersDB.class); isolation.add(users);
        cloud = mockStatic(CloudToolsForCore.class); isolation.add(cloud);
        audit = mockStatic(Adminlog.class); isolation.add(audit);
        mail = mockStatic(SendMail.class); isolation.add(mail);
        events = mockStatic(WebjetEventPublisher.class); isolation.add(events);
        var trees = mockStatic(GroupsTreeService.class); isolation.add(trees);
        trees.when(GroupsTreeService::getTrashDirPath).thenReturn("/System/Trash");
        var userGroups = mockStatic(UserGroupsDB.class); isolation.add(userGroups);
        userGroups.when(UserGroupsDB::getInstance).thenReturn(mock(UserGroupsDB.class));
    }

    @AfterAll static void releaseRuntime() throws Exception {
        sqlConnection = null;
        for (int i = isolation.size()-1; i >= 0; i--) isolation.get(i).close();
        isolation.clear();
    }

    @BeforeEach void setUp() {
        docs.reset(); folders.reset(); users.reset(); cloud.reset(); audit.reset(); mail.reset(); events.reset();
        groups.clear(); processed.clear(); missingUser = false;
        for (int id : new int[] {11, 22, 33, 90}) {
            GroupDetails group = new GroupDetails(); group.setGroupId(id);
            group.setDomainName(id == 22 ? "b.example.invalid" : id == 33 ? "c.example.invalid" : "a.example.invalid");
            group.setFullPath(id == 90 ? "/System/Trash/Deleted" : "/Dummy/"+id);
            groups.put(id, group);
        }
        groupCache = mock(GroupsDB.class);
        folders.when(GroupsDB::getInstance).thenReturn(groupCache);
        when(groupCache.getGroup(anyInt())).thenAnswer(call -> groups.get(call.<Integer>getArgument(0)));
        docCache = mock(DocDB.class);
        docs.when(DocDB::getInstance).thenReturn(docCache);
        when(docCache.getBasicDocDetails(anyInt(), eq(false))).thenAnswer(call -> currentPage(call.getArgument(0)));
        actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(42);
        when(actor.isAdmin()).thenReturn(true);
        when(actor.isAuthorized()).thenReturn(true);
        when(actor.isEnabledItem("menuWebpages")).thenReturn(true);
        when(actor.isDisabledItem("pageSave")).thenReturn(true);
        when(actor.getEditableGroups(true)).thenReturn("77");
        users.when(() -> UsersDB.getCurrentUser(any(jakarta.servlet.http.HttpServletRequest.class)))
            .thenAnswer(call -> missingUser ? null : actor);
        perTest.add(mockConstruction(DocEditorFields.class));
        // Isolate only list option providers; static processFromEntity, including the sentinel, stays real.
        perTest.add(mockConstruction(WebpagesService.class));
        openStore();
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        controller = spy(new WebApproveRestController(histories) {
            @Override public Prop getProp() { return prop; }
        });
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("groupId", "77"); request.setServerName("dummy.example.invalid");
        controller.setRequest(request);
        doAnswer(call -> {
            DocHistory row = call.getArgument(0);
            processed.add(row.getHistoryId()+":"+row.getDocId()+":"+row.getData());
            return call.callRealMethod();
        }).when(controller).processFromEntity(any(DocHistory.class), any(ProcessItemAction.class), anyInt());
    }

    @AfterEach void tearDown() throws Exception {
        try { closeStore(); }
        finally {
            sqlConnection = null;
            for (int i = perTest.size()-1; i >= 0; i--) perTest.get(i).close();
            perTest.clear();
        }
    }

    /** Unassigned, empty, similar numeric tokens and missing IDs never reach remapping or metadata enrichment. */
    @ParameterizedTest @ValueSource(longs = {9, 10, 11, 12, 13, 14, 101, 9999, -1})
    void refusesUnassignedOrMissingHistory(long id) {
        Map<String, String> before = snapshot();
        assertNull(controller.getOne(id));
        assertTrue(processed.isEmpty());
        assertReadOnly(before);
    }

    /** Missing session identity is denied before repository or legacy SQL access. */
    @Test void refusesMissingUser() {
        Map<String, String> before = snapshot();
        missingUser = true;
        clearInvocations(histories);
        assertNull(controller.getOne(7));
        verifyNoInteractions(histories);
        assertTrue(processed.isEmpty());
        assertReadOnly(before);
    }

    /** Stored H=7/doc=101 is authorized before swapping, even with an unrelated H=101/doc=7 present. */
    @ParameterizedTest @ValueSource(longs = {7, 8, 21})
    void permitsAssignedApproverWithoutSaveOrFolderEdit(long id) {
        Map<String, String> before = snapshot();
        DocHistory stored = fixtures().stream().filter(row -> row.getId() == id).findFirst().orElseThrow();
        DocHistory result = controller.getOne(id);
        assertNotNull(result);
        assertEquals(stored.getDocId(), result.getId());
        assertEquals(id, result.getDocId());
        assertEquals(stored.getTitle(), result.getTitle());
        assertEquals(stored.getAwaitingApprove(), result.getAwaitingApprove());
        assertEquals(stored.getSaveDate(), result.getSaveDate());
        assertEquals(WebpagesService.DATA_NOT_LOADED, result.getData());
        assertEquals(List.of(id+":"+stored.getDocId()+":"+stored.getData()), processed);
        assertReadOnly(before);
        verify(actor, never()).getEditableGroups(anyBoolean());
        verify(actor, never()).isDisabledItem("pageSave");
    }

    /** Detail, actual list and actual search retain exactly the existing domain/trash and historical-folder policy. */
    @ParameterizedTest
    @CsvSource({"0,7:8:17:20:21:22", "11,7:8:21:22", "22,17", "33,''", "999,7:8:17:20:21:22"})
    void matchesListAndSearchScope(int domain, String expected) {
        cloud.when(CloudToolsForCore::getDomainId).thenReturn(domain);
        compareReads(expected);
    }

    /** Existing fallback for an empty selected-domain name remains unchanged. */
    @Test void preservesEmptyDomainFallback() {
        cloud.when(CloudToolsForCore::getDomainId).thenReturn(11);
        groups.get(11).setDomainName("");
        compareReads("7:8:17:20:21:22");
    }

    /** Search ID still means doc ID; it cannot substitute a foreign history ID or remove assignment. */
    @ParameterizedTest @CsvSource({"101,7", "303,''", "7,''"})
    void preservesSearchDocIdentity(int docId, String expected) {
        Map<String, String> before = snapshot();
        var result = controller.searchItem(new HashMap<>(Map.of("searchId", Integer.toString(docId))), PageRequest.of(0, 100), new DocHistory());
        assertEquals(ids(expected), result.stream().map(row -> (long) row.getDocId()).sorted().toList());
        result.forEach(row -> assertEquals(WebpagesService.DATA_NOT_LOADED, row.getData()));
        assertReadOnly(before);
    }

    private void compareReads(String expected) {
        Map<String, String> before = snapshot();
        List<Long> allowed = ids(expected);
        var list = controller.getAllItems(PageRequest.of(0, 100));
        var search = controller.searchItem(new HashMap<>(), PageRequest.of(0, 100), new DocHistory());
        assertEquals(allowed, list.stream().map(row -> (long) row.getDocId()).sorted().toList());
        assertEquals(allowed, search.stream().map(row -> (long) row.getDocId()).sorted().toList());
        list.forEach(row -> assertEquals(WebpagesService.DATA_NOT_LOADED, row.getData()));
        search.forEach(row -> assertEquals(WebpagesService.DATA_NOT_LOADED, row.getData()));
        for (DocHistory stored : fixtures()) {
            DocHistory detail = controller.getOne(stored.getId());
            if (allowed.contains(stored.getId())) {
                assertNotNull(detail); assertEquals(stored.getDocId(), detail.getId());
                assertEquals(stored.getHistoryId(), detail.getDocId());
                assertEquals(WebpagesService.DATA_NOT_LOADED, detail.getData());
            } else assertNull(detail, "Excluded H="+stored.getId());
        }
        assertReadOnly(before);
    }

    private static List<Long> ids(String values) {
        return values.isEmpty() ? List.of() : Arrays.stream(values.split(":")).map(Long::valueOf).sorted().toList();
    }

    private void assertReadOnly(Map<String, String> before) {
        assertEquals(before, snapshot());
        for (var call : mockingDetails(histories).getInvocations()) assertTrue(
            List.of("findOne", "findAll", "existsById", "findById").contains(call.getMethod().getName()), "Unexpected repository effect: "+call);
        for (var call : mockingDetails(docCache).getInvocations()) assertEquals("getBasicDocDetails", call.getMethod().getName());
        for (var call : mockingDetails(groupCache).getInvocations()) assertEquals("getGroup", call.getMethod().getName());
        audit.verifyNoInteractions(); mail.verifyNoInteractions(); events.verifyNoInteractions();
    }

    protected static List<DocHistory> fixtures() {
        List<DocHistory> rows = new ArrayList<>();
        rows.add(history(7, 101, 11, ",42,")); rows.add(history(8, 102, 11, ",84,42,142,"));
        rows.add(history(9, 303, 11, ",84,")); rows.add(history(10, 304, 11, null));
        rows.add(history(11, 305, 11, "")); rows.add(history(12, 306, 11, ",142,"));
        rows.add(history(13, 307, 11, ",420,")); rows.add(history(14, 308, 11, "42"));
        rows.add(history(15, 309, 11, ",42,")); rows.add(history(16, 310, 90, ",42,"));
        rows.add(history(17, 311, 22, ",42,")); rows.add(history(18, 312, 11, ",42,"));
        rows.add(history(19, 313, 11, ",42,")); rows.add(history(20, 314, 99, ",42,"));
        DocHistory sentinel = history(21, 315, 11, ",42,"); sentinel.setData(WebpagesService.DATA_NOT_LOADED); rows.add(sentinel);
        rows.add(history(22, 316, 11, ",42,")); rows.add(history(101, 7, 11, ",84,"));
        return rows;
    }

    private static DocHistory history(int id, int docId, int groupId, String assignment) {
        DocHistory row = new DocHistory(); row.setId((long) id); row.setDocId(docId); row.setGroupId(groupId);
        row.setTitle("Dummy metadata H"+id); row.setData("Dummy stored body H"+id);
        row.setAwaitingApprove(assignment); row.setAuthorId(57); row.setSaveDate(new Date(1_800_000_000_000L));
        row.setVirtualPath("/dummy/h"+id+".html"); return row;
    }

    private static DocDetails currentPage(int docId) {
        if (docId == 312) return null;
        DocDetails page = new DocDetails(); page.setDocId(docId);
        page.setGroupId(docId == 309 ? 90 : docId == 313 ? 99 : docId == 311 || docId == 316 ? 22 : 11);
        return page;
    }
}
