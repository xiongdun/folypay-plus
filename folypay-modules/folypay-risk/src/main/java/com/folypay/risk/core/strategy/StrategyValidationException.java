package com.folypay.risk.core.strategy;

/**
 * 策略定义未通过发布前静态校验时抛出。
 */
public class StrategyValidationException extends IllegalArgumentException {

    public StrategyValidationException(String message) {
        super(message);
    }

    public StrategyValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
