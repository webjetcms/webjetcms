package sk.iway.iwcm.editor.approve;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.*;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveEntity;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveRepository;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UserBasicDto;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;

/** Exercises assigned approval decisions and their effects on pages, pending requests and notifications. */
class DocApprovalTest {
    private final Map<Long, DocHistory> rows = new LinkedHashMap<>();
    private final Map<Integer, DocDetails> pages = new LinkedHashMap<>();
    private static final List<AutoCloseable> isolation = new ArrayList<>();
    private static org.mockito.MockedStatic<UsersDB> users;
    private static org.mockito.MockedStatic<SendMail> mail;
    private static org.mockito.MockedStatic<GroupsDB> groupsStatic;
    private static org.mockito.MockedStatic<Prop> props;
    private DocHistoryRepository histories;
    private DocDetailsRepository documents;
    private EditorService editor;
    private Identity actor;
    private MockHttpServletRequest request;
    private GroupsApproveRepository approvals;
    private final Map<Integer, List<GroupsApproveEntity>> assignments = new LinkedHashMap<>();
    private Runnable beforeWrite;
    private int mails;


    /** Install blockers before any JPA factory or production class scan can initialize. */
    @BeforeAll
    static void isolateRuntime() {
        isolation.add(mockStatic(DBPool.class, call -> {
            throw new AssertionError("Default DBPool forbidden: " + call.getMethod().getName());
        }));
        var constants = mockStatic(Constants.class);
        isolation.add(constants);
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f077-dummy");
        isolation.add(mockStatic(InitServlet.class));
        isolation.add(mockStatic(Adminlog.class));
        isolation.add(mockStatic(WebjetEventPublisher.class));
        isolation.add(mockStatic(DocDB.class));
        groupsStatic = mockStatic(GroupsDB.class);
        isolation.add(groupsStatic);
        users = mockStatic(UsersDB.class);
        isolation.add(users);
        mail = mockStatic(SendMail.class);
        isolation.add(mail);
        props = mockStatic(Prop.class);
        isolation.add(props);
    }

    @AfterAll
    static void releaseRuntime() throws Exception {
        for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        isolation.clear();
    }

    @BeforeEach
    void setUp() {
        assignments.clear();
        beforeWrite = null;
        mails = 0;
        users.reset();
        mail.reset();
        mail.when(() -> SendMail.send(anyString(), anyString(), anyString(), anyString(), anyString(), any(jakarta.servlet.http.HttpServletRequest.class)))
            .thenAnswer(call -> { mails++; return true; });
        GroupsDB groups = mock(GroupsDB.class);
        groupsStatic.when(GroupsDB::getInstance).thenReturn(groups);
        when(groups.getGroup(anyInt())).thenAnswer(call -> {
            int id = call.getArgument(0);
            if (id != 1 && id != 11) return null;
            GroupDetails group = new GroupDetails();
            group.setGroupId(id);
            group.setParentGroupId(id == 11 ? 1 : 0);
            group.setDomainName("shared.example.invalid");
            return group;
        });
        when(groups.getGroupNamePath(anyInt())).thenReturn("/Dummy");
        Prop prop = mock(Prop.class, call -> call.getMethod().getReturnType() == String.class ? call.getArgument(0) : RETURNS_DEFAULTS.answer(call));
        props.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
        for (int id : new int[] {42, 84, 142, 57}) {
            UserDetails user = new Identity();
            user.setUserId(id);
            user.setAdmin(true);
            user.setAuthorized(true);
            user.setEmail("dummy" + id + "@example.invalid");
            user.setFirstName("Dummy " + id);
            users.when(() -> UsersDB.getUserCached(id)).thenReturn(user);
        }
        actor = (Identity) UsersDB.getUserCached(42);
        users.when(() -> UsersDB.getCurrentUser(any(jakarta.servlet.http.HttpServletRequest.class))).thenAnswer(call -> actor);
        approvals = mock(GroupsApproveRepository.class);
        when(approvals.findByGroup(any())).thenAnswer(call -> assignments.getOrDefault(call.<GroupDetails>getArgument(0).getGroupId(), List.of()));
        assign(11, 42, UsersDB.APPROVE_APPROVE);
        request = new MockHttpServletRequest();
        request.setServerName("example.invalid");
        request.setParameter("historyid", "7");
        request.setParameter("docid", "202"); // Never used as the mutation target.
        openStore();
        editor = mock(EditorService.class);
        doAnswer(call -> {
            DocHistory history = call.getArgument(0);
            DocDetails page = documents.findById(history.getDocId());
            page.setData(history.getData());
            documents.saveAndFlush(page);
            history.setAwaitingApprove(null);
            history.setApprovedBy(actor.getUserId());
            history.setDisapprovedBy(null);
            history.setActual(true);
            histories.saveAndFlush(history);
            return null;
        }).when(editor).approveDocHistory(any());
        when(editor.deleteWebpageLogic(anyInt(), any(), eq(true))).thenAnswer(call -> {
            int id = call.getArgument(0);
            documents.updateAvailableStatus(false, id);
            histories.updateAwaitingApprove("", id);
            return "success";
        });
    }

