package com.folypay.risk.event;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.config.properties.RiskPostloanProperties;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskCollectionOutcome;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskPostloanSample;
import com.folypay.risk.domain.vo.CollectionEffectSummaryVo;
import com.folypay.risk.mapper.RiskActionMapper;
import com.folypay.risk.mapper.RiskAlertMapper;
import com.folypay.risk.mapper.RiskCollectionOutcomeMapper;
import com.folypay.risk.mapper.RiskPostloanSampleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 催收结果回流到预警、处置效果及贷后样本，并按观察期成熟后汇总效果。 */
@Service
@RequiredArgsConstructor
public class RiskCollectionEffectService {

    private final RiskAlertMapper alertMapper;
    private final RiskActionMapper actionMapper;
    private final RiskPostloanSampleMapper sampleMapper;
    private final RiskCollectionOutcomeMapper outcomeMapper;
    private final JsonMapper jsonMapper;

    @Autowired(required = false)
    private RiskPostloanProperties properties;

    /** 承诺还款、失联、投诉等结果按事件编号和预警唯一关联，并建立观察期。 */
    public List<RiskCollectionOutcome> record(RiskEvent event) {
        RemoteRiskEventBo payload = jsonMapper.readValue(event.getPayloadData(), RemoteRiskEventBo.class);
        Map<String, Object> snapshot = payload.getContextSnapshot() == null ? Map.of() : payload.getContextSnapshot();
        String result = collectionResult(event.getEventType(), snapshot);
        if (StringUtils.isBlank(result) || "SUGGESTED".equals(result)) {
            return List.of();
        }
        List<RiskAlert> alerts = alerts(event, payload);
        List<RiskCollectionOutcome> outcomes = new ArrayList<>();
        LocalDateTime occurred = event.getOccurredTime() == null ? LocalDateTime.now() : event.getOccurredTime();
        for (RiskAlert alert : alerts) {
            RiskCollectionOutcome existing = outcomeMapper.selectOne(Wrappers.<RiskCollectionOutcome>lambdaQuery()
                .eq(RiskCollectionOutcome::getEventId, event.getEventId())
                .eq(RiskCollectionOutcome::getAlertId, alert.getAlertId()));
            if (existing != null) {
                outcomes.add(existing);
                continue;
            }
            RiskAction action = sourceAction(alert.getAlertId(), payload);
            RiskPostloanSample sample = sample(event, alert, action, payload);
            sampleMapper.insert(sample);
            RiskCollectionOutcome outcome = new RiskCollectionOutcome();
            outcome.setOutcomeId(IdWorker.getId());
            outcome.setEventId(event.getEventId());
            outcome.setAlertId(alert.getAlertId());
            outcome.setActionId(action == null ? null : action.getActionId());
            outcome.setSampleId(sample.getSampleId());
            outcome.setCustomerId(event.getCustomerId());
            outcome.setLoanContractId(event.getLoanContractId());
            outcome.setStrategyVersion(alert.getStrategyVersion());
            outcome.setChannel(sample.getChannel());
            outcome.setCustomerGroup(sample.getCustomerGroup());
            outcome.setCollectionType(string(snapshot.get("collectionType")));
            outcome.setCollectionResult(result);
            Object promise = snapshot.get("promiseDate");
            outcome.setPromiseTime(promise == null || promise.toString().isBlank() ? null
                : LocalDateTime.parse(promise.toString()));
            outcome.setOccurredTime(occurred);
            outcome.setResultSnapshot(event.getPayloadData());
            outcome.setObservationEndTime(sample.getObservationEndTime());
            LocalDateTime now = LocalDateTime.now();
            outcome.setMaturityStatus(now.isBefore(sample.getObservationEndTime()) ? "OBSERVING" : "MATURED");
            if ("MATURED".equals(outcome.getMaturityStatus())) {
                outcome.setMaturedTime(now);
            }
            outcome.setPreRiskScore(alert.getRiskScore());
            outcome.setPostRiskScore(snapshotDecimal(snapshot, "postRiskScore", "currentRiskScore"));
            outcome.setRecoveredAmount(snapshotDecimal(snapshot, "recoveredAmount", "repaidAmount",
                "verifiedAmount", "amount"));
            outcome.setOverdueAmount(snapshotDecimal(snapshot, "overdueAmount"));
            outcomeMapper.insert(outcome);
            updateActionEffect(action, outcome);
            outcomes.add(outcome);
        }
        return outcomes;
    }

    /** 按策略版本、渠道和客群查询处置表现。 */
    public List<RiskCollectionOutcome> queryPerformance(String strategyVersion, String channel, String customerGroup) {
        return queryPerformance(strategyVersion, channel, customerGroup, null);
    }

