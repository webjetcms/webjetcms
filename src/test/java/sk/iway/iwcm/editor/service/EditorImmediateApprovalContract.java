package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import sk.iway.iwcm.*;
import sk.iway.iwcm.components.seo.rest.PageKeywordsService;
import sk.iway.iwcm.components.structuremirroring.DocMirroringServiceV9;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveEntity;
import sk.iway.iwcm.components.users.groups_approve.GroupsApproveRepository;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.system.spring.events.WebjetEvent;
import sk.iway.iwcm.system.spring.events.WebjetEventType;
import sk.iway.iwcm.users.UserBasicDto;
import sk.iway.iwcm.users.UsersDB;

/** Runs the real editor permission and immediate publication decision, directly and through F-077. */
abstract class EditorImmediateApprovalContract {
    protected static final long NOW = 2000000000000L;
    private static final List<AutoCloseable> isolation = new ArrayList<>();
    private static MockedStatic<Constants> constants;
    private static MockedStatic<DocDB> docStatics;
    private static MockedStatic<GroupsDB> groupStatics;
    private static MockedStatic<UsersDB> users;
    private static MockedStatic<MultigroupMappingDB> mappings;
    private static MockedStatic<Prop> props;
    private static MockedStatic<SendMail> mail;
    private static MockedStatic<WebjetEventPublisher> events;
    private static MockedStatic<PlannedAccess> planned;
    protected DocDetailsRepository documents;
    protected DocHistoryRepository histories;
    private DocDB cache;
    private GroupsDB groups;
    private Identity actor;
    private MockHttpServletRequest request;
    private EditorService editor;
    private final PageKeywordsService phrases = mock(PageKeywordsService.class);
    private ApproveService approvals;
    private int currentGroup;

    protected abstract void openStore();
    protected abstract void closeStore();
    protected abstract List<DocDetails> pages();
    protected abstract List<DocHistory> historyRows();
    protected abstract void removePage(int id);

    /** Block fallback pools and isolate bootstrap hooks before any persistence factory is created. */
    @BeforeAll
    static void isolateRuntime() {
        isolation.add(mockStatic(DBPool.class, call -> {
            throw new AssertionError("Default DBPool forbidden: " + call.getMethod().getName());
        }));
        constants = mockStatic(Constants.class); isolation.add(constants);
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f078-dummy");
        isolation.add(mockStatic(InitServlet.class));
        isolation.add(mockStatic(Adminlog.class));
        events = mockStatic(WebjetEventPublisher.class); isolation.add(events);
        docStatics = mockStatic(DocDB.class); isolation.add(docStatics);
        groupStatics = mockStatic(GroupsDB.class); isolation.add(groupStatics);
        users = mockStatic(UsersDB.class); isolation.add(users);
        mappings = mockStatic(MultigroupMappingDB.class); isolation.add(mappings);
        mail = mockStatic(SendMail.class); isolation.add(mail);
        props = mockStatic(Prop.class); isolation.add(props);
        planned = mockStatic(PlannedAccess.class); isolation.add(planned);
        var titleSync = mockStatic(GroupsService.class);
        isolation.add(titleSync);
        titleSync.when(() -> GroupsService.canSyncTitle(eq(101), anyInt())).thenReturn(true);
        isolation.add(mockStatic(TemplatesDB.class));
    }

    @AfterAll
    static void releaseRuntime() throws Exception {
        for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        isolation.clear();
    }

