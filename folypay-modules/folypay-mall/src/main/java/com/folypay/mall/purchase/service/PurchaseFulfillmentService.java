package com.folypay.mall.purchase.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.mall.config.properties.MallPurchaseProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallFulfillmentProfile;
import com.folypay.mall.purchase.domain.MallCollectionOrder;
import com.folypay.mall.purchase.domain.MallCollectionRefund;
import com.folypay.mall.purchase.domain.MallOrderDelivery;
import com.folypay.mall.purchase.domain.bo.CollectionDecisionBo;
import com.folypay.mall.purchase.domain.bo.DeliveryRegisterBo;
import com.folypay.mall.purchase.domain.vo.DeliveryVo;
import com.folypay.mall.purchase.enums.CollectionStatusEnum;
import com.folypay.mall.purchase.enums.RefundStatusEnum;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionRefundMapper;
import com.folypay.mall.purchase.mapper.MallFulfillmentProfileMapper;
import com.folypay.mall.purchase.mapper.MallOrderDeliveryMapper;
import com.folypay.mall.service.IMallOrderService;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreSession;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 通用交付：按商品履约配置登记材料，客户确认后形成实际交付事实。
 */
@Service
@RequiredArgsConstructor
public class PurchaseFulfillmentService {

    private static final String STANDARD_BUILTIN = "STANDARD_BUILTIN";
    private static final Map<String, List<String>> REQUIRED = Map.of(
        "STANDARD", List.of("PICKUP_CODE", "RECIPIENT", "ITEM_IDENTIFIER", "CUSTOMER_ACCEPTANCE"),
        "VEHICLE", List.of("VIN", "VEHICLE_IMAGES", "EMERGENCY_CONTACT", "AUTHORIZATION", "CUSTOMER_ACCEPTANCE"));

    private final MallPurchaseProperties properties;
    private final StoreAccessService accessService;
    private final MallOrderMapper orderMapper;
    private final MallOrderItemMapper itemMapper;
    private final MallGoodsMapper goodsMapper;
    private final MallFulfillmentProfileMapper profileMapper;
    private final MallOrderDeliveryMapper deliveryMapper;
    private final MallCollectionOrderMapper collectionMapper;
    private final MallCollectionRefundMapper refundMapper;
    private final PurchaseProcessLifecycleService lifecycleService;
    private final MallPurchaseOutboxService outboxService;
    private final MallCreditService mallCreditService;
    private final IMallOrderService orderService;
    private final JsonMapper jsonMapper;

    @Autowired(required = false)
    private PurchaseOutboxDispatcher outboxDispatcher;

