package sk.iway.iwcm.system.elfinder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.FileIndexerTools;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.findexer.FileIndexerController;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.Modules;
import sk.iway.iwcm.system.spring.services.WebjetSecurityService;
import sk.iway.iwcm.test.BaseWebjetTest;

class ManualFileIndexPermissionTest extends BaseWebjetTest {
    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class MethodSecurity { }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void recursiveIndexingChecksEachFolderBeforeUpdatingItsIndex(boolean recursive, @TempDir Path root) throws Exception {
        String dir = "/files/catalog";
        String child = dir + "/archive";
        var request = requestWithWriteAccess(recursive ? dir + "/*" : dir + "/");
        Files.createDirectory(root.resolve("archive"));
        Files.createFile(root.resolve("catalog.txt"));
        Files.createFile(root.resolve("archive/entry.txt"));
        var groups = mock(GroupsDB.class);
        try (var groupAccess = mockStatic(GroupsDB.class); var index = mockStatic(FileIndexerTools.class);
                var tools = mockStatic(Tools.class, CALLS_REAL_METHODS)) {
            groupAccess.when(GroupsDB::getInstance).thenReturn(groups);
            tools.when(() -> Tools.getRealPath(dir)).thenReturn(root.toString());
            tools.when(() -> Tools.getRealPath(child)).thenReturn(root.resolve("archive").toString());

            FileIndexer.indexDir(dir, new ArrayList<>(), request);

            index.verify(() -> FileIndexerTools.indexFile(eq(dir + "/catalog.txt"), anyList(), eq(request)));
            index.verify(() -> FileIndexerTools.indexFile(eq(child + "/entry.txt"), anyList(), eq(request)), times(recursive ? 1 : 0));
            // Both index cleanup operations look up the group before modifying its records.
            verify(groups, times(recursive ? 2 : 0)).getGroupByPath(child);
        }
    }

    @ParameterizedTest
    @CsvSource({"entry.txt, /files/catalog, true", "/files/catalog/entry.txt, , true",
            "/files/catalog/archive/entry.txt, /files/catalog, false"})
    void singleFileUsesItsOwnParent(String file, String dir, boolean allowed) throws Exception {
        var request = requestWithWriteAccess("/files/catalog/");
        try (var index = mockStatic(FileIndexerTools.class); var props = mockStatic(Prop.class)) {
            props.when(() -> Prop.getInstance(request)).thenReturn(mock(Prop.class));
            FileIndexer.indexFileOrFolder(file, dir, request, new MockHttpServletResponse());
            if (allowed) index.verify(() -> FileIndexerTools.indexFile(eq("/files/catalog/entry.txt"), anyList(), eq(request)));
            else index.verifyNoInteractions();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"entry.txt", "/files/catalog/old%2Fentry.txt", "/files/catalog/old\\entry.txt"})
    void rejectsAmbiguousFilePaths(String file) throws Exception {
        var response = new MockHttpServletResponse();
        try (var index = mockStatic(FileIndexerTools.class)) {
            FileIndexer.indexFileOrFolder(file, null, requestWithWriteAccess("/files/catalog/"), response);
            assertEquals(400, response.getStatus());
            index.verifyNoInteractions();
        }
    }

    private MockHttpServletRequest requestWithWriteAccess(String writableFolders) {
        var user = new Identity();
        user.setAdmin(true);
        user.setWritableFolders(writableFolders);
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute(Constants.USER_KEY, user);
        return request;
    }

    /** Exercises Spring's authorization interceptor before any indexing worker can run. */
    @ParameterizedTest
    @CsvSource({"false,false", "true,false", "false,true", "true,true"})
    void manualIndexingRequiresBothPermissions(boolean fileBrowser, boolean fileIndexer) throws Exception {
        var actor = mock(Identity.class);
        when(actor.isAdmin()).thenReturn(true);
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute(Constants.USER_KEY, actor);
        var response = new MockHttpServletResponse();
        var authorities = new ArrayList<SimpleGrantedAuthority>();
        if (fileBrowser) authorities.add(new SimpleGrantedAuthority("ROLE_Permission_menuFbrowser"));
        if (fileIndexer) authorities.add(new SimpleGrantedAuthority("ROLE_Permission_fileIndexer"));
        SecurityContextHolder.getContext().setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated("admin", "unused", authorities));

        try (var context = new AnnotationConfigApplicationContext(); var modules = mockStatic(Modules.class);
                var legacyWorker = mockStatic(FileIndexer.class); var fileWorker = mockStatic(FilePropertiesService.class);
                var folderWorker = mockStatic(FolderPropertiesService.class)) {
            var allowedModules = mock(Modules.class);
            when(allowedModules.isAllowedForDomain(anyString())).thenReturn(true);
            modules.when(Modules::getInstance).thenReturn(allowedModules);
            context.register(MethodSecurity.class);
            context.getBeanFactory().registerSingleton("WebjetSecurityService", new WebjetSecurityService(request.getSession(), request));
            context.getBeanFactory().registerSingleton("request", request);
            context.getBeanFactory().registerSingleton("validator", mock(Validator.class));
            context.registerBean(FileIndexerController.class);
            context.registerBean(FilePropertiesRestController.class, () -> new FilePropertiesRestController(response));
            context.registerBean(FolderPropertiesRestController.class, () -> new FolderPropertiesRestController(mock(FolderPropertiesRepository.class), response));
            context.refresh();

            var legacy = context.getBean(FileIndexerController.class);
            var files = context.getBean(FilePropertiesRestController.class);
            var folders = context.getBean(FolderPropertiesRestController.class);
            String dir = "/files/test";
            String file = "sample.txt";
            if (fileBrowser && fileIndexer) {
                legacy.indexFileOrFolder(file, dir, request, response);
                files.indexFolder(dir, file);
                folders.indexFolder(dir);
                legacyWorker.verify(() -> FileIndexer.indexFileOrFolder(file, dir, request, response));
                fileWorker.verify(() -> FilePropertiesService.indexFile(dir, file, request, response, actor));
                folderWorker.verify(() -> FolderPropertiesService.indexFolder(dir, request, response));
            } else {
                assertThrows(AccessDeniedException.class, () -> legacy.indexFileOrFolder(file, dir, request, response));
                assertThrows(AccessDeniedException.class, () -> files.indexFolder(dir, file));
                assertThrows(AccessDeniedException.class, () -> folders.indexFolder(dir));
                legacyWorker.verifyNoInteractions();
                fileWorker.verifyNoInteractions();
                folderWorker.verifyNoInteractions();
            }
        }
    }
}
