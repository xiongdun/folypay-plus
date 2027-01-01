package com.folypay.risk.core.strategy;

import com.folypay.risk.api.domain.FraudSignalCodes;
import com.folypay.risk.core.rule.ComparisonCondition;
import com.folypay.risk.core.rule.Condition;
import com.folypay.risk.core.rule.ConditionCanonicalizer;
import com.folypay.risk.core.rule.ConditionOperator;
import com.folypay.risk.core.rule.LogicalCondition;
import com.folypay.risk.core.rule.LogicalOperator;
import com.folypay.risk.core.rule.ValueType;
import com.folypay.risk.service.RelationVariableCodes;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 六类欺诈剧本的规则模板、信号契约与策略定义。
 *
 * <p>反欺诈策略以 {@code decisionDomain=FRAUD} 复用统一策略引擎，按剧本输出独立规则集、原因码与证据；
 * 证据快照只采集聚合值、标志、数量与哈希引用，不保存明文敏感信息。</p>
 */
public final class FraudScriptCatalog {

    public static final String STRATEGY_CODE = "FRAUD_DEFAULT";
    public static final String SCENE_CODE = "FRAUD";
    public static final String STAGE_CODE = "FRAUD";
    public static final String DECISION_DOMAIN = "FRAUD";
    public static final String STRATEGY_VERSION = "V1";
    /** 仅以关键可得信号判定完整性的反欺诈在线版本。 */
    public static final String STRATEGY_VERSION_V2 = "V2";
    public static final String ENGINE_VERSION = "ENGINE-1";
    public static final String DEGRADE_POLICY_JSON = "{\"degradePath\":\"MANUAL\"}";
    public static final String VERDICT_NODE_ID = "FRAUD_VERDICT";
    public static final String LIST_NODE_ID = "FRAUD_LIST";
    public static final String MODEL_NODE_ID = "FRAUD_SCORE_MODEL";
    public static final String SCRIPT_NODE_PREFIX = "FRAUD_SCRIPT_";
    public static final String NO_HIT_REASON_CODE = "FRAUD_NO_HIT";
    public static final String DATA_INCOMPLETE_REASON_CODE = "FRAUD_DATA_INCOMPLETE";
    public static final String FRAUD_SCORE_HIGH_REASON_CODE = "FRAUD_SCORE_HIGH";
    public static final String MANUAL_REVIEW_CODE = "MANUAL_REVIEW";
    public static final String GANG_DOWNGRADE_CODE = "GANG_DOWNGRADE";
    public static final String REJECT_DISPOSITION_CODE = "REJECT";

    public static final String SCRIPT_IDENTITY_IMPERSONATION = "IDENTITY_IMPERSONATION";
    public static final String SCRIPT_DOCUMENT_PACKAGING = "DOCUMENT_PACKAGING";
    public static final String SCRIPT_AGENCY_PROXY = "AGENCY_PROXY";
    public static final String SCRIPT_GANG = "GANG";
    public static final String SCRIPT_HARVESTING = "HARVESTING";
    public static final String SCRIPT_INSIDER_COLLUSION = "INSIDER_COLLUSION";

    public static final String SIGNAL_IDENTITY_MISMATCH_FLAG = FraudSignalCodes.IDENTITY_MISMATCH_FLAG;
    public static final String SIGNAL_IDENTITY_HISTORY_FRAUD_COUNT = FraudSignalCodes.IDENTITY_HISTORY_FRAUD_COUNT;
    public static final String SIGNAL_FACE_VERIFICATION_FAILED = FraudSignalCodes.FACE_VERIFICATION_FAILED;
    public static final String SIGNAL_FACE_VERIFICATION_BOUNDARY = FraudSignalCodes.FACE_VERIFICATION_BOUNDARY;
    public static final String SIGNAL_IDENTITY_MISMATCH_FIELDS = FraudSignalCodes.IDENTITY_MISMATCH_FIELDS;
    public static final String SIGNAL_IDENTITY_MISMATCH_SOURCES = FraudSignalCodes.IDENTITY_MISMATCH_SOURCES;
    public static final String SIGNAL_KYC_PROVIDER = FraudSignalCodes.KYC_PROVIDER;
    public static final String SIGNAL_KYC_THRESHOLD_VERSION = FraudSignalCodes.KYC_THRESHOLD_VERSION;
    public static final String SIGNAL_FACE_MATCH_SCORE = FraudSignalCodes.FACE_MATCH_SCORE;
    public static final String SIGNAL_LIVENESS_SCORE = FraudSignalCodes.LIVENESS_SCORE;
    public static final String SIGNAL_EMPLOYMENT_INFO_MISMATCH_FLAG = FraudSignalCodes.EMPLOYMENT_INFO_MISMATCH_FLAG;
    public static final String SIGNAL_INCOME_PROOF_MISMATCH_FLAG = FraudSignalCodes.INCOME_PROOF_MISMATCH_FLAG;
    public static final String SIGNAL_EMPLOYMENT_MISMATCH_FIELDS = FraudSignalCodes.EMPLOYMENT_MISMATCH_FIELDS;
    public static final String SIGNAL_INCOME_PROOF_MISMATCH_FIELDS = FraudSignalCodes.INCOME_PROOF_MISMATCH_FIELDS;
    public static final String SIGNAL_CONTACT_REUSE_COUNT = FraudSignalCodes.CONTACT_REUSE_COUNT;
    public static final String SIGNAL_CONTACT_REUSE_WINDOW_DAYS = FraudSignalCodes.CONTACT_REUSE_WINDOW_DAYS;
    public static final String SIGNAL_APPLICATION_DURATION_SECONDS = FraudSignalCodes.APPLICATION_DURATION_SECONDS;
    public static final String SIGNAL_FIELD_CHANGE_COUNT = FraudSignalCodes.FIELD_CHANGE_COUNT;
    public static final String SIGNAL_COPY_PASTE_COUNT = FraudSignalCodes.COPY_PASTE_COUNT;
    public static final String SIGNAL_BATCH_SUBMIT_FLAG = FraudSignalCodes.BATCH_SUBMIT_FLAG;
    public static final String SIGNAL_SHARED_RELATION_TYPES = FraudSignalCodes.SHARED_RELATION_TYPES;
    public static final String SIGNAL_SHARED_APPLY_COUNT_24H = FraudSignalCodes.SHARED_APPLY_COUNT_24H;
    public static final String SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D = FraudSignalCodes.SHORT_TERM_OVERDUE_COUNT_90D;
    public static final String SIGNAL_RECENT_OVERDUE_COUNT_30D = FraudSignalCodes.RECENT_OVERDUE_COUNT_30D;
    public static final String SIGNAL_NEW_CUSTOMER_FLAG = FraudSignalCodes.NEW_CUSTOMER_FLAG;
    public static final String SIGNAL_FIRST_LOAN_FLAG = FraudSignalCodes.FIRST_LOAN_FLAG;
    public static final String SIGNAL_APPLY_TO_LIMIT_RATIO = FraudSignalCodes.APPLY_TO_LIMIT_RATIO;
    public static final String SIGNAL_MULTI_CHANNEL_APPLY_24H = FraudSignalCodes.MULTI_CHANNEL_APPLY_24H;
    public static final String SIGNAL_INSIDER_CONFIRMED_FLAG = FraudSignalCodes.INSIDER_CONFIRMED_FLAG;
    public static final String SIGNAL_EMPLOYEE_PASS_RATE_DEVIATION = FraudSignalCodes.EMPLOYEE_PASS_RATE_DEVIATION;
    public static final String SIGNAL_EMPLOYEE_BAD_RATE_DEVIATION = FraudSignalCodes.EMPLOYEE_BAD_RATE_DEVIATION;
    public static final String SIGNAL_OFF_HOURS_OPERATION_COUNT_7D = FraudSignalCodes.OFF_HOURS_OPERATION_COUNT_7D;
    public static final String SIGNAL_CUSTOMER_CONCENTRATION_RATIO = FraudSignalCodes.CUSTOMER_CONCENTRATION_RATIO;
    public static final String SIGNAL_EMPLOYEE_REF_HASH = FraudSignalCodes.EMPLOYEE_REF_HASH;
    public static final String SIGNAL_STORE_REF_HASH = FraudSignalCodes.STORE_REF_HASH;
    public static final String SIGNAL_DEVICE_ENVIRONMENT_RISK_FLAG = FraudSignalCodes.DEVICE_ENVIRONMENT_RISK_FLAG;
    public static final String SIGNAL_DEVICE_ROOTED_FLAG = FraudSignalCodes.DEVICE_ROOTED_FLAG;
    public static final String SIGNAL_DEVICE_EMULATOR_FLAG = FraudSignalCodes.DEVICE_EMULATOR_FLAG;
    public static final String SIGNAL_DEVICE_PROXY_FLAG = FraudSignalCodes.DEVICE_PROXY_FLAG;
    public static final String SIGNAL_DEVICE_TAMPERED_FLAG = FraudSignalCodes.DEVICE_TAMPERED_FLAG;
    public static final String SIGNAL_DEVICE_HOOK_FLAG = FraudSignalCodes.DEVICE_HOOK_FLAG;
    public static final String SIGNAL_DEVICE_SENSOR_CONSISTENT_FLAG =
        FraudSignalCodes.DEVICE_SENSOR_CONSISTENT_FLAG;
    public static final String SIGNAL_DEVICE_RISK_SCORE = FraudSignalCodes.DEVICE_RISK_SCORE;

