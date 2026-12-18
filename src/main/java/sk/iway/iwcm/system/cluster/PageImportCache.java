package sk.iway.iwcm.system.cluster;

import java.util.LinkedHashSet;
import java.util.Set;

import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.GroupsDB;

/**
 * Collects cache refresh requests during a ZIP import of pages and folders.
 * The import wraps its saves in {@link #run(Runnable)}. Each save still updates the
 * local folder or page entry so later items can find their parent folder or an
 * existing page. Requests to rebuild the document cache after a save and repeated
 * notifications for the same cluster key are deferred until the import finishes.
 */
public final class PageImportCache {
    private static final ThreadLocal<PageImportCache> ACTIVE = new ThreadLocal<>();
    private final Set<String> refreshes = new LinkedHashSet<>();

    private PageImportCache() {}

    /**
     * Identifies editor saves that run as part of a ZIP import.
     * @return true while the calling thread has an active import batch
     */
    public static boolean isImporting() {
        return ACTIVE.get() != null;
    }

    /**
     * Runs the import on the calling thread. Nested calls share that thread's batch.
     * The outermost call reloads the affected local caches and releases the batch
     * before sending its notifications, so {@link ClusterDB} can enqueue them normally.
     * This cleanup also runs if the import throws because earlier saves may already
     * have committed.
     *
     * @param importContent synchronous work that saves the selected import items
     */
    public static void run(Runnable importContent) {
        if (isImporting()) {
            importContent.run();
            return;
        }
        PageImportCache batch = new PageImportCache();
        ACTIVE.set(batch);
        try {
            importContent.run();
        } finally {
            // Folder and page saves commit independently, including on a partially failed import.
            try {
                batch.reloadLocalCaches();
            } finally {
                ACTIVE.remove();
                batch.notifyCluster();
            }
        }
    }

    /**
     * Requests a full document cache reload after a save. During an import, the caller
     * can use the current instance for {@link DocDB#updateInternalCaches(int)} while
     * the full reload is pending. Outside an import, the reload runs immediately.
     *
     * @return the current document cache during an import or the freshly reloaded cache otherwise
     */
    public static DocDB refreshDocumentsAfterSave() {
        if (deferRefresh(DocDB.class.getName())) return DocDB.getInstance();
        return DocDB.getInstance(true);
    }

    /**
     * Records a cluster refresh key once for the active import on this thread.
     * Session and cron commands retain their normal delivery timing.
     *
     * @param key cluster refresh key, such as a cache class name or a document-specific key
     * @return true if the batch will send the notification, false if the caller should handle it immediately
     */
    static boolean deferRefresh(String key) {
        PageImportCache batch = ACTIVE.get();
        if (batch == null || key.startsWith("SessionHolder.") || CronTaskClusterCommand.isCommand(key)) return false;
        batch.refreshes.add(key);
        return true;
    }

    /**
     * Rebuilds the requested local caches. A folder change also requires a document
     * reload because folder properties determine generated page URLs. The document
     * reload runs first so the folder cache can build navigation links from those URLs.
     */
    private void reloadLocalCaches() {
        boolean groupsChanged = refreshes.contains(GroupsDB.class.getName());
        // Folder properties affect generated page URLs. GroupsDB in turn uses DocDB for navbar links.
        if (groupsChanged) refreshes.add(DocDB.class.getName());
        if (refreshes.contains(DocDB.class.getName())) DocDB.getInstance(true);
        if (groupsChanged) GroupsDB.getInstance(true);
    }

    /**
     * Enqueues any full document and folder refreshes in that order, then the remaining
     * distinct keys in the order received. Document-specific keys are also sent after a
     * full reload because peers use them to run publication listeners, invalidate related
     * caches and update the search index for each changed page.
     */
    private void notifyCluster() {
        if (refreshes.remove(DocDB.class.getName())) ClusterDB.addRefresh(DocDB.class);
        if (refreshes.remove(GroupsDB.class.getName())) ClusterDB.addRefresh(GroupsDB.class);
        // Keep individual document keys for publication listeners, cache invalidation and index replay.
        refreshes.forEach(ClusterDB::addRefresh);
    }
}
