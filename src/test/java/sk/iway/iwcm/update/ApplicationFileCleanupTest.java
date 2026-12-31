package sk.iway.iwcm.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

class ApplicationFileCleanupTest {
    @TempDir Path temp;
    private Path root;
    private Path sibling;
    private ApplicationFileCleanup cleanup;

    @BeforeEach
    void setUp() throws IOException {
        root = Files.createDirectory(temp.resolve("webjet")).toRealPath();
        sibling = Files.createDirectory(temp.resolve("webjet-backup")).toRealPath();
        cleanup = new ApplicationFileCleanup(root, entry -> true);
    }

    @Test
    void onlySelectsDirectoriesInsideTheApplication() throws IOException {
        Path section = Files.createDirectory(root.resolve("section"));
        assertEquals(root, cleanup.resolveVersionDirectory(null));
        assertEquals(section, cleanup.resolveVersionDirectory("section"));
        assertEquals(section, cleanup.resolveVersionDirectory(section.toString()));
        assertThrows(IllegalArgumentException.class, () -> cleanup.resolveVersionDirectory(sibling.toString()));
        assertThrows(IllegalArgumentException.class, () -> cleanup.resolveVersionDirectory(root.relativize(sibling).toString()));
        assertThrows(IllegalArgumentException.class, () -> cleanup.resolveVersionDirectory(" "));
        assertThrows(IOException.class, () -> cleanup.resolveVersionDirectory("missing"));
    }

    @Test
    void cleansOnlyMatchingEntriesInTheSelectedDirectory() throws IOException {
        Path section = Files.createDirectory(root.resolve("section"));
        Path svn = Files.createDirectories(section.resolve(".svn/pristine"));
        Files.createFile(svn.resolve("data"));
        Files.createFile(Files.createDirectory(section.resolve("CVS")).resolve("Entries"));
        Path backup = Files.createFile(section.resolve("file.BAK"));
        Path dsStore = Files.createFile(section.resolve(".DS_Store"));
        Path keep = Files.createFile(section.resolve("file.txt"));
        Path separateBackup = Files.createFile(root.resolve("file.bak"));

        cleanup.cleanVersionFiles(cleanup.resolveVersionDirectory("section"));

        assertFalse(Files.exists(section.resolve(".svn")));
        assertFalse(Files.exists(section.resolve("CVS")));
        assertFalse(Files.exists(backup));
        assertFalse(Files.exists(dsStore));
        assertTrue(Files.exists(keep));
        assertTrue(Files.exists(separateBackup));
    }

    @Test
    void cleansVersionFilesOnZipFileSystem() throws IOException {
        try (FileSystem zip = FileSystems.newFileSystem(temp.resolve("application.zip"), Map.of("create", "true"))) {
            Path zipRoot = zip.getPath("/");
            Path backup = Files.createFile(zipRoot.resolve("file.bak"));
            Path keep = Files.createFile(zipRoot.resolve("file.txt"));
            ApplicationFileCleanup zipCleanup = new ApplicationFileCleanup(zipRoot, entry -> true);

            zipCleanup.cleanVersionFiles(zipRoot);

            assertFalse(Files.exists(backup));
            assertTrue(Files.exists(keep));
        }
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void neverFollowsLinksDuringSelectionOrRecursiveDeletion() throws IOException {
        Path outside = Files.createFile(sibling.resolve("keep.bak"));
        Path link = Files.createSymbolicLink(root.resolve("link"), sibling);
        Path subdir = Files.createDirectory(sibling.resolve("section"));
        Path cvs = Files.createDirectory(root.resolve("CVS"));
        Files.createSymbolicLink(cvs.resolve("linked-dir"), sibling);
        Files.createSymbolicLink(cvs.resolve("linked-file"), outside);

        assertThrows(IllegalArgumentException.class, () -> cleanup.resolveVersionDirectory(link.toString()));
        assertThrows(IllegalArgumentException.class, () -> cleanup.resolveVersionDirectory("link/section"));
        cleanup.cleanVersionFiles(cleanup.resolveVersionDirectory(null));

        assertTrue(Files.isSymbolicLink(link));
        assertFalse(Files.exists(cvs));
        assertTrue(Files.isDirectory(subdir));
        assertTrue(Files.exists(outside));
    }

    @Test
    void moduleComponentAndClusterCleanupStayWithinTheirDirectories() throws IOException {
        Path component = Files.createDirectories(root.resolve("components/news"));
        Path module = Files.createFile(component.resolve("index.jsp"));
        Path archive = Files.createDirectory(component.resolveSibling("archive"));
        Path update = Files.createDirectories(root.resolve("admin/update"));
        Path page = Files.createFile(update.resolve("cleanup.jsp"));
        Path old = Files.createFile(update.resolveSibling("obsolete.jsp"));
        Path outside = Files.createFile(sibling.resolve("keep.jsp"));

        cleanup.deleteModule(outside, false);
        cleanup.deleteModule(module, true);
        cleanup.deleteComponents(new String[]{"archive", "../admin"});
        cleanup.cleanClusterAdmin();

        assertFalse(Files.exists(component));
        assertFalse(Files.exists(archive));
        assertFalse(Files.exists(old));
        assertTrue(Files.exists(page));
        assertTrue(Files.exists(outside));
    }
}
