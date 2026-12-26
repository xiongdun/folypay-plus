package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 单项资产质量指标及成熟度。 */
@Data
public class AssetQualityMetricVo implements Serializable {
    private String metricCode;
    private Integer horizonDays;
    private long totalSamples;
    private long maturedSamples;
    private long immatureSamples;
    private long badSamples;
    private BigDecimal rate = BigDecimal.ZERO;
    private BigDecimal averageValue = BigDecimal.ZERO;
}
