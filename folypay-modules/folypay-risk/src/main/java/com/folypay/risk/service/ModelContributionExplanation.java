package com.folypay.risk.service;

import java.math.BigDecimal;

/**
 * 模型特征贡献解释；敏感变量按权限脱敏，保留贡献方向与原因码。
 */
public record ModelContributionExplanation(
    String variableCode,
    String binCode,
    BigDecimal contribution,
    BigDecimal weight,
    String direction,
    String reasonCode,
    boolean missing,
    boolean sensitiveMasked
) {
}
