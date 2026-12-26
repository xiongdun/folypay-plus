package com.folypay.risk.api.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 风险远程契约离线 Jackson 序列化测试
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@DisplayName("风险远程契约序列化兼容测试")
class RiskRemoteContractSerializationTest {

    private static final JsonMapper MAPPER = JsonMapper.builder()
        .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
        .build();

    /**
     * 验证决策请求的决策时点、上下文快照和扩展数值可以无损往返。
     */
    @Test
    @DisplayName("决策请求保留时间和扩展字段")
    void shouldRoundTripDecisionRequest() {
        LocalDateTime occurredAt = LocalDateTime.of(2026, 12, 15, 10, 20, 30, 123456789);
        BigDecimal applyAmount = new BigDecimal("1234567890.123456789");
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        request.setRequestId("REQ-20261215-0001");
        request.setSceneCode("CREDIT_APPLY");
        request.setBizType("CREDIT_APPLY");
        request.setBizId(10001L);
        request.setBizNo("CA10001");
        request.setChannelCode("APP");
        request.setPartnerCode("PARTNER-01");
        request.setCustomerId(20001L);
        request.setProductId(30001L);
        request.setOccurredAt(occurredAt);
        request.getContextSnapshot().put("applyAmount", applyAmount);
        request.getContextSnapshot().put("device", Map.of("rooted", false));
        request.getExtensions().put("channel", "APP");
        request.getExtensions().put("partnerAmount", new BigDecimal("88.1200"));

        String json = MAPPER.writeValueAsString(request);
        RemoteRiskDecisionBo actual = MAPPER.readValue(json, RemoteRiskDecisionBo.class);

        assertEquals(request, actual);
        assertEquals(occurredAt, actual.getOccurredAt());
        assertEquals(applyAmount, actual.getContextSnapshot().get("applyAmount"));
        assertEquals(false, ((Map<?, ?>) actual.getContextSnapshot().get("device")).get("rooted"));
        assertEquals(new BigDecimal("88.1200"), actual.getExtensions().get("partnerAmount"));
        assertEquals(applyAmount, MAPPER.readTree(json).get("contextSnapshot").get("applyAmount").decimalValue());
    }

    /**
     * 验证决策响应的评分、金额、定价、布尔值、原因码和版本信息可以完整往返。
     */
    @Test
    @DisplayName("决策响应保留评分金额布尔值和版本")
    void shouldRoundTripDecisionResponse() {
        RemoteRiskDecisionVersion versions = new RemoteRiskDecisionVersion();
        versions.setStrategyVersion("STRATEGY-V3");
        versions.setReleaseId(40001L);
        versions.setVariableSetVersion("VARIABLE-SET-V2");
        versions.setOfflineDataVersion("OFFLINE-20261215");
        versions.setEngineVersion("ENGINE-1.0.0");
        versions.setRuleArtifactVersion("RULE-SHA256-V3");
        versions.setModelVersions(Map.of("APPLICATION_SCORE", "MODEL-V5", "FRAUD_SCORE", "MODEL-V2"));

        RemoteRiskDecisionVo response = new RemoteRiskDecisionVo();
        response.setDecisionId(50001L);
        response.setRequestId("REQ-20261215-0001");
        response.setProcessStatus("SUCCESS");
        response.setRiskResult("PASS");
        response.setFinalFlag(true);
        response.setRiskScore(new BigDecimal("685.50"));
        response.setFraudScore(new BigDecimal("12.345"));
        response.setRiskGrade("LOW");
        response.setSuggestAmount(new BigDecimal("50000.00"));
        response.setSuggestRate(new BigDecimal("0.123456"));
        response.setReasonCodes(List.of("PASS_POLICY", "LOW_FRAUD_RISK"));
        response.setVersions(versions);
        response.setDegradeCode("NO_DEGRADE");
        response.setTotalCostMs(128L);
        response.setOriginalDecisionId(50000L);
        RemoteRiskDisposition disposition = new RemoteRiskDisposition();
        disposition.setCode("REDUCE_LIMIT");
        disposition.setTarget("LOAN");
        disposition.setPriority(20);
        disposition.setReasonCode("HIGH_DEBT_RATIO");
        disposition.setRequiredVerifications(List.of("FACE_MATCH"));
        disposition.getParameters().put("limitRatio", new BigDecimal("0.5000"));
        response.getDispositions().add(disposition);
        RemoteRiskSuggestion suggestion = new RemoteRiskSuggestion();
        suggestion.setAmount(new BigDecimal("25000.00"));
        suggestion.setCurrency("MXN");
        suggestion.setTerm(12);
        suggestion.setRate(new BigDecimal("0.156000"));
        suggestion.setDownPaymentRate(new BigDecimal("0.200000"));
        suggestion.setEarliestDisburseTime(LocalDateTime.of(2026, 12, 16, 9, 0));
        response.setSuggestion(suggestion);
        response.getExtensions().put("manualReview", false);

        String json = MAPPER.writeValueAsString(response);
        RemoteRiskDecisionVo actual = MAPPER.readValue(json, RemoteRiskDecisionVo.class);

        assertEquals(response, actual);
        assertTrue(actual.getFinalFlag());
        assertEquals(new BigDecimal("685.50"), actual.getRiskScore());
        assertEquals(new BigDecimal("12.345"), actual.getFraudScore());
        assertEquals(new BigDecimal("50000.00"), actual.getSuggestAmount());
        assertEquals(new BigDecimal("0.123456"), actual.getSuggestRate());
        assertEquals(versions, actual.getVersions());
        assertEquals(50000L, actual.getOriginalDecisionId());
        assertEquals(1, actual.getDispositions().size());
        assertEquals("REDUCE_LIMIT", actual.getDispositions().getFirst().getCode());
        assertEquals(List.of("FACE_MATCH"), actual.getDispositions().getFirst().getRequiredVerifications());
        assertEquals(new BigDecimal("25000.00"), actual.getSuggestion().getAmount());
        assertEquals(12, actual.getSuggestion().getTerm());
        assertEquals(new BigDecimal("0.200000"), actual.getSuggestion().getDownPaymentRate());
        assertEquals(false, actual.getExtensions().get("manualReview"));
        assertEquals(new BigDecimal("50000.00"), MAPPER.readTree(json).get("suggestAmount").decimalValue());
    }

