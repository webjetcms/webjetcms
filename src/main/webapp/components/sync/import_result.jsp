<%@ taglib prefix="iwcm" uri="/WEB-INF/iwcm.tld"%><iwcm:checkLogon admin="true" perms="cmp_sync"/>
<%@page import="java.io.IOException"%>
<%@page import="java.io.UncheckedIOException"%>
<%@page import="java.nio.file.Files"%>
<%@page import="java.nio.file.Path"%>
<%@page import="sk.iway.iwcm.io.IwcmFile"%>
<%@page import="java.util.UUID"%>
<%@page import="sk.iway.iwcm.components.SyncImportStorage"%>
<%@page import="sk.iway.iwcm.i18n.Prop"%>
<%@page import="org.apache.commons.fileupload2.core.FileItem"%>
<%@page import="java.util.Map"%>
<%@page import="java.util.LinkedHashMap"%>
<%@page import="sk.iway.iwcm.sync.export.SyncFileRollback"%>
<%@page import="sk.iway.iwcm.sync.export.SyncExportStorage"%>
<%@ page import="sk.iway.iwcm.*" %>
<%@ page import="sk.iway.iwcm.users.UsersDB" %>
<% sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html"); %>
<%@ page pageEncoding="utf-8"%>

<%
Identity user = (Identity)session.getAttribute(Constants.USER_KEY);
Prop prop = Prop.getInstance(request);

