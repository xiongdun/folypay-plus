package com.folypay.risk.core.model;

import java.util.Map;

/**
 * 模型执行请求；制品内容由上层制品加载器提供，本层不访问 OSS。
 *
 * @param metadata 固定的模型版本元数据
 * @param artifactContent 原始制品字符串内容
 * @param inputs 以变量编码为键的输入值，执行器不得修改
 */
public record ModelExecutionRequest(
    ModelMetadata metadata,
    String artifactContent,
    Map<String, ?> inputs
) {
}
