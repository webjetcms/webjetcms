package sk.iway.iwcm.stat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Date;
import java.sql.ResultSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.test.BaseWebjetTest;

class StatTableDBTest extends BaseWebjetTest {

    @Test
    void errorDatesIncludeTheLastPartialWeekAndUseTheStoredCalendarYear() throws Exception {
        withErrorTable((jdbc, stats) -> {
            // Monday 30 December starts week 1, but addError still stores calendar year 2024.
            jdbc.update("INSERT INTO stat_error VALUES (2024, 52, '/december', '', 1, 0, 1), "
                + "(2024, 1, '/rollover', '', 1, 0, 1), (2024, 5, '/february', '', 1, 0, 1), "
                + "(2025, 1, '/january', '', 1, 0, 1), (2025, 2, '/monday', '', 1, 0, 1), "
                + "(2025, 3, '/later', '', 1, 0, 1)");
            Date from = Date.valueOf("2024-12-29");
            Date to = Date.valueOf("2025-01-07");
            assertEquals(List.of("/december", "/rollover"),
                urls(StatTableDB.getErrorPages(10, from, Date.valueOf("2024-12-31"), null, false)));
            assertEquals(List.of("/monday", "/january", "/december", "/rollover"),
                urls(StatTableDB.getErrorPages(10, from, to, null, false)));
            assertEquals(List.of("/monday"), urls(StatTableDB.getErrorPages(10, from, to, null, null,
                null, "range:2025-2025", "range:2-2", false)));
            assertEquals(6, StatTableDB.getErrorPages(10, Date.valueOf("2000-12-31"),
                Date.valueOf("2099-01-01"), null, false).size());
            assertTrue(StatTableDB.getErrorPages(10, to, from, null, false).isEmpty());
        });
    }

    @Test
    void textFiltersKeepSingleCharactersAndDistinguishContainsFromExactMatches() throws Exception {
        withErrorTable((jdbc, stats) -> {
            jdbc.update("INSERT INTO stat_error VALUES (2024, 5, '/abc', 'xyz', 1, 0, 1), "
                + "(2024, 5, '/abcd', 'wxyz', 1, 0, 1), (2024, 5, '/dbd', 'aya', 1, 0, 1)");
            Date day = Date.valueOf("2024-02-01");
            assertEquals(List.of("/abcd", "/abc"), urls(StatTableDB.getErrorPages(10, day, day, "c", false)));
            assertEquals(List.of("/abcd", "/abc"), urls(StatTableDB.getErrorPages(10, day, day, "abc", false)));
            assertEquals(List.of("/abc"), urls(StatTableDB.getErrorPages(10, day, day, "^/abc$", false)));
            assertEquals(List.of("/abcd", "/abc"),
                urls(StatTableDB.getErrorPages(10, day, day, null, "z", null, false)));
            assertEquals(List.of("/abcd", "/abc"),
                urls(StatTableDB.getErrorPages(10, day, day, null, "xyz", null, false)));
            assertEquals(List.of("/abc"),
                urls(StatTableDB.getErrorPages(10, day, day, "abc", "^xyz$", "range:1-1", "range:2024", "range:5-5", false)));
        });
    }

    @Test
    void countFilterUsesTheDisplayedTotalAfterDomainAndBotFiltering() throws Exception {
        withErrorTable((jdbc, stats) -> {
            jdbc.update("INSERT INTO stat_error VALUES (2024, 5, '/missing', 'ref', 1, 7, 3), "
                + "(2024, 5, '/missing', 'ref', 2, 7, 3), (2024, 5, '/missing', 'ref', 3, 7, 4), "
                + "(2024, 5, '/missing', 'ref', 1, 8, 2), (2024, 6, '/missing', 'ref', 1, 7, 6)");
            Date from = Date.valueOf("2024-02-01");
            Date to = Date.valueOf("2024-02-10");
            List<Column> rows = StatTableDB.getErrorPages(10, from, to, null, null,
                "range:6-6", "range:2024", "range:-5", true);
            assertEquals(1, rows.size());
            assertEquals(5, rows.get(0).getIntColumn2());
            assertEquals(6, rows.get(0).getIntColumn5());
            assertTrue(StatTableDB.getErrorPages(10, from, to, null, null, "range:-3", true).isEmpty());
            assertEquals(List.of(10), StatTableDB.getErrorPages(10, from, to, null, null, "range:7", false)
                .stream().map(Column::getIntColumn5).toList());
        });
    }

