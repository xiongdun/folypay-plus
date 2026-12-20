package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.model.ModelInvocationCommand;
import com.folypay.risk.core.model.ModelInvocationException;
import com.folypay.risk.core.model.ModelInvocationResult;
import com.folypay.risk.core.strategy.StrategyAssessmentEvaluator;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.vo.RiskListMatchResultVo;
import com.folypay.risk.enums.RiskListUnavailablePolicy;
import com.folypay.risk.service.IRiskListEntryService;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.ModelInvocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 正常在线模式下执行路由选中的不可变策略、有效名单和批准模型。 */
@Component
@RequiredArgsConstructor
public class ReleasedDecisionStrategyExecutor implements DecisionStrategyExecutor {

    private final IRiskStrategyReleaseService strategyReleaseService;
    private final IRiskListEntryService listEntryService;
    private final ModelInvocationService modelInvocationService;
    private final StrategyAssessmentEvaluator assessmentEvaluator;
    private final JsonMapper jsonMapper;

    @Override
    public void execute(DecisionContext context) {
        if (context.getVariableResolutionOutcome() != null) {
            context.setAssessment(new RiskAssessment(context.getVariableResolutionOutcome(), null, null,
                null, null, null, List.of(context.getVariableResolutionReason())));
            return;
        }
        if (context.getStrategySession() == null || context.getVersion() == null) {
            throw new ServiceException("缺少发布路由固定的策略会话，禁止执行固定评分替代");
        }
        StrategyExecutionResult result = strategyReleaseService.executeDecision(context.getStrategySession(),
            context.getVariables());
        context.setStrategyResult(result);
        StrategyAssessmentEvaluator.AssessmentBuilder assessment = assessmentEvaluator.builder();
        int callSeq = 0;
        for (String nodeId : result.primary().executedNodeIds()) {
            StrategyNode node = context.getStrategySession().compiledStrategy().node(nodeId);
            if (node == null) {
                throw new ServiceException("执行结果引用了策略制品之外的节点: " + nodeId);
            }
            RiskDecisionNode evidence = startNode(context, node);
            context.getStrategyNodes().add(evidence);
            switch (node.nodeType()) {
                case "RULE_SET", "DECISION_TABLE" -> assessmentEvaluator.evaluateRules(node, context.getVariables(),
                    context.getVersion(), assessment).forEach(hit -> context.addRuleHit(nodeId, hit));
                case "LIST" -> evaluateList(context, node, assessment, evidence);
                case "MODEL", "SCORECARD" -> {
                    callSeq++;
                    invokeModel(context, node, assessment, evidence, callSeq);
                }
                case "LIMIT", "PRICING" -> assessmentEvaluator.applyAmountOrPricing(node, context.getVariables(), assessment);
                default -> throw new ServiceException("在线主链不支持的策略节点类型: " + node.nodeType());
            }
            if (evidence.getNodeStatus() == null) {
                evidence.setNodeStatus("SUCCESS");
            }
            finishNode(evidence);
        }
        context.setAssessment(assessmentEvaluator.complete(assessment));
    }

    private void evaluateList(DecisionContext context, StrategyNode node,
                              StrategyAssessmentEvaluator.AssessmentBuilder assessment, RiskDecisionNode evidence) {
        Map<String, Object> configuration = node.configuration();
        String subjectType = text(configuration.get("subjectType"), "CUSTOMER");
        String subjectHash = subjectHash(context, configuration);
        RiskListUnavailablePolicy unavailablePolicy = RiskListUnavailablePolicy.valueOf(
            text(configuration.get("unavailablePolicy"), "FAIL_FAST"));
        RiskListMatchResultVo matches = listEntryService.matchEffective(subjectType, subjectHash,
            context.getDecision().getDecisionTime(), unavailablePolicy);
        if (matches.degraded()) {
            evidence.setNodeStatus("DEGRADED");
            evidence.setDegradeCode(matches.degradeCode());
            evidence.setDegradeSource("RISK_LIST");
            evidence.setDegradeReason(matches.degradeReason());
            evidence.setImpactScope(jsonMapper.writeValueAsString(Map.of("nodeId", node.nodeId(),
                "subjectType", subjectType, "subjectHash", subjectHash)));
            assessmentEvaluator.degrade(assessment, text(configuration.get("unavailableAction"), "MANUAL"),
                matches.degradeCode());
            return;
        }
        assessmentEvaluator.applyListEntries(node, matches.entries(), context.getVersion(), assessment)
            .forEach(hit -> context.addRuleHit(node.nodeId(), hit));
        evidence.setOutputSummary(jsonMapper.writeValueAsString(Map.of("available", matches.available(),
            "matchCount", matches.entries().size())));
    }

