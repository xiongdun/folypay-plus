package com.folypay.risk.config;

import com.folypay.risk.core.decision.DecisionChainExecutor;
import com.folypay.risk.core.decision.DecisionRequestFingerprint;
import com.folypay.risk.core.decision.DecisionRequestValidator;
import com.folypay.risk.core.decision.DecisionResponseMapper;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.job.RiskDecisionRecoveryJob;
import com.folypay.risk.core.outbox.RedisStreamRiskOutboxPublisher;
import com.folypay.risk.service.DecisionApplicationService;
import com.folypay.risk.service.IRiskDecisionService;
import org.junit.jupiter.api.Test;
import org.redisson.api.RStream;
import org.redisson.api.RedissonClient;
import org.redisson.api.stream.StreamAddArgs;
import org.redisson.api.stream.StreamMessageId;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * risk 异步决策配置绑定、缺省值与非法值验证。
 */
class RiskAsyncDecisionStreamConfigurationTest {

    @Test
    @SuppressWarnings("unchecked")
    void publisherBindsConfiguredStreamKeyAndRejectsInvalidMaxLen() {
        RedissonClient client = mock(RedissonClient.class);
        RStream<String, Object> stream = mock(RStream.class);
        org.mockito.Mockito.doReturn(stream).when(client).getStream("risk:custom:events");
        when(stream.add(any(StreamAddArgs.class))).thenReturn(new StreamMessageId(1L, 1L));
        try (AnnotationConfigApplicationContext context = context(
            Map.of("risk.event-stream.key", "risk:custom:events", "risk.event-stream.max-len", "321"))) {
            context.registerBean(RedissonClient.class, () -> client);
            context.registerBean(JsonMapper.class, () -> new JsonMapper());
            context.register(RedisStreamRiskOutboxPublisher.class);
            context.refresh();

            context.getBean(RedisStreamRiskOutboxPublisher.class).publish(event());

            verify(client).getStream("risk:custom:events");
        }

        assertThrows(Exception.class, () -> {
            try (AnnotationConfigApplicationContext context = context(Map.of("risk.event-stream.max-len", "0"))) {
                context.registerBean(RedissonClient.class, () -> client);
                context.registerBean(JsonMapper.class, () -> new JsonMapper());
                context.register(RedisStreamRiskOutboxPublisher.class);
                context.refresh();
            }
        });
    }

    @Test
    void recoveryJobRejectsInvalidBatchSize() {
        RiskDecisionRecoveryJob job = new RiskDecisionRecoveryJob(mock(DecisionApplicationService.class));
        ReflectionTestUtils.setField(job, "batchSize", 0);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
            () -> ReflectionTestUtils.invokeMethod(job, "validateBatchSize"));

        assertTrue(exception.getMessage().contains("recovery-batch-size"));
    }

    @Test
    void publisherRejectsBlankStreamKeyAndRecoveryConfigRejectsInvalidValues() {
        assertThrows(Exception.class, () -> {
            try (AnnotationConfigApplicationContext context = context(Map.of("risk.event-stream.key", " "))) {
                context.registerBean(RedissonClient.class, () -> mock(RedissonClient.class));
                context.registerBean(JsonMapper.class, () -> new JsonMapper());
                context.register(RedisStreamRiskOutboxPublisher.class);
                context.refresh();
            }
        });

        DecisionApplicationService service = new DecisionApplicationService(
            mock(IRiskDecisionService.class), mock(DecisionChainExecutor.class),
            mock(DecisionRequestValidator.class), mock(DecisionRequestFingerprint.class),
            mock(DecisionResponseMapper.class));
        ReflectionTestUtils.setField(service, "recoveryMinAgeSeconds", -1L);
        try {
            assertThrows(IllegalStateException.class, service::validateRecoveryConfig);
        } finally {
            service.shutdownAsyncExecutor();
        }
        ReflectionTestUtils.setField(service, "recoveryMinAgeSeconds", 30L);
        ReflectionTestUtils.setField(service, "recoveryMaxAttempts", 0);
        assertThrows(IllegalStateException.class, service::validateRecoveryConfig);
    }

    private AnnotationConfigApplicationContext context(Map<String, Object> properties) {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", properties));
        return context;
    }

    private RiskOutboxEvent event() {
        RiskOutboxEvent event = new RiskOutboxEvent();
        event.setEventId("DECISION_FINAL-1-1");
        event.setEventType("DECISION_FINAL");
        event.setSceneCode("CREDIT");
        event.setRequestId("REQ-1");
        event.setAggregateType("DECISION");
        event.setAggregateId("1");
        event.setPayloadData("{}");
        event.setPayloadHash("hash");
        event.setCreateTime(LocalDateTime.now());
        return event;
    }
}
