package sk.iway.iwcm.logon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ModelMap;

import sk.iway.Password;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.components.users.userdetail.UserDetailsService;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.stat.StatDB;
import sk.iway.iwcm.system.googleauth.GoogleAuthenticator;
import sk.iway.iwcm.users.UserChangePasswordService;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;

class AdminLogonControllerTest {

    private static final String TWO_FACTOR_FORM = "/admin/skins/webjet8/logon-spring-2fa";
    private static final String CHANGE_PASSWORD_FORM = "/admin/skins/webjet8/logon-spring-change-password";
    private static final String CHANGE_PASSWORD = Constants.USER_KEY + "_changepassword";
    private static final String PASSWORD_72_BYTES = "Ab9!é".repeat(12);
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/logon/");
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final UserDetailsRepository users = mock(UserDetailsRepository.class);
    private final AdminLogonController controller = new AdminLogonController(users);

    private AutoCloseable mocks;
    @Mock private MockedStatic<Constants> constants;
    @Mock private MockedStatic<InitServlet> init;
    @Mock private MockedStatic<Prop> props;
    @Mock private Prop prop;
    @Mock private MockedStatic<LogonTools> logon;
    @Mock private MockedStatic<Password> passwords;
    @Mock private MockedStatic<PageLng> language;
    @Mock private MockedStatic<DocDB> docs;
    @Mock private MockedStatic<GroupsDB> groups;
    @Mock private DocDB docDB;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        constants.when(Constants::getInstallName).thenReturn("test");
        init.when(() -> InitServlet.verify(request)).thenReturn(true);
        request.setParameter("language", "en");
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(() -> Constants.getString("defaultLanguage")).thenReturn("sk");
        props.when(() -> Prop.getInstance(request.getServletContext(), request)).thenCallRealMethod();
        props.when(() -> Prop.getLng(request, false)).thenCallRealMethod();
        props.when(() -> Prop.getInstance(eq(request.getServletContext()), anyString(), eq(false))).thenReturn(prop);
        when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
        docs.when(DocDB::getInstance).thenReturn(docDB);
        GroupsDB groupsDB = mock(GroupsDB.class);
        groups.when(GroupsDB::getInstance).thenReturn(groupsDB);
        GroupDetails root = new GroupDetails();
        root.setDomainName("example.test");
        when(groupsDB.getGroup(42)).thenReturn(root);
        logon.when(() -> LogonTools.logon(eq("admin"), eq("initial"), any(), any(), eq(request), any()))
            .thenAnswer(call -> {
                Identity user = call.getArgument(2);
                user.setUserId(37);
                user.setAdmin(true);
                user.setEditableGroups("42");
                return "";
            });
        passwords.when(() -> Password.checkPassword(eq(true), anyString(), eq(true), eq(37), eq(request.getSession()), any()))
            .thenReturn(true);
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    @ParameterizedTest
    @CsvSource({
        "false, , /admin/v9/",
        "true, , /admin/v9/",
        "false, /apps/news/admin/, /apps/news/admin/",
        "true, /admin/v9/webpages/web-pages-list/?groupid=24, /admin/v9/webpages/web-pages-list/?groupid=24",
        "false, /public/, /admin/v9/",
        "true, https://example.test/, /admin/v9/"
    })
    void onlyCorrectSecondFactorCompletesLogin(boolean forcedPasswordChange, String target, String expected) {
        request.getSession().setAttribute("adminAfterLogonRedirect", target);
        when(users.getMobileDeviceByUserId(37L)).thenReturn("test-device");
        assertEquals(TWO_FACTOR_FORM, startLogin(forcedPasswordChange));
        assertNotLoggedIn();
        Identity pending = (Identity) request.getSession().getAttribute("adminUser_waitingForToken");
        assertEquals(37, pending.getUserId());

        try (var codes = mockConstruction(GoogleAuthenticator.class, (auth, context) ->
                    when(auth.getTotpPassword("test-device")).thenReturn(123456));
                var queries = mockConstruction(SimpleQuery.class)) {
            // The TOTP form does not submit the language selected at login.
            request.removeParameter("language");
            request.setParameter("token", "000000");
            assertEquals(TWO_FACTOR_FORM, controller.submit(new UserForm(), null, new ModelMap(), request, response));
            assertNotLoggedIn();

            request.setParameter("token", "123456");
            assertEquals("redirect:" + expected, controller.submit(new UserForm(), null, new ModelMap(), request, response));
            logon.verify(() -> LogonTools.setUserToSession(request.getSession(), pending));
            assertNull(request.getSession().getAttribute("adminUser_waitingForToken"));
            assertAdminContext();
        }
    }

