package sk.iway.iwcm.editor.approve;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

import sk.iway.iwcm.doc.*;

/** Real EclipseLink repository commits and new-EntityManager reloads, without a production Spring scan. */
@EnabledIfEnvironmentVariable(named = "WEBJET_F077_JDBC_URL",
    matches = "jdbc:mariadb://localhost/f077_test\\?localSocket=/[^?&]+")
class DocApprovalIntegrationTest extends DocApprovalContract {
    private static LocalContainerEntityManagerFactoryBean factory;
    private static TransactionTemplate transactions;

    @BeforeAll
    static void openFactory() throws Exception {
        var source = new DriverManagerDataSource(System.getenv("WEBJET_F077_JDBC_URL"), "root", "");
        try (var connection = source.getConnection(); var statement = connection.createStatement();
                var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "Use a NEW EMPTY disposable f077_test database");
        }
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(DocHistory.class.getName(), DocDetails.class.getName(),
            "sk.iway.iwcm.system.jpa.PageTitleAttributeConverter", "sk.iway.iwcm.system.jpa.XssAttributeConverter",
            "sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter", "sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverterWithSave",
            "sk.iway.iwcm.system.jpa.CommaSeparatedIntegersConverter", "sk.iway.iwcm.users.jpa.UserBasicDtoConverter"));
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "create-tables",
            "eclipselink.cache.shared.default", "false", "eclipselink.target-database",
            "org.eclipse.persistence.platform.database.MySQLPlatform", "jakarta.persistence.validation.mode", "none"));
        factory.afterPropertiesSet();
        factory.getObject().createEntityManager().close();
        String engine = System.getenv().getOrDefault("WEBJET_F077_DB_ENGINE", "MyISAM");
        assertTrue(engine.equals("MyISAM") || engine.equals("InnoDB"), "Only explicit test table engines are allowed");
        try (var connection = source.getConnection(); var statement = connection.createStatement()) {
            for (String table : List.of("documents", "documents_history")) {
                statement.execute("ALTER TABLE " + table + " ENGINE=" + engine);
            }
            try (var tables = statement.executeQuery("SHOW TABLE STATUS")) {
                int count = 0;
                while (tables.next()) {
                    assertEquals(engine, tables.getString("Engine"));
                    count++;
                }
                assertEquals(2, count);
            }
        }
        transactions = new TransactionTemplate(new JpaTransactionManager(factory.getObject()));
    }

    @AfterAll
    static void closeFactory() { if (factory != null) factory.destroy(); }

    @Override protected void openStore() {
        transactions.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(factory.getObject());
            for (DocDetails page : pageFixtures()) {
                em.createNativeQuery("INSERT INTO documents (doc_id,group_id,title,data,available,sync_status) VALUES (?,?,?,?,?,?)")
                    .setParameter(1, page.getDocId()).setParameter(2, page.getGroupId()).setParameter(3, page.getTitle())
                    .setParameter(4, page.getData()).setParameter(5, page.isAvailable()).setParameter(6, page.getSyncStatus()).executeUpdate();
            }
            for (DocHistory row : fixtures()) {
                em.createNativeQuery("INSERT INTO documents_history (history_id,doc_id,group_id,author_id,title,data,awaiting_approve,approved_by,actual,is_delete,publicable,sync_status) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)")
                    .setParameter(1, row.getId()).setParameter(2, row.getDocId()).setParameter(3, row.getGroupId())
                    .setParameter(4, row.getAuthorId()).setParameter(5, row.getTitle()).setParameter(6, row.getData())
                    .setParameter(7, row.getAwaitingApprove()).setParameter(8, row.getApprovedBy()).setParameter(9, row.getActual())
                    .setParameter(10, row.getIsDelete()).setParameter(11, row.getPublicable()).setParameter(12, row.getSyncStatus()).executeUpdate();
            }
        });
        var repositoryFactory = new JpaRepositoryFactory(SharedEntityManagerCreator.createSharedEntityManager(factory.getObject()));
        histories = transactional(DocHistoryRepository.class, repositoryFactory.getRepository(DocHistoryRepository.class));
        documents = transactional(DocDetailsRepository.class, repositoryFactory.getRepository(DocDetailsRepository.class));
    }

    // Programmatic repository factories have no Spring container transaction advice.
    private static <T> T transactional(Class<T> type, T delegate) {
        return type.cast(java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) ->
            transactions.execute(status -> {
                try { return method.invoke(delegate, args); }
                catch (java.lang.reflect.InvocationTargetException ex) {
                    if (ex.getCause() instanceof RuntimeException runtime) throw runtime;
                    throw new IllegalStateException(ex.getCause());
                } catch (ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
            })));
    }

    @Override protected void closeStore() {
        if (factory == null) return;
        transactions.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(factory.getObject());
            em.createNativeQuery("DELETE FROM documents_history").executeUpdate();
            em.createNativeQuery("DELETE FROM documents").executeUpdate();
        });
    }

    @Override protected List<DocHistory> historyRows() {
        try (EntityManager em = factory.getObject().createEntityManager()) {
            return em.createQuery("SELECT h FROM DocHistory h ORDER BY h.id", DocHistory.class).getResultList();
        }
    }

    @Override protected List<DocDetails> documentRows() {
        try (EntityManager em = factory.getObject().createEntityManager()) {
            return em.createQuery("SELECT d FROM DocDetails d ORDER BY d.id", DocDetails.class).getResultList();
        }
    }

    @Override protected void replace(DocHistory history) { histories.saveAndFlush(history); }

    /** Rejection's final state change cannot be applied twice from the same stale snapshot. */
    @Test
    void onlyOnePendingRejectionWins() {
        DocHistory snapshot = target();
        assertEquals(1, histories.updatePendingApprovalState(snapshot, "", 42));
        assertEquals(0, histories.updatePendingApprovalState(snapshot, "", 84));
        assertEquals("", target().getAwaitingApprove());
        assertEquals(42, target().getDisapprovedBy());
        assertEquals(0, histories.deletePendingApproval(snapshot));
        assertEquals(2, historyRows().size());
    }
}
