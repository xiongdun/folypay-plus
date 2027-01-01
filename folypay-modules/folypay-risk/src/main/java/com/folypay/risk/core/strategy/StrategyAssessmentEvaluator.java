package com.folypay.risk.core.strategy;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.api.domain.RemoteRiskDisposition;
import com.folypay.risk.api.domain.RemoteRiskSuggestion;
import com.folypay.risk.core.decision.DecisionOutcome;
import com.folypay.risk.core.decision.DecisionVersion;
import com.folypay.risk.core.decision.RiskAssessment;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.Condition;
import com.folypay.risk.core.rule.ConditionEvaluator;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.LogicalCondition;
import com.folypay.risk.core.rule.LogicalOperator;
import com.folypay.risk.core.rule.ValueType;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.enums.FinalFlag;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 在线与确定性回放共用的真实策略节点评估器，不包含固定评分或默认通过逻辑。
 */
@Component
public class StrategyAssessmentEvaluator {

    public static final String SKIP_MUTEX_GROUP = "MUTEX_GROUP_SKIPPED";
    public static final String SKIP_STOP_ON_HIT = "STOP_ON_HIT_SKIPPED";
    public static final String SKIP_HARD_STOP = "HARD_STOP_SKIPPED";
    public static final String SKIPPED_RESULT = "SKIPPED";

    private static final Set<String> DISPOSITION_CODES = Set.of(
        "STEP_UP", "MANUAL_REVIEW", "REDUCE_LIMIT", "APPROVE_LOW_AMOUNT", "SHORTEN_TERM", "DELAY",
        "REJECT", "GANG_DOWNGRADE", "DUNNING", "FREEZE", "OBSERVE");

    private final StrategyDefinitionCodec strategyCodec;
    private final JsonMapper jsonMapper;
    private final ConditionEvaluator conditionEvaluator = new ConditionEvaluator();

    public StrategyAssessmentEvaluator(StrategyDefinitionCodec strategyCodec, JsonMapper jsonMapper) {
        this.strategyCodec = strategyCodec;
        this.jsonMapper = jsonMapper;
    }

    /** 执行规则集或决策表，返回实际命中以及因互斥、命中即停或硬限制被跳过的规则证据。 */
    public List<RiskDecisionRuleHit> evaluateRules(StrategyNode node, Map<String, Object> variables,
                                                   DecisionVersion version, AssessmentBuilder assessment) {
        if ("DECISION_TABLE".equals(node.nodeType()) && isMatrixTable(node.configuration())) {
            return evaluateDecisionTableMatrix(node, variables, version, assessment);
        }
        List<RuleSpec> rules = new ArrayList<>();
        List<Map<String, Object>> configuredRules = rules(node.configuration());
        for (int index = 0; index < configuredRules.size(); index++) {
            Map<String, Object> rule = configuredRules.get(index);
            rules.add(ruleSpec(rule, node, index));
        }
        rules.sort(Comparator.comparingInt(RuleSpec::priority).reversed().thenComparingInt(RuleSpec::index));
        List<RiskDecisionRuleHit> hits = new ArrayList<>();
        Set<String> claimedMutexGroups = new LinkedHashSet<>();
        Map<String, String> mutexOwners = new LinkedHashMap<>();
        String stopReason = null;
        String stopByRule = null;
        for (RuleSpec spec : rules) {
            Map<String, Object> rule = spec.rule();
            if (stopReason != null) {
                hits.add(skippedHit(node, spec, version, stopReason, stopByRule));
                continue;
            }
            if (spec.mutexGroup() != null && claimedMutexGroups.contains(spec.mutexGroup())) {
                hits.add(skippedHit(node, spec, version, SKIP_MUTEX_GROUP, mutexOwners.get(spec.mutexGroup())));
                continue;
            }
            Condition condition = ruleCondition(node, rule);
            if (condition != null && !conditionEvaluator.evaluate(condition, variables)) {
                continue;
            }
            RiskDecisionRuleHit hit = applyRuleHit(node, spec, rule, variables, version, assessment);
            hits.add(hit);
            if (spec.mutexGroup() != null) {
                claimedMutexGroups.add(spec.mutexGroup());
                mutexOwners.putIfAbsent(spec.mutexGroup(), spec.ruleCode());
            }
            if (spec.hardStop()) {
                stopReason = SKIP_HARD_STOP;
                stopByRule = spec.ruleCode();
            } else if (spec.stopOnHit()) {
                stopReason = SKIP_STOP_ON_HIT;
                stopByRule = spec.ruleCode();
            }
        }
        return List.copyOf(hits);
    }

    /** 将决策表配置按列定义和行矩阵执行，支持通配条件、行优先级与默认行。 */
    public List<RiskDecisionRuleHit> evaluateDecisionTableMatrix(StrategyNode node, Map<String, Object> variables,
                                                                 DecisionVersion version, AssessmentBuilder assessment) {
        Map<String, Object> configuration = node.configuration();
        List<MatrixColumn> columns = matrixColumns(configuration);
        List<MatrixRow> rows = matrixRows(node, configuration, columns, variables);
        rows.sort(Comparator.comparingInt(MatrixRow::priority).reversed().thenComparingInt(MatrixRow::index));
        MatrixRow defaultRow = null;
        for (MatrixRow row : rows) {
            if (row.defaultRow()) {
                if (defaultRow != null) {
                    throw new ServiceException("决策表存在多个默认行: " + node.nodeId());
                }
                defaultRow = row;
                continue;
            }
            if (!row.matches(variables)) {
                continue;
            }
            RiskDecisionRuleHit hit = matrixHit(node, row, version, assessment, false, variables);
            return List.of(hit);
        }
        if (defaultRow != null) {
            return List.of(matrixHit(node, defaultRow, version, assessment, true, variables));
        }
        return List.of();
    }

    /** 将决策树按变量值沿唯一分支执行到叶子并应用叶子输出。 */
    public List<RiskDecisionRuleHit> evaluateDecisionTree(StrategyNode node, Map<String, Object> variables,
                                                          DecisionVersion version, AssessmentBuilder assessment) {
        Map<String, Object> configuration = node.configuration();
        Object root = configuration.containsKey("root") ? configuration.get("root")
            : configuration.containsKey("rootNodeId") ? configuration.get("rootNodeId")
            : configuration.containsKey("entry") ? configuration.get("entry") : configuration;
        if (root == null) {
            throw new ServiceException("决策树缺少根节点: " + node.nodeId());
        }
        List<String> path = new ArrayList<>();
        Map<String, Object> inputs = new LinkedHashMap<>();
        Object current = root;
        Set<String> visitedRefs = new LinkedHashSet<>();
        for (int depth = 0; depth < 64; depth++) {
            Object resolved = resolveTreeNode(node, configuration, current);
            if (resolved instanceof String reference) {
                if (!visitedRefs.add(reference)) {
                    throw new ServiceException("决策树存在循环分支: " + String.join(" -> ", path) + " -> " + reference);
                }
            }
            Map<String, Object> treeNode = objectMap(resolved, "决策树节点必须为对象: " + node.nodeId());
            String nodeKey = firstText(treeNode, "nodeId", "id", "name", "key");
            nodeKey = nodeKey == null ? "N" + (path.size() + 1) : nodeKey;
            path.add(nodeKey);
            if (isLeaf(treeNode)) {
                Map<String, Object> output = treeOutput(treeNode);
                RuleSpec spec = new RuleSpec(output, firstText(output, "ruleCode", "code") == null
                    ? node.nodeId() + "_LEAF" : firstText(output, "ruleCode", "code"),
                    firstText(output, "ruleName", "name") == null ? nodeKey : firstText(output, "ruleName", "name"),
                    intValue(treeNode.get("priority"), 0), 0, text(treeNode.get("mutexGroup"), null),
                    booleanValue(treeNode.get("stopOnHit")), booleanValue(treeNode.get("hardStopFlag")));
                RiskDecisionRuleHit hit = applyRuleHit(node, spec, output, variables, version, assessment);
                Map<String, Object> evidence = new LinkedHashMap<>();
                evidence.put("path", List.copyOf(path));
                evidence.put("inputs", new LinkedHashMap<>(inputs));
                evidence.put("leaf", output);
                evidence.put("defaultHit", false);
                hit.setConditionExpr(jsonMapper.writeValueAsString(treeNode));
                hit.setEvidenceData(jsonMapper.writeValueAsString(evidence));
                return List.of(hit);
            }
            Branch selected = selectBranch(node, treeNode, configuration, variables, inputs, path);
            current = selected.target();
            if (current == null) {
                if (selected.output() != null) {
                    current = selected.output();
                } else {
                    throw new ServiceException("决策树分支缺少目标或叶子动作: " + String.join(" -> ", path));
                }
            }
        }
        throw new ServiceException("决策树超过最大分支深度: " + node.nodeId());
    }

