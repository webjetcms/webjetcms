package sk.iway.iwcm.stripes;

import java.io.File;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.regex.Matcher;

import jakarta.servlet.http.HttpServletRequest;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.FileBean;
import net.sourceforge.stripes.action.ForwardResolution;
import net.sourceforge.stripes.action.Resolution;
import net.sourceforge.stripes.action.SimpleMessage;
import net.sourceforge.stripes.action.StrictBinding;
import net.sourceforge.stripes.util.bean.BeanUtil;
import net.sourceforge.stripes.validation.SimpleError;
import net.sourceforge.stripes.validation.ValidationErrors;
import net.sourceforge.stripes.validation.ValidationMethod;
import sk.iway.Html2Text;
import sk.iway.Password;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.PageParams;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.GalleryDBTools;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.common.UserTools;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.ShowDoc;
import sk.iway.iwcm.gallery.GalleryDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.system.captcha.Captcha;
import sk.iway.iwcm.system.stripes.WebJETActionBean;
import sk.iway.iwcm.tags.support.ResponseUtils;
import sk.iway.iwcm.users.AuthorizeAction;
import sk.iway.iwcm.users.PasswordSecurity;
import sk.iway.iwcm.users.PasswordsHistoryDB;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;

/**
 *  RegUserAction.java
 *
 *@Title        webjet4
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2007
 *@author       $Author: jraska $
 *@version      $Revision: 1.8 $
 *@created      Date: 16.10.2007 16:28:45
 *@modified     $Date: 2010/02/05 14:40:41 $
 */
@StrictBinding(defaultPolicy = StrictBinding.Policy.DENY, allow = {
	"usr.login", "usr.password", "usr.oldPassword", "usr.title", "usr.firstName", "usr.lastName",
	"usr.company", "usr.email", "usr.emailAddress", "usr.dateOfBirth", "usr.sexMale", "userImage", "usr.signature",
	"usr.adress", "usr.city", "usr.zip", "usr.PSC", "usr.country", "usr.phone",
	"usr.deliveryFirstName", "usr.deliveryLastName", "usr.deliveryCompany", "usr.deliveryAdress",
	"usr.deliveryCity", "usr.deliveryPsc", "usr.deliveryCountry", "usr.deliveryPhone",
	"usr.fieldA", "usr.fieldB", "usr.fieldC", "usr.fieldD", "usr.fieldE"
})
public class RegUserAction extends WebJETActionBean
{
	public static final String REQUIRE_AUTHORIZATION_AFTER_VERIFICATION = "requireAuthorizationAfterVerification";
	private static final String APPROVAL_EMAIL_PREFIX = REQUIRE_AUTHORIZATION_AFTER_VERIFICATION + "-";
	private static final String ALLOW_SAVE_OTHER_USER = "RegUserAction.ALLOW_SAVE_OTHER_USER";
	private static final String PROFILE_PHOTO_PREFIX = "profile-";
	enum Verification {
		NONE(null),
		EMAIL_ONLY("components.user.requireEmailVerification.body"),
		EMAIL_THEN_ADMIN("components.user.requireEmailVerification.bodyBeforeApproval"),
		// Public mail helpers replace existing placeholders without appending a link.
		TEMPLATE_ONLY(null);

		private final String bodyKey;

		Verification(String bodyKey) {
			this.bodyKey = bodyKey;
		}
	}

	UserDetails usr = null;
	FileBean userImage = null;
	private boolean invalidTarget;
	private boolean editingOtherUser;
	private String storedApprovalEmailField;

	/**
	 * Priprav udaje pouzivatela na zobrazenie vo formulari
	 */
	@Override
	public void setContext(ActionBeanContext context)
	{
		super.setContext(context);

		Identity loggedUser = getCurrentUser();
		invalidTarget = false;
		editingOtherUser = false;
		storedApprovalEmailField = null;
		if (loggedUser == null)
		{
			usr = new UserDetails();
			return;
		}

		// An application (e.g. LMS) can delegate edits of non-admin accounts through the session.
		int currentUserId = loggedUser.getUserId();
		int id = Tools.getIntValue(getRequest().getParameter("usr.userId"), -1);
		editingOtherUser = id > 0 && id != currentUserId && getSession().getAttribute(ALLOW_SAVE_OTHER_USER) != null;
		usr = UsersDB.getUser(editingOtherUser ? id : currentUserId);
		if (usr == null || (editingOtherUser && usr.isAdmin()))
		{
			// Keep the form renderable without turning a failed edit into a registration.
			invalidTarget = true;
			usr = new UserDetails();
			return;
		}
		if (editingOtherUser) getRequest().setAttribute(ALLOW_SAVE_OTHER_USER, "true");
		if (usr.getFieldE() != null && usr.getFieldE().startsWith(APPROVAL_EMAIL_PREFIX))
			storedApprovalEmailField = usr.getFieldE();

		//nastavime hodnotu hesla na nezmenenu
		if (Tools.isNotEmpty(usr.getPassword()))
		{
			usr.setPassword(UserTools.PASS_UNCHANGED);
		}
	}

