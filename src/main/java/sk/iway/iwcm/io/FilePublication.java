package sk.iway.iwcm.io;

import java.io.IOException;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import sk.iway.iwcm.Cache;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Tools;

/** Filesystem operations shared by page and campaign publishers. */
public final class FilePublication {
    private FilePublication() { }

    /** Copies the source on the destination filesystem. The publisher can verify it before installing it. */
    public static Replacement prepare(Path source, Path directory) throws IOException {
        return prepare(source, directory, StandardCopyOption.REPLACE_EXISTING);
    }

    private static Replacement prepare(Path source, Path directory, CopyOption... options) throws IOException {
        Path temporary = Files.createTempFile(directory, ".publishing-", ".tmp");
        try {
            Files.copy(source, temporary, options);
            return new Replacement(temporary);
        } catch (IOException ex) {
            Files.deleteIfExists(temporary);
            throw ex;
        }
    }

    /** Only makes the backup visible once the entire original has been copied. */
    public static boolean backupOriginal(Path target, Path backup) throws IOException {
        if (!Files.isRegularFile(target) || Files.exists(backup)) return false;
        Files.createDirectories(backup.getParent());
        try (var copy = prepare(target, backup.getParent(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES)) {
            copy.install(backup);
        }
        return true;
    }

    public record Replacement(Path path) implements AutoCloseable {
        public void install(Path target) throws IOException {
            Files.move(path, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        @Override public void close() throws IOException {
            Files.deleteIfExists(path);
        }
    }

    /**
     * Invalidates WebJET's file cache and removes matching cached thumbnail variants.
     *
     * @param target root-relative public path of the replaced file
     * @throws IOException if cached thumbnail files cannot be listed or deleted
     */
    public static void invalidateCache(String target) throws IOException {
        Cache.getInstance().removeObjectStartsWithName(FileCache.FILE_CACHE_PREFIX + target, true);
        Path cached = Path.of(Tools.getRealPath(Constants.getString("thumbServletCacheDir") + target.substring(1)));
        if (!Files.isDirectory(cached.getParent())) return;
        String name = cached.getFileName().toString();
        int dot = name.lastIndexOf('.');
        if (dot < 0) return;
        String expression = java.util.regex.Pattern.quote(name.substring(0, dot)) + "-\\d+x\\d+[^/]*" + java.util.regex.Pattern.quote(name.substring(dot));
        try (var variants = Files.list(cached.getParent())) {
            for (Path variant : variants.filter(path -> path.getFileName().toString().matches(expression)).toList()) Files.deleteIfExists(variant);
        }
    }
}
