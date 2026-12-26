package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.bo.RiskModelFairnessEvidenceBo;
import com.folypay.risk.mapper.RiskModelValidationMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 模型公平性证据保存与查询：绑定制品哈希与报告，结论不通过时作为发布门禁失败证据并阻止上线。
 */
@RequiredArgsConstructor
@Service
public class ModelFairnessEvidenceService {

    private static final Set<String> EDITABLE_VERSION_STATUSES = Set.of("DRAFT", "VALIDATING", "PENDING_APPROVAL",
        "REJECTED");

    private final RiskModelVersionMapper modelVersionMapper;
    private final RiskModelValidationMapper validationMapper;
    private final JsonMapper jsonMapper;

    @Transactional(rollbackFor = Exception.class)
    public ModelFairnessEvidence save(RiskModelFairnessEvidenceBo bo) {
        if (bo == null || bo.getModelVersionId() == null) {
            throw new ServiceException("公平性证据缺少模型版本ID");
        }
        RiskModelVersion version = modelVersionMapper.selectById(bo.getModelVersionId());
        if (version == null) {
            throw new ServiceException("模型版本不存在: " + bo.getModelVersionId());
        }
        if (!EDITABLE_VERSION_STATUSES.contains(version.getVersionStatus())) {
            throw new ServiceException("已批准、部署或退役版本不能追加公平性证据");
        }
        if (bo.getValidatorId() == null || StringUtils.isBlank(bo.getProtectedAttribute())
            || StringUtils.isBlank(bo.getGroupsJson()) || bo.getFairnessGap() == null
            || bo.getMaxFairnessGap() == null || bo.getFairnessGap().signum() < 0
            || bo.getMaxFairnessGap().signum() < 0) {
            throw new ServiceException("公平性证据的验证人、受保护属性、群体指标与差异门禁必须完整");
        }
        if (StringUtils.isBlank(bo.getReportUri()) || bo.getReportHash() == null
            || !bo.getReportHash().matches("(?i)[0-9a-f]{64}")) {
            throw new ServiceException("公平性验证报告URI与64位哈希不能为空");
        }
        String groupsJson = normalizeGroups(bo.getGroupsJson());
        boolean passed = bo.getFairnessGap().compareTo(bo.getMaxFairnessGap()) <= 0;
        String status = passed ? "PASSED" : "FAILED";
        String conclusion = StringUtils.isBlank(bo.getConclusion())
            ? (passed ? "群体公平性门禁通过" : "群体公平性差异超过批准上限") : bo.getConclusion().trim();
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("artifactHash", version.getArtifactHash());
        metrics.put("protectedAttribute", bo.getProtectedAttribute().trim());
        metrics.put("groups", jsonMapper.readValue(groupsJson, new TypeReference<List<Map<String, Object>>>() {
        }));
        metrics.put("fairnessGap", bo.getFairnessGap());
        metrics.put("maxFairnessGap", bo.getMaxFairnessGap());
        RiskModelValidation validation = new RiskModelValidation();
        validation.setValidationNo(StringUtils.isBlank(bo.getValidationNo())
            ? "FAIR-" + version.getModelVersionId() + "-" + System.currentTimeMillis()
            : bo.getValidationNo().trim());
        validation.setModelVersionId(version.getModelVersionId());
        validation.setValidationType("FAIRNESS");
        validation.setValidatorId(bo.getValidatorId());
        validation.setDeveloperId(version.getDeveloperId());
        validation.setIndependentFlag(!Objects.equals(bo.getValidatorId(), version.getDeveloperId()) ? "Y" : "N");
        validation.setSampleScope(bo.getProtectedAttribute().trim());
        validation.setOotFlag("N");
        validation.setMetricsJson(jsonMapper.writeValueAsString(metrics));
        validation.setFairnessStatus(status);
        validation.setValidationStatus(status);
        validation.setReportUri(bo.getReportUri().trim());
        validation.setReportHash(bo.getReportHash().trim());
        validation.setConclusion(conclusion);
        validation.setValidatedTime(LocalDateTime.now());
        validation.setDelFlag("0");
        validation.setCreateTime(LocalDateTime.now());
        validation.setUpdateTime(LocalDateTime.now());
        if (validationMapper.insert(validation) <= 0) {
            throw new ServiceException("模型公平性证据保存失败");
        }
        return new ModelFairnessEvidence(validation.getValidationId(), validation.getValidationNo(),
            version.getModelVersionId(), version.getArtifactHash(), bo.getValidatorId(),
            bo.getProtectedAttribute().trim(), groupsJson, bo.getFairnessGap(), bo.getMaxFairnessGap(), status,
            passed, conclusion, validation.getReportUri(), validation.getReportHash(),
            validation.getValidatedTime());
    }

    public List<ModelFairnessEvidence> query(Long modelVersionId) {
        if (modelVersionId == null) {
            throw new ServiceException("公平性证据查询缺少模型版本ID");
        }
        List<RiskModelValidation> rows = validationMapper.selectFairnessByVersionId(modelVersionId);
        List<ModelFairnessEvidence> result = new ArrayList<>();
        if (rows == null) {
            return result;
        }
        for (RiskModelValidation row : rows) {
            if (row == null) {
                continue;
            }
            Map<String, Object> metrics = parseMetrics(row.getMetricsJson());
            BigDecimal gap = decimal(metrics.get("fairnessGap"));
            BigDecimal maxGap = decimal(metrics.get("maxFairnessGap"));
            String groups = metrics.get("groups") == null ? "[]" : jsonMapper.writeValueAsString(metrics.get("groups"));
            result.add(new ModelFairnessEvidence(row.getValidationId(), row.getValidationNo(),
                row.getModelVersionId(), text(metrics.get("artifactHash")), row.getValidatorId(),
                StringUtils.blankToDefault(text(metrics.get("protectedAttribute")), row.getSampleScope()), groups,
                gap, maxGap, row.getFairnessStatus(), "PASSED".equals(row.getFairnessStatus()),
                row.getConclusion(), row.getReportUri(), row.getReportHash(), row.getValidatedTime()));
        }
        return result;
    }

    private String normalizeGroups(String groupsJson) {
        try {
            JsonNode root = jsonMapper.readTree(groupsJson);
            if (root == null || !root.isArray() || root.isEmpty()) {
                throw new ServiceException("公平性群体指标必须为非空数组");
            }
            for (JsonNode item : root) {
                if (item == null || !item.isObject()) {
                    throw new ServiceException("公平性群体指标元素必须为对象");
                }
                String group = item.has("group") ? item.get("group").asString()
                    : item.has("groupName") ? item.get("groupName").asString() : null;
                if (StringUtils.isBlank(group)) {
                    throw new ServiceException("公平性群体指标缺少群体名称");
                }
                boolean hasMetric = false;
                for (String field : List.of("approvalRate", "badRate", "positiveRate", "sampleCount")) {
                    if (item.has(field) && item.get(field).isNumber()) {
                        hasMetric = true;
                    }
                }
                if (!hasMetric) {
                    throw new ServiceException("公平性群体指标缺少数值指标: " + group);
                }
            }
            return jsonMapper.writeValueAsString(root);
        } catch (ServiceException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ServiceException("公平性群体指标JSON不合法", exception);
        }
    }

    private Map<String, Object> parseMetrics(String metricsJson) {
        if (StringUtils.isBlank(metricsJson)) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = jsonMapper.readValue(metricsJson, new TypeReference<>() {
            });
            return parsed == null ? Map.of() : parsed;
        } catch (RuntimeException exception) {
            return Map.of();
        }
    }

    private BigDecimal decimal(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }
}
