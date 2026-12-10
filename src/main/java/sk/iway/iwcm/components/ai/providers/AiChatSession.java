package sk.iway.iwcm.components.ai.providers;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import com.webjetcms.ai.AiOperation;
import com.webjetcms.ai.AiToolStep;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.ai.dto.AssistantResponseDTO;
import sk.iway.iwcm.components.ai.dto.InputDataDTO;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol;
import sk.iway.iwcm.users.UsersDB;

/** Keeps completed provider continuations private to the authenticated CMS session. */
final class AiChatSession {

    private static final String SESSION_ATTRIBUTE = AiChatSession.class.getName();
    private static final String TURN_ATTRIBUTE = SESSION_ATTRIBUTE + ".turn";
    private static final int MAX_CONTINUATIONS = 64;
    private static final String UNAVAILABLE_MESSAGE =
        "This chat conversation is unavailable or its assistant configuration has changed. Start a new chat.";

    private AiChatSession() { }

    /** Validates the continuation type and restores the provider ID for this turn. */
    static Continuation resolveTurn(
        AiOperation operation, AssistantDefinitionEntity assistant, InputDataDTO inputData, HttpServletRequest request
    ) {
        inputData.setPreviousResponseId(null);
        var protocol = inputData.getExecution().getToolProtocol();
        if (inputData.getAttachmentContextId() != null) {
            if (operation != AiOperation.TEXT || protocol == null || protocol.results().isEmpty()
                    || Tools.isNotEmpty(inputData.getConversationId()) || !inputData.getChatAttachments().isEmpty()) {
                throw new IllegalStateException("Invalid attachment continuation.");
            }
            var continuation = resolve(inputData.getAttachmentContextId(), assistant, request);
            if (continuation.attachmentContext() == null) throw new IllegalStateException("Attachment context is unavailable.");
            return continuation;
        }
        if (operation != AiOperation.CHAT) {
            if (Tools.isNotEmpty(inputData.getConversationId())) {
                throw new IllegalStateException("This assistant no longer supports this conversation. Start a new chat.");
            }
            if (protocol != null && !inputData.getChatAttachments().isEmpty()) {
                return resolve(null, assistant, request);
            }
            return new Continuation(null, Map.of());
        }
        if (InputDataDTO.InputValueType.IMAGE.equals(inputData.getInputValueType())) {
            throw new IllegalStateException("Chat accepts text input only.");
        }
        Continuation continuation = resolve(inputData.getConversationId(), assistant, request);
        if (continuation.attachmentContext() != null) throw new IllegalStateException("Invalid chat continuation.");
        inputData.setPreviousResponseId(continuation.responseId());
        return continuation;
    }

    /** Saves only the continuation state needed by the next browser request. */
    static void rememberTurn(AiOperation operation, AssistantDefinitionEntity assistant, InputDataDTO inputData,
            HttpServletRequest request, AssistantResponseDTO responseDto, AiToolStep step, Map<String, String> includes) {
        if (responseDto.getError() != null || responseDto.getErrorCategory() != null || Thread.currentThread().isInterrupted()) return;
        if (operation == AiOperation.CHAT) {
            var call = responseDto.getToolCall();
            var pending = call != null && step.toolCall() != null
                ? new Pending(step.toolCall().callId(), call.name(), call.arguments()) : null;
            responseDto.setConversationId(remember(assistant, request,
                new Continuation(step.response().responseId(), includes, null, pending)));
        } else if (operation == AiOperation.TEXT && responseDto.getToolCall() != null && inputData.getChatAttachmentContext() != null) {
            String id = inputData.getAttachmentContextId();
            if (id == null) id = rememberAttachments(assistant, request, inputData.getChatAttachmentContext());
            responseDto.setAttachmentContextId(id);
        }
    }

    /**
     * Resolves an opaque browser token without exposing provider response IDs to the browser.
     *
     * @param conversationId token returned for a completed turn, or empty for a new chat
     * @param assistant current assistant configuration
     * @param request authenticated request carrying the conversation's session
     * @return immutable provider continuation and protected INCLUDE mappings
     * @throws IllegalStateException if authentication or the conversation scope no longer matches
     */
    static Continuation resolve(String conversationId, AssistantDefinitionEntity assistant, HttpServletRequest request) {
        if (request == null) throw new IllegalStateException("Sign in before starting or continuing a chat.");
        request.removeAttribute(TURN_ATTRIBUTE);
        HttpSession session = request.getSession(false);
        Scope scope = scope(assistant, session);
        Continuation continuation = new Continuation(null, Map.of());
        synchronized (session) {
            if (conversationId != null && conversationId.isEmpty() == false) {
                StoredContinuation stored = history(session).continuations().get(conversationId);
                if (stored == null || scope.equals(stored.scope()) == false) {
                    throw new IllegalStateException(UNAVAILABLE_MESSAGE);
                }
                continuation = stored.continuation();
            }
            request.setAttribute(TURN_ATTRIBUTE, new TurnContext(session, scope));
        }
        return continuation;
    }

