package com.folypay.mall.store.service;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 门店 BFF 与公开上传 REST 模型。 */
public final class StoreWorkbenchModels {
    private StoreWorkbenchModels() {
    }

    @Data
    public static class OrderCreateRequest {
        private String requestId;
        private Long goodsId;
        private Integer quantity;
        private String customerName;
        private String customerPhone;
        private String documentType;
        private String documentNumber;
        private BigDecimal downPayment;
        private Integer installmentTerm;
        private String vin;
    }

    @Data
    public static class OrderSummary {
        private Long orderId;
        private String orderNo;
        private String status;
        private String customerName;
        private String customerPhone;
        private Long storeId;
        private Long employeeId;
        private String source;
        private String vin;
        private Long purchaseProcessId;
        private String processNo;
        private String payType;
        private String goodsNameZh;
        private String goodsNameEs;
        private String goodsNameEn;
        private Integer goodsQuantity;
        private String loanRequestId;
        private String billNo;
        private LocalDateTime createTime;
    }

    @Data
    public static class Overview {
        private long totalOrders;
        private long pendingCredit;
        private long readyToDeliver;
        private long disbursing;
        private long repaying;
    }

    @Data
    public static class TimelineEntry {
        private String code;
        private String label;
        private int rank;
        private boolean reached;
        private LocalDateTime occurredAt;
    }

    @Data
    public static class TimelineResponse {
        private String orderNo;
        private String currentStatus;
        private String currentStep;
        private int currentRank;
        private List<TimelineEntry> entries;
    }

    @Data
    public static class TicketResponse {
        private String ticket;
        private LocalDateTime expiresAt;
        private Integer generation;
    }

    @Data
    public static class TicketStatusResponse {
        private String status;
        private LocalDateTime expiresAt;
        private Integer generation;
    }

    @Data
    public static class EvidenceRequest {
        private String orderNo;
        private Integer expectedVersion;
        private String vin;
        private String emergencyContactName;
        private String emergencyContactPhone;
        private Boolean authorizationConfirmed;
        private Map<String, String> images;
        private String correctionReason;
    }

    @Data
    public static class EvidenceResponse {
        private String orderNo;
        private Integer version;
        private Integer previousVersion;
        private String status;
        private String vin;
        private String emergencyContactName;
        private String emergencyContactPhone;
        private Boolean authorizationConfirmed;
        private Map<String, String> images;
        private String correctionReason;
    }

    @Data
    public static class ExchangeRequest {
        private String ticket;
    }

    @Data
    public static class ExchangeResponse {
        private String uploadSession;
        private LocalDateTime expiresAt;
        private String orderNo;
        private EvidenceResponse evidence;
    }

    @Data
    public static class PrecheckResponse {
        private boolean canDeliver;
        private List<String> missingItems;
        private List<String> blockers;
        private Integer evidenceVersion;
        private String confirmationToken;
    }

    @Data
    public static class DeliveryCommand {
        private String deliveryRequestId;
        private Integer evidenceVersion;
        private String confirmationToken;
    }

    @Data
    public static class DeliveryResponse {
        private String orderNo;
        private String deliveryRequestId;
        private String status;
        private String loanRequestId;
        private String billNo;
        private Integer evidenceVersion;
        private String recoveryReason;
    }

    @Data
    public static class AuditEntry {
        private Long auditId;
        private Long employeeId;
        private Long storeId;
        private String requestId;
        private String action;
        private Integer evidenceVersion;
        private String beforeStatus;
        private String afterStatus;
        private String recoveryReason;
        private String detail;
        private LocalDateTime createTime;
    }
}
