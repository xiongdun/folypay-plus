package com.folypay.risk.core.strategy;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.core.decision.DecisionOutcome;
import com.folypay.risk.core.decision.DecisionVersion;
import com.folypay.risk.core.decision.RiskAssessment;
import com.folypay.risk.core.model.ModelExecutionResult;
import com.folypay.risk.core.rule.Condition;
import com.folypay.risk.core.rule.ConditionEvaluator;
import com.folypay.risk.domain.RiskDecisionRuleHit;
import com.folypay.risk.domain.vo.RiskListEntryVo;
import com.folypay.risk.enums.FinalFlag;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 在线与确定性回放共用的真实策略节点评估器，不包含固定评分或默认通过逻辑。
 */
@Component
public class StrategyAssessmentEvaluator {

    private final StrategyDefinitionCodec strategyCodec;
    private final JsonMapper jsonMapper;
    private final ConditionEvaluator conditionEvaluator = new ConditionEvaluator();

    public StrategyAssessmentEvaluator(StrategyDefinitionCodec strategyCodec, JsonMapper jsonMapper) {
        this.strategyCodec = strategyCodec;
        this.jsonMapper = jsonMapper;
    }

    /** 执行规则集或决策表，仅返回实际命中的规则。 */
    public List<RiskDecisionRuleHit> evaluateRules(StrategyNode node, Map<String, Object> variables,
                                                   DecisionVersion version, AssessmentBuilder assessment) {
        List<RiskDecisionRuleHit> hits = new ArrayList<>();
        for (Map<String, Object> rule : rules(node.configuration())) {
            Object configuredCondition = rule.get("condition");
            if (configuredCondition == null) {
                throw new ServiceException("策略规则缺少结构化条件: " + node.nodeId());
            }
            Condition condition = configuredCondition instanceof Condition typed ? typed
                : strategyCodec.parseCondition(configuredCondition);
            if (!conditionEvaluator.evaluate(condition, variables)) {
                continue;
            }
            String action = action(rule.get("action"), "规则命中缺少动作: " + node.nodeId());
            String reasonCode = text(rule.get("reasonCode"), action);
            RiskDecisionRuleHit hit = new RiskDecisionRuleHit();
            hit.setRuleCode(text(rule.get("ruleCode"), node.nodeId() + "_" + (hits.size() + 1)));
            hit.setRuleName(text(rule.get("ruleName"), hit.getRuleCode()));
            hit.setRuleVersion(version.strategyVersion());
            hit.setRuleSetCode(text(rule.get("ruleSetCode"), node.nodeId()));
            hit.setRuleArtifactHash(version.ruleArtifactVersion());
            hit.setConditionExpr(jsonMapper.writeValueAsString(configuredCondition));
            hit.setHitFlag(FinalFlag.Y.getCode());
            hit.setHitResult(action);
            hit.setReasonCode(reasonCode);
            hit.setEvidenceData(jsonMapper.writeValueAsString(rule));
            hit.setHardStopFlag(text(rule.get("hardStopFlag"), FinalFlag.N.getCode()));
            hit.setOverrideAllowedFlag(text(rule.get("overrideAllowedFlag"), FinalFlag.Y.getCode()));
            hit.setHitTime(LocalDateTime.now());
            hits.add(hit);
            assessment.action(action, reasonCode);
            assessment.values(rule);
        }
        return List.copyOf(hits);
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
            hit.setHardStopFlag("BLACK".equals(entry.getListType()) ? FinalFlag.Y.getCode() : FinalFlag.N.getCode());
            hit.setOverrideAllowedFlag("BLACK".equals(entry.getListType()) ? FinalFlag.N.getCode() : FinalFlag.Y.getCode());
            hit.setHitTime(LocalDateTime.now());
            hits.add(hit);
            if (!"NONE".equals(action)) {
                assessment.action(action, entry.getReasonCode());
            }
        }
        return List.copyOf(hits);
    }

    /** 回放时应用原决策已保存的真实名单动作，不查询当前名单。 */
    public void applyExistingHits(List<RiskDecisionRuleHit> hits, AssessmentBuilder assessment) {
        for (RiskDecisionRuleHit hit : hits) {
            if (FinalFlag.Y.getCode().equals(hit.getHitFlag())) {
                assessment.action(action(hit.getHitResult(), "历史名单命中缺少动作"), hit.getReasonCode());
            }
        }
    }

    /** 应用一次已经真实执行的模型结果，多个模型分别保留分数与原因。 */
    public void applyModel(StrategyNode node, ModelExecutionResult result, AssessmentBuilder assessment) {
        Map<String, Object> configuration = node.configuration();
        String target = text(configuration.get("scoreTarget"), "RISK");
        if ("FRAUD".equalsIgnoreCase(target)) {
            assessment.fraudScore = result.score();
        } else {
            assessment.riskScore = result.score();
        }
        assessment.riskGrade = result.grade();
        result.reasonCodes().forEach(assessment.reasonCodes::add);
        Object action = configuration.get("action");
        if (action != null && !"NONE".equals(action.toString())) {
            assessment.action(action(action, "模型节点动作非法"), text(configuration.get("reasonCode"),
                result.reasonCodes().isEmpty() ? "MODEL_EVALUATED" : result.reasonCodes().getFirst()));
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
            assessment.suggestAmount = (limit == null ? requested : requested.min(limit))
                .setScale(2, RoundingMode.HALF_UP);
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
        assessment.suggestRate = safeBase.add(safePremium).setScale(6, RoundingMode.HALF_UP);
    }

    /** 应用已批准的名单或模型降级路径，不生成虚假命中或模型成功记录。 */
    public void degrade(AssessmentBuilder assessment, String action, String reasonCode) {
        assessment.action(action(action, "降级路径不能为空"), reasonCode);
    }

    /** 无显式通过、拒绝或人工动作时进入人工路径，而非默认通过。 */
    public RiskAssessment complete(AssessmentBuilder assessment) {
        if (assessment.outcome == null) {
            assessment.action("MANUAL", "NO_RULE_HIT");
        }
        return new RiskAssessment(assessment.outcome, assessment.riskScore, assessment.fraudScore,
            assessment.riskGrade, assessment.suggestAmount, assessment.suggestRate,
            List.copyOf(assessment.reasonCodes));
    }

    /** 创建一次策略执行独立的结果累加器。 */
    public AssessmentBuilder builder() {
        return new AssessmentBuilder();
    }

    /** 按严重度保留动作，并收集所有真实执行原因。 */
    public static final class AssessmentBuilder {
        private DecisionOutcome outcome;
        private int outcomePriority = -1;
        private BigDecimal riskScore;
        private BigDecimal fraudScore;
        private String riskGrade;
        private BigDecimal suggestAmount;
        private BigDecimal suggestRate;
        private final Set<String> reasonCodes = new LinkedHashSet<>();

        private void action(String action, String reasonCode) {
            DecisionOutcome candidate = DecisionOutcome.valueOf(action);
            if (candidate == DecisionOutcome.FAIL) {
                throw new ServiceException("技术失败不能作为策略动作");
            }
            int priority = priority(candidate);
            if (priority >= outcomePriority) {
                outcome = candidate;
                outcomePriority = priority;
            }
            if (StringUtils.isNotBlank(reasonCode)) {
                reasonCodes.add(reasonCode);
            }
        }

        private void values(Map<String, Object> rule) {
            riskScore = decimal(rule.get("riskScore"), riskScore);
            fraudScore = decimal(rule.get("fraudScore"), fraudScore);
            riskGrade = text(rule.get("riskGrade"), riskGrade);
            suggestAmount = decimal(rule.get("suggestAmount"), suggestAmount);
            suggestRate = decimal(rule.get("suggestRate"), suggestRate);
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

    private String action(Object value, String message) {
        String action = text(value, null);
        if (action == null) {
            throw new ServiceException(message);
        }
        try {
            return DecisionOutcome.valueOf(action).name();
        } catch (IllegalArgumentException exception) {
            throw new ServiceException("不支持的策略动作: " + action, exception);
        }
    }

    private static String text(Object value, String defaultValue) {
        return value == null || StringUtils.isBlank(value.toString()) ? defaultValue : value.toString();
    }
}
