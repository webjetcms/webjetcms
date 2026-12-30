package sk.iway.iwcm.users;

import net.sourceforge.stripes.action.ActionBeanContext;
import sk.iway.Html2Text;
import sk.iway.Password;
import sk.iway.iwcm.*;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.FileBrowserTools;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.common.UserTools;
import sk.iway.iwcm.components.users.userdetail.UserDetailsService;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.dmail.EmailDB;
import sk.iway.iwcm.doc.PlannedAssetPaths;
import sk.iway.iwcm.helpers.BeanDiff;
import sk.iway.iwcm.helpers.BeanDiffPrinter;
import sk.iway.iwcm.stat.StatNewDB;
import sk.iway.iwcm.stripes.RegUserAction;
import sk.iway.iwcm.system.Modules;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.lang.reflect.Method;
import java.sql.*;
import java.util.*;
import java.util.Map.Entry;

/**
 *  Databaza registrovanych pouzivatelov
 *
 *@Title        WebJET
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2002
 *@author       $Author: jeeff $
 *@version      $Revision: 1.8 $
 *@created      Sobota, 2004, január 10
 *@modified     $Date: 2004/03/08 14:53:59 $
 */
public class UsersDB
{
	public static final int APPROVE_APPROVE = 0;
	public static final int APPROVE_NOTIFY = 1;
	public static final int APPROVE_NONE = 2;
	public static final int APPROVE_LEVEL2 = 3;

	public static final String ADMIN_APPROVAL_HASH_PREFIX = "V";

	public static final String IS_ADMIN_SECTION_KEY = "isAdminSection";

	private static final String CACHE_KEY = "UsersDB.users";
	private static final String EMAIL_USER_CACHE_KEY = "UsersDB.email.";

	// User IDs are globally unique. A cache hit must still respect the scope of the original lookup.
	private record CachedUser(Integer domainId, UserDetails user) {}

	protected UsersDB() {
		//utility class
	}

	/**
	 * Returns the current account domain, or 1 for shared accounts.
	 */
	public static int getDomainId() {
		Integer domainId = getUserDomainFilter();
		return domainId == null ? 1 : domainId;
	}

	/**
	 * Split accounts are restricted to one domain. Unlike shared content, they
	 * never include records from domainIdCommon.
	 */
	public static String getDomainIdSqlWhere(boolean addAnd) {
		Integer domainId = getUserDomainFilter();
		if (domainId == null) return addAnd ? " " : " 1=1 ";
		return (addAnd ? " AND " : " ") + "domain_id=" + domainId + " ";
	}

	private static Integer getUserDomainFilter() {
		return UserDetailsService.isUsersSplitByDomain() ? CloudToolsForCore.getUserDomainId() : null;
	}

	public static void fillUserDetails(UserDetails usr, ResultSet rs) throws Exception
	{
		usr.setUserId(rs.getInt("user_id"));
		usr.setTitle(DB.getDbString(rs, "title"));
		usr.setFirstName(DB.getDbString(rs, "first_name"));
		usr.setLastName(DB.getDbString(rs, "last_name"));
		usr.setLogin(DB.getDbString(rs, "login"));

		usr.setPassword(UserTools.PASS_UNCHANGED);

		usr.setAdmin(rs.getBoolean("is_admin"));
		usr.setUserGroupsIds(DB.getDbString(rs, "user_groups"));

		if (InitServlet.isWebjetInitialized())
		{
			UserGroupsDB userGroupsDB = UserGroupsDB.getInstance();
			usr.setUserGroupsNames(userGroupsDB.convertIdsToNames(usr.getUserGroupsIds()));
		}

		usr.setCompany(DB.getDbString(rs, "company"));
		usr.setAdress(DB.getDbString(rs, "adress"));
		usr.setCity(DB.getDbString(rs, "city"));
		usr.setEmail(DB.getDbString(rs, "email"));
		usr.setPSC(DB.getDbString(rs, "PSC"));
		usr.setCountry(DB.getDbString(rs, "country"));
		usr.setPhone(DB.getDbString(rs, "phone"));

		usr.setAuthorized(rs.getBoolean("authorized"));

		usr.setEditableGroups(DB.getDbString(rs, "editable_groups"));
		usr.setEditablePages(DB.getDbString(rs, "editable_pages"));
		usr.setWritableFolders(DB.getDbString(rs, "writable_folders"));

		usr.setLastLogon(DB.getDbDateTime(rs, "last_logon"));
		usr.setLastLogonAsDate(rs.getTimestamp("last_logon"));
		if(rs.getTimestamp("reg_date")!=null)
			usr.setRegDate(rs.getTimestamp("reg_date").getTime());

		usr.setFieldA(DB.getDbString(rs, "field_a"));
		usr.setFieldB(DB.getDbString(rs, "field_b"));
		usr.setFieldC(DB.getDbString(rs, "field_c"));
		usr.setFieldD(DB.getDbString(rs, "field_d"));
		usr.setFieldE(DB.getDbString(rs, "field_e"));

		usr.setDateOfBirth(DB.getDbDate(rs, "date_of_birth"));
		usr.setSexMale(rs.getBoolean("sex_male"));
		usr.setPhoto(DB.getDbString(rs, "photo"));
		usr.setSignature(DB.getDbString(rs, "signature"));

		usr.setForumRank(rs.getInt("forum_rank"));
		usr.setRatingRank(rs.getInt("rating_rank"));

		usr.setAllowLoginStart(DB.getDbDate(rs, "allow_login_start"));
		usr.setAllowLoginEnd(DB.getDbDate(rs, "allow_login_end"));

		usr.setAllowDateLogin(LogonTools.checkAllowLoginDates(rs));

		usr.setFax(DB.getDbString(rs, "fax"));
		usr.setDeliveryCity(DB.getDbString(rs, "delivery_city"));
		usr.setDeliveryCompany(DB.getDbString(rs, "delivery_company"));
		usr.setDeliveryCountry(DB.getDbString(rs, "delivery_country"));
		usr.setDeliveryFirstName(DB.getDbString(rs, "delivery_first_name"));
		usr.setDeliveryLastName(DB.getDbString(rs, "delivery_last_name"));
		usr.setDeliveryPhone(DB.getDbString(rs, "delivery_phone"));
		usr.setDeliveryPsc(DB.getDbString(rs, "delivery_psc"));
		usr.setDeliveryAdress(DB.getDbString(rs, "delivery_adress"));

		usr.setPosition(DB.getDbString(rs, "position"));
		usr.setParentId(rs.getInt("parent_id"));
	}

	/**
	 * Vrati zoznam pouzivatelov v danej skupine
	 * @param userGroupId - id skupiny, ak je -1 vrati zoznam vsetkych
	 * @return
	 */
	public static List<UserDetails> getUsersByGroup(int userGroupId)
	{
		int[] userGroupIds = new int[1];
		userGroupIds[0] = userGroupId;
		return getUsersByGroups(userGroupIds);
	}

    /**
     * Vrati zoznam pouzivatelov v danej skupine
     * @param groupName - nazov skupiny
     * @return
     */
    public static List<UserDetails> getUsersByGroup(String groupName)
    {
        UserGroupDetails educationAdminGroup = UserGroupsDB.getInstance().getUserGroup(groupName);
        if (educationAdminGroup == null) {
            return new ArrayList<>();
        }
        return getUsersByGroup(educationAdminGroup.getUserGroupId());
    }

	/**
	 * Vrati zoznam vsetkych pouzivatelov zacinajucich retazcom
	 * @return zoznam vsetkych userov podla mena
	 */
	public static List<UserDetails> getUsersByName(String startsWith)
	{
		List<UserDetails> users = new ArrayList<>();
		java.sql.Connection db_conn = null;
		java.sql.PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{

			db_conn = DBPool.getConnection();

			String statement = "SELECT * FROM users WHERE "+DB.fixAiCiCol("CONCAT(CONCAT(first_name, ' '), last_name)")+" LIKE ?"+getDomainIdSqlWhere(true);
			//if (Constants.DB_TYPE == Constants.DB_MSSQL) statement = "SELECT * FROM  users WHERE (first_name + ' ' + last_name) Like ?";

			ps = db_conn.prepareStatement(statement);
			ps.setString(1, "%" + DB.fixAiCiValue(startsWith) + "%");
			rs = ps.executeQuery();
			UserDetails usr;

			while (rs.next())
			{
				usr = new UserDetails(rs);
				users.add(usr);
			}
			rs.close();
			ps.close();
			db_conn.close();
			db_conn = null;
			rs = null;
			ps = null;
		}
		catch (Exception ex){sk.iway.iwcm.Logger.error(ex);}
		finally {
			try {
				if (rs != null) rs.close();
				if (ps != null) ps.close();
				if (db_conn != null) db_conn.close();
			} catch (Exception e) {sk.iway.iwcm.Logger.error(e);}
		}
		return users;
	}

	/**
	 * Ziska zoznam pouzivatelov v zadanych skupinach
	 * @param userGroupIds
	 * @return
	 */
	public static List<UserDetails> getUsersByGroups(int[] userGroupIds)
	{
		List<UserDetails> users = new ArrayList<>();
		java.sql.Connection db_conn = null;
		java.sql.PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{

			db_conn = DBPool.getConnectionReadUncommited();

			StringBuilder sql = new StringBuilder("SELECT * FROM users");
			sql.append(" WHERE ");
			sql.append(UsersDB.getDomainIdSqlWhere(false));

			if (userGroupIds.length>0 && (userGroupIds.length!=1 || userGroupIds[0]!=-1))
			{
				sql.append(" AND (");
				for (int i=0; i<userGroupIds.length; i++)
				{
					if (i==0) sql.append(" user_groups LIKE '%").append(userGroupIds[i]).append("%'");
					else if (i==userGroupIds.length-1) sql.append(" OR user_groups LIKE '%").append(userGroupIds[i]).append("%' ");
					else sql.append(" OR user_groups LIKE '%").append(userGroupIds[i]).append("%'");
				}
				sql.append(" )");
			}

			sql.append(" ORDER BY last_name, first_name");

			Logger.debug(UsersDB.class, "sql="+sql);

			ps = db_conn.prepareStatement(sql.toString());
			rs = ps.executeQuery();
			UserDetails usr;
			while (rs.next())
			{
				if (userGroupIds.length == 0 || userGroupIds[0]==-1)
				{
					usr = new UserDetails(rs);
					users.add(usr);
				}
				else
				{
					StringTokenizer st = new StringTokenizer(DB.getDbString(rs, "user_groups"), ",");
					usr = null;
					while (usr==null && st.hasMoreTokens())
					{
						int userGroupId = Tools.getIntValue(st.nextToken(), 0);
						for (int i=0; i<userGroupIds.length; i++)
						{
							if (userGroupId == userGroupIds[i])
							{
								usr = new UserDetails(rs);
								users.add(usr);
								i = userGroupIds.length+1; //NOSONAR
							}
						}
					}
				}

			}
			rs.close();
			ps.close();
			db_conn.close();
			db_conn = null;
			rs = null;
			ps = null;
		}
		catch (Exception ex){sk.iway.iwcm.Logger.error(ex);}
		finally{
			try{
				if (rs != null) rs.close();
				if (ps != null) ps.close();
				if (db_conn != null) db_conn.close();
			}catch (Exception e) {sk.iway.iwcm.Logger.error(e);}
		}
		return (users);
	}