	/**
	 * Uloz udaje pouzivatela do databazy
	 * @return
	 */
	public Resolution bSubmit()
	{
		//tato metoda berie hodnotu podla session, takze sa pouzije spravny jazyk
		Prop prop = Prop.getInstance(PageLng.getUserLng(getContext().getRequest()));

		Logger.debug(RegUserAction.class, "---> SAVE");
		PageParams pageParams = new PageParams(getRequest());
		if (usr != null && !invalidTarget)
		{
			boolean isNewUser = usr.getUserId() < 1;
			boolean requireApprove = false;
			boolean requireEmailVerification = pageParams.getBooleanValue("requireEmailVerification", false);

			//MBO: po potvrdeni mailu, treba aby ho autorizoval admin
			boolean requireAuthorizationAfterVerification = pageParams.getBooleanValue(REQUIRE_AUTHORIZATION_AFTER_VERIFICATION, false);
			String infoemail = pageParams.getValue("infoemail", "");
			if (isNewUser && requireAuthorizationAfterVerification)
			{
				// Use the historical default only if it belongs to an administrator of this site.
				if (Tools.isEmpty(infoemail) && findApproverId("web@interway.sk") > 0) infoemail = "web@interway.sk";
				if (!Tools.isEmail(infoemail))
				{
					Logger.error(RegUserAction.class, "Two-step registration requires a valid approval mailbox (infoemail).");
					getRequest().setAttribute("errorText", prop.getText("components.user.newuser.errorSavingUser"));
					return new ForwardResolution("/components/maybeError.jsp");
				}
			}

			// Only process groups configured by the page. A checkbox can change an editable group only.
			Set<Integer> fixedGroups = new LinkedHashSet<>(Arrays.asList(Tools.getTokensInteger(pageParams.getValue("groupIds", ""), ",+; ")));
			Set<Integer> formGroups = new LinkedHashSet<>(fixedGroups);
			formGroups.addAll(Arrays.asList(Tools.getTokensInteger(pageParams.getValue("groupIdsEditable", ""), ",+; ")));
			String[] selected = getRequest().getParameterValues("user_group_id");
			List<String> selectedGroups = selected == null ? List.of() : Arrays.asList(selected);
			UserGroupsDB userGroupsDB = UserGroupsDB.getInstance(true);
			for (int userGroupId : formGroups)
			{
				if (userGroupId < 1) continue;
				UserGroupDetails group = userGroupsDB.getUserGroup(userGroupId);
				if (group == null || !group.isAllowUserEdit()) continue;

				if (!fixedGroups.contains(userGroupId) && !selectedGroups.contains(Integer.toString(userGroupId)))
				{
					usr.removeFromGroup(userGroupId);
					continue;
				}

				usr.addToGroup(userGroupId);
				if (isNewUser && group.isRequireApprove()) requireApprove = true;
				if (isNewUser && group.isRequireEmailVerification()) requireEmailVerification = true;
			}

            //user "dedi" skupiny po userovi ktory ho vytvara
            if(getSession().getAttribute("RegUserAction.REMOVE_USER_GROUPS") != null)
            {
                String[] removeFromGroups = Tools.getTokens(getSession().getAttribute("RegUserAction.REMOVE_USER_GROUPS")+"", ",");
                for(String groupToRemove:removeFromGroups)
                {
                    usr.removeFromGroup(Tools.getIntValue(groupToRemove, -1));
                }
            }

            if(getSession().getAttribute("RegUserAction.ADD_USER_GROUPS") != null)
            {
                String[] addFromGroups = Tools.getTokens(getSession().getAttribute("RegUserAction.ADD_USER_GROUPS")+"", ",");
                for(String groupToAdd:addFromGroups)
                {
                    usr.addToGroup(Tools.getIntValue(groupToAdd, -1));
                }
            }

			// A confirmation link must never replace a required administrator approval.
			if (requireAuthorizationAfterVerification) requireEmailVerification = true;
			else if (requireApprove) requireEmailVerification = false;

			// Resolve the public URL before uploading a photo or saving an account that needs activation.
			String verificationBaseHref = null;
			if (isNewUser && requireEmailVerification)
			{
				verificationBaseHref = UserTools.getTrustedBaseHref(getRequest(), false);
				if (verificationBaseHref == null)
				{
					Logger.error(RegUserAction.class, "No trusted registration URL. Check httpServerName, root domains, license domains and passwordResetAllowedHosts.");
					getRequest().setAttribute("errorText", prop.getText("components.user.newuser.verificationUnavailable"));
					return new ForwardResolution("/components/maybeError.jsp");
				}
			}

			if ("true".equals(getSession().getAttribute("RegUserAction.ALLWAYS_AUTHORIZE")))
			{
				//toto tu je, ked sa cez web mozu spravovat pouzivatelia, vtedy po vytvoreni nechcem ani poslat email
				requireApprove = false;
				//getSession().removeAttribute("RegUserAction.ALLWAYS_AUTHORIZE");
			}

			if (isNewUser) usr.setAuthorized(!requireApprove && !requireEmailVerification);

			String previousPhoto = usr.getPhoto();
			if (!uploadFileProcedure(prop))
			{
				getRequest().setAttribute("errorText", prop.getText("multiple_files_upload.upload_error"));
				return new ForwardResolution("/components/maybeError.jsp");
			}

			if (usr.getUserId()<1) Adminlog.add(Adminlog.TYPE_USER_INSERT, "New user :"+ "id= " + usr.getUserId() + "login= " + usr.getLogin()+	"name= " + usr.getFirstName() +" "+usr.getLastName(), usr.getUserId(), -1);
			else  Adminlog.add(Adminlog.TYPE_USER_SAVE, "Update user :"+ "id= " + usr.getUserId() + "login= " + usr.getLogin()+	"name= " + usr.getFirstName() +" "+usr.getLastName(), usr.getUserId(), -1);

			if (isNewUser && requireAuthorizationAfterVerification)
			{
				usr.setFieldE(APPROVAL_EMAIL_PREFIX + infoemail);
			}
			else if (storedApprovalEmailField != null) usr.setFieldE(storedApprovalEmailField);
			else if (usr.getFieldE() != null && usr.getFieldE().startsWith(APPROVAL_EMAIL_PREFIX)) usr.setFieldE("");
			boolean saveOK = UsersDB.saveUser(usr);
			deleteUnusedUserPhoto(previousPhoto, saveOK);

			String originalPassword = "";
			if (isNewUser) {
				originalPassword = usr.getPassword();
			}

			String messageKey = null;

			if (saveOK)
			{
				//ak mam defaultneho pouzivatela, zakazem podla neho pristupy na moduly
				if(isNewUser)
				{
					int defaultUserId = Constants.getInt("regUserDefaultUserId");
					if(defaultUserId > 0)
					{
						UserDetails defaultUser = UsersDB.getUser(defaultUserId);
						if(defaultUser != null && defaultUser.getUserId() > 0) copyUserDisabledItems(defaultUser.getUserId(), usr.getUserId());
					}
				}

				//treba poslat notifikaciu / schvalenie?
				//aby sa v info maili neposlala info o schvaleni
				if (isNewUser && requireEmailVerification) usr.setAuthorized(true);
				if (isNewUser && Tools.isEmail(infoemail) && !requireAuthorizationAfterVerification) sendEmailToAdmin(usr, infoemail, findApproverId(infoemail), getRequest());
				if (isNewUser && requireEmailVerification) usr.setAuthorized(false);

				//updatni usera v session
				updateLoggedUser();

				boolean doNotLoginUser = pageParams.getBooleanValue("doNotLoginUser", false);
				if (pageParams.hasParameter("loginNewUser")) doNotLoginUser = !pageParams.getBooleanValue("loginNewUser", true);
				//existing users are allready logged
				if (isNewUser == false) doNotLoginUser = true;
				boolean sendUserWelcomeEmail = false;
				if (usr.isAuthorized())
				{
					if (isNewUser) {
						if (doNotLoginUser==false)
						{
							Identity user = (Identity)getSession().getAttribute(Constants.USER_KEY);
							if (user == null) LogonTools.logonUser(getRequest(), usr.getLogin(), originalPassword);
						}
						sendUserWelcomeEmail = true;

						if (doNotLoginUser==false)
						{
							messageKey = "components.user.newuser.saveSuccess_logged";
						}
						else
						{
							messageKey = "components.user.newuser.saveSuccess_notlogged";
						}
					} else {
						messageKey = "components.forum.bb.profile.save_success";
					}
				}
				else
				{
					//ak treba posli mu mail o registracii a ze to bude schvalene niekedy
					int notAuthorizedEmailDocId = pageParams.getIntValue("notAuthorizedEmailDocId", -1);
					if (isNewUser)
					{
						Verification verification = Verification.NONE;
						if (requireEmailVerification) verification = requireAuthorizationAfterVerification ? Verification.EMAIL_THEN_ADMIN : Verification.EMAIL_ONLY;
						boolean sent = false;
						if (notAuthorizedEmailDocId>0)
						{
							sent = sendNotAuthorizedInfoEmail(usr.getUserId(), originalPassword, notAuthorizedEmailDocId, getRequest(), verification, verificationBaseHref);
						}
						else if (requireEmailVerification)
						{
							DocDetails authDoc = new DocDetails();

							authDoc.setAuthorId(usr.getUserId());
							authDoc.setAuthorEmail(usr.getEmail());
							authDoc.setAuthorName(usr.getFirstName()+" "+usr.getLastName());

							authDoc.setTitle(prop.getText("components.user.requireEmailVerification.subject", verificationBaseHref));
							String url = verificationUrl(getRequest(), pageParams, verificationBaseHref);
							authDoc.setData(prop.getText(verification.bodyKey, verificationBaseHref, url));

							sent = sendNotAuthorizedInfoEmail(usr.getUserId(), originalPassword, authDoc, getRequest(), verification, verificationBaseHref);
						}

						if (requireEmailVerification)
							messageKey = sent ? "components.user.newuser.user_auth_email_sent" : "components.user.newuser.user_auth_email_NOTsent";
						else
							messageKey = "components.user.newuser.auth_email_sent";
					} else {
						messageKey = "groupedit.require_approve";
					}
				}

				if (messageKey != null)
				{
					getContext().getMessages().add(new SimpleMessage(prop.getText(messageKey)));
					getRequest().setAttribute("regUserMessageKey", messageKey);
				}
				getRequest().setAttribute("RegUserActionsaveOK", "true");


				//zapis redirect pre ajax
				int successDocId = pageParams.getIntValue("successDocId", -1);
				if (successDocId > 0)
				{
					String ajaxRedirectCode = "\nwindow.location.href='"+DocDB.getInstance().getDocLink(successDocId, getRequest())+"';\n";
					getRequest().setAttribute("ajaxRedirectCode", ajaxRedirectCode);
				}

				// after save interceptor
				String interceptorClassName = Tools.getStringValue(Constants.getString("stripesUserAfterSaveClass"),"");
				if (Tools.isEmpty(interceptorClassName))
				{
					//ak nebol zadany nazov triedy, kukni do PP
					interceptorClassName = pageParams.getValue("afterSaveInterceptor", "");
				}

				if (Tools.isNotEmpty(interceptorClassName))
				{
					try
					{
						@SuppressWarnings("unchecked")
						Class<? extends AfterRegUserSaveInterceptor> interceptorClass = (Class<? extends AfterRegUserSaveInterceptor>) Class.forName(interceptorClassName);
						AfterRegUserSaveInterceptor interceptor = interceptorClass.getDeclaredConstructor().newInstance();
						if (interceptor.intercept(usr, getRequest()))
						{
							//nastala zmena usera, uloz ho a updatni v session
							UsersDB.saveUser(usr);
							updateLoggedUser();
						}
						if (interceptor.shouldSendUserWelcomeEmail()!=null) sendUserWelcomeEmail = interceptor.shouldSendUserWelcomeEmail().booleanValue();
					}
					catch (Exception e)
					{
						sk.iway.iwcm.Logger.error(e);
					}
				}

				if (isNewUser && sendUserWelcomeEmail) {
					//posli email
					AuthorizeAction.sendInfoEmail(usr.getUserId(), originalPassword, null, getRequest());
				}
			}
			else
			{
				getRequest().setAttribute("errorText", prop.getText("components.user.newuser.errorSavingUser"));
			}
		}
		Logger.debug(RegUserAction.class, "---> SAVE - OK");
		return (new ForwardResolution("/components/maybeError.jsp"));
	}

