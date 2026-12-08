package sk.iway.iwcm.branch;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.apache.commons.lang3.Strings;
import org.springframework.web.server.ResponseStatusException;
import sk.iway.iwcm.*;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.system.cluster.ClusterDB;
import sk.iway.iwcm.system.spring.ApiTokenAuthFilter;
import sk.iway.iwcm.users.UsersDB;

/** Establishes the verified content context after authentication and before virtual routing. */
public final class BranchFilter implements Filter {
    private final BranchAccess access=new BranchAccess();

    @Override public void doFilter(ServletRequest input,ServletResponse output,FilterChain chain) throws IOException,ServletException {
        HttpServletRequest request=(HttpServletRequest)input;HttpServletResponse response=(HttpServletResponse)output;
        boolean enabled = !ClusterDB.isPublicNode() && BranchAccess.isEnabled();
        if (!enabled) {
            if (allowWhenDisabled(request, response)) chain.doFilter(input, output);
            return;
        }
        HttpSession session = request.getSession(false);
        Identity user = UsersDB.getCurrentUser(session);
        boolean branchAdmin = BranchAccess.hasPermission(user);
        String path=request.getRequestURI().substring(request.getContextPath().length());
        boolean preview=path.startsWith(BranchPreviewUrls.PREFIX);
        if (!branchAdmin && !preview && !requiresContextCheck(request, session, user, path)) {
            chain.doFilter(input, output);
            return;
        }
        if (preview) setPreviewHeaders(response);
        if (!preview && branchAdmin && BranchProductionSection.publicApplicationPath(path)) {
            chain.doFilter(input, output);
            return;
        }
        if (!preview && "true".equals(request.getParameter("inlineEditorAdmin")) && request.getParameter("branchId")!=null) {
            inlineEditor(request,response,chain,path); return;
        }
        if (!preview && (user == null || !user.isAdmin())) {
            chain.doFilter(input, output);
            return;
        }
        boolean navigation = isDocumentNavigation(request);
        String destination = request.getHeader("Sec-Fetch-Dest");
        boolean frame = "iframe".equals(destination) || "frame".equals(destination);
        boolean adminScreen = !preview && branchAdmin && (navigation || frame && "GET".equals(request.getMethod()))
            && BranchProductionSection.adminDocumentPath(path);
        if(!preview && !adminScreen && !isAdminPath(path)) {
            Object selection=session.getAttribute(BranchSelection.SESSION_KEY);
            if(selection instanceof BranchSelection.Selected selected && selected.branchId()>0) {
                Object domain=session.getAttribute("preview.editorDomainName");
                boolean sameDomain=domain==null||domain instanceof String name && selected.domainId()==BranchDomains.id(name);
                boolean legacy=(path.matches("(?i).*\\.(jsp|action|do)$")||path.equals("/XhrFileUpload")) && !isPublicPageLink(path,request);
                if(sameDomain && !path.equals("/logoff.do") && (legacy||!Set.of("GET","HEAD").contains(request.getMethod()))) {
                    response.sendError(409,"This write path is unavailable in a publishing branch; select production");return;
                }
            }
            chain.doFilter(input,output);return;
        }
        // Login and static administration resources remain available even after a package closes.
        boolean resource=Set.of("GET","HEAD").contains(request.getMethod()) && (path.startsWith("/admin/v9/dist/")||path.startsWith("/admin/skins/")||path.startsWith("/admin/scripts/")||path.startsWith("/admin/css/")||path.startsWith("/admin/images/")||path.startsWith("/admin/elFinder/")||path.startsWith("/admin/codemirror/")||path.startsWith("/admin/webpages/page-builder/")||path.startsWith("/components/_common/admin/"))
            && path.matches("(?i).*\\.(css|js|png|jpg|gif|svg|woff2?|ttf|ico|map)$");
        if(!preview && (resource || path.startsWith("/admin/logon/") || path.startsWith("/admin/logoff"))) {chain.doFilter(input,output);return;}
        RequestBean bean=SetCharacterEncodingFilter.getCurrentRequestBean();
        String oldDomain=bean==null?null:bean.getDomain(),oldUrl=bean==null?null:bean.getUrl();
        Object oldPreview=request.getAttribute("isPreview");
        try {
            if(preview) {
                if(!PathFilter.checkAdminRequest(request,response))return;
                user=access.requireUser(request);
            }
            BranchContext context;
            String logicalPath=path;
            if(preview) {
                if(!Set.of("GET","HEAD").contains(request.getMethod())) {response.sendError(405,"Preview is read only");return;}
                String rest=path.substring(BranchPreviewUrls.PREFIX.length());int slash=rest.indexOf('/');
                if(slash<1) {response.sendError(404);return;}
                long id=Long.parseLong(rest.substring(0,slash));
                try {logicalPath=URLDecoder.decode(rest.substring(slash).replace("+","%2B"),StandardCharsets.UTF_8);}
                catch(IllegalArgumentException ex) {response.sendError(400,"Invalid preview path");return;}
                if(!BranchPreviewUrls.allowed(logicalPath) || logicalPath.contains("%")) {response.sendError(404);return;}
                for(String parameter:Set.of("historyid","historyId","forward","forwarddoccompare","inlineEditorAdmin","docid","docId"))
                    if(request.getParameter(parameter)!=null) {response.sendError(400,"Unsupported preview parameter");return;}
                String domain=BranchSelection.previewDomain(id,user);
                boolean file = logicalPath.startsWith("/thumb/") || isFilePath(logicalPath);
                context=new BranchContext(id,domain,user.getUserId(),file ? BranchContext.Mode.FILE_PREVIEW : BranchContext.Mode.PREVIEW);
            } else {
                String domain=access.requireDomain(request,user);
                boolean management=(path.equals("/admin/rest/branches")||path.startsWith("/admin/rest/branches/"))||path.equals("/admin/rest/refresher")
                    || ("GET".equals(request.getMethod()) && path.matches("/admin/rest/properties/[a-zA-Z_-]+/"));
                String explicit=request.getHeader(BranchSelection.ID_HEADER),expectedDomain=request.getHeader(BranchSelection.DOMAIN_HEADER);
                if (explicit==null && request.getParameter("branchId")!=null) {
                    explicit=request.getParameter("branchId"); expectedDomain=request.getParameter("branchDomain");
                }
                boolean clearClosed = navigation && explicit == null && expectedDomain == null
                    && BranchProductionSection.isBranchPage(path);
                context=management?BranchContext.live(domain,user.getUserId()):BranchSelection.selected(request,user,domain,clearClosed);
                boolean restRequiresScreen = path.startsWith("/admin/rest/")
                        && (context.isBranch() || !ApiTokenAuthFilter.isAuthenticatedByTokenOnly(request));
                if(!management && (explicit!=null || expectedDomain!=null)) {
                    try {BranchContexts.requireSameSelection(context,Long.parseLong(explicit),expectedDomain);}
                    catch(RuntimeException ex) {response.sendError(409,"Branch context changed; reload the screen");return;}
                } else if(!management && (restRequiresScreen || path.startsWith("/admin/upload/")
                        || path.equals("/admin/web-pages/upload/") || path.equals("/admin/elfinder-connector/") || path.equals("/admin/webpages/preview/"))
                        && (context.isBranch() || !Set.of("GET","HEAD").contains(request.getMethod()))) {
                    response.sendError(409,"Missing screen branch context; reload the screen");return;
                }
                if(context.isBranch()) {
                    access.requireUser(request);
                    if (BranchProductionSection.needsConfirmation(path)) {
                        if (adminScreen) showProductionDialog(request, response, context);
                        else response.sendError(409, "This function is unavailable in a publishing branch; select production");
                        return;
                    }
                    boolean allowedPost = "POST".equals(request.getMethod()) && Set.of(
                        "/admin/rest/groups/tree/tree", "/admin/rest/elfinder/tree/tree", "/admin/rest/news/news-list/tree",
                        "/admin/rest/news/news-list/convertIdsToNamePair", "/admin/elFinder/gethash.jsp",
                        "/admin/skins/webjet8/change_domain_ajax.jsp").contains(path);
                    if(!Set.of("GET","HEAD").contains(request.getMethod())&&!allowedPost&&!supportedPost(path)) {response.sendError(409,"This write is unavailable in a publishing branch");return;}
                }
            }
            boolean editorPreview = context.isBranch() && path.equals("/admin/webpages/preview/");
            if (editorPreview) context = new BranchContext(context.branchId(), context.domainName(), context.userId(), BranchContext.Mode.PREVIEW);
            try(BranchContexts.Scope ignored=BranchContexts.open(request,context)) {
                if(bean!=null) {bean.setDomain(context.domainName());bean.setUrl(logicalPath);}
                if(preview) {
                    request.setAttribute("isPreview",Boolean.TRUE);request.setAttribute(BranchPreviewUrls.LOGICAL_PATH,logicalPath);
                    BranchPreviewResponseWrapper wrapped=new BranchPreviewResponseWrapper(response,request);
                    HttpServletRequest logical=new LogicalRequest(request,logicalPath);
                    if (isFilePath(logicalPath)) {
                        if (DocDB.isVirtualPathCandidate(logicalPath) && renderPageAtFilePath(logicalPath, logical, wrapped, chain, context)) return;
                        if (logicalPath.endsWith("/")) wrapped.sendError(404);
                        else BranchFiles.serve(logicalPath, logical, wrapped);
                    } else if (logicalPath.startsWith("/thumb/")) BranchFiles.thumbnail(logicalPath.substring(6),logical,wrapped);
                    else {
                        if(!isStaticAsset(logicalPath, request) && DocDB.getInstance().getVirtualPathDocId(logicalPath, context.domainName())<=0) wrapped.sendError(404);
                        else chain.doFilter(logical,wrapped);
                    }
                    wrapped.finish();
                } else if (editorPreview) {
                    BranchPreviewResponseWrapper wrapped = new BranchPreviewResponseWrapper(response, request);
                    chain.doFilter(request, wrapped);
                    wrapped.finish();
                } else chain.doFilter(request,response);
            }
        } catch(ResponseStatusException ex) {if(!response.isCommitted())response.sendError(ex.getStatusCode().value(),ex.getReason());}
          catch(BranchDecision.StaleChoiceException ex) {if(!response.isCommitted())response.sendError(409,"Preview choice is stale; compare again");}
          catch(NumberFormatException ex) {response.sendError(404);}
        finally {
            if(bean!=null){bean.setDomain(oldDomain);bean.setUrl(oldUrl);}
            if(oldPreview==null)request.removeAttribute("isPreview");else request.setAttribute("isPreview",oldPreview);
            request.removeAttribute(BranchPreviewUrls.LOGICAL_PATH);
        }
    }

