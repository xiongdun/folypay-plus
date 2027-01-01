package com.folypay.risk.core.strategy;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.core.model.ModelExecutionRequest;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.model.ModelExecutor;
import com.folypay.risk.core.model.OnlineModelArtifact;
import com.folypay.risk.service.IRiskModelVersionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 使用历史固定变量真实执行候选版本并比较结论、评分、建议值、原因码和命中规则。
 */
@Component
public class StrategyRegressionService {

    private final StrategyExecutor executor = new StrategyExecutor();
    private final StrategyAssessmentEvaluator evaluator;
    private final IRiskModelVersionService modelVersionService;
    private final List<ModelExecutor> modelExecutors;

    public StrategyRegressionService() {
        this(JsonMapper.builder().build());
    }

    public StrategyRegressionService(JsonMapper jsonMapper) {
        this(jsonMapper, null, List.of());
    }

    @Autowired
    public StrategyRegressionService(JsonMapper jsonMapper, IRiskModelVersionService modelVersionService,
                                     List<ModelExecutor> modelExecutors) {
        this.evaluator = new StrategyAssessmentEvaluator(new StrategyDefinitionCodec(jsonMapper), jsonMapper);
        this.modelVersionService = modelVersionService;
        this.modelExecutors = modelExecutors == null ? List.of() : List.copyOf(modelExecutors);
    }

    /**
     * 执行历史样本回归并应用差异率门禁。
     *
     * @param candidate             候选不可变策略
     * @param samples               已批准历史样本
     * @param allowedDifferenceRate 批准的最大差异率(0至1)
     * @return 包含逐项差异的报告
     */
    public StrategyRegressionReport regress(CompiledStrategy candidate, List<StrategyRegressionSample> samples,
                                            BigDecimal allowedDifferenceRate) {
        validate(candidate, samples, allowedDifferenceRate);
        List<StrategyRegressionDifference> differences = new ArrayList<>();
        for (StrategyRegressionSample sample : samples) {
            StrategyExecutionSnapshot actual = execute(candidate, sample.variables());
            if (sample.hasRealExpectedResult()) {
                StrategyRegressionDifference difference = compare(sample, sample.expectedSnapshot(), actual);
                if (!difference.diffFields().isEmpty()) {
                    differences.add(difference);
                }
            } else {
                List<String> actualNodes = execute(candidate, sample.variables()).executedNodeIds();
                if (!actualNodes.equals(sample.expectedNodeIds())) {
                    differences.add(new StrategyRegressionDifference(sample.sampleId(), sample.expectedNodeIds(),
                        actualNodes));
                }
            }
        }
        return report(samples.size(), differences, allowedDifferenceRate);
    }

    /** 同时真实执行旧版本与新版本并比较输出快照。 */
    public StrategyRegressionReport regress(CompiledStrategy candidate, CompiledStrategy baseline,
                                            List<StrategyRegressionSample> samples,
                                            BigDecimal allowedDifferenceRate) {
        if (baseline == null) {
            throw new StrategyValidationException("回归基线策略不能为空");
        }
        validate(candidate, samples, allowedDifferenceRate);
        List<StrategyRegressionDifference> differences = new ArrayList<>();
        for (StrategyRegressionSample sample : samples) {
            StrategyExecutionSnapshot expected = execute(baseline, sample.variables());
            StrategyExecutionSnapshot actual = execute(candidate, sample.variables());
            StrategyRegressionDifference difference = compare(sample.sampleId(), expected, actual);
            if (!difference.diffFields().isEmpty()) {
                differences.add(difference);
            }
        }
        return report(samples.size(), differences, allowedDifferenceRate);
    }

