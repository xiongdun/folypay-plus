package com.folypay.credit.core.event;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** credit 风险事件流消费者健康检查，启动失败或消费线程未运行时报 DOWN。 */
@Component
@ConditionalOnProperty(prefix = "credit.risk.event-stream", name = "enabled", havingValue = "true",
    matchIfMissing = true)
public class RiskDecisionEventStreamHealthIndicator implements HealthIndicator {

    private final RiskDecisionEventStreamConsumer consumer;

    public RiskDecisionEventStreamHealthIndicator(RiskDecisionEventStreamConsumer consumer) {
        this.consumer = consumer;
    }

    @Override
    public Health health() {
        if (consumer.isHealthy()) {
            return Health.up().build();
        }
        return Health.down()
            .withDetail("startupError", consumer.getStartupError())
            .build();
    }
}
