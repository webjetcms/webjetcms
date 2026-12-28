package sk.iway.iwcm.sync.export;

import java.io.IOException;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.AccessDeniedException;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.StandardOpenOption;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.ContentDisposition;

import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.users.UsersDB;

/**
 * Serves authorized page exports through the synchronization download endpoint.
 * <p>Copyright Interway s.r.o. (c) 2001-2013.</p>
 * @author jeeff, mhalas
 */
public class ExportSync extends HttpServlet
{

	/**
	 * Comment for <code>serialVersionUID</code>
	 */
	private static final long serialVersionUID = -5912813630916961279L;
	
	
	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException
	{
		String path = Tools.URLDecode(request.getPathInfo());
		getExportZip(path, request, response);
	}

	/**
	 * Serves a completed export by UUID, or generates one for the legacy remoteGroupId request.
	 * @param path original servlet path, retained for compatibility with existing callers
	 * @param request request carrying the export identifier and administrator session
	 * @param response receives the attachment or an authorization or lookup error
	 * @throws IOException if the archive cannot be generated, opened or streamed
	 */
	public static void getExportZip(String path, HttpServletRequest request, HttpServletResponse response) throws IOException
	{
		String exportId = request.getParameter("exportId");
		String fileArchiveId = request.getParameter("fileArchiveId");
		String fileExportId = request.getParameter("fileExportId");
		SyncExportStorage.Archive archive;
		try {
			if (exportId == null && fileArchiveId == null && fileExportId == null) {
				int groupId = Tools.getIntValue(request.getParameter("remoteGroupId"), -1);
				archive = ExportManager.create(request, request.getSession()).createArchive(groupId);
			} else {
				if (fileExportId != null) {
					archive = SyncFileExport.find(UsersDB.getCurrentUser(request), fileExportId);
				} else if (fileArchiveId != null) {
					archive = FileArchiveExport.find(UsersDB.getCurrentUser(request), fileArchiveId);
				} else {
					archive = SyncExportStorage.findArchive(UsersDB.getCurrentUser(request), exportId);
				}
				if (archive == null) {
					response.sendError(HttpServletResponse.SC_NOT_FOUND);
					return;
				}
			}
		} catch (AccessDeniedException e) {
			response.sendError(HttpServletResponse.SC_FORBIDDEN);
			return;
		}
		try (FileChannel file = FileChannel.open(archive.path(), StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
			response.setContentType(switch (FileTools.getFileExtension(archive.downloadName())) {
				case "tgz" -> "application/gzip";
				case "json" -> "application/json";
				default -> "application/zip";
			});
			response.setContentLengthLong(file.size());
			response.setHeader("Content-Disposition", ContentDisposition.attachment().filename(archive.downloadName()).build().toString());
			response.setHeader("Cache-Control", "private, no-store");
			Channels.newInputStream(file).transferTo(response.getOutputStream());
		} catch (NoSuchFileException e) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}
}
