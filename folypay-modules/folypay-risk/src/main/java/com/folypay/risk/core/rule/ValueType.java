package com.folypay.risk.core.rule;

import java.util.Locale;

/**
 * 条件变量及其操作数的数据类型。
 */
public enum ValueType {
    STRING,
    DECIMAL,
    INTEGER,
    BOOLEAN,
    DATETIME;

    /**
     * 将配置值转换为变量类型。
     *
     * @param value 配置值
     * @return 变量类型
     */
    public static ValueType from(String value) {
        if (value == null || value.isBlank()) {
            throw new ConditionEvaluationException("变量类型不能为空");
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ConditionEvaluationException("不支持的变量类型: " + value, ex);
        }
    }
}
