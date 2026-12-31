package sk.iway.iwcm.components.user;

import java.io.IOException;
import java.util.Enumeration;
import java.util.List;
import java.util.StringTokenizer;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.LogonTools;
import sk.iway.iwcm.users.devices.AdminDeviceService;
import sk.iway.iwcm.components.WebjetComponentAbstract;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.ShowDoc;
import sk.iway.iwcm.filebrowser.EditForm;
import sk.iway.iwcm.system.spring.SpringUrlMapping;
import sk.iway.iwcm.users.UsersDB;

/**
 * Logon on standard webpage to private section,
 * page should have included /components/user/logon.jsp
 */
@Controller
public class UsrLogonController extends WebjetComponentAbstract {

    private static final Pattern PROTECTED_DIRECTORY = Pattern.compile("/(?:WEB-INF|META-INF)(?:/|;|$)", Pattern.CASE_INSENSITIVE);
    private static final String GROUP_REDIRECT_PREFIX = "afterLogonRedirectGroup_";
    private static final org.slf4j.Logger REDIRECT_LOG = LoggerFactory.getLogger(UsrLogonController.class);

    @GetMapping("/usrlogon.struts")
    public String usrlogonShowForm(HttpServletRequest request) {
        return SpringUrlMapping.getCustomPath("/components/user/logon", request);
    }

    @PostMapping("/usrlogon.struts")
    @ResponseBody
    public void usrlogon(@RequestParam(required = false) String username, @RequestParam(required = false) String password, @RequestParam(required = false) Integer docId, HttpServletRequest request, HttpServletResponse response) {

        HttpSession session = request.getSession();
        String afterLogonRedirect = (String)session.getAttribute("afterLogonRedirect");
        int origDocId = Tools.getIntValue(request.getParameter("origDocId"), -1);
        if (origDocId>0) docId = origDocId;
        boolean groupParameter = request.getParameterMap().keySet().stream().anyMatch(name -> name.startsWith(GROUP_REDIRECT_PREFIX));

        List<String> errors = LogonTools.logonUserWithAllChecks(request, username, password);
        try {
            Identity user = UsersDB.getCurrentUser(request);
            boolean loggedIn = errors != null && errors.isEmpty() && user != null;

            if (loggedIn) {

                PathFilter.setNginxProxyMode(request, response);

                if (AdminDeviceService.requireVerification(request)) {
                    logRedirect("deviceVerification", groupParameter, "notChecked");
                    response.sendRedirect(AdminDeviceService.VERIFICATION_URL);
                    return;
                }
                LogonTools.afterSuccessLogon(request, response);


                if (afterLogonRedirect!=null)
                {
                    logRedirect("session", groupParameter, "notChecked");

                    if (afterLogonRedirect.startsWith("/files"))
                    {
                        //ak je to subor pre istotu znova skontroluj prava, aby sa to necyklilo
                        EditForm ef = PathFilter.isPasswordProtected(afterLogonRedirect, request);
                        if (ef != null && ef.isAccessibleFor(user)==false)
                        {
                            if (PathFilter.doFileForbiddenRedirect(ef, user, afterLogonRedirect, request, response)) return;
                        }
                    }

                    redirectAfterLogon(afterLogonRedirect, true, request, response);
                    return;
                }
            }

            if (docId!=null && docId.intValue()>0) {

                StringBuilder url = new StringBuilder("/showdoc.do?docid=").append(docId.intValue());

                if (loggedIn) {
                    String succesUrl = request.getParameter("successUrl");
                    if (request.getAttribute("successUrl")!=null){
                        succesUrl = request.getAttribute("successUrl").toString();
                    }

                    // Use the page's public URL unless a local login target was supplied.
                    String source = "document";
                    if (isLocalTarget(succesUrl))
                    {
                        source = "successUrl";
                        url = new StringBuilder(succesUrl);
                    }
                    else
                    {
                        String docLink = DocDB.getInstance().getDocLink(docId, request);
                        if (docLink != null && docLink.startsWith("/") && !docLink.startsWith("//") && !docLink.contains("\\"))
                            url = new StringBuilder(docLink);
                    }

                    // Track the decision without logging group IDs, session IDs or redirect URLs.
                    String groupResult = "noMatch";
                    StringTokenizer st = new StringTokenizer(user.getUserGroupsIds(), ",");
                    int groupId;
                    String tmpRedir;
                    while (st.hasMoreTokens())
                    {
                        groupId = Tools.getIntValue(st.nextToken(), -1);
                        tmpRedir = request.getParameter(GROUP_REDIRECT_PREFIX + groupId);
                        if (groupId <= 0 || tmpRedir == null) continue;
                        groupResult = "rejected";
                        if (isLocalTarget(tmpRedir))
                        {
                            source = "group";
                            groupResult = tmpRedir.startsWith("/files/") ? "acceptedFile" : "accepted";
                            url = new StringBuilder(tmpRedir);
                            break;
                        }
                    }

                    Enumeration<String> parameters = request.getParameterNames();
                    while (parameters.hasMoreElements()) {
                        String name = parameters.nextElement();
                        if ("docid".equals(name) || "docId".equals(name) || "username".equals(name) ||
                            "password".equals(name) || "doShowdocAction".equals(name) ||
                            "forward".equals(name) || "forumiframe".equals(name) ||
                            "forwarddoccompare".equals(name) || "wjforward".equals(name) ||
                            "emailLogon".equals(name) || "successUrl".equals(name) ||
                            "origDocId".equals(name) || "tryNormalLogon".equals(name) ||
                            "newPassword".equals(name) || "retypeNewPassword".equals(name) ||
                            "wjcaptcha".equals(name) || "g-recaptcha-response".equals(name) ||
                            "org.apache.struts.taglib.html.TOKEN".equals(name) ||
                            name.startsWith(GROUP_REDIRECT_PREFIX)
                        ) continue;

                        String[] values = request.getParameterValues(name);
                        for (String value : values) {
                            if ("action".equals(name) && "validate_captcha".equals(value)) continue;
                            url.append(url.indexOf("?") == -1 ? '?' : '&')
                                .append(Tools.URLEncode(name)).append('=').append(Tools.URLEncode(value));
                        }
                    }

                    logRedirect(source, groupParameter, groupResult);
                    redirectAfterLogon(url.toString(), false, request, response);
                } else {
                    // Keep the request attributes with login errors for the form.
                    request.setAttribute(ShowDoc.DISABLE_REQUEST_FORWARD_OVERRIDES, true);
                    request.getRequestDispatcher(url.toString()).forward(request, response);
                }
                return;
            }

            if (!loggedIn) {
                request.getRequestDispatcher(SpringUrlMapping.getCustomPath("/components/user/logon", request)+".jsp").forward(request, response);
                return;
            }
            logRedirect("originalPath", groupParameter, "notChecked");
            response.sendRedirect(PathFilter.getOrigPath(request));
        } catch (Exception ex) {
            Logger.error(getClass(), ex);
        }
    }

