package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.core.RiskDecisionRequestFactory;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditOutboxEvent;
import com.folypay.credit.mapper.CreditOutboxEventMapper;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskEventBo;
import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 信贷风险决策请求 Outbox 服务实现。
 *
 * @author xiongdun
 * @since 2026/12/15
 */
@Service
@RequiredArgsConstructor
public class CreditOutboxEventServiceImpl extends ServiceImpl<CreditOutboxEventMapper, CreditOutboxEvent>
    implements ICreditOutboxEventService {

    public static final String EVENT_TYPE = "RISK_DECISION_REQUEST";
    /** 商城分期授信结果回写事件 */
    public static final String MALL_CREDIT_RESULT = "MALL_CREDIT_RESULT";
    /** 商城分期用信结果回写事件 */
    public static final String MALL_LOAN_RESULT = "MALL_LOAN_RESULT";
    /** 商城分期借据结清结果回写事件 */
    public static final String MALL_LOAN_SETTLED = "MALL_LOAN_SETTLED";
    /** 商城分期首付状态/结果回写事件 */
    public static final String MALL_DOWN_PAYMENT_RESULT = "MALL_DOWN_PAYMENT_RESULT";
    /** 商城回写事件统一场景编码 */
    public static final String MALL_SCENE = "MALL_NOTIFY";

    private final CreditOutboxEventMapper outboxEventMapper;
    private final RiskDecisionRequestFactory requestFactory;
    private final JsonMapper jsonMapper;

    @Override
    public CreditOutboxEvent enqueueCreditDecision(CreditApply apply, RemoteApplyMessage message) {
        RemoteRiskDecisionBo request = requestFactory.creditSnapshot(apply, message);
        return persistCreditDecisionRequest(request);
    }

    @Override
    public CreditOutboxEvent enqueueCreditReevaluation(CreditApply apply, RemoteApplyMessage message, String requestId,
                                                       Long originalDecisionId,
                                                       java.util.Map<String, Object> verificationEvidence) {
        if (StringUtils.isBlank(requestId) || originalDecisionId == null) {
            throw new ServiceException("加验重评请求号或原决策ID不能为空");
        }
        RemoteRiskDecisionBo request = requestFactory.creditSnapshot(apply, message);
        request.setRequestId(requestId);
        request.setOriginalDecisionId(originalDecisionId);
        request.setOccurredAt(LocalDateTime.now());
        java.util.Map<String, Object> evidence = verificationEvidence == null
            ? new java.util.LinkedHashMap<>() : new java.util.LinkedHashMap<>(verificationEvidence);
        request.getExtensions().put("reassessmentTrigger", "STEP_UP");
        request.getExtensions().put("originalDecisionId", originalDecisionId);
        request.getExtensions().put("stepUpEvidence", evidence);
        request.getContextSnapshot().put("stepUpEvidence", evidence);
        return persistCreditDecisionRequest(request);
    }

    private CreditOutboxEvent persistCreditDecisionRequest(RemoteRiskDecisionBo request) {
        return persistCreditDecisionRequest(request, request.getSceneCode(), String.valueOf(request.getBizId()));
    }

    @Override
    public CreditOutboxEvent enqueueDecisionRequest(RemoteRiskDecisionBo request, String aggregateType,
                                                    String aggregateId) {
        return persistCreditDecisionRequest(request, aggregateType, aggregateId);
    }

    private CreditOutboxEvent persistCreditDecisionRequest(RemoteRiskDecisionBo request, String aggregateType,
                                                           String aggregateId) {
        String payload = jsonMapper.writer()
            .with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .writeValueAsString(request);
        LocalDateTime now = LocalDateTime.now();
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setEventId(request.getSceneCode() + ":" + request.getRequestId());
        event.setEventType(EVENT_TYPE);
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setSceneCode(request.getSceneCode());
        event.setRequestId(request.getRequestId());
        event.setContextVersion(RiskDecisionRequestFactory.CREDIT_CONTEXT_VERSION);
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        event.setPublishStatus("PENDING");
        event.setRetryCount(0);
        event.setMaxRetryCount(20);
        event.setAvailableTime(now);
        event.setNextRetryTime(now);
        event.setVersion(0);
        outboxEventMapper.insert(event);
        return event;
    }

    @Override
    public CreditOutboxEvent enqueuePostloanEvent(RemoteRiskEventBo request) {
        String payload = jsonMapper.writer()
            .with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .writeValueAsString(request);
        LocalDateTime now = LocalDateTime.now();
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setEventId(request.getEventId());
        event.setEventType(request.getEventType());
        event.setAggregateType(request.getBizType());
        event.setAggregateId(String.valueOf(request.getBizId()));
        event.setSceneCode(request.getSceneCode());
        event.setRequestId(request.getEventId());
        event.setContextVersion(request.getSchemaVersion());
        event.setPayloadData(payload);
        event.setPayloadHash(EncryptUtils.encryptBySha256(payload));
        event.setPublishStatus("PENDING");
        event.setRetryCount(0);
        event.setMaxRetryCount(20);
        event.setAvailableTime(now);
        event.setNextRetryTime(now);
        event.setVersion(0);
        outboxEventMapper.insert(event);
        return event;
    }

    @Override
    public CreditOutboxEvent enqueueMallNotify(String eventType, String orderNo, String eventKey, Object payload) {
        String json = jsonMapper.writer()
            .with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .writeValueAsString(payload);
        LocalDateTime now = LocalDateTime.now();
        CreditOutboxEvent event = new CreditOutboxEvent();
        event.setEventId("MALL:" + orderNo + ":" + eventType + ":" + eventKey);
        event.setEventType(eventType);
        event.setAggregateType("MALL");
        event.setAggregateId(orderNo);
        event.setSceneCode(MALL_SCENE);
        event.setRequestId(orderNo + ":" + eventKey);
        event.setContextVersion("1");
        event.setPayloadData(json);
        event.setPayloadHash(EncryptUtils.encryptBySha256(json));
        event.setPublishStatus("PENDING");
        event.setRetryCount(0);
        event.setMaxRetryCount(20);
        event.setAvailableTime(now);
        event.setNextRetryTime(now);
        event.setVersion(0);
        outboxEventMapper.insert(event);
        return event;
    }

    @Override
    public CreditOutboxEvent queryById(Long outboxId) {
        return outboxEventMapper.selectById(outboxId);
    }

    @Override
    public CreditOutboxEvent queryDecisionRequest(String sceneCode, String requestId) {
        if (StringUtils.isBlank(sceneCode) || StringUtils.isBlank(requestId)) {
            return null;
        }
        return outboxEventMapper.selectList(Wrappers.<CreditOutboxEvent>lambdaQuery()
            .eq(CreditOutboxEvent::getEventType, EVENT_TYPE)
            .eq(CreditOutboxEvent::getSceneCode, sceneCode)
            .eq(CreditOutboxEvent::getRequestId, requestId)
            .orderByDesc(CreditOutboxEvent::getOutboxId)
            .last("limit 1")).stream().findFirst().orElse(null);
    }

    @Override
    public List<CreditOutboxEvent> listPending(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        LocalDateTime now = LocalDateTime.now();
        return outboxEventMapper.selectList(Wrappers.<CreditOutboxEvent>lambdaQuery()
            .eq(CreditOutboxEvent::getEventType, EVENT_TYPE)
            .in(CreditOutboxEvent::getPublishStatus, "PENDING", "PROCESSING", "DECIDED", "RETRY")
            .and(wrapper -> wrapper.isNull(CreditOutboxEvent::getNextRetryTime)
                .or().le(CreditOutboxEvent::getNextRetryTime, now))
            .orderByAsc(CreditOutboxEvent::getOutboxId)
            .last("limit " + limit));
    }

    @Override
    public List<CreditOutboxEvent> listPendingPostloan(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        LocalDateTime now = LocalDateTime.now();
        return outboxEventMapper.selectList(Wrappers.<CreditOutboxEvent>lambdaQuery()
            .notIn(CreditOutboxEvent::getEventType, EVENT_TYPE, MALL_CREDIT_RESULT, MALL_LOAN_RESULT,
                MALL_DOWN_PAYMENT_RESULT, MALL_LOAN_SETTLED)
            .in(CreditOutboxEvent::getPublishStatus, "PENDING", "PROCESSING", "RETRY")
            .and(wrapper -> wrapper.isNull(CreditOutboxEvent::getNextRetryTime)
                .or().le(CreditOutboxEvent::getNextRetryTime, now))
            .orderByAsc(CreditOutboxEvent::getOutboxId)
            .last("limit " + limit));
    }

    @Override
    public List<CreditOutboxEvent> listPendingMall(int batchSize) {
        int limit = Math.max(1, Math.min(batchSize, 500));
        LocalDateTime now = LocalDateTime.now();
        return outboxEventMapper.selectList(Wrappers.<CreditOutboxEvent>lambdaQuery()
            .in(CreditOutboxEvent::getEventType, MALL_CREDIT_RESULT, MALL_LOAN_RESULT, MALL_DOWN_PAYMENT_RESULT,
                MALL_LOAN_SETTLED)
            .in(CreditOutboxEvent::getPublishStatus, "PENDING", "PROCESSING", "RETRY")
            .and(wrapper -> wrapper.isNull(CreditOutboxEvent::getNextRetryTime)
                .or().le(CreditOutboxEvent::getNextRetryTime, now))
            .orderByAsc(CreditOutboxEvent::getOutboxId)
            .last("limit " + limit));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markProcessing(Long outboxId) {
        CreditOutboxEvent event = required(outboxId);
        event.setPublishStatus("PROCESSING");
        event.setLastRetryTime(LocalDateTime.now());
        event.setNextRetryTime(LocalDateTime.now().plusMinutes(1));
        update(event);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveDecision(Long outboxId, RiskResult result) {
        CreditOutboxEvent event = required(outboxId);
        event.setDecisionId(result.getDecisionId());
        event.setResultPayload(jsonMapper.writeValueAsString(result));
        event.setPublishStatus("DECIDED");
        event.setNextRetryTime(LocalDateTime.now());
        event.setLastError(null);
        update(event);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markRetry(Long outboxId, String error) {
        CreditOutboxEvent event = required(outboxId);
        int retry = event.getRetryCount() == null ? 0 : event.getRetryCount();
        event.setRetryCount(retry + 1);
        int maxRetry = event.getMaxRetryCount() == null ? 20 : event.getMaxRetryCount();
        event.setPublishStatus(retry + 1 >= maxRetry ? "DEAD" : "RETRY");
        event.setNextRetryTime(LocalDateTime.now().plusSeconds(Math.min(300L, 5L * (retry + 1))));
        event.setLastError(error == null ? "未知风险投递异常" :
            error.substring(0, Math.min(error.length(), 2000)));
        update(event);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSubmitted(Long outboxId, Long decisionId) {
        CreditOutboxEvent event = required(outboxId);
        if ("SUCCESS".equals(event.getPublishStatus())) {
            return;
        }
        event.setDecisionId(decisionId);
        event.setResultPayload(null);
        event.setPublishStatus("PROCESSING");
        event.setLastRetryTime(LocalDateTime.now());
        event.setNextRetryTime(LocalDateTime.now().plusMinutes(5));
        event.setLastError(null);
        update(event);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markCompleted(Long outboxId) {
        CreditOutboxEvent event = required(outboxId);
        event.setPublishStatus("SUCCESS");
        event.setPublishedTime(LocalDateTime.now());
        event.setNextRetryTime(null);
        event.setLastError(null);
        update(event);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveEventReceipt(Long outboxId, RemoteRiskEventReceipt receipt) {
        CreditOutboxEvent event = required(outboxId);
        event.setResultPayload(jsonMapper.writeValueAsString(receipt));
        boolean accepted = "ACCEPTED".equals(receipt.getStatus()) || "DUPLICATE".equals(receipt.getStatus());
        if (accepted) {
            event.setPublishStatus("SUCCESS");
            event.setPublishedTime(LocalDateTime.now());
            event.setNextRetryTime(null);
            event.setLastError(null);
        } else {
            int retry = event.getRetryCount() == null ? 0 : event.getRetryCount();
            int maxRetry = event.getMaxRetryCount() == null ? 20 : event.getMaxRetryCount();
            event.setRetryCount(retry + 1);
            event.setPublishStatus(retry + 1 >= maxRetry ? "DEAD" : "RETRY");
            event.setNextRetryTime(LocalDateTime.now().plusSeconds(Math.min(300L, 5L * (retry + 1))));
            event.setLastError(receipt.getMessage());
        }
        update(event);
    }

    private CreditOutboxEvent required(Long outboxId) {
        CreditOutboxEvent event = outboxEventMapper.selectById(outboxId);
        if (event == null) {
            throw new ServiceException("credit Outbox记录不存在:" + outboxId);
        }
        return event;
    }

    private void update(CreditOutboxEvent event) {
        if (outboxEventMapper.updateById(event) == 0) {
            throw new ServiceException("credit Outbox已被并发更新:" + event.getOutboxId());
        }
    }
}
