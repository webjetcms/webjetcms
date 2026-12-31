package sk.iway.iwcm.logon;

import java.util.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import sk.iway.Password;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.components.users.userdetail.UserDetailsService;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.stat.StatDB;
import sk.iway.iwcm.system.googleauth.GoogleAuthenticator;
import sk.iway.iwcm.system.ntlm.AuthenticationFilter;
import sk.iway.iwcm.system.spring.SpringUrlMapping;
import sk.iway.iwcm.system.spring.oauth2.OAuth2LoginHelper;
import sk.iway.iwcm.tags.support.ResponseUtils;
import sk.iway.iwcm.users.PasswordSecurity;
import sk.iway.iwcm.users.UserChangePasswordService;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.users.devices.AdminDeviceService;
import sk.iway.iwcm.system.stripes.CSRF;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * LogonController.java
 *
 * Class LogonController is used for
 *
 *
 * Title        webjet8
 * Company      Interway a.s. (www.interway.sk)
 * Copyright    Interway a.s. (c) 2001-2018
 * @author      $Author: mhruby $
 * @version     $Revision: 1.0 $
 * created      14.9.2018 10:55
 * modified     14.9.2018 10:55
 */

@Controller
@RequestMapping("/admin/")
public class AdminLogonController {

    private static final String LOGON_FORM = "/admin/skins/webjet8/logon-spring";
    private static final String CHANGE_PASSWORD_FORM = "/admin/skins/webjet8/logon-spring-change-password";
    private static final String TWOFA_PASSWORD_FORM = "/admin/skins/webjet8/logon-spring-2fa"; //NOSONAR
    private static final String LICENSE = "/wjerrorpages/setup/license";
    private static final String ADMIN_HOSTS_CONFIG = "multiDomainAdminHost";

    private final UserDetailsRepository userDetailsRepository;

    @Autowired
    public AdminLogonController(UserDetailsRepository userDetailsRepository) {
        this.userDetailsRepository = userDetailsRepository;
    }

    /**
     * This method is used from email link to change password
     * @param request
     * @param session
     * @return
     */
    @GetMapping("logon/changePassword")
    public String showChangePasswordForm(ModelMap model, HttpServletRequest request, HttpSession session) {
        UserForm userForm = UserChangePasswordService.getPreparedUserForm(request, model);

        if(userForm == null) {
            model.addAttribute("userForm", new UserForm());
            return LOGON_FORM;
        }

        model.addAttribute("userForm", userForm);
        return CHANGE_PASSWORD_FORM;
    }

