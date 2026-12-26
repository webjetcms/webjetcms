package sk.iway.iwcm.system.fulltext.lucene;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.regex.Pattern;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.FilePathTools;

/** Owns one index root per application, shared by all domains and languages on this node. */
public final class LuceneIndexStorage implements AutoCloseable {
    private static final LuceneIndexStorage APPLICATION = new LuceneIndexStorage();
    private static final String NODE_MACRO = "{CLUSTER_NAME}";
    private static final String INDEX_DIR = "WEB-INF/lucene_index";
    private static final Pattern LANGUAGE = Pattern.compile("[a-zA-Z0-9_-]+");

    private Path directory;
    private FileLock lock;
    private boolean closed;

    LuceneIndexStorage() {
    }

    /** Acquires the node lock on first use and retains it until the application stops. */
    public static Path root() throws IOException {
        return APPLICATION.open();
    }

    /** Validates the language before using it as a directory or dictionary file name. */
    public static String languageName(String language) throws IOException {
        if (language == null || !LANGUAGE.matcher(language).matches()) {
            throw new IOException("Invalid Lucene language");
        }
        return language;
    }

    private static String nodeName() throws IOException {
        String node = Constants.getStringNoDomainAlias("clusterMyNodeName");
        if (Tools.isEmpty(node) && Tools.isEmpty(Constants.getStringNoDomainAlias("clusterNames"))) {
            return "standalone";
        }
        if (Tools.isEmpty(node) || !node.matches("[a-zA-Z0-9_-][a-zA-Z0-9._-]*")) {
            throw new IOException("Missing or invalid clusterMyNodeName for Lucene: " + node);
        }
        return node;
    }

    private static Path absolutePath(String value, String key) throws IOException {
        if (Tools.isEmpty(value) || value.contains("{") || value.contains("}")) {
            throw new IOException(key + " must specify a directory without unresolved macros");
        }
        try {
            Path path = Path.of(value);
            if (!path.isAbsolute()) throw new IOException(key + " must resolve to an absolute path");
            return path.normalize();
        } catch (InvalidPathException ex) {
            throw new IOException("Invalid path in " + key, ex);
        }
    }

    static Path resolveIndexDirectory() throws IOException {
        String setting = Constants.getStringNoDomainAlias("luceneIndexDir");
        if ("auto".equalsIgnoreCase(setting)) {
            String external = Constants.getStringNoDomainAlias("cloudStaticFilesDir");
            if (Tools.isNotEmpty(external)) {
                Path base = absolutePath(FilePathTools.expandStaticFilesDir(external), "cloudStaticFilesDir");
                // Never recreate a missing external mount on the local filesystem.
                if (!Files.isDirectory(base)) {
                    throw new IOException("cloudStaticFilesDir is not an accessible directory: " + base);
                }
                return base.resolve(INDEX_DIR).resolve(nodeName());
            }
            setting = "/" + INDEX_DIR + "/";
        }
        if (Tools.isEmpty(setting)) throw new IOException("Missing luceneIndexDir");
        if (setting.contains(NODE_MACRO)) setting = setting.replace(NODE_MACRO, nodeName());
        String path = setting.startsWith("file:") ? setting.substring("file:".length()) : Tools.getRealPath(setting);
        return absolutePath(path, "luceneIndexDir");
    }

    synchronized Path open() throws IOException {
        if (closed) throw new IOException("Lucene storage has been shut down");
        if (lock != null) {
            if (!lock.isValid()) throw new IOException("Lost Lucene directory lock: " + directory);
            return directory;
        }

        Path target = Files.createDirectories(resolveIndexDirectory());
        // Lucene's own write lock only protects a single language while its writer is open.
        FileChannel channel = FileChannel.open(target.resolve(".webjet-lucene.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
        try {
            lock = channel.tryLock();
            if (lock == null) throw new IOException("Lucene directory already in use: " + target);
            directory = target;
            Logger.println(LuceneIndexStorage.class, "Using Lucene index directory: " + target);
            return directory;
        } catch (OverlappingFileLockException ex) {
            throw new IOException("Lucene directory already in use: " + target, ex);
        } finally {
            if (lock == null) channel.close();
        }
    }

    @Override
    public synchronized void close() throws IOException {
        closed = true;
        // Closing the channel releases its lock. Keep the file so all nodes lock the same inode.
        if (lock != null) lock.channel().close();
    }

    /** Releases the application lock during servlet shutdown. */
    public static void shutdown() {
        try {
            APPLICATION.close();
        } catch (IOException ex) {
            Logger.error(ex);
        }
    }
}
