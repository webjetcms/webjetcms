package sk.iway.iwcm.components;

import static sk.iway.iwcm.sync.export.SyncImportStorage.createFileImport;
import static sk.iway.iwcm.sync.export.SyncImportStorage.fileImportDirectory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.jsp.JspWriter;

import org.apache.commons.compress.archivers.ArchiveEntry;
import org.apache.commons.fileupload2.core.FileItem;
import org.apache.commons.io.FilenameUtils;
import org.springframework.util.FileSystemUtils;

import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.common.FileBrowserTools;
import sk.iway.iwcm.sync.export.SyncExportStorage;

/** Keeps one pending file import per domain in the administrator's session. */
public final class SyncImportStorage {
    private SyncImportStorage() {}

    private static String sessionKey() throws AccessDeniedException {
        return SyncImportStorage.class.getName() + "." + SyncExportStorage.fileDomainId();
    }

    /** Only CMS destination paths and timestamps are needed to render the selection form. */
    public record ImportedFile(String path, long lastModified) {}
    public record Upload(UUID id, List<ImportedFile> files) {}

    /** Publish the new import only after extraction, so a failed upload cannot replace a pending one. */
    public static Upload start(HttpSession session, FileItem<?> archive, JspWriter output) throws IOException {
        String key = sessionKey();
        UUID importId = UUID.randomUUID();
        Path workspace = createFileImport(importId);
        try {
            List<ImportedFile> files = ImportExport.extract(archive, archive.getName().endsWith(".zip"), output,
                    (entry, input) -> writeEntry(workspace, entry, input));
            if (files.isEmpty()) {
                clear(importId);
                return new Upload(importId, files);
            }
            Files.setLastModifiedTime(workspace, FileTime.from(Instant.now()));
            UUID previous;
            synchronized (session) {
                previous = (UUID) session.getAttribute(key);
                session.setAttribute(key, importId);
            }
            if (previous != null) clear(previous);
            return new Upload(importId, files);
        } catch (IOException | RuntimeException e) {
            clear(importId);
            throw e;
        }
    }

    private static ImportedFile writeEntry(Path workspace, ArchiveEntry entry, InputStream input) throws IOException {
        String name = entry.getName();
        while (name.startsWith("./")) name = name.substring(2);
        Path file;
        try {
            file = resolve(workspace, name);
        } catch (IOException e) {
            // Skip rejected names, but abort the entire upload on a failed write.
            Logger.error(e);
            return null;
        }
        Files.createDirectories(file.getParent());
        Files.copy(input, file, StandardCopyOption.REPLACE_EXISTING);
        long modified = entry.getLastModifiedDate().getTime();
        Files.setLastModifiedTime(file, FileTime.fromMillis(modified));
        return new ImportedFile("/" + name, modified);
    }

    private static UUID matchingId(HttpSession session, String key, String submittedId) {
        UUID current = (UUID) session.getAttribute(key);
        return current != null && current.toString().equals(submittedId) ? current : null;
    }

    /** Claim the matching import once so a later upload cannot replace its source or cleanup target. */
    public static UUID confirm(HttpSession session, String submittedId) throws IOException {
        String key = sessionKey();
        UUID current;
        synchronized (session) {
            current = matchingId(session, key, submittedId);
            if (current == null) return null;
            session.removeAttribute(key);
        }
        return Files.isDirectory(fileImportDirectory(current), LinkOption.NOFOLLOW_LINKS) ? current : null;
    }

    /** A preview must not consume the pending confirmation. */
    public static Path preview(HttpSession session, String submittedId, String path) throws IOException {
        return source(matchingId(session, sessionKey(), submittedId), path);
    }

    private static Path resolve(Path workspace, String name) throws IOException {
        // Use the same relative name for physical extraction and the subsequent virtual CMS destination.
        if (FileBrowserTools.hasForbiddenSymbol(name) || !name.equals(FilenameUtils.normalize(name, true)))
            throw new IOException("Invalid synchronization file name");
        return FileTools.resolveArchiveEntry(workspace.toFile(), name).toPath();
    }

    public static Path source(UUID importId, String path) throws IOException {
        if (importId == null || path == null || !path.startsWith("/"))
            throw new IOException("No sync import for this file");
        Path workspace = fileImportDirectory(importId);
        if (!Files.isDirectory(workspace, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing sync import");
        Path file = resolve(workspace, path.substring(1));
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing sync import file");
        return file;
    }

    public static boolean clear(UUID importId) {
        try {
            return importId != null && FileSystemUtils.deleteRecursively(fileImportDirectory(importId));
        } catch (IOException e) {
            Logger.error(e);
            return false;
        }
    }
}
