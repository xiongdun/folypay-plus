package com.folypay.risk.event;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.enums.ActionType;
import com.folypay.risk.enums.AlertStatus;
import com.folypay.risk.mapper.RiskAlertMapper;
import com.folypay.risk.service.PostloanStrategyService;
import com.folypay.risk.service.PostloanStrategyService.PostloanStrategyDecision;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 贷后策略执行与预警生成、升级、降级、关闭。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskPostloanService {

    private final RiskAlertMapper alertMapper;
    private final RiskActionApplicationService actionService;
    private final RiskCollectionEffectService collectionEffectService;
    private final PostloanStrategy postloanStrategy;
    private final JsonMapper jsonMapper;

    @Autowired(required = false)
    private PostloanStrategyService postloanStrategyService;

    @Autowired(required = false)
    private com.folypay.risk.service.RiskLimitAdjustmentService limitAdjustmentService;

    /** 执行事件对应策略；晚到事件按重算后的当前风险信号收敛预警，并生成额度调整建议。 */
    public RiskAlert evaluate(RiskEvent event, RiskBehaviorView behavior) {
        RiskAlert result = doEvaluate(event, behavior);
        adviseLimitAdjustment(event, behavior, result);
        return result;
    }

    private RiskAlert doEvaluate(RiskEvent event, RiskBehaviorView behavior) {
        PostloanStrategyDecision decision = assess(event, behavior);
        if ("COLLECTION_RESULT".equals(event.getEventType()) && event.getPayloadData().contains("LOST_CONTACT")) {
            RiskAlert alert = escalate(event, behavior, decision, "催收失联");
            createConfiguredActions(alert, event, decision);
            collectionEffectService.record(event);
            return alert;
        }
        if ("Y".equals(event.getLateFlag())) {
            return "Y".equals(behavior.getCurrentOverdueFlag())
                ? escalate(event, behavior, decision, "晚到事件重算后逾期仍存在")
                : close(event, behavior, decision, "晚到事件重算后风险信号已解除");
        }
        return switch (event.getEventType()) {
            case "OVERDUE" -> {
                RiskAlert alert = escalate(event, behavior, decision, "还款计划逾期");
                createConfiguredActions(alert, event, decision);
                yield alert;
            }
            case "REPAY_VERIFIED" -> "Y".equals(behavior.getCurrentOverdueFlag())
                ? downgrade(event, behavior, decision, "后续还款改善但仍存在逾期")
                : close(event, behavior, decision, "后续还款已解除逾期");
            case "SETTLED" -> close(event, behavior, decision, "借据已结清");
            case "COLLECTION_RESULT" -> {
                collectionEffectService.record(event);
                if (event.getPayloadData().contains("PROMISE_PAY")) {
                    yield downgrade(event, behavior, decision, "客户已承诺还款");
                }
                yield current(event, behavior);
            }
            case "PROMISE_BROKEN" -> {
                RiskAlert alert = escalate(event, behavior, decision, "承诺还款违约");
                createConfiguredActions(alert, event, decision);
                collectionEffectService.record(event);
                yield alert;
            }
            case "PROMISE_KEPT", "EARLY_REPAY" -> {
                collectionEffectService.record(event);
                yield "Y".equals(behavior.getCurrentOverdueFlag())
                    ? downgrade(event, behavior, decision, "还款改善但仍存在逾期")
                    : close(event, behavior, decision, "提前还款或承诺兑现解除风险");
            }
            case "PARTIAL_REPAY" -> {
                collectionEffectService.record(event);
                yield "Y".equals(behavior.getCurrentOverdueFlag())
                    ? downgrade(event, behavior, decision, "部分还款改善但仍存在逾期")
                    : current(event, behavior);
            }
            case "LOAN_EXTENSION" -> {
                collectionEffectService.record(event);
                yield "Y".equals(behavior.getCurrentOverdueFlag())
                    ? escalate(event, behavior, decision, "借据展期且仍存在逾期")
                    : current(event, behavior);
            }
            case "LOST_CONTACT" -> {
                RiskAlert alert = escalate(event, behavior, decision, "确认失联");
                createConfiguredActions(alert, event, decision);
                collectionEffectService.record(event);
                yield alert;
            }
            case "COMPLAINT" -> {
                collectionEffectService.record(event);
                yield current(event, behavior);
            }
            case "CONTACT_CHANGED", "PROMISE_CREATED" -> current(event, behavior);
            default -> current(event, behavior);
        };
    }

    private void adviseLimitAdjustment(RiskEvent event, RiskBehaviorView behavior, RiskAlert alert) {
        if (limitAdjustmentService == null || event == null || behavior == null || alert == null) {
            return;
        }
        if (!java.util.Set.of("OVERDUE", "REPAY_VERIFIED", "SETTLED", "EARLY_REPAY", "PARTIAL_REPAY",
            "PROMISE_KEPT", "PROMISE_BROKEN", "LOST_CONTACT", "COMPLAINT").contains(event.getEventType())) {
            return;
        }
        try {
            limitAdjustmentService.advise(event, behavior, alert);
        } catch (RuntimeException exception) {
            log.warn("risk limit adjustment recommendation skipped, eventId={}", event.getEventId());
        }
    }

    private PostloanStrategyDecision assess(RiskEvent event, RiskBehaviorView behavior) {
        if (postloanStrategyService != null) {
            return postloanStrategyService.assess(event, behavior);
        }
        PostloanStrategy.Assessment legacy = postloanStrategy.assess(event, behavior);
        return new PostloanStrategyDecision(null, null, null, null, PostloanStrategy.VERSION, "LEGACY",
            legacy, List.of(), true, null, null, null, false, false, null, null);
    }

    private RiskAlert escalate(RiskEvent event, RiskBehaviorView behavior,
                               PostloanStrategyDecision decision, String reason) {
        RiskAlert alert = activeAlert(event);
        PostloanStrategy.Assessment assessment = decision.assessment();
        if (alert == null) {
            alert = new RiskAlert();
            alert.setAlertId(IdWorker.getId());
            alert.setAlertNo("AL" + IdWorker.getId());
            alert.setCustomerId(event.getCustomerId());
            alert.setCreditContractId(event.getCreditContractId());
            alert.setLoanContractId(event.getLoanContractId());
            alert.setStrategyVersion(decision.versionNo() == null ? PostloanStrategy.VERSION : decision.versionNo());
            alert.setAlertType("OVERDUE".equals(event.getEventType()) ? "OVERDUE" : "BEHAVIOR");
            alert.setAlertLevel(assessment.level());
            alert.setAlertStatus(AlertStatus.OPEN.getCode());
            alert.setPreviousLevel("");
            alert.setPreviousStatus("");
            alert.setFirstAlertTime(LocalDateTime.now());
            alert.setLevelHistory("[]");
            alert.setStatusHistory("[]");
        } else {
            alert.setPreviousLevel(alert.getAlertLevel());
            alert.setPreviousStatus(alert.getAlertStatus());
            if (rank(assessment.level()) > rank(alert.getAlertLevel())) {
                alert.setAlertLevel(assessment.level());
                alert.setAlertStatus(AlertStatus.ESCALATED.getCode());
            } else if (AlertStatus.CLOSED.getCode().equals(alert.getAlertStatus())) {
                alert.setAlertStatus(AlertStatus.OPEN.getCode());
            }
        }
        fillAssessment(alert, event, behavior, decision, reason);
        alert.setClosedTime(null);
        save(alert);
        appendHistory(alert, reason);
        alertMapper.updateById(alert);
        return alert;
    }

    private RiskAlert downgrade(RiskEvent event, RiskBehaviorView behavior,
                                PostloanStrategyDecision decision, String reason) {
        RiskAlert alert = activeAlert(event);
        if (alert == null) {
            return null;
        }
        alert.setPreviousLevel(alert.getAlertLevel());
        alert.setPreviousStatus(alert.getAlertStatus());
        alert.setAlertLevel(lower(alert.getAlertLevel()));
        alert.setAlertStatus(AlertStatus.DOWNGRADED.getCode());
        fillAssessment(alert, event, behavior, decision, reason);
        alertMapper.updateById(alert);
        appendHistory(alert, reason);
        alertMapper.updateById(alert);
        return alert;
    }

    private RiskAlert close(RiskEvent event, RiskBehaviorView behavior,
                            PostloanStrategyDecision decision, String reason) {
        RiskAlert alert = activeAlert(event);
        if (alert == null) {
            return null;
        }
        alert.setPreviousLevel(alert.getAlertLevel());
        alert.setPreviousStatus(alert.getAlertStatus());
        alert.setAlertStatus(AlertStatus.CLOSED.getCode());
        alert.setClosedTime(LocalDateTime.now());
        fillAssessment(alert, event, behavior, decision, reason);
        alertMapper.updateById(alert);
        appendHistory(alert, reason);
        alertMapper.updateById(alert);
        return alert;
    }

    private RiskAlert current(RiskEvent event, RiskBehaviorView behavior) {
        return activeAlert(event);
    }

    private RiskAlert activeAlert(RiskEvent event) {
        return alertMapper.selectOne(Wrappers.<RiskAlert>lambdaQuery()
            .eq(RiskAlert::getLoanContractId, event.getLoanContractId())
            .ne(RiskAlert::getAlertStatus, AlertStatus.CLOSED.getCode())
            .orderByDesc(RiskAlert::getLastAlertTime)
            .orderByDesc(RiskAlert::getAlertId)
            .last("limit 1"));
    }

    private void fillAssessment(RiskAlert alert, RiskEvent event, RiskBehaviorView behavior,
                                PostloanStrategyDecision decision, String reason) {
        PostloanStrategy.Assessment assessment = decision.assessment();
        alert.setSourceEventId(event.getEventId());
        alert.setRiskScore(assessment.riskScore());
        alert.setBehaviorScore(assessment.behaviorScore());
        alert.setLastAlertTime(LocalDateTime.now());
        alert.setLastChangeReason(reason);
        alert.setStrategyId(decision.strategyId());
        alert.setStrategyVersionId(decision.versionId() == null ? decision.championVersionId() : decision.versionId());
        alert.setStrategyVersion(decision.versionNo() == null ? PostloanStrategy.VERSION : decision.versionNo());
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("eventId", event.getEventId());
        evidence.put("occurredTime", event.getOccurredTime());
        evidence.put("receivedTime", event.getReceivedTime());
        evidence.put("strategyVersion", decision.versionNo() == null ? PostloanStrategy.VERSION : decision.versionNo());
        evidence.put("strategyId", decision.strategyId());
        evidence.put("strategyVersionId", decision.versionId());
        evidence.put("championVersionId", decision.championVersionId());
        evidence.put("championVersion", decision.championVersionNo());
        evidence.put("releaseMode", decision.releaseMode());
        evidence.put("appliedVersionId", decision.versionId());
        evidence.put("appliedVersionNo", decision.versionNo());
        evidence.put("shadowVersionId", decision.shadowVersionId());
        evidence.put("grayVersionId", decision.grayVersionId());
        evidence.put("grayApplied", decision.grayApplied());
        evidence.put("actions", decision.actionTypes());
        evidence.put("missingBehaviorScore", decision.missingBehaviorScore());
        evidence.put("missingBehaviorScorePath", decision.missingBehaviorScorePath());
        evidence.put("degradationReason", decision.degradationReason());
        evidence.put("behaviorAsOfTime", behavior.getAsOfTime());
        evidence.put("sourceEventIds", behavior.getSourceEventIds());
        evidence.put("lateFlag", event.getLateFlag());
        alert.setEvidenceData(jsonMapper.writeValueAsString(evidence));
    }

    private void createConfiguredActions(RiskAlert alert, RiskEvent event, PostloanStrategyDecision decision) {
        if (decision.legacy()) {
            createAction(alert, event, ActionType.COLLECTION);
            if ("OVERDUE".equals(event.getEventType()) && rank(alert.getAlertLevel()) >= rank("HIGH")) {
                createAction(alert, event, ActionType.FREEZE);
            }
            return;
        }
        for (String code : decision.actionTypes()) {
            try {
                actionService.create(alert, event, ActionType.valueOf(code), "COMMAND", "NOT_REQUIRED", null);
            } catch (IllegalArgumentException exception) {
                log.warn("risk postloan strategy ignored unsupported action={}, eventId={}", code, event.getEventId());
            }
        }
    }

    private void appendHistory(RiskAlert alert, String reason) {
        List<Object> levels = readHistory(alert.getLevelHistory());
        List<Object> statuses = readHistory(alert.getStatusHistory());
        levels.add(Map.of("level", alert.getAlertLevel(), "previous", alert.getPreviousLevel(),
            "eventId", alert.getSourceEventId(), "time", LocalDateTime.now().toString()));
        statuses.add(Map.of("status", alert.getAlertStatus(), "previous", alert.getPreviousStatus(),
            "eventId", alert.getSourceEventId(), "reason", reason, "time", LocalDateTime.now().toString()));
        alert.setLevelHistory(jsonMapper.writeValueAsString(levels));
        alert.setStatusHistory(jsonMapper.writeValueAsString(statuses));
    }

    @SuppressWarnings("unchecked")
    private List<Object> readHistory(String content) {
        if (content == null || content.isBlank()) {
            return new ArrayList<>();
        }
        List<Object> parsed = jsonMapper.readValue(content, List.class);
        return parsed == null ? new ArrayList<>() : new ArrayList<>(parsed);
    }

    private void save(RiskAlert alert) {
        if (alertMapper.selectById(alert.getAlertId()) == null) {
            alertMapper.insert(alert);
        } else {
            alertMapper.updateById(alert);
        }
    }

    private void createAction(RiskAlert alert, RiskEvent event, ActionType type) {
        actionService.create(alert, event, type, "COMMAND", "NOT_REQUIRED", null);
    }

    private int rank(String level) {
        return switch (level) {
            case "CRITICAL" -> 4;
            case "HIGH" -> 3;
            case "MEDIUM" -> 2;
            default -> 1;
        };
    }

    private String lower(String level) {
        return switch (level) {
            case "CRITICAL" -> "HIGH";
            case "HIGH" -> "MEDIUM";
            case "MEDIUM" -> "LOW";
            default -> "LOW";
        };
    }
}
