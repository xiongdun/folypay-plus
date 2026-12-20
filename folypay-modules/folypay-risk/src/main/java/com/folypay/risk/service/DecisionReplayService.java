package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.core.decision.DecisionSnapshotCanonicalizer;
import com.folypay.risk.core.decision.DecisionVersion;
import com.folypay.risk.core.decision.RiskAssessment;
import com.folypay.risk.core.evidence.DecisionEvidence;
import com.folypay.risk.core.evidence.EvidencePayloadStorage;
import com.folypay.risk.core.evidence.HistoricalArtifactStore;
import com.folypay.risk.core.evidence.HistoricalModelArtifact;
import com.folypay.risk.core.evidence.HistoricalStrategyArtifact;
import com.folypay.risk.core.model.ModelExecutionRequest;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelExecutor;
import com.folypay.risk.core.model.ModelMetadata;
import com.folypay.risk.core.strategy.CompiledStrategy;
import com.folypay.risk.core.strategy.StrategyCompiler;
import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
import com.folypay.risk.core.strategy.StrategyExecutor;
import com.folypay.risk.core.strategy.StrategyAssessmentEvaluator;
import com.folypay.risk.core.strategy.StrategyNode;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.vo.DecisionReplayReportVo;
import com.folypay.risk.domain.vo.ModelReplayResultVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 仅使用原快照和历史制品的确定性回放，不包含任何外部变量解析或数据源调用。
 */
@Service
@RequiredArgsConstructor
public class DecisionReplayService {

    private static final String SUPPORTED_ENGINE_VERSION = "ENGINE-1";

    private final DecisionEvidenceQueryService evidenceQueryService;
    private final HistoricalArtifactStore artifactStore;
    private final EvidencePayloadStorage payloadStorage;
    private final StrategyDefinitionCodec strategyCodec;
    private final JsonMapper jsonMapper;
    private final List<ModelExecutor> modelExecutors;
    private final StrategyCompiler strategyCompiler = new StrategyCompiler();
    private final StrategyExecutor strategyExecutor = new StrategyExecutor();
    private final StrategyAssessmentEvaluator assessmentEvaluator = new StrategyAssessmentEvaluator(
        new StrategyDefinitionCodec(), JsonMapper.builder().build());

    /** 执行回放并返回完整一致/差异报告。 */
    public DecisionReplayReportVo replay(Long decisionId) {
        DecisionEvidence evidence = evidenceQueryService.getReplayEvidence(decisionId);
        if (evidence == null) {
            throw new ServiceException("决策在线或归档证据不存在: " + decisionId);
        }
        RiskDecision decision = evidence.decision();
        String originalMachineResult = originalMachineResult(evidence);
        try {
            Map<String, Object> snapshot = loadOriginalSnapshot(evidence);
            HistoricalStrategyArtifact historical = artifactStore.loadStrategy(decision);
            if (!SUPPORTED_ENGINE_VERSION.equals(historical.engineVersion())
                || !Objects.equals(decision.getEngineVersion(), historical.engineVersion())) {
                throw new ServiceException("历史策略引擎版本不受当前回放器支持: " + historical.engineVersion());
            }
            CompiledStrategy strategy = strategyCompiler.compile(strategyCodec.parse(historical.content()));
            if (!Objects.equals(strategy.version(), decision.getStrategyVersion())
                || !strategy.artifactHash().equalsIgnoreCase(decision.getRuleArtifactHash())) {
                throw new ServiceException("历史策略制品哈希或版本校验失败，已停止回放: expected="
                    + decision.getStrategyVersion() + "/" + decision.getRuleArtifactHash()
                    + ", actual=" + strategy.version() + "/" + strategy.artifactHash());
            }
            List<String> replayedNodes = strategyExecutor.execute(strategy, snapshot);
            List<String> originalNodes = evidence.nodes().stream()
                .filter(node -> Objects.equals(node.getAttemptNo(), decision.getAttemptNo()))
                .filter(node -> !"TECHNICAL".equals(node.getNodeType()))
                .map(node -> node.getNodeId()).toList();
            List<String> differences = new ArrayList<>();
            if (!originalNodes.equals(replayedNodes)) {
                differences.add("STRATEGY_NODES_DIFFERENT: original=" + originalNodes + ", replayed=" + replayedNodes);
            }
            ReplayedModels replayedModels = replayModels(evidence, differences);
            RiskAssessment replayed = replayAssessment(evidence, decision, strategy, snapshot, replayedNodes,
                replayedModels, differences);
            compareDecision(decision, originalMachineResult, replayed, differences);
            List<ModelReplayResultVo> models = replayedModels.reports();
            boolean consistent = differences.isEmpty();
            return new DecisionReplayReportVo(decisionId, consistent ? "CONSISTENT" : "DIFFERENT", consistent,
                originalMachineResult, decision.getRiskResult(), replayed.outcome().name(), decision.getRiskScore(),
                replayed.riskScore(), decision.getStrategyVersion(), decision.getRuleArtifactHash(), replayedNodes,
                models, differences);
        } catch (RuntimeException exception) {
            return new DecisionReplayReportVo(decisionId, "REPLAY_FAILED", false, originalMachineResult,
                decision.getRiskResult(), null, decision.getRiskScore(), null, decision.getStrategyVersion(),
                decision.getRuleArtifactHash(), List.of(), List.of(),
                List.of("REPLAY_EXECUTION_ERROR: " + safeMessage(exception)));
        }
    }

