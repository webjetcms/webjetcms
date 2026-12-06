package sk.iway.iwcm.components.reservation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import sk.iway.iwcm.test.BaseWebjetTest;

import net.sourceforge.stripes.controller.NameBasedActionResolver;

class ReservationAjaxActionTest extends BaseWebjetTest {

    /** Existing approval emails navigate to the correct admin row, including under a context path. */
    @Test
    void oldApprovalLinkOnlyRedirects() throws Exception {
        ReservationBean reservation = new ReservationBean();
        reservation.setReservationId(31);
        reservation.setHashValue("old-link");
        ReservationAjaxAction action = new ReservationAjaxAction();
        action.setReservation(reservation);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/cms");
        MockHttpServletResponse response = new MockHttpServletResponse();
        action.accept().execute(request, response);
        assertEquals("/cms/apps/reservation/admin/#dt-filter-id=31", response.getRedirectedUrl());
    }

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
