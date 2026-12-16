package com.folypay.risk.core.strategy;

import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 冠军挑战者实验晋级门禁；只生成判定结果，不自动替换冠军。
 */
@Component
public class ExperimentPromotionGate {

    private final JsonMapper jsonMapper;

    public ExperimentPromotionGate() {
        this(JsonMapper.builder().build());
    }

    public ExperimentPromotionGate(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    /**
     * 判定观察期是否结束、成熟样本是否足够以及全部指标是否落入批准范围。
     */
    public ExperimentEvaluationResult evaluate(String metricDefinitionJson, LocalDateTime startTime,
                                               int observationDays, LocalDateTime evaluationTime,
                                               long sampleCount, long matureSampleCount,
                                               Map<String, BigDecimal> metrics) {
        if (startTime == null || evaluationTime == null || observationDays < 1 || metrics == null) {
            throw new StrategyValidationException("实验观察期或评价指标不完整");
        }
        if (matureSampleCount < 0 || sampleCount < matureSampleCount) {
            throw new StrategyValidationException("实验样本数与成熟样本数不合法");
        }
        Map<String, Object> definition = parse(metricDefinitionJson);
        long minimumMature = longValue(definition.getOrDefault("minMatureSamples", 1));
        List<String> reasons = new ArrayList<>();
        LocalDateTime observationEnd = startTime.plusDays(observationDays);
        if (evaluationTime.isBefore(observationEnd)) {
            reasons.add("观察期尚未结束，结束时间为 " + observationEnd);
        }
        if (matureSampleCount < minimumMature) {
            reasons.add("成熟样本不足: " + matureSampleCount + " < " + minimumMature);
        }
        Map<String, Object> criteria = objectMap(definition.get("metrics"));
        Map<String, BigDecimal> immutableMetrics = new LinkedHashMap<>(metrics);
        for (Map.Entry<String, Object> entry : criteria.entrySet()) {
            String metric = entry.getKey();
            Map<String, Object> range = objectMap(entry.getValue());
            BigDecimal actual = metrics.get(metric);
            if (actual == null) {
                reasons.add("缺少晋级指标: " + metric);
                continue;
            }
            BigDecimal minimum = decimal(range.get("min"));
            BigDecimal maximum = decimal(range.get("max"));
            if (minimum != null && actual.compareTo(minimum) < 0) {
                reasons.add(metric + "低于晋级下界: " + actual + " < " + minimum);
            }
            if (maximum != null && actual.compareTo(maximum) > 0) {
                reasons.add(metric + "超过晋级上界: " + actual + " > " + maximum);
            }
        }
        return new ExperimentEvaluationResult(reasons.isEmpty(), reasons, immutableMetrics);
    }

    private Map<String, Object> parse(String content) {
        try {
            Map<String, Object> result = jsonMapper.readValue(content, new TypeReference<>() {
            });
            if (result == null || !result.containsKey("metrics")) {
                throw new StrategyValidationException("实验晋级条件必须声明metrics");
            }
            return result;
        } catch (StrategyValidationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new StrategyValidationException("实验晋级条件JSON不合法", exception);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> objectMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        throw new StrategyValidationException("实验指标定义必须为对象");
    }

    private long longValue(Object value) {
        long result = Long.parseLong(value.toString());
        if (result < 1) {
            throw new StrategyValidationException("最少成熟样本数必须大于0");
        }
        return result;
    }

    private BigDecimal decimal(Object value) {
        return value == null ? null : new BigDecimal(value.toString());
    }
}
