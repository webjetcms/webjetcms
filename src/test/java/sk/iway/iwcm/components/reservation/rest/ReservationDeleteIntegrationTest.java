package sk.iway.iwcm.components.reservation.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.reservation.ReservationBean;
import sk.iway.iwcm.components.reservation.ReservationManager;
import sk.iway.iwcm.components.reservation.jpa.*;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.jpa.DefaultTimeValueConverter;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/**
 * Reservation deletion and legacy JDBC edits with reloading after commit. Requires an empty disposable
 * f099_test schema on loopback or a private Unix socket, never an existing WebJET database.
 * Domain/request/session and event publication are isolated test doubles; this is not a login test.
 */
@EnabledIfEnvironmentVariable(named = "WEBJET_F099_JDBC_URL",
    matches = "jdbc:mariadb://(127\\.0\\.0\\.1:[0-9]+/f099_test|localhost/f099_test\\?localSocket=/[^?&]+)")
class ReservationDeleteIntegrationTest {
    private static LocalContainerEntityManagerFactoryBean factory;
    private EntityManager em;
    private ReservationRestController controller;
    private MockHttpServletRequest request;
    private MockedStatic<Constants> constants;
    private MockedStatic<InitServlet> init;
    private MockedStatic<CloudToolsForCore> domains;
    private MockedStatic<Prop> props;
    private MockedStatic<WebjetEventPublisher> events;

