package com.folypay.risk.domain.vo;

import java.time.LocalDateTime;

/**
 * 一次降级的完整来源、原因、影响范围和原始时间。
 */
public record DecisionDegradeVo(
    String code,
    String source,
    String reason,
    String impactScope,
    String nodeId,
    Integer attemptNo,
    LocalDateTime occurredAt
) {
}
