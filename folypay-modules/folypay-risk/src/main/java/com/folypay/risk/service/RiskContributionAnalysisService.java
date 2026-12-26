package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.config.properties.RiskOperationsProperties;
import com.folypay.risk.core.model.ModelMonitoringCalculator;
import com.folypay.risk.core.model.ModelMonitoringReport;
import com.folypay.risk.core.model.ModelMonitoringWindow;
import com.folypay.risk.core.model.ModelPerformanceObservation;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.RiskListHitFact;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.bo.ContributionAnalysisQueryBo;
import com.folypay.risk.domain.vo.ListContributionVo;
import com.folypay.risk.domain.vo.ModelContributionVo;
import com.folypay.risk.domain.vo.RiskContributionAnalysisVo;
import com.folypay.risk.domain.vo.RuleContributionVo;
import com.folypay.risk.domain.vo.VariableContributionVo;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskDecisionRuleHitMapper;
import com.folypay.risk.mapper.RiskListHitFactMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/** 规则、名单、模型、变量贡献分析与规则重叠/冗余识别。 */
@Service
@RequiredArgsConstructor
public class RiskContributionAnalysisService {

    private final RiskDecisionMapper decisionMapper;
    private final RiskDecisionRuleHitMapper ruleHitMapper;
    private final RiskDecisionModelMapper decisionModelMapper;
    private final RiskListHitFactMapper listHitFactMapper;
    private final RiskSampleMapper sampleMapper;
    private final RiskSampleLabelMapper labelMapper;
    private final JsonMapper jsonMapper;
    private final RiskOperationsProperties properties;
    private final ModelMonitoringCalculator monitoringCalculator = new ModelMonitoringCalculator();

    public RiskContributionAnalysisVo analyze(ContributionAnalysisQueryBo bo) {
        ContributionAnalysisQueryBo query = bo == null ? new ContributionAnalysisQueryBo() : bo;
        LocalDateTime asOf = query.getAsOfTime() == null ? LocalDateTime.now() : query.getAsOfTime();
        int windowDays = properties == null ? 7 : Math.max(1, properties.getDefaultWindowDays());
        LocalDateTime to = query.getToDecisionTime() == null ? asOf : query.getToDecisionTime();
        LocalDateTime from = query.getFromDecisionTime() == null ? to.minusDays(windowDays) : query.getFromDecisionTime();
        LocalDateTime baselineFrom = from.minus(Duration.between(from, to));
        List<RiskDecision> allDecisions = decisionMapper.selectList(Wrappers.<RiskDecision>lambdaQuery()
            .orderByAsc(RiskDecision::getDecisionId));
        List<RiskDecision> scoped = new ArrayList<>();
        List<RiskDecision> baseline = new ArrayList<>();
        if (allDecisions != null) {
            for (RiskDecision decision : allDecisions) {
                if (decision == null || !matchesDimensions(decision, query)) {
                    continue;
                }
                LocalDateTime time = time(decision);
                if (time == null) {
                    continue;
                }
                if (!time.isBefore(from) && !time.isAfter(to)) {
                    scoped.add(decision);
                } else if (!time.isBefore(baselineFrom) && time.isBefore(from)) {
                    baseline.add(decision);
                }
            }
        }
        Map<Long, RiskDecision> scopedById = new LinkedHashMap<>();
        scoped.forEach(d -> scopedById.put(d.getDecisionId(), d));
        ScenarioData scenario = scenarioData(scopedById, asOf);

        RiskContributionAnalysisVo vo = new RiskContributionAnalysisVo();
        vo.setDecisionCount(scoped.size());
        vo.setRules(rules(scopedById, scenario, vo.getConflictHints()));
        vo.setLists(lists(query, scopedById, scenario));
        vo.setModels(models(scopedById, baseline, scenario, asOf));
        vo.setVariables(variables(scopedById));
        return vo;
    }

