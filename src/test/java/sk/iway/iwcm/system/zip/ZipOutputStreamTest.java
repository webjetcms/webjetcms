package sk.iway.iwcm.system.zip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

import jakarta.servlet.ServletContext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.common.FileIndexerTools;

@Isolated
class ZipOutputStreamTest {
    @Test
    void writesWindowsPathsWithForwardSlashesForIndexing(@TempDir Path webRoot) throws IOException {
        Path archive = Files.createDirectory(webRoot.resolve("files")).resolve("reports.zip");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("docs\\report.txt"));
            zip.write("Quarterly results".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }

        try (ZipFile zip = new ZipFile(archive.toFile())) {
            assertEquals("docs/report.txt", zip.entries().nextElement().getName());
        }

        ServletContext previous = Constants.getServletContext();
        try {
            Constants.setServletContext(new MockServletContext(webRoot.toUri().toString()));
            String data = FileIndexerTools.getData("/files/reports.zip", archive.toString(), null, ".zip");
            assertTrue(data.contains("Quarterly results"));
        } finally {
            Constants.setServletContext(previous);
        }
    }

    @Test
    void rejectsDuplicateEntriesWithDifferentSeparators() throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(OutputStream.nullOutputStream())) {
            zip.putNextEntry(new ZipEntry("docs\\report.txt"));
            zip.closeEntry();
            assertThrows(ZipException.class, () -> zip.putNextEntry(new ZipEntry("docs/report.txt")));
        }
    }
}
