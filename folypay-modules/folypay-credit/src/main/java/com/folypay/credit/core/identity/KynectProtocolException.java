package com.folypay.credit.core.identity;

/** 供应商传输/协议异常，只携带脱敏错误码，不携带响应正文或凭据。 */
public class KynectProtocolException extends RuntimeException {
    private final String code;

    public KynectProtocolException(String code) {
        super(code);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
