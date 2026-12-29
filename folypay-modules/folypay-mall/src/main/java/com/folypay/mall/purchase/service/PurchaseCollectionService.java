package com.folypay.mall.purchase.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.mall.config.properties.MallPurchaseProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallCollectionOrder;
import com.folypay.mall.purchase.domain.MallCollectionRefund;
import com.folypay.mall.purchase.domain.bo.CollectionDecisionBo;
import com.folypay.mall.purchase.domain.bo.OfflineCollectionRegisterBo;
import com.folypay.mall.purchase.domain.bo.OfflineRefundRegisterBo;
import com.folypay.mall.purchase.domain.vo.CollectionVo;
import com.folypay.mall.purchase.domain.vo.RefundVo;
import com.folypay.mall.purchase.enums.CollectionSourceEnum;
import com.folypay.mall.purchase.enums.CollectionStatusEnum;
import com.folypay.mall.purchase.enums.RefundStatusEnum;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionRefundMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreSession;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * 商城全款线下收款与退款。线上渠道适配后复用同一收款成功约束和事实。
 */
@Service
@RequiredArgsConstructor
public class PurchaseCollectionService {

    private final MallPurchaseProperties properties;
    private final StoreAccessService accessService;
    private final MallOrderMapper orderMapper;
    private final MallCollectionOrderMapper collectionMapper;
    private final MallCollectionRefundMapper refundMapper;

    /**
     * 门店员工登记实收全款；只形成待客户确认的收款尝试。
     */
    @Lock4j(keys = {"#orderNo"})
    @Transactional(rollbackFor = Exception.class)
    public CollectionVo registerOffline(String orderNo, OfflineCollectionRegisterBo bo) {
        StoreSession session = accessService.require("store:collection:offline");
        MallOrder order = requireFlowOrderForStaff(orderNo, session.storeId());
        requireFullPayableOrder(order);
        String channel = normalize(bo.getChannel(), 32);
        String currency = normalize(bo.getCurrency(), 3);
        MallCollectionOrder existing = collectionMapper.lambda()
            .eq(MallCollectionOrder::getSourceType, CollectionSourceEnum.OFFLINE.getCode())
            .eq(MallCollectionOrder::getRequestId, bo.getRequestId()).one();
        if (existing != null) {
            requireSameCollectionRequest(existing, order, bo.getAmount(), currency, channel, bo.getEvidenceRef());
            return toVo(existing);
        }
        if (successCount(order.getOrderId()) > 0) {
            throw new ServiceException("订单已确认收到全款");
        }
        if (collectionMapper.lambda().eq(MallCollectionOrder::getOrderId, order.getOrderId())
            .in(MallCollectionOrder::getStatus, List.of("WAIT_CONFIRM", "CREATED", "WAIT_PAY", "PROCESSING",
                "UNKNOWN", "RECOVERING")).count() > 0) {
            throw new ServiceException("订单已有待完成的收款尝试");
        }
        requireExactAmount(order, bo.getAmount(), currency);
        LocalDateTime now = MallTime.now();
        MallCollectionOrder collection = new MallCollectionOrder();
        collection.setCollectionId(IdWorker.getId());
        collection.setCollectionNo("CO" + collection.getCollectionId());
        collection.setOrderId(order.getOrderId());
        collection.setOrderNo(order.getOrderNo());
        collection.setPurchaseProcessId(order.getPurchaseProcessId());
        collection.setCustomerUserId(order.getUserId());
        collection.setStoreId(order.getStoreId());
        collection.setSourceType(CollectionSourceEnum.OFFLINE.getCode());
        collection.setChannel(channel);
        collection.setAmount(bo.getAmount());
        collection.setCurrency(currency);
        collection.setStatus(CollectionStatusEnum.WAIT_CONFIRM.getCode());
        collection.setExpiresAt(now.plusHours(24));
        collection.setRequestId(bo.getRequestId());
        collection.setEvidenceRef(bo.getEvidenceRef().trim());
        collection.setRegisteredByEmployeeId(session.employeeId());
        collection.setRegisteredAt(now);
        collection.setVersion(0);
        collection.setDelFlag("0");
        collection.setCreateTime(now);
        collectionMapper.insert(collection);
        return toVo(collection);
    }

