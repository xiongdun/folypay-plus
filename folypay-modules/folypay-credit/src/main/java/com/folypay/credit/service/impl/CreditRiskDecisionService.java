package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditInstallmentSupplement;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.CreditRiskAction;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.LoanBizStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditInstallmentSupplementMapper;
import com.folypay.credit.mapper.CreditRiskActionMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.service.CreditLimitAdjustService;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * credit 风险决策投递、提交后即时触发、补偿与结果对账。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreditRiskDecisionService {

    private final ICreditOutboxEventService outboxService;
    private final RiskService riskService;
    private final ICreditApplyService creditApplyService;
    private final ILoanApplyService loanApplyService;
    private final CreditApplyMapper creditApplyMapper;
    private final LoanApplyMapper loanApplyMapper;
    private final JsonMapper jsonMapper;
    private final ExecutorService riskExecutor = Executors.newVirtualThreadPerTaskExecutor();

    @Autowired(required = false)
    private CreditApplyVersionMapper creditApplyVersionMapper;

    @Autowired(required = false)
    private CreditRiskActionMapper creditRiskActionMapper;

    @Autowired(required = false)
    private CreditLimitAdjustService creditLimitAdjustService;

    @Autowired(required = false)
    private CreditInstallmentSupplementMapper creditInstallmentSupplementMapper;

    @Autowired(required = false)
    private InstallmentJourneyServiceImpl installmentJourneyService;

    @Value("${credit.risk.reconcile-min-age-seconds:30}")
    private long reconcileMinAgeSeconds = 30L;

    @jakarta.annotation.PostConstruct
    void validateReconcileConfig() {
        if (reconcileMinAgeSeconds < 0) {
            throw new IllegalStateException("credit.risk.reconcile-min-age-seconds不能小于0");
        }
    }

    /**
     * 仅在进件本地事务成功提交后即时触发；无事务的测试或内部调用直接执行。
     */
    public void triggerAfterCommit(Long outboxId) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
            && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchAsync(outboxId);
                }
            });
            return;
        }
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            process(outboxId);
        }
    }

    private void dispatchAsync(Long outboxId) {
        try {
            riskExecutor.execute(() -> process(outboxId));
        } catch (RejectedExecutionException exception) {
            log.warn("credit风险决策即时触发被拒绝,等待补偿任务恢复,outboxId={}", outboxId, exception);
        }
    }

    @PreDestroy
    public void shutdown() {
        riskExecutor.shutdown();
    }

    /**
     * 处理同一 Outbox。所有远程及回写异常均转换为可重试状态，不向已提交进件传播。
     */
    public void process(Long outboxId) {
        CreditOutboxEvent event = outboxService.queryById(outboxId);
        if (event == null || "SUCCESS".equals(event.getPublishStatus()) || "DEAD".equals(event.getPublishStatus())) {
            return;
        }
        RiskResult result = null;
        try {
            if (!EncryptUtils.encryptBySha256(event.getPayloadData()).equals(event.getPayloadHash())) {
                throw new IllegalStateException("credit Outbox请求报文哈希校验失败");
            }
            RemoteRiskDecisionBo request = jsonMapper.readValue(event.getPayloadData(), RemoteRiskDecisionBo.class);
            outboxService.markProcessing(outboxId);
            if (event.getResultPayload() != null) {
                result = jsonMapper.readValue(event.getResultPayload(), RiskResult.class);
            } else {
                if (!"PENDING".equals(event.getPublishStatus())) {
                    result = riskService.getDecision(event.getSceneCode(), event.getRequestId());
                }
                if (result == null) {
                    result = riskService.evaluate(request);
                }
            }
            if (result == null) {
                result = RiskResult.technicalFailure(event.getRequestId(), "风险结果尚未生成");
            }
            if (isPendingResult(result)) {
                if (result.getDecisionId() != null) {
                    outboxService.markSubmitted(outboxId, result.getDecisionId());
                }
                if (!"LIMIT_ADJUST".equals(event.getSceneCode())) {
                    routeResult(event, result);
                }
                return;
            }
            if (!"FAIL".equals(result.getProcessStatus())) {
                outboxService.saveDecision(outboxId, result);
            }
            routeResult(event, result);
            if (!"FAIL".equals(result.getProcessStatus())) {
                outboxService.markCompleted(outboxId);
            } else {
                outboxService.markRetry(outboxId, reason(result));
            }
        } catch (RuntimeException exception) {
            log.warn("credit风险决策投递或回写失败,outboxId={}", outboxId, exception);
            safeMarkRetry(outboxId, exception.getMessage());
            safeRouteFailure(event, result, exception);
        }
    }

    /** SnailJob 补偿一个有限批次。 */
    public int compensate(int batchSize) {
        List<CreditOutboxEvent> events = outboxService.listPending(batchSize);
        events.forEach(event -> process(event.getOutboxId()));
        return events.size();
    }

    /**
     * 定时按原业务键调用 getDecision 恢复已决策但 credit 未完成回写的授信和用信。
     */
    public int reconcile(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        int recovered = 0;
        java.time.LocalDateTime before = java.time.LocalDateTime.now().minusSeconds(Math.max(0L, reconcileMinAgeSeconds));
        List<CreditApply> creditApplies = creditApplyMapper.selectList(Wrappers.<CreditApply>lambdaQuery()
            .eq(CreditApply::getBizStatus, GrantBizStatusEnum.APPLYING.getCode())
            .in(CreditApply::getProcessStatus, "PENDING", "PROCESSING", "FAIL")
            .and(wrapper -> wrapper.isNull(CreditApply::getCreateTime)
                .or().le(CreditApply::getCreateTime, before))
            .orderByAsc(CreditApply::getApplyId)
            .last("limit " + limit));
        for (CreditApply apply : creditApplies) {
            try {
                String requestId = effectiveCreditRequestId(apply);
                RiskResult result = riskService.getDecision("CREDIT", requestId);
                if (result != null && !isPendingResult(result)) {
                    result.setEventId("RECONCILE:" + apply.getApplyNo());
                    creditApplyService.applyRiskResult(apply.getApplyId(), result);
                    recovered++;
                }
            } catch (RuntimeException exception) {
                log.warn("授信风险结果对账失败,applyNo={}", apply.getApplyNo(), exception);
            }
        }
        List<LoanApply> loanApplies = loanApplyMapper.selectList(Wrappers.<LoanApply>lambdaQuery()
            .eq(LoanApply::getBizStatus, LoanBizStatusEnum.APPLYING.getCode())
            .in(LoanApply::getProcessStatus, "PENDING", "PROCESSING", "FAIL")
            .and(wrapper -> wrapper.isNull(LoanApply::getCreateTime)
                .or().le(LoanApply::getCreateTime, before))
            .orderByAsc(LoanApply::getLoanApplyId)
            .last("limit " + limit));
        for (LoanApply apply : loanApplies) {
            try {
                RiskResult result = riskService.getDecision("LOAN", apply.getApplyNo());
                if (result != null && !isPendingResult(result)) {
                    result.setEventId("RECONCILE:" + apply.getApplyNo());
                    loanApplyService.applyRiskResult(apply.getLoanApplyId(), result);
                    recovered++;
                }
            } catch (RuntimeException exception) {
                log.warn("用信风险结果对账失败,applyNo={}", apply.getApplyNo(), exception);
            }
        }
        recovered += reconcileLimitAdjust(limit, before);
        recovered += reconcileSupplements(limit, before);
        return recovered;
    }

    private String effectiveCreditRequestId(CreditApply apply) {
        if (creditApplyVersionMapper != null) {
            try {
                CreditApplyVersion version = creditApplyVersionMapper.selectLatestByApplyId(apply.getApplyId());
                if (version != null && version.getRiskRequestId() != null
                    && !version.getRiskRequestId().isBlank()) {
                    return version.getRiskRequestId();
                }
            } catch (RuntimeException exception) {
                log.debug("解析版本化授信请求号失败,applyId={}", apply.getApplyId(), exception);
            }
        }
        return apply.getApplyNo();
    }

    private int reconcileLimitAdjust(int limit, java.time.LocalDateTime before) {
        if (creditRiskActionMapper == null || creditLimitAdjustService == null) {
            return 0;
        }
        int recovered = 0;
        List<CreditRiskAction> actions = creditRiskActionMapper.selectList(Wrappers.<CreditRiskAction>lambdaQuery()
            .eq(CreditRiskAction::getActionType, CreditLimitAdjustService.ACTION_TYPE)
            .eq(CreditRiskAction::getActionStatus, "PROCESSING")
            .and(wrapper -> wrapper.isNull(CreditRiskAction::getCreateTime)
                .or().le(CreditRiskAction::getCreateTime, before))
            .orderByAsc(CreditRiskAction::getCreditActionId)
            .last("limit " + limit));
        for (CreditRiskAction action : actions) {
            try {
                RiskResult result = riskService.getDecision(CreditLimitAdjustService.SCENE_CODE,
                    action.getActionRequestId());
                if (result != null && !isPendingResult(result)) {
                    result.setEventId("RECONCILE:" + action.getActionRequestId());
                    creditLimitAdjustService.applyRiskResult(action.getActionRequestId(), result);
                    recovered++;
                }
            } catch (RuntimeException exception) {
                log.warn("额度调整风险结果对账失败,requestId={}", action.getActionRequestId(), exception);
            }
        }
        return recovered;
    }

    private int reconcileSupplements(int limit, java.time.LocalDateTime before) {
        if (creditInstallmentSupplementMapper == null || installmentJourneyService == null) {
            return 0;
        }
        int recovered = 0;
        List<CreditInstallmentSupplement> supplements = creditInstallmentSupplementMapper.selectList(
            Wrappers.<CreditInstallmentSupplement>lambdaQuery()
                .in(CreditInstallmentSupplement::getStatus, "PROCESSING", "UNKNOWN")
                .and(wrapper -> wrapper.isNull(CreditInstallmentSupplement::getCreateTime)
                    .or().le(CreditInstallmentSupplement::getCreateTime, before))
                .orderByAsc(CreditInstallmentSupplement::getSupplementId)
                .last("limit " + limit));
        for (CreditInstallmentSupplement supplement : supplements) {
            try {
                CreditApply apply = creditApplyMapper.selectById(supplement.getApplyId());
                if (apply == null || apply.getMallOrderNo() == null || apply.getApplyNo() == null) {
                    continue;
                }
                com.folypay.credit.api.domain.RemoteCreditActionVo receipt = installmentJourneyService.getSupplement(
                    apply.getMallOrderNo(), apply.getApplyNo(), supplement.getCustomerId(),
                    supplement.getRequestId());
                if (receipt != null && !"PROCESSING".equals(receipt.getStatus())
                    && !"UNKNOWN".equals(receipt.getStatus())) {
                    recovered++;
                }
            } catch (RuntimeException exception) {
                log.warn("补件风险结果对账失败,requestId={}", supplement.getRequestId(), exception);
            }
        }
        return recovered;
    }

    private boolean isPendingResult(RiskResult result) {
        if (result == null) {
            return false;
        }
        String status = result.getProcessStatus();
        return "PENDING".equalsIgnoreCase(status) || "PROCESSING".equalsIgnoreCase(status)
            || "WAITING_DATA".equalsIgnoreCase(status);
    }

    private void routeResult(CreditOutboxEvent event, RiskResult result) {
        result.setEventId(event.getEventId());
        if ("CREDIT".equals(event.getSceneCode())) {
            Long bizId = Long.valueOf(event.getAggregateId());
            creditApplyService.applyRiskResult(bizId, result);
        } else if ("LOAN".equals(event.getSceneCode())) {
            Long bizId = Long.valueOf(event.getAggregateId());
            loanApplyService.applyRiskResult(bizId, result);
        } else if ("LIMIT_ADJUST".equals(event.getSceneCode())) {
            if (creditLimitAdjustService != null) {
                creditLimitAdjustService.applyRiskResult(event.getRequestId(), result);
            }
        } else {
            throw new IllegalArgumentException("不支持的credit风险决策场景:" + event.getSceneCode());
        }
    }

    private void safeMarkRetry(Long outboxId, String error) {
        try {
            outboxService.markRetry(outboxId, error);
        } catch (RuntimeException retryException) {
            log.error("credit Outbox失败状态保存异常,outboxId={}", outboxId, retryException);
        }
    }

    private void safeRouteFailure(CreditOutboxEvent event, RiskResult result, RuntimeException exception) {
        try {
            RiskResult failure = RiskResult.technicalFailure(event.getRequestId(), exception.getMessage());
            failure.setDecisionId(result != null ? result.getDecisionId() : event.getDecisionId());
            routeResult(event, failure);
        } catch (RuntimeException routeException) {
            log.error("credit技术失败状态回写异常,outboxId={}", event.getOutboxId(), routeException);
        }
    }

    private String reason(RiskResult result) {
        return result.getReasons() == null || result.getReasons().isEmpty()
            ? "风险技术处理失败" : String.join(",", result.getReasons());
    }
}
