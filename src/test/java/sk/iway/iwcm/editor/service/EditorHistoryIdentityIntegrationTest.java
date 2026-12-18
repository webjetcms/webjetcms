package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.sql.*;
import java.util.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;
import sk.iway.iwcm.doc.*;

/** Real history repositories, mapper and mapping SQL against committed disposable MariaDB fixtures. */
@EnabledIfEnvironmentVariable(named = "WEBJET_F075_JDBC_URL",
    matches = "jdbc:mariadb://localhost/f075_test\\?localSocket=/[^?&]+")
class EditorHistoryIdentityIntegrationTest extends EditorHistoryIdentityContract {
    private static LocalContainerEntityManagerFactoryBean factory;
    private static DriverManagerDataSource source;
    private static TransactionTemplate transactions;

    @BeforeAll static void openFactory() throws Exception {
        source = new DriverManagerDataSource(System.getenv("WEBJET_F075_JDBC_URL"), "root", "");
        try (var connection = source.getConnection(); var statement = connection.createStatement(); var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "Use a NEW EMPTY disposable f075_test database");
        }
        factory = new LocalContainerEntityManagerFactoryBean(); factory.setDataSource(source);
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(DocDetails.class.getName(), DocHistory.class.getName(),
            "sk.iway.iwcm.system.jpa.PageTitleAttributeConverter", "sk.iway.iwcm.system.jpa.XssAttributeConverter",
            "sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter", "sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverterWithSave",
            "sk.iway.iwcm.system.jpa.CommaSeparatedIntegersConverter", "sk.iway.iwcm.users.jpa.UserBasicDtoConverter"));
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "create-tables",
            "eclipselink.cache.shared.default", "false", "eclipselink.target-database",
            "org.eclipse.persistence.platform.database.MySQLPlatform", "jakarta.persistence.validation.mode", "none"));
        factory.afterPropertiesSet(); factory.getObject().createEntityManager().close();
        transactions = new TransactionTemplate(new JpaTransactionManager(factory.getObject()));
        execute("CREATE TABLE multigroup_mapping (doc_id INT PRIMARY KEY, master_id INT, redirect BOOLEAN)");
    }
    @AfterAll static void closeFactory() { if (factory != null) factory.destroy(); }

    @Override protected void openStore() {
        try (var connection = source.getConnection()) {
            connection.setAutoCommit(false);
            for (DocDetails row : initialPages()) insert(connection,
                "INSERT INTO documents (doc_id,group_id,title,data,virtual_path,sort_priority) VALUES (?,?,?,?,?,?)",
                row.getDocId(), row.getGroupId(), row.getTitle(), row.getData(), row.getVirtualPath(), row.getSortPriority());
            for (DocHistory row : initialHistories()) insert(connection,
                "INSERT INTO documents_history (history_id,doc_id,group_id,title,data,virtual_path,save_date,author_id,actual) VALUES (?,?,?,?,?,?,?,?,?)",
                row.getId(), row.getDocId(), row.getGroupId(), row.getTitle(), row.getData(), row.getVirtualPath(), row.getSaveDate(), row.getAuthorId(), false);
            for (MultigroupMapping row : initialMappings()) insert(connection,
                "INSERT INTO multigroup_mapping VALUES (?,?,?)", row.getDocId(), row.getMasterId(), false);
            connection.commit();
        } catch (SQLException ex) { throw new IllegalStateException(ex); }
        var repositories = new JpaRepositoryFactory(SharedEntityManagerCreator.createSharedEntityManager(factory.getObject()));
        documents = observed(DocDetailsRepository.class, repositories.getRepository(DocDetailsRepository.class));
        histories = observed(DocHistoryRepository.class, repositories.getRepository(DocHistoryRepository.class));
        sqlConnection = source::getConnection;
    }
    private static <T> T observed(Class<T> type, T delegate) {
        T transactional = type.cast(java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) ->
            transactions.execute(status -> {
                try { return method.invoke(delegate, args); }
                catch (java.lang.reflect.InvocationTargetException ex) {
                    if (ex.getCause() instanceof RuntimeException runtime) throw runtime;
                    throw new IllegalStateException(ex.getCause());
                } catch (ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
            })));
        return mock(type, org.mockito.AdditionalAnswers.delegatesTo(transactional));
    }
    @Override protected void closeStore() {
        if (factory != null) for (String table : List.of("documents_history", "documents", "multigroup_mapping")) execute("DELETE FROM " + table);
    }
    @Override protected DocDetails pageById(int id) {
        try (EntityManager em = factory.getObject().createEntityManager()) { return em.find(DocDetails.class, (long) id); }
    }
    @Override protected void removePage(int id) { execute("DELETE FROM documents WHERE doc_id=?", id); }
    @Override protected void configureMappings(org.mockito.MockedStatic<MultigroupMappingDB> mappingCalls) {
        mappingCalls.when(() -> MultigroupMappingDB.getMasterDocId(anyInt())).thenCallRealMethod();
        mappingCalls.when(() -> MultigroupMappingDB.getSlaveMappings(anyInt())).thenCallRealMethod();
    }
    @Override protected Map<String, String> snapshot() {
        Map<String, String> result = new LinkedHashMap<>();
        for (String[] table : new String[][] {{"documents","doc_id","d"}, {"documents_history","history_id","h"}, {"multigroup_mapping","doc_id","m"}}) {
            try (var connection = source.getConnection(); var statement = connection.createStatement(); var rs = statement.executeQuery("SELECT * FROM " + table[0] + " ORDER BY " + table[1])) {
                while (rs.next()) {
                    List<String> values = new ArrayList<>();
                    for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) values.add(rs.getString(i));
                    result.put(table[2]+rs.getInt(table[1]), values.toString());
                }
            } catch (SQLException ex) { throw new IllegalStateException(ex); }
        }
        return result;
    }
    private static void insert(Connection connection, String sql, Object... args) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) statement.setObject(i+1,args[i]); statement.executeUpdate();
        }
    }
    private static void execute(String sql, Object... args) {
        try (var connection = source.getConnection(); var statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) statement.setObject(i+1,args[i]); statement.executeUpdate();
        } catch (SQLException ex) { throw new IllegalStateException(ex); }
    }
}
