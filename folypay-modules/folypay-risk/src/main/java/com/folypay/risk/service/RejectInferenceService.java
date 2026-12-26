package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 拒绝推断：按批准的方法、参数与权重版本为拒绝样本计算推断权重和坏率，保存独立拒绝推断标签，
 * 生成区分观测样本与推断样本的效果报告，并将推断口径、参数与权重版本冻结到模型版本训练范围。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class RejectInferenceService {

    private static final Set<String> METHODS = Set.of("IPW", "PARZEN", "HECKMAN");
    private static final Set<String> EDITABLE_MODEL_STATUSES = Set.of("DRAFT", "REJECTED", "VALIDATING",
        "PENDING_APPROVAL");
    private static final int SCALE = 6;

    private final RiskSampleMapper sampleMapper;
    private final RiskSampleLabelMapper labelMapper;
    private final RiskModelVersionMapper modelVersionMapper;
    private final JsonMapper jsonMapper;

    @Transactional(rollbackFor = Exception.class)
    public RejectInferenceResult infer(Long sampleId, RejectInferenceConfig config) {
        if (sampleId == null) {
            throw new ServiceException("拒绝推断缺少样本ID");
        }
        validateConfig(config);
        RiskSample sample = sampleMapper.selectById(sampleId);
        if (sample == null) {
            throw new ServiceException("拒绝推断样本不存在: " + sampleId);
        }
        if (!"ACTIVE".equals(sample.getSampleStatus())) {
            throw new ServiceException("仅有效样本可执行拒绝推断");
        }
        if (!"Y".equals(sample.getRejectFlag())) {
            throw new ServiceException("非拒绝样本不能执行拒绝推断");
        }
        if (sample.getLoanContractId() != null) {
            throw new ServiceException("已产生真实借据表现的样本不能标记为拒绝推断");
        }
        RiskSampleLabel latest = labelMapper.selectLatestBySampleId(sampleId);
        if (latest == null) {
            throw new ServiceException("拒绝推断样本缺少初始标签: " + sampleId);
        }
        String method = normalizeMethod(config.method());
        BigDecimal badRate = scale(config.inferredBadRate());
        BigDecimal weight = weight(method, config);
        LocalDateTime now = LocalDateTime.now();
        sample.setRejectInferenceMethod(method);
        sample.setSampleWeight(weight);
        if (StringUtils.isBlank(sample.getSampleType()) || "DECISION_REJECT".equals(sample.getSampleType())) {
            sample.setSampleType("REJECT_INFERENCE");
        }
        sample.setRemark(truncate(withInferenceRemark(sample.getRemark(), config, method, weight, badRate), 500));
        sample.setUpdateTime(now);
        if (sampleMapper.updateById(sample) <= 0) {
            throw new ServiceException("拒绝推断样本权重保存失败: " + sampleId);
        }
        RiskSampleLabel label = nextInferenceLabel(latest, config, method, weight, badRate, now);
        if (labelMapper.insert(label) <= 0) {
            throw new ServiceException("拒绝推断标签保存失败: " + sampleId);
        }
        return new RejectInferenceResult(sampleId, method, config.weightVersion(), weight, badRate, label);
    }

    /** 组装入模样本权重：真实观测样本使用实际标签和样本权重，拒绝样本使用推断权重与推断坏率。 */
    public List<WeightedTrainingSample> assembleTrainingSamples(List<Long> sampleIds) {
        if (sampleIds == null || sampleIds.isEmpty()) {
            throw new ServiceException("拒绝推断报告样本范围不能为空");
        }
        List<WeightedTrainingSample> rows = new ArrayList<>();
        for (Long sampleId : new LinkedHashSet<>(sampleIds)) {
            if (sampleId == null) {
                continue;
            }
            RiskSample sample = sampleMapper.selectById(sampleId);
            if (sample == null || !"ACTIVE".equals(sample.getSampleStatus())) {
                continue;
            }
            RiskSampleLabel label = labelMapper.selectLatestBySampleId(sampleId);
            if (label == null || !"MATURE".equals(label.getLabelStatus())) {
                continue;
            }
            BigDecimal weight = sample.getSampleWeight() == null || sample.getSampleWeight().compareTo(BigDecimal.ZERO) <= 0
                ? BigDecimal.ONE : sample.getSampleWeight();
            if ("Y".equals(sample.getRejectFlag())) {
                if (!"REJECT_INFERENCE".equals(label.getLabelType())
                    || !"Y".equals(label.getRejectInferenceFlag())) {
                    continue;
                }
                BigDecimal badProbability = label.getNumericValue() == null ? BigDecimal.ZERO : label.getNumericValue();
                Map<String, Object> value = parseJson(label.getLabelValue());
                String method = StringUtils.blankToDefault(sample.getRejectInferenceMethod(),
                    String.valueOf(value.getOrDefault("method", "")));
                String weightVersion = String.valueOf(value.getOrDefault("weightVersion", ""));
                rows.add(new WeightedTrainingSample(sampleId, "REJECT_INFERENCE", true, weight, badProbability,
                    method, weightVersion));
            } else if (("GOOD".equals(label.getLabelType()) || "BAD".equals(label.getLabelType()))
                && !"Y".equals(label.getRejectInferenceFlag())) {
                BigDecimal badProbability = "BAD".equals(label.getLabelType()) ? BigDecimal.ONE : BigDecimal.ZERO;
                rows.add(new WeightedTrainingSample(sampleId, label.getLabelType(), false, weight, badProbability,
                    "", ""));
            }
        }
        return rows;
    }

    public RejectInferenceReport report(List<Long> sampleIds) {
        return reportFromRows(assembleTrainingSamples(sampleIds));
    }

    @Transactional(rollbackFor = Exception.class)
    public RejectInferenceReport freezeToModelVersion(Long modelVersionId, RejectInferenceConfig config,
                                                      List<Long> sampleIds) {
        validateConfig(config);
        if (modelVersionId == null) {
            throw new ServiceException("冻结拒绝推断缺少模型版本ID");
        }
        RiskModelVersion version = modelVersionMapper.selectById(modelVersionId);
        if (version == null) {
            throw new ServiceException("模型版本不存在: " + modelVersionId);
        }
        if (!EDITABLE_MODEL_STATUSES.contains(version.getVersionStatus())) {
            throw new ServiceException("已批准、部署或退役模型版本不可冻结训练拒绝推断口径");
        }
        List<WeightedTrainingSample> rows = assembleTrainingSamples(sampleIds);
        RejectInferenceReport report = reportFromRows(rows);
        Map<String, Object> scope = parseJson(version.getTrainingScope());
        Map<String, Object> inference = new LinkedHashMap<>();
        inference.put("method", normalizeMethod(config.method()));
        inference.put("weightVersion", config.weightVersion());
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("samplingRate", config.samplingRate());
        parameters.put("inferredBadRate", config.inferredBadRate());
        parameters.put("inverseMillsLambda", config.inverseMillsLambda());
        inference.put("parameters", parameters);
        inference.put("observed", groupMap(report.observed()));
        inference.put("inferred", groupMap(report.inferred()));
        inference.put("combinedWeightedBadRate", report.combinedWeightedBadRate());
        inference.put("inferenceMethods", report.inferenceMethods());
        inference.put("weightVersions", report.weightVersions());
        inference.put("frozenTime", LocalDateTime.now().toString());
        scope.put("rejectInference", inference);
        version.setTrainingScope(jsonMapper.writeValueAsString(scope));
        version.setTrainingSampleCount((long) report.observed().sampleCount() + report.inferred().sampleCount());
        version.setUpdateTime(LocalDateTime.now());
        if (modelVersionMapper.updateById(version) <= 0) {
            throw new ServiceException("模型版本冻结拒绝推断口径保存失败: " + modelVersionId);
        }
        return report;
    }

    private RejectInferenceReport reportFromRows(List<WeightedTrainingSample> rows) {
        List<WeightedTrainingSample> observedRows = rows.stream().filter(row -> !row.inferred()).toList();
        List<WeightedTrainingSample> inferredRows = rows.stream().filter(WeightedTrainingSample::inferred).toList();
        RejectInferenceGroupMetrics observed = observedMetrics(observedRows);
        RejectInferenceGroupMetrics inferred = inferredMetrics(inferredRows);
        BigDecimal combinedWeightedBadRate = weightedBadRate(rows);
        Set<String> methods = new LinkedHashSet<>();
        Set<String> weightVersions = new LinkedHashSet<>();
        for (WeightedTrainingSample row : inferredRows) {
            if (StringUtils.isNotBlank(row.inferenceMethod())) {
                methods.add(row.inferenceMethod());
            }
            if (StringUtils.isNotBlank(row.weightVersion())) {
                weightVersions.add(row.weightVersion());
            }
        }
        return new RejectInferenceReport(observed, inferred, combinedWeightedBadRate,
            new ArrayList<>(methods), new ArrayList<>(weightVersions));
    }

    private RejectInferenceGroupMetrics observedMetrics(List<WeightedTrainingSample> rows) {
        int good = (int) rows.stream().filter(row -> "GOOD".equals(row.labelType())).count();
        int bad = (int) rows.stream().filter(row -> "BAD".equals(row.labelType())).count();
        int count = rows.size();
        BigDecimal badRate = count == 0 ? BigDecimal.ZERO
            : BigDecimal.valueOf(bad).divide(BigDecimal.valueOf(count), 4, RoundingMode.HALF_UP);
        return new RejectInferenceGroupMetrics(count, good, bad, badRate, weightedBadRate(rows), averageWeight(rows));
    }

    private RejectInferenceGroupMetrics inferredMetrics(List<WeightedTrainingSample> rows) {
        int count = rows.size();
        BigDecimal averageInferred = count == 0 ? BigDecimal.ZERO : rows.stream()
            .map(WeightedTrainingSample::badProbability)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .divide(BigDecimal.valueOf(count), 4, RoundingMode.HALF_UP);
        return new RejectInferenceGroupMetrics(count, 0, 0, averageInferred, weightedBadRate(rows),
            averageWeight(rows));
    }

    private BigDecimal weightedBadRate(List<WeightedTrainingSample> rows) {
        BigDecimal totalWeight = BigDecimal.ZERO;
        BigDecimal weightedBad = BigDecimal.ZERO;
        for (WeightedTrainingSample row : rows) {
            totalWeight = totalWeight.add(row.weight());
            weightedBad = weightedBad.add(row.weight().multiply(row.badProbability()));
        }
        if (totalWeight.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return weightedBad.divide(totalWeight, 4, RoundingMode.HALF_UP);
    }

    private BigDecimal averageWeight(List<WeightedTrainingSample> rows) {
        if (rows.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal total = rows.stream().map(WeightedTrainingSample::weight).reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.divide(BigDecimal.valueOf(rows.size()), SCALE, RoundingMode.HALF_UP);
    }

    private void validateConfig(RejectInferenceConfig config) {
        if (config == null) {
            throw new ServiceException("拒绝推断口径配置不能为空");
        }
        String method = normalizeMethod(config.method());
        if (!METHODS.contains(method)) {
            throw new ServiceException("不支持的拒绝推断方法，仅支持IPW、PARZEN、HECKMAN");
        }
        if (StringUtils.isBlank(config.weightVersion())) {
            throw new ServiceException("拒绝推断必须指定权重版本");
        }
        BigDecimal badRate = config.inferredBadRate();
        if (badRate == null || badRate.compareTo(BigDecimal.ZERO) < 0 || badRate.compareTo(BigDecimal.ONE) > 0) {
            throw new ServiceException("拒绝推断坏率必须在0到1之间");
        }
        if ("IPW".equals(method)) {
            BigDecimal rate = config.samplingRate();
            if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0 || rate.compareTo(BigDecimal.ONE) > 0) {
                throw new ServiceException("IPW方法必须提供大于0且不超过1的抽样概率");
            }
        }
        if ("PARZEN".equals(method)
            && (badRate.compareTo(BigDecimal.ZERO) <= 0 || badRate.compareTo(BigDecimal.ONE) >= 0)) {
            throw new ServiceException("PARZEN方法推断坏率必须大于0且小于1");
        }
        if ("HECKMAN".equals(method)
            && (config.inverseMillsLambda() == null || config.inverseMillsLambda().compareTo(BigDecimal.ZERO) <= 0)) {
            throw new ServiceException("HECKMAN方法必须提供大于0的逆米尔斯比率");
        }
    }

    private BigDecimal weight(String method, RejectInferenceConfig config) {
        return switch (method) {
            case "IPW" -> BigDecimal.ONE.divide(config.samplingRate(), SCALE, RoundingMode.HALF_UP);
            case "PARZEN" -> config.inferredBadRate()
                .divide(BigDecimal.ONE.subtract(config.inferredBadRate()), SCALE, RoundingMode.HALF_UP);
            case "HECKMAN" -> BigDecimal.ONE.add(config.inverseMillsLambda()).setScale(SCALE, RoundingMode.HALF_UP);
            default -> throw new ServiceException("不支持的拒绝推断方法: " + method);
        };
    }

    private RiskSampleLabel nextInferenceLabel(RiskSampleLabel latest, RejectInferenceConfig config, String method,
                                               BigDecimal weight, BigDecimal badRate, LocalDateTime now) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("method", method);
        value.put("weightVersion", config.weightVersion());
        value.put("weight", weight);
        value.put("inferredBadRate", badRate);
        value.put("samplingRate", config.samplingRate());
        value.put("inverseMillsLambda", config.inverseMillsLambda());
        RiskSampleLabel label = new RiskSampleLabel();
        label.setSampleId(latest.getSampleId());
        label.setYDefId(latest.getYDefId());
        label.setYCode(latest.getYCode());
        label.setYVersion(latest.getYVersion());
        label.setLabelVersion(latest.getLabelVersion() == null ? 1 : latest.getLabelVersion() + 1);
        label.setLabelType("REJECT_INFERENCE");
        label.setLabelValue(jsonMapper.writeValueAsString(value));
        label.setNumericValue(badRate);
        label.setLabelStatus("MATURE");
        label.setObservationTime(latest.getObservationTime());
        label.setPerformanceStartTime(latest.getPerformanceStartTime());
        label.setPerformanceEndTime(latest.getPerformanceEndTime());
        label.setMatureTime(now);
        label.setMaturityCheckTime(now);
        label.setInvalidateReason("");
        label.setSourceEventId("");
        label.setRejectInferenceFlag("Y");
        label.setRemark("拒绝推断标签(" + method + "/" + config.weightVersion() + ")，不冒充真实贷后表现");
        label.setDelFlag("0");
        label.setCreateTime(now);
        label.setUpdateTime(now);
        return label;
    }

    private String withInferenceRemark(String remark, RejectInferenceConfig config, String method,
                                       BigDecimal weight, BigDecimal badRate) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("method", method);
        value.put("weightVersion", config.weightVersion());
        value.put("weight", weight);
        value.put("inferredBadRate", badRate);
        value.put("samplingRate", config.samplingRate());
        value.put("inverseMillsLambda", config.inverseMillsLambda());
        String segment = "rejectInference=" + jsonMapper.writeValueAsString(value);
        String base = StringUtils.blankToDefault(remark, "");
        int index = base.indexOf("rejectInference=");
        if (index >= 0) {
            base = base.substring(0, index);
        }
        if (base.endsWith(";")) {
            base = base.substring(0, base.length() - 1);
        }
        return base.isBlank() ? segment : base + ";" + segment;
    }

    private String normalizeMethod(String method) {
        return StringUtils.blankToDefault(method, "").trim().toUpperCase(Locale.ROOT);
    }

    private BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private Map<String, Object> parseJson(String value) {
        if (StringUtils.isBlank(value)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> parsed = jsonMapper.readValue(value, new TypeReference<>() {
            });
            return parsed == null ? new LinkedHashMap<>() : parsed;
        } catch (RuntimeException exception) {
            return new LinkedHashMap<>();
        }
    }

    private Map<String, Object> groupMap(RejectInferenceGroupMetrics metrics) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("sampleCount", metrics.sampleCount());
        value.put("goodCount", metrics.goodCount());
        value.put("badCount", metrics.badCount());
        value.put("badRate", metrics.badRate());
        value.put("weightedBadRate", metrics.weightedBadRate());
        value.put("averageWeight", metrics.averageWeight());
        return value;
    }

    private String truncate(String value, int maximum) {
        return value == null || value.length() <= maximum ? value : value.substring(0, maximum);
    }
}
