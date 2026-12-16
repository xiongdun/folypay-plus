package com.folypay.risk.dubbo;

import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.controller.RiskDecisionController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 2.7 离线 OpenAPI 注解、错误码、调用示例与真实 DTO 契约测试。 */
class RiskDecisionOpenApiContractTest {

    private final JsonMapper jsonMapper = JsonMapper.builder()
        .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();

    @Test
    void dubboAndManagementOperationsExposeErrorCodesAndExamples() {
        Tag dubboTag = RemoteRiskServiceImpl.class.getAnnotation(Tag.class);
        assertNotNull(dubboTag);
        assertTrue(dubboTag.description().contains("DECISION_TIMEOUT"));
        for (String name : new String[]{"ping", "evaluate", "getDecision", "ingestEventBatch"}) {
            Method method = Arrays.stream(RemoteRiskServiceImpl.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals(name)).findFirst().orElseThrow();
            assertNotNull(method.getAnnotation(Operation.class), name + "缺少OpenAPI注解");
        }
        Operation evaluate = Arrays.stream(RemoteRiskServiceImpl.class.getDeclaredMethods())
            .filter(candidate -> candidate.getName().equals("evaluate")).findFirst().orElseThrow()
            .getAnnotation(Operation.class);
        assertTrue(evaluate.description().contains("REQ-20261216-0001"));
        assertTrue(evaluate.description().contains("getDecision"));

        Tag managementTag = RiskDecisionController.class.getAnnotation(Tag.class);
        assertNotNull(managementTag);
        assertTrue(managementTag.description().contains("DECISION_NOT_FOUND"));
        Operation list = Arrays.stream(RiskDecisionController.class.getDeclaredMethods())
            .filter(candidate -> candidate.getName().equals("list")).findFirst().orElseThrow()
            .getAnnotation(Operation.class);
        assertTrue(list.description().contains("GET /risk/decision/list"));
    }

    @Test
    void examplesDeserializeIntoActualRemoteDtos() {
        RemoteRiskDecisionBo request = jsonMapper.readValue(RiskDecisionOpenApiContract.EVALUATE_REQUEST_EXAMPLE,
            RemoteRiskDecisionBo.class);
        assertEquals("REQ-20261216-0001", request.getRequestId());
        assertEquals("CREDIT", request.getSceneCode());
        assertEquals(1001L, request.getBizId());
        assertEquals(new BigDecimal("12000.00"), request.getContextSnapshot().get("applyAmount"));

        RemoteRiskDecisionVo response = jsonMapper.readValue(RiskDecisionOpenApiContract.EVALUATE_RESPONSE_EXAMPLE,
            RemoteRiskDecisionVo.class);
        assertEquals(5001L, response.getDecisionId());
        assertEquals("SUCCESS", response.getProcessStatus());
        assertTrue(response.getFinalFlag());
        assertEquals("STRATEGY-V1", response.getVersions().getStrategyVersion());
        assertEquals("MODEL-V1", response.getVersions().getModelVersions().get("APPLICATION_SCORE"));

        RemoteRiskEventBo[] events = jsonMapper.readValue(RiskDecisionOpenApiContract.EVENT_BATCH_EXAMPLE,
            RemoteRiskEventBo[].class);
        assertEquals(1, events.length);
        assertEquals("EVENT-20261216-0001", events[0].getEventId());
        assertEquals("OVERDUE", events[0].getEventType());
        assertEquals(7001L, events[0].getLoanContractId());
    }

    @Test
    void errorCodesAreUniqueAndDocumented() {
        Set<String> codes = new HashSet<>();
        for (RiskDecisionErrorCode code : RiskDecisionErrorCode.values()) {
            assertTrue(codes.add(code.name()), "错误码重复:" + code.name());
            assertTrue(RiskDecisionOpenApiContract.ERROR_CODES.contains(code.name()), code.name() + "未写入OpenAPI");
            assertTrue(code.getHttpStatus() >= 400);
            assertNotNull(code.getDescription());
        }
    }
}
