package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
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

/** Real editor writes, repository commits and fresh reads in a new empty disposable MariaDB schema. */
@EnabledIfEnvironmentVariable(named = "WEBJET_F078_JDBC_URL",
    matches = "jdbc:mariadb://localhost/f078_test\\?localSocket=/[^?&]+")
class EditorImmediateApprovalIntegrationTest extends EditorImmediateApprovalContract {
    private static LocalContainerEntityManagerFactoryBean factory;
    private static DriverManagerDataSource source;
    private static TransactionTemplate transactions;

    @BeforeAll
    static void openFactory() throws Exception {
        source = new DriverManagerDataSource(System.getenv("WEBJET_F078_JDBC_URL"), "root", "");
        try (var connection = source.getConnection(); var statement = connection.createStatement(); var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "Use a NEW EMPTY disposable f078_test database");
        }
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(DocDetails.class.getName(), DocHistory.class.getName(),
            "sk.iway.iwcm.system.jpa.PageTitleAttributeConverter", "sk.iway.iwcm.system.jpa.XssAttributeConverter",
            "sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter", "sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverterWithSave",
            "sk.iway.iwcm.system.jpa.CommaSeparatedIntegersConverter", "sk.iway.iwcm.users.jpa.UserBasicDtoConverter"));
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "create-tables",
            "eclipselink.cache.shared.default", "false", "eclipselink.target-database",
            "org.eclipse.persistence.platform.database.MySQLPlatform", "jakarta.persistence.validation.mode", "none"));
        factory.afterPropertiesSet();
        factory.getObject().createEntityManager().close();
        try (var connection = source.getConnection(); var statement = connection.createStatement()) {
            for (String table : List.of("documents", "documents_history")) statement.execute("ALTER TABLE " + table + " ENGINE=MyISAM");
        }
        transactions = new TransactionTemplate(new JpaTransactionManager(factory.getObject()));
    }

    @AfterAll
    static void closeFactory() { if (factory != null) factory.destroy(); }

    @Override protected void openStore() {
        transactions.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(factory.getObject());
            for (DocDetails page : List.of(page(101, 22), page(202, 33))) {
                em.createNativeQuery("INSERT INTO documents (doc_id,group_id,title,data,available,sync_status) VALUES (?,?,?,?,?,?)")
                    .setParameter(1, page.getDocId()).setParameter(2, page.getGroupId()).setParameter(3, page.getTitle())
                    .setParameter(4, page.getData()).setParameter(5, page.isAvailable()).setParameter(6, 1).executeUpdate();
            }
            for (DocHistory history : List.of(history(7, 101), history(8, 202))) {
                em.createNativeQuery("INSERT INTO documents_history (history_id,doc_id,group_id,author_id,title,data,awaiting_approve,approved_by,actual,available,is_delete,publicable,sync_status) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)")
                    .setParameter(1, history.getId()).setParameter(2, history.getDocId()).setParameter(3, history.getGroupId())
                    .setParameter(4, history.getAuthorId()).setParameter(5, history.getTitle()).setParameter(6, history.getData())
                    .setParameter(7, history.getAwaitingApprove()).setParameter(8, -1).setParameter(9, false)
                    .setParameter(10, false).setParameter(11, false).setParameter(12, false).setParameter(13, 1).executeUpdate();
            }
        });
        var repositories = new JpaRepositoryFactory(SharedEntityManagerCreator.createSharedEntityManager(factory.getObject()));
        documents = observedRepository(DocDetailsRepository.class, repositories.getRepository(DocDetailsRepository.class));
        histories = observedRepository(DocHistoryRepository.class, repositories.getRepository(DocHistoryRepository.class));
    }

    private static <T> T observedRepository(Class<T> type, T delegate) {
        T transactional = type.cast(java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) ->
            transactions.execute(status -> {
                try { return method.invoke(delegate, args); }
                catch (java.lang.reflect.InvocationTargetException ex) {
                    if (ex.getCause() instanceof RuntimeException runtime) throw runtime;
                    throw new IllegalStateException(ex.getCause());
                } catch (ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
            })));
        return org.mockito.Mockito.mock(type, org.mockito.AdditionalAnswers.delegatesTo(transactional));
    }

    @Override protected void closeStore() {
        if (factory == null) return;
        transactions.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(factory.getObject());
            em.createNativeQuery("DELETE FROM documents_history").executeUpdate();
            em.createNativeQuery("DELETE FROM documents").executeUpdate();
        });
    }

    @Override protected void removePage(int id) { documents.deleteById((long) id); }

    @Override protected List<DocDetails> pages() {
        try (EntityManager em = factory.getObject().createEntityManager()) {
            return em.createQuery("SELECT d FROM DocDetails d ORDER BY d.id", DocDetails.class).getResultList();
        }
    }

    @Override protected List<DocHistory> historyRows() {
        try (EntityManager em = factory.getObject().createEntityManager()) {
            return em.createQuery("SELECT h FROM DocHistory h ORDER BY h.id", DocHistory.class).getResultList();
        }
    }

    /** Compare every persisted column, independently of JPA entity projections and their caches. */
    @Override protected Map<String, String> snapshot() {
        Map<String, String> result = new LinkedHashMap<>();
        try (var connection = source.getConnection(); var statement = connection.createStatement()) {
            for (String table : List.of("documents", "documents_history")) {
                String id = table.equals("documents") ? "doc_id" : "history_id";
                try (var rows = statement.executeQuery("SELECT * FROM " + table + " ORDER BY " + id)) {
                    while (rows.next()) {
                        List<String> values = new ArrayList<>();
                        for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) values.add(rows.getString(i));
                        result.put((table.equals("documents") ? "d" : "h") + rows.getInt(id), values.toString());
                    }
                }
            }
            return result;
        } catch (java.sql.SQLException ex) { throw new IllegalStateException(ex); }
    }
}
