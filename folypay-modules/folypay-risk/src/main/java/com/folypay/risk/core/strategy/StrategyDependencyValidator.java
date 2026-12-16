package com.folypay.risk.core.strategy;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.rule.ValueType;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 核对策略条件引用的变量存在、有效、版本已发布且类型兼容。
 */
@Component
@RequiredArgsConstructor
public class StrategyDependencyValidator {

    private final RiskVariableMapper variableMapper;
    private final RiskVariableVersionMapper variableVersionMapper;
    private final RiskVariableSetMapper variableSetMapper;
    private final RiskVariableSetItemMapper variableSetItemMapper;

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
        strategy.nodes().forEach(node -> collectConfiguration(node.configuration(), dependencies));
        if (variableSetId != null) {
            validateVariableSet(strategy, variableSetId, variableSetVersion, dependencies);
            return;
        }
        dependencies.forEach(this::validateCurrentVariable);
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
