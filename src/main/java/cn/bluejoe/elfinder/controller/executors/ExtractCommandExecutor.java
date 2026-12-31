package cn.bluejoe.elfinder.controller.executors;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipException;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;

import org.json.JSONObject;

import cn.bluejoe.elfinder.controller.executor.AbstractJsonCommandExecutor;
import cn.bluejoe.elfinder.controller.executor.FsItemEx;
import cn.bluejoe.elfinder.service.FsService;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.FileBrowserTools;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmOutputStream;
import sk.iway.iwcm.system.zip.ZipEntry;
import sk.iway.iwcm.system.zip.ZipInputStream;
import sk.iway.iwcm.users.UsersDB;

/**
 *  ExtractCommandExecutor.java
 *
 *@Title        webjet8
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2015
 *@author       $Author: jeeff suchy $
 *@version      $Revision: 1.3 $
 *@created      Date: Sep 22, 2015 12:34:02 PM
 *@modified     $Date: 2004/08/16 06:26:11 $
 */
public class ExtractCommandExecutor extends AbstractJsonCommandExecutor
{
	@Override
	public void execute(FsService fsService, HttpServletRequest request, ServletContext servletContext, JSONObject json)
			throws Exception
	{
		String target = request.getParameter("target");

		FsItemEx fsi = super.findItem(fsService, target);
		Prop prop = Prop.getInstance(request);
		Identity user = sk.iway.iwcm.system.elfinder.FsService.getCurrentUser();
		if (user!=null && UsersDB.isFolderWritable(user.getWritableFolders(), fsi.getPath()))
		{
			String zipFile = fsi.getPath();

			FsItemEx makedir = null;
			if ("1".equals(request.getParameter("makedir")))
			{
				// outputFolder += "/unzip-"+Tools.getNow();
				fsi = new FsItemEx(fsi.getParent(), "unzip-"+Tools.getNow()+"/"+fsi.getName());
				fsi.getParent().createFolder();
				makedir = fsi.getParent();
			}

			String outputFolder = fsi.getParent().getPath().replace(".zip", "");

			try
			{
				List<FsItemEx> added = unZipFile(zipFile, outputFolder, fsi);
				if (makedir != null) added.add(0, makedir);

				json.put("added", files2JsonArray(request, added));
			}
			catch (IOException ex)
			{
				Logger.error(ex);
				json.put("error", new String[] {"errExtractExec", fsi.getName()});
			}
		}
		else
		{
			json.put("error", prop.getText("components.elfinder.commands.extract.error", fsi.getPath()));
			json.put("added", new Object[] {});
		}


	}

	public static List<String> getAllowedTypes()
	{
		return Arrays.asList(
					"application/zip"
					);
	}

	protected List<FsItemEx> unZipFile(String zipFile, String outputFolder, FsItemEx fsi) throws IOException
	{
		Logger.debug(this.getClass(), "unzipFile, outputFolder="+outputFolder);

		List<FsItemEx> added = new ArrayList<FsItemEx>();

		byte[] buffer = new byte[64000];
		try (ZipInputStream zis = new ZipInputStream(new FileInputStream(Tools.getRealPath(zipFile))))
		{
			IwcmFile folder = new IwcmFile(sk.iway.iwcm.Tools.getRealPath(outputFolder));
			if(!folder.exists()){
				folder.mkdir();
			}
			ZipEntry ze;

			Set<String> allreadyAddedFolders = new HashSet<String>();

			while ((ze = zis.getNextEntryForExtraction()) != null)
			{
				String fileName;
				try
				{
					fileName = ze.getNameForExtraction().replace(File.separatorChar, '/');
				}
				catch (ZipException ex)
				{
					Logger.warn(this.getClass(), "Skipping ZIP entry with invalid name");
					continue;
				}

				// elFinder hashes the parent path literally, so "./" would hide items from the current folder.
				int nameStart = 0;
				while (fileName.startsWith("./", nameStart))
				{
					nameStart += 2;
				}
				fileName = fileName.substring(nameStart);

				if (FileBrowserTools.hasForbiddenSymbol(fileName))
				{
					Logger.warn(this.getClass(), "Skipping ZIP entry with forbidden characters");
					continue;
				}
				Logger.debug(this.getClass(), "ZE fileName="+fileName);
				IwcmFile newFile = IwcmFile.fromVirtualPath(FileTools.resolveArchiveEntry(outputFolder, fileName));

				if (newFile.getParentFile().exists()==false)
				{
					new IwcmFile(newFile.getParent()).mkdirs();
					if (fileName.indexOf("/")>1)
					{
						//je tam indexOf namiesto lastIndexOf lebo chceme tam pridat len root priecinky a nie tie posledne
						String folderName = fileName.substring(0, fileName.indexOf("/"));
						if (allreadyAddedFolders.contains(folderName)==false)
						{
							allreadyAddedFolders.add(folderName);
							FsItemEx addedFile = new FsItemEx(fsi.getParent(), folderName);
							added.add(addedFile);
						}
					}
				}

				if (ze.isDirectory())
				{
					newFile.mkdirs();
					FsItemEx addedFile = new FsItemEx(fsi.getParent(), fileName);
					added.add(addedFile);
				}
				else
				{
					extractFile(zis, newFile, buffer);
				}

				FsItemEx addedFile = new FsItemEx(fsi.getParent(), fileName);
				added.add(addedFile);
			}
		}
		return added;
	}

	private static void extractFile(ZipInputStream zis, IwcmFile newFile, byte[] buffer) throws IOException
	{
		try (IwcmOutputStream fos = new IwcmOutputStream(newFile))
		{
			boolean complete = false;
			try
			{
				int len;
				while ((len = zis.read(buffer)) > 0)
				{
					fos.write(buffer, 0, len);
				}
				complete = true;
			}
			finally
			{
				if (!complete) fos.discardPendingData();
			}
		}
	}
}
