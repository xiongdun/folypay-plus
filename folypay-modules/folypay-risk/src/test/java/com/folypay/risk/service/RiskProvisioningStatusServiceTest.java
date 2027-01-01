package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.folypay.risk.core.strategy.FirstBatchCreditAdmissionCatalog;
import com.folypay.risk.core.strategy.FraudScorecardCatalog;
import com.folypay.risk.core.strategy.FraudScriptCatalog;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import org.springframework.test.util.ReflectionTestUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@DisplayName("风险变量目录初始化状态可观测")
class RiskProvisioningStatusServiceTest {

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "variable"), RiskVariable.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "version"), RiskVariableVersion.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "set"), RiskVariableSet.class);
    }

    @Test
    void initializationEntryPointsShouldRollbackOnAnyException() throws Exception {
        assertAll(
            () -> assertRollback(FraudVariableInitializationService.class.getMethod("initialize")),
            () -> assertRollback(CoreVariableInitializationService.class.getMethod("initialize")),
            () -> assertRollback(FirstBatchCreditAdmissionProvisioningService.class.getMethod("provision",
                FirstBatchCreditAdmissionProvisioningService.ProvisionCommand.class)),
            () -> assertRollback(FirstBatchCreditAdmissionProvisioningService.class.getMethod(
                "initializeCreditAdmissionMergedVariables")),
            () -> assertRollback(FirstBatchCreditAdmissionProvisioningService.class.getMethod(
                "provisionWithFraudStage", FirstBatchCreditAdmissionProvisioningService.ProvisionCommand.class,
                Long.class))
        );
    }

    @Test
    void shouldDistinguishPublishedCatalogFromValidatedVersions() {
        RiskVariableMapper variableMapper = mock(RiskVariableMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        when(variableMapper.selectList(any())).thenReturn(variables(61), variables(19));
        when(versionMapper.selectCount(any())).thenReturn(61L, 0L, 19L, 5L);
        when(setMapper.selectCount(any())).thenReturn(1L, 2L);

        RiskProvisioningStatusService.ProvisioningStatus status =
            new RiskProvisioningStatusService(variableMapper, versionMapper, setMapper).queryStatus();

        assertAll(
            () -> assertTrue(status.fraudVariables().initialized()),
            () -> assertEquals(61, status.fraudVariables().publishedVersions()),
            () -> assertEquals(0, status.fraudVariables().validationPassedVersions()),
            () -> assertTrue(status.coreVariables().initialized()),
            () -> assertEquals(19, status.coreVariables().publishedVersions()),
            () -> assertEquals(5, status.coreVariables().validationPassedVersions()),
            () -> assertEquals(2, status.coreVariables().publishedSets())
        );
    }

    @Test
    void shouldReportPartiallyInitializedCoreCatalogAsNotReady() {
        RiskVariableMapper variableMapper = mock(RiskVariableMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        when(variableMapper.selectList(any())).thenReturn(variables(61), variables(5));
        when(versionMapper.selectCount(any())).thenReturn(61L, 0L, 5L, 5L);
        when(setMapper.selectCount(any())).thenReturn(1L, 0L);

        RiskProvisioningStatusService.ProvisioningStatus status =
            new RiskProvisioningStatusService(variableMapper, versionMapper, setMapper).queryStatus();

        assertAll(
            () -> assertFalse(status.coreVariables().initialized()),
            () -> assertEquals(19, status.coreVariables().expectedDefinitions()),
            () -> assertEquals(5, status.coreVariables().definitions()),
            () -> assertEquals(0, status.coreVariables().publishedSets())
        );
    }

    @Test
    void shouldReportMergedVariableSetFraudModelAndFraudStageReadiness() {
        RiskVariableMapper variableMapper = mock(RiskVariableMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        RiskVariableSetItemMapper itemMapper = mock(RiskVariableSetItemMapper.class);
        RiskModelMapper modelMapper = mock(RiskModelMapper.class);
        RiskModelVersionMapper modelVersionMapper = mock(RiskModelVersionMapper.class);
        RiskStrategyMapper strategyMapper = mock(RiskStrategyMapper.class);
        RiskStrategyVersionMapper strategyVersionMapper = mock(RiskStrategyVersionMapper.class);

        when(variableMapper.selectList(any())).thenReturn(variables(61), variables(19));
        when(versionMapper.selectCount(any())).thenReturn(61L, 0L, 19L, 5L);
        when(setMapper.selectCount(any())).thenReturn(1L, 2L);

        RiskVariableSet merged = new RiskVariableSet();
        merged.setVariableSetId(9001L);
        merged.setSetCode(FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE);
        merged.setVersionNo(FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION);
        merged.setVersionStatus("PUBLISHED");
        merged.setArtifactHash("a".repeat(64));
        when(setMapper.selectByVersion(FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE,
            FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION)).thenReturn(merged);
        java.util.Set<String> mergedCodes = new java.util.LinkedHashSet<>(
            FirstBatchCreditAdmissionCatalog.variableCodes());
        mergedCodes.addAll(com.folypay.risk.core.variable.FraudVariableCatalog.variableCodes());
        List<RiskVariableSetItem> mergedItems = mergedCodes.stream().map(code -> {
            RiskVariableSetItem item = new RiskVariableSetItem();
            item.setVariableCode(code);
            return item;
        }).toList();
        when(itemMapper.selectBySetId(9001L)).thenReturn(mergedItems);

        RiskModel fraudModel = new RiskModel();
        fraudModel.setModelId(7001L);
        fraudModel.setModelCode(FraudScorecardCatalog.MODEL_CODE);
        fraudModel.setChampionVersionId(7101L);
        when(modelMapper.selectByCode(FraudScorecardCatalog.MODEL_CODE)).thenReturn(fraudModel);
        RiskModelVersion fraudVersion = new RiskModelVersion();
        fraudVersion.setModelVersionId(7101L);
        fraudVersion.setModelId(7001L);
        fraudVersion.setVersionNo(FraudScorecardCatalog.MODEL_VERSION);
        fraudVersion.setVersionStatus("DEPLOYED");
        fraudVersion.setApprovalStatus("APPROVED");
        when(modelVersionMapper.selectById(7101L)).thenReturn(fraudVersion);

        RiskStrategy strategy = new RiskStrategy();
        strategy.setStrategyId(140001L);
        strategy.setStrategyCode(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE);
        strategy.setCurrentVersion(FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION);
        when(strategyMapper.selectByCode(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE)).thenReturn(strategy);
        StrategyDefinitionCodec codec = new StrategyDefinitionCodec();
        RiskStrategyVersion stagedVersion = new RiskStrategyVersion();
        stagedVersion.setStrategyVersionId(150003L);
        stagedVersion.setStrategyId(140001L);
        stagedVersion.setVersionNo(FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION);
        stagedVersion.setVersionStatus("APPROVED");
        stagedVersion.setDefinitionJson(codec.toJson(FirstBatchCreditAdmissionCatalog.strategyDefinition(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE,
            FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION, 8101L, 7101L)));
        when(strategyVersionMapper.selectByVersion(140001L,
            FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION)).thenReturn(stagedVersion);

        RiskProvisioningStatusService service =
            new RiskProvisioningStatusService(variableMapper, versionMapper, setMapper);
        ReflectionTestUtils.setField(service, "variableSetItemMapper", itemMapper);
        ReflectionTestUtils.setField(service, "modelMapper", modelMapper);
        ReflectionTestUtils.setField(service, "modelVersionMapper", modelVersionMapper);
        ReflectionTestUtils.setField(service, "strategyMapper", strategyMapper);
        ReflectionTestUtils.setField(service, "strategyVersionMapper", strategyVersionMapper);
        ReflectionTestUtils.setField(service, "strategyCodec", codec);

        RiskProvisioningStatusService.ProvisioningStatus status = service.queryStatus();

        assertAll(
            () -> assertTrue(status.mergedVariables().ready()),
            () -> assertEquals(mergedCodes.size(), status.mergedVariables().expectedDefinitions()),
            () -> assertEquals(mergedCodes.size(), status.mergedVariables().itemCount()),
            () -> assertEquals("PUBLISHED", status.mergedVariables().versionStatus()),
            () -> assertTrue(status.fraudModel().ready()),
            () -> assertEquals("DEPLOYED", status.fraudModel().versionStatus()),
            () -> assertEquals(7101L, status.fraudModel().modelVersionId()),
            () -> assertTrue(status.fraudStage().ready()),
            () -> assertEquals(List.of(FraudScriptCatalog.STAGE_CODE,
                FirstBatchCreditAdmissionCatalog.CREDIT_STAGE_CODE), status.fraudStage().stageCodes()),
            () -> assertTrue(status.fraudStage().gatedToCredit())
        );

        merged.setVersionStatus("DRAFT");
        fraudVersion.setApprovalStatus("PENDING");
        stagedVersion.setDefinitionJson(codec.toJson(FirstBatchCreditAdmissionCatalog.strategyDefinition(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE, "V1", 8101L)));
        RiskProvisioningStatusService.ProvisioningStatus notReady = service.queryStatus();
        assertAll(
            () -> assertFalse(notReady.mergedVariables().ready()),
            () -> assertFalse(notReady.fraudModel().ready()),
            () -> assertFalse(notReady.fraudStage().ready()),
            () -> assertTrue(notReady.fraudStage().stageCodes().isEmpty())
        );
    }

    private List<RiskVariable> variables(int count) {
        return LongStream.rangeClosed(1, count).mapToObj(id -> {
            RiskVariable variable = new RiskVariable();
            variable.setVariableId(id);
            return variable;
        }).toList();
    }

    private void assertRollback(java.lang.reflect.Method method) {
        Transactional transactional = method.getAnnotation(Transactional.class);
        assertNotNull(transactional);
        assertTrue(List.of(transactional.rollbackFor()).contains(Exception.class));
    }
}
