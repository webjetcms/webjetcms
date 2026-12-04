package sk.iway.iwcm.form;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.form_settings.rest.FormSettingsService;

/**
 * Builds classic FormMail return URLs from the form's saved settings for both servlet and AJAX
 * responses. Submitted forward, forwardFail and forwardType parameters are ignored, including
 * when the saved settings are missing or blank. A missing or invalid target uses the original
 * local page or the application root.
 *
 * <p>The flow is: fillRequestWithDatabaseOptions calls {@link #setSavedNavigationSettings};
 * saveForm calls {@link #loadSavedNavigationSettingsIfMissing} for direct callers, then
 * {@link #buildReturnUrl} after processing. The servlet uses the returned URL; AJAX reads
 * {@link #getResult} for its message and optional navigation. No response or dispatch is executed here.</p>
 *
 * <p>Saved settings are copied before the request interceptor runs. The processing result is kept
 * separate from URL text, so query parameters cannot determine success or failure. Legacy addParams
 * remains available only for successful local returns selected in the saved settings.</p>
 */
public final class FormMailNavigation {
    private static final String SAVED_SETTINGS = FormMailNavigation.class.getName() + ".savedSettings";
    private static final String RESULT = FormMailNavigation.class.getName() + ".result";

    /** Prevents instances; all state belongs to the current request. */
    private FormMailNavigation() { }

    /**
     * Immutable copy of the navigation fields loaded from FormSettingsService.
     *
     * @param successTarget saved forward, possibly null or blank
     * @param failureTarget saved forwardFail, possibly null or blank
     * @param forwardType saved redirect/forward/addParams mode; blank means ordinary redirect
     */
    private record SavedNavigationSettings(String successTarget, String failureTarget, String forwardType) { }

    /**
     * Attaches a copy of saved navigation values to the request before parameters are merged or
     * interceptors run. This does not write settings to the database.
     *
     * @param request submission request
     * @param options server-loaded map from FormSettingsService.load, empty when settings are missing
     */
    static void setSavedNavigationSettings(HttpServletRequest request, Map<String, String> options) {
        request.setAttribute(SAVED_SETTINGS, new SavedNavigationSettings(options.get("forward"), options.get("forwardFail"), options.get("forwardType")));
    }

    /**
     * Loads saved navigation values for direct saveForm callers that did not pass through
     * fillRequestWithDatabaseOptions. Reuses an existing request snapshot.
     *
     * @param request submission request, whose savedb selects the form in the current domain
     */
    static void loadSavedNavigationSettingsIfMissing(HttpServletRequest request) {
        if (request.getAttribute(SAVED_SETTINGS) == null) {
            setSavedNavigationSettings(request, FormSettingsService.load(DB.internationalToEnglish(request.getParameter("savedb"))));
        }
    }

    /**
     * Outcome and configured destination used by the response paths, separate from the composed URL.
     *
     * @param target validated configured target without old status parameters, or null for a fallback;
     *               AJAX navigates only when this value is present and processing succeeded
     * @param failure actual processing failure code, or null for success; never parsed from URL text
     * @param doubleOptIn whether success uses the double-opt-in status/message
     * @param type saved forwardType; null disables forward/addParams after failure, for an external
     *             destination or when no valid configured target exists
     */
    public record Result(String target, String failure, boolean doubleOptIn, String type) { }

    /**
     * Returns the decision made at the end of saveForm without reading submitted navigation fields.
     *
     * @param request the processing request or a wrapper sharing its attributes
     * @return completed result, or null before buildReturnUrl has run
     */
    public static Result getResult(HttpServletRequest request) {
        return (Result) request.getAttribute(RESULT);
    }

    /**
     * Validates the saved success/failure target and builds the servlet return URL with its actual
     * status. Stores the configured target separately for AJAX, which does not navigate to fallbacks
     * and retains its existing behavior without servlet status/addParams in the navigation URL.
     *
     * @param request processed request with saved navigation settings already loaded
     * @param defaultTarget original-page fallback; accepted only as a local URL
     * @param failure actual failure code, or null for success
     * @param doubleOptIn whether success uses formsend=trueDoubleOptIn
     * @param returnParams nullable query text from the server interceptor, without a leading separator
     * @return servlet URL with the status and permitted legacy parameters
     */
    static String buildReturnUrl(HttpServletRequest request, String defaultTarget,
                                 String failure, boolean doubleOptIn, String returnParams) {

        SavedNavigationSettings settings = (SavedNavigationSettings) request.getAttribute(SAVED_SETTINGS);
        String configuredTarget = failure == null ? settings.successTarget() : settings.failureTarget();
        String target = authorize(request, configuredTarget, true);
        boolean hasConfiguredTarget = target != null;
        if (target == null) {
            target = authorize(request, defaultTarget, false);
            if (target == null) target = contextPath(request) + "/";
        }
        target = withoutStatus(target);

        String type = settings.forwardType();
        if (failure != null || !target.startsWith("/") || !hasConfiguredTarget) type = null;
        String status = failure == null ? "formsend=" + (doubleOptIn ? "trueDoubleOptIn" : "true") : "formfail=" + failure;
        String redirect = appendQuery(target, status);
        if (hasText(returnParams)) redirect = appendQuery(redirect, returnParams);

        // Local addParams is an existing supported mode. No field/token policy permits bulk export
        // to external destinations, so the type above is disabled for those targets.
        if ("addParams".equals(type)) {
            int hash = redirect.indexOf('#');
            String fragment = hash < 0 ? "" : redirect.substring(hash);
            if (hash >= 0) redirect = redirect.substring(0, hash);
            Enumeration<String> names = request.getParameterNames();
            while (names.hasMoreElements()) {
                String name = names.nextElement();
                if ("docid".equals(name) || "doShowdocAction".equals(name) || isStatus(name)) continue;
                String[] values = request.getParameterValues(name);
                if (values == null) continue;
                for (String value : values) redirect = Tools.addParameterToUrlNoAmp(redirect, name, value);
            }
            redirect += fragment;
        }
        request.setAttribute(RESULT, new Result(hasConfiguredTarget ? target : null, failure, doubleOptIn, type));
        return redirect;
    }

