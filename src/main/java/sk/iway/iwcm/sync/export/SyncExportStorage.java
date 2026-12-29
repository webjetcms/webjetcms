package sk.iway.iwcm.sync.export;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.util.FileSystemUtils;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.FilePathTools;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.users.UsersDB;

/**
 * Stores completed page exports under individual UUIDs in the installation's private directory.
 * The stored filename identifies the domain and page folder for authorization.
 * Synchronization rollback history is kept separately in the rollback subdirectory.
 */
public final class SyncExportStorage {
    static final Pattern UUID_PATTERN = Pattern.compile("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private static final Pattern ARCHIVE_NAME = Pattern.compile("(?<scope>d[0-9]+-g(?<groupId>[0-9]+))-(?<filename>[a-zA-Z0-9._-]+\\.zip)");
    private static final Pattern CONFIG_MACRO = Pattern.compile("\\{[A-Z_]+\\}");
    static final DateTimeFormatter FILE_TIMESTAMP = DateTimeFormatter.ofPattern("dd-MM-yyyy_HH-mm-ss");

    private SyncExportStorage() {}

    /**
     * A completed export and its original filename as presented to the administrator.
     * @param path physical file under the export's UUID
     * @param downloadName attachment filename without the internal domain and folder prefix
     */
    public record Archive(Path path, String downloadName) {
        public String id() {
            return path.getParent().getFileName().toString();
        }
    }

    static boolean hasSyncPermission(Identity user) {
        return user != null && user.isAdmin() && user.isEnabledItem("cmp_sync");
    }

    /**
     * Checks synchronization permission, edit access to the folder and the current domain.
     * @param user current administrator, or null for an anonymous request
     * @param groupId page folder ID, or zero to export the entire installation
     * @return whether the administrator may export or restore this folder
     */
    public static boolean canAccess(Identity user, int groupId) {
        if (!hasSyncPermission(user)) return false;
        boolean partitioned = InitServlet.isTypeCloud() || Constants.getBoolean("enableStaticFilesExternalDir");
        boolean multiDomain = Constants.getBoolean("multiDomainEnabled");
        if (groupId == 0) return !partitioned && !multiDomain && Tools.isEmpty(user.getEditableGroups(true));
        GroupsDB groups = GroupsDB.getInstance();
        if (groupId < 1 || groups.getGroup(groupId) == null || !GroupsDB.isGroupEditable(user, groupId)) return false;
        if (multiDomain && !CloudToolsForCore.getDomainName().equalsIgnoreCase(groups.getDomain(groupId))) return false;
        return !partitioned || CloudToolsForCore.getDomainIdForGroup(groupId) == CloudToolsForCore.getDomainId();
    }

    /**
     * Resolves the shared export directory for both HTTP requests and the scheduled cleanup.
     * @return absolute path configured by the installation
     * @throws IOException if the configuration is invalid or the external storage is unavailable
     */
    static Path storageRoot() throws IOException {
        String setting = Constants.getString("syncExportStorageDir");
        if ("auto".equalsIgnoreCase(setting)) {
            // The scheduled job has no request domain. All nodes must use the same installation root.
            String external = Constants.getStringNoDomainAlias("cloudStaticFilesDir");
            String base = Tools.isEmpty(external) ? Tools.getRealPath("/") : FilePathTools.expandStaticFilesDir(external);
            Path root = absoluteDirectory(base, "cloudStaticFilesDir");
            // Do not recreate a missing external mount on the local filesystem.
            if (Tools.isNotEmpty(external) && !Files.isDirectory(root)) {
                throw new IOException("cloudStaticFilesDir is not an accessible directory: " + root);
            }
            return root.resolve("WEB-INF/tmp/sync-export");
        }
        if (setting.contains("{ROOT_PATH}")) {
            setting = setting.replace("{ROOT_PATH}", Tools.getRealPath("/"));
        }
        return absoluteDirectory(setting, "syncExportStorageDir");
    }

    private static Path absoluteDirectory(String value, String key) throws IOException {
        if (Tools.isEmpty(value) || CONFIG_MACRO.matcher(value).find()) {
            throw new IOException(key + " must specify a directory without unresolved macros");
        }
        try {
            Path directory = Path.of(value);
            if (!directory.isAbsolute()) throw new IOException(key + " must resolve to an absolute directory");
            return directory;
        } catch (InvalidPathException e) {
            throw new IOException("Invalid directory in " + key, e);
        }
    }

    static boolean isStorageFile(IwcmFile file, Path root) {
        if (file.isRemote()) return false;
        String canonical = file.getCanonicalPath();
        return canonical == null || Path.of(canonical).startsWith(root);
    }

    /** Check the CMS path before preview, import, backup or restore. Never overwrite the private storage. */
    public static IwcmFile fileDestination(Identity user, String path) throws IOException {
        if (!hasSyncPermission(user) || path == null || !path.startsWith("/") || path.startsWith("//") || path.contains("\\")
                || !UsersDB.isFolderWritable(user.getWritableFolders(), path))
            throw new AccessDeniedException("File synchronization destination");
        IwcmFile file = IwcmFile.fromVirtualPath(path);
        // IWFS treats missing paths without a file extension as directories.
        if ((file.exists() && file.isDirectory()) || !path.equals(file.getVirtualPath())
                || isStorageFile(file, storageRoot().toFile().getCanonicalFile().toPath()))
            throw new IOException("Invalid file synchronization destination");
        return file;
    }

    /** Identifies the current domain for File Archive and file synchronization operations. */
    public static int fileDomainId() throws AccessDeniedException {
        int domainId = Constants.getBoolean("multiDomainEnabled")
                ? GroupsDB.getDomainId(CloudToolsForCore.getDomainName()) : CloudToolsForCore.getDomainId();
        if (domainId < 1) throw new AccessDeniedException("Unknown file storage domain");
        return domainId;
    }

    /**
     * Builds the ownership prefix used in archive and rollback filenames.
     * @param groupId page folder ID
     * @return the folder's domain and group IDs, for example {@code d1-g42}
     * @throws IllegalStateException if the folder's domain cannot be resolved
     */
    static String scopePrefix(int groupId) {
        int domainId = Constants.getBoolean("multiDomainEnabled") && groupId > 0
                ? GroupsDB.getDomainId(GroupsDB.getInstance().getDomain(groupId))
                : CloudToolsForCore.getDomainIdForGroup(groupId);
        if (domainId < 1) throw new IllegalStateException("Cannot determine the domain for folder " + groupId);
        return "d" + domainId + "-g" + groupId;
    }

    /**
     * Opens the immediate UUID directories used for cloud cache lookup.
     * @param root installation-wide storage directory
     * @return directory stream to close after iteration
     * @throws IOException if the directory cannot be opened
     */
    private static DirectoryStream<Path> exportDirectories(Path root) throws IOException {
        return Files.newDirectoryStream(root, path -> UUID_PATTERN.matcher(path.getFileName().toString()).matches()
                && Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS));
    }

