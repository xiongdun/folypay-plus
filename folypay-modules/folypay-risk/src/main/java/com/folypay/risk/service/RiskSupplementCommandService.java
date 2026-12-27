package com.folypay.risk.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementEvidence;
import com.folypay.risk.api.domain.RemoteRiskSupplementResultVo;
import com.folypay.risk.api.domain.RemoteRiskSupplementSubmitBo;
import com.folypay.risk.core.decision.DecisionRequestFingerprint;
import com.folypay.risk.core.decision.DecisionResponseMapper;
import com.folypay.risk.core.decision.DecisionSnapshotCanonicalizer;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.RiskReviewTask;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ReviewStatus;
import com.folypay.risk.mapper.RiskReviewActionMapper;
import com.folypay.risk.mapper.RiskReviewTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 客户补件命令:原任务受理、原快照补充和同一稳定请求号重评。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Service
@RequiredArgsConstructor
public class RiskSupplementCommandService {

    private static final String CUSTOMER_URI_PREFIX = "customer-supplement:";

    private final IRiskDecisionService decisionService;
    private final IRiskReviewService reviewService;
    private final RiskReviewTaskMapper reviewTaskMapper;
    private final RiskReviewActionMapper reviewActionMapper;
    private final EvidencePayloadStorage payloadStorage;
    private final DecisionResponseMapper responseMapper;
    private final DecisionRequestFingerprint requestFingerprint;
    private final JsonMapper jsonMapper;

    /** 提交补件并按原请求号恢复关联重评,不创建无关联申请。 */
    public RemoteRiskSupplementResultVo submit(RemoteRiskSupplementSubmitBo request) {
        return submitInternal(request, false);
    }

    /** 异步受理补件提交与关联重评，立即返回处理中状态与关联决策编号。 */
    public RemoteRiskSupplementResultVo submitAsync(RemoteRiskSupplementSubmitBo request) {
        return submitInternal(request, true);
    }

    private RemoteRiskSupplementResultVo submitInternal(RemoteRiskSupplementSubmitBo request, boolean async) {
        validate(request);
        RiskDecision original = requiredOriginal(request.getDecisionId());
        validateOwnership(original, request.getCustomerId(), request.getBizId(), request.getBizNo());
        RiskReviewTask task = currentTask(original.getDecisionId());
        String reassessmentRequestId = reassessmentRequestId(original.getDecisionId(), request.getRequestId());
        RiskDecision linked = decisionService.queryByRequest(original.getSceneCode(), reassessmentRequestId);
        RemoteRiskDecisionVo existing = linked == null ? null : responseMapper.toRemote(linked);
        if (existing != null) {
            RemoteRiskDecisionBo current = buildReassessment(original, request, reassessmentRequestId);
            if (linked.getDecisionTime() != null) {
                current.setOccurredAt(linked.getDecisionTime());
            }
            String currentHash = requestFingerprint.calculate(current);
            if (linked.getRequestHash() != null && !linked.getRequestHash().equals(currentHash)) {
                throw new ServiceException("相同补件请求号的内容摘要与首次提交不一致");
            }
            return result(request, original, reassessmentRequestId, existing, task.getTaskStatus(), true);
        }

        if (!ReviewStatus.WAITING_SUPPLEMENT.getCode().equals(task.getTaskStatus())) {
            RiskReviewAction submitted = findCustomerSubmitAction(task.getReviewTaskId(), request.getRequestId());
            if (!ReviewStatus.IN_REVIEW.getCode().equals(task.getTaskStatus()) || submitted == null
                || !Objects.equals(submitted.getSupplementUri(), auditUri(request))) {
                throw new ServiceException("补件任务状态或首次提交内容已变化,不能使用当前请求重复受理");
            }
        } else {
            validateWaitingTask(task, request.getItemCodes());
            String operatorName = operatorName(request.getCustomerId());
            reviewService.submitSupplement(task.getReviewTaskId(), request.getItemCodes(),
                auditUri(request), "CUSTOMER_SUPPLEMENT", operatorId(task), operatorName);
        }
        RemoteRiskDecisionBo reassessmentRequest = buildReassessment(original, request, reassessmentRequestId);
        RemoteRiskDecisionVo reassessment = async
            ? reviewService.reassessAsync(task.getReviewTaskId(), reassessmentRequest,
                operatorId(task), operatorName(request.getCustomerId()))
            : reviewService.reassess(task.getReviewTaskId(), reassessmentRequest,
                operatorId(task), operatorName(request.getCustomerId()));
        return result(request, original, reassessmentRequestId, reassessment, task.getTaskStatus(), false);
    }

