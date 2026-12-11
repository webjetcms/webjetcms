package sk.iway.iwcm.components.ai.dto;

import com.webjetcms.ai.TokenUsage;

/** Tracks completed provider calls for one execution, including calls made before a failure. */
public final class AiUsage {
    private final int previousTotal;
    private TokenUsage usage = TokenUsage.EMPTY;
    private TokenBreakdown breakdown;
    private int reported;

    public AiUsage() {
        this(0, null);
    }

    /** Earlier chat rounds contribute to the displayed total but have already been charged. */
    public AiUsage(int previousTotal, TokenBreakdown previousBreakdown) {
        this.previousTotal = previousTotal;
        breakdown = previousTotal == 0 && previousBreakdown == null ? TokenBreakdown.ZERO : previousBreakdown;
    }

    public void add(TokenUsage completed) {
        if (completed == null) return;
        usage = usage.plus(completed);
        breakdown = TokenBreakdown.add(breakdown, completed);
    }

    public TokenUsage usage() {
        return usage;
    }

    public TokenBreakdown breakdown() {
        return breakdown;
    }

    public int total() {
        return (int)Math.min(Integer.MAX_VALUE, (long)previousTotal + executionTotal());
    }

    public int executionTotal() {
        return (int)Math.min(Integer.MAX_VALUE, usage.totalTokens());
    }

    /** Returns the delta once, even if the statistics write fails after partially succeeding. */
    public int takeUnreportedTokens() {
        int current = executionTotal();
        int delta = current - reported;
        reported = current;
        return delta;
    }
}
