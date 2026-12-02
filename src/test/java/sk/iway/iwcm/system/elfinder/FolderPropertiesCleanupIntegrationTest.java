package sk.iway.iwcm.system.elfinder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;

import sk.iway.iwcm.DBPool;

/** Same cleanup contract through real JPQL DELETE, commit and a fresh EntityManager in a new empty database. */
@EnabledIfEnvironmentVariable(named = "WEBJET_F028_JDBC_URL",
    matches = "jdbc:mariadb://localhost/f028_test\\?localSocket=/[^?&]+")
class FolderPropertiesCleanupIntegrationTest extends FolderPropertiesCleanupTest {
    private static LocalContainerEntityManagerFactoryBean factory;
    private EntityManager em;

    @Override
    protected void openRepository() {
        // The superclass installs every bootstrap/side-effect blocker before reaching any factory.
        if (factory == null) {
            var source = new DriverManagerDataSource(System.getenv("WEBJET_F028_JDBC_URL"), "root", "");
            try (var connection = source.getConnection(); var statement = connection.createStatement();
                    var tables = statement.executeQuery("SHOW TABLES")) {
                assertFalse(tables.next(), "Use a new empty disposable f028_test database");
            } catch (java.sql.SQLException ex) { throw new AssertionError(ex); }
            factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(source);
            factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
            // FolderPropertiesEntity declares no converters, relationships or entity listeners.
            factory.setManagedTypes(PersistenceManagedTypes.of(FolderPropertiesEntity.class.getName()));
            factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "create-tables",
                "eclipselink.cache.shared.default", "false", "eclipselink.target-database",
                "org.eclipse.persistence.platform.database.MySQLPlatform", "jakarta.persistence.validation.mode", "none"));
            factory.afterPropertiesSet();
        }
        em = factory.getObject().createEntityManager();
        em.getTransaction().begin();
        for (var row : rows.values()) {
            em.createNativeQuery("INSERT INTO dirprop (id,dir_url,index_fulltext,password_protected,logon_doc_id) VALUES (?,?,?,?,?)")
                .setParameter(1, row.getId()).setParameter(2, row.getDirUrl()).setParameter(3, row.isIndexFullText())
                .setParameter(4, row.getPasswordProtected()).setParameter(5, row.getLogonDocId()).executeUpdate();
        }
        em.getTransaction().commit(); em.close();
        em = factory.getObject().createEntityManager();
        var real = new JpaRepositoryFactory(em).getRepository(FolderPropertiesRepository.class);
        repository = mock(FolderPropertiesRepository.class, call -> {
            assertEquals("deleteByPathOrDescendants", call.getMethod().getName());
            recordCall(call.getArgument(0), call.getArgument(1));
            return call.getMethod().invoke(real, call.getArguments());
        });
        em.getTransaction().begin();
    }

    @Override
    protected Collection<FolderPropertiesEntity> reloadedRows() {
        em.flush(); em.getTransaction().commit();
        try (var reloaded = factory.getObject().createEntityManager()) {
            return reloaded.createQuery("SELECT f FROM FolderPropertiesEntity f ORDER BY f.id", FolderPropertiesEntity.class).getResultList();
        }
    }

    @ParameterizedTest
    @CsvSource({"utf8mb4_general_ci,/files/Mixed", "utf8mb4_bin,/files/Mixed",
        "utf8mb4_general_ci,/files/mixed", "utf8mb4_bin,/files/mixed"})
    void retainsOriginalLowerAndParameterCasePolicy(String collation, String path) {
        em.getTransaction().commit();
        em.getTransaction().begin();
        // The identifiers are a fixed test allowlist, never request input.
        em.createNativeQuery("ALTER TABLE dirprop MODIFY dir_url VARCHAR(255) COLLATE " + collation).executeUpdate();
        em.getTransaction().commit();
        em.getTransaction().begin();
        // Compare to the original lower(column) LIKE unmodified-parameter policy, restricted to the intended subtree IDs.
        removed = em.createQuery("SELECT f.id FROM FolderPropertiesEntity f WHERE lower(f.dirUrl) LIKE :original ORDER BY f.id", Long.class)
            .setParameter("original", path + "%").getResultList().stream().filter(id -> id == 24 || id == 25).toList();
        assertEquals("utf8mb4_bin".equals(collation) && path.equals("/files/Mixed") ? List.of() : List.of(24L, 25L), removed);
        FolderPropertiesService.deleteFolderProperties(path, request);
        assertEquals(List.of(List.of(path, path + "/%")), repositoryCalls);
    }

    @Override
    protected void closeRepository() {
        if (em == null) return;
        try {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.getTransaction().begin();
            em.createNativeQuery("DELETE FROM dirprop").executeUpdate();
            em.getTransaction().commit();
            em.getTransaction().begin();
            em.createNativeQuery("ALTER TABLE dirprop MODIFY dir_url VARCHAR(255) COLLATE utf8mb4_general_ci").executeUpdate();
            em.getTransaction().commit();
        } finally { em.close(); }
    }

    @AfterAll
    static void closeFactory() {
        try (var blocker = mockStatic(DBPool.class, call -> { throw new AssertionError("Default pool forbidden"); })) {
            if (factory != null) factory.destroy();
        }
    }
}
