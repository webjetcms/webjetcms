package sk.iway.iwcm.logon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.ui.ModelMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.Password;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.components.users.userdetail.UserDetailsService;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.stat.StatDB;
import sk.iway.iwcm.system.googleauth.GoogleAuthenticator;
import sk.iway.iwcm.system.spring.WebjetAuthentificationProvider;
import sk.iway.iwcm.system.spring.oauth2.OAuth2DynamicSuccessHandler;
import sk.iway.iwcm.system.spring.oauth2.OAuth2LoginHelper;
import sk.iway.iwcm.system.spring.services.WebjetSecurityService;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.users.devices.AdminDeviceService;

/** Verifies administrator login host restrictions and device recognition after authentication. */
class AdminDeviceLoginCompletionTest {
    private static final String EVENT_TARGET = "/admin/v9/?securityEvent=23";
    private static final String LOGON_FORM = "/admin/skins/webjet8/logon-spring";
    private static final String TWO_FACTOR_FORM = "/admin/skins/webjet8/logon-spring-2fa";
    private static final String PASSWORD_FORM = "/admin/skins/webjet8/logon-spring-change-password";
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final UserDetailsRepository repository = mock(UserDetailsRepository.class);
    private final AdminLogonController controller = new AdminLogonController(repository);
    private final UserForm form = new UserForm();
    private final List<MockedStatic<?>> staticMocks = new ArrayList<>();
    private MockedStatic<Constants> constants;
    private MockedStatic<LogonTools> logon;
    private MockedStatic<Password> passwords;
    private MockedStatic<AdminDeviceService> devices;

    @BeforeEach
    void setUp() {
        request.setMethod("POST");
        form.setUsername("device-test-admin");
        form.setPassword("old-password");
        constants = staticMock(Constants.class);
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("autotest");
        MockedStatic<InitServlet> init = staticMock(InitServlet.class);
        init.when(() -> InitServlet.verify(request)).thenReturn(true);
        MockedStatic<Prop> props = staticMock(Prop.class);
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        props.when(() -> Prop.getInstance(request.getServletContext(), request)).thenReturn(prop);
        logon = staticMock(LogonTools.class);
        logon.when(() -> LogonTools.setUserToSession(any(), any())).thenAnswer(invocation -> {
            request.getSession().setAttribute(Constants.USER_KEY, invocation.getArgument(1));
            return null;
        });
        logon.when(() -> LogonTools.clearUserFromSession(any())).thenCallRealMethod();
        logon.when(() -> LogonTools.requireTwoFactor(any(), eq(request), eq(repository))).thenCallRealMethod();
        logon.when(() -> LogonTools.clearTwoFactorChallenge(any())).thenCallRealMethod();
        logon.when(() -> LogonTools.afterSuccessLogon(request, response)).thenCallRealMethod();
        logon.when(() -> LogonTools.logon(eq(form.getUsername()), eq(form.getPassword()), any(Identity.class), any(), eq(request), eq(prop)))
            .thenAnswer(invocation -> {
                Identity user = invocation.getArgument(2);
                user.setUserId(7);
                user.setAdmin(true);
                return "logon_ok_admin";
            });
        passwords = staticMock(Password.class);
        passwords.when(() -> Password.checkPassword(anyBoolean(), anyString(), anyBoolean(), anyInt(), any(), any())).thenReturn(true);
        MockedStatic<DocDB> docs = staticMock(DocDB.class);
        DocDB docDB = mock(DocDB.class);
        when(docDB.getDocsForApprove(anyInt())).thenReturn(List.of());
        docs.when(DocDB::getInstance).thenReturn(docDB);
        staticMock(PageLng.class);
        staticMock(StatDB.class);
        staticMock(Adminlog.class);
        staticMock(UserDetailsService.class);
        devices = staticMock(AdminDeviceService.class);
        devices.when(() -> AdminDeviceService.getAfterLoginRedirect(request)).thenReturn(EVENT_TARGET);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        for (int index = staticMocks.size() - 1; index >= 0; index--) staticMocks.get(index).close();
    }

