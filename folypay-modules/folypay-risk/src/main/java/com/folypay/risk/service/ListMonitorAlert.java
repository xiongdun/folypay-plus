package com.folypay.risk.service;

import java.math.BigDecimal;

/**
 * 名单监控告警：标识渠道/机构异常与稳定性漂移。
 */
public record ListMonitorAlert(
    String code,
    String dimension,
    String key,
    BigDecimal current,
    BigDecimal baseline,
    BigDecimal threshold,
    String message
) {
}
