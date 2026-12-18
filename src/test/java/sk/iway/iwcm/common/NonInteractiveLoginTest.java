package sk.iway.iwcm.common;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.FilterChain;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.database.ComplexQuery;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.spring.ApiTokenAuthFilter;
import sk.iway.iwcm.system.spring.WebjetAuthentificationProvider;
import sk.iway.iwcm.users.PasswordSecurity;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;

/** Covers account enrollment and credential checks for HTTP Basic and API authentication. */
class NonInteractiveLoginTest {

    /** A configured factor and mandatory administrator enrollment independently require an interactive login. */
    @ParameterizedTest
    @CsvSource({"secret,true,false,false", "secret,false,false,false", ",true,true,false",
        ",false,true,true", ",true,false,true", "'',true,false,true"})
    void checksTheAccountOnlyDuringNonInteractiveLogin(String secret, boolean admin, boolean mandatory, boolean allowed) throws Exception {
        ResultSet account = mock(ResultSet.class);
        when(account.getString("mobile_device")).thenReturn(secret);
        when(account.getBoolean("is_admin")).thenReturn(admin);
        try (var config = mockStatic(Constants.class)) {
            config.when(() -> Constants.getBoolean("isGoogleAuthRequiredForAdmin")).thenReturn(mandatory);
            try (var attempt = new NonInteractiveLogin(new MockHttpServletRequest())) {
                assertEquals(allowed, NonInteractiveLogin.allows(account));
            }
            assertTrue(NonInteractiveLogin.allows(account));
        }
    }

    /** A provider-assigned administrator role requires 2FA even if the stored account was already allowed. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void mandatory2FARejectsProviderAdminBeforeStoringTheSession(boolean accountAlreadyChecked) throws Exception {
        var request = new MockHttpServletRequest();
        var session = request.getSession();
        var identity = new Identity();
        identity.setUserId(7);
        identity.setAdmin(true);

        try (var audit = mockStatic(Adminlog.class); var logon = mockStatic(LogonTools.class);
             var config = mockStatic(Constants.class, CALLS_REAL_METHODS); var lookup = mockConstruction(ComplexQuery.class);
             var attempt = new NonInteractiveLogin(request)) {
            config.when(() -> Constants.getBoolean("isGoogleAuthRequiredForAdmin")).thenReturn(true);
            logon.when(() -> LogonTools.setUserToSession(session, identity)).thenCallRealMethod();
            if (accountAlreadyChecked) {
                var account = mock(ResultSet.class);
                when(account.getInt("user_id")).thenReturn(identity.getUserId());
                when(account.getBoolean("is_admin")).thenReturn(false);
                assertTrue(NonInteractiveLogin.allows(account));
            }

            assertThrows(BadCredentialsException.class, () -> LogonTools.setUserToSession(session, identity));
            assertTrue(lookup.constructed().isEmpty());
            assertNull(session.getAttribute(Constants.USER_KEY));
            assertNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
            assertNull(SecurityContextHolder.getContext().getAuthentication());
            logon.verify(() -> LogonTools.setLoginBlocked(request));
            audit.verify(() -> Adminlog.add(Adminlog.TYPE_USER_LOGON, identity.getUserId(), "Non-interactive login rejected", -1, -1));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /** Both Basic branches and both accepted API credentials take the normal password failure path. */
    @ParameterizedTest
    @CsvSource({"basic,/admin/,password", "basic,/rest/,password", "api,/admin/rest/,password", "api,/admin/rest/,key"})
    void protectedAccountRejectsValidCredentials(String method, String path, String credential) throws Exception {
        var request = new MockHttpServletRequest("GET", path);
        var connection = mock(Connection.class);
        var statement = mock(PreparedStatement.class);
        var account = mock(ResultSet.class);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(account);
        when(account.next()).thenReturn(true);
        when(account.getString("password")).thenReturn("password-hash");
        when(account.getString("api_key")).thenReturn("salt|key-hash");
        when(account.getString("mobile_device")).thenReturn("enrolled");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try (var audit = mockStatic(Adminlog.class); var logon = mockStatic(LogonTools.class); var users = mockStatic(UsersDB.class);
             var config = mockStatic(Constants.class); var props = mockStatic(Prop.class);
             var pool = mockStatic(DBPool.class); var passwords = mockStatic(PasswordSecurity.class);
             var context = mockStatic(SetCharacterEncodingFilter.class)) {
            pool.when(DBPool::getConnection).thenReturn(connection);
            pool.when(() -> DBPool.getConnection(request)).thenReturn(connection);
            var prop = mock(Prop.class);
            props.when(() -> Prop.getInstance(request)).thenReturn(prop);
            when(prop.getText(anyString())).thenAnswer(call -> call.getArgument(0));
            logon.when(() -> LogonTools.logon(anyString(), anyString(), any(), any(), eq(request), eq(prop))).thenCallRealMethod();
            logon.when(() -> LogonTools.logonUser(eq(request), anyString(), anyString())).thenCallRealMethod();
            logon.when(() -> LogonTools.checkAllowLoginDates(account)).thenReturn(true);
            logon.when(() -> LogonTools.isPasswordCorrect("password", null, "password-hash")).thenReturn(true);
            passwords.when(() -> PasswordSecurity.isPasswordCorrect("key", "salt", "key-hash")).thenReturn(true);
            if ("basic".equals(method)) {
                var credentials = UsernamePasswordAuthenticationToken.unauthenticated("account", credential);
                assertThrows(BadCredentialsException.class, () -> new WebjetAuthentificationProvider().authenticate(credentials));
            } else {
                config.when(() -> Constants.getString("springSecurityAllowedAuths")).thenReturn("api-token");
                config.when(() -> Constants.getString("logonTokenHeaderName")).thenReturn("x-auth-token");
                users.when(() -> UsersDB.getUser("account")).thenReturn(new UserDetails());
                request.addHeader("x-auth-token", "account:" + credential);
                new ApiTokenAuthFilter().doFilter(request, new MockHttpServletResponse(), mock(FilterChain.class));
                assertNull(request.getAttribute("csrfDisabled"));
            }
            verify(account).getString("mobile_device");
            logon.verify(() -> LogonTools.setLoginBlocked(request));
            logon.verify(() -> LogonTools.setUserToSession(any(), any()), never());
            assertTrue(NonInteractiveLogin.allows(account));
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }
}