    /** An unlisted host receives the configured error or redirect even during an existing challenge. */
    @ParameterizedTest
    @CsvSource({"true,/404.jsp", "false,redirect:https://admin.example.test/admin/"})
    void rejectsUnlistedHostBeforeShowingLoginForm(boolean showSimpleError, String expectedView) {
        constants.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("admin.example.test,other-admin.example.test");
        constants.when(() -> Constants.getBoolean("adminLogonShowSimpleErrorMessage")).thenReturn(showSimpleError);
        request.setServerName("public.example.test");
        request.setScheme("https");
        request.setMethod("GET");
        var session = request.getSession();
        session.setAttribute(LogonTools.PENDING_TWO_FACTOR_USER, new Identity());

        assertEquals(expectedView, controller.showForm(form, new ModelMap(), request, session));
    }

    /** An unlisted host cannot authenticate by password or set the administrator OAuth2 context. */
    @Test
    void rejectsLoginActionsBeforeChangingAuthenticationState() {
        constants.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("admin.example.test");
        request.setServerName("public.example.test");

        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, this::submit).getStatusCode());
        logon.verifyNoInteractions();

        request.setMethod("GET");
        assertEquals(HttpStatus.NOT_FOUND,
            assertThrows(ResponseStatusException.class, () -> controller.setAdmin(request)).getStatusCode());
        assertFalse(OAuth2LoginHelper.isAdminLogin(request));
        assertNull(request.getSession(false));
    }

    /** The login form, OAuth2 context and password flow remain available on permitted hosts. */
    @ParameterizedTest
    @CsvSource({
        "'other-admin.example.test,admin.example.test',admin.example.test",
        "'',public.example.test",
        "admin.example.test,localhost",
        "admin.example.test,iwcm.interway.sk"
    })
    void permitsLoginActionsOnAllowedHosts(String adminHosts, String serverName) {
        constants.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn(adminHosts);
        request.setServerName(serverName);
        request.setMethod("GET");

        assertEquals(LOGON_FORM, controller.showForm(form, new ModelMap(), request, request.getSession()));
        assertEquals("OK", controller.setAdmin(request));
        assertTrue(OAuth2LoginHelper.isAdminLoginAndClear(request));

        request.setMethod("POST");
        assertEquals("redirect:" + EVENT_TARGET, submit());
    }

    /** A normal successful login records the authenticated browser and preserves the security-event destination. */
    @Test
    void recordsNormalLoginBeforeRedirect() {
        assertEquals("redirect:" + EVENT_TARGET, submit());
        devices.verify(() -> AdminDeviceService.recordSuccessfulLogin(any(Identity.class), eq(request), eq(response)));
    }

    /** Rejected credentials cannot register a browser or consume an after-login destination. */
    @Test
    void ignoresFailedPasswordAuthentication() {
        logon.when(() -> LogonTools.logon(eq(form.getUsername()), eq(form.getPassword()), any(), any(), eq(request), any()))
            .thenAnswer(invocation -> {
                Map<String, String> errors = invocation.getArgument(3);
                errors.put("ERROR_KEY", "Invalid credentials");
                return "logon_ok_admin";
            });
        assertEquals(LOGON_FORM, submit());
        devices.verifyNoInteractions();
        logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
    }

    /** Password authentication alone must not recognize the browser while a second factor is pending. */
    @Test
    void waitsForSecondFactor() {
        when(repository.getMobileDeviceByUserId(7L)).thenReturn("existing-secret");
        assertEquals(TWO_FACTOR_FORM, submit());
        assertNotNull(request.getSession().getAttribute("adminUser_waitingForToken"));
        verify(repository).getMobileDeviceByUserId(7L);
        devices.verifyNoInteractions();
        logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
    }

    /** An incorrect second factor leaves the browser unrecognized and keeps the challenge active. */
    @Test
    void rejectsIncorrectSecondFactorWithoutRecording() {
        prepareSecondFactor();
        request.setParameter("token", "111111");
        try (var authenticators = mockConstruction(GoogleAuthenticator.class,
                (authenticator, context) -> when(authenticator.getTotpPassword("existing-secret")).thenReturn(222222))) {
            assertEquals(TWO_FACTOR_FORM, submit());
            assertNotNull(request.getSession().getAttribute("adminUser_waitingForToken"));
            devices.verifyNoInteractions();
            logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
        }
    }

    /** A verified second factor records the restored identity and retains the email's security-event link. */
    @Test
    void recordsOnlyAfterCorrectSecondFactor() {
        Identity user = prepareSecondFactor();
        request.setParameter("token", "222222");
        try (var authenticators = mockConstruction(GoogleAuthenticator.class,
                (authenticator, context) -> when(authenticator.getTotpPassword("existing-secret")).thenReturn(222222));
             var queries = mockConstruction(SimpleQuery.class,
                (query, context) -> when(query.forString(anyString(), any())).thenReturn("existing-secret"))) {
            assertEquals("redirect:" + EVENT_TARGET, submit());
            assertNull(request.getSession().getAttribute("adminUser_waitingForToken"));
            devices.verify(() -> AdminDeviceService.recordSuccessfulLogin(user, request, response));
        }
    }

    /** Forced second-factor enrollment saves its new key before completing login. */
    @Test
    void savesForcedSecondFactorEnrollment() {
        prepareSecondFactor();
        request.setParameter("token", "222222");
        request.getSession().setAttribute("QRURL", "enrolling");
        var query = mock(SimpleQuery.class);
        when(query.executeWithUpdateCount(anyString(), eq("existing-secret"), eq(7), isNull())).thenReturn(1);
        try (var authenticators = mockConstruction(GoogleAuthenticator.class,
                (authenticator, context) -> when(authenticator.getTotpPassword("existing-secret")).thenReturn(222222));
             var queries = mockConstruction(SimpleQuery.class, withSettings().defaultAnswer(delegatesTo(query)))) {
            assertEquals("redirect:" + EVENT_TARGET, submit());
            verify(query).executeWithUpdateCount(anyString(), eq("existing-secret"), eq(7), isNull());
        }
    }

    /** Failed forced enrollment cannot complete administrator login. */
    @Test
    void doesNotCompleteWhenForcedSecondFactorEnrollmentFails() {
        prepareSecondFactor();
        request.getSession().setAttribute("QRURL", "enrolling");
        request.setParameter("token", "222222");
        try (var authenticators = mockConstruction(GoogleAuthenticator.class,
                (authenticator, context) -> when(authenticator.getTotpPassword("existing-secret")).thenReturn(222222));
             var queries = mockConstruction(SimpleQuery.class, (query, context) ->
                doThrow(new IllegalStateException("Unavailable")).when(query).executeWithUpdateCount(anyString(), any(), any(), isNull()))) {
            assertThrows(IllegalStateException.class, this::submit);
            assertNull(request.getSession().getAttribute(Constants.USER_KEY));
            logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
        }
    }

    /** Both OAuth2 entry points wait for a local code, including first-time enrollment. */
    @ParameterizedTest
    @CsvSource({"true,false", "false,false", "true,true", "false,true"})
    void oauth2AdminCompletesLocalTwoFactor(boolean adminSection, boolean enroll) throws Exception {
        String existingSecret = enroll ? null : "JBSWY3DPEHPK3PXP";
        startOAuth2AdminLogin(adminSection, enroll, existingSecret);
        var session = request.getSession();
        assertEquals("/admin/logon/", response.getRedirectedUrl());
        assertEquals(TWO_FACTOR_FORM, controller.showForm(form, new ModelMap(), request, session));
        assertNull(session.getAttribute(Constants.USER_KEY));
        assertNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        String secret = (String)session.getAttribute("token");
        assertNotNull(secret);
        assertEquals(enroll, session.getAttribute("QRURL") != null);
        if (!enroll) assertEquals(existingSecret, secret);

        request.setMethod("POST");
        logon.when(() -> LogonTools.invalidateSessionOnFirstPost(request)).thenCallRealMethod();
        request.setParameter("token", "invalid");
        assertEquals(TWO_FACTOR_FORM, submit());
        assertNull(session.getAttribute(Constants.USER_KEY));
        devices.verifyNoInteractions();
        logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());

        assertNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        Identity pending = (Identity)session.getAttribute(LogonTools.PENDING_TWO_FACTOR_USER);
        Authentication localAuthentication = mock(Authentication.class);
        staticMock(WebjetAuthentificationProvider.class).when(() -> WebjetAuthentificationProvider.authenticate(pending)).thenReturn(localAuthentication);
        logon.when(() -> LogonTools.setUserToSession(session, pending)).thenCallRealMethod();
        logon.when(() -> LogonTools.logonUserWithAllChecks(pending, request)).thenCallRealMethod();
        request.setParameter("token", "222222");
        try (var authenticator = mockConstruction(GoogleAuthenticator.class, (mock, ignored) ->
                when(mock.getTotpPassword(secret)).thenReturn(222222));
             var queries = mockConstruction(SimpleQuery.class, (query, ignored) -> {
                when(query.forString(anyString(), any())).thenReturn(existingSecret);
                when(query.executeWithUpdateCount(anyString(), eq(secret), eq(7), isNull())).thenReturn(1);
             })) {
            assertEquals("redirect:" + (adminSection ? EVENT_TARGET : "/members/"), submit());
            assertEquals(pending, session.getAttribute(Constants.USER_KEY));
            assertEquals(localAuthentication, SecurityContextHolder.getContext().getAuthentication());
            assertEquals(SecurityContextHolder.getContext(), session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
            assertNull(session.getAttribute(LogonTools.PENDING_TWO_FACTOR_USER));
            assertNull(session.getAttribute("QRURL"));
            verify(repository).getMobileDeviceByUserId(7L);
            if (enroll) verify(queries.constructed().get(0)).executeWithUpdateCount(anyString(), eq(secret), eq(7), isNull());
            logon.verify(() -> LogonTools.afterSuccessLogon(request, response));
        }
    }

    /** A failure after the local session is established leaves the redirected request anonymous. */
    @ParameterizedTest
    @CsvSource({"true,/admin/logon/", "false,/"})
    void clearsOAuth2LoginOnCompletionFailure(boolean adminSection, String errorRedirect) throws Exception {
        var session = request.getSession();
        var authentication = UsernamePasswordAuthenticationToken.authenticated("editor", null, List.of());
        staticMock(WebjetAuthentificationProvider.class).when(() -> WebjetAuthentificationProvider.authenticate(any(Identity.class)))
            .thenReturn(authentication);
        logon.when(() -> LogonTools.setUserToSession(eq(session), any(Identity.class))).thenCallRealMethod();
        logon.when(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), eq(request))).thenCallRealMethod();
        logon.when(() -> LogonTools.afterSuccessLogon(request, response)).thenAnswer(invocation -> {
            assertNotNull(session.getAttribute(Constants.USER_KEY));
            var saved = assertInstanceOf(SecurityContext.class, session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
            assertEquals(authentication, saved.getAuthentication());
            throw new IllegalStateException("Simulated post-login failure");
        });

        startOAuth2AdminLogin(adminSection, false, null);
        logon.verify(() -> LogonTools.afterSuccessLogon(request, response));
        assertEquals("oauth2_exception", session.getAttribute("oauth2_logon_error"));
        assertEquals(errorRedirect, response.getRedirectedUrl());
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        var nextRequest = new MockHttpServletRequest(request.getServletContext(), "GET", errorRedirect);
        nextRequest.setSession(session);
        var nextResponse = new MockHttpServletResponse();
        var filters = new FilterChainProxy(new DefaultSecurityFilterChain(AnyRequestMatcher.INSTANCE,
            new SecurityContextHolderFilter(new HttpSessionSecurityContextRepository()),
            new AnonymousAuthenticationFilter("test")));
        filters.doFilter(nextRequest, nextResponse, (req, res) -> {
            assertInstanceOf(AnonymousAuthenticationToken.class, SecurityContextHolder.getContext().getAuthentication());
            assertNull(UsersDB.getCurrentUser(session));
            assertFalse(new WebjetSecurityService(session, nextRequest).isLogged());
            nextResponse.setStatus(204);
        });
        assertEquals(204, nextResponse.getStatus());
    }

    /** A different completed enrollment cannot be overwritten by an older pending QR code. */
    @Test
    void rejectsSupersededEnrollment() {
        prepareSecondFactor();
        request.getSession().setAttribute("QRURL", "enrolling");
        request.setParameter("token", "123456");
        try (var authenticator = mockConstruction(GoogleAuthenticator.class, (mock, context) ->
                when(mock.getTotpPassword("existing-secret")).thenReturn(123456));
             var queries = mockConstruction(SimpleQuery.class, (query, context) ->
                when(query.forString(anyString(), any())).thenReturn("another-registered-key"))) {
            assertEquals("redirect:/admin/logon/", submit());
            assertNull(request.getSession().getAttribute(Constants.USER_KEY));
            logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
        }
    }

    /** A mandatory password change delays device recognition until its successful completion. */
    @Test
    void waitsForRequiredPasswordChange() {
        passwords.when(() -> Password.checkPassword(true, form.getPassword(), true, 7, request.getSession(), null)).thenReturn(false);
        assertEquals(PASSWORD_FORM, submit());
        assertNotNull(request.getSession().getAttribute(Constants.USER_KEY + "_changepassword"));
        devices.verifyNoInteractions();
        logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
    }

    /** Completing a mandatory password change must still require the account's configured second factor. */
    @Test
    void requiredPasswordChangeDoesNotSkipSecondFactor() {
        Identity user = new Identity();
        user.setUserId(7);
        user.setAdmin(true);
        user.setValid(true);
        request.getSession().setAttribute(Constants.USER_KEY + "_changepassword", user);
        form.setNewPassword("new-password");
        form.setRetypeNewPassword("new-password");
        when(repository.getPasswordByUserId(7L)).thenReturn("old-password");
        when(repository.getMobileDeviceByUserId(7L)).thenReturn("existing-secret");

        assertEquals(TWO_FACTOR_FORM, controller.edit(form, new ModelMap(), request, response, request.getSession()));
        assertEquals(user, request.getSession().getAttribute("adminUser_waitingForToken"));
        devices.verifyNoInteractions();
        logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
    }

    /** A completed mandatory password change recognizes the device immediately when no second factor is required. */
    @Test
    void recordsCompletedPasswordChangeWithoutSecondFactor() {
        Identity user = new Identity();
        user.setUserId(7);
        user.setAdmin(true);
        user.setValid(true);
        request.getSession().setAttribute(Constants.USER_KEY + "_changepassword", user);
        form.setNewPassword("new-password");
        form.setRetypeNewPassword("new-password");
        when(repository.getPasswordByUserId(7L)).thenReturn("old-password");

        assertEquals("redirect:" + EVENT_TARGET, controller.edit(form, new ModelMap(), request, response, request.getSession()));
        devices.verify(() -> AdminDeviceService.recordSuccessfulLogin(user, request, response));
    }

    /** A blocked browser must wait for email after the configured second factor succeeds. */
    @Test
    void blockedBrowserWaitsForEmailAfterSecondFactor() {
        Identity user = prepareSecondFactor();
        request.setParameter("token", "123456");
        devices.when(() -> AdminDeviceService.requireVerification(request)).thenAnswer(invocation -> {
            assertEquals(Boolean.TRUE, request.getAttribute(AdminDeviceService.SECOND_FACTOR_VERIFIED));
            LogonTools.clearUserFromSession(request.getSession());
            return true;
        });
        try (var authenticator = mockConstruction(GoogleAuthenticator.class, (mock, context) ->
                when(mock.getTotpPassword("existing-secret")).thenReturn(123456));
             var query = mockConstruction(SimpleQuery.class, (mock, context) ->
                when(mock.forString(anyString(), any())).thenReturn("existing-secret"))) {
            assertEquals("redirect:" + AdminDeviceService.VERIFICATION_URL, submit());
            assertNull(request.getSession().getAttribute(Constants.USER_KEY));
            assertNull(request.getSession().getAttribute("adminUser_waitingForToken"));
            logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
        }
    }

    /** Correct credentials still cannot complete a blocked browser login without its email code. */
    @Test
    void blockedBrowserWaitsForEmailWithoutSecondFactor() {
        devices.when(() -> AdminDeviceService.requireVerification(request)).thenReturn(true);
        assertEquals("redirect:" + AdminDeviceService.VERIFICATION_URL, submit());
        logon.verify(() -> LogonTools.afterSuccessLogon(request, response), never());
    }

    private void startOAuth2AdminLogin(boolean adminSection, boolean enroll, String existingSecret) throws Exception {
        staticMock(SetCharacterEncodingFilter.class);
        ApplicationContext context = mock(ApplicationContext.class);
        request.getServletContext().setAttribute("springContext", context);
        constants.when(Constants::getServletContext).thenReturn(request.getServletContext());
        when(context.containsBean("userDetailsRepository")).thenReturn(true);
        when(context.getBean("userDetailsRepository", UserDetailsRepository.class)).thenReturn(repository);
        constants.when(() -> Constants.getBoolean("isGoogleAuthRequiredForAdmin")).thenReturn(enroll);
        when(repository.getMobileDeviceByUserId(7L)).thenReturn(existingSecret);

        var user = new UserDetails();
        user.setUserId(7);
        user.setAdmin(true);
        user.setAuthorized(true);
        user.setLogin("editor");
        user.setEmail("editor@example.org");
        var users = staticMock(UsersDB.class);
        users.when(() -> UsersDB.getUsersByEmail(user.getEmail())).thenReturn(List.of(user));
        var principal = new DefaultOAuth2User(List.of(), Map.of("email", user.getEmail(), "email_verified", true), "email");
        var authentication = new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "test-provider");
        var session = request.getSession();
        users.when(() -> UsersDB.getCurrentUser(session)).thenCallRealMethod();
        if (adminSection) OAuth2LoginHelper.setAdminLogin(request);
        session.setAttribute("afterLogonRedirect", "/members/");
        session.setAttribute("QRURL", "previous enrollment");
        var springContext = SecurityContextHolder.createEmptyContext();
        springContext.setAuthentication(authentication);
        SecurityContextHolder.setContext(springContext);
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, springContext);

        request.setMethod("GET");
        new OAuth2DynamicSuccessHandler().onAuthenticationSuccess(request, response, authentication);
    }

    private Identity prepareSecondFactor() {
        Identity user = new Identity();
        user.setUserId(7);
        user.setAdmin(true);
        user.setValid(true);
        request.getSession().setAttribute("token", "existing-secret");
        request.getSession().setAttribute("adminUser_waitingForToken", user);
        return user;
    }

    private String submit() {
        return controller.submit(form, mock(BindingResult.class), new ModelMap(), request, response);
    }

    private <T> MockedStatic<T> staticMock(Class<T> type) {
        MockedStatic<T> value = mockStatic(type);
        staticMocks.add(value);
        return value;
    }
}
