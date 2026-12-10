package sk.iway.iwcm.components.ai.providers;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import com.webjetcms.ai.AiProviderException;
import com.webjetcms.ai.AiToolStep;
import com.webjetcms.ai.TokenUsage;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.DB;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.ai.dto.AssistantResponseDTO;
import sk.iway.iwcm.components.ai.jpa.AssistantDefinitionEntity;
import sk.iway.iwcm.components.ai.security.PromptInjectionDefense.BlockedException;
import sk.iway.iwcm.components.ai.stat.jpa.AiStatRepository;
import sk.iway.iwcm.components.ai.stat.rest.AiStatService;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.utils.Pair;

/** Audit logging and usage accounting for assistant calls and saved chat turns. */
public final class AiAuditLog {
    private final WebjetAiConfigurationService configurationService;

    AiAuditLog(WebjetAiConfigurationService configurationService) {
        this.configurationService = configurationService;
    }

    /** Creates the standard result heading and assistant metadata. */
    public static StringBuilder create(String status, AssistantDefinitionEntity assistant, String methodName) {
        StringBuilder audit = new StringBuilder(status).append(": ");
        audit.append(assistant.getName()).append(" (").append(assistant.getProvider()).append(") ");
        audit.append(methodName).append('\n');
        audit.append("\nAssistant ID: ").append(assistant.getId()).append('\n');
        if (Tools.isNotEmpty(assistant.getName())) audit.append("Assistant name: ").append(assistant.getName()).append('\n');
        if (Tools.isNotEmpty(assistant.getProvider())) audit.append("Provider: ").append(assistant.getProvider()).append('\n');
        if (Tools.isNotEmpty(assistant.getModel())) audit.append("Model: ").append(assistant.getModel()).append('\n');
        if (Tools.isNotEmpty(assistant.getFieldFrom())) audit.append("Field from: ").append(assistant.getFieldFrom()).append('\n');
        if (Tools.isNotEmpty(assistant.getFieldTo())) audit.append("Field to: ").append(assistant.getFieldTo());
        return audit;
    }

    /** Appends the standard counters and any additional token details reported by the provider. */
    public static void appendUsage(StringBuilder audit, TokenUsage usage) {
        TokenUsage normalizedUsage = usage == null ? TokenUsage.EMPTY : usage;
        audit.append("\nAction cost:\n");
        audit.append("\t input_tokens: ").append(normalizedUsage.inputTokens()).append('\n');
        audit.append("\t output_tokens: ").append(normalizedUsage.outputTokens()).append('\n');
        for (Map.Entry<String, Long> detail : normalizedUsage.details().entrySet()) {
            audit.append("\t ").append(detail.getKey()).append(": ").append(detail.getValue()).append('\n');
        }
        audit.append("\t total_tokens: ").append(normalizedUsage.totalTokens()).append('\n');
    }

    /** Appends the input and response when the content limit is positive. */
    public static void appendResponse(StringBuilder audit, Pair<String, String> input, String textResponse, int maxLength) {
        appendResponse(audit, input, textResponse, null, maxLength);
    }

    /** Applies one content limit to the prepared instructions, input and response. */
    public static void appendResponse(StringBuilder audit, Pair<String, String> input, String textResponse, String finalPrompt, int maxLength) {
        if (maxLength <= 0) return;
        StringBuilder details = new StringBuilder();
        appendFinalPrompt(details, finalPrompt, maxLength);
        details.append("\nInput value:\n");
        details.append(Tools.isEmpty(input.getFirst()) ? " - " : input.getFirst());
        if (Tools.isNotEmpty(input.getSecond())) {
            details.append("\nUser prompt:\n").append(input.getSecond());
        }
        details.append("\nAI response:\n").append(textResponse);
        audit.append(DB.prepareString(details.toString(), maxLength));
    }

    /** Keeps provider diagnostics in the administrative audit, separate from localized user-facing errors. */
    public static void appendProviderFailure(StringBuilder audit, String stage, String redactedMessage, int maxLength) {
        audit.append("\nFailure stage: ").append(stage);
        if (maxLength > 0 && Tools.isNotEmpty(redactedMessage)) {
            audit.append("\nProvider diagnostic:\n").append(DB.prepareString(redactedMessage, maxLength));
        }
    }

    public static void rejectedToolDecision(AssistantDefinitionEntity assistant, String threadId, String messageId,
        AiToolStep step, String reason, WebjetAiConfigurationService configuration) {
        if (reason == null) return;
        String rejected = step.toolCall() == null ? step.response().text() : step.toolCall().arguments();
        rejectedToolDecision(assistant, threadId, messageId, step.response().responseId(), reason, rejected, configuration.auditMaxLength());
    }

    /** Logs each rejected decision separately, including its bounded reason and output even when a later retry succeeds. */
    public static void rejectedToolDecision(AssistantDefinitionEntity assistant, String threadId, String messageId,
        String responseId, String reason, String response, int maxLength) {
        try {
            var audit = create("TOOL_DECISION_REJECTED", assistant, "toolDecision");
            if (threadId != null) audit.append("\nThread ID: ").append(threadId);
            if (messageId != null) audit.append("\nMessage ID: ").append(messageId);
            if (responseId != null) audit.append("\nProvider response ID: ").append(responseId);
            audit.append("\nDecision not accepted; no tool dispatched by this decision.");
            appendResponse(audit, new Pair<>(reason, null), response, maxLength);
            Adminlog.add(Adminlog.TYPE_AI, audit.toString(), -1, -1);
        } catch (RuntimeException failure) {
            Logger.error(AiAuditLog.class, "Unable to audit rejected tool decision", failure);
        }
    }