    /** Uses the working page index for ambiguous URLs and restores ordinary file permissions on a miss. */
    private static boolean renderPageAtFilePath(String path, HttpServletRequest request, BranchPreviewResponseWrapper response,
            FilterChain chain, BranchContext file) throws IOException, ServletException {
        var page = new BranchContext(file.branchId(), file.domainName(), file.userId(), BranchContext.Mode.PREVIEW);
        try (var ignored = BranchContexts.open(request, page)) {
            if (DocDB.getInstance().getVirtualPathDocId(path, page.domainName()) <= 0) return false;
            chain.doFilter(request, response);
            response.finish();
            return true;
        }
    }

    private static boolean isFilePath(String path) {
        return path.startsWith("/files/") || path.startsWith("/images/");
    }

    private static boolean isStaticAsset(String path, HttpServletRequest request) throws IOException {
        if (BranchPreviewUrls.inTemplateOrApplication(path)) return true;
        // Case aliases of editorial roots must not bypass selection or file protection on case-insensitive storage.
        return BranchPreviewUrls.isStyleResource(path) && !Strings.CI.contains(path, "/admin/")
            && !Strings.CI.startsWithAny(path, "/files/", "/images/", "/thumb/")
            && PathFilter.hasStaticFile(path, request.getServletContext());
    }

