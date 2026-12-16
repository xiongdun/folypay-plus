package com.folypay.risk.dubbo;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import com.folypay.risk.event.RiskEventApplicationService;
import com.folypay.risk.service.DecisionApplicationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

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
    private final RemoteRiskServiceImpl provider = new RemoteRiskServiceImpl(decisionApplication, eventApplication);

    @Test
    @DisplayName("决策执行与结果查询原样委托应用服务")
    void shouldDelegateDecisionMethods() {
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        RemoteRiskDecisionVo expected = new RemoteRiskDecisionVo();
        when(decisionApplication.evaluate(request)).thenReturn(expected);
        when(decisionApplication.getDecision("CREDIT", "REQ-1")).thenReturn(expected);

        assertSame(expected, provider.evaluate(request));
        assertSame(expected, provider.getDecision("CREDIT", "REQ-1"));
        verify(decisionApplication).evaluate(request);
        verify(decisionApplication).getDecision("CREDIT", "REQ-1");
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
        when(decisionApplication.evaluate(request)).thenThrow(timeout);

        RuntimeException actual = assertThrows(RuntimeException.class, () -> provider.evaluate(request));
        assertSame(timeout, actual);
        verify(decisionApplication).evaluate(request);
        verifyNoInteractions(eventApplication);
    }
}
