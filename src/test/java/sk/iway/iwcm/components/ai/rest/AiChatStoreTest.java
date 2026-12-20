package sk.iway.iwcm.components.ai.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webjetcms.ai.AiRequestLifecycle;
import com.webjetcms.ai.AiRequestLifecycle.State;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import sk.iway.iwcm.components.ai.chat.AiChatAttachment;
import sk.iway.iwcm.components.ai.chat.AiChatFiles;
import sk.iway.iwcm.components.ai.dto.AiChatContext;
import sk.iway.iwcm.components.ai.dto.WebpageEditorContext;
import sk.iway.iwcm.components.ai.dto.AiChatRequest;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol.Call;
import sk.iway.iwcm.i18n.Prop;

/** Covers persistent conversation lifecycle, isolation and history lookup. */
class AiChatStoreTest {
    @TempDir Path root;
    private final AiChatStore store = new AiChatStore();
    private final AssistantDefinitionEntity assistant = new AssistantDefinitionEntity();
    private AiChatStore.Scope scope;

    @BeforeEach
    void setUp() throws Exception {
        root = root.toRealPath();
        scope = new AiChatStore.Scope(42, 7, "example.test", root);
        assistant.setId(12L);
        assistant.setName("Assistant");
        assistant.setProvider("openai");
        assistant.setLastUpdate(new Date(1000));
    }

    private AiChatRequest request(String id, Long revision, String prompt) {
        return new AiChatRequest(id, 12L, UUID.randomUUID().toString(), revision, prompt, null);
    }

