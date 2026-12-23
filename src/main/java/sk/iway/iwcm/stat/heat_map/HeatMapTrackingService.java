package sk.iway.iwcm.stat.heat_map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.lang3.Strings;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.doc.TemplatesGroupBean;
import sk.iway.iwcm.doc.TemplatesGroupDB;
import sk.iway.iwcm.stat.BrowserDetector;
import sk.iway.iwcm.stat.StatisticsMode;
import sk.iway.iwcm.tags.support.ResponseUtils;

/** Captures immutable click cookies on ordinary requests and supplies a cache-safe tracker bootstrap. */
public final class HeatMapTrackingService {
    public static final String PREVIEW_ATTRIBUTE = "heatMapPreview";
    public static final String TEMPLATE_SELECTOR_ATTRIBUTE = "heatMapTemplateContainerSelector";
    public static final String COOKIE_PREFIX = "wj_hm_";
    public static final int MAX_PENDING_EVENTS = 16;
    public static final int MAX_COOKIE_BYTES = 2048;
    public static final long MAX_AGE_SECONDS = 86400;
    private static final String RECEIVED_ATTRIBUTE = HeatMapTrackingService.class.getName() + ".received";

    private HeatMapTrackingService() { }

    public static boolean isPreview(HttpServletRequest request) {
        return Boolean.TRUE.equals(request.getAttribute(PREVIEW_ATTRIBUTE));
    }

    public static boolean isEnabledForRequest(HttpServletRequest request) {
        if (isPreview(request) || Boolean.TRUE.equals(request.getAttribute("isPreview"))
                || request.getAttribute("remapDocOriginal") != null
                || request.getAttribute("is404") != null || request.getParameter("historyid") != null
                || request.getParameter("isPdfVersion") != null || request.getHeader("dmail") != null
                || "true".equals(request.getParameter("inlineEditorAdmin"))
                || request.getParameter("notemp") != null) return false;
        int docId = Tools.getIntValue(String.valueOf(request.getAttribute("doc_id")), -1);
        return docId > 0 && StatisticsMode.forDocument(docId) == StatisticsMode.HEATMAP
                && !BrowserDetector.getInstance(request).isAmp();
    }

    /** Returns stable page/configuration metadata; consent is evaluated in the browser and on receipt. */
    public static String bootstrap(HttpServletRequest request) {
        if (!isEnabledForRequest(request)) return "";
        int docId = Tools.getIntValue(String.valueOf(request.getAttribute("doc_id")), -1);
        String selector = containerSelector(request);
        return "<script id=\"wj-heatmap-tracker\" type=\"module\" src=\"/components/stat/heat-map-tracker.js\" data-doc-id=\"" + docId
                + "\" data-cookie-name=\"" + escapeAttribute(Constants.getString("gdprCookieName"))
                + "\" data-container-selector=\"" + escapeAttribute(selector)
                + "\" data-allow-all=\"" + Constants.getBoolean("gdprAllowAllCookies")
                + "\" data-before-consent=\"" + Constants.getBoolean("gdprInsertAllScriptsBeforeAccept")
                + "\" data-decline-name=\"" + escapeAttribute(Constants.getString("disableCookiesCookieName"))
                + "\" data-decline-value=\"" + escapeAttribute(Constants.getString("disableCookiesCookieValue")) + "\"></script>";
    }

    /** Stores the selector from the rendered template or its template group. */
    public static void setTemplateContainerSelector(HttpServletRequest request, TemplateDetails template) {
        String selector = template.getHeatMapContainerSelector();
        Long templateGroupId = template.getTemplatesGroupId();
        if (Tools.isEmpty(selector) && templateGroupId != null && templateGroupId > 0) {
            TemplatesGroupBean templateGroup = TemplatesGroupDB.getInstance().getByIdCached(templateGroupId);
            if (templateGroup != null) selector = templateGroup.getHeatMapContainerSelector();
        }
        request.setAttribute(TEMPLATE_SELECTOR_ATTRIBUTE, selector);
    }

    /** Returns the selector set by the rendered template or its group, including in a historical preview. */
    public static String templateContainerSelector(HttpServletRequest request) {
        return request.getAttribute(TEMPLATE_SELECTOR_ATTRIBUTE) instanceof String selector && Tools.isNotEmpty(selector)
                ? selector : "";
    }

    /** Resolves the tracker selector against the current site's configuration. */
    static String containerSelector(HttpServletRequest request) {
        String selector = templateContainerSelector(request);
        if (!selector.isEmpty()) return selector;
        return Constants.getString("statHeatMapMainContainerSelector");
    }

    public static String insertBeforeBodyEnd(String html, String script) {
        if (html == null || script.isEmpty() || html.contains("id=\"wj-heatmap-tracker\"")
                || html.contains("id='wj-heatmap-tracker'")) return html;
        // Search the original HTML because lowercasing can expand characters like İ and shift the insertion index.
        int index = Strings.CI.lastIndexOf(html, "</body>");
        return index < 0 ? html : html.substring(0, index) + script + html.substring(index);
    }