    /**
     * 客户本人确认或拒绝已登记的线下收款。
     */
    @Lock4j(keys = {"#orderNo"})
    @Transactional(rollbackFor = Exception.class)
    public CollectionVo decideCollection(String orderNo, Long collectionId, CollectionDecisionBo bo) {
        requireEnabled();
        Long customerId = currentUserId();
        MallOrder order = requireOwnedOrder(orderNo, customerId);
        MallCollectionOrder collection = collectionMapper.selectById(collectionId);
        if (collection == null || !collection.getOrderId().equals(order.getOrderId())) {
            throw new ServiceException("收款记录不存在");
        }
        if (!CollectionSourceEnum.OFFLINE.getCode().equals(collection.getSourceType())) {
            throw new ServiceException("该收款方式不接受客户手工确认");
        }
        LocalDateTime now = MallTime.now();
        if (!Boolean.TRUE.equals(bo.getConfirmed())) {
            if (CollectionStatusEnum.SUCCESS.getCode().equals(collection.getStatus())) {
                throw new ServiceException("已成功收款不能直接拒绝");
            }
            if (CollectionStatusEnum.FAILED.getCode().equals(collection.getStatus())
                && StringUtils.equals(StringUtils.blankToDefault(collection.getRejectReason(), ""),
                StringUtils.blankToDefault(bo.getReason(), ""))) {
                return toVo(collection);
            }
            int rejected = collectionMapper.update(null, Wrappers.<MallCollectionOrder>lambdaUpdate()
                .set(MallCollectionOrder::getStatus, CollectionStatusEnum.FAILED.getCode())
                .set(MallCollectionOrder::getRejectedAt, now)
                .set(MallCollectionOrder::getRejectReason, StringUtils.blankToDefault(bo.getReason(), "客户未确认"))
                .set(MallCollectionOrder::getFailureCode, "CUSTOMER_DISPUTED")
                .set(MallCollectionOrder::getUpdateTime, now)
                .setSql("version = version + 1")
                .eq(MallCollectionOrder::getCollectionId, collectionId)
                .eq(MallCollectionOrder::getStatus, CollectionStatusEnum.WAIT_CONFIRM.getCode()));
            if (rejected != 1) {
                throw new ServiceException("收款状态已变化，请刷新后重试");
            }
            return toVo(collectionMapper.selectById(collectionId));
        }
        if (CollectionStatusEnum.SUCCESS.getCode().equals(collection.getStatus())) {
            if (customerId.equals(collection.getConfirmedByCustomerId())) {
                return toVo(collection);
            }
            throw new ServiceException("该收款已由其他客户确认");
        }
        if (!CollectionStatusEnum.WAIT_CONFIRM.getCode().equals(collection.getStatus())) {
            throw new ServiceException("当前收款状态不可确认");
        }
        if (collection.getExpiresAt() != null && !collection.getExpiresAt().isAfter(now)) {
            throw new ServiceException("线下收款登记已过期，请重新登记");
        }
        requireExactAmount(order, collection.getAmount(), collection.getCurrency());
        int confirmed;
        try {
            confirmed = collectionMapper.update(null, Wrappers.<MallCollectionOrder>lambdaUpdate()
                .set(MallCollectionOrder::getStatus, CollectionStatusEnum.SUCCESS.getCode())
                .set(MallCollectionOrder::getConfirmedByCustomerId, customerId)
                .set(MallCollectionOrder::getConfirmedAt, now)
                .set(MallCollectionOrder::getPaidAt, now)
                .set(MallCollectionOrder::getSuccessLock, order.getOrderId())
                .set(MallCollectionOrder::getUpdateTime, now)
                .setSql("version = version + 1")
                .eq(MallCollectionOrder::getCollectionId, collectionId)
                .eq(MallCollectionOrder::getOrderId, order.getOrderId())
                .eq(MallCollectionOrder::getStatus, CollectionStatusEnum.WAIT_CONFIRM.getCode())
                .eq(MallCollectionOrder::getAmount, collection.getAmount())
                .eq(MallCollectionOrder::getCurrency, collection.getCurrency()));
        } catch (DuplicateKeyException exception) {
            throw new ServiceException("订单已有其他成功收款，需人工核查");
        }
        if (confirmed != 1) {
            MallCollectionOrder current = collectionMapper.selectById(collectionId);
            if (current != null && CollectionStatusEnum.SUCCESS.getCode().equals(current.getStatus())
                && customerId.equals(current.getConfirmedByCustomerId())) {
                return toVo(current);
            }
            throw new ServiceException("收款状态已变化，请刷新后重试");
        }
        return toVo(collectionMapper.selectById(collectionId));
    }

