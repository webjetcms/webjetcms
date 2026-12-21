package sk.iway.iwcm.components.ai.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.webjetcms.ai.TokenUsage;

/** Checks the distinction between conversation totals and charges for the current execution. */
class AiUsageTest {

    @Test
    void reportsOnlyNewCallsAcrossRetriesAndSavedRounds() {
        var usage = new AiUsage(7, new TokenBreakdown(3, 4));
        assertEquals(0, usage.takeUnreportedTokens());
        usage.add(new TokenUsage(2, 1, 3, Map.of()));
        assertEquals(3, usage.takeUnreportedTokens());
        usage.add(new TokenUsage(1, 5, 6, Map.of()));
        assertEquals(6, usage.takeUnreportedTokens());
        assertEquals(0, usage.takeUnreportedTokens());
        assertEquals(9, usage.executionTotal());
        assertEquals(16, usage.total());
        assertEquals(new TokenBreakdown(6, 10), usage.breakdown());
    }

    @Test
    void preservesUnknownBreakdownAndCapsTotalsWithoutLosingNewCharges() {
        var usage = new AiUsage(Integer.MAX_VALUE - 1, null);
        usage.add(new TokenUsage(2, 3, 5, Map.of()));
        assertNull(usage.breakdown());
        assertEquals(Integer.MAX_VALUE, usage.total());
        assertEquals(5, usage.takeUnreportedTokens());

        var current = new AiUsage();
        current.add(new TokenUsage(0, 0, 7, Map.of()));
        current.add(new TokenUsage(1, 1, 2, Map.of()));
        assertNull(current.breakdown());
        assertEquals(9, current.total());
    }
}
