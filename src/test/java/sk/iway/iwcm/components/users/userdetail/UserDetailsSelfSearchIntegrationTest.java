package sk.iway.iwcm.components.users.userdetail;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;

import org.eclipse.persistence.jpa.JpaEntityManagerFactory;
import org.eclipse.persistence.logging.AbstractSessionLog;
import org.eclipse.persistence.logging.SessionLogEntry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.common.UserTools;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;

/**
 * Opt-in EclipseLink tests with two dummy users in an empty disposable MariaDB schema.
 * WEBJET_F001_JDBC_URL must name f001_test on loopback or a private Unix socket.
 * Never point this test at an existing WebJET database. Fixtures are rolled back after every test.
 */
@EnabledIfEnvironmentVariable(named = "WEBJET_F001_JDBC_URL",
    matches = "jdbc:mariadb://(127\\.0\\.0\\.1:[0-9]+/f001_test|localhost/f001_test\\?localSocket=/[^?&]+)")
class UserDetailsSelfSearchIntegrationTest {
    private static LocalContainerEntityManagerFactoryBean factoryBean;
    private static final SqlLog SQL = new SqlLog();
    private EntityManager entityManager;
    private UserDetailsSelfRepository repository;
    private UserDetailsSelfController controller;
    private UserDetailsService service;
    private MockedStatic<InitServlet> init;
    private MockedStatic<Constants> constants;
    private MockedStatic<Adminlog> audit;

