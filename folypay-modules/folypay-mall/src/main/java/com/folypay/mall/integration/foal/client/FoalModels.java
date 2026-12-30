package com.folypay.mall.integration.foal.client;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** FOAL 协议与渠道服务使用的不可变契约对象。 */
public final class FoalModels {

    private FoalModels() {
    }

    public record Page<T>(List<T> items, int page, int totalPages, long total) {
    }

    public record MasterData(String externalId, String payload, String externalUpdatedAt) {
    }

    public record Store(String storeNo, String storeName, boolean enabled, String address) {
    }

    public record Employee(String employeeNo, String employeeName, List<Store> stores,
                           String accessToken, Instant tokenExpiresAt) {
    }

    public record OAuthAuthorization(String requestId, String redirectUri) {
    }

    public record OAuthUser(String userNo, String nickname, String phone, String email) {
    }

    public record Vehicle(String vin, String model, String orderNo) {
    }

    public record CreateOrderCommand(String requestId, String internalOrderNo, String skuNo,
                                     String storeNo, String staffNo, String customerName,
                                     String contactPhone, String contactEmail,
                                     Integer financialType, Integer carUsageType) {
    }

    public record DeliveryItem(String vin, List<Map<String, Object>> images) {
    }

    public record DeliveryCommand(String deliveryRequestId, String internalOrderNo,
                                  String externalOrderNo, String staffNo, String customerName,
                                  String contactAddress, String contactEmail,
                                  List<DeliveryItem> items) {
    }

    public record Order(String orderNo, String requestId, String customerNo,
                        Integer channelStatus, String vin, Instant updatedAt) {
        public boolean delivered() {
            return channelStatus != null && (channelStatus == 30 || channelStatus == 40);
        }
    }

    public record Statistics(long productCount, long orderCount, long deliveryCount) {
    }

    public record SyncSnapshot(String syncType, String consistentVersion,
                               LocalDateTime lastSuccessTime, boolean realtime, long itemCount) {
    }

    public record ChannelResult(String requestId, String internalOrderNo, String externalOrderNo,
                                String status, Integer channelStatus, boolean recovered) {
    }

    public record InboundEvent(String eventId, String eventType, long timestamp,
                               String orderNo, String vin, String ownerSystem, String status) {
    }
}