    @Test
    void catalogLookupSkipsMissingMonthsAndKeepsTheRequestedOrder() throws Exception {
        var connection = mock(Connection.class);
        var metadata = mock(DatabaseMetaData.class);
        var tables = mock(ResultSet.class);
        when(connection.getCatalog()).thenReturn("cms");
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.storesUpperCaseIdentifiers()).thenReturn(true);
        when(metadata.supportsSchemasInDataManipulation()).thenReturn(true);
        when(connection.getSchema()).thenReturn("webjet_cms");
        when(metadata.getTables("cms", "webjet_cms", "STAT_ERROR%", new String[]{"TABLE"})).thenReturn(tables);
        when(tables.next()).thenReturn(true, true, true, true, true, false);
        when(tables.getString("TABLE_SCHEM")).thenReturn("webjet_cms", "webjet_cms", "webjet_cms", "webjet_cms", "webjetXcms");
        when(tables.getString("TABLE_NAME")).thenReturn("STAT_ERROR_2024_3", "STAT_ERROR_2024_1", "STAT_ERROR", "STAT_ERROR_2024_11", "STAT_ERROR_2024_2");
        try (var pool = mockStatic(DBPool.class); var stats = mockStatic(StatNewDB.class, CALLS_REAL_METHODS)) {
            pool.when(DBPool::getConnection).thenReturn(connection);
            stats.when(() -> StatNewDB.getTableSuffix("stat_error", 0, 1))
                .thenReturn(new String[]{"", "_2024_1", "_2024_2", "_2024_3"});
            assertArrayEquals(new String[]{"", "_2024_1", "_2024_3"}, StatNewDB.getExistingTableSuffixes("stat_error", 0, 1));
            verify(metadata).getTables("cms", "webjet_cms", "STAT_ERROR%", new String[]{"TABLE"});
        }
    }

    @Test
    void weeklyTotalsCombineMonthlyPartitionsBeforeFilteringAndLimiting() throws Exception {
        withErrorTable((jdbc, stats) -> {
            jdbc.execute("CREATE TEMPORARY TABLE stat_error_2024_1 LIKE stat_error");
            jdbc.execute("CREATE TEMPORARY TABLE stat_error_2024_2 LIKE stat_error");
            // The same weekly counter can have identical contributions on both sides of the month boundary.
            jdbc.update("INSERT INTO stat_error_2024_1 VALUES (2024, 5, '/split', 'ref', 1, 7, 3), "
                + "(2024, 5, '/split', 'ref', 1, 8, 8)");
            jdbc.update("INSERT INTO stat_error_2024_2 VALUES (2024, 5, '/split', 'ref', 1, 7, 3), "
                + "(2024, 5, '/split', 'ref', 3, 7, 9), (2024, 5, '/other', 'ref', 1, 7, 5)");
            Date from = Date.valueOf("2024-01-29");
            Date to = Date.valueOf("2024-02-04");
            // Temporary tables are local to the connection and invisible in MariaDB catalog metadata.
            stats.when(() -> StatNewDB.getExistingTableSuffixes("stat_error", from.getTime(), to.getTime()))
                .thenReturn(new String[]{"_2024_1", "_2024_2"});
            List<Column> rows = StatTableDB.getErrorPages(10, from, to, null, null, "range:6-6", true);
            assertEquals(List.of("/split"), urls(rows));
            assertEquals(6, rows.get(0).getIntColumn5());
            assertEquals(List.of("/split"), urls(StatTableDB.getErrorPages(1, from, to, null, true)));
            Date thursday = Date.valueOf("2024-02-01");
            assertEquals(List.of("/split"), urls(StatTableDB.getErrorPages(10, thursday, thursday, null, null, "range:6-6", true)));
        });
    }

    private List<String> urls(List<Column> rows) {
        return rows.stream().map(Column::getColumn3).toList();
    }

    private void withErrorTable(BiConsumer<JdbcTemplate, MockedStatic<StatNewDB>> test) throws Exception {
        try (Connection connection = DBPool.getConnection()) {
            assumeTrue(Set.of("MariaDB", "MySQL").contains(connection.getMetaData().getDatabaseProductName()));
            var source = new SingleConnectionDataSource(connection, true);
            var jdbc = new JdbcTemplate(source);
            jdbc.execute("CREATE TEMPORARY TABLE stat_error (year INT, week INT, url VARCHAR(255), "
                + "query_string VARCHAR(255), browser_ua_id INT, domain_id INT, count INT)");
            try (var pool = mockStatic(DBPool.class); var stats = mockStatic(StatNewDB.class);
                 var init = mockStatic(InitServlet.class); var cloud = mockStatic(CloudToolsForCore.class)) {
                pool.when(DBPool::getConnection).thenAnswer(call -> source.getConnection());
                stats.when(() -> StatNewDB.getExistingTableSuffixes(eq("stat_error"), anyLong(), anyLong()))
                    .thenReturn(new String[]{""});
                stats.when(StatNewDB::getWhiteListedUAQuery).thenReturn(" AND browser_ua_id IN (1,2)");
                init.when(InitServlet::isTypeCloud).thenReturn(true);
                cloud.when(CloudToolsForCore::getDomainId).thenReturn(7);
                test.accept(jdbc, stats);
            } finally {
                jdbc.execute("DROP TEMPORARY TABLE IF EXISTS stat_error, stat_error_2024_1, stat_error_2024_2");
            }
        }
    }
}
