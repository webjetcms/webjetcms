package sk.iway.iwcm.components.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.ErrorResolution;
import net.sourceforge.stripes.action.ForwardResolution;
import net.sourceforge.stripes.action.Resolution;
import net.sourceforge.stripes.controller.StripesFilter;
import net.sourceforge.stripes.controller.StripesRequestWrapper;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.calendar.CalendarDB;
import sk.iway.iwcm.calendar.CalendarDetails;
import sk.iway.iwcm.calendar.CalendarInvitationDetails;
import sk.iway.iwcm.calendar.EventTypeDB;
import sk.iway.iwcm.calendar.EventTypeDetails;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.test.BaseWebjetTest;

class CalendarActionBeanSecurityTest extends BaseWebjetTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest(Constants.getServletContext());
    private final CalendarActionBean action = new CalendarActionBean();
    private final Prop messages = mock(Prop.class);
    private MockedStatic<CalendarDB> calendar;
    private MockedStatic<EventTypeDB> types;
    private MockedStatic<Modules> modules;
    private MockedStatic<Prop> props;

    @BeforeEach
    void setUp() {
        calendar = mockStatic(CalendarDB.class);
        types = mockStatic(EventTypeDB.class);
        modules = mockStatic(Modules.class);
        props = mockStatic(Prop.class);
        Modules available = mock(Modules.class);
        when(available.isAllowedForDomain(anyString())).thenReturn(true);
        when(available.isAvailable(anyString())).thenReturn(true);
        modules.when(Modules::getInstance).thenReturn(available);
        props.when(() -> Prop.getInstance(request)).thenReturn(messages);
        props.when(() -> Prop.getInstance(anyString())).thenReturn(messages);

        ActionBeanContext context = new ActionBeanContext();
        context.setRequest(request);
        action.setContext(context);
        action.setApproveEventId(17);
        action.setOdporuceneId("17,18");
        action.setOdporucitAkcia(1);
        action.setCalendarId(17);
        action.setUserId(42);
        action.setAkcia("save");
    }

    @AfterEach
    void tearDown() {
        props.close();
        modules.close();
        types.close();
        calendar.close();
    }

    private Identity login(boolean admin) {
        Identity user = new Identity();
        user.setUserId(42);
        user.setValid(true);
        user.setAdmin(admin);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        return user;
    }

    private static void assertForbidden(Resolution result) {
        assertEquals(HttpServletResponse.SC_FORBIDDEN, assertInstanceOf(ErrorResolution.class, result).getErrorCode());
    }

    private static void assertBadRequest(Resolution result) {
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, assertInstanceOf(ErrorResolution.class, result).getErrorCode());
    }

    private void assertAdminActionsForbidden() {
        action.setApproveStatus(1);
        assertForbidden(action.pridajAkciu());
        assertForbidden(action.editujTyp());
        assertForbidden(action.schvalujem());
        assertForbidden(action.odporucujem());
        calendar.verifyNoInteractions();
        types.verifyNoInteractions();
    }

    @Test
    void anonymousVisitorCannotWriteThroughProtectedActions() {
        assertForbidden(action.saveRemoveUserId());
        assertAdminActionsForbidden();
    }

    @Test
    void regularUserCannotManageCalendar() {
        login(false);
        assertAdminActionsForbidden();
    }

    @Test
    void approvalPermissionAloneDoesNotGrantCalendarAccess() {
        login(true).addDisabledItem("cmp_calendar");
        assertAdminActionsForbidden();
    }

    @Test
    void calendarEditorCanCreateEventsAndEditTypesButCannotApproveOrSuggest() {
        login(true).addDisabledItem("cmp_calendar_approve");
        action.setApproveStatus(1);
        assertForbidden(action.schvalujem());
        assertForbidden(action.odporucujem());
        calendar.verifyNoInteractions();
        types.verifyNoInteractions();

        EventTypeDetails type = new EventTypeDetails();
        type.setSchvalovatelId(87);
        types.when(() -> EventTypeDB.getTypeById(3)).thenReturn(type);
        action.getEvent().setTypeId(3);
        action.getEvent().setCreatorId(87);
        action.getEvent().setCalendarId(99);
        calendar.when(() -> CalendarDB.saveEventToDB(action.getEvent())).thenReturn(true);
        action.pridajAkciu();
        calendar.verify(() -> CalendarDB.saveEventToDB(action.getEvent()));
        assertEquals(42, action.getEvent().getCreatorId());
        assertTrue(action.getEvent().getCalendarId() < 1);
        assertEquals(-1, action.getEvent().getApprove());

        action.editujTyp();
        types.verify(() -> EventTypeDB.updateType(action.getEventType()));
    }

    @Test
    void cannotCreateEventWithUnknownType() {
        login(true);
        action.getEvent().setTypeId(99);
        assertBadRequest(action.pridajAkciu());
        calendar.verifyNoInteractions();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void evenAdministratorsCannotRespondForSomeoneElse(boolean admin) {
        login(admin);
        action.setUserId(87);
        assertForbidden(action.saveRemoveUserId());
        calendar.verifyNoInteractions();
    }

    @ParameterizedTest
    @CsvSource({"save,A,false", "remove,D,false", "save,A,true", "remove,D,true"})
    void userCanRespondToOwnInvitation(String operation, String status, boolean create) {
        login(false);
        action.setAkcia(operation);
        CalendarInvitationDetails invitation = new CalendarInvitationDetails();
        invitation.setCalendarInvitationId(23);
        if (create) {
            calendar.when(() -> CalendarDB.getInvitationByUser(17, 42)).thenReturn(null, invitation);
            calendar.when(() -> CalendarDB.saveCalendarInvitation(17, 42)).thenReturn(true);
        } else {
            calendar.when(() -> CalendarDB.getInvitationByUser(17, 42)).thenReturn(invitation);
        }
        calendar.when(() -> CalendarDB.setCalendarInvitationStatus(23, status)).thenReturn(true);
        action.saveRemoveUserId();
        assertEquals(Boolean.TRUE, request.getAttribute("saveOk"));
        if (create) calendar.verify(() -> CalendarDB.saveCalendarInvitation(17, 42));
        calendar.verify(() -> CalendarDB.setCalendarInvitationStatus(23, status));
    }

    private void prepareDecision(int state, int assignedType) {
        login(true);
        CalendarDetails event = new CalendarDetails();
        event.setTypeId(3);
        event.setApprove(state);
        calendar.when(() -> CalendarDB.getEvent(17)).thenReturn(event);
        types.when(() -> EventTypeDB.getTypeBySchvalovatelId(42)).thenReturn(Map.of(assignedType, new EventTypeDetails()));
    }

    @ParameterizedTest
    @CsvSource({"-1,4", "0,3", "1,3"})
    void onlyAssignedApproverCanDecidePendingEvents(int state, int assignedType) {
        prepareDecision(state, assignedType);
        action.setApproveStatus(1);
        assertForbidden(action.schvalujem());
        calendar.verify(() -> CalendarDB.getEvent(17));
        calendar.verifyNoMoreInteractions();
    }

    @Test
    void missingEventCannotBeApproved() {
        login(true);
        action.setApproveStatus(1);
        assertForbidden(action.schvalujem());
        calendar.verify(() -> CalendarDB.getEvent(17));
        calendar.verifyNoMoreInteractions();
    }

    @Test
    void missingOrInvalidDecisionCannotChangeApprovalStatus() {
        login(true);
        assertBadRequest(action.schvalujem());
        action.setApproveStatus(2);
        assertBadRequest(action.schvalujem());
        calendar.verifyNoInteractions();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void assignedApproverCanDecidePendingEvent(int decision) {
        prepareDecision(-1, 3);
        action.setApproveStatus(decision);
        calendar.when(() -> CalendarDB.saveApproveStatus(17, decision, true)).thenReturn(true);
        action.schvalujem();
        calendar.verify(() -> CalendarDB.saveApproveStatus(17, decision, true));
    }

    @Test
    void administratorWithBothPermissionsCanSuggestEvents() {
        login(true);
        calendar.when(() -> CalendarDB.setSuggestEvents(1, "17,18")).thenReturn(true);
        action.odporucujem();
        assertEquals(Boolean.TRUE, request.getAttribute("saveOk"));
        calendar.verify(() -> CalendarDB.setSuggestEvents(1, "17,18"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void publicSubmissionStillUsesSpamProtectionAndReportsSaveResult(boolean saved) throws Exception {
        request.addParameter("event.title", "Meeting");
        request.addParameter("event.typeId", "7");
        request.addParameter("event.approve", "1");
        request.addParameter("domain", "https://form.example.invalid");
        request.addParameter("approverMail", "form@example.invalid");
        bind("pridajAkciuVerejnost");
        assertNull(action.getDomain());
        assertNull(action.getApproverMail());
        var form = action.getContext().getRequest();
        try (var spam = mockStatic(SpamProtection.class)) {
            spam.when(() -> SpamProtection.canPost("form", null, form)).thenReturn(true);
            calendar.when(() -> CalendarDB.saveEventPublicToDB(action.getEvent(), form, messages)).thenReturn(saved);
            when(messages.getText("components.calendar.akciaSaved")).thenReturn("Saved");
            when(messages.getText("editor.perex_group.chyba_pri_ukladani")).thenReturn("Save failed");
            assertInstanceOf(ForwardResolution.class, action.pridajAkciuVerejnost());
            spam.verify(() -> SpamProtection.canPost("form", null, form));
            calendar.verify(() -> CalendarDB.saveEventPublicToDB(action.getEvent(), form, messages));
            assertEquals("Meeting", action.getEvent().getTitle());
            assertEquals(7, action.getEvent().getTypeId());
            assertEquals(-1, action.getEvent().getApprove());
            assertEquals(saved ? "Saved" : null, form.getAttribute("saveOk"));
            assertEquals(saved ? null : "Save failed", form.getAttribute("errorText"));
        }
    }

    @Test
    void publicSearchAndFilterStillAcceptFormParameters() throws Exception {
        request.addParameter("vyraz", "Meeting");
        request.addParameter("region", "North");
        request.addParameter("eventTypes", "3", "5");
        bind("filtruj");
        action.filtruj();
        calendar.verify(() -> CalendarDB.getEventsByRegionAndType(action.getRequest(), new int[] {3, 5}, "North"));
        action.fullTextSearch();
        calendar.verify(() -> CalendarDB.fullTextSearch("Meeting"));
    }

    @Test
    void formBindingKeepsSessionIdentityAndCachedTypeSeparateFromFormFields() throws Exception {
        Identity user = login(false);
        EventTypeDetails cached = new EventTypeDetails();
        cached.setTypeId(3);
        cached.setName("Original");
        cached.setSchvalovatelId(87);
        types.when(() -> EventTypeDB.getTypeById(3)).thenReturn(cached);
        request.addParameter("typeId", "3");
        request.addParameter("eventType.name", "Edited");
        request.addParameter("currentUser.userId", "87");
        request.addParameter("approveEventId", "21");
        bind("editujTyp");
        assertEquals(42, user.getUserId());
        assertEquals("Original", cached.getName());
        assertEquals("Edited", action.getEventType().getName());
        assertEquals(3, action.getEventType().getTypeId());
        assertEquals(87, action.getEventType().getSchvalovatelId());
        assertEquals(21, action.getApproveEventId());
    }

    private void bind(String event) throws Exception {
        request.setAttribute("path_filter_orig_path", "/calendar/");
        ActionBeanContext context = action.getContext();
        context.setServletContext(request.getServletContext());
        context.setRequest(new StripesRequestWrapper(request) {
            @Override
            public Locale getLocale() {
                return request.getLocale();
            }
        });
        context.setEventName(event);
        action.setContext(context);
        var errors = StripesFilter.getConfiguration().getActionBeanPropertyBinder().bind(action, context, true);
        assertTrue(errors.isEmpty(), errors::toString);
    }
}
