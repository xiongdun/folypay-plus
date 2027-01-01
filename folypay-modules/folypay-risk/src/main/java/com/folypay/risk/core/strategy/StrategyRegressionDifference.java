package com.folypay.risk.core.strategy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 单个历史样本的策略执行差异，包含结论、评分、建议值、原因码、命中规则与节点路径。
 */
public record StrategyRegressionDifference(
    String sampleId,
    List<String> expectedNodeIds,
    List<String> actualNodeIds,
    List<String> diffFields,
    String expectedOutcome,
    String actualOutcome,
    BigDecimal expectedRiskScore,
    BigDecimal actualRiskScore,
    BigDecimal expectedSuggestAmount,
    BigDecimal actualSuggestAmount,
    BigDecimal expectedSuggestRate,
    BigDecimal actualSuggestRate,
    Integer expectedSuggestTerm,
    Integer actualSuggestTerm,
    List<String> expectedReasonCodes,
    List<String> actualReasonCodes,
    List<String> expectedHitRules,
    List<String> actualHitRules,
    List<String> expectedSkippedNodeIds,
    List<String> actualSkippedNodeIds,
    List<StageAssessment> expectedStages,
    List<StageAssessment> actualStages
) {

    public StrategyRegressionDifference {
        expectedNodeIds = expectedNodeIds == null ? List.of() : List.copyOf(expectedNodeIds);
        actualNodeIds = actualNodeIds == null ? List.of() : List.copyOf(actualNodeIds);
        diffFields = diffFields == null ? List.of() : List.copyOf(diffFields);
        expectedReasonCodes = expectedReasonCodes == null ? List.of() : List.copyOf(expectedReasonCodes);
        actualReasonCodes = actualReasonCodes == null ? List.of() : List.copyOf(actualReasonCodes);
        expectedHitRules = expectedHitRules == null ? List.of() : List.copyOf(expectedHitRules);
        actualHitRules = actualHitRules == null ? List.of() : List.copyOf(actualHitRules);
        expectedSkippedNodeIds = expectedSkippedNodeIds == null ? List.of() : List.copyOf(expectedSkippedNodeIds);
        actualSkippedNodeIds = actualSkippedNodeIds == null ? List.of() : List.copyOf(actualSkippedNodeIds);
        expectedStages = expectedStages == null ? List.of() : List.copyOf(expectedStages);
        actualStages = actualStages == null ? List.of() : List.copyOf(actualStages);
    }

    public StrategyRegressionDifference(String sampleId, List<String> expectedNodeIds,
                                        List<String> actualNodeIds, List<String> diffFields,
                                        String expectedOutcome, String actualOutcome,
                                        BigDecimal expectedRiskScore, BigDecimal actualRiskScore,
                                        BigDecimal expectedSuggestAmount, BigDecimal actualSuggestAmount,
                                        BigDecimal expectedSuggestRate, BigDecimal actualSuggestRate,
                                        Integer expectedSuggestTerm, Integer actualSuggestTerm,
                                        List<String> expectedReasonCodes, List<String> actualReasonCodes,
                                        List<String> expectedHitRules, List<String> actualHitRules) {
        this(sampleId, expectedNodeIds, actualNodeIds, diffFields, expectedOutcome, actualOutcome,
            expectedRiskScore, actualRiskScore, expectedSuggestAmount, actualSuggestAmount,
            expectedSuggestRate, actualSuggestRate, expectedSuggestTerm, actualSuggestTerm,
            expectedReasonCodes, actualReasonCodes, expectedHitRules, actualHitRules,
            List.of(), List.of(), List.of(), List.of());
    }

    public StrategyRegressionDifference(String sampleId, List<String> expectedNodeIds,
                                        List<String> actualNodeIds) {
        this(sampleId, expectedNodeIds, actualNodeIds, List.of("NODE_SEQUENCE"), null, null,
            null, null, null, null, null, null, null, null, null, null, null, null);
    }
}
