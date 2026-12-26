-- ----------------------------
-- FolyPay-Plus 信贷风控增强：信贷侧新增表、字段与索引（PostgreSQL 13.6/14.2 增量）
-- 目标库: ry-credit（polypay_plus_credit），执行前请备份；可与现有数据共存
-- 回滚: postgres_ry_credit_enhancement_rollback.sql；重建脚本已同步
-- ----------------------------

-- credit_product 扩展字段
alter table if exists "credit_product" add column if not exists "current_risk_config_id" bigint default null;
-- credit_approved_offer 风险方案快照字段
alter table if exists "credit_approved_offer" add column if not exists "risk_grade" varchar(32) default '';
alter table if exists "credit_approved_offer" add column if not exists "disposition_code" varchar(64) default '';
alter table if exists "credit_approved_offer" add column if not exists "risk_decision_id" bigint default null;
alter table if exists "credit_approved_offer" add column if not exists "risk_suggest_amount" numeric(18,2) default null;
alter table if exists "credit_approved_offer" add column if not exists "risk_suggest_term" integer default null;
alter table if exists "credit_approved_offer" add column if not exists "risk_suggest_rate" numeric(10,6) default null;
alter table if exists "credit_approved_offer" add column if not exists "customer_message_key" varchar(128) default '';
alter table if exists "credit_approved_offer" add column if not exists "risk_config_id" bigint default null;
alter table if exists "credit_approved_offer" add column if not exists "risk_config_version" integer default null;
alter table if exists "credit_approved_offer" add column if not exists "cat_rate" numeric(10,6) default null;
alter table if exists "credit_approved_offer" add column if not exists "cat_calc_version" varchar(32) default '';
alter table if exists "credit_approved_offer" add column if not exists "earliest_disburse_time" timestamp(3) default null;
alter table if exists "credit_approved_offer" add column if not exists "trial_flag" char(1) default 'N';
alter table if exists "credit_approved_offer" add column if not exists "down_payment_amount" numeric(18,2) default null;
alter table if exists "credit_approved_offer" add column if not exists "down_payment_rate" numeric(10,6) default null;
-- collection_record 扩展字段
alter table if exists "collection_record" add column if not exists "case_id" bigint default null;
alter table if exists "collection_record" add column if not exists "structured_result" varchar(64) default '';
alter table if exists "collection_record" add column if not exists "structured_payload" text default null;
alter table if exists "collection_record" add column if not exists "promise_amount" numeric(18,2) default null;
alter table if exists "collection_record" add column if not exists "contact_channel" varchar(32) default '';
alter table if exists "collection_record" add column if not exists "receipt_no" varchar(64) default '';
-- credit_customer_device 扩展字段
alter table if exists "credit_customer_device" add column if not exists "device_hash" varchar(64) default '';
alter table if exists "credit_customer_device" add column if not exists "proxy_flag" char(1) default '0';
alter table if exists "credit_customer_device" add column if not exists "sensor_consistent" char(1) default 'Y';
alter table if exists "credit_customer_device" add column if not exists "capture_version" varchar(32) default '';
alter table if exists "credit_customer_device" add column if not exists "device_risk_summary" text default null;
alter table if exists "credit_customer_device" add column if not exists "missing_reason" varchar(64) default '';
-- credit_identity_verification 扩展字段
alter table if exists "credit_identity_verification" add column if not exists "decision_id" bigint default null;
alter table if exists "credit_identity_verification" add column if not exists "step_up_id" bigint default null;
alter table if exists "credit_identity_verification" add column if not exists "attempt_limit" integer default null;
alter table if exists "credit_identity_verification" add column if not exists "attempt_no" integer default 0;
-- credit_risk_action 扩展字段
alter table if exists "credit_risk_action" add column if not exists "decision_id" bigint default null;
alter table if exists "credit_risk_action" add column if not exists "structured_result" text default null;
alter table if exists "credit_risk_action" add column if not exists "earliest_disburse_time" timestamp(3) default null;
alter table if exists "credit_risk_action" add column if not exists "previous_amount" numeric(18,2) default null;
alter table if exists "credit_risk_action" add column if not exists "adjusted_amount" numeric(18,2) default null;
alter table if exists "credit_risk_action" add column if not exists "previous_term" integer default null;
alter table if exists "credit_risk_action" add column if not exists "adjusted_term" integer default null;
alter table if exists "credit_risk_action" add column if not exists "previous_rate" numeric(10,6) default null;
alter table if exists "credit_risk_action" add column if not exists "adjusted_rate" numeric(10,6) default null;
alter table if exists "credit_risk_action" add column if not exists "line_change_type" varchar(32) default '';
alter table if exists "credit_risk_action" add column if not exists "collection_case_id" bigint default null;
alter table if exists "credit_risk_action" add column if not exists "promise_id" bigint default null;
-- loan_apply 用信快照与批准条件字段
alter table if exists "loan_apply" add column if not exists "risk_snapshot" text default null;
alter table if exists "loan_apply" add column if not exists "risk_snapshot_hash" varchar(64) default '';
alter table if exists "loan_apply" add column if not exists "risk_snapshot_time" timestamp(3) default null;
alter table if exists "loan_apply" add column if not exists "risk_decision_expire_time" timestamp(3) default null;
alter table if exists "loan_apply" add column if not exists "approved_amount" numeric(18,2) default null;
alter table if exists "loan_apply" add column if not exists "approved_term" integer default null;
alter table if exists "loan_apply" add column if not exists "approved_rate" numeric(10,6) default null;
create index if not exists idx_collection_record_case on collection_record (case_id);
create index if not exists idx_credit_device_hash on credit_customer_device (device_hash);
create index if not exists idx_credit_identity_decision on credit_identity_verification (decision_id);
create index if not exists idx_credit_risk_action_decision on credit_risk_action (decision_id);