    /** 按策略版本、渠道、客群和成熟状态查询处置表现。 */
    public List<RiskCollectionOutcome> queryPerformance(String strategyVersion, String channel, String customerGroup,
                                                        String maturityStatus) {
        return outcomeMapper.selectList(Wrappers.<RiskCollectionOutcome>lambdaQuery()
            .eq(StringUtils.isNotBlank(strategyVersion), RiskCollectionOutcome::getStrategyVersion, strategyVersion)
            .eq(StringUtils.isNotBlank(channel), RiskCollectionOutcome::getChannel, channel)
            .eq(StringUtils.isNotBlank(customerGroup), RiskCollectionOutcome::getCustomerGroup, customerGroup)
            .eq(StringUtils.isNotBlank(maturityStatus), RiskCollectionOutcome::getMaturityStatus, maturityStatus)
            .orderByAsc(RiskCollectionOutcome::getOccurredTime)
            .orderByAsc(RiskCollectionOutcome::getOutcomeId));
    }

    /** 将到达观察期的结果标记为成熟，并同步处置动作效果状态；未到期结果保持观察中。 */
    public List<RiskCollectionOutcome> evaluateMaturity(LocalDateTime now) {
        LocalDateTime asOfTime = now == null ? LocalDateTime.now() : now;
        List<RiskCollectionOutcome> due = outcomeMapper.selectList(Wrappers.<RiskCollectionOutcome>lambdaQuery()
            .eq(RiskCollectionOutcome::getMaturityStatus, "OBSERVING")
            .le(RiskCollectionOutcome::getObservationEndTime, asOfTime));
        if (due == null || due.isEmpty()) {
            return List.of();
        }
        List<RiskCollectionOutcome> matured = new ArrayList<>();
        for (RiskCollectionOutcome outcome : due) {
            outcome.setMaturityStatus("MATURED");
            outcome.setMaturedTime(asOfTime);
            if (outcome.getPostRiskScore() == null && outcome.getResultSnapshot() != null) {
                try {
                    RemoteRiskEventBo payload = jsonMapper.readValue(outcome.getResultSnapshot(), RemoteRiskEventBo.class);
                    outcome.setPostRiskScore(snapshotDecimal(payload.getContextSnapshot(),
                        "postRiskScore", "currentRiskScore"));
                } catch (RuntimeException ignored) {
                    // 原始快照缺少可解析的风险分时保持为空，不伪造成熟结论
                }
            }
            outcomeMapper.updateById(outcome);
            if (outcome.getActionId() != null) {
                RiskAction action = actionMapper.selectById(outcome.getActionId());
                if (action != null) {
                    action.setEffectStatus("MATURED");
                    actionMapper.updateById(action);
                }
            }
            matured.add(outcome);
        }
        return matured;
    }

    /** 按策略版本、渠道和客群比较已成熟处置的前后风险与回收表现，未成熟结果仅计入观察中。 */
    public List<CollectionEffectSummaryVo> queryEffectSummary(String strategyVersion, String channel,
                                                              String customerGroup, LocalDateTime asOfTime) {
        List<RiskCollectionOutcome> outcomes = queryPerformance(strategyVersion, channel, customerGroup);
        LocalDateTime evalTime = asOfTime == null ? LocalDateTime.now() : asOfTime;
        Map<String, EffectAccumulator> groups = new LinkedHashMap<>();
        if (outcomes != null) {
            for (RiskCollectionOutcome outcome : outcomes) {
                if (outcome == null) {
                    continue;
                }
                String key = text(outcome.getStrategyVersion()) + "|" + text(outcome.getChannel()) + "|"
                    + text(outcome.getCustomerGroup());
                EffectAccumulator acc = groups.computeIfAbsent(key, ignored -> new EffectAccumulator(
                    outcome.getStrategyVersion(), outcome.getChannel(), outcome.getCustomerGroup()));
                acc.add(outcome, evalTime);
            }
        }
        List<CollectionEffectSummaryVo> result = new ArrayList<>();
        for (EffectAccumulator acc : groups.values()) {
            result.add(acc.toVo());
        }
        result.sort((left, right) -> (text(left.getStrategyVersion()) + "|" + text(left.getChannel()) + "|"
            + text(left.getCustomerGroup())).compareTo(text(right.getStrategyVersion()) + "|"
            + text(right.getChannel()) + "|" + text(right.getCustomerGroup())));
        return result;
    }

