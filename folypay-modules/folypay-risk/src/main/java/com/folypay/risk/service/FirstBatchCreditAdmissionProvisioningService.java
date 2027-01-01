package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.strategy.FirstBatchCreditAdmissionCatalog;
import com.folypay.risk.core.strategy.FraudScorecardCatalog;
import com.folypay.risk.core.strategy.FraudScriptCatalog;
import com.folypay.risk.core.variable.FraudVariableCatalog;
import com.folypay.risk.core.strategy.FirstBatchCreditAdmissionCatalog.VariablePolicy;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyRegressionReport;
import com.folypay.risk.core.strategy.StrategyRegressionSample;
import com.folypay.risk.domain.RiskModel;
import com.folypay.risk.domain.RiskModelValidation;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskStrategy;
import com.folypay.risk.domain.RiskStrategyRelease;
import com.folypay.risk.domain.RiskStrategyVersion;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskModelBo;
import com.folypay.risk.domain.bo.RiskModelValidationBo;
import com.folypay.risk.domain.bo.RiskModelVersionBo;
import com.folypay.risk.domain.bo.RiskStrategyReleaseBo;
import com.folypay.risk.domain.bo.RiskStrategyVersionBo;
import com.folypay.risk.domain.bo.RiskYDefBo;
import com.folypay.risk.domain.vo.RiskModelValidationVo;
import com.folypay.risk.domain.vo.RiskModelVersionVo;
import com.folypay.risk.domain.vo.RiskModelVo;
import com.folypay.risk.domain.vo.RiskStrategyReleaseVo;
import com.folypay.risk.domain.vo.RiskStrategyVersionVo;
import com.folypay.risk.domain.vo.RiskVariableSetVo;
import com.folypay.risk.domain.vo.RiskYDefVo;
import com.folypay.risk.mapper.RiskModelMapper;
import com.folypay.risk.mapper.RiskModelValidationMapper;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskStrategyMapper;
import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
import com.folypay.risk.mapper.RiskStrategyVersionMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 首批准入资产发布编排：幂等初始化变量集、Y定义、A卡评分卡、准入策略V2及影子发布，
 * 不替换当前基线冠军，后续灰度/全量/回滚均由既有发布与审批流程完成。
 */
@Service
@RequiredArgsConstructor
public class FirstBatchCreditAdmissionProvisioningService {

    private static final String MODEL_VERSION = FirstBatchCreditAdmissionCatalog.MODEL_VERSION;
    private static final String STRATEGY_VERSION = FirstBatchCreditAdmissionCatalog.STRATEGY_VERSION;
    private static final Set<String> MODEL_EDITABLE_STATUSES = Set.of("DRAFT", "VALIDATING", "PENDING_APPROVAL");
    private static final Set<String> MODEL_FINAL_STATUSES = Set.of("REJECTED", "RETIRED");
    private static final Set<String> STRATEGY_EDITABLE_STATUSES = Set.of("DRAFT", "REJECTED", "VALIDATING");
    private static final Set<String> STRATEGY_FROZEN_STATUSES = Set.of("APPROVED", "PUBLISHED");
    private static final Set<String> RELEASE_FINAL_STATUSES = Set.of("STOPPED", "ROLLED_BACK", "FINISHED");

    private final CoreVariableInitializationService coreVariableInitializationService;
    private final RiskVariableSetMapper variableSetMapper;
    private final RiskVariableSetItemMapper variableSetItemMapper;
    private final IRiskVariableSetService variableSetService;
    private final RiskYDefMapper yDefMapper;
    private final IRiskYDefService yDefService;
    private final RiskModelMapper modelMapper;
    private final IRiskModelService modelService;
    private final RiskModelVersionMapper modelVersionMapper;
    private final IRiskModelVersionService modelVersionService;
    private final RiskModelValidationMapper validationMapper;
    private final IRiskModelValidationService validationService;
    private final RiskStrategyMapper strategyMapper;
    private final RiskStrategyVersionMapper strategyVersionMapper;
    private final IRiskStrategyVersionService strategyVersionService;
    private final RiskStrategyReleaseMapper releaseMapper;
    private final IRiskStrategyReleaseService releaseService;
    private final StrategyDefinitionCodec definitionCodec;
    private final StrategyCompiler strategyCompiler;
    private final JsonMapper jsonMapper;

    @Autowired(required = false)
    private FraudVariableInitializationService fraudVariableInitializationService;

    /**
     * 幂等初始化授信准入合并变量集：先确保核心变量与反欺诈变量已发布，再创建
     * {@code CREDIT_ADMISSION_VARIABLES} 合并新版本（包含授信准入策略变量与反欺诈变量定义），
     * 不修改已冻结的历史版本。
     *
     * @return 合并变量集ID、版本号、制品哈希与变量数量
     */
    @Transactional(rollbackFor = Exception.class)
    public MergedVariableSetResult initializeCreditAdmissionMergedVariables() {
        if (fraudVariableInitializationService == null) {
            throw new ServiceException("反欺诈变量初始化服务未配置，无法初始化合并变量集");
        }
        CoreVariableInitializationService.InitializationResult core = coreVariableInitializationService.initialize();
        FraudVariableInitializationService.InitializationResult fraud = fraudVariableInitializationService.initialize();
        return ensureMergedVariableSet(core, fraud);
    }

    private MergedVariableSetResult ensureMergedVariableSet(
        CoreVariableInitializationService.InitializationResult core,
        FraudVariableInitializationService.InitializationResult fraud) {
        String setCode = FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE;
        String versionNo = FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION;
        RiskVariableSet variableSet = variableSetMapper.selectByVersion(setCode, versionNo);
        boolean created = false;
        if (variableSet == null) {
            variableSet = new RiskVariableSet();
            variableSet.setVariableSetId(IdWorker.getId());
            variableSet.setSetCode(setCode);
            variableSet.setSetName(FirstBatchCreditAdmissionCatalog.VARIABLE_SET_NAME + "（含反欺诈）");
            variableSet.setVersionNo(versionNo);
            variableSet.setPurpose("STRATEGY");
            variableSet.setVersionStatus("DRAFT");
            variableSet.setArtifactHash("");
            variableSet.setDescription("授信准入与反欺诈合并冻结变量集，覆盖授信准入变量与反欺诈信号变量");
            variableSet.setRemark("CREDIT_FRAUD_MERGED");
            variableSet.setDelFlag("0");
            if (variableSetMapper.insert(variableSet) <= 0) {
                throw new ServiceException("授信准入合并变量集保存失败: " + setCode);
            }
            created = true;
        }
        List<MergedVariable> merged = mergedVariables(core, fraud);
        Map<String, RiskVariableSetItem> existingByCode = new LinkedHashMap<>();
        List<RiskVariableSetItem> existing = variableSetItemMapper.selectBySetId(variableSet.getVariableSetId());
        if (existing != null) {
            existing.forEach(item -> existingByCode.put(item.getVariableCode(), item));
        }
        Set<String> expectedCodes = merged.stream().map(MergedVariable::code)
            .collect(java.util.stream.Collectors.toSet());
        if (!expectedCodes.containsAll(existingByCode.keySet())) {
            throw new ServiceException("已存在授信合并变量集包含契约外变量: " + setCode + ":" + versionNo);
        }
        for (int index = 0; index < merged.size(); index++) {
            MergedVariable variable = merged.get(index);
            RiskVariableSetItem item = existingByCode.get(variable.code());
            if (item != null) {
                validateMergedVariableItem(item, variable, versionNo);
                continue;
            }
            if (!created && "PUBLISHED".equals(variableSet.getVersionStatus())) {
                throw new ServiceException("已发布授信合并变量集缺少变量定义: " + variable.code());
            }
            RiskVariableSetItem createdItem = new RiskVariableSetItem();
            createdItem.setItemId(IdWorker.getId());
            createdItem.setVariableSetId(variableSet.getVariableSetId());
            createdItem.setVariableId(variable.variableId());
            createdItem.setVariableVersionId(variable.variableVersionId());
            createdItem.setVariableCode(variable.code());
            createdItem.setVariableVersion(variable.variableVersion());
            createdItem.setAliasName(variable.code());
            createdItem.setSortNo(index + 1);
            createdItem.setRequiredFlag(variable.requiredFlag());
            createdItem.setMissingPolicy(variable.missingPolicy());
            createdItem.setDelFlag("0");
            if (variableSetItemMapper.insert(createdItem) <= 0) {
                throw new ServiceException("授信合并变量集明细保存失败: " + variable.code());
            }
        }
        RiskVariableSetVo published = null;
        if (!"PUBLISHED".equals(variableSet.getVersionStatus())) {
            published = variableSetService.publish(variableSet.getVariableSetId());
        }
        RiskVariableSet reloaded = variableSetMapper.selectById(variableSet.getVariableSetId());
        String hash = reloaded != null && StringUtils.isNotBlank(reloaded.getArtifactHash())
            ? reloaded.getArtifactHash() : published == null ? "" : published.getArtifactHash();
        if (StringUtils.isBlank(hash)) {
            throw new ServiceException("授信合并变量集发布后缺少冻结制品哈希");
        }
        return new MergedVariableSetResult(variableSet.getVariableSetId(), versionNo, hash, merged.size());
    }

