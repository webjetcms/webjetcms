package cn.bluejoe.elfinder.controller.executors;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;

import org.json.JSONObject;

import cn.bluejoe.elfinder.controller.executor.AbstractJsonCommandExecutor;
import cn.bluejoe.elfinder.controller.executor.FsItemEx;
import cn.bluejoe.elfinder.service.FsService;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.UrlRedirectDB;
import sk.iway.iwcm.system.elfinder.FolderPropertiesService;
import sk.iway.iwcm.system.elfinder.IwcmDocGroupFsVolume;
import sk.iway.iwcm.users.UsersDB;

public class PasteCommandExecutor extends AbstractJsonCommandExecutor
{
	@Override
	public void execute(FsService fsService, HttpServletRequest request, ServletContext servletContext, JSONObject json)
			throws Exception
	{
		String[] targets = request.getParameterValues("targets[]");
		//String src = request.getParameter("src");
		String dst = request.getParameter("dst");
		boolean cut = "1".equals(request.getParameter("cut"));

		List<FsItemEx> added = new ArrayList<FsItemEx>();
		List<String> removed = new ArrayList<String>();

		//FsItemEx fsrc = super.findItem(fsService, src);
		FsItemEx fdst = super.findItem(fsService, dst);

		//skontrolujem prava na zapis do cieloveho adresara
		Prop prop = Prop.getInstance(request);
		Identity user = sk.iway.iwcm.system.elfinder.FsService.getCurrentUser();
		if (user!=null && fdst.isWritable(fdst) && UsersDB.isFolderWritable(user.getWritableFolders(), fdst.getPath()))
		{
			for (String target : targets)
			{
				FsItemEx ftgt = super.findItem(fsService, target);
				if (cut && !ftgt.isWritable(ftgt))
				{
					json.put("error", prop.getText("components.elfinder.commands.paste.error", ftgt.getParent().getPath()));
					continue;
				}
				String name = ftgt.getName();
				FsItemEx newFile = new FsItemEx(fdst, name);
				if (!newFile.isWritable(newFile))
				{
					json.put("error", prop.getText("components.elfinder.commands.paste.error", fdst.getPath()));
					continue;
				}

				//JEEFF: upravene pre podporu nasho DocGroup
				if (ftgt.getVolumeId().equals(IwcmDocGroupFsVolume.VOLUME_ID))
				{
					((IwcmDocGroupFsVolume)ftgt.getVolume()).createAndCopy(ftgt, fdst, cut);
					if (cut) removed.add(target);
				}
				else
				{
					super.createAndCopy(ftgt, newFile, request);
					if (cut)
					{
						if (deleteSourceAfterCopy(ftgt, newFile, user, request))
							removed.add(target);
						else
							json.put("error", prop.getText("components.elfinder.commands.paste.cut.error", ftgt.getPath(), newFile.getPath()));
					}
				}
				added.add(newFile);
			}
		}
		else
		{
			json.put("error", prop.getText("components.elfinder.commands.paste.error", fdst.getPath()));

		}

		json.put("added", files2JsonArray(request, added));
		//JEEFF: upravene, ma sa vratit zoznam hashov a nie objektov
		json.put("removed", removed.toArray());
	}

	private static boolean deleteSourceAfterCopy(FsItemEx source, FsItemEx destination, Identity user, HttpServletRequest request)
			throws IOException
	{
		if (!source.isWritable(source) || !UsersDB.isFolderWritable(user.getWritableFolders(), source.getParent().getPath())) return false;

		String sourcePath = source.getPath();
		String destinationPath = destination.getPath();
		boolean folder = source.isFolder();
		List<String> redirectPaths = new ArrayList<>();
		if (destinationPath != null && isAllowedFolder(sourcePath, Constants.getString("elfinderRedirectFolders")))
			collectRedirectPaths(source, redirectPaths);

		try {
			if (!source.delete()) return false;
		} catch (IOException e) {
			Logger.error(e);
			return false;
		}

		createRedirects(redirectPaths, sourcePath, destinationPath, request);
		if (folder) FolderPropertiesService.deleteFolderProperties(sourcePath, request);
		return true;
	}

	/**
	 * vrati true, ak path zacina na niektory allowed adresar(adresare oddelene ciarkou)
	 *
	 * @param path
	 * @param allowed
	 * @return
	 */
	static boolean isAllowedFolder(String path, String allowed)
	{
		if(Tools.isNotEmpty(allowed) && Tools.isNotEmpty(path))
		{
			//zero or more whitespace, a literal comma, zero or more whitespace
			String[] allowedFolders = allowed.split("\\s*,\\s*");
			for(String folder : allowedFolders)
			{
				if(path.startsWith(folder))
					return true;
			}
		}
		return false;
	}

	/**
	 * rekurzivne prejde vsetky subory zadaneho adresara a vytvori presmerovania na ich novu lokaciu
	 *
	 * @param file
	 * @param originalLink
	 * @param newLink
	 * @param request
	 */
	static void createRedirect(FsItemEx file, String originalLink, String newLink, HttpServletRequest request)
	{
		if (Tools.isEmpty(originalLink) || newLink == null) return;
		List<String> paths = new ArrayList<>();
		collectRedirectPaths(file, paths);
		createRedirects(paths, originalLink, newLink, request);
	}

	private static void collectRedirectPaths(FsItemEx file, List<String> paths)
	{
		if (file.isFolder())
		{
			for (FsItemEx child : file.listChildren()) collectRedirectPaths(child, paths);
		}
		else
		{
			try {
				paths.add(file.getPath());
			} catch (IOException e) {
				Logger.error(e);
			}
		}
	}

	private static void createRedirects(List<String> paths, String originalLink, String newLink, HttpServletRequest request)
	{
		for (String path : paths)
		{
			try {
				UrlRedirectDB.addRedirect(path, newLink + path.substring(originalLink.length()), DocDB.getDomain(request), 301);
			} catch (Exception e) {
				Logger.error(e);
			}
		}
	}
}