    @Test
    void mandatoryEnrollmentKeepsTheLoginPending() {
        constants.when(() -> Constants.getBoolean("isGoogleAuthRequiredForAdmin")).thenReturn(true);
        assertEquals(TWO_FACTOR_FORM, startLogin(true));
        assertNotLoggedIn();
        assertNotNull(request.getSession().getAttribute("QRURL"));
    }

    @ParameterizedTest
    @CsvSource({
        "false, , /admin/v9/",
        "true, , /admin/v9/",
        "false, /admin/v9/webpages/web-pages-list/?groupid=24, /admin/v9/webpages/web-pages-list/?groupid=24",
        "false, /public/, /admin/v9/"
    })
    void loginWithoutSecondFactorStillCompletes(boolean forcedPasswordChange, String target, String expected) {
        request.getSession().setAttribute("adminAfterLogonRedirect", target);
        try (var stats = mockStatic(StatDB.class)) {
            assertEquals("redirect:" + expected, startLogin(forcedPasswordChange));
            logon.verify(() -> LogonTools.setUserToSession(eq(request.getSession()), any(Identity.class)));
            assertAdminContext();
        }
    }

    @Test
    void rejects73Utf8BytesBeforeCheckingPasswordHistoryOrSaving() {
        Identity pending = pendingPasswordChange();
        constants.when(() -> Constants.getBoolean("passwordUseHash")).thenReturn(true);
        constants.when(() -> Constants.getString("passwordHashAlgorithm")).thenReturn("bcrypt");
        ModelMap model = new ModelMap();
        try (var service = mockStatic(UserDetailsService.class); var audit = mockStatic(Adminlog.class)) {
            assertEquals(CHANGE_PASSWORD_FORM, controller.edit(changeForm(PASSWORD_72_BYTES + "X"), model, request, response, request.getSession()));
            assertEquals(List.of("logon.change_password.max_bytes"), model.get("errorsList"));
            verifyNoInteractions(users);
            passwords.verifyNoInteractions();
            service.verifyNoInteractions();
            audit.verifyNoInteractions();
            assertSame(pending, request.getSession().getAttribute(CHANGE_PASSWORD));
            assertNotLoggedIn();
        }
    }

    @ParameterizedTest
    @CsvSource({"bcrypt, true, ''", "sha512, true, X", "bcrypt, false, X"})
    void appliesByteLimitOnlyToNewBcryptPasswords(String algorithm, boolean useHash, String suffix) {
        Identity pending = pendingPasswordChange();
        constants.when(() -> Constants.getBoolean("passwordUseHash")).thenReturn(useHash);
        constants.when(() -> Constants.getString("passwordHashAlgorithm")).thenReturn(algorithm);
        when(users.getMobileDeviceByUserId(37L)).thenReturn("test-device");
        String password = PASSWORD_72_BYTES + suffix;
        try (var service = mockStatic(UserDetailsService.class); var audit = mockStatic(Adminlog.class)) {
            service.when(() -> UserDetailsService.savePassword(password, 37)).thenReturn(true);
            assertEquals(TWO_FACTOR_FORM, controller.edit(changeForm(password), new ModelMap(), request, response, request.getSession()));
            service.verify(() -> UserDetailsService.savePassword(password, 37));
            assertSame(pending, request.getSession().getAttribute("adminUser_waitingForToken"));
            assertNotLoggedIn();
        }
    }

    @Test
    void detectsUnchangedPasswordUsingTheStoredAlgorithm() {
        pendingPasswordChange();
        constants.when(() -> Constants.getBoolean("passwordUseHash")).thenReturn(true);
        constants.when(() -> Constants.getString("passwordHashAlgorithm")).thenReturn("sha512");
        String salt = BCrypt.gensalt(4);
        when(users.getPasswordSaltByUserId(37L)).thenReturn("bcrypt:" + salt);
        when(users.getPasswordByUserId(37L)).thenReturn("bcrypt:" + BCrypt.hashpw("initial", salt));
        ModelMap model = new ModelMap();
        assertEquals(CHANGE_PASSWORD_FORM, controller.edit(changeForm("initial"), model, request, response, request.getSession()));
        assertEquals(List.of("logon.change_password.old_password_match_new"), model.get("errorsList"));
        passwords.verifyNoInteractions();
        assertNotLoggedIn();
    }

