package com.folypay.credit;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskSuggestionValidator;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditProduct;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.enums.GrantBizStatusEnum;
import com.folypay.credit.enums.ProcessStatusEnum;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditProductMapper;
import com.folypay.credit.notify.MallNotifyService;
import com.folypay.credit.service.IApproveLogService;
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

    private CreditApplyServiceImpl applyService;

    @BeforeEach
    void setup() {
        applyService = new CreditApplyServiceImpl(applyMapper, contractMapper, lineMapper, productMapper,
            approveLogService, new RiskSuggestionValidator(), mallNotifyService);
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
}
