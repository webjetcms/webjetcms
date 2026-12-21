package cn.bluejoe.elfinder.controller.executors;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Set;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import cn.bluejoe.elfinder.controller.executor.FsItemEx;
import cn.bluejoe.elfinder.service.FsItem;
import cn.bluejoe.elfinder.service.FsService;
import cn.bluejoe.elfinder.service.FsVolume;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.system.elfinder.IwcmFsVolume;

class TreeCommandExecutorTest {
    @ParameterizedTest
    @CsvSource({"pages, root, false, true", "pages, other-domain-folder, true, false",
            "iwcm_2, root, false, false", "iwcm_2, root, true, true"})
    void recursiveSearchRequiresAnAuthorizedVolumeRoot(String volumeId, String target, boolean fileBrowser, boolean allowed) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        Identity user = mock(Identity.class);
        when(user.isDisabledItem("menuFbrowser")).thenReturn(!fileBrowser);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        request.setParameter("target", target);
        request.setParameter("treeSearchValue", "photos");

        FsService fs = mock(FsService.class, RETURNS_DEEP_STUBS);
        FsItem root = fs.fromHash("root");
        FsItem item = fs.fromHash(target);
        FsVolume volume = item.getVolume();
        when(volume.getRoot()).thenReturn(root);
        when(fs.getHash(root)).thenReturn("root");
        when(fs.getVolumeId(volume)).thenReturn(volumeId);
        when(volume.isFolder(item)).thenReturn(true);
        when(fs.getSecurityChecker().isReadable(fs, item)).thenReturn(true);
        when(volume.listChildren(item)).thenReturn(new FsItem[0]);

        JSONObject response = new JSONObject();
        new TreeCommandExecutor().execute(fs, request, null, response);
        assertEquals(allowed ? "" : "errPerm", response.optString("error"));
        verify(volume, times(allowed ? 1 : 0)).listChildren(item);
    }

    @Test void matchesTheDisplayedVolumeNameAndNeverDescendsIntoLinkedFolders() throws Exception {
        FsItemEx link = folder("Linked", folder("Photos"));
        when(link.hasSymbolicLink()).thenReturn(true);
        FsItemEx root = folder("physical-dir", link);
        when(root.isRoot()).thenReturn(true);
        when(root.getVolumnName()).thenReturn("Kniz\u030Cnica");

        assertEquals(Set.of("physical-dir"), TreeCommandExecutor.searchFolders(root, "Kniznica", "equals").matches());
        assertEquals(Set.of(), TreeCommandExecutor.searchFolders(root, "physical-dir", "equals").matches());
        assertEquals(Set.of(), TreeCommandExecutor.searchFolders(root, "Photos", "equals").matches());
        verify(link, never()).listChildren();
    }

    @Test void advertisesFolderSizeOnlyForScannableFolders() throws Exception {
        var executor = new TreeCommandExecutor() {
            boolean offersSize(FsItemEx item) throws IOException {
                return getFsItemInfo(new MockHttpServletRequest(), item).containsKey("wjFolderSize");
            }
        };
        FsItemEx item = folder("Photos");
        FsItemEx parent = folder("Root");
        IwcmFsVolume volume = mock(IwcmFsVolume.class);
        when(item.getParent()).thenReturn(parent);
        when(item.getVolume()).thenReturn(volume);
        when(item.getVolumeId()).thenReturn("iwcm_1");
        when(item.getMimeType()).thenReturn("directory");
        assertTrue(executor.offersSize(item));
        when(item.hasSymbolicLink()).thenReturn(true);
        assertFalse(executor.offersSize(item));
    }

    @Test void returnsAConnectorErrorWhenRemoteStorageCannotListTheTree() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession().setAttribute(Constants.USER_KEY, mock(Identity.class));
        request.setParameter("target", "root");
        request.setParameter("treeSearchValue", "photos");
        FsService fs = mock(FsService.class, RETURNS_DEEP_STUBS);
        FsItem root = fs.fromHash("root");
        FsVolume volume = root.getVolume();
        when(volume.getRoot()).thenReturn(root);
        when(fs.getHash(root)).thenReturn("root");
        when(volume.isFolder(root)).thenReturn(true);
        when(fs.getSecurityChecker().isReadable(fs, root)).thenReturn(true);
        when(volume.listChildren(root)).thenThrow(new UncheckedIOException(new IOException("Storage unavailable")));

        JSONObject response = new JSONObject();
        new TreeCommandExecutor().execute(fs, request, null, response);
        assertEquals("errOpen", response.getString("error"));
    }

    @ParameterizedTest @CsvSource({"OBRAZ, contains, true", "zlte, startwith, true", "obrazky, endwith, true",
            "zlte obrazky, equals, true", "obrazky, equals, false", "secret, contains, false"})
    void searchesReadableFoldersWithAncestorsAndSkipsCycles(String query, String mode, boolean matches) throws Exception {
        FsItemEx parent = folder("Parent", folder("Žlté obrázky"));
        FsItemEx denied = folder("Secret"), file = mock(FsItemEx.class);
        FsItemEx root = folder("Root", parent, denied, file);
        when(root.listChildren()).thenReturn(List.of(parent, denied, file, root));
        when(denied.isReadable(denied)).thenReturn(false);
        var result = TreeCommandExecutor.searchFolders(root, query, mode);
        assertEquals(matches ? Set.of("Žlté obrázky") : Set.of(), result.matches());
        assertEquals(matches ? Set.of("Root", "Parent", "Žlté obrázky") : Set.of(), result.folders().keySet());
        verify(denied, never()).listChildren();
        verify(file, never()).listChildren();
        verify(root, times(1)).listChildren();
    }
    private FsItemEx folder(String name, FsItemEx... children) throws Exception {
        FsItemEx folder = mock(FsItemEx.class);
        when(folder.getHash()).thenReturn(name);
        when(folder.getPath()).thenReturn("/" + name);
        when(folder.getName()).thenReturn(name);
        when(folder.isFolder()).thenReturn(true);
        when(folder.isReadable(folder)).thenReturn(true);
        when(folder.listChildren()).thenReturn(List.of(children));
        return folder;
    }
}
