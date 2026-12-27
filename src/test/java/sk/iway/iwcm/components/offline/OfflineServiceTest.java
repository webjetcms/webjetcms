package sk.iway.iwcm.components.offline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import jakarta.servlet.ServletContext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.UnzipUtility;

@Isolated
class OfflineServiceTest {
    @Test
    void exportsRelativePathsThatCanBeExtractedByWebJet(@TempDir Path webRoot) throws IOException {
        Files.writeString(Files.createDirectories(webRoot.resolve("files/docs")).resolve("report.txt"), "Report");
        Files.writeString(Files.createDirectory(webRoot.resolve("css")).resolve("style.css"),
                "body { background:url(/images/logo.png); }");
        Files.writeString(Files.createDirectory(webRoot.resolve("html")).resolve("page.html"), "<p>Page</p>");

        ServletContext previous = Constants.getServletContext();
        try (PrintWriter output = new PrintWriter(Writer.nullWriter())) {
            Constants.setServletContext(new MockServletContext(webRoot.toUri().toString()));
            new OfflineService().makeZipArchive(output, "files,css", "https://example.invalid");
        } finally {
            Constants.setServletContext(previous);
        }

        Path archive;
        try (var archives = Files.newDirectoryStream(webRoot, "offline-*.zip")) {
            archive = archives.iterator().next();
        }
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            assertEquals(List.of("css/style.css", "files/docs/report.txt", "html/blank.htm",
                    "html/page.html", "index-offline.htm"),
                    zip.stream().map(ZipEntry::getName).sorted().toList());
        }

        Path extracted = webRoot.resolve("extracted");
        UnzipUtility.unzip(archive.toFile(), extracted.toFile());
        assertEquals("Report", Files.readString(extracted.resolve("files/docs/report.txt")));
        assertEquals("body { background:url(../images/logo.png); }", Files.readString(extracted.resolve("css/style.css")));
        assertEquals("<p>Page</p>", Files.readString(extracted.resolve("html/page.html")));
        assertTrue(Files.readString(extracted.resolve("index-offline.htm")).contains("html/blank.htm"));
        assertTrue(Files.isRegularFile(extracted.resolve("html/blank.htm")));
    }
}
