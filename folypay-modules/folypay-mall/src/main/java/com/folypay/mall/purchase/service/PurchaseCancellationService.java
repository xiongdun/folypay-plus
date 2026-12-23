package com.folypay.mall.purchase.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallCollectionOrder;
import com.folypay.mall.purchase.domain.MallCollectionRefund;
import com.folypay.mall.purchase.domain.MallOrderDelivery;
import com.folypay.mall.purchase.domain.MallPurchaseOutbox;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.domain.MallPurchaseProcessEvent;
import com.folypay.mall.purchase.domain.bo.PurchaseCancelBo;
import com.folypay.mall.purchase.domain.vo.PurchaseProcessVo;
import com.folypay.mall.purchase.enums.PurchaseLifecycleStatusEnum;
import com.folypay.mall.purchase.enums.PurchaseStageEnum;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionRefundMapper;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseOutboxMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessEventMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.service.impl.MallOrderServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程内取消与关闭。失败或资金未退时保持活跃，绝不把改状态当成退款完成。
 */
@Service
@RequiredArgsConstructor
public class PurchaseCancellationService {

    private final MallPurchaseProcessMapper processMapper;
    private final MallOrderMapper orderMapper;
    private final MallCollectionOrderMapper collectionMapper;
    private final MallCollectionRefundMapper refundMapper;
    private final MallOrderDeliveryMapper deliveryMapper;
    private final MallPurchaseOutboxMapper outboxMapper;
    private final MallPurchaseProcessEventMapper eventMapper;
    private final MallOrderServiceImpl orderService;
    private final PurchaseProcessLifecycleService lifecycleService;