    private ApproveService service() { return new ApproveService(approvals, histories, request); }

    private boolean decide(String operation) { return decide(service(), operation); }

    private boolean decide(ApproveService service, String operation) {
        if (operation.endsWith("reject")) request.setParameter("zamietni", "yes");
        else request.removeParameter("zamietni");
        return operation.startsWith("delete") ? service.approveDocDelAction(histories, documents, editor)
            : service.approveDocAction(histories, documents, editor);
    }

    private void assign(int group, int user, int mode) {
        GroupsApproveEntity assignment = new GroupsApproveEntity();
        assignment.setUserId((long) user);
        assignment.setApproveMode(mode);
        assignments.computeIfAbsent(group, key -> new ArrayList<>()).add(assignment);
    }

    private DocHistory target() { return historyRows().stream().filter(row -> row.getId() == 7L).findFirst().orElseThrow(); }

    private void prepare(String operation) {
        DocHistory history = target();
        history.setIsDelete(operation.startsWith("delete"));
        replace(history);
        if (operation.startsWith("delete")) {
            DocDetails page = documents.findById(101);
            page.setAvailable(false);
            documents.saveAndFlush(page);
        }
    }

    static Stream<Arguments> deniedCases() {
        Stream<Arguments> common = Stream.of("other", "substring", "empty", "null", "commas", "invalid-assignment",
            "missing", "actual", "approved", "unrequested", "rejected", "type", "removed", "none", "notify", "disabled",
            "missing-group", "live-in-trash", "revision-in-trash").map(reason -> Arguments.of("edit-approve", reason));
        return Stream.concat(common, Stream.of(Arguments.of("edit-reject", "other"),
            Arguments.of("delete-approve", "type"), Arguments.of("delete-reject", "other")));
    }

    /** Every denied decision preserves both tables and cannot reach editor or mail. */
    @ParameterizedTest
    @MethodSource("deniedCases")
    void deniesInvalidOrUnassignedRequests(String operation, String reason) {
        prepare(operation);
        DocHistory history = target();
        switch (reason) {
            case "other" -> history.setAwaitingApprove(",84,");
            case "substring" -> history.setAwaitingApprove(",142,");
            case "empty" -> history.setAwaitingApprove("");
            case "null" -> history.setAwaitingApprove(null);
            case "commas" -> history.setAwaitingApprove(",,");
            case "invalid-assignment" -> history.setAwaitingApprove(",invalid,");
            case "missing" -> request.setParameter("historyid", "999");
            case "actual" -> history.setActual(true);
            case "approved" -> history.setApprovedBy(84);
            case "unrequested" -> history.setApprovedBy(0);
            case "rejected" -> history.setDisapprovedBy(84);
            case "type" -> history.setIsDelete(!history.getIsDelete());
            case "removed" -> assignments.clear();
            case "none" -> { assignments.clear(); assign(11, 42, UsersDB.APPROVE_NONE); }
            case "notify" -> { assignments.clear(); assign(11, 42, UsersDB.APPROVE_NOTIFY); }
            case "disabled" -> {
                UserDetails disabled = new UserDetails();
                disabled.setUserId(42);
                disabled.setAdmin(true);
                disabled.setAuthorized(false);
                users.when(() -> UsersDB.getUserCached(42)).thenReturn(disabled);
            }
            case "missing-group" -> history.setGroupId(999);
            case "live-in-trash" -> {
                pages.get(history.getDocId()).setGroupId(13);
                when(GroupsDB.getInstance().isInTrash(13)).thenReturn(true);
            }
            case "revision-in-trash" -> {
                history.setGroupId(1);
                assign(1, 42, UsersDB.APPROVE_APPROVE);
                when(GroupsDB.getInstance().isInTrash(1)).thenReturn(true);
            }
            default -> fail(reason);
        }
        replace(history);
        Map<String, String> before = snapshot();
        assertFalse(decide(operation));
        assertDenied(before);
    }

