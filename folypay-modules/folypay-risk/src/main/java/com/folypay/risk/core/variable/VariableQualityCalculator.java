package com.folypay.risk.core.variable;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 离在线一致性、新鲜度、空值、异常值和 PSI 的无副作用计算。
 */
@Component
public class VariableQualityCalculator {

    private static final int SCALE = 8;
    private static final double EPSILON = 0.000001D;

    public VariableQualityReport evaluate(VariableQualityBatch batch) {
        List<VariableDifference> differences = new ArrayList<>();
        List<String> alerts = new ArrayList<>();
        int nullCount = 0;
        int staleCount = 0;
        int outlierCount = 0;
        for (VariableQualitySample sample : batch.samples()) {
            if (!consistent(sample.onlineValue(), sample.offlineValue(), batch.policy().consistencyTolerance())) {
                differences.add(new VariableDifference(sample.sampleId(), sample.onlineValue(), sample.offlineValue(),
                    "离线值与在线值超出批准误差"));
            }
            if (sample.onlineValue() == null || sample.offlineValue() == null) {
                nullCount++;
            }
            if (stale(sample, batch.evaluationTime(), batch.policy().maxFreshness())) {
                staleCount++;
            }
            if (outlier(sample.onlineValue(), batch.policy())) {
                outlierCount++;
            }
        }
        int total = batch.samples().size();
        BigDecimal nullRate = rate(nullCount, total);
        BigDecimal staleRate = rate(staleCount, total);
        BigDecimal outlierRate = rate(outlierCount, total);
        if (total == 0) {
            alerts.add("EMPTY_SAMPLES");
        }
        if (!differences.isEmpty()) {
            alerts.add("ONLINE_OFFLINE_MISMATCH");
        }
        if (staleCount > 0) {
            alerts.add("DATA_STALE");
        }
        if (nullRate.compareTo(batch.policy().maxNullRate()) > 0) {
            alerts.add("NULL_RATE_EXCEEDED");
        }
        if (outlierRate.compareTo(batch.policy().maxOutlierRate()) > 0) {
            alerts.add("OUTLIER_RATE_EXCEEDED");
        }
        BigDecimal psi = null;
        if (batch.baselineDistribution().isEmpty() || batch.currentDistribution().isEmpty()) {
            alerts.add("EMPTY_DISTRIBUTION");
        } else {
            psi = psi(batch.baselineDistribution(), batch.currentDistribution());
            if (psi.compareTo(batch.policy().maxPsi()) > 0) {
                alerts.add("PSI_DRIFT");
            }
        }
        boolean gatePassed = alerts.isEmpty();
        return new VariableQualityReport(batch.variableCode(), batch.variableVersion(), total,
            differences, nullRate, staleRate, outlierRate, psi, alerts, gatePassed);
    }

    /**
     * 使用基准分布的十个等宽箱计算 PSI，零比例以 epsilon 防止无穷大。
     */
    public static BigDecimal psi(List<BigDecimal> baseline, List<BigDecimal> current) {
        if (baseline == null || current == null || baseline.isEmpty() || current.isEmpty()) {
            throw new IllegalArgumentException("PSI 基准和当前分布不能为空");
        }
        if (baseline.stream().anyMatch(Objects::isNull) || current.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("PSI 分布不能包含 null");
        }
        BigDecimal minimum = baseline.stream().min(BigDecimal::compareTo).orElseThrow();
        BigDecimal maximum = baseline.stream().max(BigDecimal::compareTo).orElseThrow();
        int bins = minimum.compareTo(maximum) == 0 ? 2 : 10;
        int[] baselineCounts = new int[bins];
        int[] currentCounts = new int[bins];
        BigDecimal width = maximum.subtract(minimum).divide(BigDecimal.valueOf(10), 12, RoundingMode.HALF_UP);
        for (BigDecimal value : baseline) {
            baselineCounts[bin(value, minimum, maximum, width)]++;
        }
        for (BigDecimal value : current) {
            currentCounts[bin(value, minimum, maximum, width)]++;
        }
        double result = 0D;
        for (int index = 0; index < bins; index++) {
            double expected = Math.max((double) baselineCounts[index] / baseline.size(), EPSILON);
            double actual = Math.max((double) currentCounts[index] / current.size(), EPSILON);
            result += (actual - expected) * Math.log(actual / expected);
        }
        return BigDecimal.valueOf(result).setScale(SCALE, RoundingMode.HALF_UP);
    }

    private static int bin(BigDecimal value, BigDecimal minimum, BigDecimal maximum, BigDecimal width) {
        if (minimum.compareTo(maximum) == 0) {
            return value.compareTo(minimum) == 0 ? 0 : 1;
        }
        if (value.compareTo(minimum) <= 0) {
            return 0;
        }
        if (value.compareTo(maximum) >= 0) {
            return 9;
        }
        return Math.min(9, value.subtract(minimum).divide(width, 0, RoundingMode.DOWN).intValue());
    }

    private static boolean consistent(Object online, Object offline, BigDecimal tolerance) {
        if (online == null || offline == null) {
            return online == offline;
        }
        if (online instanceof Number && offline instanceof Number) {
            return decimal((Number) online).subtract(decimal((Number) offline)).abs().compareTo(tolerance) <= 0;
        }
        return Objects.equals(online, offline);
    }

    private static boolean stale(VariableQualitySample sample, Instant now, Duration maximum) {
        Instant onlineAvailable = sample.onlineAvailableTime();
        Instant offlineAvailable = sample.offlineAvailableTime();
        if (onlineAvailable == null || offlineAvailable == null
            || onlineAvailable.isAfter(now) || offlineAvailable.isAfter(now)) {
            return true;
        }
        Instant oldestAvailable = onlineAvailable.isBefore(offlineAvailable) ? onlineAvailable : offlineAvailable;
        return Duration.between(oldestAvailable, now).compareTo(maximum) > 0;
    }

    private static boolean outlier(Object value, VariableQualityPolicy policy) {
        if (value == null || (policy.minimumValue() == null && policy.maximumValue() == null)) {
            return false;
        }
        if (!(value instanceof Number number)) {
            return true;
        }
        BigDecimal decimal = decimal(number);
        return policy.minimumValue() != null && decimal.compareTo(policy.minimumValue()) < 0
            || policy.maximumValue() != null && decimal.compareTo(policy.maximumValue()) > 0;
    }

    private static BigDecimal decimal(Number number) {
        if (number instanceof BigDecimal decimal) {
            return decimal;
        }
        if (number instanceof Double || number instanceof Float) {
            double value = number.doubleValue();
            if (!Double.isFinite(value)) {
                return number.doubleValue() > 0 ? BigDecimal.valueOf(Double.MAX_VALUE) : BigDecimal.valueOf(-Double.MAX_VALUE);
            }
            return BigDecimal.valueOf(value);
        }
        return new BigDecimal(number.toString());
    }

    private static BigDecimal rate(int count, int total) {
        return total == 0 ? BigDecimal.ZERO.setScale(SCALE)
            : BigDecimal.valueOf(count).divide(BigDecimal.valueOf(total), SCALE, RoundingMode.HALF_UP);
    }
}
