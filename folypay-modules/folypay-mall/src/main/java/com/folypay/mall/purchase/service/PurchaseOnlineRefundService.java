package com.folypay.mall.purchase.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallCollectionOrder;
import com.folypay.mall.purchase.domain.MallCollectionRefund;
import com.folypay.mall.purchase.domain.bo.OfflineRefundRegisterBo;
import com.folypay.mall.purchase.domain.vo.RefundVo;
import com.folypay.mall.purchase.enums.CollectionSourceEnum;
import com.folypay.mall.purchase.gateway.MallCollectionGateway;
import com.folypay.mall.purchase.mapper.MallCollectionOrderMapper;
import com.folypay.mall.purchase.mapper.MallCollectionRefundMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/** 线上全款退款只接受渠道最终结果，原成功收款不可改删。 */
@Service
@RequiredArgsConstructor
public class PurchaseOnlineRefundService {

    private final MallOrderMapper orderMapper;
    private final MallCollectionOrderMapper collectionMapper;
    private final MallCollectionRefundMapper refundMapper;
    private final List<MallCollectionGateway> gateways;
    private final StoreAccessService accessService;

    @Transactional(rollbackFor = Exception.class)
    public RefundVo register(String orderNo, Long collectionId, OfflineRefundRegisterBo bo) {
        StoreSession session = accessService.require("store:collection:refund");
        MallOrder order = requireOwnedByStore(orderNo, session.storeId());
        MallCollectionOrder collection = collectionMapper.selectById(collectionId);
        if (collection == null || !collection.getOrderId().equals(order.getOrderId())
            || !CollectionSourceEnum.ONLINE.getCode().equals(collection.getSourceType())
            || !"SUCCESS".equals(collection.getStatus())) {
            throw new ServiceException("只有成功的线上全款收款可登记线上退款");
        }
        String channel = bo.getChannel().trim().toUpperCase(Locale.ROOT);
        String currency = bo.getCurrency().trim().toUpperCase(Locale.ROOT);
        MallCollectionRefund existing = refundMapper.lambda()
            .eq(MallCollectionRefund::getSourceType, CollectionSourceEnum.ONLINE.getCode())
            .eq(MallCollectionRefund::getRequestId, bo.getRequestId()).one();
        if (existing != null) {
            if (!existing.getCollectionId().equals(collectionId)
                || existing.getAmount().compareTo(bo.getAmount()) != 0
                || !existing.getCurrency().equals(currency) || !existing.getChannel().equals(channel)
                || !existing.getEvidenceRef().equals(bo.getEvidenceRef().trim())) {
                throw new ServiceException("相同退款请求号不能提交不同内容");
            }
            return toVo(existing);
        }
        if (!currency.equals(collection.getCurrency())) {
            throw new ServiceException("退款币种与原收款不一致");
        }
        BigDecimal reserved = refundMapper.lambda().eq(MallCollectionRefund::getCollectionId, collectionId)
            .in(MallCollectionRefund::getStatus, List.of("REGISTERED", "PROCESSING", "UNKNOWN", "SUCCESS"))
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
        refund.setSourceType(CollectionSourceEnum.ONLINE.getCode());
        refund.setChannel(channel);
        refund.setStatus("PROCESSING");
        refund.setRequestId(bo.getRequestId());
        refund.setEvidenceRef(bo.getEvidenceRef().trim());
        refund.setRegisteredByEmployeeId(session.employeeId());
        refund.setRegisteredAt(now);
        refund.setVersion(0);
        refund.setDelFlag("0");
        refund.setCreateTime(now);
        refundMapper.insert(refund);
        MallCollectionGateway gateway = gateways.stream()
            .filter(g -> g.providerCode().equals(collection.getProvider())).findFirst()
            .orElseThrow(() -> new ServiceException("线上退款适配器不可用"));
        try {
            applyResult(refund.getRefundId(), gateway.refund(new MallCollectionGateway.RefundRequest(
                refund.getRefundNo(), refund.getRequestId(), null, collection.getChannelTradeNo(),
                order.getOrderNo(), refund.getAmount(), refund.getCurrency(), collection.getChannel())));
        } catch (RuntimeException exception) {
            // 渠道结果未知时保留 PROCESSING，只能按原退款单恢复，不能再次登记重复退款。
            markUnknown(refund.getRefundId(), exception.getClass().getSimpleName());
        }
        return toVo(refundMapper.selectById(refund.getRefundId()));
    }

