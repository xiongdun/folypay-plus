package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.variable.RelatedSubjectFeatureResult;
import com.folypay.risk.domain.RiskFeatureFact;
import com.folypay.risk.mapper.RiskFeatureFactMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 跨申请与关联主体特征计算服务：基于设备、手机号、证件、联系人、地址、银行账户和门店事实，
 * 按决策时点截断并去重统计关联申请、客户、历史风险结果及首次/最近出现时间。
 */
@Service
@RequiredArgsConstructor
public class RelatedSubjectFeatureService {

    /** 支持的关联主体类型。 */
    public static final Set<String> SUPPORTED_SUBJECT_TYPES = Set.of(
        "CUSTOMER", "DEVICE", "PHONE", "IDENTITY", "CONTACT", "ADDRESS", "BANK_ACCOUNT", "STORE");

    private static final Set<String> PASS_RESULTS = Set.of("PASS", "APPROVE", "APPROVED", "ACCEPT", "ACCEPTED");
    private static final Set<String> REJECT_RESULTS = Set.of("REJECT", "REJECTED", "REFUSE", "REFUSED", "DENY", "DENIED");

    private final RiskFeatureFactMapper featureFactMapper;
    private final JsonMapper jsonMapper;

    /**
     * 计算指定主体在决策时点的跨申请关联特征。
     *
     * @param subjectType  主体类型
     * @param subjectHash  主体哈希
     * @param decisionTime 决策时点，晚于该时点发生或才可用的事实全部排除
     * @return 关联特征结果；新主体返回明确的缺失语义而非伪装成真实零值
     */
    public RelatedSubjectFeatureResult calculate(String subjectType, String subjectHash, LocalDateTime decisionTime) {
        if (StringUtils.isBlank(subjectType) || !SUPPORTED_SUBJECT_TYPES.contains(subjectType)) {
            throw new ServiceException("不支持的关联主体类型: " + subjectType);
        }
        if (StringUtils.isBlank(subjectHash)) {
            throw new ServiceException("关联主体哈希不能为空");
        }
        if (decisionTime == null) {
            throw new ServiceException("关联主体特征缺少决策时点");
        }
        List<RiskFeatureFact> facts = featureFactMapper.selectBySubjectUntil(subjectType, subjectHash, decisionTime);
        return calculateFromFacts(subjectType, subjectHash, decisionTime, facts);
    }

    /** 用已加载事实快照计算关联特征，便于离线批任务与在线解析共享同一实现。 */
    public RelatedSubjectFeatureResult calculateFromFacts(String subjectType, String subjectHash,
                                                          LocalDateTime decisionTime, List<RiskFeatureFact> facts) {
        if (facts == null || facts.isEmpty()) {
            return RelatedSubjectFeatureResult.missing(subjectType, subjectHash);
        }
        Map<String, RiskFeatureFact> uniqueFacts = new LinkedHashMap<>();
        for (RiskFeatureFact fact : facts) {
            if (fact == null || "1".equals(fact.getDelFlag())) {
                continue;
            }
            if (fact.getEventTime() == null || fact.getEventTime().isAfter(decisionTime)) {
                continue;
            }
            if (fact.getAvailableTime() == null || fact.getAvailableTime().isAfter(decisionTime)) {
                continue;
            }
            uniqueFacts.putIfAbsent(factKey(fact), fact);
        }
        if (uniqueFacts.isEmpty()) {
            return RelatedSubjectFeatureResult.missing(subjectType, subjectHash);
        }

        Map<String, ApplicationStat> applications = new LinkedHashMap<>();
        Map<String, RiskFeatureFact> overdueFacts = new LinkedHashMap<>();
        Map<String, RiskFeatureFact> fraudFacts = new LinkedHashMap<>();
        Set<Long> customers = new java.util.LinkedHashSet<>();
        for (RiskFeatureFact fact : uniqueFacts.values()) {
            if (fact.getCustomerId() != null) {
                customers.add(fact.getCustomerId());
            }
            String factType = StringUtils.blankToDefault(fact.getFactType(), "").toUpperCase();
            if ("APPLICATION".equals(factType)) {
                String applicationKey = applicationKey(fact);
                ApplicationStat stat = applications.computeIfAbsent(applicationKey, key -> new ApplicationStat());
                stat.merge(riskResult(fact), fact.getEventTime());
            } else if ("OVERDUE".equals(factType)) {
                overdueFacts.putIfAbsent(businessKey(fact, "OVERDUE"), fact);
            } else if (isFraudFact(fact, factType)) {
                fraudFacts.putIfAbsent(businessKey(fact, "FRAUD"), fact);
            }
        }

        long passCount = 0;
        long rejectCount = 0;
        LocalDateTime firstTime = null;
        LocalDateTime lastTime = null;
        for (ApplicationStat stat : applications.values()) {
            String result = StringUtils.blankToDefault(stat.riskResult, "").toUpperCase();
            if (PASS_RESULTS.contains(result)) {
                passCount++;
            } else if (REJECT_RESULTS.contains(result)) {
                rejectCount++;
            }
            if (stat.firstEventTime != null && (firstTime == null || stat.firstEventTime.isBefore(firstTime))) {
                firstTime = stat.firstEventTime;
            }
            if (stat.lastEventTime != null && (lastTime == null || stat.lastEventTime.isAfter(lastTime))) {
                lastTime = stat.lastEventTime;
            }
        }

        return new RelatedSubjectFeatureResult(
            subjectType,
            subjectHash,
            true,
            "NORMAL",
            "NONE",
            applications.size(),
            customers.size(),
            firstTime,
            lastTime,
            passCount,
            rejectCount,
            overdueFacts.size(),
            fraudFacts.size());
    }

