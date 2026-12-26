package com.folypay.risk.core.model;

/**
 * 单次执行固定的模型与变量集版本元数据。
 *
 * @param modelCode 模型编码
 * @param modelType 模型类型
 * @param modelVersion 模型版本
 * @param variableSetCode 变量集编码
 * @param variableSetVersion 变量集版本
 * @param artifactHash 登记的制品 SHA-256 哈希
 * @param approved 是否已完成部署审批
 * @param serviceVersion 模型服务版本，评分卡可为空
 */
public record ModelMetadata(
    String modelCode,
    String modelType,
    String modelVersion,
    String variableSetCode,
    String variableSetVersion,
    String artifactHash,
    boolean approved,
    String serviceVersion
) {

    public ModelMetadata(String modelCode, String modelType, String modelVersion, String variableSetCode,
                         String variableSetVersion, String artifactHash, boolean approved) {
        this(modelCode, modelType, modelVersion, variableSetCode, variableSetVersion, artifactHash, approved, null);
    }
}
