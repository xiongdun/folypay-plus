package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.DesensitizedUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 模型调用解释：返回分项贡献、贡献方向、主要影响变量、原因码与版本证据；
 * 不返回原始输入报文，敏感变量按访问权限脱敏。
 */
@RequiredArgsConstructor
@Service
public class ModelExplanationService {

    private static final Set<String> SENSITIVE_TOKENS = Set.of("phone", "mobile", "idcard", "id_card", "identity",
        "name", "email", "address", "bank", "card", "account", "document", "passport", "imei", "deviceid",
        "device_id", "curp", "rfc");
    private static final int DEFAULT_TOP_N = 5;

    private final RiskDecisionModelMapper decisionModelMapper;
    private final JsonMapper jsonMapper;

    public ModelExplanation explain(Long decisionId, boolean sensitiveAllowed) {
        return explain(decisionId, sensitiveAllowed, DEFAULT_TOP_N);
    }

    public ModelExplanation explain(Long decisionId, boolean sensitiveAllowed, int topN) {
        if (decisionId == null) {
            throw new ServiceException("模型解释缺少决策ID");
        }
        int limit = Math.max(1, Math.min(topN <= 0 ? DEFAULT_TOP_N : topN, 20));
        List<RiskDecisionModel> evidenceRows = decisionModelMapper.selectByDecisionId(decisionId);
        if (evidenceRows == null || evidenceRows.isEmpty()) {
            throw new ServiceException("未找到决策模型调用证据: " + decisionId);
        }
        List<ModelEvidenceExplanation> models = new ArrayList<>();
        for (RiskDecisionModel evidence : evidenceRows) {
            if (evidence != null) {
                models.add(explainEvidence(evidence, sensitiveAllowed, limit));
            }
        }
        return new ModelExplanation(decisionId, models);
    }

    private ModelEvidenceExplanation explainEvidence(RiskDecisionModel evidence, boolean sensitiveAllowed,
                                                     int topN) {
        List<ModelContributionExplanation> contributions = parseContributions(evidence.getContributionJson(),
            sensitiveAllowed);
        List<String> topVariables = contributions.stream()
            .sorted(Comparator.comparing((ModelContributionExplanation item) ->
                item.contribution() == null ? BigDecimal.ZERO : item.contribution().abs()).reversed())
            .map(ModelContributionExplanation::variableCode)
            .filter(StringUtils::isNotBlank)
            .distinct()
            .limit(topN)
            .toList();
        long missing = contributions.stream().filter(ModelContributionExplanation::missing).count();
        return new ModelEvidenceExplanation(evidence.getDecisionModelId(), evidence.getDecisionId(),
            evidence.getNodeRecordId(), evidence.getCallSeq(), evidence.getModelId(),
            evidence.getModelVersionId(), evidence.getModelCode(), evidence.getModelVersion(),
            evidence.getArtifactHash(), evidence.getEngineVersion(), parseServiceVersion(evidence.getOutputData()),
            evidence.getScore(), evidence.getRiskLevel(), parseReasonCodes(evidence.getReasonCode()), contributions,
            topVariables, (int) missing, evidence.getModelStatus(), evidence.getDegradeCode(),
            evidence.getCostTime());
    }

    private List<ModelContributionExplanation> parseContributions(String contributionJson, boolean sensitiveAllowed) {
        if (StringUtils.isBlank(contributionJson)) {
            return List.of();
        }
        try {
            JsonNode root = jsonMapper.readTree(contributionJson);
            if (root == null || !root.isArray()) {
                return List.of();
            }
            List<ModelContributionExplanation> result = new ArrayList<>();
            for (JsonNode item : root) {
                if (item == null || !item.isObject()) {
                    continue;
                }
                String variableCode = text(item, "variableCode");
                if (StringUtils.isBlank(variableCode)) {
                    continue;
                }
                BigDecimal contribution = decimal(item, "contribution");
                BigDecimal weight = decimal(item, "weight");
                boolean sensitive = !sensitiveAllowed && isSensitiveVariable(variableCode);
                String displayedCode = sensitive
                    ? DesensitizedUtils.maskHighSecurity(variableCode.trim(), 0, 0) : variableCode.trim();
                String direction = contribution == null || contribution.signum() == 0 ? "NEUTRAL"
                    : contribution.signum() > 0 ? "POSITIVE" : "NEGATIVE";
                result.add(new ModelContributionExplanation(displayedCode, text(item, "binCode"), contribution,
                    weight, direction, StringUtils.blankToDefault(text(item, "reasonCode"), ""),
                    item.has("missing") && item.get("missing").booleanValue(), sensitive));
            }
            return result;
        } catch (RuntimeException exception) {
            return List.of();
        }
    }

    private List<String> parseReasonCodes(String reasonCode) {
        if (StringUtils.isBlank(reasonCode)) {
            return List.of();
        }
        Set<String> codes = new LinkedHashSet<>();
        for (String part : reasonCode.split(",")) {
            if (StringUtils.isNotBlank(part)) {
                codes.add(part.trim());
            }
        }
        return List.copyOf(codes);
    }

    private String parseServiceVersion(String outputData) {
        if (StringUtils.isBlank(outputData)) {
            return null;
        }
        try {
            JsonNode root = jsonMapper.readTree(outputData);
            if (root == null || !root.isObject()) {
                return null;
            }
            return text(root, "serviceVersion");
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private boolean isSensitiveVariable(String variableCode) {
        String normalized = variableCode.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "");
        for (String token : SENSITIVE_TOKENS) {
            if (normalized.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }

    private BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.isNumber() ? value.decimalValue() : null;
    }
}
