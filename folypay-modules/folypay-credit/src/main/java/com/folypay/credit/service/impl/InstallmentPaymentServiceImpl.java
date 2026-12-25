package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentBo;
import com.folypay.credit.api.domain.RemoteInstallmentPaymentVo;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.RepaySchedule;
import com.folypay.credit.domain.bo.PaymentCreateBo;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.enums.LoanContractStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.IVersionedCreditGrantService;
import com.folypay.credit.service.IInstallmentPaymentService;
import com.folypay.credit.service.IPaymentApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** 首付/还款业务上下文与统一支付交易之间的薄编排，不直接产生账务副作用。 */
@Service
@RequiredArgsConstructor
public class InstallmentPaymentServiceImpl implements IInstallmentPaymentService {

    private final IPaymentApplicationService paymentApplicationService;
    private final CreditApplyMapper creditApplyMapper;
    private final CreditContractMapper creditContractMapper;
    private final LoanContractMapper loanContractMapper;
    private final LoanApplyMapper loanApplyMapper;
    private final RepayApplyMapper repayApplyMapper;
    private final RepayScheduleMapper scheduleMapper;
    private final CreditPaymentOrderMapper orderMapper;
    private final IBizStatusLogService bizStatusLogService;

    @Autowired(required = false)
    private IVersionedCreditGrantService versionedCreditGrantService;

    @Override
    public RemoteInstallmentPaymentVo start(RemoteInstallmentPaymentBo request) {
        if (request == null || StringUtils.isBlank(request.getPaymentType())
            || StringUtils.isBlank(request.getRequestId()) || request.getCustomerId() == null
            || StringUtils.isBlank(request.getMallOrderNo())) {
            throw new ServiceException("首付/还款支付请求要素不完整");
        }
        String type = request.getPaymentType().trim().toUpperCase(java.util.Locale.ROOT);
        if (!Set.of("DOWN_PAYMENT", "REPAYMENT").contains(type)) {
            throw new ServiceException("客户支付仅支持首付或还款");
        }
        PaymentCreateBo payment = "DOWN_PAYMENT".equals(type)
            ? downPayment(request)
            : repayment(request, creditApplyMapper.resolveCustomerIdByMallOrder(request.getMallOrderNo(),
                request.getCustomerId()));
        return toRemote(paymentApplicationService.create(payment));
    }

    @Override
    public RemoteInstallmentPaymentVo get(String mallOrderNo, Long customerId, String paymentNo) {
        CreditPaymentOrderVo order = owned(mallOrderNo,
            creditApplyMapper.resolveCustomerIdByMallOrder(mallOrderNo, customerId), paymentNo);
        return toRemote(order);
    }

    @Override
    public RemoteInstallmentPaymentVo recover(String mallOrderNo, Long customerId, String paymentNo) {
        CreditPaymentOrderVo order = owned(mallOrderNo,
            creditApplyMapper.resolveCustomerIdByMallOrder(mallOrderNo, customerId), paymentNo);
        return toRemote(paymentApplicationService.recover(order.getPaymentOrderId()));
    }

    @Override
    public List<RemoteInstallmentPaymentVo> list(String mallOrderNo, Long customerId, String paymentType) {
        if (StringUtils.isBlank(mallOrderNo) || customerId == null) {
            throw new ServiceException("支付查询归属不完整");
        }
        String type = StringUtils.isBlank(paymentType) ? null
            : paymentType.trim().toUpperCase(java.util.Locale.ROOT);
        Long paymentCustomerId = creditApplyMapper.resolveCustomerIdByMallOrder(mallOrderNo, customerId);
        return orderMapper.selectList(Wrappers.<CreditPaymentOrder>lambdaQuery()
                .eq(CreditPaymentOrder::getMallOrderNo, mallOrderNo)
                .eq(CreditPaymentOrder::getCustomerId, paymentCustomerId)
                .eq(type != null, CreditPaymentOrder::getPaymentType, type)
                .orderByDesc(CreditPaymentOrder::getPaymentOrderId))
            .stream().map(this::toRemoteEntity).toList();
    }

