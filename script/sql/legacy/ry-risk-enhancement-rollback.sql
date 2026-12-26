-- ----------------------------
-- 撤销风控增强风险侧增量（MySQL）
-- 仅撤销新增表、字段与索引；不删除既有业务数据
-- ----------------------------

alter table risk_sample drop index uk_risk_sample_decision_type;
alter table risk_decision drop index idx_risk_decision_domain;
alter table risk_list_entry drop index idx_risk_list_entry_category;
drop table if exists risk_strategy_shadow_diff;
drop table if exists risk_model_monitor_snapshot;
drop table if exists risk_external_cache;
drop table if exists risk_external_budget;
drop table if exists risk_list_product_dim;
drop table if exists risk_list_institution_dim;
drop table if exists risk_list_feature_wide;
drop table if exists risk_list_label_sample;
drop table if exists risk_list_hit_fact;
drop table if exists risk_relation_edge;
drop table if exists risk_relation_node;
drop table if exists risk_feature_value;
drop table if exists risk_feature_fact;

alter table risk_strategy_release drop column approval_history_json;
alter table risk_strategy_release drop column second_approval_opinion;
alter table risk_strategy_release drop column second_approval_time;
alter table risk_strategy_release drop column second_approver;
alter table risk_strategy_release drop column required_approvals;
alter table risk_strategy_release drop column submitter;
alter table risk_action drop column high_impact_flag;
alter table risk_action drop column dispatch_mode;
alter table risk_list_entry drop column review_required_flag;
alter table risk_list_entry drop column evidence_fact_id;
alter table risk_list_entry drop column appeal_status;
alter table risk_list_entry drop column list_category;
alter table risk_sample_label drop column auto_matured_flag;
alter table risk_sample drop column source_decision_version;
alter table risk_sample drop column auto_generated_flag;
alter table risk_strategy_node drop column timeout_ms;
alter table risk_strategy_node drop column degrade_path;
alter table risk_strategy_node drop column node_semantics_json;
alter table risk_strategy_version drop column degrade_policy_json;
alter table risk_decision_model drop column degrade_code;
alter table risk_decision_model drop column contribution_json;
alter table risk_decision_rule_hit drop column mutex_group;
alter table risk_decision_rule_hit drop column rule_priority;
alter table risk_decision_rule_hit drop column disposition_json;
alter table risk_decision drop column wait_reason;
alter table risk_decision drop column latency_budget_ms;
alter table risk_decision drop column earliest_disburse_time;
alter table risk_decision drop column suggest_down_payment_amount;
alter table risk_decision drop column suggest_down_payment_rate;
alter table risk_decision drop column disposition_json;
alter table risk_decision drop column decision_domain;
