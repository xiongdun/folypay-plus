package com.folypay.risk.core.strategy;

import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 对通过率、错误率和P99时延执行发布护栏校验。
 */
@Component
public class StrategyGuardrailEvaluator {

    private final JsonMapper jsonMapper;

    public StrategyGuardrailEvaluator() {
        this(JsonMapper.builder().build());
    }

    public StrategyGuardrailEvaluator(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /** 根据发布时固化的护栏判断当前观察指标是否越界。 */
    public StrategyGuardrailResult evaluate(String guardrailJson, StrategyGuardrailMetrics metrics) {
        if (metrics == null || metrics.sampleCount() == null || metrics.passRate() == null
            || metrics.errorRate() == null || metrics.p99LatencyMillis() == null) {
            throw new StrategyValidationException("护栏观察指标不完整");
        }
        if (metrics.sampleCount() < 0 || metrics.p99LatencyMillis() < 0
            || !validRate(metrics.passRate()) || !validRate(metrics.errorRate())) {
            throw new StrategyValidationException("护栏观察指标取值不合法");
        }
        Map<String, Object> guardrail = parse(guardrailJson);
        List<String> violations = new ArrayList<>();
        BigDecimal minPassRate = decimal(guardrail.get("minPassRate"));
        BigDecimal maxErrorRate = decimal(guardrail.get("maxErrorRate"));
        BigDecimal minHitRate = decimal(guardrail.get("minHitRate"));
        BigDecimal maxHitRate = decimal(guardrail.get("maxHitRate"));
        Long maxLatencyMillis = longValue(guardrail.get("maxLatencyMillis"));
        if ((minPassRate != null && !validRate(minPassRate)) || (maxErrorRate != null && !validRate(maxErrorRate))
            || (minHitRate != null && !validRate(minHitRate)) || (maxHitRate != null && !validRate(maxHitRate))
            || (maxLatencyMillis != null && maxLatencyMillis < 0)) {
            throw new StrategyValidationException("发布护栏阈值取值不合法");
        }
        if ((minHitRate != null || maxHitRate != null) && (metrics.hitRate() == null
            || !validRate(metrics.hitRate()))) {
            throw new StrategyValidationException("护栏观察指标缺少合法命中率");
        }
        if (minPassRate != null && metrics.passRate().compareTo(minPassRate) < 0) {
            violations.add("通过率低于护栏: " + metrics.passRate() + " < " + minPassRate);
        }
        if (maxErrorRate != null && metrics.errorRate().compareTo(maxErrorRate) > 0) {
            violations.add("错误率超过护栏: " + metrics.errorRate() + " > " + maxErrorRate);
        }
        if (minHitRate != null && metrics.hitRate().compareTo(minHitRate) < 0) {
            violations.add("命中率低于护栏: " + metrics.hitRate() + " < " + minHitRate);
        }
        if (maxHitRate != null && metrics.hitRate().compareTo(maxHitRate) > 0) {
            violations.add("命中率超过护栏: " + metrics.hitRate() + " > " + maxHitRate);
        }
        if (maxLatencyMillis != null && metrics.p99LatencyMillis() > maxLatencyMillis) {
            violations.add("P99时延超过护栏: " + metrics.p99LatencyMillis() + " > " + maxLatencyMillis);
        }
        return new StrategyGuardrailResult(violations.isEmpty(), violations);
    }

    /** 校验并返回发布观察期天数，未配置时为0。 */
    public int observationDays(String guardrailJson) {
        Long value = longValue(parse(guardrailJson).get("observationDays"));
        if (value == null) {
            return 0;
        }
        if (value < 0 || value > 3650) {
            throw new StrategyValidationException("发布观察期必须在0至3650天之间");
        }
        return value.intValue();
    }

    private Map<String, Object> parse(String content) {
        if (content == null || content.isBlank()) {
            return Map.of();
        }
        try {
            return jsonMapper.readValue(content, new TypeReference<>() {
            });
        } catch (RuntimeException exception) {
            throw new StrategyValidationException("护栏JSON不合法", exception);
        }
    }

    private boolean validRate(BigDecimal value) {
        return value.signum() >= 0 && value.compareTo(BigDecimal.ONE) <= 0;
    }

    private BigDecimal decimal(Object value) {
        return value == null ? null : new BigDecimal(value.toString());
    }

    private Long longValue(Object value) {
        return value == null ? null : Long.valueOf(value.toString());
    }
}
