package com.folypay.mall.purchase.service;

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
import com.folypay.mall.purchase.domain.bo.OnlineCollectionCreateBo;
import com.folypay.mall.purchase.domain.vo.CollectionVo;
import com.folypay.mall.purchase.enums.CollectionSourceEnum;
import com.folypay.mall.purchase.enums.CollectionStatusEnum;
import com.folypay.mall.purchase.gateway.MallCollectionGateway;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionRefundMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 商城独立线上全款适配与回调入账，不依赖信贷支付模块。
 */
@Service
@RequiredArgsConstructor
public class PurchaseOnlineCollectionService {

    private final MallPurchaseProperties properties;
    private final MallOrderMapper orderMapper;
    private final MallCollectionOrderMapper collectionMapper;
    private final MallCollectionRefundMapper refundMapper;
    private final PurchaseProcessLifecycleService lifecycleService;
    private final List<MallCollectionGateway> gateways;

    /**
     * 为本人全款订单创建或恢复线上支付尝试；远程结果未知时保留原尝试。
     */
    @Lock4j(keys = {"#orderNo"})
    public CollectionVo create(String orderNo, OnlineCollectionCreateBo bo) {
        requireEnabled();
        MallOrder order = requireOwnedFull(orderNo, currentUserId());
        String channel = bo.getChannel().trim().toUpperCase(java.util.Locale.ROOT);
        MallCollectionGateway gateway = gateways.stream().filter(g -> g.supports(channel)).findFirst()
            .orElseThrow(() -> new ServiceException("线上全款支付渠道暂未配置"));
        MallCollectionOrder existing = collectionMapper.lambda()
            .eq(MallCollectionOrder::getSourceType, CollectionSourceEnum.ONLINE.getCode())
            .eq(MallCollectionOrder::getRequestId, bo.getRequestId()).one();
        if (existing != null) {
            if (!existing.getOrderId().equals(order.getOrderId()) || !existing.getChannel().equals(channel)
                || existing.getAmount().compareTo(order.getTotalAmount()) != 0
                || !existing.getCurrency().equals(order.getCurrency())) {
                throw new ServiceException("相同支付请求号不能提交不同内容");
            }
            return toVo(existing);
        }
        if (collectionMapper.lambda().eq(MallCollectionOrder::getOrderId, order.getOrderId())
            .in(MallCollectionOrder::getStatus, List.of("WAIT_CONFIRM", "CREATED", "WAIT_PAY", "PROCESSING",
                "UNKNOWN", "RECOVERING", "SUCCESS")).count() > 0) {
            throw new ServiceException("订单已有处理中或成功的收款，不能另建交易");
        }
        LocalDateTime now = MallTime.now();
        MallCollectionOrder collection = new MallCollectionOrder();
        collection.setCollectionId(IdWorker.getId());
        collection.setCollectionNo("CO" + collection.getCollectionId());
        collection.setOrderId(order.getOrderId());
        collection.setOrderNo(order.getOrderNo());
        collection.setPurchaseProcessId(order.getPurchaseProcessId());
        collection.setCustomerUserId(order.getUserId());
        collection.setStoreId(order.getStoreId());
        collection.setSourceType(CollectionSourceEnum.ONLINE.getCode());
        collection.setChannel(channel);
        collection.setProvider(gateway.providerCode());
        collection.setAmount(order.getTotalAmount());
        collection.setCurrency(order.getCurrency());
        collection.setStatus(CollectionStatusEnum.CREATED.getCode());
        collection.setRequestId(bo.getRequestId());
        collection.setVersion(0);
        collection.setDelFlag("0");
        collection.setCreateTime(now);
        collectionMapper.insert(collection);
        try {
            MallCollectionGateway.Result result = gateway.create(new MallCollectionGateway.PaymentRequest(
                collection.getCollectionNo(), bo.getRequestId(), order.getOrderNo(), order.getUserId(),
                collection.getAmount(), collection.getCurrency(), channel));
            applyResult(collection.getCollectionId(), result);
        } catch (RuntimeException exception) {
            pending(collection.getCollectionId(), CollectionStatusEnum.UNKNOWN.getCode(), "CHANNEL_CALL_UNKNOWN",
                exception.getClass().getSimpleName(), now);
        }
        return toVo(collectionMapper.selectById(collection.getCollectionId()));
    }

