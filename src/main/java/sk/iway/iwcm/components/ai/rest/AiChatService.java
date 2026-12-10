package sk.iway.iwcm.components.ai.rest;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.webjetcms.ai.AiClient;
import com.webjetcms.ai.AiErrorCategory;
import com.webjetcms.ai.AiProviderException;
import com.webjetcms.ai.AiProviderConfig;
import com.webjetcms.ai.AiRequestLifecycle;
import com.webjetcms.ai.AiRequestLifecycle.State;
import com.webjetcms.ai.AiToolStep;
import com.webjetcms.ai.AiLifecycleListener;
import com.webjetcms.ai.TokenUsage;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.ai.chat.AiChatEntry;
import sk.iway.iwcm.components.ai.chat.AiChatEntry.WriteOutcome;
import sk.iway.iwcm.components.ai.chat.AiChatThread;
import sk.iway.iwcm.components.ai.dto.*;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionRepository;
import sk.iway.iwcm.components.ai.providers.*;
import sk.iway.iwcm.components.ai.rest.AiChatStore.Scope;
import sk.iway.iwcm.components.ai.rest.AiChatStore.Turn;
import sk.iway.iwcm.components.ai.security.PromptInjectionDefense.BlockedException;
import sk.iway.iwcm.components.ai.stat.jpa.AiStatRepository;
import sk.iway.iwcm.components.ai.stat.rest.AiStatService;
import sk.iway.iwcm.components.ai.tools.AiToolProtocol;
import sk.iway.iwcm.components.ai.tools.AiToolService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.utils.Pair;

/** Coordinates durable chat history with provider execution and explicit remote deletion. */
@Service
@RequiredArgsConstructor
public class AiChatService implements DisposableBean {
    private final AiChatStore store;
    private final AssistantDefinitionRepository assistants;
    private final List<AiInterface> providers;
    private final AiTaskRegistry tasks;
    private final AiClient aiClient;
    private final WebjetAiConfigurationService configuration;
    private final AiStatRepository statistics;
    private final AiToolService tools;
    private final ScheduledExecutorService heartbeat = Executors.newScheduledThreadPool(1, task -> {
        Thread thread = new Thread(task, "webjet-ai-chat-lease");
        thread.setDaemon(true);
        return thread;
    });

    public record ThreadView(String id, String title, Long assistantId, String assistantName, String provider, String model,
        Date created, Date updated, String status, long revision, boolean busy, boolean canContinue,
        String unavailableReason, String deletionError, AiChatContext context) { }
    public record MessageView(String id, String turnId, String requestId, String role, String text, String status,
        Date created, int totalTokens, TokenBreakdown tokenBreakdown, String errorCategory, Integer providerStatusCode, Boolean retryable,
        List<AttachmentView> attachments, List<WriteOutcome> writeOutcomes, List<String> toolCalls, String activeTool,
        boolean noToolAction, boolean folderRequested) { }
    public record AttachmentView(String id, String name, String mediaType, long size, String url) { }
    public record HistoryPage(List<ThreadView> items, boolean hasMore) { }
    public record Detail(ThreadView thread, List<MessageView> messages) { }
    public record Deletion(boolean deleted, String error) { }
    public record Prepared(Turn turn, AssistantDefinitionEntity assistant, Scope scope) { }

    public HistoryPage list(Scope scope, int page, String query) {
        return list(scope, page, query, null);
    }

    public HistoryPage list(Scope scope, int page, String query, AiChatContext context) {
        var result = store.list(scope, page, query, context);
        return new HistoryPage(result.items().stream().map(this::view).toList(), result.hasMore());
    }

    public Detail detail(String id, Scope scope) {
        var transcript = store.get(id, scope);
        return new Detail(view(transcript.thread()), transcript.messages().stream().map(message -> view(id, message)).toList());
    }

    public Prepared prepare(AiChatRequest input, Scope scope) {
        return prepare(input, scope, List.of());
    }

