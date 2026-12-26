package com.folypay.mall.purchase.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallOrderDelivery;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.domain.MallPurchaseProcessEvent;
import com.folypay.mall.purchase.enums.PurchaseLifecycleStatusEnum;
import com.folypay.mall.purchase.enums.PurchaseStageEnum;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionRefundMapper;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.common.core.exception.ServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 从领域事实推导销售流程结局。只更新流程摘要和事件，不制造或回退资金、交付事实。
 */
@Service
@RequiredArgsConstructor
public class PurchaseProcessLifecycleService {

    private final MallOrderMapper orderMapper;
    private final MallPurchaseProcessMapper processMapper;
    private final MallOrderDeliveryMapper deliveryMapper;
    private final MallCollectionOrderMapper collectionMapper;
    private final MallCollectionRefundMapper refundMapper;
    private final MallPurchaseProcessEventMapper eventMapper;

    /**
     * 重新计算订单关联流程的阶段与结局；成交和异常都只在事实齐全时写入。
     */
    public void recompute(Long orderId, String trigger, String evidenceId) {
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null || order.getPurchaseProcessId() == null) {
            return;
        }
        MallPurchaseProcess process = processMapper.selectById(order.getPurchaseProcessId());
        if (process == null || !PurchaseLifecycleStatusEnum.ACTIVE.getCode().equals(process.getLifecycleStatus())) {
            return;
        }
        MallOrderDelivery delivery = deliveryMapper.lambda()
            .eq(MallOrderDelivery::getOrderId, orderId)
            .eq(MallOrderDelivery::getStatus, "CONFIRMED").one();
        boolean delivered = delivery != null;
        boolean won = false;
        String exceptionCode = null;
        if (PayTypeEnum.FULL.getCode().equals(order.getPayType())) {
            long collected = collectionMapper.lambda()
                .eq(com.folypay.mall.purchase.domain.MallCollectionOrder::getOrderId, orderId)
                .eq(com.folypay.mall.purchase.domain.MallCollectionOrder::getStatus, "SUCCESS").count();
            long refundedOrOpen = refundMapper.lambda()
                .eq(com.folypay.mall.purchase.domain.MallCollectionRefund::getOrderId, orderId)
                .in(com.folypay.mall.purchase.domain.MallCollectionRefund::getStatus,
                    List.of("REGISTERED", "PROCESSING", "SUCCESS")).count();
            won = delivered && collected == 1 && refundedOrOpen == 0;
        } else if (PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType()) && delivered) {
            if ((OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())
                || OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus()))
                && "SUCCESS".equals(order.getDownPaymentStatus())
                && org.apache.commons.lang3.StringUtils.isNotBlank(order.getBillNo())) {
                won = true;
            } else if (OrderStatusEnum.LOAN_REJECTED.getCode().equals(order.getStatus())) {
                exceptionCode = "DELIVERED_LOAN_REJECTED";
            }
        }
        if (won) {
            markWon(order, process, trigger, evidenceId);
        } else if (exceptionCode != null) {
            markException(process, exceptionCode, trigger, evidenceId);
        }
    }

    /** 由已确认的领域异常把流程置为待处理，不关闭或改写任何资金、交付事实。 */
    public void markException(Long orderId, String code, String trigger, String evidenceId) {
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null || order.getPurchaseProcessId() == null) {
            return;
        }
        MallPurchaseProcess process = processMapper.selectById(order.getPurchaseProcessId());
        if (process == null || !PurchaseLifecycleStatusEnum.ACTIVE.getCode().equals(process.getLifecycleStatus())) {
            return;
        }
        markException(process, code, trigger, evidenceId);
    }

    /**
     * 已取消尝试完成授信关闭后，才把流程恢复到已到店，允许员工再次发起订单。
     */
    public void resumeAfterClosedAttempt(Long orderId) {
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null || order.getPurchaseProcessId() == null
            || !OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            return;
        }
        if (PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            && !"SUCCESS".equals(order.getCreditCancelStatus())) {
            return;
        }
        MallPurchaseProcess process = processMapper.selectById(order.getPurchaseProcessId());
        if (process == null || !PurchaseLifecycleStatusEnum.ACTIVE.getCode().equals(process.getLifecycleStatus())) {
            return;
        }
        long otherOpen = orderMapper.lambda().eq(MallOrder::getPurchaseProcessId, process.getProcessId())
            .ne(MallOrder::getOrderId, orderId)
            .notIn(MallOrder::getStatus, List.of(OrderStatusEnum.CANCELLED.getCode(),
                OrderStatusEnum.CREDIT_REJECTED.getCode(), OrderStatusEnum.LOAN_REJECTED.getCode(),
                OrderStatusEnum.COMPLETED.getCode(), OrderStatusEnum.REPAYING.getCode())).count();
        if (otherOpen > 0) {
            return;
        }
        LocalDateTime now = MallTime.now();
        int moved = processMapper.update(null, Wrappers.<MallPurchaseProcess>lambdaUpdate()
            .set(MallPurchaseProcess::getCurrentStage, PurchaseStageEnum.AT_STORE.getCode())
            .set(MallPurchaseProcess::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallPurchaseProcess::getProcessId, process.getProcessId())
            .eq(MallPurchaseProcess::getLifecycleStatus, PurchaseLifecycleStatusEnum.ACTIVE.getCode()));
        if (moved == 1) {
            event(process, "ATTEMPT_RELEASED:" + orderId, "ORDER_ATTEMPT_RELEASED",
                process.getCurrentStage(), PurchaseStageEnum.AT_STORE.getCode(),
                PurchaseLifecycleStatusEnum.ACTIVE.getCode(), PurchaseLifecycleStatusEnum.ACTIVE.getCode(),
                "SYSTEM", "LOAN_CANCELLED", now);
        }
    }

    /**
     * 已交付后的异常仅允许登记处置事实，不改变收款、交付、库存或合同。
     */
    public void recordExceptionDisposition(String processNo, String orderNo, String type, String evidenceRef,
                                           Long staffStoreId, Long staffId) {
        if (!List.of("TOP_UP", "RETURN_REFUND").contains(type) || evidenceRef == null || evidenceRef.isBlank()) {
            throw new ServiceException("异常处置类型或凭证无效");
        }
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        MallPurchaseProcess process = processMapper.lambda().eq(MallPurchaseProcess::getProcessNo, processNo).one();
        if (order == null || process == null || order.getPurchaseProcessId() == null
            || !process.getProcessId().equals(order.getPurchaseProcessId())
            || !staffStoreId.equals(order.getStoreId())
            || !PurchaseLifecycleStatusEnum.ACTIVE.getCode().equals(process.getLifecycleStatus())
            || !PurchaseStageEnum.EXCEPTION.getCode().equals(process.getCurrentStage())) {
            throw new ServiceException("流程不在当前门店的异常待处理状态");
        }
        String digest = cn.hutool.crypto.digest.DigestUtil.sha256Hex(String.valueOf(order.getOrderId()) + "|" + type + "|" + evidenceRef);
        event(process, "DISPOSITION:" + digest, "EXCEPTION_DISPOSITION",
            PurchaseStageEnum.EXCEPTION.getCode(), PurchaseStageEnum.EXCEPTION.getCode(),
            PurchaseLifecycleStatusEnum.ACTIVE.getCode(), PurchaseLifecycleStatusEnum.ACTIVE.getCode(),
            "EMPLOYEE:" + (staffId == null ? "0" : staffId), type + ":" + evidenceRef, MallTime.now());
    }

    private void markWon(MallOrder order, MallPurchaseProcess process, String trigger, String evidenceId) {
        LocalDateTime now = MallTime.now();
        int updated = processMapper.update(null, Wrappers.<MallPurchaseProcess>lambdaUpdate()
            .set(MallPurchaseProcess::getLifecycleStatus, PurchaseLifecycleStatusEnum.WON.getCode())
            .set(MallPurchaseProcess::getWonOrderId, order.getOrderId())
            .set(MallPurchaseProcess::getExceptionCode, null)
            .set(MallPurchaseProcess::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallPurchaseProcess::getProcessId, process.getProcessId())
            .eq(MallPurchaseProcess::getLifecycleStatus, PurchaseLifecycleStatusEnum.ACTIVE.getCode()));
        if (updated != 1) {
            return;
        }
        if (PayTypeEnum.FULL.getCode().equals(order.getPayType())) {
            orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
                .set(MallOrder::getStatus, OrderStatusEnum.COMPLETED.getCode())
                .set(MallOrder::getFinishTime, now)
                .eq(MallOrder::getOrderId, order.getOrderId())
                .in(MallOrder::getStatus, List.of(OrderStatusEnum.UNPAID.getCode(), OrderStatusEnum.COMPLETED.getCode())));
        }
        event(process, "OUTCOME:WON:" + order.getOrderId(), "PROCESS_WON",
            process.getCurrentStage(), PurchaseStageEnum.IN_TRADE.getCode(),
            PurchaseLifecycleStatusEnum.ACTIVE.getCode(), PurchaseLifecycleStatusEnum.WON.getCode(),
            trigger, evidenceId, now);
    }

    private void markException(MallPurchaseProcess process, String code, String trigger, String evidenceId) {
        if (PurchaseStageEnum.EXCEPTION.getCode().equals(process.getCurrentStage())
            && code.equals(process.getExceptionCode())) {
            return;
        }
        LocalDateTime now = MallTime.now();
        int updated = processMapper.update(null, Wrappers.<MallPurchaseProcess>lambdaUpdate()
            .set(MallPurchaseProcess::getCurrentStage, PurchaseStageEnum.EXCEPTION.getCode())
            .set(MallPurchaseProcess::getExceptionCode, code)
            .set(MallPurchaseProcess::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallPurchaseProcess::getProcessId, process.getProcessId())
            .eq(MallPurchaseProcess::getLifecycleStatus, PurchaseLifecycleStatusEnum.ACTIVE.getCode()));
        if (updated == 1) {
            event(process, "OUTCOME:EXCEPTION:" + code + ":" + process.getProcessId(), "PROCESS_EXCEPTION",
                process.getCurrentStage(), PurchaseStageEnum.EXCEPTION.getCode(),
                PurchaseLifecycleStatusEnum.ACTIVE.getCode(), PurchaseLifecycleStatusEnum.ACTIVE.getCode(),
                trigger, evidenceId, now);
        }
    }

    private void event(MallPurchaseProcess process, String key, String type, String fromStage, String toStage,
                       String fromStatus, String toStatus, String trigger, String evidenceId, LocalDateTime now) {
        if (eventMapper.lambda().eq(MallPurchaseProcessEvent::getProcessId, process.getProcessId())
            .eq(MallPurchaseProcessEvent::getEventKey, key).count() > 0) {
            return;
        }
        MallPurchaseProcessEvent event = new MallPurchaseProcessEvent();
        event.setEventId(IdWorker.getId());
        event.setProcessId(process.getProcessId());
        event.setEventKey(key);
        event.setEventType(type);
        event.setFromStage(fromStage);
        event.setToStage(toStage);
        event.setFromStatus(fromStatus);
        event.setToStatus(toStatus);
        event.setActorType("SYSTEM");
        event.setEvidenceType(trigger);
        event.setEvidenceId(evidenceId);
        event.setOccurredAt(now);
        event.setCreateTime(now);
        eventMapper.insert(event);
    }
}
