package com.folypay.risk.service;

import java.math.BigDecimal;

/**
 * 名单样本成熟标签统计结果，未成熟/灰样本/时点穿越样本均不计入成熟指标分母。
 */
public record ListLabelMetrics(
    int total,
    int matureCount,
    int immatureCount,
    int greyCount,
    int excludedForLeakageCount,
    int badCount,
    int goodCount,
    BigDecimal badRate
) {
}