    /**
     * 门店查询当前门店订单的收款事实，供代客订单详情与提车前核对。
     */
    public List<CollectionVo> listForStore(String orderNo) {
        StoreSession session = accessService.require("store:order:list");
        MallOrder order = orderNo == null ? null : orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || !session.storeId().equals(order.getStoreId())) {
            throw new ServiceException("订单不存在");
        }
        return collectionMapper.lambda().eq(MallCollectionOrder::getOrderId, order.getOrderId())
            .orderByDesc(MallCollectionOrder::getCollectionId).list().stream().map(this::toVo).toList();
    }

    /**
     * 客户查询本人订单的收款、退款事实。
     */
    public List<CollectionVo> listMine(String orderNo) {
        MallOrder order = requireOwnedOrder(orderNo, currentUserId());
        return collectionMapper.lambda().eq(MallCollectionOrder::getOrderId, order.getOrderId())
            .orderByDesc(MallCollectionOrder::getCollectionId).list().stream().map(this::toVo).toList();
    }

    /**
     * 员工登记线下退款；只处理原成功线下收款，登记后等待客户确认。
     */
    @Lock4j(keys = {"#orderNo"})
    @Transactional(rollbackFor = Exception.class)
    public RefundVo registerOfflineRefund(String orderNo, Long collectionId, OfflineRefundRegisterBo bo) {
        StoreSession session = accessService.require("store:collection:refund");
        MallOrder order = requireFlowOrderForStaff(orderNo, session.storeId());
        MallCollectionOrder collection = collectionMapper.selectById(collectionId);
        if (collection == null || !collection.getOrderId().equals(order.getOrderId())) {
            throw new ServiceException("原收款记录不存在");
        }
        if (!CollectionSourceEnum.OFFLINE.getCode().equals(collection.getSourceType())
            || !CollectionStatusEnum.SUCCESS.getCode().equals(collection.getStatus())) {
            throw new ServiceException("只有成功的线下收款可登记线下退款");
        }
        String channel = normalize(bo.getChannel(), 32);
        String currency = normalize(bo.getCurrency(), 3);
        MallCollectionRefund existing = refundMapper.lambda()
            .eq(MallCollectionRefund::getSourceType, CollectionSourceEnum.OFFLINE.getCode())
            .eq(MallCollectionRefund::getRequestId, bo.getRequestId()).one();
        if (existing != null) {
            requireSameRefundRequest(existing, collection, bo.getAmount(), currency, channel, bo.getEvidenceRef());
            return toVo(existing);
        }
        if (!currency.equals(collection.getCurrency())) {
            throw new ServiceException("退款币种与原收款不一致");
        }
        BigDecimal reserved = refundMapper.lambda().eq(MallCollectionRefund::getCollectionId, collectionId)
            .in(MallCollectionRefund::getStatus, List.of("REGISTERED", "PROCESSING", "SUCCESS"))
            .list().stream().map(MallCollectionRefund::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (bo.getAmount().add(reserved).compareTo(collection.getAmount()) > 0) {
            throw new ServiceException("退款金额超过可退金额");
        }
        LocalDateTime now = MallTime.now();
        MallCollectionRefund refund = new MallCollectionRefund();
        refund.setRefundId(IdWorker.getId());
        refund.setRefundNo("RF" + refund.getRefundId());
        refund.setCollectionId(collectionId);
        refund.setOrderId(order.getOrderId());
        refund.setAmount(bo.getAmount());
        refund.setCurrency(currency);
        refund.setSourceType(CollectionSourceEnum.OFFLINE.getCode());
        refund.setChannel(channel);
        refund.setStatus(RefundStatusEnum.REGISTERED.getCode());
        refund.setRequestId(bo.getRequestId());
        refund.setEvidenceRef(bo.getEvidenceRef().trim());
        refund.setRegisteredByEmployeeId(session.employeeId());
        refund.setRegisteredAt(now);
        refund.setVersion(0);
        refund.setDelFlag("0");
        refund.setCreateTime(now);
        refundMapper.insert(refund);
        return toVo(refund);
    }

    /**
     * 客户本人确认已收到线下退款或拒绝登记。
     */
    @Lock4j(keys = {"#orderNo"})
    @Transactional(rollbackFor = Exception.class)
    public RefundVo decideRefund(String orderNo, Long refundId, CollectionDecisionBo bo) {
        requireEnabled();
        Long customerId = currentUserId();
        MallOrder order = requireOwnedOrder(orderNo, customerId);
        MallCollectionRefund refund = refundMapper.selectById(refundId);
        if (refund == null || !refund.getOrderId().equals(order.getOrderId())
            || !CollectionSourceEnum.OFFLINE.getCode().equals(refund.getSourceType())) {
            throw new ServiceException("退款记录不存在");
        }
        LocalDateTime now = MallTime.now();
        if (Boolean.TRUE.equals(bo.getConfirmed())) {
            if (RefundStatusEnum.SUCCESS.getCode().equals(refund.getStatus())) {
                if (customerId.equals(refund.getConfirmedByCustomerId())) {
                    return toVo(refund);
                }
                throw new ServiceException("退款已确认，不能重复处理");
            }
            if (!RefundStatusEnum.REGISTERED.getCode().equals(refund.getStatus())) {
                throw new ServiceException("当前退款状态不可确认");
            }
            int done = refundMapper.update(null, Wrappers.<MallCollectionRefund>lambdaUpdate()
                .set(MallCollectionRefund::getStatus, RefundStatusEnum.SUCCESS.getCode())
                .set(MallCollectionRefund::getConfirmedByCustomerId, customerId)
                .set(MallCollectionRefund::getConfirmedAt, now)
                .set(MallCollectionRefund::getPaidAt, now)
                .set(MallCollectionRefund::getUpdateTime, now)
                .setSql("version = version + 1")
                .eq(MallCollectionRefund::getRefundId, refundId)
                .eq(MallCollectionRefund::getStatus, RefundStatusEnum.REGISTERED.getCode()));
            if (done != 1) {
                MallCollectionRefund current = refundMapper.selectById(refundId);
                if (current != null && RefundStatusEnum.SUCCESS.getCode().equals(current.getStatus())
                    && customerId.equals(current.getConfirmedByCustomerId())) {
                    return toVo(current);
                }
                throw new ServiceException("退款状态已变化，请刷新后重试");
            }
            return toVo(refundMapper.selectById(refundId));
        }
        if (RefundStatusEnum.SUCCESS.getCode().equals(refund.getStatus())) {
            throw new ServiceException("已确认退款不能拒绝");
        }
        if (RefundStatusEnum.CANCELLED.getCode().equals(refund.getStatus())) {
            return toVo(refund);
        }
        if (!RefundStatusEnum.REGISTERED.getCode().equals(refund.getStatus())) {
            throw new ServiceException("当前退款状态不可拒绝");
        }
        refundMapper.update(null, Wrappers.<MallCollectionRefund>lambdaUpdate()
            .set(MallCollectionRefund::getStatus, RefundStatusEnum.CANCELLED.getCode())
            .set(MallCollectionRefund::getFailureMessage, StringUtils.blankToDefault(bo.getReason(), "客户未确认"))
            .set(MallCollectionRefund::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallCollectionRefund::getRefundId, refundId)
            .eq(MallCollectionRefund::getStatus, RefundStatusEnum.REGISTERED.getCode()));
        return toVo(refundMapper.selectById(refundId));
    }

    public List<RefundVo> listRefundsMine(String orderNo) {
        MallOrder order = requireOwnedOrder(orderNo, currentUserId());
        return refundMapper.lambda().eq(MallCollectionRefund::getOrderId, order.getOrderId())
            .orderByDesc(MallCollectionRefund::getRefundId).list().stream().map(this::toVo).toList();
    }

    MallOrder requireOwnedOrder(String orderNo, Long customerId) {
        MallOrder order = orderNo == null ? null : orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || !customerId.equals(order.getUserId())) {
            throw new ServiceException("订单不存在");
        }
        return order;
    }

    private MallOrder requireFlowOrderForStaff(String orderNo, Long storeId) {
        MallOrder order = orderNo == null ? null : orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        boolean supportedOrder = order != null && (order.getPurchaseProcessId() != null
            || ("STORE_ASSISTED".equals(order.getSource()) && order.getUserId() != null));
        if (!supportedOrder || !storeId.equals(order.getStoreId())) {
            throw new ServiceException("流程订单不存在");
        }
        return order;
    }

    private void requireFullPayableOrder(MallOrder order) {
        if (!PayTypeEnum.FULL.getCode().equals(order.getPayType())) {
            throw new ServiceException("只有全款订单可登记全款收款");
        }
        if (OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            throw new ServiceException("已取消订单不能收款");
        }
    }

    private void requireExactAmount(MallOrder order, BigDecimal amount, String currency) {
        if (amount == null || amount.signum() <= 0 || order.getTotalAmount().compareTo(amount) != 0) {
            throw new ServiceException("收款金额必须等于订单应付全款");
        }
        if (!StringUtils.equals(order.getCurrency(), currency)) {
            throw new ServiceException("收款币种与订单不一致");
        }
    }

    private long successCount(Long orderId) {
        return collectionMapper.lambda().eq(MallCollectionOrder::getOrderId, orderId)
            .eq(MallCollectionOrder::getStatus, CollectionStatusEnum.SUCCESS.getCode()).count();
    }

    private void requireSameCollectionRequest(MallCollectionOrder existing, MallOrder order, BigDecimal amount,
                                              String currency, String channel, String evidenceRef) {
        if (!existing.getOrderId().equals(order.getOrderId())
            || existing.getAmount().compareTo(amount) != 0 || !existing.getCurrency().equals(currency)
            || !existing.getChannel().equals(channel) || !existing.getEvidenceRef().equals(evidenceRef.trim())) {
            throw new ServiceException("相同收款请求号不能提交不同内容");
        }
    }

    private void requireSameRefundRequest(MallCollectionRefund existing, MallCollectionOrder collection,
                                          BigDecimal amount, String currency, String channel, String evidenceRef) {
        if (!existing.getCollectionId().equals(collection.getCollectionId())
            || existing.getAmount().compareTo(amount) != 0 || !existing.getCurrency().equals(currency)
            || !existing.getChannel().equals(channel) || !existing.getEvidenceRef().equals(evidenceRef.trim())) {
            throw new ServiceException("相同退款请求号不能提交不同内容");
        }
    }

    private String normalize(String value, int max) {
        String normalized = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > max || !normalized.matches("[A-Z0-9_\\-]+")) {
            throw new ServiceException("渠道或币种不合法");
        }
        return normalized;
    }

    private CollectionVo toVo(MallCollectionOrder source) {
        CollectionVo vo = new CollectionVo();
        vo.setCollectionId(source.getCollectionId());
        vo.setCollectionNo(source.getCollectionNo());
        vo.setOrderId(source.getOrderId());
        vo.setOrderNo(source.getOrderNo());
        vo.setCustomerUserId(source.getCustomerUserId());
        vo.setStoreId(source.getStoreId());
        vo.setSourceType(source.getSourceType());
        vo.setChannel(source.getChannel());
        vo.setProvider(source.getProvider());
        vo.setAmount(source.getAmount());
        vo.setCurrency(source.getCurrency());
        vo.setStatus(source.getStatus());
        vo.setRequestId(source.getRequestId());
        vo.setEvidenceRef(source.getEvidenceRef());
        vo.setRegisteredByEmployeeId(source.getRegisteredByEmployeeId());
        vo.setRegisteredAt(source.getRegisteredAt());
        vo.setConfirmedByCustomerId(source.getConfirmedByCustomerId());
        vo.setConfirmedAt(source.getConfirmedAt());
        vo.setRejectedAt(source.getRejectedAt());
        vo.setRejectReason(source.getRejectReason());
        vo.setPaidAt(source.getPaidAt());
        vo.setFailureMessage(source.getFailureMessage());
        return vo;
    }

    private RefundVo toVo(MallCollectionRefund source) {
        RefundVo vo = new RefundVo();
        vo.setRefundId(source.getRefundId());
        vo.setRefundNo(source.getRefundNo());
        vo.setCollectionId(source.getCollectionId());
        vo.setOrderId(source.getOrderId());
        vo.setAmount(source.getAmount());
        vo.setCurrency(source.getCurrency());
        vo.setSourceType(source.getSourceType());
        vo.setChannel(source.getChannel());
        vo.setStatus(source.getStatus());
        vo.setRequestId(source.getRequestId());
        vo.setEvidenceRef(source.getEvidenceRef());
        vo.setRegisteredByEmployeeId(source.getRegisteredByEmployeeId());
        vo.setRegisteredAt(source.getRegisteredAt());
        vo.setConfirmedByCustomerId(source.getConfirmedByCustomerId());
        vo.setConfirmedAt(source.getConfirmedAt());
        vo.setPaidAt(source.getPaidAt());
        vo.setFailureMessage(source.getFailureMessage());
        return vo;
    }

    private void requireEnabled() {
        if (!properties.isEnabled()) {
            throw new ServiceException("线上线下成交流程暂未开放");
        }
    }

    Long currentUserId() {
        return LoginHelper.getUserId();
    }
}
