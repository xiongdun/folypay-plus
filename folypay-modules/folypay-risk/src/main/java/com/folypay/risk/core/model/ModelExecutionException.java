package com.folypay.risk.core.model;

/**
 * 模型审批、制品完整性或输入校验失败。
 */
public class ModelExecutionException extends RuntimeException {

    public ModelExecutionException(String message) {
        super(message);
    }

    public ModelExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
