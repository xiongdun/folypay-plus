package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.model.ModelValidationGate;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.bo.RiskModelFairnessEvidenceBo;
import com.folypay.risk.mapper.RiskDecisionModelMapper;
import com.folypay.risk.mapper.RiskModelValidationMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("模型解释与公平性证据：贡献方向、主要变量、脱敏、公平性保存查询与上线门禁")
class ModelExplanationAndFairnessTest {

    private static final String ARTIFACT_HASH = "a".repeat(64);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final RiskDecisionModelMapper decisionModelMapper = mock(RiskDecisionModelMapper.class);
    private final ModelExplanationService explanationService = new ModelExplanationService(decisionModelMapper,
        jsonMapper);

    @Test
    @DisplayName("单笔解释返回多模型独立贡献、方向、原因码与主要影响变量，敏感变量按权限脱敏")
    void shouldExplainContributionsWithSensitiveMasking() {
        when(decisionModelMapper.selectByDecisionId(900L)).thenReturn(List.of(
            evidence(1L, "FRAUD", 11L, "V1", "mlv1", "FRAUD_DEVICE,PHONE_HIGH",
                "[{\"variableCode\":\"phoneNumber\",\"binCode\":\"PHONE_RISK\",\"contribution\":20,"
                    + "\"weight\":0.5,\"reasonCode\":\"PHONE_HIGH\",\"missing\":false},"
                    + "{\"variableCode\":\"income\",\"binCode\":\"LOW\",\"contribution\":-10,"
                    + "\"weight\":-0.5,\"reasonCode\":\"INCOME_LOW\",\"missing\":false},"
                    + "{\"variableCode\":\"age\",\"binCode\":\"YOUNG\",\"contribution\":5,"
                    + "\"weight\":0.25,\"reasonCode\":\"AGE_RISK\",\"missing\":false},"
                    + "{\"variableCode\":\"address\",\"binCode\":\"MISSING\",\"contribution\":-5,"
                    + "\"weight\":-0.25,\"reasonCode\":\"ADDR_RISK\",\"missing\":true}]"),
            evidence(2L, "APP_SCORE", 12L, "V2", "pmmlv2", "INCOME_LOW",
                "[{\"variableCode\":\"income\",\"binCode\":\"LOW\",\"contribution\":-10,"
                    + "\"weight\":-0.5,\"reasonCode\":\"INCOME_LOW\",\"missing\":false}]")));

        ModelExplanation masked = explanationService.explain(900L, false, 3);
        ModelExplanation plain = explanationService.explain(900L, true, 5);

        ModelEvidenceExplanation first = masked.models().getFirst();
        assertAll(
            () -> assertEquals(900L, masked.decisionId()),
            () -> assertEquals(2, masked.models().size()),
            () -> assertEquals("FRAUD", first.modelCode()),
            () -> assertEquals("mlv1", first.serviceVersion()),
            () -> assertEquals("HIGH", first.grade()),
            () -> assertEquals(List.of("FRAUD_DEVICE", "PHONE_HIGH"), first.reasonCodes()),
            () -> assertEquals(4, first.contributions().size()),
            () -> assertTrue(first.contributions().getFirst().sensitiveMasked()),
            () -> assertFalse(first.contributions().getFirst().variableCode().contains("phone")),
            () -> assertEquals("POSITIVE", first.contributions().getFirst().direction()),
            () -> assertEquals("NEGATIVE", first.contributions().get(1).direction()),
            () -> assertEquals("income", first.contributions().get(1).variableCode()),
            () -> assertTrue(first.contributions().get(3).missing()),
            () -> assertEquals(1, first.missingContributionCount()),
            () -> assertEquals(3, first.topInfluentialVariables().size()),
            () -> assertFalse(first.topInfluentialVariables().getFirst().contains("phone")),
            () -> assertEquals("income", first.topInfluentialVariables().get(1)),
            () -> assertEquals("pmmlv2", masked.models().get(1).serviceVersion()),
            () -> assertEquals("phoneNumber", plain.models().getFirst().contributions().getFirst().variableCode()),
            () -> assertEquals("phoneNumber", plain.models().getFirst().topInfluentialVariables().getFirst()),
            () -> assertThrows(ServiceException.class, () -> explanationService.explain(null, false)),
            () -> assertThrows(ServiceException.class, () -> explanationService.explain(999L, false))
        );
    }

