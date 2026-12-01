package sk.iway.iwcm.sync.export;

import java.beans.XMLEncoder;
import java.io.File;
import java.io.IOException;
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
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.jsp.JspWriter;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.AdminTools;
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
import sk.iway.iwcm.io.IwcmOutputStream;
import sk.iway.iwcm.system.zip.ZipEntry;
import sk.iway.iwcm.system.zip.ZipOutputStream;
import sk.iway.iwcm.tags.support.ResponseUtils;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.spirit.MediaDB;
import sk.iway.spirit.model.Media;

/**
 * Export stranok.
 * Pouzitie:
 * <pre>
 * ExportManager export = ExportManager.create(request, session);
 * export.exportGroup(groupId); // linku na vystup ulozi do ${zipfile}
 * </pre>
 *
 *@Title        webjet7
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2012
 *@author       $Author: jeeff vbur $
 *@version      $Revision: 1.3 $
 *@created      Date: 8.6.2012 19:13:50
 *@modified     $Date: 2004/08/16 06:26:11 $
 */
public class ExportManager
{

	private HttpServletRequest _request; //NOSONAR

	private String virtualBase;  // virtualny adresar na export
	private String realBase;  // realny adresar na export

	private Identity user;

	private GroupsDB groupsDB = GroupsDB.getInstance();

	private List<ArchiveEntry> entries = new ArrayList<>();

	private JspWriter out = null;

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

