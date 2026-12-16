package com.folypay.credit.domain.vo;

import com.folypay.credit.domain.CreditOutboxEvent;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 信贷风险决策 Outbox 视图。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Data
@AutoMapper(target = CreditOutboxEvent.class)
public class CreditOutboxEventVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long outboxId;
    private String eventId;
    private String eventType;
    private String aggregateType;
    private String aggregateId;
    private String sceneCode;
    private String requestId;
    private String contextVersion;
    private Long decisionId;
    private String publishStatus;
    private Integer retryCount;
    private LocalDateTime nextRetryTime;
    private LocalDateTime publishedTime;
    private String lastError;
    private LocalDateTime createTime;
}
