package com.folypay.risk.service;

import com.folypay.risk.domain.RiskSample;

import java.math.BigDecimal;

/** 抽样放行/低额挑战结果，记录放行原因、抽样概率与桶位。 */
public record RejectReleaseResult(
    boolean released,
    String reason,
    BigDecimal samplingProbability,
    int bucket,
    RiskSample sample
) {
}
