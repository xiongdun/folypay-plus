package com.folypay.risk.core.variable;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskFeatureFact;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 在线变量解析与离线批任务共享的纯窗口聚合计算，以事件时点和可用时点双重截断。
 */
@Component
public class FeatureWindowCalculator {

    private static final int SCALE = 6;

    /**
     * 计算指定观察时点的窗口统计。
     *
     * @param spec            变量独立窗口配置
     * @param facts           候选事实，可包含未来或窗口外事实
     * @param observationTime 观察时点
     * @return 包含数量、趋势、稳定性、日均值、基线偏离的结果
     */
    public FeatureWindowResult calculate(FeatureWindowSpec spec, List<RiskFeatureFact> facts,
                                         LocalDateTime observationTime) {
        if (spec == null || observationTime == null) {
            throw new IllegalArgumentException("窗口配置与观察时点不能为空");
        }
        List<RiskFeatureFact> source = facts == null ? List.of() : facts;
        LocalDateTime windowStart = observationTime.minus(spec.window());
        LocalDateTime baselineEnd = windowStart;
        LocalDateTime baselineStart = baselineEnd.minus(spec.baselineWindow());
        List<RiskFeatureFact> currentFacts = new ArrayList<>();
        List<RiskFeatureFact> baselineFacts = new ArrayList<>();
        for (RiskFeatureFact fact : source) {
            if (fact == null || !matches(spec, fact) || !visibleAt(fact, observationTime)) {
                continue;
            }
            if (!fact.getEventTime().isBefore(windowStart) && !fact.getEventTime().isAfter(observationTime)) {
                currentFacts.add(fact);
            } else if (!fact.getEventTime().isBefore(baselineStart) && fact.getEventTime().isBefore(baselineEnd)) {
                baselineFacts.add(fact);
            }
        }
        Metric current = metric(spec, currentFacts);
        Metric baseline = metric(spec, baselineFacts);
        double windowDays = spec.window().toMillis() / 86_400_000.0D;
        double baselineDays = spec.baselineWindow().toMillis() / 86_400_000.0D;
        BigDecimal avgPerDay = daily(current, windowDays, spec.statistic());
        BigDecimal baselinePerDay = daily(baseline, baselineDays, spec.statistic());
        BigDecimal deviationRate = baselinePerDay == null || baselinePerDay.signum() == 0
            ? null : avgPerDay.subtract(baselinePerDay).divide(baselinePerDay, SCALE, RoundingMode.HALF_UP);
        List<BigDecimal> buckets = buckets(spec, currentFacts, windowStart, observationTime);
        BigDecimal trend = trend(buckets);
        BigDecimal stability = stability(buckets);
        return new FeatureWindowResult(current.value(spec.statistic()), current.count, current.sum,
            avgPerDay, baselinePerDay, deviationRate, trend, stability, windowStart, observationTime,
            List.copyOf(currentFacts));
    }

    private boolean matches(FeatureWindowSpec spec, RiskFeatureFact fact) {
        return StringUtils.isNotBlank(fact.getFactType()) && spec.factType().equals(fact.getFactType());
    }

    private boolean visibleAt(RiskFeatureFact fact, LocalDateTime observationTime) {
        return fact.getEventTime() != null && fact.getAvailableTime() != null
            && !fact.getEventTime().isAfter(observationTime)
            && !fact.getAvailableTime().isAfter(observationTime);
    }

    private Metric metric(FeatureWindowSpec spec, List<RiskFeatureFact> facts) {
        long count = spec.statistic() == FeatureWindowSpec.Statistic.COUNT ? facts.size() : 0;
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal min = null;
        BigDecimal max = null;
        for (RiskFeatureFact fact : facts) {
            if (spec.statistic() == FeatureWindowSpec.Statistic.COUNT) {
                continue;
            }
            BigDecimal value = numeric(fact);
            if (value == null) {
                continue;
            }
            count++;
            sum = sum.add(value, MathContext.DECIMAL128);
            min = min == null ? value : min.min(value);
            max = max == null ? value : max.max(value);
        }
        return new Metric(count, sum, min, max);
    }

