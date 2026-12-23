package com.folypay.mall.integration.foal.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.integration.foal.client.FoalClient;
import com.folypay.mall.integration.foal.client.FoalClientException;
import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.client.FoalSignatures;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.domain.FoalChannelRequest;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/** 渠道建单、查单和交车编排；本地订单、库存与授信仍归既有领域服务。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FoalChannelService {

    private final FoalIntegrationProperties properties;
    private final FoalClient client;
    private final FoalChannelRequestStore requestStore;
    private final FoalExternalMappingMapper mappingMapper;
    private final JsonMapper jsonMapper;

    public void requireNewOrdersEnabled() {
        if (!properties.isNewOrdersEnabled()) {
            throw new ServiceException("FOAL 新渠道订单入口已关闭");
        }
    }

    /** 在本地下单事务内保存原始请求；提交前绝不调用 FOAL。 */
    public FoalModels.ChannelResult enqueueOrder(FoalModels.CreateOrderCommand command) {
        requireIdentifiers(command.requestId(), command.internalOrderNo());
        String json = jsonMapper.writeValueAsString(command);
        FoalChannelRequest request = requestStore.begin("CREATE_ORDER", command.requestId(),
            command.internalOrderNo(), null, command.storeNo(), json, FoalSignatures.sha256(json));
        if (!"SUCCESS".equals(request.getStatus()) && !properties.isNewOrdersEnabled()) {
            throw new ServiceException("FOAL 新渠道订单入口已关闭");
        }
        return result(request, false);
    }

    public FoalModels.ChannelResult createOrder(FoalModels.CreateOrderCommand command) {
        requireIdentifiers(command.requestId(), command.internalOrderNo());
        if (!properties.isNewOrdersEnabled() && requestStore.find("CREATE_ORDER", command.requestId()) == null) {
            throw new ServiceException("FOAL 新渠道订单入口已关闭");
        }
        String json = jsonMapper.writeValueAsString(command);
        FoalChannelRequest request = requestStore.begin("CREATE_ORDER", command.requestId(),
            command.internalOrderNo(), null, command.storeNo(), json, FoalSignatures.sha256(json));
        if ("SUCCESS".equals(request.getStatus())) {
            saveOrderMapping(request.getExternalOrderNo(), request.getInternalOrderNo(), request.getRequestId());
            return result(request, false);
        }
        if (request.getAttemptCount() != null && request.getAttemptCount() > 0) {
            return recover(request, false);
        }
        if (!properties.isNewOrdersEnabled()) {
            throw new ServiceException("FOAL 新渠道订单入口已关闭");
        }
        return attemptCreate(request, command);
    }

    public FoalModels.ChannelResult queryOrder(String internalOrderNo) {
        FoalChannelRequest request = requestStore.findCreateByInternalOrder(internalOrderNo);
        if (request == null) {
            throw new ServiceException("内部订单没有 FOAL 渠道请求");
        }
        if ("PENDING".equals(request.getStatus()) || "RETRY".equals(request.getStatus())) {
            return recover(request, false);
        }
        return result(request, false);
    }

    public FoalModels.ChannelResult queryDelivery(String internalOrderNo, String deliveryRequestId) {
        FoalChannelRequest request = requestStore.find("DELIVERY", deliveryRequestId);
        if (request == null || !internalOrderNo.equals(request.getInternalOrderNo())) {
            return new FoalModels.ChannelResult(deliveryRequestId, internalOrderNo, null,
                "UNKNOWN", null, false);
        }
        if ("PENDING".equals(request.getStatus()) || "RETRY".equals(request.getStatus())) {
            return recover(request, false);
        }
        return result(request, false);
    }

    /** 在本地下单事务内保存交车请求；FOAL 只在本事务提交后收到首次调用。 */
    public FoalModels.ChannelResult enqueueDelivery(FoalModels.DeliveryCommand command) {
        requireIdentifiers(command.deliveryRequestId(), command.internalOrderNo());
        FoalChannelRequest create = requireConfirmedCreate(command.internalOrderNo(), command.externalOrderNo());
        String json = jsonMapper.writeValueAsString(command);
        FoalChannelRequest request = requestStore.begin("DELIVERY", command.deliveryRequestId(),
            command.internalOrderNo(), command.externalOrderNo(), create.getStoreNo(),
            json, FoalSignatures.sha256(json));
        return result(request, false);
    }

    public FoalModels.ChannelResult deliver(FoalModels.DeliveryCommand command) {
        requireIdentifiers(command.deliveryRequestId(), command.internalOrderNo());
        FoalChannelRequest create = requireConfirmedCreate(command.internalOrderNo(), command.externalOrderNo());
        String json = jsonMapper.writeValueAsString(command);
        FoalChannelRequest request = requestStore.begin("DELIVERY", command.deliveryRequestId(),
            command.internalOrderNo(), command.externalOrderNo(), create.getStoreNo(),
            json, FoalSignatures.sha256(json));
        if ("SUCCESS".equals(request.getStatus())) {
            return result(request, false);
        }
        if (request.getAttemptCount() != null && request.getAttemptCount() > 0) {
            return recover(request, false);
        }
        return attemptDeliver(request, command);
    }

    private FoalModels.ChannelResult attemptCreate(FoalChannelRequest request,
                                                   FoalModels.CreateOrderCommand command) {
        requestStore.dispatched(request.getRequestPk());
        long started = System.nanoTime();
        try {
            FoalModels.Order external = client.createOrder(command);
            validateCreateResponse(command, external);
            requestStore.complete(request.getRequestPk(), external.orderNo(), external.customerNo(),
                external.channelStatus(), elapsedMs(started), false);
            saveOrderMapping(external.orderNo(), command.internalOrderNo(), command.requestId());
            return result(requestStore.find("CREATE_ORDER", command.requestId()), false);
        } catch (FoalClientException exception) {
            requestStore.failed(request.getRequestPk(), exception.getCategory().name(), elapsedMs(started));
            if (exception.getCategory() == FoalClientException.Category.TIMEOUT) {
                return recover(requestStore.find("CREATE_ORDER", command.requestId()), false);
            }
            return result(requestStore.find("CREATE_ORDER", command.requestId()), false);
        }
    }

    private FoalModels.ChannelResult attemptDeliver(FoalChannelRequest request,
                                                    FoalModels.DeliveryCommand command) {
        requestStore.dispatched(request.getRequestPk());
        long started = System.nanoTime();
        try {
            FoalModels.Order external = client.deliver(command);
            validateDeliveryResponse(command, external, false);
            if (!external.delivered()) {
                // HTTP 成功仅代表受理，必须保留 PENDING 并通过原请求号查单确认。
                requestStore.failed(request.getRequestPk(), "DELIVERY_PENDING", elapsedMs(started));
            } else {
                requestStore.complete(request.getRequestPk(), external.orderNo(), external.customerNo(),
                    external.channelStatus(), elapsedMs(started), false);
            }
            return result(requestStore.find("DELIVERY", command.deliveryRequestId()), false);
        } catch (FoalClientException exception) {
            requestStore.failed(request.getRequestPk(), exception.getCategory().name(), elapsedMs(started));
            if (exception.getCategory() == FoalClientException.Category.TIMEOUT) {
                return recover(requestStore.find("DELIVERY", command.deliveryRequestId()), false);
            }
            return result(requestStore.find("DELIVERY", command.deliveryRequestId()), false);
        }
    }

    /** 只按原业务号查单，不重新执行有副作用的建单或交车。 */
    public FoalModels.ChannelResult recover(FoalChannelRequest original, boolean job) {
        FoalChannelRequest request = requestStore.find(original.getOperation(), original.getRequestId());
        if (request == null || "SUCCESS".equals(request.getStatus()) || "REJECTED".equals(request.getStatus())) {
            return request == null ? null : result(request, false);
        }
        if (job && request.getAttemptCount() >= properties.getReconcile().getMaxRetryCount()) {
            requestStore.failed(request.getRequestPk(), "RECOVERY_EXHAUSTED", 0);
            return result(requestStore.find(request.getOperation(), request.getRequestId()), false);
        }
        if (request.getAttemptCount() == null || request.getAttemptCount() == 0) {
            if ("CREATE_ORDER".equals(request.getOperation())) {
                if (!properties.isNewOrdersEnabled()) {
                    return result(request, false);
                }
                return attemptCreate(request, readPayload(request, FoalModels.CreateOrderCommand.class));
            }
            return attemptDeliver(request, readPayload(request, FoalModels.DeliveryCommand.class));
        }
        requestStore.dispatched(request.getRequestPk());
        long started = System.nanoTime();
        try {
            FoalModels.Order external = client.queryOrder(request.getExternalOrderNo(), request.getRequestId());
            if (external == null) {
                requestStore.failed(request.getRequestPk(), "QUERY_PENDING", elapsedMs(started));
                return result(requestStore.find(request.getOperation(), request.getRequestId()), false);
            }
            if ("CREATE_ORDER".equals(request.getOperation())) {
                FoalModels.CreateOrderCommand createCommand =
                    readPayload(request, FoalModels.CreateOrderCommand.class);
                validateCreateResponse(createCommand, external);
                requestStore.complete(request.getRequestPk(), external.orderNo(), external.customerNo(),
                    external.channelStatus(), elapsedMs(started), true);
                saveOrderMapping(external.orderNo(), request.getInternalOrderNo(), request.getRequestId());
            } else {
                FoalModels.DeliveryCommand deliveryCommand =
                    readPayload(request, FoalModels.DeliveryCommand.class);
                validateDeliveryResponse(deliveryCommand, external, true);
                if (external.delivered()) {
                    requestStore.complete(request.getRequestPk(), external.orderNo(), external.customerNo(),
                        external.channelStatus(), elapsedMs(started), true);
                } else {
                    requestStore.failed(request.getRequestPk(), "DELIVERY_PENDING", elapsedMs(started));
                }
            }
            return result(requestStore.find(request.getOperation(), request.getRequestId()), true);
        } catch (FoalClientException exception) {
            requestStore.failed(request.getRequestPk(), exception.getCategory().name(), elapsedMs(started));
            return result(requestStore.find(request.getOperation(), request.getRequestId()), true);
        }
    }

    /** SnailJob 恢复悬挂请求和“外部已成功但映射未保存”的订单。 */
    public int recoverPending(int batchSize) {
        int recovered = 0;
        for (FoalChannelRequest request : requestStore.pending(batchSize)) {
            try {
                FoalModels.ChannelResult result = recover(request, true);
                if (result != null && "SUCCESS".equals(result.status())) {
                    recovered++;
                }
            } catch (RuntimeException exception) {
                log.warn("FOAL恢复单条请求失败,operation={},requestId={},error={}",
                    request.getOperation(), request.getRequestId(), exception.getClass().getSimpleName());
            }
        }
        long cursor = 0L;
        while (true) {
            List<FoalChannelRequest> creates = requestStore.successfulCreates(batchSize, cursor);
            for (FoalChannelRequest request : creates) {
                cursor = Math.max(cursor, request.getRequestPk());
                try {
                    saveOrderMapping(request.getExternalOrderNo(), request.getInternalOrderNo(),
                        request.getRequestId());
                } catch (RuntimeException exception) {
                    log.warn("FOAL建单映射补偿失败,requestId={},error={}",
                        request.getRequestId(), exception.getClass().getSimpleName());
                }
            }
            if (creates.size() < Math.max(1, Math.min(batchSize, 500))) {
                break;
            }
        }
        return recovered;
    }

    public FoalModels.Employee authenticateEmployee(String username, String password) {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            throw new ServiceException("员工凭证不能为空");
        }
        FoalModels.Employee employee = client.staffLogin(username, password);
        boolean hasEnabledStore = employee.stores() != null && employee.stores().stream()
            .anyMatch(store -> store.enabled() && StringUtils.hasText(store.storeNo()));
        if (!hasEnabledStore) {
            throw new ServiceException("FOAL 员工没有启用门店");
        }
        return employee;
    }

    public FoalModels.Vehicle validateVehicle(String internalOrderNo, String vin) {
        FoalChannelRequest request = requestStore.findCreateByInternalOrder(internalOrderNo);
        if (request == null || !"SUCCESS".equals(request.getStatus())) {
            throw new ServiceException("FOAL 订单映射不存在");
        }
        FoalModels.Vehicle vehicle = client.vehicle(vin);
        FoalModels.CreateOrderCommand command = readPayload(request, FoalModels.CreateOrderCommand.class);
        if (!StringUtils.hasText(vehicle.vin()) || !vin.equalsIgnoreCase(vehicle.vin())
            || !request.getExternalOrderNo().equals(vehicle.orderNo())
            || !StringUtils.hasText(vehicle.model()) || !vehicle.model().equalsIgnoreCase(command.skuNo())) {
            throw new ServiceException("FOAL 车辆 VIN、车型或订单归属不匹配");
        }
        return vehicle;
    }

    private FoalChannelRequest requireConfirmedCreate(String internalOrderNo, String externalOrderNo) {
        FoalChannelRequest create = requestStore.findCreateByInternalOrder(internalOrderNo);
        if (create == null || !"SUCCESS".equals(create.getStatus())) {
            throw new ServiceException("FOAL 建单尚未确认，不能交车");
        }
        if (!create.getExternalOrderNo().equals(externalOrderNo)) {
            throw new ServiceException("FOAL 外部订单归属不匹配");
        }
        return create;
    }

    private void validateCreateResponse(FoalModels.CreateOrderCommand command, FoalModels.Order external) {
        if (external == null || !StringUtils.hasText(external.orderNo())
            || !command.requestId().equals(external.requestId())) {
            throw new ServiceException("FOAL 建单响应缺少匹配的请求号或外部订单号");
        }
    }

    private void validateDeliveryResponse(FoalModels.DeliveryCommand command, FoalModels.Order external,
                                          boolean query) {
        if (external == null || !StringUtils.hasText(external.orderNo())
            || !command.externalOrderNo().equals(external.orderNo())) {
            throw new ServiceException("FOAL 交车响应外部订单归属不匹配");
        }
        // FOAL 查单接口未返回请求号时无法证明原请求归属，必须转人工而不能推进用信。
        if (!command.deliveryRequestId().equals(external.requestId())) {
            throw new ServiceException("FOAL 交车响应请求号不匹配");
        }
        if (query || external.delivered()) {
            if (!StringUtils.hasText(external.vin())) {
                throw new ServiceException("FOAL 交车响应缺少车辆 VIN");
            }
            boolean matches = command.items() != null && command.items().stream()
                .map(FoalModels.DeliveryItem::vin)
                .filter(StringUtils::hasText)
                .anyMatch(vin -> vin.equalsIgnoreCase(external.vin()));
            if (!matches) {
                throw new ServiceException("FOAL 交车响应 VIN 与锁定证据不匹配");
            }
        }
    }

    private <T> T readPayload(FoalChannelRequest request, Class<T> type) {
        try {
            return jsonMapper.readValue(request.getRequestPayload(), type);
        } catch (RuntimeException exception) {
            throw new ServiceException("FOAL 原始请求报文无法恢复");
        }
    }

    private void saveOrderMapping(String externalOrderNo, String internalOrderNo, String requestId) {
        if (!StringUtils.hasText(externalOrderNo)) {
            throw new ServiceException("FOAL 成功结果缺少外部订单号");
        }
        FoalExternalMapping mapping = mappingMapper.selectOne(Wrappers.<FoalExternalMapping>lambdaQuery()
            .eq(FoalExternalMapping::getMappingType, "ORDER")
            .eq(FoalExternalMapping::getExternalId, externalOrderNo)
            .last("limit 1"));
        if (mapping != null) {
            if (!internalOrderNo.equals(mapping.getInternalId()) || !"NEW".equals(mapping.getOwnerSystem())) {
                throw new ServiceException("FOAL 外部订单已映射到其他归属");
            }
            return;
        }
        mapping = new FoalExternalMapping();
        mapping.setMappingType("ORDER");
        mapping.setExternalId(externalOrderNo);
        mapping.setInternalId(internalOrderNo);
        mapping.setOwnerSystem("NEW");
        mapping.setSyncVersion(requestId);
        String evidence = "{\"orderNo\":\"" + externalOrderNo + "\",\"requestId\":\"" + requestId + "\"}";
        mapping.setPayloadData(evidence);
        mapping.setPayloadHash(FoalSignatures.sha256(evidence));
        mappingMapper.insert(mapping);
    }

    private FoalModels.ChannelResult result(FoalChannelRequest request, boolean recovered) {
        return new FoalModels.ChannelResult(request.getRequestId(), request.getInternalOrderNo(),
            request.getExternalOrderNo(), request.getStatus(), request.getChannelStatus(), recovered);
    }

    private static void requireIdentifiers(String requestId, String internalOrderNo) {
        if (!StringUtils.hasText(requestId) || !StringUtils.hasText(internalOrderNo)) {
            throw new ServiceException("FOAL 请求号和内部订单号不能为空");
        }
    }

    private static long elapsedMs(long started) {
        return (System.nanoTime() - started) / 1_000_000L;
    }
}
