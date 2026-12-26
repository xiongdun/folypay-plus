package com.folypay.risk.service;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteCreditLine;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskBehaviorView;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.domain.vo.LimitAdjustmentRecommendationVo;
import com.folypay.risk.enums.ActionType;
import com.folypay.risk.event.RiskActionApplicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 行为评分驱动的额度调整建议：产出提额、维持、降额、冻结或解冻建议与事件依据，
 * 通过 LIMIT_ADJUST 决策场景评估后创建带决策关联的处置动作。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class RiskLimitAdjustmentService {

    private static final String SCENE_CODE = "LIMIT_ADJUST";
    private static final String POSTLOAN_SOURCE = "POSTLOAN";
    private static final BigDecimal INCREASE_THRESHOLD = new BigDecimal("850");
    private static final BigDecimal DECREASE_THRESHOLD = new BigDecimal("700");
    private static final BigDecimal SEVERE_THRESHOLD = new BigDecimal("500");

    private final DecisionApplicationService decisionService;
    private final RiskActionApplicationService actionService;

    @DubboReference
    private RemoteCreditService remoteCreditService;

    /** 自动读取授信额度账户后生成建议并执行 LIMIT_ADJUST 决策。 */
    public LimitAdjustmentRecommendationVo advise(RiskEvent event, RiskBehaviorView behavior, RiskAlert alert) {
        RemoteCreditLine line = null;
        Long contractId = event != null && event.getCreditContractId() != null
            ? event.getCreditContractId() : alert == null ? null : alert.getCreditContractId();
        if (remoteCreditService != null && contractId != null) {
            try {
                line = remoteCreditService.getLineByContractId(contractId);
            } catch (RuntimeException exception) {
                log.warn("risk limit adjustment line query skipped, creditContractId={}", contractId);
            }
        }
        return advise(event, behavior, alert, line == null ? null : line.getTotalAmount(),
            line == null ? null : line.getUsedAmount(), line == null ? null : line.getBizStatus());
    }

    /** 使用给定额度上下文生成建议、调用 LIMIT_ADJUST 决策并关联处置动作。 */
    public LimitAdjustmentRecommendationVo advise(RiskEvent event, RiskBehaviorView behavior, RiskAlert alert,
                                                   BigDecimal currentLimit, BigDecimal usedAmount, String lineStatus) {
        if (event == null || behavior == null || alert == null) {
            throw new com.folypay.common.core.exception.ServiceException("额度调整建议缺少事件、行为视图或预警上下文");
        }
        BigDecimal score = behavior.getBehaviorScore() == null ? BigDecimal.valueOf(1000)
            : behavior.getBehaviorScore();
        int lost = behavior.getLostContactCount() == null ? 0 : behavior.getLostContactCount();
        int repayment = behavior.getRepaymentCount() == null ? 0 : behavior.getRepaymentCount();
        boolean overdue = "Y".equals(behavior.getCurrentOverdueFlag());
        String recommendation;
        String reason;
        BigDecimal targetAmount = null;
        if (overdue && (lost > 0 || score.compareTo(SEVERE_THRESHOLD) <= 0)) {
            recommendation = "FREEZE";
            reason = "存在逾期且失联或行为评分严重恶化，建议冻结额度";
        } else if (overdue || score.compareTo(DECREASE_THRESHOLD) < 0) {
            recommendation = "DECREASE";
            reason = "存在逾期或行为评分低于降额阈值，建议降低额度";
        } else if ("FROZEN".equalsIgnoreCase(StringUtils.blankToDefault(lineStatus, ""))
            && !overdue && lost == 0 && score.compareTo(new BigDecimal("800")) >= 0) {
            recommendation = "UNFREEZE";
            reason = "逾期与失联风险解除且行为评分恢复，建议解冻额度";
        } else if (!overdue && lost == 0 && score.compareTo(INCREASE_THRESHOLD) >= 0 && repayment > 0) {
            recommendation = "INCREASE";
            reason = "履约良好且行为评分达到提额阈值，建议提高额度";
        } else {
            recommendation = "MAINTAIN";
            reason = "行为评分未达到额度调整阈值，建议维持当前额度";
        }
        if (("INCREASE".equals(recommendation) || "DECREASE".equals(recommendation))
            && (currentLimit == null || currentLimit.signum() <= 0)) {
            recommendation = "MAINTAIN";
            reason = "缺少有效当前额度信息，维持当前额度";
        }
        if ("INCREASE".equals(recommendation)) {
            targetAmount = currentLimit.multiply(new BigDecimal("1.20")).setScale(2, RoundingMode.HALF_UP);
        } else if ("DECREASE".equals(recommendation)) {
            if (usedAmount != null && usedAmount.compareTo(currentLimit) >= 0) {
                recommendation = "FREEZE";
                reason = "已用额度达到总额度无法下调，转冻结额度";
            } else {
                targetAmount = currentLimit.multiply(new BigDecimal("0.70")).setScale(2, RoundingMode.HALF_UP);
                if (usedAmount != null && targetAmount.compareTo(usedAmount) < 0) {
                    targetAmount = usedAmount.setScale(2, RoundingMode.HALF_UP);
                }
            }
        }

        LimitAdjustmentRecommendationVo vo = new LimitAdjustmentRecommendationVo();
        vo.setRecommendation(recommendation);
        vo.setReason(reason);
        vo.setBehaviorScore(score);
        vo.setCurrentLimit(currentLimit);
        vo.setUsedAmount(usedAmount);
        vo.setTargetAmount(targetAmount);
        vo.setLineStatus(lineStatus);
        Map<String, Object> evidence = evidence(event, behavior, alert, score, lost, currentLimit,
            usedAmount, lineStatus, recommendation, targetAmount);
        vo.setEvidence(evidence);
        if ("MAINTAIN".equals(recommendation) || decisionService == null) {
            vo.setDecisionStatus("NOT_REQUIRED");
            vo.setExecutionStatus("MAINTAIN");
            return vo;
        }

        String requestId = requestId(event, alert, recommendation, targetAmount);
        vo.setDecisionRequestId(requestId);
        RemoteRiskDecisionBo request = decisionRequest(event, alert, behavior, score, recommendation, reason,
            currentLimit, usedAmount, lineStatus, targetAmount, evidence, requestId);
        RemoteRiskDecisionVo decision;
        try {
            decision = decisionService.evaluate(request);
        } catch (RuntimeException exception) {
            vo.setDecisionStatus("FAILED");
            vo.setExecutionStatus("DECISION_FAILED");
            evidence.put("decisionError", exception.getMessage() == null ? "LIMIT_ADJUST决策调用失败"
                : exception.getMessage());
            return vo;
        }
        if (decision == null) {
            vo.setDecisionStatus("UNAVAILABLE");
            vo.setExecutionStatus("DECISION_UNAVAILABLE");
            return vo;
        }
        vo.setDecisionId(decision.getDecisionId());
        vo.setDecisionResult(decision.getRiskResult());
        vo.setDecisionStatus(Boolean.TRUE.equals(decision.getFinalFlag()) ? "FINAL" : "PROCESSING");
        evidence.put("decisionId", decision.getDecisionId());
        evidence.put("decisionRequestId", requestId);
        evidence.put("decisionResult", decision.getRiskResult());
        evidence.put("decisionProcessStatus", decision.getProcessStatus());
        if (!Boolean.TRUE.equals(decision.getFinalFlag())) {
            vo.setExecutionStatus("WAITING_DECISION");
            return vo;
        }
        if (!"PASS".equalsIgnoreCase(decision.getRiskResult())) {
            vo.setExecutionStatus("MANUAL".equalsIgnoreCase(decision.getRiskResult()) ? "MANUAL" : "REJECTED");
            return vo;
        }
        ActionType actionType = actionType(recommendation);
        if (actionType == null) {
            vo.setExecutionStatus("MAINTAIN");
            return vo;
        }
        RiskAction action = actionService.create(alert, event, actionType, "COMMAND", "NOT_REQUIRED",
            targetAmount, decision.getDecisionId());
        vo.setActionType(actionType.getCode());
        vo.setActionId(action.getActionId());
        vo.setActionRequestId(action.getActionRequestId());
        vo.setApprovalStatus(action.getApprovalStatus());
        vo.setActionStatus(action.getActionStatus());
        vo.setExecutionStatus("ACTION_CREATED");
        evidence.put("actionId", action.getActionId());
        evidence.put("actionRequestId", action.getActionRequestId());
        return vo;
    }

    private Map<String, Object> evidence(RiskEvent event, RiskBehaviorView behavior, RiskAlert alert,
                                         BigDecimal score, int lost, BigDecimal currentLimit,
                                         BigDecimal usedAmount, String lineStatus, String recommendation,
                                         BigDecimal targetAmount) {
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("triggerEventId", event.getEventId());
        evidence.put("triggerEventType", event.getEventType());
        evidence.put("occurredTime", event.getOccurredTime());
        evidence.put("receivedTime", event.getReceivedTime());
        evidence.put("sourceEventIds", behavior.getSourceEventIds());
        evidence.put("behaviorAsOfTime", behavior.getAsOfTime());
        evidence.put("behaviorScore", score);
        evidence.put("currentOverdueFlag", behavior.getCurrentOverdueFlag());
        evidence.put("overdueCount", behavior.getOverdueCount());
        evidence.put("repaymentCount", behavior.getRepaymentCount());
        evidence.put("lostContactCount", lost);
        evidence.put("alertId", alert.getAlertId());
        evidence.put("alertNo", alert.getAlertNo());
        evidence.put("alertLevel", alert.getAlertLevel());
        evidence.put("strategyVersion", alert.getStrategyVersion());
        evidence.put("lineStatus", lineStatus);
        evidence.put("currentLimit", currentLimit);
        evidence.put("usedAmount", usedAmount);
        evidence.put("recommendation", recommendation);
        evidence.put("targetAmount", targetAmount);
        return evidence;
    }

    private RemoteRiskDecisionBo decisionRequest(RiskEvent event, RiskAlert alert, RiskBehaviorView behavior,
                                                  BigDecimal score, String recommendation, String reason,
                                                  BigDecimal currentLimit, BigDecimal usedAmount,
                                                  String lineStatus, BigDecimal targetAmount,
                                                  Map<String, Object> evidence, String requestId) {
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        request.setRequestId(requestId);
        request.setSceneCode(SCENE_CODE);
        request.setBizType(SCENE_CODE);
        request.setBizId(alert.getAlertId() != null ? alert.getAlertId() : event.getLoanContractId());
        request.setBizNo(StringUtils.blankToDefault(alert.getAlertNo(), event.getBizNo()));
        request.setCustomerId(event.getCustomerId() != null ? event.getCustomerId() : alert.getCustomerId());
        request.setProductId(event.getProductId());
        request.setOccurredAt(event.getOccurredTime() == null ? LocalDateTime.now() : event.getOccurredTime());
        request.setDecisionDomain(SCENE_CODE);
        Map<String, Object> snapshot = request.getContextSnapshot();
        Long creditContractId = event.getCreditContractId() != null
            ? event.getCreditContractId() : alert.getCreditContractId();
        snapshot.put("creditContractId", creditContractId);
        snapshot.put("contractId", creditContractId);
        snapshot.put("customerId", request.getCustomerId());
        snapshot.put("currentAmount", currentLimit);
        snapshot.put("currentLimit", currentLimit);
        snapshot.put("targetAmount", targetAmount);
        snapshot.put("targetLimit", targetAmount);
        snapshot.put("usedAmount", usedAmount);
        snapshot.put("lineStatus", lineStatus);
        snapshot.put("recommendation", recommendation);
        snapshot.put("reason", reason);
        snapshot.put("source", POSTLOAN_SOURCE);
        snapshot.put("triggerEventId", event.getEventId());
        snapshot.put("alertId", alert.getAlertId());
        snapshot.put("behaviorScore", score);
        snapshot.put("evidence", evidence);
        request.getExtensions().put("contextVersion", "limit-adjust-v1");
        request.getExtensions().put("source", POSTLOAN_SOURCE);
        request.getExtensions().put("actionRequestId", requestId);
        request.getExtensions().put("triggerEventId", event.getEventId());
        request.getExtensions().put("alertId", alert.getAlertId());
        request.getExtensions().put("recommendation", recommendation);
        return request;
    }

    private String requestId(RiskEvent event, RiskAlert alert, String recommendation, BigDecimal targetAmount) {
        String raw = Objects.toString(event.getEventId(), "") + ":" + Objects.toString(alert.getAlertId(), "")
            + ":" + recommendation + ":" + (targetAmount == null ? "" : targetAmount.toPlainString());
        return "LMT-" + EncryptUtils.encryptBySha256(raw).substring(0, 40);
    }

    private ActionType actionType(String recommendation) {
        return switch (recommendation) {
            case "INCREASE" -> ActionType.INCREASE_LIMIT;
            case "DECREASE" -> ActionType.REDUCE_LIMIT;
            case "FREEZE" -> ActionType.FREEZE;
            case "UNFREEZE" -> ActionType.UNFREEZE;
            default -> null;
        };
    }
}
