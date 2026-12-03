package sk.iway.iwcm.doc;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.util.StringUtils;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.components.ai.chat.AiChatPaths;
import sk.iway.iwcm.filebrowser.EditForm;
import sk.iway.iwcm.system.multidomain.MultiDomainFilter;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;

/** Resolves local asset paths and enforces the same read permissions for originals and thumbnails. */
public final class ProtectedFileAccess {
    private static final String FILES_ROOT = "/files/";
    private static final String ROOT = GetProtectedFileServlet.DIR_NAME + "/";

    private ProtectedFileAccess() { }

    /**
     * Decodes the local asset path once for use by both authorization and file lookup.
     * @param rawPath encoded, application-relative URI path
     * @param response receives a non-cacheable 404 for an invalid path, or {@code null} to skip the HTTP response update
     * @return the validated path, or {@code null} if the path is invalid
     */
    public static String normalizePath(String rawPath, HttpServletResponse response) {
        try {
            if (rawPath != null && rawPath.startsWith("/")) {
                String path = PlannedAssetPaths.decodeLocalPath(rawPath);
                // Keep URI delimiters and characters rewritten by Tools.getRealPath out of storage paths.
                if (path.indexOf('?') < 0 && path.indexOf('#') < 0 && path.indexOf('*') < 0 && path.indexOf(':') < 0) {
                    return path;
                }
            }
        } catch (IllegalArgumentException ex) {
            // Handle malformed paths below.
        }
        if (response != null) {
            PathFilter.setNoCacheHeaders(response);
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        }
        return null;
    }

    /**
     * Removes the domain alias from a protected file path for permission checks.
     * The original path is used to locate the file. {@link #isAccessible} checks the alias against the current domain.
     *
     * <p>Examples with {@code multiDomainEnabled=true}</p>
     * <pre>{@code
     * /files/shop/protected/users/anna/Invoice.pdf -> /files/protected/users/anna/Invoice.pdf
     * /files/protected/users/anna/Invoice.pdf      -> /files/protected/users/anna/Invoice.pdf
     * /files/shop/public/catalog.pdf               -> /files/shop/public/catalog.pdf
     * }</pre>
     * With {@code multiDomainEnabled=false}, the first example returns {@code /files/shop/protected/users/anna/Invoice.pdf}.
     *
     * @param path decoded application-relative path, possibly null
     * @return path used for permission checks, or null if the input is null
     */
    public static String removeDomainAlias(String path) {
        if (!StringUtils.startsWithIgnoreCase(path, FILES_ROOT)) return path;
        if (StringUtils.startsWithIgnoreCase(path, ROOT)) return path;
        if (!Constants.getBoolean("multiDomainEnabled")) return path;

        String pathUnderFiles = path.substring(FILES_ROOT.length());
        String[] parts = pathUnderFiles.split("/", 3);
        if (parts.length != 3) return path;

        String domainAlias = parts[0];
        String folderAfterAlias = parts[1];
        String pathWithinFolder = parts[2];
        if (domainAlias.isEmpty()) return path;
        if (!"protected".equalsIgnoreCase(folderAfterAlias)) return path;

        return ROOT + pathWithinFolder;
    }

    /**
     * Checks read permission before serving an original file or a cached thumbnail.
     * @param path validated virtual path returned by {@link #normalizePath}
     * @param request request providing the current domain and user session
     * @param response receives the cache policy and any login or denial response
     * @return whether the caller may serve the asset
     * @throws IOException if the denial response cannot be written
     * @throws ServletException if forwarding to the login page fails
     */
    public static boolean isAccessible(String path, HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        String policyPath = removeDomainAlias(path);
        if (!path.equals(policyPath)) {
            String alias = path.substring(FILES_ROOT.length(), path.indexOf('/', FILES_ROOT.length()));
            if (!alias.equals(MultiDomainFilter.getDomainAlias(DocDB.getDomain(request)))) {
                PathFilter.setNoCacheHeaders(response);
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return false;
            }
        }
        if (AiChatPaths.isPrivate(policyPath)) {
            PathFilter.setNoCacheHeaders(response);
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return false;
        }
        if (PlannedAssetPaths.containsPlannedPath(policyPath)) {
            return PlannedAccess.isLocalPathAccessible(policyPath, request, response);
        }

        Identity user = UsersDB.getCurrentUser(request);
        EditForm permissions = PathFilter.isPasswordProtected(path, request);
        boolean protectedFile = StringUtils.startsWithIgnoreCase(policyPath, ROOT);
        if (protectedFile || permissions != null) PathFilter.setNoCacheHeaders(response);
        if ((protectedFile && user == null) || (permissions != null && !permissions.isAccessibleFor(user))) {
            // After login, return to the encoded URL the visitor requested, including the thumbnail route.
            String returnPath = user == null ? request.getRequestURI().substring(request.getContextPath().length()) : path;
            PathFilter.doFileForbiddenRedirect(permissions, user, returnPath, request, response);
            return false;
        }
        if (!protectedFile || user.isAdmin()) return true;

        int slash = policyPath.indexOf('/', ROOT.length());
        if (slash < 0) return true; // Files directly in the protected root require a logged-in user.
        String directory = policyPath.substring(ROOT.length(), slash);
        if ("users".equalsIgnoreCase(directory)) {
            String login = DocTools.removeCharsDir(user.getLoginName()).toLowerCase();
            login = DB.internationalToEnglish(login).toLowerCase();
            if (policyPath.startsWith(login + "/", slash + 1)) return true;
            // A folder group grant cannot grant access to another user's personal directory.
            PathFilter.doFileForbiddenRedirect(null, user, path, request, response);
            return false;
        }
        UserGroupsDB groups = UserGroupsDB.getInstance(request.getServletContext(), false, DBPool.getDBName(request));
        UserGroupDetails group = groups.getUserGroupDirName(directory);
        if (group != null) {
            if (user.isInUserGroup(group.getUserGroupId())) return true;
            request.getSession().setAttribute("password_protected", group.getUserGroupName());
        }
        return !PathFilter.doFileForbiddenRedirect(permissions, user, path, request, response);
    }
}