    @PostMapping("logon/changePassword")
    public String edit(@ModelAttribute("userForm") UserForm userForm, ModelMap model, HttpServletRequest request, HttpServletResponse response, HttpSession session) {

        Identity user = null;
        String selectedLoginFromSelect = userForm.getSelectedLogin();
        String changePasswordAuth = userForm.getAuth();
        List<String> errors = new ArrayList<>();

        // This is special
        //  -> can contain only 1 login value when reseting password via login
        //  -> when reseting password via email, it can contain multiple login's separeted by UserChangePasswordService.LOGINS_SEPARATOR
        String login = userForm.getLogin();

        if (Tools.isNotEmpty(changePasswordAuth)) {
            // Verify selected login and in one shoot it will verify changePasswordAuth
            if(UserChangePasswordService.verifyLoginValue(login, selectedLoginFromSelect, changePasswordAuth, request) == true)
                user = new Identity( UsersDB.getUser(selectedLoginFromSelect) );
        } else {
            user = (Identity)session.getAttribute(Constants.USER_KEY+"_changepassword");
        }

        if (user == null) {
            // zaskodnik tu nema co robit
            return LOGON_FORM;
        }
        Prop prop = Prop.getInstance(request.getServletContext(), request);

        model.addAttribute("userForm", userForm);

        // je tam daco a je to rovnake?
        if(Tools.isEmpty(userForm.getNewPassword()) || Tools.isEmpty(userForm.getRetypeNewPassword()) || !(userForm.getNewPassword().equals(userForm.getRetypeNewPassword()))) {
            errors.add(prop.getText("logon.change_password.password_not_match"));
            model.addAttribute("errorsList", errors);
            return CHANGE_PASSWORD_FORM;
        }

        String currentPassword = userDetailsRepository.getPasswordByUserId((long)user.getUserId());
        if (Constants.getBoolean("passwordUseHash") && currentPassword.equals(PasswordSecurity.calculateHash(userForm.getNewPassword(), userDetailsRepository.getPasswordSaltByUserId((long)user.getUserId()))) || currentPassword.equals(userForm.getNewPassword())) {
            // povodne heslo je rovnake ako nove heslo
            errors.add(prop.getText("logon.change_password.old_password_match_new"));
            model.addAttribute("errorsList", errors);
            return CHANGE_PASSWORD_FORM;
        } else if (Password.checkPassword(true, userForm.getNewPassword(), true, user.getUserId(), session, errors)){
            user.setPassword(userForm.getNewPassword());
            UserDetailsService.savePassword(userForm.getNewPassword(), user.getUserId());

            Adminlog.add(Adminlog.TYPE_USER_CHANGE_PASSWORD, user.getUserId(), "UsrLogonAction - user (" + user.getLogin() + ") successfully changed password", -1, -1);

            // Only a forced password change continues the pending login.
            if(Tools.isEmpty(changePasswordAuth) == true) {
                session.removeAttribute(Constants.USER_KEY+"_changepassword");
                if (LogonTools.requireTwoFactor(user, request, userDetailsRepository)) return TWOFA_PASSWORD_FORM;
                LogonTools.setUserToSession(session, user);
                if (AdminDeviceService.requireVerification(request)) return "redirect:" + AdminDeviceService.VERIFICATION_URL;
            }

            initializeAdminContext(user, request, response);

            if (Tools.isNotEmpty(changePasswordAuth)) {
                // Delete admin log - so change password action will no longer be available
                UserChangePasswordService.deleteChangePasswordAdminlogBean(login, changePasswordAuth);

                // Redirect to login page where they can test new password
                // - with changePasswordActionSuccess parameter
                return "redirect:/admin/logon/?act=changePasswordActionSuccess";
            } else {
                LogonTools.afterSuccessLogon(request, response);
                return "redirect:" + AdminDeviceService.getAfterLoginRedirect(request);
            }
        } else {
            if (errors.size()>0) model.addAttribute("errorsList", errors);
            return CHANGE_PASSWORD_FORM;
        }
    }

    /** Displays the pending browser verification without authenticating the session. */
    @GetMapping("logon/device/")
    public String showDeviceVerification(ModelMap model, HttpServletRequest request) {
        AdminDeviceService service = Tools.getSpringBean("adminDeviceService", AdminDeviceService.class);
        AdminDeviceService.PendingLogin pending = service.getPendingLogin(request);
        if (pending == null) return "redirect:/admin/logon/";
        String email = pending.user().getEmail();
        model.addAttribute("deviceEmail", Tools.isEmpty(email) ? "—" : email.replaceFirst("(^.)[^@]*", "$1***"));
        Object message = request.getSession().getAttribute(AdminDeviceService.VERIFICATION_MESSAGE);
        if (message instanceof String key) model.addAttribute("deviceMessage", Prop.getInstance(request).getText(key));
        return "/admin/skins/webjet8/logon-spring-device";
    }

