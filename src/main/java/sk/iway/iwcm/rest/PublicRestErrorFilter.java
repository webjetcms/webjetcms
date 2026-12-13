package sk.iway.iwcm.rest;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.json.JSONObject;
import org.springframework.web.filter.GenericFilterBean;

/** Formats errors at the HTTP boundary, including failures before MVC selects a controller. */
public class PublicRestErrorFilter extends GenericFilterBean {
    private static final String WRAPPER = PublicRestErrorFilter.class.getName() + ".response";

    private boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        if (path == null || path.isEmpty()) path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/rest/") || path.equals("/rest/private") || path.startsWith("/rest/private/")
                || path.equals("/rest/admin") || path.startsWith("/rest/admin/");
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        if (request.getDispatcherType() == DispatcherType.FORWARD) {
            chain.doFilter(req, res);
            // A container may close the response as soon as the forwarded servlet returns.
            ErrorResponseWrapper original = (ErrorResponseWrapper) request.getAttribute(WRAPPER);
            if (original != null) finish(request, original);
            return;
        }
        if (shouldNotFilter(request)) {
            chain.doFilter(req, res);
            return;
        }
        ErrorResponseWrapper wrapper = new ErrorResponseWrapper(request, response);
        request.setAttribute(WRAPPER, wrapper);
        response.setHeader(PublicRestError.ID_HEADER, PublicRestError.id(request));
        try {
            chain.doFilter(request, wrapper);
        } catch (Exception ex) {
            PublicRestError.recordException(request, ex);
            if (response.isCommitted()) {
                PublicRestError.log(request, PublicRestError.forStatus(request, 500));
                throw ex;
            }
            if (response.getStatus() < 400) response.setStatus(500);
        } finally {
            request.removeAttribute(WRAPPER);
        }
        finish(request, wrapper);
    }

    private void finish(HttpServletRequest request, ErrorResponseWrapper wrapper) throws IOException {
        if (wrapper.errorWritten) return;
        wrapper.finishWriter();
        HttpServletResponse response = (HttpServletResponse) wrapper.getResponse();
        int status = response.getStatus();
        if (status < 400 && !PublicRestError.isReported(request)) return;

        JSONObject error = PublicRestError.forStatus(request, status);
        wrapper.errorWritten = true;
        PublicRestError.log(request, error);
        if (response.isCommitted()) return;
        response.resetBuffer();
        response.setHeader(PublicRestError.ID_HEADER, PublicRestError.id(request));
        response.setHeader("Content-Disposition", null);
        response.setHeader("Content-Encoding", null);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-store");
        byte[] bytes = error.toString().getBytes(StandardCharsets.UTF_8);
        response.setContentLength(bytes.length);
        if (!"HEAD".equals(request.getMethod())) response.getOutputStream().write(bytes);
    }

    /** Streams successful responses directly. Discards error pages and container-generated exception messages. */
    private static final class ErrorResponseWrapper extends HttpServletResponseWrapper {
        private final HttpServletRequest request;
        private ServletOutputStream stream;
        private PrintWriter writer;
        private boolean discarding;
        private boolean errorWritten;
        private boolean errorCommitted;

        ErrorResponseWrapper(HttpServletRequest request, HttpServletResponse response) {
            super(response);
            this.request = request;
        }

        private boolean passThrough() {
            return !discarding && getStatus() < 400 && !PublicRestError.isReported(request);
        }

        @Override public void sendError(int status) {
            resetBuffer();
            setStatus(status);
            errorCommitted = true;
        }

        @Override public void sendError(int status, String reason) {
            sendError(status);
        }

        @Override public void flushBuffer() throws IOException {
            if (passThrough()) {
                finishWriter();
                super.flushBuffer();
            } else errorCommitted = true;
        }

        @Override public boolean isCommitted() {
            return errorCommitted || super.isCommitted();
        }

        @Override public void setStatus(int status) {
            if (!errorCommitted) super.setStatus(status);
        }

        @Override public PrintWriter getWriter() throws IOException {
            if (writer == null) {
                if (stream != null) throw new IllegalStateException("Output stream already selected.");
                writer = new PrintWriter(new OutputStreamWriter(guardedStream(), getCharacterEncoding()));
            }
            return writer;
        }

        @Override public void resetBuffer() {
            if (errorCommitted) throw new IllegalStateException("Response already committed.");
            super.resetBuffer();
            discarding = true;
            try {
                finishWriter();
            } finally {
                discarding = false;
            }
        }

        @Override public void reset() {
            if (errorCommitted) throw new IllegalStateException("Response already committed.");
            super.reset();
            writer = null;
            stream = null;
            setHeader(PublicRestError.ID_HEADER, PublicRestError.id(request));
        }

        void finishWriter() {
            if (writer != null) writer.flush();
        }

        @Override public ServletOutputStream getOutputStream() throws IOException {
            if (writer != null) throw new IllegalStateException("Writer already selected.");
            return guardedStream();
        }

        private ServletOutputStream guardedStream() throws IOException {
            if (stream == null) {
                ServletOutputStream out = super.getOutputStream();
                stream = new ServletOutputStream() {
                    @Override public void write(int b) throws IOException {
                        if (passThrough()) out.write(b);
                    }
                    @Override public void write(byte[] b, int offset, int length) throws IOException {
                        if (passThrough()) out.write(b, offset, length);
                    }
                    @Override public void flush() throws IOException {
                        if (passThrough()) out.flush();
                        else if (!discarding) errorCommitted = true;
                    }
                    @Override public void close() throws IOException {
                        if (passThrough()) out.close();
                        else errorCommitted = true;
                    }
                    @Override public boolean isReady() { return out.isReady(); }
                    @Override public void setWriteListener(WriteListener listener) { out.setWriteListener(listener); }
                };
            }
            return stream;
        }
    }
}
