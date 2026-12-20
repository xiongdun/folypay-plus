package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 审计时间线中的单条真实记录，保留来源、原始业务时间、记录时间、操作者及关联号。
 */
@Data
public class CreditAuditEventVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String eventId;

    private String source;

    private String eventType;

    private String title;

    private LocalDateTime occurredTime;

    private LocalDateTime recordedTime;

    private String actor;

    private String requestNo;

    private String referenceNo;

    private String fromStatus;

    private String toStatus;

    private String fromProcessStatus;

    private String toProcessStatus;

    private BigDecimal amount;

    private String currency;

    private Long riskDecisionId;

    private String detail;

    private Map<String, Object> attributes = new LinkedHashMap<>();
}