    @BeforeEach
    void setUp() {
        docStatics.reset(); groupStatics.reset(); users.reset(); mappings.reset();
        events.reset(); mail.reset();
        planned.reset();
        constants.when(() -> Constants.getString("webpagesFunctionsPerms")).thenReturn("menuWebpages|cmp_news");
        constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(false);
        cache = mock(DocDB.class);
        when(cache.getDocLink(anyInt(), nullable(String.class), isNull())).thenReturn("/dummy.html");
        groups = mock(GroupsDB.class);
        DocDBForTest.stubInstances(docStatics, cache);
        groupStatics.when(GroupsDB::getInstance).thenReturn(groups);
        groupStatics.when(() -> GroupsDB.isGroupEditable(any(), anyInt())).thenCallRealMethod();
        users.when(() -> UsersDB.checkUserPerms(any(), anyString())).thenCallRealMethod();
        for (int id : new int[] {11, 22, 33}) {
            GroupDetails group = new GroupDetails();
            group.setGroupId(id);
            group.setParentGroupId(0);
            group.setDomainName(id == 22 ? "shared-b.example.invalid" : "shared-a.example.invalid");
            when(groups.getGroup(id)).thenReturn(group);
            when(groups.getDomain(id)).thenReturn(group.getDomainName());
            when(groups.getParents(id)).thenReturn("0");
        }
        when(groups.getGroupNamePath(anyInt())).thenReturn("/Dummy");
        actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(42);
        when(actor.isAdmin()).thenReturn(true);
        when(actor.isAuthorized()).thenReturn(true);
        when(actor.isEnabledItem("menuWebpages")).thenReturn(true);
        when(actor.getEditableGroups(true)).thenReturn("11");
        when(actor.getEditablePages()).thenReturn("");
        when(actor.getEmail()).thenReturn("approver@example.invalid");
        when(actor.getFullName()).thenReturn("Dummy approver");
        users.when(() -> UsersDB.getUserCached(42)).thenReturn(actor);
        Identity author = new Identity();
        author.setUserId(57);
        author.setEmail("author@example.invalid");
        users.when(() -> UsersDB.getUserCached(57)).thenReturn(author);
        users.when(() -> UsersDB.getCurrentUser(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(actor);
        Prop prop = mock(Prop.class, call -> call.getMethod().getReturnType() == String.class
            ? call.getArgument(0) : RETURNS_DEFAULTS.answer(call));
        props.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
        request = new MockHttpServletRequest();
        request.setServerName("example.invalid");
        request.setParameter("historyid", "7");
        request.setParameter("docid", "202");
        currentGroup = 22;
        openStore();
        // This adapter reloads the current stored page, without permitting the legacy default DBPool.
        when(cache.getDoc(anyInt(), eq(-1), eq(false))).thenAnswer(call ->
            pages().stream().filter(page -> page.getDocId() == call.<Integer>getArgument(0)).findFirst().orElse(null));
        GroupsApproveRepository assignments = mock(GroupsApproveRepository.class);
        GroupsApproveEntity assignment = new GroupsApproveEntity();
        assignment.setUserId(42L);
        assignment.setApproveMode(UsersDB.APPROVE_APPROVE);
        when(assignments.findByGroup(any())).thenAnswer(call ->
            call.<GroupDetails>getArgument(0).getGroupId() != 33 ? List.of(assignment) : List.of());
        approvals = new ApproveService(assignments, histories, request);
        editor = new EditorService();
        ReflectionTestUtils.setField(editor, "pageKeywords", phrases);
        ReflectionTestUtils.setField(editor, "currentUser", actor);
        ReflectionTestUtils.setField(editor, "docRepo", documents);
        ReflectionTestUtils.setField(editor, "historyRepo", histories);
        ReflectionTestUtils.setField(editor, "docDB", cache);
        ReflectionTestUtils.setField(editor, "groupsDB", groups);
        ReflectionTestUtils.setField(editor, "prop", prop);
        ReflectionTestUtils.setField(editor, "request", request);
        ReflectionTestUtils.setField(editor, "now", NOW);
    }

    @AfterEach
    void tearDown() { closeStore(); }

    /** A scheduled revision may still need approval. Only the stored approval list distinguishes these cases. */
    @ParameterizedTest
    @NullAndEmptySource
    void reloadsApprovalStateForScheduledRevision(String clearedApprovers) {
        DocHistory history = target();
        history.setPublicable(true);
        histories.saveAndFlush(history);

        DocDetails pending = editor.getDoc(101, 7);
        assertTrue(pending.isPublicable());
        assertTrue(pending.isHistoryAwaitingApprove());

        history.setAwaitingApprove(clearedApprovers);
        histories.saveAndFlush(history);
        DocDetails scheduled = editor.getDoc(101, 7);
        assertTrue(scheduled.isPublicable());
        assertFalse(scheduled.isHistoryAwaitingApprove());
    }

    static Stream<Arguments> deniedCases() {
        return cases("current-folder", "missing-page", "snapshot", "destination", "missing-destination",
            "page-save", "module", "current-access-group", "snapshot-access-group");
    }

    static Stream<Arguments> allowedCases() {
        return cases("both-folders", "explicit-current", "global-folders", "linked-current", "explicit-in-place",
            "linked-in-place", "move-a-to-b", "seo-failure", "shared-editor-module", "access-groups",
            "planned-enabled-ordinary", "planned-disabled-publicable");
    }

    private static Stream<Arguments> cases(String... modes) {
        return Stream.of(modes).flatMap(mode -> Stream.of(false, true).map(service -> Arguments.of(mode, service)));
    }

    /** Historical scope alone never authorizes a current page or an unauthorized resulting folder. */
    @ParameterizedTest
    @MethodSource("deniedCases")
    void deniesBeforeAnyApprovalEffect(String mode, boolean throughService) {
        DocHistory history = target();
        switch (mode) {
            case "missing-page" -> removePage(101);
            case "snapshot" -> {
                when(actor.getEditableGroups(true)).thenReturn("22");
            }
            case "destination" -> {
                when(actor.getEditableGroups(true)).thenReturn("22");
                when(actor.getEditablePages()).thenReturn("101");
            }
            case "missing-destination" -> {
                when(actor.getEditableGroups(true)).thenReturn("");
                when(groups.getGroup(11)).thenReturn(null);
            }
            case "page-save" -> when(actor.isDisabledItem("pageSave")).thenReturn(true);
            case "module" -> when(actor.isEnabledItem("menuWebpages")).thenReturn(false);
            case "current-access-group", "snapshot-access-group" -> {
                when(actor.getEditableGroups(true)).thenReturn("11,22");
                constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(true);
                docStatics.when(() -> DocDB.canAccess(any(), eq(actor), eq(true))).thenAnswer(call ->
                    call.<DocDetails>getArgument(0).getGroupId() == (mode.equals("current-access-group") ? 11 : 22));
            }
            default -> { }
        }
        Map<String, String> before = snapshot();
        clearInvocations(documents, histories, cache);
        try (var fields = mockConstruction(DocEditorFields.class, withSettings().defaultAnswer(CALLS_REAL_METHODS),
                (mock, context) -> doNothing().when(mock).fromDocDetails(any(), anyBoolean(), anyBoolean()))) {
            if (throughService && (mode.equals("missing-page") || mode.equals("missing-destination"))) {
                assertFalse(approvals.approveDocAction(histories, documents, editor));
            } else {
                RuntimeException denied = assertThrows(RuntimeException.class, () -> approve(history, throughService));
                assertTrue(List.of("admin.editPage.error", "error.userNotLogged").contains(denied.getMessage()),
                    "The real editor must reject permissions, rather than fail in fixture/bootstrap code: " + denied);
            }
        }
        assertEquals(before, snapshot());
        assertEquals(",42,", history.getAwaitingApprove());
        assertEquals(-1, history.getApprovedBy());
        assertFalse(history.getActual());
        assertFalse(history.isAvailable());
        assertNull(history.getApproveDate());
        events.verifyNoInteractions();
        mail.verifyNoInteractions();
        verify(cache, never()).publishDocHistory(any());
        verify(cache, never()).readPagesToPublic();
        verify(cache, never()).updateInternalCaches(anyInt());
        verifyNoInteractions(phrases);
        docStatics.verify(() -> DocDB.saveDoc(any(DocDetails.class)), never());
        docStatics.verify(() -> DocDB.udpdatePerexGroupDoc(anyInt(), any()), never());
        docStatics.verify(() -> DocDB.changeGroupTitle(anyInt(), anyInt(), anyString()), never());
        assertNull(request.getAttribute("approved"));
        assertNull(request.getAttribute("rejected"));
        assertNull(request.getAttribute("approvedToNextLevel"));
        verify(histories, never()).save(any());
        verify(histories, never()).saveAndFlush(any());
        verify(histories, never()).updatePendingApprovalState(any(), any(), any());
        verify(documents, never()).save(any());
    }

    /** Existing explicit, global, linked-page and shared editor permissions retain the normal-save policy. */
    @ParameterizedTest
    @MethodSource("allowedCases")
    void permitsAuthorizedCurrentPageAndDestination(String mode, boolean throughService) {
        switch (mode) {
            case "explicit-current" -> when(actor.getEditablePages()).thenReturn("101");
            case "global-folders" -> when(actor.getEditableGroups(true)).thenReturn("");
            case "linked-current" -> linkedGrant();
            case "explicit-in-place", "linked-in-place" -> {
                currentGroup = 11;
                DocDetails page = pages().stream().filter(row -> row.getDocId() == 101).findFirst().orElseThrow();
                page.setGroupId(11);
                documents.saveAndFlush(page);
                when(actor.getEditableGroups(true)).thenReturn("33");
                if (mode.equals("explicit-in-place")) when(actor.getEditablePages()).thenReturn("101");
                else linkedGrant();
            }
            case "shared-editor-module" -> {
                when(actor.isEnabledItem("menuWebpages")).thenReturn(false);
                when(actor.isEnabledItem("cmp_news")).thenReturn(true);
                when(actor.getEditableGroups(true)).thenReturn("11,22");
            }
            case "access-groups" -> {
                when(actor.getEditableGroups(true)).thenReturn("11,22");
                constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(true);
                docStatics.when(() -> DocDB.canAccess(any(), eq(actor), eq(true))).thenReturn(true);
            }
            case "move-a-to-b" -> {
                DocDetails page = pages().stream().filter(row -> row.getDocId() == 101).findFirst().orElseThrow();
                page.setGroupId(11);
                documents.saveAndFlush(page);
                DocHistory history = target();
                history.setGroupId(22);
                histories.saveAndFlush(history);
                when(actor.getEditableGroups(true)).thenReturn("11,22");
            }
            case "seo-failure" -> {
                when(actor.getEditableGroups(true)).thenReturn("11,22");
                doThrow(new IllegalStateException("SEO unavailable")).when(phrases).sync(any(), eq(11), isNull());
            }
            case "planned-enabled-ordinary" -> {
                planned.when(PlannedAccess::enabled).thenReturn(true);
                when(actor.getEditableGroups(true)).thenReturn("11,22");
            }
            case "planned-disabled-publicable" -> {
                DocHistory history = target();
                history.setPublicable(true);
                histories.saveAndFlush(history);
                when(actor.getEditableGroups(true)).thenReturn("11,22");
            }
            default -> when(actor.getEditableGroups(true)).thenReturn("11,22");
        }
        int originalGroupId = pages().stream().filter(row -> row.getDocId() == 101).findFirst().orElseThrow().getGroupId();
        Map<String, String> before = snapshot();
        DocHistory history = target();
        List<WebjetEventType> published = new ArrayList<>();
        events.when(() -> WebjetEventPublisher.publishEvent(any())).thenAnswer(call -> {
            WebjetEvent<?> event = call.getArgument(0);
            DocDetails payload = assertInstanceOf(DocDetails.class, event.getSource());
            assertEquals(101, payload.getDocId());
            assertEquals(42, payload.getHistoryApprovedBy());
            assertTrue(payload.isHistoryActual());
            assertTrue(payload.isAvailable());
            if (event.getEventType() == WebjetEventType.ON_START) assertEquals(before, snapshot());
            published.add(event.getEventType());
            return null;
        });
        try (var fields = mockConstruction(DocEditorFields.class, withSettings().defaultAnswer(CALLS_REAL_METHODS),
                (mock, context) -> doNothing().when(mock).fromDocDetails(any(), anyBoolean(), anyBoolean()))) {
            assertTrue(approve(history, throughService));
        }
        Map<String, String> after = snapshot();
        assertEquals(before.keySet(), after.keySet());
        for (String key : before.keySet()) {
            if (!key.equals("d101") && !key.equals("h7")) assertEquals(before.get(key), after.get(key), key);
        }
        DocDetails saved = pages().stream().filter(page -> page.getDocId() == 101).findFirst().orElseThrow();
        assertEquals(mode.equals("move-a-to-b") ? 22 : 11, saved.getGroupId());
        assertEquals("Requested", saved.getData());
        assertTrue(saved.isAvailable());
        DocHistory approved = target();
        assertEquals(101, approved.getDocId());
        assertEquals(42, approved.getApprovedBy());
        assertNull(approved.getAwaitingApprove());
        assertNull(approved.getDisapprovedBy());
        assertTrue(approved.getActual());
        if (originalGroupId != saved.getGroupId()) {
            verify(phrases).sync(argThat(doc -> doc.getDocId() == 101), eq(saved.getGroupId()), isNull());
        } else verifyNoInteractions(phrases);
        assertEquals(new Date(NOW), approved.getApproveDate());
        verify(cache).getDoc(101, -1, false);
        verify(cache).updateInternalCaches(101);
        docStatics.verify(() -> DocDB.changeGroupTitle(saved.getGroupId(), 101, "Dummy requested"));
        docStatics.verify(() -> DocDB.udpdatePerexGroupDoc(eq(101), any()));
        events.verify(() -> WebjetEventPublisher.publishEvent(any()), times(2));
        assertEquals(List.of(WebjetEventType.ON_START, WebjetEventType.AFTER_SAVE), published);
        if (throughService) {
            assertEquals("true", request.getAttribute("approved"));
            mail.verify(() -> SendMail.send(anyString(), anyString(), anyString(), anyString(), anyString(), eq(request)));
        } else mail.verifyNoInteractions();
    }

    /** Approving a scheduled move must leave the destination unchanged until the publication date. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void assignsDefaultPageOnlyWhenApprovalPublishes(boolean future) {
        when(actor.getEditableGroups(true)).thenReturn("11,22");
        var folder = groups.getGroup(11);
        folder.setDefaultDocId(-1);
        when(groups.setGroup(folder)).thenAnswer(call -> {
            verify(cache).updateInternalCaches(101);
            return true;
        });
        var history = target();
        if (future) {
            history.setPublishAfterStart(true);
            history.setPublishStartDate(new Date(NOW + 60000));
        }
        try (var fields = mockConstruction(DocEditorFields.class, withSettings().defaultAnswer(CALLS_REAL_METHODS),
                (mock, context) -> doNothing().when(mock).fromDocDetails(any(), anyBoolean(), anyBoolean()))) {
            editor.approveDocHistory(history);
        }
        assertEquals(future ? -1 : 101, folder.getDefaultDocId());
        verify(groups, times(future ? 0 : 1)).setGroup(folder);
        if (future) verifyNoInteractions(phrases);
    }

    /** Publish approved content and access rules to existing copies before completing approval. */
    @ParameterizedTest
    @ValueSource(strings = {"immediate", "shared-order", "future", "copy-failure", "trash", "all-trash"})
    void synchronizesCopiesOnlyWhenPublished(String mode) {
        when(actor.getEditableGroups(true)).thenReturn("11,22");
        boolean keepOrder = !mode.equals("shared-order");
        constants.when(() -> Constants.getBoolean("multiGroupKeepSortPriority")).thenReturn(keepOrder);
        DocHistory history = target();
        history.setPasswordProtected("8");
        history.setSortPriority(10);
        if (mode.equals("future")) {
            history.setPublishAfterStart(true);
            history.setPublishStartDate(new Date(NOW + 60000));
        }

        List<DocDetails> copies = List.of(page(303, 22), page(404, 33));
        if (mode.equals("trash") || mode.equals("all-trash")) when(groups.isInTrash(33)).thenReturn(true);
        if (mode.equals("all-trash")) copies.get(0).setGroupId(33);
        copies.get(0).setExternalLink("/master/");
        for (DocDetails copy : copies) {
            copy.setVirtualPath("/copy-" + copy.getDocId());
            copy.setSortPriority(copy.getGroupId());
            when(cache.getBasicDocDetails(copy.getDocId(), false)).thenReturn(copy);
        }
        mappings.when(() -> MultigroupMappingDB.getSlaveDocIds(101)).thenReturn(List.of(303, 404));
        List<Integer> writes = new ArrayList<>();
        docStatics.when(() -> DocDB.saveDoc(any(DocDetails.class))).thenAnswer(call -> {
            DocDetails saved = call.getArgument(0);
            DocDetails copy = copies.get(writes.size());
            writes.add(saved.getDocId());
            assertEquals("Requested", saved.getData());
            assertEquals("8", saved.getPasswordProtected());
            assertEquals(copy.getGroupId(), saved.getGroupId());
            assertEquals(copy.getVirtualPath(), saved.getVirtualPath());
            assertEquals(copy.getExternalLink(), saved.getExternalLink());
            assertEquals(keepOrder ? copy.getSortPriority() : 10, saved.getSortPriority());
            if (saved.getDocId() == 303) assertEquals(77, saved.getSyncId());
            else assertTrue(saved.getSyncId() <= 0);
            return !(mode.equals("copy-failure") && saved.getDocId() == 404);
        });

        try (var mirrors = mockStatic(DocMirroringServiceV9.class);
             var fields = mockConstruction(DocEditorFields.class, withSettings().defaultAnswer(CALLS_REAL_METHODS),
                 (mock, context) -> doNothing().when(mock).fromDocDetails(any(), anyBoolean(), anyBoolean()))) {
            mirrors.when(() -> DocMirroringServiceV9.getSyncId(303)).thenReturn(77);
            if (mode.equals("copy-failure")) {
                assertThrows(IllegalStateException.class, () -> editor.approveDocHistory(history));
                assertEquals(",42,", target().getAwaitingApprove());
            } else {
                editor.approveDocHistory(history);
                assertEquals(42, target().getApprovedBy());
            }
        }
        var expected = switch (mode) {
            case "future", "all-trash" -> List.<Integer>of();
            case "trash" -> List.of(303);
            default -> List.of(303, 404);
        };
        assertEquals(expected, writes);
    }

    private void linkedGrant() {
        MultigroupMapping mapping = new MultigroupMapping();
        mapping.setDocId(303);
        mappings.when(() -> MultigroupMappingDB.getSlaveMappings(101)).thenReturn(List.of(mapping));
        when(cache.getBasicDocDetails(303, true)).thenReturn(page(303, currentGroup == 11 ? 33 : 11));
    }

    private boolean approve(DocHistory history, boolean throughService) {
        if (throughService) return approvals.approveDocAction(histories, documents, editor);
        editor.approveDocHistory(history);
        return true;
    }

    protected DocHistory target() { return historyRows().stream().filter(row -> row.getId() == 7L).findFirst().orElseThrow(); }

    protected Map<String, String> snapshot() {
        Map<String, String> result = new LinkedHashMap<>();
        for (DocDetails row : pages()) result.put("d" + row.getDocId(), row.getGroupId() + ":" + row.getData() + ":" + row.isAvailable());
        for (DocHistory row : historyRows()) result.put("h" + row.getId(), row.getDocId() + ":" + row.getGroupId() + ":" + row.getData()
            + ":" + row.getAwaitingApprove() + ":" + row.getApprovedBy() + ":" + row.getDisapprovedBy() + ":" + row.getActual()
            + ":" + row.isAvailable() + ":" + row.getApproveDate());
        return result;
    }

    protected static DocDetails page(int id, int group) {
        DocDetails page = new DocDetails();
        page.setDocId(id); page.setGroupId(group); page.setTitle("Dummy current");
        page.setData("Current"); page.setAvailable(false); page.setSyncStatus(1);
        return page;
    }

    protected static DocHistory history(int id, int docId) {
        DocHistory history = new DocHistory();
        history.setId((long) id); history.setDocId(docId); history.setGroupId(11);
        history.setTitle("Dummy requested"); history.setData("Requested"); history.setAuthorId(57);
        UserBasicDto author = new UserBasicDto(); author.setUserId(57); author.setEmail("author@example.invalid"); history.setUserDetails(author);
        history.setAwaitingApprove(",42,"); history.setApprovedBy(-1); history.setActual(false);
        history.setAvailable(false); history.setIsDelete(false); history.setPublicable(false); history.setSyncStatus(1);
        return history;
    }
}
