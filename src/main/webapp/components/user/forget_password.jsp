<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8" import="sk.iway.iwcm.*,sk.iway.iwcm.doc.*,sk.iway.iwcm.users.*,java.util.*"%>
<%@ page import="sk.iway.iwcm.tags.support.ResponseUtils" %>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<%@ taglib uri="/WEB-INF/iway.tld" prefix="iway" %>
<%

String lng = PageLng.getUserLng(request);
pageContext.setAttribute("lng", lng);

String loginName = request.getParameter("loginName");
String formLoginName = new PageParams(request).getIntValue("cacheMinutes", 0) > 0 ? "" : Tools.getStringValue(loginName, "");
if ("POST".equals(request.getMethod()) && Tools.isNotEmpty(loginName))
{
	UsersDB.sendPassword(request, loginName);
%>
	<iwcm:present name="error.logon.user.blocked">
		<p class="alert alert-danger"><iwcm:text key="checkform.fail_probablySpamBot"/></p>
	</iwcm:present>
	<iwcm:notPresent name="error.logon.user.blocked">
		<br />
		<iwcm:text key='<%=Constants.getBoolean("passwordUseHash") ? "logon.hash.lost_password_send_success" : "logon.lost_password_send_success"%>' param1=""/>
		<br />
	</iwcm:notPresent>
<% } %>

<form name="passwdSendForm" method="post" action="<%=PathFilter.getOrigPath(request)%>">
	<%if(Constants.getBoolean("passwordUseHash")){%>
		<iwcm:text key="components.user.hash.forgot_password"/>.
	<%}else{%>
		<iwcm:text key="components.user.forgot_password"/>.
	<%}%>
	<br />
	<iwcm:text key="components.user.forgot_password.name"/> / <iwcm:text key="components.user.email"/>: <input class="input" type="text" name="loginName" value='<%=ResponseUtils.filter(formLoginName)%>'/>
	<br />

	<a href="javascript:document.passwdSendForm.submit();"><iwcm:text key="components.user.send_login_info"/></a>.

	<input type=hidden name="docid" value="<%=sk.iway.iwcm.tags.support.ResponseUtils.filter(request.getParameter("docid"))%>" />
</form>
