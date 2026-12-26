package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** 模型评分分布、PSI、KS、AUC、校准及成熟表现。 */
@Data
public class ModelContributionVo implements Serializable {
    private String modelCode;
    private String modelVersion;
    private long callCount;
    private BigDecimal avgScore = BigDecimal.ZERO;
    private BigDecimal minScore = BigDecimal.ZERO;
    private BigDecimal maxScore = BigDecimal.ZERO;
    private Map<String, Long> scoreDistribution = new LinkedHashMap<>();
    private BigDecimal scorePsi;
    private BigDecimal ks;
    private BigDecimal auc;
    private BigDecimal calibrationError;
    private BigDecimal missingRate = BigDecimal.ZERO;
    private long matureSampleCount;
    private BigDecimal badRate = BigDecimal.ZERO;
}