	private static String verificationUrl(HttpServletRequest request, PageParams params, String baseHref)
	{
		int docId = Tools.getDocId(request);
		if (docId < 1) docId = params.getIntValue("originalDocId", -1);
		String path = docId > 0 ? DocDB.getURLFromDocId(docId, request)
				: params.getValue("emailVerificationAuthorizationLink", "/components/user/authorize.jsp");
		if (!path.startsWith("/")) path = "/" + path;
		return Tools.addParametersToUrlNoAmp(baseHref + path, "userId=!LOGGED_USER_ID!&hash=!AUTHORIZE_HASH!");
	}

	public static String confirmRegistrationEmail(int userId, String hash, HttpServletRequest request)
	{
		if (userId < 1 || Tools.isEmpty(hash)) return "user.authorize.fail";
		if (UsersDB.checkHast(userId, hash))
		{
			AuthorizeAction.sendInfoEmail(userId, null, request);
			return "user.authorize.success";
		}

		UserDetails user = UsersDB.getUser(userId);
		if (user == null || user.getFieldE() == null || !user.getFieldE().startsWith(APPROVAL_EMAIL_PREFIX)) return "user.authorize.fail";
		String infoemail = user.getFieldE().substring(APPROVAL_EMAIL_PREFIX.length());
		if (!Tools.isEmail(infoemail)) return "user.authorize.fail";

		int approverId = findApproverId(infoemail);
		if (!hash.startsWith(UsersDB.ADMIN_APPROVAL_HASH_PREFIX) && approverId < 1)
		{
			// Old links predate the reserved form field. Verify a shared mailbox against the registration page.
			PageParams params = new PageParams(request);
			if (!params.getBooleanValue(REQUIRE_AUTHORIZATION_AFTER_VERIFICATION, false)
					|| !infoemail.equalsIgnoreCase(params.getValue("infoemail", ""))) return "user.authorize.fail";
		}
		if (!UsersDB.consumeAdminApprovalHash(userId, hash, user.getFieldE())) return "user.authorize.fail";
		sendEmailToAdmin(user, infoemail, approverId, request);
		return "user.authorize.success.waitingForAdmin";
	}

