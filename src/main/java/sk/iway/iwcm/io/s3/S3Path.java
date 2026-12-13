package sk.iway.iwcm.io.s3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.common.FilePathTools;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.io.IwcmFsDB;
import sk.iway.iwcm.io.JarPackaging;
import sk.iway.iwcm.system.multidomain.DomainRequestBeanScope;

/** Maps CMS paths to S3 keys without depending on a physical external directory. */
public final class S3Path {
    private S3Path() { }

    /**
     * Normalizes separators and rejects traversal instead of resolving it across storage roots.
     *
     * @param path CMS path beginning with a forward slash
     * @return absolute path with forward slashes, no repeated separators and no trailing slash except for the root
     * @throws IllegalArgumentException if the path is null, relative, contains a NUL character or has dot segments
     */
    public static String normalize(String path) {
        if (path == null || !path.startsWith("/") || path.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("An absolute CMS path is required");
        }
        List<String> parts = new ArrayList<>();
        for (String part : path.replace('\\', '/').split("/+")) {
            if (".".equals(part) || "..".equals(part)) throw new IllegalArgumentException("Path traversal is not allowed");
            if (!part.isEmpty()) parts.add(part);
        }
        return "/" + String.join("/", parts);
    }

    /**
     * Checks configured S3 directory boundaries while excluding temporary and executable resources.
     *
     * @param path absolute CMS path; may be null
     * @return whether S3 is enabled and the normalized path belongs to an eligible configured root
     * @throws IllegalArgumentException if enabled storage receives an invalid path or root configuration
     */
    public static boolean usesS3(String path) {
        if (!Constants.getBoolean("s3Enabled") || path == null) return false;
        String normalized = normalize(path);
        String lower = normalized.toLowerCase(Locale.ROOT);
        if (within(lower, "/admin") || within(lower, "/web-inf/tmp") || within(lower, "/meta-inf")
                || lower.endsWith(".jsp") || lower.endsWith(".jspx") || lower.endsWith(".class")) return false;
        for (String root : roots()) {
            if (within(normalized, root)) return true;
        }
        return false;
    }

    /**
     * Normalizes the nonblank directory roots in {@code s3UseForDirs}.
     *
     * @return configured roots without trailing slashes
     * @throws IllegalArgumentException if a root is invalid or selects the entire CMS root
     */
    public static List<String> roots() {
        List<String> roots = new ArrayList<>();
        for (String value : Constants.getArray("s3UseForDirs")) {
            if (!value.isBlank()) {
                String root = normalize(value.trim());
                if ("/".equals(root)) throw new IllegalArgumentException("S3 storage must use explicit directories");
                roots.add(root);
            }
        }
        return roots;
    }

    /** Prepares local parent directories and creates missing S3 roots in the existing bucket at startup. */
    public static void initializeDirectories() {
        if (!Constants.getBoolean("s3Enabled")) return;
        createLocalParentDirectories();

        boolean perDomain = usesDomainNamespaces();
        List<String> domains = perDomain ? GroupsDB.getInstance().getAllDomainsList() : List.of();
        for (String root : roots()) {
            if (!usesS3(root)) continue;
            if (perDomain && !isShared(root)) {
                for (String domain : domains) {
                    try (DomainRequestBeanScope ignored = DomainRequestBeanScope.open(domain)) {
                        createRemoteDirectory(root);
                    }
                }
            } else {
                createRemoteDirectory(root);
            }
        }
    }

    private static void createRemoteDirectory(String root) {
        String key = namespace(root) + root.substring(1);
        S3Storage storage = S3Storage.getInstance();
        if (!storage.mkdirs(key)) {
            S3Storage.Metadata existing = storage.metadata(key);
            if (existing == null || !existing.directory()) {
                Logger.error(S3Path.class, "Cannot create S3 directory because its path conflicts with a file: " + key);
            }
        }
    }

    /** Creates missing local parents so File Manager can reach nested S3 roots after deployment. */
    public static void createLocalParentDirectories() {
        if (!Constants.getBoolean("s3Enabled")) return;
        for (String root : roots()) {
            int slash = root.lastIndexOf('/');
            if (slash == 0 || !usesS3(root)) continue;
            String parent = root.substring(0, slash);
            if (usesS3(parent) || IwcmFsDB.useDBStorage(parent) || JarPackaging.isJarPackaging(parent)) continue;

            if (FilePathTools.isExternalDir(parent) && Constants.getBoolean("multiDomainEnabled") && !isShared(parent)) {
                for (String domain : GroupsDB.getInstance().getAllDomainsList()) {
                    try (DomainRequestBeanScope ignored = DomainRequestBeanScope.open(domain)) {
                        createLocalDirectory(parent);
                    }
                }
            } else {
                createLocalDirectory(parent);
            }
        }
    }

    private static void createLocalDirectory(String parent) {
        Path directory = Path.of(Tools.getRealPath(parent));
        try {
            if (!Files.isDirectory(directory)) {
                Files.createDirectories(directory);
            }
        } catch (IOException ex) {
            Logger.error(S3Path.class, "Cannot create local parent of an S3 root: " + directory, ex);
        }
    }

    /**
     * Uses the default folder unless external static files are separated by domain.
     * With domain separation, shared files and their thumbnails use the shared folder.
     * Callers retain this value so a later request-context change cannot redirect a pending write.
     *
     * @param path normalized absolute CMS path
     * @return storage namespace with forward slashes and a trailing slash
     * @throws IllegalStateException if a domain-specific file has no explicit domain context
     */
    public static String namespace(String path) {
        if (!usesDomainNamespaces()) {
            return FilePathTools.DEFAULT_DOMAIN_FOLDER + "/";
        }
        String domain;
        if (isShared(path)) {
            domain = "shared";
        } else {
            domain = CloudToolsForCore.getDomainName();
        }
        if (domain == null || "unknown".equals(domain)) {
            throw new IllegalStateException("S3 storage requires an explicit domain context");
        }
        return FilePathTools.getDomainFolderName(domain).replace('\\', '/') + "/";
    }

    private static boolean usesDomainNamespaces() {
        return Constants.getBoolean("enableStaticFilesExternalDir") && Constants.getBoolean("multiDomainEnabled");
    }

    private static boolean isShared(String path) {
        String cacheRoot = Constants.getString("thumbServletCacheDir");
        if (!cacheRoot.endsWith("/")) cacheRoot += "/";
        return within(path, "/shared") || within(path, cacheRoot + "shared");
    }

    /**
     * Tests an exact directory match or a descendant separated by a forward slash.
     *
     * @param path normalized path to test
     * @param root directory path without a trailing slash
     * @return whether the path is the directory itself or one of its descendants
     */
    public static boolean within(String path, String root) {
        return path.equals(root) || path.startsWith(root + "/");
    }
}