    /** 主动按原交易查询恢复线上结果。 */
    public CollectionVo recover(String orderNo, Long collectionId) {
        requireEnabled();
        MallOrder order = requireOwnedFull(orderNo, currentUserId());
        MallCollectionOrder collection = ownedOnline(order, collectionId);
        if (!CollectionStatusEnum.open(collection.getStatus())) {
            return toVo(collection);
        }
        MallCollectionGateway gateway = gateway(collection.getProvider());
        try {
            applyResult(collectionId, gateway.query(collection.getCollectionNo(), collection.getRequestId()));
        } catch (RuntimeException exception) {
            pending(collectionId, CollectionStatusEnum.RECOVERING.getCode(), "CHANNEL_RECOVERY_UNKNOWN",
                exception.getClass().getSimpleName(), MallTime.now());
        }
        return toVo(collectionMapper.selectById(collectionId));
    }

    /** 仅 Mock 渠道可用的本地成功模拟，正常渠道不能调用。 */
    public CollectionVo mockSuccess(String orderNo, Long collectionId) {
        if (!properties.isMockOnlineEnabled()) {
            throw new ServiceException("Mock线上全款渠道未开启");
        }
        MallOrder order = requireOwnedFull(orderNo, currentUserId());
        MallCollectionOrder collection = ownedOnline(order, collectionId);
        if (!com.folypay.mall.purchase.gateway.MockMallCollectionGateway.PROVIDER.equals(collection.getProvider())) {
            throw new ServiceException("只有Mock线上交易可模拟成功");
        }
        applyResult(collectionId, new MallCollectionGateway.Result("SUCCESS", "MOCK-" + collection.getCollectionNo(),
            true, collection.getAmount(), collection.getCurrency(), collection.getAmount(), MallTime.now(), null));
        return toVo(collectionMapper.selectById(collectionId));
    }

    /**
     * 仅接受渠道适配器验签后映射的结果，按最终状态幂等入账；未知和迟到中间态不回退成功。
     */
    public void applyResult(Long collectionId, MallCollectionGateway.Result result) {
        MallCollectionOrder current = collectionMapper.selectById(collectionId);
        if (current == null || !CollectionSourceEnum.ONLINE.getCode().equals(current.getSourceType())) {
            throw new ServiceException("线上收款交易不存在");
        }
        if (result == null || StringUtils.isBlank(result.status())) {
            pending(collectionId, CollectionStatusEnum.UNKNOWN.getCode(), "EMPTY_CHANNEL_RESULT", null, MallTime.now());
            return;
        }
        String status = result.status().trim().toUpperCase(java.util.Locale.ROOT);
        if ("SUCCESS".equals(status)) {
            if (CollectionStatusEnum.SUCCESS.getCode().equals(current.getStatus())) {
                return;
            }
            if (result.amount() == null || result.amount().compareTo(current.getAmount()) != 0
                || (!"MXN".equals(result.currency()) && !current.getCurrency().equals(result.currency()))
                || (result.receivedAmount() != null && result.receivedAmount().compareTo(current.getAmount()) != 0)
                || StringUtils.isBlank(result.channelTradeNo()) || !Boolean.TRUE.equals(result.finalFlag())) {
                pending(collectionId, CollectionStatusEnum.UNKNOWN.getCode(), "CHANNEL_RESULT_MISMATCH",
                    "渠道金额币种流水或最终标记不匹配", MallTime.now());
                return;
            }
            try {
                int done = collectionMapper.update(null, Wrappers.<MallCollectionOrder>lambdaUpdate()
                    .set(MallCollectionOrder::getStatus, CollectionStatusEnum.SUCCESS.getCode())
                    .set(MallCollectionOrder::getChannelTradeNo, result.channelTradeNo())
                    .set(MallCollectionOrder::getPaidAt, result.finalTime() == null ? MallTime.now() : result.finalTime())
                    .set(MallCollectionOrder::getSuccessLock, current.getOrderId())
                    .set(MallCollectionOrder::getUpdateTime, MallTime.now())
                    .setSql("version = version + 1")
                    .eq(MallCollectionOrder::getCollectionId, collectionId)
                    .ne(MallCollectionOrder::getStatus, CollectionStatusEnum.SUCCESS.getCode()));
                if (done == 1) {
                    lifecycleService.recompute(current.getOrderId(), "ONLINE_COLLECTION_SUCCESS",
                        current.getCollectionNo());
                }
            } catch (DuplicateKeyException exception) {
                pending(collectionId, CollectionStatusEnum.FAILED.getCode(), "同一订单出现第二笔渠道成功收款",
                    "DUPLICATE_SUCCESS_ATTEMPT", MallTime.now());
                lifecycleService.markException(current.getOrderId(), "DUPLICATE_COLLECTION_SUCCESS",
                    "ONLINE_COLLECTION_DUPLICATE", current.getCollectionNo());
            }
            return;
        }
        if (CollectionStatusEnum.SUCCESS.getCode().equals(current.getStatus())) {
            return;
        }
        String mapped = switch (status) {
            case "FAILED" -> CollectionStatusEnum.FAILED.getCode();
            case "EXPIRED" -> CollectionStatusEnum.EXPIRED.getCode();
            case "PROCESSING" -> CollectionStatusEnum.PROCESSING.getCode();
            case "UNKNOWN" -> CollectionStatusEnum.UNKNOWN.getCode();
            default -> CollectionStatusEnum.WAIT_PAY.getCode();
        };
        pending(collectionId, mapped, result.failureMessage(), null, MallTime.now());
    }

