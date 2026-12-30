package com.folypay.risk.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.core.decision.DecisionLineageResolver;
import com.folypay.risk.core.decision.RiskDecisionOutboxFactory;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.OutboxStatus;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.enums.ReviewStatus;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import com.folypay.risk.mapper.RiskReviewActionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import com.folypay.risk.service.IRiskDecisionService;
import com.folypay.risk.service.IRiskReviewTaskService;
import com.folypay.risk.service.RiskOutboxDispatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 复审写模型事务边界，任何任务、决策或 Outbox 失败均整体回滚。
 */
@Service
@RequiredArgsConstructor
public class RiskReviewTransactionService {

    private final IRiskDecisionService decisionService;
    private final IRiskReviewTaskService reviewTaskService;
    private final RiskReviewTaskMapper reviewTaskMapper;
    private final RiskReviewActionMapper reviewActionMapper;
    private final RiskOutboxEventMapper outboxEventMapper;
    private final RiskDecisionOutboxFactory outboxFactory;
    private final JsonMapper jsonMapper;

    @Autowired(required = false)
    private DecisionLineageResolver lineageResolver;

    @Autowired(required = false)
    private RiskOutboxDispatchService outboxDispatchService;

    /** 首次提交仅形成待复核意见，第二人复核后形成唯一最终结论。 */
    @Transactional(rollbackFor = Exception.class)
    public RiskDecision complete(Long decisionId, Long reviewTaskId, String finalResult,
                                 String reasonCode, String opinion, Long operatorId,
                                 String operatorName, boolean secondReview) {
        validateCommand(decisionId, reviewTaskId, finalResult, reasonCode, operatorId);
        RiskReviewTask task = requiredTask(reviewTaskId);
        if (!decisionId.equals(task.getDecisionId())) {
            throw new ServiceException("复审任务与决策关联不一致");
        }
        RiskDecision current = requiredDecision(decisionId);
        if (isSuperseded(decisionId)) {
            throw new ServiceException("原决策已被重评新决策替代，迟到结论仅保留审计，不覆盖当前有效版本: " + decisionId);
        }
        if (FinalFlag.Y.getCode().equals(current.getFinalFlag())) {
            RiskDecision existing = existingFinalResult(current, finalResult);
            ensureFinalOutbox(existing);
            return existing;
        }
        assertPendingDecision(current);
        if (secondReview) {
            return completeSecondReview(task, current, finalResult, reasonCode, opinion, operatorId, operatorName);
        }
        return submitFirstReview(task, current, finalResult, reasonCode, opinion, operatorId, operatorName);
    }

