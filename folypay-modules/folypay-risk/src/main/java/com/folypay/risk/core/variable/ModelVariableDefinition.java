package com.folypay.risk.core.variable;

import com.folypay.risk.core.model.ModelMetadata;

/**
 * 模型变量的固定制品与输出配置。
 *
 * @param metadata 模型及变量集版本
 * @param artifactContent 已加载制品内容
 * @param output 输出字段，仅支持 SCORE 或 GRADE
 */
public record ModelVariableDefinition(
    ModelMetadata metadata,
    String artifactContent,
    String output
) {
    public ModelVariableDefinition {
        if (metadata == null || artifactContent == null || artifactContent.isBlank()
            || output == null || !(output.equalsIgnoreCase("SCORE") || output.equalsIgnoreCase("GRADE"))) {
            throw new IllegalArgumentException("模型变量必须固定制品并选择 SCORE 或 GRADE 输出");
        }
        output = output.toUpperCase();
    }
}
