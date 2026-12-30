package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.util.*;
import java.util.stream.Stream;

import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.*;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.components.seo.jpa.GooglePositionRepository;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsEntity;
import sk.iway.iwcm.components.seo.jpa.ManagementKeywordsRepository;
import sk.iway.iwcm.components.seo.rest.PageKeywordsService;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.doc.attributes.jpa.DocAtrDefRepository;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.rest.WebpagesDatatable;
import sk.iway.iwcm.editor.rest.WebpagesRestController;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Real editor history selection and caller guards, with isolated bootstrap and side effects. */
abstract class EditorHistoryIdentityContract {
    private static final List<AutoCloseable> isolation = new ArrayList<>();
    private static MockedStatic<Constants> constants;
    private static MockedStatic<DocDB> docs;
    private static MockedStatic<GroupsDB> folders;
    private static MockedStatic<UsersDB> users;
    private static MockedStatic<MultigroupMappingDB> mappings;
    private static MockedStatic<Prop> props;
    private static MockedStatic<Adminlog> audit;
    private static MockedStatic<SendMail> mail;
    private static MockedStatic<WebjetEventPublisher> events;
    @FunctionalInterface protected interface SqlConnection { Connection open() throws Exception; }
    protected static SqlConnection sqlConnection;
    protected DocDetailsRepository documents;
    protected DocHistoryRepository histories;
    private DocDB cache;
    private Identity actor;
    private EditorService editor;
    private EditorFacade facade;
    private MediaService media;
    private DocAtrDefRepository attributes;
    private WebpagesDatatable controller;
    private MockHttpServletRequest request;

    protected abstract void openStore();
    protected abstract void closeStore();
    protected abstract DocDetails pageById(int id);
    protected abstract void configureMappings(MockedStatic<MultigroupMappingDB> mappingCalls);
    protected abstract void removePage(int id);
    protected abstract Map<String, String> snapshot();

