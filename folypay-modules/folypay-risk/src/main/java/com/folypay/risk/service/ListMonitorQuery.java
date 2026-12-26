package com.folypay.risk.service;

import java.time.LocalDateTime;

/**
 * 名单监控查询样本：一次查询是否查阅名单、是否命中，以及渠道/机构/产品分布维度。
 */
public record ListMonitorQuery(
    String subjectKey,
    LocalDateTime queryTime,
    boolean listConsulted,
    boolean hit,
    String channel,
    String institutionCode,
    String productCode,
    String hitType,
    Boolean hitOverdue
) {
}