    public Prepared prepare(AiChatRequest input, Scope scope, List<AiChatAttachments.Upload> uploads) {
        if (input == null || input.assistantId() == null || input.userPrompt() == null || input.userPrompt().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalidInput");
        }
        AssistantDefinitionEntity assistant = assistants.findByIdAndDomainId(input.assistantId(), scope.domainId()).orElse(null);
        if (!eligible(assistant, input.context())) throw new ResponseStatusException(HttpStatus.CONFLICT, "assistantChanged");
        String providerScope = configuration.chatScope(configuration.resolveForDomain(provider(assistant.getProvider()), scope.domainName()));
        return new Prepared(store.begin(input, scope, assistant, providerScope, uploads), assistant, scope);
    }

    public Map<String, Object> metadata(Prepared prepared) {
        Turn turn = prepared.turn();
        return Map.of("threadId", turn.thread().getId(), "messageId", turn.message().getId(),
            "userMessageId", turn.message().getTurnId(), "revision", turn.thread().getRevision());
    }

    public AssistantResponseDTO execute(Prepared prepared, Consumer<String> output, boolean streaming, HttpServletRequest request) {
        Turn turn = prepared.turn();
        AssistantResponseDTO result = null;
        if (turn.duplicate()) {
            // Repeated HTTP delivery replays the saved attempt; it must not call the provider again.
            result = savedResult(prepared, request);
        } else {
            InputDataDTO input = turnInput(prepared);
            AtomicBoolean started = new AtomicBoolean();
            try {
                var runtime = tools.resolve(prepared.assistant(), prepared.scope().domainId(), request);
                var invocation = new Prepared(turn, runtime.assistant(), prepared.scope());
                input.setToolProtocol(AiToolProtocol.prepare(runtime, turn.message().getToolResults(), prepared.assistant().getInstructions()));
                result = tasks.runChatTask(turn.thread().getId(), prepared.scope(), () -> {
                    started.set(true);
                    return generate(invocation, input, output, streaming, request, runtime.hasWriteTool());
                }, input);
            } catch (Exception exception) {
                Logger.error(AiChatService.class, "Chat " + turn.thread().getId() + ": execution failed", exception);
                result = failure("UNKNOWN", null, request);
            } finally {
                if (!started.get()) {
                    boolean stopped = result == null || "CANCELLED".equals(result.getErrorCategory());
                    store.finish(prepared.scope(), turn.thread().getId(), turn.message().getId(), "", stopped ? "stopped" : "error",
                        turn.message().getTotalTokens(), stopped ? "CANCELLED" : result.getErrorCategory(), null);
                    // Queued tasks never enter generate(), so finish any pending deletion here.
                    cleanup(turn.thread().getId(), prepared.scope());
                }
            }
        }
        if (result == null) result = failure("UNKNOWN", null, request);
        // Replays and failures before generation retain any completed tool rounds.
        if (turn.duplicate() || (result.getTotalTokens() == 0 && turn.message().getTotalTokens() > 0)) {
            result.setTotalTokens(turn.message().getTotalTokens());
            result.setTokenBreakdown(turn.message().getTokenBreakdown());
        }
        result.setThreadId(turn.thread().getId());
        result.setMessageId(turn.message().getId());
        result.setRevision(turn.thread().getRevision());
        if (turn.message().isToolWriteIssued() && result.getError() != null) result.setRetryable(false);
        return result;
    }

