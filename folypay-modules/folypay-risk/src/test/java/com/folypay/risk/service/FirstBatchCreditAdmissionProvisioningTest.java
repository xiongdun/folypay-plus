package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.model.ModelValidationGate;
import com.folypay.risk.core.model.OnlineModelArtifact;
import com.folypay.risk.core.model.ScorecardModelExecutor;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.FirstBatchCreditAdmissionCatalog;
import com.folypay.risk.core.strategy.FraudScorecardCatalog;
import com.folypay.risk.core.strategy.FraudScriptCatalog;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyEdge;
import com.folypay.risk.core.strategy.StrategyExecutionSnapshot;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.core.strategy.StrategyRegressionSample;
import com.folypay.risk.core.strategy.StrategyRegressionService;
import com.folypay.risk.core.strategy.StrategyDependencyValidator;
import com.folypay.risk.core.variable.VariableDependencyValidator;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableLineage;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskModelValidationBo;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelValidationMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.mapper.RiskVariableLineageMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.impl.RiskModelServiceImpl;
import com.folypay.risk.service.impl.RiskModelValidationServiceImpl;
import com.folypay.risk.service.impl.RiskModelVersionServiceImpl;
import com.folypay.risk.service.impl.RiskStrategyReleaseServiceImpl;
import com.folypay.risk.service.impl.RiskStrategyVersionServiceImpl;
import com.folypay.risk.service.impl.RiskVariableLineageServiceImpl;
import com.folypay.risk.service.impl.RiskVariableSetServiceImpl;
import com.folypay.risk.service.impl.RiskVariableVersionServiceImpl;
import com.folypay.risk.service.impl.RiskYDefServiceImpl;
import io.github.linpeilie.Converter;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("首批准入资产配置、A卡发布与影子发布编排")
class FirstBatchCreditAdmissionProvisioningTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 12, 0);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @BeforeAll
    static void initializeUtilities() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "validation"),
            RiskModelValidation.class);
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.getBeanFactory().registerSingleton("jsonMapper", JSON);
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    private Store store;
    private FirstBatchCreditAdmissionProvisioningService provisioning;
    private IRiskModelVersionService modelVersionService;

    @BeforeEach
    void setUp() {
        store = new Store();
        store.seedBaseline();
        provisioning = store.provisioning();
        modelVersionService = store.modelVersionService;
    }

    @Test
    @DisplayName("幂等发布变量集、Y定义、A卡评分卡、准入策略V2与影子发布，同时保留基线冠军与历史版本")
    void shouldProvisionFirstBatchAdmissionAssetsAndStayIdempotent() {
        String baselineHash = store.strategyVersionByStrategyNo
            .get(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE + ":V1").getArtifactHash();
        int variablesExpected = com.folypay.risk.core.variable.CoreVariableCatalog.all().size();
        int coreItems = com.folypay.risk.core.variable.CoreVariableCatalog
            .productCodes(com.folypay.risk.core.variable.CoreVariableCatalog.PRODUCT_CASH).size()
            + com.folypay.risk.core.variable.CoreVariableCatalog
            .productCodes(com.folypay.risk.core.variable.CoreVariableCatalog.PRODUCT_INSTALLMENT).size();
        int combinedItems = FirstBatchCreditAdmissionCatalog.variablePolicies().size();

        FirstBatchCreditAdmissionProvisioningService.ProvisionResult result =
            provisioning.provision(command(false));

        RiskVariableSet combinedSet = store.setByCodeVersion.get(
            FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE + ":V1");
        RiskModel model = store.modelByCode.get(FirstBatchCreditAdmissionCatalog.MODEL_CODE);
        RiskModelVersion modelVersion = store.modelVersions.get(result.modelVersionId());
        RiskModelValidation validation = store.validationByNo.get("VAL-CREDIT-A-CARD-V1-001");
        RiskStrategy strategy = store.strategyByCode.get(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE);
        RiskStrategyVersion baselineVersion = store.strategyVersionByStrategyNo.get(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE + ":V1");
        RiskStrategyVersion admissionVersion = store.strategyVersions.get(result.strategyVersionId());
        RiskStrategyRelease shadow = store.releases.get(result.shadowReleaseId());
        OnlineModelArtifact onlineModel = modelVersionService.loadOnline(result.modelVersionId());

        assertAll(
            () -> assertNotNull(result.variableSetId()),
            () -> assertEquals(64, result.variableSetArtifactHash().length()),
            () -> assertEquals("PUBLISHED", combinedSet.getVersionStatus()),
            () -> assertEquals(combinedItems, store.itemsBySetId(result.variableSetId()).size()),
            () -> assertEquals(combinedItems, FirstBatchCreditAdmissionCatalog.variablePolicies().size()),
            () -> assertEquals(variablesExpected, store.variables.size()),
            () -> assertTrue(store.variableVersions.values().stream()
                .allMatch(version -> "PUBLISHED".equals(version.getVersionStatus()))),
            () -> assertTrue(store.itemsBySetId(result.variableSetId()).stream()
                .filter(item -> "applyAmount".equals(item.getVariableCode()) || "productType".equals(item.getVariableCode()))
                .allMatch(item -> "Y".equals(item.getRequiredFlag()) && "MANUAL".equals(item.getMissingPolicy()))),
            () -> assertTrue(store.itemsBySetId(result.variableSetId()).stream()
                .filter(item -> "bureau_score".equals(item.getVariableCode()))
                .allMatch(item -> "N".equals(item.getRequiredFlag()) && "CONTINUE".equals(item.getMissingPolicy()))),
            () -> assertEquals("PUBLISHED", store.yDefs.get(result.yDefId()).getYStatus()),
            () -> assertEquals(90, store.yDefs.get(result.yDefId()).getPerformanceDays()),
            () -> assertEquals("DEPLOYED", model.getModelStatus()),
            () -> assertEquals(result.modelVersionId(), model.getChampionVersionId()),
            () -> assertEquals("DEPLOYED", modelVersion.getVersionStatus()),
            () -> assertEquals("APPROVED", modelVersion.getApprovalStatus()),
            () -> assertEquals(72L, modelVersion.getApprovedBy()),
            () -> assertEquals(EncryptUtils.encryptBySha256(FirstBatchCreditAdmissionCatalog.scorecardJson()),
                result.modelArtifactHash()),
            () -> assertEquals(result.modelArtifactHash(), modelVersion.getArtifactHash()),
            () -> assertEquals(73L, validation.getValidatorId()),
            () -> assertEquals(71L, validation.getDeveloperId()),
            () -> assertEquals("Y", validation.getIndependentFlag()),
            () -> assertTrue(validation.getMetricsJson().contains(result.modelArtifactHash())),
            () -> assertEquals("CREDIT_A_CARD", onlineModel.metadata().modelCode()),
            () -> assertEquals(result.modelArtifactHash(), onlineModel.metadata().artifactHash()),
            () -> assertEquals(FirstBatchCreditAdmissionCatalog.scorecardJson(), onlineModel.artifactContent()),
            () -> assertEquals(160001L, strategy.getCurrentReleaseId()),
            () -> assertEquals("V1", strategy.getCurrentVersion()),
            () -> assertEquals("PUBLISHED", baselineVersion.getVersionStatus()),
            () -> assertEquals(baselineHash, baselineVersion.getArtifactHash()),
            () -> assertEquals("PUBLISHED", admissionVersion.getVersionStatus()),
            () -> assertEquals(result.strategyArtifactHash(), admissionVersion.getArtifactHash()),
            () -> assertEquals(result.variableSetId(), admissionVersion.getVariableSetId()),
            () -> assertEquals("PASSED", admissionVersion.getRegressionStatus()),
            () -> assertEquals("SHADOW", shadow.getReleaseMode()),
            () -> assertEquals("ACTIVE", shadow.getReleaseStatus()),
            () -> assertEquals("APPROVED", shadow.getApprovalStatus()),
            () -> assertEquals(100, shadow.getTrafficRate().intValue()),
            () -> assertEquals(160001L, shadow.getPreviousReleaseId()),
            () -> assertEquals(result.strategyVersionId(), shadow.getStrategyVersionId()),
            () -> assertEquals("ACTIVE", store.releases.get(160001L).getReleaseStatus()),
            () -> assertTrue(result.shadowReleaseActive())
        );

        FirstBatchCreditAdmissionProvisioningService.ProvisionResult second = provisioning.provision(command(false));

        assertAll(
            () -> assertEquals(result.variableSetId(), second.variableSetId()),
            () -> assertEquals(result.modelVersionId(), second.modelVersionId()),
            () -> assertEquals(result.strategyVersionId(), second.strategyVersionId()),
            () -> assertEquals(result.shadowReleaseId(), second.shadowReleaseId()),
            () -> assertEquals(result.strategyArtifactHash(), second.strategyArtifactHash()),
            () -> assertEquals(variablesExpected, store.variables.size()),
            () -> assertEquals(3, store.sets.size()),
            () -> assertEquals(coreItems + combinedItems, store.items.size()),
            () -> assertEquals(1, store.yDefs.size()),
            () -> assertEquals(1, store.models.size()),
            () -> assertEquals(1, store.modelVersions.size()),
            () -> assertEquals(1, store.validationByNo.size()),
            () -> assertEquals(2, store.strategyVersions.size()),
            () -> assertEquals(2, store.releases.size())
        );
    }

    @Test
    @DisplayName("合并变量集V2包含授信与反欺诈全部去重变量、保留来源策略，重复初始化幂等且不覆盖已冻结V1")
    void shouldInitializeMergedVariableSetIdempotentlyWithoutOverwritingFrozenV1() {
        FirstBatchCreditAdmissionProvisioningService.ProvisionResult first = provisioning.provision(command(false));
        RiskVariableSet frozenV1 = store.setByCodeVersion.get(
            FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE + ":V1");
        String frozenHash = frozenV1.getArtifactHash();
        List<String> frozenItemCodes = store.itemsBySetId(frozenV1.getVariableSetId()).stream()
            .map(RiskVariableSetItem::getVariableCode).toList();

        FirstBatchCreditAdmissionProvisioningService.MergedVariableSetResult merged =
            provisioning.initializeCreditAdmissionMergedVariables();

        java.util.Set<String> expectedCodes = new java.util.LinkedHashSet<>();
        FirstBatchCreditAdmissionCatalog.variablePolicies().forEach(policy -> expectedCodes.add(policy.code()));
        expectedCodes.addAll(com.folypay.risk.core.variable.FraudVariableCatalog.variableCodes());
        RiskVariableSet mergedSet = store.setByCodeVersion.get(
            FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE + ":"
                + FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION);
        List<RiskVariableSetItem> mergedItems = store.itemsBySetId(merged.variableSetId());
        RiskVariableSetItem deviceItem = mergedItems.stream()
            .filter(item -> "device_risk_score".equals(item.getVariableCode())).findFirst().orElseThrow();

        assertAll(
            () -> assertNotNull(merged.variableSetId()),
            () -> assertEquals(FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION, merged.version()),
            () -> assertEquals(64, merged.artifactHash().length()),
            () -> assertEquals(expectedCodes.size(), merged.variableCount()),
            () -> assertEquals(expectedCodes.size(), mergedItems.size()),
            () -> assertEquals(expectedCodes, mergedItems.stream().map(RiskVariableSetItem::getVariableCode)
                .collect(java.util.stream.Collectors.toSet())),
            () -> assertEquals("PUBLISHED", mergedSet.getVersionStatus()),
            () -> assertEquals(merged.artifactHash(), mergedSet.getArtifactHash()),
            () -> assertTrue(mergedItems.stream().allMatch(item -> "V1".equals(item.getVariableVersion()))),
            () -> assertTrue(mergedItems.stream()
                .filter(item -> "applyAmount".equals(item.getVariableCode()) || "productType".equals(item.getVariableCode()))
                .allMatch(item -> "Y".equals(item.getRequiredFlag()) && "MANUAL".equals(item.getMissingPolicy()))),
            () -> assertTrue(mergedItems.stream()
                .filter(item -> "bureau_score".equals(item.getVariableCode()))
                .allMatch(item -> "N".equals(item.getRequiredFlag()) && "CONTINUE".equals(item.getMissingPolicy()))),
            () -> assertTrue(mergedItems.stream()
                .filter(item -> com.folypay.risk.core.variable.FraudVariableCatalog.isFraudVariable(item.getVariableCode()))
                .allMatch(item -> {
                    var definition = com.folypay.risk.core.variable.FraudVariableCatalog.definition(item.getVariableCode());
                    return definition.requiredFlag().equals(item.getRequiredFlag())
                        && definition.missingPolicy().equals(item.getMissingPolicy());
                })),
            () -> assertEquals(frozenHash, frozenV1.getArtifactHash()),
            () -> assertEquals(frozenItemCodes, store.itemsBySetId(frozenV1.getVariableSetId()).stream()
                .map(RiskVariableSetItem::getVariableCode).toList()),
            () -> assertNotNull(store.variableByCode.get("device_risk_score")),
            () -> assertEquals("V1", deviceItem.getVariableVersion())
        );

        int setsAfterFirst = store.sets.size();
        int itemsAfterFirst = store.items.size();
        int variablesAfterFirst = store.variables.size();
        int versionsAfterFirst = store.variableVersions.size();
        FirstBatchCreditAdmissionProvisioningService.MergedVariableSetResult repeated =
            provisioning.initializeCreditAdmissionMergedVariables();
        assertAll(
            () -> assertEquals(merged.variableSetId(), repeated.variableSetId()),
            () -> assertEquals(merged.artifactHash(), repeated.artifactHash()),
            () -> assertEquals(setsAfterFirst, store.sets.size()),
            () -> assertEquals(itemsAfterFirst, store.items.size()),
            () -> assertEquals(variablesAfterFirst, store.variables.size()),
            () -> assertEquals(versionsAfterFirst, store.variableVersions.size()),
            () -> assertEquals(frozenHash, frozenV1.getArtifactHash())
        );
    }

    @Test
    @DisplayName("含反欺诈阶段授信资产幂等初始化合并变量集、V3策略与影子发布，不创建FRAUD策略且不替换冠军")
    void shouldProvisionStagedCreditAssetsIdempotentlyWithoutReplacingChampion() {
        store.seedFraudModel();
        FirstBatchCreditAdmissionProvisioningService.ProvisionResult baseline = provisioning.provision(command(false));
        Long championBefore = store.strategyByCode.get(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE)
            .getCurrentReleaseId();
        int releasesBefore = store.releases.size();
        Map<String, Object> variables = stagedVariables();
        StrategyExecutionSnapshot snapshot = stagedSnapshot(baseline.modelVersionId(), 7101L, variables);
        assertTrue(snapshot.stages().stream().anyMatch(stage -> FraudScriptCatalog.STAGE_CODE.equals(stage.stage())
            && "PASS".equals(stage.verdict())), () -> "反欺诈阶段应 PASS: " + snapshot.stages());
        StrategyRegressionSample sample = StrategyRegressionSample.fromSnapshot("STAGED_PASS", variables, snapshot);

        FirstBatchCreditAdmissionProvisioningService.StagedProvisionResult staged =
            provisioning.provisionWithFraudStage(command(false, List.of(sample)), 7101L);

        Map<String, RiskStrategy> strategiesByCode = new java.util.LinkedHashMap<>();
        store.strategies.values().forEach(strategy -> strategiesByCode.put(strategy.getStrategyCode(), strategy));
        RiskStrategyVersion stagedVersion = store.strategyVersions.get(staged.strategyVersionId());
        RiskStrategyRelease stagedRelease = store.releases.get(staged.shadowReleaseId());
        StrategyDefinition definition = new StrategyDefinitionCodec(JSON).parse(stagedVersion.getDefinitionJson());
        RiskVariableSet mergedSet = store.setByCodeVersion.get(
            FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE + ":"
                + FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION);

        assertAll(
            () -> assertEquals(FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION, staged.variableSetVersion()),
            () -> assertEquals(mergedSet.getVariableSetId(), staged.variableSetId()),
            () -> assertEquals("PUBLISHED", mergedSet.getVersionStatus()),
            () -> assertEquals(7101L, staged.fraudModelVersionId()),
            () -> assertEquals(baseline.modelVersionId(), staged.modelVersionId()),
            () -> assertEquals(FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION, staged.strategyVersion()),
            () -> assertEquals(2, definition.stages().size()),
            () -> assertEquals(List.of(FraudScriptCatalog.STAGE_CODE,
                FirstBatchCreditAdmissionCatalog.CREDIT_STAGE_CODE),
                definition.stages().stream().map(com.folypay.risk.core.strategy.StrategyStage::code).toList()),
            () -> assertEquals(FraudScriptCatalog.STAGE_CODE, definition.stages().get(1).gateFromStage()),
            () -> assertEquals(List.of("PASS"), definition.stages().get(1).allowedVerdicts()),
            () -> assertEquals("PUBLISHED", stagedVersion.getVersionStatus()),
            () -> assertEquals("PASSED", stagedVersion.getRegressionStatus()),
            () -> assertEquals("SHADOW", stagedRelease.getReleaseMode()),
            () -> assertEquals("ACTIVE", stagedRelease.getReleaseStatus()),
            () -> assertEquals("APPROVED", stagedRelease.getApprovalStatus()),
            () -> assertEquals(100, stagedRelease.getTrafficRate().intValue()),
            () -> assertTrue(staged.shadowReleaseActive()),
            () -> assertFalse(strategiesByCode.containsKey(FraudScriptCatalog.STRATEGY_CODE)),
            () -> assertEquals(FraudScorecardCatalog.MODEL_CODE,
                store.modelByCode.get(FraudScorecardCatalog.MODEL_CODE).getModelCode()),
            () -> assertEquals(championBefore, store.strategyByCode.get(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE)
                .getCurrentReleaseId()),
            () -> assertEquals("V1", store.strategyByCode.get(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE)
                .getCurrentVersion()),
            () -> assertEquals(releasesBefore + 1, store.releases.size())
        );

        int setsAfter = store.sets.size();
        int itemsAfter = store.items.size();
        int varsAfter = store.variables.size();
        int modelsAfter = store.models.size();
        int releasesAfter = store.releases.size();
        FirstBatchCreditAdmissionProvisioningService.StagedProvisionResult repeated =
            provisioning.provisionWithFraudStage(command(false, List.of(sample)), 7101L);
        assertAll(
            () -> assertEquals(staged.variableSetId(), repeated.variableSetId()),
            () -> assertEquals(staged.strategyVersionId(), repeated.strategyVersionId()),
            () -> assertEquals(staged.shadowReleaseId(), repeated.shadowReleaseId()),
            () -> assertEquals(staged.strategyArtifactHash(), repeated.strategyArtifactHash()),
            () -> assertEquals(setsAfter, store.sets.size()),
            () -> assertEquals(itemsAfter, store.items.size()),
            () -> assertEquals(varsAfter, store.variables.size()),
            () -> assertEquals(modelsAfter, store.models.size()),
            () -> assertEquals(releasesAfter, store.releases.size()),
            () -> assertEquals(championBefore, store.strategyByCode.get(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE)
                .getCurrentReleaseId()),
            () -> assertFalse(store.strategyByCode.containsKey(FraudScriptCatalog.STRATEGY_CODE))
        );
    }

    @Test
    @DisplayName("含反欺诈阶段授信初始化在回归不通过、反欺诈模型缺失或未批准时拒绝发布且保持冠军不变")
    void shouldRejectStagedProvisioningOnRegressionFailureOrInvalidFraudModel() {
        store.seedFraudModel();
        FirstBatchCreditAdmissionProvisioningService.ProvisionResult baseline = provisioning.provision(command(false));
        Long championBefore = store.strategyByCode.get(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE)
            .getCurrentReleaseId();
        int releasesBefore = store.releases.size();
        Map<String, Object> variables = stagedVariables();
        StrategyRegressionSample failedSample = new StrategyRegressionSample("STAGED_FAILED", variables,
            List.of("NOT_EXECUTED_NODE"));

        ServiceException regressionError = assertThrows(ServiceException.class,
            () -> provisioning.provisionWithFraudStage(command(false, List.of(failedSample)), 7101L));
        RiskStrategyVersion draftVersion = store.strategyVersionByStrategyNo.get(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE + ":"
                + FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION);
        assertAll(
            () -> assertTrue(regressionError.getMessage().contains("回归未通过"), regressionError::getMessage),
            () -> assertEquals("DRAFT", draftVersion.getVersionStatus()),
            () -> assertEquals(releasesBefore, store.releases.size()),
            () -> assertEquals(championBefore, store.strategyByCode.get(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE)
                .getCurrentReleaseId())
        );

        Map<String, Object> snapshotVars = stagedVariables();
        StrategyExecutionSnapshot snapshot = stagedSnapshot(baseline.modelVersionId(), 7101L, snapshotVars);
        StrategyRegressionSample passSample = StrategyRegressionSample.fromSnapshot("STAGED_PASS", snapshotVars,
            snapshot);
        ServiceException missingModel = assertThrows(ServiceException.class,
            () -> provisioning.provisionWithFraudStage(command(false, List.of(passSample)), 999999L));
        assertTrue(missingModel.getMessage().contains("反欺诈模型版本不存在"), missingModel::getMessage);

        store.modelVersions.get(7101L).setApprovalStatus("PENDING");
        ServiceException unapproved = assertThrows(ServiceException.class,
            () -> provisioning.provisionWithFraudStage(command(false, List.of(passSample)), 7101L));
        assertTrue(unapproved.getMessage().contains("未批准"), unapproved::getMessage);

        store.modelVersions.remove(7101L);
        store.modelVersionByModelNo.remove(7100L + ":V1");
        store.modelByCode.remove(FraudScorecardCatalog.MODEL_CODE);
        store.models.remove(7100L);
        ServiceException missingDef = assertThrows(ServiceException.class,
            () -> provisioning.provisionWithFraudStage(command(false, List.of(passSample)), null));
        assertTrue(missingDef.getMessage().contains("反欺诈评分卡模型不存在"), missingDef::getMessage);
    }

    @Test
    @DisplayName("已存在非反欺诈阶段的V3策略版本时自动分配下一可用版本并保持幂等")
    void shouldAllocateNextStagedVersionWhenPreferredVersionIsOccupied() {
        store.seedFraudModel();
        FirstBatchCreditAdmissionProvisioningService.ProvisionResult baseline = provisioning.provision(command(false));
        RiskStrategyVersion v2 = store.strategyVersionByStrategyNo.get(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE + ":V2");
        RiskStrategyVersion occupied = new RiskStrategyVersion();
        occupied.setStrategyVersionId(250003L);
        occupied.setStrategyId(v2.getStrategyId());
        occupied.setVersionNo(FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION);
        occupied.setVersionStatus("PUBLISHED");
        occupied.setDefinitionJson(v2.getDefinitionJson().replace("\"version\":\"V2\"", "\"version\":\"V3\""));
        occupied.setArtifactHash("occupied-v3-hash");
        occupied.setVariableSetId(v2.getVariableSetId());
        occupied.setVariableSetVersion(v2.getVariableSetVersion());
        store.strategyVersions.put(occupied.getStrategyVersionId(), occupied);
        store.strategyVersionByStrategyNo.put(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE + ":V3", occupied);
        Map<String, Object> variables = stagedVariables();
        StrategyExecutionSnapshot snapshot = stagedSnapshot(baseline.modelVersionId(), 7101L, variables);
        StrategyRegressionSample sample = StrategyRegressionSample.fromSnapshot("STAGED_PASS_NEXT", variables,
            snapshot);

        FirstBatchCreditAdmissionProvisioningService.StagedProvisionResult staged =
            provisioning.provisionWithFraudStage(command(false, List.of(sample)), 7101L);

        FirstBatchCreditAdmissionProvisioningService.StagedProvisionResult repeated =
            provisioning.provisionWithFraudStage(command(false, List.of(sample)), 7101L);
        RiskStrategyVersion stagedVersion = store.strategyVersions.get(staged.strategyVersionId());
        StrategyDefinition definition = new StrategyDefinitionCodec(JSON).parse(stagedVersion.getDefinitionJson());

        assertAll(
            () -> assertEquals("V4", staged.strategyVersion()),
            () -> assertEquals("V4", stagedVersion.getVersionNo()),
            () -> assertEquals("V4", definition.version()),
            () -> assertEquals(2, definition.stages().size()),
            () -> assertEquals("PUBLISHED", stagedVersion.getVersionStatus()),
            () -> assertEquals("occupied-v3-hash", occupied.getArtifactHash()),
            () -> assertEquals(staged.strategyVersionId(), repeated.strategyVersionId()),
            () -> assertEquals(staged.shadowReleaseId(), repeated.shadowReleaseId()),
            () -> assertEquals(4, store.strategyVersions.values().stream()
                .filter(version -> version.getStrategyId().equals(occupied.getStrategyId())).count())
        );
    }

    @Test
    @DisplayName("候选编排只生成A卡与准入策略草稿，不生成验证、审批、部署或发布记录")
    void shouldPrepareCreditCandidateDraftsWithoutChangingChampion() {
        RiskStrategy strategyBefore = store.strategyByCode.get(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE);
        Long championBefore = strategyBefore.getCurrentReleaseId();
        int releasesBefore = store.releases.size();
        FirstBatchCreditAdmissionProvisioningService.CandidateRegistration registration =
            new FirstBatchCreditAdmissionProvisioningService.CandidateRegistration(71L, NOW.minusDays(180),
                NOW.minusDays(1), 12000L, "{\"scope\":\"mexico-installment-candidate\"}");

        FirstBatchCreditAdmissionProvisioningService.CandidateDraftResult draft =
            provisioning.prepareCandidateDraft(registration);

        assertAll(
            () -> assertEquals("DRAFT", draft.modelStatus()),
            () -> assertEquals("DRAFT", draft.strategyStatus()),
            () -> assertEquals(64, draft.modelArtifactHash().length()),
            () -> assertEquals("DRAFT", store.modelVersions.get(draft.modelVersionId()).getVersionStatus()),
            () -> assertEquals(FirstBatchCreditAdmissionCatalog.candidateScorecardJsonStrictMissing(),
                store.modelVersions.get(draft.modelVersionId()).getConfigJson()),
            () -> assertFalse(FirstBatchCreditAdmissionCatalog.scorecardJson()
                .equals(FirstBatchCreditAdmissionCatalog.candidateScorecardJsonStrictMissing())),
            () -> assertEquals("DRAFT", store.strategyVersions.get(draft.strategyVersionId()).getVersionStatus()),
            () -> assertTrue(store.validationByNo.isEmpty()),
            () -> assertEquals(releasesBefore, store.releases.size()),
            () -> assertEquals(championBefore, strategyBefore.getCurrentReleaseId()),
            () -> assertNull(store.modelByCode.get(FirstBatchCreditAdmissionCatalog.MODEL_CODE).getChampionVersionId())
        );

        FirstBatchCreditAdmissionProvisioningService.CandidateDraftResult repeated =
            provisioning.prepareCandidateDraft(registration);
        assertAll(
            () -> assertEquals(draft.modelVersionId(), repeated.modelVersionId()),
            () -> assertEquals(draft.strategyVersionId(), repeated.strategyVersionId()),
            () -> assertEquals(1, store.modelVersions.size()),
            () -> assertEquals(2, store.strategyVersions.size()), // 基线V1 + 候选V2
            () -> assertEquals(releasesBefore, store.releases.size()),
            () -> assertTrue(store.validationByNo.isEmpty())
        );
    }

    @Test
    @DisplayName("独立验证门禁不通过时阻止A卡部署与准入策略影子发布")
    void shouldBlockPublicationWhenIndependentValidationGateFails() {
        ServiceException exception = assertThrows(ServiceException.class,
            () -> provisioning.provision(command(true)));

        RiskModelVersion modelVersion = store.modelVersions.values().stream().findFirst().orElseThrow();
        assertAll(
            () -> assertTrue(exception.getMessage().contains("独立验证"), exception::getMessage),
            () -> assertEquals("DRAFT", modelVersion.getVersionStatus()),
            () -> assertFalse(store.releases.containsKey(160002L)),
            () -> assertEquals(1, store.releases.size()),
            () -> assertEquals(1, store.strategyVersions.size()),
            () -> assertFalse(store.releases.values().stream()
                .anyMatch(release -> FirstBatchCreditAdmissionCatalog.SHADOW_RELEASE_NO
                    .equals(release.getReleaseNo())))
        );
    }

    private FirstBatchCreditAdmissionProvisioningService.ProvisionCommand command(boolean corruptValidation) {
        return command(corruptValidation, null);
    }

    private FirstBatchCreditAdmissionProvisioningService.ProvisionCommand command(
        boolean corruptValidation, List<StrategyRegressionSample> customSamples) {
        Map<String, Object> cashPrime = new LinkedHashMap<>();
        cashPrime.put("applyAmount", new BigDecimal("10000"));
        cashPrime.put("productType", "CASH");
        cashPrime.put("riskAmountLimit", new BigDecimal("8000"));
        cashPrime.put("baseRate", new BigDecimal("0.12"));
        cashPrime.put("riskPremium", new BigDecimal("0.01"));
        cashPrime.put("bureau_score", new BigDecimal("650"));
        cashPrime.put("debt_to_income_ratio", new BigDecimal("0.30"));
        cashPrime.put("recent_apply_count_7d", BigDecimal.ZERO);
        cashPrime.put("recent_apply_count_30d", BigDecimal.ONE);
        cashPrime.put("recent_apply_amount_30d", new BigDecimal("5000"));
        cashPrime.put("multi_institution_count_30d", BigDecimal.ONE);
        cashPrime.put("device_risk_score", BigDecimal.TEN);
        cashPrime.put("blacklist_hit", false);
        Map<String, Object> installment = new LinkedHashMap<>(cashPrime);
        installment.put("productType", "INSTALLMENT");
        installment.put("installment_income_ratio", new BigDecimal("0.45"));

        List<StrategyRegressionSample> samples = customSamples != null ? customSamples : List.of(
            StrategyRegressionSample.fromSnapshot("CASH_PRIME", cashPrime, expectedSnapshot(cashPrime)),
            StrategyRegressionSample.fromSnapshot("INSTALLMENT_REDUCE_LIMIT", installment,
                expectedSnapshot(installment)));
        String metrics = "{\"auc\":0.84,\"minAuc\":0.72,\"ks\":0.42,\"minKs\":0.25,"
            + "\"psi\":0.05,\"maxPsi\":0.10,\"calibrationError\":0.02,\"maxCalibrationError\":0.05,"
            + "\"explanationCoverage\":0.95,\"minExplanationCoverage\":0.85,"
            + "\"fairnessGap\":0.03,\"maxFairnessGap\":0.08}";
        if (corruptValidation) {
            metrics = metrics.replace("\"auc\":0.84,", "").replace("\"minAuc\":0.72,", "");
        }
        RiskModelValidationBo validation = new RiskModelValidationBo();
        validation.setValidationNo("VAL-CREDIT-A-CARD-V1-001");
        validation.setValidationType("INDEPENDENT");
        validation.setValidatorId(73L);
        validation.setSampleScope("{\"productTypes\":[\"CASH\",\"INSTALLMENT\"]}");
        validation.setSampleStartTime(NOW.minusDays(90));
        validation.setSampleEndTime(NOW.minusDays(60));
        validation.setSampleCount(6000L);
        validation.setOotFlag("Y");
        validation.setDiscriminationMetric(new BigDecimal("0.42"));
        validation.setStabilityMetric(new BigDecimal("0.05"));
        validation.setCalibrationMetric(new BigDecimal("0.02"));
        validation.setMetricsJson(metrics);
        validation.setOotStatus("PASSED");
        validation.setDiscriminationStatus("PASSED");
        validation.setStabilityStatus("PASSED");
        validation.setCalibrationStatus("PASSED");
        validation.setExplainabilityStatus("PASSED");
        validation.setFairnessStatus("PASSED");
        validation.setValidationStatus("PASSED");
        validation.setReportUri("db://validation/CREDIT_A_CARD/V1");
        validation.setReportHash("a".repeat(64));
        validation.setConclusion("全部独立验证门禁通过");
        validation.setValidatedTime(NOW.minusDays(55));
        return new FirstBatchCreditAdmissionProvisioningService.ProvisionCommand(
            "risk-maker", "risk-checker", "影子发布审批通过", NOW.minusMinutes(4),
            "{\"maxErrorRate\":0.05,\"maxLatencyMillis\":800}",
            new FirstBatchCreditAdmissionProvisioningService.ModelRegistration(71L, NOW.minusDays(180),
                NOW.minusDays(100), 12000L, "{\"productTypes\":[\"CASH\",\"INSTALLMENT\"]}"),
            new FirstBatchCreditAdmissionProvisioningService.ModelApproval(72L, "独立验证及制品门禁通过"),
            validation,
            new FirstBatchCreditAdmissionProvisioningService.StrategyApproval("strategy-approver",
                "首批准入策略审批通过"),
            samples, BigDecimal.ZERO,
            "首批现金消费贷与消费分期准入影子发布");
    }

    private StrategyExecutionSnapshot expectedSnapshot(Map<String, Object> variables) {
        String content = FirstBatchCreditAdmissionCatalog.scorecardJson();
        String hash = EncryptUtils.encryptBySha256(content);
        ModelMetadata metadata = new ModelMetadata(FirstBatchCreditAdmissionCatalog.MODEL_CODE, "SCORECARD",
            FirstBatchCreditAdmissionCatalog.MODEL_VERSION, "1", FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION,
            hash, true, FirstBatchCreditAdmissionCatalog.ENGINE_VERSION);
        IRiskModelVersionService fakeModelVersions = mock(IRiskModelVersionService.class);
        when(fakeModelVersions.loadOnline(0L)).thenReturn(new OnlineModelArtifact(1L, 0L,
            FirstBatchCreditAdmissionCatalog.MODEL_ARTIFACT_URI, FirstBatchCreditAdmissionCatalog.ENGINE_VERSION,
            content, metadata));
        StrategyRegressionService regression = new StrategyRegressionService(JSON, fakeModelVersions,
            List.of(new ScorecardModelExecutor(JSON)));
        StrategyDefinition placeholder = FirstBatchCreditAdmissionCatalog.strategyDefinition(
            FirstBatchCreditAdmissionCatalog.STRATEGY_CODE, FirstBatchCreditAdmissionCatalog.STRATEGY_VERSION, 0L);
        CompiledStrategy compiled = new StrategyCompiler(JSON).compile(placeholder);
        return regression.execute(compiled, variables);
    }

    private Map<String, Object> stagedVariables() {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_HISTORY_FRAUD_COUNT, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_FACE_VERIFICATION_FAILED, false);
        variables.put(FraudScriptCatalog.SIGNAL_FACE_VERIFICATION_BOUNDARY, false);
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_FIELDS, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_IDENTITY_MISMATCH_SOURCES, "OCR,CUSTOMER_PROFILE");
        variables.put(FraudScriptCatalog.SIGNAL_KYC_PROVIDER, "KYNECT");
        variables.put(FraudScriptCatalog.SIGNAL_KYC_THRESHOLD_VERSION, "KYNECT-THRESHOLD-V1");
        variables.put(FraudScriptCatalog.SIGNAL_FACE_MATCH_SCORE, new BigDecimal("92"));
        variables.put(FraudScriptCatalog.SIGNAL_LIVENESS_SCORE, new BigDecimal("95"));
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYMENT_INFO_MISMATCH_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_INCOME_PROOF_MISMATCH_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYMENT_MISMATCH_FIELDS, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_INCOME_PROOF_MISMATCH_FIELDS, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_CONTACT_REUSE_COUNT, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_CONTACT_REUSE_WINDOW_DAYS, new BigDecimal("30"));
        variables.put(FraudScriptCatalog.SIGNAL_APPLICATION_DURATION_SECONDS, new BigDecimal("240"));
        variables.put(FraudScriptCatalog.SIGNAL_FIELD_CHANGE_COUNT, new BigDecimal("5"));
        variables.put(FraudScriptCatalog.SIGNAL_COPY_PASTE_COUNT, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_BATCH_SUBMIT_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_ENVIRONMENT_RISK_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_ROOTED_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_EMULATOR_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_PROXY_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_TAMPERED_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_HOOK_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_SENSOR_CONSISTENT_FLAG, true);
        variables.put(FraudScriptCatalog.SIGNAL_DEVICE_RISK_SCORE, new BigDecimal("5"));
        variables.put(com.folypay.risk.service.RelationVariableCodes.FIRST_DEGREE_COUNT, new BigDecimal("1"));
        variables.put(com.folypay.risk.service.RelationVariableCodes.SECOND_DEGREE_COUNT, BigDecimal.ZERO);
        variables.put(com.folypay.risk.service.RelationVariableCodes.SHARED_NODE_COUNT, BigDecimal.ZERO);
        variables.put(com.folypay.risk.service.RelationVariableCodes.DENSE_SUBGRAPH_SIZE, BigDecimal.ONE);
        variables.put(com.folypay.risk.service.RelationVariableCodes.RELATED_OVERDUE_RATE, BigDecimal.ZERO);
        variables.put(com.folypay.risk.service.RelationVariableCodes.RELATED_FRAUD_RATE, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_SHARED_RELATION_TYPES, "NONE");
        variables.put(FraudScriptCatalog.SIGNAL_SHARED_APPLY_COUNT_24H, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_RECENT_OVERDUE_COUNT_30D, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_NEW_CUSTOMER_FLAG, true);
        variables.put(FraudScriptCatalog.SIGNAL_FIRST_LOAN_FLAG, true);
        variables.put(FraudScriptCatalog.SIGNAL_APPLY_TO_LIMIT_RATIO, new BigDecimal("0.60"));
        variables.put(FraudScriptCatalog.SIGNAL_MULTI_CHANNEL_APPLY_24H, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_INSIDER_CONFIRMED_FLAG, false);
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_PASS_RATE_DEVIATION, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_BAD_RATE_DEVIATION, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_OFF_HOURS_OPERATION_COUNT_7D, BigDecimal.ZERO);
        variables.put(FraudScriptCatalog.SIGNAL_CUSTOMER_CONCENTRATION_RATIO, new BigDecimal("0.20"));
        variables.put(FraudScriptCatalog.SIGNAL_EMPLOYEE_REF_HASH, "employee-hash-001");
        variables.put(FraudScriptCatalog.SIGNAL_STORE_REF_HASH, "store-hash-001");
        variables.put("listScore", new BigDecimal("5"));
        variables.put("listLevel", "E");
        variables.put("listTier1HitCount", BigDecimal.ZERO);
        variables.put("listTier2HitCount", BigDecimal.ZERO);
        variables.put("listTier3HitCount", BigDecimal.ZERO);
        variables.put("listRecentHitDays", BigDecimal.ZERO);
        variables.put("listMaxSeverity", "LOW");
        variables.put("applyAmount", new BigDecimal("10000"));
        variables.put("productType", "CASH");
        variables.put("riskAmountLimit", new BigDecimal("8000"));
        variables.put("baseRate", new BigDecimal("0.12"));
        variables.put("riskPremium", new BigDecimal("0.01"));
        variables.put("bureau_score", new BigDecimal("650"));
        variables.put("debt_to_income_ratio", new BigDecimal("0.30"));
        variables.put("monthlyDebt", new BigDecimal("1000"));
        variables.put("monthlyIncome", new BigDecimal("15000"));
        variables.put("recent_apply_count_7d", BigDecimal.ZERO);
        variables.put("recent_apply_count_30d", BigDecimal.ONE);
        variables.put("recent_apply_amount_30d", new BigDecimal("5000"));
        variables.put("recent_apply_avg_per_day_30d", BigDecimal.ZERO);
        variables.put("multi_institution_count_30d", BigDecimal.ONE);
        variables.put("blacklist_hit", false);
        return variables;
    }

    private StrategyExecutionSnapshot stagedSnapshot(Long aCardModelVersionId, Long fraudModelVersionId,
                                                      Map<String, Object> variables) {
        CompiledStrategy compiled = new StrategyCompiler(JSON).compile(
            FirstBatchCreditAdmissionCatalog.strategyDefinition(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE,
                FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION, aCardModelVersionId,
                fraudModelVersionId));
        StrategyRegressionService regression = new StrategyRegressionService(JSON, modelVersionService,
            List.of(new ScorecardModelExecutor(JSON)));
        return regression.execute(compiled, variables);
    }

    private static final class Store {
        private final Map<Long, RiskVariable> variables = new LinkedHashMap<>();
        private final Map<String, RiskVariable> variableByCode = new LinkedHashMap<>();
        private final Map<Long, RiskVariableVersion> variableVersions = new LinkedHashMap<>();
        private final Map<String, RiskVariableVersion> versionByVarVersion = new LinkedHashMap<>();
        private final Map<Long, RiskVariableSet> sets = new LinkedHashMap<>();
        private final Map<String, RiskVariableSet> setByCodeVersion = new LinkedHashMap<>();
        private final Map<Long, RiskVariableSetItem> items = new LinkedHashMap<>();
        private final List<RiskVariableLineage> lineages = new ArrayList<>();
        private final Map<Long, RiskYDef> yDefs = new LinkedHashMap<>();
        private final Map<String, RiskYDef> yDefByCodeVersion = new LinkedHashMap<>();
        private final Map<Long, RiskModel> models = new LinkedHashMap<>();
        private final Map<String, RiskModel> modelByCode = new LinkedHashMap<>();
        private final Map<Long, RiskModelVersion> modelVersions = new LinkedHashMap<>();
        private final Map<String, RiskModelVersion> modelVersionByModelNo = new LinkedHashMap<>();
        private final Map<Long, RiskModelValidation> validations = new LinkedHashMap<>();
        private final Map<String, RiskModelValidation> validationByNo = new LinkedHashMap<>();
        private final Map<Long, RiskStrategy> strategies = new LinkedHashMap<>();
        private final Map<String, RiskStrategy> strategyByCode = new LinkedHashMap<>();
        private final Map<Long, RiskStrategyVersion> strategyVersions = new LinkedHashMap<>();
        private final Map<String, RiskStrategyVersion> strategyVersionByStrategyNo = new LinkedHashMap<>();
        private final Map<Long, RiskStrategyRelease> releases = new LinkedHashMap<>();
        private final Map<String, RiskStrategyRelease> releaseByNo = new LinkedHashMap<>();
        private final AtomicLong ids = new AtomicLong(5000);
        private RiskModelVersionServiceImpl modelVersionService;

        private List<RiskVariableSetItem> itemsBySetId(Long variableSetId) {
            return items.values().stream().filter(item -> variableSetId.equals(item.getVariableSetId())).toList();
        }

        private void seedBaseline() {
            RiskStrategy strategy = new RiskStrategy();
            strategy.setStrategyId(140001L);
            strategy.setStrategyCode(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE);
            strategy.setStrategyName("授信基线策略");
            strategy.setSceneCode(FirstBatchCreditAdmissionCatalog.SCENE_CODE);
            strategy.setStrategyType("DAG");
            strategy.setCurrentVersion("V1");
            strategy.setCurrentReleaseId(160001L);
            strategy.setOwnerId(1L);
            strategy.setStrategyStatus("ENABLED");
            strategy.setDelFlag("0");
            strategies.put(strategy.getStrategyId(), strategy);
            strategyByCode.put(strategy.getStrategyCode(), strategy);

            StrategyDefinitionCodec codec = new StrategyDefinitionCodec(JSON);
            Map<String, Object> reject = new LinkedHashMap<>();
            reject.put("ruleCode", "BASELINE_AMOUNT_REJECT");
            reject.put("condition", Map.of("kind", "COMPARISON", "variableCode", "applyAmount",
                "valueType", "DECIMAL", "operator", "LE", "operands", List.of(BigDecimal.ZERO)));
            reject.put("action", "REJECT");
            reject.put("reasonCode", "INVALID_APPLY_AMOUNT");
            Map<String, Object> pass = new LinkedHashMap<>();
            pass.put("ruleCode", "BASELINE_AUTO_PASS");
            pass.put("condition", Map.of("kind", "COMPARISON", "variableCode", "applyAmount",
                "valueType", "DECIMAL", "operator", "GT", "operands", List.of(BigDecimal.ZERO)));
            pass.put("action", "PASS");
            pass.put("reasonCode", "BASELINE_AUTO_PASS");
            pass.put("riskScore", 700);
            pass.put("riskGrade", "LOW");
            StrategyDefinition baseline = new StrategyDefinition("CREDIT_DEFAULT", "V1", "POLICY",
                List.of(new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(reject, pass))),
                    new StrategyNode("LIMIT", "LIMIT", Map.of("amountVariable", "applyAmount",
                        "limitVariable", "riskAmountLimit")),
                    new StrategyNode("PRICING", "PRICING", Map.of("baseRateVariable", "baseRate",
                        "riskPremiumVariable", "riskPremium"))),
                List.of(StrategyEdge.between("POLICY", "LIMIT"), StrategyEdge.between("LIMIT", "PRICING")));
            String baselineJson = codec.toJson(baseline);
            CompiledStrategy baselineCompiled = new StrategyCompiler(JSON).compile(codec.parse(baselineJson));
            RiskStrategyVersion version = new RiskStrategyVersion();
            version.setStrategyVersionId(150001L);
            version.setStrategyId(140001L);
            version.setVersionNo("V1");
            version.setVersionStatus("PUBLISHED");
            version.setDefinitionJson(baselineJson);
            version.setArtifactUri("db://strategies/CREDIT_DEFAULT/V1");
            version.setArtifactHash(baselineCompiled.artifactHash());
            version.setEngineVersion("ENGINE-1");
            version.setStaticCheckStatus("PASSED");
            version.setDependencyCheckStatus("PASSED");
            version.setRegressionStatus("PASSED");
            version.setDelFlag("0");
            strategyVersions.put(version.getStrategyVersionId(), version);
            strategyVersionByStrategyNo.put("CREDIT_DEFAULT:V1", version);

            RiskStrategyRelease release = new RiskStrategyRelease();
            release.setReleaseId(160001L);
            release.setReleaseNo("REL-CREDIT-DEFAULT-V1");
            release.setStrategyId(140001L);
            release.setStrategyVersionId(150001L);
            release.setSceneCode("CREDIT");
            release.setReleaseType("NEW");
            release.setReleaseMode("ONLINE");
            release.setTrafficRate(BigDecimal.valueOf(100));
            release.setGuardrailJson("{}");
            release.setApprovalStatus("APPROVED");
            release.setApprover("system-baseline");
            release.setSubmitter("system-baseline");
            release.setApprovalTime(LocalDateTime.of(2025, 1, 1, 0, 0));
            release.setReleaseStatus("ACTIVE");
            release.setEffectiveTime(LocalDateTime.of(2025, 1, 1, 0, 0));
            release.setActualStartTime(LocalDateTime.of(2025, 1, 1, 0, 0));
            release.setDelFlag("0");
            releases.put(release.getReleaseId(), release);
            releaseByNo.put(release.getReleaseNo(), release);
        }

        private static final Long FRAUD_MODEL_ID = 7100L;
        private static final Long FRAUD_MODEL_VERSION_ID = 7101L;

        private void seedFraudModel() {
            RiskModel model = new RiskModel();
            model.setModelId(FRAUD_MODEL_ID);
            model.setModelCode(FraudScorecardCatalog.MODEL_CODE);
            model.setModelName(FraudScorecardCatalog.MODEL_NAME);
            model.setModelPurpose(FraudScorecardCatalog.MODEL_PURPOSE);
            model.setSceneCode(FraudScorecardCatalog.SCENE_CODE);
            model.setAlgorithmType("SCORECARD");
            model.setModelStatus("DEPLOYED");
            model.setChampionVersionId(FRAUD_MODEL_VERSION_ID);
            model.setOwnerId(71L);
            model.setDelFlag("0");
            models.put(model.getModelId(), model);
            modelByCode.put(model.getModelCode(), model);

            String content = FraudScorecardCatalog.scorecardJson();
            String hash = EncryptUtils.encryptBySha256(content);
            RiskModelVersion version = new RiskModelVersion();
            version.setModelVersionId(FRAUD_MODEL_VERSION_ID);
            version.setModelId(FRAUD_MODEL_ID);
            version.setVersionNo(FraudScorecardCatalog.MODEL_VERSION);
            version.setVersionStatus("DEPLOYED");
            version.setApprovalStatus("APPROVED");
            version.setAlgorithmType("SCORECARD");
            version.setVariableSetId(1L);
            version.setVariableSetVersion("V1");
            version.setYDefId(1L);
            version.setArtifactType(FraudScorecardCatalog.ARTIFACT_TYPE);
            version.setArtifactUri(FraudScorecardCatalog.MODEL_ARTIFACT_URI);
            version.setArtifactHash(hash);
            version.setEngineVersion(FraudScorecardCatalog.ENGINE_VERSION);
            version.setConfigJson(content);
            version.setDeveloperId(71L);
            version.setApprovedBy(72L);
            version.setApprovedTime(NOW.minusDays(59));
            version.setDeployedTime(NOW.minusDays(58));
            version.setTrainingStartTime(NOW.minusDays(180));
            version.setTrainingEndTime(NOW.minusDays(100));
            version.setTrainingSampleCount(12000L);
            version.setDelFlag("0");
            modelVersions.put(version.getModelVersionId(), version);
            modelVersionByModelNo.put(version.getModelId() + ":" + version.getVersionNo(), version);

            RiskModelValidation validation = new RiskModelValidation();
            validation.setValidationId(ids.incrementAndGet());
            validation.setValidationNo("VAL-FRAUD-SCORE-CARD-V1-001");
            validation.setModelVersionId(FRAUD_MODEL_VERSION_ID);
            validation.setValidationType("INDEPENDENT");
            validation.setValidatorId(73L);
            validation.setDeveloperId(71L);
            validation.setIndependentFlag("Y");
            validation.setSampleScope("{\"productTypes\":[\"CASH\",\"INSTALLMENT\"]}");
            validation.setSampleStartTime(NOW.minusDays(90));
            validation.setSampleEndTime(NOW.minusDays(60));
            validation.setSampleCount(6000L);
            validation.setOotFlag("Y");
            validation.setDiscriminationMetric(new BigDecimal("0.42"));
            validation.setStabilityMetric(new BigDecimal("0.05"));
            validation.setCalibrationMetric(new BigDecimal("0.02"));
            validation.setMetricsJson("{\"auc\":0.84,\"minAuc\":0.72,\"ks\":0.42,\"minKs\":0.25,"
                + "\"psi\":0.05,\"maxPsi\":0.10,\"calibrationError\":0.02,\"maxCalibrationError\":0.05,"
                + "\"explanationCoverage\":0.95,\"minExplanationCoverage\":0.85,"
                + "\"fairnessGap\":0.03,\"maxFairnessGap\":0.08,\"artifactHash\":\"" + hash + "\"}");
            validation.setOotStatus("PASSED");
            validation.setDiscriminationStatus("PASSED");
            validation.setStabilityStatus("PASSED");
            validation.setCalibrationStatus("PASSED");
            validation.setExplainabilityStatus("PASSED");
            validation.setFairnessStatus("PASSED");
            validation.setValidationStatus("PASSED");
            validation.setReportUri("db://validation/FRAUD_SCORE_CARD/V1");
            validation.setReportHash("b".repeat(64));
            validation.setConclusion("反欺诈评分卡独立验证门禁通过");
            validation.setValidatedTime(NOW.minusDays(55));
            validation.setDelFlag("0");
            validations.put(validation.getValidationId(), validation);
            validationByNo.put(validation.getValidationNo(), validation);
        }

        private FirstBatchCreditAdmissionProvisioningService provisioning() {
            RiskVariableMapper variableMapper = variableMapper();
            RiskVariableVersionMapper versionMapper = versionMapper();
            RiskVariableSetMapper setMapper = setMapper();
            RiskVariableSetItemMapper itemMapper = itemMapper();
            RiskVariableLineageMapper lineageMapper = lineageMapper();
            VariableDependencyValidator variableDependencyValidator = new VariableDependencyValidator();
            RiskVariableLineageServiceImpl lineageService = new RiskVariableLineageServiceImpl(lineageMapper,
                versionMapper, variableMapper, variableDependencyValidator);
            RiskVariableVersionServiceImpl variableVersionService = new RiskVariableVersionServiceImpl(versionMapper,
                variableMapper, lineageMapper, variableDependencyValidator);
            RiskVariableSetServiceImpl variableSetService = new RiskVariableSetServiceImpl(setMapper, itemMapper,
                versionMapper, lineageService);
            CoreVariableInitializationService coreInitialization = new CoreVariableInitializationService(
                variableMapper, versionMapper, setMapper, itemMapper, lineageMapper, variableVersionService,
                variableSetService, lineageService);

            RiskYDefMapper yDefMapper = yDefMapper();
            RiskModelMapper modelMapper = modelMapper();
            RiskModelVersionMapper modelVersionMapper = modelVersionMapper();
            RiskModelValidationMapper validationMapper = validationMapper();
            RiskYDefServiceImpl yDefService = new RiskYDefServiceImpl(yDefMapper, modelVersionMapper,
                mock(RiskSampleLabelMapper.class));
            RiskModelServiceImpl modelService = new RiskModelServiceImpl(modelMapper, modelVersionMapper);
            modelVersionService = new RiskModelVersionServiceImpl(modelVersionMapper, modelMapper, yDefMapper,
                validationMapper, new ModelValidationGate(JSON));
            RiskModelValidationServiceImpl validationService = new RiskModelValidationServiceImpl(validationMapper,
                modelVersionMapper);

            RiskStrategyMapper strategyMapper = strategyMapper();
            RiskStrategyVersionMapper strategyVersionMapper = strategyVersionMapper();
            RiskStrategyReleaseMapper releaseMapper = releaseMapper();
            StrategyCompiler strategyCompiler = new StrategyCompiler(JSON);
            StrategyDefinitionCodec definitionCodec = new StrategyDefinitionCodec(JSON);
            StrategyDependencyValidator dependencyValidator = new StrategyDependencyValidator(variableMapper,
                versionMapper, setMapper, itemMapper, modelVersionMapper);
            StrategyRegressionService regressionService = new StrategyRegressionService(JSON, modelVersionService,
                List.of(new ScorecardModelExecutor(JSON)));
            RiskStrategyVersionServiceImpl strategyVersionService = new RiskStrategyVersionServiceImpl(
                strategyVersionMapper, strategyMapper, mock(IRiskStrategyNodeService.class), strategyCompiler,
                definitionCodec, dependencyValidator, regressionService);
            RiskStrategyReleaseServiceImpl releaseService = new RiskStrategyReleaseServiceImpl(releaseMapper,
                strategyMapper, strategyVersionMapper, strategyVersionService,
                new com.folypay.risk.core.strategy.StrategyReleaseSelector(),
                new com.folypay.risk.core.strategy.StrategyGuardrailEvaluator());
            FraudVariableInitializationService fraudInitialization = new FraudVariableInitializationService(
                variableMapper, versionMapper, setMapper, itemMapper, variableVersionService, variableSetService);
            FirstBatchCreditAdmissionProvisioningService service = new FirstBatchCreditAdmissionProvisioningService(
                coreInitialization, setMapper, itemMapper, variableSetService, yDefMapper, yDefService, modelMapper,
                modelService, modelVersionMapper, modelVersionService, validationMapper, validationService,
                strategyMapper, strategyVersionMapper, strategyVersionService, releaseMapper, releaseService,
                definitionCodec, strategyCompiler, JSON);
            ReflectionTestUtils.setField(service, "fraudVariableInitializationService", fraudInitialization);
            return service;
        }

        private RiskVariableMapper variableMapper() {
            RiskVariableMapper mapper = mock(RiskVariableMapper.class);
            when(mapper.selectByCode(anyString())).thenAnswer(inv -> variableByCode.get(inv.getArgument(0)));
            when(mapper.selectById(anyLong())).thenAnswer(inv -> variables.get(inv.getArgument(0)));
            when(mapper.insert(any(RiskVariable.class))).thenAnswer(inv -> {
                RiskVariable variable = inv.getArgument(0);
                if (variable.getVariableId() == null) {
                    variable.setVariableId(ids.incrementAndGet());
                }
                variables.put(variable.getVariableId(), variable);
                variableByCode.put(variable.getVariableCode(), variable);
                return 1;
            });
            when(mapper.updateById(any(RiskVariable.class))).thenAnswer(inv -> {
                RiskVariable variable = inv.getArgument(0);
                variables.put(variable.getVariableId(), variable);
                variableByCode.put(variable.getVariableCode(), variable);
                return 1;
            });
            return mapper;
        }

        private RiskVariableVersionMapper versionMapper() {
            RiskVariableVersionMapper mapper = mock(RiskVariableVersionMapper.class);
            when(mapper.selectById(anyLong())).thenAnswer(inv -> variableVersions.get(inv.getArgument(0)));
            when(mapper.selectByVersion(anyLong(), anyString())).thenAnswer(inv -> versionByVarVersion.get(
                inv.getArgument(0) + ":" + inv.getArgument(1)));
            when(mapper.selectByVariableId(anyLong())).thenAnswer(inv -> variableVersions.values().stream()
                .filter(version -> version.getVariableId().equals(inv.getArgument(0))).toList());
            when(mapper.insert(any(RiskVariableVersion.class))).thenAnswer(inv -> {
                RiskVariableVersion version = inv.getArgument(0);
                if (version.getVariableVersionId() == null) {
                    version.setVariableVersionId(ids.incrementAndGet());
                }
                variableVersions.put(version.getVariableVersionId(), version);
                versionByVarVersion.put(version.getVariableId() + ":" + version.getVersionNo(), version);
                return 1;
            });
            when(mapper.updateById(any(RiskVariableVersion.class))).thenAnswer(inv -> {
                RiskVariableVersion version = inv.getArgument(0);
                variableVersions.put(version.getVariableVersionId(), version);
                versionByVarVersion.put(version.getVariableId() + ":" + version.getVersionNo(), version);
                return 1;
            });
            return mapper;
        }

        private RiskVariableSetMapper setMapper() {
            RiskVariableSetMapper mapper = mock(RiskVariableSetMapper.class);
            when(mapper.selectByVersion(anyString(), anyString())).thenAnswer(inv -> setByCodeVersion.get(
                inv.getArgument(0) + ":" + inv.getArgument(1)));
            when(mapper.selectById(anyLong())).thenAnswer(inv -> sets.get(inv.getArgument(0)));
            when(mapper.insert(any(RiskVariableSet.class))).thenAnswer(inv -> {
                RiskVariableSet set = inv.getArgument(0);
                if (set.getVariableSetId() == null) {
                    set.setVariableSetId(ids.incrementAndGet());
                }
                sets.put(set.getVariableSetId(), set);
                setByCodeVersion.put(set.getSetCode() + ":" + set.getVersionNo(), set);
                return 1;
            });
            when(mapper.updateById(any(RiskVariableSet.class))).thenAnswer(inv -> {
                RiskVariableSet set = inv.getArgument(0);
                sets.put(set.getVariableSetId(), set);
                setByCodeVersion.put(set.getSetCode() + ":" + set.getVersionNo(), set);
                return 1;
            });
            return mapper;
        }

        private RiskVariableSetItemMapper itemMapper() {
            RiskVariableSetItemMapper mapper = mock(RiskVariableSetItemMapper.class);
            when(mapper.selectBySetId(anyLong())).thenAnswer(inv -> items.values().stream()
                .filter(item -> item.getVariableSetId().equals(inv.getArgument(0))).toList());
            when(mapper.insert(any(RiskVariableSetItem.class))).thenAnswer(inv -> {
                RiskVariableSetItem item = inv.getArgument(0);
                if (item.getItemId() == null) {
                    item.setItemId(ids.incrementAndGet());
                }
                items.put(item.getItemId(), item);
                return 1;
            });
            return mapper;
        }

        private RiskVariableLineageMapper lineageMapper() {
            RiskVariableLineageMapper mapper = mock(RiskVariableLineageMapper.class);
            when(mapper.selectGraph()).thenAnswer(inv -> new ArrayList<>(lineages));
            when(mapper.selectList(any())).thenAnswer(inv -> new ArrayList<>(lineages));
            when(mapper.insert(any(RiskVariableLineage.class))).thenAnswer(inv -> {
                RiskVariableLineage lineage = inv.getArgument(0);
                if (lineage.getLineageId() == null) {
                    lineage.setLineageId(ids.incrementAndGet());
                }
                lineages.add(lineage);
                return 1;
            });
            return mapper;
        }

        private RiskYDefMapper yDefMapper() {
            RiskYDefMapper mapper = mock(RiskYDefMapper.class);
            when(mapper.selectByCodeAndVersion(anyString(), anyString())).thenAnswer(inv -> yDefByCodeVersion.get(
                inv.getArgument(0) + ":" + inv.getArgument(1)));
            when(mapper.selectById(anyLong())).thenAnswer(inv -> yDefs.get(inv.getArgument(0)));
            when(mapper.insert(any(RiskYDef.class))).thenAnswer(inv -> {
                RiskYDef yDef = inv.getArgument(0);
                if (yDef.getYDefId() == null) {
                    yDef.setYDefId(ids.incrementAndGet());
                }
                yDefs.put(yDef.getYDefId(), yDef);
                yDefByCodeVersion.put(yDef.getYCode() + ":" + yDef.getVersionNo(), yDef);
                return 1;
            });
            when(mapper.updateById(any(RiskYDef.class))).thenAnswer(inv -> {
                RiskYDef yDef = inv.getArgument(0);
                yDefs.put(yDef.getYDefId(), yDef);
                yDefByCodeVersion.put(yDef.getYCode() + ":" + yDef.getVersionNo(), yDef);
                return 1;
            });
            return mapper;
        }

        private RiskModelMapper modelMapper() {
            RiskModelMapper mapper = mock(RiskModelMapper.class);
            when(mapper.selectByCode(anyString())).thenAnswer(inv -> modelByCode.get(inv.getArgument(0)));
            when(mapper.selectById(anyLong())).thenAnswer(inv -> models.get(inv.getArgument(0)));
            when(mapper.insert(any(RiskModel.class))).thenAnswer(inv -> {
                RiskModel model = inv.getArgument(0);
                if (model.getModelId() == null) {
                    model.setModelId(ids.incrementAndGet());
                }
                models.put(model.getModelId(), model);
                modelByCode.put(model.getModelCode(), model);
                return 1;
            });
            when(mapper.updateById(any(RiskModel.class))).thenAnswer(inv -> {
                RiskModel model = inv.getArgument(0);
                models.put(model.getModelId(), model);
                modelByCode.put(model.getModelCode(), model);
                return 1;
            });
            return mapper;
        }

        private RiskModelVersionMapper modelVersionMapper() {
            RiskModelVersionMapper mapper = mock(RiskModelVersionMapper.class);
            when(mapper.selectByModelAndVersion(anyLong(), anyString())).thenAnswer(inv -> modelVersionByModelNo.get(
                inv.getArgument(0) + ":" + inv.getArgument(1)));
            when(mapper.selectById(anyLong())).thenAnswer(inv -> modelVersions.get(inv.getArgument(0)));
            when(mapper.insert(any(RiskModelVersion.class))).thenAnswer(inv -> {
                RiskModelVersion version = inv.getArgument(0);
                if (version.getModelVersionId() == null) {
                    version.setModelVersionId(ids.incrementAndGet());
                }
                modelVersions.put(version.getModelVersionId(), version);
                modelVersionByModelNo.put(version.getModelId() + ":" + version.getVersionNo(), version);
                return 1;
            });
            when(mapper.updateById(any(RiskModelVersion.class))).thenAnswer(inv -> {
                RiskModelVersion version = inv.getArgument(0);
                modelVersions.put(version.getModelVersionId(), version);
                modelVersionByModelNo.put(version.getModelId() + ":" + version.getVersionNo(), version);
                return 1;
            });
            return mapper;
        }

        private RiskModelValidationMapper validationMapper() {
            RiskModelValidationMapper mapper = mock(RiskModelValidationMapper.class);
            when(mapper.selectByNo(anyString())).thenAnswer(inv -> validationByNo.get(inv.getArgument(0)));
            when(mapper.selectById(anyLong())).thenAnswer(inv -> validations.get(inv.getArgument(0)));
            when(mapper.selectList(any())).thenAnswer(inv -> {
                Object wrapper = inv.getArgument(0);
                if (wrapper instanceof com.baomidou.mybatisplus.core.conditions.AbstractWrapper<?, ?, ?> query) {
                    query.getSqlSegment();
                    java.util.Collection<Object> params = query.getParamNameValuePairs().values();
                    return validations.values().stream()
                        .filter(validation -> params.contains(validation.getModelVersionId())).toList();
                }
                return new ArrayList<>(validations.values());
            });
            when(mapper.insert(any(RiskModelValidation.class))).thenAnswer(inv -> {
                RiskModelValidation validation = inv.getArgument(0);
                if (validation.getValidationId() == null) {
                    validation.setValidationId(ids.incrementAndGet());
                }
                validations.put(validation.getValidationId(), validation);
                validationByNo.put(validation.getValidationNo(), validation);
                return 1;
            });
            return mapper;
        }

        private RiskStrategyMapper strategyMapper() {
            RiskStrategyMapper mapper = mock(RiskStrategyMapper.class);
            when(mapper.selectByCode(anyString())).thenAnswer(inv -> strategyByCode.get(inv.getArgument(0)));
            when(mapper.selectById(anyLong())).thenAnswer(inv -> strategies.get(inv.getArgument(0)));
            when(mapper.insert(any(RiskStrategy.class))).thenAnswer(inv -> {
                RiskStrategy strategy = inv.getArgument(0);
                if (strategy.getStrategyId() == null) {
                    strategy.setStrategyId(ids.incrementAndGet());
                }
                strategies.put(strategy.getStrategyId(), strategy);
                strategyByCode.put(strategy.getStrategyCode(), strategy);
                return 1;
            });
            when(mapper.updateById(any(RiskStrategy.class))).thenAnswer(inv -> {
                RiskStrategy strategy = inv.getArgument(0);
                strategies.put(strategy.getStrategyId(), strategy);
                strategyByCode.put(strategy.getStrategyCode(), strategy);
                return 1;
            });
            return mapper;
        }

        private RiskStrategyVersionMapper strategyVersionMapper() {
            RiskStrategyVersionMapper mapper = mock(RiskStrategyVersionMapper.class);
            when(mapper.selectByVersion(anyLong(), anyString())).thenAnswer(inv -> {
                RiskStrategy strategy = strategies.get(inv.getArgument(0));
                return strategy == null ? null
                    : strategyVersionByStrategyNo.get(strategy.getStrategyCode() + ":" + inv.getArgument(1));
            });
            when(mapper.selectByStrategyId(anyLong())).thenAnswer(inv -> {
                RiskStrategy strategy = strategies.get(inv.getArgument(0));
                if (strategy == null) {
                    return List.of();
                }
                return strategyVersions.values().stream()
                    .filter(version -> version.getStrategyId().equals(strategy.getStrategyId()))
                    .sorted(java.util.Comparator.comparing(RiskStrategyVersion::getStrategyVersionId))
                    .toList();
            });
            when(mapper.selectById(anyLong())).thenAnswer(inv -> strategyVersions.get(inv.getArgument(0)));
            when(mapper.insert(any(RiskStrategyVersion.class))).thenAnswer(inv -> {
                RiskStrategyVersion version = inv.getArgument(0);
                if (version.getStrategyVersionId() == null) {
                    version.setStrategyVersionId(ids.incrementAndGet());
                }
                strategyVersions.put(version.getStrategyVersionId(), version);
                RiskStrategy strategy = strategies.get(version.getStrategyId());
                String code = strategy == null ? String.valueOf(version.getStrategyId()) : strategy.getStrategyCode();
                strategyVersionByStrategyNo.put(code + ":" + version.getVersionNo(), version);
                return 1;
            });
            when(mapper.updateById(any(RiskStrategyVersion.class))).thenAnswer(inv -> {
                RiskStrategyVersion version = inv.getArgument(0);
                strategyVersions.put(version.getStrategyVersionId(), version);
                RiskStrategy strategy = strategies.get(version.getStrategyId());
                String code = strategy == null ? String.valueOf(version.getStrategyId()) : strategy.getStrategyCode();
                strategyVersionByStrategyNo.put(code + ":" + version.getVersionNo(), version);
                return 1;
            });
            return mapper;
        }

        private RiskStrategyReleaseMapper releaseMapper() {
            RiskStrategyReleaseMapper mapper = mock(RiskStrategyReleaseMapper.class);
            when(mapper.selectByReleaseNo(anyString())).thenAnswer(inv -> releaseByNo.get(inv.getArgument(0)));
            when(mapper.selectById(anyLong())).thenAnswer(inv -> releases.get(inv.getArgument(0)));
            when(mapper.insert(any(RiskStrategyRelease.class))).thenAnswer(inv -> {
                RiskStrategyRelease release = inv.getArgument(0);
                if (release.getReleaseId() == null) {
                    release.setReleaseId(ids.incrementAndGet());
                }
                releases.put(release.getReleaseId(), release);
                releaseByNo.put(release.getReleaseNo(), release);
                return 1;
            });
            when(mapper.updateById(any(RiskStrategyRelease.class))).thenAnswer(inv -> {
                RiskStrategyRelease release = inv.getArgument(0);
                releases.put(release.getReleaseId(), release);
                releaseByNo.put(release.getReleaseNo(), release);
                return 1;
            });
            when(mapper.selectActiveByStrategyId(anyLong())).thenAnswer(inv -> releases.values().stream()
                .filter(release -> release.getStrategyId().equals(inv.getArgument(0)))
                .filter(release -> "ACTIVE".equals(release.getReleaseStatus())
                    && "APPROVED".equals(release.getApprovalStatus()))
                .sorted(java.util.Comparator.comparing(RiskStrategyRelease::getReleaseId)).toList());
            return mapper;
        }
    }
}
