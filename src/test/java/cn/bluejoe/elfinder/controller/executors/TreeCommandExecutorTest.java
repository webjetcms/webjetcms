package cn.bluejoe.elfinder.controller.executors;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import java.util.List;
import java.util.Set;
import org.json.JSONObject;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import cn.bluejoe.elfinder.controller.executor.FsItemEx;
import cn.bluejoe.elfinder.service.FsItem;
import cn.bluejoe.elfinder.service.FsService;
import cn.bluejoe.elfinder.service.FsVolume;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;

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
