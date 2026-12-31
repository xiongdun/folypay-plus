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
import java.util.LinkedHashMap;
import java.util.Map;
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
            } else if ("CREDIT".equals(event.getSceneCode())) {
                result = resolveCreditAfterFraud(request);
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

    /**
     * 授信必须先取得反欺诈最终通过结论，才允许查询或执行 A 卡授信决策。
     * 反欺诈等待、人工、补件、拒绝和技术失败均返回原决策状态，不创建 CREDIT 决策。
     */
    private RiskResult resolveCreditAfterFraud(RemoteRiskDecisionBo request) {
        String requestId = request.getRequestId();
        RiskResult fraud = riskService.getDecision("FRAUD", requestId);
        if (fraud == null || isRetryableFailure(fraud)) {
            fraud = riskService.evaluate(fraudRequest(request));
        }
        if (fraud == null) {
            return blockedFailure(requestId, "反欺诈决策未返回结果", null);
        }
        if (isPendingResult(fraud)) {
            return markFraudStop(fraud, "FRAUD_PENDING");
        }
        if (!isFinalPass(fraud)) {
            return markFraudStop(fraud, isRetryableFailure(fraud)
                ? "FRAUD_EXECUTION_FAILED" : "FRAUD_NOT_PASSED");
        }
        RiskResult credit = riskService.getDecision("CREDIT", requestId);
        if (credit == null || isRetryableFailure(credit)) {
            credit = riskService.evaluate(request);
        }
        if (credit == null) {
            return blockedFailure(requestId, "授信决策未返回结果", fraud);
        }
        return linkCreditEvidence(credit, fraud);
    }

    /** 反欺诈请求保留原授信快照和业务标识，仅切换独立场景、决策域与幂等命名空间。 */
    private RemoteRiskDecisionBo fraudRequest(RemoteRiskDecisionBo credit) {
        RemoteRiskDecisionBo fraud = new RemoteRiskDecisionBo();
        fraud.setRequestId(credit.getRequestId());
        fraud.setSceneCode("FRAUD");
        fraud.setBizType("FRAUD");
        fraud.setBizId(credit.getBizId());
        fraud.setBizNo(credit.getBizNo());
        fraud.setChannelCode(credit.getChannelCode());
        fraud.setPartnerCode(credit.getPartnerCode());
        fraud.setCustomerId(credit.getCustomerId());
        fraud.setProductId(credit.getProductId());
        fraud.setOccurredAt(credit.getOccurredAt());
        fraud.setDecisionDomain("FRAUD");
        fraud.setContextSnapshot(credit.getContextSnapshot() == null
            ? new LinkedHashMap<>() : new LinkedHashMap<>(credit.getContextSnapshot()));
        Map<String, Object> extensions = credit.getExtensions() == null
            ? new LinkedHashMap<>() : new LinkedHashMap<>(credit.getExtensions());
        extensions.put("upstreamScene", "CREDIT");
        extensions.put("upstreamRequestId", credit.getRequestId());
        fraud.setExtensions(extensions);
        return fraud;
    }

    private RiskResult markFraudStop(RiskResult fraud, String skipReason) {
        Map<String, Object> extensions = ensureExtensions(fraud);
        extensions.put("fraudDecisionId", fraud.getDecisionId());
        extensions.put("fraudStageResult", fraud.getRiskResult());
        extensions.put("fraudStageFinalFlag", Boolean.TRUE.equals(fraud.getFinalFlag()));
        extensions.put("blockedByScene", "FRAUD");
        extensions.put("creditDecisionSkipped", true);
        extensions.put("creditSkipReason", skipReason);
        return fraud;
    }

    private RiskResult linkCreditEvidence(RiskResult credit, RiskResult fraud) {
        Map<String, Object> extensions = ensureExtensions(credit);
        extensions.put("fraudDecisionId", fraud.getDecisionId());
        extensions.put("fraudRequestId", fraud.getRequestId());
        extensions.put("fraudStageResult", fraud.getRiskResult());
        extensions.put("fraudStageFinalFlag", Boolean.TRUE.equals(fraud.getFinalFlag()));
        Object fraudStageScore = fraud.getFraudScore() != null ? fraud.getFraudScore() : fraud.getScore();
        if (fraudStageScore != null) {
            extensions.put("fraudStageScore", fraudStageScore);
        }
        extensions.put("creditDecisionSkipped", false);
        extensions.put("fraudGate", "PASSED");
        return credit;
    }

    private RiskResult blockedFailure(String requestId, String reason, RiskResult fraud) {
        RiskResult failure = RiskResult.technicalFailure(requestId, reason);
        Map<String, Object> extensions = ensureExtensions(failure);
        if (fraud != null) {
            extensions.put("fraudDecisionId", fraud.getDecisionId());
            extensions.put("fraudStageResult", fraud.getRiskResult());
        }
        extensions.put("blockedByScene", "FRAUD");
        extensions.put("creditDecisionSkipped", true);
        extensions.put("creditSkipReason", "FRAUD_EXECUTION_FAILED");
        return failure;
    }

    private Map<String, Object> ensureExtensions(RiskResult result) {
        if (result.getExtensions() == null) {
            result.setExtensions(new LinkedHashMap<>());
        }
        return result.getExtensions();
    }

    private boolean isFinalPass(RiskResult result) {
        return result != null && "PASS".equals(result.getRiskResult()) && Boolean.TRUE.equals(result.getFinalFlag());
    }

    private boolean isRetryableFailure(RiskResult result) {
        return result != null && ("FAIL".equals(result.getProcessStatus())
            || "FAIL".equals(result.getRiskResult()));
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
                RiskResult result = reconcileCreditAfterFraud(requestId);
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

    /** 对账只推进已满足反欺诈门禁的授信；人工结论经复审改为 PASS 后可从原 Outbox 恢复 A 卡。 */
    private RiskResult reconcileCreditAfterFraud(String requestId) {
        RiskResult fraud = riskService.getDecision("FRAUD", requestId);
        if (fraud == null) {
            RemoteRiskDecisionBo request = loadCreditRequest(requestId);
            return request == null ? null : resolveCreditAfterFraud(request);
        }
        if (isPendingResult(fraud) || isRetryableFailure(fraud)) {
            return null;
        }
        if (!isFinalPass(fraud)) {
            return "REJECT".equals(fraud.getRiskResult()) && Boolean.TRUE.equals(fraud.getFinalFlag())
                ? markFraudStop(fraud, "FRAUD_NOT_PASSED") : null;
        }
        RiskResult credit = riskService.getDecision("CREDIT", requestId);
        if (credit != null && !isPendingResult(credit) && !isRetryableFailure(credit)) {
            return linkCreditEvidence(credit, fraud);
        }
        RemoteRiskDecisionBo request = loadCreditRequest(requestId);
        if (request == null) {
            return null;
        }
        if (credit == null || isRetryableFailure(credit)) {
            credit = riskService.evaluate(request);
        }
        return credit == null ? blockedFailure(requestId, "授信决策未返回结果", fraud)
            : linkCreditEvidence(credit, fraud);
    }

    private RemoteRiskDecisionBo loadCreditRequest(String requestId) {
        CreditOutboxEvent event = outboxService.queryDecisionRequest("CREDIT", requestId);
        if (event == null || event.getPayloadData() == null) {
            return null;
        }
        if (!EncryptUtils.encryptBySha256(event.getPayloadData()).equals(event.getPayloadHash())) {
            throw new IllegalStateException("credit Outbox请求报文哈希校验失败");
        }
        return jsonMapper.readValue(event.getPayloadData(), RemoteRiskDecisionBo.class);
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
