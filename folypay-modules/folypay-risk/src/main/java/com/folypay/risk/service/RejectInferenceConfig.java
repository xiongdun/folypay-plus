package com.folypay.risk.service;

import java.math.BigDecimal;

/** 拒绝推断冻结口径配置：方法、参数与权重版本。 */
public record RejectInferenceConfig(
    String method,
    String weightVersion,
    BigDecimal samplingRate,
    BigDecimal inferredBadRate,
    BigDecimal inverseMillsLambda
) {
}
