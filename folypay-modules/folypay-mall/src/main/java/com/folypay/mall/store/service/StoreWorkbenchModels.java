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
        /** 轻量代客下单第二次输入手机号，必须与 customerPhone 一致。 */
        private String customerPhoneConfirm;
        /** 支付方式(INSTALLMENT/FULL)，留空默认分期。 */
        private String payType;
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
        private LocalDateTime updatedAt;
        private String claimStatus;
        private String collectionSource;
        private BigDecimal totalAmount;
        private BigDecimal downPayment;
        private BigDecimal installmentAmount;
        private Integer installmentTerm;
        private LocalDateTime deliverTime;
        private String curpLast4;
    }

    @Data
    public static class Overview {
        private long totalOrders;
        private long pendingCredit;
        private long readyToDeliver;
        private long disbursing;
        private long repaying;
        /** 今日代客下单 */
        private long todayAssistedOrders;
        /** 待客户办理 */
        private long pendingCustomerAction;
        /** 待到店提车 */
        private long readyForPickup;
        /** 本月已交付 */
        private long deliveredThisMonth;
        /** 当前门店进行中订单，按最近更新时间倒序 */
        private List<OrderSummary> inProgressOrders;
    }

    @Data
    public static class TimelineEntry {
        private String code;
        private String label;
        private int rank;
        private boolean reached;
        private LocalDateTime occurredAt;
        private Long occurredAtEpochMs;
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
        private Long expiresAtEpochMs;
        private Integer generation;
    }

    @Data
    public static class TicketStatusResponse {
        private String status;
        private LocalDateTime expiresAt;
        private Long expiresAtEpochMs;
        private Integer generation;
    }

    @Data
    public static class EvidenceRequest {
        private String orderNo;
        private Integer expectedVersion;
        private String vin;
        private String emergencyContactName;
        private String emergencyContactPhone;
        private String emergencyContactRelationship;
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
        private String emergencyContactRelationship;
        private Boolean authorizationConfirmed;
        private Map<String, String> images;
        private String correctionReason;
    }

    @Data
    public static class VehicleEvidenceRequest {
        private Integer expectedVersion;
        private Map<String, String> images;
    }

    @Data
    public static class VehicleEvidenceResponse {
        private String orderNo;
        private Integer version;
        private Map<String, String> images;
        private List<String> missingItems;
    }

    @Data
    public static class ExchangeRequest {
        private String ticket;
    }

    @Data
    public static class ExchangeResponse {
        private String uploadSession;
        private LocalDateTime expiresAt;
        private Long expiresAtEpochMs;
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
    public static class CatalogItem {
        private Long goodsId;
        private String modelNameZh;
        private String modelNameEs;
        private String modelNameEn;
        private String model;
        private String configuration;
        private List<String> colors;
        private BigDecimal price;
        private String currency;
        private BigDecimal minDownPayment;
        private String source;
        private boolean realtime;
        private LocalDateTime snapshotAt;
    }

    @Data
    public static class CatalogResponse {
        private List<CatalogItem> items;
        private String source;
        private boolean realtime;
        private LocalDateTime snapshotAt;
        private String message;
    }

    @Data
    public static class AssistedResultResponse {
        private OrderSummary order;
        private String claimUrl;
        private String appDownloadUrl;
    }

    @Data
    public static class PickupRequest {
        private String deliveryRequestId;
        private Integer expectedVersion;
        private String vin;
        private Boolean identityConfirmed;
        private Boolean downPaymentConfirmed;
        private String emergencyContactName;
        private String emergencyContactPhone;
        private String emergencyContactRelationship;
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
