package sk.iway.iwcm.editor.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Pattern;

import jakarta.persistence.Column;
import jakarta.persistence.Persistence;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockSettings;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.DocHistoryRepository;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.HistoryDB;
import sk.iway.iwcm.doc.MultigroupMapping;
import sk.iway.iwcm.doc.MultigroupMappingDB;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.facade.EditorFacade;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.datatable.DatatableRestControllerV2;
import sk.iway.iwcm.system.adminlog.AuditEntityListener;
import sk.iway.iwcm.database.JpaDB;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;

/** Exercises page list and history controllers against detached dummy rows and a Criteria adapter. */
class WebpageReadScopeTest {
    private static final int RECENT = -910;
    private static final int A = 101;
    private static final int B = 202;
    private static final int OTHER = 303;
    private static final int H_A = 1001;
    private static final int H_B = 2002;
    private static final int H_OTHER = 3003;

    @TempDir Path scratch;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final Map<Integer, GroupDetails> folders = new TreeMap<>();
    private final Map<Integer, DocDetails> pages = new TreeMap<>();
    private final Map<Integer, DocDetails> history = new TreeMap<>();
    private final Map<Integer, Integer> masters = new TreeMap<>();
    private final List<Integer> historyReads = new ArrayList<>();
    private List<Integer> queryMatches;
    private Identity user;
    private WebpagesRestController webpages;
    private DocHistoryRestController histories;
    private boolean checkPublicGroups;
    private boolean cloud;
    private int selectedDomain;
    private int exportAuditRequests;
    private boolean includeUnrelatedHistory;

