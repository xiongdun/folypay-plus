package com.folypay.mall.integration.foal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** FOAL 签约/交付出站通知 Outbox。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_foal_outbox_event")
public class FoalOutboxEvent extends BaseEntity {
    @TableId(value = "outbox_id", type = IdType.ASSIGN_ID)
    private Long outboxId;
    private String eventId;
    private String eventType;
    private String orderNo;
    private String requestId;
    @EncryptField
    private String payloadData;
    private String payloadHash;
    private String status;
    private Integer retryCount;
    private Integer maxRetryCount;
    private LocalDateTime nextRetryTime;
    private LocalDateTime lastAttemptTime;
    private LocalDateTime publishedTime;
    private Long costMs;
    private String lastError;
    @Version
    private Integer version;
}
