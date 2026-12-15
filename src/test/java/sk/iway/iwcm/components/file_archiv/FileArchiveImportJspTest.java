package sk.iway.iwcm.components.file_archiv;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import jakarta.servlet.ServletContext;
import jakarta.servlet.descriptor.JspConfigDescriptor;
import jakarta.servlet.jsp.JspFactory;
import org.apache.jasper.runtime.JspFactoryImpl;
import org.apache.jasper.servlet.JasperInitializer;
import org.apache.jasper.servlet.JspServlet;
import org.apache.tomcat.SimpleInstanceManager;
import org.apache.tomcat.util.scan.StandardJarScanner;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletConfig;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.sync.export.SyncImportStorage;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.UsersDB;

class FileArchiveImportJspTest extends BaseWebjetTest {
    enum HistoryFile { NEW, KEEP_EXISTING, MISSING, COPY_FAILED, SAVE_FAILED }

    @ParameterizedTest
    @EnumSource(HistoryFile.class)
    void confirmsArchiveImport(HistoryFile scenario, @TempDir Path temp) throws Exception {
        Path workspace = Files.createDirectory(temp.resolve("workspace"));
        Path destination = Files.createDirectory(temp.resolve("archive"));
        Files.writeString(workspace.resolve("main.pdf"), "main");
        Files.writeString(workspace.resolve("later.pdf"), "later");
        if (scenario != HistoryFile.MISSING) {
            Files.writeString(workspace.resolve("version.pdf"), "version");
        }
        if (scenario == HistoryFile.KEEP_EXISTING) {
            Files.writeString(destination.resolve("version.pdf"), "original");
        } else if (scenario == HistoryFile.COPY_FAILED) {
            Files.createDirectory(destination.resolve("version.pdf"));
        }

        FileArchivatorBean main = record("main.pdf", 10, -1);
        doAnswer(call -> {
            main.setId(42L);
            return true;
        }).when(main).save();
        FileArchivatorBean history = record("version.pdf", 11, 10);
        doReturn(scenario != HistoryFile.SAVE_FAILED).when(history).save();
        FileArchivatorBean later = record("later.pdf", 12, 10);
        doReturn(true).when(later).save();
        Identity admin = mock(Identity.class);
        when(admin.isAdmin()).thenReturn(true);
        when(admin.isValid()).thenReturn(true);
        when(admin.isEnabledItem("menuFileArchivImportFiles")).thenReturn(true);

        var web = new MockServletContext(Path.of("src/main/webapp").toUri().toString(), new DefaultResourceLoader()) {
            @Override public JspConfigDescriptor getJspConfigDescriptor() { return null; }
        };
        var request = new MockHttpServletRequest(web, "POST", "/components/file_archiv/import_archiv.jsp");
        request.setServletPath(request.getRequestURI());
        request.setParameter("send", "true");
        request.setParameter("inIframe", "1");
        request.setParameter("importId", "test");
        var response = new MockHttpServletResponse();
        JspFactory previousFactory = JspFactory.getDefaultFactory();
        JspServlet jsp = new JspServlet();
        try (var users = mockStatic(UsersDB.class);
             var imports = mockStatic(SyncImportStorage.class);
             var archive = mockStatic(FileArchivatorKit.class);
             var tools = mockStatic(Tools.class, CALLS_REAL_METHODS)) {
            users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(admin);
            users.when(() -> UsersDB.getCurrentUser(request.getSession())).thenReturn(admin);
            imports.when(() -> SyncImportStorage.findFileArchive(admin, "test")).thenReturn(workspace);
            imports.when(() -> SyncImportStorage.readFileArchive(workspace)).thenReturn(List.of(main, history, later));
            archive.when(FileArchivatorKit::getArchivPath).thenReturn("/files/archiv/");
            archive.when(() -> FileArchivatorKit.getFileExtension(anyString())).thenReturn(".pdf");
            archive.when(FileArchivatorKit::generateNextGlobalId).thenReturn(100, 101);
            tools.when(() -> Tools.getRealPath("/files/archiv/")).thenReturn(destination.toString());

            JspFactory.setDefaultFactory(new JspFactoryImpl());
            web.setAttribute(ServletContext.TEMPDIR, Files.createDirectory(temp.resolve("jasper")).toFile());
            web.setAttribute("org.apache.tomcat.InstanceManager", new SimpleInstanceManager());
            StandardJarScanner scanner = new StandardJarScanner();
            scanner.setScanManifest(false);
            web.setAttribute("org.apache.tomcat.JarScanner", scanner);
            new JasperInitializer().onStartup(Set.of(), web);
            jsp.init(new MockServletConfig(web, "jsp"));
            jsp.service(request, response);
        } finally {
            jsp.destroy();
            JspFactory.setDefaultFactory(previousFactory);
        }

        verify(main).save();
        assertEquals("main", Files.readString(destination.resolve("main.pdf")));
        if (scenario == HistoryFile.NEW) {
            verify(history).save();
            verify(later).save();
            assertEquals(42L, history.getReferenceId());
            assertEquals(100, history.getGlobalId());
            assertEquals("version", Files.readString(destination.resolve("version.pdf")));
            assertFalse(Files.exists(workspace));
        } else if (scenario == HistoryFile.KEEP_EXISTING) {
            verify(history, never()).save();
            verify(later).save();
            assertEquals("original", Files.readString(destination.resolve("version.pdf")));
            assertFalse(Files.exists(workspace));
        } else {
            if (scenario == HistoryFile.SAVE_FAILED) {
                verify(history).save();
            } else {
                verify(history, never()).save();
            }
            verify(later, never()).save();
            assertTrue(response.getContentAsString().contains("Import sa zastavil pri súbore version.pdf."));
            assertFalse(response.getContentAsString().contains("Import ukončený"));
            assertTrue(Files.isDirectory(workspace));
        }
    }

    private static FileArchivatorBean record(String name, long id, long referenceId) {
        FileArchivatorBean bean = spy(new FileArchivatorBean());
        bean.setFilePath("");
        bean.setFileName(name);
        bean.setId(id);
        bean.setReferenceId(referenceId);
        return bean;
    }
}
