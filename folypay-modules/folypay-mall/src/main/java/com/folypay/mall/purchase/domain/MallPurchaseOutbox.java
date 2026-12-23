package com.folypay.mall.purchase.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 流程可靠命令 Outbox，不是资金或业务的第二真相。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_purchase_outbox")
public class MallPurchaseOutbox extends BaseEntity {

    @TableId(value = "outbox_id")
    private Long outboxId;
    private String eventId;
    private String eventType;
    private String aggregateType;
    private Long aggregateId;
    private String requestId;
    @EncryptField
    private String payloadJson;
    private String status;
    private Integer attemptCount;
    private LocalDateTime nextRetryTime;
    private String lastError;
    @Version
    private Integer version;
    @TableLogic
    private String delFlag;
}
