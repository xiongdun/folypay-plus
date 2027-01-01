package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.config.properties.RiskLatencyProperties;
import com.folypay.risk.core.decision.DecisionChainExecutor;
import com.folypay.risk.core.decision.DecisionLineageResolver;
import com.folypay.risk.core.decision.DecisionContext;
import com.folypay.risk.core.decision.DecisionRequestFingerprint;
import com.folypay.risk.core.decision.DecisionRequestValidator;
import com.folypay.risk.core.decision.DecisionResponseMapper;
import com.folypay.risk.core.decision.RiskDecisionOutboxFactory;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.core.evidence.StoredEvidencePayload;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionPayload;
import com.folypay.risk.domain.RiskOutboxEvent;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.OutboxStatus;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.mapper.RiskDecisionMapper;
import com.folypay.risk.mapper.RiskDecisionPayloadMapper;
import com.folypay.risk.mapper.RiskOutboxEventMapper;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import com.folypay.risk.service.RiskInsiderMonitoringService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeoutException;

/**
 * 风险决策应用服务，负责业务幂等、处理恢复和远程结果转换。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DecisionApplicationService {

    private final IRiskDecisionService decisionService;
    private final DecisionChainExecutor chainExecutor;
    private final DecisionRequestValidator requestValidator;
    private final DecisionRequestFingerprint requestFingerprint;
    private final DecisionResponseMapper responseMapper;

    @Autowired(required = false)
    private RiskOperationalMetrics operationalMetrics;

    @Autowired(required = false)
    private RiskLatencyProperties latencyProperties;

    @Autowired(required = false)
    private DecisionLineageResolver lineageResolver;

    /** 离线测试未配置复审持久化时保持原决策摘要;生产容器必须提供补件只读投影。 */
    @Autowired(required = false)
    private RiskSupplementProjectionService supplementProjectionService;

    @Autowired(required = false)
    private RiskInsiderMonitoringService insiderMonitoringService;

    @Autowired(required = false)
    private FeatureFactService featureFactService;

    @Autowired(required = false)
    private RelationNetworkService relationNetworkService;

    @Autowired(required = false)
    private RiskDecisionPayloadMapper decisionPayloadMapper;

    @Autowired(required = false)
    private EvidencePayloadStorage evidencePayloadStorage;

    @Autowired(required = false)
    private RiskOutboxEventMapper outboxEventMapper;

    @Autowired(required = false)
    private RiskDecisionOutboxFactory outboxFactory;

    @Autowired(required = false)
    private RiskOutboxDispatchService outboxDispatchService;

    @Autowired(required = false)
    private RiskDecisionMapper decisionMapper;

    @Autowired(required = false)
    private JsonMapper configuredJsonMapper;

    @Value("${risk.decision.recovery-min-age-seconds:30}")
    private long recoveryMinAgeSeconds = 30L;

    @Value("${risk.decision.recovery-processing-timeout-seconds:300}")
    private long recoveryProcessingTimeoutSeconds = 300L;

    @Value("${risk.decision.recovery-max-attempts:5}")
    private int recoveryMaxAttempts = 5;

    @Value("${risk.fraud-scene.online-enabled:true}")
    private boolean fraudSceneOnlineEnabled = true;

    private final ExecutorService asyncExecutor = Executors.newVirtualThreadPerTaskExecutor();

    private void assertSceneOnline(RemoteRiskDecisionBo request) {
        if (!fraudSceneOnlineEnabled && request != null
            && "FRAUD".equalsIgnoreCase(request.getSceneCode())) {
            throw new ServiceException("独立FRAUD场景已并入授信策略，已停止在线受理新的FRAUD决策请求");
        }
    }

    @PostConstruct
    public void validateRecoveryConfig() {
        if (recoveryMinAgeSeconds < 0) {
            throw new IllegalStateException("risk.decision.recovery-min-age-seconds不能小于0");
        }
        if (recoveryProcessingTimeoutSeconds <= 0) {
            throw new IllegalStateException("risk.decision.recovery-processing-timeout-seconds必须大于0");
        }
        if (recoveryMaxAttempts <= 0) {
            throw new IllegalStateException("risk.decision.recovery-max-attempts必须大于0");
        }
    }

    @PreDestroy
    public void shutdownAsyncExecutor() {
        asyncExecutor.shutdown();
    }

    /**
     * 异步受理决策：仅完成校验、幂等固化与待执行落库，立即返回决策编号与当前处理状态。
     *
     * @param request 决策请求
     * @return 当前处理状态，已终态时返回已有结果
     */
    public RemoteRiskDecisionVo accept(RemoteRiskDecisionBo request) {
        return accept(request, request == null ? null : request.getOriginalDecisionId());
    }

    /**
     * 异步受理决策并保留重评关联。
     *
     * @param request            决策请求
     * @param originalDecisionId 重评关联原决策ID
     * @return 当前处理状态
     */
    public RemoteRiskDecisionVo accept(RemoteRiskDecisionBo request, Long originalDecisionId) {
        long startNanos = System.nanoTime();
        RemoteRiskDecisionVo response = null;
        Throwable failure = null;
        try {
            assertSceneOnline(request);
            requestValidator.validate(request);
            String requestHash = requestFingerprint.calculate(request);
            RiskDecision decision;
            boolean newlyCreated = false;
            try {
                RiskDecision candidate = newDecision(request, requestHash, originalDecisionId);
                if (Boolean.TRUE.equals(decisionService.insertDecision(candidate))) {
                    decision = candidate;
                    newlyCreated = true;
                } else {
                    decision = decisionService.queryByRequest(request.getSceneCode(), request.getRequestId());
                }
            } catch (DuplicateKeyException exception) {
                decision = decisionService.queryByRequest(request.getSceneCode(), request.getRequestId());
            }
            verifyRequestHash(decision, requestHash);
            if (originalDecisionId != null && !originalDecisionId.equals(decision.getOriginalDecisionId())) {
                throw new ServiceException("重评请求的原决策关联不一致");
            }
            if (isCompleted(decision)) {
                response = responseMapper.toRemote(decision);
                return response;
            }
            persistAcceptedRequest(decision, request, newlyCreated);
            response = responseMapper.toRemote(decision);
            scheduleAcceptedExecution(decision.getDecisionId(), request);
            return response;
        } catch (RuntimeException | Error exception) {
            failure = exception;
            throw exception;
        } finally {
            if (operationalMetrics != null) {
                operationalMetrics.recordDecision(response, System.nanoTime() - startNanos, failure);
            }
        }
    }

    /**
     * 执行一条已受理决策；可由即时异步触发或恢复任务调用。
     *
     * @param decisionId 决策ID
     * @param request    请求快照，为空时从受理阶段持久化快照恢复
     * @return 当前状态或最终结果
     */
    public RemoteRiskDecisionVo executeAccepted(Long decisionId, RemoteRiskDecisionBo request) {
        long startNanos = System.nanoTime();
        RemoteRiskDecisionVo response = null;
        Throwable failure = null;
        try {
            RiskDecision decision = decisionId == null ? null : decisionService.queryEntityById(decisionId);
            if (decision == null) {
                return null;
            }
            if (isCompleted(decision)) {
                response = responseMapper.toRemote(decision);
                return response;
            }
            RemoteRiskDecisionBo effective = request != null ? request : loadAcceptedRequest(decision);
            if (effective == null) {
                throw new ServiceException("异步决策请求快照缺失: decisionId=" + decisionId);
            }
            response = executeAttempt(decision, effective, true);
            return response;
        } catch (RuntimeException | Error exception) {
            failure = exception;
            throw exception;
        } finally {
            if (operationalMetrics != null) {
                operationalMetrics.recordDecision(response, System.nanoTime() - startNanos, failure);
            }
        }
    }

    /**
     * 执行或恢复同一业务键的决策。
     *
     * @param request 决策请求
     * @return 已有状态、最终结果或本次可重试技术失败
     */
    public RemoteRiskDecisionVo evaluate(RemoteRiskDecisionBo request) {
        return evaluate(request, request == null ? null : request.getOriginalDecisionId());
    }

    /**
     * 执行或恢复决策；补件重评通过原决策ID保留新旧关联。
     *
     * @param request 决策请求
     * @param originalDecisionId 重评关联的原决策ID，普通请求为空
     * @return 当前处理状态或最终结果
     */
    public RemoteRiskDecisionVo evaluate(RemoteRiskDecisionBo request, Long originalDecisionId) {
        long startNanos = System.nanoTime();
        RemoteRiskDecisionVo response = null;
        Throwable failure = null;
        try {
            response = doEvaluate(request, originalDecisionId);
            return response;
        } catch (RuntimeException | Error exception) {
            failure = exception;
            throw exception;
        } finally {
            if (operationalMetrics != null) {
                operationalMetrics.recordDecision(response, System.nanoTime() - startNanos, failure);
            }
        }
    }

    private RemoteRiskDecisionVo doEvaluate(RemoteRiskDecisionBo request, Long originalDecisionId) {
        assertSceneOnline(request);
        requestValidator.validate(request);
        String requestHash = requestFingerprint.calculate(request);
        RiskDecision decision = decisionService.queryByRequest(request.getSceneCode(), request.getRequestId());
        if (decision == null) {
            decision = newDecision(request, requestHash, originalDecisionId);
            try {
                decisionService.insertDecision(decision);
            } catch (DuplicateKeyException exception) {
                decision = decisionService.queryByRequest(request.getSceneCode(), request.getRequestId());
            }
        }
        verifyRequestHash(decision, requestHash);
        if (originalDecisionId != null && !originalDecisionId.equals(decision.getOriginalDecisionId())) {
            throw new ServiceException("重评请求的原决策关联不一致");
        }
        if (isCompleted(decision)) {
            return responseMapper.toRemote(decision);
        }
        return executeAttempt(decision, request, false);
    }

    private RemoteRiskDecisionVo executeAttempt(RiskDecision decision, RemoteRiskDecisionBo request,
                                                boolean publishFailureEvent) {
        LocalDateTime now = LocalDateTime.now();
        if (!decisionService.startAttempt(decision.getDecisionId(), now,
            now.minusSeconds(recoveryProcessingTimeoutSeconds))) {
            return responseMapper.toRemote(decisionService.queryEntityById(decision.getDecisionId()));
        }
        decision = decisionService.queryEntityById(decision.getDecisionId());
        long latencyBudgetMs = latencyProperties == null ? 0L : latencyProperties.budgetFor(request.getSceneCode());
        decision.setLatencyBudgetMs(latencyBudgetMs);
        enrichInsiderSignals(request);
        DecisionContext context = new DecisionContext(request, decision);
        context.setLatencyBudgetMs(latencyBudgetMs);
        try {
            chainExecutor.execute(context);
            if (!context.isEvidencePersisted()) {
                throw new ServiceException("决策证据持久化节点未执行");
            }
            recordInsiderFact(decision.getDecisionId(), request);
            recordDecisionFacts(decision.getDecisionId(), request);
            return responseMapper.toRemote(decisionService.queryEntityById(decision.getDecisionId()));
        } catch (ServiceException exception) {
            if (isTimeout(exception) || isModelInvocationFailure(exception)) {
                failAttempt(decision, isTimeout(exception) ? "DECISION_TIMEOUT" : "DECISION_EXECUTION_ERROR",
                    exception.getMessage(), context.elapsedMillis(), publishFailureEvent);
                return responseMapper.toRemote(decisionService.queryEntityById(decision.getDecisionId()));
            }
            boolean evidenceFailure = context.getExecutedSteps().contains("evidencePersist");
            failAttempt(decision, evidenceFailure ? "DECISION_EVIDENCE_ERROR" : "INVALID_DECISION_REQUEST",
                exception.getMessage(), context.elapsedMillis(), publishFailureEvent);
            if (evidenceFailure) {
                return responseMapper.toRemote(decisionService.queryEntityById(decision.getDecisionId()));
            }
            throw exception;
        } catch (RuntimeException exception) {
            String errorCode = isTimeout(exception) ? "DECISION_TIMEOUT" : "DECISION_EXECUTION_ERROR";
            failAttempt(decision, errorCode, exception.getMessage(), context.elapsedMillis(), publishFailureEvent);
            RiskDecision current = decisionService.queryEntityById(decision.getDecisionId());
            return responseMapper.toRemote(current);
        }
    }

    private void failAttempt(RiskDecision decision, String errorCode, String errorMessage, Long costTime,
                             boolean publishFailureEvent) {
        decisionService.failAttempt(decision.getDecisionId(), decision.getAttemptNo(), errorCode, errorMessage, costTime);
        if (publishFailureEvent) {
            publishFailureEvent(decision.getDecisionId(), errorCode, errorMessage);
        }
    }

    private void publishFailureEvent(Long decisionId, String errorCode, String errorMessage) {
        if (outboxEventMapper == null || outboxFactory == null) {
            return;
        }
        try {
            RiskDecision current = decisionService.queryEntityById(decisionId);
            if (current == null) {
                return;
            }
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("attemptNo", current.getAttemptNo());
            details.put("errorCode", errorCode);
            details.put("errorMessage", StringUtils.substring(errorMessage, 0, 500));
            RiskOutboxEvent event = outboxFactory.create(current, "DECISION_FAILED", details, "");
            RiskOutboxEvent existing = outboxEventMapper.selectOne(Wrappers.<RiskOutboxEvent>lambdaQuery()
                .eq(RiskOutboxEvent::getEventId, event.getEventId())
                .last("limit 1"));
            if (existing == null) {
                outboxEventMapper.insert(event);
                dispatchOutboxAfterCommit(event.getOutboxId());
            } else if (OutboxStatus.PENDING.getCode().equals(existing.getPublishStatus())
                || OutboxStatus.FAIL.getCode().equals(existing.getPublishStatus())) {
                dispatchOutboxAfterCommit(existing.getOutboxId());
            }
        } catch (DuplicateKeyException ignored) {
            // 同一尝试的失败事件由唯一事件编号保证幂等。
        } catch (RuntimeException exception) {
            log.warn("风险决策失败事件保存失败,decisionId={}", decisionId, exception);
        }
    }

    private void dispatchOutboxAfterCommit(Long outboxId) {
        if (outboxDispatchService != null && outboxId != null) {
            outboxDispatchService.dispatchAfterCommit(outboxId);
        }
    }

    private void scheduleAcceptedExecution(Long decisionId, RemoteRiskDecisionBo request) {
        Runnable task = () -> {
            try {
                executeAccepted(decisionId, request);
            } catch (RuntimeException exception) {
                log.warn("风险决策异步执行异常,将由恢复任务接管,decisionId={}", decisionId, exception);
            }
        };
        try {
            if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        submitAsync(task, decisionId);
                    }
                });
                return;
            }
            submitAsync(task, decisionId);
        } catch (RuntimeException exception) {
            log.warn("风险决策异步触发注册失败,将由恢复任务接管,decisionId={}", decisionId, exception);
        }
    }

    private void submitAsync(Runnable task, Long decisionId) {
        try {
            asyncExecutor.execute(task);
        } catch (RejectedExecutionException exception) {
            log.warn("风险决策异步执行被拒绝,将由恢复任务接管,decisionId={}", decisionId, exception);
        }
    }

    /**
     * 恢复任务扫描未完成或可恢复失败决策并继续异步执行。
     *
     * @param batchSize 单批上限
     * @return 本次触发执行的决策数量
     */
    public int recoverPending(int batchSize) {
        if (decisionMapper == null) {
            return 0;
        }
        int limit = Math.max(1, Math.min(batchSize, 500));
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime recoverableBefore = now.minusSeconds(recoveryProcessingTimeoutSeconds);
        LocalDateTime dueBefore = now.minusSeconds(recoveryMinAgeSeconds);
        List<RiskDecision> candidates = decisionMapper.selectRecoverable(dueBefore, recoverableBefore,
            recoveryMaxAttempts, limit);
        int recovered = 0;
        for (RiskDecision decision : candidates) {
            try {
                RemoteRiskDecisionBo request = loadAcceptedRequest(decision);
                if (request == null) {
                    log.warn("风险决策恢复缺少受理请求快照,decisionId={}", decision.getDecisionId());
                    continue;
                }
                executeAccepted(decision.getDecisionId(), request);
                recovered++;
            } catch (RuntimeException exception) {
                log.warn("风险决策恢复执行失败,decisionId={}", decision.getDecisionId(), exception);
            }
        }
        return recovered;
    }

    private void persistAcceptedRequest(RiskDecision decision, RemoteRiskDecisionBo request, boolean newlyCreated) {
        if (decisionPayloadMapper == null || evidencePayloadStorage == null || configuredJsonMapper == null) {
            return;
        }
        try {
            if (!newlyCreated) {
                RiskDecisionPayload existing = decisionPayloadMapper.selectOne(Wrappers.<RiskDecisionPayload>lambdaQuery()
                    .eq(RiskDecisionPayload::getDecisionId, decision.getDecisionId())
                    .eq(RiskDecisionPayload::getPayloadType, "REQUEST_INPUT")
                    .last("limit 1"));
                if (existing != null) {
                    return;
                }
            }
            String payload = configuredJsonMapper.writeValueAsString(request);
            StoredEvidencePayload stored = evidencePayloadStorage.store(decision.getDecisionId(), 0,
                "REQUEST_INPUT", payload);
            RiskDecisionPayload entity = new RiskDecisionPayload();
            entity.setDecisionId(decision.getDecisionId());
            entity.setAttemptNo(0);
            entity.setPayloadType("REQUEST_INPUT");
            entity.setSchemaVersion("1.0");
            entity.setPayloadFormat("JSON");
            entity.setPayloadSummary(stored.summary());
            entity.setStorageType(stored.storageType());
            entity.setPayloadUri(stored.uri());
            entity.setPayloadHash(stored.hash());
            entity.setEncryptionFlag(stored.encryptionFlag());
            entity.setSensitiveLevel("INTERNAL");
            try {
                decisionPayloadMapper.insert(entity);
            } catch (DuplicateKeyException ignored) {
                // 并发受理已保存同一请求快照。
            }
        } catch (RuntimeException exception) {
            log.warn("风险决策受理请求快照保存失败,decisionId={}", decision.getDecisionId(), exception);
        }
    }

    private RemoteRiskDecisionBo loadAcceptedRequest(RiskDecision decision) {
        if (decisionPayloadMapper == null || evidencePayloadStorage == null || configuredJsonMapper == null) {
            return null;
        }
        try {
            RiskDecisionPayload row = decisionPayloadMapper.selectOne(Wrappers.<RiskDecisionPayload>lambdaQuery()
                .eq(RiskDecisionPayload::getDecisionId, decision.getDecisionId())
                .eq(RiskDecisionPayload::getPayloadType, "REQUEST_INPUT")
                .last("limit 1"));
            if (row == null) {
                return null;
            }
            String payload = evidencePayloadStorage.load(row.getStorageType(), row.getPayloadUri(),
                row.getPayloadSummary(), row.getPayloadHash());
            return configuredJsonMapper.readValue(payload, RemoteRiskDecisionBo.class);
        } catch (RuntimeException exception) {
            log.warn("风险决策受理请求快照读取失败,decisionId={}", decision.getDecisionId(), exception);
            return null;
        }
    }

    /**
     * 按业务键恢复处理进度或最终结果，不触发新的技术尝试。
     *
     * @param sceneCode 决策场景
     * @param requestId 请求流水号
     * @return 已有决策，不存在时返回 null
     */
    public RemoteRiskDecisionVo getDecision(String sceneCode, String requestId) {
        requestValidator.validateBusinessKey(sceneCode, requestId);
        RiskDecision decision = decisionService.queryByRequest(sceneCode, requestId);
        RemoteRiskDecisionVo response = responseMapper.toRemote(decision);
        if (response != null && decision != null && lineageResolver != null) {
            RiskDecision effective = lineageResolver.currentEffective(decision.getDecisionId());
            if (effective != null && !effective.getDecisionId().equals(decision.getDecisionId())) {
                response.getExtensions().put("superseded", true);
                response.getExtensions().put("currentEffectiveDecisionId", effective.getDecisionId());
            } else {
                response.getExtensions().put("superseded", false);
            }
        }
        if (supplementProjectionService != null) {
            supplementProjectionService.fill(response);
        }
        return response;
    }

    /** 查询内部决策实体，仅供 risk 内部复审编排使用。 */
    public RiskDecision getDecisionEntity(Long decisionId) {
        return decisionService.queryEntityById(decisionId);
    }

    private void enrichInsiderSignals(RemoteRiskDecisionBo request) {
        if (insiderMonitoringService == null) {
            return;
        }
        try {
            insiderMonitoringService.enrichSnapshot(request);
        } catch (RuntimeException exception) {
            log.warn("risk insider signal enrichment skipped, decisionId={}", request == null ? null : request.getRequestId());
        }
    }

    private void recordInsiderFact(Long decisionId, RemoteRiskDecisionBo request) {
        if (insiderMonitoringService == null || decisionId == null || request == null) {
            return;
        }
        try {
            RiskDecision completed = decisionService.queryEntityById(decisionId);
            insiderMonitoringService.recordDecision(completed, request.getContextSnapshot());
        } catch (RuntimeException exception) {
            log.warn("risk insider fact recording skipped, decisionId={}", decisionId);
        }
    }

    private void recordDecisionFacts(Long decisionId, RemoteRiskDecisionBo request) {
        if ((featureFactService == null && relationNetworkService == null) || decisionId == null || request == null) {
            return;
        }
        try {
            RiskDecision completed = decisionService.queryEntityById(decisionId);
            if (completed == null) {
                return;
            }
            Map<String, String> subjects = new LinkedHashMap<>();
            String deviceHash = deviceHash(request.getContextSnapshot());
            if (StringUtils.isNotBlank(deviceHash)) {
                subjects.put("DEVICE", deviceHash);
            }
            if (featureFactService != null) {
                featureFactService.recordDecision(completed);
                if (!subjects.isEmpty()) {
                    featureFactService.recordRelatedSubjects(completed, subjects);
                }
            }
            if (relationNetworkService != null && !subjects.isEmpty()) {
                relationNetworkService.maintainFromDecision(completed, subjects);
            }
        } catch (RuntimeException exception) {
            log.warn("risk decision feature fact recording skipped, decisionId={}", decisionId);
        }
    }

    private String deviceHash(Map<String, Object> snapshot) {
        if (snapshot == null || snapshot.isEmpty()) {
            return null;
        }
        Object deviceContext = snapshot.get("deviceContext");
        Object candidate = null;
        if (deviceContext instanceof Map<?, ?> context) {
            candidate = firstPresent(context, "deviceHash", "device_hash", "currentDeviceId", "deviceId");
        }
        if (candidate == null) {
            candidate = firstPresent(snapshot, "deviceHash", "device_hash", "deviceId");
        }
        if (candidate == null || StringUtils.isBlank(candidate.toString())) {
            return null;
        }
        String value = candidate.toString().trim();
        if (value.matches("^[0-9a-fA-F]{64}$")) {
            return value.toLowerCase(Locale.ROOT);
        }
        return EncryptUtils.encryptBySha256(value);
    }

    private String storeCode(Map<String, Object> snapshot) {
        if (snapshot == null || snapshot.isEmpty()) {
            return null;
        }
        Object storeContext = snapshot.get("storeContext");
        if (storeContext instanceof Map<?, ?> store) {
            Object value = firstPresent(store, "storeCode", "storeNo", "storeId");
            if (value != null) {
                return value.toString();
            }
        }
        Object value = firstPresent(snapshot, "storeCode", "storeNo", "storeId");
        return value == null ? null : value.toString();
    }

    private Object firstPresent(Map<?, ?> source, String... keys) {
        for (String key : keys) {
            Object value = source.get(key);
            if (value != null && StringUtils.isNotBlank(value.toString())) {
                return value;
            }
        }
        return null;
    }

    private RiskDecision newDecision(RemoteRiskDecisionBo request, String requestHash, Long originalDecisionId) {
        LocalDateTime now = LocalDateTime.now();
        RiskDecision decision = new RiskDecision();
        decision.setSceneCode(request.getSceneCode());
        decision.setRequestId(request.getRequestId());
        decision.setOriginalDecisionId(originalDecisionId);
        decision.setBizType(request.getBizType());
        decision.setBizId(request.getBizId());
        decision.setBizNo(request.getBizNo());
        decision.setCustomerId(request.getCustomerId());
        decision.setProductId(request.getProductId());
        decision.setChannel(request.getChannelCode());
        decision.setCustomerGroup(text(request.getContextSnapshot().get("customerGroup")));
        decision.setStoreCode(storeCode(request.getContextSnapshot()));
        decision.setRequestTime(now);
        decision.setDecisionTime(request.getOccurredAt());
        decision.setProcessStatus(ProcessStatus.PENDING.getCode());
        decision.setRiskResult("");
        decision.setFinalFlag(FinalFlag.N.getCode());
        decision.setCurrency("MXN");
        decision.setExecutionMode("REAL");
        decision.setAttemptNo(0);
        decision.setArchiveStatus("ONLINE");
        decision.setRequestHash(requestHash);
        decision.setTraceId(text(request.getExtensions().get("traceId")));
        return decision;
    }

    private void verifyRequestHash(RiskDecision decision, String requestHash) {
        if (decision == null) {
            throw new ServiceException("决策主体创建后未查询到记录");
        }
        if (decision.getRequestHash() != null && !decision.getRequestHash().equals(requestHash)) {
            throw new ServiceException("相同场景和请求流水号对应的风险报文不一致");
        }
    }

    private boolean isCompleted(RiskDecision decision) {
        return FinalFlag.Y.getCode().equals(decision.getFinalFlag())
            || ProcessStatus.SUCCESS.getCode().equals(decision.getProcessStatus());
    }

    private boolean isTimeout(RuntimeException exception) {
        Throwable current = exception;
        while (current != null) {
            if (current instanceof TimeoutException
                || current.getClass().getSimpleName().toLowerCase().contains("timeout")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private boolean isModelInvocationFailure(RuntimeException exception) {
        Throwable current = exception;
        while (current != null) {
            if (current instanceof com.folypay.risk.core.model.ModelInvocationException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private String text(Object value) {
        return value == null ? null : value.toString();
    }
}
