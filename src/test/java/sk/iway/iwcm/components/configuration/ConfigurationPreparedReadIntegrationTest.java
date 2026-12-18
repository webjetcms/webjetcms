package sk.iway.iwcm.components.configuration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.components.configuration.model.ConfPreparedEntity;
import sk.iway.iwcm.components.configuration.model.ConfPreparedRepository;

/** Same read contract with real EclipseLink name queries, counts, pagination and committed reloads. */
@EnabledIfEnvironmentVariable(named = "WEBJET_F036_JDBC_URL",
    matches = "jdbc:mariadb://localhost/f036_test\\?localSocket=/[^?&]+")
class ConfigurationPreparedReadIntegrationTest extends ConfigurationPreparedReadTest {
    private static LocalContainerEntityManagerFactoryBean factory;
    private EntityManager em;

    @Override
    protected void openRepository() {
        // The inherited first hook has already installed DBPool and all bootstrap/side-effect blockers.
        if (factory == null) {
            var source = new DriverManagerDataSource(System.getenv("WEBJET_F036_JDBC_URL"), "root", "");
            try (var connection = source.getConnection(); var statement = connection.createStatement();
                    var tables = statement.executeQuery("SHOW TABLES")) {
                assertFalse(tables.next(), "Use a new empty disposable f036_test schema");
            } catch (java.sql.SQLException ex) { throw new AssertionError(ex); }
            factory = new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(source);
            factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
            factory.setManagedTypes(PersistenceManagedTypes.of(ConfPreparedEntity.class.getName()));
            factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "create-tables",
                "eclipselink.cache.shared.default", "false", "eclipselink.target-database",
                "org.eclipse.persistence.platform.database.MySQLPlatform", "jakarta.persistence.validation.mode", "none"));
            factory.afterPropertiesSet();
        }
        em = factory.getObject().createEntityManager();
        em.getTransaction().begin();
        // Explicit fixture IDs and native inserts avoid invoking application write hooks.
        for (ConfPreparedEntity row : rows.values()) {
            em.createNativeQuery("INSERT INTO _conf_prepared_ (id,name,value,date_changed,date_prepared,user_id) VALUES (?,?,?,?,?,?)")
                .setParameter(1, row.getId()).setParameter(2, row.getName()).setParameter(3, row.getValue())
                .setParameter(4, row.getDateChanged()).setParameter(5, row.getDatePrepared()).setParameter(6, row.getUserId())
                .executeUpdate();
        }
        em.getTransaction().commit();
        em.close();
        em = factory.getObject().createEntityManager();
        ConfPreparedRepository real = new JpaRepositoryFactory(em).getRepository(ConfPreparedRepository.class);
        repository = mock(ConfPreparedRepository.class, call -> {
            if (java.util.Set.of("existsById", "findById", "findAll", "findBy").contains(call.getMethod().getName()))
                return call.getMethod().invoke(real, call.getArguments());
            throw new AssertionError("Unexpected repository entry: " + call.getMethod());
        });
        em.getTransaction().begin();
    }

    @Override
    protected Collection<ConfPreparedEntity> reloadedRows() {
        em.flush();
        em.getTransaction().commit();
        try (EntityManager reloaded = factory.getObject().createEntityManager()) {
            return reloaded.createQuery("SELECT c FROM ConfPreparedEntity c ORDER BY c.id", ConfPreparedEntity.class).getResultList();
        }
    }

    @Override
    protected List<Long> expected(String mode, String name) {
        if (name == null || name.isBlank() || actor == null || sk.iway.iwcm.system.ConfDB.isKeyVisibleToUser(actor, name) == false) {
            return List.of();
        }
        // Retain the original repository's name equality, including the configured DB collation.
        String date = mode == null ? "" : "history".equals(mode) ? " AND c.datePrepared IS NULL" : " AND c.datePrepared IS NOT NULL";
        return em.createQuery("SELECT c.id FROM ConfPreparedEntity c WHERE c.name = :name" + date + " ORDER BY c.id", Long.class)
            .setParameter("name", name).getResultList();
    }

    @Override
    protected void closeRepository() {
        if (em == null) return;
        try {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.getTransaction().begin();
            em.createNativeQuery("DELETE FROM _conf_prepared_").executeUpdate();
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
