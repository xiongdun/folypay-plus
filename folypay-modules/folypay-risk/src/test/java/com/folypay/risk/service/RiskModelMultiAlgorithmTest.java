package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.model.ModelExecutionRequest;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.model.ModelValidationGate;
import com.folypay.risk.core.model.OnlineModelArtifact;
import com.folypay.risk.core.model.ScorecardModelExecutor;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskModelBo;
import com.folypay.risk.domain.bo.RiskModelVersionBo;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelValidationMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.impl.RiskModelServiceImpl;
import com.folypay.risk.service.impl.RiskModelVersionServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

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

@DisplayName("多算法模型登记、驳回、备用版本与退役制品回放")
class RiskModelMultiAlgorithmTest {

    private static final String SCORECARD_ARTIFACT = """
        {"baseScore":100,"scale":2,"roundingMode":"HALF_UP",
         "variables":[{"code":"baseScore","weight":1,"missing":{"action":"USE_SCORE","score":0,"reasonCode":"MISSING"},
           "bins":[{"code":"ALL","lower":0,"upper":1000,"score":10,"reasonCode":"SCORE"}]}],
         "grades":[{"grade":"LOW","lower":0,"upper":1000}]}
        """;
    private static final String SCORECARD_HASH = EncryptUtils.encryptBySha256(SCORECARD_ARTIFACT);

    private final RiskModelVersionMapper versionMapper = mock(RiskModelVersionMapper.class);
    private final RiskModelMapper modelMapper = mock(RiskModelMapper.class);
    private final RiskYDefMapper yDefMapper = mock(RiskYDefMapper.class);
    private final RiskModelValidationMapper validationMapper = mock(RiskModelValidationMapper.class);
    private final RiskModelVersionServiceImpl versionService = new RiskModelVersionServiceImpl(versionMapper,
        modelMapper, yDefMapper, validationMapper, new ModelValidationGate(JsonMapper.builder().build()));
    private final RiskModelServiceImpl modelService = new RiskModelServiceImpl(modelMapper, versionMapper);
    private RiskModel model;
    private RiskModelVersion version;
    private RiskModelValidation validation;

