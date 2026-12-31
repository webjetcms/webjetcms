<%@ taglib prefix="iwcm" uri="/WEB-INF/iwcm.tld"%><iwcm:checkLogon admin="true" perms="cmp_sync"/>
<%@page import="java.io.InputStream"%>
<%@page import="org.json.JSONObject"%>
<%@page import="java.nio.charset.Charset"%>
<%@page import="org.apache.commons.io.IOUtils"%>
<%@page import="java.io.StringWriter"%>
<%@page import="org.json.JSONArray"%>
<%@page import="org.apache.commons.fileupload2.core.FileItem"%>
<%@page import="java.util.Map"%>
<%@page import="java.util.HashMap"%>
<%@page import="java.util.Arrays"%>
<%@page import="java.util.Date"%>
<%@page import="java.util.List"%>
<%@page import="java.util.ArrayList"%>
<%@page import="sk.iway.iwcm.sync.export.SyncFileExport"%>
<%@page import="sk.iway.iwcm.sync.export.SyncExportStorage"%>
<%@page import="java.nio.file.Files"%>
<%@page import="java.io.IOException"%>
<%@page import="java.io.UncheckedIOException"%>
<%@page import="sk.iway.iwcm.i18n.Prop"%>
<%@page import="sk.iway.iwcm.system.stripes.CSRF"%>
<%@ page import="sk.iway.iwcm.*" %>
<% sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html"); %>
<%@ page pageEncoding="utf-8"%>

<%
if (!"POST".equals(request.getMethod()) || !CSRF.verifyTokenAndDeleteIt(request))
{
	response.sendError(403);
	return;
}
CSRF.writeCsrfTokenInputFiled(session, out);
%>
<script>
	if (window.frameElement?.name === "log_iframe") {
		parent.document.forms.exportFilesForm.elements.__token.value = document.querySelector("input[name=__token]").value;
	}
</script>
<%

Identity user = (Identity)session.getAttribute(Constants.USER_KEY);

String path = Tools.getParameter(request, "path");
String filter = Tools.getParameter(request, "filter");
String format = Tools.getParameter(request, "format");
String nodeType = Tools.getParameter(request, "nodeType");

String[] selectedDirs = Tools.getRequestParameterValues(request, "selectedDir");
String manualPath = Tools.getParameter(request, "manualPath");
String fromDateString = Tools.getParameter(request, "fromDate");

String emailAddress = null;
boolean sendEmail = false;
if(Tools.getRequestParameter(request, "sendEmail")!=null)
{
	sendEmail = true;
	emailAddress = Tools.getParameter(request, "emailAddress");
}

if(path==null || filter==null || format==null || nodeType==null)
	return;

List<String> filePaths = new ArrayList<String>();
if(path.equals("standard"))
	filePaths = Arrays.asList(Tools.replace(Constants.getString("exportStandardDirs"), "INSTALL_NAME", Constants.getInstallName()).split("\\?"));
else if(path.equals("selected") && selectedDirs!=null && selectedDirs.length>0)
	filePaths = Arrays.asList(selectedDirs);
else if(path.equals("all"))
	filePaths.add("/");
else if(path.equals("manual") && Tools.isNotEmpty(manualPath))
	filePaths = Arrays.asList(manualPath.split("\\s*,\\s*"));

if(filePaths.size()<1)
	return;

Date fromDate = null;
if(filter.equals("fromDate"))
{
	if(fromDateString != null)
		fromDate = Tools.getDateFromString(fromDateString.replace('.','-').replace('/','-'), "dd-MM-yyyy");
	if(fromDate == null)
		return;
}

Map<String, JSONObject> snapshotMap = null;
if(filter.equals("snapshot"))
{
	Map<String,FileItem> snapshotFiles = (Map<String,FileItem>)request.getAttribute("MultipartWrapper.files");
	if(snapshotFiles!=null)
	{
		FileItem snapshotFile = snapshotFiles.get("snapshot");
		if (snapshotFile != null && snapshotFile.getSize()>0)
		{
			StringWriter writer = new StringWriter();
			InputStream in = snapshotFile.getInputStream();
			IOUtils.copy(in, writer, Charset.forName("UTF-8"));
			if(in!=null)
				in.close();
			String jsonContent = writer.toString();
			JSONArray snapshot = new JSONArray(jsonContent);

			snapshotMap = new HashMap<String, JSONObject>();
			for(int i=0; i<snapshot.length(); i++)
			{
				snapshotMap.put(snapshot.getJSONObject(i).get("path").toString(), snapshot.getJSONObject(i));
			}
		}
	}
}

List<String> doNotExport = null;
if(path.equals("all"))
	doNotExport = Arrays.asList(Constants.getString("doNotExport").split("\\?"));

SyncExportStorage.Archive archive;
try
{
	archive = SyncFileExport.create(user, format, filePaths, fromDate, snapshotMap, doNotExport, out);
}
catch (IOException | UncheckedIOException e)
{
	sk.iway.iwcm.Logger.error(e);
	out.print(Prop.getInstance(request).getText("components.sync.export-import.exportFailed"));
	return;
}
if (archive == null)
{
	out.print("Ziadne subory<br>");
	return;
}

String archiveName = archive.downloadName();
String downloadUrl = request.getContextPath() + "/export.sync?fileExportId=" + archive.id();
out.print("Vytvoreny archív: <a href=\"" + Tools.escapeHtml(downloadUrl) + "\">" + archiveName + "</a><br>");
out.print("Veľkosť archívu: "+Math.round(Files.size(archive.path())/1024.0/1024.0 * 100d) / 100d+" MB<br>");
out.print("<script language='javascript'>window.scrollBy(0,1000);</script>");

if(sendEmail)
{
	if(Tools.isEmail(emailAddress))
	{
		if(SendMail.send(Tools.getBaseHref(request), emailAddress, emailAddress, null, null, "Vygenerovany nový archív", "Archív "+ archiveName +" v prílohe.", archive.path() + ";" + archiveName))
			out.print("<br>Email úspešne odoslaný.");
		else
			out.print("<br>Email sa nepodarilo odoslať. Maximálna dovolená veľkosť príloh je: "+Constants.getString("maxSizeOfAttachments"));
	}
	else
		out.print("Neplatná emailová adresa.");
}
%>
