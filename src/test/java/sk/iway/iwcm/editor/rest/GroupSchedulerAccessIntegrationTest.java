package sk.iway.iwcm.editor.rest;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;

/** Real scheduler persistence; folder cache, approval assignments, identity and hooks are isolated doubles. */
@EnabledIfEnvironmentVariable(named = "WEBJET_F081_JDBC_URL",
    matches = "jdbc:mariadb://(127\\.0\\.0\\.1:[0-9]+/f081_test|localhost/f081_test\\?localSocket=/[^?&]+)")
class GroupSchedulerAccessIntegrationTest extends GroupSchedulerAccessContract {
    private static LocalContainerEntityManagerFactoryBean factory;
    private EntityManager em;

    @BeforeAll
    static void openFactory() throws Exception {
        var source = new DriverManagerDataSource(System.getenv("WEBJET_F081_JDBC_URL"), "root", "");
        try (var connection = source.getConnection(); var statement = connection.createStatement();
                var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "Use a new empty disposable f081_test schema");
        }
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(GroupSchedulerDto.class.getName()));
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "create-tables",
            "eclipselink.cache.shared.default", "false", "eclipselink.target-database",
            "org.eclipse.persistence.platform.database.MySQLPlatform", "jakarta.persistence.validation.mode", "none"));
        factory.afterPropertiesSet();
    }

    @AfterAll
    static void closeFactory() {
        if (factory != null) factory.destroy();
    }

    @Override
    protected void openRepository() {
        em = factory.getObject().createEntityManager();
        em.getTransaction().begin();
        // Explicit fixture IDs use native SQL; production generated-ID persistence remains unchanged.
        for (GroupSchedulerDto row : fixtures()) {
            em.createNativeQuery("INSERT INTO groups_scheduler (schedule_id,group_id,group_name,html_head,when_to_publish,user_id,save_date) VALUES (?,?,?,?,?,?,?)")
                .setParameter(1, row.getId()).setParameter(2, row.getGroupId()).setParameter(3, row.getGroupName())
                .setParameter(4, row.getHtmlHead()).setParameter(5, row.getWhenToPublish()).setParameter(6, row.getUserId())
                .setParameter(7, row.getSaveDate()).executeUpdate();
        }
        em.getTransaction().commit();
        em.clear();
        repository = new JpaRepositoryFactory(em).getRepository(GroupSchedulerDtoRepository.class);
        em.getTransaction().begin();
    }

    @Override
    protected List<GroupSchedulerDto> committedRows() {
        em.flush();
        em.getTransaction().commit();
        try (EntityManager reloaded = factory.getObject().createEntityManager()) {
            return reloaded.createQuery("SELECT g FROM GroupSchedulerDto g ORDER BY g.id", GroupSchedulerDto.class).getResultList();
        }
    }

    @Override
    protected void closeRepository() {
        if (em == null) return;
        try {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.getTransaction().begin();
            em.createNativeQuery("DELETE FROM groups_scheduler").executeUpdate();
            em.getTransaction().commit();
        } finally { em.close(); }
    }
}
