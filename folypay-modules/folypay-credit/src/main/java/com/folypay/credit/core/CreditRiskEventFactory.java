package com.folypay.credit.core;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.CreditCollectionCase;
import com.folypay.credit.domain.CreditCollectionPromise;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.risk.api.domain.RemoteRiskEventBo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * credit 贷后风险事件工厂，统一事件模式、业务关联和发生时点快照。
 */
public final class CreditRiskEventFactory {

    public static final String SCHEMA_VERSION = "1.0";
    public static final String SCENE_CODE = "POSTLOAN";
    public static final String OVERDUE_CALCULATION_VERSION = "OVERDUE_V1";

    private CreditRiskEventFactory() {
    }

    /** 放款成功事件。 */
    public static RemoteRiskEventBo loanDisbursed(LoanContract contract) {
        return loanDisbursed(contract, null);
    }

    /** 放款成功事件，并关联触发本地账务的支付交易。 */
    public static RemoteRiskEventBo loanDisbursed(LoanContract contract, CreditPaymentOrder paymentOrder) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("principal", contract.getPrincipal());
        snapshot.put("currency", contract.getCurrency());
        snapshot.put("loanTerm", contract.getLoanTerm());
        snapshot.put("disburseTime", contract.getDisburseTime());
        putPayment(snapshot, paymentOrder);
        RemoteRiskEventBo event = event("LOAN_DISBURSED", "LOAN", contract.getLoanContractId(), contract.getBillNo(),
            contract.getCustomerId(), contract.getProductId(), contract.getCreditContractId(),
            contract.getLoanContractId(), contract.getDisburseTime(), snapshot);
        if (paymentOrder != null) {
            event.setEventId("LOAN_DISBURSED:" + contract.getLoanContractId() + ":" + paymentOrder.getPaymentOrderId());
        }
        return event;
    }

    /** 还款核销事件，包含核销后的各期快照以支持逾期纠正和行为重算。 */
    public static RemoteRiskEventBo repaymentVerified(RepayApply apply, LoanContract contract,
                                                       List<RepaySchedule> schedules, WriteOffResult result) {
        return repaymentVerified(apply, contract, schedules, result, null);
    }

    /** 还款核销事件，重复恢复使用同一 paymentOrder 事实生成稳定事件关联。 */
    public static RemoteRiskEventBo repaymentVerified(RepayApply apply, LoanContract contract,
                                                       List<RepaySchedule> schedules, WriteOffResult result,
                                                       CreditPaymentOrder paymentOrder) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("verifiedAmount", apply.getRepayAmount());
        snapshot.put("currency", apply.getCurrency());
        snapshot.put("principalAmount", result.getPrincipal());
        snapshot.put("interestAmount", result.getInterest());
        snapshot.put("feeAmount", result.getFee());
        snapshot.put("taxAmount", result.getTax());
        snapshot.put("overdueAmount", result.getOverdue());
        List<Map<String, Object>> periods = new ArrayList<>();
        boolean overdue = false;
        for (RepaySchedule schedule : schedules) {
            Map<String, Object> period = new LinkedHashMap<>();
            period.put("scheduleId", schedule.getScheduleId());
            period.put("period", schedule.getPeriod());
            period.put("dueDate", schedule.getDueDate());
            period.put("remainAmount", schedule.getRemainAmount());
            period.put("overdueFee", schedule.getOverdueFee());
            period.put("status", schedule.getBizStatus());
            periods.add(period);
            overdue |= "OVERDUE".equals(schedule.getBizStatus());
        }
        snapshot.put("schedules", periods);
        snapshot.put("overdue", overdue);
        putPayment(snapshot, paymentOrder);
        RemoteRiskEventBo event = event("REPAY_VERIFIED", "REPAY", apply.getRepayApplyId(), apply.getApplyNo(),
            apply.getCustomerId(), contract == null ? null : contract.getProductId(), apply.getCreditContractId(),
            apply.getLoanContractId(), apply.getVerifyTime(), snapshot);
        if (paymentOrder != null) {
            event.setEventId("REPAY_VERIFIED:" + apply.getRepayApplyId() + ":" + paymentOrder.getPaymentOrderId());
        }
        return event;
    }

    /** 计划逾期事件。 */
    public static RemoteRiskEventBo overdue(RepaySchedule schedule, long overdueDays, LoanContract contract) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("scheduleId", schedule.getScheduleId());
        snapshot.put("period", schedule.getPeriod());
        snapshot.put("dueDate", schedule.getDueDate());
        snapshot.put("overdueDays", overdueDays);
        snapshot.put("remainAmount", schedule.getRemainAmount());
        snapshot.put("overdueFee", schedule.getOverdueFee());
        snapshot.put("calculationVersion", OVERDUE_CALCULATION_VERSION);
        snapshot.put("overdue", true);
        return event("OVERDUE", "REPAY_SCHEDULE", schedule.getScheduleId(), String.valueOf(schedule.getScheduleId()),
            contract == null ? null : contract.getCustomerId(), contract == null ? null : contract.getProductId(),
            schedule.getCreditContractId(), schedule.getLoanContractId(), LocalDateTime.now(), snapshot);
    }

    /** 借据结清事件。 */
    public static RemoteRiskEventBo settled(LoanContract contract) {
        return settled(contract, null);
    }

    /** 借据结清事件，并关联原支付交易。 */
    public static RemoteRiskEventBo settled(LoanContract contract, CreditPaymentOrder paymentOrder) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("settleTime", contract.getSettleTime());
        snapshot.put("overdue", false);
        putPayment(snapshot, paymentOrder);
        RemoteRiskEventBo event = event("SETTLED", "LOAN", contract.getLoanContractId(), contract.getBillNo(),
            contract.getCustomerId(), contract.getProductId(), contract.getCreditContractId(),
            contract.getLoanContractId(), contract.getSettleTime(), snapshot);
        if (paymentOrder != null) {
            event.setEventId("SETTLED:" + contract.getLoanContractId() + ":" + paymentOrder.getPaymentOrderId());
        }
        return event;
    }

    /** 催收登记事件，保留风险预警、结构化催记、承诺与幂等回执关联。 */
    public static RemoteRiskEventBo collectionResult(CollectionRecord record) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("collectionRecordId", record.getRecordId());
        snapshot.put("scheduleId", record.getScheduleId());
        snapshot.put("collectionType", record.getCollectionType());
        snapshot.put("collectionResult", record.getCollectionResult());
        snapshot.put("structuredResult", record.getStructuredResult());
        snapshot.put("structuredPayload", record.getStructuredPayload());
        snapshot.put("caseId", record.getCaseId());
        snapshot.put("contactChannel", record.getContactChannel());
        snapshot.put("promiseDate", record.getPromiseDate());
        snapshot.put("promiseAmount", record.getPromiseAmount());
        snapshot.put("overdueDays", record.getOverdueDays());
        snapshot.put("riskAlertId", record.getRiskAlertId());
        snapshot.put("riskActionRequestId", record.getRiskActionRequestId());
        snapshot.put("receiptNo", record.getReceiptNo());
        RemoteRiskEventBo event = event("COLLECTION_RESULT", "COLLECTION", record.getRecordId(),
            String.valueOf(record.getRecordId()), record.getCustomerId(), null, null, record.getLoanContractId(),
            LocalDateTime.now(), snapshot);
        if (record.getReceiptNo() != null && !record.getReceiptNo().isBlank()) {
            event.setEventId("COLLECTION_RESULT:" + record.getReceiptNo());
        }
        return event;
    }

    /** 承诺还款违约事件，关联原承诺、案件与优先级提升依据。 */
    public static RemoteRiskEventBo promiseBroken(CreditCollectionPromise promise, CreditCollectionCase collectionCase) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("promiseId", promise.getPromiseId());
        snapshot.put("promiseNo", promise.getPromiseNo());
        snapshot.put("promiseDate", promise.getPromiseDate());
        snapshot.put("promiseAmount", promise.getPromiseAmount());
        snapshot.put("promiseStatus", "BROKEN");
        snapshot.put("collectionResult", "PROMISE_BROKEN");
        snapshot.put("caseId", promise.getCaseId());
        snapshot.put("casePriority", collectionCase == null ? null : collectionCase.getPriority());
        snapshot.put("overdueDays", collectionCase == null ? null : collectionCase.getOverdueDays());
        snapshot.put("contactChannel", promise.getContactChannel());
        snapshot.put("collectorId", promise.getCollectorId());
        RemoteRiskEventBo event = event("PROMISE_BROKEN", "COLLECTION_PROMISE", promise.getPromiseId(),
            promise.getPromiseNo(), promise.getCustomerId(), null, null, promise.getLoanContractId(),
            promise.getBrokenTime() == null ? LocalDateTime.now() : promise.getBrokenTime(), snapshot);
        event.setEventId("PROMISE_BROKEN:" + promise.getPromiseNo());
        return event;
    }

    /** 承诺还款兑现事件，供风险行为评分与预警降级使用。 */
    public static RemoteRiskEventBo promiseKept(CreditCollectionPromise promise, CreditCollectionCase collectionCase,
                                                BigDecimal repaidAmount, LocalDateTime paidTime) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("promiseId", promise.getPromiseId());
        snapshot.put("promiseNo", promise.getPromiseNo());
        snapshot.put("promiseDate", promise.getPromiseDate());
        snapshot.put("promiseAmount", promise.getPromiseAmount());
        snapshot.put("repaidAmount", repaidAmount);
        snapshot.put("promiseStatus", "KEPT");
        snapshot.put("collectionResult", "PROMISE_KEPT");
        snapshot.put("caseId", promise.getCaseId());
        snapshot.put("casePriority", collectionCase == null ? null : collectionCase.getPriority());
        snapshot.put("contactChannel", promise.getContactChannel());
        snapshot.put("collectorId", promise.getCollectorId());
        RemoteRiskEventBo event = event("PROMISE_KEPT", "COLLECTION_PROMISE", promise.getPromiseId(),
            promise.getPromiseNo(), promise.getCustomerId(), null, null, promise.getLoanContractId(),
            paidTime == null ? LocalDateTime.now() : paidTime, snapshot);
        event.setEventId("PROMISE_KEPT:" + promise.getPromiseNo());
        return event;
    }

    private static RemoteRiskEventBo event(String type, String bizType, Long bizId, String bizNo,
                                           Long customerId, Long productId, Long creditContractId, Long loanContractId,
                                           LocalDateTime occurredAt, Map<String, Object> snapshot) {
        RemoteRiskEventBo event = new RemoteRiskEventBo();
        event.setEventId(type + ":" + bizId + ":" + IdWorker.getId());
        event.setEventType(type);
        event.setSceneCode(SCENE_CODE);
        event.setBizType(bizType);
        event.setBizId(bizId);
        event.setBizNo(bizNo);
        event.setCustomerId(customerId);
        event.setProductId(productId);
        event.setCreditContractId(creditContractId);
        event.setLoanContractId(loanContractId);
        event.setOccurredAt(occurredAt == null ? LocalDateTime.now() : occurredAt);
        event.setSchemaVersion(SCHEMA_VERSION);
        event.setTraceId("credit:" + event.getEventId());
        event.setContextSnapshot(snapshot);
        return event;
    }

    private static void putPayment(Map<String, Object> snapshot, CreditPaymentOrder paymentOrder) {
        if (paymentOrder == null) {
            return;
        }
        snapshot.put("paymentOrderId", paymentOrder.getPaymentOrderId());
        snapshot.put("paymentNo", paymentOrder.getPaymentNo());
        snapshot.put("paymentType", paymentOrder.getPaymentType());
        snapshot.put("paymentChannel", paymentOrder.getChannel());
        snapshot.put("channelTradeNo", paymentOrder.getChannelTradeNo());
    }
}
