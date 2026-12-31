package sk.iway.iwcm.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.sql.Timestamp;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.AdminlogBean;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.InitServlet.LicenseDomainMatch;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.components.domainRedirects.DomainRedirectDB;
import sk.iway.iwcm.components.users.userdetail.UserDetailsEntity;
import sk.iway.iwcm.database.ComplexQuery;
import sk.iway.iwcm.database.Mapper;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.helpers.MailHelper;
import sk.iway.iwcm.system.ConfDB;

class UserChangePasswordServiceTest {

    private static final String RESET_LOGIN = "reset-request-owner";
    private static final String AUTH = "123456";
    private static final int AUTH_VALUE = Integer.parseInt(AUTH);
    private static final int RESET_ADMINLOG_MARKER = 0;
    private static final String RESET_ADMINLOG_SELECT_SQL = "SELECT * FROM " + ConfDB.ADMINLOG_TABLE_NAME
            + " WHERE log_type=? AND user_id = ? AND sub_id1 = ? AND sub_id2 = ?";
    private static final String RESET_ADMINLOG_DELETE_SQL = "DELETE FROM " + ConfDB.ADMINLOG_TABLE_NAME
            + " WHERE log_type=? AND sub_id1=? AND sub_id2=?";

    @ParameterizedTest
    @CsvSource({"false, portal.example", "true, portal.example", "false, ''", "true, ''"})
    void untrustedHostStopsResetBeforeIssuingATokenOrSendingMail(boolean admin, String extraHosts) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(UsersDB.IS_ADMIN_SECTION_KEY, admin);
        request.setServerName("unknown.example");
        try (var audit = mockStatic(Adminlog.class); var mail = mockStatic(SendMail.class);
                var mailHelpers = mockConstruction(MailHelper.class);
                var constants = mockStatic(Constants.class); var license = mockStatic(InitServlet.class);
                var spam = mockStatic(SpamProtection.class); var logger = mockStatic(Logger.class)) {
            spam.when(() -> SpamProtection.canPost("passwordSend", null, request)).thenReturn(true);
            license.when(() -> InitServlet.checkLicenseDomain(anyString())).thenReturn(LicenseDomainMatch.UNAVAILABLE);
            constants.when(() -> Constants.getString("passwordResetAllowedHosts")).thenReturn(extraHosts);
            constants.when(() -> Constants.getString("httpServerName")).thenReturn("");
            constants.when(() -> Constants.getInt("httpServerPort")).thenReturn(80);

            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
            assertFalse(UserChangePasswordService.sendPassword(request, RESET_LOGIN));
            assertEquals("@", request.getAttribute("passResultEmail"));
            audit.verifyNoInteractions();
            mail.verifyNoInteractions();
            assertTrue(mailHelpers.constructed().isEmpty());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void licenseRestrictsResetsEvenWithoutSiteDomains(boolean admin) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(UsersDB.IS_ADMIN_SECTION_KEY, admin);
        try (var constants = mockStatic(Constants.class); var license = mockStatic(InitServlet.class)) {
            license.when(() -> InitServlet.checkLicenseDomain("portal.firma.sk")).thenReturn(LicenseDomainMatch.MATCH);
            license.when(() -> InitServlet.checkLicenseDomain("other.example")).thenReturn(LicenseDomainMatch.NO_MATCH);
            request.setServerName("portal.firma.sk");
            assertEquals("https://portal.firma.sk", UserChangePasswordService.getPasswordResetBaseHref(request));
            request.setServerName("other.example");
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));

