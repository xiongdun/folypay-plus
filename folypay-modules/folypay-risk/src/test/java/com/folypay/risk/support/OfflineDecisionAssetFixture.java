package com.folypay.risk.support;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.ConditionCanonicalizer;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.ValueType;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyEdge;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelValidationMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 通过真实 Mapper 准备已发布策略、冻结变量集和已批准模型制品。 */
public class OfflineDecisionAssetFixture {

    public static final long VARIABLE_SET_ID = 901L;
    public static final String VARIABLE_SET_VERSION = "VARIABLES-V1";
    public static final long MODEL_ID = 11L;
    private static final LocalDateTime EFFECTIVE_TIME = LocalDateTime.of(2025, 1, 1, 0, 0);
    private static final List<String> VARIABLE_CODES = List.of(
        "baseScore", "applyAmount", "loanAmount", "riskAmountLimit", "baseRate", "riskPremium");

    private final RiskStrategyMapper strategyMapper;
    private final RiskStrategyVersionMapper strategyVersionMapper;
    private final RiskStrategyReleaseMapper strategyReleaseMapper;
    private final RiskVariableMapper variableMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final RiskVariableSetMapper variableSetMapper;
    private final RiskVariableSetItemMapper variableSetItemMapper;
    private final RiskModelMapper modelMapper;
    private final RiskModelVersionMapper modelVersionMapper;
    private final RiskModelValidationMapper modelValidationMapper;
    private final JsonMapper jsonMapper;
    private final StrategyDefinitionCodec strategyCodec;

    public OfflineDecisionAssetFixture(RiskStrategyMapper strategyMapper,
                                       RiskStrategyVersionMapper strategyVersionMapper,
                                       RiskStrategyReleaseMapper strategyReleaseMapper,
                                       RiskVariableMapper variableMapper,
                                       RiskVariableVersionMapper variableVersionMapper,
                                       RiskVariableSetMapper variableSetMapper,
                                       RiskVariableSetItemMapper variableSetItemMapper,
                                       RiskModelMapper modelMapper,
                                       RiskModelVersionMapper modelVersionMapper,
                                       RiskModelValidationMapper modelValidationMapper,
                                       JsonMapper jsonMapper) {
        this.strategyMapper = strategyMapper;
        this.strategyVersionMapper = strategyVersionMapper;
        this.strategyReleaseMapper = strategyReleaseMapper;
        this.variableMapper = variableMapper;
        this.variableVersionMapper = variableVersionMapper;
        this.variableSetMapper = variableSetMapper;
        this.variableSetItemMapper = variableSetItemMapper;
        this.modelMapper = modelMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.modelValidationMapper = modelValidationMapper;
        this.jsonMapper = jsonMapper;
        this.strategyCodec = new StrategyDefinitionCodec(jsonMapper);
    }

    /** credit/loan 生命周期共用同一冻结变量集和真实 V1 评分卡。 */
    public void seedLifecycleAssets() {
        seedModelVersion(21L, "MODEL-V1");
        seedScene("CREDIT", 101L, 1001L, 2001L, 21L, "STRATEGY-V1", "applyAmount");
        seedScene("LOAN", 102L, 1002L, 2002L, 21L, "STRATEGY-V1", "loanAmount");
    }

    /** 同一场景保留两套真实策略和模型版本，初始仅 V1 发布生效。 */
    public void seedReplayAssets() {
        seedModelVersion(21L, "MODEL-V1");
        seedModelVersion(22L, "MODEL-V2");
        seedScene("CREDIT", 101L, 1001L, 2001L, 21L, "STRATEGY-V1", "applyAmount");
        seedScene("CREDIT", 101L, 1002L, 2002L, 22L, "STRATEGY-V2", "applyAmount");
        strategyReleaseMapper.updateById(release(2002L, 101L, 1002L, "CREDIT", "STOPPED"));
    }

    /** 将在线路由切换到 V2，不改变 V1 决策已固定的历史版本指针。 */
    public void activateV2() {
        RiskStrategyRelease v1 = strategyReleaseMapper.selectById(2001L);
        v1.setReleaseStatus("FINISHED");
        v1.setActualEndTime(LocalDateTime.now());
        strategyReleaseMapper.updateById(v1);
        RiskStrategyRelease v2 = strategyReleaseMapper.selectById(2002L);
        v2.setReleaseStatus("ACTIVE");
        v2.setActualStartTime(LocalDateTime.now());
        strategyReleaseMapper.updateById(v2);
        RiskStrategy strategy = strategyMapper.selectById(101L);
        strategy.setCurrentReleaseId(2002L);
        strategy.setCurrentVersion("STRATEGY-V2");
        strategyMapper.updateById(strategy);
    }

