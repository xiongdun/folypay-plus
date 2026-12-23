package com.folypay.mall.integration.foal.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.integration.foal.client.FoalClient;
import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.client.FoalPayloadSanitizer;
import com.folypay.mall.integration.foal.client.FoalSignatures;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.domain.FoalChannelRequest;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.domain.FoalReconcileDifference;
import com.folypay.mall.integration.foal.mapper.FoalChannelRequestMapper;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import com.folypay.mall.integration.foal.mapper.FoalReconcileDifferenceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 按 FOAL 业务日/时区对账；统计差异永不驱动交易状态。 */
@Service
@RequiredArgsConstructor
public class FoalReconcileService {

    private final FoalClient client;
    private final FoalExternalMappingMapper mappingMapper;
    private final FoalChannelRequestMapper requestMapper;
    private final FoalChannelRequestStore requestStore;
    private final FoalReconcileDifferenceMapper differenceMapper;
    private final FoalDeliveryFactHandler deliveryFactHandler;
    private final FoalIntegrationProperties properties;
    private final JsonMapper jsonMapper;

    public int reconcile(LocalDate businessDate) {
        ZoneId zone = ZoneId.of(properties.getReconcile().getZoneId());
        ZonedDateTime start = businessDate.atStartOfDay(zone);
        ZonedDateTime end = start.plusDays(1);
        List<FoalModels.Order> externalOrders = new java.util.ArrayList<>();
        int page = 1;
        for (int budget = 0; budget < properties.getSync().getMaxPages(); budget++, page++) {
            FoalModels.Page<FoalModels.Order> result = client.orders(page, properties.getReconcile().getBatchSize(),
                start.toInstant(), end.toInstant());
            externalOrders.addAll(result.items());
            if (result.items().isEmpty() || page >= result.totalPages()) {
                break;
            }
            if (budget + 1 == properties.getSync().getMaxPages()) {
                throw new ServiceException("FOAL 订单对账超过分页预算");
            }
        }
        for (FoalModels.Order external : externalOrders) {
            reconcileOrder(businessDate, zone, external);
        }
        reconcileProductsAndStatistics(businessDate, zone, start, end, externalOrders.size());
        return Math.toIntExact(differenceMapper.selectCount(Wrappers.<FoalReconcileDifference>lambdaQuery()
            .eq(FoalReconcileDifference::getBusinessDate, businessDate)));
    }

    /** 人工处理只记录证据和结论，不调用交付、用信或放款。 */
    public void resolveManually(Long differenceId, String operator, String resolution) {
        if (!StringUtils.hasText(operator) || !StringUtils.hasText(resolution)) {
            throw new ServiceException("人工处理人和结论不能为空");
        }
        FoalReconcileDifference difference = differenceMapper.selectById(differenceId);
        if (difference == null) {
            throw new ServiceException("FOAL 对账差异不存在");
        }
        if (!"AUTO_RECOVERED".equals(difference.getStatus())) {
            difference.setStatus("MANUAL_RESOLVED");
            difference.setOperatorName(operator);
            difference.setResolution(resolution);
            differenceMapper.updateById(difference);
        }
    }

    private void reconcileOrder(LocalDate businessDate, ZoneId zone, FoalModels.Order external) {
        FoalExternalMapping mapping = mappingMapper.selectOne(Wrappers.<FoalExternalMapping>lambdaQuery()
            .eq(FoalExternalMapping::getMappingType, "ORDER")
            .eq(FoalExternalMapping::getExternalId, external.orderNo()).last("limit 1"));
        if (mapping == null || !"NEW".equals(mapping.getOwnerSystem()) || !StringUtils.hasText(mapping.getInternalId())) {
            evidence(businessDate, zone, "ORDER_OWNERSHIP", external.orderNo(), external, null, "MANUAL_REQUIRED",
                "外部订单归属无法验证");
            return;
        }
        FoalChannelRequest delivery = requestMapper.selectOne(Wrappers.<FoalChannelRequest>lambdaQuery()
            .eq(FoalChannelRequest::getOperation, "DELIVERY")
            .eq(FoalChannelRequest::getInternalOrderNo, mapping.getInternalId())
            .eq(FoalChannelRequest::getExternalOrderNo, external.orderNo())
            .orderByDesc(FoalChannelRequest::getRequestPk).last("limit 1"));
        if (!external.delivered()) {
            return;
        }
        if (delivery != null && "SUCCESS".equals(delivery.getStatus())) {
            return;
        }
        if (delivery == null || !StringUtils.hasText(delivery.getRequestId())
            || !delivery.getRequestId().equals(external.requestId())
            || !List.of("PENDING", "RETRY").contains(delivery.getStatus())) {
            evidence(businessDate, zone, "DELIVERY_MISSING", external.orderNo(), external, null, "MANUAL_REQUIRED",
                "交付事实、请求号或状态迁移不能完整验证");
            return;
        }
        FoalReconcileDifference difference = evidence(businessDate, zone, "DELIVERY_RECOVERY", external.orderNo(),
            external, delivery.getRequestId(), "OPEN", "已验证交付，等待幂等恢复");
        if ("AUTO_RECOVERED".equals(difference.getStatus()) || "MANUAL_RESOLVED".equals(difference.getStatus())) {
            return;
        }
        try {
            deliveryFactHandler.confirmExternalDelivery(mapping.getInternalId(), delivery.getRequestId(),
                "RECONCILE:" + difference.getDifferenceId(), external.vin());
            requestStore.complete(delivery.getRequestPk(), external.orderNo(), external.customerNo(),
                external.channelStatus(), 0, true);
            difference.setStatus("AUTO_RECOVERED");
            difference.setResolution("同一 deliveryRequestId 的既有交付主链已确认");
        } catch (RuntimeException exception) {
            difference.setStatus("MANUAL_REQUIRED");
            difference.setResolution("自动恢复门禁或本地写入失败，禁止重复用信");
        }
        differenceMapper.updateById(difference);
    }