    /**
     * 验证事件及逐项接收回执的事件时间、重复标记和扩展字段可以完整往返。
     */
    @Test
    @DisplayName("风险事件与接收回执可序列化往返")
    void shouldRoundTripEventAndReceipt() {
        LocalDateTime occurredAt = LocalDateTime.of(2026, 12, 15, 11, 30, 45);
        RemoteRiskEventBo event = new RemoteRiskEventBo();
        event.setEventId("EVENT-20261215-0001");
        event.setEventType("REPAYMENT_WRITE_OFF");
        event.setSceneCode("POSTLOAN");
        event.setBizType("LOAN");
        event.setBizId(60001L);
        event.setBizNo("LA60001");
        event.setCreditContractId(40001L);
        event.setLoanContractId(60001L);
        event.setCustomerId(20001L);
        event.setProductId(30001L);
        event.setOccurredAt(occurredAt);
        event.setSchemaVersion("2.0");
        event.setTraceId("TRACE-0001");
        event.getContextSnapshot().put("writeOffAmount", new BigDecimal("999.990"));
        event.getExtensions().put("lateEvent", true);

        RemoteRiskEventReceipt receipt = new RemoteRiskEventReceipt();
        receipt.setEventId(event.getEventId());
        receipt.setStatus("DUPLICATE");
        receipt.setDuplicated(true);
        receipt.setMessage("事件已接收");

        RemoteRiskEventBo actualEvent = MAPPER.readValue(MAPPER.writeValueAsString(event), RemoteRiskEventBo.class);
        RemoteRiskEventReceipt actualReceipt = MAPPER.readValue(MAPPER.writeValueAsString(receipt), RemoteRiskEventReceipt.class);

        assertEquals(event, actualEvent);
        assertEquals(occurredAt, actualEvent.getOccurredAt());
        assertEquals(new BigDecimal("999.990"), actualEvent.getContextSnapshot().get("writeOffAmount"));
        assertEquals(true, actualEvent.getExtensions().get("lateEvent"));
        assertEquals(receipt, actualReceipt);
        assertTrue(actualReceipt.getDuplicated());
    }

    /**
     * 验证旧报文缺少新增属性时使用非最终、非重复和空集合等兼容默认值。
     */
    @Test
    @DisplayName("缺少新增字段时使用兼容默认值")
    void shouldUseCompatibleDefaultsForMissingProperties() {
        RemoteRiskDecisionBo request = MAPPER.readValue("{\"requestId\":\"REQ-OLD\"}", RemoteRiskDecisionBo.class);
        RemoteRiskDecisionVo response = MAPPER.readValue("{\"decisionId\":50001}", RemoteRiskDecisionVo.class);
        RemoteRiskDecisionVersion versions = MAPPER.readValue("{}", RemoteRiskDecisionVersion.class);
        RemoteRiskEventBo event = MAPPER.readValue("{\"eventId\":\"EVENT-OLD\"}", RemoteRiskEventBo.class);
        RemoteRiskEventReceipt receipt = MAPPER.readValue("{\"eventId\":\"EVENT-OLD\"}", RemoteRiskEventReceipt.class);

        assertNotNull(request.getContextSnapshot());
        assertTrue(request.getContextSnapshot().isEmpty());
        assertNotNull(request.getExtensions());
        assertTrue(request.getExtensions().isEmpty());
        assertNull(request.getOriginalDecisionId());
        assertNull(request.getDecisionDomain());
        assertFalse(response.getFinalFlag());
        assertNotNull(response.getReasonCodes());
        assertTrue(response.getReasonCodes().isEmpty());
        assertNotNull(response.getExtensions());
        assertTrue(response.getExtensions().isEmpty());
        assertNull(response.getVersions());
        assertNotNull(response.getDispositions());
        assertTrue(response.getDispositions().isEmpty());
        assertNull(response.getSuggestion());
        assertNull(response.getOriginalDecisionId());
        assertNotNull(versions.getModelVersions());
        assertTrue(versions.getModelVersions().isEmpty());
        assertEquals("1.0", event.getSchemaVersion());
        assertNotNull(event.getContextSnapshot());
        assertNotNull(event.getExtensions());
        assertFalse(receipt.getDuplicated());
    }

}
