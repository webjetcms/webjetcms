package sk.iway.iwcm.system.elfinder;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import cn.bluejoe.elfinder.controller.executor.FsItemEx;
import cn.bluejoe.elfinder.service.FsItem;
import cn.bluejoe.elfinder.service.FsVolume;
import cn.bluejoe.elfinder.util.MimeTypesUtils;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.AdminTools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.FileBrowserTools;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.IwcmInputStream;
import sk.iway.iwcm.io.IwcmOutputStream;
import sk.iway.iwcm.users.UsersDB;

/**
 *  IwcmFsVolume.java - volume objekt pre elFinder (cn.bluejoe.elfinder)
 *
 *@Title        webjet8
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2015
 *@author       $Author: jeeff jeeff $
 *@version      $Revision: 1.3 $
 *@created      Date: 19.2.2015 19:09:46
 *@modified     $Date: 2004/08/16 06:26:11 $
 */
public class IwcmFsVolume implements FsVolume
{
	public static final String VOLUME_ID_ACTUAL_PAGE = "iwcm_fs_ap_volume";
	private static final Predicate<IwcmFile> ALLOWED_PATH = file -> !FileBrowserTools.hasForbiddenSymbol(file.getVirtualPath());

	protected String _name; //NOSONAR

	protected IwcmFile _rootDir; //NOSONAR

	public IwcmFsVolume(String name, String rootUrl)
	{
		this._name = name;
		this._rootDir = new IwcmFile(Tools.getRealPath(rootUrl));
	}

	public IwcmFsVolume(String name, IwcmFile rootDir)
	{
		this._name = name;
		this._rootDir = rootDir;
	}

	protected IwcmFile asFile(FsItem fsi)
	{
		return ((IwcmFsItem) fsi).getFile();
	}

	/** Publishes the complete S3 copy, or returns false if the destination uses another backend. */
	public boolean copyToS3IfApplicable(FsItemEx source, FsItem destination) throws IOException
	{
		IwcmFile file = asFile(destination);
		if (!file.isS3()) return false;
		if (!canWrite(file.getParentFile())) throw new AccessDeniedException(file.getVirtualPath());
		if (!FileTools.copyFile(source.openInputStream(), file)) throw new IOException("Cannot copy file to " + file.getVirtualPath());

		Adminlog.add(Adminlog.TYPE_FILE_CREATE, "elfinder createFile, path=" + file.getVirtualPath(), -1, -1);
		Adminlog.add(Adminlog.TYPE_FILE_SAVE, "elfinder saveFile, path=" + file.getVirtualPath(), -1, -1);
		return true;
	}

	@Override
	public void createFile(FsItem fsi) throws IOException
	{
		IwcmFile file = asFile(fsi);

		if (canWrite(file.getParentFile()))
		{
			if (file.getParentFile().exists() == false) file.getParentFile().mkdirs();
			file.createNewFile();

			//kvoli FSDB musime do suboru nieco zapisat
			byte[] buf = new byte[0];
			ByteArrayInputStream bis = new ByteArrayInputStream(buf);
			IwcmFsDB.writeFiletoDest(bis, new File(file.getAbsolutePath()), 0, true);

			Adminlog.add(Adminlog.TYPE_FILE_CREATE, "elfinder createFile, path=" + file.getVirtualPath(), -1, -1);
		}
	}

	@Override
	public void createFolder(FsItem fsi, FsItemEx fsie) throws IOException
	{
		IwcmFsItem fsii = (IwcmFsItem) fsi;
		IwcmFile f = asFile(fsi);

		if (canWrite(f))
		{
			//odstran diakritiku
			String newDir = removeSpecialChars(f.getName(), f.getVirtualPath(), fsie, sk.iway.iwcm.system.elfinder.FsService.getCurrentUser());
			IwcmFile f2 = new IwcmFile(f.getParentFile(), newDir);
			fsii.setFile(f2);

			fsii.getFile().mkdirs();

			Adminlog.add(Adminlog.TYPE_FILE_CREATE, "elfinder createFolder, path=" + fsii.getFile().getVirtualPath(), -1, -1);
		}
	}

	@Override
	public boolean deleteFile(FsItem fsi) throws IOException
	{
		boolean deleted = false;
		IwcmFile file = asFile(fsi);
		if (!file.isDirectory() && canWrite(file))
		{
			deleted = file.delete();
			//zmaz z indexu (ak existuje)
			String virtualPath = file.getVirtualPath();
			if (virtualPath.startsWith("/files"))
			{
				//vymazanie full text indexu
				FileIndexerTools.deleteIndexedFile(virtualPath);
			}

			Adminlog.add(Adminlog.TYPE_FILE_DELETE, "elfinder deleteFile, path="+virtualPath+" deleted="+deleted, -1, -1);
		}
		return deleted;
	}

