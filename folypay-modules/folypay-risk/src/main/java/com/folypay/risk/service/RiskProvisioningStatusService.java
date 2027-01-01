package com.folypay.risk.service;

import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.core.strategy.FirstBatchCreditAdmissionCatalog;
import com.folypay.risk.core.strategy.FraudScorecardCatalog;
import com.folypay.risk.core.strategy.FraudScriptCatalog;
import com.folypay.risk.core.strategy.StrategyDefinition;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyStage;
import com.folypay.risk.core.variable.CoreVariableCatalog;
import com.folypay.risk.core.variable.FraudVariableCatalog;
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
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 风险变量目录初始化状态快照；状态只读计算，不创建任务表或补写资产。 */
@Service
@RequiredArgsConstructor
public class RiskProvisioningStatusService {

    private static final Set<String> MODEL_READY_STATUSES =
        Set.of("APPROVED", "DEPLOYED", "CHALLENGER", "DEGRADED", "STANDBY");
    private static final Set<String> STRATEGY_READY_STATUSES = Set.of("APPROVED", "PUBLISHED");

    private final RiskVariableMapper variableMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final RiskVariableSetMapper variableSetMapper;

    @Autowired(required = false)
    private RiskVariableSetItemMapper variableSetItemMapper;
    @Autowired(required = false)
    private RiskModelMapper modelMapper;
    @Autowired(required = false)
    private RiskModelVersionMapper modelVersionMapper;
    @Autowired(required = false)
    private RiskStrategyMapper strategyMapper;
    @Autowired(required = false)
    private RiskStrategyVersionMapper strategyVersionMapper;
    @Autowired(required = false)
    private StrategyDefinitionCodec strategyCodec;

    /** 查询反欺诈与核心变量目录、合并变量集及反欺诈模型/策略阶段就绪情况。 */
    public ProvisioningStatus queryStatus() {
        CatalogStatus fraud = catalogStatus(FraudVariableCatalog.variableCodes(),
            List.of(FraudVariableCatalog.VARIABLE_SET_CODE));
        CatalogStatus core = catalogStatus(List.copyOf(CoreVariableCatalog.all().keySet()),
            List.of(CoreVariableCatalog.CASH_SET_CODE, CoreVariableCatalog.INSTALLMENT_SET_CODE));
        return new ProvisioningStatus(fraud, core, mergedVariableSetStatus(), fraudModelStatus(),
            fraudStageStatus());
    }

    private static int expectedMergedDefinitionCount() {
        Set<String> expectedCodes = new LinkedHashSet<>(FirstBatchCreditAdmissionCatalog.variableCodes());
        expectedCodes.addAll(FraudVariableCatalog.variableCodes());
        return expectedCodes.size();
    }

    private MergedVariableSetStatus mergedVariableSetStatus() {
        String setCode = FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE;
        String versionNo = FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION;
        Set<String> expectedCodes = new LinkedHashSet<>(FirstBatchCreditAdmissionCatalog.variableCodes());
        expectedCodes.addAll(FraudVariableCatalog.variableCodes());
        RiskVariableSet merged = variableSetMapper.selectByVersion(setCode, versionNo);
        if (merged == null) {
            return new MergedVariableSetStatus(setCode, versionNo, null, null, null,
                expectedCodes.size(), 0, false);
        }
        int itemCount = 0;
        if (variableSetItemMapper != null) {
            List<RiskVariableSetItem> items = variableSetItemMapper.selectBySetId(merged.getVariableSetId());
            itemCount = items == null ? 0 : items.size();
        }
        boolean ready = variableSetItemMapper != null
            && "PUBLISHED".equals(merged.getVersionStatus())
            && itemCount == expectedCodes.size();
        return new MergedVariableSetStatus(setCode, versionNo, merged.getVariableSetId(),
            merged.getVersionStatus(), merged.getArtifactHash(), expectedCodes.size(), itemCount, ready);
    }

    private FraudModelStatus fraudModelStatus() {
        String modelCode = FraudScorecardCatalog.MODEL_CODE;
        RiskModel model = modelMapper == null ? null : modelMapper.selectByCode(modelCode);
        if (model == null) {
            return new FraudModelStatus(modelCode, null, null, null, null, null, false);
        }
        RiskModelVersion version = null;
        if (modelVersionMapper != null) {
            version = model.getChampionVersionId() != null
                ? modelVersionMapper.selectById(model.getChampionVersionId())
                : modelVersionMapper.selectByModelAndVersion(model.getModelId(),
                    FraudScorecardCatalog.MODEL_VERSION);
        }
        if (version == null) {
            return new FraudModelStatus(modelCode, model.getModelId(), null,
                FraudScorecardCatalog.MODEL_VERSION, null, null, false);
        }
        boolean ready = "APPROVED".equals(version.getApprovalStatus())
            && MODEL_READY_STATUSES.contains(version.getVersionStatus());
        return new FraudModelStatus(modelCode, model.getModelId(), version.getModelVersionId(),
            version.getVersionNo(), version.getVersionStatus(), version.getApprovalStatus(), ready);
    }

