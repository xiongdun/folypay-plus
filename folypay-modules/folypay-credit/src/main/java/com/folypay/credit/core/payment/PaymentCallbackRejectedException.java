package com.folypay.credit.core.payment;

/** 回调协议拒绝，不写事件或任何业务状态；reason仅返回脱敏错误码。 */
public class PaymentCallbackRejectedException extends RuntimeException {
    private final String reason;
    private final int httpStatus;

    public PaymentCallbackRejectedException(String reason, int httpStatus) {
        super(reason);
        this.reason = reason;
        this.httpStatus = httpStatus;
    }

    public String getReason() {
        return reason;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
