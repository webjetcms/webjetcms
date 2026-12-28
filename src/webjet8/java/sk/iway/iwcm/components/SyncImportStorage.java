package sk.iway.iwcm.components;

import java.io.IOException;
import java.util.UUID;

import javax.servlet.http.HttpSession;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.FileTools;
import sk.iway.iwcm.io.IwcmFile;

/** Keeps the server-generated sync import directory in the administrator's session. */
public final class SyncImportStorage {
    private static final String SESSION_KEY = SyncImportStorage.class.getName();

    private SyncImportStorage() {
    }

    public static String start(HttpSession session) {
        clear(session);
        session.setAttribute(SESSION_KEY, UUID.randomUUID());
        return get(session);
    }

    public static String get(HttpSession session) {
        UUID directoryName = (UUID) session.getAttribute(SESSION_KEY);
        return directoryName == null ? null : Constants.getString("importArchivePath") + "/" + directoryName;
    }

    public static IwcmFile source(HttpSession session, String path) throws IOException {
        String directory = get(session);
        if (directory == null || path == null || !path.startsWith("/"))
            throw new IOException("No sync import for this file");
        IwcmFile file = IwcmFile.fromVirtualPath(FileTools.resolveArchiveEntry(directory, path.substring(1)));
        if (!file.isFile()) throw new IOException("Missing sync import file");
        return file;
    }

    public static boolean clear(HttpSession session) {
        String directory = get(session);
        if (directory == null) return true;
        boolean deleted = FileTools.deleteDirTree(IwcmFile.fromVirtualPath(directory));
        if (deleted) session.removeAttribute(SESSION_KEY);
        return deleted;
    }
}
