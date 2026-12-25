package com.folypay.mall.store.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderMapper;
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

import java.util.ArrayList;
import java.util.List;

/** 代客下单、门店工作列表和只前进时间线。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class StoreOrderService {
    private final StoreAccessService accessService;
    private final StoreOrderRequestMapper orderRequestMapper;
    private final MallOrderMapper orderMapper;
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
            return summary(requireOrder(existing.getOrderId(), session.storeId()));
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
        return summary(order);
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
        return orders.stream().map(this::summary).toList();
    }

    public StoreWorkbenchModels.OrderSummary getOrder(String orderNo) {
        StoreSession session = accessService.require("store:order:list");
        MallOrder order = requireOrder(orderNo, session.storeId());
        mallOrderService.reconcileSettlement(order);
        return summary(order);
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

    /** 时间线完全由服务端当前事实重建，旧流水不能把有效状态倒退。 */
    public StoreWorkbenchModels.TimelineResponse timeline(String orderNo) {
        StoreSession session = accessService.require("store:order:list");
        MallOrder order = requireOrder(orderNo, session.storeId());
        mallOrderService.reconcileSettlement(order);
        int rank = statusRank(order.getStatus());
        List<StoreWorkbenchModels.TimelineEntry> entries = new ArrayList<>();
        entries.add(entry(OrderStatusEnum.PENDING_CREDIT, 10, rank, order.getCreateTime()));
        entries.add(entry(OrderStatusEnum.CREDIT_APPROVED, 20, rank, null));
        entries.add(entry(OrderStatusEnum.DISBURSING, 30, rank, order.getDeliverTime()));
        entries.add(entry(OrderStatusEnum.REPAYING, 40, rank, order.getRepayStartTime()));
        if (rank >= 50) {
            entries.add(entry(OrderStatusEnum.COMPLETED, 50, rank, order.getFinishTime()));
        }
        StoreWorkbenchModels.TimelineResponse response = new StoreWorkbenchModels.TimelineResponse();
        response.setOrderNo(order.getOrderNo());
        response.setCurrentStatus(order.getStatus());
        response.setCurrentRank(rank);
        response.setEntries(entries);
        return response;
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

    private StoreWorkbenchModels.OrderSummary summary(MallOrder order) {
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
        result.setLoanRequestId(order.getLoanRequestId());
        result.setBillNo(order.getBillNo());
        result.setCreateTime(order.getCreateTime());
        return result;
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

    private StoreWorkbenchModels.TimelineEntry entry(OrderStatusEnum status, int entryRank, int currentRank,
                                                      java.time.LocalDateTime occurredAt) {
        StoreWorkbenchModels.TimelineEntry entry = new StoreWorkbenchModels.TimelineEntry();
        entry.setCode(status.getCode());
        entry.setLabel(status.getLabel());
        entry.setRank(entryRank);
        entry.setReached(entryRank <= currentRank);
        entry.setOccurredAt(entryRank <= currentRank ? occurredAt : null);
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
