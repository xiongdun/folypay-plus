package com.folypay.risk.core.model;

import com.folypay.common.core.exception.ServiceException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 只基于给定历史窗口计算 PSI、输入缺失率和真实成熟标签效果，不把拒绝推断混入评价。
 */
@Component
public class ModelMonitoringCalculator {

    private static final BigDecimal MIN_PROPORTION = new BigDecimal("0.000001");

    /** 计算分布、质量及成熟效果，并为越界项生成告警和评估任务标记。 */
    public ModelMonitoringReport calculate(ModelMonitoringWindow window) {
        validateWindow(window);
        BigDecimal psi = decimal(psi(window.baselineScores(), window.currentObservations().stream()
            .map(ModelPerformanceObservation::score).filter(Objects::nonNull).toList()));
        long missing = window.currentObservations().stream().filter(ModelPerformanceObservation::missingInput).count();
        BigDecimal missingRate = decimal(BigDecimal.valueOf(missing)
            .divide(BigDecimal.valueOf(window.currentObservations().size()), 10, RoundingMode.HALF_UP));
        List<ModelPerformanceObservation> mature = window.currentObservations().stream()
            .filter(this::isMatureRealLabel).toList();
        long bad = mature.stream().filter(item -> "BAD".equals(item.labelType())).count();
        long good = mature.size() - bad;
        BigDecimal badRate = mature.isEmpty() ? null : decimal(BigDecimal.valueOf(bad)
            .divide(BigDecimal.valueOf(mature.size()), 10, RoundingMode.HALF_UP));
        BigDecimal auc = bad > 0 && good > 0 ? decimal(auc(mature, bad, good)) : null;
        BigDecimal ks = bad > 0 && good > 0 ? decimal(ks(mature, bad, good)) : null;
        BigDecimal calibration = calibration(mature, badRate);

        List<String> alerts = new ArrayList<>();
        if (psi.compareTo(window.maxPsi()) > 0) {
            alerts.add("SCORE_PSI_EXCEEDED");
        }
        if (missingRate.compareTo(window.maxMissingRate()) > 0) {
            alerts.add("INPUT_MISSING_RATE_EXCEEDED");
        }
        if (mature.isEmpty() || bad == 0 || good == 0) {
            alerts.add("MATURE_SAMPLE_INSUFFICIENT");
        }
        if (auc == null || auc.compareTo(window.minAuc()) < 0) {
            alerts.add("MATURE_AUC_BELOW_GATE");
        }
        if (ks == null || ks.compareTo(window.minKs()) < 0) {
            alerts.add("MATURE_KS_BELOW_GATE");
        }
        if (calibration == null || calibration.compareTo(window.maxCalibrationError()) > 0) {
            alerts.add("MATURE_CALIBRATION_EXCEEDED");
        }
        return new ModelMonitoringReport(window.modelVersionId(), psi, missingRate, mature.size(), badRate,
            auc, ks, calibration, List.copyOf(alerts), !alerts.isEmpty());
    }

    private boolean isMatureRealLabel(ModelPerformanceObservation observation) {
        return observation != null && observation.score() != null && "MATURE".equals(observation.labelStatus())
            && ("GOOD".equals(observation.labelType()) || "BAD".equals(observation.labelType()))
            && !observation.rejectInference();
    }

    private BigDecimal calibration(List<ModelPerformanceObservation> mature, BigDecimal badRate) {
        if (mature.isEmpty()) {
            return null;
        }
        BigDecimal predicted = BigDecimal.ZERO;
        for (ModelPerformanceObservation observation : mature) {
            BigDecimal probability = observation.predictedBadProbability();
            if (probability == null || probability.compareTo(BigDecimal.ZERO) < 0
                || probability.compareTo(BigDecimal.ONE) > 0) {
                return null;
            }
            predicted = predicted.add(probability);
        }
        BigDecimal mean = predicted.divide(BigDecimal.valueOf(mature.size()), 10, RoundingMode.HALF_UP);
        return decimal(badRate.subtract(mean).abs());
    }