    private Map<String, Object> loadOriginalSnapshot(DecisionEvidence evidence) {
        RiskDecision decision = evidence.decision();
        if (StringUtils.isNotBlank(decision.getSnapshotUri())) {
            String content = payloadStorage.load("OSS", decision.getSnapshotUri(), null, decision.getSnapshotHash());
            Map<String, Object> snapshot = jsonMapper.readValue(content, new TypeReference<>() {
            });
            return DecisionSnapshotCanonicalizer.canonicalize(snapshot);
        }
        Map<String, Object> snapshot = new TreeMap<>();
        evidence.features().stream()
            .filter(feature -> Objects.equals(feature.getAttemptNo(), decision.getAttemptNo()))
            .forEach(feature -> snapshot.put(feature.getVariableCode(), featureValue(feature)));
        if (snapshot.isEmpty()) {
            throw new ServiceException("原决策变量快照为空，无法确定性回放");
        }
        String snapshotJson = DecisionSnapshotCanonicalizer.toJson(jsonMapper, snapshot);
        if (StringUtils.isBlank(decision.getSnapshotHash())
            || !decision.getSnapshotHash().equalsIgnoreCase(EncryptUtils.encryptBySha256(snapshotJson))) {
            throw new ServiceException("原决策快照哈希校验失败");
        }
        return DecisionSnapshotCanonicalizer.canonicalize(snapshot);
    }

    private Object featureValue(RiskDecisionFeature feature) {
        return switch (feature.getDataType()) {
            case "NUMBER" -> feature.getValueNumber();
            case "BOOLEAN" -> "Y".equals(feature.getValueBool());
            case "DATETIME" -> feature.getValueTime();
            case "JSON" -> feature.getValueString() == null ? null
                : jsonMapper.readValue(feature.getValueString(), Object.class);
            case "STRING" -> feature.getValueString();
            default -> throw new ServiceException("未知历史变量类型: " + feature.getDataType());
        };
    }

    private RiskAssessment replayAssessment(DecisionEvidence evidence, RiskDecision decision,
                                            CompiledStrategy strategy, Map<String, Object> snapshot,
                                            List<String> replayedNodes, ReplayedModels replayedModels,
                                            List<String> differences) {
        DecisionVersion version = new DecisionVersion(decision.getStrategyVersion(), decision.getReleaseId(),
            decision.getVariableSetVersion(), decision.getOfflineDataVersion(), decision.getEngineVersion(),
            decision.getRuleArtifactHash());
        StrategyAssessmentEvaluator.AssessmentBuilder assessment = assessmentEvaluator.builder();
        int modelIndex = 0;
        for (String nodeId : replayedNodes) {
            StrategyNode node = strategy.node(nodeId);
            switch (node.nodeType()) {
                case "RULE_SET", "DECISION_TABLE" -> assessmentEvaluator.evaluateRules(node, snapshot, version, assessment);
                case "LIST" -> assessmentEvaluator.applyExistingHits(originalListHits(evidence, decision, nodeId), assessment);
                case "MODEL", "SCORECARD" -> {
                    ModelExecutionResult model = modelIndex < replayedModels.executions().size()
                        ? replayedModels.executions().get(modelIndex) : null;
                    modelIndex++;
                    if (model != null) {
                        assessmentEvaluator.applyModel(node, model, assessment);
                    } else {
                        String onFailure = Objects.toString(node.configuration().get("onFailure"), "FAIL");
                        if ("MANUAL".equals(onFailure) || "WAITING_DATA".equals(onFailure)) {
                            assessmentEvaluator.degrade(assessment, onFailure, "MODEL_INVOCATION_FAILED");
                        } else {
                            differences.add("MODEL_RESULT_UNAVAILABLE: node=" + nodeId);
                        }
                    }
                }
                case "LIMIT", "PRICING" -> assessmentEvaluator.applyAmountOrPricing(node, snapshot, assessment);
                default -> throw new ServiceException("回放不支持的策略节点类型: " + node.nodeType());
            }
        }
        return assessmentEvaluator.complete(assessment);
    }

    private List<com.folypay.risk.domain.RiskDecisionRuleHit> originalListHits(DecisionEvidence evidence,
                                                                               RiskDecision decision,
                                                                               String nodeId) {
        List<Long> nodeRecordIds = evidence.nodes().stream()
            .filter(node -> Objects.equals(node.getAttemptNo(), decision.getAttemptNo()))
            .filter(node -> Objects.equals(node.getNodeId(), nodeId))
            .map(com.folypay.risk.domain.RiskDecisionNode::getNodeRecordId).toList();
        return evidence.ruleHits().stream()
            .filter(hit -> Objects.equals(hit.getAttemptNo(), decision.getAttemptNo()))
            .filter(hit -> nodeRecordIds.contains(hit.getNodeRecordId())
                || (nodeRecordIds.isEmpty() && "RISK_LIST".equals(hit.getRuleSetCode())))
            .toList();
    }

