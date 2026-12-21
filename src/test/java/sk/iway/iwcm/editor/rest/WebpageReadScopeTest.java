package sk.iway.iwcm.editor.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import jakarta.persistence.Column;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockSettings;
import org.mockito.MockedStatic;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
import sk.iway.iwcm.components.ai.tools.AiToolService;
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
import sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverterWithSave;
import sk.iway.iwcm.system.jpa.CommaSeparatedIntegersConverter;
import sk.iway.iwcm.system.jpa.PageTitleAttributeConverter;
import sk.iway.iwcm.system.jpa.XssAttributeConverter;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;

/** Exercises page list and history controllers with stored page queries and isolated history records. */
class WebpageReadScopeTest extends BaseWebjetTest {
    private static final int RECENT = -910;
    private static final int A = 101;
    private static final int B = 202;
    private static final int OTHER = 303;
    private static final int H_A = 1001;
    private static final int H_B = 2002;
    private static final int H_OTHER = 3003;

    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final Map<Integer, GroupDetails> folders = new TreeMap<>();
    private final Map<Integer, DocDetails> pages = new TreeMap<>();
    private final Map<Integer, DocDetails> history = new TreeMap<>();
    private final Map<Integer, Integer> masters = new TreeMap<>();
    private final List<Integer> historyReads = new ArrayList<>();
    private MockedStatic<DBPool> pool;
    private Identity user;
    private DocHistoryRestController histories;
    private boolean checkPublicGroups;
    private boolean cloud;
    private boolean multiDomain;
    private int selectedDomain;
    private int exportAuditRequests;
    private boolean includeUnrelatedHistory;

    @BeforeEach void setUp() throws Exception {
        // The first WebJET hook blocks default pool and factory entry points.
        pool = mockStatic(DBPool.class, call -> {
            if (call.getMethod().getName().equals("getDBName")) return "f010-dummy";
            throw unexpected(call.getMethod());
        });
        keep(pool);
        keep(mockStatic(JpaTools.class, call -> {
            if (Set.of("in", "notIn", "membership", "removePredicateWithName", "isPredicateForField").contains(call.getMethod().getName()))
                return call.callRealMethod();
            throw unexpected(call.getMethod());
        }));
        keep(mockConstruction(JpaDB.class, (mock, context) -> { throw unexpected("JpaDB"); }));
        keep(mockConstruction(AuditEntityListener.class));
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
            case "getBoolean" -> switch (call.<String>getArgument(0)) {
                case "adminCheckUserGroups" -> checkPublicGroups;
                case "multiDomainEnabled" -> multiDomain;
                default -> false;
            };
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
            case "getDomainName" -> "selected.invalid";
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

        histories = new DocHistoryRestController(mock(DocHistoryRepository.class, call -> { throw unexpected(call.getMethod()); }));
    }