    private static void logRedirect(String source, boolean groupParameter, String groupResult) {
        if (!REDIRECT_LOG.isInfoEnabled()) return;

        // WebJET's request MDC includes the session ID, login and URI, even in the in-memory log.
        var context = MDC.getCopyOfContextMap();
        try {
            MDC.clear();
            REDIRECT_LOG.info("Login redirect source={} groupParameter={} groupResult={}", source, groupParameter, groupResult);
        } finally {
            if (context != null) MDC.setContextMap(context);
        }
    }

    private static boolean isLocalTarget(String url) {
        return url != null && url.startsWith("/") && !url.contains("//") && !url.contains("\\")
            && url.chars().noneMatch(Character::isISOControl)
            && !PROTECTED_DIRECTORY.matcher(getTargetPath(url)).find();
    }

    private static String getTargetPath(String url) {
        return url.split("[?#]", 2)[0];
    }

    private static void redirectAfterLogon(String url, boolean fromSession, HttpServletRequest request, HttpServletResponse response) throws IOException {
        // A protected file can trigger a download even without a forced suffix.
        String path = getTargetPath(url);
        if (path.startsWith("/files/") && (fromSession ||
                (path.lastIndexOf('.') > path.lastIndexOf('/') && PathFilter.isForceDownload(path)))) {
            request.getSession().setAttribute("logonDownloadUrl", url);
            url = "/components/user/fileforward.jsp";
        }
        response.sendRedirect(url);
    }

}
