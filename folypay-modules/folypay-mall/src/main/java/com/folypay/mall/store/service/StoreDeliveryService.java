package com.folypay.mall.store.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.json.utils.JsonUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.integration.foal.service.FoalOutboxService;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.store.domain.StoreDeliveryRequest;
import com.folypay.mall.store.domain.StoreEvidence;
import com.folypay.mall.store.domain.StoreOutbox;
import com.folypay.mall.store.mapper.StoreDeliveryRequestMapper;
import com.folypay.mall.store.mapper.StoreEvidenceMapper;
import com.folypay.mall.store.mapper.StoreOutboxMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 本地交付事务、事务后用信/渠道联动和原请求恢复。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreDeliveryService {
    private final StoreAccessService accessService;
    private final StoreOrderService orderService;
    private final StoreEvidenceService evidenceService;
    private final StoreEvidenceMapper evidenceMapper;
    private final StoreDeliveryRequestMapper deliveryMapper;
    private final StoreOutboxMapper outboxMapper;
    private final MallOrderMapper orderMapper;
    private final IMallOrderService mallOrderService;
    private final StoreAuditService auditService;
    private final List<StoreChannelAdapter> channelAdapters;
    private final FoalOutboxService foalOutboxService;
    private final StoreWorkbenchProperties properties;

    @Autowired(required = false)
    private PlatformTransactionManager transactionManager;

    /** 重复请求读取首次记录；本地提交前不产生任何外部副作用。 */
    @Lock4j(name = "storeDeliveryConfirm", keys = {"#orderNo"})
    @Transactional(rollbackFor = Exception.class)
    public StoreWorkbenchModels.DeliveryResponse confirm(String orderNo, StoreWorkbenchModels.DeliveryCommand command) {
        return confirm(orderNo, command, false, false, false);
    }

    /** 提车核销确认交付：强制核对客户身份与首付款，代客订单只能走此入口。 */
    @Lock4j(name = "storeDeliveryConfirm", keys = {"#orderNo"})
    @Transactional(rollbackFor = Exception.class)
    public StoreWorkbenchModels.DeliveryResponse confirmPickup(String orderNo,
                                                                 StoreWorkbenchModels.DeliveryCommand command,
                                                                 boolean identityConfirmed,
                                                                 boolean downPaymentConfirmed) {
        return confirm(orderNo, command, true, identityConfirmed, downPaymentConfirmed);
    }

    private StoreWorkbenchModels.DeliveryResponse confirm(String orderNo,
                                                            StoreWorkbenchModels.DeliveryCommand command,
                                                            boolean pickupFlow,
                                                            boolean identityConfirmed,
                                                            boolean downPaymentConfirmed) {
        StoreSession session = accessService.require("store:delivery:create");
        MallOrder order = orderService.requireOrder(orderNo, session.storeId());
        if (order.getPurchaseProcessId() != null) {
            throw new ServiceException("流程订单请使用销售流程交付并等待客户确认");
        }
        if ("STORE_ASSISTED".equals(order.getSource()) && !pickupFlow) {
            throw new ServiceException("代客订单请通过提车核销确认交付");
        }
        if (pickupFlow && (!identityConfirmed || !downPaymentConfirmed)) {
            throw new ServiceException("请先勾选已核对客户身份和已收到首付款");
        }
        if (command == null || StringUtils.isBlank(command.getDeliveryRequestId())
            || command.getEvidenceVersion() == null || StringUtils.isBlank(command.getConfirmationToken())) {
            throw new ServiceException("交付请求号、证据版本和双确认凭证不能为空");
        }
        StoreDeliveryRequest existing = find(order.getOrderId(), command.getDeliveryRequestId());
        if (existing != null) {
            if (!command.getEvidenceVersion().equals(existing.getEvidenceVersion())) {
                throw new ServiceException("相同交付请求号不能绑定不同证据版本");
            }
            return response(order, existing);
        }
        StoreEvidence evidence = evidenceService.requireVersion(order.getOrderId(), command.getEvidenceVersion());
        StoreEvidence latest = evidenceMapper.findLatest(order.getOrderId());
        if (latest == null || !latest.getVersion().equals(evidence.getVersion())
            || !DigestUtil.sha256Hex(command.getConfirmationToken()).equals(evidence.getConfirmationTokenHash())) {
            throw new ServiceException("双确认凭证无效或证据版本已变化");
        }
        evidenceService.assertDeliverable(order, evidence);
        String beforeStatus = order.getStatus();
        boolean fullAssisted = isFullAssisted(order);
        String expectedStatus = fullAssisted ? OrderStatusEnum.UNPAID.getCode()
            : OrderStatusEnum.CREDIT_APPROVED.getCode();
        var update = com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getLoanRequestId, command.getDeliveryRequestId())
            .eq(MallOrder::getOrderId, order.getOrderId())
            .eq(MallOrder::getStatus, expectedStatus);
        if (evidence.getVin() != null) {
            update.set(MallOrder::getVehicleVin, evidence.getVin());
        }
        if ("STORE_ASSISTED".equals(order.getSource())) {
            update.set(MallOrder::getDeliverTime, MallTime.now());
        }
        int updated = orderMapper.update(null, update);
        if (updated != 1) {
            throw new ServiceException("订单已交付或当前状态不允许交付");
        }
        order.setLoanRequestId(command.getDeliveryRequestId());
        if (evidence.getVin() != null) {
            order.setVehicleVin(evidence.getVin());
        }
        StoreDeliveryRequest delivery = new StoreDeliveryRequest();
        delivery.setDeliveryId(IdWorker.getId());
        delivery.setOrderId(order.getOrderId());
        delivery.setStoreId(session.storeId());
        delivery.setEmployeeId(session.employeeId());
        delivery.setDeliveryRequestId(command.getDeliveryRequestId());
        delivery.setEvidenceVersion(evidence.getVersion());
        delivery.setBeforeStatus(beforeStatus);
        delivery.setCurrentStatus("ACCEPTED");
        delivery.setLoanRequestId(command.getDeliveryRequestId());
        delivery.setVersion(0);
        delivery.setCreateTime(MallTime.now());
        deliveryMapper.insert(delivery);
        evidenceService.lock(evidence);
        if (useFoal(order)) {
            channelAdapter("FOAL").prepareDelivery(orderNo, command.getDeliveryRequestId());
        }
        StoreOutbox outbox = new StoreOutbox();
        outbox.setOutboxId(IdWorker.getId());
        outbox.setEventId("STORE_DELIVERY:" + command.getDeliveryRequestId());
        outbox.setOrderId(order.getOrderId());
        outbox.setEventType("STORE_DELIVERY");
        outbox.setPayload(JsonUtils.toJsonString(Map.of("orderNo", orderNo,
            "deliveryRequestId", command.getDeliveryRequestId(), "evidenceVersion", evidence.getVersion())));
        outbox.setStatus("PENDING");
        outbox.setAttempts(0);
        outbox.setNextRetryAt(MallTime.now());
        outbox.setCreateTime(MallTime.now());
        outboxMapper.insert(outbox);
        auditService.record(session, order.getOrderId(), command.getDeliveryRequestId(), "DELIVERY_CONFIRM",
            evidence.getVersion(), beforeStatus, "ACCEPTED", null, "local transaction committed pending dispatch");
        registerAfterCommit(command.getDeliveryRequestId(), order.getOrderId());
        return response(order, delivery);
    }

    public StoreWorkbenchModels.DeliveryResponse get(String orderNo, String deliveryRequestId) {
        StoreSession session = accessService.require("store:order:list");
        MallOrder order = orderService.requireOrder(orderNo, session.storeId());
        StoreDeliveryRequest delivery = find(order.getOrderId(), deliveryRequestId);
        if (delivery == null) throw new ServiceException("交付请求不存在");
        return response(order, delivery);
    }

    public StoreWorkbenchModels.DeliveryResponse recover(String orderNo, String deliveryRequestId) {
        StoreSession session = accessService.require("store:delivery:recover");
        MallOrder order = orderService.requireOrder(orderNo, session.storeId());
        StoreDeliveryRequest delivery = find(order.getOrderId(), deliveryRequestId);
        if (delivery == null) throw new ServiceException("交付请求不存在");
        dispatch(deliveryRequestId, order.getOrderId(), "MANUAL_RECOVERY");
        return response(orderService.requireOrder(orderNo, session.storeId()), find(order.getOrderId(), deliveryRequestId));
    }

    /** SnailJob 按原 deliveryRequestId 查单，不创建新的用信或渠道请求。 */
    public int recoverPending(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        List<StoreDeliveryRequest> pending = deliveryMapper.selectList(QueryBuilder.lambda(StoreDeliveryRequest.class)
            .in(true, StoreDeliveryRequest::getCurrentStatus, "ACCEPTED", "PROCESSING")
            .orderByAsc(StoreDeliveryRequest::getDeliveryId).build().last("limit " + limit));
        int completed = 0;
        for (StoreDeliveryRequest delivery : pending) {
            try {
                dispatch(delivery.getDeliveryRequestId(), delivery.getOrderId(), "SNAIL_JOB_RECOVERY");
                StoreDeliveryRequest current = deliveryMapper.selectById(delivery.getDeliveryId());
                if (current != null && ("SUCCESS".equals(current.getCurrentStatus())
                    || "FAILED".equals(current.getCurrentStatus()))) completed++;
            } catch (RuntimeException exception) {
                log.warn("门店交付补偿暂未成功,deliveryRequestId={},error={}",
                    delivery.getDeliveryRequestId(), exception.getClass().getSimpleName());
            }
        }
        return completed;
    }

    private void registerAfterCommit(String deliveryRequestId, Long orderId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchSafely(deliveryRequestId, orderId);
                }
            });
        } else {
            dispatchSafely(deliveryRequestId, orderId);
        }
    }

    private void dispatchSafely(String deliveryRequestId, Long orderId) {
        try {
            inNewTransaction(() -> dispatch(deliveryRequestId, orderId, "AFTER_COMMIT"));
        } catch (RuntimeException exception) {
            log.warn("交付事务已提交,外部结果等待原请求恢复,deliveryRequestId={},error={}",
                deliveryRequestId, exception.getClass().getSimpleName());
        }
    }

    private void dispatch(String deliveryRequestId, Long orderId, String recoveryReason) {
        StoreDeliveryRequest delivery = deliveryMapper.selectOne(QueryBuilder.lambda(StoreDeliveryRequest.class)
            .eq(true, StoreDeliveryRequest::getOrderId, orderId)
            .eq(true, StoreDeliveryRequest::getDeliveryRequestId, deliveryRequestId).build());
        if (delivery == null || "SUCCESS".equals(delivery.getCurrentStatus())
            || "FAILED".equals(delivery.getCurrentStatus())) return;
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null) return;
        inNewTransaction(() -> {
            delivery.setCurrentStatus("PROCESSING");
            delivery.setRecoveryReason(recoveryReason);
            deliveryMapper.updateById(delivery);
        });
        try {
            // FOAL 订单必须先取得确定交车事实，之后才能触发同一 credit 用信请求。
            boolean channelConfirmed = dispatchChannel(order, delivery, recoveryReason);
            if (!channelConfirmed) {
                inNewTransaction(() -> {
                    delivery.setCurrentStatus("FAILED");
                    delivery.setRecoveryReason(recoveryReason);
                    deliveryMapper.updateById(delivery);
                    updateOutbox(delivery, "FAILED");
                    auditService.record(new StoreSession(delivery.getEmployeeId(), delivery.getStoreId(), null),
                        orderId, deliveryRequestId, "DELIVERY_FAILED", delivery.getEvidenceVersion(),
                        delivery.getBeforeStatus(), "FAILED", recoveryReason,
                        "channel returned final rejection before credit");
                });
                return;
            }
            order = orderMapper.selectById(orderId);
            if (order != null && isFullAssisted(order)) {
                if (OrderStatusEnum.UNPAID.getCode().equals(order.getStatus())
                    || OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())) {
                    orderMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<MallOrder>lambdaUpdate()
                        .set(MallOrder::getStatus, OrderStatusEnum.COMPLETED.getCode())
                        .set(MallOrder::getFinishTime, MallTime.now())
                        .set(MallOrder::getDeliverTime, order.getDeliverTime() != null
                            ? order.getDeliverTime() : MallTime.now())
                        .eq(MallOrder::getOrderId, orderId));
                }
            } else if (order != null && OrderStatusEnum.CREDIT_APPROVED.getCode().equals(order.getStatus())) {
                mallOrderService.deliver(orderId);
            } else if (order != null && OrderStatusEnum.DISBURSING.getCode().equals(order.getStatus())) {
                mallOrderService.reconcileLoan(orderId);
            }
            order = orderMapper.selectById(orderId);
            if (order == null) {
                throw new ServiceException("交付对应的门店订单不存在");
            }
            String next = status(order);
            MallOrder finalOrder = order;
            inNewTransaction(() -> {
                delivery.setCurrentStatus(next);
                delivery.setRecoveryReason("PROCESSING".equals(next) ? recoveryReason : null);
                deliveryMapper.updateById(delivery);
                updateOutbox(delivery, next);
                auditService.record(new StoreSession(delivery.getEmployeeId(), delivery.getStoreId(), null), orderId,
                    deliveryRequestId, "DELIVERY_RECOVER", delivery.getEvidenceVersion(), delivery.getBeforeStatus(),
                    next, recoveryReason, "same deliveryRequestId and loanRequestId");
                if (useFoal(finalOrder)
                    && ("PROCESSING".equals(next) || "SUCCESS".equals(next))) {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("orderNo", finalOrder.getOrderNo());
                    payload.put("deliveryRequestId", deliveryRequestId);
                    payload.put("evidenceVersion", delivery.getEvidenceVersion());
                    payload.put("vin", finalOrder.getVehicleVin());
                    payload.put("deliveryStatus", next);
                    foalOutboxService.enqueueVehicleDelivered(finalOrder.getOrderNo(), deliveryRequestId, payload);
                }
            });
        } catch (RuntimeException exception) {
            inNewTransaction(() -> {
                delivery.setCurrentStatus("PROCESSING");
                delivery.setRecoveryReason("REMOTE_RESULT_UNKNOWN");
                deliveryMapper.updateById(delivery);
                updateOutbox(delivery, "PROCESSING");
            });
            throw exception;
        }
    }

    private boolean dispatchChannel(MallOrder order, StoreDeliveryRequest delivery, String recoveryReason) {
        if (!useFoal(order)) return true;
        StoreChannelAdapter adapter = channelAdapter("FOAL");
        StoreChannelResult result = "AFTER_COMMIT".equals(recoveryReason)
            ? adapter.confirmDelivery(order.getOrderNo(), delivery.getDeliveryRequestId())
            : adapter.queryDelivery(order.getOrderNo(), delivery.getDeliveryRequestId());
        if (result != null && "FAILED".equals(result.getStatus())) return false;
        if (result == null || StringUtils.isBlank(result.getStatus())
            || !java.util.Set.of("SUCCESS", "DELIVERED", "NOT_REQUIRED").contains(result.getStatus())) {
            throw new ServiceException("渠道交付尚未取得确定成功结果");
        }
        return true;
    }

    private String status(MallOrder order) {
        if (OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())
            || OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())) return "SUCCESS";
        if (OrderStatusEnum.LOAN_REJECTED.getCode().equals(order.getStatus())
            || OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())
            || OrderStatusEnum.CREDIT_REJECTED.getCode().equals(order.getStatus())) return "FAILED";
        return "PROCESSING";
    }

    private void updateOutbox(StoreDeliveryRequest delivery, String status) {
        StoreOutbox outbox = outboxMapper.selectOne(QueryBuilder.lambda(StoreOutbox.class)
            .eq(true, StoreOutbox::getEventId, "STORE_DELIVERY:" + delivery.getDeliveryRequestId()).build());
        if (outbox == null) return;
        outbox.setAttempts(outbox.getAttempts() + 1);
        outbox.setStatus("PROCESSING".equals(status) ? "PENDING"
            : "SUCCESS".equals(status) ? "DONE" : "FAILED");
        outbox.setNextRetryAt(MallTime.now().plusMinutes(1));
        outboxMapper.updateById(outbox);
    }

    private boolean useFoal(MallOrder order) {
        if (order == null) return false;
        if ("FOAL".equals(order.getSource())) return true;
        return "STORE_ASSISTED".equals(order.getSource())
            && properties != null && "FOAL".equalsIgnoreCase(properties.getEmployeeChannel());
    }

    private boolean isFullAssisted(MallOrder order) {
        return order != null && "STORE_ASSISTED".equals(order.getSource())
            && com.folypay.mall.enums.PayTypeEnum.FULL.getCode().equals(order.getPayType());
    }

    private StoreChannelAdapter channelAdapter(String channel) {
        return channelAdapters.stream().filter(item -> channel.equals(item.channel()))
            .findFirst().orElseThrow(() -> new ServiceException("FOAL渠道适配未启用"));
    }

    /** afterCommit 仍绑定已完成事务的连接，新增本地状态必须在独立事务提交。 */
    private void inNewTransaction(Runnable action) {
        if (transactionManager == null) {
            action.run();
            return;
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.executeWithoutResult(status -> action.run());
    }

    private StoreDeliveryRequest find(Long orderId, String deliveryRequestId) {
        return deliveryMapper.selectOne(QueryBuilder.lambda(StoreDeliveryRequest.class)
            .eq(true, StoreDeliveryRequest::getOrderId, orderId)
            .eq(true, StoreDeliveryRequest::getDeliveryRequestId, deliveryRequestId).build());
    }

    private StoreWorkbenchModels.DeliveryResponse response(MallOrder order, StoreDeliveryRequest delivery) {
        StoreWorkbenchModels.DeliveryResponse response = new StoreWorkbenchModels.DeliveryResponse();
        response.setOrderNo(order.getOrderNo());
        response.setDeliveryRequestId(delivery.getDeliveryRequestId());
        response.setStatus("SUCCESS".equals(delivery.getCurrentStatus()) ? "SUCCESS" : delivery.getCurrentStatus());
        response.setLoanRequestId(delivery.getLoanRequestId());
        response.setBillNo(order.getBillNo());
        response.setEvidenceVersion(delivery.getEvidenceVersion());
        response.setRecoveryReason(delivery.getRecoveryReason());
        return response;
    }
}
