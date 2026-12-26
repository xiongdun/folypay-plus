package com.folypay.risk.core.strategy;

import java.util.List;

/**
 * 护栏判定结果；越界时发布必须暂停继续放量并给出回滚提示。
 */
public record StrategyGuardrailResult(boolean passed, List<String> violations, boolean rollbackRecommended,
                                      String rollbackSuggestion) {

    public StrategyGuardrailResult {
        violations = List.copyOf(violations);
    }

    public StrategyGuardrailResult(boolean passed, List<String> violations) {
        this(passed, violations, !passed, !passed ? "建议暂停并回滚至上一稳定发布" : null);
    }
}
