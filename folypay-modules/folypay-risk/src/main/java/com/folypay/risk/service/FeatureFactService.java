package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskFeatureFact;
import com.folypay.risk.mapper.RiskFeatureFactMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 风险特征事实幂等写入服务，所有事实保留事件时点与可用时点。
 */
@Service
@RequiredArgsConstructor
public class FeatureFactService {

    private static final java.util.Set<String> FACT_TYPES = java.util.Set.of(
        "APPLICATION", "DISBURSEMENT", "REPAYMENT", "OVERDUE", "BLACKLIST", "BEHAVIOR", "DEVICE", "RELATION");

    private final RiskFeatureFactMapper featureFactMapper;
    private final JsonMapper jsonMapper;

    /**
     * 幂等写入一条特征事实；相同幂等键返回既有事实，不重复计数。
     *
     * @param fact 特征事实
     * @return 既有或新写入的事实
     */
    public RiskFeatureFact record(RiskFeatureFact fact) {
        validate(fact);
        RiskFeatureFact existing = featureFactMapper.selectByIdempotencyKey(fact.getIdempotencyKey());
        if (existing != null) {
            return existing;
        }
        if (StringUtils.isBlank(fact.getDelFlag())) {
            fact.setDelFlag("0");
        }
        if (StringUtils.isBlank(fact.getCurrency())) {
            fact.setCurrency("MXN");
        }
        if (fact.getCountValue() == null) {
            fact.setCountValue(java.math.BigDecimal.ONE);
        }
        try {
            if (featureFactMapper.insert(fact) <= 0) {
                throw new ServiceException("特征事实保存失败");
            }
            return fact;
        } catch (DuplicateKeyException exception) {
            RiskFeatureFact concurrent = featureFactMapper.selectByIdempotencyKey(fact.getIdempotencyKey());
            if (concurrent != null) {
                return concurrent;
            }
            throw new ServiceException("特征事实幂等键冲突", exception);
        }
    }

    /** 从真实决策生成申请事实，供窗口聚合与关联主体特征复用。 */
    public RiskFeatureFact recordDecision(RiskDecision decision) {
        if (decision == null || decision.getDecisionId() == null || decision.getCustomerId() == null) {
            throw new ServiceException("决策事实缺少决策ID或客户ID");
        }
        String valueJson = jsonMapper.writeValueAsString(Map.of(
            "riskResult", StringUtils.blankToDefault(decision.getRiskResult(), ""),
            "processStatus", StringUtils.blankToDefault(decision.getProcessStatus(), ""),
            "riskScore", decision.getRiskScore() == null ? "" : decision.getRiskScore().toPlainString()));
        RiskFeatureFact fact = new RiskFeatureFact();
        fact.setSubjectType("CUSTOMER");
        fact.setSubjectHash(EncryptUtils.encryptBySha256(String.valueOf(decision.getCustomerId())));
        fact.setFactType("APPLICATION");
        fact.setFactCode(StringUtils.blankToDefault(decision.getSceneCode(), "DECISION"));
        fact.setEventTime(decision.getDecisionTime());
        fact.setAvailableTime(decision.getEndTime() == null ? LocalDateTime.now() : decision.getEndTime());
        fact.setSourceType("DECISION");
        fact.setSourceId(String.valueOf(decision.getDecisionId()));
        fact.setBizApplyId(decision.getBizId());
        fact.setCustomerId(decision.getCustomerId());
        fact.setAmount(decision.getSuggestAmount());
        fact.setValueJson(valueJson);
        fact.setDataVersion(StringUtils.blankToDefault(decision.getOfflineDataVersion(), ""));
        fact.setIdempotencyKey("DECISION:" + decision.getDecisionId() + ":" + decision.getAttemptNo());
        return record(fact);
    }

