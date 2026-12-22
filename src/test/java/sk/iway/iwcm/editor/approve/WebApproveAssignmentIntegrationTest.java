package sk.iway.iwcm.editor.approve;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;
import sk.iway.iwcm.doc.*;

/**
 * Tests approval assignments and visibility against committed data in a new, empty MariaDB database.
 * A distinct persistence unit isolates the EclipseLink mappings from other test suites.
 * Validating the history repository's Trash query requires both {@link DocDetails} and {@link DocHistory}.
 */
@EnabledIfEnvironmentVariable(named = "WEBJET_F076_JDBC_URL",
    matches = "jdbc:mariadb://localhost/f076_test\\?localSocket=/[^?&]+")
class WebApproveAssignmentIntegrationTest extends WebApproveAssignmentContract {
    private static LocalContainerEntityManagerFactoryBean factory;
    private static DriverManagerDataSource source;
    private static TransactionTemplate transactions;

    @BeforeAll static void openFactory() throws Exception {
        source = new DriverManagerDataSource(System.getenv("WEBJET_F076_JDBC_URL"), "root", "");
        try (var connection = source.getConnection(); var statement = connection.createStatement(); var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "Use a NEW EMPTY disposable f076_test database");
        }
        factory = new LocalContainerEntityManagerFactoryBean(); factory.setDataSource(source);
        factory.setPersistenceUnitName(WebApproveAssignmentIntegrationTest.class.getName());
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
    }
    @AfterAll static void closeFactory() { if (factory != null) factory.destroy(); }

    @Override protected void openStore() {
        try (var connection = source.getConnection()) {
            connection.setAutoCommit(false);
            for (DocHistory row : fixtures()) {
                try (var insert = connection.prepareStatement("INSERT INTO documents_history "
                        + "(history_id,doc_id,group_id,title,data,awaiting_approve,save_date,author_id,virtual_path) VALUES (?,?,?,?,?,?,?,?,?)")) {
                    Object[] values = {row.getId(), row.getDocId(), row.getGroupId(), row.getTitle(), row.getData(),
                        row.getAwaitingApprove(), row.getSaveDate(), row.getAuthorId(), row.getVirtualPath()};
                    for (int i = 0; i < values.length; i++) insert.setObject(i+1, values[i]);
                    insert.executeUpdate();
                }
            }
            connection.commit();
        } catch (SQLException ex) { throw new IllegalStateException(ex); }
        var repositories = new JpaRepositoryFactory(SharedEntityManagerCreator.createSharedEntityManager(factory.getObject()));
        var delegate = repositories.getRepository(DocHistoryRepository.class);
        var transactional = (DocHistoryRepository) java.lang.reflect.Proxy.newProxyInstance(DocHistoryRepository.class.getClassLoader(),
            new Class<?>[] {DocHistoryRepository.class}, (proxy, method, args) -> transactions.execute(status -> {
                try { return method.invoke(delegate, args); }
                catch (java.lang.reflect.InvocationTargetException ex) {
                    if (ex.getCause() instanceof RuntimeException runtime) throw runtime;
                    throw new IllegalStateException(ex.getCause());
                } catch (ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
            }));
        histories = mock(DocHistoryRepository.class, org.mockito.AdditionalAnswers.delegatesTo(transactional));
        sqlConnection = source::getConnection;
    }
    @Override protected void closeStore() {
        if (factory == null) return;
        try (var connection = source.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM documents_history");
        } catch (SQLException ex) { throw new IllegalStateException(ex); }
    }
    @Override protected Map<String, String> snapshot() {
        Map<String, String> state = new LinkedHashMap<>();
        try (var connection = source.getConnection(); var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT * FROM documents_history ORDER BY history_id")) {
            while (rows.next()) {
                List<String> columns = new ArrayList<>();
                for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) columns.add(rows.getString(i));
                state.put("h"+rows.getLong("history_id"), columns.toString());
            }
        } catch (SQLException ex) { throw new IllegalStateException(ex); }
        return state;
    }
}
