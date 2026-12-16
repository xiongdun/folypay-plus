package com.folypay.risk.core.strategy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 策略配置的深不可变化，避免编译后的制品被嵌套集合修改。
 */
final class StrategyValues {

    private StrategyValues() {
    }

    static Map<String, Object> immutableMap(Map<String, ?> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> result = new TreeMap<>();
        source.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new StrategyValidationException("策略节点配置键不能为空");
            }
            result.put(key, freeze(value));
        });
        return Collections.unmodifiableMap(result);
    }

    private static Object freeze(Object value) {
        if (value == null || value instanceof String || value instanceof Boolean
            || value instanceof BigDecimal || value instanceof BigInteger
            || value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long
            || value instanceof LocalDateTime || value instanceof Instant
            || value instanceof OffsetDateTime || value instanceof ZonedDateTime || value instanceof Enum<?>) {
            return value;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new TreeMap<>();
            map.forEach((key, nestedValue) -> {
                if (!(key instanceof String textKey) || textKey.isBlank()) {
                    throw new StrategyValidationException("策略节点嵌套配置键必须为非空字符串");
                }
                result.put(textKey, freeze(nestedValue));
            });
            return Collections.unmodifiableMap(result);
        }
        if (value instanceof List<?> list) {
            List<Object> result = new ArrayList<>(list.size());
            for (Object item : list) {
                result.add(freeze(item));
            }
            return Collections.unmodifiableList(result);
        }
        throw new StrategyValidationException("策略节点配置包含不支持的可变类型: " + value.getClass().getName());
    }
}
