package sk.iway.iwcm.components.configuration;

import static org.junit.jupiter.api.Assertions.*;

import java.beans.XMLEncoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

import jakarta.persistence.Persistence;
import jakarta.servlet.ServletContext;
import jakarta.servlet.jsp.JspFactory;
import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.FileBean;
import org.apache.jasper.runtime.JspFactoryImpl;
import org.apache.jasper.servlet.JasperInitializer;
import org.apache.jasper.servlet.JspServlet;
import org.apache.tomcat.SimpleInstanceManager;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.*;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.database.JpaDB;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.stripes.SyncDirAction;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.ConfDetails;
import sk.iway.iwcm.system.ConfImportAction;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.adminlog.AuditEntityListener;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Real legacy JSP reads with an inert XML fixture, layout adapters and strict persistence isolation. */
class LegacyConfigurationReadSecurityTest {
    @TempDir static Path compiledPages;
    @TempDir Path scratch;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final List<ConfDetails> rows = new ArrayList<>();
    private final Map<String, String> runtime = new TreeMap<>();
    private final List<String> forbiddenCalls = new ArrayList<>();
    private Identity actor;
    private String prefix = "allowed.";
    private static JspServlet jsp;
    private static JspFactory previousFactory;
    private static MockServletContext web;
    private Path fs;
    private String uploadName;
    private Map<String, String> beforeFs;
    private List<List<Object>> beforeRows;
    private Map<String, String> beforeRuntime;

    private <T extends AutoCloseable> T keep(T item) { isolation.add(item); return item; }
    private AssertionError forbidden(Object call) {
        forbiddenCalls.add(call.toString());
        return new AssertionError("Forbidden bootstrap/mutation: " + call);
    }
    private <T> void block(Class<T> type) {
        keep(Mockito.mockStatic(type, call -> { throw forbidden(call.getMethod()); }));
    }