    public String modelContent(String modelVersion) {
        int base = "MODEL-V1".equals(modelVersion) ? 100 : 200;
        int bin = "MODEL-V1".equals(modelVersion) ? 10 : 20;
        return """
            {"baseScore":%d,"scale":2,"roundingMode":"HALF_UP",
             "variables":[{"code":"baseScore","weight":1,
               "missing":{"action":"USE_SCORE","score":0,"reasonCode":"MISSING"},
               "bins":[{"code":"ALL","lower":0,"upper":1000,"score":%d,"reasonCode":"SCORED"}]}],
             "grades":[{"grade":"LOW","lower":0,"upper":1000}]}
            """.formatted(base, bin);
    }

    private void seedScene(String sceneCode, long strategyId, long strategyVersionId, long releaseId,
                           long modelVersionId, String versionNo, String amountVariable) {
        seedVariableSet();
        if (strategyMapper.selectById(strategyId) == null) {
            RiskStrategy strategy = new RiskStrategy();
            strategy.setStrategyId(strategyId);
            strategy.setStrategyCode("H2_" + sceneCode);
            strategy.setStrategyName("H2 " + sceneCode);
            strategy.setSceneCode(sceneCode);
            strategy.setStrategyType("STANDARD");
            strategy.setCurrentVersion(versionNo);
            strategy.setCurrentReleaseId(releaseId);
            strategy.setOwnerId(1L);
            strategy.setStrategyStatus("ENABLED");
            strategyMapper.insert(strategy);
        }
        String definition = strategyDefinition(sceneCode, versionNo, modelVersionId, amountVariable);
        CompiledStrategy compiled = new StrategyCompiler().compile(strategyCodec.parse(definition));
        RiskStrategyVersion version = new RiskStrategyVersion();
        version.setStrategyVersionId(strategyVersionId);
        version.setStrategyId(strategyId);
        version.setVersionNo(versionNo);
        version.setVersionStatus("PUBLISHED");
        version.setDefinitionJson(definition);
        version.setArtifactUri("memory://strategies/" + sceneCode + "/" + versionNo);
        version.setArtifactHash(compiled.artifactHash());
        version.setEngineVersion("ENGINE-1");
        version.setVariableSetId(VARIABLE_SET_ID);
        version.setVariableSetVersion(VARIABLE_SET_VERSION);
        version.setStaticCheckStatus("PASSED");
        version.setDependencyCheckStatus("PASSED");
        version.setRegressionStatus("PASSED");
        version.setPublishedTime(EFFECTIVE_TIME);
        strategyVersionMapper.insert(version);
        strategyReleaseMapper.insert(release(releaseId, strategyId, strategyVersionId, sceneCode, "ACTIVE"));
    }

    private RiskStrategyRelease release(long releaseId, long strategyId, long strategyVersionId,
                                        String sceneCode, String status) {
        RiskStrategyRelease release = new RiskStrategyRelease();
        release.setReleaseId(releaseId);
        release.setReleaseNo("H2-RELEASE-" + releaseId);
        release.setStrategyId(strategyId);
        release.setStrategyVersionId(strategyVersionId);
        release.setSceneCode(sceneCode);
        release.setReleaseType("NEW");
        release.setReleaseMode("ONLINE");
        release.setTrafficRate(new BigDecimal("100"));
        release.setGuardrailJson("{}");
        release.setApprovalStatus("APPROVED");
        release.setApprover("offline-approver");
        release.setApprovalTime(EFFECTIVE_TIME);
        release.setReleaseStatus(status);
        release.setEffectiveTime(EFFECTIVE_TIME);
        release.setActualStartTime("ACTIVE".equals(status) ? EFFECTIVE_TIME : null);
        return release;
    }

