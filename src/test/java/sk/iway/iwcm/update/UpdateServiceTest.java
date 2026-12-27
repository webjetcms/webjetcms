package sk.iway.iwcm.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.zip.ZipInputStream;

class UpdateServiceTest {
    @Test
    void streamsLargeUpdateAndDetectsADifferenceInTheLastByte(@TempDir Path webRoot) throws Exception {
        Path update = Files.createDirectories(webRoot.resolve("WEB-INF/update/upload-test"));
        Path local = webRoot.resolve("large.bin");
        // With a 64 MiB test heap, neither file fits in a single byte array.
        byte[] block = new byte[64 * 1024];
        try (var original = Files.newOutputStream(local);
                var zip = new ZipOutputStream(Files.newOutputStream(update.resolve("archive.dat")))) {
            zip.putNextEntry(new ZipEntry("large.bin"));
            for (int i = 0; i < 1024; i++) {
                block[0] = (byte) i;
                original.write(block);
                zip.write(block);
            }
            original.write(1);
            zip.write(2);
        }

        prepareUploadedUpdate(webRoot);

        Path replacement = update.resolve("large.bin");
        assertEquals(Files.size(local), Files.size(replacement));
        assertEquals(Files.size(local) - 1, Files.mismatch(local, replacement));
        assertEquals(-1L, Files.mismatch(local, update.resolveSibling("upload-test_backup/large.bin")));
    }

    @Test
    void preparesUploadedUpdateWhenEntrySizeIsUnknown(@TempDir Path webRoot) throws Exception {
        Path update = Files.createDirectories(webRoot.resolve("WEB-INF/update/upload-test"));
        Path archive = update.resolve("archive.dat");
        Files.writeString(webRoot.resolve("changed.txt"), "original");
        Files.writeString(webRoot.resolve("same.txt"), "unchanged");
        String replacement = "updated ".repeat(2048);
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("changed.txt"));
            zip.write(replacement.getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry("same.txt"));
            zip.write("unchanged".getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry("new.txt"));
            zip.write("new".getBytes(StandardCharsets.UTF_8));
        }
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
            assertEquals(-1L, zip.getNextEntryForExtraction().getSize());
        }

        prepareUploadedUpdate(webRoot);

        assertFalse(Files.exists(archive));
        assertEquals(replacement, Files.readString(update.resolve("changed.txt")));
        assertEquals("original", Files.readString(update.resolveSibling("upload-test_backup/changed.txt")));
        assertFalse(Files.exists(update.resolve("same.txt")));
        assertEquals("new", Files.readString(update.resolve("new.txt")));
    }

    @Test
    void keepsIdenticalLibrariesAndDiscardsOtherUnchangedFiles(@TempDir Path webRoot) throws Exception {
        Path update = Files.createDirectories(webRoot.resolve("WEB-INF/update/upload-test"));
        Path library = Files.createDirectories(webRoot.resolve("WEB-INF/lib")).resolve("example.jar");
        Files.writeString(library, "library");
        Path unchanged = Files.writeString(webRoot.resolve("same.txt"), "unchanged");
        try (var zip = new ZipOutputStream(Files.newOutputStream(update.resolve("archive.dat")))) {
            zip.putNextEntry(new ZipEntry("same.txt"));
            Files.copy(unchanged, zip);
            zip.putNextEntry(new ZipEntry("WEB-INF/lib/example.jar"));
            Files.copy(library, zip);
        }

        prepareUploadedUpdate(webRoot);

        try (var files = Files.walk(update)) {
            assertEquals(List.of(update.resolve("WEB-INF/lib/example.jar")), files.filter(Files::isRegularFile).toList());
        }
        assertEquals(-1L, Files.mismatch(library, update.resolve("WEB-INF/lib/example.jar")));
        assertEquals(-1L, Files.mismatch(library, update.resolveSibling("upload-test_backup/WEB-INF/lib/example.jar")));
        assertFalse(Files.exists(update.resolveSibling("upload-test_backup/same.txt")));
    }

    @Test
    void discardsPendingFileIfBackupFails(@TempDir Path webRoot) throws Exception {
        Path update = Files.createDirectories(webRoot.resolve("WEB-INF/update/upload-test"));
        Path archive = update.resolve("archive.dat");
        Path local = Files.writeString(webRoot.resolve("changed.txt"), "original");
        Files.writeString(update.resolveSibling("upload-test_backup"), "blocks backup directory creation");
        try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("changed.txt"));
            zip.write("changed".getBytes(StandardCharsets.UTF_8));
        }

        String response = prepareUploadedUpdate(webRoot);

        assertTrue(response.contains("Error:"));
        assertEquals("original", Files.readString(local));
        try (var files = Files.list(update)) {
            assertEquals(List.of(archive), files.toList());
        }
    }

    private static String prepareUploadedUpdate(Path webRoot) throws Exception {
        var context = new MockServletContext(webRoot.toUri().toString());
        var request = new MockHttpServletRequest(context);
        var response = new MockHttpServletResponse();
        Identity admin = new Identity();
        admin.setAdmin(true);
        request.getSession().setAttribute(Constants.USER_KEY, admin);

        String modules = "<java class='java.beans.XMLDecoder'><object class='java.util.Hashtable'/></java>";
        var connection = mock(HttpURLConnection.class);
        when(connection.getInputStream()).thenReturn(new ByteArrayInputStream(modules.getBytes(StandardCharsets.UTF_8)));
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS);
                var tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
                var props = mockStatic(Prop.class)) {
            constants.when(Constants::getServletContext).thenReturn(context);
            tools.when(() -> Tools.openDownloadConnection(anyString())).thenReturn(connection);
            props.when(() -> Prop.getInstance(request)).thenReturn(mock(Prop.class));

            UpdateService.prepareUpdate("upload-test", request, response, true);
        }
        return response.getContentAsString();
    }
}
