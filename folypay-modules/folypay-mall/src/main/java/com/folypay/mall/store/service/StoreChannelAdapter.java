package com.folypay.mall.store.service;

import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo;

/** 门店渠道业务端口；FOAL 协议和密钥只允许位于其独立适配包。 */
public interface StoreChannelAdapter {
    String channel();

    RemoteStoreEmployeeAuthVo authenticateEmployee(RemoteStoreEmployeeLoginBo request);

    boolean validateVehicle(String orderNo, String vin);

    /** 在扣库存或调用授信前验证渠道入口与外部主数据映射，避免产生无本地订单的副作用。 */
    void validateOrderPrerequisites(Long goodsId, Long storeId, Long employeeId);

    /** 在本地下单事务内持久化待派发请求，提交后才允许产生外部副作用。 */
    void prepareOrder(String orderNo, String requestId);

    /** 本地事务提交后按稳定 requestId 创建或查询渠道订单。 */
    StoreChannelResult createOrder(String orderNo, String requestId);

    /** 在本地交付事务内持久化待派发事实，提交后仅派发一次。 */
    void prepareDelivery(String orderNo, String deliveryRequestId);

    StoreChannelResult confirmDelivery(String orderNo, String deliveryRequestId);

    StoreChannelResult queryDelivery(String orderNo, String deliveryRequestId);
}
