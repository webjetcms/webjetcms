package sk.iway.iwcm.system.spring;

import java.io.IOException;
import java.util.Hashtable;
import java.util.Map;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.codec.binary.Base64;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.filter.GenericFilterBean;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.common.NonInteractiveLogin;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.logon.AdminLogonController;
import sk.iway.iwcm.users.UsersDB;

/**
 * Authenticates a request using the configured API token header. After a successful
 * login, the session is invalidated when the downstream filter chain returns normally.
 */
public class ApiTokenAuthFilter extends GenericFilterBean {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        boolean logged = logUserViaApiKey((HttpServletRequest)request, (HttpServletResponse)response);
        chain.doFilter(request, response);
		if (logged) {
			((HttpServletRequest)request).getSession().invalidate();
		}
    }

	/**
	 * Opens a {@link NonInteractiveLogin} while checking the header credentials and
	 * establishing the session identity. An account requiring 2FA follows the normal
	 * credential failure path. The attempt closes before the downstream filters run.
	 *
	 * @param request request containing the configured API token header
	 * @param response current HTTP response
	 * @return true if the filter authenticated this request, false otherwise
	 */
	private static boolean logUserViaApiKey(HttpServletRequest request, HttpServletResponse response) {
		try {
			String springSecurityAllowedAuths = Constants.getString("springSecurityAllowedAuths");
			if (springSecurityAllowedAuths == null || springSecurityAllowedAuths.contains("api-token")==false) return false;

			String loginToken = request.getHeader(Constants.getString("logonTokenHeaderName"));
			if (Tools.isEmpty(loginToken)) return false;
			try (var loginAttempt = new NonInteractiveLogin(request)) {
				try{
					if (Base64.isBase64(loginToken)) {
						Base64 b64 = new Base64();
						loginToken = new String(b64.decode(loginToken.getBytes()));
					}
				} catch (Exception ex) {
					//asi nebolo zakodovane cez base64
				}

				int pos = loginToken.indexOf(":");
				if (pos==-1) pos = loginToken.indexOf("|");

				if (pos < 0) return false;

				String login = loginToken.substring(0, pos);
				String token = loginToken.substring(pos+1);

				Identity user = new Identity(UsersDB.getUser(login));

				//because SetCharacterEncoding filter was not called yet, we need to register data context to correctly call Adminlog (set URl, userId...)
				SetCharacterEncodingFilter.registerDataContext(request);

				Map<String, String> errors = new Hashtable<>();
				LogonTools.logon(login, token, user, errors, request, Prop.getInstance(request));

				Logger.debug(ApiTokenAuthFilter.class, "errors.ERROR_KEY="+errors.get("ERROR_KEY"));

				if (errors.get("ERROR_KEY")==null)
				{
					// Save our logged-in user in the session
					user.setValid(true);
					LogonTools.setUserToSession(request.getSession(), user);
					request.setAttribute("csrfDisabled", "1");

					//set domain by webpages group permissions
					AdminLogonController.determineRootWebPageDirectory(request.getSession(), user);

					return true;
				}
			}
		} catch (BadCredentialsException ex) {
			return false;
		} catch (Exception ex) {
			Logger.error(ApiTokenAuthFilter.class, ex);
		}
		return false;
	}
 }