    /** Assigned first/second/root approvers retain permitted decisions and mutate the stored target only. */
    @ParameterizedTest
    @CsvSource({"edit-approve,11,0", "edit-reject,11,0", "delete-approve,11,0", "delete-reject,11,0",
        "edit-approve,1,0", "delete-reject,1,0", "edit-approve,11,3", "delete-approve,11,3", "edit-reject,11,3", "delete-reject,11,3"})
    void permitsAssignedDecisions(String operation, int group, int mode) {
        prepare(operation);
        assignments.clear();
        // Use symbolic constants: the CSV distinguishes first from second level.
        assign(group, 42, mode == 3 ? UsersDB.APPROVE_LEVEL2 : UsersDB.APPROVE_APPROVE);
        Map<String, String> before = snapshot();
        assertTrue(decide(operation));
        assertEquals(before.get("d202"), snapshot().get("d202"));
        assertEquals(before.get("h8"), snapshot().get("h8"));
        if (operation.equals("delete-reject")) {
            assertEquals(1, historyRows().size());
            assertTrue(documentRows().get(0).isAvailable());
        } else {
            assertEquals(2, historyRows().size());
            if (operation.equals("edit-reject")) assertEquals(42, target().getDisapprovedBy());
            else if (operation.equals("edit-approve")) {
                assertEquals(42, target().getApprovedBy());
                assertEquals("Requested", documentRows().get(0).getData());
                verify(editor).approveDocHistory(argThat(row -> row.getId() == 7 && row.getDocId() == 101));
            } else {
                assertFalse(documentRows().get(0).isAvailable());
                verify(editor).deleteWebpageLogic(eq(101), any(), eq(true));
            }
            assertTrue(target().getAwaitingApprove() == null || target().getAwaitingApprove().isEmpty());
        }
        assertEquals(1, mails);
        if (operation.endsWith("reject")) verifyNoInteractions(editor);
        Map<String, String> after = snapshot();
        int mailCount = mails;
        clearInvocations(editor);
        assertFalse(decide(operation));
        assertEquals(after, snapshot());
        assertEquals(mailCount, mails);
        verifyNoInteractions(editor);
    }

    /** Older edit requests with nullable flags retain the same pending approval behavior. */
    @ParameterizedTest
    @ValueSource(strings = {"edit-approve", "edit-reject"})
    void permitsLegacyNullableFlags(String operation) {
        DocHistory history = target();
        history.setIsDelete(null);
        history.setActual(null);
        replace(history);
        assertTrue(decide(operation));
        assertEquals(operation.endsWith("approve") ? 42 : -1, target().getApprovedBy());
        if (operation.endsWith("reject")) assertEquals(42, target().getDisapprovedBy());
    }

    /** A first-level approval transfers once; only the assigned second level can finish it. */
    @ParameterizedTest
    @ValueSource(strings = {"edit-approve", "delete-approve"})
    void transfersOnlyToAssignedSecondLevel(String operation) {
        prepare(operation);
        assign(11, 84, UsersDB.APPROVE_LEVEL2);
        Map<String, String> before = snapshot();
        ApproveService sameService = service();
        assertTrue(decide(sameService, operation));
        assertEquals(",84,", target().getAwaitingApprove());
        assertEquals(-1, target().getApprovedBy());
        assertEquals(before.get("d101"), snapshot().get("d101"));
        assertEquals(before.get("d202"), snapshot().get("d202"));
        assertEquals(before.get("h8"), snapshot().get("h8"));
        verifyNoInteractions(editor);
        Map<String, String> transferred = snapshot();
        int notified = mails;
        assertFalse(decide(sameService, operation));
        assertEquals(transferred, snapshot());
        assertEquals(notified, mails);
        actor = (Identity) UsersDB.getUserCached(84);
        assertTrue(decide(operation));
        if (operation.startsWith("edit")) assertEquals(84, target().getApprovedBy());
        else assertFalse(documentRows().get(0).isAvailable());
        assertEquals(before.get("h8"), snapshot().get("h8"));
    }

