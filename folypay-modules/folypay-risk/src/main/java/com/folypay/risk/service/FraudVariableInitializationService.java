package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.variable.FraudVariableCatalog;
import com.folypay.risk.core.variable.FraudVariableCatalog.FraudVariableDefinition;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.vo.RiskVariableSetVo;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 反欺诈变量初始化：幂等创建入口核身、行为序列、设备、关系网络与名单变量定义、V1版本及
 * 冻结变量集，并调用正式发布流程完成版本与变量集发布。
 */
@Service
@RequiredArgsConstructor
public class FraudVariableInitializationService {

    private static final String ENGINE_VERSION = "ENGINE-1";
    private static final String DEFAULT_FRESHNESS_MS = "86400000";

    private final RiskVariableMapper variableMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final RiskVariableSetMapper variableSetMapper;
    private final RiskVariableSetItemMapper variableSetItemMapper;
    private final IRiskVariableVersionService variableVersionService;
    private final IRiskVariableSetService variableSetService;

    /**
     * 幂等初始化反欺诈变量、版本与冻结变量集；重复执行不会产生重复数据。
     */
    @Transactional(rollbackFor = Exception.class)
    public InitializationResult initialize() {
        Map<String, Long> variableIds = new LinkedHashMap<>();
        Map<String, Long> versionIds = new LinkedHashMap<>();
        for (FraudVariableDefinition definition : FraudVariableCatalog.definitions()) {
            RiskVariable variable = ensureVariable(definition);
            RiskVariableVersion version = ensureVersion(variable, definition);
            if (!"PUBLISHED".equals(version.getVersionStatus())) {
                variableVersionService.publish(version.getVariableVersionId());
                version.setVersionStatus("PUBLISHED");
            }
            variableIds.put(definition.variableCode(), variable.getVariableId());
            versionIds.put(definition.variableCode(), version.getVariableVersionId());
        }
        VariableSetResult variableSet = ensureSet(variableIds, versionIds);
        return new InitializationResult(variableIds, versionIds, variableSet.variableSetId(),
            variableSet.artifactHash());
    }

