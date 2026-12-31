package com.folypay.risk.core.postloan;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PostloanPolicyEvaluatorTest {

    private final PostloanPolicyEvaluator evaluator = new PostloanPolicyEvaluator();

    @Test
    void shouldEvaluateNormalOverdueLostContactAndFilterActions() {
        Map<String, Object> definition = Map.of("mediumThreshold", 100, "highThreshold", 300,
            "criticalThreshold", 600, "overdueRiskDelta", 50, "lostContactRisk", 650,
            "actions", List.of(Map.of("type", "COLLECTION", "minLevel", "MEDIUM", "eventType", "OVERDUE"),
                Map.of("type", "FREEZE", "minLevel", "HIGH"), Map.of("type", "OBSERVE", "maxLevel", "LOW")));

        var normal = evaluator.evaluate(definition, "REPAY_VERIFIED", false, new BigDecimal("750"));
        var overdue = evaluator.evaluate(definition, "OVERDUE", false, new BigDecimal("750"));
        var lost = evaluator.evaluate(definition, "COLLECTION_RESULT", true, new BigDecimal("900"));

        assertEquals("MEDIUM", normal.assessment().level());
        assertEquals(List.of(), normal.actions());
        assertEquals("HIGH", overdue.assessment().level());
        assertEquals(List.of("COLLECTION", "FREEZE"), overdue.actions());
        assertEquals("CRITICAL", lost.assessment().level());
        assertEquals(List.of("FREEZE"), lost.actions());
        assertFalse(overdue.missingBehaviorScore());
    }

    @Test
    void shouldUseExplicitMissingScorePathsAndNeverAssumeFullScore() {
        Map<String, Object> observe = Map.of("missingBehaviorScorePath", "OBSERVE");
        Map<String, Object> manual = Map.of("missingBehaviorScorePath", "MANUAL_CHECK");
        Map<String, Object> skip = Map.of("missingBehaviorScorePath", "SKIP");

        var observed = evaluator.evaluate(observe, "OVERDUE", false, null);
        var reviewed = evaluator.evaluate(manual, "OVERDUE", false, null);
        var skipped = evaluator.evaluate(skip, "OVERDUE", false, null);

        assertTrue(observed.missingBehaviorScore());
        assertNull(observed.assessment().riskScore());
        assertEquals(List.of("OBSERVE"), observed.actions());
        assertEquals("HIGH", reviewed.assessment().level());
        assertEquals(List.of("MANUAL_CHECK"), reviewed.actions());
        assertFalse(skipped.eligible());
        assertNull(skipped.assessment());
    }
}