    /** V2 明确通过前必须取得的身份核验、设备风险和逾期信号。 */
    public static final List<String> CLEARANCE_REQUIRED_SIGNALS = List.of(
        SIGNAL_IDENTITY_MISMATCH_FLAG,
        SIGNAL_IDENTITY_HISTORY_FRAUD_COUNT,
        SIGNAL_FACE_VERIFICATION_FAILED,
        SIGNAL_FACE_VERIFICATION_BOUNDARY,
        SIGNAL_FACE_MATCH_SCORE,
        SIGNAL_LIVENESS_SCORE,
        SIGNAL_DEVICE_RISK_SCORE,
        SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D,
        SIGNAL_RECENT_OVERDUE_COUNT_30D);

    private static final List<FraudSignal> SIGNALS = signalsDefinition();
    private static final Map<String, FraudSignal> SIGNAL_INDEX = signalIndex();
    private static final List<FraudScriptTemplate> SCRIPTS = scriptsDefinition();

    private FraudScriptCatalog() {
    }

    /** 返回按执行顺序排列的六类欺诈剧本模板。 */
    public static List<FraudScriptTemplate> scripts() {
        return SCRIPTS;
    }

    /** 返回反欺诈信号契约，供变量接入与策略依赖校验复用。 */
    public static List<FraudSignal> signals() {
        return SIGNALS;
    }

    public static FraudSignal signal(String code) {
        FraudSignal signal = SIGNAL_INDEX.get(code);
        if (signal == null) {
            throw new IllegalArgumentException("未知反欺诈信号: " + code);
        }
        return signal;
    }

    public static Set<String> conditionVariables() {
        Set<String> variables = new LinkedHashSet<>();
        for (FraudScriptTemplate script : SCRIPTS) {
            for (FraudRuleTemplate rule : script.rules()) {
                collectConditionVariables(rule.condition(), variables);
            }
        }
        return Collections.unmodifiableSet(variables);
    }

    public static Set<String> evidenceVariables() {
        Set<String> variables = new LinkedHashSet<>();
        for (FraudScriptTemplate script : SCRIPTS) {
            variables.addAll(script.evidenceFields());
        }
        return Collections.unmodifiableSet(variables);
    }

    public static Set<String> referencedVariables() {
        Set<String> variables = new LinkedHashSet<>(conditionVariables());
        variables.addAll(evidenceVariables());
        return Collections.unmodifiableSet(variables);
    }

    public static StrategyDefinition strategyDefinition() {
        return strategyDefinition(STRATEGY_CODE, STRATEGY_VERSION);
    }

    public static StrategyDefinition strategyDefinition(String strategyCode, String versionNo) {
        String code = strategyCode == null || strategyCode.isBlank() ? STRATEGY_CODE : strategyCode.trim();
        String version = versionNo == null || versionNo.isBlank() ? STRATEGY_VERSION : versionNo.trim();
        List<StrategyNode> nodes = new ArrayList<>();
        List<StrategyEdge> edges = new ArrayList<>();
        String previous = null;
        for (FraudScriptTemplate script : SCRIPTS) {
            nodes.add(new StrategyNode(script.nodeId(), "RULE_SET", script.nodeConfiguration()));
            if (previous != null) {
                edges.add(StrategyEdge.between(previous, script.nodeId()));
            }
            previous = script.nodeId();
        }
        nodes.add(new StrategyNode(VERDICT_NODE_ID, "RULE_SET", verdictConfiguration(version)));
        edges.add(StrategyEdge.between(previous, VERDICT_NODE_ID));
        return new StrategyDefinition(code, version, SCRIPTS.getFirst().nodeId(), nodes, edges);
    }

    /**
     * 生成接入欺诈名单与欺诈评分卡模型的完整反欺诈策略：先查有效欺诈名单，再执行六类剧本、
     * 调用输出独立 {@code fraudScore} 的评分卡模型，最后合并明确通过与数据缺失转人工结论。
     *
     * @param strategyCode   策略编码
     * @param versionNo      策略版本
     * @param modelVersionId 已批准的反欺诈评分卡固定模型版本ID
     * @return 完整反欺诈策略定义
     */
    public static StrategyDefinition strategyDefinition(String strategyCode, String versionNo, Long modelVersionId) {
        if (modelVersionId == null) {
            throw new IllegalArgumentException("反欺诈评分卡模型版本ID不能为空");
        }
        String code = strategyCode == null || strategyCode.isBlank() ? STRATEGY_CODE : strategyCode.trim();
        String version = versionNo == null || versionNo.isBlank() ? STRATEGY_VERSION : versionNo.trim();
        List<StrategyNode> nodes = new ArrayList<>();
        List<StrategyEdge> edges = new ArrayList<>();
        nodes.add(new StrategyNode(LIST_NODE_ID, "LIST", listConfiguration()));
        String previous = LIST_NODE_ID;
        for (FraudScriptTemplate script : SCRIPTS) {
            nodes.add(new StrategyNode(script.nodeId(), "RULE_SET", script.nodeConfiguration()));
            edges.add(StrategyEdge.between(previous, script.nodeId()));
            previous = script.nodeId();
        }
        nodes.add(new StrategyNode(MODEL_NODE_ID, "MODEL", modelConfiguration(modelVersionId)));
        edges.add(StrategyEdge.between(previous, MODEL_NODE_ID));
        nodes.add(new StrategyNode(VERDICT_NODE_ID, "RULE_SET", verdictConfiguration(version)));
        edges.add(StrategyEdge.between(MODEL_NODE_ID, VERDICT_NODE_ID));
        return new StrategyDefinition(code, version, LIST_NODE_ID, nodes, edges);
    }

