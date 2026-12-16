package com.folypay.risk.core.strategy;

import java.util.List;

/**
 * 单次决策的固定主执行结果和独立影子结果。
 */
public record StrategyExecutionResult(StrategyRunResult primary, List<StrategyShadowResult> shadows) {

    public StrategyExecutionResult {
        shadows = List.copyOf(shadows);
    }
}