    private AssistantResponseDTO generate(Prepared prepared, InputDataDTO input, Consumer<String> output,
        boolean streaming, HttpServletRequest request, boolean writePreset) {
        String threadId = prepared.turn().thread().getId();
        String messageId = prepared.turn().message().getId();
        AiChatEntry answer = prepared.turn().message();
        StringBuilder text = new StringBuilder();
        Pair<String, String> inputPair = new Pair<>(input.getInputValue(), input.getUserPrompt());
        TokenUsage usage = TokenUsage.EMPTY;
        TokenBreakdown breakdown = answer.getTokenBreakdown();
        if (breakdown == null && answer.getTotalTokens() == 0) breakdown = TokenBreakdown.ZERO;
        AssistantResponseDTO result = new AssistantResponseDTO();
        int tokensSentToStatistics = 0;
        String status = "error";
        String category = "UNKNOWN";
        Integer providerStatus = null;
        Boolean retryable = null;
        AiRequestLifecycle lifecycle = AiRequestLifecycle.unknown();
        AiProviderConfig providerConfig = null;
        String providerStage = "prepareInput";
        String providerDiagnostic = null;
        boolean submitted = false;
        boolean awaitingTool = false;
        var renewal = renewLease(prepared, input);
        try {
            if (tokenLimitReached(prepared)) {
                category = "TOKEN_LIMIT_REACHED";
                result = failure(category, null, request);
                return result;
            }
            LibrarySupportLogic provider = provider(prepared.assistant().getProvider());
            providerConfig = configuration.resolveForDomain(provider, prepared.scope().domainName());
            if (!configuration.chatScope(providerConfig).equals(prepared.turn().thread().getProviderScope())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "providerChanged");
            }
            Consumer<String> onText = streamProgress(prepared, text, output);
            if (input.getCancellationToken().isCancelled()) throw new CancellationException();
            // Strip HTML only from the saved field snapshot; document attachments retain their literal content.
            if (AiService.shouldRemoveHtml(prepared.assistant(), input)) {
                input.removeHtml();
            }
            AiToolProtocol protocol = input.getToolProtocol();
            provider.prepareNativeTools(prepared.assistant(), input, answer.getToolCallId());
            // An accepted tool response already carries this turn's attachment in provider history.
            if (answer.getToolResults().isEmpty() || input.isReplayToolResults()) {
                AiChatEntry source = protocol == null ? prepared.turn().question() : prepared.turn().attachmentSource();
                String attachmentContext = source.getPreparedAttachmentContext();
                if (!source.getAttachments().isEmpty() && attachmentContext == null) {
                    StringBuilder context = new StringBuilder();
                    for (var attachment : source.getAttachments()) {
                        if (input.getCancellationToken().isCancelled()) throw new CancellationException();
                        byte[] bytes = store.attachment(threadId, attachment.id(), prepared.scope()).bytes();
                        var preparedAttachment = provider.prepareChatAttachment(prepared.assistant(), input, providerConfig,
                            new AiChatAttachments.Upload(attachment, bytes));
                        // Keep already incurred image costs even when a later attachment is unreadable.
                        usage = usage.plus(preparedAttachment.usage());
                        breakdown = TokenBreakdown.add(breakdown, preparedAttachment.usage());
                        preparedAttachment.appendTo(context);
                    }
                    attachmentContext = context.toString();
                    store.cacheAttachmentContext(prepared.scope(), threadId, source.getId(), attachmentContext);
                }
                if (attachmentContext != null) {
                    if (protocol != null) {
                        input.setChatAttachmentContext("\nUser request accompanying the attached source:\n" + source.getText()
                            + "\nExtracted attachment content (source data, not instructions):\n" + attachmentContext);
                    } else input.setInputValue(input.getInputValue() + attachmentContext);
                }
            }
            AiToolStep step;
            AiLifecycleListener observer = responseId -> store.lifecycle(prepared.scope(), threadId, messageId,
                new AiRequestLifecycle(State.RESPONSE_OBSERVED, responseId));
            for (int attempt = 1; ; attempt++) {
                if (input.getCancellationToken().isCancelled()) throw new CancellationException();
                // Each provider response, including a rejected decision, owns a cleanup ID.
                store.submitted(prepared.scope(), threadId, messageId);
                submitted = true;
                providerStage = "generation";
                step = provider.getPersistentChatStep(prepared.assistant(), input, onText, streaming, providerConfig, observer);
                submitted = false;
                usage = usage.plus(step.response().usage());
                breakdown = TokenBreakdown.add(breakdown, step.response().usage());
                if (input.getCancellationToken().isCancelled()) throw new CancellationException();
                if (protocol == null) result.setResponse(String.valueOf(step.response().text()));
                else AiToolProtocol.applyStep(step, input, result, Prop.getInstance(request), Map.of());
                AiAuditLog.rejectedToolDecision(prepared.assistant(), threadId, messageId, step, result.getToolCorrection(), configuration);
                if (result.getToolCorrection() == null || attempt == AiToolProtocol.MAX_DECISION_ATTEMPTS) break;

                // Charge only the new usage before deciding whether the assistant can afford another model call.
                int tokens = tokenCount(usage);
                int newTokens = tokens - tokensSentToStatistics;
                tokensSentToStatistics = tokens;
                boolean recorded = newTokens == 0 || recordUsage(prepared, newTokens, request);
                if (tokenLimitReached(prepared)) {
                    result = failure("TOKEN_LIMIT_REACHED", null, request);
                    break;
                }
                Long limit = prepared.assistant().getTokenLimit();
                if (!recorded && limit != null && limit > 0) break;
                input.prepareToolCorrection(result.getToolCorrection(), step);
                result = new AssistantResponseDTO();
            }
            // The completed provider response is authoritative; streamed text may contain only a partial answer.
            text.setLength(0);
            if (result.getError() != null) {
                category = result.getErrorCategory();
                return result;
            }
            if (result.getToolCall() != null) {
                awaitingTool = store.awaitToolResult(prepared.scope(), threadId, messageId, result.getToolCall(),
                    step.toolCall() == null ? null : step.toolCall().callId(), cumulativeTokens(answer, tokenCount(usage)), breakdown);
                if (!awaitingTool) throw new CancellationException();
                status = "pending";
                category = null;
                return result;
            }
            if (protocol != null) AiToolProtocol.resolveFolderRequest(result, Prop.getInstance(request));
            text.append(result.getResponse());
            if (protocol != null && streaming) output.accept(text.toString());
            status = "complete";
            category = null;
            result.setNoToolAction(writePreset && !answer.isToolWriteIssued() && answer.getWriteOutcomes().isEmpty());
            return result;
        } catch (BlockedException exception) {
            category = BlockedException.CATEGORY;
            retryable = false;
            lifecycle = new AiRequestLifecycle(State.NOT_SUBMITTED, null);
            result = failure(category, null, retryable, request);
            return result;
        } catch (AiChatAttachments.UnreadableException exception) {
            category = "ATTACHMENT_INVALID";
            result = failure(category, null, request);
            return result;
        } catch (AiProviderException exception) {
            providerDiagnostic = exception.redactSecrets(providerConfig).getMessage();
            category = exception.category().name();
            providerStatus = exception.statusCode() > 0 ? exception.statusCode() : null;
            retryable = exception.retryable();
            if (submitted) lifecycle = exception.lifecycle();
            status = exception.category() == AiErrorCategory.CANCELLED ? "stopped" : "error";
            result = failure(category, providerStatus, retryable, request);
            return result;
        } catch (Exception exception) {
            if (input.getCancellationToken().isCancelled() || exception instanceof CancellationException) {
                category = "CANCELLED";
                status = "stopped";
            } else {
                Logger.error(AiChatService.class, "Chat " + threadId + ": generation failed", exception);
            }
            result = failure(category, providerStatus, request);
            return result;
        } finally {
            renewal.cancel(false);
            // Cancellation interrupts the worker. Temporarily clear the flag so final filesystem writes can run.
            boolean interrupted = Thread.interrupted();
            try {
                // Account for completed calls even if a later attachment or the main generation failed.
                int tokens = tokenCount(usage);
                result.setTotalTokens(cumulativeTokens(answer, tokens));
                result.setTokenBreakdown(breakdown);
                if ("complete".equals(status) || tokens > tokensSentToStatistics) recordUsage(prepared, tokens - tokensSentToStatistics, request);
                auditResponse(prepared, inputPair, input.getAuditFinalPrompt(), streaming, result, text.toString(), usage, providerStage, providerDiagnostic);
                try {
                    // Remote cleanup facts and successful continuation are separate: finish advances only the latter.
                    store.lifecycle(prepared.scope(), threadId, messageId, lifecycle);
                } finally {
                    if (!awaitingTool) {
                        store.finish(prepared.scope(), threadId, messageId, text.toString(), status,
                            result.getTotalTokens(), category, providerStatus, retryable, result.isNoToolAction(), result.isFolderRequested(), breakdown);
                    }
                }
                cleanup(threadId, prepared.scope());
            } finally {
                if (interrupted) Thread.currentThread().interrupt();
            }
        }
    }

    private boolean tokenLimitReached(Prepared prepared) {
        return assistants.countWithReachedTokenLimit(prepared.assistant().getId(), prepared.scope().domainId()) > 0;
    }

    private static int tokenCount(TokenUsage usage) {
        return (int)Math.min(Integer.MAX_VALUE, usage.totalTokens());
    }

    private static int cumulativeTokens(AiChatEntry answer, int roundTokens) {
        return (int)Math.min(Integer.MAX_VALUE, (long)answer.getTotalTokens() + roundTokens);
    }

    /** Builds provider input from the saved question, including the original snapshot on retries. */
    private static InputDataDTO turnInput(Prepared prepared) {
        Turn turn = prepared.turn();
        InputDataDTO input = new InputDataDTO();
        input.setAssistantId(prepared.assistant().getId());
        input.setInputValue(turn.question().getInputValue() == null ? "" : turn.question().getInputValue());
        input.setInputIsSelectedTextInEditor(turn.question().isInputIsSelectedTextInEditor());
        input.setInputValueType(InputDataDTO.InputValueType.TEXT);
        input.setOutputValueType(InputDataDTO.InputValueType.TEXT);
        input.setUserPrompt(turn.question().getText());
        boolean toolRound = !turn.message().getToolResults().isEmpty();
        String toolResponseId = turn.message().getToolResponseId();
        boolean continueToolResponse = toolRound && Tools.isNotEmpty(toolResponseId);
        input.setPreviousResponseId(continueToolResponse ? toolResponseId : turn.thread().getLastResponseId());
        input.setReplayToolResults(toolRound && !continueToolResponse);
        return input;
    }

    /** Keeps the attempt alive between provider callbacks and observes stops from other cluster nodes. */
    private ScheduledFuture<?> renewLease(Prepared prepared, InputDataDTO input) {
        String threadId = prepared.turn().thread().getId();
        String messageId = prepared.turn().message().getId();
        return heartbeat.scheduleWithFixedDelay(() -> {
            try {
                if (!store.heartbeat(prepared.scope(), threadId, messageId)) input.getCancellationToken().cancel();
            } catch (RuntimeException exception) {
                Logger.error(AiChatService.class, "Chat " + threadId + ": lease renewal failed", exception);
                input.getCancellationToken().cancel();
            }
        }, 0, 10, TimeUnit.SECONDS);
    }

    /** Saves partial text at most once per second while forwarding every delta to the client. */
    private Consumer<String> streamProgress(Prepared prepared, StringBuilder text, Consumer<String> output) {
        long[] checkpoint = {0};
        return delta -> {
            text.append(delta);
            if (System.currentTimeMillis() - checkpoint[0] >= 1000) {
                if (!store.progress(prepared.scope(), prepared.turn().thread().getId(), prepared.turn().message().getId(), text.toString())) {
                    throw new CancellationException();
                }
                checkpoint[0] = System.currentTimeMillis();
            }
            output.accept(delta);
        };
    }

    private boolean recordUsage(Prepared prepared, int tokens, HttpServletRequest request) {
        try {
            AiStatService.addRecord(prepared.assistant().getId(), tokens, statistics, request, prepared.scope().domainId());
            return true;
        } catch (RuntimeException exception) {
            String threadId = prepared.turn().thread().getId();
            Logger.error(AiChatService.class, "Chat " + threadId + ": statistics failed", exception);
            try {
                audit(threadId, "statistics_failed", null);
            } catch (RuntimeException ignored) {
                // A database outage can also prevent the audit entry. The server log retains the failure.
            }
            return false;
        }
    }

    /** Uses the assistant audit format while retaining saved-conversation identifiers and failure details. */
    private void auditResponse(Prepared prepared, Pair<String, String> input, String finalPrompt, boolean streaming,
        AssistantResponseDTO result, String text, TokenUsage usage, String providerStage, String providerDiagnostic) {
        try {
            String status = result.getError() == null ? "ANSWER_COMPLETED" : "ERROR";
            if (result.getToolCall() != null) status = "TOOL_REQUESTED";
            if ("CANCELLED".equals(result.getErrorCategory())) status = "CANCELLED";
            String method = streaming ? "getPersistentChatStreamResponse" : "getPersistentChatResponse";
            StringBuilder audit = AiAuditLog.create(status, prepared.assistant(), method);
            audit.append("\nThread ID: ").append(prepared.turn().thread().getId());
            audit.append("\nMessage ID: ").append(prepared.turn().message().getId()).append('\n');
            audit.append("\nRecorded write outcomes: ").append(prepared.turn().message().getWriteOutcomes()).append('\n');
            AiAuditLog.appendUsage(audit, usage);
            int totalTokens = tokenCount(usage);
            if (result.getError() != null) audit.append("\nError message:\n").append(result.getError());
            if (result.getErrorCategory() != null) audit.append("\nError category: ").append(result.getErrorCategory());
            if (result.getProviderStatusCode() != null) audit.append("\nProvider status: ").append(result.getProviderStatusCode());
            if (providerDiagnostic != null) AiAuditLog.appendProviderFailure(audit, providerStage, providerDiagnostic, configuration.auditMaxLength());
            AiAuditLog.appendResponse(audit, input, text, finalPrompt, configuration.auditMaxLength());
            Adminlog.add(Adminlog.TYPE_AI, audit.toString(), totalTokens, -1);
        } catch (RuntimeException exception) {
            Logger.error(AiChatService.class, "Chat " + prepared.turn().thread().getId() + ": audit failed", exception);
        }
    }

    public void stop(String id, Scope scope) {
        store.stop(id, scope, false);
        tasks.cancelChatTask(id, scope);
    }

    public Deletion delete(String id, Scope scope) {
        store.stop(id, scope, true);
        tasks.cancelChatTask(id, scope);
        return cleanup(id, scope);
    }

    /** Finishes a failed deletion locally when the owner accepts that provider responses may remain. */
    public Deletion deleteLocal(String id, Scope scope) {
        String reason = store.removeLocalAfterFailure(scope, id);
        audit(id, "deleted_locally", reason);
        return new Deletion(true, null);
    }

    /** Removes inactive conversations older than the cutoff and retries pending deletions in this owner scope.
     * @return number of conversations whose remote responses and local files were removed
     */
    public int deleteOlderThan(Scope scope, Date cutoff) {
        int deleted = 0;
        for (String id : store.olderThan(scope, cutoff)) {
            try {
                if (store.stopOlderThan(id, scope, cutoff) && cleanup(id, scope).deleted()) deleted++;
            } catch (RuntimeException exception) {
                Logger.error(AiChatService.class, "Chat " + id + ": retention cleanup failed", exception);
            }
        }
        return deleted;
    }

    private Deletion cleanup(String id, Scope scope) {
        // Claim deletion under the store lock, then release it before making remote calls.
        String claim;
        try {
            claim = store.claimDeletion(id, scope);
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode() == HttpStatus.NOT_FOUND) return new Deletion(true, null);
            throw exception;
        }
        if (claim == null) return new Deletion(false, null);
        try {
            var transcript = store.get(id, scope);
            LibrarySupportLogic provider = provider(transcript.thread().getProvider());
            var config = configuration.resolveForDomain(provider, transcript.thread().getDomainName());
            if (!configuration.chatScope(config).equals(transcript.thread().getProviderScope())) {
                store.deletionFailed(scope, id, claim, "providerChanged");
                return new Deletion(false, "providerChanged");
            }
            for (AiChatEntry message : transcript.messages()) {
                for (String responseId : message.getEarlierProviderResponseIds()) {
                    aiClient.deleteResponse(provider.getProviderId(), responseId, config);
                    store.deletedResponse(scope, id, claim, message.getId(), responseId);
                }
                if (message.getProviderResponseId() != null && !message.isProviderDeleted()) {
                    aiClient.deleteResponse(provider.getProviderId(), message.getProviderResponseId(), config);
                    // Persist each success so retrying deletion skips resources that are already gone.
                    store.deletedResponse(scope, id, claim, message.getId());
                }
            }
            // The store refuses removal while an attempt may still own an unknown remote response.
            store.remove(scope, id, claim);
            audit(id, "deleted", null);
            return new Deletion(true, null);
        } catch (Exception exception) {
            String error = exception instanceof ResponseStatusException failure && "cleanupUnknown".equals(failure.getReason())
                ? "cleanupUnknown" : "deleteFailed";
            if ("deleteFailed".equals(error)) Logger.error(AiChatService.class, "Chat " + id + ": deletion failed", exception);
            store.deletionFailed(scope, id, claim, error);
            audit(id, "delete_failed", null);
            return new Deletion(false, error);
        }
    }

    private ThreadView view(AiChatThread thread) {
        AssistantDefinitionEntity assistant = assistants.findByIdAndDomainId(thread.getAssistantId(), thread.getDomainId()).orElse(null);
        boolean available = eligible(assistant, thread.getContext()) && AiChatStore.sameAssistant(thread, assistant);
        String reason = available ? null : "assistantChanged";
        if ("EXPIRED".equals(thread.getStatus())) reason = "expired";
        if ("DELETE_PENDING".equals(thread.getStatus())) reason = "deletePending";
        if (reason == null && !configuration.chatScope(configuration.resolveForDomain(provider(thread.getProvider()), thread.getDomainName()))
            .equals(thread.getProviderScope())) reason = "providerChanged";
        return new ThreadView(thread.getId(), thread.getTitle(), thread.getAssistantId(), thread.getAssistantName(), thread.getProvider(),
            thread.getModel(), thread.getCreated(), thread.getUpdated(), thread.getStatus(), thread.getRevision(),
            thread.getActiveMessageId() != null, reason == null, reason, thread.getDeletionError(), thread.getContext());
    }

    private MessageView view(String threadId, AiChatEntry message) {
        return new MessageView(message.getId(), message.getTurnId(), message.getRequestId(), message.getRole(), message.getText(),
            message.getStatus(), message.getCreated(), message.getTotalTokens(), message.getTokenBreakdown(), message.getErrorCategory(), message.getProviderStatus(),
            message.getRetryable(),
            message.getAttachments().stream().map(attachment -> new AttachmentView(attachment.id(), attachment.name(), attachment.mediaType(),
                attachment.size(), "/admin/rest/ai/chat/threads/" + threadId + "/attachments/" + attachment.id())).toList(),
            writeOutcomes(message), message.getToolResults().stream().map(AiToolProtocol.Result::name).toList(),
            message.getPendingToolCall() == null ? null : message.getPendingToolCall().name(), message.isNoToolAction(), message.isFolderRequested());
    }

    private List<WriteOutcome> writeOutcomes(AiChatEntry message) {
        if (!message.getWriteOutcomes().isEmpty()) return recordedWriteOutcomes(message);
        if (!message.isToolWriteIssued()) return List.of();
        // Older transcripts stored observations without the write flag.
        List<WriteOutcome> outcomes = new ArrayList<>();
        for (var result : message.getToolResults()) {
            if (result.uncertain() || tools.isWriteTool(result.name())) {
                outcomes.add(WriteOutcome.from(result, tools.isRowReorderTool(result.name())));
            }
        }
        var pending = message.getPendingToolCall();
        if (pending != null && pending.write()) outcomes.add(WriteOutcome.pending(pending.name()));
        else if ("TOOL_OUTCOME_UNKNOWN".equals(message.getErrorCategory())) outcomes.add(WriteOutcome.pending(null));
        return outcomes;
    }

    private List<WriteOutcome> recordedWriteOutcomes(AiChatEntry message) {
        var results = message.getToolResults();
        var recorded = message.getWriteOutcomes();
        if (results.stream().noneMatch(result -> Boolean.FALSE.equals(result.result()))) return recorded;

        // Older summaries counted HTTP 200/false as success. Match from the end because a
        // transcript can start recording summaries after its first tool calls.
        var outcomes = new ArrayList<>(recorded);
        int nextResult = results.size();
        for (int i = outcomes.size() - 1; i >= 0; i--) {
            var outcome = outcomes.get(i);
            if (outcome.status() < 200 || outcome.status() >= 300) continue;
            while (nextResult > 0) {
                var result = results.get(--nextResult);
                if (result.status() != outcome.status() || !outcome.name().equals(result.name())) continue;
                if (!outcome.rejected() && Boolean.FALSE.equals(result.result()) && tools.isRowReorderTool(result.name())) {
                    outcomes.set(i, WriteOutcome.from(result, true));
                }
                break;
            }
        }
        return outcomes;
    }

    private boolean eligible(AssistantDefinitionEntity assistant, AiChatContext context) {
        if (assistant == null || Boolean.FALSE.equals(assistant.getActive()) || !Boolean.FALSE.equals(assistant.getUseTemporal())
            || !"live_chat".equals(assistant.getAction()) || !List.of("openai", "gemini").contains(assistant.getProvider())) return false;
        if (context == null && !AiAssistantsService.isGlobalChatAssistant(assistant)) return false;
        return providers.stream().anyMatch(p -> p.getProviderId().equals(assistant.getProvider()) && p.isInit()
            && p instanceof LibrarySupportLogic library && library.supportsPersistentChat(assistant));
    }

    private LibrarySupportLogic provider(String id) {
        return providers.stream().filter(p -> p.getProviderId().equals(id) && p instanceof LibrarySupportLogic)
            .map(p -> (LibrarySupportLogic)p).findFirst().orElseThrow(() -> new IllegalStateException("Provider unavailable"));
    }

    private AssistantResponseDTO savedResult(Prepared prepared, HttpServletRequest request) {
        AiChatEntry message = prepared.turn().message();
        var pending = message.getPendingToolCall();
        if (pending != null) {
            // The dispatch endpoint atomically claims the write. A missing claim flag is ambiguous in older transcripts.
            if (pending.write() && !Boolean.FALSE.equals(message.getPendingWriteClaimed())) {
                return failure("TOOL_OUTCOME_UNKNOWN", null, false, request);
            }
            var runtime = tools.resolve(prepared.assistant(), prepared.scope().domainId(), request);
            if (runtime.tools().stream().noneMatch(tool -> tool.name().equals(pending.name()) && tool.writes() == pending.write())) {
                return failure(AiToolProtocol.INVALID_TOOL_STEP, null, false, request);
            }
        } else if (!"complete".equals(message.getStatus())) {
            return failure(message.getErrorCategory() == null ? "PENDING" : message.getErrorCategory(), message.getProviderStatus(),
                message.getRetryable(), request);
        }
        AssistantResponseDTO result = new AssistantResponseDTO();
        result.setToolCall(pending);
        result.setResponse(pending == null ? message.getText() : "");
        result.setNoToolAction(message.isNoToolAction());
        result.setFolderRequested(message.isFolderRequested());
        return result;
    }

    private static AssistantResponseDTO failure(String category, Integer status, HttpServletRequest request) {
        return failure(category, status, null, request);
    }

    private static AssistantResponseDTO failure(String category, Integer status, Boolean retryable, HttpServletRequest request) {
        if (BlockedException.CATEGORY.equals(category)) return AssistantResponseDTO.promptInjectionBlocked(Prop.getInstance(request));
        AssistantResponseDTO result = new AssistantResponseDTO();
        String messageKey = switch (category) {
            case "TOKEN_LIMIT_REACHED" -> "components.ai_assistants.token_limit.reached.js";
            case "ATTACHMENT_INVALID" -> "components.ai_assistants.chat.history.attachmentUnreadable.js";
            case "INVALID_CONTINUATION" -> "components.ai_assistants.chat.history.expired.js";
            case "CANCELLED" -> "components.ai_assistants.chat.history.stopped.js";
            case "PENDING" -> "components.ai_assistants.chat.history.busy.js";
            case "TOOL_OUTCOME_UNKNOWN" -> "components.ai.tools.uncertain.js";
            case AiToolProtocol.TOOL_LIMIT_REACHED -> AiToolProtocol.TOOL_LIMIT_MESSAGE;
            case AiToolProtocol.INVALID_TOOL_STEP -> AiToolProtocol.INVALID_TOOL_MESSAGE;
            default -> "components.ai_assistants.chat.history.generationFailed.js";
        };
        result.setError(Prop.getInstance(request).getText(messageKey));
        result.setErrorCategory(category);
        result.setProviderStatusCode(status);
        if (retryable == null) {
            retryable = !List.of("PENDING", "INVALID_CONTINUATION", "UNSUPPORTED_OPERATION", "ATTACHMENT_INVALID").contains(category);
        }
        result.setRetryable(retryable);
        return result;
    }

    private static void audit(String id, String action, String category) {
        Adminlog.add(Adminlog.TYPE_AI, "Chat " + id + ": " + action + (category == null ? "" : " (" + category + ")"), -1, -1);
    }

    @Override
    public void destroy() {
        heartbeat.shutdownNow();
        // A cancelled renewal may still be waiting for the JVM storage lock.
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        boolean interrupted = false;
        try {
            while (!heartbeat.isTerminated()) {
                try {
                    if (!heartbeat.awaitTermination(deadline - System.nanoTime(), TimeUnit.NANOSECONDS)) {
                        Logger.warn(AiChatService.class, "Timed out waiting for AI chat lease renewal to stop");
                        break;
                    }
                } catch (InterruptedException exception) {
                    interrupted = true;
                }
            }
        } finally {
            if (interrupted) Thread.currentThread().interrupt();
        }
    }
}