-- 信贷产品风险配置版本表（credit_product_risk_config）
create table if not exists "credit_product_risk_config" (
  "risk_config_id" bigint not null,
  "product_id" bigint not null,
  "version_no" integer not null,
  "config_status" varchar(32) default 'DRAFT',
  "base_rate" numeric(10,6) default null,
  "min_interest_rate" numeric(10,6) default null,
  "max_interest_rate" numeric(10,6) default null,
  "risk_premium_cap" numeric(10,6) default null,
  "risk_grade_rates_json" text default null,
  "cat_calc_version" varchar(32) default '',
  "min_amount" numeric(18,2) default null,
  "max_amount" numeric(18,2) default null,
  "trial_min_amount" numeric(18,2) default null,
  "term_options_json" text default null,
  "min_down_payment_rate" numeric(10,6) default null,
  "max_dti_rate" numeric(10,6) default null,
  "auto_effective_flag" char(1) default 'N',
  "change_summary" varchar(1000) default '',
  "submitted_by" varchar(128) default '',
  "submitted_time" timestamp(3) default null,
  "approved_by" varchar(128) default '',
  "approved_time" timestamp(3) default null,
  "effective_time" timestamp(3) default null,
  "expire_time" timestamp(3) default null,
  "config_hash" varchar(64) default '',
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("risk_config_id")
);
comment on table "credit_product_risk_config" is '信贷产品风险配置版本表';
comment on column "credit_product_risk_config"."risk_config_id" is '风险配置版本ID';
comment on column "credit_product_risk_config"."product_id" is '产品ID';
comment on column "credit_product_risk_config"."version_no" is '配置版本号';
comment on column "credit_product_risk_config"."config_status" is '配置状态(DRAFT草稿 PENDING_APPROVAL待审批 APPROVED已批准 ACTIVE生效中 REJECTED已拒绝 ROLLED_BACK已回滚)';
comment on column "credit_product_risk_config"."base_rate" is '基础年利率';
comment on column "credit_product_risk_config"."min_interest_rate" is '允许最低执行年利率';
comment on column "credit_product_risk_config"."max_interest_rate" is '允许最高执行年利率';
comment on column "credit_product_risk_config"."risk_premium_cap" is '风险溢价上限';
comment on column "credit_product_risk_config"."risk_grade_rates_json" is '风险等级对应利率档位(JSON)';
comment on column "credit_product_risk_config"."cat_calc_version" is 'CAT计算口径版本';
comment on column "credit_product_risk_config"."min_amount" is '风险建议最小额度';
comment on column "credit_product_risk_config"."max_amount" is '风险建议最大额度';
comment on column "credit_product_risk_config"."trial_min_amount" is '低额试放下限';
comment on column "credit_product_risk_config"."term_options_json" is '允许期限档位(JSON)';
comment on column "credit_product_risk_config"."min_down_payment_rate" is '分期最低首付比例';
comment on column "credit_product_risk_config"."max_dti_rate" is '月供收入比上限';
comment on column "credit_product_risk_config"."auto_effective_flag" is '风险通过后允许自动生效(Y/N)';
comment on column "credit_product_risk_config"."change_summary" is '变更摘要';
comment on column "credit_product_risk_config"."submitted_by" is '提交人';
comment on column "credit_product_risk_config"."submitted_time" is '提交时间(毫秒)';
comment on column "credit_product_risk_config"."approved_by" is '审批人';
comment on column "credit_product_risk_config"."approved_time" is '审批时间(毫秒)';
comment on column "credit_product_risk_config"."effective_time" is '生效时间(毫秒)';
comment on column "credit_product_risk_config"."expire_time" is '失效时间(毫秒)';
comment on column "credit_product_risk_config"."config_hash" is '配置摘要SHA-256';
comment on column "credit_product_risk_config"."create_dept" is '创建部门';
comment on column "credit_product_risk_config"."create_by" is '创建者';
comment on column "credit_product_risk_config"."create_time" is '创建时间(毫秒)';
comment on column "credit_product_risk_config"."update_by" is '更新者';
comment on column "credit_product_risk_config"."update_time" is '更新时间(毫秒)';
comment on column "credit_product_risk_config"."remark" is '备注';
comment on column "credit_product_risk_config"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_credit_product_risk_config on credit_product_risk_config (product_id, version_no);
create index if not exists idx_credit_product_risk_status on credit_product_risk_config (product_id, config_status, effective_time);

