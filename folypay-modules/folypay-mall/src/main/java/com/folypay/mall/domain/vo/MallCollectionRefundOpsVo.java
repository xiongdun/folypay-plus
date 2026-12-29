package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 后台商城收款关联退款只读事实。 */
@Data
public class MallCollectionRefundOpsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long refundId;
    private String refundNo;
    private BigDecimal amount;
    private String currency;
    private String sourceType;
    private String channel;
    private String status;
    private String requestId;
    private Long registeredByEmployeeId;
    private LocalDateTime registeredAt;
    private Long confirmedByCustomerId;
    private LocalDateTime confirmedAt;
    private String channelRefundNo;
    private LocalDateTime paidAt;
    private String failureMessage;
    private LocalDateTime createTime;
}
