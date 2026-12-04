package sk.iway.iwcm.system.cluster;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Checks the notifications actually visible in the cluster queue during and after a ZIP import. */
class PageImportCacheTest extends BaseWebjetTest {
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void flushesCommittedChangesOnceAtTheEnd(boolean partialFailure) throws Exception {
        try (Connection connection = DBPool.getConnection(); Statement sql = connection.createStatement()) {
            String product = connection.getMetaData().getDatabaseProductName();
            boolean postgres = "PostgreSQL".equals(product);
            assumeTrue(postgres || "MariaDB".equals(product) || "MySQL".equals(product));
            sql.execute("CREATE TEMPORARY TABLE cluster_refresher (cluster_refresh_id SERIAL PRIMARY KEY, "
                    + "node_name VARCHAR(255), class_name VARCHAR(255), refresh_time TIMESTAMP NULL, node_source VARCHAR(64))");
            try {
                Connection borrowed = spy(connection);
                doNothing().when(borrowed).close();
                try (var pool = mockStatic(DBPool.class); var settings = mockStatic(Constants.class);
                     var docs = mockStatic(DocDB.class); var groups = mockStatic(GroupsDB.class)) {
                    pool.when(() -> DBPool.getConnection("iwcm")).thenReturn(borrowed);
                    settings.when(() -> Constants.getString("clusterMyNodeName")).thenReturn("node1");
                    settings.when(() -> Constants.getString("clusterNames")).thenReturn("node1,node2");
                    DocDB local = mock(DocDB.class);
                    docs.when(DocDB::getInstance).thenReturn(local);
                    String pageKey = DocDB.class.getName() + "-42";
                    var query = new SimpleQuery();
                    Runnable work = () -> PageImportCache.run(() -> {
                        for (int i = 0; i < 10; i++) {
                            assertSame(local, PageImportCache.refreshDocumentsAfterSave());
                            ClusterDB.addRefresh(GroupsDB.class);
                            ClusterDB.addRefresh(DocDB.class, 42L);
                        }
                        PageImportCache.run(() -> ClusterDB.addRefresh(pageKey));
                        assertFalse(CompletableFuture.supplyAsync(() -> PageImportCache.deferRefresh(pageKey)).join());
                        docs.verify(() -> DocDB.getInstance(true), never());
                        groups.verify(() -> GroupsDB.getInstance(true), never());
                        assertEquals(0, query.forInt("SELECT COUNT(*) FROM cluster_refresher"));
                        if (partialFailure) throw new IllegalStateException("Import interrupted");
                    });
                    if (partialFailure) assertThrows(IllegalStateException.class, work::run);
                    else work.run();

                    docs.verify(() -> DocDB.getInstance(true));
                    groups.verify(() -> GroupsDB.getInstance(true));
                    assertEquals(List.of(DocDB.class.getName(), GroupsDB.class.getName(), pageKey),
                            query.forListString("SELECT class_name FROM cluster_refresher WHERE node_name='node2' ORDER BY cluster_refresh_id"));
                    assertEquals(3, query.forInt("SELECT COUNT(*) FROM cluster_refresher"));
                    ClusterDB.addRefresh(pageKey);
                    assertEquals(4, query.forInt("SELECT COUNT(*) FROM cluster_refresher"));
                }
            } finally {
                sql.execute(postgres ? "DROP TABLE pg_temp.cluster_refresher" : "DROP TEMPORARY TABLE cluster_refresher");
            }
        }
    }
}
