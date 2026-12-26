package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskFeatureFact;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.FraudConfirmationBo;
import com.folypay.risk.domain.bo.RiskListEntryBo;
import com.folypay.risk.domain.bo.RiskSampleLabelBo;
import com.folypay.risk.domain.vo.FraudFeedbackResultVo;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.domain.vo.RiskSampleLabelVo;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskFeatureFactMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 欺诈确认回流：将确认欺诈决策关联的设备、手机号、联系人、账户等主体写入观察或挑战名单，
 * 追加欺诈特征事实与关系风险标记，并为样本追加 FRAUD 标签；拒绝样本保持拒绝标志，
 * 不因欺诈确认被标记为好客户，仍按拒绝推断或抽样放行口径参与模型评估。
 */
@Service
@RequiredArgsConstructor
public class FraudFeedbackService {

    public static final String LIST_VERSION = "FRAUD_FEEDBACK_V1";
    public static final String FEATURE_SOURCE = "FRAUD_FEEDBACK";
    public static final String FEATURE_CODE = "FRAUD_CONFIRMED";
    public static final String LABEL_TYPE = "FRAUD";
    public static final String DEFAULT_REASON_CODE = "CONFIRMED_FRAUD";

    private static final Set<String> SUBJECT_TYPES = Set.of(
        "CUSTOMER", "DEVICE", "PHONE", "CONTACT", "BANK_ACCOUNT", "IDENTITY", "ADDRESS", "STORE", "DOCUMENT");
    private static final Set<String> LIST_CATEGORIES = Set.of("OBSERVATION", "CHALLENGE");
    private static final Set<String> RELATION_TYPES = Set.of(
        "DEVICE", "PHONE", "IDENTITY", "ADDRESS", "BANK_ACCOUNT", "CONTACT", "STORE");

    private final RiskDecisionMapper decisionMapper;
    private final IRiskListEntryService listEntryService;
    private final FeatureFactService featureFactService;
    private final RelationNetworkService relationNetworkService;
    private final RiskFeatureFactMapper featureFactMapper;
    private final RiskSampleMapper sampleMapper;
    private final DecisionSampleFlowService decisionSampleFlowService;
    private final IRiskSampleLabelService sampleLabelService;
    private final RiskYDefMapper yDefMapper;
    private final JsonMapper jsonMapper;

    /**
     * 确认欺诈并执行名单、特征、关系与样本标签回流；重复确认保持幂等。
     */
    @Transactional(rollbackFor = Exception.class)
    public FraudFeedbackResultVo confirm(FraudConfirmationBo bo, Long operatorId, String operatorName) {
        if (bo == null || bo.getDecisionId() == null) {
            throw new ServiceException("欺诈确认缺少决策ID");
        }
        RiskDecision decision = decisionMapper.selectById(bo.getDecisionId());
        if (decision == null) {
            throw new ServiceException("欺诈确认决策不存在: " + bo.getDecisionId());
        }
        if (!FinalFlag.Y.getCode().equals(decision.getFinalFlag())) {
            throw new ServiceException("仅已形成最终结论的决策可确认欺诈: " + bo.getDecisionId());
        }
        String source = normalize(bo.getConfirmationSource(), "API");
        String reasonCode = normalize(bo.getReasonCode(), DEFAULT_REASON_CODE);
        String category = normalize(bo.getListCategory(), "OBSERVATION");
        if (!LIST_CATEGORIES.contains(category)) {
            throw new ServiceException("欺诈确认名单分级仅支持OBSERVATION或CHALLENGE，永久名单必须另行审批");
        }
        LocalDateTime now = LocalDateTime.now();
        Map<String, SubjectRef> subjects = collectSubjects(decision, bo);
        if (subjects.isEmpty()) {
            throw new ServiceException("欺诈确认缺少可回流的关联主体: " + bo.getDecisionId());
        }
        List<RiskListEntryVo> entries = new ArrayList<>();
        int inserted = 0;
        for (SubjectRef subject : subjects.values()) {
            RiskListEntryVo existing = existingEntry(subject);
            if (existing != null) {
                entries.add(existing);
                continue;
            }
            RiskListEntryBo entryBo = listEntry(decision, subject, bo, source, reasonCode, category, now);
            if (!Boolean.TRUE.equals(listEntryService.insertByBo(entryBo))) {
                throw new ServiceException("欺诈确认名单回流保存失败: " + subject.type());
            }
            inserted++;
            entries.add(toEntryVo(entryBo));
        }
        int factCount = recordFraudFeatures(decision, subjects, source, reasonCode, operatorId, now);
        int edgeCount = recordRelationRisk(decision, subjects, now);
        SampleFeedback sampleFeedback = recordSampleLabel(decision, reasonCode, source, now);
        FraudFeedbackResultVo result = new FraudFeedbackResultVo();
        result.setDecisionId(decision.getDecisionId());
        result.setConfirmationSource(source);
        result.setReasonCode(reasonCode);
        result.setListEntries(entries);
        result.setFeatureFactCount(factCount);
        result.setRelationEdgeCount(edgeCount);
        result.setSampleId(sampleFeedback.sampleId());
        result.setSampleLabelId(sampleFeedback.labelId());
        result.setSampleLabelType(sampleFeedback.labelType());
        result.setRejectFlag(sampleFeedback.rejectFlag());
        result.setRejectInferenceMethod(sampleFeedback.rejectInferenceMethod());
        result.setDuplicate(inserted == 0 && !sampleFeedback.appended());
        return result;
    }