    /** Strictly parses bounded, versioned event data before any lookup or database work. */
    public static HeatMapEvent parseCookie(String name, String value, long nowSeconds) {
        if (name == null || !name.startsWith(COOKIE_PREFIX) || value == null || value.length() > 128) return null;
        String eventId = name.substring(COOKIE_PREFIX.length());
        String[] values = value.split("\\.", -1);
        boolean containerVersion = values.length == 7 && "v2".equals(values[0]);
        if (!containerVersion && (values.length != 6 || !"v1".equals(values[0]))) return null;
        try {
            for (int i = 1; i < values.length; i++) {
                if (!values[i].matches("[0-9]{1,10}")) return null;
            }
            int docId = Integer.parseInt(values[1]);
            int width = Integer.parseInt(values[2]);
            long time = Long.parseLong(values[3]);
            int x = Integer.parseInt(values[4]);
            int y = Integer.parseInt(values[5]);
            if (time < nowSeconds - MAX_AGE_SECONDS || time > nowSeconds + 300) return null;
            int containerWidth = containerVersion ? Integer.parseInt(values[6]) : 0;
            return new HeatMapEvent(eventId, docId, width, time, x, y, containerWidth);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Consumes cookies independently of the destination page, including existing asynchronous statistics calls. */
    public static void receiveCookies(HttpServletRequest request, HttpServletResponse response) {
        if (request.getAttribute(RECEIVED_ATTRIBUTE) != null || request.getCookies() == null || isPreview(request)) return;
        String path = request.getRequestURI();
        if (path.startsWith("/admin/") || path.matches("/apps/[^/]+/admin(?:/.*)?")
                || request.getParameter("historyid") != null || HeatMapPreviewRequest.isPreviewReferrer(request)) return;
        long now = System.currentTimeMillis() / 1000;
        record Pending(Cookie cookie, HeatMapEvent event) { }
        List<Pending> pending = new ArrayList<>();
        for (Cookie cookie : request.getCookies()) {
            if (cookie.getName().startsWith(COOKIE_PREFIX)) {
                pending.add(new Pending(cookie, parseCookie(cookie.getName(), cookie.getValue(), now)));
            }
        }
        if (pending.isEmpty()) return;
        request.setAttribute(RECEIVED_ATTRIBUTE, Boolean.TRUE);
        boolean allowed = Tools.canSetCookie("statisticke", request.getCookies())
                && !"none".equals(Constants.getString("statMode")) && Constants.getBoolean("statEnableClickTracking")
                && BrowserDetector.isStatIpAllowedFast(request);
        String declineName = Constants.getString("disableCookiesCookieName");
        String declineValue = Constants.getString("disableCookiesCookieValue");
        if (Tools.isNotEmpty(declineName) && Tools.isNotEmpty(declineValue)
                && declineValue.equals(Tools.getCookieValue(request.getCookies(), declineName, ""))) allowed = false;
        // Concurrent tabs can briefly exceed the client limit. Retain their newest events on receipt too.
        Collections.reverse(pending);
        pending.sort(Comparator.comparingLong((Pending item) -> item.event() == null
                ? Long.MIN_VALUE : item.event().epochSeconds()).reversed());
        int count = 0;
        int bytes = 0;
        for (Pending item : pending) {
            Cookie cookie = item.cookie();
            HeatMapEvent event = item.event();
            try {
                int eventBytes = cookie.getName().length() + (cookie.getValue() == null ? 0 : cookie.getValue().length()) + 2;
                if (allowed && event != null && count < MAX_PENDING_EVENTS && bytes + eventBytes <= MAX_COOKIE_BYTES) {
                    count++;
                    bytes += eventBytes;
                    DocDetails doc = DocDB.getInstance().getBasicDocDetails(event.docId(), false);
                    GroupDetails group = doc == null ? null : GroupsDB.getInstance().getGroup(doc.getGroupId());
                    String domain = Constants.getBoolean("multiDomainEnabled") ? Tools.getServerName(request) : "";
                    if (group != null && group.getDomainName().equalsIgnoreCase(domain)
                            && doc.isAvailable() && StatisticsMode.forDocument(doc) == StatisticsMode.HEATMAP) {
                        HeatMapStorage.record(event, group.getDomainName());
                    }
                }
                Cookie expired = new Cookie(cookie.getName(), "");
                expired.setPath("/");
                expired.setMaxAge(0);
                expired.setSecure(Tools.isSecure(request));
                expired.setAttribute("SameSite", "Lax");
                response.addCookie(expired);
            } catch (RuntimeException ex) {
                Logger.error(HeatMapTrackingService.class, ex);
            }
        }
    }

    private static String escapeAttribute(String value) {
        return value == null ? "" : ResponseUtils.filter(value);
    }
}
