package sk.iway.iwcm.components.media;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import jakarta.persistence.Column;
import jakarta.persistence.Persistence;
import jakarta.servlet.ServletContext;
import jakarta.servlet.jsp.JspFactory;

import org.apache.jasper.runtime.JspFactoryImpl;
import org.apache.jasper.servlet.JasperInitializer;
import org.apache.jasper.servlet.JspServlet;
import org.apache.tomcat.SimpleInstanceManager;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.database.JpaDB;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.EditorDB;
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
import sk.iway.iwcm.users.UsersDB;
import sk.iway.spirit.MediaDB;
import sk.iway.spirit.model.Media;

import static org.junit.jupiter.api.Assertions.*;

/** Jasper dispatch with dummy stored records, real page predicates and untouched disk sentinels. */
class InlineMediaDeleteSecurityTest {
    @TempDir static Path compiledPages;
    @TempDir Path scratch;
    private final List<AutoCloseable> isolation = new ArrayList<>();
    private final Map<Integer, Media> media = new TreeMap<>();
    private final Map<Integer, Map<String, Object>> rows = new TreeMap<>();
    private final Map<Integer, DocDetails> pages = new TreeMap<>();
    private final Map<Integer, GroupDetails> folders = new TreeMap<>();
    private final List<Integer> lookups = new ArrayList<>();
    private final List<String> effects = new ArrayList<>();
    private final List<MultigroupMapping> slaves = new ArrayList<>();
    private Identity actor;
    private static MockServletContext web;
    private MockHttpSession session;
    private static JspServlet jsp;
    private static JspFactory previousFactory;
    private Path fs;
    private Integer allowedDelete;
    private boolean access = true;

    private static AssertionError forbidden(Object call) {
        return new AssertionError("Unexpected bootstrap or mutation hook: " + call);
    }

    private <T extends AutoCloseable> T keep(T mock) { isolation.add(mock); return mock; }
    private <T> void block(Class<T> type) {
        keep(Mockito.mockStatic(type, call -> { throw forbidden(call.getMethod()); }));
    }

