package com.folypay.mall.integration.foal.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.integration.foal.client.FoalClientException;
import com.folypay.mall.integration.foal.client.FoalModels;
import com.folypay.mall.integration.foal.domain.FoalChannelRequest;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.store.domain.StoreDeliveryRequest;
import com.folypay.mall.store.domain.StoreEmployee;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.mapper.StoreDeliveryRequestMapper;
import com.folypay.mall.store.mapper.StoreEmployeeMapper;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.store.service.StoreChannelAdapter;
import com.folypay.mall.store.service.StoreChannelResult;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 门店通用业务端口到 FOAL 协议的唯一适配器。 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "mall.integration.foal", name = "enabled", havingValue = "true")
public class FoalStoreChannelAdapter implements StoreChannelAdapter {

    private final FoalChannelService channelService;
    private final FoalChannelRequestStore requestStore;
    private final FoalExternalMappingMapper mappingMapper;
    private final StoreEmployeeMapper employeeMapper;
    private final MallOrderMapper orderMapper;
    private final MallOrderItemMapper orderItemMapper;
    private final StoreDeliveryRequestMapper deliveryMapper;
    private final StoreEvidenceMapper evidenceMapper;
    private final JsonMapper jsonMapper;

    @Override
    public String channel() {
        return "FOAL";
    }

    @Override
    public RemoteStoreEmployeeAuthVo authenticateEmployee(RemoteStoreEmployeeLoginBo request) {
        try {
            FoalModels.Employee external = channelService.authenticateEmployee(request.getUsername(), request.getPassword());
            FoalExternalMapping employeeMapping = mapping("EMPLOYEE", external.employeeNo());
            if (employeeMapping == null || !StringUtils.isNumeric(employeeMapping.getInternalId())) {
                return null;
            }
            StoreEmployee employee = employeeMapper.selectById(Long.valueOf(employeeMapping.getInternalId()));
            if (employee == null || !"ENABLE".equals(employee.getStatus())) {
                return null;
            }
            List<RemoteStoreEmployeeAuthVo.StoreOption> stores = new ArrayList<>();
            for (FoalModels.Store externalStore : external.stores()) {
                if (!externalStore.enabled()) {
                    continue;
                }
                FoalExternalMapping storeMapping = mapping("STORE", externalStore.storeNo());
                if (storeMapping == null || !StringUtils.isNumeric(storeMapping.getInternalId())) {
                    continue;
                }
                RemoteStoreEmployeeAuthVo.StoreOption option = new RemoteStoreEmployeeAuthVo.StoreOption();
                option.setStoreId(Long.valueOf(storeMapping.getInternalId()));
                option.setStoreName(externalStore.storeName());
                option.setAddress(externalStore.address());
                stores.add(option);
            }
            if (stores.isEmpty()) {
                return null;
            }
            RemoteStoreEmployeeAuthVo result = new RemoteStoreEmployeeAuthVo();
            result.setEmployeeId(employee.getEmployeeId());
            result.setEmployeeName(employee.getEmployeeName());
            result.setStores(stores);
            return result;
        } catch (FoalClientException exception) {
            if (exception.getCategory() == FoalClientException.Category.BUSINESS
                || exception.getCategory() == FoalClientException.Category.TOKEN_EXPIRED) {
                return null;
            }
            throw exception;
        }
    }

    @Override
    public boolean validateVehicle(String orderNo, String vin) {
        MallOrder order = order(orderNo);
        if (order == null || StringUtils.isBlank(vin) || !vin.matches("[A-HJ-NPR-Z0-9]{17}")) {
            return false;
        }
        if (StringUtils.isNotBlank(order.getVehicleVin())
            && !order.getVehicleVin().equalsIgnoreCase(vin)) {
            return false;
        }
        channelService.validateVehicle(orderNo, vin);
        return true;
    }

    @Override
    public void validateOrderPrerequisites(Long goodsId, Long storeId, Long employeeId) {
        channelService.requireNewOrdersEnabled();
        internalMapping("PRODUCT", String.valueOf(goodsId));
        internalMapping("STORE", String.valueOf(storeId));
        internalMapping("EMPLOYEE", String.valueOf(employeeId));
    }

    @Override
    public void prepareOrder(String orderNo, String requestId) {
        channelService.enqueueOrder(createOrderCommand(orderNo, requestId));
    }

    @Override
    public StoreChannelResult createOrder(String orderNo, String requestId) {
        return storeResult(channelService.createOrder(createOrderCommand(orderNo, requestId)));
    }

    private FoalModels.CreateOrderCommand createOrderCommand(String orderNo, String requestId) {
        MallOrder order = order(orderNo);
        if (order == null || !requestId.equals(order.getStoreRequestId())) {
            throw new ServiceException("内部订单或稳定建单请求号不匹配");
        }
        List<MallOrderItem> items = orderItemMapper.selectList(Wrappers.<MallOrderItem>lambdaQuery()
            .eq(MallOrderItem::getOrderId, order.getOrderId()));
        if (items.size() != 1 || items.getFirst().getQuantity() == null || items.getFirst().getQuantity() != 1) {
            throw new ServiceException("FOAL 建单只支持单一车辆商品且数量为 1");
        }
        FoalExternalMapping product = internalMapping("PRODUCT", String.valueOf(items.getFirst().getGoodsId()));
        FoalExternalMapping store = internalMapping("STORE", String.valueOf(order.getStoreId()));
        FoalExternalMapping employee = internalMapping("EMPLOYEE", String.valueOf(order.getEmployeeId()));
        String customerName = StringUtils.isBlank(order.getContactName())
            ? order.getContactPhone() : order.getContactName();
        return new FoalModels.CreateOrderCommand(requestId, orderNo,
            product.getExternalId(), store.getExternalId(), employee.getExternalId(), customerName,
            order.getContactPhone(), null, 2, 1);
    }

