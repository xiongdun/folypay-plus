package com.folypay.risk.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 单笔名单解释中的命中事实明细，包含来源、机构层级、状态、时间与严重度。
 */
public record ListHitExplanation(
    Long hitFactId,
    String sourceType,
    String sourceRef,
    String institutionCode,
    String institutionName,
    String institutionLevel,
    String hitType,
    String hitStatus,
    LocalDateTime hitTime,
    LocalDateTime availableTime,
    String severity,
    String productCode,
    Integer overdueDays,
    BigDecimal amount,
    String currency
) {
}
