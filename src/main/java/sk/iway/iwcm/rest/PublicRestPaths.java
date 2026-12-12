package sk.iway.iwcm.rest;

import java.util.regex.Pattern;
import sk.iway.iwcm.headless.rest.HeadlessPageRestController;

/** URL conventions shared by v1 handlers and path-based access checks. */
public final class PublicRestPaths {
    private static final String V1 = "/rest/v1/";
    private static final String HEADLESS = V1 + "headless";
    private static final Pattern VERSIONED_OR_PRIVATE = Pattern.compile("^/rest/(?:v[0-9]+|private|admin)(?:/|$)");

    private PublicRestPaths() {
    }

    /**
     * Returns the compatibility mapping of a v1 path for existing URL rules.
     * Preserves the suffix including trailing slashes and encoded characters.
     */
    public static String legacyPath(String path) {
        if (path.equals(HEADLESS) || path.startsWith(HEADLESS + "/")) {
            return HeadlessPageRestController.COMPATIBILITY_PATH + path.substring(HEADLESS.length());
        }
        if (path.startsWith(V1)) {
            return "/rest/" + path.substring(V1.length());
        }
        return path;
    }

    /** Returns the v1 spelling without changing private paths, versioned paths or the request suffix. */
    public static String canonicalPath(String path) {
        String headlessAlias = HeadlessPageRestController.COMPATIBILITY_PATH;
        if (path.equals(headlessAlias) || path.startsWith(headlessAlias + "/")) {
            return HEADLESS + path.substring(headlessAlias.length());
        }
        if (path.startsWith("/rest/") && !VERSIONED_OR_PRIVATE.matcher(path).lookingAt()) {
            return V1 + path.substring("/rest/".length());
        }
        return path;
    }

    /** Lets path-based security rules match either mapping of the same public service. */
    public static String alternatePath(String path) {
        return path.startsWith(V1) ? legacyPath(path) : canonicalPath(path);
    }
}
