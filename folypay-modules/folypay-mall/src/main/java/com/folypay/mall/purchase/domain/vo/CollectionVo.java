package com.folypay.mall.purchase.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 全款收款尝试的可见事实。 */
@Data
public class CollectionVo implements Serializable {

    private Long collectionId;
    private String collectionNo;
    private Long orderId;
    private String orderNo;
    private Long customerUserId;
    private Long storeId;
    private String sourceType;
    private String channel;
    private String provider;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String requestId;
    private String evidenceRef;
    private Long registeredByEmployeeId;
    private LocalDateTime registeredAt;
    private Long confirmedByCustomerId;
    private LocalDateTime confirmedAt;
    private LocalDateTime rejectedAt;
    private String rejectReason;
    private LocalDateTime paidAt;
    private String failureMessage;
}
