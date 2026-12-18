package sk.iway.iwcm.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.minio.GetObjectResponse;
import okhttp3.Headers;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.io.IwcmInputStream;

/**
 * Serves CMS files with HTTP cache validation, HEAD responses and single or multipart byte ranges.
 * Each range uses an independent stream, with S3 offsets applied on the server.
 * https://stackoverflow.com/questions/28427339/how-to-implement-http-byte-range-requests-in-spring-mvc
 */
public class MultipartFileSender {

   private static final int DEFAULT_BUFFER_SIZE = 20480; // ..bytes = 20KB.
   private static final String MULTIPART_BOUNDARY = "MULTIPART_BYTERANGES";

   IwcmFile file;
   HttpServletRequest request;
   HttpServletResponse response;

   public MultipartFileSender() {
   }

   public static MultipartFileSender fromFile(IwcmFile file) {
      return new MultipartFileSender().setFile(file);
   }

   //** internal setter **//
   private MultipartFileSender setFile(IwcmFile file) {
      this.file = file;
      return this;
   }

   public MultipartFileSender with(HttpServletRequest httpRequest) {
      request = httpRequest;
      return this;
   }

   public MultipartFileSender with(HttpServletResponse httpResponse) {
      response = httpResponse;
      return this;
   }

   /**
    * Validates request conditions and serves the configured file or an appropriate HTTP status.
    * HEAD responses contain headers only; missing request or response objects cause no action.
    * The servlet container owns the response stream, allowing callers to reset an uncommitted response on failure.
    *
    * @throws Exception if file metadata, request-header processing or response streaming fails
    */
   public void serveResource() throws Exception {
      if (response == null || request == null) {
         return;
      }

      if (sk.iway.iwcm.components.ai.chat.AiChatPaths.isPrivate(new java.io.File(file.getPath()))) {
         response.setHeader("Cache-Control", "no-store");
         response.setStatus(HttpServletResponse.SC_NOT_FOUND);
         return;
      }

      if (!file.isFile()) {
         Logger.error(MultipartFileSender.class, "File doesn't exist at URI : "+file.getAbsolutePath());
         response.sendError(HttpServletResponse.SC_NOT_FOUND);
         return;
      }

      String range = "HEAD".equals(request.getMethod()) ? null : request.getHeader("Range");
      if (file.isS3()) {
         if (range == null && !"HEAD".equals(request.getMethod())) {
            serveFullS3Object();
         } else {
            serveS3Resource(file.statS3Object(), range, null);
         }
         return;
      }
      serveResource(file.length(), file.lastModified(), file.getETag(), range, null);
   }

   private void serveFullS3Object() throws Exception {
      try (GetObjectResponse object = file.openS3Object(0, null, null)) {
         serveS3Resource(object.headers(), null, object);
      }
   }

   private void serveS3Resource(Headers headers, String range, InputStream body) throws Exception {
      String etag = headers.get("ETag");
      if (Tools.isEmpty(etag)) throw new IOException("Missing S3 ETag");
      serveResource(Long.parseLong(headers.get("Content-Length")), headers.getInstant("Last-Modified").toEpochMilli(),
            etag, range, body);
   }

