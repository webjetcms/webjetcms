<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8" import="sk.iway.iwcm.*" %>
<%@ taglib uri="/WEB-INF/iway.tld" prefix="iway" %>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<%@ taglib uri="/WEB-INF/displaytag.tld" prefix="display" %>
<%@page import="sk.iway.iwcm.Tools"%>
<%@page import="sk.iway.iwcm.doc.DocDB"%>
<%@ page import="sk.iway.iwcm.doc.DocDetails" %>
<iwcm:checkLogon admin="true"/>
<%
int docId = Tools.getIntValue(Tools.getRequestParameter(request, "docid"), -1);
int historyId = Tools.getIntValue(Tools.getRequestParameter(request, "historyid"), -1);
sk.iway.iwcm.doc.DocDetails authorizedHistory = sk.iway.iwcm.doc.HistoryAccess.getHistory(docId, historyId, sk.iway.iwcm.users.UsersDB.getCurrentUser(request));
if (authorizedHistory == null) {
    response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN);
    out.clearBuffer();
    return;
}
%>

<iwcm:menu notName="menuWebpages">
	<%
	response.sendRedirect("/admin/403.jsp");
	if (true) return;
	%>
</iwcm:menu>
<iwcm:menu name="menuWebpages">
<html>
<head>
	<meta http-equiv="Content-type" content="text/html;charset=<%=(String)request.getAttribute("SetCharacterEncodingFilter.encoding")%>">
	<title>WebJET CMS</title>
</head>

<script type="text/javascript" >
// Synchronization must bypass smooth scrolling in the page template: animation
// steps would otherwise scroll the source frame back through the opposite handler.
function  syncScroll()
{
	if (window.frames["left"].scrollX!=undefined)
	{
		parent.frames["right"].scrollTo({left: parent.frames["left"].scrollX, top: parent.frames["left"].scrollY, behavior: "instant"});
	}
	else if (window.frames["left"].document.documentElement)
	{
		window.frames["right"].scrollTo({left: window.frames["left"].document.documentElement.scrollLeft, top: window.frames["left"].document.documentElement.scrollTop, behavior: "instant"});
  	}
	else
	{
		window.frames["right"].scrollTo({left: parent.window.frames["left"].document.body.scrollLeft, top: parent.window.frames["left"].document.body.scrollTop, behavior: "instant"});
	}
}
function  syncScrollRight()
{
	if (parent.frames["right"].scrollX!=undefined)
	{
		window.frames["left"].scrollTo({left: parent.frames["right"].scrollX, top: parent.frames["right"].scrollY, behavior: "instant"});
	}
	else if (window.frames["right"].document.documentElement)
	{
		window.frames["left"].scrollTo({left: window.frames["right"].document.documentElement.scrollLeft, top: window.frames["right"].document.documentElement.scrollTop, behavior: "instant"});
  	}
	else
	{
		window.frames["left"].scrollTo({left: parent.window.frames["right"].document.body.scrollLeft, top: parent.window.frames["right"].document.body.scrollTop, behavior: "instant"});
	}
}
function setupScroll()
{
	window.frames["right"].window.onscroll=syncScrollRight; //firefox
	window.frames["right"].document.body.onscroll=syncScrollRight; //ie
	if (window.frames["right"].document.documentElement) window.frames["right"].document.documentElement.onscroll=syncScrollRight;
	window.frames["left"].window.onscroll=syncScroll;
	window.frames["left"].document.body.onscroll=syncScroll;
	if (window.frames["left"].document.documentElement) window.frames["left"].document.documentElement.onscroll=syncScroll;
}
</script>

<%
boolean isNewDoc = false;
String onlyBody = Tools.getRequestParameter(request, "onlyBody") != null ? "&forwarddoccompare=true" : "";
String domain = DocDB.getInstance().getDomain(docId);
if (Tools.isNotEmpty(domain))
{
	session.setAttribute("preview.editorDomainName", domain);
}

String rightFrameKey = "editor.compafe.history_version";
if (request.getAttribute("isApprove")!=null) rightFrameKey = "editor.compare.to_approve_version";


String framesetSize = "*,*,300";

//overenie, ci sa nejedna o novu stranku
    {
        DocDB docDB = DocDB.getInstance();
        DocDetails doc = docDB.getDoc(docId);
        if (doc != null)
        {
            DocDetails history = authorizedHistory;
			if (history != null) {
				//out.println(doc.getDateCreated()+" vs " + history.getDateCreated());
				long abs = Math.abs(doc.getDateCreated() - history.getDateCreated());
				if (abs < (1000))
				{
					request.setAttribute("historyEqualsDoc", "1");
					isNewDoc = true;
					framesetSize = "*,300";
				}
			}
        }
    }
%>

<iwcm:present name="isApprove">
	<frameset rows="*,100" cols="*" BORDERCOLOR="#edeff1" border="1" frameborder="1" framespacing="0">
</iwcm:present>

	<frameset cols="<%=framesetSize%>" onload="setupScroll()" border="3" BORDERCOLOR="#edeff1">
        <iwcm:empty name="historyEqualsDoc">
			<frameset rows="75,*" cols="*" BORDERCOLOR="#edeff1" border="1" frameborder="1" framespacing="0">
				<frame name="leftTop" src="/admin/doc_compare_top.jsp?textKey=editor.compare.actual_version&docid=<%=docId %>&historyid=<%=historyId %>&actual=true<%=onlyBody%>" scrolling="no" BORDERCOLOR="#edeff1">
				<frame name="left" id="left"  src="/showdoc.do?docid=<%=Tools.getIntValue(Tools.getRequestParameter(request, "docid"),-1)%>&NO_WJTOOLBAR=true<%=onlyBody%>">
			</frameset>
        </iwcm:empty>
		<frameset rows="75,*" cols="*" BORDERCOLOR="#edeff1" border="1" frameborder="1" framespacing="0">
			<frame name="rightTop" src="/admin/doc_compare_top.jsp?textKey=<%=rightFrameKey %>&docid=<%=docId %>&historyid=<%=historyId+onlyBody%>" scrolling="no" BORDERCOLOR="#edeff1">
			<frame name="right"  id="right"  src="/showdoc.do?docid=<%=Tools.getIntValue(Tools.getRequestParameter(request, "docid"),-1)%>&historyid=<%=historyId%>&NO_WJTOOLBAR=true<%=onlyBody%>">
		</frameset>
		<frame name="diff" id="diff" border="5" src="/admin/doc_attr_diff.jsp?docid=<%=Tools.getIntValue(Tools.getRequestParameter(request, "docid"),-1)%>&historyid=<%=historyId%>&new=<%=isNewDoc%>" scrolling="auto" BORDERCOLOR="#edeff1">
	</frameset>

<iwcm:present name="isApprove">
		<frame name="approveFormId"  id="approveFormId" src="/admin/approve_form.jsp?docid=<%=docId%>&historyid=<%=historyId%>" scrolling="no" >
	</frameset>
</iwcm:present>


<noframes><body bgcolor="#FFFFFF" text="#000000">

</body></noframes>
</html>
</iwcm:menu>
