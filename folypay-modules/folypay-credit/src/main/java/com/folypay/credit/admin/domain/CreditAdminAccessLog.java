package com.folypay.credit.admin.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 敏感数据访问审计。记录敏感详情、原始报文、附件、风险证据与越权尝试。
 */
@Data
@TableName("credit_admin_access_log")
public class CreditAdminAccessLog {

    @TableId(value = "access_id")
    private Long accessId;

    private String actorId;

    private String actionType;

    private String resourceType;

    private String resourceId;

    private String allowedFlag;

    private String reason;

    private String requestId;

    private LocalDateTime createTime;
}
