package sk.iway.iwcm.components.dataDeleting;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;

/** Checks the SQL and JDBC parameters used for cleanup previews and deletions without touching a database. */
class DataDeletingManagerTest {
    private final PreparedStatement count = mock(PreparedStatement.class);
    private final PreparedStatement delete = mock(PreparedStatement.class);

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
