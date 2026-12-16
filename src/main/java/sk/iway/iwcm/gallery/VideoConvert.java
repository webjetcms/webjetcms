package sk.iway.iwcm.gallery;

import java.awt.Dimension;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.editor.UploadFileForm;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;

/**
 * Converts videos and creates previews with native media tools, staging S3 files locally when required.
 *
 *@Title webjet4
 *@Company Interway s.r.o. (www.interway.sk)
 *@Copyright Interway s.r.o. (c) 2001-2007
 *@author $Author: jeeff $
 *@version $Revision: 1.18 $
 *@created Date: 7.9.2007 21:24:21
 *@modified $Date: 2009/01/15 10:08:45 $
 */
public class VideoConvert
{

	public static boolean convertToMp4(String sourceUrl, String destinationUrl, int width, int height, int bitRate, boolean keepOrig,
				HttpServletRequest request){
		return  convert("mp4", sourceUrl, destinationUrl, width, height, bitRate, keepOrig, request);
	}

	public static boolean convertToFlv(String sourceUrl, String destinationUrl, int width, int height, int bitRate, boolean keepOrig,
				HttpServletRequest request)
	{
		return convert("flv", sourceUrl, destinationUrl, width, height, bitRate, keepOrig, request);
	}

	/**
	 * Converts a video and generates previews, staging remote files and names unsuitable for native commands.
	 * The original is removed only after all requested variants have been published successfully.
	 *
	 * @param format output video format
	 * @param sourceUrl CMS path of the source video
	 * @param destinationUrl CMS output path; dimension suffixes are added for each variant
	 * @param width requested width outside gallery folders
	 * @param height requested height outside gallery folders
	 * @param bitRate output bitrate in kilobits per second
	 * @param keepOrig whether to retain the source after conversion
	 * @param request request receiving conversion progress in its session
	 * @return whether conversion and publication completed successfully
	 */
	public static boolean convert(String format, String sourceUrl, String destinationUrl, int width, int height, int bitRate, boolean keepOrig,
				HttpServletRequest request)
	{
		Dimension[] dims = null;
		IwcmFile source = IwcmFile.fromVirtualPath(sourceUrl);
		IwcmFile destination = IwcmFile.fromVirtualPath(destinationUrl);
		if (GalleryDB.isGalleryFolder(destinationUrl))
		{
			dims = GalleryDB.getDimension(destinationUrl);
			if ("small".equals(Constants.getString("galleryVideoMode")))
			{
				Dimension[] dimsNew = new Dimension[1];
				dimsNew[0] = new Dimension(dims[0].width, dims[0].height);
				dims = dimsNew;
			}
			else if ("big".equals(Constants.getString("galleryVideoMode")))
			{
				Dimension[] dimsNew = new Dimension[1];
				dimsNew[0] = new Dimension(dims[1].width, dims[1].height);
				dims = dimsNew;
			}
		}
		else
		{
			dims = new Dimension[1];
			dims[0] = new Dimension(width, height);
		}
		try (ConversionFiles files = new ConversionFiles(source, destination))
		{
			String videoPath = files.input(source);
			int originalBitRate = bitRate;
			for (int y = 0; y < dims.length; y++)
			{
				Dimension d = dims[y];
				// pre velky rozmer musime mat vacsi bitrate
				if (y > 0)
				{
					double pomer = (double) (dims[y].width * dims[y].height) / (double) (dims[0].width * dims[0].height);
					bitRate = (int) Math.round(originalBitRate * pomer);
				}
				Prop prop = Prop.getInstance(request);
				request.getSession().setAttribute("uploadProgressMessage", prop.getText("gallery.videoconvert.converting"));
				String ffmpegPath = Constants.getString("ffmpegPath").trim();
				File f = new File(ffmpegPath);
				if (f.exists() == false || f.isFile() == false || f.canRead() == false)
					return false;
				String destinationPath = Tools.getRealPath(
							destinationUrl.substring(0, destinationUrl.lastIndexOf('.')) + "." + d.width + "x" + d.height
										+ destinationUrl.substring(destinationUrl.lastIndexOf('.'), destinationUrl.length()));
				String flvFilename = files.output(destinationPath, y);
				//MBO: #15203 pre konverziu pouzijeme upravene rozmery, ak je niektory neparny, zvacsi sa o 1
				Dimension dimsToConvert = new Dimension(
						(int)( ((int)Math.round(d.getWidth()))%2==1 ? d.getWidth()+1 : d.getWidth() ),
						(int)( ((int)Math.round(d.getHeight()))%2==1 ? d.getHeight()+1 : d.getHeight() ) );

				validateConversionArguments(videoPath, flvFilename, format);
				List<String> args = ffmpegCommandLine(f, videoPath, flvFilename, format, bitRate, dimsToConvert);

				File flvFile=new File(flvFilename);
				if (flvFile.exists()){flvFile.delete();}
				Logger.println(VideoConvert.class, "LONGCMD:\n" + String.join(" ", args));
				long startTime = System.currentTimeMillis();
				long elapsedTime = 0;
				int perc = 1;
				Process proc = new ProcessBuilder(args).start();
				Logger.println(VideoConvert.class, "executed");
				InputStream stderr = proc.getErrorStream();
				BufferedReader br = new BufferedReader(new InputStreamReader(stderr, Constants.FILE_ENCODING));
				String line = null;
				float lengthInSeconds = 0;
				float time = 0;
				long fileSize = new File(videoPath).length();
				SimpleDateFormat formatter = new SimpleDateFormat("mm:ss");
				SimpleDateFormat sd = new SimpleDateFormat("ss");
				while ((line = br.readLine()) != null)
				{
					try
					{
						elapsedTime = System.currentTimeMillis() - startTime;
						request.getSession().setAttribute("elapsedTime", formatter.format(sd.parse(Long.toString(elapsedTime / 1000))));
						Logger.println(VideoConvert.class, line);
						// TODO: ffmpeg na zaciatku vypise dlzhu videa / pocet snimkov,
						// parsovat a dedukovat % hodnotu kompletnosti
						// pripadne vypocitavat zostavajuci cas do konca
						if (line.contains("Duration:"))
						{
							int start = line.indexOf("Duration:");
							String dur = line.substring(start + 8 + 2, start + 1 + 8 + 8 + 1);
							dur = dur.trim();
							String durArray[] = dur.split(":");
							if (durArray!=null && durArray.length==3)
							{
								lengthInSeconds = Tools.getIntValue(durArray[2],0);
								lengthInSeconds += Tools.getIntValue(durArray[1],0)*60;
								lengthInSeconds += Tools.getIntValue(durArray[0],0)*60*60;
							}
							System.out.println("dur="+dur+" lengthInSeconds"+lengthInSeconds);
						}
						time = progressSeconds(line, time);
						if (lengthInSeconds > 0)
						{
							float roundTmp = (float)Math.round((lengthInSeconds - (lengthInSeconds - time)) / (lengthInSeconds / 100.0));
							perc = Math.round(roundTmp);
							request.getSession().setAttribute(
										"remainingTime",
										formatter.format(sd.parseObject(Long.toString(Math.round((0.7 * (fileSize / 10000000.0))
													* ((100 - perc) / 100f))))));
							request.getSession().setAttribute("percentage", perc);
							System.out.println("percentage="+perc);
						}
						request.getSession().setAttribute("uploadProgressMessage", prop.getText("gallery.videoconvert.converting"));
					}
					catch (Exception ex)
					{
						sk.iway.iwcm.Logger.error(ex);
					}
				}
				br.close();
				int exitValue = proc.waitFor();
				Logger.println(VideoConvert.class, "ExitValue: " + exitValue);
				if (exitValue != 0) return false;
				if (format.toLowerCase().equals("flv") || format.toLowerCase().equals("mp4"))
				{
					if (format.toLowerCase().equals("flv"))
					{
						request.getSession().setAttribute("uploadProgressMessage", prop.getText("gallery.videoconvert.indexing"));
						String yamdiPath = Constants.getString("yamdiPath").trim();
						File yamdi = new File(yamdiPath);
						if (!yamdi.isFile() || !yamdi.canRead())
						{
							return false;
						}
						String[] yArgs = {yamdi.getAbsolutePath(), "-i", flvFilename, "-o", flvFilename + ".tmp"};
						Logger.println(VideoConvert.class, "LONGCMD:\n" + String.join(" ", yArgs));
						proc = new ProcessBuilder(yArgs).start();
						Logger.println(VideoConvert.class, "executed");
						stderr = proc.getErrorStream();
						br = new BufferedReader(new InputStreamReader(stderr, Constants.FILE_ENCODING));
						line = null;
						while ((line = br.readLine()) != null)
						{
							Logger.println(VideoConvert.class, line);
							request.getSession().setAttribute("uploadProgressMessage", prop.getText("gallery.videoconvert.indexing"));
						}
						br.close();
						exitValue = proc.waitFor();
						Logger.println(VideoConvert.class, "ExitValue: " + exitValue);
						if (exitValue != 0) return false;

					}
					String[] previewArgs = {
						f.getAbsolutePath(), "-i", videoPath, "-an", "-ss", "00:00:03", "-t", "00:00:01",
						"-r", "1", "-y", "-s", d.width + "x" + d.height,
						flvFilename.substring(0, flvFilename.lastIndexOf('.')) + "%d.jpg"
					};
					Logger.println(VideoConvert.class, "LONGCMD:\n" + String.join(" ", previewArgs));
					request.getSession()
								.setAttribute("uploadProgressMessage", prop.getText("gallery.videoconvert.creating_thumbnail"));
					proc = new ProcessBuilder(previewArgs).start();
					Logger.println(VideoConvert.class, "executed");
					stderr = proc.getErrorStream();
					br = new BufferedReader(new InputStreamReader(stderr, Constants.FILE_ENCODING));
					line = null;
					while ((line = br.readLine()) != null)
					{
						Logger.println(VideoConvert.class, line);
						request.getSession().setAttribute("uploadProgressMessage",
									prop.getText("gallery.videoconvert.creating_thumbnail"));
					}
					br.close();
					exitValue = proc.waitFor();
					Logger.println(VideoConvert.class, "ExitValue: " + exitValue);
					if (exitValue != 0) return false;
					// ffmpeg -i video.flv -an -ss 00:00:03 -t 00:00:01 -r 1 -y -s
					// 320x240 video%d.jpg

					//zmen .flv.tmp subor na .flv
					File video = new File(flvFilename);

					if (format.toLowerCase().equals("flv"))
					video.delete();
					renameFile(flvFilename + ".tmp", flvFilename);

					video = new File(flvFilename);

					// vytvori to viac obrazkov, chceme len jeden
					renameFile(flvFilename.substring(0, flvFilename.lastIndexOf('.')) + "3.jpg", flvFilename.substring(0, flvFilename
								.lastIndexOf('.'))
								+ ".jpg");
					renameFile(flvFilename.substring(0, flvFilename.lastIndexOf('.')) + "2.jpg", flvFilename.substring(0, flvFilename
								.lastIndexOf('.'))
								+ ".jpg");
					renameFile(flvFilename.substring(0, flvFilename.lastIndexOf('.')) + "1.jpg", flvFilename.substring(0, flvFilename
								.lastIndexOf('.'))
								+ ".jpg");
					String imageName=flvFilename.substring(0, flvFilename.lastIndexOf('.'))+ ".jpg";
					// sme galeria?
					String imageUrl = destinationUrl.substring(0, destinationUrl.lastIndexOf('.')) + "." + d.width + "x" + d.height
								+ ".jpg";
					if (files.staged()) {
						IwcmFile preview = new IwcmFile(imageName);
						if (!video.isFile() || video.length() == 0 || !preview.isFile() || preview.length() == 0) {
							return false;
						}
						if (!FileTools.copyFile(new IwcmFile(video), new IwcmFile(destinationPath)) ||
								!FileTools.copyFile(preview, IwcmFile.fromVirtualPath(imageUrl))) {
							return false;
						}
					}
					if (GalleryDB.isGalleryFolder(imageUrl))
					{
						GalleryDB.resizePicture(Tools.getRealPath(imageUrl), imageUrl.substring(0, imageUrl
									.lastIndexOf('/')));
					}
				} else if (files.staged() && !FileTools.copyFile(new IwcmFile(flvFilename), new IwcmFile(destinationPath))) {
					return false;
				}
			}

			if (!keepOrig && !source.delete())
			{
				return false;
			}
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
			if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
			return false;
		}
		finally {
			request.getSession().removeAttribute("uploadProgressMessage");
		}
		return true;
	}

