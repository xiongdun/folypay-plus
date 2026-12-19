package com.folypay.mall.integration.foal.controller;

/** 回调安全/协议异常，仅暴露稳定错误码。 */
public class FoalCallbackException extends RuntimeException {
    private final int httpStatus;
    private final String code;

    public FoalCallbackException(int httpStatus, String code, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.code = code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public String getCode() {
        return code;
    }
}
