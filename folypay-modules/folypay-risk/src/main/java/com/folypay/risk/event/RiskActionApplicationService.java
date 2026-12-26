package com.folypay.risk.event;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteCreditActionBo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.risk.config.properties.RiskPostloanProperties;
import com.folypay.risk.domain.RiskAction;
import com.folypay.risk.domain.RiskAlert;
import com.folypay.risk.domain.RiskEvent;
import com.folypay.risk.enums.ActionStatus;
import com.folypay.risk.enums.ActionType;
import com.folypay.risk.mapper.RiskActionMapper;
import com.folypay.risk.mapper.RiskAlertMapper;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 风险处置创建、执行、超时恢复、拒绝回执和对账。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskActionApplicationService {

    private static final Set<String> HIGH_IMPACT_ACTIONS = Set.of("INCREASE_LIMIT", "REDUCE_LIMIT", "FREEZE", "UNFREEZE");

    private final RiskActionMapper actionMapper;
    private final JsonMapper jsonMapper;

    @Autowired(required = false)
    private RiskOperationalMetrics operationalMetrics;

    @Autowired(required = false)
    private RiskPostloanProperties postloanProperties;

    @Autowired(required = false)
    private RiskAlertMapper alertMapper;

    @DubboReference
    private RemoteCreditService remoteCreditService;

    /** 在事件本地事务中创建唯一处置任务，不同步等待 credit。 */
    @Transactional(rollbackFor = Exception.class)
    public RiskAction create(RiskAlert alert, RiskEvent event, ActionType type, String actionMode,
                             String approvalStatus, java.math.BigDecimal amount) {
        return create(alert, event, type, actionMode, approvalStatus, amount, null);
    }

    /** 创建处置任务并关联指定风险决策ID，用于 LIMIT_ADJUST 等下游决策场景。 */
    @Transactional(rollbackFor = Exception.class)
    public RiskAction create(RiskAlert alert, RiskEvent event, ActionType type, String actionMode,
                             String approvalStatus, java.math.BigDecimal amount, Long decisionIdOverride) {
        RiskAction existing = existingAction(alert, event, type, actionMode);
        if (existing != null) {
            return existing;
        }
        RiskAction action = new RiskAction();
        action.setActionId(IdWorker.getId());
        action.setActionRequestId("RA" + IdWorker.getId());
        action.setAlertId(alert.getAlertId());
        action.setDecisionId(decisionIdOverride != null ? decisionIdOverride : alert.getDecisionId());
        action.setSourceEventId(event.getEventId());
        action.setCustomerId(event.getCustomerId());
        action.setCreditContractId(event.getCreditContractId());
        action.setLoanContractId(event.getLoanContractId());
        action.setActionType(type.getCode());
        action.setActionMode(actionMode);
        action.setApprovalStatus(effectiveApprovalStatus(type.getCode(), actionMode, approvalStatus));
        action.setActionStatus(ActionStatus.PENDING.getCode());
        action.setSuggestAmount(amount);
        action.setCurrency("MXN");
        action.setAttemptNo(0);
        action.setRetryCount(0);
        action.setMaxRetryCount(properties() == null ? 5 : properties().getDispatchMaxAttempts());
        action.setReconcileStatus("NOT_REQUIRED".equals(actionMode) ? "NOT_REQUIRED" : "PENDING");
        action.setEffectStatus("PENDING");
        RemoteCreditActionBo command = toCommand(action, alert, event);
        action.setRequestPayload(jsonMapper.writeValueAsString(command));
        actionMapper.insert(action);
        if (operationalMetrics != null) {
            operationalMetrics.recordAction(action);
        }
        scheduleAutoDispatch(action);
        return action;
    }

    private RiskAction existingAction(RiskAlert alert, RiskEvent event, ActionType type, String actionMode) {
        if (alert == null || alert.getAlertId() == null || event == null || event.getEventId() == null) {
            return null;
        }
        return actionMapper.selectOne(Wrappers.<RiskAction>lambdaQuery()
            .eq(RiskAction::getAlertId, alert.getAlertId())
            .eq(RiskAction::getSourceEventId, event.getEventId())
            .eq(RiskAction::getActionType, type.getCode())
            .eq(RiskAction::getActionMode, actionMode)
            .last("limit 1"));
    }

    private String effectiveApprovalStatus(String actionType, String actionMode, String requested) {
        if ("COMMAND".equals(actionMode) && HIGH_IMPACT_ACTIONS.contains(actionType)
            && properties() != null && properties().isHighImpactApprovalRequired()
            && !"APPROVED".equals(requested)) {
            return "PENDING";
        }
        return StringUtils.blankToDefault(requested, "NOT_REQUIRED");
    }

    private RiskPostloanProperties properties() {
        return postloanProperties;
    }

    /** 批准需审批的命令；审批前 dispatch 不调用 credit。 */
    public RiskAction approve(Long actionId, Long operatorId) {
        RiskAction action = required(actionId);
        if (!"PENDING".equals(action.getApprovalStatus())) {
            return action;
        }
        action.setApprovalStatus("APPROVED");
        action.setApprovedBy(operatorId);
        action.setApprovedTime(LocalDateTime.now());
        actionMapper.updateById(action);
        scheduleAutoDispatch(action);
        return action;
    }

    private void scheduleAutoDispatch(RiskAction action) {
        if (action == null || properties() == null || !properties().isAutoDispatchEnabled()
            || !"COMMAND".equals(action.getActionMode())
            || "PENDING".equals(action.getApprovalStatus()) || "REJECTED".equals(action.getApprovalStatus())) {
            return;
        }
        Long actionId = action.getActionId();
        Runnable task = () -> {
            try {
                dispatch(actionId);
            } catch (RuntimeException exception) {
                log.warn("risk action auto dispatch failed, actionId={}", actionId);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    /** 执行或恢复同一动作；超时先查询原请求，失败重试不换号。 */
    public RiskAction dispatch(Long actionId) {
        RiskAction action = required(actionId);
        if (terminal(action)) {
            return action;
        }
        if ("PENDING".equals(action.getApprovalStatus()) || "REJECTED".equals(action.getApprovalStatus())) {
            return action;
        }
        LocalDateTime now = LocalDateTime.now();
        if (ActionStatus.EXECUTING.getCode().equals(action.getActionStatus())
            && action.getTimeoutTime() != null && action.getTimeoutTime().isAfter(now)) {
            return action;
        }
        if (ActionStatus.FAILED.getCode().equals(action.getActionStatus())
            && (action.getNextRetryTime() != null && action.getNextRetryTime().isAfter(now)
            || action.getRetryCount() != null && action.getMaxRetryCount() != null
            && action.getRetryCount() >= action.getMaxRetryCount())) {
            return action;
        }
        if (ActionStatus.EXECUTING.getCode().equals(action.getActionStatus())) {
            RiskAction reconciled = reconcile(action.getActionRequestId());
            if (!ActionStatus.EXECUTING.getCode().equals(reconciled.getActionStatus())
                && !ActionStatus.FAILED.getCode().equals(reconciled.getActionStatus())) {
                return reconciled;
            }
            action = required(actionId);
        }
        String previousStatus = action.getActionStatus();
        action.setActionStatus(ActionStatus.EXECUTING.getCode());
        action.setAttemptNo((action.getAttemptNo() == null ? 0 : action.getAttemptNo()) + 1);
        action.setLastRequestTime(now);
        action.setTimeoutTime(now.plusSeconds(30));
        action.setLastError(null);
        int claimed = actionMapper.update(action, Wrappers.<RiskAction>lambdaUpdate()
            .eq(RiskAction::getActionId, actionId)
            .eq(RiskAction::getActionStatus, previousStatus));
        if (claimed == 0) {
            return required(actionId);
        }
        try {
            RemoteCreditActionBo command = jsonMapper.readValue(action.getRequestPayload(), RemoteCreditActionBo.class);
            return applyReceipt(action, remoteCreditService.executeRiskAction(command));
        } catch (RuntimeException exception) {
            try {
                RemoteCreditActionVo receipt = remoteCreditService.getRiskAction(action.getActionRequestId());
                if (receipt != null) {
                    return applyReceipt(action, receipt);
                }
            } catch (RuntimeException queryException) {
                exception.addSuppressed(queryException);
            }
            return markFailure(action, exception.getMessage());
        }
    }

    /** 按相同请求号对账；终态冲突只标记 MISMATCHED，不覆盖原结论。 */
    public RiskAction reconcile(String actionRequestId) {
        RiskAction action = actionMapper.selectOne(Wrappers.<RiskAction>lambdaQuery()
            .eq(RiskAction::getActionRequestId, actionRequestId));
        if (action == null) {
            throw new ServiceException("风险处置不存在:" + actionRequestId);
        }
        RemoteCreditActionVo receipt = remoteCreditService.getRiskAction(actionRequestId);
        if (receipt == null) {
            if (ActionStatus.EXECUTING.getCode().equals(action.getActionStatus())) {
                return markFailure(action, "credit暂无该处置回执");
            }
            action.setReconcileStatus(terminal(action) ? "MISMATCHED" : "PENDING");
            action.setReconcileTime(LocalDateTime.now());
            actionMapper.updateById(action);
            return action;
        }
        if (terminal(action) && !matchesTerminal(action.getActionStatus(), receipt.getStatus())) {
            action.setResponsePayload(jsonMapper.writeValueAsString(receipt));
            action.setReconcileStatus("MISMATCHED");
            action.setReconcileTime(LocalDateTime.now());
            action.setLastError("risk与credit处置终态冲突");
            actionMapper.updateById(action);
            return action;
        }
        return applyReceipt(action, receipt);
    }

    /** 查询已超时执行记录，供 SnailJob 逐项对账。 */
    public List<RiskAction> listTimedOut(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        return actionMapper.selectList(Wrappers.<RiskAction>lambdaQuery()
            .eq(RiskAction::getActionStatus, ActionStatus.EXECUTING.getCode())
            .le(RiskAction::getTimeoutTime, LocalDateTime.now())
            .orderByAsc(RiskAction::getTimeoutTime)
            .last("limit " + limit));
    }

    /** 对账所有已超时记录。 */
    public int reconcileTimedOut(int batchSize) {
        List<RiskAction> actions = listTimedOut(batchSize);
        for (RiskAction action : actions) {
            reconcile(action.getActionRequestId());
        }
        return actions.size();
    }

    /** 超时先对账，再恢复已到重试时间的失败任务。 */
    public int recover(int batchSize) {
        List<RiskAction> timedOut = listTimedOut(batchSize);
        for (RiskAction action : timedOut) {
            reconcile(action.getActionRequestId());
        }
        List<RiskAction> retryable = actionMapper.selectList(Wrappers.<RiskAction>lambdaQuery()
            .eq(RiskAction::getActionStatus, ActionStatus.FAILED.getCode())
            .le(RiskAction::getNextRetryTime, LocalDateTime.now())
            .orderByAsc(RiskAction::getNextRetryTime)
            .last("limit " + Math.max(1, Math.min(batchSize, 500))));
        for (RiskAction action : retryable) {
            dispatch(action.getActionId());
        }
        alertStalePending(LocalDateTime.now(), batchSize);
        return timedOut.size() + retryable.size();
    }

    /** 对长期待执行或执行中的处置动作生成告警并保持可恢复，不新建处置任务。 */
    public int alertStalePending(LocalDateTime now, int batchSize) {
        if (alertMapper == null || properties() == null) {
            return 0;
        }
        LocalDateTime threshold = now.minus(properties().getPendingAlertAfter());
        List<RiskAction> stale = actionMapper.selectList(Wrappers.<RiskAction>lambdaQuery()
            .in(RiskAction::getActionStatus, ActionStatus.PENDING.getCode(), ActionStatus.EXECUTING.getCode())
            .le(RiskAction::getCreateTime, threshold)
            .orderByAsc(RiskAction::getCreateTime)
            .last("limit " + Math.max(1, Math.min(batchSize, 500))));
        if (stale == null) {
            return 0;
        }
        int alerted = 0;
        for (RiskAction action : stale) {
            raiseStaleAlert(action, now, threshold);
            alerted++;
        }
        return alerted;
    }

    /** 查询超过SLA的待执行或执行中动作，供调度和对账使用。 */
    public List<RiskAction> listStalePending(LocalDateTime now, int batchSize) {
        LocalDateTime threshold = now.minus(properties() == null
            ? Duration.ofHours(24) : properties().getPendingAlertAfter());
        List<RiskAction> stale = actionMapper.selectList(Wrappers.<RiskAction>lambdaQuery()
            .in(RiskAction::getActionStatus, ActionStatus.PENDING.getCode(), ActionStatus.EXECUTING.getCode())
            .le(RiskAction::getCreateTime, threshold)
            .orderByAsc(RiskAction::getCreateTime)
            .last("limit " + Math.max(1, Math.min(batchSize, 500))));
        return stale == null ? List.of() : stale;
    }

    private void raiseStaleAlert(RiskAction action, LocalDateTime now, LocalDateTime threshold) {
        RiskAlert alert = alertMapper.selectOne(Wrappers.<RiskAlert>lambdaQuery()
            .eq(RiskAlert::getAlertType, "DISPOSAL_BACKLOG")
            .eq(RiskAlert::getSourceEventId, action.getActionRequestId())
            .eq(RiskAlert::getAlertStatus, "OPEN")
            .last("limit 1"));
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("actionId", action.getActionId());
        evidence.put("actionRequestId", action.getActionRequestId());
        evidence.put("actionType", action.getActionType());
        evidence.put("actionStatus", action.getActionStatus());
        evidence.put("approvalStatus", action.getApprovalStatus());
        evidence.put("slaThreshold", threshold);
        evidence.put("detectedTime", now);
        String json = jsonMapper.writeValueAsString(evidence);
        if (alert == null) {
            alert = new RiskAlert();
            alert.setAlertId(IdWorker.getId());
            alert.setAlertNo("AB" + IdWorker.getId());
            alert.setSourceEventId(action.getActionRequestId());
            alert.setDecisionId(action.getDecisionId());
            alert.setCustomerId(action.getCustomerId());
            alert.setCreditContractId(action.getCreditContractId());
            alert.setLoanContractId(action.getLoanContractId());
            alert.setStrategyVersion("POSTLOAN_DISPATCH");
            alert.setAlertType("DISPOSAL_BACKLOG");
            alert.setAlertLevel(ActionStatus.EXECUTING.getCode().equals(action.getActionStatus())
                ? "HIGH" : "MEDIUM");
            alert.setAlertStatus("OPEN");
            alert.setPreviousLevel("");
            alert.setPreviousStatus("");
            alert.setFirstAlertTime(now);
            alert.setLevelHistory("[]");
            alert.setStatusHistory("[]");
            alert.setLastChangeReason("处置动作超过SLA仍未完成");
            alert.setLastAlertTime(now);
            alert.setEvidenceData(json);
            alertMapper.insert(alert);
        } else {
            alert.setLastAlertTime(now);
            alert.setEvidenceData(json);
            alertMapper.updateById(alert);
        }
    }

    /** 按预警查询处置轨迹。 */
    public List<RiskAction> listByAlert(Long alertId) {
        return actionMapper.selectList(Wrappers.<RiskAction>lambdaQuery()
            .eq(RiskAction::getAlertId, alertId)
            .orderByAsc(RiskAction::getActionId));
    }

    private RiskAction applyReceipt(RiskAction action, RemoteCreditActionVo receipt) {
        if (receipt == null || !action.getActionRequestId().equals(receipt.getActionRequestId())) {
            return markFailure(action, "credit回执为空或处置请求号不匹配");
        }
        action.setResponsePayload(jsonMapper.writeValueAsString(receipt));
        action.setCreditReceiptNo(receipt.getReceiptNo());
        action.setCreditStatus(receipt.getStatus());
        action.setCreditRejectReason(receipt.getReason());
        action.setReconcileTime(LocalDateTime.now());
        action.setReconcileStatus("MATCHED");
        switch (receipt.getStatus()) {
            case "SUCCESS" -> {
                action.setActionStatus(ActionStatus.SUCCESS.getCode());
                action.setFinishedTime(receipt.getFinishedTime() == null ? LocalDateTime.now() : receipt.getFinishedTime());
                action.setNextRetryTime(null);
                action.setLastError(null);
                action.setEffectStatus("OBSERVING");
                action.setEffectObservationEnd(LocalDateTime.now().plusDays(30));
            }
            case "REJECTED" -> {
                action.setActionStatus(ActionStatus.MANUAL.getCode());
                action.setFinishedTime(LocalDateTime.now());
                action.setNextRetryTime(null);
                action.setLastError(receipt.getReason());
            }
            case "PROCESSING" -> {
                action.setActionStatus(ActionStatus.EXECUTING.getCode());
                action.setReconcileStatus("PENDING");
            }
            default -> {
                return markFailure(action, receipt.getReason() == null ? "credit执行失败" : receipt.getReason());
            }
        }
        actionMapper.updateById(action);
        if (operationalMetrics != null) {
            operationalMetrics.recordAction(action);
        }
        return action;
    }

    private RiskAction markFailure(RiskAction action, String error) {
        int retry = (action.getRetryCount() == null ? 0 : action.getRetryCount()) + 1;
        action.setRetryCount(retry);
        action.setActionStatus(ActionStatus.FAILED.getCode());
        action.setCreditStatus("FAILED");
        action.setLastError(error == null ? "credit调用失败" : error.substring(0, Math.min(error.length(), 1000)));
        action.setNextRetryTime(LocalDateTime.now().plusSeconds(Math.min(300L, retry * 5L)));
        action.setReconcileStatus("PENDING");
        action.setReconcileTime(LocalDateTime.now());
        actionMapper.updateById(action);
        if (operationalMetrics != null) {
            operationalMetrics.recordAction(action);
        }
        return action;
    }

    private boolean terminal(RiskAction action) {
        return ActionStatus.SUCCESS.getCode().equals(action.getActionStatus())
            || ActionStatus.MANUAL.getCode().equals(action.getActionStatus())
            || ActionStatus.CANCELED.getCode().equals(action.getActionStatus());
    }

    private boolean matchesTerminal(String actionStatus, String creditStatus) {
        return ActionStatus.SUCCESS.getCode().equals(actionStatus) && "SUCCESS".equals(creditStatus)
            || ActionStatus.MANUAL.getCode().equals(actionStatus) && "REJECTED".equals(creditStatus)
            || ActionStatus.CANCELED.getCode().equals(actionStatus) && "CANCELED".equals(creditStatus);
    }

    private RiskAction required(Long actionId) {
        RiskAction action = actionMapper.selectById(actionId);
        if (action == null) {
            throw new ServiceException("风险处置不存在:" + actionId);
        }
        return action;
    }

    private RemoteCreditActionBo toCommand(RiskAction action, RiskAlert alert, RiskEvent event) {
        RemoteCreditActionBo command = new RemoteCreditActionBo();
        command.setActionRequestId(action.getActionRequestId());
        command.setActionType(action.getActionType());
        command.setAlertId(alert.getAlertId());
        command.setDecisionId(action.getDecisionId());
        command.setCustomerId(action.getCustomerId());
        command.setCreditContractId(action.getCreditContractId());
        command.setLoanContractId(action.getLoanContractId());
        command.setScheduleId(event.getScheduleId());
        command.setAmount(action.getSuggestAmount());
        command.setCurrency(action.getCurrency());
        command.setReason("风险预警" + alert.getAlertNo() + ":" + alert.getLastChangeReason());
        if (ActionType.COLLECTION.getCode().equals(action.getActionType())) {
            command.setCollectionType("SYSTEM");
            command.setCollectionContent(command.getReason());
        }
        if (action.getDecisionId() != null) {
            command.getExtensions().put("decisionId", action.getDecisionId());
        }
        command.getExtensions().put("alertId", alert.getAlertId());
        command.getExtensions().put("triggerEventId", event.getEventId());
        if (alert.getBehaviorScore() != null) {
            command.getExtensions().put("behaviorScore", alert.getBehaviorScore());
        }
        if (StringUtils.isNotBlank(alert.getEvidenceData())) {
            command.getExtensions().put("alertEvidence", alert.getEvidenceData());
        }
        return command;
    }
}
