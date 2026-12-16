package com.folypay.risk.core.rule;

import java.util.Locale;

/**
 * 条件树支持的逻辑组合符。
 */
public enum LogicalOperator {
    ALL,
    ANY,
    NOT;

    /**
     * 将配置值转换为逻辑组合符。
     *
     * @param value 配置值
     * @return 逻辑组合符
     */
    public static LogicalOperator from(String value) {
        if (value == null || value.isBlank()) {
            throw new ConditionEvaluationException("逻辑操作符不能为空");
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ConditionEvaluationException("不支持的逻辑操作符: " + value, ex);
        }
    }
}
