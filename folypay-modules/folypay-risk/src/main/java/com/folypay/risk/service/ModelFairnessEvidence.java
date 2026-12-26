package com.folypay.risk.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模型群体公平性证据：受保护属性、群体指标、差异门禁结论与报告绑定。
 */
public record ModelFairnessEvidence(
    Long validationId,
    String validationNo,
    Long modelVersionId,
    String artifactHash,
    Long validatorId,
    String protectedAttribute,
    String groupsJson,
    BigDecimal fairnessGap,
    BigDecimal maxFairnessGap,
    String fairnessStatus,
    boolean passed,
    String conclusion,
    String reportUri,
    String reportHash,
    LocalDateTime validatedTime
) {
}
