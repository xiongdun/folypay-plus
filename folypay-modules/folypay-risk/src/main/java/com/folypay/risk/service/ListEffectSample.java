package com.folypay.risk.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 名单效果评估样本：按观察时点与成熟标签参与指标计算，未成熟与灰样本不进入分母。
 */
public record ListEffectSample(
    String subjectKey,
    String month,
    boolean hit,
    boolean mature,
    String goodBadFlag,
    boolean pointInTimeValid,
    LocalDateTime observationTime,
    BigDecimal expectedLoss,
    BigDecimal revenue,
    BigDecimal queryCost
) {
}