    private List<MergedVariable> mergedVariables(CoreVariableInitializationService.InitializationResult core,
                                                 FraudVariableInitializationService.InitializationResult fraud) {
        List<MergedVariable> merged = new ArrayList<>();
        Set<String> added = new java.util.HashSet<>();
        for (VariablePolicy policy : FirstBatchCreditAdmissionCatalog.variablePolicies()) {
            Long variableId = core.variableIdsByCode().get(policy.code());
            Long versionId = core.versionIdsByCode().get(policy.code());
            if (variableId == null || versionId == null) {
                throw new ServiceException("授信合并变量集引用了未初始化授信变量: " + policy.code());
            }
            merged.add(new MergedVariable(policy.code(), variableId, versionId,
                com.folypay.risk.core.variable.CoreVariableCatalog.INITIAL_VERSION,
                policy.requiredFlag(), policy.missingPolicy()));
            added.add(policy.code());
        }
        for (FraudVariableCatalog.FraudVariableDefinition definition : FraudVariableCatalog.definitions()) {
            if (!added.add(definition.variableCode())) {
                continue;
            }
            Long variableId = fraud.variableIdsByCode().get(definition.variableCode());
            Long versionId = fraud.versionIdsByCode().get(definition.variableCode());
            if (variableId == null || versionId == null) {
                throw new ServiceException("授信合并变量集引用了未初始化反欺诈变量: " + definition.variableCode());
            }
            merged.add(new MergedVariable(definition.variableCode(), variableId, versionId,
                FraudVariableCatalog.INITIAL_VERSION, definition.requiredFlag(), definition.missingPolicy()));
        }
        return merged;
    }

    private void validateMergedVariableItem(RiskVariableSetItem item, MergedVariable expected, String versionNo) {
        if (!Objects.equals(expected.requiredFlag(), item.getRequiredFlag())
            || !Objects.equals(expected.missingPolicy(), item.getMissingPolicy())
            || !expected.variableVersion().equals(item.getVariableVersion())
            || !Objects.equals(expected.variableId(), item.getVariableId())
            || !Objects.equals(expected.variableVersionId(), item.getVariableVersionId())) {
            throw new ServiceException("已存在授信合并变量集定义与当前配置不一致: " + expected.code()
                + " @" + versionNo);
        }
    }

    private record MergedVariable(String code, Long variableId, Long variableVersionId,
                                  String variableVersion, String requiredFlag, String missingPolicy) {
    }

    /** 仅准备授信候选草稿，不创建验证、审批、部署或发布记录。 */
    @Transactional(rollbackFor = Exception.class)
    public CandidateDraftResult prepareCandidateDraft(CandidateRegistration registration) {
        if (registration == null || registration.developerId() == null || registration.trainingStartTime() == null
            || registration.trainingEndTime() == null
            || !registration.trainingStartTime().isBefore(registration.trainingEndTime())
            || registration.trainingSampleCount() == null || registration.trainingSampleCount() <= 0) {
            throw new ServiceException("候选模型开发负责人、训练起止时间和正数训练样本量不能为空");
        }
        CoreVariableInitializationService.InitializationResult initialized = coreVariableInitializationService.initialize();
        VariableSetResult variableSet = ensureVariableSet(initialized);
        Long yDefId = ensureYDef();
        CandidateModelResult model = ensureCandidateModelDraft(registration, variableSet.variableSetId(), yDefId);
        CandidateStrategyResult strategy = ensureCandidateStrategyDraft(model.modelVersionId());
        return new CandidateDraftResult(variableSet.variableSetId(), FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION,
            yDefId, model.modelId(), model.modelVersionId(), model.modelArtifactHash(), model.modelStatus(),
            strategy.strategyId(), strategy.strategyVersionId(), strategy.strategyStatus());
    }

    private CandidateModelResult ensureCandidateModelDraft(CandidateRegistration registration, Long variableSetId,
                                                            Long yDefId) {
        RiskModel model = modelMapper.selectByCode(FirstBatchCreditAdmissionCatalog.MODEL_CODE);
        Long modelId;
        if (model == null) {
            RiskModelBo bo = new RiskModelBo();
            bo.setModelCode(FirstBatchCreditAdmissionCatalog.MODEL_CODE);
            bo.setModelName(FirstBatchCreditAdmissionCatalog.MODEL_NAME);
            bo.setModelPurpose(FirstBatchCreditAdmissionCatalog.MODEL_PURPOSE);
            bo.setSceneCode(FirstBatchCreditAdmissionCatalog.SCENE_CODE);
            bo.setAlgorithmType("SCORECARD");
            bo.setOwnerId(registration.developerId());
            bo.setDescription("现金消费贷与消费分期授信准入A卡候选草稿");
            bo.setRemark("CANDIDATE_DRAFT");
            RiskModelVo registered = modelService.register(bo);
            modelId = registered != null && registered.getModelId() != null ? registered.getModelId() : bo.getModelId();
        } else {
            if (!FirstBatchCreditAdmissionCatalog.SCENE_CODE.equals(model.getSceneCode())
                || !"SCORECARD".equalsIgnoreCase(model.getAlgorithmType())
                || "RETIRED".equals(model.getModelStatus())) {
                throw new ServiceException("已有A卡模型主档与候选契约不一致或已退役");
            }
            modelId = model.getModelId();
        }
        if (modelId == null) {
            throw new ServiceException("A卡候选模型主档保存后缺少ID");
        }
        String artifactContent = FirstBatchCreditAdmissionCatalog.candidateScorecardJsonStrictMissing();
        String artifactHash = EncryptUtils.encryptBySha256(artifactContent);
        RiskModelVersion existing = modelVersionMapper.selectByModelAndVersion(modelId, MODEL_VERSION);
        if (existing != null) {
            if (!artifactHash.equalsIgnoreCase(existing.getArtifactHash())
                || !java.util.Objects.equals(variableSetId, existing.getVariableSetId())
                || MODEL_FINAL_STATUSES.contains(existing.getVersionStatus())) {
                throw new ServiceException("已存在A卡V1版本与候选草稿契约不一致或已退役");
            }
            return new CandidateModelResult(modelId, existing.getModelVersionId(), artifactHash, existing.getVersionStatus());
        }
        RiskModelVersionBo bo = new RiskModelVersionBo();
        bo.setModelId(modelId);
        bo.setVersionNo(MODEL_VERSION);
        bo.setAlgorithmType("SCORECARD");
        bo.setVariableSetId(variableSetId);
        bo.setVariableSetVersion(FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION);
        bo.setYDefId(yDefId);
        bo.setArtifactType(FirstBatchCreditAdmissionCatalog.ARTIFACT_TYPE);
        bo.setArtifactUri(FirstBatchCreditAdmissionCatalog.MODEL_ARTIFACT_URI);
        bo.setArtifactHash(artifactHash);
        bo.setEngineVersion(FirstBatchCreditAdmissionCatalog.ENGINE_VERSION);
        bo.setConfigJson(artifactContent);
        bo.setDeveloperId(registration.developerId());
        bo.setTrainingScope(registration.trainingScope());
        bo.setTrainingStartTime(registration.trainingStartTime());
        bo.setTrainingEndTime(registration.trainingEndTime());
        bo.setTrainingSampleCount(registration.trainingSampleCount());
        bo.setRemark("授信准入A卡候选草稿，未验证未部署");
        RiskModelVersionVo created = modelVersionService.createNewVersion(bo);
        Long versionId = created != null && created.getModelVersionId() != null ? created.getModelVersionId()
            : bo.getModelVersionId();
        return new CandidateModelResult(modelId, versionId, artifactHash,
            created != null ? created.getVersionStatus() : "DRAFT");
    }

