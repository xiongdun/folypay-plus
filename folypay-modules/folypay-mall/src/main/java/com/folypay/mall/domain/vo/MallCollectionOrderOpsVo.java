package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 后台商城全款收款列表项。 */
@Data
public class MallCollectionOrderOpsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long collectionId;
    private String collectionNo;
    private Long orderId;
    private String orderNo;
    private String orderStatus;
    private String payType;
    private String sourceType;
    private String channel;
    private String provider;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String channelTradeNo;
    private LocalDateTime registeredAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime paidAt;
    private String failureCode;
    private String failureMessage;
    private LocalDateTime createTime;
}
