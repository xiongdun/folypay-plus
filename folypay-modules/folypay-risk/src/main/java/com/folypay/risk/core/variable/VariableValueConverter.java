package com.folypay.risk.core.variable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

/**
 * 变量输出类型转换，禁止用默认值掩盖非法数据。
 */
final class VariableValueConverter {

    private VariableValueConverter() {
    }

    static Object convert(Object value, String dataType, String variableCode) {
        if (value == null) {
            return null;
        }
        String type = dataType == null ? "" : dataType.trim().toUpperCase();
        try {
            return switch (type) {
                case "STRING" -> value instanceof CharSequence text ? text.toString() : illegal(value, type);
                case "NUMBER", "DECIMAL" -> decimal(value);
                case "INTEGER" -> integer(value);
                case "BOOLEAN" -> bool(value);
                case "DATETIME" -> dateTime(value);
                case "JSON" -> json(value);
                default -> throw new IllegalArgumentException("不支持的变量类型: " + dataType);
            };
        } catch (RuntimeException exception) {
            throw new VariableResolutionException("变量类型转换失败: " + variableCode + " -> " + dataType, exception);
        }
    }

    private static BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof BigInteger integer) {
            return new BigDecimal(integer);
        }
        if (value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long) {
            return BigDecimal.valueOf(((Number) value).longValue());
        }
        if (value instanceof String text) {
            return new BigDecimal(text.trim());
        }
        if (value instanceof Float || value instanceof Double) {
            return BigDecimal.valueOf(((Number) value).doubleValue());
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString());
        }
        throw new IllegalArgumentException("不是十进制数值");
    }

    private static Long integer(Object value) {
        if (value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long) {
            return ((Number) value).longValue();
        }
        if (value instanceof BigInteger integer) {
            return integer.longValueExact();
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.longValueExact();
        }
        if (value instanceof String text) {
            return new BigDecimal(text.trim()).longValueExact();
        }
        throw new IllegalArgumentException("不是整数");
    }

    private static Boolean bool(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String text && ("true".equalsIgnoreCase(text.trim())
            || "false".equalsIgnoreCase(text.trim()))) {
            return Boolean.parseBoolean(text.trim());
        }
        throw new IllegalArgumentException("不是布尔值");
    }

    private static LocalDateTime dateTime(Object value) {
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (value instanceof Instant instant) {
            return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
        }
        if (value instanceof String text) {
            try {
                return LocalDateTime.parse(text.trim());
            } catch (RuntimeException ignored) {
                return LocalDateTime.ofInstant(Instant.parse(text.trim()), ZoneOffset.UTC);
            }
        }
        throw new IllegalArgumentException("不是 ISO-8601 时间");
    }

    private static Object json(Object value) {
        if (value instanceof String || value instanceof Map<?, ?> || value instanceof Iterable<?>) {
            return value;
        }
        throw new IllegalArgumentException("JSON 变量仅接受 JSON 字符串、对象或数组");
    }

    private static Object illegal(Object value, String type) {
        throw new IllegalArgumentException(value.getClass().getSimpleName() + " 不能转换为 " + type);
    }
}