	@Override
	public boolean deleteFolder(FsItem fsi) throws IOException
	{
		boolean deleted = false;

		Identity user = sk.iway.iwcm.system.elfinder.FsService.getCurrentUser();
		IwcmFile file = asFile(fsi);
		if (user == null || user.isDisabledItem("fbrowser_delete_directory")) {
			//tempfolder vznika pri zipovani suborov, ten je teda povolene vzdy zmazat bez ohladu na prava
			if (file.getName().contains("tempfolder")==false) {
				return false;
			}
		}

		//adresar / nedovolime zmazat, to je nezmysel zmazat cely web
		if (file.isDirectory() && canWrite(file) && "/".equals(file.getVirtualPath())==false)
		{
			if (!canDeleteTree(file)) return false;

			//JEEFF FileUtils.deleteDirectory(file);
			deleted = FileTools.deleteDirTree(file);
			Adminlog.add(Adminlog.TYPE_FILE_DELETE, "elfinder deleteFolder, path="+file.getVirtualPath()+" deleted="+deleted, -1, -1);
		}

		return deleted;
	}

	/** Checks directory permissions before any file in the selected tree is deleted. */
	private boolean canDeleteTree(IwcmFile directory)
	{
		if (directory.isJarPackaging() && !IwcmFsDB.useDBStorage(directory.getVirtualPath())) return true;
		boolean writable = canWrite(directory);
		if (!writable && !directory.isFile()) return false;

		IwcmFile[] children = directory.listFiles();
		if (children == null) return false;
		// DB storage can also classify an extensionless file as a directory. Only a leaf inherits its parent's permission.
		if (!writable) return children.length == 0;
		for (IwcmFile child : children)
		{
			if (child.isDirectory() && !canDeleteTree(child)) return false;
		}
		return true;
	}

	private boolean canWrite(IwcmFile file)
	{
		Identity user = sk.iway.iwcm.system.elfinder.FsService.getCurrentUser();
		if (user == null) return false;

		return UsersDB.isFolderWritable(user.getWritableFolders(), file.getVirtualPath());
	}

	@Override
	public boolean exists(FsItem newFile)
	{
		return asFile(newFile).exists();
	}

	protected IwcmFsItem fromFile(IwcmFile file)
	{
		file = new IwcmFile(Tools.getRealPath(file.getVirtualPath()));

		return new IwcmFsItem(this, file);
	}

	@Override
	public FsItem fromPath(String relativePath)
	{
		return fromFile(new IwcmFile(_rootDir, relativePath));
	}

	@Override
	public String getDimensions(FsItem fsi)
	{
		return null;
	}

	@Override
	public long getLastModified(FsItem fsi)
	{
		if(!Constants.getBoolean("elfinderUseFastLoading"))
		{
			long lastModified = asFile(fsi).lastModified();
			//prepocet na JavaScript timestamp
			lastModified = Math.round((double)lastModified / 1000);
			return lastModified;
		}
		return 0;
	}

	@Override
	public String getMimeType(FsItem fsi)
	{
		IwcmFile file = asFile(fsi);
		if (file.isDirectory())
			return "directory";

		//JEEFF String ext = FileUtils.getExtension(file.getName());
		String ext = FileTools.getFileExtension(file.getName());
		if (ext != null && !ext.isEmpty())
		{
			String mimeType = MimeTypesUtils.getMimeType(ext);
			return mimeType == null ? MimeTypesUtils.UNKNOWN_MIME_TYPE : mimeType;
		}

		return MimeTypesUtils.UNKNOWN_MIME_TYPE;
	}

	public String getName()
	{
		return _name;
	}

	@Override
	public String getName(FsItem fsi)
	{
		IwcmFile fsiFile = asFile(fsi);
		return fsiFile.getName();
	}

	@Override
	public FsItem getParent(FsItem fsi)
	{
		IwcmFile fsiFile = asFile(fsi);
		if ("images".equals(fsiFile.getName()))
		{
			//Logger.debug(IwcmFsVolume.class, "Som images");
		}
		IwcmFile parentFile = fsiFile.getParentFile();
		String virtualPath = parentFile.getVirtualPath();
		//Logger.debug(IwcmFsVolume.class, "getParent, file=" + fsiFile.getAbsolutePath() + " parent=" + parentFile.getAbsolutePath()+" virtual="+virtualPath);
		if ("/".equals(virtualPath))
		{
			parentFile = new IwcmFile(Tools.getRealPath("/"));
		}

		return fromFile(parentFile);
	}