    @Test
    void failedSaveKeepsForcedPasswordChangePending() {
        Identity pending = pendingPasswordChange();
        ModelMap model = new ModelMap();
        try (var service = mockStatic(UserDetailsService.class); var audit = mockStatic(Adminlog.class)) {
            service.when(() -> UserDetailsService.savePassword("replacement", 37)).thenReturn(false);
            assertEquals(CHANGE_PASSWORD_FORM, controller.edit(changeForm("replacement"), model, request, response, request.getSession()));
            assertEquals(List.of("components.user.newuser.errorSavingUser"), model.get("errorsList"));
            service.verify(() -> UserDetailsService.savePassword("replacement", 37));
            audit.verifyNoInteractions();
            assertEquals("initial", pending.getPassword());
            assertSame(pending, request.getSession().getAttribute(CHANGE_PASSWORD));
            assertNull(request.getSession().getAttribute("adminUser_waitingForToken"));
            verify(users, never()).getMobileDeviceByUserId(37L);
            assertNotLoggedIn();
        }
    }

    @Test
    void failedSavePreservesPasswordResetLink() {
        UserForm form = changeForm("replacement");
        form.setLogin("admin");
        form.setSelectedLogin("admin");
        form.setAuth("reset-token");
        UserDetails user = new UserDetails();
        user.setUserId(37);
        when(users.getPasswordByUserId(37L)).thenReturn("initial");
        ModelMap model = new ModelMap();
        try (var reset = mockStatic(UserChangePasswordService.class); var accounts = mockStatic(UsersDB.class);
                var service = mockStatic(UserDetailsService.class); var audit = mockStatic(Adminlog.class)) {
            reset.when(() -> UserChangePasswordService.verifyLoginValue("admin", "admin", "reset-token", request)).thenReturn(true);
            accounts.when(() -> UsersDB.getUser("admin")).thenReturn(user);
            service.when(() -> UserDetailsService.savePassword("replacement", 37)).thenReturn(false);
            assertEquals(CHANGE_PASSWORD_FORM, controller.edit(form, model, request, response, request.getSession()));
            assertEquals(List.of("components.user.newuser.errorSavingUser"), model.get("errorsList"));
            service.verify(() -> UserDetailsService.savePassword("replacement", 37));
            reset.verify(() -> UserChangePasswordService.deleteChangePasswordAdminlogBean("admin", "reset-token"), never());
            audit.verifyNoInteractions();
            assertNotLoggedIn();
        }
    }

    private Identity pendingPasswordChange() {
        Identity user = new Identity();
        user.setUserId(37);
        user.setAdmin(true);
        user.setPassword("initial");
        request.getSession().setAttribute(CHANGE_PASSWORD, user);
        when(users.getPasswordByUserId(37L)).thenReturn("initial");
        return user;
    }

    private static UserForm changeForm(String password) {
        UserForm form = new UserForm();
        form.setNewPassword(password);
        form.setRetypeNewPassword(password);
        return form;
    }

    private void assertAdminContext() {
        language.verify(() -> PageLng.setUserLng(request, response, "en"));
        assertEquals("en", request.getSession().getAttribute(Prop.SESSION_I18N_PROP_LNG));
        verify(docDB).getDocsForApprove(37);
        assertEquals("42", request.getSession().getAttribute(Constants.SESSION_GROUP_ID));
        assertEquals("example.test", request.getSession().getAttribute("preview.editorDomainName"));
    }

    private String startLogin(boolean forcedPasswordChange) {
        UserForm form = new UserForm();
        form.setUsername("admin");
        form.setPassword("initial");
        if (forcedPasswordChange) {
            passwords.when(() -> Password.checkPassword(true, "initial", true, 37, request.getSession(), null))
                .thenReturn(false);
        }
        String view = controller.submit(form, null, new ModelMap(), request, response);
        if (!forcedPasswordChange) return view;

        assertEquals(CHANGE_PASSWORD_FORM, view);
        assertNotLoggedIn();
        assertNotNull(request.getSession().getAttribute(CHANGE_PASSWORD));
        when(users.getPasswordByUserId(37L)).thenReturn("initial");
        try (var service = mockStatic(UserDetailsService.class); var audit = mockStatic(Adminlog.class)) {
            service.when(() -> UserDetailsService.savePassword("replacement", 37)).thenReturn(true);
            view = controller.edit(changeForm("replacement"), new ModelMap(), request, response, request.getSession());
            assertNull(request.getSession().getAttribute(CHANGE_PASSWORD));
            return view;
        }
    }

    private void assertNotLoggedIn() {
        // Checking only the final session state would miss a temporary publication.
        logon.verify(() -> LogonTools.setUserToSession(any(), any()), never());
        language.verifyNoInteractions();
        docs.verifyNoInteractions();
        groups.verifyNoInteractions();
        assertNull(request.getSession().getAttribute(Constants.USER_KEY));
    }
}
