package com.folypay.risk.core.variable;

import com.folypay.risk.api.domain.FraudSignalCodes;
import com.folypay.risk.core.strategy.FraudScriptCatalog;
import com.folypay.risk.service.RelationVariableCodes;
import com.folypay.risk.service.RiskListVariableCodes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 反欺诈决策冻结变量定义：接入入口核身、行为序列、设备指纹、关系网络与名单特征变量，
 * 全部非必填且缺失可继续，由反欺诈策略显式判定关键信号缺失转人工。
 */
public final class FraudVariableCatalog {

    /** 反欺诈决策冻结变量集编码。 */
    public static final String VARIABLE_SET_CODE = "FRAUD_DECISION_VARIABLES";
    /** 反欺诈决策冻结变量集名称。 */
    public static final String VARIABLE_SET_NAME = "反欺诈决策冻结变量集";
    /** 反欺诈变量集版本号。 */
    public static final String VARIABLE_SET_VERSION = "V1";
    /** 反欺诈变量初始版本号。 */
    public static final String INITIAL_VERSION = "V1";
    /** 上下文来源编码。 */
    public static final String CONTEXT_SOURCE_CODE = "REQUEST";
    /** 关系网络变量来源编码。 */
    public static final String RELATION_SOURCE_CODE = "risk_relation_network";
    /** 名单特征变量来源编码。 */
    public static final String LIST_SOURCE_CODE = "risk_list_feature_wide";

    private static final String MISSING_POLICY_CONTINUE = "CONTINUE";
    private static final String REQUIRED_FLAG_NO = "N";

    private static final List<String> LIST_FEATURE_CODES = List.of(
        "listScore", "listLevel", "listTier1HitCount", "listTier2HitCount", "listTier3HitCount",
        "listRecentHitDays", "listMaxSeverity", "tier1HitCount", "tier2HitCount", "tier3HitCount",
        "recentHitDays", "maxSeverity");

    private static final Map<String, FraudVariableDefinition> DEFINITIONS = definitionsDefinition();
    private static final Set<String> RELATION_CODES = relationCodesDefinition();
    private static final Set<String> LIST_CODES = Set.copyOf(LIST_FEATURE_CODES);

    private FraudVariableCatalog() {
    }

    /** 返回全量反欺诈变量定义，按稳定顺序排列。 */
    public static Map<String, FraudVariableDefinition> all() {
        return DEFINITIONS;
    }

    public static List<FraudVariableDefinition> definitions() {
        return List.copyOf(DEFINITIONS.values());
    }

    public static FraudVariableDefinition definition(String variableCode) {
        FraudVariableDefinition definition = DEFINITIONS.get(variableCode);
        if (definition == null) {
            throw new IllegalArgumentException("未知反欺诈变量: " + variableCode);
        }
        return definition;
    }

    public static List<String> variableCodes() {
        return List.copyOf(DEFINITIONS.keySet());
    }

    public static Set<String> relationCodes() {
        return RELATION_CODES;
    }

    public static Set<String> listCodes() {
        return LIST_CODES;
    }

    public static boolean isFraudVariable(String code) {
        return code != null && DEFINITIONS.containsKey(code);
    }

    private static Map<String, FraudVariableDefinition> definitionsDefinition() {
        Map<String, FraudVariableDefinition> definitions = new LinkedHashMap<>();
        for (FraudScriptCatalog.FraudSignal signal : FraudScriptCatalog.signals()) {
            definitions.put(signal.code(), signalDefinition(signal));
        }
        definitions.put("listScore", listDefinition("listScore", "名单综合评分", "名单特征宽表输出的综合评分",
            "NUMBER"));
        definitions.put("listLevel", listDefinition("listLevel", "名单风险等级", "名单特征宽表输出的 A-E 等级",
            "STRING"));
        definitions.put("listTier1HitCount", listDefinition("listTier1HitCount", "一级名单命中次数",
            "一级名单在窗口内命中次数", "NUMBER"));
        definitions.put("listTier2HitCount", listDefinition("listTier2HitCount", "二级名单命中次数",
            "二级名单在窗口内命中次数", "NUMBER"));
        definitions.put("listTier3HitCount", listDefinition("listTier3HitCount", "三级名单命中次数",
            "三级名单在窗口内命中次数", "NUMBER"));
        definitions.put("listRecentHitDays", listDefinition("listRecentHitDays", "最近名单命中天数",
            "距离最近一次名单命中的天数", "NUMBER"));
        definitions.put("listMaxSeverity", listDefinition("listMaxSeverity", "名单最高严重度",
            "命中名单中的最高严重等级", "STRING"));
        definitions.put("tier1HitCount", listDefinition("tier1HitCount", "一级名单命中次数别名",
            "一级名单在窗口内命中次数（宽表别名）", "NUMBER"));
        definitions.put("tier2HitCount", listDefinition("tier2HitCount", "二级名单命中次数别名",
            "二级名单在窗口内命中次数（宽表别名）", "NUMBER"));
        definitions.put("tier3HitCount", listDefinition("tier3HitCount", "三级名单命中次数别名",
            "三级名单在窗口内命中次数（宽表别名）", "NUMBER"));
        definitions.put("recentHitDays", listDefinition("recentHitDays", "最近名单命中天数别名",
            "距离最近一次名单命中的天数（宽表别名）", "NUMBER"));
        definitions.put("maxSeverity", listDefinition("maxSeverity", "名单最高严重度别名",
            "命中名单中的最高严重等级（宽表别名）", "STRING"));
        return Collections.unmodifiableMap(definitions);
    }