    private boolean matchesDimensions(RiskDecision decision, ContributionAnalysisQueryBo query) {
        return (query.getProductId() == null || query.getProductId().equals(decision.getProductId()))
            && (StringUtils.isBlank(query.getStrategyVersion())
            || query.getStrategyVersion().trim().equals(decision.getStrategyVersion()));
    }

    private LocalDateTime time(RiskDecision decision) {
        return decision.getDecisionTime() != null ? decision.getDecisionTime() : decision.getRequestTime();
    }

    private ScenarioData scenarioData(Map<Long, RiskDecision> scoped, LocalDateTime asOf) {
        List<RiskSample> samples = sampleMapper.selectList(Wrappers.<RiskSample>lambdaQuery()
            .orderByAsc(RiskSample::getSampleId));
        Map<Long, List<RiskSample>> samplesByDecision = new HashMap<>();
        if (samples != null) {
            for (RiskSample sample : samples) {
                if (sample != null && sample.getDecisionId() != null) {
                    samplesByDecision.computeIfAbsent(sample.getDecisionId(), ignored -> new ArrayList<>()).add(sample);
                }
            }
        }
        List<RiskSampleLabel> labels = labelMapper.selectList(Wrappers.<RiskSampleLabel>lambdaQuery()
            .orderByAsc(RiskSampleLabel::getLabelVersion));
        Map<Long, List<RiskSampleLabel>> labelsBySample = new HashMap<>();
        if (labels != null) {
            for (RiskSampleLabel label : labels) {
                if (label != null && label.getSampleId() != null) {
                    labelsBySample.computeIfAbsent(label.getSampleId(), ignored -> new ArrayList<>()).add(label);
                }
            }
        }
        Map<Long, Boolean> matureBad = new HashMap<>();
        Map<Long, Boolean> hasMature = new HashMap<>();
        for (Long decisionId : scoped.keySet()) {
            List<RiskSample> decisionSamples = samplesByDecision.getOrDefault(decisionId, List.of());
            boolean mature = false;
            boolean bad = false;
            for (RiskSample sample : decisionSamples) {
                for (RiskSampleLabel label : labelsBySample.getOrDefault(sample.getSampleId(), List.of())) {
                    if (!isMatureLabel(label, sample, asOf)) {
                        continue;
                    }
                    mature = true;
                    if (isBadLabel(label)) {
                        bad = true;
                    }
                }
            }
            hasMature.put(decisionId, mature);
            matureBad.put(decisionId, bad);
        }
        return new ScenarioData(samplesByDecision, labelsBySample, matureBad, hasMature);
    }

