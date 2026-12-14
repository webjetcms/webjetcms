package sk.iway.iwcm.rest;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import sk.iway.iwcm.Logger;

/** Public error fields and the server-side diagnostic for a single REST request. */
public final class PublicRestError {
    private static final String KEY = PublicRestError.class.getName();
    private static final String FAILURE = KEY + ".exception";
    private static final String ID = KEY + ".id";
    public static final String ID_HEADER = "X-Correlation-ID";

    private PublicRestError() {}

    public static boolean isPublicRequest(HttpServletRequest request) {
        return request.getAttribute(ID) != null;
    }

    static String id(HttpServletRequest request) {
        String id = (String) request.getAttribute(ID);
        if (id == null) {
            id = UUID.randomUUID().toString();
            request.setAttribute(ID, id);
        }
        return id;
    }

    /** Retains the cause until the framework has selected the response status. */
    public static void recordException(HttpServletRequest request, Throwable failure) {
        request.setAttribute(FAILURE, failure);
    }

    /** Adds the common fields to a service's safe error payload, preserving its client-specific fields. */
    public static JSONObject describe(HttpServletRequest request, JSONObject body, int status, String code, String message) {
        HttpStatus http = HttpStatus.resolve(status);
        body.put("status", status);
        if (!body.has("error")) body.put("error", status >= 400 && http != null ? http.getReasonPhrase() : message);
        body.put("code", code);
        body.put("message", message);
        body.put("correlationId", id(request));
        request.setAttribute(KEY, body);
        return body;
    }

    public static JSONObject forStatus(HttpServletRequest request, int status) {
        JSONObject body = (JSONObject) request.getAttribute(KEY);
        if (body != null && body.optInt("status") == status) return body;
        HttpStatus http = HttpStatus.resolve(status);
        String code = http == null ? "HTTP_" + status : http.name();
        String message = http == null ? "Request failed." : http.getReasonPhrase() + ".";
        if (status == 500) message = "Internal server error.";
        return describe(request, new JSONObject(), status, code, message);
    }

    static boolean isReported(HttpServletRequest request) {
        return request.getAttribute(KEY) != null;
    }

    static void log(HttpServletRequest request, JSONObject body) {
        String message = "Public REST error correlationId=" + id(request)
                + " status=" + body.getInt("status") + " code=" + body.getString("code");
        Object mapping = request.getAttribute(org.springframework.web.servlet.HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (mapping != null) message += " endpoint=" + request.getMethod() + " " + mapping;
        Throwable cause = (Throwable) request.getAttribute(FAILURE);
        if (cause != null) Logger.error(PublicRestError.class, message, cause);
        else Logger.warn(PublicRestError.class, message);
    }
}
