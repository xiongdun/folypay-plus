package com.folypay.mall.purchase.domain.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/** 通用交付登记和确认事实。 */
@Data
public class DeliveryVo implements Serializable {

    private Long deliveryId;
    private String deliveryNo;
    private Long orderId;
    private String orderNo;
    private Long purchaseProcessId;
    private Long storeId;
    private Long employeeId;
    private String requestId;
    private String profileCode;
    private String profileType;
    private Integer profileVersion;
    private String recipientName;
    private List<String> itemIdentifiers;
    private List<String> evidenceRefs;
    private String status;
    private LocalDateTime registeredAt;
    private Long customerConfirmedBy;
    private LocalDateTime confirmedAt;
    private LocalDateTime rejectedAt;
    private String rejectReason;
}
