package com.folypay.mall.store.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 不可变交付证据版本；交付后仅允许追加补正版本。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("store_evidence")
public class StoreEvidence extends BaseEntity {
    @TableId(value = "evidence_id")
    private Long evidenceId;
    private Long orderId;
    private Integer version;
    private Integer previousVersion;
    private String status;
    private String vin;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private String emergencyContactRelationship;
    private Boolean authorizationConfirmed;
    private String imagesJson;
    private String confirmationTokenHash;
    private String correctionReason;
}
