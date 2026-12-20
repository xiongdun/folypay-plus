package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.core.evidence.StoredEvidencePayload;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelExecutor;
import com.folypay.risk.core.model.ModelInvocationCommand;
import com.folypay.risk.core.model.ModelInvocationResult;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.model.OnlineModelArtifact;
import com.folypay.risk.core.model.ScorecardModelExecutor;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("每次模型调用独立留痕")
class ModelInvocationServiceTest {

    private final IRiskModelVersionService versionService = mock(IRiskModelVersionService.class);
    private final RiskDecisionModelMapper decisionModelMapper = mock(RiskDecisionModelMapper.class);
    private final EvidencePayloadStorage payloadStorage = mock(EvidencePayloadStorage.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    @DisplayName("同一决策的两个模型分别保存版本、输入、输出、制品、耗时和状态")
    void shouldPersistIndependentEvidenceForMultipleModels() {
        String firstArtifact = artifact("FAIL");
        String secondArtifact = artifact("USE_SCORE");
        when(versionService.loadOnline(1L)).thenReturn(online(1L, 11L, "FRAUD", "V1", firstArtifact));
        when(versionService.loadOnline(2L)).thenReturn(online(2L, 12L, "APPLICATION", "V3", secondArtifact));
        when(payloadStorage.store(any(), any(), any(), any())).thenAnswer(invocation -> {
            String input = invocation.getArgument(3);
            return new StoredEvidencePayload("DB", "", EncryptUtils.encryptBySha256(input), "N", input);
        });
        AtomicLong ids = new AtomicLong(1000);
        when(decisionModelMapper.insert(any(RiskDecisionModel.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskDecisionModel.class).setDecisionModelId(ids.incrementAndGet());
            return 1;
        });
        ModelInvocationService service = service(firstArtifact, secondArtifact);

        ModelInvocationResult first = service.execute(new ModelInvocationCommand(900L, 90L, 1, 1, 1L,
            Map.of("amount", new BigDecimal("10"))));
        ModelInvocationResult second = service.execute(new ModelInvocationCommand(900L, 91L, 1, 2, 2L,
            Map.of("amount", new BigDecimal("20"))));
        ArgumentCaptor<RiskDecisionModel> captor = ArgumentCaptor.forClass(RiskDecisionModel.class);
        verify(decisionModelMapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        List<RiskDecisionModel> evidence = captor.getAllValues();

        assertAll(
            () -> assertEquals(List.of("FRAUD", "APPLICATION"), evidence.stream().map(RiskDecisionModel::getModelCode).toList()),
            () -> assertEquals(List.of("V1", "V3"), evidence.stream().map(RiskDecisionModel::getModelVersion).toList()),
            () -> assertEquals(List.of(1, 2), evidence.stream().map(RiskDecisionModel::getCallSeq).toList()),
            () -> assertNotEquals(evidence.get(0).getDecisionModelId(), evidence.get(1).getDecisionModelId()),
            () -> assertNotEquals(evidence.get(0).getArtifactHash(), evidence.get(1).getArtifactHash()),
            () -> assertNotEquals(evidence.get(0).getInputHash(), evidence.get(1).getInputHash()),
            () -> assertTrue(evidence.get(0).getInputSummary().contains("10")),
            () -> assertTrue(evidence.get(1).getInputSummary().contains("20")),
            () -> assertTrue(evidence.get(0).getOutputData().contains("score")),
            () -> assertTrue(evidence.get(1).getOutputData().contains("score")),
            () -> assertEquals(0, new BigDecimal("100.00").compareTo(first.executionResult().score())),
            () -> assertEquals(0, new BigDecimal("200.00").compareTo(second.executionResult().score())),
            () -> assertNotNull(evidence.get(0).getCostTime()),
            () -> assertNotNull(evidence.get(1).getStartTime()),
            () -> assertNotNull(evidence.get(1).getEndTime()),
            () -> assertEquals(List.of("SUCCESS", "SUCCESS"), evidence.stream().map(RiskDecisionModel::getModelStatus).toList())
        );
    }

    @Test
    @DisplayName("执行失败也保存该次独立FAIL证据后向上抛出")
    void shouldPersistFailedInvocation() {
        String content = artifact("FAIL");
        when(versionService.loadOnline(1L)).thenReturn(online(1L, 11L, "FRAUD", "V1", content));
        when(payloadStorage.store(any(), any(), any(), any())).thenAnswer(invocation -> {
            String input = invocation.getArgument(3);
            return new StoredEvidencePayload("DB", "", EncryptUtils.encryptBySha256(input), "N", input);
        });
        when(decisionModelMapper.insert(any(RiskDecisionModel.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskDecisionModel.class).setDecisionModelId(2000L);
            return 1;
        });
        ModelInvocationService service = service(content);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.execute(
            new ModelInvocationCommand(901L, 92L, 1, 1, 1L, Map.of())));
        ArgumentCaptor<RiskDecisionModel> captor = ArgumentCaptor.forClass(RiskDecisionModel.class);
        verify(decisionModelMapper).insert(captor.capture());

        assertAll(
            () -> assertTrue(exception.getMessage().contains("已独立保存失败证据")),
            () -> assertEquals("FAIL", captor.getValue().getModelStatus()),
            () -> assertEquals("FRAUD", captor.getValue().getModelCode()),
            () -> assertTrue(captor.getValue().getErrorMsg().contains("FAIL")),
            () -> assertNotNull(captor.getValue().getInputHash()),
            () -> assertNotNull(captor.getValue().getCostTime())
        );
    }

    @Test
    @DisplayName("超过节点时间预算保存真实TIMEOUT失败而非成功记录")
    void shouldPersistFailedEvidenceWhenModelTimesOut() {
        String content = "{}";
        ModelMetadata metadata = new ModelMetadata("SLOW", "SLOW", "V1", "VARIABLES", "VS1",
            EncryptUtils.encryptBySha256(content), true);
        when(versionService.loadOnline(9L)).thenReturn(new OnlineModelArtifact(90L, 9L, "memory://slow",
            "ENGINE-1", content, metadata));
        when(payloadStorage.store(any(), any(), any(), any())).thenAnswer(invocation -> {
            String input = invocation.getArgument(3);
            return new StoredEvidencePayload("DB", "", EncryptUtils.encryptBySha256(input), "N", input);
        });
        when(decisionModelMapper.insert(any(RiskDecisionModel.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskDecisionModel.class).setDecisionModelId(3000L);
            return 1;
        });
        ModelExecutor slow = new ModelExecutor() {
            @Override
            public String supportedModelType() {
                return "SLOW";
            }

            @Override
            public ModelExecutionResult execute(com.folypay.risk.core.model.ModelExecutionRequest request) {
                try {
                    Thread.sleep(200);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(exception);
                }
                return new ModelExecutionResult(request.metadata(), BigDecimal.ONE, "LOW", List.of(), List.of());
            }
        };
        ModelInvocationService service = new ModelInvocationService(versionService, decisionModelMapper,
            payloadStorage, jsonMapper, List.of(slow));

        ServiceException exception = assertThrows(ServiceException.class, () -> service.execute(
            new ModelInvocationCommand(902L, 93L, 1, 1, 9L, Map.of(), 10L)));
        ArgumentCaptor<RiskDecisionModel> captor = ArgumentCaptor.forClass(RiskDecisionModel.class);
        verify(decisionModelMapper).insert(captor.capture());

        assertAll(
            () -> assertEquals("FAIL", captor.getValue().getModelStatus()),
            () -> assertTrue(captor.getValue().getErrorMsg().contains("时间预算")),
            () -> assertTrue(hasTimeoutCause(exception))
        );
    }

    private boolean hasTimeoutCause(Throwable exception) {
        Throwable current = exception;
        while (current != null) {
            if (current instanceof java.util.concurrent.TimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private ModelInvocationService service(String... artifacts) {
        return new ModelInvocationService(versionService, decisionModelMapper, payloadStorage, jsonMapper,
            List.of(new ScorecardModelExecutor(jsonMapper)));
    }

    private OnlineModelArtifact online(Long versionId, Long modelId, String code, String version, String content) {
        ModelMetadata metadata = new ModelMetadata(code, "SCORECARD", version, "VARIABLES", "VS1",
            EncryptUtils.encryptBySha256(content), true);
        return new OnlineModelArtifact(modelId, versionId, "memory://models/" + code + "/" + version,
            "ENGINE-1", content, metadata);
    }

    private String artifact(String missingAction) {
        int base = "FAIL".equals(missingAction) ? 100 : 200;
        String missing = "FAIL".equals(missingAction) ? "{\"action\":\"FAIL\"}"
            : "{\"action\":\"USE_SCORE\",\"score\":0,\"reasonCode\":\"MISSING\"}";
        return "{\"baseScore\":" + base + ",\"scale\":2,\"roundingMode\":\"HALF_UP\","
            + "\"variables\":[{\"code\":\"amount\",\"weight\":1,\"missing\":" + missing + ","
            + "\"bins\":[{\"code\":\"ALL\",\"lower\":0,\"upper\":1000,\"score\":0,\"reasonCode\":\"SCORED\"}]}],"
            + "\"grades\":[{\"grade\":\"LOW\",\"lower\":0,\"upper\":1000}]}";
    }
}
