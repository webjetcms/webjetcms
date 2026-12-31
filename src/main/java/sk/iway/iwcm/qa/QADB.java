package sk.iway.iwcm.qa;

import java.io.IOException;
import java.net.URI;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.codec.digest.DigestUtils;

import sk.iway.Password;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.LabelValueDetails;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PageLng;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.RedirectUrlTools;
import sk.iway.iwcm.common.UserTools;
import sk.iway.iwcm.components.qa.rest.QuestionsAnswersService;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.ShowDoc;
import sk.iway.iwcm.helpers.BeanDiff;
import sk.iway.iwcm.helpers.BeanDiffPrinter;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.captcha.Captcha;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverter;
import sk.iway.iwcm.system.spring.SpringUrlMapping;
import sk.iway.iwcm.system.stripes.CSRF;
import sk.iway.iwcm.tags.support.ResponseUtils;
import sk.iway.iwcm.users.UsersDB;

/**
 *  praca z databazou otazok a odpovedi
 *
 *@Title        magma-web
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2002
 *@author       $Author: jeeff $
 *@version      $Revision: 1.4 $
 *@created      Piatok, 2003, januďż˝r 17
 *@modified     $Date: 2004/02/25 22:09:55 $
 */
public class QADB
{
	public static final int ORDER_DATE = 1;
	public static final int ORDER_PRIORITY = 2;
	private static final String ADMIN_URL = "/apps/qa/admin/";

	protected QADB() {
		//utility class
	}

	public static List<QABean> getQAList(String groupName, boolean onlyForWeb, boolean ascending, HttpServletRequest request)
	{
		return(getQAList(groupName, onlyForWeb, ORDER_DATE, ascending, -1, -1, request));
	}


	public static List<QABean> getQAList(String groupName, boolean onlyForWeb, int orderType, boolean ascending, int startPage, int pageSize, HttpServletRequest request)
	{
		return(getQAList(groupName, onlyForWeb, orderType, ascending, startPage, pageSize, request, null, null));
	}

	public static List<QABean> getQAList(String groupName, boolean onlyForWeb, int orderType, boolean ascending, int startPage, int pageSize, HttpServletRequest request, String categoryName, String fullTextSearchString)
	{
		List<QABean> dataAll = getQAList(groupName, onlyForWeb, orderType, ascending, request, categoryName, fullTextSearchString);
		List<QABean> data = new ArrayList<>();

		//vyparsuj iba pozadovanu stranku
		if (pageSize > -1 && pageSize < 2)
		{
			pageSize = 2;
		}
		int start = (startPage - 1) * pageSize;

		Iterator<QABean> iter = dataAll.iterator();

		if (start > 0)
		{
			int i;
			for (i=0; i<start; i++)
			{
				if (iter.hasNext()) iter.next();
			}
		}

		int counter = 0;
		while (iter.hasNext())
		{
			QABean o = iter.next();
			counter++;
			if (pageSize > 1 && counter > pageSize)
			{
				break;
			}
			data.add(o);
		}

		return data;
	}

	public static List<QABean> getQAList(String groupName, boolean onlyForWeb, int orderType, boolean ascending, HttpServletRequest request)
	{
		return(getQAList(groupName, onlyForWeb, orderType, ascending, request, null, null));
	}


	/**
	 * Vyfiltruje QA beany podla danych skupin, vrati tie tkore do danych skupin patria
	 * @param original
	 * @param groups
	 * @return
	 */
	public static List<QABean> filterQaByGroups(List<QABean> original, Collection<LabelValueDetails> groups){

		Set<String> groupsSet = new HashSet<>(groups.size());
		for(LabelValueDetails lvd : groups){
			groupsSet.add(lvd.getLabel());
		}
		List<QABean> filtered = new ArrayList<>(original.size());
		for(QABean qabean : original){
			if(groupsSet.contains(qabean.getGroupName())){
				filtered.add(qabean);
			}
		}
		return filtered;
	}

