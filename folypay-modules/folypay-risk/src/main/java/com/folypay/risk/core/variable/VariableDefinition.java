package com.folypay.risk.core.variable;

import com.folypay.risk.enums.VariableSource;

import java.util.List;

/**
 * 单次解析使用的不可变变量版本定义。
 */
public record VariableDefinition(
    String variableCode,
    String dataType,
    VariableSource source,
    String sourceCode,
    String calculationVersion,
    List<String> dependencies,
    DerivedExpression expression,
    ModelVariableDefinition model,
    String sourceField
) {
    public VariableDefinition {
        if (variableCode == null || variableCode.isBlank() || dataType == null || dataType.isBlank()
            || source == null || sourceCode == null || sourceCode.isBlank()
            || calculationVersion == null || calculationVersion.isBlank()) {
            throw new IllegalArgumentException("变量编码、类型、来源、来源编码和计算版本不能为空");
        }
        dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
        if (source == VariableSource.DERIVED && expression == null) {
            throw new IllegalArgumentException("派生变量必须提供结构化表达式");
        }
        if (source == VariableSource.MODEL && model == null) {
            throw new IllegalArgumentException("模型变量必须提供固定模型配置");
        }
        sourceField = sourceField == null || sourceField.isBlank() ? null : sourceField.trim();
    }

    public VariableDefinition(String variableCode, String dataType, VariableSource source, String sourceCode,
                              String calculationVersion, List<String> dependencies, DerivedExpression expression,
                              ModelVariableDefinition model) {
        this(variableCode, dataType, source, sourceCode, calculationVersion, dependencies, expression, model, null);
    }

    public static VariableDefinition basic(String code, String type, VariableSource source,
                                           String sourceCode, String version) {
        return new VariableDefinition(code, type, source, sourceCode, version, List.of(), null, null);
    }

    public static VariableDefinition derived(String code, String type, String version,
                                             List<String> dependencies, DerivedExpression expression) {
        return new VariableDefinition(code, type, VariableSource.DERIVED, code, version,
            dependencies, expression, null);
    }

    public static VariableDefinition model(String code, String type, String version,
                                           List<String> dependencies, ModelVariableDefinition model) {
        return new VariableDefinition(code, type, VariableSource.MODEL, model.metadata().modelCode(), version,
            dependencies, null, model);
    }
}