	/**
	 * Vrati pozadovaneho usera
	 * @param userId
	 * @return
	 */
	public static UserDetails getUser(int userId)
	{
		if (userId < 1) return null;

		UserDetails usr = null;
		java.sql.Connection db_conn = null;
		java.sql.PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{

			db_conn = DBPool.getConnectionReadUncommited();
			ps = db_conn.prepareStatement("SELECT * FROM  users WHERE user_id=?"+UsersDB.getDomainIdSqlWhere(true));
			ps.setInt(1, userId);
			rs = ps.executeQuery();

			if (rs.next())
			{
				usr = new UserDetails();
				fillUserDetails(usr, rs);
			}
			rs.close();
			ps.close();
			db_conn.close();
			db_conn = null;
			rs = null;
			ps = null;
		}
		catch (Exception ex){sk.iway.iwcm.Logger.error(ex);}
		finally{
			try{
				if (rs != null) rs.close();
				if (ps != null) ps.close();
				if (db_conn != null) db_conn.close();
			}catch (Exception e) {sk.iway.iwcm.Logger.error(e);}
		}
		return (usr);
	}

	/**
	 * Vrati pouzivatela so zadanym loginName
	 * @param loginName
	 * @return
	 */
	public static UserDetails getUser(String loginName)
	{
		UserDetails usr = null;
		java.sql.Connection db_conn = null;
		java.sql.PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{

			db_conn = DBPool.getConnectionReadUncommited();
			ps = db_conn.prepareStatement("SELECT * FROM  users WHERE "+DB.fixAiCiCol("login")+"=?"+UsersDB.getDomainIdSqlWhere(true));
			ps.setString(1, DB.fixAiCiValue(loginName));
			rs = ps.executeQuery();

			if (rs.next())
			{
				usr = new UserDetails();
				fillUserDetails(usr, rs);
			}

			rs.close();
			ps.close();
			db_conn.close();
			db_conn = null;
			rs = null;
			ps = null;
		}
		catch (Exception ex){sk.iway.iwcm.Logger.error(ex);}
		finally{
			try{
				if (rs != null) rs.close();
				if (ps != null) ps.close();
				if (db_conn != null) db_conn.close();
			}catch (Exception e) {sk.iway.iwcm.Logger.error(e);}
		}
		return (usr);
	}

	/**
	 * Vrati pouzivatela so zadanym emailom (prveho co najde)
	 * @param email
	 * @return
	 */
	public static UserDetails getUserByEmail(String email) {
		return getUserByEmail(email, 0);
	}

	/**
	 * Returns all users matching the email in the current user domain scope.
	 * @param email email address to look up
	 * @return matching users, or an empty list if no account matches
	 * @throws IllegalStateException if the lookup fails
	 */
	public static List<UserDetails> getUsersByEmail(String email) {
		String sql = "SELECT * FROM users WHERE " + DB.fixAiCiCol("email") + "=?" + getDomainIdSqlWhere(true);
		try (Connection connection = DBPool.getConnection();
				PreparedStatement statement = connection.prepareStatement(sql)) {
			statement.setString(1, DB.fixAiCiValue(email));
			try (ResultSet rs = statement.executeQuery()) {
				List<UserDetails> users = new ArrayList<>();
				while (rs.next()) {
					users.add(new UserDetails(rs));
				}
				return users;
			}
		} catch (Exception ex) {
			throw new IllegalStateException("Could not look up users by email", ex);
		}
	}

	/**
	 * Vrati pouzivatela so zadanym emailom (prveho co najde)
	 * @param email
	 * @return
	 */
	public static UserDetails getUserByEmail(String email, int cacheInSeconds) {
		return getUserByEmail(email, false, cacheInSeconds);
	}

	/**
	 * Vrati pouzivatela so zadanym emailom (prveho co najde), ak je parameter newest true, tak vrati najnovsieho usera s danym emailom
	 * @param email
	 * @param newest
	 * @param cacheInSeconds
	 * @return
	 */
	public static UserDetails getUserByEmail(String email, boolean newest, int cacheInSeconds)
	{
		Integer domainId = null;
		String cacheKey = null;
		if (cacheInSeconds > 0) {
			domainId = getUserDomainFilter();
			cacheKey = "user-email-" + (domainId == null ? "shared" : domainId) + "-" + newest + "-" + email;
			Cache cache = Cache.getInstance();
			Integer userId = (Integer) cache.getObject(cacheKey);
			if (userId != null) {
				UserDetails user = getUserInDomain((CachedUser) cache.getObject(EMAIL_USER_CACHE_KEY + userId), domainId);
				if (user != null && email != null && email.equalsIgnoreCase(user.getEmail())) return user;
			}
		}

		UserDetails usr = null;
		java.sql.Connection db_conn = null;
		java.sql.PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{

			db_conn = DBPool.getConnectionReadUncommited();

			String sql = "SELECT * FROM users WHERE "+DB.fixAiCiCol("email")+"=?"+UsersDB.getDomainIdSqlWhere(true);
			if (newest) {
				// Maybe we want newest user with specific email (especially for campaign where one email can be shared with more users - then we want the newest one)
				sql += " ORDER BY reg_date DESC";
			}
			ps = db_conn.prepareStatement(sql);

			ps.setString(1, DB.fixAiCiValue(email));
			rs = ps.executeQuery();

			if (rs.next())
			{
				usr = new UserDetails();
				fillUserDetails(usr, rs);
			}

			rs.close();
			ps.close();
			db_conn.close();
			db_conn = null;
			rs = null;
			ps = null;
		}
		catch (Exception ex){sk.iway.iwcm.Logger.error(ex);}
		finally{
			try{
				if (rs != null) rs.close();
				if (ps != null) ps.close();
				if (db_conn != null) db_conn.close();
			}catch (Exception e) {sk.iway.iwcm.Logger.error(e);}
		}

		if (cacheInSeconds > 0 && usr != null) {
			// Keep the caller's TTL and allow eviction by ID without populating the long-lived ID cache.
			Cache cache = Cache.getInstance();
			cache.setObjectSeconds(EMAIL_USER_CACHE_KEY + usr.getUserId(), new CachedUser(domainId, usr), cacheInSeconds);
			cache.setObjectSeconds(cacheKey, usr.getUserId(), cacheInSeconds);
		}

		return (usr);
	}

	/**
	 * Ziska ID uzivatela z emailu, ak uzivatel s takym emailom neexistuje vrati <code>null</code>
	 * @param email
	 * @return
	 */
	public static Integer getUserIdByEmail(String email)
	{
		UserDetails user = getUserByEmail(email);
		return (user!=null ? user.getUserId() : null);
	}

	/**
	 * Ziska ID uzivatela z loginu, ak uzivatel s takym loginom neexistuje vrati <code>null</code>
	 * @param login
	 * @return
	 */
	public static Integer getUserIdByLogin(String login)
	{
		UserDetails user = getUser(login);
		return (user!=null ? user.getUserId() : null);
	}

	public static List<UserGroupDetails> getNewsletterGroups(boolean simple)
	{
		return UserGroupsDB.getInstance().getUserGroups().stream()
				.filter(group -> group.getUserGroupType() == UserGroupDetails.TYPE_EMAIL && group.isAllowUserEdit()
						&& !group.isRequireApprove() && (!simple || group.isRequireEmailVerification()))
				.toList();
	}

	// Only replace groups managed by this form. Never restore access rights from a confirmation link.
	private static String newsletterGroups(UserDetails user, Collection<String> selected, boolean unsubscribe, boolean simple, boolean emailConfirmation)
	{
		Set<String> editable = new HashSet<>();
		for (UserGroupDetails group : getNewsletterGroups(simple))
		{
			String id = Integer.toString(group.getUserGroupId());
			if (!unsubscribe && !emailConfirmation && group.isRequireEmailVerification() && selected.contains(id)) return null;
			editable.add(id);
		}
		if ((!unsubscribe && selected.isEmpty()) || !editable.containsAll(selected)) return null;

		Set<String> result = new LinkedHashSet<>(Arrays.asList(Tools.getTokens(user.getUserGroupsIds(), ",")));
		result.removeAll(unsubscribe && !selected.isEmpty() ? selected : editable);
		if (!unsubscribe) result.addAll(selected);
		// Truncating a group ID in the database could assign a different group.
		String groups = String.join(",", result);
		return groups.length() <= 255 ? groups : null;
	}

	private static boolean isPendingSubscriber(UserDetails user)
	{
		return !user.isAuthorized() && !user.isAdmin() && Tools.isEmpty(user.getUserGroupsIds());
	}

	public static int subscribeEmail(UserDetails user, HttpServletRequest request, String emailBody, String emailSenderEmail, String emailSenderName, String emailSubject)
	{
		return subscribeEmail(user, request, emailBody, emailSenderEmail, emailSenderName, emailSubject, false);
	}

	public static int subscribeEmail(UserDetails user, HttpServletRequest request, String emailBody, String emailSenderEmail, String emailSenderName, String emailSubject, boolean simple)
	{
		return subscribeUnsubscribeEmail(user, request, emailBody, emailSenderEmail, emailSenderName, emailSubject, false, simple);
	}

	public static int unsubscribeEmail(UserDetails user, HttpServletRequest request, String emailBody, String emailSenderEmail, String emailSenderName, String emailSubject)
	{
		return subscribeUnsubscribeEmail(user, request, emailBody, emailSenderEmail, emailSenderName, emailSubject, true, false);
	}

