package com.folypay.risk.event;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskCollectionOutcome;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.RiskPostloanSample;
import com.folypay.risk.mapper.RiskActionMapper;
import com.folypay.risk.mapper.RiskAlertMapper;
import com.folypay.risk.mapper.RiskCollectionOutcomeMapper;
import com.folypay.risk.mapper.RiskPostloanSampleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 催收结果回流到预警、处置效果及贷后样本。 */
@Service
@RequiredArgsConstructor
public class RiskCollectionEffectService {

    private final RiskAlertMapper alertMapper;
    private final RiskActionMapper actionMapper;
    private final RiskPostloanSampleMapper sampleMapper;
    private final RiskCollectionOutcomeMapper outcomeMapper;
    private final JsonMapper jsonMapper;

    /** 承诺还款、失联等结果按事件编号和预警唯一关联。 */
    public List<RiskCollectionOutcome> record(RiskEvent event) {
        RemoteRiskEventBo payload = jsonMapper.readValue(event.getPayloadData(), RemoteRiskEventBo.class);
        String result = string(payload.getContextSnapshot().get("collectionResult"));
        if (StringUtils.isBlank(result) || "SUGGESTED".equals(result)) {
            return List.of();
        }
        List<RiskAlert> alerts = alerts(event, payload);
        List<RiskCollectionOutcome> outcomes = new ArrayList<>();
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
            outcome.setCollectionType(string(payload.getContextSnapshot().get("collectionType")));
            outcome.setCollectionResult(result);
            Object promise = payload.getContextSnapshot().get("promiseDate");
            outcome.setPromiseTime(promise == null ? null : LocalDateTime.parse(promise.toString()));
            outcome.setOccurredTime(event.getOccurredTime());
            outcome.setResultSnapshot(event.getPayloadData());
            outcomeMapper.insert(outcome);
            updateActionEffect(action, outcome);
            outcomes.add(outcome);
        }
        return outcomes;
    }

    /** 按策略版本、渠道和客群查询处置表现。 */
    public List<RiskCollectionOutcome> queryPerformance(String strategyVersion, String channel, String customerGroup) {
        return outcomeMapper.selectList(Wrappers.<RiskCollectionOutcome>lambdaQuery()
            .eq(StringUtils.isNotBlank(strategyVersion), RiskCollectionOutcome::getStrategyVersion, strategyVersion)
            .eq(StringUtils.isNotBlank(channel), RiskCollectionOutcome::getChannel, channel)
            .eq(StringUtils.isNotBlank(customerGroup), RiskCollectionOutcome::getCustomerGroup, customerGroup)
            .orderByAsc(RiskCollectionOutcome::getOccurredTime)
            .orderByAsc(RiskCollectionOutcome::getOutcomeId));
    }

    private List<RiskAlert> alerts(RiskEvent event, RemoteRiskEventBo payload) {
        Object alertId = payload.getContextSnapshot().get("riskAlertId");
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
        Object requestId = payload.getContextSnapshot().get("riskActionRequestId");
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
        sample.setObservationTime(event.getOccurredTime());
        sample.setObservationStartTime(event.getOccurredTime());
        sample.setObservationEndTime(event.getOccurredTime());
        sample.setPerformanceStartTime(event.getOccurredTime());
        sample.setPerformanceEndTime(event.getOccurredTime().plusDays(30));
        sample.setPointInTimeStatus("PASSED");
        sample.setSampleStatus("ACTIVE");
        sample.setRejectFlag("N");
        sample.setSampleWeight(BigDecimal.ONE);
        sample.setChannel(string(payload.getExtensions().get("channel")));
        sample.setCustomerGroup(string(payload.getExtensions().get("customerGroup")));
        sample.setRemark("贷后催收效果样本,预警:" + alert.getAlertNo());
        return sample;
    }

    private void updateActionEffect(RiskAction action, RiskCollectionOutcome outcome) {
        if (action == null) {
            return;
        }
        action.setEffectStatus("OBSERVING");
        action.setEffectObservationEnd(outcome.getOccurredTime().plusDays(30));
        action.setEffectResult(jsonMapper.writeValueAsString(Map.of(
            "eventId", outcome.getEventId(), "collectionResult", outcome.getCollectionResult(),
            "sampleId", outcome.getSampleId(), "alertId", outcome.getAlertId())));
        actionMapper.updateById(action);
    }

    private String string(Object value) {
        return value == null ? "" : value.toString();
    }
}
