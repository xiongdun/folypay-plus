package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.strategy.FraudScorecardCatalog;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("反欺诈候选草稿不再创建独立FRAUD场景策略")
class FraudBaselineCandidateProvisioningTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 12, 0);

    @Test
    void shouldPrepareModelDraftOnlyAndNeverCreateFraudStrategy() {
        FraudVariableInitializationService variableService = mock(FraudVariableInitializationService.class);
        when(variableService.initialize()).thenReturn(new FraudVariableInitializationService.InitializationResult(
            java.util.Map.of(), java.util.Map.of(), 31L, "h".repeat(64)));
        RiskYDefMapper yDefMapper = mock(RiskYDefMapper.class);
        RiskYDef yDef = new RiskYDef();
        yDef.setYDefId(41L);
        yDef.setYStatus("PUBLISHED");
        when(yDefMapper.selectByCodeAndVersion(FraudScorecardCatalog.YDEF_CODE, FraudScorecardCatalog.YDEF_VERSION))
            .thenReturn(yDef);
        RiskModelMapper modelMapper = mock(RiskModelMapper.class);
        RiskModel model = new RiskModel();
        model.setModelId(51L);
        model.setModelCode(FraudScorecardCatalog.MODEL_CODE);
        model.setSceneCode(FraudScorecardCatalog.SCENE_CODE);
        model.setAlgorithmType("SCORECARD");
        model.setModelStatus("DRAFT");
        when(modelMapper.selectByCode(FraudScorecardCatalog.MODEL_CODE)).thenReturn(model);
        RiskModelVersionMapper versionMapper = mock(RiskModelVersionMapper.class);
        RiskModelVersion version = new RiskModelVersion();
        version.setModelVersionId(61L);
        version.setModelId(51L);
        version.setVersionNo(FraudScorecardCatalog.MODEL_VERSION);
        version.setArtifactHash(EncryptUtils.encryptBySha256(FraudScorecardCatalog.scorecardJson()));
        version.setVariableSetId(31L);
        version.setYDefId(41L);
        version.setVersionStatus("DRAFT");
        when(versionMapper.selectByModelAndVersion(51L, FraudScorecardCatalog.MODEL_VERSION)).thenReturn(version);
        IRiskModelService modelService = mock(IRiskModelService.class);
        IRiskModelVersionService modelVersionService = mock(IRiskModelVersionService.class);
        IRiskYDefService yDefService = mock(IRiskYDefService.class);

        FraudBaselineCandidateProvisioningService service = new FraudBaselineCandidateProvisioningService(
            variableService, yDefMapper, yDefService, modelMapper, modelService, versionMapper, modelVersionService);

        FirstBatchCreditAdmissionProvisioningService.CandidateRegistration registration =
            new FirstBatchCreditAdmissionProvisioningService.CandidateRegistration(71L, NOW.minusDays(180),
                NOW.minusDays(1), 12000L, "{\"scope\":\"fraud-candidate\"}");
        FraudBaselineCandidateProvisioningService.FraudCandidateDraftResult result =
            service.prepareCandidateDraft(registration);

        assertAll(
            () -> assertEquals(31L, result.variableSetId()),
            () -> assertEquals(41L, result.yDefId()),
            () -> assertEquals(51L, result.modelId()),
            () -> assertEquals(61L, result.modelVersionId()),
            () -> assertEquals("DRAFT", result.modelStatus()),
            () -> assertNull(result.strategyId()),
            () -> assertNull(result.strategyVersionId()),
            () -> assertEquals("NOT_CREATED", result.strategyStatus()),
            () -> verify(modelService, never()).register(any()),
            () -> verify(modelVersionService, never()).createNewVersion(any())
        );

        ServiceException invalid = assertThrows(ServiceException.class, () -> service.prepareCandidateDraft(null));
        assertEquals("反欺诈候选模型开发负责人、训练起止时间和正数训练样本量不能为空", invalid.getMessage());
    }
}
