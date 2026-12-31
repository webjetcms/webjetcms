package sk.iway.iwcm.components;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import jakarta.servlet.jsp.JspWriter;

import org.apache.commons.compress.archivers.ArchiveEntry;
import org.apache.commons.compress.archivers.ArchiveInputStream;
import org.apache.commons.compress.archivers.ArchiveOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.tar.TarConstants;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveInputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream;
import org.apache.commons.fileupload2.core.FileItem;
import org.json.JSONArray;
import org.json.JSONObject;

import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmInputStream;
import sk.iway.iwcm.io.IwcmOutputStream;

/**
 *  Export.java
 *
 *@Title        webjet8
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2015
 *@author       $Author: jeeff rzapach $
 *@version      $Revision: 1.3 $
 *@created      Date: 21.12.2015 11:50:22
 *@modified     $Date: 2004/08/16 06:26:11 $
 */
public class ImportExport
{
	protected ImportExport() {
		//utility class
	}

	public static void createJson(String archivePath, String archiveName, List<IwcmFile> files)
	{
		writeVirtualExport(archivePath, archiveName, "snapshot", files, null);
	}

	public static void createZip(String archivePath, String archiveName, List<IwcmFile> files, JspWriter printWriter)
	{
		writeVirtualExport(archivePath, archiveName, "zip", files, printWriter);
	}

	public static void createTarGz(String archivePath, String archiveName, List<IwcmFile> files, JspWriter printWriter)
	{
		writeVirtualExport(archivePath, archiveName, "tgz", files, printWriter);
	}

	private static void writeVirtualExport(String directory, String name, String format, List<IwcmFile> files, JspWriter out)
	{
		if (files == null || (files.isEmpty() && !"snapshot".equals(format))) return;
		makeDirs(directory);
		IwcmFile target = new IwcmFile(PathFilter.getRealPath(directory), name);
		try (var output = new IwcmOutputStream(target)) {
			writeExport(output, format, files, out);
		} catch (IOException e) {
			Logger.error(e);
		}
	}

