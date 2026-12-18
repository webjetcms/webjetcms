package sk.iway.iwcm.components.file_archiv;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;

import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.eclipse.persistence.jpa.JpaEntityManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;

import sk.iway.iwcm.system.jpa.JpaTools;

/** Real repository reads and ActiveRecord commits with fresh reloads and isolated disk files. */
@EnabledIfEnvironmentVariable(named = "WEBJET_F087_JDBC_URL",
    matches = "jdbc:mariadb://(127\\.0\\.0\\.1:[0-9]+/f087_test|localhost/f087_test\\?localSocket=/[^?&]+)")
class FileArchiveMoveBehindIntegrationTest extends FileArchiveMoveBehindContract {
    private static LocalContainerEntityManagerFactoryBean factory;
    private EntityManager activeRecordManager;

    @BeforeAll
    static void openFactory() throws Exception {
        var source = new DriverManagerDataSource(System.getenv("WEBJET_F087_JDBC_URL"),
            System.getenv().getOrDefault("WEBJET_F087_JDBC_USER", "root"),
            System.getenv().getOrDefault("WEBJET_F087_JDBC_PASSWORD", ""));
        try (var connection = source.getConnection(); var statement = connection.createStatement();
                var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "Use a new empty disposable f087_test schema");
        }
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(FileArchivatorBean.class.getName()));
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
        try (EntityManager em = factory.getObject().createEntityManager()) {
            em.getTransaction().begin();
            for (FileArchivatorBean row : fixtures()) {
                em.createNativeQuery("INSERT INTO file_archiv (file_archiv_id, reference_id, order_id, domain_id, uploaded, file_path, file_name, virtual_file_name, show_file) VALUES (?, ?, ?, ?, -1, ?, ?, ?, 0)")
                    .setParameter(1, row.getId()).setParameter(2, row.getReferenceId()).setParameter(3, row.getOrderId())
                    .setParameter(4, row.getDomainId()).setParameter(5, row.getFilePath()).setParameter(6, row.getFileName())
                    .setParameter(7, row.getVirtualFileName()).executeUpdate();
            }
            em.getTransaction().commit();
        } catch (Exception ex) { throw new IllegalStateException(ex); }
        repository = new JpaRepositoryFactory(SharedEntityManagerCreator.createSharedEntityManager(factory.getObject()))
            .getRepository(FileArchiveRepository.class);
        var jpa = keep(mockStatic(JpaTools.class));
        jpa.when(() -> JpaTools.getEclipseLinkEntityManager(anyString())).thenAnswer(call -> {
            if (activeRecordManager == null || !activeRecordManager.isOpen())
                activeRecordManager = factory.getObject().createEntityManager();
            return activeRecordManager.unwrap(JpaEntityManager.class);
        });
    }

    @Override
    protected List<FileArchivatorBean> committedRows() {
        try (EntityManager em = factory.getObject().createEntityManager()) {
            return em.createQuery("SELECT f FROM FileArchivatorBean f ORDER BY f.id", FileArchivatorBean.class).getResultList();
        }
    }

    @Override
    protected void closeRepository() {
        if (activeRecordManager != null && activeRecordManager.isOpen()) activeRecordManager.close();
        if (factory == null) return;
        try (EntityManager em = factory.getObject().createEntityManager()) {
            em.getTransaction().begin();
            em.createQuery("DELETE FROM FileArchivatorBean").executeUpdate();
            em.getTransaction().commit();
        }
    }
}