    private String strategyDefinition(String sceneCode, String versionNo, long modelVersionId, String amountVariable) {
        Map<String, Object> pass = new LinkedHashMap<>();
        pass.put("ruleCode", "BASE_SCORE_PASS");
        pass.put("condition", condition(ComparisonCondition.of("baseScore", ValueType.DECIMAL,
            ConditionOperator.GE, "700")));
        pass.put("action", "PASS");
        pass.put("reasonCode", "BASE_SCORE_PASS");
        pass.put("riskGrade", "LOW");
        Map<String, Object> manual = new LinkedHashMap<>();
        manual.put("ruleCode", "BASE_SCORE_MANUAL");
        manual.put("condition", condition(ComparisonCondition.of("baseScore", ValueType.DECIMAL,
            ConditionOperator.LT, "700")));
        manual.put("action", "MANUAL");
        manual.put("reasonCode", "BASE_SCORE_MANUAL");
        manual.put("riskGrade", "MEDIUM");
        StrategyNode policy = new StrategyNode("POLICY", "RULE_SET", Map.of("rules", List.of(pass, manual)));
        StrategyNode model = new StrategyNode("FRAUD_MODEL", "MODEL", Map.of(
            "modelVersionId", modelVersionId, "inputVariables", List.of("baseScore"),
            "scoreTarget", "RISK", "onFailure", "FAIL"));
        StrategyNode limit = new StrategyNode("LIMIT", "LIMIT", Map.of(
            "amountVariable", amountVariable, "limitVariable", "riskAmountLimit"));
        StrategyNode pricing = new StrategyNode("PRICING", "PRICING", Map.of(
            "baseRateVariable", "baseRate", "riskPremiumVariable", "riskPremium"));
        return strategyCodec.toJson(new StrategyDefinition("H2_" + sceneCode, versionNo, "POLICY",
            List.of(policy, model, limit, pricing), List.of(
                StrategyEdge.between("POLICY", "FRAUD_MODEL"),
                StrategyEdge.between("FRAUD_MODEL", "LIMIT"),
                StrategyEdge.between("LIMIT", "PRICING"))));
    }

    private Map<String, Object> condition(ComparisonCondition condition) {
        return ConditionCanonicalizer.canonicalize(condition);
    }

    private void seedVariableSet() {
        if (variableSetMapper.selectById(VARIABLE_SET_ID) != null) {
            return;
        }
        RiskVariableSet set = new RiskVariableSet();
        set.setVariableSetId(VARIABLE_SET_ID);
        set.setSetCode("H2_OFFLINE_VARIABLES");
        set.setSetName("H2 offline variables");
        set.setVersionNo(VARIABLE_SET_VERSION);
        set.setPurpose("STRATEGY");
        set.setOwnerId(1L);
        set.setVersionStatus("PUBLISHED");
        variableSetMapper.insert(set);
        for (int index = 0; index < VARIABLE_CODES.size(); index++) {
            String code = VARIABLE_CODES.get(index);
            long variableId = 500L + index;
            long variableVersionId = 600L + index;
            RiskVariable variable = new RiskVariable();
            variable.setVariableId(variableId);
            variable.setVariableCode(code);
            variable.setVariableName(code);
            variable.setDataType("NUMBER");
            variable.setSourceType("CONTEXT");
            variable.setCurrentVersion("VARIABLE-1");
            variable.setVariableStatus("ENABLED");
            variableMapper.insert(variable);
            RiskVariableVersion version = new RiskVariableVersion();
            version.setVariableVersionId(variableVersionId);
            version.setVariableId(variableId);
            version.setVersionNo("VARIABLE-1");
            version.setSourceType("CONTEXT");
            version.setSourceCode(code);
            version.setDataType("NUMBER");
            version.setCalcLogic("{}");
            version.setEngineVersion("ENGINE-1");
            version.setVersionStatus("PUBLISHED");
            version.setEffectiveTime(EFFECTIVE_TIME);
            variableVersionMapper.insert(version);
            RiskVariableSetItem item = new RiskVariableSetItem();
            item.setItemId(700L + index);
            item.setVariableSetId(VARIABLE_SET_ID);
            item.setVariableId(variableId);
            item.setVariableVersionId(variableVersionId);
            item.setVariableCode(code);
            item.setVariableVersion("VARIABLE-1");
            item.setSortNo(index + 1);
            item.setRequiredFlag("baseScore".equals(code) ? "Y" : "N");
            item.setMissingPolicy("FAIL");
            variableSetItemMapper.insert(item);
        }
    }