-- 催收案件表（credit_collection_case）
create table if not exists "credit_collection_case" (
  "case_id" bigint not null,
  "case_no" varchar(64) not null,
  "loan_contract_id" bigint not null,
  "customer_id" bigint not null,
  "apply_id" bigint default null,
  "product_id" bigint default null,
  "admin_case_id" bigint default null,
  "overdue_days" integer default 0,
  "overdue_amount" numeric(18,2) default 0.00,
  "remaining_periods" integer default 0,
  "region_code" varchar(32) default '',
  "risk_level" varchar(16) default '',
  "behavior_score" numeric(18,6) default null,
  "channel" varchar(32) default '',
  "case_status" varchar(32) default 'NEW',
  "priority" integer default 0,
  "strategy_version" varchar(32) default '',
  "queue_code" varchar(64) default '',
  "owner_id" varchar(128) default '',
  "owner_type" varchar(16) default '',
  "assigned_time" timestamp(3) default null,
  "next_follow_time" timestamp(3) default null,
  "closed_time" timestamp(3) default null,
  "version" integer default 0,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("case_id")
);
comment on table "credit_collection_case" is '催收案件表';
comment on column "credit_collection_case"."case_id" is '催收案件ID';
comment on column "credit_collection_case"."case_no" is '案件编号';
comment on column "credit_collection_case"."loan_contract_id" is '借据ID';
comment on column "credit_collection_case"."customer_id" is '客户ID';
comment on column "credit_collection_case"."apply_id" is '授信申请ID';
comment on column "credit_collection_case"."product_id" is '产品ID';
comment on column "credit_collection_case"."admin_case_id" is '兼容既有催收领取案件ID';
comment on column "credit_collection_case"."overdue_days" is '逾期天数';
comment on column "credit_collection_case"."overdue_amount" is '逾期金额';
comment on column "credit_collection_case"."remaining_periods" is '剩余期数';
comment on column "credit_collection_case"."region_code" is '地区编码';
comment on column "credit_collection_case"."risk_level" is '风险等级';
comment on column "credit_collection_case"."behavior_score" is '行为评分';
comment on column "credit_collection_case"."channel" is '来源渠道';
comment on column "credit_collection_case"."case_status" is '案件状态(NEW新建 ASSIGNED已分派 IN_PROGRESS跟进中 PROMISED已承诺 CLOSED已结案 REASSIGNED已重分配)';
comment on column "credit_collection_case"."priority" is '处理优先级';
comment on column "credit_collection_case"."strategy_version" is '分案策略版本';
comment on column "credit_collection_case"."queue_code" is '催收队列编码';
comment on column "credit_collection_case"."owner_id" is '当前负责人或委外机构编码';
comment on column "credit_collection_case"."owner_type" is '负责人类型(INTERNAL内部 OUTSOURCED委外)';
comment on column "credit_collection_case"."assigned_time" is '分派时间(毫秒)';
comment on column "credit_collection_case"."next_follow_time" is '下次跟进时间(毫秒)';
comment on column "credit_collection_case"."closed_time" is '结案时间(毫秒)';
comment on column "credit_collection_case"."version" is '乐观锁';
comment on column "credit_collection_case"."create_dept" is '创建部门';
comment on column "credit_collection_case"."create_by" is '创建者';
comment on column "credit_collection_case"."create_time" is '创建时间(毫秒)';
comment on column "credit_collection_case"."update_by" is '更新者';
comment on column "credit_collection_case"."update_time" is '更新时间(毫秒)';
comment on column "credit_collection_case"."remark" is '备注';
comment on column "credit_collection_case"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_credit_collection_case_no on credit_collection_case (case_no);
create index if not exists idx_credit_collection_case_loan on credit_collection_case (loan_contract_id);
create index if not exists idx_credit_collection_case_queue on credit_collection_case (case_status, queue_code, priority);
create index if not exists idx_credit_collection_case_owner on credit_collection_case (owner_id, case_status);
create index if not exists idx_credit_collection_case_overdue on credit_collection_case (overdue_days);

