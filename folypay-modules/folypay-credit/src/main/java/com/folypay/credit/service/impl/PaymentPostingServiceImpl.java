package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import com.folypay.credit.core.CreditRiskEventFactory;
import com.folypay.credit.core.RepayPlanResult;
import com.folypay.credit.core.payment.PaymentPostingException;
import com.folypay.credit.core.payment.PaymentPrivacy;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.enums.CreditContractStatusEnum;
import com.folypay.credit.enums.CreditLineStatusEnum;
import com.folypay.credit.enums.LoanBizStatusEnum;
import com.folypay.credit.enums.LoanContractStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.enums.ProductStatusEnum;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.notify.MallNotifyService;
import com.folypay.credit.service.IApproveLogService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.IPaymentPostingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/** 渠道最终事实驱动的本地账务事务；所有副作用与 posted 标记同事务提交或回滚。 */
@Service
@RequiredArgsConstructor
public class PaymentPostingServiceImpl implements IPaymentPostingService {

    private final CreditPaymentOrderMapper orderMapper;
    private final LoanApplyMapper loanApplyMapper;
    private final LoanContractMapper loanContractMapper;
    private final RepayScheduleMapper scheduleMapper;
    private final CreditProductMapper productMapper;
    private final CreditLineMapper lineMapper;
    private final CreditContractMapper creditContractMapper;
    private final RepayApplyMapper repayApplyMapper;
    private final CreditFlowChainExecutor flowChainExecutor;
    private final ICreditOutboxEventService outboxEventService;
    private final MallNotifyService mallNotifyService;
    private final IBizStatusLogService bizStatusLogService;
    private final IApproveLogService approveLogService;
    private final RepaymentPostingService repaymentPostingService;
    private final CreditPaymentProperties properties;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processTerminal(Long paymentOrderId) {
        CreditPaymentOrder order = requiredOrder(paymentOrderId);
        if (!isTerminal(order.getStatus())) {
            throw new ServiceException("支付交易尚无渠道终态,不能执行本地账务联动");
        }
        if ("POSTED".equals(order.getLocalPostingStatus())) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        Integer previousVersion = order.getVersion() == null ? 0 : order.getVersion();
        int claimed = orderMapper.update(null, Wrappers.<CreditPaymentOrder>lambdaUpdate()
            .set(CreditPaymentOrder::getLocalPostingStatus, "PROCESSING")
            .set(CreditPaymentOrder::getVersion, previousVersion + 1)
            .set(CreditPaymentOrder::getUpdateTime, now)
            .eq(CreditPaymentOrder::getPaymentOrderId, paymentOrderId)
            .eq(CreditPaymentOrder::getVersion, previousVersion)
            .ne(CreditPaymentOrder::getLocalPostingStatus, "POSTED"));
        if (claimed == 0) {
            CreditPaymentOrder current = requiredOrder(paymentOrderId);
            if ("POSTED".equals(current.getLocalPostingStatus())) {
                return;
            }
            throw new ServiceException("支付本地联动正在被其他消费者处理");
        }
        order.setVersion(previousVersion + 1);
        order.setLocalPostingStatus("PROCESSING");
        if ("SUCCESS".equals(order.getStatus())) {
            validateSuccessCommon(order);
            switch (order.getPaymentType()) {
                case "DOWN_PAYMENT" -> postDownPayment(order);
                case "DISBURSEMENT" -> postDisbursement(order, now);
                case "REPAYMENT" -> postRepayment(order);
                default -> throw new PaymentPostingException("OWNERSHIP_ANOMALY", "未知支付业务类型");
            }
        } else {
            switch (order.getPaymentType()) {
                case "DOWN_PAYMENT" -> mallNotifyService.notifyDownPaymentResult(order);
                case "DISBURSEMENT" -> markDisbursementFailed(order);
                case "REPAYMENT" -> markRepaymentFailed(order);
                default -> throw new PaymentPostingException("OWNERSHIP_ANOMALY", "未知支付业务类型");
            }
        }
        order.setLocalPostingStatus("POSTED");
        order.setPostingError(null);
        order.setPostedTime(now);
        order.setNextRecoveryTime(null);
        order.setUpdateTime(now);
        if (orderMapper.updateById(order) == 0) {
            throw new ServiceException("支付本地联动状态并发更新");
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void markPostingFailed(Long paymentOrderId, String errorCode, String errorSummary) {
        CreditPaymentOrder order = requiredOrder(paymentOrderId);
        if ("POSTED".equals(order.getLocalPostingStatus())) {
            return;
        }
        String code = StringUtils.blankToDefault(PaymentPrivacy.safe(errorCode, 64), "POSTING_FAILED");
        String message = PaymentPrivacy.safe(errorSummary, 440);
        LocalDateTime next = LocalDateTime.now().plus(recoveryBackoff());
        orderMapper.update(null, Wrappers.<CreditPaymentOrder>lambdaUpdate()
            .set(CreditPaymentOrder::getLocalPostingStatus, "FAILED")
            .set(CreditPaymentOrder::getPostingError, code + (message == null ? "" : ": " + message))
            .set(CreditPaymentOrder::getNextRecoveryTime, next)
            .setSql("version = version + 1")
            .eq(CreditPaymentOrder::getPaymentOrderId, paymentOrderId)
            .ne(CreditPaymentOrder::getLocalPostingStatus, "POSTED"));
        if (code.startsWith("OWNERSHIP_") || code.startsWith("AMOUNT_")
            || code.startsWith("CURRENCY_") || code.startsWith("CHANNEL_")) {
            approveLogService.recordIndependent("PAYMENT", paymentOrderId, order.getPaymentNo(),
                "PAYMENT_POSTING_BLOCK", "payment-posting", code,
                "渠道成功但本地入账门禁未通过:" + code, null);
        }
    }

    private void validateSuccessCommon(CreditPaymentOrder order) {
        if (StringUtils.isBlank(order.getChannelTradeNo())) {
            throw new PaymentPostingException("CHANNEL_FACT_MISSING", "渠道成功结果缺少渠道流水号");
        }
        if ("AMOUNT_MISMATCH".equals(order.getFailureCode())) {
            throw new PaymentPostingException("AMOUNT_MISMATCH", "渠道返回的业务金额与本地交易不一致");
        }
        if ("CURRENCY_MISMATCH".equals(order.getFailureCode())
            || !"MXN".equals(order.getCurrency()) || !Objects.equals(order.getCurrency(), order.getCurrency())) {
            throw new PaymentPostingException("CURRENCY_MISMATCH", "渠道币种与本地交易币种不一致");
        }
        BigDecimal fee = order.getFeeAmount() == null ? BigDecimal.ZERO : order.getFeeAmount();
        BigDecimal tax = order.getTaxAmount() == null ? BigDecimal.ZERO : order.getTaxAmount();
        BigDecimal received = order.getReceivedAmount() == null ? order.getAmount() : order.getReceivedAmount();
        BigDecimal expectedReceived = order.getAmount() == null ? null : order.getAmount().add(fee).add(tax);
        if (order.getAmount() == null || order.getAmount().compareTo(BigDecimal.ZERO) <= 0
            || fee.signum() < 0 || tax.signum() < 0
            || received == null || expectedReceived == null || received.compareTo(expectedReceived) != 0) {
            throw new PaymentPostingException("AMOUNT_MISMATCH", "渠道实收/实付与本地交易金额不一致");
        }
    }

    private void postDownPayment(CreditPaymentOrder order) {
        if (StringUtils.isBlank(order.getMallOrderNo()) || order.getCustomerId() == null
            || StringUtils.isNotBlank(order.getBusinessNo())
            && !order.getMallOrderNo().equals(order.getBusinessNo())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "首付交易订单或客户归属不完整");
        }
        if (order.getFeeAmount() != null && order.getFeeAmount().signum() < 0
            || order.getTaxAmount() != null && order.getTaxAmount().signum() < 0) {
            throw new PaymentPostingException("AMOUNT_MISMATCH", "首付费用/税费不能为负数");
        }
        mallNotifyService.notifyDownPaymentResult(order);
    }

    private void postDisbursement(CreditPaymentOrder order, LocalDateTime now) {
        LoanApply apply = order.getLoanApplyId() == null ? null : loanApplyMapper.selectById(order.getLoanApplyId());
        validateDisbursementContext(order, apply);
        LoanContract existing = loanContractMapper.selectOne(Wrappers.<LoanContract>lambdaQuery()
            .eq(LoanContract::getLoanApplyId, apply.getLoanApplyId()));
        if (existing != null) {
            if (!LoanBizStatusEnum.DISBURSED.getCode().equals(apply.getBizStatus())) {
                apply.setBizStatus(LoanBizStatusEnum.DISBURSED.getCode());
                apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
                loanApplyMapper.updateById(apply);
            }
            mallNotifyService.notifyLoanResult(apply, existing.getBillNo(), "SUCCESS", "放款成功");
            return;
        }
        if (!LoanBizStatusEnum.TO_DISBURSE.getCode().equals(apply.getBizStatus())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "用信申请状态不允许放款入账");
        }
        if (!ProcessStatusEnum.PROCESSING.getCode().equals(apply.getProcessStatus())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "用信申请未处于放款处理中");
        }
        CreditProduct product = productMapper.selectById(apply.getProductId());
        if (product == null) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "用信产品不存在");
        }
        validateRiskAndLimit(apply, product, now);
        LoanContract contract = new LoanContract();
        contract.setBillNo("LN" + com.baomidou.mybatisplus.core.toolkit.IdWorker.getId());
        contract.setCreditContractId(apply.getCreditContractId());
        contract.setLoanApplyId(apply.getLoanApplyId());
        contract.setLineId(apply.getLineId());
        contract.setCustomerId(apply.getCustomerId());
        contract.setProductId(apply.getProductId());
        contract.setPrincipal(apply.getLoanAmount());
        contract.setCurrency(apply.getCurrency());
        contract.setInterestRate(apply.getInterestRate() != null ? apply.getInterestRate() : product.getInterestRate());
        contract.setCatRate(product.getCatRate());
        contract.setRepayMethod(apply.getRepayMethod());
        contract.setLoanTerm(apply.getLoanTerm());
        contract.setDisburseTime(order.getFinalTime() == null ? now : order.getFinalTime());
        contract.setDisburseChannel(order.getChannel());
        contract.setDisburseTransNo(order.getChannelTradeNo());
        contract.setPartnerReqNo(apply.getPartnerReqNo());
        contract.setProcessStatus("DISBURSED");
        contract.setBizStatus(LoanContractStatusEnum.REPAYING.getCode());
        contract.setCreateTime(now);
        contract.setUpdateTime(now);

        CreditFlowContext flowContext = new CreditFlowContext();
        flowContext.setBizType("DISBURSE");
        flowContext.setBizId(apply.getLoanApplyId());
        flowContext.setBizNo(apply.getApplyNo());
        flowContext.setLoanApply(apply);
        flowContext.setLoanContract(contract);
        flowContext.setCreditLine(lineMapper.selectById(apply.getLineId()));
        flowContext.setProduct(product);
        flowChainExecutor.execute(CreditFlowChainExecutor.DISBURSE_CHAIN, flowContext);
        if (!(flowContext.getResult() instanceof RepayPlanResult plan)) {
            throw new ServiceException("放款链未生成有效还款计划");
        }
        contract.setDisburseTransNo(order.getChannelTradeNo());
        loanContractMapper.insert(contract);
        bizStatusLogService.recordTransition("LOAN_CONTRACT", contract.getLoanContractId(), contract.getBillNo(),
            null, contract.getProcessStatus(), null, contract.getBizStatus(), "DISBURSE_SUCCESS", "payment",
            apply.getRiskDecisionId(), order.getBusinessRequestNo());
        plan.getSchedules().forEach(schedule -> {
            schedule.setLoanContractId(contract.getLoanContractId());
            scheduleMapper.insert(schedule);
        });
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setBizStatus(LoanBizStatusEnum.DISBURSED.getCode());
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        loanApplyMapper.updateById(apply);
        bizStatusLogService.recordTransition("LOAN", apply.getLoanApplyId(), apply.getApplyNo(),
            fromProcess, apply.getProcessStatus(), fromBiz, apply.getBizStatus(), "DISBURSE_SUCCESS",
            "payment", apply.getRiskDecisionId(), order.getBusinessRequestNo());
        outboxEventService.enqueuePostloanEvent(CreditRiskEventFactory.loanDisbursed(contract, order));
        mallNotifyService.notifyLoanResult(apply, contract.getBillNo(), "SUCCESS", "放款成功");
    }

    private void validateDisbursementContext(CreditPaymentOrder order, LoanApply apply) {
        if (apply == null || !Objects.equals(apply.getLoanApplyId(), order.getLoanApplyId())
            || !Objects.equals(apply.getApplyNo(), order.getBusinessNo())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "放款交易与用信申请归属不一致");
        }
        if (!Objects.equals(apply.getCustomerId(), order.getCustomerId())
            || !Objects.equals(apply.getCreditContractId(), order.getCreditContractId())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "放款客户或授信合同归属不一致");
        }
        if (apply.getLoanAmount() == null || apply.getLoanAmount().compareTo(order.getAmount()) != 0) {
            throw new PaymentPostingException("AMOUNT_MISMATCH", "放款渠道金额与用信金额不一致");
        }
        if (!Objects.equals(apply.getCurrency(), order.getCurrency())) {
            throw new PaymentPostingException("CURRENCY_MISMATCH", "放款渠道币种与用信币种不一致");
        }
        if (LoanBizStatusEnum.INVALID.getCode().equals(apply.getBizStatus())
            || LoanBizStatusEnum.REJECTED.getCode().equals(apply.getBizStatus())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "已失效或拒绝的用信申请不得放款入账");
        }
    }

    private void validateRiskAndLimit(LoanApply apply, CreditProduct product, LocalDateTime now) {
        if (apply.getRiskDecisionId() == null || !"PASS".equals(apply.getRiskResult())
            || !"Y".equals(apply.getRiskFinalFlag())
            || !ProcessStatusEnum.SUCCESS.getCode().equals(apply.getRiskProcessStatus())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "用信未取得最终风险通过结论");
        }
        CreditLine line = lineMapper.selectById(apply.getLineId());
        if (line == null || !CreditLineStatusEnum.NORMAL.getCode().equals(line.getBizStatus())
            || line.getAvailableAmount() == null || line.getAvailableAmount().compareTo(apply.getLoanAmount()) < 0) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "额度账户不可用或可用额度不足");
        }
        if (!Objects.equals(line.getCreditContractId(), apply.getCreditContractId())
            || !Objects.equals(line.getCustomerId(), apply.getCustomerId())
            || !Objects.equals(line.getProductId(), apply.getProductId())
            || StringUtils.isNotBlank(line.getCurrency())
            && !Objects.equals(line.getCurrency(), apply.getCurrency())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "额度账户与用信归属或币种不一致");
        }
        CreditContract creditContract = creditContractMapper.selectById(apply.getCreditContractId());
        if (creditContract == null
            || !CreditContractStatusEnum.EFFECTIVE.getCode().equals(creditContract.getBizStatus())
            || !Objects.equals(creditContract.getCustomerId(), apply.getCustomerId())
            || !Objects.equals(creditContract.getProductId(), apply.getProductId())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "授信合同无效或归属不一致");
        }
        if (!ProductStatusEnum.ON_SHELF.getCode().equals(product.getBizStatus())
            || product.getCurrency() != null && !Objects.equals(product.getCurrency(), apply.getCurrency())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "用信产品不可用或币种不一致");
        }
    }

    private void markDisbursementFailed(CreditPaymentOrder order) {
        LoanApply apply = order.getLoanApplyId() == null ? null : loanApplyMapper.selectById(order.getLoanApplyId());
        if (apply == null || !Objects.equals(apply.getApplyNo(), order.getBusinessNo())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "放款失败交易与用信申请归属不一致");
        }
        if (LoanBizStatusEnum.DISBURSED.getCode().equals(apply.getBizStatus())) {
            return;
        }
        if (ProcessStatusEnum.PROCESSING.getCode().equals(apply.getProcessStatus())) {
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            loanApplyMapper.updateById(apply);
            bizStatusLogService.recordTransition("LOAN", apply.getLoanApplyId(), apply.getApplyNo(),
                ProcessStatusEnum.PROCESSING.getCode(), ProcessStatusEnum.FAIL.getCode(),
                apply.getBizStatus(), apply.getBizStatus(), "DISBURSE_CHANNEL_FAILED", "payment",
                apply.getRiskDecisionId(), order.getBusinessRequestNo());
            mallNotifyService.notifyLoanResult(apply, null, "FAILED",
                StringUtils.blankToDefault(order.getFailureMessage(), "放款渠道确定失败,可使用新请求号重试"));
        }
    }

    private void postRepayment(CreditPaymentOrder order) {
        // 待核销事实先独立提交；核销失败只回滚本地核销事务，并由原支付交易恢复，不重复扣款。
        repaymentPostingService.markDeducted(order);
        repaymentPostingService.verify(order.getRepayApplyId(), order);
    }

    private void markRepaymentFailed(CreditPaymentOrder order) {
        RepayApply apply = order.getRepayApplyId() == null ? null : repayApplyMapper.selectById(order.getRepayApplyId());
        if (apply == null || !Objects.equals(apply.getApplyNo(), order.getBusinessNo())) {
            throw new PaymentPostingException("OWNERSHIP_ANOMALY", "还款失败交易与还款申请归属不一致");
        }
        if ("VERIFIED".equals(apply.getBizStatus()) || ProcessStatusEnum.SUCCESS.getCode().equals(apply.getProcessStatus())) {
            return;
        }
        if (!ProcessStatusEnum.FAIL.getCode().equals(apply.getProcessStatus())) {
            String from = apply.getProcessStatus();
            apply.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
            repayApplyMapper.updateById(apply);
            bizStatusLogService.recordTransition("REPAY", apply.getRepayApplyId(), apply.getApplyNo(),
                from, apply.getProcessStatus(), apply.getBizStatus(), apply.getBizStatus(),
                "REPAY_CHANNEL_FAILED", "payment", null, order.getBusinessRequestNo());
        }
    }

    private CreditPaymentOrder requiredOrder(Long paymentOrderId) {
        CreditPaymentOrder order = paymentOrderId == null ? null : orderMapper.selectById(paymentOrderId);
        if (order == null) {
            throw new ServiceException("支付交易不存在");
        }
        return order;
    }

    private boolean isTerminal(String status) {
        return "SUCCESS".equals(status) || "FAILED".equals(status) || "EXPIRED".equals(status);
    }

    private java.time.Duration recoveryBackoff() {
        java.time.Duration configured = properties.getRecoveryBackoff();
        return configured == null || configured.isNegative() || configured.isZero()
            ? java.time.Duration.ofMinutes(2) : configured;
    }
}