    @Test
    @DisplayName("保存公平性证据绑定制品与报告，支持查询并保留通过/未通过结论")
    void shouldSaveAndQueryFairnessEvidence() {
        RiskModelVersionMapper versionMapper = mock(RiskModelVersionMapper.class);
        RiskModelValidationMapper validationMapper = mock(RiskModelValidationMapper.class);
        ModelFairnessEvidenceService service = new ModelFairnessEvidenceService(versionMapper, validationMapper,
            jsonMapper);
        RiskModelVersion version = draftVersion();
        when(versionMapper.selectById(1L)).thenReturn(version);
        when(validationMapper.insert(any(RiskModelValidation.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskModelValidation.class).setValidationId(500L);
            return 1;
        });
        RiskModelFairnessEvidenceBo bo = fairnessBo(new BigDecimal("0.03"), new BigDecimal("0.05"));

        ModelFairnessEvidence saved = service.save(bo);

        ArgumentCaptor<RiskModelValidation> captor = ArgumentCaptor.forClass(RiskModelValidation.class);
        verify(validationMapper).insert(captor.capture());
        RiskModelValidation record = captor.getValue();
        when(validationMapper.selectFairnessByVersionId(1L)).thenReturn(List.of(record));
        List<ModelFairnessEvidence> history = service.query(1L);

        assertAll(
            () -> assertTrue(saved.passed()),
            () -> assertEquals("PASSED", saved.fairnessStatus()),
            () -> assertTrue(saved.conclusion().contains("通过")),
            () -> assertEquals("FAIRNESS", record.getValidationType()),
            () -> assertEquals("PASSED", record.getFairnessStatus()),
            () -> assertEquals("Y", record.getIndependentFlag()),
            () -> assertEquals(1L, record.getModelVersionId()),
            () -> assertTrue(record.getMetricsJson().contains("FEMALE")),
            () -> assertTrue(record.getMetricsJson().contains(ARTIFACT_HASH)),
            () -> assertEquals(1, history.size()),
            () -> assertEquals("gender", history.getFirst().protectedAttribute()),
            () -> assertEquals(0, new BigDecimal("0.03").compareTo(history.getFirst().fairnessGap())),
            () -> assertTrue(history.getFirst().passed()),

            () -> assertFalse(service.save(fairnessBo(new BigDecimal("0.12"), new BigDecimal("0.05"))).passed()),
            () -> assertThrows(ServiceException.class, () -> service.save(badGroupsFairnessBo())),
            () -> assertThrows(ServiceException.class, () -> service.query(null))
        );
    }

    @Test
    @DisplayName("未通过公平性门禁的模型版本阻止批准与上线，通过后可正常发布")
    void shouldBlockPublishWhenFairnessEvidenceFailed() {
        ModelValidationGate gate = new ModelValidationGate(jsonMapper);
        RiskModelVersion version = draftVersion();
        version.setVersionStatus("APPROVED");
        RiskModelValidation independent = passingIndependentValidation();
        RiskModelValidation failedFairness = fairnessRecord("FAILED", "{\"artifactHash\":\"" + ARTIFACT_HASH
            + "\",\"fairnessGap\":0.12,\"maxFairnessGap\":0.05}");
        RiskModelValidation passedFairness = fairnessRecord("PASSED", "{\"artifactHash\":\"" + ARTIFACT_HASH
            + "\",\"fairnessGap\":0.03,\"maxFairnessGap\":0.05}");

        ServiceException blocked = assertThrows(ServiceException.class,
            () -> gate.assertPublishable(version, List.of(independent, failedFairness)));
        RiskModelValidation published = gate.assertPublishable(version, List.of(independent, passedFairness));

        assertAll(
            () -> assertTrue(blocked.getMessage().contains("公平性")),
            () -> assertEquals(independent, published)
        );
    }

    private RiskDecisionModel evidence(Long id, String code, Long versionId, String version, String serviceVersion,
                                       String reasonCode, String contributionJson) {
        RiskDecisionModel evidence = new RiskDecisionModel();
        evidence.setDecisionModelId(id);
        evidence.setDecisionId(900L);
        evidence.setModelId(100L + id);
        evidence.setModelVersionId(versionId);
        evidence.setModelCode(code);
        evidence.setModelVersion(version);
        evidence.setArtifactHash(ARTIFACT_HASH);
        evidence.setEngineVersion("ENGINE-1");
        evidence.setOutputData("{\"serviceVersion\":\"" + serviceVersion + "\",\"score\":0.8}");
        evidence.setScore(new BigDecimal("0.82"));
        evidence.setRiskLevel("HIGH");
        evidence.setReasonCode(reasonCode);
        evidence.setContributionJson(contributionJson);
        evidence.setModelStatus("SUCCESS");
        evidence.setCostTime(12L);
        return evidence;
    }

