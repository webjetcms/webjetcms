package sk.iway.iwcm.components.proxy;

import java.net.URI;

import org.apache.http.HttpHost;
import org.apache.http.client.utils.URIUtils;

import sk.iway.iwcm.common.RedirectUrlTools;
import sk.iway.iwcm.components.proxy.jpa.ProxyBean;

/** Keeps the configured HTTP server separate from the visitor's path and query. */
public final class ProxyTarget {
    private final HttpHost host;
    private final String remotePath;
    private final String localPath;
    private final boolean exact;
    private final URI requestUri;

    ProxyTarget(ProxyBean proxy, String originalUri, String query) {
        host = configuredHost(proxy);
        remotePath = proxy.getRemoteUrl();
        String rule = ProxyDB.matchLocalUrl(proxy, originalUri);
        if (rule == null || !validPath(remotePath) || !validPath(originalUri)) {
            throw new IllegalArgumentException("Invalid proxy path");
        }

        // Exact and suffix rules match the entire resource. Only a prefix has a trailing path.
        exact = rule.endsWith("$");
        if (exact) {
            localPath = originalUri;
        } else {
            localPath = rule;
        }
        String path = remotePath + originalUri.substring(localPath.length());
        if (!containsPath(path)) {
            throw new IllegalArgumentException("Path outside proxy mapping");
        }
        if (query != null) {
            path += "?" + query.replace("{", "%7B").replace("}", "%7D");
        }
        requestUri = URI.create(path);
        if (requestUri.isAbsolute() || requestUri.getRawAuthority() != null || requestUri.getRawFragment() != null) {
            throw new IllegalArgumentException("Expected an origin-form request URI");
        }
    }

    HttpHost host() {
        return host;
    }

    URI requestUri() {
        return requestUri;
    }

    /** Returns the first invalid configuration field for the administration editor. */
    public static String invalidField(ProxyBean proxy) {
        if (proxy.getRemotePort() < 1 || proxy.getRemotePort() > 65535) {
            return "remotePort";
        }
        try {
            configuredHost(proxy);
        } catch (IllegalArgumentException ex) {
            return "remoteServer";
        }
        if (!validPath(proxy.getRemoteUrl())) {
            return "remoteUrl";
        }
        if (!validLocalRules(proxy)) {
            return "localUrl";
        }
        return null;
    }

    /** Prefixes and exact matches are rooted paths. Suffixes may also match a filename or extension. */
    private static boolean validLocalRules(ProxyBean proxy) {
        boolean socket = "ProxyBySocket".equals(proxy.getProxyMethod());
        boolean found = false;
        for (String rule : ProxyDB.localRules(proxy)) {
            if (rule.isBlank()) {
                continue;
            }
            found = true;
            String path = rule;
            if (rule.endsWith("$")) {
                path = rule.substring(0, rule.length() - 1);
                if (path.isEmpty()) {
                    return false;
                }
                if (path.startsWith("^")) {
                    path = path.substring(1);
                } else if (!path.startsWith("/")) {
                    path = "/" + path;
                }
            } else if (!socket && rule.endsWith("/") != proxy.getRemoteUrl().endsWith("/")) {
                return false;
            }
            if (!validPath(path)) {
                return false;
            }
        }
        return found;
    }

    private static HttpHost configuredHost(ProxyBean proxy) {
        String server = proxy.getRemoteServer();
        int port = proxy.getRemotePort();
        if (server == null || port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid proxy server or port");
        }
        if ("ProxyBySocket".equals(proxy.getProxyMethod()) && server.contains("://")) {
            throw new IllegalArgumentException("Expected a socket host without a scheme");
        }
        if (!server.contains("://")) {
            String scheme = "http";
            if (port == 443) {
                scheme = "https";
            }
            server = scheme + "://" + server;
        }
        URI uri = URI.create(server);
        if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || !uri.getHost().equals(uri.getRawAuthority())
                || !uri.getRawPath().isEmpty() || uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException("Expected an HTTP(S) host without a port or path");
        }
        return new HttpHost(uri.getHost(), port, uri.getScheme());
    }

    private static boolean validPath(String path) {
        if (path == null || !path.startsWith("/") || path.contains("?") || path.contains("#")
                || !path.equals(RedirectUrlTools.getPath(path, ""))) {
            return false;
        }
        // Servlet containers may strip path parameters before normalizing dot segments.
        String decoded = URI.create(path).getPath();
        return !decoded.contains("/..;") && !decoded.contains("/.;");
    }

    private boolean containsPath(String path) {
        if (!validPath(path)) {
            return false;
        }
        if (path.equals(remotePath)) {
            return true;
        }
        return !exact && path.startsWith(remotePath)
                && (remotePath.endsWith("/") || path.charAt(remotePath.length()) == '/');
    }

    /** Resolves each redirect against its own request and checks the original mapping. */
    URI resolveRedirect(URI currentRequest, String location) {
        try {
            URI current = URI.create(host.toURI()).resolve(currentRequest);
            URI target = URIUtils.resolve(current, URI.create(location));
            int port = target.getPort();
            if (port == -1) {
                port = 80;
                if ("https".equalsIgnoreCase(target.getScheme())) {
                    port = 443;
                }
            }
            if (!host.getSchemeName().equalsIgnoreCase(target.getScheme())
                    || !host.getHostName().equalsIgnoreCase(target.getHost()) || host.getPort() != port
                    || target.getRawUserInfo() != null || !containsPath(target.getRawPath())) {
                return null;
            }
            return target;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Rewrites a previously checked redirect for the browser. */
    String localRedirect(URI target, String contextPath) {
        String local = contextPath + localPath + target.getRawPath().substring(remotePath.length());
        if (!validPath(local)) {
            return null;
        }
        if (target.getRawQuery() != null) {
            local += "?" + target.getRawQuery();
        }
        if (target.getRawFragment() != null) {
            local += "#" + target.getRawFragment();
        }
        return URI.create(local).toASCIIString();
    }
}