    private void compareDecision(RiskDecision decision, String originalMachineResult,
                                 RiskAssessment replayed, List<String> differences) {
        if (!Objects.equals(originalMachineResult, replayed.outcome().name())) {
            differences.add("DECISION_RESULT_DIFFERENT: original=" + originalMachineResult
                + ", replayed=" + replayed.outcome().name());
        }
        if (decimalDifferent(decision.getRiskScore(), replayed.riskScore())) {
            differences.add("RISK_SCORE_DIFFERENT: original=" + decision.getRiskScore()
                + ", replayed=" + replayed.riskScore());
        }
        if (!Objects.equals(decision.getRiskLevel(), replayed.riskGrade())) {
            differences.add("RISK_LEVEL_DIFFERENT: original=" + decision.getRiskLevel()
                + ", replayed=" + replayed.riskGrade());
        }
    }

    private ReplayedModels replayModels(DecisionEvidence evidence, List<String> globalDifferences) {
        List<ModelReplayResultVo> results = new ArrayList<>();
        List<ModelExecutionResult> executions = new ArrayList<>();
        for (RiskDecisionModel original : evidence.models().stream()
            .filter(model -> Objects.equals(model.getAttemptNo(), evidence.decision().getAttemptNo())).toList()) {
            List<String> differences = new ArrayList<>();
            BigDecimal replayedScore = null;
            String replayedLevel = null;
            ModelExecutionResult execution = null;
            try {
                HistoricalModelArtifact artifact = artifactStore.loadModel(original);
                if (!SUPPORTED_ENGINE_VERSION.equals(artifact.engineVersion())
                    || !Objects.equals(original.getEngineVersion(), artifact.engineVersion())) {
                    throw new ServiceException("历史模型引擎版本不受支持: " + artifact.engineVersion());
                }
                String input = payloadStorage.load(StringUtils.isBlank(original.getInputUri()) ? "DB" : "OSS",
                    original.getInputUri(), original.getInputSummary(), original.getInputHash());
                Map<String, Object> inputs = jsonMapper.readValue(input, new TypeReference<>() {
                });
                ModelMetadata metadata = new ModelMetadata(original.getModelCode(), artifact.modelType(),
                    original.getModelVersion(), artifact.variableSetCode(), artifact.variableSetVersion(),
                    original.getArtifactHash(), artifact.approved());
                ModelExecutor executor = modelExecutors.stream()
                    .filter(candidate -> candidate.supportedModelType().equalsIgnoreCase(artifact.modelType()))
                    .findFirst().orElseThrow(() -> new ServiceException("历史模型类型无可用执行器: " + artifact.modelType()));
                ModelExecutionResult replayed = executor.execute(new ModelExecutionRequest(metadata,
                    artifact.artifactContent(), inputs));
                execution = replayed;
                replayedScore = replayed.score();
                replayedLevel = replayed.grade();
                if (decimalDifferent(original.getScore(), replayedScore)) {
                    differences.add("SCORE_DIFFERENT: original=" + original.getScore() + ", replayed=" + replayedScore);
                }
                if (!Objects.equals(original.getRiskLevel(), replayedLevel)) {
                    differences.add("RISK_LEVEL_DIFFERENT: original=" + original.getRiskLevel()
                        + ", replayed=" + replayedLevel);
                }
            } catch (RuntimeException exception) {
                differences.add("MODEL_EXECUTION_ERROR: " + safeMessage(exception));
            }
            if (!differences.isEmpty()) {
                globalDifferences.add("MODEL_" + original.getModelCode() + "_DIFFERENT: " + differences);
            }
            executions.add(execution);
            results.add(new ModelReplayResultVo(original.getModelCode(), original.getModelVersion(),
                original.getArtifactHash(), original.getScore(), replayedScore, original.getRiskLevel(),
                replayedLevel, differences.isEmpty(), differences));
        }
        return new ReplayedModels(List.copyOf(results), executions.stream().toList());
    }

    private record ReplayedModels(List<ModelReplayResultVo> reports, List<ModelExecutionResult> executions) {
    }

    private String originalMachineResult(DecisionEvidence evidence) {
        return evidence.reviewActions().stream().map(RiskReviewAction::getBeforeResult)
            .filter(StringUtils::isNotBlank).findFirst().orElse(evidence.decision().getRiskResult());
    }

    private boolean decimalDifferent(BigDecimal first, BigDecimal second) {
        return first == null ? second != null : second == null || first.compareTo(second) != 0;
    }

    private String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return StringUtils.isBlank(message) ? exception.getClass().getSimpleName() : message;
    }
}
