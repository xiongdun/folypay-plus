package com.folypay.credit.core.impl;

import com.folypay.credit.core.RiskResult;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.LoanApply;
import com.folypay.risk.api.RemoteRiskService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVersion;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import org.apache.dubbo.rpc.RpcException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.eq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dubbo 风控适配器单元测试。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@ExtendWith(MockitoExtension.class)
class DubboRiskServiceImplTest {

    @Mock
    private RemoteRiskService remoteRiskService;

    @InjectMocks
    private DubboRiskServiceImpl riskService;

    @Test
    void testCreditDecisionMapsRequestAndCompleteResponse() {
        LocalDateTime occurredAt = LocalDateTime.of(2026, 12, 15, 10, 30);
        CreditApply apply = new CreditApply();
        apply.setApplyId(11L);
        apply.setApplyNo("CA11");
        apply.setCustomerId(22L);
        apply.setProductId(33L);
        apply.setApplyChannel("APP");
        apply.setPartnerReqNo("PR11");
        apply.setCreateTime(occurredAt);
        apply.setApplyAmount(new BigDecimal("12000.50"));
        apply.setCurrency("MXN");
        apply.setApplyTerm(12);
        apply.setPurpose("CONSUMPTION");
        apply.setApplyIp("127.0.0.1");
        apply.setDeviceId("DEVICE-1");
        apply.setBuroScore(650);

        RemoteRiskDecisionVersion versions = new RemoteRiskDecisionVersion();
        versions.setStrategyVersion("STRATEGY-V1");
        versions.setReleaseId(44L);
        versions.setVariableSetVersion("VARIABLE-V2");
        versions.setOfflineDataVersion("OFFLINE-V3");
        versions.setEngineVersion("ENGINE-V4");
        versions.setRuleArtifactVersion("RULE-HASH");
        versions.setModelVersions(Map.of("MODEL-A", "V5"));
        RemoteRiskDecisionVo response = new RemoteRiskDecisionVo();
        response.setDecisionId(55L);
        response.setRequestId("CA11");
        response.setProcessStatus("SUCCESS");
        response.setRiskResult("PASS");
        response.setFinalFlag(Boolean.TRUE);
        response.setRiskScore(new BigDecimal("678.25"));
        response.setFraudScore(new BigDecimal("12.75"));
        response.setRiskGrade("LOW");
        response.setSuggestAmount(new BigDecimal("10000.00"));
        response.setSuggestRate(new BigDecimal("0.18"));
        response.setReasonCodes(List.of("R001", "R002"));
        response.setVersions(versions);
        response.setDegradeCode("DEGRADE-1");
        response.setTotalCostMs(123L);
        when(remoteRiskService.evaluate(any(RemoteRiskDecisionBo.class))).thenReturn(response);

        RiskResult result = riskService.creditDecision(apply);

        ArgumentCaptor<RemoteRiskDecisionBo> captor = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(remoteRiskService).evaluate(captor.capture());
        RemoteRiskDecisionBo request = captor.getValue();
        assertEquals("CA11", request.getRequestId());
        assertEquals("CREDIT", request.getSceneCode());
        assertEquals("CREDIT", request.getBizType());
        assertEquals(11L, request.getBizId());
        assertEquals("CA11", request.getBizNo());
        assertEquals("APP", request.getChannelCode());
        assertEquals(22L, request.getCustomerId());
        assertEquals(33L, request.getProductId());
        assertEquals(occurredAt, request.getOccurredAt());
        assertEquals("PR11", request.getExtensions().get("partnerReqNo"));
        assertEquals(new BigDecimal("12000.50"), request.getContextSnapshot().get("applyAmount"));
        assertEquals("MXN", request.getContextSnapshot().get("currency"));
        assertEquals(12, request.getContextSnapshot().get("applyTerm"));
        assertEquals("CONSUMPTION", request.getContextSnapshot().get("purpose"));
        assertEquals("127.0.0.1", request.getContextSnapshot().get("applyIp"));
        assertEquals("DEVICE-1", request.getContextSnapshot().get("deviceId"));
        assertEquals(650, request.getContextSnapshot().get("buroScore"));

        assertEquals(55L, result.getDecisionId());
        assertEquals("CA11", result.getRequestId());
        assertEquals("SUCCESS", result.getProcessStatus());
        assertEquals("PASS", result.getRiskResult());
        assertEquals("PASS", result.getResult());
        assertTrue(result.getFinalFlag());
        assertEquals(new BigDecimal("678.25"), result.getScore());
        assertEquals(new BigDecimal("12.75"), result.getFraudScore());
        assertEquals("LOW", result.getGrade());
        assertEquals(List.of("R001", "R002"), result.getReasons());
        assertEquals(new BigDecimal("10000.00"), result.getSuggestAmount());
        assertEquals(new BigDecimal("0.18"), result.getRate());
        assertSame(versions, result.getVersions());
        assertEquals("DEGRADE-1", result.getDegrade());
        assertEquals(123L, result.getCost());
    }

