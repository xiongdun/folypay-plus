package com.folypay.mall.purchase.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.RemoteCreditDraftCreateBo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.credit.MallCreditService;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.purchase.domain.MallPurchaseOutbox;
import com.folypay.mall.purchase.mapper.MallPurchaseOutboxMapper;
import com.folypay.mall.service.impl.MallOrderServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 商城流程 Outbox 投递器。命令失败保留原请求号重试，不生成新的授信草稿或用信请求。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PurchaseOutboxDispatcher {

    private static final int MAX_ATTEMPTS = 20;

    private final MallPurchaseOutboxMapper outboxMapper;
    private final MallOrderMapper orderMapper;
    private final MallOrderItemMapper itemMapper;
    private final MallGoodsMapper goodsMapper;
    private final MallCreditService mallCreditService;
    private final MallInstallmentProperties installmentProperties;
    private final MallOrderServiceImpl orderService;
    private final PurchaseProcessLifecycleService lifecycleService;
    private final JsonMapper jsonMapper;

    /** 提交后异步尝试一次；崩溃或失败仍由定时补偿使用原命令恢复。 */
    public void dispatchAfterCommit(Long outboxId) {
        Runnable task = () -> {
            try {
                dispatchOne(outboxId);
            } catch (RuntimeException exception) {
                log.warn("商城流程Outbox提交后首次投递未完成,outboxId={},error={}", outboxId, errorText(exception));
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            task.run();
        }
    }

    /** 补偿有限批次待投递命令。 */
    public int dispatchPending(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 200));
        LocalDateTime now = MallTime.now();
        List<MallPurchaseOutbox> due = outboxMapper.lambda()
            .eq(MallPurchaseOutbox::getStatus, "PENDING")
            .le(MallPurchaseOutbox::getNextRetryTime, now)
            .orderByAsc(MallPurchaseOutbox::getOutboxId).last("limit " + limit).list();
        int processed = 0;
        for (MallPurchaseOutbox outbox : due) {
            try {
                dispatchOne(outbox.getOutboxId());
                processed++;
            } catch (RuntimeException exception) {
                log.warn("商城流程Outbox补偿未完成,outboxId={},error={}", outbox.getOutboxId(), errorText(exception));
            }
        }
        return processed;
    }

    /**
     * 客户打开授信页时按订单恢复未完成的授信草稿命令，沿用原请求号避免重复建档。
     */
    public boolean recoverCreditDraft(Long orderId) {
        if (orderId == null) {
            return false;
        }
        MallPurchaseOutbox outbox = outboxMapper.lambda()
            .eq(MallPurchaseOutbox::getAggregateType, "ORDER")
            .eq(MallPurchaseOutbox::getAggregateId, orderId)
            .eq(MallPurchaseOutbox::getEventType, "CREDIT_DRAFT_REQUESTED")
            .orderByDesc(MallPurchaseOutbox::getOutboxId)
            .last("limit 1").one();
        if (outbox == null || "SUCCESS".equals(outbox.getStatus())) {
            return false;
        }
        LocalDateTime now = MallTime.now();
        if ("PENDING".equals(outbox.getStatus())) {
            if (outbox.getNextRetryTime() != null && outbox.getNextRetryTime().isAfter(now)) {
                return false;
            }
        } else if ("DEAD".equals(outbox.getStatus())) {
            int reset = outboxMapper.update(null, Wrappers.<MallPurchaseOutbox>lambdaUpdate()
                .set(MallPurchaseOutbox::getStatus, "PENDING")
                .set(MallPurchaseOutbox::getAttemptCount, 0)
                .set(MallPurchaseOutbox::getNextRetryTime, now)
                .set(MallPurchaseOutbox::getUpdateTime, now)
                .setSql("version = version + 1")
                .eq(MallPurchaseOutbox::getOutboxId, outbox.getOutboxId())
                .eq(MallPurchaseOutbox::getStatus, "DEAD"));
            if (reset != 1) {
                return false;
            }
        } else if ("PROCESSING".equals(outbox.getStatus())
            && outbox.getUpdateTime() != null && outbox.getUpdateTime().isBefore(now.minusMinutes(2))) {
            int reset = outboxMapper.update(null, Wrappers.<MallPurchaseOutbox>lambdaUpdate()
                .set(MallPurchaseOutbox::getStatus, "PENDING")
                .set(MallPurchaseOutbox::getNextRetryTime, now)
                .set(MallPurchaseOutbox::getUpdateTime, now)
                .setSql("version = version + 1")
                .eq(MallPurchaseOutbox::getOutboxId, outbox.getOutboxId())
                .eq(MallPurchaseOutbox::getStatus, "PROCESSING")
                .eq(MallPurchaseOutbox::getVersion, outbox.getVersion()));
            if (reset != 1) {
                return false;
            }
        } else {
            return false;
        }
        try {
            dispatchOne(outbox.getOutboxId());
            return true;
        } catch (RuntimeException exception) {
            log.warn("商城流程Outbox按订单恢复未完成,orderId={},outboxId={},error={}", orderId,
                outbox.getOutboxId(), errorText(exception));
            return false;
        }
    }

    /**
     * 以条件更新抢占命令，只有抢占成功者执行远程事实。
     */
    public void dispatchOne(Long outboxId) {
        MallPurchaseOutbox outbox = outboxMapper.selectById(outboxId);
        if (outbox == null || !"PENDING".equals(outbox.getStatus())) {
            return;
        }
        LocalDateTime now = MallTime.now();
        int claimed = outboxMapper.update(null, Wrappers.<MallPurchaseOutbox>lambdaUpdate()
            .set(MallPurchaseOutbox::getStatus, "PROCESSING")
            .set(MallPurchaseOutbox::getUpdateTime, now)
            .setSql("version = version + 1")
            .eq(MallPurchaseOutbox::getOutboxId, outboxId)
            .eq(MallPurchaseOutbox::getStatus, "PENDING")
            .eq(MallPurchaseOutbox::getVersion, outbox.getVersion()));
        if (claimed != 1) {
            return;
        }
        try {
            Map<String, Object> payload = jsonMapper.readValue(outbox.getPayloadJson(),
                new TypeReference<Map<String, Object>>() { });
            switch (outbox.getEventType()) {
                case "CREDIT_DRAFT_REQUESTED" -> requestCreditDraft(outbox, payload);
                case "LOAN_REQUESTED" -> requestLoan(outbox, payload);
                default -> throw new ServiceException("不支持的流程Outbox事件");
            }
            finish(outboxId, null);
        } catch (RuntimeException exception) {
            retryOrDead(outboxId, attempt(outbox), exception);
            throw exception;
        }
    }

    private void requestCreditDraft(MallPurchaseOutbox outbox, Map<String, Object> payload) {
        Long orderId = longValue(payload.get("orderId"));
        MallOrder order = orderMapper.selectById(orderId);
        if (order == null || !outbox.getAggregateId().equals(orderId)) {
            throw new ServiceException("流程订单不存在");
        }
        List<MallOrderItem> items = itemMapper.lambda().eq(MallOrderItem::getOrderId, orderId)
            .orderByAsc(MallOrderItem::getOrderItemId).list();
        if (items.isEmpty()) {
            throw new ServiceException("订单明细不存在");
        }
        MallGoods goods = goodsMapper.selectById(items.getFirst().getGoodsId());
        RemoteCreditDraftCreateBo request = new RemoteCreditDraftCreateBo();
        request.setRequestId(order.getOrderNo());
        request.setCustomerUserId(order.getUserId());
        request.setMallOrderNo(order.getOrderNo());
        request.setApplication(draftApplication(order, goods, payload));
        RemoteCreditVersionVo result = mallCreditService.createCreditDraft(request);
        if (result == null || StringUtils.isBlank(result.getApplyNo())
            || !order.getOrderNo().equals(result.getMallOrderNo())
            || !order.getUserId().equals(result.getCustomerUserId())) {
            throw new ServiceException("授信草稿回执归属不匹配");
        }
        orderMapper.update(null, Wrappers.<MallOrder>lambdaUpdate()
            .set(MallOrder::getCreditApplyNo, result.getApplyNo())
            .eq(MallOrder::getOrderId, orderId)
            .isNull(MallOrder::getCreditApplyNo));
    }

    private RemoteApplyMessage draftApplication(MallOrder order, MallGoods goods, Map<String, Object> payload) {
        RemoteApplyMessage message = new RemoteApplyMessage();
        ApplyHeader header = new ApplyHeader();
        header.setSeqNo(order.getOrderNo());
        header.setPartnerReqNo(order.getOrderNo());
        header.setChannel("MALL");
        message.setHeader(header);
        ApplyInfo applyInfo = new ApplyInfo();
        applyInfo.setProductId(installmentProperties.requireProductId());
        applyInfo.setApplyAmount(order.getInstallmentAmount());
        applyInfo.setCurrency(order.getCurrency());
        applyInfo.setApplyTerm(order.getInstallmentTerm());
        applyInfo.setPurpose("分期购买");
        applyInfo.setDownPayment(order.getDownPayment());
        applyInfo.setGoodsPrice(order.getTotalAmount());
        applyInfo.setGoodsId(goods == null ? null : goods.getGoodsId());
        applyInfo.setGoodsName(goods == null ? null : goods.getNameEs());
        applyInfo.setMallOrderNo(order.getOrderNo());
        message.setApplyInfo(applyInfo);
        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setDocumentType(stringValue(payload.get("documentType")));
        customer.setDocumentNumber(stringValue(payload.get("documentNumber")));
        customer.setCustomerName(order.getContactName());
        customer.setMobile(order.getContactPhone());
        customer.setLang("es");
        message.setCustomerInfo(customer);
        return message;
    }

    private void requestLoan(MallPurchaseOutbox outbox, Map<String, Object> payload) {
        MallOrder order = orderMapper.selectById(outbox.getAggregateId());
        String requestId = stringValue(payload.get("loanRequestId"));
        if (order == null || !order.getOrderNo().equals(stringValue(payload.get("orderNo")))
            || !requestId.equals(order.getLoanRequestId())) {
            throw new ServiceException("流程用信命令与订单请求号不一致");
        }
        RemoteLoanApplyVo result = mallCreditService.applyInstallmentLoan(order);
        if (result != null) {
            orderService.applyLoanResult(order.getOrderNo(), requestId, result.getStatus(), result.getBillNo(),
                result.getMessage());
            lifecycleService.recompute(order.getOrderId(), "LOAN_RESULT", requestId);
        }
    }

    private void finish(Long outboxId, String error) {
        outboxMapper.update(null, Wrappers.<MallPurchaseOutbox>lambdaUpdate()
            .set(MallPurchaseOutbox::getStatus, "SUCCESS")
            .set(MallPurchaseOutbox::getLastError, error)
            .set(MallPurchaseOutbox::getNextRetryTime, null)
            .set(MallPurchaseOutbox::getUpdateTime, MallTime.now())
            .setSql("version = version + 1")
            .eq(MallPurchaseOutbox::getOutboxId, outboxId));
    }

    private void retryOrDead(Long outboxId, int attempt, RuntimeException exception) {
        String error = errorText(exception);
        if (error.length() > 500) {
            error = error.substring(0, 500);
        }
        boolean dead = attempt >= MAX_ATTEMPTS;
        outboxMapper.update(null, Wrappers.<MallPurchaseOutbox>lambdaUpdate()
            .set(MallPurchaseOutbox::getStatus, dead ? "DEAD" : "PENDING")
            .set(MallPurchaseOutbox::getAttemptCount, attempt + 1)
            .set(MallPurchaseOutbox::getLastError, error)
            .set(MallPurchaseOutbox::getNextRetryTime, dead ? null : MallTime.now().plusSeconds(30))
            .set(MallPurchaseOutbox::getUpdateTime, MallTime.now())
            .setSql("version = version + 1")
            .eq(MallPurchaseOutbox::getOutboxId, outboxId));
    }

    private int attempt(MallPurchaseOutbox outbox) {
        MallPurchaseOutbox current = outboxMapper.selectById(outbox.getOutboxId());
        return current == null || current.getAttemptCount() == null ? 0 : current.getAttemptCount();
    }

    private Long longValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return value == null ? null : Long.valueOf(value.toString());
    }

    private String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    private String errorText(RuntimeException exception) {
        return StringUtils.blankToDefault(exception.getMessage(), exception.getClass().getSimpleName());
    }
}
