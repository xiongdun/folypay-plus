package com.folypay.mall.purchase.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 全款退款冲正事实。 */
@Data
public class RefundVo implements Serializable {

    private Long refundId;
    private String refundNo;
    private Long collectionId;
    private Long orderId;
    private BigDecimal amount;
    private String currency;
    private String sourceType;
    private String channel;
    private String status;
    private String requestId;
    private String evidenceRef;
    private Long registeredByEmployeeId;
    private LocalDateTime registeredAt;
    private Long confirmedByCustomerId;
    private LocalDateTime confirmedAt;
    private LocalDateTime paidAt;
    private String failureMessage;
}