    /** 将决策时点真实名单命中转换为证据并应用黑、白、灰名单动作。 */
    public List<RiskDecisionRuleHit> applyListEntries(StrategyNode node, List<RiskListEntryVo> entries,
                                                      DecisionVersion version, AssessmentBuilder assessment) {
        List<RiskDecisionRuleHit> hits = new ArrayList<>();
        String configuredType = text(node.configuration().get("listType"), null);
        for (RiskListEntryVo entry : entries) {
            if (configuredType != null && !configuredType.equals(entry.getListType())) {
                continue;
            }
            String action = entry.getStrategyAction();
            if (StringUtils.isBlank(action) || "NONE".equals(action)) {
                action = switch (entry.getListType()) {
                    case "BLACK" -> "REJECT";
                    case "GRAY" -> "MANUAL";
                    case "WHITE" -> "PASS";
                    default -> "NONE";
                };
            }
            RiskDecisionRuleHit hit = new RiskDecisionRuleHit();
            hit.setRuleCode("RISK_LIST_" + entry.getEntryId());
            hit.setRuleName(entry.getListType() + "名单命中");
            hit.setRuleVersion(entry.getListVersion());
            hit.setRuleSetCode("RISK_LIST");
            hit.setRuleArtifactHash(version.ruleArtifactVersion());
            hit.setConditionExpr(jsonMapper.writeValueAsString(node.configuration()));
            hit.setHitFlag(FinalFlag.Y.getCode());
            hit.setHitResult(action);
            hit.setReasonCode(entry.getReasonCode());
            hit.setEvidenceData(jsonMapper.writeValueAsString(Map.of(
                "entryId", entry.getEntryId(), "listType", entry.getListType(),
                "subjectType", entry.getSubjectType(), "subjectHash", entry.getSubjectHash(),
                "listVersion", entry.getListVersion(), "effectiveTime", entry.getEffectiveTime(),
                "expireTime", entry.getExpireTime() == null ? "" : entry.getExpireTime())));
            boolean hardStop = "BLACK".equals(entry.getListType());
            hit.setHardStopFlag(hardStop ? FinalFlag.Y.getCode() : FinalFlag.N.getCode());
            hit.setOverrideAllowedFlag(hardStop ? FinalFlag.N.getCode() : FinalFlag.Y.getCode());
            hit.setHitTime(LocalDateTime.now());
            hits.add(hit);
            if (!"NONE".equals(action)) {
                assessment.action(action(action, "名单动作非法"), entry.getReasonCode(), hardStop);
            }
        }
        return List.copyOf(hits);
    }

    /** 回放时应用原决策已保存的真实名单动作，不查询当前名单。 */
    public void applyExistingHits(List<RiskDecisionRuleHit> hits, AssessmentBuilder assessment) {
        for (RiskDecisionRuleHit hit : hits) {
            if (FinalFlag.Y.getCode().equals(hit.getHitFlag())) {
                boolean hardStop = FinalFlag.Y.getCode().equals(hit.getHardStopFlag())
                    || FinalFlag.N.getCode().equals(hit.getOverrideAllowedFlag());
                assessment.action(action(hit.getHitResult(), "历史名单命中缺少动作"), hit.getReasonCode(), hardStop);
            }
        }
    }

    /** 应用一次已经真实执行的模型结果，多个模型分别保留分数与原因。 */
    public void applyModel(StrategyNode node, ModelExecutionResult result, AssessmentBuilder assessment) {
        Map<String, Object> configuration = node.configuration();
        String target = text(configuration.get("scoreTarget"), "RISK");
        assessment.score(target, result.score());
        assessment.riskGrade(result.grade());
        result.reasonCodes().forEach(assessment::addReasonCode);
        Object action = configuration.get("action");
        if (action != null && !"NONE".equals(action.toString())) {
            assessment.action(action(action, "模型节点动作非法"), text(configuration.get("reasonCode"),
                result.reasonCodes().isEmpty() ? "MODEL_EVALUATED" : result.reasonCodes().getFirst()),
                booleanValue(configuration.get("hardStopFlag")));
        }
        BigDecimal threshold = decimal(configuration.get("scoreThreshold"), null);
        if (threshold != null && result.score() != null && result.score().compareTo(threshold) >= 0) {
            assessment.action(action(text(configuration.get("thresholdAction"), "MANUAL"),
                    "模型阈值动作非法"), text(configuration.get("thresholdReasonCode"), "MODEL_SCORE_HIGH"),
                booleanValue(configuration.get("thresholdHardStopFlag")));
        }
    }

    /** 应用策略节点中声明的额度或定价计算。 */
    public void applyAmountOrPricing(StrategyNode node, Map<String, Object> variables, AssessmentBuilder assessment) {
        Map<String, Object> configuration = node.configuration();
        if ("LIMIT".equals(node.nodeType())) {
            BigDecimal requested = decimal(configuration.get("amount"), variables,
                text(configuration.get("amountVariable"), null));
            BigDecimal limit = decimal(configuration.get("limit"), variables,
                text(configuration.get("limitVariable"), null));
            if (requested == null) {
                requested = limit;
            }
            if (requested == null) {
                throw new ServiceException("额度节点缺少amount或limit配置: " + node.nodeId());
            }
            if (requested.signum() < 0 || (limit != null && limit.signum() < 0)) {
                throw new ServiceException("额度节点不允许负数: " + node.nodeId());
            }
            assessment.suggestAmount((limit == null ? requested : requested.min(limit))
                .setScale(2, RoundingMode.HALF_UP));
            return;
        }
        BigDecimal base = decimal(configuration.get("baseRate"), variables,
            text(configuration.get("baseRateVariable"), null));
        BigDecimal premium = decimal(configuration.get("riskPremium"), variables,
            text(configuration.get("riskPremiumVariable"), null));
        if (base == null && premium == null) {
            throw new ServiceException("定价节点缺少baseRate或riskPremium配置: " + node.nodeId());
        }
        BigDecimal safeBase = base == null ? BigDecimal.ZERO : base;
        BigDecimal safePremium = premium == null ? BigDecimal.ZERO : premium;
        if (safeBase.signum() < 0 || safePremium.signum() < 0) {
            throw new ServiceException("定价节点不允许负数: " + node.nodeId());
        }
        assessment.suggestRate(safeBase.add(safePremium).setScale(6, RoundingMode.HALF_UP));
    }

    /** 应用已批准的名单或模型降级路径，不生成虚假命中或模型成功记录。 */
    public void degrade(AssessmentBuilder assessment, String action, String reasonCode) {
        assessment.action(action(action, "降级路径不能为空"), reasonCode, false);
    }

    /** 无显式通过、拒绝或人工动作时进入人工路径，而非默认通过。 */
    public RiskAssessment complete(AssessmentBuilder assessment) {
        DecisionOutcome finalOutcome = assessment.hardStop ? assessment.hardStopOutcome : assessment.outcome;
        if (finalOutcome == null) {
            assessment.action("MANUAL", "NO_RULE_HIT", false);
            finalOutcome = assessment.outcome;
        }
        List<RemoteRiskDisposition> dispositions = assessment.sortedDispositions();
        RemoteRiskSuggestion suggestion = assessment.buildSuggestion();
        return new RiskAssessment(finalOutcome, assessment.riskScore, assessment.fraudScore,
            assessment.riskGrade, assessment.suggestAmount, assessment.suggestRate,
            List.copyOf(assessment.reasonCodes), dispositions, suggestion, List.copyOf(assessment.stages));
    }

