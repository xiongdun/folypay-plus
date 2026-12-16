package com.folypay.risk.core.model;

import java.math.BigDecimal;

/**
 * 单个变量对模型得分的贡献明细。
 *
 * @param variableCode 变量编码
 * @param binCode 命中的分箱编码，缺失直接计分时为 MISSING
 * @param binScore 分箱原始得分
 * @param weight 变量权重
 * @param contribution 加权贡献，即 binScore × weight
 * @param reasonCode 命中原因码
 * @param missing 是否走了显式缺失处理路径
 */
public record ModelContribution(
    String variableCode,
    String binCode,
    BigDecimal binScore,
    BigDecimal weight,
    BigDecimal contribution,
    String reasonCode,
    boolean missing
) {
}