    @BeforeAll
    static void openFactory() throws Exception {
        var source = new DriverManagerDataSource(System.getenv("WEBJET_F099_JDBC_URL"),
            System.getenv().getOrDefault("WEBJET_F099_JDBC_USER", "root"),
            System.getenv().getOrDefault("WEBJET_F099_JDBC_PASSWORD", ""));
        try (var connection = source.getConnection(); var statement = connection.createStatement();
                var tables = statement.executeQuery("SHOW TABLES")) {
            assertFalse(tables.next(), "Use a fresh disposable f099_test schema");
        }
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new EclipseLinkJpaVendorAdapter());
        factory.setManagedTypes(PersistenceManagedTypes.of(ReservationEntity.class.getName(),
            ReservationObjectEntity.class.getName(), ReservationObjectTimesEntity.class.getName(),
            ReservationObjectPriceEntity.class.getName(), DefaultTimeValueConverter.class.getName()));
        factory.setJpaPropertyMap(Map.of("eclipselink.weaving", "false", "eclipselink.ddl-generation", "create-tables",
            "eclipselink.cache.shared.default", "false", "eclipselink.target-database",
            "org.eclipse.persistence.platform.database.MySQLPlatform", "jakarta.persistence.validation.mode", "none"));
        factory.afterPropertiesSet();
    }

    @AfterAll
    static void closeFactory() {
        if (factory != null) factory.destroy();
    }

    @BeforeEach
    void fixtures() {
        constants = mockStatic(Constants.class);
        init = mockStatic(InitServlet.class);
        domains = mockStatic(CloudToolsForCore.class);
        domains.when(CloudToolsForCore::getDomainId).thenReturn(3);
        request = new MockHttpServletRequest();
        props = mockStatic(Prop.class);
        Prop prop = mock(Prop.class);
        props.when(() -> Prop.getInstance(request)).thenReturn(prop);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        events = mockStatic(WebjetEventPublisher.class);
        em = factory.getObject().createEntityManager();
        em.getTransaction().begin();
        sql("INSERT INTO reservation_object (reservation_object_id, name, passwd, domain_id) VALUES"
            + " (11, 'Protected dummy', '" + passwordHash() + "', 3), (12, 'Open dummy', '', 3), (13, 'Foreign dummy', '', 4)");
        sql("INSERT INTO reservation (reservation_id, reservation_object_id, domain_id, user_id) VALUES"
            + " (7, 11, 3, 987), (8, 12, 3, 987), (9, 11, 4, 987), (10, 13, 3, 987), (11, NULL, 3, 987), (14, 12, 3, 987)");
        em.getTransaction().commit();
        em.clear();
        var repositories = new JpaRepositoryFactory(em);
        controller = new ReservationRestController(repositories.getRepository(ReservationRepository.class),
            repositories.getRepository(ReservationObjectRepository.class),
            mock(ReservationObjectTimesRepository.class), mock(ReservationObjectPriceRepository.class));
        controller.setRequest(request);
        em.getTransaction().begin();
    }

    @AfterEach
    void cleanup() {
        try {
            if (em != null) {
                if (em.getTransaction().isActive()) em.getTransaction().rollback();
                em.getTransaction().begin();
                sql("DELETE FROM reservation WHERE reservation_id IN (7,8,9,10,11,14)");
                sql("DELETE FROM reservation WHERE email='booking@example.invalid'");
                sql("DELETE FROM reservation_object WHERE reservation_object_id IN (11,12,13)");
                em.getTransaction().commit();
                em.close();
            }
        } finally {
            events.close();
            props.close();
            domains.close();
            init.close();
            constants.close();
        }
    }

    /** Both entry points enforce the persisted target/password and expose a failure for rejected rows. */
    @ParameterizedTest
    @CsvSource({"false,7,none,false,false", "true,7,none,false,false",
        "false,7,wrong,false,false", "true,7,wrong,false,false",
        "false,7,correct,false,true", "true,7,correct,false,true",
        "false,7,otherObject,false,false", "true,7,otherObject,false,false",
        "false,7,none,true,false", "true,7,none,true,false",
        "false,7,correct,true,true", "true,7,correct,true,true",
        "false,8,none,true,true", "true,8,none,true,true",
        "false,9,correct,false,false", "true,9,correct,false,false",
        "false,10,none,false,false", "true,10,none,false,false",
        "false,11,none,false,false", "true,11,none,false,false",
        "false,999,none,false,false", "true,999,none,false,false"})
    void checksActualRowsAfterReload(boolean editor, long id, String password, boolean omitFields, boolean allowed) {
        if (!password.equals("none")) request.getSession().setAttribute("reservationDeletePasswords",
            Map.of(password.equals("otherObject") ? 12L : 11L, password.equals("wrong") ? "wrong" : "dummy-password"));
        ReservationEntity input = submitted(id, omitFields);
        if (editor) {
            if (allowed) assertEquals(200, controller.handleEditor(request, editorRequest(Map.of(id, input))).getStatusCode().value());
            else assertEquals("editor.delete_error", assertThrows(RuntimeException.class,
                () -> controller.handleEditor(request, editorRequest(Map.of(id, input)))).getMessage());
        } else assertEquals(allowed, controller.delete(id, input).getBody().get("result"));
        em.flush();
        em.getTransaction().commit();
        try (EntityManager reloaded = factory.getObject().createEntityManager()) {
            assertEquals(!allowed && id != 999, reloaded.find(ReservationEntity.class, id) != null);
            assertEquals(3L, ((Number)reloaded.createNativeQuery("SELECT COUNT(*) FROM reservation_object").getSingleResult()).longValue());
            assertEquals(allowed ? 5L : 6L, ((Number)reloaded.createNativeQuery("SELECT COUNT(*) FROM reservation").getSingleResult()).longValue());
        }
    }

    /** A mixed batch may commit earlier valid rows, but a password failure must never become overall success. */
    @Test
    void mixedBatchReportsFailureAndPreservesRejectedRows() {
        Map<Long, ReservationEntity> rows = new LinkedHashMap<>();
        rows.put(8L, submitted(8, false));
        rows.put(7L, submitted(7, false));
        rows.put(14L, submitted(14, false));
        assertEquals("editor.delete_error", assertThrows(RuntimeException.class,
            () -> controller.handleEditor(request, editorRequest(rows))).getMessage());
        em.flush();
        em.getTransaction().commit();
        try (EntityManager reloaded = factory.getObject().createEntityManager()) {
            assertNull(reloaded.find(ReservationEntity.class, 8L));
            assertNotNull(reloaded.find(ReservationEntity.class, 7L));
            assertNotNull(reloaded.find(ReservationEntity.class, 14L));
        }
    }

    /** A legacy edit updates an owned row and reports failure for foreign and missing rows. */
    @Test
    void editsOnlyReservationsInTheCurrentDomain() throws Exception {
        var reservation = new ReservationBean();
        reservation.setReservationObjectId(12);
        reservation.setDateFrom(java.sql.Date.valueOf("2026-01-05"));
        reservation.setDateTo(reservation.getDateFrom());
        reservation.setStartTime("09:00");
        reservation.setFinishTime("10:00");
        reservation.setPurpose("Updated booking");
        domains.when(() -> CloudToolsForCore.getDomainIdSqlWhere(true)).thenReturn(" AND domain_id=3");
        try (var pool = mockStatic(DBPool.class)) {
            pool.when(DBPool::getConnection).thenAnswer(call -> factory.getDataSource().getConnection());
            reservation.setReservationId(8);
            assertEquals(0, ReservationManager.addReservation(reservation, "localhost", null, "en"));
            reservation.setReservationId(9);
            assertEquals(2, ReservationManager.addReservation(reservation, "localhost", null, "en"));
            reservation.setReservationId(999);
            assertEquals(2, ReservationManager.addReservation(reservation, "localhost", null, "en"));
        }
        ReservationEntity owned = em.find(ReservationEntity.class, 8L);
        assertEquals(3, owned.getDomainId());
        assertEquals("Updated booking", owned.getPurpose());
        ReservationEntity foreign = em.find(ReservationEntity.class, 9L);
        assertEquals(4, foreign.getDomainId());
        assertNull(foreign.getPurpose());
        assertNull(em.find(ReservationEntity.class, 999L));
    }

    /** A public booking gets its initial status from the object. Only an admin decision sends confirmation. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void legacyBookingUsesAdminApproval(boolean requiresApproval) throws Exception {
        ReservationObjectEntity object = em.find(ReservationObjectEntity.class, 12L);
        object.setMustAccepted(requiresApproval);
        object.setEmailAccepter("approver@example.invalid");
        object.setReservationForAllDay(true);
        object.setMaxReservations(2);
        em.getTransaction().commit();
        em.clear();

        ReservationBean booking = new ReservationBean();
        booking.setReservationObjectId(12);
        booking.setDateFrom(java.sql.Date.valueOf(java.time.LocalDate.now().plusDays(10)));
        booking.setDateTo(java.sql.Date.valueOf(java.time.LocalDate.now().plusDays(11)));
        booking.setStartTime("09:00");
        booking.setFinishTime("10:00");
        booking.setAccepted(true);
        booking.setEmail("booking@example.invalid");
        booking.setName("Test");
        booking.setSurname("Visitor");
        domains.when(() -> CloudToolsForCore.getDomainIdSqlWhere(true)).thenReturn(" AND domain_id=3");
        try (var pool = mockStatic(DBPool.class); var mail = mockStatic(SendMail.class);
                var users = mockStatic(UsersDB.class)) {
            pool.when(DBPool::getConnection).thenAnswer(call -> factory.getDataSource().getConnection());
            Prop prop = Prop.getInstance(request);
            assertEquals(0, ReservationManager.addReservation(booking, "localhost", prop, "en"));
            ReservationEntity stored = em.createQuery("SELECT r FROM ReservationEntity r WHERE r.email = :email", ReservationEntity.class)
                .setParameter("email", booking.getEmail()).getSingleResult();
            assertNull(stored.getHashValue());
            if (!requiresApproval) {
                assertEquals(Boolean.TRUE, stored.getAccepted());
                mail.verifyNoInteractions();
                return;
            }

            assertNull(stored.getAccepted());
            String link = "href=\"http://localhost/apps/reservation/admin/#dt-filter-id=" + stored.getId() + "\"";
            mail.verify(() -> SendMail.send(anyString(), eq(booking.getEmail()), eq(object.getEmailAccepter()),
                isNull(), isNull(), isNull(), anyString(), contains(link), eq("http://localhost"), isNull()));
            booking.setReservationId(stored.getId().intValue());
            assertEquals(0, ReservationManager.addReservation(booking, "localhost", prop, "en"));
            em.refresh(stored);
            assertNull(stored.getAccepted());

            em.getTransaction().begin();
            Identity actor = new Identity();
            actor.setEmail("another@example.invalid");
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(actor);
            controller.processAction(stored, "approve");
            assertNull(stored.getAccepted());
            actor.setEmail(object.getEmailAccepter());
            controller.processAction(stored, "approve");
            em.getTransaction().commit();
            em.refresh(stored);
            assertEquals(Boolean.TRUE, stored.getAccepted());
            mail.verify(() -> SendMail.send(isNull(), isNull(), eq(booking.getEmail()), isNull(), isNull(),
                eq("reservation.reservations.email_subject_accepted"), anyString(), isNull()));
        }
    }

    /** The editor submits -1 on creation. The approver needs the ID assigned to the saved row. */
    @Test
    void adminApprovalEmailLinksToSavedReservation() {
        ReservationEntity saved = em.find(ReservationEntity.class, 8L);
        ReservationObjectEntity object = saved.getReservationObjectForReservation();
        object.setMustAccepted(true);
        object.setEmailAccepter("approver@example.invalid");
        saved.setEmail("booking@example.invalid");
        saved.setDateFrom(java.sql.Timestamp.valueOf("2027-01-05 09:00:00"));
        saved.setDateTo(java.sql.Timestamp.valueOf("2027-01-05 10:00:00"));

        ReservationEntity input = submitted(-1, false);
        input.setReservationObjectForReservation(object);
        input.setEmail(saved.getEmail());
        input.setDateFrom(saved.getDateFrom());
        input.setDateTo(saved.getDateTo());
        input.getEditorFields().setReservationTimeFrom(saved.getDateFrom());
        input.getEditorFields().setReservationTimeTo(saved.getDateTo());
        constants.when(() -> Constants.getString("httpServerName")).thenReturn("https://booking.example.invalid");
        constants.when(() -> Constants.getInt("httpsServerPort")).thenReturn(443);
        try (var mail = mockStatic(SendMail.class)) {
            controller.afterSave(input, saved);
            mail.verify(() -> SendMail.send(anyString(), eq(input.getEmail()), eq(object.getEmailAccepter()),
                isNull(), isNull(), anyString(), contains("href=\"https://booking.example.invalid/apps/reservation/admin/#dt-filter-id=8\""), isNull()));
        }
    }

    private static String passwordHash() {
        ReservationObjectEntity object = new ReservationObjectEntity();
        object.setPassword("dummy-password");
        return object.getPassword();
    }

    private ReservationEntity submitted(long id, boolean omitFields) {
        ReservationEntity input = new ReservationEntity();
        input.setId(id);
        input.setReservationObjectId(12L);
        if (!omitFields) {
            ReservationEditorFields fields = new ReservationEditorFields();
            fields.setNeedPasswordToDelete(false);
            input.setEditorFields(fields);
        }
        return input;
    }

    private DatatableRequest<Long, ReservationEntity> editorRequest(Map<Long, ReservationEntity> rows) {
        DatatableRequest<Long, ReservationEntity> data = new DatatableRequest<>();
        data.setAction("remove");
        data.setData(rows);
        return data;
    }

    private void sql(String query) {
        em.createNativeQuery(query).executeUpdate();
    }
}