    /** A first-level rejection is final, and never becomes an approval or a level transfer. */
    @ParameterizedTest
    @ValueSource(strings = {"edit-reject", "delete-reject"})
    void rejectsAtFirstLevel(String operation) {
        prepare(operation);
        assign(11, 84, UsersDB.APPROVE_LEVEL2);
        assertTrue(decide(operation));
        assertNull(request.getAttribute("approvedToNextLevel"));
        assertEquals("true", request.getAttribute("rejected"));
        verifyNoInteractions(editor);
        if (operation.startsWith("edit")) assertEquals(42, target().getDisapprovedBy());
        else assertEquals(1, historyRows().size());
    }

    /** Current second-level authority alone cannot bypass the stored first-level assignment. */
    @ParameterizedTest
    @ValueSource(strings = {"edit-approve", "edit-reject", "delete-approve", "delete-reject"})
    void deniesUnassignedSecondLevel(String operation) {
        prepare(operation);
        assign(11, 84, UsersDB.APPROVE_LEVEL2);
        actor = (Identity) UsersDB.getUserCached(84);
        Map<String, String> before = snapshot();
        assertFalse(decide(operation));
        assertDenied(before);
    }

    /** Removing the actor while retaining another approver also revokes the stale stored assignment. */
    @ParameterizedTest
    @ValueSource(strings = {"edit-approve", "edit-reject", "delete-approve", "delete-reject"})
    void revokesChangedConfiguration(String operation) {
        prepare(operation);
        assignments.clear();
        assign(11, 84, UsersDB.APPROVE_APPROVE);
        Map<String, String> before = snapshot();
        assertFalse(decide(operation));
        assertDenied(before);
    }

    /** Rejection rechecks state in the database before changing the page or notifying users. */
    @ParameterizedTest
    @ValueSource(strings = {"edit-reject", "delete-reject"})
    void rejectionRechecksCompletedRequest(String operation) {
        prepare(operation);
        DocHistory completed = target();
        completed.setAwaitingApprove("");
        completed.setDisapprovedBy(84);
        beforeWrite = () -> replace(completed);
        assertFalse(decide(operation));
        assertEquals(84, target().getDisapprovedBy());
        assertEquals("", target().getAwaitingApprove());
        verifyNoInteractions(editor);
        assertEquals(0, mails);
        assertNull(request.getAttribute("approved"));
        assertNull(request.getAttribute("rejected"));
    }

    /** A changed assignment or target defeats the pending write, including the level-transfer branch. */
    @ParameterizedTest
    @CsvSource({"edit-approve,assignment", "delete-approve,assignment", "edit-approve,target", "delete-approve,type"})
    void rechecksTransferStateAtWrite(String operation, String change) {
        prepare(operation);
        assign(11, 84, UsersDB.APPROVE_LEVEL2);
        DocHistory changed = target();
        if (change.equals("assignment")) changed.setAwaitingApprove(",84,");
        else if (change.equals("target")) changed.setDocId(202);
        else changed.setIsDelete(false);
        beforeWrite = () -> replace(changed);
        assertFalse(decide(operation));
        assertEquals(0, mails);
        verifyNoInteractions(editor);
        assertNull(request.getAttribute("approvedToNextLevel"));
        assertEquals(change.equals("assignment") ? ",84," : ",,42,,", target().getAwaitingApprove());
    }

    /** Stored first-level IDs cannot be used to replay or reject the second level. */
    @ParameterizedTest
    @ValueSource(strings = {"edit-approve", "edit-reject", "delete-approve", "delete-reject"})
    void rejectsMixedSecondLevelAssignment(String operation) {
        prepare(operation);
        assign(11, 84, UsersDB.APPROVE_LEVEL2);
        DocHistory history = target();
        history.setAwaitingApprove(",42,84,");
        replace(history);
        Map<String, String> before = snapshot();
        assertFalse(decide(operation));
        assertDenied(before);
    }

