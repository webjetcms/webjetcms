package sk.iway.iwcm.system.spring.passkey;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.users.devices.AdminDeviceService;

/**
 * Success handler for WebAuthn/PassKey authentication.
 * After successful passkey verification, establishes the WebJET session (Identity)
 * and Spring Security context, then redirects to admin.
 *
 * Follows the same pattern as OAuth2AdminSuccessHandler:
 * 1. Gets username from the WebAuthn authentication principal
 * 2. Finds the user in the WebJET database
 * 3. Creates Identity and sets it to the session
 * 4. Creates Spring Security authentication token
 * 5. Redirects to /admin/v9/
 */
public class PasskeyAuthSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    public PasskeyAuthSuccessHandler() {
        super("/admin/v9/");
        setAlwaysUseDefaultTargetUrl(false);
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        try {
            String username = authentication.getName();
            Logger.info(PasskeyAuthSuccessHandler.class, "PassKey authentication success for user: " + username);

            // Find user in WebJET CMS database
            UserDetails userDetails = UsersDB.getUser(username);
            if (userDetails == null) {
                Logger.error(PasskeyAuthSuccessHandler.class, "User not found: " + username);
                rejectLogin(request, response, "passkey_user_not_found");
                return;
            }

            if (userDetails.isAdmin() == false || userDetails.isAllowDateLogin() == false) {
                Logger.warn(PasskeyAuthSuccessHandler.class, "User " + username + " does not have admin login access");
                rejectLogin(request, response, "passkey_access_denied");
                return;
            }

            // Establish WebJET CMS session (Identity) - same pattern as OAuth2AdminSuccessHandler
            Identity identity = new Identity(userDetails);
            identity.setValid(true);
            LogonTools.logonUserWithAllChecks(identity, request);
            Adminlog.add(Adminlog.TYPE_USER_LOGON, "PassKey - user (ADMIN) successfully logged: name=" + userDetails.getLogin(), -1, -1);

            if (AdminDeviceService.requireVerification(request)) {
                response.sendRedirect(AdminDeviceService.VERIFICATION_URL);
                return;
            }
            LogonTools.afterSuccessLogon(request, response);
            response.sendRedirect(AdminDeviceService.getAfterLoginRedirect(request));
        } catch (Exception ex) {
            Logger.error(PasskeyAuthSuccessHandler.class, "PassKey onAuthenticationSuccess error: " + ex.getMessage(), ex);
            rejectLogin(request, response, "passkey_exception");
        }
    }

    /** Discards authentication saved before the success handler, including the request dispatch context. */
    private void rejectLogin(HttpServletRequest request, HttpServletResponse response, String error) throws IOException {
        LogonTools.clearUserFromSession(request.getSession());
        new RequestAttributeSecurityContextRepository().saveContext(SecurityContextHolder.getContext(), request, response);
        response.sendRedirect("/admin/logon/?error=" + error);
    }
}
