<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8" import="sk.iway.iwcm.*,sk.iway.iwcm.users.*,sk.iway.iwcm.stripes.RegUserAction" %>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<%@ taglib uri="/WEB-INF/iway.tld" prefix="iway" %>
<%

int userId = Tools.getIntValue(request.getParameter("userId"), -1);
String hash = request.getParameter("hash");

if (userId > 0 && Tools.isNotEmpty(hash))
{
	String message = RegUserAction.confirmRegistrationEmail(userId, hash, request);
	if ("user.authorize.success".equals(message)) request.setAttribute("authorizeOK", "true");
	sk.iway.iwcm.system.spring.oauth2.OAuth2LoginHelper.clearUserRedirects(session);
	%><iwcm:text key="<%=message%>"/><%
	return;
}
else if (userId == -1 && Tools.isNotEmpty(hash))
{
	//autorizacia dmailu
	String lng = PageLng.getUserLng(request);
	pageContext.setAttribute("lng", lng);
	Prop prop = Prop.getInstance(sk.iway.iwcm.Constants.getServletContext(), lng, false);
	System.out.println("mam hash: " + hash);
	UserDetails authorizedUser = UsersDB.authorizeEmail(request, hash);
	if (authorizedUser == null)
	{
		//zadany hash neexistuje, alebo nastala ina chyba
		%><iwcm:text key="dmail.subscribe.error_authorize_email"/><%
	}
	else
	{
		//podarilo sa nam ho nacitat
		%><iwcm:text key="dmail.subscribe.email_authorized"/><%
	}
	return;
}
%>

<%@page import="sk.iway.iwcm.i18n.Prop"%><iwcm:notPresent name="authorizeOK">
   <iwcm:text key="user.authorize.fail"/>
</iwcm:notPresent>
<iwcm:present name="authorizeOK">
   <iwcm:text key="user.authorize.success"/>
</iwcm:present>