package sk.iway.iwcm.sync.export;

import java.beans.XMLEncoder;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.commons.io.output.CloseShieldOutputStream;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.jsp.JspWriter;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.FileBrowserTools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.PerexGroupBean;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesDB;
import sk.iway.iwcm.editor.DocNoteBean;
import sk.iway.iwcm.editor.DocNoteDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmInputStream;
import sk.iway.iwcm.system.zip.ZipEntry;
import sk.iway.iwcm.system.zip.ZipOutputStream;
import sk.iway.iwcm.tags.support.ResponseUtils;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.spirit.MediaDB;
import sk.iway.spirit.model.Media;

/**
 * Exports a page folder, its descendants and their referenced media to a private ZIP archive.
 * <p>Copyright Interway s.r.o. (c) 2001-2012.</p>
 * @author jeeff, vbur
 */
public class ExportManager
{

	private HttpServletRequest _request; //NOSONAR

	private Identity user;

	private GroupsDB groupsDB = GroupsDB.getInstance();

	private JspWriter out = null;

	/**
	 * Creates an exporter using the administrator identity from the given session.
	 * @param request export request, also used to publish the completed download link
	 * @param session session containing the administrator identity
	 * @return exporter for this request
	 */
	public static ExportManager create(HttpServletRequest request, HttpSession session)
	{
		ExportManager manager = new ExportManager();
		manager.init(request, session);
		return manager;
	}

	private ExportManager(){
		// nepouzivat priamo; instancie vytvarame cez ExportManazer.create
	}

	private void init(HttpServletRequest request, HttpSession session)
	{
		_request = request;
		user = (Identity) session.getAttribute(Constants.USER_KEY);
	}

	/**
	 * Prepares the archive and exposes its download URL and filename to the progress dialog.
	 * @param groupId page folder to export, or zero for the entire installation
	 * @throws IOException if access is denied or the archive cannot be prepared
	 */
	public void exportGroup(int groupId) throws IOException
	{
		SyncExportStorage.Archive archive = createArchive(groupId);
		String exportId = archive.path().getParent().getFileName().toString();
		_request.setAttribute("zipfile", _request.getContextPath() + "/export.sync?exportId=" + exportId);
		_request.setAttribute("zipFileName", archive.downloadName());
	}