    private List<RiskAlert> alerts(RiskEvent event, RemoteRiskEventBo payload) {
        Map<String, Object> snapshot = payload.getContextSnapshot() == null ? Map.of() : payload.getContextSnapshot();
        Object alertId = snapshot.get("riskAlertId");
        if (alertId != null) {
            RiskAlert alert = alertMapper.selectById(Long.valueOf(alertId.toString()));
            return alert == null ? List.of() : List.of(alert);
        }
        return alertMapper.selectList(Wrappers.<RiskAlert>lambdaQuery()
            .eq(RiskAlert::getLoanContractId, event.getLoanContractId())
            .orderByDesc(RiskAlert::getLastAlertTime)
            .orderByDesc(RiskAlert::getAlertId));
    }

    private RiskAction sourceAction(Long alertId, RemoteRiskEventBo payload) {
        Map<String, Object> snapshot = payload.getContextSnapshot() == null ? Map.of() : payload.getContextSnapshot();
        Object requestId = snapshot.get("riskActionRequestId");
        if (requestId != null && StringUtils.isNotBlank(requestId.toString())) {
            RiskAction source = actionMapper.selectOne(Wrappers.<RiskAction>lambdaQuery()
                .eq(RiskAction::getActionRequestId, requestId.toString())
                .eq(RiskAction::getAlertId, alertId));
            if (source != null) {
                return source;
            }
        }
        return latestCollectionAction(alertId);
    }

    private RiskAction latestCollectionAction(Long alertId) {
        return actionMapper.selectOne(Wrappers.<RiskAction>lambdaQuery()
            .eq(RiskAction::getAlertId, alertId)
            .eq(RiskAction::getActionType, "COLLECTION")
            .orderByDesc(RiskAction::getActionId)
            .last("limit 1"));
    }

    private RiskPostloanSample sample(RiskEvent event, RiskAlert alert, RiskAction action, RemoteRiskEventBo payload) {
        Map<String, Object> snapshot = payload.getContextSnapshot() == null ? Map.of() : payload.getContextSnapshot();
        Map<String, Object> extensions = payload.getExtensions() == null ? Map.of() : payload.getExtensions();
        LocalDateTime occurred = event.getOccurredTime() == null ? LocalDateTime.now() : event.getOccurredTime();
        LocalDateTime observationEnd = occurred.plusDays(observationDays());
        RiskPostloanSample sample = new RiskPostloanSample();
        sample.setSampleId(IdWorker.getId());
        sample.setSampleNo("PS" + IdWorker.getId());
        sample.setDecisionId(alert.getDecisionId());
        sample.setSourceEventId(event.getEventId());
        sample.setActionId(action == null ? null : action.getActionId());
        sample.setCustomerId(event.getCustomerId());
        sample.setBizType(event.getBizType());
        sample.setBizId(event.getBizId());
        sample.setCreditContractId(event.getCreditContractId());
        sample.setLoanContractId(event.getLoanContractId());
        sample.setSampleType("ORIGINAL");
        sample.setObservationTime(occurred);
        sample.setObservationStartTime(occurred);
        sample.setObservationEndTime(observationEnd);
        sample.setPerformanceStartTime(occurred);
        sample.setPerformanceEndTime(observationEnd);
        sample.setPointInTimeStatus("PASSED");
        sample.setSampleStatus("ACTIVE");
        sample.setRejectFlag("N");
        sample.setSampleWeight(BigDecimal.ONE);
        sample.setChannel(string(extensions.get("channel")));
        sample.setCustomerGroup(string(extensions.get("customerGroup")));
        sample.setRemark("贷后催收效果样本,预警:" + alert.getAlertNo() + ",观察期至:" + observationEnd);
        return sample;
    }

    private void updateActionEffect(RiskAction action, RiskCollectionOutcome outcome) {
        if (action == null) {
            return;
        }
        action.setEffectStatus("OBSERVING");
        action.setEffectObservationEnd(outcome.getObservationEndTime());
        action.setEffectResult(jsonMapper.writeValueAsString(Map.of(
            "eventId", outcome.getEventId(), "collectionResult", outcome.getCollectionResult(),
            "sampleId", outcome.getSampleId(), "alertId", outcome.getAlertId(),
            "maturityStatus", outcome.getMaturityStatus(),
            "observationEndTime", outcome.getObservationEndTime().toString())));
        actionMapper.updateById(action);
    }

    private String collectionResult(String eventType, Map<String, Object> snapshot) {
        Object result = snapshot.get("collectionResult");
        if (result != null && !result.toString().isBlank()) {
            return result.toString();
        }
        if ("LOST_CONTACT".equals(eventType)) {
            return "LOST_CONTACT";
        }
        if ("COMPLAINT".equals(eventType)) {
            return "COMPLAINT";
        }
        if ("PROMISE_KEPT".equals(eventType)) {
            return "PROMISE_KEPT";
        }
        if ("PROMISE_BROKEN".equals(eventType)) {
            return "PROMISE_BROKEN";
        }
        Object structured = snapshot.get("structuredResult");
        return structured == null ? "" : structured.toString();
    }