    private RiskVariable ensureVariable(FraudVariableDefinition definition) {
        RiskVariable existing = variableMapper.selectByCode(definition.variableCode());
        if (existing != null) {
            validateExistingSource(existing, definition);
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
        variable.setRemark("FRAUD_INIT");
        variable.setDelFlag("0");
        if (variableMapper.insert(variable) <= 0) {
            throw new ServiceException("反欺诈变量定义保存失败: " + definition.variableCode());
        }
        RiskVariable reloaded = variableMapper.selectByCode(definition.variableCode());
        return reloaded == null ? variable : reloaded;
    }

    private void validateExistingSource(RiskVariable existing, FraudVariableDefinition definition) {
        if (!Objects.equals(existing.getDataType(), definition.dataType())
            || !Objects.equals(existing.getSourceType(), definition.sourceType())
            || !Objects.equals(existing.getSourceCode(), definition.sourceCode())) {
            throw new ServiceException("已存在同名变量但定义与反欺诈变量契约不一致: " + definition.variableCode());
        }
    }

    private RiskVariableVersion ensureVersion(RiskVariable variable, FraudVariableDefinition definition) {
        RiskVariableVersion existing = variableVersionMapper.selectByVersion(variable.getVariableId(),
            FraudVariableCatalog.INITIAL_VERSION);
        if (existing != null) {
            return existing;
        }
        RiskVariableVersion version = new RiskVariableVersion();
        version.setVariableVersionId(IdWorker.getId());
        version.setVariableId(variable.getVariableId());
        version.setVersionNo(FraudVariableCatalog.INITIAL_VERSION);
        version.setSourceType(definition.sourceType());
        version.setSourceCode(definition.sourceCode());
        version.setDataType(definition.dataType());
        version.setNumericPrecision(definition.numericPrecision());
        version.setNumericScale(definition.numericScale());
        version.setCalcLogic(definition.calcLogic());
        version.setWindowType("NONE");
        version.setWindowValue(0);
        version.setWindowUnit("NONE");
        version.setEngineVersion(ENGINE_VERSION);
        version.setOnlineImplHash(EncryptUtils.encryptBySha256(definition.variableCode() + "|ONLINE|"
            + definition.calcLogic()));
        version.setOfflineImplHash(EncryptUtils.encryptBySha256(definition.variableCode() + "|OFFLINE|"
            + definition.calcLogic()));
        version.setConsistencyTolerance(BigDecimal.ZERO);
        version.setNullRateThreshold(new BigDecimal("0.10"));
        version.setFreshnessThresholdMs(Long.valueOf(DEFAULT_FRESHNESS_MS));
        version.setDriftThreshold(new BigDecimal("0.10"));
        version.setMissingPolicy(definition.missingPolicy());
        version.setDefaultValue("");
        version.setVersionStatus("DRAFT");
        version.setValidationStatus("NOT_RUN");
        version.setValidationReport("");
        version.setRemark("FRAUD_INIT");
        version.setDelFlag("0");
        if (variableVersionMapper.insert(version) <= 0) {
            throw new ServiceException("反欺诈变量版本保存失败: " + definition.variableCode());
        }
        return version;
    }

    private VariableSetResult ensureSet(Map<String, Long> variableIds, Map<String, Long> versionIds) {
        String setCode = FraudVariableCatalog.VARIABLE_SET_CODE;
        String versionNo = FraudVariableCatalog.VARIABLE_SET_VERSION;
        RiskVariableSet variableSet = variableSetMapper.selectByVersion(setCode, versionNo);
        if (variableSet == null) {
            variableSet = new RiskVariableSet();
            variableSet.setVariableSetId(IdWorker.getId());
            variableSet.setSetCode(setCode);
            variableSet.setSetName(FraudVariableCatalog.VARIABLE_SET_NAME);
            variableSet.setVersionNo(versionNo);
            variableSet.setPurpose("STRATEGY");
            variableSet.setVersionStatus("DRAFT");
            variableSet.setArtifactHash("");
            variableSet.setDescription("反欺诈入口核身、行为序列、设备指纹、关系网络与名单特征冻结变量集");
            variableSet.setRemark("FRAUD_INIT");
            variableSet.setDelFlag("0");
            if (variableSetMapper.insert(variableSet) <= 0) {
                throw new ServiceException("反欺诈变量集保存失败: " + setCode);
            }
        }
        List<RiskVariableSetItem> existingItems = variableSetItemMapper.selectBySetId(variableSet.getVariableSetId());
        Map<String, RiskVariableSetItem> existingByCode = new LinkedHashMap<>();
        if (existingItems != null) {
            existingItems.forEach(item -> existingByCode.put(item.getVariableCode(), item));
        }
        Set<String> expectedCodes = FraudVariableCatalog.variableCodes().stream().collect(Collectors.toSet());
        if (!expectedCodes.containsAll(existingByCode.keySet())) {
            throw new ServiceException("已存在反欺诈变量集包含契约外变量: " + setCode);
        }
        List<FraudVariableDefinition> definitions = FraudVariableCatalog.definitions();
        for (int index = 0; index < definitions.size(); index++) {
            FraudVariableDefinition definition = definitions.get(index);
            RiskVariableSetItem existing = existingByCode.get(definition.variableCode());
            if (existing != null) {
                validateVariableItem(existing, definition, versionNo);
                continue;
            }
            if ("PUBLISHED".equals(variableSet.getVersionStatus())) {
                throw new ServiceException("已发布反欺诈变量集缺少变量定义: " + definition.variableCode());
            }
            Long variableId = variableIds.get(definition.variableCode());
            Long versionId = versionIds.get(definition.variableCode());
            if (variableId == null || versionId == null) {
                throw new ServiceException("反欺诈变量集引用了未初始化变量: " + definition.variableCode());
            }
            RiskVariableSetItem item = new RiskVariableSetItem();
            item.setItemId(IdWorker.getId());
            item.setVariableSetId(variableSet.getVariableSetId());
            item.setVariableId(variableId);
            item.setVariableVersionId(versionId);
            item.setVariableCode(definition.variableCode());
            item.setVariableVersion(versionNo);
            item.setAliasName(definition.variableCode());
            item.setSortNo(index + 1);
            item.setRequiredFlag(definition.requiredFlag());
            item.setMissingPolicy(definition.missingPolicy());
            item.setDelFlag("0");
            if (variableSetItemMapper.insert(item) <= 0) {
                throw new ServiceException("反欺诈变量集明细保存失败: " + definition.variableCode());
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
            throw new ServiceException("反欺诈变量集发布后缺少冻结制品哈希");
        }
        return new VariableSetResult(variableSet.getVariableSetId(), hash);
    }

    private void validateVariableItem(RiskVariableSetItem item, FraudVariableDefinition definition,
                                      String versionNo) {
        if (!Objects.equals(definition.requiredFlag(), item.getRequiredFlag())
            || !Objects.equals(definition.missingPolicy(), item.getMissingPolicy())
            || !versionNo.equals(item.getVariableVersion())) {
            throw new ServiceException("已存在反欺诈变量集定义与当前配置不一致: " + definition.variableCode());
        }
    }

    private record VariableSetResult(Long variableSetId, String artifactHash) {
    }

    /** 反欺诈变量初始化结果：变量、版本与冻结变量集ID及制品哈希。 */
    public record InitializationResult(
        Map<String, Long> variableIdsByCode,
        Map<String, Long> versionIdsByCode,
        Long variableSetId,
        String variableSetArtifactHash
    ) {
        public InitializationResult {
            variableIdsByCode = Map.copyOf(variableIdsByCode);
            versionIdsByCode = Map.copyOf(versionIdsByCode);
        }
    }
}
