package sk.iway.iwcm.components.ai.chat;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.components.ai.dto.TokenBreakdown;
import sk.iway.iwcm.components.ai.dto.WebpageEditorContext;
import sk.iway.iwcm.components.ai.tools.AiCreatedEntity;
import sk.iway.iwcm.components.ai.tools.runtime.AiTaskPlan;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol.Call;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol.Result;

/** Full message text and provider resource ownership for one generation attempt. */
@Getter
@Setter
public class AiChatEntry {
    private String id;
    private String requestId;
    private String turnId;
    private long sortOrder;
    private String role;
    private String text;
    private String inputValue;
    /** Indicates that the input is a selected rich-text fragment rather than a complete page. */
    private boolean inputIsSelectedTextInEditor;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private WebpageEditorContext webpageEditor;
    private String status;
    private Date created;
    private Date updated;
    private int totalTokens;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private TokenBreakdown tokenBreakdown;
    private String errorCategory;
    private Integer providerStatus;
    private Boolean retryable;
    /** Outstanding endpoint call and results acknowledged for this saved answer. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Call pendingToolCall;
    /** Latest plan survives cancellation even if the browser has yet to acknowledge the update. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private AiTaskPlan plan;
    /** Absent in older transcripts, where a pending write may already have run. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean pendingWriteClaimed;
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<Result> toolResults = List.of();
    @JsonInclude(JsonInclude.Include.NON_DEFAULT)
    private boolean toolWriteIssued;
    @JsonInclude(JsonInclude.Include.NON_DEFAULT)
    private boolean noToolAction;
    @JsonInclude(JsonInclude.Include.NON_DEFAULT)
    private boolean folderRequested;
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<WriteOutcome> writeOutcomes = new ArrayList<>();
    private String providerResponseId;
    /** Last validated tool decision; later rejected provider responses are retained only for cleanup. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String toolResponseId;
    /** Provider function call being answered on the next round, paired with toolResponseId. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String toolCallId;
    /** Earlier provider rounds for this answer that still need remote deletion. */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<String> earlierProviderResponseIds = new ArrayList<>();
    private boolean storageUnknown;
    private boolean providerDeleted;
    private List<AiChatAttachment> attachments = List.of();
    /** Extracted source retained locally so later tool turns do not depend on provider memory or repeat image analysis. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String preparedAttachmentContext;

    /** Retains earlier provider responses for deletion even when a later round fails. */
    public void recordProviderResponse(String responseId) {
        if (responseId != null && !responseId.equals(providerResponseId)) {
            if (providerResponseId != null && !providerDeleted) earlierProviderResponseIds.add(providerResponseId);
            providerResponseId = responseId;
            providerDeleted = false;
        }
        storageUnknown = false;
    }

    /** Every accepted or rejected provider round remains owned until its deletion succeeds. */
    public List<String> responsesToDelete() {
        if (providerResponseId == null || providerDeleted) return earlierProviderResponseIds;
        var ids = new ArrayList<>(earlierProviderResponseIds);
        ids.add(providerResponseId);
        return ids;
    }

    /** Records the provider continuation and reserves a summary for a possible write. */
    public void awaitToolResult(Call call, String callId, int tokens, TokenBreakdown breakdown) {
        plan = AiTaskPlan.start(plan, call);
        pendingToolCall = call;
        toolResponseId = providerResponseId;
        toolCallId = callId;
        pendingWriteClaimed = call.write() ? Boolean.FALSE : null;
        if (call.write()) writeOutcomes.add(WriteOutcome.pending(call.name()));
        totalTokens = tokens;
        tokenBreakdown = breakdown;
        updated = new Date();
    }

    /** A missing claim flag in a legacy transcript gives no assurance that replay is safe. */
    public boolean pendingWriteMayHaveRun() {
        return pendingToolCall != null && pendingToolCall.write() && !Boolean.FALSE.equals(pendingWriteClaimed);
    }

    /** Claims the matching write once while the caller holds the owner lock. */
    public boolean claimPendingWrite(Call call) {
        if (!Boolean.FALSE.equals(pendingWriteClaimed) || pendingToolCall == null || !pendingToolCall.write()
                || !pendingToolCall.name().equals(call.name()) || !AiToolProtocol.sameJson(pendingToolCall.arguments(), call.arguments())) return false;
        pendingWriteClaimed = true;
        toolWriteIssued = true;
        return true;
    }

    /** Completes the pending call after the store has validated the result and transcript revision. */
    public void acceptToolResult(List<Result> results) {
        if (pendingToolCall.write() || pendingToolCall.progress() != null) {
            var outcome = WriteOutcome.from(results.get(results.size() - 1), pendingToolCall.rowReorder());
            plan = AiTaskPlan.finish(plan, pendingToolCall.progress(), outcome);
            if (pendingToolCall.write()) {
                if (writeOutcomes.isEmpty()) writeOutcomes.add(outcome); // Older transcripts have no reserved summary.
                else writeOutcomes.set(writeOutcomes.size() - 1, outcome);
            }
        }
        toolResults = results;
        pendingToolCall = null;
    }

