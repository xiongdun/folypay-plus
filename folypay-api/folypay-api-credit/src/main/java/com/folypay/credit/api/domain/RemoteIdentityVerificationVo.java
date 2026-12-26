package com.folypay.credit.api.domain;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 身份验证当前状态及非敏感证据摘要。 */
@Data
public class RemoteIdentityVerificationVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private String verificationRequestId;
    private String mallOrderNo;
    private String creditApplyNo;
    private Long customerId;
    private String verificationType;
    /** 触发本次加验的风险决策ID。 */
    private Long decisionId;
    /** 关联风险加验指令ID。 */
    private Long stepUpId;
    private Integer attemptLimit;
    private Integer attemptNo;
    /** PROCESSING/PENDING_REVIEW/PASS/REJECT/TECHNICAL_FAILURE/EXPIRED。 */
    private String status;
    private String provider;
    private String providerRequestId;
    private BigDecimal score;
    private BigDecimal threshold;
    private String thresholdVersion;
    private String providerVersion;
    /** PENDING/PASS/FAIL/NOT_REQUIRED；OCR未经必要核对不会进入PASS。 */
    private String manualReviewStatus;
    /** Y表示当前申请该类型有效尝试，N表示已被新证件或新尝试作废。 */
    private String validFlag;
    private Boolean duplicated;
    private String kycStatus;
    /** 脱敏技术或业务失败代码，不包含供应商报文正文。 */
    private String failureCode;
    /** 仅首次发起托管活体时返回的一次性跳转地址，不写入数据库。 */
    private String actionUrl;
    /** ChromaLive最佳帧的加密受控引用，仅由服务端在FACE_MATCH中消费。 */
    private String captureResourceRef;
    private String captureSha256;
    private List<RemoteIdentityOcrFieldVo> ocrFields = new ArrayList<>();
    private LocalDateTime expireTime;
    private LocalDateTime completedTime;
    private Integer version;
}
