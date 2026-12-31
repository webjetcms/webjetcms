package sk.iway.iwcm.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPOutputStream;

import jakarta.servlet.ServletContext;

import org.apache.commons.compress.archivers.ArchiveEntry;
import org.apache.commons.compress.archivers.ArchiveOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.fileupload2.core.FileItem;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.io.IwcmFile;

@Isolated
class ImportExportTest {
    @TempDir
    Path webRoot;

    @ParameterizedTest
    @ValueSource(strings = { "zip", "tgz" })
    void skipsEntriesOutsideImportDirectoryAndKeepsValidFiles(String format) throws IOException {
        Path existing = Files.writeString(webRoot.resolve("existing.txt"), "original");

        List<IwcmFile> imported = importFiles(format, "first.txt", "../existing.txt",
                "../import-other/new.txt", "%2e%2e/encoded/new.txt", "docs/last.txt");

        assertEquals("original", Files.readString(existing));
        assertFalse(Files.exists(webRoot.resolve("import-other")));
        assertFalse(Files.exists(webRoot.resolve("encoded")));
        assertEquals(List.of("/import/first.txt", "/import/docs/last.txt"),
                imported.stream().map(IwcmFile::getVirtualPath).toList());
        assertEquals("content", Files.readString(webRoot.resolve("import/docs/last.txt")));
    }

    @ParameterizedTest
    @ValueSource(strings = { "zip", "tgz" })
    void skipsEntriesUnderSymlinkPointingOutsideImportDirectory(String format) throws IOException {
        Path outside = Files.createDirectory(webRoot.resolve("outside"));
        Path directory = Files.createDirectory(webRoot.resolve("import"));
        try {
            Files.createSymbolicLink(directory.resolve("link"), outside);
        } catch (IOException | UnsupportedOperationException e) {
            assumeTrue(false, "Symbolic links unavailable: " + e.getMessage());
        }

        List<IwcmFile> imported = importFiles(format, "link/nested/file.txt", "allowed.txt");

        assertFalse(Files.exists(outside.resolve("nested")));
        assertEquals(List.of("/import/allowed.txt"), imported.stream().map(IwcmFile::getVirtualPath).toList());
    }

    private List<IwcmFile> importFiles(String format, String... names) throws IOException {
        boolean zip = "zip".equals(format);
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (ArchiveOutputStream<?> out = zip ? new ZipArchiveOutputStream(data)
                : new TarArchiveOutputStream(new GZIPOutputStream(data))) {
            writeEntries(out, names);
        }
        FileItem<?> archive = mock(FileItem.class);
        when(archive.getInputStream()).thenReturn(new ByteArrayInputStream(data.toByteArray()));

        ServletContext previous = Constants.getServletContext();
        try {
            Constants.setServletContext(new MockServletContext(webRoot.toUri().toString()));
            return zip ? ImportExport.importFromZip(archive, "/import", null)
                    : ImportExport.importFromTgz(archive, "/import", null);
        } finally {
            Constants.setServletContext(previous);
        }
    }

    private <E extends ArchiveEntry> void writeEntries(ArchiveOutputStream<E> out, String[] names) throws IOException {
        Path source = Files.writeString(webRoot.resolve("source.txt"), "content");
        for (String name : names) {
            out.putArchiveEntry(out.createArchiveEntry(source, name));
            Files.copy(source, out);
            out.closeArchiveEntry();
        }
    }
}
