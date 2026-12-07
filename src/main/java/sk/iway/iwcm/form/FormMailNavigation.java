package sk.iway.iwcm.form;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.RedirectUrlTools;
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
     * @param type saved forwardType; applies only to a successful return to a configured local path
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
        String target = navigationTarget(request, configuredTarget, true);
        boolean hasConfiguredTarget = target != null;
        if (target == null) {
            target = navigationTarget(request, defaultTarget, false);
            if (target == null) target = contextPath(request) + "/";
        }
        target = withoutStatus(target);

        String type = settings.forwardType();
        boolean local = target.startsWith("/");
        if (failure != null || !hasConfiguredTarget || !local) type = null;
        String status = failure == null ? "formsend=" + (doubleOptIn ? "trueDoubleOptIn" : "true") : "formfail=" + failure;
        String redirect = RedirectUrlTools.appendQuery(target, status);
        if (local && returnParams != null && !returnParams.isBlank()) redirect = RedirectUrlTools.appendQuery(redirect, returnParams);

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

    /** Identifies the two outcome parameters reserved for the result of processing the submission. */
    private static boolean isStatus(String name) {
        return "formsend".equals(name) || "formfail".equals(name);
    }

    /**
     * Removes existing outcome parameters before the actual result is appended. Decodes parameter
     * names for comparison so an encoded spelling of {@code formsend} or {@code formfail} cannot
     * survive as a competing status. Keeps the remaining query values and fragment unchanged.
     *
     * @param target URL already accepted by {@link #navigationTarget}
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

    /** Returns the application's context prefix, using an empty prefix for a root context or null. */
    private static String contextPath(HttpServletRequest request) {
        return request.getContextPath() == null ? "" : request.getContextPath();
    }

    private static String navigationTarget(HttpServletRequest request, String value, boolean allowExternal) {
        if (value == null) return null;
        String target = RedirectUrlTools.getTarget(value.replace("&amp;", "&"), "", allowExternal);
        String context = contextPath(request);
        if (target == null || context.isEmpty() || !target.startsWith("/")) return target;
        // Classic FormMail settings can already contain the application's context prefix.
        String path = URI.create(target).getRawPath();
        return path.equals(context) || path.startsWith(context + "/") ? target : context + target;
    }
}