    @BeforeEach
    void setUp() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
        model = model("PMML");
        version = scorableVersion(model, "PMML");
        validation = validation();
        when(modelMapper.selectById(10L)).thenReturn(model);
        when(versionMapper.selectById(1L)).thenReturn(version);
        when(validationMapper.selectList(any())).thenReturn(List.of(validation));
    }

    @Test
    @DisplayName("模型主档登记支持 SCORECARD、PMML 与 ML_SERVICE，未知算法拒绝")
    void shouldRegisterMultipleAlgorithmTypes() {
        when(modelMapper.insert(any(RiskModel.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskModel.class).setModelId(77L);
            return 1;
        });
        RiskModelBo pmml = modelBo("PMML_MODEL", "PMML");
        RiskModelBo ml = modelBo("ML_MODEL", "ML_SERVICE");
        RiskModelBo invalid = modelBo("BAD_MODEL", "XGBOOST");

        assertEquals("PMML", modelService.register(pmml).getAlgorithmType());
        assertEquals("ML_SERVICE", modelService.register(ml).getAlgorithmType());
        assertEquals(77L, pmml.getModelId());
        assertTrue(assertThrows(ServiceException.class, () -> modelService.register(invalid))
            .getMessage().contains("不支持的模型算法类型"));
    }

    @Test
    @DisplayName("PMML 与 ML_SERVICE 版本可登记并在完整验证后批准上线")
    void shouldRegisterApproveAndLoadNonScorecardVersions() {
        RiskYDef yDef = new RiskYDef();
        yDef.setYDefId(30L);
        yDef.setYStatus("PUBLISHED");
        when(yDefMapper.selectById(30L)).thenReturn(yDef);
        when(versionMapper.insert(any(RiskModelVersion.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskModelVersion.class).setModelVersionId(2L);
            return 1;
        });
        model.setAlgorithmType("ML_SERVICE");
        RiskModelVersionBo bo = versionBo("ML_SERVICE");

        var registered = versionService.createNewVersion(bo);

        assertAll(
            () -> assertEquals(2L, registered.getModelVersionId()),
            () -> assertEquals("ML_SERVICE", registered.getAlgorithmType()),
            () -> assertEquals("DRAFT", registered.getVersionStatus())
        );
        model.setAlgorithmType("PMML");
        version.setAlgorithmType("PMML");
        version.setVersionStatus("DRAFT");
        version.setApprovalStatus("PENDING");
        version.setApprovedBy(null);
        version.setApprovedTime(null);
        when(versionMapper.updateById(any(RiskModelVersion.class))).thenReturn(1);
        when(modelMapper.updateById(any(RiskModel.class))).thenReturn(1);
        versionService.approve(1L, 99L, "PMML验证通过", SCORECARD_ARTIFACT);
        OnlineModelArtifact loaded = versionService.loadOnline(1L, SCORECARD_ARTIFACT);
        assertEquals("PMML", loaded.metadata().modelType());
    }

    @Test
    @DisplayName("驳回待审批版本后保留审批人、原因与时间，且不可在线加载或直接批准")
    void shouldRejectVersionWithTrace() {
        version.setVersionStatus("DRAFT");
        version.setApprovalStatus("PENDING");
        when(versionMapper.updateById(any(RiskModelVersion.class))).thenReturn(1);

        versionService.reject(1L, 99L, "OOT稳定性未通过");

        assertAll(
            () -> assertEquals("REJECTED", version.getVersionStatus()),
            () -> assertEquals("REJECTED", version.getApprovalStatus()),
            () -> assertEquals(99L, version.getApprovedBy()),
            () -> assertEquals("OOT稳定性未通过", version.getApprovalOpinion()),
            () -> assertNotNull(version.getApprovedTime()),
            () -> assertThrows(ServiceException.class, () -> versionService.loadOnline(1L, SCORECARD_ARTIFACT)),
            () -> assertThrows(ServiceException.class, () -> versionService.approve(1L, 98L, "再次批准",
                SCORECARD_ARTIFACT))
        );
        verify(versionMapper, org.mockito.Mockito.times(1)).updateById(any(RiskModelVersion.class));
    }

    @Test
    @DisplayName("备用版本可加载并在需要时部署回冠军，当前冠军不可直接标记备用")
    void shouldManageStandbyVersion() {
        version.setVersionStatus("APPROVED");
        model.setChampionVersionId(5L);
        when(versionMapper.updateById(any(RiskModelVersion.class))).thenReturn(1);
        when(modelMapper.updateById(any(RiskModel.class))).thenReturn(1);

        versionService.standby(1L, 95L, "冠军备用版本");
        String standbyStatus = version.getVersionStatus();
        Long updateBy = version.getUpdateBy();
        String remark = version.getRemark();
        OnlineModelArtifact loaded = versionService.loadOnline(1L, SCORECARD_ARTIFACT);
        versionService.deploy(1L);

        assertAll(
            () -> assertEquals("STANDBY", standbyStatus),
            () -> assertEquals(95L, updateBy),
            () -> assertTrue(remark.contains("STANDBY by 95")),
            () -> assertEquals("PMML", loaded.metadata().modelType()),
            () -> assertEquals("DEPLOYED", version.getVersionStatus()),
            () -> assertEquals(1L, model.getChampionVersionId())
        );

        RiskModelVersion champion = scorableVersion(model, "PMML");
        champion.setModelVersionId(5L);
        champion.setVersionStatus("APPROVED");
        when(versionMapper.selectById(5L)).thenReturn(champion);
        model.setChampionVersionId(5L);
        assertThrows(ServiceException.class, () -> versionService.standby(5L, 95L, "冠军不可备用"));
    }

    @Test
    @DisplayName("退役后停止在线加载但保留制品与历史版本，历史制品可重放出一致结果")
    void shouldRetainRetiredArtifactForReplay() {
        version.setVersionStatus("DEPLOYED");
        version.setAlgorithmType("SCORECARD");
        model.setAlgorithmType("SCORECARD");
        model.setChampionVersionId(1L);
        when(versionMapper.updateById(any(RiskModelVersion.class))).thenReturn(1);
        when(modelMapper.updateById(any(RiskModel.class))).thenReturn(1);
        ModelMetadata metadata = new ModelMetadata("PMML_MODEL", "SCORECARD", "V1", "20", "VS1", SCORECARD_HASH,
            true, "ENGINE-1");
        ModelExecutionResult before = new ScorecardModelExecutor().execute(
            new ModelExecutionRequest(metadata, SCORECARD_ARTIFACT, Map.of("baseScore", new BigDecimal("700"))));

        versionService.retire(1L, 88L, "策略切换退役");

        ModelExecutionResult replay = new ScorecardModelExecutor().execute(
            new ModelExecutionRequest(metadata, version.getConfigJson(), Map.of("baseScore", new BigDecimal("700"))));
        assertAll(
            () -> assertEquals("RETIRED", version.getVersionStatus()),
            () -> assertEquals(SCORECARD_ARTIFACT, version.getConfigJson()),
            () -> assertEquals(SCORECARD_HASH, version.getArtifactHash()),
            () -> assertThrows(ServiceException.class, () -> versionService.loadOnline(1L, SCORECARD_ARTIFACT)),
            () -> assertEquals(0, before.score().compareTo(replay.score())),
            () -> assertEquals(before.grade(), replay.grade()),
            () -> assertEquals(before.contributions(), replay.contributions())
        );
    }

    private RiskModelBo modelBo(String code, String algorithmType) {
        RiskModelBo bo = new RiskModelBo();
        bo.setModelCode(code);
        bo.setModelName(code);
        bo.setModelPurpose("CREDIT");
        bo.setSceneCode("CREDIT");
        bo.setAlgorithmType(algorithmType);
        return bo;
    }

    private RiskModelVersionBo versionBo(String algorithmType) {
        RiskModelVersionBo bo = new RiskModelVersionBo();
        bo.setModelId(10L);
        bo.setVersionNo("V2");
        bo.setAlgorithmType(algorithmType);
        bo.setVariableSetId(20L);
        bo.setVariableSetVersion("VS1");
        bo.setYDefId(30L);
        bo.setArtifactType("MODEL_CONTRACT");
        bo.setArtifactUri("memory://model/v2");
        bo.setArtifactHash(SCORECARD_HASH);
        bo.setEngineVersion("ENGINE-1");
        bo.setConfigJson(SCORECARD_ARTIFACT);
        bo.setDeveloperId(7L);
        bo.setTrainingStartTime(java.time.LocalDateTime.of(2026, 1, 1, 0, 0));
        bo.setTrainingEndTime(java.time.LocalDateTime.of(2026, 2, 1, 0, 0));
        bo.setTrainingSampleCount(1000L);
        return bo;
    }

    private RiskModel model(String algorithmType) {
        RiskModel value = new RiskModel();
        value.setModelId(10L);
        value.setModelCode("PMML_MODEL");
        value.setAlgorithmType(algorithmType);
        value.setModelStatus("DEPLOYED");
        value.setChampionVersionId(1L);
        value.setCurrentVersion("V1");
        return value;
    }

    private RiskModelVersion scorableVersion(RiskModel owner, String algorithmType) {
        RiskModelVersion value = new RiskModelVersion();
        value.setModelVersionId(1L);
        value.setModelId(10L);
        value.setVersionNo("V1");
        value.setVersionStatus("APPROVED");
        value.setAlgorithmType(algorithmType);
        value.setVariableSetId(20L);
        value.setVariableSetVersion("VS1");
        value.setYDefId(30L);
        value.setArtifactType("MODEL_CONTRACT");
        value.setArtifactUri("memory://model/v1");
        value.setArtifactHash(SCORECARD_HASH);
        value.setEngineVersion("ENGINE-1");
        value.setConfigJson(SCORECARD_ARTIFACT);
        value.setDeveloperId(7L);
        value.setTrainingStartTime(java.time.LocalDateTime.of(2026, 1, 1, 0, 0));
        value.setTrainingEndTime(java.time.LocalDateTime.of(2026, 2, 1, 0, 0));
        value.setTrainingSampleCount(1000L);
        value.setApprovalStatus("APPROVED");
        value.setApprovedBy(99L);
        value.setApprovedTime(java.time.LocalDateTime.of(2026, 4, 1, 0, 0));
        return value;
    }

    private RiskModelValidation validation() {
        RiskModelValidation value = new RiskModelValidation();
        value.setValidationId(100L);
        value.setValidationNo("VAL-V1-001");
        value.setModelVersionId(1L);
        value.setValidationType("INDEPENDENT");
        value.setValidatorId(8L);
        value.setDeveloperId(7L);
        value.setIndependentFlag("Y");
        value.setSampleCount(500L);
        value.setSampleStartTime(java.time.LocalDateTime.of(2026, 3, 1, 0, 0));
        value.setSampleEndTime(java.time.LocalDateTime.of(2026, 4, 1, 0, 0));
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
        value.setValidatedTime(java.time.LocalDateTime.of(2026, 4, 2, 0, 0));
        value.setMetricsJson("{\"artifactHash\":\"" + SCORECARD_HASH + "\","
            + "\"auc\":0.82,\"ks\":0.42,\"psi\":0.05,\"calibrationError\":0.02,"
            + "\"explanationCoverage\":0.96,\"fairnessGap\":0.03,"
            + "\"minAuc\":0.70,\"minKs\":0.20,\"maxPsi\":0.10,\"maxCalibrationError\":0.05,"
            + "\"minExplanationCoverage\":0.90,\"maxFairnessGap\":0.05}");
        return value;
    }
}
