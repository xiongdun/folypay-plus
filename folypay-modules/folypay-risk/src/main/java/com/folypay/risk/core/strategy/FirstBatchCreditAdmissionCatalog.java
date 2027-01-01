package com.folypay.risk.core.strategy;

import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.Condition;
import com.folypay.risk.core.rule.ConditionCanonicalizer;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.LogicalCondition;
import com.folypay.risk.core.rule.LogicalOperator;
import com.folypay.risk.core.rule.ValueType;
import com.folypay.risk.core.variable.CoreVariableCatalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * 现金消费贷与消费分期首批准入资产：冻结变量集、A 卡评分卡、分层处置策略与影子发布元数据。
 */
public final class FirstBatchCreditAdmissionCatalog {

    public static final String VARIABLE_SET_CODE = "CREDIT_ADMISSION_VARIABLES";
    public static final String VARIABLE_SET_NAME = "现金消费贷与消费分期首批准入变量集";
    public static final String VARIABLE_SET_VERSION = CoreVariableCatalog.INITIAL_VERSION;
    /** 合并反欺诈变量后的授信冻结变量集新版本。 */
    public static final String MERGED_VARIABLE_SET_VERSION = "V2";
    public static final String STRATEGY_CODE = "CREDIT_DEFAULT";
    public static final String SCENE_CODE = "CREDIT";
    public static final String BASELINE_VERSION = "V1";
    public static final String STRATEGY_VERSION = "V2";
    /** 含反欺诈阶段的授信策略新版本。 */
    public static final String STAGED_STRATEGY_VERSION = "V3";
    public static final String STAGED_SHADOW_RELEASE_NO = "REL-CREDIT-ADMISSION-V3-FRAUD-STAGE-SHADOW";
    public static final String SHADOW_RELEASE_NO = "REL-CREDIT-ADMISSION-V2-SHADOW";
    public static final String ENGINE_VERSION = "ENGINE-1";
    public static final String MODEL_CODE = "CREDIT_A_CARD";
    public static final String MODEL_NAME = "授信准入A卡评分卡";
    public static final String MODEL_PURPOSE = "CREDIT_ADMISSION";
    public static final String MODEL_VERSION = "V1";
    public static final String ARTIFACT_TYPE = "SCORECARD_JSON";
    public static final String MODEL_ARTIFACT_URI = "db://models/CREDIT_A_CARD/V1";
    public static final String STRATEGY_ARTIFACT_URI = "db://strategies/CREDIT_DEFAULT/V2";
    public static final String YDEF_CODE = "CREDIT_ADMISSION_DEFAULT";
    public static final String YDEF_NAME = "授信准入首逾表现定义";
    public static final String YDEF_VERSION = "V1";
    public static final String DEGRADE_POLICY_JSON = "{\"degradePath\":\"FAIL\"}";
    public static final List<String> MODEL_INPUT_VARIABLES = List.of(
        "bureau_score", "debt_to_income_ratio", "recent_apply_count_30d", "recent_apply_amount_30d",
        "multi_institution_count_30d", "device_risk_score");

