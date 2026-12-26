package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 催收触达授权与退订记录 credit_collection_contact_consent。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_collection_contact_consent")
public class CreditCollectionContactConsent extends BaseEntity {
    @TableId("consent_id")
    private Long consentId;
    private Long customerId;
    private String channel;
    private String recipientHash;
    private String consentStatus;
    private String source;
    private LocalDateTime effectiveTime;
    private LocalDateTime expireTime;
    private String remark;
    @TableLogic
    private String delFlag;
}