    @BeforeEach
    void setup() throws Exception {
        // First WebJET operation: no default pool, factory may precede this blocker.
        block(DBPool.class);
        block(JpaTools.class);
        block(Persistence.class);
        keep(Mockito.mockConstruction(JpaDB.class, (mock, context) -> { throw forbidden("JpaDB construction"); }));
        keep(Mockito.mockConstruction(AuditEntityListener.class, (mock, context) -> { throw forbidden("audit construction"); }));
        keep(Mockito.mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getStringExecuteMacro" -> {
                assertEquals("configEnabledKeys", call.getArgument(0));
                yield prefix;
            }
            case "getString" -> switch (call.getArgument(0, String.class)) {
                case "syncExportStorageDir" -> fs.toString();
                case "XMLDecoderAllowedClasses" -> "java.beans.XMLDecoder,java.util.ArrayList,sk.iway.iwcm.system.ConfDetails,java.util.Date";
                default -> "";
            };
            case "getBoolean" -> false;
            case "getInt" -> 0;
            case "getInstallName" -> "f104-dummy";
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(Tools.class, call -> switch (call.getMethod().getName()) {
            case "isEmpty", "isNotEmpty", "getIntValue", "getTokens", "getRequestParameter", "getRequestParameterUnsafe",
                 "getParamAttribute", "escapeHtml", "sessionGetAttribute", "replace", "join" -> call.callRealMethod();
            case "getRealPath" -> {
                // Older baseline JSPs open the fixture directly.
                assertEquals("/WEB-INF/tmp/" + uploadName, call.getArgument(0));
                yield scratch.resolve("inert.xml").toString();
            }
            case "getServerName" -> "f104.invalid";
            case "formatDateTimeSeconds" -> "dummy-date";
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(UsersDB.class, call -> {
            if (call.getMethod().getName().equals("getCurrentUser")) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(ConfDB.class, call -> switch (call.getMethod().getName()) {
            case "getConfig" -> {
                assertEquals(0, call.getArguments().length);
                yield rows;
            }
            case "filterConfDetailsByPerms", "canViewAllKeys", "isKeyVisibleToUser" -> call.callRealMethod();
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(SyncDirAction.class, call -> {
            if (call.getMethod().getName().equals("checkXmlForAttack")) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(Encoding.class, call -> {
            assertEquals("setResponseEnc", call.getMethod().getName());
            ((jakarta.servlet.http.HttpServletResponse) call.getArgument(1))
                .setContentType(call.getArgument(2) + "; charset=UTF-8");
            return null;
        }));
        keep(Mockito.mockStatic(PathFilter.class, call -> {
            if (call.getMethod().getName().equals("getOrigPath")) return "/admin/conf_import.jsp";
            throw forbidden(call.getMethod());
        }));
        Prop prop = Mockito.mock(Prop.class, call -> {
            if (call.getMethod().getName().equals("getText")) return call.getArgument(0);
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return prop;
            throw forbidden(call.getMethod());
        }));
        Modules modules = Mockito.mock(Modules.class, call -> {
            if (Set.of("isAvailable", "isAllowedForDomain").contains(call.getMethod().getName())) return true;
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Modules.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return modules;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(InitServlet.class, call -> {
            if (call.getMethod().getName().equals("isWebjetInitialized")) return false;
            throw forbidden(call.getMethod());
        }));
        for (Class<?> type : List.of(GroupsDB.class, DocDB.class, TemplatesDB.class,
                PropDB.class, Cache.class, Adminlog.class, FileIndexerTools.class, SendMail.class,
                WebjetEventPublisher.class, FileTools.class, IwcmFsDB.class, Logger.class)) block(type);

        actor = new Identity();
        actor.setUserId(104);
        actor.setAdmin(true);
        actor.setValid(true);
        actor.setDisabledItemsTable(new TreeMap<>(Map.of("conf.show_all_variables", "disabled")));
        for (String name : keys()) {
            ConfDetails row = new ConfDetails(name, "DB-DUMMY-" + name, new Date(1700000000000L));
            row.setModules("module-sentinel");
            row.setDescription("description-sentinel");
            rows.add(row);
            runtime.put(name, "RUNTIME-DUMMY-" + name);
        }
        fs = Files.createDirectory(scratch.resolve("fs"));
        Files.createDirectories(fs.resolve("unrelated/empty"));
        Files.write(fs.resolve("unrelated/sentinel.bin"), new byte[] {0, -1, 4, 8});
        ArrayList<ConfDetails> imported = new ArrayList<>();
        for (String name : List.of("allowed.title", "forbidden.title", "installName", "allowed_title", "second.title", "allowed.importOnly", "forbidden.importOnly"))
            imported.add(new ConfDetails(name, "IMPORT-DUMMY-" + name));
        Path fixture = scratch.resolve("inert.xml");
        try (XMLEncoder encoder = new XMLEncoder(Files.newOutputStream(fixture))) {
            encoder.setExceptionListener(error -> { throw forbidden(error); });
            encoder.writeObject(imported);
        }
        MockHttpServletRequest upload = new MockHttpServletRequest(web);
        upload.getSession().setAttribute(Constants.USER_KEY, actor);
        ActionBeanContext context = new ActionBeanContext();
        context.setRequest(upload);
        ConfImportAction action = new ConfImportAction();
        action.setContext(context);
        action.setXmlFile(new FileBean(fixture.toFile(), "application/xml", "inert.xml"));
        action.saveFile();
        uploadName = (String) upload.getAttribute("file_name");
        assertNotNull(uploadName);
        beforeFs = snapshotFs();
        beforeRows = snapshotRows();
        beforeRuntime = new TreeMap<>(runtime);
    }

    @BeforeAll
    static void setupJasper() throws Exception {
        previousFactory = JspFactory.getDefaultFactory();
        Path webRoot = Files.createDirectory(compiledPages.resolve("web"));
        Path source = Path.of("src/main/webapp");
        for (String name : List.of("admin/conf_export.jsp", "admin/conf_import.jsp", "WEB-INF/iwcm.tld", "WEB-INF/iway.tld", "WEB-INF/displaytag.tld")) {
            Path target = webRoot.resolve(name);
            Files.createDirectories(target.getParent());
            String baseline = System.getProperty("webjet.f104.baseline");
            Files.copy(baseline != null && name.endsWith(".jsp") ? Path.of(baseline).resolve(target.getFileName()) : source.resolve(name), target);
        }
        // Layout is outside the tested read boundary; retain the real session-admin guard.
        Files.writeString(webRoot.resolve("admin/layout_top_dialog.jsp"), "<%@ page import=\"sk.iway.iwcm.*,sk.iway.iwcm.i18n.Prop,java.io.*\" %><iwcm:checkLogon admin=\"true\"/>");
        Files.writeString(webRoot.resolve("admin/layout_bottom_dialog.jsp"), "");
        try (var jar = new java.util.jar.JarFile("libs/stripes-1.6.0-JakartaEE10.jar")) {
            try (var input = jar.getInputStream(jar.getJarEntry("META-INF/stripes.tld"))) {
                Files.copy(input, webRoot.resolve("WEB-INF/stripes.tld"));
            }
        }
        web = new MockServletContext(webRoot.toUri().toString(), new DefaultResourceLoader()) {
            @Override public jakarta.servlet.descriptor.JspConfigDescriptor getJspConfigDescriptor() {
                return new jakarta.servlet.descriptor.JspConfigDescriptor() {
                    public Collection<jakarta.servlet.descriptor.JspPropertyGroupDescriptor> getJspPropertyGroups() { return List.of(); }
                    public Collection<jakarta.servlet.descriptor.TaglibDescriptor> getTaglibs() {
                        return List.of(new jakarta.servlet.descriptor.TaglibDescriptor() {
                            public String getTaglibURI() { return "http://stripes.sourceforge.net/stripes.tld"; }
                            public String getTaglibLocation() { return "/WEB-INF/stripes.tld"; }
                        });
                    }
                };
            }
        };
        web.setAttribute(ServletContext.TEMPDIR, Files.createDirectory(compiledPages.resolve("jasper")).toFile());
        web.setAttribute("org.apache.tomcat.InstanceManager", new SimpleInstanceManager());
        StandardJarScanner scanner = new StandardJarScanner();
        scanner.setScanClassPath(false);
        web.setAttribute("org.apache.tomcat.JarScanner", scanner);
        JspFactory.setDefaultFactory(new JspFactoryImpl());
        new JasperInitializer().onStartup(Set.of(), web);
        MockServletConfig config = new MockServletConfig(web, "jsp");
        config.addInitParameter("classpath", System.getProperty("webjet.f104.classpath", System.getProperty("java.class.path")));
        config.addInitParameter("compilerSourceVM", "17");
        config.addInitParameter("compilerTargetVM", "17");
        jsp = new JspServlet();
        jsp.init(config);
    }

    private static List<String> keys() {
        return List.of("allowed.title", "forbidden.title", "allowedSibling.title", "second.title", "mixedCase.title",
            "Allowed.title", "allowed.%_tail", "allowed.xyz", "allowed.%xtail", "installName", "allowed_title", "allowed.titleExtra");
    }

    static Stream<Arguments> policies() {
        return Stream.of(
            Arguments.of("allowed.", false, "allowed.title,allowed.%_tail,allowed.xyz,allowed.%xtail,allowed.titleExtra"),
            Arguments.of("allowed.%_", false, "allowed.%_tail"),
            Arguments.of("unmatched.", false, ""),
            Arguments.of("", false, String.join(",", keys())),
            Arguments.of("allowed.", true, String.join(",", keys()))
        );
    }

    @ParameterizedTest @MethodSource("policies")
    void exportUsesLiteralServerPolicy(String configured, boolean showAll, String expectedCsv) throws Exception {
        policy(configured, showAll);
        String xml = dispatch(false, Map.of());
        assertOutput(xml, expectedCsv, false);
    }

    @ParameterizedTest @MethodSource("policies")
    void mixedPreviewFiltersNamesAndBothValueSources(String configured, boolean showAll, String expectedCsv) throws Exception {
        policy(configured, showAll);
        String html = dispatch(true, Map.of());
        assertOutput(html, expectedCsv, true);
        boolean unrestricted = showAll || configured.isEmpty();
        assertEquals(unrestricted || "allowed.".equals(configured), html.contains("IMPORT-DUMMY-allowed.importOnly"));
        assertEquals(unrestricted, html.contains("IMPORT-DUMMY-forbidden.importOnly"));
    }

    @Test
    void clientFieldsAndNormalizedNameCollisionCannotAuthorizeReads() throws Exception {
        Map<String, String> forged = new LinkedHashMap<>();
        forged.put("name", "forbidden.title");
        forged.put("configEnabledKeys", "");
        forged.put("conf.show_all_variables", "true");
        for (String name : List.of("forbidden.title", "allowed_title", "installName")) {
            String normalized = name.replace('.', '_');
            forged.put("ch_" + normalized, "on");
            forged.put("act_" + normalized, "CLIENT-ACT");
            forged.put("new_" + normalized, "CLIENT-NEW");
        }
        for (boolean preview : List.of(false, true)) {
            String output = dispatch(preview, forged);
            assertOutput(output, "allowed.title,allowed.%_tail,allowed.xyz,allowed.%xtail,allowed.titleExtra", preview);
            assertFalse(output.contains("CLIENT-ACT"));
            assertFalse(output.contains("CLIENT-NEW"));
        }
    }

    @Test
    void onlyUploaderCanPreviewOrConfirmConfigurationImport() throws Exception {
        actor.setUserId(105);
        assertTrue(dispatch(true, Map.of()).contains("Nebol vybrany subor"));
        assertTrue(dispatch(true, Map.of("konf_saved", "yes")).contains("Nebol vybrany subor"));
    }

    @Test
    void eachDispatchUsesCurrentSessionPermissions() throws Exception {
        assertFalse(dispatch(true, Map.of()).contains("DB-DUMMY-forbidden.title"));
        actor.getDisabledItemsTable().remove("conf.show_all_variables");
        assertTrue(dispatch(false, Map.of()).contains("DB-DUMMY-forbidden.title"));
        actor.getDisabledItemsTable().put("conf.show_all_variables", "disabled");
        assertFalse(dispatch(false, Map.of()).contains("DB-DUMMY-forbidden.title"));
    }

    private void policy(String configured, boolean showAll) {
        prefix = configured;
        if (showAll) actor.getDisabledItemsTable().remove("conf.show_all_variables");
    }

    private String dispatch(boolean preview, Map<String, String> parameters) throws Exception {
        String path = "/admin/conf_" + (preview ? "import" : "export") + ".jsp";
        MockHttpServletRequest request = new MockHttpServletRequest(web);
        request.setMethod("POST");
        request.setRequestURI(path);
        request.setServletPath(path);
        request.getSession().setAttribute(Constants.USER_KEY, actor);
        request.setAttribute("PageLng", "sk");
        if (preview) {
            request.setAttribute("successful", "true");
            request.setAttribute("file_name", uploadName);
        }
        parameters.forEach(request::setParameter);
        MockHttpServletResponse response = new MockHttpServletResponse();
        jsp.service(request, response);
        assertEquals(200, response.getStatus());
        return response.getContentAsString();
    }

    private void assertOutput(String output, String expectedCsv, boolean preview) {
        Set<String> expected = new HashSet<>(Arrays.asList(expectedCsv.split(",")));
        for (String key : keys()) {
            if (expected.contains(key)) {
                assertTrue(output.contains("DB-DUMMY-" + key), "Permitted stored value " + key);
            } else {
                assertFalse(output.contains(preview ? "<td>" + key + "</td>" : "<string>" + key + "</string>"), "Forbidden row name " + key);
                assertFalse(output.contains("DB-DUMMY-" + key), "Forbidden stored value " + key);
                assertFalse(output.contains("IMPORT-DUMMY-" + key), "Forbidden imported row " + key);
            }
        }
        if (preview && expected.contains("allowed.title")) {
            assertTrue(output.contains("IMPORT-DUMMY-allowed.title"));
            assertTrue(output.contains("name=\"act_allowed_title\" value=\"DB-DUMMY-allowed.title\""));
        }
    }

    private List<List<Object>> snapshotRows() {
        return rows.stream().map(row -> Arrays.<Object>asList(row.getName(), row.getValue(), row.getModules(),
            row.getDescription(), row.getDateChanged() == null ? null : row.getDateChanged().getTime())).toList();
    }

    private Map<String, String> snapshotFs() throws Exception {
        Map<String, String> result = new TreeMap<>();
        try (var paths = Files.walk(fs)) {
            for (Path path : paths.toList()) result.put(fs.relativize(path).toString(),
                Files.isDirectory(path) ? "directory" : Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
        }
        return result;
    }

    @AfterAll
    static void closeJasper() {
        try {
            if (jsp != null) jsp.destroy();
        } finally {
            JspFactory.setDefaultFactory(previousFactory);
        }
    }

    @AfterEach
    void close() throws Exception {
        try {
            if (beforeRows != null) assertEquals(beforeRows, snapshotRows(), "All fields of every stored dummy row");
            if (beforeRuntime != null) assertEquals(beforeRuntime, runtime, "Unrelated effective configuration");
            if (beforeFs != null) assertEquals(beforeFs, snapshotFs(), "Entire fixture FS, inert import and sentinels");
            assertEquals(List.of(), forbiddenCalls, "No swallowed mutation/bootstrap/reflection failure");
        } finally {
            for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
        }
    }
}