	@Override
	public String getPath(FsItem fsi) throws IOException
	{
		String relativePath = "";
		if (InitServlet.isTypeCloud() || Constants.getBoolean("enableStaticFilesExternalDir"))
		{
			//pre istotu je to takto lebo az pri cloude sa na to prislo ale takto by to malo fungovat dobre aj pre standardny WJ
			IwcmFile file = asFile(fsi);
			relativePath = file.getVirtualPath();
			if ("/".equals(relativePath)) relativePath = "";
		}
		else
		{
			String fullPath = asFile(fsi).getAbsolutePath();
			//String rootPath = _rootDir.getCanonicalPath();
			//if (fullPath.endsWith(File.separator)==false) fullPath = fullPath+File.separator;

			String rootPath = _rootDir.getAbsolutePath();
			if (rootPath.endsWith("/"))
			{
				rootPath = rootPath.substring(0, rootPath.length()-1);
			}

			try
			{
				relativePath = fullPath.substring(rootPath.length());
			}
			catch (Exception e)
			{
				Logger.debug(IwcmFsVolume.class, "fullPath="+fullPath+" rootPath="+rootPath);
				sk.iway.iwcm.Logger.error(e);
			}
		}

		//nepovolime ../
		if (FileBrowserTools.hasForbiddenSymbol(relativePath))
		{
			Adminlog.add(Adminlog.TYPE_XSS, "Pokus o XSS utok - volanie elfinder nepovolenej cesty - "+relativePath, -1, -1);
			return null;
		}

		return relativePath.replace('\\', '/');
	}

	@Override
	public FsItem getRoot()
	{
		return fromFile(_rootDir);
	}

	public IwcmFile getRootDir()
	{
		return _rootDir;
	}

	/**
	 * Calculates the size shown in listings. For folders, only visible files directly inside the folder count.
	 * The Info dialog requests a separate recursive total from {@link FolderSizeService}.
	 *
	 * @param fsi file or folder in this volume
	 * @return size in bytes, or zero for virtual roots and when fast loading is enabled
	 */
	@Override
	public long getSize(FsItem fsi)
	{
		if(Constants.getBoolean("elfinderUseFastLoading")) return 0;
		IwcmFile file = asFile(fsi);
		if (!file.isDirectory()) return file.getLength();
		// A virtual root represents only its configured mounts.
		if (!FolderSizeService.supports(this, isRoot(fsi))) return 0;
		IwcmFile[] files = file.listFiles();
		if (files == null) return 0;
		Predicate<IwcmFile> visible = metadataVisibility();
		long size = 0;
		for (IwcmFile child : files) {
			if (visible.test(child) && child.isFile()) size += child.getLength();
		}
		return size;
	}

	@Override
	public String getThumbnailFileName(FsItem fsi)
	{
		return null;
	}

	@Override
	public boolean hasChildFolder(FsItem fsi)
	{
		if (Constants.getBoolean("elfinderUseFastLoading")) return true;
		if (!isFolder(fsi)) return false;
		if (!FolderSizeService.supports(this, isRoot(fsi))) return listChildren(fsi).length > 0;
		Predicate<IwcmFile> visible = metadataVisibility();
		IwcmFile[] folders = asFile(fsi).listFiles(child -> child.isDirectory() && visible.test(child));
		return folders != null && folders.length > 0;
	}

	@Override
	public boolean isFolder(FsItem fsi)
	{
		return asFile(fsi).isDirectory();
	}

	@Override
	public boolean isRoot(FsItem fsi)
	{
		//boolean isRoot = (_rootDir == asFile(fsi));
		//Logger.debug(IwcmFsVolume.class, "isRoot: " + _rootDir + " " + asFile(fsi) + " " + asFile(fsi).getVirtualPath() + " is="+isRoot);
		//return isRoot;

		return "/".equals(asFile(fsi).getVirtualPath());
	}

	@Override
	public FsItem[] listChildren(FsItem fsi)
	{
		List<FsItem> list = new ArrayList<>();

		IwcmFile fsiFile = asFile(fsi);
		//prevents to list ai-chats private folder
		if (FileBrowserTools.hasForbiddenSymbol(fsiFile.getVirtualPath())) return new FsItem[0];

		Logger.debug(IwcmFsVolume.class, "listChildrens, virtualPath="+fsiFile.getVirtualPath()+" realPath="+fsiFile.getAbsolutePath());

		IwcmFile[] cs = fsiFile.listFiles();
		if (cs == null)
		{
			Logger.debug(IwcmFsVolume.class, "listChildren - cs is null: "+cs);
			return new FsItem[0];
		}

		Predicate<IwcmFile> visible = visibleEntries(FsService.getCurrentUser());
		for (IwcmFile child : cs) {
			if (visible.test(child)) list.add(fromFile(child));
		}
		return list.toArray(new FsItem[0]);
	}

