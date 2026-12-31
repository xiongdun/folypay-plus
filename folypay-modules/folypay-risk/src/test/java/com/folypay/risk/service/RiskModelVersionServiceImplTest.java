package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.cache.RiskDecisionArtifactCache;
import com.folypay.risk.core.model.ModelValidationGate;
import com.folypay.risk.core.model.OnlineModelArtifact;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskModelVersionBo;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelValidationMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.impl.RiskModelVersionServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("模型版本、独立验证、制品和退役门禁")
class RiskModelVersionServiceImplTest {

    private static final String ARTIFACT = "{\"baseScore\":500}";
    private static final String ARTIFACT_HASH = EncryptUtils.encryptBySha256(ARTIFACT);
    private final RiskModelVersionMapper versionMapper = mock(RiskModelVersionMapper.class);
    private final RiskModelMapper modelMapper = mock(RiskModelMapper.class);
    private final RiskYDefMapper yDefMapper = mock(RiskYDefMapper.class);
    private final RiskModelValidationMapper validationMapper = mock(RiskModelValidationMapper.class);
    private final RiskModelVersionServiceImpl service = new RiskModelVersionServiceImpl(versionMapper, modelMapper,
        yDefMapper, validationMapper, new ModelValidationGate(JsonMapper.builder().build()));
    private RiskModelVersion version;
    private RiskModel model;
    private RiskModelValidation validation;