    /** 创建一次策略执行独立的结果累加器。 */
    public AssessmentBuilder builder() {
        return new AssessmentBuilder();
    }

    /**
     * 创建一个阶段局部累加器；局部结论与原因独立计算，节点动作同步写入全局累加器，
     * 保证最终裁决语义与未分阶段策略一致。
     *
     * @param global 全局结果累加器
     * @param stage  阶段编码
     * @return 阶段局部累加器
     */
    public AssessmentBuilder stageBuilder(AssessmentBuilder global, String stage) {
        return global.stageScope(stage);
    }

    /**
     * 完成一次阶段执行并产出阶段局部结论。
     *
     * @param stageBuilder     阶段局部累加器
     * @param executedNodeIds  阶段实际执行节点
     * @param skippedNodeIds   阶段跳过节点
     * @param gateBlockedNodes 门控阻断明细
     * @return 阶段结论
     */
    public StageAssessment completeStage(AssessmentBuilder stageBuilder, List<String> executedNodeIds,
                                         List<String> skippedNodeIds,
                                         List<Map<String, Object>> gateBlockedNodes) {
        if (stageBuilder == null) {
            throw new ServiceException("阶段累加器不能为空");
        }
        DecisionOutcome stageOutcome = stageBuilder.hardStop
            ? stageBuilder.hardStopOutcome : stageBuilder.outcome;
        List<String> reasonCodes = new ArrayList<>(stageBuilder.reasonCodes);
        if (stageOutcome == null) {
            stageOutcome = DecisionOutcome.MANUAL;
            if (!reasonCodes.contains("NO_RULE_HIT")) {
                reasonCodes.add("NO_RULE_HIT");
            }
        }
        StageAssessment stageAssessment = new StageAssessment(stageBuilder.stage, stageOutcome.name(), reasonCodes,
            stageBuilder.riskScore, stageBuilder.fraudScore, executedNodeIds, skippedNodeIds,
            gateBlockedNodes);
        if (stageBuilder.parent != null) {
            stageBuilder.parent.stages.add(stageAssessment);
        }
        return stageAssessment;
    }

    private RiskDecisionRuleHit applyRuleHit(StrategyNode node, RuleSpec spec, Map<String, Object> rule,
                                             Map<String, Object> variables, DecisionVersion version,
                                             AssessmentBuilder assessment) {
        String configuredOutcome = firstText(rule, "outcome", "decisionOutcome");
        String configuredAction = text(rule.get("action"), null);
        if (configuredOutcome == null && configuredAction == null
            && !(rule.get("dispositions") instanceof List<?> list && !list.isEmpty())
            && rule.get("disposition") == null && rule.get("dispositionCode") == null) {
            throw new ServiceException("规则命中缺少动作: " + node.nodeId());
        }
        String outcomeAction = configuredOutcome != null
            ? action(configuredOutcome, "不支持的策略结论: " + configuredOutcome)
            : configuredAction == null ? null : resolveAction(configuredAction);
        List<RemoteRiskDisposition> ruleDispositions = new ArrayList<>(parseDispositions(spec, rule));
        if (outcomeAction == null && configuredAction != null && isDispositionCode(configuredAction)) {
            outcomeAction = defaultOutcomeForDisposition(configuredAction);
            addImplicitDisposition(ruleDispositions, spec, rule, configuredAction);
        } else if (outcomeAction != null && configuredAction != null && isDispositionCode(configuredAction)) {
            addImplicitDisposition(ruleDispositions, spec, rule, configuredAction);
        }
        if (outcomeAction == null) {
            outcomeAction = defaultOutcomeForDispositions(ruleDispositions);
        }
        String reasonCode = firstText(rule, "reasonCode", "reason");
        if (reasonCode == null) {
            reasonCode = outcomeAction;
        }
        RiskDecisionRuleHit hit = new RiskDecisionRuleHit();
        hit.setRuleCode(spec.ruleCode());
        hit.setRuleName(spec.ruleName());
        hit.setRuleVersion(version.strategyVersion());
        hit.setRuleSetCode(firstText(rule, "ruleSetCode") == null ? node.nodeId()
            : firstText(rule, "ruleSetCode"));
        hit.setRuleArtifactHash(version.ruleArtifactVersion());
        Object configuredCondition = rule.get("condition");
        hit.setConditionExpr(configuredCondition == null ? jsonMapper.writeValueAsString(rule)
            : jsonMapper.writeValueAsString(configuredCondition));
        hit.setHitFlag(FinalFlag.Y.getCode());
        hit.setHitResult(outcomeAction);
        hit.setReasonCode(reasonCode);
        hit.setRulePriority(spec.priority());
        hit.setMutexGroup(spec.mutexGroup());
        hit.setDispositionJson(ruleDispositions.isEmpty() ? null : jsonMapper.writeValueAsString(ruleDispositions));
        hit.setEvidenceData(evidenceJson(rule, variables));
        hit.setHardStopFlag(spec.hardStop() ? FinalFlag.Y.getCode() : FinalFlag.N.getCode());
        hit.setOverrideAllowedFlag(spec.hardStop() ? FinalFlag.N.getCode() : FinalFlag.Y.getCode());
        hit.setHitTime(LocalDateTime.now());
        assessment.action(outcomeAction, reasonCode, spec.hardStop());
        assessment.mergeDispositions(ruleDispositions);
        assessment.values(rule);
        return hit;
    }

    private String evidenceJson(Map<String, Object> rule, Map<String, Object> variables) {
        Object configured = rule.get("evidenceFields");
        if (!(configured instanceof List<?> fields) || fields.isEmpty()) {
            return jsonMapper.writeValueAsString(rule);
        }
        Map<String, Object> evidence = new LinkedHashMap<>(rule);
        Map<String, Object> evidenceValues = new LinkedHashMap<>();
        Map<String, Object> source = variables == null ? Map.of() : variables;
        for (Object field : fields) {
            if (field == null || StringUtils.isBlank(field.toString())) {
                continue;
            }
            String code = field.toString();
            evidenceValues.put(code, source.get(code));
        }
        evidence.put("evidenceValues", evidenceValues);
        return jsonMapper.writeValueAsString(evidence);
    }

    private RiskDecisionRuleHit matrixHit(StrategyNode node, MatrixRow row, DecisionVersion version,
                                          AssessmentBuilder assessment, boolean defaultHit,
                                          Map<String, Object> variables) {
        Map<String, Object> output = row.output();
        String configuredAction = text(output.get("action"), null);
        if (configuredAction == null) {
            configuredAction = text(row.row().get("action"), null);
        }
        if (configuredAction == null && row.conditions().isEmpty() && !defaultHit) {
            throw new ServiceException("决策表行缺少动作: " + node.nodeId() + " row " + row.rowNo());
        }
        Map<String, Object> merged = new LinkedHashMap<>(row.row());
        merged.putAll(output);
        if (configuredAction != null) {
            merged.put("action", configuredAction);
        }
        String reasonCode = firstText(output, "reasonCode", "reason");
        if (reasonCode == null) {
            reasonCode = firstText(row.row(), "reasonCode", "reason");
        }
        if (reasonCode == null && configuredAction != null) {
            reasonCode = resolveAction(configuredAction);
        }
        if (reasonCode != null) {
            merged.put("reasonCode", reasonCode);
        }
        RuleSpec spec = new RuleSpec(merged,
            firstText(output, "ruleCode") == null ? (firstText(row.row(), "ruleCode") == null
                ? node.nodeId() + (defaultHit ? "_DEFAULT" : "_ROW_" + row.rowNo()) : firstText(row.row(), "ruleCode"))
                : firstText(output, "ruleCode"),
            firstText(output, "ruleName") == null ? (firstText(row.row(), "ruleName") == null
                ? "决策表行" + row.rowNo() : firstText(row.row(), "ruleName")) : firstText(output, "ruleName"),
            row.priority(), row.index(), text(row.row().get("mutexGroup"), null),
            booleanValue(row.row().get("stopOnHit")), booleanValue(row.row().get("hardStopFlag")));
        int hitsBefore = assessment.reasonCodeCount();
        RiskDecisionRuleHit hit = applyRuleHit(node, spec, merged, variables, version, assessment);
        Map<String, Object> inputValues = new LinkedHashMap<>();
        for (MatrixColumn column : row.columns()) {
            inputValues.put(column.code(), variables.get(column.variableCode()));
        }
        for (String variable : row.variables()) {
            inputValues.put(variable, variables.get(variable));
        }
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("rowNo", row.rowNo());
        evidence.put("defaultHit", defaultHit);
        evidence.put("priority", row.priority());
        evidence.put("inputValues", inputValues);
        evidence.put("row", row.row());
        evidence.put("output", output);
        hit.setConditionExpr(jsonMapper.writeValueAsString(row.conditionDocuments()));
        hit.setEvidenceData(jsonMapper.writeValueAsString(evidence));
        if (assessment.reasonCodeCount() == hitsBefore && reasonCode != null) {
            assessment.addReasonCode(reasonCode);
        }
        return hit;
    }