		initFolders(-1);
	}

	private void initFolders(int rootGroupId)
	{
		String groupIdAppend = "";
		if (rootGroupId > 0)
		{
			groupIdAppend = rootGroupId+"/";
		}

		virtualBase = "/files" + AdminTools.getDomainNameFileAliasAppend() + "/protected/backup/" + groupIdAppend;

		virtualBase = Tools.replace(virtualBase, "//", "/");

		realBase = realPath(virtualBase);
		if (!new IwcmFile(realBase).exists())
		{
			new IwcmFile(realBase).mkdirs();
		}
	}

	/**
	 * Exportuje vsetko v danom adresari.
	 *
	 * @param groupId       identifikator adresara
	 * @throws IOException  chyba pri zapisovani na disk alebo zipovani
	 */
	public void exportGroup(int groupId) throws IOException
	{
		if (null == user) return;  // neprihlaseny pouzivatel nemoze exportovat

		writeOut("Export id: "+groupId);

		initFolders(groupId);

		int domainId = CloudToolsForCore.getDomainIdForGroup(groupId);
		String zipFilename = DocDB.getDomain(_request) + "-" + new SimpleDateFormat("yyyy-MM-dd-HHmm").format(new Date()) + ".zip";

		//pre cloud cachujeme uz raz exportovane ZIP subory za dany den
		if ("cloud".equals(Constants.getInstallName()))
		{
			zipFilename = Constants.getInstallName() + "-" + new SimpleDateFormat("yyyy-MM-dd").format(new Date())
					+ "-" + groupId + "-domain-" + domainId + ".zip";
			if (FileTools.isFile(virtualBase+zipFilename))
			{
				Logger.debug(ExportManager.class, "Returning ZIP from cache: "+zipFilename);
				_request.setAttribute("zipfile", virtualBase + zipFilename);
				return;
			}
		}

		writeOut("Zip: "+virtualBase+"/"+zipFilename);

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
			write("usergroups.xml", userGroups);
		}

		writeOut("usergroups.xml");

		// exportuj perex skupiny
		List<PerexGroupBean> perexGroups = DocDB.getInstance().getPerexGroups();
		if (null != perexGroups)
		{
			write("perexgroups.xml", perexGroups);
		}

		writeOut("perexgroups.xml");

		// exportuj sablony
		List<TemplateDetails> templates = TemplatesDB.getInstance().getTemplates();
		if (null != templates)
		{
			write("temps.xml", templates);
		}

		writeOut("temps.xml");

		// exportuj adresare
		write("groups.xml", groups);

		writeOut("groups.xml");

		//exportuj poznamky pre redaktorov
		List<DocNoteBean> docNotes = DocNoteDB.getInstance().getCurrentDocNotes();
		if (null != docNotes)
		{
			write("notes.xml", docNotes);
		}

		writeOut("notes.xml");

		// exportuj stranky
		if (!docs.isEmpty()) {
			write("docs.xml", docs);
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
			entries.add(new ArchiveEntry(zipFile, realFile));

			if (counter % 10 == 0) writeOut("files "+counter+"/"+contentFiles.size());
		}
		write("content.xml", content);

		writeOut("content.xml");

		//exportuj media
		write("media.xml", media);

		writeOut("media.xml");

		IwcmFile exportFile = new IwcmFile(realBase, zipFilename);

		writeOut("Export ZIP: "+exportFile.getVirtualPath());

		IwcmOutputStream output = new IwcmOutputStream(exportFile);
		ZipOutputStream zipOut = new ZipOutputStream(output);
		counter = 0;
		for (ArchiveEntry entry : entries)
		{
			counter++;
			addToZipArchive(zipOut, entry.entryPath, entry.filePath);
			if (counter % 10 == 0) writeOut("zipping "+counter+"/"+entries.size());
		}
		zipOut.close();

		writeOut("ZIP OK");

		for (String filename : new String[]{ "docs.xml", "groups.xml", "temps.xml", "usergroups.xml", "content.xml" })
		{
			new IwcmFile(filename).delete();
		}

		//zapis do auditu cestu k suboru
		Adminlog.add(Adminlog.TYPE_EXPORT_WEBJET, "Exporting web pages, group="+groupId+" exported ZIP="+exportFile.getVirtualPath(), groupId, -1);

		_request.setAttribute("zipfile", virtualBase + zipFilename);
	}

	/**
	 * Prida do exportu custom adresare (subory) volane parametrom adddir (pouziva sa v cloude)
	 * @param dir - URL adresa adresara, napr. /images/template/common, alebo /images/template/temp48
	 * @param callback
	 * @param docs
	 * @param failsafeCounter - failsafe counter, na zaciatku 0, potom sa pri rekurzii zvysuje, max hlbka je 10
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

	/** Includes unpublished pages and resolves the owner of shared media for multigroup copies. */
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
	 * Ulozi objekt do suboru vo formate XML.
	 *
	 * @param filename  retazec s nazvom suboru
	 * @param object    objekt, ktory ideme serializovat
	 * @throws IOException
	 */
	private void write(String filename, Object object) throws IOException
	{
		IwcmOutputStream output = new IwcmOutputStream(new IwcmFile(realBase, filename));
		XMLEncoder encoder = new XMLEncoder(output);
		encoder.writeObject(object);
		encoder.close();
		output.close();
		entries.add(new ArchiveEntry(filename, realBase + File.separator + filename));
	}

	static void addToZipArchive(ZipOutputStream zipOut, String entryPath, String filePath)
	{
		try
		{
			ZipEntry entry = new ZipEntry(entryPath);
			IwcmFile inFile = new IwcmFile(filePath);
			entry.setSize(inFile.length());
			entry.setTime(inFile.lastModified());

			zipOut.putNextEntry(entry);
			IwcmInputStream in = new IwcmInputStream(inFile);
			int bytesRead = -1;
			byte[] buffer = new byte[1024];
			while ((bytesRead = in.read(buffer)) != -1)
			{
				zipOut.write(buffer, 0, bytesRead);
			}
			in.close();

			zipOut.closeEntry();
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
	}

	private static String realPath(String virtualPath)
	{
		return Tools.getRealPath(virtualPath);
	}

	static class ArchiveEntry
	{

		public final String entryPath;
		public final String filePath;  // real

		public ArchiveEntry(String entryPath, String filePath)
		{
			this.entryPath = entryPath;
			this.filePath = filePath;
		}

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
