package com.folypay.mall.store.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.lock.annotation.Lock4j;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.enums.OrderStatusEnum;
import com.folypay.mall.enums.PayTypeEnum;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.store.domain.MallOrderClaim;
import com.folypay.mall.store.domain.StoreOrderRequest;
import com.folypay.mall.store.mapper.MallOrderClaimMapper;
import com.folypay.mall.store.mapper.StoreOrderRequestMapper;
import com.folypay.system.api.RemoteUserService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/** 门店代客订单手机号认领与待认领提示。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StoreAssistedClaimService {
    private final MallOrderMapper orderMapper;
    private final MallOrderItemMapper orderItemMapper;
    private final MallOrderClaimMapper claimMapper;
    private final StoreOrderRequestMapper orderRequestMapper;
    private final List<StoreChannelAdapter> channelAdapters;
    private final StoreWorkbenchProperties properties;

    @DubboReference(check = false, timeout = 5000, retries = 0)
    private RemoteUserService remoteUserService;

    @Autowired(required = false)
    private PlatformTransactionManager transactionManager;

    @Autowired(required = false)
    private StoreAuditService auditService;

    @Data
    public static class PendingClaimItem {
        private String orderNo;
        private String storeName;
        private String goodsNameZh;
        private String goodsNameEs;
        private String goodsNameEn;
        private BigDecimal totalAmount;
        private String currency;
        private String payType;
        private LocalDateTime createTime;
    }

    @Data
    public static class ClaimResult {
        private String orderNo;
        private String payType;
        private String status;
        private String nextPath;
        private boolean idempotent;
    }

    /** 当前登录客户手机号匹配的待认领订单，不向非匹配客户展示。 */
    public List<PendingClaimItem> pendingForCurrentUser() {
        Long userId = LoginHelper.getUserId();
        String phone = userId == null ? null : remoteUserService.selectPhonenumberById(userId);
        if (StringUtils.isBlank(phone)) {
            return List.of();
        }
        StorePhoneNormalizer.PhoneIdentity identity;
        try {
            identity = StorePhoneNormalizer.normalize(phone);
        } catch (ServiceException exception) {
            return List.of();
        }
        List<MallOrder> orders = orderMapper.selectList(QueryBuilder.lambda(MallOrder.class)
            .eq(true, MallOrder::getSource, "STORE_ASSISTED")
            .isNull(true, MallOrder::getUserId)
            .eq(true, MallOrder::getClaimStatus, "UNCLAIMED")
            .eq(true, MallOrder::getContactPhoneHash, identity.hash())
            .orderByDesc(MallOrder::getOrderId).build());
        return orders.stream().map(this::toPendingItem).toList();
    }

    @Lock4j(keys = {"#orderNo"})
    @Transactional(rollbackFor = Exception.class)
    public ClaimResult claim(String orderNo, String requestId) {
        if (StringUtils.isBlank(requestId) || requestId.length() > 64) {
            throw new ServiceException("认领请求号不能为空");
        }
        Long userId = requiredCurrentUserId();
        String phone = remoteUserService.selectPhonenumberById(userId);
        if (StringUtils.isBlank(phone)) {
            throw new ServiceException("订单不存在或无权访问");
        }
        StorePhoneNormalizer.PhoneIdentity identity;
        try {
            identity = StorePhoneNormalizer.normalize(phone);
        } catch (ServiceException exception) {
            throw new ServiceException("订单不存在或无权访问");
        }
        MallOrder order = StringUtils.isBlank(orderNo) ? null
            : orderMapper.selectOne(QueryBuilder.lambda(MallOrder.class)
                .eq(true, MallOrder::getOrderNo, orderNo).build());
        if (order == null || !"STORE_ASSISTED".equals(order.getSource())
            || !identity.hash().equals(order.getContactPhoneHash())) {
            throw new ServiceException("订单不存在或无权访问");
        }
        MallOrderClaim existing = claimMapper.selectOne(QueryBuilder.lambda(MallOrderClaim.class)
            .eq(true, MallOrderClaim::getOrderId, order.getOrderId()).build());
        if (existing != null) {
            if (!userId.equals(existing.getClaimedUserId())) {
                throw new ServiceException("订单不存在或无权访问");
            }
            return result(order, true);
        }
        if (order.getUserId() != null) {
            if (!userId.equals(order.getUserId())) {
                throw new ServiceException("订单不存在或无权访问");
            }
            return result(order, true);
        }
        int updated = orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getUserId, userId)
            .set(MallOrder::getClaimStatus, "CLAIMED")
            .eq(MallOrder::getOrderId, order.getOrderId())
            .eq(MallOrder::getSource, "STORE_ASSISTED")
            .isNull(MallOrder::getUserId));
        if (updated != 1) {
            MallOrder current = orderMapper.selectById(order.getOrderId());
            if (current != null && userId.equals(current.getUserId())) {
                return result(current, true);
            }
            throw new ServiceException("订单已被其他账号认领或不存在");
        }
        MallOrderClaim claim = new MallOrderClaim();
        claim.setClaimId(IdWorker.getId());
        claim.setOrderId(order.getOrderId());
        claim.setStoreId(order.getStoreId());
        claim.setPhoneHash(identity.hash());
        claim.setClaimedUserId(userId);
        claim.setClaimRequestId(requestId);
        claim.setStatus("CLAIMED");
        claim.setCreateTime(MallTime.now());
        try {
            claimMapper.insert(claim);
        } catch (RuntimeException exception) {
            MallOrderClaim concurrent = claimMapper.selectOne(QueryBuilder.lambda(MallOrderClaim.class)
                .eq(true, MallOrderClaim::getOrderId, order.getOrderId()).build());
            if (concurrent == null || !userId.equals(concurrent.getClaimedUserId())) {
                throw exception;
            }
        }
        orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getClaimStatus, "CLAIMED")
            .eq(MallOrder::getOrderId, order.getOrderId())
            .eq(MallOrder::getUserId, userId));
        order.setUserId(userId);
        order.setClaimStatus("CLAIMED");
        prepareFoalOrder(order);
        if (auditService != null) {
            auditService.record(new StoreSession(null, order.getStoreId(), Set.of()), order.getOrderId(),
                requestId, "CLAIM", null, "UNCLAIMED", "CLAIMED", null,
                "phoneMatched=true,payType=" + order.getPayType());
        }
        registerFoalOrderAfterCommit(order);
        return result(order, false);
    }

    private ClaimResult result(MallOrder order, boolean idempotent) {
        ClaimResult result = new ClaimResult();
        result.setOrderNo(order.getOrderNo());
        result.setPayType(order.getPayType());
        result.setStatus(order.getStatus());
        result.setIdempotent(idempotent);
        result.setNextPath(PayTypeEnum.INSTALLMENT.getCode().equals(order.getPayType())
            ? "/shop/purchase/credit/" + order.getOrderNo()
            : "/shop/orders/" + order.getOrderId());
        return result;
    }

    /** 认领事务内落持久化请求行，JVM 在提交后崩溃时也可由原请求号恢复。 */
    private void prepareFoalOrder(MallOrder order) {
        if (!"FOAL".equalsIgnoreCase(properties.getEmployeeChannel())
            || StringUtils.isBlank(order.getStoreRequestId())) {
            return;
        }
        foalAdapter().prepareOrder(order.getOrderNo(), order.getStoreRequestId());
    }

    private StoreChannelAdapter foalAdapter() {
        return channelAdapters.stream()
            .filter(item -> "FOAL".equals(item.channel())).findFirst()
            .orElseThrow(() -> new ServiceException("FOAL渠道适配未启用"));
    }

    /** FOAL 渠道启用时延迟到认领后再以原门店请求号建 FOAL 单。 */
    private void registerFoalOrderAfterCommit(MallOrder order) {
        if (!"FOAL".equalsIgnoreCase(properties.getEmployeeChannel())
            || StringUtils.isBlank(order.getStoreRequestId())) {
            return;
        }
        Runnable dispatch = () -> inNewTransaction(() -> {
            try {
                foalAdapter().createOrder(order.getOrderNo(), order.getStoreRequestId());
            } catch (RuntimeException exception) {
                log.warn("代客订单认领后FOAL建单待原请求恢复,orderNo={},error={}", order.getOrderNo(),
                    exception.getClass().getSimpleName());
            }
        });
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

    private void inNewTransaction(Runnable action) {
        if (transactionManager == null) {
            action.run();
            return;
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.executeWithoutResult(status -> action.run());
    }

    private PendingClaimItem toPendingItem(MallOrder order) {
        PendingClaimItem item = new PendingClaimItem();
        item.setOrderNo(order.getOrderNo());
        item.setStoreName(StringUtils.blankToDefault(order.getStoreNameEs(), order.getStoreNameZh()));
        item.setTotalAmount(order.getTotalAmount());
        item.setCurrency(order.getCurrency());
        item.setPayType(order.getPayType());
        item.setCreateTime(order.getCreateTime());
        List<MallOrderItem> items = orderItemMapper.selectList(QueryBuilder.lambda(MallOrderItem.class)
            .eq(true, MallOrderItem::getOrderId, order.getOrderId()).build());
        if (!items.isEmpty()) {
            MallOrderItem first = items.getFirst();
            item.setGoodsNameZh(first.getGoodsNameZh());
            item.setGoodsNameEs(first.getGoodsNameEs());
            item.setGoodsNameEn(first.getGoodsNameEn());
        }
        return item;
    }

    private Long requiredCurrentUserId() {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            throw new ServiceException("请先登录");
        }
        return userId;
    }

    /** 保留供测试校验手机号哈希匹配。 */
    public static boolean phoneMatches(MallOrder order, String rawPhone) {
        return order != null && StringUtils.isNotBlank(order.getContactPhoneHash())
            && order.getContactPhoneHash().equals(DigestUtil.sha256Hex(StorePhoneNormalizer.normalize(rawPhone).normalized()));
    }
}
