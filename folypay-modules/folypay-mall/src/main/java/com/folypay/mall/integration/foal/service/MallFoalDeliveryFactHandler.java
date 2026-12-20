package com.folypay.mall.integration.foal.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.IMallOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** 复用现有 MallOrder 交付/用信服务，只接受已固定 deliveryRequestId 的门店请求。 */
@Service
@RequiredArgsConstructor
public class MallFoalDeliveryFactHandler implements FoalDeliveryFactHandler {

    private final MallOrderMapper orderMapper;
    private final IMallOrderService orderService;

    @Override
    public void confirmExternalDelivery(String internalOrderNo, String deliveryRequestId, String evidenceEventId) {
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, internalOrderNo).one();
        if (order == null) {
            throw new ServiceException("FOAL 事件对应的内部订单不存在");
        }
        if (!StringUtils.hasText(deliveryRequestId) || !deliveryRequestId.equals(order.getLoanRequestId())) {
            throw new ServiceException("FOAL 外部交付缺少可验证的本地交付请求号");
        }
        orderService.deliver(order.getOrderId());
    }
}
