package com.folypay.risk.core.model;

import java.math.BigDecimal;
import java.util.List;

/** 模型监控结果；存在告警时必须生成独立评估任务。 */
public record ModelMonitoringReport(
    Long modelVersionId,
    BigDecimal scorePsi,
    BigDecimal inputMissingRate,
    int matureSampleCount,
    BigDecimal matureBadRate,
    BigDecimal matureAuc,
    BigDecimal matureKs,
    BigDecimal calibrationError,
    List<String> alerts,
    boolean evaluationTaskRequired
) {
    public ModelMonitoringReport {
        alerts = alerts == null ? List.of() : List.copyOf(alerts);
    }
}
