package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.variable.CoreVariableCatalog;
import com.folypay.risk.core.variable.CoreVariableCatalog.CoreVariableDefinition;
import com.folypay.risk.core.variable.DerivedExpressionParser;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableLineage;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.bo.RiskVariableLineageBo;
import com.folypay.risk.mapper.RiskVariableLineageMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 首批核心变量初始化：幂等创建现金消费贷与消费分期变量定义、V1版本、依赖血缘和冻结变量集，
 * 并调用正式发布流程完成依赖校验与版本发布。
 */
@Service
@RequiredArgsConstructor
public class CoreVariableInitializationService {

    private static final String ENGINE_VERSION = "FUNC-1";
    private static final String WINDOW_ENGINE_VERSION = "WINDOW-1";
    private static final String DEFAULT_FRESHNESS_MS = "86400000";
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private final RiskVariableMapper variableMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final RiskVariableSetMapper variableSetMapper;
    private final RiskVariableSetItemMapper variableSetItemMapper;
    private final RiskVariableLineageMapper lineageMapper;
    private final IRiskVariableVersionService variableVersionService;
    private final IRiskVariableSetService variableSetService;
    private final IRiskVariableLineageService variableLineageService;

    /**
     * 幂等初始化核心变量定义、版本、依赖血缘与现金/分期变量集；重复执行不会产生重复数据。
     */
    @Transactional(rollbackFor = Exception.class)
    public InitializationResult initialize() {
        validateCatalog();
        Map<String, Long> variableIds = new LinkedHashMap<>();
        Map<String, Long> versionIds = new LinkedHashMap<>();
        for (CoreVariableDefinition definition : CoreVariableCatalog.all().values()) {
            RiskVariable variable = ensureVariable(definition);
            RiskVariableVersion version = ensureVersion(variable, definition);
            ensureDependencyLineage(variable, version, definition, variableIds);
            variableIds.put(definition.variableCode(), variable.getVariableId());
            versionIds.put(definition.variableCode(), version.getVariableVersionId());
        }
        Map<String, Long> setIds = new LinkedHashMap<>();
        setIds.put(CoreVariableCatalog.PRODUCT_CASH, ensureSet(CoreVariableCatalog.PRODUCT_CASH,
            "现金消费贷核心变量集", variableIds, versionIds));
        setIds.put(CoreVariableCatalog.PRODUCT_INSTALLMENT, ensureSet(CoreVariableCatalog.PRODUCT_INSTALLMENT,
            "消费分期核心变量集", variableIds, versionIds));
        return new InitializationResult(variableIds, versionIds, setIds);
    }

    private RiskVariable ensureVariable(CoreVariableDefinition definition) {
        RiskVariable existing = variableMapper.selectByCode(definition.variableCode());
        if (existing != null) {
            return existing;
        }
        RiskVariable variable = new RiskVariable();
        variable.setVariableId(IdWorker.getId());
        variable.setVariableCode(definition.variableCode());
        variable.setVariableName(definition.variableName());
        variable.setBusinessDefinition(definition.businessDefinition());
        variable.setDataType(definition.dataType());
        variable.setNumericPrecision(definition.numericPrecision());
        variable.setNumericScale(definition.numericScale());
        variable.setUnit("");
        variable.setSourceType(definition.sourceType());
        variable.setSourceCode(definition.sourceCode());
        variable.setSensitiveLevel("INTERNAL");
        variable.setCurrentVersion("");
        variable.setVariableStatus("DRAFT");
        variable.setRemark("CORE_INIT");
        variable.setDelFlag("0");
        if (variableMapper.insert(variable) <= 0) {
            throw new ServiceException("核心变量定义保存失败: " + definition.variableCode());
        }
        if (variableMapper.selectByCode(definition.variableCode()) == null) {
            // 单元测试环境未回查存储时仍复用已分配ID，不额外发起重复写入
            return variable;
        }
        return variableMapper.selectByCode(definition.variableCode());
    }

