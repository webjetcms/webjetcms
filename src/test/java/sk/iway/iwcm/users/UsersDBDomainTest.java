package sk.iway.iwcm.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.users.userdetail.UserDetailsEntity;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.components.users.userdetail.UserDetailsService;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.stripes.RegUserAction;
import sk.iway.iwcm.test.BaseWebjetTest;

class UsersDBDomainTest extends BaseWebjetTest {

    private static final String EMAIL = "student@example.org";
    private final RequestBean request = new RequestBean();
    private MockedStatic<Constants> constants;
    private MockedStatic<SetCharacterEncodingFilter> filter;
    private MockedStatic<GroupsDB> groups;

    @BeforeEach
    void setUp() {
        constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
        filter = mockStatic(SetCharacterEncodingFilter.class);
        groups = mockStatic(GroupsDB.class);

        // Keep the real application cache local to this test.
        constants.when(Constants::getServletContext).thenReturn(new MockServletContext());
        constants.when(() -> Constants.getString("wjVersion")).thenReturn("D");
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
        constants.when(() -> Constants.getBoolean("usersSplitByDomain")).thenReturn(true);
        constants.when(() -> Constants.getInt("domainIdCommon")).thenReturn(1);
        constants.when(() -> Constants.getString("domainIdFixedUrls")).thenReturn("/admin/logon,/reguser,/thumb/");
        request.setDomain("school.example");
        request.setUrl("/profile/");
        filter.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(request);
        groups.when(() -> GroupsDB.getDomainId("school.example")).thenReturn(83);
        groups.when(() -> GroupsDB.getDomainId("other.example")).thenReturn(91);
    }

