package com.folypay.risk.core.decision;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.model.ModelInvocationCommand;
import com.folypay.risk.core.model.ModelInvocationException;
import com.folypay.risk.core.model.ModelInvocationResult;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyArtifactDegradeException;
import com.folypay.risk.core.strategy.StrategyAssessmentEvaluator;
import com.folypay.risk.core.strategy.StrategyDegradePolicy;
import com.folypay.risk.core.strategy.StrategyExecutionResult;
import com.folypay.risk.core.strategy.StrategyExecutor;
import com.folypay.risk.core.strategy.StrategyStage;
import com.folypay.risk.core.strategy.StageAssessment;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskDecisionNode;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.vo.RiskListMatchResultVo;
import com.folypay.risk.enums.RiskListUnavailablePolicy;
import com.folypay.risk.service.IRiskListEntryService;
import com.folypay.risk.service.IRiskStrategyReleaseService;
import com.folypay.risk.service.ModelInvocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/** 正常在线模式下执行路由选中的不可变策略、有效名单和批准模型。 */
@Component
@RequiredArgsConstructor
public class ReleasedDecisionStrategyExecutor implements DecisionStrategyExecutor {

    private static final int MAX_RUNTIME_SUB_DEPTH = 5;

    private final IRiskStrategyReleaseService strategyReleaseService;
    private final IRiskListEntryService listEntryService;
    private final ModelInvocationService modelInvocationService;
    private final StrategyAssessmentEvaluator assessmentEvaluator;
    private final JsonMapper jsonMapper;
    private final StrategyExecutor strategyExecutor = new StrategyExecutor();

    @Override
    public void execute(DecisionContext context) {
        if (context.getVariableResolutionOutcome() != null) {
            context.setAssessment(new RiskAssessment(context.getVariableResolutionOutcome(), null, null,
                null, null, null, List.of(context.getVariableResolutionReason())));
            return;
        }
        if (context.getArtifactDegrade() != null) {
            executeArtifactDegrade(context, context.getArtifactDegrade());
            return;
        }
        if (context.budgetExceeded()) {
            context.setAssessment(new RiskAssessment(DecisionOutcome.WAITING_DATA, null, null, null, null, null,
                List.of("LATENCY_BUDGET_EXCEEDED")));
            context.getDecision().setWaitReason("LATENCY_BUDGET_EXCEEDED");
            return;
        }
        if (context.getStrategySession() == null || context.getVersion() == null) {
            throw new ServiceException("缺少发布路由固定的策略会话，禁止执行固定评分替代");
        }
        StrategyExecutionResult result = strategyReleaseService.executeDecision(context.getStrategySession(),
            context.getVariables());
        context.setStrategyResult(result);
        StrategyAssessmentEvaluator.AssessmentBuilder assessment = assessmentEvaluator.builder();
        AtomicInteger callSeq = new AtomicInteger();
        CompiledStrategy compiled = context.getStrategySession().compiledStrategy();
        context.setExperimentId(context.getStrategySession().experimentId());
        context.setExperimentGroup(context.getStrategySession().experimentGroup());
        if (compiled.staged()) {
            executeStaged(context, compiled, result.primary().executedNodeIds(), assessment, callSeq);
        } else {
            executeNodes(context, compiled, result.primary().executedNodeIds(), "", assessment, callSeq,
                List.of(compiled.strategyId() + ":" + compiled.version()), 0);
        }
        context.setAssessment(assessmentEvaluator.complete(assessment));
    }

