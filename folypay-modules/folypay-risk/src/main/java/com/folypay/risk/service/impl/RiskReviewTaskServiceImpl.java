package com.folypay.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.domain.bo.RiskReviewTaskBo;
import com.folypay.risk.domain.vo.RiskDecisionDetailVo;
import com.folypay.risk.domain.vo.RiskReviewDetailVo;
import com.folypay.risk.domain.vo.RiskReviewTaskVo;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ReviewStatus;
import com.folypay.risk.enums.RiskResult;
import com.folypay.risk.mapper.RiskDecisionRuleHitMapper;
import com.folypay.risk.mapper.RiskReviewActionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import com.folypay.risk.service.DecisionEvidenceQueryService;
import com.folypay.risk.service.IRiskReviewTaskService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 基于数据库唯一键和条件更新实现复审任务幂等与并发归属。
 */
@Service
@RequiredArgsConstructor
public class RiskReviewTaskServiceImpl implements IRiskReviewTaskService {

    private static final String MASK = "******";

    private final RiskReviewTaskMapper reviewTaskMapper;
    private final RiskReviewActionMapper reviewActionMapper;
    private final RiskDecisionRuleHitMapper ruleHitMapper;
    private final DecisionEvidenceQueryService evidenceQueryService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskReviewTask ensureTask(RiskDecision decision) {
        if (decision == null || decision.getDecisionId() == null) {
            throw new ServiceException("复审任务对应的决策不能为空");
        }
        if (!RiskResult.MANUAL.getCode().equals(decision.getRiskResult())
            && !RiskResult.SUPPLEMENT.getCode().equals(decision.getRiskResult())) {
            throw new ServiceException("仅人工或补件路由可生成复审任务");
        }
        RiskReviewTask existing = byDecision(decision.getDecisionId());
        if (existing != null) {
            return existing;
        }
        List<RiskDecisionRuleHit> hits = ruleHitMapper.selectList(QueryBuilder.lambda(RiskDecisionRuleHit.class)
            .eq(RiskDecisionRuleHit::getDecisionId, decision.getDecisionId())
            .eq(RiskDecisionRuleHit::getAttemptNo, decision.getAttemptNo())
            .eq(RiskDecisionRuleHit::getHitFlag, FinalFlag.Y.getCode())
            .build());
        RiskReviewTask task = new RiskReviewTask();
        task.setTaskNo("RRT-" + decision.getDecisionId());
        task.setDecisionId(decision.getDecisionId());
        task.setBizType(StringUtils.blankToDefault(decision.getBizType(), ""));
        task.setBizId(decision.getBizId());
        task.setCustomerId(decision.getCustomerId());
        task.setProductId(decision.getProductId());
        task.setApplyAmount(decision.getSuggestAmount());
        task.setCurrency(StringUtils.blankToDefault(decision.getCurrency(), "MXN"));
        task.setRiskLevel(StringUtils.blankToDefault(decision.getRiskLevel(), ""));
        task.setMachineResult(machineResult(decision, hits));
        task.setMachineReasonCodes(StringUtils.blankToDefault(decision.getReasonCodes(), "[]"));
        task.setFinalResult("");
        boolean supplement = RiskResult.SUPPLEMENT.getCode().equals(decision.getRiskResult());
        task.setReviewType(supplement ? "SUPPLEMENT" : "MANUAL");
        task.setTaskStatus(supplement ? ReviewStatus.WAITING_SUPPLEMENT.getCode() : ReviewStatus.PENDING.getCode());
        task.setPriority(priority(decision.getRiskLevel()));
        task.setSkillCode(skill(decision));
        task.setAssigneeName("");
        task.setHardLimitFlag(hits.stream().anyMatch(this::isHardLimit) ? FinalFlag.Y.getCode() : FinalFlag.N.getCode());
        task.setOverrideFlag(FinalFlag.N.getCode());
        task.setReasonCode("");
        task.setOpinion("");
        task.setDelFlag("0");
        try {
            if (reviewTaskMapper.insert(task) <= 0) {
                throw new ServiceException("复审任务保存失败");
            }
            return task;
        } catch (DuplicateKeyException exception) {
            RiskReviewTask concurrent = byDecision(decision.getDecisionId());
            if (concurrent == null) {
                throw exception;
            }
            return concurrent;
        }
    }

