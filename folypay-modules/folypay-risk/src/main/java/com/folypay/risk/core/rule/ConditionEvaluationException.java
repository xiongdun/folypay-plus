package com.folypay.risk.core.rule;

/**
 * 条件定义非法或条件值无法按声明类型转换时抛出。
 */
public class ConditionEvaluationException extends IllegalArgumentException {

    public ConditionEvaluationException(String message) {
        super(message);
    }

    public ConditionEvaluationException(String message, Throwable cause) {
        super(message, cause);
    }
}
