package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditCancelBo;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.CreditContractVo;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.notify.MallNotifyService;
import com.folypay.credit.service.IApproveLogService;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ILoanContractService;
import com.folypay.credit.service.impl.CreditApplyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 授信风险回写、双状态路由、产品约束及幂等测试。
 */
@ExtendWith(MockitoExtension.class)
class CreditApplyServiceImplTest {

    @Mock
    private CreditApplyMapper applyMapper;
    @Mock
    private CreditContractMapper contractMapper;
    @Mock
    private CreditLineMapper lineMapper;
    @Mock
    private CreditProductMapper productMapper;
    @Mock
    private IApproveLogService approveLogService;
    @Mock
    private MallNotifyService mallNotifyService;
    @Mock
    private ILoanContractService loanContractService;
    @Mock
    private CreditFlowChainExecutor flowChainExecutor;
    @Mock
    private IBizStatusLogService bizStatusLogService;
    @Mock
    private LambdaCrudChainWrapper<CreditApply, CreditApplyVo> applyQuery;
    @Mock
    private LambdaCrudChainWrapper<CreditContract, CreditContractVo> contractQuery;
    @Mock
    private LambdaCrudChainWrapper<CreditLine, CreditLineVo> lineQuery;

    private CreditApplyServiceImpl applyService;

    @BeforeEach
    void setup() {
        applyService = new CreditApplyServiceImpl(applyMapper, contractMapper, lineMapper, productMapper,
            approveLogService, new RiskSuggestionValidator(), mallNotifyService, loanContractService,
            flowChainExecutor, bizStatusLogService);
        lenient().when(applyMapper.lambda()).thenReturn(applyQuery);
        lenient().when(contractMapper.lambda()).thenReturn(contractQuery);
        lenient().when(lineMapper.lambda()).thenReturn(lineQuery);
        lenient().when(applyQuery.eq(any(), any())).thenReturn(applyQuery);
        lenient().when(contractQuery.eq(any(), any())).thenReturn(contractQuery);
        lenient().when(lineQuery.eq(any(), any())).thenReturn(lineQuery);
    }

    private CreditApply buildApply(String bizStatus) {
        CreditApply apply = new CreditApply();
        apply.setApplyId(1L);
        apply.setApplyNo("CA001");
        apply.setApplyAmount(new BigDecimal("5000"));
        apply.setApplyTerm(12);
        apply.setCurrency("MXN");
        apply.setCustomerId(11L);
        apply.setProductId(22L);
        apply.setMallOrderNo("MO001");
        apply.setBizStatus(bizStatus);
        return apply;
    }

    private CreditProduct buildProduct(boolean automatic) {
        CreditProduct product = new CreditProduct();
        product.setProductId(22L);
        product.setBizStatus("ON_SHELF");
        product.setCurrency("MXN");
        product.setMinAmount(new BigDecimal("1000"));
        product.setMaxAmount(new BigDecimal("20000"));
        product.setMinTerm(1);
        product.setMaxTerm(24);
        product.setInterestRate(new BigDecimal("0.18"));
        product.setCatRate(new BigDecimal("0.25"));
        product.setRiskAutoGrant(automatic ? "Y" : "N");
        return product;
    }

    private RiskResult riskResult(String route, boolean finalFlag) {
        RiskResult result = new RiskResult();
        result.setDecisionId(99L);
        result.setRequestId("CA001");
        result.setProcessStatus("SUCCESS");
        result.setRiskResult(route);
        result.setFinalFlag(finalFlag);
        result.setScore(new BigDecimal("680.4"));
        result.setReasons(List.of("R001"));
        result.setSuggestAmount(new BigDecimal("5000"));
        result.setRate(new BigDecimal("0.18"));
        return result;
    }

    private void storeFinalPass(CreditApply apply) {
        apply.setRiskDecisionId(99L);
        apply.setRiskProcessStatus("SUCCESS");
        apply.setRiskResult("PASS");
        apply.setRiskFinalFlag("Y");
        apply.setRiskReasonSummary("R001");
        apply.setRiskSuggestAmount(new BigDecimal("5000"));
        apply.setRiskSuggestRate(new BigDecimal("0.18"));
        apply.setRiskSuggestTerm(12);
    }

