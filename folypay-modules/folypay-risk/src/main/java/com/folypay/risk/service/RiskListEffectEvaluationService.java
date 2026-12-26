package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskListHitFact;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 名单效果验证：计算坏账率与 Lift、误杀率、净收益、PSI 和分月 Lift，
 * 支持申请时点回溯过滤，并禁止向第三方传输还款/逾期等结果标签。
 */
@Service
public class RiskListEffectEvaluationService {

    private static final BigDecimal ZERO_RATE = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    private static final List<String> FORBIDDEN_LABEL_TOKENS = List.of(
        "repay", "overdue", "dpd", "label", "goodbad", "good_bad", "default", "performance",
        "outcome", "badflag", "bad_flag", "yflag", "y_flag");

    /**
     * 评估名单效果；未成熟、灰样、失效时点或时点穿越样本均不进入成熟分母。
     */
    public ListEffectMetrics evaluate(List<ListEffectSample> samples, LocalDateTime asOf) {
        if (asOf == null) {
            throw new ServiceException("名单效果评估缺少时点");
        }
        List<ListEffectSample> rows = samples == null ? List.of() : samples;
        int excluded = 0;
        int hitMature = 0;
        int nonHitMature = 0;
        int hitBad = 0;
        int nonHitBad = 0;
        int hitGood = 0;
        BigDecimal avoidedLoss = BigDecimal.ZERO;
        BigDecimal lostRevenue = BigDecimal.ZERO;
        BigDecimal queryCost = BigDecimal.ZERO;
        Map<String, List<ListEffectSample>> byMonth = new TreeMap<>();
        for (ListEffectSample sample : rows) {
            if (sample == null || !usable(sample, asOf)) {
                excluded++;
                continue;
            }
            byMonth.computeIfAbsent(StringUtils.blankToDefault(sample.month(), ""), ignored -> new ArrayList<>())
                .add(sample);
            boolean bad = "BAD".equalsIgnoreCase(sample.goodBadFlag());
            if (sample.hit()) {
                hitMature++;
                if (sample.queryCost() != null) {
                    queryCost = queryCost.add(sample.queryCost());
                }
                if (bad) {
                    hitBad++;
                    if (sample.expectedLoss() != null) {
                        avoidedLoss = avoidedLoss.add(sample.expectedLoss());
                    }
                } else {
                    hitGood++;
                    if (sample.revenue() != null) {
                        lostRevenue = lostRevenue.add(sample.revenue());
                    }
                }
            } else {
                nonHitMature++;
                if (bad) {
                    nonHitBad++;
                }
            }
        }
        BigDecimal hitBadRate = rate(hitBad, hitMature);
        BigDecimal nonHitBadRate = rate(nonHitBad, nonHitMature);
        BigDecimal lift = lift(hitBad, hitMature, nonHitBad, nonHitMature);
        BigDecimal falsePositiveRate = rate(hitGood, hitMature);
        BigDecimal netBenefit = avoidedLoss.subtract(lostRevenue).subtract(queryCost);
        List<MonthlyLift> monthly = new ArrayList<>();
        for (Map.Entry<String, List<ListEffectSample>> entry : byMonth.entrySet()) {
            int mHit = 0;
            int mNonHit = 0;
            int mHitBad = 0;
            int mNonHitBad = 0;
            for (ListEffectSample sample : entry.getValue()) {
                boolean bad = "BAD".equalsIgnoreCase(sample.goodBadFlag());
                if (sample.hit()) {
                    mHit++;
                    if (bad) {
                        mHitBad++;
                    }
                } else {
                    mNonHit++;
                    if (bad) {
                        mNonHitBad++;
                    }
                }
            }
            monthly.add(new MonthlyLift(entry.getKey(), mHit, mNonHit, rate(mHitBad, mHit), rate(mNonHitBad, mNonHit),
                lift(mHitBad, mHit, mNonHitBad, mNonHit)));
        }
        return new ListEffectMetrics(rows.size(), excluded, hitMature + nonHitMature, hitMature, nonHitMature,
            hitBadRate, nonHitBadRate, lift, falsePositiveRate, avoidedLoss.setScale(4, RoundingMode.HALF_UP),
            lostRevenue.setScale(4, RoundingMode.HALF_UP), queryCost.setScale(4, RoundingMode.HALF_UP),
            netBenefit.setScale(4, RoundingMode.HALF_UP), monthly);
    }

