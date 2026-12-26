package com.folypay.credit.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 申请级身份验证请求及当前投影；历史观察保存在credit_identity_verification_result。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_identity_verification")
public class CreditIdentityVerification extends BaseEntity {

    @TableId(value = "verification_id")
    private Long verificationId;
    /** 全局稳定请求号，重试、查单和补偿保持不变。 */
    private String verificationRequestId;
    private Long applyId;
    private String creditApplyNo;
    private String mallOrderNo;
    private Long customerId;
    /** 触发本次加验的风险决策ID。 */
    private Long decisionId;
    /** 关联风险加验指令ID。 */
    private Long stepUpId;
    private Integer attemptLimit;
    private Integer attemptNo;
    /** OCR/LIVENESS/FACE_MATCH。 */
    private String verificationType;
    /** 幂等请求要素SHA-256，不含影像或原始报文。 */
    private String requestHash;
    private String provider;
    private String providerRequestId;
    /** PROCESSING/PENDING_REVIEW/PASS/REJECT/TECHNICAL_FAILURE/EXPIRED。 */
    private String status;
    private Boolean requiredFlag;
    private String validFlag;
    /** 当前有效键applyId:verificationType，作废后置空以保留历史。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String activeKey;
    private String invalidatedBy;
    private LocalDateTime invalidatedTime;
    private String documentHash;
    /** common-oss受控对象引用，禁止保存临时URL或影像正文。 */
    private String evidenceResourceRef;
    private String evidenceSha256;
    /** 完整供应商响应的加密对象引用及哈希，不保存响应正文。 */
    private String rawResponseRef;
    private String rawResponseSha256;
    /** 供应商活体最佳帧的加密受控引用和哈希，只用于相同证件版本的人脸比对。 */
    private String captureResourceRef;
    private String captureSha256;
    private BigDecimal score;
    private BigDecimal threshold;
    private String thresholdVersion;
    private String providerVersion;
    /** OCR字段及逐字段置信度JSON，由MyBatis加密处理器保护。 */
    @EncryptField
    private String ocrFieldsJson;
    /** PASS/FAIL/NOT_REQUIRED。 */
    private String manualReviewStatus;
    private String manualReviewer;
    private LocalDateTime manualReviewTime;
    private String manualReviewReason;
    private LocalDateTime evidenceRetainUntil;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String failureCode;
    private LocalDateTime expireTime;
    private LocalDateTime completedTime;
    @Version
    private Integer version;
}