    private static final String MUTEX_GROUP = "ADMISSION_RULES";
    private static final List<VariablePolicy> VARIABLE_POLICIES = List.of(
        new VariablePolicy("applyAmount", "Y", "MANUAL"),
        new VariablePolicy("productType", "Y", "MANUAL"),
        new VariablePolicy("riskAmountLimit", "N", "CONTINUE"),
        new VariablePolicy("baseRate", "N", "CONTINUE"),
        new VariablePolicy("riskPremium", "N", "CONTINUE"),
        new VariablePolicy("monthlyDebt", "N", "CONTINUE"),
        new VariablePolicy("monthlyIncome", "N", "CONTINUE"),
        new VariablePolicy("monthlyInstallment", "N", "CONTINUE"),
        new VariablePolicy("recent_apply_count_7d", "N", "CONTINUE"),
        new VariablePolicy("recent_apply_count_30d", "N", "CONTINUE"),
        new VariablePolicy("recent_apply_count_90d", "N", "CONTINUE"),
        new VariablePolicy("recent_apply_amount_30d", "N", "CONTINUE"),
        new VariablePolicy("recent_apply_avg_per_day_30d", "N", "CONTINUE"),
        new VariablePolicy("debt_to_income_ratio", "N", "CONTINUE"),
        new VariablePolicy("installment_income_ratio", "N", "CONTINUE"),
        new VariablePolicy("bureau_score", "N", "CONTINUE"),
        new VariablePolicy("blacklist_hit", "N", "CONTINUE"),
        new VariablePolicy("device_risk_score", "N", "CONTINUE"),
        new VariablePolicy("multi_institution_count_30d", "N", "CONTINUE"));

    private static final String SCORECARD_JSON = """
        {
          "baseScore": 300,
          "scale": 2,
          "roundingMode": "HALF_UP",
          "variables": [
            {
              "code": "bureau_score",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_BUREAU_SCORE"},
              "bins": [
                {"code": "BUREAU_LT_550", "upper": 550, "score": 0, "reasonCode": "BUREAU_LOW"},
                {"code": "BUREAU_550_600", "lower": 550, "upper": 600, "score": 30, "reasonCode": "BUREAU_FAIR"},
                {"code": "BUREAU_600_650", "lower": 600, "upper": 650, "score": 60, "reasonCode": "BUREAU_GOOD"},
                {"code": "BUREAU_650_700", "lower": 650, "upper": 700, "score": 90, "reasonCode": "BUREAU_VERY_GOOD"},
                {"code": "BUREAU_GE_700", "lower": 700, "score": 120, "reasonCode": "BUREAU_EXCELLENT"}
              ]
            },
            {
              "code": "debt_to_income_ratio",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 40, "reasonCode": "MISSING_DTI"},
              "bins": [
                {"code": "DTI_LT_020", "upper": 0.20, "score": 80, "reasonCode": "DTI_LOW"},
                {"code": "DTI_020_035", "lower": 0.20, "upper": 0.35, "score": 60, "reasonCode": "DTI_ACCEPTABLE"},
                {"code": "DTI_035_045", "lower": 0.35, "upper": 0.45, "score": 40, "reasonCode": "DTI_MEDIUM"},
                {"code": "DTI_045_060", "lower": 0.45, "upper": 0.60, "score": 10, "reasonCode": "DTI_HIGH"},
                {"code": "DTI_GE_060", "lower": 0.60, "score": 0, "reasonCode": "DTI_SEVERE"}
              ]
            },
            {
              "code": "recent_apply_count_30d",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_RECENT_APPLY"},
              "bins": [
                {"code": "APPLY_30D_0", "upper": 1, "score": 50, "reasonCode": "APPLY_STABLE"},
                {"code": "APPLY_30D_1_3", "lower": 1, "upper": 3, "score": 40, "reasonCode": "APPLY_NORMAL"},
                {"code": "APPLY_30D_3_6", "lower": 3, "upper": 6, "score": 20, "reasonCode": "APPLY_FREQUENT"},
                {"code": "APPLY_30D_GE_6", "lower": 6, "score": 0, "reasonCode": "APPLY_EXCESSIVE"}
              ]
            },
            {
              "code": "recent_apply_amount_30d",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 10, "reasonCode": "MISSING_RECENT_AMOUNT"},
              "bins": [
                {"code": "APPLY_AMOUNT_LT_5000", "upper": 5000, "score": 50, "reasonCode": "APPLY_AMOUNT_LOW"},
                {"code": "APPLY_AMOUNT_5000_15000", "lower": 5000, "upper": 15000, "score": 30, "reasonCode": "APPLY_AMOUNT_MEDIUM"},
                {"code": "APPLY_AMOUNT_15000_30000", "lower": 15000, "upper": 30000, "score": 10, "reasonCode": "APPLY_AMOUNT_HIGH"},
                {"code": "APPLY_AMOUNT_GE_30000", "lower": 30000, "score": 0, "reasonCode": "APPLY_AMOUNT_EXCESSIVE"}
              ]
            },
            {
              "code": "multi_institution_count_30d",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 10, "reasonCode": "MISSING_MULTI_BORROWING"},
              "bins": [
                {"code": "MULTI_LT_2", "upper": 2, "score": 50, "reasonCode": "MULTI_LOW"},
                {"code": "MULTI_2_4", "lower": 2, "upper": 4, "score": 20, "reasonCode": "MULTI_MEDIUM"},
                {"code": "MULTI_GE_4", "lower": 4, "score": 0, "reasonCode": "MULTI_HIGH"}
              ]
            },
            {
              "code": "device_risk_score",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 10, "reasonCode": "MISSING_DEVICE_SCORE"},
              "bins": [
                {"code": "DEVICE_LT_20", "upper": 20, "score": 50, "reasonCode": "DEVICE_LOW"},
                {"code": "DEVICE_20_50", "lower": 20, "upper": 50, "score": 20, "reasonCode": "DEVICE_MEDIUM"},
                {"code": "DEVICE_GE_50", "lower": 50, "score": 0, "reasonCode": "DEVICE_HIGH"}
              ]
            }
          ],
          "grades": [
            {"grade": "D", "upper": 520},
            {"grade": "C", "lower": 520, "upper": 580},
            {"grade": "B", "lower": 580, "upper": 640},
            {"grade": "A", "lower": 640}
          ]
        }
        """;