    private Map<String, SubjectRef> collectSubjects(RiskDecision decision, FraudConfirmationBo bo) {
        Map<String, SubjectRef> result = new LinkedHashMap<>();
        if (decision.getCustomerId() != null) {
            String raw = String.valueOf(decision.getCustomerId());
            addSubject(result, "CUSTOMER", raw, EncryptUtils.encryptBySha256(raw));
        }
        if (bo.getRelatedSubjects() != null) {
            for (Map.Entry<String, List<String>> entry : bo.getRelatedSubjects().entrySet()) {
                String type = StringUtils.blankToDefault(entry.getKey(), "").trim().toUpperCase(Locale.ROOT);
                if (!SUBJECT_TYPES.contains(type)) {
                    throw new ServiceException("不支持的名单回流主体类型: " + entry.getKey());
                }
                if (entry.getValue() == null) {
                    continue;
                }
                for (String value : entry.getValue()) {
                    addSubjectValue(result, type, value);
                }
            }
        }
        List<RiskFeatureFact> decisionFacts = featureFactMapper.selectBySource("DECISION",
            String.valueOf(decision.getDecisionId()));
        if (decisionFacts != null) {
            for (RiskFeatureFact fact : decisionFacts) {
                if (fact == null || StringUtils.isBlank(fact.getSubjectType())
                    || StringUtils.isBlank(fact.getSubjectHash())) {
                    continue;
                }
                addSubject(result, fact.getSubjectType().trim().toUpperCase(Locale.ROOT),
                    null, fact.getSubjectHash().trim());
            }
        }
        return result;
    }

