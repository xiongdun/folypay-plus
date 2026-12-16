package com.folypay.risk.core.strategy;

import java.util.List;

/**
 * 单个历史样本的策略执行差异。
 */
public record StrategyRegressionDifference(String sampleId, List<String> expectedNodeIds,
                                           List<String> actualNodeIds) {

    public StrategyRegressionDifference {
        expectedNodeIds = List.copyOf(expectedNodeIds);
        actualNodeIds = List.copyOf(actualNodeIds);
    }
}