    private RiskDecisionRuleHit skippedHit(StrategyNode node, RuleSpec spec, DecisionVersion version,
                                           String skipReason, String skippedByRuleCode) {
        RiskDecisionRuleHit skipped = new RiskDecisionRuleHit();
        skipped.setRuleCode(spec.ruleCode());
        skipped.setRuleName(spec.ruleName());
        skipped.setRuleVersion(version.strategyVersion());
        skipped.setRuleSetCode(text(spec.rule().get("ruleSetCode"), node.nodeId()));
        skipped.setRuleArtifactHash(version.ruleArtifactVersion());
        Object configuredCondition = spec.rule().get("condition");
        skipped.setConditionExpr(configuredCondition == null ? jsonMapper.writeValueAsString(spec.rule())
            : jsonMapper.writeValueAsString(configuredCondition));
        skipped.setHitFlag(FinalFlag.N.getCode());
        skipped.setHitResult(SKIPPED_RESULT);
        skipped.setReasonCode(skipReason);
        skipped.setRulePriority(spec.priority());
        skipped.setMutexGroup(spec.mutexGroup());
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("ruleCode", spec.ruleCode());
        evidence.put("rulePriority", spec.priority());
        evidence.put("mutexGroup", spec.mutexGroup());
        evidence.put("skipReason", skipReason);
        evidence.put("skippedByRuleCode", skippedByRuleCode);
        evidence.put("rule", spec.rule());
        skipped.setEvidenceData(jsonMapper.writeValueAsString(evidence));
        skipped.setHardStopFlag(FinalFlag.N.getCode());
        skipped.setOverrideAllowedFlag(FinalFlag.Y.getCode());
        skipped.setHitTime(LocalDateTime.now());
        return skipped;
    }

    private RuleSpec ruleSpec(Map<String, Object> rule, StrategyNode node, int index) {
        String ruleCode = firstText(rule, "ruleCode", "code");
        if (ruleCode == null) {
            ruleCode = node.nodeId() + "_" + (index + 1);
        }
        String ruleName = firstText(rule, "ruleName", "name");
        if (ruleName == null) {
            ruleName = ruleCode;
        }
        String mutexGroup = text(rule.get("mutexGroup"), null);
        if (mutexGroup != null) {
            mutexGroup = mutexGroup.trim();
            if (mutexGroup.isEmpty()) {
                mutexGroup = null;
            }
        }
        return new RuleSpec(rule, ruleCode, ruleName, intValue(rule.get("priority"), 0), index, mutexGroup,
            booleanValue(rule.get("stopOnHit")), booleanValue(rule.get("hardStopFlag")));
    }

    private Condition ruleCondition(StrategyNode node, Map<String, Object> rule) {
        Object configuredCondition = rule.get("condition");
        boolean defaultRow = booleanValue(rule.get("defaultRow"));
        boolean wildcard = booleanValue(rule.get("wildcard"));
        if (configuredCondition == null) {
            if (defaultRow || wildcard) {
                return null;
            }
            throw new ServiceException("策略规则缺少结构化条件: " + node.nodeId());
        }
        return parseConditionFlexible(configuredCondition);
    }

    private void addImplicitDisposition(List<RemoteRiskDisposition> dispositions, RuleSpec spec,
                                        Map<String, Object> rule, String code) {
        boolean exists = dispositions.stream().anyMatch(item -> code.equals(item.getCode()));
        if (exists) {
            return;
        }
        RemoteRiskDisposition disposition = buildDisposition(spec, rule, code, dispositions.size() + 1);
        dispositions.add(disposition);
    }

    private List<RemoteRiskDisposition> parseDispositions(RuleSpec spec, Map<String, Object> rule) {
        List<RemoteRiskDisposition> result = new ArrayList<>();
        Object configured = rule.get("dispositions");
        if (configured == null) {
            configured = rule.get("disposition");
        }
        if (configured != null) {
            List<Object> items = new ArrayList<>();
            if (configured instanceof List<?> list) {
                items.addAll(list);
            } else {
                items.add(configured);
            }
            for (int i = 0; i < items.size(); i++) {
                Object item = items.get(i);
                if (item instanceof String code) {
                    if (DISPOSITION_CODES.contains(code) || isOutcomeCode(code)) {
                        if (DISPOSITION_CODES.contains(code)) {
                            result.add(buildDisposition(spec, rule, code, i + 1));
                        }
                    } else {
                        throw new ServiceException("不支持的处置动作: " + code);
                    }
                } else if (item instanceof Map<?, ?> map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> typed = (Map<String, Object>) map;
                    String code = firstText(typed, "code", "action", "dispositionCode");
                    if (code == null || !DISPOSITION_CODES.contains(code)) {
                        throw new ServiceException("不支持的处置动作: " + code);
                    }
                    result.add(buildDisposition(spec, rule, code, i + 1, typed));
                } else {
                    throw new ServiceException("处置动作配置必须为编码或对象");
                }
            }
        }
        String dispositionCode = text(rule.get("dispositionCode"), null);
        if (dispositionCode != null && !DISPOSITION_CODES.contains(dispositionCode)) {
            throw new ServiceException("不支持的处置动作: " + dispositionCode);
        }
        if (dispositionCode != null && result.stream().noneMatch(item -> dispositionCode.equals(item.getCode()))) {
            result.add(buildDisposition(spec, rule, dispositionCode, result.size() + 1));
        }
        return result;
    }

    private RemoteRiskDisposition buildDisposition(RuleSpec spec, Map<String, Object> rule, String code,
                                                   int defaultPriority) {
        return buildDisposition(spec, rule, code, defaultPriority, Map.of());
    }

    private RemoteRiskDisposition buildDisposition(RuleSpec spec, Map<String, Object> rule, String code,
                                                   int defaultPriority, Map<String, Object> item) {
        RemoteRiskDisposition disposition = new RemoteRiskDisposition();
        disposition.setCode(code);
        String target = firstText(item, "target");
        if (target == null) {
            target = firstText(rule, "target");
        }
        disposition.setTarget(target == null ? defaultTarget(code) : target);
        Integer priority = item.get("priority") != null ? intValue(item.get("priority"), defaultPriority)
            : rule.get("priority") == null ? defaultPriority : intValue(rule.get("priority"), defaultPriority);
        disposition.setPriority(priority);
        String reason = firstText(item, "reasonCode", "reason");
        disposition.setReasonCode(reason == null ? firstText(rule, "reasonCode", "reason") : reason);
        Object verifications = item.get("requiredVerifications") != null ? item.get("requiredVerifications")
            : rule.get("requiredVerifications");
        if (verifications instanceof List<?> list) {
            List<String> codes = new ArrayList<>();
            list.forEach(value -> {
                if (value != null && StringUtils.isNotBlank(value.toString())) {
                    codes.add(value.toString());
                }
            });
            disposition.setRequiredVerifications(codes);
        }
        Map<String, Object> parameters = new LinkedHashMap<>();
        if (rule.get("parameters") instanceof Map<?, ?> map) {
            map.forEach((key, value) -> parameters.put(key.toString(), value));
        }
        if (item.get("parameters") instanceof Map<?, ?> map) {
            map.forEach((key, value) -> parameters.put(key.toString(), value));
        }
        for (String key : List.of("suggestAmount", "amount", "suggestTerm", "term", "delayDays",
            "earliestDisburseTime", "collectionChannel", "actionLevel")) {
            if (item.get(key) != null) {
                parameters.put(key, item.get(key));
            }
        }
        disposition.setParameters(parameters);
        String description = firstText(item, "description");
        disposition.setDescription(description == null ? firstText(rule, "description") : description);
        return disposition;
    }

