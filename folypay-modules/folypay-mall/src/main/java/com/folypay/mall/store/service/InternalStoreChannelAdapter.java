package com.folypay.mall.store.service;

import cn.hutool.crypto.digest.BCrypt;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.store.domain.StoreEmployee;
import com.folypay.mall.store.domain.StoreEmployeeStore;
import com.folypay.mall.store.mapper.StoreEmployeeMapper;
import com.folypay.mall.store.mapper.StoreEmployeeStoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/** 内部门店员工与车辆适配，不产生任何 FOAL 请求。 */
@Component
@RequiredArgsConstructor
public class InternalStoreChannelAdapter implements StoreChannelAdapter {
    private final StoreEmployeeMapper employeeMapper;
    private final StoreEmployeeStoreMapper employeeStoreMapper;
    private final MallStoreMapper storeMapper;
    private final MallOrderMapper orderMapper;

    @Override
    public String channel() {
        return "INTERNAL";
    }

    @Override
    public RemoteStoreEmployeeAuthVo authenticateEmployee(RemoteStoreEmployeeLoginBo request) {
        StoreEmployee employee = employeeMapper.selectOne(QueryBuilder.lambda(StoreEmployee.class)
            .eq(true, StoreEmployee::getUsername, request.getUsername()).build());
        if (employee == null || !EnableStatusEnum.ENABLE.getCode().equals(employee.getStatus())
            || !BCrypt.checkpw(request.getPassword(), employee.getPasswordHash())) {
            return null;
        }
        List<StoreEmployeeStore> mappings = employeeStoreMapper.selectList(QueryBuilder.lambda(StoreEmployeeStore.class)
            .eq(true, StoreEmployeeStore::getEmployeeId, employee.getEmployeeId())
            .eq(true, StoreEmployeeStore::getStatus, EnableStatusEnum.ENABLE.getCode()).build());
        List<RemoteStoreEmployeeAuthVo.StoreOption> stores = mappings.stream().map(mapping -> {
            MallStore store = storeMapper.selectById(mapping.getStoreId());
            if (store == null || !EnableStatusEnum.ENABLE.getCode().equals(store.getStatus())) {
                return null;
            }
            RemoteStoreEmployeeAuthVo.StoreOption option = new RemoteStoreEmployeeAuthVo.StoreOption();
            option.setStoreId(store.getStoreId());
            option.setStoreName(StringUtils.blankToDefault(store.getNameEs(), store.getNameZh()));
            option.setAddress(storeAddress(store));
            return option;
        }).filter(Objects::nonNull).toList();
        if (stores.isEmpty()) {
            return null;
        }
        RemoteStoreEmployeeAuthVo result = new RemoteStoreEmployeeAuthVo();
        result.setEmployeeId(employee.getEmployeeId());
        result.setEmployeeName(employee.getEmployeeName());
        result.setStores(stores);
        return result;
    }

    private String storeAddress(MallStore store) {
        return java.util.stream.Stream.of(store.getStreet(), store.getNumExterior(), store.getColonia(),
                store.getMunicipality(), store.getState(), store.getPostalCode())
            .filter(StringUtils::isNotBlank).reduce((left, right) -> left + " " + right).orElse("");
    }

    @Override
    public boolean validateVehicle(String orderNo, String vin) {
        MallOrder order = orderMapper.selectOne(QueryBuilder.lambda(MallOrder.class)
            .eq(true, MallOrder::getOrderNo, orderNo).build());
        if (order == null || StringUtils.isBlank(vin)) return false;
        if (StringUtils.isNotBlank(order.getVehicleVin())) {
            return order.getVehicleVin().equalsIgnoreCase(vin);
        }
        return "STORE_ASSISTED".equals(order.getSource()) && vin.matches("[A-HJ-NPR-Z0-9]{17}");
    }

    @Override
    public void validateOrderPrerequisites(Long goodsId, Long storeId, Long employeeId) {
        // 内部订单不依赖外部主数据映射。
    }

    @Override
    public void prepareOrder(String orderNo, String requestId) {
        // 内部订单没有外部渠道请求。
    }

    @Override
    public StoreChannelResult createOrder(String orderNo, String requestId) {
        StoreChannelResult result = new StoreChannelResult();
        result.setStatus("NOT_REQUIRED");
        return result;
    }

    @Override
    public void prepareDelivery(String orderNo, String deliveryRequestId) {
        // 内部交付没有外部渠道请求。
    }

    @Override
    public StoreChannelResult confirmDelivery(String orderNo, String deliveryRequestId) {
        StoreChannelResult result = new StoreChannelResult();
        result.setStatus("NOT_REQUIRED");
        return result;
    }

    @Override
    public StoreChannelResult queryDelivery(String orderNo, String deliveryRequestId) {
        return confirmDelivery(orderNo, deliveryRequestId);
    }
}