    @BeforeEach
    void setUp() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
        version = approvedVersion();
        model = model();
        validation = completeValidation();
        when(versionMapper.selectById(1L)).thenReturn(version);
        when(modelMapper.selectById(10L)).thenReturn(model);
        when(validationMapper.selectList(any())).thenReturn(List.of(validation));
    }

    @Test
    @DisplayName("模型版本登记固定变量集、Y定义、制品URI和真实SHA-256")
    void shouldRegisterVersionWithImmutableArtifactMetadata() {
        RiskYDef yDef = new RiskYDef();
        yDef.setYDefId(30L);
        yDef.setYStatus("PUBLISHED");
        when(yDefMapper.selectById(30L)).thenReturn(yDef);
        when(versionMapper.insert(any(RiskModelVersion.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskModelVersion.class).setModelVersionId(2L);
            return 1;
        });
        RiskModelVersionBo bo = new RiskModelVersionBo();
        bo.setModelId(10L);
        bo.setVersionNo("V2");
        bo.setAlgorithmType("SCORECARD");
        bo.setVariableSetId(20L);
        bo.setVariableSetVersion("VS2");
        bo.setYDefId(30L);
        bo.setArtifactType("SCORECARD_JSON");
        bo.setArtifactUri("memory://model/fraud/v2");
        bo.setArtifactHash(ARTIFACT_HASH);
        bo.setEngineVersion("ENGINE-1");
        bo.setConfigJson(ARTIFACT);
        bo.setDeveloperId(7L);
        bo.setTrainingStartTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        bo.setTrainingEndTime(LocalDateTime.of(2026, 2, 1, 0, 0));
        bo.setTrainingSampleCount(1000L);

        var registered = service.createNewVersion(bo);

        assertAll(
            () -> assertEquals(2L, registered.getModelVersionId()),
            () -> assertEquals("DRAFT", registered.getVersionStatus()),
            () -> assertEquals("PENDING", registered.getApprovalStatus()),
            () -> assertEquals(ARTIFACT_HASH, registered.getArtifactHash()),
            () -> assertEquals(ARTIFACT.getBytes(java.nio.charset.StandardCharsets.UTF_8).length, registered.getArtifactSize()),
            () -> assertEquals(20L, registered.getVariableSetId()),
            () -> assertEquals(30L, registered.getYDefId())
        );
    }

    @Test
    @DisplayName("未批准版本不得在线加载，且无需读取验证记录")
    void shouldRejectUnapprovedOnlineLoad() {
        version.setVersionStatus("DRAFT");
        version.setApprovalStatus("PENDING");
        version.setApprovedBy(null);
        version.setApprovedTime(null);

        ServiceException exception = assertThrows(ServiceException.class, () -> service.loadOnline(1L, ARTIFACT));

        assertTrue(exception.getMessage().contains("未批准"));
        verify(validationMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("在线加载前发现制品篡改并产生安全告警")
    void shouldRejectTamperedArtifact() {
        ServiceException exception = assertThrows(ServiceException.class,
            () -> service.loadOnline(1L, ARTIFACT.replace("500", "501")));

        assertAll(
            () -> assertTrue(exception.getMessage().contains("安全告警")),
            () -> assertTrue(exception.getMessage().contains("哈希不匹配"))
        );
    }

    @Test
    @DisplayName("完整独立验证绑定制品后可批准、部署和加载")
    void shouldApproveDeployAndLoadCompleteValidation() {
        version.setVersionStatus("DRAFT");
        version.setApprovalStatus("PENDING");
        version.setApprovedBy(null);
        version.setApprovedTime(null);
        when(versionMapper.updateById(any(RiskModelVersion.class))).thenReturn(1);
        when(modelMapper.updateById(any(RiskModel.class))).thenReturn(1);

        service.approve(1L, 99L, "验证及制品门禁通过", ARTIFACT);
        service.deploy(1L);
        OnlineModelArtifact loaded = service.loadOnline(1L);

        assertAll(
            () -> assertEquals("APPROVED", version.getApprovalStatus()),
            () -> assertEquals(99L, version.getApprovedBy()),
            () -> assertEquals("DEPLOYED", version.getVersionStatus()),
            () -> assertEquals(1L, model.getChampionVersionId()),
            () -> assertEquals("FRAUD", loaded.metadata().modelCode()),
            () -> assertEquals("V1", loaded.metadata().modelVersion()),
            () -> assertEquals(ARTIFACT_HASH, loaded.metadata().artifactHash()),
            () -> assertEquals(ARTIFACT, loaded.artifactContent())
        );
    }

    @Test
    @DisplayName("验证不完整时批准被阻止")
    void shouldRejectIncompleteValidation() {
        validation.setValidationStatus("INCOMPLETE");
        version.setVersionStatus("DRAFT");

        ServiceException exception = assertThrows(ServiceException.class,
            () -> service.approve(1L, 99L, "尝试批准", ARTIFACT));

        assertTrue(exception.getMessage().contains("独立验证"));
        verify(versionMapper, never()).updateById(any(RiskModelVersion.class));
    }

    @Test
    @DisplayName("验证人与开发人员相同即独立性不足，禁止批准")
    void shouldRejectNonIndependentValidation() {
        validation.setValidatorId(7L);
        validation.setIndependentFlag("N");
        version.setVersionStatus("DRAFT");

        ServiceException exception = assertThrows(ServiceException.class,
            () -> service.approve(1L, 99L, "尝试批准", ARTIFACT));

        assertTrue(exception.getMessage().contains("验证人与开发负责人必须不同"));
        verify(versionMapper, never()).updateById(any(RiskModelVersion.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"OOT", "AUC", "KS", "PSI", "CALIBRATION", "EXPLAINABILITY", "FAIRNESS"})
    @DisplayName("OOT及各项数值和状态门禁逐项生效")
    void shouldEnforceEveryValidationGate(String gate) {
        switch (gate) {
            case "OOT" -> validation.setOotStatus("FAILED");
            case "AUC" -> validation.setMetricsJson(validation.getMetricsJson().replace("\"auc\":0.82", "\"auc\":0.60"));
            case "KS" -> {
                validation.setMetricsJson(validation.getMetricsJson().replace("\"ks\":0.42", "\"ks\":0.10"));
                validation.setDiscriminationMetric(new BigDecimal("0.10"));
            }
            case "PSI" -> {
                validation.setMetricsJson(validation.getMetricsJson().replace("\"psi\":0.05", "\"psi\":0.20"));
                validation.setStabilityMetric(new BigDecimal("0.20"));
            }
            case "CALIBRATION" -> {
                validation.setMetricsJson(validation.getMetricsJson().replace("\"calibrationError\":0.02",
                    "\"calibrationError\":0.20"));
                validation.setCalibrationMetric(new BigDecimal("0.20"));
            }
            case "EXPLAINABILITY" -> validation.setExplainabilityStatus("FAILED");
            case "FAIRNESS" -> validation.setFairnessStatus("NOT_RUN");
            default -> throw new IllegalArgumentException(gate);
        }
        version.setVersionStatus("DRAFT");

        assertThrows(ServiceException.class, () -> service.approve(1L, 99L, "尝试批准", ARTIFACT));
        verify(versionMapper, never()).updateById(any(RiskModelVersion.class));
    }

    @Test
    @DisplayName("最新验证失败时不得借用同一制品较早的通过记录批准")
    void shouldNotUseOldPassedValidationAfterLatestFailure() {
        RiskModelValidation latestFailure = completeValidation();
        latestFailure.setValidationId(101L);
        latestFailure.setValidationStatus("FAILED");
        when(validationMapper.selectList(any())).thenReturn(List.of(validation, latestFailure));
        version.setVersionStatus("DRAFT");

        ServiceException exception = assertThrows(ServiceException.class,
            () -> service.approve(1L, 99L, "尝试批准", ARTIFACT));

        assertTrue(exception.getMessage().contains("最新独立验证"));
        verify(versionMapper, never()).updateById(any(RiskModelVersion.class));
    }

    @Test
    @DisplayName("退役必须有授权人和原因，退役后在线加载停止但版本和制品字段保留")
    void shouldRetireWithoutDeletingHistoricalArtifact() {
        version.setVersionStatus("DEPLOYED");
        model.setChampionVersionId(1L);
        when(versionMapper.updateById(any(RiskModelVersion.class))).thenReturn(1);
        when(modelMapper.updateById(any(RiskModel.class))).thenReturn(1);
        RiskDecisionArtifactCache cache = mock(RiskDecisionArtifactCache.class);
        ReflectionTestUtils.setField(service, "decisionArtifactCache", cache);

        assertThrows(ServiceException.class, () -> service.retire(1L, null, "漂移评估"));
        service.retire(1L, 88L, "PSI持续越界，批准退役");

        assertAll(
            () -> assertEquals("RETIRED", version.getVersionStatus()),
            () -> assertEquals(88L, version.getUpdateBy()),
            () -> assertNotNull(version.getRetiredTime()),
            () -> assertEquals(ARTIFACT, version.getConfigJson()),
            () -> assertEquals(ARTIFACT_HASH, version.getArtifactHash()),
            () -> assertEquals("RETIRED", model.getModelStatus()),
            () -> assertThrows(ServiceException.class, () -> service.loadOnline(1L, ARTIFACT)),
            () -> assertThrows(ServiceException.class, () -> service.deleteWithValidByIds(List.of(1L), true))
        );
        verify(cache).advanceEpoch("model-retired:1");
    }

    private RiskModelVersion approvedVersion() {
        RiskModelVersion value = new RiskModelVersion();
        value.setModelVersionId(1L);
        value.setModelId(10L);
        value.setVersionNo("V1");
        value.setVersionStatus("APPROVED");
        value.setAlgorithmType("SCORECARD");
        value.setVariableSetId(20L);
        value.setVariableSetVersion("VS1");
        value.setYDefId(30L);
        value.setArtifactType("SCORECARD_JSON");
        value.setArtifactUri("memory://model/fraud/v1");
        value.setArtifactHash(ARTIFACT_HASH);
        value.setEngineVersion("ENGINE-1");
        value.setConfigJson(ARTIFACT);
        value.setDeveloperId(7L);
        value.setTrainingStartTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        value.setTrainingEndTime(LocalDateTime.of(2026, 2, 1, 0, 0));
        value.setTrainingSampleCount(1000L);
        value.setApprovalStatus("APPROVED");
        value.setApprovedBy(99L);
        value.setApprovedTime(LocalDateTime.of(2026, 4, 1, 0, 0));
        return value;
    }

    private RiskModel model() {
        RiskModel value = new RiskModel();
        value.setModelId(10L);
        value.setModelCode("FRAUD");
        value.setAlgorithmType("SCORECARD");
        value.setModelStatus("DEPLOYED");
        value.setChampionVersionId(1L);
        value.setCurrentVersion("V1");
        return value;
    }

    private RiskModelValidation completeValidation() {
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
