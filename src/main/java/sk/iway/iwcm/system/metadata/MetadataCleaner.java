package sk.iway.iwcm.system.metadata;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmFsDB;

public class MetadataCleaner {

	/** Checks the configured extensions independently of the external program's availability. */
	public static boolean matchesExtension(String fileName)
	{
		if (Tools.isEmpty(fileName)) return false;
		String extension = FileTools.getFileExtension(fileName);
		if (extension.isEmpty()) return false;
		for (String configured : Tools.getTokens(Constants.getString("metadataRemoverExtensions"), ","))
		{
			if (configured.equalsIgnoreCase(extension)) return true;
		}
		return false;
	}

	public static boolean removeMetadata(String virtualPath)
	{
		IwcmFile file = new IwcmFile(Constants.getServletContext().getRealPath(virtualPath));
		return removeMetadata(file);
	}

	/**
	 * @return true on success or if the configured size or extension excludes the file,
	 *         false if the command is disabled, unavailable or failed
	 */
	public static boolean removeMetadata(IwcmFile file)
	{
		String metadataRemoverCommand = Constants.getString("metadataRemoverCommand");
		boolean result = false;

		try
		{
			if (Tools.isNotEmpty(metadataRemoverCommand))
			{
				String metadataRemoverParams = Constants.getString("metadataRemoverParams");
				long metadataRemoveMinFileSize = Constants.getLong("metadataRemoveMinFileSize");

				if (metadataRemoveMinFileSize > 0L && file.length() < metadataRemoveMinFileSize)
				{
					Logger.debug(MetadataCleaner.class, "File " + file.getPath() + " is smaller than " + metadataRemoveMinFileSize + " bytes, skipping metadata remover.");
					return true;
				}

				if (matchesExtension(file.getName()))
				{
					File f = new File(metadataRemoverCommand);
					if (f.isFile() && f.canRead())
					{
						waitForGfs();

						Logger.debug(MetadataCleaner.class, "executing metadata remover: " + metadataRemoverCommand);
						boolean dbStorage = IwcmFsDB.useDBStorage(file.getVirtualPath());
						String filePath = file.getAbsolutePath();
						if (dbStorage)
						{
							filePath = IwcmFsDB.getTempFilePath(file.getPath());
						}
						FileTools.validateCommandPath(filePath);
						if (dbStorage)
						{
							IwcmFsDB.writeFileToDisk(new File(file.getPath()), new File(filePath));
						}

						List<String> args = new ArrayList<>();
						args.add(f.getAbsolutePath());
						for (String param : Tools.getTokens(metadataRemoverParams, " "))
						{
							if (param.contains("{filePath}"))
							{
								args.add(filePath);
							}
							else
							{
								args.add(param);
							}
						}
						Logger.debug(MetadataCleaner.class, "CMD:\n" + String.join(" ", args));
						Process proc = new ProcessBuilder(args).start();
						InputStream stderr = proc.getErrorStream();
						BufferedReader br = new BufferedReader(new InputStreamReader(stderr, Constants.FILE_ENCODING));
						String line = null;
						while ((line = br.readLine()) != null)
						{
							Logger.debug(MetadataCleaner.class, line);
						}
						br.close();
						int exitValue = proc.waitFor();

						//ak ide o subor z DBFS, ulozi ho naspat do DB
						if (dbStorage)
						{
							IwcmFsDB.writeFileToDB(new File(filePath), new File(file.getVirtualPath()));
							new File(filePath).delete();
						}

						if (exitValue==0)
							result = true;
						Logger.debug(MetadataCleaner.class, "ExitValue: " + exitValue);
					}
				}
				else return true;
			}
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
		return result;
	}

	public static void waitForGfs()
	{
		int metadataWaitTime = Constants.getInt("metadataWaitTime");
		if (metadataWaitTime > 0)
		{
			try
			{
				//kvoli GFS a tomu, ze menime existujuci subor je potrebne pockat aby nevznikol konflikt
				Thread.sleep(metadataWaitTime);
			}
			catch (Exception e)
			{
				sk.iway.iwcm.Logger.error(e);
			}
		}
	}
}