    /** Block fallback pools before any JPA factory; allow only explicit production mapping reads in scratch. */
    @BeforeAll static void isolateRuntime() {
        isolation.add(mockStatic(DBPool.class, call -> {
            boolean mappingRead = StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                frame.getClassName().equals(MultigroupMappingDB.class.getName()) &&
                List.of("getMasterDocId", "getSlaveMappings").contains(frame.getMethodName())));
            if (sqlConnection != null && mappingRead && call.getMethod().getName().equals("getConnection") &&
                    (call.getArguments().length == 0 || Arrays.equals(call.getArguments(), new Object[] {"iwcm"}))) {
                return sqlConnection.open();
            }
            throw new AssertionError("Default DBPool forbidden: " + call.getMethod().getName());
        }));
        constants = mockStatic(Constants.class); isolation.add(constants);
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f075-dummy");
        isolation.add(mockStatic(InitServlet.class));
        docs = mockStatic(DocDB.class); isolation.add(docs);
        folders = mockStatic(GroupsDB.class); isolation.add(folders);
        users = mockStatic(UsersDB.class); isolation.add(users);
        mappings = mockStatic(MultigroupMappingDB.class); isolation.add(mappings);
        props = mockStatic(Prop.class); isolation.add(props);
        audit = mockStatic(Adminlog.class); isolation.add(audit);
        mail = mockStatic(SendMail.class); isolation.add(mail);
        events = mockStatic(WebjetEventPublisher.class); isolation.add(events);
        isolation.add(mockStatic(TemplatesDB.class));
        isolation.add(mockStatic(PlannedAccess.class));
    }

    @AfterAll static void releaseRuntime() throws Exception {
        sqlConnection = null;
        for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        isolation.clear();
    }

    @BeforeEach void setUp() {
        docs.reset(); folders.reset(); users.reset(); mappings.reset(); audit.reset(); mail.reset(); events.reset();
        constants.when(() -> Constants.getString("webpagesFunctionsPerms")).thenReturn("menuWebpages|cmp_news");
        constants.when(() -> Constants.getInt("systemPagesDocsToApprove")).thenReturn(-999);
        constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(false);
        constants.when(() -> Constants.getBoolean("multiGroupKeepSortPriority")).thenReturn(true);
        cache = mock(DocDB.class);
        when(cache.getDocLink(anyInt(), nullable(String.class), isNull())).thenReturn("/dummy.html");
        GroupsDB groups = mock(GroupsDB.class);
        DocDBForTest.stubInstances(docs, cache);
        folders.when(GroupsDB::getInstance).thenReturn(groups);
        folders.when(() -> GroupsDB.getInstance(true)).thenReturn(groups);
        folders.when(() -> GroupsDB.isGroupEditable(any(), anyInt())).thenCallRealMethod();
        users.when(() -> UsersDB.checkUserPerms(any(), anyString())).thenCallRealMethod();
        for (int id : new int[] {11, 22, 33, 44, 66}) {
            GroupDetails group = new GroupDetails(); group.setGroupId(id);
            group.setDomainName("dummy.example.invalid");
            when(groups.getGroup(id)).thenReturn(group);
            when(groups.getParents(id)).thenReturn(id == 11 ? "44,0" : "0");
        }
        actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(42);
        when(actor.isAdmin()).thenReturn(true);
        when(actor.isAuthorized()).thenReturn(true);
        when(actor.isEnabledItem("menuWebpages")).thenReturn(true);
        when(actor.getEditableGroups(true)).thenReturn("11");
        when(actor.getEditablePages()).thenReturn("");
        // Reading must not acquire a new pageSave requirement.
        when(actor.isDisabledItem("pageSave")).thenReturn(true);
        users.when(() -> UsersDB.getCurrentUser(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(actor);
        Prop prop = mock(Prop.class, call -> call.getMethod().getReturnType() == String.class
            ? call.getArgument(0) : RETURNS_DEFAULTS.answer(call));
        props.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
        openStore();
        when(cache.getDoc(anyInt(), eq(-1), eq(false))).thenAnswer(call -> pageById(call.getArgument(0)));
        when(cache.getBasicDocDetails(anyInt(), anyBoolean())).thenAnswer(call -> pageById(call.getArgument(0)));
        configureMappings(mappings);
        mappings.when(() -> MultigroupMappingDB.getMasterDocId(anyInt(), eq(true))).thenCallRealMethod();
        request = new MockHttpServletRequest(); request.setServerName("dummy.example.invalid");
        // The client-selected unrelated folder must never become read authority.
        request.setParameter("groupId", "66");
        editor = new EditorService();
        ReflectionTestUtils.setField(editor, "pageKeywords", mock(PageKeywordsService.class));
        ReflectionTestUtils.setField(editor, "docRepo", documents);
        ReflectionTestUtils.setField(editor, "historyRepo", histories);
        ReflectionTestUtils.setField(editor, "docDB", cache);
        ReflectionTestUtils.setField(editor, "groupsDB", groups);
        ReflectionTestUtils.setField(editor, "currentUser", actor);
        ReflectionTestUtils.setField(editor, "prop", prop);
        ReflectionTestUtils.setField(editor, "request", request);
        media = mock(MediaService.class);
        facade = new EditorFacade(editor, mock(MultigroupService.class), media, mock(GroupsService.class), request);
        attributes = mock(DocAtrDefRepository.class);
        controller = spy(new WebpagesDatatable(documents, facade, attributes));
        doReturn(actor).when(controller).getUser();
        doReturn(request).when(controller).getRequest();
        doReturn(prop).when(controller).getProp();
    }

    @AfterEach void tearDown() { closeStore(); sqlConnection = null; }

    private static Stream<Arguments> serviceCases(String... modes) {
        return Stream.of(modes).map(mode -> Arguments.of(mode, "service"));
    }

    static Stream<Arguments> denied() {
        return Stream.concat(serviceCases("foreign", "explicit", "shared", "global-foreign",
            "foreign-access-allowed", "missing-a", "missing-h", "missing-master", "source", "module", "access-master", "access-a"),
            Stream.of("ignore", "existing", "facade", "datatable").map(entry -> Arguments.of("foreign", entry)));
    }

    /** Denial returns no foreign body or metadata and reaches no writes, media cleanup, events or enrichment. */
    @ParameterizedTest @MethodSource("denied")
    void refusesUnrelatedOrForbiddenHistory(String mode, String entry) {
        int history = 900;
        switch (mode) {
            case "explicit" -> explicitGrant();
            case "shared" -> sharedGrant();
            case "global-foreign" -> when(actor.getEditableGroups(true)).thenReturn("");
            case "foreign-access-allowed" -> {
                constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(true);
                docs.when(() -> DocDB.canAccess(any(), eq(actor), eq(true))).thenReturn(true);
            }
            case "missing-a" -> { removePage(101); history = 7; }
            case "missing-h" -> history = 9999;
            case "missing-master" -> { removePage(202); history = 7; }
            case "source" -> { when(actor.getEditableGroups(true)).thenReturn("77"); history = 7; }
            case "module" -> { when(actor.isEnabledItem("menuWebpages")).thenReturn(false); history = 7; }
            case "access-master", "access-a" -> {
                constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(true);
                docs.when(() -> DocDB.canAccess(any(), eq(actor), eq(true))).thenAnswer(call ->
                    call.<DocDetails>getArgument(0).getDocId() != (mode.equals("access-master") ? 202 : 101));
                history = 7;
            }
            default -> { }
        }
        Map<String, String> before = snapshot();
        int selectedHistory = history;
        try (var fields = isolatedFields(); var historyDb = mockConstruction(HistoryDB.class)) {
            if (entry.equals("datatable")) {
                ConstraintViolationException denied = assertThrows(ConstraintViolationException.class, () -> load(101, selectedHistory, entry));
                assertEquals("components.file_archiv.file_rename.nemate_pravo_na_tuto_editaciu", denied.getMessage());
            } else assertNull(load(101, history, entry));
            fields.constructed().forEach(field -> verify(field, never()).fromDocDetails(any(), anyBoolean(), anyBoolean()));
            assertTrue(historyDb.constructed().isEmpty());
        }
        assertEquals(before, snapshot());
        verifyNoInteractions(media, attributes);
        verify(documents, never()).save(any()); verify(documents, never()).saveAndFlush(any());
        verify(histories, never()).save(any()); verify(histories, never()).delete(any(DocHistory.class));
        docs.verify(() -> DocDB.saveDoc(any()), never()); verify(cache, never()).updateInternalCaches(anyInt());
        docs.verify(() -> DocDB.getInstance(true), never());
        audit.verifyNoInteractions(); mail.verifyNoInteractions(); events.verifyNoInteractions();
        assertNull(request.getSession().getAttribute("preview.editorDomainName"));
    }

    /** A webpage tool receives HTTP 404 when the requested revision belongs to an unrelated page. */
    @Test
    void webpageToolRejectsUnrelatedHistoryForMappedPage() {
        try (var tools = mockStatic(AiToolService.class)) {
            tools.when(() -> AiToolService.isToolRequest(request, WebpagesRestController.class)).thenReturn(true);
            var denied = assertThrows(ResponseStatusException.class, () -> load(101, 900, "datatable"));
            assertEquals(HttpStatus.NOT_FOUND, denied.getStatusCode());
        }
        verifyNoInteractions(media, attributes);
    }

    static Stream<Arguments> allowed() {
        return Stream.concat(serviceCases("master", "slave-own", "direct-own", "current-slave", "current-direct",
            "explicit-master", "explicit-own", "shared-master", "inherited", "global", "shared-module", "access-allowed"),
            Stream.of("ignore", "existing", "facade", "datatable").map(entry -> Arguments.of("master", entry)));
    }

    /** Own and genuine shared histories retain historical fields, slave identity and existing read permissions. */
    @ParameterizedTest @MethodSource("allowed")
    void preservesOwnAndSharedContent(String mode, String entry) {
        int id = 101, history = 7;
        switch (mode) {
            case "slave-own", "explicit-own" -> history = 8;
            case "direct-own" -> { id = 303; history = 9; }
            case "current-slave" -> history = -1;
            case "current-direct" -> { id = 303; history = -1; }
            default -> { }
        }
        switch (mode) {
            case "explicit-master", "explicit-own" -> explicitGrant();
            case "shared-master" -> sharedGrant();
            case "inherited" -> when(actor.getEditableGroups(true)).thenReturn("44");
            case "global" -> when(actor.getEditableGroups(true)).thenReturn("");
            case "shared-module" -> { when(actor.isEnabledItem("menuWebpages")).thenReturn(false); when(actor.isEnabledItem("cmp_news")).thenReturn(true); }
            case "access-allowed" -> {
                constants.when(() -> Constants.getBoolean("adminCheckUserGroups")).thenReturn(true);
                docs.when(() -> DocDB.canAccess(any(), eq(actor), eq(true))).thenReturn(true);
            }
            default -> { }
        }
        Map<String, String> before = snapshot();
        try (var fields = isolatedFields(); var historyDb = mockConstruction(HistoryDB.class)) {
            DocDetails result = load(id, history, entry);
            assertNotNull(result); assertEquals(id, result.getDocId());
            int source = id == 101 && history != 8 ? 202 : id;
            assertEquals(history > 0 ? "History " + history : "Current " + source, result.getData());
            assertEquals(history > 0 ? "Historical " + history : "Page " + source, result.getTitle());
            if (id == 101) {
                assertEquals("/101.html", result.getVirtualPath());
                assertEquals(101, result.getSortPriority());
            }
            assertFalse(result.getData().contains("SECRET B"));
            assertTrue(controller.checkItemPerms(result, (long) id));
            if (entry.equals("facade") || entry.equals("datatable")) verify(media).deleteTempMedia();
            else verifyNoInteractions(media);
        }
        assertEquals(before, snapshot());
        verify(documents, never()).save(any()); verify(histories, never()).save(any());
        audit.verifyNoInteractions(); mail.verifyNoInteractions(); events.verifyNoInteractions();
    }

    /** A tree move saves the copy itself, while a normal edit uses the master's phrases. */
    @Test
    void movingLinkedCopyDoesNotSubmitMasterPhrases() {
        var keywords = mock(ManagementKeywordsRepository.class);
        var phrase = new ManagementKeywordsEntity();
        phrase.setName("internet");
        when(keywords.findAllByDomainIdAndDocIdOrderByIdAsc(1, 202)).thenReturn(List.of(phrase));
        var phrases = new PageKeywordsService(keywords, mock(GooglePositionRepository.class), documents);
        ReflectionTestUtils.setField(editor, "pageKeywords", phrases);

        try (var fields = isolatedFields(); var historyDb = mockConstruction(HistoryDB.class)) {
            DocDetails edit = facade.getDocForEditor(101, -1, -1);
            assertEquals(List.of("internet"), edit.getEditorFields().getSeoKeyphrases());

            facade.setIgnoreMultigroupMapping(true);
            DocDetails move = facade.getDocForEditor(101, -1, -1);
            assertEquals(101, move.getDocId());
            assertNull(phrases.prepare(move, 33, Prop.getInstance(request)));
        }
    }

    private void explicitGrant() {
        when(actor.getEditableGroups(true)).thenReturn("77"); when(actor.getEditablePages()).thenReturn("101");
    }
    private void sharedGrant() { when(actor.getEditableGroups(true)).thenReturn("66"); }

    private DocDetails load(int id, int history, String entry) {
        request.setParameter("historyId", Integer.toString(history));
        return switch (entry) {
            case "service" -> editor.prepareDocForEditor(id, history);
            case "ignore" -> editor.prepareDocForEditor(id, history, true);
            case "existing" -> { facade.setIgnoreMultigroupMapping(true); yield facade.getExistingDocForEditor(id, history); }
            case "facade" -> facade.getDocForEditor(id, history, 66);
            case "datatable" -> controller.getOne(id);
            default -> throw new AssertionError(entry);
        };
    }

    private static org.mockito.MockedConstruction<DocEditorFields> isolatedFields() {
        return mockConstruction(DocEditorFields.class, withSettings().defaultAnswer(CALLS_REAL_METHODS),
            (field, context) -> doNothing().when(field).fromDocDetails(any(), anyBoolean(), anyBoolean()));
    }

    protected static List<DocDetails> initialPages() {
        return List.of(page(101,11), page(202,22), page(303,11), page(404,33), page(505,66));
    }
    protected static List<DocHistory> initialHistories() {
        return List.of(history(7,202,22), history(8,101,11), history(9,303,11), history(900,404,33));
    }
    protected static List<MultigroupMapping> initialMappings() {
        return List.of(mapping(101,202), mapping(505,101));
    }
    protected static DocDetails page(int id, int group) {
        DocDetails row = new DocDetails(); row.setDocId(id); row.setGroupId(group);
        row.setTitle("Page " + id); row.setData("Current " + id); row.setVirtualPath("/" + id + ".html");
        row.setSortPriority(id); return row;
    }
    protected static DocHistory history(int id, int doc, int group) {
        DocHistory row = new DocHistory(); row.setId((long) id); row.setDocId(doc); row.setGroupId(group);
        row.setTitle(id == 900 ? "SECRET B metadata" : "Historical " + id);
        row.setData(id == 900 ? "SECRET B body" : "History " + id);
        row.setVirtualPath("/" + doc + ".html"); row.setSaveDate(new Date(2000000000000L));
        row.setActual(false); row.setAuthorId(42); return row;
    }
    protected static MultigroupMapping mapping(int doc, int master) {
        MultigroupMapping row = new MultigroupMapping(); row.setDocId(doc); row.setMasterId(master); return row;
    }
}
