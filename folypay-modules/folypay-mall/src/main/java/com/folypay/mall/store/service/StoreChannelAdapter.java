package com.folypay.mall.store.service;

import com.folypay.mall.api.domain.store.RemoteStoreEmployeeAuthVo;
import com.folypay.mall.api.domain.store.RemoteStoreEmployeeLoginBo;

/** 门店渠道业务端口；FOAL 协议和密钥只允许位于其独立适配包。 */
public interface StoreChannelAdapter {
    String channel();

    RemoteStoreEmployeeAuthVo authenticateEmployee(RemoteStoreEmployeeLoginBo request);

    boolean validateVehicle(String orderNo, String vin);

    /** 本地订单提交后按稳定 requestId 创建或查询渠道订单。 */
    StoreChannelResult createOrder(String orderNo, String requestId);

    StoreChannelResult confirmDelivery(String orderNo, String deliveryRequestId);

    StoreChannelResult queryDelivery(String orderNo, String deliveryRequestId);
}
