package com.folypay.credit.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.RemoteCreditActionBo;
import com.folypay.credit.api.domain.RemoteIdentityVerificationBo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.config.properties.CreditRiskStepUpProperties;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditApplyPayload;
import com.folypay.credit.domain.CreditApplyVersion;
import com.folypay.credit.domain.CreditContract;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditRiskStepUp;
import com.folypay.credit.domain.LoanApply;
import com.folypay.credit.domain.LoanContract;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditApplyPayloadMapper;
import com.folypay.credit.mapper.CreditApplyVersionMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditIdentityVerificationMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.CreditRiskStepUpMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.service.impl.CreditRiskDecisionService;
import com.folypay.credit.service.impl.VersionedCreditGrantServiceImpl;
import com.folypay.credit.domain.CreditOutboxEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** 风险加验指令执行、尝试限制、边界人工复核与通过后关联重评。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CreditRiskStepUpService {

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_SENT = "SENT";
    private static final String STATUS_PASSED = "PASSED";
    private static final String STATUS_FAILED = "FAILED";
    private static final String STATUS_EXPIRED = "EXPIRED";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String STATUS_MANUAL_REVIEW = "MANUAL_REVIEW";
    private static final List<String> IDENTITY_TYPES = List.of("OCR", "LIVENESS", "FACE_MATCH");

    private final CreditRiskStepUpMapper stepUpMapper;
    private final CreditIdentityVerificationMapper verificationMapper;
    private final CreditApplyMapper applyMapper;
    private final CreditApplyVersionMapper versionMapper;
    private final CreditApplyPayloadMapper payloadMapper;
    private final CreditLineMapper lineMapper;
    private final CreditContractMapper contractMapper;
    private final LoanContractMapper loanContractMapper;
    private final LoanApplyMapper loanApplyMapper;
    private final ICreditOutboxEventService outboxService;
    private final ObjectProvider<CreditRiskDecisionService> riskDecisionProvider;
    private final CreditRiskStepUpProperties properties;
    private final JsonMapper jsonMapper;
    private final PlatformTransactionManager transactionManager;

    /**
     * 为身份验证新尝试绑定风险加验指令，并校验归属、过期、尝试次数、时间窗与冷却。
     */
    public StepUpAttempt prepareAttempt(CreditApply apply, RemoteIdentityVerificationBo request,
                                        Long verificationId) {
        CreditRiskStepUp stepUp = resolveStepUp(apply, request);
        if (stepUp == null) {
            return null;
        }
        validateBinding(apply, request, stepUp);
        LocalDateTime now = LocalDateTime.now();
        if (STATUS_MANUAL_REVIEW.equals(stepUp.getStepUpStatus())) {
            throw new ServiceException("加验已转人工复核,禁止继续发起自动加验");
        }
        if (STATUS_CANCELLED.equals(stepUp.getStepUpStatus())) {
            throw new ServiceException("加验指令已取消");
        }
        if (stepUp.getExpireTime() != null && !stepUp.getExpireTime().isAfter(now)) {
            stepUp.setStepUpStatus(STATUS_EXPIRED);
            stepUp.setCompletedTime(now);
            stepUp.setRemark("STEP_UP_DEADLINE_EXCEEDED");
            persistInNewTransaction(stepUp);
            throw new ServiceException("加验指令已过期");
        }
        CreditRiskStepUpProperties.TypePolicy policy = properties.policyFor(request.getVerificationType());
        int attemptLimit = effectiveAttemptLimit(stepUp, policy);
        int nextAttempt = (stepUp.getAttemptCount() == null ? 0 : stepUp.getAttemptCount()) + 1;
        if (nextAttempt > attemptLimit) {
            throw overLimit(stepUp, apply, now, "ATTEMPT_LIMIT_EXCEEDED");
        }
        if (policy.getMaxAttemptsPerWindow() > 0 && policy.getAttemptWindow() != null
            && !policy.getAttemptWindow().isNegative() && !policy.getAttemptWindow().isZero()) {
            long windowCount = verificationMapper.countStepUpAttempts(apply.getApplyId(),
                request.getVerificationType(), now.minus(policy.getAttemptWindow()));
            if (windowCount >= policy.getMaxAttemptsPerWindow()) {
                throw overLimit(stepUp, apply, now, "WINDOW_LIMIT_EXCEEDED");
            }
        }
        if (policy.getCooldown() != null && !policy.getCooldown().isNegative() && !policy.getCooldown().isZero()) {
            CreditIdentityVerification latest = verificationMapper.selectLatestStepUpAttempt(apply.getApplyId(),
                request.getVerificationType());
            if (latest != null && latest.getCreateTime() != null
                && now.isBefore(latest.getCreateTime().plus(policy.getCooldown()))) {
                throw new ServiceException("加验处于冷却时间窗内,请稍后再试");
            }
        }
        Map<String, Object> root = readRoot(stepUp.getResultJson());
        if (root.get("decisionId") == null) {
            root.put("decisionId", stepUp.getDecisionId());
        }
        appendAudit(root, auditEntry(verificationId, request.getVerificationRequestId(), stepUp,
            nextAttempt, "CUSTOMER:" + apply.getCustomerId(), channel(apply), deviceHash(apply), now,
            "STARTED", null, null, null));
        stepUp.setAttemptCount(nextAttempt);
        stepUp.setVerificationOrderId(verificationId);
        stepUp.setStepUpStatus(STATUS_SENT);
        stepUp.setCompletedTime(null);
        stepUp.setResultJson(writeRoot(root));
        updateStepUp(stepUp);
        return new StepUpAttempt(stepUp.getStepUpId(), stepUp.getDecisionId(), attemptLimit, nextAttempt);
    }

    /**
     * 身份验证结果变化时同步加验状态、追加审计；全部必需加验通过后触发关联重评。
     */
    public void onVerificationResult(CreditIdentityVerification verification, String observationType,
                                     String operator, LocalDateTime resultTime) {
        if (verification == null || verification.getStepUpId() == null
            || !"Y".equals(verification.getValidFlag())) {
            return;
        }
        CreditRiskStepUp stepUp = stepUpMapper.selectById(verification.getStepUpId());
        if (stepUp == null) {
            return;
        }
        CreditApply apply = applyMapper.selectById(stepUp.getApplyId());
        LocalDateTime now = resultTime == null ? LocalDateTime.now() : resultTime;
        String actor = StringUtils.isBlank(operator) ? "provider" : operator;
        String channel = "MANUAL_REVIEW".equals(observationType) || "MANUAL".equals(observationType)
            ? "ADMIN" : channel(apply);
        String status = verification.getStatus();
        Map<String, Object> root = readRoot(stepUp.getResultJson());
        int priorBoundary = countAuditResult(root, "PENDING_REVIEW");
        appendAudit(root, auditEntry(verification.getVerificationId(), verification.getVerificationRequestId(),
            stepUp, verification.getAttemptNo(), actor, channel, deviceHash(apply), now, status,
            verification.getScore(), verification.getThresholdVersion(), verification.getVersion()));
        if ("PASS".equals(status)) {
            stepUp.setStepUpStatus(STATUS_PASSED);
            stepUp.setCompletedTime(now);
            stepUp.setRemark(null);
        } else if ("REJECT".equals(status)) {
            stepUp.setStepUpStatus(STATUS_FAILED);
            stepUp.setCompletedTime(now);
            stepUp.setRemark("IDENTITY_REJECTED");
        } else if ("PENDING_REVIEW".equals(status)) {
            stepUp.setStepUpStatus(STATUS_MANUAL_REVIEW);
            stepUp.setCompletedTime(null);
            int threshold = Math.max(1, properties.getRepeatedBoundaryThreshold());
            stepUp.setRemark(priorBoundary + 1 >= threshold ? "REPEATED_BOUNDARY_MANUAL_REVIEW"
                : "BOUNDARY_MANUAL_REVIEW");
        } else if ("TECHNICAL_FAILURE".equals(status)) {
            if (STATUS_PENDING.equals(stepUp.getStepUpStatus())) {
                stepUp.setStepUpStatus(STATUS_SENT);
            }
            stepUp.setRemark("PROVIDER_TECHNICAL_FAILURE_RECOVERABLE");
        } else if ("EXPIRED".equals(status)) {
            stepUp.setStepUpStatus(STATUS_EXPIRED);
            stepUp.setRemark("PROVIDER_SESSION_EXPIRED_RECOVERABLE");
        } else if (STATUS_PENDING.equals(stepUp.getStepUpStatus())) {
            stepUp.setStepUpStatus(STATUS_SENT);
        }
        stepUp.setResultJson(writeRoot(root));
        updateStepUp(stepUp);
        if ("PASS".equals(status) && STATUS_PASSED.equals(stepUp.getStepUpStatus())) {
            maybeTriggerReevaluation(stepUp, apply, root, now);
        }
    }

    /**
     * 执行 risk 发起的 STEP_UP 处置，按稳定指令号幂等创建加验指令，不重复建单。
     */
    public StepUpCreationResult createFromAction(RemoteCreditActionBo command) {
        if (command == null || StringUtils.isBlank(command.getActionRequestId())) {
            throw new ServiceException("加验处置请求号不能为空");
        }
        CreditApply apply = resolveApply(command);
        if (command.getCustomerId() != null && !Objects.equals(command.getCustomerId(), apply.getCustomerId())) {
            throw new ServiceException("加验处置与客户归属不一致");
        }
        Long decisionId = command.getDecisionId() != null ? command.getDecisionId() : apply.getRiskDecisionId();
        if (decisionId == null) {
            throw new ServiceException("加验处置缺少来源风险决策ID");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireTime = command.getExpiresAt() != null ? command.getExpiresAt() : now.plusHours(24);
        int attemptLimit = command.getAttemptLimit() != null && command.getAttemptLimit() > 0
            ? command.getAttemptLimit() : properties.getDefaultAttemptLimit();
        List<String> types = new ArrayList<>(new LinkedHashSet<>(command.getVerificationTypes() == null
            ? List.of() : command.getVerificationTypes().stream()
            .filter(StringUtils::isNotBlank).map(item -> item.trim().toUpperCase(Locale.ROOT)).toList()));
        if (types.isEmpty()) {
            types.add("FACE_MATCH");
        }
        List<CreditRiskStepUp> orders = new ArrayList<>();
        for (String type : types) {
            String requestId = "SUP-" + decisionId + "-" + apply.getApplyId() + "-" + type;
            CreditRiskStepUp existing = stepUpMapper.selectByRequestId(requestId);
            if (existing != null) {
                orders.add(existing);
                continue;
            }
            CreditRiskStepUp stepUp = new CreditRiskStepUp();
            stepUp.setStepUpId(IdWorker.getId());
            stepUp.setStepUpNo("SU-" + stepUp.getStepUpId());
            stepUp.setRequestId(requestId);
            stepUp.setDecisionId(decisionId);
            stepUp.setApplyId(apply.getApplyId());
            stepUp.setCustomerId(apply.getCustomerId());
            stepUp.setRiskDispositionCode("STEP_UP");
            stepUp.setVerificationType(type);
            stepUp.setAttemptLimit(attemptLimit);
            stepUp.setAttemptCount(0);
            stepUp.setStepUpStatus(IDENTITY_TYPES.contains(type) ? STATUS_PENDING : STATUS_MANUAL_REVIEW);
            stepUp.setRequiredFlag("Y");
            stepUp.setExpireTime(expireTime);
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("decisionId", decisionId);
            root.put("source", "RISK_ACTION");
            root.put("actionRequestId", command.getActionRequestId());
            root.put("attempts", new ArrayList<>());
            stepUp.setResultJson(writeRoot(root));
            stepUp.setRemark(IDENTITY_TYPES.contains(type) ? null : "UNSUPPORTED_AUTO_VERIFICATION_TYPE");
            stepUp.setCreateTime(now);
            stepUp.setUpdateTime(now);
            stepUp.setDelFlag("0");
            try {
                stepUpMapper.insert(stepUp);
            } catch (DuplicateKeyException exception) {
                CreditRiskStepUp duplicate = stepUpMapper.selectByRequestId(requestId);
                if (duplicate != null) {
                    stepUp = duplicate;
                }
            }
            orders.add(stepUp);
        }
        CreditRiskStepUp first = orders.getFirst();
        int remaining = Math.max(0, effectiveAttemptLimit(first, properties.policyFor(first.getVerificationType()))
            - (first.getAttemptCount() == null ? 0 : first.getAttemptCount()));
        List<Long> orderIds = orders.stream().map(item -> item.getVerificationOrderId() != null
            ? item.getVerificationOrderId() : item.getStepUpId()).toList();
        return new StepUpCreationResult(orderIds, types, remaining, expireTime, orders);
    }

    /** 查询申请全部加验指令，保留原决策与验证订单关联。 */
    public List<CreditRiskStepUp> listByApply(Long applyId) {
        return applyId == null ? List.of() : stepUpMapper.selectByApplyId(applyId);
    }

    /** 管理端查询加验指令，支持按客户与状态过滤。 */
    public List<CreditRiskStepUp> listForAdmin(Long customerId, String status) {
        return stepUpMapper.selectList(Wrappers.<CreditRiskStepUp>lambdaQuery()
            .eq(customerId != null, CreditRiskStepUp::getCustomerId, customerId)
            .eq(StringUtils.isNotBlank(status), CreditRiskStepUp::getStepUpStatus, status)
            .orderByDesc(CreditRiskStepUp::getStepUpId));
    }

    /** 管理端取消尚未完成的加验指令，保留原记录。 */
    public CreditRiskStepUp cancel(Long stepUpId, String operator, String reason) {
        CreditRiskStepUp stepUp = stepUpId == null ? null : stepUpMapper.selectById(stepUpId);
        if (stepUp == null) {
            throw new ServiceException("加验指令不存在: " + stepUpId);
        }
        if (Set.of("PASSED", "FAILED", "EXPIRED", "CANCELLED").contains(stepUp.getStepUpStatus())) {
            throw new ServiceException("当前加验指令状态不允许取消: " + stepUp.getStepUpStatus());
        }
        stepUp.setStepUpStatus("CANCELLED");
        stepUp.setRemark("cancelledBy=" + StringUtils.blankToDefault(operator, "") + ";" + StringUtils.blankToDefault(reason, ""));
        stepUpMapper.updateById(stepUp);
        return stepUp;
    }

    private void maybeTriggerReevaluation(CreditRiskStepUp completed, CreditApply apply, Map<String, Object> root,
                                          LocalDateTime now) {
        if (apply == null) {
            return;
        }
        List<CreditRiskStepUp> decisionStepUps = stepUpMapper.selectByApplyId(completed.getApplyId()).stream()
            .filter(item -> Objects.equals(item.getDecisionId(), completed.getDecisionId()))
            .filter(item -> !"N".equals(item.getRequiredFlag()))
            .toList();
        if (decisionStepUps.isEmpty() || decisionStepUps.stream()
            .anyMatch(item -> !STATUS_PASSED.equals(item.getStepUpStatus()))) {
            return;
        }
        CreditApplyVersion version = versionMapper.selectLatestByApplyId(completed.getApplyId());
        if (version == null) {
            log.warn("加验通过但申请无版本化授信记录,跳过关联重评,applyId={},decisionId={}",
                completed.getApplyId(), completed.getDecisionId());
            return;
        }
        String reassessmentRequestId = "SU-" + completed.getDecisionId() + "-" + completed.getApplyId() + "-R";
        if (Objects.equals(root.get("reassessmentRequestId"), reassessmentRequestId)
            || Objects.equals(version.getRiskRequestId(), reassessmentRequestId)) {
            return;
        }
        RemoteApplyMessage message = loadApplicationMessage(version);
        if (message == null) {
            throw new ServiceException("加验通过后缺少可重评的授信申请快照");
        }
        Map<String, Object> evidence = buildEvidence(decisionStepUps);
        CreditOutboxEvent outbox = outboxService.enqueueCreditReevaluation(apply, message,
            reassessmentRequestId, completed.getDecisionId(), evidence);
        root.put("reassessmentRequestId", reassessmentRequestId);
        root.put("reassessmentTriggeredTime", now.toString());
        completed.setResultJson(writeRoot(root));
        updateStepUp(completed);
        version.setStatus(VersionedCreditGrantServiceImpl.FROZEN);
        version.setRiskRequestId(reassessmentRequestId);
        version.setRiskProcessStatus("PENDING");
        version.setRiskResult(null);
        version.setRiskFinalFlag("N");
        version.setRiskReasonSummary("STEP_UP_REASSESSING");
        versionMapper.updateById(version);
        apply.setProcessStatus("PROCESSING");
        apply.setBizStatus("APPLYING");
        applyMapper.updateById(apply);
        try {
            riskDecisionProvider.getObject().triggerAfterCommit(outbox.getOutboxId());
        } catch (RuntimeException exception) {
            log.warn("加验通过后触发关联重评失败,由Outbox继续恢复,requestId={},applyId={}",
                reassessmentRequestId, apply.getApplyId(), exception);
        }
    }

    private Map<String, Object> buildEvidence(List<CreditRiskStepUp> orders) {
        List<Map<String, Object>> verificationOrders = new ArrayList<>();
        List<Long> stepUpIds = new ArrayList<>();
        for (CreditRiskStepUp order : orders) {
            if (order.getStepUpId() != null) {
                stepUpIds.add(order.getStepUpId());
            }
            Map<String, Object> root = readRoot(order.getResultJson());
            Map<String, Object> latest = latestAttempt(root);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("stepUpId", order.getStepUpId());
            item.put("requestId", order.getRequestId());
            item.put("verificationOrderId", order.getVerificationOrderId());
            item.put("verificationType", order.getVerificationType());
            item.put("stepUpStatus", order.getStepUpStatus());
            item.put("verificationRequestId", latest.get("verificationRequestId"));
            item.put("resultStatus", latest.get("result"));
            item.put("resultVersion", latest.get("resultVersion"));
            item.put("completedTime", order.getCompletedTime() == null ? latest.get("time")
                : order.getCompletedTime().toString());
            verificationOrders.add(item);
        }
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("stepUpIds", stepUpIds);
        evidence.put("verificationOrders", verificationOrders);
        return evidence;
    }

    private Map<String, Object> latestAttempt(Map<String, Object> root) {
        Object attempts = root.get("attempts");
        if (attempts instanceof List<?> list && !list.isEmpty()) {
            Object last = list.getLast();
            if (last instanceof Map<?, ?> map) {
                Map<String, Object> copy = new LinkedHashMap<>();
                map.forEach((key, value) -> copy.put(String.valueOf(key), value));
                return copy;
            }
        }
        return new LinkedHashMap<>();
    }

    private RemoteApplyMessage loadApplicationMessage(CreditApplyVersion version) {
        if (StringUtils.isNotBlank(version.getPayloadData())) {
            try {
                return jsonMapper.readValue(version.getPayloadData(), RemoteApplyMessage.class);
            } catch (RuntimeException ignored) {
                // 回退查询原始进件报文
            }
        }
        CreditApplyPayload payload = payloadMapper.selectLatestByApplyId(version.getApplyId());
        if (payload == null || StringUtils.isBlank(payload.getPayload())) {
            return null;
        }
        try {
            return jsonMapper.readValue(payload.getPayload(), RemoteApplyMessage.class);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private CreditRiskStepUp resolveStepUp(CreditApply apply, RemoteIdentityVerificationBo request) {
        if (apply == null || request == null) {
            return null;
        }
        String type = request.getVerificationType();
        CreditRiskStepUp selected;
        boolean explicit = request.getStepUpId() != null || request.getDecisionId() != null;
        if (request.getStepUpId() != null) {
            selected = stepUpMapper.selectById(request.getStepUpId());
        } else if (request.getDecisionId() != null) {
            selected = stepUpMapper.selectLatestByDecisionAndType(apply.getApplyId(), request.getDecisionId(), type);
        } else {
            selected = stepUpMapper.selectByApplyId(apply.getApplyId()).stream()
                .filter(item -> type != null && type.equals(item.getVerificationType()))
                .filter(item -> isRetryable(item.getStepUpStatus()))
                .max(java.util.Comparator.comparing(item -> item.getStepUpId() == null ? 0L : item.getStepUpId()))
                .orElse(null);
        }
        if (selected == null) {
            if (explicit) {
                throw new ServiceException("风险加验指令不存在或与验证类型不匹配");
            }
            return null;
        }
        if (explicit && !isRetryable(selected.getStepUpStatus())) {
            throw new ServiceException("风险加验指令已结束,状态:" + selected.getStepUpStatus());
        }
        return selected;
    }

    private boolean isRetryable(String status) {
        return STATUS_PENDING.equals(status) || STATUS_SENT.equals(status)
            || STATUS_EXPIRED.equals(status) || STATUS_MANUAL_REVIEW.equals(status);
    }

    private void validateBinding(CreditApply apply, RemoteIdentityVerificationBo request, CreditRiskStepUp stepUp) {
        if (!Objects.equals(apply.getApplyId(), stepUp.getApplyId())) {
            throw new ServiceException("风险加验指令与授信申请归属不一致");
        }
        if (stepUp.getCustomerId() != null && request.getCustomerId() != null
            && !Objects.equals(stepUp.getCustomerId(), request.getCustomerId())) {
            throw new ServiceException("风险加验指令与客户归属不一致");
        }
        if (!Objects.equals(stepUp.getVerificationType(), request.getVerificationType())) {
            throw new ServiceException("风险加验类型与当前验证请求不一致");
        }
        if (apply.getRiskDecisionId() != null && stepUp.getDecisionId() != null
            && !Objects.equals(apply.getRiskDecisionId(), stepUp.getDecisionId())) {
            throw new ServiceException("风险加验指令与当前有效风险决策不一致");
        }
    }

    private int effectiveAttemptLimit(CreditRiskStepUp stepUp, CreditRiskStepUpProperties.TypePolicy policy) {
        int policyLimit = policy.getAttemptLimit() > 0 ? policy.getAttemptLimit()
            : properties.getDefaultAttemptLimit();
        int stepUpLimit = stepUp.getAttemptLimit() != null && stepUp.getAttemptLimit() > 0
            ? stepUp.getAttemptLimit() : policyLimit;
        return Math.min(stepUpLimit, policyLimit <= 0 ? stepUpLimit : policyLimit);
    }

    private ServiceException overLimit(CreditRiskStepUp stepUp, CreditApply apply, LocalDateTime now, String reason) {
        stepUp.setStepUpStatus(STATUS_MANUAL_REVIEW);
        stepUp.setCompletedTime(null);
        String action = StringUtils.blankToDefault(properties.getOverLimitAction(), STATUS_MANUAL_REVIEW)
            .toUpperCase(Locale.ROOT);
        stepUp.setRemark("ALERT".equals(action) ? "OVER_LIMIT_ALERT" : "OVER_LIMIT_MANUAL_REVIEW");
        Map<String, Object> root = readRoot(stepUp.getResultJson());
        appendAudit(root, auditEntry(stepUp.getVerificationOrderId(), null, stepUp, stepUp.getAttemptCount(),
            "SYSTEM", channel(apply), deviceHash(apply), now, reason, null, null, null));
        stepUp.setResultJson(writeRoot(root));
        persistInNewTransaction(stepUp);
        return new ServiceException("超过允许加验次数,已转人工复核或风险预警");
    }

    private Map<String, Object> auditEntry(Long verificationOrderId, String verificationRequestId,
                                           CreditRiskStepUp stepUp, Integer attemptNo, String operator,
                                           String channel, String deviceHash, LocalDateTime time, String result,
                                           java.math.BigDecimal score, String thresholdVersion, Integer resultVersion) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("verificationOrderId", verificationOrderId);
        entry.put("verificationRequestId", verificationRequestId);
        entry.put("sourceDecisionId", stepUp.getDecisionId());
        entry.put("stepUpId", stepUp.getStepUpId());
        entry.put("attemptNo", attemptNo);
        entry.put("operator", operator);
        entry.put("channel", channel);
        entry.put("deviceHash", deviceHash);
        entry.put("time", time.toString());
        entry.put("result", result);
        if (score != null) {
            entry.put("score", score);
        }
        if (StringUtils.isNotBlank(thresholdVersion)) {
            entry.put("thresholdVersion", thresholdVersion);
        }
        if (resultVersion != null) {
            entry.put("resultVersion", resultVersion);
        }
        return entry;
    }

    private void appendAudit(Map<String, Object> root, Map<String, Object> entry) {
        Object existing = root.get("attempts");
        List<Object> attempts = new ArrayList<>();
        if (existing instanceof List<?> list) {
            attempts.addAll(list);
        }
        attempts.add(entry);
        root.put("attempts", attempts);
    }

    private int countAuditResult(Map<String, Object> root, String result) {
        Object attempts = root.get("attempts");
        if (!(attempts instanceof List<?> list)) {
            return 0;
        }
        int count = 0;
        for (Object item : list) {
            if (item instanceof Map<?, ?> map && result.equals(String.valueOf(map.get("result")))) {
                count++;
            }
        }
        return count;
    }

    private Map<String, Object> readRoot(String json) {
        if (StringUtils.isBlank(json)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> parsed = jsonMapper.readValue(json, new TypeReference<Map<String, Object>>() { });
            return parsed == null ? new LinkedHashMap<>() : new LinkedHashMap<>(parsed);
        } catch (RuntimeException exception) {
            return new LinkedHashMap<>();
        }
    }

    private String writeRoot(Map<String, Object> root) {
        return jsonMapper.writeValueAsString(root);
    }

    private void updateStepUp(CreditRiskStepUp stepUp) {
        stepUp.setUpdateTime(LocalDateTime.now());
        if (stepUpMapper.updateById(stepUp) != 1) {
            throw new ServiceException("加验指令并发更新失败,请重试");
        }
    }

    /** 超限/过期标记需在调用方事务回滚后仍保留，避免重复发起自动加验。 */
    private void persistInNewTransaction(CreditRiskStepUp stepUp) {
        stepUp.setUpdateTime(LocalDateTime.now());
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.executeWithoutResult(status -> stepUpMapper.updateById(stepUp));
    }

    private CreditApply resolveApply(RemoteCreditActionBo command) {
        CreditApply apply = null;
        if (command.getLineId() != null) {
            CreditLine line = lineMapper.selectById(command.getLineId());
            if (line != null && line.getCreditContractId() != null) {
                apply = applyByContractId(line.getCreditContractId());
            }
        }
        if (apply == null && command.getCreditContractId() != null) {
            apply = applyByContractId(command.getCreditContractId());
        }
        if (apply == null && command.getLoanContractId() != null) {
            LoanContract loanContract = loanContractMapper.selectById(command.getLoanContractId());
            if (loanContract != null) {
                if (loanContract.getCreditContractId() != null) {
                    apply = applyByContractId(loanContract.getCreditContractId());
                }
                if (apply == null && loanContract.getLoanApplyId() != null) {
                    LoanApply loanApply = loanApplyMapper.selectById(loanContract.getLoanApplyId());
                    if (loanApply != null && loanApply.getCreditContractId() != null) {
                        apply = applyByContractId(loanApply.getCreditContractId());
                    }
                }
            }
        }
        if (apply == null) {
            throw new ServiceException("风险加验处置无法关联授信申请");
        }
        return apply;
    }

    private CreditApply applyByContractId(Long contractId) {
        CreditContract contract = contractMapper.selectById(contractId);
        return contract == null || contract.getApplyId() == null ? null : applyMapper.selectById(contract.getApplyId());
    }

    private String channel(CreditApply apply) {
        return apply == null ? "UNKNOWN" : StringUtils.blankToDefault(apply.getApplyChannel(), "UNKNOWN");
    }

    private String deviceHash(CreditApply apply) {
        return apply == null || StringUtils.isBlank(apply.getDeviceId()) ? null
            : DigestUtil.sha256Hex(apply.getDeviceId());
    }

    /** 当前加验尝试上下文。 */
    public record StepUpAttempt(Long stepUpId, Long decisionId, Integer attemptLimit, Integer attemptNo) {
    }

    /** risk 处置创建结果及回执视图。 */
    public record StepUpCreationResult(List<Long> verificationOrderIds, List<String> requiredVerifications,
                                       Integer remainingAttempts, LocalDateTime verificationExpireTime,
                                       List<CreditRiskStepUp> orders) {
    }
}
