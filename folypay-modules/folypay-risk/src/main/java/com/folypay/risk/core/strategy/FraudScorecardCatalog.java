package com.folypay.risk.core.strategy;

import java.math.BigDecimal;
import java.util.List;

/**
 * 反欺诈评分卡模型元数据：读取入口核身、行为序列、设备指纹、关系网络与名单特征变量，
 * 独立输出 0-1000 区间的 {@code fraudScore} 与风险等级，不与信用评分混用。
 */
public final class FraudScorecardCatalog {

    public static final String MODEL_CODE = "FRAUD_SCORE_CARD";
    public static final String MODEL_NAME = "反欺诈综合评分卡";
    public static final String MODEL_PURPOSE = "FRAUD";
    public static final String SCENE_CODE = FraudScriptCatalog.SCENE_CODE;
    public static final String MODEL_VERSION = "V1";
    public static final String ARTIFACT_TYPE = "SCORECARD_JSON";
    public static final String MODEL_ARTIFACT_URI = "db://models/FRAUD_SCORE_CARD/V1";
    public static final String YDEF_CODE = "FRAUD_CONFIRMED_DEFAULT";
    public static final String YDEF_NAME = "确认欺诈表现定义";
    public static final String YDEF_VERSION = "V1";
    public static final String ENGINE_VERSION = "ENGINE-1";
    public static final BigDecimal HIGH_SCORE_THRESHOLD = new BigDecimal("600");

    public static final List<String> MODEL_INPUT_VARIABLES = List.of(
        "identity_history_fraud_count",
        "face_match_score",
        "liveness_score",
        "application_duration_seconds",
        "field_change_count",
        "copy_paste_count",
        "contact_reuse_count",
        "relation_shared_node_count",
        "relation_dense_subgraph_size",
        "relation_related_fraud_rate",
        "relation_related_overdue_rate",
        "short_term_overdue_count_90d",
        "recent_overdue_count_30d",
        "apply_to_limit_ratio",
        "multi_channel_apply_24h",
        "device_risk_score",
        "listScore",
        "employee_pass_rate_deviation",
        "employee_bad_rate_deviation");