    private String defaultTarget(String code) {
        return switch (code) {
            case "REDUCE_LIMIT", "APPROVE_LOW_AMOUNT", "SHORTEN_TERM", "DELAY", "GANG_DOWNGRADE" -> "LOAN";
            case "DUNNING" -> "COLLECTION";
            case "FREEZE" -> "LINE";
            default -> "APPLICANT";
        };
    }

    private String defaultOutcomeForDispositions(List<RemoteRiskDisposition> dispositions) {
        if (dispositions == null || dispositions.isEmpty()) {
            return "MANUAL";
        }
        String selected = "PASS";
        int priority = 10;
        for (RemoteRiskDisposition disposition : dispositions) {
            String candidate = defaultOutcomeForDisposition(disposition.getCode());
            int candidatePriority = outcomePriority(candidate);
            if (candidatePriority > priority) {
                selected = candidate;
                priority = candidatePriority;
            }
        }
        return selected;
    }

    private String defaultOutcomeForDisposition(String code) {
        return switch (code) {
            case "STEP_UP", "MANUAL_REVIEW", "GANG_DOWNGRADE", "DUNNING", "FREEZE" -> "MANUAL";
            case "REDUCE_LIMIT", "APPROVE_LOW_AMOUNT", "SHORTEN_TERM", "DELAY", "OBSERVE" -> "PASS";
            case "REJECT" -> "REJECT";
            default -> throw new ServiceException("不支持的处置动作: " + code);
        };
    }

    private boolean isDispositionCode(String value) {
        return value != null && DISPOSITION_CODES.contains(value.trim());
    }

    private boolean isOutcomeCode(String value) {
        try {
            DecisionOutcome.valueOf(value);
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private String resolveAction(String value) {
        String action = value.trim();
        if (isDispositionCode(action)) {
            return defaultOutcomeForDisposition(action);
        }
        try {
            return DecisionOutcome.valueOf(action).name();
        } catch (IllegalArgumentException exception) {
            throw new ServiceException("不支持的策略动作: " + action, exception);
        }
    }

    private String action(Object value, String message) {
        String action = text(value, null);
        if (action == null) {
            throw new ServiceException(message);
        }
        String trimmed = action.trim();
        if (isDispositionCode(trimmed)) {
            return defaultOutcomeForDisposition(trimmed);
        }
        try {
            return DecisionOutcome.valueOf(trimmed).name();
        } catch (IllegalArgumentException exception) {
            throw new ServiceException(message + ": " + action, exception);
        }
    }

    private boolean isMatrixTable(Map<String, Object> configuration) {
        return configuration.containsKey("columns") || configuration.containsKey("rows")
            || configuration.containsKey("matrixColumns") || configuration.containsKey("matrixRows");
    }

    private List<MatrixColumn> matrixColumns(Map<String, Object> configuration) {
        Object configured = configuration.get("columns") != null ? configuration.get("columns")
            : configuration.get("matrixColumns");
        if (!(configured instanceof List<?> list)) {
            return List.of();
        }
        List<MatrixColumn> columns = new ArrayList<>();
        for (Object item : list) {
            Map<String, Object> map = objectMap(item, "决策表列必须为对象");
            String code = firstText(map, "code", "columnCode", "column", "key", "name");
            String variable = firstText(map, "variableCode", "variable", "field", "variableName");
            if (code == null || variable == null) {
                throw new ServiceException("决策表列缺少编码或变量: " + map);
            }
            ValueType valueType = map.get("valueType") == null ? null : ValueType.from(map.get("valueType").toString());
            String operator = firstText(map, "operator");
            columns.add(new MatrixColumn(code, variable, operator == null ? "EQ" : operator, valueType,
                booleanValue(map.get("wildcard")), List.copyOf(listOf(map.get("operands")))));
        }
        if (columns.isEmpty()) {
            throw new ServiceException("决策表至少需要一列定义");
        }
        return List.copyOf(columns);
    }

    private List<MatrixRow> matrixRows(StrategyNode node, Map<String, Object> configuration,
                                       List<MatrixColumn> columns, Map<String, Object> variables) {
        Object configured = configuration.get("rows") != null ? configuration.get("rows")
            : configuration.get("matrixRows");
        if (!(configured instanceof List<?> list)) {
            throw new ServiceException("决策表rows必须为数组: " + node.nodeId());
        }
        Map<String, MatrixColumn> columnsByCode = new LinkedHashMap<>();
        columns.forEach(column -> columnsByCode.put(column.code(), column));
        List<MatrixRow> rows = new ArrayList<>();
        for (int index = 0; index < list.size(); index++) {
            Map<String, Object> row = objectMap(list.get(index), "决策表行必须为对象");
            int rowNo = intValue(firstPresent(row, "rowNo", "lineNo", "rowNumber"), index + 1);
            int priority = intValue(row.get("priority"), 0);
            boolean defaultRow = booleanValue(row.get("defaultRow")) || booleanValue(row.get("isDefault"))
                || "DEFAULT".equalsIgnoreCase(text(row.get("rowType"), ""));
            Map<String, Object> output = new LinkedHashMap<>(row);
            if (row.get("output") instanceof Map<?, ?> outputMap) {
                outputMap.forEach((key, value) -> output.put(key.toString(), value));
            }
            List<Condition> conditions = new ArrayList<>();
            List<Object> conditionDocuments = new ArrayList<>();
            List<MatrixColumn> usedColumns = new ArrayList<>();
            Set<String> usedVariables = new LinkedHashSet<>();
            collectRowConditions(row, columns, columnsByCode, conditions, conditionDocuments, usedColumns, usedVariables);
            rows.add(new MatrixRow(row, output, rowNo, priority, defaultRow, index, List.copyOf(conditions),
                List.copyOf(conditionDocuments), List.copyOf(usedColumns), List.copyOf(usedVariables),
                columns));
        }
        return rows;
    }

    private void collectRowConditions(Map<String, Object> row, List<MatrixColumn> columns,
                                      Map<String, MatrixColumn> columnsByCode, List<Condition> conditions,
                                      List<Object> conditionDocuments, List<MatrixColumn> usedColumns,
                                      Set<String> usedVariables) {
        if (booleanValue(row.get("defaultRow")) || booleanValue(row.get("isDefault"))
            || "DEFAULT".equalsIgnoreCase(text(row.get("rowType"), ""))) {
            return;
        }
        Object configured = firstPresent(row, "conditions", "cells", "values");
        if (configured != null) {
            if (configured instanceof List<?> list) {
                for (Object item : list) {
                    Map<String, Object> map = objectMap(item, "决策表行条件必须为对象");
                    if (map.containsKey("condition") || map.containsKey("when")
                        || (map.containsKey("kind") && !map.containsKey("column") && !map.containsKey("columnCode"))) {
                        Object conditionValue = firstPresent(map, "condition", "when");
                        Condition parsed = parseConditionFlexible(conditionValue != null ? conditionValue : map);
                        conditions.add(parsed);
                        conditionDocuments.add(conditionValue != null ? conditionValue : map);
                        String variable = firstText(map, "variableCode", "variable");
                        if (variable != null) {
                            usedVariables.add(variable);
                        }
                        continue;
                    }
                    addCellCondition(map, columns, columnsByCode, conditions, conditionDocuments,
                        usedColumns, usedVariables);
                }
            } else if (configured instanceof Map<?, ?> map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> typed = (Map<String, Object>) map;
                if (typed.containsKey("kind") || typed.containsKey("variableCode") || typed.containsKey("children")) {
                    Condition parsed = parseConditionFlexible(typed);
                    conditions.add(parsed);
                    conditionDocuments.add(typed);
                    String variable = firstText(typed, "variableCode", "variable");
                    if (variable != null) {
                        usedVariables.add(variable);
                    }
                } else {
                    for (Map.Entry<String, Object> entry : typed.entrySet()) {
                        MatrixColumn column = columnsByCode.get(entry.getKey());
                        if (column == null) {
                            throw new ServiceException("决策表条件引用了未定义列: " + entry.getKey());
                        }
                        Map<String, Object> cell = new LinkedHashMap<>();
                        cell.put("columnCode", column.code());
                        if (entry.getValue() instanceof Map<?, ?> cellMap) {
                            cellMap.forEach((key, value) -> cell.put(key.toString(), value));
                        } else {
                            cell.put("value", entry.getValue());
                        }
                        addCellCondition(cell, columns, columnsByCode, conditions, conditionDocuments,
                            usedColumns, usedVariables);
                    }
                }
            } else {
                throw new ServiceException("决策表行条件格式非法");
            }
        }
        // 兼容直接把列编码作为行字段的扁平写法。
        for (MatrixColumn column : columns) {
            if (usedColumns.contains(column) || row.containsKey("conditions") || row.containsKey("cells")
                || row.containsKey("values")) {
                continue;
            }
            if (row.containsKey(column.code()) && !isReservedRowKey(column.code())) {
                Map<String, Object> cell = new LinkedHashMap<>();
                cell.put("columnCode", column.code());
                if (row.get(column.code()) instanceof Map<?, ?> cellMap) {
                    cellMap.forEach((key, value) -> cell.put(key.toString(), value));
                } else {
                    cell.put("value", row.get(column.code()));
                }
                addCellCondition(cell, columns, columnsByCode, conditions, conditionDocuments,
                    usedColumns, usedVariables);
            }
        }
    }

    private boolean isReservedRowKey(String key) {
        return Set.of("rowNo", "lineNo", "rowNumber", "priority", "rowType", "rowCode", "ruleCode",
            "ruleName", "action", "reasonCode", "reason", "outcome", "suggestion", "output", "dispositions",
            "defaultRow", "isDefault").contains(key);
    }

    private void addCellCondition(Map<String, Object> cell, List<MatrixColumn> columns,
                                  Map<String, MatrixColumn> columnsByCode, List<Condition> conditions,
                                  List<Object> conditionDocuments, List<MatrixColumn> usedColumns,
                                  Set<String> usedVariables) {
        String columnCode = firstText(cell, "column", "columnCode", "code", "key");
        MatrixColumn column = columnCode == null ? null : columnsByCode.get(columnCode);
        if (column == null && cell.get("variableCode") != null) {
            String variable = cell.get("variableCode").toString();
            column = columns.stream().filter(item -> item.variableCode().equals(variable)).findFirst()
                .orElse(new MatrixColumn(variable, variable, "EQ", null, false, List.of()));
            if (columnCode == null) {
                columnCode = variable;
            }
        }
        if (column == null) {
            throw new ServiceException("决策表条件引用了未定义列: " + columnCode);
        }
        boolean wildcard = booleanValue(cell.get("wildcard")) || column.wildcard()
            || (cell.get("operands") instanceof List<?> operands && operands.isEmpty());
        Object rawValue = firstPresent(cell, "value", "operand", "operands");
        if (!wildcard && (rawValue == null || "*".equals(rawValue.toString())
            || "ANY".equalsIgnoreCase(rawValue.toString()))) {
            wildcard = true;
        }
        if (wildcard) {
            usedColumns.add(column);
            return;
        }
        String operator = firstText(cell, "operator");
        if (operator == null) {
            operator = column.operator();
        }
        List<Object> operands = cell.get("operands") instanceof List<?> list ? new ArrayList<>(list)
            : rawValue instanceof List<?> list ? new ArrayList<>(list) : new ArrayList<>(List.of(rawValue));
        ValueType valueType = cell.get("valueType") != null ? ValueType.from(cell.get("valueType").toString())
            : column.valueType() != null ? column.valueType() : inferValueType(operands, cell.get("value"));
        ConditionOperator conditionOperator = ConditionOperator.valueOf(operator.trim().toUpperCase());
        Object document = new LinkedHashMap<>(cell);
        ((Map<String, Object>) document).putIfAbsent("variableCode", column.variableCode());
        ((Map<String, Object>) document).putIfAbsent("operator", conditionOperator.name());
        ((Map<String, Object>) document).putIfAbsent("valueType", valueType.name());
        ((Map<String, Object>) document).putIfAbsent("operands", operands);
        conditions.add(new ComparisonCondition(column.variableCode(), valueType, conditionOperator, operands));
        conditionDocuments.add(document);
        usedColumns.add(column);
        usedVariables.add(column.variableCode());
    }

    private ValueType inferValueType(List<Object> operands, Object rawValue) {
        Object sample = operands.isEmpty() ? rawValue : operands.getFirst();
        if (sample instanceof Number) {
            return ValueType.DECIMAL;
        }
        if (sample instanceof Boolean) {
            return ValueType.BOOLEAN;
        }
        if (sample instanceof LocalDateTime || sample instanceof java.time.temporal.TemporalAccessor) {
            return ValueType.DATETIME;
        }
        String text = sample == null ? "" : sample.toString();
        if (text.matches("-?\\d+(\\.\\d+)?")) {
            return ValueType.DECIMAL;
        }
        if ("true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) {
            return ValueType.BOOLEAN;
        }
        return ValueType.STRING;
    }

    private Object resolveTreeNode(StrategyNode node, Map<String, Object> configuration, Object current) {
        if (current instanceof String reference) {
            Object nodes = configuration.get("nodes");
            if (nodes instanceof Map<?, ?> map) {
                Object target = map.get(reference);
                if (target == null) {
                    throw new ServiceException("决策树引用了未知节点: " + reference + " @ " + node.nodeId());
                }
                return target;
            }
            if (nodes instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> map) {
                        String id = firstText(castMap(map), "nodeId", "id", "key", "name");
                        if (reference.equals(id)) {
                            return map;
                        }
                    }
                }
            }
            throw new ServiceException("决策树引用了未知节点: " + reference + " @ " + node.nodeId());
        }
        return current;
    }

