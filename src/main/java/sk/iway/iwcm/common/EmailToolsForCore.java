package sk.iway.iwcm.common;

import java.io.IOException;
import java.net.URI;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.Date;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.dmail.Sender;
import sk.iway.iwcm.stat.StatDB;

public class EmailToolsForCore {
    /**
     * sem sa uklada hash o aktualnom userovi, kontroluje to ShowDocAction
     * (ak sa v url nachadza id pouzivatela pre jeho prihlasenie)
     */
    public static String ACTUAL_USER_HASH = null;

    public static boolean deleteUnsubscribedEmail(String email)
    {
        try
        {
            new SimpleQuery().execute("DELETE FROM emails_unsubscribed WHERE email = ? AND domain_id=?", email, CloudToolsForCore.getDomainId());
            Adminlog.add(Adminlog.TYPE_DATA_DELETING, "Unsubscribed email deleted, email="+email, -1, -1);
            return true;
        }
        catch (Exception e)
        {
            sk.iway.iwcm.Logger.error(e);
            return false;
        }
    }

    public static boolean addUnsubscribedEmail(String email)
    {
        if (!deleteUnsubscribedEmail(email))//najprv skusi email vymazat, ak uz existuje
            return false;

        try
        {
            new SimpleQuery().execute("INSERT INTO emails_unsubscribed (email, create_date, domain_id) VALUES (?,?,?)", email, new Date(), CloudToolsForCore.getDomainId());
            return true;
        }
        catch (Exception e)
        {
            sk.iway.iwcm.Logger.error(e);
            return false;
        }
    }

    public static boolean deleteUnsubscribedEmail(int id)
    {
        try
        {
            new SimpleQuery().execute("DELETE FROM emails_unsubscribed WHERE emails_unsubscribed_id = ? AND domain_id=?", id, CloudToolsForCore.getDomainId());
            Adminlog.add(Adminlog.TYPE_DATA_DELETING, "Unsubscribed email deleted, id="+id, id, -1);
            return true;
        }
        catch (Exception e)
        {
            sk.iway.iwcm.Logger.error(e);
            return false;
        }
    }

    public static void addStatOpen(int emailId)
    {
        if(emailId < 0){
            Logger.debug(EmailToolsForCore.class, "email id lesser than 0, can't add stat open!");
            return;
        }

        Date seenDate = new SimpleQuery().forDate("SELECT seen_date FROM emails WHERE email_id = ?", emailId);
        if(seenDate == null){
            Logger.debug(EmailToolsForCore.class, "Adding seend email stat");
            new SimpleQuery().execute("UPDATE emails SET seen_date = ? where email_id = ?", new Timestamp(System.currentTimeMillis()),emailId);
        }

    }

    /**
     * Records campaign opens and clicks for the requested path.
     * @return true if a redirect or an error response was sent and the filter must stop
     */
    public static boolean handleDmailTracking(String path, HttpServletRequest request, HttpServletResponse response) throws IOException
    {
        String trackGif = Constants.getString("dmailTrackopenGif");
        if (Tools.isNotEmpty(trackGif) && path.contains(trackGif))
        {
            int emailId = Tools.getIntValue(request.getParameter("emailId"), -1);
            if (emailId > 0) addStatOpen(emailId);
        }

        String clickHash = request.getParameter(Constants.getString("dmailStatParam"));
        if (Tools.isEmpty(clickHash)) return false;

        int emailId = Sender.getEmailIdFromClickHash(clickHash);
        if (emailId < 1) return false;

        String extURL = request.getParameter("extURL");
        if (Tools.isEmpty(extURL))
        {
            addStatClick(emailId, path, request.getQueryString(), request, response);
            return false;
        }

        redirectDmailClick(emailId, extURL, request, response);
        return true;
    }

    /** Applies the current campaign link policy after the email identifier has been verified. */
    public static void redirectDmailClick(int emailId, String extURL, HttpServletRequest request, HttpServletResponse response) throws IOException
    {
        String target = null;
        try
        {
            // Older links may carry a plain URL. Sender encodes the destination with Base64 and uses | for padding.
            if (!extURL.startsWith("/") && !extURL.regionMatches(true, 0, "http", 0, 4))
                extURL = Tools.base64Decode(extURL.replace('|', '='));

            URI uri = URI.create(extURL);
            if (!uri.isAbsolute())
                target = LocalRedirect.getPath(extURL, request.getContextPath());
            else if (Constants.getBoolean("replaceExternalLinks") && uri.getHost() != null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())))
                target = extURL;
        }
        catch (IllegalArgumentException ex)
        {
            // Malformed Base64 or URI.
        }
        if (target == null)
        {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        addStatClick(emailId, target, request.getQueryString(), request, response);
        response.sendRedirect(target);
    }

    /**
     * Zaznamena statistiku kliknutia z emailu
     * @param emailId
     */
    public static void addStatClick(int emailId, String url, String params, HttpServletRequest request, HttpServletResponse response)
    {
        if (Tools.isNotEmpty(params))
        {
            try
            {
                //webjetDmsp= je vzdy na konci parametrov
                int i = params.indexOf(Constants.getString("dmailStatParam"));
                if (i > 0)
                {
                    url = url + "?" + params.substring(0, i);
                    if (url.endsWith("&"))
                        url = url.substring(0, url.length()-1);
                }
            }
            catch (RuntimeException e)
            {
                sk.iway.iwcm.Logger.error(e);
            }
        }

        Connection db_conn = null;
        PreparedStatement ps = null;
        try
        {
            db_conn = DBPool.getConnection();
            ps = db_conn.prepareStatement("INSERT INTO emails_stat_click (email_id, link, click_date, session_id, browser_id) VALUES (?, ?, ?, ?, ?)");
            ps.setInt(1, emailId);
            ps.setString(2, DB.prepareString(url, 255));
            ps.setTimestamp(3, new Timestamp(Tools.getNow()));
            ps.setLong(4, StatDB.getSessionId(request));
            ps.setLong(5, StatDB.getBrowserId(request, response));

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
                sk.iway.iwcm.Logger.error(ex2);
            }
        }
    }
}
