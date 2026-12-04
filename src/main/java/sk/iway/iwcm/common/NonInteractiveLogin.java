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

/** Marks the credential check of a login mechanism that cannot complete a second factor. */
public final class NonInteractiveLogin implements AutoCloseable {
    private static final ThreadLocal<NonInteractiveLogin> ACTIVE = new ThreadLocal<>();
    private final NonInteractiveLogin previous = ACTIVE.get();
    private final HttpServletRequest request;
    private int allowedUserId = -1;

    public NonInteractiveLogin(HttpServletRequest request) {
        this.request = request;
        ACTIVE.set(this);
    }

    @Override
    public void close() {
        if (previous == null) ACTIVE.remove();
        else ACTIVE.set(previous);
    }

    /** Applies the policy to the actual credential row, before recording a successful login. */
    static boolean allows(ResultSet account) throws SQLException {
        NonInteractiveLogin login = ACTIVE.get();
        if (login == null) return true;
        if (Tools.isNotEmpty(account.getString("mobile_device"))
            || (account.getBoolean("is_admin") && Constants.getBoolean("isGoogleAuthRequiredForAdmin"))) return false;
        login.allowedUserId = account.getInt("user_id");
        return true;
    }

    /** Custom login providers can supply an identity without going through the WebJET credential query. */
    static void checkAllowed(Identity user) {
        NonInteractiveLogin login = ACTIVE.get();
        if (login == null || user == null) return;
        if (user.getUserId() > 0 && user.getUserId() == login.allowedUserId) return;
        boolean allowed = new ComplexQuery().setSql("SELECT mobile_device, is_admin, user_id FROM users WHERE user_id=?")
            .setParams(user.getUserId()).list(NonInteractiveLogin::allows).contains(Boolean.TRUE);
        if (allowed) return;
        LogonTools.setLoginBlocked(login.request);
        Adminlog.add(Adminlog.TYPE_USER_LOGON, user.getUserId(), "Non-interactive login rejected", -1, -1);
        throw new BadCredentialsException("Bad credentials");
    }
}
