package com.folypay.risk.core.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * 模型纯计算结果，保留本次实际使用的完整版本信息。
 *
 * @param metadata 固定的模型版本元数据
 * @param score 按制品配置舍入后的最终分数
 * @param grade 最终分数命中的风险等级
 * @param reasonCodes 按变量执行顺序排列的去重原因码
 * @param contributions 各变量的加权贡献明细
 */
public record ModelExecutionResult(
    ModelMetadata metadata,
    BigDecimal score,
    String grade,
    List<String> reasonCodes,
    List<ModelContribution> contributions
) {
    public ModelExecutionResult {
        reasonCodes = reasonCodes == null ? List.of() : List.copyOf(reasonCodes);
        contributions = contributions == null ? List.of() : List.copyOf(contributions);
    }
}