	/**
	 * Prihlasenie / odhlasenie odberu distribucneho zoznamu
	 * @param user - informacie o prijemcovi
	 * @param request - request
	 * @param emailBody - text emailu, ktory sa posle
	 * @param emailSenderEmail - email odosielatela emailu
	 * @param emailSenderName - meno odosielatela emailu
	 * @param emailSubject - predmet emailu
	 * @param unsubscribe - ak je true, jedna sa o odhlasenie
	 * @return - >0 = OK
	 *           -1 = chyba pri praci s DB
	 *           -2 = chyba pri odosielani emailu
	 *           ine = neznama chyba
	 */
	private static int subscribeUnsubscribeEmail(UserDetails user, HttpServletRequest request, String emailBody, String emailSenderEmail, String emailSenderName, String emailSubject, boolean unsubscribe, boolean simple)
	{
		if (SpamProtection.canPost("dmail", emailBody, request)==false) return -1;

		int createdUserId;

		Identity loggedUser = UsersDB.getCurrentUser(request);
		//ak nesedi email, neberme prihlaseneho cloveka
		if (loggedUser!=null && loggedUser.getEmail().equals(user.getEmail())==false) loggedUser = null;

		//nacitaj udaje z request

		String sql;

		//kontrola udajov
		if (Tools.isEmail(user.getEmail())==false)
		{
			return(-1);
		}
		if (Tools.isEmpty(user.getFirstName()))
		{
			user.setFirstName(user.getEmail().substring(0, user.getEmail().indexOf('@')));
		}
		if (Tools.isEmpty(user.getLastName()))
		{
			user.setLastName(user.getEmail().substring(user.getEmail().indexOf('@')));
		}

		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			sql = "SELECT * FROM  users WHERE "+DB.fixAiCiCol("email")+"=?"+UsersDB.getDomainIdSqlWhere(true);
			if (loggedUser != null) sql = "SELECT * FROM  users WHERE user_id="+loggedUser.getUserId()+UsersDB.getDomainIdSqlWhere(true);

			String fullName = "";
			db_conn = DBPool.getConnection(request);
			ps = db_conn.prepareStatement(sql);
			if (loggedUser == null) ps.setString(1, DB.fixAiCiValue(user.getEmail()));
			rs = ps.executeQuery();
			//fullName = (title + " " + firstName + " " + lastName).trim();

			if (user.getTitle() != null && user.getTitle().length()>0)
			{
				fullName = user.getTitle() + " ";
			}
			if (user.getFirstName() != null && user.getFirstName().length()>0)
			{
				fullName += user.getFirstName() + " ";
			}
			if (user.getLastName() != null && user.getLastName().length()>0)
			{
				fullName += user.getLastName() + " ";
			}
			fullName = fullName.trim();

			boolean newUser = !rs.next();
			UserDetails subscriber = newUser ? new UserDetails() : new UserDetails(rs);
			if (!newUser && unsubscribe) fullName = DB.getFullName(rs, "title");
			rs.close();
			ps.close();

			emailBody = Tools.replace(emailBody, "!name!", fullName);

			String[] ids = request.getParameterValues(unsubscribe ? "unsubscribe_group_id" : "user_group_id");
			Set<String> selected = ids == null ? Set.of() : new LinkedHashSet<>(Arrays.asList(ids));
			String userGroups = newsletterGroups(subscriber, selected, unsubscribe, simple, emailBody != null);
			if (userGroups == null) return -1;

			if (newUser)
			{
				if (unsubscribe) return -3;
				if (loggedUser != null) return -1;

				// Only copy the public form fields. In particular, never pass a request userId to saveUser.
				subscriber.setEmail(user.getEmail());
				subscriber.setTitle(user.getTitle());
				subscriber.setFirstName(user.getFirstName());
				subscriber.setLastName(user.getLastName());
				subscriber.setLogin(getRandomLogin());
				subscriber.setPassword(Password.generateStringHash(10));
				subscriber.setAuthorized(emailBody == null);
				if (subscriber.isAuthorized()) subscriber.setUserGroupsIds(userGroups);
				if (!saveUser(subscriber)) return -1;
				Adminlog.add(Adminlog.TYPE_USER_INSERT, "subscribeUnsubscribe create new user, email="+user.getEmail(), -1, -1);
				if (emailBody == null) return subscriber.getUserId();
			}
			createdUserId = subscriber.getUserId();

			//netreba posielat konfirmacky email, rovno to userovi updatneme
			if (emailBody == null)
			{
				if (loggedUser == null || !loggedUser.getEmail().equals(subscriber.getEmail()) || !subscriber.isAuthorized()) return -1;
				if (!saveNewsletterGroups(db_conn, subscriber, userGroups, false, unsubscribe)) return -1;
				loggedUser.setUserGroupsIds(userGroups);
			}
			else
			{
				boolean resend = !newUser && !subscriber.isAuthorized();
				if (resend && (unsubscribe || !isPendingSubscriber(subscriber))) return -1;

				// N = first activation, E = existing account. S/F = simple/full form, U = unsubscribe.
				String action = unsubscribe ? "U" : simple ? "S" : "F";
				String hash = (subscriber.isAuthorized() ? "E" : "N") + action + Password.generateStringHash(30);
				// Unsubscribe all must also fit a NOT NULL column on Oracle.
				String requested = selected.isEmpty() ? "*" : String.join(",", selected);
				if (requested.length() > 255) return -1;

				// A retry can only replace an outstanding first confirmation, never create one for a disabled account.
				sql = resend
						? "UPDATE user_group_verify SET user_groups=?, hash=?, create_date=?, hostname=? WHERE user_id=? AND email=? AND verify_date IS NULL AND hash LIKE 'N%'"
						: "INSERT INTO user_group_verify (user_groups, hash, create_date, hostname, user_id, email) VALUES (?, ?, ?, ?, ?, ?)";
				ps = db_conn.prepareStatement(sql);
				ps.setString(1, requested);
				ps.setString(2, hash);
				ps.setTimestamp(3, new Timestamp(Tools.getNow()));
				ps.setString(4, Tools.getRemoteHost(request));
				ps.setInt(5, createdUserId);
				ps.setString(6, subscriber.getEmail());
				if (ps.executeUpdate() != 1) return -1;
				ps.close();

				//posli autorizacny email
				emailBody = Tools.replace(emailBody, "!HASH!", hash);
				boolean success = SendMail.send(emailSenderName, emailSenderEmail, subscriber.getEmail(), emailSubject, emailBody);
				if (success==false)
				{
					createdUserId = -2;
				}

				Adminlog.add(Adminlog.TYPE_USER_SAVE, "Newsletter confirmation requested, email="+subscriber.getEmail(), -1, -1);
			}

			rs = null;
			ps = null;
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
			return -1;
		}
		finally
		{
			try
			{
				if (db_conn!=null) db_conn.close();
				if (rs!=null) rs.close();
				if (ps!=null) ps.close();
			}
			catch (Exception ex2)
			{

			}
		}