    @BeforeEach void setUp() throws Exception {
        // The first WebJET hook blocks default pool and factory entry points.
        keep(mockStatic(DBPool.class, call -> {
            if (call.getMethod().getName().equals("getDBName")) return "f010-dummy";
            throw unexpected(call.getMethod());
        }));
        block(Persistence.class);
        keep(mockStatic(JpaTools.class, call -> {
            if (Set.of("in", "notIn", "membership", "removePredicateWithName", "isPredicateForField").contains(call.getMethod().getName()))
                return call.callRealMethod();
            throw unexpected(call.getMethod());
        }));
        keep(mockConstruction(JpaDB.class, (mock, context) -> { throw unexpected("JpaDB"); }));
        keep(mockConstruction(AuditEntityListener.class, (mock, context) -> { throw unexpected("audit listener"); }));
        block(TemplatesDB.class);
        block(PropDB.class);
        block(ConfDB.class);
        block(Cache.class);
        block(FileIndexer.class);
        block(FileIndexerTools.class);
        block(WebjetEventPublisher.class);
        block(SendMail.class);
        keep(mockStatic(Adminlog.class, call -> {
            if (call.getMethod().getName().equals("add") && call.getArguments().length == 4 &&
                    Objects.equals(Adminlog.TYPE_FORM_EXPORT, call.getArgument(0))) {
                exportAuditRequests++;
                return null;
            }
            throw unexpected(call.getMethod());
        }));
        keep(mockStatic(Logger.class, call -> {
            if (call.getMethod().getName().equals("debug")) return null;
            throw unexpected(call.getMethod());
        }));
        keep(mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getBoolean" -> "adminCheckUserGroups".equals(call.getArgument(0)) && checkPublicGroups;
            case "getInt" -> switch (call.<String>getArgument(0)) {
                case "rootGroupId" -> 11;
                case "systemPagesRecentPages" -> RECENT;
                default -> 0;
            };
            case "getString" -> "webpagesFunctionsPerms".equals(call.getArgument(0)) ? "menuWebpages" : "";
            case "getInstallName" -> "f010-dummy";
            default -> throw unexpected(call.getMethod());
        }));
        keep(mockStatic(InitServlet.class, call -> {
            return switch (call.getMethod().getName()) {
                case "isTypeCloud" -> cloud;
                case "isWebjetInitialized" -> false;
                default -> throw unexpected(call.getMethod());
            };
        }));
        keep(mockStatic(CloudToolsForCore.class, call -> switch (call.getMethod().getName()) {
            case "getDomainId" -> selectedDomain;
            case "getRootGroupIds" -> "10";
            default -> throw unexpected(call.getMethod());
        }));
        keep(mockStatic(Tools.class, call -> {
            if (Set.of("getSpringBean", "invokeMethod", "getRealPath").contains(call.getMethod().getName()))
                throw unexpected(call.getMethod());
            return call.callRealMethod();
        }));
        Prop prop = mock(Prop.class, call -> {
            if (call.getMethod().getName().equals("getText")) return call.getArgument(0);
            throw unexpected(call.getMethod());
        });
        keep(mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return prop;
            throw unexpected(call.getMethod());
        }));
        keep(mockStatic(UsersDB.class, call -> switch (call.getMethod().getName()) {
            case "getCurrentUser", "checkUserPerms" -> call.callRealMethod();
            case "getUser" -> {
                UserDetails author = mock(UserDetails.class);
                when(author.getFullName()).thenReturn("dummy author " + call.getArgument(0));
                yield author;
            }
            default -> throw unexpected(call.getMethod());
        }));
        Modules modules = mock(Modules.class, call -> {
            if (Set.of("isAvailable", "isAllowedForDomain").contains(call.getMethod().getName())) return true;
            throw unexpected(call.getMethod());
        });
        keep(mockStatic(Modules.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return modules;
            throw unexpected(call.getMethod());
        }));
        configureStorageDoubles();

        user = new Identity();
        user.setUserId(42);
        user.setValid(true);
        user.setAdmin(true);
        user.setEditableGroups("10");
        user.setDisabledItemsTable(new TreeMap<>());
        folder(5, 0);
        folder(10, 5);
        folder(11, 10);
        folder(20, 5);
        folder(30, 0);
        page(A, 11, 42, 7, "77");
        page(B, 20, 52, 7, "77");
        page(OTHER, 30, 53, 8, null);
        revision(H_A, A);
        revision(H_B, B);
        revision(H_OTHER, OTHER);

        DocDetailsRepository repository = mock(DocDetailsRepository.class, call -> switch (call.getMethod().getName()) {
            case "findAll" -> query(call.getArgument(0), call.getArgument(1));
            case "findAllByOrderByDateCreatedDesc" -> query(Specification.unrestricted(), call.getArgument(0));
            case "findDistinctPageAccessGroupValues" -> pages.values().stream()
                .map(doc -> doc.getPasswordProtected() + "#").distinct().toList();
            default -> throw unexpected(call.getMethod());
        });
        webpages = new WebpagesRestController(repository, mock(EditorFacade.class, call -> { throw unexpected(call.getMethod()); }),
            null, null, null);
        histories = new DocHistoryRestController(mock(DocHistoryRepository.class, call -> { throw unexpected(call.getMethod()); }));
        Files.createDirectories(scratch.resolve("other/empty"));
        Files.write(scratch.resolve("payload.bin"), new byte[] {0, 7, -1});
        Files.writeString(scratch.resolve("other/keep.txt"), "unrelated sentinel");
    }

    private void configureStorageDoubles() {
        GroupsDB groups = mock(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getGroup" -> folders.get(call.<Integer>getArgument(0));
            case "getParents" -> parents(call.getArgument(0));
            case "getGroupsAll" -> List.copyOf(folders.values());
            case "getGroupsTree" -> subtree(call.getArgument(0));
            default -> throw unexpected(call.getMethod());
        });
        keep(mockStatic(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> groups;
            case "isGroupEditable" -> call.callRealMethod();
            case "isGroupViewable" -> user != null && "101".equals(user.getEditablePages()) && Objects.equals(11, call.getArgument(1));
            default -> throw unexpected(call.getMethod());
        }));
        DocDB docs = mock(DocDB.class, call -> switch (call.getMethod().getName()) {
            case "getDoc", "getBasicDocDetails" -> {
                DocDetails stored = pages.get(call.<Integer>getArgument(0));
                yield stored == null ? null : detached(stored);
            }
            case "getPublicableDocs" -> List.of(detached(history.get(H_B)));
            default -> throw unexpected(call.getMethod());
        });
        keep(mockStatic(DocDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> docs;
            case "canAccess" -> call.callRealMethod();
            default -> throw unexpected(call.getMethod());
        }));
        UserGroupsDB accessGroups = mock(UserGroupsDB.class, call -> {
            if (call.getMethod().getName().equals("getUserGroupsByTypeId")) return List.of();
            if (call.getMethod().getName().equals("getUserGroup")) {
                if (!Set.of(77, 88, 99).contains(call.getArgument(0))) return null;
                UserGroupDetails group = mock(UserGroupDetails.class);
                when(group.getUserGroupType()).thenReturn(Objects.equals(88, call.getArgument(0))
                    ? UserGroupDetails.TYPE_EMAIL : UserGroupDetails.TYPE_PERMS);
                return group;
            }
            throw unexpected(call.getMethod());
        });
        keep(mockStatic(UserGroupsDB.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return accessGroups;
            throw unexpected(call.getMethod());
        }));
        keep(mockStatic(MultigroupMappingDB.class, call -> switch (call.getMethod().getName()) {
            case "getMasterDocId" -> masters.getOrDefault(call.<Integer>getArgument(0), -1);
            case "getMasterIdsBySlaveGroups" -> call.callRealMethod();
            case "getSlaveMappings" -> masters.entrySet().stream().filter(entry -> entry.getValue().equals(call.getArgument(0)))
                .map(entry -> {
                    MultigroupMapping mapping = new MultigroupMapping();
                    mapping.setDocId(entry.getKey());
                    mapping.setMasterId(entry.getValue());
                    return mapping;
                }).toList();
            default -> throw unexpected(call.getMethod());
        }));
        keep(mockConstruction(SimpleQuery.class, strict(call -> {
            if (!call.getMethod().getName().equals("forListNumber")) throw unexpected(call.getMethod());
            String sql = call.getArgument(0);
            String prefix = "SELECT DISTINCT m.master_id FROM multigroup_mapping m JOIN documents d ON d.doc_id=m.doc_id"
                + " WHERE m.master_id>0 AND (d.group_id IN (";
            assertTrue(sql.startsWith(prefix), sql);
            assertTrue(sql.endsWith("))"), sql);
            List<String> folderIds = List.of(sql.substring(prefix.length(), sql.length() - 2).split(",\\s*"));
            return masters.entrySet().stream()
                .filter(entry -> pages.containsKey(entry.getKey()))
                .filter(entry -> folderIds.contains(String.valueOf(pages.get(entry.getKey()).getGroupId())))
                .map(Map.Entry::getValue).distinct().toList();
        })));
        keep(mockConstruction(HistoryDB.class, strict(call -> {
            if (!call.getMethod().getName().equals("getHistory")) throw unexpected(call.getMethod());
            int id = call.getArgument(0);
            assertFalse(call.<Boolean>getArgument(1));
            assertFalse(call.<Boolean>getArgument(2));
            historyReads.add(id);
            return history.values().stream().filter(doc -> doc.getDocId() == id ||
                (includeUnrelatedHistory && doc.getHistoryId() == H_OTHER)).map(this::detached).toList();
        })));
        keep(mockStatic(EditorDB.class, call -> {
            if (call.getMethod().getName().equals("isPageEditable")) return false;
            throw unexpected(call.getMethod());
        }));
        // Option lookups are isolated. Static list assembly and page processing still run.
        keep(mockConstruction(WebpagesService.class, strict(call -> {
            if (Set.of("getTemplates", "getMenuList", "getHeaderList", "getHeaderFooterMenuList", "getPerexGroups")
                    .contains(call.getMethod().getName())) return List.of();
            throw unexpected(call.getMethod());
        })));
    }

    private List<GroupDetails> subtree(int group) {
        return folders.values().stream()
            .filter(folder -> folder.getGroupId() == group ||
                List.of(parents(folder.getGroupId()).split(",")).contains(Integer.toString(group)))
            .toList();
    }

    private String parents(int group) {
        List<String> ids = new ArrayList<>();
        GroupDetails folder = folders.get(group);
        while (folder != null && folder.getParentGroupId() > 0) {
            ids.add(Integer.toString(folder.getParentGroupId()));
            folder = folders.get(folder.getParentGroupId());
        }
        return String.join(",", ids);
    }

    private void folder(int id, int parent) {
        GroupDetails folder = new GroupDetails();
        folder.setGroupId(id);
        folder.setParentGroupId(parent);
        folder.setFullPath("/dummy/" + id);
        folders.put(id, folder);
    }

    private void page(int id, int group, int author, int template, String access) {
        DocDetails doc = new DocDetails();
        doc.setDocId(id);
        doc.setGroupId(group);
        doc.setTitle("dummy title " + id);
        doc.setData("dummy body " + id);
        doc.setAuthorId(author);
        doc.setTempId(template);
        doc.setRootGroupL1(10);
        doc.setVirtualPath("/dummy/" + id);
        doc.setPasswordProtected(access);
        pages.put(id, doc);
    }

    private void revision(int historyId, int docId) {
        DocDetails doc = detached(pages.get(docId));
        doc.setHistoryId(historyId);
        doc.setAuthorName("version author " + historyId);
        doc.setTitle("version " + historyId);
        history.put(historyId, doc);
    }

    private List<Field> columns(Object row) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> type = row.getClass(); type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.isAnnotationPresent(Column.class)) {
                    field.setAccessible(true);
                    fields.add(field);
                }
            }
        }
        return fields;
    }

    private DocDetails detached(DocDetails stored) {
        DocDetails doc = new DocDetails();
        try {
            for (Field field : columns(stored)) field.set(doc, field.get(stored));
        } catch (IllegalAccessException e) {
            throw new AssertionError(e);
        }
        doc.setHistoryId(stored.getHistoryId());
        doc.setAuthorName(stored.getAuthorName());
        doc.setEditorFields(mock(DocEditorFields.class, call -> {
            if (call.getMethod().getName().equals("fromDocDetails")) return null;
            throw unexpected(call.getMethod());
        }));
        return doc;
    }

    private Map<String, Object> rows() throws Exception {
        Map<String, Object> snapshot = new HashMap<>();
        for (var table : List.of(pages, history, folders)) {
            for (var row : table.entrySet()) {
                for (Field field : columns(row.getValue())) {
                    snapshot.put(row.getValue().getClass().getName() + ":" + row.getKey() + ":" + field.getName(),
                        Objects.toString(field.get(row.getValue())));
                }
            }
        }
        history.forEach((id, version) -> snapshot.put("revision:" + id, List.of(
            version.getHistoryId(), version.getAuthorName(), version.isPublicable(),
            version.isHistoryActual(), version.isHistoryAwaitingApprove()
        )));
        snapshot.put("mappings", Map.copyOf(masters));
        return snapshot;
    }

    private Map<String, String> disk() throws Exception {
        Map<String, String> snapshot = new TreeMap<>();
        try (var paths = Files.walk(scratch)) {
            for (Path path : paths.toList()) {
                assertFalse(Files.isSymbolicLink(path));
                snapshot.put(scratch.relativize(path).toString(), Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
                    ? "directory" : "file:" + Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
            }
        }
        return snapshot;
    }

    private MockHttpServletRequest request(Map<String, String> params) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("GET");
        params.forEach(request::setParameter);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        return request;
    }

    private Page<DocDetails> pageRequest(boolean search, Map<String, String> params, int number) throws Exception {
        var beforeRows = rows();
        var beforeFiles = disk();
        var request = request(params);
        webpages.setRequest(request);
        queryMatches = null;
        try {
            Pageable pageable = PageRequest.of(number, 1);
            return search
                ? webpages.findByColumns(DatatableRestControllerV2.getParamsMap(request), pageable, new DocDetails())
                : webpages.getAll(pageable);
        } finally {
            assertEquals(beforeRows, rows());
            assertEquals(beforeFiles, disk());
        }
    }

    private Page<DocHistoryDto> historyRequest(Map<String, String> params) throws Exception {
        var beforeRows = rows();
        var beforeFiles = disk();
        histories.setRequest(request(params));
        try {
            return histories.getAll(PageRequest.of(0, 1));
        } finally {
            assertEquals(beforeRows, rows());
            assertEquals(beforeFiles, disk());
        }
    }

    private void assertPage(Page<DocDetails> result, int total, Integer expectedId, boolean body) {
        assertEquals(total, result.getTotalElements());
        assertNotNull(queryMatches);
        assertEquals(total, queryMatches.size(), "The total must come from the scoped query");
        if (expectedId == null) {
            assertTrue(result.isEmpty());
        } else {
            assertEquals(List.of(expectedId), result.getContent().stream().map(DocDetails::getDocId).toList());
            DocDetails doc = result.getContent().get(0);
            assertEquals("dummy title " + expectedId, doc.getTitle());
            assertEquals("dummy author " + pages.get(expectedId).getAuthorId(), doc.getAuthorName());
            assertEquals(body ? "dummy body " + expectedId : WebpagesService.DATA_NOT_LOADED, doc.getData());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void ordinarySearchIntersectsSubmittedSelectionWithScope(boolean export) throws Exception {
        Map<String, String> params = new HashMap<>(Map.of("export", Boolean.toString(export)));
        assertPage(pageRequest(true, params, 0), 1, A, export);
        assertPage(pageRequest(true, params, 1), 1, null, export);
        assertEquals(List.of(A), queryMatches);

        params.put("groupId", "20");
        assertPage(pageRequest(true, params, 0), 0, null, export);
        params.put("groupIdList", "20");
        params.put("groupId", "11");
        params.put("docId", Integer.toString(B));
        assertPage(pageRequest(true, params, 0), 0, null, export);
        params.put("groupIdList", "9999*");
        assertPage(pageRequest(true, params, 0), 0, null, export);
        params.put("groupIdList", "5*");
        params.put("auditVersion", "true");
        assertPage(pageRequest(true, params, 0), 1, A, export);
        params.put("searchTitle", "dummy title 202");
        assertPage(pageRequest(true, params, 0), 0, null, export);
        assertEquals(export ? 7 : 0, exportAuditRequests);
    }

    @Test void listCannotOpenAnUnrelatedFolder() {
        RuntimeException denied = assertThrows(RuntimeException.class,
            () -> pageRequest(false, Map.of("groupId", "20", "export", "true"), 0));
        assertEquals("components.jstree.access_denied__group", denied.getMessage());
        assertNull(queryMatches);
    }

    @ParameterizedTest
    @ValueSource(strings = {"userGroupId", "tempId", "recent", "recursive", "groupIdList"})
    void nonAuditListsAndTheirExportsUseTheSameScope(String filter) throws Exception {
        Map<String, String> params = new HashMap<>(Map.of("groupId", "11"));
        switch (filter) {
            case "userGroupId" -> params.put("userGroupId", "77");
            case "tempId" -> params.put("tempId", "7");
            case "recent" -> {
                params.put("groupId", Integer.toString(RECENT));
                pages.get(B).setAuthorId(user.getUserId());
            }
            case "recursive" -> {
                params.put("groupId", "5");
                params.put("recursive", "true");
                user.setEditableGroups("5");
                user.setEditablePages("");
                // B's actual folder is outside the granted subtree.
                folders.get(20).setParentGroupId(0);
            }
            default -> params.put("groupIdList", "5*");
        }
        assertPage(pageRequest(false, params, 0), 1, A, false);
        params.put("export", "true");
        assertPage(pageRequest(false, params, 0), 1, A, false);
        assertPage(pageRequest(false, params, 1), 1, null, false);
        assertEquals(List.of(A), queryMatches);
        assertEquals(2, exportAuditRequests);
    }

    @Test void recentSearchKeepsAuthorAndDomainFilters() throws Exception {
        cloud = true;
        selectedDomain = 10;
        pages.get(B).setAuthorId(user.getUserId());
        pages.get(OTHER).setAuthorId(user.getUserId());
        pages.get(OTHER).setGroupId(11);
        pages.get(OTHER).setRootGroupL1(20);
        var params = Map.of("groupId", Integer.toString(RECENT), "export", "true");
        assertPage(pageRequest(true, params, 0), 1, A, false);
    }

    @Test void globalExplicitAndMirrorGrantsArePreserved() throws Exception {
        user.setEditableGroups("");
        assertPage(pageRequest(true, Map.of(), 1), 3, B, false);

        user.setEditableGroups("30");
        user.setEditablePages(Integer.toString(A));
        assertPage(pageRequest(true, Map.of("groupId", "11"), 0), 1, A, false);
        assertPage(pageRequest(false, Map.of("groupId", "11"), 0), 1, A, false);

        user.setEditablePages("");
        user.setEditableGroups("10");
        masters.put(A, B);
        folders.get(20).setDomainName("shared-dummy.invalid");
        assertPage(pageRequest(true, Map.of("groupId", "20"), 0), 1, B, false);
        masters.clear();
        assertPage(pageRequest(true, Map.of("groupId", "20"), 0), 0, null, false);
    }

    @Test void publicPageAndInheritedFolderRestrictionsAreAppliedInTheQuery() throws Exception {
        checkPublicGroups = true;
        user.setEditableGroups("");
        user.setUserGroupsIds("77");
        pages.get(B).setPasswordProtected("77 ");
        folders.get(30).setPasswordProtected("99");
        assertPage(pageRequest(true, Map.of("export", "true"), 0), 1, A, true);
        pages.get(B).setPasswordProtected("88");
        assertPage(pageRequest(true, Map.of(), 1), 2, B, false);
        pages.get(OTHER).setPasswordProtected("77");
        assertPage(pageRequest(true, Map.of(), 2), 3, OTHER, false);
        pages.get(OTHER).setPasswordProtected(null);
        assertPage(pageRequest(false, Map.of("tempId", "8", "groupId", "11"), 0), 0, null, false);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void historyChecksLiveTargetBeforeLoadingVersions(boolean export) throws Exception {
        Map<String, String> params = new HashMap<>(Map.of("export", Boolean.toString(export), "groupId", "11"));
        params.put("docId", Integer.toString(B));
        assertTrue(historyRequest(params).isEmpty());
        assertTrue(historyReads.isEmpty());

        params.put("docId", "9999");
        assertTrue(historyRequest(params).isEmpty());
        assertTrue(historyReads.isEmpty());
        params.put("docId", Integer.toString(A));
        Page<DocHistoryDto> own = historyRequest(params);
        assertEquals(1, own.getTotalElements());
        assertVersion(own, A, H_A);
        history.remove(H_A);
        assertTrue(historyRequest(params).isEmpty());
        assertEquals(List.of(A, A), historyReads);
    }

    @Test void sharedHistoryChecksActualMasterAndSourceAccessGroups() throws Exception {
        masters.put(A, B);
        user.setEditableGroups("30");
        user.setEditablePages(Integer.toString(A));
        var params = Map.of("docId", Integer.toString(A), "export", "true");
        includeUnrelatedHistory = true;
        assertVersion(historyRequest(params), A, H_B);
        historyReads.clear();

        checkPublicGroups = true;
        user.setUserGroupsIds("77");
        pages.get(B).setPasswordProtected("99");
        assertTrue(historyRequest(params).isEmpty());
        assertTrue(historyReads.isEmpty());
        pages.get(B).setPasswordProtected("77");
        history.get(H_B).setPasswordProtected("99");
        assertTrue(historyRequest(params).isEmpty());
        assertEquals(List.of(B), historyReads);
        historyReads.clear();

        pages.remove(B);
        assertTrue(historyRequest(params).isEmpty());
        assertTrue(historyReads.isEmpty());
    }

    @Test void globalAdministratorCanReadOrdinaryForeignFolderHistory() throws Exception {
        user.setEditableGroups("");
        assertVersion(historyRequest(Map.of("docId", Integer.toString(B))), B, H_B);
        assertEquals(List.of(B), historyReads);
    }

    @Test void auditListsKeepTheirExplicitGlobalException() throws Exception {
        checkPublicGroups = true;
        Map<String, String> params = Map.of("groupId", "11", "auditVersion", "true", "export", "true");
        user.getDisabledItemsTable().put("cmp_adminlog", "cmp_adminlog");
        assertThrows(IllegalArgumentException.class, () -> pageRequest(false, params, 0));
        assertThrows(IllegalArgumentException.class, () -> historyRequest(params));

        user.getDisabledItemsTable().remove("cmp_adminlog");
        assertPage(pageRequest(false, params, 1), 3, B, false);
        assertVersion(historyRequest(params), B, H_B);
        assertTrue(historyReads.isEmpty(), "Audit scheduling uses its own global query");
    }

    private void assertVersion(Page<DocHistoryDto> result, int expectedDoc, int expectedHistory) {
        assertEquals(1, result.getTotalElements());
        DocHistoryDto doc = result.getContent().get(0);
        assertEquals(expectedDoc, doc.getDocId());
        assertEquals((long) expectedHistory, doc.getId());
        assertEquals("version " + expectedHistory, doc.getTitle());
        assertEquals("version author " + expectedHistory, doc.getAuthorName());
    }

    private Page<DocDetails> query(Specification<DocDetails> spec, Pageable pageable) {
        Criteria criteria = new Criteria();
        Predicate selection = spec.toPredicate(criteria.root(), criteria.query(), criteria.builder());
        List<DocDetails> matched = pages.values().stream()
            .filter(row -> selection == null || Boolean.TRUE.equals(criteria.eval(selection, row)))
            .toList();
        queryMatches = matched.stream().map(DocDetails::getDocId).toList();
        List<DocDetails> content = matched.stream().skip(pageable.getOffset()).limit(pageable.getPageSize())
            .map(this::detached).toList();
        return new PageImpl<>(content, pageable, matched.size());
    }

    /** Evaluates the Criteria used here over stored columns before taking a page. */
    private static final class Criteria {
        private final Map<Object, Function<DocDetails, Object>> expressions = new IdentityHashMap<>();

        @SuppressWarnings("unchecked")
        Root<DocDetails> root() {
            return mock(Root.class, call -> {
                if (!call.getMethod().getName().equals("get")) throw unexpected(call.getMethod());
                String column = call.getArgument(0);
                Class<?> type = switch (column) {
                    case "id" -> Long.class;
                    case "groupId", "tempId", "authorId", "rootGroupL1", "rootGroupL2" -> Integer.class;
                    case "passwordProtected", "virtualPath", "title", "dateCreated" -> String.class;
                    default -> throw new IllegalArgumentException(column);
                };
                var path = mock(jakarta.persistence.criteria.Path.class, access -> switch (access.getMethod().getName()) {
                    case "getJavaType" -> type;
                    case "in" -> membership(access.getArgument(0), getValue(column));
                    default -> throw unexpected(access.getMethod());
                });
                expressions.put(path, getValue(column));
                return path;
            });
        }

        @SuppressWarnings("unchecked")
        CriteriaQuery<DocDetails> query() {
            return mock(CriteriaQuery.class, call -> {
                if (call.getMethod().getName().equals("orderBy")) return call.getMock();
                throw unexpected(call.getMethod());
            });
        }

        CriteriaBuilder builder() {
            return mock(CriteriaBuilder.class, call -> {
                Object[] args = call.getArguments();
                return switch (call.getMethod().getName()) {
                    case "and" -> predicate(row -> flatten(args).stream().allMatch(p -> matches(p, row)));
                    case "or" -> predicate(row -> flatten(args).stream().anyMatch(p -> matches(p, row)));
                    case "not" -> predicate(row -> !matches(args[0], row));
                    case "equal" -> predicate(row -> Objects.equals(eval(args[0], row), eval(args[1], row)));
                    case "isNull" -> predicate(row -> eval(args[0], row) == null);
                    case "conjunction" -> predicate(row -> true);
                    case "disjunction" -> predicate(row -> false);
                    case "desc" -> mock(Order.class);
                    case "concat" -> expression(row -> Objects.toString(eval(args[0], row), "") + eval(args[1], row));
                    case "like", "notLike" -> {
                        boolean like = call.getMethod().getName().equals("like");
                        Pattern pattern = Pattern.compile(Pattern.quote((String) args[1]).replace("%", "\\E.*\\Q"));
                        yield predicate(row -> {
                            Object value = eval(args[0], row);
                            return value != null && pattern.matcher(value.toString()).matches() == like;
                        });
                    }
                    default -> throw unexpected(call.getMethod());
                };
            });
        }

        private List<Object> flatten(Object[] args) {
            List<Object> values = new ArrayList<>();
            for (Object argument : args) {
                if (argument.getClass().isArray()) {
                    for (int index = 0; index < Array.getLength(argument); index++) values.add(Array.get(argument, index));
                } else values.add(argument);
            }
            return values;
        }

        private Function<DocDetails, Object> getValue(String column) {
            return switch (column) {
                case "id" -> DocDetails::getId;
                case "groupId" -> DocDetails::getGroupId;
                case "tempId" -> DocDetails::getTempId;
                case "authorId" -> DocDetails::getAuthorId;
                case "rootGroupL1" -> DocDetails::getRootGroupL1;
                case "rootGroupL2" -> DocDetails::getRootGroupL2;
                case "passwordProtected" -> doc -> doc.getPasswordProtected().isEmpty() ? null : doc.getPasswordProtected();
                case "virtualPath" -> DocDetails::getVirtualPath;
                case "title" -> DocDetails::getTitle;
                case "dateCreated" -> DocDetails::getDateCreated;
                default -> throw unexpected(column);
            };
        }

        private Predicate membership(Collection<?> values, Function<DocDetails, Object> value) {
            return predicate(row -> values.contains(value.apply(row)));
        }

        private Expression<?> expression(Function<DocDetails, Object> value) {
            Expression<?> expression = mock(Expression.class, call -> {
                if (call.getMethod().getName().equals("in")) return membership(call.getArgument(0), value);
                throw unexpected(call.getMethod());
            });
            expressions.put(expression, value);
            return expression;
        }

        private Predicate predicate(Function<DocDetails, Object> value) {
            Predicate predicate = mock(Predicate.class);
            expressions.put(predicate, value);
            return predicate;
        }

        Object eval(Object term, DocDetails row) {
            return expressions.containsKey(term) ? expressions.get(term).apply(row) : term;
        }

        private boolean matches(Object predicate, DocDetails row) {
            return Boolean.TRUE.equals(eval(predicate, row));
        }
    }

    private static AssertionError unexpected(Object call) {
        return new AssertionError("Unexpected fixture bootstrap or operation: " + call);
    }

    private static MockSettings strict(org.mockito.stubbing.Answer<Object> answer) {
        return withSettings().defaultAnswer(answer);
    }

    private void keep(AutoCloseable mock) {
        isolation.add(mock);
    }

    private void block(Class<?> type) {
        keep(mockStatic(type, call -> { throw unexpected(call.getMethod()); }));
    }

    @AfterEach void close() throws Exception {
        for (int index = isolation.size() - 1; index >= 0; index--) isolation.get(index).close();
    }
}
