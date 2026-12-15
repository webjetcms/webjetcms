package sk.iway.iwcm.rag.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.rag.RagIndexAction;
import sk.iway.iwcm.rag.service.RagEntityType;
import sk.iway.iwcm.system.jpa.WebJETPersistenceProvider;
import sk.iway.iwcm.system.jpa.XssAttributeConverter;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Verifies generated queue IDs through the repository and configured WebJET database. */
class IndexQueueRepositoryTest extends BaseWebjetTest {
    private static LocalContainerEntityManagerFactoryBean factory;

    @BeforeAll
    static void initializePersistence() {
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setPersistenceUnitName("index-queue-autotest-" + UUID.randomUUID());
        factory.setPersistenceProvider(new WebJETPersistenceProvider());
        factory.setDataSource(DBPool.getInstance().getDataSource("iwcm"));
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(IndexQueueEntity.class.getName(), XssAttributeConverter.class.getName()));
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "none",
            "eclipselink.session.customizer", "sk.iway.webjet.v9.JpaSessionCustomizer",
            "eclipselink.logging.level", "WARNING"));
        factory.afterPropertiesSet();
    }

    @AfterAll
    static void closePersistence() {
        if (factory != null) factory.destroy();
    }

    /** Inserts a queue batch without assigned IDs and reloads its generated IDs and source data. */
    @ParameterizedTest
    @EnumSource(RagEntityType.class)
    void generatesDistinctIdsAndReloadsQueuedSources(RagEntityType entityType) {
        EntityManager manager = factory.getObject().createEntityManager();
        try {
            manager.getTransaction().begin();
            IndexQueueRepository repository = new JpaRepositoryFactory(manager).getRepository(IndexQueueRepository.class);
            long entityId = ThreadLocalRandom.current().nextInt(1_000_000, Integer.MAX_VALUE - 1);
            if (entityType == RagEntityType.MARKDOWN) entityId += Integer.MAX_VALUE;
            List<IndexQueueEntity> entries = List.of(queueItem(entityType, entityId), queueItem(entityType, entityId + 1));

            repository.saveAllAndFlush(entries);
            assertEquals(entries.size(), entries.stream().map(IndexQueueEntity::getId).distinct().count());
            for (IndexQueueEntity entry : entries) {
                assertNotNull(entry.getId());
                assertTrue(entry.getId() > 0);
            }
            manager.clear();
            for (IndexQueueEntity entry : entries) {
                factory.getObject().getCache().evict(IndexQueueEntity.class, entry.getId());
                IndexQueueEntity loaded = repository.findById(entry.getId()).orElseThrow();
                assertEquals(entry.getEntityId(), loaded.getEntityId());
                assertEquals(entityType, loaded.getEntityType());
                assertEquals(entry.getSourcePath(), loaded.getSourcePath());
                assertEquals(RagIndexAction.INDEX, loaded.getAction());
                assertEquals(1, loaded.getDomainId());
            }
        } finally {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            manager.close();
        }
    }

    private static IndexQueueEntity queueItem(RagEntityType entityType, long entityId) {
        IndexQueueEntity entry = new IndexQueueEntity();
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setSourcePath(entityType == RagEntityType.MARKDOWN ? "/Docs/autotest-" + entityId + ".md" : null);
        entry.setAction(RagIndexAction.INDEX);
        entry.setDomainId(1);
        entry.setCreateDate(new Date());
        return entry;
    }
}
