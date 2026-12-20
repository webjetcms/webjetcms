package sk.iway.iwcm.components.ai.dto;

import java.util.Map;
import java.util.Set;

/** Snapshot of the page and template selected in the editor when a chat turn starts. */
public record WebpageEditorContext(Integer docId, Integer groupId, Integer tempId, boolean pageBuilder, Boolean selectedInColumn) {
    private static final Set<String> LIBRARY_TOOLS = Set.of("page_builder_library_list", "page_builder_library_describe", "page_builder_library_prepare");

    /** Omitting all target fields selects this editor. An explicit destination uses its own template defaults. */
    public void bindLibraryTarget(String toolName, Map<String, Object> arguments) {
        if (!LIBRARY_TOOLS.contains(toolName) || arguments.containsKey("docId")
                || arguments.containsKey("groupId") || arguments.containsKey("tempId")) return;
        boolean existingPage = docId != null && docId != -1;
        if (!existingPage && groupId == null) return;
        if (existingPage) arguments.put("docId", docId);
        if (groupId != null) arguments.put("groupId", groupId);
        if (tempId != null) arguments.put("tempId", tempId);
    }
}