	private static int findApproverId(String infoemail)
	{
		String sql = "SELECT user_id FROM users WHERE email=? AND is_admin=" + DB.getBooleanSql(true)
				+ UsersDB.getDomainIdSqlWhere(true) + " ORDER BY user_id ASC";
		try (Connection connection = DBPool.getConnection(); PreparedStatement ps = connection.prepareStatement(sql))
		{
			ps.setString(1, infoemail);
			try (ResultSet rs = ps.executeQuery())
			{
				return rs.next() ? rs.getInt("user_id") : -1;
			}
		}
		catch (Exception ex)
		{
			Logger.error(ex);
			return -1;
		}
	}

	private static void sendEmailToAdmin(UserDetails usr, String infoemail, int approverId, HttpServletRequest request)
	{
		try
		{
			Prop prop = Prop.getInstance(request);

			String url = Tools.getBaseHref(request) + "/admin";

			String message = prop.getText("reguser.new_registration") + "<br/>";

			if (!usr.isAuthorized())
			{
				message += prop.getText("reguser.need_approve") + " ";
				if (usr.getUserId() > 0 && approverId > 0)
				{
					message += prop.getText("reguser.clink_on_link") + ":<br/>";
					String authUrl = url + "/v9/users/user-list/#dt-filter-id=" + usr.getUserId() + "&dt-select=true";
					message += "<a href='"+authUrl+"'>"+authUrl+"</a><br/><br/>";
				}
				else
				{
					message += "<br/>";
				}
			}

			message += "   " + prop.getText("reguser.firstname") + ": " + usr.getFirstName() + "<br/>";
			message += "   " + prop.getText("reguser.lastname") + ": " + usr.getLastName() + "<br/>";
			if (Tools.isNotEmpty(usr.getCompany())) message += "   " + prop.getText("reguser.company") + ": " + usr.getCompany() + "<br/>";
			if (Tools.isNotEmpty(usr.getAdress())) message += "   " + prop.getText("reguser.street") + ": " + usr.getAdress() + "<br/>";
			if (Tools.isNotEmpty(usr.getCity())) message += "   " + prop.getText("reguser.city") + ": " + usr.getCity() + "<br/>";
			if (Tools.isNotEmpty(usr.getZip())) message += "   " + prop.getText("reguser.zip") + ": " + usr.getZip() + "<br/>";
			if (Tools.isNotEmpty(usr.getCountry())) message += "   " + prop.getText("reguser.country") + ": " + usr.getCountry() + "<br/>";
			message += "   " + prop.getText("reguser.email") + ": " + usr.getEmail() + "<br/>";
			if (Tools.isNotEmpty(usr.getPhone())) message += "   " + prop.getText("reguser.phone") + ": " + usr.getPhone() + "<br/>";

			//skupiny kam je zaregistrovany
			UserGroupsDB ugDB = UserGroupsDB.getInstance();
			if (Tools.isNotEmpty(usr.getUserGroupsIds())) message += "   " + prop.getText("user.admin.userGroups") + ": " + ugDB.convertIdsToNames(usr.getUserGroupsIds()) + "<br/>";

			message += "<br/><br/>";

			String toEmail = infoemail;
			String fromName = usr.getFullName();

			String subject = prop.getText("reguser.subject");

			//tu sa nepouzije fromEmail, pretoze ak je email nedostupny
			//vrati sa ziadatelovi delivery failed vratane linky na schvalenie...
			SendMail.send(fromName, toEmail, toEmail, subject, message);
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
	}

	/**
	 * Aktualizuje prihlaseneho pouzivatela podla formu
	 */
	private void updateLoggedUser()
	{
		Identity userIdentity = getCurrentUser();
		if (userIdentity!=null && userIdentity.getUserId()==usr.getUserId())
		{
			//updatni usera
			userIdentity.setTitle(usr.getTitle());
			userIdentity.setFirstName(usr.getFirstName());
			userIdentity.setLastName(usr.getLastName());
			userIdentity.setLoginName(usr.getLogin());
			userIdentity.setCompany(usr.getCompany());
			userIdentity.setAdress(usr.getAdress());
			userIdentity.setPSC(usr.getPSC());
			userIdentity.setCountry(usr.getCountry());
			userIdentity.setEmail(usr.getEmail());
			userIdentity.setPhone(usr.getPhone());
			userIdentity.setCity(usr.getCity());
			userIdentity.setFieldA(usr.getFieldA());
			userIdentity.setFieldB(usr.getFieldB());
			userIdentity.setFieldC(usr.getFieldC());
			userIdentity.setFieldD(usr.getFieldD());
			userIdentity.setFieldE(usr.getFieldE());

			userIdentity.setDateOfBirth(usr.getDateOfBirth());
			userIdentity.setSexMale(usr.isSexMale());
			userIdentity.setPhoto(usr.getPhoto());
			userIdentity.setSignature(Html2Text.html2text(usr.getSignature()));

			if (usr.getPassword().length() > 1 && usr.getPassword().compareToIgnoreCase(UserTools.PASS_UNCHANGED) != 0)
			{
				usr.setPassword(usr.getPassword());
			}
			userIdentity.setFax(usr.getFax());
			userIdentity.setDeliveryCity(usr.getDeliveryCity());
			userIdentity.setDeliveryCompany(usr.getDeliveryCompany());
			userIdentity.setDeliveryCountry(usr.getDeliveryCountry());
			userIdentity.setDeliveryFirstName(usr.getDeliveryFirstName());
			userIdentity.setDeliveryLastName(usr.getDeliveryLastName());
			userIdentity.setDeliveryPhone(usr.getDeliveryPhone());
			userIdentity.setDeliveryPsc(usr.getDeliveryPsc());
			userIdentity.setDeliveryAdress(usr.getDeliveryAdress());

			userIdentity.setUserGroupsIds(usr.getUserGroupsIds());

			userIdentity.setPosition(usr.getPosition());
			userIdentity.setParentId(usr.getParentId());
		}
	}

	@ValidationMethod(on="bSubmit")
	public void validation(ValidationErrors errors)
	{
		Logger.debug(RegUserAction.class, "validation, errors="+errors);
		Prop prop = Prop.getInstance(PageLng.getUserLng(getRequest()));

		if (invalidTarget)
		{
			errors.addGlobalError(new SimpleError(prop.getText("components.user.newuser.errorSavingUser")));
			return;
		}

		PageParams pageParams = new PageParams(getRequest());

		//toto tu musi byt, inak asi exspirovala session
		if (pageParams.hasParameter("groupIds")==false)
		{
			errors.add("sessionExpired", new SimpleError(prop.getText("pageparams.session_expired")));
		}

		if (ShowDoc.getXssRedirectUrl(getRequest())!=null)
		{
			errors.add("xssError", new SimpleError(prop.getText("system.xss.xss_notify")));
		}

		if (!SpamProtection.canPost("userform", null, getRequest()))
			errors.add("spamError", new SimpleError(prop.getText("checkform.fail_probablySpamBot")));

		if	(!Captcha.validateResponse(getRequest(), getRequest().getParameter("g-recaptcha-response"), "userform"))
			errors.add("captchaError", new SimpleError(prop.getText("captcha.nie.je.spravna")));


		String validateMethod = pageParams.getValue("validateMethod", null);
		if (Tools.isNotEmpty(validateMethod))
		{
			int i = validateMethod.lastIndexOf('.');
			String validateClass = validateMethod.substring(0, i);
			validateMethod = validateMethod.substring(i+1);
			//String
			try
			{
				Class<?> c = Class.forName(validateClass);
				Object o = c.getDeclaredConstructor().newInstance();
				Method m;
				Class<?>[] parameterTypes = new Class[] {RegUserAction.class, ValidationErrors.class};
				Object[] arguments = new Object[] {this, errors};
				m = c.getMethod(validateMethod, parameterTypes);
				m.invoke(o, arguments);
				Logger.println(RegUserAction.class, "errors="+errors);
			}
			catch (Exception ex)
			{
				sk.iway.iwcm.Logger.error(ex);
			}
		}

		if (UserTools.USE_EMAIL_AS_LOGIN.equals(usr.getLogin()))
		{
			usr.setLogin(usr.getEmail());
		}

		//kontrola povinnych poli

		String required = pageParams.getValue("required","login,password,firstName,lastName,email");
		if (Tools.isEmpty(required)) required = "login,password,email";

		//password2 nie je v UserDetails
		required = Tools.replace(required, "password2+", "");

		StringTokenizer st = new StringTokenizer(required, ",+;");
		while (st.hasMoreTokens())
		{
			String property = st.nextToken();
			try
			{
				if (Tools.isNotEmpty(property))
				{
					String value = (String)BeanUtil.getPropertyValue(property, usr);
					if (Tools.isEmpty(value))
					{
						errors.add("usr."+property, new SimpleError(Tools.replace(prop.getText("validation.required.valueNotPresent"), "{0}", prop.getText("components.user.newuser."+property))));
					}
				}
			}
			catch (Exception ex)
			{
				sk.iway.iwcm.Logger.error(ex);
			}
		}

		if (Tools.isNotEmpty(usr.getEmail()) && (usr.getEmail().indexOf('@') == -1 || usr.getEmail().indexOf('.') == -1))
		{
			errors.add("user.email", new SimpleError(prop.getText("userForm.err.email")));
		}

        if (!editingOtherUser)
        {
            // pre akukolvek zmenu pozaduj stare heslo
            if (this.usr.getUserId() > 0)
            {
                try
                {
                    sk.iway.Password pass = new sk.iway.Password();
					String passwordHashDB = (new SimpleQuery()).forString("SELECT password FROM users WHERE user_id = ?"+UsersDB.getDomainIdSqlWhere(true), this.usr.getUserId());
					String passwordSaltDB = (new SimpleQuery()).forString("SELECT password_salt FROM users WHERE user_id = ?"+UsersDB.getDomainIdSqlWhere(true), this.usr.getUserId());
                    if (!this.usr.isInUserGroup(Constants.getInt("socialMediaUserGroupId",-1))) {
						if (Tools.isEmpty(this.usr.getOldPassword())) {
							errors.add("user.oldPassword", new SimpleError(prop.getText("components.user.newuser.wrong.oldPassword")));
						} else if (!(pass.encrypt(this.usr.getOldPassword()).equals(passwordHashDB) || PasswordSecurity.isPasswordCorrect(this.usr.getOldPassword(), passwordSaltDB, passwordHashDB))) { //NOSONAR
							//nerozlisujeme typ chyby
							errors.add("user.oldPassword", new SimpleError(prop.getText("components.user.newuser.wrong.oldPassword")));
						}
					}
                } catch (Exception ex)
                {
                    sk.iway.iwcm.Logger.error(ex);
                }
            }
        }

		//pokial je heslo zadane, skontroluj ho podla nastavenych podmienok
		if (Tools.isNotEmpty(usr.getPassword()))
		{
	    	//kontrola hesla podla nastavenych podmienok
			String constStr = "";
			if(usr.isAdmin())
			{
				constStr = "Admin";
			}
			int dlzkaHesla = Constants.getInt("password"+constStr+"MinLength");
			int pocetZnakov = Constants.getInt("password"+constStr+"MinCountOfSpecialSigns");
			int pocetVelkychPismen = Constants.getInt("password"+constStr+"MinUpperCaseLetters");
			int pocetMalychPismen = Constants.getInt("password"+constStr+"MinLowerCaseLetters");
			int pocetCisel = Constants.getInt("password"+constStr+"MinCountOfDigits");

			if(Password.checkPassword(false, usr.getPassword(), usr.isAdmin(), usr.getUserId(), null, null) && Password.equalsPasswords(usr.getPassword(), getRequest().getParameter("password2")))
			{
				//ulozim iba zmenene hesla
				if(usr.getPassword().trim().compareToIgnoreCase(UserTools.PASS_UNCHANGED) != 0)
				{
					Adminlog.add(Adminlog.TYPE_USER_CHANGE_PASSWORD, usr.getUserId(), "RegUserAction - user ("+usr.getLogin()+") successfully changed password", -1, -1);
				}
			}
			else
			{
				String errorText = prop.getText("logon.change_password.nesplna_nastavenia")+"<br/>";
				if(dlzkaHesla > 0)
					errorText += "- "+prop.getText("logon.change_password.min_length", String.valueOf(dlzkaHesla))+".<br/>";
				if(pocetVelkychPismen > 0)
					errorText += "- "+prop.getText("logon.change_password.count_of_upper_case", String.valueOf(pocetVelkychPismen))+".<br/>";
				if(pocetMalychPismen > 0)
					errorText += "- "+prop.getText("logon.change_password.count_of_lower_case", String.valueOf(pocetMalychPismen))+".<br/>";
				if(pocetCisel > 0)
					errorText += "- "+prop.getText("logon.change_password.count_of_digits", String.valueOf(pocetCisel))+".<br/>";
				if(pocetZnakov > 0)
					errorText += "- "+prop.getText("logon.change_password.count_of_special_sign", String.valueOf(pocetZnakov))+".<br/>";
				if(!Password.equalsPasswords(usr.getPassword(), getRequest().getParameter("password2")))
					errorText += "- "+prop.getText("logon.change_password.password2")+".<br/>";
				if(PasswordsHistoryDB.getInstance().existsPassword(usr.getPassword(),usr.getUserId()))
					errorText += "- "+prop.getText("logon.change_password.used_in_history2")+".<br/>";
				errors.add("passwordError", new SimpleError(errorText));
			}
			//END kontrola hesla
		}

		//ak je nastavene heslo na text random, tak sa nahodne vygeneruje
		if ("random".equals(usr.getPassword()))
		{
			//vygeneruj heslo
			String password = Password.generatePassword(5);
			getRequest().getSession().setAttribute("randomGeneratedPassword", password);
			usr.setPassword(password);
		}

		//aby vypisalo hlasku uz pri pokuse o zmenu mailu na taky ktory uz existuje
		if("cloud".equals(Constants.getInstallName()) )
		{
			UserDetails userDetails = UsersDB.getUser(usr.getEmail());
			if(userDetails  != null && userDetails.getUserId() != usr.getUserId())
			{
				errors.add("user.email",new SimpleError(prop.getText("users.import.email_allready_exists", usr.getEmail())));
			}
		}

		//kontrola ci to je vobec email
		if (required.contains("email") && !Tools.isEmail(usr.getEmail()))
			errors.add("user.email", new SimpleError(prop.getText("checkform.title.email")));

		//kontrola ci to je vobec telefonne cislo
		if (required.contains("phone") && !Tools.isPhoneNumber(usr.getPhone()))
			errors.add("usr.phone", new SimpleError(prop.getText("components.user.newuser.wrong.phone")));


		//kontrola na existujuci login
		boolean emailUnique = pageParams.getBooleanValue("emailUnique", false);

		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			db_conn = DBPool.getConnection();

			int psCounter = 1;

			String sql = "SELECT user_id FROM  users WHERE login=?";
			if (emailUnique) sql = "SELECT user_id FROM  users WHERE (login=? OR email=?)";
			if (usr.getUserId()>0) sql +=" AND user_id<>?"+UsersDB.getDomainIdSqlWhere(true);
			ps = db_conn.prepareStatement(sql);
			ps.setString(psCounter++, usr.getLogin());
			if (emailUnique) ps.setString(psCounter++, usr.getEmail());
			if (usr.getUserId()>0)  ps.setInt(psCounter++, usr.getUserId());
			rs = ps.executeQuery();

			if (rs.next())
			{
				Logger.debug(RegUserAction.class, "RS userId="+rs.getInt("user_id"));
				//uz existuje
				if (usr.getLogin().equals(usr.getEmail()) || emailUnique)
				{
					//login je ako email, ako login sa asi pouziva email adresa
					errors.add("user.email", new SimpleError(prop.getText("userForm.err.email_in_use")));
				}
				else
				{
					errors.add("user.login", new SimpleError(prop.getText("userForm.err.login_in_use")));
				}
			}

			rs.close();
			ps.close();
			db_conn.close();

			rs = null;
			ps = null;
			db_conn = null;
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
		finally
		{
			try
			{
				if (rs != null)
					rs.close();
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
				sk.iway.iwcm.Logger.error(ex2);
			}
		}

		if (errors.size()>0 && userImage != null && userImage.getFileName() != null && userImage.getFileName().length() > 0)
		{
			String fileName = userImage.getFileName().toLowerCase();
			errors.add("userImage", new SimpleError(prop.getText("components.user.newuser.userImage.submitFailed", ResponseUtils.filter(fileName), ""+userImage.getSize())));
		}

		Logger.debug(RegUserAction.class, "validation koniec, errors="+errors);
	}

	private static String getUserPhotoDirectory()
	{
		return Constants.getString("imagesRootDir") + "/" + Constants.getString("galleryDirName") + "/user";
	}

	private void deleteUnusedUserPhoto(String previousPhoto, boolean saveOK)
	{
		String currentPhoto = usr.getPhoto();
		if (Tools.isEmpty(currentPhoto) || currentPhoto.equals(previousPhoto)) return;

		String candidate = saveOK ? previousPhoto : currentPhoto;
		String directory = getUserPhotoDirectory();
		if (Tools.isEmpty(candidate) || !candidate.startsWith(directory + "/")) return;
		String normal = GalleryDB.getImagePathPrefix(null, candidate);
		String fileName = normal.substring(directory.length() + 1);
		// The same gallery also contains legacy photos and images selected manually.
		if (!fileName.matches(PROFILE_PHOTO_PREFIX + "[a-zA-Z0-9]{32}\\.jpg")) return;
		if (saveOK && !new IwcmFile(Tools.getRealPath(currentPhoto)).exists()) return;

		String original = GalleryDB.getImagePathPrefix("o_", candidate);
		String small = GalleryDB.getImagePathPrefix("s_", candidate);
		String defaultPhoto = Constants.getString("ntlmDefaultUserPhoto");
		if (normal.equalsIgnoreCase(defaultPhoto) || original.equalsIgnoreCase(defaultPhoto) || small.equalsIgnoreCase(defaultPhoto)) return;

		try
		{
			// Check all domains and the edited account. The profile may have been saved before a password change failed.
			int references = new SimpleQuery().forInt("SELECT COUNT(*) FROM users WHERE photo IN (?, ?, ?)", normal, original, small);
			if (references > 0) return;
		}
		catch (IllegalStateException ex)
		{
			Logger.error(ex);
			return;
		}

		GalleryDB.removeImage(-1, directory, fileName, Constants.getServletContext(), getRequest());
		if (!saveOK) usr.setPhoto(previousPhoto);
	}

	/**
	 * Only replace the photo when a file was submitted and the gallery processed it successfully.
	 */
	private boolean uploadFileProcedure(Prop prop)
	{
		if (userImage == null || Tools.isEmpty(userImage.getFileName())) return true;
		if (!Set.of("jpg", "jpeg", "gif", "png").contains(FileTools.getFileExtension(userImage.getFileName()))) return false;

		// Keep the storage path independent of the login and uploaded filename.
		String directory = getUserPhotoDirectory();
		String fileName = PROFILE_PHOTO_PREFIX + Password.generateStringHash(32) + ".jpg";
		String photo = directory + "/" + fileName;
		String realPath = Tools.getRealPath(photo);
		if (realPath == null) return false;

		File file = new File(realPath);
		IwcmFile normal = new IwcmFile(file);
		// Failure cleanup must never delete files that predate this upload.
		if (normal.exists() || new IwcmFile(file.getParent(), "o_" + fileName).exists()
				|| new IwcmFile(file.getParent(), "s_" + fileName).exists()) return false;

		boolean uploaded = false;
		try
		{
			IwcmFsDB.writeFiletoDest(userImage.getInputStream(), file, (int) userImage.getSize());
			String resizeMode = GalleryDB.getResizeMode(directory);
			if ("N".equals(resizeMode))
			{
				// Without resizing the gallery registers the image without reading its header.
				int[] size = GalleryDBTools.getImageSize(normal);
				if (size[0] < 1 || size[1] < 1) return false;
			}

			if (!GalleryDB.resizePictureImpl(GalleryDB.getDimension(directory), realPath, null, prop, resizeMode)) return false;
			usr.setPhoto(photo);
			uploaded = true;
			return true;
		}
		catch (Exception ex)
		{
			Logger.error(ex);
			return false;
		}
		finally
		{
			if (!uploaded) GalleryDB.removeImage(-1, directory, fileName, Constants.getServletContext(), getRequest());
		}
	}

	private static void copyUserDisabledItems(int originalUserId, int newUserId)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			Map<String, String> permsTable = new Hashtable<>();

			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT item_name FROM user_disabled_items WHERE user_id=?");
			ps.setInt(1, originalUserId);
			rs = ps.executeQuery();
			while (rs.next())
			{
				permsTable.put(DB.getDbString(rs, "item_name"), "1");
			}
			rs.close();
			ps.close();

			ps = db_conn.prepareStatement("DELETE FROM user_disabled_items WHERE user_id=?");
			ps.setInt(1, newUserId);
			ps.execute();
			ps.close();

			ps = db_conn.prepareStatement("INSERT INTO user_disabled_items (user_id, item_name) VALUES (?, ?)");
			ps.setInt(1, newUserId);

			Iterator<String> keys = permsTable.keySet().iterator();
			while (keys.hasNext())
			{
				String itemName = keys.next();

				ps.setString(2, itemName);
				ps.execute();

				Logger.debug(RegUserAction.class, "copyUserDisabledItems userId="+newUserId+" itemName="+itemName);
			}

			ps.close();

			db_conn.close();
			rs = null;
			ps = null;
			db_conn = null;
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
		finally
		{
			try
			{
				if (rs != null)
					rs.close();
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
				sk.iway.iwcm.Logger.error(ex2);
			}
		}
	}

