package com.folypay.credit;

import com.folypay.credit.core.RepayPlanEngine;
import com.folypay.credit.core.WriteOffEngine;
import com.folypay.credit.domain.RepayApply;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.service.impl.RepayApplyServiceImpl;
import com.folypay.credit.service.impl.RepaymentPostingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 还款扣款统一支付交易与核销委托测试；渠道受理不得直接推进期次。 */
@ExtendWith(MockitoExtension.class)
class RepayApplyServiceImplTest {

    @Mock private RepayApplyMapper applyMapper;
    @Mock private RepayScheduleMapper scheduleMapper;
    @Mock private RepayRecordMapper recordMapper;
    @Mock private LoanContractMapper loanContractMapper;
    @Mock private ICreditLineService lineService;
    @Mock private WriteOffEngine writeOffEngine;
    @Mock private ICreditOutboxEventService outboxEventService;
    @Mock private IBizStatusLogService bizStatusLogService;
    @Mock private IPaymentApplicationService paymentApplicationService;
    @Mock private RepaymentPostingService repaymentPostingService;

    private RepayApplyServiceImpl service;

    @BeforeEach
    void setup() {
        service = new RepayApplyServiceImpl(applyMapper, bizStatusLogService,
            paymentApplicationService, repaymentPostingService);
    }

    private RepayApply apply() {
        RepayApply apply = new RepayApply();
        apply.setRepayApplyId(1L);
        apply.setApplyNo("RA001");
        apply.setLoanContractId(2L);
        apply.setCreditContractId(3L);
        apply.setCustomerId(11L);
        apply.setRepayAmount(new BigDecimal("1000"));
        apply.setCurrency("MXN");
        apply.setPayChannel("SPEI");
        apply.setProcessStatus(ProcessStatusEnum.PENDING.getCode());
        apply.setBizStatus("TO_VERIFY");
        return apply;
    }

    @Test
    void deductCreatesUnifiedPaymentAndNeverMarksVerifiedFromAcceptance() {
        RepayApply apply = apply();
        when(applyMapper.selectById(1L)).thenReturn(apply);
        when(paymentApplicationService.getByBusinessRequest("REPAYMENT", "RA001")).thenReturn(null);
        CreditPaymentOrderVo payment = new CreditPaymentOrderVo();
        payment.setPaymentOrderId(8L);
        payment.setStatus("WAIT_PAY");
        when(paymentApplicationService.create(argThat(item -> "REPAYMENT".equals(item.getPaymentType())
            && "RA001".equals(item.getBusinessNo()) && "SPEI".equals(item.getChannel())
            && new BigDecimal("1000").compareTo(item.getAmount()) == 0))).thenReturn(payment);

        service.deduct(1L);

        verify(paymentApplicationService).create(argThat(item -> "RA001".equals(item.getBusinessRequestNo())));
        verify(repaymentPostingService, never()).verify(org.mockito.ArgumentMatchers.anyLong(),
            org.mockito.ArgumentMatchers.any());
        assertEquals(ProcessStatusEnum.PROCESSING.getCode(), apply.getProcessStatus());
        assertEquals("TO_VERIFY", apply.getBizStatus());
    }

    @Test
    void existingUnknownPaymentIsRecoveredByOriginalRequestNotRecreated() {
        RepayApply apply = apply();
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CreditPaymentOrderVo existing = new CreditPaymentOrderVo();
        existing.setPaymentOrderId(8L);
        existing.setBusinessRequestNo("RA001");
        existing.setStatus("UNKNOWN");
        when(paymentApplicationService.getByBusinessRequest("REPAYMENT", "RA001")).thenReturn(existing);

        service.deduct(1L);

        verify(paymentApplicationService).recover(8L);
        verify(paymentApplicationService, never()).create(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void manualVerifyDelegatesToSingleAccountingTransaction() {
        service.verify(1L);

        verify(repaymentPostingService).verify(eq(1L), isNull());
    }

    @Test
    void cancelPendingApplyWithoutPaymentMarksCanceledAndLogsReason() {
        RepayApply apply = apply();
        when(applyMapper.selectByIdForUpdate(1L)).thenReturn(apply);
        when(paymentApplicationService.getByBusinessRequest("REPAYMENT", "RA001")).thenReturn(null);

        service.cancel(1L, "alice", "重复申请作废");

        assertEquals(ProcessStatusEnum.CANCELED.getCode(), apply.getProcessStatus());
        assertEquals(ProcessStatusEnum.CANCELED.getCode(), apply.getBizStatus());
        verify(applyMapper).updateById(apply);
        verify(bizStatusLogService).recordTransition(eq("REPAY"), eq(1L), eq("RA001"),
            eq(ProcessStatusEnum.PENDING.getCode()), eq(ProcessStatusEnum.CANCELED.getCode()),
            eq("TO_VERIFY"), eq(ProcessStatusEnum.CANCELED.getCode()), eq("REPAY_CANCEL"), eq("alice"), isNull(), isNull());
        verify(bizStatusLogService).record("REPAY", 1L, "RA001", "biz_status", "TO_VERIFY",
            ProcessStatusEnum.CANCELED.getCode(), "重复申请作废", "alice");
    }

    @Test
    void cancelRejectsApplyWithSuccessfulPayment() {
        RepayApply apply = apply();
        when(applyMapper.selectByIdForUpdate(1L)).thenReturn(apply);
        CreditPaymentOrderVo paid = new CreditPaymentOrderVo();
        paid.setStatus("SUCCESS");
        paid.setLocalPostingStatus("FAILED");
        when(paymentApplicationService.getByBusinessRequest("REPAYMENT", "RA001")).thenReturn(paid);

        assertThrows(RuntimeException.class, () -> service.cancel(1L, "alice", "不能作废"));
        verify(applyMapper, never()).updateById(apply);
    }

    @Test
    void cancelRejectsAlreadyDeductedApply() {
        RepayApply apply = apply();
        apply.setProcessStatus(ProcessStatusEnum.SUCCESS.getCode());
        when(applyMapper.selectByIdForUpdate(1L)).thenReturn(apply);

        assertThrows(RuntimeException.class, () -> service.cancel(1L, "alice", "不能作废"));
        verify(applyMapper, never()).updateById(apply);
    }

    @Test
    void deductRejectsCanceledApplyWithoutCreatingPayment() {
        RepayApply apply = apply();
        apply.setProcessStatus(ProcessStatusEnum.CANCELED.getCode());
        apply.setBizStatus(ProcessStatusEnum.CANCELED.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);

        assertThrows(RuntimeException.class, () -> service.deduct(1L));
        verify(paymentApplicationService, never()).create(org.mockito.ArgumentMatchers.any());
    }
}