    /** 为同一次申请补充设备、手机号、证件、联系人、地址、银行账户、门店等关联主体事实。 */
    public java.util.List<RiskFeatureFact> recordRelatedSubjects(RiskDecision decision,
                                                                Map<String, String> subjectHashesByType) {
        if (decision == null || decision.getDecisionId() == null || decision.getCustomerId() == null) {
            throw new ServiceException("关联主体事实缺少决策ID或客户ID");
        }
        if (subjectHashesByType == null || subjectHashesByType.isEmpty()) {
            throw new ServiceException("关联主体事实缺少主体哈希");
        }
        LocalDateTime eventTime = decision.getDecisionTime();
        LocalDateTime availableTime = decision.getEndTime() == null ? eventTime : decision.getEndTime();
        String valueJson = jsonMapper.writeValueAsString(Map.of(
            "riskResult", StringUtils.blankToDefault(decision.getRiskResult(), ""),
            "processStatus", StringUtils.blankToDefault(decision.getProcessStatus(), ""),
            "riskScore", decision.getRiskScore() == null ? "" : decision.getRiskScore().toPlainString()));
        java.util.List<RiskFeatureFact> recorded = new java.util.ArrayList<>();
        for (Map.Entry<String, String> entry : subjectHashesByType.entrySet()) {
            String subjectType = StringUtils.blankToDefault(entry.getKey(), "").toUpperCase();
            if ("CUSTOMER".equals(subjectType)) {
                continue;
            }
            if (!RelatedSubjectFeatureService.SUPPORTED_SUBJECT_TYPES.contains(subjectType)) {
                throw new ServiceException("不支持的关联主体类型: " + entry.getKey());
            }
            if (StringUtils.isBlank(entry.getValue())) {
                throw new ServiceException("关联主体哈希不能为空: " + subjectType);
            }
            RiskFeatureFact fact = new RiskFeatureFact();
            fact.setSubjectType(subjectType);
            fact.setSubjectHash(entry.getValue());
            fact.setFactType("APPLICATION");
            fact.setFactCode(StringUtils.blankToDefault(decision.getSceneCode(), "DECISION"));
            fact.setEventTime(eventTime);
            fact.setAvailableTime(availableTime);
            fact.setSourceType("DECISION");
            fact.setSourceId(String.valueOf(decision.getDecisionId()));
            fact.setBizApplyId(decision.getBizId());
            fact.setCustomerId(decision.getCustomerId());
            fact.setAmount(decision.getSuggestAmount());
            fact.setValueJson(valueJson);
            fact.setDataVersion(StringUtils.blankToDefault(decision.getOfflineDataVersion(), ""));
            fact.setIdempotencyKey("DECISION:" + decision.getDecisionId() + ":" + decision.getAttemptNo()
                + ":" + subjectType + ":" + entry.getValue());
            recorded.add(record(fact));
        }
        return recorded;
    }

    /** 写入信用事件或行为类事实；来源事件缺失必要字段时拒绝。 */
    public RiskFeatureFact recordEvent(String subjectType, String subjectHash, String factType, String factCode,
                                       LocalDateTime eventTime, LocalDateTime availableTime, String sourceType,
                                       String sourceId, String valueJson) {
        RiskFeatureFact fact = new RiskFeatureFact();
        fact.setSubjectType(subjectType);
        fact.setSubjectHash(subjectHash);
        fact.setFactType(factType);
        fact.setFactCode(factCode);
        fact.setEventTime(eventTime);
        fact.setAvailableTime(availableTime);
        fact.setSourceType(sourceType);
        fact.setSourceId(sourceId);
        fact.setValueJson(valueJson);
        fact.setIdempotencyKey(sourceType + ":" + sourceId + ":" + factType + ":" + factCode);
        return record(fact);
    }

    private void validate(RiskFeatureFact fact) {
        if (fact == null || StringUtils.isBlank(fact.getSubjectType()) || StringUtils.isBlank(fact.getSubjectHash())
            || StringUtils.isBlank(fact.getFactType()) || StringUtils.isBlank(fact.getIdempotencyKey())) {
            throw new ServiceException("特征事实主体、类型和幂等键不能为空");
        }
        if (!FACT_TYPES.contains(fact.getFactType())) {
            throw new ServiceException("不支持的特征事实类型: " + fact.getFactType());
        }
        if (fact.getEventTime() == null || fact.getAvailableTime() == null) {
            throw new ServiceException("特征事实必须同时保留事件时点与可用时点");
        }
        if (fact.getAvailableTime().isBefore(fact.getEventTime())) {
            throw new ServiceException("特征事实可用时点不能早于事件时点");
        }
    }
}