    private void invokeModel(DecisionContext context, StrategyNode node,
                             StrategyAssessmentEvaluator.AssessmentBuilder assessment,
                             RiskDecisionNode evidence, int callSeq) {
        Map<String, Object> configuration = node.configuration();
        Long modelVersionId = longValue(configuration.get("modelVersionId"));
        if (modelVersionId == null) {
            throw new ServiceException("模型节点缺少固定模型版本ID: " + node.nodeId());
        }
        Long timeoutMillis = longValue(configuration.get("timeoutMs") == null
            ? configuration.get("timeoutMillis") : configuration.get("timeoutMs"));
        try {
            ModelInvocationResult result = modelInvocationService.execute(new ModelInvocationCommand(
                context.getDecision().getDecisionId(), null, context.getDecision().getAttemptNo(), callSeq,
                modelVersionId, modelInputs(node, context.getVariables()), timeoutMillis));
            context.addModelResult(node.nodeId(), result.evidence());
            assessmentEvaluator.applyModel(node, result.executionResult(), assessment);
            evidence.setOutputSummary(jsonMapper.writeValueAsString(Map.of(
                "modelCode", result.evidence().getModelCode(), "modelVersion", result.evidence().getModelVersion(),
                "artifactHash", result.evidence().getArtifactHash(), "status", result.evidence().getModelStatus())));
        } catch (ServiceException exception) {
            RiskDecisionModel failedEvidence = invocationEvidence(exception);
            if (failedEvidence != null) {
                context.addModelResult(node.nodeId(), failedEvidence);
            }
            degradeModel(configuration, evidence, exception, "模型加载或真实调用失败", assessment);
        }
    }

    private RiskDecisionModel invocationEvidence(ServiceException exception) {
        Throwable current = exception;
        while (current != null) {
            if (current instanceof ModelInvocationException failure) {
                return failure.getEvidence();
            }
            current = current.getCause();
        }
        return null;
    }

    private void degradeModel(Map<String, Object> configuration, RiskDecisionNode evidence,
                              ServiceException exception, String source,
                              StrategyAssessmentEvaluator.AssessmentBuilder assessment) {
        String action = text(configuration.get("onFailure"), "FAIL");
        evidence.setErrorCode("MODEL_INVOCATION_FAILED");
        evidence.setErrorMsg(exception.getMessage());
        if ("FAIL".equals(action)) {
            evidence.setNodeStatus("FAIL");
            finishNode(evidence);
            if (invocationEvidence(exception) == null) {
                throw new ServiceException(exception.getMessage(),
                    new ModelInvocationException(exception.getMessage(), exception, null));
            }
            throw exception;
        }
        if (!"MANUAL".equals(action) && !"WAITING_DATA".equals(action)) {
            throw new ServiceException("模型节点仅批准FAIL、MANUAL或WAITING_DATA降级路径", exception);
        }
        evidence.setNodeStatus("DEGRADED");
        evidence.setDegradeCode("MODEL_INVOCATION_FAILED");
        evidence.setDegradeSource(source);
        evidence.setDegradeReason(exception.getMessage());
        evidence.setImpactScope(jsonMapper.writeValueAsString(Map.of("nodeId", evidence.getNodeId())));
        assessmentEvaluator.degrade(assessment, action, "MODEL_INVOCATION_FAILED");
    }

    private Map<String, Object> modelInputs(StrategyNode node, Map<String, Object> variables) {
        Object configured = node.configuration().get("inputVariables");
        if (configured == null) {
            configured = node.configuration().get("inputs");
        }
        if (configured == null) {
            return new LinkedHashMap<>(variables);
        }
        if (!(configured instanceof List<?> list)) {
            throw new ServiceException("模型节点inputVariables必须为数组: " + node.nodeId());
        }
        Map<String, Object> inputs = new LinkedHashMap<>();
        for (Object code : list) {
            inputs.put(code.toString(), variables.get(code.toString()));
        }
        return inputs;
    }

    private String subjectHash(DecisionContext context, Map<String, Object> configuration) {
        Object direct = configuration.get("subjectHash");
        if (direct != null && StringUtils.isNotBlank(direct.toString())) {
            return direct.toString();
        }
        Object variable = configuration.get("subjectHashVariable");
        if (variable != null) {
            Object value = context.getVariables().get(variable.toString());
            if (value != null && StringUtils.isNotBlank(value.toString())) {
                return value.toString();
            }
        }
        for (String key : List.of("listSubjectHash", "subjectHash", "customerSubjectHash")) {
            Object value = context.getVariables().get(key);
            if (value != null && StringUtils.isNotBlank(value.toString())) {
                return value.toString();
            }
        }
        if (context.getDecision().getCustomerId() != null) {
            return EncryptUtils.encryptBySha256(String.valueOf(context.getDecision().getCustomerId()));
        }
        throw new ServiceException("名单节点缺少决策对象检索哈希");
    }

    private RiskDecisionNode startNode(DecisionContext context, StrategyNode node) {
        RiskDecisionNode evidence = new RiskDecisionNode();
        evidence.setDecisionId(context.getDecision().getDecisionId());
        evidence.setAttemptNo(context.getDecision().getAttemptNo());
        evidence.setNodeId(node.nodeId());
        evidence.setNodeName(node.nodeId());
        evidence.setNodeType(node.nodeType());
        evidence.setStrategyVersion(context.getVersion().strategyVersion());
        evidence.setRuleArtifactHash(context.getVersion().ruleArtifactVersion());
        evidence.setExecutionMode(context.getStrategyResult().primary().releaseMode());
        evidence.setStartTime(LocalDateTime.now());
        evidence.setCostTime(0L);
        evidence.setInputSummary(jsonMapper.writeValueAsString(context.getVariables()));
        return evidence;
    }

    private void finishNode(RiskDecisionNode evidence) {
        evidence.setEndTime(LocalDateTime.now());
        if (evidence.getCostTime() == null) {
            evidence.setCostTime(0L);
        }
    }

    private Long longValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(value.toString());
    }

    private static String text(Object value, String defaultValue) {
        return value == null || StringUtils.isBlank(value.toString()) ? defaultValue : value.toString();
    }
}
