package com.folypay.mall.store.service;

import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.http.HttpStatus;
import com.baomidou.lock.LockInfo;
import com.baomidou.lock.LockTemplate;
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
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
    @Autowired(required = false)
    private com.folypay.mall.credit.MallCreditService mallCreditService;
    @Autowired(required = false)
    private com.folypay.mall.mapper.MallGoodsMapper goodsMapper;
    @Autowired(required = false)
    private LockTemplate lockTemplate;

    private static final List<String> TERMINAL_ASSISTED_STATUSES = List.of(
        OrderStatusEnum.COMPLETED.getCode(), OrderStatusEnum.CANCELLED.getCode(),
        OrderStatusEnum.CREDIT_REJECTED.getCode(), OrderStatusEnum.LOAN_REJECTED.getCode());

    /** 同一门店请求号串行恢复首次订单，唯一约束作为跨实例最终防线。 */
    @Lock4j(keys = {"#request.requestId"})
    public StoreWorkbenchModels.OrderSummary createOrder(StoreWorkbenchModels.OrderCreateRequest request) {
        StoreSession session = accessService.require("store:order:create");
        if (properties.isAssistedOrderEnabled() && isLightweightAssistedRequest(request)) {
            return createAssistedOrder(request, session);
        }
        return inTransaction(() -> createLegacyOrder(request, session));
    }

    private StoreWorkbenchModels.OrderSummary createLegacyOrder(StoreWorkbenchModels.OrderCreateRequest request,
                                                                 StoreSession session) {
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

    private boolean isLightweightAssistedRequest(StoreWorkbenchModels.OrderCreateRequest request) {
        return request != null && StringUtils.isBlank(request.getCustomerName())
            && StringUtils.isBlank(request.getDocumentType()) && StringUtils.isBlank(request.getDocumentNumber())
            && StringUtils.isBlank(request.getVin()) && request.getDownPayment() == null
            && request.getInstallmentTerm() == null;
    }

    private StoreWorkbenchModels.OrderSummary createAssistedOrder(StoreWorkbenchModels.OrderCreateRequest request,
                                                                  StoreSession session) {
        if (request == null || StringUtils.isBlank(request.getRequestId()) || request.getRequestId().length() > 64
            || request.getGoodsId() == null) {
            throw new ServiceException("代客下单请求号与车型不能为空");
        }
        if (request.getQuantity() != null && request.getQuantity() != 1) {
            throw new ServiceException("代客下单仅支持单台车辆且数量为1");
        }
        if (StringUtils.isBlank(request.getCustomerPhone()) || StringUtils.isBlank(request.getCustomerPhoneConfirm())
            || !request.getCustomerPhone().trim().equals(request.getCustomerPhoneConfirm().trim())) {
            throw new ServiceException("两次输入的客户手机号必须一致");
        }
        StorePhoneNormalizer.PhoneIdentity phone = StorePhoneNormalizer.normalize(request.getCustomerPhone());
        String payType = StringUtils.blankToDefault(request.getPayType(), PayTypeEnum.INSTALLMENT.getCode())
            .trim().toUpperCase();
        if (!PayTypeEnum.INSTALLMENT.getCode().equals(payType) && !PayTypeEnum.FULL.getCode().equals(payType)) {
            throw new ServiceException("代客下单仅支持全款或分期支付");
        }
        boolean installment = PayTypeEnum.INSTALLMENT.getCode().equals(payType);
        String payloadHash = DigestUtil.sha256Hex(String.join("|", "ASSISTED",
            String.valueOf(request.getGoodsId()), "1", phone.hash(), payType));
        return withPhoneLock(phone.hash(), () -> inTransaction(() ->
            createAssistedOrderLocked(request, session, phone, payType, installment, payloadHash)));
    }

    private StoreWorkbenchModels.OrderSummary createAssistedOrderLocked(
        StoreWorkbenchModels.OrderCreateRequest request, StoreSession session,
        StorePhoneNormalizer.PhoneIdentity phone, String payType, boolean installment, String payloadHash) {
        StoreOrderRequest existing = orderRequestMapper.selectOne(QueryBuilder.lambda(StoreOrderRequest.class)
            .eq(true, StoreOrderRequest::getStoreId, session.storeId())
            .eq(true, StoreOrderRequest::getRequestId, request.getRequestId()).build());
        if (existing != null) {
            if (!payloadHash.equals(existing.getPayloadHash())) {
                throw new ServiceException("相同下单请求号不能提交不同内容");
            }
            return summarize(List.of(requireOrder(existing.getOrderId(), session.storeId()))).getFirst();
        }
        Long inFlight = orderMapper.selectCount(com.baomidou.mybatisplus.core.toolkit.Wrappers
            .<MallOrder>lambdaQuery()
            .eq(MallOrder::getSource, "STORE_ASSISTED")
            .eq(MallOrder::getContactPhoneHash, phone.hash())
            .notIn(MallOrder::getStatus, TERMINAL_ASSISTED_STATUSES));
        if (inFlight != null && inFlight > 0) {
            throw new ServiceException("该手机号已有在途代客订单，请先完成或取消后再下单");
        }
        if ("FOAL".equals(channel())) {
            channelAdapter("FOAL").validateOrderPrerequisites(request.getGoodsId(), session.storeId(),
                session.employeeId());
        }
        AppOrderCreateBo bo = new AppOrderCreateBo();
        bo.setStoreId(session.storeId());
        bo.setPayType(payType);
        bo.setContactPhone(request.getCustomerPhone().trim());
        bo.setContactName("");
        bo.setCollectionSource("OFFLINE");
        AppOrderCreateBo.Item item = new AppOrderCreateBo.Item();
        item.setGoodsId(request.getGoodsId());
        item.setQuantity(1);
        bo.setItems(List.of(item));
        Long orderId = appOrderService.createAssistedForStore(bo, session.employeeId(), request.getRequestId(),
            installment);
        StoreOrderRequest saved = new StoreOrderRequest();
        saved.setRequestPk(IdWorker.getId());
        saved.setRequestId(request.getRequestId());
        saved.setEmployeeId(session.employeeId());
        saved.setStoreId(session.storeId());
        saved.setOrderId(orderId);
        saved.setSource("STORE_ASSISTED");
        saved.setPayloadHash(payloadHash);
        saved.setCreateTime(MallTime.now());
        orderRequestMapper.insert(saved);
        MallOrder order = requireOrder(orderId, session.storeId());
        auditService.record(session, orderId, request.getRequestId(), "ORDER_CREATE", null,
            null, order.getStatus(), null, "source=STORE_ASSISTED,payType=" + payType);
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
            .betweenIfPresent(MallOrder::getCreateTime, beginTime, endTime)
            .orderByDesc(MallOrder::getOrderId).build();
        if (pickupOnly) {
            query.and(wrapper -> wrapper
                .and(installment -> installment
                    .eq(MallOrder::getPayType, PayTypeEnum.INSTALLMENT.getCode())
                    .in(MallOrder::getStatus, OrderStatusEnum.CREDIT_APPROVED.getCode(),
                        OrderStatusEnum.DISBURSING.getCode()))
                .or(full -> full
                    .eq(MallOrder::getSource, "STORE_ASSISTED")
                    .eq(MallOrder::getPayType, PayTypeEnum.FULL.getCode())
                    .eq(MallOrder::getStatus, OrderStatusEnum.UNPAID.getCode())));
        }
        if (StringUtils.isNotBlank(customer)) {
            query.and(wrapper -> wrapper.like(MallOrder::getContactPhone, customer)
                .or().like(MallOrder::getContactName, customer));
        }
        List<MallOrder> orders = orderMapper.selectList(query);
        if (orders.stream().anyMatch(this::hasOutstandingLoan)) {
            orders.forEach(this::reconcileOutstandingLoan);
            orders = orderMapper.selectList(query);
        }
        orders.forEach(mallOrderService::reconcileSettlement);
        List<StoreWorkbenchModels.OrderSummary> result = summarize(orders);
        auditSensitiveViews(session, orders);
        return result;
    }

    public StoreWorkbenchModels.OrderSummary getOrder(String orderNo) {
        StoreSession session = accessService.require("store:order:list");
        MallOrder order = requireOrder(orderNo, session.storeId());
        order = reconcileOutstandingLoan(order);
        mallOrderService.reconcileSettlement(order);
        com.folypay.credit.api.domain.RemoteCreditGrantStateVo creditState = null;
        if ("STORE_ASSISTED".equals(order.getSource()) && mallCreditService != null
            && order.getUserId() != null) {
            try {
                creditState = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
                if (creditState != null) {
                    mallOrderService.syncVersionedCreditApproval(order, creditState);
                }
            } catch (RuntimeException exception) {
                log.warn("读取代客订单授信摘要失败,orderNo={},error={}", orderNo,
                    exception.getClass().getSimpleName());
            }
        }
        StoreWorkbenchModels.OrderSummary result = summarize(List.of(order)).getFirst();
        if (creditState != null) {
            result.setCurpLast4(creditState.getCurpLast4());
        }
        auditService.record(session, order.getOrderId(), null, "ORDER_VIEW_SENSITIVE", null,
            null, order.getStatus(), null, "view full customer contact");
        return result;
    }

    /** 待客户办理结果：订单摘要、办理链接与 Foly Pay 下载地址，不预填首付期数。 */
    public StoreWorkbenchModels.AssistedResultResponse assistedResult(String orderNo) {
        StoreWorkbenchModels.OrderSummary summary = getOrder(orderNo);
        StoreWorkbenchModels.AssistedResultResponse response = new StoreWorkbenchModels.AssistedResultResponse();
        response.setOrder(summary);
        String base = StringUtils.blankToDefault(properties.getClaimBaseUrl(), "").trim();
        if (!base.endsWith("/")) base = base + "/";
        response.setClaimUrl(base + orderNo);
        response.setAppDownloadUrl(properties.getAppDownloadUrl());
        return response;
    }

    public StoreWorkbenchModels.Overview overview() {
        StoreSession session = accessService.require("store:order:list");
        List<MallOrder> orders = orderMapper.selectList(QueryBuilder.lambda(MallOrder.class)
            .eq(true, MallOrder::getStoreId, session.storeId()).build());
        orders = orders.stream().map(this::reconcileOutstandingLoan).toList();
        StoreWorkbenchModels.Overview result = new StoreWorkbenchModels.Overview();
        result.setTotalOrders(orders.size());
        result.setPendingCredit(count(orders, OrderStatusEnum.PENDING_CREDIT.getCode()));
        result.setReadyToDeliver(count(orders, OrderStatusEnum.CREDIT_APPROVED.getCode()));
        result.setDisbursing(count(orders, OrderStatusEnum.DISBURSING.getCode()));
        result.setRepaying(count(orders, OrderStatusEnum.REPAYING.getCode()));
        java.time.ZoneId zone;
        try {
            zone = java.time.ZoneId.of(properties.getBusinessZoneId());
        } catch (RuntimeException exception) {
            zone = MallTime.BUSINESS_ZONE;
        }
        LocalDateTime now = LocalDateTime.now(zone);
        LocalDateTime todayStart = now.toLocalDate().atStartOfDay();
        LocalDateTime monthStart = now.toLocalDate().withDayOfMonth(1).atStartOfDay();
        List<MallOrder> assisted = orders.stream()
            .filter(order -> "STORE_ASSISTED".equals(order.getSource())).toList();
        result.setTodayAssistedOrders(assisted.stream().filter(order -> order.getCreateTime() != null
            && !order.getCreateTime().isBefore(todayStart) && order.getCreateTime().isBefore(todayStart.plusDays(1)))
            .count());
        result.setPendingCustomerAction(assisted.stream().filter(order ->
            OrderStatusEnum.PENDING_CREDIT.getCode().equals(order.getStatus())).count());
        result.setReadyForPickup(assisted.stream().filter(order ->
            OrderStatusEnum.CREDIT_APPROVED.getCode().equals(order.getStatus())
                || (PayTypeEnum.FULL.getCode().equals(order.getPayType())
                    && OrderStatusEnum.UNPAID.getCode().equals(order.getStatus()))).count());
        result.setDeliveredThisMonth(assisted.stream().filter(order -> {
            LocalDateTime deliveredAt = order.getDeliverTime() != null ? order.getDeliverTime() : order.getFinishTime();
            return deliveredAt != null && !deliveredAt.isBefore(monthStart) && deliveredAt.isBefore(monthStart.plusMonths(1));
        }).count());
        List<MallOrder> inProgress = assisted.stream()
            .filter(order -> !TERMINAL_ASSISTED_STATUSES.contains(order.getStatus())
                || OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus()))
            .sorted(java.util.Comparator.comparing(this::latestActivityTime,
                java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
            .limit(50).toList();
        result.setInProgressOrders(summarize(inProgress));
        auditSensitiveViews(session, inProgress);
        return result;
    }

    private LocalDateTime latestActivityTime(MallOrder order) {
        LocalDateTime latest = order.getUpdateTime() != null ? order.getUpdateTime() : order.getCreateTime();
        for (LocalDateTime candidate : new LocalDateTime[] {
            order.getDeliverTime(), order.getFinishTime(), order.getCancelTime() }) {
            if (candidate != null && (latest == null || candidate.isAfter(latest))) {
                latest = candidate;
            }
        }
        return latest;
    }

    /** 时间线完全由服务端当前事实重建，只输出已发生或当前真实待办节点，旧流水不能把有效状态倒退。 */
    public StoreWorkbenchModels.TimelineResponse timeline(String orderNo) {
        StoreSession session = accessService.require("store:order:list");
        MallOrder order = requireOrder(orderNo, session.storeId());
        order = reconcileOutstandingLoan(order);
        mallOrderService.reconcileSettlement(order);
        MallPurchaseProcess process = order.getPurchaseProcessId() == null ? null
            : purchaseProcessMapper.selectById(order.getPurchaseProcessId());
        if ("STORE_ASSISTED".equals(order.getSource())) {
            return PayTypeEnum.FULL.getCode().equals(order.getPayType())
                ? assistedFullTimeline(order) : assistedTimeline(order);
        }
        if (order.getPurchaseProcessId() != null) {
            return PayTypeEnum.FULL.getCode().equals(order.getPayType())
                ? flowFullTimeline(order, process) : installmentTimeline(order, process);
        }
        return PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            ? installmentTimeline(order, null) : directOrderTimeline(order);
    }

    /** 门店读路径按原用信请求号刷新放款结果，远端暂不可用时保留本地事实供页面降级展示。 */
    private MallOrder reconcileOutstandingLoan(MallOrder order) {
        if (!hasOutstandingLoan(order)) {
            return order;
        }
        try {
            if (!Boolean.TRUE.equals(mallOrderService.reconcileLoan(order.getOrderId()))) {
                return order;
            }
            MallOrder refreshed = orderMapper.selectById(order.getOrderId());
            return refreshed == null ? order : refreshed;
        } catch (RuntimeException exception) {
            log.warn("门店读路径刷新放款结果失败,orderNo={},error={}", order.getOrderNo(),
                exception.getClass().getSimpleName());
            return order;
        }
    }

    private boolean hasOutstandingLoan(MallOrder order) {
        return OrderStatusEnum.DISBURSING.getCode().equals(order.getStatus())
            && StringUtils.isNotBlank(order.getLoanRequestId());
    }

    /** 代客全款订单只读时间线：按订单、收款与提车事实投影，不套用授信节点。 */
    private StoreWorkbenchModels.TimelineResponse assistedFullTimeline(MallOrder order) {
        List<MallCollectionOrder> collections = collectionMapper.selectList(QueryBuilder
            .lambda(MallCollectionOrder.class)
            .eq(true, MallCollectionOrder::getOrderId, order.getOrderId())
            .orderByDesc(MallCollectionOrder::getCollectionId).build());
        MallCollectionOrder success = collections.stream()
            .filter(item -> "SUCCESS".equals(item.getStatus())).findFirst().orElse(null);
        MallCollectionOrder pending = collections.stream()
            .filter(item -> List.of("WAIT_CONFIRM", "CREATED", "WAIT_PAY", "PROCESSING", "UNKNOWN", "RECOVERING")
                .contains(item.getStatus())).findFirst().orElse(null);
        boolean delivered = order.getDeliverTime() != null || OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus());
        boolean cancelled = OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus());
        List<StoreWorkbenchModels.TimelineEntry> entries = new ArrayList<>();
        addTimelineEntry(entries, "PUSHED", "已推送 Foly Pay", 10, order.getCreateTime(), true);
        addTimelineEntry(entries, "PENDING_PAYMENT", "待付款", 20, order.getCreateTime(), true);
        LocalDateTime pendingAt = pending == null ? null
            : pending.getRegisteredAt() != null ? pending.getRegisteredAt()
            : pending.getCreateTime() != null ? pending.getCreateTime() : pending.getPaidAt();
        addTimelineEntry(entries, "COLLECTION_PENDING",
            "ONLINE".equals(pending == null ? null : pending.getSourceType()) ? "线上支付处理中" : "收款待客户确认",
            30, pendingAt, pending != null);
        LocalDateTime paidAt = success == null ? null
            : success.getPaidAt() != null ? success.getPaidAt()
            : success.getConfirmedAt() != null ? success.getConfirmedAt() : success.getRegisteredAt();
        addTimelineEntry(entries, "PAID", "已收款，待交付", 40, paidAt, success != null);
        LocalDateTime pickupAt = order.getDeliverTime() != null ? order.getDeliverTime() : order.getFinishTime();
        addTimelineEntry(entries, "PICKUP_COMPLETED", "提车完成", 50, pickupAt, delivered);
        String step;
        int rank;
        if (cancelled) {
            entries.add(timelineEntry("CANCELLED", OrderStatusEnum.CANCELLED.getLabel(), 60,
                order.getCancelTime() != null ? order.getCancelTime() : order.getUpdateTime()));
            step = "CANCELLED";
            rank = 60;
        } else if (delivered) {
            step = "PICKUP_COMPLETED";
            rank = 50;
        } else if (success != null) {
            step = "PAID";
            rank = 40;
        } else if (pending != null) {
            step = "COLLECTION_PENDING";
            rank = 30;
        } else {
            step = "PENDING_PAYMENT";
            rank = 20;
        }
        return timelineResponse(order, step, rank, entries);
    }

    /** 门店代客订单八节点只读时间线：仅依据服务端授信、合同与交付事实重建。 */
    private StoreWorkbenchModels.TimelineResponse assistedTimeline(MallOrder order) {
        com.folypay.credit.api.domain.RemoteCreditGrantStateVo state = null;
        if (mallCreditService != null && order.getUserId() != null) {
            try {
                state = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
            } catch (RuntimeException exception) {
                log.warn("代客订单时间线读取授信状态失败,orderNo={},error={}", order.getOrderNo(),
                    exception.getClass().getSimpleName());
            }
        }
        boolean riskPassed = state != null && Boolean.TRUE.equals(state.getRiskFinal())
            && "PASS".equals(state.getRiskResult());
        boolean profileSubmitted = state != null && state.getLatestVersion() != null
            && state.getSubmittedTime() != null;
        boolean identityDone = state != null && (Boolean.TRUE.equals(state.getRiskFinal())
            || StringUtils.isNotBlank(state.getRiskProcessStatus()) || riskPassed);
        boolean planSelected = order.getInstallmentTerm() != null && order.getInstallmentTerm() > 0
            && order.getInstallmentAmount() != null && order.getInstallmentAmount().signum() > 0;
        boolean signed = state != null && (Boolean.TRUE.equals(state.getSigned())
            || Boolean.TRUE.equals(state.getContractEffective()));
        boolean delivered = order.getDeliverTime() != null || OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())
            || OrderStatusEnum.REPAYING.getCode().equals(order.getStatus())
            || OrderStatusEnum.DISBURSING.getCode().equals(order.getStatus())
            || OrderStatusEnum.LOAN_REJECTED.getCode().equals(order.getStatus());
        List<StoreWorkbenchModels.TimelineEntry> entries = new ArrayList<>();
        ZoneId creditZone = ZoneId.systemDefault();
        addTimelineEntry(entries, "PUSHED", "已推送 Foly Pay", 10, order.getCreateTime(), true);
        addTimelineEntry(entries, "PROFILE_SUBMITTED", "客户提交资料", 20,
            state == null ? null : state.getSubmittedAt(),
            state == null ? null : state.getSubmittedTime(), creditZone, profileSubmitted);
        addTimelineEntry(entries, "IDENTITY_VERIFIED", "人脸核身", 30,
            profileSubmitted ? state.getSubmittedAt() : null,
            profileSubmitted ? state.getSubmittedTime() : null, creditZone, identityDone);
        addTimelineEntry(entries, "RISK_PASSED", "风控审核通过", 40,
            state == null ? null : state.getRiskPassedAt(),
            state == null ? null : state.getRiskPassedTime(), creditZone, riskPassed);
        addTimelineEntry(entries, "PLAN_SELECTED", "客户选定方案", 50,
            planSelected && state != null ? state.getOfferAt() : null,
            planSelected && state != null ? state.getOfferTime() : null, MallTime.BUSINESS_ZONE, planSelected);
        addTimelineEntry(entries, "CONTRACT_SIGNED", "电子合同签署", 60,
            state == null ? null : state.getSignedAt(),
            state == null ? null : state.getSignedTime(), creditZone, signed);
        addTimelineEntry(entries, "READY_PICKUP", "待到店提车", 70,
            state == null ? null : state.getSignedAt(),
            state == null ? null : state.getSignedTime(), creditZone, signed || delivered);
        LocalDateTime pickupAt = order.getDeliverTime() != null ? order.getDeliverTime() : order.getFinishTime();
        addTimelineEntry(entries, "PICKUP_COMPLETED", "提车完成", 80, pickupAt, delivered);
        StoreWorkbenchModels.TimelineEntry current = entries.stream().filter(StoreWorkbenchModels.TimelineEntry::isReached)
            .reduce((first, second) -> second).orElse(null);
        String step = current == null ? "PUSHED" : current.getCode();
        int rank = current == null ? 10 : current.getRank();
        if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            entries.add(timelineEntry("CANCELLED", OrderStatusEnum.CANCELLED.getLabel(), 90,
                order.getCancelTime() != null ? order.getCancelTime() : order.getUpdateTime()));
            step = "CANCELLED";
            rank = 90;
        } else if (OrderStatusEnum.CREDIT_REJECTED.getCode().equals(order.getStatus())) {
            step = "RISK_REJECTED";
        }
        return timelineResponse(order, step, rank, entries);
    }

    private void addTimelineEntry(List<StoreWorkbenchModels.TimelineEntry> entries, String code, String label,
                                  int rank, LocalDateTime occurredAt, boolean reached) {
        StoreWorkbenchModels.TimelineEntry entry = timelineEntry(code, label, rank, occurredAt);
        entry.setReached(reached);
        entries.add(entry);
    }

    private void addTimelineEntry(List<StoreWorkbenchModels.TimelineEntry> entries, String code, String label,
                                  int rank, OffsetDateTime occurredAt, LocalDateTime fallback,
                                  ZoneId fallbackZone, boolean reached) {
        StoreWorkbenchModels.TimelineEntry entry = timelineEntry(code, label, rank, occurredAt, fallback,
            fallbackZone);
        entry.setReached(reached);
        entries.add(entry);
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

    private void auditSensitiveViews(StoreSession session, List<MallOrder> orders) {
        for (MallOrder order : orders) {
            auditService.record(session, order.getOrderId(), null, "ORDER_VIEW_SENSITIVE", null,
                null, order.getStatus(), null, "view full customer contact");
        }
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
        result.setCustomerName(order.getContactName());
        result.setCustomerPhone(order.getContactPhone());
        result.setStoreId(order.getStoreId());
        result.setEmployeeId(order.getEmployeeId());
        result.setSource(order.getSource());
        result.setVin(order.getVehicleVin());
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
        result.setUpdatedAt(latestActivityTime(order));
        result.setClaimStatus(order.getClaimStatus());
        result.setCollectionSource(order.getCollectionSource());
        result.setTotalAmount(order.getTotalAmount());
        result.setDownPayment(order.getDownPayment());
        result.setInstallmentAmount(order.getInstallmentAmount());
        result.setInstallmentTerm(order.getInstallmentTerm());
        result.setDeliverTime(order.getDeliverTime());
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

    private <T> T inTransaction(Supplier<T> action) {
        if (transactionManager == null) {
            return action.get();
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        return template.execute(status -> action.get());
    }

    private <T> T withPhoneLock(String phoneHash, Supplier<T> action) {
        if (lockTemplate == null) {
            return action.get();
        }
        LockInfo lockInfo = lockTemplate.lock("store:assisted:phone:" + phoneHash, -1L, -1L);
        if (lockInfo == null) {
            throw new ServiceException("业务处理中，请稍后再试...", HttpStatus.HTTP_UNAVAILABLE);
        }
        try {
            return action.get();
        } finally {
            lockTemplate.releaseLock(lockInfo);
        }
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
        return timelineEntry(code, label, rank, null, occurredAt, MallTime.BUSINESS_ZONE);
    }

    private StoreWorkbenchModels.TimelineEntry timelineEntry(String code, String label, int rank,
                                                              OffsetDateTime occurredAt, LocalDateTime fallback,
                                                              ZoneId fallbackZone) {
        StoreWorkbenchModels.TimelineEntry entry = new StoreWorkbenchModels.TimelineEntry();
        entry.setCode(code);
        entry.setLabel(label);
        entry.setRank(rank);
        entry.setReached(true);
        Instant instant = occurredAt != null ? occurredAt.toInstant()
            : fallback == null ? null
            : fallback.atZone(fallbackZone == null ? ZoneId.systemDefault() : fallbackZone).toInstant();
        if (instant != null) {
            entry.setOccurredAt(LocalDateTime.ofInstant(instant, MallTime.BUSINESS_ZONE));
            entry.setOccurredAtEpochMs(instant.toEpochMilli());
        }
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