    private RemoteCreditCancelBo cancelRequest(String requestId, String reason) {
        RemoteCreditCancelBo request = new RemoteCreditCancelBo();
        request.setMallOrderNo("MO001");
        request.setRequestId(requestId);
        request.setReason(reason);
        return request;
    }

    private CreditContract effectiveContract() {
        CreditContract contract = new CreditContract();
        contract.setContractId(33L);
        contract.setContractNo("CC001");
        contract.setApplyId(1L);
        contract.setBizStatus("EFFECTIVE");
        return contract;
    }

    private CreditLine unusedLine() {
        CreditLine line = new CreditLine();
        line.setLineId(44L);
        line.setCreditContractId(33L);
        line.setUsedAmount(BigDecimal.ZERO);
        line.setAvailableAmount(new BigDecimal("5000"));
        line.setBizStatus("NORMAL");
        return line;
    }

    private void stubApplyByMallOrder(CreditApply apply) {
        when(applyQuery.one()).thenReturn(apply);
    }

    @Test
    void testApprove_GenerateContractAndLine() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        storeFinalPass(apply);
        when(applyMapper.selectById(1L)).thenReturn(apply);
        when(productMapper.selectById(22L)).thenReturn(buildProduct(false));
        CreditApplyBo bo = new CreditApplyBo();
        bo.setApplyId(1L);
        bo.setApprover("admin");

        applyService.approve(bo);

