package sk.iway.iwcm.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.UserTools;
import sk.iway.iwcm.components.calendar.jpa.CalendarTypesEntity;
import sk.iway.iwcm.components.calendar.jpa.CalendarTypesRepository;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;

/** Verifies notifications for publicly submitted events awaiting approval. */
class CalendarPublicApprovalTest extends BaseWebjetTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final Prop prop = mock(Prop.class);
    private final EventForm event = new EventForm();
    private final CalendarTypesEntity type = new CalendarTypesEntity();
    private final UserDetails approver = new UserDetails();

    CalendarPublicApprovalTest() {
        event.setDateFrom("25.06.2026");
        event.setDateTo("26.06.2026");
        event.setTitle("Summer festival");
        event.setTypeId(7);
        event.setApprove(-1);
        type.setId(7L);
        type.setName("Festival");
        type.setApproverId(42);
        approver.setUserId(42);
        approver.setAdmin(true);
        approver.setAuthorized(true);
        approver.setEmail("approver@example.org");
        when(prop.getText("menu.calendar")).thenReturn("Calendar");
        when(prop.getText("calendar.neschvalene_udalosti")).thenReturn("Pending events");
        when(prop.getText("calendar.na_schvalenie")).thenReturn("Event for approval");
        when(prop.getText(any(String.class), any(String.class))).thenAnswer(call -> call.getArgument(1));
    }

    /** A public submission cannot be saved when its type cannot be verified. */
    @Test
    void missingTypeRepositoryStopsBeforeInsert() {
        try (var tools = mockStatic(Tools.class); var pool = mockStatic(DBPool.class); var mail = mockStatic(SendMail.class)) {
            assertFalse(CalendarDB.saveEventPublicToDB(event, request, prop));
            pool.verifyNoInteractions();
            mail.verifyNoInteractions();
        }
    }

    /** Only local types can be saved. A missing approver leaves a valid event pending without mail. */
    @Test
    void savesPendingEventsAndUsesOnlyLocalAssignments() throws Exception {
        try (var tables = TemporaryJpaTables.open(List.of("calendar", "calendar_types"), CalendarTypesEntity.class);
             var manager = tables.createEntityManager();
             var pool = mockStatic(DBPool.class); var domain = mockStatic(CloudToolsForCore.class, CALLS_REAL_METHODS);
             var tools = mockStatic(Tools.class, CALLS_REAL_METHODS); var users = mockStatic(UsersDB.class);
             var links = mockStatic(UserTools.class); var mail = mockStatic(SendMail.class)) {
            var jdbc = tables.jdbc();
            jdbc.execute("ALTER TABLE calendar MODIFY calendar_id INT AUTO_INCREMENT PRIMARY KEY");
            jdbc.update("INSERT INTO calendar_types (type_id, name, schvalovatel_id, domain_id) VALUES "
                    + "(7, 'Local', 42, 3), (8, 'Other domain', 42, 4), (9, 'Unassigned', -1, 3)");
            var types = new JpaRepositoryFactory(manager).getRepository(CalendarTypesRepository.class);
            tools.when(() -> Tools.getSpringBean("calendarTypesRepository", CalendarTypesRepository.class)).thenReturn(types);
            pool.when(DBPool::getConnection).thenAnswer(call -> jdbc.getDataSource().getConnection());
            domain.when(CloudToolsForCore::getDomainId).thenReturn(3);
            users.when(() -> UsersDB.getUser(42)).thenReturn(approver);
            links.when(() -> UserTools.getTrustedBaseHref(request, true)).thenReturn("https://cms.example.org");

            for (int typeId : List.of(8, 999, 0)) {
                event.setTypeId(typeId);
                assertFalse(CalendarDB.saveEventPublicToDB(event, request, prop), "Unexpectedly saved type " + typeId);
            }
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM calendar", Integer.class));
            mail.verifyNoInteractions();

            for (int typeId : List.of(9, 7)) {
                event.setCalendarId(0);
                event.setTypeId(typeId);
                event.setApprove(1);
                assertTrue(CalendarDB.saveEventPublicToDB(event, request, prop));
                assertEquals(-1, jdbc.queryForObject("SELECT approve FROM calendar WHERE calendar_id=? AND domain_id=3 AND type_id=?",
                        Integer.class, event.getCalendarId(), typeId));
                if (typeId != 7) mail.verifyNoInteractions();
            }
            mail.verify(() -> SendMail.send(any(), any(), eq("approver@example.org"), eq("Event for approval"), any()));
        }
    }

    /** A trusted admin URL opens the pending list. Without it, the section name is still shown. */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"https://cms.example.org", "https://cms.example.org/",
            "https://cms.example.org/site/", "https://cms.example.org/site"})
    void notifiesAssignedApproverWithPendingEventsNavigation(String baseHref) {
        request.setContextPath("/site");
        try (var users = mockStatic(UsersDB.class);
             var links = mockStatic(UserTools.class); var mail = mockStatic(SendMail.class)) {
            users.when(() -> UsersDB.getUser(42)).thenReturn(approver);
            links.when(() -> UserTools.getTrustedBaseHref(request, true)).thenReturn(baseHref);
            mail.when(() -> SendMail.getDefaultSenderName(eq("calendar"), any())).thenReturn("Events");
            mail.when(() -> SendMail.getDefaultSenderEmail(eq("calendar"), any())).thenReturn("events@example.org");
            mail.when(() -> SendMail.send(any(), any(), any(), any(), any())).thenReturn(true);

            CalendarDB.notifyPublicEventApprover(event, type, request, prop);

            var body = ArgumentCaptor.forClass(String.class);
            mail.verify(() -> SendMail.send(eq("Events"), eq("events@example.org"), eq("approver@example.org"),
                    eq("Event for approval"), body.capture()));
            String html = body.getValue();
            assertTrue(html.contains("Summer festival"));
            assertTrue(html.contains("25.06.2026 - 26.06.2026"));
            assertTrue(html.contains("Pending events"));
            assertFalse(html.contains("potvrd_akciu_verejnost.jsp"));
            assertFalse(html.contains("schvalit="));
            assertFalse(html.contains("hash="));
            if (baseHref == null) {
                assertTrue(html.contains("Calendar &rarr; Pending events"));
                assertFalse(html.contains("<a "));
            } else {
                assertTrue(html.contains("href=\"https://cms.example.org/site/apps/calendar/admin/non-approved-events/\""));
                assertEquals(html.indexOf("href="), html.lastIndexOf("href="));
            }
        }
    }

    /** Missing or inactive approvers must not trigger a fallback delivery or automatic approval. */
    @ParameterizedTest
    @CsvSource({
        "-1, false, false, false, ''",
        "42, false, false, false, ''",
        "42, true, false, true, approver@example.org",
        "42, true, true, false, approver@example.org",
        "42, true, true, true, invalid"
    })
    void skipsMissingOrInvalidApprovers(int id, boolean exists, boolean admin, boolean authorized, String email) {
        type.setApproverId(id);
        approver.setAdmin(admin);
        approver.setAuthorized(authorized);
        approver.setEmail(email);
        try (var users = mockStatic(UsersDB.class);
             var mail = mockStatic(SendMail.class)) {
            users.when(() -> UsersDB.getUser(id)).thenReturn(exists ? approver : null);

            CalendarDB.notifyPublicEventApprover(event, type, request, prop);

            mail.verify(() -> SendMail.send(any(), any(), any(), any(), any()), never());
            assertEquals(-1, event.getApprove());
        }
    }
}
