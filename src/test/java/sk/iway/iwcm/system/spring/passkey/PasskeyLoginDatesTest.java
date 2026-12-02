package sk.iway.iwcm.system.spring.passkey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.sql.Date;
import java.sql.ResultSet;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.users.devices.AdminDeviceService;

/** Verifies account date policy and authentication cleanup after passkey verification. */
class PasskeyLoginDatesTest {
    private static final String LOGIN = "passkey-admin";
    private static final long DAY = 24L * 60 * 60 * 1000;
    private static final Date START = Date.valueOf("2030-01-01");
    private static final Date END = Date.valueOf("2030-01-03");

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    static Stream<Arguments> loginWindows() {
        long start = START.getTime();
        long end = END.getTime() + DAY;
        return Stream.of(
            Arguments.of("valid window", START, END, start + DAY, true),
            Arguments.of("future start", START, END, start - 1, false),
            Arguments.of("expired end", START, END, end + 1, false),
            Arguments.of("exact start is excluded", START, END, start, false),
            Arguments.of("after start is allowed", START, END, start + 1, true),
            Arguments.of("last millisecond of end date", START, END, end - 1, true),
            Arguments.of("end plus 24 hours is excluded", START, END, end, false),
            Arguments.of("no date restrictions", null, null, start, true),
            Arguments.of("end date without start", null, END, end - 1, true),
            Arguments.of("start date without end", START, null, start + 1, true)
        );
    }

    /** Uses the password-login date evaluator, including its strict boundaries and nullable dates. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("loginWindows")
    void enforcesPasswordLoginDatesBeforeCreatingSession(String scenario, Date start, Date end, long now,
            boolean allowed) throws Exception {
        MockHttpServletRequest request = authenticatedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        ResultSet row = mock(ResultSet.class);
        when(row.getDate("allow_login_start")).thenReturn(start);
        when(row.getDate("allow_login_end")).thenReturn(end);
        UserDetails user = mock(UserDetails.class);
        when(user.getLogin()).thenReturn(LOGIN);
        when(user.isAdmin()).thenReturn(true);
        when(user.isAuthorized()).thenReturn(true);

        try (var users = mockStatic(UsersDB.class); var logon = mockStatic(LogonTools.class);
             var tools = mockStatic(Tools.class); var audit = mockStatic(Adminlog.class);
             var devices = mockStatic(AdminDeviceService.class)) {
            tools.when(Tools::getNow).thenReturn(now);
            logon.when(() -> LogonTools.checkAllowLoginDates(row)).thenCallRealMethod();
            logon.when(() -> LogonTools.clearUserFromSession(request.getSession())).thenCallRealMethod();
            // UsersDB.fillUserDetails computes this flag with the same evaluator when loading the account.
            boolean allowDateLogin = LogonTools.checkAllowLoginDates(row);
            when(user.isAllowDateLogin()).thenReturn(allowDateLogin);
            assertEquals(allowed, user.isAllowDateLogin(), scenario);
            users.when(() -> UsersDB.getUser(LOGIN)).thenReturn(user);
            devices.when(() -> AdminDeviceService.getAfterLoginRedirect(request)).thenReturn("/admin/v9/");

            new PasskeyAuthSuccessHandler().onAuthenticationSuccess(request, response, authentication);

            if (allowed) {
                assertEquals("/admin/v9/", response.getRedirectedUrl());
                ArgumentCaptor<Identity> identity = ArgumentCaptor.forClass(Identity.class);
                logon.verify(() -> LogonTools.logonUserWithAllChecks(identity.capture(), eq(request)));
                assertTrue(identity.getValue().isValid());
                assertEquals(LOGIN, identity.getValue().getLogin());
                logon.verify(() -> LogonTools.clearUserFromSession(request.getSession()), never());
                devices.verify(() -> AdminDeviceService.requireVerification(request));
                logon.verify(() -> LogonTools.afterSuccessLogon(request, response));
            } else {
                assertEquals("/admin/logon/?error=passkey_access_denied", response.getRedirectedUrl());
                assertAuthenticationCleared(request);
                logon.verify(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), eq(request)), never());
                logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
                devices.verifyNoInteractions();
                audit.verifyNoInteractions();
            }
        }
    }

    /** Existing rejection paths must also discard the Spring authentication saved before the handler. */
    @ParameterizedTest
    @ValueSource(strings = {"missing", "non-admin", "exception"})
    void clearsAuthenticationWhenAccountCannotLogIn(String scenario) throws Exception {
        MockHttpServletRequest request = authenticatedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        try (var users = mockStatic(UsersDB.class); var logon = mockStatic(LogonTools.class);
             var devices = mockStatic(AdminDeviceService.class); var audit = mockStatic(Adminlog.class)) {
            logon.when(() -> LogonTools.clearUserFromSession(request.getSession())).thenCallRealMethod();
            String error = "passkey_user_not_found";
            if ("non-admin".equals(scenario)) {
                users.when(() -> UsersDB.getUser(LOGIN)).thenReturn(new UserDetails());
                error = "passkey_access_denied";
            } else if ("exception".equals(scenario)) {
                users.when(() -> UsersDB.getUser(LOGIN)).thenThrow(new IllegalStateException("Dummy lookup failure"));
                error = "passkey_exception";
            }

            new PasskeyAuthSuccessHandler().onAuthenticationSuccess(request, response, authentication);

            assertEquals("/admin/logon/?error=" + error, response.getRedirectedUrl());
            assertAuthenticationCleared(request);
            logon.verify(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), eq(request)), never());
            logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
            devices.verifyNoInteractions();
            audit.verifyNoInteractions();
        }
    }

    private static MockHttpServletRequest authenticatedRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(LOGIN, "N/A", List.of()));
        SecurityContextHolder.setContext(context);
        new RequestAttributeSecurityContextRepository().saveContext(context, request, null);
        request.getSession().setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
        Identity previousIdentity = new Identity();
        previousIdentity.setValid(true);
        previousIdentity.setAdmin(true);
        previousIdentity.setAuthorized(true);
        request.getSession().setAttribute(Constants.USER_KEY, previousIdentity);
        request.getSession().setAttribute(AdminDeviceService.SESSION_DEVICE_ID, 42L);
        return request;
    }

    private static void assertAuthenticationCleared(MockHttpServletRequest request) {
        assertNull(request.getSession().getAttribute(Constants.USER_KEY));
        assertNull(request.getSession().getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
        assertNull(request.getSession().getAttribute(AdminDeviceService.SESSION_DEVICE_ID));
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNull(new RequestAttributeSecurityContextRepository().loadDeferredContext(request).get().getAuthentication());
    }
}
