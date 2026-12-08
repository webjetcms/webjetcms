package sk.iway.iwcm.filebrowser;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.*;
import java.sql.*;
import java.util.*;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Same service/controller contract against explicit file_atr SQL in a new disposable MariaDB. */
@EnabledIfEnvironmentVariable(named = "WEBJET_F021_JDBC_URL",
    matches = "jdbc:mariadb://localhost/f021_test\\?localSocket=/[^?&]+")
class FilePropertiesWriteIntegrationTest extends FilePropertiesWriteTest {
    private static boolean initialized;

    private Connection connection() throws SQLException {
        // No default-pool fallback: only the runner's new private socket/database is accepted.
        return DriverManager.getConnection(System.getenv("WEBJET_F021_JDBC_URL"), "root", "");
    }

    @Override
    protected void openStore() throws Exception {
        // All parent bootstrap and side-effect blockers are already installed. No JPA factory or scan.
        try (Connection db = connection(); Statement statement = db.createStatement()) {
            if (!initialized) {
                try (ResultSet tables = statement.executeQuery("SHOW TABLES")) {
                    assertFalse(tables.next(), "Requires a new empty disposable f021_test database");
                }
                statement.execute("CREATE TABLE file_atr (file_name VARCHAR(128) NOT NULL DEFAULT '', "
                    + "link VARCHAR(255) NOT NULL DEFAULT '', atr_id INT UNSIGNED NOT NULL DEFAULT 0, "
                    + "value_string VARCHAR(255) DEFAULT NULL, value_int INT UNSIGNED DEFAULT NULL, "
                    + "value_bool TINYINT UNSIGNED DEFAULT 0, PRIMARY KEY(link,atr_id)) ENGINE=MyISAM DEFAULT CHARSET=utf8mb3 COLLATE=utf8mb3_general_ci");
                initialized = true;
            }
            try (ResultSet count = statement.executeQuery("SELECT COUNT(*) FROM file_atr")) {
                assertTrue(count.next()); assertEquals(0, count.getInt(1));
            }
            db.setAutoCommit(false);
            try (PreparedStatement insert = db.prepareStatement(INSERT)) {
                for (Row row : rows) {
                    insert.setString(1, row.fileName()); insert.setString(2, row.link()); insert.setInt(3, row.atrId());
                    insert.setString(4, row.text()); insert.setObject(5, row.number()); insert.setObject(6, row.flag());
                    insert.executeUpdate();
                }
            }
            db.commit();
        }
    }

    @Override
    protected Connection openApplicationConnection() throws Exception {
        Connection real = connection(); real.setAutoCommit(false);
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Connection.class}, (proxy, method, args) -> {
            if (method.getName().equals("close")) {
                try { real.commit(); } finally { real.close(); }
                return null;
            }
            assertEquals("prepareStatement", method.getName());
            String sql = (String) args[0]; assertTrue(sql.equals(DELETE) || sql.equals(INSERT));
            PreparedStatement actual = real.prepareStatement(sql);
            Map<Integer, Object> parameters = new TreeMap<>();
            return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{PreparedStatement.class}, (p, operation, values) -> {
                String name = operation.getName();
                if (name.startsWith("set")) parameters.put((Integer) values[0], name.equals("setNull") ? null : values[1]);
                else if (name.equals("execute")) recordSql(sql, new ArrayList<>(parameters.values()));
                else assertEquals("close", name);
                try { return operation.invoke(actual, values); }
                catch (InvocationTargetException ex) { throw ex.getCause(); }
            });
        });
    }

    @Override
    protected List<Row> reloadRows() throws Exception {
        List<Row> result = new ArrayList<>();
        // New connection after the application's explicit commit/close; no in-memory persistence stand-in.
        try (Connection db = connection(); Statement statement = db.createStatement();
                ResultSet values = statement.executeQuery("SELECT file_name,link,atr_id,value_string,value_int,value_bool FROM file_atr")) {
            while (values.next()) result.add(new Row(values.getString(1), values.getString(2), values.getInt(3), values.getString(4),
                values.getObject(5) == null ? null : values.getInt(5), values.getObject(6) == null ? null : values.getBoolean(6)));
        }
        return result;
    }

    @Override
    protected void closeStore() throws Exception {
        if (!initialized) return;
        try (Connection db = connection(); Statement statement = db.createStatement()) {
            db.setAutoCommit(false); statement.executeUpdate("DELETE FROM file_atr"); db.commit();
        }
    }
}