	private boolean onlyWritableFolders() {
		return Constants.getBoolean("fbrowserShowOnlyWritableFolders") && !CloudToolsForCore.isControllerDomain();
	}

	/** Avoid fetching a session identity for every folder when no folder grants need checking. */
	private Predicate<IwcmFile> metadataVisibility() {
		return onlyWritableFolders() ? visibleEntries(FsService.getCurrentUser()) : ALLOWED_PATH;
	}

	/** A configured mount can be listed even when its contents are hidden from the current user. */
	public boolean isRestrictedMount(FsItem folder) {
		return (this instanceof IwcmLibraryFsVolume || this instanceof IwcmActualPageFsVolume)
				&& !metadataVisibility().test(asFile(folder));
	}

	/**
	 * Captures the current domain's visibility rules for both directory listings and background scans.
	 * A parent folder can be visible solely to let the user reach a permitted descendant.
	 *
	 * @param user identity requesting the listing or starting the scan
	 * @return a filter that rejects every entry if the identity is missing
	 */
	Predicate<IwcmFile> visibleEntries(Identity user) {
		return visibleEntries(user, false);
	}

	/**
	 * Selects the Explorer visibility rules for directory contents or the mounts of a virtual root.
	 * When both the user's writable folders and {@code fbrowserDefaultWritableFolders} are empty,
	 * {@code defaultDisableUpload=false} permits uploads to unassigned folders. Using that write
	 * permission for listings would expose files the restricted Explorer previously hid.
	 * The check uses the original settings because parsing folder roots strips an explicit {@code *}.
	 *
	 * @param user identity requesting the listing or scan
	 * @param listingMounts true when listing the folders configured under a virtual root
	 * @return a filter for visible entries that rejects every entry if the identity is missing
	 */
	private Predicate<IwcmFile> visibleEntries(Identity user, boolean listingMounts) {
		if (user == null) return file -> false;
		if (!onlyWritableFolders()) return ALLOWED_PATH;
		String alwaysShowFolders = Constants.getStringExecuteMacro("fbrowserAlwaysShowFolders");
		if (Tools.isEmpty(user.getWritableFolders()) && Tools.isEmpty(Constants.getStringExecuteMacro("fbrowserDefaultWritableFolders"))) {
			return alwaysShownEntries(alwaysShowFolders, listingMounts);
		}
		List<String> writable = DirTreeRestController.getWritableFolderRoots(user, true);
		List<String> alwaysShown = DirTreeRestController.getFolderRoots(alwaysShowFolders);
		return ALLOWED_PATH.and(file -> {
			if (file.isDirectory()) {
				return DirTreeRestController.isFolderVisible(user, file.getVirtualPath(), writable, alwaysShown);
			}
			// Showing an ancestor for navigation does not grant access to its files.
			return DirTreeRestController.isFolderSelectable(user, file.getVirtualParent(), true, false, alwaysShown);
		});
	}

	/**
	 * Builds the restricted listing from existing {@code fbrowserAlwaysShowFolders} paths.
	 * Ancestor directories are visible so users can reach an exception. Files are visible only
	 * within an exception. A missing exception therefore leaves no empty navigation branch.
	 *
	 * @param configuredFolders newline-separated exception paths after configuration macro expansion
	 * @param listingMounts true to also show the names of configured mount directories, even if their contents are hidden
	 * @return a filter for entries visible when no user or default writable folders are configured
	 */
	private static Predicate<IwcmFile> alwaysShownEntries(String configuredFolders, boolean listingMounts) {
		List<String> existingRoots = new ArrayList<>();
		for (String path : Tools.getTokens(configuredFolders, "\n")) {
			if (path.isEmpty()) continue;
			IwcmFile root = IwcmFile.fromVirtualPath(path);
			if (root.exists()) existingRoots.add(root.getVirtualPath());
		}
		if (!listingMounts && existingRoots.isEmpty()) return file -> false;
		return ALLOWED_PATH.and(file -> {
			boolean directory = file.isDirectory();
			if (listingMounts && directory) return true;
			return DirTreeRestController.isPathInFolderRoots(file.getVirtualPath(), existingRoots, directory);
		});
	}

