package com.folypay.risk.core.rule;

import java.util.Locale;

/**
 * 条件树支持的固定比较操作符。
 */
public enum ConditionOperator {
    EQ,
    NE,
    GT,
    GE,
    LT,
    LE,
    IN,
    NOT_IN,
    BETWEEN,
    IS_NULL,
    IS_NOT_NULL;

    /**
     * 将配置值转换为比较操作符。
     *
     * @param value 配置值
     * @return 比较操作符
     */
    public static ConditionOperator from(String value) {
        if (value == null || value.isBlank()) {
            throw new ConditionEvaluationException("条件操作符不能为空");
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ConditionEvaluationException("不支持的条件操作符: " + value, ex);
        }
    }

    boolean supports(ValueType valueType) {
        if (valueType != ValueType.BOOLEAN) {
            return true;
        }
        return this == EQ || this == NE || this == IN || this == NOT_IN
            || this == IS_NULL || this == IS_NOT_NULL;
    }
}