    private void seedModelVersion(long modelVersionId, String versionNo) {
        if (modelMapper.selectById(MODEL_ID) == null) {
            RiskModel model = new RiskModel();
            model.setModelId(MODEL_ID);
            model.setModelCode("FRAUD");
            model.setModelName("H2 fraud scorecard");
            model.setModelPurpose("FRAUD");
            model.setSceneCode("CREDIT");
            model.setAlgorithmType("SCORECARD");
            model.setCurrentVersion(versionNo);
            model.setChampionVersionId(modelVersionId);
            model.setOwnerId(1L);
            model.setModelStatus("DEPLOYED");
            modelMapper.insert(model);
        }
        String content = modelContent(versionNo);
        String artifactHash = EncryptUtils.encryptBySha256(content);
        RiskModelVersion version = new RiskModelVersion();
        version.setModelVersionId(modelVersionId);
        version.setModelId(MODEL_ID);
        version.setVersionNo(versionNo);
        version.setVersionStatus("DEPLOYED");
        version.setAlgorithmType("SCORECARD");
        version.setVariableSetId(VARIABLE_SET_ID);
        version.setVariableSetVersion(VARIABLE_SET_VERSION);
        version.setArtifactType("JSON");
        version.setArtifactUri("memory://models/FRAUD/" + versionNo);
        version.setArtifactHash(artifactHash);
        version.setArtifactSize((long) content.length());
        version.setEngineVersion("ENGINE-1");
        version.setConfigJson(content);
        version.setDeveloperId(71L);
        version.setTrainingStartTime(LocalDateTime.now().minusDays(300));
        version.setTrainingEndTime(LocalDateTime.now().minusDays(200));
        version.setTrainingSampleCount(10000L);
        version.setApprovalStatus("APPROVED");
        version.setApprovedBy(72L);
        version.setApprovedTime(LocalDateTime.now().minusDays(80));
        version.setApprovalOpinion("offline approved");
        version.setDeployedTime(LocalDateTime.now().minusDays(79));
        modelVersionMapper.insert(version);
        seedValidation(modelVersionId, artifactHash);
    }

    private void seedValidation(long modelVersionId, String artifactHash) {
        RiskModelValidation validation = new RiskModelValidation();
        validation.setValidationId(modelVersionId + 1000L);
        validation.setValidationNo("H2-VALIDATION-" + modelVersionId);
        validation.setModelVersionId(modelVersionId);
        validation.setValidationType("INDEPENDENT");
        validation.setValidatorId(72L);
        validation.setDeveloperId(71L);
        validation.setIndependentFlag("Y");
        validation.setSampleStartTime(LocalDateTime.now().minusDays(100));
        validation.setSampleEndTime(LocalDateTime.now().minusDays(90));
        validation.setSampleCount(5000L);
        validation.setOotFlag("Y");
        validation.setDiscriminationMetric(new BigDecimal("0.45"));
        validation.setStabilityMetric(new BigDecimal("0.05"));
        validation.setCalibrationMetric(new BigDecimal("0.01"));
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("artifactHash", artifactHash);
        metrics.put("auc", new BigDecimal("0.85"));
        metrics.put("minAuc", new BigDecimal("0.70"));
        metrics.put("ks", new BigDecimal("0.45"));
        metrics.put("minKs", new BigDecimal("0.20"));
        metrics.put("psi", new BigDecimal("0.05"));
        metrics.put("maxPsi", new BigDecimal("0.10"));
        metrics.put("calibrationError", new BigDecimal("0.01"));
        metrics.put("maxCalibrationError", new BigDecimal("0.05"));
        metrics.put("explanationCoverage", new BigDecimal("0.95"));
        metrics.put("minExplanationCoverage", new BigDecimal("0.80"));
        metrics.put("fairnessGap", new BigDecimal("0.02"));
        metrics.put("maxFairnessGap", new BigDecimal("0.10"));
        validation.setMetricsJson(jsonMapper.writeValueAsString(metrics));
        validation.setOotStatus("PASSED");
        validation.setDiscriminationStatus("PASSED");
        validation.setStabilityStatus("PASSED");
        validation.setCalibrationStatus("PASSED");
        validation.setExplainabilityStatus("PASSED");
        validation.setFairnessStatus("PASSED");
        validation.setValidationStatus("PASSED");
        validation.setReportUri("memory://validation/" + modelVersionId);
        validation.setReportHash("a".repeat(64));
        validation.setConclusion("H2 independent validation passed");
        validation.setValidatedTime(LocalDateTime.now().minusDays(81));
        modelValidationMapper.insert(validation);
    }
}
