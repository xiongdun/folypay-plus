package com.folypay.risk.domain.vo;

import java.time.LocalDateTime;

/**
 * 决策时间线事件，occurredAt 始终取原始证据时间。
 */
public record DecisionTimelineItemVo(
    String eventType,
    LocalDateTime occurredAt,
    Integer attemptNo,
    String referenceId,
    String version,
    String summary
) {
}
