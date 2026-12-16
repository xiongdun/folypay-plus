package com.folypay.risk.core.model;

/**
 * 评分卡制品配置不合法或无法覆盖执行结果。
 */
public class ModelConfigurationException extends ModelExecutionException {

    public ModelConfigurationException(String message) {
        super(message);
    }

    public ModelConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }
}