    private void pending(Long collectionId, String status, String message, String code, LocalDateTime now) {
        collectionMapper.update(null, Wrappers.<MallCollectionOrder>lambdaUpdate()
            .set(MallCollectionOrder::getStatus, status)
            .set(MallCollectionOrder::getFailureCode, code)
            .set(MallCollectionOrder::getFailureMessage, abbreviate(message))
            .set(MallCollectionOrder::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallCollectionOrder::getCollectionId, collectionId)
            .ne(MallCollectionOrder::getStatus, CollectionStatusEnum.SUCCESS.getCode()));
    }

    private MallCollectionOrder ownedOnline(MallOrder order, Long collectionId) {
        MallCollectionOrder collection = collectionMapper.selectById(collectionId);
        if (collection == null || !collection.getOrderId().equals(order.getOrderId())
            || !CollectionSourceEnum.ONLINE.getCode().equals(collection.getSourceType())) {
            throw new ServiceException("线上收款交易不存在");
        }
        return collection;
    }

    private MallOrder requireOwnedFull(String orderNo, Long customerId) {
        MallOrder order = StringUtils.isBlank(orderNo) ? null
            : orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        boolean supportedSource = order != null && (order.getPurchaseProcessId() != null
            || "STORE_ASSISTED".equals(order.getSource()));
        if (order == null || !customerId.equals(order.getUserId()) || !supportedSource
            || !PayTypeEnum.FULL.getCode().equals(order.getPayType())
            || OrderStatusEnum.CANCELLED.getCode().equals(order.getStatus())) {
            throw new ServiceException("全款订单不存在或已取消");
        }
        return order;
    }

    private MallCollectionGateway gateway(String provider) {
        return gateways.stream().filter(g -> provider.equals(g.providerCode())).findFirst()
            .orElseThrow(() -> new ServiceException("线上支付适配器不可用"));
    }

    private String abbreviate(String value) {
        if (value == null) return null;
        return value.length() > 500 ? value.substring(0, 500) : value;
    }

    private void requireEnabled() {
        if (!properties.isEnabled()) {
            throw new ServiceException("线上线下成交流程暂未开放");
        }
    }

    Long currentUserId() {
        return LoginHelper.getUserId();
    }

    private CollectionVo toVo(MallCollectionOrder c) {
        CollectionVo vo = new CollectionVo();
        vo.setCollectionId(c.getCollectionId());
        vo.setCollectionNo(c.getCollectionNo());
        vo.setOrderId(c.getOrderId());
        vo.setOrderNo(c.getOrderNo());
        vo.setCustomerUserId(c.getCustomerUserId());
        vo.setStoreId(c.getStoreId());
        vo.setSourceType(c.getSourceType());
        vo.setChannel(c.getChannel());
        vo.setProvider(c.getProvider());
        vo.setAmount(c.getAmount());
        vo.setCurrency(c.getCurrency());
        vo.setStatus(c.getStatus());
        vo.setRequestId(c.getRequestId());
        vo.setPaidAt(c.getPaidAt());
        vo.setFailureMessage(c.getFailureMessage());
        return vo;
    }
}