    /**
     * 生成归属反欺诈阶段的节点集合：欺诈名单、六类欺诈剧本、固定反欺诈评分卡模型与反欺诈结论规则。
     *
     * @param version        反欺诈结论规则版本（V2 起仅要求关键放行信号完整）
     * @param modelVersionId 已批准的反欺诈评分卡固定模型版本ID
     * @return 带阶段归属的不可变节点列表
     */
    public static List<StrategyNode> stageNodes(String version, Long modelVersionId) {
        if (modelVersionId == null) {
            throw new IllegalArgumentException("反欺诈评分卡模型版本ID不能为空");
        }
        String verdictVersion = version == null || version.isBlank() ? STRATEGY_VERSION_V2 : version.trim();
        List<StrategyNode> nodes = new ArrayList<>();
        nodes.add(StrategyNode.staged(LIST_NODE_ID, "LIST", listConfiguration(), STAGE_CODE));
        for (FraudScriptTemplate script : SCRIPTS) {
            nodes.add(StrategyNode.staged(script.nodeId(), "RULE_SET", script.nodeConfiguration(), STAGE_CODE));
        }
        nodes.add(StrategyNode.staged(MODEL_NODE_ID, "MODEL", modelConfiguration(modelVersionId), STAGE_CODE));
        nodes.add(StrategyNode.staged(VERDICT_NODE_ID, "RULE_SET", verdictConfiguration(verdictVersion),
            STAGE_CODE));
        return List.copyOf(nodes);
    }

    /** 使用默认反欺诈结论版本生成带阶段归属的反欺诈节点集合。 */
    public static List<StrategyNode> stageNodes(Long modelVersionId) {
        return stageNodes(STRATEGY_VERSION_V2, modelVersionId);
    }

    /** 返回反欺诈阶段内部节点顺序边（不包含跨阶段门控边）。 */
    public static List<StrategyEdge> stageEdges() {
        List<StrategyEdge> edges = new ArrayList<>();
        String previous = LIST_NODE_ID;
        for (FraudScriptTemplate script : SCRIPTS) {
            edges.add(StrategyEdge.between(previous, script.nodeId()));
            previous = script.nodeId();
        }
        edges.add(StrategyEdge.between(previous, MODEL_NODE_ID));
        edges.add(StrategyEdge.between(MODEL_NODE_ID, VERDICT_NODE_ID));
        return List.copyOf(edges);
    }

    /** 返回反欺诈阶段声明。 */
    public static StrategyStage stageDeclaration() {
        return StrategyStage.of(STAGE_CODE);
    }

    private static Map<String, Object> listConfiguration() {
        Map<String, Object> configuration = new LinkedHashMap<>();
        configuration.put("degradePath", "MANUAL");
        configuration.put("subjectType", "CUSTOMER");
        configuration.put("unavailablePolicy", "DEGRADE");
        configuration.put("unavailableAction", "MANUAL");
        return configuration;
    }

    private static Map<String, Object> modelConfiguration(Long modelVersionId) {
        Map<String, Object> configuration = new LinkedHashMap<>();
        configuration.put("modelVersionId", modelVersionId);
        configuration.put("inputVariables", FraudScorecardCatalog.MODEL_INPUT_VARIABLES);
        configuration.put("scoreTarget", "FRAUD");
        configuration.put("action", "NONE");
        configuration.put("onFailure", "MANUAL");
        configuration.put("degradePath", "MANUAL");
        configuration.put("scoreThreshold", FraudScorecardCatalog.HIGH_SCORE_THRESHOLD);
        configuration.put("thresholdAction", "MANUAL");
        configuration.put("thresholdReasonCode", FRAUD_SCORE_HIGH_REASON_CODE);
        return configuration;
    }

    private static Map<String, Object> verdictConfiguration(String version) {
        List<Condition> ruleConditions = new ArrayList<>();
        for (FraudScriptTemplate script : SCRIPTS) {
            for (FraudRuleTemplate rule : script.rules()) {
                ruleConditions.add(rule.condition());
            }
        }
        List<Condition> negated = new ArrayList<>();
        for (Condition condition : ruleConditions) {
            negated.add(LogicalCondition.of(LogicalOperator.NOT, condition));
        }
        List<Condition> passChildren = new ArrayList<>(negated);
        for (String code : conditionVariables().stream().sorted().toList()) {
            passChildren.add(ComparisonCondition.nullCheck(code, valueTypeOf(code),
                ConditionOperator.IS_NOT_NULL));
        }
        Condition missingCondition = new LogicalCondition(LogicalOperator.ALL, negated);
        if (STRATEGY_VERSION_V2.equals(version)) {
            // V2 只要求影响自动通过的关键信号完整；可选行为、关系和设备子标志缺失时不伪造命中。
            passChildren = new ArrayList<>(negated);
            List<Condition> missingCritical = new ArrayList<>();
            for (String code : CLEARANCE_REQUIRED_SIGNALS) {
                passChildren.add(ComparisonCondition.nullCheck(code, valueTypeOf(code),
                    ConditionOperator.IS_NOT_NULL));
                missingCritical.add(ComparisonCondition.nullCheck(code, valueTypeOf(code),
                    ConditionOperator.IS_NULL));
            }
            missingCondition = new LogicalCondition(LogicalOperator.ALL, List.of(
                new LogicalCondition(LogicalOperator.ALL, negated),
                new LogicalCondition(LogicalOperator.ANY, missingCritical)));
        }

        Map<String, Object> pass = verdictRule("FRAUD_CLEAR_PASS", "未命中反欺诈剧本且关键信号完整", 20,
            new LogicalCondition(LogicalOperator.ALL, passChildren), "PASS", NO_HIT_REASON_CODE);
        Map<String, Object> missing = verdictRule("FRAUD_DATA_INCOMPLETE", "未命中欺诈规则但关键信号缺失转人工", 10,
            missingCondition, "MANUAL", DATA_INCOMPLETE_REASON_CODE);
        Map<String, Object> configuration = new LinkedHashMap<>();
        configuration.put("degradePath", "MANUAL");
        configuration.put("verdict", true);
        configuration.put("rules", List.of(pass, missing));
        return configuration;
    }

    private static Map<String, Object> verdictRule(String ruleCode, String ruleName, int priority,
                                                   Condition condition, String action, String reasonCode) {
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("ruleCode", ruleCode);
        rule.put("ruleName", ruleName);
        rule.put("ruleSetCode", VERDICT_NODE_ID);
        rule.put("priority", priority);
        rule.put("mutexGroup", VERDICT_NODE_ID);
        rule.put("condition", ConditionCanonicalizer.canonicalize(condition));
        rule.put("action", action);
        rule.put("reasonCode", reasonCode);
        rule.put("evidenceFields", List.of());
        return rule;
    }

