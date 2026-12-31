package sk.iway.iwcm.sync.export;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.servlet.jsp.JspWriter;

import org.json.JSONObject;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.components.ImportExport;
import sk.iway.iwcm.io.IwcmFile;
import sk.iway.iwcm.users.UsersDB;

/** File browser exports belong to the administrator and domain that requested them. */
public final class SyncFileExport {
    static final Pattern ARCHIVE_NAME = Pattern.compile("d[0-9]+-u[0-9]+-files-[0-9]{2}-[0-9]{2}-[0-9]{4}_"
            + "[0-9]{2}-[0-9]{2}-[0-9]{2}\\.(?:zip|tgz|json)");

    private SyncFileExport() {}

    private static String prefix(Identity user) throws AccessDeniedException {
        if (!SyncExportStorage.hasSyncPermission(user) || user.getUserId() < 1)
            throw new AccessDeniedException("File synchronization export");
        return "d" + SyncExportStorage.fileDomainId() + "-u" + user.getUserId() + "-files-";
    }

    /** Returns null when no selected file matches the filter. Never include the storage itself in a site export. */
    public static SyncExportStorage.Archive create(Identity user, String format, List<String> paths, Date fromDate,
            Map<String, JSONObject> snapshot, List<String> exclusions, JspWriter out) throws IOException {
        String prefix = prefix(user);
        String extension = switch (format) {
            case "zip", "tgz" -> format;
            case "snapshot" -> "json";
            default -> throw new IOException("Unknown file export format");
        };
        Path root = SyncExportStorage.storageRoot();
        Path canonicalRoot = root.toFile().getCanonicalFile().toPath();
        List<IwcmFile> files = new ArrayList<>();
        for (String path : paths) {
            IwcmFile file = IwcmFile.fromVirtualPath(path);
            if (!file.exists() || !UsersDB.isFolderWritable(user.getWritableFolders(), file.getVirtualPath())
                    || SyncExportStorage.isStorageFile(file, canonicalRoot)) continue;
            if (file.isDirectory()) {
                files.addAll(ImportExport.getFiles(file, fromDate, snapshot, exclusions, child -> !SyncExportStorage.isStorageFile(child, canonicalRoot)));
            } else if (file.isFile()) {
                files.add(file);
            }
        }
        if (files.isEmpty()) return null;

        String name = LocalDateTime.now().format(SyncExportStorage.FILE_TIMESTAMP) + "." + extension;
        Path directory = Files.createDirectory(Files.createDirectories(root).resolve(UUID.randomUUID().toString()));
        Path pending = directory.resolve("export.part");
        try {
            try (var output = Files.newOutputStream(pending)) {
                ImportExport.writeExport(output, format, files, out);
            }
            Path completed = Files.move(pending, directory.resolve(prefix + name), StandardCopyOption.ATOMIC_MOVE);
            return new SyncExportStorage.Archive(completed, name);
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(pending);
            Files.deleteIfExists(directory);
            throw e;
        }
    }

    static SyncExportStorage.Archive find(Identity user, String id) throws IOException {
        String prefix = prefix(user);
        if (id == null || !SyncExportStorage.UUID_PATTERN.matcher(id).matches()) return null;
        Path directory = SyncExportStorage.storageRoot().resolve(id);
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) return null;
        try (var files = Files.newDirectoryStream(directory, prefix + "*")) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                if (ARCHIVE_NAME.matcher(name).matches() && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                    return new SyncExportStorage.Archive(file, name.substring(prefix.length()));
            }
        } catch (NoSuchFileException ignored) {
            // Scheduled cleanup may have removed the export during lookup.
        }
        return null;
    }
}
