package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.config.properties.RiskOperationsProperties;
import com.folypay.risk.domain.RiskCollectionOutcome;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.bo.AssetQualityQueryBo;
import com.folypay.risk.domain.vo.AssetQualityDashboardVo;
import com.folypay.risk.domain.vo.AssetQualityMetricVo;
import com.folypay.risk.domain.vo.AssetQualityVersionVo;
import com.folypay.risk.domain.vo.MobMigrationVo;
import com.folypay.risk.domain.vo.VintagePointVo;
import com.folypay.risk.mapper.RiskCollectionOutcomeMapper;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * 资产质量指标：按决策产生时间与产品计算 FPD7/30/60、逾期率、Ever DPD、Vintage、MOB 迁徙与催收回收率，
 * 明确区分成熟/未成熟样本，并关联决策时生效的策略、规则、变量集与模型版本。
 */
@Service
@RequiredArgsConstructor
public class AssetQualityMetricsService {

    private static final int[] FPD_HORIZONS = {7, 30, 60};
    private static final Set<String> OVERDUE_CODES = Set.of("OVERDUE", "DPD30", "EVER_DPD", "MAX_DPD", "DPD");

    private final RiskDecisionMapper decisionMapper;
    private final RiskSampleMapper sampleMapper;
    private final RiskSampleLabelMapper labelMapper;
    private final RiskDecisionModelMapper decisionModelMapper;
    private final RiskCollectionOutcomeMapper outcomeMapper;
    private final RiskOperationsProperties properties;

    public AssetQualityDashboardVo query(AssetQualityQueryBo bo) {
        AssetQualityQueryBo query = bo == null ? new AssetQualityQueryBo() : bo;
        LocalDateTime asOf = query.getAsOfTime() == null ? LocalDateTime.now() : query.getAsOfTime();
        LocalDateTime from = query.getFromDecisionTime() == null ? asOf.minusDays(defaultWindowDays()) : query.getFromDecisionTime();
        if (!from.isBefore(asOf)) {
            from = asOf.minusDays(defaultWindowDays());
        }
        Map<Long, RiskDecision> decisions = decisions(query, from, asOf);
        List<RiskSample> samples = sampleMapper.selectList(Wrappers.<RiskSample>lambdaQuery()
            .orderByAsc(RiskSample::getSampleId));
        Map<Long, List<RiskSampleLabel>> labelsBySample = labelsBySample();
        Map<Long, String> modelsByDecision = modelsByDecision();
        List<RiskSample> scoped = new ArrayList<>();
        if (samples != null) {
            for (RiskSample sample : samples) {
                RiskDecision decision = sample.getDecisionId() == null ? null : decisions.get(sample.getDecisionId());
                if (decision == null && query.getProductId() != null) {
                    continue;
                }
                if (query.getProductId() != null && !query.getProductId().equals(decision.getProductId())) {
                    continue;
                }
                if (StringUtils.isNotBlank(query.getStrategyVersion())
                    && (decision == null || !query.getStrategyVersion().equals(decision.getStrategyVersion()))) {
                    continue;
                }
                scoped.add(sample);
            }
        }
        AssetQualityDashboardVo vo = new AssetQualityDashboardVo();
        vo.setAsOfTime(asOf);
        vo.setTotalSamples(scoped.size());
        long maturedOverall = scoped.stream().filter(s -> maturedOverall(s, asOf)).count();
        vo.setMaturedSamples(maturedOverall);
        vo.setImmatureSamples(scoped.size() - maturedOverall);
        vo.setMetrics(metrics(scoped, labelsBySample, asOf));
        vo.setVersions(versionGroups(scoped, decisions, labelsBySample, modelsByDecision, asOf, query));
        vo.setVintage(vintage(scoped, labelsBySample, asOf));
        vo.setMobMigration(mobMigration(scoped, labelsBySample, asOf));
        vo.setCollectionRecoveryRate(collectionRecoveryRate(scoped, decisions, query, asOf));
        return vo;
    }