    /** The original assignment stays stored until the editor saves its normal result. */
    @ParameterizedTest
    @ValueSource(strings = {"edit-approve", "delete-approve"})
    void editorDenialKeepsOriginalAssignment(String operation) {
        prepare(operation);
        Map<String, String> before = snapshot();
        if (operation.startsWith("edit")) {
            doAnswer(call -> {
                assertEquals(before, snapshot(), "No intermediate approval state may be persisted before the editor");
                DocHistory history = call.getArgument(0);
                history.setApprovedBy(42);
                history.setDisapprovedBy(null);
                history.setActual(true);
                history.setAwaitingApprove(null);
                throw new IllegalArgumentException("Denied");
            }).when(editor).approveDocHistory(any());
            assertThrows(IllegalArgumentException.class, () -> decide(operation));
        } else {
            when(editor.deleteWebpageLogic(anyInt(), any(), anyBoolean())).thenAnswer(call -> {
                assertEquals(before, snapshot(), "No intermediate approval state may be persisted before the editor");
                return "Denied";
            });
            assertFalse(decide(operation));
        }
        assertEquals(before, snapshot());
        assertEquals(0, mails);
        assertNull(request.getAttribute("approved"));
    }

    /** An earlier APPROVE_NONE evaluation must not leave self-approval authority in this request. */
    @Test
    void clearsPreviousAuthority() {
        ApproveService service = service();
        assignments.clear();
        assign(11, 42, UsersDB.APPROVE_NONE);
        service.loadApproveTables(11);
        assertTrue(service.isSelfApproved());
        Map<String, String> before = snapshot();
        assertFalse(decide(service, "edit-reject"));
        assertDenied(before);
    }

    private void assertDenied(Map<String, String> before) {
        assertEquals(before, snapshot());
        verifyNoInteractions(editor);
        assertEquals(0, mails);
        assertNull(request.getAttribute("approved"));
        assertNull(request.getAttribute("rejected"));
        assertNull(request.getAttribute("approvedToNextLevel"));
        assertNotNull(request.getAttribute("message"));
    }

    private Map<String, String> snapshot() {
        Map<String, String> result = new LinkedHashMap<>();
        for (DocHistory row : historyRows()) result.put("h" + row.getId(), row.getDocId() + ":" + row.getGroupId() + ":" + row.getAwaitingApprove()
            + ":" + row.getApprovedBy() + ":" + row.getDisapprovedBy() + ":" + row.getActual() + ":" + row.getIsDelete() + ":" + row.getData() + ":" + row.getSyncStatus());
        for (DocDetails row : documentRows()) result.put("d" + row.getDocId(), row.getGroupId() + ":" + row.getData() + ":" + row.isAvailable() + ":" + row.getSyncStatus());
        return result;
    }

    private static List<DocHistory> fixtures() {
        List<DocHistory> result = new ArrayList<>();
        for (int id : new int[] {7, 8}) {
            DocHistory history = new DocHistory();
            history.setId((long) id);
            history.setDocId(id == 7 ? 101 : 202);
            history.setGroupId(11);
            history.setAuthorId(57);
            UserBasicDto author = new UserBasicDto();
            author.setEmail("author@example.invalid");
            history.setUserDetails(author);
            history.setTitle("Dummy");
            history.setData("Requested");
            history.setAwaitingApprove(",,42,,");
            history.setApprovedBy(-1);
            history.setActual(false);
            history.setIsDelete(false);
            history.setPublicable(false);
            history.setSyncStatus(1);
            result.add(history);
        }
        return result;
    }

    private static List<DocDetails> pageFixtures() {
        List<DocDetails> result = new ArrayList<>();
        for (int id : new int[] {101, 202}) {
            DocDetails page = new DocDetails();
            page.setDocId(id);
            page.setGroupId(11);
            page.setTitle("Dummy");
            page.setData("Original");
            page.setAvailable(true);
            page.setSyncStatus(1);
            result.add(page);
        }
        return result;
    }