	public UserDetails getUsr()
	{
		return usr;
	}

	public void setUser(UserDetails userDetails)
	{
		this.usr = userDetails;
	}

	public FileBean getUserImage()
	{
		return userImage;
	}

	public void setUserImage(FileBean userImage)
	{
		this.userImage = userImage;
	}

	/**
	 * Odosle email o tom, ze sa caka na autorizaciu
	 * @param userId
	 * @param docId
	 * @param request
	 * @return
	 */
	public static boolean sendNotAuthorizedInfoEmail(int userId, String password, int docId, HttpServletRequest request)
	{
		return sendNotAuthorizedInfoEmail(userId, password, docId, request, Verification.TEMPLATE_ONLY, null);
	}

	private static boolean sendNotAuthorizedInfoEmail(int userId, String password, int docId, HttpServletRequest request, Verification verification, String baseHref)
	{
		boolean emailSend = false;
		try
		{
			Logger.debug(RegUserAction.class, "sendNotAuthorizedInfoEmail - userId="+userId);

			DocDB docDB = DocDB.getInstance();
			DocDetails doc = docDB.getDoc(docId);

			return sendNotAuthorizedInfoEmail(userId, password, doc, request, verification, baseHref);
		}
		catch (Exception ex)
		{
			emailSend = false;
			sk.iway.iwcm.Logger.error(ex);
		}
		return(emailSend);
	}

