package com.folypay.credit.core.payment;

/** 支付日志/异常摘要脱敏；不输出完整账号、卡号、密钥或原始报文。 */
public final class PaymentPrivacy {

    private PaymentPrivacy() {
    }

    public static String safe(String value, int max) {
        if (value == null) {
            return null;
        }
        String masked = value
            .replaceAll("(?<!\\d)\\d{18}(?!\\d)", "[REDACTED_CLABE]")
            .replaceAll("(?<!\\d)\\d{16}(?!\\d)", "[REDACTED_CARD]")
            .replaceAll("(?i)(authorization|secret|password|token|api[_-]?key|signature)\\s*[:=]\\s*[^,;\\s]+",
                "$1=[REDACTED]")
            .replaceAll("(?is)(\"(?:clabe|cardNo|debitCardNo|paymentInstruction|rawBody|payloadData)\"\\s*:\\s*)\"[^\"]*\"",
                "$1\"[REDACTED]\"");
        return masked.substring(0, Math.min(masked.length(), Math.max(0, max)));
    }

    public static String errorCode(RuntimeException exception) {
        return exception.getClass().getSimpleName().replaceAll("[^A-Za-z0-9_-]", "_");
    }

    public static String errorMessage(RuntimeException exception) {
        return safe(exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage(), 500);
    }
}