    private void configureStorageDoubles() {
        GroupsDB groups = mock(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getGroup", "findGroup" -> folders.get(call.<Integer>getArgument(0));
            case "getParentGroups", "getNavbarNoHref" -> call.callRealMethod();
            case "getParents" -> parents(call.getArgument(0));
            case "getGroupsAll" -> List.copyOf(folders.values());
            case "getGroupsTree" -> subtree(call.getArgument(0));
            default -> throw unexpected(call.getMethod());
        });
        keep(mockStatic(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> groups;
            case "isGroupEditable", "isGroupViewable", "getGroupsList" -> call.callRealMethod();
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
        folder.setNavbar("Folder " + id);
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

    private MockHttpServletRequest request(Map<String, String> params) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("GET");
        params.forEach(request::setParameter);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        return request;
    }

    private Page<DocHistoryDto> historyRequest(Map<String, String> params) throws Exception {
        histories.setRequest(request(params));
        return histories.getAll(PageRequest.of(0, 1));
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

    private void assertVersion(Page<DocHistoryDto> result, int expectedDoc, int expectedHistory) {
        assertEquals(1, result.getTotalElements());
        DocHistoryDto doc = result.getContent().get(0);
        assertEquals(expectedDoc, doc.getDocId());
        assertEquals((long) expectedHistory, doc.getId());
        assertEquals("version " + expectedHistory, doc.getTitle());
        assertEquals("version author " + expectedHistory, doc.getAuthorName());
    }

    @Nested
    class PageQueries {
        private static TemporaryJpaTables tables;
        private EntityManager manager;
        private WebpagesRestController webpages;

        @BeforeAll
        static void openTables() throws Exception {
            tables = TemporaryJpaTables.open(List.of("documents", "multigroup_mapping"), DocDetails.class,
                PageTitleAttributeConverter.class, XssAttributeConverter.class, AllowHtmlAttributeConverter.class,
                AllowSafeHtmlAttributeConverterWithSave.class, CommaSeparatedIntegersConverter.class);
        }

        @AfterAll
        static void closeTables() throws Exception {
            if (tables != null) tables.close();
        }

        @BeforeEach
        void insertPages() throws Exception {
            tables.jdbc().update("DELETE FROM multigroup_mapping");
            tables.jdbc().update("DELETE FROM documents");
            for (DocDetails doc : pages.values()) {
                tables.jdbc().update("""
                    INSERT INTO documents (doc_id, group_id, title, data, data_asc, navbar, author_id, temp_id,
                        root_group_l1, virtual_path, password_protected, date_created)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, doc.getDocId(), doc.getGroupId(), doc.getTitle(), doc.getData(), doc.getData(),
                    doc.getTitle(), doc.getAuthorId(), doc.getTempId(), doc.getRootGroupL1(), doc.getVirtualPath(),
                    doc.getPasswordProtected(), new java.sql.Timestamp(1700000000000L - doc.getDocId() * 1000L));
            }
            pool.when(() -> DBPool.getConnection("iwcm")).thenAnswer(call -> tables.jdbc().getDataSource().getConnection());
            manager = tables.createEntityManager();
            var repo = new JpaRepositoryFactory(manager).getRepository(DocDetailsRepository.class);
            webpages = new WebpagesRestController(repo, mock(EditorFacade.class), null, null, null);
            keep(mockConstruction(DocEditorFields.class));
        }

        @AfterEach
        void closeManager() {
            if (manager != null) manager.close();
        }

        private Page<DocDetails> pageRequest(boolean search, Map<String, String> params, int number) {
            manager.clear();
            var request = request(params);
            webpages.setRequest(request);
            var pageable = PageRequest.of(number, 1, Sort.by("id"));
            return search ? webpages.findByColumns(DatatableRestControllerV2.getParamsMap(request), pageable, new DocDetails())
                : webpages.getAll(pageable);
        }

        private void assertPage(Page<DocDetails> result, int total, Integer expectedId, boolean body) {
            assertEquals(total, result.getTotalElements());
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
        }

        /** Folder 5 is visible through editable branch 10. Only an explicit grant can include page B from sibling 20. */
        @ParameterizedTest
        @ValueSource(booleans = {false, true})
        void recursiveListFromVisibleParentRespectsPageScope(boolean tool) {
            try (var dispatch = mockStatic(AiToolService.class)) {
                dispatch.when(() -> AiToolService.isToolRequest(any(), eq(WebpagesRestController.class))).thenReturn(tool);
                var recursive = Map.of("groupId", "5", "recursive", "true");
                var direct = Map.of("groupId", "5", "recursive", "false");
                assertPage(pageRequest(false, direct, 0), 0, null, false);
                assertPage(pageRequest(false, recursive, 0), 1, A, false);
                assertPage(pageRequest(false, recursive, 1), 1, null, false);

                user.setEditablePages(Integer.toString(B));
                assertPage(pageRequest(false, direct, 0), 0, null, false);
                assertPage(pageRequest(false, recursive, 0), 2, A, false);
                assertPage(pageRequest(false, recursive, 1), 2, B, false);
                assertPage(pageRequest(false, recursive, 2), 2, null, false);

                // Only B keeps the parent visible. Editable folder 30 is outside the selected tree.
                user.setEditableGroups("30");
                assertPage(pageRequest(false, recursive, 0), 1, B, false);
                assertPage(pageRequest(false, Map.of("groupId", "20"), 0), 1, B, false);
            }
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
                    tables.jdbc().update("UPDATE documents SET author_id = ? WHERE doc_id = ?", user.getUserId(), B);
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
            assertEquals(2, exportAuditRequests);
        }

        @Test void recentSearchKeepsAuthorAndDomainFilters() throws Exception {
            cloud = true;
            selectedDomain = 10;
            tables.jdbc().update("UPDATE documents SET author_id = ? WHERE doc_id = ?", user.getUserId(), B);
            tables.jdbc().update("UPDATE documents SET author_id = ?, group_id = 11, root_group_l1 = 20 WHERE doc_id = ?", user.getUserId(), OTHER);
            var params = Map.of("groupId", Integer.toString(RECENT), "export", "true");
            assertPage(pageRequest(true, params, 0), 1, A, false);
        }

        @Test void toolListsIntersectFolderTemplateAndUserGroupBeforePagination() {
            user.setEditableGroups("");
            var filtered = Map.of("groupId", "20", "tempId", "7");
            assertPage(pageRequest(false, filtered, 0), 2, A, false);
            try (var dispatch = mockStatic(AiToolService.class)) {
                dispatch.when(() -> AiToolService.isToolRequest(any(), eq(WebpagesRestController.class))).thenReturn(true);
                assertPage(pageRequest(false, filtered, 0), 1, B, false);
                assertPage(pageRequest(false, Map.of("groupId", "10", "recursive", "true", "userGroupId", "77"), 0), 1, A, false);
                assertPage(pageRequest(false, Map.of("groupId", "11", "userGroupId", "77", "tempId", "8"), 0), 0, null, false);
                assertPage(pageRequest(false, Map.of("tempId", "7"), 1), 2, B, false);
            }
        }

        /** A foreign page sorts first in both search and audit order. Each tool must page over the remaining folders. */
        @Test void toolSearchAndListsScopeRowsAndTotalsBeforePagination() throws Exception {
            multiDomain = true;
            user.setEditableGroups("");
            folders.get(11).setDomainName("foreign.invalid");
            folders.get(20).setDomainName("selected.invalid");
            folders.get(30).setDomainName("");
            tables.jdbc().update("UPDATE documents SET date_created = '2020-01-01' WHERE doc_id = ?", B);

            var params = Map.of("searchTitle", "dummy title");
            assertPage(pageRequest(true, params, 0), 3, A, false);
            try (var dispatch = mockStatic(AiToolService.class)) {
                dispatch.when(() -> AiToolService.isToolRequest(any(), eq(WebpagesRestController.class))).thenReturn(true);
                assertPage(pageRequest(true, params, 0), 2, B, false);
                assertPage(pageRequest(true, params, 1), 2, OTHER, false);
                assertPage(pageRequest(true, params, 2), 2, null, false);

                assertPage(pageRequest(false, Map.of("groupId", "20", "tempId", "7"), 0), 1, B, false);
                var audit = Map.of("groupId", "20", "auditVersion", "true");
                assertPage(pageRequest(false, audit, 0), 2, OTHER, false);
                assertPage(pageRequest(false, audit, 1), 2, B, false);
            }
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
            tables.jdbc().update("INSERT INTO multigroup_mapping (doc_id, master_id) VALUES (?, ?)", A, B);
            folders.get(20).setDomainName("shared-dummy.invalid");
            assertPage(pageRequest(true, Map.of("groupId", "20"), 0), 1, B, false);
            tables.jdbc().update("DELETE FROM multigroup_mapping WHERE doc_id = ?", A);
            assertPage(pageRequest(true, Map.of("groupId", "20"), 0), 0, null, false);
        }

        @Test void publicPageAndInheritedFolderRestrictionsAreAppliedInTheQuery() throws Exception {
            checkPublicGroups = true;
            user.setEditableGroups("");
            user.setUserGroupsIds("77");
            tables.jdbc().update("UPDATE documents SET password_protected = ? WHERE doc_id = ?", "77 ", B);
            folders.get(30).setPasswordProtected("99");
            assertPage(pageRequest(true, Map.of("export", "true"), 0), 1, A, true);
            tables.jdbc().update("UPDATE documents SET password_protected = ? WHERE doc_id = ?", "88", B);
            assertPage(pageRequest(true, Map.of(), 1), 2, B, false);
            tables.jdbc().update("UPDATE documents SET password_protected = ? WHERE doc_id = ?", "77", OTHER);
            assertPage(pageRequest(true, Map.of(), 2), 3, OTHER, false);
            tables.jdbc().update("UPDATE documents SET password_protected = ? WHERE doc_id = ?", null, OTHER);
            assertPage(pageRequest(false, Map.of("tempId", "8", "groupId", "11"), 0), 0, null, false);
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