    private void executeStaged(DecisionContext context, CompiledStrategy compiled,
                               List<String> primaryExecutedNodeIds,
                               StrategyAssessmentEvaluator.AssessmentBuilder assessment, AtomicInteger callSeq) {
        List<String> subPath = List.of(compiled.strategyId() + ":" + compiled.version());
        Map<String, StageAssessment> completedStages = new LinkedHashMap<>();
        for (int index = 0; index < compiled.stages().size(); index++) {
            StrategyStage stage = compiled.stages().get(index);
            List<StrategyNode> stageNodes = compiled.nodes().stream()
                .filter(node -> stage.code().equals(node.stage())).toList();
            if (stage.hasGate()) {
                StageAssessment prior = completedStages.get(stage.gateFromStage());
                String actualVerdict = prior == null ? null : prior.verdict();
                if (actualVerdict == null || !stage.allowedVerdicts().contains(actualVerdict)) {
                    List<String> skippedNodeIds = new ArrayList<>();
                    List<Map<String, Object>> gateBlockedNodes = new ArrayList<>();
                    for (StrategyNode node : stageNodes) {
                        skippedNodeIds.add(node.nodeId());
                        Map<String, Object> detail = new LinkedHashMap<>();
                        detail.put("nodeId", node.nodeId());
                        detail.put("stage", stage.code());
                        detail.put("gateFromStage", stage.gateFromStage());
                        detail.put("actualVerdict", actualVerdict);
                        detail.put("allowedVerdicts", stage.allowedVerdicts());
                        gateBlockedNodes.add(detail);
                        recordSkippedNode(context, compiled, node, stage, actualVerdict, detail);
                    }
                    StageAssessment skippedStage = new StageAssessment(stage.code(), "SKIPPED",
                        List.of("STAGE_GATE_BLOCKED"), null, null, List.of(), skippedNodeIds, gateBlockedNodes);
                    context.recordStage(skippedStage);
                    completedStages.put(stage.code(), skippedStage);
                    continue;
                }
            }
            List<String> stageExecuted = primaryExecutedNodeIds.stream()
                .filter(nodeId -> {
                    StrategyNode node = compiled.node(nodeId);
                    return node != null && stage.code().equals(node.stage());
                }).toList();
            StrategyAssessmentEvaluator.AssessmentBuilder stageAssessment =
                assessmentEvaluator.stageBuilder(assessment, stage.code());
            executeNodes(context, compiled, stageExecuted, "", stageAssessment, callSeq, subPath, 0);
            StageAssessment completed = assessmentEvaluator.completeStage(stageAssessment, stageExecuted,
                List.of(), List.of());
            context.recordStage(completed);
            completedStages.put(stage.code(), completed);
        }
    }

    private void recordSkippedNode(DecisionContext context, CompiledStrategy compiled, StrategyNode node,
                                   StrategyStage stage, String actualVerdict, Map<String, Object> detail) {
        RiskDecisionNode evidence = startNode(context, node, node.nodeId());
        evidence.setNodeStatus("SKIPPED");
        String message = "阶段门控未通过，跳过节点: stage=" + stage.code() + ", gateFromStage="
            + stage.gateFromStage() + ", actualVerdict=" + actualVerdict + ", allowedVerdicts="
            + stage.allowedVerdicts();
        evidence.setDegradeCode("STAGE_GATE_BLOCKED");
        evidence.setDegradeSource("STAGE_GATE");
        evidence.setDegradeReason(message);
        evidence.setErrorCode("STAGE_GATE_BLOCKED");
        evidence.setErrorMsg(message);
        String detailJson = jsonMapper.writeValueAsString(detail);
        evidence.setImpactScope(detailJson);
        evidence.setOutputSummary(detailJson);
        finishNode(evidence);
        context.getStrategyNodes().add(evidence);
    }

    private void executeNodes(DecisionContext context, CompiledStrategy compiled, List<String> executedNodeIds,
                              String prefix, StrategyAssessmentEvaluator.AssessmentBuilder assessment,
                              AtomicInteger callSeq, List<String> subPath, int depth) {
        for (String nodeId : executedNodeIds) {
            StrategyNode node = compiled.node(nodeId);
            if (node == null) {
                throw new ServiceException("执行结果引用了策略制品之外的节点: " + nodeId);
            }
            String evidenceNodeId = prefix + node.nodeId();
            RiskDecisionNode evidence = startNode(context, node, evidenceNodeId);
            context.getStrategyNodes().add(evidence);
            long nodeStartNanos = System.nanoTime();
            try {
                executeNode(context, compiled, node, evidenceNodeId, prefix, assessment, callSeq, subPath,
                    depth, evidence);
                if (!"DEGRADED".equals(evidence.getNodeStatus()) && !"FAIL".equals(evidence.getNodeStatus())) {
                    checkNodeTimeout(node, nodeStartNanos, evidence);
                }
                if (evidence.getNodeStatus() == null) {
                    evidence.setNodeStatus("SUCCESS");
                }
            } catch (RuntimeException exception) {
                if (!handleNodeFailure(node, evidence, exception, assessment)) {
                    evidence.setNodeStatus("FAIL");
                    finishNode(evidence);
                    throw exception;
                }
            }
            finishNode(evidence);
        }
    }

