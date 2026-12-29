<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8" %><%@page import="sk.iway.iwcm.Tools"%>
<%@ page import="sk.iway.iwcm.tags.support.ResponseUtils" %>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<%@ taglib uri="/WEB-INF/iway.tld" prefix="iway" %>
<%

String afterLogonRedirect = (String)request.getAttribute("afterLogonRedirect");
if (afterLogonRedirect == null) {
    afterLogonRedirect = (String)session.getAttribute("logonDownloadUrl");
    session.removeAttribute("logonDownloadUrl");
}
String docRedirect = "/";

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

String downloadUrlHtml = ResponseUtils.filter(Tools.addParameterToUrlNoAmp(afterLogonRedirect, "rnd", String.valueOf(Tools.getNow())));
%>

<html>
	<head>
		<meta http-equiv='refresh' content='1; url=<%=downloadUrlHtml%>'>
	</head>
	<body>
	   <iwcm:text key="components.urlredirects.downloadWillStartShortly"/> <a href="<%=downloadUrlHtml%>"><%=ResponseUtils.filter(afterLogonRedirect)%></a>.
	   <br><br>
	   <a href="<%=docRedirect%>"><iwcm:text key="gallery.back"/></a>	
	</body>
</html>
