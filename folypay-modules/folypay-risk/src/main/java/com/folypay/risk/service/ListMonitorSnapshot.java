package com.folypay.risk.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 名单监控快照：覆盖、命中、风险、收益、稳定性与渠道/机构/产品分布。
 */
public record ListMonitorSnapshot(
    LocalDateTime asOf,
    long totalQueries,
    long consultedQueries,
    BigDecimal coverageRate,
    long hitQueries,
    BigDecimal hitRate,
    BigDecimal hitOverdueRate,
    BigDecimal falsePositiveRate,
    BigDecimal falsePositiveFluctuation,
    BigDecimal psi,
    List<MonthlyLift> monthlyLift,
    Map<String, Long> channelDistribution,
    Map<String, Long> institutionDistribution,
    Map<String, Long> productDistribution,
    Map<String, Long> hitTypeDistribution,
    Map<String, BigDecimal> institutionContribution,
    Map<String, BigDecimal> institutionContributionDrift,
    Map<String, ChannelListMetric> channelMetrics,
    List<ListMonitorAlert> alerts,
    ListEffectMetrics effectMetrics
) {
}