    /** A saved question owns an ordered, bounded batch even if its transcript metadata is damaged. */
    @Test
    void loadsOnlyTheSelectedQuestionsAttachmentsWithinTheCombinedLimit() throws IOException {
        var first = new AiChatAttachments.Upload(new AiChatAttachment(null, "first.txt", "text/plain", 1, null), new byte[] {1});
        var second = new AiChatAttachments.Upload(new AiChatAttachment(null, "second.txt", "text/plain", 1, null), new byte[] {2});
        var turn = store.begin(request(null, null, "Read"), scope, assistant, "config", List.of(first, second));
        String id = turn.thread().getId(), question = turn.question().getId();
        var uploads = store.attachments(id, question, scope);
        assertEquals(2, uploads.size());
        assertArrayEquals(first.bytes(), uploads.get(0).bytes());
        assertArrayEquals(second.bytes(), uploads.get(1).bytes());
        assertThrows(ResponseStatusException.class, () -> store.attachments(id, turn.message().getId(), scope));
        var foreign = new AiChatStore.Scope(42, 7, "other.test", root);
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
            () -> store.attachments(id, question, foreign)).getStatusCode());

        Path file = root.resolve("7/42").resolve(id).resolve("ai_chat.json");
        var document = AiChatFiles.read(file);
        var oversized = new AiChatAttachment("2.txt", "second.txt", "text/plain", AiChatAttachments.MAX_BYTES, null);
        document.getMessages().get(0).setAttachments(List.of(uploads.get(0).attachment(), oversized));
        AiChatFiles.write(file, document);
        try (var bytes = new java.io.RandomAccessFile(file.resolveSibling("2.txt").toFile(), "rw")) {
            bytes.setLength(AiChatAttachments.MAX_BYTES);
        }
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ResponseStatusException.class,
            () -> store.attachments(id, question, scope)).getStatusCode());
    }

    /** A late completion cannot overwrite a stop or rewrite a transcript reserved for deletion. */
    @Test
    void deletionClaimIncludesStoppedTranscriptAndIgnoresLateCallbacks() throws IOException {
        var turn = store.begin(request(null, null, "Question"), scope, assistant, "config");
        String id = turn.thread().getId(), message = turn.message().getId();
        store.stop(id, scope, true);
        assertNull(store.claimDeletionWithTranscript(id, scope));
        var completion = new AiChatStore.Completion("Partial", "complete", 3, null, null, null, true, true, null);
        store.finish(scope, id, message, completion);
        var claim = store.claimDeletionWithTranscript(id, scope);
        assertEquals(claim.id(), claim.transcript().thread().getDeletionLeaseId());
        assertNull(claim.transcript().thread().getLastResponseId());
        var answer = claim.transcript().messages().get(1);
        assertEquals("Partial", answer.getText());
        assertEquals("CANCELLED", answer.getErrorCategory());
        assertFalse(answer.isNoToolAction());
        assertFalse(answer.isFolderRequested());

        Path file = root.resolve("7/42").resolve(id).resolve("ai_chat.json");
        FileTime original = FileTime.fromMillis(1000);
        Files.setLastModifiedTime(file, original);
        store.finish(scope, id, message, completion);
        store.deletionFailed(scope, id, "stale", "deleteFailed");
        assertNull(store.claimDeletionWithTranscript(id, scope));
        assertEquals(original, Files.getLastModifiedTime(file));
        store.remove(scope, id, claim.id());
    }

    /** History persists the resolved user-visible name and supports searching by the configured model. */
    @Test
    void persistsResolvedAssistantNameInHistory() {
        assistant.setDescription("Čet {model}");
        assistant.setModel("gpt-6.1-sol");
        Prop prop = mock(Prop.class);
        when(prop.getText("Čet {model}", false)).thenReturn("Čet {model}");
        when(prop.getText("Čet", false)).thenReturn("Čet");
        try (var translations = mockStatic(Prop.class)) {
            translations.when(Prop::getInstance).thenReturn(prop);
            var turn = store.begin(request(null, null, "Question"), scope, assistant, "config");
            assertEquals("Čet gpt-6.1-sol", new AiChatStore().get(turn.thread().getId(), scope).thread().getAssistantName());
            assertEquals(1, store.list(scope, 0, "gpt-6.1-sol").items().size());
        }
    }

    @Test
    void pendingWriteFromBeforeClaimTrackingCannotBeDispatchedAgain() throws IOException {
        var turn = store.begin(request(null, null, "Save"), scope, assistant, "config");
        String thread = turn.thread().getId();
        String message = turn.message().getId();
        var call = new Call("save", Map.of("id", 42), true);
        store.awaitToolResult(scope, thread, message, call, 0);

        Path file = root.resolve("7/42").resolve(thread).resolve("ai_chat.json");
        var document = AiChatFiles.read(file);
        var answer = document.getMessages().get(1);
        answer.setPendingWriteClaimed(null);
        answer.setToolWriteIssued(true);
        AiChatFiles.write(file, document);

        assertFalse(store.claimPendingWrite(scope, thread, message, assistant.getId(), call));
        store.stop(thread, scope, false);
        var stopped = store.get(thread, scope).messages().get(1);
        assertEquals("TOOL_OUTCOME_UNKNOWN", stopped.getErrorCategory());
        assertEquals(Boolean.FALSE, stopped.getRetryable());
    }

    /** Transcripts written before tool support can still be opened and continued with their provider response. */
    @Test
    void opensAndContinuesChatWithoutToolFields() throws IOException {
        String id = UUID.randomUUID().toString();
        Path directory = Files.createDirectories(root.resolve("7/42").resolve(id));
        Files.writeString(directory.resolve("ai_chat.json"), """
            {"schemaVersion":1,"thread":{"id":"%s","userId":42,"domainId":7,"domainName":"example.test",
             "assistantId":12,"provider":"openai","assistantVersion":1000,"providerScope":"config",
             "created":"2026-03-01T10:00:00Z","updated":"2026-03-01T10:00:01Z","status":"ACTIVE",
             "revision":1,"nextSequence":2,"lastResponseId":"original-response"},
             "messages":[{"id":"question","turnId":"question","role":"user","sortOrder":1,"text":"First"},
                         {"id":"answer","turnId":"question","role":"assistant","sortOrder":2,"text":"Answer",
                          "status":"complete","providerResponseId":"original-response"}]}
            """.formatted(id));
        var saved = store.get(id, scope).messages().get(1);
        assertEquals("Answer", saved.getText());
        assertNull(saved.getPlan());
        assertTrue(saved.getToolResults().isEmpty());
        var next = store.begin(request(id, 1L, "Next"), scope, assistant, "config");
        assertEquals("original-response", next.thread().getLastResponseId());
    }

    @Test
    void persistsAndContinuesConversationUntilProviderHistoryExpires() throws IOException {
        var input = request(null, null, "First");
        var first = store.begin(input, scope, assistant, "config");
        String id = first.thread().getId(), message = first.message().getId();
        assertTrue(store.begin(input, scope, assistant, "config").duplicate());
        store.submitted(scope, id, message);
        store.lifecycle(scope, id, message, new AiRequestLifecycle(State.RESPONSE_OBSERVED, "response-one"));
        store.finish(scope, id, message, "Answer", "complete", 2, null, null);
        store.finish(scope, id, message, "", "stopped", 0, "CANCELLED", null);
        assertEquals("Answer", new AiChatStore().get(id, scope).messages().get(1).getText());
        var messages = new ObjectMapper().readTree(root.resolve("7/42").resolve(id).resolve("ai_chat.json").toFile()).required("messages");
        for (String field : List.of("pendingToolCall", "pendingWriteClaimed", "toolResults", "toolWriteIssued",
                "noToolAction", "writeOutcomes", "earlierProviderResponseIds")) {
            assertNull(messages.findValue(field), field);
        }
        var next = store.begin(request(id, 1L, "Next"), scope, assistant, "config");
        assertEquals("response-one", next.thread().getLastResponseId());
        store.finish(scope, id, next.message().getId(), "", "error", 0, "INVALID_CONTINUATION", 404);
        assertEquals(4, store.get(id, scope).messages().size());
        assertEquals("expired", assertThrows(ResponseStatusException.class,
            () -> store.begin(request(id, 2L, "Again"), scope, assistant, "config")).getReason());
    }

    @Test
    void enforcesOwnershipAndContinuationCompatibility() {
        var turn = store.begin(request(null, null, "Question"), scope, assistant, "config");
        String id = turn.thread().getId();
        for (var other : new AiChatStore.Scope[] {
            new AiChatStore.Scope(43, 7, "example.test", root),
            new AiChatStore.Scope(42, 8, "example.test", root),
            new AiChatStore.Scope(42, 7, "other.test", root)
        }) {
            assertTrue(store.list(other, 0, "Question").items().isEmpty());
            assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class, () -> store.get(id, other)).getStatusCode());
        }
        store.finish(scope, id, turn.message().getId(), "Answer", "complete", 1, null, null);
        var next = request(id, 1L, "Next");
        assertEquals("providerChanged", assertThrows(ResponseStatusException.class,
            () -> store.begin(next, scope, assistant, "changed-config")).getReason());
        assistant.setLastUpdate(new Date(2000));
        assertEquals("assistantChanged", assertThrows(ResponseStatusException.class,
            () -> store.begin(next, scope, assistant, "config")).getReason());
    }

    /** The same user and request ID can have independent conversations in different domains. */
    @Test
    void storesConversationsInSeparateDomainDirectories() {
        var other = new AiChatStore.Scope(scope.userId(), 8, "other.test", root);
        var input = request(null, null, "Question");
        var first = store.begin(input, scope, assistant, "config");
        var second = store.begin(input, other, assistant, "config");
        String id = first.thread().getId();
        store.finish(scope, id, first.message().getId(), "First domain", "complete", 1, null, null);
        store.finish(other, id, second.message().getId(), "Second domain", "complete", 1, null, null);

        var reloaded = new AiChatStore();
        assertTrue(Files.exists(root.resolve("7/42").resolve(id).resolve("ai_chat.json")));
        assertTrue(Files.exists(root.resolve("8/42").resolve(id).resolve("ai_chat.json")));
        assertEquals("First domain", reloaded.get(id, scope).messages().get(1).getText());
        assertEquals("Second domain", reloaded.get(id, other).messages().get(1).getText());
        assertEquals(1, reloaded.list(scope, 0).items().size());
        assertEquals(1, reloaded.list(other, 0).items().size());
        store.stop(id, scope, true);
        store.remove(scope, id, store.claimDeletion(id, scope));
        assertTrue(reloaded.list(scope, 0).items().isEmpty());
        assertEquals("Second domain", reloaded.get(id, other).messages().get(1).getText());
    }

    @Test
    void searchesFullTextIgnoringCaseAndAccentsBeforePagination() {
        var matchingIds = new HashSet<String>();
        for (int i = 0; i < 63; i++) {
            var turn = store.begin(request(null, null, "Title " + "x".repeat(80)), scope, assistant, "config");
            String id = turn.thread().getId();
            store.finish(scope, id, turn.message().getId(), i < 32 ? "Odpoveď" : "Unrelated", "complete", 1, null, null);
            if (i < 32) matchingIds.add(id);
        }
        var first = store.list(scope, 0, " ODPOVED ");
        var second = store.list(scope, 1, "odpoved");
        assertEquals(30, first.items().size());
        assertTrue(first.hasMore());
        assertEquals(2, second.items().size());
        assertFalse(second.hasMore());
        var returnedIds = new HashSet<String>();
        first.items().forEach(thread -> returnedIds.add(thread.getId()));
        second.items().forEach(thread -> returnedIds.add(thread.getId()));
        assertEquals(matchingIds, returnedIds);
        assertTrue(store.list(scope, 0, "missing phrase").items().isEmpty());
    }

    /** Field filtering precedes pagination and excludes other records, fields, resources and standalone chats. */
    @Test
    void isolatesFieldHistoryAndPreservesContextAfterReload() {
        var context = new AiChatContext("/admin/rest/web-pages", "42", "data");
        var ids = new HashSet<String>();
        for (int i = 0; i < 32; i++) {
            var input = new AiChatRequest(null, 12L, UUID.randomUUID().toString(), null, "Field question", null, context, "Original HTML");
            var turn = store.begin(input, scope, assistant, "config");
            ids.add(turn.thread().getId());
        }
        for (var other : new AiChatContext[] { null,
            new AiChatContext(context.entityType(), "43", context.fieldName()),
            new AiChatContext(context.entityType(), context.entityId(), "title"),
            new AiChatContext("/admin/rest/groups", context.entityId(), context.fieldName()) }) {
            store.begin(new AiChatRequest(null, 12L, UUID.randomUUID().toString(), null, "Field question", null, other, null), scope, assistant, "config");
        }
        var reloaded = new AiChatStore();
        var first = reloaded.list(scope, 0, "FIELD", context);
        var second = reloaded.list(scope, 1, "FIELD", context);
        assertEquals(30, first.items().size());
        assertTrue(first.hasMore());
        assertEquals(2, second.items().size());
        assertFalse(second.hasMore());
        var actual = new HashSet<String>();
        first.items().forEach(thread -> actual.add(thread.getId()));
        second.items().forEach(thread -> actual.add(thread.getId()));
        assertEquals(ids, actual);
        assertEquals(1, reloaded.list(scope, 0).items().size());
        var saved = reloaded.get(first.items().get(0).getId(), scope);
        assertEquals(context, saved.thread().getContext());
        assertEquals("Original HTML", saved.messages().get(0).getInputValue());
    }

    /** Neither continuation nor duplicate request IDs may move a conversation into another field. */
    @Test
    void rejectsChangingThreadContextAndReusesOriginalInputForRetry() {
        var context = new AiChatContext("/admin/rest/web-pages", "42", "data");
        var webpage = new WebpageEditorContext(42, 3, 5, true, true);
        var input = new AiChatRequest(null, 12L, UUID.randomUUID().toString(), null, "Question", null, context, "Original HTML", true, List.of(), webpage);
        var turn = store.begin(input, scope, assistant, "config");
        String id = turn.thread().getId();
        store.finish(scope, id, turn.message().getId(), "", "error", 0, "UNKNOWN", null);
        for (String requestId : new String[] {input.requestId(), UUID.randomUUID().toString()}) {
            assertEquals("requestChanged", assertThrows(ResponseStatusException.class, () -> store.begin(
                new AiChatRequest(id, 12L, requestId, 1L, "Question", null, null, "Original HTML"), scope, assistant, "config")).getReason());
        }
        assertEquals("requestChanged", assertThrows(ResponseStatusException.class, () -> store.begin(
            new AiChatRequest(id, 12L, input.requestId(), 1L, "Question", null, context, "Changed HTML"), scope, assistant, "config")).getReason());
        assertEquals("requestChanged", assertThrows(ResponseStatusException.class, () -> store.begin(
            new AiChatRequest(id, 12L, input.requestId(), 1L, "Question", null, context, "Original HTML", false), scope, assistant, "config")).getReason());
        assertEquals("requestChanged", assertThrows(ResponseStatusException.class, () -> store.begin(
            new AiChatRequest(id, 12L, input.requestId(), 1L, "Question", null, context, "Original HTML", true), scope, assistant, "config")).getReason());
        var retry = store.begin(new AiChatRequest(id, 12L, UUID.randomUUID().toString(), 1L, "Question", turn.message().getId(),
            context, "Changed HTML"), scope, assistant, "config");
        assertEquals("Original HTML", retry.question().getInputValue());
        assertEquals(webpage, retry.question().getWebpageEditor());
        assertTrue(retry.question().isInputIsSelectedTextInEditor());
        assertThrows(ResponseStatusException.class, () -> AiChatContext.from(context.entityType(), null, context.fieldName()));
    }

    @Test
    void rejectsSymbolicThreadDirectories() throws Exception {
        String id = UUID.randomUUID().toString();
        Path outside = Files.createDirectory(root.resolve("outside"));
        Path file = outside.resolve("ai_chat.json");
        Files.writeString(file, "unchanged");
        Files.createSymbolicLink(Files.createDirectories(root.resolve("7/42")).resolve(id), outside);
        ResponseStatusException failure = assertThrows(ResponseStatusException.class, () -> store.get(id, scope));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, failure.getStatusCode());
        assertInstanceOf(java.io.IOException.class, failure.getCause());
        assertThrows(ResponseStatusException.class,
            () -> store.begin(new AiChatRequest(null, 12L, id, null, "Question", null), scope, assistant, "config"));
        assertEquals("unchanged", Files.readString(file));
    }

    @Test
    void deletesLocalHistoryOnlyAfterRemoteConfirmation() {
        var turn = store.begin(request(null, null, "Question"), scope, assistant, "config");
        String id = turn.thread().getId(), message = turn.message().getId();
        store.submitted(scope, id, message);
        store.stop(id, scope, true);
        assertNull(store.claimDeletion(id, scope));
        store.finish(scope, id, message, "Partial", "stopped", 0, "CANCELLED", null);
        String claim = store.claimDeletion(id, scope);
        assertThrows(ResponseStatusException.class, () -> store.remove(scope, id, claim));
        store.lifecycle(scope, id, message, new AiRequestLifecycle(State.RESPONSE_OBSERVED, "known-response"));
        assertThrows(ResponseStatusException.class, () -> store.remove(scope, id, claim));
        store.deletedResponse(scope, id, claim, message);
        store.remove(scope, id, claim);
        assertEquals(HttpStatus.NOT_FOUND,
            assertThrows(ResponseStatusException.class, () -> store.get(id, scope)).getStatusCode());
    }

    /** Checking for pending deletion writes the transcript only when a lease or message actually changes. */
    @Test
    void deletionCheckSkipsActiveTurnWritesAndPersistsLeaseRecovery() throws IOException {
        var turn = store.begin(request(null, null, "Question"), scope, assistant, "config");
        String id = turn.thread().getId();
        Path path = root.resolve("7/42").resolve(id).resolve("ai_chat.json");
        FileTime original = FileTime.fromMillis(1000);
        Files.setLastModifiedTime(path, original);
        assertNull(store.claimDeletion(id, scope));
        assertEquals(original, Files.getLastModifiedTime(path));

        var document = AiChatFiles.read(path);
        document.getThread().setLeaseUntil(new Date(0));
        AiChatFiles.write(path, document);
        assertNull(store.claimDeletion(id, scope));
        var recovered = AiChatFiles.read(path);
        assertNull(recovered.getThread().getActiveMessageId());
        assertEquals("stopped", recovered.getMessages().get(1).getStatus());
    }
}