	/**
	 * Odosle email o tom, ze sa caka na autorizaciu
	 * @param userId
	 * @param password
	 * @param doc
	 * @param request
	 * @return
	 */
	public static boolean sendNotAuthorizedInfoEmail(int userId, String password, DocDetails doc, HttpServletRequest request)
	{
		return sendNotAuthorizedInfoEmail(userId, password, doc, request, Verification.TEMPLATE_ONLY, null);
	}

	static boolean sendNotAuthorizedInfoEmail(int userId, String password, DocDetails doc, HttpServletRequest request, Verification verification, String baseHref)
	{
		boolean emailSend = false;
		try
		{
			Logger.debug(RegUserAction.class, "sendNotAuthorizedInfoEmail - userId="+userId);

			UserDetails uform = UsersDB.getUser(userId);

			if (doc!=null && uform.getEmail().length() > 5 && uform.getEmail().indexOf('@') > 1)
			{
				String body = doc.getData();
				String subject = doc.getTitle();
				boolean hasHashPlaceholder = body.contains("!AUTHORIZE_HASH!");
				if (verification == Verification.TEMPLATE_ONLY && hasHashPlaceholder)
				{
					baseHref = UserTools.getTrustedBaseHref(request, false);
					if (baseHref == null) return false;
				}
				if (verification.bodyKey != null && !hasHashPlaceholder)
				{
					// A custom template can predate the email verification step.
					String url = verificationUrl(request, new PageParams(request), baseHref);
					body += "<br/><br/>" + Prop.getInstance(request).getText(verification.bodyKey, baseHref, url);
				}
				else if (verification == Verification.NONE && hasHashPlaceholder)
				{
					// Legacy templates can contain activation links even when only an administrator can approve the account.
					String message = Prop.getInstance(request).getText("components.user.newuser.auth_email_sent");
					body = body.replaceAll("(?is)<a\\s[^>]*!AUTHORIZE_HASH![^>]*>.*?</a\\s*>", Matcher.quoteReplacement(message));
				}

				//	replacni !BR! za \n
				body = Tools.replace(body, "!BR!", "\n");
				body = Tools.replace(body, "!LOGIN_NAME!", uform.getLogin());
				body = Tools.replace(body, "!LOGGED_USER_LOGIN!", uform.getLogin());

				if(!Constants.getBoolean("passwordUseHash"))
				{
					body = Tools.replace(body, "!PASSWORD!", uform.getPassword());
					body = Tools.replace(body, "!LOGGED_USER_PASSWORD!", uform.getPassword());
				}
				else if(Tools.isNotEmpty(password))
				{
					body = Tools.replace(body, "!PASSWORD!", password);
					body = Tools.replace(body, "!LOGGED_USER_PASSWORD!", password);
				}

				body = Tools.replace(body, "!TITLE!", uform.getTitle());
				body = Tools.replace(body, "!NAME!", uform.getFullName());
				body = Tools.replace(body, "!FIRST_NAME!", uform.getFirstName());
				body = Tools.replace(body, "!LAST_NAME!", uform.getLastName());
				body = Tools.replace(body, "!LOGGED_USER_NAME!", uform.getFullName());

				body = Tools.replace(body, "!LOGGED_USER_EMAIL!", uform.getEmail());
				body = Tools.replace(body, "!LOGGED_USER_COMPANY!", uform.getCompany());
				body = Tools.replace(body, "!LOGGED_USER_CITY!", uform.getCity());
				body = Tools.replace(body, "!LOGGED_USER_COUNTRY!", uform.getCountry());
				body = Tools.replace(body, "!LOGGED_USER_PHONE!", uform.getPhone());
				body = Tools.replace(body, "!LOGGED_USER_ZIP!", uform.getPSC());
				body = Tools.replace(body, "!LOGGED_USER_ID!", Integer.toString(uform.getUserId()));
				String hash = switch (verification) {
					case NONE -> "";
					case EMAIL_ONLY -> UsersDB.getGenerateAuthorizeHash(userId);
					case TEMPLATE_ONLY -> hasHashPlaceholder ? UsersDB.getGenerateAuthorizeHash(userId) : "";
					case EMAIL_THEN_ADMIN -> UsersDB.getGenerateAuthorizeHash(userId, true);
				};
				if (hash == null) return false;
				body = Tools.replace(body, "!AUTHORIZE_HASH!", hash);

				// Templates may already contain a relative activation link.
				if (baseHref != null) body = SendMail.createAbsolutePath(body, baseHref);
				else body = SendMail.createAbsolutePath(body, request);

				emailSend = SendMail.send(doc.getAuthorName(), doc.getAuthorEmail(), uform.getEmail(),
						null, null, null, subject, body, baseHref, null);
			}
		}
		catch (Exception ex)
		{
			emailSend = false;
			sk.iway.iwcm.Logger.error(ex);
		}
		return(emailSend);
	}
}