    /** Completes or cancels an email challenge using the existing login and CSRF helpers. */
    @PostMapping("logon/device/")
    public String verifyDevice(@RequestParam(defaultValue = "verify") String action,
            @RequestParam(required = false) String code, ModelMap model,
            HttpServletRequest request, HttpServletResponse response) {
        if (!CSRF.verifyTokenAjax(request)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        AdminDeviceService service = Tools.getSpringBean("adminDeviceService", AdminDeviceService.class);
        if (service.getPendingLogin(request) == null) return "redirect:/admin/logon/";
        if ("cancel".equals(action)) {
            request.getSession().invalidate();
            return "redirect:/admin/logon/";
        }
        if ("resend".equals(action)) service.requestUnblockCode(request);
        else if ("verify".equals(action)) {
            try {
                if (service.verifyUnblockCode(request, code)) {
                    Identity user = UsersDB.getCurrentUser(request);
                    determineLanguage(request.getSession(), request, response);
                    determineDefaultWebPagesDirectory(user, request.getSession());
                    checkForNewHelp(request.getSession(), user);
                    StatDB.addAdmin(request);
                    LogonTools.afterSuccessLogon(request, response);
                    return "redirect:" + AdminDeviceService.getAfterLoginRedirect(request);
                }
                model.addAttribute("deviceError", Prop.getInstance(request).getText("admin.dashboard.newDevice.codeInvalid.js"));
            } catch (IllegalStateException exception) {
                Logger.error(AdminLogonController.class, "Device verification is unavailable", exception);
                model.addAttribute("deviceError", Prop.getInstance(request).getText("admin.logon.device.unavailable"));
            }
        } else throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return showDeviceVerification(model, request);
    }

    @GetMapping("logon.struts")
    @PostMapping("logon.struts")
    //presmerovanie stareho Struts volania /admin/logon.do na novy form
    public String logonDoRedirect() {
        return "redirect:/admin/logon/";
    }

    @GetMapping("logon/")
    public String showForm(UserForm userForm, ModelMap model, HttpServletRequest request, HttpSession session)
    {
        return prepareLogonForm(userForm, model, request, session, null);
    }

    @PostMapping(value = "logon/", params = "loginName")
    public String requestPasswordReset(@RequestParam("loginName") String loginName, UserForm userForm, ModelMap model,
            HttpServletRequest request, HttpSession session) {
        return prepareLogonForm(userForm, model, request, session, loginName);
    }

    private String prepareLogonForm(UserForm userForm, ModelMap model, HttpServletRequest request, HttpSession session,
            String passwordResetLogin)
    {
        String adminHosts = Constants.getString(ADMIN_HOSTS_CONFIG);
        if (!isAdminHostAllowed(request, adminHosts)) {
            if (Constants.getBoolean("adminLogonShowSimpleErrorMessage")) return "/404.jsp";

            String[] hosts = Tools.getTokens(adminHosts, ",");
            return "redirect:" + request.getScheme() + "://" + hosts[0] + "/admin/";
        }

        if (session.getAttribute(AdminDeviceService.PENDING_LOGIN) != null) return "redirect:" + AdminDeviceService.VERIFICATION_URL;
        if (session.getAttribute(LogonTools.PENDING_TWO_FACTOR_USER) != null) return TWOFA_PASSWORD_FORM;
        Identity user = UsersDB.getCurrentUser(session);
        if (user != null && user.isAdmin())
        {
            //user je uz prihlaseny, preforwardnime ho na /admin/
            return "redirect:/admin/v9/";
        }

        //--------------Prihlasenie prebieha cez NTLM, nema sa co prihlasovat cez formularik-----------
        if (AuthenticationFilter.weTrustIIS())
        {
            return "redirect:"+ AuthenticationFilter.getForbiddenURL();
        }

        if  (request.getParameter("language")==null && request.getSession().getAttribute(Prop.SESSION_I18N_PROP_LNG)==null && Tools.isNotEmpty(Constants.getString("defaultLanguage")))
        {
            request.getSession().setAttribute(Prop.SESSION_I18N_PROP_LNG, Constants.getString("defaultLanguage"));
        }

        if (Tools.isNotEmpty(Constants.getString("defaultLanguage"))) userForm.setLanguage(Constants.getString("defaultLanguage"));

        String language = request.getParameter("language");
        if (Tools.isNotEmpty(language) && language.length()==2)
        {
            userForm.setLanguage(language);
        }

        LogonTools.saveAfterLogonRedirect(request);

        // Spracuj OAuth2 chyby zo session
        String oauth2LogonError = (String)session.getAttribute("oauth2_logon_error");
        if (oauth2LogonError != null) {
            Prop prop = Prop.getInstance(request);
            String errorMessage = switch (oauth2LogonError) {
                case "accessDenied" -> prop.getText("logon.err.noadmin");
                case "oauth2_email_not_found" -> prop.getText("logon.err.oauth2_email_not_found");
                case "oauth2_user_create_failed" -> prop.getText("logon.err.oauth2_user_create_failed");
                case "oauth2_exception" -> prop.getText("logon.err.oauth2_exception");
                case "oauth2_email_not_verified" -> prop.getText("logon.err.oauth2_email_not_verified");
                case "oauth2_login_not_allowed" -> prop.getText("logon.err.oauth2_login_not_allowed");
                default -> prop.getText("logon.err.oauth2_unknown");
            };
            model.addAttribute("errors", errorMessage);
            session.removeAttribute("oauth2_logon_error");
        }

        if (Tools.isNotEmpty(passwordResetLogin)) {
            request.setAttribute(UsersDB.IS_ADMIN_SECTION_KEY, true);
            UserChangePasswordService.sendPassword(request, passwordResetLogin);
            if (request.getAttribute("error.logon.user.blocked") == null) {
                model.addAttribute("passwordResetRequested", true);
            }
        }

        String autoRedirect = addOAuth2UrlsToModel(request, model);
        if (Tools.isNotEmpty(autoRedirect)) {
            model.addAttribute("autoRedirect", autoRedirect);
            if (Tools.isEmpty(oauth2LogonError)) {
                if (request.getParameter("logoff") == null) {
                    // Automatic redirect to first OAuth2 provider instead of showing logon form
                    return "redirect:" + autoRedirect;
                }
            }
        }

        addPasskeyToModel(request, model);

        return LOGON_FORM;
    }

    private String addOAuth2UrlsToModel(HttpServletRequest request, ModelMap model) {
        String autoRedirectUrl = null;

        Map<String, String> logonUrls = OAuth2LoginHelper.getLogonUrls(true, request);
        if (logonUrls != null && logonUrls.size() > 0) {
            HttpSession session = request.getSession();
            // Nastav explicitný atribút pre OAuth2 admin login
            OAuth2LoginHelper.setAdminLogin(request);

            // Ak adminAfterLogonRedirect neexistuje, nastav defaultnú hodnotu
            if (session.getAttribute("adminAfterLogonRedirect") == null) {
                session.setAttribute("adminAfterLogonRedirect", "/admin/");
            }

            model.addAttribute("logonUrls", logonUrls);
            String oauth2AdminLogonAutoRedirect = Constants.getString("oauth2_adminLogonAutoRedirect");
            if (Tools.isNotEmpty(oauth2AdminLogonAutoRedirect)) {
                autoRedirectUrl = logonUrls.get(oauth2AdminLogonAutoRedirect); // redirect to specified provider if auto redirect is enabled
            }
        }
        return autoRedirectUrl;
    }

    /**
     * Add PassKey/WebAuthn support to the model for the logon form.
     * @param request
     * @param model
     */
    private void addPasskeyToModel(HttpServletRequest request, ModelMap model) {
        // PassKey support
        if (Constants.getBoolean("password_passKeyEnabled") && Tools.isSecure(request)) {
            //test if current domain against allowed origins for PassKey and set attribute for JSP to conditionally load PassKey JS
            String[] allowedOrigins = Constants.getArray("password_passKeyAllowedOrigins");
            if (allowedOrigins.length == 0 || Tools.containsOneItem(allowedOrigins, Tools.getScheme(request) + "://" + Tools.getServerName(request))) {
                request.setAttribute("isPassKeyEnabled", true);
            } else {
                Logger.warn(AdminLogonController.class, "Current origin " + Tools.getScheme(request) + "://" + Tools.getServerName(request) + " is not in allowed origins for PassKey. PassKey login will be disabled.");
            }
        }
    }

    @PostMapping("logon/")
    public String submit(@ModelAttribute("userForm") UserForm userForm, BindingResult result, ModelMap model, HttpServletRequest request, HttpServletResponse response) {
        requireAdminHost(request);
        if (InitServlet.verify(request) == false)
            return SpringUrlMapping.redirect(LICENSE);

        // Both password login and Spring OAuth2 have already rotated the session before a challenge.
        if (request.getSession().getAttribute(LogonTools.PENDING_TWO_FACTOR_USER) == null)
            LogonTools.invalidateSessionOnFirstPost(request);
        HttpSession session = request.getSession();

        //fix: after passwordExpiryDay notifycation it was possible to go to logon and skip verification
        session.removeAttribute(Constants.USER_KEY+"_changepassword");

        Prop prop = Prop.getInstance(request.getServletContext(), request);

        String twoFaRedirect = verify2FaKey(request, response);
        if (Tools.isNotEmpty(twoFaRedirect)) return twoFaRedirect;

        if (Tools.isEmpty(userForm.getUsername()) || Tools.isEmpty(userForm.getPassword())) {
            Logger.error(this,"nebol zadany login nebo heslo");
            model.addAttribute("errors", prop.getText("logon.err.wrongPass"));
            return LOGON_FORM;
        }

        Identity user = new Identity();
        Map<String, String> errors = new Hashtable<>();
        LogonTools.logon(userForm.getUsername(), userForm.getPassword(), user, errors, request, prop);

        if (errors.get("ERROR_KEY")!=null) {
            Logger.error(this,"su nejake chyby v logovacom formulari");
            model.addAttribute("errors", errors.get("ERROR_KEY"));
            addOAuth2UrlsToModel(request, model);
            addPasskeyToModel(request, model);
            return LOGON_FORM;
        }

        user.setLoginName(userForm.getUsername());
        user.setValid(true);

        if (!(Password.checkPassword(true, userForm.getPassword(), user.isAdmin(), user.getUserId(), session, null))) {
            // ma slabe heslo
            LogonTools.clearUserFromSession(session);
            session.setAttribute(Constants.USER_KEY+"_changepassword", user);
            userForm.setPassword(userForm.getPassword().replace(".", "*")); // bezpecny placeholder
            model.addAttribute("userForm", userForm);
            model.addAttribute("isAdmin", user.isAdmin());
            return CHANGE_PASSWORD_FORM;
        }

        if (LogonTools.requireTwoFactor(user, request, userDetailsRepository)) return TWOFA_PASSWORD_FORM;
        LogonTools.setUserToSession(session, user);
        if (AdminDeviceService.requireVerification(request)) return "redirect:" + AdminDeviceService.VERIFICATION_URL;

        initializeAdminContext(user, request, response);
        StatDB.addAdmin(request);

        LogonTools.afterSuccessLogon(request, response);
        return "redirect:" + AdminDeviceService.getAfterLoginRedirect(request);
    }


    /**
     * Set admin session for oauth2 return after successful authentication
     * @param request
     * @return
     */
    @GetMapping("logon/setadmin/")
    @ResponseBody
    public String setAdmin(HttpServletRequest request) {
        requireAdminHost(request);
        OAuth2LoginHelper.setAdminLogin(request);
        return "OK";
    }

    private static void requireAdminHost(HttpServletRequest request) {
        if (!isAdminHostAllowed(request, Constants.getString(ADMIN_HOSTS_CONFIG))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private static boolean isAdminHostAllowed(HttpServletRequest request, String adminHosts) {
        if (Tools.isEmpty(adminHosts)) return true;

        String requestHost = request.getServerName();
        if ("localhost".equals(requestHost) || "iwcm.interway.sk".equals(requestHost)) return true;

        return ("," + adminHosts + ",").contains("," + Tools.getServerName(request) + ",");
    }

    private void initializeAdminContext(Identity user, HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession();
        determineLanguage(session, request, response);
        determineDefaultWebPagesDirectory(user, session);
        checkForNewHelp(session, user);
        determineRootWebPageDirectory(session, user);
    }

    private void determineLanguage(HttpSession session, HttpServletRequest request, HttpServletResponse response) {
        String lng = ResponseUtils.filter(request.getParameter("language"));
        if (Tools.isEmpty(lng)) lng = ResponseUtils.filter((String) session.getAttribute(Prop.SESSION_I18N_PROP_LNG));
        if (Tools.isEmpty(lng)) lng = Constants.getString("defaultLanguage");
        PageLng.setUserLng(request, response, lng);
        session.setAttribute(Prop.SESSION_I18N_PROP_LNG, lng);
    }

    private void determineDefaultWebPagesDirectory(Identity user, HttpSession session) {
        //nastav predvoleny adresar Na Schalenie
        DocDB docDB = DocDB.getInstance();
        List<DocDetails> docsToApprove = docDB.getDocsForApprove(user.getUserId());
        if (docsToApprove!=null && docsToApprove.size()>0)
            session.setAttribute(Constants.SESSION_GROUP_ID, Integer.toString(Constants.getInt("systemPagesDocsToApprove")));
    }


    public static void determineRootWebPageDirectory(HttpSession session, Identity user) {
        if (Tools.isNotEmpty(user.getEditableGroups())) {
            //prestav v session default host na prvy z editable groups
            int groupId = getUserFirstEditableGroup(user);
            if (groupId > 0)
                setSessionGroup(groupId, session);
        } else if (Constants.getBoolean("enableStaticFilesExternalDir")) {
            int groupId = Constants.getInt("rootGroupId");
            setSessionGroup(groupId, session);
        }
    }

    private void checkForNewHelp(HttpSession session, Identity user) {
        //ziskaj datum posledneho prihlasenia a datum najnovsej novinky
        /*try
        {
            IwcmFile[] newHelpFiles = (new IwcmFile(Tools.getRealPath("/admin/help/sk/new"))).listFiles();
            Arrays.sort(newHelpFiles,
                    new Comparator<IwcmFile>()
                    {
                        @Override
                        public int compare(IwcmFile f1, IwcmFile f2)
                        {
                            if (f1.isDirectory())
                            {
                                //return(-1);
                            }
                            if (f2.isDirectory())
                            {
                                //return(1);
                            }

                            int lm1 = 0;
                            int lm2 = 0;

                            try
                            {
                                if (f1.isFile()) lm1 = Tools.getIntValue(f1.getName().substring(0, f1.getName().indexOf('.')), -1);
                                if (f2.isFile()) lm2 = Tools.getIntValue(f2.getName().substring(0, f2.getName().indexOf('.')), -1);
                            }
                            catch (Exception e)
                            {
                                //ignoruj
                            }

                            //Logger.println(this,"compare: " + lm1 + " " + f1.getName() + " vs " + lm2 + " " + f2.getName());

                            if (lm1 == lm2) return(0);
                            else if (lm1 > lm2) return(-1);
                            else return(1);
                        }
                    });

            //najnovsi je na pozicii 0
            IwcmFile newestHelpFile = newHelpFiles[0];
            //Logger.println(this,"NEWEST: " + newestHelpFile.getName());

            //skontroluj, ci uz videl tento subor
            long lastSeenDate = Adminlog.getLastDate(Adminlog.TYPE_HELP_LAST_SEEN, user.getUserId());

            if (lastSeenDate < newestHelpFile.lastModified())
            {
                //este nevidel, treba mu zobrazit
                session.setAttribute("show_help_file_after_logon", newestHelpFile.getName());
                Adminlog.add(Adminlog.TYPE_HELP_LAST_SEEN, user.getUserId(), "helpfile: " + newestHelpFile.getName(), -1, -1);
            }
        }
        catch (Exception e)
        {
            Logger.error(AdminLogonController.class, e);
        }*/
    }

    /**
     * Nastavi session ID adresara web stranok a preview domenu
     * @param groupId
     * @param session
     */
    private static void setSessionGroup(int groupId, HttpSession session)
    {
        GroupsDB groupsDB = GroupsDB.getInstance();
        GroupDetails root = groupsDB.getGroup(groupId);
        if (InitServlet.isTypeCloud()) {
            //for multiweb verify domain match
            GroupDetails domainGroup = groupsDB.getGroup(CloudToolsForCore.getDomainId());
            if (domainGroup == null) {
                Logger.error(AdminLogonController.class, "Domain group not found for domain id: " + CloudToolsForCore.getDomainId());
                return;
            }
            if (root == null || root.getDomainName().equals(domainGroup.getDomainName()) == false) {
                root = domainGroup;
                groupId = domainGroup.getGroupId();
            }
        }

        session.setAttribute(Constants.SESSION_GROUP_ID, String.valueOf(groupId));

        if (root != null && Tools.isNotEmpty(root.getDomainName()))
        {
            session.setAttribute("preview.editorDomainName", root.getDomainName());

            RequestBean rb = SetCharacterEncodingFilter.getCurrentRequestBean();
            if (rb != null) {
                rb.setDomain(root.getDomainName());
            }
        }
    }

    /**
     * Verifies a pending second factor before completing device recognition and redirecting.
     *
     * @param request authentication request containing the submitted code
     * @param response response receiving the recognized-browser cookie
     * @return challenge form, successful redirect, or null when no challenge is pending
     */
    private String verify2FaKey(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession();
        //ocakava sa token
        String generatedToken = (String)session.getAttribute("token");
        if (generatedToken == null)
		{
            //return null to continue with normal logon process (token is not present)
            return null;
        }

        Prop prop = Prop.getInstance(request.getServletContext(), request);

        //nemoze zadavat 2FA kod lebo sa zle predtym prihlasil - pouzivame rovnaku ochranu ako pri prihlasovani
        if(LogonTools.isLoginBlocked(request))
        {
            Logger.debug(AdminLogonController.class, "2FA attempt TIME BLOCKED");
            request.setAttribute("errors", prop.getText("logon.error.blocked"));
            return TWOFA_PASSWORD_FORM;
        }

        int insertedCode = Tools.getIntValue(request.getParameter("token"), -1);

        GoogleAuthenticator gAuth = new GoogleAuthenticator();

        int generatedCode = gAuth.getTotpPassword(generatedToken);

        if (insertedCode != -1 && insertedCode == generatedCode)
        {
            Identity user = (Identity)session.getAttribute(LogonTools.PENDING_TWO_FACTOR_USER);
            boolean enrolling = session.getAttribute("QRURL") != null;
            Boolean oauth2AdminLogin = (Boolean)session.getAttribute(OAuth2LoginHelper.TWO_FACTOR_ADMIN_SECTION);

            LogonTools.clearTwoFactorChallenge(session);
            session.removeAttribute(OAuth2LoginHelper.TWO_FACTOR_ADMIN_SECTION);
            if (user == null) return "redirect:/admin/logon/";


            SimpleQuery query = new SimpleQuery();
            String currentKey = query.forString("SELECT mobile_device FROM users WHERE user_id = ?", user.getUserId());

            if (!generatedToken.equals(currentKey)) {
                if (!enrolling || (Tools.isNotEmpty(currentKey) && currentKey.length() >= 5)) return "redirect:/admin/logon/";
                // Another login may have finished enrollment since the QR code was displayed.
                int updated = query.executeWithUpdateCount("UPDATE users SET mobile_device = ? WHERE user_id = ? AND (mobile_device IS NULL OR mobile_device = ?)",
                    generatedToken, user.getUserId(), currentKey);
                if (updated != 1) return "redirect:/admin/logon/";
                user.setMobileDevice(generatedToken);
            }

            if (Boolean.TRUE.equals(oauth2AdminLogin)) LogonTools.logonUserWithAllChecks(user, request);
            else LogonTools.setUserToSession(session, user);

            request.setAttribute(AdminDeviceService.SECOND_FACTOR_VERIFIED, Boolean.TRUE);

            if (AdminDeviceService.requireVerification(request)) return "redirect:" + AdminDeviceService.VERIFICATION_URL;

            if (oauth2AdminLogin == null) initializeAdminContext(user, request, response);
            String publicTarget = Boolean.FALSE.equals(oauth2AdminLogin) ? (String)session.getAttribute("afterLogonRedirect") : null;
            LogonTools.afterSuccessLogon(request, response);

            if (oauth2AdminLogin != null) {
                Adminlog.add(Adminlog.TYPE_USER_LOGON, user.getUserId(), "OAuth2 - user successfully logged in: " + user.getLogin(), -1, -1);
                if (Boolean.FALSE.equals(oauth2AdminLogin)) return "redirect:" + OAuth2LoginHelper.getUserAfterLoginRedirect(request, user, publicTarget);
            }
            return "redirect:" + AdminDeviceService.getAfterLoginRedirect(request);
        }

        //kod je nespravny, zaloguj neuspesny pokus
        LogonTools.setLoginBlocked(request);
        //znova vrat logon
        request.setAttribute("errors", prop.getText("admin.logon.2fa.wrongCode"));
        //wrongCode
        return TWOFA_PASSWORD_FORM;
    }

    public static int getUserFirstEditableGroup(Identity user)
	{
		int[] editableGroups = Tools.getTokensInt(user.getEditableGroups(), ",");
		if (editableGroups!=null && editableGroups.length>0)
		{
			for (int groupId : editableGroups)
			{
				if (groupId > 0)
				{
					return groupId;
				}
			}
		}
		return -1;
	}

}
