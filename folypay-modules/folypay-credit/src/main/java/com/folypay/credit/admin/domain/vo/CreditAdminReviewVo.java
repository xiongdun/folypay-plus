package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 双人复核申请/结果视图。payload 仅含待复核命令参数，不携带任何客户敏感资料。
 */
@Data
public class CreditAdminReviewVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long reviewId;

    private String requestId;

    private String commandType;

    private Long businessId;

    private Map<String, Object> payload = new LinkedHashMap<>();

    private String expectedVersion;

    private String reason;

    private String requestedBy;

    private LocalDateTime requestedTime;

    private String status;

    private String reviewedBy;

    private LocalDateTime reviewedTime;

    private String reviewNote;

    private String resultMessage;

    private Map<String, Object> result = new LinkedHashMap<>();
}
