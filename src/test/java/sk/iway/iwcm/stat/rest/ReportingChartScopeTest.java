package sk.iway.iwcm.stat.rest;

import static java.util.stream.Collectors.toMap;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.components.seo.jpa.BotsDTO;
import sk.iway.iwcm.components.seo.rest.BotsDetailsRestController;
import sk.iway.iwcm.components.seo.rest.BotsRestController;
import sk.iway.iwcm.components.seo.rest.SeoService;
import sk.iway.iwcm.components.seo.rest.StatKeywordsRestController;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocDetailsRepository;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.stat.FilterHeaderDto;
import sk.iway.iwcm.stat.StatNewDB;
import sk.iway.iwcm.stat.StatTableDB;
import sk.iway.iwcm.stat.jpa.SearchEnginesDTO;
import sk.iway.iwcm.stat.jpa.TopDTO;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Compares report tables and charts against the same recorded visits. */
class ReportingChartScopeTest extends BaseWebjetTest {
    @ParameterizedTest
    @CsvSource({"20, 20", "30, 10"})
    void detailReportsAndSearchSelectorsUseThePermittedFolder(int requested, int permitted) {
        var user = mock(Identity.class);
        when(user.isAdmin()).thenReturn(true);
        when(user.getEditableGroups(true)).thenReturn("10,20");
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute(Constants.USER_KEY, user);
        request.setParameter("searchRootDir", Integer.toString(requested));
        request.setParameter("searchUrl", "keyword");

        try (var groups = mockStatic(GroupsDB.class); var seo = mockStatic(SeoService.class);
                var stats = mockStatic(StatTableDB.class)) {
            var groupsDB = mock(GroupsDB.class);
            groups.when(GroupsDB::getInstance).thenReturn(groupsDB);
            for (int id : List.of(10, 20, 30)) {
                var folder = new GroupDetails();
                folder.setGroupId(id);
                when(groupsDB.getGroup(id)).thenReturn(folder);
            }
            // Folder 20 is a valid second assignment. Folder 30 must fall back to the first one.
            var assigned = List.of(groupsDB.getGroup(10), groupsDB.getGroup(20));
            groups.when(() -> GroupsDB.getGroupsList("10,20")).thenReturn(assigned);
            groups.when(() -> GroupsDB.isGroupEditable(user, 20)).thenReturn(true);
            when(groupsDB.expandGroupIdsToChilds(any(int[].class))).thenReturn(new int[0]);

            var bots = spy(new BotsDetailsRestController());
            doReturn(request).when(bots).getRequest();
            bots.getLineChartData(1, "", requested);
            seo.verify(() -> SeoService.getBotsDetailsLineChartData(any(), any(), eq(1), eq(permitted)));

            var pages = mock(DocDetailsRepository.class);
            var keywords = spy(new StatKeywordsRestController(pages));
            doReturn(request).when(keywords).getRequest();
            keywords.getWebPageSelectValues(requested);
            keywords.getSearchEnginesSelectValues("", requested, -1);
            var engines = spy(new SearchEnginesRestController(pages));
            doReturn(request).when(engines).getRequest();
            engines.getWebPageSelectValues(requested);
            engines.getSearchEnginesSelectValues("", requested, -1);
            seo.verify(() -> SeoService.getWebPageSelectValues(permitted, pages), times(2));
            seo.verify(() -> SeoService.getSearchEnginesSelectValues("", permitted, -1), times(2));
            engines.getPieChartData("", requested);
            String expectedQuery = FilterHeaderDto.groupIdToQuery(permitted);
            stats.verify(() -> StatTableDB.getSearchEnginesCount(anyInt(), any(), any(), eq(expectedQuery)));

            var details = spy(new SearchEnginesDetailsRestController());
            doReturn(request).when(details).getRequest();
            details.searchItem(Map.of(), null, null);
            stats.verify(() -> StatTableDB.getQueries(any(), any(), eq("keyword"), eq(permitted)));
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void tablesAndChartsCountVisitsInTheUsersReportingScope(boolean seeAllGroups) throws Exception {
        long from = Timestamp.valueOf("2026-03-03 00:00:00").getTime();
        long to = Timestamp.valueOf("2026-03-03 23:59:59").getTime();
        String views = "stat_views" + StatNewDB.getTableSuffix(from, to)[0];
        String searches = "stat_searchengine_2026_3";
        try (Connection connection = DBPool.getConnection()) {
            assumeTrue(Set.of("MariaDB", "MySQL").contains(connection.getMetaData().getDatabaseProductName()));
            var source = new SingleConnectionDataSource(connection, true);
            var jdbc = new JdbcTemplate(source);
            try (var pool = mockStatic(DBPool.class); var groups = mockStatic(GroupsDB.class); var docs = mockStatic(DocDB.class)) {
                jdbc.execute("CREATE TEMPORARY TABLE " + views + " (doc_id INT, group_id INT, browser_id INT, session_id INT, view_time DATETIME)");
                jdbc.execute("CREATE TEMPORARY TABLE " + searches + " (doc_id INT, group_id INT, query VARCHAR(50), server VARCHAR(50), search_date DATETIME)");
                jdbc.execute("CREATE TEMPORARY TABLE seo_bots (seo_bots_id INT, name VARCHAR(50))");
                jdbc.update("INSERT INTO seo_bots VALUES (1, 'Crawler'), (2, 'Other crawler')");
                jdbc.update("INSERT INTO " + views + " VALUES (101, 20, 1, 1, '2026-03-03 08:00'), "
                    + "(101, 10, 1, 2, '2026-03-03 12:00'), (202, 20, 2, 3, '2026-03-03 13:00')");
                String engine = "Visitor's site";
                jdbc.update("INSERT INTO " + searches + " VALUES (101, 10, 'keyword', ?, '2026-03-03 08:00'), "
                    + "(101, 20, 'keyword', ?, '2026-03-03 08:00'), (101, 10, 'other engine', 'Other', '2026-03-03 08:00'), "
                    + "(202, 10, 'other page', ?, '2026-03-03 08:00')", engine, engine, engine);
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

                var crawlers = bots.searchItem(params, null, null).getContent().stream().collect(toMap(BotsDTO::getName, BotsDTO::getVisits));
                assertEquals(seeAllGroups ? Map.of("Crawler", 2, "Other crawler", 1) : Map.of("Crawler", 1), crawlers);
                assertEquals(crawlers, bots.getPieChartData(range, -1).stream().collect(toMap(BotsDTO::getName, BotsDTO::getVisits)));
                var botLines = bots.getLineChartData(range, -1);
                assertEquals(crawlers.keySet(), botLines.keySet());
                crawlers.forEach((name, visits) -> assertEquals(visits, botLines.get(name).get(0).getVisits()));

                try (var stats = mockStatic(StatNewDB.class)) {
                    // The connection-local monthly table is invisible in MariaDB catalog metadata.
                    stats.when(() -> StatNewDB.getExistingTableSuffixes(eq("stat_searchengine"), anyLong(), anyLong()))
                        .thenReturn(new String[]{"_2026_3"});
                    var engines = spy(new SearchEnginesRestController(mock(DocDetailsRepository.class)));
                    doReturn(user).when(engines).getUser();
                    var filters = new HashMap<>(params);
                    filters.put("searchEngine", engine);
                    filters.put("searchWebPage", "101");
                    var queries = engines.searchItem(filters, null, null).getContent().stream()
                        .collect(toMap(SearchEnginesDTO::getQueryName, SearchEnginesDTO::getQueryCount));
                    assertEquals(Map.of("keyword", seeAllGroups ? 2 : 1), queries);
                    filters.put("chartType", "pie_donut");
                    var totals = engines.searchItem(filters, null, null).getContent().stream()
                        .collect(toMap(SearchEnginesDTO::getServerName, SearchEnginesDTO::getAccesCount));
                    assertEquals(Map.of(engine, seeAllGroups ? 2 : 1), totals);
                }
            } finally {
                jdbc.execute("DROP TEMPORARY TABLE IF EXISTS seo_bots, " + views + ", " + searches);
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