    /** 真实执行一个不可变策略制品，产出可比较结果快照。 */
    public StrategyExecutionSnapshot execute(CompiledStrategy strategy, Map<String, Object> variables) {
        if (strategy == null) {
            throw new StrategyValidationException("回归执行策略不能为空");
        }
        Map<String, Object> context = variables == null ? Map.of() : variables;
        StrategyAssessmentEvaluator.AssessmentBuilder builder = evaluator.builder();
        Set<String> hitRules = new LinkedHashSet<>();
        List<String> executed = new ArrayList<>();
        List<StageAssessment> stageAssessments = new ArrayList<>();
        List<String> skippedNodeIds = new ArrayList<>();
        if (strategy.staged()) {
            Map<String, StageAssessment> completedStages = new LinkedHashMap<>();
            for (int index = 0; index < strategy.stages().size(); index++) {
                StrategyStage stage = strategy.stages().get(index);
                List<StrategyNode> stageNodes = strategy.nodes().stream()
                    .filter(node -> stage.code().equals(node.stage())).toList();
                if (stage.hasGate()) {
                    StageAssessment prior = completedStages.get(stage.gateFromStage());
                    String actualVerdict = prior == null ? null : prior.verdict();
                    if (actualVerdict == null || !stage.allowedVerdicts().contains(actualVerdict)) {
                        List<String> stageSkipped = new ArrayList<>();
                        List<Map<String, Object>> blocked = new ArrayList<>();
                        for (StrategyNode node : stageNodes) {
                            stageSkipped.add(node.nodeId());
                            Map<String, Object> detail = new LinkedHashMap<>();
                            detail.put("nodeId", node.nodeId());
                            detail.put("stage", stage.code());
                            detail.put("gateFromStage", stage.gateFromStage());
                            detail.put("actualVerdict", actualVerdict);
                            detail.put("allowedVerdicts", stage.allowedVerdicts());
                            blocked.add(detail);
                        }
                        skippedNodeIds.addAll(stageSkipped);
                        StageAssessment skippedStage = new StageAssessment(stage.code(), "SKIPPED",
                            List.of("STAGE_GATE_BLOCKED"), null, null, List.of(), stageSkipped, blocked);
                        stageAssessments.add(skippedStage);
                        completedStages.put(stage.code(), skippedStage);
                        continue;
                    }
                }
                List<String> stageExecuted = executor.executeStage(strategy, stage, index == 0, context);
                executed.addAll(stageExecuted);
                StrategyAssessmentEvaluator.AssessmentBuilder stageBuilder =
                    evaluator.stageBuilder(builder, stage.code());
                evaluateNodes(strategy, stageExecuted, context, stageBuilder, hitRules);
                StageAssessment completed = evaluator.completeStage(stageBuilder, stageExecuted, List.of(), List.of());
                stageAssessments.add(completed);
                completedStages.put(stage.code(), completed);
            }
        } else {
            List<String> executedNodes = executor.execute(strategy, context);
            executed.addAll(executedNodes);
            evaluateNodes(strategy, executedNodes, context, builder, hitRules);
        }
        var assessment = evaluator.complete(builder);
        List<String> dispositions = assessment.dispositions().stream()
            .map(com.folypay.risk.api.domain.RemoteRiskDisposition::getCode).toList();
        var suggestion = assessment.suggestion();
        return new StrategyExecutionSnapshot(assessment.outcome().name(), assessment.riskScore(),
            assessment.fraudScore(), assessment.riskGrade(),
            suggestion == null ? assessment.suggestAmount() : suggestion.getAmount(),
            suggestion == null ? assessment.suggestRate() : suggestion.getRate(),
            suggestion == null ? null : suggestion.getTerm(),
            suggestion == null ? null : suggestion.getDownPaymentRate(),
            suggestion == null ? null : suggestion.getDownPaymentAmount(),
            suggestion == null ? null : suggestion.getEarliestDisburseTime(),
            assessment.reasonCodes(), List.copyOf(hitRules), dispositions, executed, stageAssessments,
            skippedNodeIds);
    }

    private void evaluateNodes(CompiledStrategy strategy, List<String> nodeIds, Map<String, Object> variables,
                               StrategyAssessmentEvaluator.AssessmentBuilder builder, Set<String> hitRules) {
        for (String nodeId : nodeIds) {
            StrategyNode node = strategy.node(nodeId);
            if (node == null) {
                throw new StrategyValidationException("策略节点不存在: " + nodeId);
            }
            switch (node.nodeType()) {
                case "RULE_SET", "DECISION_TABLE" -> collectHits(
                    evaluator.evaluateRules(node, variables, regressionVersion(strategy), builder), hitRules);
                case "DECISION_TREE" -> collectHits(
                    evaluator.evaluateDecisionTree(node, variables, regressionVersion(strategy), builder), hitRules);
                case "LIMIT", "PRICING" -> {
                    if (hasAmountOrPricingConfig(node)) {
                        evaluator.applyAmountOrPricing(node, variables, builder);
                    }
                }
                case "MODEL", "SCORECARD" -> executeModel(node, variables, builder);
                // 名单结果由历史快照变量提供；回归时保留节点轨迹，不再次访问实时外部名单。
                case "LIST" -> {
                }
                case "SUB_STRATEGY" -> {
                    CompiledStrategy sub = strategy.subStrategy(nodeId);
                    if (sub == null) {
                        throw new StrategyValidationException("回归子策略未固定编译版本: " + nodeId);
                    }
                    evaluateNodes(sub, executor.execute(sub, variables), variables, builder, hitRules);
                }
                default -> throw new StrategyValidationException("策略回归不支持外部依赖节点类型: "
                    + node.nodeType() + " @" + nodeId);
            }
        }
    }