    private void executeNode(DecisionContext context, CompiledStrategy compiled, StrategyNode node,
                             String evidenceNodeId, String prefix,
                             StrategyAssessmentEvaluator.AssessmentBuilder assessment, AtomicInteger callSeq,
                             List<String> subPath, int depth, RiskDecisionNode evidence) {
        switch (node.nodeType()) {
            case "RULE_SET", "DECISION_TABLE" -> {
                List<RiskDecisionRuleHit> hits = assessmentEvaluator.evaluateRules(node, context.getVariables(),
                    context.getVersion(), assessment);
                hits.forEach(hit -> context.addRuleHit(evidenceNodeId, hit));
                hits.stream().filter(hit -> "Y".equals(hit.getHitFlag())).reduce((first, second) -> second)
                    .ifPresent(hit -> evidence.setOutputSummary(hit.getEvidenceData()));
            }
            case "DECISION_TREE" -> {
                List<RiskDecisionRuleHit> hits = assessmentEvaluator.evaluateDecisionTree(node,
                    context.getVariables(), context.getVersion(), assessment);
                hits.forEach(hit -> context.addRuleHit(evidenceNodeId, hit));
                hits.stream().filter(hit -> "Y".equals(hit.getHitFlag())).reduce((first, second) -> second)
                    .ifPresent(hit -> evidence.setOutputSummary(hit.getEvidenceData()));
            }
            case "LIST" -> evaluateList(context, node, evidenceNodeId, assessment, evidence);
            case "MODEL", "SCORECARD" -> invokeModel(context, node, evidenceNodeId, assessment, evidence,
                callSeq.incrementAndGet());
            case "LIMIT", "PRICING" -> assessmentEvaluator.applyAmountOrPricing(node, context.getVariables(), assessment);
            case "SUB_STRATEGY" -> executeSubStrategy(context, compiled, node, prefix, assessment, callSeq,
                subPath, depth, evidence);
            default -> throw new ServiceException("在线主链不支持的策略节点类型: " + node.nodeType());
        }
    }

    private void executeArtifactDegrade(DecisionContext context, StrategyArtifactDegradeException degrade) {
        String path = degrade.degradePath();
        if (!StrategyDegradePolicy.MANUAL.equals(path) && !StrategyDegradePolicy.WAITING_DATA.equals(path)) {
            throw new ServiceException("策略制品异常未批准人工或等待数据降级路径: " + degrade.getMessage(), degrade);
        }
        DecisionOutcome outcome = StrategyDegradePolicy.WAITING_DATA.equals(path)
            ? DecisionOutcome.WAITING_DATA : DecisionOutcome.MANUAL;
        RiskDecisionNode evidence = new RiskDecisionNode();
        evidence.setDecisionId(context.getDecision().getDecisionId());
        evidence.setAttemptNo(context.getDecision().getAttemptNo());
        evidence.setNodeId("strategyArtifact");
        evidence.setNodeName("strategyArtifact");
        evidence.setNodeType("DEGRADE");
        evidence.setStrategyVersion(degrade.strategyVersion());
        evidence.setRuleArtifactHash(degrade.artifactHash());
        evidence.setExecutionMode("REAL");
        evidence.setNodeStatus("DEGRADED");
        evidence.setDegradeCode(degrade.degradeCode());
        evidence.setDegradeSource("STRATEGY_ARTIFACT");
        evidence.setDegradeReason(degrade.getMessage());
        evidence.setErrorCode(degrade.degradeCode());
        evidence.setErrorMsg(degrade.getMessage());
        Map<String, Object> scope = new LinkedHashMap<>();
        scope.put("degradePath", path);
        scope.put("releaseId", degrade.releaseId());
        scope.put("strategyVersionId", degrade.strategyVersionId());
        scope.put("strategyVersion", degrade.strategyVersion());
        scope.put("artifactHash", degrade.artifactHash());
        evidence.setImpactScope(jsonMapper.writeValueAsString(scope));
        evidence.setStartTime(LocalDateTime.now());
        evidence.setEndTime(evidence.getStartTime());
        evidence.setCostTime(0L);
        context.getStrategyNodes().add(evidence);
        context.setAssessment(new RiskAssessment(outcome, null, null, null, null, null,
            List.of(degrade.degradeCode())));
    }

