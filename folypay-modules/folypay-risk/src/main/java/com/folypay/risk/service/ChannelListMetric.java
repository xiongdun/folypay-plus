package com.folypay.risk.service;

import java.math.BigDecimal;

/**
 * 渠道维度名单命中与命中后逾期指标。
 */
public record ChannelListMetric(
    String channel,
    long queries,
    long hits,
    BigDecimal hitRate,
    long matureHits,
    long overdueHits,
    BigDecimal hitOverdueRate
) {
}
