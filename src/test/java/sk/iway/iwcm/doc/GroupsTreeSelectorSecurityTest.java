package sk.iway.iwcm.doc;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Array;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.stream.Stream;

import jakarta.persistence.Persistence;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;

import sk.iway.iwcm.*;
import sk.iway.iwcm.admin.jstree.*;
import sk.iway.iwcm.admin.layout.*;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.database.ComplexQuery;
import sk.iway.iwcm.database.JpaDB;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.rest.WebPagesListener;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.editor.service.GroupsService;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.stat.FilterHeaderDto;
import sk.iway.iwcm.stat.StatDB;
import sk.iway.iwcm.stat.rest.StatService;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.adminlog.AuditEntityListener;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.components.users.userdetail.UserDetailsEditorFields;
import sk.iway.iwcm.users.PermissionGroupEditorFields;
import sk.iway.iwcm.users.UsersDB;

/** Direct controller/service object contracts with dummy cache reads and no application bootstrap or HTTP. */
class GroupsTreeSelectorSecurityTest {
    @TempDir Path scratch;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final List<String> forbiddenCalls = new ArrayList<>();
    private final Map<Integer, GroupDetails> folders = new LinkedHashMap<>();
    private final Map<Integer, DocDetails> pages = new LinkedHashMap<>();
    private final Map<String, Object> configuration = new TreeMap<>();
    private final Map<String, Object> runtime = new TreeMap<>();
    private Identity actor;
    private RequestBean requestBean;
    private GroupsTreeRestController controller;
    private MockHttpServletRequest request;
    private Path fs;
    private Map<String, String> beforeFs;
    private boolean cloud;
    private boolean multiDomain;

    private <T extends AutoCloseable> T keep(T item) { isolation.add(item); return item; }
    private AssertionError forbidden(Object call) {
        forbiddenCalls.add(call.toString());
        return new AssertionError("Forbidden bootstrap/mutation: " + call);
    }
    private <T> void block(Class<T> type) {
        keep(Mockito.mockStatic(type, call -> { throw forbidden(call.getMethod()); }));
    }

