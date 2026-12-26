package com.folypay.risk.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 样本表现事件计算出的 DPD/FPD/Ever DPD/Max DPD 与最终状态指标。
 */
public record LabelEventMetrics(
    Integer fpd,
    Integer maxDpd,
    Integer everDpd,
    BigDecimal unpaidRatio,
    boolean settled,
    boolean writtenOff,
    boolean grey,
    String greyReason,
    LocalDateTime disbursedTime,
    String lastEventId
) {
}
