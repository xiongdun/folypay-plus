package com.folypay.risk.service;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 名单监控基线：渠道命中率/逾期率、机构贡献分布、误杀率基线与告警阈值。
 */
public record ListMonitorBaseline(
    Map<String, BigDecimal> channelHitRateBaseline,
    Map<String, BigDecimal> channelOverdueRateBaseline,
    Map<String, BigDecimal> institutionShareBaseline,
    BigDecimal falsePositiveBaseline,
    BigDecimal psiThreshold,
    BigDecimal hitRateSpikeThreshold,
    BigDecimal overdueRateSpikeThreshold,
    BigDecimal institutionDriftThreshold,
    BigDecimal falsePositiveFluctuationThreshold
) {

    public static ListMonitorBaseline defaults() {
        return new ListMonitorBaseline(Map.of(), Map.of(), Map.of(), BigDecimal.ZERO,
            new BigDecimal("0.25"), new BigDecimal("0.10"), new BigDecimal("0.10"),
            new BigDecimal("0.15"), new BigDecimal("0.05"));
    }
}