    private static List<FraudScriptTemplate> scriptsDefinition() {
        List<FraudScriptTemplate> scripts = new ArrayList<>();
        scripts.add(script(SCRIPT_IDENTITY_IMPERSONATION, "身份冒用",
            "证件、生物核验或历史欺诈记录表明申请人身份可能被他人冒用",
            List.of(
                rule("FRAUD_IDENTITY_HISTORY_CONFIRMED", "同一身份存在确认欺诈记录", 100, true,
                    ComparisonCondition.of(SIGNAL_IDENTITY_HISTORY_FRAUD_COUNT, ValueType.DECIMAL,
                        ConditionOperator.GE, "1"),
                    "REJECT", "FRAUD_IDENTITY_HISTORY_CONFIRMED",
                    List.of(SIGNAL_IDENTITY_HISTORY_FRAUD_COUNT, SIGNAL_IDENTITY_MISMATCH_FIELDS,
                        SIGNAL_IDENTITY_MISMATCH_SOURCES, SIGNAL_KYC_PROVIDER),
                    List.of(rejectDisposition("同一身份存在确认欺诈记录直接拒绝")), Map.of()),
                rule("FRAUD_IDENTITY_BIOMETRIC_FAILED", "活体或人脸比对未通过", 96, false,
                    ComparisonCondition.of(SIGNAL_FACE_VERIFICATION_FAILED, ValueType.BOOLEAN,
                        ConditionOperator.EQ, true),
                    "MANUAL", "FRAUD_IDENTITY_BIOMETRIC_FAILED",
                    List.of(SIGNAL_FACE_VERIFICATION_FAILED, SIGNAL_FACE_MATCH_SCORE, SIGNAL_LIVENESS_SCORE,
                        SIGNAL_KYC_PROVIDER, SIGNAL_KYC_THRESHOLD_VERSION),
                    List.of(manualReviewDisposition("活体或人脸比对未通过转人工复核")), Map.of()),
                rule("FRAUD_IDENTITY_BIOMETRIC_BOUNDARY", "活体或人脸比对处于边界分数", 95, false,
                    ComparisonCondition.of(SIGNAL_FACE_VERIFICATION_BOUNDARY, ValueType.BOOLEAN,
                        ConditionOperator.EQ, true),
                    "MANUAL", "FRAUD_IDENTITY_BIOMETRIC_BOUNDARY",
                    List.of(SIGNAL_FACE_VERIFICATION_BOUNDARY, SIGNAL_FACE_MATCH_SCORE, SIGNAL_LIVENESS_SCORE,
                        SIGNAL_KYC_PROVIDER, SIGNAL_KYC_THRESHOLD_VERSION),
                    List.of(stepUpDisposition("边界分数加验活体与人脸比对", 2)), Map.of()),
                rule("FRAUD_IDENTITY_DEVICE_ENVIRONMENT", "设备环境异常", 92, false,
                    ComparisonCondition.of(SIGNAL_DEVICE_ENVIRONMENT_RISK_FLAG, ValueType.BOOLEAN,
                        ConditionOperator.EQ, true),
                    "MANUAL", "FRAUD_IDENTITY_DEVICE_ENVIRONMENT",
                    List.of(SIGNAL_DEVICE_ENVIRONMENT_RISK_FLAG, SIGNAL_DEVICE_ROOTED_FLAG,
                        SIGNAL_DEVICE_EMULATOR_FLAG, SIGNAL_DEVICE_PROXY_FLAG, SIGNAL_DEVICE_TAMPERED_FLAG,
                        SIGNAL_DEVICE_HOOK_FLAG, SIGNAL_DEVICE_SENSOR_CONSISTENT_FLAG, SIGNAL_DEVICE_RISK_SCORE),
                    List.of(stepUpDisposition("设备环境异常优先加验而不直接拒绝", 2)), Map.of()),
                rule("FRAUD_IDENTITY_MISMATCH", "三源身份信息不一致", 90, false,
                    ComparisonCondition.of(SIGNAL_IDENTITY_MISMATCH_FLAG, ValueType.BOOLEAN,
                        ConditionOperator.EQ, true),
                    "MANUAL", "FRAUD_IDENTITY_MISMATCH",
                    List.of(SIGNAL_IDENTITY_MISMATCH_FLAG, SIGNAL_IDENTITY_MISMATCH_FIELDS,
                        SIGNAL_IDENTITY_MISMATCH_SOURCES, SIGNAL_KYC_PROVIDER),
                    List.of(manualReviewDisposition("三源身份信息不一致转人工核身")), Map.of()))));
        scripts.add(script(SCRIPT_DOCUMENT_PACKAGING, "资料包装",
            "单位、收入证明或联系人在大量申请中重复出现，存在资料包装或虚构信息风险",
            List.of(
                rule("FRAUD_DOCUMENT_EMPLOYMENT_MISMATCH", "单位或收入证明信息不一致", 90, false,
                    LogicalCondition.of(LogicalOperator.ANY,
                        ComparisonCondition.of(SIGNAL_EMPLOYMENT_INFO_MISMATCH_FLAG, ValueType.BOOLEAN,
                            ConditionOperator.EQ, true),
                        ComparisonCondition.of(SIGNAL_INCOME_PROOF_MISMATCH_FLAG, ValueType.BOOLEAN,
                            ConditionOperator.EQ, true)),
                    "MANUAL", "FRAUD_DOCUMENT_EMPLOYMENT_MISMATCH",
                    List.of(SIGNAL_EMPLOYMENT_INFO_MISMATCH_FLAG, SIGNAL_EMPLOYMENT_MISMATCH_FIELDS,
                        SIGNAL_INCOME_PROOF_MISMATCH_FLAG, SIGNAL_INCOME_PROOF_MISMATCH_FIELDS),
                    List.of(manualReviewDisposition("单位或收入证明不一致转人工复核")), Map.of()),
                rule("FRAUD_DOCUMENT_CONTACT_REUSE", "联系人号码在大量申请中重复", 80, false,
                    ComparisonCondition.of(SIGNAL_CONTACT_REUSE_COUNT, ValueType.DECIMAL,
                        ConditionOperator.GE, "5"),
                    "MANUAL", "FRAUD_DOCUMENT_CONTACT_REUSE",
                    List.of(SIGNAL_CONTACT_REUSE_COUNT, SIGNAL_CONTACT_REUSE_WINDOW_DAYS),
                    List.of(stepUpDisposition("联系人重复先加验活体与人脸比对", 2)), Map.of()))));
        scripts.add(script(SCRIPT_AGENCY_PROXY, "中介代办",
            "填写时长极短、字段几乎无修改且高度规范或批量提交，存在中介代办风险",
            List.of(
                rule("FRAUD_AGENCY_FAST_STANDARD", "极短时间高度规范填写", 90, false,
                    LogicalCondition.of(LogicalOperator.ALL,
                        ComparisonCondition.of(SIGNAL_APPLICATION_DURATION_SECONDS, ValueType.DECIMAL,
                            ConditionOperator.LT, "45"),
                        ComparisonCondition.of(SIGNAL_FIELD_CHANGE_COUNT, ValueType.DECIMAL,
                            ConditionOperator.LE, "1"),
                        ComparisonCondition.of(SIGNAL_COPY_PASTE_COUNT, ValueType.DECIMAL,
                            ConditionOperator.GE, "1")),
                    "MANUAL", "FRAUD_AGENCY_FAST_STANDARD",
                    List.of(SIGNAL_APPLICATION_DURATION_SECONDS, SIGNAL_FIELD_CHANGE_COUNT,
                        SIGNAL_COPY_PASTE_COUNT, SIGNAL_BATCH_SUBMIT_FLAG),
                    List.of(manualReviewDisposition("极短时间高度规范填写转人工复核")), Map.of()),
                rule("FRAUD_AGENCY_BATCH_SUBMIT", "集中批量提交申请", 80, false,
                    LogicalCondition.of(LogicalOperator.ALL,
                        ComparisonCondition.of(SIGNAL_BATCH_SUBMIT_FLAG, ValueType.BOOLEAN,
                            ConditionOperator.EQ, true),
                        LogicalCondition.of(LogicalOperator.ANY,
                            ComparisonCondition.of(SIGNAL_APPLICATION_DURATION_SECONDS, ValueType.DECIMAL,
                                ConditionOperator.LT, "60"),
                            ComparisonCondition.of(SIGNAL_FIELD_CHANGE_COUNT, ValueType.DECIMAL,
                                ConditionOperator.LE, "1"))),
                    "MANUAL", "FRAUD_AGENCY_BATCH_SUBMIT",
                    List.of(SIGNAL_BATCH_SUBMIT_FLAG, SIGNAL_APPLICATION_DURATION_SECONDS,
                        SIGNAL_FIELD_CHANGE_COUNT, SIGNAL_COPY_PASTE_COUNT),
                    List.of(stepUpDisposition("集中批量提交需加验并转人工兜底", 2),
                        disposition(MANUAL_REVIEW_CODE, 20, "加验未通过或超限转人工复核", Map.of())),
                    Map.of()))));
        scripts.add(script(SCRIPT_GANG, "团伙作案",
            "共享设备、地址、联系人或银行账户形成稠密子图，或二度关联指向已确认风险实体",
            List.of(
                rule("FRAUD_GANG_CORE", "团伙核心节点关联确认风险", 100, true,
                    LogicalCondition.of(LogicalOperator.ALL,
                        ComparisonCondition.of(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, ValueType.DECIMAL,
                            ConditionOperator.GE, "3"),
                        ComparisonCondition.of(RelationVariableCodes.RELATED_FRAUD_RATE, ValueType.DECIMAL,
                            ConditionOperator.GE, "0.50")),
                    "REJECT", "FRAUD_GANG_CORE",
                    List.of(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, RelationVariableCodes.SHARED_NODE_COUNT,
                        RelationVariableCodes.RELATED_FRAUD_RATE, RelationVariableCodes.RELATED_OVERDUE_RATE,
                        RelationVariableCodes.FIRST_DEGREE_COUNT, RelationVariableCodes.SECOND_DEGREE_COUNT,
                        SIGNAL_SHARED_RELATION_TYPES),
                    List.of(rejectDisposition("团伙核心节点拒绝")), Map.of()),
                rule("FRAUD_GANG_SECOND_DEGREE_LINK", "二度关联指向确认风险实体", 90, false,
                    LogicalCondition.of(LogicalOperator.ALL,
                        ComparisonCondition.of(RelationVariableCodes.SECOND_DEGREE_COUNT, ValueType.DECIMAL,
                            ConditionOperator.GE, "3"),
                        ComparisonCondition.of(RelationVariableCodes.RELATED_FRAUD_RATE, ValueType.DECIMAL,
                            ConditionOperator.GT, "0")),
                    "MANUAL", "FRAUD_GANG_SECOND_DEGREE_LINK",
                    List.of(RelationVariableCodes.SECOND_DEGREE_COUNT, RelationVariableCodes.FIRST_DEGREE_COUNT,
                        RelationVariableCodes.RELATED_FRAUD_RATE, RelationVariableCodes.SHARED_NODE_COUNT,
                        SIGNAL_SHARED_RELATION_TYPES),
                    List.of(manualReviewDisposition("二度关联指向确认风险实体转人工复核")), Map.of()),
                rule("FRAUD_GANG_BATCH_CONCENTRATED", "共享关系节点且申请时间集中", 85, false,
                    LogicalCondition.of(LogicalOperator.ALL,
                        ComparisonCondition.of(RelationVariableCodes.SHARED_NODE_COUNT, ValueType.DECIMAL,
                            ConditionOperator.GE, "1"),
                        ComparisonCondition.of(SIGNAL_SHARED_APPLY_COUNT_24H, ValueType.DECIMAL,
                            ConditionOperator.GE, "3")),
                    "MANUAL", "FRAUD_GANG_BATCH_CONCENTRATED",
                    List.of(RelationVariableCodes.SHARED_NODE_COUNT, SIGNAL_SHARED_APPLY_COUNT_24H,
                        RelationVariableCodes.RELATED_FRAUD_RATE, SIGNAL_SHARED_RELATION_TYPES),
                    List.of(stepUpDisposition("集中申请先加验", 2),
                        disposition(GANG_DOWNGRADE_CODE, 20, "团伙集中申请整团降级", Map.of(
                            "parameters", Map.of("amountRatio", new BigDecimal("0.30"), "maxTerm", 3)))),
                    Map.of()),
                rule("FRAUD_GANG_EDGE_STEP_UP", "团伙边缘节点共享关系节点加验", 80, false,
                    LogicalCondition.of(LogicalOperator.ALL,
                        ComparisonCondition.of(RelationVariableCodes.SHARED_NODE_COUNT, ValueType.DECIMAL,
                            ConditionOperator.GE, "1"),
                        ComparisonCondition.of(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, ValueType.DECIMAL,
                            ConditionOperator.GE, "3"),
                        ComparisonCondition.of(RelationVariableCodes.RELATED_FRAUD_RATE, ValueType.DECIMAL,
                            ConditionOperator.LT, "0.50")),
                    "MANUAL", "FRAUD_GANG_EDGE_STEP_UP",
                    List.of(RelationVariableCodes.SHARED_NODE_COUNT, RelationVariableCodes.DENSE_SUBGRAPH_SIZE,
                        RelationVariableCodes.RELATED_FRAUD_RATE, RelationVariableCodes.RELATED_OVERDUE_RATE,
                        RelationVariableCodes.FIRST_DEGREE_COUNT, RelationVariableCodes.SECOND_DEGREE_COUNT,
                        SIGNAL_SHARED_RELATION_TYPES),
                    List.of(stepUpDisposition("边缘节点进入挑战加验流程", 2),
                        disposition(GANG_DOWNGRADE_CODE, 20, "团伙边缘节点整团降级", Map.of(
                            "parameters", Map.of("amountRatio", new BigDecimal("0.30"), "maxTerm", 3,
                                "challengeFlow", true)))),
                    Map.of()),
                rule("FRAUD_SHARED_RELATION_ONLY", "仅共享关系节点且无欺诈逾期证据", 75, false,
                    LogicalCondition.of(LogicalOperator.ALL,
                        ComparisonCondition.of(RelationVariableCodes.SHARED_NODE_COUNT, ValueType.DECIMAL,
                            ConditionOperator.GE, "1"),
                        ComparisonCondition.of(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, ValueType.DECIMAL,
                            ConditionOperator.LT, "3"),
                        ComparisonCondition.of(RelationVariableCodes.RELATED_FRAUD_RATE, ValueType.DECIMAL,
                            ConditionOperator.LT, "0.50"),
                        ComparisonCondition.of(SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D, ValueType.DECIMAL,
                            ConditionOperator.EQ, "0"),
                        ComparisonCondition.of(SIGNAL_RECENT_OVERDUE_COUNT_30D, ValueType.DECIMAL,
                            ConditionOperator.EQ, "0")),
                    "MANUAL", "FRAUD_SHARED_RELATION_ONLY",
                    List.of(RelationVariableCodes.SHARED_NODE_COUNT, RelationVariableCodes.DENSE_SUBGRAPH_SIZE,
                        RelationVariableCodes.RELATED_FRAUD_RATE, RelationVariableCodes.RELATED_OVERDUE_RATE,
                        SIGNAL_SHARED_RELATION_TYPES, SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D,
                        SIGNAL_RECENT_OVERDUE_COUNT_30D),
                    List.of(stepUpDisposition("仅共享关系节点优先加验，不直接拒绝", 2)), Map.of()))));
        scripts.add(script(SCRIPT_HARVESTING, "薅取型",
            "新客首借紧贴额度上限、短期集中逾期或同批客户多渠道路由同时出现",
            List.of(
                rule("FRAUD_HARVESTING_OVERDUE", "短期集中逾期或近期逾期", 100, true,
                    LogicalCondition.of(LogicalOperator.ANY,
                        ComparisonCondition.of(SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D, ValueType.DECIMAL,
                            ConditionOperator.GE, "1"),
                        ComparisonCondition.of(SIGNAL_RECENT_OVERDUE_COUNT_30D, ValueType.DECIMAL,
                            ConditionOperator.GE, "1")),
                    "REJECT", "FRAUD_HARVESTING_OVERDUE",
                    List.of(SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D, SIGNAL_RECENT_OVERDUE_COUNT_30D,
                        SIGNAL_APPLY_TO_LIMIT_RATIO, SIGNAL_NEW_CUSTOMER_FLAG, SIGNAL_FIRST_LOAN_FLAG),
                    List.of(rejectDisposition("短期或近期集中逾期拒绝")), Map.of()),
                rule("FRAUD_HARVESTING_FIRST_LOAN_MAX", "新客首借金额紧贴额度上限", 90, false,
                    LogicalCondition.of(LogicalOperator.ALL,
                        ComparisonCondition.of(SIGNAL_NEW_CUSTOMER_FLAG, ValueType.BOOLEAN,
                            ConditionOperator.EQ, true),
                        ComparisonCondition.of(SIGNAL_FIRST_LOAN_FLAG, ValueType.BOOLEAN,
                            ConditionOperator.EQ, true),
                        ComparisonCondition.of(SIGNAL_APPLY_TO_LIMIT_RATIO, ValueType.DECIMAL,
                            ConditionOperator.GE, "0.95")),
                    "PASS", "FRAUD_HARVESTING_FIRST_LOAN_MAX",
                    List.of(SIGNAL_NEW_CUSTOMER_FLAG, SIGNAL_FIRST_LOAN_FLAG, SIGNAL_APPLY_TO_LIMIT_RATIO,
                        SIGNAL_MULTI_CHANNEL_APPLY_24H),
                    List.of(disposition("APPROVE_LOW_AMOUNT", 10, "新客首借顶格低额试放", Map.of(
                            "parameters", Map.of("amount", new BigDecimal("3000"), "term", 6))),
                        disposition("SHORTEN_TERM", 20, "新客首借顶格缩期至6期", Map.of(
                            "parameters", Map.of("term", 6)))),
                    suggestion(new BigDecimal("3000"), 6)),
                rule("FRAUD_HARVESTING_MULTI_CHANNEL", "同批客户多渠道同时申请", 80, false,
                    ComparisonCondition.of(SIGNAL_MULTI_CHANNEL_APPLY_24H, ValueType.DECIMAL,
                        ConditionOperator.GE, "3"),
                    "PASS", "FRAUD_HARVESTING_MULTI_CHANNEL",
                    List.of(SIGNAL_MULTI_CHANNEL_APPLY_24H, SIGNAL_NEW_CUSTOMER_FLAG, SIGNAL_FIRST_LOAN_FLAG,
                        SIGNAL_APPLY_TO_LIMIT_RATIO),
                    List.of(disposition("REDUCE_LIMIT", 20, "多渠道同时申请降额至4000", Map.of(
                            "parameters", Map.of("amount", new BigDecimal("4000"), "term", 12))),
                        disposition("DELAY", 30, "多渠道同时申请延迟放款1天", Map.of(
                            "parameters", Map.of("delayDays", 1)))),
                    suggestion(new BigDecimal("4000"), 12)))));
        scripts.add(script(SCRIPT_INSIDER_COLLUSION, "内外勾结",
            "员工或门店经手申请通过率与坏账率同时异常偏离，或非工作时间集中操作、客户高度集中",
            List.of(
                rule("FRAUD_INSIDER_CONFIRMED", "已确认内外勾结", 100, true,
                    ComparisonCondition.of(SIGNAL_INSIDER_CONFIRMED_FLAG, ValueType.BOOLEAN,
                        ConditionOperator.EQ, true),
                    "REJECT", "FRAUD_INSIDER_CONFIRMED",
                    List.of(SIGNAL_INSIDER_CONFIRMED_FLAG, SIGNAL_EMPLOYEE_REF_HASH, SIGNAL_STORE_REF_HASH,
                        SIGNAL_EMPLOYEE_PASS_RATE_DEVIATION, SIGNAL_EMPLOYEE_BAD_RATE_DEVIATION),
                    List.of(rejectDisposition("确认内外勾结拒绝")), Map.of()),
                rule("FRAUD_INSIDER_HIGH_PASS_BAD", "经手通过率与坏账率同时偏高", 90, false,
                    LogicalCondition.of(LogicalOperator.ALL,
                        ComparisonCondition.of(SIGNAL_EMPLOYEE_PASS_RATE_DEVIATION, ValueType.DECIMAL,
                            ConditionOperator.GE, "0.20"),
                        ComparisonCondition.of(SIGNAL_EMPLOYEE_BAD_RATE_DEVIATION, ValueType.DECIMAL,
                            ConditionOperator.GE, "0.10")),
                    "MANUAL", "FRAUD_INSIDER_HIGH_PASS_BAD",
                    List.of(SIGNAL_EMPLOYEE_PASS_RATE_DEVIATION, SIGNAL_EMPLOYEE_BAD_RATE_DEVIATION,
                        SIGNAL_EMPLOYEE_REF_HASH, SIGNAL_STORE_REF_HASH),
                    List.of(manualReviewDisposition("经手通过率与坏账率同时偏高转人工复核")), Map.of()),
                rule("FRAUD_INSIDER_OFF_HOURS", "非工作时间集中操作且客户集中", 80, false,
                    LogicalCondition.of(LogicalOperator.ALL,
                        ComparisonCondition.of(SIGNAL_OFF_HOURS_OPERATION_COUNT_7D, ValueType.DECIMAL,
                            ConditionOperator.GE, "3"),
                        ComparisonCondition.of(SIGNAL_CUSTOMER_CONCENTRATION_RATIO, ValueType.DECIMAL,
                            ConditionOperator.GE, "0.50")),
                    "MANUAL", "FRAUD_INSIDER_OFF_HOURS",
                    List.of(SIGNAL_OFF_HOURS_OPERATION_COUNT_7D, SIGNAL_CUSTOMER_CONCENTRATION_RATIO,
                        SIGNAL_EMPLOYEE_REF_HASH, SIGNAL_STORE_REF_HASH),
                    List.of(manualReviewDisposition("非工作时间集中操作转人工复核")), Map.of()))));
        return List.copyOf(scripts);
    }

