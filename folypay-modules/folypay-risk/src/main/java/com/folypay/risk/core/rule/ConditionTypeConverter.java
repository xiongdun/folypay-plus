package com.folypay.risk.core.rule;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 条件专用严格类型转换，禁止使用默认值掩盖非法输入。
 */
final class ConditionTypeConverter {

    private ConditionTypeConverter() {
    }

    static Object convert(Object value, ValueType valueType, String variableCode, String role) {
        if (value == null) {
            throw new ConditionEvaluationException(role + "不能为 null，变量: " + variableCode);
        }
        try {
            return switch (valueType) {
                case STRING -> toStringValue(value);
                case DECIMAL -> toDecimal(value);
                case INTEGER -> toInteger(value);
                case BOOLEAN -> toBoolean(value);
                case DATETIME -> toDateTime(value);
            };
        } catch (ConditionEvaluationException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw conversionException(valueType, variableCode, role, ex);
        }
    }

    static int compare(ValueType valueType, Object left, Object right) {
        return switch (valueType) {
            case STRING -> ((String) left).compareTo((String) right);
            case DECIMAL -> ((BigDecimal) left).compareTo((BigDecimal) right);
            case INTEGER -> Long.compare((Long) left, (Long) right);
            case BOOLEAN -> Boolean.compare((Boolean) left, (Boolean) right);
            case DATETIME -> ((LocalDateTime) left).compareTo((LocalDateTime) right);
        };
    }

    private static String toStringValue(Object value) {
        if (value instanceof CharSequence text) {
            return text.toString();
        }
        throw new IllegalArgumentException("not a string");
    }

    private static BigDecimal toDecimal(Object value) {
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
            throw new ConditionEvaluationException("DECIMAL 不接受二进制浮点数，请使用 BigDecimal 或十进制字符串");
        }
        throw new IllegalArgumentException("not a decimal");
    }

    private static Long toInteger(Object value) {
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
        if (value instanceof Float || value instanceof Double) {
            throw new ConditionEvaluationException("INTEGER 不接受二进制浮点数，请使用整数或整数字符串");
        }
        throw new IllegalArgumentException("not an integer");
    }

    private static Boolean toBoolean(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String text) {
            if ("true".equalsIgnoreCase(text.trim())) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(text.trim())) {
                return Boolean.FALSE;
            }
        }
        throw new IllegalArgumentException("not a boolean");
    }

    private static LocalDateTime toDateTime(Object value) {
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (value instanceof Instant instant) {
            return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
        }
        if (value instanceof OffsetDateTime dateTime) {
            return LocalDateTime.ofInstant(dateTime.toInstant(), ZoneOffset.UTC);
        }
        if (value instanceof ZonedDateTime dateTime) {
            return LocalDateTime.ofInstant(dateTime.toInstant(), ZoneOffset.UTC);
        }
        if (value instanceof String text) {
            String valueText = text.trim();
            try {
                return LocalDateTime.parse(valueText, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            } catch (DateTimeParseException ignored) {
                // 继续尝试带时区的 ISO-8601 格式，并统一归一到 UTC。
            }
            try {
                return LocalDateTime.ofInstant(Instant.parse(valueText), ZoneOffset.UTC);
            } catch (DateTimeParseException ignored) {
                // 继续尝试 ISO_OFFSET_DATE_TIME / ISO_ZONED_DATE_TIME。
            }
            try {
                return LocalDateTime.ofInstant(OffsetDateTime.parse(valueText,
                    DateTimeFormatter.ISO_OFFSET_DATE_TIME).toInstant(), ZoneOffset.UTC);
            } catch (DateTimeParseException ignored) {
                // 最后尝试带区域名称的时间。
            }
            return LocalDateTime.ofInstant(ZonedDateTime.parse(valueText,
                DateTimeFormatter.ISO_ZONED_DATE_TIME).toInstant(), ZoneOffset.UTC);
        }
        throw new IllegalArgumentException("not a datetime");
    }

    private static ConditionEvaluationException conversionException(ValueType valueType, String variableCode,
                                                                     String role, RuntimeException cause) {
        String hint = valueType == ValueType.DATETIME
            ? "，DATETIME 要求 ISO-8601 格式，带时区时间统一按 UTC 比较"
            : "";
        return new ConditionEvaluationException(role + "无法转换为 " + valueType + "，变量: "
            + variableCode + hint, cause);
    }
}
