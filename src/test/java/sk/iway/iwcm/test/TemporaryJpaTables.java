package sk.iway.iwcm.test;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.system.jpa.WebJETPersistenceProvider;

/** Runs repositories and JDBC against empty, connection-local copies of the configured MariaDB tables. */
public final class TemporaryJpaTables implements AutoCloseable {
    private final Connection connection;
    private final JdbcTemplate jdbc;
    private final List<String> created = new ArrayList<>();
    private final LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();

    private TemporaryJpaTables(Connection connection) {
        this.connection = connection;
        this.jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
    }

    public static TemporaryJpaTables open(List<String> tables, Class<?>... mappings) throws SQLException {
        return open(tables, Map.of(), mappings);
    }

    public static TemporaryJpaTables open(List<String> tables, Map<String, ?> jpaProperties, Class<?>... mappings) throws SQLException {
        TemporaryJpaTables fixture = new TemporaryJpaTables(DBPool.getConnection());
        try {
            String product = fixture.connection.getMetaData().getDatabaseProductName();
            assumeTrue(product.equals("MySQL") || product.equals("MariaDB"), "Requires connection-local temporary tables");
            for (String table : tables) {
                // These fixtures supply their own IDs. Copy the columns without production indexes such as FULLTEXT.
                fixture.jdbc.execute("CREATE TEMPORARY TABLE " + table + " ENGINE=InnoDB AS SELECT * FROM " + table + " AS source WHERE 1=0");
                fixture.created.add(table);
            }
            fixture.factory.setPersistenceUnitName("temporary-tables-" + UUID.randomUUID());
            fixture.factory.setPersistenceProvider(new WebJETPersistenceProvider());
            fixture.factory.setDataSource(fixture.jdbc.getDataSource());
            fixture.factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
            fixture.factory.setManagedTypes(PersistenceManagedTypes.of(Arrays.stream(mappings).map(Class::getName).toArray(String[]::new)));
            fixture.factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.cache.shared.default", "false",
                "eclipselink.target-database", "org.eclipse.persistence.platform.database.MySQLPlatform",
                "jakarta.persistence.validation.mode", "none"));
            fixture.factory.getJpaPropertyMap().putAll(jpaProperties);
            fixture.factory.afterPropertiesSet();
            return fixture;
        } catch (SQLException | RuntimeException | Error failure) {
            fixture.close();
            throw failure;
        }
    }

    public EntityManager createEntityManager() {
        return factory.getObject().createEntityManager();
    }

    public JdbcTemplate jdbc() {
        return jdbc;
    }

    @Override
    public void close() throws SQLException {
        try {
            factory.destroy();
        } finally {
            try {
                if (!created.isEmpty()) jdbc.execute("DROP TEMPORARY TABLE " + String.join(", ", created));
            } finally {
                connection.close();
            }
        }
    }
}
