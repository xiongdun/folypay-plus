package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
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
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.service.impl.InstallmentPaymentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 版本化订单首付/还款支付归属与借据校验。 */
@ExtendWith(MockitoExtension.class)
class InstallmentPaymentServiceImplTest {

    @Mock private IPaymentApplicationService paymentApplicationService;
    @Mock private CreditApplyMapper creditApplyMapper;
    @Mock private CreditContractMapper creditContractMapper;
    @Mock private LoanContractMapper loanContractMapper;
    @Mock private LoanApplyMapper loanApplyMapper;
    @Mock private RepayApplyMapper repayApplyMapper;
    @Mock private RepayScheduleMapper scheduleMapper;
    @Mock private CreditPaymentOrderMapper orderMapper;
    @Mock private IBizStatusLogService bizStatusLogService;

    private InstallmentPaymentServiceImpl service;

    @BeforeEach
    void setUp() {
        initTable(CreditApply.class);
        initTable(CreditContract.class);
        initTable(LoanApply.class);
        initTable(LoanContract.class);
        initTable(RepaySchedule.class);
        service = new InstallmentPaymentServiceImpl(paymentApplicationService, creditApplyMapper,
            creditContractMapper, loanContractMapper, loanApplyMapper, repayApplyMapper, scheduleMapper,
            orderMapper, bizStatusLogService);
    }