    private CandidateStrategyResult ensureCandidateStrategyDraft(Long modelVersionId) {
        RiskStrategy strategy = strategyMapper.selectByCode(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE);
        if (strategy == null) {
            throw new ServiceException("授信基线策略不存在，无法创建候选草稿");
        }
        if (!FirstBatchCreditAdmissionCatalog.SCENE_CODE.equals(strategy.getSceneCode())) {
            throw new ServiceException("授信基线策略场景不是CREDIT");
        }
        RiskStrategyVersion baseline = strategyVersionMapper.selectByVersion(strategy.getStrategyId(),
            FirstBatchCreditAdmissionCatalog.BASELINE_VERSION);
        if (baseline == null || !"PUBLISHED".equals(baseline.getVersionStatus())) {
            throw new ServiceException("缺少可保留的CREDIT_DEFAULT基线V1历史版本");
        }
        StrategyDefinition definition = FirstBatchCreditAdmissionCatalog.strategyDefinition(
            strategy.getStrategyCode(), STRATEGY_VERSION, modelVersionId);
        String definitionJson = definitionCodec.toJson(definition);
        RiskStrategyVersion existing = strategyVersionMapper.selectByVersion(strategy.getStrategyId(), STRATEGY_VERSION);
        if (existing != null) {
            if (!definitionJson.equals(existing.getDefinitionJson())) {
                throw new ServiceException("已存在CREDIT_DEFAULT V2但定义与候选契约不一致");
            }
            return new CandidateStrategyResult(strategy.getStrategyId(), existing.getStrategyVersionId(),
                existing.getVersionStatus());
        }
        RiskStrategyVersionBo bo = new RiskStrategyVersionBo();
        bo.setStrategyId(strategy.getStrategyId());
        bo.setVersionNo(STRATEGY_VERSION);
        bo.setDefinitionJson(definitionJson);
        bo.setArtifactUri(FirstBatchCreditAdmissionCatalog.STRATEGY_ARTIFACT_URI);
        bo.setEngineVersion(FirstBatchCreditAdmissionCatalog.ENGINE_VERSION);
        bo.setVariableSetId(variableSetMapper.selectByVersion(FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE,
            FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION).getVariableSetId());
        bo.setVariableSetVersion(FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION);
        bo.setDegradePolicyJson(FirstBatchCreditAdmissionCatalog.DEGRADE_POLICY_JSON);
        bo.setChangeSummary("授信准入A卡与分层处置候选草稿，待独立验证、回归、审批及影子观察");
        bo.setRemark("CANDIDATE_DRAFT");
        RiskStrategyVersionVo created = strategyVersionService.createNewVersion(bo);
        Long versionId = created != null && created.getStrategyVersionId() != null
            ? created.getStrategyVersionId() : bo.getStrategyVersionId();
        return new CandidateStrategyResult(strategy.getStrategyId(), versionId,
            created != null ? created.getVersionStatus() : "DRAFT");
    }

    /**
     * 发布首批现金消费贷与消费分期准入资产并创建已审批生效的影子发布。
     */
    @Transactional(rollbackFor = Exception.class)
    public ProvisionResult provision(ProvisionCommand command) {
        validateCommand(command);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveTime = command.effectiveTime() == null ? now : command.effectiveTime();
        CoreVariableInitializationService.InitializationResult initialized =
            coreVariableInitializationService.initialize();
        VariableSetResult variableSet = ensureVariableSet(initialized);
        Long yDefId = ensureYDef();
        ModelResult model = ensureModel(command, variableSet.variableSetId(), yDefId);
        StrategyResult strategy = ensureStrategyVersion(command, variableSet.variableSetId(), model.modelVersionId());
        ReleaseResult release = ensureShadowRelease(command, strategy.strategyId(), strategy.strategyVersionId(),
            now, effectiveTime);
        return new ProvisionResult(variableSet.variableSetId(), FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION,
            variableSet.artifactHash(), yDefId, model.modelId(), model.modelVersionId(), model.artifactHash(),
            strategy.strategyId(), strategy.strategyVersionId(), STRATEGY_VERSION, strategy.artifactHash(),
            release.releaseId(), FirstBatchCreditAdmissionCatalog.SHADOW_RELEASE_NO, release.active());
    }

