package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 按当时生效策略/规则/模型版本归因的资产质量。 */
@Data
public class AssetQualityVersionVo implements Serializable {
    private Long productId;
    private String strategyVersion;
    private String ruleArtifactHash;
    private String variableSetVersion;
    private String modelVersions;
    private long totalSamples;
    private long maturedSamples;
    private long immatureSamples;
    private BigDecimal fpd7Rate = BigDecimal.ZERO;
    private BigDecimal fpd30Rate = BigDecimal.ZERO;
    private BigDecimal fpd60Rate = BigDecimal.ZERO;
    private BigDecimal overdueRate = BigDecimal.ZERO;
    private BigDecimal everDpdRate = BigDecimal.ZERO;
    private BigDecimal collectionRecoveryRate = BigDecimal.ZERO;
}