    private BigDecimal snapshotDecimal(Map<String, Object> snapshot, String... keys) {
        if (snapshot == null) {
            return null;
        }
        for (String key : keys) {
            Object value = snapshot.get(key);
            if (value != null && !value.toString().isBlank()) {
                try {
                    return new BigDecimal(value.toString());
                } catch (NumberFormatException ignored) {
                    // 非金额字段忽略，继续查找下一个可能字段
                }
            }
        }
        return null;
    }

    private int observationDays() {
        return properties == null ? 30 : Math.max(1, properties.getObservationDays());
    }

    private String string(Object value) {
        return value == null ? "" : value.toString();
    }

    private String text(String value) {
        return value == null ? "" : value;
    }

    private BigDecimal zero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private class EffectAccumulator {
        private final String strategyVersion;
        private final String channel;
        private final String customerGroup;
        private long total;
        private long matured;
        private long observing;
        private long kept;
        private long broken;
        private long lostContact;
        private long complaint;
        private BigDecimal recovered = BigDecimal.ZERO;
        private BigDecimal overdue = BigDecimal.ZERO;
        private BigDecimal preSum = BigDecimal.ZERO;
        private long preCount;
        private BigDecimal postSum = BigDecimal.ZERO;
        private long postCount;

        private EffectAccumulator(String strategyVersion, String channel, String customerGroup) {
            this.strategyVersion = strategyVersion;
            this.channel = channel;
            this.customerGroup = customerGroup;
        }

        private void add(RiskCollectionOutcome outcome, LocalDateTime evalTime) {
            total++;
            boolean isMatured = "MATURED".equals(outcome.getMaturityStatus())
                || outcome.getObservationEndTime() != null
                && !evalTime.isBefore(outcome.getObservationEndTime());
            if (!isMatured) {
                observing++;
                return;
            }
            matured++;
            String result = text(outcome.getCollectionResult());
            if ("PROMISE_KEPT".equals(result) || "KEPT".equals(result)) {
                kept++;
            } else if ("PROMISE_BROKEN".equals(result) || "BROKEN".equals(result)) {
                broken++;
            } else if ("LOST_CONTACT".equals(result)) {
                lostContact++;
            } else if ("COMPLAINT".equals(result)) {
                complaint++;
            }
            recovered = recovered.add(zero(outcome.getRecoveredAmount()));
            overdue = overdue.add(zero(outcome.getOverdueAmount()));
            if (outcome.getPreRiskScore() != null) {
                preSum = preSum.add(outcome.getPreRiskScore());
                preCount++;
            }
            if (outcome.getPostRiskScore() != null) {
                postSum = postSum.add(outcome.getPostRiskScore());
                postCount++;
            }
        }

        private CollectionEffectSummaryVo toVo() {
            CollectionEffectSummaryVo vo = new CollectionEffectSummaryVo();
            vo.setStrategyVersion(strategyVersion);
            vo.setChannel(channel);
            vo.setCustomerGroup(customerGroup);
            vo.setTotalCount(total);
            vo.setMaturedCount(matured);
            vo.setObservingCount(observing);
            vo.setPromiseKeptCount(kept);
            vo.setPromiseBrokenCount(broken);
            vo.setLostContactCount(lostContact);
            vo.setComplaintCount(complaint);
            vo.setRecoveredAmount(recovered.setScale(2, RoundingMode.HALF_UP));
            vo.setOverdueAmount(overdue.setScale(2, RoundingMode.HALF_UP));
            vo.setRecoveryRate(overdue.signum() == 0 ? BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP)
                : recovered.divide(overdue, 4, RoundingMode.HALF_UP));
            if (preCount > 0) {
                vo.setAvgPreRiskScore(preSum.divide(BigDecimal.valueOf(preCount), 2, RoundingMode.HALF_UP));
            }
            if (postCount > 0) {
                vo.setAvgPostRiskScore(postSum.divide(BigDecimal.valueOf(postCount), 2, RoundingMode.HALF_UP));
            }
            if (vo.getAvgPreRiskScore() != null && vo.getAvgPostRiskScore() != null) {
                vo.setAvgRiskChange(vo.getAvgPostRiskScore().subtract(vo.getAvgPreRiskScore())
                    .setScale(2, RoundingMode.HALF_UP));
            }
            return vo;
        }
    }
}
