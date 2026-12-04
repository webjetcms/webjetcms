package sk.iway.iwcm.common;

import java.sql.ResultSet;
import java.sql.SQLException;

import org.springframework.security.authentication.BadCredentialsException;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.database.ComplexQuery;

/**
 * Identifies a login attempt that cannot prompt the user for a second factor.
 * HTTP Basic, API token and legacy logins open an instance in a try-with-resources block.
 * {@link LogonTools} can then find the active attempt on the same thread while verifying
 * credentials and before storing the identity in the session.
 *
 * <p>The thread-local value lasts only for the block. The administrator 2FA policy
 * applies to both the stored account and the identity supplied by the login provider.</p>
 */
public final class NonInteractiveLogin implements AutoCloseable {
    private static final ThreadLocal<NonInteractiveLogin> threads = new ThreadLocal<>();
    private final NonInteractiveLogin loginAttempt;
    private final HttpServletRequest request;
    private int allowedUserId = -1;

    /**
     * Makes this attempt active on the calling thread until {@link #close()} runs.
     * If another attempt is already active on this thread, saves it for restoration.
     *
     * @param request request used to record a failed login attempt
     */
    public NonInteractiveLogin(HttpServletRequest request) {
        this.request = request;
        loginAttempt = threads.get();
        threads.set(this);
    }

    /**
     * Restores the outer login attempt when blocks are nested. Closing the outermost
     * block clears the thread-local value before the servlet thread handles further work.
     */
    @Override
    public void close() {
        if (loginAttempt == null) threads.remove();
        else threads.set(loginAttempt);
    }

    /**
     * Checks whether the account can complete the active login without a second factor.
     * A configured TOTP secret or mandatory administrator 2FA rules out this login.
     * On success, the attempt remembers the account ID for {@link #checkAllowed(Identity)}.
     *
     * @param account current credential row from the users table
     * @return true if no non-interactive attempt is active or the account can use this login
     * @throws SQLException if an account column cannot be read
     */
    static boolean allows(ResultSet account) throws SQLException {
        NonInteractiveLogin login = threads.get();
        if (login == null) return true;
        if (Tools.isNotEmpty(account.getString("mobile_device"))
            || (account.getBoolean("is_admin") && Constants.getBoolean("isGoogleAuthRequiredForAdmin"))) return false;
        login.allowedUserId = account.getInt("user_id");
        return true;
    }

    /**
     * Checks the identity immediately before WebJET stores it in the session.
     * Checks mandatory 2FA for the identity's administrator role before reusing a previous
     * account check. An unchecked account ID is evaluated by {@link #allows(ResultSet)}.
     *
     * @param user identity to store, or null when clearing the session identity
     * @throws BadCredentialsException if the account requires 2FA or its eligibility cannot be confirmed
     */
    static void checkAllowed(Identity user) {
        NonInteractiveLogin login = threads.get();
        if (login == null || user == null) return;
        boolean requiresAdmin2FA = user.isAdmin() && Constants.getBoolean("isGoogleAuthRequiredForAdmin");
        if (!requiresAdmin2FA) {
            if (user.getUserId() > 0 && user.getUserId() == login.allowedUserId) return;
            boolean allowed = new ComplexQuery().setSql("SELECT mobile_device, is_admin, user_id FROM users WHERE user_id=?")
                .setParams(user.getUserId()).list(NonInteractiveLogin::allows).contains(Boolean.TRUE);
            if (allowed) return;
        }
        LogonTools.setLoginBlocked(login.request);
        Adminlog.add(Adminlog.TYPE_USER_LOGON, user.getUserId(), "Non-interactive login rejected", -1, -1);
        throw new BadCredentialsException("Bad credentials");
    }
}
