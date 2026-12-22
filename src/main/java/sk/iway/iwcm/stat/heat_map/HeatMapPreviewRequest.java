package sk.iway.iwcm.stat.heat_map;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.http.NameValuePair;
import org.apache.http.client.utils.URLEncodedUtils;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.users.UsersDB;

/** Limits a preview forward to the server-selected page and identifies its asynchronous statistics requests. */
public final class HeatMapPreviewRequest extends HttpServletRequestWrapper {

    public static final String PREVIEW_PATH = "/admin/rest/stat/heat-map/html/preview";
    private final String docId;

    public HeatMapPreviewRequest(HttpServletRequest request, int docId) {
        super(request);
        this.docId = Integer.toString(docId);
    }

    @Override
    public String getParameter(String name) {
        String[] values = getParameterValues(name);
        return values == null ? null : values[0];
    }

    @Override
    public String[] getParameterValues(String name) {
        return getParameterMap().get(name);
    }

    @Override
    public Map<String, String[]> getParameterMap() {
        // The container's parameter map also contains the original admin URL. Only the
        // current include's query string belongs to the JSP (e.g. the inquiry's qID).
        if (getDispatcherType() != DispatcherType.INCLUDE
                || !(getAttribute(RequestDispatcher.INCLUDE_QUERY_STRING) instanceof String query) || query.isEmpty()) {
            return Collections.singletonMap("docid", new String[] { docId });
        }

        Map<String, String[]> parameters = new LinkedHashMap<>();
        parameters.put("docid", new String[] { docId });
        for (NameValuePair parameter : URLEncodedUtils.parse(query, StandardCharsets.UTF_8, '&')) {
            String name = parameter.getName();
            if ("docid".equalsIgnoreCase(name)) continue;
            parameters.put(name, ArrayUtils.add(parameters.get(name), Objects.toString(parameter.getValue(), "")));
        }
        return Collections.unmodifiableMap(parameters);
    }

    @Override
    public Enumeration<String> getParameterNames() {
        return Collections.enumeration(getParameterMap().keySet());
    }

    @Override
    public String getQueryString() {
        return "docid=" + docId;
    }

    /**
     * Recognizes asynchronous statistics loads initiated by an authenticated preview.
     * This only suppresses statistics; it never authorizes access to preview content.
     */
    public static boolean isPreviewReferrer(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer == null) return false;
        try {
            URI uri = URI.create(referer);
            if (!(request.getContextPath() + PREVIEW_PATH).equals(uri.getPath())
                    || uri.getHost() == null || !uri.getHost().equalsIgnoreCase(Tools.getServerName(request, false))) {
                return false;
            }
            Identity user = UsersDB.getCurrentUser(request);
            return user != null && user.isAdmin() && user.isEnabledItem("cmp_stat");
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
