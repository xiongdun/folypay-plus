package com.folypay.credit.admin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.admin.domain.vo.CreditAuditEventVo;
import com.folypay.credit.admin.domain.vo.CreditAuditRiskEvidenceVo;
import com.folypay.credit.admin.domain.vo.CreditAuditTimelineVo;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.domain.ApproveLog;
import com.folypay.credit.domain.BizStatusLog;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditLineLog;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.FlowNodeLog;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.vo.ApproveLogVo;
import com.folypay.credit.domain.vo.BizStatusLogVo;
import com.folypay.credit.domain.vo.CollectionRecordVo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditLineLogVo;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.domain.vo.FlowNodeLogVo;
import com.folypay.credit.domain.vo.LoanApplyVo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.domain.vo.RepayApplyVo;
import com.folypay.credit.domain.vo.RepayRecordVo;
import com.folypay.credit.domain.vo.RepayScheduleVo;
import com.folypay.credit.mapper.ApproveLogMapper;
import com.folypay.credit.mapper.BizStatusLogMapper;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineLogMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.FlowNodeLogMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.ICreditRiskActionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 获客授信与贷后审计聚合。只读取真实业务/日志表记录，空来源保持为空，不合成节点或成功事实。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreditAuditAdminService {

    private final CreditApplyMapper applyMapper;
    private final CreditContractMapper creditContractMapper;
    private final CreditLineMapper lineMapper;
    private final CreditLineLogMapper lineLogMapper;
    private final LoanApplyMapper loanApplyMapper;
    private final LoanContractMapper loanContractMapper;
    private final RepayScheduleMapper scheduleMapper;
    private final RepayApplyMapper repayApplyMapper;
    private final RepayRecordMapper repayRecordMapper;
    private final CreditPaymentOrderMapper paymentOrderMapper;
    private final CollectionRecordMapper collectionRecordMapper;
    private final FlowNodeLogMapper flowNodeLogMapper;
    private final ApproveLogMapper approveLogMapper;
    private final BizStatusLogMapper bizStatusLogMapper;
    private final CreditOutboxEventMapper outboxMapper;
    private final CreditAdminReviewService reviewService;
    private final CreditRemoteSummaryService remoteSummaryService;
    private final CreditAdminAccessLogService accessLogService;
    private final ICreditRiskActionService riskActionService;

    @Autowired(required = false)
    private CreditApplyVersionMapper creditApplyVersionMapper;

    public CreditAuditTimelineVo timeline(String businessType, Long businessId) {
        String type = businessType == null ? "" : businessType.trim().toUpperCase();
        if ("CREDIT".equals(type)) {
            return creditTimeline(businessId);
        }
        if ("LOAN".equals(type)) {
            return loanTimeline(businessId);
        }
        throw new ServiceException("不支持的审计业务类型:" + businessType);
    }

    /**
     * 风险证据摘要独立权限入口；授权后记录访问审计，risk 不可用时只返回局部 UNAVAILABLE。
     */
    public CreditAuditRiskEvidenceVo riskEvidence(String businessType, Long businessId, String actorId) {
        String type = businessType == null ? "" : businessType.trim().toUpperCase();
        String businessNo;
        String riskRequestId;
        Long riskDecisionId;
        String resourceType;
        if ("CREDIT".equals(type)) {
            CreditApplyVo apply = businessId == null ? null : applyMapper.selectAdminById(businessId);
            if (apply == null) {
                throw new ServiceException("授信申请不存在或无权访问");
            }
            businessNo = apply.getApplyNo();
            riskRequestId = riskRequestIdOf(businessId, apply.getApplyNo());
            riskDecisionId = apply.getRiskDecisionId();
            resourceType = "CREDIT_APPLY";
        } else if ("LOAN".equals(type)) {
            LoanApplyVo loan = businessId == null ? null : loanApplyMapper.selectAdminById(businessId);
            if (loan == null) {
                throw new ServiceException("用信申请不存在或无权访问");
            }
            businessNo = loan.getApplyNo();
            riskRequestId = loan.getApplyNo();
            riskDecisionId = loan.getRiskDecisionId();
            resourceType = "LOAN_APPLY";
        } else {
            throw new ServiceException("不支持的风险证据业务类型:" + businessType);
        }
        accessLogService.record(actorId, "VIEW_RISK_EVIDENCE", resourceType, String.valueOf(businessId),
            true, "查看风险决策授权摘要", riskRequestId);
        CreditAuditRiskEvidenceVo vo = new CreditAuditRiskEvidenceVo();
        vo.setBusinessType(type);
        vo.setBusinessId(businessId);
        vo.setBusinessNo(businessNo);
        vo.setRiskDecisionId(riskDecisionId);
        vo.setRiskRequestId(riskRequestId);
        vo.setSummary(remoteSummaryService.riskSummary(type, riskRequestId));
        vo.setRiskDetailRoute(riskDecisionId == null ? null : "/risk/decision/detail/" + riskDecisionId);
        return vo;
    }

    /**
     * 按原风险处置请求号查询 credit 回执，不重新执行处置。
     */
    public RemoteCreditActionVo riskAction(String actionRequestId, String actorId) {
        accessLogService.record(actorId, "VIEW_RISK_ACTION", "RISK_ACTION",
            String.valueOf(actionRequestId), true, "按原请求号查询风险处置回执", actionRequestId);
        return riskActionService.query(actionRequestId);
    }

    private String riskRequestIdOf(Long applyId, String applyNo) {
        if (creditApplyVersionMapper != null) {
            try {
                CreditApplyVersion version = creditApplyVersionMapper.selectLatestByApplyId(applyId);
                if (version != null && StringUtils.isNotBlank(version.getRiskRequestId())) {
                    return version.getRiskRequestId();
                }
            } catch (RuntimeException exception) {
                log.debug("解析版本化授信风险请求号失败,applyId={}", applyId, exception);
            }
        }
        return applyNo;
    }

    private CreditAuditTimelineVo creditTimeline(Long applyId) {
        CreditApplyVo apply = applyId == null ? null : applyMapper.selectAdminById(applyId);
        if (apply == null) {
            throw new ServiceException("授信申请不存在或无权访问");
        }
        TimelineBuilder builder = new TimelineBuilder("CREDIT", applyId, apply.getApplyNo());
        builder.customerId = apply.getCustomerId();
        builder.mallOrderNo = apply.getMallOrderNo();

        flowNodeLogMapper.selectVoList(QueryBuilder.lambda(FlowNodeLog.class)
                .eq(FlowNodeLog::getBizType, "CREDIT")
                .and(wrapper -> wrapper.eq(FlowNodeLog::getBizId, applyId).or().eq(FlowNodeLog::getBizNo, apply.getApplyNo()))
                .orderByAsc(FlowNodeLog::getLogId).build())
            .forEach(node -> builder.add(fromFlowNode(node)));
        approveLogMapper.selectVoList(QueryBuilder.lambda(ApproveLog.class)
                .eq(ApproveLog::getBizType, "CREDIT")
                .and(wrapper -> wrapper.eq(ApproveLog::getBizId, applyId).or().eq(ApproveLog::getBizNo, apply.getApplyNo()))
                .orderByAsc(ApproveLog::getLogId).build())
            .forEach(log -> builder.add(fromApproval(log)));
        bizStatusLogMapper.selectVoList(QueryBuilder.lambda(BizStatusLog.class)
                .eq(BizStatusLog::getBizType, "CREDIT")
                .and(wrapper -> wrapper.eq(BizStatusLog::getBizId, applyId).or().eq(BizStatusLog::getBizNo, apply.getApplyNo()))
                .orderByAsc(BizStatusLog::getLogId).build())
            .forEach(log -> builder.add(fromStatus(log)));
        outboxMapper.selectList(QueryBuilder.lambda(CreditOutboxEvent.class)
                .eq(CreditOutboxEvent::getAggregateType, "CREDIT")
                .eq(CreditOutboxEvent::getAggregateId, String.valueOf(applyId))
                .orderByAsc(CreditOutboxEvent::getOutboxId).build())
            .forEach(event -> builder.add(fromOutbox(event)));

        CreditContract contract = first(creditContractMapper.selectList(QueryBuilder.lambda(CreditContract.class)
            .eq(CreditContract::getApplyId, applyId)
            .orderByAsc(CreditContract::getContractId).build()));
        if (contract != null) {
            builder.contractNo = contract.getContractNo();
            builder.add(contractEvent(contract));
            bizStatusLogMapper.selectVoList(QueryBuilder.lambda(BizStatusLog.class)
                    .eq(BizStatusLog::getBizType, "CREDIT_CONTRACT")
                    .and(wrapper -> wrapper.eq(BizStatusLog::getBizId, contract.getContractId())
                        .or().eq(BizStatusLog::getBizNo, contract.getContractNo()))
                    .orderByAsc(BizStatusLog::getLogId).build())
                .forEach(log -> builder.add(fromStatus(log)));
            CreditLine line = first(lineMapper.selectList(QueryBuilder.lambda(CreditLine.class)
                .eq(CreditLine::getCreditContractId, contract.getContractId())
                .orderByDesc(CreditLine::getLineId).build()));
            if (line != null) {
                lineLogMapper.selectVoList(QueryBuilder.lambda(CreditLineLog.class)
                        .eq(CreditLineLog::getLineId, line.getLineId())
                        .and(wrapper -> wrapper.isNull(CreditLineLog::getRefNo)
                            .or().eq(CreditLineLog::getRefNo, apply.getApplyNo())
                            .or().eq(CreditLineLog::getRefNo, contract.getContractNo()))
                        .orderByAsc(CreditLineLog::getLogId).build())
                    .forEach(log -> builder.add(fromLineLog(log)));
            }
        }
        reviewService.listByBusiness("GRANT_MANUAL_OVERRIDE", applyId)
            .forEach(review -> builder.add(fromReview(review)));
        return builder.build();
    }

    private CreditAuditTimelineVo loanTimeline(Long loanContractId) {
        LoanContractVo contract = loanContractId == null ? null : loanContractMapper.selectAdminById(loanContractId);
        if (contract == null) {
            throw new ServiceException("借据不存在或无权访问");
        }
        TimelineBuilder builder = new TimelineBuilder("LOAN", loanContractId, contract.getBillNo());
        builder.customerId = contract.getCustomerId();
        builder.billNo = contract.getBillNo();
        builder.contractNo = contract.getContractNo();
        builder.add(loanContractEvent(contract));

        LoanApplyVo loanApply = contract.getLoanApplyId() == null ? null : loanApplyMapper.selectVoById(contract.getLoanApplyId());
        if (loanApply != null) {
            bizStatusLogMapper.selectVoList(QueryBuilder.lambda(BizStatusLog.class)
                    .eq(BizStatusLog::getBizType, "LOAN")
                    .and(wrapper -> wrapper.eq(BizStatusLog::getBizId, loanApply.getLoanApplyId())
                        .or().eq(BizStatusLog::getBizNo, loanApply.getApplyNo()))
                    .orderByAsc(BizStatusLog::getLogId).build())
                .forEach(log -> builder.add(fromStatus(log)));
        }
        bizStatusLogMapper.selectVoList(QueryBuilder.lambda(BizStatusLog.class)
                .eq(BizStatusLog::getBizType, "LOAN_CONTRACT")
                .and(wrapper -> wrapper.eq(BizStatusLog::getBizId, loanContractId)
                    .or().eq(BizStatusLog::getBizNo, contract.getBillNo()))
                .orderByAsc(BizStatusLog::getLogId).build())
            .forEach(log -> builder.add(fromStatus(log)));

        Set<String> relatedRefs = new HashSet<>();
        addRef(relatedRefs, contract.getBillNo());
        addRef(relatedRefs, contract.getContractNo());
        if (loanApply != null) {
            addRef(relatedRefs, loanApply.getApplyNo());
            addRef(relatedRefs, loanApply.getLoanRequestId());
        }

        List<RepayScheduleVo> schedules = scheduleMapper.selectVoList(QueryBuilder.lambda(RepaySchedule.class)
            .eq(RepaySchedule::getLoanContractId, loanContractId)
            .orderByAsc(RepaySchedule::getPeriod).build());
        schedules.forEach(schedule -> {
            builder.add(scheduleEvent(schedule));
            addRef(relatedRefs, String.valueOf(schedule.getScheduleId()));
        });
        List<RepayApplyVo> repayApplies = repayApplyMapper.selectVoList(QueryBuilder.lambda(RepayApply.class)
            .eq(RepayApply::getLoanContractId, loanContractId)
            .orderByAsc(RepayApply::getRepayApplyId).build());
        repayApplies.forEach(apply -> {
            builder.add(repayApplyEvent(apply));
            addRef(relatedRefs, apply.getApplyNo());
        });
        List<RepayRecordVo> records = repayRecordMapper.selectVoList(QueryBuilder.lambda(RepayRecord.class)
            .eq(RepayRecord::getLoanContractId, loanContractId)
            .orderByAsc(RepayRecord::getRecordId).build());
        records.forEach(record -> {
            builder.add(writeOffEvent(record));
            addRef(relatedRefs, record.getTransNo());
        });
        List<CreditPaymentOrderVo> payments = paymentOrderMapper.selectVoList(
            QueryBuilder.lambda(CreditPaymentOrder.class)
                .eq(CreditPaymentOrder::getLoanContractId, loanContractId)
                .orderByAsc(CreditPaymentOrder::getPaymentOrderId).build());
        payments.forEach(payment -> {
            builder.add(paymentEvent(payment));
            addRef(relatedRefs, payment.getBusinessRequestNo());
            addRef(relatedRefs, payment.getBusinessNo());
        });
        List<CollectionRecordVo> collections = collectionRecordMapper.selectVoList(
            QueryBuilder.lambda(CollectionRecord.class)
                .eq(CollectionRecord::getLoanContractId, loanContractId)
                .orderByAsc(CollectionRecord::getRecordId).build());
        collections.forEach(collection -> builder.add(collectionEvent(collection)));

        CreditLine line = contract.getLineId() == null ? null : lineMapper.selectById(contract.getLineId());
        if (line != null) {
            lineLogMapper.selectVoList(QueryBuilder.lambda(CreditLineLog.class)
                    .eq(CreditLineLog::getLineId, line.getLineId())
                    .orderByAsc(CreditLineLog::getLogId).build())
                .stream().filter(log -> log.getRefNo() == null || relatedRefs.contains(log.getRefNo()))
                .forEach(log -> builder.add(fromLineLog(log)));
        }
        Set<String> aggregateIds = new HashSet<>(relatedRefs);
        aggregateIds.add(String.valueOf(loanContractId));
        List<CreditOutboxEvent> outboxEvents = outboxMapper.selectList(
            Wrappers.<CreditOutboxEvent>lambdaQuery()
                .in(CreditOutboxEvent::getAggregateType, List.of("LOAN", "REPAY", "REPAY_SCHEDULE", "COLLECTION"))
                .in(CreditOutboxEvent::getAggregateId, aggregateIds)
                .orderByAsc(CreditOutboxEvent::getOutboxId));
        outboxEvents.forEach(event -> builder.add(fromOutbox(event)));
        return builder.build();
    }

    private CreditAuditEventVo fromFlowNode(FlowNodeLogVo node) {
        CreditAuditEventVo event = base("NODE", "node:" + node.getLogId(), node.getNodeId());
        event.setTitle(node.getNodeName());
        event.setOccurredTime(node.getStartTime());
        event.setRecordedTime(node.getCreateTime());
        event.setRequestNo(node.getChainCode());
        event.setReferenceNo(node.getBizNo());
        event.setDetail(node.getNodeStatus() + (StringUtils.isBlank(node.getErrorMsg()) ? ""
            : " / " + node.getErrorMsg()));
        event.getAttributes().put("nodeStatus", node.getNodeStatus());
        event.getAttributes().put("nodeSeq", node.getNodeSeq());
        event.getAttributes().put("costTime", node.getCostTime());
        event.getAttributes().put("hasRawData", StringUtils.isNotBlank(node.getInputData())
            || StringUtils.isNotBlank(node.getOutputData()));
        return event;
    }

    private CreditAuditEventVo fromApproval(ApproveLogVo log) {
        CreditAuditEventVo event = base("APPROVAL", "approval:" + log.getLogId(), log.getAction());
        event.setTitle(log.getNode());
        event.setOccurredTime(log.getCreateTime());
        event.setRecordedTime(log.getCreateTime());
        event.setActor(log.getApprover());
        event.setReferenceNo(log.getBizNo());
        event.setRiskDecisionId(log.getRiskDecisionId());
        event.setDetail(log.getOpinion());
        return event;
    }

    private CreditAuditEventVo fromStatus(BizStatusLogVo log) {
        CreditAuditEventVo event = base("STATUS", "status:" + log.getLogId(), log.getAction());
        event.setOccurredTime(log.getOccurredTime() == null ? log.getCreateTime() : log.getOccurredTime());
        event.setRecordedTime(log.getCreateTime());
        event.setActor(log.getOperator());
        event.setRequestNo(log.getEventId());
        event.setReferenceNo(log.getBizNo());
        event.setFromStatus(log.getFromStatus());
        event.setToStatus(log.getToStatus());
        event.setFromProcessStatus(log.getFromProcessStatus());
        event.setToProcessStatus(log.getToProcessStatus());
        event.setRiskDecisionId(log.getRiskDecisionId());
        event.setDetail(log.getChangeReason());
        event.getAttributes().put("fromBizStatus", log.getFromBizStatus());
        event.getAttributes().put("toBizStatus", log.getToBizStatus());
        return event;
    }

    private CreditAuditEventVo fromOutbox(CreditOutboxEvent outbox) {
        CreditAuditEventVo event = base("RISK", "outbox:" + outbox.getOutboxId(), outbox.getEventType());
        event.setTitle(outbox.getSceneCode());
        event.setOccurredTime(outbox.getCreateTime());
        event.setRecordedTime(outbox.getPublishedTime() == null ? outbox.getUpdateTime() : outbox.getPublishedTime());
        event.setActor("credit-outbox");
        event.setRequestNo(outbox.getRequestId());
        event.setReferenceNo(outbox.getAggregateId());
        event.setRiskDecisionId(outbox.getDecisionId());
        event.setDetail(outbox.getPublishStatus() + (StringUtils.isBlank(outbox.getLastError()) ? ""
            : " / " + outbox.getLastError()));
        event.getAttributes().put("publishStatus", outbox.getPublishStatus());
        event.getAttributes().put("retryCount", outbox.getRetryCount());
        return event;
    }

    private CreditAuditEventVo fromLineLog(CreditLineLogVo log) {
        CreditAuditEventVo event = base("LINE", "line-log:" + log.getLogId(), log.getChangeType());
        event.setOccurredTime(log.getCreateTime());
        event.setRecordedTime(log.getCreateTime());
        event.setActor(log.getOperator());
        event.setRequestNo(log.getRefNo());
        event.setAmount(log.getChangeAmount());
        event.setDetail(log.getChangeReason());
        event.getAttributes().put("lineId", log.getLineId());
        event.getAttributes().put("refType", log.getRefType());
        event.getAttributes().put("beforeTotal", log.getBeforeTotal());
        event.getAttributes().put("afterTotal", log.getAfterTotal());
        event.getAttributes().put("beforeUsed", log.getBeforeUsed());
        event.getAttributes().put("afterUsed", log.getAfterUsed());
        event.getAttributes().put("beforeAvailable", log.getBeforeAvailable());
        event.getAttributes().put("afterAvailable", log.getAfterAvailable());
        event.getAttributes().put("beforeFrozen", log.getBeforeFrozen());
        event.getAttributes().put("afterFrozen", log.getAfterFrozen());
        return event;
    }

    private CreditAuditEventVo fromReview(com.folypay.credit.admin.domain.vo.CreditAdminReviewVo review) {
        CreditAuditEventVo event = base("MANUAL",
            "review:" + review.getReviewId(), "REVIEW_" + review.getStatus());
        event.setTitle(review.getCommandType());
        event.setOccurredTime(review.getReviewedTime() == null ? review.getRequestedTime() : review.getReviewedTime());
        event.setRecordedTime(review.getRequestedTime());
        event.setActor(StringUtils.blankToDefault(review.getReviewedBy(), review.getRequestedBy()));
        event.setRequestNo(review.getRequestId());
        event.setReferenceNo(String.valueOf(review.getBusinessId()));
        event.setDetail(StringUtils.blankToDefault(review.getReviewNote(), review.getReason()));
        event.getAttributes().put("requestedBy", review.getRequestedBy());
        event.getAttributes().put("reviewedBy", review.getReviewedBy());
        event.getAttributes().put("reviewStatus", review.getStatus());
        return event;
    }

    private CreditAuditEventVo contractEvent(CreditContract contract) {
        CreditAuditEventVo event = base("CONTRACT", "credit-contract:" + contract.getContractId(),
            "CREDIT_CONTRACT_" + contract.getBizStatus());
        event.setOccurredTime(contract.getSignDate() == null ? contract.getCreateTime() : contract.getSignDate());
        event.setRecordedTime(contract.getCreateTime());
        event.setRequestNo(contract.getPartnerReqNo());
        event.setReferenceNo(contract.getContractNo());
        event.setAmount(contract.getContractAmount());
        event.setCurrency(contract.getCurrency());
        event.setDetail(contract.getRemark());
        event.getAttributes().put("interestRate", contract.getInterestRate());
        event.getAttributes().put("catRate", contract.getCatRate());
        event.getAttributes().put("effectiveDate", contract.getEffectiveDate());
        event.getAttributes().put("expireDate", contract.getExpireDate());
        return event;
    }

    private CreditAuditEventVo loanContractEvent(LoanContractVo contract) {
        CreditAuditEventVo event = base("CONTRACT", "loan-contract:" + contract.getLoanContractId(),
            "LOAN_CONTRACT_" + contract.getBizStatus());
        event.setOccurredTime(contract.getDisburseTime() == null ? contract.getCreateTime() : contract.getDisburseTime());
        event.setRecordedTime(contract.getCreateTime());
        event.setRequestNo(contract.getPartnerReqNo());
        event.setReferenceNo(contract.getBillNo());
        event.setAmount(contract.getPrincipal());
        event.setCurrency(contract.getCurrency());
        event.setDetail(contract.getRemark());
        event.getAttributes().put("interestRate", contract.getInterestRate());
        event.getAttributes().put("catRate", contract.getCatRate());
        event.getAttributes().put("loanTerm", contract.getLoanTerm());
        event.getAttributes().put("disburseChannel", contract.getDisburseChannel());
        event.getAttributes().put("disburseTransNo", contract.getDisburseTransNo());
        return event;
    }

    private CreditAuditEventVo scheduleEvent(RepayScheduleVo schedule) {
        CreditAuditEventVo event = base("SCHEDULE", "schedule:" + schedule.getScheduleId(),
            "SCHEDULE_" + schedule.getBizStatus());
        event.setOccurredTime(schedule.getSettleDate() == null ? schedule.getCreateTime() : schedule.getSettleDate());
        event.setRecordedTime(schedule.getCreateTime());
        event.setReferenceNo(String.valueOf(schedule.getPeriod()));
        event.setDetail("期次" + schedule.getPeriod() + " " + schedule.getBizStatus());
        event.getAttributes().put("dueDate", schedule.getDueDate());
        event.getAttributes().put("principal", schedule.getPrincipal());
        event.getAttributes().put("interest", schedule.getInterest());
        event.getAttributes().put("fee", schedule.getFee());
        event.getAttributes().put("tax", schedule.getTax());
        event.getAttributes().put("overdueFee", schedule.getOverdueFee());
        event.getAttributes().put("paidPrincipal", schedule.getPaidPrincipal());
        event.getAttributes().put("paidInterest", schedule.getPaidInterest());
        event.getAttributes().put("paidFee", schedule.getPaidFee());
        event.getAttributes().put("paidTax", schedule.getPaidTax());
        event.getAttributes().put("remainAmount", schedule.getRemainAmount());
        return event;
    }

    private CreditAuditEventVo repayApplyEvent(RepayApplyVo apply) {
        CreditAuditEventVo event = base("PAYMENT", "repay-apply:" + apply.getRepayApplyId(),
            "REPAY_APPLY_" + apply.getBizStatus());
        event.setOccurredTime(apply.getRepayTime() == null ? apply.getCreateTime() : apply.getRepayTime());
        event.setRecordedTime(apply.getCreateTime());
        event.setRequestNo(StringUtils.blankToDefault(apply.getPartnerReqNo(), apply.getApplyNo()));
        event.setReferenceNo(apply.getPaymentTransNo());
        event.setFromStatus(apply.getProcessStatus());
        event.setToStatus(apply.getBizStatus());
        event.setAmount(apply.getRepayAmount());
        event.setCurrency(apply.getCurrency());
        event.setDetail("渠道:" + apply.getPayChannel() + " 扣款流程:" + apply.getProcessStatus());
        event.getAttributes().put("periodNo", apply.getPeriodNo());
        event.getAttributes().put("verifyTime", apply.getVerifyTime());
        return event;
    }

    private CreditAuditEventVo paymentEvent(CreditPaymentOrderVo payment) {
        CreditAuditEventVo event = base("PAYMENT", "payment:" + payment.getPaymentOrderId(),
            "PAYMENT_" + payment.getPaymentType() + "_" + payment.getStatus());
        event.setOccurredTime(payment.getAcceptedTime() == null ? payment.getCreateTime() : payment.getAcceptedTime());
        event.setRecordedTime(payment.getUpdateTime() == null ? payment.getCreateTime() : payment.getUpdateTime());
        event.setRequestNo(payment.getBusinessRequestNo());
        event.setReferenceNo(payment.getChannelTradeNo());
        event.setFromStatus(payment.getChannelResult());
        event.setToStatus(payment.getStatus());
        event.setAmount(payment.getAmount());
        event.setCurrency(payment.getCurrency());
        event.setDetail(payment.getChannel() + " / " + payment.getLocalPostingStatus());
        event.getAttributes().put("channel", payment.getChannel());
        event.getAttributes().put("localPostingStatus", payment.getLocalPostingStatus());
        event.getAttributes().put("failureCode", payment.getFailureCode());
        event.getAttributes().put("postedTime", payment.getPostedTime());
        return event;
    }

    private CreditAuditEventVo writeOffEvent(RepayRecordVo record) {
        CreditAuditEventVo event = base("WRITE_OFF", "repay-record:" + record.getRecordId(),
            "REPAY_RECORD_" + record.getBizStatus());
        event.setOccurredTime(record.getRepayTime() == null ? record.getCreateTime() : record.getRepayTime());
        event.setRecordedTime(record.getCreateTime());
        event.setRequestNo(record.getPartnerReqNo());
        event.setReferenceNo(record.getTransNo());
        event.setAmount(record.getAmount());
        event.setCurrency(record.getCurrency());
        event.setDetail("核销本金" + record.getPrincipalAmount() + " 利息" + record.getInterestAmount()
            + " 费用" + record.getFeeAmount() + " 税费" + record.getTaxAmount()
            + " 罚息" + record.getOverdueAmount());
        event.getAttributes().put("principalAmount", record.getPrincipalAmount());
        event.getAttributes().put("interestAmount", record.getInterestAmount());
        event.getAttributes().put("feeAmount", record.getFeeAmount());
        event.getAttributes().put("taxAmount", record.getTaxAmount());
        event.getAttributes().put("overdueAmount", record.getOverdueAmount());
        event.getAttributes().put("loanContractId", record.getLoanContractId());
        return event;
    }

    private CreditAuditEventVo collectionEvent(CollectionRecordVo record) {
        CreditAuditEventVo event = base("COLLECTION", "collection:" + record.getRecordId(),
            record.getCollectionType());
        event.setOccurredTime(record.getCreateTime());
        event.setRecordedTime(record.getCreateTime());
        event.setActor(record.getCollector());
        event.setRequestNo(record.getRiskActionRequestId());
        event.setReferenceNo(String.valueOf(record.getRecordId()));
        event.setRiskDecisionId(null);
        event.setDetail(record.getCollectionResult() + " / " + record.getContent());
        event.getAttributes().put("promiseDate", record.getPromiseDate());
        event.getAttributes().put("nextFollowTime", record.getNextFollowTime());
        event.getAttributes().put("overdueDays", record.getOverdueDays());
        event.getAttributes().put("riskAlertId", record.getRiskAlertId());
        event.getAttributes().put("recordSource", StringUtils.isNotBlank(record.getRiskActionRequestId())
            ? "RISK_ACTION" : "MANUAL_REGISTERED");
        event.getAttributes().put("deliveryStatus", StringUtils.isNotBlank(record.getRiskActionRequestId())
            ? "NOT_APPLICABLE" : "MANUAL_REGISTERED");
        return event;
    }

    private CreditAuditEventVo base(String source, String eventId, String eventType) {
        CreditAuditEventVo event = new CreditAuditEventVo();
        event.setSource(source);
        event.setEventId(eventId);
        event.setEventType(eventType);
        return event;
    }

    private static void addRef(Set<String> refs, String value) {
        if (StringUtils.isNotBlank(value)) {
            refs.add(value);
        }
    }

    private static <T> T first(List<T> values) {
        return values == null || values.isEmpty() ? null : values.getFirst();
    }

    /**
     * 时间线构造器只聚合传入记录，不生成占位事件。
     */
    private static final class TimelineBuilder {
        private final CreditAuditTimelineVo result = new CreditAuditTimelineVo();
        private final List<CreditAuditEventVo> events = new ArrayList<>();
        private Long customerId;
        private String contractNo;
        private String billNo;
        private String mallOrderNo;

        private TimelineBuilder(String businessType, Long businessId, String businessNo) {
            result.setBusinessType(businessType);
            result.setBusinessId(businessId);
            result.setBusinessNo(businessNo);
            result.setGeneratedTime(LocalDateTime.now());
        }

        private void add(CreditAuditEventVo event) {
            if (event != null) {
                events.add(event);
            }
        }

        private CreditAuditTimelineVo build() {
            events.sort(Comparator
                .comparing(CreditAuditEventVo::getOccurredTime, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(CreditAuditEventVo::getRecordedTime, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(CreditAuditEventVo::getEventId, Comparator.nullsLast(Comparator.naturalOrder())));
            result.setEvents(events);
            Map<String, Integer> counts = new LinkedHashMap<>();
            events.forEach(event -> counts.merge(event.getSource(), 1, Integer::sum));
            result.setSourceCounts(counts);
            result.setCustomerId(customerId);
            result.setContractNo(contractNo);
            result.setBillNo(billNo);
            result.setMallOrderNo(mallOrderNo);
            return result;
        }
    }
}