    /**
     * Appends assembled query text before the fragment, without encoding it again.
     *
     * @param target validated URL, possibly containing a query and fragment
     * @param query status or server-interceptor query text without a leading separator
     * @return URL with the additional query text and original fragment
     */
    private static String appendQuery(String target, String query) {
        int hash = target.indexOf('#');
        String fragment = hash < 0 ? "" : target.substring(hash);
        String url = hash < 0 ? target : target.substring(0, hash);
        return url + (url.contains("?") ? "&" : "?") + query + fragment;
    }

    /** Identifies the two outcome parameters reserved for the result of processing the submission. */
    private static boolean isStatus(String name) {
        return "formsend".equals(name) || "formfail".equals(name);
    }

    /**
     * Removes existing outcome parameters before the actual result is appended. Decodes parameter
     * names for comparison so an encoded spelling of {@code formsend} or {@code formfail} cannot
     * survive as a competing status. Keeps the remaining query values and fragment unchanged.
     *
     * @param target URL already accepted by {@link #authorize}
     * @return target without existing formsend/formfail query parameters
     */
    private static String withoutStatus(String target) {
        URI uri = URI.create(target);
        if (uri.getRawQuery() == null) return target;
        String query = Arrays.stream(uri.getRawQuery().split("&"))
                .filter(part -> !isStatus(URLDecoder.decode(part.split("=", 2)[0], StandardCharsets.UTF_8)))
                .collect(Collectors.joining("&"));
        int hash = target.indexOf('#');
        return target.substring(0, target.indexOf('?')) + (query.isEmpty() ? "" : "?" + query)
                + (hash < 0 ? "" : target.substring(hash));
    }

    /** Treats null, empty and whitespace-only settings as absent when validating targets or optional query text. */
    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** Returns the application's context prefix, using an empty prefix for a root context or null. */
    private static String contextPath(HttpServletRequest request) {
        return request.getContextPath() == null ? "" : request.getContextPath();
    }

    /**
     * Validates a candidate's destination and returns its usable URL representation. The fallback
     * may select only a local path; {@code allowExternal} additionally permits an absolute
     * HTTP(S) URL with a host and no user information. Host/Referer headers do not grant that permission.
     *
     * <p>For local targets, rejects ambiguous separators, control characters and encoded path forms
     * before normalizing ordinary dot segments. Relative paths are rooted at the application, and
     * its context prefix is added once. Query text and the fragment remain attached to that path.
     * This checks the navigation URL only; page lookup and execution of the configured dispatch remain
     * in {@code FormMailAction.execute}. It opens no connection and performs no DNS lookup.</p>
     *
     * @param request supplies only the application's context path
     * @param value candidate target, possibly null, blank or invalid
     * @param allowExternal true for a configured target; false for the original-page fallback
     * @return accepted URL, or null so the caller can choose a local fallback
     */
    private static String authorize(HttpServletRequest request, String value, boolean allowExternal) {
        if (!hasText(value)) return null;
        value = value.replace("&amp;", "&");
        if (value.indexOf('\\') >= 0 || value.chars().anyMatch(c -> Character.isISOControl(c) || Character.isWhitespace(c))) return null;
        try {
            URI uri = new URI(value);
            if (uri.isAbsolute()) {
                if (!allowExternal || !("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                        || uri.getHost() == null || uri.getRawUserInfo() != null) return null;
                return uri.toASCIIString();
            }
            if (uri.getRawAuthority() != null || value.startsWith("//")) return null;

            String path = uri.getPath();
            if (!hasText(path) || path.startsWith("//") || path.indexOf('\\') >= 0
                    || path.chars().anyMatch(Character::isISOControl)) return null;
            // Reject encoded path separators/dot segments and recursive encodings; normalization
            // of ordinary relative paths happens before adding the application's context path.
            if (!uri.getRawPath().equals(path) && (path.contains("%") || path.contains("//")
                    || path.contains("/../") || path.endsWith("/..") || path.startsWith("../")
                    || uri.getRawPath().matches("(?i).*(%2f|%5c).*"))) return null;

            String context = contextPath(request);
            String rawPath = uri.normalize().getRawPath();

            if (!rawPath.startsWith("/")) rawPath = new URI("/" + rawPath).normalize().getRawPath();
            if (rawPath.startsWith("/../") || rawPath.equals("/..") || rawPath.startsWith("//")) return null;
            if (!context.isEmpty() && !rawPath.equals(context) && !rawPath.startsWith(context + "/")) rawPath = context + rawPath;
            return rawPath + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery())
                    + (uri.getRawFragment() == null ? "" : "#" + uri.getRawFragment());
        } catch (URISyntaxException ex) {
            return null;
        }
    }
}
