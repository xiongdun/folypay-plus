package com.folypay.risk.core.variable;

import com.folypay.risk.enums.MissingReason;

/**
 * 变量解析或来源数据异常。
 */
public class VariableResolutionException extends RuntimeException {

    private final MissingReason missingReason;

    public VariableResolutionException(String message) {
        this(message, MissingReason.FETCH_ERROR, null);
    }

    public VariableResolutionException(String message, Throwable cause) {
        this(message, MissingReason.FETCH_ERROR, cause);
    }

    public VariableResolutionException(String message, MissingReason missingReason) {
        this(message, missingReason, null);
    }

    public VariableResolutionException(String message, MissingReason missingReason, Throwable cause) {
        super(message, cause);
        this.missingReason = missingReason == null ? MissingReason.FETCH_ERROR : missingReason;
    }

    public MissingReason getMissingReason() {
        return missingReason;
    }
}
