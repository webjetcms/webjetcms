package sk.iway.iwcm.users;

import java.io.Serializable;
import java.time.Duration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.googleauth.GoogleAuthenticator;
import sk.iway.iwcm.system.googleauth.GoogleAuthenticatorKey;
import sk.iway.iwcm.system.googleauth.GoogleAuthenticatorQRGenerator;
import sk.iway.iwcm.system.stripes.CSRF;

@RestController
public class UsersRestServiceController {

    private static final String PENDING_DEVICE = UsersRestServiceController.class.getName() + ".pendingDevice";
    private static final long SETUP_TIMEOUT = Duration.ofMinutes(10).toMillis();
    private record PendingDevice(int userId, String key, long expiresAt) implements Serializable {}

    private final UserDetailsRepository userDetailsRepository;

    @Autowired
    public UsersRestServiceController(UserDetailsRepository userDetailsRepository) {
        this.userDetailsRepository = userDetailsRepository;
    }

    private static UserDetails requireAdmin(HttpServletRequest request) {
        UserDetails user = UsersDB.getCurrentUser(request.getSession(false));
        if (user == null || !user.isAdmin() || !Constants.getBoolean("2factorAuthEnabled")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user;
    }

    @GetMapping("/admin/users/2factorauthNew")
    public String getGauthNew(HttpServletRequest request) {
        UserDetails user = requireAdmin(request);
        GoogleAuthenticatorKey key = new GoogleAuthenticator().createCredentials();
        String issuer = "WebJET " + Constants.getInstallName() + " (" + Tools.getServerName(request) + ")";
        String url = GoogleAuthenticatorQRGenerator.getOtpAuthURL(issuer, user.getLogin(), key);
        request.getSession().setAttribute(PENDING_DEVICE, new PendingDevice(user.getUserId(), key.getKey(), Tools.getNow() + SETUP_TIMEOUT));
        return new JSONObject().put("secret", key.getKey()).put("url", url).put("scratch", key.getScratchCodes().get(0)).toString();
    }

    @GetMapping("/admin/users/2factorauth")
    public String getGauth(HttpServletRequest request) {
        UserDetails user = requireAdmin(request);
        return Tools.isNotEmpty(userDetailsRepository.getMobileDeviceByUserId((long) user.getUserId())) ? "true" : "";
    }

    @PostMapping("/admin/users/2factorauth")
    public String setGauth(@RequestParam("action") String action, HttpServletRequest request) {
        long userId = requireAdmin(request).getUserId();
        Prop prop = Prop.getInstance(request);
        if (!CSRF.verifyTokenAjax(request)) return prop.getText("components.csrfError");
        if (LogonTools.isLoginBlocked(request)) return prop.getText("logon.error.blocked");

        HttpSession session = request.getSession();
        String currentKey = userDetailsRepository.getMobileDeviceByUserId(userId);
        boolean hasDevice = Tools.isNotEmpty(currentKey);
        String newKey = requestedDeviceKey(session, userId, hasDevice, action);
        if (newKey == null) return prop.getText("user.gauth.reload");

        boolean allowPasswordlessEnrollment = Constants.getBoolean("2factorAuthAllowEnrollmentWithoutPassword");
        String storedPassword = null;
        if (!hasDevice && !allowPasswordlessEnrollment) {
            String password = request.getParameter("password");
            storedPassword = userDetailsRepository.getPasswordByUserId(userId);
            if (Tools.isEmpty(password) || Tools.isEmpty(storedPassword)
                    || !LogonTools.isPasswordCorrect(password, userDetailsRepository.getPasswordSaltByUserId(userId), storedPassword)) {
                LogonTools.setLoginBlocked(request);
                return prop.getText("logon.err.wrongPass");
            }
        }

        if ((hasDevice && !validCode(currentKey, request.getParameter("currentCode")))
                || (!newKey.isEmpty() && !validCode(newKey, request.getParameter("newCode")))) {
            LogonTools.setLoginBlocked(request);
            return prop.getText("admin.logon.2fa.wrongCode");
        }

        // Allow corrections in the same dialog, but consume the CSRF token before committing a change.
        if (!CSRF.verifyTokenAndDeleteIt(request)) return prop.getText("components.csrfError");
        session.removeAttribute(PENDING_DEVICE);
        // Enrollment must never overwrite a device registered while the dialog was open.
        int updated;
        if (hasDevice) {
            updated = userDetailsRepository.changeMobileDevice(userId, newKey, currentKey);
        } else if (allowPasswordlessEnrollment) {
            updated = userDetailsRepository.enrollMobileDeviceWithoutPassword(userId, newKey);
        } else {
            updated = userDetailsRepository.enrollMobileDevice(userId, newKey, storedPassword);
        }
        return updated == 1 ? "" : prop.getText("user.gauth.reload");
    }

    /** Returns the server-issued key, an empty string for removal, or null for an invalid request. */
    private static String requestedDeviceKey(HttpSession session, long userId, boolean hasDevice, String action) {
        if ("disable".equals(action)) {
            if (!hasDevice || Constants.getBoolean("isGoogleAuthRequiredForAdmin")) return null;
            return "";
        }

        String expectedAction = hasDevice ? "replace" : "enable";
        if (!expectedAction.equals(action)) return null;

        Object pending = session.getAttribute(PENDING_DEVICE);
        if (pending instanceof PendingDevice device && device.userId() == userId && device.expiresAt() > Tools.getNow()) {
            return device.key();
        }
        session.removeAttribute(PENDING_DEVICE);
        return null;
    }

    private static boolean validCode(String key, String code) {
        return code != null && code.matches("[0-9]{6}") && new GoogleAuthenticator().authorize(key, Integer.parseInt(code));
    }
}