		return(createdUserId);
	}

	private static boolean saveNewsletterGroups(Connection db, UserDetails user, String groups, boolean activate, boolean unsubscribe) throws SQLException
	{
		if (!activate && groups.equals(user.getUserGroupsIds())) return true;
		boolean lastGroup = unsubscribe && groups.isEmpty() && !user.isAdmin();
		String mode = Constants.getString("dmailUnsubscribeMode");
		boolean delete = lastGroup && "delete".equals(mode);
		String sql;
		if (delete) sql = "DELETE FROM users";
		else if (lastGroup) sql = "UPDATE users SET authorized=" + DB.getBooleanSql(false) + ("removeGroups".equals(mode) ? ", user_groups=''" : "");
		else sql = "UPDATE users SET user_groups=?" + (activate ? ", authorized=" + DB.getBooleanSql(true) : "");

		// Do not overwrite a concurrent change to the account or its access groups.
		sql += " WHERE user_id=? AND email=?" + getDomainIdSqlWhere(true);
		boolean emptyGroups = Tools.isEmpty(user.getUserGroupsIds());
		sql += emptyGroups ? " AND (user_groups IS NULL OR user_groups='')" : " AND user_groups=?";
		if (activate || lastGroup) sql += " AND is_admin=" + DB.getBooleanSql(false);
		sql += " AND authorized=" + DB.getBooleanSql(!activate);
		if (activate) sql += " AND authorize_hash IS NULL AND (field_e IS NULL OR field_e NOT LIKE ?)";

		try (PreparedStatement ps = db.prepareStatement(sql))
		{
			int i = 1;
			if (!lastGroup) ps.setString(i++, groups);
			ps.setInt(i++, user.getUserId());
			ps.setString(i++, user.getEmail());
			if (!emptyGroups) ps.setString(i++, user.getUserGroupsIds());
			if (activate) ps.setString(i, RegUserAction.REQUIRE_AUTHORIZATION_AFTER_VERIFICATION + "-%");
			if (ps.executeUpdate() != 1) return false;
		}
		if (delete) PasswordsHistoryDB.getInstance().deleteAllByUserId(user.getUserId());
		removeUserFromCache(user.getUserId());
		Adminlog.add(delete ? Adminlog.TYPE_USER_DELETE : Adminlog.TYPE_USER_SAVE, "Newsletter update, login="+user.getLogin()+" email="+user.getEmail(), user.getUserId(), -1);
		return true;
	}

	public static UserDetails authorizeEmail(HttpServletRequest request, String hash)
	{
		// Legacy links contain an untrusted account ID and a snapshot of all groups.
		if (hash == null || !hash.matches("([NE][SF]|EU)[A-Z]{30}")) return null;
		boolean activate = hash.startsWith("N");
		boolean simple = hash.charAt(1) == 'S';
		boolean unsubscribe = hash.startsWith("EU");

		UserDetails user = null;
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			db_conn = DBPool.getConnection(request);
			ps = db_conn.prepareStatement("SELECT * FROM user_group_verify WHERE hash=? AND verify_date IS NULL");
			ps.setString(1, hash);
			rs = ps.executeQuery();
			if (!rs.next() || !hash.equals(rs.getString("hash"))) return null;
			int verifyId = rs.getInt("verify_id");
			int userId = rs.getInt("user_id");
			String email = DB.getDbString(rs, "email");
			String requested = rs.getString("user_groups");
			rs.close();
			ps.close();

			user = getUser(userId);
			if (user == null || !user.getEmail().equals(email) || Tools.isEmpty(requested)) return null;
			if (activate && !isPendingSubscriber(user)) return null;
			if (!activate && !user.isAuthorized()) return null;

			List<String> selected = unsubscribe && "*".equals(requested) ? List.of() : Arrays.asList(requested.split(",", -1));
			String groups = newsletterGroups(user, selected, unsubscribe, simple, true);
			if (groups == null) return null;

			// Only the first request to claim the link may change the account.
			ps = db_conn.prepareStatement("UPDATE user_group_verify SET verify_date=?, hostname=? WHERE verify_id=? AND hash=? AND verify_date IS NULL");
			SimpleQuery.bindParameters(ps, new Timestamp(Tools.getNow()), Tools.getRemoteHost(request), verifyId, hash);
			if (ps.executeUpdate() != 1) return null;
			ps.close();

			if (!saveNewsletterGroups(db_conn, user, groups, activate, unsubscribe)) return null;
			if (unsubscribe && groups.isEmpty() && !EmailDB.addUnsubscribedEmail(user.getEmail())) return null;
			if (!unsubscribe && !EmailDB.deleteUnsubscribedEmail(user.getEmail())) return null;
			user.setUserGroupsIds(groups);
			if (activate) user.setAuthorized(true);

			rs = null;
			ps = null;
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
			user = null;
		}
		finally
		{
			try
			{
				if (db_conn!=null) db_conn.close();
				if (rs!=null) rs.close();
				if (ps!=null) ps.close();
			}
			catch (Exception ex2)
			{

			}
		}

		return(user);
	}

	/**
	 * Deprecated, use UserChangePasswordService.sendPassword
	 * @param request
	 * @param login
	 * @return
	 * @deprecated UserChangePasswordService.sendPassword
	 */
	@Deprecated
	public static boolean sendPassword(HttpServletRequest request, String login)
	{
		return UserChangePasswordService.sendPassword(request, login);
	}

	/**
	 * Deprecated, use UserChangePasswordService.sendPassword
	 * @param request
	 * @param login
	 * @param emailParams
	 * @return
	 * @deprecated UserChangePasswordService.sendPassword
	 */
	@Deprecated
	public static boolean sendPassword(HttpServletRequest request, String login, String emailParams) {
		if (Tools.isNotEmpty(emailParams)) return sendPassword(request, emailParams);
		return sendPassword(request, login);
	}

	/**
	 * Vymaze z DB pozadovaneho usera
	 * @param userId
	 * @return
	 */
    public static String deleteUser(int userId)
    {
        return deleteUser(userId,null);
    }

	public static String deleteUser(int userId, String descriptionPrefix)
	{
		UserDetails user = null;
		try
		{
		    if(descriptionPrefix == null)
                descriptionPrefix = "";
			user = UsersDB.getUser(userId);
			boolean splitUsers = UserDetailsService.isUsersSplitByDomain();
			if (splitUsers && user == null) return "error";
			if (user != null)	Adminlog.add(Adminlog.TYPE_USER_DELETE, descriptionPrefix+"Delete user login="+user.getLogin()+" name="+user.getFullName()+" email="+user.getEmail()+" groups="+user.getUserGroupsIds(), userId, -1);
			else Adminlog.add(Adminlog.TYPE_USER_DELETE, descriptionPrefix+"Delete user "+userId, userId, -1);

			Connection con = DBPool.getConnection();
			String sql = "DELETE FROM  users WHERE user_id=?"+UsersDB.getDomainIdSqlWhere(true);
			PreparedStatement ps = con.prepareStatement(sql);
			ps.setInt(1, userId);
			int deleted = ps.executeUpdate();
			ps.close();

			// The related tables below have no domain filter of their own.
			if (splitUsers && deleted == 0) {
				con.close();
				return "error";
			}

			ps = con.prepareStatement("DELETE FROM groups_approve WHERE user_id=?");
			ps.setInt(1, userId);
			ps.execute();
			ps.close();

			ps = con.prepareStatement("DELETE FROM user_disabled_items WHERE user_id=?");
			ps.setInt(1, userId);
			ps.execute();
			ps.close();

			ps = con.prepareStatement("DELETE FROM users_in_perm_groups WHERE user_id=?");
			ps.setInt(1, userId);
			ps.execute();
			ps.close();

			con.close();

				PasswordsHistoryDB.getInstance().deleteAllByUserId(userId);

				UsersDB.removeUserFromCache(userId);
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}

		//trigger po zmene udajov pouzivatela - podobne ako u usrLogon
		if ( Tools.isNotEmpty(Constants.getString("userAfterDeleteMethod") ))
		{
			try
			{
				String saveMethod = Constants.getString("userAfterDeleteMethod");
				String clazzName = saveMethod.substring( 0, saveMethod.lastIndexOf('.'));
				String methodName = saveMethod.substring( clazzName.length() +1 );
				Class<?> clazz = Class.forName(clazzName);
				boolean skipWithoutRequest = false;
				try
				{
					Method method = clazz.getMethod(methodName, HttpServletRequest.class, UserDetails.class, UserDetails.class);
					method.invoke(null, null/*request nemam*/, user,null);
					skipWithoutRequest=true;
				}
				catch (NoSuchMethodException nsme) {/*do nothing*/}
				if (!skipWithoutRequest)
				{
					Method method = clazz.getMethod(methodName, UserDetails.class, UserDetails.class);
					method.invoke(null, user,null);
				}

			}
			catch (Exception e)
			{
				sk.iway.iwcm.Logger.error(e);
			}
		}
		return ("success");
	}

	/**
	 * Ulozenie pouzivatela do DB
	 * @param user
	 * @return
	 */
	public static boolean saveUser(UserDetails user)
	{
		UserDetails oldUser = UsersDB.getUser(user.getLogin());
		boolean splitUsers = UserDetailsService.isUsersSplitByDomain();
		boolean newUser = user.getUserId() < 1;
		boolean saveOK = false;

		Connection db_conn = null;
		PreparedStatement ps = null;

		if (oldUser != null)
		{
			logChanges(oldUser, user);
		}

		try
		{
			db_conn = DBPool.getConnection();

			String sql = "INSERT INTO  users (title, first_name, last_name, login, is_admin, user_groups, authorized," +
							" company, adress, PSC, country, email, phone, editable_groups, " +
							" city, editable_pages, writable_folders, reg_date,"+
							" field_a, field_b, field_c, field_d, field_e, " +
							" date_of_birth, sex_male, photo, signature, forum_rank, rating_rank, fax, "+
							" delivery_city, delivery_company, delivery_country, delivery_first_name, delivery_last_name," +
							" delivery_phone, delivery_psc, delivery_adress, position, parent_id, allow_login_start, allow_login_end, domain_id) " +
							" VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 0, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

			if (!newUser)
			{
				sql = "UPDATE  users SET title=?, first_name=?, last_name=?, login=?, is_admin=?, user_groups=?, authorized=?," +
				" company=?, adress=?, PSC=?, country=?, email=?, phone=?, editable_groups=?, " +
				" city=?, editable_pages=?, writable_folders=?, reg_date=?,"+
				" field_a=?, field_b=?, field_c=?, field_d=?, field_e=?, " +
				" date_of_birth=?, sex_male=?, photo=?, signature=?, fax=?, " +
				" delivery_city=?, delivery_company=?, delivery_country=?, delivery_first_name=?, delivery_last_name=?, "+
				" delivery_phone=?, delivery_psc=?, delivery_adress=?, position=?, parent_id=?, allow_login_start=?, allow_login_end=?" +
				" WHERE user_id=?"+UsersDB.getDomainIdSqlWhere(true);
			}

			int i=1;
			ps = newUser ? db_conn.prepareStatement(sql, new String[] {"user_id"}) : db_conn.prepareStatement(sql);
			ps.setString(i++, DB.prepareString(user.getTitle(), 16));
			ps.setString(i++, user.getFirstName());
			ps.setString(i++, user.getLastName());
			ps.setString(i++, user.getLogin());
			ps.setBoolean(i++, user.isAdmin());
			String userGroups = user.getUserGroupsIds();
			if (userGroups==null)
			{
				ps.setNull(i++, java.sql.Types.VARCHAR);
			}
			else
			{
				//ochrana pred duplicitami
				String newUserGroups = null;
				String[] ugArr = userGroups.split(",");
				for (String ug : ugArr)
				{
					if (newUserGroups == null) newUserGroups = ug;
					else if ((","+newUserGroups+",").indexOf(","+ug+",")==-1) newUserGroups = newUserGroups + "," + ug; //NOSONAR
				}
				ps.setString(i++, newUserGroups);
			}

			ps.setBoolean(i++, user.isAuthorized());
			ps.setString(i++, user.getCompany());
			ps.setString(i++, user.getAdress());
			ps.setString(i++, user.getPSC());
			ps.setString(i++, user.getCountry());
			ps.setString(i++, user.getEmail());
			ps.setString(i++, user.getPhone());

			String editableGroups = user.getEditableGroups();
			//ochrana pred duplicitami
			String newEditableGroups = null;
			if (Tools.isNotEmpty(editableGroups))
			{
				String[] ugArr = editableGroups.split(",");
				for (String ug : ugArr)
				{
					if (newEditableGroups == null) newEditableGroups = ug;
					else if ((","+newEditableGroups+",").indexOf(","+ug+",")==-1) newEditableGroups = newEditableGroups + "," + ug; //NOSONAR
				}
			}

			ps.setString(i++, newEditableGroups);

			ps.setString(i++, user.getCity());
			ps.setString(i++, user.getEditablePages());
			ps.setString(i++, user.getWritableFolders());

			if (user.getRegDate() > 1000 && user.getUserId() > 0)
			{
				ps.setTimestamp(i++, new Timestamp(user.getRegDate()));
			}
			else
			{
				ps.setTimestamp(i++, new Timestamp(Tools.getNow()));
			}

			ps.setString(i++, user.getFieldA());
			ps.setString(i++, user.getFieldB());
			ps.setString(i++, user.getFieldC());
			ps.setString(i++, user.getFieldD());
			ps.setString(i++, user.getFieldE());

			//	ps.setTimestamp(i++, new Timestamp(DB.getTimestamp(user.getDateOfBirth(), null)));
			long t = DB.getTimestamp(user.getDateOfBirth(), null);
			if (Tools.isEmpty(user.getDateOfBirth()) || t == 0)
			{
				ps.setNull(i++, Types.TIMESTAMP);
			}
			else
			{
				ps.setTimestamp(i++, new Timestamp(t));
			}

			ps.setBoolean(i++, user.isSexMale());
			ps.setString(i++, user.getPhoto());
			ps.setString(i++,  Html2Text.html2text(user.getSignature()));

			ps.setString(i++, user.getFaxId());
			ps.setString(i++, user.getDeliveryCity());
			ps.setString(i++, user.getDeliveryCompany());
			ps.setString(i++, user.getDeliveryCountry());
			ps.setString(i++, user.getDeliveryFirstName());
			ps.setString(i++, user.getDeliveryLastName());
			ps.setString(i++, user.getDeliveryPhone());
			ps.setString(i++, user.getDeliveryPsc());
			ps.setString(i++, user.getDeliveryAdress());
			ps.setString(i++, user.getPositionId());
			ps.setInt(i++, user.getParentId());

			if (Tools.isNotEmpty(user.getAllowLoginStart())) ps.setTimestamp(i++, new Timestamp(DB.getTimestamp(user.getAllowLoginStart())));
			else ps.setNull(i++, Types.TIMESTAMP);
			if (Tools.isNotEmpty(user.getAllowLoginEnd())) ps.setTimestamp(i++, new Timestamp(DB.getTimestamp(user.getAllowLoginEnd())));
			else ps.setNull(i++, Types.TIMESTAMP);

			if (newUser) ps.setInt(i++, CloudToolsForCore.getUserDomainId());
			else ps.setInt(i++, user.getUserId());

			if (newUser) db_conn.setAutoCommit(false);
			try
			{
				int affected = ps.executeUpdate();
				if (newUser)
				{
					if (affected != 1) throw new SQLException("Expected to insert one user");
					int userId;
					try (ResultSet keys = ps.getGeneratedKeys())
					{
						userId = keys.next() ? keys.getInt(1) : 0;
					}
					if (userId < 1) throw new SQLException("No user_id returned for the inserted user");
					db_conn.commit();
					user.setUserId(userId);
				}
				else if (splitUsers && affected == 0)
				{
					// With useAffectedRows=true, MariaDB also returns zero for an unchanged profile.
					// Verify the account's domain before saving the password and settings separately.
					try (PreparedStatement check = db_conn.prepareStatement("SELECT 1 FROM users WHERE user_id=?" + getDomainIdSqlWhere(true)))
					{
						check.setInt(1, user.getUserId());
						try (ResultSet result = check.executeQuery())
						{
							if (!result.next()) return false;
						}
					}
				}
			}
			catch (Exception ex2)
			{
				if (newUser)
				{
					db_conn.rollback();
					throw ex2;
				}
				sk.iway.iwcm.Logger.error(ex2);
				return false;
			}
			ps.close();
			ps = null;

			db_conn.close();
			db_conn = null;

			if (user.isSettingsDontSave()==false && user.getSettings()!=null && user.getSettingsNotLoad().size()>0)
			{
				setSettings(user.getUserId(), user.getSettings());
			}
			//reset hodnoty
			user.setSettingsDontSave(false);

			//save password if it's changed
			if (Tools.isNotEmpty(user.getPassword()) && UserTools.PASS_UNCHANGED.equals(user.getPassword())==false) {
				saveOK = UserDetailsService.savePassword(user.getPassword(), user.getUserId());
			}
			else saveOK = true;
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
			if (newUser && user.getUserId() < 1) return false;
		}
		finally
		{
			try
			{
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
			}
		}

		//trigger po zmene udajov pouzivatela - podobne ako u usrLogon
		if (saveOK && Tools.isNotEmpty(Constants.getString("userAfterSaveMethod")))
		{
			try
			{
				String saveMethod = Constants.getString("userAfterSaveMethod");
				String clazzName = saveMethod.substring( 0, saveMethod.lastIndexOf('.'));
				String methodName = saveMethod.substring( clazzName.length() +1 );
				Class<?> clazz = Class.forName(clazzName);
				boolean skipWithoutRequest = false;
				try
				{
					Method method = clazz.getMethod(methodName, HttpServletRequest.class, UserDetails.class, UserDetails.class);
					method.invoke(null, null/*request nemam*/, oldUser,UsersDB.getUser( user.getLogin() ));
					skipWithoutRequest=true;
				}
				catch (NoSuchMethodException nsme) {/*do nothing*/}
				if (!skipWithoutRequest)
				{
					Method method = clazz.getMethod(methodName, UserDetails.class, UserDetails.class);
					method.invoke(null, oldUser,UsersDB.getUser( user.getLogin() ));
				}

			}
			catch (Exception e)
			{
				sk.iway.iwcm.Logger.error(e);
			}
		}

		UsersDB.removeUserFromCache(user.getUserId());

		return(saveOK);
	}

	static void logChanges(UserDetails oldUser, UserDetails user)
	{
		BeanDiff diff = new BeanDiff().setNew(user).setOriginal(oldUser).blacklist("password", "salt", "settingsDontSave", "lastLogon");
		if (diff.diff().size() == 0)
			return;
		StringBuilder message = new StringBuilder().append(user.getLogin()).append('\n').append(new BeanDiffPrinter(diff));
		Adminlog.add(Adminlog.TYPE_USER_UPDATE, message.toString(), user.getUserId(), -1);
	}

	/**
	 * Vygeneruje a nastavi do DB authorize_hash
	 * @param userId
	 * @return
	 */
	public static String getGenerateAuthorizeHash(int userId)
	{
		return getGenerateAuthorizeHash(userId, false);
	}

	public static String getGenerateAuthorizeHash(int userId, boolean requireAdminApproval)
	{
		String hash = requireAdminApproval ? ADMIN_APPROVAL_HASH_PREFIX + Password.generatePassword(31) : Password.generatePassword(32);
		String sql = "UPDATE users SET authorize_hash=? WHERE user_id=?" + getDomainIdSqlWhere(true);
		try (Connection connection = DBPool.getConnection(); PreparedStatement ps = connection.prepareStatement(sql))
		{
			ps.setString(1, hash);
			ps.setInt(2, userId);
			return ps.executeUpdate() == 1 ? hash : null;
		}
		catch (Exception ex)
		{
			Logger.error(ex);
			return null;
		}
	}

	/** Activate only accounts for which confirmation of the email is sufficient. */
	public static boolean checkHast(int userId, String hash)
	{
		// Older registrations could receive an ordinary activation link even when a group required
		// admin approval. Check the stored group IDs in the same update so those links cannot bypass approval.
		String sql = "UPDATE users SET authorized=?, authorize_hash=NULL WHERE user_id=? AND authorize_hash=?"
				+ " AND authorize_hash NOT LIKE ? AND (field_e IS NULL OR field_e NOT LIKE ?)"
				+ " AND NOT EXISTS (SELECT 1 FROM user_groups ug WHERE ug.require_approve=" + DB.getBooleanSql(true)
				+ " AND ug.allow_user_edit=" + DB.getBooleanSql(true)
				+ " AND CONCAT(CONCAT(',', users.user_groups), ',') LIKE CONCAT(CONCAT('%,', ug.user_group_id), ',%'))"
				+ getDomainIdSqlWhere(true);
		try (Connection connection = DBPool.getConnection(); PreparedStatement ps = connection.prepareStatement(sql))
		{
			ps.setBoolean(1, true);
			ps.setInt(2, userId);
			ps.setString(3, hash);
			ps.setString(4, ADMIN_APPROVAL_HASH_PREFIX + "%");
			ps.setString(5, RegUserAction.REQUIRE_AUTHORIZATION_AFTER_VERIFICATION + "-%");
			return ps.executeUpdate() == 1;
		}
		catch (Exception ex)
		{
			Logger.error(ex);
			return false;
		}
	}

	/** Consume a verification link without activating the account. Only the winning update may notify the approver. */
	public static boolean consumeAdminApprovalHash(int userId, String hash, String approvalField)
	{
		String sql = "UPDATE users SET authorize_hash=NULL WHERE user_id=? AND authorize_hash=? AND field_e=? AND authorized=?"
				+ getDomainIdSqlWhere(true);
		try (Connection connection = DBPool.getConnection(); PreparedStatement ps = connection.prepareStatement(sql))
		{
			ps.setInt(1, userId);
			ps.setString(2, hash);
			ps.setString(3, approvalField);
			ps.setBoolean(4, false);
			return ps.executeUpdate() == 1;
		}
		catch (Exception ex)
		{
			Logger.error(ex);
			return false;
		}
	}

	public static boolean checkHash(int userId, String hash) {
			boolean result = false;

			Connection db_conn = null;
			PreparedStatement ps = null;
			ResultSet rs = null;
			try {

				db_conn = DBPool.getConnection();
				ps = db_conn.prepareStatement("SELECT * FROM  users WHERE authorize_hash=? AND user_id=?" + UsersDB.getDomainIdSqlWhere(true));
				ps.setString(1, hash);
				ps.setInt(2, userId);
				rs = ps.executeQuery();
				if (rs.next()) {
					result = true;
				}
			} catch (Exception e) {
				sk.iway.iwcm.Logger.error(e);
			} finally {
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
				}
			}
			return result;
	}

	public static List<UserDetails> getUsers(SelectionFilter<UserDetails> filter)
	{
		List<UserDetails> users = getUsers();
		List<UserDetails> passingUsers = new ArrayList<>();

		for (UserDetails userDetails : users)
			if( filter.fullfilsConditions(userDetails) )
				passingUsers.add(userDetails);
		return passingUsers;
	}

	/**
	 * Vrati zoznam vsetkych pouzivatelov v DB
	 * @return zoznam vsetkych uzivatelov
	 */
	public static List<UserDetails> getUsers()
	{
		List<UserDetails> users=new ArrayList<>();
		java.sql.Connection db_conn = null;
		java.sql.PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{

			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT * FROM  users WHERE "+UsersDB.getDomainIdSqlWhere(false)+" ORDER BY last_name, first_name");
			rs = ps.executeQuery();
			UserDetails usr;

			while (rs.next())
			{
				usr = new UserDetails(rs);
				users.add(usr);
			}
			rs.close();
			ps.close();
			db_conn.close();
			db_conn = null;
			rs = null;
			ps = null;
		}
		catch (Exception ex){sk.iway.iwcm.Logger.error(ex);}
		finally{
			try{
				if (rs != null) rs.close();
				if (ps != null) ps.close();
				if (db_conn != null) db_conn.close();
			}catch (Exception e) {sk.iway.iwcm.Logger.error(e);}
		}
		return users;
	}

	/** autorizuje uzivatela
	 * @param userId
	 */
	public static void authorizeUser(int userId)
	{

		try
		{

			java.sql.Connection db_conn = DBPool.getConnection();
			java.sql.PreparedStatement ps = db_conn.prepareStatement("UPDATE  users SET authorized = "+DB.getBooleanSql(true)+" WHERE user_id = ?"+UsersDB.getDomainIdSqlWhere(true));
			ps.setInt(1, userId);
			ps.executeUpdate();
			ps.close();
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
	}

	/**
	 * Vrati zoznam vsetkych adminov
	 * @return zoznam vsetkych adminov
	 */
	public static List<UserDetails> getAdmins()
	{
		List<UserDetails> admins=new ArrayList<>();
		java.sql.Connection db_conn = null;
		java.sql.PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{

			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT * FROM  users WHERE is_admin = "+DB.getBooleanSql(true)+" "+UsersDB.getDomainIdSqlWhere(true)+" ORDER BY last_name, first_name");
			rs = ps.executeQuery();
			UserDetails usr;

			while (rs.next())
			{
				usr = new UserDetails(rs);
				admins.add(usr);
			}
			rs.close();
			ps.close();
			db_conn.close();
			db_conn = null;
			rs = null;
			ps = null;
		}
		catch (Exception ex){sk.iway.iwcm.Logger.error(ex);}
		finally{
			try{
				if (rs != null) rs.close();
				if (ps != null) ps.close();
				if (db_conn != null) db_conn.close();
			}catch (Exception e) {sk.iway.iwcm.Logger.error(e);}
		}
		return admins;
	}

	/**
	 * @return UserGroupVerify pre usera
	 */
	public static UserGroupVerify getUserGroupVerify(int userId)
	{
		UserGroupVerify ugv=null;
		java.sql.Connection db_conn = null;
		java.sql.PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT * FROM user_group_verify WHERE user_id = ? AND verify_date IS NOT NULL ORDER BY verify_date DESC"); //NOSONAR
			ps.setInt(1, userId);
			rs = ps.executeQuery();

			if (rs.next())
			{
				ugv = new UserGroupVerify();
				ugv.setCreateDate(rs.getTimestamp("create_date"));
				ugv.setEmail(rs.getString("user_id"));
				ugv.setHash(rs.getString("hash"));
				ugv.setHostname(rs.getString("hostname"));
				ugv.setId(rs.getInt("user_id"));
				ugv.setUserGroups(rs.getString("user_groups"));
				ugv.setUserId(rs.getInt("user_id"));
				ugv.setVerifyDate(rs.getTimestamp("verify_date"));
			}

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
		return ugv;
	}

	/**
	 * Prida zadanemu pouzivatelovi nove user skupiny
	 * @param usr
	 * @param groupsParams
	 */
	public static void addUserGroups(UserDetails usr, String[] groupsParams)
	{
		if (groupsParams==null || groupsParams.length<1) return;

		String newUserGroups = usr.getUserGroupsIds();
		if (newUserGroups==null) newUserGroups = "";
		for (int i=0; i<groupsParams.length; i++)
		{
			int groupId = Tools.getIntValue(groupsParams[i], -1);
			if (groupId < 1) continue;
			if ((","+newUserGroups+",").indexOf(","+groupId+",")==-1)
			{
				if (Tools.isEmpty(newUserGroups)) newUserGroups = Integer.toString(groupId);
				else newUserGroups += ","+groupId; //NOSONAR
			}
		}

		if (Tools.isNotEmpty(usr.getUserGroupsIds()) && usr.getUserGroupsIds().equals(newUserGroups)) return;

		if (Tools.isEmpty(newUserGroups)) newUserGroups = null;

		Connection db_conn = null;
		PreparedStatement ps = null;
		try
		{

			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("UPDATE  users SET user_groups=? WHERE user_id=?"+UsersDB.getDomainIdSqlWhere(true));
			ps.setString(1, newUserGroups);
			ps.setInt(2, usr.getUserId());
			ps.execute();
			ps.close();
			db_conn.close();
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
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
			}
		}
	}

	/**
	 * Ziska objekt aktualne prihlaseneho pouzivatela, alebo null
	 * @param session
	 * @return
	 */
	public static Identity getCurrentUser(HttpSession session)
	{
		if (session == null) return null;
		Identity user = (Identity)Tools.sessionGetAttribute(session, Constants.USER_KEY);
		return user;
	}

	/**
	 * Ziska objekt aktualne prihlaseneho pouzivatela, alebo null
	 * @param request
	 * @return
	 */
	public static Identity getCurrentUser(HttpServletRequest request)
	{
		if (request == null) return null;
		return getCurrentUser(request.getSession());
	}

	/**
	 * Ziska objekt aktualne prihlaseneho pouzivatela, alebo null
	 * @param context
	 * @return
	 */
	public static Identity getCurrentUser(ActionBeanContext context)
	{
		return getCurrentUser(context.getRequest().getSession());
	}

	/**
	 * Vrati nahodny 16 znakovy retazec pouzitelny pre vygenerovanie prihlasovacieho mena
	 * @return
	 */
	public static String getRandomLogin()
	{
		Calendar cal = Calendar.getInstance();
		String login = cal.get(Calendar.YEAR)+cal.get(Calendar.DAY_OF_YEAR)+cal.get(Calendar.HOUR_OF_DAY)+cal.get(Calendar.MINUTE)+Password.generatePassword(5);
		return login;
	}

	/**
	 * Vytvori login z mena a priezviska.
	 * Pre meno: Maros Urbanec
	 * Primarne vytvori login ako priezvisko.toLowerCase() - urbanec
	 * Ak existuje, skusi pridat prve pismeno z mena - urbanecm
	 * Ak existuje, skuska postupne loginy urbanecm1,urbanecm2,...
	 * az pokym nenajde cislo, pre ktore login este neexistuje.
	 *
	 * Vyhodi {@link IllegalArgumentException} ak su mu dodane prazdne parametre
	 *
	 */
	public static String generateNameLogin(String firstName,String lastName)
	{
		if(Tools.isEmpty(firstName) || Tools.isEmpty(lastName))
			throw new IllegalArgumentException("Nemozem vytvorit login - jeden z argumentov je null");

		String login = lastName.toLowerCase();
		boolean loginExists = getUser(login) != null;
		if (!loginExists)
			return login;
		login = login+lastName.toLowerCase().charAt(0);
		loginExists = getUser(login) != null;
		if (!loginExists)
			return login;
		String baseLogin = login;
		int loginCounter = 1;
		do
		{
			login = baseLogin+loginCounter;
			loginExists = getUser(login) != null;
			loginCounter++;
		}while(loginExists);
		return login;
	}

	/**
	 * Naplni SettingsBean z rs objektu
	 * @param settings
	 * @param rs
	 * @throws Exception
	 */
	public static void fillSettingsBean(SettingsBean settings, ResultSet rs) throws Exception
	{
		settings.setUserSettingsId(rs.getInt("user_settings_id"));
		settings.setUserId(rs.getInt("user_id"));
		settings.setSkey(DB.getDbString(rs, "skey"));
		settings.setSvalue1(DB.getDbString(rs, "svalue1"));
		settings.setSvalue2(DB.getDbString(rs, "svalue2"));
		settings.setSvalue3(DB.getDbString(rs, "svalue3"));
		settings.setSvalue4(DB.getDbString(rs, "svalue4"));
		settings.setSint1(rs.getInt("sint1"));
		settings.setSint2(rs.getInt("sint2"));
		settings.setSint3(rs.getInt("sint3"));
		settings.setSint4(rs.getInt("sint4"));
		settings.setSdate(rs.getTimestamp("sdate"));
	}

	/**
	 * Vrati nastavenia pouzivatela z tabulky user_settings
	 * @param userId
	 * @param countDown max pocet rekurzivnych volani pri neuspesnom nacitani settingsov
	 *
	 * @return
	 */
	public static Map<String, SettingsBean> getSettings(int userId, int countDown)
	{
		Map<String, SettingsBean> settings = new TreeMap<>();
		boolean success = false;
		countDown--;
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			db_conn = DBPool.getConnection();
			// MSSQL Deadlock repair
			//ps = db_conn.prepareStatement("SELECT * FROM user_settings WHERE user_id=?");
			ps = StatNewDB.prepareStatement(db_conn, "SELECT * FROM user_settings WHERE user_id=?");
			ps.setInt(1, userId);
			rs = ps.executeQuery();
			while (rs.next())
			{
				SettingsBean sb = new SettingsBean();
				fillSettingsBean(sb, rs);
				if (sb.getSkey()==null) continue;
				settings.put(sb.getSkey(), sb);
			}
			rs.close();
			ps.close();
			db_conn.close();
			rs = null;
			ps = null;
			db_conn = null;
			success = true;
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
			}
		}
		if (!success && countDown>0)
		{
			try
			{
				Thread.sleep(200);
			} catch (InterruptedException e)
			{
				sk.iway.iwcm.Logger.error(e);
			}
			settings = getSettings(userId, countDown);
		}
		return settings;
	}

	public static Map<String, SettingsBean> getSettings(int userId)
	{
		return getSettings(userId, 5);
	}
	/**
	 * Odfiltruje nastavenia podla nejakeho prefixu a usporiada podla nazvov
	 * @param prefix - mojeOdkazy
	 * @param allSettings
	 * @return vrati hodnoty ako mojeOdkazy@1, mojeOdkazy@2.. usporiadane podla cisla za znakom @
	 */
	public static List<SettingsBean> filterSettingsByPrefix(String prefix, Map<String, SettingsBean> allSettings)
	{
		List<SettingsBean> settings =new ArrayList<>();

		for (Entry<String, SettingsBean> entry : allSettings.entrySet())
		{
			SettingsBean sb = entry.getValue();
			if (sb==null || prefix==null || sb.getSkey()==null) continue;

			if (sb.getSkey().startsWith(prefix)) settings.add(sb);
		}

		//usporiadaj podla cisla za znakom @
		Collections.sort(settings,
			new Comparator<SettingsBean>()
			{
			@Override
				public int compare(SettingsBean o1, SettingsBean o2)
				{
					try
					{
						int i1 = o1.getSkey().indexOf('@');
						int i2 = o2.getSkey().indexOf('@');
						if (i1 > 0 && i2>0)
						{
							i1 = Tools.getIntValue(o1.getSkey().substring(i1+1), -1);
							i2 = Tools.getIntValue(o2.getSkey().substring(i2+1), -1);
							if (i1!=-1 && i2!=-1)
							{
								return i1-i2;
							}
						}
					}
					catch (Exception e)
					{
						sk.iway.iwcm.Logger.error(e);
					}

					return o1.getSkey().compareTo(o2.getSkey());
				}
			});

		return settings;
	}

	/**
	 * Ulozi nastavenie pouzivatela do databazy
	 * @param userId
	 * @param settings
	 * @return
	 */
	public static boolean setSettings(int userId, Map<String, SettingsBean> settings)
	{
		boolean saveOK = false;

		Connection db_conn = null;
		PreparedStatement ps = null;
		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("DELETE FROM user_settings WHERE user_id=?");
			ps.setInt(1, userId);
			ps.execute();
			ps.close();

			ps = db_conn.prepareStatement("INSERT INTO user_settings (user_id, skey, svalue1, svalue2, svalue3, svalue4, sint1, sint2, sint3, sint4, sdate) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
			int psIndex = 1;
			ps.setInt(psIndex++, userId);

			for (Entry<String, SettingsBean> entry : settings.entrySet())
			{
				try
				{
					SettingsBean sb = entry.getValue();
					if (sb == null || "-".equals(entry.getKey()) || "__delete".equals(sb.getSvalue1())) continue;
					sb.setSkey(entry.getKey());

					psIndex = 2;
					ps.setString(psIndex++, DB.prepareString(sb.getSkey(), 64));
					ps.setString(psIndex++, DB.prepareString(sb.getSvalue1(), 3000));
					ps.setString(psIndex++, DB.prepareString(sb.getSvalue2(), 255));
					ps.setString(psIndex++, DB.prepareString(sb.getSvalue3(), 255));
					ps.setString(psIndex++, DB.prepareString(sb.getSvalue4(), 255));
					ps.setInt(psIndex++, sb.getSint1());
					ps.setInt(psIndex++, sb.getSint2());
					ps.setInt(psIndex++, sb.getSint3());
					ps.setInt(psIndex++, sb.getSint4());
					ps.setTimestamp(psIndex++, sb.getSdate());
					ps.execute();
				}
				catch (Exception ex)
				{
					sk.iway.iwcm.Logger.error(ex);
				}
			}
			ps.close();
			ps.close();
			db_conn.close();
			ps = null;
			db_conn = null;

			saveOK = true;
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
		finally
		{
			try
			{
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
			}
		}

		return saveOK;
	}

	/**
	 * Ak mame indexovane nastavenia, napr. mojeOdkazy, tak prida novu hodnotu na zaciatok zoznamu a vsetky ostatne posunie o 1
	 * @param settings
	 * @param prefix
	 * @param sb
	 * @return
	 */
	public static boolean settingsInsertFirst(Map<String, SettingsBean> settings, String prefix, SettingsBean sb)
	{
		//najskor si ziskaj podla nastaveni
		List<SettingsBean> hodnoty = filterSettingsByPrefix(prefix, settings);
		//bhric: najprv vymazem povodne hodnoty zo settings, inak nastavali duplicity
		for(SettingsBean s: hodnoty)
			settings.remove(s.getSkey());
		hodnoty.add(0, sb);
		for (int i=0; i<hodnoty.size(); i++)
		{
			sb.setSkey(prefix+"@"+i);
			settings.put(sb.getSkey(), hodnoty.get(i));
		}

		return true;
	}

	public static void deleteApproveGroup(int userId,int groupId)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("DELETE FROM groups_approve WHERE user_id = ? AND group_id = ?");
			ps.setInt(1, userId);
			ps.setInt(2, groupId);
			ps.executeUpdate();
			ps.close();
			db_conn.close();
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
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
			}
		}
	}

	public static void addApproveGroup(int userId, int groupId, int mode)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		try
		{
			db_conn = DBPool.getConnection();

			//ochrana pred duplicitou
			ps = db_conn.prepareStatement("DELETE FROM groups_approve WHERE group_id=? AND user_id=? AND approve_mode=?");
			int parameterIndex = 1;
			ps.setInt(parameterIndex++, groupId);
			ps.setInt(parameterIndex++, userId);
			ps.setInt(parameterIndex++, mode);
			ps.execute();
			ps.close();

			ps = db_conn.prepareStatement("INSERT INTO groups_approve(group_id,user_id,approve_mode) VALUES" +
					"(?,?,?) ");
			parameterIndex = 1;
			ps.setInt(parameterIndex++, groupId);
			ps.setInt(parameterIndex++, userId);
			ps.setInt(parameterIndex++, mode);
			ps.execute();
			ps.close();
			db_conn.close();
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
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
			}
		}
	}

	public static int getApproveMode(int userId, int groupId)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT approve_mode FROM groups_approve WHERE group_id=? AND user_id=?");
			int parameterIndex = 1;
			ps.setInt(parameterIndex++, groupId);
			ps.setInt(parameterIndex++, userId);
			rs = ps.executeQuery();
			if (rs.next())
				return rs.getInt(1);
			ps.close();
			db_conn.close();
			rs.close();
			ps = null;
			db_conn = null;
			return -1;
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
			return -1;
		}
		finally
		{
			try
			{
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
				if (rs != null)
					rs.close();
			}
			catch (Exception ex2)
			{
			}
		}
	}


	/**
	 * Nastavi pouzivatelovi zakazane polozky/moduly
	 * @param user
	 */
	public static void setDisabledItems(Identity user)
	{
		if (InitServlet.isTypeCloud())
		{
			RequestBean rb = SetCharacterEncodingFilter.getCurrentRequestBean();
			CloudToolsForCore.setPermissions(user, rb);
			return;
		}

		loadDisabledItemsFromDB(user);
	}

	/**
	 * Prakticky private metoda pre nahratie dat z DB, je to takto spravene kvoli CloudTools a multiwebu a donahratiu prav
	 * @param user
	 */
	public static void loadDisabledItemsFromDB(Identity user)
	{
		loadDisabledItemsFromDB(user, true);
	}

	/**
	 * Read disabled items for user
	 * @param user
	 * @param alsoGroups - true to load perms from groups
	 */
	public static void loadDisabledItemsFromDB(Identity user, boolean alsoGroups)
	{
		//initialize disabledItemsTable so there will not be NPE when there is nothing disabled
		user.addDisabledItem("");

		//najskor nacitame zoznam prav podla skupin (tie nasledne implicitne povolime)
		Set<String> enabledItemsFromGroups = new HashSet<>();
		if (alsoGroups) {
			try
			{
				List<PermissionGroupBean> permissionGroups = UserGroupsDB.getPermissionGroupsFor(user.getUserId());
				for (PermissionGroupBean permGroup : permissionGroups)
				{
					for (String permission : permGroup.getPermissionNames())
					{
						enabledItemsFromGroups.add(permission);
					}
				}
			}
			catch (Exception e)
			{
				sk.iway.iwcm.Logger.error(e);
			}
		}

		//nacitame prava pre usera
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			db_conn = DBPool.getConnection();

			//user.setDisabledItems(DB.getDbString(db_result, "disabled_items"));
			ps = db_conn.prepareStatement("SELECT * FROM user_disabled_items WHERE user_id=?"); //NOSONAR
			ps.setInt(1, user.getUserId());
			rs = ps.executeQuery();
			while (rs.next())
			{
				String perm = DB.getDbString(rs, "item_name");
				if (enabledItemsFromGroups.contains(perm))
				{
					Logger.debug(UsersDB.class, "Enabling perm "+perm+" by group for user "+user.getLogin());
					continue;
				}

				user.addDisabledItem(perm);
			}
			rs.close();
			ps.close();

			//skontroluj moduly, ak sa nenachadzaju na disku, zadisabluj
			Modules.getInstance().disableModules(user);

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
			}
		}

	}


	@SuppressWarnings("unchecked")
	public static List<Number> getApproveGroups(int userId)
	{
		return DB.queryForList("SELECT group_id FROM groups_approve WHERE user_id=?", userId);
	}

	public static void clearApproveGroups(int userId)
	{
		for (Number groupId : getApproveGroups(userId))
			deleteApproveGroup(userId, groupId.intValue());
	}

	public static void disableItem(int userId,String whichItemToDisable)
	{
		DB.execute("INSERT INTO user_disabled_items(user_id,item_name) VALUES (?,?)", userId, whichItemToDisable);
	}

	public static void enableItem(int userId,String whichItemToEnable)
	{
		DB.execute("DELETE FROM user_disabled_items WHERE user_id = ? AND item_name = ?", userId, whichItemToEnable);
	}

	public static void addUserToPermissionGroup(int userId, int permId)
	{
		DB.execute("INSERT INTO users_in_perm_groups(user_id,perm_group_id) VALUES (?,?)", userId, permId);
	}

	public static void deleteUserFromPermissionGroup(int userId, int permId)
	{
		DB.execute("DELETE FROM users_in_perm_groups WHERE user_id = ? AND perm_group_id = ?", userId, permId);
	}

	public static boolean isFolderWritable(String writableFoldersParam,String folderParam)
	{
		String folder = folderParam;

		//jedna sa o IwcmDocGroupFsVolume kde su takto prenasane ID adresara/stranky, length<20 kvoli bezpecnosti
		if (folder != null && folder.length()<20 && (folder.startsWith("/group:") || folder.startsWith("/doc:"))) return true;

		if (FileBrowserTools.hasForbiddenSymbol(folder)) return false;

        // Planned files inherit permissions from their public destination.
        if (folder != null && folder.startsWith(PlannedAssetPaths.ROOT)) {
            int slash = folder.indexOf('/', PlannedAssetPaths.ROOT.length());
            if (slash <= PlannedAssetPaths.ROOT.length()) return false;
            folder = folder.substring(slash);
        }

		String writableFolders = writableFoldersParam;
        if (Tools.isEmpty(writableFolders) && Constants.getBoolean("fbrowserShowOnlyWritableFolders"))
        {
            writableFolders = Constants.getStringExecuteMacro("fbrowserDefaultWritableFolders");
        }

		if (folder == null || Tools.isEmpty(writableFolders))
		{
			return(!Constants.getBoolean("defaultDisableUpload"));
		}
		if ("*".equals(writableFolders)) return true;

		if (folder.endsWith("/")==false) folder = folder+"/";

		folder = Tools.replace(folder, "//", "/");

		StringTokenizer st = new StringTokenizer(writableFolders, "\n");
		String dir;
		while (st.hasMoreTokens())
		{
			dir = st.nextToken().trim();
			if (dir.length()>1 && (dir.endsWith("+") || dir.endsWith("*")))
			{
				if (dir.endsWith("/+") || dir.endsWith("/*")) dir = dir.substring(0, dir.length()-2);
				else dir = dir.substring(0, dir.length()-1);

				String recursiveDir = dir.endsWith("/") ? dir : dir + "/";
				if (folder.startsWith(recursiveDir))
				{
					return(true);
				}
			}
			else
			{
				if (dir.equals(folder))
				{
					return(true);
				}
			}
		}
		return(false);
	}

	/**
	 * Vrati zoznam userov ktori maju ako parent_id nastavene userId
	 * z parametra
	 * @param userId
	 * @return zoznam userov ktorum je userId parent, ak taky nie je tak vrati prazdny list
	 */
	public static List<UserDetails> getUsersByParentId(int userId)
	{
		List<UserDetails> users = new LinkedList<>();
		java.sql.Connection db_conn = null;
		java.sql.PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{

			db_conn = DBPool.getConnectionReadUncommited();

			StringBuilder sql = new StringBuilder("SELECT * FROM users");
			sql.append(" WHERE parent_id = ? AND authorized = ? "+UsersDB.getDomainIdSqlWhere(true)+" order by last_name ASC, first_name ASC");
			Logger.debug(UsersDB.class, "sql="+sql);

			ps = db_conn.prepareStatement(sql.toString());
			int parameterIndex = 1;
			ps.setInt(parameterIndex++, userId);
			ps.setBoolean(parameterIndex++, true);

			rs = ps.executeQuery();
			UserDetails usr;
			while (rs.next())
			{
				usr = new UserDetails(rs);
				users.add(usr);
			}
			rs.close();
			ps.close();
			db_conn.close();
			db_conn = null;
			rs = null;
			ps = null;
		}
		catch (Exception ex){sk.iway.iwcm.Logger.error(ex);}
		finally{
			try{
				if (rs != null) rs.close();
				if (ps != null) ps.close();
				if (db_conn != null) db_conn.close();
			}catch (Exception e) {sk.iway.iwcm.Logger.error(e);}
		}
		return (users);
	}

	/**
	 * Prefiltruje zoznam pouzivatelov cez meno skupiny
	 * @param users
	 * @param groupName
	 * @return zoznam pouzivatelv ktori patria do danej skupiny
	 */
	public static List<UserDetails> filterUserByGroupName(List<UserDetails> users, String groupName){
		List<UserDetails> filtered = new ArrayList<>(users.size());
		for(UserDetails usr : users){
			if(usr.isInUserGroup(groupName))
				filtered.add(usr);
		}
		return filtered;
	}

	/**
	 * Vrati zoznam userov ktori maju ako parent_id nastavene 0
	 * @return zoznam userov ktorum je 0 parent a maju prava na intranet
	 *  ak taky nie je tak vrati prazdny list
	 */
	public static List<UserDetails> getUsersWithoutParent()
	{
		return getUsersByParentId(0);
	}

	/**
	 * Kontroluje prava pouzivatela na admin cast a moduly, medzi perms je pouzity OR mod, zapisuje sa ako
	 * admin|editableGroupsNotEmpty
	 * Pozna aj specialne prava admin (kontrola na isAdmin) a editableGroupsNotEmpty (editableGroups nie je prazdne)
	 * @param user
	 * @param perms
	 * @return
	 */
	public static boolean checkUserPerms(Identity user, String perms)
	{
		if (user==null || user.getUserId()<1 || Tools.isEmpty(perms)) return false;

		String[] permsArray = Tools.getTokens(perms, "|", true);
		for (String perm : permsArray)
		{
			if ("admin".equalsIgnoreCase(perm) && user.isAdmin()) return true;
			if ("editableGroupsNotEmpty".equalsIgnoreCase(perm) &&  Tools.isNotEmpty(user.getEditableGroups())) return true;

			//standardne moduly
			if (user.isEnabledItem(perm)) return true;
		}

		return false;
	}

	/**
	 * Ziska zoznam pouzivatelov, ktori splnaju zadane podmienky
	 * @return
	 */
	public static List<UserDetails> getUsersByWhereSql(String whereSql)
	{
		List<UserDetails> users = new ArrayList<>();
		java.sql.Connection db_conn = null;
		java.sql.PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{

			db_conn = DBPool.getConnectionReadUncommited();

			StringBuilder sql = new StringBuilder("SELECT * FROM users");
			sql.append(" WHERE ");
			sql.append(UsersDB.getDomainIdSqlWhere(false));

			sql.append(" ").append(whereSql);


			sql.append(" ORDER BY last_name, first_name");

			Logger.debug(UsersDB.class, "sql="+sql);

			ps = db_conn.prepareStatement(sql.toString());
			rs = ps.executeQuery();
			UserDetails usr;
			while (rs.next())
			{

					usr = new UserDetails(rs);
					users.add(usr);

			}
			rs.close();
			ps.close();
			db_conn.close();
			db_conn = null;
			rs = null;
			ps = null;
		}
		catch (Exception ex){sk.iway.iwcm.Logger.error(ex);}
		finally{
			try{
				if (rs != null) rs.close();
				if (ps != null) ps.close();
				if (db_conn != null) db_conn.close();
			}catch (Exception e) {sk.iway.iwcm.Logger.error(e);}
		}
		return (users);
	}

	/**
	 * Ulozi schvalovanie pre webove adresare.
	 * @param userId
	 * @param approveGroups
	 * @return true ak sa vsetko podari ulozit
	 */
	public static boolean saveApproveGroups(int userId, Map<String, LabelValueDetails> approveGroups) {
		Connection con = DBPool.getConnection();
		PreparedStatement ps = null;
		try {
			ps = con.prepareStatement("DELETE FROM groups_approve WHERE user_id=?");
			ps.setInt(1, userId);
			ps.execute();
			ps.close();

			for (Map.Entry<String, LabelValueDetails> entry : approveGroups.entrySet()) {
				//String str = entry.getKey();
				LabelValueDetails lvd = entry.getValue();
				ps = con.prepareStatement("INSERT INTO groups_approve (group_id, user_id, approve_mode) VALUES (?, ?, ?)");
				ps.setInt(1, Tools.getIntValue(lvd.getValue(),-1));
				ps.setInt(2, userId);
				ps.setInt(3, Tools.getIntValue(lvd.getValue2(),-1));
				ps.execute();
				ps.close();
			}

			return true;
		} catch (Exception ex) {
			sk.iway.iwcm.Logger.error(ex);
		} finally {
			try {
				if (ps!=null) ps.close();
			} catch (Exception e) {
				sk.iway.iwcm.Logger.error(e);
			}
			try {
				con.close();
			} catch (Exception e) {
				sk.iway.iwcm.Logger.error(e);
			}
		}
		return false;
	}

    /**
     * Ulozi zakazane pravomoci do DB
     * @param userId
     * @param disabledItems retazec pravomoci oddeleny čiarkami (bez medzier)
     * @return true ak sa vsetko podari ulozit
     */
	public static boolean saveDisabledItems(int userId, String disabledItems) {
		Connection con = DBPool.getConnection();
		Logger.println(null,"setDisabledItems userid=" + userId);
		PreparedStatement ps = null;

		if (userId<1)
			return false;

		try {
			ps = con.prepareStatement("DELETE FROM user_disabled_items WHERE user_id=?");
			ps.setInt(1, userId);
			ps.execute();
			ps.close();
			for (String disabledItem : disabledItems.split(",")) {
				Logger.println(null, "setting: " + disabledItem);
				ps = con.prepareStatement("INSERT INTO user_disabled_items (user_id, item_name) VALUES (?, ?)");
				ps.setInt(1, userId);
				ps.setString(2, disabledItem);
				ps.execute();
				ps.close();
			}
		} catch (Exception ex) {
			sk.iway.iwcm.Logger.error(ex);
			return false;
		} finally {
			try {
				if (ps!=null) ps.close();
			} catch (Exception e) {
				sk.iway.iwcm.Logger.error(e);
			}
		}
		if (disabledItems!=null)
			Adminlog.add(Adminlog.TYPE_USER_UPDATE, "Current disabled items: "+disabledItems, userId, -1);
		return true;
	}

	private static Map<Integer, CachedUser> getUserCache()
	{
		Cache cache = Cache.getInstance();
		@SuppressWarnings("unchecked")
		Map<Integer, CachedUser> cachedUsers = (Map<Integer, CachedUser>)cache.getObject(CACHE_KEY);
		if (cachedUsers == null)
		{
			cachedUsers = new Hashtable<>();
			cache.setObject(CACHE_KEY, cachedUsers, 10*60);
		}

		return cachedUsers;
	}

	private static UserDetails getUserInDomain(CachedUser cached, Integer domainId)
	{
		return cached != null && Objects.equals(cached.domainId(), domainId) ? cached.user() : null;
	}

	public static UserDetails getUserCached(int userId)
	{
		Integer domainId = getUserDomainFilter();
		UserDetails user = getUserInDomain(getUserCache().get(userId), domainId);
		if (user == null)
		{
			user = UsersDB.getUser(userId);
			if (user != null) getUserCache().put(userId, new CachedUser(domainId, user));
		}

		return user;
	}

	public static void removeUserFromCache(int userId)
	{
		getUserCache().remove(userId);
		Cache.getInstance().removeObject(EMAIL_USER_CACHE_KEY + userId);

		UserDetailsService.removeUserFromCache((long)userId);
	}

	/**
	 * Get password_salt for user
	 * @param userId
	 * @return
	 */
	public static String getSalt(int userId) {
		String salt = (new SimpleQuery()).forString("SELECT password_salt FROM users WHERE user_id=?", userId);
		return salt;
	}

}