    /** 取消一笔未成交尝试；无待退资金时才释放库存并恢复为已到店。 */
    @Transactional(rollbackFor = Exception.class)
    public PurchaseProcessVo cancelAttempt(String processNo, String orderNo, PurchaseCancelBo bo) {
        Long userId = currentUserId();
        MallPurchaseProcess process = requireOwned(processNo, userId);
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || !process.getProcessId().equals(order.getPurchaseProcessId())) {
            throw new ServiceException("流程订单不存在");
        }
        if (!PurchaseLifecycleStatusEnum.ACTIVE.getCode().equals(process.getLifecycleStatus())) {
            throw new ServiceException("终态流程不能取消订单");
        }
        if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            return toVo(processMapper.selectById(process.getProcessId()));
        }
        if (deliveryMapper.lambda().eq(MallOrderDelivery::getOrderId, order.getOrderId())
            .eq(MallOrderDelivery::getStatus, "CONFIRMED").count() > 0) {
            throw new ServiceException("商品已交付，不能按未交付订单取消");
        }
        if (List.of(OrderStatusEnum.COMPLETED.getCode(), OrderStatusEnum.REPAYING.getCode(),
            OrderStatusEnum.DISBURSING.getCode()).contains(order.getStatus())) {
            throw new ServiceException("当前订单状态不允许普通取消");
        }
        List<MallCollectionOrder> collections = collectionMapper.lambda()
            .eq(MallCollectionOrder::getOrderId, order.getOrderId()).list();
        if (collections.stream().anyMatch(c -> "ONLINE".equals(c.getSourceType())
            && List.of("CREATED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING").contains(c.getStatus()))) {
            throw new ServiceException("线上支付尚有处理中或未知交易，请先查询最终结果");
        }
        BigDecimal collected = collections.stream().filter(c -> "SUCCESS".equals(c.getStatus()))
            .map(MallCollectionOrder::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (collected.signum() > 0) {
            List<MallCollectionRefund> refunds = refundMapper.lambda()
                .eq(MallCollectionRefund::getOrderId, order.getOrderId()).list();
            if (refunds.stream().anyMatch(r -> List.of("REGISTERED", "PROCESSING").contains(r.getStatus()))) {
                throw new ServiceException("退款仍在处理中，不能关闭订单");
            }
            BigDecimal refunded = refunds.stream().filter(r -> "SUCCESS".equals(r.getStatus()))
                .map(MallCollectionRefund::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (refunded.compareTo(collected) < 0) {
                throw new ServiceException("已收全款尚未退完，不能取消释放库存");
            }
        }
        if (PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            && "SUCCESS".equals(order.getDownPaymentStatus())) {
            throw new ServiceException("首付已成功，须先完成首付退款后再取消");
        }
        LocalDateTime now = MallTime.now();
        String creditRequestId = PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            ? org.apache.commons.lang3.StringUtils.defaultIfBlank(order.getCreditCancelRequestId(), "CR" + order.getOrderNo())
            : null;
        int cancelled = orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getStatus, OrderStatusEnum.CANCELLED.getCode())
            .set(MallOrder::getCancelTime, now)
            .set(MallOrder::getCancelBy, "CUSTOMER")
            .set(MallOrder::getCancelReason, bo.getReason())
            .set(creditRequestId != null, MallOrder::getCreditCancelRequestId, creditRequestId)
            .set(creditRequestId != null, MallOrder::getCreditCancelStatus, "PENDING")
            .eq(MallOrder::getOrderId, order.getOrderId())
            .notIn(MallOrder::getStatus, List.of(OrderStatusEnum.CANCELLED.getCode(),
                OrderStatusEnum.COMPLETED.getCode(), OrderStatusEnum.REPAYING.getCode(),
                OrderStatusEnum.DISBURSING.getCode())));
        if (cancelled != 1) {
            throw new ServiceException("订单状态已变化，请刷新后重试");
        }
        orderService.restoreStock(order.getOrderId());
        collectionMapper.update(null, Wrappers.<MallCollectionOrder>lambdaUpdate()
            .set(MallCollectionOrder::getStatus, "VOID")
            .set(MallCollectionOrder::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallCollectionOrder::getOrderId, order.getOrderId())
            .eq(MallCollectionOrder::getStatus, "WAIT_CONFIRM"));
        deliveryMapper.update(null, Wrappers.<MallOrderDelivery>lambdaUpdate()
            .set(MallOrderDelivery::getStatus, "CANCELLED")
            .set(MallOrderDelivery::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallOrderDelivery::getOrderId, order.getOrderId())
            .eq(MallOrderDelivery::getStatus, "WAIT_CUSTOMER_CONFIRM"));
        outboxMapper.update(null, Wrappers.<MallPurchaseOutbox>lambdaUpdate()
            .set(MallPurchaseOutbox::getStatus, "DEAD")
            .set(MallPurchaseOutbox::getLastError, "订单尝试已取消")
            .set(MallPurchaseOutbox::getNextRetryTime, null)
            .set(MallPurchaseOutbox::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallPurchaseOutbox::getAggregateType, "ORDER")
            .eq(MallPurchaseOutbox::getAggregateId, order.getOrderId())
            .eq(MallPurchaseOutbox::getStatus, "PENDING"));
        lifecycleService.resumeAfterClosedAttempt(order.getOrderId());
        return toVo(processMapper.selectById(process.getProcessId()));
    }

    /** 关闭没有成交且已无货、款、授信义务的流程。 */
    @Transactional(rollbackFor = Exception.class)
    public PurchaseProcessVo close(String processNo, PurchaseCancelBo bo) {
        Long userId = currentUserId();
        MallPurchaseProcess process = requireOwned(processNo, userId);
        if (PurchaseLifecycleStatusEnum.CLOSED.getCode().equals(process.getLifecycleStatus())) {
            return toVo(process);
        }
        if (!PurchaseLifecycleStatusEnum.ACTIVE.getCode().equals(process.getLifecycleStatus())) {
            throw new ServiceException("成交流程不能关闭");
        }
        List<MallOrder> orders = orderMapper.lambda()
            .eq(MallOrder::getPurchaseProcessId, process.getProcessId()).list();
        for (MallOrder order : orders) {
            if (!OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
                throw new ServiceException("流程仍有未取消的订单，请先处理");
            }
            if (PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
                && !"SUCCESS".equals(order.getCreditCancelStatus())) {
                throw new ServiceException("授信关闭尚未完成，不能关闭流程");
            }
            long openRefund = refundMapper.lambda().eq(MallCollectionRefund::getOrderId, order.getOrderId())
                .in(MallCollectionRefund::getStatus, List.of("REGISTERED", "PROCESSING")).count();
            if (openRefund > 0) {
                throw new ServiceException("退款尚未完成，不能关闭流程");
            }
        }
        LocalDateTime now = MallTime.now();
        int closed = processMapper.update(null, Wrappers.<MallPurchaseProcess>lambdaUpdate()
            .set(MallPurchaseProcess::getLifecycleStatus, PurchaseLifecycleStatusEnum.CLOSED.getCode())
            .set(MallPurchaseProcess::getClosedReason, bo.getReason())
            .set(MallPurchaseProcess::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallPurchaseProcess::getProcessId, process.getProcessId())
            .eq(MallPurchaseProcess::getLifecycleStatus, PurchaseLifecycleStatusEnum.ACTIVE.getCode()));
        if (closed != 1) {
            throw new ServiceException("流程状态已变化，请刷新后重试");
        }
        event(process, "PROCESS_CLOSED:" + bo.getRequestId(), "PROCESS_CLOSED",
            process.getCurrentStage(), process.getCurrentStage(), "CUSTOMER", userId, bo.getRequestId(), now);
        return toVo(processMapper.selectById(process.getProcessId()));
    }

    private MallPurchaseProcess requireOwned(String processNo, Long userId) {
        MallPurchaseProcess process = processMapper.lambda()
            .eq(MallPurchaseProcess::getProcessNo, processNo).one();
        if (process == null || !userId.equals(process.getCustomerUserId())) {
            throw new ServiceException("流程不存在");
        }
        return process;
    }

    private void event(MallPurchaseProcess p, String key, String type, String fromStage, String toStage,
                       String actorType, Long actorId, String evidenceId, LocalDateTime now) {
        MallPurchaseProcessEvent event = new MallPurchaseProcessEvent();
        event.setEventId(IdWorker.getId());
        event.setProcessId(p.getProcessId());
        event.setEventKey(key);
        event.setEventType(type);
        event.setFromStage(fromStage);
        event.setToStage(toStage);
        event.setFromStatus(PurchaseLifecycleStatusEnum.ACTIVE.getCode());
        event.setToStatus(PurchaseLifecycleStatusEnum.ACTIVE.getCode());
        event.setActorType(actorType);
        event.setActorId(actorId);
        event.setEvidenceType(type);
        event.setEvidenceId(evidenceId);
        event.setOccurredAt(now);
        event.setCreateTime(now);
        eventMapper.insert(event);
    }

    private PurchaseProcessVo toVo(MallPurchaseProcess p) {
        PurchaseProcessVo vo = new PurchaseProcessVo();
        vo.setProcessId(p.getProcessId());
        vo.setProcessNo(p.getProcessNo());
        vo.setCustomerUserId(p.getCustomerUserId());
        vo.setEntryType(p.getEntryType());
        vo.setTargetStoreId(p.getTargetStoreId());
        vo.setTargetGoodsId(p.getTargetGoodsId());
        vo.setIntendedPayType(p.getIntendedPayType());
        vo.setLifecycleStatus(p.getLifecycleStatus());
        vo.setCurrentStage(p.getCurrentStage());
        vo.setVisitId(p.getVisitId());
        vo.setArrivedStoreId(p.getArrivedStoreId());
        vo.setArrivedAt(p.getArrivedAt());
        vo.setArrivalMethod(p.getArrivalMethod());
        vo.setCurrentEmployeeId(p.getCurrentEmployeeId());
        vo.setExceptionCode(p.getExceptionCode());
        vo.setClosedReason(p.getClosedReason());
        vo.setWonOrderId(p.getWonOrderId());
        vo.setVersion(p.getVersion());
        vo.setCreateTime(p.getCreateTime());
        return vo;
    }

    Long currentUserId() {
        return LoginHelper.getUserId();
    }
}