    private PaymentCreateBo downPayment(RemoteInstallmentPaymentBo request) {
        CreditApply apply = creditApplyMapper.selectOne(Wrappers.<CreditApply>lambdaQuery()
            .eq(CreditApply::getMallOrderNo, request.getMallOrderNo())
            .eq(CreditApply::getMallUserId, request.getCustomerId()));
        if (apply == null) {
            apply = creditApplyMapper.selectOne(Wrappers.<CreditApply>lambdaQuery()
                .eq(CreditApply::getMallOrderNo, request.getMallOrderNo())
                .eq(CreditApply::getCustomerId, request.getCustomerId()));
        }
        if (apply == null) {
            throw new ServiceException("首付订单归属不匹配或授信进件不存在");
        }
        Long creditCustomerId = apply.getCustomerId();
        CreditContract contract = creditContractMapper.selectOne(Wrappers.<CreditContract>lambdaQuery()
            .eq(CreditContract::getApplyId, apply.getApplyId()));
        if (contract == null || !"EFFECTIVE".equals(contract.getBizStatus())
            || !Objects.equals(contract.getCustomerId(), creditCustomerId)) {
            throw new ServiceException("授信合同尚未生效,不能发起首付");
        }
        if (versionedCreditGrantService != null) {
            versionedCreditGrantService.assertDownPaymentAllowed(apply, contract, request);
        }
        BigDecimal expected = apply.getDownPayment();
        String currency = StringUtils.blankToDefault(apply.getCurrency(), "MXN");
        if (expected == null || expected.signum() <= 0 || request.getAmount() == null
            || request.getAmount().compareTo(expected) != 0
            || !currency.equals(request.getCurrency())) {
            throw new ServiceException("首付金额、币种与授信申请不一致");
        }
        PaymentCreateBo payment = new PaymentCreateBo();
        payment.setPaymentType("DOWN_PAYMENT");
        payment.setBusinessRequestNo(request.getRequestId());
        payment.setBusinessNo(request.getMallOrderNo());
        payment.setBusinessId(apply.getApplyId());
        payment.setCustomerId(creditCustomerId);
        payment.setCreditContractId(contract.getContractId());
        payment.setMallOrderNo(request.getMallOrderNo());
        payment.setAmount(request.getAmount().setScale(2, RoundingMode.UNNECESSARY));
        payment.setCurrency(currency);
        payment.setChannel(request.getChannel());
        return payment;
    }

    private PaymentCreateBo repayment(RemoteInstallmentPaymentBo request, Long creditCustomerId) {
        boolean earlySettlement = Boolean.TRUE.equals(request.getEarlySettlement());
        if (earlySettlement && request.getRepayApplyId() != null) {
            throw new ServiceException("提前结清不能复用既有还款申请");
        }
        if (earlySettlement && request.getPeriodNo() != null) {
            throw new ServiceException("提前结清不能指定单期");
        }
        RepayApply apply = existingPaymentRepayApply(request, creditCustomerId);
        if (apply == null) {
            if (request.getRepayApplyId() != null) {
                apply = repayApplyMapper.selectById(request.getRepayApplyId());
                if (apply == null || !Objects.equals(apply.getCustomerId(), creditCustomerId)) {
                    throw new ServiceException("还款申请归属不匹配");
                }
                if (request.getAmount() != null && apply.getRepayAmount() != null
                    && request.getAmount().compareTo(apply.getRepayAmount()) != 0) {
                    throw new ServiceException("还款金额与原申请不一致");
                }
            } else {
                apply = createRepaymentApply(request, creditCustomerId);
            }
        }
        LoanContract contract = loanContractMapper.selectById(apply.getLoanContractId());
        if (contract == null || !Objects.equals(contract.getCustomerId(), creditCustomerId)) {
            throw new ServiceException("还款借据归属不匹配");
        }
        LoanApply loanApply = loanApplyMapper.selectById(contract.getLoanApplyId());
        if (loanApply == null || !Objects.equals(loanApply.getPartnerReqNo(), request.getMallOrderNo())) {
            throw new ServiceException("还款借据与商城订单归属不匹配");
        }
        PaymentCreateBo payment = new PaymentCreateBo();
        payment.setPaymentType("REPAYMENT");
        payment.setBusinessRequestNo(request.getRequestId());
        payment.setBusinessNo(apply.getApplyNo());
        payment.setBusinessId(apply.getRepayApplyId());
        payment.setCustomerId(apply.getCustomerId());
        payment.setCreditContractId(apply.getCreditContractId());
        payment.setLoanContractId(apply.getLoanContractId());
        payment.setRepayApplyId(apply.getRepayApplyId());
        payment.setPeriodNo(apply.getPeriodNo());
        payment.setMallOrderNo(request.getMallOrderNo());
        payment.setAmount(apply.getRepayAmount().setScale(2, RoundingMode.UNNECESSARY));
        payment.setCurrency(StringUtils.blankToDefault(apply.getCurrency(), "MXN"));
        payment.setChannel(StringUtils.isBlank(request.getChannel()) ? apply.getPayChannel() : request.getChannel());
        return payment;
    }

