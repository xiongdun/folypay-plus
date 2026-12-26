package com.folypay.mall.store.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallCollectionOrder;
import com.folypay.mall.purchase.domain.MallOrderDelivery;
import com.folypay.mall.purchase.domain.MallPurchaseProcess;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.purchase.mapper.MallPurchaseProcessMapper;
import com.folypay.mall.service.impl.AppOrderServiceImpl;
import com.folypay.mall.store.domain.StoreOrderRequest;
import com.folypay.mall.store.mapper.StoreOrderRequestMapper;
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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 代客下单、门店工作列表和只前进时间线。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class StoreOrderService {
    private final StoreAccessService accessService;
    private final StoreOrderRequestMapper orderRequestMapper;
    private final MallOrderMapper orderMapper;
    private final MallPurchaseProcessMapper purchaseProcessMapper;
    private final MallOrderItemMapper orderItemMapper;
    private final MallCollectionOrderMapper collectionMapper;
    private final MallOrderDeliveryMapper deliveryMapper;
    private final com.folypay.mall.service.IMallOrderService mallOrderService;
    private final AppOrderServiceImpl appOrderService;
    private final StoreAuditService auditService;
    private final StoreWorkbenchProperties properties;
    private final List<StoreChannelAdapter> channelAdapters;
    @Autowired(required = false)
    private PlatformTransactionManager transactionManager;

    /** 同一门店请求号串行恢复首次订单，唯一约束作为跨实例最终防线。 */
    @Lock4j(keys = {"#request.requestId"})
    @Transactional(rollbackFor = Exception.class)
    public StoreWorkbenchModels.OrderSummary createOrder(StoreWorkbenchModels.OrderCreateRequest request) {
        StoreSession session = accessService.require("store:order:create");
        validateCreate(request);
        String payloadHash = DigestUtil.sha256Hex(String.join("|",
            String.valueOf(request.getGoodsId()), String.valueOf(request.getQuantity()),
            request.getCustomerName().trim(), request.getCustomerPhone().trim(),
            request.getDocumentType().trim(), request.getDocumentNumber().trim(),
            request.getDownPayment().stripTrailingZeros().toPlainString(),
            String.valueOf(request.getInstallmentTerm()), request.getVin().toUpperCase()));
        StoreOrderRequest existing = orderRequestMapper.selectOne(QueryBuilder.lambda(StoreOrderRequest.class)
            .eq(true, StoreOrderRequest::getStoreId, session.storeId())
            .eq(true, StoreOrderRequest::getRequestId, request.getRequestId()).build());
        if (existing != null) {
            if (!payloadHash.equals(existing.getPayloadHash())) {
                throw new ServiceException("相同下单请求号不能提交不同内容");
            }
            return summarize(List.of(requireOrder(existing.getOrderId(), session.storeId()))).getFirst();
        }
        if ("FOAL".equals(channel())) {
            channelAdapter("FOAL").validateOrderPrerequisites(request.getGoodsId(), session.storeId(),
                session.employeeId());
        }
        AppOrderCreateBo bo = new AppOrderCreateBo();
        bo.setStoreId(session.storeId());
        bo.setPayType(PayTypeEnum.INSTALLMENT.getCode());
        bo.setContactName(request.getCustomerName());
        bo.setContactPhone(request.getCustomerPhone());
        bo.setDocumentType(request.getDocumentType());
        bo.setDocumentNumber(request.getDocumentNumber());
        bo.setDownPayment(request.getDownPayment());
        bo.setInstallmentTerm(request.getInstallmentTerm());
        bo.setVin(request.getVin().toUpperCase());
        AppOrderCreateBo.Item item = new AppOrderCreateBo.Item();
        item.setGoodsId(request.getGoodsId());
        item.setQuantity(request.getQuantity());
        bo.setItems(List.of(item));
        Long orderId = appOrderService.createForStore(bo, session.employeeId(), request.getRequestId());

        StoreOrderRequest saved = new StoreOrderRequest();
        saved.setRequestPk(IdWorker.getId());
        saved.setRequestId(request.getRequestId());
        saved.setEmployeeId(session.employeeId());
        saved.setStoreId(session.storeId());
        saved.setOrderId(orderId);
        saved.setSource(channel());
        saved.setPayloadHash(payloadHash);
        saved.setCreateTime(MallTime.now());
        orderRequestMapper.insert(saved);
        MallOrder order = requireOrder(orderId, session.storeId());
        order.setSource(channel());
        orderMapper.updateById(order);
        if ("FOAL".equals(channel())) {
            channelAdapter("FOAL").prepareOrder(order.getOrderNo(), request.getRequestId());
        }
        auditService.record(session, orderId, request.getRequestId(), "ORDER_CREATE", null,
            null, order.getStatus(), null, "source=" + channel());
        registerChannelOrderAfterCommit(order.getOrderNo(), request.getRequestId());
        return summarize(List.of(order)).getFirst();
    }

    public List<StoreWorkbenchModels.OrderSummary> listOrders(String status, String orderNo, boolean pickupOnly,
                                                               String customer, java.time.LocalDateTime beginTime,
                                                               java.time.LocalDateTime endTime) {
        StoreSession session = accessService.require("store:order:list");
        var query = QueryBuilder.lambda(MallOrder.class)
            .eq(true, MallOrder::getStoreId, session.storeId())
            .eqIfText(MallOrder::getStatus, status)
            .likeIfText(MallOrder::getOrderNo, orderNo)
            .eq(pickupOnly, MallOrder::getPayType, PayTypeEnum.INSTALLMENT.getCode())
            .in(pickupOnly, MallOrder::getStatus, OrderStatusEnum.CREDIT_APPROVED.getCode(),
                OrderStatusEnum.DISBURSING.getCode())
            .betweenIfPresent(MallOrder::getCreateTime, beginTime, endTime)
            .orderByDesc(MallOrder::getOrderId).build();
        if (StringUtils.isNotBlank(customer)) {
            query.and(wrapper -> wrapper.like(MallOrder::getContactPhone, customer)
                .or().like(MallOrder::getContactName, customer));
        }
        List<MallOrder> orders = orderMapper.selectList(query);
        orders.forEach(mallOrderService::reconcileSettlement);
        return summarize(orders);
    }

    public StoreWorkbenchModels.OrderSummary getOrder(String orderNo) {
        StoreSession session = accessService.require("store:order:list");
        MallOrder order = requireOrder(orderNo, session.storeId());
        mallOrderService.reconcileSettlement(order);
        return summarize(List.of(order)).getFirst();
    }

    public StoreWorkbenchModels.Overview overview() {
        StoreSession session = accessService.require("store:order:list");
        List<MallOrder> orders = orderMapper.selectList(QueryBuilder.lambda(MallOrder.class)
            .eq(true, MallOrder::getStoreId, session.storeId()).build());
        StoreWorkbenchModels.Overview result = new StoreWorkbenchModels.Overview();
        result.setTotalOrders(orders.size());
        result.setPendingCredit(count(orders, OrderStatusEnum.PENDING_CREDIT.getCode()));
        result.setReadyToDeliver(count(orders, OrderStatusEnum.CREDIT_APPROVED.getCode()));
        result.setDisbursing(count(orders, OrderStatusEnum.DISBURSING.getCode()));
        result.setRepaying(count(orders, OrderStatusEnum.REPAYING.getCode()));
        return result;
    }

    /** 时间线完全由服务端当前事实重建，只输出已发生或当前真实待办节点，旧流水不能把有效状态倒退。 */
    public StoreWorkbenchModels.TimelineResponse timeline(String orderNo) {
        StoreSession session = accessService.require("store:order:list");
        MallOrder order = requireOrder(orderNo, session.storeId());
        mallOrderService.reconcileSettlement(order);
        MallPurchaseProcess process = order.getPurchaseProcessId() == null ? null
            : purchaseProcessMapper.selectById(order.getPurchaseProcessId());
        if (order.getPurchaseProcessId() != null) {
            return PayTypeEnum.FULL.getCode().equals(order.getPayType())
                ? flowFullTimeline(order, process) : installmentTimeline(order, process);
        }
        return PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            ? installmentTimeline(order, null) : directOrderTimeline(order);
    }

    private StoreWorkbenchModels.TimelineResponse directOrderTimeline(MallOrder order) {
        List<StoreWorkbenchModels.TimelineEntry> entries = new ArrayList<>();
        entries.add(timelineEntry("PENDING_PAYMENT", "待付款", 10, order.getCreateTime()));
        String currentStep = "PENDING_PAYMENT";
        int currentRank = 10;
        if (OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())) {
            entries.add(timelineEntry("COMPLETED", OrderStatusEnum.COMPLETED.getLabel(), 50, order.getFinishTime()));
            currentStep = "COMPLETED";
            currentRank = 50;
        } else if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            entries.add(timelineEntry("CANCELLED", OrderStatusEnum.CANCELLED.getLabel(), 50,
                order.getCancelTime() != null ? order.getCancelTime() : order.getUpdateTime()));
            currentStep = "CANCELLED";
            currentRank = 50;
        }
        return timelineResponse(order, currentStep, currentRank, entries);
    }

    private StoreWorkbenchModels.TimelineResponse flowFullTimeline(MallOrder order, MallPurchaseProcess process) {
        List<StoreWorkbenchModels.TimelineEntry> entries = new ArrayList<>();
        if (process != null && (process.getVisitId() != null || process.getArrivedAt() != null)) {
            entries.add(timelineEntry("VISITED", "已核验到店", 10, process.getArrivedAt()));
        }
        entries.add(timelineEntry("CREATED", "已建单", 20, order.getCreateTime()));
        List<MallCollectionOrder> collections = collectionMapper.selectList(QueryBuilder.lambda(MallCollectionOrder.class)
            .eq(true, MallCollectionOrder::getOrderId, order.getOrderId())
            .orderByDesc(MallCollectionOrder::getCollectionId).build());
        MallCollectionOrder success = collections.stream()
            .filter(item -> "SUCCESS".equals(item.getStatus())).findFirst().orElse(null);
        MallCollectionOrder pending = collections.stream()
            .filter(item -> "WAIT_CONFIRM".equals(item.getStatus())).findFirst().orElse(null);
        if (success != null) {
            LocalDateTime at = success.getConfirmedAt() != null ? success.getConfirmedAt() : success.getPaidAt();
            entries.add(timelineEntry("PAID", "已收款，待交付", 30, at));
        } else if (pending != null) {
            LocalDateTime at = pending.getRegisteredAt() != null ? pending.getRegisteredAt() : pending.getCreateTime();
            entries.add(timelineEntry("COLLECTION_PENDING", "收款待客户确认", 30, at));
        }
        List<MallOrderDelivery> deliveries = deliveryMapper.selectList(QueryBuilder.lambda(MallOrderDelivery.class)
            .eq(true, MallOrderDelivery::getOrderId, order.getOrderId())
            .orderByDesc(MallOrderDelivery::getDeliveryId).build());
        MallOrderDelivery confirmed = deliveries.stream()
            .filter(item -> "CONFIRMED".equals(item.getStatus())).findFirst().orElse(null);
        MallOrderDelivery pendingDelivery = deliveries.stream()
            .filter(item -> "WAIT_CUSTOMER_CONFIRM".equals(item.getStatus())).findFirst().orElse(null);
        if (confirmed != null) {
            LocalDateTime at = confirmed.getConfirmedAt() != null ? confirmed.getConfirmedAt() : confirmed.getRegisteredAt();
            entries.add(timelineEntry("DELIVERY_CONFIRMED", "交付已确认", 40, at));
        } else if (pendingDelivery != null) {
            entries.add(timelineEntry("DELIVERY_PENDING", "交付待客户确认", 40, pendingDelivery.getRegisteredAt()));
        }
        String currentStep;
        int currentRank;
        if (OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())
            || (process != null && "WON".equals(process.getLifecycleStatus()))) {
            LocalDateTime at = order.getFinishTime() != null ? order.getFinishTime()
                : confirmed != null && confirmed.getConfirmedAt() != null ? confirmed.getConfirmedAt() : null;
            entries.add(timelineEntry("COMPLETED", OrderStatusEnum.COMPLETED.getLabel(), 50, at));
            currentStep = "COMPLETED";
            currentRank = 50;
        } else if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            entries.add(timelineEntry("CANCELLED", OrderStatusEnum.CANCELLED.getLabel(), 60,
                order.getCancelTime() != null ? order.getCancelTime() : order.getUpdateTime()));
            currentStep = "CANCELLED";
            currentRank = 60;
        } else if (process != null && ("EXCEPTION".equals(process.getCurrentStage())
            || StringUtils.isNotBlank(process.getExceptionCode()))) {
            entries.add(timelineEntry("EXCEPTION", "异常待处理", 60, order.getUpdateTime()));
            currentStep = "EXCEPTION";
            currentRank = 60;
        } else if (pendingDelivery != null) {
            currentStep = "DELIVERY_PENDING";
            currentRank = 40;
        } else if (confirmed != null) {
            currentStep = "DELIVERY_CONFIRMED";
            currentRank = 40;
        } else if (success != null) {
            currentStep = "PAID";
            currentRank = 30;
        } else if (pending != null) {
            currentStep = "COLLECTION_PENDING";
            currentRank = 30;
        } else {
            entries.add(timelineEntry("PENDING_PAYMENT", "待付款或待登记收款", 30, order.getCreateTime()));
            currentStep = "PENDING_PAYMENT";
            currentRank = 30;
        }
        return timelineResponse(order, currentStep, currentRank, entries);
    }

    private StoreWorkbenchModels.TimelineResponse installmentTimeline(MallOrder order, MallPurchaseProcess process) {
        int rank = statusRank(order.getStatus());
        List<StoreWorkbenchModels.TimelineEntry> entries = new ArrayList<>();
        entries.add(timelineEntry(OrderStatusEnum.PENDING_CREDIT.getCode(),
            OrderStatusEnum.PENDING_CREDIT.getLabel(), 10, order.getCreateTime()));
        if (rank >= 20) {
            entries.add(timelineEntry(OrderStatusEnum.CREDIT_APPROVED.getCode(),
                OrderStatusEnum.CREDIT_APPROVED.getLabel(), 20, null));
        }
        if (rank >= 30) {
            entries.add(timelineEntry(OrderStatusEnum.DISBURSING.getCode(),
                OrderStatusEnum.DISBURSING.getLabel(), 30, order.getDeliverTime()));
        }
        if (rank >= 40) {
            entries.add(timelineEntry(OrderStatusEnum.REPAYING.getCode(),
                OrderStatusEnum.REPAYING.getLabel(), 40, order.getRepayStartTime()));
        }
        if (rank >= 50) {
            entries.add(timelineEntry(OrderStatusEnum.COMPLETED.getCode(),
                OrderStatusEnum.COMPLETED.getLabel(), 50, order.getFinishTime()));
        }
        String currentStep = legacyStep(order.getStatus());
        int currentRank = entries.getLast().getRank();
        if (OrderStatusEnum.CREDIT_REJECTED.getCode().equals(order.getStatus())) {
            entries.add(timelineEntry(OrderStatusEnum.CREDIT_REJECTED.getCode(),
                OrderStatusEnum.CREDIT_REJECTED.getLabel(), 20, order.getUpdateTime()));
            currentStep = "REJECTED";
            currentRank = 20;
        } else if (OrderStatusEnum.LOAN_REJECTED.getCode().equals(order.getStatus())) {
            entries.add(timelineEntry(OrderStatusEnum.LOAN_REJECTED.getCode(),
                OrderStatusEnum.LOAN_REJECTED.getLabel(), 35, order.getDeliverTime()));
            currentStep = process != null && ("EXCEPTION".equals(process.getCurrentStage())
                || StringUtils.isNotBlank(process.getExceptionCode())) ? "EXCEPTION" : "REJECTED";
            currentRank = 35;
        } else if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            entries.add(timelineEntry(OrderStatusEnum.CANCELLED.getCode(), OrderStatusEnum.CANCELLED.getLabel(),
                50, order.getCancelTime() != null ? order.getCancelTime() : order.getUpdateTime()));
            currentStep = "CANCELLED";
            currentRank = 50;
        } else if (process != null && ("EXCEPTION".equals(process.getCurrentStage())
            || StringUtils.isNotBlank(process.getExceptionCode()))) {
            entries.add(timelineEntry("EXCEPTION", "异常待处理", 45, order.getUpdateTime()));
            currentStep = "EXCEPTION";
            currentRank = 45;
        }
        return timelineResponse(order, currentStep, currentRank, entries);
    }

    private StoreWorkbenchModels.TimelineResponse timelineResponse(MallOrder order, String currentStep, int currentRank,
                                                                  List<StoreWorkbenchModels.TimelineEntry> entries) {
        StoreWorkbenchModels.TimelineResponse response = new StoreWorkbenchModels.TimelineResponse();
        response.setOrderNo(order.getOrderNo());
        response.setCurrentStatus(order.getStatus());
        response.setCurrentStep(currentStep);
        response.setCurrentRank(currentRank);
        response.setEntries(entries);
        return response;
    }

    private String legacyStep(String status) {
        if (OrderStatusEnum.PENDING_CREDIT.getCode().equals(status)) return "CREATED";
        if (OrderStatusEnum.CREDIT_APPROVED.getCode().equals(status)) return "READY";
        if (OrderStatusEnum.DISBURSING.getCode().equals(status)) return "DISBURSEMENT";
        if (OrderStatusEnum.REPAYING.getCode().equals(status)) return "REPAYMENT";
        if (OrderStatusEnum.COMPLETED.getCode().equals(status)) return "COMPLETED";
        if (OrderStatusEnum.CREDIT_REJECTED.getCode().equals(status)
            || OrderStatusEnum.LOAN_REJECTED.getCode().equals(status)) return "REJECTED";
        if (OrderStatusEnum.CANCELLED.getCode().equals(status)) return "CANCELLED";
        return "UNKNOWN";
    }

    public MallOrder requireOrder(Long orderId, Long storeId) {
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null || !storeId.equals(order.getStoreId())) {
            throw new ServiceException("订单不存在");
        }
        return order;
    }

    public MallOrder requireOrder(String orderNo, Long storeId) {
        MallOrder order = orderMapper.selectOne(QueryBuilder.lambda(MallOrder.class)
            .eq(true, MallOrder::getOrderNo, orderNo).build());
        if (order == null || !storeId.equals(order.getStoreId())) {
            throw new ServiceException("订单不存在");
        }
        return order;
    }

    private List<StoreWorkbenchModels.OrderSummary> summarize(List<MallOrder> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        Map<Long, String> processNos = loadProcessNos(orders);
        Map<Long, List<MallOrderItem>> items = loadOrderItems(orders);
        List<StoreWorkbenchModels.OrderSummary> result = new ArrayList<>();
        for (MallOrder order : orders) {
            result.add(summary(order, processNos.get(order.getPurchaseProcessId()),
                items.getOrDefault(order.getOrderId(), List.of())));
        }
        return result;
    }

    private Map<Long, String> loadProcessNos(List<MallOrder> orders) {
        List<Long> processIds = orders.stream().map(MallOrder::getPurchaseProcessId)
            .filter(Objects::nonNull).distinct().toList();
        Map<Long, String> result = new HashMap<>();
        if (processIds.isEmpty()) {
            return result;
        }
        for (MallPurchaseProcess process : purchaseProcessMapper.selectList(
            QueryBuilder.lambda(MallPurchaseProcess.class)
                .in(true, MallPurchaseProcess::getProcessId, processIds).build())) {
            if (process.getProcessId() != null && StringUtils.isNotBlank(process.getProcessNo())) {
                result.put(process.getProcessId(), process.getProcessNo());
            }
        }
        return result;
    }

    private Map<Long, List<MallOrderItem>> loadOrderItems(List<MallOrder> orders) {
        List<Long> orderIds = orders.stream().map(MallOrder::getOrderId)
            .filter(Objects::nonNull).distinct().toList();
        Map<Long, List<MallOrderItem>> result = new HashMap<>();
        if (orderIds.isEmpty()) {
            return result;
        }
        for (MallOrderItem item : orderItemMapper.selectList(QueryBuilder.lambda(MallOrderItem.class)
            .in(true, MallOrderItem::getOrderId, orderIds).build())) {
            if (item.getOrderId() != null) {
                result.computeIfAbsent(item.getOrderId(), key -> new ArrayList<>()).add(item);
            }
        }
        return result;
    }

    private StoreWorkbenchModels.OrderSummary summary(MallOrder order, String processNo, List<MallOrderItem> items) {
        StoreWorkbenchModels.OrderSummary result = new StoreWorkbenchModels.OrderSummary();
        result.setOrderId(order.getOrderId());
        result.setOrderNo(order.getOrderNo());
        result.setStatus(order.getStatus());
        result.setCustomerName(maskName(order.getContactName()));
        result.setCustomerPhone(maskPhone(order.getContactPhone()));
        result.setStoreId(order.getStoreId());
        result.setEmployeeId(order.getEmployeeId());
        result.setSource(order.getSource());
        result.setVin(maskVin(order.getVehicleVin()));
        result.setPurchaseProcessId(order.getPurchaseProcessId());
        result.setProcessNo(processNo);
        result.setPayType(order.getPayType());
        if (!items.isEmpty()) {
            result.setGoodsNameZh(joinGoodsNames(items, MallOrderItem::getGoodsNameZh));
            result.setGoodsNameEs(joinGoodsNames(items, MallOrderItem::getGoodsNameEs));
            result.setGoodsNameEn(joinGoodsNames(items, MallOrderItem::getGoodsNameEn));
            result.setGoodsQuantity(items.stream().filter(item -> item.getQuantity() != null)
                .mapToInt(MallOrderItem::getQuantity).sum());
        }
        result.setLoanRequestId(order.getLoanRequestId());
        result.setBillNo(order.getBillNo());
        result.setCreateTime(order.getCreateTime());
        return result;
    }

    private String joinGoodsNames(List<MallOrderItem> items, Function<MallOrderItem, String> getter) {
        String names = items.stream().map(getter).filter(StringUtils::isNotBlank).distinct()
            .collect(Collectors.joining(", "));
        return StringUtils.isBlank(names) ? null : names;
    }

    private String channel() {
        return "FOAL".equalsIgnoreCase(properties.getEmployeeChannel()) ? "FOAL" : "STORE_PC";
    }

    private void registerChannelOrderAfterCommit(String orderNo, String requestId) {
        if (!"FOAL".equals(channel())) return;
        Runnable dispatch = () -> {
            inNewTransaction(() -> {
                try {
                    channelAdapter("FOAL").createOrder(orderNo, requestId);
                } catch (RuntimeException exception) {
                    log.warn("门店订单已提交,FOAL建单等待原请求恢复,orderNo={},requestId={},error={}",
                        orderNo, requestId, exception.getClass().getSimpleName());
                }
            });
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.run();
                }
            });
        } else {
            dispatch.run();
        }
    }

    private void validateCreate(StoreWorkbenchModels.OrderCreateRequest request) {
        if (request == null || StringUtils.isBlank(request.getRequestId()) || request.getGoodsId() == null
            || request.getRequestId().length() > 64
            || request.getQuantity() == null || request.getQuantity() <= 0
            || StringUtils.isBlank(request.getCustomerName()) || StringUtils.isBlank(request.getCustomerPhone())
            || StringUtils.isBlank(request.getDocumentType()) || StringUtils.isBlank(request.getDocumentNumber())
            || request.getDownPayment() == null || request.getInstallmentTerm() == null
            || request.getVin() == null || !request.getVin().toUpperCase().matches("[A-HJ-NPR-Z0-9]{17}")) {
            throw new ServiceException("代客下单要素不完整或VIN不是有效17位编码");
        }
    }

    private StoreChannelAdapter channelAdapter(String channel) {
        return channelAdapters.stream().filter(item -> channel.equals(item.channel()))
            .findFirst().orElseThrow(() -> new ServiceException("FOAL渠道适配未启用"));
    }

    private void inNewTransaction(Runnable action) {
        if (transactionManager == null) {
            action.run();
            return;
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.executeWithoutResult(status -> action.run());
    }

    private long count(List<MallOrder> orders, String status) {
        return orders.stream().filter(order -> status.equals(order.getStatus())).count();
    }

    private int statusRank(String status) {
        if (OrderStatusEnum.COMPLETED.getCode().equals(status)) return 50;
        if (OrderStatusEnum.REPAYING.getCode().equals(status)) return 40;
        if (OrderStatusEnum.DISBURSING.getCode().equals(status)
            || OrderStatusEnum.LOAN_REJECTED.getCode().equals(status)) return 30;
        if (OrderStatusEnum.CREDIT_APPROVED.getCode().equals(status)) return 20;
        return 10;
    }

    private StoreWorkbenchModels.TimelineEntry timelineEntry(String code, String label, int rank,
                                                              LocalDateTime occurredAt) {
        StoreWorkbenchModels.TimelineEntry entry = new StoreWorkbenchModels.TimelineEntry();
        entry.setCode(code);
        entry.setLabel(label);
        entry.setRank(rank);
        entry.setReached(true);
        entry.setOccurredAt(occurredAt);
        return entry;
    }

    private String maskPhone(String value) {
        if (value == null || value.length() < 7) return "***";
        return value.substring(0, 3) + "****" + value.substring(value.length() - 2);
    }

    private String maskVin(String value) {
        if (value == null || value.length() < 6) return "***";
        return value.substring(0, 3) + "***********" + value.substring(value.length() - 3);
    }

    private String maskName(String value) {
        if (StringUtils.isBlank(value)) return "*";
        return value.substring(0, 1) + "*";
    }
}
