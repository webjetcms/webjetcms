package sk.iway.iwcm.system.cluster;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import javax.xml.xpath.XPathFactory;

import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.test.BaseWebjetTest;

class ClusterRefreshOriginTest extends BaseWebjetTest {

    @Test
    void doesNotSplitASurrogatePairWhenShorteningTheSourceName() {
        String prefix = "n".repeat(15);
        assertEquals(ClusterDB.getNodeSource(prefix), ClusterDB.getNodeSource(prefix + "🚀"));
    }

    @Test
    void distinguishesSameNamedInstancesAndRoutesCommandsByNodeName() throws Exception {
        try (Connection connection = DBPool.getConnection(); Statement sql = connection.createStatement()) {
            String product = connection.getMetaData().getDatabaseProductName();
            boolean postgres = "PostgreSQL".equals(product);
            assumeTrue(postgres || "MariaDB".equals(product) || "MySQL".equals(product));
            sql.execute("CREATE TEMPORARY TABLE cluster_refresher (cluster_refresh_id SERIAL PRIMARY KEY, "
                + "node_name VARCHAR(255), class_name VARCHAR(255), refresh_time TIMESTAMP NULL)");
            try {
                sql.execute("INSERT INTO cluster_refresher (node_name, class_name) VALUES ('auto', 'legacy')");
                try (var xml = Files.newInputStream(Path.of("src/main/webapp/WEB-INF/sql/autoupdate-webjet9.xml"))) {
                    String dialect = postgres ? "pgsql" : "mysql";
                    String migration = XPathFactory.newInstance().newXPath().evaluate(
                        "//void[@property='" + dialect + "']/string[starts-with(.,'ALTER TABLE cluster_refresher ADD COLUMN node_source')]",
                        new InputSource(xml));
                    sql.execute(migration);
                }
                Connection borrowed = spy(connection);
                doNothing().when(borrowed).close();
                try (var pool = mockStatic(DBPool.class); var constants = mockStatic(Constants.class)) {
                    pool.when(() -> DBPool.getConnection("iwcm")).thenReturn(borrowed);
                    constants.when(() -> Constants.getString("clusterNames")).thenReturn("auto");
                    constants.when(() -> Constants.getString("clusterMyNodeName")).thenReturn("node-A");
                    sql.execute("INSERT INTO cluster_refresher (node_name, class_name, node_source) VALUES ('auto', 'legacy-name', 'node-A')");
                    ClusterDB.addRefresh("sk.iway.iwcm.system.ConfDB-first");
                    assertTrue(ClusterDB.addCronTask("all", 42L));
                    assertTrue(ClusterDB.addCronTask("node-A", 7L));

                    String localSource = ClusterDB.getNodeSource("node-A");
                    String peerSource = "node-A:" + UUID.randomUUID();
                    try (var peer = mockStatic(ClusterDB.class, CALLS_REAL_METHODS)) {
                        peer.when(() -> ClusterDB.getNodeSource("node-A")).thenReturn(peerSource);
                        ClusterDB.addRefresh("sk.iway.iwcm.system.ConfDB-second");
                        assertEquals(List.of("legacy", "legacy-name", "sk.iway.iwcm.system.ConfDB-first", "crontab-all-42", "crontab-node-A-7"),
                            ClusterRefresher.getAutoRefreshes("node-A", 0, Integer.MAX_VALUE));
                    }

                    SimpleQuery query = new SimpleQuery();
                    assertEquals(List.of("node-A", localSource, localSource, localSource, peerSource), query.forListString(
                        "SELECT node_source FROM cluster_refresher WHERE node_source IS NOT NULL ORDER BY cluster_refresh_id"));
                    assertEquals(List.of("legacy", "legacy-name", "crontab-all-42", "crontab-node-A-7", "sk.iway.iwcm.system.ConfDB-second"),
                        ClusterRefresher.getAutoRefreshes("node-A", 0, Integer.MAX_VALUE));
                    assertEquals(List.of("legacy", "legacy-name", "sk.iway.iwcm.system.ConfDB-first", "crontab-all-42", "sk.iway.iwcm.system.ConfDB-second"),
                        ClusterRefresher.getAutoRefreshes("node-B", 0, Integer.MAX_VALUE));

                    String prefix = "production-node-";
                    String senderName = prefix + "a".repeat(239);
                    String recipientName = prefix + "b".repeat(239);
                    UUID instanceId = UUID.fromString(localSource.substring("node-A:".length()));
                    constants.when(() -> Constants.getString("clusterNames")).thenReturn(senderName + "," + recipientName);
                    constants.when(() -> Constants.getString("clusterMyNodeName")).thenReturn(senderName);
                    ClusterDB.addRefresh("long-name-test");
                    assertEquals(prefix + ":" + instanceId, query.forString(
                        "SELECT node_source FROM cluster_refresher WHERE class_name=? AND node_name=?", "long-name-test", recipientName));
                }
            } finally {
                sql.execute(postgres ? "DROP TABLE pg_temp.cluster_refresher" : "DROP TEMPORARY TABLE cluster_refresher");
            }
        }
    }
}