    private RepayApply existingPaymentRepayApply(RemoteInstallmentPaymentBo request, Long creditCustomerId) {
        CreditPaymentOrderVo existing = paymentApplicationService.getByBusinessRequest("REPAYMENT", request.getRequestId());
        if (existing == null) {
            return null;
        }
        if (!Objects.equals(existing.getCustomerId(), creditCustomerId)
            || !Objects.equals(existing.getMallOrderNo(), request.getMallOrderNo())) {
            throw new ServiceException("支付请求号已被其他业务使用");
        }
        Long repayApplyId = existing.getRepayApplyId() != null ? existing.getRepayApplyId() : existing.getBusinessId();
        RepayApply apply = repayApplyId == null ? null : repayApplyMapper.selectById(repayApplyId);
        if (apply == null || !Objects.equals(apply.getCustomerId(), creditCustomerId)) {
            throw new ServiceException("原还款申请不存在或归属不匹配");
        }
        if (request.getRepayApplyId() != null && !Objects.equals(request.getRepayApplyId(), apply.getRepayApplyId())) {
            throw new ServiceException("还款申请与原申请不一致");
        }
        if (request.getAmount() != null && apply.getRepayAmount() != null
            && request.getAmount().compareTo(apply.getRepayAmount()) != 0) {
            throw new ServiceException("还款金额与原申请不一致");
        }
        if (request.getPeriodNo() != null && !Objects.equals(request.getPeriodNo(), apply.getPeriodNo())) {
            throw new ServiceException("还款期次与原申请不一致");
        }
        if (Boolean.TRUE.equals(request.getEarlySettlement()) && !"EARLY_SETTLEMENT".equals(apply.getRepayType())) {
            throw new ServiceException("提前结清与原还款申请不一致");
        }
        return apply;
    }

