package com.folypay.risk.service;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.model.ModelPerformanceObservation;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 从模型调用证据与样本标签装配监控观察值：只使用真实调用与成熟标签，失败/缺失与拒绝推断保持独立标记。
 */
@RequiredArgsConstructor
@Component
public class ModelObservationCollector {

    private static final List<String> PROBABILITY_FIELDS = List.of("badProbability", "predictedBadProbability",
        "probability", "pd");

    private final RiskDecisionModelMapper decisionModelMapper;
    private final RiskSampleMapper sampleMapper;
    private final RiskSampleLabelMapper sampleLabelMapper;
    private final JsonMapper jsonMapper;

    public List<ModelPerformanceObservation> collect(Long modelVersionId, LocalDateTime start, LocalDateTime end) {
        List<ModelPerformanceObservation> result = new ArrayList<>();
        List<RiskDecisionModel> rows = decisionModelMapper.selectByVersionAndWindow(modelVersionId, start, end);
        if (rows == null) {
            return result;
        }
        for (RiskDecisionModel row : rows) {
            if (row != null) {
                result.add(toObservation(row));
            }
        }
        return result;
    }

    public ModelPerformanceObservation toObservation(RiskDecisionModel evidence) {
        boolean success = "SUCCESS".equalsIgnoreCase(evidence.getModelStatus());
        BigDecimal score = success ? evidence.getScore() : null;
        BigDecimal probability = parseProbability(evidence.getOutputData());
        boolean missing = !success || hasMissingContribution(evidence.getContributionJson());
        RiskSampleLabel label = latestLabel(evidence.getDecisionId());
        String labelStatus = label == null ? "IMMATURE" : StringUtils.blankToDefault(label.getLabelStatus(), "IMMATURE");
        String labelType = label == null ? "INDETERMINATE" : StringUtils.blankToDefault(label.getLabelType(),
            "INDETERMINATE");
        boolean rejectInference = label != null && "Y".equalsIgnoreCase(label.getRejectInferenceFlag());
        return new ModelPerformanceObservation(score, probability, labelStatus, labelType, missing, rejectInference);
    }

    private RiskSampleLabel latestLabel(Long decisionId) {
        if (decisionId == null) {
            return null;
        }
        List<RiskSample> samples = sampleMapper.selectByDecisionId(decisionId);
        if (samples == null || samples.isEmpty()) {
            return null;
        }
        RiskSampleLabel chosen = null;
        for (RiskSample sample : samples) {
            if (sample == null || sample.getSampleId() == null) {
                continue;
            }
            RiskSampleLabel label = sampleLabelMapper.selectLatestBySampleId(sample.getSampleId());
            if (label != null) {
                chosen = label;
            }
        }
        return chosen;
    }

    private BigDecimal parseProbability(String outputData) {
        if (StringUtils.isBlank(outputData)) {
            return null;
        }
        try {
            JsonNode root = jsonMapper.readTree(outputData);
            if (root == null || !root.isObject()) {
                return null;
            }
            for (String field : PROBABILITY_FIELDS) {
                JsonNode value = root.get(field);
                if (value != null && value.isNumber()) {
                    return value.decimalValue();
                }
            }
            return null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private boolean hasMissingContribution(String contributionJson) {
        if (StringUtils.isBlank(contributionJson)) {
            return false;
        }
        try {
            JsonNode root = jsonMapper.readTree(contributionJson);
            if (root == null || !root.isArray()) {
                return false;
            }
            for (JsonNode item : root) {
                if (item != null && item.has("missing") && item.get("missing").booleanValue()) {
                    return true;
                }
            }
            return false;
        } catch (RuntimeException exception) {
            return false;
        }
    }
}