-- 催收案件分派记录表（credit_collection_assignment）
create table if not exists "credit_collection_assignment" (
  "assignment_id" bigint not null,
  "case_id" bigint not null,
  "assignment_type" varchar(16) default 'AUTO',
  "from_owner_id" varchar(128) default '',
  "from_queue_code" varchar(64) default '',
  "to_owner_id" varchar(128) default '',
  "to_queue_code" varchar(64) default '',
  "to_owner_type" varchar(16) default '',
  "strategy_version" varchar(32) default '',
  "reason_code" varchar(64) default '',
  "reason" varchar(500) default '',
  "assigned_by" varchar(128) default '',
  "assigned_time" timestamp(3) not null,
  "receipt_no" varchar(64) default '',
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("assignment_id")
);
comment on table "credit_collection_assignment" is '催收案件分派记录表';
comment on column "credit_collection_assignment"."assignment_id" is '分派记录ID';
comment on column "credit_collection_assignment"."case_id" is '催收案件ID';
comment on column "credit_collection_assignment"."assignment_type" is '分派类型(AUTO自动 MANUAL手动 REASSIGN重分配)';
comment on column "credit_collection_assignment"."from_owner_id" is '原负责人';
comment on column "credit_collection_assignment"."from_queue_code" is '原队列';
comment on column "credit_collection_assignment"."to_owner_id" is '目标负责人或机构';
comment on column "credit_collection_assignment"."to_queue_code" is '目标队列';
comment on column "credit_collection_assignment"."to_owner_type" is '目标负责人类型(INTERNAL OUTSOURCED)';
comment on column "credit_collection_assignment"."strategy_version" is '分案策略版本';
comment on column "credit_collection_assignment"."reason_code" is '分派原因码';
comment on column "credit_collection_assignment"."reason" is '分派原因说明';
comment on column "credit_collection_assignment"."assigned_by" is '操作人或任务标识';
comment on column "credit_collection_assignment"."assigned_time" is '分派时间(毫秒)';
comment on column "credit_collection_assignment"."receipt_no" is '分派回执号';
comment on column "credit_collection_assignment"."create_dept" is '创建部门';
comment on column "credit_collection_assignment"."create_by" is '创建者';
comment on column "credit_collection_assignment"."create_time" is '创建时间(毫秒)';
comment on column "credit_collection_assignment"."update_by" is '更新者';
comment on column "credit_collection_assignment"."update_time" is '更新时间(毫秒)';
comment on column "credit_collection_assignment"."remark" is '备注';
comment on column "credit_collection_assignment"."del_flag" is '删除标志(0存在 1删除)';
create index if not exists idx_credit_collection_assign_case on credit_collection_assignment (case_id, assigned_time);
create index if not exists idx_credit_collection_assign_owner on credit_collection_assignment (to_owner_id, assigned_time);