    @Test
    void testLoanDecisionBuildsLoanSceneAndSnapshot() {
        LocalDateTime occurredAt = LocalDateTime.of(2026, 12, 15, 11, 0);
        LoanApply apply = new LoanApply();
        apply.setLoanApplyId(101L);
        apply.setApplyNo("LA101");
        apply.setCreditContractId(102L);
        apply.setLineId(103L);
        apply.setCustomerId(104L);
        apply.setProductId(105L);
        apply.setApplyChannel("PARTNER");
        apply.setPartnerReqNo("PR101");
        apply.setCreateTime(occurredAt);
        apply.setLoanAmount(new BigDecimal("5000"));
        apply.setCurrency("MXN");
        apply.setLoanTerm(6);
        apply.setRepayMethod("EQUAL_INSTALLMENT");
        apply.setInterestRate(new BigDecimal("0.16"));
        apply.setPurpose("CONSUMPTION");
        apply.setDeviceId("DEVICE-2");
        RemoteRiskDecisionVo response = new RemoteRiskDecisionVo();
        response.setProcessStatus("WAITING");
        response.setRiskResult("MANUAL");
        response.setFinalFlag(Boolean.FALSE);
        when(remoteRiskService.evaluate(any(RemoteRiskDecisionBo.class))).thenReturn(response);

        RiskResult result = riskService.loanDecision(apply);

        ArgumentCaptor<RemoteRiskDecisionBo> captor = ArgumentCaptor.forClass(RemoteRiskDecisionBo.class);
        verify(remoteRiskService).evaluate(captor.capture());
        RemoteRiskDecisionBo request = captor.getValue();
        assertEquals("LOAN", request.getSceneCode());
        assertEquals("LOAN", request.getBizType());
        assertEquals("LA101", request.getRequestId());
        assertEquals(101L, request.getBizId());
        assertEquals(104L, request.getCustomerId());
        assertEquals(105L, request.getProductId());
        assertEquals(occurredAt, request.getOccurredAt());
        assertEquals(102L, request.getContextSnapshot().get("creditContractId"));
        assertEquals(103L, request.getContextSnapshot().get("lineId"));
        assertEquals(new BigDecimal("5000"), request.getContextSnapshot().get("loanAmount"));
        assertEquals(6, request.getContextSnapshot().get("loanTerm"));
        assertEquals("EQUAL_INSTALLMENT", request.getContextSnapshot().get("repayMethod"));
        assertEquals(new BigDecimal("0.16"), request.getContextSnapshot().get("interestRate"));
        assertEquals("DEVICE-2", request.getContextSnapshot().get("deviceId"));
        assertEquals("MANUAL", result.getRiskResult());
        assertFalse(result.getFinalFlag());
    }

    @Test
    void testGetDecisionUsesOriginalSceneAndRequestId() {
        RemoteRiskDecisionVo response = new RemoteRiskDecisionVo();
        response.setDecisionId(77L);
        response.setRequestId("CA11");
        response.setProcessStatus("SUCCESS");
        response.setRiskResult("REJECT");
        response.setFinalFlag(true);
        response.setSupplementItems(List.of("INCOME", "IDENTITY"));
        response.setSupplementDeadline(LocalDateTime.of(2026, 12, 20, 12, 0));
        response.setDueTime(LocalDateTime.of(2026, 12, 20, 10, 0));
        response.setReviewStatus("WAITING_SUPPLEMENT");
        when(remoteRiskService.getDecision("CREDIT", "CA11")).thenReturn(response);

        RiskResult result = riskService.getDecision("CREDIT", "CA11");

        verify(remoteRiskService).getDecision("CREDIT", "CA11");
        assertEquals(77L, result.getDecisionId());
        assertEquals("REJECT", result.getRiskResult());
        assertTrue(result.getFinalFlag());
        assertEquals(List.of("INCOME", "IDENTITY"), result.getSupplementItems());
        assertEquals(LocalDateTime.of(2026, 12, 20, 12, 0), result.getSupplementDeadline());
        assertEquals(LocalDateTime.of(2026, 12, 20, 10, 0), result.getDueTime());
        assertEquals("WAITING_SUPPLEMENT", result.getReviewStatus());
    }

    @Test
    void testRemoteExceptionPropagatesWithoutPassFallback() {
        CreditApply apply = new CreditApply();
        apply.setApplyNo("CA-FAIL");
        RpcException failure = new RpcException("remote timeout");
        when(remoteRiskService.evaluate(any(RemoteRiskDecisionBo.class))).thenThrow(failure);

        RpcException actual = assertThrows(RpcException.class, () -> riskService.creditDecision(apply));

        assertSame(failure, actual);
        verify(remoteRiskService).evaluate(any(RemoteRiskDecisionBo.class));
    }

}