    private void openStore() {
        fixtures().forEach(row -> rows.put(row.getId(), copy(row)));
        pageFixtures().forEach(page -> pages.put(page.getDocId(), copy(page)));
        histories = mock(DocHistoryRepository.class);
        documents = mock(DocDetailsRepository.class);
        when(documents.getGroupId(anyInt())).thenAnswer(call -> {
            DocDetails page = pages.get(call.<Integer>getArgument(0));
            return page == null ? null : Long.valueOf(page.getGroupId());
        });
        when(histories.findById(anyLong())).thenAnswer(call -> Optional.ofNullable(rows.get(call.getArgument(0))).map(DocApprovalTest::copy));
        when(histories.saveAndFlush(any())).thenAnswer(call -> {
            DocHistory row = call.getArgument(0);
            rows.put(row.getId(), copy(row));
            return row;
        });
        when(histories.updatePendingApprovalState(any(DocHistory.class), anyString(), nullable(Integer.class)))
            .thenAnswer(call -> {
                runBeforeWrite();
                DocHistory snapshot = call.getArgument(0);
                DocHistory row = rows.get(snapshot.getId());
                if (!pending(row, snapshot, snapshot.getAwaitingApprove())) return 0;
                row.setAwaitingApprove(call.getArgument(1));
                row.setDisapprovedBy(call.getArgument(2));
                row.setSyncStatus(1);
                return 1;
            });
        when(histories.deletePendingApproval(any(DocHistory.class))).thenAnswer(call -> {
            runBeforeWrite();
            DocHistory snapshot = call.getArgument(0);
            DocHistory row = rows.get(snapshot.getId());
            if (!pending(row, snapshot, snapshot.getAwaitingApprove()) || !Boolean.TRUE.equals(row.getIsDelete())) return 0;
            rows.remove(row.getId());
            return 1;
        });
        doAnswer(call -> {
            rows.values().stream().filter(row -> row.getDocId() == call.<Integer>getArgument(1)).forEach(row -> row.setAwaitingApprove(call.getArgument(0)));
            return null;
        }).when(histories).updateAwaitingApprove(anyString(), anyInt());
        when(documents.findById(anyInt())).thenAnswer(call -> copy(pages.get(call.getArgument(0))));
        when(documents.saveAndFlush(any())).thenAnswer(call -> {
            DocDetails page = call.getArgument(0);
            pages.put(page.getDocId(), copy(page));
            return page;
        });
        doAnswer(call -> {
            pages.get(call.getArgument(1)).setAvailable(call.getArgument(0));
            return null;
        }).when(documents).updateAvailableStatus(anyBoolean(), anyInt());
    }

    private List<DocHistory> historyRows() { return rows.values().stream().map(DocApprovalTest::copy).toList(); }
    private List<DocDetails> documentRows() { return pages.values().stream().map(DocApprovalTest::copy).toList(); }
    private void replace(DocHistory history) { rows.put(history.getId(), copy(history)); }

    private void runBeforeWrite() {
        if (beforeWrite != null) {
            Runnable change = beforeWrite;
            beforeWrite = null;
            change.run();
        }
    }

    private static boolean pending(DocHistory row, DocHistory snapshot, String awaiting) {
        return row != null && row.getDocId() == snapshot.getDocId() && row.getGroupId() == snapshot.getGroupId()
            && !Boolean.TRUE.equals(row.getActual()) && Integer.valueOf(-1).equals(row.getApprovedBy())
            && (row.getDisapprovedBy() == null || row.getDisapprovedBy() <= 0)
            && java.util.Objects.equals(row.getIsDelete(), snapshot.getIsDelete()) && awaiting.equals(row.getAwaitingApprove()) && !awaiting.isEmpty();
    }

    private static DocHistory copy(DocHistory row) {
        DocHistory result = new DocHistory();
        result.setId(row.getId());
        result.setDocId(row.getDocId());
        result.setGroupId(row.getGroupId());
        result.setAuthorId(row.getAuthorId());
        result.setUserDetails(row.getUserDetails());
        result.setTitle(row.getTitle());
        result.setData(row.getData());
        result.setAwaitingApprove(row.getAwaitingApprove());
        result.setApprovedBy(row.getApprovedBy());
        result.setDisapprovedBy(row.getDisapprovedBy());
        result.setActual(row.getActual());
        result.setIsDelete(row.getIsDelete());
        result.setPublicable(row.getPublicable());
        result.setSyncStatus(row.getSyncStatus());
        return result;
    }

    private static DocDetails copy(DocDetails page) {
        DocDetails result = new DocDetails();
        result.setDocId(page.getDocId());
        result.setGroupId(page.getGroupId());
        result.setTitle(page.getTitle());
        result.setData(page.getData());
        result.setAvailable(page.isAvailable());
        result.setSyncStatus(page.getSyncStatus());
        return result;
    }
}