    @Override
    public void prepareDelivery(String orderNo, String deliveryRequestId) {
        channelService.enqueueDelivery(deliveryCommand(orderNo, deliveryRequestId));
    }

    @Override
    public StoreChannelResult confirmDelivery(String orderNo, String deliveryRequestId) {
        return storeResult(channelService.deliver(deliveryCommand(orderNo, deliveryRequestId)));
    }

    @Override
    public StoreChannelResult queryDelivery(String orderNo, String deliveryRequestId) {
        return storeResult(channelService.queryDelivery(orderNo, deliveryRequestId));
    }

    private FoalModels.DeliveryCommand deliveryCommand(String orderNo, String deliveryRequestId) {
        MallOrder order = order(orderNo);
        if (order == null) {
            throw new ServiceException("门店订单不存在");
        }
        StoreDeliveryRequest delivery = deliveryMapper.selectOne(Wrappers.<StoreDeliveryRequest>lambdaQuery()
            .eq(StoreDeliveryRequest::getOrderId, order.getOrderId())
            .eq(StoreDeliveryRequest::getDeliveryRequestId, deliveryRequestId).last("limit 1"));
        if (delivery == null || !deliveryRequestId.equals(delivery.getLoanRequestId())) {
            throw new ServiceException("本地交付请求或用信请求号不匹配");
        }
        StoreEvidence evidence = evidenceMapper.selectOne(Wrappers.<StoreEvidence>lambdaQuery()
            .eq(StoreEvidence::getOrderId, order.getOrderId())
            .eq(StoreEvidence::getVersion, delivery.getEvidenceVersion()).last("limit 1"));
        if (evidence == null || !"LOCKED".equals(evidence.getStatus())) {
            throw new ServiceException("锁定交付证据不存在");
        }
        FoalChannelRequest create = requestStore.findCreateByInternalOrder(orderNo);
        if (create == null || !"SUCCESS".equals(create.getStatus())) {
            throw new ServiceException("FOAL 建单尚未确认");
        }
        String staffNo = String.valueOf(delivery.getEmployeeId());
        FoalExternalMapping employee = mappingMapper.selectOne(Wrappers.<FoalExternalMapping>lambdaQuery()
            .eq(FoalExternalMapping::getMappingType, "EMPLOYEE")
            .eq(FoalExternalMapping::getInternalId, staffNo).last("limit 1"));
        if (employee != null) {
            staffNo = employee.getExternalId();
        }
        Map<String, String> imageRefs = jsonMapper.readValue(evidence.getImagesJson(), new TypeReference<>() { });
        List<Map<String, Object>> images = new ArrayList<>();
        imageRefs.forEach((type, ref) -> {
            Map<String, Object> image = new LinkedHashMap<>();
            image.put("imageType", imageType(type));
            image.put("imageUrl", ref);
            images.add(image);
        });
        FoalModels.DeliveryItem item = new FoalModels.DeliveryItem(evidence.getVin(), images);
        String customerName = StringUtils.isBlank(order.getContactName())
            ? order.getContactPhone() : order.getContactName();
        return new FoalModels.DeliveryCommand(deliveryRequestId, orderNo, create.getExternalOrderNo(),
            staffNo, customerName, null, null, List.of(item));
    }

    private FoalExternalMapping mapping(String type, String externalId) {
        return mappingMapper.selectOne(Wrappers.<FoalExternalMapping>lambdaQuery()
            .eq(FoalExternalMapping::getMappingType, type)
            .eq(FoalExternalMapping::getExternalId, externalId).last("limit 1"));
    }

    private FoalExternalMapping internalMapping(String type, String internalId) {
        FoalExternalMapping mapping = mappingMapper.selectOne(Wrappers.<FoalExternalMapping>lambdaQuery()
            .eq(FoalExternalMapping::getMappingType, type)
            .eq(FoalExternalMapping::getInternalId, internalId).last("limit 1"));
        if (mapping == null || !"NEW".equals(mapping.getOwnerSystem())) {
            throw new ServiceException("FOAL " + type + " 外部映射未配置");
        }
        return mapping;
    }

    private MallOrder order(String orderNo) {
        return orderMapper.selectOne(Wrappers.<MallOrder>lambdaQuery()
            .eq(MallOrder::getOrderNo, orderNo).last("limit 1"));
    }

    private static StoreChannelResult storeResult(FoalModels.ChannelResult channelResult) {
        StoreChannelResult result = new StoreChannelResult();
        result.setExternalId(channelResult.externalOrderNo());
        result.setStatus(switch (channelResult.status()) {
            case "SUCCESS" -> "SUCCESS";
            case "REJECTED" -> "FAILED";
            default -> "UNKNOWN";
        });
        result.setMessage("FOAL channel status=" + channelResult.status());
        return result;
    }

    private static int imageType(String type) {
        return switch (type) {
            case "FRONT" -> 1;
            case "REAR" -> 2;
            case "LEFT" -> 3;
            case "RIGHT" -> 4;
            case "VIN" -> 6;
            case "STAMP" -> 7;
            default -> 5;
        };
    }
}
