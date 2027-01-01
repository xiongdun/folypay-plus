package com.folypay.risk.core.strategy;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.rule.ValueType;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskModelVersion;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskModelVersionMapper;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 核对策略条件引用的变量存在、有效、版本已发布且类型兼容。
 */
@Component
public class StrategyDependencyValidator {

    private static final Set<String> APPROVED_MODEL_STATUSES = Set.of(
        "APPROVED", "DEPLOYED", "CHALLENGER", "DEGRADED", "STANDBY");
    private static final Set<String> LIST_TYPES = Set.of("BLACK", "WHITE", "GRAY");
    private static final Set<String> LIST_UNAVAILABLE_POLICIES = Set.of("FAIL_FAST", "DEGRADE");
    private static final Set<String> LIST_UNAVAILABLE_ACTIONS = Set.of("FAIL", "MANUAL", "WAITING_DATA");

    private final RiskVariableMapper variableMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final RiskVariableSetMapper variableSetMapper;
    private final RiskVariableSetItemMapper variableSetItemMapper;
    private final RiskModelVersionMapper modelVersionMapper;

    public StrategyDependencyValidator(RiskVariableMapper variableMapper,
                                       RiskVariableVersionMapper variableVersionMapper,
                                       RiskVariableSetMapper variableSetMapper,
                                       RiskVariableSetItemMapper variableSetItemMapper) {
        this(variableMapper, variableVersionMapper, variableSetMapper, variableSetItemMapper, null);
    }

    @Autowired
    public StrategyDependencyValidator(RiskVariableMapper variableMapper,
                                       RiskVariableVersionMapper variableVersionMapper,
                                       RiskVariableSetMapper variableSetMapper,
                                       RiskVariableSetItemMapper variableSetItemMapper,
                                       RiskModelVersionMapper modelVersionMapper) {
        this.variableMapper = variableMapper;
        this.variableVersionMapper = variableVersionMapper;
        this.variableSetMapper = variableSetMapper;
        this.variableSetItemMapper = variableSetItemMapper;
        this.modelVersionMapper = modelVersionMapper;
    }

    /**
     * 校验策略依赖；固定变量集存在时，所有引用必须属于该版本。
     *
     * @param strategy           已编译策略
     * @param variableSetId      固定变量集ID
     * @param variableSetVersion 固定变量集版本
     */
    public void validate(CompiledStrategy strategy, Long variableSetId, String variableSetVersion) {
        Map<String, ValueType> dependencies = new LinkedHashMap<>();
        strategy.edges().forEach(edge -> collect(edge.condition(), dependencies));
        for (StrategyNode node : strategy.nodes()) {
            collectConfiguration(node.configuration(), dependencies);
            collectNodeVariableReferences(node, dependencies);
            validateNodeReference(node);
        }
        if (variableSetId != null) {
            validateVariableSet(strategy, variableSetId, variableSetVersion, dependencies);
            return;
        }
        dependencies.forEach(this::validateCurrentVariable);
    }

    private void collectNodeVariableReferences(StrategyNode node, Map<String, ValueType> dependencies) {
        if ("MODEL".equals(node.nodeType()) || "SCORECARD".equals(node.nodeType())) {
            Object configured = node.configuration().get("inputVariables") != null
                ? node.configuration().get("inputVariables") : node.configuration().get("inputs");
            if (configured != null) {
                if (!(configured instanceof List<?> list)) {
                    throw new StrategyValidationException("模型节点inputVariables必须为数组: " + node.nodeId());
                }
                for (Object item : list) {
                    String code = item instanceof Map<?, ?> map && map.get("variableCode") != null
                        ? map.get("variableCode").toString() : item == null ? null : item.toString();
                    if (code == null || code.isBlank()) {
                        throw new StrategyValidationException("模型节点inputVariables包含非法变量引用: "
                            + node.nodeId());
                    }
                    dependencies.putIfAbsent(code, null);
                }
            }
        } else if ("LIST".equals(node.nodeType())) {
            Object subjectHashVariable = node.configuration().get("subjectHashVariable");
            if (subjectHashVariable != null && !subjectHashVariable.toString().isBlank()) {
                dependencies.putIfAbsent(subjectHashVariable.toString(), null);
            }
        }
    }