   private void serveResource(long length, long lastModified, String etag, String range, InputStream body) throws Exception {
      String fileName = file.getName();

      if (Tools.isEmpty(fileName)) {
         response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
         return;
      }

      String contentType = Constants.getServletContext().getMimeType(file.getName());
      if (Tools.isEmpty(contentType)) contentType = "application/octet-stream";

      // Validate request headers for caching ---------------------------------------------------

      // If-None-Match header should contain "*" or ETag. If so, then return 304.
      String ifNoneMatch = request.getHeader("If-None-Match");
      if (ifNoneMatch != null && HttpUtils.matches(ifNoneMatch, etag)) {
         response.setHeader("ETag", etag); // Required in 304.
         response.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
         return;
      }

      // If-Modified-Since header should be greater than LastModified. If so, then return 304.
      // This header is ignored if any If-None-Match header is specified.
      long ifModifiedSince = request.getDateHeader("If-Modified-Since");
      if (ifNoneMatch == null && ifModifiedSince != -1 && ifModifiedSince + 1000 > lastModified) {
         response.setHeader("ETag", etag); // Required in 304.
         response.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
         return;
      }

      // Validate request headers for resume ----------------------------------------------------

      // If-Match header should contain "*" or ETag. If not, then return 412.
      String ifMatch = request.getHeader("If-Match");
      if (ifMatch != null && !HttpUtils.matches(ifMatch, etag)) {
         response.sendError(HttpServletResponse.SC_PRECONDITION_FAILED);
         return;
      }

      // If-Unmodified-Since header should be greater than LastModified. If not, then return 412.
      long ifUnmodifiedSince = request.getDateHeader("If-Unmodified-Since");
      if (ifUnmodifiedSince != -1 && ifUnmodifiedSince + 1000 <= lastModified) {
         response.sendError(HttpServletResponse.SC_PRECONDITION_FAILED);
         return;
      }

      // Validate and process range -------------------------------------------------------------

      // Prepare some variables. The full Range represents the complete file.
      Range full = new Range(0, length - 1, length);
      List<Range> ranges = new ArrayList<>();

      // Validate and process Range and If-Range headers.
      if (range != null) {

         // Range header should match format "bytes=n-n,n-n,n-n...". If not, then return 416.
         if (!range.matches("^bytes=\\d*-\\d*(,\\d*-\\d*)*$")) {
            response.setHeader("Content-Range", "bytes */" + length); // Required in 416.
            response.sendError(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
            return;
         }

         String ifRange = request.getHeader("If-Range");
         if (ifRange != null && !ifRange.equals(etag)) {
            try {
               long ifRangeTime = request.getDateHeader("If-Range"); // Throws IAE if invalid.
               if (ifRangeTime < lastModified / 1000 * 1000) {
                  ranges.add(full);
               }
            } catch (IllegalArgumentException ignore) {
               ranges.add(full);
            }
         }

         // If-Range selected a full response. Use both the headers and body of the full S3 GET.
         if (!ranges.isEmpty() && file.isS3()) {
            serveFullS3Object();
            return;
         }

         // If any valid If-Range header, then process each part of byte range.
         if (ranges.isEmpty()) {
            for (String part : range.substring(6).split(",")) {
               // Assuming a file with length of 100, the following examples returns bytes at:
               // 50-80 (50 to 80), 40- (40 to length=100), -20 (length-20=80 to length=100).
               long start = Range.sublong(part, 0, part.indexOf("-"));
               long end = Range.sublong(part, part.indexOf("-") + 1, part.length());

               if (start == -1) {
                  start = Math.max(0, length - end);
                  end = length - 1;
               } else if (end == -1 || end > length - 1) {
                  end = length - 1;
               }

               // Check if Range is syntactically valid. If not, then return 416.
               if (start < 0 || start > end || start >= length) {
                  response.setHeader("Content-Range", "bytes */" + length); // Required in 416.
                  response.sendError(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
                  return;
               }

               // Add range.
               ranges.add(new Range(start, end, length));
            }
         }
      }

      // Prepare and initialize response --------------------------------------------------------

      // Get content type by file name and set content disposition.
      String disposition = "inline";

      // If content type is unknown, then set the default value.
      // For all content types, see: http://www.w3schools.com/media/media_mimeref.asp
      // To add new content types, add new mime-mapping entry in web.xml.
      if (contentType == null) {
         contentType = "application/octet-stream";
      } else if (!contentType.startsWith("image")) {
         // Else, expect for images, determine content disposition. If content type is supported by
         // the browser, then set to inline, else attachment which will pop a 'save as' dialogue.
         String accept = request.getHeader("Accept");
         disposition = accept != null && HttpUtils.accepts(accept, contentType) ? "inline" : "attachment";
      }
      //Logger.debug(MultipartFileSender.class, "Content-Type : " + contentType);
      // Initialize response.
      //response.reset();
      //response.setBufferSize(DEFAULT_BUFFER_SIZE);

      if(PathFilter.isForceDownload(fileName)) {
         disposition = "attachment";
      }

      response.setHeader("Content-Type", contentType);
      response.setHeader("Content-Disposition", org.springframework.http.ContentDisposition.builder(disposition)
            .filename(fileName, java.nio.charset.StandardCharsets.UTF_8).build().toString());
      //Logger.debug(MultipartFileSender.class, "Content-Disposition : "+disposition);
      response.setHeader("Accept-Ranges", "bytes");
      response.setHeader("ETag", etag);
      response.setDateHeader("Last-Modified", lastModified);

      if ("HEAD".equals(request.getMethod())) {
         response.setContentLengthLong(length);
         return;
      }

      // Send requested file (part(s)) to client ------------------------------------------------

      // Prepare streams.
      OutputStream output = response.getOutputStream();

      if (ranges.isEmpty() || ranges.get(0) == full) {
         // Return full file.
         //Logger.debug(MultipartFileSender.class,"Return full file");
         response.setContentType(contentType);
         response.setContentLengthLong(full.length);
         if (body != null) {
            if (body.transferTo(output) != full.length) throw new java.io.EOFException("Incomplete resource response");
         } else {
            copyRange(output, full.start, full.length, etag);
         }

      } else if (ranges.size() == 1) {

         // Return single part of file.
         Range r = ranges.get(0);
         //Logger.debug(MultipartFileSender.class, "Return 1 part of file : from ("+r.start+") to ("+r.end+")");
         response.setContentType(contentType);
         response.setHeader("Content-Range", "bytes " + r.start + "-" + r.end + "/" + r.total);
         response.setContentLengthLong(r.length);
         response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT); // 206.
         // Copy single part range.
         copyRange(output, r.start, r.length, etag);

      } else {

         // Return multiple parts of file.
         response.setContentType("multipart/byteranges; boundary=" + MULTIPART_BOUNDARY);
         response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT); // 206.

         // Cast back to ServletOutputStream to get the easy println methods.
         @SuppressWarnings("resource")
         ServletOutputStream sos = (ServletOutputStream) output;

         // Copy multi part range.
         for (Range r : ranges) {
            //Logger.debug(MultipartFileSender.class, "Return multi part of file : from ("+r.start+") to ("+r.end+")");
            // Add multipart boundary and header fields for every range.
            sos.println();
            sos.println("--" + MULTIPART_BOUNDARY);
            sos.println("Content-Type: " + contentType);
            sos.println("Content-Range: bytes " + r.start + "-" + r.end + "/" + r.total);
            sos.println();
            // Copy single part range of multi part range.
            copyRange(output, r.start, r.length, etag);
         }

         // End with multipart boundary.
         sos.println();
         sos.println("--" + MULTIPART_BOUNDARY + "--");
      }

   }

