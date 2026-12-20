package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 客户身份验证状态视图,不包含供应商原始报文或影像正文。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
public class AppIdentityVerificationVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String verificationRequestId;
    private String mallOrderNo;
    private String creditApplyNo;
    private String verificationType;
    /** PROCESSING/PENDING_REVIEW/PASS/REJECT/TECHNICAL_FAILURE/EXPIRED */
    private String status;
    private String provider;
    private BigDecimal score;
    private BigDecimal threshold;
    private String thresholdVersion;
    private String providerVersion;
    private String manualReviewStatus;
    private String validFlag;
    private Boolean duplicated;
    private String kycStatus;
    private String failureCode;
    /** 仅首次发起托管活体时返回的一次性跳转地址，禁止缓存。 */
    private String actionUrl;
    private String captureResourceRef;
    private String captureSha256;
    private List<AppIdentityOcrFieldVo> ocrFields = new ArrayList<>();
    private LocalDateTime expireTime;
    private LocalDateTime completedTime;
    private Integer version;
}
