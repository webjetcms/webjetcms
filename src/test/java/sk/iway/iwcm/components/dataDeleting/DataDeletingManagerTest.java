package sk.iway.iwcm.components.dataDeleting;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;

/** Checks the SQL and JDBC parameters used for cleanup previews and deletions without touching a database. */
class DataDeletingManagerTest {
    private final PreparedStatement count = mock(PreparedStatement.class);
    private final PreparedStatement delete = mock(PreparedStatement.class);

    /** An open start date must not cause a query for every missing month since 1970. */
    @ParameterizedTest
    @CsvSource({"stat_clicks, false", "stat_views, true"})
    void skipsMissingMonthsInPreviewAndDeletion(String table, boolean partitioning) throws SQLException {
        Timestamp start = Timestamp.valueOf("1970-01-01 00:00:00");
        Timestamp end = Timestamp.valueOf("2026-12-31 00:00:00");
        Connection connection = mock(Connection.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        ResultSet rows = mock(ResultSet.class);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getTables(null, null, table + "_%", new String[] {"TABLE"})).thenReturn(rows);
        when(rows.next()).thenReturn(true, true, false, true, true, false);
        when(rows.getString("TABLE_NAME")).thenReturn(table + "_2026_2", table + "_2027_1",
                table + "_2026_2", table + "_2027_1");

        try (var pool = mockStatic(DBPool.class);
                var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
                var manager = mockStatic(DataDeletingManager.class)) {
            pool.when(DBPool::getConnection).thenReturn(connection);
            constants.when(() -> Constants.getBoolean("statEnableTablePartitioning")).thenReturn(partitioning);
            manager.when(() -> DataDeletingManager.checkTablePartitioning(table, start, end)).thenCallRealMethod();
            manager.when(() -> DataDeletingManager.deleteTablePartitioning(table, start, end, true)).thenCallRealMethod();
            String existing = table + "_2026_2";
            manager.when(() -> DataDeletingManager.checkData(existing, start, end, false, -1)).thenReturn(3);
            manager.when(() -> DataDeletingManager.deleteData(existing, start, end, false, -1, true)).thenReturn(3);

            assertEquals(3, DataDeletingManager.checkTablePartitioning(table, start, end));
            assertEquals(3, DataDeletingManager.deleteTablePartitioning(table, start, end, true));
            verify(metadata, times(2)).getTables(null, null, table + "_%", new String[] {"TABLE"});
            manager.verify(() -> DataDeletingManager.checkTablePartitioning(table, start, end));
            manager.verify(() -> DataDeletingManager.deleteTablePartitioning(table, start, end, true));
            manager.verify(() -> DataDeletingManager.checkData(existing, start, end, false, -1));
            manager.verify(() -> DataDeletingManager.deleteData(existing, start, end, false, -1, true));
            manager.verifyNoMoreInteractions();
        }
    }

    /** A failed lookup must not be reported as an empty database. */
    @Test
    void reportsPartitionLookupFailure() throws SQLException {
        Connection connection = mock(Connection.class);
        SQLException failure = new SQLException("Metadata unavailable");
        when(connection.getMetaData()).thenThrow(failure);
        try (var pool = mockStatic(DBPool.class)) {
            pool.when(DBPool::getConnection).thenReturn(connection);
            Timestamp day = Timestamp.valueOf("2026-12-10 00:00:00");
            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> DataDeletingManager.checkTablePartitioning("stat_clicks", day, day));
            assertEquals(failure, error.getCause());
        }
    }

    /** Banner clicks and views use full timestamps even when the range spans multiple months. */
    @ParameterizedTest
    @CsvSource({
        "banner_stat_clicks, 2026-12-10, 2026-12-15",
        "banner_stat_clicks, 2026-11-10, 2026-12-15",
        "banner_stat_views,  2026-11-10, 2026-12-15"
    })
    void bindsBannerTimestamps(String table, LocalDate from, LocalDate to) throws SQLException {
        countAndDelete(table, "insert_date", from, to);

        Timestamp start = Timestamp.valueOf(from.atStartOfDay());
        Timestamp end = Timestamp.valueOf(to.atTime(23, 59, 59));
        assertAll(
            () -> verify(count).setTimestamp(1, start),
            () -> verify(count).setTimestamp(2, end),
            () -> verify(delete).setTimestamp(1, start),
            () -> verify(delete).setTimestamp(2, end)
        );
    }

    /** Heatmap day bounds depend on whether the partition is the only, first, middle or last month. */
    @ParameterizedTest
    @CsvSource({
        "stat_clicks,         2026-12-10, 2026-12-15, 10, 15",
        "stat_clicks_2026_12, 2026-12-10, 2026-12-15, 10, 15",
        "stat_clicks_2026_11, 2026-11-10, 2027-01-15, 10, 32",
        "stat_clicks_2026_12, 2026-11-10, 2027-01-15,  0, 32",
        "stat_clicks_2027_1,  2026-11-10, 2027-01-15,  0, 15"
    })
    void bindsHeatMapDays(String table, LocalDate from, LocalDate to, int startDay, int endDay) throws SQLException {
        countAndDelete(table, "day_of_month", from, to);

        verify(count).setObject(1, startDay);
        verify(count).setObject(2, endDay);
        verify(delete).setInt(1, startDay);
        verify(delete).setInt(2, endDay);
    }

    private void countAndDelete(String table, String column, LocalDate from, LocalDate to) throws SQLException {
        String filter = " FROM " + table + " WHERE " + column + " BETWEEN ? AND ?";
        Connection connection = mock(Connection.class);
        when(connection.prepareStatement("SELECT COUNT(*)" + filter)).thenReturn(count);
        when(connection.prepareStatement("DELETE" + filter)).thenReturn(delete);
        ResultSet rows = mock(ResultSet.class);
        when(count.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true, false);
        when(rows.getObject(1)).thenReturn(3);
        when(delete.executeUpdate()).thenReturn(3);

        try (var pool = mockStatic(DBPool.class);
                var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
                var audit = mockStatic(Adminlog.class)) {
            constants.when(() -> Constants.getBoolean("statEnableTablePartitioning")).thenReturn(false);
            pool.when(() -> DBPool.getConnection("iwcm")).thenReturn(connection);
            pool.when(DBPool::getConnection).thenReturn(connection);
            Timestamp start = Timestamp.valueOf(from.atStartOfDay());
            Timestamp end = Timestamp.valueOf(to.atStartOfDay());
            assertEquals(3, DataDeletingManager.checkData(table, start, end, false, -1));
            assertEquals(3, DataDeletingManager.deleteData(table, start, end, false, -1, false));
        }
    }
}