    private FirstBatchCreditAdmissionCatalog() {
    }

    public static List<VariablePolicy> variablePolicies() {
        return VARIABLE_POLICIES;
    }

    public static List<String> variableCodes() {
        return VARIABLE_POLICIES.stream().map(VariablePolicy::code).toList();
    }

    public static String scorecardJson() {
        return SCORECARD_JSON;
    }

    /** 候选版本对全部模型输入显式要求非缺失；缺失时模型失败并按策略节点配置转人工。 */
    public static String candidateScorecardJsonStrictMissing() {
        JsonMapper mapper = JsonMapper.builder().build();
        ObjectNode root = (ObjectNode) mapper.readTree(SCORECARD_JSON);
        for (JsonNode node : root.path("variables")) {
            ObjectNode variable = (ObjectNode) node;
            if (MODEL_INPUT_VARIABLES.contains(variable.path("code").asText())) {
                ObjectNode missing = (ObjectNode) variable.path("missing");
                missing.put("action", "FAIL");
                missing.remove("score");
            }
        }
        return mapper.writeValueAsString(root);
    }

    public static StrategyDefinition strategyDefinition(String strategyCode, String versionNo, Long modelVersionId) {
        if (modelVersionId == null) {
            throw new IllegalArgumentException("A卡评分卡模型版本ID不能为空");
        }
        return new StrategyDefinition(strategyCode, versionNo, "A_CARD_SCORE",
            creditStageNodes(false, modelVersionId), creditStageEdges());
    }

