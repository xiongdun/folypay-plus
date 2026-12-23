package com.folypay.credit.core.payment;

import com.folypay.credit.config.properties.CreditPaymentProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cashier 原始字节签名、回调字段顺序/数值格式与失败签名契约。 */
class CashierPaymentContractTest {

    @Test
    void signatureFormulaMatchesFixedIndependentVector() throws Exception {
        byte[] raw = "{\"a\":1}".getBytes(StandardCharsets.UTF_8);
        assertEquals("015abd7f5cc57a2dd94b7590f04ad8084273905ee33ec5cebeae62276a97f862",
            java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(raw)));
        assertEquals("8182cb2bceb72876fbe9317e78a51657444ab96f0d783ebdf8087de228deb1cd",
            CashierSignature.sign("PLAT", "KEY", "1700000000000", "NONCE1", raw, "SECRET"));
    }

    @Test
    void callbackUsesRawBytesAndStrictTimestampMerchantChecks() throws Exception {
        long now = 1_700_000_000_000L;
        CreditPaymentProperties properties = callbackProperties();
        CashierCallbackVerifier verifier = new CashierCallbackVerifier(properties, new JsonMapper(),
            Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC));
        String body = "{\"amount\":100.00,\"eventId\":\"EV-1\",\"merchantId\":\"MERCH-1\",\"channel\":\"SPEI\","
            + "\"version\":\"v1\",\"status\":\"SUCCESS\",\"receivedAmount\":100.00,\"currency\":\"MXN\","
            + "\"paymentNo\":\"PAY-1\",\"channelTradeNo\":\"TRADE-1\",\"nonce\":\"N1\"}";
        Map<String, String> headers = signedHeaders(properties, now, "N1", body);

        PaymentCallbackEnvelope envelope = verifier.verify(body.getBytes(StandardCharsets.UTF_8), headers);
        assertEquals("EV-1", envelope.getEventId());
        assertEquals("MERCH-1", envelope.getMerchantId());
        assertEquals(0, new java.math.BigDecimal("100.00").compareTo(envelope.getReceivedAmount()));
        assertEquals("MXN", envelope.getCurrency());
        // 相同字段经内部重新序列化（字段顺序/数值格式改变）将不再匹配原始签名。
        String reserialized = "{\"paymentNo\":\"PAY-1\",\"amount\":100,\"eventId\":\"EV-1\","
            + "\"merchantId\":\"MERCH-1\",\"channel\":\"SPEI\",\"version\":\"v1\",\"status\":\"SUCCESS\","
            + "\"receivedAmount\":100,\"currency\":\"MXN\",\"channelTradeNo\":\"TRADE-1\",\"nonce\":\"N1\"}";
        assertThrows(PaymentCallbackRejectedException.class,
            () -> verifier.verify(reserialized.getBytes(StandardCharsets.UTF_8), headers));
    }

    @Test
    void invalidSignatureExpiredTimestampAndMerchantMismatchAreRejected() {
        long now = 1_700_000_000_000L;
        CreditPaymentProperties properties = callbackProperties();
        CashierCallbackVerifier verifier = new CashierCallbackVerifier(properties, new JsonMapper(),
            Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC));
        String body = "{\"eventId\":\"EV-2\",\"merchantId\":\"MERCH-1\",\"channel\":\"SPEI\","
            + "\"version\":\"v1\",\"status\":\"PROCESSING\",\"nonce\":\"N2\"}";
        Map<String, String> headers = signedHeaders(properties, now, "N2", body);
        Map<String, String> wrongSignature = new LinkedHashMap<>(headers);
        wrongSignature.put("x-signature", "00".repeat(32));
        assertThrows(PaymentCallbackRejectedException.class,
            () -> verifier.verify(body.getBytes(StandardCharsets.UTF_8), wrongSignature));

        Map<String, String> oldHeaders = signedHeaders(properties, now - 600_000L, "N3", body);
        assertThrows(PaymentCallbackRejectedException.class,
            () -> verifier.verify(body.getBytes(StandardCharsets.UTF_8), oldHeaders));

        String unknownMerchant = body.replace("MERCH-1", "MERCH-OTHER");
        Map<String, String> merchantHeaders = signedHeaders(properties, now, "N4", unknownMerchant);
        assertThrows(PaymentCallbackRejectedException.class,
            () -> verifier.verify(unknownMerchant.getBytes(StandardCharsets.UTF_8), merchantHeaders));
    }

    @Test
    void productionRejectsSimulationAndMissingCashierSecretsWithoutLeakingValues() {
        CreditPaymentProperties properties = new CreditPaymentProperties();
        properties.setEnabled(true);
        properties.setProvider("mock");
        properties.getMock().setEnabled(true);
        properties.getMock().setPayUrl("https://secret.example.invalid/pay");
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("prod");
        PaymentSafetyValidator validator = new PaymentSafetyValidator(properties, production);
        IllegalStateException mockError = assertThrows(IllegalStateException.class, validator::afterPropertiesSet);
        assertTrue(mockError.getMessage().contains("mock or SIM"));
        assertFalse(mockError.getMessage().contains("secret.example.invalid"));

        properties.setProvider("cashier");
        properties.getMock().setEnabled(false);
        properties.setPayloadKey("0123456789abcdef0123456789abcdef");
        properties.getCashier().setEnabled(true);
        properties.getCashier().setApiSecret("do-not-leak-this-secret");
        CreditPaymentProperties.Channel route = new CreditPaymentProperties.Channel();
        route.setCode("SPEI");
        route.setProvider("cashier");
        route.setMerchantId("MERCH-1");
        route.setCountry("MX");
        route.setEnabled(true);
        route.setPaymentTypes(java.util.List.of("DISBURSEMENT"));
        properties.getChannels().add(route);
        IllegalStateException missing = assertThrows(IllegalStateException.class, validator::afterPropertiesSet);
        assertTrue(missing.getMessage().contains("credit.payment.cashier.base-url"));
        assertFalse(missing.getMessage().contains("do-not-leak-this-secret"));
    }

    @Test
    void completeProductionCashierConfigPassesAndNonMexicoRouteIsRejected() {
        CreditPaymentProperties properties = new CreditPaymentProperties();
        properties.setEnabled(true);
        properties.setProvider("cashier");
        properties.setPayloadKey("0123456789abcdef0123456789abcdef");
        properties.getCashier().setEnabled(true);
        properties.getCashier().setBaseUrl("https://cashier.example.mx");
        properties.getCashier().setApiKey("api-key");
        properties.getCashier().setApiSecret("api-secret");
        properties.getCashier().setPlatformCode("PLAT");
        properties.getCashier().setCallbackSecret("callback-secret");
        properties.getCashier().setCallbackUrl("https://api.example.mx/credit/integration/payment/cashier/callback");
        properties.getCashier().setCreatePath("/v1/payments");
        properties.getCashier().setQueryPath("/v1/payments/{paymentNo}");
        properties.getCashier().setInstructionPath("/v1/payments/{paymentNo}/instruction");
        properties.getCashier().setSettlementPath("/v1/payments/settlement");
        properties.getReconcile().setApproved(true);
        properties.getReconcile().setAmountTolerance(java.math.BigDecimal.ZERO);
        properties.getReconcile().setApprovalReference("FIN-OPS-APPROVED");
        CreditPaymentProperties.Channel route = new CreditPaymentProperties.Channel();
        route.setCode("SPEI");
        route.setProvider("cashier");
        route.setMerchantId("MERCH-1");
        route.setCountry("MX");
        route.setEnabled(true);
        route.setPaymentTypes(java.util.List.of("DISBURSEMENT"));
        properties.getChannels().add(route);
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("production");
        PaymentSafetyValidator validator = new PaymentSafetyValidator(properties, production);

        assertDoesNotThrow(validator::afterPropertiesSet);
        route.setCountry("US");
        assertThrows(IllegalStateException.class, validator::afterPropertiesSet);
    }

    private CreditPaymentProperties callbackProperties() {
        CreditPaymentProperties properties = new CreditPaymentProperties();
        properties.setProvider("cashier");
        properties.setPayloadKey("0123456789abcdef0123456789abcdef");
        properties.getCashier().setEnabled(true);
        properties.getCashier().setPlatformCode("PLAT");
        properties.getCashier().setApiKey("KEY");
        properties.getCashier().setApiSecret("API-SECRET");
        properties.getCashier().setCallbackSecret("CALLBACK-SECRET");
        CreditPaymentProperties.Channel route = new CreditPaymentProperties.Channel();
        route.setCode("SPEI");
        route.setProvider("cashier");
        route.setMerchantId("MERCH-1");
        route.setCountry("MX");
        route.setEnabled(true);
        route.setPaymentTypes(java.util.List.of("DOWN_PAYMENT", "DISBURSEMENT", "REPAYMENT"));
        properties.getChannels().add(route);
        return properties;
    }

    private Map<String, String> signedHeaders(CreditPaymentProperties properties, long timestamp,
                                              String nonce, String body) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("X-Platform-Code", properties.getCashier().getPlatformCode());
        headers.put("X-Api-Key", properties.getCashier().getApiKey());
        headers.put("X-Timestamp", String.valueOf(timestamp));
        headers.put("X-Nonce", nonce);
        headers.put("X-Signature", CashierSignature.sign(properties.getCashier().getPlatformCode(),
            properties.getCashier().getApiKey(), String.valueOf(timestamp), nonce,
            body.getBytes(StandardCharsets.UTF_8), properties.getCashier().getCallbackSecret()));
        return headers;
    }
}
