package com.folypay.risk.domain.vo;

/**
 * 单次模型调用的不可变版本指针。
 */
public record ModelVersionEvidenceVo(
    String modelCode,
    String modelVersion,
    Long modelVersionId,
    String artifactUri,
    String artifactHash,
    String engineVersion,
    Integer callSeq
) {
}
