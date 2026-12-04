package sk.iway.iwcm.system.spring.oauth2;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.system.ConstantsV9;
import sk.iway.iwcm.system.spring.WebjetAuthentificationProvider;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.users.devices.AdminDeviceService;

/**
 * Tests for pentest finding A07-1: takeover of an existing account through OAuth2 login.
 *
 * Attack: the attacker registers an account with the victim's email at an identity provider
 * they can freely sign up to (e.g. a customer Keycloak realm), and logs in through it. Accounts are matched
 * by email, so without further checks the attacker is logged in as the victim (an administrator).
 *
 * Covered protections:
 * <ul>
 *   <li>admin login is possible only through clients listed in oauth2_clientsIncludeAdmin</li>
 *   <li>the email must be verified by the provider (email_verified)</li>
 *   <li>the account email must match exactly, the database lookup ignores accents</li>
 *   <li>admin login does not create accounts for providers without permission synchronization</li>
 *   <li>user zone login does not create a session for an administrator through a client not allowed for admin login</li>
 * </ul>
 *
 * Tests named *Db use the real users table and UsersDB, other tests mock the database.
 */
class OAuth2AccountTakeoverTest extends BaseWebjetTest {

    private static final String ADMIN_CLIENT = "keycloak";
    private static final String CUSTOMER_CLIENT = "keycloakpublic";

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    @Mock
    private SecurityContext securityContext;

    private OAuth2AdminSuccessHandler adminHandler;
    private OAuth2UserSuccessHandler userHandler;

    /** Unique prefix of DB records created by this test run */
    private String prefix;
    private final List<String> createdEmails = new ArrayList<>();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(request.getSession()).thenReturn(session);
        SecurityContextHolder.setContext(securityContext);

        Constants.clearValues();
        ConstantsV9.clearValuesWebJet9();

        // Setup as in the pentested installation: internal realm for administrators, customer realm for customers
        Constants.setString("oauth2_clientsIncludeAdmin", ADMIN_CLIENT);
        Constants.setString("oauth2_clientsIncludeUser", CUSTOMER_CLIENT);
        Constants.setString("oauth2_clientsWithPermissions", ADMIN_CLIENT);

        adminHandler = new OAuth2AdminSuccessHandler();
        userHandler = new OAuth2UserSuccessHandler();
        prefix = "a071-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        if (createdEmails.isEmpty()) return;