    /** Keeps uncertain writes visible when a worker stops or its lease expires. */
    public void stop() {
        status = "stopped";
        if (pendingToolCall != null && pendingToolCall.write() && !pendingWriteMayHaveRun()) {
            writeOutcomes.remove(writeOutcomes.size() - 1);
        }
        errorCategory = pendingWriteMayHaveRun() ? "TOOL_OUTCOME_UNKNOWN" : "CANCELLED";
        if (toolWriteIssued) retryable = false;
        pendingToolCall = null;
        updated = new Date();
    }

    /** Navigation is resolved from the current tool definition when a saved conversation is opened. */
    @JsonIgnoreProperties(value = {"createdPage", "createdEntities"}, allowGetters = true)
    public record WriteOutcome(String name, int status, boolean uncertain, boolean rejected, List<Long> ids,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) List<AiCreatedEntity> createdEntities,
            @JsonInclude(JsonInclude.Include.NON_NULL) List<Long> failedIds) {
        public WriteOutcome {
            createdEntities = createdEntities == null ? List.of() : List.copyOf(createdEntities);
            if (failedIds != null) failedIds = List.copyOf(failedIds);
        }

        public WriteOutcome(String name, int status, boolean uncertain, boolean rejected, List<Long> ids, List<AiCreatedEntity> createdEntities) {
            this(name, status, uncertain, rejected, ids, createdEntities, null);
        }

        public WriteOutcome(String name, int status, boolean uncertain, boolean rejected, List<Long> ids) {
            this(name, status, uncertain, rejected, ids, List.of());
        }

        public static WriteOutcome pending(String name) {
            return new WriteOutcome(name, 0, true, false, List.of());
        }

        private static boolean isDirectFolderWrite(String name) {
            return "groups_add".equals(name) || "groups_edit".equals(name);
        }

        /** Older direct folder summaries omitted groupId. Never replace a different recorded ID. */
        public boolean matchesStoredIds(List<Long> storedIds) {
            return ids.equals(storedIds) || (isDirectFolderWrite(name) && ids.size() == 1 && storedIds != null && storedIds.isEmpty());
        }

        public static WriteOutcome from(Result observation, boolean rowReorder) {
            Map<?, ?> body = observation.result() instanceof Map<?, ?> map ? map : Map.of();
            boolean rejected = observation.status() < 200 || observation.status() >= 300 || Result.hasErrors(body)
                    || (rowReorder && Boolean.FALSE.equals(observation.result()));
            if (!rejected && observation.recoversFromTrash()) {
                List<Long> recovered = recoveryIds(body.get("recoveredIds"));
                List<Long> failed = recoveryIds(body.get("failedIds"));
                List<Long> requested = recoveryIds(observation.arguments().get("ids[]"));
                // Older responses and missing rows cannot confirm which records changed.
                if (!completeRecovery(requested, recovered, failed)) {
                    return new WriteOutcome(observation.name(), observation.status(), true, false, List.of());
                }
                return new WriteOutcome(observation.name(), observation.status(), observation.uncertain(),
                        !failed.isEmpty(), recovered, List.of(), failed);
            }
            List<?> rows = body.get("data") instanceof List<?> data ? data : List.of(body);
            String idField = isDirectFolderWrite(observation.name()) || "groups_handle_editor".equals(observation.name()) ? "groupId" : "id";
            List<Long> ids = new ArrayList<>();
            for (Object row : rows) {
                if (row instanceof Map<?, ?> record) {
                    Long id = Result.numericId(record.get(idField));
                    if (id != null) ids.add(id);
                }
            }
            boolean uncertain = observation.uncertain() || observation.status() == 0 || observation.status() >= 500;
            return new WriteOutcome(observation.name(), observation.status(), uncertain, rejected, ids);
        }

        private static List<Long> recoveryIds(Object value) {
            if (!(value instanceof List<?> values)) return null;
            List<Long> ids = values.stream().map(Result::numericId).toList();
            return ids.contains(null) ? null : ids;
        }

        private static boolean completeRecovery(List<Long> requested, List<Long> recovered, List<Long> failed) {
            if (requested == null || requested.isEmpty() || recovered == null || failed == null) return false;
            var remaining = new HashSet<>(requested);
            for (Long id : recovered) if (!remaining.remove(id)) return false;
            for (Long id : failed) if (!remaining.remove(id)) return false;
            return remaining.isEmpty();
        }
    }
}
