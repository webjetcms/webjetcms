package sk.iway.iwcm.system.stripes;

import net.sourceforge.stripes.util.CryptoUtil;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.Tools;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.jsp.JspWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * Stores CSRF tokens in two session lists, each limited by {@code csrfMaxTokensInSession}.
 * Newly issued tokens use the original list in issuance order. The first successful AJAX check
 * moves a token to the reusable list. Later AJAX checks move it to the end of that list.
 * Each list evicts its oldest entry independently, so issuing form tokens cannot evict an active
 * AJAX token. A single-use check consumes the token from either list, including after promotion.
 * Every changed list is written back to the session so Redis can replicate it.
 *
 *@Title        webjet7
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2014
 *@author       $Author: jeeff jeeff $
 *@version      $Revision: 1.3 $
 *@created      Date: 5.3.2014 16:54:56
 *@modified     $Date: 2004/08/16 06:26:11 $
 */
public class CSRF
{
	/** Newly issued tokens, also used by sessions created before the reusable list was introduced. */
	private static final String SESSION_KEY = "webjet-csrf-tokens-list";

	/** Tokens verified by AJAX, ordered from least to most recently used. */
	private static final String AJAX_SESSION_KEY = "webjet-csrf-ajax-tokens-list";

	private static final String PARAMETER_NAME = "__token";


	/**
	 * Zapise input pole do formularu, vola sa priamo vo FormTag
	 * @param session
	 * @param out
	 */
	public static void writeCsrfTokenInputFiled(HttpSession session, JspWriter out)
	{
		try
		{
			out.write(getCsrfTokenInputFiled(session));
		}
		catch (Exception e)
		{
			sk.iway.iwcm.Logger.error(e);
		}
	}

	/**
	 * Vrati CSRF input field ktory sa vlozi do formularu
	 * @param session
	 * @return
	 */
	public static String getCsrfTokenInputFiled(HttpSession session)
	{
		return getCsrfTokenInputFiled(session, true);
	}

	/**
	 * Vrati CSRF input field ktory sa vlozi do formularu
	 * @param session
	 * @param saveToSession - ak je true, aj sa ulozi na verifikaciu, false sa pouziva pre obfuscovanu verziu pre boty vo WriteTagu
	 * @return
	 */
	public static String getCsrfTokenInputFiled(HttpSession session, boolean saveToSession)
	{
		StringBuilder out = new StringBuilder();

		String token = getCsrfToken(session, saveToSession);

		out.append("<input type=\"hidden\" name=\"");
		out.append(PARAMETER_NAME);
		out.append("\" value=\"");
		out.append(token);
		out.append("\" />");

		return out.toString();
	}

	/**
	 * Vrati CSRF token pre vlozenie do formularu
	 * @param session
	 * @param saveToSession
	 * @return
	 */
	public static String getCsrfToken(HttpSession session, boolean saveToSession)
	{
		String token = CryptoUtil.encrypt(session.getId()+"-"+Tools.getNow());
		if (saveToSession)
		{
			synchronized (session)
			{
				appendToken(session, SESSION_KEY, getTokenList(session, SESSION_KEY), token);
			}
		}

		return token;
	}


	/**
	 * Verifikuje a nasledne zmaze aby sa znova nedal pouzit token v session
	 * @param request
	 * @return
	 */
	public static boolean verifyTokenAndDeleteIt(HttpServletRequest request)
	{
		String[] parameterValues = request.getParameterValues(PARAMETER_NAME);
		if (parameterValues != null) {
			for (String parameterValue : parameterValues) {
				if (verifyToken(request.getSession(), parameterValue, true)) {
					return true;
				}
			}
		}

		return false;
	}

	/**
	 * Verifikuje a nasledne zmaze aby sa znova nedal pouzit token v session
	 * @param session
	 * @param tokenValue - CSRF token
	 * @return
	 */
	public static boolean verifyTokenAndDeleteIt(HttpSession session, String tokenValue)
	{
		return verifyToken(session, tokenValue, true);
	}

