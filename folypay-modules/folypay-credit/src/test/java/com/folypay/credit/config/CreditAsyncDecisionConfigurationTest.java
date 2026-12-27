package com.folypay.credit.config;

import com.folypay.credit.admin.service.CreditRemoteSummaryService;
import com.folypay.credit.core.event.CreditRiskEventService;
import com.folypay.credit.core.event.RiskDecisionEventStreamConsumer;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.credit.service.CreditLimitAdjustService;
import com.folypay.credit.service.impl.CreditRiskDecisionService;
import com.folypay.credit.service.impl.InstallmentJourneyServiceImpl;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.mall.api.RemoteMallService;
import com.folypay.risk.api.RemoteRiskService;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import org.apache.dubbo.common.constants.CommonConstants;
import org.apache.dubbo.rpc.RpcContext;
import org.junit.jupiter.api.Test;
import org.redisson.api.RStream;
import org.redisson.api.RedissonClient;
import org.redisson.api.stream.AutoClaimResult;
import org.redisson.api.stream.StreamReadGroupArgs;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * credit 异步决策配置绑定、缺省值与非法值验证。
 */
class CreditAsyncDecisionConfigurationTest {

    @Test
    @SuppressWarnings("unchecked")
    void consumerBindsDefaultsAndRejectsInvalidReadCount() {
        RedissonClient client = mock(RedissonClient.class);
        RStream<String, Object> stream = mock(RStream.class);
        RStream<String, Object> dlq = mock(RStream.class);
        doReturn(stream).when(client).getStream("risk:decision:events");
        doReturn(dlq).when(client).getStream("risk:decision:events:dlq");
        AutoClaimResult<String, Object> claimed = mock(AutoClaimResult.class);
        when(claimed.getMessages()).thenReturn(Map.of());
        when(stream.autoClaim(anyString(), anyString(), anyLong(), any(), any(), anyInt())).thenReturn(claimed);
        when(stream.readGroup(anyString(), anyString(), any(StreamReadGroupArgs.class))).thenAnswer(invocation -> {
            Thread.sleep(50L);
            return Map.of();
        });
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of()));
            context.getBeanFactory().setConversionService(new ApplicationConversionService());
            context.registerBean(RedissonClient.class, () -> client);
            context.registerBean(JsonMapper.class, () -> new JsonMapper());
            context.registerBean(CreditRiskEventService.class, () -> mock(CreditRiskEventService.class));
            context.register(RiskDecisionEventStreamConsumer.class);
            context.refresh();

            verify(client).getStream("risk:decision:events");
            verify(client).getStream("risk:decision:events:dlq");
        }

        assertThrows(Exception.class, () -> {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
                context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                    Map.of("credit.risk.event-stream.read-count", "0")));
                context.getBeanFactory().setConversionService(new ApplicationConversionService());
                context.registerBean(RedissonClient.class, () -> client);
                context.registerBean(JsonMapper.class, () -> new JsonMapper());
                context.registerBean(CreditRiskEventService.class, () -> mock(CreditRiskEventService.class));
                context.register(RiskDecisionEventStreamConsumer.class);
                context.refresh();
            }
        });
    }

    @Test
    void reconcileMinAgeRejectsNegativeValue() {
        CreditRiskDecisionService service = new CreditRiskDecisionService(
            mock(ICreditOutboxEventService.class), mock(com.folypay.credit.core.RiskService.class),
            mock(ICreditApplyService.class), mock(ILoanApplyService.class),
            mock(CreditApplyMapper.class), mock(LoanApplyMapper.class), new JsonMapper());
        ReflectionTestUtils.setField(service, "reconcileMinAgeSeconds", -1L);
        try {
            assertThrows(IllegalStateException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "validateReconcileConfig"));
        } finally {
            service.shutdown();
        }
    }

    @Test
    void remoteSummaryAppliesConfiguredTimeoutAndRejectsInvalidValue() {
        CreditRemoteSummaryService service = new CreditRemoteSummaryService();
        RemoteRiskService risk = mock(RemoteRiskService.class);
        ReflectionTestUtils.setField(service, "remoteRiskService", risk);
        ReflectionTestUtils.setField(service, "timeoutMs", 777L);
        AtomicReference<String> observedTimeout = new AtomicReference<>();
        RemoteRiskDecisionVo decision = new RemoteRiskDecisionVo();
        decision.setDecisionId(1L);
        when(risk.getDecision("CREDIT", "CA-1")).thenAnswer(invocation -> {
            observedTimeout.set((String) RpcContext.getClientAttachment()
                .getAttachment(CommonConstants.TIMEOUT_KEY));
            return decision;
        });

        assertEquals("AVAILABLE", service.riskSummary("CREDIT", "CA-1").getStatus());
        assertEquals("777", observedTimeout.get());
        assertNull(RpcContext.getClientAttachment().getAttachment(CommonConstants.TIMEOUT_KEY));

        ReflectionTestUtils.setField(service, "timeoutMs", 0L);
        assertThrows(IllegalStateException.class,
            () -> ReflectionTestUtils.invokeMethod(service, "validateTimeoutConfig"));
    }
}
