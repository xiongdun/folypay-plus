package com.folypay.risk.core.model;

/**
 * 已通过在线加载门禁的不可变模型制品。
 *
 * @param modelId 模型主档ID
 * @param modelVersionId 模型版本ID
 * @param artifactUri 制品URI
 * @param engineVersion 引擎版本
 * @param artifactContent 已核验哈希的制品内容
 * @param metadata 固定执行元数据
 */
public record OnlineModelArtifact(
    Long modelId,
    Long modelVersionId,
    String artifactUri,
    String engineVersion,
    String artifactContent,
    ModelMetadata metadata
) {
}
