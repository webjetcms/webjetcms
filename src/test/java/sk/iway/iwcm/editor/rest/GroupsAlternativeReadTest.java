package sk.iway.iwcm.editor.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Modifier;
import java.util.*;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.*;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatablePageImpl;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.*;

/** Actual alternative-list callers and export, with isolated identity, caches and external hooks. */
class GroupsAlternativeReadTest {
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final List<GroupDetails> stored = new ArrayList<>();
    private GroupsDB groups;
    private DocDB docs;
    private Identity actor;
    private MockHttpServletRequest request;
    private GroupsRestController controller;
    private MockedStatic<UsersDB> users;
    private MockedStatic<SetCharacterEncodingFilter> encoding;
    private MockedStatic<Adminlog> audit;
    private MockedStatic<SendMail> mail;
    private MockedStatic<WebjetEventPublisher> events;
    private RequestBean domain;
    private Prop prop;
    private DocDetails storedPage;

    private <T extends AutoCloseable> T keep(T resource) {
        isolation.add(resource);
        return resource;
    }

    @BeforeEach
    void isolate() {
        keep(mockStatic(DBPool.class, call -> {
            throw new AssertionError("Default DBPool forbidden: " + call.getMethod().getName());
        }));
        var constants = keep(mockStatic(Constants.class));
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f080-dummy");
        constants.when(() -> Constants.getInt("rootGroupId")).thenReturn(11);
        keep(mockStatic(InitServlet.class));
        audit = keep(mockStatic(Adminlog.class));
        mail = keep(mockStatic(SendMail.class));
        events = keep(mockStatic(WebjetEventPublisher.class));
        var folders = keep(mockStatic(GroupsDB.class));
        groups = mock(GroupsDB.class);
        folders.when(GroupsDB::getInstance).thenReturn(groups);
        folders.when(() -> GroupsDB.isGroupEditable(any(), anyInt())).thenCallRealMethod();
        folders.when(() -> GroupsDB.isGroupViewable(any(), anyInt())).thenCallRealMethod();
        folders.when(() -> GroupsDB.getGroupsList(anyString())).thenCallRealMethod();
        folders.when(() -> GroupsDB.sanitizeGroupName(anyString(), anyBoolean())).thenCallRealMethod();
        when(groups.getGroup(anyInt())).thenAnswer(call -> group(call.getArgument(0)));
        when(groups.findGroup(anyInt())).thenAnswer(call -> group(call.getArgument(0)));
        when(groups.getParents(anyInt())).thenCallRealMethod();
        when(groups.getParentGroups(anyInt())).thenCallRealMethod();
        when(groups.getParentGroups(anyInt(), anyBoolean())).thenCallRealMethod();
        when(groups.getGroupsAll()).thenAnswer(call -> List.copyOf(stored));
        var documents = keep(mockStatic(DocDB.class));
        docs = mock(DocDB.class);
        documents.when(DocDB::getInstance).thenReturn(docs);
        when(docs.getDoc(101)).thenAnswer(call -> {
            DocDetails detached = new DocDetails();
            detached.setDocId(storedPage.getDocId()); detached.setGroupId(storedPage.getGroupId());
            detached.setTitle(storedPage.getTitle()); detached.setData(storedPage.getData());
            return detached;
        });
        when(groups.getNavbarNoHref(anyInt())).thenReturn("Dummy > Page");
        users = keep(mockStatic(UsersDB.class));
        actor = mock(Identity.class);
        when(actor.getUserId()).thenReturn(42);
        when(actor.isAdmin()).thenReturn(true);
        when(actor.isAuthorized()).thenReturn(true);
        when(actor.isEnabledItem("menuWebpages")).thenReturn(true);
        when(actor.isDisabledItem("pageSave")).thenReturn(true);
        scope("11");
        users.when(() -> UsersDB.getCurrentUser(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(actor);
        prop = mock(Prop.class);
        var translations = keep(mockStatic(Prop.class));
        translations.when(() -> Prop.getInstance(any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(prop);
        domain = new RequestBean(); domain.setDomain("a.example.invalid");
        encoding = keep(mockStatic(SetCharacterEncodingFilter.class));
        encoding.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(domain);
        // B precedes A and matches both selectors; neither selector grants folder authority.
        add(22, 1, "a.example.invalid"); add(1, 0, "a.example.invalid");
        add(11, 1, "a.example.invalid"); add(12, 11, "a.example.invalid");
        add(13, 11, "a.example.invalid").setHiddenInAdmin(true);
        add(14, 11, ""); add(15, 11, "b.example.invalid");
        add(23, 22, "a.example.invalid"); add(30, 1, "a.example.invalid"); add(31, 30, "a.example.invalid");
        GroupDetails mismatch = add(99, 1, "a.example.invalid");
        mismatch.setTempId(8); mismatch.setPasswordProtected("19");
        add(90, 0, "").setGroupName("System"); add(91, 0, "a.example.invalid").setGroupName("System");
        storedPage = new DocDetails(); storedPage.setDocId(101); storedPage.setGroupId(31);
        storedPage.setTitle("Dummy explicit page"); storedPage.setData("Dummy stored body");
        request = new MockHttpServletRequest();
        request.setRequestURI("/admin/rest/groups/all"); request.setServerName("dummy.example.invalid");
        request.setParameter("groupId", "11");
        controller = new GroupsRestController(null, null, null, null, null);
        controller.setRequest(request);
    }

    @AfterEach
    void release() throws Exception {
        for (int i = isolation.size()-1; i >= 0; i--) isolation.get(i).close();
    }

    static Stream<Arguments> routes() {
        return Stream.of("tempId", "userGroupId").flatMap(selector -> Stream.of(false, true)
            .map(export -> Arguments.of(selector, export)));
    }

    /** Mixed results retain complete authorized metadata and exclude B before response options. */
    @ParameterizedTest @MethodSource("routes")
    void filtersEveryResult(String selector, boolean export) {
        assertFalse(GroupsDB.isGroupEditable(actor, 22));
        assertFalse(GroupsDB.isGroupViewable(actor, 22));
        select(selector, export);
        assertIds(read(), 1, 11, 12, 13, 14);
        verify(actor, never()).isDisabledItem("pageSave");
    }

    /** Folder inheritance and viewable ancestors retain their existing server scope. */
    @ParameterizedTest @MethodSource("routes")
    void retainsDirectInheritedAndViewableParentScope(String selector, boolean export) {
        scope("12");
        assertFalse(GroupsDB.isGroupEditable(actor, 11));
        assertTrue(GroupsDB.isGroupViewable(actor, 11));
        select(selector, export);
        assertIds(read(), 1, 11, 12);
        scope("1");
        assertIds(read(), 1, 11, 12, 13, 14, 22, 23, 30, 31);
        scope("11,22");
        assertIds(read(), 1, 11, 12, 13, 14, 22, 23);
    }

    /** Explicit page authority makes its folder and ancestors viewable without pageSave. */
    @ParameterizedTest @MethodSource("routes")
    void retainsExplicitPageViewablePath(String selector, boolean export) {
        when(actor.getEditablePages()).thenReturn("101");
        assertFalse(GroupsDB.isGroupEditable(actor, 31));
        assertTrue(GroupsDB.isGroupViewable(actor, 31));
        select(selector, export);
        assertIds(read(), 1, 11, 12, 13, 14, 30, 31);
        verify(actor, never()).isDisabledItem("pageSave");
    }

    /** Empty folder scope still authorizes all domain-selected folders, with no tenant/owner rule. */
    @ParameterizedTest @MethodSource("routes")
    void retainsGlobalEditor(String selector, boolean export) {
        scope(""); select(selector, export);
        assertIds(read(), 1, 11, 12, 13, 14, 22, 23, 30, 31, 91);
    }

    /** Hidden-folder visibility uses the existing tree permission even for global editors. */
    @ParameterizedTest @MethodSource("routes")
    void followsHiddenFolderPermission(String selector, boolean export) {
        select(selector, export);
        when(actor.isDisabledItem("editor_show_hidden_folders")).thenReturn(true);
        assertIds(read(), 1, 11, 12, 14);
        scope("");
        assertIds(read(), 1, 11, 12, 14, 22, 23, 30, 31, 91);
        when(actor.isDisabledItem("editor_show_hidden_folders")).thenReturn(false);
        assertIds(read(), 1, 11, 12, 13, 14, 22, 23, 30, 31, 91);
    }

    /** Domain matching, empty domains and System fallback are selected before folder filtering. */
    @ParameterizedTest @MethodSource("routes")
    void preservesDomainAndEmptyDomainSelection(String selector, boolean export) {
        select(selector, export);
        assertIds(read(), 1, 11, 12, 13, 14);
        domain.setDomain("b.example.invalid");
        assertIds(read(), 14, 15);
        domain.setDomain("");
        assertIds(read(), 14);
        domain.setDomain(null);
        assertIds(read(), 14);
        encoding.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(null);
        assertIds(read(), 14);
        scope("");
        assertIds(read(), 14, 90);
        encoding.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(domain);
        domain.setDomain("a.example.invalid");
        assertIds(read(), 1, 11, 12, 13, 14, 22, 23, 30, 31, 91);
        // An inaccessible local System still suppresses the global System, as before the fix.
        scope("90");
        assertIds(read());
        stored.remove(group(91));
        assertIds(read(), 90);
    }

    /** Nonexistent and nonmatching IDs cannot widen either list or confuse token 9 with 19. */
    @ParameterizedTest @MethodSource("routes")
    void handlesMissingAndNonmatchingFilterIds(String selector, boolean export) {
        select(selector, export);
        for (String id : List.of("999", "0", "-2")) {
            request.setParameter(selector, id); assertIds(read());
        }
        request.setParameter(selector, selector.equals("tempId") ? "8" : "19");
        assertIds(read());
        scope("");
        assertIds(read(), 99);
    }

    /** A missing session identity never constructs the service or reads the folder cache. */
    @ParameterizedTest @MethodSource("routes")
    void refusesMissingIdentity(String selector, boolean export) {
        select(selector, export);
        users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(null);
        clearInvocations(groups, docs);
        assertIds(read());
        verifyNoInteractions(groups, docs);
    }

    /** The directly reused static controller callers enforce the same per-result decision. */
    @ParameterizedTest @MethodSource("routes")
    void filtersStaticCallers(String selector, boolean ignoredExport) {
        Map<String, String> before = snapshot();
        DatatablePageImpl<GroupDetails> result = selector.equals("tempId")
            ? GroupsRestController.getAllItemsByTempId(11, request, 7)
            : GroupsRestController.getAllItemsByUserGroupId(11, request, 9);
        assertIds(result, 1, 11, 12, 13, 14);
        assertReadOnly(before, false);
    }

    /** Inferring a root for the service cannot substitute for authorizing every selected result. */
    @ParameterizedTest @MethodSource("routes")
    void inferredRootDoesNotAuthorizeOtherFolders(String selector, boolean export) {
        select(selector, export); request.removeParameter("groupId");
        try (var trees = mockConstruction(GroupsTreeService.class)) {
            assertIds(read(), 1, 11, 12, 13, 14);
            assertEquals(1, trees.constructed().size());
            verify(trees.constructed().get(0)).getItems(actor, 0, false, "dt-tree-group-filter-system-trash", null, request);
        }
    }

    /** Existing precedence still selects userGroupId when both alternative filters are supplied. */
    @ParameterizedTest @MethodSource("routes")
    void preservesSelectorPrecedence(String selector, boolean export) {
        select(selector, export); scope("");
        request.setParameter("tempId", "8"); request.setParameter("userGroupId", "9");
        assertIds(read(), 1, 11, 12, 13, 14, 22, 23, 30, 31, 91);
    }

    private void select(String selector, boolean export) {
        request.setParameter(selector, selector.equals("tempId") ? "7" : "9");
        request.setParameter("export", Boolean.toString(export));
    }

    private DatatablePageImpl<GroupDetails> read() {
        Map<String, String> before = snapshot();
        audit.clearInvocations();
        var result = (DatatablePageImpl<GroupDetails>) controller.getAll(PageRequest.of(0, 1));
        assertEquals(Boolean.parseBoolean(request.getParameter("export")), controller.isExporting());
        assertReadOnly(before, controller.isExporting());
        return result;
    }

    private void assertIds(DatatablePageImpl<GroupDetails> result, int... expected) {
        assertEquals(Arrays.stream(expected).boxed().sorted().toList(), result.getContent().stream()
            .map(GroupDetails::getGroupId).sorted().toList());
        assertEquals(expected.length, result.getTotalElements());
        assertNull(result.getOptions()); assertNull(result.getSummary()); assertNull(result.getRedirect());
        for (GroupDetails returned : result) {
            assertSame(group(returned.getGroupId()), returned);
            assertEquals(fields(group(returned.getGroupId())), fields(returned));
            assertEquals("/Dummy/"+returned.getGroupId(), returned.getFullPath());
            assertEquals("Dummy metadata "+returned.getGroupId(), returned.getFieldA());
        }
    }

    private void assertReadOnly(Map<String, String> before, boolean export) {
        assertEquals(before, snapshot());
        for (var call : mockingDetails(groups).getInvocations()) assertTrue(List.of("getGroup", "findGroup",
            "getGroupsAll", "getParents", "getParentGroups", "getNavbarNoHref").contains(call.getMethod().getName()),
            "Unexpected folder/cache effect: " + call);
        for (var call : mockingDetails(docs).getInvocations()) assertEquals("getDoc", call.getMethod().getName());
        if (export) audit.verify(() -> Adminlog.add(Adminlog.TYPE_FORM_EXPORT, request.getRequestURI(), -1, -1));
        audit.verifyNoMoreInteractions(); mail.verifyNoInteractions(); events.verifyNoInteractions();
    }

    private Map<String, String> snapshot() {
        Map<String, String> state = new TreeMap<>();
        for (GroupDetails folder : stored) state.put("group:"+folder.getGroupId(), fields(folder).toString());
        state.put("page:101", fields(storedPage).toString());
        return state;
    }

    /** Captures every stored fixture field without invoking lazy getters or response enrichment. */
    private static Map<String, String> fields(Object bean) {
        Map<String, String> values = new TreeMap<>();
        try {
            for (Class<?> type = bean.getClass(); type != Object.class; type = type.getSuperclass()) {
                for (var field : type.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers())) continue;
                    field.setAccessible(true);
                    values.put(type.getName()+"."+field.getName(), Arrays.deepToString(new Object[] {field.get(bean)}));
                }
            }
        } catch (IllegalAccessException e) { throw new AssertionError(e); }
        return values;
    }

    private void scope(String ids) {
        when(actor.getEditableGroups()).thenReturn(ids);
        when(actor.getEditableGroups(true)).thenReturn(ids);
    }

    private GroupDetails group(int id) {
        return stored.stream().filter(group -> group.getGroupId() == id).findFirst().orElse(null);
    }

    private GroupDetails add(int id, int parent, String domainName) {
        GroupDetails group = new GroupDetails(); group.setGroupId(id); group.setParentGroupId(parent);
        group.setGroupName("Dummy folder "+id); group.setFullPath("/Dummy/"+id);
        group.setFieldA("Dummy metadata "+id); group.setDomainName(domainName); group.setNavbar("Dummy");
        group.setTempId(7); group.setPasswordProtected("4,9,29");
        stored.add(group); return group;
    }
}
