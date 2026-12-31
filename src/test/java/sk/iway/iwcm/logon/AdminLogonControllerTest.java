package sk.iway.iwcm.logon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;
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

class AdminLogonControllerTest {

    private static final String TWO_FACTOR_FORM = "/admin/skins/webjet8/logon-spring-2fa";
    private static final String CHANGE_PASSWORD = Constants.USER_KEY + "_changepassword";
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/logon/");
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final UserDetailsRepository users = mock(UserDetailsRepository.class);
    private final AdminLogonController controller = new AdminLogonController(users);

    private AutoCloseable mocks;
    @Mock private MockedStatic<Constants> constants;
    @Mock private MockedStatic<InitServlet> init;
    @Mock private MockedStatic<Prop> props;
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
        constants.when(() -> Constants.getString("defaultLanguage")).thenReturn("sk");
        props.when(() -> Prop.getInstance(request.getServletContext(), request)).thenCallRealMethod();
        props.when(() -> Prop.getLng(request, false)).thenCallRealMethod();
        props.when(() -> Prop.getInstance(eq(request.getServletContext()), anyString(), eq(false))).thenReturn(mock(Prop.class));
        docs.when(DocDB::getInstance).thenReturn(docDB);
        GroupsDB groupsDB = mock(GroupsDB.class);
        groups.when(GroupsDB::getInstance).thenReturn(groupsDB);
        GroupDetails root = new GroupDetails();
        root.setDomainName("example.test");
        when(groupsDB.getGroup(42)).thenReturn(root);
        logon.when(() -> LogonTools.requireTwoFactor(any(), eq(request), eq(users))).thenCallRealMethod();
        logon.when(() -> LogonTools.clearTwoFactorChallenge(request.getSession())).thenCallRealMethod();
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
                var queries = mockConstruction(SimpleQuery.class, (query, context) ->
                    when(query.forString(anyString(), eq(37))).thenReturn("test-device"))) {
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

        assertEquals("/admin/skins/webjet8/logon-spring-change-password", view);
        assertNotLoggedIn();
        assertNotNull(request.getSession().getAttribute(CHANGE_PASSWORD));
        when(users.getPasswordByUserId(37L)).thenReturn("initial");
        try (var service = mockStatic(UserDetailsService.class); var audit = mockStatic(Adminlog.class)) {
            service.when(() -> UserDetailsService.savePassword("replacement", 37)).thenReturn(true);
            UserForm change = new UserForm();
            change.setNewPassword("replacement");
            change.setRetypeNewPassword("replacement");
            view = controller.edit(change, new ModelMap(), request, response, request.getSession());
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
