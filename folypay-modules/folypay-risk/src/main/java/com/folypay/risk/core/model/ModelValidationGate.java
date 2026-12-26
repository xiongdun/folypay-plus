package com.folypay.risk.core.model;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 模型独立验证与发布门禁；任何必需指标、报告或独立性缺失均不得放行。
 */
@Component
public class ModelValidationGate {

    private final JsonMapper jsonMapper;

    public ModelValidationGate(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /** 返回一份完整且通过全部门禁的独立验证记录。 */
    public RiskModelValidation assertPublishable(RiskModelVersion version, List<RiskModelValidation> validations) {
        if (version == null || version.getDeveloperId() == null) {
            throw new ServiceException("模型版本或开发负责人缺失，禁止批准");
        }
        if (validations == null || validations.isEmpty()) {
            throw new ServiceException("独立验证记录不存在，禁止批准");
        }
        List<RiskModelValidation> independent = validations.stream()
            .filter(item -> item != null && "INDEPENDENT".equals(item.getValidationType())).toList();
        if (independent.isEmpty()) {
            throw new ServiceException("独立验证记录不存在，禁止批准");
        }
        RiskModelValidation latest = independent.getLast();
        try {
            validateCandidate(version, latest);
        } catch (ServiceException exception) {
            throw new ServiceException("模型最新独立验证门禁未通过: " + exception.getMessage(), exception);
        }
        validateLatestFairnessEvidence(validations);
        return latest;
    }

    private void validateLatestFairnessEvidence(List<RiskModelValidation> validations) {
        RiskModelValidation fairness = null;
        for (RiskModelValidation validation : validations) {
            if (validation != null && "FAIRNESS".equals(validation.getValidationType())) {
                fairness = validation;
            }
        }
        if (fairness == null) {
            return;
        }
        if (!"PASSED".equals(fairness.getFairnessStatus()) || !"PASSED".equals(fairness.getValidationStatus())) {
            throw new ServiceException("模型公平性证据门禁未通过，禁止发布");
        }
        Map<String, Object> metrics = parseMetrics(fairness.getMetricsJson());
        BigDecimal gap = metric(metrics, "fairnessGap").abs();
        BigDecimal maxGap = metric(metrics, "maxFairnessGap");
        if (gap.compareTo(maxGap) > 0) {
            throw new ServiceException("模型公平性差异超过批准上限，禁止发布: gap=" + gap + ", max=" + maxGap);
        }
    }

    private void validateCandidate(RiskModelVersion version, RiskModelValidation validation) {
        if (validation == null || !Objects.equals(version.getModelVersionId(), validation.getModelVersionId())) {
            throw new ServiceException("验证记录与模型版本不匹配");
        }
        if (!"INDEPENDENT".equals(validation.getValidationType())
            || !"PASSED".equals(validation.getValidationStatus())) {
            throw new ServiceException("独立验证不完整或综合结论未通过");
        }
        if (!Objects.equals(version.getDeveloperId(), validation.getDeveloperId())
            || Objects.equals(validation.getValidatorId(), validation.getDeveloperId())
            || validation.getValidatorId() == null || !"Y".equals(validation.getIndependentFlag())) {
            throw new ServiceException("验证人与开发负责人必须不同且独立性标志必须为Y");
        }
        if (!"Y".equals(validation.getOotFlag()) || !"PASSED".equals(validation.getOotStatus())
            || validation.getSampleCount() == null || validation.getSampleCount() <= 0
            || validation.getSampleStartTime() == null || validation.getSampleEndTime() == null
            || !validation.getSampleStartTime().isBefore(validation.getSampleEndTime())) {
            throw new ServiceException("OOT跨时间验证记录不完整或未通过");
        }
        if (version.getTrainingEndTime() == null
            || !validation.getSampleStartTime().isAfter(version.getTrainingEndTime())) {
            throw new ServiceException("OOT验证样本必须晚于训练样本截止时间");
        }
        requirePassed(validation.getDiscriminationStatus(), "区分度");
        requirePassed(validation.getStabilityStatus(), "稳定性");
        requirePassed(validation.getCalibrationStatus(), "校准");
        requirePassed(validation.getExplainabilityStatus(), "解释性");
        requirePassed(validation.getFairnessStatus(), "公平性");
        if (StringUtils.isBlank(validation.getReportUri())
            || validation.getReportHash() == null || !validation.getReportHash().matches("(?i)[0-9a-f]{64}")
            || StringUtils.isBlank(validation.getConclusion()) || validation.getValidatedTime() == null) {
            throw new ServiceException("独立验证报告、报告哈希、结论或完成时间不完整");
        }

        Map<String, Object> metrics = parseMetrics(validation.getMetricsJson());
        if (!version.getArtifactHash().equalsIgnoreCase(text(metrics.get("artifactHash")))) {
            throw new ServiceException("验证记录未绑定当前模型制品哈希");
        }
        BigDecimal auc = metric(metrics, "auc");
        BigDecimal ks = metric(metrics, "ks");
        BigDecimal psi = metric(metrics, "psi");
        BigDecimal calibration = metric(metrics, "calibrationError").abs();
        BigDecimal explanation = metric(metrics, "explanationCoverage");
        BigDecimal fairness = metric(metrics, "fairnessGap").abs();
        requireAtLeast(auc, metric(metrics, "minAuc"), "AUC");
        requireAtLeast(ks, metric(metrics, "minKs"), "KS");
        requireAtMost(psi, metric(metrics, "maxPsi"), "PSI");
        requireAtMost(calibration, metric(metrics, "maxCalibrationError"), "校准误差");
        requireAtLeast(explanation, metric(metrics, "minExplanationCoverage"), "解释覆盖率");
        requireAtMost(fairness, metric(metrics, "maxFairnessGap"), "公平性差异");
        requireSameMetric(validation.getDiscriminationMetric(), ks, "区分度字段与KS");
        requireSameMetric(validation.getStabilityMetric(), psi, "稳定性字段与PSI");
        requireSameMetric(validation.getCalibrationMetric(), calibration, "校准字段与校准误差");
    }

    private Map<String, Object> parseMetrics(String metricsJson) {
        if (StringUtils.isBlank(metricsJson)) {
            throw new ServiceException("AUC/KS/PSI/校准/解释/公平性指标及门禁不能为空");
        }
        try {
            return jsonMapper.readValue(metricsJson, new TypeReference<>() {
            });
        } catch (RuntimeException exception) {
            throw new ServiceException("模型验证指标JSON无法解析", exception);
        }
    }

    private BigDecimal metric(Map<String, Object> metrics, String name) {
        Object value = metrics.get(name);
        if (value == null) {
            throw new ServiceException("模型验证缺少指标或门禁: " + name);
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException exception) {
            throw new ServiceException("模型验证指标不是合法数值: " + name, exception);
        }
    }

    private void requirePassed(String status, String name) {
        if (!"PASSED".equals(status)) {
            throw new ServiceException(name + "验证未通过");
        }
    }

    private void requireAtLeast(BigDecimal actual, BigDecimal threshold, String name) {
        if (actual.compareTo(threshold) < 0) {
            throw new ServiceException(name + "低于批准门禁: actual=" + actual + ", gate=" + threshold);
        }
    }

    private void requireAtMost(BigDecimal actual, BigDecimal threshold, String name) {
        if (actual.compareTo(threshold) > 0) {
            throw new ServiceException(name + "超过批准门禁: actual=" + actual + ", gate=" + threshold);
        }
    }

    private void requireSameMetric(BigDecimal field, BigDecimal metric, String name) {
        if (field == null || field.abs().compareTo(metric) != 0) {
            throw new ServiceException(name + "不一致");
        }
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }
}
