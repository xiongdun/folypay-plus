package com.folypay.risk.core.datasource;

import java.time.Instant;

/**
 * 外部数据适配异常告警，不包含供应商原始响应和明文主体信息。
 */
public record ExternalDataAlert(
    String dataSourceCode,
    String providerCode,
    String variableCode,
    String anomalyCode,
    String message,
    Long decisionId,
    Instant occurredAt
) {
}