    private List<RuleContributionVo> rules(Map<Long, RiskDecision> scoped, ScenarioData scenario,
                                           List<String> conflictHints) {
        List<RiskDecisionRuleHit> hits = ruleHitMapper.selectList(Wrappers.<RiskDecisionRuleHit>lambdaQuery()
            .orderByAsc(RiskDecisionRuleHit::getRuleHitId));
        Map<Long, Set<String>> hitRulesByDecision = new HashMap<>();
        Map<String, RuleAccumulator> rules = new LinkedHashMap<>();
        if (hits != null) {
            for (RiskDecisionRuleHit hit : hits) {
                if (hit == null || hit.getDecisionId() == null || !scoped.containsKey(hit.getDecisionId())
                    || "N".equalsIgnoreCase(hit.getHitFlag())) {
                    continue;
                }
                String ruleCode = StringUtils.blankToDefault(hit.getRuleCode(), "UNKNOWN");
                hitRulesByDecision.computeIfAbsent(hit.getDecisionId(), ignored -> new LinkedHashSet<>()).add(ruleCode);
                RuleAccumulator acc = rules.computeIfAbsent(ruleCode, ignored -> new RuleAccumulator());
                if (!acc.decisionIds.contains(hit.getDecisionId())) {
                    acc.decisionIds.add(hit.getDecisionId());
                    if (StringUtils.isBlank(acc.ruleName)) {
                        acc.ruleName = hit.getRuleName();
                    }
                    if (StringUtils.isBlank(acc.ruleSetCode)) {
                        acc.ruleSetCode = hit.getRuleSetCode();
                    }
                    if (StringUtils.isBlank(acc.mutexGroup)) {
                        acc.mutexGroup = hit.getMutexGroup();
                    }
                }
            }
        }
        long rejectedTotal = scoped.values().stream()
            .filter(d -> "REJECT".equalsIgnoreCase(StringUtils.blankToDefault(d.getRiskResult(), ""))).count();
        List<RuleContributionVo> result = new ArrayList<>();
        for (Map.Entry<String, RuleAccumulator> entry : rules.entrySet()) {
            String ruleCode = entry.getKey();
            RuleAccumulator acc = entry.getValue();
            RuleContributionVo vo = new RuleContributionVo();
            vo.setRuleCode(ruleCode);
            vo.setRuleName(StringUtils.blankToDefault(acc.ruleName, ""));
            vo.setRuleSetCode(StringUtils.blankToDefault(acc.ruleSetCode, ""));
            vo.setMutexGroup(StringUtils.blankToDefault(acc.mutexGroup, ""));
            vo.setHitCount(acc.decisionIds.size());
            vo.setHitRate(rate(acc.decisionIds.size(), scoped.size()));
            long exclusiveReject = 0;
            long overlap = 0;
            Set<String> overlapRules = new LinkedHashSet<>();
            long matureHits = 0;
            long badHits = 0;
            for (Long decisionId : acc.decisionIds) {
                Set<String> decisionRules = hitRulesByDecision.getOrDefault(decisionId, Set.of());
                RiskDecision decision = scoped.get(decisionId);
                if ("REJECT".equalsIgnoreCase(StringUtils.blankToDefault(decision.getRiskResult(), ""))
                    && decisionRules.size() == 1 && decisionRules.contains(ruleCode)) {
                    exclusiveReject++;
                }
                if (decisionRules.size() > 1) {
                    overlap++;
                    decisionRules.stream().filter(code -> !code.equals(ruleCode)).forEach(overlapRules::add);
                }
                if (Boolean.TRUE.equals(scenario.hasMature().get(decisionId))) {
                    matureHits++;
                    if (Boolean.TRUE.equals(scenario.matureBad().get(decisionId))) {
                        badHits++;
                    }
                }
            }
            vo.setExclusiveRejectCount(exclusiveReject);
            vo.setRejectContributionRate(rate(exclusiveReject, rejectedTotal));
            vo.setSubsequentBadRate(rate(badHits, matureHits));
            vo.setOverlapCount(overlap);
            vo.setOverlapRuleCodes(new ArrayList<>(overlapRules));
            vo.setOverlapRuleCodes(vo.getOverlapRuleCodes().stream().sorted().toList());
            vo.setRedundantFlag(vo.getHitCount() > 0 && exclusiveReject == 0 && overlap == vo.getHitCount());
            if (vo.isRedundantFlag()) {
                vo.setConflictHint("规则" + ruleCode + "与" + vo.getOverlapRuleCodes()
                    + "长期同时命中且无独占拒绝贡献，存在重叠或冗余");
                conflictHints.add(vo.getConflictHint());
            } else if (overlap > 0) {
                vo.setConflictHint("规则" + ruleCode + "与" + vo.getOverlapRuleCodes() + "存在重叠命中，请检查互斥配置");
                if (!vo.getMutexGroup().isEmpty()) {
                    conflictHints.add(vo.getConflictHint());
                }
            } else {
                vo.setConflictHint("");
            }
            result.add(vo);
        }
        result.sort(Comparator.comparingLong(RuleContributionVo::getHitCount).reversed()
            .thenComparing(RuleContributionVo::getRuleCode));
        return result;
    }