    static void appendFinalPrompt(StringBuilder audit, String finalPrompt, int maxLength) {
        if (maxLength <= 0 || Tools.isEmpty(finalPrompt)) return;
        audit.append("\nFinal prompt:\n").append(DB.prepareString(finalPrompt, maxLength));
    }

    void logResponse(
        AssistantResponseDTO responseDto,
        Pair<String, String> inputPair,
        AssistantDefinitionEntity assistant,
        String methodName,
        String textResponse,
        String finalPrompt,
        TokenUsage usage
    ) {
        String status = responseDto.getError() == null ? "ANSWER_COMPLETED" : "ERROR";
        if (responseDto.getToolCall() != null) status = "TOOL_REQUESTED";
        if (BlockedException.CATEGORY.equals(responseDto.getErrorCategory())) status = BlockedException.CATEGORY;
        StringBuilder audit = create(status, assistant, methodName);
        if (responseDto.getError() != null) audit.append("\nError message:\n").append(responseDto.getError()).append('\n');
        appendUsage(audit, usage);
        int totalTokens = (int)Math.min(Integer.MAX_VALUE, usage == null ? 0 : usage.totalTokens());
        appendResponse(audit, inputPair, textResponse, finalPrompt, configurationService.auditMaxLength());
        write(audit, totalTokens);
    }

    static void write(StringBuilder audit, int totalTokens) {
        boolean interrupted = Thread.interrupted();
        try {
            Adminlog.add(Adminlog.TYPE_AI, audit.toString(), totalTokens, -1);
        } catch (Exception exception) {
            Logger.error(AiAuditLog.class, "Error processing adminlog " + exception.getMessage());
        } finally {
            if (interrupted) Thread.currentThread().interrupt();
        }
    }

    /** Returns whether the quota was updated, so callers can stop retries when accounting fails. */
    static boolean recordUsage(Long assistantId, int totalTokens, AiStatRepository statRepo, HttpServletRequest request) {
        // The task registry interrupts cancelled workers. Complete accounting before restoring the flag.
        boolean interrupted = Thread.interrupted();
        try {
            AiStatService.addRecord(assistantId, totalTokens, statRepo, request);
            return true;
        } catch (Exception exception) {
            Logger.error(AiAuditLog.class, "Error recording token usage", exception);
            return false;
        } finally {
            if (interrupted) Thread.currentThread().interrupt();
        }
    }

    ProviderCallException failure(
        AssistantDefinitionEntity assistant,
        Pair<String, String> inputPair,
        String finalPrompt,
        String methodName,
        Exception exception,
        Prop prop
    ) {
        String message = safeMessage(exception);
        String rawResponse = null;
        AiProviderException cause = exception instanceof AiProviderException providerException ? providerException : null;
        if (cause != null) {
            message = providerErrorMessage(cause, prop);
            rawResponse = cause.rawResponse();
        }
        StringBuilder audit = create("ERROR", assistant, methodName);
        audit.append("\nError message:\n").append(message);
        appendFinalPrompt(audit, finalPrompt, configurationService.auditMaxLength());
        audit.append("\nInput value:\n").append(auditValue(inputPair.getFirst()));
        if (Tools.isNotEmpty(inputPair.getSecond())) {
            audit.append("\nUser prompt:\n").append(auditValue(inputPair.getSecond()));
        }
        audit.append("\nFull response:\n").append(auditValue(rawResponse));
        Adminlog.add(Adminlog.TYPE_AI, audit.toString(), -1, -1);
        return new ProviderCallException(message, cause);
    }

    private static String providerErrorMessage(AiProviderException exception, Prop prop) {
        String message = exception.getMessage();
        if (Tools.isEmpty(message)) message = prop.getText("html_area.insert_image.error_occured");
        String statusMarker = "(" + exception.statusCode() + ")";
        return exception.statusCode() > 0 && message.contains(statusMarker) == false
            ? statusMarker + " " + message
            : message;
    }

    private String auditValue(String value) {
        if (Tools.isEmpty(value)) return " - ";
        int maxLength = Math.max(configurationService.auditMaxLength(), 1000);
        return DB.prepareString(value, maxLength);
    }

    private static String safeMessage(Exception exception) {
        return Tools.isEmpty(exception.getLocalizedMessage())
            ? exception.getClass().getSimpleName()
            : exception.getLocalizedMessage();
    }

    void modelFailure(String provider, AiProviderException exception, Prop prop) {
        StringBuilder audit = new StringBuilder(provider).append(" getSupportedModels -> FAILED");
        audit.append("\n\nError message:\n").append(providerErrorMessage(exception, prop));
        audit.append("\n\nFull response:\n").append(auditValue(exception.rawResponse()));
        Adminlog.add(Adminlog.TYPE_AI, audit.toString(), -1, -1);
    }
}
