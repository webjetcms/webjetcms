package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.system.zip.ZipInputStream;

class FileToolsArchiveEntryTest {
    @TempDir
    Path root;

    @Test
    void resolvesNestedFilesWithoutCreatingDirectories() throws IOException {
        File directory = root.resolve("import").toFile();
        assertEquals(new File(directory, "docs/file.txt").getCanonicalFile(),
                FileTools.resolveArchiveEntry(directory, "docs/file.txt"));
        assertFalse(Files.exists(directory.toPath()));
    }

    @ParameterizedTest
    @ValueSource(strings = { ".", "./", "../import-other/file.txt", "/file.txt", "C:\\file.txt", "folder\\file.txt" })
    void rejectsInvalidDestinations(String name) {
        File directory = root.resolve("import").toFile();
        assertThrows(IOException.class, () -> FileTools.resolveArchiveEntry(directory, name));
    }

    @Test
    void extractsNestedFilesAndEmptyDirectories() throws IOException {
        Path archive = zip("empty/", "docs/nested/file.txt", "last.txt");
        Path directory = root.resolve("import");
        UnzipUtility.unzip(archive.toFile(), directory.toFile());

        assertTrue(Files.isDirectory(directory.resolve("empty")));
        assertEquals("docs/nested/file.txt", Files.readString(directory.resolve("docs/nested/file.txt")));
        assertEquals("last.txt", Files.readString(directory.resolve("last.txt")));
    }

    @Test
    void skipsRootDirectoryMarkerAndExtractsItsContents() throws IOException {
        Path archive = zip("./", "./empty/", "./docs/report.txt");
        Path directory = root.resolve("import");
        UnzipUtility.unzip(archive.toFile(), directory.toFile());

        assertTrue(Files.isDirectory(directory.resolve("empty")));
        assertEquals("./docs/report.txt", Files.readString(directory.resolve("docs/report.txt")));
    }

    @Test
    void preservesRootMarkerForRegularReadsButSkipsItDuringExtraction() throws IOException {
        Path archive = zip("./");
        try (ZipInputStream input = new ZipInputStream(Files.newInputStream(archive))) {
            assertEquals("./", input.getNextEntry().getName());
        }
        try (ZipInputStream input = new ZipInputStream(Files.newInputStream(archive))) {
            assertNull(input.getNextEntryForExtraction());
        }
    }

    @Test
    void rejectsInvalidZipEntryWithoutOverwritingAFileWithTheSameBaseName() throws IOException {
        Path directory = Files.createDirectory(root.resolve("import"));
        Path existing = Files.writeString(directory.resolve("file.txt"), "original");
        Path archive = zip("../other/file.txt");

        assertThrows(IOException.class, () -> UnzipUtility.unzip(archive.toFile(), directory.toFile()));
        assertFalse(Files.exists(root.resolve("other")));
        assertEquals("original", Files.readString(existing));
    }

    private Path zip(String... names) throws IOException {
        Path archive = root.resolve("files.zip");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            for (String name : names) {
                ZipEntry entry = new ZipEntry(name);
                zip.putNextEntry(entry);
                if (!entry.isDirectory()) zip.write(name.getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return archive;
    }
}