    /** 客户本人或授权门店只按原退款单恢复渠道结果。 */
    public RefundVo recover(String orderNo, Long refundId) {
        MallOrder order = orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || !order.getUserId().equals(LoginHelper.getUserId())) {
            throw new ServiceException("退款记录不存在");
        }
        MallCollectionRefund refund = refundMapper.selectById(refundId);
        if (refund == null || !refund.getOrderId().equals(order.getOrderId())
            || !CollectionSourceEnum.ONLINE.getCode().equals(refund.getSourceType())) {
            throw new ServiceException("线上退款记录不存在");
        }
        if ("SUCCESS".equals(refund.getStatus()) || "FAILED".equals(refund.getStatus())) {
            return toVo(refund);
        }
        MallCollectionOrder collection = collectionMapper.selectById(refund.getCollectionId());
        MallCollectionGateway gateway = gateways.stream()
            .filter(g -> g.providerCode().equals(collection.getProvider())).findFirst()
            .orElseThrow(() -> new ServiceException("线上退款适配器不可用"));
        try {
            applyResult(refundId, gateway.queryRefund(refund.getRefundNo(), refund.getRequestId()));
        } catch (RuntimeException exception) {
            markUnknown(refundId, exception.getClass().getSimpleName());
        }
        return toVo(refundMapper.selectById(refundId));
    }

    public void applyResult(Long refundId, MallCollectionGateway.Result result) {
        MallCollectionRefund refund = refundMapper.selectById(refundId);
        if (refund == null || !CollectionSourceEnum.ONLINE.getCode().equals(refund.getSourceType())) {
            throw new ServiceException("线上退款记录不存在");
        }
        if ("SUCCESS".equals(refund.getStatus())) {
            return;
        }
        LocalDateTime now = MallTime.now();
        if (result != null && result.status() != null && List.of("FAILED", "REJECTED").contains(result.status())) {
            markFailed(refundId, result.failureMessage());
            return;
        }
        if (result == null || !"SUCCESS".equals(result.status()) || !Boolean.TRUE.equals(result.finalFlag())
            || result.amount() == null || result.amount().compareTo(refund.getAmount()) != 0
            || !refund.getCurrency().equals(result.currency()) || result.channelTradeNo() == null
            || result.channelTradeNo().isBlank()) {
            markUnknown(refundId, result == null ? "EMPTY_REFUND_RESULT" : result.failureMessage());
            return;
        }
        refundMapper.update(null, Wrappers.<MallCollectionRefund>lambdaUpdate()
            .set(MallCollectionRefund::getStatus, "SUCCESS")
            .set(MallCollectionRefund::getChannelRefundNo, result.channelTradeNo())
            .set(MallCollectionRefund::getPaidAt, result.finalTime() == null ? now : result.finalTime())
            .set(MallCollectionRefund::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallCollectionRefund::getRefundId, refundId)
            .ne(MallCollectionRefund::getStatus, "SUCCESS"));
    }

    private void markUnknown(Long refundId, String message) {
        refundMapper.update(null, Wrappers.<MallCollectionRefund>lambdaUpdate()
            .set(MallCollectionRefund::getStatus, "PROCESSING")
            .set(MallCollectionRefund::getFailureMessage, message == null ? null : message.substring(0, Math.min(250, message.length())))
            .set(MallCollectionRefund::getUpdateTime, MallTime.now())
            .eq(MallCollectionRefund::getRefundId, refundId)
            .ne(MallCollectionRefund::getStatus, "SUCCESS"));
    }

    private void markFailed(Long refundId, String message) {
        refundMapper.update(null, Wrappers.<MallCollectionRefund>lambdaUpdate()
            .set(MallCollectionRefund::getStatus, "FAILED")
            .set(MallCollectionRefund::getFailureMessage, message == null ? "渠道退款失败"
                : message.substring(0, Math.min(250, message.length())))
            .set(MallCollectionRefund::getUpdateTime, MallTime.now())
            .setSql("version = version + 1")
            .eq(MallCollectionRefund::getRefundId, refundId)
            .ne(MallCollectionRefund::getStatus, "SUCCESS"));
    }

    private MallOrder requireOwnedByStore(String orderNo, Long storeId) {
        MallOrder order = orderNo == null ? null : orderMapper.lambda().eq(MallOrder::getOrderNo, orderNo).one();
        if (order == null || !storeId.equals(order.getStoreId()) || order.getPurchaseProcessId() == null
            || !PayTypeEnum.FULL.getCode().equals(order.getPayType())) {
            throw new ServiceException("全款流程订单不存在");
        }
        return order;
    }

    private RefundVo toVo(MallCollectionRefund r) {
        RefundVo vo = new RefundVo();
        vo.setRefundId(r.getRefundId());
        vo.setRefundNo(r.getRefundNo());
        vo.setCollectionId(r.getCollectionId());
        vo.setOrderId(r.getOrderId());
        vo.setAmount(r.getAmount());
        vo.setCurrency(r.getCurrency());
        vo.setSourceType(r.getSourceType());
        vo.setChannel(r.getChannel());
        vo.setStatus(r.getStatus());
        vo.setRequestId(r.getRequestId());
        vo.setRegisteredByEmployeeId(r.getRegisteredByEmployeeId());
        vo.setRegisteredAt(r.getRegisteredAt());
        vo.setPaidAt(r.getPaidAt());
        return vo;
    }
}
