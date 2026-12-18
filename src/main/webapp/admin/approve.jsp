<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8" import="sk.iway.iwcm.Tools" %>
<%@ taglib uri="/WEB-INF/iway.tld" prefix="iway" %>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<iwcm:checkLogon admin="true"/>
<%
int docId = Tools.getIntValue(Tools.getRequestParameter(request, "docid"), -1);
int historyId = Tools.getIntValue(Tools.getRequestParameter(request, "historyid"), -1);
sk.iway.iwcm.doc.DocDetails authorizedHistory = sk.iway.iwcm.doc.HistoryAccess.getHistory(docId, historyId, sk.iway.iwcm.users.UsersDB.getCurrentUser(request));
if (authorizedHistory == null) {
    response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN);
    out.clearBuffer();
    %><iwcm:text key="approve.allready_approved"/><%
    return;
}
%>

<%

request.setAttribute("isApprove", "true");
pageContext.include("/admin/doc_compare.jsp");

%>
