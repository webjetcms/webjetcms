package sk.iway.iwcm.filebrowser;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import jakarta.servlet.ServletContext;
import jakarta.servlet.descriptor.JspConfigDescriptor;
import jakarta.servlet.descriptor.TaglibDescriptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.jsp.JspFactory;

import org.apache.jasper.runtime.JspFactoryImpl;
import org.apache.jasper.servlet.JasperInitializer;
import org.apache.jasper.servlet.JspServlet;
import org.apache.tomcat.SimpleInstanceManager;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.admin.layout.MenuService;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.common.FilePathTools;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.i18n.PropDB;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.IwcmOutputStream;
import sk.iway.iwcm.io.JarPackaging;
import sk.iway.iwcm.system.ConfDB;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.tags.WriteTag;
import sk.iway.iwcm.users.UsersDB;

import static org.junit.jupiter.api.Assertions.*;

class LegacyCopyZipJspTest {
    @TempDir
    Path scratch;

    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final List<String> mutationEntries = new ArrayList<>();
    private Path fs;
    private MockServletContext web;
    private MockHttpSession session;
    private Identity actor;
    private JspServlet jsp;
    private JspFactory previousFactory;
    private boolean allowMutation;

    private static AssertionError forbidden(Object call) {
        return new AssertionError("Unexpected bootstrap or storage hook: " + call);
    }

    private <T extends AutoCloseable> T keep(T mock) {
        isolation.add(mock);
        return mock;
    }

