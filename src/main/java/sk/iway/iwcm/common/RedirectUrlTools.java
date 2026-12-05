package sk.iway.iwcm.common;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

import sk.iway.iwcm.Constants;

/** Validates return destinations used by public components. */
public final class RedirectUrlTools {
    private RedirectUrlTools() { }

    /**
     * Returns a root-relative path with its query and fragment, or null for an invalid target.
     * Relative names resolve under the servlet context. Paths starting with a slash are site-relative.
     */
    public static String getPath(String value, String contextPath) {
        return getTarget(value, contextPath, false);
    }

    /**
     * Resolves a local path or returns the ASCII representation of an allowed absolute HTTP(S) URL.
     * Returns null when the destination is invalid or disallowed.
     */
    public static String getTarget(String value, String contextPath, boolean allowExternal) {
        if (value == null || value.startsWith("//")) return null;
        try {
            URI uri = new URI(value);
            if (uri.isAbsolute()) return allowExternal && isAllowedExternalUrl(uri) ? uri.toASCIIString() : null;
            if (uri.getRawAuthority() != null || uri.getRawPath().isEmpty()) return null;

            String path = uri.getPath();
            // Validate decoded path syntax, but keep the original encoding in the redirect.
            if (path.contains("\\") || path.contains("%") || path.chars().anyMatch(Character::isISOControl)
                    || uri.getRawPath().toLowerCase(Locale.ROOT).contains("%2f")
                    || path.split("/", 2)[0].contains(":")) return null;

            URI rooted = value.startsWith("/") ? uri : new URI("/" + value);
            URI normalized = rooted.normalize();
            String segments = normalized.getPath() + "/";
            if (segments.contains("/../") || segments.contains("/./")) return null;

            if (!value.startsWith("/") && contextPath != null) return contextPath + normalized;
            return normalized.toString();
        } catch (URISyntaxException ex) {
            return null;
        }
    }

    private static boolean isAllowedExternalUrl(URI uri) {
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) return false;
        if (uri.getHost() == null || uri.getRawUserInfo() != null) return false;

        String host = uri.getHost().toLowerCase(Locale.ROOT);
        for (String entry : Constants.getArray("allowedExternalHosts")) {
            String domain = entry.toLowerCase(Locale.ROOT);
            if (!domain.isEmpty() && (host.equals(domain) || host.endsWith("." + domain))) return true;
        }
        return false;
    }

    /** Appends query parameters to a validated target before its optional fragment. */
    public static String appendQuery(String target, String query) {
        int hash = target.indexOf('#');
        String fragment = hash < 0 ? "" : target.substring(hash);
        String url = hash < 0 ? target : target.substring(0, hash);
        return url + (url.contains("?") ? "&" : "?") + query + fragment;
    }
}
