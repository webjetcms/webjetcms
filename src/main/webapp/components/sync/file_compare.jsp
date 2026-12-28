<%@ taglib prefix="iwcm" uri="/WEB-INF/iwcm.tld"%><iwcm:checkLogon admin="true" perms="cmp_sync"/>
<%@page pageEncoding="utf-8" trimDirectiveWhitespaces="true"%>
<%@page import="java.io.IOException"%>
<%@page import="java.nio.charset.StandardCharsets"%>
<%@page import="java.nio.file.Files"%>
<%@page import="java.nio.file.Path"%>
<%@page import="sk.iway.iwcm.*"%>
<%@page import="sk.iway.iwcm.common.ImageTools"%>
<%@page import="sk.iway.iwcm.components.SyncImportStorage"%>
<%@page import="sk.iway.iwcm.sync.export.SyncExportStorage"%>
<%@page import="sk.iway.iwcm.io.IwcmFile"%>
<%@page import="sk.iway.iwcm.io.IwcmInputStream"%>
<%@page import="sk.iway.iwcm.tags.support.ResponseUtils"%>
<%@page import="sk.iway.iwcm.users.UsersDB"%>
<%!
public String diff(String input1,String input2)
{

	input1=ResponseUtils.filter(input1).replace("\r\n","\n").replace("\r","\n").replace("\n","<br>");
	input2=ResponseUtils.filter(input2).replace("\r\n","\n").replace("\r","\n").replace("\n","<br>");
	char a1[]=input1.toCharArray();
	char a2[]=input2.toCharArray();
	boolean inDifference=false;

	for (int i=0; i < a1.length && i<a2.length;i++)
	{
		if (a1[i]!=a2[i])
		{
			if (!inDifference)
			{
			input1=input1.substring(0,i)+"<font color=\"red\">"+input1.substring(i);
			inDifference=true;
			}
		}
	}
	if (a1.length<a2.length && !inDifference)
	{
		input1+="<font color=\"red\">"+input2.substring(input1.length())+"</font>";
	}

	return input1;
}
%><%
String importId = Tools.getParameter(request, "importId");
String path = Tools.getRequestParameter(request, "file");
Identity user = UsersDB.getCurrentUser(session);
Path imported;
IwcmFile existing;
try
{
	existing = SyncExportStorage.fileDestination(user, path);
	imported = SyncImportStorage.preview(session, importId, path);
}
catch (java.nio.file.AccessDeniedException e)
{
	response.sendError(403);
	return;
}
catch (IOException e)
{
	response.sendError(404);
	return;
}

response.setHeader("Cache-Control", "private, no-store");
boolean isImage = ImageTools.isImage(path);
if (!"true".equals(Tools.getParameter(request, "compare")))
{
	// Never execute an uploaded document in the administration origin.
	response.setHeader("X-Content-Type-Options", "nosniff");
	response.setHeader("Content-Security-Policy", "sandbox; default-src 'none'");
	String mime = application.getMimeType(path);
	if (isImage && mime != null && mime.startsWith("image/"))
		response.setContentType(mime);
	else if (mime != null && !mime.startsWith("text/"))
	{
		response.setContentType("application/octet-stream");
		response.setHeader("Content-Disposition", org.springframework.http.ContentDisposition.attachment()
			.filename(imported.getFileName().toString(), StandardCharsets.UTF_8).build().toString());
	}
	else
		response.setContentType("text/plain;charset=UTF-8");
	response.setContentLengthLong(Files.size(imported));
	Files.copy(imported, response.getOutputStream());
	return;
}

Encoding.setResponseEnc(request, response, "text/html");
String previewUrl = "/components/sync/file_compare.jsp?importId=" + importId + "&amp;file=" + Tools.URLEncode(path);
String file1Data = "";
String file2Data = "";
if (!isImage)
{
	try (var input = new IwcmInputStream(existing))
	{
		file1Data = new String(input.readAllBytes(), StandardCharsets.UTF_8);
	}
	file2Data = new String(Files.readAllBytes(imported), StandardCharsets.UTF_8);
}
%>

<table border="1">
	<tr>
		<td>Existujuci</td>
		<td>Novy</td>
	</tr>
	<tr>
		<td><%if(isImage){out.print("<img src=\""+Tools.escapeHtml(path)+"\">");}else{out.print(diff(file1Data,file2Data));}%></td>
		<td><%if(isImage){out.print("<img src=\""+previewUrl+"\">");}else{out.print(diff(file2Data,file1Data));}%></td>
	</tr>
</table>
