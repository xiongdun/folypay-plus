package com.folypay.mall.purchase.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallOrderDelivery;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.domain.vo.DeliveryVo;
import com.folypay.mall.purchase.domain.vo.PurchaseOrderCustomerVo;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/** 客户本人流程订单与交付只读查询。 */
@Service
@RequiredArgsConstructor
public class AppPurchaseQueryService {

    private final MallPurchaseProcessMapper processMapper;
    private final MallOrderMapper orderMapper;
    private final MallOrderDeliveryMapper deliveryMapper;
    private final com.folypay.mall.service.IMallOrderService orderService;
    private final JsonMapper jsonMapper;

    public List<PurchaseOrderCustomerVo> orders(String processNo) {
        Long userId = currentUserId();
        MallPurchaseProcess process = processMapper.lambda()
            .eq(MallPurchaseProcess::getProcessNo, processNo).one();
        if (process == null || !userId.equals(process.getCustomerUserId())) {
            throw new ServiceException("流程不存在");
        }
        List<MallOrder> orders = orderMapper.lambda().eq(MallOrder::getPurchaseProcessId, process.getProcessId())
            .orderByDesc(MallOrder::getOrderId).list();
        orders.forEach(orderService::reconcileSettlement);
        return orders.stream().map(order -> toVo(order, processNo)).toList();
    }

    public List<DeliveryVo> deliveries(String orderNo) {
        Long userId = currentUserId();
        MallOrder order = orderNo == null ? null : orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || !userId.equals(order.getUserId()) || order.getPurchaseProcessId() == null) {
            throw new ServiceException("流程订单不存在");
        }
        return deliveryMapper.lambda().eq(MallOrderDelivery::getOrderId, order.getOrderId())
            .orderByDesc(MallOrderDelivery::getDeliveryId).list().stream().map(this::toVo).toList();
    }

    private PurchaseOrderCustomerVo toVo(MallOrder order, String processNo) {
        PurchaseOrderCustomerVo vo = new PurchaseOrderCustomerVo();
        vo.setOrderId(order.getOrderId());
        vo.setOrderNo(order.getOrderNo());
        vo.setProcessNo(processNo);
        vo.setPurchaseProcessId(order.getPurchaseProcessId());
        vo.setCustomerUserId(order.getUserId());
        vo.setStoreId(order.getStoreId());
        vo.setEmployeeId(order.getEmployeeId());
        vo.setPayType(order.getPayType());
        vo.setStatus(order.getStatus());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setDownPayment(order.getDownPayment());
        vo.setInstallmentAmount(order.getInstallmentAmount());
        vo.setInstallmentTerm(order.getInstallmentTerm());
        vo.setCreditApplyNo(order.getCreditApplyNo());
        vo.setLoanResultMessage(order.getLoanResultMessage());
        vo.setPickupCode(order.getPickupCode());
        return vo;
    }

    private DeliveryVo toVo(MallOrderDelivery d) {
        DeliveryVo vo = new DeliveryVo();
        vo.setDeliveryId(d.getDeliveryId());
        vo.setDeliveryNo(d.getDeliveryNo());
        vo.setOrderId(d.getOrderId());
        vo.setOrderNo(d.getOrderNo());
        vo.setPurchaseProcessId(d.getPurchaseProcessId());
        vo.setStoreId(d.getStoreId());
        vo.setEmployeeId(d.getEmployeeId());
        vo.setRequestId(d.getRequestId());
        vo.setProfileCode(d.getProfileCode());
        vo.setProfileType(d.getProfileType());
        vo.setProfileVersion(d.getProfileVersion());
        vo.setRecipientName(d.getRecipientName());
        vo.setItemIdentifiers(jsonMapper.readValue(d.getItemIdentifiersJson(), new TypeReference<List<String>>() { }));
        vo.setEvidenceRefs(d.getEvidenceRefsJson() == null ? List.of()
            : jsonMapper.readValue(d.getEvidenceRefsJson(), new TypeReference<List<String>>() { }));
        vo.setStatus(d.getStatus());
        vo.setRegisteredAt(d.getRegisteredAt());
        vo.setCustomerConfirmedBy(d.getCustomerConfirmedBy());
        vo.setConfirmedAt(d.getConfirmedAt());
        vo.setRejectedAt(d.getRejectedAt());
        vo.setRejectReason(d.getRejectReason());
        return vo;
    }

    Long currentUserId() {
        return LoginHelper.getUserId();
    }
}