    private RiskVariableVersion ensureVersion(RiskVariable variable, CoreVariableDefinition definition) {
        RiskVariableVersion existing = variableVersionMapper.selectByVersion(variable.getVariableId(),
            CoreVariableCatalog.INITIAL_VERSION);
        if (existing != null) {
            return existing;
        }
        RiskVariableVersion version = new RiskVariableVersion();
        version.setVariableVersionId(IdWorker.getId());
        version.setVariableId(variable.getVariableId());
        version.setVersionNo(CoreVariableCatalog.INITIAL_VERSION);
        version.setSourceType(definition.sourceType());
        version.setSourceCode(definition.sourceCode());
        version.setDataType(definition.dataType());
        version.setNumericPrecision(definition.numericPrecision());
        version.setNumericScale(definition.numericScale());
        version.setCalcLogic(definition.calcLogic());
        version.setWindowType(definition.windowType());
        version.setWindowValue(definition.windowValue());
        version.setWindowUnit(definition.windowUnit());
        version.setEngineVersion("DERIVED".equals(definition.sourceType()) ? ENGINE_VERSION : WINDOW_ENGINE_VERSION);
        version.setOnlineImplHash(EncryptUtils.encryptBySha256(definition.variableCode() + "|ONLINE|"
            + definition.calcLogic()));
        version.setOfflineImplHash(EncryptUtils.encryptBySha256(definition.variableCode() + "|OFFLINE|"
            + definition.calcLogic()));
        version.setConsistencyTolerance(definition.consistencyTolerance());
        version.setNullRateThreshold(new BigDecimal("0.10"));
        version.setFreshnessThresholdMs(Long.valueOf(DEFAULT_FRESHNESS_MS));
        version.setDriftThreshold(new BigDecimal("0.10"));
        version.setMissingPolicy(definition.missingPolicy());
        version.setDefaultValue("");
        version.setVersionStatus("DRAFT");
        version.setValidationStatus("NOT_RUN");
        version.setValidationReport("");
        version.setRemark("CORE_INIT");
        version.setDelFlag("0");
        if (variableVersionMapper.insert(version) <= 0) {
            throw new ServiceException("核心变量版本保存失败: " + definition.variableCode());
        }
        return version;
    }

    private void ensureDependencyLineage(RiskVariable variable, RiskVariableVersion version,
                                         CoreVariableDefinition definition, Map<String, Long> variableIds) {
        if (definition.dependencies().isEmpty()) {
            if (!"PUBLISHED".equals(version.getVersionStatus())) {
                variableVersionService.publish(version.getVariableVersionId());
                version.setVersionStatus("PUBLISHED");
            }
            return;
        }
        List<RiskVariableLineage> graph = lineageMapper.selectGraph();
        Set<String> existingEdges = graph == null ? Set.of() : graph.stream()
            .filter(edge -> "VARIABLE".equals(edge.getTargetType())
                && definition.variableCode().equals(edge.getTargetCode())
                && CoreVariableCatalog.INITIAL_VERSION.equals(edge.getTargetVersion()))
            .map(edge -> edge.getSourceCode() + "->" + edge.getTargetCode())
            .collect(Collectors.toSet());
        for (String dependency : definition.dependencies()) {
            String edgeKey = dependency + "->" + definition.variableCode();
            if (existingEdges.contains(edgeKey)) {
                continue;
            }
            RiskVariableLineageBo lineage = new RiskVariableLineageBo();
            lineage.setVariableVersionId(version.getVariableVersionId());
            lineage.setSourceType("VARIABLE");
            lineage.setSourceId(variableIds.get(dependency));
            lineage.setSourceCode(dependency);
            lineage.setSourceVersion(CoreVariableCatalog.INITIAL_VERSION);
            lineage.setTargetType("VARIABLE");
            lineage.setTargetId(variable.getVariableId());
            lineage.setTargetCode(definition.variableCode());
            lineage.setTargetVersion(CoreVariableCatalog.INITIAL_VERSION);
            lineage.setRelationType("DERIVE");
            variableLineageService.insertByBo(lineage);
            existingEdges.add(edgeKey);
        }
        if (!"PUBLISHED".equals(version.getVersionStatus())) {
            variableVersionService.publish(version.getVariableVersionId());
            version.setVersionStatus("PUBLISHED");
        }
    }

