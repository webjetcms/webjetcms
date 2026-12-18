package sk.iway.iwcm.doc;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;

import jakarta.persistence.Column;
import jakarta.persistence.Persistence;
import jakarta.persistence.criteria.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import jakarta.servlet.jsp.JspFactory;

import org.apache.jasper.runtime.JspFactoryImpl;
import org.apache.jasper.servlet.JasperInitializer;
import org.apache.jasper.servlet.JspServlet;
import org.apache.tomcat.SimpleInstanceManager;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.mockito.Mockito;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.*;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.database.ComplexQuery;
import sk.iway.iwcm.database.JpaDB;
import sk.iway.iwcm.database.Mapper;
import sk.iway.iwcm.editor.EditorDB;
import sk.iway.iwcm.editor.approve.ApproveController;
import sk.iway.iwcm.editor.approve.ApproveService;
import sk.iway.iwcm.editor.service.EditorService;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.adminlog.AuditEntityListener;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Actual comparison JSP dispatch and ShowDoc denial, with dummy loaders and bounded render adapters. */
class HistoryCompareSecurityTest {
    @TempDir java.nio.file.Path scratch;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final Map<Integer, DocDetails> pages = new TreeMap<>(), history = new TreeMap<>();
    private final Map<Integer, Map<String, Object>> rows = new TreeMap<>(), pageRows = new TreeMap<>();
    private final Map<Integer, GroupDetails> folders = new TreeMap<>();
    private final Map<Integer, Integer> masters = new TreeMap<>();
    private final Map<Integer, List<MultigroupMapping>> slaves = new TreeMap<>();
    private final List<String> renderInputs = new ArrayList<>();
    private final List<String> effects = new ArrayList<>();
    private final Set<Integer> protectedPages = new HashSet<>();
    private Identity actor;
    private MockServletContext web;
    private MockHttpSession session;
    private JspServlet jsp;
    private JspFactory previousFactory;
    private java.nio.file.Path fs;
    private DocHistoryRepository repository;
    private boolean permitB;
    private boolean expectRendererBoundary;
    private static final class RendererBoundary extends AssertionError { }
    private int selectedDomain;
    private Prop prop;
    private static final List<String> JSPS = List.of("approve.jsp", "doc_compare.jsp", "doc_diff.jsp",
        "doc_compare_top.jsp", "doc_attr_diff.jsp", "approve_form.jsp", "approve_form_delete.jsp", "approve_delete.jsp");

    private static AssertionError forbidden(Object call) { return new AssertionError("Unexpected bootstrap or mutation: " + call); }
    private <T extends AutoCloseable> T keep(T mock) { isolation.add(mock); return mock; }
    private <T> void block(Class<T> type) { keep(mockStatic(type, call -> { throw forbidden(call.getMethod()); })); }