    /**
     * 生成内嵌反欺诈阶段与授信阶段的单一授信策略定义：先执行反欺诈阶段，仅反欺诈结论为 PASS
     * 时通过门控进入授信阶段（A 卡、额度、定价与准入规则）。
     *
     * @param strategyCode        策略编码
     * @param versionNo           策略版本
     * @param aCardModelVersionId 已批准 A 卡固定模型版本ID
     * @param fraudModelVersionId 已批准反欺诈评分卡固定模型版本ID
     * @return 含 FRAUD 阶段与 CREDIT 门控阶段的策略定义
     */
    public static StrategyDefinition strategyDefinition(String strategyCode, String versionNo,
                                                        Long aCardModelVersionId, Long fraudModelVersionId) {
        if (aCardModelVersionId == null) {
            throw new IllegalArgumentException("A卡评分卡模型版本ID不能为空");
        }
        String code = strategyCode == null || strategyCode.isBlank() ? STRATEGY_CODE : strategyCode.trim();
        String version = versionNo == null || versionNo.isBlank() ? STRATEGY_VERSION : versionNo.trim();
        List<StrategyNode> nodes = new ArrayList<>(FraudScriptCatalog.stageNodes(fraudModelVersionId));
        nodes.addAll(creditStageNodes(true, aCardModelVersionId));
        List<StrategyEdge> edges = new ArrayList<>(FraudScriptCatalog.stageEdges());
        edges.addAll(creditStageEdges());
        return new StrategyDefinition(code, version, FraudScriptCatalog.LIST_NODE_ID, nodes, edges,
            List.of(FraudScriptCatalog.stageDeclaration(),
                StrategyStage.gated(CREDIT_STAGE_CODE, FraudScriptCatalog.STAGE_CODE, List.of("PASS"))));
    }

    public static final String CREDIT_STAGE_CODE = "CREDIT";

    private static List<StrategyNode> creditStageNodes(boolean staged, Long modelVersionId) {
        StrategyNode model = node(staged, "A_CARD_SCORE", "MODEL", Map.of(
            "modelVersionId", modelVersionId,
            "inputVariables", MODEL_INPUT_VARIABLES,
            "scoreTarget", "RISK",
            "action", "NONE",
            "onFailure", "MANUAL"));
        StrategyNode limit = node(staged, "LIMIT", "LIMIT", Map.of(
            "amountVariable", "applyAmount",
            "limitVariable", "riskAmountLimit"));
        StrategyNode pricing = node(staged, "PRICING", "PRICING", Map.of(
            "baseRateVariable", "baseRate",
            "riskPremiumVariable", "riskPremium"));
        StrategyNode rules = node(staged, "ADMISSION_RULES", "RULE_SET", Map.of("rules", rules()));
        return List.of(model, limit, pricing, rules);
    }

    private static StrategyNode node(boolean staged, String nodeId, String nodeType, Map<String, Object> config) {
        return staged ? StrategyNode.staged(nodeId, nodeType, config, CREDIT_STAGE_CODE)
            : new StrategyNode(nodeId, nodeType, config);
    }

    private static List<StrategyEdge> creditStageEdges() {
        return List.of(StrategyEdge.between("A_CARD_SCORE", "LIMIT"),
            StrategyEdge.between("LIMIT", "PRICING"),
            StrategyEdge.between("PRICING", "ADMISSION_RULES"));
    }

