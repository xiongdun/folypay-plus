package com.folypay.mall.integration.foal.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.store.domain.StoreDeliveryRequest;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.mapper.StoreDeliveryRequestMapper;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** 复用现有 MallOrder 交付/用信服务，只接受已固定 deliveryRequestId 的门店请求。 */
@Service
@RequiredArgsConstructor
public class MallFoalDeliveryFactHandler implements FoalDeliveryFactHandler {

    private final MallOrderMapper orderMapper;
    private final IMallOrderService orderService;
    private final StoreDeliveryRequestMapper deliveryMapper;
    private final StoreEvidenceMapper evidenceMapper;

    @Override
    public void confirmExternalDelivery(String internalOrderNo, String deliveryRequestId,
                                        String evidenceEventId, String verifiedVin) {
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, internalOrderNo).one();
        if (order == null) {
            throw new ServiceException("FOAL 事件对应的内部订单不存在");
        }
        if (!"FOAL".equals(order.getSource())) {
            throw new ServiceException("FOAL 交付事实不能推进非渠道订单");
        }
        if (!StringUtils.hasText(deliveryRequestId) || !deliveryRequestId.equals(order.getLoanRequestId())) {
            throw new ServiceException("FOAL 外部交付缺少可验证的本地交付请求号");
        }
        StoreDeliveryRequest delivery = deliveryMapper.selectOne(Wrappers.<StoreDeliveryRequest>lambdaQuery()
            .eq(StoreDeliveryRequest::getOrderId, order.getOrderId())
            .eq(StoreDeliveryRequest::getDeliveryRequestId, deliveryRequestId).last("limit 1"));
        if (delivery == null) {
            throw new ServiceException("FOAL 外部交付缺少本地门店交付记录");
        }
        StoreEvidence evidence = evidenceMapper.selectOne(Wrappers.<StoreEvidence>lambdaQuery()
            .eq(StoreEvidence::getOrderId, order.getOrderId())
            .eq(StoreEvidence::getVersion, delivery.getEvidenceVersion()).last("limit 1"));
        if (evidence == null || !"LOCKED".equals(evidence.getStatus())
            || !StringUtils.hasText(order.getVehicleVin())
            || !StringUtils.hasText(verifiedVin)
            || !order.getVehicleVin().equalsIgnoreCase(evidence.getVin())
            || !order.getVehicleVin().equalsIgnoreCase(verifiedVin)) {
            throw new ServiceException("FOAL 外部交付的锁定证据或车辆 VIN 不匹配");
        }
        String status = order.getStatus();
        if (!OrderStatusEnum.CREDIT_APPROVED.getCode().equals(status)
            && !OrderStatusEnum.DISBURSING.getCode().equals(status)
            && !OrderStatusEnum.REPAYING.getCode().equals(status)) {
            throw new ServiceException("当前订单状态不允许确认外部交付");
        }
        orderService.deliver(order.getOrderId());
    }
}
