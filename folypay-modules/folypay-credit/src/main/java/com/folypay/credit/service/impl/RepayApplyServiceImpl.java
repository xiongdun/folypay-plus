package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.credit.core.payment.PaymentPrivacy;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.bo.PaymentCreateBo;
import com.folypay.credit.domain.bo.RepayApplyBo;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.domain.vo.RepayApplyVo;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.service.IRepayApplyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 还款申请 服务层实现：扣款走统一支付交易，渠道成功由核销服务独立推进。
 */
@RequiredArgsConstructor
@Service
public class RepayApplyServiceImpl extends ServiceImpl<RepayApplyMapper, RepayApply> implements IRepayApplyService {

    private final RepayApplyMapper applyMapper;
    private final IBizStatusLogService bizStatusLogService;
    private final IPaymentApplicationService paymentApplicationService;
    private final RepaymentPostingService repaymentPostingService;

    @Override
    public PageResult<RepayApplyVo> selectPageApplyList(RepayApplyBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<RepayApply> lqw = buildQueryWrapper(bo);
        Page<RepayApplyVo> page = applyMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public RepayApplyVo selectApplyById(Long repayApplyId) {
        return applyMapper.selectVoById(repayApplyId);
    }

    private LambdaQueryWrapper<RepayApply> buildQueryWrapper(RepayApplyBo bo) {
        Map<String, Object> params = bo.getParams();
        return QueryBuilder.lambda(RepayApply.class)
            .eqIfText(RepayApply::getApplyNo, bo.getApplyNo())
            .eqIfPresent(RepayApply::getLoanContractId, bo.getLoanContractId())
            .eqIfPresent(RepayApply::getCustomerId, bo.getCustomerId())
            .eqIfText(RepayApply::getProcessStatus, bo.getProcessStatus())
            .eqIfText(RepayApply::getBizStatus, bo.getBizStatus())
            .betweenParams(RepayApply::getCreateTime, params, "beginTime", "endTime")
            .orderByAsc(RepayApply::getRepayApplyId)
            .build();
    }

    @Override
    public void insertApply(RepayApplyBo bo) {
        RepayApply apply = MapstructUtils.convert(bo, RepayApply.class);
        apply.setApplyNo("RA" + IdWorker.getId());
        apply.setRepayTime(LocalDateTime.now());
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus("TO_VERIFY");
        applyMapper.insert(apply);
        bizStatusLogService.recordTransition("REPAY", apply.getRepayApplyId(), apply.getApplyNo(),
            null, apply.getProcessStatus(), null, apply.getBizStatus(),
            "REPAY_INTAKE", "system", null, apply.getPartnerReqNo());
    }

    /**
     * 申请扣款只创建/恢复统一支付交易。等待、未知、失败或过期都不直接核销期次。
     */
    @Override
    public void deduct(Long repayApplyId) {
        RepayApply apply = requiredApply(repayApplyId);
        if ("VERIFIED".equals(apply.getBizStatus())) {
            return;
        }
        if (ProcessStatusEnum.CANCELED.getCode().equals(apply.getProcessStatus())
            || ProcessStatusEnum.CANCELED.getCode().equals(apply.getBizStatus())) {
            throw new ServiceException("还款申请已作废,不能继续扣款");
        }
        if (ProcessStatusEnum.SUCCESS.getCode().equals(apply.getProcessStatus())
            && "TO_VERIFY".equals(apply.getBizStatus())) {
            repaymentPostingService.verify(repayApplyId, null);
            return;
        }
        String baseRequestNo = apply.getApplyNo();
        String requestNo = baseRequestNo;
        Long retryOf = null;
        CreditPaymentOrderVo existing = null;
        for (int attempt = 1; attempt <= 100; attempt++) {
            requestNo = attempt == 1 ? baseRequestNo : baseRequestNo + ":R" + attempt;
            existing = paymentApplicationService.getByBusinessRequest("REPAYMENT", requestNo);
            if (existing == null) {
                break;
            }
            CreditPaymentOrderVo current = existing;
            if (List.of("FAILED", "EXPIRED").contains(existing.getStatus())) {
                if (!"POSTED".equals(existing.getLocalPostingStatus())) {
                    current = paymentApplicationService.recover(existing.getPaymentOrderId());
                }
                if (!"POSTED".equals(current.getLocalPostingStatus())
                    || !List.of("FAILED", "EXPIRED").contains(current.getStatus())) {
                    syncReference(repayApplyId);
                    return;
                }
                retryOf = existing.getPaymentOrderId();
                existing = null;
                continue;
            }
            paymentApplicationService.recover(existing.getPaymentOrderId());
            syncReference(repayApplyId);
            return;
        }
        if (existing != null) {
            throw new ServiceException("还款支付重试请求号已耗尽,需人工核对");
        }
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setProcessStatus(ProcessStatusEnum.PROCESSING.getCode());
        apply.setBizStatus("TO_VERIFY");
        applyMapper.updateById(apply);
        bizStatusLogService.recordTransition("REPAY", apply.getRepayApplyId(), apply.getApplyNo(),
            fromProcess, apply.getProcessStatus(), fromBiz, apply.getBizStatus(),
            "REPAY_PAYMENT_CREATE", "system", null, requestNo);

        PaymentCreateBo payment = new PaymentCreateBo();
        payment.setPaymentType("REPAYMENT");
        payment.setBusinessRequestNo(requestNo);
        payment.setBusinessNo(apply.getApplyNo());
        payment.setBusinessId(apply.getRepayApplyId());
        payment.setCustomerId(apply.getCustomerId());
        payment.setCreditContractId(apply.getCreditContractId());
        payment.setLoanContractId(apply.getLoanContractId());
        payment.setRepayApplyId(apply.getRepayApplyId());
        payment.setPeriodNo(apply.getPeriodNo());
        payment.setAmount(apply.getRepayAmount());
        payment.setCurrency(apply.getCurrency());
        payment.setChannel(StringUtils.isBlank(apply.getPayChannel()) ? null : apply.getPayChannel());
        payment.setRetryOfOrderId(retryOf);
        try {
            paymentApplicationService.create(payment);
            syncReference(repayApplyId);
        } catch (RuntimeException exception) {
            CreditPaymentOrderVo persisted = paymentApplicationService.getByBusinessRequest("REPAYMENT", requestNo);
            if (persisted != null) {
                syncReference(repayApplyId);
                return;
            }
            RepayApply current = requiredApply(repayApplyId);
            if (ProcessStatusEnum.PROCESSING.getCode().equals(current.getProcessStatus())) {
                current.setProcessStatus(ProcessStatusEnum.FAIL.getCode());
                applyMapper.updateById(current);
                bizStatusLogService.recordTransition("REPAY", current.getRepayApplyId(), current.getApplyNo(),
                    ProcessStatusEnum.PROCESSING.getCode(), ProcessStatusEnum.FAIL.getCode(),
                    current.getBizStatus(), current.getBizStatus(), "REPAY_PAYMENT_CONFIG_FAILED",
                    "system", null, requestNo);
            }
            String safe = PaymentPrivacy.errorMessage(exception);
            throw new ServiceException("还款支付交易创建失败:" + safe);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void verify(Long repayApplyId) {
        repaymentPostingService.verify(repayApplyId, null);
    }

    /**
     * 仅作废未成功扣款且不存在有效支付交易的申请；已有成功或处理中交易的申请只能走原交易恢复/核销。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long repayApplyId, String operator, String reason) {
        RepayApply apply = applyMapper.selectByIdForUpdate(repayApplyId);
        if (apply == null) {
            throw new ServiceException("还款申请不存在");
        }
        if (ProcessStatusEnum.CANCELED.getCode().equals(apply.getProcessStatus())
            || ProcessStatusEnum.CANCELED.getCode().equals(apply.getBizStatus())) {
            return;
        }
        if ("VERIFIED".equals(apply.getBizStatus())
            || ProcessStatusEnum.SUCCESS.getCode().equals(apply.getProcessStatus())) {
            throw new ServiceException("扣款/核销已成功或已进入核销的申请不能作废");
        }
        if (!List.of(ProcessStatusEnum.PENDING.getCode(), ProcessStatusEnum.FAIL.getCode())
            .contains(apply.getProcessStatus())) {
            throw new ServiceException("当前扣款流程状态不允许作废");
        }
        requireNoSuccessfulOrActivePayment(apply);
        String fromProcess = apply.getProcessStatus();
        String fromBiz = apply.getBizStatus();
        apply.setProcessStatus(ProcessStatusEnum.CANCELED.getCode());
        apply.setBizStatus(ProcessStatusEnum.CANCELED.getCode());
        applyMapper.updateById(apply);
        bizStatusLogService.recordTransition("REPAY", apply.getRepayApplyId(), apply.getApplyNo(),
            fromProcess, apply.getProcessStatus(), fromBiz, apply.getBizStatus(),
            "REPAY_CANCEL", operator, null, null);
        if (StringUtils.isNotBlank(reason)) {
            bizStatusLogService.record("REPAY", apply.getRepayApplyId(), apply.getApplyNo(), "biz_status",
                fromBiz, apply.getBizStatus(), reason, operator);
        }
    }

    private void requireNoSuccessfulOrActivePayment(RepayApply apply) {
        for (int attempt = 1; attempt <= 100; attempt++) {
            String requestNo = attempt == 1 ? apply.getApplyNo() : apply.getApplyNo() + ":R" + attempt;
            CreditPaymentOrderVo payment = paymentApplicationService.getByBusinessRequest("REPAYMENT", requestNo);
            if (payment == null) {
                return;
            }
            if (!List.of("FAILED", "EXPIRED").contains(payment.getStatus())) {
                throw new ServiceException("申请存在处理中或已成功支付交易,不能作废;请按原支付交易恢复或核销");
            }
        }
        throw new ServiceException("还款支付重试记录过多,需人工核对后处理");
    }

    private void syncReference(Long repayApplyId) {
        RepayApply current = requiredApply(repayApplyId);
        CreditPaymentOrderVo latest = latestForApply(current);
        if (latest != null) {
            boolean changed = false;
            if (StringUtils.isNotBlank(latest.getReferenceNo())
                && !latest.getReferenceNo().equals(current.getOxxoReference())) {
                current.setOxxoReference(latest.getReferenceNo());
                changed = true;
            }
            if ("SUCCESS".equals(latest.getStatus()) && StringUtils.isNotBlank(latest.getChannelTradeNo())
                && StringUtils.isBlank(current.getPaymentTransNo())) {
                current.setPaymentTransNo(latest.getChannelTradeNo());
                changed = true;
            }
            if (changed) {
                applyMapper.updateById(current);
            }
        }
    }

    private CreditPaymentOrderVo latestForApply(RepayApply apply) {
        CreditPaymentOrderVo latest = null;
        for (int attempt = 1; attempt <= 100; attempt++) {
            String requestNo = attempt == 1 ? apply.getApplyNo() : apply.getApplyNo() + ":R" + attempt;
            CreditPaymentOrderVo current = paymentApplicationService.getByBusinessRequest("REPAYMENT", requestNo);
            if (current == null) {
                break;
            }
            latest = current;
        }
        return latest;
    }

    private RepayApply requiredApply(Long repayApplyId) {
        RepayApply apply = repayApplyId == null ? null : applyMapper.selectById(repayApplyId);
        if (apply == null) {
            throw new ServiceException("还款申请不存在");
        }
        return apply;
    }
}