    private static FraudScriptTemplate script(String code, String name, String description,
                                              List<FraudRuleTemplate> rules) {
        Set<String> evidenceFields = new LinkedHashSet<>();
        for (FraudRuleTemplate rule : rules) {
            evidenceFields.addAll(rule.evidenceFields());
        }
        return new FraudScriptTemplate(code, name, code, description, SCRIPT_NODE_PREFIX + code,
            rules, List.copyOf(evidenceFields));
    }

    private static FraudRuleTemplate rule(String ruleCode, String ruleName, int priority, boolean hardStop,
                                          Condition condition, String action, String reasonCode,
                                          List<String> evidenceFields) {
        return rule(ruleCode, ruleName, priority, hardStop, condition, action, reasonCode, evidenceFields,
            List.of(), Map.of());
    }

    private static FraudRuleTemplate rule(String ruleCode, String ruleName, int priority, boolean hardStop,
                                          Condition condition, String action, String reasonCode,
                                          List<String> evidenceFields, List<Map<String, Object>> dispositions,
                                          Map<String, Object> suggestion) {
        return new FraudRuleTemplate(ruleCode, ruleName, priority, hardStop, condition, action, reasonCode,
            evidenceFields == null ? List.of() : List.copyOf(evidenceFields), dispositions, suggestion);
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

    private static Map<String, Object> stepUpDisposition(String description, int attemptLimit) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("attemptLimit", attemptLimit);
        return disposition("STEP_UP", 10, description, Map.of(
            "requiredVerifications", List.of("LIVENESS", "FACE_MATCH"),
            "parameters", parameters));
    }

