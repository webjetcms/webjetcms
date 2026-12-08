package sk.iway.iwcm.system;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.ErrorResolution;
import net.sourceforge.stripes.action.FileBean;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.i18n.Prop;

class ConfImportActionTest
{
    @TempDir Path temp;
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final ConfImportAction action = new ConfImportAction();
    private final Identity user = mock(Identity.class);
    private Path upload;

    @BeforeEach
    void setUp() throws Exception
    {
        ActionBeanContext context = new ActionBeanContext();
        context.setRequest(request);
        action.setContext(context);
        request.getSession().setAttribute(Constants.USER_KEY, user);
        when(user.isAdmin()).thenReturn(true);
        upload = Files.writeString(temp.resolve("upload"), "test contents");
    }

    private String save(String name, String directory)
    {
        request.removeAttribute("file_name");
        request.removeAttribute("successful");
        try (MockedStatic<Tools> tools = mockStatic(Tools.class))
        {
            tools.when(() -> Tools.getRealPath(directory)).thenReturn(temp.resolve("staging").toString());
            action.setXmlFile(new FileBean(upload.toFile(), "application/octet-stream", name));
            action.saveFile();
            return (String) request.getAttribute("file_name");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Settings.XML", "folder%2FSettings.XML", "folder%5CSettings.XML"})
    void configurationPreviewUsesOnlyItsOwnUpload(String name) throws Exception
    {
        when(user.isEnabledItem("menuConfig")).thenReturn(true);
        String id = save(name, "/WEB-INF/tmp/");
        String anotherId = save(name, "/WEB-INF/tmp/");
        assertNotNull(id);
        assertNotNull(anotherId);
        assertNotEquals(id, anotherId);
        assertNotEquals(name, id);
        PendingConfImport pending = PendingConfImport.find(request.getSession(), id);
        assertNotNull(pending);
        try (InputStream input = pending.openStream())
        {
            assertArrayEquals(Files.readAllBytes(upload), input.readAllBytes());
        }
        assertNull(PendingConfImport.find(new MockHttpSession(), id));
        Path unrelated = Files.createFile(temp.resolve("staging/unrelated.xml"));
        assertNull(PendingConfImport.find(request.getSession(), unrelated.getFileName().toString()));
        assertNull(PendingConfImport.find(request.getSession(), unrelated.toString()));

        pending.delete(request.getSession());
        assertNull(PendingConfImport.find(request.getSession(), id));
        assertFalse(Files.exists(temp.resolve("staging").resolve(id)));
        assertTrue(Files.exists(unrelated));
        assertNotNull(PendingConfImport.find(request.getSession(), anotherId));
        request.getSession().invalidate();
        assertFalse(Files.exists(temp.resolve("staging").resolve(anotherId)));
    }

    @Test
    void archiveAcceptsZipWithArchivePermission()
    {
        String directory = "/files/archiv/tmp/";
        request.setAttribute("writePath", directory);
        when(user.isEnabledItem("menuFileArchivImportFiles")).thenReturn(true);
        assertNull(save("settings.xml", directory));
        String name = save("Export.ZIP", directory);
        assertNotNull(name);
        assertTrue(name.endsWith(".zip"));
        assertTrue(Files.isRegularFile(temp.resolve("staging").resolve(name)));
        assertNull(PendingConfImport.find(request.getSession(), name));
    }

    @Test
    void configurationRejectsZip()
    {
        when(user.isEnabledItem("menuConfig")).thenReturn(true);
        assertNull(save("archive.zip", "/WEB-INF/tmp/"));
        assertFalse(Files.exists(temp.resolve("staging")));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void actionChecksThePermissionOfTheSelectedImport(boolean archive)
    {
        if (archive) request.setAttribute("writePath", "/files/archiv/tmp/");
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
