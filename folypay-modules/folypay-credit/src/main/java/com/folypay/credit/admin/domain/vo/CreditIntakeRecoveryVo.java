package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 进件恢复信息：原请求号、Outbox 投递状态、重试次数与最后错误摘要。
 */
@Data
public class CreditIntakeRecoveryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String recoveryStatus;

    private Long outboxId;

    private String requestId;

    private String publishStatus;

    private Integer retryCount;

    private Integer maxRetryCount;

    private LocalDateTime nextRetryTime;

    private LocalDateTime lastRetryTime;

    private String lastError;

    private Long decisionId;
}
