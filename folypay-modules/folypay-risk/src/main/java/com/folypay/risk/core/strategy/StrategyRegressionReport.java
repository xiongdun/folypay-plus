package com.folypay.risk.core.strategy;

import java.math.BigDecimal;
import java.util.List;

/**
 * 历史样本回归报告；passed 为 false 时差异超出批准范围，禁止发布。
 */
public record StrategyRegressionReport(int sampleCount, int differenceCount, BigDecimal differenceRate,
                                       BigDecimal allowedDifferenceRate, boolean passed,
                                       List<StrategyRegressionDifference> differences) {

    public StrategyRegressionReport {
        differences = List.copyOf(differences);
    }
}