-- 催收还款承诺表（credit_collection_promise）
create table if not exists "credit_collection_promise" (
  "promise_id" bigint not null,
  "promise_no" varchar(64) not null,
  "case_id" bigint not null,
  "loan_contract_id" bigint not null,
  "customer_id" bigint not null,
  "promise_date" date not null,
  "promise_amount" numeric(18,2) not null,
  "currency" char(3) default 'MXN',
  "contact_channel" varchar(32) default '',
  "promise_status" varchar(16) default 'ACTIVE',
  "collector_id" varchar(128) default '',
  "kept_time" timestamp(3) default null,
  "broken_time" timestamp(3) default null,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("promise_id")
);
comment on table "credit_collection_promise" is '催收还款承诺表';
comment on column "credit_collection_promise"."promise_id" is '还款承诺ID';
comment on column "credit_collection_promise"."promise_no" is '承诺编号';
comment on column "credit_collection_promise"."case_id" is '催收案件ID';
comment on column "credit_collection_promise"."loan_contract_id" is '借据ID';
comment on column "credit_collection_promise"."customer_id" is '客户ID';
comment on column "credit_collection_promise"."promise_date" is '承诺还款日期';
comment on column "credit_collection_promise"."promise_amount" is '承诺还款金额';
comment on column "credit_collection_promise"."currency" is '币种';
comment on column "credit_collection_promise"."contact_channel" is '承诺渠道';
comment on column "credit_collection_promise"."promise_status" is '承诺状态(ACTIVE履约中 KEPT已履约 BROKEN已违约 CANCELLED已取消)';
comment on column "credit_collection_promise"."collector_id" is '催收员或机构编码';
comment on column "credit_collection_promise"."kept_time" is '履约时间(毫秒)';
comment on column "credit_collection_promise"."broken_time" is '违约时间(毫秒)';
comment on column "credit_collection_promise"."create_dept" is '创建部门';
comment on column "credit_collection_promise"."create_by" is '创建者';
comment on column "credit_collection_promise"."create_time" is '创建时间(毫秒)';
comment on column "credit_collection_promise"."update_by" is '更新者';
comment on column "credit_collection_promise"."update_time" is '更新时间(毫秒)';
comment on column "credit_collection_promise"."remark" is '备注';
comment on column "credit_collection_promise"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_credit_collection_promise_no on credit_collection_promise (promise_no);
create index if not exists idx_credit_collection_promise_case on credit_collection_promise (case_id, promise_status);
create index if not exists idx_credit_collection_promise_date on credit_collection_promise (promise_status, promise_date);