	/**
	 * Vrati zoznam otazok a odpovedi v danej skupine
	 * @param groupName - nazov skupiny
	 * @param onlyForWeb - ak true, iba tie co su urcene na web
	 * @param orderType - sposob usporiadania
	 * @param ascending - ak true, tak usporiada ASC
	 * @param request
	 * @param categoryName - kategoria
	 * @param fullTextSearchString - tento text hlada v question a answer
	 * @return - zoznam otazok a odpovedi
	 */
	public static List<QABean> getQAList(final String groupName, boolean onlyForWeb, int orderType, boolean ascending, HttpServletRequest request, String categoryName, String fullTextSearchString)
	{
	    String groupNameFixed = Tools.replace(groupName, "&ndash;", "\u2013");

		List<QABean> ret = new ArrayList<>();
		String order = "question_date";

		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			db_conn = DBPool.getConnection(request);

			switch(orderType){
				case 1 : {order = "question_date";break;}
				case 2 : {order = "sort_priority";break;}
				default : order = "question_date";
			}

			if (ascending)
			{
				order += " ASC";
			}
			else
			{
				order += " DESC";
			}

			StringBuilder sql = new StringBuilder("SELECT * FROM questions_answers WHERE "+CloudToolsForCore.getDomainIdSqlWhere(false));
			if (Tools.isNotEmpty(groupNameFixed))
			{
				sql.append("AND group_name=?");
			}
			if (onlyForWeb)
			{
				sql.append(" AND publish_on_web=? AND allow_publish_on_web=?");
			}
			if(categoryName != null)
			{
				sql.append(" AND category_name LIKE ?");
			}
			if(fullTextSearchString != null)
			{
				sql.append(" AND (question LIKE ? OR answer LIKE ?)");
			}
			sql.append(" ORDER BY ").append(order);

			/*if (pageSize > -1 && pageSize < 2)
			{
				pageSize = 2;
			}
			int start = (startPage - 1) * pageSize;*/

			ps = db_conn.prepareStatement(sql.toString());
			int j = 1;
			if (Tools.isNotEmpty(groupNameFixed))
			{
				ps.setString(j++, groupNameFixed);
			}
			if (onlyForWeb)
			{
				ps.setBoolean(j++, true);
				ps.setBoolean(j++, true);
			}
			if(categoryName != null)
			{
				ps.setString(j++, "%"+categoryName+"%");
			}
			if(fullTextSearchString != null)
			{
				ps.setString(j++, "%"+fullTextSearchString+"%");
				ps.setString(j++, "%"+fullTextSearchString+"%");
			}
			rs = ps.executeQuery();
			/*if (start > 0)
			{
				int i;
				for (i=0; i<start; i++)
				{
					//jTDS nevie rs.absolute...
				   //rs.absolute(start);
					rs.next();
				}
			}*/
			QABean qa;
			while (rs.next())
			{
				/*if (pageSize > 1 && counter > pageSize)
				{
					break;
				}*/

				qa = fillFromResultSet(rs, false);

				if (onlyForWeb && qa.getQuestion().contains("<"))
					qa.setQuestion(AllowSafeHtmlAttributeConverter.sanitize(qa.getQuestion()));
				if (onlyForWeb && qa.getAnswer().contains("<")) {
					qa.setAnswer(AllowSafeHtmlAttributeConverter.sanitize(qa.getAnswer()));
					qa.setAnswerWeb(qa.getAnswer());
				}
				qa.setAnswerWeb(Tools.replace(qa.getAnswerWeb(), "\n", "<br>"));

				qa.setSortPriority(Tools.getIntValue(rs.getInt("sort_priority"), 0));

				ret.add(qa);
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
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
			}
		}