    private static boolean isAdminPath(String path) {
        return path.contains("/admin/") || path.equals("/components/_common/javascript/page_functions.js.jsp");
    }

    /** LIVE administration still validates its domain. Old WORK forms must not fall through to LIVE writes. */
    private static boolean requiresContextCheck(HttpServletRequest request, HttpSession session, Identity user, String path) {
        if (user != null && user.isAdmin() && isAdminPath(path)) return true;
        if (session != null && session.getAttribute(BranchSelection.SESSION_KEY) instanceof BranchSelection.Selected selected
                && selected.branchId() > 0) return true;
        return request.getHeader(BranchSelection.ID_HEADER) != null || request.getParameter("branchId") != null;
    }

    private static boolean allowWhenDisabled(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean preview = path.startsWith(BranchPreviewUrls.PREFIX);
        if (preview) {
            setPreviewHeaders(response);
            response.sendError(404);
            return false;
        }
        if (isStaleWrite(request, path) && !BranchProductionSection.publicApplicationPath(path)) {
            response.sendError(409, "Branches are disabled; sign in again before editing production");
            return false;
        }
        return true;
    }

    private static boolean isStaleWrite(HttpServletRequest request, String path) {
        if (path.equals("/logoff.do") || path.startsWith("/admin/logoff") || path.startsWith("/admin/logon/")) return false;
        String branchId = request.getParameter("branchId");
        boolean frameContext = branchId != null && ("true".equals(request.getParameter("inlineEditorAdmin"))
            || path.startsWith("/apps/news/admin/") || path.startsWith("/admin/v9/webpages/component/"));
        String method = request.getMethod();
        if (!frameContext && ("GET".equals(method) || "HEAD".equals(method)) && !path.startsWith("/admin/rest/")
                && !path.equals("/XhrFileUpload") && !Strings.CI.endsWithAny(path, ".jsp", ".action", ".do")) return false;

        String header = request.getHeader(BranchSelection.ID_HEADER);
        if ((frameContext && !"0".equals(branchId)) || (header != null && !"0".equals(header))) return true;
        HttpSession session = request.getSession(false);
        return session != null && session.getAttribute(BranchSelection.SESSION_KEY) instanceof BranchSelection.Selected selected
            && selected.branchId() > 0;
    }

