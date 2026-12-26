package com.folypay.credit.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** 风险加验尝试、时间窗、冷却与边界复核配置，按验证类型可覆盖全局默认值。 */
@Data
@Component
@ConfigurationProperties(prefix = "credit.risk-step-up")
public class CreditRiskStepUpProperties {

    private int defaultAttemptLimit = 3;
    private int maxAttemptsPerWindow = 5;
    private Duration attemptWindow = Duration.ofHours(24);
    private Duration cooldown = Duration.ofSeconds(60);
    /** 超限后的处理：MANUAL_REVIEW转人工，ALERT标记风险预警。 */
    private String overLimitAction = "MANUAL_REVIEW";
    private int repeatedBoundaryThreshold = 2;
    private Map<String, TypePolicy> typePolicies = new LinkedHashMap<>();

    /** 查询指定验证类型的生效策略。 */
    public TypePolicy policyFor(String verificationType) {
        TypePolicy policy = new TypePolicy();
        policy.setAttemptLimit(defaultAttemptLimit);
        policy.setMaxAttemptsPerWindow(maxAttemptsPerWindow);
        policy.setAttemptWindow(attemptWindow);
        policy.setCooldown(cooldown);
        TypePolicy override = verificationType == null ? null : typePolicies.get(verificationType.toUpperCase());
        if (override != null) {
            if (override.getAttemptLimit() != null) {
                policy.setAttemptLimit(override.getAttemptLimit());
            }
            if (override.getMaxAttemptsPerWindow() != null) {
                policy.setMaxAttemptsPerWindow(override.getMaxAttemptsPerWindow());
            }
            if (override.getAttemptWindow() != null) {
                policy.setAttemptWindow(override.getAttemptWindow());
            }
            if (override.getCooldown() != null) {
                policy.setCooldown(override.getCooldown());
            }
        }
        return policy;
    }

    @Data
    public static class TypePolicy {
        private Integer attemptLimit;
        private Integer maxAttemptsPerWindow;
        private Duration attemptWindow;
        private Duration cooldown;
    }
}
