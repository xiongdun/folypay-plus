package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 专用管理命令的统一幂等回执。
 */
@Data
public class CreditCommandReceiptVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String requestId;

    private String commandType;

    private Long businessId;

    private String status;

    private String actorId;

    private boolean idempotentReplay;

    private String message;

    private Object result;
}
