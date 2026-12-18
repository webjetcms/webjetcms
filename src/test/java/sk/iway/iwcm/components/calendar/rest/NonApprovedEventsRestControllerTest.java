package sk.iway.iwcm.components.calendar.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.calendar.jpa.CalendarTypesRepository;
import sk.iway.iwcm.components.calendar.jpa.NonApprovedEventEntity;
import sk.iway.iwcm.components.calendar.jpa.NonApprovedEventsRepository;
import sk.iway.iwcm.i18n.Prop;

/** Tests action results and batch processing with a mocked persistence boundary. */
class NonApprovedEventsRestControllerTest {
    private NonApprovedEventsRepository repository;
    private NonApprovedEventsRestController controller;

    @BeforeEach
    void setUp() {
        repository = mock(NonApprovedEventsRepository.class);
        Identity user = new Identity();
        user.setUserId(41);
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        when(prop.getText(anyString(), anyString())).thenAnswer(call -> call.getArgument(0) + ":" + call.getArgument(1));
        controller = new NonApprovedEventsRestController(repository, mock(CalendarTypesRepository.class)) {
            @Override
            public Identity getUser() {
                return user;
            }

            @Override
            public Prop getProp() {
                return prop;
            }
        };
    }

    @ParameterizedTest
    @CsvSource({"approveEvent,1,1,true", "rejectEvent,0,1,true",
        "approveEvent,1,0,false", "rejectEvent,0,0,false",
        "approveEvent,1,2,false", "rejectEvent,0,2,false"})
    void reportsSuccessOnlyForOneUpdatedRow(String action, int decision, int rows, boolean success) {
        when(repository.updateApprove(7L, decision, 3, 41)).thenReturn(rows);
        try (var domain = mockStatic(CloudToolsForCore.class)) {
            domain.when(CloudToolsForCore::getDomainId).thenReturn(3);
            assertEquals(success, controller.processAction(event(7L), action));
            verify(repository).updateApprove(7L, decision, 3, 41);
            assertTrue(controller.hasNotify());
        }
    }

    /** A failed item does not abort later IDs; absent IDs remain skipped. */
    @ParameterizedTest
    @CsvSource({"approveEvent,1", "rejectEvent,0"})
    void batchContinuesAfterDeniedAndMissingItemsAndReportsRepeatedDecision(String action, int decision) {
        when(repository.findFirstByIdAndDomainId(7L, 3)).thenReturn(Optional.of(event(7L)));
        when(repository.findFirstByIdAndDomainId(8L, 3)).thenReturn(Optional.of(event(8L)));
        when(repository.findFirstByIdAndDomainId(9L, 3)).thenReturn(Optional.empty());
        when(repository.updateApprove(7L, decision, 3, 41)).thenReturn(0);
        when(repository.updateApprove(8L, decision, 3, 41)).thenReturn(1, 0);
        try (var domain = mockStatic(CloudToolsForCore.class)) {
            domain.when(CloudToolsForCore::getDomainId).thenReturn(3);
            var response = controller.action(action, new Long[] {7L, 9L, 8L, 8L});
            assertEquals(200, response.getStatusCode().value());
            var body = response.getBody();
            assertNotNull(body);
            assertTrue(body.getError().endsWith("id=8"));
            assertEquals(3, body.getNotify().size());
            assertEquals("error", body.getNotify().get(0).getType());
            assertEquals("success", body.getNotify().get(1).getType());
            assertEquals("error", body.getNotify().get(2).getType());
            verify(repository, never()).updateApprove(eq(9L), anyInt(), anyInt(), anyInt());
            verify(repository, times(2)).updateApprove(8L, decision, 3, 41);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"approveEvent", "rejectEvent"})
    void missingOrForeignDomainIdIsSkippedWithoutWriting(String action) {
        when(repository.findFirstByIdAndDomainId(9L, 3)).thenReturn(Optional.empty());
        try (var domain = mockStatic(CloudToolsForCore.class)) {
            domain.when(CloudToolsForCore::getDomainId).thenReturn(3);
            var body = controller.action(action, new Long[] {9L}).getBody();
            assertNotNull(body);
            assertNull(body.getError());
            verify(repository, never()).updateApprove(anyLong(), anyInt(), anyInt(), anyInt());
        }
    }

    @Test
    void unknownActionAndEmptySelectionDoNotWrite() {
        assertFalse(controller.processAction(event(7L), "unknown"));
        assertFalse(controller.processAction(null, "approveEvent"));
        assertFalse(controller.processAction(null, "rejectEvent"));
        assertEquals(200, controller.action("approveEvent", new Long[] {-1L}).getStatusCode().value());
        verifyNoInteractions(repository);
    }

    private static NonApprovedEventEntity event(long id) {
        NonApprovedEventEntity entity = new NonApprovedEventEntity();
        entity.setId(id);
        entity.setTitle("Dummy event " + id);
        return entity;
    }
}
