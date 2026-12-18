package sk.iway.iwcm.stripes;

import java.io.IOException;
import java.io.InputStream;

import net.sourceforge.stripes.action.ActionBean;
import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.DefaultHandler;
import net.sourceforge.stripes.action.FileBean;
import net.sourceforge.stripes.action.ForwardResolution;
import net.sourceforge.stripes.action.Resolution;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.sync.export.SyncImportStorage;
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
		int groupId = Tools.getIntValue(context.getRequest().getParameter("localGroupId"), -1);
		try
		{
			if (archive == null) throw new IOException("Missing page import archive");
			String importId;
			try (InputStream input = archive.getInputStream()) {
				importId = SyncImportStorage.unpack(user, groupId, input);
			}
			context.getRequest().setAttribute("importId", importId);
			context.getRequest().setAttribute("compareBy", Tools.getParameter(context.getRequest(), "compareBy"));
		}
		catch (Exception ex)
		{
			Logger.error(ex);
			context.getRequest().setAttribute("errorText", Prop.getInstance(context.getRequest()).getText("components.sync.importArchiveUnavailable"));
		}
		return new ForwardResolution("/components/maybeError.jsp");
	}
}
