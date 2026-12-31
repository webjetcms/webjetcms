package sk.iway.iwcm.components.dataDeleting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mockStatic;

import java.sql.Connection;
import java.sql.Timestamp;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.stat.heat_map.HeatMapHistoryService;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Runs the cleanup SQL against a connection-local history table, never the site's history. */
class DocumentHistoryCleanupTest extends BaseWebjetTest {

    /** Neither value of the legacy flag may delete current, scheduled or pending approval versions. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void countsAndDeletesOnlyUnprotectedVersions(boolean isActual) throws Exception {
        try (Connection connection = DBPool.getConnection()) {
            String product = connection.getMetaData().getDatabaseProductName();
            assumeTrue(Set.of("MariaDB", "MySQL", "PostgreSQL").contains(product));
            var source = new SingleConnectionDataSource(connection, true);
            var jdbc = new JdbcTemplate(source);
            jdbc.execute("""
                    CREATE TEMPORARY TABLE documents_history (
                        title VARCHAR(40), date_created TIMESTAMP NOT NULL, actual BOOLEAN,
                        publicable BOOLEAN, awaiting_approve VARCHAR(40), approved_by INT, publish_start TIMESTAMP NULL
                    )
                    """);
            try (var pool = mockStatic(DBPool.class); var audit = mockStatic(Adminlog.class);
                    var cache = mockStatic(HeatMapHistoryService.class)) {
                pool.when(DBPool::getConnection).thenAnswer(call -> source.getConnection());
                pool.when(() -> DBPool.getConnection("iwcm")).thenAnswer(call -> source.getConnection());
                jdbc.update("""
                        INSERT INTO documents_history VALUES
                        ('current',  '2026-11-15', TRUE,  FALSE, NULL,  0, NULL),
                        ('planned',  '2026-11-15', FALSE, TRUE,  NULL, -1, '2037-01-01'),
                        ('overdue',  '2026-11-15', FALSE, TRUE,  NULL, -1, '2026-11-16'),
                        ('approval', '2026-11-15', FALSE, FALSE, ',7,',-1, NULL),
                        ('old',      '2026-11-01', FALSE, FALSE, NULL,  0, NULL),
                        ('draft',    '2026-11-30 23:59:59', FALSE, FALSE, '', -1, NULL),
                        ('cancelled','2026-11-15', FALSE, FALSE, NULL, -1, '2037-01-01'),
                        ('legacy',   '2026-11-15', NULL,  NULL,  NULL,  0, NULL),
                        ('outside',  '2026-12-01', FALSE, FALSE, NULL,  0, NULL)
                        """);
                var from = Timestamp.valueOf("2026-11-01 00:00:00");
                var to = Timestamp.valueOf("2026-11-30 00:00:00");
                assertEquals(4, DataDeletingManager.checkData("documents_history", from, to, isActual, -1));
                assertEquals(4, DataDeletingManager.deleteData("documents_history", from, to, isActual, -1, false));
                assertEquals(List.of("approval", "current", "outside", "overdue", "planned"),
                        jdbc.queryForList("SELECT title FROM documents_history ORDER BY title", String.class));
                assertEquals(0, DataDeletingManager.checkData("documents_history", from, to, isActual, -1));
                cache.verify(() -> HeatMapHistoryService.historyDeleted(null));
            } finally {
                jdbc.execute("PostgreSQL".equals(product) ? "DROP TABLE pg_temp.documents_history"
                        : "DROP TEMPORARY TABLE documents_history");
            }
        }
    }
}