    /**
     * Removes expired import workspaces and finished exports. Rollback history is outside both name patterns.
     * @param hours number of hours to retain archives after their last write
     */
    public static void removeOldExports(int hours) {
        if (hours <= 0) throw new IllegalArgumentException("Export retention must be positive");
        Instant cutoff = Instant.now().minus(hours, ChronoUnit.HOURS);
        try (var directories = Files.newDirectoryStream(storageRoot())) {
            for (Path dir : directories) {
                try {
                    if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) continue;
                    String name = dir.getFileName().toString();
                    if (UUID_PATTERN.matcher(name).matches()) {
                        removeExpiredArchives(dir, cutoff);
                    } else if (SyncImportStorage.DIRECTORY_NAME.matcher(name).matches()
                            && Files.getLastModifiedTime(dir, LinkOption.NOFOLLOW_LINKS).toInstant().isBefore(cutoff)) {
                        FileSystemUtils.deleteRecursively(dir);
                    }
                } catch (NoSuchFileException ignored) {
                    // A cleanup on another cluster node may have already removed this export.
                } catch (IOException e) {
                    Logger.error(e);
                }
            }
        } catch (NoSuchFileException ignored) {
            // The first export creates the storage root.
        } catch (IOException e) {
            Logger.error(e);
        }
    }

    /**
     * Deletes expired archives in one UUID directory, preserving partial exports and other files.
     * @param directory export directory scanned by the cleanup job
     * @param cutoff exclusive last-modified threshold for deletion
     * @throws IOException if the directory cannot be inspected or an expired archive cannot be removed
     */
    private static void removeExpiredArchives(Path directory, Instant cutoff) throws IOException {
        boolean removedArchive = false;
        try (var files = Files.newDirectoryStream(directory)) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                if (!ARCHIVE_NAME.matcher(name).matches() && !FileArchiveExport.ARCHIVE_NAME.matcher(name).matches()
                        && !SyncFileExport.ARCHIVE_NAME.matcher(name).matches()) continue;
                var attributes = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (attributes.isRegularFile() && attributes.lastModifiedTime().toInstant().isBefore(cutoff)) {
                    Files.deleteIfExists(file);
                    removedArchive = true;
                }
            }
        }
        if (removedArchive) {
            try {
                Files.deleteIfExists(directory);
            } catch (DirectoryNotEmptyException ignored) {
                // Preserve unfinished exports and any additional files.
            }
        }
    }

    /**
     * Looks up a completed archive by UUID and checks access to its stored domain and folder.
     * @param user administrator requesting the download
     * @param exportId UUID from the download link
     * @return accessible archive, or null for an invalid, missing, unfinished or expired export
     * @throws AccessDeniedException if the administrator lacks access
     * @throws IOException if the storage directory cannot be read
     */
    static Archive findArchive(Identity user, String exportId) throws IOException {
        if (!hasSyncPermission(user)) throw new AccessDeniedException("Page export");
        if (exportId == null || !UUID_PATTERN.matcher(exportId).matches()) return null;
        Path directory = storageRoot().resolve(exportId);
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) return null;
        try (var files = Files.newDirectoryStream(directory, "*.zip")) {
            for (Path file : files) {
                Matcher name = ARCHIVE_NAME.matcher(file.getFileName().toString());
                if (!name.matches() || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) continue;
                // The stored prefix binds the export to its original domain even if the folder later moves.
                int groupId = Tools.getIntValue(name.group("groupId"), -1);
                if (!canAccess(user, groupId) || !scopePrefix(groupId).equals(name.group("scope"))) {
                    throw new AccessDeniedException("Page export");
                }
                return new Archive(file, name.group("filename"));
            }
        } catch (NoSuchFileException ignored) {
            // The scheduled cleanup may remove the directory during lookup.
        }
        return null;
    }

    /**
     * Finds an existing daily cloud export for an already authorized folder.
     * @param root installation-wide storage directory
     * @param storedName exact filename including domain, folder and export date
     * @return completed ZIP path, or null when a new export is needed
     * @throws IOException if storage cannot be read
     */
    static Path cachedArchive(Path root, String storedName) throws IOException {
        try (var directories = exportDirectories(root)) {
            for (Path directory : directories) {
                Path archive = directory.resolve(storedName);
                if (Files.isRegularFile(archive, LinkOption.NOFOLLOW_LINKS)) return archive;
            }
        }
        return null;
    }

    /**
     * Locates the persistent rollback history outside the temporary ZIP directories.
     * @return directory shared by all rollback snapshots
     * @throws IOException if the storage configuration is invalid
     */
    public static Path rollbackDirectory() throws IOException {
        return storageRoot().resolve("rollback");
    }

    /**
     * Builds the filename filter used both to list and to select rollback snapshots.
     * @param groupId authorized folder whose current domain owns the snapshots
     * @return pattern accepting current and migrated timestamped snapshots for this folder
     */
    public static Pattern rollbackNames(int groupId) {
        return Pattern.compile(scopePrefix(groupId) + "_[0-9]{2}-[0-9]{2}-[0-9]{4}_[0-9]{2}-[0-9]{2}-[0-9]{2}(?:-"
                + UUID_PATTERN.pattern() + ")?\\.json");
    }

    /**
     * Publishes a rollback snapshot after the complete JSON has been written.
     * @param groupId synchronized local folder ID
     * @param json document and group history IDs needed to undo the synchronization
     * @throws IOException if the snapshot cannot be written
     */
    public static void writeRollback(int groupId, String json) throws IOException {
        Path directory = Files.createDirectories(rollbackDirectory());
        String name = scopePrefix(groupId) + "_" + LocalDateTime.now().format(FILE_TIMESTAMP) + "-" + UUID.randomUUID();
        Path pending = Files.createTempFile(directory, ".rollback-", ".tmp");
        try {
            Files.writeString(pending, json);
            Files.move(pending, directory.resolve(name + ".json"), StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(pending);
        }
    }
}