    private boolean isLeaf(Map<String, Object> treeNode) {
        boolean hasBranch = treeNode.containsKey("branches") || treeNode.containsKey("cases")
            || treeNode.containsKey("children") || treeNode.containsKey("condition")
            || treeNode.containsKey("variable") || treeNode.containsKey("variableCode");
        return !hasBranch || (treeNode.containsKey("action") && !treeNode.containsKey("branches")
            && !treeNode.containsKey("cases") && !treeNode.containsKey("condition") && !treeNode.containsKey("variable")
            && !treeNode.containsKey("variableCode"));
    }

    @SuppressWarnings("unchecked")
    private Branch selectBranch(StrategyNode node, Map<String, Object> treeNode, Map<String, Object> configuration,
                                Map<String, Object> variables, Map<String, Object> inputs, List<String> path) {
        Object branches = firstPresent(treeNode, "branches", "cases", "children");
        if (branches instanceof List<?> list) {
            Branch fallback = null;
            for (Object item : list) {
                Map<String, Object> branch = objectMap(item, "决策树分支必须为对象");
                Object target = firstPresent(branch, "next", "to", "node", "child", "target");
                Object inlineOutput = branch.get("action") != null && target == null ? branch : branch.get("output");
                boolean isDefault = booleanValue(branch.get("default")) || booleanValue(branch.get("otherwise"))
                    || "DEFAULT".equalsIgnoreCase(text(branch.get("branchType"), ""))
                    || (branch.get("condition") == null && branch.get("when") == null);
                if (isDefault) {
                    if (fallback == null) {
                        fallback = new Branch(target, inlineOutput instanceof Map<?, ?> map
                            ? castMap(map) : null);
                    }
                    continue;
                }
                Object conditionValue = firstPresent(branch, "condition", "when");
                Map<String, Object> whenMap = conditionValue instanceof Map<?, ?> map ? castMap(map)
                    : branch.containsKey("variableCode") ? branch : null;
                Condition condition = parseConditionFlexible(conditionValue != null ? conditionValue : branch);
                recordInputs(condition, variables, inputs);
                if (conditionEvaluator.evaluate(condition, variables)) {
                    return new Branch(target, inlineOutput instanceof Map<?, ?> map ? castMap(map) : null);
                }
            }
            if (fallback != null) {
                return fallback;
            }
            throw new ServiceException("决策树没有可用分支: " + String.join(" -> ", path));
        }
        Object conditionValue = treeNode.get("condition");
        if (conditionValue == null && (treeNode.get("variable") != null || treeNode.get("variableCode") != null)) {
            conditionValue = treeNode;
        }
        if (conditionValue == null) {
            throw new ServiceException("决策树节点缺少分支或条件: " + String.join(" -> ", path));
        }
        Condition condition = parseConditionFlexible(conditionValue);
        recordInputs(condition, variables, inputs);
        boolean matched = conditionEvaluator.evaluate(condition, variables);
        Object target = matched
            ? firstPresent(treeNode, "trueNode", "onTrue", "trueBranch", "yes", "true")
            : firstPresent(treeNode, "falseNode", "onFalse", "falseBranch", "no", "false",
                "defaultNode", "otherwise", "default");
        Object inlineOutput = matched ? treeNode.get("trueOutput") : treeNode.get("falseOutput");
        return new Branch(target, inlineOutput instanceof Map<?, ?> map ? castMap(map) : null);
    }