    private static Map<String, Object> manualReviewDisposition(String description) {
        return disposition(MANUAL_REVIEW_CODE, 10, description, Map.of());
    }

    private static Map<String, Object> rejectDisposition(String description) {
        return disposition(REJECT_DISPOSITION_CODE, 1, description, Map.of());
    }

    private static Map<String, Object> suggestion(BigDecimal amount, Integer term) {
        Map<String, Object> suggestion = new LinkedHashMap<>();
        if (amount != null) {
            suggestion.put("amount", amount);
            suggestion.put("suggestAmount", amount);
        }
        if (term != null) {
            suggestion.put("term", term);
            suggestion.put("suggestTerm", term);
        }
        return suggestion;
    }

    private static List<FraudSignal> signalsDefinition() {
        List<FraudSignal> signals = new ArrayList<>();
        signals.add(signal(SIGNAL_IDENTITY_MISMATCH_FLAG, "三源身份信息不一致标志", "BOOLEAN", "KYC",
            "姓名、证件、CURP/RFC、手机号或 CLABE 户名存在无法解释的不一致"));
        signals.add(signal(SIGNAL_IDENTITY_HISTORY_FRAUD_COUNT, "同一身份历史确认欺诈次数", "NUMBER", "KYC",
            "同一证件或身份关联的历史确认欺诈案件数"));
        signals.add(signal(SIGNAL_FACE_VERIFICATION_FAILED, "活体或人脸比对失败标志", "BOOLEAN", "KYC",
            "活体检测或人脸比对供应商返回未通过"));
        signals.add(signal(SIGNAL_FACE_VERIFICATION_BOUNDARY, "活体或人脸比对边界标志", "BOOLEAN", "KYC",
            "活体检测或人脸比对分数处于批准的边界区间"));
        signals.add(signal(SIGNAL_IDENTITY_MISMATCH_FIELDS, "身份不一致字段列表", "STRING", "KYC",
            "记录不一致字段编码，不保存明文值"));
        signals.add(signal(SIGNAL_IDENTITY_MISMATCH_SOURCES, "身份核验来源列表", "STRING", "KYC",
            "参与比对的证件、OCR、手机号或银行账户来源编码"));
        signals.add(signal(SIGNAL_KYC_PROVIDER, "核验供应商编码", "STRING", "KYC", "入口核验供应商标识"));
        signals.add(signal(SIGNAL_KYC_THRESHOLD_VERSION, "核验阈值版本", "STRING", "KYC",
            "活体、人脸与 OCR 阈值配置版本"));
        signals.add(signal(SIGNAL_FACE_MATCH_SCORE, "人脸比对分数", "NUMBER", "KYC", "人脸比对供应商分数"));
        signals.add(signal(SIGNAL_LIVENESS_SCORE, "活体检测分数", "NUMBER", "KYC", "活体检测供应商分数"));
        signals.add(signal(SIGNAL_EMPLOYMENT_INFO_MISMATCH_FLAG, "单位信息不一致标志", "BOOLEAN", "EMPLOYMENT",
            "单位信息与社保公积金或收入证明不一致"));
        signals.add(signal(SIGNAL_INCOME_PROOF_MISMATCH_FLAG, "收入证明不一致标志", "BOOLEAN", "EMPLOYMENT",
            "收入证明与可验证收入或银行流水不一致"));
        signals.add(signal(SIGNAL_EMPLOYMENT_MISMATCH_FIELDS, "单位信息不一致字段列表", "STRING", "EMPLOYMENT",
            "记录单位信息不一致字段编码"));
        signals.add(signal(SIGNAL_INCOME_PROOF_MISMATCH_FIELDS, "收入证明不一致字段列表", "STRING", "EMPLOYMENT",
            "记录收入证明不一致字段编码"));
        signals.add(signal(SIGNAL_CONTACT_REUSE_COUNT, "联系人号码重复申请数", "NUMBER", "CONTACT",
            "同一联系人号码在窗口内出现的申请数"));
        signals.add(signal(SIGNAL_CONTACT_REUSE_WINDOW_DAYS, "联系人重复统计窗口天数", "NUMBER", "CONTACT",
            "联系人重复统计窗口天数"));
        signals.add(signal(SIGNAL_APPLICATION_DURATION_SECONDS, "申请填写时长秒数", "NUMBER", "BEHAVIOR",
            "从开始填写到提交的时长，正常犹豫行为不应单独判定欺诈"));
        signals.add(signal(SIGNAL_FIELD_CHANGE_COUNT, "申请字段修改次数", "NUMBER", "BEHAVIOR",
            "申请过程中字段被修改的次数"));
        signals.add(signal(SIGNAL_COPY_PASTE_COUNT, "复制粘贴次数", "NUMBER", "BEHAVIOR",
            "申请字段复制粘贴操作次数"));
        signals.add(signal(SIGNAL_BATCH_SUBMIT_FLAG, "集中批量提交标志", "BOOLEAN", "BEHAVIOR",
            "同一批客户在短时间内集中提交申请"));
        signals.add(signal(SIGNAL_DEVICE_ENVIRONMENT_RISK_FLAG, "设备环境异常标志", "BOOLEAN", "DEVICE",
            "设备存在 root、模拟器、改机、群控、代理、传感器不一致或高风险摘要"));
        signals.add(signal(SIGNAL_DEVICE_ROOTED_FLAG, "设备 root 标志", "BOOLEAN", "DEVICE",
            "设备被识别为已 root 或越狱"));
        signals.add(signal(SIGNAL_DEVICE_EMULATOR_FLAG, "设备模拟器标志", "BOOLEAN", "DEVICE",
            "设备被识别为模拟器"));
        signals.add(signal(SIGNAL_DEVICE_PROXY_FLAG, "设备代理出口标志", "BOOLEAN", "DEVICE",
            "设备流量经过代理或高风险出口"));
        signals.add(signal(SIGNAL_DEVICE_TAMPERED_FLAG, "设备改机标志", "BOOLEAN", "DEVICE",
            "设备存在改机或群控特征"));
        signals.add(signal(SIGNAL_DEVICE_HOOK_FLAG, "设备注入标志", "BOOLEAN", "DEVICE",
            "设备存在 hook 或注入框架"));
        signals.add(signal(SIGNAL_DEVICE_SENSOR_CONSISTENT_FLAG, "设备传感器一致性标志", "BOOLEAN", "DEVICE",
            "设备传感器采集结果与声明环境是否一致"));
        signals.add(signal(SIGNAL_DEVICE_RISK_SCORE, "设备指纹风险评分", "NUMBER", "DEVICE",
            "设备指纹外部查询或设备摘要输出的风险评分"));
        signals.add(signal(RelationVariableCodes.FIRST_DEGREE_COUNT, "一度关联客户数", "NUMBER", "RELATION_GRAPH",
            "关系网络一度关联客户数"));
        signals.add(signal(RelationVariableCodes.SECOND_DEGREE_COUNT, "二度关联客户数", "NUMBER",
            "RELATION_GRAPH", "关系网络二度关联客户数"));
        signals.add(signal(RelationVariableCodes.SHARED_NODE_COUNT, "共享关系节点数", "NUMBER", "RELATION_GRAPH",
            "与其他客户共享的设备、联系人、地址或账户节点数"));
        signals.add(signal(RelationVariableCodes.DENSE_SUBGRAPH_SIZE, "稠密子图规模", "NUMBER", "RELATION_GRAPH",
            "关系网络稠密子图中的客户规模"));
        signals.add(signal(RelationVariableCodes.RELATED_OVERDUE_RATE, "关联客户逾期率", "NUMBER",
            "RELATION_GRAPH", "一度二度关联客户中存在逾期的比例"));
        signals.add(signal(RelationVariableCodes.RELATED_FRAUD_RATE, "关联客户欺诈率", "NUMBER",
            "RELATION_GRAPH", "一度二度关联客户中存在确认欺诈的比例"));
        signals.add(signal(SIGNAL_SHARED_RELATION_TYPES, "共享关系类型列表", "STRING", "RELATION_GRAPH",
            "共享节点的关系类型编码，例如 DEVICE、CONTACT、ADDRESS"));
        signals.add(signal(SIGNAL_SHARED_APPLY_COUNT_24H, "共享关系节点24小时关联申请数", "NUMBER",
            "RELATION_GRAPH", "共享设备、地址、联系人或账户在24小时窗口内关联的申请数"));
        signals.add(signal(SIGNAL_SHORT_TERM_OVERDUE_COUNT_90D, "近90天短期逾期次数", "NUMBER", "CREDIT_EVENT",
            "近90天短期集中逾期次数"));
        signals.add(signal(SIGNAL_RECENT_OVERDUE_COUNT_30D, "近30天逾期次数", "NUMBER", "CREDIT_EVENT",
            "近30天发生的逾期次数"));
        signals.add(signal(SIGNAL_NEW_CUSTOMER_FLAG, "新客标志", "BOOLEAN", "CUSTOMER", "首次在本机构申请的新客户"));
        signals.add(signal(SIGNAL_FIRST_LOAN_FLAG, "首借标志", "BOOLEAN", "CUSTOMER", "客户首笔借款申请"));
        signals.add(signal(SIGNAL_APPLY_TO_LIMIT_RATIO, "申请金额额度占比", "NUMBER", "APPLICATION",
            "申请金额与可批额度上限的比率"));
        signals.add(signal(SIGNAL_MULTI_CHANNEL_APPLY_24H, "24小时多渠道申请数", "NUMBER", "APPLICATION",
            "同一批客户24小时内在多个渠道同时出现的申请数"));
        signals.add(signal(SIGNAL_INSIDER_CONFIRMED_FLAG, "确认内外勾结标志", "BOOLEAN", "STORE_EMPLOYEE",
            "人工复核或审计确认员工、门店内外勾结"));
        signals.add(signal(SIGNAL_EMPLOYEE_PASS_RATE_DEVIATION, "员工经手通过率偏离", "NUMBER", "STORE_EMPLOYEE",
            "员工经手申请通过率相对同岗均值的偏离度"));
        signals.add(signal(SIGNAL_EMPLOYEE_BAD_RATE_DEVIATION, "员工经手坏账率偏离", "NUMBER", "STORE_EMPLOYEE",
            "员工经手申请坏账率相对同岗均值的偏离度"));
        signals.add(signal(SIGNAL_OFF_HOURS_OPERATION_COUNT_7D, "近7天非工作时间操作次数", "NUMBER",
            "STORE_EMPLOYEE", "员工近7天在非工作时间处理申请的次数"));
        signals.add(signal(SIGNAL_CUSTOMER_CONCENTRATION_RATIO, "客户集中度", "NUMBER", "STORE_EMPLOYEE",
            "单一员工或门店经手客户在批次中的集中度"));
        signals.add(signal(SIGNAL_EMPLOYEE_REF_HASH, "员工引用哈希", "STRING", "STORE_EMPLOYEE",
            "员工标识的脱敏哈希引用"));
        signals.add(signal(SIGNAL_STORE_REF_HASH, "门店引用哈希", "STRING", "STORE_EMPLOYEE",
            "门店标识的脱敏哈希引用"));
        return List.copyOf(signals);
    }