            constants.when(() -> Constants.getString("passwordResetAllowedHosts")).thenReturn("other.example");
            assertEquals("https://other.example", UserChangePasswordService.getPasswordResetBaseHref(request));
        }
    }

    @Test
    void licenseDoesNotWidenTheDedicatedAdminHostList() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(UsersDB.IS_ADMIN_SECTION_KEY, true);
        request.setServerName("www.firma.sk");
        try (var constants = mockStatic(Constants.class); var license = mockStatic(InitServlet.class)) {
            constants.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("cms.firma.sk");
            license.when(() -> InitServlet.checkLicenseDomain("www.firma.sk")).thenReturn(LicenseDomainMatch.MATCH);
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
        }
    }

    @Test
    void licenseAndSiteDomainsCanBothAuthorizePortalResets() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        try (var constants = mockStatic(Constants.class); var domains = mockStatic(GroupsDB.class);
                var aliases = mockStatic(DomainRedirectDB.class); var license = mockStatic(InitServlet.class)) {
            setRootDomains(constants, domains, "portal.example");
            license.when(() -> InitServlet.checkLicenseDomain("portal.example")).thenReturn(LicenseDomainMatch.NO_MATCH);
            license.when(() -> InitServlet.checkLicenseDomain("cms.firma.sk")).thenReturn(LicenseDomainMatch.MATCH);
            request.setServerName("portal.example");
            assertEquals("https://portal.example", UserChangePasswordService.getPasswordResetBaseHref(request));
            request.setServerName("cms.firma.sk");
            assertEquals("https://cms.firma.sk", UserChangePasswordService.getPasswordResetBaseHref(request));
        }
    }

    @Test
    void requestHostMustBeTheHostOfTheResultingUrl() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("portal.example/app");
        try (var constants = mockStatic(Constants.class); var license = mockStatic(InitServlet.class)) {
            license.when(() -> InitServlet.checkLicenseDomain(anyString())).thenReturn(LicenseDomainMatch.MATCH);
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void missingDomainListRejectsTheRequestUrl(boolean admin) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(UsersDB.IS_ADMIN_SECTION_KEY, admin);
        request.setServerName("portal.example");
        request.setServerPort(8080);
        request.setContextPath("/app");
        try (var constants = mockStatic(Constants.class); var domains = mockStatic(GroupsDB.class);
                var license = mockStatic(InitServlet.class)) {
            license.when(() -> InitServlet.checkLicenseDomain(anyString())).thenReturn(LicenseDomainMatch.UNAVAILABLE);
            constants.when(() -> Constants.getString("httpServerName")).thenReturn("");
            constants.when(() -> Constants.getInt("httpServerPort")).thenReturn(-1);
            if (!admin) constants.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("cms.example");
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
            domains.verifyNoInteractions();
        }
    }

    @Test
    void dashboardChecksTheAdminDomainAndRespectsCustomResetHandlers() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("cms.example");
        try (var constants = mockStatic(Constants.class); var license = mockStatic(InitServlet.class)) {
            license.when(() -> InitServlet.checkLicenseDomain(anyString())).thenReturn(LicenseDomainMatch.UNAVAILABLE);
            assertFalse(UserChangePasswordService.isAdminPasswordResetAvailable(request));
            constants.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("cms.example");
            assertTrue(UserChangePasswordService.isAdminPasswordResetAvailable(request));
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
            constants.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("other.example");
            assertFalse(UserChangePasswordService.isAdminPasswordResetAvailable(request));
            constants.when(() -> Constants.getString("sendPasswordMethod")).thenReturn("example.Custom.reset");
            assertTrue(UserChangePasswordService.isAdminPasswordResetAvailable(request));
        }
    }

    @Test
    void emptyMultiDomainListRequiresAnExplicitlyTrustedDomain() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("portal.example");
        request.setSecure(true);
        try (var constants = mockStatic(Constants.class); var domains = mockStatic(GroupsDB.class);
                var license = mockStatic(InitServlet.class)) {
            license.when(() -> InitServlet.checkLicenseDomain(anyString())).thenReturn(LicenseDomainMatch.UNAVAILABLE);
            constants.when(() -> Constants.getInt("httpServerPort")).thenReturn(80);
            setRootDomains(constants, domains);
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
            constants.when(() -> Constants.getString("passwordResetAllowedHosts")).thenReturn("other.example");
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
            constants.when(() -> Constants.getString("passwordResetAllowedHosts")).thenReturn("portal.example");
            assertEquals("https://portal.example", UserChangePasswordService.getPasswordResetBaseHref(request));
        }
    }

    @ParameterizedTest
    @CsvSource({
        "cms.example, 8080, -1, https://cms.example",
        "cms.example, 8080, 443, https://cms.example",
        "cms.example, 80, 8443, https://cms.example:8443",
        "http://intranet.example, 80, 8443, http://intranet.example",
        "http://intranet.example, 8080, 8443, http://intranet.example:8080",
        "http://intranet.example:8080/cms, 80, 8443, http://intranet.example:8080/cms",
        "https://cms.example/app, 8080, 8443, https://cms.example:8443/app",
        "https://cms.example:9443/app, 8080, 8443, https://cms.example:9443/app"
    })
    void configuredResetUrlIgnoresIncomingHostAndPort(String server, int httpPort, int httpsPort, String expected) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("unknown.example");
        request.setServerPort(8123);
        try (var constants = mockStatic(Constants.class)) {
            constants.when(() -> Constants.getString("httpServerName")).thenReturn(server);
            constants.when(() -> Constants.getInt("httpServerPort")).thenReturn(httpPort);
            constants.when(() -> Constants.getInt("httpsServerPort")).thenReturn(httpsPort);
            assertEquals(expected, UserChangePasswordService.getPasswordResetBaseHref(request));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "https://[invalid", "https://user@cms.example", "ftp://cms.example"})
    void missingOrInvalidConfiguredUrlCannotBeUsedWithoutARequest(String server) {
        try (var constants = mockStatic(Constants.class)) {
            constants.when(() -> Constants.getString("httpServerName")).thenReturn(server);
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(null));
        }
    }

    @Test
    void adminAndPortalUseSeparateHostListsAndShareExtraHosts() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        try (var constants = mockStatic(Constants.class); var domains = mockStatic(GroupsDB.class);
                var aliases = mockStatic(DomainRedirectDB.class)) {
            setRootDomains(constants, domains, "www.example.sk");
            constants.when(() -> Constants.getString("multiDomainAdminHost")).thenReturn("admin.example.sk, cms.example.sk");
            constants.when(() -> Constants.getString("passwordResetAllowedHosts")).thenReturn("one.example.sk, EXTRA.example.sk");

            request.setServerName("www.example.sk");
            assertEquals("https://www.example.sk", UserChangePasswordService.getPasswordResetBaseHref(request));
            request.setServerName("other.example.sk");
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
            request.setServerName("extra.example.sk");
            assertEquals("https://extra.example.sk", UserChangePasswordService.getPasswordResetBaseHref(request));

            request.setAttribute(UsersDB.IS_ADMIN_SECTION_KEY, true);
            assertEquals("https://extra.example.sk", UserChangePasswordService.getPasswordResetBaseHref(request));
            request.setServerName("www.example.sk");
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
            request.setServerName("other.cms.example.sk");
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
            request.setServerName("cms.example.sk");
            assertEquals("https://cms.example.sk", UserChangePasswordService.getPasswordResetBaseHref(request));
        }
    }

    @Test
    void resetValidatesTheEffectiveProxyHostAndPreservesTheContextPath() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("www.example");
        request.setContextPath("/app");
        try (var constants = mockStatic(Constants.class); var domains = mockStatic(GroupsDB.class);
                var aliases = mockStatic(DomainRedirectDB.class)) {
            setRootDomains(constants, domains, "www.example");
            assertEquals("https://www.example/app", UserChangePasswordService.getPasswordResetBaseHref(request));
            constants.when(() -> Constants.getBoolean("serverBeyoundProxy")).thenReturn(true);
            request.addHeader("X-Forwarded-Host", "other.example");
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
        }
    }

    @Test
    void resetAcceptsAnAliasOnlyForAKnownRootDomain() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(UsersDB.IS_ADMIN_SECTION_KEY, true);
        request.setServerName("public.example");
        try (var constants = mockStatic(Constants.class); var domains = mockStatic(GroupsDB.class);
                var aliases = mockStatic(DomainRedirectDB.class)) {
            setRootDomains(constants, domains, "www.example");
            aliases.when(() -> DomainRedirectDB.getDomainFromAlias("public.example")).thenReturn("unknown.example");
            assertNull(UserChangePasswordService.getPasswordResetBaseHref(request));
            aliases.when(() -> DomainRedirectDB.getDomainFromAlias("public.example")).thenReturn("www.example");
            assertEquals("https://public.example", UserChangePasswordService.getPasswordResetBaseHref(request));
        }
    }

    private static void setRootDomains(MockedStatic<Constants> constants, MockedStatic<GroupsDB> domains, String... names) {
        constants.when(() -> Constants.getBoolean("multiDomainEnabled")).thenReturn(true);
        GroupsDB groups = mock(GroupsDB.class);
        domains.when(GroupsDB::getInstance).thenReturn(groups);
        when(groups.getAllDomainsList()).thenReturn(List.of(names));
    }

    @Test
    void createChangePasswordAdminlogBeansShouldUseSameTokenForEveryIssuedUser() {
        UserDetailsEntity firstUser = mockUserEntity(11L);
        UserDetailsEntity secondUser = mockUserEntity(22L);

        try (MockedStatic<Adminlog> adminlog = mockStatic(Adminlog.class)) {
            UserChangePasswordService.createChangePasswordAdminlogBeans(
                    List.of(firstUser, secondUser),
                    AUTH_VALUE);

            adminlog.verify(() -> Adminlog.add(
                    eq(Adminlog.TYPE_USER_CHANGE_PASSWORD),
                    eq(11),
                    anyString(),
                    eq(AUTH_VALUE),
                    eq(RESET_ADMINLOG_MARKER)));
            adminlog.verify(() -> Adminlog.add(
                    eq(Adminlog.TYPE_USER_CHANGE_PASSWORD),
                    eq(22),
                    anyString(),
                    eq(AUTH_VALUE),
                    eq(RESET_ADMINLOG_MARKER)));
            adminlog.verifyNoMoreInteractions();
        }
    }

    @Test
    void deleteChangePasswordAdminlogBeanShouldConsumeAllRecordsForAuthInSingleStatement() {
        assertAllResetRecordsConsumed(() -> UserChangePasswordService.deleteChangePasswordAdminlogBean(
                RESET_LOGIN + UserChangePasswordService.LOGINS_SEPARATOR + "second-login",
                AUTH));
    }

    @Test
    void deleteChangePasswordAdminlogBeanForUserShouldConsumeAllRecordsForAuthInSingleStatement() {
        UserDetails user = mock(UserDetails.class);
        assertAllResetRecordsConsumed(() -> UserChangePasswordService.deleteChangePasswordAdminlogBean(user, AUTH));
    }

    @Test
    void failedPasswordSaveKeepsResetRequestForRetry() {
        UserDetails user = new UserDetails();
        try (var users = mockStatic(UsersDB.class); var queries = mockConstruction(SimpleQuery.class)) {
            users.when(() -> UsersDB.saveUser(user)).thenReturn(false);

            assertFalse(UserChangePasswordService.completePasswordReset(user, user, "new-password", AUTH));

            users.verify(() -> UsersDB.saveUser(user));
            assertTrue(queries.constructed().isEmpty(), "A failed save must leave the reset records intact");
        }
    }

    @Test
    void successfulPasswordSaveForSelectedLoginConsumesResetRequest() {
        UserDetails owner = new UserDetails();
        owner.setUserId(1);
        UserDetails selected = new UserDetails();
        selected.setUserId(2);
        try (var users = mockStatic(UsersDB.class)) {
            users.when(() -> UsersDB.saveUser(selected)).thenAnswer(invocation -> {
                assertEquals("new-password", selected.getPassword());
                return true;
            });

            assertAllResetRecordsConsumed(() ->
                    assertTrue(UserChangePasswordService.completePasswordReset(owner, selected, "new-password", AUTH)));
            users.verify(() -> UsersDB.saveUser(selected));
            users.verifyNoMoreInteractions();
        }
    }

    @Test
    void verifyLoginValueShouldRejectSingleLoginWhenResetRecordDoesNotExist() {
        try (MockedStatic<Constants> constants = mockPasswordResetValidity();
                MockedStatic<UsersDB> users = mockUser(RESET_LOGIN);
                MockedConstruction<ComplexQuery> queries = mockAdminlogQuery(1, List.of())) {
            assertFalse(UserChangePasswordService.verifyLoginValue(RESET_LOGIN, RESET_LOGIN, AUTH, null),
                    "A password reset without a matching audit record must be rejected");

            assertResetQueryTargetsUser(queries, 1);
        }
    }

    @Test
    void verifyLoginValueShouldRejectDifferentSelectedLoginForSingleLoginReset() {
        try (MockedStatic<Constants> constants = mockPasswordResetValidity()) {
            assertFalse(UserChangePasswordService.verifyLoginValue(RESET_LOGIN, "admin", AUTH, null),
                    "A reset record must not authorize changing a different login");
        }
    }

    @Test
    void verifyLoginValueShouldAcceptMatchingLoginWithValidResetRecord() {
        AdminlogBean resetRecord = createResetRecord(0);

        try (MockedStatic<Constants> constants = mockPasswordResetValidity();
                MockedStatic<UsersDB> users = mockUser(RESET_LOGIN);
                MockedConstruction<ComplexQuery> queries = mockAdminlogQuery(1, List.of(resetRecord))) {
            assertTrue(UserChangePasswordService.verifyLoginValue(RESET_LOGIN, RESET_LOGIN, AUTH, null),
                    "A fresh reset record must authorize its matching login");

            assertResetQueryTargetsUser(queries, 1);
        }
    }

    @Test
    void verifyLoginValueShouldNotTrustCustomSendPasswordMethodWithoutResetRecord() {
        try (MockedStatic<Constants> constants = mockPasswordResetValidity();
                MockedStatic<UsersDB> users = mockUser(RESET_LOGIN);
                MockedConstruction<ComplexQuery> queries = mockAdminlogQuery(1, List.of())) {
            constants.when(() -> Constants.getString("sendPasswordMethod")).thenReturn("custom.PasswordReset.send");

            assertFalse(UserChangePasswordService.verifyLoginValue(RESET_LOGIN, RESET_LOGIN, AUTH, null),
                    "A custom password sender must not bypass reset-token verification");

            assertResetQueryTargetsUser(queries, 1);
        }
    }

    @Test
    void verifyLoginValueShouldRejectNonResetPasswordAuditRecord() {
        AdminlogBean passwordChangeRecord = createResetRecord(0);
        passwordChangeRecord.setSubId2(-1);

        try (MockedStatic<Constants> constants = mockPasswordResetValidity();
                MockedStatic<UsersDB> users = mockUser(RESET_LOGIN);
                MockedConstruction<ComplexQuery> queries = mockAdminlogQuery(1, List.of(passwordChangeRecord))) {
            assertFalse(UserChangePasswordService.verifyLoginValue(RESET_LOGIN, RESET_LOGIN, AUTH, null),
                    "A regular password-change audit record must not be accepted as a reset token");

            assertResetQueryTargetsUser(queries, 1);
        }
    }

    @Test
    void verifyLoginValueShouldRejectExpiredResetRecord() {
        AdminlogBean expiredResetRecord = createResetRecord(31);

        try (MockedStatic<Constants> constants = mockPasswordResetValidity();
                MockedStatic<UsersDB> users = mockUser(RESET_LOGIN);
                MockedConstruction<ComplexQuery> queries = mockAdminlogQuery(1, List.of(expiredResetRecord))) {
            assertFalse(UserChangePasswordService.verifyLoginValue(RESET_LOGIN, RESET_LOGIN, AUTH, null),
                    "An expired reset record must be rejected on form submission");

            assertResetQueryTargetsUser(queries, 1);
        }
    }

    @Test
    void verifyLoginValueShouldRequireTokenForSelectedLoginInMultiLoginFlow() {
        String selectedLogin = "admin";

        try (MockedStatic<Constants> constants = mockPasswordResetValidity();
                MockedStatic<UsersDB> users = mockUser(selectedLogin, 2);
                MockedConstruction<ComplexQuery> queries = mockAdminlogQuery(2, List.of())) {
            assertFalse(UserChangePasswordService.verifyLoginValue(
                    RESET_LOGIN + UserChangePasswordService.LOGINS_SEPARATOR + selectedLogin,
                    selectedLogin,
                    AUTH,
                    null),
                    "A token issued only for the first login must not authorize an injected login");

            assertResetQueryTargetsUser(queries, 2);
        }
    }

    @Test
    void verifyLoginValueShouldAcceptIssuedTokenForSecondLogin() {
        String selectedLogin = "second-login";
        AdminlogBean resetRecord = createResetRecord(0);

        try (MockedStatic<Constants> constants = mockPasswordResetValidity();
                MockedStatic<UsersDB> users = mockUser(selectedLogin, 2);
                MockedConstruction<ComplexQuery> queries = mockAdminlogQuery(2, List.of(resetRecord))) {
            assertTrue(UserChangePasswordService.verifyLoginValue(
                    RESET_LOGIN + UserChangePasswordService.LOGINS_SEPARATOR + selectedLogin,
                    selectedLogin,
                    AUTH,
                    null),
                    "A reset record issued for the selected login must remain valid in a multi-login flow");

            assertResetQueryTargetsUser(queries, 2);
        }
    }

    @Test
    void verifyLoginValueShouldRejectSelectedLoginMissingFromIssuedList() {
        try (MockedStatic<Constants> constants = mockPasswordResetValidity()) {
            assertFalse(UserChangePasswordService.verifyLoginValue(RESET_LOGIN, "admin", AUTH, null),
                    "The selected login must be present in the login list issued with the reset link");
        }
    }

    private static AdminlogBean createResetRecord(int ageInMinutes) {
        AdminlogBean record = new AdminlogBean();
        record.setSubId2(RESET_ADMINLOG_MARKER);
        record.setCreateDate(new Timestamp(System.currentTimeMillis() - ageInMinutes * 60L * 1000L));
        return record;
    }

    private static MockedStatic<Constants> mockPasswordResetValidity() {
        MockedStatic<Constants> constants = mockStatic(Constants.class);
        constants.when(() -> Constants.getInt("passwordResetValidityInMinutes")).thenReturn(30);
        return constants;
    }

    private static MockedStatic<UsersDB> mockUser(String login) {
        return mockUser(login, 1);
    }

    private static MockedStatic<UsersDB> mockUser(String login, int userId) {
        UserDetails user = mock(UserDetails.class);
        when(user.getUserId()).thenReturn(userId);

        MockedStatic<UsersDB> users = mockStatic(UsersDB.class);
        users.when(() -> UsersDB.getUser(login)).thenReturn(user);
        return users;
    }

    private static UserDetailsEntity mockUserEntity(long userId) {
        UserDetailsEntity user = mock(UserDetailsEntity.class);
        when(user.getId()).thenReturn(userId);
        return user;
    }

    private static void assertAllResetRecordsConsumed(Runnable deleteAction) {
        try (MockedConstruction<SimpleQuery> queries = mockConstruction(SimpleQuery.class)) {
            deleteAction.run();

            assertEquals(1, queries.constructed().size());
            SimpleQuery query = queries.constructed().get(0);
            verify(query).execute(
                    RESET_ADMINLOG_DELETE_SQL,
                    Adminlog.TYPE_USER_CHANGE_PASSWORD,
                    AUTH_VALUE,
                    RESET_ADMINLOG_MARKER);
            verifyNoMoreInteractions(query);
        }
    }

    @SuppressWarnings({ "unchecked" })
    private static void assertResetQueryTargetsUser(MockedConstruction<ComplexQuery> queries, int userId) {
        assertEquals(1, queries.constructed().size());
        ComplexQuery query = queries.constructed().get(0);
        verify(query).setSql(RESET_ADMINLOG_SELECT_SQL);
        verify(query).setParams(
                Adminlog.TYPE_USER_CHANGE_PASSWORD,
                userId,
                AUTH_VALUE,
                RESET_ADMINLOG_MARKER);
        verify(query).list(any(Mapper.class));
        verifyNoMoreInteractions(query);
    }

    @SuppressWarnings({ "unchecked" })
    private static MockedConstruction<ComplexQuery> mockAdminlogQuery(
            int expectedUserId,
            List<AdminlogBean> records) {
        return mockConstruction(ComplexQuery.class, (query, context) -> {
            when(query.setSql(RESET_ADMINLOG_SELECT_SQL)).thenReturn(query);
            when(query.setParams(
                    Adminlog.TYPE_USER_CHANGE_PASSWORD,
                    expectedUserId,
                    AUTH_VALUE,
                    RESET_ADMINLOG_MARKER)).thenReturn(query);
            doReturn(records).when(query).list(any(Mapper.class));
        });
    }
}