    private static List<Map<String, Object>> rules() {
        List<Map<String, Object>> rules = new ArrayList<>();
        rules.add(rule("REJECT_INVALID_AMOUNT", "申请金额无效拒绝", 100, true,
            ComparisonCondition.of("applyAmount", ValueType.DECIMAL, ConditionOperator.LE, "0"),
            "REJECT", "INVALID_APPLY_AMOUNT", null, null));
        rules.add(rule("REJECT_BLACKLIST", "外部黑名单命中拒绝", 95, true,
            ComparisonCondition.of("blacklist_hit", ValueType.BOOLEAN, ConditionOperator.EQ, true),
            "REJECT", "BLACKLIST_HIT", null, null));
        rules.add(rule("REJECT_SEVERE_DEVICE", "高危设备拒绝", 90, true,
            ComparisonCondition.of("device_risk_score", ValueType.DECIMAL, ConditionOperator.GE, "80"),
            "REJECT", "DEVICE_HIGH_RISK", null, null));
        rules.add(rule("REJECT_HIGH_DTI", "月供收入比过高拒绝", 85, true,
            ComparisonCondition.of("debt_to_income_ratio", ValueType.DECIMAL, ConditionOperator.GT, "0.60"),
            "REJECT", "DEBT_TO_INCOME_TOO_HIGH", null, null));
        rules.add(rule("REJECT_INSTALLMENT_INCOME_RATIO", "分期月供收入比过高拒绝", 80, true,
            LogicalCondition.of(LogicalOperator.ALL,
                ComparisonCondition.of("productType", ValueType.STRING, ConditionOperator.EQ, "INSTALLMENT"),
                ComparisonCondition.of("installment_income_ratio", ValueType.DECIMAL,
                    ConditionOperator.GT, "0.60")),
            "REJECT", "INSTALLMENT_INCOME_TOO_HIGH", null, null));
        rules.add(rule("STEP_UP_MULTI_BORROWING", "多头或高频申请升级核验", 75, false,
            LogicalCondition.of(LogicalOperator.ANY,
                ComparisonCondition.of("multi_institution_count_30d", ValueType.DECIMAL,
                    ConditionOperator.GE, "4"),
                ComparisonCondition.of("recent_apply_count_30d", ValueType.DECIMAL,
                    ConditionOperator.GE, "6")),
            "MANUAL", "MULTI_BORROWING_STEP_UP",
            List.of(disposition("STEP_UP", 10, "多头或高频申请需活体与人脸核验",
                Map.of("requiredVerifications", List.of("LIVENESS", "FACE_MATCH")))), null));
        rules.add(rule("APPROVE_LOW_AMOUNT_HIGH_DTI", "较高月供收入比小额短期通过", 70, false,
            LogicalCondition.of(LogicalOperator.ALL,
                ComparisonCondition.of("debt_to_income_ratio", ValueType.DECIMAL, ConditionOperator.GT, "0.45"),
                ComparisonCondition.of("debt_to_income_ratio", ValueType.DECIMAL, ConditionOperator.LE, "0.60")),
            "PASS", "HIGH_DTI_LOW_AMOUNT",
            List.of(disposition("APPROVE_LOW_AMOUNT", 20, "较高月供收入比仅批准小额短期",
                Map.of("parameters", Map.of("amount", new BigDecimal("3000"), "term", 6)))),
            suggestion(new BigDecimal("3000"), 6)));
        rules.add(rule("REDUCE_LIMIT_INSTALLMENT_RATIO", "分期月供收入比偏高降额", 65, false,
            LogicalCondition.of(LogicalOperator.ALL,
                ComparisonCondition.of("productType", ValueType.STRING, ConditionOperator.EQ, "INSTALLMENT"),
                ComparisonCondition.of("installment_income_ratio", ValueType.DECIMAL,
                    ConditionOperator.GT, "0.35"),
                ComparisonCondition.of("installment_income_ratio", ValueType.DECIMAL,
                    ConditionOperator.LE, "0.60")),
            "PASS", "INSTALLMENT_RATIO_REDUCE_LIMIT",
            List.of(disposition("REDUCE_LIMIT", 20, "分期月供收入比偏高降额至4000",
                Map.of("parameters", Map.of("amount", new BigDecimal("4000"), "term", 12)))),
            suggestion(new BigDecimal("4000"), 12)));
        rules.add(rule("SHORTEN_TERM_CASH_FREQUENT", "现金贷近期高频申请缩短期限", 60, false,
            LogicalCondition.of(LogicalOperator.ALL,
                ComparisonCondition.of("productType", ValueType.STRING, ConditionOperator.EQ, "CASH"),
                ComparisonCondition.of("recent_apply_count_7d", ValueType.DECIMAL,
                    ConditionOperator.GE, "2")),
            "PASS", "RECENT_FREQUENT_SHORTEN_TERM",
            List.of(disposition("SHORTEN_TERM", 30, "近期高频申请期限缩短至3期",
                Map.of("parameters", Map.of("term", 3)))),
            suggestion(null, 3)));
        rules.add(rule("OBSERVE_WATCHLIST", "观察名单或低征信评分观察放行", 50, false,
            LogicalCondition.of(LogicalOperator.ANY,
                ComparisonCondition.of("device_risk_score", ValueType.DECIMAL, ConditionOperator.GE, "50"),
                ComparisonCondition.of("bureau_score", ValueType.DECIMAL, ConditionOperator.LT, "550")),
            "PASS", "WATCHLIST_OBSERVE",
            List.of(disposition("OBSERVE", 40, "命中观察条件需持续监控", Map.of())), null));
        rules.add(rule("PASS_PRIME", "优质客户标准通过", 40, false,
            LogicalCondition.of(LogicalOperator.ALL,
                ComparisonCondition.set("productType", ValueType.STRING, ConditionOperator.IN,
                    List.of("CASH", "INSTALLMENT")),
                ComparisonCondition.of("blacklist_hit", ValueType.BOOLEAN, ConditionOperator.EQ, false),
                ComparisonCondition.of("bureau_score", ValueType.DECIMAL, ConditionOperator.GE, "600"),
                ComparisonCondition.of("debt_to_income_ratio", ValueType.DECIMAL,
                    ConditionOperator.LE, "0.45"),
                ComparisonCondition.of("device_risk_score", ValueType.DECIMAL, ConditionOperator.LT, "50"),
                ComparisonCondition.of("recent_apply_count_30d", ValueType.DECIMAL,
                    ConditionOperator.LE, "5"),
                ComparisonCondition.of("multi_institution_count_30d", ValueType.DECIMAL,
                    ConditionOperator.LE, "3")),
            "PASS", "PRIME_PASS", null, null));
        Map<String, Object> fallback = new LinkedHashMap<>();
        fallback.put("ruleCode", "MANUAL_REVIEW_FALLBACK");
        fallback.put("ruleName", "未命中规则转人工复核");
        fallback.put("priority", 10);
        fallback.put("mutexGroup", MUTEX_GROUP);
        fallback.put("wildcard", true);
        fallback.put("action", "MANUAL");
        fallback.put("reasonCode", "EXPLICIT_REVIEW");
        rules.add(fallback);
        return List.copyOf(rules);
    }

