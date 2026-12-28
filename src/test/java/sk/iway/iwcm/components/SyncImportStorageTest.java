package sk.iway.iwcm.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;

import javax.servlet.ServletContext;

import org.apache.commons.compress.archivers.ArchiveEntry;
import org.apache.commons.compress.archivers.ArchiveOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.fileupload.FileItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.io.IwcmFile;

@Isolated
class SyncImportStorageTest {
    private static final Path IMPORT_JSP = Path.of("src/main/webapp/components/sync/import_result.jsp");

    @TempDir
    Path webRoot;

    @Test
    void jspKeepsUploadAndConfirmationBoundToTheServerDirectory() throws IOException {
        String jsp = Files.readString(IMPORT_JSP);
        var directories = Pattern.compile("\\bString\\s+tmpDir\\s*=\\s*([^;]+);").matcher(jsp);

        assertEquals(List.of("SyncImportStorage.start(session)", "SyncImportStorage.get(session)"),
                directories.results().map(match -> match.group(1).trim()).toList());
        assertTrue(jsp.contains("SyncImportStorage.source(session, selectedFiles[i])"));
        assertTrue(jsp.contains("SyncImportStorage.clear(session)"));
        assertFalse(jsp.contains("\"tmpDir\""), "The JSP must not accept a client-supplied tmpDir");
    }

    @ParameterizedTest
    @ValueSource(strings = { "zip", "tgz" })
    void encodedTraversalInUploadNameDoesNotChooseExtractionDirectory(String format) throws IOException {
        ServletContext previousContext = Constants.getServletContext();
        String previousPath = Constants.getString("importArchivePath");
        MockHttpSession session = new MockHttpSession();
        Path victim = Files.createDirectory(webRoot.resolve("victim_" + format));
        Path marker = Files.writeString(victim.resolve("marker.txt"), "keep");
        try {
            Constants.setServletContext(new MockServletContext(webRoot.toUri().toString()));
            Constants.setString("importArchivePath", "/import");
            FileItem archive = archive("%2e%2e%2fvictim." + format, format);
            String directory = SyncImportStorage.start(session);
            List<IwcmFile> files = "zip".equals(format)
                    ? ImportExport.importFromZip(archive, directory, null)
                    : ImportExport.importFromTgz(archive, directory, null);

            assertTrue(directory.matches("/import/[0-9a-f-]{36}"));
            assertEquals(List.of(directory + "/docs/file.txt"),
                    files.stream().map(IwcmFile::getVirtualPath).toList());
            assertEquals("keep", Files.readString(marker));
            assertEquals("content", Files.readString(webRoot.resolve(directory.substring(1)).resolve("docs/file.txt")));
        } finally {
            SyncImportStorage.clear(session);
            Constants.setString("importArchivePath", previousPath);
            Constants.setServletContext(previousContext);
        }
    }

    @Test
    void forgedTmpDirCannotChangeConfirmationSourceOrCleanup() throws IOException {
        ServletContext previousContext = Constants.getServletContext();
        String previousPath = Constants.getString("importArchivePath");
        MockHttpSession session = new MockHttpSession();
        Path forged = Files.createDirectory(webRoot.resolve("forged"));
        Path marker = Files.writeString(forged.resolve("marker.txt"), "keep");
        try {
            Constants.setServletContext(new MockServletContext(webRoot.toUri().toString()));
            Constants.setString("importArchivePath", "/import");
            String directory = SyncImportStorage.start(session);
            ImportExport.importFromZip(archive("normal.zip", "zip"), directory, null);

            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setSession(session);
            request.setParameter("tmpDir", "/forged");
            request.setParameter("selectedFiles", "/docs/file.txt");
            IwcmFile imported = SyncImportStorage.source(request.getSession(), request.getParameter("selectedFiles"));
            assertEquals(directory + "/docs/file.txt", imported.getVirtualPath());
            assertTrue(FileTools.copyFile(imported, IwcmFile.fromVirtualPath("/docs/file.txt")));
            assertEquals("content", Files.readString(webRoot.resolve("docs/file.txt")));
            assertTrue(SyncImportStorage.clear(request.getSession()));
            assertEquals("keep", Files.readString(marker));
            assertFalse(Files.exists(webRoot.resolve(directory.substring(1))));
            assertNull(SyncImportStorage.get(session));
        } finally {
            SyncImportStorage.clear(session);
            Constants.setString("importArchivePath", previousPath);
            Constants.setServletContext(previousContext);
        }
    }

    private FileItem archive(String uploadName, String format) throws IOException {
        Path source = Files.writeString(webRoot.resolve("source.txt"), "content");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ArchiveOutputStream<?> output = "zip".equals(format) ? new ZipArchiveOutputStream(bytes)
                : new TarArchiveOutputStream(new GZIPOutputStream(bytes))) {
            writeEntry(output, source);
        }
        FileItem item = mock(FileItem.class);
        when(item.getName()).thenReturn(uploadName);
        when(item.getInputStream()).thenReturn(new ByteArrayInputStream(bytes.toByteArray()));
        return item;
    }

    private <E extends ArchiveEntry> void writeEntry(ArchiveOutputStream<E> output, Path source) throws IOException {
        output.putArchiveEntry(output.createArchiveEntry(source, "docs/file.txt"));
        Files.copy(source, output);
        output.closeArchiveEntry();
    }
}