    private static FraudVariableDefinition signalDefinition(FraudScriptCatalog.FraudSignal signal) {
        String code = signal.code();
        if (RelationVariableCodes.isRelationVariable(code)) {
            return new FraudVariableDefinition(code, signal.name(), signal.description(), signal.dataType(),
                "OFFLINE", RELATION_SOURCE_CODE, "{}", precisionOf(signal.dataType()),
                scaleOf(signal.dataType()), MISSING_POLICY_CONTINUE, REQUIRED_FLAG_NO);
        }
        if (FraudSignalCodes.DEVICE_RISK_SCORE.equals(code)) {
            return new FraudVariableDefinition(code, signal.name(), signal.description(), signal.dataType(),
                "EXTERNAL", "DEVICE_FINGERPRINT_QUERY", "{\"sourceField\":\"riskScore\"}", 18, 6,
                MISSING_POLICY_CONTINUE, REQUIRED_FLAG_NO);
        }
        if (RiskListVariableCodes.isListVariable(code)) {
            return new FraudVariableDefinition(code, signal.name(), signal.description(), signal.dataType(),
                "OFFLINE", LIST_SOURCE_CODE, "{}", precisionOf(signal.dataType()), scaleOf(signal.dataType()),
                MISSING_POLICY_CONTINUE, REQUIRED_FLAG_NO);
        }
        return new FraudVariableDefinition(code, signal.name(), signal.description(), signal.dataType(),
            "CONTEXT", CONTEXT_SOURCE_CODE, "{}", precisionOf(signal.dataType()), scaleOf(signal.dataType()),
            MISSING_POLICY_CONTINUE, REQUIRED_FLAG_NO);
    }

    private static FraudVariableDefinition listDefinition(String code, String name, String definition,
                                                          String dataType) {
        return new FraudVariableDefinition(code, name, definition, dataType, "OFFLINE", LIST_SOURCE_CODE, "{}",
            precisionOf(dataType), scaleOf(dataType), MISSING_POLICY_CONTINUE, REQUIRED_FLAG_NO);
    }

    private static Set<String> relationCodesDefinition() {
        Set<String> codes = new LinkedHashSet<>();
        for (FraudVariableDefinition definition : DEFINITIONS.values()) {
            if ("OFFLINE".equals(definition.sourceType())
                && RELATION_SOURCE_CODE.equals(definition.sourceCode())) {
                codes.add(definition.variableCode());
            }
        }
        return Collections.unmodifiableSet(codes);
    }

    private static int precisionOf(String dataType) {
        return switch (dataType == null ? "" : dataType.toUpperCase()) {
            case "NUMBER", "DECIMAL" -> 18;
            default -> 0;
        };
    }

    private static int scaleOf(String dataType) {
        return switch (dataType == null ? "" : dataType.toUpperCase()) {
            case "NUMBER" -> 4;
            case "DECIMAL" -> 6;
            default -> 0;
        };
    }

    /** 反欺诈变量定义；{@code dataType} 与策略条件类型校验口径一致。 */
    public record FraudVariableDefinition(
        String variableCode,
        String variableName,
        String businessDefinition,
        String dataType,
        String sourceType,
        String sourceCode,
        String calcLogic,
        Integer numericPrecision,
        Integer numericScale,
        String missingPolicy,
        String requiredFlag
    ) {
    }
}
