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

/** Page and configuration import workspaces in the private storage shared by the cluster. */
public final class SyncImportStorage {
    private static final String CONFIG_PREFIX = "import-config-";
    static final Pattern DIRECTORY_NAME = Pattern.compile("(?:import-d[0-9]+-g[0-9]+-|" + CONFIG_PREFIX + ")" + SyncExportStorage.UUID_PATTERN.pattern());

    private SyncImportStorage() {}

    private static Path directory(int groupId, String importId) throws IOException {
        return SyncExportStorage.storageRoot().resolve("import-" + SyncExportStorage.scopePrefix(groupId) + "-" + importId);
    }

    private static Path createWorkspace(Path directory) throws IOException {
        Files.createDirectories(directory.getParent());
        return Files.createDirectory(directory);
    }

    private static boolean canImportConfiguration(Identity user) {
        return user != null && user.getUserId() > 0 && user.isAdmin() && user.isEnabledItem("menuConfig");
    }

    private static Path configurationFile(Identity user, String importId) throws IOException {
        return SyncExportStorage.storageRoot().resolve(CONFIG_PREFIX + importId).resolve("u" + user.getUserId() + ".xml");
    }

    /** Stores the XML for its uploader and returns the UUID used by the configuration dialog. */
    public static String storeConfiguration(Identity user, InputStream input) throws IOException {
        if (!canImportConfiguration(user)) throw new AccessDeniedException("Configuration import");
        String importId = UUID.randomUUID().toString();
        Path file = configurationFile(user, importId);
        Path workspace = createWorkspace(file.getParent());
        try {
            Path pending = Files.createTempFile(workspace, "upload-", ".tmp");
            try (var output = Files.newOutputStream(pending, LinkOption.NOFOLLOW_LINKS)) {
                input.transferTo(output);
            }
            Files.move(pending, file);
        } catch (IOException | RuntimeException e) {
            discardFailedImport(workspace, e);
            throw e;
        }
        return importId;
    }

    /** Finds the requesting administrator's uploaded XML for preview or confirmation. */
    public static Path findConfiguration(Identity user, String importId) throws IOException {
        if (importId == null || !SyncExportStorage.UUID_PATTERN.matcher(importId).matches() || !canImportConfiguration(user)) return null;
        Path file = configurationFile(user, importId);
        return Files.isDirectory(file.getParent(), LinkOption.NOFOLLOW_LINKS)
                && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) ? file : null;
    }

    /** Extracts one upload into a new workspace and returns the UUID used by the import dialog. */
    public static String unpack(Identity user, int groupId, InputStream input) throws IOException {
        if (!SyncExportStorage.canAccess(user, groupId)) throw new AccessDeniedException("Page import");
        String importId = UUID.randomUUID().toString();
        Path workspace = createWorkspace(directory(groupId, importId));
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
            discardFailedImport(workspace, e);
            throw e;
        }
        return importId;
    }

    private static void discardFailedImport(Path workspace, Exception failure) {
        try {
            FileSystemUtils.deleteRecursively(workspace);
        } catch (IOException cleanupError) {
            failure.addSuppressed(cleanupError);
        }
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