    private void recordInputs(Condition condition, Map<String, Object> variables, Map<String, Object> inputs) {
        if (condition instanceof ComparisonCondition comparison) {
            inputs.put(comparison.variableCode(), variables.get(comparison.variableCode()));
        } else if (condition instanceof LogicalCondition logical) {
            logical.children().forEach(child -> recordInputs(child, variables, inputs));
        }
    }

    private Map<String, Object> treeOutput(Map<String, Object> treeNode) {
        Map<String, Object> output = new LinkedHashMap<>(treeNode);
        if (treeNode.get("output") instanceof Map<?, ?> map) {
            map.forEach((key, value) -> output.put(key.toString(), value));
        }
        return output;
    }

    private Condition parseConditionFlexible(Object value) {
        if (value instanceof Condition typed) {
            return typed;
        }
        Map<String, Object> document = objectMap(value, "条件必须为对象");
        if (document.containsKey("condition") && document.size() <= 3) {
            return parseConditionFlexible(document.get("condition"));
        }
        if (document.get("kind") == null && document.get("children") == null
            && document.get("variableCode") != null) {
            String operator = text(document.get("operator"), "EQ");
            Object rawOperands = document.get("operands");
            List<Object> operands;
            if (rawOperands instanceof List<?> list) {
                operands = new ArrayList<>(list);
            } else if (document.get("value") != null) {
                operands = new ArrayList<>(List.of(document.get("value")));
            } else if (rawOperands != null) {
                operands = new ArrayList<>(List.of(rawOperands));
            } else {
                operands = new ArrayList<>();
            }
            ValueType valueType = document.get("valueType") == null
                ? inferValueType(operands, document.get("value"))
                : ValueType.from(document.get("valueType").toString());
            return new ComparisonCondition(document.get("variableCode").toString(), valueType,
                ConditionOperator.valueOf(operator.toUpperCase()), operands);
        }
        if (document.get("kind") == null && document.get("children") != null) {
            LogicalOperator operator = LogicalOperator.valueOf(text(document.get("operator"), "ALL").toUpperCase());
            List<Condition> children = new ArrayList<>();
            for (Object child : listOf(document.get("children"))) {
                children.add(parseConditionFlexible(child));
            }
            return new LogicalCondition(operator, children);
        }
        return strategyCodec.parseCondition(document);
    }

    private List<Map<String, Object>> rules(Map<String, Object> configuration) {
        Object configured = configuration.get("rules");
        if (configured == null && configuration.get("condition") != null) {
            return List.of(configuration);
        }
        if (configured == null) {
            return List.of();
        }
        if (!(configured instanceof List<?> list)) {
            throw new ServiceException("规则集rules必须为数组");
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new ServiceException("规则集rules元素必须为对象");
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> typed = (Map<String, Object>) map;
            result.add(typed);
        }
        return result;
    }