    private static final String SCORECARD_JSON = """
        {
          "baseScore": 0,
          "scale": 0,
          "roundingMode": "HALF_UP",
          "variables": [
            {
              "code": "identity_history_fraud_count",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_IDENTITY_FRAUD_HISTORY"},
              "bins": [
                {"code": "IDENTITY_FRAUD_HISTORY_NONE", "upper": 1, "score": 0, "reasonCode": "IDENTITY_FRAUD_HISTORY_NONE"},
                {"code": "IDENTITY_FRAUD_HISTORY_CONFIRMED", "lower": 1, "score": 300, "reasonCode": "IDENTITY_FRAUD_HISTORY_CONFIRMED"}
              ]
            },
            {
              "code": "face_match_score",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 40, "reasonCode": "MISSING_FACE_MATCH_SCORE"},
              "bins": [
                {"code": "FACE_MATCH_LOW", "upper": 70, "score": 200, "reasonCode": "FACE_MATCH_LOW"},
                {"code": "FACE_MATCH_BOUNDARY", "lower": 70, "upper": 85, "score": 80, "reasonCode": "FACE_MATCH_BOUNDARY"},
                {"code": "FACE_MATCH_PASS", "lower": 85, "score": 0, "reasonCode": "FACE_MATCH_PASS"}
              ]
            },
            {
              "code": "liveness_score",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 40, "reasonCode": "MISSING_LIVENESS_SCORE"},
              "bins": [
                {"code": "LIVENESS_LOW", "upper": 70, "score": 200, "reasonCode": "LIVENESS_LOW"},
                {"code": "LIVENESS_BOUNDARY", "lower": 70, "upper": 85, "score": 80, "reasonCode": "LIVENESS_BOUNDARY"},
                {"code": "LIVENESS_PASS", "lower": 85, "score": 0, "reasonCode": "LIVENESS_PASS"}
              ]
            },
            {
              "code": "application_duration_seconds",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 20, "reasonCode": "MISSING_APPLICATION_DURATION"},
              "bins": [
                {"code": "DURATION_FAST", "upper": 60, "score": 80, "reasonCode": "DURATION_FAST"},
                {"code": "DURATION_SHORT", "lower": 60, "upper": 180, "score": 20, "reasonCode": "DURATION_SHORT"},
                {"code": "DURATION_NORMAL", "lower": 180, "score": 0, "reasonCode": "DURATION_NORMAL"}
              ]
            },
            {
              "code": "field_change_count",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 20, "reasonCode": "MISSING_FIELD_CHANGE"},
              "bins": [
                {"code": "FIELD_CHANGE_MINIMAL", "upper": 2, "score": 60, "reasonCode": "FIELD_CHANGE_MINIMAL"},
                {"code": "FIELD_CHANGE_NORMAL", "lower": 2, "upper": 8, "score": 10, "reasonCode": "FIELD_CHANGE_NORMAL"},
                {"code": "FIELD_CHANGE_HESITATION", "lower": 8, "score": 0, "reasonCode": "FIELD_CHANGE_HESITATION"}
              ]
            },
            {
              "code": "copy_paste_count",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 10, "reasonCode": "MISSING_COPY_PASTE"},
              "bins": [
                {"code": "COPY_PASTE_NONE", "upper": 1, "score": 0, "reasonCode": "COPY_PASTE_NONE"},
                {"code": "COPY_PASTE_SOME", "lower": 1, "upper": 3, "score": 40, "reasonCode": "COPY_PASTE_SOME"},
                {"code": "COPY_PASTE_HEAVY", "lower": 3, "score": 80, "reasonCode": "COPY_PASTE_HEAVY"}
              ]
            },
            {
              "code": "contact_reuse_count",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_CONTACT_REUSE"},
              "bins": [
                {"code": "CONTACT_REUSE_NORMAL", "upper": 5, "score": 0, "reasonCode": "CONTACT_REUSE_NORMAL"},
                {"code": "CONTACT_REUSE_HIGH", "lower": 5, "score": 80, "reasonCode": "CONTACT_REUSE_HIGH"}
              ]
            },
            {
              "code": "relation_shared_node_count",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_SHARED_NODE_COUNT"},
              "bins": [
                {"code": "SHARED_NODE_NONE", "upper": 1, "score": 0, "reasonCode": "SHARED_NODE_NONE"},
                {"code": "SHARED_NODE_MEDIUM", "lower": 1, "upper": 3, "score": 60, "reasonCode": "SHARED_NODE_MEDIUM"},
                {"code": "SHARED_NODE_HIGH", "lower": 3, "score": 120, "reasonCode": "SHARED_NODE_HIGH"}
              ]
            },
            {
              "code": "relation_dense_subgraph_size",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_DENSE_SUBGRAPH_SIZE"},
              "bins": [
                {"code": "DENSE_SUBGRAPH_NORMAL", "upper": 3, "score": 0, "reasonCode": "DENSE_SUBGRAPH_NORMAL"},
                {"code": "DENSE_SUBGRAPH_LARGE", "lower": 3, "score": 120, "reasonCode": "DENSE_SUBGRAPH_LARGE"}
              ]
            },
            {
              "code": "relation_related_fraud_rate",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_RELATED_FRAUD_RATE"},
              "bins": [
                {"code": "RELATED_FRAUD_RATE_NONE", "upper": 0.0001, "score": 0, "reasonCode": "RELATED_FRAUD_RATE_NONE"},
                {"code": "RELATED_FRAUD_RATE_MEDIUM", "lower": 0.0001, "upper": 0.5, "score": 100, "reasonCode": "RELATED_FRAUD_RATE_MEDIUM"},
                {"code": "RELATED_FRAUD_RATE_HIGH", "lower": 0.5, "score": 250, "reasonCode": "RELATED_FRAUD_RATE_HIGH"}
              ]
            },
            {
              "code": "relation_related_overdue_rate",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_RELATED_OVERDUE_RATE"},
              "bins": [
                {"code": "RELATED_OVERDUE_RATE_NONE", "upper": 0.0001, "score": 0, "reasonCode": "RELATED_OVERDUE_RATE_NONE"},
                {"code": "RELATED_OVERDUE_RATE_MEDIUM", "lower": 0.0001, "upper": 0.2, "score": 20, "reasonCode": "RELATED_OVERDUE_RATE_MEDIUM"},
                {"code": "RELATED_OVERDUE_RATE_HIGH", "lower": 0.2, "score": 80, "reasonCode": "RELATED_OVERDUE_RATE_HIGH"}
              ]
            },
            {
              "code": "short_term_overdue_count_90d",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_SHORT_TERM_OVERDUE"},
              "bins": [
                {"code": "SHORT_TERM_OVERDUE_NONE", "upper": 1, "score": 0, "reasonCode": "SHORT_TERM_OVERDUE_NONE"},
                {"code": "SHORT_TERM_OVERDUE_PRESENT", "lower": 1, "score": 200, "reasonCode": "SHORT_TERM_OVERDUE_PRESENT"}
              ]
            },
            {
              "code": "recent_overdue_count_30d",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_RECENT_OVERDUE"},
              "bins": [
                {"code": "RECENT_OVERDUE_NONE", "upper": 1, "score": 0, "reasonCode": "RECENT_OVERDUE_NONE"},
                {"code": "RECENT_OVERDUE_PRESENT", "lower": 1, "score": 200, "reasonCode": "RECENT_OVERDUE_PRESENT"}
              ]
            },
            {
              "code": "apply_to_limit_ratio",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_APPLY_TO_LIMIT_RATIO"},
              "bins": [
                {"code": "APPLY_RATIO_NORMAL", "upper": 0.8, "score": 0, "reasonCode": "APPLY_RATIO_NORMAL"},
                {"code": "APPLY_RATIO_HIGH", "lower": 0.8, "upper": 0.95, "score": 20, "reasonCode": "APPLY_RATIO_HIGH"},
                {"code": "APPLY_RATIO_MAX", "lower": 0.95, "score": 60, "reasonCode": "APPLY_RATIO_MAX"}
              ]
            },
            {
              "code": "multi_channel_apply_24h",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_MULTI_CHANNEL_APPLY"},
              "bins": [
                {"code": "MULTI_CHANNEL_NORMAL", "upper": 3, "score": 0, "reasonCode": "MULTI_CHANNEL_NORMAL"},
                {"code": "MULTI_CHANNEL_HIGH", "lower": 3, "score": 80, "reasonCode": "MULTI_CHANNEL_HIGH"}
              ]
            },
            {
              "code": "device_risk_score",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 20, "reasonCode": "MISSING_DEVICE_RISK_SCORE"},
              "bins": [
                {"code": "DEVICE_RISK_LOW", "upper": 20, "score": 0, "reasonCode": "DEVICE_RISK_LOW"},
                {"code": "DEVICE_RISK_MEDIUM", "lower": 20, "upper": 50, "score": 40, "reasonCode": "DEVICE_RISK_MEDIUM"},
                {"code": "DEVICE_RISK_HIGH", "lower": 50, "upper": 80, "score": 100, "reasonCode": "DEVICE_RISK_HIGH"},
                {"code": "DEVICE_RISK_SEVERE", "lower": 80, "score": 200, "reasonCode": "DEVICE_RISK_SEVERE"}
              ]
            },
            {
              "code": "listScore",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_LIST_SCORE"},
              "bins": [
                {"code": "LIST_SCORE_LOW", "upper": 20, "score": 0, "reasonCode": "LIST_SCORE_LOW"},
                {"code": "LIST_SCORE_MEDIUM", "lower": 20, "upper": 50, "score": 40, "reasonCode": "LIST_SCORE_MEDIUM"},
                {"code": "LIST_SCORE_HIGH", "lower": 50, "score": 120, "reasonCode": "LIST_SCORE_HIGH"}
              ]
            },
            {
              "code": "employee_pass_rate_deviation",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_EMPLOYEE_PASS_DEVIATION"},
              "bins": [
                {"code": "EMPLOYEE_PASS_DEVIATION_NORMAL", "upper": 0.2, "score": 0, "reasonCode": "EMPLOYEE_PASS_DEVIATION_NORMAL"},
                {"code": "EMPLOYEE_PASS_DEVIATION_HIGH", "lower": 0.2, "score": 80, "reasonCode": "EMPLOYEE_PASS_DEVIATION_HIGH"}
              ]
            },
            {
              "code": "employee_bad_rate_deviation",
              "weight": 1,
              "missing": {"action": "USE_SCORE", "score": 0, "reasonCode": "MISSING_EMPLOYEE_BAD_DEVIATION"},
              "bins": [
                {"code": "EMPLOYEE_BAD_DEVIATION_NORMAL", "upper": 0.1, "score": 0, "reasonCode": "EMPLOYEE_BAD_DEVIATION_NORMAL"},
                {"code": "EMPLOYEE_BAD_DEVIATION_HIGH", "lower": 0.1, "score": 100, "reasonCode": "EMPLOYEE_BAD_DEVIATION_HIGH"}
              ]
            }
          ],
          "grades": [
            {"grade": "LOW", "upper": 200},
            {"grade": "MEDIUM", "lower": 200, "upper": 400},
            {"grade": "HIGH", "lower": 400, "upper": 600},
            {"grade": "CRITICAL", "lower": 600}
          ]
        }
        """;

    private FraudScorecardCatalog() {
    }

    public static String scorecardJson() {
        return SCORECARD_JSON;
    }
}
