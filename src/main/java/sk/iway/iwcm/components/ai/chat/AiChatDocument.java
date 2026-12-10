package sk.iway.iwcm.components.ai.chat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.UUID;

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

    /** A follow-up without uploads can reuse the most recent earlier attachment context. */
    public AiChatEntry attachmentSource(AiChatEntry question) {
        if (!question.getAttachments().isEmpty()) return question;
        return messages.stream()
            .filter(message -> "user".equals(message.getRole()) && message.getPreparedAttachmentContext() != null
                && message.getSortOrder() < question.getSortOrder())
            .max(Comparator.comparingLong(AiChatEntry::getSortOrder)).orElse(question);
    }
}
