package sk.iway.iwcm.admin.upload;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

import org.apache.commons.lang3.RandomStringUtils;
import org.json.JSONException;
import org.json.JSONObject;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.FileBrowserTools;
import sk.iway.iwcm.common.ImageTools;
import sk.iway.iwcm.common.UploadFileTools;
import sk.iway.iwcm.gallery.ImageInfo;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmInputStream;
import sk.iway.iwcm.io.IwcmOutputStream;
import sk.iway.iwcm.system.stripes.MultipartWrapper;
import sk.iway.iwcm.users.UsersDB;

/**
 * Receives administrative uploads in chunks, validates their destination, and assembles them.
 * Completed uploads are either written directly to an approved folder or retained temporarily
 * for a subsequent conflict-resolution request.
 */
@WebServlet("/admin/upload/chunk")
@MultipartConfig
public class AdminUploadServlet extends HttpServlet
{
	private static final long serialVersionUID = 1L;
    private static final String PARTIAL_UPLOAD_PREFIX = "partialUploadFile";
	private static final Map<String,PathHolder> temporary = new ConcurrentHashMap<>();

	/**
	 * Validates and stores one upload chunk, assembling and processing the file after the final chunk.
	 * File archive requests also preserve their validated bulk metadata across all chunks.
	 *
	 * @param request multipart upload request
	 * @param response response receiving the JSON upload status
	 * @throws ServletException when the servlet container cannot process the multipart request
	 * @throws IOException when request data cannot be read or the response cannot be written
	 */
	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException
	{
        // Serialize requests sharing this session in one JVM so concurrent chunks cannot both
        // validate against the same byte count or insert the same chunk index.
        synchronized (request.getSession()) {
            receiveUpload(request, response);
        }
    }