    private void executeModel(StrategyNode node, Map<String, Object> variables,
                              StrategyAssessmentEvaluator.AssessmentBuilder builder) {
        Object configuredVersionId = node.configuration().get("modelVersionId");
        if (configuredVersionId == null || configuredVersionId.toString().isBlank()) {
            throw new StrategyValidationException("策略回归模型节点缺少固定模型版本ID: " + node.nodeId());
        }
        if (modelVersionService == null || modelExecutors.isEmpty()) {
            throw new StrategyValidationException("策略回归缺少模型加载或执行器，无法执行模型节点: " + node.nodeId());
        }
        try {
            Long modelVersionId = Long.valueOf(configuredVersionId.toString());
            OnlineModelArtifact artifact = modelVersionService.loadOnline(modelVersionId);
            ModelExecutor modelExecutor = modelExecutors.stream()
                .filter(candidate -> candidate.supports(artifact.metadata().modelType()))
                .findFirst()
                .orElseThrow(() -> new StrategyValidationException("策略回归缺少模型类型执行器: "
                    + artifact.metadata().modelType()));
            ModelExecutionResult result = modelExecutor.execute(new ModelExecutionRequest(artifact.metadata(),
                artifact.artifactContent(), modelInputs(node, variables)));
            evaluator.applyModel(node, result, builder);
        } catch (StrategyValidationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            String degradePath;
            try {
                degradePath = StrategyDegradePolicy.nodePath(node.configuration());
            } catch (RuntimeException invalid) {
                throw new StrategyValidationException(invalid.getMessage(), invalid);
            }
            if (degradePath == null || StrategyDegradePolicy.FAIL.equals(degradePath)) {
                throw new StrategyValidationException("策略回归模型节点执行失败: " + node.nodeId()
                    + " -> " + exception.getMessage(), exception);
            }
            if (!StrategyDegradePolicy.MANUAL.equals(degradePath)
                && !StrategyDegradePolicy.WAITING_DATA.equals(degradePath)) {
                throw new StrategyValidationException("模型节点降级路径仅批准FAIL、MANUAL或WAITING_DATA: "
                    + node.nodeId(), exception);
            }
            evaluator.degrade(builder, degradePath, "MODEL_REGRESSION_FAILED");
        }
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
            throw new StrategyValidationException("模型节点inputVariables必须为数组: " + node.nodeId());
        }
        Map<String, Object> inputs = new LinkedHashMap<>();
        for (Object code : list) {
            inputs.put(code.toString(), variables.get(code.toString()));
        }
        return inputs;
    }

    private boolean hasAmountOrPricingConfig(StrategyNode node) {
        Map<String, Object> config = node.configuration();
        if ("LIMIT".equals(node.nodeType())) {
            return config.get("amount") != null || config.get("limit") != null
                || config.get("amountVariable") != null || config.get("limitVariable") != null;
        }
        return config.get("baseRate") != null || config.get("riskPremium") != null
            || config.get("baseRateVariable") != null || config.get("riskPremiumVariable") != null;
    }

    private com.folypay.risk.core.decision.DecisionVersion regressionVersion(CompiledStrategy strategy) {
        return new com.folypay.risk.core.decision.DecisionVersion(strategy.version(), null, null,
            "REGRESSION", "REGRESSION", strategy.artifactHash());
    }

    private void collectHits(List<com.folypay.risk.domain.RiskDecisionRuleHit> hits, Set<String> hitRules) {
        hits.stream().filter(hit -> "Y".equals(hit.getHitFlag())).forEach(hit -> hitRules.add(hit.getRuleCode()));
    }

    private StrategyRegressionDifference compare(StrategyRegressionSample sample, StrategyExecutionSnapshot expected,
                                                 StrategyExecutionSnapshot actual) {
        StrategyRegressionDifference difference = compare(sample.sampleId(), expected, actual);
        return difference;
    }

    private StrategyRegressionDifference compare(String sampleId, StrategyExecutionSnapshot expected,
                                                 StrategyExecutionSnapshot actual) {
        List<String> fields = new ArrayList<>();
        if (!Objects.equals(expected.outcome(), actual.outcome())) {
            fields.add("OUTCOME");
        }
        if (!decimalEquals(expected.riskScore(), actual.riskScore())) {
            fields.add("RISK_SCORE");
        }
        if (!decimalEquals(expected.fraudScore(), actual.fraudScore())) {
            fields.add("FRAUD_SCORE");
        }
        if (!Objects.equals(expected.suggestAmount(), actual.suggestAmount())
            && (expected.suggestAmount() == null || actual.suggestAmount() == null
                || expected.suggestAmount().compareTo(actual.suggestAmount()) != 0)) {
            fields.add("SUGGEST_AMOUNT");
        }
        if (!decimalEquals(expected.suggestRate(), actual.suggestRate())) {
            fields.add("SUGGEST_RATE");
        }
        if (!Objects.equals(expected.suggestTerm(), actual.suggestTerm())) {
            fields.add("SUGGEST_TERM");
        }
        if (!decimalEquals(expected.downPaymentRate(), actual.downPaymentRate())) {
            fields.add("DOWN_PAYMENT_RATE");
        }
        if (!decimalEquals(expected.downPaymentAmount(), actual.downPaymentAmount())) {
            fields.add("DOWN_PAYMENT_AMOUNT");
        }
        if (!Objects.equals(expected.reasonCodes(), actual.reasonCodes())) {
            fields.add("REASON_CODES");
        }
        if (!Objects.equals(expected.hitRules(), actual.hitRules())) {
            fields.add("HIT_RULES");
        }
        if (!Objects.equals(expected.dispositions(), actual.dispositions())) {
            fields.add("DISPOSITIONS");
        }
        if (!Objects.equals(expected.skippedNodeIds(), actual.skippedNodeIds())) {
            fields.add("SKIPPED_NODES");
        }
        if (!expected.stages().isEmpty() && !Objects.equals(expected.stages(), actual.stages())) {
            fields.add("STAGES");
        }
        if (fields.isEmpty()) {
            return new StrategyRegressionDifference(sampleId, expected.executedNodeIds(), actual.executedNodeIds(),
                List.of(), expected.outcome(), actual.outcome(), expected.riskScore(), actual.riskScore(),
                expected.suggestAmount(), actual.suggestAmount(), expected.suggestRate(), actual.suggestRate(),
                expected.suggestTerm(), actual.suggestTerm(), expected.reasonCodes(), actual.reasonCodes(),
                expected.hitRules(), actual.hitRules(), expected.skippedNodeIds(), actual.skippedNodeIds(),
                expected.stages(), actual.stages());
        }
        return new StrategyRegressionDifference(sampleId, expected.executedNodeIds(), actual.executedNodeIds(),
            fields, expected.outcome(), actual.outcome(), expected.riskScore(), actual.riskScore(),
            expected.suggestAmount(), actual.suggestAmount(), expected.suggestRate(), actual.suggestRate(),
            expected.suggestTerm(), actual.suggestTerm(), expected.reasonCodes(), actual.reasonCodes(),
            expected.hitRules(), actual.hitRules(), expected.skippedNodeIds(), actual.skippedNodeIds(),
            expected.stages(), actual.stages());
    }

    private boolean decimalEquals(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return left == right;
        }
        return left.compareTo(right) == 0;
    }

    private void validate(CompiledStrategy candidate, List<StrategyRegressionSample> samples,
                          BigDecimal allowedDifferenceRate) {
        if (candidate == null) {
            throw new StrategyValidationException("回归候选策略不能为空");
        }
        if (samples == null || samples.isEmpty()) {
            throw new StrategyValidationException("历史回归样本不能为空");
        }
        if (allowedDifferenceRate == null || allowedDifferenceRate.signum() < 0
            || allowedDifferenceRate.compareTo(BigDecimal.ONE) > 0) {
            throw new StrategyValidationException("允许差异率必须在0至1之间");
        }
        for (StrategyRegressionSample sample : samples) {
            if (sample == null || sample.sampleId() == null || sample.sampleId().isBlank()
                || sample.variables() == null || sample.expectedNodeIds() == null) {
                throw new StrategyValidationException("历史回归样本必须包含标识、固定变量和原执行结果");
            }
        }
    }

    private StrategyRegressionReport report(int sampleCount, List<StrategyRegressionDifference> differences,
                                            BigDecimal allowedDifferenceRate) {
        BigDecimal differenceRate = BigDecimal.valueOf(differences.size())
            .divide(BigDecimal.valueOf(sampleCount), 6, RoundingMode.HALF_UP);
        return new StrategyRegressionReport(sampleCount, differences.size(), differenceRate,
            allowedDifferenceRate, differenceRate.compareTo(allowedDifferenceRate) <= 0, differences);
    }
}