    private RepayApply createRepaymentApply(RemoteInstallmentPaymentBo request, Long creditCustomerId) {
        boolean earlySettlement = Boolean.TRUE.equals(request.getEarlySettlement());
        if (StringUtils.isBlank(request.getBillNo())
            || (!earlySettlement && (request.getAmount() == null || request.getAmount().signum() <= 0))) {
            throw new ServiceException("还款需提供借据号与大于零的金额");
        }
        LoanContract contract = loanContractMapper.selectOne(Wrappers.<LoanContract>lambdaQuery()
            .eq(LoanContract::getBillNo, request.getBillNo())
            .eq(LoanContract::getCustomerId, creditCustomerId));
        if (contract == null) {
            throw new ServiceException("借据不存在或归属不匹配");
        }
        if (LoanContractStatusEnum.SETTLED.getCode().equals(contract.getBizStatus())) {
            throw new ServiceException("借据已结清,不能发起还款");
        }
        LoanApply loanApply = loanApplyMapper.selectById(contract.getLoanApplyId());
        if (loanApply == null || !Objects.equals(loanApply.getPartnerReqNo(), request.getMallOrderNo())) {
            throw new ServiceException("借据与商城订单归属不匹配");
        }
        List<RepaySchedule> unpaid = scheduleMapper.selectList(Wrappers.<RepaySchedule>lambdaQuery()
            .eq(RepaySchedule::getLoanContractId, contract.getLoanContractId())
            .in(RepaySchedule::getBizStatus, List.of("NOT_DUE", "DUE", "PARTIAL", "OVERDUE"))
            .orderByAsc(RepaySchedule::getPeriod));
        BigDecimal outstanding = unpaid.stream().map(item -> item.getRemainAmount() == null
                ? BigDecimal.ZERO : item.getRemainAmount()).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal repayAmount;
        if (earlySettlement) {
            if (outstanding.signum() <= 0) {
                throw new ServiceException("借据无待还计划,不能提前结清");
            }
            if (request.getAmount() != null && request.getAmount().compareTo(outstanding) != 0) {
                throw new ServiceException("还款金额与当前全部未还金额不一致,请刷新后重试");
            }
            repayAmount = outstanding;
        } else {
            RepaySchedule selectedPeriod = request.getPeriodNo() == null ? null
                : unpaid.stream().filter(item -> Objects.equals(item.getPeriod(), request.getPeriodNo()))
                    .findFirst().orElse(null);
            if (request.getPeriodNo() != null && selectedPeriod == null) {
                throw new ServiceException("指定期次不存在或已还清");
            }
            if (selectedPeriod != null && (selectedPeriod.getRemainAmount() == null
                || request.getAmount().compareTo(selectedPeriod.getRemainAmount()) > 0)) {
                throw new ServiceException("还款金额超过指定期次剩余应还");
            }
            if (request.getAmount().compareTo(outstanding) > 0) {
                throw new ServiceException("还款金额超过当前未还总额");
            }
            repayAmount = request.getAmount();
        }
        LocalDateTime now = LocalDateTime.now();
        RepayApply apply = new RepayApply();
        apply.setRepayApplyId(IdWorker.getId());
        apply.setApplyNo("RA" + IdWorker.getId());
        apply.setLoanContractId(contract.getLoanContractId());
        apply.setCreditContractId(contract.getCreditContractId());
        apply.setCustomerId(creditCustomerId);
        apply.setRepayType(earlySettlement || repayAmount.compareTo(outstanding) >= 0 ? "EARLY_SETTLEMENT" : "PARTIAL");
        apply.setRepayAmount(repayAmount.setScale(2, RoundingMode.UNNECESSARY));
        apply.setCurrency(StringUtils.blankToDefault(contract.getCurrency(), "MXN"));
        apply.setPayChannel(request.getChannel());
        apply.setPeriodNo(earlySettlement ? null : request.getPeriodNo());
        apply.setRepayTime(now);
        apply.setPartnerReqNo(request.getMallOrderNo());
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus("TO_VERIFY");
        apply.setCreateTime(now);
        apply.setUpdateTime(now);
        repayApplyMapper.insert(apply);
        bizStatusLogService.recordTransition("REPAY", apply.getRepayApplyId(), apply.getApplyNo(),
            null, apply.getProcessStatus(), null, apply.getBizStatus(), "REPAY_INTAKE", "customer",
            null, request.getRequestId());
        return apply;
    }

    private CreditPaymentOrderVo owned(String mallOrderNo, Long customerId, String paymentNo) {
        if (StringUtils.isBlank(mallOrderNo) || customerId == null || StringUtils.isBlank(paymentNo)) {
            throw new ServiceException("支付查询归属不完整");
        }
        CreditPaymentOrderVo order = paymentApplicationService.getByPaymentNo(paymentNo);
        if (!Objects.equals(order.getCustomerId(), customerId)
            || !Objects.equals(order.getMallOrderNo(), mallOrderNo)) {
            throw new ServiceException("支付交易不存在或归属不匹配");
        }
        return order;
    }

    private RemoteInstallmentPaymentVo toRemote(CreditPaymentOrderVo source) {
        RemoteInstallmentPaymentVo target = new RemoteInstallmentPaymentVo();
        BeanUtils.copyProperties(source, target);
        target.setQueriedAt(LocalDateTime.now());
        return target;
    }

    private RemoteInstallmentPaymentVo toRemoteEntity(CreditPaymentOrder source) {
        RemoteInstallmentPaymentVo target = new RemoteInstallmentPaymentVo();
        BeanUtils.copyProperties(source, target);
        target.setQueriedAt(LocalDateTime.now());
        return target;
    }
}