    /** 只读恢复补件事实;未生成重评但已受理时返回PROCESSING。 */
    public RemoteRiskSupplementResultVo get(String sceneCode, Long decisionId, Long customerId, String requestId) {
        if (StringUtils.isBlank(requestId) || decisionId == null || customerId == null) {
            throw new ServiceException("补件查单要素不完整");
        }
        RiskDecision original = requiredOriginal(decisionId);
        if (!Objects.equals(sceneCode, original.getSceneCode()) || !Objects.equals(customerId, original.getCustomerId())) {
            throw new ServiceException("补件与原申请归属不匹配");
        }
        String reassessmentRequestId = reassessmentRequestId(decisionId, requestId);
        RiskDecision linked = decisionService.queryByRequest(sceneCode, reassessmentRequestId);
        RiskReviewTask task = findCurrentTask(decisionId);
        if (linked != null) {
            return result(requestId, decisionId, reassessmentRequestId, responseMapper.toRemote(linked),
                task != null ? task.getTaskStatus() : null, true);
        }
        if (task == null) {
            return null;
        }
        RiskReviewAction submitted = findCustomerSubmitAction(task.getReviewTaskId(), requestId);
        if (submitted == null) {
            return null;
        }
        RemoteRiskSupplementResultVo result = new RemoteRiskSupplementResultVo();
        result.setRequestId(requestId);
        result.setDecisionId(decisionId);
        result.setReassessmentRequestId(reassessmentRequestId);
        result.setProcessStatus("PROCESSING");
        result.setFinalFlag(false);
        result.setDuplicated(true);
        result.setReviewStatus(task.getTaskStatus());
        return result;
    }

    private void validate(RemoteRiskSupplementSubmitBo request) {
        if (request == null || StringUtils.isBlank(request.getRequestId()) || request.getRequestId().length() > 64
            || request.getDecisionId() == null || request.getCustomerId() == null
            || request.getItemCodes() == null || request.getItemCodes().isEmpty()
            || request.getItemCodes().stream().anyMatch(StringUtils::isBlank)
            || request.getItemCodes().stream().distinct().count() != request.getItemCodes().size()) {
            throw new ServiceException("补件请求号、原决策、客户或项目列表不合法");
        }
        boolean hasContent = request.getContent() != null && !request.getContent().isEmpty();
        boolean hasEvidence = request.getEvidences() != null && !request.getEvidences().isEmpty();
        if (!hasContent && !hasEvidence) {
            throw new ServiceException("补充字段和材料引用不能同时为空");
        }
        if (hasEvidence) {
            for (RemoteRiskSupplementEvidence evidence : request.getEvidences()) {
                if (evidence == null || !request.getItemCodes().contains(evidence.getItemCode())
                    || evidence.getEvidenceResourceRef() == null
                    || !evidence.getEvidenceResourceRef().matches("oss://credit/supplement/[A-Za-z0-9/_\\-.]+")
                    || evidence.getEvidenceResourceRef().contains("..")
                    || evidence.getEvidenceSha256() == null
                    || !evidence.getEvidenceSha256().matches("(?i)[0-9a-f]{64}")) {
                    throw new ServiceException("补件材料类型、受控引用或SHA-256不合法");
                }
            }
        }
    }

    private RiskDecision requiredOriginal(Long decisionId) {
        RiskDecision original = decisionService.queryEntityById(decisionId);
        if (original == null) {
            throw new ServiceException("原风险决策不存在");
        }
        return original;
    }

    private void validateOwnership(RiskDecision original, Long customerId, Long bizId, String bizNo) {
        if (!Objects.equals(original.getCustomerId(), customerId) || !Objects.equals(original.getBizId(), bizId)
            || !Objects.equals(original.getBizNo(), bizNo) || !"SUPPLEMENT".equals(original.getRiskResult())
            || FinalFlag.Y.getCode().equals(original.getFinalFlag())) {
            throw new ServiceException("补件与原申请归属、业务状态不匹配");
        }
    }

    private RiskReviewTask currentTask(Long decisionId) {
        RiskReviewTask task = findCurrentTask(decisionId);
        if (task == null) {
            throw new ServiceException("原补件复审任务不存在");
        }
        return task;
    }

    private RiskReviewTask findCurrentTask(Long decisionId) {
        List<RiskReviewTask> tasks = reviewTaskMapper.selectList(QueryBuilder.lambda(RiskReviewTask.class)
            .eq(RiskReviewTask::getDecisionId, decisionId)
            .orderByDesc(RiskReviewTask::getReviewTaskId)
            .build());
        return tasks.isEmpty() ? null : tasks.getFirst();
    }

    private void validateWaitingTask(RiskReviewTask task, List<String> itemCodes) {
        if (task.getDueTime() != null && !task.getDueTime().isAfter(LocalDateTime.now())) {
            throw new ServiceException("补件已超时,不能继续提交");
        }
        List<RiskReviewAction> requests = reviewActionMapper.selectList(QueryBuilder.lambda(RiskReviewAction.class)
            .eq(RiskReviewAction::getReviewTaskId, task.getReviewTaskId())
            .eq(RiskReviewAction::getActionType, "REQUEST_SUPPLEMENT")
            .orderByDesc(RiskReviewAction::getActionSeq)
            .build());
        if (requests.isEmpty()) {
            throw new ServiceException("原补件要求不存在");
        }
        List<String> required = jsonMapper.readValue(requests.getFirst().getSupplementItems(), new TypeReference<>() {
        });
        if (!required.containsAll(itemCodes)) {
            throw new ServiceException("提交项目不属于原补件要求");
        }
    }

