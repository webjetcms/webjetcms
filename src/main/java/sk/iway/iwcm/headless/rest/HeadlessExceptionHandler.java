package sk.iway.iwcm.headless.rest;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.rest.PublicRestError;

/** Preserves the headless HTTP status conventions and keeps exception diagnostics on the server. */
@RestControllerAdvice("sk.iway.iwcm.headless.rest")
public class HeadlessExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<String> handleResponseStatus(ResponseStatusException ex, HttpServletRequest request) {
        PublicRestError.recordException(request, ex);
        return ResponseEntity.status(ex.getStatusCode()).headers(ex.getHeaders()).contentType(MediaType.APPLICATION_JSON)
                .body(PublicRestError.forStatus(request, ex.getStatusCode().value()).toString());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleGenericException(Exception ex, HttpServletRequest request) {
        return error(request, ex, 500, "INTERNAL_SERVER_ERROR", "Internal server error.");
    }

    @ExceptionHandler(JsonProcessingException.class)
    public ResponseEntity<String> handleJsonProcessingException(JsonProcessingException ex, HttpServletRequest request) {
        return error(request, ex, 400, "INVALID_JSON", "Invalid JSON payload.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        PublicRestError.recordException(request, ex);
        JSONObject field = new JSONObject().put("field", "request").put("message", "Invalid request parameters.");
        JSONObject body = new JSONObject().put("fieldErrors", new JSONArray().put(field));
        PublicRestError.describe(request, body, 400, "VALIDATION_FAILED", "Validation failed.");
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(body.toString());
    }

    private ResponseEntity<String> error(HttpServletRequest request, Exception ex, int status, String code, String message) {
        PublicRestError.recordException(request, ex);
        JSONObject body = PublicRestError.describe(request, new JSONObject(), status, code, message);
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body.toString());
    }
}