    private void validateNodeReference(StrategyNode node) {
        if ("MODEL".equals(node.nodeType()) || "SCORECARD".equals(node.nodeType())) {
            validateModelReference(node);
        } else if ("LIST".equals(node.nodeType())) {
            validateListConfiguration(node);
        }
    }

    private void validateModelReference(StrategyNode node) {
        Object configured = node.configuration().get("modelVersionId");
        if (configured == null || configured.toString().isBlank()) {
            throw new StrategyValidationException("策略模型节点缺少固定模型版本ID: " + node.nodeId());
        }
        long modelVersionId;
        try {
            modelVersionId = Long.parseLong(configured.toString().trim());
        } catch (NumberFormatException exception) {
            throw new StrategyValidationException("策略模型节点固定模型版本ID非法: " + node.nodeId()
                + "/" + configured);
        }
        if (modelVersionMapper == null) {
            throw new StrategyValidationException("策略模型节点无法校验模型版本: " + node.nodeId());
        }
        RiskModelVersion modelVersion = modelVersionMapper.selectById(modelVersionId);
        if (modelVersion == null) {
            throw new StrategyValidationException("策略阶段节点引用了不存在的模型版本: " + node.nodeId()
                + "/" + modelVersionId);
        }
        if (!"APPROVED".equals(modelVersion.getApprovalStatus())
            || !APPROVED_MODEL_STATUSES.contains(modelVersion.getVersionStatus())) {
            throw new StrategyValidationException("策略阶段节点引用了未批准或不可用的模型版本: " + node.nodeId()
                + "/" + modelVersionId + " status=" + modelVersion.getVersionStatus()
                + " approval=" + modelVersion.getApprovalStatus());
        }
    }

    private void validateListConfiguration(StrategyNode node) {
        Map<String, Object> configuration = node.configuration();
        Object subjectType = configuration.get("subjectType");
        if (subjectType == null || subjectType.toString().isBlank()) {
            throw new StrategyValidationException("策略名单节点缺少对象类型: " + node.nodeId());
        }
        Object listType = configuration.get("listType");
        if (listType != null && !listType.toString().isBlank()
            && !LIST_TYPES.contains(listType.toString().trim().toUpperCase(java.util.Locale.ROOT))) {
            throw new StrategyValidationException("策略名单节点类型非法: " + node.nodeId() + "/" + listType);
        }
        Object unavailablePolicy = configuration.get("unavailablePolicy");
        if (unavailablePolicy != null && !unavailablePolicy.toString().isBlank()
            && !LIST_UNAVAILABLE_POLICIES.contains(unavailablePolicy.toString().trim().toUpperCase(java.util.Locale.ROOT))) {
            throw new StrategyValidationException("策略名单节点不可用策略非法: " + node.nodeId()
                + "/" + unavailablePolicy);
        }
        for (String key : List.of("unavailableAction", "degradePath")) {
            Object action = configuration.get(key);
            if (action != null && !action.toString().isBlank()
                && !LIST_UNAVAILABLE_ACTIONS.contains(action.toString().trim().toUpperCase(java.util.Locale.ROOT))) {
                throw new StrategyValidationException("策略名单节点降级动作非法: " + node.nodeId()
                    + "/" + key + "=" + action);
            }
        }
    }