    @Override
    public RiskReviewTask queryEntityById(Long reviewTaskId) {
        return reviewTaskId == null ? null : reviewTaskMapper.selectById(reviewTaskId);
    }

    @Override
    public RiskReviewTaskVo queryById(Long reviewTaskId) {
        return reviewTaskMapper.selectVoById(reviewTaskId);
    }

    @Override
    public PageResult<RiskReviewTaskVo> queryQueue(RiskReviewTaskBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<RiskReviewTask> query = QueryBuilder.lambda(RiskReviewTask.class)
            .eqIfText(RiskReviewTask::getTaskNo, bo.getTaskNo())
            .eqIfPresent(RiskReviewTask::getDecisionId, bo.getDecisionId())
            .eqIfText(RiskReviewTask::getBizType, bo.getBizType())
            .eqIfPresent(RiskReviewTask::getBizId, bo.getBizId())
            .eqIfPresent(RiskReviewTask::getCustomerId, bo.getCustomerId())
            .eqIfPresent(RiskReviewTask::getProductId, bo.getProductId())
            .eqIfText(RiskReviewTask::getTaskStatus, bo.getTaskStatus())
            .eqIfText(RiskReviewTask::getPriority, bo.getPriority())
            .eqIfText(RiskReviewTask::getSkillCode, bo.getSkillCode())
            .eqIfPresent(RiskReviewTask::getAssigneeId, bo.getAssigneeId())
            .betweenParams(RiskReviewTask::getDueTime, bo.getParams(), "beginDueTime", "endDueTime")
            .orderByAsc(RiskReviewTask::getDueTime)
            .orderByDesc(RiskReviewTask::getReviewTaskId)
            .build();
        Page<RiskReviewTaskVo> page = reviewTaskMapper.selectVoPage(pageQuery.build(), query);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskReviewTaskVo claim(Long reviewTaskId, Long operatorId, String operatorName) {
        requireOperator(operatorId);
        RiskReviewTask task = requiredTask(reviewTaskId);
        if (Objects.equals(task.getAssigneeId(), operatorId)
            && (ReviewStatus.CLAIMED.getCode().equals(task.getTaskStatus())
            || ReviewStatus.IN_REVIEW.getCode().equals(task.getTaskStatus()))) {
            return reviewTaskMapper.selectVoById(reviewTaskId);
        }
        if (!ReviewStatus.PENDING.getCode().equals(task.getTaskStatus())) {
            throw new ServiceException("任务已被领取或当前状态不可领取");
        }
        LocalDateTime now = LocalDateTime.now();
        boolean updated = reviewTaskMapper.update(null, Wrappers.lambdaUpdate(RiskReviewTask.class)
            .eq(RiskReviewTask::getReviewTaskId, reviewTaskId)
            .eq(RiskReviewTask::getTaskStatus, ReviewStatus.PENDING.getCode())
            .eq(RiskReviewTask::getVersion, task.getVersion())
            .set(RiskReviewTask::getTaskStatus, ReviewStatus.CLAIMED.getCode())
            .set(RiskReviewTask::getAssigneeId, operatorId)
            .set(RiskReviewTask::getAssigneeName, operatorName)
            .set(RiskReviewTask::getClaimedTime, now)) > 0;
        if (!updated) {
            throw new ServiceException("任务领取冲突，请刷新队列");
        }
        appendAction(task, "CLAIM", operatorId, operatorName, "REVIEWER",
            ReviewStatus.CLAIMED.getCode(), "", "", "", null, null, now);
        return reviewTaskMapper.selectVoById(reviewTaskId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskReviewTaskVo assign(Long reviewTaskId, Long assigneeId, String assigneeName,
                                   Long operatorId, String operatorName) {
        requireOperator(operatorId);
        if (assigneeId == null || StringUtils.isBlank(assigneeName)) {
            throw new ServiceException("分派处理人不能为空");
        }
        if (Objects.equals(operatorId, assigneeId)) {
            throw new ServiceException("分派人与处理人相同，请由处理人自行领取");
        }
        RiskReviewTask task = requiredTask(reviewTaskId);
        if (!ReviewStatus.PENDING.getCode().equals(task.getTaskStatus())) {
            throw new ServiceException("仅待领取任务可分派");
        }
        LocalDateTime now = LocalDateTime.now();
        boolean updated = reviewTaskMapper.update(null, Wrappers.lambdaUpdate(RiskReviewTask.class)
            .eq(RiskReviewTask::getReviewTaskId, reviewTaskId)
            .eq(RiskReviewTask::getTaskStatus, ReviewStatus.PENDING.getCode())
            .eq(RiskReviewTask::getVersion, task.getVersion())
            .set(RiskReviewTask::getTaskStatus, ReviewStatus.CLAIMED.getCode())
            .set(RiskReviewTask::getAssigneeId, assigneeId)
            .set(RiskReviewTask::getAssigneeName, assigneeName)
            .set(RiskReviewTask::getClaimedTime, now)) > 0;
        if (!updated) {
            throw new ServiceException("任务分派冲突，请刷新队列");
        }
        appendAction(task, "ASSIGN", operatorId, operatorName, "DISPATCHER",
            ReviewStatus.CLAIMED.getCode(), "", "", "", null, null, now);
        return reviewTaskMapper.selectVoById(reviewTaskId);
    }

    @Override
    public RiskReviewDetailVo getDetail(Long reviewTaskId, Long operatorId, boolean sensitiveAllowed) {
        requireOperator(operatorId);
        RiskReviewTask task = requiredTask(reviewTaskId);
        RiskDecisionDetailVo evidence = evidenceQueryService.getOnlineDetail(task.getDecisionId());
        if (!sensitiveAllowed) {
            maskSensitive(evidence);
        }
        RiskReviewDetailVo detail = new RiskReviewDetailVo();
        detail.setTask(reviewTaskMapper.selectVoById(reviewTaskId));
        detail.setEvidence(evidence);
        detail.setSensitiveMasked(!sensitiveAllowed);
        return detail;
    }

    @Override
    public List<RiskReviewTask> findExpiredSupplements(LocalDateTime now, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 1000));
        return reviewTaskMapper.selectList(QueryBuilder.lambda(RiskReviewTask.class)
            .eq(RiskReviewTask::getTaskStatus, ReviewStatus.WAITING_SUPPLEMENT.getCode())
            .isNotNull(RiskReviewTask::getDueTime)
            .le(RiskReviewTask::getDueTime, now)
            .orderByAsc(RiskReviewTask::getDueTime, RiskReviewTask::getReviewTaskId)
            .last("LIMIT " + safeLimit)
            .build());
    }

    private RiskReviewTask byDecision(Long decisionId) {
        return reviewTaskMapper.selectOne(QueryBuilder.lambda(RiskReviewTask.class)
            .eq(RiskReviewTask::getDecisionId, decisionId)
            .build());
    }

    private String machineResult(RiskDecision decision, List<RiskDecisionRuleHit> hits) {
        if (hits.stream().anyMatch(hit -> RiskResult.REJECT.getCode().equals(hit.getHitResult()))) {
            return RiskResult.REJECT.getCode();
        }
        if (hits.stream().anyMatch(hit -> RiskResult.PASS.getCode().equals(hit.getHitResult()))) {
            return RiskResult.PASS.getCode();
        }
        return decision.getRiskResult();
    }

    private boolean isHardLimit(RiskDecisionRuleHit hit) {
        return FinalFlag.Y.getCode().equals(hit.getHardStopFlag())
            || FinalFlag.N.getCode().equals(hit.getOverrideAllowedFlag());
    }

    private String priority(String riskLevel) {
        if ("CRITICAL".equals(riskLevel)) {
            return "URGENT";
        }
        return "HIGH".equals(riskLevel) ? "HIGH" : "NORMAL";
    }

    private String skill(RiskDecision decision) {
        if ("HIGH".equals(decision.getRiskLevel()) || "CRITICAL".equals(decision.getRiskLevel())) {
            return "SENIOR_REVIEW";
        }
        return decision.getProductId() == null ? "STANDARD_REVIEW" : "PRODUCT_" + decision.getProductId();
    }

    private void maskSensitive(RiskDecisionDetailVo detail) {
        if (detail.getDecision() != null) {
            detail.getDecision().setSnapshotUri("");
        }
        detail.getPayloads().stream().filter(this::isSensitive).forEach(payload -> {
            payload.setPayloadSummary(MASK);
            payload.setPayloadUri("");
        });
        detail.getFeatures().stream().filter(this::isSensitive).forEach(feature -> {
            feature.setValueString(MASK);
            feature.setValueNumber(null);
            feature.setValueBool(null);
            feature.setValueTime(null);
        });
        detail.getModels().stream().filter(this::isSensitive).forEach(model -> {
            model.setInputSummary(MASK);
            model.setInputUri("");
            model.setOutputData(MASK);
        });
        detail.getRuleHits().forEach(rule -> rule.setEvidenceData(MASK));
        detail.getReviewActions().forEach(action -> action.setSupplementUri(""));
    }

    private boolean isSensitive(com.folypay.risk.domain.vo.RiskDecisionPayloadVo payload) {
        return isSensitive(payload.getSensitiveLevel());
    }

    private boolean isSensitive(com.folypay.risk.domain.vo.RiskDecisionFeatureVo feature) {
        return isSensitive(feature.getSensitiveLevel());
    }

    private boolean isSensitive(com.folypay.risk.domain.vo.RiskDecisionModelVo model) {
        return isSensitive(model.getSensitiveLevel());
    }

    private boolean isSensitive(String level) {
        return "SENSITIVE".equals(level) || "HIGH_SENSITIVE".equals(level);
    }

    private void appendAction(RiskReviewTask task, String actionType, Long operatorId, String operatorName,
                              String operatorRole, String afterStatus, String reasonCode, String opinion,
                              String errorMsg, String supplementItems, LocalDateTime deadline, LocalDateTime now) {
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
        action.setBeforeResult(task.getMachineResult());
        action.setAfterResult(task.getFinalResult());
        action.setReasonCode(reasonCode);
        action.setOpinion(opinion);
        action.setSupplementItems(supplementItems);
        action.setSupplementUri("");
        action.setSupplementDeadline(deadline);
        action.setSeparationCheckStatus("NOT_REQUIRED");
        action.setHardLimitCheckStatus("NOT_REQUIRED");
        action.setActionStatus(StringUtils.isBlank(errorMsg) ? "SUCCESS" : "REJECTED");
        action.setActionTime(now);
        action.setErrorMsg(StringUtils.blankToDefault(errorMsg, ""));
        if (reviewActionMapper.insert(action) <= 0) {
            throw new ServiceException("复审任务动作保存失败");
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
        RiskReviewTask task = queryEntityById(reviewTaskId);
        if (task == null) {
            throw new ServiceException("复审任务不存在: " + reviewTaskId);
        }
        return task;
    }

    private void requireOperator(Long operatorId) {
        if (operatorId == null) {
            throw new ServiceException("操作人ID不能为空");
        }
    }
}
