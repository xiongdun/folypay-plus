package com.folypay.credit.liteflow.credit;

import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.risk.api.domain.RemoteRiskDecisionVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 风控 LiteFlow 节点路由及上下文映射测试。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@ExtendWith(MockitoExtension.class)
class RiskComponentTest {

    @Mock
    private RiskService riskService;

    @Test
    void testCreditRouteMapsCompleteResult() {
        CreditApply apply = new CreditApply();
        apply.setApplyNo("CA1");
        CreditFlowContext context = new CreditFlowContext();
        context.setBizType("CREDIT");
        context.setCreditApply(apply);
        RemoteRiskDecisionVersion versions = new RemoteRiskDecisionVersion();
        versions.setStrategyVersion("V1");
        RiskResult result = new RiskResult();
        result.setDecisionId(1L);
        result.setRequestId("CA1");
        result.setProcessStatus("SUCCESS");
        result.setRiskResult("PASS");
        result.setFinalFlag(Boolean.TRUE);
        result.setScore(new BigDecimal("680.5"));
        result.setFraudScore(new BigDecimal("9.5"));
        result.setGrade("LOW");
        result.setReasons(List.of("R001"));
        result.setSuggestAmount(new BigDecimal("8000"));
        result.setRate(new BigDecimal("0.15"));
        result.setVersions(versions);
        result.setDegrade("NONE");
        result.setCost(88L);
        when(riskService.creditDecision(apply)).thenReturn(result);

        process(context);

        verify(riskService).creditDecision(apply);
        verify(riskService, never()).loanDecision(any(LoanApply.class));
        assertSame(result, context.getResult());
        assertEquals(1L, context.getVariables().get("decisionId"));
        assertEquals("CA1", context.getVariables().get("requestId"));
        assertEquals("SUCCESS", context.getVariables().get("processStatus"));
        assertEquals("PASS", context.getVariables().get("riskResult"));
        assertEquals(Boolean.TRUE, context.getVariables().get("finalFlag"));
        assertEquals(new BigDecimal("680.5"), context.getVariables().get("riskScore"));
        assertEquals(new BigDecimal("9.5"), context.getVariables().get("fraudScore"));
        assertEquals("LOW", context.getVariables().get("grade"));
        assertEquals(List.of("R001"), context.getVariables().get("reasons"));
        assertEquals(new BigDecimal("8000"), context.getVariables().get("suggestAmount"));
        assertEquals(new BigDecimal("0.15"), context.getVariables().get("rate"));
        assertSame(versions, context.getVariables().get("versions"));
        assertEquals("NONE", context.getVariables().get("degrade"));
        assertEquals(88L, context.getVariables().get("cost"));
    }

    @Test
    void testLoanRouteUsesLoanDecision() {
        LoanApply apply = new LoanApply();
        apply.setApplyNo("LA1");
        CreditFlowContext context = new CreditFlowContext();
        context.setBizType("LOAN");
        context.setLoanApply(apply);
        RiskResult result = RiskResult.pass(660);
        result.setDecisionId(2L);
        result.setRequestId("LA1");
        when(riskService.loanDecision(apply)).thenReturn(result);

        process(context);

        verify(riskService).loanDecision(apply);
        verify(riskService, never()).creditDecision(any(CreditApply.class));
        assertSame(result, context.getResult());
        assertEquals("PASS", context.getVariables().get("riskResult"));
        assertEquals(new BigDecimal("660"), context.getVariables().get("riskScore"));
        assertEquals(2L, context.getVariables().get("decisionId"));
        assertTrue((Boolean) context.getVariables().get("finalFlag"));
    }

    private void process(CreditFlowContext context) {
        RiskComponent component = spy(new RiskComponent(riskService));
        doReturn(context).when(component).getContextBean(CreditFlowContext.class);
        component.process();
    }

}
