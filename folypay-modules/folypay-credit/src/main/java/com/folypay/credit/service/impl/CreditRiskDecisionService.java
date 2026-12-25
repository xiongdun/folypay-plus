package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.LoanBizStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
        List<CreditApply> creditApplies = creditApplyMapper.selectList(Wrappers.<CreditApply>lambdaQuery()
            .eq(CreditApply::getBizStatus, GrantBizStatusEnum.APPLYING.getCode())
            .in(CreditApply::getProcessStatus, "PENDING", "PROCESSING", "FAIL")
            .orderByAsc(CreditApply::getApplyId)
            .last("limit " + limit));
        for (CreditApply apply : creditApplies) {
            try {
                RiskResult result = riskService.getDecision("CREDIT", apply.getApplyNo());
                if (result != null) {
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
            .orderByAsc(LoanApply::getLoanApplyId)
            .last("limit " + limit));
        for (LoanApply apply : loanApplies) {
            try {
                RiskResult result = riskService.getDecision("LOAN", apply.getApplyNo());
                if (result != null) {
                    result.setEventId("RECONCILE:" + apply.getApplyNo());
                    loanApplyService.applyRiskResult(apply.getLoanApplyId(), result);
                    recovered++;
                }
            } catch (RuntimeException exception) {
                log.warn("用信风险结果对账失败,applyNo={}", apply.getApplyNo(), exception);
            }
        }
        return recovered;
    }

    private void routeResult(CreditOutboxEvent event, RiskResult result) {
        result.setEventId(event.getEventId());
        Long bizId = Long.valueOf(event.getAggregateId());
        if ("CREDIT".equals(event.getSceneCode())) {
            creditApplyService.applyRiskResult(bizId, result);
        } else if ("LOAN".equals(event.getSceneCode())) {
            loanApplyService.applyRiskResult(bizId, result);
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
