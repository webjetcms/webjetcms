package sk.iway.iwcm.common;

import java.net.URI;
import java.util.function.Function;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import net.sourceforge.stripes.mock.MockHttpServletRequest;
import net.sourceforge.stripes.mock.MockHttpSession;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;

/** Anonymous page requests shared by Lucene and background component rendering. */
public final class FulltextRequest {

    private FulltextRequest() {
    }

    /** Runs the renderer synchronously and restores the caller's security and persistence contexts. */
    public static String render(String virtualPath, int groupId, Function<HttpServletRequest, String> renderer) {
        if (Tools.isEmpty(virtualPath)) {
            virtualPath = "/LuceneFulltextSearch";
        }
        ServletContext servletContext = Constants.getServletContext();
        String contextPath = servletContext == null ? null : servletContext.getContextPath();
        if (contextPath == null || "/".equals(contextPath)) contextPath = "";

        MockHttpServletRequest request = new MockHttpServletRequest(contextPath, virtualPath) {
            // Tomcat resolves the context of an include through the request itself.
            @Override
            public ServletContext getServletContext() { return servletContext; }

            @Override
            public boolean isAsyncSupported() { return false; }

            @Override
            public boolean isAsyncStarted() { return false; }
        };
        request.setMethod("GET");
        request.setSession(new MockHttpSession(servletContext));
        request.setAttribute("path_filter_orig_path", virtualPath);
        request.setServerName(resolveServerName(groupId));

        SecurityContext originalSecurityContext = SecurityContextHolder.getContext();
        SecurityContextHolder.setContext(SecurityContextHolder.createEmptyContext());
        try (SetCharacterEncodingFilter.IsolatedDataContext context = SetCharacterEncodingFilter.openIsolatedDataContext(request)) {
            return renderer.apply(request);
        } finally {
            SecurityContextHolder.setContext(originalSecurityContext);
        }
    }

    private static String resolveServerName(int groupId) {
        if (groupId > 0) {
            GroupDetails group = GroupsDB.getInstance().getGroup(groupId);
            if (group != null && Tools.isNotEmpty(group.getDomainName())) {
                return group.getDomainName();
            }
        }
        String configuredServerName = Constants.getString("httpServerName");
        if (Tools.isNotEmpty(configuredServerName)) {
            String url = configuredServerName.trim();
            if (url.contains("://") == false) {
                url = "http://" + url;
            }
            try {
                String host = URI.create(url).getHost();
                if (Tools.isNotEmpty(host)) {
                    return host;
                }
            } catch (IllegalArgumentException ex) {
                Logger.debug(FulltextRequest.class, "Invalid httpServerName configuration: " + configuredServerName, ex);
            }
        }
        return "";
    }
}
