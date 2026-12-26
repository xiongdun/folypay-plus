package com.folypay.risk.core.strategy;

import java.util.Locale;

/**
 * 策略 DAG 允许的业务节点类型。
 */
public enum StrategyNodeType {
    RULE_SET,
    LIST,
    DECISION_TABLE,
    DECISION_TREE,
    SCORECARD,
    MODEL,
    LIMIT,
    PRICING,
    SUB_STRATEGY;

    /**
     * 校验并转换节点类型。
     *
     * @param value 配置值
     * @return 合法节点类型
     */
    public static StrategyNodeType from(String value) {
        if (value == null || value.isBlank()) {
            throw new StrategyValidationException("策略节点类型不能为空");
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new StrategyValidationException("非法策略节点类型: " + value, ex);
        }
    }
}
