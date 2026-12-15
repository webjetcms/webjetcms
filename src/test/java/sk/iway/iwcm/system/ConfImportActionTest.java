package sk.iway.iwcm.system;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.ErrorResolution;
import net.sourceforge.stripes.action.FileBean;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.sync.export.SyncImportStorage;

class ConfImportActionTest
{
    @TempDir Path temp;
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final ConfImportAction action = new ConfImportAction();
    private final Identity user = mock(Identity.class);
    private Path upload;
    private MockedStatic<Constants> constants;

    @BeforeEach
    void setUp() throws Exception
    {
        ActionBeanContext context = new ActionBeanContext();
        context.setRequest(request);
        action.setContext(context);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        when(user.isAdmin()).thenReturn(true);
        when(user.getUserId()).thenReturn(41);
        upload = Files.writeString(temp.resolve("upload"), "test contents");
        constants = mockStatic(Constants.class);
        constants.when(() -> Constants.getStringExecuteMacro("syncExportStorageDir")).thenReturn(temp.resolve("staging").toString());
    }

    @AfterEach
    void tearDown()
    {
        constants.close();
    }

    private String save(String name)
    {
        request.removeAttribute("file_name");
        request.removeAttribute("successful");
        action.setXmlFile(new FileBean(upload.toFile(), "application/octet-stream", name));
        action.saveFile();
        return (String) request.getAttribute("file_name");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Settings.XML", "folder%2FSettings.XML", "folder%5CSettings.XML"})
    void configurationPreviewUsesOnlyItsOwnUpload(String name) throws Exception
    {
        when(user.isEnabledItem("menuConfig")).thenReturn(true);
        String id = save(name);
        String anotherId = save(name);
        assertNotNull(id);
        assertNotNull(anotherId);
        assertNotEquals(id, anotherId);
        assertNotEquals(name, id);
        request.getSession().invalidate();
        Path root = temp.resolve("staging");
        Path first = SyncImportStorage.findConfiguration(user, id);
        Path other = SyncImportStorage.findConfiguration(user, anotherId);
        assertNotNull(first);
        assertNotNull(other);
        assertEquals(root.resolve("import-config-" + id), first.getParent());
        assertEquals(root.resolve("import-config-" + anotherId), other.getParent());
        assertNotEquals(first.getParent(), other.getParent());
        assertTrue(Files.isRegularFile(other));
        assertArrayEquals(Files.readAllBytes(upload), Files.readAllBytes(first));
        assertNull(SyncImportStorage.findConfiguration(user, first.toString()));

        Identity otherAdmin = mock(Identity.class);
        when(otherAdmin.isAdmin()).thenReturn(true);
        when(otherAdmin.isEnabledItem("menuConfig")).thenReturn(true);
        when(otherAdmin.getUserId()).thenReturn(42);
        assertNull(SyncImportStorage.findConfiguration(otherAdmin, id));
        when(user.isEnabledItem("menuConfig")).thenReturn(false);
        assertNull(SyncImportStorage.findConfiguration(user, id));
    }

    @Test
    void failedConfigurationUploadRemovesItsWorkspace() throws IOException
    {
        when(user.isEnabledItem("menuConfig")).thenReturn(true);
        InputStream brokenUpload = new InputStream() {
            @Override public int read() throws IOException { throw new IOException("Upload interrupted"); }
        };
        assertThrows(IOException.class, () -> SyncImportStorage.storeConfiguration(user, brokenUpload));
        try (var directories = Files.list(temp.resolve("staging")))
        {
            assertEquals(0, directories.count());
        }
    }

    @Test
    void archiveUnpacksLegacyZipForItsUploaderAndDomain() throws IOException
    {
        request.setAttribute("fileArchiveImport", Boolean.TRUE);
        when(user.isEnabledItem("menuFileArchivImportFiles")).thenReturn(true);
        try (var domains = mockStatic(CloudToolsForCore.class))
        {
            domains.when(CloudToolsForCore::getDomainId).thenReturn(1);
            assertNull(save("settings.xml"));
            assertNull(save("invalid.zip"));
            try (var directories = Files.list(temp.resolve("staging"))) {
                assertEquals(0, directories.count());
            }
            upload = Files.copy(Path.of("src/test/webapp/tests/apps/file-archive/docs/rollback_import.zip"), temp.resolve("legacy.zip"));
            String id = save("Export.ZIP");
            Path workspace = SyncImportStorage.findFileArchive(user, id);
            assertNotNull(workspace);
            assertEquals(temp.resolve("staging"), workspace.getParent());
            assertTrue(Files.isRegularFile(workspace.resolve("archive_file_test_fourth.pdf")));
            assertNotEquals(id, save("Export.ZIP"));
            when(user.getUserId()).thenReturn(42);
            assertNull(SyncImportStorage.findFileArchive(user, id));
            when(user.getUserId()).thenReturn(41);
            domains.when(CloudToolsForCore::getDomainId).thenReturn(2);
            assertNull(SyncImportStorage.findFileArchive(user, id));
        }
    }

    @Test
    void configurationRejectsZip()
    {
        when(user.isEnabledItem("menuConfig")).thenReturn(true);
        assertNull(save("archive.zip"));
        assertFalse(Files.exists(temp.resolve("staging")));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void actionChecksThePermissionOfTheSelectedImport(boolean archive)
    {
        if (archive) request.setAttribute("fileArchiveImport", Boolean.TRUE);
        when(user.isEnabledItem(archive ? "menuConfig" : "menuFileArchivImportFiles")).thenReturn(true);
        action.setXmlFile(new FileBean(upload.toFile(), "application/octet-stream", archive ? "export.zip" : "export.xml"));
        try (MockedStatic<Prop> props = mockStatic(Prop.class))
        {
            props.when(() -> Prop.getInstance(request)).thenReturn(mock(Prop.class));
            assertEquals(403, assertInstanceOf(ErrorResolution.class, action.saveFile()).getErrorCode());
        }
        assertNull(request.getAttribute("successful"));
    }
}