    private static FraudSignal signal(String code, String name, String dataType, String source,
                                      String description) {
        return new FraudSignal(code, name, dataType, source, description);
    }

    private static Map<String, FraudSignal> signalIndex() {
        Map<String, FraudSignal> index = new LinkedHashMap<>();
        for (FraudSignal signal : SIGNALS) {
            index.put(signal.code(), signal);
        }
        return Collections.unmodifiableMap(index);
    }

    private static ValueType valueTypeOf(String variableCode) {
        FraudSignal signal = SIGNAL_INDEX.get(variableCode);
        if (signal == null) {
            throw new IllegalStateException("反欺诈规则引用了未登记信号: " + variableCode);
        }
        return switch (signal.dataType().toUpperCase(Locale.ROOT)) {
            case "NUMBER", "DECIMAL", "INTEGER" -> ValueType.DECIMAL;
            case "BOOLEAN" -> ValueType.BOOLEAN;
            case "STRING" -> ValueType.STRING;
            default -> throw new IllegalStateException("反欺诈信号数据类型不支持: " + signal.dataType());
        };
    }

    private static void collectConditionVariables(Condition condition, Set<String> variables) {
        if (condition instanceof ComparisonCondition comparison) {
            variables.add(comparison.variableCode());
            return;
        }
        if (condition instanceof LogicalCondition logical) {
            logical.children().forEach(child -> collectConditionVariables(child, variables));
        }
    }

