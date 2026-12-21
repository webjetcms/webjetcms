package sk.iway.iwcm.system.elfinder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import cn.bluejoe.elfinder.controller.executor.FsItemEx;
import cn.bluejoe.elfinder.controller.executors.TreeCommandExecutor;
import cn.bluejoe.elfinder.service.FsItem;
import cn.bluejoe.elfinder.service.FsVolume;
import jakarta.servlet.ServletContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.SetCharacterEncodingFilter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.*;

class IwcmFsVolumeVisibilityTest {
    @TempDir Path webapp;
    private final Identity user = spy(new Identity());
    private final FsService service = mock(FsService.class, CALLS_REAL_METHODS);
    private MockedStatic<Constants> config;
    private SetCharacterEncodingFilter.IsolatedDataContext requestContext;
    private IwcmFsVolume volume;

    @BeforeEach
    void setUp() throws IOException {
        ServletContext context = mock(ServletContext.class);
        when(context.getRealPath("/")).thenReturn(webapp.toString());
        config = mockStatic(Constants.class, CALLS_REAL_METHODS);
        config.when(Constants::getServletContext).thenReturn(context);
        config.when(() -> Constants.getBoolean("fbrowserShowOnlyWritableFolders")).thenReturn(true);
        config.when(() -> Constants.getBoolean("defaultDisableUpload")).thenReturn(false);
        config.when(() -> Constants.getStringExecuteMacro("fbrowserDefaultWritableFolders")).thenReturn("");
        config.when(() -> Constants.getStringExecuteMacro("fbrowserAlwaysShowFolders")).thenReturn("");

        doReturn(false).when(user).isDisabledItem("menuFbrowser");
        user.setWritableFolders("");
        MockHttpServletRequest request = new MockHttpServletRequest(context, "GET", "/admin/elfinder-connector/");
        request.getSession().setAttribute(Constants.USER_KEY, user);
        requestContext = SetCharacterEncodingFilter.openIsolatedDataContext(request);
        volume = new IwcmFsVolume("files", "/");
        doReturn(new FsVolume[]{volume}).when(service).getVolumes();

        Path nested = Files.createDirectories(webapp.resolve("images/public/nested"));
        Files.createFile(nested.resolve("photo.jpg"));
        Files.createFile(webapp.resolve("images/notes.txt"));
        Files.createFile(Files.createDirectory(webapp.resolve("images/public-copy")).resolve("other.jpg"));
        Files.createDirectory(webapp.resolve("unused"));
    }

    @AfterEach
    void tearDown() {
        if (requestContext != null) requestContext.close();
        config.close();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void emptyGrantsKeepListingAndSearchEmpty(boolean disableUpload) {
        config.when(() -> Constants.getBoolean("defaultDisableUpload")).thenReturn(disableUpload);
        assertEquals(List.of(), children("/"));
        assertEquals(List.of(), search());
        assertEquals(!disableUpload, user.isFolderWritable("/images"));
    }

    @Test
    void emptyGrantsShowOnlyExistingExceptionsAndTheirAncestors() {
        config.when(() -> Constants.getStringExecuteMacro("fbrowserAlwaysShowFolders"))
                .thenReturn("/images/public/*\n/unused/missing");
        assertEquals(List.of("images"), children("/"));
        assertEquals(List.of("public"), children("/images"));
        assertEquals(List.of("nested"), children("/images/public"));
        assertEquals(List.of("photo.jpg"), search());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void configuredMountsRemainListedButHideUnassignedContents(boolean disableUpload) {
        config.when(() -> Constants.getBoolean("defaultDisableUpload")).thenReturn(disableUpload);
        config.when(() -> Constants.getStringExecuteMacro("fbrowserAlwaysShowFolders")).thenReturn("/images/public");
        volume = new IwcmActualPageFsVolume("page", "/", "/images/public,/images/public-copy");
        doReturn(new FsVolume[]{volume}).when(service).getVolumes();

        assertEquals(List.of("public", "public-copy"), children("/"));
        assertEquals(List.of(), children("/images/public-copy"));
        assertEquals(List.of("photo.jpg"), search());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void offersFolderSizeOnlyForAccessibleMounts(boolean fastLoading) throws IOException {
        String paths = "/images/public,/images/public-copy";
        config.when(() -> Constants.getBoolean("elfinderUseFastLoading")).thenReturn(fastLoading);
        config.when(() -> Constants.getString("elfinderLibraryFolders")).thenReturn(paths);
        config.when(() -> Constants.getStringExecuteMacro("fbrowserAlwaysShowFolders")).thenReturn("/images/public");
        doReturn(new FsSecurityCheckForAll()).when(service).getSecurityChecker();
        var executor = new TreeCommandExecutor() {
            Map<String, Object> info(FsItem item) throws IOException {
                return getFsItemInfo(new MockHttpServletRequest(), new FsItemEx(item, service));
            }
        };

        var volumes = Map.of("iwcm_1", new IwcmLibraryFsVolume("library", "/"),
                IwcmFsVolume.VOLUME_ID_ACTUAL_PAGE, new IwcmActualPageFsVolume("page", "/", paths));
        for (var entry : volumes.entrySet()) {
            var mounted = entry.getValue();
            doReturn(entry.getKey()).when(service).getVolumeId(mounted);
            FsItem[] folders = mounted.listChildren(mounted.getRoot());
            assertEquals(2, folders.length);
            assertEquals(Boolean.TRUE, executor.info(folders[0]).get("wjFolderSize"));
            var restricted = executor.info(folders[1]);
            assertEquals("/images/public-copy", restricted.get("url"));
            assertEquals(1, restricted.get("read"));
            assertFalse(restricted.containsKey("wjFolderSize"));
            assertFalse(executor.info(mounted.fromPath("/images/public-copy")).containsKey("wjFolderSize"));
        }
    }

    @Test
    void explicitWildcardShowsAllFiles() {
        user.setWritableFolders("*");
        assertAllFilesVisible();
    }

    @Test
    void defaultWildcardShowsAllFiles() {
        config.when(() -> Constants.getStringExecuteMacro("fbrowserDefaultWritableFolders")).thenReturn("*");
        assertAllFilesVisible();
    }

    @Test
    void unrestrictedListingShowsAllFilesWithEmptyGrants() {
        config.when(() -> Constants.getBoolean("fbrowserShowOnlyWritableFolders")).thenReturn(false);
        assertAllFilesVisible();
    }

    private void assertAllFilesVisible() {
        assertEquals(List.of("images", "unused"), children("/"));
        assertEquals(List.of("notes.txt", "other.jpg", "photo.jpg"), search());
    }

    private List<String> children(String path) {
        return Arrays.stream(volume.listChildren(volume.fromPath(path)))
                .map(item -> volume.asFile(item).getName()).sorted().toList();
    }

    private List<String> search() {
        FsItemEx root = new FsItemEx(volume.getRoot(), service);
        return Arrays.stream(service.find(item -> true, root, true)).map(FsItemEx::getName).sorted().toList();
    }
}
