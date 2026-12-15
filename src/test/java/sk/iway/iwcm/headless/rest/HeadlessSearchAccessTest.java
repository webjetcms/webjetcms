package sk.iway.iwcm.headless.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.SearchAction;
import sk.iway.iwcm.doc.SearchActionInput;
import sk.iway.iwcm.doc.SearchActionOutput;
import sk.iway.iwcm.doc.SearchDetails;
import sk.iway.iwcm.headless.service.HeadlessSearchService;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;

/** Verifies that headless and classic database search filter the same SQL page for each visitor. */
class HeadlessSearchAccessTest extends BaseWebjetTest {
    private Connection connection;
    private boolean temporaryTableCreated;
    private final MockHttpSession session = new MockHttpSession();
    private final GroupsDB folders = mock(GroupsDB.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new HeadlessActionsRestController(new HeadlessSearchService())).build();

    @BeforeEach
    void createSearchDocuments() throws Exception {
        connection = DBPool.getConnection();
        assumeTrue(connection.getMetaData().getDatabaseProductName().matches("MariaDB|MySQL"));
        // MyISAM supports full-text indexes on temporary tables. Only this connection sees the fixture.
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TEMPORARY TABLE documents ENGINE=MyISAM AS SELECT * FROM documents WHERE 1=0");
            temporaryTableCreated = true;
            statement.execute("CREATE FULLTEXT INDEX test_search ON documents (title, data_asc)");
        }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO documents (doc_id, group_id, password_protected, sort_priority, title, data, data_asc, navbar,"
                + " file_name, virtual_path, available, searchable) VALUES (?, ?, ?, 1, ?, ?, ?, 'test', '/test', ?, 1, 1)")) {
            for (int id = 1; id <= 4; id++) {
                insert.setInt(1, id);
                insert.setInt(2, id == 3 ? 1 : 2);
                // Page 1 overrides the folder with group 20. Pages 2 and 4 inherit group 10.
                insert.setString(3, id == 1 ? "20" : null);
                insert.setString(4, "Document " + id);
                insert.setString(5, "matchingword snippet " + id);
                insert.setString(6, "matchingword snippet " + id);
                insert.setString(7, "/document-" + id);
                insert.executeUpdate();
            }
        }
        folder(1, "");
        folder(2, "10");
        when(folders.getGroupNamePath(1)).thenReturn("/test");
    }

    @AfterEach
    void releaseFixture() throws Exception {
        if (connection == null) return;
        try (Connection fixture = connection) {
            if (temporaryTableCreated) {
                try (Statement statement = fixture.createStatement()) {
                    statement.execute("DROP TEMPORARY TABLE documents");
                }
            }
        }
    }

    @Test
    void anonymousVisitorOnlySeesThePublicPageAndRetainsTheSqlTotal() throws Exception {
        assertSearchPages(null, "", List.of(2, 3, 4), List.of(3));
    }

    @Test
    void invalidScopeReturnsEmptyItemsAndZeroTotals() throws Exception {
        try (MockedStatic<Constants> config = mockStatic(Constants.class)) {
            config.when(() -> Constants.getString("restAllowedIpAddresses-HeadlessActionsRestController")).thenReturn("127.0.0.1");
            String json = mvc.perform(get("/rest/v1/headless/actions/search")
                    .param("q", "matchingword").param("scope", "invalid"))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            JsonNode result = new ObjectMapper().readTree(json);
            assertTrue(result.get("items").isArray());
            assertEquals(0, result.get("items").size());
            assertEquals(0, result.get("totalElements").asInt());
            assertEquals(0, result.get("totalPages").asInt());
        }
    }

    @Test
    void explicitlyScopedInternalFolderIsHiddenFromBothSearches() throws Exception {
        folders.getGroup(1).setInternal(true);
        assertSearchPages(null, "", List.of(2, 3, 4), List.of());
    }

    @Test
    void memberSeesInheritedPagesAcrossPageBoundariesAndRespectsPageOverride() throws Exception {
        assertSearchPages("10", "", List.of(2, 3, 4), List.of(2, 3, 4));
    }

    @Test
    void explicitPagePermissionOverridesFolderAndEmptyFolderUsesSiteDefault() throws Exception {
        assertSearchPages("20", "30", List.of(1, 2, 3, 4), List.of(1));
    }

    @Test
    void anonymousVisitorGetsZeroMatchesWhenTheSiteDefaultProtectsTheRemainingPage() throws Exception {
        assertSearchPages(null, "30", List.of(2, 3, 4), List.of());
    }

    @Test
    void protectedSiteUsesTheFolderLoginPageEvenWithLegacyDocumentValues() throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("UPDATE documents SET logon_page_doc_id = 3 WHERE doc_id IN (3, 4)");
        }
        when(folders.getRecursiveLogonPageDocId(2)).thenReturn(4);
        assertSearchPages(null, "30", List.of(2, 3, 4), List.of(4));
    }

    private void assertSearchPages(String membership, String siteDefault, List<Integer> sqlIds, List<Integer> visibleIds) throws Exception {
        if (membership != null) {
            Identity visitor = new Identity();
            visitor.setUserGroupsIds(membership);
            session.setAttribute(Constants.USER_KEY, visitor);
        }
        SingleConnectionDataSource dataSource = new SingleConnectionDataSource(connection, true);
        UserGroupDetails permissionGroup = new UserGroupDetails();
        permissionGroup.setUserGroupType(UserGroupDetails.TYPE_PERMS);
        UserGroupsDB memberships = mock(UserGroupsDB.class);
        when(memberships.getUserGroup(anyInt())).thenReturn(permissionGroup);
        try (MockedStatic<DBPool> pool = mockStatic(DBPool.class);
             MockedStatic<GroupsDB> groupDb = mockStatic(GroupsDB.class);
             MockedStatic<UserGroupsDB> userGroups = mockStatic(UserGroupsDB.class);
             MockedStatic<DocDB> docs = mockStatic(DocDB.class);
             MockedStatic<Constants> config = mockStatic(Constants.class)) {
            pool.when(DBPool::getConnectionReadUncommited).thenReturn(dataSource.getConnection());
            groupDb.when(GroupsDB::getInstance).thenReturn(folders);
            userGroups.when(UserGroupsDB::getInstance).thenReturn(memberships);
            docs.when(DocDB::getDocumentFields).thenCallRealMethod();
            docs.when(() -> DocDB.getDocumentFields(true)).thenCallRealMethod();
            docs.when(() -> DocDB.isPageVisibleToUser(nullable(DocDetails.class), nullable(Identity.class))).thenCallRealMethod();
            docs.when(() -> DocDB.getLogonPageDocId(any(DocDetails.class), same(folders))).thenCallRealMethod();
            docs.when(() -> DocDB.canAccessPageGroups(any(DocDetails.class), any(GroupDetails.class), nullable(Identity.class))).thenCallRealMethod();
            docs.when(() -> DocDB.canAccess(nullable(String.class), nullable(Identity.class))).thenCallRealMethod();
            docs.when(() -> DocDB.getDocDetails(any(), any(), eq(false), eq(true))).thenCallRealMethod();
            config.when(() -> Constants.getString("restAllowedIpAddresses-HeadlessActionsRestController")).thenReturn("127.0.0.1");
            config.when(() -> Constants.getString("passwordProtectedAutoId")).thenReturn(siteDefault);
            config.when(() -> Constants.getInt("searchSnippetAppend")).thenReturn(100);

            for (int size : List.of(1, 2, 4)) assertPagesOfSize(size, sqlIds, visibleIds, docs);
        }
    }

    private void assertPagesOfSize(int size, List<Integer> sqlIds, List<Integer> visibleIds, MockedStatic<DocDB> docs) throws Exception {
        int totalPages = (sqlIds.size() + size - 1) / size;
        for (int page = 0; page <= totalPages; page++) {
            docs.clearInvocations();
            int offset = page * size;
            List<Integer> expectedPage = sqlIds.stream().skip(offset).limit(size).filter(visibleIds::contains).toList();
            SearchActionInput input = new SearchActionInput();
            input.setUser((Identity) session.getAttribute(Constants.USER_KEY));
            input.setParameter("words", "matchingword");
            input.setParameter("groupId", "1");
            input.setParameter("index", String.valueOf(offset));
            input.setParameter("perpage", String.valueOf(size));
            input.setParameter("orderType2", "doc_id");
            SearchActionOutput classic = SearchAction.search(input);
            assertEquals(expectedPage, classic.getResults().stream().map(SearchDetails::getDocId).toList());
            assertEquals(sqlIds.size(), classic.getTotalResults());
            if (page + 1 < totalPages) assertNotNull(classic.getNextHref());
            MockHttpServletRequest jsp = new MockHttpServletRequest();
            classic.applyToRequest(jsp);
            assertEquals(classic.getResults(), jsp.getAttribute("aList"));
            if (totalPages > 1 && page < totalPages) {
                assertEquals(totalPages, ((List<?>) jsp.getAttribute("pages")).size());
            } else {
                assertNull(jsp.getAttribute("pages"));
            }

            String json = mvc.perform(get("/rest/v1/headless/actions/search").param("scope", "1")
                    .param("q", "matchingword").param("size", String.valueOf(size))
                    .param("page", String.valueOf(page)).session(session))
                    .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                    .andReturn().getResponse().getContentAsString();
            JsonNode result = new ObjectMapper().readTree(json);
            assertEquals(sqlIds.size(), result.get("totalElements").asInt());
            assertEquals(totalPages, result.get("totalPages").asInt());

            JsonNode items = result.get("items");
            assertEquals(expectedPage.size(), items.size());
            for (int i = 0; i < items.size(); i++) {
                int id = expectedPage.get(i);
                assertEquals(id, items.get(i).get("docId").asInt());
                assertEquals("/document-" + id, items.get(i).get("virtualPath").asText());
                assertTrue(items.get(i).get("snippet").asText().contains("snippet " + id));
            }
            // Both searches together check at most two SQL pages, even if every match is denied.
            docs.verify(() -> DocDB.canAccess(nullable(String.class), nullable(Identity.class)), atMost(2 * size));
        }
    }

    private void folder(int id, String groups) {
        GroupDetails folder = new GroupDetails();
        folder.setGroupId(id);
        folder.setPasswordProtected(groups);
        when(folders.getGroup(id)).thenReturn(folder);
    }
}