        List<Integer> userIds = new SimpleQuery().forListInteger("SELECT user_id FROM users WHERE login LIKE ?", prefix + "%");
        new SimpleQuery().execute("DELETE FROM users WHERE login LIKE ?", prefix + "%");
        for (Integer userId : userIds) {
            UsersDB.removeUserFromCache(userId);
        }
        for (String email : createdEmails) {
            Cache.getInstance().removeObject("user-email-" + email);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Configuration helpers
    // ---------------------------------------------------------------------------------------------

    @Test
    void clientAllowedForAdmin() {
        assertTrue(OAuth2LoginHelper.isClientAllowedForAdmin(ADMIN_CLIENT));
        assertFalse(OAuth2LoginHelper.isClientAllowedForAdmin(CUSTOMER_CLIENT));
        assertFalse(OAuth2LoginHelper.isClientAllowedForAdmin(null));
        assertFalse(OAuth2LoginHelper.isClientAllowedForAdmin("keycloak2"), "Prefix of an allowed client must not match");

        Constants.setString("oauth2_clientsIncludeAdmin", "okta,keycloak");
        assertTrue(OAuth2LoginHelper.isClientAllowedForAdmin(ADMIN_CLIENT));
        assertTrue(OAuth2LoginHelper.isClientAllowedForAdmin("okta"));
        assertFalse(OAuth2LoginHelper.isClientAllowedForAdmin(CUSTOMER_CLIENT));

        // Default * and empty value keep the previous behaviour - all clients are allowed
        Constants.setString("oauth2_clientsIncludeAdmin", "*");
        assertTrue(OAuth2LoginHelper.isClientAllowedForAdmin(CUSTOMER_CLIENT));
        Constants.setString("oauth2_clientsIncludeAdmin", "");
        assertTrue(OAuth2LoginHelper.isClientAllowedForAdmin(CUSTOMER_CLIENT));
    }

    @Test
    void emailVerifiedClaim() {
        Constants.setString("oauth2_clientsAllowMissingEmailVerified", "facebook");
        assertTrue(adminHandler.isEmailVerified(oauth2User(attributes("a@example.com", true)), ADMIN_CLIENT));
        assertTrue(adminHandler.isEmailVerified(oauth2User(attributes("a@example.com", "true")), ADMIN_CLIENT));
        assertTrue(adminHandler.isEmailVerified(oauth2User(attributes("a@example.com", "TRUE")), ADMIN_CLIENT));
        assertFalse(adminHandler.isEmailVerified(oauth2User(attributes("a@example.com", false)), "facebook"));
        assertFalse(adminHandler.isEmailVerified(oauth2User(attributes("a@example.com", "false")), "facebook"));
        assertFalse(adminHandler.isEmailVerified(oauth2User(attributes("a@example.com", 1)), "facebook"));
        Map<String, Object> explicitNull = attributes("a@example.com", null);
        explicitNull.put("email_verified", null);
        assertFalse(adminHandler.isEmailVerified(oauth2User(explicitNull), "facebook"));
        assertFalse(adminHandler.isEmailVerified(null, "facebook"));
    }

    @Test
    void missingEmailVerifiedRequiresAnExplicitRegistrationId() {
        OAuth2User user = oauth2User(attributes("a@example.com", null));
        assertFalse(adminHandler.isEmailVerified(user, "facebook"));

        Constants.setString("oauth2_clientsAllowMissingEmailVerified", "internal,facebook");
        assertTrue(adminHandler.isEmailVerified(user, "facebook"));
        assertFalse(adminHandler.isEmailVerified(user, ADMIN_CLIENT));
        assertFalse(adminHandler.isEmailVerified(user, "face"));
        assertFalse(adminHandler.isEmailVerified(user, null));

        Constants.setString("oauth2_clientsAllowMissingEmailVerified", "*");
        assertFalse(adminHandler.isEmailVerified(user, "facebook"));
    }

    @Test
    void sameEmail() {
        UserDetails user = new UserDetails();
        user.setEmail("editor@example.com");

        assertTrue(adminHandler.isSameEmail("editor@example.com", user));
        assertTrue(adminHandler.isSameEmail("Editor@Example.COM", user), "Letter case is not significant");
        assertTrue(adminHandler.isSameEmail(" editor@example.com ", user));
        assertFalse(adminHandler.isSameEmail("editór@example.com", user), "Accents are significant");
        assertFalse(adminHandler.isSameEmail("editor@example.com.evil", user));
        assertFalse(adminHandler.isSameEmail(null, user));
        assertFalse(adminHandler.isSameEmail("editor@example.com", null));
        user.setEmail(null);
        assertFalse(adminHandler.isSameEmail("editor@example.com", user));
    }

    // ---------------------------------------------------------------------------------------------
    // Admin login - mocked database
    // ---------------------------------------------------------------------------------------------

    @Test
    void adminLoginRejectsClientNotAllowedForAdmin() throws IOException {
        OAuth2User oauth2User = oauth2User(attributes("editor@example.com", true));

        try (MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class);
             MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {

            adminHandler.onAuthenticationSuccess(request, response, token(oauth2User, CUSTOMER_CLIENT));

            verify(session).setAttribute("oauth2_logon_error", "oauth2_login_not_allowed");
            verify(response).sendRedirect("/admin/logon/");
            usersDB.verify(() -> UsersDB.getUsersByEmail(anyString()), never());
            usersDB.verify(() -> UsersDB.saveUser(any(UserDetails.class)), never());
            logonTools.verify(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), any()), never());
        }
    }

    @Test
    void adminLoginRejectsUnknownProvider() throws IOException {
        // Authentication which is not OAuth2AuthenticationToken has no registration ID
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(oauth2User(attributes("editor@example.com", true)));

        try (MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class);
             MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {

            adminHandler.onAuthenticationSuccess(request, response, authentication);

            verify(session).setAttribute("oauth2_logon_error", "oauth2_login_not_allowed");
            usersDB.verify(() -> UsersDB.getUsersByEmail(anyString()), never());
            logonTools.verify(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), any()), never());
        }
    }

    @Test
    void adminLoginRejectsUnverifiedEmail() throws IOException {
        assertAdminLoginRejectedBeforeLookup(attributes("editor@example.com", false));
    }

    @Test
    void adminLoginRejectsMissingEmailVerified() throws IOException {
        Constants.setString("oauth2_clientsAllowMissingEmailVerified", "facebook");
        assertAdminLoginRejectedBeforeLookup(attributes("editor@example.com", null));
    }

    private void assertAdminLoginRejectedBeforeLookup(Map<String, Object> attributes) throws IOException {
        OAuth2User oauth2User = oauth2User(attributes);

        try (MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class);
             MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {

            adminHandler.onAuthenticationSuccess(request, response, token(oauth2User, ADMIN_CLIENT));

            verify(session).setAttribute("oauth2_logon_error", "oauth2_email_not_verified");
            verify(response).sendRedirect("/admin/logon/");
            usersDB.verify(() -> UsersDB.getUsersByEmail(anyString()), never());
            usersDB.verify(() -> UsersDB.saveUser(any(UserDetails.class)), never());
            logonTools.verify(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), any()), never());
        }
    }

    @Test
    void adminLoginRejectsAccentInsensitiveMatch() throws IOException {
        OAuth2User oauth2User = oauth2User(attributes("editór@example.com", true));
        UserDetails editor = adminUser(10, "editor@example.com");

        try (MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class);
             MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {

            // Database returns the account because the lookup ignores accents
            usersDB.when(() -> UsersDB.getUsersByEmail("editór@example.com")).thenReturn(List.of(editor));

            adminHandler.onAuthenticationSuccess(request, response, token(oauth2User, ADMIN_CLIENT));

            verify(session).setAttribute("oauth2_logon_error", "oauth2_login_not_allowed");
            usersDB.verify(() -> UsersDB.saveUser(any(UserDetails.class)), never());
            logonTools.verify(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), any()), never());
            logonTools.verify(() -> LogonTools.updateLastLogin(anyInt()), never());
        }
    }

    @Test
    void adminLoginAllowedClientStillWorks() throws IOException {
        // Email differs only in letter case, which is accepted
        OAuth2User oauth2User = oauth2User(attributes("Editor@Example.com", true));
        UserDetails editor = adminUser(10, "editor@example.com");
        Constants.setString("oauth2_clientsWithPermissions", "");

        try (MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class);
             MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class);
             MockedStatic<AdminDeviceService> devices = mockStatic(AdminDeviceService.class)) {

            usersDB.when(() -> UsersDB.getUsersByEmail("Editor@Example.com")).thenReturn(List.of(editor));
            devices.when(() -> AdminDeviceService.getAfterLoginRedirect(request)).thenReturn("/admin/v9/");

            adminHandler.onAuthenticationSuccess(request, response, token(oauth2User, ADMIN_CLIENT));

            ArgumentCaptor<Identity> identity = ArgumentCaptor.forClass(Identity.class);
            logonTools.verify(() -> LogonTools.logonUserWithAllChecks(identity.capture(), eq(request)));
            assertEquals(10, identity.getValue().getUserId());
            verify(response).sendRedirect("/admin/v9/");
            verify(session, never()).setAttribute(eq("oauth2_logon_error"), any());
        }
    }

    @Test
    void adminLoginWithoutPermissionSyncDoesNotCreateUser() throws IOException {
        Constants.setString("oauth2_clientsIncludeAdmin", "*");
        OAuth2User oauth2User = oauth2User(attributes("new@example.com", true));

        try (MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class);
             MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {

            usersDB.when(() -> UsersDB.getUsersByEmail("new@example.com")).thenReturn(List.of());

            adminHandler.onAuthenticationSuccess(request, response, token(oauth2User, "google"));

            verify(session).setAttribute("oauth2_logon_error", "accessDenied");
            usersDB.verify(() -> UsersDB.saveUser(any(UserDetails.class)), never());
            logonTools.verify(() -> LogonTools.disableAllAdminItems(anyInt()), never());
        }
    }

    // ---------------------------------------------------------------------------------------------
    // User zone login - mocked database
    // ---------------------------------------------------------------------------------------------

    @Test
    void userLoginRejectsAdminAccountThroughCustomerClient() throws IOException {
        OAuth2User oauth2User = oauth2User(attributes("editor@example.com", true));
        UserDetails editor = adminUser(10, "editor@example.com");

        try (MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class);
             MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {

            usersDB.when(() -> UsersDB.getUsersByEmail("editor@example.com")).thenReturn(List.of(editor));

            userHandler.onAuthenticationSuccess(request, response, token(oauth2User, CUSTOMER_CLIENT));

            verify(session).setAttribute("oauth2_logon_error", "oauth2_login_not_allowed");
            verify(response).sendRedirect("/");
            usersDB.verify(() -> UsersDB.saveUser(any(UserDetails.class)), never());
            logonTools.verify(() -> LogonTools.setUserToSession(any(HttpSession.class), any(Identity.class)), never());
            verify(securityContext, never()).setAuthentication(any());
        }
    }

    @Test
    void userLoginRejectsUnverifiedEmail() throws IOException {
        OAuth2User oauth2User = oauth2User(attributes("customer@example.com", false));

        try (MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class);
             MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {

            userHandler.onAuthenticationSuccess(request, response, token(oauth2User, CUSTOMER_CLIENT));

            verify(session).setAttribute("oauth2_logon_error", "oauth2_email_not_verified");
            usersDB.verify(() -> UsersDB.getUsersByEmail(anyString()), never());
            usersDB.verify(() -> UsersDB.saveUser(any(UserDetails.class)), never());
            logonTools.verify(() -> LogonTools.setUserToSession(any(HttpSession.class), any(Identity.class)), never());
        }
    }

    @Test
    void userLoginRejectsAccentInsensitiveMatch() throws IOException {
        OAuth2User oauth2User = oauth2User(attributes("zakaznik@example.com", true));
        UserDetails customer = customerUser(20, "zákazník@example.com");

        try (MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class);
             MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {

            usersDB.when(() -> UsersDB.getUsersByEmail("zakaznik@example.com")).thenReturn(List.of(customer));

            userHandler.onAuthenticationSuccess(request, response, token(oauth2User, CUSTOMER_CLIENT));

            verify(session).setAttribute("oauth2_logon_error", "oauth2_login_not_allowed");
            logonTools.verify(() -> LogonTools.setUserToSession(any(HttpSession.class), any(Identity.class)), never());
        }
    }

    @Test
    void userLoginCustomerThroughCustomerClientStillWorks() throws IOException {
        OAuth2User oauth2User = oauth2User(attributes("customer@example.com", true));
        UserDetails customer = customerUser(20, "customer@example.com");

        try (MockedStatic<UsersDB> usersDB = mockStatic(UsersDB.class);
             MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class);
             MockedStatic<AdminDeviceService> devices = mockStatic(AdminDeviceService.class);
             MockedStatic<WebjetAuthentificationProvider> authProvider = mockStatic(WebjetAuthentificationProvider.class)) {

            usersDB.when(() -> UsersDB.getUsersByEmail("customer@example.com")).thenReturn(List.of(customer));
            authProvider.when(() -> WebjetAuthentificationProvider.authenticate(any(Identity.class))).thenReturn(mock(Authentication.class));

            userHandler.onAuthenticationSuccess(request, response, token(oauth2User, CUSTOMER_CLIENT));

            ArgumentCaptor<Identity> identity = ArgumentCaptor.forClass(Identity.class);
            logonTools.verify(() -> LogonTools.setUserToSession(eq(session), identity.capture()));
            assertEquals(20, identity.getValue().getUserId());
            verify(response).sendRedirect("/");
            verify(session, never()).setAttribute(eq("oauth2_logon_error"), any());
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Real database
    // ---------------------------------------------------------------------------------------------

    /**
     * Reproduction of the reported attack: login through the customer realm with the email of an editor.
     * Worst case configuration - the customer realm also synchronizes permissions.
     * The editor account must stay unchanged (admin flag and groups) and nobody is logged in.
     */
    @Test
    void customerRealmCannotTakeOverEditorDb() throws IOException {
        Constants.setString("oauth2_clientsWithPermissions", ADMIN_CLIENT + "," + CUSTOMER_CLIENT);
        String email = prefix + "-editor@example.com";
        int editorId = insertUser("editor", email, true, "1");

        Map<String, Object> attributes = attributes(email, true);
        attributes.put("given_name", "Attacker");
        attributes.put("realm_access", Map.of("roles", List.of("customer")));

        try (MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {
            adminHandler.onAuthenticationSuccess(request, response, token(oauth2User(attributes), CUSTOMER_CLIENT));
            userHandler.onAuthenticationSuccess(request, response, token(oauth2User(attributes), CUSTOMER_CLIENT));

            verify(session, times(2)).setAttribute("oauth2_logon_error", "oauth2_login_not_allowed");
            logonTools.verify(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), any()), never());
            logonTools.verify(() -> LogonTools.setUserToSession(any(HttpSession.class), any(Identity.class)), never());
        }

        assertEditorUnchanged(editorId);
    }

    /** Both login handlers reject a verified email shared by two local accounts. */
    @Test
    void duplicateEmailRejectedByBothHandlersDb() throws IOException {
        String email = prefix + "@example.com";
        insertUser("editor", email, true, "1");
        insertUser("customer", email, false, "");
        Map<String, Object> attributes = attributes(email, true);
        attributes.put("given_name", "Updated");
        OAuth2AuthenticationToken authentication = token(oauth2User(attributes), ADMIN_CLIENT);

        try (MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {
            adminHandler.onAuthenticationSuccess(request, response, authentication);
            userHandler.onAuthenticationSuccess(request, response, authentication);

            verify(session, times(2)).setAttribute("oauth2_logon_error", "oauth2_login_not_allowed");
            verify(response).sendRedirect("/admin/logon/");
            verify(response).sendRedirect("/");
            logonTools.verify(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), any()), never());
            logonTools.verify(() -> LogonTools.setUserToSession(any(HttpSession.class), any(Identity.class)), never());
        }

        List<UserDetails> matches = UsersDB.getUsersByEmail(email);
        assertEquals(2, matches.size());
        for (UserDetails user : matches) {
            assertEquals("Editor", user.getFirstName());
        }
    }

    /**
     * MariaDB with utf8mb4_general_ci (and PostgreSQL via unaccent) matches emails regardless of accents.
     * Even through the allowed client such an account must not be used.
     */
    @Test
    void accentVariantOfEditorEmailDb() throws IOException {
        String email = prefix + "-editor@example.com";
        String accentEmail = prefix + "-editór@Example.com";
        int editorId = insertUser("editor", email, true, "1");

        // Precondition: the database lookup really returns the editor for the accented email
        UserDetails found = UsersDB.getUserByEmail(accentEmail, 0);
        assertNotNull(found, "Database lookup is expected to ignore accents");
        assertEquals(editorId, found.getUserId());
        createdEmails.add(accentEmail);

        Map<String, Object> attributes = attributes(accentEmail, true);
        attributes.put("given_name", "Attacker");

        try (MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {
            adminHandler.onAuthenticationSuccess(request, response, token(oauth2User(attributes), ADMIN_CLIENT));

            verify(session).setAttribute("oauth2_logon_error", "oauth2_login_not_allowed");
            logonTools.verify(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), any()), never());
        }

        assertEditorUnchanged(editorId);
        assertEquals(1, new SimpleQuery().forInt("SELECT count(*) FROM users WHERE login LIKE ?", prefix + "%"), "No new account may be created");
    }

    @Test
    void unverifiedEmailThroughAdminClientDb() throws IOException {
        String email = prefix + "-editor@example.com";
        int editorId = insertUser("editor", email, true, "1");

        Map<String, Object> attributes = attributes(email, false);
        attributes.put("given_name", "Attacker");

        try (MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class)) {
            adminHandler.onAuthenticationSuccess(request, response, token(oauth2User(attributes), ADMIN_CLIENT));

            verify(session).setAttribute("oauth2_logon_error", "oauth2_email_not_verified");
            logonTools.verify(() -> LogonTools.logonUserWithAllChecks(any(Identity.class), any()), never());
        }

        assertEditorUnchanged(editorId);
    }

    /** Regular admin login through the internal realm keeps working with the real database */
    @Test
    void editorLogsInThroughAdminClientDb() throws IOException {
        Constants.setString("oauth2_clientsWithPermissions", "");
        String email = prefix + "-editor@example.com";
        int editorId = insertUser("editor", email, true, "1");

        try (MockedStatic<LogonTools> logonTools = mockStatic(LogonTools.class);
             MockedStatic<AdminDeviceService> devices = mockStatic(AdminDeviceService.class)) {

            devices.when(() -> AdminDeviceService.getAfterLoginRedirect(request)).thenReturn("/admin/v9/");

            adminHandler.onAuthenticationSuccess(request, response, token(oauth2User(attributes(email.toUpperCase(), true)), ADMIN_CLIENT));

            ArgumentCaptor<Identity> identity = ArgumentCaptor.forClass(Identity.class);
            logonTools.verify(() -> LogonTools.logonUserWithAllChecks(identity.capture(), eq(request)));
            assertEquals(editorId, identity.getValue().getUserId());
            verify(response).sendRedirect("/admin/v9/");
        }
        createdEmails.add(email.toUpperCase());
    }

    // ---------------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------------

    private int insertUser(String loginSuffix, String email, boolean admin, String userGroups) {
        String login = prefix + "-" + loginSuffix;
        new SimpleQuery().execute(
            "INSERT INTO users (login, first_name, last_name, email, is_admin, authorized, user_groups, domain_id) VALUES (?, ?, ?, ?, ?, ?, ?, 1)",
            login, "Editor", "Original", email, admin, true, userGroups);
        createdEmails.add(email);
        return new SimpleQuery().forInt("SELECT user_id FROM users WHERE login=?", login);
    }

    private void assertEditorUnchanged(int editorId) {
        UsersDB.removeUserFromCache(editorId);
        assertTrue(new SimpleQuery().forBoolean("SELECT is_admin FROM users WHERE user_id=?", editorId), "Admin flag must stay");
        assertEquals("1", new SimpleQuery().forString("SELECT user_groups FROM users WHERE user_id=?", editorId), "User groups must stay");
        assertEquals("Editor", new SimpleQuery().forString("SELECT first_name FROM users WHERE user_id=?", editorId), "Name from the token must not be written");
    }

    private Map<String, Object> attributes(String email, Object emailVerified) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("email", email);
        if (emailVerified != null) attributes.put("email_verified", emailVerified);
        attributes.put("sub", "sub-" + UUID.randomUUID());
        return attributes;
    }

    private OAuth2User oauth2User(Map<String, Object> attributes) {
        return new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")), attributes, "email");
    }

    private OAuth2AuthenticationToken token(OAuth2User oauth2User, String registrationId) {
        return new OAuth2AuthenticationToken(oauth2User, oauth2User.getAuthorities(), registrationId);
    }

    private UserDetails adminUser(int userId, String email) {
        UserDetails user = customerUser(userId, email);
        user.setAdmin(true);
        return user;
    }

    private UserDetails customerUser(int userId, String email) {
        UserDetails user = new UserDetails();
        user.setUserId(userId);
        user.setEmail(email);
        user.setLogin("user" + userId);
        user.setFirstName("First");
        user.setLastName("Last");
        user.setAuthorized(true);
        user.setAdmin(false);
        return user;
    }
}
