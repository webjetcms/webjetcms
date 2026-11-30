package sk.iway.iwcm.branch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.components.news.FieldEnum;
import sk.iway.iwcm.components.news.NewsQuery;
import sk.iway.iwcm.components.news.criteria.DatabaseCriteria;
import sk.iway.iwcm.database.ComplexQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.ShowDoc;
import sk.iway.iwcm.stat.StatNewDB;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UsersDB;

/**
 * Opt-in isolation proof on the explicitly authorized local working database.
 * The only content inserts are uncommitted technical rows, always rolled back.
 */
@EnabledIfEnvironmentVariable(named = "WEBJET_P01_CORE", matches = "true")
class BranchCoreReadPocTest extends BaseWebjetTest
{
    /** Dirty readers can see an unavailable technical row until the reservation removes it. */
    @Test
    void coreReadersExposeOnlyTechnicalValues() throws Exception
    {
        DBPool.getInstance();
        boolean original = Constants.getBoolean("branchesEnabled");
        boolean originalExternalDirectories = Constants.getBoolean("enableStaticFilesExternalDir");
        Constants.setBoolean("enableStaticFilesExternalDir", true);
        Constants.setBoolean("branchesEnabled", true);
        EntityManager manager = null;
        try (Connection writer = DBPool.getConnection())
        {
            assertNotNull(writer);
            String catalog = writer.getCatalog();
            assertTrue("webjetcms_autotest_web".equals(catalog) || "webjet_p01".equals(catalog),
                "Only the authorized working profile or disposable P01 database may be used");
            String url = writer.getMetaData().getURL();
            assertTrue(url.startsWith("jdbc:mariadb://host.docker.internal/")
                || url.startsWith("jdbc:mariadb://127.0.0.1:33316/"));
            // Refuse before INSERT: MyISAM rows would be visible and survive rollback.
            requireInnoDb(writer, "documents");
            requireInnoDb(writer, "groups");
            writer.setAutoCommit(false);
            try
            {
                int docId = BranchStore.insertTechnicalRow(writer, BranchType.DOCUMENT, null);
                int groupId = BranchStore.insertTechnicalRow(writer, BranchType.GROUP, null);

                try (Connection reader = DBPool.getConnection())
                {
                    assertHidden(reader, "documents", "doc_id", docId);
                    assertHidden(reader, "groups", "group_id", groupId);
                    try (PreparedStatement statement = StatNewDB.prepareStatement(reader,
                            "SELECT title,navbar,data,data_asc,virtual_path,available,searchable,show_in_menu,cacheable FROM documents WHERE doc_id=?"))
                    {
                        assertEquals(Connection.TRANSACTION_READ_UNCOMMITTED, reader.getTransactionIsolation());
                        statement.setInt(1, docId);
                        try (ResultSet row = statement.executeQuery()) {
                            assertTrue(row.next());
                            for (String column : List.of("title", "navbar", "data", "data_asc"))
                                assertEquals("", row.getString(column), column);
                            assertTrue(java.util.Objects.toString(row.getString("virtual_path"), "").isEmpty());
                            for (String column : List.of("available", "searchable", "show_in_menu", "cacheable"))
                                assertEquals(0, row.getObject(column, Integer.class), column);
                        }
                    }
                    try (PreparedStatement statement = reader.prepareStatement("SELECT group_name,internal FROM groups WHERE group_id=?")) {
                        statement.setInt(1, groupId);
                        try (ResultSet row = statement.executeQuery()) {
                            assertTrue(row.next());
                            assertEquals("", row.getString("group_name"));
                            assertTrue(row.getBoolean("internal"));
                        }
                    }
                    // Exercise an existing statistics table through its streaming helper.
                    try (PreparedStatement statement = StatNewDB.prepareStatement(reader, "SELECT doc_id FROM stat_views LIMIT 1");
                        ResultSet result = statement.executeQuery())
                    {
                        result.next();
                    }
                }

                ComplexQuery streaming = new ComplexQuery().setSql("SELECT doc_id FROM documents WHERE doc_id=?").setParams(docId);
                streaming.setStreamingResultSet(true);
                assertEquals(List.of(docId), streaming.list(rs -> rs.getInt("doc_id")));
                // Public News uses the availability criterion even when its query requests dirty reads.
                assertEquals(0, new NewsQuery().addCriteria(DatabaseCriteria.equal(FieldEnum.DOC_ID, docId))
                    .addCriteria(DatabaseCriteria.equal(FieldEnum.AVAILABLE, true)).getNewsCount());
                var page = DocDB.getInstance().getDoc(docId, -1, false);
                assertNotNull(page);
                assertFalse(page.isAvailable());
                assertFalse(page.isShowInMenu());
                assertFalse(page.isSearchable());
                assertFalse(page.isCacheable());
                assertTrue(GroupsDB.getInstance(true).getGroupsAvailableInMenu(0).stream()
                    .noneMatch(group -> group.getGroupId() == groupId));
                var request = new MockHttpServletRequest("GET", "/showdoc.do");
                request.getSession().setAttribute("license_checked", "true");
                request.setParameter("docid", String.valueOf(docId));
                var response = new MockHttpServletResponse();
                new ShowDoc().service(request, response);
                assertEquals("/404.jsp", response.getForwardedUrl());
                assertNotNull(UsersDB.getUser(1));

                DBPool.jpaInitialize();
                manager = DBPool.getEntityManagerFactory("iwcm").createEntityManager();
                String isolation = String.valueOf(manager.createNativeQuery("SELECT @@session.tx_isolation").getSingleResult());
                assertTrue(java.util.Set.of("READ-COMMITTED", "REPEATABLE-READ", "SERIALIZABLE")
                    .contains(isolation.toUpperCase(java.util.Locale.ROOT).replace('_', '-')),
                    "The direct JPA datasource must provide at least READ_COMMITTED");
                DocDetailsRepository pages = new JpaRepositoryFactory(manager).getRepository(DocDetailsRepository.class);
                assertTrue(pages.findById((long) docId).isEmpty());
                assertEquals(0L, ((Number) manager.createNativeQuery("SELECT COUNT(*) FROM `groups` WHERE group_id=?1")
                    .setParameter(1, groupId).getSingleResult()).longValue());
            }
            finally
            {
                writer.rollback();
            }
        }
        finally
        {
            if (manager != null) manager.close();
            DBPool.jpaDestroy();
            Constants.setBoolean("branchesEnabled", original);
            Constants.setBoolean("enableStaticFilesExternalDir", originalExternalDirectories);
        }
    }

    private void requireInnoDb(Connection connection, String table) throws Exception
    {
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT engine FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name=?"))
        {
            statement.setString(1, table);
            try (ResultSet result = statement.executeQuery())
            {
                assertTrue(result.next());
                assertEquals("InnoDB", result.getString(1), "P01 refuses nontransactional " + table + " before writing");
            }
        }
    }

    private void assertHidden(Connection connection, String table, String key, int id) throws Exception
    {
        try (PreparedStatement statement = connection.prepareStatement("SELECT " + key + " FROM `" + table + "` WHERE " + key + "=?"))
        {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) { assertFalse(result.next()); }
        }
    }
}