    private RiskReviewAction findCustomerSubmitAction(Long taskId, String requestId) {
        String prefix = CUSTOMER_URI_PREFIX + requestId + "|";
        return reviewActionMapper.selectList(QueryBuilder.lambda(RiskReviewAction.class)
            .eq(RiskReviewAction::getReviewTaskId, taskId)
            .eq(RiskReviewAction::getActionType, "SUBMIT_SUPPLEMENT")
            .orderByDesc(RiskReviewAction::getActionSeq)
            .build()).stream().filter(action -> action.getSupplementUri() != null
                && action.getSupplementUri().startsWith(prefix)).findFirst().orElse(null);
    }

    private String auditUri(RemoteRiskSupplementSubmitBo request) {
        String contentHash = DigestUtil.sha256Hex(jsonMapper.writeValueAsString(
            request.getContent() == null ? Map.of() : request.getContent()));
        return CUSTOMER_URI_PREFIX + request.getRequestId() + "|" + contentHash + "|"
            + jsonMapper.writeValueAsString(request.getEvidences());
    }

    private RemoteRiskDecisionBo buildReassessment(RiskDecision original, RemoteRiskSupplementSubmitBo request,
                                                    String reassessmentRequestId) {
        if (StringUtils.isBlank(original.getSnapshotUri())) {
            throw new ServiceException("原决策快照不可恢复,拒绝不完整重评");
        }
        String snapshotJson = payloadStorage.load("OSS", original.getSnapshotUri(), null, original.getSnapshotHash());
        Map<String, Object> snapshot = jsonMapper.readValue(snapshotJson, new TypeReference<>() {
        });
        Map<String, Object> merged = new LinkedHashMap<>(DecisionSnapshotCanonicalizer.canonicalize(snapshot));
        Map<String, Object> supplement = new LinkedHashMap<>();
        supplement.put("itemCodes", request.getItemCodes());
        supplement.put("content", request.getContent() == null ? Map.of() : request.getContent());
        supplement.put("evidences", request.getEvidences() == null ? List.of() : request.getEvidences());
        merged.put("supplement", supplement);

        RemoteRiskDecisionBo reassessment = buildRecoveryRequest(original, reassessmentRequestId);
        reassessment.setContextSnapshot(merged);
        reassessment.setOccurredAt(LocalDateTime.now());
        return reassessment;
    }

    private RemoteRiskDecisionBo buildRecoveryRequest(RiskDecision original, String reassessmentRequestId) {
        RemoteRiskDecisionBo request = new RemoteRiskDecisionBo();
        request.setSceneCode(original.getSceneCode());
        request.setRequestId(reassessmentRequestId);
        request.setBizType(original.getBizType());
        request.setBizId(original.getBizId());
        request.setBizNo(original.getBizNo());
        request.setCustomerId(original.getCustomerId());
        request.setProductId(original.getProductId());
        request.setChannelCode(original.getChannel());
        request.setOccurredAt(LocalDateTime.now());
        return request;
    }

    private RemoteRiskSupplementResultVo result(RemoteRiskSupplementSubmitBo request, RiskDecision original,
                                                 String reassessmentRequestId, RemoteRiskDecisionVo reassessment,
                                                 String reviewStatus, boolean duplicated) {
        return result(request.getRequestId(), original.getDecisionId(), reassessmentRequestId,
            reassessment, reviewStatus, duplicated);
    }

    private RemoteRiskSupplementResultVo result(String requestId, Long decisionId, String reassessmentRequestId,
                                                 RemoteRiskDecisionVo reassessment, String reviewStatus,
                                                 boolean duplicated) {
        if (reassessment == null) {
            throw new ServiceException("补件重评结果为空");
        }
        RiskDecision linked = decisionService.queryEntityById(reassessment.getDecisionId());
        if (linked == null || !Objects.equals(decisionId, linked.getOriginalDecisionId())) {
            throw new ServiceException("重评结果与原决策关联不一致");
        }
        RemoteRiskSupplementResultVo result = new RemoteRiskSupplementResultVo();
        result.setRequestId(requestId);
        result.setDecisionId(decisionId);
        result.setReassessmentDecisionId(reassessment.getDecisionId());
        result.setReassessmentRequestId(reassessmentRequestId);
        result.setProcessStatus(reassessment.getProcessStatus());
        result.setRiskResult(reassessment.getRiskResult());
        result.setFinalFlag(reassessment.getFinalFlag());
        result.setDuplicated(duplicated);
        result.setReviewStatus(reviewStatus);
        return result;
    }

    private String reassessmentRequestId(Long decisionId, String requestId) {
        return "SR-" + DigestUtil.sha256Hex(decisionId + "|" + requestId).substring(0, 40);
    }

    private Long operatorId(RiskReviewTask task) {
        return task.getAssigneeId() != null ? task.getAssigneeId() : 0L;
    }

    private String operatorName(Long customerId) {
        return "CUSTOMER_" + customerId;
    }
}
