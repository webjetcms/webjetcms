package sk.iway.iwcm.dmail.rest;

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

import sk.iway.iwcm.components.users.userdetail.UserDetailsEntity;
import sk.iway.iwcm.dmail.jpa.CampaingsEntity;
import sk.iway.iwcm.dmail.jpa.CampaingsRepository;
import sk.iway.iwcm.dmail.jpa.EmailsEntity;
import sk.iway.iwcm.dmail.jpa.EmailsRepository;

/**
 * Real repository writes, commit and reload in a fresh disposable MariaDB schema.
 * Request/domain/identity, user lookup, audit and events are test doubles; no login or delivery.
 */
@EnabledIfEnvironmentVariable(named = "WEBJET_F095_JDBC_URL",
    matches = "jdbc:mariadb://(127\\.0\\.0\\.1:[0-9]+/f095_test|localhost/f095_test\\?localSocket=/[^?&]+)")
class EmailsCampaignScopeIntegrationTest extends EmailsCampaignScopeContract {
    private static LocalContainerEntityManagerFactoryBean factory;
    private EntityManager em;

    @BeforeAll
    static void openFactory() throws Exception {
        var source = new DriverManagerDataSource(System.getenv("WEBJET_F095_JDBC_URL"),
            System.getenv().getOrDefault("WEBJET_F095_JDBC_USER", "root"),
            System.getenv().getOrDefault("WEBJET_F095_JDBC_PASSWORD", ""));
        try (var connection = source.getConnection(); var statement = connection.createStatement();
                var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "Use a new empty disposable f095_test schema");
        }
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(CampaingsEntity.class.getName(),
            EmailsEntity.class.getName(), UserDetailsEntity.class.getName()));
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
    void openRepositories() {
        em = factory.getObject().createEntityManager();
        em.getTransaction().begin();
        for (int id : new int[] {11, 12, 13}) {
            int domain = id == 11 ? 3 : id == 12 ? 4 : 1;
            em.createNativeQuery("INSERT INTO emails_campain (emails_campain_id, domain_id, subject, url, sender_name, sender_email, user_groups, created_by_user_id) VALUES (?, ?, ?, ?, ?, ?, '', 987)")
                .setParameter(1, id).setParameter(2, domain).setParameter(3, "Subject " + id).setParameter(4, "/dummy/" + id)
                .setParameter(5, "Sender " + id).setParameter(6, "sender" + id + "@example.invalid").executeUpdate();
        }
        // Dummy users exist only to satisfy the real recipient_user_id relationship.
        em.createNativeQuery("INSERT INTO users (user_id) VALUES (-1),(52)").executeUpdate();
        em.createNativeQuery("INSERT INTO emails (email_id, campain_id, domain_id, recipient_user_id, recipient_email, disabled) VALUES"
            + " (7,11,3,-1,'existing7@example.invalid',1), (8,-41,3,52,'existing8@example.invalid',1), (9,-987,3,52,'existing9@example.invalid',1)").executeUpdate();
        em.getTransaction().commit();
        em.clear();
        var repos = new JpaRepositoryFactory(em);
        emails = repos.getRepository(EmailsRepository.class);
        camps = repos.getRepository(CampaingsRepository.class);
        em.getTransaction().begin();
    }

    @Override
    List<EmailsEntity> committedRows() {
        em.flush();
        em.getTransaction().commit();
        try (EntityManager reloaded = factory.getObject().createEntityManager()) {
            assertEquals(2L, reloaded.createQuery("SELECT COUNT(u) FROM UserDetailsEntity u", Long.class).getSingleResult());
            return reloaded.createQuery("SELECT e FROM EmailsEntity e ORDER BY e.id", EmailsEntity.class).getResultList();
        }
    }

    @Override
    String committedGroups(long id) {
        try (EntityManager reloaded = factory.getObject().createEntityManager()) {
            return reloaded.find(CampaingsEntity.class, id).getUserGroupsIds();
        }
    }

    @Override
    void assertNoWrites() {
        // Commit/reload assertions inherited from the contract prove unchanged rows and group fields.
        audit.verifyNoInteractions();
        auditValues.verifyNoInteractions();
    }

    @Override
    void closeRepositories() {
        if (em == null) return;
        try {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.getTransaction().begin();
            em.createNativeQuery("DELETE FROM emails").executeUpdate();
            em.createNativeQuery("DELETE FROM emails_campain").executeUpdate();
            em.createNativeQuery("DELETE FROM users").executeUpdate();
            em.getTransaction().commit();
        } finally { em.close(); }
    }
}