    private FraudStageStatus fraudStageStatus() {
        String strategyCode = FirstBatchCreditAdmissionCatalog.STRATEGY_CODE;
        RiskStrategy strategy = strategyMapper == null ? null : strategyMapper.selectByCode(strategyCode);
        if (strategy == null) {
            return new FraudStageStatus(strategyCode, null, null, null, null, List.of(), false, false);
        }
        String currentVersion = strategy.getCurrentVersion();
        RiskStrategyVersion version = currentVersion == null || currentVersion.isBlank()
            || strategyVersionMapper == null ? null
            : strategyVersionMapper.selectByVersion(strategy.getStrategyId(), currentVersion);
        if (version == null) {
            return new FraudStageStatus(strategyCode, strategy.getStrategyId(), null, currentVersion,
                null, List.of(), false, false);
        }
        List<String> stageCodes = List.of();
        boolean gated = false;
        if (strategyCodec != null && version.getDefinitionJson() != null
            && !version.getDefinitionJson().isBlank()) {
            try {
                StrategyDefinition definition = strategyCodec.parse(version.getDefinitionJson());
                stageCodes = definition.stages().stream().map(StrategyStage::code).toList();
                gated = definition.stages().stream()
                    .anyMatch(stage -> FirstBatchCreditAdmissionCatalog.CREDIT_STAGE_CODE.equals(stage.code())
                        && FraudScriptCatalog.STAGE_CODE.equals(stage.gateFromStage())
                        && stage.allowedVerdicts().contains("PASS"));
            } catch (RuntimeException ignored) {
                stageCodes = List.of();
                gated = false;
            }
        }
        boolean ready = STRATEGY_READY_STATUSES.contains(version.getVersionStatus())
            && stageCodes.contains(FraudScriptCatalog.STAGE_CODE) && gated;
        return new FraudStageStatus(strategyCode, strategy.getStrategyId(), version.getStrategyVersionId(),
            version.getVersionNo(), version.getVersionStatus(), stageCodes, gated, ready);
    }

    private CatalogStatus catalogStatus(List<String> variableCodes, List<String> setCodes) {
        List<RiskVariable> variables = variableMapper.selectList(QueryBuilder.lambda(RiskVariable.class)
            .in(RiskVariable::getVariableCode, variableCodes)
            .build());
        List<Long> variableIds = variables == null ? List.of() : variables.stream().map(RiskVariable::getVariableId).toList();
        long publishedVersions = 0;
        long validationPassedVersions = 0;
        if (!variableIds.isEmpty()) {
            publishedVersions = variableVersionMapper.selectCount(QueryBuilder.lambda(RiskVariableVersion.class)
                .in(RiskVariableVersion::getVariableId, variableIds)
                .eq(RiskVariableVersion::getVersionStatus, "PUBLISHED")
                .build());
            validationPassedVersions = variableVersionMapper.selectCount(QueryBuilder.lambda(RiskVariableVersion.class)
                .in(RiskVariableVersion::getVariableId, variableIds)
                .eq(RiskVariableVersion::getVersionStatus, "PUBLISHED")
                .eq(RiskVariableVersion::getValidationStatus, "PASSED")
                .build());
        }
        long publishedSets = variableSetMapper.selectCount(QueryBuilder.lambda(RiskVariableSet.class)
            .in(RiskVariableSet::getSetCode, setCodes)
            .eq(RiskVariableSet::getVersionNo, "V1")
            .eq(RiskVariableSet::getVersionStatus, "PUBLISHED")
            .build());
        int expectedDefinitions = variableCodes.size();
        int expectedSets = setCodes.size();
        boolean initialized = variables != null && variables.size() == expectedDefinitions
            && publishedVersions == expectedDefinitions && publishedSets == expectedSets;
        return new CatalogStatus(expectedDefinitions, variables == null ? 0 : variables.size(),
            publishedVersions, validationPassedVersions, expectedSets, publishedSets, initialized);
    }

    /** 单类变量目录的状态；initialized 表示编目完成，不代表全部版本已通过验证。 */
    public record CatalogStatus(int expectedDefinitions, int definitions, long publishedVersions,
                                long validationPassedVersions, int expectedSets, long publishedSets,
                                boolean initialized) {
    }

    /** 合并变量集状态：published 且包含授信与反欺诈全部去重变量时 ready。 */
    public record MergedVariableSetStatus(String setCode, String versionNo, Long variableSetId,
                                          String versionStatus, String artifactHash,
                                          int expectedDefinitions, int itemCount, boolean ready) {
    }

    /** 反欺诈评分卡模型就绪状态：存在已批准且未退役的可用版本时 ready。 */
    public record FraudModelStatus(String modelCode, Long modelId, Long modelVersionId, String versionNo,
                                   String versionStatus, String approvalStatus, boolean ready) {
    }

    /** 授信策略反欺诈阶段就绪状态：当前版本含 FRAUD 阶段且 CREDIT 阶段由其 PASS 门控时 ready。 */
    public record FraudStageStatus(String strategyCode, Long strategyId, Long strategyVersionId,
                                   String versionNo, String versionStatus, List<String> stageCodes,
                                   boolean gatedToCredit, boolean ready) {
    }

    /** 风险变量目录、合并变量集与反欺诈阶段初始化状态。 */
    public record ProvisioningStatus(CatalogStatus fraudVariables, CatalogStatus coreVariables,
                                     MergedVariableSetStatus mergedVariables,
                                     FraudModelStatus fraudModel,
                                     FraudStageStatus fraudStage) {
        public ProvisioningStatus(CatalogStatus fraudVariables, CatalogStatus coreVariables) {
            this(fraudVariables, coreVariables,
                new MergedVariableSetStatus(FirstBatchCreditAdmissionCatalog.VARIABLE_SET_CODE,
                    FirstBatchCreditAdmissionCatalog.MERGED_VARIABLE_SET_VERSION, null, null, null,
                    expectedMergedDefinitionCount(), 0, false),
                new FraudModelStatus(FraudScorecardCatalog.MODEL_CODE, null, null, null, null, null, false),
                new FraudStageStatus(FirstBatchCreditAdmissionCatalog.STRATEGY_CODE, null, null, null, null,
                    List.of(), false, false));
        }
    }
}
