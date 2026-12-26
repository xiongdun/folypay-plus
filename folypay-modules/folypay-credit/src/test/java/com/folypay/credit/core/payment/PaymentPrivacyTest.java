package com.folypay.credit.core.payment;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 支付失败摘要脱敏回归。 */
class PaymentPrivacyTest {

    @Test
    void errorMessageRedactsSensitiveValuesAndLimitsLength() {
        RuntimeException error = new RuntimeException(
            "clabe 012345678901234567 token=secret-token-123 " + "x".repeat(600));

        String message = PaymentPrivacy.errorMessage(error);

        assertFalse(message.contains("012345678901234567"));
        assertFalse(message.contains("secret-token-123"));
        assertTrue(message.length() <= 500);
    }
}
