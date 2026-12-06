package sk.iway.iwcm.components.reservation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import net.sourceforge.stripes.controller.NameBasedActionResolver;

class ReservationAjaxActionTest {

    /** The public list still supports filtering and booking after its deletion event is retired. */
    @Test
    void publicReservationEventsExcludeDeletion() {
        NameBasedActionResolver resolver = new NameBasedActionResolver();
        List<String> events = Arrays.stream(ReservationAjaxAction.class.getMethods())
            .map(resolver::getHandledEvent)
            .toList();

        assertTrue(events.contains("bFilter"));
        assertTrue(events.contains("bSaveReservation"));
        assertFalse(events.contains("bDeleteReservation"));
    }
}
