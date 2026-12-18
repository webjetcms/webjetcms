package sk.iway.iwcm.editor.service;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

import sk.iway.iwcm.doc.DocDetails;

/** Committed EclipseLink page adapters and isolated JDBC fixtures; no default pool or package scan. */
@EnabledIfEnvironmentVariable(named = "WEBJET_F011_JDBC_URL",
    matches = "jdbc:mariadb://localhost/f011_test\\?localSocket=/[^?&]+")
class MultigroupNewTargetIntegrationTest extends MultigroupNewTargetContract {
    private static DriverManagerDataSource source;
    private static LocalContainerEntityManagerFactoryBean factory;
    private static TransactionTemplate transactions;

    @BeforeAll
    static void openFactory() throws Exception {
        source = new DriverManagerDataSource(System.getenv("WEBJET_F011_JDBC_URL"), "root", "");
        try (var connection = source.getConnection(); var statement = connection.createStatement(); var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "Use a NEW EMPTY disposable f011_test database");
        }
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(DocDetails.class.getName(),
            "sk.iway.iwcm.system.jpa.PageTitleAttributeConverter", "sk.iway.iwcm.system.jpa.XssAttributeConverter",
            "sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter", "sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverterWithSave",
            "sk.iway.iwcm.system.jpa.CommaSeparatedIntegersConverter", "sk.iway.iwcm.users.jpa.UserBasicDtoConverter"));
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "create-tables",
            "eclipselink.cache.shared.default", "false", "eclipselink.target-database",
            "org.eclipse.persistence.platform.database.MySQLPlatform", "jakarta.persistence.validation.mode", "none"));
        factory.afterPropertiesSet();
        factory.getObject().createEntityManager().close();
        transactions = new TransactionTemplate(new JpaTransactionManager(factory.getObject()));
        execute("CREATE TABLE f011_mapping (doc_id INT PRIMARY KEY, master_id INT, redirect BOOLEAN)");
        execute("CREATE TABLE f011_groups (group_id INT PRIMARY KEY, default_doc_id INT)");
        execute("CREATE TABLE f011_attrs (doc_id INT PRIMARY KEY, value VARCHAR(64))");
    }

    @AfterAll
    static void closeFactory() { if (factory != null) factory.destroy(); }

    @Override protected void openStore() {
        for (int[] item : new int[][] {{101,11}, {201,33}, {202,44}, {303,22}, {404,44}, {405,44}}) {
            DocDetails page = page(item[0], item[1]);
            execute("INSERT INTO documents (doc_id,group_id,title,data,virtual_path,external_link,sync_status) VALUES (?,?,?,?,?,?,?)",
                page.getDocId(), page.getGroupId(), page.getTitle(), page.getData(), page.getVirtualPath(), "", 1);
            execute("INSERT INTO f011_attrs VALUES (?,?)", page.getDocId(), "dummy-attrs");
        }
        addMapping(201, 101, false); addMapping(202, 101, false); addMapping(405, 404, false);
        for (int[] item : new int[][] {{11,101}, {22,303}, {23,0}, {33,201}, {44,202}}) execute("INSERT INTO f011_groups VALUES (?,?)", item[0], item[1]);
    }

    @Override protected void closeStore() {
        for (String table : List.of("f011_mapping", "f011_attrs", "f011_groups", "documents")) execute("DELETE FROM " + table);
    }

    @Override protected List<DocDetails> pages() {
        try (EntityManager em = factory.getObject().createEntityManager()) {
            return em.createQuery("SELECT d FROM DocDetails d ORDER BY d.id", DocDetails.class).getResultList();
        }
    }

    @Override protected void savePage(DocDetails page) {
        transactions.executeWithoutResult(status -> {
            EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(factory.getObject());
            if (page.getDocId() < 1) {
                DocDetails added = copy(page); added.setId(null); em.persist(added); em.flush(); page.setDocId(added.getDocId());
            } else {
                DocDetails stored = em.find(DocDetails.class, Long.valueOf(page.getDocId()));
                stored.setGroupId(page.getGroupId()); stored.setTitle(page.getTitle()); stored.setData(page.getData());
                stored.setVirtualPath(page.getVirtualPath()); stored.setExternalLink(page.getExternalLink());
                em.flush();
            }
        });
    }

    @Override protected void deletePage(int id) { execute("DELETE FROM documents WHERE doc_id=?", id); execute("DELETE FROM f011_mapping WHERE doc_id=?", id); }
    @Override protected List<Integer> slaveIds(int master) { return integers("SELECT doc_id FROM f011_mapping WHERE master_id=? ORDER BY doc_id", master); }
    @Override protected int masterId(int id) { return first("SELECT master_id FROM f011_mapping WHERE doc_id=?", id, -1); }
    @Override protected void clearMappings(int master) { execute("DELETE FROM f011_mapping WHERE master_id=?", master); }
    @Override protected void addMapping(int id, int master, boolean redirect) { execute("REPLACE INTO f011_mapping VALUES (?,?,?)", id, master, redirect); }
    @Override protected boolean redirect(int id) { return first("SELECT redirect FROM f011_mapping WHERE doc_id=?", id, 0) == 1; }
    @Override protected int defaultPage(int group) { return first("SELECT default_doc_id FROM f011_groups WHERE group_id=?", group, 0); }
    @Override protected void setDefaultPage(int group, int doc) { execute("UPDATE f011_groups SET default_doc_id=? WHERE group_id=?", doc, group); }
    @Override protected void saveAttributes(int id) { execute("REPLACE INTO f011_attrs VALUES (?,?)", id, "updated-attrs"); }

    /** Compare every stored column through an independent connection after all commits and fresh reads. */
    @Override protected Map<String, String> snapshot() {
        Map<String, String> result = new LinkedHashMap<>();
        for (String[] table : new String[][] {{"documents","doc_id","page:"}, {"f011_mapping","doc_id","mapping:"},
                {"f011_groups","group_id","group:"}, {"f011_attrs","doc_id","attrs:"}}) {
            try (var connection = source.getConnection(); var statement = connection.createStatement();
                    var rows = statement.executeQuery("SELECT * FROM " + table[0] + " ORDER BY " + table[1])) {
                while (rows.next()) {
                    List<String> values = new ArrayList<>();
                    for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) values.add(rows.getString(i));
                    result.put(table[2] + rows.getInt(table[1]), table[0].equals("f011_attrs") ? rows.getString("value") : values.toString());
                }
            } catch (SQLException ex) { throw new IllegalStateException(ex); }
        }
        return result;
    }

    private static void execute(String sql, Object... args) {
        try (var connection = source.getConnection(); var statement = prepare(connection, sql, args)) {
            connection.setAutoCommit(false); statement.executeUpdate(); connection.commit();
        } catch (SQLException ex) { throw new IllegalStateException(ex); }
    }

    private static List<Integer> integers(String sql, int arg) {
        try (var connection = source.getConnection(); var statement = prepare(connection, sql, arg); var rows = statement.executeQuery()) {
            List<Integer> result = new ArrayList<>(); while (rows.next()) result.add(rows.getInt(1)); return result;
        } catch (SQLException ex) { throw new IllegalStateException(ex); }
    }

    private static int first(String sql, int arg, int fallback) { List<Integer> result = integers(sql, arg); return result.isEmpty() ? fallback : result.get(0); }

    private static PreparedStatement prepare(Connection connection, String sql, Object... args) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
        return statement;
    }
}
