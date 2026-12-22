package sk.iway.iwcm.editor.rest;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.Constants;

/**
 * Direct mirrors shown before deleting selected pages or folders.
 */
@Getter
@Setter
public class DeleteMirrorsResult {
    private List<Item> items = new ArrayList<>();
    private boolean hiddenMirrors;
    private boolean pageFileCleanupAvailable;
    private boolean pageFileCleanupDefaultChecked;

    /** With history disabled, deletion bypasses Trash even for active pages and folders. */
    public boolean isHistoryDisabled() { return Constants.getBoolean("editorDisableHistory"); }

    @Getter
    @AllArgsConstructor
    public static class Item {
        private final int id;
        private final String fullPath;
        private final String domainName;
    }
}
