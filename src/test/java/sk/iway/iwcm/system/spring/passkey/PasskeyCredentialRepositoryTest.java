package sk.iway.iwcm.system.spring.passkey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.system.spring.BaseJpaDBConfig;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Verifies the precision of passkey timestamps in the SQL Server schema. */
class PasskeyCredentialRepositoryTest extends BaseWebjetTest {

    /** Both fields must preserve milliseconds that SQL Server's legacy DATETIME would round. */
    @Test
    void sqlServerPreservesCreatedAndLastUsed() {
        DBPool.getInstance();
        assumeTrue(Constants.DB_TYPE == Constants.DB_MSSQL);
        LocalContainerEntityManagerFactoryBean factory = new BaseJpaDBConfig().getEntityManager(
            "iwcm", new String[] { PasskeyCredentialEntity.class.getPackageName() });
        factory.setPersistenceUnitName("passkey-autotest-" + UUID.randomUUID());
        factory.afterPropertiesSet();
        try (EntityManager manager = factory.getObject().createEntityManager()) {
            PasskeyCredentialRepository repository = new JpaRepositoryFactory(manager).getRepository(PasskeyCredentialRepository.class);
            PasskeyCredentialEntity credential = new PasskeyCredentialEntity();
            credential.setCredentialId(UUID.randomUUID().toString());
            credential.setUserId(-91001L);
            credential.setLabel("Test passkey");
            credential.setPublicKey("test");
            credential.setUvInitialized(false);
            credential.setBackupEligible(false);
            credential.setBackupState(false);
            Instant created = Instant.parse("2026-10-25T00:15:00.318Z");
            Instant lastUsed = Instant.parse("2026-10-25T01:15:00.319Z");
            credential.setCreated(created);
            credential.setLastUsed(lastUsed);

            manager.getTransaction().begin();
            try {
                repository.saveAndFlush(credential);
                manager.clear();
                factory.getObject().getCache().evict(PasskeyCredentialEntity.class, credential.getId());
                PasskeyCredentialEntity reloaded = repository.findById(credential.getId()).orElseThrow();
                assertEquals(created, reloaded.getCreated());
                assertEquals(lastUsed, reloaded.getLastUsed());
            } finally {
                manager.getTransaction().rollback();
            }
        } finally {
            factory.destroy();
        }
    }
}
