package sk.iway.iwcm.sync.export;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import org.apache.commons.io.FilenameUtils;
import org.springframework.util.FileSystemUtils;

import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.components.file_archiv.FileArchivatorBean;
import sk.iway.iwcm.sync.ExportXmlReader;
import sk.iway.iwcm.system.zip.ZipEntry;
import sk.iway.iwcm.system.zip.ZipInputStream;

/** Import workspaces in the private storage shared by the cluster. */
public final class SyncImportStorage {
    private static final String CONFIG_PREFIX = "import-config-";
    private static final String ARCHIVE_PREFIX = "import-archive-d";
    private static final String FILES_PREFIX = "import-files-";
    public static final String FILE_ARCHIVE_XML = "file_archiv_export_objects.xml";
    static final Pattern DIRECTORY_NAME = Pattern.compile("(?:import-d[0-9]+-g[0-9]+-|" + CONFIG_PREFIX + "|" + FILES_PREFIX + "|"
            + ARCHIVE_PREFIX + "[0-9]+-u[0-9]+-)" + SyncExportStorage.UUID_PATTERN.pattern());

    private SyncImportStorage() {}

    private static Path directory(int groupId, String importId) throws IOException {
        return SyncExportStorage.storageRoot().resolve("import-" + SyncExportStorage.scopePrefix(groupId) + "-" + importId);
    }

    private static Path createWorkspace(Path directory) throws IOException {
        Files.createDirectories(directory.getParent());
        return Files.createDirectory(directory);
    }

    /** Resolves a file synchronization workspace using the UUID held in the administrator's session. */
    public static Path fileImportDirectory(UUID importId) throws IOException {
        return SyncExportStorage.storageRoot().resolve(FILES_PREFIX + importId.toString());
    }

    public static Path createFileImport(UUID importId) throws IOException {
        return createWorkspace(fileImportDirectory(importId));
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
        unpack(directory(groupId, importId), input, "groups.xml");
        return importId;
    }

    private static Path fileArchiveDirectory(Identity user, String importId) throws IOException {
        if (user == null || user.getUserId() < 1 || !user.isAdmin() || !user.isEnabledItem("menuFileArchivImportFiles")) {
            throw new AccessDeniedException("File Archive import");
        }
        return SyncExportStorage.storageRoot().resolve(ARCHIVE_PREFIX + SyncExportStorage.fileDomainId()
                + "-u" + user.getUserId() + "-" + importId);
    }

    /** Unpacks a File Archive upload directly into its owner's private workspace. */
    public static String unpackFileArchive(Identity user, InputStream input) throws IOException {
        String importId = UUID.randomUUID().toString();
        unpack(fileArchiveDirectory(user, importId), input, FILE_ARCHIVE_XML);
        return importId;
    }

    /** Resolves a File Archive import for the uploading administrator in the original domain. */
    public static Path findFileArchive(Identity user, String importId) throws IOException {
        if (importId == null || !SyncExportStorage.UUID_PATTERN.matcher(importId).matches()) return null;
        Path workspace = fileArchiveDirectory(user, importId);
        return Files.isDirectory(workspace, LinkOption.NOFOLLOW_LINKS) ? workspace : null;
    }

    /** Reads the manifest and checks its document paths before using them for either source or destination. */
    public static List<FileArchivatorBean> readFileArchive(Path workspace) throws IOException {
        try (InputStream input = Files.newInputStream(workspace.resolve(FILE_ARCHIVE_XML))) {
            List<FileArchivatorBean> records = ExportXmlReader.readList(input, FileArchivatorBean.class);
            for (FileArchivatorBean record : records) {
                fileArchiveEntry(record);
            }
            return records;
        }
    }

    static String fileArchiveEntry(FileArchivatorBean record) throws IOException {
        String path = record.getVirtualPath();
        if (FilenameUtils.getPrefixLength(path) != 0 || !path.equals(FilenameUtils.normalize(path, true))) {
            throw new IOException("Invalid File Archive entry: " + path);
        }
        return path;
    }

    private static void unpack(Path directory, InputStream input, String manifest) throws IOException {
        Path workspace = createWorkspace(directory);
        try (ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntryForExtraction()) != null) {
                Path target = FileTools.resolveArchiveEntry(workspace.toFile(), entry.getNameForExtraction()).toPath();
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.copy(zip, target);
                }
            }
            if (!Files.isRegularFile(workspace.resolve(manifest))) throw new IOException("Missing " + manifest + " in ZIP import");
            Files.setLastModifiedTime(workspace, FileTime.from(Instant.now()));
        } catch (IOException | RuntimeException e) {
            discardFailedImport(workspace, e);
            throw e;
        }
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
