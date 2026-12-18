package sk.iway.iwcm.system;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

import jakarta.servlet.http.HttpServletResponse;

import net.sourceforge.stripes.action.ErrorResolution;
import net.sourceforge.stripes.action.FileBean;
import net.sourceforge.stripes.action.ForwardResolution;
import net.sourceforge.stripes.action.HandlesEvent;
import net.sourceforge.stripes.action.Resolution;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.sync.export.SyncImportStorage;
import sk.iway.iwcm.system.stripes.WebJETActionBean;

/**
 *	ConfImportAction.java
 * Stages configuration XML and file archive ZIP uploads.
 *
 *@Title			webjet7
 *@Company		Interway s.r.o. (www.interway.sk)
 *@Copyright 	Interway s.r.o. (c) 2001-2013
 *@author		$Author: jeeff $(prau)
 *@version		Revision: 1.3  13.11.2013
 *@created		Date: 13.11.2013 16:22:33
 *@modified   	Date: 13.11.2013 16:22:33
 */
public class ConfImportAction extends WebJETActionBean
{
    private FileBean xmlFile;

    @HandlesEvent("xmlFile")
    public Resolution saveFile()
    {
        boolean archive = Boolean.TRUE.equals(getRequest().getAttribute("fileArchiveImport"));
        if (!isAdminLoggedWithPerms(archive ? "menuFileArchivImportFiles" : "menuConfig"))
            return new ErrorResolution(HttpServletResponse.SC_FORBIDDEN);

        String extension = archive ? ".zip" : ".xml";
        if (xmlFile != null && xmlFile.getFileName() != null && xmlFile.getFileName().toLowerCase(Locale.ROOT).endsWith(extension))
        {
            try (InputStream input = xmlFile.getInputStream())
            {
                String name = archive ? SyncImportStorage.unpackFileArchive(getCurrentUser(), input) : SyncImportStorage.storeConfiguration(getCurrentUser(), input);
                getRequest().setAttribute("file_name", name);
                getRequest().setAttribute("successful", "true");
            }
            catch (IOException ex)
            {
                Logger.error(ex);
            }
        }
        return new ForwardResolution(RESOLUTION_CONTINUE);
    }

    public FileBean getXmlFile()
    {
        return xmlFile;
    }

    public void setXmlFile(FileBean xmlFile)
    {
        this.xmlFile = xmlFile;
    }
}
