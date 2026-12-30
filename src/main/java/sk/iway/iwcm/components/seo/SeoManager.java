package sk.iway.iwcm.components.seo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;

import sk.iway.iwcm.DB;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.database.ComplexQuery;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.stat.FilterHeaderDto;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.seo.rest.SeoService;
import sk.iway.iwcm.stat.Column;
import sk.iway.iwcm.stat.StatNewDB;
import sk.iway.iwcm.stat.StatWriteBuffer;
import sk.iway.iwcm.users.UsersDB;

/**
 * SeoManager.java - trieda sluziaca na pracu v komponente SEO, rozne zvacsa staticke metody vyuzivajuce sa v komponente SEO
 *	@Title        webjet4
 *	@Company      Interway s.r.o. (www.interway.sk)
 *	@Copyright    Interway s.r.o. (c) 2001-2008
 *	@author       $Author: jeeff $
 *	@version      $Revision: 1.11 $
 *	@created      Date: 13.03.2009 14:55:51
 *	@modified     $Date: 2010/02/17 11:36:48 $
 */

public class SeoManager
{
	// Legacy writes cannot create a replacement ID. Protect both stored positions and the last known rank.
	private static final String UNMEASURED = " AND COALESCE(actual_position, -1) <= 0"
		+ " AND NOT EXISTS (SELECT 1 FROM seo_google_position WHERE keyword_id=seo_keywords.seo_keyword_id)";
	private static final String UNMEASURED_STANDALONE = " WHERE doc_id IS NULL AND seo_keyword_id = ? AND domain_id = ?" + UNMEASURED;

	/** Remove assignments on the same connection as the permanent page deletion. */
	public static void removePageKeywords(Connection connection, List<Integer> docIds) throws SQLException {
		removeAssignments(connection, DB.getInCondition("doc_id", docIds));
	}

	/** Run before deleting the documents, while the folder subtree can still be resolved in SQL. */
	public static void removeGroupKeywords(Connection connection, String groupIds) throws SQLException {
		removeAssignments(connection, "doc_id IN (SELECT doc_id FROM documents WHERE " + DB.getInCondition("group_id", groupIds) + ")");
	}

	private static void removeAssignments(Connection connection, String condition) throws SQLException {
		try (PreparedStatement delete = connection.prepareStatement("DELETE FROM seo_keywords WHERE " + condition + UNMEASURED)) {
			delete.executeUpdate();
		}
		try (PreparedStatement detach = connection.prepareStatement("UPDATE seo_keywords SET doc_id=NULL, track_position=? WHERE " + condition)) {
			detach.setBoolean(1, false);
			detach.executeUpdate();
		}
	}

	/**
	 * Toto sa vola z crontabu raz za den, kontroluje pozicie klucovych slov na
	 * google.com pre stranku Constants.getString("webSiteGooglePosition")
	 *
	 * @param args
	 */
	public static void main(String[] args)
	{
		Logger.debug(SeoManager.class,"SeoService.saveKeywordsPositions() - started");
		SeoService.saveKeywordsPositions();
		Logger.debug(SeoManager.class,"SeoService.saveKeywordsPositions() - finished");
	}

	/**
	 * Funkcia prida zaznam noveho vyhladavacieho stroja do tabulky seo_bots, ak taky neexistuje <br />
	 * Ak taky uz existuje, len zvysi pocet navstev o jeden a zmeni datum poslednej navstevy na aktualny cas
	 *
	 * @param browserName nazov browsera, ktory si prehliada stranky webJETu identifikovany ako vyhladavaci stroj
	 * @return true ak sa insert (update) podaril, inak false
	 */
	public static boolean addSearchEngineVisit(String browserName)
	{
		if (Tools.isEmpty(browserName)) return false;

		if (ensureSearchEngineExists(browserName) < 1) return false;

		Timestamp visitTime = new Timestamp(Tools.getNow());
		String sql = "UPDATE seo_bots SET visit_count=COALESCE(visit_count, 0)+1, " +
			"last_visit=CASE WHEN last_visit IS NULL OR last_visit<? THEN ? ELSE last_visit END WHERE name=?";
		StatWriteBuffer.add(sql, "seo_bots", visitTime, visitTime, browserName);
		return true;
	}

