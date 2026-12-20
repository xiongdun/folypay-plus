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

/** FOAL 入站事件、nonce 防重和归属分流记录。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mall_foal_inbound_event")
public class FoalInboundEvent extends BaseEntity {
    @TableId(value = "event_pk", type = IdType.ASSIGN_ID)
    private Long eventPk;
    private String eventId;
    private String nonce;
    private String channelCode;
    private String eventType;
    private Long eventTimestamp;
    private LocalDateTime receivedTime;
    private String orderNo;
    private String vin;
    private String ownerSystem;
    private String status;
    @EncryptField
    private String payloadData;
    private String payloadHash;
    private String errorReason;
    @Version
    private Integer version;
}
