package com.folypay.credit.admin.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信贷高风险管理命令双人复核申请。
 */
@Data
@TableName("credit_admin_review")
public class CreditAdminReview {

    @TableId(value = "review_id")
    private Long reviewId;

    private String requestId;

    private String commandType;

    private Long businessId;

    private String payloadJson;

    private String expectedVersion;

    private String reason;

    private String requestedBy;

    private LocalDateTime requestedTime;

    private String status;

    private String reviewedBy;

    private LocalDateTime reviewedTime;

    private String reviewNote;

    private String resultJson;

    private String resultMessage;
}
