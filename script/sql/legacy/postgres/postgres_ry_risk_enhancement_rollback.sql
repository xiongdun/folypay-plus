-- ----------------------------
-- 撤销风控增强风险侧增量（PostgreSQL）
-- 仅撤销新增表、字段与索引；不删除既有业务数据
-- ----------------------------

drop index if exists idx_risk_list_entry_category;
drop index if exists idx_risk_decision_domain;
drop index if exists uk_risk_sample_decision_type;

drop table if exists "risk_strategy_shadow_diff" cascade;
drop table if exists "risk_model_monitor_snapshot" cascade;
drop table if exists "risk_external_cache" cascade;
drop table if exists "risk_external_budget" cascade;
drop table if exists "risk_list_product_dim" cascade;
drop table if exists "risk_list_institution_dim" cascade;
drop table if exists "risk_list_feature_wide" cascade;
drop table if exists "risk_list_label_sample" cascade;
drop table if exists "risk_list_hit_fact" cascade;
drop table if exists "risk_relation_edge" cascade;
drop table if exists "risk_relation_node" cascade;
drop table if exists "risk_feature_value" cascade;
drop table if exists "risk_feature_fact" cascade;

alter table if exists "risk_strategy_release" drop column if exists "approval_history_json";
alter table if exists "risk_strategy_release" drop column if exists "second_approval_opinion";
alter table if exists "risk_strategy_release" drop column if exists "second_approval_time";
alter table if exists "risk_strategy_release" drop column if exists "second_approver";
alter table if exists "risk_strategy_release" drop column if exists "required_approvals";
alter table if exists "risk_strategy_release" drop column if exists "submitter";
alter table if exists "risk_action" drop column if exists "high_impact_flag";
alter table if exists "risk_action" drop column if exists "dispatch_mode";
alter table if exists "risk_list_entry" drop column if exists "review_required_flag";
alter table if exists "risk_list_entry" drop column if exists "evidence_fact_id";
alter table if exists "risk_list_entry" drop column if exists "appeal_status";
alter table if exists "risk_list_entry" drop column if exists "list_category";
alter table if exists "risk_sample_label" drop column if exists "auto_matured_flag";
alter table if exists "risk_sample" drop column if exists "source_decision_version";
alter table if exists "risk_sample" drop column if exists "auto_generated_flag";
alter table if exists "risk_strategy_node" drop column if exists "timeout_ms";
alter table if exists "risk_strategy_node" drop column if exists "degrade_path";
alter table if exists "risk_strategy_node" drop column if exists "node_semantics_json";
alter table if exists "risk_strategy_version" drop column if exists "degrade_policy_json";
alter table if exists "risk_decision_model" drop column if exists "degrade_code";
alter table if exists "risk_decision_model" drop column if exists "contribution_json";
alter table if exists "risk_decision_rule_hit" drop column if exists "mutex_group";
alter table if exists "risk_decision_rule_hit" drop column if exists "rule_priority";
alter table if exists "risk_decision_rule_hit" drop column if exists "disposition_json";
alter table if exists "risk_decision" drop column if exists "wait_reason";
alter table if exists "risk_decision" drop column if exists "latency_budget_ms";
alter table if exists "risk_decision" drop column if exists "earliest_disburse_time";
alter table if exists "risk_decision" drop column if exists "suggest_down_payment_amount";
alter table if exists "risk_decision" drop column if exists "suggest_down_payment_rate";
alter table if exists "risk_decision" drop column if exists "disposition_json";
alter table if exists "risk_decision" drop column if exists "decision_domain";

drop table if exists "risk_external_cost_record";
drop table if exists "risk_metric_definition";
drop table if exists "risk_postloan_strategy_diff";
drop table if exists "risk_postloan_strategy_version";
drop table if exists "risk_postloan_strategy";
drop table if exists "risk_insider_alert";
drop table if exists "risk_insider_fact";

alter table if exists "risk_collection_outcome" drop column if exists "overdue_amount";
alter table if exists "risk_collection_outcome" drop column if exists "recovered_amount";
alter table if exists "risk_collection_outcome" drop column if exists "post_risk_score";
alter table if exists "risk_collection_outcome" drop column if exists "pre_risk_score";
alter table if exists "risk_collection_outcome" drop column if exists "matured_time";
alter table if exists "risk_collection_outcome" drop column if exists "maturity_status";
alter table if exists "risk_collection_outcome" drop column if exists "observation_end_time";
alter table if exists "risk_behavior_view" drop column if exists "contact_change_count";
alter table if exists "risk_behavior_view" drop column if exists "complaint_count";
alter table if exists "risk_behavior_view" drop column if exists "extension_count";
alter table if exists "risk_behavior_view" drop column if exists "partial_repayment_count";
alter table if exists "risk_behavior_view" drop column if exists "remaining_amount";
alter table if exists "risk_alert" drop column if exists "closure_history";
alter table if exists "risk_alert" drop column if exists "review_conclusion";
alter table if exists "risk_alert" drop column if exists "reviewed_time";
alter table if exists "risk_alert" drop column if exists "reviewed_by_name";
alter table if exists "risk_alert" drop column if exists "reviewed_by";
alter table if exists "risk_alert" drop column if exists "recovered_result";
alter table if exists "risk_alert" drop column if exists "recovered_flag";
alter table if exists "risk_alert" drop column if exists "recovered_time";
alter table if exists "risk_alert" drop column if exists "recovered_by_name";
alter table if exists "risk_alert" drop column if exists "recovered_by";
alter table if exists "risk_alert" drop column if exists "handled_action";
alter table if exists "risk_alert" drop column if exists "handled_time";
alter table if exists "risk_alert" drop column if exists "handled_by_name";
alter table if exists "risk_alert" drop column if exists "handled_by";
alter table if exists "risk_alert" drop column if exists "located_version";
alter table if exists "risk_alert" drop column if exists "located_reason";
alter table if exists "risk_alert" drop column if exists "located_time";
alter table if exists "risk_alert" drop column if exists "located_by_name";
alter table if exists "risk_alert" drop column if exists "located_by";
alter table if exists "risk_alert" drop column if exists "confirmed_time";
alter table if exists "risk_alert" drop column if exists "confirmed_by_name";
alter table if exists "risk_alert" drop column if exists "confirmed_by";
alter table if exists "risk_alert" drop column if exists "alert_category";
alter table if exists "risk_decision" drop column if exists "store_code";