    /**
     * 按申请时点回溯过滤命中事实，命中或可用时间晚于申请时点的记录不得用于该申请评估。
     */
    public List<RiskListHitFact> filterPointInTime(List<RiskListHitFact> hits, LocalDateTime applicationTime) {
        if (applicationTime == null) {
            throw new ServiceException("第三方回溯评估缺少申请时点");
        }
        if (hits == null || hits.isEmpty()) {
            return List.of();
        }
        List<RiskListHitFact> result = new ArrayList<>();
        for (RiskListHitFact hit : hits) {
            if (hit == null || hit.getHitTime() == null || hit.getHitTime().isAfter(applicationTime)) {
                continue;
            }
            if (hit.getAvailableTime() != null && hit.getAvailableTime().isAfter(applicationTime)) {
                continue;
            }
            result.add(hit);
        }
        return result;
    }

    /**
     * 计算群体稳定性指数 PSI，输入为期望与实际分布占比(任意同尺度)，按比例归一化并平滑。
     */
    public BigDecimal populationStabilityIndex(List<BigDecimal> expected, List<BigDecimal> actual) {
        if (expected == null || actual == null || expected.isEmpty() || expected.size() != actual.size()) {
            throw new ServiceException("PSI 期望与实际分箱必须等长且非空");
        }
        BigDecimal expectedSum = expected.stream().filter(java.util.Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal actualSum = actual.stream().filter(java.util.Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (expectedSum.signum() <= 0 || actualSum.signum() <= 0) {
            throw new ServiceException("PSI 分布总和必须大于 0");
        }
        double epsilon = 0.0001D;
        double psi = 0D;
        for (int index = 0; index < expected.size(); index++) {
            double expectedRatio = expected.get(index) == null ? 0D
                : expected.get(index).doubleValue() / expectedSum.doubleValue();
            double actualRatio = actual.get(index) == null ? 0D
                : actual.get(index).doubleValue() / actualSum.doubleValue();
            double e = Math.max(expectedRatio, epsilon);
            double a = Math.max(actualRatio, epsilon);
            psi += (a - e) * Math.log(a / e);
        }
        return BigDecimal.valueOf(Math.max(0D, psi)).setScale(6, RoundingMode.HALF_UP);
    }

    /**
     * 第三方名单回溯/联合评估请求防泄漏校验：禁止携带还款、逾期、DPD 与好坏标签等结果字段。
     */
    public void assertNoResultLabels(Map<String, Object> payload) {
        assertNoResultLabels(payload, "payload");
    }

    private void assertNoResultLabels(Object value, String path) {
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = StringUtils.blankToDefault(String.valueOf(entry.getKey()), "");
                String normalized = key.toLowerCase(Locale.ROOT);
                for (String token : FORBIDDEN_LABEL_TOKENS) {
                    if (normalized.contains(token)) {
                        throw new ServiceException("第三方回溯禁止传输结果标签字段: " + path + "." + key);
                    }
                }
                assertNoResultLabels(entry.getValue(), path + "." + key);
            }
        } else if (value instanceof List<?> list) {
            for (int index = 0; index < list.size(); index++) {
                assertNoResultLabels(list.get(index), path + "[" + index + "]");
            }
        }
    }

    private boolean usable(ListEffectSample sample, LocalDateTime asOf) {
        if (!sample.pointInTimeValid() || !sample.mature() || sample.observationTime() == null
            || sample.observationTime().isAfter(asOf)) {
            return false;
        }
        String flag = StringUtils.blankToDefault(sample.goodBadFlag(), "").toUpperCase(Locale.ROOT);
        return Set.of("GOOD", "BAD").contains(flag);
    }

    private BigDecimal rate(int numerator, int denominator) {
        if (denominator <= 0) {
            return ZERO_RATE;
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private BigDecimal lift(int hitBad, int hitMature, int nonHitBad, int nonHitMature) {
        if (hitMature <= 0 || nonHitMature <= 0) {
            return ZERO_RATE;
        }
        if (nonHitBad == 0) {
            return hitBad == 0 ? ZERO_RATE : new BigDecimal("99.0000");
        }
        return BigDecimal.valueOf((long) hitBad * nonHitMature)
            .divide(BigDecimal.valueOf((long) hitMature * nonHitBad), 4, RoundingMode.HALF_UP);
    }
}
