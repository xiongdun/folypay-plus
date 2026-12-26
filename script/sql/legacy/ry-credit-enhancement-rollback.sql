-- ----------------------------
-- 撤销风控增强信贷侧增量（MySQL）
-- 仅撤销新增表、字段与索引；不删除既有业务数据
-- ----------------------------

alter table collection_record drop index idx_collection_record_case;
alter table credit_customer_device drop index idx_credit_device_hash;
alter table credit_identity_verification drop index idx_credit_identity_decision;
alter table credit_risk_action drop index idx_credit_risk_action_decision;
drop table if exists credit_risk_step_up;
drop table if exists credit_behavior_event;
drop table if exists credit_collection_promise;
drop table if exists credit_collection_assignment;
drop table if exists credit_collection_case;
drop table if exists credit_product_risk_config;

alter table credit_risk_action drop column promise_id;
alter table credit_risk_action drop column collection_case_id;
alter table credit_risk_action drop column line_change_type;
alter table credit_risk_action drop column adjusted_rate;
alter table credit_risk_action drop column previous_rate;
alter table credit_risk_action drop column adjusted_term;
alter table credit_risk_action drop column previous_term;
alter table credit_risk_action drop column adjusted_amount;
alter table credit_risk_action drop column previous_amount;
alter table credit_risk_action drop column earliest_disburse_time;
alter table credit_risk_action drop column structured_result;
alter table credit_risk_action drop column decision_id;
alter table credit_identity_verification drop column attempt_no;
alter table credit_identity_verification drop column attempt_limit;
alter table credit_identity_verification drop column step_up_id;
alter table credit_identity_verification drop column decision_id;
alter table credit_customer_device drop column missing_reason;
alter table credit_customer_device drop column device_risk_summary;
alter table credit_customer_device drop column capture_version;
alter table credit_customer_device drop column sensor_consistent;
alter table credit_customer_device drop column proxy_flag;
alter table credit_customer_device drop column device_hash;
alter table collection_record drop column receipt_no;
alter table collection_record drop column contact_channel;
alter table collection_record drop column promise_amount;
alter table collection_record drop column structured_payload;
alter table collection_record drop column structured_result;
alter table collection_record drop column case_id;
alter table credit_approved_offer drop column down_payment_rate;
alter table credit_approved_offer drop column down_payment_amount;
alter table credit_approved_offer drop column trial_flag;
alter table credit_approved_offer drop column earliest_disburse_time;
alter table credit_approved_offer drop column cat_calc_version;
alter table credit_approved_offer drop column cat_rate;
alter table credit_approved_offer drop column risk_config_version;
alter table credit_approved_offer drop column risk_config_id;
alter table credit_approved_offer drop column customer_message_key;
alter table credit_approved_offer drop column risk_suggest_rate;
alter table credit_approved_offer drop column risk_suggest_term;
alter table credit_approved_offer drop column risk_suggest_amount;
alter table credit_approved_offer drop column risk_decision_id;
alter table credit_approved_offer drop column disposition_code;
alter table credit_approved_offer drop column risk_grade;

alter table loan_apply drop column approved_rate;
alter table loan_apply drop column approved_term;
alter table loan_apply drop column approved_amount;
alter table loan_apply drop column risk_decision_expire_time;
alter table loan_apply drop column risk_snapshot_time;
alter table loan_apply drop column risk_snapshot_hash;
alter table loan_apply drop column risk_snapshot;
alter table credit_product drop column current_risk_config_id;

drop table if exists credit_collection_contact_consent;
drop table if exists credit_collection_contact_task;
drop table if exists credit_collection_assign_strategy;
