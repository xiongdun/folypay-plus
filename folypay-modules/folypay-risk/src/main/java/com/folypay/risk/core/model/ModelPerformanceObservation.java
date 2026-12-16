package com.folypay.risk.core.model;

import java.math.BigDecimal;

/**
 * 单次模型调用的监控观察值。
 *
 * @param score 模型评分，失败调用允许为空
 * @param predictedBadProbability 校准使用的预测违约概率
 * @param labelStatus 标签状态
 * @param labelType GOOD/BAD/其他标签类型
 * @param missingInput 本次调用是否存在输入质量问题
 * @param rejectInference 是否为独立拒绝推断标签
 */
public record ModelPerformanceObservation(
    BigDecimal score,
    BigDecimal predictedBadProbability,
    String labelStatus,
    String labelType,
    boolean missingInput,
    boolean rejectInference
) {
}