	private static int ensureSearchEngineExists(String browserName)
	{
		int id = getSearchEngineId(browserName);
		if (id > 0) return id;

		synchronized (SeoManager.class)
		{
			id = getSearchEngineId(browserName);
			if (id > 0) return id;

			try (Connection connection = DBPool.getConnection();
				 PreparedStatement statement = connection.prepareStatement(
					 "INSERT INTO seo_bots (name, last_visit, visit_count) VALUES (?, NULL, 0)"))
			{
				statement.setString(1, browserName);
				statement.executeUpdate();
			}
			catch (Exception ex)
			{
				// Another cluster node may have inserted the same browser family concurrently.
				Logger.debug(SeoManager.class, "Concurrent seo_bots insert for " + browserName + ": " + ex.getMessage());
			}

			return getSearchEngineId(browserName);
		}
	}

	/**
	 * Funkcia, ktora vrati identifikator vyhladavacieho stroja z tabulky seo_bots na zaklade jeho mena
	 *
	 * @param browserName meno vyhladavacieho bota, z ktoreho chceme urcit jeho identifikator
	 * @return identifikator daneho vyhladavacieho stroja, ak taky stroj neexistuje, vrati 0
	 */
	public static int getSearchEngineId(String browserName)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;

		int seoEnginesId = 0;

		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT seo_bots_id FROM seo_bots WHERE name = ?");
			ps.setString(1, browserName);
			rs = ps.executeQuery();

			while (rs.next())
				seoEnginesId = rs.getInt("seo_bots_id");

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