   /**
    * Copies exactly the requested range through a fresh stream, with S3 seeking performed on the server.
    *
    * @param output response stream, left open for subsequent ranges
    * @param start zero-based byte offset
    * @param length number of bytes to copy; zero requires no source stream
    * @param etag selected representation for conditional S3 reads
    * @throws IOException if opening, reading, writing or closing the input fails, including premature EOF
    */
   private void copyRange(OutputStream output, long start, long length, String etag) throws IOException {
      if (length == 0) return;
      try (InputStream input = file.isS3() ? file.openS3Object(start, length, etag) : new IwcmInputStream(file, start, length)) {
         byte[] buffer = new byte[DEFAULT_BUFFER_SIZE];
         long remaining = length;
         while (remaining > 0) {
            int read = input.read(buffer, 0, (int) Math.min(buffer.length, remaining));
            if (read < 0) throw new java.io.EOFException("Incomplete resource response");
            output.write(buffer, 0, read);
            remaining -= read;
         }
      }
   }

   private static class Range {
      long start;
      long end;
      long length;
      long total;

      /**
       * Construct a byte range.
       * @param start Start of the byte range.
       * @param end End of the byte range.
       * @param total Total length of the byte source.
       */
      public Range(long start, long end, long total) {
         this.start = start;
         this.end = end;
         this.length = end - start + 1;
         this.total = total;
      }

      public static long sublong(String value, int beginIndex, int endIndex) {
         String substring = value.substring(beginIndex, endIndex);
         return (substring.length() > 0) ? Long.parseLong(substring) : -1;
      }

   }

   private static class HttpUtils {

      /**
       * Returns true if the given accept header accepts the given value.
       * @param acceptHeader The accept header.
       * @param toAccept The value to be accepted.
       * @return True if the given accept header accepts the given value.
       */
      public static boolean accepts(String acceptHeader, String toAccept) {
         String[] acceptValues = acceptHeader.split("\\s*(,|;)\\s*");
         Arrays.sort(acceptValues);

         return Arrays.binarySearch(acceptValues, toAccept) > -1
         || Arrays.binarySearch(acceptValues, toAccept.replaceAll("/.*$", "/*")) > -1
         || Arrays.binarySearch(acceptValues, "*/*") > -1;
      }

      /**
       * Returns true if the given match header matches the given value.
       * @param matchHeader The match header.
       * @param toMatch The value to be matched.
       * @return True if the given match header matches the given value.
       */
      public static boolean matches(String matchHeader, String toMatch) {
         String[] matchValues = matchHeader.split("\\s*,\\s*");
         Arrays.sort(matchValues);
         return Arrays.binarySearch(matchValues, toMatch) > -1
         || Arrays.binarySearch(matchValues, "*") > -1;
      }
   }
}
