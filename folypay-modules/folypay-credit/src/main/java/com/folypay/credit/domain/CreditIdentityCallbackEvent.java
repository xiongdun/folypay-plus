package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 身份供应商回跳/通知去重事件；一次性code不保存原值，原始报文只保存密文。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_identity_callback_event")
public class CreditIdentityCallbackEvent extends BaseEntity {

    @TableId("event_pk")
    private Long eventPk;
    private String provider;
    private String eventKind;
    private String eventKeyHash;
    private String eventType;
    private String verificationRequestId;
    private String providerRequestId;
    private Long applyId;
    private String mallOrderNo;
    private Long customerId;
    /** RECEIVED/PROCESSING/PROCESSED/EXCEPTION。 */
    private String status;
    @EncryptField
    private String payloadData;
    private String payloadHash;
    private LocalDateTime receivedTime;
    private LocalDateTime processedTime;
    private String errorCode;
    @Version
    private Integer version;
}