    @BeforeAll
    static void openFactory() throws Exception {
        var source = new DriverManagerDataSource(System.getenv("WEBJET_F001_JDBC_URL"),
            System.getenv().getOrDefault("WEBJET_F001_JDBC_USER", "root"),
            System.getenv().getOrDefault("WEBJET_F001_JDBC_PASSWORD", ""));
        try (var connection = source.getConnection(); var statement = connection.createStatement();
                var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "The disposable f001_test schema must be empty");
        }
        factoryBean = new LocalContainerEntityManagerFactoryBean();
        factoryBean.setDataSource(source);
        factoryBean.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factoryBean.setManagedTypes(PersistenceManagedTypes.of(UserDetailsSelfEntity.class.getName(), UserDetailsBasic.class.getName()));
        factoryBean.setJpaPropertyMap(Map.of("eclipselink.weaving", "false",
            "eclipselink.ddl-generation", "create-tables",
            "eclipselink.cache.shared.default", "false",
            "eclipselink.target-database", "org.eclipse.persistence.platform.database.MySQLPlatform",
            "jakarta.persistence.validation.mode", "none"));
        factoryBean.afterPropertiesSet();
        factoryBean.getObject().unwrap(JpaEntityManagerFactory.class).getServerSession().setSessionLog(SQL);
    }

    @AfterAll
    static void closeFactory() {
        if (factoryBean != null) factoryBean.destroy();
    }

    @BeforeEach
    void insertDummyUsers() {
        init = mockStatic(InitServlet.class);
        constants = mockStatic(Constants.class);
        constants.when(() -> Constants.getString(any(String.class))).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f001-test");
        audit = mockStatic(Adminlog.class);
        constants.when(Constants::getServletContext).thenReturn(new MockServletContext());
        entityManager = factoryBean.getObject().createEntityManager();
        repository = new JpaRepositoryFactory(entityManager).getRepository(UserDetailsSelfRepository.class);
        entityManager.getTransaction().begin();
        entityManager.createNativeQuery("INSERT INTO users (user_id, login, first_name, last_name, email) VALUES"
            + " (123, 'f001-self', 'Dummy', 'Self', 'self@example.invalid'),"
            + " (999, 'f001-other', 'Dummy', 'Other', 'other@example.invalid')").executeUpdate();
        service = mock(UserDetailsService.class);
        Identity user = mock(Identity.class);
        when(user.getUserId()).thenReturn(123);
        controller = new UserDetailsSelfController(repository, service) {
            @Override
            public Identity getUser() {
                return user;
            }
        };
        Validator validator = mock(Validator.class);
        when(validator.validate(any())).thenReturn(Collections.emptySet());
        controller.setValidator(validator);
        SQL.queries.clear();
    }

    @AfterEach
    void rollbackDummyUsers() {
        try {
            if (entityManager != null) {
                if (entityManager.getTransaction().isActive()) entityManager.getTransaction().rollback();
                entityManager.close();
            }
        } finally {
            if (audit != null) audit.close();
            if (constants != null) constants.close();
            if (init != null) init.close();
        }
    }

    static Stream<Arguments> searches() {
        return Stream.of(false, true).flatMap(export -> Stream.of(false, true).flatMap(paged -> Stream.of(
            Arguments.of(export, paged, Map.of(), List.of(123L)),
            Arguments.of(export, paged, Map.of("searchId", "999"), List.of()),
            Arguments.of(export, paged, Map.of("searchLogin", "^f001-other$"), List.of()),
            Arguments.of(export, paged, Map.of("searchId", "123"), List.of(123L)),
            Arguments.of(export, paged, Map.of("searchId", "range:1-1000"), List.of(123L))
        )));
    }

    /** Executes the inherited search/export route with real repository specifications and SQL. */
    @ParameterizedTest
    @MethodSource("searches")
    void searchAndExportRestrictTheDatabaseQuery(boolean export, boolean paged, Map<String, String> filters, List<Long> expected) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/admin/rest/user-self/search/findByColumns");
        request.setParameter("export", Boolean.toString(export));
        controller.setRequest(request);
        assertEquals(2, repository.count(), "Both dummy accounts must be present before the scoped query");
        SQL.queries.clear();

        var page = controller.findByColumns(filters, paged ? PageRequest.of(0, 1) : null, new UserDetailsSelfEntity());

        assertEquals(expected, page.getContent().stream().map(UserDetailsSelfEntity::getId).toList());
        assertEquals(expected.size(), page.getTotalElements());
        assertEquals(export, controller.isExporting());
        assertFalse(SQL.queries.isEmpty(), "The repository must execute SQL, not return a cached result");
        for (String statement : SQL.queries) {
            String sql = statement.toUpperCase(java.util.Locale.ROOT);
            assertTrue(sql.contains(" WHERE "), sql);
            String where = sql.substring(sql.indexOf(" WHERE "));
            assertTrue(where.matches("(?s).*\\bUSER_ID\\s*=\\s*\\?.*"), sql);
            var bindings = Pattern.compile("bind => \\[([^]]*)]").matcher(statement);
            assertTrue(bindings.find(), statement);
            assertTrue(Arrays.asList(bindings.group(1).split(", ")).contains("123"), statement);
        }
    }

    /** Keeps the normal self read/edit path and checks the persisted result after a reload. */
    @Test
    void selfReadAndEditStillWork() {
        try (var password = mockStatic(UserDetailsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            var own = controller.getOne(123L);
            assertEquals("f001-self", own.getLogin());
            assertEquals(UserTools.PASS_UNCHANGED, own.getPassword());
            UserDetailsSelfEntity submitted = new UserDetailsSelfEntity();
            submitted.setFirstName("Updated dummy");
            submitted.setEmail("updated@example.invalid");
            submitted.setPassword(UserTools.PASS_UNCHANGED);

            controller.edit(123L, submitted);
            entityManager.flush();
            entityManager.clear();

            assertEquals("Updated dummy", repository.findById(123L).orElseThrow().getFirstName());
            assertEquals("updated@example.invalid", repository.findById(123L).orElseThrow().getEmail());
            assertEquals("other@example.invalid", repository.findById(999L).orElseThrow().getEmail());
            password.verify(() -> UserDetailsService.savePassword(UserTools.PASS_UNCHANGED, 123));
            verify(service).updateSelf(any(), eq(controller.getUser()), any());
        }
    }

    private static class SqlLog extends AbstractSessionLog {
        private final List<String> queries = new ArrayList<>();

        SqlLog() {
            setLevel(FINE);
            setShouldDisplayData(true);
        }

        @Override
        public void log(SessionLogEntry entry) {
            if (entry.getMessage() != null && entry.getMessage().startsWith("SELECT")
                    && entry.getMessage().toUpperCase(java.util.Locale.ROOT).contains(" FROM USERS")) {
                // EclipseLink includes JDBC bindings in the SQL message, not in getParameters().
                queries.add(entry.getMessage());
            }
        }
    }
}
