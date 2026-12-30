package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.core.CreditRiskEventFactory;
import com.folypay.credit.core.WriteOffResult;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.enums.LoanContractStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.notify.MallNotifyService;
import com.folypay.credit.service.CreditCollectionPromiseService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 还款核销统一事务：手动核销与支付最终成功复用同一顺序冲销、额度恢复、结清和风险事件实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RepaymentPostingService {

    private final RepayApplyMapper applyMapper;
    private final RepayScheduleMapper scheduleMapper;
    private final RepayRecordMapper recordMapper;
    private final LoanContractMapper loanContractMapper;
    private final CreditProductMapper productMapper;
    private final CreditFlowChainExecutor flowChainExecutor;
    private final IBizStatusLogService bizStatusLogService;
    private final ICreditOutboxEventService outboxEventService;
    private final MallNotifyService mallNotifyService;

    @Autowired(required = false)
    private CreditCollectionPromiseService collectionPromiseService;

    /**
     * 渠道最终成功后先独立持久化“已扣款、待核销”事实；核销事务失败不回滚该事实，也不重复扣款。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void markDeducted(CreditPaymentOrder order) {
        RepayApply apply = applyMapper.selectById(order.getRepayApplyId());
        if (apply == null) {
            throw new ServiceException("还款申请不存在");
        }
        requirePaymentMatches(apply, order);
        if ("VERIFIED".equals(apply.getBizStatus())) {
            return;
        }
        if (!"TO_VERIFY".equals(apply.getBizStatus())) {
            throw new ServiceException("还款申请核销状态不允许记录扣款成功");
        }
        if (StringUtils.isNotBlank(apply.getPaymentTransNo())
            && !Objects.equals(apply.getPaymentTransNo(), order.getChannelTradeNo())) {
            throw new ServiceException("还款申请已关联不同渠道流水");
        }
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        apply.setBizStatus("TO_VERIFY");
        apply.setPaymentTransNo(order.getChannelTradeNo());
        apply.setPayChannel(order.getChannel());
        if (StringUtils.isNotBlank(order.getReferenceNo())) {
            apply.setOxxoReference(order.getReferenceNo());
        }
        applyMapper.updateById(apply);
    }

    @Transactional(rollbackFor = Exception.class)
    public void verify(Long repayApplyId, CreditPaymentOrder paymentOrder) {
        RepayApply apply = applyMapper.selectByIdForUpdate(repayApplyId);
        if (apply == null) {
            throw new ServiceException("还款申请不存在");
        }
        if (StringUtils.notEquals(ProcessStatusEnum.SUCCESS.getCode(), apply.getProcessStatus())) {
            throw new ServiceException("扣款未成功,不允许核销");
        }
        if ("VERIFIED".equals(apply.getBizStatus())) {
            if (paymentOrder != null) {
                requirePaymentMatches(apply, paymentOrder);
            }
            return;
        }
        if (paymentOrder != null) {
            requirePaymentMatches(apply, paymentOrder);
        }
        if (StringUtils.notEquals("TO_VERIFY", apply.getBizStatus())) {
            throw new ServiceException("当前核销状态不允许核销,状态:" + apply.getBizStatus());
        }
        List<RepaySchedule> schedules = scheduleMapper.selectList(com.folypay.common.mybatis.core.query.QueryBuilder
            .lambda(RepaySchedule.class)
            .eq(RepaySchedule::getLoanContractId, apply.getLoanContractId())
            .in(RepaySchedule::getBizStatus, Arrays.asList("NOT_DUE", "DUE", "PARTIAL", "OVERDUE"))
            .eq(apply.getPeriodNo() != null, RepaySchedule::getPeriod, apply.getPeriodNo())
            .orderByAsc(RepaySchedule::getPeriod)
            .build());
        LoanContract contract = loanContractMapper.selectById(apply.getLoanContractId());
        if (paymentOrder != null && (contract == null
            || !Objects.equals(contract.getLoanContractId(), paymentOrder.getLoanContractId()))) {
            throw new ServiceException("还款借据与支付交易归属不一致");
        }
        Map<RepaySchedule, String> beforeScheduleStatuses = new IdentityHashMap<>();
        schedules.forEach(schedule -> beforeScheduleStatuses.put(schedule, schedule.getBizStatus()));
        CreditFlowContext flowContext = new CreditFlowContext();
        flowContext.setBizType("REPAY");
        flowContext.setBizId(apply.getRepayApplyId());
        flowContext.setBizNo(apply.getApplyNo());
        flowContext.setRepayApply(apply);
        flowContext.setRepaySchedules(schedules);
        flowContext.setLoanContract(contract);
        if (contract != null && contract.getProductId() != null) {
            flowContext.setProduct(productMapper.selectById(contract.getProductId()));
        }
        flowChainExecutor.execute(CreditFlowChainExecutor.REPAY_CHAIN, flowContext);
        if (!(flowContext.getResult() instanceof WriteOffResult result)) {
            throw new ServiceException("还款链未生成有效核销结果");
        }
        if (apply.getRepayAmount() == null || result.total().compareTo(apply.getRepayAmount()) != 0) {
            throw new ServiceException("待核销还款计划不足以完整核销本次还款金额");
        }
        schedules.forEach(schedule -> {
            scheduleMapper.updateById(schedule);
            String before = beforeScheduleStatuses.get(schedule);
            if (!Objects.equals(before, schedule.getBizStatus())) {
                bizStatusLogService.recordTransition("REPAY_SCHEDULE", schedule.getScheduleId(),
                    apply.getApplyNo() + "-" + schedule.getPeriod(), null, null, before, schedule.getBizStatus(),
                    "REPAY_WRITE_OFF", paymentOrder == null ? "system" : "payment",
                    null, apply.getPaymentTransNo());
            }
        });
        Long existingRecords = recordMapper.selectCount(Wrappers.<RepayRecord>lambdaQuery()
            .eq(RepayRecord::getRepayApplyId, apply.getRepayApplyId()));
        if (existingRecords == null || existingRecords == 0) {
            RepayRecord record = new RepayRecord();
            record.setRepayApplyId(apply.getRepayApplyId());
            record.setLoanContractId(apply.getLoanContractId());
            record.setCreditContractId(apply.getCreditContractId());
            record.setCustomerId(apply.getCustomerId());
            record.setAmount(apply.getRepayAmount());
            record.setCurrency(apply.getCurrency());
            record.setPrincipalAmount(result.getPrincipal());
            record.setInterestAmount(result.getInterest());
            record.setFeeAmount(result.getFee());
            record.setTaxAmount(result.getTax());
            record.setOverdueAmount(result.getOverdue());
            record.setPayChannel(apply.getPayChannel());
            record.setTransNo(apply.getPaymentTransNo());
            record.setRepayTime(LocalDateTime.now());
            record.setBizStatus("SUCCESS");
            recordMapper.insert(record);
            bizStatusLogService.recordTransition("REPAY_RECORD", record.getRecordId(), apply.getApplyNo(),
                null, null, null, record.getBizStatus(), "REPAY_WRITE_OFF", "system", null,
                apply.getPaymentTransNo());
        }
        boolean settled = Boolean.TRUE.equals(flowContext.getVariables().get("settled")) && contract != null;
        if (settled) {
            Long unpaid = scheduleMapper.selectCount(Wrappers.<RepaySchedule>lambdaQuery()
                .eq(RepaySchedule::getLoanContractId, contract.getLoanContractId())
                .in(RepaySchedule::getBizStatus, "NOT_DUE", "DUE", "PARTIAL", "OVERDUE"));
            settled = unpaid == null || unpaid == 0;
        }
        if (settled) {
            String contractFrom = contract.getBizStatus();
            contract.setBizStatus(LoanContractStatusEnum.SETTLED.getCode());
            contract.setSettleTime(LocalDateTime.now());
            loanContractMapper.updateById(contract);
            bizStatusLogService.recordTransition("LOAN_CONTRACT", contract.getLoanContractId(), contract.getBillNo(),
                contract.getProcessStatus(), contract.getProcessStatus(), contractFrom, contract.getBizStatus(),
                "LOAN_SETTLED", "system", null, apply.getPaymentTransNo());
            mallNotifyService.notifyLoanSettled(contract, apply);
        }
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setBizStatus("VERIFIED");
        apply.setVerifyTime(LocalDateTime.now());
        applyMapper.updateById(apply);
        bizStatusLogService.recordTransition("REPAY", apply.getRepayApplyId(), apply.getApplyNo(),
            fromProcess, apply.getProcessStatus(), fromBiz, apply.getBizStatus(),
            "REPAY_VERIFY_SUCCESS", "system", null, apply.getPaymentTransNo());
        RemoteRiskEventBo repaymentEvent = CreditRiskEventFactory.repaymentVerified(
            apply, contract, schedules, result, paymentOrder);
        outboxEventService.enqueuePostloanEvent(repaymentEvent);
        if (collectionPromiseService != null) {
            try {
                collectionPromiseService.applyRepaymentVerified(repaymentEvent);
            } catch (RuntimeException exception) {
                log.warn("credit collection promise repayment matching skipped, repayApplyId={}",
                    apply == null ? null : apply.getRepayApplyId());
            }
        }
        if (contract != null && LoanContractStatusEnum.SETTLED.getCode().equals(contract.getBizStatus())) {
            outboxEventService.enqueuePostloanEvent(CreditRiskEventFactory.settled(contract, paymentOrder));
        }
    }

    private void requirePaymentMatches(RepayApply apply, CreditPaymentOrder order) {
        if (!Objects.equals(apply.getRepayApplyId(), order.getRepayApplyId())
            || !Objects.equals(apply.getApplyNo(), order.getBusinessNo())
            || !Objects.equals(apply.getLoanContractId(), order.getLoanContractId())
            || apply.getCustomerId() != null && order.getCustomerId() != null
            && !Objects.equals(apply.getCustomerId(), order.getCustomerId())
            || apply.getRepayAmount() == null || order.getAmount() == null
            || apply.getRepayAmount().compareTo(order.getAmount()) != 0
            || !Objects.equals(apply.getCurrency(), order.getCurrency())) {
            throw new ServiceException("还款申请金额、币种或归属与支付交易不一致");
        }
    }
}
