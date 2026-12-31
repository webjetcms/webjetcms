package sk.iway.iwcm.system;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;

import jakarta.servlet.http.HttpServletResponse;

import net.sourceforge.stripes.action.ErrorResolution;
import net.sourceforge.stripes.action.FileBean;
import net.sourceforge.stripes.action.ForwardResolution;
import net.sourceforge.stripes.action.HandlesEvent;
import net.sourceforge.stripes.action.Resolution;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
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
        String archiveDir = (String) getRequest().getAttribute("writePath");
        boolean archive = archiveDir != null;
        if (!isAdminLoggedWithPerms(archive ? "menuFileArchivImportFiles" : "menuConfig"))
            return new ErrorResolution(HttpServletResponse.SC_FORBIDDEN);

        String extension = archive ? ".zip" : ".xml";
        if (xmlFile != null && xmlFile.getFileName() != null && xmlFile.getFileName().toLowerCase(Locale.ROOT).endsWith(extension))
        {
            try
            {
                Path directory = Path.of(Tools.getRealPath(archive ? archiveDir : "/WEB-INF/tmp/"));
                File uploaded = saveTemporaryFile(directory, extension, xmlFile);
                if (!archive)
                    PendingConfImport.register(getSession(), uploaded);
                getRequest().setAttribute("file_name", uploaded.getName());
                getRequest().setAttribute("successful", "true");
            }
            catch (IOException ex)
            {
                Logger.error(ex);
            }
        }
        return new ForwardResolution(RESOLUTION_CONTINUE);
    }

    private static File saveTemporaryFile(Path directory, String extension, FileBean upload) throws IOException
    {
        Files.createDirectories(directory);
        Path file = Files.createTempFile(directory, "import-", extension);
        try (InputStream input = upload.getInputStream();
             OutputStream output = Files.newOutputStream(file, LinkOption.NOFOLLOW_LINKS))
        {
            input.transferTo(output);
        }
        catch (IOException ex)
        {
            Files.deleteIfExists(file);
            throw ex;
        }
        return file.toFile();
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
