package com.folypay.mall.store.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 交付联动 Outbox，HTTP 发出不等于业务完成。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("store_outbox")
public class StoreOutbox extends BaseEntity {
    @TableId(value = "outbox_id")
    private Long outboxId;
    private String eventId;
    private Long orderId;
    private String eventType;
    private String payload;
    private String status;
    private Integer attempts;
    private LocalDateTime nextRetryAt;
}