    /**
     * 幂等初始化含反欺诈阶段的授信资产：合并变量集新版本、反欺诈模型引用、A卡、含 FRAUD/CREDIT
     * 两阶段的 CREDIT 策略新版本及受控影子发布；不创建独立 FRAUD 场景策略发布、不替换冠军。
     *
     * @param command             与首批准入一致的审批、独立验证、回归样本与发布参数
     * @param fraudModelVersionId 可空，缺省时复用已批准/部署的 FRAUD_SCORECARD 模型版本
     * @return 初始化结果
     */
    @Transactional(rollbackFor = Exception.class)
    public StagedProvisionResult provisionWithFraudStage(ProvisionCommand command, Long fraudModelVersionId) {
        validateCommand(command);
        if (fraudVariableInitializationService == null) {
            throw new ServiceException("反欺诈变量初始化服务未配置，无法创建含反欺诈阶段的授信资产");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveTime = command.effectiveTime() == null ? now : command.effectiveTime();
        CoreVariableInitializationService.InitializationResult core = coreVariableInitializationService.initialize();
        FraudVariableInitializationService.InitializationResult fraud =
            fraudVariableInitializationService.initialize();
        MergedVariableSetResult mergedSet = ensureMergedVariableSet(core, fraud);
        Long resolvedFraudModelVersionId = resolveFraudModelVersionId(fraudModelVersionId);
        Long yDefId = ensureYDef();
        ModelResult model = ensureModel(command, mergedSet.variableSetId(), yDefId, true,
            FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION);
        StrategyResult strategy = ensureStagedStrategyVersion(command, mergedSet.variableSetId(),
            model.modelVersionId(), resolvedFraudModelVersionId);
        ReleaseResult release = ensureShadowRelease(command, strategy.strategyId(), strategy.strategyVersionId(),
            now, effectiveTime, FirstBatchCreditAdmissionCatalog.STAGED_SHADOW_RELEASE_NO,
            "含反欺诈阶段的授信准入策略影子验证");
        return new StagedProvisionResult(mergedSet.variableSetId(),
            FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION, mergedSet.artifactHash(),
            resolvedFraudModelVersionId, yDefId, model.modelId(), model.modelVersionId(), model.artifactHash(),
            strategy.strategyId(), strategy.strategyVersionId(), strategy.strategyVersionNo(),
            strategy.artifactHash(), release.releaseId(), FirstBatchCreditAdmissionCatalog.STAGED_SHADOW_RELEASE_NO,
            release.active());
    }

    private Long resolveFraudModelVersionId(Long configured) {
        RiskModelVersion version;
        if (configured != null) {
            version = modelVersionMapper.selectById(configured);
            if (version == null) {
                throw new ServiceException("反欺诈模型版本不存在: " + configured);
            }
        } else {
            RiskModel fraudModel = modelMapper.selectByCode(FraudScorecardCatalog.MODEL_CODE);
            if (fraudModel == null) {
                throw new ServiceException("反欺诈评分卡模型不存在，请先初始化反欺诈模型资产: "
                    + FraudScorecardCatalog.MODEL_CODE);
            }
            version = fraudModel.getChampionVersionId() != null
                ? modelVersionMapper.selectById(fraudModel.getChampionVersionId())
                : modelVersionMapper.selectByModelAndVersion(fraudModel.getModelId(),
                    FraudScorecardCatalog.MODEL_VERSION);
            if (version == null) {
                throw new ServiceException("反欺诈评分卡缺少可用模型版本: " + FraudScorecardCatalog.MODEL_CODE);
            }
        }
        RiskModel owningModel = modelMapper.selectById(version.getModelId());
        if (owningModel == null || !FraudScorecardCatalog.MODEL_CODE.equals(owningModel.getModelCode())) {
            throw new ServiceException("反欺诈阶段只能引用 FRAUD_SCORECARD 模型版本: " + version.getModelVersionId());
        }
        if (!"APPROVED".equals(version.getApprovalStatus())
            || !Set.of("APPROVED", "DEPLOYED", "CHALLENGER", "DEGRADED", "STANDBY")
                .contains(version.getVersionStatus())) {
            throw new ServiceException("反欺诈模型版本未批准或不可用: " + version.getModelVersionId()
                + " status=" + version.getVersionStatus() + " approval=" + version.getApprovalStatus());
        }
        return version.getModelVersionId();
    }

    private StrategyResult ensureStagedStrategyVersion(ProvisionCommand command, Long variableSetId,
                                                       Long aCardModelVersionId, Long fraudModelVersionId) {
        RiskStrategy strategy = strategyMapper.selectByCode(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE);
        if (strategy == null) {
            throw new ServiceException("授信基线策略不存在，请先初始化CREDIT_DEFAULT基线版本: "
                + FirstBatchCreditAdmissionCatalog.STRATEGY_CODE);
        }
        if (!FirstBatchCreditAdmissionCatalog.SCENE_CODE.equals(strategy.getSceneCode())) {
            throw new ServiceException("授信基线策略场景不是CREDIT: " + strategy.getStrategyCode());
        }
        RiskStrategyVersion baseline = strategyVersionMapper.selectByVersion(strategy.getStrategyId(),
            FirstBatchCreditAdmissionCatalog.BASELINE_VERSION);
        if (baseline == null || !"PUBLISHED".equals(baseline.getVersionStatus())) {
            throw new ServiceException("缺少可保留的CREDIT_DEFAULT基线V1历史版本");
        }
        List<RiskStrategyVersion> existingVersions = strategyVersionMapper.selectByStrategyId(strategy.getStrategyId());
        if (existingVersions == null) {
            existingVersions = List.of();
        }
        RiskStrategyVersion existing = null;
        String targetVersionNo = null;
        for (RiskStrategyVersion candidate : existingVersions) {
            StrategyDefinition candidateDefinition = FirstBatchCreditAdmissionCatalog.strategyDefinition(
                strategy.getStrategyCode(), candidate.getVersionNo(), aCardModelVersionId, fraudModelVersionId);
            if (definitionCodec.toJson(candidateDefinition).equals(candidate.getDefinitionJson())) {
                existing = candidate;
                targetVersionNo = candidate.getVersionNo();
                break;
            }
        }
        if (existing == null) {
            RiskStrategyVersion preferred = existingVersions.stream()
                .filter(candidate -> FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION
                    .equals(candidate.getVersionNo()))
                .findFirst().orElse(null);
            if (preferred != null && isStagedDefinition(preferred.getDefinitionJson())) {
                throw new ServiceException("已存在含反欺诈阶段的授信策略版本但定义与当前配置不一致: "
                    + FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION);
            }
            targetVersionNo = preferred == null
                ? FirstBatchCreditAdmissionCatalog.STAGED_STRATEGY_VERSION
                : nextStrategyVersionNo(existingVersions);
        }
        StrategyDefinition definition = FirstBatchCreditAdmissionCatalog.strategyDefinition(
            strategy.getStrategyCode(), targetVersionNo, aCardModelVersionId, fraudModelVersionId);
        String definitionJson = definitionCodec.toJson(definition);
        String expectedArtifactHash = strategyCompiler.compile(definition).artifactHash();
        Long strategyVersionId;
        String versionStatus;
        if (existing == null) {
            RiskStrategyVersionBo bo = new RiskStrategyVersionBo();
            bo.setStrategyId(strategy.getStrategyId());
            bo.setVersionNo(targetVersionNo);
            bo.setDefinitionJson(definitionJson);
            bo.setArtifactUri("db://strategies/CREDIT_DEFAULT/" + targetVersionNo);
            bo.setEngineVersion(FirstBatchCreditAdmissionCatalog.ENGINE_VERSION);
            bo.setVariableSetId(variableSetId);
            bo.setVariableSetVersion(FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION);
            bo.setDegradePolicyJson(FirstBatchCreditAdmissionCatalog.DEGRADE_POLICY_JSON);
            bo.setChangeSummary("授信策略内嵌反欺诈阶段并向授信阶段门控，合并反欺诈变量集");
            bo.setRemark("CREDIT_FRAUD_STAGE_INIT");
            RiskStrategyVersionVo created = strategyVersionService.createNewVersion(bo);
            strategyVersionId = created != null && created.getStrategyVersionId() != null
                ? created.getStrategyVersionId() : bo.getStrategyVersionId();
            versionStatus = created != null ? created.getVersionStatus() : "DRAFT";
            if (strategyVersionId == null) {
                throw new ServiceException("含反欺诈阶段授信策略版本创建后缺少ID");
            }
        } else {
            strategyVersionId = existing.getStrategyVersionId();
            versionStatus = existing.getVersionStatus();
            if (!definitionJson.equals(existing.getDefinitionJson())) {
                throw new ServiceException("已存在含反欺诈阶段的授信策略版本但定义与当前配置不一致");
            }
            if (!Objects.equals(variableSetId, existing.getVariableSetId())
                || !FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION.equals(
                    existing.getVariableSetVersion())) {
                throw new ServiceException("已存在含反欺诈阶段授信策略版本但绑定变量集不是合并变量集");
            }
            if (STRATEGY_FROZEN_STATUSES.contains(versionStatus)
                && !expectedArtifactHash.equalsIgnoreCase(existing.getArtifactHash())) {
                throw new ServiceException("已冻结含反欺诈阶段授信策略版本制品哈希与当前配置不一致");
            }
        }
        if (STRATEGY_EDITABLE_STATUSES.contains(versionStatus)) {
            strategyVersionService.validateVersion(strategyVersionId);
            StrategyRegressionReport report = strategyVersionService.runRegression(strategyVersionId,
                command.regressionSamples(), command.allowedDifferenceRate());
            if (report == null || !report.passed()) {
                throw new ServiceException("含反欺诈阶段授信策略历史样本回归未通过，禁止发布");
            }
            RiskStrategyVersionVo approved = strategyVersionService.approve(strategyVersionId,
                command.strategyApproval().approver(), command.strategyApproval().opinion());
            versionStatus = approved != null ? approved.getVersionStatus() : "APPROVED";
        }
        if (!STRATEGY_FROZEN_STATUSES.contains(versionStatus)) {
            throw new ServiceException("含反欺诈阶段授信策略版本未通过审批，当前状态: " + versionStatus);
        }
        return new StrategyResult(strategy.getStrategyId(), strategyVersionId, targetVersionNo, expectedArtifactHash);
    }

    private boolean isStagedDefinition(String definitionJson) {
        try {
            return !definitionCodec.parse(definitionJson).stages().isEmpty();
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private String nextStrategyVersionNo(List<RiskStrategyVersion> versions) {
        int max = 0;
        for (RiskStrategyVersion version : versions) {
            String versionNo = version.getVersionNo();
            if (versionNo != null && versionNo.matches("(?i)V\\d+")) {
                max = Math.max(max, Integer.parseInt(versionNo.substring(1)));
            }
        }
        return "V" + (max + 1);
    }

    private void validateCommand(ProvisionCommand command) {
        if (command == null) {
            throw new ServiceException("首批准入发布参数不能为空");
        }
        requireText(command.submitter(), "发布提交人");
        requireText(command.releaseApprover(), "发布审批人");
        if (command.releaseApprover().trim().equals(command.submitter().trim())) {
            throw new ServiceException("发布提交人与审批人不能相同");
        }
        if (command.modelRegistration() == null || command.modelRegistration().developerId() == null) {
            throw new ServiceException("A卡评分卡开发负责人不能为空");
        }
        if (command.modelApproval() == null || command.modelApproval().approverId() == null
            || StringUtils.isBlank(command.modelApproval().opinion())) {
            throw new ServiceException("A卡评分卡部署批准人和意见不能为空");
        }
        if (command.independentValidation() == null
            || StringUtils.isBlank(command.independentValidation().getValidationNo())) {
            throw new ServiceException("A卡独立验证证据不能为空");
        }
        if (command.strategyApproval() == null || StringUtils.isBlank(command.strategyApproval().approver())
            || StringUtils.isBlank(command.strategyApproval().opinion())) {
            throw new ServiceException("策略审批人和意见不能为空");
        }
        if (command.regressionSamples() == null || command.regressionSamples().isEmpty()) {
            throw new ServiceException("首批准入策略回归样本不能为空");
        }
        if (command.allowedDifferenceRate() == null || command.allowedDifferenceRate().signum() < 0
            || command.allowedDifferenceRate().compareTo(BigDecimal.ONE) > 0) {
            throw new ServiceException("回归允许差异率必须在0至1之间");
        }
    }

    private VariableSetResult ensureVariableSet(CoreVariableInitializationService.InitializationResult initialized) {
        String setCode = FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE;
        String versionNo = FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION;
        RiskVariableSet variableSet = variableSetMapper.selectByVersion(setCode, versionNo);
        boolean created = false;
        if (variableSet == null) {
            variableSet = new RiskVariableSet();
            variableSet.setVariableSetId(IdWorker.getId());
            variableSet.setSetCode(setCode);
            variableSet.setSetName(FirstBatchCreditAdmissionCatalog.VARIABLE_SET_NAME);
            variableSet.setVersionNo(versionNo);
            variableSet.setPurpose("STRATEGY");
            variableSet.setVersionStatus("DRAFT");
            variableSet.setArtifactHash("");
            variableSet.setDescription("现金消费贷与消费分期首批准入冻结变量集");
            variableSet.setRemark("FIRST_BATCH_ADMISSION");
            variableSet.setDelFlag("0");
            if (variableSetMapper.insert(variableSet) <= 0) {
                throw new ServiceException("首批准入变量集保存失败: " + setCode);
            }
            created = true;
        }
        List<RiskVariableSetItem> existing = variableSetItemMapper.selectBySetId(variableSet.getVariableSetId());
        Map<String, RiskVariableSetItem> existingByCode = new LinkedHashMap<>();
        if (existing != null) {
            existing.forEach(item -> existingByCode.put(item.getVariableCode(), item));
        }
        List<VariablePolicy> policies = FirstBatchCreditAdmissionCatalog.variablePolicies();
        for (int index = 0; index < policies.size(); index++) {
            VariablePolicy policy = policies.get(index);
            RiskVariableSetItem item = existingByCode.get(policy.code());
            if (item != null) {
                validateVariableItem(item, policy);
                continue;
            }
            if (!created && "PUBLISHED".equals(variableSet.getVersionStatus())) {
                throw new ServiceException("已发布首批准入变量集缺少变量定义: " + policy.code());
            }
            Long variableId = initialized.variableIdsByCode().get(policy.code());
            Long variableVersionId = initialized.versionIdsByCode().get(policy.code());
            if (variableId == null || variableVersionId == null) {
                throw new ServiceException("首批准入变量集引用了未初始化变量: " + policy.code());
            }
            RiskVariableSetItem createdItem = new RiskVariableSetItem();
            createdItem.setItemId(IdWorker.getId());
            createdItem.setVariableSetId(variableSet.getVariableSetId());
            createdItem.setVariableId(variableId);
            createdItem.setVariableVersionId(variableVersionId);
            createdItem.setVariableCode(policy.code());
            createdItem.setVariableVersion(versionNo);
            createdItem.setAliasName(policy.code());
            createdItem.setSortNo(index + 1);
            createdItem.setRequiredFlag(policy.requiredFlag());
            createdItem.setMissingPolicy(policy.missingPolicy());
            createdItem.setDelFlag("0");
            if (variableSetItemMapper.insert(createdItem) <= 0) {
                throw new ServiceException("首批准入变量集明细保存失败: " + policy.code());
            }
        }
        RiskVariableSetVo published = null;
        if (!"PUBLISHED".equals(variableSet.getVersionStatus())) {
            published = variableSetService.publish(variableSet.getVariableSetId());
        }
        RiskVariableSet reloaded = variableSetMapper.selectById(variableSet.getVariableSetId());
        String hash = reloaded != null && StringUtils.isNotBlank(reloaded.getArtifactHash())
            ? reloaded.getArtifactHash() : published == null ? "" : published.getArtifactHash();
        if (StringUtils.isBlank(hash)) {
            throw new ServiceException("首批准入变量集发布后缺少冻结制品哈希");
        }
        return new VariableSetResult(variableSet.getVariableSetId(), hash);
    }

    private void validateVariableItem(RiskVariableSetItem item, VariablePolicy policy) {
        if (!Objects.equals(policy.requiredFlag(), item.getRequiredFlag())
            || !Objects.equals(policy.missingPolicy(), item.getMissingPolicy())
            || !FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION.equals(item.getVariableVersion())) {
            throw new ServiceException("已存在首批准入变量集定义与当前配置不一致: " + policy.code());
        }
    }

    private Long ensureYDef() {
        RiskYDef existing = yDefMapper.selectByCodeAndVersion(FirstBatchCreditAdmissionCatalog.YDEF_CODE,
            FirstBatchCreditAdmissionCatalog.YDEF_VERSION);
        if (existing == null) {
            RiskYDefBo bo = new RiskYDefBo();
            bo.setYCode(FirstBatchCreditAdmissionCatalog.YDEF_CODE);
            bo.setYName(FirstBatchCreditAdmissionCatalog.YDEF_NAME);
            bo.setVersionNo(FirstBatchCreditAdmissionCatalog.YDEF_VERSION);
            bo.setBusinessDefinition("授信放款后表现期内是否首次发生DPD7+逾期");
            bo.setDefinitionJson("{\"target\":\"FIRST_DPD7_PLUS\",\"productTypes\":[\"CASH\",\"INSTALLMENT\"]}");
            bo.setObservationDays(0);
            bo.setPerformanceDays(90);
            bo.setGoodDefinition("放款后90天表现期内未发生DPD7+逾期");
            bo.setBadDefinition("放款后90天表现期内首次达到DPD7+逾期");
            bo.setIndeterminateDefinition("发生重组、展期或部分核销且未形成明确DPD7+");
            bo.setMaturityRule("{\"matureDays\":90,\"indeterminateStatuses\":[\"RESTRUCTURED\",\"PARTIAL_REPAYMENT\"]}");
            bo.setRemark("FIRST_BATCH_ADMISSION");
            RiskYDefVo created = yDefService.insertByBo(bo);
            Long yDefId = created != null && created.getYDefId() != null ? created.getYDefId() : bo.getYDefId();
            if (yDefId == null) {
                throw new ServiceException("授信准入Y定义保存后缺少ID");
            }
            RiskYDefVo published = yDefService.publish(yDefId);
            if (published != null && !"PUBLISHED".equals(published.getYStatus())) {
                throw new ServiceException("授信准入Y定义未发布");
            }
            return yDefId;
        }
        if ("PUBLISHED".equals(existing.getYStatus())) {
            return existing.getYDefId();
        }
        if ("DRAFT".equals(existing.getYStatus())) {
            RiskYDefVo published = yDefService.publish(existing.getYDefId());
            if (published != null && !"PUBLISHED".equals(published.getYStatus())) {
                throw new ServiceException("授信准入Y定义未发布");
            }
            return existing.getYDefId();
        }
        throw new ServiceException("授信准入Y定义状态不可用: " + existing.getYStatus());
    }

    private ModelResult ensureModel(ProvisionCommand command, Long variableSetId, Long yDefId) {
        return ensureModel(command, variableSetId, yDefId, false, FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION);
    }

    private ModelResult ensureModel(ProvisionCommand command, Long variableSetId, Long yDefId,
                                    boolean reuseExistingBinding, String variableSetVersion) {
        RiskModel model = modelMapper.selectByCode(FirstBatchCreditAdmissionCatalog.MODEL_CODE);
        Long modelId;
        if (model == null) {
            RiskModelBo bo = new RiskModelBo();
            bo.setModelCode(FirstBatchCreditAdmissionCatalog.MODEL_CODE);
            bo.setModelName(FirstBatchCreditAdmissionCatalog.MODEL_NAME);
            bo.setModelPurpose(FirstBatchCreditAdmissionCatalog.MODEL_PURPOSE);
            bo.setSceneCode(FirstBatchCreditAdmissionCatalog.SCENE_CODE);
            bo.setAlgorithmType("SCORECARD");
            bo.setOwnerId(command.modelRegistration().developerId());
            bo.setDescription("现金消费贷与消费分期首批准入A卡评分卡");
            bo.setRemark("FIRST_BATCH_ADMISSION");
            RiskModelVo registered = modelService.register(bo);
            modelId = registered != null && registered.getModelId() != null ? registered.getModelId() : bo.getModelId();
            if (modelId == null) {
                throw new ServiceException("A卡评分卡主档保存后缺少ID");
            }
        } else {
            if (!FirstBatchCreditAdmissionCatalog.SCENE_CODE.equals(model.getSceneCode())
                || !"SCORECARD".equalsIgnoreCase(model.getAlgorithmType())) {
                throw new ServiceException("已存在A卡模型编码但场景或算法类型不一致: "
                    + FirstBatchCreditAdmissionCatalog.MODEL_CODE);
            }
            if ("RETIRED".equals(model.getModelStatus())) {
                throw new ServiceException("A卡模型主档已退役，不能重新发布");
            }
            modelId = model.getModelId();
        }
        String artifactContent = FirstBatchCreditAdmissionCatalog.scorecardJson();
        String artifactHash = EncryptUtils.encryptBySha256(artifactContent);
        String resolvedArtifactHash = artifactHash;
        RiskModelVersion version = modelVersionMapper.selectByModelAndVersion(modelId, MODEL_VERSION);
        Long modelVersionId;
        String versionStatus;
        if (version == null) {
            RiskModelVersionBo bo = new RiskModelVersionBo();
            bo.setModelId(modelId);
            bo.setVersionNo(MODEL_VERSION);
            bo.setAlgorithmType("SCORECARD");
            bo.setVariableSetId(variableSetId);
            bo.setVariableSetVersion(variableSetVersion);
            bo.setYDefId(yDefId);
            bo.setArtifactType(FirstBatchCreditAdmissionCatalog.ARTIFACT_TYPE);
            bo.setArtifactUri(FirstBatchCreditAdmissionCatalog.MODEL_ARTIFACT_URI);
            bo.setArtifactHash(artifactHash);
            bo.setEngineVersion(FirstBatchCreditAdmissionCatalog.ENGINE_VERSION);
            bo.setConfigJson(artifactContent);
            bo.setDeveloperId(command.modelRegistration().developerId());
            bo.setTrainingScope(command.modelRegistration().trainingScope());
            bo.setTrainingStartTime(command.modelRegistration().trainingStartTime());
            bo.setTrainingEndTime(command.modelRegistration().trainingEndTime());
            bo.setTrainingSampleCount(command.modelRegistration().trainingSampleCount());
            bo.setRemark("首批准入A卡评分卡V1");
            RiskModelVersionVo created = modelVersionService.createNewVersion(bo);
            modelVersionId = created != null && created.getModelVersionId() != null
                ? created.getModelVersionId() : bo.getModelVersionId();
            versionStatus = created != null ? created.getVersionStatus() : "DRAFT";
            if (modelVersionId == null) {
                throw new ServiceException("A卡评分卡版本登记后缺少ID");
            }
        } else {
            modelVersionId = version.getModelVersionId();
            versionStatus = version.getVersionStatus();
            if (!artifactHash.equalsIgnoreCase(version.getArtifactHash())) {
                boolean reuseFrozenArtifact = reuseExistingBinding
                    && !MODEL_EDITABLE_STATUSES.contains(versionStatus)
                    && !MODEL_FINAL_STATUSES.contains(versionStatus);
                if (!reuseFrozenArtifact) {
                    throw new ServiceException("已存在A卡V1版本但制品哈希与当前配置不一致");
                }
                resolvedArtifactHash = version.getArtifactHash();
            }
            if (!reuseExistingBinding
                && (!Objects.equals(variableSetId, version.getVariableSetId())
                || !FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION.equals(version.getVariableSetVersion()))) {
                throw new ServiceException("已存在A卡V1版本但绑定变量集不一致");
            }
            if (MODEL_FINAL_STATUSES.contains(versionStatus)) {
                throw new ServiceException("A卡V1版本状态不可用: " + versionStatus);
            }
        }
        ensureModelValidation(command.independentValidation(), modelVersionId, resolvedArtifactHash);
        if (MODEL_EDITABLE_STATUSES.contains(versionStatus)) {
            RiskModelVersionVo approved = modelVersionService.approve(modelVersionId,
                command.modelApproval().approverId(), command.modelApproval().opinion(), artifactContent);
            versionStatus = approved != null ? approved.getVersionStatus() : "APPROVED";
        }
        if ("APPROVED".equals(versionStatus) || "STANDBY".equals(versionStatus)) {
            RiskModelVersionVo deployed = modelVersionService.deploy(modelVersionId);
            versionStatus = deployed != null ? deployed.getVersionStatus() : "DEPLOYED";
        }
        if (!"DEPLOYED".equals(versionStatus)) {
            throw new ServiceException("A卡评分卡未成功部署，当前状态: " + versionStatus);
        }
        return new ModelResult(modelId, modelVersionId, resolvedArtifactHash);
    }

    private void ensureModelValidation(RiskModelValidationBo source, Long modelVersionId, String artifactHash) {
        RiskModelValidation existing = validationMapper.selectByNo(source.getValidationNo());
        if (existing == null) {
            RiskModelValidationBo validation = copyValidation(source);
            validation.setModelVersionId(modelVersionId);
            validation.setMetricsJson(bindArtifactHash(validation.getMetricsJson(), artifactHash));
            RiskModelValidationVo created = validationService.insertByBo(validation);
            if (created == null || created.getValidationId() == null) {
                throw new ServiceException("A卡独立验证记录保存失败");
            }
            return;
        }
        if (!Objects.equals(modelVersionId, existing.getModelVersionId())) {
            throw new ServiceException("独立验证记录编号已绑定其他模型版本: " + source.getValidationNo());
        }
        if (!artifactHash.equalsIgnoreCase(metricsArtifactHash(existing.getMetricsJson()))) {
            throw new ServiceException("独立验证记录未绑定当前A卡制品哈希");
        }
    }

    private RiskModelValidationBo copyValidation(RiskModelValidationBo source) {
        RiskModelValidationBo target = new RiskModelValidationBo();
        target.setValidationNo(source.getValidationNo());
        target.setValidationType(source.getValidationType());
        target.setValidatorId(source.getValidatorId());
        target.setSampleScope(source.getSampleScope());
        target.setSampleStartTime(source.getSampleStartTime());
        target.setSampleEndTime(source.getSampleEndTime());
        target.setSampleCount(source.getSampleCount());
        target.setOotFlag(source.getOotFlag());
        target.setDiscriminationMetric(source.getDiscriminationMetric());
        target.setStabilityMetric(source.getStabilityMetric());
        target.setCalibrationMetric(source.getCalibrationMetric());
        target.setMetricsJson(source.getMetricsJson());
        target.setOotStatus(source.getOotStatus());
        target.setDiscriminationStatus(source.getDiscriminationStatus());
        target.setStabilityStatus(source.getStabilityStatus());
        target.setCalibrationStatus(source.getCalibrationStatus());
        target.setExplainabilityStatus(source.getExplainabilityStatus());
        target.setFairnessStatus(source.getFairnessStatus());
        target.setValidationStatus(source.getValidationStatus());
        target.setReportUri(source.getReportUri());
        target.setReportHash(source.getReportHash());
        target.setConclusion(source.getConclusion());
        target.setValidatedTime(source.getValidatedTime());
        target.setRemark(source.getRemark());
        return target;
    }

    private String bindArtifactHash(String metricsJson, String artifactHash) {
        if (StringUtils.isBlank(metricsJson)) {
            throw new ServiceException("A卡独立验证指标及门禁不能为空");
        }
        Map<String, Object> metrics = parseMetrics(metricsJson);
        Object configured = metrics.get("artifactHash");
        if (configured != null && StringUtils.isNotBlank(configured.toString())
            && !artifactHash.equalsIgnoreCase(configured.toString())) {
            throw new ServiceException("独立验证指标绑定的制品哈希与当前A卡不一致");
        }
        metrics.put("artifactHash", artifactHash);
        return jsonMapper.writeValueAsString(metrics);
    }

    private Map<String, Object> parseMetrics(String metricsJson) {
        try {
            Map<String, Object> parsed = jsonMapper.readValue(metricsJson, new TypeReference<>() {
            });
            return new LinkedHashMap<>(parsed == null ? Map.of() : parsed);
        } catch (RuntimeException exception) {
            throw new ServiceException("A卡独立验证指标JSON不合法", exception);
        }
    }

    private String metricsArtifactHash(String metricsJson) {
        if (StringUtils.isBlank(metricsJson)) {
            return "";
        }
        Object value = parseMetrics(metricsJson).get("artifactHash");
        return value == null ? "" : value.toString();
    }

    private StrategyResult ensureStrategyVersion(ProvisionCommand command, Long variableSetId, Long modelVersionId) {
        RiskStrategy strategy = strategyMapper.selectByCode(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE);
        if (strategy == null) {
            throw new ServiceException("授信基线策略不存在，请先初始化CREDIT_DEFAULT基线版本: "
                + FirstBatchCreditAdmissionCatalog.STRATEGY_CODE);
        }
        if (!FirstBatchCreditAdmissionCatalog.SCENE_CODE.equals(strategy.getSceneCode())) {
            throw new ServiceException("授信基线策略场景不是CREDIT: " + strategy.getStrategyCode());
        }
        RiskStrategyVersion baseline = strategyVersionMapper.selectByVersion(strategy.getStrategyId(),
            FirstBatchCreditAdmissionCatalog.BASELINE_VERSION);
        if (baseline == null || !"PUBLISHED".equals(baseline.getVersionStatus())) {
            throw new ServiceException("缺少可保留的CREDIT_DEFAULT基线V1历史版本");
        }
        StrategyDefinition definition = FirstBatchCreditAdmissionCatalog.strategyDefinition(
            strategy.getStrategyCode(), STRATEGY_VERSION, modelVersionId);
        String definitionJson = definitionCodec.toJson(definition);
        String expectedArtifactHash = strategyCompiler.compile(definition).artifactHash();
        RiskStrategyVersion existing = strategyVersionMapper.selectByVersion(strategy.getStrategyId(),
            STRATEGY_VERSION);
        Long strategyVersionId;
        String versionStatus;
        if (existing == null) {
            RiskStrategyVersionBo bo = new RiskStrategyVersionBo();
            bo.setStrategyId(strategy.getStrategyId());
            bo.setVersionNo(STRATEGY_VERSION);
            bo.setDefinitionJson(definitionJson);
            bo.setArtifactUri(FirstBatchCreditAdmissionCatalog.STRATEGY_ARTIFACT_URI);
            bo.setEngineVersion(FirstBatchCreditAdmissionCatalog.ENGINE_VERSION);
            bo.setVariableSetId(variableSetId);
            bo.setVariableSetVersion(FirstBatchCreditAdmissionCatalog.VARIABLE_SET_VERSION);
            bo.setDegradePolicyJson(FirstBatchCreditAdmissionCatalog.DEGRADE_POLICY_JSON);
            bo.setChangeSummary("首批准入规则、A卡评分卡与分层处置策略替换基线自动通过");
            bo.setRemark("FIRST_BATCH_ADMISSION");
            RiskStrategyVersionVo created = strategyVersionService.createNewVersion(bo);
            strategyVersionId = created != null && created.getStrategyVersionId() != null
                ? created.getStrategyVersionId() : bo.getStrategyVersionId();
            versionStatus = created != null ? created.getVersionStatus() : "DRAFT";
            if (strategyVersionId == null) {
                throw new ServiceException("首批准入策略版本创建后缺少ID");
            }
        } else {
            strategyVersionId = existing.getStrategyVersionId();
            versionStatus = existing.getVersionStatus();
            if (!definitionJson.equals(existing.getDefinitionJson())) {
                throw new ServiceException("已存在CREDIT_DEFAULT V2但定义与当前配置不一致，请创建新版本");
            }
            if (STRATEGY_FROZEN_STATUSES.contains(versionStatus)
                && !expectedArtifactHash.equalsIgnoreCase(existing.getArtifactHash())) {
                throw new ServiceException("已冻结CREDIT_DEFAULT V2制品哈希与当前配置不一致");
            }
        }
        if (STRATEGY_EDITABLE_STATUSES.contains(versionStatus)) {
            strategyVersionService.validateVersion(strategyVersionId);
            StrategyRegressionReport report = strategyVersionService.runRegression(strategyVersionId,
                command.regressionSamples(), command.allowedDifferenceRate());
            if (report == null || !report.passed()) {
                throw new ServiceException("首批准入策略历史样本回归未通过，禁止发布");
            }
            RiskStrategyVersionVo approved = strategyVersionService.approve(strategyVersionId,
                command.strategyApproval().approver(), command.strategyApproval().opinion());
            versionStatus = approved != null ? approved.getVersionStatus() : "APPROVED";
        }
        if (!STRATEGY_FROZEN_STATUSES.contains(versionStatus)) {
            throw new ServiceException("首批准入策略版本未通过审批，当前状态: " + versionStatus);
        }
        return new StrategyResult(strategy.getStrategyId(), strategyVersionId, STRATEGY_VERSION,
            expectedArtifactHash);
    }

    private ReleaseResult ensureShadowRelease(ProvisionCommand command, Long strategyId, Long strategyVersionId,
                                              LocalDateTime now, LocalDateTime effectiveTime) {
        return ensureShadowRelease(command, strategyId, strategyVersionId, now, effectiveTime,
            FirstBatchCreditAdmissionCatalog.SHADOW_RELEASE_NO, "现金消费贷与消费分期首批准入策略影子验证");
    }

    private ReleaseResult ensureShadowRelease(ProvisionCommand command, Long strategyId, Long strategyVersionId,
                                              LocalDateTime now, LocalDateTime effectiveTime,
                                              String releaseNo, String defaultRemark) {
        RiskStrategyRelease existing = releaseMapper.selectByReleaseNo(releaseNo);
        if (existing == null) {
            RiskStrategyReleaseBo bo = new RiskStrategyReleaseBo();
            bo.setReleaseNo(releaseNo);
            bo.setStrategyId(strategyId);
            bo.setStrategyVersionId(strategyVersionId);
            bo.setSceneCode(FirstBatchCreditAdmissionCatalog.SCENE_CODE);
            bo.setSubmitter(command.submitter());
            bo.setRequiredApprovals(1);
            bo.setReleaseMode("SHADOW");
            bo.setTrafficRate(BigDecimal.valueOf(100));
            bo.setGuardrailJson(StringUtils.isBlank(command.guardrailJson())
                ? "{\"maxErrorRate\":0.05,\"maxLatencyMillis\":500}" : command.guardrailJson());
            bo.setEffectiveTime(effectiveTime);
            bo.setRemark(StringUtils.isBlank(command.remark()) ? defaultRemark : command.remark());
            RiskStrategyReleaseVo created = releaseService.createRelease(bo);
            Long releaseId = created != null && created.getReleaseId() != null
                ? created.getReleaseId() : bo.getReleaseId();
            if (releaseId == null) {
                throw new ServiceException("首批准入影子发布创建后缺少ID");
            }
            RiskStrategyReleaseVo approved = releaseService.approve(releaseId, command.releaseApprover(),
                command.releaseApprovalOpinion());
            if (approved != null && !"APPROVED".equals(approved.getApprovalStatus())) {
                throw new ServiceException("首批准入影子发布审批未完成: " + approved.getApprovalStatus());
            }
            RiskStrategyReleaseVo activated = releaseService.activateAt(releaseId, now);
            boolean active = activated != null && "ACTIVE".equals(activated.getReleaseStatus());
            return new ReleaseResult(releaseId, active);
        }
        Long releaseId = existing.getReleaseId();
        if (!Objects.equals(strategyVersionId, existing.getStrategyVersionId())
            || !"SHADOW".equals(existing.getReleaseMode())) {
            throw new ServiceException("已有首批准入影子发布单号但目标版本或模式不一致");
        }
        if ("ACTIVE".equals(existing.getReleaseStatus())) {
            return new ReleaseResult(releaseId, true);
        }
        if (RELEASE_FINAL_STATUSES.contains(existing.getReleaseStatus())) {
            return new ReleaseResult(releaseId, false);
        }
        if (!"PENDING".equals(existing.getReleaseStatus())) {
            throw new ServiceException("首批准入影子发布状态不可用: " + existing.getReleaseStatus());
        }
        RiskStrategyRelease current = existing;
        if ("PENDING".equals(current.getApprovalStatus())
            || "PENDING_SECOND".equals(current.getApprovalStatus())) {
            releaseService.approve(releaseId, command.releaseApprover(), command.releaseApprovalOpinion());
            current = releaseMapper.selectById(releaseId);
            if (current == null) {
                throw new ServiceException("首批准入影子发布审批后查询失败");
            }
        }
        if ("APPROVED".equals(current.getApprovalStatus())) {
            RiskStrategyReleaseVo activated = releaseService.activateAt(releaseId, now);
            return new ReleaseResult(releaseId, activated != null && "ACTIVE".equals(activated.getReleaseStatus()));
        }
        return new ReleaseResult(releaseId, false);
    }

    private void requireText(String value, String field) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException(field + "不能为空");
        }
    }

    private record VariableSetResult(Long variableSetId, String artifactHash) {
    }

    /** 合并反欺诈变量后的授信冻结变量集初始化结果。 */
    public record MergedVariableSetResult(Long variableSetId, String version, String artifactHash,
                                          int variableCount) {
    }

    /** 含反欺诈阶段的授信资产初始化结果；仅创建影子发布，不替换冠军。 */
    public record StagedProvisionResult(
        Long variableSetId,
        String variableSetVersion,
        String variableSetArtifactHash,
        Long fraudModelVersionId,
        Long yDefId,
        Long modelId,
        Long modelVersionId,
        String modelArtifactHash,
        Long strategyId,
        Long strategyVersionId,
        String strategyVersion,
        String strategyArtifactHash,
        Long shadowReleaseId,
        String shadowReleaseNo,
        boolean shadowReleaseActive
    ) {
    }

    private record CandidateModelResult(Long modelId, Long modelVersionId, String modelArtifactHash,
                                        String modelStatus) {
    }

    private record CandidateStrategyResult(Long strategyId, Long strategyVersionId, String strategyStatus) {
    }

    private record ModelResult(Long modelId, Long modelVersionId, String artifactHash) {
    }

    private record StrategyResult(Long strategyId, Long strategyVersionId, String strategyVersionNo,
                                  String artifactHash) {
    }

    private record ReleaseResult(Long releaseId, boolean active) {
    }

    /** 首批准入发布参数；生产验证证据、回归样本与审批人由调用方提供，不在代码中伪造。 */
    public record ProvisionCommand(
        String submitter,
        String releaseApprover,
        String releaseApprovalOpinion,
        LocalDateTime effectiveTime,
        String guardrailJson,
        ModelRegistration modelRegistration,
        ModelApproval modelApproval,
        RiskModelValidationBo independentValidation,
        StrategyApproval strategyApproval,
        List<StrategyRegressionSample> regressionSamples,
        BigDecimal allowedDifferenceRate,
        String remark
    ) {
    }

    /** 候选草稿所需真实开发与训练范围元数据；不包含验证或审批结论。 */
    public record CandidateRegistration(Long developerId, LocalDateTime trainingStartTime,
                                        LocalDateTime trainingEndTime, Long trainingSampleCount,
                                        String trainingScope) {
    }

    /** 授信候选草稿编排结果，状态由数据库真实版本状态返回。 */
    public record CandidateDraftResult(Long variableSetId, String variableSetVersion, Long yDefId,
                                       Long modelId, Long modelVersionId, String modelArtifactHash,
                                       String modelStatus, Long strategyId, Long strategyVersionId,
                                       String strategyStatus) {
    }

    /** A卡评分卡版本登记信息。 */
    public record ModelRegistration(
        Long developerId,
        LocalDateTime trainingStartTime,
        LocalDateTime trainingEndTime,
        Long trainingSampleCount,
        String trainingScope
    ) {
    }

    /** A卡评分卡部署审批信息。 */
    public record ModelApproval(Long approverId, String opinion) {
    }

    /** 策略版本审批信息。 */
    public record StrategyApproval(String approver, String opinion) {
    }

    /** 首批准入发布结果。 */
    public record ProvisionResult(
        Long variableSetId,
        String variableSetVersion,
        String variableSetArtifactHash,
        Long yDefId,
        Long modelId,
        Long modelVersionId,
        String modelArtifactHash,
        Long strategyId,
        Long strategyVersionId,
        String strategyVersion,
        String strategyArtifactHash,
        Long shadowReleaseId,
        String shadowReleaseNo,
        boolean shadowReleaseActive
    ) {
    }
}
