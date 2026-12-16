package com.folypay.risk.event;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.enums.ActionType;
import com.folypay.risk.enums.AlertStatus;
import com.folypay.risk.mapper.RiskAlertMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 贷后策略执行与预警生成、升级、降级、关闭。 */
@Service
@RequiredArgsConstructor
public class RiskPostloanService {

    private final RiskAlertMapper alertMapper;
    private final RiskActionApplicationService actionService;
    private final RiskCollectionEffectService collectionEffectService;
    private final PostloanStrategy postloanStrategy;
    private final JsonMapper jsonMapper;

    /** 执行事件对应策略；晚到事件按重算后的当前风险信号收敛预警。 */
    public RiskAlert evaluate(RiskEvent event, RiskBehaviorView behavior) {
        if ("COLLECTION_RESULT".equals(event.getEventType()) && event.getPayloadData().contains("LOST_CONTACT")) {
            RiskAlert alert = escalate(event, behavior, "催收失联");
            createAction(alert, event, ActionType.COLLECTION);
            collectionEffectService.record(event);
            return alert;
        }
        if ("Y".equals(event.getLateFlag())) {
            return "Y".equals(behavior.getCurrentOverdueFlag())
                ? escalate(event, behavior, "晚到事件重算后逾期仍存在")
                : close(event, behavior, "晚到事件重算后风险信号已解除");
        }
        return switch (event.getEventType()) {
            case "OVERDUE" -> {
                RiskAlert alert = escalate(event, behavior, "还款计划逾期");
                createAction(alert, event, ActionType.COLLECTION);
                if (rank(alert.getAlertLevel()) >= rank("HIGH")) {
                    createAction(alert, event, ActionType.FREEZE);
                }
                yield alert;
            }
            case "REPAY_VERIFIED" -> "Y".equals(behavior.getCurrentOverdueFlag())
                ? downgrade(event, behavior, "后续还款改善但仍存在逾期")
                : close(event, behavior, "后续还款已解除逾期");
            case "SETTLED" -> close(event, behavior, "借据已结清");
            case "COLLECTION_RESULT" -> {
                collectionEffectService.record(event);
                if (event.getPayloadData().contains("PROMISE_PAY")) {
                    yield downgrade(event, behavior, "客户已承诺还款");
                }
                yield current(event, behavior);
            }
            default -> current(event, behavior);
        };
    }

    private RiskAlert escalate(RiskEvent event, RiskBehaviorView behavior, String reason) {
        RiskAlert alert = activeAlert(event);
        PostloanStrategy.Assessment assessment = postloanStrategy.assess(event, behavior);
        if (alert == null) {
            alert = new RiskAlert();
            alert.setAlertId(IdWorker.getId());
            alert.setAlertNo("AL" + IdWorker.getId());
            alert.setCustomerId(event.getCustomerId());
            alert.setCreditContractId(event.getCreditContractId());
            alert.setLoanContractId(event.getLoanContractId());
            alert.setStrategyVersion(PostloanStrategy.VERSION);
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
        fillAssessment(alert, event, behavior, assessment, reason);
        alert.setClosedTime(null);
        save(alert);
        appendHistory(alert, reason);
        alertMapper.updateById(alert);
        return alert;
    }

    private RiskAlert downgrade(RiskEvent event, RiskBehaviorView behavior, String reason) {
        RiskAlert alert = activeAlert(event);
        if (alert == null) {
            return null;
        }
        PostloanStrategy.Assessment assessment = postloanStrategy.assess(event, behavior);
        alert.setPreviousLevel(alert.getAlertLevel());
        alert.setPreviousStatus(alert.getAlertStatus());
        alert.setAlertLevel(lower(alert.getAlertLevel()));
        alert.setAlertStatus(AlertStatus.DOWNGRADED.getCode());
        fillAssessment(alert, event, behavior, assessment, reason);
        alertMapper.updateById(alert);
        appendHistory(alert, reason);
        alertMapper.updateById(alert);
        return alert;
    }

    private RiskAlert close(RiskEvent event, RiskBehaviorView behavior, String reason) {
        RiskAlert alert = activeAlert(event);
        if (alert == null) {
            return null;
        }
        PostloanStrategy.Assessment assessment = postloanStrategy.assess(event, behavior);
        alert.setPreviousLevel(alert.getAlertLevel());
        alert.setPreviousStatus(alert.getAlertStatus());
        alert.setAlertStatus(AlertStatus.CLOSED.getCode());
        alert.setClosedTime(LocalDateTime.now());
        fillAssessment(alert, event, behavior, assessment, reason);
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
                                PostloanStrategy.Assessment assessment, String reason) {
        alert.setSourceEventId(event.getEventId());
        alert.setRiskScore(assessment.riskScore());
        alert.setBehaviorScore(assessment.behaviorScore());
        alert.setLastAlertTime(LocalDateTime.now());
        alert.setLastChangeReason(reason);
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("eventId", event.getEventId());
        evidence.put("occurredTime", event.getOccurredTime());
        evidence.put("receivedTime", event.getReceivedTime());
        evidence.put("strategyVersion", PostloanStrategy.VERSION);
        evidence.put("behaviorAsOfTime", behavior.getAsOfTime());
        evidence.put("sourceEventIds", behavior.getSourceEventIds());
        evidence.put("lateFlag", event.getLateFlag());
        alert.setEvidenceData(jsonMapper.writeValueAsString(evidence));
    }

    private void appendHistory(RiskAlert alert, String reason) {
        List<Object> levels = new ArrayList<>(jsonMapper.readValue(alert.getLevelHistory(), List.class));
        List<Object> statuses = new ArrayList<>(jsonMapper.readValue(alert.getStatusHistory(), List.class));
        levels.add(Map.of("level", alert.getAlertLevel(), "previous", alert.getPreviousLevel(),
            "eventId", alert.getSourceEventId(), "time", LocalDateTime.now().toString()));
        statuses.add(Map.of("status", alert.getAlertStatus(), "previous", alert.getPreviousStatus(),
            "eventId", alert.getSourceEventId(), "reason", reason, "time", LocalDateTime.now().toString()));
        alert.setLevelHistory(jsonMapper.writeValueAsString(levels));
        alert.setStatusHistory(jsonMapper.writeValueAsString(statuses));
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