	public static boolean convertAudio(String format, String sourceUrl, String destinationUrl, int bitRate, boolean keepOrig, HttpServletRequest request)
	{
		IwcmFile source = IwcmFile.fromVirtualPath(sourceUrl);
		IwcmFile destination = IwcmFile.fromVirtualPath(destinationUrl);
		try (ConversionFiles files = new ConversionFiles(source, destination))
		{
			String videoPath = files.input(source);

			Prop prop = Prop.getInstance(request);
			request.getSession().setAttribute("uploadProgressMessage", prop.getText("gallery.audioconvert.converting"));
			String ffmpegPath = Constants.getString("ffmpegPath").trim();
			File f = new File(ffmpegPath);
			if (f.exists() == false || f.isFile() == false || f.canRead() == false)
				return false;
			String flvFilename = files.output(destination.getPath(), 0);
			validateConversionArguments(videoPath, flvFilename, format);
			File flvFile=new File(flvFilename);
			if (flvFile.exists()){
				if(flvFile.delete() == false) return false;
			}
			String[] args = {f.getAbsolutePath(), "-i", videoPath, "-f", format, "-ab", bitRate + "k", flvFilename};
			Logger.println(VideoConvert.class, "LONGCMD:\n" + String.join(" ", args));
			long startTime = System.currentTimeMillis();
			long elapsedTime = 0;
			int perc = 1;
			Process proc = new ProcessBuilder(args).start();
			Logger.println(VideoConvert.class, "executed");
			InputStream stderr = proc.getErrorStream();
			BufferedReader br = new BufferedReader(new InputStreamReader(stderr, Constants.FILE_ENCODING));
			String line = null;
			float lengthInSeconds = 0;
			float time = 0;
			long fileSize = new File(videoPath).length();
			SimpleDateFormat formatter = new SimpleDateFormat("mm:ss");
			SimpleDateFormat sd = new SimpleDateFormat("ss");
			while ((line = br.readLine()) != null)
			{
				elapsedTime = System.currentTimeMillis() - startTime;
				request.getSession().setAttribute("elapsedTime", formatter.format(sd.parse(Long.toString(elapsedTime / 1000))));
				Logger.println(VideoConvert.class, line);
				// TODO: ffmpeg na zaciatku vypise dlzhu videa / pocet snimkov,
				// parsovat a dedukovat % hodnotu kompletnosti
				// pripadne vypocitavat zostavajuci cas do konca
				if (line.contains("Duration:"))
				{
					int start = line.indexOf("Duration:");
					String dur = line.substring(start + 8 + 2, start + 1 + 8 + 8 + 1);
					dur = dur.trim();
					String durArray[] = dur.split(":");
					if (durArray!=null && durArray.length==3)
					{
						lengthInSeconds = Tools.getIntValue(durArray[2],0);
						lengthInSeconds += Tools.getIntValue(durArray[1],0)*60;
						lengthInSeconds += Tools.getIntValue(durArray[0],0)*60*60;
					}
					System.out.println("dur="+dur+" lengthInSeconds"+lengthInSeconds);
				}
				time = progressSeconds(line, time);
				if (lengthInSeconds > 0)
				{
					float roundTmp = (float)Math.round((lengthInSeconds - (lengthInSeconds - time)) / (lengthInSeconds / 100.0));
					perc = Math.round(roundTmp);
					request.getSession().setAttribute(
								"remainingTime",
								formatter.format(sd.parseObject(Long.toString(Math.round((0.7 * (fileSize / 1000000.0))
											* ((100 - perc) / 100f))))));
					request.getSession().setAttribute("percentage", perc);
					System.out.println("percentage="+perc);
				}
				request.getSession().setAttribute("uploadProgressMessage", prop.getText("gallery.audioconvert.converting"));
			}
			br.close();
			int exitValue = proc.waitFor();
			Logger.println(VideoConvert.class, "ExitValue: " + exitValue);

			if (exitValue != 0 || !flvFile.isFile() || flvFile.length() == 0) {
				return false;
			}
			if (files.staged() && !FileTools.copyFile(new IwcmFile(flvFile), destination)) {
				return false;
			}
			if (!keepOrig && !source.delete()) {
				return false;
			}
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
			return false;
		}
		finally
		{
			request.getSession().removeAttribute("uploadProgressMessage");
		}
		return true;
	}