    /**
     * 员工登记本次交付、核验领取凭证并执行资金前置校验；等待客户确认前不触发用信。
     */
    @Lock4j(keys = {"#orderNo"})
    @Transactional(rollbackFor = Exception.class)
    public DeliveryVo register(String orderNo, DeliveryRegisterBo bo) {
        if (!properties.isEnabled()) {
            throw new ServiceException("线上线下成交流程暂未开放");
        }
        StoreSession session = accessService.require("store:delivery:create");
        MallOrder order = requireFlowOrder(orderNo);
        if (!session.storeId().equals(order.getStoreId())
            || !session.employeeId().equals(order.getEmployeeId())) {
            throw new ServiceException("订单不属于当前门店或经办员工");
        }
        MallOrderDelivery existing = deliveryMapper.lambda()
            .eq(MallOrderDelivery::getOrderId, order.getOrderId())
            .eq(MallOrderDelivery::getRequestId, bo.getRequestId()).one();
        String hash = payloadHash(order, bo);
        if (existing != null) {
            if (!hash.equals(DigestUtil.sha256Hex(jsonMapper.writeValueAsString(snapshot(existing))))) {
                throw new ServiceException("相同交付请求号不能提交不同内容");
            }
            return toVo(existing);
        }
        if (deliveryMapper.lambda().eq(MallOrderDelivery::getOrderId, order.getOrderId())
            .in(MallOrderDelivery::getStatus, List.of("WAIT_CUSTOMER_CONFIRM", "CONFIRMED")).count() > 0) {
            throw new ServiceException("订单已有待确认或已确认的交付");
        }
        if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())
            || OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())) {
            throw new ServiceException("当前订单状态不允许交付");
        }
        assertFundsReady(order);
        List<MallOrderItem> items = itemMapper.lambda().eq(MallOrderItem::getOrderId, order.getOrderId()).list();
        if (items.isEmpty()) {
            throw new ServiceException("订单商品明细不存在");
        }
        MallGoods goods = goodsMapper.selectById(items.getFirst().getGoodsId());
        if (goods == null) {
            throw new ServiceException("订单商品不存在");
        }
        MallFulfillmentProfile profile = resolveProfile(goods);
        assertProfileComplete(profile);
        assertEvidence(order, items, profile, bo);
        LocalDateTime now = MallTime.now();
        MallOrderDelivery delivery = new MallOrderDelivery();
        delivery.setDeliveryId(IdWorker.getId());
        delivery.setDeliveryNo("DL" + delivery.getDeliveryId());
        delivery.setOrderId(order.getOrderId());
        delivery.setOrderNo(order.getOrderNo());
        delivery.setPurchaseProcessId(order.getPurchaseProcessId());
        delivery.setCustomerUserId(order.getUserId());
        delivery.setStoreId(order.getStoreId());
        delivery.setEmployeeId(session.employeeId());
        delivery.setRequestId(bo.getRequestId());
        delivery.setProfileId(profile.getProfileId());
        delivery.setProfileCode(profile.getProfileCode());
        delivery.setProfileType(profile.getProfileType());
        delivery.setProfileVersion(profile.getVersion());
        delivery.setRecipientName(bo.getRecipientName().trim());
        delivery.setItemIdentifiersJson(jsonMapper.writeValueAsString(bo.getItemIdentifiers()));
        delivery.setEvidenceRefsJson(jsonMapper.writeValueAsString(bo.getEvidenceRefs() == null
            ? List.of() : bo.getEvidenceRefs()));
        delivery.setVehicleVin(bo.getVehicleVin() == null ? null : bo.getVehicleVin().trim().toUpperCase());
        delivery.setEmergencyContactName(bo.getEmergencyContactName());
        delivery.setEmergencyContactPhone(bo.getEmergencyContactPhone());
        delivery.setAuthorizationConfirmed(Boolean.TRUE.equals(bo.getAuthorizationConfirmed()));
        delivery.setStatus("WAIT_CUSTOMER_CONFIRM");
        delivery.setRegisteredAt(now);
        delivery.setVersion(0);
        delivery.setDelFlag("0");
        delivery.setCreateTime(now);
        deliveryMapper.insert(delivery);
        return toVo(delivery);
    }

    /**
     * 客户本人在 H5 确认收到商品或拒绝；确认成功才形成交付事实并安排一次用信。
     */
    @Lock4j(keys = {"#orderNo"})
    @Transactional(rollbackFor = Exception.class)
    public DeliveryVo decide(String orderNo, Long deliveryId, CollectionDecisionBo bo) {
        if (!properties.isEnabled()) {
            throw new ServiceException("线上线下成交流程暂未开放");
        }
        Long customerId = currentUserId();
        MallOrder order = requireFlowOrder(orderNo);
        if (!customerId.equals(order.getUserId())) {
            throw new ServiceException("订单不存在");
        }
        MallOrderDelivery delivery = deliveryMapper.selectById(deliveryId);
        if (delivery == null || !delivery.getOrderId().equals(order.getOrderId())
            || !delivery.getCustomerUserId().equals(customerId)) {
            throw new ServiceException("交付记录不存在");
        }
        LocalDateTime now = MallTime.now();
        if (!Boolean.TRUE.equals(bo.getConfirmed())) {
            if ("CONFIRMED".equals(delivery.getStatus())) {
                throw new ServiceException("已确认交付不能拒绝");
            }
            if ("REJECTED".equals(delivery.getStatus())) {
                return toVo(delivery);
            }
            if (!"WAIT_CUSTOMER_CONFIRM".equals(delivery.getStatus())) {
                throw new ServiceException("当前交付状态不可拒绝");
            }
            int rejected = deliveryMapper.update(null, Wrappers.<MallOrderDelivery>lambdaUpdate()
                .set(MallOrderDelivery::getStatus, "REJECTED")
                .set(MallOrderDelivery::getRejectedAt, now)
                .set(MallOrderDelivery::getRejectReason,
                    StringUtils.blankToDefault(bo.getReason(), "客户未确认收到商品"))
                .set(MallOrderDelivery::getUpdateTime, now)
                .setSql("version = version + 1")
                .eq(MallOrderDelivery::getDeliveryId, deliveryId)
                .eq(MallOrderDelivery::getStatus, "WAIT_CUSTOMER_CONFIRM"));
            if (rejected != 1) {
                throw new ServiceException("交付状态已变化，请刷新后重试");
            }
            return toVo(deliveryMapper.selectById(deliveryId));
        }
        if ("CONFIRMED".equals(delivery.getStatus())) {
            if (customerId.equals(delivery.getCustomerConfirmedBy())) {
                return toVo(delivery);
            }
            throw new ServiceException("该交付已由其他客户确认");
        }
        if (!"WAIT_CUSTOMER_CONFIRM".equals(delivery.getStatus())) {
            throw new ServiceException("当前交付状态不可确认");
        }
        RemoteCreditGrantStateVo creditState = assertFundsReady(order);
        int confirmed = deliveryMapper.update(null, Wrappers.<MallOrderDelivery>lambdaUpdate()
            .set(MallOrderDelivery::getStatus, "CONFIRMED")
            .set(MallOrderDelivery::getCustomerConfirmedBy, customerId)
            .set(MallOrderDelivery::getConfirmedAt, now)
            .set(MallOrderDelivery::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallOrderDelivery::getDeliveryId, deliveryId)
            .eq(MallOrderDelivery::getStatus, "WAIT_CUSTOMER_CONFIRM"));
        if (confirmed != 1) {
            MallOrderDelivery current = deliveryMapper.selectById(deliveryId);
            if (current != null && "CONFIRMED".equals(current.getStatus())
                && customerId.equals(current.getCustomerConfirmedBy())) {
                return toVo(current);
            }
            throw new ServiceException("交付状态已变化，请刷新后重试");
        }
        if (PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())) {
            String loanRequestId = "FLOW:" + delivery.getDeliveryId();
            int moved = orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
                .set(MallOrder::getStatus, OrderStatusEnum.DISBURSING.getCode())
                .set(MallOrder::getLoanRequestId, loanRequestId)
                .set(MallOrder::getDeliverTime, now)
                .set(MallOrder::getCreditApplyNo, creditState.getApplyNo())
                .set(MallOrder::getCreditContractNo, creditState.getContractNo())
                .eq(MallOrder::getOrderId, order.getOrderId())
                .in(MallOrder::getStatus, List.of(OrderStatusEnum.CREDIT_APPROVED.getCode(),
                    OrderStatusEnum.PENDING_CREDIT.getCode())));
            if (moved != 1) {
                throw new ServiceException("订单授信状态不允许发起用信");
            }
            com.folypay.mall.purchase.domain.MallPurchaseOutbox outbox = outboxService.enqueue("LOAN_REQUESTED",
                "ORDER", order.getOrderId(), loanRequestId,
                Map.of("orderNo", order.getOrderNo(), "loanRequestId", loanRequestId));
            if (outboxDispatcher != null) {
                outboxDispatcher.dispatchAfterCommit(outbox.getOutboxId());
            }
        } else {
            orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
                .set(MallOrder::getDeliverTime, now)
                .eq(MallOrder::getOrderId, order.getOrderId()));
        }
        lifecycleService.recompute(order.getOrderId(), "DELIVERY_CONFIRMED", String.valueOf(deliveryId));
        return toVo(deliveryMapper.selectById(deliveryId));
    }

    private RemoteCreditGrantStateVo assertFundsReady(MallOrder order) {
        if (PayTypeEnum.FULL.getCode().equals(order.getPayType())) {
            if (collectionMapper.lambda().eq(MallCollectionOrder::getOrderId, order.getOrderId())
                .eq(MallCollectionOrder::getStatus,
                    CollectionStatusEnum.SUCCESS.getCode()).count() != 1) {
                throw new ServiceException("全款尚未最终收款成功，不能交付");
            }
            if (refundMapper.lambda().eq(MallCollectionRefund::getOrderId,
                    order.getOrderId()).in(MallCollectionRefund::getStatus,
                    List.of(RefundStatusEnum.REGISTERED.getCode(), RefundStatusEnum.PROCESSING.getCode(),
                        RefundStatusEnum.SUCCESS.getCode())).count() > 0) {
                throw new ServiceException("订单存在待完成或已完成退款，不能交付");
            }
            return null;
        }
        if (!PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            || OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())
            || OrderStatusEnum.COMPLETED.getCode().equals(order.getStatus())) {
            throw new ServiceException("首付或订单状态尚未满足交付条件");
        }
        if (!"SUCCESS".equals(order.getDownPaymentStatus())) {
            orderService.reconcileDownPayment(order);
            MallOrder refreshed = orderMapper.selectById(order.getOrderId());
            if (refreshed != null) {
                order = refreshed;
            }
        }
        if (!"SUCCESS".equals(order.getDownPaymentStatus())) {
            throw new ServiceException("首付或订单状态尚未满足交付条件");
        }
        RemoteCreditGrantStateVo state = mallCreditService.getCreditGrantState(order.getOrderNo(), order.getUserId());
        if (state == null || !Boolean.TRUE.equals(state.getAccepted()) || !Boolean.TRUE.equals(state.getSigned())
            || !Boolean.TRUE.equals(state.getContractEffective()) || StringUtils.isBlank(state.getContractNo())) {
            throw new ServiceException("授信方案未确认、合同未签署生效或额度尚未激活，不能交付");
        }
        return state;
    }

    private MallFulfillmentProfile resolveProfile(MallGoods goods) {
        List<MallFulfillmentProfile> candidates = profileMapper.lambda()
            .eq(MallFulfillmentProfile::getStatus, "ENABLE")
            .and(w -> w.eq(MallFulfillmentProfile::getScopeType, "GOODS")
                .eq(MallFulfillmentProfile::getScopeId, goods.getGoodsId())
                .or().eq(MallFulfillmentProfile::getScopeType, "CATEGORY")
                .eq(MallFulfillmentProfile::getScopeId, goods.getCategoryId())
                .or().eq(MallFulfillmentProfile::getScopeType, "DEFAULT"))
            .orderByDesc(MallFulfillmentProfile::getVersion).list();
        return candidates.stream().sorted((a, b) -> Integer.compare(rank(a), rank(b))).findFirst()
            .orElseGet(this::builtinStandard);
    }

    private int rank(MallFulfillmentProfile p) {
        return switch (p.getScopeType()) {
            case "GOODS" -> 0;
            case "CATEGORY" -> 1;
            default -> 2;
        };
    }

    private MallFulfillmentProfile builtinStandard() {
        MallFulfillmentProfile p = new MallFulfillmentProfile();
        p.setProfileId(0L);
        p.setProfileCode(STANDARD_BUILTIN);
        p.setProfileType("STANDARD");
        p.setVersion(1);
        p.setRequirementsJson(jsonMapper.writeValueAsString(REQUIRED.get("STANDARD")));
        return p;
    }

    private void assertProfileComplete(MallFulfillmentProfile profile) {
        List<String> required = REQUIRED.get(profile.getProfileType());
        if (required == null) {
            throw new ServiceException("不支持的履约配置类型");
        }
        List<String> configured = jsonMapper.readValue(profile.getRequirementsJson(),
            new TypeReference<List<String>>() { });
        if (!configured.containsAll(required)) {
            throw new ServiceException("履约配置不完整，不能用于交付");
        }
    }

    /** 配置启用前复用同一完整性规则。 */
    public void validateProfileDefinition(MallFulfillmentProfile profile) {
        assertProfileComplete(profile);
    }

    private void assertEvidence(MallOrder order, List<MallOrderItem> items, MallFulfillmentProfile profile,
                                DeliveryRegisterBo bo) {
        if (!"VEHICLE".equals(profile.getProfileType())) {
            if (StringUtils.isBlank(order.getPickupCode()) || !order.getPickupCode().equals(bo.getPickupCode().trim())) {
                throw new ServiceException("领取凭证与订单不匹配");
            }
            int quantity = items.stream().mapToInt(item -> item.getQuantity() == null ? 0 : item.getQuantity()).sum();
            if (bo.getItemIdentifiers() == null || bo.getItemIdentifiers().stream()
                .filter(StringUtils::isNotBlank).distinct().count() < quantity) {
                throw new ServiceException("交付设备标识数量不足");
            }
            return;
        }
        if (StringUtils.isBlank(order.getVehicleVin()) || bo.getVehicleVin() == null
            || !order.getVehicleVin().equalsIgnoreCase(bo.getVehicleVin().trim())
            || StringUtils.isBlank(bo.getEmergencyContactName()) || StringUtils.isBlank(bo.getEmergencyContactPhone())
            || !Boolean.TRUE.equals(bo.getAuthorizationConfirmed())
            || bo.getEvidenceRefs() == null || bo.getEvidenceRefs().isEmpty()) {
            throw new ServiceException("车辆的VIN、影像、紧急联系人或授权材料不完整");
        }
    }

    private MallOrder requireFlowOrder(String orderNo) {
        MallOrder order = orderNo == null ? null : orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || order.getPurchaseProcessId() == null) {
            throw new ServiceException("流程订单不存在");
        }
        return order;
    }

    private String payloadHash(MallOrder order, DeliveryRegisterBo bo) {
        return DigestUtil.sha256Hex(String.join("|", order.getOrderId().toString(), bo.getRequestId(),
            bo.getPickupCode(), bo.getRecipientName(), String.valueOf(bo.getItemIdentifiers()),
            String.valueOf(bo.getEvidenceRefs()), String.valueOf(bo.getVehicleVin()),
            String.valueOf(bo.getEmergencyContactName()), String.valueOf(bo.getEmergencyContactPhone()),
            String.valueOf(bo.getAuthorizationConfirmed())));
    }

    private Map<String, Object> snapshot(MallOrderDelivery d) {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("orderId", d.getOrderId());
        map.put("requestId", d.getRequestId());
        map.put("recipientName", d.getRecipientName());
        map.put("itemIdentifiers", d.getItemIdentifiersJson());
        map.put("evidenceRefs", d.getEvidenceRefsJson());
        return map;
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
        vo.setEvidenceRefs(StringUtils.isBlank(d.getEvidenceRefsJson()) ? List.of()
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
