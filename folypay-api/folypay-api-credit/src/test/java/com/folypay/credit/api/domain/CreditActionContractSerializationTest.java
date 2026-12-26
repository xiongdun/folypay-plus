package com.folypay.credit.api.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 信贷处置远程契约序列化与兼容测试。
 */
@DisplayName("信贷风险处置契约序列化测试")
class CreditActionContractSerializationTest {

    private static final JsonMapper MAPPER = JsonMapper.builder()
        .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
        .build();

    @Test
    @DisplayName("加验、调额与催收结构化请求可往返")
    void shouldRoundTripActionRequest() {
        LocalDateTime expiresAt = LocalDateTime.of(2026, 12, 27, 18, 0);
        RemoteCreditActionBo command = new RemoteCreditActionBo();
        command.setActionRequestId("ACT-20261226-001");
        command.setActionType("STEP_UP");
        command.setDecisionId(70001L);
        command.setCustomerId(20001L);
        command.setCreditContractId(40001L);
        command.setLoanContractId(60001L);
        command.setLineId(80001L);
        command.setAmount(new BigDecimal("15000.00"));
        command.setCurrency("MXN");
        command.setReason("DEVICE_CLUSTER_RISK");
        command.setVerificationTypes(List.of("LIVENESS", "FACE_MATCH"));
        command.setAttemptLimit(2);
        command.setExpiresAt(expiresAt);
        command.setEarliestDisburseTime(LocalDateTime.of(2026, 12, 28, 9, 0));
        command.setTargetTerm(12);
        command.setTargetRate(new BigDecimal("0.156000"));
        command.setTargetDownPayment(new BigDecimal("0.200000"));
        command.setStructuredResult("PROMISE_TO_PAY");
        command.setPromiseDate(LocalDateTime.of(2026, 12, 30, 12, 0));
        command.setPromiseAmount(new BigDecimal("1200.50"));
        command.setNextFollowTime(LocalDateTime.of(2026, 12, 29, 10, 0));
        command.setContactChannel("WHATSAPP");
        command.getStructuredPayload().put("contactPerson", "SELF");
        command.getExtensions().put("source", "risk");

        RemoteCreditActionBo actual = MAPPER.readValue(MAPPER.writeValueAsString(command), RemoteCreditActionBo.class);

        assertEquals(command, actual);
        assertEquals(List.of("LIVENESS", "FACE_MATCH"), actual.getVerificationTypes());
        assertEquals(2, actual.getAttemptLimit());
        assertEquals(expiresAt, actual.getExpiresAt());
        assertEquals(new BigDecimal("15000.00"), actual.getAmount());
        assertEquals("SELF", actual.getStructuredPayload().get("contactPerson"));
    }

    @Test
    @DisplayName("加验与调额回执字段可往返")
    void shouldRoundTripActionReceipt() {
        RemoteCreditActionVo receipt = new RemoteCreditActionVo();
        receipt.setActionRequestId("ACT-20261226-001");
        receipt.setActionType("STEP_UP");
        receipt.setStatus("SUCCESS");
        receipt.setRiskDecisionId(70001L);
        receipt.setVerificationOrderIds(List.of(90001L, 90002L));
        receipt.setRequiredVerifications(List.of("LIVENESS"));
        receipt.setRemainingAttempts(1);
        receipt.setVerificationExpireTime(LocalDateTime.of(2026, 12, 27, 18, 0));
        receipt.setPreviousAmount(new BigDecimal("30000.00"));
        receipt.setAdjustedAmount(new BigDecimal("15000.00"));
        receipt.setPreviousTerm(24);
        receipt.setAdjustedTerm(12);
        receipt.setLineChangeType("RISK_ACTION");
        receipt.setCollectionCaseId(88001L);
        receipt.setPromiseId(89001L);
        receipt.setCaseStatus("OPEN");
        receipt.setPromiseStatus("PENDING");
        receipt.setStructuredResult("PROMISE_TO_PAY");
        receipt.setEarliestDisburseTime(LocalDateTime.of(2026, 12, 28, 9, 0));

        RemoteCreditActionVo actual = MAPPER.readValue(MAPPER.writeValueAsString(receipt), RemoteCreditActionVo.class);

        assertEquals(receipt, actual);
        assertEquals(2, actual.getVerificationOrderIds().size());
        assertEquals(new BigDecimal("15000.00"), actual.getAdjustedAmount());
        assertEquals(89001L, actual.getPromiseId());
    }

    @Test
    @DisplayName("旧报文缺少新增字段时保持兼容默认值")
    void shouldUseCompatibleDefaultsForLegacyPayload() {
        RemoteCreditActionBo command = MAPPER.readValue("{\"actionRequestId\":\"OLD\"}", RemoteCreditActionBo.class);
        RemoteCreditActionVo receipt = MAPPER.readValue("{\"actionRequestId\":\"OLD\"}", RemoteCreditActionVo.class);

        assertNotNull(command.getVerificationTypes());
        assertTrue(command.getVerificationTypes().isEmpty());
        assertNotNull(command.getStructuredPayload());
        assertTrue(command.getStructuredPayload().isEmpty());
        assertNotNull(command.getExtensions());
        assertNull(command.getDecisionId());
        assertNotNull(receipt.getVerificationOrderIds());
        assertTrue(receipt.getVerificationOrderIds().isEmpty());
        assertNull(receipt.getAdjustedAmount());
    }
}
