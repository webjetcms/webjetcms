package sk.iway.iwcm.components;

import java.io.IOException;
import java.util.UUID;

import jakarta.servlet.http.HttpSession;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.io.IwcmFile;

/** Keeps the server-generated sync import directory in the administrator's session. */
public final class SyncImportStorage {
    private static final String SESSION_KEY = SyncImportStorage.class.getName();

    private SyncImportStorage() {
    }

    public static UUID start(HttpSession session) {
        UUID importId = UUID.randomUUID();
        UUID previous;
        synchronized (session) {
            previous = (UUID) session.getAttribute(SESSION_KEY);
            session.setAttribute(SESSION_KEY, importId);
        }
        if (previous != null) clear(previous);
        return importId;
    }

    /** Claim the matching import once so a later upload cannot replace its source or cleanup target. */
    public static UUID confirm(HttpSession session, String submittedId) {
        synchronized (session) {
            UUID current = (UUID) session.getAttribute(SESSION_KEY);
            if (current == null || !current.toString().equals(submittedId)) return null;
            session.removeAttribute(SESSION_KEY);
            return current;
        }
    }

    public static String directory(UUID importId) {
        return Constants.getString("importArchivePath") + "/" + importId;
    }

    public static IwcmFile source(UUID importId, String path) throws IOException {
        if (importId == null || path == null || !path.startsWith("/"))
            throw new IOException("No sync import for this file");
        IwcmFile file = IwcmFile.fromVirtualPath(FileTools.resolveArchiveEntry(directory(importId), path.substring(1)));
        if (!file.isFile()) throw new IOException("Missing sync import file");
        return file;
    }

    public static boolean clear(UUID importId) {
        return importId != null && FileTools.deleteDirTree(IwcmFile.fromVirtualPath(directory(importId)));
    }
}
