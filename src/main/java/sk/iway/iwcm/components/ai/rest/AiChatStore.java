package sk.iway.iwcm.components.ai.rest;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.webjetcms.ai.AiRequestLifecycle;
import com.webjetcms.ai.AiRequestLifecycle.State;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.ai.chat.AiChatDocument;
import sk.iway.iwcm.components.ai.chat.AiChatEntry;
import sk.iway.iwcm.components.ai.chat.AiChatFiles;
import sk.iway.iwcm.components.ai.chat.AiChatPaths;
import sk.iway.iwcm.components.ai.chat.AiChatThread;
import sk.iway.iwcm.components.ai.chat.AiChatAttachment;
import sk.iway.iwcm.components.ai.rest.AiChatAttachments.Upload;
import sk.iway.iwcm.components.ai.dto.AiChatRequest;
import sk.iway.iwcm.components.ai.dto.TokenBreakdown;
import sk.iway.iwcm.components.ai.dto.AiChatContext;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol.Call;
import sk.iway.iwcm.i18n.Prop;

/** Private JSON conversations. Provider calls never hold filesystem locks. */
@Service
public class AiChatStore {
    public record Scope(int userId, int domainId, String domainName, Path root) {
        public Scope(int userId, int domainId, String domainName) {
            this(userId, domainId, domainName, storageRoot());
        }