		return (ret);
	}

	/**
	 * Vrati pocet otazok a odpovedi v danej skupine
	 * @param groupName - nazov skupiny
	 * @param onlyForWeb - ak true spocita len tie, ktore su urcene na web
	 * @param request
	 * @return
	 */
	public static int getQAListSize(String groupName, boolean onlyForWeb, HttpServletRequest request)
	{
		return(getQAListSize(groupName, onlyForWeb, request, null, null));
	}

	/**
	 * Vrati pocet otazok a odpovedi v danej skupine
	 * @param groupName - nazov skupiny
	 * @param onlyForWeb - ak true spocita len tie, ktore su urcene na web
	 * @param request
	 * @param categoryName - kategoria
	 * @param fullTextSearchString - tento text hlada v question a answer
	 * @return
	 */
	public static int getQAListSize(String groupName, boolean onlyForWeb, HttpServletRequest request, String categoryName, String fullTextSearchString)
	{
		int size = 0;

		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			db_conn = DBPool.getConnection(request);
			StringBuilder sql = new StringBuilder("SELECT count(qa_id) as total_size FROM questions_answers WHERE group_name=?"+CloudToolsForCore.getDomainIdSqlWhere(true));
			if (onlyForWeb)
			{
				sql.append(" AND publish_on_web=?");
			}
			if(categoryName != null)
			{
				sql.append(" AND category_name LIKE ?");
			}
			if(fullTextSearchString != null)
			{
				sql.append(" AND (question LIKE ? OR answer LIKE ?)");
			}
			ps = db_conn.prepareStatement(sql.toString());

			int j = 1;
			ps.setString(j++, groupName);
			if (onlyForWeb)
			{
				ps.setBoolean(j++, true);
			}
			if(categoryName != null)
			{
				ps.setString(j++, "%"+categoryName+"%");
			}
			if(fullTextSearchString != null)
			{
				ps.setString(j++, "%"+fullTextSearchString+"%");
				ps.setString(j++, "%"+fullTextSearchString+"%");
			}

			rs = ps.executeQuery();
			if (rs.next())
			{
				size = rs.getInt("total_size");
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
			}
		}

		return (size);
	}

	public static List<LabelValueDetails> getQARoots(HttpServletRequest request)
	{
		List<LabelValueDetails> ret = new ArrayList<>();

		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			db_conn = DBPool.getConnection(request);
			ps = db_conn.prepareStatement("SELECT count(qa_id) as qa_count, group_name FROM questions_answers WHERE "+CloudToolsForCore.getDomainIdSqlWhere(false)+" GROUP BY group_name");
			rs = ps.executeQuery();
			LabelValueDetails lvd;
			while (rs.next())
			{
				lvd = new LabelValueDetails();
				lvd.setLabel(ResponseUtils.filter(DB.getDbString(rs, "group_name")));
				lvd.setValue(Integer.toString(rs.getInt("qa_count")));
				ret.add(lvd);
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
			}
		}

		return (ret);
	}

	public static QABean getQAById(int questionId)
	{
		QABean qa = null;

		Connection db_conn = null;
		ResultSet rs = null;
		PreparedStatement ps = null;
		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT * FROM questions_answers WHERE qa_id=? "+CloudToolsForCore.getDomainIdSqlWhere(true)+" ORDER BY qa_id ASC");
			ps.setInt(1, questionId);
			rs = ps.executeQuery();
			if (rs.next())
			{
				qa = fillFromResultSet(rs, true);
			}
			rs.close();
			ps.close();
			db_conn.close();
			rs = null;
			ps = null;
			db_conn = null;
		}
		catch (Exception ex){sk.iway.iwcm.Logger.error(ex);}
		finally{
			try{
			if (rs != null) rs.close();
			if (ps != null) ps.close();
			if (db_conn != null) db_conn.close();
			}catch(SQLException e){}
		}

		return (qa);
	}

	/**
	 * Ziska QABean pre admin cast (zadanie odpovede)
	 * @param request
	 * @return
	 */
	public static QABean getQA(HttpServletRequest request)
	{
		return getQA(Tools.getIntValue(request.getParameter("id"), -1), request.getParameter("hash"), request);
	}

	private static QABean getQA(int qaId, String hash, HttpServletRequest request)
	{
		QABean qa = null;
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			if (qaId <= 0 || Tools.isEmpty(hash) || hash.length() < 6) return null;

			db_conn = DBPool.getConnection(request);
			ps = db_conn.prepareStatement("SELECT * FROM questions_answers WHERE qa_id=? "+CloudToolsForCore.getDomainIdSqlWhere(true)+" ORDER BY qa_id ASC");
			ps.setInt(1, qaId);
			rs = ps.executeQuery();
			if (rs.next() && hash.equals(rs.getString("hash")))
			{
				qa = fillFromResultSet(rs, false);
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
			}
		}

		return (qa);
	}


	private static QABean fillFromResultSet(ResultSet rs, boolean filter) throws SQLException {
		QABean qa;
		qa = new QABean();
		qa.setRecode(false);
		qa.setQaId(rs.getInt("qa_id"));
		qa.setGroupName(DB.getDbString(rs, "group_name", filter));
		qa.setCategoryName(DB.getDbString(rs, "category_name", filter));
		Timestamp t = rs.getTimestamp("question_date");
		if (t!=null) qa.setQuestionDateLong(t.getTime());
		t = rs.getTimestamp("answer_date");
		if (t!=null) qa.setAnswerDateLong(t.getTime());
		qa.setQuestion(DB.getDbString(rs, "question", filter));
		qa.setAnswer(DB.getDbString(rs, "answer", filter));
		qa.setAnswerWeb(qa.getAnswer());
		qa.setFromName(DB.getDbString(rs, "from_name", filter));
		qa.setFromEmail(DB.getDbString(rs, "from_email", filter));
		qa.setToName(DB.getDbString(rs, "to_name", filter));
		qa.setToEmail(DB.getDbString(rs, "to_email", filter));
		qa.setPublishOnWeb(rs.getBoolean("publish_on_web"));
		qa.setAllowPublishOnWeb(rs.getBoolean("allow_publish_on_web"));
		qa.setHash(DB.getDbString(rs, "hash", filter));
		qa.setSortPriority(rs.getInt("sort_priority"));

		qa.setFromPhone(DB.getDbString(rs, "from_phone"));
		qa.setFromCompany(DB.getDbString(rs, "from_company"));
		qa.setFieldA(DB.getDbString(rs, "field_a"));
		qa.setFieldB(DB.getDbString(rs, "field_b"));
		qa.setFieldC(DB.getDbString(rs, "field_c"));
		qa.setFieldD(DB.getDbString(rs, "field_d"));

		qa.setRecode(true);




		return qa;
	}


	/**
	 *  Description of the Method
	 *
	 *@param  qa       Description of the Parameter
	 *@param  request  Description of the Parameter
	 *@return          Description of the Return Value
	 */
	public static boolean save(QABean qa, HttpServletRequest request)
	{
		Identity user = UsersDB.getCurrentUser(request);
		boolean isAdmin = false;
		if (user != null && user.isAdmin()) isAdmin = true;

		if (ShowDoc.getXssRedirectUrl(request)!=null) return false;
		if (isAdmin==false && SpamProtection.canPost("qa", qa.getQuestion(), request)==false) return false;
		if	(isAdmin==false && !Captcha.validateResponse(request, null, "qa")) return false;

		if (Tools.isAnyEmpty(qa.getGroupName(), qa.getFromName(), qa.getFromEmail()))
		{
			Logger.error(QADB.class, "CHYBA: Jedno z povinnych poli groupName, fromName, fromEmail je prazdne");
			return false; //pravdepodobne vyplnil bot a nezadal povinne udaje
		}

		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			qa.setHash(Password.generateStringHash());
			qa.setQuestion(AllowSafeHtmlAttributeConverter.sanitize(qa.getQuestion()));

			db_conn = DBPool.getConnection(request);
			ps = db_conn.prepareStatement("INSERT INTO questions_answers (group_name, category_name, question_date, question, from_name, from_email, to_name, to_email, publish_on_web, hash, allow_publish_on_web, sort_priority, from_phone, from_company, field_a, field_b, field_c, field_d, domain_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
			int index = 1;
			ps.setString(index++, qa.getGroupName());
			ps.setString(index++, qa.getCategoryName());
			long now = (new java.util.Date()).getTime();
			Timestamp ts = new Timestamp(now);
			ps.setTimestamp(index++, ts);
			DB.setClob(ps, index++, qa.getQuestion());
			ps.setString(index++, qa.getFromName());
			ps.setString(index++, qa.getFromEmail());
			ps.setString(index++, qa.getToName());
			ps.setString(index++, qa.getToEmail());
			ps.setBoolean(index++, isAdmin && !user.isDisabledItem("menuQa") && qa.isPublishOnWeb());
			ps.setString(index++, qa.getHash());
			ps.setBoolean(index++, qa.isAllowPublishOnWeb());
			if (qa.getSortPriority()<1) qa.setSortPriority(getNewPriority(qa.getGroupName()));
			ps.setInt(index++, qa.getSortPriority());

			ps.setString(index++, qa.getFromPhone());
			ps.setString(index++, qa.getFromCompany());
			ps.setString(index++, qa.getFieldA());
			ps.setString(index++, qa.getFieldB());
			ps.setString(index++, qa.getFieldC());
			ps.setString(index++, qa.getFieldD());
			ps.setInt(index++, CloudToolsForCore.getDomainId());

			ps.execute();
			ps.close();

			ps = db_conn.prepareStatement("SELECT qa_id FROM questions_answers WHERE hash=?"+CloudToolsForCore.getDomainIdSqlWhere(true));
			ps.setString(1, qa.getHash());
			rs = ps.executeQuery();
			if (!rs.next()) return false;
			qa.setQaId(rs.getInt("qa_id"));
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
			return (false);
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

		Adminlog.add(Adminlog.TYPE_QA_CREATE, "Vytvorena otazka: "+qa.getQuestion(), qa.getQaId(), -1);

		return (true);
	}

	public static boolean answer(QABean qa, HttpServletRequest request)
	{
		QABean stored = getQA(qa.getQaId(), qa.getHash(), request);
		if (stored == null) return false;

		qa.setAllowPublishOnWeb(stored.isAllowPublishOnWeb());
		qa.setQuestion(AllowSafeHtmlAttributeConverter.sanitize(qa.getQuestion()));
		String webAnswer = AllowSafeHtmlAttributeConverter.sanitize(qa.getAnswerWeb());
		qa.setAnswerWeb(webAnswer);
		qa.setAnswer(AllowSafeHtmlAttributeConverter.sanitize(qa.getAnswer()));
		qa.setFromName(stored.getFromName());
		qa.setFromEmail(stored.getFromEmail());
		qa.setToName(stored.getToName());
		qa.setToEmail(stored.getToEmail());

		String sql = "UPDATE questions_answers SET answer_date=?, question=?, publish_on_web=?, answer=? WHERE qa_id=? AND hash=?"+CloudToolsForCore.getDomainIdSqlWhere(true);
		try (Connection connection = DBPool.getConnection(request);
			 PreparedStatement ps = connection.prepareStatement(sql)) {
			ps.setTimestamp(1, new Timestamp(System.currentTimeMillis()));
			DB.setClob(ps, 2, qa.getQuestion());
			ps.setBoolean(3, qa.isPublishOnWeb());
			DB.setClob(ps, 4, webAnswer);
			ps.setInt(5, qa.getQaId());
			ps.setString(6, stored.getHash());
			if (ps.executeUpdate() != 1) return false;
		} catch (Exception ex) {
			Logger.error(ex);
			return false;
		}
		BeanDiffPrinter diff = new BeanDiffPrinter(new BeanDiff().setNew(qa).setOriginal(stored).whitelist("question", "answerWeb", "publishOnWeb"));
		Adminlog.add(Adminlog.TYPE_QA_UPDATE, "Zmenena otazka: "+diff, qa.getQaId(), -1);
		return true;
	}

	public static boolean delete(QABean qa, HttpServletRequest request)
	{
		QABean stored = getQA(qa.getQaId(), qa.getHash(), request);
		if (stored == null) return false;

		String sql = "DELETE FROM questions_answers WHERE qa_id=? AND hash=?"+CloudToolsForCore.getDomainIdSqlWhere(true);
		try (Connection connection = DBPool.getConnection(request);
			 PreparedStatement ps = connection.prepareStatement(sql)) {
			ps.setInt(1, stored.getQaId());
			ps.setString(2, stored.getHash());
			if (ps.executeUpdate() != 1) return false;
		} catch (SQLException ex) {
			Logger.error(ex);
			return false;
		}
		Adminlog.add(Adminlog.TYPE_QA_DELETE, "Zmazana otazka: "+stored.getQuestion(), stored.getQaId(), -1);
		return true;
	}

	/**
	 * Vrati novu prioritu pre qa pre danu grupu, najde doteraz najvyssiu + 10
	 * @param groupName groupName
	 * @return
	 */
	protected static int getNewPriority(String groupName){
		return new SimpleQuery().forInt("select max(sort_priority) from questions_answers where group_name=?"+CloudToolsForCore.getDomainIdSqlWhere(true), groupName)+10;
	}

	/** Remembers the configured destination for a rendered public form in the visitor's session. */
	public static String registerQuestionForm(HttpServletRequest request, String groupName, String toEmail) {
		String key = DigestUtils.sha256Hex(groupName+"\n"+toEmail);
		Tools.sessionSetAttribute(request.getSession(), "qa.form."+CloudToolsForCore.getDomainId()+"."+key, new String[] {groupName, toEmail});
		return key;
	}

	private static boolean restoreQuestionForm(QABean qa, HttpServletRequest request) {
		String key = request.getParameter("qaForm");
		if (Tools.isEmpty(key)) return false;
		Object form = Tools.sessionGetAttribute(request.getSession(false), "qa.form."+CloudToolsForCore.getDomainId()+"."+key);
		if (!(form instanceof String[] settings) || !Tools.isEmail(qa.getFromEmail())) return false;
		String recipients = settings[1];
		if (Tools.isNotEmpty(recipients)) {
			String[] addresses = recipients.split(",", -1);
			for (int i = 0; i < addresses.length; i++) {
				addresses[i] = addresses[i].trim();
				if (!Tools.isEmail(addresses[i])) return false;
			}
			recipients = String.join(",", addresses);
		}
		qa.setGroupName(settings[0]);
		qa.setToEmail(recipients);
		qa.setToName("");
		qa.setPublishOnWeb(false);
		return true;
	}

	public static String addQuestion(QABean qa, HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
		Identity user = UsersDB.getCurrentUser(request);
		boolean qaAdmin = user != null && user.isAdmin() && !user.isDisabledItem("menuQa");
		final String successAnswer = "/components/qa/admin_answer_result";

		//ochrana pred XSS utokom
		String forward = RedirectUrlTools.getTarget(request.getParameter("forward"), request.getContextPath(), true);
		if (ShowDoc.getXssRedirectUrl(request) != null) {
			return SpringUrlMapping.redirect(forward == null ? successAnswer : RedirectUrlTools.appendQuery(forward, "qasend=xss"));
		}

		boolean delete = "delete".equalsIgnoreCase(request.getParameter("action"));
		if (delete && qaAdmin && qa.getQaId() > 0 && "GET".equals(request.getMethod()))
			return SpringUrlMapping.redirect(getAdminLink(qa.getQaId()));
		if (delete || qa.getQaId() > 0) return executeAnswer(qa, request, response);

		boolean createWithAnswer = qa.getQaId() == -2;
		if (createWithAnswer && !(qaAdmin && "POST".equals(request.getMethod()) && CSRF.verifyTokenAndDeleteIt(request))) {
			response.sendError(HttpServletResponse.SC_FORBIDDEN);
			return null;
		}

		boolean ret = createWithAnswer || ("POST".equals(request.getMethod()) && restoreQuestionForm(qa, request));
		if (ret) ret = QADB.save(qa, request);
		if (ret && createWithAnswer) return executeAnswer(qa, request, response);
		if (ret && Tools.isNotEmpty(qa.getToEmail())) ret = sendAdminMail(qa, request);

		if (ret)
			request.setAttribute("ok", "true");

		if (forward != null) {
			return SpringUrlMapping.redirect(RedirectUrlTools.appendQuery(forward, ret ? "qasend=ok" : "qasend=fail"));
		}

		//Pôvodne tu bola "success" hodnota ale v struct-config.xml neexistuje takéto mapovanie
		//Preto sme to zmenili na existujúce mapovanie "success_answer"
		return SpringUrlMapping.redirect(successAnswer);
	}

	public static String executeAnswer(QABean qa, HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
		final String reloadParentClose = "/components/reloadParentClose";
		final String successAnswer = "/components/qa/admin_answer_result";

		if (!"POST".equals(request.getMethod())) {
			response.setHeader("Allow", "POST");
			response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
			return null;
		}
		boolean delete = Tools.isEmpty(qa.getQuestion()) || "delete".equalsIgnoreCase(request.getParameter("action"));
		boolean ret = delete ? QADB.delete(qa, request) : QADB.answer(qa, request);
		if (!ret) {
			response.sendError(HttpServletResponse.SC_FORBIDDEN);
			return null;
		}
		if (delete) return SpringUrlMapping.redirect(reloadParentClose);

		String lng =  (String)request.getSession().getAttribute(Prop.SESSION_I18N_PROP_LNG);

		if (lng == null)
			lng = sk.iway.iwcm.Constants.getString("defaultLanguage");

		if (request.getParameter("lng") != null)
			lng = request.getParameter("lng");

		Prop prop = Prop.getInstance(Constants.getServletContext(), lng, false);

		String senderEmail = QuestionsAnswersService.getReplySenderEmail(qa.getToEmail());
		if (Tools.isNotEmpty(qa.getAnswer()) && Tools.isEmail(senderEmail) && Tools.isEmail(qa.getFromEmail())) {
			//posli mu mail
			try {
				String message = "<p>"+prop.getText("components.qa.add_action.answer_to_your_question") + ":<br/></p>";

				String question = qa.getQuestion().trim();
				String answer = qa.getAnswer().trim();
				String senderName = QuestionsAnswersService.getReplySenderName(qa.getToName(), senderEmail);
				String sender = ResponseUtils.filter(senderName);
				String recipient = ResponseUtils.filter(qa.getFromName());

				message += "<p>" + prop.getText("components.qa.add_action.question") + ":<br/></p><p>"+question+"<br/><br/></p>";
				message += "<p>" + prop.getText("components.qa.add_action.answer") + ":<br/></p><p>"+answer+"<br/><br/></p>";

				message += "<p><br/><br/>" + prop.getText("components.qa.add_action.footer") +  " " + sender + "</p>";

				String subject = prop.getText("components.qa.add_action.answer_to_your_question");

				SendMail.send(senderName, senderEmail, qa.getFromEmail(), subject, message);

				//daj do requestu answer
				String email = "<table border=0><tr><td>"+prop.getText("components.qa.add_action.sender")+": </td><td>"+sender+" &lt;"+ResponseUtils.filter(senderEmail)+"&gt;</td></tr>";
				email += "<tr><td>"+prop.getText("components.qa.add_action.recipient")+": </td><td>"+recipient+" &lt;"+ResponseUtils.filter(qa.getFromEmail())+"&gt;</td></tr>";
				email += "<tr><td>"+prop.getText("components.qa.add_action.subject")+": </td><td>"+subject+"</td></tr>";
				email += "<tr><td>"+prop.getText("components.qa.add_action.email_body")+": </td><td>&nbsp;</td></tr>";
				email += "<tr><td colspan=2>"+Tools.replace(message, "\n", "<br>")+"</td></tr>";
				email += "</table>";

				request.setAttribute("answer", email);
			} catch (Exception ex) {
				ret = false;
				sk.iway.iwcm.Logger.error(ex);
			}
		}

		if (qa.getAnswer() == null || qa.getAnswer().length() <= 2) {
			String email = prop.getText("components.qa.add_action.email_text_not_entered_saved_to_db");
			request.setAttribute("answer", email);
		}

		if (ret == false)
			request.removeAttribute("answer");

		if ("true".equals(request.getParameter("isFromEmail")))
			return SpringUrlMapping.redirect(successAnswer);

		return SpringUrlMapping.redirect(reloadParentClose);
	}

	/** Returns the administration link for a question without a moderation code. */
	public static String getAdminLink(int qaId) {
		return ADMIN_URL + "?id=" + qaId;
	}

	public static boolean sendAdminMail(QABean qa, HttpServletRequest request) {
		boolean ret = true;

		try {
			String lng = PageLng.getUserLng(request);
			Prop prop = Prop.getInstance(Constants.getServletContext(), lng, false);

			String url = Constants.getString("sk.iway.iwcm.qa.AddAction.sendAdminMail.url", ADMIN_URL);
			URI target = URI.create(url);
			String path = target.getPath();
			if (path != null && !path.endsWith("/")) path += "/";
			String context = request.getContextPath();
			String query = "id=" + qa.getQaId();
			if (!ADMIN_URL.equals(path) && !(context + ADMIN_URL).equals(path)) {
				query += "&hash=" + Tools.URLEncode(qa.getHash());
			} else if (target.getRawAuthority() == null) {
				// SendMail resolves relative links against the host without the servlet context.
				String base = UserTools.getTrustedBaseHref(request, true);
				if (base == null) url = null;
				else {
					base = base.replaceFirst("/$", "");
					if (URI.create(base).getPath().isEmpty()) base += context;
					url = base + (ADMIN_URL.equals(path) ? url : url.substring(context.length()));
				}
			}
			if (request.getParameter("lng") != null)
				query += "&lng=" + Tools.URLEncode(request.getParameter("lng"));

			StringBuilder message = new StringBuilder(prop.getText("components.qa.add_action.new_question")).append(": <br>\n");

			if (url == null) {
				message.append(ResponseUtils.filter(context + getAdminLink(qa.getQaId())));
			} else {
				message.append("<a href='").append(ResponseUtils.filter(RedirectUrlTools.appendQuery(url, query))).append("'>");
				message.append(prop.getText("components.qa.add_action.for_answer_click_here")).append("</a>");
			}

			String subject = prop.getText("components.qa.add_action.question");

			SendMail.send(qa.getFromName(), qa.getFromEmail(), qa.getToEmail(), subject, message.toString());
		} catch (Exception ex) {
			ret = false;
			sk.iway.iwcm.Logger.error(ex);
		}

		return ret;
	}
}