    @BeforeEach
    void setup() throws Exception {
        // This must precede all WebJET and Jasper/container bootstrap.
        keep(Mockito.mockStatic(DBPool.class, call -> { throw forbidden(call.getMethod()); }));

        fs = Files.createDirectory(scratch.resolve("fs"));
        MockServletContext pathContext = new MockServletContext() {
            @Override public String getRealPath(String path) {
                assertEquals("/", path);
                return fs.toString();
            }
        };
        keep(Mockito.mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getServletContext" -> pathContext;
            case "getArray" -> new String[0];
            case "getBoolean" -> "defaultDisableUpload".equals(call.getArgument(0));
            case "getInstallName" -> "f033-dummy";
            case "getString" -> "";
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(InitServlet.class, call -> {
            if (call.getMethod().getName().equals("isTypeCloud")) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(UsersDB.class, call -> {
            if (Set.of("getCurrentUser", "isFolderWritable").contains(call.getMethod().getName()))
                return call.callRealMethod();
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
        keep(Mockito.mockStatic(GroupsDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(DocDB.class, call -> { throw forbidden(call.getMethod()); }));
        Prop prop = Mockito.mock(Prop.class);
        keep(Mockito.mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return prop;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(PropDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(ConfDB.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Cache.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(FileIndexer.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(FileIndexerTools.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(WebjetEventPublisher.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(SendMail.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(Logger.class, call -> {
            if (call.getMethod().getName().equals("debug")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(Adminlog.class, call -> { throw forbidden(call.getMethod()); }));
        keep(Mockito.mockStatic(PathFilter.class, call -> switch (call.getMethod().getName()) {
            case "getOrigPath" -> ((HttpServletRequest) call.getArgument(0)).getServletPath();
            case "getCustomPath" -> null;
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(MenuService.class, call -> {
            if (call.getMethod().getName().equals("replaceV9MenuLink")) return call.getArgument(0);
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(WriteTag.class, call -> {
            if (call.getMethod().getName().equals("getCustomPageAdmin")) return null;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(SetCharacterEncodingFilter.class, call -> {
            if (call.getMethod().getName().equals("selectEncoding")) return "UTF-8";
            if (call.getMethod().getName().equals("getEncoding")) return "UTF-8";
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(FilePathTools.class, call -> {
            if (call.getMethod().getName().equals("isExternalDir")) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(FileTools.class, call -> switch (call.getMethod().getName()) {
            case "symlinkReplaceToRootPath" -> call.getArgument(0);
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(IwcmFsDB.class, call -> switch (call.getMethod().getName()) {
            case "getVirtualPath" -> ((String) call.getArgument(0)).substring(fs.toString().length());
            case "useDBStorage", "useVersioning" -> false;
            case "saveFileHistory" -> {
                mutationEntries.add("history");
                assertTrue(allowMutation, "History hook entered on refusal");
                yield false;
            }
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(JarPackaging.class, call -> {
            if (call.getMethod().getName().equals("isJarPackaging")) return false;
            throw forbidden(call.getMethod());
        }));

        Path webRoot = Files.createDirectory(scratch.resolve("web"));
        Path source = Path.of("src/main/webapp");
        assertFalse(Files.exists(source.resolve("admin/copy_file.jsp")), "Retired copy endpoint must not be packaged");
        for (String name : List.of("admin/zip-dir.jsp",
                "admin/layout_top.jsp", "admin/layout_bottom.jsp",
                "WEB-INF/iwcm.tld", "WEB-INF/iway.tld", "WEB-INF/displaytag.tld")) {
            Path target = webRoot.resolve(name);
            Files.createDirectories(target.getParent());
            String override = switch (name) {
                case "admin/zip-dir.jsp" -> System.getProperty("webjet.f033.zipJsp");
                default -> null;
            };
            Files.copy(override == null ? source.resolve(name) : Path.of(override), target);
        }
        copyTaglib("META-INF/stripes.tld", webRoot.resolve("WEB-INF/stripes.tld"));
        copyTaglib("META-INF/c.tld", webRoot.resolve("WEB-INF/c.tld"));
        web = new MockServletContext(webRoot.toUri().toString(), new DefaultResourceLoader()) {
            @Override public JspConfigDescriptor getJspConfigDescriptor() {
                return new JspConfigDescriptor() {
                    @Override public Collection<jakarta.servlet.descriptor.JspPropertyGroupDescriptor> getJspPropertyGroups() { return List.of(); }
                    @Override public Collection<TaglibDescriptor> getTaglibs() {
                        return List.of(taglib("http://stripes.sourceforge.net/stripes.tld", "/WEB-INF/stripes.tld"),
                                taglib("http://java.sun.com/jsp/jstl/core", "/WEB-INF/c.tld"));
                    }
                };
            }
        };
        assertNotNull(web.getResource("/admin/zip-dir.jsp"));
        web.setAttribute(ServletContext.TEMPDIR, Files.createDirectory(scratch.resolve("jasper")).toFile());
        web.setAttribute("org.apache.tomcat.InstanceManager", new SimpleInstanceManager());
        previousFactory = JspFactory.getDefaultFactory();
        JspFactory.setDefaultFactory(new JspFactoryImpl());
        StandardJarScanner scanner = new StandardJarScanner();
        scanner.setScanClassPath(false);
        web.setAttribute("org.apache.tomcat.JarScanner", scanner);
        new JasperInitializer().onStartup(Set.of(), web);
        MockServletConfig config = new MockServletConfig(web, "jsp");
        config.addInitParameter("classpath", System.getProperty("webjet.f033.classpath", System.getProperty("java.class.path")));
        config.addInitParameter("compilerSourceVM", "17");
        config.addInitParameter("compilerTargetVM", "17");
        jsp = new JspServlet();
        jsp.init(config);

        Files.createDirectories(fs.resolve("files/a/source"));
        Files.createDirectories(fs.resolve("files/b"));
        Files.createDirectories(fs.resolve("files/ab"));
        Files.createDirectories(fs.resolve("unrelated"));
        Files.writeString(fs.resolve("files/a/source/zip.txt"), "zip-payload", StandardCharsets.UTF_8);
        Files.writeString(fs.resolve("files/b/existing.zip"), "b-zip-original", StandardCharsets.UTF_8);
        Files.writeString(fs.resolve("files/ab/keep.txt"), "prefix-neighbor", StandardCharsets.UTF_8);
        Files.writeString(fs.resolve("unrelated/keep.bin"), "unrelated", StandardCharsets.UTF_8);
        actor = new Identity();
        actor.setUserId(33);
        actor.setAdmin(true);
        actor.setValid(true);
        actor.setWritableFolders("/files/a/*");
        actor.setDisabledItemsTable(new TreeMap<>());
        session = new MockHttpSession(web);
        session.setAttribute("iwcm_useriwcm", actor);
    }

    private void copyTaglib(String resource, Path target) throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input, resource);
            Files.copy(input, target);
        }
    }

    private static TaglibDescriptor taglib(String uri, String location) {
        return new TaglibDescriptor() {
            @Override public String getTaglibURI() { return uri; }
            @Override public String getTaglibLocation() { return location; }
        };
    }

    private Map<String, String> snapshot() throws Exception {
        Map<String, String> result = new TreeMap<>();
        try (var paths = Files.walk(fs)) {
            for (Path path : paths.toList()) {
                String value = Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) ? "directory"
                        : "file:" + Base64.getEncoder().encodeToString(Files.readAllBytes(path));
                result.put(fs.relativize(path).toString(), value);
            }
        }
        return result;
    }

    private MockHttpServletResponse dispatch(String jspPath, Map<String, String> params, boolean permitMutation) throws Exception {
        allowMutation = permitMutation;
        MockHttpServletRequest request = new MockHttpServletRequest(web);
        request.setSession(session);
        request.setMethod("GET");
        request.setServletPath("/admin/" + jspPath);
        params.forEach(request::setParameter);
        MockHttpServletResponse response = new MockHttpServletResponse();
        if (!permitMutation) {
            try (MockedConstruction<IwcmOutputStream> constructed = Mockito.mockConstruction(
                    IwcmOutputStream.class, (mock, context) -> fail("ZIP stream entered on refusal"))) {
                jsp.service(request, response);
                assertTrue(constructed.constructed().isEmpty());
            }
        } else {
            jsp.service(request, response);
        }
        assertEquals(200, response.getStatus());
        assertNull(response.getRedirectedUrl());
        assertNull(response.getForwardedUrl());
        assertEquals(List.of(), response.getIncludedUrls());
        return response;
    }

    private void refused(String jspPath, Map<String, String> params) throws Exception {
        Map<String, String> before = snapshot();
        mutationEntries.clear();
        dispatch(jspPath, params, false);
        assertTrue(mutationEntries.isEmpty());
        assertEquals(before, snapshot(), "All fixture bytes, types and paths must remain unchanged");
    }

    private static Map<String, String> zip(String target) {
        return Map.of("dir", "/files/a/source", "file", target, "dontSaveFullPath", "1");
    }

    @Test
    void zipRefusesExistingAndNewTargetsInB() throws Exception {
        refused("zip-dir.jsp", zip("/files/b/existing.zip"));
        refused("zip-dir.jsp", zip("/files/b/new.zip"));
        refused("zip-dir.jsp", zip("/files/b/new-parent/new.zip"));
        refused("zip-dir.jsp", zip("/files/ab/new.zip"));
        assertFalse(Files.exists(fs.resolve("files/b/new-parent")));
    }

    @Test
    void permittedZipChangesOnlyItsTarget() throws Exception {
        Map<String, String> before = snapshot();
        mutationEntries.clear();
        dispatch("zip-dir.jsp", zip("/files/a/allowed.zip"), true);
        assertEquals(List.of("history"), mutationEntries);
        try (ZipInputStream input = new ZipInputStream(Files.newInputStream(fs.resolve("files/a/allowed.zip")))) {
            ZipEntry entry = input.getNextEntry();
            assertNotNull(entry);
            assertEquals("source/zip.txt", entry.getName());
            assertArrayEquals("zip-payload".getBytes(StandardCharsets.UTF_8), input.readAllBytes());
            assertNull(input.getNextEntry());
        }
        Map<String, String> afterZip = snapshot();
        afterZip.remove("files/a/allowed.zip");
        assertEquals(before, afterZip);
    }

    @Test
    void currentRightsAndTrailingSlashAreEvaluatedOnEveryDispatch() throws Exception {
        actor.setWritableFolders("/files/a/");
        refused("zip-dir.jsp", zip("/files/a/nested/new.zip"));
        refused("zip-dir.jsp", zip("/files/b//new.zip"));
        Map<String, String> exactBefore = snapshot();
        dispatch("zip-dir.jsp", zip("/files/a/exact.zip"), true);
        assertTrue(Files.size(fs.resolve("files/a/exact.zip")) > 0);
        Map<String, String> exactAfter = snapshot();
        exactAfter.remove("files/a/exact.zip");
        assertEquals(exactBefore, exactAfter);
        actor.setWritableFolders("/files/a/*");
        Map<String, String> before = snapshot();
        dispatch("zip-dir.jsp", zip("/files/a//current.zip"), true);
        assertTrue(Files.size(fs.resolve("files/a/current.zip")) > 0);
        Map<String, String> after = snapshot();
        after.remove("files/a/current.zip");
        assertEquals(before, after);
        actor.setWritableFolders("/files/b/");
        refused("zip-dir.jsp", zip("/files/a/after-revoke.zip"));
        actor.setWritableFolders("/files/a/");
        Map<String, String> grantedBefore = snapshot();
        mutationEntries.clear();
        dispatch("zip-dir.jsp", zip("/files/a/after-grant.zip"), true);
        assertEquals(List.of("history"), mutationEntries);
        Map<String, String> grantedAfter = snapshot();
        grantedAfter.remove("files/a/after-grant.zip");
        assertEquals(grantedBefore, grantedAfter);
    }

    @Test
    void missingAndInvalidInputsKeepCurrentRefusalContract() throws Exception {
        refused("zip-dir.jsp", Map.of());
        refused("zip-dir.jsp", Map.of("dir", "/files/a/source"));
        refused("zip-dir.jsp", Map.of("file", "/files/a/new.zip"));
        refused("zip-dir.jsp", zip("relative.zip"));
    }

    @AfterEach
    void close() throws Exception {
        if (jsp != null) jsp.destroy();
        JspFactory.setDefaultFactory(previousFactory);
        for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
    }
}