    private BigDecimal auc(List<ModelPerformanceObservation> mature, long badCount, long goodCount) {
        List<ModelPerformanceObservation> sorted = mature.stream()
            .sorted(Comparator.comparing(ModelPerformanceObservation::score)).toList();
        double badRankSum = 0;
        int index = 0;
        while (index < sorted.size()) {
            int end = index + 1;
            while (end < sorted.size() && sorted.get(index).score().compareTo(sorted.get(end).score()) == 0) {
                end++;
            }
            double averageRank = (index + 1.0 + end) / 2.0;
            for (int current = index; current < end; current++) {
                if ("BAD".equals(sorted.get(current).labelType())) {
                    badRankSum += averageRank;
                }
            }
            index = end;
        }
        return BigDecimal.valueOf((badRankSum - badCount * (badCount + 1.0) / 2.0) / (badCount * (double) goodCount));
    }

    private BigDecimal ks(List<ModelPerformanceObservation> mature, long badCount, long goodCount) {
        List<ModelPerformanceObservation> sorted = mature.stream()
            .sorted(Comparator.comparing(ModelPerformanceObservation::score)).toList();
        double cumulativeBad = 0;
        double cumulativeGood = 0;
        double maximum = 0;
        int index = 0;
        while (index < sorted.size()) {
            int end = index + 1;
            while (end < sorted.size() && sorted.get(index).score().compareTo(sorted.get(end).score()) == 0) {
                end++;
            }
            for (int current = index; current < end; current++) {
                if ("BAD".equals(sorted.get(current).labelType())) {
                    cumulativeBad += 1.0 / badCount;
                } else {
                    cumulativeGood += 1.0 / goodCount;
                }
            }
            maximum = Math.max(maximum, Math.abs(cumulativeBad - cumulativeGood));
            index = end;
        }
        return BigDecimal.valueOf(maximum);
    }

    private BigDecimal psi(List<BigDecimal> baseline, List<BigDecimal> current) {
        if (current.isEmpty()) {
            throw new ServiceException("当前窗口没有可监控评分");
        }
        List<BigDecimal> sorted = baseline.stream().sorted().toList();
        int binCount = Math.min(10, sorted.size());
        List<BigDecimal> edges = new ArrayList<>();
        for (int bin = 1; bin < binCount; bin++) {
            BigDecimal edge = sorted.get(bin * sorted.size() / binCount - 1);
            if (edges.isEmpty() || edge.compareTo(edges.getLast()) > 0) {
                edges.add(edge);
            }
        }
        long[] baselineCounts = counts(baseline, edges);
        long[] currentCounts = counts(current, edges);
        BigDecimal result = BigDecimal.ZERO;
        for (int index = 0; index < baselineCounts.length; index++) {
            BigDecimal expected = proportion(baselineCounts[index], baseline.size());
            BigDecimal actual = proportion(currentCounts[index], current.size());
            BigDecimal difference = actual.subtract(expected);
            double ratio = actual.divide(expected, 10, RoundingMode.HALF_UP).doubleValue();
            result = result.add(difference.multiply(BigDecimal.valueOf(Math.log(ratio))));
        }
        return result.abs();
    }

    private long[] counts(List<BigDecimal> values, List<BigDecimal> edges) {
        long[] counts = new long[edges.size() + 1];
        for (BigDecimal value : values) {
            int bin = 0;
            while (bin < edges.size() && value.compareTo(edges.get(bin)) > 0) {
                bin++;
            }
            counts[bin]++;
        }
        return counts;
    }

    private BigDecimal proportion(long count, int total) {
        BigDecimal proportion = BigDecimal.valueOf(count)
            .divide(BigDecimal.valueOf(total), 10, RoundingMode.HALF_UP);
        return proportion.max(MIN_PROPORTION);
    }

    private BigDecimal decimal(BigDecimal value) {
        return value.setScale(6, RoundingMode.HALF_UP);
    }

    private void validateWindow(ModelMonitoringWindow window) {
        if (window == null || window.modelVersionId() == null) {
            throw new ServiceException("模型监控窗口和模型版本ID不能为空");
        }
        if (window.baselineScores().isEmpty() || window.baselineScores().stream().anyMatch(Objects::isNull)
            || window.currentObservations().isEmpty() || window.currentObservations().stream().anyMatch(Objects::isNull)) {
            throw new ServiceException("基线评分和当前观察记录不能为空");
        }
        requireNonNegative(window.maxPsi(), "maxPsi");
        requireNonNegative(window.maxMissingRate(), "maxMissingRate");
        requireNonNegative(window.minAuc(), "minAuc");
        requireNonNegative(window.minKs(), "minKs");
        requireNonNegative(window.maxCalibrationError(), "maxCalibrationError");
    }

    private void requireNonNegative(BigDecimal value, String name) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("模型监控门禁必须大于等于0: " + name);
        }
    }
}