    private Long ensureSet(String productType, String setName, Map<String, Long> variableIds,
                           Map<String, Long> versionIds) {
        String setCode = CoreVariableCatalog.setCode(productType);
        RiskVariableSet variableSet = variableSetMapper.selectByVersion(setCode, CoreVariableCatalog.INITIAL_VERSION);
        if (variableSet == null) {
            variableSet = new RiskVariableSet();
            variableSet.setVariableSetId(IdWorker.getId());
            variableSet.setSetCode(setCode);
            variableSet.setSetName(setName);
            variableSet.setVersionNo(CoreVariableCatalog.INITIAL_VERSION);
            variableSet.setPurpose("STRATEGY");
            variableSet.setVersionStatus("DRAFT");
            variableSet.setArtifactHash("");
            variableSet.setDescription("首批核心变量集-" + productType);
            variableSet.setRemark("CORE_INIT");
            variableSet.setDelFlag("0");
            if (variableSetMapper.insert(variableSet) <= 0) {
                throw new ServiceException("核心变量集保存失败: " + setCode);
            }
        }
        List<RiskVariableSetItem> existingItems = variableSetItemMapper.selectBySetId(variableSet.getVariableSetId());
        Set<String> existingCodes = existingItems == null ? Set.of() : existingItems.stream()
            .map(RiskVariableSetItem::getVariableCode).collect(Collectors.toSet());
        int sort = existingCodes.size() + 1;
        for (String code : CoreVariableCatalog.productCodes(productType)) {
            if (existingCodes.contains(code)) {
                continue;
            }
            Long variableId = variableIds.get(code);
            Long versionId = versionIds.get(code);
            if (variableId == null || versionId == null) {
                throw new ServiceException("核心变量集引用了未初始化变量: " + code);
            }
            RiskVariableSetItem item = new RiskVariableSetItem();
            item.setItemId(IdWorker.getId());
            item.setVariableSetId(variableSet.getVariableSetId());
            item.setVariableId(variableId);
            item.setVariableVersionId(versionId);
            item.setVariableCode(code);
            item.setVariableVersion(CoreVariableCatalog.INITIAL_VERSION);
            item.setAliasName(code);
            item.setSortNo(sort++);
            item.setRequiredFlag("Y");
            item.setMissingPolicy("FAIL");
            item.setDelFlag("0");
            if (variableSetItemMapper.insert(item) <= 0) {
                throw new ServiceException("核心变量集明细保存失败: " + code);
            }
        }
        if (!"PUBLISHED".equals(variableSet.getVersionStatus())) {
            variableSetService.publish(variableSet.getVariableSetId());
            variableSet.setVersionStatus("PUBLISHED");
        }
        return variableSet.getVariableSetId();
    }

    private void validateCatalog() {
        for (CoreVariableDefinition definition : CoreVariableCatalog.all().values()) {
            if (definition.dependencies().isEmpty()) {
                continue;
            }
            if (!"DERIVED".equals(definition.sourceType())) {
                throw new ServiceException("仅派生核心变量允许声明依赖: " + definition.variableCode());
            }
            try {
                Map<String, Object> logic = JSON_MAPPER.readValue(definition.calcLogic(), new TypeReference<>() {
                });
                DerivedExpressionParser.parseLogic(logic);
            } catch (RuntimeException exception) {
                throw new ServiceException("核心派生变量表达式非法: " + definition.variableCode() + " -> "
                    + exception.getMessage(), exception);
            }
            for (String productType : definition.productTypes()) {
                List<String> codes = CoreVariableCatalog.productCodes(productType);
                if (!codes.contains(definition.variableCode())) {
                    throw new ServiceException("核心变量未纳入产品变量集: " + definition.variableCode());
                }
                for (String dependency : definition.dependencies()) {
                    CoreVariableCatalog.definition(dependency);
                    if (!codes.contains(dependency)) {
                        throw new ServiceException("核心变量依赖未纳入同一产品变量集: " + definition.variableCode()
                            + " -> " + dependency);
                    }
                }
            }
        }
    }

    /**
     * 初始化结果：核心变量、版本与产品变量集ID。
     */
    public record InitializationResult(
        Map<String, Long> variableIdsByCode,
        Map<String, Long> versionIdsByCode,
        Map<String, Long> variableSetIdsByProduct
    ) {
        public InitializationResult {
            variableIdsByCode = Map.copyOf(variableIdsByCode);
            versionIdsByCode = Map.copyOf(versionIdsByCode);
            variableSetIdsByProduct = Map.copyOf(variableSetIdsByProduct);
        }
    }
}