	/**
	 * Lists the configured folders under the Library or current-page virtual root.
	 * Opening a listed folder applies the ordinary content filter in {@link #listChildren(FsItem)}.
	 *
	 * @param paths virtual paths mounted under the root
	 * @return existing entries visible to the current user, in configuration order
	 */
	protected FsItem[] listMountedFolders(String[] paths) {
		Predicate<IwcmFile> visible = visibleEntries(FsService.getCurrentUser(), true);
		List<FsItem> folders = new ArrayList<>();
		for (String path : paths) {
			IwcmFile folder = IwcmFile.fromVirtualPath(path);
			if (folder.exists() && visible.test(folder)) folders.add(fromFile(folder));
		}
		return folders.toArray(new FsItem[0]);
	}

	@Override
	public IwcmInputStream openInputStream(FsItem fsi) throws IOException
	{
		return new IwcmInputStream(asFile(fsi));
	}

	@Override
	public IwcmOutputStream openOutputStream(FsItem fsi) throws IOException
	{
		Adminlog.add(Adminlog.TYPE_FILE_SAVE, "elfinder saveFile, path="+asFile(fsi).getVirtualPath(), -1, -1);

		return new IwcmOutputStream(asFile(fsi));
	}

	@Override
	public void rename(FsItem src, FsItem dst) throws IOException
	{
		asFile(src).renameTo(asFile(dst));
		Adminlog.add(Adminlog.TYPE_FILE_EDIT, "elfinder rename, old="+asFile(src).getVirtualPath()+" new="+asFile(dst).getVirtualPath(), -1, -1);
	}

	public void setName(String name)
	{
		_name = name;
	}

	public void setRootDir(IwcmFile rootDir)
	{
		if (!rootDir.exists())
		{
			rootDir.mkdirs();
		}

		_rootDir = rootDir;
	}

	/**
	 * Vrati URL adresu pre subor
	 * @param item
	 * @return
	 */
	public String getVirtualPath(FsItemEx item) throws IOException
	{
		IwcmFile file = asFile(fromPath(item.getPath()));

		return file.getVirtualPath();
	}

	/**
	 * Ak je pre domenu definovany alias suborov vrati /alias pre jednoduche vlozenie do cesty
	 * @return
	 * @deprecated use AdminTools.getDomainNameFileAliasAppend()
	 */
	@Deprecated
	public static String getDomainNameFileAliasAppend()
	{
		return AdminTools.getDomainNameFileAliasAppend();
	}

	/**
	 * For files/dir in /files and /images directories, remove diacritics and convert to lowercase
	 * @param name
	 * @param fsi
	 * @return
	 * @throws IOException
	 */
	public static String removeSpecialChars(String name, FsItemEx fsi, Identity user) throws IOException {
		return removeSpecialChars(name, fsi.getPath(), fsi, user);
	}

	public static String removeSpecialChars(String name, String path, FsItemEx fsi, Identity user) {
		user = filterUserByFsi(user, fsi);
		return removeSpecialChars(name, path, user);
	}

	public static String removeSpecialChars(String name, String path, int serviceType, Identity user) {
		user = filterUserByFsi(user, serviceType);
		return removeSpecialChars(name, path, user);
	}

	private static String removeSpecialChars(String name, String path, Identity user) {
		if (path.startsWith("/files") || path.startsWith("/images") || path.startsWith("/shared")) {
			// If user has special permission, he can
			if(user == null || user.isEnabledItem("fbrowser_allow_diacritics") == false) {
				name = DB.internationalToEnglish(name);
				name = DocTools.removeCharsDir(name, true).toLowerCase();
			}
		}
		name = normalizeUnicode(name);
		return name;
	}

	/**
	 * normalize NFD (macOS) to NFC so server-side names match
	 * @param value
	 * @return
	 */
	public static String normalizeUnicode(String value) {
		if (value == null) {
			return "";
		}

		return Normalizer.normalize(value, Normalizer.Form.NFC);
	}

	/**
	 * fbrowser_allow_diacritics is allowed only in FileBrowser, not image/file dialog in webpages
	 * @param user
	 * @param fsi
	 * @return
	 */
	private static Identity filterUserByFsi(Identity user, FsItemEx fsi) {
		int serviceType = -1;
		if (fsi.getService() != null && fsi.getService() instanceof sk.iway.iwcm.system.elfinder.FsService fs) {
			serviceType = fs.getSelectedType();
		}
		return filterUserByFsi(user, serviceType);
	}

	private static Identity filterUserByFsi(Identity user, int serviceType) {
		//allow upload diacritics only in file FileBrowser (Prieskumnik) not in image/link dialog in webpages
		if (serviceType == FsService.TYPE_ALL || serviceType == FsService.TYPE_FILES || serviceType == FsService.TYPE_PAGES) return user;
		return null;
	}
}