    @AfterEach
    void tearDown() {
        groups.close();
        filter.close();
        constants.close();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin/logon/", "/RegUser.action", "/RegUserAjax.action", "/admin/importxls.do"})
    void splitAccountsUseRequestDomainEvenOnFixedUrls(String url) {
        request.setUrl(url);
        if (url.equals("/admin/importxls.do")) request.setQueryString("type=sk.iway.iwcm.users.ImportUsersXLS");
        assertEquals(1, CloudToolsForCore.getDomainId());
        assertEquals(" AND domain_id=83 ", UsersDB.getDomainIdSqlWhere(true));
        assertEquals(" domain_id=83 ", UsersDB.getDomainIdSqlWhere(false));

        UserDetailsEntity entity = new UserDetailsEntity();
        entity.prePersist();
        assertEquals(83, entity.getDomainId());
    }

    @Test
    void sharedUsersKeepGlobalLookupsAndFixedUrls() {
        constants.when(() -> Constants.getBoolean("usersSplitByDomain")).thenReturn(false);
        assertEquals(" ", UsersDB.getDomainIdSqlWhere(true));
        assertEquals(" 1=1 ", UsersDB.getDomainIdSqlWhere(false));
        assertEquals(83, CloudToolsForCore.getUserDomainId());
        request.setUrl("/RegUserAjax.action");
        assertEquals(1, CloudToolsForCore.getUserDomainId());
    }

    @Test
    void multiWebAlwaysFiltersUsers() {
        constants.when(() -> Constants.getString("wjVersion")).thenReturn("M");
        constants.when(() -> Constants.getBoolean("usersSplitByDomain")).thenReturn(false);
        request.setUrl("/admin/logon/");
        assertEquals(" AND domain_id=83 ", UsersDB.getDomainIdSqlWhere(true));
        assertEquals(83, CloudToolsForCore.getDomainId());
    }

    @Test
    void userFilterDoesNotDependOnExternalFiles() {
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(false);
        assertEquals(1, CloudToolsForCore.getDomainId());
        assertEquals(" AND domain_id=83 ", UsersDB.getDomainIdSqlWhere(true));
    }

    @ParameterizedTest
    @CsvSource({"school.example, 83, 1", "other.example, 91, 0"})
    void emailLinkUpdatesCheckDomainAndApprovalMode(String domain, int domainId, int affectedRows) throws Exception {
        request.setDomain(domain);
        String scope = " AND domain_id=" + domainId + " ";
        String approvalField = RegUserAction.REQUIRE_AUTHORIZATION_AFTER_VERIFICATION + "-admin@example.org";
        try (var pool = mockStatic(DBPool.class)) {
            Connection db = mock(Connection.class);
            PreparedStatement activate = mock(PreparedStatement.class);
            PreparedStatement confirm = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(db);
            when(db.prepareStatement("UPDATE users SET authorized=?, authorize_hash=NULL WHERE user_id=? AND authorize_hash=?"
                    + " AND authorize_hash NOT LIKE ? AND (field_e IS NULL OR field_e NOT LIKE ?)"
                    + " AND NOT EXISTS (SELECT 1 FROM user_groups ug WHERE ug.require_approve=" + DB.getBooleanSql(true)
                    + " AND ug.allow_user_edit=" + DB.getBooleanSql(true)
                    + " AND CONCAT(CONCAT(',', users.user_groups), ',') LIKE CONCAT(CONCAT('%,', ug.user_group_id), ',%'))"
                    + scope)).thenReturn(activate);
            when(db.prepareStatement("UPDATE users SET authorize_hash=NULL WHERE user_id=? AND authorize_hash=? AND field_e=? AND authorized=?"
                    + scope)).thenReturn(confirm);
            when(activate.executeUpdate()).thenReturn(affectedRows);
            when(confirm.executeUpdate()).thenReturn(affectedRows);

            assertEquals(affectedRows == 1, UsersDB.checkHast(41, "111"));
            verify(activate).setBoolean(1, true);
            verify(activate).setInt(2, 41);
            verify(activate).setString(3, "111");
            verify(activate).setString(4, UsersDB.ADMIN_APPROVAL_HASH_PREFIX + "%");
            verify(activate).setString(5, RegUserAction.REQUIRE_AUTHORIZATION_AFTER_VERIFICATION + "-%");
            verify(activate).executeUpdate();

            assertEquals(affectedRows == 1, UsersDB.consumeAdminApprovalHash(42, "222", approvalField));
            verify(confirm).setInt(1, 42);
            verify(confirm).setString(2, "222");
            verify(confirm).setString(3, approvalField);
            verify(confirm).setBoolean(4, false);
            verify(confirm).executeUpdate();
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {42, 0})
    void ajaxRegistrationUsesGeneratedIdInTheRequestDomain(int generatedId) throws Exception {
        request.setUrl("/RegUserAjax.action");
        try (var pool = mockStatic(DBPool.class)) {
            Connection reader = mock(Connection.class);
            Connection writer = mock(Connection.class);
            pool.when(DBPool::getConnectionReadUncommited).thenReturn(reader);
            pool.when(DBPool::getConnection).thenReturn(writer);
            doReturn(emptyRow()).when(reader).prepareStatement(anyString());
            PreparedStatement insert = mock(PreparedStatement.class);
            when(insert.executeUpdate()).thenReturn(1);
            when(writer.prepareStatement(contains("INSERT INTO"), eq(new String[] {"user_id"}))).thenReturn(insert);
            ResultSet keys = mock(ResultSet.class);
            when(insert.getGeneratedKeys()).thenReturn(keys);
            when(keys.next()).thenReturn(generatedId > 0);
            when(keys.getInt(1)).thenReturn(generatedId);
            UserDetails student = new UserDetails();
            student.setLogin("student");
            student.setSettingsDontSave(true);

            assertEquals(generatedId > 0, UsersDB.saveUser(student));
            assertEquals(generatedId > 0 ? generatedId : -1, student.getUserId());
            verify(insert).setInt(anyInt(), eq(83));
            verify(insert).executeUpdate();
            verify(reader).prepareStatement(contains(" AND domain_id=83 "));
            verify(writer, never()).prepareStatement(anyString());
            verify(writer).setAutoCommit(false);
            verify(writer, times(generatedId > 0 ? 1 : 0)).commit();
            verify(writer, times(generatedId > 0 ? 0 : 1)).rollback();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void failedInsertDoesNotSavePasswordOrSettingsOfExistingUser(boolean splitUsers) throws Exception {
        UserDetails existing = new UserDetails();
        existing.setLogin("student");
        existing.setUserId(42);
        UserDetails registration = new UserDetails();
        registration.setLogin(existing.getLogin());
        registration.setPassword("new-password");
        registration.setSettings(Map.of("language", new SettingsBean()));

        try (var pool = mockStatic(DBPool.class); var users = mockStatic(UsersDB.class);
             var service = mockStatic(UserDetailsService.class)) {
            users.when(() -> UsersDB.getUser(existing.getLogin())).thenReturn(existing);
            users.when(() -> UsersDB.saveUser(registration)).thenCallRealMethod();
            service.when(UserDetailsService::isUsersSplitByDomain).thenReturn(splitUsers);
            Connection writer = mock(Connection.class);
            PreparedStatement insert = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(writer);
            when(writer.prepareStatement(contains("INSERT INTO"), eq(new String[] {"user_id"}))).thenReturn(insert);
            when(insert.executeUpdate()).thenThrow(new SQLException("Duplicate login"));

            assertFalse(UsersDB.saveUser(registration));
            assertEquals(-1, registration.getUserId());
            verify(insert).executeUpdate();
            verify(writer).rollback();
            verify(writer, never()).prepareStatement(anyString());
            users.verify(() -> UsersDB.setSettings(anyInt(), anyMap()), never());
            service.verify(() -> UserDetailsService.savePassword(anyString(), anyInt()), never());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void failedUpdateDoesNotSavePasswordOrSettings(boolean splitUsers) throws Exception {
        UserDetails user = new UserDetails();
        user.setUserId(42);
        user.setLogin("student");
        user.setPassword("new-password");
        user.setSettings(Map.of("language", new SettingsBean()));

        try (var pool = mockStatic(DBPool.class); var users = mockStatic(UsersDB.class);
             var service = mockStatic(UserDetailsService.class)) {
            users.when(() -> UsersDB.saveUser(user)).thenCallRealMethod();
            service.when(UserDetailsService::isUsersSplitByDomain).thenReturn(splitUsers);
            Connection writer = mock(Connection.class);
            PreparedStatement update = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(writer);
            when(writer.prepareStatement(contains("UPDATE"))).thenReturn(update);
            when(update.executeUpdate()).thenThrow(new SQLException("Profile update failed"));

            assertFalse(UsersDB.saveUser(user));
            verify(update).executeUpdate();
            users.verify(() -> UsersDB.setSettings(anyInt(), anyMap()), never());
            service.verify(() -> UserDetailsService.savePassword(anyString(), anyInt()), never());
            verify(update).close();
            verify(writer).close();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void failedPasswordSaveIsReportedEvenWhenProfileUpdateSucceeded(boolean throwsException) throws Exception {
        UserDetails user = new UserDetails();
        user.setUserId(42);
        user.setLogin("student");
        user.setPassword("new-password");
        user.setSettingsDontSave(true);

        try (var pool = mockStatic(DBPool.class); var users = mockStatic(UsersDB.class);
             var service = mockStatic(UserDetailsService.class)) {
            users.when(() -> UsersDB.saveUser(user)).thenCallRealMethod();
            Connection writer = mock(Connection.class);
            PreparedStatement update = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(writer);
            when(writer.prepareStatement(contains("UPDATE"))).thenReturn(update);
            when(update.executeUpdate()).thenReturn(1);
            var passwordSave = service.<Boolean>when(() -> UserDetailsService.savePassword("new-password", 42));
            if (throwsException) passwordSave.thenThrow(new IllegalStateException("Password update failed"));
            else passwordSave.thenReturn(false);

            assertFalse(UsersDB.saveUser(user));
            verify(update).executeUpdate();
            service.verify(() -> UserDetailsService.savePassword("new-password", 42));
            constants.verify(() -> Constants.getString("userAfterSaveMethod"), never());
            users.verify(() -> UsersDB.removeUserFromCache(42));
        }
    }

    @ParameterizedTest
    @CsvSource({"0, false", "0, true", "1, true"})
    void onlyUpdateSettingsAndPasswordWhenTheAccountMatchesTheDomain(int affectedRows, boolean inDomain) throws Exception {
        try (var pool = mockStatic(DBPool.class); var service = mockStatic(UserDetailsService.class)) {
            service.when(UserDetailsService::isUsersSplitByDomain).thenCallRealMethod();
            service.when(() -> UserDetailsService.savePassword("new-password", 42)).thenReturn(true);
            Connection reader = mock(Connection.class);
            Connection writer = mock(Connection.class);
            pool.when(DBPool::getConnectionReadUncommited).thenReturn(reader);
            pool.when(DBPool::getConnection).thenReturn(writer);
            doReturn(emptyRow()).when(reader).prepareStatement(anyString());
            PreparedStatement update = mock(PreparedStatement.class);
            PreparedStatement check = inDomain ? userRow(42) : emptyRow();
            doReturn(update, check).when(writer).prepareStatement(anyString());
            when(update.executeUpdate()).thenReturn(affectedRows);
            UserDetails student = spy(new UserDetails());
            doReturn(null).when(student).getSettings();
            student.setUserId(42);
            student.setLogin("student");
            student.setPassword("new-password");

            assertEquals(inDomain, UsersDB.saveUser(student));
            verify(writer, times(affectedRows == 0 ? 2 : 1)).prepareStatement(contains("WHERE user_id=? AND domain_id=83 "));
            verify(update).executeUpdate();
            if (affectedRows == 0) verify(check).setInt(1, 42);
            verify(student, times(inDomain ? 1 : 0)).getSettings();
            service.verify(() -> UserDetailsService.savePassword("new-password", 42), times(inDomain ? 1 : 0));
            verify(writer).close();
        }
    }

    @Test
    void deleteOutsideDomainDoesNotStartWriting() throws Exception {
        try (var pool = mockStatic(DBPool.class)) {
            Connection reader = mock(Connection.class);
            pool.when(DBPool::getConnectionReadUncommited).thenReturn(reader);
            doReturn(emptyRow()).when(reader).prepareStatement(anyString());

            assertEquals("error", UsersDB.deleteUser(42));
            verify(reader).prepareStatement(contains(" AND domain_id=83 "));
            pool.verify(DBPool::getConnection, never());
        }
    }

    @Test
    void deleteLosingItsDomainMatchDoesNotRemovePermissions() throws Exception {
        try (var pool = mockStatic(DBPool.class); var log = mockStatic(Adminlog.class)) {
            Connection reader = mock(Connection.class);
            Connection writer = mock(Connection.class);
            pool.when(DBPool::getConnectionReadUncommited).thenReturn(reader);
            pool.when(DBPool::getConnection).thenReturn(writer);
            doReturn(userRow(42)).when(reader).prepareStatement(anyString());
            PreparedStatement delete = mock(PreparedStatement.class);
            when(writer.prepareStatement(anyString())).thenReturn(delete);
            when(delete.executeUpdate()).thenReturn(0);

            assertEquals("error", UsersDB.deleteUser(42));
            verify(writer).prepareStatement(contains(" AND domain_id=83 "));
            verify(delete).executeUpdate();
            verify(writer, times(1)).prepareStatement(anyString());
            verify(writer).close();
        }
    }

    @Test
    void idCacheChecksDomainAndSharedModeOnEveryRead() throws Exception {
        try (var pool = mockStatic(DBPool.class)) {
            Connection connection = mock(Connection.class);
            pool.when(DBPool::getConnectionReadUncommited).thenReturn(connection);
            doReturn(userRow(42), userRow(42), emptyRow()).when(connection).prepareStatement(anyString());
            constants.when(() -> Constants.getBoolean("usersSplitByDomain")).thenReturn(false);
            UserDetails shared = UsersDB.getUserCached(42);
            request.setDomain("other.example");
            assertSame(shared, UsersDB.getUserCached(42));

            constants.when(() -> Constants.getBoolean("usersSplitByDomain")).thenReturn(true);
            UserDetails local = UsersDB.getUserCached(42);
            assertEquals(42, local.getUserId());
            assertSame(local, UsersDB.getUserCached(42));
            request.setDomain("school.example");
            assertNull(UsersDB.getUserCached(42));
            verify(connection).prepareStatement(contains(" AND domain_id=91 "));
            verify(connection).prepareStatement(contains(" AND domain_id=83 "));
        }
    }

    @Test
    void emailCacheSeparatesDomainsAndOrderingAndHonorsEviction() throws Exception {
        try (var pool = mockStatic(DBPool.class)) {
            Connection connection = mock(Connection.class);
            pool.when(DBPool::getConnectionReadUncommited).thenReturn(connection);
            doReturn(userRow(42), userRow(43), userRow(51), emptyRow()).when(connection).prepareStatement(anyString());
            UserDetails first = UsersDB.getUserByEmail(EMAIL, false, 600);
            assertEquals(42, first.getUserId());
            assertSame(first, UsersDB.getUserByEmail(EMAIL, false, 600));
            assertEquals(43, UsersDB.getUserByEmail(EMAIL, true, 600).getUserId());

            request.setDomain("other.example");
            assertEquals(51, UsersDB.getUserByEmail(EMAIL, false, 600).getUserId());
            request.setDomain("school.example");
            assertSame(first, UsersDB.getUserByEmail(EMAIL, false, 600));
            UsersDB.removeUserFromCache(42);
            assertNull(UsersDB.getUserByEmail(EMAIL, false, 600));
            verify(connection, times(3)).prepareStatement(contains(" AND domain_id=83 "));
            verify(connection).prepareStatement(contains(" AND domain_id=91 "));
        }
    }

    @Test
    void emailLookupDoesNotPopulateLongLivedIdCache() throws Exception {
        try (var pool = mockStatic(DBPool.class)) {
            Connection connection = mock(Connection.class);
            pool.when(DBPool::getConnectionReadUncommited).thenReturn(connection);
            doReturn(userRow(42), userRow(42)).when(connection).prepareStatement(anyString());

            UserDetails byEmail = UsersDB.getUserByEmail(EMAIL, false, 600);
            UserDetails byId = UsersDB.getUserCached(42);
            assertEquals(42, byId.getUserId());
            assertNotSame(byEmail, byId);
            assertSame(byEmail, UsersDB.getUserByEmail(EMAIL, false, 600));
            assertSame(byId, UsersDB.getUserCached(42));
            verify(connection, times(2)).prepareStatement(anyString());
        }
    }

    @Test
    void jpaCacheChecksStoredDomainOnLoadAndOnHit() {
        ApplicationContext spring = mock(ApplicationContext.class);
        UserDetailsRepository repository = mock(UserDetailsRepository.class);
        request.setSpringContext(spring);
        when(spring.containsBean("userDetailsRepository")).thenReturn(true);
        when(spring.getBean("userDetailsRepository", UserDetailsRepository.class)).thenReturn(repository);
        UserDetailsEntity student = new UserDetailsEntity();
        student.setId(42L);
        student.setDomainId(83);
        when(repository.findById(42L)).thenReturn(Optional.of(student));

        request.setDomain("other.example");
        assertNull(UserDetailsService.getUserDetailsCached(42L));
        request.setDomain("school.example");
        assertEquals(42L, UserDetailsService.getUserDetailsCached(42L).getId());
        request.setDomain("other.example");
        assertNull(UserDetailsService.getUserDetailsCached(42L));
        constants.when(() -> Constants.getBoolean("usersSplitByDomain")).thenReturn(false);
        assertEquals(42L, UserDetailsService.getUserDetailsCached(42L).getId());
    }

    private PreparedStatement userRow(int id) throws SQLException {
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet row = mock(ResultSet.class);
        when(statement.executeQuery()).thenReturn(row);
        when(row.next()).thenReturn(true, false);
        when(row.getInt("user_id")).thenReturn(id);
        when(row.getString("email")).thenReturn(EMAIL);
        return statement;
    }

    private PreparedStatement emptyRow() throws SQLException {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeQuery()).thenReturn(mock(ResultSet.class));
        return statement;
    }
}
