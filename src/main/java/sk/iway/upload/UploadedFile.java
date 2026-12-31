package sk.iway.upload;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;

import org.apache.commons.fileupload2.core.DiskFileItem;
import org.apache.commons.io.IOUtils;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmInputStream;

/**
 *  UploadedFile.java
 *
 *		Adapter for {@link DiskFileItem}
 *
 *@Title        webjet7
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2011
 *@author       $Author: marosurbanec $
 *@version      $Revision: 1.3 $
 *@created      Date: 24.1.2011 16:14:33
 *@modified     $Date: 2004/08/16 06:26:11 $
 */
public class UploadedFile
{

	private DiskFileItem diskFileItem = null;
	private IwcmFile localFile = null;

	public UploadedFile(DiskFileItem file)
	{
		this.diskFileItem = file;
	}

	public String getFilePath()
	{
		if (localFile!=null)
			return localFile.getAbsolutePath();
		if (diskFileItem != null)
			return diskFileItem.getPath().toAbsolutePath().toString();
		else
			return "";
	}


	public String getContentType()
	{
		return diskFileItem.getContentType();

	}


	public byte[] getFileData() throws FileNotFoundException, IOException
	{
		if (localFile != null)
		{
			try (InputStream input = getInputStream())
			{
				return IOUtils.toByteArray(input);
			}
		}
		return diskFileItem.get();
	}

	public String getFileName()
	{
		return diskFileItem.getName();
	}


	public int getFileSize()
	{
		if (localFile != null)
		{
			return Tools.safeLongToInt(new File(localFile.getAbsolutePath()).length());
		}
		return (int)diskFileItem.getSize();
	}


	public InputStream getInputStream() throws FileNotFoundException, IOException
	{
		// Once selected, the cleaned copy is the only allowed source, even if it disappears.
		if (localFile != null)
		{
			return new IwcmInputStream(localFile);
		}
		return diskFileItem.getInputStream();
	}

	public void destroy()
	{
		if (localFile!=null && localFile.exists()) localFile.delete();

		try {
			diskFileItem.delete();
		} catch (Exception e) {
			//ignore
		}

	}

	public void setLocalFile(IwcmFile localFile)
	{
		this.localFile = localFile;
	}
}
