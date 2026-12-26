package com.folypay.risk.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/** 变量在模型中的加权贡献与缺失情况。 */
@Data
public class VariableContributionVo implements Serializable {
    private String variableCode;
    private long sampleCount;
    private BigDecimal totalContribution = BigDecimal.ZERO;
    private BigDecimal avgContribution = BigDecimal.ZERO;
    private BigDecimal avgAbsContribution = BigDecimal.ZERO;
    private BigDecimal missingRate = BigDecimal.ZERO;
}
