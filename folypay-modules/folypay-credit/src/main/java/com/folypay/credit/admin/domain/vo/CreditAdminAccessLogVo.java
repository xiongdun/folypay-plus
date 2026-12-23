package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 敏感访问审计视图。
 */
@Data
public class CreditAdminAccessLogVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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
