package com.folypay.risk.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 按产品 Y 定义与表现事件计算出的版本化标签结果。
 */
public record LabelComputation(
    String labelType,
    String labelStatus,
    String labelValue,
    BigDecimal numericValue,
    LocalDateTime matureTime,
    String invalidateReason,
    String sourceEventId,
    String remark,
    LabelEventMetrics metrics
) {
}
