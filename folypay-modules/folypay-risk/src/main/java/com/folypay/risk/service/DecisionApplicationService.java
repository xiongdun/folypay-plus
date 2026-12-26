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
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.monitoring.RiskOperationalMetrics;
import com.folypay.risk.service.RiskInsiderMonitoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * 风险决策应用服务，负责业务幂等、处理恢复和远程结果转换。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DecisionApplicationService {

    private static final Duration PROCESSING_RECOVERY_TIMEOUT = Duration.ofMinutes(5);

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

        LocalDateTime now = LocalDateTime.now();
        if (!decisionService.startAttempt(decision.getDecisionId(), now, now.minus(PROCESSING_RECOVERY_TIMEOUT))) {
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
                decisionService.failAttempt(decision.getDecisionId(), decision.getAttemptNo(),
                    isTimeout(exception) ? "DECISION_TIMEOUT" : "DECISION_EXECUTION_ERROR",
                    exception.getMessage(), context.elapsedMillis());
                return responseMapper.toRemote(decisionService.queryEntityById(decision.getDecisionId()));
            }
            boolean evidenceFailure = context.getExecutedSteps().contains("evidencePersist");
            decisionService.failAttempt(decision.getDecisionId(), decision.getAttemptNo(),
                evidenceFailure ? "DECISION_EVIDENCE_ERROR" : "INVALID_DECISION_REQUEST",
                exception.getMessage(), context.elapsedMillis());
            if (evidenceFailure) {
                return responseMapper.toRemote(decisionService.queryEntityById(decision.getDecisionId()));
            }
            throw exception;
        } catch (RuntimeException exception) {
            String errorCode = isTimeout(exception) ? "DECISION_TIMEOUT" : "DECISION_EXECUTION_ERROR";
            decisionService.failAttempt(decision.getDecisionId(), decision.getAttemptNo(),
                errorCode, exception.getMessage(), context.elapsedMillis());
            RiskDecision current = decisionService.queryEntityById(decision.getDecisionId());
            return responseMapper.toRemote(current);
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
