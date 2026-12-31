<%@ taglib prefix="iwcm" uri="/WEB-INF/iwcm.tld"%><iwcm:checkLogon admin="true" perms="cmp_sync"/>
<%@page pageEncoding="utf-8"%>
<%@page import="sk.iway.iwcm.Encoding"%>
<%@page import="sk.iway.iwcm.Identity"%>
<%@page import="sk.iway.iwcm.Tools"%>
<%@page import="sk.iway.iwcm.i18n.Prop"%>
<%@page import="sk.iway.iwcm.sync.export.SyncFileRollback"%>
<%@page import="sk.iway.iwcm.system.stripes.CSRF"%>
<%@page import="sk.iway.iwcm.users.UsersDB"%>
<%
Encoding.setResponseEnc(request, response, "text/html");
Identity user = UsersDB.getCurrentUser(session);
if (!SyncFileRollback.canRestore(user) || !"POST".equals(request.getMethod()) || !CSRF.verifyTokenAndDeleteIt(request))
{
	response.sendError(403);
	return;
}
CSRF.writeCsrfTokenInputFiled(session, out);
%>
<script>
	if (window.frameElement?.name === "log_iframe") {
		parent.document.forms.rollbackFilesForm.elements.__token.value = document.querySelector("input[name=__token]").value;
	}
</script>
<%

String version = Tools.getParameter(request, "rollback");
Prop prop = Prop.getInstance(request);
if (Tools.isEmpty(version))
{
	out.print(prop.getText("components.rollback_web_pages.noSelected"));
	return;
}

try
{
	SyncFileRollback.Result result = SyncFileRollback.restore(user, version);
	if (result == null)
	{
		out.print(prop.getText("components.rollback_web_pages.noExist"));
		return;
	}
	if (result.restored() > 0)
		out.print("<br>Nahradenie súborov prebehlo bez problémov. Počet súborov: " + result.restored() + "<br>");
	if (result.deleted() > 0)
		out.print("<br>Vymazanie súborov prebehlo bez problémov. Počet súborov: " + result.deleted() + "<br>");
	out.print("<br>Rollback skončil, vymazanie zálohy prebehlo úspešne.");
}
catch (Exception e)
{
	sk.iway.iwcm.Logger.error(e);
	out.print(prop.getText("components.sync.export-import.rollbackFailed"));
}
out.print("<script language='javascript'>window.scrollBy(0,1000);</script>");
%>