    @BeforeEach
    void setup() throws Exception {
        // Keep application storage isolated while dispatching the real JSP.
        block(DBPool.class);
        block(JpaTools.class);
        block(Persistence.class);
        keep(Mockito.mockConstruction(JpaDB.class, (mock, context) -> { throw forbidden("JpaDB constructor"); }));
        keep(Mockito.mockConstruction(AuditEntityListener.class, (mock, context) -> { throw forbidden("audit listener"); }));
        keep(Mockito.mockStatic(Constants.class, call -> switch (call.getMethod().getName()) {
            case "getString" -> "webpagesFunctionsPerms".equals(call.getArgument(0)) ? "admin|editableGroupsNotEmpty" : "";
            case "getBoolean" -> "adminCheckUserGroups".equals(call.getArgument(0));
            case "getInstallName" -> "f091-dummy";
            case "getArray" -> new String[0];
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(InitServlet.class, call -> {
            if (Set.of("isTypeCloud", "isWebjetInitialized").contains(call.getMethod().getName())) return false;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(UsersDB.class, call -> {
            if (Set.of("getCurrentUser", "checkUserPerms").contains(call.getMethod().getName())) return call.callRealMethod();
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
        GroupsDB groups = Mockito.mock(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getGroup" -> folders.get((Integer) call.getArgument(0));
            case "getParents" -> "";
            default -> throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(GroupsDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> groups;
            case "isGroupEditable" -> call.callRealMethod();
            default -> throw forbidden(call.getMethod());
        }));
        DocDB docs = Mockito.mock(DocDB.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("getDoc")) {
                assertEquals(3, call.getArguments().length);
                assertEquals(-1, (int) call.getArgument(1));
                assertEquals(false, call.getArgument(2));
                lookups.add(call.getArgument(0));
                return pages.get((Integer) call.getArgument(0));
            }
            if (method.equals("getBasicDocDetails")) return pages.get((Integer) call.getArgument(0));
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(DocDB.class, call -> switch (call.getMethod().getName()) {
            case "getInstance" -> docs;
            case "canAccess" -> access;
            default -> throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(MultigroupMappingDB.class, call -> {
            if (call.getMethod().getName().equals("getSlaveMappings")) return slaves;
            throw forbidden(call.getMethod());
        }));
        keep(Mockito.mockStatic(EditorService.class, call -> {
            if (call.getMethod().getName().equals("hasPagePermission")) return call.callRealMethod();
            throw forbidden(call.getMethod());
        }));
        block(EditorDB.class);
        keep(Mockito.mockStatic(MediaDB.class, call -> {
            assertEquals("getMedia", call.getMethod().getName());
            assertEquals(1, call.getArguments().length);
            return media.get((Integer) call.getArgument(0));
        }));
        Prop prop = Mockito.mock(Prop.class, call -> {
            if (call.getMethod().getName().equals("getText")) return call.getArgument(0);
            throw forbidden(call.getMethod());
        });
        keep(Mockito.mockStatic(Prop.class, call -> {
            if (call.getMethod().getName().equals("getInstance")) return prop;
            throw forbidden(call.getMethod());
        }));
        block(PropDB.class);
        block(ConfDB.class);
        block(Cache.class);
        block(TemplatesDB.class);
        block(FileIndexer.class);
        block(FileIndexerTools.class);
        block(WebjetEventPublisher.class);
        block(SendMail.class);
        block(Adminlog.class);
        block(FileTools.class);
        block(IwcmFsDB.class);
        keep(Mockito.mockStatic(Logger.class, call -> {
            if (call.getMethod().getName().equals("debug")) return null;
            throw forbidden(call.getMethod());
        }));

        fs = Files.createDirectory(scratch.resolve("fs"));
        Files.createDirectories(fs.resolve("media"));
        Files.createDirectories(fs.resolve("unrelated/empty"));
        Files.write(fs.resolve("media/a.bin"), new byte[] {0, 1, -1, 34});
        Files.write(fs.resolve("media/b.bin"), new byte[] {0, -128, 7, 9});
        Files.writeString(fs.resolve("unrelated/keep.txt"), "unrelated sentinel");
        actor = new Identity();
        actor.setUserId(91);
        actor.setAdmin(true);
        actor.setValid(true);
        actor.setEditableGroups("10");
        actor.setDisabledItemsTable(new TreeMap<>(Map.of("editor_edit_media_all", "disabled")));
        page(1, 10);
        page(2, 20);
        page(3, 30);
        stored(101, "documents", 1);
        stored(202, "documents", 2);
        stored(303, "unrelated_table", 3);
        stored(404, "documents", 3);

        session = new MockHttpSession(web);
        session.setAttribute(Constants.USER_KEY, actor);
    }

    @BeforeAll
    static void setupJasper() throws Exception {
        previousFactory = JspFactory.getDefaultFactory();
        Path webRoot = Files.createDirectory(compiledPages.resolve("web"));
        Path source = Path.of("src/main/webapp");
        for (String name : List.of("admin/inline/media_save_ajax.jsp", "WEB-INF/iwcm.tld", "WEB-INF/iway.tld", "WEB-INF/displaytag.tld")) {
            Path target = webRoot.resolve(name);
            Files.createDirectories(target.getParent());
            String override = name.endsWith(".jsp") ? System.getProperty("webjet.f091.jsp") : null;
            Files.copy(override == null ? source.resolve(name) : Path.of(override), target);
        }
        web = new MockServletContext(webRoot.toUri().toString(), new DefaultResourceLoader()) {
            @Override public jakarta.servlet.descriptor.JspConfigDescriptor getJspConfigDescriptor() {
                return new jakarta.servlet.descriptor.JspConfigDescriptor() {
                    @Override public java.util.Collection<jakarta.servlet.descriptor.JspPropertyGroupDescriptor> getJspPropertyGroups() { return List.of(); }
                    @Override public java.util.Collection<jakarta.servlet.descriptor.TaglibDescriptor> getTaglibs() { return List.of(); }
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
        config.addInitParameter("classpath", System.getProperty("webjet.f091.classpath", System.getProperty("java.class.path")));
        config.addInitParameter("compilerSourceVM", "17");
        config.addInitParameter("compilerTargetVM", "17");
        jsp = new JspServlet();
        jsp.init(config);
    }

    private void page(int id, int group) {
        pages.put(id, Mockito.mock(DocDetails.class, call -> switch (call.getMethod().getName()) {
            case "getDocId" -> id;
            case "getGroupId" -> group;
            default -> throw forbidden(call.getMethod());
        }));
        folders.put(group, Mockito.mock(GroupDetails.class, call -> switch (call.getMethod().getName()) {
            case "getGroupId" -> group;
            case "getDomainName" -> "dummy-" + group + ".invalid";
            default -> throw forbidden(call.getMethod());
        }));
    }

    private void stored(int id, String table, Integer fk) {
        Map<String, Object> columns = new TreeMap<>();
        for (var field : Media.class.getDeclaredFields()) {
            if (!field.isAnnotationPresent(Column.class)) continue;
            Object value = field.getType() == Long.class ? Long.valueOf(id)
                : field.getType() == Integer.class ? Integer.valueOf(id + 7)
                : field.getType() == Date.class ? new Date(123456789L + id)
                : id + ":" + field.getName();
            columns.put(field.getName(), value);
        }
        columns.put("mediaFkTableName", table);
        columns.put("mediaFkId", fk);
        columns.put("groups", List.of(91L, 92L));
        rows.put(id, columns);
        media.put(id, Mockito.mock(Media.class, call -> {
            String method = call.getMethod().getName();
            if (method.equals("delete")) {
                effects.add("delete:" + id);
                assertEquals(Integer.valueOf(id), allowedDelete, "Unauthorized delete entry: " + id);
                assertSame(columns, rows.remove(id));
                return true;
            }
            if (method.startsWith("get")) {
                String property = Character.toLowerCase(method.charAt(3)) + method.substring(4);
                if (columns.containsKey(property)) return columns.get(property);
            }
            throw forbidden(call.getMethod());
        }));
    }

    private Map<Integer, String> rowSnapshot() {
        Map<Integer, String> result = new TreeMap<>();
        rows.forEach((id, columns) -> result.put(id, columns.toString()));
        return result;
    }

    private Map<String, String> tree() throws Exception {
        Map<String, String> result = new TreeMap<>();
        try (var paths = Files.walk(fs)) {
            for (Path path : paths.toList()) {
                assertFalse(Files.isSymbolicLink(path));
                result.put(fs.relativize(path).toString(), Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
                    ? "directory" : "file:" + Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
            }
        }
        return result;
    }

    private MockHttpServletResponse dispatch(String mediaId, String docId) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(web);
        request.setSession(session);
        request.setMethod("GET");
        request.setServletPath("/admin/inline/media_save_ajax.jsp");
        request.setParameter("act", "delete");
        if (mediaId != null) request.setParameter("mediaId", mediaId);
        if (docId != null) request.setParameter("docId", docId);
        MockHttpServletResponse response = new MockHttpServletResponse();
        jsp.service(request, response);
        return response;
    }

    private void assertNoDispatchRedirect(MockHttpServletResponse response) {
        assertNull(response.getRedirectedUrl());
        assertNull(response.getForwardedUrl());
        assertEquals(List.of(), response.getIncludedUrls());
    }

    private void refused(String id, String doc, int status) throws Exception {
        allowedDelete = null;
        effects.clear();
        var before = rowSnapshot();
        var disk = tree();
        try {
            var response = dispatch(id, doc);
            assertNoDispatchRedirect(response);
            assertEquals(status, response.getStatus());
            assertTrue(response.getContentAsString().isBlank());
            assertEquals(List.of(), effects);
        } finally {
            assertEquals(before, rowSnapshot(), "Every column of every stored dummy row must remain");
            assertEquals(disk, tree(), "Every path, type and byte must remain");
        }
    }

    private void accepted(int id, String doc, int storedDoc) throws Exception {
        allowedDelete = id;
        effects.clear();
        lookups.clear();
        var expected = rowSnapshot();
        expected.remove(id);
        var disk = tree();
        var response = dispatch(Integer.toString(id), doc);
        assertNoDispatchRedirect(response);
        assertEquals(200, response.getStatus());
        assertTrue(response.getContentAsString().isBlank());
        assertEquals(List.of("delete:" + id), effects);
        assertEquals(List.of(storedDoc), lookups);
        assertEquals(expected, rowSnapshot(), "Only the authorized stored row may disappear");
        assertEquals(disk, tree(), "Deleting a media association must not touch file bytes");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"1"})
    void requestDocIdCannotAuthorizeForeignMedia(String doc) throws Exception {
        assertTrue(actor.isEnabledItem("menuWebpages"));
        assertFalse(actor.isEnabledItem("editor_edit_media_all"));
        refused("202", doc, 403);
        assertEquals(List.of(2), lookups);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"2"})
    void ownMediaUsesStoredPageEvenWithMissingOrForgedContext(String doc) throws Exception {
        accepted(101, doc, 1);
    }

    @Test
    void globalAdministratorPreservesSharedPagePolicy() throws Exception {
        actor.setEditableGroups("");
        accepted(202, "1", 2);
    }

    @Test
    void explicitMediaAllPermissionPreservesException() throws Exception {
        actor.getDisabledItemsTable().remove("editor_edit_media_all");
        access = false;
        accepted(202, "1", 2);
    }

    @Test
    void explicitPagePermissionAllowsStoredPage() throws Exception {
        actor.setEditablePages("2");
        accepted(202, "1", 2);
    }

    @Test
    void multigroupPermissionAllowsStoredMaster() throws Exception {
        page(4, 10);
        MultigroupMapping mapping = Mockito.mock(MultigroupMapping.class);
        Mockito.when(mapping.getDocId()).thenReturn(4);
        slaves.add(mapping);
        accepted(202, "1", 2);
    }

    @Test
    void mediaPermissionDoesNotRequirePageSaveOrDeletePage() throws Exception {
        actor.getDisabledItemsTable().put("pageSave", "disabled");
        actor.getDisabledItemsTable().put("deletePage", "disabled");
        accepted(101, null, 1);
    }

    @Test
    void accessGroupDenialStillApplies() throws Exception {
        access = false;
        refused("101", "1", 403);
    }

    @Test
    void modulePermissionIsStillRequiredBeforeStoredLookup() throws Exception {
        actor.getDisabledItemsTable().put("menuWebpages", "disabled");
        var before = rowSnapshot();
        var disk = tree();
        var response = dispatch("101", "1");
        assertEquals(302, response.getStatus());
        assertEquals("/admin/403.jsp", response.getRedirectedUrl());
        assertEquals(List.of(), lookups);
        assertEquals(List.of(), effects);
        assertEquals(before, rowSnapshot());
        assertEquals(disk, tree());
    }

    @Test
    void currentRightsAndStoredPageAreRechecked() throws Exception {
        actor.setEditableGroups("20");
        refused("101", "1", 403);
        actor.setEditableGroups("10");
        page(1, 20);
        lookups.clear();
        refused("101", "1", 403);
        page(1, 10);
        accepted(101, "2", 1);
    }

    @ParameterizedTest
    @CsvSource({"planned_documents,1", "documents_temp,91", "other,1"})
    void nonLiveMediaRequireTheirDedicatedEditorContext(String table, int fk) throws Exception {
        stored(505, table, fk);
        refused("505", "1", 403);
        actor.getDisabledItemsTable().remove("editor_edit_media_all");
        refused("505", "1", 403);
        actor.setEditableGroups("");
        refused("505", null, 403);
        assertEquals(List.of(), lookups);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"999", "invalid"})
    void missingMediaKeepsExistingNoopResponse(String id) throws Exception {
        refused(id, "1", 200);
        assertEquals(List.of(), lookups);
    }

    @Test
    void invalidStoredTableOrFkCannotBecomeAPage() throws Exception {
        stored(505, null, 1);
        refused("505", "1", 403);
        for (Integer fk : new Integer[] {null, -1, 0, 999}) {
            stored(505, "documents", fk);
            refused("505", "1", 403);
        }
        actor.getDisabledItemsTable().remove("editor_edit_media_all");
        refused("505", "1", 403);
    }

    @Test
    void missingStoredPageOrFolderCannotBeAuthorized() throws Exception {
        pages.remove(1);
        refused("101", "2", 403);
        page(1, 10);
        folders.remove(10);
        refused("101", "2", 403);
        actor.getDisabledItemsTable().remove("editor_edit_media_all");
        refused("101", "2", 403);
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
        for (int i = isolation.size() - 1; i >= 0; i--) isolation.get(i).close();
    }
}
