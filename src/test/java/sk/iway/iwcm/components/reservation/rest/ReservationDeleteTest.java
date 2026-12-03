package sk.iway.iwcm.components.reservation.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.reservation.jpa.*;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.datatable.EditorException;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;

/** Exercises both deletion entry points against stored targets rather than submitted editor metadata. */
class ReservationDeleteTest {
    private final ReservationRepository reservations = mock(ReservationRepository.class);
    private final ReservationObjectRepository objects = mock(ReservationObjectRepository.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private ReservationRestController controller;
    private MockedStatic<Constants> constants;
    private MockedStatic<CloudToolsForCore> domains;
    private MockedStatic<Prop> props;
    private MockedStatic<WebjetEventPublisher> events;

    @BeforeEach
    void setUp() {
        constants = mockStatic(Constants.class);
        domains = mockStatic(CloudToolsForCore.class);
        domains.when(CloudToolsForCore::getDomainId).thenReturn(3);
        props = mockStatic(Prop.class);
        Prop prop = mock(Prop.class);
        props.when(() -> Prop.getInstance(request)).thenReturn(prop);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        events = mockStatic(WebjetEventPublisher.class);
        controller = new ReservationRestController(reservations, objects,
            mock(ReservationObjectTimesRepository.class), mock(ReservationObjectPriceRepository.class));
        controller.setRequest(request);
    }

    @AfterEach
    void tearDown() {
        events.close();
        props.close();
        domains.close();
        constants.close();
    }

    /** The password on the stored object is mandatory even when the client disables its flag or substitutes an object. */
    @ParameterizedTest
    @CsvSource({"false,missing,false", "true,missing,false", "false,wrong,false", "true,wrong,false",
        "false,correct,true", "true,correct,true", "false,otherObject,false", "true,otherObject,false"})
    void protectedObjectUsesStoredPassword(boolean editor, String password, boolean allowed) {
        ReservationEntity stored = stored(7L, 11L, "dummy-password");
        if (!"missing".equals(password)) {
            request.getSession().setAttribute("reservationDeletePasswords", Map.of(
                "otherObject".equals(password) ? 12L : 11L, "correct".equals(password) || "otherObject".equals(password) ? "dummy-password" : "wrong"));
        }
        assertOutcome(editor, submitted(7L, false, 12L), allowed);
        if (allowed) verify(reservations).delete(same(stored));
        else verify(reservations, never()).delete(any(ReservationEntity.class));
        verify(objects, never()).findFirstByIdAndDomainId(12L, 3);
    }

    /** Missing editor fields and absent or incomplete session data must fail closed without a null dereference. */
    @ParameterizedTest
    @CsvSource({"false,none", "true,none", "false,empty", "true,empty", "false,unrelated", "true,unrelated",
        "false,malformed", "true,malformed", "false,correct", "true,correct"})
    void handlesMissingEditorAndSessionData(boolean editor, String session) {
        stored(7L, 11L, "dummy-password");
        if ("empty".equals(session)) request.getSession();
        if ("unrelated".equals(session)) request.getSession().setAttribute("reservationDeletePasswords", Map.of(12L, "dummy-password"));
        if ("malformed".equals(session)) request.getSession().setAttribute("reservationDeletePasswords", "invalid");
        if ("correct".equals(session)) request.getSession().setAttribute("reservationDeletePasswords", Map.of(11L, "dummy-password"));
        ReservationEntity input = new ReservationEntity();
        input.setId(7L);
        assertOutcome(editor, input, "correct".equals(session));
        if (!"correct".equals(session)) verify(reservations, never()).delete(any(ReservationEntity.class));
    }

    /** Unprotected objects remain deletable regardless of the submitted flag and reservation owner. */
    @ParameterizedTest
    @CsvSource({"false,false", "true,false", "false,true", "true,true"})
    void unprotectedObjectNeedsNoPassword(boolean editor, boolean flag) {
        ReservationEntity stored = stored(7L, 11L, "");
        stored.setUserId(987);
        assertOutcome(editor, submitted(7L, flag, 999L), true);
        verify(reservations).delete(same(stored));
    }

    /** Default shared data still uses the effective domain 1, without a new reservation-owner restriction. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void preservesDefaultSharedDomain(boolean editor) {
        domains.when(CloudToolsForCore::getDomainId).thenReturn(1);
        ReservationEntity stored = storedInDomain(7L, 11L, 1);
        stored.setUserId(987);
        ReservationObjectEntity object = new ReservationObjectEntity();
        object.setId(11L);
        object.setDomainId(1);
        object.setPassword("");
        when(objects.findFirstByIdAndDomainId(11L, 1)).thenReturn(Optional.of(object));
        assertOutcome(editor, submitted(7L, true, 99L), true);
        verify(reservations).delete(same(stored));
    }

    /** A missing target, missing stored object or object outside the selected domain cannot be deleted. */
    @ParameterizedTest
    @CsvSource({"false,missing", "true,missing", "false,foreignReservation", "true,foreignReservation",
        "false,missingObject", "true,missingObject", "false,foreignObject", "true,foreignObject",
        "false,nullObject", "true,nullObject"})
    void rejectsUnavailableTargets(boolean editor, String target) {
        if (target.equals("foreignReservation")) storedInDomain(7L, 11L, 4);
        if (target.equals("missingObject") || target.equals("foreignObject") || target.equals("nullObject")) {
            storedInDomain(7L, target.equals("nullObject") ? null : 11L, 3);
        }
        if (target.equals("foreignObject")) {
            ReservationObjectEntity object = new ReservationObjectEntity();
            object.setId(11L);
            object.setDomainId(4);
            when(objects.findFirstByIdAndDomainId(11L, 4)).thenReturn(Optional.of(object));
        }
        assertOutcome(editor, submitted(7L, false, 12L), false);
        verify(reservations, never()).delete(any(ReservationEntity.class));
    }

    /** A failed row in a mixed Editor batch produces an error; previous successful rows follow existing batch semantics. */
    @Test
    void mixedBatchDoesNotReportSuccess() {
        ReservationEntity unprotected = stored(7L, 11L, "");
        stored(8L, 12L, "dummy-password");
        ReservationEntity untouched = stored(9L, 13L, "");
        Map<Long, ReservationEntity> rows = new LinkedHashMap<>();
        rows.put(7L, submitted(7L, false, 99L));
        rows.put(8L, submitted(8L, false, 99L));
        rows.put(9L, submitted(9L, false, 99L));
        EditorException error = assertThrows(EditorException.class, () -> controller.handleEditor(request, editorRequest(rows)));
        assertEquals("editor.delete_error", error.getMessage());
        assertEquals("reservation.reservations.password_for_delete.error_title", error.getNotifyBeans().get(0).getTitle());
        verify(reservations).delete(same(unprotected));
        verify(reservations, times(1)).delete(any(ReservationEntity.class));
        verify(reservations, never()).delete(same(untouched));
    }

    /** Existing body/path identity checks continue to reject a different positive payload ID. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsMismatchedBodyId(boolean editor) {
        ReservationEntity input = submitted(8L, false, 11L);
        assertThrows(RuntimeException.class, () -> {
            if (editor) controller.handleEditor(request, editorRequest(Map.of(7L, input)));
            else controller.delete(7L, input);
        });
        verify(reservations, never()).delete(any(ReservationEntity.class));
    }

    private ReservationEntity stored(long id, long objectId, String password) {
        ReservationEntity reservation = storedInDomain(id, objectId, 3);
        ReservationObjectEntity object = new ReservationObjectEntity();
        object.setId(objectId);
        object.setDomainId(3);
        object.setPassword(password);
        when(objects.findFirstByIdAndDomainId(objectId, 3)).thenReturn(Optional.of(object));
        return reservation;
    }

    private ReservationEntity storedInDomain(long id, Long objectId, int domain) {
        ReservationEntity reservation = new ReservationEntity();
        reservation.setId(id);
        reservation.setReservationObjectId(objectId);
        reservation.setDomainId(domain);
        when(reservations.findFirstByIdAndDomainId(id, domain)).thenReturn(Optional.of(reservation));
        return reservation;
    }

    private ReservationEntity submitted(long id, boolean flag, long objectId) {
        ReservationEntity input = new ReservationEntity();
        input.setId(id);
        input.setReservationObjectId(objectId);
        ReservationEditorFields fields = new ReservationEditorFields();
        fields.setNeedPasswordToDelete(flag);
        input.setEditorFields(fields);
        return input;
    }

    private void assertOutcome(boolean editor, ReservationEntity input, boolean allowed) {
        if (editor) {
            if (allowed) assertEquals(200, controller.handleEditor(request, editorRequest(Map.of(7L, input))).getStatusCode().value());
            else assertEquals("editor.delete_error", assertThrows(RuntimeException.class,
                () -> controller.handleEditor(request, editorRequest(Map.of(7L, input)))).getMessage());
        } else assertEquals(allowed, controller.delete(7L, input).getBody().get("result"));
    }

    private DatatableRequest<Long, ReservationEntity> editorRequest(Map<Long, ReservationEntity> rows) {
        DatatableRequest<Long, ReservationEntity> data = new DatatableRequest<>();
        data.setAction("remove");
        data.setData(rows);
        return data;
    }
}
