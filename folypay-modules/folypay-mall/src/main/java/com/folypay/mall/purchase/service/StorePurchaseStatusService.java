package com.folypay.mall.purchase.service;

import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.store.service.StoreAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 门店工作台粗粒度状态，仅展示真实服务端事实，不代替各命令的门禁。 */
@Service
@RequiredArgsConstructor
public class StorePurchaseStatusService {
    private final StoreAccessService accessService;
    private final MallPurchaseProcessMapper processMapper;
    private final MallOrderMapper orderMapper;
    private final MallCollectionOrderMapper collectionMapper;
    private final MallOrderDeliveryMapper deliveryMapper;

    public Map<String, Object> status(String processNo) {
        var session = accessService.require("store:delivery:create");
        MallPurchaseProcess process = processMapper.lambda()
            .eq(MallPurchaseProcess::getProcessNo, processNo).one();
        if (process == null || !(session.storeId().equals(process.getArrivedStoreId())
            || (process.getArrivedStoreId() == null && session.storeId().equals(process.getTargetStoreId())))) {
            throw new com.folypay.common.core.exception.ServiceException("流程不存在或不属于当前门店");
        }
        List<MallOrder> orders = orderMapper.lambda()
            .eq(MallOrder::getPurchaseProcessId, process.getProcessId()).orderByDesc(MallOrder::getOrderId).list();
        MallOrder activeOrder = orders.stream()
            .filter(o -> !com.folypay.mall.enums.OrderStatusEnum.CANCELLED.getCode().equals(o.getStatus()))
            .findFirst().orElse(null);
        String code;
        String label;
        if ("WON".equals(process.getLifecycleStatus())) { code = "COMPLETED"; label = "完成"; }
        else if ("EXCEPTION".equals(process.getCurrentStage())) { code = "EXCEPTION"; label = "异常待处理"; }
        else if (process.getVisitId() == null) { code = "PENDING"; label = "待办理"; }
        else if (orders.stream().anyMatch(o -> collectionMapper.lambda()
            .eq(com.folypay.mall.purchase.domain.MallCollectionOrder::getOrderId, o.getOrderId())
            .eq(com.folypay.mall.purchase.domain.MallCollectionOrder::getStatus, "WAIT_CONFIRM").count() > 0
            || deliveryMapper.lambda().eq(com.folypay.mall.purchase.domain.MallOrderDelivery::getOrderId, o.getOrderId())
            .eq(com.folypay.mall.purchase.domain.MallOrderDelivery::getStatus, "WAIT_CUSTOMER_CONFIRM").count() > 0
            || "PENDING_CREDIT".equals(o.getStatus()) || "CREDIT_APPROVED".equals(o.getStatus()))) {
            code = "WAITING_CUSTOMER"; label = "待客户确认";
        } else { code = "PROCESSING"; label = "处理中"; }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("processNo", processNo);
        result.put("code", code);
        result.put("label", label);
        result.put("orderNo", activeOrder == null ? null : activeOrder.getOrderNo());
        return result;
    }
}