    private void reconcileProductsAndStatistics(LocalDate businessDate, ZoneId zone, ZonedDateTime start,
                                                ZonedDateTime end, int externalOrders) {
        FoalModels.Statistics statistics = client.dailyStatistics(businessDate, zone);
        long products = mappingMapper.selectCount(Wrappers.<FoalExternalMapping>lambdaQuery()
            .eq(FoalExternalMapping::getMappingType, "PRODUCT"));
        long internalOrders = mappingMapper.selectCount(Wrappers.<FoalExternalMapping>lambdaQuery()
            .eq(FoalExternalMapping::getMappingType, "ORDER")
            .eq(FoalExternalMapping::getOwnerSystem, "NEW")
            .ge(FoalExternalMapping::getCreateTime, LocalDateTime.ofInstant(start.toInstant(), zone))
            .lt(FoalExternalMapping::getCreateTime, LocalDateTime.ofInstant(end.toInstant(), zone)));
        long internalDeliveries = requestMapper.selectCount(Wrappers.<FoalChannelRequest>lambdaQuery()
            .eq(FoalChannelRequest::getOperation, "DELIVERY")
            .eq(FoalChannelRequest::getStatus, "SUCCESS")
            .ge(FoalChannelRequest::getEventTime, LocalDateTime.ofInstant(start.toInstant(), zone))
            .lt(FoalChannelRequest::getEventTime, LocalDateTime.ofInstant(end.toInstant(), zone)));
        compareStatistic(businessDate, zone, "PRODUCT_COUNT", "PRODUCTS", statistics.productCount(), products);
        compareStatistic(businessDate, zone, "STATISTICS_ORDERS", "ORDERS", statistics.orderCount(), internalOrders);
        compareStatistic(businessDate, zone, "STATISTICS_PULL", "ORDERS", statistics.orderCount(), externalOrders);
        compareStatistic(businessDate, zone, "STATISTICS_DELIVERIES", "DELIVERIES",
            statistics.deliveryCount(), internalDeliveries);
    }

    private void compareStatistic(LocalDate date, ZoneId zone, String type, String orderNo,
                                  long external, long internal) {
        if (external == internal) {
            return;
        }
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("externalCount", external);
        evidence.put("internalCount", internal);
        evidence.put("businessDate", date.toString());
        evidence.put("zoneId", zone.getId());
        evidence.put("definition", "统计差异仅供核对，不修改交易");
        evidence(date, zone, type, orderNo, evidence, null, "MANUAL_REQUIRED", "统计口径差异");
    }

    private FoalReconcileDifference evidence(LocalDate date, ZoneId zone, String type, String orderNo,
                                             Object evidence, String recoveryRequestId, String status, String resolution) {
        String raw = jsonMapper.writeValueAsString(evidence);
        String sanitized = jsonMapper.writeValueAsString(FoalPayloadSanitizer.sanitize(jsonMapper.readTree(raw)));
        String hash = FoalSignatures.sha256(sanitized);
        FoalReconcileDifference existing = differenceMapper.selectOne(Wrappers.<FoalReconcileDifference>lambdaQuery()
            .eq(FoalReconcileDifference::getBusinessDate, date)
            .eq(FoalReconcileDifference::getDifferenceType, type)
            .eq(FoalReconcileDifference::getOrderNo, orderNo)
            .eq(FoalReconcileDifference::getSnapshotHash, hash).last("limit 1"));
        if (existing != null) {
            return existing;
        }
        FoalReconcileDifference difference = new FoalReconcileDifference();
        difference.setBusinessDate(date);
        difference.setZoneId(zone.getId());
        difference.setDifferenceType(type);
        difference.setOrderNo(orderNo);
        difference.setExternalEvidence(sanitized);
        difference.setSnapshotHash(hash);
        difference.setStatus(status);
        difference.setResolution(resolution);
        difference.setRecoveryRequestId(recoveryRequestId);
        differenceMapper.insert(difference);
        return difference;
    }
}
