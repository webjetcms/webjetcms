<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8" %><%@page import="sk.iway.iwcm.Tools,sk.iway.iwcm.tags.support.ResponseUtils"%>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<%@ taglib uri="/WEB-INF/iway.tld" prefix="iway" %>
<%

String afterLogonRedirect = (String)request.getAttribute("afterLogonRedirect");
if (afterLogonRedirect == null) {
    afterLogonRedirect = (String)session.getAttribute("logonDownloadUrl");
    session.removeAttribute("logonDownloadUrl");
}
String docRedirect = "/";
//aby sa zmenilo URL a subor sa nacital znova zo servera
String afterLogonRedirectRefreshed = afterLogonRedirect;
if (afterLogonRedirect != null) afterLogonRedirectRefreshed = ResponseUtils.filter(Tools.addParameterToUrlNoAmp(afterLogonRedirect, "rnd", String.valueOf(Tools.getNow())));

try
{
   //skus ziskaj posledne docid
   int last_doc_id = ((Integer) request.getSession().getAttribute("last_doc_id")).intValue();
   docRedirect = "/showdoc.do?docid="+last_doc_id;
}
catch (Exception ex)
{

}

if (afterLogonRedirect==null || afterLogonRedirect.equals("/"))
{
   response.sendRedirect(docRedirect);
   return;
}

%>

<html>
	<head>
		<meta http-equiv='refresh' content='1; url=<%=afterLogonRedirectRefreshed%>'>
	</head>
	<body>
	   <iwcm:text key="components.urlredirects.downloadWillStartShortly"/> <a href="<%=afterLogonRedirectRefreshed%>"><%=ResponseUtils.filter(afterLogonRedirect)%></a>.
	   <br><br>
	   <a href="<%=docRedirect%>"><iwcm:text key="gallery.back"/></a>	
	</body>
</html>