    /** 登记补件项目和期限，决策保持非最终补件状态。 */
    @Transactional(rollbackFor = Exception.class)
    public RiskReviewTask requestSupplement(Long reviewTaskId, List<String> items, String supplementUri,
                                            LocalDateTime deadline, String opinion, Long operatorId,
                                            String operatorName) {
        validateSupplement(items, operatorId);
        if (deadline == null || !deadline.isAfter(LocalDateTime.now())) {
            throw new ServiceException("补件截止时间必须晚于当前时间");
        }
        RiskReviewTask task = requiredTask(reviewTaskId);
        RiskDecision decision = requiredDecision(task.getDecisionId());
        String itemJson = jsonMapper.writeValueAsString(items);
        if (ReviewStatus.WAITING_SUPPLEMENT.getCode().equals(task.getTaskStatus())
            && sameAction(task.getReviewTaskId(), "REQUEST_SUPPLEMENT", operatorId, itemJson, supplementUri, deadline)) {
            return task;
        }
        assertTaskOperator(task, operatorId);
        if (!List.of(ReviewStatus.CLAIMED.getCode(), ReviewStatus.IN_REVIEW.getCode(),
            ReviewStatus.PENDING_SECOND_REVIEW.getCode(), ReviewStatus.WAITING_SUPPLEMENT.getCode())
            .contains(task.getTaskStatus())) {
            throw new ServiceException("当前任务状态不可要求补件");
        }
        assertPendingDecision(decision);
        if (!decisionService.requestSupplement(decision.getDecisionId(), decision.getAttemptNo())) {
            throw new ServiceException("决策补件状态保存冲突");
        }
        LocalDateTime now = LocalDateTime.now();
        boolean updated = reviewTaskMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers
            .lambdaUpdate(RiskReviewTask.class)
            .eq(RiskReviewTask::getReviewTaskId, reviewTaskId)
            .eq(RiskReviewTask::getVersion, task.getVersion())
            .eq(RiskReviewTask::getTaskStatus, task.getTaskStatus())
            .set(RiskReviewTask::getTaskStatus, ReviewStatus.WAITING_SUPPLEMENT.getCode())
            .set(RiskReviewTask::getReviewType, "SUPPLEMENT")
            .set(RiskReviewTask::getAssigneeId, operatorId)
            .set(RiskReviewTask::getAssigneeName, operatorName)
            .set(RiskReviewTask::getClaimedTime, task.getClaimedTime() == null ? now : task.getClaimedTime())
            .set(RiskReviewTask::getDueTime, deadline)
            .set(RiskReviewTask::getFirstReviewerId, null)
            .set(RiskReviewTask::getSecondReviewerId, null)
            .set(RiskReviewTask::getFinalResult, "")
            .set(RiskReviewTask::getReasonCode, "")
            .set(RiskReviewTask::getOpinion, StringUtils.blankToDefault(opinion, ""))) > 0;
        if (!updated) {
            throw new ServiceException("补件要求保存冲突，请刷新任务");
        }
        RiskReviewAction action = action(task, "REQUEST_SUPPLEMENT", operatorId, operatorName, "REVIEWER",
            ReviewStatus.WAITING_SUPPLEMENT.getCode(), task.getMachineResult(), decision.getRiskResult(),
            "SUPPLEMENT_REQUIRED", opinion, now);
        action.setSupplementItems(itemJson);
        action.setSupplementUri(StringUtils.blankToDefault(supplementUri, ""));
        action.setSupplementDeadline(deadline);
        insertAction(action);
        Map<String, Object> details = new java.util.LinkedHashMap<>();
        details.put("instructionType", "SUPPLEMENT_REQUEST");
        details.put("supplementItems", items);
        details.put("supplementUri", StringUtils.blankToDefault(supplementUri, ""));
        details.put("supplementDeadline", deadline);
        details.put("opinion", StringUtils.blankToDefault(opinion, ""));
        String instructionKey = com.folypay.common.encrypt.utils.EncryptUtils.encryptBySha256(
            itemJson + "|" + deadline + "|" + StringUtils.blankToDefault(supplementUri, "")).substring(0, 16);
        RiskOutboxEvent instruction = outboxFactory.create(decision, "SUPPLEMENT_REQUEST", details, instructionKey);
        if (outboxEventMapper.insert(instruction) <= 0) {
            throw new ServiceException("补件指令 Outbox 保存失败");
        }
        dispatchOutboxAfterCommit(instruction.getOutboxId());
        return reviewTaskMapper.selectById(reviewTaskId);
    }

    /** 提交补件材料后回到原任务继续复审；重复材料提交不追加动作。 */
    @Transactional(rollbackFor = Exception.class)
    public RiskReviewTask submitSupplement(Long reviewTaskId, List<String> items, String supplementUri,
                                           String opinion, Long operatorId, String operatorName) {
        validateSupplement(items, operatorId);
        RiskReviewTask task = requiredTask(reviewTaskId);
        String itemJson = jsonMapper.writeValueAsString(items);
        if (ReviewStatus.IN_REVIEW.getCode().equals(task.getTaskStatus())
            && sameAction(task.getReviewTaskId(), "SUBMIT_SUPPLEMENT", operatorId, itemJson, supplementUri, null)) {
            return task;
        }
        if (!ReviewStatus.WAITING_SUPPLEMENT.getCode().equals(task.getTaskStatus())) {
            throw new ServiceException("仅等待补件任务可提交材料");
        }
        assertTaskOperator(task, operatorId);
        if (task.getDueTime() != null && !task.getDueTime().isAfter(LocalDateTime.now())) {
            throw new ServiceException("补件已超时，不能继续提交");
        }
        LocalDateTime now = LocalDateTime.now();
        boolean updated = reviewTaskMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers
            .lambdaUpdate(RiskReviewTask.class)
            .eq(RiskReviewTask::getReviewTaskId, reviewTaskId)
            .eq(RiskReviewTask::getVersion, task.getVersion())
            .eq(RiskReviewTask::getTaskStatus, ReviewStatus.WAITING_SUPPLEMENT.getCode())
            .set(RiskReviewTask::getTaskStatus, ReviewStatus.IN_REVIEW.getCode())
            .set(RiskReviewTask::getReviewType, "MANUAL")
            .set(RiskReviewTask::getAssigneeId, operatorId)
            .set(RiskReviewTask::getAssigneeName, operatorName)) > 0;
        if (!updated) {
            throw new ServiceException("补件材料提交冲突，请刷新任务");
        }
        RiskReviewAction action = action(task, "SUBMIT_SUPPLEMENT", operatorId, operatorName, "REVIEWER",
            ReviewStatus.IN_REVIEW.getCode(), task.getMachineResult(), RiskResult.SUPPLEMENT.getCode(),
            "SUPPLEMENT_SUBMITTED", opinion, now);
        action.setSupplementItems(itemJson);
        action.setSupplementUri(StringUtils.blankToDefault(supplementUri, ""));
        action.setSupplementDeadline(task.getDueTime());
        insertAction(action);
        return reviewTaskMapper.selectById(reviewTaskId);
    }

    /** 补件超时按关闭策略形成最终拒绝，并使用确定性 Outbox 键恢复。 */
    @Transactional(rollbackFor = Exception.class)
    public boolean timeout(Long reviewTaskId, LocalDateTime now) {
        RiskReviewTask task = requiredTask(reviewTaskId);
        RiskDecision decision = requiredDecision(task.getDecisionId());
        if (isSuperseded(decision.getDecisionId())) {
            return false;
        }
        if (ReviewStatus.TIMEOUT.getCode().equals(task.getTaskStatus())
            && FinalFlag.Y.getCode().equals(decision.getFinalFlag())) {
            ensureFinalOutbox(decision);
            return false;
        }
        if (!ReviewStatus.WAITING_SUPPLEMENT.getCode().equals(task.getTaskStatus())
            || task.getDueTime() == null || task.getDueTime().isAfter(now)) {
            return false;
        }
        if (!RiskResult.SUPPLEMENT.getCode().equals(decision.getRiskResult())
            || !decisionService.startManualReview(decision.getDecisionId(), decision.getAttemptNo())) {
            throw new ServiceException("补件超时决策状态冲突");
        }
        RiskReviewAction action = action(task, "TIMEOUT", null, "SYSTEM", "SYSTEM",
            ReviewStatus.TIMEOUT.getCode(), decision.getRiskResult(), RiskResult.REJECT.getCode(),
            "SUPPLEMENT_TIMEOUT", "补件超过截止时间，按产品规则关闭", now);
        insertAction(action);
        decision.setProcessStatus(ProcessStatus.SUCCESS.getCode());
        decision.setRiskResult(RiskResult.REJECT.getCode());
        decision.setFinalFlag(FinalFlag.Y.getCode());
        decision.setReasonCodes(appendReasonCode(decision.getReasonCodes(), "SUPPLEMENT_TIMEOUT"));
        decision.setEndTime(now);
        if (!decisionService.completeAttempt(decision)) {
            throw new ServiceException("补件超时最终结论保存失败");
        }
        boolean updated = reviewTaskMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers
            .lambdaUpdate(RiskReviewTask.class)
            .eq(RiskReviewTask::getReviewTaskId, reviewTaskId)
            .eq(RiskReviewTask::getVersion, task.getVersion())
            .eq(RiskReviewTask::getTaskStatus, ReviewStatus.WAITING_SUPPLEMENT.getCode())
            .set(RiskReviewTask::getTaskStatus, ReviewStatus.TIMEOUT.getCode())
            .set(RiskReviewTask::getFinalResult, RiskResult.REJECT.getCode())
            .set(RiskReviewTask::getReasonCode, "SUPPLEMENT_TIMEOUT")
            .set(RiskReviewTask::getOpinion, "补件超过截止时间，按产品规则关闭")
            .set(RiskReviewTask::getFinishTime, now)) > 0;
        if (!updated) {
            throw new ServiceException("补件超时任务状态保存失败");
        }
        ensureFinalOutbox(decision);
        return true;
    }

    /** 对已有最终结果补齐或重新启用同一 Outbox，不新增决策或复审动作。 */
    @Transactional(rollbackFor = Exception.class)
    public RiskDecision recoverFinalResult(Long reviewTaskId) {
        RiskReviewTask task = requiredTask(reviewTaskId);
        if (isSuperseded(task.getDecisionId())) {
            throw new ServiceException("原决策已被重评新决策替代，禁止恢复旧版本Outbox: " + task.getDecisionId());
        }
        RiskDecision decision = requiredDecision(task.getDecisionId());
        if (!FinalFlag.Y.getCode().equals(decision.getFinalFlag())) {
            throw new ServiceException("复审尚未形成最终结果");
        }
        ensureFinalOutbox(decision);
        return decision;
    }

    /** 新重评决策已保存后关闭原补件任务，并保留新旧决策关联。 */
    @Transactional(rollbackFor = Exception.class)
    public void closeForReassessment(Long reviewTaskId, Long newDecisionId, String newRequestId,
                                     String newResult, Long operatorId, String operatorName) {
        RiskReviewTask task = requiredTask(reviewTaskId);
        if (ReviewStatus.CLOSED.getCode().equals(task.getTaskStatus())) {
            return;
        }
        if (!ReviewStatus.IN_REVIEW.getCode().equals(task.getTaskStatus())) {
            throw new ServiceException("仅已提交补件的任务可重新评估");
        }
        assertTaskOperator(task, operatorId);
        LocalDateTime now = LocalDateTime.now();
        boolean updated = reviewTaskMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers
            .lambdaUpdate(RiskReviewTask.class)
            .eq(RiskReviewTask::getReviewTaskId, reviewTaskId)
            .eq(RiskReviewTask::getVersion, task.getVersion())
            .eq(RiskReviewTask::getTaskStatus, ReviewStatus.IN_REVIEW.getCode())
            .set(RiskReviewTask::getTaskStatus, ReviewStatus.CLOSED.getCode())
            .set(RiskReviewTask::getFinishTime, now)
            .set(RiskReviewTask::getRemark, "REASSESS:" + newDecisionId + ":" + newRequestId)) > 0;
        if (!updated) {
            throw new ServiceException("重评任务关闭冲突");
        }
        RiskReviewAction action = action(task, "REASSESS", operatorId, operatorName, "REVIEWER",
            ReviewStatus.CLOSED.getCode(), task.getMachineResult(), newResult,
            "SUPPLEMENT_REASSESS", newRequestId, now);
        insertAction(action);
    }

    private RiskDecision submitFirstReview(RiskReviewTask task, RiskDecision current, String finalResult,
                                           String reasonCode, String opinion, Long operatorId, String operatorName) {
        if (ReviewStatus.PENDING_SECOND_REVIEW.getCode().equals(task.getTaskStatus())) {
            RiskReviewAction proposal = firstProposal(task.getReviewTaskId());
            if (proposal != null && Objects.equals(proposal.getOperatorId(), operatorId)
                && finalResult.equals(proposal.getAfterResult()) && reasonCode.equals(proposal.getReasonCode())) {
                return current;
            }
            throw new ServiceException("任务已提交，请由不同复核人执行双人复核");
        }
        if (!List.of(ReviewStatus.CLAIMED.getCode(), ReviewStatus.IN_REVIEW.getCode()).contains(task.getTaskStatus())) {
            throw new ServiceException("仅已领取且复审中的任务可提交");
        }
        assertTaskOperator(task, operatorId);
        boolean override = isOverride(task, finalResult);
        validateOverride(task, finalResult, opinion, override);
        LocalDateTime now = LocalDateTime.now();
        boolean updated = reviewTaskMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers
            .lambdaUpdate(RiskReviewTask.class)
            .eq(RiskReviewTask::getReviewTaskId, task.getReviewTaskId())
            .eq(RiskReviewTask::getVersion, task.getVersion())
            .eq(RiskReviewTask::getTaskStatus, task.getTaskStatus())
            .set(RiskReviewTask::getTaskStatus, ReviewStatus.PENDING_SECOND_REVIEW.getCode())
            .set(RiskReviewTask::getFirstReviewerId, operatorId)
            .set(RiskReviewTask::getSecondReviewerId, null)
            .set(RiskReviewTask::getReasonCode, reasonCode)
            .set(RiskReviewTask::getOpinion, StringUtils.blankToDefault(opinion, ""))
            .set(RiskReviewTask::getOverrideFlag, override ? FinalFlag.Y.getCode() : FinalFlag.N.getCode())) > 0;
        if (!updated) {
            throw new ServiceException("人工复审提交冲突，请刷新任务");
        }
        RiskReviewAction action = action(task, override ? "OVERRIDE" : "SUBMIT", operatorId, operatorName,
            "REVIEWER", ReviewStatus.PENDING_SECOND_REVIEW.getCode(), task.getMachineResult(), finalResult,
            reasonCode, opinion, now);
        action.setSeparationCheckStatus("PASSED");
        action.setHardLimitCheckStatus(override ? "PASSED" : "NOT_REQUIRED");
        insertAction(action);
        return current;
    }

    private RiskDecision completeSecondReview(RiskReviewTask task, RiskDecision current, String finalResult,
                                              String reasonCode, String opinion, Long operatorId, String operatorName) {
        if (!ReviewStatus.PENDING_SECOND_REVIEW.getCode().equals(task.getTaskStatus())) {
            throw new ServiceException("任务尚未进入双人复核");
        }
        if (task.getFirstReviewerId() == null || Objects.equals(task.getFirstReviewerId(), operatorId)) {
            throw new ServiceException("复审人与复核人必须不同，禁止自审自批");
        }
        RiskReviewAction proposal = firstProposal(task.getReviewTaskId());
        if (proposal == null || !finalResult.equals(proposal.getAfterResult())
            || !reasonCode.equals(proposal.getReasonCode())) {
            throw new ServiceException("复核结论和理由码必须与首次提交一致");
        }
        boolean override = isOverride(task, finalResult);
        validateOverride(task, finalResult, opinion, override);
        if (!decisionService.startManualReview(current.getDecisionId(), current.getAttemptNo())) {
            RiskDecision latest = decisionService.queryEntityById(current.getDecisionId());
            if (latest != null && FinalFlag.Y.getCode().equals(latest.getFinalFlag())) {
                RiskDecision existing = existingFinalResult(latest, finalResult);
                ensureFinalOutbox(existing);
                return existing;
            }
            throw new ServiceException("人工最终结论保存冲突，请查询当前决策状态");
        }
        LocalDateTime now = LocalDateTime.now();
        RiskReviewAction action = action(task, override ? "OVERRIDE" : "SECOND_REVIEW", operatorId, operatorName,
            "SECOND_REVIEWER", finalStatus(finalResult), task.getMachineResult(), finalResult,
            reasonCode, opinion, now);
        action.setSeparationCheckStatus("PASSED");
        action.setHardLimitCheckStatus(override ? "PASSED" : "NOT_REQUIRED");
        insertAction(action);
        current.setProcessStatus(ProcessStatus.SUCCESS.getCode());
        current.setRiskResult(finalResult);
        current.setFinalFlag(FinalFlag.Y.getCode());
        current.setReasonCodes(appendReasonCode(current.getReasonCodes(), reasonCode));
        current.setEndTime(now);
        if (!decisionService.completeAttempt(current)) {
            throw new ServiceException("人工最终结论条件更新失败");
        }
        boolean updated = reviewTaskMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers
            .lambdaUpdate(RiskReviewTask.class)
            .eq(RiskReviewTask::getReviewTaskId, task.getReviewTaskId())
            .eq(RiskReviewTask::getVersion, task.getVersion())
            .eq(RiskReviewTask::getTaskStatus, ReviewStatus.PENDING_SECOND_REVIEW.getCode())
            .set(RiskReviewTask::getTaskStatus, finalStatus(finalResult))
            .set(RiskReviewTask::getSecondReviewerId, operatorId)
            .set(RiskReviewTask::getFinalResult, finalResult)
            .set(RiskReviewTask::getReasonCode, reasonCode)
            .set(RiskReviewTask::getOpinion, StringUtils.blankToDefault(opinion, ""))
            .set(RiskReviewTask::getOverrideFlag, override ? FinalFlag.Y.getCode() : FinalFlag.N.getCode())
            .set(RiskReviewTask::getFinishTime, now)) > 0;
        if (!updated) {
            throw new ServiceException("人工复审任务最终状态保存失败");
        }
        ensureFinalOutbox(current);
        return decisionService.queryEntityById(current.getDecisionId());
    }

    private boolean isSuperseded(Long decisionId) {
        return lineageResolver != null && lineageResolver.isSuperseded(decisionId);
    }

    private void ensureFinalOutbox(RiskDecision decision) {
        RiskOutboxEvent required = outboxFactory.create(decision, "REVIEW_CALLBACK");
        RiskOutboxEvent existing = outboxEventMapper.selectOne(QueryBuilder.lambda(RiskOutboxEvent.class)
            .eq(RiskOutboxEvent::getEventId, required.getEventId())
            .build());
        if (existing == null) {
            if (outboxEventMapper.insert(required) <= 0) {
                throw new ServiceException("人工复审 Outbox 保存失败");
            }
            dispatchOutboxAfterCommit(required.getOutboxId());
            return;
        }
        if (!required.getPayloadHash().equals(existing.getPayloadHash())) {
            throw new ServiceException("同一人工回调事件的结果摘要不一致");
        }
        if (OutboxStatus.FAIL.getCode().equals(existing.getPublishStatus())
            || OutboxStatus.DEAD.getCode().equals(existing.getPublishStatus())) {
            boolean updated = outboxEventMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers
                .<RiskOutboxEvent>lambdaUpdate()
                .eq(RiskOutboxEvent::getOutboxId, existing.getOutboxId())
                .eq(RiskOutboxEvent::getVersion, existing.getVersion())
                .set(RiskOutboxEvent::getPublishStatus, OutboxStatus.PENDING.getCode())
                .set(RiskOutboxEvent::getNextRetryTime, LocalDateTime.now())
                .set(RiskOutboxEvent::getLastError, "")) > 0;
            if (!updated) {
                throw new ServiceException("人工复审 Outbox 恢复冲突");
            }
        }
        if (!OutboxStatus.SUCCESS.getCode().equals(existing.getPublishStatus())
            && !OutboxStatus.SENDING.getCode().equals(existing.getPublishStatus())) {
            dispatchOutboxAfterCommit(existing.getOutboxId());
        }
    }

    private void dispatchOutboxAfterCommit(Long outboxId) {
        if (outboxDispatchService != null && outboxId != null) {
            outboxDispatchService.dispatchAfterCommit(outboxId);
        }
    }

    private RiskDecision existingFinalResult(RiskDecision current, String finalResult) {
        if (!finalResult.equals(current.getRiskResult())) {
            throw new ServiceException("决策已存在不同的最终结论，不可覆盖");
        }
        return current;
    }

    private RiskReviewAction firstProposal(Long reviewTaskId) {
        return reviewActionMapper.selectList(QueryBuilder.lambda(RiskReviewAction.class)
            .eq(RiskReviewAction::getReviewTaskId, reviewTaskId)
            .in(RiskReviewAction::getActionType, "SUBMIT", "OVERRIDE")
            .eq(RiskReviewAction::getActionStatus, "SUCCESS")
            .eq(RiskReviewAction::getAfterStatus, ReviewStatus.PENDING_SECOND_REVIEW.getCode())
            .orderByDesc(RiskReviewAction::getActionSeq)
            .build()).stream().findFirst().orElse(null);
    }

    private boolean sameAction(Long reviewTaskId, String actionType, Long operatorId,
                               String items, String supplementUri, LocalDateTime deadline) {
        return reviewActionMapper.selectList(QueryBuilder.lambda(RiskReviewAction.class)
            .eq(RiskReviewAction::getReviewTaskId, reviewTaskId)
            .eq(RiskReviewAction::getActionType, actionType)
            .eq(RiskReviewAction::getActionStatus, "SUCCESS")
            .orderByDesc(RiskReviewAction::getActionSeq)
            .build()).stream().findFirst()
            .map(action -> Objects.equals(action.getOperatorId(), operatorId)
                && items.equals(action.getSupplementItems())
                && Objects.equals(StringUtils.blankToDefault(action.getSupplementUri(), ""),
                StringUtils.blankToDefault(supplementUri, ""))
                && (deadline == null || sameStoredDeadline(action.getSupplementDeadline(), deadline)))
            .orElse(false);
    }

    private boolean sameStoredDeadline(LocalDateTime stored, LocalDateTime requested) {
        return stored != null && Duration.between(stored, requested).abs().compareTo(Duration.ofSeconds(1)) < 0;
    }

    private boolean isOverride(RiskReviewTask task, String finalResult) {
        return List.of(RiskResult.PASS.getCode(), RiskResult.REJECT.getCode()).contains(task.getMachineResult())
            && !task.getMachineResult().equals(finalResult);
    }

    private void validateOverride(RiskReviewTask task, String finalResult, String opinion, boolean override) {
        if (!override) {
            return;
        }
        if (FinalFlag.Y.getCode().equals(task.getHardLimitFlag())) {
            throw new ServiceException("合规硬限制不可人工推翻");
        }
        if (StringUtils.isBlank(opinion)) {
            throw new ServiceException("人工推翻必须填写推翻理由");
        }
        if (RiskResult.PASS.getCode().equals(finalResult)
            && RiskResult.REJECT.getCode().equals(task.getMachineResult()) && StringUtils.isBlank(opinion)) {
            throw new ServiceException("推翻机器拒绝必须填写理由");
        }
    }

    private void assertPendingDecision(RiskDecision current) {
        if (!ProcessStatus.SUCCESS.getCode().equals(current.getProcessStatus())
            || !List.of(RiskResult.MANUAL.getCode(), RiskResult.SUPPLEMENT.getCode()).contains(current.getRiskResult())) {
            throw new ServiceException("仅处理成功的待人工复审或补件决策可提交人工结论");
        }
    }

    private void assertTaskOperator(RiskReviewTask task, Long operatorId) {
        if (task.getAssigneeId() != null && !Objects.equals(task.getAssigneeId(), operatorId)) {
            throw new ServiceException("当前操作人不是任务处理人，禁止越权提交");
        }
    }

    private String finalStatus(String finalResult) {
        return RiskResult.PASS.getCode().equals(finalResult)
            ? ReviewStatus.APPROVED.getCode() : ReviewStatus.REJECTED.getCode();
    }

    private RiskReviewAction action(RiskReviewTask task, String actionType, Long operatorId, String operatorName,
                                    String operatorRole, String afterStatus, String beforeResult, String afterResult,
                                    String reasonCode, String opinion, LocalDateTime now) {
        RiskReviewAction action = new RiskReviewAction();
        action.setReviewTaskId(task.getReviewTaskId());
        action.setDecisionId(task.getDecisionId());
        action.setActionSeq(nextActionSeq(task.getReviewTaskId()));
        action.setReviewRound(1);
        action.setActionType(actionType);
        action.setOperatorId(operatorId);
        action.setOperatorName(operatorName);
        action.setOperatorRole(operatorRole);
        action.setBeforeStatus(task.getTaskStatus());
        action.setAfterStatus(afterStatus);
        action.setBeforeResult(beforeResult);
        action.setAfterResult(afterResult);
        action.setReasonCode(reasonCode);
        action.setOpinion(StringUtils.blankToDefault(opinion, ""));
        action.setSupplementItems("");
        action.setSupplementUri("");
        action.setSeparationCheckStatus("NOT_REQUIRED");
        action.setHardLimitCheckStatus("NOT_REQUIRED");
        action.setActionStatus("SUCCESS");
        action.setActionTime(now);
        action.setErrorMsg("");
        return action;
    }

    private void insertAction(RiskReviewAction action) {
        if (reviewActionMapper.insert(action) <= 0) {
            throw new ServiceException("人工复审动作证据保存失败");
        }
    }

    private String appendReasonCode(String existingReasonCodes, String reasonCode) {
        List<String> reasonCodes = new ArrayList<>();
        if (StringUtils.isNotBlank(existingReasonCodes)) {
            reasonCodes.addAll(jsonMapper.readValue(existingReasonCodes, new TypeReference<>() {
            }));
        }
        if (!reasonCodes.contains(reasonCode)) {
            reasonCodes.add(reasonCode);
        }
        return jsonMapper.writeValueAsString(reasonCodes);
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

    private RiskDecision requiredDecision(Long decisionId) {
        RiskDecision decision = decisionService.queryEntityById(decisionId);
        if (decision == null) {
            throw new ServiceException("人工复审对应的决策不存在");
        }
        return decision;
    }

    private void validateCommand(Long decisionId, Long reviewTaskId, String finalResult,
                                 String reasonCode, Long operatorId) {
        if (decisionId == null || reviewTaskId == null || operatorId == null) {
            throw new ServiceException("决策ID、复审任务ID和操作人ID不能为空");
        }
        if (!RiskResult.PASS.getCode().equals(finalResult) && !RiskResult.REJECT.getCode().equals(finalResult)) {
            throw new ServiceException("人工最终结论仅支持 PASS 或 REJECT");
        }
        if (StringUtils.isBlank(reasonCode)) {
            throw new ServiceException("人工最终结论理由码不能为空");
        }
    }

    private void validateSupplement(List<String> items, Long operatorId) {
        if (operatorId == null) {
            throw new ServiceException("操作人ID不能为空");
        }
        if (items == null || items.isEmpty() || items.stream().anyMatch(StringUtils::isBlank)) {
            throw new ServiceException("补件项目不能为空");
        }
    }
}
