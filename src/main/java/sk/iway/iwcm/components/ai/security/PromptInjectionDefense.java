package sk.iway.iwcm.components.ai.security;

import java.util.Set;

import com.webjetcms.ai.AiProviders;
import com.webjetcms.ai.security.PromptInjectionDefense.UntrustedSource;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Logger;

/**
 * Applies WebJET's audit and blocking policy to detections reported by {@code webjet-ai}.
 */
public final class PromptInjectionDefense {

    private PromptInjectionDefense() { }

    public static boolean isBlockingEnabled(String providerId) {
        return providerId != null && AiProviders.builtIns().contains(providerId) && Constants.getBoolean("ai_blockPromptInjection");
    }

    public static void auditDetections(Set<UntrustedSource> sources, Long assistantId) {
        checkDetections(sources, assistantId, false);
    }

    /** Records each detected source once before allowing or rejecting the outgoing request. */
    public static void checkDetections(Set<UntrustedSource> sources, Long assistantId, boolean block) {
        if (sources == null || sources.isEmpty()) return;
        for (UntrustedSource source : sources) {
            String message = "Detected possible prompt-injection patterns from source " + source.name()
                + " for assistant " + assistantId + (block ? " (request blocked)" : "");
            Logger.warn(PromptInjectionDefense.class, message);
            Adminlog.add(Adminlog.TYPE_AI, message, null, null);
        }
        if (block) throw new BlockedException();
    }

    /** The CMS rejected the request before submission to the provider. */
    public static final class BlockedException extends RuntimeException {
        public static final String CATEGORY = "PROMPT_INJECTION_BLOCKED";
    }
}