		return seoEnginesId;
	}

	/**
	 * Funkcia, ktora vrati identifikator klucoveho slova z tabulky seo_keywords na zaklade jeho mena
	 *
	 * @param seoKeywordName nazov klucoveho slova, z ktoreho chceme urcit jeho identifikator
	 * @return identifikator daneho klucoveho slova, ak take slovo neexistuje, vrati 0
	 */
	public static int getSeoKeywordId(String seoKeywordName)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;

		int seoKeywordId = 0;

		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT seo_keyword_id FROM seo_keywords WHERE name = ? AND domain_id = ?");
			ps.setString(1, seoKeywordName);
			ps.setInt(2, CloudToolsForCore.getDomainId());
			rs = ps.executeQuery();

			while (rs.next())
				seoKeywordId = rs.getInt("seo_keyword_id");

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

		return seoKeywordId;
	}

	/**
	 * Funkcia, ktora vrati aktualnu (najnovsie zaznamenanu) poziciu daneho klucoveho slova vo vyhladavani pre jeho domenu na vyhladavaci, ktory bol urceny pri vytvarani
	 *
	 * @param 	seoKeywordId identifikator klucoveho slova, ktoreho aktualnu poziciu chceme zistit
	 * @return 	aktualna (najnovsie zaznamenana) pozicia daneho klucoveho slova vo vyhladavani pre jeho domenu na vyhladavaci, ktory bol urceny pri vytvarani
	 */
	public static Column getActualPosition(int seoKeywordId)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;

		Column actualPosition = new Column();

		try
		{
			db_conn = DBPool.getConnection();

			String sql = "SELECT position, search_datetime FROM seo_google_position WHERE keyword_id = ?"
				+ " AND keyword_id IN (SELECT seo_keyword_id FROM seo_keywords WHERE domain_id = ?)"
				+ " ORDER BY search_datetime DESC";

			ps = StatNewDB.prepareStatement(db_conn, sql);
			ps.setInt(1, seoKeywordId);
			ps.setInt(2, CloudToolsForCore.getDomainId());
			rs = ps.executeQuery();

			if (rs.next())
			{
				actualPosition.setIntColumn1(rs.getInt("position"));
				actualPosition.setDateColumn1(rs.getTimestamp("search_datetime"));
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

		return actualPosition;
	}

	/**
	 * Funkcia, ktora vrati nazov klucoveho slova z tabulky seo_keywords na zaklade jeho identifikatora
	 *
	 * @param seoKeywordId id klucoveho slova, z ktoreho chceme urcit jeho nazov
	 * @return meno daneho klucoveho slova, ak take slovo neexistuje, vrati null
	 */
	public static String getSeoKeywordName(int seoKeywordId)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;

		String seoKeywordName = null;

		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT name FROM seo_keywords WHERE seo_keyword_id = ? AND domain_id = ?");
			ps.setInt(1, seoKeywordId);
			ps.setInt(2, CloudToolsForCore.getDomainId());
			rs = ps.executeQuery();

			while (rs.next())
				seoKeywordName = rs.getString("name");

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

		return seoKeywordName;
	}

	/**
	 * Funkcia, ktora vrati naplneny bean klucoveho slova z tabulky seo_keywords na zaklade jeho identifikatora
	 *
	 * @param seoKeywordId id klucoveho slova, z ktoreho chceme urcit jeho vlastnosti
	 * @return klucove slovo, ak take slovo neexistuje, vrati null
	 */
	public static SeoKeyword getSeoKeyword(int seoKeywordId)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;

		SeoKeyword seoKeyword = new SeoKeyword();

		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT * FROM seo_keywords WHERE seo_keyword_id = ? AND domain_id = ?");
			ps.setInt(1, seoKeywordId);
			ps.setInt(2, CloudToolsForCore.getDomainId());
			rs = ps.executeQuery();

			while (rs.next())
			{
				seoKeyword.setName(rs.getString("name"));
				seoKeyword.setDomain(rs.getString("domain"));
				seoKeyword.setAuthor(UsersDB.getUser(rs.getInt("author")));
				seoKeyword.setSeoKeywordId(rs.getInt("seo_keyword_id"));
				seoKeyword.setCreatedTime(rs.getTimestamp("created_time"));
				seoKeyword.setSearchBot(rs.getString("search_bot"));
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

		return seoKeyword;
	}

	/**
	 * Funkcia, ktora vrati nazov vyhladavacieho stroja na zaklade jeho identifikatora z tabulky seo_bots
	 *
	 * @param 	browserId identifikator vyhladavacieho stroja, ktoreho meno sa chceme dozvediet
	 * @return 	nazov daneho vyhladavacieho stroja, ak neexistuje, vrati null
	 */
	public static String getSearchEngineName(int browserId)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;

		String seoEnginesName = null;

		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("SELECT name FROM seo_bots WHERE seo_bots_id = ?");
			ps.setInt(1, browserId);
			rs = ps.executeQuery();

			while (rs.next())
				seoEnginesName = rs.getString("name");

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

		return seoEnginesName;
	}

	/**
	 * Funkcia, ktora vrati vsetky klucove slova pouzivane pri SEO z tabulky seo_keywords pre daneho autora bez ohladu na domenu
	 *
	 * @param 	author 	identifikator pouzivatela, podla ktoreho sa filtruju klucove slova
	 * @return 	zoznam klucovych slov, ak je identifikator autora -1, vrati vsetky zaznamy klucovych slov
	 */
	public static List<SeoKeyword> getSeoKeywords(int author)
	{
		return (SeoManager.getSeoKeywords(author, "", ""));
	}

	/**
	 * Funkcia, ktora vrati vsetky klucove slova pouzivane pri SEO z tabulky seo_keywords bez ohladu na vyhladavaci stroj
	 *
	 * @param 	author 	identifikator pouzivatela, podla ktoreho sa filtruju klucove slova
	 * @param	domain	domena, podla ktorej sa maju vyfiltrovat klucove slova
	 *
	 * @return 	zoznam klucovych slov, ak je identifikator autora -1, vrati vsetky zaznamy klucovych slov
	 */
	public static List<SeoKeyword> getSeoKeywords(int author, String domain)
	{
		return (SeoManager.getSeoKeywords(author, domain, ""));
	}

	/**
	 * Funkcia, ktora vrati vsetky klucove slova pouzivane pri SEO z tabulky seo_keywords
	 *
	 * @param 	author 		identifikator pouzivatela, podla ktoreho sa filtruju klucove slova
	 * @param	domain		domena, podla ktorej sa maju vyfiltrovat klucove slova
	 * @param	searchBot	vyhladavac, podla ktoreho sa vyfiltruju klucove slova
	 *
	 *
	 * @return 	zoznam klucovych slov, ak je identifikator autora -1, vrati vsetky zaznamy klucovych slov
	 */
    public static List<SeoKeyword> getSeoKeywords(int author, String domain, String searchBot) {
        String sql = "SELECT * FROM seo_keywords WHERE seo_keyword_id > 0 AND domain_id=?";
        List<Object> params = new ArrayList<>();
        params.add(CloudToolsForCore.getDomainId());
        if (author > 0) {
            sql += " AND author=?";
            params.add(author);
        }
        // The legacy zero-author option ignores the domain filter.
        if (author != 0 && Tools.isNotEmpty(domain)) {
            sql += " AND domain=?";
            params.add(domain);
        }
        if (Tools.isNotEmpty(searchBot)) {
            sql += " AND search_bot=?";
            params.add(searchBot);
        }
        return new ComplexQuery().setSql(sql + " ORDER BY created_time DESC").setParams(params.toArray()).list(rs -> {
            SeoKeyword keyword = readKeyword(rs);
            keyword.setAuthor(UsersDB.getUser(rs.getInt("author")));
            return keyword;
        });
    }

    /** The scheduler has no selected administration domain. */
    public static List<SeoKeyword> getTrackedKeywords() {
        String sql = "SELECT k.*, d.group_id AS page_group_id FROM seo_keywords k LEFT JOIN documents d ON d.doc_id=k.doc_id "
            + "WHERE k.seo_keyword_id > 0 AND k.track_position=? ORDER BY k.created_time DESC";
        return new ComplexQuery().setSql(sql).setParams(true).list(rs -> {
            // Legacy rows may lack one of the values needed for a position lookup.
            if (Tools.isEmpty(rs.getString("name")) || Tools.isEmpty(rs.getString("domain"))
                    || Tools.isEmpty(rs.getString("search_bot"))) return null;
            // A scheduled folder move can change the live host without an editor save.
            if (rs.getInt("doc_id") > 0) {
                int groupId = rs.getInt("page_group_id");
                GroupsDB groups = GroupsDB.getInstance();
                if (groupId < 1 || groups.isInTrash(groupId)
                        || !Objects.equals(CloudToolsForCore.findDomainIdForGroup(groupId), rs.getInt("domain_id"))) return null;
                String host = groups.getDomain(groupId);
                if (Tools.isNotEmpty(host) && !host.equalsIgnoreCase(rs.getString("domain"))) return null;
            }
            return readKeyword(rs);
        });
    }

    private static SeoKeyword readKeyword(ResultSet rs) throws SQLException {
        SeoKeyword keyword = new SeoKeyword();
        keyword.setSeoKeywordId(rs.getInt("seo_keyword_id"));
        keyword.setName(rs.getString("name"));
        keyword.setDomain(rs.getString("domain"));
        keyword.setCreatedTime(rs.getTimestamp("created_time"));
        keyword.setSearchBot(rs.getString("search_bot"));
        return keyword;
    }


	/**
	 * Funkcia, ktora vrati vsetky ROZNE klucove slova podla mena pouzivane pri SEO z tabulky seo_keywords
	 *
	 * @return 	zoznam ROZNYCH klucovych slov podla mena
	 */
    public static List<String> getDistinctSeoKeywords() {
        return keywordValues("SELECT DISTINCT name FROM seo_keywords WHERE domain_id=? ORDER BY name ASC");
    }

    private static List<String> keywordValues(String sql) {
        try {
            return new SimpleQuery().forListString(sql, CloudToolsForCore.getDomainId());
        } catch (IllegalStateException ex) {
            Logger.error(ex);
            return new ArrayList<>();
        }
    }


	/**
	 * Funkcia, ktora vrati vsetky klucove slova, ktore maju rovnake meno, ale lisia sa v domene a su pouzivane pri SEO z tabulky seo_keywords
	 *
	 * @param	name	nazov klucoveho slova, podla ktoreho hladame klucove slova, ktore sa rovnako volaju, ale maju prednastavenu inu domenu
	 *
	 * @return 	zoznam klucovych slov(bean SeoKeyword), ktore maju rovnake meno ako je vstupny parameter name, ale lisia sa v domene
	 */
	public static List<SeoKeyword> getSameSeoKeywords(String name)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;

		List<SeoKeyword> seoKeywords = new ArrayList<>();
		String sql;

		sql = "SELECT * FROM seo_keywords WHERE name = ? AND domain_id = ?";

		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement(sql);

			ps.setString(1, name);
			ps.setInt(2, CloudToolsForCore.getDomainId());

			rs = ps.executeQuery();

			while (rs.next())
			{
				SeoKeyword seoKeyword = new SeoKeyword();

				seoKeyword.setSeoKeywordId(rs.getInt("seo_keyword_id"));
				seoKeyword.setName(rs.getString("name"));
				seoKeyword.setDomain(rs.getString("domain"));
				seoKeyword.setCreatedTime(rs.getTimestamp("created_time"));
				seoKeyword.setAuthor(UsersDB.getUser(rs.getInt("author")));

				seoKeywords.add(seoKeyword);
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

		return (seoKeywords);
	}

	/**
	 * Funkcia, ktora vrati mnozinu udajov, ktore su potrebne na vytvorenie stlpcoveho grafu zobrazujuceho pocet
	 * vyhladavani klucovych slov (meno a pocet vyhladavani)
	 *
	 * @param from				dateTime, od ktoreho sa zapocitavaju vyhladavania
	 * @param to				dateTime, do ktoreho sa zapocitavaju vyhladavania
	 * @param serverName
	 * @param searchDocId
	 * @param groupIdsQuery		retazec, ktory sa ma pridat ku sql query na zaklade filtrovania servera, z ktoreho sa uskutocnilo
	 *
	 * @return 					mnozinu udajov, ktore su potrebne na vytvorenie stlpcoveho grafu zobrazujuceho pocet vyhladavani
	 * 							klucovych slov (meno a pocet vyhladavani)
	 */
	public static List<Column> getFilterSeoKeywords(java.util.Date from, java.util.Date to, String serverName, int searchDocId, String groupIdsQuery)
	{
        if (from == null || to == null) return new ArrayList<>();
        FilterHeaderDto filter = new FilterHeaderDto();
        filter.setDateFrom(from);
        filter.setDateTo(to);
        filter.setSearchEngineName(serverName);
        filter.setWebPageId(searchDocId);
        if (groupIdsQuery != null) filter.setRootGroupIdQuery(groupIdsQuery);
        List<Column> result = new ArrayList<>();
        for (var entry : SeoService.getStatKeywordsTableData(filter)) {
            Column col = new Column();
            col.setColumn1(entry.getQueryName());
            col.setIntColumn1(entry.getQueryCount());
            result.add(col);
        }
        return result;
    }

	/**
	 * Funkcia, ktora vrati List, v ktorom budu ulozene dvojice: nazov klucoveho slova a pocet vyskytov na stranke resp. skupiny stranok
	 *
	 * @param searchDocId	Identifikator stranky, na ktorej zisti vyskyt klucovych slov
	 * @param groupIdsQuery	Retazec, ktory sa pridava na koniec query, zisti vyskyt klucovych slov v skupine stranok

	 * @return 					Vrati List, v ktorom budu ulozene dvojice: nazov klucoveho slova a pocet vyskytov na stranke resp. skupiny stranok
	 */
	public static List<Column> getNumberSeoKeywordsOnPage(int searchDocId, String groupIdsQuery)
	{
        if (groupIdsQuery == null) return new ArrayList<>();
        FilterHeaderDto filter = new FilterHeaderDto();
        filter.setWebPageId(searchDocId);
        filter.setRootGroupIdQuery(groupIdsQuery);
        List<Column> result = new ArrayList<>();
        for (var row : SeoService.getNumberKeywordsTableData(filter)) {
            Column col = new Column();
            col.setColumn1(row.getName());
            col.setIntColumn2(row.getNumberOfPages());
            col.setIntColumn1(row.getNumberOfKeywords());
            col.setIntColumn3(row.getNumberOfKeywordsSubstring());
            result.add(col);
        }
        return result;
	}

    public static int getNumberSubstringNoBoundary(String src, String subString) {
        return src == null ? -1 : StringUtils.countMatches(src, subString);
    }


	/**
	 * Funkcia, ktora vrati vsetkych roznych pouzivatelov, ktori pridali klucove slovo kvoli moznosti filtracie
	 *
	 * @return zoznam unikatnych pouzivatelov, ktori pridali klucove slovo
	 */
	public static List<Column> getUniqueAuthors()
	{
		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;

		List<Column> seoUsers = new ArrayList<>();
		String sql = "SELECT DISTINCT author FROM seo_keywords WHERE domain_id = ?";
		int tempAuthor;

		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement(sql);
			ps.setInt(1, CloudToolsForCore.getDomainId());
			rs = ps.executeQuery();

			while (rs.next())
			{
				Column seoUser = new Column();
				tempAuthor = rs.getInt("author");
				seoUser.setIntColumn1(tempAuthor);
				seoUser.setColumn1(UsersDB.getUser(tempAuthor).getFullName());

				seoUsers.add(seoUser);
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

		return (seoUsers);
	}

	/**
	 * Funkcia, ktora vrati vsetky rozne domeny, pre ktore sa pridali klucove slova kvoli moznosti filtracie
	 *
	 * @return zoznam unikatnych domen, pre ktore sa pridali klucove slova
	 */
    public static List<String> getUniqueDomains() {
        return keywordValues("SELECT DISTINCT domain FROM seo_keywords WHERE domain_id=?");
    }


	/**
	 * Funkcia, ktora vrati vsetky rozne vyhladavace, pre ktore sa pridali klucove slova kvoli moznosti filtracie
	 *
	 * @return zoznam unikatnych vyhladavacov, pre ktore sa pridali klucove slova
	 */
    public static List<String> getUniqueSearchBots() {
        return new ComplexQuery().setSql("SELECT DISTINCT search_bot FROM seo_keywords WHERE domain_id=?")
            .setParams(CloudToolsForCore.getDomainId()).list(rs -> DB.getDbString(rs, "search_bot"));
    }


	/**
 	 * Vymaze klucove slovo z tabulky seo_keywords
 	 *
 	 * @param seoKeywordId - identifikacne cislo klucoveho slova, ktore chceme vymazat
 	 * @return true ak vymazanie z databazy prebehlo v poriadku, inak false
 	 */
	public static boolean deleteSeoKeyword(int seoKeywordId)
	{
		boolean returnValue = false; //neuspech

		Connection db_conn = null;
		PreparedStatement ps = null;
		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("DELETE FROM seo_keywords" + UNMEASURED_STANDALONE);
			ps.setInt(1, seoKeywordId);
			ps.setInt(2, CloudToolsForCore.getDomainId());

			int delRows = ps.executeUpdate();

			if (delRows > 0)
				returnValue = true;

			ps.close();
			db_conn.close();
			ps = null;
			db_conn = null;
		}
		catch (SQLException e)
		{
			returnValue = false; // nepodarilo sa vymazat
			sk.iway.iwcm.Logger.error(e);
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
		return returnValue;
	}

	/**
	 * Ulozi nove klucove slovo do databazy
	 *
	 * @param  	seoKeyword		bean s vlastnostami klucoveho slova
	 * @param	loggedUserId 	pouzivatel, ktory slovo vytvoril a ulozil
	 * @return	true, ak sa zapis zaznamu do tabulky prebehne v poriadku, inak false
	 */
	public static boolean saveSeoKeyword(SeoKeyword seoKeyword, int loggedUserId)
	{
		boolean saveOK = false;

		if (seoKeyword == null)
			return saveOK;

		Connection db_conn = null;
		PreparedStatement ps = null;
		try
		{
			String sql = "INSERT INTO seo_keywords (name, domain, created_time, author, search_bot, domain_id) VALUES (?, ?, ?, ?, ?, ?)";

			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement(sql);

			int psCounter = 1;
			ps.setString(psCounter++, seoKeyword.getName());
			ps.setString(psCounter++, seoKeyword.getDomain());
			ps.setTimestamp(psCounter++, new Timestamp(Tools.getNow()));
			ps.setInt(psCounter++, loggedUserId);
			ps.setString(psCounter++, seoKeyword.getSearchBot());
			ps.setInt(psCounter, CloudToolsForCore.getDomainId());

			int insRows = ps.executeUpdate();

			if (insRows > 0)
				saveOK = true;

			ps.close();
			db_conn.close();
			ps = null;
			db_conn = null;

		}
		catch (Exception ex)
		{
			saveOK = false;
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
	 * Updejtne informacie o klucovom slove
	 *
	 * @param  	seoKeyword		bean s vlastnostami klucoveho slova
	 * @param	loggedUserId 	pouzivatel, ktory slovo vytvoril a ulozil
	 * @param	seoKeywordId	id klucoveho slova, ktore chceme aktualizovat
	 *
	 * @return	true, ak sa zapis zaznamu do tabulky prebehne v poriadku, inak false
	 */
	public static boolean saveSeoKeyword(SeoKeyword seoKeyword, int loggedUserId, int seoKeywordId)
	{
		boolean saveOK = false;

		if (seoKeyword == null)
			return saveOK;

		Connection db_conn = null;
		PreparedStatement ps = null;
		try
		{
			String sql = "UPDATE seo_keywords SET name = ?, domain = ?, created_time = ?, author = ?, search_bot = ?"
				+ UNMEASURED_STANDALONE;

			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement(sql);

			int psCounter = 1;
			ps.setString(psCounter++, seoKeyword.getName());
			ps.setString(psCounter++, seoKeyword.getDomain());
			ps.setTimestamp(psCounter++, new Timestamp(Tools.getNow()));
			ps.setInt(psCounter++, loggedUserId);
			ps.setString(psCounter++, seoKeyword.getSearchBot());
			ps.setInt(psCounter++, seoKeywordId);
			ps.setInt(psCounter, CloudToolsForCore.getDomainId());

			int insRows = ps.executeUpdate();

			if (insRows > 0)
				saveOK = true;

			ps.close();
			db_conn.close();
			ps = null;
			db_conn = null;

		}
		catch (Exception ex)
		{
			saveOK = false;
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
	 * Skontroluje, ci dane klucove slovo sa uz nenachadza v databaze
	 *
	 * @param 	seoKeyword bean s vlastnostami klucoveho slova (nazov, domena a vyhladavac)
	 * @return	true, ak sa klucove slovo v tabulke nenachadza, inak false
	 */
	public static boolean isKeywordNonExist(SeoKeyword seoKeyword)
	{
		boolean returnValue = true;

		Connection db_conn = null;
		PreparedStatement ps = null;
		ResultSet rs = null;
		try
		{
			String sql = "SELECT * FROM seo_keywords WHERE name = ? AND domain = ? AND search_bot = ? AND domain_id = ?";

			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement(sql);

			ps.setString(1, seoKeyword.getName());
			ps.setString(2, seoKeyword.getDomain());
			ps.setString(3, seoKeyword.getSearchBot());
			ps.setInt(4, CloudToolsForCore.getDomainId());

			rs = ps.executeQuery();
			if (rs.next())
				returnValue = false;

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

		return returnValue;
	}

	/**
	 * Funkcia, ktora vrati zoznam nazvov klucovych slov v tvare ('keyword1', 'keyword2', ... , 'keywordN') kvoli
	 * doplneniu do sql query ku klauzule IN vo funkcii StatDB.getKeywordsBarData()
	 *
	 * @return zoznam nazvov klucovych slov zapisanych za sebou v Stringu oddelenych ciarkami
	 */
	public static String getKeywordsInQuery()
	{
		return "(SELECT name FROM seo_keywords WHERE domain_id = " + CloudToolsForCore.getDomainId() + ")";
	}

	/**
	 * Funkcia, ktora vrati zoznam nazvov klucovych slov v poli String[] - vyuzitie v triede StatDB a vo funkcii
	 * getKeywordsBarData na vykreslenie grafu
	 *
	 * @return zoznam nazvov klucovych slov zapisanych v poli String[]
	 */
	public static String[] getKeywordsNameInArray()
	{
		return getDistinctSeoKeywords().toArray(String[]::new);
	}

	/**
	 * Funkcia, ktora vrati zoznam nazvov klucovych slov oddelenych bodkociarkou - vyuzitie v triede
	 * EditorForm pri nastavovani defaultnych klucovych slov pre kazdy dokument
	 * @return
	 */
	public static String getKeywordNames()
	{
		StringBuilder text = new StringBuilder();

		for (String keyword : getKeywordsNameInArray())
			text.append(keyword).append(';');

		return text.toString();
	}

	/**
	 * Funkcia, ktora precisti zadanu domenu pre dane klucove slovo o substring "www" a "http://" pripadne ich kombinaciu
	 * kvoli jedinecnosti klucovych slov, ktore sa identifikuju prave dvojicou nazov domena
	 *
	 * @param 	seoKeyword bean klucoveho slova
	 * @return	bean {@link SeoKeyword} s upravenou domenou
	 */
	public static SeoKeyword cleanupDomain(SeoKeyword seoKeyword)
	{
		String domain = seoKeyword.getDomain();
		domain = Tools.replace(domain, "http://", "");
		domain = Tools.replace(domain, "www.", "");

		seoKeyword.setDomain(domain);

		return (seoKeyword);
	}
}
