package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.*;
import java.util.*;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.rest.*;

/**
 * Tests recovery permissions and historical media locations in a new, empty MariaDB database.
 * A distinct persistence unit keeps EclipseLink from reusing another suite's mappings for this schema.
 */
@EnabledIfEnvironmentVariable(named = "WEBJET_F103_JDBC_URL",
    matches = "jdbc:mariadb://localhost/f103_test\\?localSocket=/[^?&]+")
class RecoverTargetIntegrationTest extends RecoverTargetContract {
    private static LocalContainerEntityManagerFactoryBean factory;
    private static DriverManagerDataSource source;
    private static TransactionTemplate transactions;

    @BeforeAll
    static void openFactory() throws Exception {
        source = new DriverManagerDataSource(System.getenv("WEBJET_F103_JDBC_URL"), "root", "");
        try (var connection = source.getConnection(); var statement = connection.createStatement(); var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "Use a NEW EMPTY disposable f103_test database");
        }
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setPersistenceUnitName(RecoverTargetIntegrationTest.class.getName());
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(DocDetails.class.getName(), DocHistory.class.getName(), GroupSchedulerDto.class.getName(),
            "sk.iway.iwcm.system.jpa.PageTitleAttributeConverter", "sk.iway.iwcm.system.jpa.XssAttributeConverter",
            "sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter", "sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverterWithSave",
            "sk.iway.iwcm.system.jpa.CommaSeparatedIntegersConverter", "sk.iway.iwcm.users.jpa.UserBasicDtoConverter"));
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "create-tables",
            "eclipselink.cache.shared.default", "false", "eclipselink.target-database",
            "org.eclipse.persistence.platform.database.MySQLPlatform", "jakarta.persistence.validation.mode", "none"));
        factory.afterPropertiesSet();
        factory.getObject().createEntityManager().close();
        transactions = new TransactionTemplate(new JpaTransactionManager(factory.getObject()));
        execute("CREATE TABLE groups (group_id INT PRIMARY KEY, parent_group_id INT, full_path VARCHAR(128), group_name VARCHAR(64), domain_name VARCHAR(128))");
        for (String table : List.of("documents", "documents_history", "groups_scheduler", "groups")) execute("ALTER TABLE " + table + " ENGINE=MyISAM");
    }

    @AfterAll
    static void closeFactory() { if (factory != null) factory.destroy(); }

    /**
     * Folder history skips pending and rejected moves and returns the newest eligible parent first.
     * With no published page revision, cleanup falls back to the last location before a rejected move.
     */
    @Test
    void mediaCleanupIgnoresUnappliedMoves() {
        execute("UPDATE groups_scheduler SET group_id=44, disapproved_by=57 WHERE schedule_id=900");
        execute("UPDATE groups_scheduler SET when_to_publish=NULL, awaiting_approve=',57,' WHERE schedule_id=901");
        var parents = schedules.findParentsForRecovery(List.of(44));
        assertEquals(List.of(22, 66), parents.stream().map(GroupSchedulerDtoRepository.GroupParent::getParentGroupId).toList());

        // A page without a published version falls back to the latest usable revision.
        execute("UPDATE documents_history SET actual=0 WHERE history_id=7");
        execute("UPDATE documents_history SET group_id=66, disapproved_by=57 WHERE history_id=8");
        var locations = histories.findGroupsBeforeTrash(Set.of(11));
        assertEquals(1, locations.size());
        assertEquals(101, locations.get(0).getDocId());
        assertEquals(22, locations.get(0).getGroupId());
    }

    @Override protected void openStore() {
        for (DocDetails row : initialPages()) execute("INSERT INTO documents (doc_id,group_id,title,data,available,virtual_path,sync_status) VALUES (?,?,?,?,?,?,?)",
            row.getDocId(), row.getGroupId(), row.getTitle(), row.getData(), row.isAvailable(), row.getVirtualPath(), 1);
        for (DocHistory row : initialHistories()) execute("INSERT INTO documents_history (history_id,doc_id,group_id,title,data,available,actual,save_date,author_id,virtual_path,sync_status) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
            row.getId(), row.getDocId(), row.getGroupId(), row.getTitle(), row.getData(), row.isAvailable(), row.getActual(), row.getSaveDate(), row.getAuthorId(), row.getVirtualPath(), 1);
        for (GroupDetails row : initialGroups()) execute("INSERT INTO groups VALUES (?,?,?,?,?)", row.getGroupId(), row.getParentGroupId(), row.getFullPath(), row.getGroupName(), row.getDomainName());
        for (GroupSchedulerDto row : initialSchedules()) execute("INSERT INTO groups_scheduler (schedule_id,group_id,parent_group_id,save_date,when_to_publish) VALUES (?,?,?,?,?)",
            row.getId(), row.getGroupId(), row.getParentGroupId(), row.getSaveDate(), row.getWhenToPublish());
        var repositories = new JpaRepositoryFactory(SharedEntityManagerCreator.createSharedEntityManager(factory.getObject()));
        documents = observedRepository(DocDetailsRepository.class, repositories.getRepository(DocDetailsRepository.class));
        histories = observedRepository(DocHistoryRepository.class, repositories.getRepository(DocHistoryRepository.class));
        schedules = observedRepository(GroupSchedulerDtoRepository.class, repositories.getRepository(GroupSchedulerDtoRepository.class));
        // No real default pool is initialized. Only production SimpleQuery gets this private connection.
        sqlConnection = source::getConnection;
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
        for (String table : List.of("documents_history", "documents", "groups_scheduler", "groups")) execute("DELETE FROM " + table);
    }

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
    @Override protected List<GroupSchedulerDto> schedulerRows() {
        try (EntityManager em = factory.getObject().createEntityManager()) {
            return em.createQuery("SELECT g FROM GroupSchedulerDto g ORDER BY g.id", GroupSchedulerDto.class).getResultList();
        }
    }
    @Override protected List<GroupDetails> groupRows() {
        List<GroupDetails> result = new ArrayList<>();
        try (var connection = source.getConnection(); var statement = connection.createStatement(); var rows = statement.executeQuery("SELECT * FROM groups ORDER BY group_id")) {
            while (rows.next()) result.add(folder(rows.getInt("group_id"), rows.getInt("parent_group_id"), rows.getString("full_path")));
            return result;
        } catch (SQLException ex) { throw new IllegalStateException(ex); }
    }

    @Override protected void fixture(String change) {
        switch (change) {
            case "missing-page" -> execute("DELETE FROM documents WHERE doc_id=101");
            case "missing-folder" -> execute("DELETE FROM groups WHERE group_id=44");
            case "no-history" -> execute("DELETE FROM documents_history WHERE doc_id=101");
            case "missing-target" -> execute("DELETE FROM groups WHERE group_id=22");
            case "own-latest" -> execute("DELETE FROM documents_history WHERE history_id=7");
            case "non-trash" -> execute("UPDATE documents SET group_id=66 WHERE doc_id=101");
            case "no-folder-history" -> execute("DELETE FROM groups_scheduler WHERE group_id=44");
            case "missing-parent" -> execute("UPDATE groups_scheduler SET parent_group_id=999 WHERE schedule_id=7");
            case "trash-parent" -> execute("UPDATE groups_scheduler SET parent_group_id=11 WHERE schedule_id=7");
            case "root-parent" -> execute("UPDATE groups_scheduler SET parent_group_id=0 WHERE schedule_id=7");
            default -> throw new AssertionError(change);
        }
    }

    /** All columns of all own rows, via separate connections after repository commits and fresh JPA reads. */
    @Override protected Map<String, String> snapshot() {
        Map<String, String> result = new LinkedHashMap<>();
        for (String[] table : new String[][] {{"documents","doc_id","d"}, {"documents_history","history_id","h"},
                {"groups","group_id","g"}, {"groups_scheduler","schedule_id","s"}}) {
            try (var connection = source.getConnection(); var statement = connection.createStatement();
                    var rows = statement.executeQuery("SELECT * FROM " + table[0] + " ORDER BY " + table[1])) {
                while (rows.next()) {
                    List<String> values = new ArrayList<>();
                    for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) values.add(rows.getString(i));
                    result.put(table[2] + rows.getInt(table[1]), values.toString());
                }
            } catch (SQLException ex) { throw new IllegalStateException(ex); }
        }
        return result;
    }

    private static void execute(String sql, Object... args) {
        try (var connection = source.getConnection(); var statement = connection.prepareStatement(sql)) {
            connection.setAutoCommit(false);
            for (int i = 0; i < args.length; i++) statement.setObject(i+1, args[i]);
            statement.executeUpdate(); connection.commit();
        } catch (SQLException ex) { throw new IllegalStateException(ex); }
    }
}