    @BeforeEach
    void setup() throws Exception {
        // First WebJET operation, before identities, cache doubles, repositories or any factory/container.
        block(DBPool.class);
        block(JpaTools.class);
        block(Persistence.class);
        keep(Mockito.mockConstruction(JpaDB.class, (mock, context) -> { throw forbidden("JpaDB construction"); }));
        keep(Mockito.mockConstruction(AuditEntityListener.class, (mock, context) -> { throw forbidden("audit construction"); }));
        keep(Mockito.mockConstruction(ComplexQuery.class, (mock, context) -> { throw forbidden("JDBC query construction"); }));
        keep(Mockito.mockStatic(Constants.class, call -> {
            if (call.getMethod().getName().equals("getInstallName")) return "webjet";
            String key = call.getArgument(0);
            return switch (call.getMethod().getName()) {
                case "getBoolean" -> {
                    if (key.equals("multiDomainEnabled")) yield multiDomain;
                    if (Set.of("enableStaticFilesExternalDir", "templatesUseRecursiveSystemFolder", "templatesUseDomainLocalSystemFolder", "iwfs_useDB").contains(key)) yield false;
                    throw forbidden(key);
                }
                case "getInt" -> {
                    if (key.equals("webpagesTreeAutoOpenLimit")) yield 2;
                    if (key.equals("systemPagesNotApprovedDocs")) yield -100;
                    if (key.equals("systemPagesDocsToApprove")) yield -101;
                    throw forbidden(key);
                }
                case "getString" -> {
                    if (key.equals("defaultLanguage")) yield "en";
                    if (Set.of("iwfs_timeInCache", "iwfs_dirsInDB", "iwfs_tempDir", "iwfs_blockSize").contains(key)) yield null;
                    throw forbidden(key);
                }
                default -> throw forbidden(call.getMethod());
            };
        }));
        keep(Mockito.mockStatic(Tools.class, call -> switch (call.getMethod().getName()) {
            case "isEmpty", "isNotEmpty", "getStringValue", "getIntValue", "getBooleanValue", "getTokensInt", "getTokens", "replace", "convertToHtmlTags", "removeNbsp" -> call.callRealMethod();
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(InitServlet.class, call -> {
            if (call.getMethod().getName().equals("isTypeCloud")) return cloud;
            // Bootstrap state is a dummy read; never initialize the application to answer it.
            if (call.getMethod().getName().equals("isWebjetInitialized")) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(CloudToolsForCore.class, call -> switch (call.getMethod().getName()) {
            case "getDomainName" -> "a.invalid";
            case "getDomainId" -> 10;
            case "getRootGroupIds" -> "10";
            case "fixRootGroupId" -> call.callRealMethod();
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(DB.class, call -> {
            if (call.getMethod().getName().equals("internationalToEnglish")) return call.getArgument(0);
            throw forbidden(call.getMethod());
        }));
        Modules modules = Mockito.mock(Modules.class, call -> {
            if (Set.of("isAvailable", "isAllowedForDomain").contains(call.getMethod().getName())) return true;
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Modules.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return modules;
            throw forbidden(call.getMethod());
        }));
        Prop prop = Mockito.mock(Prop.class, call -> {
            if (call.getMethod().getName().equals("getText")) return call.getArgument(0).equals("config.trash_dir") ? "/System/Trash" : call.getArgument(0);
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return prop;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(UsersDB.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return actor;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(RequestBean.class, call -> {
            if (call.getMethod().getName().equals("getAttribute")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(SetCharacterEncodingFilter.class, call -> {
            if (call.getMethod().getName().equals("getCurrentRequestBean")) return requestBean;
            throw forbidden(call.getMethod());
        }));

        GroupsDB groups = Mockito.mock(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getGroup", "findGroup" -> folders.get((Integer) call.getArgument(0));
            case "getGroups" -> children(call.getArgument(0));
            case "getGroupsAll" -> new ArrayList<>(folders.values());
            case "getParents" -> String.join(",", parents(call.getArgument(0)).stream().skip(1).map(g -> "" + g.getGroupId()).toList());
            case "getParentGroups" -> parents(call.getArgument(0));
            case "hasAnyChild" -> !children(call.getArgument(0)).isEmpty();
            case "getGroupsTree" -> {
                if (call.getArgument(1) instanceof Boolean includeParent) {
                    int id = call.getArgument(0);
                    List<GroupDetails> subtree = new ArrayList<>();
                    if (includeParent && folders.containsKey(id)) subtree.add(folders.get(id));
                    subtree.addAll(descendants(id));
                    yield subtree;
                }
                List<GroupDetails> output = call.getArgument(1);
                output.addAll(descendants(call.getArgument(0)));
                yield null;
            }
            case "expandGroupIdsToChilds" -> {
                int[] roots = call.getArgument(0);
                yield Arrays.stream(roots).boxed().flatMap(id -> Stream.concat(Stream.of(folders.get(id)), descendants(id).stream()))
                    .filter(Objects::nonNull).mapToInt(GroupDetails::getGroupId).toArray();
            }
            default -> throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> {
                assertEquals(0, call.getArguments().length, "No cache reload");
                yield groups;
            }
            case "isGroupEditable", "isGroupViewable", "getGroupsList", "sanitizeGroupName" -> call.callRealMethod();
            // This method is JDBC in production. It must never fall through to the real implementation.
            case "getRootGroups" -> children(0);
            default -> throw forbidden(call.getMethod());
        }));
        DocDB docs = Mockito.mock(DocDB.class, call -> switch (call.getMethod().getName()) {
            case "getDocLink" -> "/dummy/" + call.getArgument(0);
            case "getBasicDocDetailsByGroup" -> pages.values().stream().filter(p -> p.getGroupId() == (Integer) call.getArgument(0)).toList();
            default -> throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(DocDB.class, call -> {
            if (call.getMethod().getName().equals("getInstance") && call.getArguments().length == 0) return docs;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(WebpagesService.class, call -> switch (call.getMethod().getName()) {
            case "getTreeSortType" -> "priority";
            case "isTreeSortOrderAsc" -> true;
            case "getRootGroup", "getRootGroupAllDomains" -> folder(0, 0, "All", "", false);
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(WebPagesListener.class, call -> {
            if (call.getMethod().getName().equals("getLastGroupId")) return 0;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(GroupsService.class, call -> switch (call.getMethod().getName()) {
            case "getSystemGroupDetails" -> folders.get(70);
            case "getTrashGroupDetails" -> folders.get(71);
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockConstruction(LayoutService.class, Mockito.withSettings().defaultAnswer(call -> {
            if (call.getMethod().getName().equals("getLayoutBean")) {
                HeaderBean header = new HeaderBean();
                header.setDomains(List.of("a.invalid"));
                LayoutBean layout = new LayoutBean();
                layout.setHeader(header);
                return layout;
            }
            throw forbidden(call.getMethod());
        }), (mock, context) -> { }));
        for (Class<?> type : List.of(ConfDB.class, Cache.class, PropDB.class, TemplatesDB.class, EditorDB.class,
                EditorService.class, Adminlog.class, FileIndexerTools.class, WebjetEventPublisher.class,
                SendMail.class, FileTools.class, IwcmFsDB.class, Logger.class)) block(type);

        actor = new Identity();
        actor.setUserId(83);
        actor.setAdmin(true);
        actor.setValid(true);
        actor.setEditableGroups("10");
        rights(false, false, false);
        requestBean = new RequestBean();
        folder(10, 0, "A", "a.invalid", false);
        folder(11, 10, "A1", "a.invalid", false);
        folder(20, 0, "B", "a.invalid", false);
        folder(21, 20, "B1", "a.invalid", false);
        folder(30, 0, "H", "a.invalid", true);
        folder(31, 30, "needle", "a.invalid", false);
        folder(40, 0, "C", "b.invalid", false);
        folder(50, 0, "Shared", "", false);
        folder(60, 0, "HiddenDomain", "hidden.invalid", true);
        DocDetails a = new DocDetails(); a.setDocId(101); a.setGroupId(10); a.setTitle("A page"); a.setVirtualPath("/a-page");
        DocDetails b = new DocDetails(); b.setDocId(202); b.setGroupId(20); b.setTitle("B page"); b.setVirtualPath("/b-page");
        pages.put(101, a); pages.put(202, b);
        fs = Files.createDirectory(scratch.resolve("fs"));
        Files.createDirectories(fs.resolve("unrelated/empty"));
        Files.write(fs.resolve("unrelated/sentinel.bin"), new byte[] {0, -1, 83, 8});
        Files.writeString(fs.resolve("unrelated/keep.txt"), "unrelated text sentinel");
        beforeFs = snapshotFs();
        configuration.put("sentinel", "configuration unchanged");
        runtime.put("sentinel", "cache unchanged");
        controller = new GroupsTreeRestController(new GroupsTreeService(), Mockito.mock(EditorFacade.class, call -> { throw forbidden(call.getMethod()); }));
        request(null, "dt-tree-group", null);
    }

    private void rights(boolean reporting, boolean users, boolean hidden) {
        Map<String, String> disabled = new TreeMap<>();
        for (String key : List.of("cmp_stat", "cmp_seo", "cmp_abtesting", "cmp_mirroring", "menuWebpages",
                "cmp_stat_seeallgroups", "users.edit_admins", "users.edit_public_users", "users.perm_groups", "editor_show_hidden_folders")) disabled.put(key, "disabled");
        if (reporting) disabled.remove("cmp_stat_seeallgroups");
        if (users) disabled.remove("users.edit_admins");
        if (hidden) disabled.remove("editor_show_hidden_folders");
        actor.setDisabledItemsTable(disabled);
    }

    private GroupDetails folder(int id, int parent, String name, String domain, boolean hidden) {
        GroupDetails group = new GroupDetails();
        group.setGroupId(id); group.setParentGroupId(parent); group.setGroupName(name);
        group.setNavbarName(name); group.setFullPath("/" + name); group.setDomainName(domain);
        group.setHiddenInAdmin(hidden); group.setDefaultDocIdNoNavbar(id + 1000); group.setSortPriority(id);
        group.setFieldA("stored-sentinel-" + id);
        if (id != 0) folders.put(id, group);
        return group;
    }
    private List<GroupDetails> children(int id) {
        return new ArrayList<>(folders.values().stream().filter(g -> g.getParentGroupId() == id).toList());
    }
    private List<GroupDetails> parents(int id) {
        List<GroupDetails> result = new ArrayList<>();
        for (GroupDetails group = folders.get(id); group != null; group = folders.get(group.getParentGroupId())) result.add(group);
        return result;
    }
    private List<GroupDetails> descendants(int id) {
        List<GroupDetails> result = children(id);
        for (GroupDetails child : children(id)) result.addAll(descendants(child.getGroupId()));
        return result;
    }
    private void request(String referrer, String click, String search) {
        request = new MockHttpServletRequest();
        request.setRequestURI("/admin/rest/groups/tree/tree");
        request.setParameter("click", click);
        if (referrer != null) request.addHeader("referer", referrer);
        requestBean.setReferrer(referrer);
        if (search != null) { request.setParameter("treeSearchValue", search); request.setParameter("treeSearchType", "contains"); }
        request.getSession().setAttribute("unrelated", "session sentinel");
        controller.setRequest(request);
    }
    private Map<String, Object> tree(String selector, String id) {
        JsTreeMoveItem item = new JsTreeMoveItem(); item.setId(id);
        return unchanged(() -> {
            Object previousGroup = request.getSession().getAttribute(Constants.SESSION_GROUP_ID);
            Map<String, Object> result = switch (selector) {
                case "ordinary" -> controller.tree(item).getBody();
                case "reporting" -> controller.reportingTree(item).getBody();
                case "users" -> controller.userRightsTree(item).getBody();
                default -> throw new AssertionError(selector);
            };
            Object selected = request.getSession().getAttribute(Constants.SESSION_GROUP_ID);
            if (Boolean.TRUE.equals(result.get("result"))) {
                int expectedGroup = item.getIdInt();
                if (expectedGroup < 1 && "dt-tree-group-system".equals(request.getParameter("click"))) expectedGroup = 70;
                if (expectedGroup < 1 && "dt-tree-group-trash".equals(request.getParameter("click"))) expectedGroup = 71;
                assertEquals(String.valueOf(expectedGroup), selected);
            } else {
                assertEquals(previousGroup, selected, "Denied tree must preserve the session folder");
            }
            return result;
        }, true);
    }
    @SuppressWarnings("unchecked")
    private List<JsTreeItem> items(String selector, String id) {
        Map<String, Object> result = tree(selector, id);
        assertEquals(Set.of("result", "items"), result.keySet());
        assertEquals(true, result.get("result"));
        List<JsTreeItem> items = (List<JsTreeItem>) result.get("items");
        for (JsTreeItem item : items) {
            if (item instanceof GroupsJsTreeItem group && group.getGroup().getGroupId() > 0) {
                assertSame(folders.get(group.getGroup().getGroupId()), group.getGroup());
                assertEquals("" + group.getGroup().getGroupId(), group.getId());
                assertEquals(group.getGroup().getGroupName(), group.getText());
                assertEquals("/dummy/" + group.getGroup().getDefaultDocId(), group.getVirtualPath());
                assertEquals(JsTreeItemType.GROUP, group.getType());
                assertTrue(group.getState().isLoaded());
                assertFalse(group.getState().isDisabled());
                assertFalse(group.getState().isFailed());
                assertFalse(group.getState().isLoading());
            }
        }
        return items;
    }
    private List<String> ids(List<JsTreeItem> items) { return items.stream().map(JsTreeItem::getId).toList(); }
    private void denied(String selector, String id) {
        assertEquals(Map.of("result", false, "error", "components.jstree.access_denied__group"), tree(selector, id));
    }
    private GroupDetails defaultValue(boolean reporting, int id) {
        if (!reporting) return unchanged(() -> controller.getDefaultGroupTreeOptionForUser(id), false);
        var response = unchanged(() -> controller.getReportingDefault(id), false);
        assertEquals(response.getBody() == null ? 204 : 200, response.getStatusCode().value());
        return response.getBody();
    }
    static Stream<Arguments> ordinaryCases() {
        return Arrays.asList(null, "/admin/v9/webpages/web-pages-list/", "/apps/stat/admin/", "/apps/seo/admin/", "/admin/v9/users/user-list/").stream()
            .flatMap(ref -> Stream.of(false, true).map(extra -> Arguments.of(ref == null ? null : "https://dummy.invalid" + ref, extra)));
    }

    /** Changing only Referer or extra rights never expands ordinary T/D; permitted A still works. */
    @ParameterizedTest @MethodSource("ordinaryCases")
    void ordinaryScopeIgnoresReferrer(String referrer, boolean extra) {
        rights(extra, extra, false);
        request(referrer, "dt-tree-group", null);
        request.setParameter("context", "REPORTING");
        request.setParameter("menu", "seo");
        denied("ordinary", "20");
        assertSame(folders.get(10), defaultValue(false, 20));
        assertSame(folders.get(10), defaultValue(false, 999));
        assertSame(folders.get(10), defaultValue(false, 10));
        assertEquals(List.of("10"), ids(items("ordinary", "-1")));
        assertEquals(List.of("11"), ids(items("ordinary", "10")));
    }

    /** Both reporting UI contexts and direct API calls use extra-only selection, including lazy children. */
    @ParameterizedTest @MethodSource("ordinaryCases")
    void reportingScopeIsExplicit(String referrer, boolean extra) {
        rights(extra, false, false);
        request(referrer, "dt-tree-group", null);
        assertSame(folders.get(10), defaultValue(true, 10));
        assertEquals(List.of("11"), ids(items("reporting", "10")));
        if (!extra) {
            denied("reporting", "20");
            assertEquals(List.of("10"), ids(items("reporting", "-1")));
            assertSame(folders.get(10), defaultValue(true, 20));
            assertSame(folders.get(10), defaultValue(true, 999));
        } else {
            assertEquals(List.of("21"), ids(items("reporting", "20")));
            assertSame(folders.get(20), defaultValue(true, 20));
            assertNull(defaultValue(true, 999));
            assertEquals(-1, defaultValue(true, -1).getGroupId(), "Explicit authorized All remains available");
            List<JsTreeItem> root = items("reporting", "-1");
            assertEquals(List.of("10", "20", "40", "50"), ids(root));
            assertEquals("ti ti-folder-filled", root.stream().filter(i -> i.getId().equals("20")).findFirst().orElseThrow().getIcon());
        }
    }

    /** User-rights selection uses the current edit_admins right independently of every supplied Referer. */
    @ParameterizedTest @MethodSource("ordinaryCases")
    void userRightsScopeIsExplicit(String referrer, boolean extra) {
        rights(false, extra, false);
        request(referrer, "dt-tree-group", null);
        assertEquals(List.of("11"), ids(items("users", "10")));
        assertEquals(extra ? List.of("10", "20", "40", "50") : List.of("10"), ids(items("users", "-1")));
        if (extra) assertEquals(List.of("21"), ids(items("users", "20")));
        else denied("users", "20");
    }

    /** User administration is global, while standalone permission-group/public-user rights stay restricted. */
    @Test void userRightsAndGlobalAdmin() {
        rights(false, true, false);
        assertEquals(List.of("21"), ids(items("users", "20")));
        rights(false, false, false);
        actor.getDisabledItemsTable().remove("users.perm_groups");
        denied("users", "20"); denied("ordinary", "20");
        actor.getDisabledItemsTable().remove("users.edit_public_users");
        denied("users", "20");
        actor.setEditableGroups("");
        assertEquals(List.of("21"), ids(items("ordinary", "20")));
        assertEquals(List.of("21"), ids(items("users", "20")), "Public-only does not remove an existing global folder scope");
        assertSame(folders.get(20), defaultValue(false, 20));
        assertSame(folders.get(30), defaultValue(false, 30), "Ordinary default has no new hidden policy");
    }

    /** Hidden metadata cannot return via root, lazy load, search ancestors or UI default, including global admins. */
    @Test void hiddenIsIndependentOfFolderScope() {
        for (String selector : List.of("reporting", "users")) {
            for (boolean global : List.of(false, true)) {
                actor.setEditableGroups(global ? "" : "10");
                rights(true, true, false);
                request(null, "dt-tree-group", null);
                assertFalse(ids(items(selector, "-1")).contains("30"));
                request(null, "dt-tree-group", null); denied(selector, "30");
                assertNull(defaultValue(true, 30));
                request(null, "dt-tree-group", "needle");
                List<JsTreeItem> search = items(selector, "-1");
                assertEquals(List.of("31"), ids(search));
                assertEquals("#", search.get(0).getParent());
                rights(true, true, true);
                request(null, "dt-tree-group", null);
                assertTrue(ids(items(selector, "-1")).contains("30"));
                assertEquals(List.of("31"), ids(items(selector, "30")));
                assertSame(folders.get(30), defaultValue(true, 30));
                request(null, "dt-tree-group", "needle");
                assertEquals(Set.of("30", "31"), new HashSet<>(ids(items(selector, "-1"))));
            }
        }
        rights(false, false, false); actor.setEditableGroups("30");
        assertNull(defaultValue(true, 30), "Restricted hidden fallback must also be null");
        assertSame(folders.get(30), defaultValue(false, 30));
    }

    /** UI refusal never turns internal reporting H into null or an All filter; old service overloads stay ordinary. */
    @Test void internalStatNormalizationIsSeparate() {
        rights(true, false, false);
        assertNull(defaultValue(true, 30));
        request.setParameter("rootDir", "30");
        request.setParameter("dayDate", "1700000000000-1700086400000");
        Map<String, String> params = Map.of("searchRootDir", "30", "searchDayDate", "1700000000000-1700086400000");
        assertEquals(30, readInt(() -> StatService.processMapToStatFilter(params, null, actor, GroupsTreeScope.reporting(actor)).getRootGroupId()));
        assertFalse(read(() -> StatService.processMapToStatFilter(params, null, actor, GroupsTreeScope.reporting(actor)).getRootGroupIdQuery()).isEmpty());
        assertEquals(10, readInt(() -> StatService.processMapToStatFilter(params, null, actor).getRootGroupId()));
        assertEquals(30, readInt(() -> StatService.processRequestToStatFilter(request, null, GroupsTreeScope.reporting(actor)).getRootGroupId()));
        assertEquals(10, readInt(() -> StatService.processRequestToStatFilter(request, null).getRootGroupId()));
    }

    /** Both filter inputs use an existing assigned folder, preserving assignment order and authorized All. */
    @ParameterizedTest
    @CsvSource({
        "'10,20', 20, false, 20",
        "10, 11, false, 11",
        "11, 10, false, 11",
        "11, 10, true, 10",
        "'999,20,10', -1, false, 20",
        "'999,20,10', 999, false, 20",
        "'999,20,10', 0, false, 20",
        "'999,20,10', -2, false, 20",
        "'999,20,10', 40, false, 20",
        "10, -1, true, -1",
        "'', -1, false, -1"
    })
    void resolvesStatisticsRoot(String assigned, int requested, boolean globalReporting, int expected) {
        actor.setEditableGroups(assigned);
        rights(globalReporting, false, false);
        GroupsTreeScope scope = GroupsTreeScope.reporting(actor);
        request.setParameter("rootDir", String.valueOf(requested));
        Map<String, String> params = Map.of("searchRootDir", String.valueOf(requested));
        assertEquals(expected, defaultValue(true, requested).getGroupId());
        assertEquals(expected, readInt(() -> StatService.processMapToStatFilter(params, null, actor, scope).getRootGroupId()));
        assertEquals(expected, readInt(() -> StatService.processRequestToStatFilter(request, null, scope).getRootGroupId()));
    }

    /** A navigation ancestor opens the assigned branch, while the restored report covers only its subtree. */
    @Test void navigationAncestorRestoresAssignedStatisticsSubtree() {
        actor.setEditableGroups("11");
        folder(12, 10, "Sibling", "a.invalid", false);
        folder(13, 11, "Child", "a.invalid", false);

        JsTreeItem parent = items("reporting", "-1").stream().filter(item -> "10".equals(item.getId())).findFirst().orElseThrow();
        assertEquals("ti ti-folder-x", parent.getIcon());
        assertEquals(List.of("11"), ids(items("reporting", "10")));
        assertSame(folders.get(10), defaultValue(false, 10));
        assertSame(folders.get(11), defaultValue(true, 10));

        FilterHeaderDto filter = read(() -> StatService.processMapToStatFilter(
            Map.of("searchRootDir", "10"), null, actor, GroupsTreeScope.reporting(actor)));
        assertEquals(11, readInt(filter::getRootGroupId));
        String subtree = read(filter::getRootGroupIdQuery);
        assertTrue(subtree.contains("13"), "Include the assigned folder's child");
        assertFalse(subtree.contains("12"), "Exclude its sibling");
    }

    /** With only stale assignments the picker is empty and neither data path constructs a subtree filter. */
    @Test void rejectsStatisticsWithoutAnExistingAssignedFolder() {
        actor.setEditableGroups("999,998");
        GroupsTreeScope scope = GroupsTreeScope.reporting(actor);
        request.setParameter("rootDir", "999");
        assertNull(defaultValue(true, 999));
        assertThrows(AccessDeniedException.class, () -> read(() -> StatService.processMapToStatFilter(Map.of("searchRootDir", "999"), null, actor, scope)));
        assertThrows(AccessDeniedException.class, () -> read(() -> StatService.processRequestToStatFilter(request, null, scope)));
        Mockito.verify(GroupsDB.getInstance(), Mockito.never()).expandGroupIdsToChilds(Mockito.any(int[].class));
    }

    /** A MultiWeb fallback must belong to the domain used by the statistics query. */
    @Test void statisticsFallbackStaysInTheCurrentDomain() {
        cloud = true;
        // The current domain root (10) is viewable as the parent of the assigned folder (11).
        actor.setEditableGroups("40,999,11");
        GroupsTreeScope scope = GroupsTreeScope.reporting(actor);
        assertEquals(11, readInt(() -> GroupsTreeService.getDefaultGroupIdForUser(-1, actor, scope)));
        assertEquals(11, defaultValue(true, 999).getGroupId());
        assertEquals(11, defaultValue(true, 40).getGroupId());
        assertEquals(11, readInt(() -> GroupsTreeService.getDefaultGroupIdForUser(40, actor, scope)));
        request.setParameter("searchRootDir", "999");
        Map<String, String> params = Map.of("searchRootDir", "999");
        assertEquals(11, readInt(() -> StatService.processMapToStatFilter(params, null, actor, scope).getRootGroupId()));
        assertEquals(11, readInt(() -> StatService.processRequestToStatFilter(request, null, scope).getRootGroupId()));
        actor.setEditableGroups("40,999");
        assertThrows(AccessDeniedException.class, () -> readInt(() -> GroupsTreeService.getDefaultGroupIdForUser(-1, actor, scope)));
        assertNull(defaultValue(true, 999));

        rights(true, false, false);
        assertEquals(10, readInt(() -> StatService.processMapToStatFilter(Map.of("searchRootDir", "40"), null, actor, GroupsTreeScope.reporting(actor)).getRootGroupId()));
    }

    /** Re-reading a selected MultiWeb folder after deletion cannot grant access to its whole domain. */
    @Test void deletedCloudStatisticsRootIsDenied() {
        cloud = true;
        actor.setEditableGroups("11");
        FilterHeaderDto filter = read(() -> StatService.processMapToStatFilter(Map.of("searchRootDir", "11"), null, actor, GroupsTreeScope.reporting(actor)));
        assertEquals(11, readInt(filter::getRootGroupId));
        folders.remove(11);
        assertThrows(AccessDeniedException.class, () -> readInt(filter::getRootGroupId));
        assertThrows(AccessDeniedException.class, () -> read(filter::getRootGroupIdQuery));
        assertThrows(AccessDeniedException.class, () -> read(() -> StatDB.getRootGroupWhere("group_id", 11)));
    }

    /** A folder deleted after selection cannot turn its statistics predicate into an unrestricted query. */
    @Test void deletedStatisticsSubtreeMatchesNoRows() {
        int selected = readInt(() -> GroupsTreeService.getDefaultGroupIdForUser(11, actor, GroupsTreeScope.reporting(actor)));
        assertEquals("AND group_id IN (11)", read(() -> StatDB.getRootGroupWhere("group_id", selected)).trim());
        folder(12, selected, "Child", "a.invalid", false);
        folders.remove(selected);
        assertEquals("AND 1=0", read(() -> StatDB.getRootGroupWhere("group_id", selected)).trim());
        assertEquals("AND 1=0", read(() -> StatDB.getRootGroupWhere("group_id", String.valueOf(selected))).trim());
        assertEquals("AND 1=0", read(() -> FilterHeaderDto.groupIdToQuery(selected)).trim());
        assertEquals("", read(() -> StatDB.getRootGroupWhere("group_id", -1)));
    }

    /** Non-cloud current-domain/shared selection and domain enumeration are distinct operations. */
    @Test void nonCloudDomainModes() {
        actor.setEditableGroups("");
        request(null, "dt-tree-group-alldomains", null);
        assertEquals(List.of("10", "20", "40", "50"), ids(items("ordinary", "-1")));
        multiDomain = true;
        request(null, "dt-tree-group", null);
        assertEquals(List.of("10", "20", "50"), ids(items("ordinary", "-1")));
        request(null, "dt-tree-group-alldomains", null);
        assertEquals(List.of("domain:a.invalid"), ids(items("reporting", "-1")));
        rights(true, false, false);
        assertEquals(List.of("domain:a.invalid", "domain:b.invalid"), ids(items("reporting", "-1")));
        assertEquals(List.of("10", "20", "50"), ids(items("reporting", "domain:a.invalid")));
        assertEquals(List.of("40", "50"), ids(items("reporting", "domain:b.invalid")));
    }

    /** Cloud root normalization retains its existing domain rule independently of hidden UI filtering. */
    @Test void cloudRemainsSeparate() {
        cloud = true; multiDomain = true; actor.setEditableGroups("");
        assertSame(folders.get(20), defaultValue(false, 20), "Keep the requested folder in the current domain");
        assertSame(folders.get(10), defaultValue(false, 40), "Use the current domain root for a folder in another domain");
        rights(true, false, false);
        assertSame(folders.get(20), defaultValue(true, 20));
        assertSame(folders.get(10), defaultValue(true, -1));
        assertSame(folders.get(10), defaultValue(true, 40));
        folder(51, 0, "Unassigned", null, false);
        assertSame(folders.get(10), defaultValue(true, 51));
        Map<String, String> params = Map.of("searchRootDir", "40", "searchDayDate", "1700000000000-1700086400000");
        assertEquals(10, readInt(() -> StatService.processMapToStatFilter(params, null, actor, GroupsTreeScope.reporting(actor)).getRootGroupId()));
    }

    /** The MultiWeb reporting picker offers only real folders owned by the active domain. */
    @ParameterizedTest
    @CsvSource({"false, false", "false, true", "true, false", "true, true"})
    void cloudReportingPickerStaysInDomain(boolean globalReporting, boolean multiDomainEnabled) {
        cloud = true;
        multiDomain = multiDomainEnabled;
        actor.setEditableGroups("");
        rights(globalReporting, false, false);
        String mode = "dt-tree-groupid-alldomains-all";
        request(null, mode, null);
        assertEquals(List.of("10", "20"), ids(items("reporting", "-1")));
        assertEquals(List.of("11"), ids(items("reporting", "10")));
        denied("reporting", "40");
        assertEquals(10, defaultValue(true, -1).getGroupId());

        folder(41, 40, "A1", "b.invalid", false);
        request(null, mode, "A1");
        assertEquals(Set.of("10", "11"), new HashSet<>(ids(items("reporting", "-1"))));
    }

    /** Expanded folder selection never grants page data outside parentEditable. */
    @Test void pageParentConditionAndRecursion() {
        rights(true, true, false);
        request(null, "dt-tree-page-array-alldomains", null);
        assertEquals(List.of("21"), ids(items("users", "20")));
        assertEquals(List.of("11", "docId-101"), ids(items("users", "10")));
        request(null, "dt-tree-group-filter-system-trash", null);
        folders.keySet().removeAll(List.of(30, 31, 40, 50, 60));
        List<String> ids = ids(items("reporting", "-1"));
        assertEquals(List.of("10", "20", "11", "21"), ids);
    }

    /** Existing System/Trash/files modes remain distinct; their additions still obey selector hidden visibility. */
    @Test void systemTrashAndFilesKeepTheirModes() {
        folder(70, 0, "System", "", false).setFullPath("/System");
        folder(71, 70, "Trash", "", false).setFullPath("/System/Trash");
        folder(72, 70, "SystemChild", "", false).setFullPath("/System/Child");
        folder(73, 71, "TrashChild", "", true).setFullPath("/System/Trash/Child");
        folder(80, 0, "Files", "", true).setFullPath("/files");
        folder(81, 80, "needleFile", "", false).setFullPath("/files/needle");
        rights(true, false, false);
        request(null, "dt-tree-group-system", null);
        assertEquals(List.of("72"), ids(items("reporting", "-1")));
        request(null, "dt-tree-group-system", "needleFile");
        List<JsTreeItem> search = items("reporting", "-1");
        assertEquals(List.of("81"), ids(search));
        assertEquals("#", search.get(0).getParent());
        assertEquals("ti ti-folder-filled", search.get(0).getIcon());
        request(null, "dt-tree-group-trash", null);
        assertTrue(items("reporting", "-1").isEmpty());
        rights(true, false, true);
        assertEquals(List.of("73"), ids(items("reporting", "-1")));
        request(null, "dt-tree-group-system", null);
        assertEquals(List.of("72", "80"), ids(items("reporting", "-1")));
    }

    /** Selector routes are read-only explicit methods under the session-admin class guard. */
    @Test void selectorMappingsDoNotAddMutationRoutes() throws Exception {
        assertEquals("@WebjetSecurityService.isAdmin()", GroupsTreeRestController.class.getAnnotation(PreAuthorize.class).value());
        assertArrayEquals(new String[] {"/stat/tree"}, GroupsTreeRestController.class.getMethod("reportingTree", JsTreeMoveItem.class).getAnnotation(PostMapping.class).value());
        assertArrayEquals(new String[] {"/users/tree"}, GroupsTreeRestController.class.getMethod("userRightsTree", JsTreeMoveItem.class).getAnnotation(PostMapping.class).value());
        for (var method : GroupsTreeRestController.class.getMethods()) {
            PostMapping mapping = method.getAnnotation(PostMapping.class);
            if (mapping != null) for (String path : mapping.value()) assertFalse(path.matches("/(stat|users)/(move|save|delete)"));
        }
        for (String field : List.of("editableGroups", "editablePages")) {
            var userField = UserDetailsEditorFields.class.getDeclaredField(field).getAnnotation(DataTableColumn.class);
            var permissionField = PermissionGroupEditorFields.class.getDeclaredField(field).getAnnotation(DataTableColumn.class);
            assertTrue(Arrays.stream(userField.editor()[0].attr()).anyMatch(a -> a.key().equals("data-dt-field-dt-url") && a.value().equals("/admin/rest/groups/tree/users")));
            assertFalse(Arrays.stream(permissionField.editor()[0].attr()).anyMatch(a -> a.key().equals("data-dt-field-dt-url")));
        }
    }

    private int readInt(IntSupplier action) {
        return unchanged(() -> action.getAsInt(), false);
    }

    private <T> T read(Supplier<T> action) {
        return unchanged(action, false);
    }

    private <T> T unchanged(Supplier<T> action, boolean allowSessionGroup) {
        Object before = state();
        Map<String, Object> sessionBefore = session(allowSessionGroup);
        Object requestBefore = requestState();
        try { return action.get(); }
        finally {
            assertEquals(before, state(), "Every field of every dummy folder/page/identity/config/cache");
            assertEquals(sessionBefore, session(allowSessionGroup), "Only successful tree groupId may change");
            assertEquals(requestBefore, requestState(), "Request parameters, headers and attributes");
            assertEquals(beforeFs, snapshotFs());
            assertTrue(forbiddenCalls.isEmpty(), forbiddenCalls.toString());
        }
    }
    private Map<String, Object> session(boolean skipGroup) {
        Map<String, Object> result = new TreeMap<>();
        for (String key : Collections.list(request.getSession().getAttributeNames())) {
            if (!skipGroup || !key.equals(Constants.SESSION_GROUP_ID)) result.put(key, freeze(request.getSession().getAttribute(key)));
        }
        return result;
    }
    private Object state() {
        return freeze(Arrays.asList(folders, pages, actor, requestBean, configuration, runtime, cloud, multiDomain));
    }
    private Object requestState() {
        Map<String, Object> attributes = new TreeMap<>();
        for (String key : Collections.list(request.getAttributeNames())) attributes.put(key, request.getAttribute(key));
        Map<String, Object> headers = new TreeMap<>();
        for (String key : Collections.list(request.getHeaderNames())) headers.put(key, Collections.list(request.getHeaders(key)));
        return freeze(Arrays.asList(attributes, headers, request.getParameterMap()));
    }
    private Object freeze(Object value) {
        if (value == null || value instanceof String || value instanceof Number || value instanceof Boolean || value instanceof Enum<?>) return value;
        if (value instanceof Date date) return date.getTime();
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new TreeMap<>();
            map.forEach((key, item) -> result.put(key.toString(), freeze(item))); return result;
        }
        if (value instanceof Collection<?> collection) return collection.stream().map(this::freeze).toList();
        if (value.getClass().isArray()) {
            List<Object> result = new ArrayList<>();
            for (int i = 0; i < Array.getLength(value); i++) result.add(freeze(Array.get(value, i))); return result;
        }
        Map<String, Object> result = new TreeMap<>();
        for (Class<?> type = value.getClass(); type != Object.class; type = type.getSuperclass()) {
            for (var field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                try { field.setAccessible(true); result.put(type.getName() + "." + field.getName(), freeze(field.get(value))); }
                catch (IllegalAccessException error) { throw new AssertionError(error); }
            }
        }
        return result;
    }
    private Map<String, String> snapshotFs() {
        try (var paths = Files.walk(fs)) {
            Map<String, String> result = new TreeMap<>();
            for (Path path : paths.toList()) result.put(fs.relativize(path).toString(), Files.isDirectory(path) ? "directory" : Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
            return result;
        } catch (Exception error) { throw new AssertionError(error); }
    }
    @AfterEach void cleanup() throws Exception {
        try {
            if (beforeFs != null) assertEquals(beforeFs, snapshotFs());
            assertTrue(forbiddenCalls.isEmpty(), forbiddenCalls.toString());
        } finally {
            Collections.reverse(isolation);
            for (AutoCloseable item : isolation) item.close();
        }
    }
}