    /** 反欺诈信号契约；数据类型与策略条件类型保持一致。 */
    public record FraudSignal(String code, String name, String dataType, String source, String description) {
    }

    /** 单个欺诈剧本模板：剧本标识、规则与证据字段。 */
    public record FraudScriptTemplate(String code, String name, String fraudType, String description,
                                      String nodeId, List<FraudRuleTemplate> rules, List<String> evidenceFields) {
        public FraudScriptTemplate {
            rules = List.copyOf(rules);
            evidenceFields = List.copyOf(evidenceFields);
        }

        public Map<String, Object> nodeConfiguration() {
            Map<String, Object> configuration = new LinkedHashMap<>();
            configuration.put("degradePath", "MANUAL");
            configuration.put("scriptCode", code);
            configuration.put("scriptName", name);
            configuration.put("fraudType", fraudType);
            configuration.put("description", description);
            configuration.put("rules", rules.stream().map(rule -> rule.toRuleMap(this)).toList());
            return configuration;
        }
    }

    /** 欺诈规则模板；命中时证据输出包含剧本标识、规则定义与 evidenceFields 对应命中值。 */
    public record FraudRuleTemplate(String ruleCode, String ruleName, int priority, boolean hardStop,
                                    Condition condition, String action, String reasonCode,
                                    List<String> evidenceFields, List<Map<String, Object>> dispositions,
                                    Map<String, Object> suggestion) {
        public FraudRuleTemplate {
            evidenceFields = evidenceFields == null ? List.of() : List.copyOf(evidenceFields);
            dispositions = dispositions == null ? List.of() : dispositions.stream().map(Map::copyOf).toList();
            suggestion = suggestion == null ? Map.of() : Map.copyOf(suggestion);
        }

        Map<String, Object> toRuleMap(FraudScriptTemplate script) {
            Map<String, Object> rule = new LinkedHashMap<>();
            rule.put("ruleCode", ruleCode);
            rule.put("ruleName", ruleName);
            rule.put("ruleSetCode", script.code());
            rule.put("scriptCode", script.code());
            rule.put("scriptName", script.name());
            rule.put("fraudType", script.fraudType());
            rule.put("priority", priority);
            rule.put("mutexGroup", SCRIPT_NODE_PREFIX + script.code());
            if (hardStop) {
                rule.put("hardStopFlag", true);
            }
            rule.put("condition", ConditionCanonicalizer.canonicalize(condition));
            rule.put("action", action);
            rule.put("reasonCode", reasonCode);
            rule.put("evidenceFields", evidenceFields);
            if (!dispositions.isEmpty()) {
                rule.put("dispositions", dispositions);
            }
            if (!suggestion.isEmpty()) {
                rule.putAll(suggestion);
                rule.put("suggestion", suggestion);
            }
            return rule;
        }
    }
}
