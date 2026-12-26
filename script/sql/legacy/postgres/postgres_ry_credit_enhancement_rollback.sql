-- ----------------------------
-- 撤销风控增强信贷侧增量（PostgreSQL）
-- 仅撤销新增表、字段与索引；不删除既有业务数据
-- ----------------------------

drop index if exists idx_credit_risk_action_decision;
drop index if exists idx_credit_identity_decision;
drop index if exists idx_credit_device_hash;
drop index if exists idx_collection_record_case;

drop table if exists "credit_risk_step_up" cascade;
drop table if exists "credit_behavior_event" cascade;
drop table if exists "credit_collection_promise" cascade;
drop table if exists "credit_collection_assignment" cascade;
drop table if exists "credit_collection_case" cascade;
drop table if exists "credit_product_risk_config" cascade;

alter table if exists "credit_risk_action" drop column if exists "promise_id";
alter table if exists "credit_risk_action" drop column if exists "collection_case_id";
alter table if exists "credit_risk_action" drop column if exists "line_change_type";
alter table if exists "credit_risk_action" drop column if exists "adjusted_rate";
alter table if exists "credit_risk_action" drop column if exists "previous_rate";
alter table if exists "credit_risk_action" drop column if exists "adjusted_term";
alter table if exists "credit_risk_action" drop column if exists "previous_term";
alter table if exists "credit_risk_action" drop column if exists "adjusted_amount";
alter table if exists "credit_risk_action" drop column if exists "previous_amount";
alter table if exists "credit_risk_action" drop column if exists "earliest_disburse_time";
alter table if exists "credit_risk_action" drop column if exists "structured_result";
alter table if exists "credit_risk_action" drop column if exists "decision_id";
alter table if exists "credit_identity_verification" drop column if exists "attempt_no";
alter table if exists "credit_identity_verification" drop column if exists "attempt_limit";
alter table if exists "credit_identity_verification" drop column if exists "step_up_id";
alter table if exists "credit_identity_verification" drop column if exists "decision_id";
alter table if exists "credit_customer_device" drop column if exists "missing_reason";
alter table if exists "credit_customer_device" drop column if exists "device_risk_summary";
alter table if exists "credit_customer_device" drop column if exists "capture_version";
alter table if exists "credit_customer_device" drop column if exists "sensor_consistent";
alter table if exists "credit_customer_device" drop column if exists "proxy_flag";
alter table if exists "credit_customer_device" drop column if exists "device_hash";
alter table if exists "collection_record" drop column if exists "receipt_no";
alter table if exists "collection_record" drop column if exists "contact_channel";
alter table if exists "collection_record" drop column if exists "promise_amount";
alter table if exists "collection_record" drop column if exists "structured_payload";
alter table if exists "collection_record" drop column if exists "structured_result";
alter table if exists "collection_record" drop column if exists "case_id";
alter table if exists "credit_approved_offer" drop column if exists "down_payment_rate";
alter table if exists "credit_approved_offer" drop column if exists "down_payment_amount";
alter table if exists "credit_approved_offer" drop column if exists "trial_flag";
alter table if exists "credit_approved_offer" drop column if exists "earliest_disburse_time";
alter table if exists "credit_approved_offer" drop column if exists "cat_calc_version";
alter table if exists "credit_approved_offer" drop column if exists "cat_rate";
alter table if exists "credit_approved_offer" drop column if exists "risk_config_version";
alter table if exists "credit_approved_offer" drop column if exists "risk_config_id";
alter table if exists "credit_approved_offer" drop column if exists "customer_message_key";
alter table if exists "credit_approved_offer" drop column if exists "risk_suggest_rate";
alter table if exists "credit_approved_offer" drop column if exists "risk_suggest_term";
alter table if exists "credit_approved_offer" drop column if exists "risk_suggest_amount";
alter table if exists "credit_approved_offer" drop column if exists "risk_decision_id";
alter table if exists "credit_approved_offer" drop column if exists "disposition_code";
alter table if exists "credit_approved_offer" drop column if exists "risk_grade";

alter table if exists "loan_apply" drop column if exists "approved_rate";
alter table if exists "loan_apply" drop column if exists "approved_term";
alter table if exists "loan_apply" drop column if exists "approved_amount";
alter table if exists "loan_apply" drop column if exists "risk_decision_expire_time";
alter table if exists "loan_apply" drop column if exists "risk_snapshot_time";
alter table if exists "loan_apply" drop column if exists "risk_snapshot_hash";
alter table if exists "loan_apply" drop column if exists "risk_snapshot";
alter table if exists "credit_product" drop column if exists "current_risk_config_id";

drop table if exists "credit_collection_contact_consent";
drop table if exists "credit_collection_contact_task";
drop table if exists "credit_collection_assign_strategy";
