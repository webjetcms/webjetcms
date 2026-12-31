package sk.iway.iwcm.components.ai.rest;

import sk.iway.iwcm.Logger;
import sk.iway.iwcm.common.FilePathTools;
import sk.iway.iwcm.sync.export.SyncExportStorage;

/** Scheduled cleanup of temporary AI files and temporary page import/export data. */
public class AiTempFileRemover {

    private static final int REMOVE_OLDER_THAN_HOURS = 24;

    /**
     * Runs both cleanup jobs independently so a failure in one still allows the other to run.
     * @param args unused scheduler arguments
     */
    public static void main(String[] args)
	{
        try {
            FilePathTools.runTempFileCleanup(() -> AiTempFileStorage.removeOldTempFiles(REMOVE_OLDER_THAN_HOURS));
        } catch (Exception e) {
            Logger.error(e);
        }
        try {
            SyncExportStorage.removeOldExports(REMOVE_OLDER_THAN_HOURS);
        } catch (Exception e) {
            Logger.error(e);
        }
    }

}
