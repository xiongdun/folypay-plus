package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 门店与员工经手指标统计对象。
 */
@Data
public class RiskInsiderMetricVo implements Serializable {

    private String subjectType;
    private String subjectKey;
    private String subjectRefHash;
    private Integer handledCount;
    private Integer passCount;
    private Integer badDebtCount;
    private BigDecimal passRate;
    private BigDecimal badDebtRate;
    private BigDecimal peerPassRate;
    private BigDecimal peerBadDebtRate;
    private BigDecimal passRateDeviation;
    private BigDecimal badDebtRateDeviation;
    private Integer offHoursCount7d;
    private BigDecimal customerConcentrationRatio;
    private Integer keyFieldEditCount;
    private Integer sampleCount;
}
