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
    List<String> actualHitRules
) {

    public StrategyRegressionDifference {
        expectedNodeIds = expectedNodeIds == null ? List.of() : List.copyOf(expectedNodeIds);
        actualNodeIds = actualNodeIds == null ? List.of() : List.copyOf(actualNodeIds);
        diffFields = diffFields == null ? List.of() : List.copyOf(diffFields);
        expectedReasonCodes = expectedReasonCodes == null ? List.of() : List.copyOf(expectedReasonCodes);
        actualReasonCodes = actualReasonCodes == null ? List.of() : List.copyOf(actualReasonCodes);
        expectedHitRules = expectedHitRules == null ? List.of() : List.copyOf(expectedHitRules);
        actualHitRules = actualHitRules == null ? List.of() : List.copyOf(actualHitRules);
    }

    public StrategyRegressionDifference(String sampleId, List<String> expectedNodeIds,
                                        List<String> actualNodeIds) {
        this(sampleId, expectedNodeIds, actualNodeIds, List.of("NODE_SEQUENCE"), null, null,
            null, null, null, null, null, null, null, null, null, null, null, null);
    }
}