    private Map<Long, RiskDecision> decisions(AssetQualityQueryBo query, LocalDateTime from, LocalDateTime asOf) {
        List<RiskDecision> decisions = decisionMapper.selectList(Wrappers.<RiskDecision>lambdaQuery()
            .orderByAsc(RiskDecision::getDecisionId));
        Map<Long, RiskDecision> result = new LinkedHashMap<>();
        if (decisions == null) {
            return result;
        }
        for (RiskDecision decision : decisions) {
            if (decision == null) {
                continue;
            }
            LocalDateTime time = decision.getDecisionTime() != null ? decision.getDecisionTime() : decision.getRequestTime();
            if (time == null || time.isBefore(from) || time.isAfter(asOf)) {
                continue;
            }
            if (query.getProductId() != null && !query.getProductId().equals(decision.getProductId())) {
                continue;
            }
            if (StringUtils.isNotBlank(query.getStrategyVersion())
                && !query.getStrategyVersion().equals(decision.getStrategyVersion())) {
                continue;
            }
            result.put(decision.getDecisionId(), decision);
        }
        return result;
    }

    private Map<Long, List<RiskSampleLabel>> labelsBySample() {
        List<RiskSampleLabel> labels = labelMapper.selectList(Wrappers.<RiskSampleLabel>lambdaQuery()
            .orderByAsc(RiskSampleLabel::getLabelVersion)
            .orderByAsc(RiskSampleLabel::getLabelId));
        Map<Long, List<RiskSampleLabel>> result = new HashMap<>();
        if (labels != null) {
            for (RiskSampleLabel label : labels) {
                if (label != null && label.getSampleId() != null) {
                    result.computeIfAbsent(label.getSampleId(), ignored -> new ArrayList<>()).add(label);
                }
            }
        }
        return result;
    }

    private Map<Long, String> modelsByDecision() {
        List<RiskDecisionModel> models = decisionModelMapper.selectList(Wrappers.<RiskDecisionModel>lambdaQuery()
            .orderByAsc(RiskDecisionModel::getDecisionModelId));
        Map<Long, List<String>> grouped = new HashMap<>();
        if (models != null) {
            for (RiskDecisionModel model : models) {
                if (model == null || model.getDecisionId() == null) {
                    continue;
                }
                String value = StringUtils.blankToDefault(model.getModelCode(), "MODEL") + ":"
                    + StringUtils.blankToDefault(model.getModelVersion(), "");
                grouped.computeIfAbsent(model.getDecisionId(), ignored -> new ArrayList<>()).add(value);
            }
        }
        Map<Long, String> result = new HashMap<>();
        grouped.forEach((decisionId, values) -> result.put(decisionId,
            values.stream().distinct().sorted().collect(Collectors.joining(","))));
        return result;
    }

    private List<AssetQualityMetricVo> metrics(List<RiskSample> samples,
                                               Map<Long, List<RiskSampleLabel>> labelsBySample,
                                               LocalDateTime asOf) {
        List<AssetQualityMetricVo> metrics = new ArrayList<>();
        for (int horizon : FPD_HORIZONS) {
            List<RiskSample> matured = samples.stream().filter(s -> maturedForHorizon(s, horizon, asOf)).toList();
            long bad = matured.stream().filter(s -> badForFpd(s, labelsBySample, horizon)).count();
            metrics.add(metric("FPD" + horizon, horizon, samples.size(), matured.size(), bad, BigDecimal.ZERO));
        }
        List<RiskSample> matured = samples.stream().filter(s -> maturedOverall(s, asOf)).toList();
        long overdue = matured.stream().filter(s -> overdue(s, labelsBySample)).count();
        metrics.add(metric("OVERDUE", 30, samples.size(), matured.size(), overdue, BigDecimal.ZERO));
        BigDecimal maxDpd = matured.stream().map(s -> everDpdValue(s, labelsBySample))
            .filter(Objects::nonNull).max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        long everDpd = matured.stream().filter(s -> {
            BigDecimal value = everDpdValue(s, labelsBySample);
            return value != null && value.compareTo(BigDecimal.ZERO) > 0;
        }).count();
        metrics.add(metric("EVER_DPD", 30, samples.size(), matured.size(), everDpd, maxDpd));
        return metrics;
    }

    private AssetQualityMetricVo metric(String code, int horizon, long total, long matured, long bad,
                                        BigDecimal average) {
        AssetQualityMetricVo vo = new AssetQualityMetricVo();
        vo.setMetricCode(code);
        vo.setHorizonDays(horizon);
        vo.setTotalSamples(total);
        vo.setMaturedSamples(matured);
        vo.setImmatureSamples(Math.max(0, total - matured));
        vo.setBadSamples(bad);
        vo.setRate(rate(bad, matured));
        vo.setAverageValue(average.setScale(2, RoundingMode.HALF_UP));
        return vo;
    }