    private static void initTable(Class<?> type) {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""), type);
    }

    @Test
    void versionedRepaymentResolvesCreditCustomerAndCreatesRepayApply() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        when(loanContractMapper.selectOne(any())).thenReturn(loanContract());
        when(loanContractMapper.selectById(21L)).thenReturn(loanContract());
        when(loanApplyMapper.selectById(11L)).thenReturn(loanApply());
        when(scheduleMapper.selectList(any())).thenReturn(List.of(schedule()));
        when(repayApplyMapper.insert(any(RepayApply.class))).thenReturn(1);
        when(paymentApplicationService.create(any(PaymentCreateBo.class))).thenReturn(paymentOrder("REPAYMENT"));

        RemoteInstallmentPaymentVo result = service.start(repaymentRequest("REPAY-1", 7L));

        assertEquals("REPAYMENT", result.getPaymentType());
        ArgumentCaptor<RepayApply> repayCaptor = ArgumentCaptor.forClass(RepayApply.class);
        verify(repayApplyMapper).insert(repayCaptor.capture());
        assertEquals(100L, repayCaptor.getValue().getCustomerId());
        assertEquals("MO1", repayCaptor.getValue().getPartnerReqNo());
        ArgumentCaptor<PaymentCreateBo> paymentCaptor = ArgumentCaptor.forClass(PaymentCreateBo.class);
        verify(paymentApplicationService).create(paymentCaptor.capture());
        assertEquals(100L, paymentCaptor.getValue().getCustomerId());
        assertEquals("REPAYMENT", paymentCaptor.getValue().getPaymentType());
        assertNotNull(paymentCaptor.getValue().getRepayApplyId());
        verify(creditApplyMapper).resolveCustomerIdByMallOrder("MO1", 7L);
    }

    @Test
    void otherCustomerRepaymentIsRejectedWithoutPaymentCreate() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 8L)).thenReturn(8L);
        when(loanContractMapper.selectOne(any())).thenReturn(null);

        ServiceException error = assertThrows(ServiceException.class,
            () -> service.start(repaymentRequest("REPAY-2", 8L)));

        assertTrue(error.getMessage().contains("借据不存在或归属不匹配"));
        verify(paymentApplicationService, never()).create(any());
        verify(repayApplyMapper, never()).insert(any(RepayApply.class));
    }

    @Test
    void repaymentAmountAboveSelectedPeriodRemainIsRejectedBeforePaymentCreate() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        when(loanContractMapper.selectOne(any())).thenReturn(loanContract());
        when(loanApplyMapper.selectById(11L)).thenReturn(loanApply());
        when(scheduleMapper.selectList(any())).thenReturn(List.of(schedule()));
        RemoteInstallmentPaymentBo request = repaymentRequest("REPAY-3", 7L);
        request.setAmount(new BigDecimal("150.00"));

        ServiceException error = assertThrows(ServiceException.class, () -> service.start(request));

        assertTrue(error.getMessage().contains("超过指定期次剩余应还"));
        verify(paymentApplicationService, never()).create(any());
        verify(repayApplyMapper, never()).insert(any(RepayApply.class));
    }

    @Test
    void earlySettlementCreatesAuthoritativeFullPayoffApplication() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        when(loanContractMapper.selectOne(any())).thenReturn(loanContract());
        when(loanContractMapper.selectById(21L)).thenReturn(loanContract());
        when(loanApplyMapper.selectById(11L)).thenReturn(loanApply());
        when(scheduleMapper.selectList(any())).thenReturn(List.of(schedule(1, "100.00"), schedule(2, "50.00")));
        when(repayApplyMapper.insert(any(RepayApply.class))).thenReturn(1);
        when(paymentApplicationService.create(any(PaymentCreateBo.class))).thenReturn(paymentOrder("REPAYMENT"));

        RemoteInstallmentPaymentBo request = repaymentRequest("REPAY-E1", 7L);
        request.setPeriodNo(null);
        request.setEarlySettlement(true);
        request.setAmount(new BigDecimal("150.00"));

        RemoteInstallmentPaymentVo result = service.start(request);

        assertEquals("REPAYMENT", result.getPaymentType());
        ArgumentCaptor<RepayApply> repayCaptor = ArgumentCaptor.forClass(RepayApply.class);
        verify(repayApplyMapper).insert(repayCaptor.capture());
        assertEquals("EARLY_SETTLEMENT", repayCaptor.getValue().getRepayType());
        assertEquals(0, new BigDecimal("150.00").compareTo(repayCaptor.getValue().getRepayAmount()));
        assertNull(repayCaptor.getValue().getPeriodNo());
        ArgumentCaptor<PaymentCreateBo> paymentCaptor = ArgumentCaptor.forClass(PaymentCreateBo.class);
        verify(paymentApplicationService).create(paymentCaptor.capture());
        assertEquals(0, new BigDecimal("150.00").compareTo(paymentCaptor.getValue().getAmount()));
        assertNull(paymentCaptor.getValue().getPeriodNo());
    }

    @Test
    void earlySettlementRejectsStaleAmountBeforePaymentCreate() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        when(loanContractMapper.selectOne(any())).thenReturn(loanContract());
        when(loanApplyMapper.selectById(11L)).thenReturn(loanApply());
        when(scheduleMapper.selectList(any())).thenReturn(List.of(schedule(1, "100.00"), schedule(2, "50.00")));
        RemoteInstallmentPaymentBo request = repaymentRequest("REPAY-E2", 7L);
        request.setPeriodNo(null);
        request.setEarlySettlement(true);
        request.setAmount(new BigDecimal("100.00"));

        ServiceException error = assertThrows(ServiceException.class, () -> service.start(request));

        assertTrue(error.getMessage().contains("全部未还金额不一致"));
        verify(paymentApplicationService, never()).create(any());
        verify(repayApplyMapper, never()).insert(any(RepayApply.class));
    }

    @Test
    void earlySettlementRejectsPeriodSelectionBeforeLookup() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        RemoteInstallmentPaymentBo request = repaymentRequest("REPAY-E3", 7L);
        request.setEarlySettlement(true);

        ServiceException error = assertThrows(ServiceException.class, () -> service.start(request));

        assertTrue(error.getMessage().contains("不能指定单期"));
        verify(loanContractMapper, never()).selectOne(any());
        verify(paymentApplicationService, never()).create(any());
        verify(repayApplyMapper, never()).insert(any(RepayApply.class));
    }

    @Test
    void earlySettlementRejectsExistingRepayApply() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        RemoteInstallmentPaymentBo request = repaymentRequest("REPAY-E4", 7L);
        request.setPeriodNo(null);
        request.setEarlySettlement(true);
        request.setRepayApplyId(88L);

        ServiceException error = assertThrows(ServiceException.class, () -> service.start(request));

        assertTrue(error.getMessage().contains("不能复用既有还款申请"));
        verify(paymentApplicationService, never()).create(any());
        verify(repayApplyMapper, never()).insert(any(RepayApply.class));
    }

    @Test
    void earlySettlementRejectsWhenNoPayableSchedule() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        when(loanContractMapper.selectOne(any())).thenReturn(loanContract());
        when(loanApplyMapper.selectById(11L)).thenReturn(loanApply());
        when(scheduleMapper.selectList(any())).thenReturn(List.of());
        RemoteInstallmentPaymentBo request = repaymentRequest("REPAY-E5", 7L);
        request.setPeriodNo(null);
        request.setEarlySettlement(true);
        request.setAmount(null);

        ServiceException error = assertThrows(ServiceException.class, () -> service.start(request));

        assertTrue(error.getMessage().contains("无待还计划"));
        verify(paymentApplicationService, never()).create(any());
        verify(repayApplyMapper, never()).insert(any(RepayApply.class));
    }

    @Test
    void repaymentRetryReusesExistingPaymentApplyWithoutCreatingAnotherApplication() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        CreditPaymentOrderVo existingOrder = existingRepaymentOrder(55L, "RA55", 1, "100.00");
        when(paymentApplicationService.getByBusinessRequest("REPAYMENT", "REPAY-R1")).thenReturn(existingOrder);
        when(repayApplyMapper.selectById(55L)).thenReturn(existingRepayApply(55L, "RA55", "PARTIAL", 1, "100.00"));
        when(loanContractMapper.selectById(21L)).thenReturn(loanContract());
        when(loanApplyMapper.selectById(11L)).thenReturn(loanApply());
        when(paymentApplicationService.create(any(PaymentCreateBo.class))).thenReturn(existingOrder);

        RemoteInstallmentPaymentVo result = service.start(repaymentRequest("REPAY-R1", 7L));

        assertEquals("P-EXIST", result.getPaymentNo());
        verify(repayApplyMapper, never()).insert(any(RepayApply.class));
        verify(loanContractMapper, never()).selectOne(any());
        verify(scheduleMapper, never()).selectList(any());
        ArgumentCaptor<PaymentCreateBo> paymentCaptor = ArgumentCaptor.forClass(PaymentCreateBo.class);
        verify(paymentApplicationService).create(paymentCaptor.capture());
        assertEquals(55L, paymentCaptor.getValue().getRepayApplyId());
        assertEquals(55L, paymentCaptor.getValue().getBusinessId());
        assertEquals("RA55", paymentCaptor.getValue().getBusinessNo());
    }

    @Test
    void earlySettlementRetryReusesExistingEarlyApply() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        CreditPaymentOrderVo existingOrder = existingRepaymentOrder(56L, "RA56", null, "150.00");
        when(paymentApplicationService.getByBusinessRequest("REPAYMENT", "REPAY-ER1")).thenReturn(existingOrder);
        when(repayApplyMapper.selectById(56L)).thenReturn(
            existingRepayApply(56L, "RA56", "EARLY_SETTLEMENT", null, "150.00"));
        when(loanContractMapper.selectById(21L)).thenReturn(loanContract());
        when(loanApplyMapper.selectById(11L)).thenReturn(loanApply());
        when(paymentApplicationService.create(any(PaymentCreateBo.class))).thenReturn(existingOrder);
        RemoteInstallmentPaymentBo request = repaymentRequest("REPAY-ER1", 7L);
        request.setPeriodNo(null);
        request.setEarlySettlement(true);
        request.setAmount(new BigDecimal("150.00"));

        service.start(request);

        verify(repayApplyMapper, never()).insert(any(RepayApply.class));
        verify(loanContractMapper, never()).selectOne(any());
        ArgumentCaptor<PaymentCreateBo> paymentCaptor = ArgumentCaptor.forClass(PaymentCreateBo.class);
        verify(paymentApplicationService).create(paymentCaptor.capture());
        assertEquals(56L, paymentCaptor.getValue().getRepayApplyId());
        assertEquals(0, new BigDecimal("150.00").compareTo(paymentCaptor.getValue().getAmount()));
        assertNull(paymentCaptor.getValue().getPeriodNo());
    }

    @Test
    void repaymentRetryWithDifferentAmountIsRejectedWithoutCreatingApplication() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        CreditPaymentOrderVo existingOrder = existingRepaymentOrder(55L, "RA55", 1, "100.00");
        when(paymentApplicationService.getByBusinessRequest("REPAYMENT", "REPAY-R2")).thenReturn(existingOrder);
        when(repayApplyMapper.selectById(55L)).thenReturn(existingRepayApply(55L, "RA55", "PARTIAL", 1, "100.00"));
        RemoteInstallmentPaymentBo request = repaymentRequest("REPAY-R2", 7L);
        request.setAmount(new BigDecimal("120.00"));

        ServiceException error = assertThrows(ServiceException.class, () -> service.start(request));

        assertTrue(error.getMessage().contains("还款金额与原申请不一致"));
        verify(repayApplyMapper, never()).insert(any(RepayApply.class));
        verify(paymentApplicationService, never()).create(any());
    }

    @Test
    void repaymentRetryCannotReusePaymentRequestOwnedByAnotherOrder() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        CreditPaymentOrderVo existingOrder = existingRepaymentOrder(55L, "RA55", 1, "100.00");
        existingOrder.setMallOrderNo("MO2");
        when(paymentApplicationService.getByBusinessRequest("REPAYMENT", "REPAY-R3")).thenReturn(existingOrder);

        ServiceException error = assertThrows(ServiceException.class,
            () -> service.start(repaymentRequest("REPAY-R3", 7L)));

        assertTrue(error.getMessage().contains("支付请求号已被其他业务使用"));
        verify(repayApplyMapper, never()).selectById(anyLong());
        verify(repayApplyMapper, never()).insert(any(RepayApply.class));
        verify(paymentApplicationService, never()).create(any());
    }

    @Test
    void listPropagatesManualReviewAlongsideOriginalPostingFailure() {
        when(creditApplyMapper.resolveCustomerIdByMallOrder("MO1", 7L)).thenReturn(100L);
        CreditPaymentOrder order = new CreditPaymentOrder();
        order.setPaymentNo("PAY-MR1");
        order.setPaymentType("REPAYMENT");
        order.setStatus("SUCCESS");
        order.setFinalFlag("Y");
        order.setLocalPostingStatus("FAILED");
        order.setPostingError("POSTING_FAILED: 待核销还款计划不足");
        order.setManualReviewStatus("RESOLVED");
        order.setManualReviewReason("已核对重复支付，等待退款处置");
        when(orderMapper.selectList(any())).thenReturn(List.of(order));

        List<RemoteInstallmentPaymentVo> result = service.list("MO1", 7L, "repayment");

        assertEquals(1, result.size());
        assertEquals("FAILED", result.getFirst().getLocalPostingStatus());
        assertEquals("POSTING_FAILED: 待核销还款计划不足", result.getFirst().getPostingError());
        assertEquals("RESOLVED", result.getFirst().getManualReviewStatus());
        assertEquals("已核对重复支付，等待退款处置", result.getFirst().getManualReviewReason());
    }

    @Test
    void downPaymentStillUsesMallUserIdOwnership() {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setCustomerId(100L);
        apply.setMallUserId(7L);
        apply.setDownPayment(new BigDecimal("2000.00"));
        apply.setCurrency("MXN");
        CreditContract contract = new CreditContract();
        contract.setContractId(33L);
        contract.setApplyId(1L);
        contract.setCustomerId(100L);
        contract.setBizStatus("EFFECTIVE");
        when(creditApplyMapper.selectOne(any())).thenReturn(apply);
        when(creditContractMapper.selectOne(any())).thenReturn(contract);
        when(paymentApplicationService.create(any(PaymentCreateBo.class))).thenReturn(paymentOrder("DOWN_PAYMENT"));

        RemoteInstallmentPaymentBo request = new RemoteInstallmentPaymentBo();
        request.setPaymentType("DOWN_PAYMENT");
        request.setRequestId("DOWN-1");
        request.setCustomerId(7L);
        request.setMallOrderNo("MO1");
        request.setAmount(new BigDecimal("2000.00"));
        request.setCurrency("MXN");
        request.setChannel("SPEI");
        RemoteInstallmentPaymentVo result = service.start(request);

        assertEquals("DOWN_PAYMENT", result.getPaymentType());
        ArgumentCaptor<PaymentCreateBo> paymentCaptor = ArgumentCaptor.forClass(PaymentCreateBo.class);
        verify(paymentApplicationService).create(paymentCaptor.capture());
        assertEquals(100L, paymentCaptor.getValue().getCustomerId());
        verify(creditApplyMapper, never()).resolveCustomerIdByMallOrder(anyString(), anyLong());
    }

    private CreditPaymentOrderVo paymentOrder(String paymentType) {
        CreditPaymentOrderVo order = new CreditPaymentOrderVo();
        order.setPaymentType(paymentType);
        return order;
    }

    private CreditPaymentOrderVo existingRepaymentOrder(Long repayApplyId, String applyNo,
                                                        Integer periodNo, String amount) {
        CreditPaymentOrderVo order = paymentOrder("REPAYMENT");
        order.setPaymentNo("P-EXIST");
        order.setBusinessNo(applyNo);
        order.setBusinessId(repayApplyId);
        order.setRepayApplyId(repayApplyId);
        order.setCustomerId(100L);
        order.setLoanContractId(21L);
        order.setPeriodNo(periodNo);
        order.setMallOrderNo("MO1");
        order.setAmount(new BigDecimal(amount));
        order.setCurrency("MXN");
        order.setChannel("SPEI");
        return order;
    }

    private RepayApply existingRepayApply(Long repayApplyId, String applyNo, String repayType,
                                          Integer periodNo, String amount) {
        RepayApply apply = new RepayApply();
        apply.setRepayApplyId(repayApplyId);
        apply.setApplyNo(applyNo);
        apply.setLoanContractId(21L);
        apply.setCreditContractId(33L);
        apply.setCustomerId(100L);
        apply.setRepayType(repayType);
        apply.setRepayAmount(new BigDecimal(amount));
        apply.setCurrency("MXN");
        apply.setPayChannel("SPEI");
        apply.setPeriodNo(periodNo);
        apply.setProcessStatus("PENDING");
        apply.setBizStatus("TO_VERIFY");
        return apply;
    }

    private RemoteInstallmentPaymentBo repaymentRequest(String requestId, Long mallUserId) {
        RemoteInstallmentPaymentBo request = new RemoteInstallmentPaymentBo();
        request.setPaymentType("REPAYMENT");
        request.setRequestId(requestId);
        request.setCustomerId(mallUserId);
        request.setMallOrderNo("MO1");
        request.setBillNo("BILL-1");
        request.setAmount(new BigDecimal("100.00"));
        request.setCurrency("MXN");
        request.setChannel("SPEI");
        request.setPeriodNo(1);
        return request;
    }

    private LoanContract loanContract() {
        LoanContract contract = new LoanContract();
        contract.setLoanContractId(21L);
        contract.setLoanApplyId(11L);
        contract.setCreditContractId(33L);
        contract.setCustomerId(100L);
        contract.setBillNo("BILL-1");
        contract.setBizStatus("REPAYING");
        contract.setCurrency("MXN");
        return contract;
    }

    private LoanApply loanApply() {
        LoanApply apply = new LoanApply();
        apply.setLoanApplyId(11L);
        apply.setPartnerReqNo("MO1");
        apply.setCustomerId(100L);
        return apply;
    }

    private RepaySchedule schedule() {
        return schedule(1, "100.00");
    }

    private RepaySchedule schedule(int period, String remainAmount) {
        RepaySchedule schedule = new RepaySchedule();
        schedule.setPeriod(period);
        schedule.setRemainAmount(new BigDecimal(remainAmount));
        schedule.setBizStatus("NOT_DUE");
        return schedule;
    }
}
