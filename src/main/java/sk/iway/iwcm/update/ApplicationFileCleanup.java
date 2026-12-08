package sk.iway.iwcm.update;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import org.apache.commons.io.function.IOPredicate;

/** Filesystem operations used by the administration cleanup form. */
public final class ApplicationFileCleanup {
    private final Path root;
    private final IOPredicate<Path> beforeDelete;

    public ApplicationFileCleanup(Path applicationRoot, IOPredicate<Path> beforeDelete) throws IOException {
        if (!applicationRoot.isAbsolute()) throw new IOException("Application directory unavailable");
        this.root = applicationRoot.toRealPath();
        this.beforeDelete = beforeDelete;
    }

    public Path resolveVersionDirectory(String requestedDirectory) throws IOException {
        if (requestedDirectory == null) return root;
        if (requestedDirectory.isBlank()) throw new IllegalArgumentException("Empty cleanup directory");
        Path selected = root.resolve(requestedDirectory);
        Path directory = selected.toRealPath();
        if (!directory.startsWith(root) || !Files.isDirectory(selected, NOFOLLOW_LINKS))
            throw new IllegalArgumentException("Invalid cleanup directory");
        return directory;
    }

    public void cleanVersionFiles(Path directory) throws IOException {
        cleanDirectory(directory, false);
    }

    public void deleteComponents(String[] names) throws IOException {
        Path components = root.resolve("components");
        if (!isLocalDirectory(components)) return;
        Set<String> selected = new HashSet<>(Arrays.asList(names));
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(components)) {
            for (Path entry : entries) {
                if (selected.contains(entry.getFileName().toString())) cleanDirectory(entry, true);
            }
        }
    }

    public void deleteModule(Path module, boolean component) throws IOException {
        Path path = module.toAbsolutePath().normalize();
        if (!path.startsWith(root) || path.equals(root)) return;
        if (component) {
            Path directory = Files.isRegularFile(path, NOFOLLOW_LINKS) ? path.getParent() : path;
            Path components = root.resolve("components");
            if (directory.startsWith(components) && !directory.equals(components)) cleanDirectory(directory, true);
        } else if (Files.isRegularFile(path, NOFOLLOW_LINKS)) {
            deleteEntry(path, false);
        }
    }

    public void cleanClusterAdmin() throws IOException {
        Path admin = root.resolve("admin");
        if (!isLocalDirectory(admin)) return;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(admin)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                if (Files.isSymbolicLink(entry)) continue;
                if (Files.isDirectory(entry, NOFOLLOW_LINKS)) {
                    if (!name.startsWith("update") && !name.startsWith("css") && !name.startsWith("scripts"))
                        cleanDirectory(entry, true);
                } else if (!name.equals("index.jsp") && !name.equals("logon.jsp") && !name.contains("layout_")) {
                    deleteEntry(entry, false);
                }
            }
        }
    }

    private boolean isLocalDirectory(Path directory) throws IOException {
        return directory.startsWith(root) && Files.isDirectory(directory, NOFOLLOW_LINKS)
                && directory.toRealPath().equals(directory);
    }

    private void cleanDirectory(Path directory, boolean deleteTree) throws IOException {
        if (!isLocalDirectory(directory)) return;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                if (Files.isDirectory(entry, NOFOLLOW_LINKS)) {
                    cleanDirectory(entry, deleteTree || "CVS".equals(name) || ".svn".equals(name));
                } else if (deleteTree || directory.endsWith("CVS") ||
                        name.toLowerCase(Locale.ROOT).endsWith(".bak") || name.endsWith(".DS_Store")) {
                    deleteEntry(entry, false);
                }
            }
        }
        if (deleteTree) deleteEntry(directory, true);
    }

    private void deleteEntry(Path entry, boolean directory) throws IOException {
        if (entry.equals(root) || !isLocalDirectory(entry.getParent()) || !beforeDelete.test(entry)) return;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(root)) {
            if (stream instanceof SecureDirectoryStream<Path> secureRoot) {
                deleteRelative(secureRoot, root.relativize(entry), directory);
            } else if (isLocalDirectory(entry.getParent())) {
                Files.deleteIfExists(entry);
            }
        }
    }

    // Anchor the unlink to the opened root even if an intermediate directory is replaced.
    private static void deleteRelative(SecureDirectoryStream<Path> parent, Path relative, boolean directory) throws IOException {
        Path name = relative.getName(0);
        if (relative.getNameCount() == 1) {
            if (directory) parent.deleteDirectory(name);
            else parent.deleteFile(name);
        } else {
            try (SecureDirectoryStream<Path> child = parent.newDirectoryStream(name, NOFOLLOW_LINKS)) {
                deleteRelative(child, relative.subpath(1, relative.getNameCount()), directory);
            }
        }
    }
}
