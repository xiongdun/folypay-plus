package com.folypay.risk.service;

import lombok.Getter;

/**
 * 名单存储不可用异常，区别于正常零命中。
 */
@Getter
public class RiskListUnavailableException extends RuntimeException {

    public static final String ERROR_CODE = "RISK_LIST_UNAVAILABLE";

    private final String errorCode = ERROR_CODE;

    public RiskListUnavailableException(Throwable cause) {
        super("名单服务暂不可用", cause);
    }
}
