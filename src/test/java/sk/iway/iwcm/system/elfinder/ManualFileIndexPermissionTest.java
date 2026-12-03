package sk.iway.iwcm.system.elfinder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.util.ArrayList;

import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import sk.iway.iwcm.findexer.FileIndexer;
import sk.iway.iwcm.findexer.FileIndexerController;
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
