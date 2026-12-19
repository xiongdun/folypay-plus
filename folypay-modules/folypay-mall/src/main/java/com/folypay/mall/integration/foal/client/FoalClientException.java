package com.folypay.mall.integration.foal.client;

/** 安全、可分类的 FOAL 调用异常，不回传完整外部报文。 */
public class FoalClientException extends RuntimeException {

    public enum Category { TIMEOUT, TRANSPORT, TOKEN_EXPIRED, BUSINESS, INVALID_RESPONSE }

    private final Category category;
    private final Integer responseCode;

    public FoalClientException(Category category, String message) {
        this(category, message, null, null);
    }

    public FoalClientException(Category category, String message, Integer responseCode, Throwable cause) {
        super(message, cause);
        this.category = category;
        this.responseCode = responseCode;
    }

    public Category getCategory() {
        return category;
    }

    public Integer getResponseCode() {
        return responseCode;
    }
}