    private void receiveUpload(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException
    {
        String name = request.getParameter("name");
        String destinationFolder = AdminUploadValidator.normalizeDestinationFolder(request.getParameter("destinationFolder"));
        boolean writeDirectlyToDestination = "true".equals(request.getParameter("writeDirectlyToDestination"));
        String overwriteMode = request.getParameter("overwriteMode");
        boolean isBase64 = "base64".equals(request.getParameter("encoding"));
        String uploadType = Tools.getStringValue(request.getParameter("uploadType"), "");
        boolean saveIntoArchive = "fileArchive".equals(uploadType);
        FileArchiveBulkUploadOptions bulkUploadOptions = null;

        JSONObject output = new JSONObject();

		if (name == null) {
			//dropzone.js kompatibilita
			Part filePart = request.getPart("file");
			name = filePart.getSubmittedFileName();
        }
        String originalName = name;

        if (destinationFolder!=null && (saveIntoArchive || destinationFolder.startsWith("/files") || destinationFolder.startsWith("/images") || destinationFolder.startsWith("/shared"))) {
            name = AdminUploadValidator.normalizeFileName(name);
        }

		Logger.debug(AdminUploadServlet.class, "doPost, name="+name);

        Identity user = UsersDB.getCurrentUser(request);

        // Check identity, file type and destination first, without trusting client size metadata.
        // Zero defers only the size check; the actual Part stream is counted before writing below.
        long fileSize = 0;

        String extension = FileTools.getFileExtension(name);

        int chunk = Tools.getIntValue(request.getParameter("chunk"), 0);
        int chunks = Tools.getIntValue(request.getParameter("chunks"), 0);

        //dropzone.js compatibility
        if (request.getParameter("dzchunkindex")!=null) chunk = Tools.getIntValue(request.getParameter("dzchunkindex"), 0);
        if (request.getParameter("dztotalchunkcount")!=null) chunks = Tools.getIntValue(request.getParameter("dztotalchunkcount"), 0);

        HttpSession session = request.getSession();
        String partialUploadSessionKey = PARTIAL_UPLOAD_PREFIX + "-" + name;
        String uploadId = request.getParameter("dzuuid");
        if (Tools.isNotEmpty(uploadId)) {
            try {
                partialUploadSessionKey = PARTIAL_UPLOAD_PREFIX + ":" + UUID.fromString(uploadId) + ":" + name;
            } catch (IllegalArgumentException e) {
                writeUploadFailure(request, response, name, false);
                return;
            }
        }
        PartialUploadHolder holder = (PartialUploadHolder)session.getAttribute(partialUploadSessionKey);

        String errorKey;
        // Accept only the next expected chunk with an unchanged total count. Rejecting retries
        // and gaps keeps the stored paths and byte counter aligned instead of resetting the upload.
        if (chunk < 0 || chunks < 0 || (chunks == 0 ? chunk != 0 : chunk >= chunks)
                || (holder == null ? chunk != 0
                    : holder.getChunks() != chunks || holder.getPartPaths().size() != chunk || chunk == 0)) {
            errorKey = "multiple_files_upload.upload_error";
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        } else if (saveIntoArchive) {
            errorKey = AdminUploadValidator.validateUserAndFile(
                name, uploadType, fileSize, user, request
            );
            if (errorKey == null) {
                String referer = request.getHeader("referer");
                errorKey = FileArchiveUploadService.validateArchiveUploadPermission(user, destinationFolder, referer);
                if (errorKey == null) {
                    destinationFolder = FileArchiveUploadService.normalizeArchiveFolder(destinationFolder);
                    if (chunk > 0 && holder != null && holder.getFileArchiveBulkUploadOptions() != null) {
                        bulkUploadOptions = holder.getFileArchiveBulkUploadOptions();
                    } else {
                        bulkUploadOptions = FileArchiveBulkUploadOptions.fromRequest(request);
                    }
                    errorKey = bulkUploadOptions.getErrorKey();
                }
            }
        } else {
            errorKey = AdminUploadValidator.validateChunk(
                destinationFolder, name, uploadType, fileSize,
                writeDirectlyToDestination, user, request
            );
        }

		if (errorKey != null) {
			cleanupPartialUpload(session, partialUploadSessionKey, holder);
			try {
				Prop prop = Prop.getInstance();
				output.put("error", prop.getText(errorKey));
				output.put("file", name);
				output.put("success", false);
			}
			catch (JSONException e) {
                Logger.error(AdminUploadServlet.class, e);
			}
		}
        else {
            Logger.debug(AdminUploadServlet.class, "doPost, chunk="+chunk+" chunks="+chunks);

            if (holder==null)
            {
                holder = new PartialUploadHolder(chunks, name);
                holder.setFileArchiveBulkUploadOptions(bulkUploadOptions);
                session.setAttribute(partialUploadSessionKey, holder);
            }
            boolean isLast = false;
            if (holder.getPartPaths().size()+1 == holder.getChunks() || holder.getChunks()==0)
            {
                //je to posledny alebo jediny chunk
                isLast = true;
            }

            //zapisem data do docasneho suboru
            File tempFolder = new File(Tools.getRealPath("/WEB-INF/tmp/"));
            if (tempFolder.exists()==false) tempFolder.mkdirs();
            File tempUploadFile = null;
            long maxBytes = UploadFileTools.getUploadMaxSize(user, uploadType);
            // getUploadMaxSize already returns bytes; zero preserves the unlimited profile.
            // Include earlier chunks in the count, and update the holder only after this Part closes successfully.
            try {
                Part filePart = request.getPart("file");
                if (filePart == null) throw new IOException("Missing upload part");
                tempUploadFile = File.createTempFile("upload-", "."+extension, tempFolder);
                try (InputStream input = filePart.getInputStream();
                        FileOutputStream outputStream = new FileOutputStream(tempUploadFile)) {
                    holder.setReceivedBytes(copyWithinLimit(input, outputStream, holder.getReceivedBytes(), maxBytes));
                }
            } catch (IOException | ServletException | IllegalStateException ex) {
                // This Part is not in the holder yet, so remove it separately before discarding earlier chunks.
                if (tempUploadFile != null) tempUploadFile.delete();
                cleanupPartialUpload(session, partialUploadSessionKey, holder);
                writeUploadFailure(request, response, name, ex instanceof UploadLimitException);
                return;
            }

            String filePartName = tempUploadFile.getAbsolutePath();//filePart.get//getName();
            holder.getPartPaths().add(chunk, filePartName);
            if (!isLast) {
                session.setAttribute(partialUploadSessionKey, holder); //this update holder also in redis
            }
            try {
                output.put("chunk-uploaded", chunk);
                output.put("size", new File(filePartName).length());
                output.put("success", true);
            } catch (JSONException e) {
                //
            }

            if (isLast)
            {
                session.removeAttribute(partialUploadSessionKey);
                // mam posledny, spojim ich do jedneho

                String random = RandomStringUtils.secure().next(15, true, true);
                boolean destinationFileExists = false;
                IwcmFile staging = null;
                boolean retainStaging = false;
                int imageResult = 0;
                try
                {
                    IwcmFile outputFile = null;
                    String destinationVirtualPath = "";

                    // Reassemble and recount into a private disk file before opening the destination.
                    // This prevents a changed or oversized stored chunk from truncating an existing target.
                    staging = new IwcmFile(File.createTempFile(random, "."+extension, tempFolder));
                    long assembledBytes = 0;
                    try (FileOutputStream assembled = new FileOutputStream(staging.getAbsolutePath())) {
                        for (String chunkPath : holder.getPartPaths()) {
                            try (FileInputStream input = new FileInputStream(chunkPath)) {
                                assembledBytes = copyWithinLimit(input, assembled, assembledBytes, maxBytes);
                            }
                        }
                    }
                    if (assembledBytes != holder.getReceivedBytes()) throw new IOException("Upload parts changed");
                    // Decode editor content while it is still staged, so decoding failures also preserve the target.
                    if (isBase64) {
                        imageResult = decodeBase64File(staging);
                        if (imageResult != 0) throw new IOException("Image decoding failed, result=" + imageResult);
                    }
                    if (saveIntoArchive == false && writeDirectlyToDestination && Tools.isNotEmpty(destinationFolder) && FileBrowserTools.hasForbiddenSymbol(destinationFolder)==false)
                    {
                        IwcmFile dirFile = new IwcmFile(Tools.getRealPath(destinationFolder));
                        if (dirFile.exists()==false) dirFile.mkdirs();

                        //over, ci subor v destinacii existuje
                        destinationVirtualPath = destinationFolder + name;
                        outputFile = new IwcmFile(Tools.getRealPath(destinationVirtualPath));
                        if (outputFile.exists()) {

                            if ("keepboth".equals(overwriteMode)) {
                                //ziskaj meno noveho suboru
                                name = UploadService.getKeppBothFileName(destinationFolder, name);

                                if (name != null) {
                                    destinationVirtualPath = destinationFolder + name;
                                    outputFile = new IwcmFile(Tools.getRealPath(destinationVirtualPath));
                                } else {
                                    destinationFileExists = true;
                                }

                            }
                            else {
                                destinationFileExists = true;
                            }
                        }

                        //ak subor neexistuje mozeme ho rovno zapisat
                        if (destinationFileExists==false || "overwrite".equals(overwriteMode)) {
                            // All received bytes have passed the limit checks; only now publish the staged content.
                            if (!FileTools.copyFile(staging, outputFile)) {
                                throw new IOException("Could not publish upload");
                            }
                            destinationFileExists = false;
                        } else {
                            destinationVirtualPath = "";
                        }
                    }

                    if (outputFile == null || destinationVirtualPath.isEmpty()) {
                        // Keep the assembled file for a later conflict decision or a non-direct upload.
                        outputFile = staging;
                    }

                    //output = "{\"name\":\""+name+"\",\"key\":\""+random+"\"}";
                    try
                    {
                        if (Tools.isNotEmpty(destinationVirtualPath))
                        {
                            UploadService uploadService = new UploadService(destinationVirtualPath, request);
                            uploadService.process();
                            if (uploadService.getErrorKey() != null) {
                                output.put("success", false);
                                output.put("error", Prop.getInstance(request).getText(uploadService.getErrorKey()));
                            }
                            Logger.debug(AdminUploadServlet.class, "upload processed, removed="+uploadService.getRemovedUrls()+" added="+uploadService.getAddedUrls());

                            Adminlog.add(Adminlog.TYPE_FILE_UPLOAD, "File upload (xhr), path=" + destinationVirtualPath, -1, -1);
                        }

                        if ("skip".equals(overwriteMode) && destinationFileExists)  {
                            if (outputFile != null) outputFile.delete();
                            destinationFileExists = false;
                        }

                        output.put("name", name);
                        output.put("destinationFolder", destinationFolder);
                        output.put("uploadType", uploadType);
                        output.put("virtualPath", destinationVirtualPath);
                        output.put("key", random);
                        output.put("exists", destinationFileExists);
                    }
                    catch (JSONException e) {
                        Logger.error(AdminUploadServlet.class, e);
                    }
                    if (outputFile != null) {
                        temporary.put(random, new PathHolder(name, outputFile.getAbsolutePath(), Tools.getNow()));
                        // A retained staging file belongs to the returned key and must survive this request's cleanup.
                        retainStaging = outputFile == staging;

                        if (saveIntoArchive && writeDirectlyToDestination) {
                            Prop prop = Prop.getInstance(request);
                            FileArchiveUploadService.saveNewArchiveFile(user, prop, destinationFolder, name,
                                originalName, random, bulkUploadOptions, output);
                        }
                    }
                }
                catch (IOException ioe)
                {
                    Logger.error(AdminUploadServlet.class, ioe);
                    output.put("success", false);
                    if (ioe instanceof UploadLimitException) {
                        response.setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
                        request.setAttribute("permissionDenied", "fileSize");
                    }
                    output.put("error", Prop.getInstance(request).getText(imageResult != 0
                        ? ImageTools.getErrorKey(imageResult) : "multiple_files_upload.upload_error"));
                }
                finally {
                    // Always remove the individual chunks, but preserve staging handed to a later consumer.
                    cleanupPartialUpload(session, partialUploadSessionKey, holder);
                    if (staging != null && !retainStaging) staging.delete();
                }
            }
            else
            {
                MultipartWrapper.slowdownUpload();
            }
        }

		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write(output.toString());
	}

    /** Counts actual bytes before each write, including the preceding chunks, without overflowing. */
    private static long copyWithinLimit(InputStream input, OutputStream output, long received, long limit) throws IOException {
        if (received < 0 || (limit > 0 && received > limit)) throw new UploadLimitException();
        byte[] buffer = new byte[1024];
        int read;
        while ((read = input.read(buffer)) != -1) {
            // Compare against remaining capacity before addition and before writing the block.
            // Subtraction avoids overflow and still accepts a file exactly at the configured limit.
            if (read > Long.MAX_VALUE - received || (limit > 0 && read > limit - received)) {
                throw new UploadLimitException();
            }
            output.write(buffer, 0, read);
            received += read;
        }
        return received;
    }

    private static class UploadLimitException extends IOException {
        private static final long serialVersionUID = 1L;
    }

    private static void writeUploadFailure(HttpServletRequest request, HttpServletResponse response,
            String name, boolean tooLarge) throws IOException {
        // Preserve the upload JSON contract while distinguishing a byte-limit refusal (413) from a bad Part (400).
        if (tooLarge) request.setAttribute("permissionDenied", "fileSize");
        response.setStatus(tooLarge ? HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE : HttpServletResponse.SC_BAD_REQUEST);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(new JSONObject().put("success", false).put("file", name)
            .put("error", Prop.getInstance(request).getText(tooLarge
                ? AdminUploadValidator.ERROR_INVALID_FILE : "multiple_files_upload.upload_error")).toString());
    }

    /** Discards the unfinished admin uploads when their session expires or is invalidated. */
    public static void cleanupSessionUploads(HttpSession session) {
        for (String key : Collections.list(session.getAttributeNames())) {
            if (key.startsWith(PARTIAL_UPLOAD_PREFIX) && session.getAttribute(key) instanceof PartialUploadHolder holder) {
                cleanupPartialUpload(session, key, holder);
            }
        }
    }

    /**
     * Removes a partial upload from the session and deletes every temporary chunk already stored.
     *
     * @param session session containing the partial upload
     * @param sessionKey session attribute key for the upload
     * @param holder partial upload state, or {@code null} when no upload is in progress
     */
    private static void cleanupPartialUpload(HttpSession session, String sessionKey, PartialUploadHolder holder) {
        if (holder == null) return;

        session.removeAttribute(sessionKey);
        for (String partPath : holder.getPartPaths()) {
            File partFile = new File(partPath);
            if (partFile.exists() && partFile.delete() == false) {
                Logger.debug(AdminUploadServlet.class, "Failed to delete partial upload file: " + partPath);
            }
        }
    }

    /**
     * Moves a temporary upload to its final destination, replacing an existing file if necessary.
     * Existing S3 content is retained until the replacement is copied successfully.
     *
     * @param fileKey unique key of the temporary upload
     * @param destinationFolder virtual path of the destination folder, for example {@code /images/gallery/}
     * @param fileNameParam requested destination file name
     * @return final file name, or null when the upload key or temporary file is unavailable
     * @throws IOException when the file cannot be moved
     */
    public static String moveAndReplaceFile(String fileKey, String destinationFolder, String fileNameParam) throws IOException
    {
        String fileName = fileNameParam;
        if (Tools.isNotEmpty(fileKey) && temporary.containsKey(fileKey))
        {
            IwcmFile dirFile = new IwcmFile(Tools.getRealPath(destinationFolder));
            if (dirFile.exists()==false) dirFile.mkdirs();

            if (destinationFolder.startsWith("/images") || destinationFolder.startsWith("/files") || destinationFolder.startsWith("/shared"))
            {
                fileName = DB.internationalToEnglish(fileName);
                fileName = DocTools.removeCharsDir(fileName, true).toLowerCase();
            }

            IwcmFile file = new IwcmFile(temporary.get(fileKey).getTempPath());
            if (!file.exists()) return null;
            IwcmFile dest = new IwcmFile(dirFile.getAbsolutePath(), fileName);

            if (dest.exists() && !dest.isS3()) {
                dest.delete();
            }

            Logger.debug(AdminUploadServlet.class, "Moving file "+file.getAbsolutePath()+" to "+dest.getAbsolutePath());
            if (!FileTools.moveFile(file, dest)) throw new IOException("Could not save upload to " + dest.getVirtualPath());
            Adminlog.add(Adminlog.TYPE_FILE_UPLOAD, "File upload (xhr), path=" + dest.getVirtualPath(), -1, 1);

            return fileName;
        }
        return null;
    }

    /**
     * Deletes a temporary upload that is no longer needed.
     *
     * @param fileKey unique key of the temporary upload
     * @return {@code true} when the temporary file existed and was deleted
     */
    public static boolean deleteTempFile(String fileKey) {
        PathHolder pathHolder = temporary.remove(fileKey);
        if (pathHolder != null) {
            IwcmFile file = new IwcmFile(pathHolder.getTempPath());
            if (file.exists()) return file.delete();
        }

        return false;
    }

    /** Returns the actual stored size, or -1 when the upload no longer exists. */
    static long getTempFileSize(String fileKey) {
        String path = getTempFilePath(fileKey);
        if (path == null) return -1;
        File file = new File(path);
        return file.isFile() ? file.length() : -1;
    }

    /** Discards a rejected upload without deleting a previously published destination. */
    static void discardUnpublishedUpload(String fileKey) {
        if (fileKey == null) return;
        PathHolder path = temporary.remove(fileKey);
        if (path == null) return;
        File file = new File(path.getTempPath());
        // Keys may also point to an already published destination. Forget that mapping on refusal,
        // but delete bytes only when the server-created file is still directly in the upload temp folder.
        if (new File(Tools.getRealPath("/WEB-INF/tmp/")).equals(file.getParentFile())) {
            file.delete();
        }
    }

    /**
     * Decodes Base64 upload content and restores the requested image format when necessary.
     * Valid PNG input saved as PNG retains its original bytes without re-encoding.
     *
     * @param file temporary file containing Base64-encoded data
     * @return 0 on success, otherwise an ImageTools result code
     */
    private int decodeBase64File(IwcmFile file) {
        try {
            byte[] decoded;
            try (InputStream input = new IwcmInputStream(file)) {
                decoded = Base64.getDecoder().decode(input.readAllBytes());
            }
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(decoded));
            if (image == null) return 4;

            if ("png".equals(FileTools.getFileExtension(file.getName()))
                && new ImageInfo(new ByteArrayInputStream(decoded)).getFormat() == ImageInfo.FORMAT_PNG) {
                // Keep the validated PNG's original compression and metadata; the caller publishes the staged file.
                try (IwcmOutputStream output = new IwcmOutputStream(file)) {
                    output.write(decoded);
                }
                return 0;
            }

            if (!ImageTools.supportsTransparency(file.getName())) {
                BufferedImage opaque = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = opaque.createGraphics();
                try {
                    graphics.drawImage(image, 0, 0, Color.WHITE, null);
                } finally {
                    graphics.dispose();
                }
                image = opaque;
            }
            return ImageTools.writeImage(image, file.getName(), 90, file);
        } catch (IllegalArgumentException ex) {
            Logger.error(AdminUploadServlet.class, ex);
            return 4;
        } catch (IOException ex) {
            Logger.error(AdminUploadServlet.class, ex);
            return 2;
        } catch (Exception ex) {
            Logger.error(AdminUploadServlet.class, ex);
            return 3;
        }
    }

    /**
	 * Returns the physical path of a temporary upload for validation by downstream consumers.
	 *
	 * @param fileKey unique key of the temporary upload
	 * @return temporary file path, or {@code null} when the key is unknown
	 */
	public static String getTempFilePath(String fileKey)
	{
		if (Tools.isNotEmpty(fileKey) && temporary.containsKey(fileKey))
		{
			return temporary.get(fileKey).getTempPath();
		}
		return null;
	}

    /**
     * Returns the original name of a temporary upload.
     *
     * @param fileKey unique key of the temporary upload
     * @return original file name, or {@code null} when the key is unknown
     */
    public static String getOriginalFileName(String fileKey) {
        if (Tools.isNotEmpty(fileKey) && temporary.containsKey(fileKey))
		{
			return temporary.get(fileKey).getFileName();
		}
		return null;
    }
}