    private BigDecimal decimal(Object direct, Map<String, Object> variables, String variableKey) {
        Object value = direct != null ? direct : variableKey == null ? null : variables.get(variableKey);
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException exception) {
            throw new ServiceException("策略数值配置或变量非法: " + value, exception);
        }
    }

    private static BigDecimal decimal(Object value, BigDecimal defaultValue) {
        return value == null ? defaultValue : new BigDecimal(value.toString());
    }

    private static Integer integer(Object value, Integer defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        String text = value.toString();
        if (text.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException exception) {
            throw new ServiceException("策略数值配置非法: " + value, exception);
        }
    }

    private static Integer intValue(Object value, int defaultValue) {
        return integer(value, defaultValue);
    }

    private static boolean booleanValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        String text = value.toString().trim();
        return "true".equalsIgnoreCase(text) || "Y".equalsIgnoreCase(text) || "1".equals(text);
    }

    private static Object firstPresent(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            if (map.get(key) != null) {
                return map.get(key);
            }
        }
        return null;
    }

    private static String firstText(Map<String, Object> map, String... keys) {
        Object value = firstPresent(map, keys);
        return value == null || StringUtils.isBlank(value.toString()) ? null : value.toString();
    }

    private static String text(Object value, String defaultValue) {
        return value == null || StringUtils.isBlank(value.toString()) ? defaultValue : value.toString();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> objectMap(Object value, String message) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        throw new ServiceException(message);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }

    private static List<Object> listOf(Object value) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        return List.of(value);
    }

    private int outcomePriority(String action) {
        return switch (DecisionOutcome.valueOf(action)) {
            case REJECT -> 70;
            case WAITING_DATA -> 60;
            case SUPPLEMENT -> 50;
            case MANUAL -> 40;
            case PASS -> 10;
            case FAIL -> throw new IllegalArgumentException("技术失败无业务优先级");
        };
    }

    /** 按严重度保留动作，并收集所有真实执行原因。 */
    public static final class AssessmentBuilder {
        private DecisionOutcome outcome;
        private int outcomePriority = -1;
        private boolean hardStop;
        private DecisionOutcome hardStopOutcome;
        private int hardStopPriority = -1;
        private BigDecimal riskScore;
        private BigDecimal fraudScore;
        private String riskGrade;
        private BigDecimal suggestAmount;
        private BigDecimal suggestRate;
        private Integer suggestTerm;
        private BigDecimal suggestCatRate;
        private BigDecimal downPaymentRate;
        private BigDecimal downPaymentAmount;
        private LocalDateTime earliestDisburseTime;
        private String currency;
        private final Set<String> reasonCodes = new LinkedHashSet<>();
        private final List<RemoteRiskDisposition> dispositions = new ArrayList<>();
        private AssessmentBuilder parent;
        private String stage;
        private final List<StageAssessment> stages = new ArrayList<>();

        private AssessmentBuilder stageScope(String stageCode) {
            AssessmentBuilder child = new AssessmentBuilder();
            child.parent = this;
            child.stage = stageCode;
            return child;
        }

        private void score(String target, BigDecimal value) {
            if ("FRAUD".equalsIgnoreCase(target)) {
                fraudScore = value;
            } else {
                riskScore = value;
            }
            if (parent != null) {
                parent.score(target, value);
            }
        }

        private void riskGrade(String value) {
            riskGrade = value;
            if (parent != null) {
                parent.riskGrade(value);
            }
        }

        private void addReasonCode(String reasonCode) {
            if (StringUtils.isNotBlank(reasonCode)) {
                reasonCodes.add(reasonCode);
            }
            if (parent != null) {
                parent.addReasonCode(reasonCode);
            }
        }

        private int reasonCodeCount() {
            return reasonCodes.size();
        }

        private void suggestAmount(BigDecimal value) {
            suggestAmount = value;
            if (parent != null) {
                parent.suggestAmount(value);
            }
        }

        private void suggestRate(BigDecimal value) {
            suggestRate = value;
            if (parent != null) {
                parent.suggestRate(value);
            }
        }

        private void action(String action, String reasonCode, boolean hardStopAction) {
            if (parent != null) {
                parent.action(action, reasonCode, hardStopAction);
            }
            DecisionOutcome candidate = DecisionOutcome.valueOf(action);
            if (candidate == DecisionOutcome.FAIL) {
                throw new ServiceException("技术失败不能作为策略动作");
            }
            if (StringUtils.isNotBlank(reasonCode)) {
                reasonCodes.add(reasonCode);
            }
            int priority = priority(candidate);
            if (hardStopAction) {
                hardStop = true;
                if (hardStopOutcome == null || priority > hardStopPriority) {
                    hardStopOutcome = candidate;
                    hardStopPriority = priority;
                }
                return;
            }
            if (hardStop) {
                return;
            }
            if (priority >= outcomePriority) {
                outcome = candidate;
                outcomePriority = priority;
            }
        }

        private void mergeDispositions(List<RemoteRiskDisposition> candidates) {
            if (candidates == null) {
                return;
            }
            if (parent != null) {
                parent.mergeDispositions(candidates);
            }
            for (RemoteRiskDisposition candidate : candidates) {
                boolean duplicate = dispositions.stream().anyMatch(existing ->
                    existing.getCode().equals(candidate.getCode())
                        && existing.getTarget().equals(candidate.getTarget())
                        && java.util.Objects.equals(existing.getReasonCode(), candidate.getReasonCode()));
                if (!duplicate) {
                    dispositions.add(candidate);
                }
            }
            if (earliestDisburseTime == null) {
                for (RemoteRiskDisposition disposition : dispositions) {
                    if (!"DELAY".equals(disposition.getCode())) {
                        continue;
                    }
                    Object value = disposition.getParameters().get("earliestDisburseTime");
                    if (value != null && StringUtils.isNotBlank(value.toString())) {
                        earliestDisburseTime = parseDateTime(value);
                    } else if (disposition.getParameters().get("delayDays") != null) {
                        earliestDisburseTime = LocalDateTime.now().plusDays(
                            Long.parseLong(disposition.getParameters().get("delayDays").toString()));
                    }
                }
            }
        }

        private List<RemoteRiskDisposition> sortedDispositions() {
            List<RemoteRiskDisposition> result = new ArrayList<>(dispositions);
            result.sort(Comparator.comparingInt((RemoteRiskDisposition item) ->
                item.getPriority() == null ? Integer.MAX_VALUE : item.getPriority()));
            return result;
        }

        private RemoteRiskSuggestion buildSuggestion() {
            if (suggestAmount == null && suggestRate == null && suggestTerm == null && suggestCatRate == null
                && downPaymentRate == null && downPaymentAmount == null && earliestDisburseTime == null
                && riskGrade == null && currency == null) {
                return null;
            }
            RemoteRiskSuggestion suggestion = new RemoteRiskSuggestion();
            suggestion.setAmount(suggestAmount);
            suggestion.setCurrency(currency);
            suggestion.setTerm(suggestTerm);
            suggestion.setRate(suggestRate);
            suggestion.setCatRate(suggestCatRate);
            suggestion.setDownPaymentRate(downPaymentRate);
            suggestion.setDownPaymentAmount(downPaymentAmount);
            suggestion.setEarliestDisburseTime(earliestDisburseTime);
            suggestion.setRiskGrade(riskGrade);
            return suggestion;
        }

        private void values(Map<String, Object> rule) {
            if (parent != null) {
                parent.values(rule);
            }
            riskScore = decimal(rule.get("riskScore"), riskScore);
            fraudScore = decimal(rule.get("fraudScore"), fraudScore);
            riskGrade = text(rule.get("riskGrade"), riskGrade);
            suggestAmount = decimal(rule.get("suggestAmount"), suggestAmount);
            suggestRate = decimal(rule.get("suggestRate"), suggestRate);
            suggestTerm = integer(rule.get("suggestTerm") != null ? rule.get("suggestTerm") : rule.get("term"),
                suggestTerm);
            suggestCatRate = decimal(rule.get("suggestCatRate"), suggestCatRate);
            downPaymentRate = decimal(rule.get("downPaymentRate"), downPaymentRate);
            downPaymentAmount = decimal(rule.get("downPaymentAmount"), downPaymentAmount);
            currency = text(rule.get("currency"), currency);
            if (rule.get("earliestDisburseTime") != null) {
                earliestDisburseTime = parseDateTime(rule.get("earliestDisburseTime"));
            }
            if (rule.get("suggestion") instanceof Map<?, ?> map) {
                Map<String, Object> suggestion = castMap(map);
                suggestAmount = decimal(suggestion.get("amount"), suggestAmount);
                suggestRate = decimal(suggestion.get("rate"), suggestRate);
                suggestTerm = integer(suggestion.get("term"), suggestTerm);
                suggestCatRate = decimal(suggestion.get("catRate"), suggestCatRate);
                downPaymentRate = decimal(suggestion.get("downPaymentRate"), downPaymentRate);
                downPaymentAmount = decimal(suggestion.get("downPaymentAmount"), downPaymentAmount);
                currency = text(suggestion.get("currency"), currency);
                riskGrade = text(suggestion.get("riskGrade"), riskGrade);
                if (suggestion.get("earliestDisburseTime") != null) {
                    earliestDisburseTime = parseDateTime(suggestion.get("earliestDisburseTime"));
                }
            }
        }

        private int priority(DecisionOutcome outcome) {
            return switch (outcome) {
                case REJECT -> 70;
                case WAITING_DATA -> 60;
                case SUPPLEMENT -> 50;
                case MANUAL -> 40;
                case PASS -> 10;
                case FAIL -> throw new IllegalArgumentException("技术失败无业务优先级");
            };
        }
    }

    private static LocalDateTime parseDateTime(Object value) {
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        try {
            return LocalDateTime.parse(value.toString());
        } catch (RuntimeException exception) {
            throw new ServiceException("策略时间配置非法: " + value, exception);
        }
    }

    private record RuleSpec(Map<String, Object> rule, String ruleCode, String ruleName, int priority,
                            int index, String mutexGroup, boolean stopOnHit, boolean hardStop) {
    }

    private record MatrixColumn(String code, String variableCode, String operator, ValueType valueType,
                                boolean wildcard, List<Object> operands) {
    }

    private static final class MatrixRow {
        private final Map<String, Object> row;
        private final Map<String, Object> output;
        private final int rowNo;
        private final int priority;
        private final boolean defaultRow;
        private final int index;
        private final List<Condition> conditions;
        private final List<Object> conditionDocuments;
        private final List<MatrixColumn> columns;
        private final List<String> variables;
        private final List<MatrixColumn> allColumns;

        private MatrixRow(Map<String, Object> row, Map<String, Object> output, int rowNo, int priority,
                          boolean defaultRow, int index, List<Condition> conditions,
                          List<Object> conditionDocuments, List<MatrixColumn> columns, List<String> variables,
                          List<MatrixColumn> allColumns) {
            this.row = row;
            this.output = output;
            this.rowNo = rowNo;
            this.priority = priority;
            this.defaultRow = defaultRow;
            this.index = index;
            this.conditions = conditions;
            this.conditionDocuments = conditionDocuments;
            this.columns = columns;
            this.variables = variables;
            this.allColumns = allColumns;
        }

        private Map<String, Object> row() {
            return row;
        }

        private Map<String, Object> output() {
            return output;
        }

        private int rowNo() {
            return rowNo;
        }

        private int priority() {
            return priority;
        }

        private boolean defaultRow() {
            return defaultRow;
        }

        private int index() {
            return index;
        }

        private List<MatrixColumn> columns() {
            return allColumns;
        }

        private List<String> variables() {
            return variables;
        }

        private List<Object> conditionDocuments() {
            return conditionDocuments;
        }

        private List<Condition> conditions() {
            return conditions;
        }

        private boolean matches(Map<String, Object> variables) {
            ConditionEvaluator evaluator = new ConditionEvaluator();
            for (Condition condition : conditions) {
                if (!evaluator.evaluate(condition, variables)) {
                    return false;
                }
            }
            return true;
        }
    }

    private record Branch(Object target, Map<String, Object> output) {
    }
}
