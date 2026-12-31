package sk.iway.iwcm.stat.rest;

import static java.util.stream.Collectors.toMap;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.components.seo.jpa.BotsDTO;
import sk.iway.iwcm.components.seo.rest.BotsRestController;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.stat.StatNewDB;
import sk.iway.iwcm.stat.jpa.TopDTO;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Compares report tables and charts against the same recorded visits. */
class ReportingChartScopeTest extends BaseWebjetTest {
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void tablesAndChartsCountVisitsInTheUsersReportingScope(boolean seeAllGroups) throws Exception {
        long from = Timestamp.valueOf("2026-03-03 00:00:00").getTime();
        long to = Timestamp.valueOf("2026-03-03 23:59:59").getTime();
        String views = "stat_views" + StatNewDB.getTableSuffix(from, to)[0];
        try (Connection connection = DBPool.getConnection()) {
            assumeTrue(Set.of("MariaDB", "MySQL").contains(connection.getMetaData().getDatabaseProductName()));
            var source = new SingleConnectionDataSource(connection, true);
            var jdbc = new JdbcTemplate(source);
            try (var pool = mockStatic(DBPool.class); var groups = mockStatic(GroupsDB.class); var docs = mockStatic(DocDB.class)) {
                jdbc.execute("CREATE TEMPORARY TABLE " + views + " (doc_id INT, group_id INT, browser_id INT, session_id INT, view_time DATETIME, browser_ua_id INT)");
                jdbc.execute("CREATE TEMPORARY TABLE seo_bots (seo_bots_id INT, name VARCHAR(50))");
                jdbc.update("INSERT INTO seo_bots VALUES (1, 'Crawler'), (2, 'Other crawler')");
                jdbc.update("INSERT INTO " + views + " VALUES (101, 20, 1, 1, '2026-03-03 08:00', 11), "
                    + "(101, 10, 1, 2, '2026-03-03 12:00', 22), (202, 20, 2, 3, '2026-03-03 13:00', 22)");
                pool.when(DBPool::getConnection).thenAnswer(call -> source.getConnection());
                pool.when(DBPool::getConnectionReadUncommited).thenAnswer(call -> source.getConnection());
                pool.when(() -> DBPool.getConnection("iwcm")).thenAnswer(call -> source.getConnection());

                var folder = new GroupDetails();
                folder.setGroupId(10);
                var groupsDB = mock(GroupsDB.class);
                groups.when(GroupsDB::getInstance).thenReturn(groupsDB);
                groups.when(() -> GroupsDB.getGroupsList("10")).thenReturn(List.of(folder));
                when(groupsDB.getGroup(10)).thenReturn(folder);
                when(groupsDB.getGroupsTree(10, true, true)).thenReturn(List.of(folder));
                when(groupsDB.expandGroupIdsToChilds(any(int[].class))).thenReturn(new int[0]);
                var docDB = mock(DocDB.class);
                docs.when(DocDB::getInstance).thenReturn(docDB);
                when(docDB.getBasicDocDetails(101, true)).thenReturn(page("Moved page", 10));
                when(docDB.getBasicDocDetails(202, true)).thenReturn(page("Other page", 20));

                var user = mock(Identity.class);
                when(user.isAdmin()).thenReturn(true);
                when(user.getEditableGroups(true)).thenReturn("10");
                when(user.isEnabledItem("cmp_stat_seeallgroups")).thenReturn(seeAllGroups);
                var top = spy(new TopRestController());
                var bots = spy(new BotsRestController());
                doReturn(user).when(top).getUser();
                doReturn(user).when(bots).getUser();

                String range = from + "-" + to;
                var params = Map.of("searchRootDir", "-1", "searchDayDate", range);
                var pages = top.searchItem(params, null, null).getContent().stream().collect(toMap(TopDTO::getTitle, TopDTO::getVisits));
                assertEquals(seeAllGroups ? Map.of("Moved page", 2, "Other page", 1) : Map.of("Moved page", 1), pages);
                var lines = top.getLineChartData(range, -1, false);
                assertEquals(pages.keySet(), lines.keySet());
                pages.forEach((name, visits) -> assertEquals(visits, lines.get(name).get(0).getVisits()));

                // The only non-bot visit was recorded in group 20, before the page moved to group 10.
                try (var caches = mockStatic(Cache.class)) {
                    var cache = mock(Cache.class);
                    caches.when(Cache::getInstance).thenReturn(cache);
                    when(cache.getObject("statistika-getWhiteListedUAQuery")).thenReturn(" AND browser_ua_id IN (11)");
                    var filtered = top.getLineChartData(range, -1, true);
                    assertEquals(seeAllGroups ? Set.of("Moved page") : Set.of(), filtered.keySet());
                    if (seeAllGroups) assertEquals(1, filtered.get("Moved page").get(0).getVisits());
                }

                var crawlers = bots.searchItem(params, null, null).getContent().stream().collect(toMap(BotsDTO::getName, BotsDTO::getVisits));
                assertEquals(seeAllGroups ? Map.of("Crawler", 2, "Other crawler", 1) : Map.of("Crawler", 1), crawlers);
                assertEquals(crawlers, bots.getPieChartData(range, -1).stream().collect(toMap(BotsDTO::getName, BotsDTO::getVisits)));
                var botLines = bots.getLineChartData(range, -1);
                assertEquals(crawlers.keySet(), botLines.keySet());
                crawlers.forEach((name, visits) -> assertEquals(visits, botLines.get(name).get(0).getVisits()));
            } finally {
                jdbc.execute("DROP TEMPORARY TABLE IF EXISTS seo_bots, " + views);
            }
        }
    }

    private DocDetails page(String title, int groupId) {
        var page = new DocDetails();
        page.setTitle(title);
        page.setGroupId(groupId);
        return page;
    }
}
