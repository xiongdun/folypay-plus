package com.folypay.risk.service;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.core.evidence.StoredEvidencePayload;
import com.folypay.risk.core.model.ModelContribution;
import com.folypay.risk.core.model.ModelExecutionRequest;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelExecutor;
import com.folypay.risk.core.model.ModelInvocationCommand;
import com.folypay.risk.core.model.ModelInvocationResult;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.model.OnlineModelArtifact;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("多模型独立证据保存输出、等级、原因码、贡献与服务版本")
class ModelInvocationContributionEvidenceTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    @DisplayName("同一次决策调用两个模型时分别保存版本、输出、服务版本与逐项贡献")
    void shouldPersistIndependentContributionsForMultipleModels() {
        IRiskModelVersionService versionService = mock(IRiskModelVersionService.class);
        RiskDecisionModelMapper mapper = mock(RiskDecisionModelMapper.class);
        EvidencePayloadStorage payloadStorage = mock(EvidencePayloadStorage.class);
        String firstArtifact = "{\"service\":\"fraud-v1\"}";
        String secondArtifact = "{\"service\":\"ml-v2\"}";
        when(versionService.loadOnline(1L)).thenReturn(artifact(11L, 1L, "FRAUD_ML", "ML_SERVICE", "V1",
            firstArtifact, "ml-v1",
            new ModelExecutionResult(metadata("FRAUD_ML", "ML_SERVICE", "V1", firstArtifact, "ml-v1"),
                new BigDecimal("0.82"), "HIGH", List.of("FRAUD_DEVICE"),
                List.of(new ModelContribution("deviceAge", "BIN_A", new BigDecimal("10"), new BigDecimal("0.08"),
                    new BigDecimal("0.80"), "FRAUD_DEVICE", false)), "ml-v1")));
        when(versionService.loadOnline(2L)).thenReturn(artifact(12L, 2L, "APP_PMML", "PMML", "V2",
            secondArtifact, "pmml-v2",
            new ModelExecutionResult(metadata("APP_PMML", "PMML", "V2", secondArtifact, "pmml-v2"),
                new BigDecimal("612.50"), "MEDIUM", List.of("INCOME_LOW"),
                List.of(new ModelContribution("income", "LOW", new BigDecimal("20"), new BigDecimal("-0.50"),
                    new BigDecimal("-10.00"), "INCOME_LOW", false)), "pmml-v2")));
        when(payloadStorage.store(any(), any(), any(), any())).thenAnswer(invocation -> {
            String input = invocation.getArgument(3);
            return new StoredEvidencePayload("DB", "", EncryptUtils.encryptBySha256(input), "N", input);
        });
        AtomicLong ids = new AtomicLong(500);
        when(mapper.insert(any(RiskDecisionModel.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskDecisionModel.class).setDecisionModelId(ids.incrementAndGet());
            return 1;
        });
        List<ModelExecutor> executors = List.of(
            passthrough("ML_SERVICE", new BigDecimal("0.82"), "HIGH", List.of("FRAUD_DEVICE"),
                List.of(new ModelContribution("deviceAge", "BIN_A", new BigDecimal("10"), new BigDecimal("0.08"),
                    new BigDecimal("0.80"), "FRAUD_DEVICE", false)), "ml-v1"),
            passthrough("PMML", new BigDecimal("612.50"), "MEDIUM", List.of("INCOME_LOW"),
                List.of(new ModelContribution("income", "LOW", new BigDecimal("20"), new BigDecimal("-0.50"),
                    new BigDecimal("-10.00"), "INCOME_LOW", false)), "pmml-v2"));
        ModelInvocationService service = new ModelInvocationService(versionService, mapper, payloadStorage,
            jsonMapper, executors);

        ModelInvocationResult first = service.execute(new ModelInvocationCommand(900L, 90L, 1, 1, 1L,
            Map.of("amount", new BigDecimal("100"))));
        ModelInvocationResult second = service.execute(new ModelInvocationCommand(900L, 91L, 1, 2, 2L,
            Map.of("amount", new BigDecimal("200"))));
        ArgumentCaptor<RiskDecisionModel> captor = ArgumentCaptor.forClass(RiskDecisionModel.class);
        verify(mapper, times(2)).insert(captor.capture());
        List<RiskDecisionModel> evidence = captor.getAllValues();

        assertAll(
            () -> assertEquals("FRAUD_DEVICE", evidence.get(0).getReasonCode()),
            () -> assertEquals("INCOME_LOW", evidence.get(1).getReasonCode()),
            () -> assertEquals("HIGH", evidence.get(0).getRiskLevel()),
            () -> assertEquals("MEDIUM", evidence.get(1).getRiskLevel()),
            () -> assertTrue(evidence.get(0).getOutputData().contains("ml-v1")),
            () -> assertTrue(evidence.get(1).getOutputData().contains("pmml-v2")),
            () -> assertTrue(evidence.get(0).getContributionJson().contains("deviceAge")),
            () -> assertTrue(evidence.get(1).getContributionJson().contains("income")),
            () -> assertNotEquals(evidence.get(0).getModelVersionId(), evidence.get(1).getModelVersionId()),
            () -> assertNotEquals(evidence.get(0).getContributionJson(), evidence.get(1).getContributionJson()),
            () -> assertEquals("ml-v1", first.executionResult().serviceVersion()),
            () -> assertEquals("pmml-v2", second.executionResult().serviceVersion()),
            () -> assertEquals(0, new BigDecimal("612.50").compareTo(second.executionResult().score()))
        );
    }

    private OnlineModelArtifact artifact(Long modelId, Long versionId, String code, String type, String version,
                                         String artifactContent, String serviceVersion,
                                         ModelExecutionResult ignored) {
        return new OnlineModelArtifact(modelId, versionId, "memory://" + code + "/" + version,
            "ENGINE-1", artifactContent,
            metadata(code, type, version, artifactContent, serviceVersion));
    }

    private ModelMetadata metadata(String code, String type, String version, String artifactContent,
                                   String serviceVersion) {
        return new ModelMetadata(code, type, version, "VS1", "V1",
            EncryptUtils.encryptBySha256(artifactContent), true, serviceVersion);
    }

    private ModelExecutor passthrough(String type, BigDecimal score, String grade, List<String> reasons,
                                      List<ModelContribution> contributions, String serviceVersion) {
        return new ModelExecutor() {
            @Override
            public String supportedModelType() {
                return type;
            }

            @Override
            public ModelExecutionResult execute(ModelExecutionRequest request) {
                return new ModelExecutionResult(request.metadata(), score, grade, reasons, contributions,
                    serviceVersion);
            }
        };
    }
}