    private void addSubjectValue(Map<String, SubjectRef> result, String type, String value) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        String trimmed = value.trim();
        if (isSha256(trimmed)) {
            addSubject(result, type, null, trimmed.toLowerCase(Locale.ROOT));
        } else {
            addSubject(result, type, trimmed, EncryptUtils.encryptBySha256(trimmed));
        }
    }

    private void addSubject(Map<String, SubjectRef> result, String type, String rawValue, String hash) {
        if (StringUtils.isBlank(type) || !SUBJECT_TYPES.contains(type) || StringUtils.isBlank(hash)) {
            return;
        }
        result.putIfAbsent(type + ":" + hash, new SubjectRef(type, hash, rawValue));
    }

    private RiskListEntryVo existingEntry(SubjectRef subject) {
        RiskListEntryBo query = new RiskListEntryBo();
        query.setSubjectType(subject.type());
        query.setSubjectHash(subject.hash());
        query.setListVersion(LIST_VERSION);
        List<RiskListEntryVo> existing = listEntryService.queryList(query);
        if (existing == null) {
            return null;
        }
        return existing.stream().filter(item -> item != null).findFirst().orElse(null);
    }

    private RiskListEntryBo listEntry(RiskDecision decision, SubjectRef subject, FraudConfirmationBo bo,
                                      String source, String reasonCode, String category, LocalDateTime now) {
        RiskListEntryBo entry = new RiskListEntryBo();
        entry.setListType("GRAY");
        entry.setSubjectType(subject.type());
        entry.setSubjectValue(subject.rawValue());
        entry.setSubjectHash(subject.hash());
        entry.setSourceType("STRATEGY");
        entry.setSourceCode(FEATURE_CODE);
        entry.setSourceRecordId(String.valueOf(decision.getDecisionId()));
        entry.setReasonCode(reasonCode);
        entry.setReason("confirmed fraud decision " + decision.getDecisionId() + ";source=" + source
            + (StringUtils.isBlank(bo.getReason()) ? "" : ";reason=" + bo.getReason().trim()));
        entry.setListVersion(LIST_VERSION);
        entry.setStrategyAction("CHALLENGE".equals(category) ? "MANUAL" : "NONE");
        entry.setEffectiveTime(now);
        entry.setExpireTime(bo.getExpireTime() != null ? bo.getExpireTime()
            : now.plusDays("CHALLENGE".equals(category) ? 180 : 90));
        entry.setEntryStatus("ACTIVE");
        entry.setListCategory(category);
        entry.setAppealStatus("NONE");
        entry.setReviewRequiredFlag("N");
        return entry;
    }

    private RiskListEntryVo toEntryVo(RiskListEntryBo bo) {
        RiskListEntryVo vo = new RiskListEntryVo();
        vo.setEntryId(bo.getEntryId());
        vo.setListType(bo.getListType());
        vo.setSubjectType(bo.getSubjectType());
        vo.setSubjectValue(bo.getSubjectValue());
        vo.setSubjectHash(bo.getSubjectHash());
        vo.setSourceType(bo.getSourceType());
        vo.setSourceCode(bo.getSourceCode());
        vo.setSourceRecordId(bo.getSourceRecordId());
        vo.setReasonCode(bo.getReasonCode());
        vo.setReason(bo.getReason());
        vo.setListVersion(bo.getListVersion());
        vo.setStrategyAction(bo.getStrategyAction());
        vo.setEffectiveTime(bo.getEffectiveTime());
        vo.setExpireTime(bo.getExpireTime());
        vo.setEntryStatus(bo.getEntryStatus());
        vo.setListCategory(bo.getListCategory());
        vo.setAppealStatus(bo.getAppealStatus());
        vo.setReviewRequiredFlag(bo.getReviewRequiredFlag());
        return vo;
    }

    private int recordFraudFeatures(RiskDecision decision, Map<String, SubjectRef> subjects, String source,
                                    String reasonCode, Long operatorId, LocalDateTime now) {
        int count = 0;
        for (SubjectRef subject : subjects.values()) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("fraud", true);
            value.put("confirmedFraud", true);
            value.put("decisionId", decision.getDecisionId());
            value.put("subjectType", subject.type());
            value.put("reasonCode", reasonCode);
            value.put("confirmationSource", source);
            if (operatorId != null) {
                value.put("operatorId", operatorId);
            }
            RiskFeatureFact fact = new RiskFeatureFact();
            fact.setSubjectType(subject.type());
            fact.setSubjectHash(subject.hash());
            fact.setFactType("RELATION");
            fact.setFactCode(FEATURE_CODE);
            fact.setEventTime(now);
            fact.setAvailableTime(now);
            fact.setSourceType(FEATURE_SOURCE);
            fact.setSourceId(String.valueOf(decision.getDecisionId()));
            fact.setBizApplyId(decision.getBizId());
            fact.setCustomerId(decision.getCustomerId());
            fact.setAmount(decision.getSuggestAmount());
            fact.setValueJson(jsonMapper.writeValueAsString(value));
            fact.setDataVersion(StringUtils.blankToDefault(decision.getOfflineDataVersion(), ""));
            fact.setIdempotencyKey("FRAUD_CONFIRMED:" + decision.getDecisionId() + ":" + subject.type()
                + ":" + subject.hash());
            featureFactService.record(fact);
            count++;
        }
        return count;
    }

    private int recordRelationRisk(RiskDecision decision, Map<String, SubjectRef> subjects, LocalDateTime now) {
        if (decision.getCustomerId() == null) {
            return 0;
        }
        int edgeCount = 0;
        for (SubjectRef subject : subjects.values()) {
            if ("CUSTOMER".equals(subject.type()) || !RELATION_TYPES.contains(subject.type())) {
                continue;
            }
            RelationMaintenanceResult result = relationNetworkService.maintain(decision.getCustomerId(),
                decision.getBizId(), decision.getDecisionId(), FEATURE_SOURCE,
                String.valueOf(decision.getDecisionId()), now, Map.of(subject.type(), subject.hash()),
                "Y", "FRAUD");
            if (result != null) {
                edgeCount += result.edgesCreated() + result.edgesUpdated();
            }
        }
        return edgeCount;
    }

    private SampleFeedback recordSampleLabel(RiskDecision decision, String reasonCode, String source,
                                             LocalDateTime now) {
        RiskSample sample = sample(decision);
        if (sample == null || sample.getSampleId() == null) {
            throw new ServiceException("欺诈确认回流缺少可回流样本: " + decision.getDecisionId());
        }
        List<RiskSampleLabelVo> labels = sampleLabelService.queryBySampleId(sample.getSampleId());
        if (labels != null) {
            RiskSampleLabelVo existing = labels.stream()
                .filter(label -> label != null && LABEL_TYPE.equals(label.getLabelType()))
                .findFirst().orElse(null);
            if (existing != null) {
                return new SampleFeedback(sample, existing.getLabelId(), existing.getLabelType(), false);
            }
        }
        RiskYDef yDef = yDefMapper.selectLatestPublished();
        if (yDef == null) {
            throw new ServiceException("欺诈确认回流缺少已发布Y定义");
        }
        RiskSampleLabelBo labelBo = new RiskSampleLabelBo();
        labelBo.setSampleId(sample.getSampleId());
        labelBo.setYDefId(yDef.getYDefId());
        labelBo.setLabelType(LABEL_TYPE);
        labelBo.setLabelValue(reasonCode);
        labelBo.setNumericValue(BigDecimal.ONE);
        labelBo.setSourceEventId("FRAUD:" + decision.getDecisionId());
        labelBo.setRemark("confirmedFraud decisionId=" + decision.getDecisionId() + ";source=" + source
            + ";time=" + now);
        RiskSampleLabelVo label = sampleLabelService.append(labelBo);
        if (label == null) {
            throw new ServiceException("欺诈确认样本标签回流失败: " + sample.getSampleId());
        }
        return new SampleFeedback(sample, label.getLabelId(), label.getLabelType(), true);
    }

    private RiskSample sample(RiskDecision decision) {
        List<RiskSample> samples = sampleMapper.selectByDecisionId(decision.getDecisionId());
        if (samples == null || samples.isEmpty()) {
            samples = new ArrayList<>();
            RiskSample generated = decisionSampleFlowService.generateFromDecision(decision);
            if (generated != null) {
                samples.add(generated);
            }
        }
        if (samples.isEmpty()) {
            return null;
        }
        boolean rejected = RiskResult.REJECT.getCode().equalsIgnoreCase(decision.getRiskResult());
        return samples.stream()
            .filter(sample -> sample != null && sample.getSampleId() != null)
            .filter(sample -> rejected ? "Y".equals(sample.getRejectFlag()) : !"Y".equals(sample.getRejectFlag()))
            .findFirst()
            .orElse(samples.getFirst());
    }

    private boolean isSha256(String value) {
        return value != null && value.matches("^[0-9a-fA-F]{64}$");
    }

    private String normalize(String value, String defaultValue) {
        return StringUtils.isBlank(value) ? defaultValue : value.trim().toUpperCase(Locale.ROOT);
    }

    private record SubjectRef(String type, String hash, String rawValue) {
    }

    private record SampleFeedback(RiskSample sample, Long labelId, String labelType, boolean appended) {
        Long sampleId() {
            return sample == null ? null : sample.getSampleId();
        }

        String rejectFlag() {
            return sample == null ? "" : StringUtils.blankToDefault(sample.getRejectFlag(), "");
        }

        String rejectInferenceMethod() {
            return sample == null ? "" : StringUtils.blankToDefault(sample.getRejectInferenceMethod(), "");
        }
    }
}