        assertEquals(GrantBizStatusEnum.EFFECTIVE.getCode(), apply.getBizStatus());
        assertEquals(ProcessStatusEnum.SUCCESS.getCode(), apply.getProcessStatus());
        verify(contractMapper).insert(any(CreditContract.class));
        verify(lineMapper).insert(any(CreditLine.class));
    }

    @Test
    void testApprove_WhenNotApplying() {
        CreditApply apply = buildApply(GrantBizStatusEnum.REJECTED.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CreditApplyBo bo = new CreditApplyBo();
        bo.setApplyId(1L);
        assertThrows(ServiceException.class, () -> applyService.approve(bo));
    }

    @Test
    void testReject() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        CreditApplyBo bo = new CreditApplyBo();
        bo.setApplyId(1L);
        applyService.reject(bo);
        assertEquals(GrantBizStatusEnum.REJECTED.getCode(), apply.getBizStatus());
        assertEquals(ProcessStatusEnum.SUCCESS.getCode(), apply.getProcessStatus());
    }

    @ParameterizedTest
    @ValueSource(strings = {"MANUAL", "SUPPLEMENT"})
    void testIntermediateRiskResultsHaveNoCreditSideEffects(String route) {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);

        applyService.applyRiskResult(1L, riskResult(route, false));

        assertEquals(ProcessStatusEnum.PROCESSING.getCode(), apply.getProcessStatus());
        assertEquals(GrantBizStatusEnum.APPLYING.getCode(), apply.getBizStatus());
        verify(contractMapper, never()).insert(any(CreditContract.class));
        verify(lineMapper, never()).insert(any(CreditLine.class));
    }

    @Test
    void testFinalRejectHasNoCreditSideEffects() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);

        applyService.applyRiskResult(1L, riskResult("REJECT", true));

        assertEquals(ProcessStatusEnum.SUCCESS.getCode(), apply.getProcessStatus());
        assertEquals(GrantBizStatusEnum.REJECTED.getCode(), apply.getBizStatus());
        verify(contractMapper, never()).insert(any(CreditContract.class));
        verify(lineMapper, never()).insert(any(CreditLine.class));
    }

    @Test
    void testDuplicateFinalPassDoesNotRepeatContractLineOrApprovalLog() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        when(productMapper.selectById(22L)).thenReturn(buildProduct(true));
        RiskResult pass = riskResult("PASS", true);

        applyService.applyRiskResult(1L, pass);
        applyService.applyRiskResult(1L, pass);

        assertEquals(GrantBizStatusEnum.EFFECTIVE.getCode(), apply.getBizStatus());
        verify(contractMapper, times(1)).insert(any(CreditContract.class));
        verify(lineMapper, times(1)).insert(any(CreditLine.class));
        verify(applyMapper, times(1)).updateById(apply);
        verify(approveLogService, times(1)).recordRisk(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void testOutOfRangeSuggestionIsAuditedWithoutCreditSideEffects() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        when(productMapper.selectById(22L)).thenReturn(buildProduct(true));
        RiskResult pass = riskResult("PASS", true);
        pass.setSuggestAmount(new BigDecimal("30000"));

        applyService.applyRiskResult(1L, pass);

        assertEquals(ProcessStatusEnum.FAIL.getCode(), apply.getProcessStatus());
        assertEquals(GrantBizStatusEnum.APPLYING.getCode(), apply.getBizStatus());
        verify(contractMapper, never()).insert(any(CreditContract.class));
        verify(lineMapper, never()).insert(any(CreditLine.class));
        verify(approveLogService).recordRisk(eq("CREDIT"), eq(1L), eq("CA001"), eq("PRODUCT_CONSTRAINT"),
            any(), eq("CONSTRAINT_REJECT"), contains("上限"), eq(99L));
    }

    @Test
    void testManualAdjustmentRetainsSuggestedAndApprovedValuesInLog() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        storeFinalPass(apply);
        when(applyMapper.selectById(1L)).thenReturn(apply);
        when(productMapper.selectById(22L)).thenReturn(buildProduct(false));
        CreditApplyBo bo = new CreditApplyBo();
        bo.setApplyId(1L);
        bo.setApprover("admin");
        bo.setApproveAmount(new BigDecimal("6000"));
        bo.setAdjustReason("授权范围内人工调整");
        bo.setApproveOpinion("同意");
        ArgumentCaptor<String> opinion = ArgumentCaptor.forClass(String.class);

        applyService.approve(bo);

        assertEquals(new BigDecimal("6000"), apply.getApproveAmount());
        assertEquals(new BigDecimal("5000"), apply.getRiskSuggestAmount());
        verify(approveLogService).recordRisk(eq("CREDIT"), eq(1L), eq("CA001"), eq("MANUAL_GRANT"),
            eq("admin"), eq("APPROVE"), opinion.capture(), eq(99L));
        assertTrue(opinion.getValue().contains("建议额度=5000"));
        assertTrue(opinion.getValue().contains("批准额度=6000"));
        assertTrue(opinion.getValue().contains("授权范围内人工调整"));
    }

    @Test
    void testTechnicalFailureIsRetryableAndDuplicateCallbackHasNoEffect() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        when(applyMapper.selectById(1L)).thenReturn(apply);
        RiskResult failure = RiskResult.technicalFailure("CA001", "timeout");

        applyService.applyRiskResult(1L, failure);
        applyService.applyRiskResult(1L, failure);

        assertEquals(ProcessStatusEnum.FAIL.getCode(), apply.getProcessStatus());
        assertEquals(GrantBizStatusEnum.APPLYING.getCode(), apply.getBizStatus());
        verify(applyMapper, times(1)).updateById(apply);
        verify(contractMapper, never()).insert(any(CreditContract.class));
        verify(lineMapper, never()).insert(any(CreditLine.class));
    }

    @Test
    void testCancelApplyingInvalidatesApplyAndRecordsAudit() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        stubApplyByMallOrder(apply);

        RemoteCreditActionVo result = applyService.cancelInstallmentCredit(cancelRequest("CR001", "客户取消"));

        assertEquals("SUCCESS", result.getStatus());
        assertEquals("CR001", result.getActionRequestId());
        assertEquals("CANCEL_INSTALLMENT_CREDIT", result.getActionType());
        assertEquals("客户取消", result.getReason());
        assertEquals(ProcessStatusEnum.CANCELED.getCode(), apply.getProcessStatus());
        assertEquals(GrantBizStatusEnum.INVALID.getCode(), apply.getBizStatus());
        assertEquals("CR001", apply.getCancelRequestId());
        assertEquals("客户取消", apply.getCancelReason());
        assertNotNull(apply.getCancelTime());
        assertEquals(apply.getCancelTime(), result.getFinishedTime());
        verify(applyMapper).updateById(apply);
        verify(contractMapper, never()).updateById(any(CreditContract.class));
        verify(lineMapper, never()).updateById(any(CreditLine.class));
        verify(approveLogService).recordRisk(eq("CREDIT"), eq(1L), eq("CA001"), eq("CREDIT_CANCEL"),
            eq("system"), eq("CANCEL"), contains("CR001"), isNull());
    }

    @Test
    void testCancelEffectiveTerminatesContractAndClosesUnusedLine() {
        CreditApply apply = buildApply(GrantBizStatusEnum.EFFECTIVE.getCode());
        CreditContract contract = effectiveContract();
        CreditLine line = unusedLine();
        stubApplyByMallOrder(apply);
        when(contractQuery.one()).thenReturn(contract);
        when(lineQuery.one()).thenReturn(line);
        when(loanContractService.selectByCreditContractId(33L)).thenReturn(List.of());

        RemoteCreditActionVo result = applyService.cancelInstallmentCredit(cancelRequest("CR001", "未交付取消"));

        assertEquals("SUCCESS", result.getStatus());
        assertEquals(GrantBizStatusEnum.INVALID.getCode(), apply.getBizStatus());
        assertEquals(ProcessStatusEnum.CANCELED.getCode(), apply.getProcessStatus());
        assertEquals("TERMINATED", contract.getBizStatus());
        assertEquals("CLOSED", line.getBizStatus());
        verify(applyMapper).updateById(apply);
        verify(contractMapper).updateById(contract);
        verify(lineMapper).updateById(line);
        verify(approveLogService).recordRisk(eq("CREDIT"), eq(1L), eq("CA001"), eq("CREDIT_CANCEL"),
            eq("system"), eq("CANCEL"), contains("未交付取消"), isNull());
    }

    @Test
    void testDuplicateCancelRequestReturnsFirstFactWithoutRepeatedSideEffects() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        stubApplyByMallOrder(apply);

        RemoteCreditActionVo first = applyService.cancelInstallmentCredit(cancelRequest("CR001", "首次原因"));
        RemoteCreditActionVo duplicate = applyService.cancelInstallmentCredit(cancelRequest("CR001", "重复请求的新原因"));

        assertEquals(first.getActionRequestId(), duplicate.getActionRequestId());
        assertEquals(first.getFinishedTime(), duplicate.getFinishedTime());
        assertEquals("首次原因", duplicate.getReason());
        assertEquals("首次原因", apply.getCancelReason());
        verify(applyMapper, times(1)).updateById(apply);
        verify(contractMapper, never()).updateById(any(CreditContract.class));
        verify(lineMapper, never()).updateById(any(CreditLine.class));
        verify(approveLogService, times(1)).recordRisk(any(), any(), any(), eq("CREDIT_CANCEL"),
            any(), eq("CANCEL"), any(), any());
    }

    @Test
    void testCancelWithDifferentRequestIdIsRejected() {
        CreditApply apply = buildApply(GrantBizStatusEnum.INVALID.getCode());
        apply.setProcessStatus(ProcessStatusEnum.CANCELED.getCode());
        apply.setCancelRequestId("CR001");
        apply.setCancelTime(java.time.LocalDateTime.now());
        apply.setCancelReason("首次原因");
        stubApplyByMallOrder(apply);

        ServiceException error = assertThrows(ServiceException.class,
            () -> applyService.cancelInstallmentCredit(cancelRequest("CR002", "冲突请求")));

        assertTrue(error.getMessage().contains("请求号不一致"));
        verify(applyMapper, never()).updateById(any(CreditApply.class));
        verify(contractMapper, never()).updateById(any(CreditContract.class));
        verify(lineMapper, never()).updateById(any(CreditLine.class));
        verify(approveLogService, never()).recordRisk(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void testCancelWithUsedAmountIsRejectedWithoutStateChanges() {
        CreditApply apply = buildApply(GrantBizStatusEnum.EFFECTIVE.getCode());
        CreditContract contract = effectiveContract();
        CreditLine line = unusedLine();
        line.setUsedAmount(BigDecimal.ONE);
        stubApplyByMallOrder(apply);
        when(contractQuery.one()).thenReturn(contract);
        when(lineQuery.one()).thenReturn(line);

        ServiceException error = assertThrows(ServiceException.class,
            () -> applyService.cancelInstallmentCredit(cancelRequest("CR001", "取消")));

        assertTrue(error.getMessage().contains("额度已占用"));
        assertEquals(GrantBizStatusEnum.EFFECTIVE.getCode(), apply.getBizStatus());
        assertEquals("EFFECTIVE", contract.getBizStatus());
        assertEquals("NORMAL", line.getBizStatus());
        verify(applyMapper, never()).updateById(any(CreditApply.class));
        verify(contractMapper, never()).updateById(any(CreditContract.class));
        verify(lineMapper, never()).updateById(any(CreditLine.class));
        verify(approveLogService, never()).recordRisk(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void testCancelWithExistingLoanIsRejectedEvenWhenUsedAmountIsZero() {
        CreditApply apply = buildApply(GrantBizStatusEnum.EFFECTIVE.getCode());
        CreditContract contract = effectiveContract();
        CreditLine line = unusedLine();
        stubApplyByMallOrder(apply);
        when(contractQuery.one()).thenReturn(contract);
        when(lineQuery.one()).thenReturn(line);
        when(loanContractService.selectByCreditContractId(33L)).thenReturn(List.of(new LoanContractVo()));

        ServiceException error = assertThrows(ServiceException.class,
            () -> applyService.cancelInstallmentCredit(cancelRequest("CR001", "取消")));

        assertTrue(error.getMessage().contains("借据"));
        verify(applyMapper, never()).updateById(any(CreditApply.class));
        verify(contractMapper, never()).updateById(any(CreditContract.class));
        verify(lineMapper, never()).updateById(any(CreditLine.class));
        verify(approveLogService, never()).recordRisk(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void testLateFinalPassAfterCancelDoesNotCreateContractOrLine() {
        CreditApply apply = buildApply(GrantBizStatusEnum.APPLYING.getCode());
        stubApplyByMallOrder(apply);
        when(applyMapper.selectById(1L)).thenReturn(apply);
        applyService.cancelInstallmentCredit(cancelRequest("CR001", "客户取消"));

        applyService.applyRiskResult(1L, riskResult("PASS", true));

        assertEquals(ProcessStatusEnum.CANCELED.getCode(), apply.getProcessStatus());
        assertEquals(GrantBizStatusEnum.INVALID.getCode(), apply.getBizStatus());
        assertEquals("CR001", apply.getCancelRequestId());
        verify(applyMapper, times(1)).updateById(apply);
        verify(contractMapper, never()).insert(any(CreditContract.class));
        verify(contractMapper, never()).updateById(any(CreditContract.class));
        verify(lineMapper, never()).insert(any(CreditLine.class));
        verify(lineMapper, never()).updateById(any(CreditLine.class));
        verify(productMapper, never()).selectById(any());
        verify(approveLogService, times(1)).recordRisk(any(), any(), any(), eq("CREDIT_CANCEL"),
            any(), eq("CANCEL"), any(), any());
    }

    @Test
    void testCancelMissingApplyReturnsSuccessWithoutSideEffects() {
        stubApplyByMallOrder(null);

        RemoteCreditActionVo result = applyService.cancelInstallmentCredit(cancelRequest("CR001", "客户取消"));

        assertEquals("SUCCESS", result.getStatus());
        assertEquals("CR001", result.getActionRequestId());
        assertTrue(result.getReason().contains("不存在"));
        verify(applyMapper, never()).updateById(any(CreditApply.class));
        verify(contractMapper, never()).updateById(any(CreditContract.class));
        verify(lineMapper, never()).updateById(any(CreditLine.class));
        verify(approveLogService, never()).recordRisk(any(), any(), any(), any(), any(), any(), any(), any());
    }
}
