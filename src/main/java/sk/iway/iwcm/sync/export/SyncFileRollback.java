package sk.iway.iwcm.sync.export;

import java.io.File;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.util.FileSystemUtils;

import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.io.IwcmFile;

/** Persistent file backups and lists of newly created files, separate from expiring exports. */
public final class SyncFileRollback {
    private static final Pattern VERSION = Pattern.compile("([0-9]{2}-[0-9]{2}-[0-9]{4}_[0-9]{2}-[0-9]{2}-[0-9]{2})(?:-"
            + SyncExportStorage.UUID_PATTERN.pattern() + ")?");

    private SyncFileRollback() {}

    public record Version(String id, LocalDateTime date, FileTime written) {
        public String label() {
            return date.format(SyncExportStorage.FILE_TIMESTAMP);
        }
    }

    public record Result(int restored, int deleted) {}

    private static Path directory(Identity user) throws IOException {
        if (!SyncExportStorage.hasSyncPermission(user)) throw new AccessDeniedException("File synchronization");
        return SyncExportStorage.rollbackDirectory().resolve("files-d" + SyncExportStorage.fileDomainId());
    }

    public static boolean canRestore(Identity user) {
        return SyncExportStorage.hasSyncPermission(user) && Tools.isEmpty(user.getWritableFolders());
    }

    /** Finish the whole backup before changing the first CMS file. The JSON file marks a complete version. */
    public static void create(Identity user, Collection<String> paths) throws IOException {
        if (paths.isEmpty()) return;
        Path root = Files.createDirectories(directory(user));
        String id = LocalDateTime.now().format(SyncExportStorage.FILE_TIMESTAMP) + "-" + UUID.randomUUID();
        Path backup = Files.createDirectory(root.resolve(id));
        Path pending = root.resolve(id + ".part");
        try {
            JSONArray created = new JSONArray();
            for (String path : paths) {
                IwcmFile file = SyncExportStorage.fileDestination(user, path);
                if (!file.exists()) {
                    created.put(new JSONObject().put("path", path));
                    continue;
                }
                Path copy = FileTools.resolveArchiveEntry(backup.toFile(), path.substring(1)).toPath();
                Files.createDirectories(copy.getParent());
                if (!FileTools.copyToTempFile(file, copy)) throw new IOException("Cannot back up " + path);
            }
            Files.writeString(pending, created.toString(3));
            Files.move(pending, root.resolve(id + ".json"), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(pending);
            FileSystemUtils.deleteRecursively(backup);
            throw e;
        }
    }

    /** Accept both current backups and timestamp-only directories moved from the legacy storage. */
    public static List<Version> versions(Identity user) throws IOException {
        if (!canRestore(user)) throw new AccessDeniedException("File rollback");
        Path root = directory(user);
        List<Version> versions = new ArrayList<>();
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) return versions;
        try (var directories = Files.newDirectoryStream(root)) {
            for (Path dir : directories) {
                String id = dir.getFileName().toString();
                var match = VERSION.matcher(id);
                if (!match.matches() || !Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) continue;
                Path manifest = root.resolve(id + ".json");
                if (!Files.isRegularFile(manifest, LinkOption.NOFOLLOW_LINKS)) continue;
                try {
                    LocalDateTime date = LocalDateTime.parse(match.group(1), SyncExportStorage.FILE_TIMESTAMP);
                    versions.add(new Version(id, date, Files.getLastModifiedTime(manifest)));
                } catch (DateTimeParseException ignored) {
                    // Ignore unrelated directories with an invalid date.
                }
            }
        }
        versions.sort(Comparator.comparing(Version::date).thenComparing(Version::written).thenComparing(Version::id));
        return versions;
    }

    /** Only consume a backup after all originals have been restored and all new files removed. */
    public static Result restore(Identity user, String id) throws IOException {
        List<Version> available = versions(user);
        if (available.isEmpty() || !available.get(available.size() - 1).id().equals(id)) return null;
        Path root = directory(user);
        Path backup = root.resolve(id);
        Path manifest = root.resolve(id + ".json");
        JSONArray created = new JSONArray(Files.readString(manifest));
        int restored = 0;
        try (var paths = Files.walk(backup)) {
            for (var it = paths.iterator(); it.hasNext();) {
                Path source = it.next();
                if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) continue;
                if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Invalid backup entry");
                String path = "/" + backup.relativize(source).toString().replace(File.separatorChar, '/');
                IwcmFile target = SyncExportStorage.fileDestination(user, path);
                if (!FileTools.copyFile(Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS), target))
                    throw new IOException("Cannot restore " + path);
                restored++;
            }
        }
        int deleted = 0;
        for (int i = 0; i < created.length(); i++) {
            String path = created.getJSONObject(i).getString("path");
            IwcmFile file = SyncExportStorage.fileDestination(user, path);
            if (!file.exists()) continue;
            if (!file.delete()) throw new IOException("Cannot delete " + path);
            deleted++;
            IwcmFile parent = file.getParentFile();
            if (!"/".equals(parent.getVirtualPath()) && parent.listFiles().length == 0) parent.delete();
        }
        FileSystemUtils.deleteRecursively(backup);
        Files.delete(manifest);
        return new Result(restored, deleted);
    }
}
