package sk.iway.iwcm.stripes;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;

import sk.iway.iwcm.tags.support.ResponseUtils;

import net.sourceforge.stripes.action.ActionBean;
import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.DefaultHandler;
import net.sourceforge.stripes.action.FileBean;
import net.sourceforge.stripes.action.ForwardResolution;
import net.sourceforge.stripes.action.Resolution;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.system.zip.ZipEntry;
import sk.iway.iwcm.system.zip.ZipInputStream;
import sk.iway.iwcm.users.UsersDB;

/**
 *  SyncArchiveActionBean.java
 *
 *@Title        webjet4
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2009
 *@author       $Author: jeeff $
 *@version      $Revision: 1.2 $
 *@created      Date: 20.1.2009 11:50:27
 *@modified     $Date: 2009/05/04 09:26:01 $
 */
public class SyncArchiveActionBean implements ActionBean
{
	private ActionBeanContext context;
	private FileBean archive;

	public FileBean getArchive()
	{
		return archive;
	}

	public void setArchive(FileBean archive)
	{
		this.archive = archive;
	}
	@Override
	public ActionBeanContext getContext()
	{
		return context;
	}
	@Override
	public void setContext(ActionBeanContext cntxt)
	{
		context=cntxt;

	}
	@DefaultHandler
	public Resolution sync()
	{
		Identity user = UsersDB.getCurrentUser(getContext().getRequest());
		if (user == null || user.isAdmin()==false) return(new ForwardResolution("/components/maybeError.jsp"));

		try
		{
			String virtualDir="/WEB-INF/tmp/" + new SimpleDateFormat("dd.MM.yyyy-HHmm").format(new Date());
			/*if (Constants.getBoolean("multiDomainEnabled"))
			{
				virtualDir="/files/"+MultiDomainFilter.getDomainAlias(DocDB.getDomain(context.getRequest()))+"/protected/backup/"+ new SimpleDateFormat("dd.MM.yyyy-hhmm").format(new Date());
			}*/
			File backupDir = new File(Tools.getRealPath(virtualDir));
			if (!backupDir.exists()) backupDir.mkdirs();

			try (ZipInputStream zis = new ZipInputStream(archive.getInputStream()))
			{
				ZipEntry entry;
				while ((entry = zis.getNextEntryForExtraction()) != null)
				{
					File outFile = FileTools.resolveArchiveEntry(backupDir, entry.getNameForExtraction());
					if (entry.isDirectory())
					{
						outFile.mkdirs();
					}
					else
					{
						if (!outFile.getParentFile().exists()) outFile.getParentFile().mkdirs();
						IwcmFsDB.writeFileToDisk(zis, outFile, false);
					}
				}
			}
			context.getRequest().setAttribute("syncDir", ResponseUtils.filter(virtualDir));

			context.getRequest().setAttribute("compareBy", Tools.getParameter(context.getRequest(), "compareBy"));
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
		return new ForwardResolution("/components/maybeError.jsp");
	}
}
