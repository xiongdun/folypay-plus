package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** 身份验证追加式历史结果，不更新或覆盖既有尝试。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_identity_verification_result")
public class CreditIdentityVerificationResult extends BaseEntity {

    @TableId(value = "result_id")
    private Long resultId;
    private String verificationRequestId;
    private Long applyId;
    /** PROVIDER_START/PROVIDER_QUERY/MANUAL_REVIEW/INVALIDATED。 */
    private String observationType;
    private String status;
    private String provider;
    private String providerRequestId;
    private BigDecimal score;
    private BigDecimal threshold;
    private String thresholdVersion;
    private String providerVersion;
    @EncryptField
    private String ocrFieldsJson;
    private String rawResponseRef;
    private String rawResponseSha256;
    private String failureCode;
    private String operatorName;
    private String reason;
}
