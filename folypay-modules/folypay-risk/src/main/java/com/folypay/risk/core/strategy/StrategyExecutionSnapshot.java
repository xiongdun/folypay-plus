package com.folypay.risk.core.strategy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 策略真实执行后的可比较结果快照。
 */
public record StrategyExecutionSnapshot(
    String outcome,
    BigDecimal riskScore,
    BigDecimal fraudScore,
    String riskGrade,
    BigDecimal suggestAmount,
    BigDecimal suggestRate,
    Integer suggestTerm,
    BigDecimal downPaymentRate,
    BigDecimal downPaymentAmount,
    LocalDateTime earliestDisburseTime,
    List<String> reasonCodes,
    List<String> hitRules,
    List<String> dispositions,
    List<String> executedNodeIds
) {
    public StrategyExecutionSnapshot {
        reasonCodes = reasonCodes == null ? List.of() : List.copyOf(reasonCodes);
        hitRules = hitRules == null ? List.of() : List.copyOf(hitRules);
        dispositions = dispositions == null ? List.of() : List.copyOf(dispositions);
        executedNodeIds = executedNodeIds == null ? List.of() : List.copyOf(executedNodeIds);
    }
}