	/**
	 * Creates a complete archive or reuses the authorized folder's daily export on cloud installations.
	 * @param groupId page folder to export, or zero for the entire installation
	 * @return the completed ZIP and its download filename
	 * @throws AccessDeniedException if the current user cannot export this folder
	 * @throws IOException if the export cannot be read or written
	 */
	SyncExportStorage.Archive createArchive(int groupId) throws IOException
	{
		if (!SyncExportStorage.canAccess(user, groupId)) throw new AccessDeniedException("Page export");
		writeOut("Export id: " + groupId);
		int domainId = CloudToolsForCore.getDomainIdForGroup(groupId);
		Path directory = Files.createDirectories(SyncExportStorage.storageRoot());
		String prefix = SyncExportStorage.scopePrefix(groupId) + "-";
		String zipFilename;
		if ("cloud".equals(Constants.getInstallName())) {
			zipFilename = "cloud-" + new SimpleDateFormat("yyyy-MM-dd").format(new Date()) + "-" + groupId + "-domain-" + domainId + ".zip";
			Path cached = SyncExportStorage.cachedArchive(directory, prefix + zipFilename);
			if (cached != null) return new SyncExportStorage.Archive(cached, zipFilename);
		} else {
			String domain = DocDB.getDomain(_request).replaceAll("[^a-zA-Z0-9._-]", "_");
			zipFilename = domain + "-" + new SimpleDateFormat("yyyy-MM-dd-HHmm").format(new Date()) + ".zip";
		}

		Path exportDirectory = Files.createDirectory(directory.resolve(UUID.randomUUID().toString()));
		Path pending = exportDirectory.resolve("export.part");
		Path archive = exportDirectory.resolve(prefix + zipFilename);
		try {
			writeOut("Zip: " + zipFilename);
			try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(pending))) {
				writeArchive(zip, groupId, domainId);
			}
			// Downloads and cloud cache lookups see the ZIP only after its last entry has been closed.
			Files.move(pending, archive, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException | RuntimeException e) {
			Files.deleteIfExists(pending);
			Files.delete(exportDirectory);
			throw e;
		}
		writeOut("ZIP OK");
		Adminlog.add(Adminlog.TYPE_EXPORT_WEBJET, "Exporting web pages, group=" + groupId + " exported ZIP=" + zipFilename, groupId, -1);
		return new SyncExportStorage.Archive(archive, zipFilename);
	}

	/**
	 * Writes the XML records and referenced files for the selected subtree into the open ZIP.
	 * @param zip destination stream owned by the caller
	 * @param groupId root of the exported subtree
	 * @param domainId data partition for the exported media
	 * @throws IOException if records, referenced files or ZIP entries cannot be read or written
	 */
	private void writeArchive(ZipOutputStream zip, int groupId, int domainId) throws IOException
	{
		List<GroupDetails> groups = groupsDB.getGroupsTree(groupId, true, true);
		List<DocDetails> docs = new ArrayList<>();
		Map<Integer, List<Integer>> pageIdsByMediaOwner = new LinkedHashMap<>();
		for (GroupDetails group : groups) {
			readPagesForExport(group.getGroupId(), docs, pageIdsByMediaOwner);
		}

		List<Media> media;
		try {
			media = MediaDB.getMediaForExport(pageIdsByMediaOwner, domainId);
		} catch (IOException e) {
			if (out != null) writeOut(ResponseUtils.filter(Prop.getInstance(_request).getText("components.sync.errorReadingMediaForExport")));
			throw e;
		}

		// exportuj uzivatelske skupiny
		List<UserGroupDetails> userGroups = UserGroupsDB.getInstance().getUserGroups();
		if (null != userGroups)
		{
			write(zip, "usergroups.xml", userGroups);
		}

		writeOut("usergroups.xml");

		// exportuj perex skupiny
		List<PerexGroupBean> perexGroups = DocDB.getInstance().getPerexGroups();
		if (null != perexGroups)
		{
			write(zip, "perexgroups.xml", perexGroups);
		}

		writeOut("perexgroups.xml");

		// exportuj sablony
		List<TemplateDetails> templates = TemplatesDB.getInstance().getTemplates();
		if (null != templates)
		{
			write(zip, "temps.xml", templates);
		}

		writeOut("temps.xml");

		// exportuj adresare
		write(zip, "groups.xml", groups);

		writeOut("groups.xml");

		//exportuj poznamky pre redaktorov
		List<DocNoteBean> docNotes = DocNoteDB.getInstance().getCurrentDocNotes();
		if (null != docNotes)
		{
			write(zip, "notes.xml", docNotes);
		}

		writeOut("notes.xml");

		// exportuj stranky
		if (!docs.isEmpty()) {
			write(zip, "docs.xml", docs);
		}

		writeOut("docs.xml");

		Content content = new Content();
		ContentBuilder callback = new ContentBuilder(content, _request);
		Map<Integer, List<Media>> mediaByPage = media.stream().collect(Collectors.groupingBy(Media::getMediaFkId));
		int counter = 0;
		for (DocDetails doc : docs)
		{
			counter++;
			DocExporter.export(doc, callback, mediaByPage.getOrDefault(doc.getDocId(), List.of()));
			if (counter % 10 == 0) writeOut("doc "+counter+"/"+docs.size());
		}

		writeOut("content.xml");

		//pridaj subory ak je definovany adresar
		String[] addDirs = _request.getParameterValues("adddir");
		if (addDirs != null && addDirs.length>0)
		{
			for (String dir : addDirs)
			{
				if (FileBrowserTools.hasForbiddenSymbol(dir)) continue;

				addCustomFiles(dir, callback, docs, 0);
			}
		}

		writeOut("customfiles");

		List<Content.File> contentFiles = content.getFiles();
		counter = 0;
		for (Content.File contentFile : contentFiles)
		{
			counter++;
			Logger.debug(ExportManager.class, "Adding file:"+contentFile.getVirtualPath());
			String realFile = realPath(contentFile.getVirtualPath());
			String zipFile = "content/" + contentFile.getZipPath();
			IwcmFile iFile = new IwcmFile(realFile);
			contentFile.setSize(iFile.length());
			contentFile.setTime(iFile.lastModified());
			addToZipArchive(zip, zipFile, iFile);

			if (counter % 10 == 0) writeOut("files "+counter+"/"+contentFiles.size());
		}
		write(zip, "content.xml", content);

		writeOut("content.xml");

		//exportuj media
		write(zip, "media.xml", media);

		writeOut("media.xml");
	}

	/**
	 * Includes readable files from an additional images or files directory in the export.
	 * @param dir virtual directory requested by the administrator
	 * @param callback builder collecting file references for the archive
	 * @param docs exported pages, the first of which owns the added references
	 * @param failsafeCounter current recursion depth, starting at zero
	 */
	private void addCustomFiles(String dir, ContentBuilder callback, List<DocDetails> docs, int failsafeCounter)
	{
		if (failsafeCounter > 10) return;

		if (dir.startsWith("/images") || dir.startsWith("/files"))
		{
			IwcmFile fDir = new IwcmFile(Tools.getRealPath(dir));
			if (fDir.isDirectory())
			{
				IwcmFile[] files = fDir.listFiles();
				for (IwcmFile file : files)
				{
					if (file.isDirectory())
					{
						addCustomFiles(dir + "/" + file.getName(), callback, docs, failsafeCounter+1);
					}
					else if (file.canRead())
					{
						callback.setDoc(docs.get(0));
						Logger.debug(ExportManager.class, "Adddir, file="+file.getVirtualPath());
						callback.addLink(file.getVirtualPath());
					}
				}
			}
		}
	}

	/**
	 * Includes unpublished pages and resolves the owner of shared media for multigroup copies.
	 * @param groupId folder whose pages are read
	 * @param pages destination for exported page records
	 * @param pageIdsByMediaOwner mapping from media owner to the exported pages using that media
	 * @throws IOException if the page query fails
	 */
	private void readPagesForExport(int groupId, List<DocDetails> pages, Map<Integer, List<Integer>> pageIdsByMediaOwner) throws IOException
	{
		String sql = "SELECT u.title AS u_title, u.first_name, u.last_name, u.email, u.photo, d.*, mm.master_id FROM documents d " +
				"LEFT JOIN " + Constants.getString("usersTablePrefix") + "users u ON d.author_id=u.user_id " +
				"LEFT JOIN multigroup_mapping mm ON mm.doc_id=d.doc_id WHERE d.group_id=? ORDER BY d.title";
		try (Connection connection = DBPool.getConnectionReadUncommited();
				PreparedStatement statement = connection.prepareStatement(sql)) {
			statement.setInt(1, groupId);
			try (ResultSet rows = statement.executeQuery()) {
				while (rows.next()) {
					DocDetails page = DocDB.getDocDetails(rows, false);
					pages.add(page);
					int masterId = rows.getInt("master_id");
					int ownerId = masterId > 0 ? masterId : page.getDocId();
					pageIdsByMediaOwner.computeIfAbsent(ownerId, key -> new ArrayList<>()).add(page.getDocId());
				}
			}
		} catch (SQLException e) {
			throw new IOException("Failed to read pages for export from folder " + groupId, e);
		}
	}

	/**
	 * Writes an XML entry and closes its encoder while keeping the ZIP open for subsequent entries.
	 * @param zip open destination archive
	 * @param filename entry name in the archive
	 * @param object data to serialize as XML
	 * @throws IOException if the entry cannot be written
	 */
	private static void write(ZipOutputStream zip, String filename, Object object) throws IOException
	{
		zip.putNextEntry(new ZipEntry(filename));
		try (XMLEncoder encoder = new XMLEncoder(CloseShieldOutputStream.wrap(zip))) {
			encoder.writeObject(object);
		}
		zip.closeEntry();
	}

	/**
	 * Copies a referenced file into the ZIP with its modification time, skipping missing files.
	 * @param zip open destination archive
	 * @param entryPath path inside the ZIP
	 * @param file source file
	 * @throws IOException if reading the file or writing its entry fails
	 */
	private static void addToZipArchive(ZipOutputStream zip, String entryPath, IwcmFile file) throws IOException
	{
		try (IwcmInputStream in = new IwcmInputStream(file)) {
			ZipEntry entry = new ZipEntry(entryPath);
			entry.setSize(file.length());
			entry.setTime(file.lastModified());
			zip.putNextEntry(entry);
			in.transferTo(zip);
			zip.closeEntry();
		} catch (FileNotFoundException e) {
			Logger.error(e);
		}
	}

	private static String realPath(String virtualPath)
	{
		return Tools.getRealPath(virtualPath);
	}

	public void setOut(JspWriter out) {
		this.out = out;
	}

	private void writeOut(String text) {
		if (out == null) return;
		try {
			out.println("<p>"+Tools.formatDateTimeSeconds(Tools.getNow())+" "+text+"</p>");
			out.println("<script type='text/javascript'>window.scrollBy(0,1000);</script>");
			out.flush();
		}
		catch (Exception ex) {

		}
	}
}