    private String factKey(RiskFeatureFact fact) {
        if (StringUtils.isNotBlank(fact.getIdempotencyKey())) {
            return "IDEM:" + fact.getIdempotencyKey();
        }
        if (fact.getFactId() != null) {
            return "FACT:" + fact.getFactId();
        }
        return "OBJ:" + System.identityHashCode(fact);
    }

    private String applicationKey(RiskFeatureFact fact) {
        if (fact.getBizApplyId() != null) {
            return "APP:" + fact.getBizApplyId();
        }
        return businessKey(fact, "APPLICATION");
    }

    private String businessKey(RiskFeatureFact fact, String prefix) {
        if (StringUtils.isNotBlank(fact.getSourceId())) {
            return prefix + ":SRC:" + StringUtils.blankToDefault(fact.getSourceType(), "") + ":"
                + fact.getSourceId() + ":" + StringUtils.blankToDefault(fact.getFactCode(), "");
        }
        if (fact.getBizApplyId() != null) {
            return prefix + ":APP:" + fact.getBizApplyId() + ":" + StringUtils.blankToDefault(fact.getFactCode(), "");
        }
        return factKey(fact);
    }

    private boolean isFraudFact(RiskFeatureFact fact, String factType) {
        if ("FRAUD".equals(factType)) {
            return true;
        }
        if (!Set.of("BLACKLIST", "BEHAVIOR", "RELATION").contains(factType)) {
            return false;
        }
        if (StringUtils.blankToDefault(fact.getFactCode(), "").toUpperCase().contains("FRAUD")) {
            return true;
        }
        Map<String, Object> values = parseValueJson(fact.getValueJson());
        for (String key : List.of("riskResult", "result", "riskType", "dispositionCode")) {
            Object value = values.get(key);
            if (value != null && String.valueOf(value).toUpperCase().contains("FRAUD")) {
                return true;
            }
        }
        Object fraud = values.get("fraud");
        return Boolean.TRUE.equals(fraud) || "true".equalsIgnoreCase(String.valueOf(fraud));
    }

    private String riskResult(RiskFeatureFact fact) {
        if (StringUtils.isNotBlank(fact.getValueString())) {
            return fact.getValueString();
        }
        Object value = parseValueJson(fact.getValueJson()).get("riskResult");
        return value == null ? "" : String.valueOf(value);
    }

    private Map<String, Object> parseValueJson(String valueJson) {
        if (StringUtils.isBlank(valueJson)) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = jsonMapper.readValue(valueJson, Map.class);
            return parsed == null ? Map.of() : parsed;
        } catch (RuntimeException exception) {
            return Map.of();
        }
    }

    private static final class ApplicationStat {
        private String riskResult = "";
        private LocalDateTime firstEventTime;
        private LocalDateTime lastEventTime;

        private void merge(String result, LocalDateTime eventTime) {
            if (StringUtils.isNotBlank(result)) {
                this.riskResult = result;
            }
            if (eventTime != null) {
                if (firstEventTime == null || eventTime.isBefore(firstEventTime)) {
                    firstEventTime = eventTime;
                }
                if (lastEventTime == null || eventTime.isAfter(lastEventTime)) {
                    lastEventTime = eventTime;
                }
            }
        }
    }
}