	public static boolean renameFile(String oldFilePath, String newFilePath)
	{
		boolean renamed = false;
		try
		{
			File renameFile = new File(oldFilePath);
			if (renameFile.exists() == false)
				return false;
			renamed = renameFile.renameTo(new File(newFilePath));
			if (renamed == false)
			{
				File newFile = new File(newFilePath);
				File oldFile = new File(oldFilePath);
				if(newFile.createNewFile() == false) return false;
				FileInputStream inStream = new FileInputStream(oldFile);
				FileOutputStream out = new FileOutputStream(newFile);
				int c;
				byte[] buff = new byte[150000];
				while ((c = inStream.read(buff)) != -1)
				{
					out.write(buff, 0, c);
				}
				out.close();
				inStream.close();
				renamed = true;
				try
				{
					// skus ho zmazat
					oldFile.delete();
				}
				catch (Exception ex)
				{
					sk.iway.iwcm.Logger.error(ex);
				}
			}
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
		return renamed;
	}

	/** FFmpeg reports seconds or HH:MM:SS.ss. Ignore unavailable timestamps during startup. */
	static float progressSeconds(String line, float previous) {
		int marker = line.indexOf("time=");
		if (marker < 0) {
			return previous;
		}
		String value = line.substring(marker + "time=".length()).stripLeading().split("\\s+", 2)[0];
		if (value.startsWith("-")) {
			return previous;
		}
		String[] parts = value.split(":");
		if (parts.length == 3) {
			return Tools.getIntValue(parts[0], 0) * 3600 + Tools.getIntValue(parts[1], 0) * 60
					+ Tools.getFloatValue(parts[2], 0);
		}
		return Tools.getFloatValue(value, previous);
	}

	/** Use generated names for native tools while keeping the original CMS paths for publication. */
	private static final class ConversionFiles implements AutoCloseable {
		private final Path directory;
		private final Path destinationDirectory;

		ConversionFiles(IwcmFile source, IwcmFile destination) throws IOException {
			boolean stageInput = FileTools.requiresCommandPathStaging(source.getPath());
			boolean stageOutput = FileTools.requiresCommandPathStaging(destination.getPath());
			destinationDirectory = Path.of(destination.getPath()).normalize().getParent();
			if (stageInput || stageOutput || source.isRemote() || destination.isRemote()) {
				directory = Files.createTempDirectory("webjet-video-");
			} else {
				directory = null;
			}
		}

		boolean staged() {
			return directory != null;
		}

		String input(IwcmFile source) throws IOException {
			if (!staged()) {
				return source.getPath();
			}
			Path input = workingFile("source", source.getName());
			if (!FileTools.copyToTempFile(source, input)) {
				throw new IOException("Unable to stage media for FFmpeg");
			}
			return input.toString();
		}

		String output(String path, int variant) {
			FileTools.validateAbsoluteFilePath(path);
			// A dimension suffix must never move a variant outside the requested CMS folder.
			Path target = Path.of(path).normalize();
			if (destinationDirectory == null || !target.startsWith(destinationDirectory)) {
				throw new IllegalArgumentException("Invalid media output directory");
			}
			if (!staged()) {
				return target.toString();
			}
			return workingFile("result-" + variant, target.getFileName().toString()).toString();
		}

		private Path workingFile(String name, String original) {
			String extension = FileTools.getFileExtension(original);
			if (!extension.matches("[a-z0-9]+")) {
				throw new IllegalArgumentException("Invalid media extension");
			}
			return directory.resolve(name + "." + extension);
		}

		@Override
		public void close() {
			if (staged() && !FileTools.deleteDirTree(new IwcmFile(directory))) {
				Logger.error(VideoConvert.class, "Cannot delete video staging directory: " + directory);
			}
		}
	}

	private static void validateConversionArguments(String from, String to, String format)
	{
		FileTools.validateCommandPath(from);
		FileTools.validateCommandPath(to);
		if (format == null || !format.matches("[A-Za-z0-9][A-Za-z0-9_-]*"))
		{
			throw new IllegalArgumentException("Invalid FFmpeg format");
		}
	}

	private static List<String> ffmpegCommandLine(File ffmpeg, String from, String to, String format, int bitRate, Dimension d)
	{
		List<String> params = Arrays.asList(Tools.getTokens(Constants.getString("ffmpegParams"), " "));
		Map<String, String> values = Map.of("from", from, "to", to, "format", format,
				"dimension", d.width + "x" + d.height, "bitrate", bitRate + "k");
		if (params.isEmpty() || !"ffmpeg".equals(params.get(0)) || !params.containsAll(values.keySet()))
		{
			throw new IllegalArgumentException("Invalid ffmpegParams template");
		}
		List<String> command = new ArrayList<>(params.size());
		command.add(ffmpeg.getAbsolutePath());
		for (String param : params.subList(1, params.size()))
		{
			command.add(values.getOrDefault(param, param));
		}
		return command;
	}

	/**
	 * Converts an uploaded video using editor or gallery settings and returns the selected variant.
	 *
	 * @param my_form requested dimensions, bitrate and original retention; invalid sizes are normalized
	 * @param fileURL CMS source path
	 * @param request request receiving progress and selected image dimensions
	 * @return converted video URL, or null when conversion or publication fails
	 */
	public static String convert(UploadFileForm my_form, String fileURL, HttpServletRequest request)
	{
		if (my_form.getBitRate()<32) my_form.setBitRate(360);
		if (my_form.getVideoWidth()<32) my_form.setVideoWidth(320);
		if (my_form.getVideoHeight()<32) my_form.setVideoHeight(240);

		if (my_form.getVideoWidth()%8!=0 || my_form.getVideoHeight()%8!=0)
		{
			my_form.setVideoWidth((my_form.getVideoWidth()/8)*8);
			my_form.setVideoHeight((my_form.getVideoHeight()/8)*8);
		}

		String flvUrl = fileURL.substring(0, fileURL.lastIndexOf('.'))+"."+Constants.getString("defaultVideoFormat");

		if (GalleryDB.isGalleryFolder(flvUrl))
		{
			String flvDir = flvUrl.substring(0, flvUrl.lastIndexOf("/"));
			Dimension[] dm=GalleryDB.getDimension(flvDir);
			Dimension dSmall = dm[0];
			Dimension dNormal = dm[1];

			if (dSmall.width%8!=0 || dSmall.height%8!=0 || dNormal.width%8!=0 || dNormal.height%8!=0)
			{
				changeDimension((dSmall.width/8)*8, (dSmall.height/8)*8, (dNormal.width/8)*8, (dNormal.height/8)*8, flvDir);
			}
		}

		if (!VideoConvert.convert(Constants.getString("defaultVideoFormat"), fileURL, flvUrl, my_form.getVideoWidth(), my_form.getVideoHeight(), my_form.getBitRate(), my_form.isKeepOriginalVideo(), request)) return null;

		if (GalleryDB.isGalleryFolder(flvUrl))
		{
			Dimension[] dm=GalleryDB.getDimension(flvUrl.substring(0,flvUrl.lastIndexOf('/')));
			if (dm.length>0)
			{
				Dimension min=dm[0];
				for (Dimension d:dm)
				{
					if (d.width<min.width && d.height<min.height)
					{
						min=d;
					}
				}
				flvUrl=fileURL.substring(0, fileURL.lastIndexOf('.'))+"."+min.width+"x"+min.height+"."+Constants.getString("defaultVideoFormat");
				request.setAttribute("imageWidth", Integer.toString(min.width));
				request.setAttribute("imageHeight",Integer.toString(min.height));
			}
		}
		else
		{
			flvUrl=fileURL.substring(0, fileURL.lastIndexOf('.'))+"."+my_form.getVideoWidth()+"x"+my_form.getVideoHeight()+"."+Constants.getString("defaultVideoFormat");
			request.setAttribute("imageWidth", Integer.toString(my_form.getVideoWidth()));
			request.setAttribute("imageHeight",Integer.toString(my_form.getVideoHeight()));
		}

		return flvUrl;
	}

	private static void changeDimension(int smallWidth, int smallHeight, int normalWidth, int normalHeight, String imagePath)
	{
		Connection db_conn = null;
		PreparedStatement ps = null;

		try
		{
			db_conn = DBPool.getConnection();
			ps = db_conn.prepareStatement("update gallery_dimension set image_width = ?,image_height=?, " +
					"normal_width = ? , normal_height = ? " +
					"where image_path = ? and domain_id = ?");
			int index=1;
			ps.setInt(index++, smallWidth);
			ps.setInt(index++, smallHeight);
			ps.setInt(index++, normalWidth);
			ps.setInt(index++, normalHeight);
			ps.setString(index++, imagePath);
			ps.setInt(index++, CloudToolsForCore.getDomainId());
			ps.execute();


			ps.close();
			db_conn.close();

			ps = null;
			db_conn = null;
		}
		catch (Exception ex)
		{
			sk.iway.iwcm.Logger.error(ex);
		}
		finally
		{
			try
			{
				if (ps != null)
					ps.close();
				if (db_conn != null)
					db_conn.close();
			}
			catch (Exception ex2)
			{
			}
		}

	}


	/**
	 * Vrati true ak sa dany subor je mozne povazovat za video subor
	 * @param fileName
	 * @return
	 */
	public static boolean isVideoFile(String fileName)
	{
		if (Tools.isEmpty(fileName)) return false;

		fileName = fileName.toLowerCase();

		if (fileName.indexOf(".mpg")!=-1 || fileName.indexOf(".mpeg")!=-1 ||
		   	    fileName.indexOf(".avi")!=-1 || fileName.indexOf(".qt")!=-1 ||
		   	    fileName.indexOf(".mp4")!=-1 || fileName.indexOf(".wmv")!=-1 ||
		   	    fileName.indexOf(".vob")!=-1 || fileName.indexOf(".mov")!=-1 ||
		   	    fileName.indexOf(".flv")!=-1 || fileName.indexOf(".m4v")!=-1)
		{
			return true;
		}

		return false;
	}

	/**
	 * Creates a JPEG preview beside the video, staging S3 files locally for ffmpeg.
	 *
	 * @param videoPath physical video path used to resolve CMS storage
	 * @param d optional preview dimensions; null retains the source dimensions
	 * @return physical preview path, or null if processing or publication fails
	 * @throws IOException retained for compatibility with existing callers; processing failures are logged
	 * @throws InterruptedException retained for compatibility; interruption restores the thread's interrupt flag
	 */
	public static String makeScreenshot(String videoPath, Dimension d) throws IOException, InterruptedException
	{
	    String imageName = null;
	    IwcmFile source = new IwcmFile(videoPath);
	    Path staging = null;
	    try
        {
            if (source.isS3()) {
                staging = Files.createTempDirectory("webjet-video-preview-");
                videoPath = staging.resolve(source.getName()).toString();
                if (!FileTools.copyToTempFile(source, Path.of(videoPath))) return null;
            }
            String flvFilename = videoPath;

            List<String> arguments = new ArrayList<String>();
            String ffMpegPath = Constants.getString("ffmpegPath").trim();

            arguments.add(ffMpegPath);
            arguments.add("-i");
            arguments.add(videoPath);
            arguments.add("-an");
            arguments.add("-ss");
            arguments.add("00:00:03");
            arguments.add("-t");
            arguments.add("00:00:01");
            arguments.add("-r");
            arguments.add("1");
            arguments.add("-y");


            if (d != null)
            {
                arguments.add("-s");
                arguments.add(d.width + "x" + d.height);
            }

            arguments.add(flvFilename.substring(0, flvFilename.lastIndexOf('.')) + "%d.jpg");

            String params = StringUtils.join(arguments, " ");
            String[] args = new String[arguments.size()];

            Logger.println(VideoConvert.class, "LONGCMD:\n" + params);
            Runtime rt = Runtime.getRuntime();
            Process proc = rt.exec(arguments.toArray(args));
            Logger.println(VideoConvert.class, "executed");
            InputStream stderr = proc.getErrorStream();
            BufferedReader br = new BufferedReader(new InputStreamReader(stderr, Constants.FILE_ENCODING));
            String line = null;
            while ((line = br.readLine()) != null)
            {
                Logger.println(VideoConvert.class, line);
            }
            br.close();
            int exitValue = proc.waitFor();
            Logger.println(VideoConvert.class, "ExitValue: " + exitValue);
            if (exitValue != 0) return null;
            // ffmpeg -i video.flv -an -ss 00:00:03 -t 00:00:01 -r 1 -y -s
            // 320x240 video%d.jpg


            // vytvori to viac obrazkov, chceme len jeden
            renameFile(flvFilename.substring(0, flvFilename.lastIndexOf('.')) + "3.jpg", flvFilename.substring(0, flvFilename
                    .lastIndexOf('.'))
                    + ".jpg");
            renameFile(flvFilename.substring(0, flvFilename.lastIndexOf('.')) + "2.jpg", flvFilename.substring(0, flvFilename
                    .lastIndexOf('.'))
                    + ".jpg");
            renameFile(flvFilename.substring(0, flvFilename.lastIndexOf('.')) + "1.jpg", flvFilename.substring(0, flvFilename
                    .lastIndexOf('.'))
                    + ".jpg");
            imageName = flvFilename.substring(0, flvFilename.lastIndexOf('.')) + ".jpg";
            if (!new File(imageName).isFile()) return null;
            if (source.isS3()) {
                IwcmFile target = new IwcmFile(source.getPath().substring(0, source.getPath().lastIndexOf('.')) + ".jpg");
                if (!FileTools.copyFile(new IwcmFile(imageName), target)) return null;
                imageName = target.getPath();
            }
        }
        catch (Exception ex)
        {
            sk.iway.iwcm.Logger.error(ex);
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            return null;
        }
        finally {
            if (staging != null && !FileTools.deleteDirTree(new IwcmFile(staging))) Logger.error(VideoConvert.class, "Cannot delete video staging directory: " + staging);
        }
		return imageName;
	}
}