Map<String,FileItem<?>> archive = (Map<String,FileItem<?>>)request.getAttribute("MultipartWrapper.files");
if(archive!=null)
{
	FileItem<?> archiveFile = archive.get("archive");
	if (archiveFile != null && archiveFile.getSize()>0 && (archiveFile.getName().endsWith(".zip") || archiveFile.getName().endsWith(".tgz")))
	{
		SyncImportStorage.Upload upload;
		try
		{
			upload = SyncImportStorage.start(session, archiveFile, out);
		}
		catch (IOException e)
		{
			sk.iway.iwcm.Logger.error(e);
			out.print(prop.getText("multiple_files_upload.upload_error"));
			return;
		}
		UUID importId = upload.id();
		if (!upload.files().isEmpty())
		{
			// Read all destination metadata before offering a form that could submit a partial list.
			Map<SyncImportStorage.ImportedFile, Long> existingTimes = new LinkedHashMap<>();
			try
			{
				for (SyncImportStorage.ImportedFile file : upload.files())
				{
					if (!UsersDB.isFolderWritable(user.getWritableFolders(), file.path())) continue;
					IwcmFile existing = IwcmFile.fromVirtualPath(file.path());
					existingTimes.put(file, existing.exists() ? existing.lastModified() : null);
				}
			}
			catch (UncheckedIOException e)
			{
				sk.iway.iwcm.Logger.error(e);
				out.print(prop.getText("components.sync.export-import.importFailed"));
				return;
			}
		%>

			<form action="<%=PathFilter.getOrigPath(request) %>" name="conflictFilesForm" method="post">
				<br>
				<table border="0" class="sort_table">
					<thead>
						<tr>
							<th>Súbor</th>
							<th>Existujúci</th>
							<th>Nový</th>
							<th></th>
							<th>Nahradiť</th>
						</tr>
					</thead>
					<tbody>
					<%for (Map.Entry<SyncImportStorage.ImportedFile, Long> entry : existingTimes.entrySet())
					{
						SyncImportStorage.ImportedFile file = entry.getKey();
						String existingFilePath = file.path();
						Long existingTime = entry.getValue();
						boolean exists = existingTime != null;
						String previewUrl = "/components/sync/file_compare.jsp?importId=" + importId + "&amp;file=" + Tools.URLEncode(existingFilePath);
					%>
						<tr>
							<td><%=Tools.escapeHtml(existingFilePath)%></td>
							<td><%if(exists){%><a target="_blank" href="<%=Tools.escapeHtml(existingFilePath)%>"><%=Tools.escapeHtml(Tools.formatDateTimeSeconds(existingTime))%></a><%}%></td>
							<td><a target="_blank" href="<%=previewUrl%>"><%=Tools.escapeHtml(Tools.formatDateTimeSeconds(file.lastModified()))%></a></td>
							<td><%if(exists){%><a target="_blank" href="<%=previewUrl%>&amp;compare=true">Porovnaj</a><%}%></td>
							<td>
								<input type="checkbox" name="selectedFiles" value="<%=Tools.escapeHtml(existingFilePath)%>" <%if(!exists || existingTime<file.lastModified()){out.print("checked=\"checked\"");} %>>
							</td>
						</tr>
					<%} %>
					</tbody>
				</table>
				<br>
				<%if(Tools.getParameter(request, "backup")!=null)
				{%>
					<input type="hidden" name="backup" value="y">
				<%}%>
				<input type="hidden" name="importId" value="<%=importId%>">
				<input type="hidden" name="import" value="y">
				<input type="submit" class="button50" value="Importuj" />
			</form>

		<%
		}
	}
	else
		out.print("Zly archiv.");
}
else if(Tools.getParameter(request, "import")!=null)
{
	UUID importId = SyncImportStorage.confirm(session, Tools.getParameter(request, "importId"));
	if(importId == null)
	{
		out.print(prop.getText("components.sync.export-import.staleImport"));
		return;
	}
	try
	{
		boolean makeBackup = !Tools.isEmpty(Tools.getParameter(request, "backup"));
		String[] selectedFiles = Tools.getRequestParameterValues(request, "selectedFiles");
		if(selectedFiles!=null && selectedFiles.length>0)
		{
			Map<String, Path> sources = new LinkedHashMap<>();
			int failed = 0;
			for (String path : selectedFiles)
			{
				try
				{
					Path imported = SyncImportStorage.source(importId, path);
					SyncExportStorage.fileDestination(user, path);
					sources.put(path, imported);
				}
				catch (IOException e)
				{
					failed++;
					out.print("<font color=\"red\">Failed to import: </font>" + Tools.escapeHtml(path) + "<br>");
				}
			}

			if (makeBackup && !sources.isEmpty())
			{
				try
				{
					SyncFileRollback.create(user, sources.keySet());
					out.print("<br>Všetky súbory úspešne zálohované.<br>");
				}
				catch (IOException | UncheckedIOException e)
				{
					sk.iway.iwcm.Logger.error(e);
					out.print(prop.getText("components.sync.export-import.backupFailed") + "<br>");
					return;
				}
			}

			int count = 0;
			for (Map.Entry<String, Path> source : sources.entrySet())
			{
				String path = source.getKey();
				try
				{
					IwcmFile existing = SyncExportStorage.fileDestination(user, path);
					if (!FileTools.copyFile(Files.newInputStream(source.getValue()), existing))
						throw new IOException("Cannot copy imported file");
					out.print("Successfully imported: " + Tools.escapeHtml(path) + "<br>");
				}
				catch (Exception e)
				{
					sk.iway.iwcm.Logger.error(e);
					failed++;
					out.print("<font color=\"red\">Failed to import: </font>" + Tools.escapeHtml(path) + "<br>");
				}

				if (++count % 15 == 0)
					out.print("<script language='javascript'>window.scrollBy(0,1000);</script>");
				out.flush();
			}

			if(failed==0)
				out.print("<br>Všetky súbory úspešne importované. Počet súborov: " + sources.size() + "<br>");
			else
				out.print("<br>Niektoré súbory sa nepodarilo importovť. Počet neiportovaných súborov: "+ failed +"<br>");
		}
		else
			out.print("Žiadne súbory na import.<br>");
	}
	catch(Exception e)
	{
		sk.iway.iwcm.Logger.error(e);
		out.print(prop.getText("components.sync.export-import.importFailed") + "<br>");
	}
	finally
	{
		if(SyncImportStorage.clear(importId))
			out.print(prop.getText("components.sync.export-import.cleanupDone"));
		else
			out.print(prop.getText("components.sync.export-import.cleanupFailed"));
		out.print("<script language='javascript'>window.scrollBy(0,1000);</script>");
	}
}%>

