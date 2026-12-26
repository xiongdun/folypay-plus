package com.folypay.risk.api.domain;

/**
 * 反欺诈入口信号编码：由授信进件、核身、设备与行为采集侧写入固定决策快照，
 * 供反欺诈策略、名单与模型统一读取。关系变量与名单特征变量由 risk 侧离线计算，共用同一编码契约。
 */
public final class FraudSignalCodes {

    public static final String IDENTITY_MISMATCH_FLAG = "identity_mismatch_flag";
    public static final String IDENTITY_HISTORY_FRAUD_COUNT = "identity_history_fraud_count";
    public static final String FACE_VERIFICATION_FAILED = "face_verification_failed";
    public static final String FACE_VERIFICATION_BOUNDARY = "face_verification_boundary";
    public static final String IDENTITY_MISMATCH_FIELDS = "identity_mismatch_fields";
    public static final String IDENTITY_MISMATCH_SOURCES = "identity_mismatch_sources";
    public static final String KYC_PROVIDER = "kyc_provider";
    public static final String KYC_THRESHOLD_VERSION = "kyc_threshold_version";
    public static final String FACE_MATCH_SCORE = "face_match_score";
    public static final String LIVENESS_SCORE = "liveness_score";
    public static final String EMPLOYMENT_INFO_MISMATCH_FLAG = "employment_info_mismatch_flag";
    public static final String INCOME_PROOF_MISMATCH_FLAG = "income_proof_mismatch_flag";
    public static final String EMPLOYMENT_MISMATCH_FIELDS = "employment_mismatch_fields";
    public static final String INCOME_PROOF_MISMATCH_FIELDS = "income_proof_mismatch_fields";
    public static final String CONTACT_REUSE_COUNT = "contact_reuse_count";
    public static final String CONTACT_REUSE_WINDOW_DAYS = "contact_reuse_window_days";
    public static final String APPLICATION_DURATION_SECONDS = "application_duration_seconds";
    public static final String FIELD_CHANGE_COUNT = "field_change_count";
    public static final String COPY_PASTE_COUNT = "copy_paste_count";
    public static final String BATCH_SUBMIT_FLAG = "batch_submit_flag";
    public static final String SHARED_RELATION_TYPES = "shared_relation_types";
    public static final String SHARED_APPLY_COUNT_24H = "relation_shared_apply_count_24h";
    public static final String SHORT_TERM_OVERDUE_COUNT_90D = "short_term_overdue_count_90d";
    public static final String RECENT_OVERDUE_COUNT_30D = "recent_overdue_count_30d";
    public static final String NEW_CUSTOMER_FLAG = "new_customer_flag";
    public static final String FIRST_LOAN_FLAG = "first_loan_flag";
    public static final String APPLY_TO_LIMIT_RATIO = "apply_to_limit_ratio";
    public static final String MULTI_CHANNEL_APPLY_24H = "multi_channel_apply_24h";
    public static final String INSIDER_CONFIRMED_FLAG = "insider_confirmed_flag";
    public static final String EMPLOYEE_PASS_RATE_DEVIATION = "employee_pass_rate_deviation";
    public static final String EMPLOYEE_BAD_RATE_DEVIATION = "employee_bad_rate_deviation";
    public static final String OFF_HOURS_OPERATION_COUNT_7D = "off_hours_operation_count_7d";
    public static final String CUSTOMER_CONCENTRATION_RATIO = "customer_concentration_ratio";
    public static final String EMPLOYEE_REF_HASH = "employee_ref_hash";
    public static final String STORE_REF_HASH = "store_ref_hash";
    public static final String DEVICE_ENVIRONMENT_RISK_FLAG = "device_environment_risk_flag";
    public static final String DEVICE_ROOTED_FLAG = "device_rooted_flag";
    public static final String DEVICE_EMULATOR_FLAG = "device_emulator_flag";
    public static final String DEVICE_PROXY_FLAG = "device_proxy_flag";
    public static final String DEVICE_TAMPERED_FLAG = "device_tampered_flag";
    public static final String DEVICE_HOOK_FLAG = "device_hook_flag";
    public static final String DEVICE_SENSOR_CONSISTENT_FLAG = "device_sensor_consistent_flag";
    public static final String DEVICE_RISK_SCORE = "device_risk_score";
    public static final String RELATION_FIRST_DEGREE_COUNT = "relation_first_degree_count";
    public static final String RELATION_SECOND_DEGREE_COUNT = "relation_second_degree_count";
    public static final String RELATION_SHARED_NODE_COUNT = "relation_shared_node_count";
    public static final String RELATION_DENSE_SUBGRAPH_SIZE = "relation_dense_subgraph_size";
    public static final String RELATION_RELATED_OVERDUE_RATE = "relation_related_overdue_rate";
    public static final String RELATION_RELATED_FRAUD_RATE = "relation_related_fraud_rate";

    private FraudSignalCodes() {
    }
}
