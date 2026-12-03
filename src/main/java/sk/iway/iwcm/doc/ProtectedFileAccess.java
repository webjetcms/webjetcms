package sk.iway.iwcm.doc;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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
    private static final String ROOT = GetProtectedFileServlet.DIR_NAME + "/";

    private ProtectedFileAccess() { }

    /**
     * Decodes the local asset path once for use by both authorization and file lookup.
     * @param rawPath encoded, application-relative URI path
     * @param response receives a non-cacheable 404 when the path is invalid
     * @return the validated path, or null if the caller must stop processing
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
            // Invalid paths receive the same response as missing assets.
        }
        PathFilter.setNoCacheHeaders(response);
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        return null;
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
        String policyPath = path;
        // A multidomain installation can store /files/protected/ under /files/<domain alias>/protected/.
        if (Constants.getBoolean("multiDomainEnabled") && path.regionMatches(true, 0, "/files/", 0, "/files/".length())
                && !path.regionMatches(true, 0, ROOT, 0, ROOT.length())) {
            int slash = path.indexOf('/', "/files/".length());
            if (slash > 0 && path.regionMatches(true, slash, "/protected/", 0, "/protected/".length())) {
                String alias = path.substring("/files/".length(), slash);
                if (!alias.equals(MultiDomainFilter.getDomainAlias(DocDB.getDomain(request)))) {
                    PathFilter.setNoCacheHeaders(response);
                    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                    return false;
                }
                policyPath = "/files" + path.substring(slash);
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
        boolean protectedFile = policyPath.regionMatches(true, 0, ROOT, 0, ROOT.length());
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
