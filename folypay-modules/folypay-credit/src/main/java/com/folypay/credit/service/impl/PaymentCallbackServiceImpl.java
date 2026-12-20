package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.config.properties.CreditPaymentProperties;
import com.folypay.credit.core.payment.CashierCallbackVerifier;
import com.folypay.credit.core.payment.PaymentCallbackEnvelope;
import com.folypay.credit.core.payment.PaymentCallbackOutcome;
import com.folypay.credit.core.payment.PaymentCallbackRejectedException;
import com.folypay.credit.core.payment.PaymentChannelResponse;
import com.folypay.credit.core.payment.PaymentPayloadCipher;
import com.folypay.credit.core.payment.PaymentPrivacy;
import com.folypay.credit.core.payment.PaymentStateMachine;
import com.folypay.credit.domain.CreditPaymentEvent;
import com.folypay.credit.domain.CreditPaymentOrder;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.domain.vo.CreditPaymentOrderVo;
import com.folypay.credit.mapper.CreditPaymentEventMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.service.IPaymentApplicationService;
import com.folypay.credit.service.IPaymentCallbackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 回调事件先行持久化，再经统一支付应用服务恢复同一交易；重复/乱序不改终态。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentCallbackServiceImpl implements IPaymentCallbackService {

    private final CashierCallbackVerifier verifier;
    private final CreditPaymentProperties properties;
    private final PaymentPayloadCipher payloadCipher;
    private final CreditPaymentEventMapper eventMapper;
    private final CreditPaymentOrderMapper orderMapper;
    private final LoanContractMapper loanContractMapper;
    private final IPaymentApplicationService paymentApplicationService;
    private final JsonMapper jsonMapper;

    @Override
    public PaymentCallbackOutcome acceptCashier(byte[] rawBody, Map<String, String> headers) {
        PaymentCallbackEnvelope envelope;
        try {
            envelope = verifier.verify(rawBody, headers);
        } catch (PaymentCallbackRejectedException exception) {
            return rejected(exception.getHttpStatus(), exception.getReason());
        }
        CreditPaymentEvent existing = eventMapper.selectOne(Wrappers.<CreditPaymentEvent>lambdaQuery()
            .eq(CreditPaymentEvent::getChannel, envelope.getChannel())
            .eq(CreditPaymentEvent::getEventId, envelope.getEventId()));
        if (existing != null) {
            if (!Objects.equals(existing.getPayloadHash(), envelope.getPayloadHash())
                || !Objects.equals(existing.getMerchantId(), envelope.getMerchantId())) {
                return rejected(409, "CALLBACK_EVENT_ID_CONFLICT");
            }
            CreditPaymentEvent processed = processEvent(existing.getEventPk());
            return outcome(processed, true);
        }
        CreditPaymentEvent nonceOwner = eventMapper.selectOne(Wrappers.<CreditPaymentEvent>lambdaQuery()
            .eq(CreditPaymentEvent::getChannel, envelope.getChannel())
            .eq(CreditPaymentEvent::getMerchantId, envelope.getMerchantId())
            .eq(CreditPaymentEvent::getNonce, envelope.getNonce()));
        if (nonceOwner != null && !Objects.equals(nonceOwner.getPayloadHash(), envelope.getPayloadHash())) {
            return rejected(409, "CALLBACK_NONCE_REPLAY");
        }
        LocalDateTime now = LocalDateTime.now();
        CreditPaymentEvent event = new CreditPaymentEvent();
        event.setEventPk(IdWorker.getId());
        event.setEventId(envelope.getEventId());
        event.setChannel(envelope.getChannel());
        event.setProvider("CASHIER");
        event.setMerchantId(envelope.getMerchantId());
        event.setNonce(envelope.getNonce());
        event.setEventType(StringUtils.blankToDefault(envelope.getEventType(), "PAYMENT_PROCESSING"));
        event.setChannelTradeNo(envelope.getChannelTradeNo());
        event.setMerchantOrderNo(envelope.getMerchantOrderNo());
        event.setBusinessRequestNo(envelope.getBusinessRequestNo());
        event.setBillNo(envelope.getBillNo());
        try {
            event.setPayloadData(payloadCipher.encrypt(new String(rawBody, StandardCharsets.UTF_8)));
        } catch (RuntimeException exception) {
            log.error("支付回调报文加密配置不可用 eventId={}", PaymentPrivacy.safe(envelope.getEventId(), 32));
            return rejected(503, "CALLBACK_PAYLOAD_STORAGE_UNAVAILABLE");
        }
        event.setPayloadHash(envelope.getPayloadHash());
        event.setSignatureHash(envelope.getSignatureHash());
        event.setVerifiedFlag("Y");
        event.setEventStatus(StringUtils.blankToDefault(envelope.getRawChannelStatus(), "UNKNOWN"));
        event.setEventTime(envelope.getEventTime() == null ? now : envelope.getEventTime());
        event.setReceivedTime(now);
        event.setStatus("RECEIVED");
        event.setOwnership("UNKNOWN");
        event.setRetryCount(0);
        event.setVersion(0);
        event.setCreateTime(now);
        event.setUpdateTime(now);
        routeOwnership(event, envelope);
        try {
            eventMapper.insert(event);
        } catch (DuplicateKeyException exception) {
            existing = eventMapper.selectOne(Wrappers.<CreditPaymentEvent>lambdaQuery()
                .eq(CreditPaymentEvent::getChannel, envelope.getChannel())
                .eq(CreditPaymentEvent::getEventId, envelope.getEventId()));
            if (existing == null) {
                CreditPaymentEvent replay = eventMapper.selectOne(Wrappers.<CreditPaymentEvent>lambdaQuery()
                    .eq(CreditPaymentEvent::getChannel, envelope.getChannel())
                    .eq(CreditPaymentEvent::getMerchantId, envelope.getMerchantId())
                    .eq(CreditPaymentEvent::getNonce, envelope.getNonce()));
                if (replay != null) {
                    return rejected(409, "CALLBACK_NONCE_REPLAY");
                }
                return rejected(503, "CALLBACK_PERSIST_CONFLICT");
            }
            return outcome(processEvent(existing.getEventPk()), true);
        }
        return outcome(processEvent(event.getEventPk()), false);
    }

    @Override
    public int recoverPendingEvents(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        List<CreditPaymentEvent> pending = eventMapper.selectList(Wrappers.<CreditPaymentEvent>lambdaQuery()
            .in(CreditPaymentEvent::getStatus, "RECEIVED", "PROCESSING")
            .eq(CreditPaymentEvent::getVerifiedFlag, "Y")
            .orderByAsc(CreditPaymentEvent::getEventPk)
            .last("limit " + limit));
        int completed = 0;
        for (CreditPaymentEvent event : pending) {
            try {
                CreditPaymentEvent result = processEvent(event.getEventPk());
                if (!"RECEIVED".equals(result.getStatus()) && !"PROCESSING".equals(result.getStatus())) {
                    completed++;
                }
            } catch (RuntimeException exception) {
                log.warn("支付事件恢复失败 eventPk={} code={}",
                    event.getEventPk(), PaymentPrivacy.errorCode(exception));
            }
        }
        return completed;
    }

    private void routeOwnership(CreditPaymentEvent event, PaymentCallbackEnvelope envelope) {
        LocalDateTime now = LocalDateTime.now();
        if (StringUtils.isNotBlank(properties.getCallbackVersion())
            && !properties.getCallbackVersion().equals(envelope.getCallbackVersion())
            && !properties.getLegacyCallbackVersions().contains(envelope.getCallbackVersion())) {
            event.setOwnership("UNKNOWN");
            event.setStatus("EXCEPTION");
            event.setErrorCode("CALLBACK_VERSION_UNSUPPORTED");
            event.setProcessedTime(now);
            return;
        }
        if (properties.getLegacyCallbackVersions().contains(envelope.getCallbackVersion())) {
            event.setOwnership("LEGACY");
            event.setStatus("IGNORED_LEGACY");
            event.setErrorCode("LEGACY_CALLBACK_VERSION");
            event.setProcessedTime(now);
            return;
        }
        if (properties.getLegacyMerchants().contains(envelope.getMerchantId())) {
            event.setOwnership("LEGACY");
            event.setStatus("IGNORED_LEGACY");
            event.setErrorCode("LEGACY_OWNED");
            event.setProcessedTime(now);
            return;
        }
        CreditPaymentOrder order = locateOrder(envelope);
        if (order == null) {
            event.setOwnership("UNKNOWN");
            event.setStatus("EXCEPTION");
            event.setErrorCode("OWNERSHIP_UNKNOWN");
            event.setProcessedTime(now);
            return;
        }
        if (!Objects.equals(order.getMerchantId(), envelope.getMerchantId())
            || !Objects.equals(order.getChannel(), envelope.getChannel())
            || StringUtils.isNotBlank(envelope.getBusinessRequestNo())
            && !Objects.equals(order.getBusinessRequestNo(), envelope.getBusinessRequestNo())
            || StringUtils.isNotBlank(envelope.getMerchantOrderNo())
            && !matchesOrderReference(order, envelope.getMerchantOrderNo())
            || StringUtils.isNotBlank(order.getChannelTradeNo())
            && StringUtils.isNotBlank(envelope.getChannelTradeNo())
            && !Objects.equals(order.getChannelTradeNo(), envelope.getChannelTradeNo())) {
            event.setOwnership("UNKNOWN");
            event.setStatus("EXCEPTION");
            event.setErrorCode("OWNERSHIP_CONFLICT");
            event.setProcessedTime(now);
            return;
        }
        event.setOwnership("NEW");
        event.setPaymentOrderId(order.getPaymentOrderId());
    }

    private CreditPaymentOrder locateOrder(PaymentCallbackEnvelope envelope) {
        CreditPaymentOrder order = null;
        if (StringUtils.isNotBlank(envelope.getChannelTradeNo())) {
            order = orderMapper.selectOne(Wrappers.<CreditPaymentOrder>lambdaQuery()
                .eq(CreditPaymentOrder::getChannel, envelope.getChannel())
                .eq(CreditPaymentOrder::getMerchantId, envelope.getMerchantId())
                .eq(CreditPaymentOrder::getChannelTradeNo, envelope.getChannelTradeNo()));
            if (order != null) {
                return order;
            }
        }
        if (StringUtils.isNotBlank(envelope.getMerchantOrderNo())) {
            order = orderMapper.selectOne(Wrappers.<CreditPaymentOrder>lambdaQuery()
                .eq(CreditPaymentOrder::getPaymentNo, envelope.getMerchantOrderNo()));
            if (order != null) {
                return unambiguous(order, envelope);
            }
        }
        if (StringUtils.isNotBlank(envelope.getBusinessRequestNo())) {
            List<CreditPaymentOrder> matches = orderMapper.selectList(Wrappers.<CreditPaymentOrder>lambdaQuery()
                .eq(CreditPaymentOrder::getBusinessRequestNo, envelope.getBusinessRequestNo())
                .eq(CreditPaymentOrder::getChannel, envelope.getChannel())
                .eq(CreditPaymentOrder::getMerchantId, envelope.getMerchantId()));
            if (matches.size() == 1) {
                return matches.getFirst();
            }
        }
        if (StringUtils.isNotBlank(envelope.getBillNo())) {
            LoanContract contract = loanContractMapper.selectOne(Wrappers.<LoanContract>lambdaQuery()
                .eq(LoanContract::getBillNo, envelope.getBillNo()));
            if (contract != null) {
                List<CreditPaymentOrder> matches = orderMapper.selectList(Wrappers.<CreditPaymentOrder>lambdaQuery()
                    .eq(CreditPaymentOrder::getLoanContractId, contract.getLoanContractId())
                    .eq(CreditPaymentOrder::getChannel, envelope.getChannel())
                    .eq(CreditPaymentOrder::getMerchantId, envelope.getMerchantId()));
                if (matches.size() == 1) {
                    return matches.getFirst();
                }
            }
        }
        return null;
    }

    private CreditPaymentOrder unambiguous(CreditPaymentOrder order, PaymentCallbackEnvelope envelope) {
        return Objects.equals(order.getChannel(), envelope.getChannel())
            && Objects.equals(order.getMerchantId(), envelope.getMerchantId()) ? order : null;
    }

    private boolean matchesOrderReference(CreditPaymentOrder order, String value) {
        return Objects.equals(order.getPaymentNo(), value)
            || Objects.equals(order.getBusinessRequestNo(), value)
            || Objects.equals(order.getBusinessNo(), value)
            || Objects.equals(order.getMallOrderNo(), value);
    }

    private CreditPaymentEvent processEvent(Long eventPk) {
        CreditPaymentEvent event = eventMapper.selectById(eventPk);
        if (event == null || !"Y".equals(event.getVerifiedFlag())) {
            return event;
        }
        if (!"RECEIVED".equals(event.getStatus()) && !"PROCESSING".equals(event.getStatus())) {
            return event;
        }
        if (!"NEW".equals(event.getOwnership()) || event.getPaymentOrderId() == null) {
            return event;
        }
        LocalDateTime now = LocalDateTime.now();
        if ("RECEIVED".equals(event.getStatus())) {
            event.setStatus("PROCESSING");
            event.setUpdateTime(now);
            if (eventMapper.updateById(event) == 0) {
                return eventMapper.selectById(eventPk);
            }
        }
        CreditPaymentOrder order = orderMapper.selectById(event.getPaymentOrderId());
        if (order == null) {
            return finish(event, "EXCEPTION", "OWNERSHIP_UNKNOWN", "支付交易不存在", now);
        }
        PaymentChannelResponse response = toChannelResponse(event);
        try {
            CreditPaymentOrderVo applied = paymentApplicationService.recordExternalResult(
                order.getPaymentOrderId(), "CALLBACK", "EVENT:" + event.getEventPk(),
                event.getPayloadHash(), response, 0L);
            String incoming = PaymentStateMachine.normalizeProviderStatus(event.getEventStatus());
            if (PaymentStateMachine.terminal(applied.getStatus())
                && !PaymentStateMachine.terminal(incoming)) {
                return finish(event, "IGNORED_STALE", "STALE_STATUS",
                    "成功/失败终态后忽略较早中间态", now);
            }
            if (PaymentStateMachine.terminal(applied.getStatus())
                && !Objects.equals(applied.getStatus(), incoming)) {
                event.setRetryCount(n(event.getRetryCount()) + 1);
                return finish(event, "EXCEPTION", "TERMINAL_CONFLICT",
                    "交易已有不同终态,保留原终态并转人工核对", now);
            }
            String errorCode = "FAILED".equals(applied.getLocalPostingStatus())
                ? "LOCAL_POSTING_FAILED" : null;
            return finish(event, "PROCESSED", errorCode,
                errorCode == null ? null : PaymentPrivacy.safe(applied.getPostingError(), 500), now);
        } catch (RuntimeException exception) {
            event.setStatus("RECEIVED");
            event.setRetryCount(n(event.getRetryCount()) + 1);
            event.setErrorCode("LOCAL_RECOVERY_RETRYABLE");
            event.setErrorMessage(PaymentPrivacy.errorMessage(exception));
            event.setUpdateTime(now);
            eventMapper.updateById(event);
            log.warn("支付事件本地处理失败 eventPk={} code={}",
                eventPk, PaymentPrivacy.errorCode(exception));
            return event;
        }
    }

    private CreditPaymentEvent finish(CreditPaymentEvent event, String status, String errorCode,
                                      String errorMessage, LocalDateTime now) {
        event.setStatus(status);
        event.setErrorCode(errorCode);
        event.setErrorMessage(truncate(errorMessage, 500));
        event.setProcessedTime(now);
        event.setUpdateTime(now);
        if (eventMapper.updateById(event) == 0) {
            return eventMapper.selectById(event.getEventPk());
        }
        return event;
    }

    private PaymentChannelResponse toChannelResponse(CreditPaymentEvent event) {
        PaymentChannelResponse response = new PaymentChannelResponse();
        response.setStatus(event.getEventStatus());
        response.setChannelStatus(event.getEventStatus());
        response.setChannelTradeNo(event.getChannelTradeNo());
        response.setResponseRef(String.valueOf(event.getEventPk()));
        try {
            JsonNode root = jsonMapper.readTree(payloadCipher.decrypt(event.getPayloadData()));
            response.setAmount(decimal(root, "amount", "orderAmount", "principalAmount"));
            response.setReceivedAmount(decimal(root, "receivedAmount", "paidAmount", "settledAmount", "totalPaid"));
            response.setFeeAmount(decimal(root, "feeAmount", "fee"));
            response.setTaxAmount(decimal(root, "taxAmount", "tax", "ivaAmount"));
            response.setCurrency(text(root, "currency"));
            response.setPayUrl(text(root, "payUrl", "paymentUrl", "checkoutUrl"));
            response.setPaymentInstruction(truncate(text(root, "paymentInstruction", "instructions"), 2000));
            response.setReferenceNo(truncate(text(root, "referenceNo", "reference", "paymentReference"), 128));
            response.setFailureCode(truncate(text(root, "failureCode", "errorCode"), 64));
            response.setFailureMessage(truncate(text(root, "failureMessage", "errorMessage"), 500));
            response.setFinalTime(time(text(root, "finalTime", "paidAt", "completedAt")));
        } catch (RuntimeException exception) {
            // 密文/结构异常由上层恢复；金额保持 null 时应用层不能据此自动断言资金成功。
            log.warn("支付事件密文读取失败 eventPk={}", event.getEventPk());
        }
        return response;
    }

    private static String text(JsonNode root, String... fields) {
        for (String field : fields) {
            JsonNode node = root.get(field);
            if (node != null && node.isValueNode()) {
                String value = node.asText();
                if (StringUtils.isNotBlank(value)) {
                    return value;
                }
            }
        }
        return null;
    }

    private static BigDecimal decimal(JsonNode root, String... fields) {
        for (String field : fields) {
            JsonNode node = root.get(field);
            if (node == null || node.isNull()) {
                continue;
            }
            try {
                if (node.isNumber()) {
                    return node.decimalValue();
                }
                if (node.isTextual() && node.asText().matches("-?\\d{1,18}(\\.\\d{1,8})?")) {
                    return new BigDecimal(node.asText());
                }
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        return null;
    }

    private static LocalDateTime time(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value).toLocalDateTime();
        } catch (RuntimeException ignored) {
            try {
                return LocalDateTime.parse(value);
            } catch (RuntimeException ignoredAgain) {
                return null;
            }
        }
    }

    private PaymentCallbackOutcome outcome(CreditPaymentEvent event, boolean duplicate) {
        if (event == null) {
            return rejected(503, "CALLBACK_NOT_PERSISTED");
        }
        boolean retryable = "RECEIVED".equals(event.getStatus()) || "PROCESSING".equals(event.getStatus());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("accepted", !retryable);
        body.put("duplicate", duplicate);
        body.put("status", event.getStatus());
        body.put("errorCode", event.getErrorCode());
        return new PaymentCallbackOutcome(retryable ? 503 : 200, body);
    }

    private PaymentCallbackOutcome rejected(int status, String reason) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("accepted", false);
        body.put("errorCode", reason);
        return new PaymentCallbackOutcome(status, body);
    }

    private static int n(Integer value) {
        return value == null ? 0 : value;
    }

    private static String truncate(String value, int max) {
        return value == null ? null : value.substring(0, Math.min(value.length(), max));
    }
}
