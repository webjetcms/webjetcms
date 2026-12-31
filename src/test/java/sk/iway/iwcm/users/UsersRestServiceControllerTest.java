package sk.iway.iwcm.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.components.domainRedirects.DomainRedirectDB;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.googleauth.GoogleAuthenticator;
import sk.iway.iwcm.system.stripes.CSRF;

class UsersRestServiceControllerTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final UserDetailsRepository users = mock(UserDetailsRepository.class);
    private final UsersRestServiceController controller = new UsersRestServiceController(users);
    private final Identity admin = new Identity();

    private AutoCloseable mocks;
    @Mock private MockedStatic<Constants> constants;
    @Mock private MockedStatic<Prop> props;
    @Mock private MockedStatic<LogonTools> logon;
    @Mock private MockedStatic<CSRF> csrf;
    @Mock private MockedStatic<DomainRedirectDB> aliases;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        admin.setUserId(37);
        admin.setLoginName("admin");
        admin.setAdmin(true);
        request.getSession().setAttribute(Constants.USER_KEY, admin);
        constants.when(() -> Constants.getBoolean("2factorAuthEnabled")).thenReturn(true);
        constants.when(Constants::getInstallName).thenReturn("test");
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        props.when(() -> Prop.getInstance(request)).thenReturn(prop);
        csrf.when(() -> CSRF.verifyTokenAjax(request)).thenReturn(true);
        csrf.when(() -> CSRF.verifyTokenAndDeleteIt(request)).thenReturn(true);
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    /** The setup GET reads the current key and exposes only its true-or-empty status. */
    @ParameterizedTest
    @CsvSource(value = {"true,true", "false,''"})
    void returnsExistingStatusContract(boolean enabled, String expected) {
        when(users.getMobileDeviceByUserId(37L)).thenReturn(enabled ? "autotest-secret" : "");

        assertEquals(expected, controller.getGauth(request));
        verify(users).getMobileDeviceByUserId(37L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "test-device"})
    void legacySecretOnlyFormCannotChangeTheDevice(String secret) throws Exception {
        MockMvcBuilders.standaloneSetup(controller).build()
                .perform(post("/admin/users/2factorauth")
                        .session((MockHttpSession) request.getSession())
                        .param("secret", secret))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(users);
    }

    @ParameterizedTest
    @ValueSource(strings = {"disable", "replace", "enable", ""})
    void csrfAloneCannotChangeAnExistingFactor(String action) {
        when(users.getMobileDeviceByUserId(37L)).thenReturn("test-device");
        reject(action);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "incorrect"})
    void firstEnrollmentRequiresReauthenticationEvenWithAValidNewCode(String password) {
        String issued = prepareEnrollment();
        request.setParameter("password", password);
        request.setParameter("newCode", "123456");
        try (var codes = mockConstruction(GoogleAuthenticator.class, (auth, context) ->
                when(auth.authorize(issued, 123456)).thenReturn(true))) {
            assertEquals("logon.err.wrongPass", controller.setGauth("enable", request));
            logon.verify(() -> LogonTools.setLoginBlocked(request));
            verify(users, never()).enrollMobileDevice(any(), any(), any());
            verify(users, never()).enrollMobileDeviceWithoutPassword(any(), any());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void passwordlessEnrollmentStillRequiresTheIssuedCodeAndAnEmptyDevice(int updated) {
        constants.when(() -> Constants.getBoolean("2factorAuthAllowEnrollmentWithoutPassword")).thenReturn(true);
        String issued = new JSONObject(controller.getGauthNew(request)).getString("secret");
        when(users.enrollMobileDeviceWithoutPassword(37L, issued)).thenReturn(updated);
        try (var codes = mockConstruction(GoogleAuthenticator.class, (auth, context) ->
                when(auth.authorize(issued, 123456)).thenReturn(true))) {
            request.setParameter("newCode", "654321");
            assertEquals("admin.logon.2fa.wrongCode", controller.setGauth("enable", request));
            verify(users, never()).enrollMobileDeviceWithoutPassword(any(), any());
            csrf.verify(() -> CSRF.verifyTokenAndDeleteIt(request), never());

            request.setParameter("newCode", "123456");
            assertEquals(updated == 1 ? "" : "user.gauth.reload", controller.setGauth("enable", request));
            verify(users).enrollMobileDeviceWithoutPassword(37L, issued);
            verify(users, never()).getPasswordByUserId(any());
            verify(users, never()).getPasswordSaltByUserId(any());
            verify(users, never()).enrollMobileDevice(any(), any(), any());
            csrf.verify(() -> CSRF.verifyTokenAndDeleteIt(request));
            assertEquals("user.gauth.reload", controller.setGauth("enable", request));
        }
    }

    @Test
    void enrollmentRequiresProofOfTheIssuedKeyAndAllowsCorrection() {
        String issued = prepareEnrollment();
        request.setParameter("secret", "ignored");
        when(users.enrollMobileDevice(37L, issued, "stored")).thenReturn(1);
        try (var codes = mockConstruction(GoogleAuthenticator.class, (auth, context) ->
                when(auth.authorize(issued, 12345)).thenReturn(true))) {
            reject("enable");
            request.setParameter("newCode", "12345");
            reject("enable");
            request.setParameter("newCode", "123456");
            reject("enable");
            csrf.verify(() -> CSRF.verifyTokenAndDeleteIt(request), never());
            request.setParameter("newCode", "012345");
            assertEquals("", controller.setGauth("enable", request));
            verify(users).enrollMobileDevice(37L, issued, "stored");
            csrf.verify(() -> CSRF.verifyTokenAndDeleteIt(request));
            assertEquals("user.gauth.reload", controller.setGauth("enable", request));
        }
    }

    @ParameterizedTest
    @CsvSource({"false, false", "false, true", "true, false", "true, true"})
    void replacementRequiresBothDevices(boolean mandatory, boolean allowPasswordlessEnrollment) {
        constants.when(() -> Constants.getBoolean("isGoogleAuthRequiredForAdmin")).thenReturn(mandatory);
        constants.when(() -> Constants.getBoolean("2factorAuthAllowEnrollmentWithoutPassword")).thenReturn(allowPasswordlessEnrollment);
        when(users.getMobileDeviceByUserId(37L)).thenReturn("current");
        String issued = new JSONObject(controller.getGauthNew(request)).getString("secret");
        when(users.changeMobileDevice(37L, issued, "current")).thenReturn(1);
        try (var codes = mockConstruction(GoogleAuthenticator.class, (auth, context) -> {
            when(auth.authorize("current", 111111)).thenReturn(true);
            when(auth.authorize(issued, 222222)).thenReturn(true);
        })) {
            request.setParameter("currentCode", "111111");
            request.setParameter("newCode", "111111");
            reject("replace");
            request.setParameter("currentCode", "222222");
            request.setParameter("newCode", "222222");
            reject("replace");
            logon.verify(() -> LogonTools.setLoginBlocked(request), times(2));
            csrf.verify(() -> CSRF.verifyTokenAndDeleteIt(request), never());
            request.setParameter("currentCode", "111111");
            assertEquals("", controller.setGauth("replace", request));
            verify(users).changeMobileDevice(37L, issued, "current");
            csrf.verify(() -> CSRF.verifyTokenAndDeleteIt(request));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"enable", "unknown"})
    void existingDeviceRejectsInvalidActionsEvenWithBothCodes(String action) {
        when(users.getMobileDeviceByUserId(37L)).thenReturn("current");
        String issued = new JSONObject(controller.getGauthNew(request)).getString("secret");
        request.setParameter("currentCode", "111111");
        request.setParameter("newCode", "222222");
        try (var codes = mockConstruction(GoogleAuthenticator.class, (auth, context) -> {
            when(auth.authorize("current", 111111)).thenReturn(true);
            when(auth.authorize(issued, 222222)).thenReturn(true);
        })) {
            reject(action);
            csrf.verify(() -> CSRF.verifyTokenAndDeleteIt(request), never());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void onlyTheCurrentDeviceCanDisableOptionalVerification(boolean allowPasswordlessEnrollment) {
        constants.when(() -> Constants.getBoolean("2factorAuthAllowEnrollmentWithoutPassword")).thenReturn(allowPasswordlessEnrollment);
        when(users.getMobileDeviceByUserId(37L)).thenReturn("current");
        when(users.changeMobileDevice(37L, "", "current")).thenReturn(1);
        try (var codes = mockConstruction(GoogleAuthenticator.class, (auth, context) ->
                when(auth.authorize("current", 123456)).thenReturn(true))) {
            request.setParameter("currentCode", "654321");
            reject("disable");
            request.setParameter("currentCode", "123456");
            constants.when(() -> Constants.getBoolean("isGoogleAuthRequiredForAdmin")).thenReturn(true);
            reject("disable");
            constants.when(() -> Constants.getBoolean("isGoogleAuthRequiredForAdmin")).thenReturn(false);
            assertEquals("", controller.setGauth("disable", request));
            verify(users).changeMobileDevice(37L, "", "current");
        }
    }

    @Test
    void staleDeviceCannotOverwriteANewerChange() {
        when(users.getMobileDeviceByUserId(37L)).thenReturn("previous");
        request.setParameter("currentCode", "123456");
        try (var codes = mockConstruction(GoogleAuthenticator.class, (auth, context) ->
                when(auth.authorize("previous", 123456)).thenReturn(true))) {
            assertEquals("user.gauth.reload", controller.setGauth("disable", request));
            verify(users).changeMobileDevice(37L, "", "previous");
        }
    }

    @Test
    void expiredEnrollmentMustBeRestarted() {
        try (var clock = mockStatic(Tools.class, CALLS_REAL_METHODS)) {
            clock.when(Tools::getNow).thenReturn(1000L);
            prepareEnrollment();
            clock.when(Tools::getNow).thenReturn(601000L);
            assertEquals("user.gauth.reload", controller.setGauth("enable", request));
            verify(users, never()).enrollMobileDevice(any(), any(), any());
        }
    }

    @Test
    void enrollmentIsBoundToTheOriginalAccount() {
        prepareEnrollment();
        admin.setUserId(38);
        assertEquals("user.gauth.reload", controller.setGauth("enable", request));
        verify(users, never()).enrollMobileDevice(any(), any(), any());
    }

    @Test
    void unauthenticatedAndNonAdminRequestsAreRejected() {
        admin.setAdmin(false);
        assertThrows(ResponseStatusException.class, () -> controller.getGauthNew(request));
        assertThrows(ResponseStatusException.class, () -> controller.setGauth("disable", request));
        request.getSession().removeAttribute(Constants.USER_KEY);
        assertThrows(ResponseStatusException.class, () -> controller.setGauth("enable", request));
    }

    @Test
    void csrfAndLoginBlockAreEnforcedBeforeChangingTheDevice() {
        when(users.getMobileDeviceByUserId(37L)).thenReturn("current");
        request.setParameter("currentCode", "123456");
        try (var codes = mockConstruction(GoogleAuthenticator.class, (auth, context) ->
                when(auth.authorize("current", 123456)).thenReturn(true))) {
            csrf.when(() -> CSRF.verifyTokenAjax(request)).thenReturn(false);
            reject("disable");
            csrf.when(() -> CSRF.verifyTokenAjax(request)).thenReturn(true);
            logon.when(() -> LogonTools.isLoginBlocked(request)).thenReturn(true);
            reject("disable");
            logon.when(() -> LogonTools.isLoginBlocked(request)).thenReturn(false);
            csrf.when(() -> CSRF.verifyTokenAndDeleteIt(request)).thenReturn(false);
            reject("disable");
        }
    }

    private String prepareEnrollment() {
        when(users.getPasswordByUserId(37L)).thenReturn("stored");
        when(users.getPasswordSaltByUserId(37L)).thenReturn("salt");
        logon.when(() -> LogonTools.isPasswordCorrect("correct", "salt", "stored")).thenReturn(true);
        request.setParameter("password", "correct");
        return new JSONObject(controller.getGauthNew(request)).getString("secret");
    }

    private void reject(String action) {
        assertFalse(controller.setGauth(action, request).isEmpty());
        verify(users, never()).updateMobileDeviceByUserId(any(), any());
        verify(users, never()).enrollMobileDevice(any(), any(), any());
        verify(users, never()).enrollMobileDeviceWithoutPassword(any(), any());
        verify(users, never()).changeMobileDevice(any(), any(), any());
    }
}
