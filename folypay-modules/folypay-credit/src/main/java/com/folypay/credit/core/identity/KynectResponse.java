package com.folypay.credit.core.identity;

import tools.jackson.databind.JsonNode;

/** Kynect统一响应包络；正文只在调用期间保留，禁止写入日志。 */
public record KynectResponse(String code, String message, String requestId, JsonNode data, String rawBody) {

    public boolean success() {
        return "2000".equals(code);
    }

    public boolean signatureError() {
        if (success() || code == null) {
            return false;
        }
        if ("4001".equals(code) || "4005".equals(code)) {
            return true;
        }
        return message != null && message.toLowerCase(java.util.Locale.ROOT).contains("signature");
    }
}
