package com.folypay.credit.core.payment;

/** 可分类的本地入账门禁失败；errorCode 用作对账差异/脱敏审计分类。 */
public class PaymentPostingException extends RuntimeException {
    private final String errorCode;

    public PaymentPostingException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
