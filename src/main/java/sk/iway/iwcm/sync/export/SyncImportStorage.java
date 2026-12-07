package sk.iway.iwcm.sync.export;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.util.FileSystemUtils;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.system.zip.ZipEntry;
import sk.iway.iwcm.system.zip.ZipInputStream;

/** Unpacked page imports in the private storage shared by the cluster. */
public final class SyncImportStorage {
    static final Pattern DIRECTORY_NAME = Pattern.compile("import-d[0-9]+-g[0-9]+-" + SyncExportStorage.UUID_PATTERN.pattern());

    private SyncImportStorage() {}

    private static Path directory(int groupId, String importId) throws IOException {
        return SyncExportStorage.storageRoot().resolve("import-" + SyncExportStorage.scopePrefix(groupId) + "-" + importId);
    }

    /** Extracts one upload into a new workspace and returns the UUID used by the import dialog. */
    public static String unpack(Identity user, int groupId, InputStream input) throws IOException {
        if (!SyncExportStorage.canAccess(user, groupId)) throw new AccessDeniedException("Page import");
        String importId = UUID.randomUUID().toString();
        Path workspace = directory(groupId, importId);
        Files.createDirectories(workspace.getParent());
        Files.createDirectory(workspace);
        try (ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                Path relative = Path.of(entry.getName()).normalize();
                if (relative.getRoot() != null || relative.startsWith("..")) {
                    throw new IOException("Invalid path in page import");
                }
                Path target = workspace.resolve(relative);
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.copy(zip, target);
                }
            }
            if (!Files.isRegularFile(workspace.resolve("groups.xml"))) throw new IOException("Missing groups.xml in page import");
            Files.setLastModifiedTime(workspace, FileTime.from(Instant.now()));
        } catch (IOException | RuntimeException e) {
            try {
                FileSystemUtils.deleteRecursively(workspace);
            } catch (IOException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw e;
        }
        return importId;
    }

    /**
     * Resolves the uploaded archive for preview and confirmation on any cluster node.
     * @return the physical workspace, or null if the ID is invalid, missing or inaccessible
     */
    public static Path findDirectory(Identity user, int groupId, String importId) throws IOException {
        if (importId == null || !SyncExportStorage.UUID_PATTERN.matcher(importId).matches()
                || !SyncExportStorage.canAccess(user, groupId)) return null;
        Path workspace = directory(groupId, importId);
        return Files.isDirectory(workspace, LinkOption.NOFOLLOW_LINKS) ? workspace.toRealPath() : null;
    }
}