    private BigDecimal numeric(RiskFeatureFact fact) {
        if (fact.getValueNumber() != null) {
            return fact.getValueNumber();
        }
        if (fact.getAmount() != null) {
            return fact.getAmount();
        }
        if (fact.getCountValue() != null) {
            return fact.getCountValue();
        }
        return BigDecimal.ONE;
    }

    private BigDecimal daily(Metric metric, double days, FeatureWindowSpec.Statistic statistic) {
        if (days <= 0D) {
            return BigDecimal.ZERO.setScale(SCALE);
        }
        BigDecimal total = statistic == FeatureWindowSpec.Statistic.COUNT
            ? BigDecimal.valueOf(metric.count) : metric.sum;
        return total.divide(BigDecimal.valueOf(days), SCALE, RoundingMode.HALF_UP);
    }

    private List<BigDecimal> buckets(FeatureWindowSpec spec, List<RiskFeatureFact> facts,
                                     LocalDateTime windowStart, LocalDateTime windowEnd) {
        int bucketCount = Math.max(1, spec.trendBuckets());
        List<BigDecimal> buckets = new ArrayList<>(bucketCount);
        for (int index = 0; index < bucketCount; index++) {
            buckets.add(BigDecimal.ZERO);
        }
        long totalMillis = Math.max(1L, Duration.between(windowStart, windowEnd).toMillis());
        for (RiskFeatureFact fact : facts) {
            long offset = Math.max(0L, Duration.between(windowStart, fact.getEventTime()).toMillis());
            int index = (int) Math.min(bucketCount - 1, offset * bucketCount / totalMillis);
            BigDecimal increment = spec.statistic() == FeatureWindowSpec.Statistic.COUNT
                ? BigDecimal.ONE : numeric(fact);
            if (increment != null) {
                buckets.set(index, buckets.get(index).add(increment));
            }
        }
        if (spec.statistic() == FeatureWindowSpec.Statistic.AVG && !facts.isEmpty()) {
            // 简单平均按桶计数近似：保持趋势为各桶合计的相对变化，不做跨桶加权假设
        }
        return buckets;
    }

    private BigDecimal trend(List<BigDecimal> buckets) {
        if (buckets.size() < 2) {
            return BigDecimal.ZERO.setScale(SCALE);
        }
        BigDecimal first = buckets.getFirst();
        BigDecimal last = buckets.getLast();
        BigDecimal reference = first.abs().max(BigDecimal.ONE);
        return last.subtract(first).divide(reference, SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal stability(List<BigDecimal> buckets) {
        if (buckets.isEmpty()) {
            return BigDecimal.ZERO.setScale(SCALE);
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal value : buckets) {
            sum = sum.add(value, MathContext.DECIMAL128);
        }
        BigDecimal mean = sum.divide(BigDecimal.valueOf(buckets.size()), MathContext.DECIMAL128);
        if (mean.signum() <= 0) {
            return BigDecimal.ZERO.setScale(SCALE);
        }
        BigDecimal variance = BigDecimal.ZERO;
        for (BigDecimal value : buckets) {
            BigDecimal diff = value.subtract(mean, MathContext.DECIMAL128);
            variance = variance.add(diff.multiply(diff, MathContext.DECIMAL128), MathContext.DECIMAL128);
        }
        variance = variance.divide(BigDecimal.valueOf(buckets.size()), MathContext.DECIMAL128);
        double std = Math.sqrt(variance.doubleValue());
        return BigDecimal.valueOf(std / mean.abs().doubleValue()).setScale(SCALE, RoundingMode.HALF_UP);
    }

    private record Metric(long count, BigDecimal sum, BigDecimal min, BigDecimal max) {

        private BigDecimal value(FeatureWindowSpec.Statistic statistic) {
            return switch (statistic) {
                case COUNT -> BigDecimal.valueOf(count);
                case SUM -> sum;
                case AVG -> count == 0 ? null : sum.divide(BigDecimal.valueOf(count), MathContext.DECIMAL128);
                case MIN -> min;
                case MAX -> max;
            };
        }
    }
}