    private List<ListContributionVo> lists(ContributionAnalysisQueryBo query, Map<Long, RiskDecision> scoped,
                                           ScenarioData scenario) {
        List<RiskListHitFact> facts = listHitFactMapper.selectList(Wrappers.<RiskListHitFact>lambdaQuery()
            .orderByAsc(RiskListHitFact::getHitFactId));
        Map<String, ListAccumulator> groups = new LinkedHashMap<>();
        Map<Long, List<RiskDecision>> decisionsByCustomer = new HashMap<>();
        scoped.values().forEach(d -> {
            if (d.getCustomerId() != null) {
                decisionsByCustomer.computeIfAbsent(d.getCustomerId(), ignored -> new ArrayList<>()).add(d);
            }
        });
        if (facts != null) {
            for (RiskListHitFact fact : facts) {
                if (fact == null || fact.getHitTime() == null) {
                    continue;
                }
                if (query.getFromDecisionTime() != null && fact.getHitTime().isBefore(query.getFromDecisionTime())) {
                    continue;
                }
                if (query.getToDecisionTime() != null && fact.getHitTime().isAfter(query.getToDecisionTime())) {
                    continue;
                }
                if (query.getProductId() != null && fact.getProductId() != null
                    && !query.getProductId().equals(fact.getProductId())) {
                    continue;
                }
                String key = StringUtils.blankToDefault(fact.getSubjectType(), "UNKNOWN") + "|"
                    + StringUtils.blankToDefault(fact.getSourceType(), "");
                ListAccumulator acc = groups.computeIfAbsent(key, ignored -> new ListAccumulator());
                acc.hitCount++;
                if ("ACTIVE".equalsIgnoreCase(StringUtils.blankToDefault(fact.getHitStatus(), ""))) {
                    acc.activeHitCount++;
                }
                if (StringUtils.isNotBlank(fact.getSubjectHash())) {
                    acc.subjects.add(fact.getSubjectHash());
                }
                acc.hitTypes.merge(StringUtils.blankToDefault(fact.getHitType(), "UNKNOWN"), 1L, Long::sum);
                if (fact.getSubjectId() != null && decisionsByCustomer.containsKey(fact.getSubjectId())) {
                    for (RiskDecision decision : decisionsByCustomer.get(fact.getSubjectId())) {
                        if (Boolean.TRUE.equals(scenario.hasMature().get(decision.getDecisionId()))) {
                            acc.matureDecisionIds.add(decision.getDecisionId());
                            if (Boolean.TRUE.equals(scenario.matureBad().get(decision.getDecisionId()))) {
                                acc.badDecisionIds.add(decision.getDecisionId());
                            }
                        }
                    }
                }
            }
        }
        List<ListContributionVo> result = new ArrayList<>();
        for (Map.Entry<String, ListAccumulator> entry : groups.entrySet()) {
            ListAccumulator acc = entry.getValue();
            String[] parts = entry.getKey().split("\\|", -1);
            ListContributionVo vo = new ListContributionVo();
            vo.setSubjectType(parts[0]);
            vo.setSourceType(parts.length > 1 ? parts[1] : "");
            vo.setHitCount(acc.hitCount);
            vo.setActiveHitCount(acc.activeHitCount);
            vo.setDistinctSubjects(acc.subjects.size());
            vo.setHitTypeDistribution(new LinkedHashMap<>(acc.hitTypes));
            vo.setSubsequentBadRate(rate(acc.badDecisionIds.size(), acc.matureDecisionIds.size()));
            result.add(vo);
        }
        result.sort(Comparator.comparingLong(ListContributionVo::getHitCount).reversed()
            .thenComparing(ListContributionVo::getSubjectType));
        return result;
    }

