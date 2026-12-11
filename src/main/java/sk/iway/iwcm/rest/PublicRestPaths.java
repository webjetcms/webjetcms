package sk.iway.iwcm.rest;

/** URL conventions shared by v1 handlers and path-based access checks. */
public final class PublicRestPaths {
    private PublicRestPaths() {
    }

    /**
     * Returns the original spelling of a v1 path for legacy URL rules and wildcard handlers.
     * Preserves the suffix including trailing slashes and encoded characters.
     */
    public static String legacyPath(String path) {
        if (path.startsWith("/rest/v1/headless/")) {
            return "/rest/headless/v1/" + path.substring("/rest/v1/headless/".length());
        }
        if (path.startsWith("/rest/v1/")) {
            return "/rest/" + path.substring("/rest/v1/".length());
        }
        return path;
    }
}
