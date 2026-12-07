<%@ page import="sk.iway.iwcm.Tools,sk.iway.iwcm.doc.DocHistoryRepository,sk.iway.iwcm.doc.HistoryAccess,sk.iway.iwcm.users.UsersDB" %>
<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8" %>
<%@ taglib uri="/WEB-INF/iway.tld" prefix="iway" %>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<iwcm:checkLogon admin="true"/>
<%
int docId = Tools.getIntValue(Tools.getRequestParameter(request, "docid"), -1);
int historyId = Tools.getIntValue(Tools.getRequestParameter(request, "historyid"), -1);
if (HistoryAccess.getHistory(docId, historyId, UsersDB.getCurrentUser(request)) == null) {
    response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN);
    out.clearBuffer();
    %><iwcm:text key="approve.del.history_unavailable"/><%
    return;
}
String selected = Tools.getRequestParameter(request, "lasthid");
int lastHistoryId = Tools.getIntValue(selected, -1);
if (selected != null && lastHistoryId != historyId &&
        (lastHistoryId < 1 || !Tools.getSpringBean("docHistoryRepository", DocHistoryRepository.class).existsByIdAndDocId((long) lastHistoryId, docId))) {
    response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
    out.clearBuffer();
    %><iwcm:text key="approve.del.history_unavailable"/><%
    return;
}
%>


<html>
<head>
<title><iwcm:text key="approve.page.title"/></title>
<meta http-equiv="Content-type" content="text/html;charset=<%=(String)request.getAttribute("SetCharacterEncodingFilter.encoding")%>">
</head>

<frameset rows="75,*,100" cols="*" BORDERCOLOR="#edeff1" border="1" frameborder="1" framespacing="0">
    <frame name="leftTop" src="/admin/doc_compare_top.jsp?textKey=editor.delete.deletePage&docid=<%=docId%>&historyid=<%=historyId%>&actual=true" scrolling="no" BORDERCOLOR="#edeff1">
    <frame name="bodyFrameId" id="bodyFrameId" src="/showdoc.do?docid=<%=docId%>&NO_WJTOOLBAR=true">
    <frame name="approveDelFormId" id="approveDelFormId" src="approve_form_delete.jsp?historyid=<%=historyId%>&docid=<%=docId%>" scrolling="no" noresize>
</frameset>
<noframes><body bgcolor="#FFFFFF" text="#000000">

</body></noframes>
</html>