    @BeforeEach void setup(TestInfo test) throws Exception {
        // First WebJET operation, before default pools, factory creation and Jasper/container bootstrap.
        previousFactory = JspFactory.getDefaultFactory();
        block(DBPool.class);
        if (System.getProperty("webjet.f079.baseline") != null) {
            assertEquals("refusesForeignPairAndDirectForeignTarget", test.getTestMethod().orElseThrow().getName(),
                "Baseline is restricted to content/response-intercepted refusal scenarios");
        }
        block(Persistence.class);
        keep(mockStatic(JpaTools.class, call -> {
            if (Set.of("in", "notIn", "membership").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(mockConstruction(JpaDB.class, (mock, context) -> { throw forbidden("JpaDB"); }));
        keep(mockConstruction(AuditEntityListener.class, (mock, context) -> { throw forbidden("audit listener"); }));
        keep(mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getString" -> "webpagesFunctionsPerms".equals(call.getArgument(0)) ? "admin|editableGroupsNotEmpty" : "";
            case "getBoolean" -> "adminCheckUserGroups".equals(call.getArgument(0));
            case "getInstallName" -> "f079-dummy";
            case "getArray" -> new String[0];
            case "getInt" -> 0;
            case "getServletContext" -> web;
            default -> throw forbidden(call.getMethod());
        }));
        keep(mockStatic(InitServlet.class, call -> {
            if (Set.of("isTypeCloud", "isWebjetInitialized").contains(call.getMethod().getName())) return false;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(UsersDB.class, call -> {
            if (Set.of("getCurrentUser", "checkUserPerms").contains(call.getMethod().getName())) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        Modules modules = mock(Modules.class, call -> {
            if (Set.of("isAvailable", "isAllowedForDomain").contains(call.getMethod().getName())) return true;
            throw forbidden(call.getMethod());
        });
        keep(mockStatic(Modules.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return modules;
            throw forbidden(call.getMethod());
        }));
        GroupsDB groups = mock(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getGroup" -> folders.get((Integer) call.getArgument(0));
            case "isInTrash" -> folders.get((Integer) call.getArgument(0)).getFullPath().contains("/System/Trash");
            case "getParents" -> "";
            default -> throw forbidden(call.getMethod());
        });
        keep(mockStatic(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> groups;
            case "isGroupEditable" -> call.callRealMethod();
            default -> throw forbidden(call.getMethod());
        }));
        DocDB docs = mock(DocDB.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("getDoc")) {
                int id = call.getArgument(0);
                int revision = call.getArguments().length > 1 ? call.getArgument(1) : -1;
                if (revision > 0) return history.get(revision);
                return pages.get(id);
            }
            if (method.equals("getBasicDocDetails")) return pages.get((Integer) call.getArgument(0));
            if (method.equals("getDomain")) return "dummy.invalid";
            throw forbidden(call.getMethod());
        });
        keep(mockStatic(DocDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> docs;
            case "canAccess" -> call.callRealMethod();
            default -> throw forbidden(call.getMethod());
        }));
        UserGroupsDB publicGroups = mock(UserGroupsDB.class);
        UserGroupDetails protectedGroup = mock(UserGroupDetails.class);
        when(protectedGroup.getUserGroupType()).thenReturn(UserGroupDetails.TYPE_PERMS);
        when(publicGroups.getUserGroup(999)).thenReturn(protectedGroup);
        keep(mockStatic(UserGroupsDB.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return publicGroups;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(MultigroupMappingDB.class, call -> switch (call.getMethod().getName()) {
            case "getMasterDocId" -> masters.getOrDefault((Integer) call.getArgument(0), 0);
            case "getSlaveMappings" -> slaves.getOrDefault((Integer) call.getArgument(0), List.of());
            default -> throw forbidden(call.getMethod());
        }));
        keep(mockStatic(EditorService.class, call -> {
            if (call.getMethod().getName().equals("hasPagePermission")) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        block(EditorDB.class);
        repository = mock(DocHistoryRepository.class, call -> {
            if (call.getMethod().getName().equals("findOne")) return assigned(call.getArgument(0));
            if (call.getMethod().getName().equals("existsByIdAndDocId")) {
                var row = rows.get(call.<Long>getArgument(0).intValue());
                return row != null && row.get("docId").equals(call.getArgument(1));
            }
            throw forbidden(call.getMethod());
        });
        keep(mockStatic(Tools.class, call -> {
            if (call.getMethod().getName().equals("getSpringBean")) {
                assertEquals("docHistoryRepository", call.getArgument(0));
                return repository;
            }
            if (call.getMethod().getName().equals("insertJQuery")) return null;
            return call.callRealMethod();
        }));
        // Production assignment specification/mapper run against detached dummy Criteria/SELECT rows.
        keep(mockStatic(CloudToolsForCore.class, call -> {
            if (call.getMethod().getName().equals("getDomainId")) return selectedDomain;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(GroupsTreeService.class, call -> {
            if (call.getMethod().getName().equals("getTrashDirPath")) return "/System/Trash";
            throw forbidden(call.getMethod());
        }));
        keep(mockConstruction(ComplexQuery.class, (mock, context) -> {
            doAnswer(call -> {
                assertEquals("SELECT group_id, doc_id, history_id FROM documents_history WHERE awaiting_approve LIKE ?",
                    mockingDetails(mock).getInvocations().stream().filter(i -> i.getMethod().getName().equals("setSql")).findFirst().orElseThrow().getArgument(0));
                Mapper<?> mapper = call.getArgument(0);
                for (var row : rows.values()) {
                    if (!Objects.toString(row.get("awaitingApprove"), "").contains(","+actor.getUserId()+",")) continue;
                    java.sql.ResultSet rs = mock(java.sql.ResultSet.class);
                    when(rs.getInt(anyString())).thenAnswer(v -> switch (v.<String>getArgument(0)) {
                        case "group_id" -> row.get("groupId"); case "doc_id" -> row.get("docId"); case "history_id" -> row.get("historyId");
                        default -> throw forbidden(v.getArgument(0));
                    });
                    mapper.map(rs);
                }
                return List.of();
            }).when(mock).list(any(Mapper.class));
        }));
        prop = mock(Prop.class, call -> {
            if (call.getMethod().getName().equals("getText")) return call.getArgument(0);
            throw forbidden(call.getMethod());
        });
        keep(mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return prop;
            if (call.getMethod().getName().equals("getLng")) return "sk";
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(sk.iway.iwcm.admin.layout.LayoutService.class, call -> {
            if (call.getMethod().getName().equals("getUserLocale")) return Locale.US;
            throw forbidden(call.getMethod());
        }));
        block(PropDB.class); block(ConfDB.class); block(Cache.class);
        keep(mockStatic(TemplatesDB.class, call -> {
            if (expectRendererBoundary && call.getMethod().getName().equals("getInstance")) throw new RendererBoundary();
            throw forbidden(call.getMethod());
        }));
        block(FileIndexer.class); block(FileIndexerTools.class); block(WebjetEventPublisher.class);
        block(SendMail.class); block(Adminlog.class); block(FileTools.class); block(IwcmFsDB.class);
        keep(mockStatic(Logger.class, call -> {
            if (call.getMethod().getName().equals("debug")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(mockStatic(PathFilter.class, call -> {
            if (call.getMethod().getName().equals("setNoCacheHeaders")) return null;
            throw forbidden(call.getMethod());
        }));
        // Render adapter captures exact diff inputs, without entering attribute/template repositories.
        keep(mockStatic(ApproveService.class, call -> {
            if (!call.getMethod().getName().equals("getDiff")) throw forbidden(call.getMethod());
            DocDetails h = call.getArgument(0), live = call.getArgument(1);
            String value = "attributes:"+h.getDocId()+":"+h.getTitle()+":"+(live == null ? "new" : live.getDocId());
            renderInputs.add(value);
            return new StringBuilder(value);
        }));
        keep(mockStatic(DocTools.class, call -> {
            if (call.getMethod().getName().equals("testXss")) return call.callRealMethod();
            if (call.getMethod().getName().equals("getHtmlDiff")) {
                renderInputs.add("diff:"+call.getArgument(0)+":"+call.getArgument(1));
                return "diff:"+call.getArgument(0)+":"+call.getArgument(1);
            }
            throw forbidden(call.getMethod());
        }));
        actor = new Identity(); actor.setUserId(42); actor.setValid(true); actor.setAdmin(true);
        actor.setEditableGroups("10"); actor.setDisabledItemsTable(new TreeMap<>());
        page(1, 10); page(2, 20); page(3, 30);
        revision(101, 1, 10, ",84,"); revision(202, 2, 20, ",84,"); revision(303, 3, 30, ",142,420,");
        fs = Files.createDirectory(scratch.resolve("fs"));
        Files.createDirectories(fs.resolve("unrelated/empty"));
        Files.write(fs.resolve("a.bin"), new byte[]{0, 1, -1}); Files.write(fs.resolve("b.bin"), new byte[]{-128, 7, 0});
        Files.writeString(fs.resolve("unrelated/keep.txt"), "unrelated sentinel");
        web = new MockServletContext();
        session = new MockHttpSession(web); session.setAttribute(Constants.USER_KEY, actor);
        session.setAttribute("license_checked", "true");
    }

    private void page(int id, int group) {
        Map<String,Object> state = columns(DocDetails.class,id); state.put("docId", id); state.put("groupId", group);
        state.put("data", "MARKER_"+id+"_body"); state.put("title", "MARKER_"+id+"_metadata");
        state.put("dateCreated", 0L); state.put("historyApprovedBy", 0); state.put("historyDisapprovedBy", 0);
        pageRows.put(id,state);
        pages.put(id, detail(state, false));
        folders.put(group, mock(GroupDetails.class, call -> switch(call.getMethod().getName()) {
            case "getGroupId" -> group;
            case "getDomainName" -> "dummy-"+group+".invalid";
            case "getFullPath" -> "/Dummy/"+group;
            case "getPasswordProtected" -> "";
            default -> throw forbidden(call.getMethod());
        }));
    }

    private void revision(int id, int page, int group, String assignment) {
        Map<String,Object> state = columns(DocHistory.class,id);
        state.put("docId", page); state.put("historyId", id); state.put("id", (long)id); state.put("groupId", group);
        state.put("awaitingApprove", assignment); state.put("title", "MARKER_"+page+"_metadata");
        state.put("data", "MARKER_"+page+"_body"); state.put("dateCreated", 123456789L+id*10000);
        state.put("historyApprovedBy", 0); state.put("historyDisapprovedBy", 0);
        rows.put(id, state); history.put(id, detail(state, true));
    }

    private Map<String,Object> columns(Class<?> model, int id) {
        Map<String,Object> state = new TreeMap<>();
        for (Class<?> type = model; type != Object.class; type = type.getSuperclass()) {
            for (var field : type.getDeclaredFields()) {
                if (!field.isAnnotationPresent(Column.class)) continue;
                Class<?> t = field.getType();
                Object value = t == String.class ? id+":"+field.getName() : t == int.class || t == Integer.class ? id+9
                    : t == long.class || t == Long.class ? (long)id+9 : t == boolean.class || t == Boolean.class ? false
                    : t == Date.class ? new Date(123456789L+id) : null;
                state.put(field.getName(), value);
            }
        }
        return state;
    }

    private DocDetails detail(Map<String,Object> state, boolean historical) {
        return mock(DocDetails.class, call -> {
            String name = call.getMethod().getName(); int page = (int)state.get("docId");
            if (name.equals("getDocId")) return page;
            if (name.equals("getGroupId")) return state.get("groupId");
            if (name.equals("getPasswordProtected")) return protectedPages.contains(page) ? "999" : "";
            if (name.equals("getHistoryId")) return state.getOrDefault("historyId", -1);
            if (historical && page == 2 && !permitB) fail("Unauthorized content entry: H_B before " + name);
            if (name.equals("getGroup")) return folders.get(state.get("groupId"));
            if (name.equals("getAuthorName")) return state.getOrDefault("authorName", "MARKER_"+page+"_author");
            if (name.equals("getAuthorEmail")) return state.getOrDefault("authorEmail", "MARKER_"+page+"@dummy.invalid");
            if (name.equals("getTitle")) return state.get("title");
            if (name.equals("getData")) return state.get("data");
            if (name.startsWith("get")) {
                String property = Character.toLowerCase(name.charAt(3))+name.substring(4);
                if (state.containsKey(property)) return state.get(property);
                if (call.getMethod().getReturnType() == String.class) return "";
                return Mockito.RETURNS_DEFAULTS.answer(call);
            }
            if (name.startsWith("is")) return false;
            effects.add(name); throw forbidden(name);
        });
    }

    private void setupJasper() throws Exception {
        java.nio.file.Path root = Files.createDirectory(scratch.resolve("web")), source = java.nio.file.Path.of("src/main/webapp");
        List<String> names = new ArrayList<>(JSPS.stream().map(n -> "admin/"+n).toList());
        names.addAll(List.of("WEB-INF/iwcm.tld", "WEB-INF/iway.tld", "WEB-INF/displaytag.tld"));
        for (String name : names) {
            var target = root.resolve(name); Files.createDirectories(target.getParent());
            String baseline = System.getProperty("webjet.f079.baseline");
            Files.copy(baseline != null && name.endsWith(".jsp")
                ? java.nio.file.Path.of(baseline).resolve(name) : source.resolve(name), target);
        }
        // Shared layout is an explicit adapter; the comparison JSPs and their guards are unmodified.
        var layout = root.resolve("admin/skins/webjet8"); Files.createDirectories(layout);
        Files.writeString(layout.resolve("layout_top_iframe.jsp"), "<%@ page import=\"sk.iway.iwcm.i18n.Prop\" %><% Prop prop = Prop.getInstance(request); %>");
        Files.writeString(layout.resolve("layout_bottom_iframe.jsp"), "");
        copyTaglib("META-INF/stripes.tld", root.resolve("WEB-INF/stripes.tld"));
        copyTaglib("META-INF/c.tld", root.resolve("WEB-INF/c.tld"));
        web = new MockServletContext(root.toUri().toString(), new DefaultResourceLoader()) {
            @Override public jakarta.servlet.descriptor.JspConfigDescriptor getJspConfigDescriptor() {
                return new jakarta.servlet.descriptor.JspConfigDescriptor() {
                    public Collection<jakarta.servlet.descriptor.JspPropertyGroupDescriptor> getJspPropertyGroups() { return List.of(); }
                    public Collection<jakarta.servlet.descriptor.TaglibDescriptor> getTaglibs() {
                        return List.of(taglib("http://stripes.sourceforge.net/stripes.tld", "/WEB-INF/stripes.tld"),
                            taglib("http://java.sun.com/jsp/jstl/core", "/WEB-INF/c.tld"));
                    }
                };
            }
            @Override public RequestDispatcher getRequestDispatcher(String path) {
                return new RequestDispatcher() {
                    public void forward(ServletRequest req, ServletResponse res) { throw forbidden("forward:"+path); }
                    public void include(ServletRequest req, ServletResponse res) throws ServletException, IOException {
                        renderInputs.add("include:"+path);
                        MockHttpServletRequest child = request(path, Map.of());
                        Collections.list(req.getParameterNames()).forEach(n -> { if (child.getParameter(n) == null) child.setParameter(n, req.getParameterValues(n)); });
                        Collections.list(req.getAttributeNames()).forEach(n -> child.setAttribute(n, req.getAttribute(n)));
                        if (path.startsWith("/showdoc.do?")) {
                            int d = Integer.parseInt(child.getParameter("docid")), h = Integer.parseInt(child.getParameter("historyid"));
                            DocDetails doc = h > 0 ? (System.getProperty("webjet.f079.baseline") == null
                                ? HistoryAccess.getHistory(d, h, actor) : history.get(h)) : pages.get(d);
                            assertNotNull(doc, "Render adapter must receive authorized IDs");
                            res.getWriter().write(doc.getData());
                        } else { jsp.service(child, res); }
                    }
                };
            }
        };
        web.setAttribute(ServletContext.TEMPDIR, Files.createDirectory(scratch.resolve("jasper")).toFile());
        web.setAttribute("org.apache.tomcat.InstanceManager", new SimpleInstanceManager());
        StandardJarScanner scanner = new StandardJarScanner(); scanner.setScanClassPath(false);
        web.setAttribute("org.apache.tomcat.JarScanner", scanner);
        JspFactory.setDefaultFactory(new JspFactoryImpl());
        new JasperInitializer().onStartup(Set.of(), web);
        MockServletConfig config = new MockServletConfig(web, "jsp");
        config.addInitParameter("classpath", System.getProperty("webjet.f079.classpath", System.getProperty("java.class.path")));
        config.addInitParameter("compilerSourceVM", "17"); config.addInitParameter("compilerTargetVM", "17");
        jsp = new JspServlet(); jsp.init(config);
    }
    private void copyTaglib(String name, java.nio.file.Path target) throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(name)) { assertNotNull(in); Files.copy(in, target); }
    }
    private static jakarta.servlet.descriptor.TaglibDescriptor taglib(String uri, String location) {
        return new jakarta.servlet.descriptor.TaglibDescriptor() {
            public String getTaglibURI() { return uri; } public String getTaglibLocation() { return location; }
        };
    }
    private MockHttpServletRequest request(String path, Map<String,String> params) {
        MockHttpServletRequest req = new MockHttpServletRequest(web) {
            @Override public RequestDispatcher getRequestDispatcher(String path) { return web.getRequestDispatcher(path); }
        }; req.setSession(session); req.setMethod("GET");
        String[] parts = path.split("\\?", 2); req.setServletPath(parts[0]); req.setRequestURI(parts[0]);
        if (parts.length > 1) for (String item : parts[1].split("&")) { String[] p = item.split("=", 2); req.setParameter(p[0], p.length > 1 ? p[1] : ""); }
        params.forEach(req::setParameter); return req;
    }
    private Map<String,String> disk() throws Exception {
        Map<String,String> result = new TreeMap<>();
        try (var paths = Files.walk(fs)) {
            for (var path : paths.toList()) {
                assertFalse(Files.isSymbolicLink(path));
                result.put(fs.relativize(path).toString(), Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) ? "directory"
                    : "file:"+Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
            }
        }
        return result;
    }
    private Map<Integer,String> snapshot() {
        Map<Integer,String> result = new TreeMap<>(); rows.forEach((id,row) -> result.put(id,row.toString()));
        pageRows.forEach((id,row) -> result.put(-id,row.toString())); return result;
    }
    private MockHttpServletResponse dispatch(String endpoint, Map<String,String> params) throws Exception {
        if (!endpoint.equals("showdoc.do") && jsp == null) setupJasper();
        var before = snapshot(); var files = disk(); renderInputs.clear(); effects.clear();
        var res = new MockHttpServletResponse() {
            private PrintWriter guarded;
            @Override public PrintWriter getWriter() throws UnsupportedEncodingException {
                if (guarded == null) {
                    PrintWriter target = super.getWriter();
                    guarded = new PrintWriter(new Writer() {
                        private final StringBuilder seen = new StringBuilder();
                        @Override public void write(char[] value, int off, int len) {
                            String next = seen.toString()+new String(value,off,len);
                            // Baseline control stops before handing a forbidden body or frame URL to the response.
                            if (!permitB && (next.contains("MARKER_2") || next.contains("historyid=202") || next.contains("value=\"202\"")))
                                fail("Unauthorized response entry: H_B");
                            seen.append(value,off,len); target.write(value,off,len);
                        }
                        @Override public void flush() { target.flush(); }
                        @Override public void close() { target.close(); }
                    });
                }
                return guarded;
            }
        };
        try {
            var req = request("/admin/"+endpoint, params);
            if (endpoint.equals("showdoc.do")) { req.setServletPath("/showdoc.do"); new ShowDoc().service(req, res); }
            else jsp.service(req, res);
            assertNull(res.getRedirectedUrl()); assertNull(res.getForwardedUrl()); assertTrue(effects.isEmpty());
            return res;
        } finally {
            assertEquals(before, snapshot(), "Every column of every dummy history row must remain");
            assertEquals(files, disk(), "Every sentinel path, type and byte must remain");
        }
    }
    private void denied(String endpoint, Map<String,String> params) throws Exception {
        Map<String,Object> sessionBefore = new TreeMap<>();
        Collections.list(session.getAttributeNames()).forEach(n -> sessionBefore.put(n,session.getAttribute(n)));
        var res = dispatch(endpoint, params);
        Map<String,Object> sessionAfter = new TreeMap<>();
        Collections.list(session.getAttributeNames()).forEach(n -> sessionAfter.put(n,session.getAttribute(n)));
        assertEquals(sessionBefore,sessionAfter,"Refusal must not select a preview domain or planned media");
        assertEquals(403, res.getStatus());
        String message = switch (endpoint) {
            case "approve_delete.jsp" -> "approve.del.history_unavailable";
            case "approve.jsp" -> "approve.allready_approved";
            default -> "";
        };
        assertEquals(message, res.getContentAsString().strip());
        assertEquals(List.of(), renderInputs); assertEquals(List.of(), res.getIncludedUrls());
    }
    private void allowed(String endpoint, int page, int revision) throws Exception {
        permitB = (int)rows.get(revision).get("docId") == 2;
        var res = dispatch(endpoint, Map.of("docid", ""+page, "historyid", ""+revision));
        assertEquals(200, res.getStatus());
        String body = res.getContentAsString();
        if (page != 2) assertFalse(body.contains("MARKER_2"));
        if (endpoint.equals("approve.jsp") || endpoint.equals("doc_compare.jsp")) {
            assertTrue(body.contains("/showdoc.do?docid="+page+"&historyid="+revision+"&NO_WJTOOLBAR=true"), body);
            assertTrue(body.contains("/admin/doc_attr_diff.jsp?docid="+page+"&historyid="+revision+"&new=false"));
            if (endpoint.equals("approve.jsp")) assertTrue(body.contains("/admin/approve_form.jsp?docid="+page+"&historyid="+revision));
        } else if (endpoint.equals("approve_delete.jsp")) {
            assertTrue(body.contains("/admin/doc_compare_top.jsp?textKey=editor.delete.deletePage&docid="+page+"&historyid="+revision+"&actual=true"));
            assertTrue(body.contains("/showdoc.do?docid="+page+"&NO_WJTOOLBAR=true"));
            assertFalse(body.contains("lasthid"));
        } else if (endpoint.equals("doc_diff.jsp")) {
            assertEquals(List.of("include:/showdoc.do?docid="+page+"&historyid=-1&NO_WJTOOLBAR=true",
                "include:/showdoc.do?docid="+page+"&historyid="+revision+"&NO_WJTOOLBAR=true",
                "diff:MARKER_"+page+"_body:MARKER_"+page+"_body"), renderInputs);
            assertTrue(body.stripLeading().startsWith("diff:MARKER_"+page+"_body:MARKER_"+page+"_body"), body);
        } else if (endpoint.equals("doc_compare_top.jsp")) assertTrue(body.contains("MARKER_"+page+"_author"));
        else if (endpoint.equals("doc_attr_diff.jsp")) {
            assertEquals(List.of("attributes:"+page+":MARKER_"+page+"_metadata:"+page), renderInputs);
        } else {
            assertTrue(body.contains("name=\"historyid\" value=\""+revision+"\""));
            assertTrue(body.contains("name=\"docid\" value=\""+page+"\""));
        }
    }

    @ParameterizedTest @ValueSource(strings={"approve.jsp","doc_compare.jsp","doc_diff.jsp","doc_compare_top.jsp","doc_attr_diff.jsp","approve_form.jsp","approve_form_delete.jsp","approve_delete.jsp","showdoc.do"})
    void refusesForeignPairAndDirectForeignTarget(String endpoint) throws Exception {
        denied(endpoint, Map.of("docid","1","historyid","202"));
        denied(endpoint, Map.of("docid","2","historyid","202","groupId","10","isApprove","true"));
    }
    @ParameterizedTest @ValueSource(strings={"approve.jsp","doc_compare.jsp","doc_diff.jsp","doc_compare_top.jsp","doc_attr_diff.jsp","approve_form.jsp","approve_form_delete.jsp","approve_delete.jsp"})
    void refusesMissingHistoryAndForgedPageContext(String endpoint) throws Exception {
        for (var p : List.of(Map.<String,String>of(), Map.of("docid","1"), Map.of("docid","1","historyid","999"),
            Map.of("docid","1","historyid","invalid"), Map.of("docid","999","historyid","101"), Map.of("historyid","101"))) denied(endpoint,p);
    }
    @ParameterizedTest @ValueSource(strings={"approve.jsp","doc_compare.jsp","doc_diff.jsp","doc_compare_top.jsp","doc_attr_diff.jsp","approve_form.jsp","approve_form_delete.jsp","approve_delete.jsp"})
    void permitsOwnHistory(String endpoint) throws Exception { allowed(endpoint,1,101); }
    @Test void preservesGlobalExplicitPageAndSharedMasterScope() throws Exception {
        actor.setEditableGroups(""); allowed("doc_compare.jsp",2,202);
        actor.setEditableGroups("10"); actor.setEditablePages("2"); allowed("doc_diff.jsp",2,202);
        actor.setEditablePages(""); page(4,10); masters.put(4,2);
        allowed("doc_compare.jsp",4,202);
        MultigroupMapping mapping = mock(MultigroupMapping.class); when(mapping.getDocId()).thenReturn(4);
        slaves.put(2,List.of(mapping)); allowed("doc_diff.jsp",2,202);
        denied("doc_compare.jsp",Map.of("docid","4","historyid","303"));
    }
    @Test void explicitSlaveGrantAllowsMasterHistory() throws Exception {
        page(4,40); masters.put(4,2); actor.setEditablePages("4"); allowed("doc_compare.jsp",4,202);
    }
    @Test void assignmentReadNeedsNeitherFolderNorPageSaveAndUsesCurrentAssignment() throws Exception {
        actor.setEditableGroups("77"); actor.getDisabledItemsTable().put("pageSave","disabled");
        rows.get(101).put("awaitingApprove",",84,42,142,");
        for (String endpoint : JSPS) allowed(endpoint,1,101);
        rows.get(101).put("awaitingApprove",",142,420,"); denied("doc_diff.jsp",Map.of("docid","1","historyid","101"));
        rows.get(101).put("awaitingApprove",null); denied("approve.jsp",Map.of("docid","1","historyid","101"));
    }
    @Test void assignmentRetainsHistoricalDomainAndTrashPolicy() throws Exception {
        actor.setEditableGroups("77"); rows.get(101).put("awaitingApprove",",42,");
        selectedDomain=20; denied("doc_diff.jsp",Map.of("docid","1","historyid","101"));
        selectedDomain=10; allowed("doc_diff.jsp",1,101);
        when(folders.get(10).getFullPath()).thenReturn("/System/Trash/Deleted");
        denied("doc_diff.jsp",Map.of("docid","1","historyid","101"));
    }

    @ParameterizedTest @ValueSource(strings = {"approve_form.jsp", "approve_form_delete.jsp"})
    void authorizedReaderSeesTrashMessageWithoutApprovalControls(String endpoint) throws Exception {
        when(folders.get(10).getFullPath()).thenReturn("/System/Trash/Deleted");
        var response = dispatch(endpoint, Map.of("docid", "1", "historyid", "101"));
        assertEquals(200, response.getStatus());
        assertTrue(response.getContentAsString().contains("webpage.is_in_trash"));
        assertFalse(response.getContentAsString().contains("<form "));
    }
    @Test void realPublicAccessGroupDenialAppliesToEditorAndAssignedApprover() throws Exception {
        protectedPages.add(1); denied("doc_diff.jsp",Map.of("docid","1","historyid","101"));
        actor.setEditableGroups("77"); rows.get(101).put("awaitingApprove",",42,");
        denied("approve.jsp",Map.of("docid","1","historyid","101"));
        actor.setUserGroupsIds("999"); allowed("doc_diff.jsp",1,101);
    }
    @Test void rightsAndMissingLiveSourceAreRechecked() throws Exception {
        actor.setEditableGroups("77"); denied("doc_diff.jsp",Map.of("docid","1","historyid","101"));
        actor.setEditableGroups("10"); allowed("doc_diff.jsp",1,101);
        page(1,20); denied("doc_diff.jsp",Map.of("docid","1","historyid","101"));
        page(1,10); pages.remove(1); denied("doc_compare.jsp",Map.of("docid","1","historyid","101"));
        page(1,10); folders.remove(10); denied("doc_compare.jsp",Map.of("docid","1","historyid","101"));
    }
    @Test void showDocAuthorizesBeforeTemplateBootstrapOrEvents() throws Exception {
        // A deliberate renderer boundary, not a complete ShowDoc/template proof.
        expectRendererBoundary = true;
        assertThrows(RendererBoundary.class, () -> dispatch("showdoc.do",Map.of("docid","1","historyid","101")));
        actor.setEditableGroups("77"); actor.getDisabledItemsTable().put("pageSave","disabled");
        rows.get(101).put("awaitingApprove",",42,");
        assertThrows(RendererBoundary.class, () -> dispatch("showdoc.do",Map.of("docid","1","historyid","101")));
        rows.get(101).put("awaitingApprove",",142,");
        denied("showdoc.do",Map.of("docid","1","historyid","101"));
    }
    @Test void helperRejectsInvalidActorAndUnrelatedHistoryEvenForGlobalAdmin() {
        assertNull(HistoryAccess.getHistory(1,101,null)); actor.setValid(false); assertNull(HistoryAccess.getHistory(1,101,actor));
        actor.setValid(true); actor.setAdmin(false); assertNull(HistoryAccess.getHistory(1,101,actor));
        actor.setAdmin(true); actor.setEditableGroups(""); assertNull(HistoryAccess.getHistory(1,202,actor));
    }

    private void deletionFixture() {
        actor.setEditableGroups("77");
        actor.getDisabledItemsTable().put("pageSave", "disabled");
        rows.get(101).put("awaitingApprove", ",42,");
        rows.get(101).put("isDelete", true);
        revision(81, 1, 10, null);
    }

    @ParameterizedTest @ValueSource(strings={"81", "101"})
    void deletionEmailShowsTheLivePageForAnActiveRequest(String lastHistoryId) throws Exception {
        deletionFixture();
        var response = dispatch("approve_delete.jsp", Map.of("docid", "1", "historyid", "101", "lasthid", lastHistoryId));
        assertEquals(200, response.getStatus());
        String body = response.getContentAsString();
        assertTrue(body.contains("/showdoc.do?docid=1&NO_WJTOOLBAR=true"));
        assertTrue(body.contains("approve_form_delete.jsp?historyid=101&docid=1"));
        assertFalse(body.contains("historyid=81"));
        assertNull(HistoryAccess.getHistory(1, 81, actor));
    }

    @ParameterizedTest @ValueSource(strings={"81", "202"})
    void deletionEmailReportsWhenTheReferencedVersionIsMissingFromThePage(String lastHistoryId) throws Exception {
        deletionFixture();
        rows.remove(81);
        history.remove(81);
        var response = dispatch("approve_delete.jsp", Map.of("docid", "1", "historyid", "101", "lasthid", lastHistoryId));
        assertEquals(404, response.getStatus());
        assertEquals("approve.del.history_unavailable", response.getContentAsString().strip());
    }

    @Test void completedDeletionRequestDisplaysTheMessageWithoutTheForm() throws Exception {
        deletionFixture();
        rows.remove(101);
        history.remove(101);
        denied("approve_delete.jsp", Map.of("docid", "1", "historyid", "101", "lasthid", "81"));
    }

    @Test void masterAssignmentCannotAuthorizeTheLiveCopy() throws Exception {
        deletionFixture();
        page(4,40);
        masters.put(4,1);
        protectedPages.add(4);
        denied("doc_attr_diff.jsp",Map.of("docid","4","historyid","101"));
        denied("doc_compare_top.jsp",Map.of("docid","4","historyid","101","actual","true"));
        assertNull(HistoryAccess.getHistory(4,101,actor));
    }

    @Test void onlyTheComparisonFramesetOffersDiffControls() throws Exception {
        for (String key : List.of("editor.delete.deletePage","editor.compare.actual_version")) {
            var response = dispatch("doc_compare_top.jsp",Map.of("docid","1","historyid","101","actual","true","textKey",key));
            assertEquals(200,response.getStatus());
            boolean compare = key.equals("editor.compare.actual_version");
            assertEquals(compare,response.getContentAsString().contains("id=\"showChangesCb\""));
            assertEquals(compare,response.getContentAsString().contains("id=\"onlyBody\""));
        }
    }

    @Test void approvalFormCanRenderTheDecisionErrorAfterPost() throws Exception {
        var form = dispatch("approve_form.jsp", Map.of("docid","1","historyid","101"));
        Map<String,String> submitted = new HashMap<>();
        for (var input : Jsoup.parse(form.getContentAsString()).select("form input[type=hidden][name]")) {
            submitted.put(input.attr("name"), input.val());
        }
        var post = request("/admin/approve.struts", submitted);
        post.setMethod("POST");
        var editor = mock(EditorService.class);
        when(editor.approveDocAction()).thenAnswer(call -> {
            post.setAttribute("message", "Decision declined");
            return false;
        });
        String view = new ApproveController(editor).approveAction(submitted);
        post.setServletPath(view + ".jsp");
        var response = new MockHttpServletResponse();
        jsp.service(post, response);
        assertEquals(200, response.getStatus());
        assertTrue(response.getContentAsString().contains("Decision declined"));
    }

    @Test void slaveOwnHistoryAndMissingMasterAreHandledWithoutRewritingIdentity() throws Exception {
        page(4,10); masters.put(4,2); revision(404,4,10,",84,");
        allowed("doc_compare.jsp",4,404);
        permitB=true; assertEquals(2,HistoryAccess.getHistory(4,202,actor).getDocId());
        pages.remove(2); denied("doc_compare.jsp",Map.of("docid","4","historyid","202"));
    }
    @Test void missingShowDocHistoryAndPageContextStopBeforeRender() throws Exception {
        denied("showdoc.do",Map.of("docid","1","historyid","999"));
        denied("showdoc.do",Map.of("historyid","101"));
        denied("showdoc.do",Map.of("docid","999","historyid","101"));
    }

    @Test void editorReadPreservesScopeWithoutPageSave() throws Exception {
        actor.getDisabledItemsTable().put("pageSave","disabled");
        allowed("doc_diff.jsp",1,101);
    }

    @AfterEach void close() throws Exception {
        try {
            if (jsp != null) jsp.destroy();
        } finally {
            JspFactory.setDefaultFactory(previousFactory);
            for (int i=isolation.size()-1;i>=0;i--) isolation.get(i).close();
        }
    }

    private List<DocHistory> assignmentRows() {
        return rows.values().stream().map(row -> mock(DocHistory.class, call -> switch(call.getMethod().getName()) {
            case "getId" -> row.get("id"); case "getDocId" -> row.get("docId");
            case "getGroupId" -> row.get("groupId"); case "getHistoryId" -> row.get("historyId");
            case "getAwaitingApprove" -> row.get("awaitingApprove");
            default -> throw forbidden(call.getMethod());
        })).toList();
    }
    private Optional<DocHistory> assigned(Specification<DocHistory> spec) { return select(spec).stream().findFirst(); }
    @SuppressWarnings({"unchecked", "rawtypes"}) private List<DocHistory> select(Specification<DocHistory> spec) {
        Map<Object, Function<DocHistory, Object>> paths = new IdentityHashMap<>();
        Map<Predicate, java.util.function.Predicate<DocHistory>> conditions = new IdentityHashMap<>();
        Root<DocHistory> root = mock(Root.class);
        when(root.get(anyString())).thenAnswer(call -> {
            String field = call.getArgument(0); jakarta.persistence.criteria.Path path = mock(jakarta.persistence.criteria.Path.class);
            Function<DocHistory, Object> value = row -> switch (field) {
                case "id" -> row.getId(); case "docId" -> row.getDocId();
                case "groupId" -> row.getGroupId(); case "awaitingApprove" -> row.getAwaitingApprove();
                default -> throw new AssertionError("Unexpected field: "+field);
            };
            paths.put(path, value);
            when(path.getJavaType()).thenReturn(field.equals("id") ? Long.class : field.equals("awaitingApprove") ? String.class : Integer.class);
            when(path.in(anyCollection())).thenAnswer(in -> {
                Collection<?> values = new ArrayList<>(in.<Collection<?>>getArgument(0));
                return condition(conditions, row -> values.stream().anyMatch(item -> equal(value.apply(row), item)));
            });
            return path;
        });
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        when(builder.equal(any(Expression.class), any(Object.class))).thenAnswer(call -> condition(conditions,
            row -> equal(paths.get(call.getArgument(0)).apply(row), call.getArgument(1))));
        when(builder.isNotNull(any())).thenAnswer(call -> condition(conditions, row -> paths.get(call.getArgument(0)).apply(row) != null));
        when(builder.like(any(Expression.class), anyString())).thenAnswer(call -> condition(conditions, row -> {
            Object value = paths.get(call.getArgument(0)).apply(row);
            return value != null && value.toString().contains(call.<String>getArgument(1).replace("%", ""));
        }));
        when(builder.not(any(Expression.class))).thenAnswer(call -> condition(conditions, row -> !conditions.get(call.getArgument(0)).test(row)));
        when(builder.and(any(Predicate[].class))).thenAnswer(call -> {
            Predicate[] items = (Predicate[]) call.getRawArguments()[0];
            return condition(conditions, row -> Arrays.stream(items).allMatch(item -> conditions.get(item).test(row)));
        });
        when(builder.and(any(Expression.class), any(Expression.class))).thenAnswer(call -> condition(conditions,
            row -> conditions.get(call.getArgument(0)).test(row) && conditions.get(call.getArgument(1)).test(row)));
        Predicate predicate = spec.toPredicate(root, null, builder);
        return assignmentRows().stream().filter(conditions.get(predicate)).toList();
    }
    private static boolean equal(Object first, Object second) {
        return first instanceof Number a && second instanceof Number b ? a.longValue() == b.longValue() : Objects.equals(first, second);
    }
    private static Predicate condition(Map<Predicate, java.util.function.Predicate<DocHistory>> conditions,
            java.util.function.Predicate<DocHistory> test) {
        Predicate predicate = mock(Predicate.class); conditions.put(predicate, test); return predicate;
    }
}