    private void checkNodeTimeout(StrategyNode node, long nodeStartNanos, RiskDecisionNode evidence) {
        Map<String, Object> configuration = node.configuration();
        Long timeoutMs = longValue(configuration.get("timeoutMs") != null ? configuration.get("timeoutMs")
            : configuration.get("timeoutMillis"));
        if (timeoutMs == null || timeoutMs <= 0) {
            return;
        }
        long elapsedMs = (System.nanoTime() - nodeStartNanos) / 1_000_000L;
        if (elapsedMs > timeoutMs) {
            evidence.setErrorCode("NODE_TIMEOUT");
            evidence.setErrorMsg("节点执行超时: " + node.nodeId() + " elapsed=" + elapsedMs + "ms > " + timeoutMs + "ms");
            throw new ServiceException(evidence.getErrorMsg(),
                new java.util.concurrent.TimeoutException(evidence.getErrorMsg()));
        }
    }

    private boolean handleNodeFailure(StrategyNode node, RiskDecisionNode evidence, RuntimeException exception,
                                      StrategyAssessmentEvaluator.AssessmentBuilder assessment) {
        String degradePath;
        try {
            degradePath = StrategyDegradePolicy.nodePath(node.configuration());
        } catch (RuntimeException invalid) {
            throw new ServiceException(invalid.getMessage(), invalid);
        }
        if (degradePath == null || StrategyDegradePolicy.FAIL.equals(degradePath)) {
            evidence.setNodeStatus("FAIL");
            if (evidence.getErrorCode() == null) {
                evidence.setErrorCode("NODE_EXECUTION_FAILED");
            }
            if (evidence.getErrorMsg() == null) {
                evidence.setErrorMsg(exception.getMessage());
            }
            return false;
        }
        String code = evidence.getErrorCode() != null ? evidence.getErrorCode()
            : isTimeout(exception) ? "NODE_TIMEOUT" : "NODE_EXECUTION_FAILED";
        if (!StrategyDegradePolicy.MANUAL.equals(degradePath)
            && !StrategyDegradePolicy.WAITING_DATA.equals(degradePath)) {
            throw new ServiceException("节点降级路径仅批准FAIL、MANUAL或WAITING_DATA: " + node.nodeId());
        }
        evidence.setNodeStatus("DEGRADED");
        evidence.setDegradeCode(code);
        evidence.setDegradeSource("STRATEGY_NODE");
        evidence.setDegradeReason(exception.getMessage());
        evidence.setErrorCode(code);
        evidence.setErrorMsg(exception.getMessage());
        Map<String, Object> scope = new LinkedHashMap<>();
        scope.put("nodeId", evidence.getNodeId());
        scope.put("nodeType", node.nodeType());
        scope.put("degradePath", degradePath);
        scope.put("errorCode", code);
        scope.put("timeoutMs", node.configuration().get("timeoutMs") != null
            ? node.configuration().get("timeoutMs") : node.configuration().get("timeoutMillis"));
        evidence.setImpactScope(jsonMapper.writeValueAsString(scope));
        assessmentEvaluator.degrade(assessment, degradePath, code);
        return true;
    }

