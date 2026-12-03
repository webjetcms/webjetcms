package sk.iway.iwcm.doc;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.common.FilePathTools;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.system.context.ContextFilter;

/**
 *  Servlet na ziskanie suboru z /files/protected, ktore su chranene heslom
 *
 *@Title        WebJET
 *@Company      Interway s.r.o. (www.interway.sk)
 *@Copyright    Interway s.r.o. (c) 2001-2002
 *@author       not attributable
 *@version      1.0
 *@created      Štvrtok, 2003, júl 3
 *@modified     $Date: 2003/08/19 06:53:43 $
 */

public class GetProtectedFileServlet extends HttpServlet
{
    private static final long serialVersionUID = -6417564199151540202L;
    public static final String DIR_NAME = "/files/protected";

    @Override
    public void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String url = request.getRequestURI();
        if (ContextFilter.isRunning(request)) url = ContextFilter.removeContextPath(request.getContextPath(), url);
        String path = ProtectedFileAccess.normalizePath(url, response);
        if (path == null) return;
        String policyPath = ProtectedFileAccess.removeDomainAlias(path);
        if (!policyPath.startsWith(DIR_NAME + "/")) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!ProtectedFileAccess.isAccessible(path, request, response)) return;

        boolean planned = PlannedAssetPaths.containsPlannedPath(policyPath);
        if (!planned) request.getSession().setAttribute("afterLogonRedirect", url);
        IwcmFile file = IwcmFile.fromVirtualPath(path);
        if (file.isFile()) {
            PathFilter.setDownloadHeaders(path, request, response);
            FilePathTools.writeFileOut(file, request, response);
        } else if (planned) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        } else {
            getServletContext().getRequestDispatcher("/404.jsp").forward(request, response);
        }
    }
}
