package sk.iway.iwcm.components.reservation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.ForwardResolution;
import net.sourceforge.stripes.controller.NameBasedActionResolver;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.test.BaseWebjetTest;

class ReservationAjaxActionTest extends BaseWebjetTest {

    /** Both legacy object actions must enforce the module permission before changing the object or its prices and times. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void objectWritesRequireReservationPermission(boolean hasPermission) {
        int objectId = 17;
        var object = new ReservationObjectBean();
        object.setReservationObjectId(objectId);
        var admin = mock(Identity.class);
        when(admin.isAdmin()).thenReturn(true);
        when(admin.isEnabledItem("cmp_reservation")).thenReturn(hasPermission);
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute(Constants.USER_KEY, admin);
        request.setParameter("reservationObject.reservationObjectId", Integer.toString(objectId));
        var context = new ActionBeanContext();
        context.setRequest(request);
        var action = new ReservationAjaxAction();

        var prices = mock(ReservationObjectPriceDB.class);
        var price = mock(ReservationObjectPriceBean.class);
        when(prices.getByReservationObjectId(objectId)).thenReturn(List.of(price));
        var objectTimes = mock(ReservationObjectTimesDB.class);
        var time = mock(ReservationObjectTimesBean.class);
        when(time.getDen()).thenReturn(1);
        when(time.getCasOd()).thenReturn("08:00");
        when(time.getCasDo()).thenReturn("17:00");
        when(objectTimes.getByReservationObjectId(objectId)).thenReturn(List.of(time));
        try (var manager = mockStatic(ReservationManager.class);
             var priceStore = mockStatic(ReservationObjectPriceDB.class);
             var timeStore = mockStatic(ReservationObjectTimesDB.class);
             var messages = mockStatic(Prop.class)) {
            manager.when(() -> ReservationManager.getReservationObjectById(objectId)).thenReturn(object);
            priceStore.when(ReservationObjectPriceDB::getInstance).thenReturn(prices);
            timeStore.when(ReservationObjectTimesDB::getInstance).thenReturn(objectTimes);
            messages.when(() -> Prop.getInstance(request)).thenReturn(mock(Prop.class));
            action.setContext(context);

            var save = assertInstanceOf(ForwardResolution.class, action.bSaveReservationObject());
            var delete = assertInstanceOf(ForwardResolution.class, action.bDeleteReservationObject());
            String expectedPath = hasPermission ? ReservationAjaxAction.RESOLUTION_CLOSE : ReservationAjaxAction.RESOLUTION_NOT_LOGGED;
            assertEquals(expectedPath, save.getPath());
            assertEquals(expectedPath, delete.getPath());
            var writes = times(hasPermission ? 1 : 0);
            manager.verify(() -> ReservationManager.addEditReservationObject(object, objectId), writes);
            manager.verify(() -> ReservationManager.deleteReservationObject(objectId), writes);
            verify(price, writes).delete();
            verify(time, writes).save();
            verify(time, writes).delete();
        }
    }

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
