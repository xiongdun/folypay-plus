package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * 名单运营监控：覆盖率、命中率、命中后逾期率、机构/产品/渠道分布、PSI、分月 Lift、
 * 机构贡献漂移与误杀波动，并在渠道质量恶化或稳定性异常时输出告警。
 */
@Service
public class RiskListMonitorService {

    private static final BigDecimal ZERO_RATE = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    private final RiskListEffectEvaluationService effectEvaluationService;

    public RiskListMonitorService(RiskListEffectEvaluationService effectEvaluationService) {
        this.effectEvaluationService = effectEvaluationService;
    }

    public ListMonitorSnapshot snapshot(List<ListMonitorQuery> queries, List<ListEffectSample> effectSamples,
                                        ListMonitorBaseline baseline, LocalDateTime asOf) {
        if (asOf == null) {
            throw new ServiceException("名单监控缺少评估时点");
        }
        ListMonitorBaseline effective = baseline == null ? ListMonitorBaseline.defaults() : baseline;
        Map<String, BigDecimal> channelHitBaseline = mapOrEmpty(effective.channelHitRateBaseline());
        Map<String, BigDecimal> channelOverdueBaseline = mapOrEmpty(effective.channelOverdueRateBaseline());
        Map<String, BigDecimal> institutionBaseline = mapOrEmpty(effective.institutionShareBaseline());
        BigDecimal hitSpikeThreshold = decimalOr(effective.hitRateSpikeThreshold(), new BigDecimal("0.10"));
        BigDecimal overdueSpikeThreshold = decimalOr(effective.overdueRateSpikeThreshold(), new BigDecimal("0.10"));
        BigDecimal driftThreshold = decimalOr(effective.institutionDriftThreshold(), new BigDecimal("0.15"));
        BigDecimal psiThreshold = decimalOr(effective.psiThreshold(), new BigDecimal("0.25"));
        BigDecimal fpThreshold = decimalOr(effective.falsePositiveFluctuationThreshold(), new BigDecimal("0.05"));
        BigDecimal fpBaseline = decimalOr(effective.falsePositiveBaseline(), BigDecimal.ZERO);

        List<ListMonitorQuery> rows = new ArrayList<>();
        if (queries != null) {
            for (ListMonitorQuery query : queries) {
                if (query != null && query.queryTime() != null && !query.queryTime().isAfter(asOf)) {
                    rows.add(query);
                }
            }
        }
        long totalQueries = rows.size();
        long consultedQueries = 0;
        long hitQueries = 0;
        Map<String, Long> channelDistribution = new LinkedHashMap<>();
        Map<String, Long> institutionDistribution = new LinkedHashMap<>();
        Map<String, Long> productDistribution = new LinkedHashMap<>();
        Map<String, Long> hitTypeDistribution = new LinkedHashMap<>();
        Map<String, ChannelAccumulator> channelAccumulators = new LinkedHashMap<>();
        for (ListMonitorQuery query : rows) {
            boolean consulted = query.listConsulted() || query.hit();
            if (consulted) {
                consultedQueries++;
            }
            String channel = normalizeKey(query.channel());
            ChannelAccumulator accumulator = channelAccumulators.computeIfAbsent(channel,
                ChannelAccumulator::new);
            accumulator.queries++;
            increment(channelDistribution, channel);
            if (!query.hit()) {
                continue;
            }
            hitQueries++;
            accumulator.hits++;
            if (query.hitOverdue() != null) {
                accumulator.matureHits++;
                if (query.hitOverdue()) {
                    accumulator.overdueHits++;
                }
            }
            increment(institutionDistribution, normalizeKey(query.institutionCode()));
            increment(productDistribution, normalizeKey(query.productCode()));
            increment(hitTypeDistribution, normalizeKey(query.hitType()));
        }
        BigDecimal coverageRate = rate(consultedQueries, totalQueries);
        BigDecimal hitRate = rate(hitQueries, totalQueries);
        Map<String, ChannelListMetric> channelMetrics = new LinkedHashMap<>();
        for (ChannelAccumulator accumulator : channelAccumulators.values()) {
            channelMetrics.put(accumulator.channel, new ChannelListMetric(accumulator.channel, accumulator.queries,
                accumulator.hits, rate(accumulator.hits, accumulator.queries), accumulator.matureHits,
                accumulator.overdueHits, rate(accumulator.overdueHits, accumulator.matureHits)));
        }

        ListEffectMetrics effect = effectEvaluationService.evaluate(effectSamples, asOf);
        BigDecimal hitOverdueRate = effect.hitBadRate();
        BigDecimal falsePositiveRate = effect.falsePositiveRate();
        BigDecimal falsePositiveFluctuation = falsePositiveRate.subtract(fpBaseline)
            .setScale(4, RoundingMode.HALF_UP);
        Map<String, BigDecimal> contribution = new LinkedHashMap<>();
        Map<String, BigDecimal> drift = new LinkedHashMap<>();
        if (hitQueries > 0) {
            for (Map.Entry<String, Long> entry : institutionDistribution.entrySet()) {
                BigDecimal share = BigDecimal.valueOf(entry.getValue())
                    .divide(BigDecimal.valueOf(hitQueries), 4, RoundingMode.HALF_UP);
                contribution.put(entry.getKey(), share);
            }
        }
        TreeSet<String> institutionKeys = new TreeSet<>();
        institutionKeys.addAll(contribution.keySet());
        institutionKeys.addAll(institutionBaseline.keySet());
        for (String key : institutionKeys) {
            BigDecimal current = contribution.getOrDefault(key, ZERO_RATE);
            BigDecimal baselineShare = institutionBaseline.getOrDefault(key, ZERO_RATE);
            drift.put(key, current.subtract(baselineShare).setScale(4, RoundingMode.HALF_UP));
        }
        BigDecimal psi = BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        if (hitQueries > 0 && !institutionBaseline.isEmpty()) {
            List<BigDecimal> expected = new ArrayList<>();
            List<BigDecimal> actual = new ArrayList<>();
            for (String key : institutionKeys) {
                expected.add(institutionBaseline.getOrDefault(key, BigDecimal.ZERO));
                actual.add(BigDecimal.valueOf(institutionDistribution.getOrDefault(key, 0L)));
            }
            BigDecimal expectedSum = expected.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            if (expectedSum.signum() > 0) {
                psi = effectEvaluationService.populationStabilityIndex(expected, actual);
            }
        }

        List<ListMonitorAlert> alerts = new ArrayList<>();
        for (ChannelListMetric metric : channelMetrics.values()) {
            if (channelHitBaseline.containsKey(metric.channel())) {
                BigDecimal base = channelHitBaseline.get(metric.channel());
                BigDecimal spike = metric.hitRate().subtract(base).setScale(4, RoundingMode.HALF_UP);
                if (spike.compareTo(hitSpikeThreshold) >= 0) {
                    alerts.add(new ListMonitorAlert("CHANNEL_HIT_RATE_SPIKE", "CHANNEL", metric.channel(),
                        metric.hitRate(), base, hitSpikeThreshold,
                        "渠道 " + metric.channel() + " 名单命中率显著高于基线"));
                }
            }
            if (metric.matureHits() > 0 && channelOverdueBaseline.containsKey(metric.channel())) {
                BigDecimal base = channelOverdueBaseline.get(metric.channel());
                BigDecimal spike = metric.hitOverdueRate().subtract(base).setScale(4, RoundingMode.HALF_UP);
                if (spike.compareTo(overdueSpikeThreshold) >= 0) {
                    alerts.add(new ListMonitorAlert("CHANNEL_OVERDUE_RATE_SPIKE", "CHANNEL", metric.channel(),
                        metric.hitOverdueRate(), base, overdueSpikeThreshold,
                        "渠道 " + metric.channel() + " 命中人群逾期率显著高于基线"));
                }
            }
        }
        for (Map.Entry<String, BigDecimal> entry : drift.entrySet()) {
            if (!institutionBaseline.containsKey(entry.getKey())) {
                continue;
            }
            if (entry.getValue().abs().compareTo(driftThreshold) >= 0) {
                alerts.add(new ListMonitorAlert("INSTITUTION_CONTRIBUTION_DRIFT", "INSTITUTION", entry.getKey(),
                    contribution.getOrDefault(entry.getKey(), ZERO_RATE),
                    institutionBaseline.get(entry.getKey()), driftThreshold,
                    "机构 " + entry.getKey() + " 命中贡献占比相对基线发生漂移"));
            }
        }
        if (psi.compareTo(psiThreshold) >= 0) {
            alerts.add(new ListMonitorAlert("PSI_DRIFT", "INSTITUTION", "PSI", psi, BigDecimal.ZERO,
                psiThreshold, "名单机构分布 PSI 超过稳定性阈值"));
        }
        if (falsePositiveFluctuation.abs().compareTo(fpThreshold) >= 0) {
            alerts.add(new ListMonitorAlert("FALSE_POSITIVE_FLUCTUATION", "FALSE_POSITIVE", "ALL",
                falsePositiveRate, fpBaseline, fpThreshold, "名单误杀率相对基线波动超过阈值"));
        }
        return new ListMonitorSnapshot(asOf, totalQueries, consultedQueries, coverageRate, hitQueries, hitRate,
            hitOverdueRate, falsePositiveRate, falsePositiveFluctuation, psi, effect.monthlyLift(),
            channelDistribution, institutionDistribution, productDistribution, hitTypeDistribution, contribution,
            drift, channelMetrics, alerts, effect);
    }

    private Map<String, BigDecimal> mapOrEmpty(Map<String, BigDecimal> map) {
        return map == null ? Map.of() : map;
    }

    private BigDecimal decimalOr(BigDecimal value, BigDecimal fallback) {
        return value == null ? fallback : value;
    }

    private void increment(Map<String, Long> distribution, String key) {
        distribution.merge(key, 1L, Long::sum);
    }

    private String normalizeKey(String value) {
        return StringUtils.isBlank(value) ? "UNKNOWN" : value.trim().toUpperCase(Locale.ROOT);
    }

    private BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return ZERO_RATE;
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private static final class ChannelAccumulator {
        private final String channel;
        private long queries;
        private long hits;
        private long matureHits;
        private long overdueHits;

        private ChannelAccumulator(String channel) {
            this.channel = channel;
        }
    }
}