-- 结构化申请行为事件表（credit_behavior_event）
create table if not exists "credit_behavior_event" (
  "event_id" bigint not null,
  "event_no" varchar(128) not null,
  "batch_no" varchar(128) default '',
  "apply_id" bigint default null,
  "customer_id" bigint default null,
  "session_id" varchar(128) default '',
  "event_type" varchar(64) not null,
  "page_code" varchar(128) default '',
  "field_code" varchar(128) default '',
  "event_time" timestamp(3) not null,
  "received_time" timestamp(3) not null,
  "client_time" timestamp(3) default null,
  "device_id_hash" varchar(64) default '',
  "ip_hash" varchar(64) default '',
  "attributes_json" text default null,
  "consent_id" bigint default null,
  "source_platform" varchar(32) default '',
  "sdk_version" varchar(32) default '',
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("event_id")
);
comment on table "credit_behavior_event" is '结构化申请行为事件表';
comment on column "credit_behavior_event"."event_id" is '事件ID';
comment on column "credit_behavior_event"."event_no" is '事件编号(幂等键)';
comment on column "credit_behavior_event"."batch_no" is '批次号';
comment on column "credit_behavior_event"."apply_id" is '授信申请ID';
comment on column "credit_behavior_event"."customer_id" is '客户ID';
comment on column "credit_behavior_event"."session_id" is '会话编号';
comment on column "credit_behavior_event"."event_type" is '事件类型';
comment on column "credit_behavior_event"."page_code" is '页面编码';
comment on column "credit_behavior_event"."field_code" is '字段编码';
comment on column "credit_behavior_event"."event_time" is '客户端事件发生时间(毫秒)';
comment on column "credit_behavior_event"."received_time" is '服务端接收时间(毫秒)';
comment on column "credit_behavior_event"."client_time" is '客户端原始时间(毫秒)';
comment on column "credit_behavior_event"."device_id_hash" is '设备标识哈希';
comment on column "credit_behavior_event"."ip_hash" is 'IP哈希';
comment on column "credit_behavior_event"."attributes_json" is '脱敏事件属性(JSON)';
comment on column "credit_behavior_event"."consent_id" is '授权记录ID';
comment on column "credit_behavior_event"."source_platform" is '来源平台(ANDROID IOS H5)';
comment on column "credit_behavior_event"."sdk_version" is '采集SDK版本';
comment on column "credit_behavior_event"."create_dept" is '创建部门';
comment on column "credit_behavior_event"."create_by" is '创建者';
comment on column "credit_behavior_event"."create_time" is '创建时间(毫秒)';
comment on column "credit_behavior_event"."update_by" is '更新者';
comment on column "credit_behavior_event"."update_time" is '更新时间(毫秒)';
comment on column "credit_behavior_event"."remark" is '备注';
comment on column "credit_behavior_event"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_credit_behavior_event_no on credit_behavior_event (event_no);
create index if not exists idx_credit_behavior_event_apply on credit_behavior_event (apply_id, event_time);
create index if not exists idx_credit_behavior_event_customer on credit_behavior_event (customer_id, received_time);
create index if not exists idx_credit_behavior_event_type on credit_behavior_event (event_type, event_time);
create index if not exists idx_credit_behavior_event_batch on credit_behavior_event (batch_no);

-- 风险触发加验指令表（credit_risk_step_up）
create table if not exists "credit_risk_step_up" (
  "step_up_id" bigint not null,
  "step_up_no" varchar(64) not null,
  "request_id" varchar(128) not null,
  "decision_id" bigint not null,
  "apply_id" bigint not null,
  "customer_id" bigint not null,
  "risk_disposition_code" varchar(64) default 'STEP_UP',
  "verification_type" varchar(32) not null,
  "verification_order_id" bigint default null,
  "attempt_limit" integer default 1,
  "attempt_count" integer default 0,
  "step_up_status" varchar(32) default 'PENDING',
  "required_flag" char(1) default 'Y',
  "earliest_disburse_time" timestamp(3) default null,
  "expire_time" timestamp(3) default null,
  "completed_time" timestamp(3) default null,
  "result_json" text default null,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("step_up_id")
);
comment on table "credit_risk_step_up" is '风险触发加验指令表';
comment on column "credit_risk_step_up"."step_up_id" is '加验指令ID';
comment on column "credit_risk_step_up"."step_up_no" is '加验单号';
comment on column "credit_risk_step_up"."request_id" is '稳定加验请求号';
comment on column "credit_risk_step_up"."decision_id" is '来源风险决策ID';
comment on column "credit_risk_step_up"."apply_id" is '授信申请ID';
comment on column "credit_risk_step_up"."customer_id" is '客户ID';
comment on column "credit_risk_step_up"."risk_disposition_code" is '来源处置编码';
comment on column "credit_risk_step_up"."verification_type" is '加验类型(OCR LIVENESS FACE_MATCH DEVICE_BIND MANUAL_REVIEW)';
comment on column "credit_risk_step_up"."verification_order_id" is '关联身份验证记录ID';
comment on column "credit_risk_step_up"."attempt_limit" is '最大尝试次数';
comment on column "credit_risk_step_up"."attempt_count" is '已尝试次数';
comment on column "credit_risk_step_up"."step_up_status" is '加验状态(PENDING待发起 SENT已发送 PASSED已通过 FAILED未通过 EXPIRED已过期 CANCELLED已取消 MANUAL_REVIEW待人工)';
comment on column "credit_risk_step_up"."required_flag" is '业务推进必需标志(Y/N)';
comment on column "credit_risk_step_up"."earliest_disburse_time" is '通过后最早放款时间(毫秒)';
comment on column "credit_risk_step_up"."expire_time" is '加验过期时间(毫秒)';
comment on column "credit_risk_step_up"."completed_time" is '完成时间(毫秒)';
comment on column "credit_risk_step_up"."result_json" is '加验结果摘要(JSON)';
comment on column "credit_risk_step_up"."create_dept" is '创建部门';
comment on column "credit_risk_step_up"."create_by" is '创建者';
comment on column "credit_risk_step_up"."create_time" is '创建时间(毫秒)';
comment on column "credit_risk_step_up"."update_by" is '更新者';
comment on column "credit_risk_step_up"."update_time" is '更新时间(毫秒)';
comment on column "credit_risk_step_up"."remark" is '备注';
comment on column "credit_risk_step_up"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_credit_risk_step_up_no on credit_risk_step_up (step_up_no);
create unique index if not exists uk_credit_risk_step_up_request on credit_risk_step_up (request_id);
create index if not exists idx_credit_risk_step_up_decision on credit_risk_step_up (decision_id);
create index if not exists idx_credit_risk_step_up_apply on credit_risk_step_up (apply_id, step_up_status);
create index if not exists idx_credit_risk_step_up_order on credit_risk_step_up (verification_order_id);

