package sk.iway.iwcm.components.ai.dto;

import java.util.List;

import com.webjetcms.ai.AiCancellationToken;
import com.webjetcms.ai.AiTool;
import com.webjetcms.ai.AiToolResult;
import com.webjetcms.ai.AiToolStep;

import lombok.Getter;
import lombok.Setter;
import sk.iway.iwcm.components.ai.tools.runtime.AiToolProtocol;

/** Server-owned state for one assistant request, shared across its provider attempts. */
@Getter
@Setter
public final class AiExecutionContext {
    private AiCancellationToken cancellationToken = new AiCancellationToken();
    private String auditFinalPrompt;
    private String chatAttachmentContext;
    private String previousResponseId;
    private boolean interactiveAssistant;
    private AiToolProtocol toolProtocol;
    /** Null uses ordinary generation. An empty list continues a text-protocol turn through the SDK tool-step API. */
    private List<AiTool> nativeTools;
    private AiToolResult nativeToolResult;
    private String toolCorrection;
    /** Older transcripts need all observations replayed when no provider continuation was saved. */
    private boolean replayToolResults;

    public boolean hasNativeToolDeclarations() {
        return nativeTools != null && !nativeTools.isEmpty();
    }

    /** Returns rejected native calls to the provider as unexecuted results on the same branch. */
    public void prepareToolCorrection(String feedback, AiToolStep step) {
        if (!hasNativeToolDeclarations() || step == null || (step.toolCall() == null && step.rejectedCall() == null)) {
            toolCorrection = feedback;
            return;
        }
        if (step.correction(feedback) instanceof AiToolStep.ContinueWithResult continuation) {
            previousResponseId = continuation.previousResponseId();
            nativeToolResult = continuation.result();
        }
    }
}
