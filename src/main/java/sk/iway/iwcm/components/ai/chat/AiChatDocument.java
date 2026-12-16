package sk.iway.iwcm.components.ai.chat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import lombok.Getter;
import lombok.Setter;

/** One versioned JSON document containing a conversation and its cleanup state. */
@Getter
@Setter
public class AiChatDocument {
    private int schemaVersion = 1;
    private AiChatThread thread;
    private List<AiChatEntry> messages = new ArrayList<>();

    /** Appends a message in transcript order while the caller holds the owner lock. */
    public AiChatEntry append(String requestId, String role, String turnId) {
        AiChatEntry message = new AiChatEntry();
        message.setId(UUID.randomUUID().toString());
        message.setRequestId(requestId);
        message.setTurnId(turnId);
        message.setRole(role);
        message.setSortOrder(thread.getNextSequence());
        thread.setNextSequence(thread.getNextSequence() + 1);
        message.setText("");
        message.setCreated(new Date());
        message.setUpdated(message.getCreated());
        messages.add(message);
        return message;
    }

    /** A follow-up without uploads can reuse the latest attachment context from a completed turn. */
    public AiChatEntry attachmentSource(AiChatEntry question) {
        if (!question.getAttachments().isEmpty()) return question;
        var completedTurns = messages.stream()
            .filter(message -> "assistant".equals(message.getRole()) && "complete".equals(message.getStatus()))
            .map(AiChatEntry::getTurnId).collect(Collectors.toSet());
        return messages.stream()
            .filter(message -> "user".equals(message.getRole()) && message.getPreparedAttachmentContext() != null
                && message.getSortOrder() < question.getSortOrder() && completedTurns.contains(message.getId()))
            .max(Comparator.comparingLong(AiChatEntry::getSortOrder)).orElse(question);
    }
}
