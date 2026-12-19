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
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/** 渠道建单、查单和交车编排；本地订单、库存与授信仍归既有领域服务。 */
@Service
@RequiredArgsConstructor
public class FoalChannelService {

    private final FoalIntegrationProperties properties;
    private final FoalClient client;
    private final FoalChannelRequestStore requestStore;
    private final FoalExternalMappingMapper mappingMapper;
    private final JsonMapper jsonMapper;

    public FoalModels.ChannelResult createOrder(FoalModels.CreateOrderCommand command) {
        requireIdentifiers(command.requestId(), command.internalOrderNo());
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
        requestStore.dispatched(request.getRequestPk());
        long started = System.nanoTime();
        try {
            FoalModels.Order external = client.createOrder(command);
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

    public FoalModels.ChannelResult deliver(FoalModels.DeliveryCommand command) {
        requireIdentifiers(command.deliveryRequestId(), command.internalOrderNo());
        FoalChannelRequest create = requestStore.findCreateByInternalOrder(command.internalOrderNo());
        if (create == null || !"SUCCESS".equals(create.getStatus())) {
            throw new ServiceException("FOAL 建单尚未确认，不能交车");
        }
        if (!create.getExternalOrderNo().equals(command.externalOrderNo())) {
            throw new ServiceException("FOAL 外部订单归属不匹配");
        }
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
        requestStore.dispatched(request.getRequestPk());
        long started = System.nanoTime();
        try {
            FoalModels.Order external = client.deliver(command);
            if (!external.delivered()) {
                requestStore.failed(request.getRequestPk(), "NOT_DELIVERED", elapsedMs(started));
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
        requestStore.dispatched(request.getRequestPk());
        long started = System.nanoTime();
        try {
            FoalModels.Order external = client.queryOrder(request.getExternalOrderNo(), request.getRequestId());
            if (external == null) {
                requestStore.failed(request.getRequestPk(), "TIMEOUT", elapsedMs(started));
                return result(requestStore.find(request.getOperation(), request.getRequestId()), false);
            }
            if ("CREATE_ORDER".equals(request.getOperation())) {
                requestStore.complete(request.getRequestPk(), external.orderNo(), external.customerNo(),
                    external.channelStatus(), elapsedMs(started), true);
                saveOrderMapping(external.orderNo(), request.getInternalOrderNo(), request.getRequestId());
            } else if (external.delivered()) {
                requestStore.complete(request.getRequestPk(), external.orderNo(), external.customerNo(),
                    external.channelStatus(), elapsedMs(started), true);
            } else {
                requestStore.failed(request.getRequestPk(), "TIMEOUT", elapsedMs(started));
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
            FoalModels.ChannelResult result = recover(request, true);
            if (result != null && "SUCCESS".equals(result.status())) {
                recovered++;
            }
        }
        for (FoalChannelRequest request : requestStore.successfulCreates(batchSize)) {
            saveOrderMapping(request.getExternalOrderNo(), request.getInternalOrderNo(), request.getRequestId());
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
        if (!StringUtils.hasText(vehicle.vin()) || !vin.equalsIgnoreCase(vehicle.vin())
            || !request.getExternalOrderNo().equals(vehicle.orderNo())) {
            throw new ServiceException("FOAL 车辆 VIN 或订单归属不匹配");
        }
        return vehicle;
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
