package sk.iway.iwcm.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import jakarta.servlet.ServletContext;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;

@Isolated
class FileIndexerToolsTest {
    @ParameterizedTest
    @CsvSource({ "docs/last.txt, true", "docs/report..final.txt, false" })
    void cleansOnlyCurrentArchiveDirectoryAfterIndexing(String lastEntry, boolean indexed, @TempDir Path webRoot)
            throws IOException {
        Path indexer = webRoot.resolve("WEB-INF/tmp/fileindexer");
        Path other = Files.createDirectories(indexer.resolve("other"));
        Path marker = Files.writeString(other.resolve("keep.txt"), "original");
        Path archive = Files.createDirectory(webRoot.resolve("files")).resolve("reports.zip");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            for (String name : List.of("docs/first.txt", lastEntry)) {
                zip.putNextEntry(new ZipEntry(name));
                zip.write(name.getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }

        ServletContext previous = Constants.getServletContext();
        try {
            Constants.setServletContext(new MockServletContext(webRoot.toUri().toString()));
            String data = FileIndexerTools.getData("/files/reports.zip", archive.toString(), null, ".zip");
            assertEquals(indexed, data.contains("docs/first.txt"));
        } finally {
            Constants.setServletContext(previous);
        }

        assertEquals("original", Files.readString(marker));
        try (var directories = Files.list(indexer)) {
            assertEquals(List.of(other), directories.toList());
        }
    }
}
