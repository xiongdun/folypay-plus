package com.folypay.risk.core.strategy;

import java.util.List;

/**
 * 护栏判定结果；越界时发布必须暂停继续放量。
 */
public record StrategyGuardrailResult(boolean passed, List<String> violations) {

    public StrategyGuardrailResult {
        violations = List.copyOf(violations);
    }
}