    private static Map<String, Object> rule(String ruleCode, String ruleName, int priority, boolean hardStop,
                                            Condition condition, String action, String reasonCode,
                                            List<Map<String, Object>> dispositions, Map<String, Object> extra) {
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("ruleCode", ruleCode);
        rule.put("ruleName", ruleName);
        rule.put("priority", priority);
        rule.put("mutexGroup", MUTEX_GROUP);
        if (hardStop) {
            rule.put("hardStopFlag", true);
        }
        rule.put("condition", ConditionCanonicalizer.canonicalize(condition));
        rule.put("action", action);
        rule.put("reasonCode", reasonCode);
        if (dispositions != null && !dispositions.isEmpty()) {
            rule.put("dispositions", dispositions);
        }
        if (extra != null) {
            rule.putAll(extra);
        }
        return rule;
    }

    private static Map<String, Object> disposition(String code, int priority, String description,
                                                   Map<String, Object> extra) {
        Map<String, Object> disposition = new LinkedHashMap<>();
        disposition.put("code", code);
        disposition.put("priority", priority);
        disposition.put("description", description);
        if (extra != null) {
            disposition.putAll(extra);
        }
        return disposition;
    }

    private static Map<String, Object> suggestion(BigDecimal amount, Integer term) {
        Map<String, Object> suggestion = new LinkedHashMap<>();
        if (amount != null) {
            suggestion.put("suggestAmount", amount);
        }
        if (term != null) {
            suggestion.put("suggestTerm", term);
        }
        return suggestion;
    }

    /** 准入变量集策略：冻结、必填与缺失路径。 */
    public record VariablePolicy(String code, String requiredFlag, String missingPolicy) {
    }
}
