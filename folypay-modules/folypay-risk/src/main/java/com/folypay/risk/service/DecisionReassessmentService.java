package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
import com.folypay.risk.domain.RiskDecision;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.Set;

/**
 * 加验、补件或资料新版本触发的关联重评；原决策不可变，仅当前有效版本推进业务。
 */
@Service
@RequiredArgsConstructor
public class DecisionReassessmentService {

    private static final Set<String> TRIGGERS = Set.of("STEP_UP", "SUPPLEMENT", "NEW_VERSION", "DOCUMENT_VERSION");

    private final DecisionApplicationService decisionApplicationService;
    private final IRiskDecisionService decisionService;

    /**
     * 以新请求流水号创建关联原决策的新决策，重复请求返回同一关联结果。
     *
     * @param originalDecisionId 原决策ID
     * @param request            重评请求，必须使用新的请求流水号
     * @param triggerType        触发类型
     * @return 当前处理状态或最终结果
     */
    public RemoteRiskDecisionVo reassess(Long originalDecisionId, RemoteRiskDecisionBo request, String triggerType) {
        if (!TRIGGERS.contains(triggerType)) {
            throw new ServiceException("不支持的重评触发类型: " + triggerType);
        }
        RiskDecision original = originalDecisionId == null ? null : decisionService.queryEntityById(originalDecisionId);
        if (original == null) {
            throw new ServiceException("原风险决策不存在: " + originalDecisionId);
        }
        validateRequest(original, request);
        RemoteRiskDecisionVo existing = decisionApplicationService.getDecision(request.getSceneCode(),
            request.getRequestId());
        if (existing != null) {
            RiskDecision linked = decisionService.queryEntityById(existing.getDecisionId());
            if (linked == null || !Objects.equals(originalDecisionId, linked.getOriginalDecisionId())) {
                throw new ServiceException("重评请求流水号与原决策关联不一致");
            }
            return existing;
        }
        if (request.getOriginalDecisionId() != null
            && !Objects.equals(originalDecisionId, request.getOriginalDecisionId())) {
            throw new ServiceException("重评请求的原决策关联不一致");
        }
        return decisionApplicationService.evaluate(request, originalDecisionId);
    }

    /**
     * 异步受理关联重评：立即返回新决策编号与处理状态，最终结论通过事件或查询获得。
     *
     * @param originalDecisionId 原决策ID
     * @param request            重评请求，必须使用新的请求流水号
     * @param triggerType        触发类型
     * @return 当前处理状态或已有结果
     */
    public RemoteRiskDecisionVo reassessAsync(Long originalDecisionId, RemoteRiskDecisionBo request, String triggerType) {
        if (!TRIGGERS.contains(triggerType)) {
            throw new ServiceException("不支持的重评触发类型: " + triggerType);
        }
        RiskDecision original = originalDecisionId == null ? null : decisionService.queryEntityById(originalDecisionId);
        if (original == null) {
            throw new ServiceException("原风险决策不存在: " + originalDecisionId);
        }
        validateRequest(original, request);
        RemoteRiskDecisionVo existing = decisionApplicationService.getDecision(request.getSceneCode(),
            request.getRequestId());
        if (existing != null) {
            RiskDecision linked = decisionService.queryEntityById(existing.getDecisionId());
            if (linked == null || !Objects.equals(originalDecisionId, linked.getOriginalDecisionId())) {
                throw new ServiceException("重评请求流水号与原决策关联不一致");
            }
            return existing;
        }
        if (request.getOriginalDecisionId() != null
            && !Objects.equals(originalDecisionId, request.getOriginalDecisionId())) {
            throw new ServiceException("重评请求的原决策关联不一致");
        }
        return decisionApplicationService.accept(request, originalDecisionId);
    }

    private void validateRequest(RiskDecision original, RemoteRiskDecisionBo request) {
        if (request == null) {
            throw new ServiceException("重评请求不能为空");
        }
        if (StringUtils.isBlank(request.getRequestId()) || request.getRequestId().equals(original.getRequestId())) {
            throw new ServiceException("重评必须使用新的请求流水号");
        }
        if (!Objects.equals(original.getSceneCode(), request.getSceneCode())
            || !Objects.equals(original.getCustomerId(), request.getCustomerId())
            || !Objects.equals(original.getBizId(), request.getBizId())
            || !Objects.equals(original.getProductId(), request.getProductId())) {
            throw new ServiceException("重评请求与原申请关联不一致");
        }
    }
}
