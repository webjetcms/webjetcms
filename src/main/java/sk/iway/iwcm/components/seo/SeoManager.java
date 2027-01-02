package sk.iway.iwcm.components.seo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import sk.iway.iwcm.DB;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.database.ComplexQuery;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.seo.rest.SeoService;
import sk.iway.iwcm.stat.StatWriteBuffer;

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
	// Preserve keywords with a measurement history or a last known rank when deleting pages.
	private static final String UNMEASURED = " AND COALESCE(actual_position, -1) <= 0"
		+ " AND NOT EXISTS (SELECT 1 FROM seo_google_position WHERE keyword_id=seo_keywords.seo_keyword_id)";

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
}
