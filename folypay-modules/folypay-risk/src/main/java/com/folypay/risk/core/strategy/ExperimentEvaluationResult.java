package com.folypay.risk.core.strategy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 实验观察期、成熟样本和全部晋级指标的判定结果。
 */
public record ExperimentEvaluationResult(boolean passed, List<String> reasons,
                                         Map<String, BigDecimal> metrics) {

    public ExperimentEvaluationResult {
        reasons = List.copyOf(reasons);
        metrics = Map.copyOf(metrics);
    }
}