	/**
	 * Verifikuje token v session, pouzit "iba" pri Ajax-ovych volaniach,
	 * Token sa nemaze po pouziti.
	 *
	 * @param request
	 * @return
	 */
	public static boolean verifyTokenAjax(HttpServletRequest request)
	{
		String tokenValue = request.getParameter(PARAMETER_NAME);
		return verifyTokenAjax(request.getSession(), tokenValue);
	}

	/**
	 * Verifikuje token v session, pouzit "iba" pri Ajax-ovych volaniach,
	 * Token sa nemaze po pouziti.
	 * @param session
	 * @param tokenValue - hodnota tokenu
	 * @return
	 */
	public static boolean verifyTokenAjax(HttpSession session, String tokenValue)
	{
		return verifyToken(session, tokenValue, false);
	}

	/** Checks both lists under the same session lock used for issuance, so local requests cannot interleave updates. */
	private static boolean verifyToken(HttpSession session, String tokenValue, boolean deleteToken)
	{
		if (Tools.isEmpty(tokenValue))
		{
			RequestBean.addError("CSRF token is empty");
			return false;
		}

		if (session == null)
		{
			RequestBean.addError("CSRF list in session is empty");
			return false;
		}

		try
		{
			synchronized (session)
			{
				List<String> ajaxTokens = getTokenList(session, AJAX_SESSION_KEY);
				int position = ajaxTokens.lastIndexOf(tokenValue);
				if (position >= 0 && !deleteToken)
				{
					if (position < ajaxTokens.size() - 1)
					{
						ajaxTokens.remove(position);
						appendToken(session, AJAX_SESSION_KEY, ajaxTokens, tokenValue);
					}
					return true;
				}

				List<String> issuedTokens = getTokenList(session, SESSION_KEY);
				boolean wasIssued = issuedTokens.removeIf(tokenValue::equals);
				if (wasIssued)
				{
					Tools.sessionSetAttribute(session, SESSION_KEY, issuedTokens);
					if (!deleteToken) appendToken(session, AJAX_SESSION_KEY, ajaxTokens, tokenValue);
				}

				if (deleteToken && position >= 0)
				{
					ajaxTokens.remove(position);
					Tools.sessionSetAttribute(session, AJAX_SESSION_KEY, ajaxTokens);
					return true;
				}

				if (wasIssued) return true;
				if (issuedTokens.isEmpty() && ajaxTokens.isEmpty()) RequestBean.addError("CSRF list in session is empty");
				else RequestBean.addError("CSRF token not found, tokenList.size="+issuedTokens.size()+" ajaxTokenList.size="+ajaxTokens.size());
			}
		}
		catch (Exception e)
		{
			sk.iway.iwcm.Logger.error(e);
			RequestBean.addError("CSRF token error "+e.getMessage());
		}

		return false;
	}

	/** Reads the session list or returns an empty list to be stored on its first insertion. */
	@SuppressWarnings("unchecked")
	private static List<String> getTokenList(HttpSession session, String key)
	{
		List<String> tokens = (List<String>)Tools.sessionGetAttribute(session, key);
		return tokens == null ? new ArrayList<>() : tokens;
	}

	/** Appends the newest token, trims the oldest entries and publishes the change for Redis. */
	private static void appendToken(HttpSession session, String key, List<String> tokens, String token)
	{
		tokens.add(token);
		int limit = Math.max(0, Constants.getInt("csrfMaxTokensInSession"));
		if (tokens.size() > limit) tokens.subList(0, tokens.size() - limit).clear();
		Tools.sessionSetAttribute(session, key, tokens);
	}

	/**
	 * Vrati meno parametra aj s CSRF tokenom pre vlozenie do url ako parameter
	 * @param session
	 * @param saveToSession
	 * @return
	 */
	public static String getCSRFTokenQuery(HttpSession session, boolean saveToSession){
		return PARAMETER_NAME + "=" + getCsrfToken(session,saveToSession);
	}

	/**
	 * Returns CSRF token parameter name
	 * @return
	 */
	public static String getParameterName() {
		return PARAMETER_NAME;
	}
}
