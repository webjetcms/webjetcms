package sk.iway.iwcm.users;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.dmail.EmailDB;
import sk.iway.iwcm.test.BaseWebjetTest;

class UsersDBNewsletterTest extends BaseWebjetTest {
    private static final String EMAIL = "autotest@example.org";
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private AutoCloseable mocks;
    @Mock private MockedStatic<DBPool> pool;
    @Mock private MockedStatic<UserGroupsDB> groups;
    @Mock private MockedStatic<SendMail> mail;
    @Mock private MockedStatic<SpamProtection> spam;
    @Mock private MockedStatic<EmailDB> emails;
    @Mock private MockedStatic<Adminlog> log;
    @Mock private Connection db;
    @Mock private ResultSet account;
    @Mock private ResultSet link;
    @Mock private PreparedStatement insert;
    @Mock private PreparedStatement resend;
    @Mock private PreparedStatement claim;
    @Mock private PreparedStatement update;

    @BeforeEach
    void setUp() throws Exception {
        mocks = MockitoAnnotations.openMocks(this);
        request.setParameter("email", EMAIL);
        request.setParameter("user_group_id", "10");
        request.setRemoteAddr("192.168.1.1");
        spam.when(() -> SpamProtection.canPost(eq("dmail"), nullable(String.class), eq(request))).thenReturn(true);
        mail.when(() -> SendMail.send(anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(true);
        emails.when(() -> EmailDB.addUnsubscribedEmail(EMAIL)).thenReturn(true);
        emails.when(() -> EmailDB.deleteUnsubscribedEmail(EMAIL)).thenReturn(true);
        UserGroupsDB catalog = mock(UserGroupsDB.class);
        groups.when(UserGroupsDB::getInstance).thenReturn(catalog);
        when(catalog.getUserGroups()).thenReturn(List.of(
                group(10, UserGroupDetails.TYPE_EMAIL, true, true, false),
                group(11, UserGroupDetails.TYPE_EMAIL, true, false, false),
                group(12, UserGroupDetails.TYPE_PERMS, true, true, false),
                group(13, UserGroupDetails.TYPE_EMAIL, false, true, false),
                group(14, UserGroupDetails.TYPE_EMAIL, true, true, true)));

        pool.when(() -> DBPool.getConnection(request)).thenReturn(db);
        pool.when(DBPool::getConnectionReadUncommited).thenReturn(db);
        PreparedStatement find = mock(PreparedStatement.class);
        when(db.prepareStatement(contains("FROM  users WHERE"))).thenReturn(find);
        when(find.executeQuery()).thenReturn(account);
        when(account.next()).thenReturn(true);
        when(account.getInt("user_id")).thenReturn(42);
        when(account.getString("email")).thenReturn(EMAIL);
        when(account.getBoolean("authorized")).thenReturn(true);
        when(db.prepareStatement(startsWith("INSERT INTO user_group_verify"))).thenReturn(insert);
        when(insert.executeUpdate()).thenReturn(1);
        when(db.prepareStatement(startsWith("UPDATE user_group_verify SET user_groups="))).thenReturn(resend);
        PreparedStatement lookup = mock(PreparedStatement.class);
        when(db.prepareStatement(contains("FROM user_group_verify WHERE hash=? AND verify_date IS NULL"))).thenReturn(lookup);
        when(lookup.executeQuery()).thenReturn(link);
        when(link.next()).thenReturn(true);
        when(link.getInt("verify_id")).thenReturn(7);
        when(link.getInt("user_id")).thenReturn(42);
        when(link.getString("email")).thenReturn(EMAIL);
        when(link.getString("user_groups")).thenReturn("10");
        when(db.prepareStatement(startsWith("UPDATE user_group_verify SET verify_date="))).thenReturn(claim);
        when(claim.executeUpdate()).thenReturn(1, 0);
        when(db.prepareStatement(startsWith("UPDATE users SET"))).thenReturn(update);
        when(update.executeUpdate()).thenReturn(1);
    }

    @AfterEach
    void close() throws Exception {
        mocks.close();
    }

    private static UserGroupDetails group(int id, int type, boolean editable, boolean verify, boolean approve) {
        UserGroupDetails group = new UserGroupDetails();
        group.setUserGroupId(id);
        group.setUserGroupType(type);
        group.setAllowUserEdit(editable);
        group.setRequireEmailVerification(verify);
        group.setRequireApprove(approve);
        return group;
    }

    private int submit(boolean simple, String body) {
        return UsersDB.subscribeEmail(new UserDetails(request), request, body, "sender@example.org", "Autotest", "Newsletter", simple);
    }

    private UserDetails confirm(String action) throws Exception {
        String hash = action + "B".repeat(30);
        when(link.getString("hash")).thenReturn(hash);
        return UsersDB.authorizeEmail(request, hash);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "12", "13", "14", "99", "10,12", "invalid"})
    void rejectsInvalidSelectionsBeforeWritingOrSending(String id) {
        request.setParameter("user_group_id", new String[]{"10", id});
        assertEquals(-1, submit(false, "!HASH!"));
        request.setParameter("user_group_id", id);
        assertEquals(-1, submit(true, "!HASH!"));
        verifyNoInteractions(insert, update);
        mail.verifyNoInteractions();
    }

    @Test
    void distinguishesFormsAndRejectsAnonymousDirectChanges() {
        request.removeParameter("user_group_id");
        assertEquals(-1, submit(false, "!HASH!"));
        request.setParameter("user_group_id", "11");
        assertEquals(-1, submit(true, "!HASH!"));
        assertEquals(-1, submit(false, null));
        verifyNoInteractions(insert, update);
        assertEquals(42, submit(false, "!HASH!"));
    }

    @Test
    void usesStoredIdentityAndOnlyConfirmsOnceWithCurrentGroups() throws Exception {
        request.setParameter("userId", "77");
        request.setParameter("email", "AUTOTEST@example.org");
        assertEquals(42, submit(true, "!HASH!"));
        verify(insert).setInt(5, 42);
        verify(insert).setString(1, "10");
        verify(insert).setString(6, EMAIL);
        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(insert).setString(eq(2), hash.capture());
        mail.verify(() -> SendMail.send("Autotest", "sender@example.org", EMAIL, "Newsletter", hash.getValue()));

        when(link.getString("hash")).thenReturn(hash.getValue());
        when(account.getString("user_groups")).thenReturn("11,12,13,14");
        assertNotNull(UsersDB.authorizeEmail(request, hash.getValue()));
        verify(update).setString(1, "11,12,13,14,10");
        verify(db).prepareStatement(startsWith("UPDATE users SET user_groups=? WHERE user_id=? AND email=?"));
        assertNull(UsersDB.authorizeEmail(request, hash.getValue()));
        verify(update).executeUpdate();
        emails.verify(() -> EmailDB.deleteUnsubscribedEmail(EMAIL));
    }

    @Test
    void createsAPendingSubscriberWithAServerAssignedId() throws Exception {
        request.setParameter("userId", "77");
        request.setParameter("login", "not-a-newsletter-login");
        when(account.next()).thenReturn(false);
        try (var users = mockStatic(UsersDB.class, CALLS_REAL_METHODS)) {
            users.when(() -> UsersDB.saveUser(any())).thenAnswer(invocation -> {
                UserDetails subscriber = invocation.getArgument(0);
                assertEquals(-1, subscriber.getUserId());
                assertNotEquals(request.getParameter("login"), subscriber.getLogin());
                assertFalse(subscriber.isAuthorized());
                assertEquals("", subscriber.getUserGroupsIds());
                subscriber.setUserId(42);
                return true;
            });
            assertEquals(42, submit(true, "!HASH!"));
        }
        verify(insert).setInt(5, 42);
        verify(insert).setString(eq(2), startsWith("NS"));
        verifyNoInteractions(update);
    }

    @Test
    void onlyReplacesAnOutstandingFirstConfirmationForAnInactiveAccount() throws Exception {
        when(account.getBoolean("authorized")).thenReturn(false);
        when(resend.executeUpdate()).thenReturn(0, 1);
        assertEquals(-1, submit(true, "!HASH!"));
        mail.verifyNoInteractions();
        assertEquals(42, submit(true, "!HASH!"));
        verify(db, times(2)).prepareStatement(contains("AND verify_date IS NULL AND hash LIKE 'N%'"));
        verify(resend, times(2)).setString(eq(2), startsWith("NS"));
        verifyNoInteractions(insert, update);
    }

    @Test
    void directChangeRequiresTheOwnerAndPreservesAccessGroupsAndAccountStatus() throws Exception {
        Identity owner = new Identity();
        owner.setUserId(42);
        owner.setEmail(EMAIL);
        request.getSession().setAttribute(Constants.USER_KEY, owner);
        when(account.getString("user_groups")).thenReturn("12,13");
        assertEquals(-1, submit(true, null));
        request.setParameter("user_group_id", "11");
        assertEquals(42, submit(false, null));
        verify(db).prepareStatement(startsWith("UPDATE users SET user_groups=? WHERE user_id=? AND email=?"));
        verify(update).setString(1, "12,13,11");
        assertEquals("12,13,11", owner.getUserGroupsIds());
        mail.verifyNoInteractions();
    }

    @Test
    void onlyExplicitUnsubscribeCanDisableTheLastNewsletterGroup() throws Exception {
        when(account.getString("user_groups")).thenReturn("10");
        request.removeParameter("user_group_id");
        assertEquals(-1, submit(false, "!HASH!"));
        assertEquals(42, UsersDB.unsubscribeEmail(new UserDetails(request), request, "!HASH!", "sender@example.org", "Autotest", "Newsletter"));
        verify(insert).setString(1, "*");
        verify(insert).setString(eq(2), startsWith("EU"));
        when(link.getString("user_groups")).thenReturn("*");
        assertNotNull(confirm("EU"));
        verify(db).prepareStatement(startsWith("UPDATE users SET authorized="));
        verify(update).executeUpdate();
        emails.verify(() -> EmailDB.addUnsubscribedEmail(EMAIL));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void resubscribesAnActiveUserOnlyAfterEmailConfirmation(boolean simple) throws Exception {
        // Standard unsubscribe adds the address to emails_unsubscribed and keeps the account and groups intact.
        when(account.getString("user_groups")).thenReturn("10");
        var unsubscribed = new HashSet<>(List.of(EMAIL));
        emails.when(() -> EmailDB.deleteUnsubscribedEmail(EMAIL)).thenAnswer(invocation -> unsubscribed.remove(EMAIL));

        assertEquals(42, submit(simple, "!HASH!"));
        assertTrue(unsubscribed.contains(EMAIL));
        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        mail.verify(() -> SendMail.send(eq("Autotest"), eq("sender@example.org"), eq(EMAIL), eq("Newsletter"), hash.capture()));

        when(link.getString("hash")).thenReturn(hash.getValue());
        UserDetails subscriber = UsersDB.authorizeEmail(request, hash.getValue());
        assertNotNull(subscriber);
        assertFalse(unsubscribed.contains(EMAIL));
        assertEquals(42, subscriber.getUserId());
        assertTrue(subscriber.isAuthorized());
        assertEquals("10", subscriber.getUserGroupsIds());
        verifyNoInteractions(update);
    }

    @Test
    void rejectsResubscriptionWhenRemovingTheUnsubscribedEmailFails() throws Exception {
        when(account.getString("user_groups")).thenReturn("10");
        emails.when(() -> EmailDB.deleteUnsubscribedEmail(EMAIL)).thenReturn(false);

        assertNull(confirm("ES"));
        emails.verify(() -> EmailDB.deleteUnsubscribedEmail(EMAIL));
    }

    @Test
    void rejectsUnsubscriptionWhenAddingTheUnsubscribedEmailFails() throws Exception {
        when(account.getString("user_groups")).thenReturn("10");
        emails.when(() -> EmailDB.addUnsubscribedEmail(EMAIL)).thenReturn(false);

        assertNull(confirm("EU"));
        emails.verify(() -> EmailDB.addUnsubscribedEmail(EMAIL));
    }

    @Test
    void explicitUnsubscribeCannotDisableAnAdministrator() throws Exception {
        when(account.getString("user_groups")).thenReturn("10");
        when(account.getBoolean("is_admin")).thenReturn(true);
        assertNotNull(confirm("EU"));
        verify(db).prepareStatement(startsWith("UPDATE users SET user_groups=? WHERE user_id=? AND email=?"));
        verify(update).setString(1, "");
        emails.verify(() -> EmailDB.addUnsubscribedEmail(EMAIL));
    }

    @Test
    void rejectsLegacyLinksMismatchedAddressesAndChangedGroupPermissions() throws Exception {
        assertNull(UsersDB.authorizeEmail(request, "1700000000000-1234"));
        when(link.getString("email")).thenReturn("other@example.org");
        assertNull(confirm("ES"));
        when(link.getString("email")).thenReturn(EMAIL);
        when(link.getString("user_groups")).thenReturn("12", "11", "");
        assertNull(confirm("EF"));
        assertNull(confirm("ES"));
        assertNull(confirm("ES"));
        verifyNoInteractions(claim, update);
        emails.verifyNoInteractions();
    }

    @Test
    void neverReactivatesDisabledAdminsOrPendingRegistrations() throws Exception {
        when(account.getBoolean("authorized")).thenReturn(false);
        when(account.getBoolean("is_admin")).thenReturn(true);
        assertNull(confirm("EF"));
        assertNull(confirm("NF"));
        when(account.getBoolean("is_admin")).thenReturn(false);
        when(account.getString("user_groups")).thenReturn("14");
        assertNull(confirm("ES"));
        assertNull(confirm("NS"));
        verifyNoInteractions(claim, update);
    }

    @Test
    void firstConfirmationActivatesOnlyAnUnchangedNewSubscriber() throws Exception {
        when(account.getBoolean("authorized")).thenReturn(false);
        assertNull(confirm("ES"));
        assertTrue(confirm("NS").isAuthorized());
        verify(db).prepareStatement(contains("AND authorize_hash IS NULL"));
        verify(update).setString(1, "10");
        verify(update).executeUpdate();
    }
}
