package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 跨服务授权摘要统一信封。UNAVAILABLE 表示当前资料缺失，不可伪造完整状态。
 */
@Data
public class CreditRemoteSummaryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String source;

    private String status;

    private String message;

    private LocalDateTime queryTime;

    private Object data;
}