    private List<AssetQualityVersionVo> versionGroups(List<RiskSample> samples, Map<Long, RiskDecision> decisions,
                                                       Map<Long, List<RiskSampleLabel>> labelsBySample,
                                                       Map<Long, String> modelsByDecision, LocalDateTime asOf,
                                                       AssetQualityQueryBo query) {
        Map<String, List<RiskSample>> groups = new TreeMap<>();
        for (RiskSample sample : samples) {
            RiskDecision decision = sample.getDecisionId() == null ? null : decisions.get(sample.getDecisionId());
            String key = (decision == null ? 0L : decision.getProductId()) + "|"
                + (decision == null ? "" : StringUtils.blankToDefault(decision.getStrategyVersion(), "")) + "|"
                + (decision == null ? "" : StringUtils.blankToDefault(decision.getRuleArtifactHash(), "")) + "|"
                + (decision == null ? "" : StringUtils.blankToDefault(decision.getVariableSetVersion(), ""));
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(sample);
        }
        List<AssetQualityVersionVo> result = new ArrayList<>();
        Map<String, BigDecimal> recoveryByStrategy = recoveryByStrategy(asOf);
        for (Map.Entry<String, List<RiskSample>> entry : groups.entrySet()) {
            List<RiskSample> groupSamples = entry.getValue();
            RiskDecision decision = groupSamples.getFirst().getDecisionId() == null ? null
                : decisions.get(groupSamples.getFirst().getDecisionId());
            AssetQualityVersionVo vo = new AssetQualityVersionVo();
            vo.setProductId(decision == null ? null : decision.getProductId());
            vo.setStrategyVersion(decision == null ? "" : decision.getStrategyVersion());
            vo.setRuleArtifactHash(decision == null ? "" : decision.getRuleArtifactHash());
            vo.setVariableSetVersion(decision == null ? "" : decision.getVariableSetVersion());
            String modelVersions = groupSamples.stream()
                .map(s -> s.getDecisionId() == null ? "" : modelsByDecision.getOrDefault(s.getDecisionId(), ""))
                .filter(StringUtils::isNotBlank).flatMap(value -> java.util.Arrays.stream(value.split(",")))
                .distinct().sorted().collect(Collectors.joining(","));
            vo.setModelVersions(modelVersions);
            vo.setTotalSamples(groupSamples.size());
            long matured = groupSamples.stream().filter(s -> maturedOverall(s, asOf)).count();
            vo.setMaturedSamples(matured);
            vo.setImmatureSamples(groupSamples.size() - matured);
            vo.setFpd7Rate(fpdRate(groupSamples, labelsBySample, 7, asOf));
            vo.setFpd30Rate(fpdRate(groupSamples, labelsBySample, 30, asOf));
            vo.setFpd60Rate(fpdRate(groupSamples, labelsBySample, 60, asOf));
            long overdue = groupSamples.stream().filter(s -> maturedOverall(s, asOf) && overdue(s, labelsBySample)).count();
            vo.setOverdueRate(rate(overdue, matured));
            long everDpd = groupSamples.stream().filter(s -> maturedOverall(s, asOf)).filter(s -> {
                BigDecimal value = everDpdValue(s, labelsBySample);
                return value != null && value.compareTo(BigDecimal.ZERO) > 0;
            }).count();
            vo.setEverDpdRate(rate(everDpd, matured));
            vo.setCollectionRecoveryRate(recoveryByStrategy.getOrDefault(vo.getStrategyVersion(),
                BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)));
            result.add(vo);
        }
        return result;
    }

    private List<VintagePointVo> vintage(List<RiskSample> samples, Map<Long, List<RiskSampleLabel>> labelsBySample,
                                         LocalDateTime asOf) {
        Map<String, List<RiskSample>> groups = new TreeMap<>();
        for (RiskSample sample : samples) {
            if (!maturedOverall(sample, asOf)) {
                continue;
            }
            LocalDateTime start = performanceStart(sample);
            if (start == null) {
                continue;
            }
            int mob = mob(start, asOf);
            String key = YearMonth.from(start).toString() + "|" + mob;
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(sample);
        }
        List<VintagePointVo> result = new ArrayList<>();
        for (Map.Entry<String, List<RiskSample>> entry : groups.entrySet()) {
            List<RiskSample> groupSamples = entry.getValue();
            VintagePointVo vo = new VintagePointVo();
            String[] parts = entry.getKey().split("\\|");
            vo.setCohortMonth(parts[0]);
            vo.setMob(Integer.parseInt(parts[1]));
            vo.setMaturedSamples(groupSamples.size());
            long bad = groupSamples.stream().filter(s -> overdue(s, labelsBySample)
                || badForFpd(s, labelsBySample, 30)).count();
            vo.setBadSamples(bad);
            vo.setBadRate(rate(bad, groupSamples.size()));
            result.add(vo);
        }
        result.sort(Comparator.comparing(VintagePointVo::getCohortMonth).thenComparing(VintagePointVo::getMob));
        return result;
    }

    private List<MobMigrationVo> mobMigration(List<RiskSample> samples,
                                              Map<Long, List<RiskSampleLabel>> labelsBySample,
                                              LocalDateTime asOf) {
        Map<Integer, List<RiskSample>> groups = new TreeMap<>();
        for (RiskSample sample : samples) {
            if (!maturedOverall(sample, asOf)) {
                continue;
            }
            LocalDateTime start = performanceStart(sample);
            if (start == null) {
                continue;
            }
            groups.computeIfAbsent(mob(start, asOf), ignored -> new ArrayList<>()).add(sample);
        }
        List<MobMigrationVo> result = new ArrayList<>();
        BigDecimal previousRate = BigDecimal.ZERO;
        for (Map.Entry<Integer, List<RiskSample>> entry : groups.entrySet()) {
            List<RiskSample> groupSamples = entry.getValue();
            MobMigrationVo vo = new MobMigrationVo();
            vo.setMob(entry.getKey());
            vo.setMaturedSamples(groupSamples.size());
            long overdue = groupSamples.stream().filter(s -> overdue(s, labelsBySample)).count();
            vo.setOverdueSamples(overdue);
            vo.setOverdueRate(rate(overdue, groupSamples.size()));
            vo.setMigrationRate(vo.getOverdueRate().subtract(previousRate).setScale(4, RoundingMode.HALF_UP));
            previousRate = vo.getOverdueRate();
            result.add(vo);
        }
        return result;
    }

    private BigDecimal collectionRecoveryRate(List<RiskSample> samples, Map<Long, RiskDecision> decisions,
                                              AssetQualityQueryBo query, LocalDateTime asOf) {
        List<RiskCollectionOutcome> outcomes = outcomeMapper.selectList(Wrappers.<RiskCollectionOutcome>lambdaQuery()
            .orderByAsc(RiskCollectionOutcome::getOutcomeId));
        if (outcomes == null || outcomes.isEmpty()) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        BigDecimal recovered = BigDecimal.ZERO;
        BigDecimal overdue = BigDecimal.ZERO;
        for (RiskCollectionOutcome outcome : outcomes) {
            if (outcome == null || !outcomeMatured(outcome, asOf)) {
                continue;
            }
            if (StringUtils.isNotBlank(query.getStrategyVersion())
                && !query.getStrategyVersion().equals(outcome.getStrategyVersion())) {
                continue;
            }
            recovered = recovered.add(zero(outcome.getRecoveredAmount()));
            overdue = overdue.add(zero(outcome.getOverdueAmount()));
        }
        return overdue.signum() == 0 ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
            : recovered.divide(overdue, 4, RoundingMode.HALF_UP);
    }

    private Map<String, BigDecimal> recoveryByStrategy(LocalDateTime asOf) {
        List<RiskCollectionOutcome> outcomes = outcomeMapper.selectList(Wrappers.<RiskCollectionOutcome>lambdaQuery()
            .orderByAsc(RiskCollectionOutcome::getOutcomeId));
        Map<String, BigDecimal[]> totals = new HashMap<>();
        if (outcomes != null) {
            for (RiskCollectionOutcome outcome : outcomes) {
                if (outcome == null || !outcomeMatured(outcome, asOf)) {
                    continue;
                }
                String key = StringUtils.blankToDefault(outcome.getStrategyVersion(), "");
                BigDecimal[] values = totals.computeIfAbsent(key, ignored -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                values[0] = values[0].add(zero(outcome.getRecoveredAmount()));
                values[1] = values[1].add(zero(outcome.getOverdueAmount()));
            }
        }
        Map<String, BigDecimal> result = new HashMap<>();
        totals.forEach((key, values) -> result.put(key, values[1].signum() == 0
            ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
            : values[0].divide(values[1], 4, RoundingMode.HALF_UP)));
        return result;
    }

    private boolean outcomeMatured(RiskCollectionOutcome outcome, LocalDateTime asOf) {
        return "MATURED".equals(outcome.getMaturityStatus())
            || outcome.getObservationEndTime() != null && !asOf.isBefore(outcome.getObservationEndTime());
    }

    private boolean maturedOverall(RiskSample sample, LocalDateTime asOf) {
        LocalDateTime end = sample.getPerformanceEndTime();
        if (end != null) {
            return !asOf.isBefore(end);
        }
        LocalDateTime start = performanceStart(sample);
        return start != null && !asOf.isBefore(start.plusDays(60));
    }

    private boolean maturedForHorizon(RiskSample sample, int horizonDays, LocalDateTime asOf) {
        LocalDateTime start = performanceStart(sample);
        return start != null && !asOf.isBefore(start.plusDays(horizonDays));
    }

    private LocalDateTime performanceStart(RiskSample sample) {
        return sample.getPerformanceStartTime() != null ? sample.getPerformanceStartTime()
            : sample.getObservationTime();
    }

    private boolean badForFpd(RiskSample sample, Map<Long, List<RiskSampleLabel>> labelsBySample, int horizon) {
        RiskSampleLabel label = latestLabel(labelsBySample.get(sample.getSampleId()),
            Set.of("FPD" + horizon, "FPD_" + horizon));
        return label != null && badLabel(label);
    }

    private BigDecimal fpdRate(List<RiskSample> samples, Map<Long, List<RiskSampleLabel>> labelsBySample,
                               int horizon, LocalDateTime asOf) {
        List<RiskSample> matured = samples.stream().filter(s -> maturedForHorizon(s, horizon, asOf)).toList();
        long bad = matured.stream().filter(s -> badForFpd(s, labelsBySample, horizon)).count();
        return rate(bad, matured.size());
    }

    private boolean overdue(RiskSample sample, Map<Long, List<RiskSampleLabel>> labelsBySample) {
        RiskSampleLabel label = latestLabel(labelsBySample.get(sample.getSampleId()), OVERDUE_CODES);
        if (label == null) {
            return false;
        }
        return badLabel(label);
    }

    private BigDecimal everDpdValue(RiskSample sample, Map<Long, List<RiskSampleLabel>> labelsBySample) {
        List<RiskSampleLabel> labels = labelsBySample.get(sample.getSampleId());
        if (labels == null) {
            return null;
        }
        return labels.stream().filter(label -> label != null && label.getYCode() != null
                && OVERDUE_CODES.contains(label.getYCode().toUpperCase(Locale.ROOT)))
            .map(RiskSampleLabel::getNumericValue).filter(Objects::nonNull)
            .max(BigDecimal::compareTo).orElse(null);
    }

    private RiskSampleLabel latestLabel(List<RiskSampleLabel> labels, Set<String> codes) {
        if (labels == null) {
            return null;
        }
        RiskSampleLabel result = null;
        for (RiskSampleLabel label : labels) {
            if (label == null || label.getYCode() == null) {
                continue;
            }
            if (codes.contains(label.getYCode().trim().toUpperCase(Locale.ROOT))) {
                if (result == null || (label.getLabelVersion() != null && result.getLabelVersion() != null
                    && label.getLabelVersion() >= result.getLabelVersion())) {
                    result = label;
                }
            }
        }
        return result;
    }

    private boolean badLabel(RiskSampleLabel label) {
        if (label.getNumericValue() != null && label.getNumericValue().compareTo(BigDecimal.ZERO) > 0) {
            return true;
        }
        String value = StringUtils.blankToDefault(label.getLabelValue(), "").trim().toUpperCase(Locale.ROOT);
        return "1".equals(value) || "Y".equals(value) || "BAD".equals(value) || "OVERDUE".equals(value);
    }

    private int mob(LocalDateTime start, LocalDateTime asOf) {
        long months = ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(asOf));
        return (int) Math.max(0, months);
    }

    private int defaultWindowDays() {
        return properties == null ? 180 : Math.max(1, properties.getDefaultWindowDays() * 30);
    }

    private BigDecimal zero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }
}