    private static void setPreviewHeaders(HttpServletResponse response) {
        response.setHeader("Cache-Control", "private, no-store, max-age=0");
        response.setHeader("X-Robots-Tag", "noindex, nofollow, noarchive");
    }

    private static void showProductionDialog(HttpServletRequest request, HttpServletResponse response, BranchContext selection)
            throws ServletException, IOException {
        request.setAttribute("productionBranchName", BranchSelection.requireBranch(selection.branchId(), selection.domainName()).getName());
        request.setAttribute("productionSelection", selection);
        response.setHeader("Cache-Control", "private, no-store");
        response.setHeader("Referrer-Policy", "same-origin");
        request.getRequestDispatcher("/WEB-INF/branch-production.jsp").forward(request, response);
    }

    private static boolean isDocumentNavigation(HttpServletRequest request) {
        return "GET".equals(request.getMethod()) && isHtmlDocument(request);
    }

    private static boolean isHtmlDocument(HttpServletRequest request) {
        String destination = request.getHeader("Sec-Fetch-Dest");
        if (destination != null) return "document".equals(destination);
        String accept = request.getHeader("Accept");
        return request.getHeader("X-Requested-With") == null && accept != null && accept.contains("text/html");
    }

    private static boolean isPublicPageLink(String path, HttpServletRequest request) {
        if (!"/showdoc.do".equals(path) || !Set.of("GET", "HEAD").contains(request.getMethod())) return false;
        String[] ids = request.getParameterValues("docid");
        return request.getParameterMap().size() == 1 && ids != null && ids.length == 1 && ids[0].matches("[1-9][0-9]*");
    }