    private List<ModelContributionVo> models(Map<Long, RiskDecision> scoped, List<RiskDecision> baseline,
                                             ScenarioData scenario, LocalDateTime asOf) {
        List<RiskDecisionModel> allModels = decisionModelMapper.selectList(Wrappers.<RiskDecisionModel>lambdaQuery()
            .orderByAsc(RiskDecisionModel::getDecisionModelId));
        Map<Long, List<RiskDecisionModel>> currentByDecision = new HashMap<>();
        Map<String, List<BigDecimal>> baselineScores = new HashMap<>();
        Set<Long> baselineDecisionIds = new HashSet<>();
        baseline.forEach(d -> baselineDecisionIds.add(d.getDecisionId()));
        if (allModels != null) {
            for (RiskDecisionModel model : allModels) {
                if (model == null || model.getDecisionId() == null || model.getScore() == null) {
                    continue;
                }
                String key = modelKey(model);
                if (scoped.containsKey(model.getDecisionId())) {
                    currentByDecision.computeIfAbsent(model.getDecisionId(), ignored -> new ArrayList<>()).add(model);
                } else if (baselineDecisionIds.contains(model.getDecisionId())) {
                    baselineScores.computeIfAbsent(key, ignored -> new ArrayList<>()).add(model.getScore());
                }
            }
        }
        Map<String, List<RiskDecisionModel>> modelsByName = new TreeMap<>();
        for (Long decisionId : scoped.keySet()) {
            for (RiskDecisionModel model : currentByDecision.getOrDefault(decisionId, List.of())) {
                modelsByName.computeIfAbsent(modelKey(model), ignored -> new ArrayList<>()).add(model);
            }
        }
        List<ModelContributionVo> result = new ArrayList<>();
        for (Map.Entry<String, List<RiskDecisionModel>> entry : modelsByName.entrySet()) {
            List<RiskDecisionModel> calls = entry.getValue();
            RiskDecisionModel sample = calls.getFirst();
            ModelContributionVo vo = new ModelContributionVo();
            vo.setModelCode(StringUtils.blankToDefault(sample.getModelCode(), "MODEL"));
            vo.setModelVersion(StringUtils.blankToDefault(sample.getModelVersion(), ""));
            vo.setCallCount(calls.size());
            List<BigDecimal> scores = calls.stream().map(RiskDecisionModel::getScore)
                .filter(Objects::nonNull).toList();
            BigDecimal avg = scores.isEmpty() ? BigDecimal.ZERO : scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(scores.size()), 2, RoundingMode.HALF_UP);
            vo.setAvgScore(avg);
            vo.setMinScore(scores.stream().min(BigDecimal::compareTo).orElse(BigDecimal.ZERO));
            vo.setMaxScore(scores.stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO));
            Map<String, Long> distribution = new LinkedHashMap<>();
            distribution.put("LT_500", 0L);
            distribution.put("500_700", 0L);
            distribution.put("GE_700", 0L);
            for (BigDecimal score : scores) {
                String bucket = score.compareTo(new BigDecimal("500")) < 0 ? "LT_500"
                    : score.compareTo(new BigDecimal("700")) < 0 ? "500_700" : "GE_700";
                distribution.merge(bucket, 1L, Long::sum);
            }
            vo.setScoreDistribution(distribution);
            List<BigDecimal> base = baselineScores.getOrDefault(entry.getKey(), List.of());
            vo.setScorePsi(base.isEmpty() ? null : psiOrNull(base, scores));
            List<ModelPerformanceObservation> observations = new ArrayList<>();
            for (RiskDecisionModel model : calls) {
                RiskDecision decision = scoped.get(model.getDecisionId());
                RiskSampleLabel label = latestLabelForDecision(model.getDecisionId(), scenario);
                String labelStatus = "IMMATURE";
                String labelType = "UNKNOWN";
                if (label != null && isMatureLabel(label, sampleOfDecision(model.getDecisionId(), scenario), asOf)) {
                    labelStatus = "MATURE";
                    labelType = isBadLabel(label) ? "BAD" : "GOOD";
                }
                observations.add(new ModelPerformanceObservation(model.getScore(),
                    predictedProbability(model), labelStatus, labelType, missingInput(model), false));
            }
            if (!scores.isEmpty() && !observations.isEmpty()) {
                ModelMonitoringWindow window = new ModelMonitoringWindow(1L,
                    base.isEmpty() ? scores : base, observations, BigDecimal.ONE, BigDecimal.ONE,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ONE);
                try {
                    ModelMonitoringReport report = monitoringCalculator.calculate(window);
                    vo.setKs(report.matureKs());
                    vo.setAuc(report.matureAuc());
                    vo.setCalibrationError(report.calibrationError());
                    vo.setMissingRate(report.inputMissingRate());
                    vo.setMatureSampleCount(report.matureSampleCount());
                    vo.setBadRate(report.matureBadRate());
                } catch (RuntimeException ignored) {
                    // 样本不足时保留空效果指标，不伪造 KS/AUC
                }
            }
            result.add(vo);
        }
        return result;
    }

    private BigDecimal psiOrNull(List<BigDecimal> baseline, List<BigDecimal> current) {
        if (baseline.isEmpty() || current.isEmpty()) {
            return null;
        }
        // 复用监控计算器计算 PSI；KS/AUC 受样本不成熟时返回空，不影响 PSI 单独计算
        List<ModelPerformanceObservation> observations = current.stream()
            .map(score -> new ModelPerformanceObservation(score, null, "IMMATURE", "UNKNOWN", false, false))
            .toList();
        try {
            return monitoringCalculator.calculate(new ModelMonitoringWindow(1L, baseline, observations,
                BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ONE)).scorePsi();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private RiskSampleLabel latestLabelForDecision(Long decisionId, ScenarioData scenario) {
        for (RiskSample sample : scenario.samplesByDecision().getOrDefault(decisionId, List.of())) {
            List<RiskSampleLabel> labels = scenario.labelsBySample().getOrDefault(sample.getSampleId(), List.of());
            RiskSampleLabel result = null;
            for (RiskSampleLabel label : labels) {
                if (label != null && (result == null || (label.getLabelVersion() != null
                    && result.getLabelVersion() != null && label.getLabelVersion() >= result.getLabelVersion()))) {
                    result = label;
                }
            }
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private RiskSample sampleOfDecision(Long decisionId, ScenarioData scenario) {
        List<RiskSample> samples = scenario.samplesByDecision().getOrDefault(decisionId, List.of());
        return samples.isEmpty() ? null : samples.getFirst();
    }

    private List<VariableContributionVo> variables(Map<Long, RiskDecision> scoped) {
        List<RiskDecisionModel> calls = decisionModelMapper.selectList(Wrappers.<RiskDecisionModel>lambdaQuery()
            .orderByAsc(RiskDecisionModel::getDecisionModelId));
        Map<String, VariableAccumulator> variables = new LinkedHashMap<>();
        if (calls != null) {
            for (RiskDecisionModel model : calls) {
                if (model == null || model.getDecisionId() == null || !scoped.containsKey(model.getDecisionId())
                    || StringUtils.isBlank(model.getContributionJson())) {
                    continue;
                }
                try {
                    JsonNode root = jsonMapper.readTree(model.getContributionJson());
                    if (root == null || !root.isArray()) {
                        continue;
                    }
                    for (JsonNode item : root) {
                        String code = text(item, "variableCode");
                        if (StringUtils.isBlank(code)) {
                            continue;
                        }
                        BigDecimal contribution = decimal(item, "contribution");
                        VariableAccumulator acc = variables.computeIfAbsent(code, ignored -> new VariableAccumulator());
                        acc.samples++;
                        acc.total = acc.total.add(contribution);
                        acc.absTotal = acc.absTotal.add(contribution.abs());
                        if (item.has("missing") && item.get("missing").booleanValue()) {
                            acc.missing++;
                        }
                    }
                } catch (RuntimeException ignored) {
                    // 模型贡献JSON损坏时不伪造变量贡献
                }
            }
        }
        List<VariableContributionVo> result = new ArrayList<>();
        for (Map.Entry<String, VariableAccumulator> entry : variables.entrySet()) {
            VariableAccumulator acc = entry.getValue();
            VariableContributionVo vo = new VariableContributionVo();
            vo.setVariableCode(entry.getKey());
            vo.setSampleCount(acc.samples);
            vo.setTotalContribution(acc.total.setScale(6, RoundingMode.HALF_UP));
            vo.setAvgContribution(acc.samples == 0 ? BigDecimal.ZERO
                : acc.total.divide(BigDecimal.valueOf(acc.samples), 6, RoundingMode.HALF_UP));
            vo.setAvgAbsContribution(acc.samples == 0 ? BigDecimal.ZERO
                : acc.absTotal.divide(BigDecimal.valueOf(acc.samples), 6, RoundingMode.HALF_UP));
            vo.setMissingRate(rate(acc.missing, acc.samples));
            result.add(vo);
        }
        result.sort(Comparator.comparingLong(VariableContributionVo::getSampleCount).reversed()
            .thenComparing(VariableContributionVo::getVariableCode));
        return result;
    }

    private String modelKey(RiskDecisionModel model) {
        return StringUtils.blankToDefault(model.getModelCode(), "MODEL") + "|"
            + StringUtils.blankToDefault(model.getModelVersion(), "");
    }

    private BigDecimal predictedProbability(RiskDecisionModel model) {
        if (StringUtils.isBlank(model.getOutputData())) {
            return null;
        }
        try {
            JsonNode root = jsonMapper.readTree(model.getOutputData());
            for (String key : List.of("predictedBadProbability", "badProbability", "probability")) {
                if (root != null && root.has(key) && !root.get(key).isNull()) {
                    BigDecimal value = root.get(key).decimalValue();
                    if (value.compareTo(BigDecimal.ZERO) >= 0 && value.compareTo(BigDecimal.ONE) <= 0) {
                        return value;
                    }
                }
            }
        } catch (RuntimeException ignored) {
            return null;
        }
        return null;
    }

    private boolean missingInput(RiskDecisionModel model) {
        if ("FAILED".equalsIgnoreCase(StringUtils.blankToDefault(model.getModelStatus(), ""))) {
            return true;
        }
        return model.getContributionJson() != null && model.getContributionJson().contains("\"missing\":true");
    }

    private boolean isMatureLabel(RiskSampleLabel label, RiskSample sample, LocalDateTime asOf) {
        if (label == null) {
            return false;
        }
        if ("MATURE".equalsIgnoreCase(StringUtils.blankToDefault(label.getLabelStatus(), ""))) {
            return true;
        }
        if (sample == null || sample.getPerformanceStartTime() == null) {
            return false;
        }
        return !asOf.isBefore(sample.getPerformanceStartTime().plusDays(30));
    }

    private boolean isBadLabel(RiskSampleLabel label) {
        if (label == null) {
            return false;
        }
        if (label.getNumericValue() != null && label.getNumericValue().compareTo(BigDecimal.ZERO) > 0) {
            return true;
        }
        String value = StringUtils.blankToDefault(label.getLabelValue(), "").trim().toUpperCase(Locale.ROOT);
        return "BAD".equals(value) || "1".equals(value) || "Y".equals(value)
            || "BAD".equalsIgnoreCase(StringUtils.blankToDefault(label.getLabelType(), ""));
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || value.isNull() ? "" : value.asString();
    }

    private BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        if (value == null || value.isNull()) {
            return BigDecimal.ZERO;
        }
        return value.isNumber() ? value.decimalValue() : new BigDecimal(value.asString());
    }

    private BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private record ScenarioData(Map<Long, List<RiskSample>> samplesByDecision,
                                Map<Long, List<RiskSampleLabel>> labelsBySample,
                                Map<Long, Boolean> matureBad, Map<Long, Boolean> hasMature) {
    }

    private static class RuleAccumulator {
        private final Set<Long> decisionIds = new LinkedHashSet<>();
        private String ruleName;
        private String ruleSetCode;
        private String mutexGroup;
    }

    private static class ListAccumulator {
        private long hitCount;
        private long activeHitCount;
        private final Set<String> subjects = new HashSet<>();
        private final Map<String, Long> hitTypes = new LinkedHashMap<>();
        private final Set<Long> matureDecisionIds = new HashSet<>();
        private final Set<Long> badDecisionIds = new HashSet<>();
    }

    private static class VariableAccumulator {
        private long samples;
        private BigDecimal total = BigDecimal.ZERO;
        private BigDecimal absTotal = BigDecimal.ZERO;
        private long missing;
    }
}