    private void validateVariableSet(CompiledStrategy strategy, Long variableSetId, String variableSetVersion,
                                     Map<String, ValueType> dependencies) {
        RiskVariableSet variableSet = variableSetMapper.selectById(variableSetId);
        if (variableSet == null || !"PUBLISHED".equals(variableSet.getVersionStatus())
            || !Objects.equals(variableSet.getVersionNo(), variableSetVersion)) {
            throw new StrategyValidationException("策略 " + strategy.strategyId() + " 引用的变量集不存在、未发布或版本不一致");
        }
        List<RiskVariableSetItem> items = variableSetItemMapper.selectBySetId(variableSetId);
        Map<String, RiskVariableSetItem> itemsByCode = new LinkedHashMap<>();
        for (RiskVariableSetItem item : items) {
            RiskVariableVersion variableVersion = variableVersionMapper.selectById(item.getVariableVersionId());
            if (variableVersion == null || !"PUBLISHED".equals(variableVersion.getVersionStatus())
                || !Objects.equals(variableVersion.getVersionNo(), item.getVariableVersion())) {
                throw new StrategyValidationException("变量集包含未发布或版本不一致的变量: " + item.getVariableCode());
            }
            itemsByCode.put(item.getVariableCode(), item);
            assertType(item.getVariableCode(), variableVersion.getDataType(), dependencies.get(item.getVariableCode()));
        }
        dependencies.keySet().forEach(variableCode -> {
            if (!itemsByCode.containsKey(variableCode)) {
                throw new StrategyValidationException("策略引用了固定变量集之外的变量: " + variableCode);
            }
        });
    }

    private void validateCurrentVariable(String variableCode, ValueType expectedType) {
        RiskVariable variable = variableMapper.selectByCode(variableCode);
        if (variable == null || !"ENABLED".equals(variable.getVariableStatus())
            || StringUtils.isBlank(variable.getCurrentVersion())) {
            throw new StrategyValidationException("策略引用了不存在或未启用的变量: " + variableCode);
        }
        RiskVariableVersion version = variableVersionMapper.selectByVersion(variable.getVariableId(),
            variable.getCurrentVersion());
        if (version == null || !"PUBLISHED".equals(version.getVersionStatus())) {
            throw new StrategyValidationException("策略引用的变量当前版本未发布: " + variableCode);
        }
        assertType(variableCode, version.getDataType(), expectedType);
    }

    private void assertType(String variableCode, String actualType, ValueType expectedType) {
        if (expectedType == null) {
            return;
        }
        String expectedDataType = switch (expectedType) {
            case DECIMAL, INTEGER -> "NUMBER";
            case DATETIME -> "DATETIME";
            case BOOLEAN -> "BOOLEAN";
            case STRING -> "STRING";
        };
        if (!expectedDataType.equals(actualType)) {
            throw new StrategyValidationException("变量类型不兼容: " + variableCode + "，条件要求 "
                + expectedType + "，实际为 " + actualType);
        }
    }

    private void collect(Object condition, Map<String, ValueType> dependencies) {
        if (condition == null) {
            return;
        }
        if (condition instanceof com.folypay.risk.core.rule.ComparisonCondition comparison) {
            ValueType previous = dependencies.putIfAbsent(comparison.variableCode(), comparison.valueType());
            if (previous != null && previous != comparison.valueType()) {
                throw new StrategyValidationException("同一变量在策略中使用了不兼容类型: " + comparison.variableCode());
            }
            return;
        }
        if (condition instanceof com.folypay.risk.core.rule.LogicalCondition logical) {
            logical.children().forEach(child -> collect(child, dependencies));
        }
    }

    private void collectConfiguration(Object value, Map<String, ValueType> dependencies) {
        if (value instanceof Map<?, ?> map) {
            Object variableCode = map.get("variableCode");
            Object valueType = map.get("valueType");
            if (variableCode != null && valueType != null) {
                ValueType type = ValueType.from(valueType.toString());
                ValueType previous = dependencies.putIfAbsent(variableCode.toString(), type);
                if (previous != null && previous != type) {
                    throw new StrategyValidationException("同一变量在策略中使用了不兼容类型: " + variableCode);
                }
            }
            map.values().forEach(nested -> collectConfiguration(nested, dependencies));
        } else if (value instanceof List<?> list) {
            list.forEach(nested -> collectConfiguration(nested, dependencies));
        }
    }
}