    /** The ordinary Page Builder frame reads WORK; it never falls through to a production frame. */
    private void inlineEditor(HttpServletRequest request,HttpServletResponse response,FilterChain chain,String path) throws IOException,ServletException {
        RequestBean bean=SetCharacterEncodingFilter.getCurrentRequestBean();
        String oldDomain=bean==null?null:bean.getDomain();
        Object oldPreview=request.getAttribute("isPreview");
        setPreviewHeaders(response);
        try {
            Identity user=access.requireUser(request);
            String domain=access.requireDomain(request,user);
            BranchContext selected=BranchSelection.selected(request,user,domain);
            try { BranchContexts.requireSameSelection(selected,Long.parseLong(request.getParameter("branchId")),request.getParameter("branchDomain")); }
            catch(RuntimeException ex) { response.sendError(409,"Branch context changed; reload the editor"); return; }
            if (!selected.isBranch() || !Set.of("GET","HEAD").contains(request.getMethod()) || !BranchPreviewUrls.allowed(path)) { response.sendError(409); return; }
            if (request.getParameter("historyid")!=null || request.getParameter("historyId")!=null || request.getParameter("forward")!=null) { response.sendError(409); return; }
            try(BranchContexts.Scope ignored=BranchContexts.open(request,selected)) {
                if(bean!=null) bean.setDomain(domain);
                var doc=BranchView.current().document(BranchView.current().docIdFromUrl(path),false);
                if(doc==null) {response.sendError(404);return;}
                if(!sk.iway.iwcm.editor.service.EditorService.hasPagePermission(user,doc)) {response.sendError(403);return;}
                request.setAttribute("isPreview",Boolean.TRUE);
                chain.doFilter(request,response);
            }
        } catch(ResponseStatusException ex) { response.sendError(ex.getStatusCode().value(),ex.getReason()); }
        finally {
            if(bean!=null) bean.setDomain(oldDomain);
            if(oldPreview==null) request.removeAttribute("isPreview");else request.setAttribute("isPreview",oldPreview);
        }
    }

    private static boolean supportedPost(String path) {
        return Set.of("/admin/rest/web-pages/editor","/admin/rest/groups/editor","/admin/rest/news/news-list/editor",
            "/admin/rest/media/editor","/admin/rest/web-pages/preview/","/admin/upload/chunk","/admin/upload/overwrite","/admin/upload/keepboth","/admin/upload/skipkey",
            "/admin/web-pages/upload/","/admin/elfinder-connector/",
            "/admin/v9/webpages/component/","/admin/rest/components","/admin/rest/branch-content/revert",
            "/admin/rest/web-pages/deletion-preview","/admin/rest/groups/deletion-preview","/admin/rest/web-pages/http-headers",
            "/admin/skins/webjet8/ckeditor/dist/plugins/webjetcomponents/component_preview.jsp").contains(path);
    }

    private static final class LogicalRequest extends HttpServletRequestWrapper {
        private final String path;
        LogicalRequest(HttpServletRequest request,String path){super(request);this.path=path;}
        @Override public String getRequestURI(){return getDispatcherType()==DispatcherType.REQUEST?getContextPath()+path:super.getRequestURI();}
        @Override public String getServletPath(){return getDispatcherType()==DispatcherType.REQUEST?path:super.getServletPath();}
        @Override public String getPathInfo(){return getDispatcherType()==DispatcherType.REQUEST?null:super.getPathInfo();}
        @Override public StringBuffer getRequestURL(){
            if(getDispatcherType()!=DispatcherType.REQUEST)return super.getRequestURL();
            StringBuffer url=new StringBuffer(getScheme()+"://"+getServerName());if(getServerPort()!=80&&getServerPort()!=443)url.append(':').append(getServerPort());return url.append(getRequestURI());
        }
        @Override public long getDateHeader(String name){return name.equalsIgnoreCase("If-Modified-Since")?-1:super.getDateHeader(name);}
        @Override public String getHeader(String name){return name.equalsIgnoreCase("If-None-Match")||name.equalsIgnoreCase("If-Modified-Since")?null:super.getHeader(name);}
    }
}