-- 催收分案策略与自动触达表
create table if not exists "credit_collection_assign_strategy" (
  "strategy_id" bigint not null,
  "strategy_code" varchar(64) not null,
  "strategy_name" varchar(128) not null,
  "version_no" varchar(32) not null,
  "condition_json" text,
  "target_owner_type" varchar(16) default 'INTERNAL',
  "target_queue_code" varchar(64) default '',
  "target_owner_id" varchar(128) default '',
  "max_capacity" integer default 0,
  "priority" integer default 100,
  "strategy_status" varchar(16) default 'DRAFT',
  "effective_time" timestamp(3) default null,
  "remark" varchar(500) default '',
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "del_flag" char(1) default '0',
  primary key ("strategy_id"),
  unique ("strategy_code", "version_no")
);

create index if not exists "idx_credit_collection_assign_strategy_status" on "credit_collection_assign_strategy" ("strategy_status", "priority");

create table if not exists "credit_collection_contact_task" (
  "task_id" bigint not null,
  "task_no" varchar(64) not null,
  "request_no" varchar(64) not null,
  "case_id" bigint default null,
  "loan_contract_id" bigint default null,
  "customer_id" bigint not null,
  "channel" varchar(16) not null,
  "recipient_hash" varchar(64) not null,
  "recipient_value" text default null,
  "recipient_masked" varchar(64) default '',
  "template_code" varchar(64) default '',
  "content" varchar(500) default '',
  "timezone" varchar(64) default 'America/Mexico_City',
  "scheduled_time" timestamp(3) not null,
  "task_status" varchar(16) default 'PENDING',
  "attempt_count" integer default 0,
  "last_attempt_time" timestamp(3) default null,
  "external_request_no" varchar(64) default '',
  "external_message_id" varchar(128) default '',
  "receipt_status" varchar(32) default '',
  "receipt_code" varchar(64) default '',
  "receipt_message" varchar(500) default '',
  "receipt_time" timestamp(3) default null,
  "delay_reason" varchar(64) default '',
  "stop_reason" varchar(64) default '',
  "payload_json" text default null,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "del_flag" char(1) default '0',
  primary key ("task_id")
);

create unique index if not exists "uk_credit_collection_contact_request" on "credit_collection_contact_task" ("request_no");

create index if not exists "idx_credit_collection_contact_due" on "credit_collection_contact_task" ("task_status", "scheduled_time");

create index if not exists "idx_credit_collection_contact_frequency" on "credit_collection_contact_task" ("customer_id", "recipient_hash", "create_time");

create table if not exists "credit_collection_contact_consent" (
  "consent_id" bigint not null,
  "customer_id" bigint not null,
  "channel" varchar(16) not null,
  "recipient_hash" varchar(64) default '',
  "consent_status" varchar(16) not null,
  "source" varchar(64) default '',
  "effective_time" timestamp(3) default null,
  "expire_time" timestamp(3) default null,
  "remark" varchar(500) default '',
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "del_flag" char(1) default '0',
  primary key ("consent_id")
);

create index if not exists "idx_credit_collection_consent_lookup" on "credit_collection_contact_consent" ("customer_id", "channel", "recipient_hash");