    private boolean isTimeout(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof java.util.concurrent.TimeoutException
                || current.getClass().getSimpleName().toLowerCase().contains("timeout")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private void executeSubStrategy(DecisionContext context, CompiledStrategy parent, StrategyNode node,
                                    String prefix, StrategyAssessmentEvaluator.AssessmentBuilder assessment,
                                    AtomicInteger callSeq, List<String> subPath, int depth,
                                    RiskDecisionNode evidence) {
        CompiledStrategy sub = parent.subStrategy(node.nodeId());
        if (sub == null) {
            throw new ServiceException("子策略节点未固定编译版本: " + node.nodeId());
        }
        if (depth >= MAX_RUNTIME_SUB_DEPTH) {
            throw new ServiceException("子策略嵌套超过最大深度(" + MAX_RUNTIME_SUB_DEPTH + "): "
                + String.join(" -> ", subPath) + " -> " + sub.strategyId() + ":" + sub.version());
        }
        String key = sub.strategyId() + ":" + sub.version();
        if (subPath.contains(key)) {
            throw new ServiceException("子策略存在循环引用: " + String.join(" -> ", subPath) + " -> " + key);
        }
        List<String> nestedPath = new java.util.ArrayList<>(subPath);
        nestedPath.add(key);
        List<String> subExecuted = strategyExecutor.execute(sub, context.getVariables());
        String subPrefix = prefix + node.nodeId() + "/";
        executeNodes(context, sub, subExecuted, subPrefix, assessment, callSeq, List.copyOf(nestedPath), depth + 1);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("strategyId", sub.strategyId());
        summary.put("version", sub.version());
        summary.put("artifactHash", sub.artifactHash());
        summary.put("executedNodeIds", subExecuted);
        summary.put("nestedPath", List.copyOf(nestedPath));
        evidence.setOutputSummary(jsonMapper.writeValueAsString(summary));
    }

    private void evaluateList(DecisionContext context, StrategyNode node, String evidenceNodeId,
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
            .forEach(hit -> context.addRuleHit(evidenceNodeId, hit));
        evidence.setOutputSummary(jsonMapper.writeValueAsString(Map.of("available", matches.available(),
            "matchCount", matches.entries().size())));
    }

    private void invokeModel(DecisionContext context, StrategyNode node, String evidenceNodeId,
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
                modelVersionId, modelInputs(node, context.getVariables()), timeoutMillis,
                context.getDecision().getProductId(), context.getDecision().getChannel(),
                context.getDecision().getCustomerGroup()));
            context.addModelResult(evidenceNodeId, result.evidence());
            assessmentEvaluator.applyModel(node, result.executionResult(), assessment);
            evidence.setOutputSummary(jsonMapper.writeValueAsString(Map.of(
                "modelCode", result.evidence().getModelCode(), "modelVersion", result.evidence().getModelVersion(),
                "artifactHash", result.evidence().getArtifactHash(), "status", result.evidence().getModelStatus())));
        } catch (ServiceException exception) {
            RiskDecisionModel failedEvidence = invocationEvidence(exception);
            if (failedEvidence != null) {
                context.addModelResult(evidenceNodeId, failedEvidence);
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
        String action;
        try {
            action = StrategyDegradePolicy.nodePath(configuration);
        } catch (RuntimeException invalid) {
            throw new ServiceException(invalid.getMessage(), invalid);
        }
        if (action == null) {
            action = StrategyDegradePolicy.FAIL;
        }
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
        evidence.setErrorCode("MODEL_INVOCATION_FAILED");
        evidence.setErrorMsg(exception.getMessage());
        evidence.setImpactScope(jsonMapper.writeValueAsString(Map.of("nodeId", evidence.getNodeId(),
            "degradePath", action, "modelVersionId", String.valueOf(configuration.get("modelVersionId")))));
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

    private RiskDecisionNode startNode(DecisionContext context, StrategyNode node, String evidenceNodeId) {
        RiskDecisionNode evidence = new RiskDecisionNode();
        evidence.setDecisionId(context.getDecision().getDecisionId());
        evidence.setAttemptNo(context.getDecision().getAttemptNo());
        evidence.setNodeId(evidenceNodeId);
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
