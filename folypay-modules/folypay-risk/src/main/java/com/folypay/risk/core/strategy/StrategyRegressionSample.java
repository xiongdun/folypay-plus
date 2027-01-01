package com.folypay.risk.core.strategy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 已批准历史样本，保存固定变量快照和原版本真实执行结果。
 */
public record StrategyRegressionSample(
    @NotBlank(message = "历史样本标识不能为空") String sampleId,
    @NotNull(message = "历史样本变量不能为空") Map<String, Object> variables,
    @NotNull(message = "历史样本原执行结果不能为空") List<String> expectedNodeIds,
    String expectedOutcome,
    BigDecimal expectedRiskScore,
    BigDecimal expectedFraudScore,
    String expectedRiskGrade,
    BigDecimal expectedSuggestAmount,
    BigDecimal expectedSuggestRate,
    Integer expectedSuggestTerm,
    BigDecimal expectedDownPaymentRate,
    BigDecimal expectedDownPaymentAmount,
    List<String> expectedReasonCodes,
    List<String> expectedHitRules,
    List<String> expectedDispositions,
    List<StageAssessment> expectedStages,
    List<String> expectedSkippedNodeIds
) {

    public StrategyRegressionSample {
        variables = variables == null ? null : Map.copyOf(variables);
        expectedNodeIds = expectedNodeIds == null ? null : List.copyOf(expectedNodeIds);
        expectedReasonCodes = expectedReasonCodes == null ? null : List.copyOf(expectedReasonCodes);
        expectedHitRules = expectedHitRules == null ? null : List.copyOf(expectedHitRules);
        expectedDispositions = expectedDispositions == null ? null : List.copyOf(expectedDispositions);
        expectedStages = expectedStages == null ? null : List.copyOf(expectedStages);
        expectedSkippedNodeIds = expectedSkippedNodeIds == null ? null : List.copyOf(expectedSkippedNodeIds);
    }

    /** 兼容历史样本结构，不含阶段结论与门控跳过节点。 */
    public StrategyRegressionSample(String sampleId, Map<String, Object> variables, List<String> expectedNodeIds,
                                    String expectedOutcome, BigDecimal expectedRiskScore,
                                    BigDecimal expectedFraudScore, String expectedRiskGrade,
                                    BigDecimal expectedSuggestAmount, BigDecimal expectedSuggestRate,
                                    Integer expectedSuggestTerm, BigDecimal expectedDownPaymentRate,
                                    BigDecimal expectedDownPaymentAmount, List<String> expectedReasonCodes,
                                    List<String> expectedHitRules, List<String> expectedDispositions) {
        this(sampleId, variables, expectedNodeIds, expectedOutcome, expectedRiskScore, expectedFraudScore,
            expectedRiskGrade, expectedSuggestAmount, expectedSuggestRate, expectedSuggestTerm,
            expectedDownPaymentRate, expectedDownPaymentAmount, expectedReasonCodes, expectedHitRules,
            expectedDispositions, null, null);
    }

    /** 兼容仅保存节点序列的历史样本。 */
    public StrategyRegressionSample(String sampleId, Map<String, Object> variables, List<String> expectedNodeIds) {
        this(sampleId, variables, expectedNodeIds, null, null, null, null, null, null, null,
            null, null, null, null, null, null, null);
    }

    /** 使用旧版本真实执行快照构造样本。 */
    public static StrategyRegressionSample fromSnapshot(String sampleId, Map<String, Object> variables,
                                                        StrategyExecutionSnapshot snapshot) {
        return new StrategyRegressionSample(sampleId, variables, snapshot.executedNodeIds(), snapshot.outcome(),
            snapshot.riskScore(), snapshot.fraudScore(), snapshot.riskGrade(), snapshot.suggestAmount(),
            snapshot.suggestRate(), snapshot.suggestTerm(), snapshot.downPaymentRate(),
            snapshot.downPaymentAmount(), snapshot.reasonCodes(), snapshot.hitRules(), snapshot.dispositions(),
            snapshot.stages(), snapshot.skippedNodeIds());
    }

    public StrategyExecutionSnapshot expectedSnapshot() {
        return new StrategyExecutionSnapshot(expectedOutcome, expectedRiskScore, expectedFraudScore,
            expectedRiskGrade, expectedSuggestAmount, expectedSuggestRate, expectedSuggestTerm,
            expectedDownPaymentRate, expectedDownPaymentAmount, null, expectedReasonCodes,
            expectedHitRules, expectedDispositions, expectedNodeIds, expectedStages, expectedSkippedNodeIds);
    }

    public boolean hasRealExpectedResult() {
        return expectedOutcome != null || expectedRiskScore != null || expectedFraudScore != null
            || expectedSuggestAmount != null || expectedSuggestRate != null || expectedSuggestTerm != null
            || expectedDownPaymentRate != null || expectedDownPaymentAmount != null
            || expectedReasonCodes != null || expectedHitRules != null || expectedDispositions != null;
    }
}