    static String rememberAttachments(AssistantDefinitionEntity assistant, HttpServletRequest request, String attachmentContext) {
        return remember(assistant, request, new Continuation(null, Map.of(), attachmentContext, null));
    }

    /** Stores the completed turn under a new session token, preserving older branches. */
    static String remember(AssistantDefinitionEntity assistant, HttpServletRequest request, Continuation continuation) {
        if (continuation.attachmentContext() == null && (continuation.responseId() == null || continuation.responseId().isBlank())) {
            throw new IllegalStateException("The chat provider did not return a completed response ID.");
        }
        Object captured = request == null ? null : request.getAttribute(TURN_ATTRIBUTE);
        if (captured instanceof TurnContext == false) {
            throw new IllegalStateException("Resolve the chat conversation before storing its response.");
        }
        TurnContext context = (TurnContext) captured;
        String conversationId = UUID.randomUUID().toString();
        HttpSession session = request.getSession(false);
        if (session != context.session()) throw new IllegalStateException(UNAVAILABLE_MESSAGE);
        synchronized (session) {
            if (context.scope().equals(scope(assistant, session)) == false) {
                throw new IllegalStateException(UNAVAILABLE_MESSAGE);
            }
            Map<String, StoredContinuation> continuations = new LinkedHashMap<>(history(session).continuations());
            continuations.put(conversationId, new StoredContinuation(context.scope(), continuation));
            while (continuations.size() > MAX_CONTINUATIONS) {
                continuations.remove(continuations.keySet().iterator().next());
            }
            session.setAttribute(SESSION_ATTRIBUTE, new History(Collections.unmodifiableMap(continuations)));
        }
        return conversationId;
    }

    private static History history(HttpSession session) {
        Object value = session.getAttribute(SESSION_ATTRIBUTE);
        return value instanceof History history ? history : new History(Map.of());
    }

    private static Scope scope(AssistantDefinitionEntity assistant, HttpSession session) {
        Identity user = UsersDB.getCurrentUser(session);
        if (user == null || user.getUserId() < 1) {
            throw new IllegalStateException("Sign in before starting or continuing a chat.");
        }
        if (assistant == null || assistant.getId() == null || assistant.getId() < 1) {
            throw new IllegalStateException("Select an assistant before starting or continuing a chat.");
        }
        return new Scope(user.getUserId(), CloudToolsForCore.getDomainId(), CloudToolsForCore.getDomainName(),
            assistant.getId(), assistant.getProvider(), assistant.getModel(),
            assistant.getLastUpdate() == null ? null : assistant.getLastUpdate().getTime());
    }

    /** A completed provider response and a defensive copy of its protected INCLUDE mappings. */
    record Continuation(String responseId, Map<String, String> includes, String attachmentContext, Pending pending) implements Serializable {
        Continuation(String responseId, Map<String, String> includes) {
            this(responseId, includes, null, null);
        }

        Continuation {
            includes = includes == null ? Map.of() : Map.copyOf(includes);
        }
    }

    /** Binds the provider call ID to the endpoint and arguments actually returned to this session. */
    record Pending(String id, String name, Map<String, Object> arguments) implements Serializable {
        String match(AiToolProtocol protocol) {
            if (protocol == null || protocol.results().isEmpty()) throw new IllegalStateException("Missing tool result.");
            var last = protocol.results().get(protocol.results().size() - 1);
            if (!name.equals(last.name()) || !AiToolProtocol.sameJson(arguments, last.arguments())) {
                throw new IllegalStateException("Tool result does not match the pending call.");
            }
            return id;
        }
    }

    private record Scope(int userId, int domainId, String domainName, Long assistantId, String provider,
        String model, Long lastUpdate) implements Serializable { }

    private record TurnContext(HttpSession session, Scope scope) { }

    private record StoredContinuation(Scope scope, Continuation continuation) implements Serializable { }

    private record History(Map<String, StoredContinuation> continuations) implements Serializable { }
}