	/** Writes a complete archive or snapshot to the supplied stream, propagating any read or write failure. */
	public static void writeExport(OutputStream output, String format, List<IwcmFile> files, JspWriter out) throws IOException
	{
		if ("snapshot".equals(format)) {
			JSONArray result = new JSONArray();
			for (IwcmFile file : files) {
				result.put(new JSONObject().put("path", file.getVirtualPath())
						.put("modified", file.lastModified()).put("size", file.length()));
			}
			output.write(result.toString(3).getBytes(StandardCharsets.UTF_8));
			return;
		}
		try (ArchiveOutputStream<?> archive = "zip".equals(format) ? new ZipArchiveOutputStream(output)
				: new TarArchiveOutputStream(new GzipCompressorOutputStream(output)))
		{
			if (archive instanceof TarArchiveOutputStream tar) {
				tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX);
			}

			int count = 0;
			for (IwcmFile file : files)
			{
				String path = file.getVirtualPath();
				String name = path.startsWith("/") ? path.substring(1) : path;
				if (archive instanceof ZipArchiveOutputStream zip) {
					ZipArchiveEntry entry = new ZipArchiveEntry(name);
					entry.setSize(file.length());
					entry.setTime(file.lastModified());
					zip.putArchiveEntry(entry);
				} else if (archive instanceof TarArchiveOutputStream tar) {
					TarArchiveEntry entry = new TarArchiveEntry(name);
					entry.setSize(file.length());
					entry.setModTime(file.lastModified());
					tar.putArchiveEntry(entry);
				}
				try (var input = new IwcmInputStream(file)) {
					input.transferTo(archive);
				}
				archive.closeArchiveEntry();
				count++;
				if (out != null) {
					out.println("Adding file: " + Tools.escapeHtml(path) + "<br>");
					if (count % 15 == 0) out.println("<script language='javascript'>window.scrollBy(0,1000);</script>");
					out.flush();
				}
			}
		}
		if (out != null) {
			out.println("<br>Počet súborov: " + files.size() + "<br>");
			out.flush();
		}
	}

	public static List<IwcmFile> getFiles(IwcmFile directory, Date fromDate, Map<String, JSONObject> snapshot, List<String> doNotExport)
	{
		return getFiles(directory, fromDate, snapshot, doNotExport, file -> true);
	}

	public static List<IwcmFile> getFiles(IwcmFile directory, Date fromDate, Map<String, JSONObject> snapshot,
			List<String> doNotExport, Predicate<IwcmFile> include)
	{
		List<IwcmFile> result = new ArrayList<>();

		if (directory.exists())
		{
			IwcmFile[] fileList = directory.listFiles();
			for (IwcmFile file : fileList)
			{
				boolean add = true;

				if(doNotExport!=null)
				{
					for(String s : doNotExport)
					{
						if(file.getVirtualPath().startsWith(s))
						{
							add = false;
							break;
						}
					}
				}

				if(fromDate!=null && file.lastModified()<fromDate.getTime())
					add = false;

				if(snapshot!=null && snapshot.get(file.getVirtualPath())!=null)
				{
					try
					{
						long modified = Long.parseLong(snapshot.get(file.getVirtualPath()).get("modified").toString());
						if(file.lastModified()<=modified)
							add = false;
					}
					catch(Exception e)
					{
						sk.iway.iwcm.Logger.error(e);
					}
				}

				if(!add || !include.test(file))
					continue;

				if(file.isDirectory())
					result.addAll(getFiles(file, fromDate, snapshot, doNotExport, include));
				else
					result.add(file);
			}
		}

		return result;
	}

	public static List<IwcmFile> importFromZip(FileItem<?> archive, String tmpDir, JspWriter printWriter)
	{
		return importToVirtualDirectory(archive, true, tmpDir, printWriter);
	}

	public static List<IwcmFile> importFromTgz(FileItem<?> archive, String tmpDir, JspWriter printWriter)
	{
		return importToVirtualDirectory(archive, false, tmpDir, printWriter);
	}

	private static List<IwcmFile> importToVirtualDirectory(FileItem<?> archive, boolean zip, String tmpDir, JspWriter printWriter)
	{
		try
		{
			return extract(archive, zip, printWriter, (entry, input) -> writeVirtualEntry(tmpDir, entry, input));
		}
		catch (IOException e)
		{
			Logger.error(e);
			return new ArrayList<>();
		}
	}

	private static IwcmFile writeVirtualEntry(String tmpDir, ArchiveEntry entry, InputStream input)
	{
		try
		{
			String path = FileTools.resolveArchiveEntry(tmpDir, entry.getName());
			makeDirs(path.substring(0, path.lastIndexOf('/')));
			try (var output = new BufferedOutputStream(new IwcmOutputStream(path, true))) {
				input.transferTo(output);
			}
			IwcmFile file = IwcmFile.fromVirtualPath(path);
			file.setLastModified(entry.getLastModifiedDate().getTime());
			return file;
		}
		catch (IOException e)
		{
			Logger.error(e);
			return null;
		}
	}

	@FunctionalInterface
	interface EntryWriter<T> {
		/** Return null to skip an entry, or throw to stop extraction. */
		T write(ArchiveEntry entry, InputStream input) throws IOException;
	}

	/** Shares archive parsing and progress reporting between CMS destinations and private import workspaces. */
	static <T> List<T> extract(FileItem<?> archive, boolean zip, JspWriter printWriter, EntryWriter<T> writer) throws IOException
	{
		List<T> files = new ArrayList<>();
		try (var input = new BufferedInputStream(archive.getInputStream());
			 ArchiveInputStream<?> entries = zip ? new ZipArchiveInputStream(input)
					: new TarArchiveInputStream(new GzipCompressorInputStream(input)))
		{
			ArchiveEntry entry;
			while ((entry = entries.getNextEntry()) != null)
			{
				// Never restore links from an archive. ZIP entries are written as regular files.
				if (entry.isDirectory()) continue;
				if (entry instanceof TarArchiveEntry tar && tar.getLinkFlag() != TarConstants.LF_NORMAL
						&& tar.getLinkFlag() != TarConstants.LF_OLDNORM) continue;
				T file = writer.write(entry, entries);
				if (file == null) continue;
				files.add(file);
				if (printWriter != null)
				{
					printWriter.println("Extracting file: " + Tools.escapeHtml(entry.getName()) + "<br>");
					if (files.size() % 15 == 0)
						printWriter.println("<script language='javascript'>window.scrollBy(0,1000);</script>");
					printWriter.flush();
				}
			}
		}
		if (printWriter != null) {
			printWriter.println("<br>Počet súborov: " + files.size() + "<br>");
			printWriter.flush();
		}
		return files;
	}

	private static void makeDirs(String path)
	{
		IwcmFile dir = IwcmFile.fromVirtualPath(path);
		if(!dir.exists())
			dir.mkdirs();
	}
}