    private RiskModelVersion draftVersion() {
        RiskModelVersion version = new RiskModelVersion();
        version.setModelVersionId(1L);
        version.setModelId(10L);
        version.setVersionNo("V1");
        version.setVersionStatus("DRAFT");
        version.setArtifactHash(ARTIFACT_HASH);
        version.setDeveloperId(7L);
        version.setTrainingStartTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        version.setTrainingEndTime(LocalDateTime.of(2026, 2, 1, 0, 0));
        version.setTrainingSampleCount(1000L);
        return version;
    }

    private RiskModelFairnessEvidenceBo fairnessBo(BigDecimal gap, BigDecimal maxGap) {
        RiskModelFairnessEvidenceBo bo = new RiskModelFairnessEvidenceBo();
        bo.setModelVersionId(1L);
        bo.setValidationNo("FAIR-001");
        bo.setValidatorId(8L);
        bo.setProtectedAttribute("gender");
        bo.setGroupsJson("[{\"group\":\"FEMALE\",\"sampleCount\":500,\"approvalRate\":0.62,\"badRate\":0.11},"
            + "{\"group\":\"MALE\",\"sampleCount\":500,\"approvalRate\":0.60,\"badRate\":0.12}]");
        bo.setFairnessGap(gap);
        bo.setMaxFairnessGap(maxGap);
        bo.setReportUri("memory://fairness/FAIR-001");
        bo.setReportHash("c".repeat(64));
        return bo;
    }

    private RiskModelFairnessEvidenceBo badGroupsFairnessBo() {
        RiskModelFairnessEvidenceBo bo = fairnessBo(new BigDecimal("0.03"), new BigDecimal("0.05"));
        bo.setGroupsJson("[{\"group\":\"FEMALE\"}]");
        return bo;
    }

    private RiskModelValidation fairnessRecord(String status, String metricsJson) {
        RiskModelValidation validation = new RiskModelValidation();
        validation.setValidationId(501L);
        validation.setValidationNo("FAIR-001");
        validation.setModelVersionId(1L);
        validation.setValidationType("FAIRNESS");
        validation.setValidatorId(8L);
        validation.setDeveloperId(7L);
        validation.setFairnessStatus(status);
        validation.setValidationStatus(status);
        validation.setMetricsJson(metricsJson);
        validation.setReportUri("memory://fairness/FAIR-001");
        validation.setReportHash("c".repeat(64));
        validation.setConclusion(status);
        validation.setValidatedTime(LocalDateTime.of(2026, 4, 2, 0, 0));
        return validation;
    }

    private RiskModelValidation passingIndependentValidation() {
        RiskModelValidation value = new RiskModelValidation();
        value.setValidationId(100L);
        value.setValidationNo("VAL-V1-001");
        value.setModelVersionId(1L);
        value.setValidationType("INDEPENDENT");
        value.setValidatorId(8L);
        value.setDeveloperId(7L);
        value.setIndependentFlag("Y");
        value.setSampleCount(500L);
        value.setSampleStartTime(LocalDateTime.of(2026, 3, 1, 0, 0));
        value.setSampleEndTime(LocalDateTime.of(2026, 4, 1, 0, 0));
        value.setOotFlag("Y");
        value.setDiscriminationMetric(new BigDecimal("0.42"));
        value.setStabilityMetric(new BigDecimal("0.05"));
        value.setCalibrationMetric(new BigDecimal("0.02"));
        value.setOotStatus("PASSED");
        value.setDiscriminationStatus("PASSED");
        value.setStabilityStatus("PASSED");
        value.setCalibrationStatus("PASSED");
        value.setExplainabilityStatus("PASSED");
        value.setFairnessStatus("PASSED");
        value.setValidationStatus("PASSED");
        value.setReportUri("memory://validation/VAL-V1-001");
        value.setReportHash("b".repeat(64));
        value.setConclusion("全部独立验证门禁通过");
        value.setValidatedTime(LocalDateTime.of(2026, 4, 2, 0, 0));
        value.setMetricsJson("{\"artifactHash\":\"" + ARTIFACT_HASH + "\","
            + "\"auc\":0.82,\"ks\":0.42,\"psi\":0.05,\"calibrationError\":0.02,"
            + "\"explanationCoverage\":0.96,\"fairnessGap\":0.03,"
            + "\"minAuc\":0.70,\"minKs\":0.20,\"maxPsi\":0.10,\"maxCalibrationError\":0.05,"
            + "\"minExplanationCoverage\":0.90,\"maxFairnessGap\":0.05}");
        return value;
    }
}
