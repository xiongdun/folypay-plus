package com.folypay.risk.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.bo.FraudConfirmationBo;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ReviewStatus;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskReviewActionMapper;
import com.folypay.risk.service.DecisionApplicationService;
import com.folypay.risk.service.FraudFeedbackService;
import com.folypay.risk.service.IRiskReviewService;
import com.folypay.risk.service.IRiskReviewTaskService;
import com.folypay.risk.service.RiskInsiderMonitoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 人工复审入口，业务拒绝在独立事务中留审计，不污染已回滚的结论事务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskReviewServiceImpl implements IRiskReviewService {

    private final IRiskReviewTaskService reviewTaskService;
    private final RiskReviewTransactionService reviewTransactionService;
    private final DecisionApplicationService decisionApplicationService;
    private final RiskReviewActionMapper reviewActionMapper;

    @Autowired(required = false)
    private RiskInsiderMonitoringService insiderMonitoringService;

    @Autowired(required = false)
    private FraudFeedbackService fraudFeedbackService;

    @Override
    public RiskDecision completeReview(Long decisionId, Long reviewTaskId, String finalResult,
                                       String reasonCode, String opinion, Long operatorId, String operatorName) {
        return executeReview(decisionId, reviewTaskId, finalResult, reasonCode, opinion,
            operatorId, operatorName, false);
    }

    @Override
    public RiskDecision secondReview(Long decisionId, Long reviewTaskId, String finalResult,
                                     String reasonCode, String opinion, Long operatorId, String operatorName) {
        return executeReview(decisionId, reviewTaskId, finalResult, reasonCode, opinion,
            operatorId, operatorName, true);
    }

    @Override
    public RiskReviewTask requestSupplement(Long reviewTaskId, List<String> items, String supplementUri,
                                            LocalDateTime deadline, String opinion,
                                            Long operatorId, String operatorName) {
        return reviewTransactionService.requestSupplement(reviewTaskId, items, supplementUri,
            deadline, opinion, operatorId, operatorName);
    }

    @Override
    public RiskReviewTask submitSupplement(Long reviewTaskId, List<String> items, String supplementUri,
                                           String opinion, Long operatorId, String operatorName) {
        return reviewTransactionService.submitSupplement(reviewTaskId, items, supplementUri,
            opinion, operatorId, operatorName);
    }

    @Override
    public RemoteRiskDecisionVo reassess(Long reviewTaskId, RemoteRiskDecisionBo request,
                                         Long operatorId, String operatorName) {
        RiskReviewTask task = requiredTask(reviewTaskId);
        RiskDecision original = decisionApplicationService.getDecisionEntity(task.getDecisionId());
        validateReassessment(task, original, request, operatorId);
        RemoteRiskDecisionVo existing = decisionApplicationService.getDecision(request.getSceneCode(), request.getRequestId());
        if (existing != null) {
            closeSuccessfulReassessment(reviewTaskId, request.getRequestId(), existing, operatorId, operatorName);
            return existing;
        }
        RemoteRiskDecisionVo result = decisionApplicationService.evaluate(request, original.getDecisionId());
        closeSuccessfulReassessment(reviewTaskId, request.getRequestId(), result, operatorId, operatorName);
        return result;
    }

    @Override
    public RemoteRiskDecisionVo reassessAsync(Long reviewTaskId, RemoteRiskDecisionBo request,
                                              Long operatorId, String operatorName) {
        RiskReviewTask task = requiredTask(reviewTaskId);
        RiskDecision original = decisionApplicationService.getDecisionEntity(task.getDecisionId());
        validateReassessment(task, original, request, operatorId);
        RemoteRiskDecisionVo existing = decisionApplicationService.getDecision(request.getSceneCode(), request.getRequestId());
        if (existing != null) {
            closeSuccessfulReassessment(reviewTaskId, request.getRequestId(), existing, operatorId, operatorName);
            return existing;
        }
        return decisionApplicationService.accept(request, original.getDecisionId());
    }

    @Override
    public int closeExpiredSupplements(LocalDateTime now, int limit) {
        int closed = 0;
        for (RiskReviewTask task : reviewTaskService.findExpiredSupplements(now, limit)) {
            if (reviewTransactionService.timeout(task.getReviewTaskId(), now)) {
                closed++;
            }
        }
        return closed;
    }

    @Override
    public RiskDecision recoverFinalResult(Long reviewTaskId) {
        return reviewTransactionService.recoverFinalResult(reviewTaskId);
    }

    private RiskDecision executeReview(Long decisionId, Long reviewTaskId, String finalResult,
                                       String reasonCode, String opinion, Long operatorId,
                                       String operatorName, boolean secondReview) {
        try {
            RiskDecision decision = reviewTransactionService.complete(decisionId, reviewTaskId, finalResult,
                reasonCode, opinion, operatorId, operatorName, secondReview);
            if (insiderMonitoringService != null) {
                try {
                    insiderMonitoringService.updateDecisionResult(decision.getDecisionId(),
                        decision.getRiskResult(), decision.getFinalFlag());
                } catch (RuntimeException ignored) {
                    // 经手事实刷新失败不回滚已成立的复审结论，后续对账可补齐。
                }
            }
            if (fraudFeedbackService != null && RiskResult.REJECT.getCode().equals(decision.getRiskResult())
                && StringUtils.blankToDefault(reasonCode, "").toUpperCase().contains("FRAUD")) {
                try {
                    FraudConfirmationBo feedback = new FraudConfirmationBo();
                    feedback.setDecisionId(decision.getDecisionId());
                    feedback.setConfirmationSource("MANUAL_REVIEW");
                    feedback.setReasonCode(reasonCode);
                    feedback.setReason(opinion);
                    fraudFeedbackService.confirm(feedback, operatorId, operatorName);
                } catch (RuntimeException exception) {
                    log.warn("risk fraud feedback after review skipped, decisionId={}",
                        decision.getDecisionId());
                }
            }
            return decision;
        } catch (RuntimeException exception) {
            recordRejectedAction(reviewTaskId, finalResult, reasonCode, opinion, operatorId,
                operatorName, secondReview, exception);
            throw exception;
        }
    }

    private void recordRejectedAction(Long reviewTaskId, String finalResult, String reasonCode, String opinion,
                                      Long operatorId, String operatorName, boolean secondReview,
                                      RuntimeException cause) {
        try {
            RiskReviewTask task = reviewTaskService.queryEntityById(reviewTaskId);
            if (task == null) {
                return;
            }
            boolean override = List.of(RiskResult.PASS.getCode(), RiskResult.REJECT.getCode())
                .contains(task.getMachineResult()) && !Objects.equals(task.getMachineResult(), finalResult);
            boolean selfApproval = secondReview && Objects.equals(task.getFirstReviewerId(), operatorId);
            boolean unauthorized = task.getAssigneeId() != null && !secondReview
                && !Objects.equals(task.getAssigneeId(), operatorId);
            RiskReviewAction action = new RiskReviewAction();
            action.setReviewTaskId(reviewTaskId);
            action.setDecisionId(task.getDecisionId());
            action.setActionSeq(nextActionSeq(reviewTaskId));
            action.setReviewRound(1);
            action.setActionType(secondReview ? "SECOND_REVIEW" : override ? "OVERRIDE" : "SUBMIT");
            action.setOperatorId(operatorId);
            action.setOperatorName(operatorName);
            action.setOperatorRole(secondReview ? "SECOND_REVIEWER" : "REVIEWER");
            action.setBeforeStatus(task.getTaskStatus());
            action.setAfterStatus(task.getTaskStatus());
            action.setBeforeResult(task.getMachineResult());
            action.setAfterResult(finalResult);
            action.setReasonCode(reasonCode);
            action.setOpinion(StringUtils.blankToDefault(opinion, ""));
            action.setSupplementItems("");
            action.setSupplementUri("");
            action.setSeparationCheckStatus(selfApproval || unauthorized ? "FAILED" : "NOT_REQUIRED");
            action.setHardLimitCheckStatus(override && FinalFlag.Y.getCode().equals(task.getHardLimitFlag())
                ? "FAILED" : "NOT_REQUIRED");
            action.setActionStatus(cause instanceof ServiceException ? "REJECTED" : "FAIL");
            action.setActionTime(LocalDateTime.now());
            action.setErrorMsg(StringUtils.substring(cause.getMessage(), 0, 1000));
            reviewActionMapper.insert(action);
        } catch (RuntimeException auditFailure) {
            cause.addSuppressed(auditFailure);
        }
    }

    private void closeSuccessfulReassessment(Long reviewTaskId, String requestId, RemoteRiskDecisionVo result,
                                             Long operatorId, String operatorName) {
        if (!"SUCCESS".equals(result.getProcessStatus())) {
            return;
        }
        RiskReviewTask current = requiredTask(reviewTaskId);
        if (ReviewStatus.IN_REVIEW.getCode().equals(current.getTaskStatus())) {
            reviewTransactionService.closeForReassessment(reviewTaskId, result.getDecisionId(), requestId,
                result.getRiskResult(), operatorId, operatorName);
        }
    }

    private void validateReassessment(RiskReviewTask task, RiskDecision original,
                                      RemoteRiskDecisionBo request, Long operatorId) {
        if (original == null || request == null || operatorId == null) {
            throw new ServiceException("原决策、重评请求和操作人不能为空");
        }
        RemoteRiskDecisionVo existing = decisionApplicationService.getDecision(request.getSceneCode(), request.getRequestId());
        if (existing != null) {
            RiskDecision linked = decisionApplicationService.getDecisionEntity(existing.getDecisionId());
            if (linked != null && Objects.equals(original.getDecisionId(), linked.getOriginalDecisionId())) {
                return;
            }
        }
        if (!ReviewStatus.IN_REVIEW.getCode().equals(task.getTaskStatus())) {
            throw new ServiceException("仅已提交补件的任务可重新评估");
        }
        if (task.getAssigneeId() == null || !Objects.equals(task.getAssigneeId(), operatorId)) {
            throw new ServiceException("仅任务处理人可发起重评");
        }
        if (StringUtils.isBlank(request.getRequestId()) || request.getRequestId().equals(original.getRequestId())) {
            throw new ServiceException("重评必须使用新的请求流水号");
        }
        if (!Objects.equals(request.getSceneCode(), original.getSceneCode())
            || !Objects.equals(request.getCustomerId(), original.getCustomerId())
            || !Objects.equals(request.getBizId(), original.getBizId())
            || !Objects.equals(request.getProductId(), original.getProductId())) {
            throw new ServiceException("重评请求与原申请关联不一致");
        }
    }

    private int nextActionSeq(Long reviewTaskId) {
        List<RiskReviewAction> actions = reviewActionMapper.selectList(QueryBuilder.lambda(RiskReviewAction.class)
            .eq(RiskReviewAction::getReviewTaskId, reviewTaskId)
            .orderByDesc(RiskReviewAction::getActionSeq)
            .last("limit 1")
            .build());
        if (actions == null || actions.isEmpty() || actions.getFirst().getActionSeq() == null) {
            return 1;
        }
        return actions.getFirst().getActionSeq() + 1;
    }

    private RiskReviewTask requiredTask(Long reviewTaskId) {
        RiskReviewTask task = reviewTaskService.queryEntityById(reviewTaskId);
        if (task == null) {
            throw new ServiceException("复审任务不存在: " + reviewTaskId);
        }
        return task;
    }
}