        /** Resolves trusted deployment links even before the chat storage directory exists. */
        static Path storageRoot() {
            try {
                return new File(Tools.getRealPath(AiChatPaths.ROOT)).getCanonicalFile().toPath();
            } catch (IOException exception) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "storageUnavailable", exception);
            }
        }
    }
    public record Turn(AiChatThread thread, AiChatEntry question, AiChatEntry message, boolean duplicate, AiChatEntry attachmentSource) {
        public Turn(AiChatThread thread, AiChatEntry question, AiChatEntry message, boolean duplicate) {
            this(thread, question, message, duplicate, question);
        }
    }
    public record Transcript(AiChatThread thread, List<AiChatEntry> messages) { }
    record DeletionClaim(String id, Transcript transcript) { }
    public record History(List<AiChatThread> items, boolean hasMore) { }

    public History list(Scope scope, int page) {
        return list(scope, page, "");
    }

    public History list(Scope scope, int page, String query) {
        return list(scope, page, query, null);
    }

    public History list(Scope scope, int page, String query, AiChatContext context) {
        String search = normalizeSearch(query).strip();
        return locked(scope, directory -> {
            List<AiChatThread> history = new ArrayList<>();
            forEachConversation(directory, scope, document -> {
                AiChatThread thread = document.getThread();
                if (Objects.equals(thread.getContext(), context) && matchesSearch(document, search)) history.add(thread);
            });
            history.sort(Comparator.comparing(AiChatThread::getUpdated).reversed().thenComparing(AiChatThread::getId, Comparator.reverseOrder()));
            int start = (int)Math.min(history.size(), Math.max(0L, page) * 30L);
            int end = Math.min(history.size(), start + 30);
            return new History(List.copyOf(history.subList(start, end)), end < history.size());
        });
    }

    /** Visits validated transcripts one at a time under the owner lock. */
    private static void forEachConversation(Path directory, Scope scope, Consumer<AiChatDocument> action) throws IOException {
        try (var folders = Files.newDirectoryStream(directory, path -> Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS))) {
            for (Path folder : folders) {
                Path path = threadPath(directory, folder.getFileName().toString());
                AiChatDocument document = AiChatFiles.read(path);
                if (document == null) continue;
                AiChatThread thread = document.getThread();
                validateFile(path, thread);
                if (belongsTo(thread, scope)) action.accept(document);
            }
        }
    }

    private static boolean matchesSearch(AiChatDocument document, String search) {
        if (search.isEmpty()) return true;
        AiChatThread thread = document.getThread();
        return normalizeSearch(thread.getTitle()).contains(search)
            || normalizeSearch(thread.getAssistantName()).contains(search)
            || normalizeSearch(thread.getProvider()).contains(search)
            || document.getMessages().stream().anyMatch(message -> normalizeSearch(message.getText()).contains(search));
    }

    private static String normalizeSearch(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    public Transcript get(String id, Scope scope) {
        requireUuid(id);
        return locked(scope, directory -> {
            Path path = threadPath(directory, id);
            AiChatDocument document = read(path, scope, true);
            if (recover(document)) AiChatFiles.write(path, document);
            return new Transcript(document.getThread(), ordered(document));
        });
    }

    public Turn begin(AiChatRequest input, Scope scope, AssistantDefinitionEntity assistant, String providerScope) {
        return begin(input, scope, assistant, providerScope, List.of());
    }

    public Turn begin(AiChatRequest input, Scope scope, AssistantDefinitionEntity assistant, String providerScope, List<Upload> uploads) {
        requireUuid(input.requestId());
        try {
            AiToolProtocol.validateResults(input.toolResults());
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalidInput");
        }
        // A new thread uses the request ID so resending its first message finds the same conversation.
        String id = input.threadId() == null ? input.requestId() : input.threadId();
        requireUuid(id);
        return locked(scope, directory -> {
            Path path = threadPath(directory, id);
            AiChatDocument document = read(path, scope, input.threadId() != null);
            if (document == null) document = createDocument(id, input, scope, assistant, providerScope);
            AiChatThread thread = document.getThread();
            if (!Objects.equals(thread.getContext(), input.context())) throw conflict("requestChanged");
            boolean recovered = recover(document);
            // Check duplicate delivery before revision/busy checks: the original request already advanced them.
            Turn duplicate = duplicateTurn(document, input, uploads);
            if (duplicate != null) {
                boolean resumed = resumeToolRound(duplicate, input, assistant, providerScope);
                if (recovered || resumed) AiChatFiles.write(path, document);
                return resumed ? activeTurn(document, duplicate.question(), duplicate.message()) : duplicate;
            }
            if (!input.toolResults().isEmpty()) throw conflict("requestChanged");
            // A genuinely new attempt must still match the configuration and revision the client last read.
            if ("EXPIRED".equals(thread.getStatus())) throw conflict("expired");
            if (!"ACTIVE".equals(thread.getStatus())) throw conflict("deletePending");
            if (thread.getActiveMessageId() != null) throw conflict("busy");
            if (!sameAssistant(thread, assistant)) throw conflict("assistantChanged");
            if (!providerScope.equals(thread.getProviderScope())) throw conflict("providerChanged");
            if (input.threadId() != null && !Objects.equals(input.revision(), thread.getRevision())) throw conflict("stale");

            List<Upload> storedUploads = uploads.isEmpty() ? List.of() : AiChatAttachments.numbered(path.getParent(),
                document.getMessages().stream().flatMap(message -> message.getAttachments().stream()).toList(), uploads);
            AiChatEntry question = prepareQuestion(document, input, storedUploads);
            // Reserve the answer before provider execution so another request cannot start a competing turn.
            AiChatEntry answer = document.append(input.requestId(), "assistant", question.getId());
            answer.setStatus("pending");
            thread.setRevision(thread.getRevision() + 1);
            thread.setActiveMessageId(answer.getId());
            thread.setStopRequested(false);
            thread.setLeaseUntil(lease());
            thread.setUpdated(new Date());
            // Publish JSON last so a saved message only references uploads that were written successfully.
            writeTurn(directory, path, document, storedUploads);
            return activeTurn(document, question, answer);
        });
    }

    /** Selects the source for a tool follow-up from the transcript already loaded for this turn. */
    private static Turn activeTurn(AiChatDocument document, AiChatEntry question, AiChatEntry answer) {
        return new Turn(document.getThread(), question, answer, false, document.attachmentSource(question));
    }

    /** Captures the owner and configuration that subsequent turns must continue to match. */
    private static AiChatDocument createDocument(String id, AiChatRequest input, Scope scope,
        AssistantDefinitionEntity assistant, String providerScope) {
        AiChatThread thread = new AiChatThread();
        thread.setId(id);
        thread.setUserId(scope.userId());
        thread.setDomainId(scope.domainId());
        thread.setDomainName(scope.domainName());
        thread.setAssistantId(assistant.getId());
        thread.setAssistantName(assistant.getName());
        if (Tools.isNotEmpty(assistant.getDescription())) {
            thread.setAssistantName(assistant.getDisplayName(Prop.getInstance()));
        }
        thread.setProvider(assistant.getProvider());
        thread.setProviderScope(providerScope);
        thread.setModel(assistant.getModel());
        thread.setAssistantVersion(assistantVersion(assistant));
        thread.setContext(input.context());
        String title = input.userPrompt().strip().replaceAll("(?U)\\s+", " ");
        thread.setTitle(title.substring(0, title.offsetByCodePoints(0, Math.min(80, title.codePointCount(0, title.length())))));
        thread.setCreated(new Date());
        thread.setUpdated(thread.getCreated());
        AiChatDocument document = new AiChatDocument();
        document.setThread(thread);
        return document;
    }

    /** Replays the same HTTP delivery only when its original question and uploads still match. */
    private static Turn duplicateTurn(AiChatDocument document, AiChatRequest input, List<Upload> uploads) {
        AiChatEntry answer = document.getMessages().stream()
            .filter(message -> input.requestId().equals(message.getRequestId()) && "assistant".equals(message.getRole()))
            .findFirst().orElse(null);
        if (answer == null) return null;
        AiChatEntry question = entry(document, answer.getTurnId());
        if (!Objects.equals(question.getText(), input.userPrompt()) || !Objects.equals(document.getThread().getAssistantId(), input.assistantId())) throw conflict("requestChanged");
        int shared = Math.min(input.toolResults().size(), answer.getToolResults().size());
        if (shared > 0 && !AiToolProtocol.sameJson(input.toolResults().subList(0, shared),
                answer.getToolResults().subList(0, shared))) throw conflict("requestChanged");
        if (input.retryMessageId() == null && (!Objects.equals(question.getInputValue(), input.inputValue())
            || question.isInputIsSelectedTextInEditor() != input.inputIsSelectedTextInEditor()
            || !Objects.equals(question.getWebpageEditor(), input.webpageEditor())
            || (input.toolResults().isEmpty() && !sameAttachments(question.getAttachments(), uploads)))) throw conflict("requestChanged");
        if (!input.toolResults().isEmpty() && !uploads.isEmpty()) throw conflict("requestChanged");
        return new Turn(document.getThread(), question, answer, true);
    }

    /** A duplicate can replay a safe pending call, but only a new matching result starts another model round. */
    private static boolean resumeToolRound(Turn turn, AiChatRequest input, AssistantDefinitionEntity assistant, String providerScope) {
        AiChatEntry answer = turn.message();
        Call pending = answer.getPendingToolCall();
        int added = input.toolResults().size() - answer.getToolResults().size();
        if (added <= 0 && (pending == null || answer.pendingWriteMayHaveRun())) return false;

        AiChatThread thread = turn.thread();
        if (!sameAssistant(thread, assistant) || !providerScope.equals(thread.getProviderScope())) throw conflict("assistantChanged");
        if (added < 0 || added > 1 || pending == null || !"ACTIVE".equals(thread.getStatus()) || thread.isStopRequested()
                || !answer.getId().equals(thread.getActiveMessageId())) throw conflict("stale");
        if (!input.toolResults().isEmpty() && (input.threadId() == null || !Objects.equals(input.revision(), thread.getRevision()))) {
            throw conflict("stale");
        }
        if (added == 0) return false;

        var result = input.toolResults().get(input.toolResults().size() - 1);
        // Older open tabs can omit the display marker. The saved call owns the plan in either case.
        if (result.progress() != null && !result.progress().equals(pending.progress())) throw conflict("requestChanged");
        if (!pending.name().equals(result.name()) || !AiToolProtocol.sameJson(pending.arguments(), result.arguments())) throw conflict("requestChanged");
        answer.acceptToolResult(input.toolResults());
        thread.setLeaseUntil(lease());
        return true;
    }

    /** A retry reuses the saved field snapshot and attachments; a new prompt captures them once. */
    private static AiChatEntry prepareQuestion(AiChatDocument document, AiChatRequest input, List<Upload> uploads) {
        if (input.retryMessageId() != null) {
            if (!uploads.isEmpty()) throw conflict("requestChanged");
            List<AiChatEntry> history = ordered(document);
            AiChatEntry last = history.isEmpty() ? null : history.get(history.size() - 1);
            if (last == null || !last.getId().equals(input.retryMessageId())
                || !("error".equals(last.getStatus()) || "stopped".equals(last.getStatus()))) throw conflict("stale");
            if (last.isToolWriteIssued()) throw conflict("requestChanged");
            AiChatEntry question = entry(document, last.getTurnId());
            if (!Objects.equals(question.getText(), input.userPrompt())) throw conflict("requestChanged");
            return question;
        }
        AiChatEntry question = document.append(input.requestId(), "user", null);
        question.setTurnId(question.getId());
        question.setText(input.userPrompt());
        question.setInputValue(input.inputValue());
        question.setInputIsSelectedTextInEditor(input.inputIsSelectedTextInEditor());
        question.setWebpageEditor(input.webpageEditor());
        question.setStatus("complete");
        question.setAttachments(uploads.stream().map(Upload::attachment).toList());
        return question;
    }

    /** Writes uploads and the transcript under the owner lock, removing new uploads if the save fails. */
    private static void writeTurn(Path directory, Path path, AiChatDocument document, List<Upload> uploads) throws IOException {
        List<Path> written = new ArrayList<>();
        try {
            AiChatFiles.directory(path.getParent());
            for (Upload upload : uploads) {
                Path attachmentPath = AiChatAttachments.path(directory, document.getThread().getId(), upload.attachment().id());
                try (var output = Files.newOutputStream(attachmentPath, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE,
                    LinkOption.NOFOLLOW_LINKS)) {
                    written.add(attachmentPath);
                    if (Files.getFileStore(attachmentPath).supportsFileAttributeView("posix")) {
                        Files.setPosixFilePermissions(attachmentPath, PosixFilePermissions.fromString("rw-------"));
                    }
                    output.write(upload.bytes());
                }
            }
            AiChatFiles.write(path, document);
        } catch (IOException exception) {
            for (Path attachmentPath : written) {
                try {
                    Files.deleteIfExists(attachmentPath);
                } catch (IOException cleanupFailure) {
                    exception.addSuppressed(cleanupFailure);
                }
            }
            throw exception;
        }
    }

    public record AttachmentContent(AiChatAttachment attachment, byte[] bytes) { }

    /** Caches bounded extracted text on its original user message within the authenticated conversation. */
    void cacheAttachmentContext(Scope scope, String threadId, String questionId, String context) {
        if (context == null || context.length() > AiChatAttachments.MAX_TEXT) throw new IllegalArgumentException("Invalid attachment context");
        update(threadId, scope, true, document -> {
            var question = entry(document, questionId);
            if (!"user".equals(question.getRole()) || question.getAttachments().isEmpty()) throw conflict("invalidAttachment");
            question.setPreparedAttachmentContext(context);
            return null;
        });
    }

    /** Resolves attachment membership only after verifying conversation ownership and domain. */
    public AttachmentContent attachment(String id, String attachmentId, Scope scope) {
        requireUuid(id);
        return locked(scope, directory -> {
            AiChatDocument document = read(threadPath(directory, id), scope, true);
            AiChatAttachment attachment = document.getMessages().stream().flatMap(message -> message.getAttachments().stream())
                .filter(item -> attachmentId.equals(item.id())).findFirst().orElseThrow(AiChatStore::missing);
            return new AttachmentContent(attachment, readAttachment(directory, id, attachment, AiChatAttachments.MAX_BYTES));
        });
    }

    /** Loads one question's files in order, validating the entire batch before any provider call. */
    List<Upload> attachments(String threadId, String questionId, Scope scope) {
        requireUuid(threadId);
        return locked(scope, directory -> {
            AiChatEntry question = entry(read(threadPath(directory, threadId), scope, true), questionId);
            if (!"user".equals(question.getRole())) throw missing();
            if (question.getAttachments().size() > AiChatAttachments.MAX_FILES) throw new IOException("Too many attachments");
            List<Upload> uploads = new ArrayList<>();
            int remaining = AiChatAttachments.MAX_BYTES;
            for (AiChatAttachment attachment : question.getAttachments()) {
                byte[] bytes = readAttachment(directory, threadId, attachment, remaining);
                uploads.add(new Upload(attachment, bytes));
                remaining -= bytes.length;
            }
            return List.copyOf(uploads);
        });
    }

    private static byte[] readAttachment(Path directory, String threadId, AiChatAttachment attachment, int remaining) throws IOException {
        if (attachment.size() < 0 || attachment.size() > remaining) throw new IOException("Invalid attachment size");
        Path path = AiChatAttachments.path(directory, threadId, attachment.id());
        try (var input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes((int) attachment.size() + 1);
            if (bytes.length != attachment.size()) throw new IOException("Invalid attachment size");
            return bytes;
        }
    }

    private static boolean sameAttachments(List<AiChatAttachment> saved, List<Upload> uploads) {
        if (saved.size() != uploads.size()) return false;
        for (int i = 0; i < saved.size(); i++) {
            AiChatAttachment item = saved.get(i);
            AiChatAttachment upload = uploads.get(i).attachment();
            if (!Objects.equals(item.name(), upload.name()) || !Objects.equals(item.mediaType(), upload.mediaType())
                || !Objects.equals(item.sha256(), upload.sha256())) return false;
        }
        return true;
    }

    public boolean heartbeat(Scope scope, String threadId, String messageId) {
        return update(threadId, scope, false, document -> {
            if (document == null || !messageId.equals(document.getThread().getActiveMessageId())) return false;
            AiChatThread thread = document.getThread();
            thread.setLeaseUntil(lease());
            return !thread.isStopRequested() && "ACTIVE".equals(thread.getStatus());
        });
    }

    public void submitted(Scope scope, String threadId, String messageId) {
        update(threadId, scope, true, document -> {
            AiChatThread thread = document.getThread();
            if (!messageId.equals(thread.getActiveMessageId()) || thread.isStopRequested()) throw conflict("stopped");
            entry(document, messageId).setStorageUnknown(true);
            return null;
        });
    }

    /** Persists provider facts for cleanup without advancing successful continuation. */
    public void lifecycle(Scope scope, String threadId, String messageId, AiRequestLifecycle lifecycle) {
        String responseId = lifecycle.responseId();
        if (lifecycle.state() == State.UNKNOWN || (lifecycle.state() == State.RESPONSE_OBSERVED && responseId == null)) return;
        if (responseId != null && responseId.length() > 2000) throw conflict("invalidResponse");
        update(threadId, scope, true, document -> {
            entry(document, messageId).recordProviderResponse(responseId);
            return null;
        });
    }

    public boolean progress(Scope scope, String threadId, String messageId, String text) {
        return update(threadId, scope, true, document -> {
            AiChatThread thread = document.getThread();
            if (!messageId.equals(thread.getActiveMessageId())) return false;
            AiChatEntry message = entry(document, messageId);
            message.setText(text);
            message.setUpdated(new Date());
            return !thread.isStopRequested();
        });
    }

    /** Releases the provider worker while the browser invokes this call through its authenticated session. */
    public boolean awaitToolResult(Scope scope, String threadId, String messageId, Call call, int tokens) {
        return awaitToolResult(scope, threadId, messageId, call, null, tokens, null);
    }

    /** Saves the accepted native call ID and its provider response ID in the same transcript update. */
    public boolean awaitToolResult(Scope scope, String threadId, String messageId, Call call, String callId, int tokens, TokenBreakdown breakdown) {
        return update(threadId, scope, true, document -> {
            AiChatThread thread = document.getThread();
            if (!messageId.equals(thread.getActiveMessageId()) || thread.isStopRequested()) return false;
            entry(document, messageId).awaitToolResult(call, callId, tokens, breakdown);
            thread.setLeaseUntil(lease());
            return true;
        });
    }

    /** Claims this exact write once under the same lock as Stop. */
    public boolean claimPendingWrite(Scope scope, String threadId, String messageId, long assistantId, Call call) {
        return update(threadId, scope, true, document -> {
            AiChatThread thread = document.getThread();
            recover(document);
            if (thread.isStopRequested() || !"ACTIVE".equals(thread.getStatus()) || !messageId.equals(thread.getActiveMessageId())
                    || !Objects.equals(assistantId, thread.getAssistantId())) return false;
            return entry(document, messageId).claimPendingWrite(call);
        });
    }

    public void finish(Scope scope, String threadId, String messageId, String text, String status, int tokens,
        String category, Integer providerStatus) {
        finish(scope, threadId, messageId, text, status, tokens, category, providerStatus, null);
    }

    /** Persists turn completion together with the provider's optional retry recommendation. */
    public void finish(Scope scope, String threadId, String messageId, String text, String status, int tokens,
        String category, Integer providerStatus, Boolean retryable) {
        finish(scope, threadId, messageId, text, status, tokens, category, providerStatus, retryable, false, false, null);
    }

    public void finish(Scope scope, String threadId, String messageId, String text, String status, int tokens,
        String category, Integer providerStatus, Boolean retryable, boolean noToolAction, boolean folderRequested, TokenBreakdown breakdown) {
        finish(scope, threadId, messageId, new Completion(text, status, tokens, category, providerStatus, retryable,
            noToolAction, folderRequested, breakdown));
    }

    /** Outcome of one provider attempt before applying a concurrent stop request. */
    record Completion(String text, String status, int tokens, String category, Integer providerStatus, Boolean retryable,
            boolean noToolAction, boolean folderRequested, TokenBreakdown breakdown) {
        void applyTo(AiChatEntry message, boolean stopped) {
            boolean complete = !stopped && "complete".equals(status);
            message.setText(text);
            message.setStatus(stopped ? "stopped" : status);
            // A queued cancellation can finish a pending round with its previously recorded total.
            if (breakdown != null || tokens != message.getTotalTokens()) message.setTokenBreakdown(breakdown);
            message.setTotalTokens(tokens);
            message.setErrorCategory(stopped ? "CANCELLED" : category);
            message.setProviderStatus(providerStatus);
            message.setRetryable(message.isToolWriteIssued() && !complete ? Boolean.FALSE : retryable);
            message.setNoToolAction(complete && noToolAction);
            message.setFolderRequested(complete && folderRequested);
            message.setPendingToolCall(null);
            message.setUpdated(new Date());
        }
    }

    void finish(Scope scope, String threadId, String messageId, Completion completion) {
        updateIfChanged(threadId, scope, document -> {
            AiChatThread thread = document.getThread();
            AiChatEntry message = entry(document, messageId);
            if (!messageId.equals(thread.getActiveMessageId())) return false;
            completion.applyTo(message, thread.isStopRequested());
            // Failed/stopped attempts remain in history and cleanup tracking, but never become continuation points.
            if ("complete".equals(message.getStatus())) thread.setLastResponseId(message.getProviderResponseId());
            if ("INVALID_CONTINUATION".equals(message.getErrorCategory())) thread.setStatus("EXPIRED");
            thread.setActiveMessageId(null);
            thread.setLeaseUntil(null);
            thread.setUpdated(new Date());
            return true;
        });
    }

    public void stop(String id, Scope scope, boolean delete) {
        update(id, scope, true, document -> {
            recover(document);
            AiChatThread thread = document.getThread();
            thread.setStopRequested(true);
            if (thread.getActiveMessageId() != null) {
                // No provider worker is running while the browser handles a tool call.
                AiChatEntry active = entry(document, thread.getActiveMessageId());
                if (active.getPendingToolCall() != null) stopActiveTurn(thread, active);
            }
            if (delete) {
                thread.setStatus("DELETE_PENDING");
                thread.setUpdated(new Date());
            }
            return null;
        });
    }

    /** Finds retention candidates across all editor contexts without paginating a changing history. */
    public List<String> olderThan(Scope scope, Date cutoff) {
        return locked(scope, directory -> {
            List<String> ids = new ArrayList<>();
            forEachConversation(directory, scope, document -> {
                AiChatThread thread = document.getThread();
                if (retentionCandidate(thread, cutoff)) ids.add(thread.getId());
            });
            return ids;
        });
    }

    /** Rechecks activity under the owner lock before reserving an inactive conversation for deletion. */
    public boolean stopOlderThan(String id, Scope scope, Date cutoff) {
        return updateIfChanged(id, scope, document -> {
            if (!retentionCandidate(document.getThread(), cutoff)) return false;
            recover(document);
            AiChatThread thread = document.getThread();
            if (thread.getActiveMessageId() != null) return false;
            thread.setStopRequested(true);
            if (!"DELETE_PENDING".equals(thread.getStatus())) {
                thread.setStatus("DELETE_PENDING");
                thread.setUpdated(new Date());
            }
            return true;
        });
    }

    private static boolean retentionCandidate(AiChatThread thread, Date cutoff) {
        return "DELETE_PENDING".equals(thread.getStatus()) || thread.getUpdated().before(cutoff);
    }

    public String claimDeletion(String id, Scope scope) {
        DeletionClaim claim = claimDeletionWithTranscript(id, scope);
        return claim == null ? null : claim.id();
    }

    /** Returns the transcript read under the same owner lock that reserved it for remote deletion. */
    DeletionClaim claimDeletionWithTranscript(String id, Scope scope) {
        requireUuid(id);
        return locked(scope, directory -> {
            Path path = threadPath(directory, id);
            AiChatDocument document = read(path, scope, true);
            boolean recovered = recover(document);
            AiChatThread thread = document.getThread();
            boolean claimed = thread.getDeletionLeaseId() != null && thread.getLeaseUntil() != null && thread.getLeaseUntil().after(new Date());
            if (!"DELETE_PENDING".equals(thread.getStatus()) || thread.getActiveMessageId() != null || claimed) {
                if (recovered) AiChatFiles.write(path, document);
                return null;
            }
            String claim = UUID.randomUUID().toString();
            thread.setDeletionLeaseId(claim);
            thread.setLeaseUntil(lease());
            thread.setDeletionError(null);
            AiChatFiles.write(path, document);
            return new DeletionClaim(claim, new Transcript(thread, ordered(document)));
        });
    }

    public void deletedResponse(Scope scope, String id, String claim, String messageId) {
        deletedResponse(scope, id, claim, messageId, null);
    }

    public void deletedResponse(Scope scope, String id, String claim, String messageId, String responseId) {
        update(id, scope, true, document -> {
            deletionOwner(document, claim);
            AiChatEntry message = entry(document, messageId);
            if (responseId == null || responseId.equals(message.getProviderResponseId())) message.setProviderDeleted(true);
            else message.getEarlierProviderResponseIds().remove(responseId);
            document.getThread().setLeaseUntil(lease());
            return null;
        });
    }

    public void deletionFailed(Scope scope, String id, String claim, String error) {
        updateIfChanged(id, scope, document -> {
            AiChatThread thread = document.getThread();
            if (!Objects.equals(claim, thread.getDeletionLeaseId()) || thread.getActiveMessageId() != null) return false;
            thread.setDeletionError(error);
            thread.setDeletionLeaseId(null);
            thread.setLeaseUntil(null);
            return true;
        });
    }

    public void remove(Scope scope, String id, String claim) {
        requireUuid(id);
        locked(scope, directory -> {
            Path path = threadPath(directory, id);
            AiChatDocument document = read(path, scope, true);
            deletionOwner(document, claim);
            for (AiChatEntry message : document.getMessages()) {
                if (message.isStorageUnknown() || !message.getEarlierProviderResponseIds().isEmpty()
                        || (message.getProviderResponseId() != null && !message.isProviderDeleted())) {
                    throw conflict("cleanupUnknown");
                }
            }
            deleteFiles(path);
            return null;
        });
    }

    /** Removes the owner's local files after a failed deletion and returns its recorded reason for the audit. */
    public String removeLocalAfterFailure(Scope scope, String id) {
        return locked(scope, directory -> {
            Path path = threadPath(directory, id);
            AiChatThread thread = read(path, scope, true).getThread();
            if (!"DELETE_PENDING".equals(thread.getStatus()) || thread.getDeletionError() == null
                    || thread.getActiveMessageId() != null || thread.getDeletionLeaseId() != null) {
                throw conflict("localDeleteUnavailable");
            }
            deleteFiles(path);
            return thread.getDeletionError();
        });
    }

    private static void deleteFiles(Path transcript) throws IOException {
        Path directory = transcript.getParent();
        try (var files = Files.newDirectoryStream(directory)) {
            for (Path file : files) if (!file.equals(transcript)) Files.delete(file);
        }
        Files.delete(transcript);
        Files.delete(directory);
    }

    private <T> T update(String id, Scope scope, boolean required, Function<AiChatDocument, T> action) {
        requireUuid(id);
        return locked(scope, directory -> {
            Path path = threadPath(directory, id);
            AiChatDocument document = read(path, scope, required);
            T result = action.apply(document);
            if (document != null) AiChatFiles.write(path, document);
            return result;
        });
    }

    /** Late worker callbacks and retention checks can race with deletion or a newer turn. */
    private boolean updateIfChanged(String id, Scope scope, Predicate<AiChatDocument> change) {
        requireUuid(id);
        return locked(scope, directory -> {
            Path path = threadPath(directory, id);
            AiChatDocument document = read(path, scope, false);
            if (document == null || !change.test(document)) return false;
            AiChatFiles.write(path, document);
            return true;
        });
    }

    private <T> T locked(Scope scope, AiChatFiles.Operation<T> action) {
        try {
            return AiChatFiles.locked(scope.root(), scope.domainId(), scope.userId(), action);
        } catch (IOException exception) {
            Logger.error(AiChatStore.class, "Chat storage failed for user " + scope.userId()
                + " in domain " + scope.domainName(), exception);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "storageUnavailable", exception);
        }
    }

    /** Resolves the current transcript without creating missing thread folders. */
    private static Path threadPath(Path directory, String id) throws IOException {
        requireUuid(id);
        Path folder = directory.resolve(id);
        if (Files.exists(folder, LinkOption.NOFOLLOW_LINKS)) AiChatFiles.directory(folder);
        return folder.resolve("ai_chat.json");
    }

    private static AiChatDocument read(Path path, Scope scope, boolean required) throws IOException {
        AiChatDocument document = AiChatFiles.read(path);
        if (document == null) {
            if (required) throw missing();
            return null;
        }
        validateFile(path, document.getThread());
        if (!belongsTo(document.getThread(), scope)) throw missing();
        return document;
    }

    private static void validateFile(Path path, AiChatThread thread) throws IOException {
        boolean matchesPath = "ai_chat.json".equals(path.getFileName().toString())
            && path.getParent().getFileName().toString().equals(thread.getId());
        if (thread.getId() == null || !matchesPath
            || thread.getUserId() == null || thread.getDomainId() == null || thread.getDomainName() == null
            || thread.getCreated() == null || thread.getUpdated() == null) throw new IOException("Invalid chat metadata");
    }

    private static void deletionOwner(AiChatDocument document, String claim) {
        AiChatThread thread = document.getThread();
        if (!Objects.equals(claim, thread.getDeletionLeaseId()) || thread.getActiveMessageId() != null) throw conflict("busy");
    }

    private static AiChatEntry entry(AiChatDocument document, String id) {
        return document.getMessages().stream().filter(m -> m.getId().equals(id)).findFirst().orElseThrow(AiChatStore::missing);
    }

    private static List<AiChatEntry> ordered(AiChatDocument document) {
        return document.getMessages().stream().sorted(Comparator.comparingLong(AiChatEntry::getSortOrder)).toList();
    }

    private static boolean recover(AiChatDocument document) {
        AiChatThread thread = document.getThread();
        if (thread.getActiveMessageId() == null || (thread.getLeaseUntil() != null && thread.getLeaseUntil().after(new Date()))) return false;
        stopActiveTurn(thread, entry(document, thread.getActiveMessageId()));
        return true;
    }

    private static void stopActiveTurn(AiChatThread thread, AiChatEntry active) {
        active.stop();
        thread.setActiveMessageId(null);
        thread.setLeaseUntil(null);
        thread.setStopRequested(true);
    }

    public static boolean sameAssistant(AiChatThread thread, AssistantDefinitionEntity assistant) {
        return assistant != null && Objects.equals(thread.getAssistantId(), assistant.getId())
            && Objects.equals(thread.getProvider(), assistant.getProvider()) && Objects.equals(thread.getModel(), assistant.getModel())
            && Objects.equals(thread.getAssistantVersion(), assistantVersion(assistant));
    }

    private static Long assistantVersion(AssistantDefinitionEntity assistant) {
        return assistant.getLastUpdate() == null ? null : assistant.getLastUpdate().getTime();
    }

    private static boolean belongsTo(AiChatThread thread, Scope scope) {
        return Objects.equals(thread.getUserId(), scope.userId()) && Objects.equals(thread.getDomainId(), scope.domainId())
            && Objects.equals(thread.getDomainName(), scope.domainName());
    }

    private static Date lease() {
        return new Date(System.currentTimeMillis() + Math.max(120_000L,
            Constants.getInt("ai_providerResponseTimeoutSeconds") * 1000L + 60_000L));
    }

    public static void requireUuid(String id) {
        try {
            if (id == null || id.length() != 36 || !UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalidId");
        }
    }

    private static ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "notFound"); }
    private static ResponseStatusException conflict(String reason) { return new ResponseStatusException(HttpStatus.CONFLICT, reason); }
}
