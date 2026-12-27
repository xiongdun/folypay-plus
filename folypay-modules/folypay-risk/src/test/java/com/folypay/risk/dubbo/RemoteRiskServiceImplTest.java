package com.folypay.risk.dubbo;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import com.folypay.risk.api.domain.RemoteRiskSupplementResultVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementSubmitBo;
import com.folypay.risk.event.RiskEventApplicationService;
import com.folypay.risk.service.DecisionApplicationService;
import com.folypay.risk.service.RiskSupplementCommandService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Dubbo Provider 仅委托应用服务的远程契约测试。
 */
@DisplayName("RemoteRiskService Provider 委托契约")
class RemoteRiskServiceImplTest {

    private final DecisionApplicationService decisionApplication = mock(DecisionApplicationService.class);
    private final RiskEventApplicationService eventApplication = mock(RiskEventApplicationService.class);
    private final RiskSupplementCommandService supplementApplication = mock(RiskSupplementCommandService.class);
    private final RemoteRiskServiceImpl provider = new RemoteRiskServiceImpl(decisionApplication, eventApplication,
        supplementApplication);

    @Test
    @DisplayName("决策异步受理与结果查询原样委托应用服务")
    void shouldDelegateDecisionMethods() {
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        RemoteRiskDecisionVo expected = new RemoteRiskDecisionVo();
        when(decisionApplication.accept(request)).thenReturn(expected);
        when(decisionApplication.getDecision("CREDIT", "REQ-1")).thenReturn(expected);

        assertSame(expected, provider.evaluate(request));
        assertSame(expected, provider.getDecision("CREDIT", "REQ-1"));
        verify(decisionApplication).accept(request);
        verify(decisionApplication).getDecision("CREDIT", "REQ-1");
        verifyNoInteractions(eventApplication);
    }

    @Test
    @DisplayName("结果查询暴露既有补件期限但不发起新决策")
    void shouldExposeReadOnlySupplementFacts() {
        RemoteRiskDecisionVo expected = new RemoteRiskDecisionVo();
        expected.setDecisionId(100L);
        expected.setRiskResult("SUPPLEMENT");
        expected.setSupplementItems(List.of("INCOME", "IDENTITY"));
        expected.setSupplementDeadline(LocalDateTime.of(2026, 12, 20, 11, 59));
        expected.setDueTime(LocalDateTime.of(2026, 12, 20, 12, 0));
        expected.setReviewStatus("WAITING_SUPPLEMENT");
        when(decisionApplication.getDecision("CREDIT", "CA100")).thenReturn(expected);

        RemoteRiskDecisionVo actual = provider.getDecision("CREDIT", "CA100");

        assertSame(expected, actual);
        assertEquals(List.of("INCOME", "IDENTITY"), actual.getSupplementItems());
        assertEquals("WAITING_SUPPLEMENT", actual.getReviewStatus());
        verify(decisionApplication).getDecision("CREDIT", "CA100");
        verify(decisionApplication, org.mockito.Mockito.never()).evaluate(org.mockito.ArgumentMatchers.any());
        verifyNoInteractions(eventApplication);
    }

    @Test
    @DisplayName("补件提交和查单仅委托独立补件应用服务")
    void shouldDelegateSupplementCommands() {
        RemoteRiskSupplementSubmitBo request = new RemoteRiskSupplementSubmitBo();
        RemoteRiskSupplementResultVo expected = new RemoteRiskSupplementResultVo();
        when(supplementApplication.submitAsync(request)).thenReturn(expected);
        when(supplementApplication.get("CREDIT", 100L, 7L, "REQ-S1")).thenReturn(expected);

        assertSame(expected, provider.submitSupplement(request));
        assertSame(expected, provider.getSupplement("CREDIT", 100L, 7L, "REQ-S1"));
        verify(supplementApplication).submitAsync(request);
        verify(supplementApplication).get("CREDIT", 100L, 7L, "REQ-S1");
        verifyNoInteractions(decisionApplication);
        verifyNoInteractions(eventApplication);
    }

    @Test
    @DisplayName("批量事件仅委托事件应用服务")
    void shouldDelegateEventBatch() {
        List<RemoteRiskEventBo> events = List.of(new RemoteRiskEventBo());
        List<RemoteRiskEventReceipt> expected = List.of(new RemoteRiskEventReceipt());
        when(eventApplication.ingestBatch(events)).thenReturn(expected);

        assertSame(expected, provider.ingestEventBatch(events));
        verify(eventApplication).ingestBatch(events);
        verifyNoInteractions(decisionApplication);
    }

    @Test
    @DisplayName("超时异常不被 Provider 转换为默认通过或其他业务结论")
    void shouldPropagateTimeoutWithoutMockPass() {
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        RuntimeException timeout = new RuntimeException("Dubbo invocation timeout");
        when(decisionApplication.accept(request)).thenThrow(timeout);

        RuntimeException actual = assertThrows(RuntimeException.class, () -> provider.evaluate(request));
        assertSame(timeout, actual);
        verify(decisionApplication).accept(request);
        verifyNoInteractions(eventApplication);
    }
}
