package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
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
import com.folypay.risk.core.strategy.StrategyStage;
import com.folypay.risk.core.strategy.StageAssessment;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.RiskDecisionFeature;
import com.folypay.risk.domain.RiskDecisionModel;
import com.folypay.risk.domain.RiskReviewAction;
import com.folypay.risk.domain.vo.DecisionReplayReportVo;
import com.folypay.risk.domain.vo.ModelReplayResultVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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

    /** 候选模型回放参数；为空时沿用历史模型制品。 */
    public record CandidateModelReplay(String modelCode, String modelVersion, String modelType,
                                       String configJson, String engineVersion) {
    }

    /** 执行回放并返回完整一致/差异报告。 */
    public DecisionReplayReportVo replay(Long decisionId) {
        return replayInternal(decisionId, null, null);
    }

    /** 使用候选策略定义或候选模型在隔离环境下重放历史申请，不调用当前外部数据与生产写路径。 */
    public DecisionReplayReportVo replayCandidate(Long decisionId, String candidateStrategyVersion,
                                                  String candidateDefinitionJson, CandidateModelReplay candidateModel) {
        return replayInternal(decisionId, new CandidateStrategy(candidateStrategyVersion, candidateDefinitionJson),
            candidateModel);
    }

    private record CandidateStrategy(String version, String definitionJson) {
    }

    private DecisionReplayReportVo replayInternal(Long decisionId, CandidateStrategy candidateStrategy,
                                                  CandidateModelReplay candidateModel) {
        DecisionEvidence evidence = evidenceQueryService.getReplayEvidence(decisionId);
        if (evidence == null) {
            throw new ServiceException("决策在线或归档证据不存在: " + decisionId);
        }
        RiskDecision decision = evidence.decision();
        String originalMachineResult = originalMachineResult(evidence);
        try {
            Map<String, Object> snapshot = loadOriginalSnapshot(evidence);
            String strategyVersion;
            String strategyArtifactHash;
            CompiledStrategy strategy;
            if (candidateStrategy != null) {
                if (StringUtils.isBlank(candidateStrategy.definitionJson())) {
                    throw new ServiceException("候选策略定义不能为空");
                }
                strategy = strategyCompiler.compile(strategyCodec.parse(candidateStrategy.definitionJson()));
                strategyVersion = StringUtils.isBlank(candidateStrategy.version())
                    ? strategy.version() : candidateStrategy.version();
                strategyArtifactHash = strategy.artifactHash();
            } else {
                HistoricalStrategyArtifact historical = artifactStore.loadStrategy(decision);
                if (!SUPPORTED_ENGINE_VERSION.equals(historical.engineVersion())
                    || !Objects.equals(decision.getEngineVersion(), historical.engineVersion())) {
                    throw new ServiceException("历史策略引擎版本不受当前回放器支持: " + historical.engineVersion());
                }
                strategy = strategyCompiler.compile(strategyCodec.parse(historical.content()));
                if (!Objects.equals(strategy.version(), decision.getStrategyVersion())
                    || !strategy.artifactHash().equalsIgnoreCase(decision.getRuleArtifactHash())) {
                    throw new ServiceException("历史策略制品哈希或版本校验失败，已停止回放: expected="
                        + decision.getStrategyVersion() + "/" + decision.getRuleArtifactHash()
                        + ", actual=" + strategy.version() + "/" + strategy.artifactHash());
                }
                strategyVersion = decision.getStrategyVersion();
                strategyArtifactHash = decision.getRuleArtifactHash();
            }
            List<String> originalNodes = evidence.nodes().stream()
                .filter(node -> Objects.equals(node.getAttemptNo(), decision.getAttemptNo()))
                .filter(node -> !"TECHNICAL".equals(node.getNodeType()))
                .filter(node -> !"SKIPPED".equals(node.getNodeStatus()))
                .map(node -> node.getNodeId()).toList();
            List<String> originalSkippedNodes = evidence.nodes().stream()
                .filter(node -> Objects.equals(node.getAttemptNo(), decision.getAttemptNo()))
                .filter(node -> !"TECHNICAL".equals(node.getNodeType()))
                .filter(node -> "SKIPPED".equals(node.getNodeStatus()))
                .map(node -> node.getNodeId()).distinct().toList();
            List<String> differences = new ArrayList<>();
            ReplayedModels replayedModels = replayModels(evidence, differences, candidateModel);
            PreparedReplay replayed = replayAssessment(evidence, decision, strategy, snapshot, originalNodes,
                replayedModels, differences);
            compareDecision(decision, originalMachineResult, replayed, differences);
            if (!Objects.equals(originalSkippedNodes, replayed.skippedNodeIds())) {
                differences.add("SKIPPED_NODES_DIFFERENT: original=" + originalSkippedNodes
                    + ", replayed=" + replayed.skippedNodeIds());
            }
            List<Map<String, Object>> originalStages = originalStages(decision);
            List<Map<String, Object>> replayedStageMaps = replayed.stages().stream()
                .map(StageAssessment::toMap).toList();
            if (!originalStages.isEmpty() && !originalStages.equals(replayedStageMaps)) {
                differences.add("STAGE_VERDICTS_DIFFERENT: original=" + jsonMapper.writeValueAsString(originalStages)
                    + ", replayed=" + jsonMapper.writeValueAsString(replayedStageMaps));
            }
            if (!Objects.equals(strategyVersion, decision.getStrategyVersion())) {
                differences.add("STRATEGY_VERSION_DIFFERENT: original=" + decision.getStrategyVersion()
                    + ", replayed=" + strategyVersion);
            }
            List<ModelReplayResultVo> models = replayedModels.reports();
            boolean consistent = differences.isEmpty();
            OriginalDisposition originalDisposition = originalDisposition(decision);
            return new DecisionReplayReportVo(decisionId, consistent ? "CONSISTENT" : "DIFFERENT", consistent,
                originalMachineResult, decision.getRiskResult(), replayed.assessment().outcome().name(),
                decision.getRiskScore(), replayed.assessment().riskScore(), strategyVersion,
                strategyArtifactHash, replayed.replayedNodeIds(), models, differences,
                originalDisposition.dispositions(), replayed.assessment().dispositions(),
                originalDisposition.suggestion(), replayed.assessment().suggestion(),
                replayed.originalDegradeCode(), replayed.replayedDegradeCode(),
                originalReasonCodes(decision), replayed.assessment().reasonCodes(),
                replayedStageMaps, replayed.skippedNodeIds());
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

    private PreparedReplay replayAssessment(DecisionEvidence evidence, RiskDecision decision,
                                            CompiledStrategy strategy, Map<String, Object> snapshot,
                                            List<String> originalNodes, ReplayedModels replayedModels,
                                            List<String> differences) {
        DecisionVersion version = new DecisionVersion(strategy.version(), decision.getReleaseId(),
            decision.getVariableSetVersion(), decision.getOfflineDataVersion(), decision.getEngineVersion(),
            strategy.artifactHash());
        StrategyAssessmentEvaluator.AssessmentBuilder assessment = assessmentEvaluator.builder();
        String originalDegrade = originalDegradeCode(evidence, decision);
        String[] replayedDegrade = {originalDegrade};
        ModelCursor cursor = new ModelCursor(replayedModels.executions());
        List<String> replayedNodes = new ArrayList<>();
        List<StageAssessment> replayedStages = new ArrayList<>();
        List<String> replayedSkippedNodeIds = new ArrayList<>();
        if (strategy.staged()) {
            Map<String, StageAssessment> completedStages = new LinkedHashMap<>();
            for (int index = 0; index < strategy.stages().size(); index++) {
                StrategyStage stage = strategy.stages().get(index);
                if (stage.hasGate()) {
                    StageAssessment prior = completedStages.get(stage.gateFromStage());
                    String actualVerdict = prior == null ? null : prior.verdict();
                    if (actualVerdict == null || !stage.allowedVerdicts().contains(actualVerdict)) {
                        List<String> stageSkipped = new ArrayList<>();
                        List<Map<String, Object>> blocked = new ArrayList<>();
                        for (StrategyNode node : strategy.nodes().stream()
                            .filter(item -> stage.code().equals(item.stage())).toList()) {
                            stageSkipped.add(node.nodeId());
                            Map<String, Object> detail = new LinkedHashMap<>();
                            detail.put("nodeId", node.nodeId());
                            detail.put("stage", stage.code());
                            detail.put("gateFromStage", stage.gateFromStage());
                            detail.put("actualVerdict", actualVerdict);
                            detail.put("allowedVerdicts", stage.allowedVerdicts());
                            blocked.add(detail);
                        }
                        replayedSkippedNodeIds.addAll(stageSkipped);
                        StageAssessment skippedStage = new StageAssessment(stage.code(), "SKIPPED",
                            List.of("STAGE_GATE_BLOCKED"), null, null, List.of(), stageSkipped, blocked);
                        replayedStages.add(skippedStage);
                        completedStages.put(stage.code(), skippedStage);
                        continue;
                    }
                }
                List<String> stageExecuted = strategyExecutor.executeStage(strategy, stage, index == 0, snapshot);
                StrategyAssessmentEvaluator.AssessmentBuilder stageAssessment =
                    assessmentEvaluator.stageBuilder(assessment, stage.code());
                replayNodes(evidence, decision, strategy, stageExecuted, snapshot, version, stageAssessment,
                    replayedNodes, differences, cursor, replayedDegrade, "", 0);
                StageAssessment completed = assessmentEvaluator.completeStage(stageAssessment, stageExecuted,
                    List.of(), List.of());
                replayedStages.add(completed);
                completedStages.put(stage.code(), completed);
            }
        } else {
            List<String> executed = strategyExecutor.execute(strategy, snapshot);
            replayNodes(evidence, decision, strategy, executed, snapshot, version, assessment, replayedNodes,
                differences, cursor, replayedDegrade, "", 0);
        }
        if (!originalNodes.equals(replayedNodes)) {
            differences.add("STRATEGY_NODES_DIFFERENT: original=" + originalNodes + ", replayed=" + replayedNodes);
        }
        return new PreparedReplay(assessmentEvaluator.complete(assessment), List.copyOf(replayedNodes),
            originalDegrade, replayedDegrade[0], List.copyOf(replayedStages), List.copyOf(replayedSkippedNodeIds));
    }

    private void replayNodes(DecisionEvidence evidence, RiskDecision decision, CompiledStrategy strategy,
                             List<String> executed, Map<String, Object> snapshot, DecisionVersion version,
                             StrategyAssessmentEvaluator.AssessmentBuilder assessment, List<String> replayedNodes,
                             List<String> differences, ModelCursor cursor, String[] replayedDegrade,
                             String prefix, int depth) {
        if (depth > 6) {
            throw new ServiceException("回放子策略嵌套超过最大深度");
        }
        for (String nodeId : executed) {
            StrategyNode node = strategy.node(nodeId);
            if (node == null) {
                throw new ServiceException("回放执行结果引用了策略制品之外的节点: " + nodeId);
            }
            String evidenceNodeId = prefix + nodeId;
            replayedNodes.add(evidenceNodeId);
            switch (node.nodeType()) {
                case "RULE_SET", "DECISION_TABLE" ->
                    assessmentEvaluator.evaluateRules(node, snapshot, version, assessment);
                case "DECISION_TREE" ->
                    assessmentEvaluator.evaluateDecisionTree(node, snapshot, version, assessment);
                case "LIST" -> assessmentEvaluator.applyExistingHits(
                    originalListHits(evidence, decision, evidenceNodeId), assessment);
                case "MODEL", "SCORECARD" -> {
                    ModelExecutionResult model = cursor.next();
                    if (model != null) {
                        assessmentEvaluator.applyModel(node, model, assessment);
                    } else {
                        String onFailure = Objects.toString(node.configuration().get("onFailure"),
                            Objects.toString(node.configuration().get("degradePath"), "FAIL"));
                        if ("MANUAL".equals(onFailure) || "WAITING_DATA".equals(onFailure)) {
                            assessmentEvaluator.degrade(assessment, onFailure, "MODEL_INVOCATION_FAILED");
                            replayedDegrade[0] = "MODEL_INVOCATION_FAILED";
                        } else {
                            differences.add("MODEL_RESULT_UNAVAILABLE: node=" + nodeId);
                        }
                    }
                }
                case "LIMIT", "PRICING" -> assessmentEvaluator.applyAmountOrPricing(node, snapshot, assessment);
                case "SUB_STRATEGY" -> {
                    CompiledStrategy sub = strategy.subStrategy(nodeId);
                    if (sub == null) {
                        throw new ServiceException("回放缺少固定子策略版本: " + nodeId);
                    }
                    replayNodes(evidence, decision, sub, strategyExecutor.execute(sub, snapshot), snapshot, version,
                        assessment, replayedNodes, differences, cursor, replayedDegrade,
                        prefix + nodeId + "/", depth + 1);
                }
                default -> throw new ServiceException("回放不支持的策略节点类型: " + node.nodeType());
            }
        }
    }

    private String originalDegradeCode(DecisionEvidence evidence, RiskDecision decision) {
        if (StringUtils.isNotBlank(decision.getDegradeCode())) {
            return decision.getDegradeCode();
        }
        return evidence.nodes().stream()
            .filter(node -> Objects.equals(node.getAttemptNo(), decision.getAttemptNo()))
            .map(node -> node.getDegradeCode())
            .filter(StringUtils::isNotBlank).findFirst().orElse(null);
    }

    private List<Map<String, Object>> originalStages(RiskDecision decision) {
        if (StringUtils.isBlank(decision.getDispositionJson())) {
            return List.of();
        }
        try {
            StoredDisposition stored = jsonMapper.readValue(decision.getDispositionJson(), StoredDisposition.class);
            return stored.stages() == null ? List.of() : stored.stages();
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    private OriginalDisposition originalDisposition(RiskDecision decision) {
        if (StringUtils.isNotBlank(decision.getDispositionJson())) {
            try {
                StoredDisposition stored = jsonMapper.readValue(decision.getDispositionJson(), StoredDisposition.class);
                return new OriginalDisposition(stored.dispositions() == null ? List.of() : stored.dispositions(),
                    stored.suggestion());
            } catch (RuntimeException ignored) {
                // 非结构化历史处置按空处置对比，避免回放中断
            }
        }
        RemoteRiskSuggestion suggestion = null;
        if (decision.getSuggestAmount() != null || decision.getSuggestInterestRate() != null
            || decision.getSuggestTerm() != null || decision.getSuggestCatRate() != null
            || decision.getSuggestDownPaymentRate() != null || decision.getSuggestDownPaymentAmount() != null
            || decision.getEarliestDisburseTime() != null) {
            suggestion = new RemoteRiskSuggestion();
            suggestion.setAmount(decision.getSuggestAmount());
            suggestion.setRate(decision.getSuggestInterestRate());
            suggestion.setTerm(decision.getSuggestTerm());
            suggestion.setCatRate(decision.getSuggestCatRate());
            suggestion.setDownPaymentRate(decision.getSuggestDownPaymentRate());
            suggestion.setDownPaymentAmount(decision.getSuggestDownPaymentAmount());
            suggestion.setEarliestDisburseTime(decision.getEarliestDisburseTime());
            suggestion.setRiskGrade(decision.getRiskLevel());
            suggestion.setCurrency(decision.getCurrency());
        }
        return new OriginalDisposition(List.of(), suggestion);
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
                                 PreparedReplay replayed, List<String> differences) {
        RiskAssessment assessment = replayed.assessment();
        if (!Objects.equals(originalMachineResult, assessment.outcome().name())) {
            differences.add("DECISION_RESULT_DIFFERENT: original=" + originalMachineResult
                + ", replayed=" + assessment.outcome().name());
        }
        if (decimalDifferent(decision.getRiskScore(), assessment.riskScore())) {
            differences.add("RISK_SCORE_DIFFERENT: original=" + decision.getRiskScore()
                + ", replayed=" + assessment.riskScore());
        }
        if (!Objects.equals(decision.getRiskLevel(), assessment.riskGrade())) {
            differences.add("RISK_LEVEL_DIFFERENT: original=" + decision.getRiskLevel()
                + ", replayed=" + assessment.riskGrade());
        }
        OriginalDisposition original = originalDisposition(decision);
        if (!jsonMapper.writeValueAsString(original.dispositions())
            .equals(jsonMapper.writeValueAsString(assessment.dispositions()))) {
            differences.add("DISPOSITION_DIFFERENT: original=" + jsonMapper.writeValueAsString(original.dispositions())
                + ", replayed=" + jsonMapper.writeValueAsString(assessment.dispositions()));
        }
        if (!suggestionEquals(original.suggestion(), assessment.suggestion())) {
            differences.add("SUGGESTION_DIFFERENT: original=" + jsonMapper.writeValueAsString(original.suggestion())
                + ", replayed=" + jsonMapper.writeValueAsString(assessment.suggestion()));
        }
        if (!Objects.equals(replayed.originalDegradeCode(), replayed.replayedDegradeCode())) {
            differences.add("DEGRADE_DIFFERENT: original=" + replayed.originalDegradeCode()
                + ", replayed=" + replayed.replayedDegradeCode());
        }
    }

    private boolean suggestionEquals(RemoteRiskSuggestion original, RemoteRiskSuggestion replayed) {
        RemoteRiskSuggestion left = original == null ? new RemoteRiskSuggestion() : original;
        RemoteRiskSuggestion right = replayed == null ? new RemoteRiskSuggestion() : replayed;
        return decimalEqual(left.getAmount(), right.getAmount())
            && decimalEqual(left.getRate(), right.getRate())
            && Objects.equals(left.getTerm(), right.getTerm())
            && decimalEqual(left.getCatRate(), right.getCatRate())
            && decimalEqual(left.getDownPaymentRate(), right.getDownPaymentRate())
            && decimalEqual(left.getDownPaymentAmount(), right.getDownPaymentAmount())
            && Objects.equals(left.getEarliestDisburseTime(), right.getEarliestDisburseTime());
    }

    private boolean decimalEqual(BigDecimal left, BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }

    private Map<String, Object> parseModelInputs(String input) {
        if (StringUtils.isBlank(input)) {
            throw new ServiceException("模型输入快照为空，无法确定性回放");
        }
        try {
            JsonNode root = jsonMapper.readTree(input);
            if (root == null || !root.isObject()) {
                throw new ServiceException("模型输入快照必须为JSON对象");
            }
            return jsonObject(root);
        } catch (ServiceException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ServiceException("模型输入快照JSON解析失败", exception);
        }
    }

    private Map<String, Object> jsonObject(JsonNode node) {
        Map<String, Object> result = new LinkedHashMap<>();
        node.properties().forEach(entry -> result.put(entry.getKey(), jsonValue(entry.getValue())));
        return result;
    }

    private Object jsonValue(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        if (node.isBoolean()) {
            return node.booleanValue();
        }
        if (node.isString()) {
            return node.asString();
        }
        if (node.isArray()) {
            List<Object> values = new ArrayList<>();
            node.forEach(item -> values.add(jsonValue(item)));
            return values;
        }
        if (node.isObject()) {
            return jsonObject(node);
        }
        return node.asString();
    }

    private ReplayedModels replayModels(DecisionEvidence evidence, List<String> globalDifferences,
                                        CandidateModelReplay candidateModel) {
        List<ModelReplayResultVo> results = new ArrayList<>();
        List<ModelExecutionResult> executions = new ArrayList<>();
        for (RiskDecisionModel original : evidence.models().stream()
            .filter(model -> Objects.equals(model.getAttemptNo(), evidence.decision().getAttemptNo())).toList()) {
            List<String> differences = new ArrayList<>();
            BigDecimal replayedScore = null;
            String replayedLevel = null;
            String replayedContributionsJson = null;
            ModelExecutionResult execution = null;
            String replayedModelVersion = original.getModelVersion();
            String replayedArtifactHash = original.getArtifactHash();
            try {
                HistoricalModelArtifact originalArtifact = artifactStore.loadModel(original);
                HistoricalModelArtifact artifact = originalArtifact;
                String metadataVersion = original.getModelVersion();
                String metadataHash = original.getArtifactHash();
                if (candidateModel != null
                    && (StringUtils.isBlank(candidateModel.modelCode())
                    || candidateModel.modelCode().equals(original.getModelCode()))) {
                    if (StringUtils.isBlank(candidateModel.configJson())) {
                        throw new ServiceException("候选模型制品内容不能为空: " + original.getModelCode());
                    }
                    String modelType = StringUtils.isBlank(candidateModel.modelType())
                        ? originalArtifact.modelType() : candidateModel.modelType();
                    String engine = StringUtils.isBlank(candidateModel.engineVersion())
                        ? originalArtifact.engineVersion() : candidateModel.engineVersion();
                    String version = StringUtils.isBlank(candidateModel.modelVersion())
                        ? original.getModelVersion() + "-CANDIDATE" : candidateModel.modelVersion();
                    artifact = new HistoricalModelArtifact(modelType, originalArtifact.variableSetCode(),
                        originalArtifact.variableSetVersion(), candidateModel.configJson(), engine, true);
                    metadataVersion = version;
                    metadataHash = EncryptUtils.encryptBySha256(candidateModel.configJson());
                    replayedModelVersion = version;
                    replayedArtifactHash = metadataHash;
                } else {
                    if (!SUPPORTED_ENGINE_VERSION.equals(originalArtifact.engineVersion())
                        || !Objects.equals(original.getEngineVersion(), originalArtifact.engineVersion())) {
                        throw new ServiceException("历史模型引擎版本不受支持: " + originalArtifact.engineVersion());
                    }
                }
                String input = payloadStorage.load(StringUtils.isBlank(original.getInputUri()) ? "DB" : "OSS",
                    original.getInputUri(), original.getInputSummary(), original.getInputHash());
                Map<String, Object> inputs = parseModelInputs(input);
                ModelMetadata metadata = new ModelMetadata(original.getModelCode(), artifact.modelType(),
                    metadataVersion, artifact.variableSetCode(), artifact.variableSetVersion(),
                    metadataHash, artifact.approved(), artifact.engineVersion());
                HistoricalModelArtifact selectedArtifact = artifact;
                ModelExecutor executor = modelExecutors.stream()
                    .filter(candidate -> candidate.supports(selectedArtifact.modelType()))
                    .findFirst().orElseThrow(() -> new ServiceException("历史模型类型无可用执行器: "
                        + selectedArtifact.modelType()));
                ModelExecutionResult replayed = executor.execute(new ModelExecutionRequest(metadata,
                    artifact.artifactContent(), inputs));
                execution = replayed;
                replayedScore = replayed.score();
                replayedLevel = replayed.grade();
                replayedContributionsJson = jsonMapper.writeValueAsString(replayed.contributions());
                if (StringUtils.isNotBlank(original.getContributionJson())
                    && !jsonMapper.readTree(original.getContributionJson()).equals(jsonMapper.readTree(
                        replayedContributionsJson))) {
                    differences.add("CONTRIBUTION_DIFFERENT: original=" + original.getContributionJson()
                        + ", replayed=" + replayedContributionsJson);
                }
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
            results.add(new ModelReplayResultVo(original.getModelCode(), replayedModelVersion,
                replayedArtifactHash, original.getScore(), replayedScore, original.getRiskLevel(),
                replayedLevel, differences.isEmpty(), differences, original.getContributionJson(),
                replayedContributionsJson));
        }
        return new ReplayedModels(List.copyOf(results), executions.stream().toList());
    }

    private record ReplayedModels(List<ModelReplayResultVo> reports, List<ModelExecutionResult> executions) {
    }

    private record PreparedReplay(RiskAssessment assessment, List<String> replayedNodeIds,
                                   String originalDegradeCode, String replayedDegradeCode,
                                   List<StageAssessment> stages, List<String> skippedNodeIds) {
    }

    private record OriginalDisposition(List<RemoteRiskDisposition> dispositions, RemoteRiskSuggestion suggestion) {
    }

    private record StoredDisposition(List<RemoteRiskDisposition> dispositions, RemoteRiskSuggestion suggestion,
                                     List<java.util.Map<String, Object>> stages) {
    }

    private static final class ModelCursor {
        private final List<ModelExecutionResult> executions;
        private int index;

        private ModelCursor(List<ModelExecutionResult> executions) {
            this.executions = executions;
        }

        private ModelExecutionResult next() {
            if (index >= executions.size()) {
                return null;
            }
            return executions.get(index++);
        }
    }

    private String originalMachineResult(DecisionEvidence evidence) {
        return evidence.reviewActions().stream().map(RiskReviewAction::getBeforeResult)
            .filter(StringUtils::isNotBlank).findFirst().orElse(evidence.decision().getRiskResult());
    }

    private boolean decimalDifferent(BigDecimal first, BigDecimal second) {
        return first == null ? second != null : second == null || first.compareTo(second) != 0;
    }

    private List<String> originalReasonCodes(RiskDecision decision) {
        if (StringUtils.isBlank(decision.getReasonCodes())) {
            return List.of();
        }
        try {
            List<String> codes = jsonMapper.readValue(decision.getReasonCodes(), new TypeReference<>() {
            });
            return codes == null ? List.of() : codes;
        } catch (RuntimeException exception) {
            return List.of(decision.getReasonCodes());
        }
    }

    private String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return StringUtils.isBlank(message) ? exception.getClass().getSimpleName() : message;
    }
}
