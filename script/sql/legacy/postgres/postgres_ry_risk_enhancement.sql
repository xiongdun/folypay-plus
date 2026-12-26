-- ----------------------------
-- FolyPay-Plus 信贷风控增强：风险侧新增表、字段与索引（PostgreSQL 13.6/14.2 增量）
-- 目标库: ry-risk（polypay_plus_risk），执行前请备份；可与现有数据共存
-- 回滚: postgres_ry_risk_enhancement_rollback.sql；重建脚本已同步
-- ----------------------------

-- risk_decision 扩展字段
alter table if exists "risk_decision" add column if not exists "decision_domain" varchar(32) default '';
alter table if exists "risk_decision" add column if not exists "disposition_json" text default null;
alter table if exists "risk_decision" add column if not exists "suggest_down_payment_rate" numeric(10,6) default null;
alter table if exists "risk_decision" add column if not exists "suggest_down_payment_amount" numeric(18,2) default null;
alter table if exists "risk_decision" add column if not exists "earliest_disburse_time" timestamp(3) default null;
alter table if exists "risk_decision" add column if not exists "latency_budget_ms" bigint default 0;
alter table if exists "risk_decision" add column if not exists "wait_reason" varchar(64) default '';
-- risk_decision_rule_hit 扩展字段
alter table if exists "risk_decision_rule_hit" add column if not exists "disposition_json" text default null;
alter table if exists "risk_decision_rule_hit" add column if not exists "rule_priority" integer default 0;
alter table if exists "risk_decision_rule_hit" add column if not exists "mutex_group" varchar(64) default '';
-- risk_decision_model 扩展字段
alter table if exists "risk_decision_model" add column if not exists "contribution_json" text default null;
alter table if exists "risk_decision_model" add column if not exists "degrade_code" varchar(64) default '';
-- risk_strategy_version 扩展字段
alter table if exists "risk_strategy_version" add column if not exists "degrade_policy_json" text default null;
-- risk_strategy_node 扩展字段
alter table if exists "risk_strategy_node" add column if not exists "node_semantics_json" text default null;
alter table if exists "risk_strategy_node" add column if not exists "degrade_path" varchar(32) default '';
alter table if exists "risk_strategy_node" add column if not exists "timeout_ms" bigint default 0;
-- risk_sample 扩展字段
alter table if exists "risk_sample" add column if not exists "auto_generated_flag" char(1) default 'N';
alter table if exists "risk_sample" add column if not exists "source_decision_version" varchar(32) default '';
-- risk_sample_label 扩展字段
alter table if exists "risk_sample_label" add column if not exists "auto_matured_flag" char(1) default 'N';
-- risk_list_entry 扩展字段
alter table if exists "risk_list_entry" add column if not exists "list_category" varchar(32) default 'PERMANENT';
alter table if exists "risk_list_entry" add column if not exists "appeal_status" varchar(16) default 'NONE';
alter table if exists "risk_list_entry" add column if not exists "evidence_fact_id" bigint default null;
alter table if exists "risk_list_entry" add column if not exists "review_required_flag" char(1) default 'N';
-- risk_action 扩展字段
alter table if exists "risk_action" add column if not exists "dispatch_mode" varchar(16) default 'MANUAL';
alter table if exists "risk_action" add column if not exists "high_impact_flag" char(1) default 'N';
create unique index if not exists uk_risk_sample_decision_type on risk_sample (decision_id, sample_type);
create index if not exists idx_risk_decision_domain on risk_decision (decision_domain, decision_time);
create index if not exists idx_risk_list_entry_category on risk_list_entry (list_category, entry_status, expire_time);

-- 风险特征事实表（risk_feature_fact）

-- risk_strategy_release 发布审批强化字段
alter table if exists risk_strategy_release add column if not exists submitter varchar(64) default '';
alter table if exists risk_strategy_release add column if not exists required_approvals int default 1;
alter table if exists risk_strategy_release add column if not exists second_approver varchar(64) default '';
alter table if exists risk_strategy_release add column if not exists second_approval_time timestamp(3) default null;
alter table if exists risk_strategy_release add column if not exists second_approval_opinion varchar(500) default '';
alter table if exists risk_strategy_release add column if not exists approval_history_json text default null;

create table if not exists "risk_strategy_shadow_diff" (
  "diff_id" bigint not null,
  "release_id" bigint not null,
  "strategy_id" bigint default null,
  "strategy_version_id" bigint default null,
  "strategy_version" varchar(32) default '',
  "champion_release_id" bigint default null,
  "decision_id" bigint default null,
  "request_id" varchar(128) default '',
  "product_id" bigint default null,
  "channel" varchar(32) default '',
  "decision_time" timestamp(3) not null,
  "different_flag" char(1) default 'N',
  "failed_flag" char(1) default 'N',
  "failure_reason" varchar(500) default '',
  "impact_scope" text default null,
  "champion_nodes_json" text default null,
  "shadow_nodes_json" text default null,
  "result_summary_json" text default null,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  primary key ("diff_id")
);
comment on table "risk_strategy_shadow_diff" is '影子策略逐请求差异记录表';
comment on column "risk_strategy_shadow_diff"."diff_id" is '差异记录ID';
comment on column "risk_strategy_shadow_diff"."release_id" is '影子发布ID';
comment on column "risk_strategy_shadow_diff"."strategy_id" is '策略ID';
comment on column "risk_strategy_shadow_diff"."strategy_version_id" is '策略版本ID';
comment on column "risk_strategy_shadow_diff"."strategy_version" is '策略版本号';
comment on column "risk_strategy_shadow_diff"."champion_release_id" is '冠军发布ID';
comment on column "risk_strategy_shadow_diff"."decision_id" is '决策ID';
comment on column "risk_strategy_shadow_diff"."request_id" is '请求流水或稳定路由键';
comment on column "risk_strategy_shadow_diff"."product_id" is '产品ID';
comment on column "risk_strategy_shadow_diff"."channel" is '渠道';
comment on column "risk_strategy_shadow_diff"."decision_time" is '决策时间(毫秒)';
comment on column "risk_strategy_shadow_diff"."different_flag" is '是否与冠军不同(Y/N)';
comment on column "risk_strategy_shadow_diff"."failed_flag" is '影子执行是否失败(Y/N)';
comment on column "risk_strategy_shadow_diff"."failure_reason" is '影子失败原因';
comment on column "risk_strategy_shadow_diff"."impact_scope" is '失败影响范围(JSON)';
comment on column "risk_strategy_shadow_diff"."champion_nodes_json" is '冠军执行节点(JSON)';
comment on column "risk_strategy_shadow_diff"."shadow_nodes_json" is '影子执行节点(JSON)';
comment on column "risk_strategy_shadow_diff"."result_summary_json" is '差异摘要(JSON)';
comment on column "risk_strategy_shadow_diff"."create_dept" is '创建部门';
comment on column "risk_strategy_shadow_diff"."create_by" is '创建者';
comment on column "risk_strategy_shadow_diff"."create_time" is '创建时间(毫秒)';
comment on column "risk_strategy_shadow_diff"."update_by" is '更新者';
comment on column "risk_strategy_shadow_diff"."update_time" is '更新时间(毫秒)';
comment on column "risk_strategy_shadow_diff"."remark" is '备注';
comment on column "risk_strategy_shadow_diff"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_shadow_diff_id on risk_strategy_shadow_diff (diff_id);
create index if not exists idx_risk_shadow_diff_release_time on risk_strategy_shadow_diff (release_id, decision_time);
create index if not exists idx_risk_shadow_diff_group on risk_strategy_shadow_diff (strategy_version, product_id, channel, decision_time);

create table if not exists "risk_feature_fact" (
  "fact_id" bigint not null,
  "subject_type" varchar(32) not null,
  "subject_hash" varchar(64) not null,
  "fact_type" varchar(64) not null,
  "fact_code" varchar(64) default '',
  "event_time" timestamp(3) not null,
  "available_time" timestamp(3) not null,
  "source_type" varchar(32) default '',
  "source_id" varchar(128) default '',
  "biz_apply_id" bigint default null,
  "customer_id" bigint default null,
  "amount" numeric(18,2) default null,
  "count_value" numeric(18,6) default null,
  "value_number" numeric(38,10) default null,
  "value_string" varchar(500) default '',
  "value_json" text default null,
  "currency" char(3) default 'MXN',
  "data_version" varchar(64) default '',
  "idempotency_key" varchar(128) not null,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("fact_id")
);
comment on table "risk_feature_fact" is '风险特征事实表';
comment on column "risk_feature_fact"."fact_id" is '事实ID';
comment on column "risk_feature_fact"."subject_type" is '主体类型(CUSTOMER客户 APPLY申请 DEVICE设备 PHONE手机号 IDENTITY证件 ACCOUNT银行账户)';
comment on column "risk_feature_fact"."subject_hash" is '主体哈希(HMAC-SHA256)';
comment on column "risk_feature_fact"."fact_type" is '事实类型(APPLICATION申请 DISBURSEMENT放款 REPAYMENT还款 OVERDUE逾期 BLACKLIST名单 BEHAVIOR行为 DEVICE_DEVICE设备 RELATION关系)';
comment on column "risk_feature_fact"."fact_code" is '事实编码';
comment on column "risk_feature_fact"."event_time" is '事件发生时间(毫秒)';
comment on column "risk_feature_fact"."available_time" is '数据可用时间(毫秒)';
comment on column "risk_feature_fact"."source_type" is '来源类型';
comment on column "risk_feature_fact"."source_id" is '来源记录ID';
comment on column "risk_feature_fact"."biz_apply_id" is '关联申请ID';
comment on column "risk_feature_fact"."customer_id" is '客户ID';
comment on column "risk_feature_fact"."amount" is '金额';
comment on column "risk_feature_fact"."count_value" is '计数或权重值';
comment on column "risk_feature_fact"."value_number" is '数值';
comment on column "risk_feature_fact"."value_string" is '字符串值';
comment on column "risk_feature_fact"."value_json" is '扩展值(JSON)';
comment on column "risk_feature_fact"."currency" is '币种';
comment on column "risk_feature_fact"."data_version" is '数据版本';
comment on column "risk_feature_fact"."idempotency_key" is '幂等键';
comment on column "risk_feature_fact"."create_dept" is '创建部门';
comment on column "risk_feature_fact"."create_by" is '创建者';
comment on column "risk_feature_fact"."create_time" is '创建时间(毫秒)';
comment on column "risk_feature_fact"."update_by" is '更新者';
comment on column "risk_feature_fact"."update_time" is '更新时间(毫秒)';
comment on column "risk_feature_fact"."remark" is '备注';
comment on column "risk_feature_fact"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_feature_fact_idem on risk_feature_fact (idempotency_key);
create index if not exists idx_risk_feature_fact_subject on risk_feature_fact (subject_type, subject_hash, fact_type, event_time);
create index if not exists idx_risk_feature_fact_available on risk_feature_fact (available_time);
create index if not exists idx_risk_feature_fact_apply on risk_feature_fact (biz_apply_id);
create index if not exists idx_risk_feature_fact_customer on risk_feature_fact (customer_id);

-- 特征离线计算快照表（risk_feature_value）
create table if not exists "risk_feature_value" (
  "value_id" bigint not null,
  "variable_code" varchar(64) not null,
  "variable_version" varchar(32) not null,
  "subject_type" varchar(32) not null,
  "subject_hash" varchar(64) not null,
  "observation_time" timestamp(3) not null,
  "available_time" timestamp(3) not null,
  "window_start_time" timestamp(3) default null,
  "window_end_time" timestamp(3) default null,
  "data_type" varchar(16) not null,
  "value_number" numeric(38,10) default null,
  "value_string" text default null,
  "value_bool" char(1) default null,
  "value_json" text default null,
  "count_value" bigint default 0,
  "avg_per_day" numeric(18,6) default null,
  "baseline_value" numeric(38,10) default null,
  "deviation_rate" numeric(18,6) default null,
  "quality_status" varchar(32) default 'NORMAL',
  "missing_reason" varchar(32) default 'NONE',
  "calc_logic_hash" varchar(64) default '',
  "engine_version" varchar(32) default '',
  "offline_data_version" varchar(64) default '',
  "calc_time" timestamp(3) default null,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("value_id")
);
comment on table "risk_feature_value" is '特征离线计算快照表';
comment on column "risk_feature_value"."value_id" is '特征值ID';
comment on column "risk_feature_value"."variable_code" is '变量编码';
comment on column "risk_feature_value"."variable_version" is '变量版本';
comment on column "risk_feature_value"."subject_type" is '主体类型';
comment on column "risk_feature_value"."subject_hash" is '主体哈希';
comment on column "risk_feature_value"."observation_time" is '观察时点(毫秒)';
comment on column "risk_feature_value"."available_time" is '可用时点(毫秒)';
comment on column "risk_feature_value"."window_start_time" is '窗口开始时间(毫秒)';
comment on column "risk_feature_value"."window_end_time" is '窗口结束时间(毫秒)';
comment on column "risk_feature_value"."data_type" is '数据类型(STRING NUMBER BOOLEAN DATETIME JSON)';
comment on column "risk_feature_value"."value_number" is '数值结果';
comment on column "risk_feature_value"."value_string" is '字符串结果';
comment on column "risk_feature_value"."value_bool" is '布尔结果(Y/N)';
comment on column "risk_feature_value"."value_json" is 'JSON结果';
comment on column "risk_feature_value"."count_value" is '窗口计数';
comment on column "risk_feature_value"."avg_per_day" is '窗口日均值';
comment on column "risk_feature_value"."baseline_value" is '自身历史基线';
comment on column "risk_feature_value"."deviation_rate" is '相对基线偏离度';
comment on column "risk_feature_value"."quality_status" is '质量状态';
comment on column "risk_feature_value"."missing_reason" is '缺失原因';
comment on column "risk_feature_value"."calc_logic_hash" is '计算逻辑SHA-256';
comment on column "risk_feature_value"."engine_version" is '计算引擎版本';
comment on column "risk_feature_value"."offline_data_version" is '离线数据版本';
comment on column "risk_feature_value"."calc_time" is '计算时间(毫秒)';
comment on column "risk_feature_value"."create_dept" is '创建部门';
comment on column "risk_feature_value"."create_by" is '创建者';
comment on column "risk_feature_value"."create_time" is '创建时间(毫秒)';
comment on column "risk_feature_value"."update_by" is '更新者';
comment on column "risk_feature_value"."update_time" is '更新时间(毫秒)';
comment on column "risk_feature_value"."remark" is '备注';
comment on column "risk_feature_value"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_feature_value on risk_feature_value (variable_code, variable_version, subject_type, subject_hash, observation_time);
create index if not exists idx_risk_feature_value_subject on risk_feature_value (subject_type, subject_hash, observation_time);
create index if not exists idx_risk_feature_value_variable on risk_feature_value (variable_code, observation_time);

-- 风险关系网络节点表（risk_relation_node）
create table if not exists "risk_relation_node" (
  "node_id" bigint not null,
  "node_type" varchar(32) not null,
  "node_hash" varchar(64) not null,
  "first_seen_time" timestamp(3) default null,
  "last_seen_time" timestamp(3) default null,
  "risk_flag" char(1) default 'N',
  "risk_level" varchar(16) default '',
  "source_count" integer default 0,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("node_id")
);
comment on table "risk_relation_node" is '风险关系网络节点表';
comment on column "risk_relation_node"."node_id" is '节点ID';
comment on column "risk_relation_node"."node_type" is '节点类型(CUSTOMER DEVICE PHONE IDENTITY ADDRESS BANK_ACCOUNT CONTACT STORE)';
comment on column "risk_relation_node"."node_hash" is '节点哈希值';
comment on column "risk_relation_node"."first_seen_time" is '首次出现时间(毫秒)';
comment on column "risk_relation_node"."last_seen_time" is '最近出现时间(毫秒)';
comment on column "risk_relation_node"."risk_flag" is '风险标记(Y/N)';
comment on column "risk_relation_node"."risk_level" is '节点风险等级';
comment on column "risk_relation_node"."source_count" is '引用来源数';
comment on column "risk_relation_node"."create_dept" is '创建部门';
comment on column "risk_relation_node"."create_by" is '创建者';
comment on column "risk_relation_node"."create_time" is '创建时间(毫秒)';
comment on column "risk_relation_node"."update_by" is '更新者';
comment on column "risk_relation_node"."update_time" is '更新时间(毫秒)';
comment on column "risk_relation_node"."remark" is '备注';
comment on column "risk_relation_node"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_relation_node on risk_relation_node (node_type, node_hash);
create index if not exists idx_risk_relation_node_seen on risk_relation_node (node_type, last_seen_time);

-- 风险关系网络边表（risk_relation_edge）
create table if not exists "risk_relation_edge" (
  "edge_id" bigint not null,
  "source_node_id" bigint not null,
  "target_node_id" bigint not null,
  "relation_type" varchar(32) not null,
  "weight" numeric(10,6) default 1.000000,
  "first_seen_time" timestamp(3) default null,
  "last_seen_time" timestamp(3) default null,
  "source_apply_id" bigint default null,
  "source_decision_id" bigint default null,
  "source_type" varchar(32) default '',
  "evidence_ref" varchar(500) default '',
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("edge_id")
);
comment on table "risk_relation_edge" is '风险关系网络边表';
comment on column "risk_relation_edge"."edge_id" is '边ID';
comment on column "risk_relation_edge"."source_node_id" is '源节点ID';
comment on column "risk_relation_edge"."target_node_id" is '目标节点ID';
comment on column "risk_relation_edge"."relation_type" is '关系类型(SHARED_DEVICE SHARED_PHONE SHARED_ADDRESS CONTACT BANK_ACCOUNT STORE_VISIT)';
comment on column "risk_relation_edge"."weight" is '关系权重';
comment on column "risk_relation_edge"."first_seen_time" is '首次出现时间(毫秒)';
comment on column "risk_relation_edge"."last_seen_time" is '最近出现时间(毫秒)';
comment on column "risk_relation_edge"."source_apply_id" is '来源申请ID';
comment on column "risk_relation_edge"."source_decision_id" is '来源决策ID';
comment on column "risk_relation_edge"."source_type" is '来源类型';
comment on column "risk_relation_edge"."evidence_ref" is '证据引用';
comment on column "risk_relation_edge"."create_dept" is '创建部门';
comment on column "risk_relation_edge"."create_by" is '创建者';
comment on column "risk_relation_edge"."create_time" is '创建时间(毫秒)';
comment on column "risk_relation_edge"."update_by" is '更新者';
comment on column "risk_relation_edge"."update_time" is '更新时间(毫秒)';
comment on column "risk_relation_edge"."remark" is '备注';
comment on column "risk_relation_edge"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_relation_edge on risk_relation_edge (source_node_id, target_node_id, relation_type);
create index if not exists idx_risk_relation_edge_target on risk_relation_edge (target_node_id, relation_type);
create index if not exists idx_risk_relation_edge_seen on risk_relation_edge (last_seen_time);

-- 名单原始命中事实表（risk_list_hit_fact）
create table if not exists "risk_list_hit_fact" (
  "hit_fact_id" bigint not null,
  "subject_type" varchar(32) not null,
  "subject_hash" varchar(64) not null,
  "subject_id" bigint default null,
  "institution_id" bigint default null,
  "institution_code" varchar(64) default '',
  "product_id" bigint default null,
  "product_code" varchar(64) default '',
  "hit_type" varchar(32) not null,
  "hit_status" varchar(16) default 'ACTIVE',
  "severity" varchar(16) default '',
  "hit_time" timestamp(3) not null,
  "available_time" timestamp(3) default null,
  "source_type" varchar(32) default '',
  "source_ref" varchar(128) default '',
  "raw_identifier_hash" varchar(64) default '',
  "amount" numeric(18,2) default null,
  "currency" char(3) default 'MXN',
  "overdue_days" integer default 0,
  "idempotency_key" varchar(128) not null,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("hit_fact_id")
);
comment on table "risk_list_hit_fact" is '名单原始命中事实表';
comment on column "risk_list_hit_fact"."hit_fact_id" is '命中事实ID';
comment on column "risk_list_hit_fact"."subject_type" is '主体类型';
comment on column "risk_list_hit_fact"."subject_hash" is '主体哈希';
comment on column "risk_list_hit_fact"."subject_id" is '主体业务ID';
comment on column "risk_list_hit_fact"."institution_id" is '机构ID';
comment on column "risk_list_hit_fact"."institution_code" is '机构编码';
comment on column "risk_list_hit_fact"."product_id" is '产品ID';
comment on column "risk_list_hit_fact"."product_code" is '产品编码';
comment on column "risk_list_hit_fact"."hit_type" is '命中类型(QUERY APPLICATION DISBURSEMENT OVERDUE CURRENT_OVERDUE)';
comment on column "risk_list_hit_fact"."hit_status" is '命中状态(ACTIVE有效 RESOLVED已解决 NORMAL_SETTLED正常结清 EXPIRED已过期)';
comment on column "risk_list_hit_fact"."severity" is '严重度';
comment on column "risk_list_hit_fact"."hit_time" is '命中时间(毫秒)';
comment on column "risk_list_hit_fact"."available_time" is '数据可用时间(毫秒)';
comment on column "risk_list_hit_fact"."source_type" is '来源类型';
comment on column "risk_list_hit_fact"."source_ref" is '来源引用';
comment on column "risk_list_hit_fact"."raw_identifier_hash" is '原始标识哈希';
comment on column "risk_list_hit_fact"."amount" is '涉及金额';
comment on column "risk_list_hit_fact"."currency" is '币种';
comment on column "risk_list_hit_fact"."overdue_days" is '逾期天数';
comment on column "risk_list_hit_fact"."idempotency_key" is '幂等键';
comment on column "risk_list_hit_fact"."create_dept" is '创建部门';
comment on column "risk_list_hit_fact"."create_by" is '创建者';
comment on column "risk_list_hit_fact"."create_time" is '创建时间(毫秒)';
comment on column "risk_list_hit_fact"."update_by" is '更新者';
comment on column "risk_list_hit_fact"."update_time" is '更新时间(毫秒)';
comment on column "risk_list_hit_fact"."remark" is '备注';
comment on column "risk_list_hit_fact"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_list_hit_fact_idem on risk_list_hit_fact (idempotency_key);
create index if not exists idx_risk_list_hit_fact_subject on risk_list_hit_fact (subject_type, subject_hash, hit_time);
create index if not exists idx_risk_list_hit_fact_inst on risk_list_hit_fact (institution_id, hit_type, hit_status);
create index if not exists idx_risk_list_hit_fact_status on risk_list_hit_fact (hit_status, hit_time);

-- 名单样本标签成熟度表（risk_list_label_sample）
create table if not exists "risk_list_label_sample" (
  "label_sample_id" bigint not null,
  "hit_fact_id" bigint default null,
  "subject_type" varchar(32) not null,
  "subject_hash" varchar(64) not null,
  "institution_id" bigint default null,
  "product_id" bigint default null,
  "sample_type" varchar(32) default 'INSTALLMENT',
  "label_status" varchar(16) default 'IMMATURE',
  "good_bad_flag" varchar(16) default '',
  "overdue_days" integer default 0,
  "max_overdue_days" integer default 0,
  "observation_time" timestamp(3) not null,
  "performance_start_time" timestamp(3) default null,
  "performance_end_time" timestamp(3) default null,
  "matured_time" timestamp(3) default null,
  "point_in_time_status" varchar(16) default 'NOT_CHECKED',
  "source_event_id" varchar(64) default '',
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("label_sample_id")
);
comment on table "risk_list_label_sample" is '名单样本标签成熟度表';
comment on column "risk_list_label_sample"."label_sample_id" is '名单样本标签ID';
comment on column "risk_list_label_sample"."hit_fact_id" is '名单命中事实ID';
comment on column "risk_list_label_sample"."subject_type" is '主体类型';
comment on column "risk_list_label_sample"."subject_hash" is '主体哈希';
comment on column "risk_list_label_sample"."institution_id" is '机构ID';
comment on column "risk_list_label_sample"."product_id" is '产品ID';
comment on column "risk_list_label_sample"."sample_type" is '样本口径(SHORT_LOAN短贷 INSTALLMENT分期)';
comment on column "risk_list_label_sample"."label_status" is '标签状态(IMMATURE未成熟 MATURE成熟 GREY灰样本 INVALID失效)';
comment on column "risk_list_label_sample"."good_bad_flag" is '好坏标记(GOOD BAD GREY)';
comment on column "risk_list_label_sample"."overdue_days" is '逾期天数';
comment on column "risk_list_label_sample"."max_overdue_days" is '最大逾期天数';
comment on column "risk_list_label_sample"."observation_time" is '观察时点(毫秒)';
comment on column "risk_list_label_sample"."performance_start_time" is '表现期开始时间(毫秒)';
comment on column "risk_list_label_sample"."performance_end_time" is '表现期结束时间(毫秒)';
comment on column "risk_list_label_sample"."matured_time" is '成熟时间(毫秒)';
comment on column "risk_list_label_sample"."point_in_time_status" is '时点校验状态(NOT_CHECKED PASSED FAILED)';
comment on column "risk_list_label_sample"."source_event_id" is '来源事件编号';
comment on column "risk_list_label_sample"."create_dept" is '创建部门';
comment on column "risk_list_label_sample"."create_by" is '创建者';
comment on column "risk_list_label_sample"."create_time" is '创建时间(毫秒)';
comment on column "risk_list_label_sample"."update_by" is '更新者';
comment on column "risk_list_label_sample"."update_time" is '更新时间(毫秒)';
comment on column "risk_list_label_sample"."remark" is '备注';
comment on column "risk_list_label_sample"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_list_label_sample on risk_list_label_sample (hit_fact_id, sample_type, observation_time);
create index if not exists idx_risk_list_label_subject on risk_list_label_sample (subject_type, subject_hash, observation_time);
create index if not exists idx_risk_list_label_maturity on risk_list_label_sample (label_status, performance_end_time);

-- 名单特征宽表与评分表（risk_list_feature_wide）
create table if not exists "risk_list_feature_wide" (
  "feature_id" bigint not null,
  "subject_type" varchar(32) not null,
  "subject_hash" varchar(64) not null,
  "snapshot_time" timestamp(3) not null,
  "institution_id" bigint default null,
  "product_id" bigint default null,
  "scoring_version" varchar(32) not null,
  "tier1_hit_count" integer default 0,
  "tier2_hit_count" integer default 0,
  "tier3_hit_count" integer default 0,
  "recent_hit_days" integer default null,
  "max_severity" varchar(16) default '',
  "institution_credibility" numeric(10,6) default null,
  "product_similarity" numeric(10,6) default null,
  "raw_score" numeric(18,6) default null,
  "list_level" varchar(8) default '',
  "detail_json" text default null,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("feature_id")
);
comment on table "risk_list_feature_wide" is '名单特征宽表与评分表';
comment on column "risk_list_feature_wide"."feature_id" is '名单特征ID';
comment on column "risk_list_feature_wide"."subject_type" is '主体类型';
comment on column "risk_list_feature_wide"."subject_hash" is '主体哈希';
comment on column "risk_list_feature_wide"."snapshot_time" is '快照时间(毫秒)';
comment on column "risk_list_feature_wide"."institution_id" is '机构ID';
comment on column "risk_list_feature_wide"."product_id" is '产品ID';
comment on column "risk_list_feature_wide"."scoring_version" is '评分版本';
comment on column "risk_list_feature_wide"."tier1_hit_count" is '高可信近端命中数';
comment on column "risk_list_feature_wide"."tier2_hit_count" is '中可信命中数';
comment on column "risk_list_feature_wide"."tier3_hit_count" is '低可信或远期命中数';
comment on column "risk_list_feature_wide"."recent_hit_days" is '最近命中距今天数';
comment on column "risk_list_feature_wide"."max_severity" is '最大严重度';
comment on column "risk_list_feature_wide"."institution_credibility" is '机构可信度';
comment on column "risk_list_feature_wide"."product_similarity" is '产品相似度';
comment on column "risk_list_feature_wide"."raw_score" is '原始评分';
comment on column "risk_list_feature_wide"."list_level" is '名单等级(A-E)';
comment on column "risk_list_feature_wide"."detail_json" is '评分构成明细(JSON)';
comment on column "risk_list_feature_wide"."create_dept" is '创建部门';
comment on column "risk_list_feature_wide"."create_by" is '创建者';
comment on column "risk_list_feature_wide"."create_time" is '创建时间(毫秒)';
comment on column "risk_list_feature_wide"."update_by" is '更新者';
comment on column "risk_list_feature_wide"."update_time" is '更新时间(毫秒)';
comment on column "risk_list_feature_wide"."remark" is '备注';
comment on column "risk_list_feature_wide"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_list_feature_wide on risk_list_feature_wide (subject_type, subject_hash, snapshot_time, scoring_version);
create index if not exists idx_risk_list_feature_level on risk_list_feature_wide (list_level, snapshot_time);
create index if not exists idx_risk_list_feature_inst on risk_list_feature_wide (institution_id);

-- 名单机构维表（risk_list_institution_dim）
create table if not exists "risk_list_institution_dim" (
  "institution_id" bigint not null,
  "institution_code" varchar(64) not null,
  "institution_name" varchar(255) not null,
  "institution_level" varchar(32) default '',
  "institution_type" varchar(32) default '',
  "country_code" char(2) default 'MX',
  "credibility_score" numeric(10,6) default 1.000000,
  "dim_status" varchar(16) default 'ACTIVE',
  "effective_time" timestamp(3) default null,
  "expire_time" timestamp(3) default null,
  "version_no" integer default 1,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("institution_id")
);
comment on table "risk_list_institution_dim" is '名单机构维表';
comment on column "risk_list_institution_dim"."institution_id" is '机构ID';
comment on column "risk_list_institution_dim"."institution_code" is '机构编码';
comment on column "risk_list_institution_dim"."institution_name" is '机构名称';
comment on column "risk_list_institution_dim"."institution_level" is '机构层级';
comment on column "risk_list_institution_dim"."institution_type" is '机构类型(BANK FINTECH CREDIT_BUREAU RETAIL_CREDIT UNION)';
comment on column "risk_list_institution_dim"."country_code" is '国家代码';
comment on column "risk_list_institution_dim"."credibility_score" is '机构可信度';
comment on column "risk_list_institution_dim"."dim_status" is '维度状态(ACTIVE有效 INACTIVE停用)';
comment on column "risk_list_institution_dim"."effective_time" is '生效时间(毫秒)';
comment on column "risk_list_institution_dim"."expire_time" is '失效时间(毫秒)';
comment on column "risk_list_institution_dim"."version_no" is '维度版本';
comment on column "risk_list_institution_dim"."create_dept" is '创建部门';
comment on column "risk_list_institution_dim"."create_by" is '创建者';
comment on column "risk_list_institution_dim"."create_time" is '创建时间(毫秒)';
comment on column "risk_list_institution_dim"."update_by" is '更新者';
comment on column "risk_list_institution_dim"."update_time" is '更新时间(毫秒)';
comment on column "risk_list_institution_dim"."remark" is '备注';
comment on column "risk_list_institution_dim"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_list_institution_code on risk_list_institution_dim (institution_code);
create index if not exists idx_risk_list_institution_type on risk_list_institution_dim (institution_type, dim_status);

-- 名单产品维表（risk_list_product_dim）
create table if not exists "risk_list_product_dim" (
  "product_dim_id" bigint not null,
  "product_code" varchar(64) not null,
  "product_name" varchar(128) default '',
  "institution_id" bigint default null,
  "product_type" varchar(32) default '',
  "term_min" integer default 0,
  "term_max" integer default 0,
  "installment_count" integer default 0,
  "country_code" char(2) default 'MX',
  "dim_status" varchar(16) default 'ACTIVE',
  "effective_time" timestamp(3) default null,
  "expire_time" timestamp(3) default null,
  "version_no" integer default 1,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("product_dim_id")
);
comment on table "risk_list_product_dim" is '名单产品维表';
comment on column "risk_list_product_dim"."product_dim_id" is '产品维度ID';
comment on column "risk_list_product_dim"."product_code" is '产品编码';
comment on column "risk_list_product_dim"."product_name" is '产品名称';
comment on column "risk_list_product_dim"."institution_id" is '所属机构ID';
comment on column "risk_list_product_dim"."product_type" is '产品类型(CASH SHORT_LOAN INSTALLMENT CREDIT_CARD REVOLVING)';
comment on column "risk_list_product_dim"."term_min" is '最小期限';
comment on column "risk_list_product_dim"."term_max" is '最大期限';
comment on column "risk_list_product_dim"."installment_count" is '期数';
comment on column "risk_list_product_dim"."country_code" is '国家代码';
comment on column "risk_list_product_dim"."dim_status" is '维度状态(ACTIVE INACTIVE)';
comment on column "risk_list_product_dim"."effective_time" is '生效时间(毫秒)';
comment on column "risk_list_product_dim"."expire_time" is '失效时间(毫秒)';
comment on column "risk_list_product_dim"."version_no" is '维度版本';
comment on column "risk_list_product_dim"."create_dept" is '创建部门';
comment on column "risk_list_product_dim"."create_by" is '创建者';
comment on column "risk_list_product_dim"."create_time" is '创建时间(毫秒)';
comment on column "risk_list_product_dim"."update_by" is '更新者';
comment on column "risk_list_product_dim"."update_time" is '更新时间(毫秒)';
comment on column "risk_list_product_dim"."remark" is '备注';
comment on column "risk_list_product_dim"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_list_product_code on risk_list_product_dim (product_code);
create index if not exists idx_risk_list_product_inst on risk_list_product_dim (institution_id, product_type, dim_status);

-- 外部数据预算配额表（risk_external_budget）
create table if not exists "risk_external_budget" (
  "budget_id" bigint not null,
  "datasource_code" varchar(64) not null,
  "period_type" varchar(16) default 'DAILY',
  "budget_date" date not null,
  "scene_code" varchar(32) default '',
  "product_id" bigint default 0,
  "quota_limit" bigint default 0,
  "used_count" bigint default 0,
  "cost_limit" numeric(18,4) default 0.0000,
  "cost_amount" numeric(18,4) default 0.0000,
  "alert_threshold" numeric(10,6) default 0.800000,
  "budget_status" varchar(16) default 'ACTIVE',
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("budget_id")
);
comment on table "risk_external_budget" is '外部数据预算配额表';
comment on column "risk_external_budget"."budget_id" is '预算记录ID';
comment on column "risk_external_budget"."datasource_code" is '数据源编码';
comment on column "risk_external_budget"."period_type" is '周期类型(DAILY日 MONTHLY月)';
comment on column "risk_external_budget"."budget_date" is '预算周期日期';
comment on column "risk_external_budget"."scene_code" is '场景编码';
comment on column "risk_external_budget"."product_id" is '产品ID(0表示全部)';
comment on column "risk_external_budget"."quota_limit" is '调用配额上限(0不限额)';
comment on column "risk_external_budget"."used_count" is '已使用次数';
comment on column "risk_external_budget"."cost_limit" is '成本预算上限';
comment on column "risk_external_budget"."cost_amount" is '已发生成本';
comment on column "risk_external_budget"."alert_threshold" is '告警阈值比例';
comment on column "risk_external_budget"."budget_status" is '预算状态(ACTIVE正常 THROTTLED限流 EXCEEDED超限)';
comment on column "risk_external_budget"."create_dept" is '创建部门';
comment on column "risk_external_budget"."create_by" is '创建者';
comment on column "risk_external_budget"."create_time" is '创建时间(毫秒)';
comment on column "risk_external_budget"."update_by" is '更新者';
comment on column "risk_external_budget"."update_time" is '更新时间(毫秒)';
comment on column "risk_external_budget"."remark" is '备注';
comment on column "risk_external_budget"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_external_budget on risk_external_budget (datasource_code, period_type, budget_date, scene_code, product_id);
create index if not exists idx_risk_external_budget_date on risk_external_budget (budget_date, datasource_code);

-- 外部数据结果缓存表（risk_external_cache）
create table if not exists "risk_external_cache" (
  "cache_id" bigint not null,
  "datasource_code" varchar(64) not null,
  "subject_type" varchar(32) not null,
  "subject_hash" varchar(64) not null,
  "cache_key" varchar(128) not null,
  "data_version" varchar(64) default '',
  "response_status" varchar(16) default 'SUCCESS',
  "response_json" text default null,
  "response_hash" varchar(64) default '',
  "fetched_time" timestamp(3) default null,
  "expire_time" timestamp(3) not null,
  "cost_amount" numeric(18,4) default 0.0000,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("cache_id")
);
comment on table "risk_external_cache" is '外部数据结果缓存表';
comment on column "risk_external_cache"."cache_id" is '缓存ID';
comment on column "risk_external_cache"."datasource_code" is '数据源编码';
comment on column "risk_external_cache"."subject_type" is '主体类型';
comment on column "risk_external_cache"."subject_hash" is '主体哈希';
comment on column "risk_external_cache"."cache_key" is '缓存键';
comment on column "risk_external_cache"."data_version" is '数据版本';
comment on column "risk_external_cache"."response_status" is '响应状态(SUCCESS成功 TIMEOUT超时 FAILED失败)';
comment on column "risk_external_cache"."response_json" is '响应报文(JSON,敏感字段加密)';
comment on column "risk_external_cache"."response_hash" is '响应SHA-256';
comment on column "risk_external_cache"."fetched_time" is '获取时间(毫秒)';
comment on column "risk_external_cache"."expire_time" is '缓存失效时间(毫秒)';
comment on column "risk_external_cache"."cost_amount" is '本次调用成本';
comment on column "risk_external_cache"."create_dept" is '创建部门';
comment on column "risk_external_cache"."create_by" is '创建者';
comment on column "risk_external_cache"."create_time" is '创建时间(毫秒)';
comment on column "risk_external_cache"."update_by" is '更新者';
comment on column "risk_external_cache"."update_time" is '更新时间(毫秒)';
comment on column "risk_external_cache"."remark" is '备注';
comment on column "risk_external_cache"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_external_cache_key on risk_external_cache (cache_key);
create index if not exists idx_risk_external_cache_subject on risk_external_cache (datasource_code, subject_type, subject_hash);
create index if not exists idx_risk_external_cache_expire on risk_external_cache (expire_time);

-- 模型监控快照表（risk_model_monitor_snapshot）
create table if not exists "risk_model_monitor_snapshot" (
  "snapshot_id" bigint not null,
  "model_id" bigint not null,
  "model_version_id" bigint not null,
  "model_code" varchar(64) not null,
  "model_version" varchar(32) not null,
  "window_type" varchar(16) default 'DAILY',
  "window_start_time" timestamp(3) not null,
  "window_end_time" timestamp(3) not null,
  "sample_count" bigint default 0,
  "mature_sample_count" bigint default 0,
  "psi" numeric(18,6) default null,
  "ks" numeric(18,6) default null,
  "auc" numeric(18,6) default null,
  "calibration" numeric(18,6) default null,
  "alert_level" varchar(16) default 'NORMAL',
  "metrics_json" text default null,
  "report_uri" varchar(500) default '',
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("snapshot_id")
);
comment on table "risk_model_monitor_snapshot" is '模型监控快照表';
comment on column "risk_model_monitor_snapshot"."snapshot_id" is '监控快照ID';
comment on column "risk_model_monitor_snapshot"."model_id" is '模型ID';
comment on column "risk_model_monitor_snapshot"."model_version_id" is '模型版本ID';
comment on column "risk_model_monitor_snapshot"."model_code" is '模型编码';
comment on column "risk_model_monitor_snapshot"."model_version" is '模型版本';
comment on column "risk_model_monitor_snapshot"."window_type" is '窗口类型(DAILY WEEKLY MONTHLY)';
comment on column "risk_model_monitor_snapshot"."window_start_time" is '窗口开始时间(毫秒)';
comment on column "risk_model_monitor_snapshot"."window_end_time" is '窗口结束时间(毫秒)';
comment on column "risk_model_monitor_snapshot"."sample_count" is '观察样本数';
comment on column "risk_model_monitor_snapshot"."mature_sample_count" is '成熟样本数';
comment on column "risk_model_monitor_snapshot"."psi" is 'PSI稳定性指标';
comment on column "risk_model_monitor_snapshot"."ks" is 'KS区分度指标';
comment on column "risk_model_monitor_snapshot"."auc" is 'AUC区分度指标';
comment on column "risk_model_monitor_snapshot"."calibration" is '校准指标';
comment on column "risk_model_monitor_snapshot"."alert_level" is '告警级别(NORMAL正常 WARN预警 BREACH越界)';
comment on column "risk_model_monitor_snapshot"."metrics_json" is '完整指标(JSON)';
comment on column "risk_model_monitor_snapshot"."report_uri" is '监控报告URI';
comment on column "risk_model_monitor_snapshot"."create_dept" is '创建部门';
comment on column "risk_model_monitor_snapshot"."create_by" is '创建者';
comment on column "risk_model_monitor_snapshot"."create_time" is '创建时间(毫秒)';
comment on column "risk_model_monitor_snapshot"."update_by" is '更新者';
comment on column "risk_model_monitor_snapshot"."update_time" is '更新时间(毫秒)';
comment on column "risk_model_monitor_snapshot"."remark" is '备注';
comment on column "risk_model_monitor_snapshot"."del_flag" is '删除标志(0存在 1删除)';
create unique index if not exists uk_risk_model_monitor_snapshot on risk_model_monitor_snapshot (model_version_id, window_type, window_start_time);
create index if not exists idx_risk_model_monitor_alert on risk_model_monitor_snapshot (alert_level, window_end_time);
create index if not exists idx_risk_model_monitor_model on risk_model_monitor_snapshot (model_id, window_end_time);

-- 告警闭环审计字段
alter table if exists "risk_alert" add column if not exists "alert_category" varchar(32) default '';
alter table if exists "risk_alert" add column if not exists "confirmed_by" bigint default null;
alter table if exists "risk_alert" add column if not exists "confirmed_by_name" varchar(64) default '';
alter table if exists "risk_alert" add column if not exists "confirmed_time" timestamp(3) default null;
alter table if exists "risk_alert" add column if not exists "located_by" bigint default null;
alter table if exists "risk_alert" add column if not exists "located_by_name" varchar(64) default '';
alter table if exists "risk_alert" add column if not exists "located_time" timestamp(3) default null;
alter table if exists "risk_alert" add column if not exists "located_reason" varchar(500) default '';
alter table if exists "risk_alert" add column if not exists "located_version" varchar(128) default '';
alter table if exists "risk_alert" add column if not exists "handled_by" bigint default null;
alter table if exists "risk_alert" add column if not exists "handled_by_name" varchar(64) default '';
alter table if exists "risk_alert" add column if not exists "handled_time" timestamp(3) default null;
alter table if exists "risk_alert" add column if not exists "handled_action" varchar(500) default '';
alter table if exists "risk_alert" add column if not exists "recovered_by" bigint default null;
alter table if exists "risk_alert" add column if not exists "recovered_by_name" varchar(64) default '';
alter table if exists "risk_alert" add column if not exists "recovered_time" timestamp(3) default null;
alter table if exists "risk_alert" add column if not exists "recovered_flag" char(1) default '';
alter table if exists "risk_alert" add column if not exists "recovered_result" varchar(500) default '';
alter table if exists "risk_alert" add column if not exists "reviewed_by" bigint default null;
alter table if exists "risk_alert" add column if not exists "reviewed_by_name" varchar(64) default '';
alter table if exists "risk_alert" add column if not exists "reviewed_time" timestamp(3) default null;
alter table if exists "risk_alert" add column if not exists "review_conclusion" varchar(500) default '';
alter table if exists "risk_alert" add column if not exists "closure_history" text default null;
-- 贷后事件扩展字段
alter table if exists "risk_behavior_view" add column if not exists "remaining_amount" numeric(18,2) default null;
alter table if exists "risk_behavior_view" add column if not exists "partial_repayment_count" integer default 0;
alter table if exists "risk_behavior_view" add column if not exists "extension_count" integer default 0;
alter table if exists "risk_behavior_view" add column if not exists "complaint_count" integer default 0;
alter table if exists "risk_behavior_view" add column if not exists "contact_change_count" integer default 0;
-- 催收效果观察期字段
alter table if exists "risk_collection_outcome" add column if not exists "observation_end_time" timestamp(3) default null;
alter table if exists "risk_collection_outcome" add column if not exists "maturity_status" varchar(16) default 'OBSERVING';
alter table if exists "risk_collection_outcome" add column if not exists "matured_time" timestamp(3) default null;
alter table if exists "risk_collection_outcome" add column if not exists "pre_risk_score" numeric(18,6) default null;
alter table if exists "risk_collection_outcome" add column if not exists "post_risk_score" numeric(18,6) default null;
alter table if exists "risk_collection_outcome" add column if not exists "recovered_amount" numeric(18,2) default 0.00;
alter table if exists "risk_collection_outcome" add column if not exists "overdue_amount" numeric(18,2) default 0.00;
-- risk_decision 门店上下文
alter table if exists "risk_decision" add column if not exists "store_code" varchar(64) default '';

-- 内部勾结监测事实与预警
create table if not exists "risk_insider_fact" (
  "fact_id" bigint primary key,
  "fact_no" varchar(64),
  "decision_id" bigint,
  "apply_id" bigint,
  "customer_id" bigint,
  "scene_code" varchar(32),
  "product_id" bigint,
  "store_id" varchar(64),
  "store_no" varchar(64),
  "store_name" varchar(255),
  "employee_id" varchar(64),
  "employee_no" varchar(64),
  "employee_name" varchar(255),
  "salesperson_id" varchar(64),
  "salesperson_name" varchar(255),
  "operate_time" timestamp(3),
  "decision_result" varchar(32),
  "final_flag" char(1) default 'N',
  "pass_flag" char(1) default 'N',
  "approved_amount" numeric(18,2),
  "outcome_status" varchar(32) default 'PENDING',
  "overdue_flag" char(1) default 'N',
  "bad_debt_flag" char(1) default 'N',
  "off_hours_flag" char(1) default 'N',
  "key_field_edit_count" integer default 0,
  "batch_key" varchar(128),
  "source" varchar(32) default 'DECISION',
  "remark" varchar(500),
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(3),
  "update_by" bigint,
  "update_time" timestamp(3),
  "del_flag" char(1) default '0'
);

create unique index if not exists "uk_risk_insider_fact_decision" on "risk_insider_fact" ("decision_id");

create index if not exists "idx_risk_insider_fact_employee" on "risk_insider_fact" ("employee_id", "operate_time");

create index if not exists "idx_risk_insider_fact_store" on "risk_insider_fact" ("store_id", "operate_time");

create index if not exists "idx_risk_insider_fact_customer" on "risk_insider_fact" ("customer_id", "operate_time");

create table if not exists "risk_insider_alert" (
  "alert_id" bigint primary key,
  "alert_no" varchar(64),
  "alert_type" varchar(64),
  "subject_type" varchar(32),
  "subject_key" varchar(128),
  "subject_ref_hash" varchar(64),
  "store_ref_hash" varchar(64),
  "employee_ref_hash" varchar(64),
  "alert_level" varchar(16),
  "alert_status" varchar(16) default 'OPEN',
  "review_status" varchar(16) default 'PENDING',
  "assignee_id" bigint,
  "assignee_name" varchar(128),
  "window_start_time" timestamp(3),
  "window_end_time" timestamp(3),
  "handled_count" integer default 0,
  "pass_count" integer default 0,
  "bad_debt_count" integer default 0,
  "pass_rate" numeric(10,4),
  "bad_debt_rate" numeric(10,4),
  "peer_pass_rate" numeric(10,4),
  "peer_bad_debt_rate" numeric(10,4),
  "pass_rate_deviation" numeric(10,4),
  "bad_debt_rate_deviation" numeric(10,4),
  "off_hours_count_7d" integer default 0,
  "customer_concentration_ratio" numeric(10,4),
  "key_field_edit_count" integer default 0,
  "comparison_metrics" text,
  "evidence_data" text,
  "first_detected_time" timestamp(3),
  "last_detected_time" timestamp(3),
  "claim_time" timestamp(3),
  "review_time" timestamp(3),
  "closed_time" timestamp(3),
  "review_result" varchar(16),
  "review_opinion" varchar(1000),
  "version" integer default 0,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(3),
  "update_by" bigint,
  "update_time" timestamp(3),
  "del_flag" char(1) default '0'
);

create unique index if not exists "uk_risk_insider_alert_no" on "risk_insider_alert" ("alert_no");

create index if not exists "idx_risk_insider_alert_subject" on "risk_insider_alert" ("subject_type", "subject_key", "alert_status");

create index if not exists "idx_risk_insider_alert_review" on "risk_insider_alert" ("review_status", "assignee_id");

create table if not exists "risk_postloan_strategy" (
  "strategy_id" bigint not null,
  "strategy_code" varchar(64) not null,
  "strategy_name" varchar(128) not null,
  "status" varchar(16) default 'ACTIVE',
  "current_version_id" bigint default null,
  "description" varchar(500) default '',
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("strategy_id")
);

create unique index if not exists "uk_risk_postloan_strategy_code" on "risk_postloan_strategy" ("strategy_code");

create table if not exists "risk_postloan_strategy_version" (
  "version_id" bigint not null,
  "strategy_id" bigint not null,
  "version_no" varchar(32) not null,
  "release_mode" varchar(16) default 'CHAMPION',
  "gray_percentage" numeric(5,2) default 100,
  "product_code" varchar(64) default '*',
  "overdue_stage" varchar(16) default 'ALL',
  "customer_group" varchar(64) default '*',
  "min_behavior_score" numeric(18,6) default null,
  "max_behavior_score" numeric(18,6) default null,
  "definition_json" text,
  "version_status" varchar(24) default 'PENDING_APPROVAL',
  "artifact_hash" varchar(64) default '',
  "submitted_by" varchar(64) default '',
  "approved_by" varchar(64) default '',
  "approved_time" timestamp(3) default null,
  "approval_opinion" varchar(500) default '',
  "effective_time" timestamp(3) default null,
  "expire_time" timestamp(3) default null,
  "previous_version_id" bigint default null,
  "priority" integer default 100,
  "create_dept" bigint default null,
  "create_by" bigint default null,
  "create_time" timestamp(3) default null,
  "update_by" bigint default null,
  "update_time" timestamp(3) default null,
  "remark" varchar(500) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("version_id")
);

create unique index if not exists "uk_risk_postloan_version_no" on "risk_postloan_strategy_version" ("strategy_id", "version_no");

create index if not exists "idx_risk_postloan_version_status" on "risk_postloan_strategy_version" ("version_status", "release_mode");

create index if not exists "idx_risk_postloan_version_route" on "risk_postloan_strategy_version" ("product_code", "overdue_stage", "customer_group");

create table if not exists "risk_postloan_strategy_diff" (
  "diff_id" bigint not null,
  "event_id" varchar(64) not null,
  "customer_id" bigint default null,
  "loan_contract_id" bigint default null,
  "champion_version_id" bigint default null,
  "candidate_version_id" bigint not null,
  "candidate_mode" varchar(16) not null,
  "applied_flag" char(1) default 'N',
  "champion_result_json" text,
  "candidate_result_json" text,
  "diff_json" text,
  "occurred_time" timestamp(3) default null,
  "create_time" timestamp(3) default null,
  "del_flag" char(1) default '0',
  PRIMARY KEY ("diff_id")
);

create index if not exists "idx_risk_postloan_diff_event" on "risk_postloan_strategy_diff" ("event_id");

create index if not exists "idx_risk_postloan_diff_candidate" on "risk_postloan_strategy_diff" ("candidate_version_id", "occurred_time");

CREATE TABLE IF NOT EXISTS "risk_metric_definition" (
  "definition_id" bigint NOT NULL,
  "metric_code" varchar(64) NOT NULL,
  "metric_name" varchar(128) NOT NULL,
  "version_no" integer NOT NULL,
  "window_type" varchar(16) NOT NULL DEFAULT 'DAY',
  "window_days" integer DEFAULT 30,
  "definition_json" text NOT NULL,
  "definition_hash" varchar(64) DEFAULT '',
  "data_source" varchar(64) DEFAULT '',
  "status" varchar(16) DEFAULT 'ACTIVE',
  "effective_time" timestamp(3) DEFAULT NULL,
  "change_note" varchar(500) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(3),
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(3),
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("definition_id")
);

CREATE UNIQUE INDEX IF NOT EXISTS "uk_risk_metric_code_version" ON "risk_metric_definition" ("metric_code", "version_no");

CREATE INDEX IF NOT EXISTS "idx_risk_metric_code_status" ON "risk_metric_definition" ("metric_code", "status");

CREATE TABLE IF NOT EXISTS "risk_external_cost_record" (
  "cost_record_id" bigint NOT NULL,
  "decision_id" bigint DEFAULT NULL,
  "product_id" bigint DEFAULT NULL,
  "channel_code" varchar(32) DEFAULT '',
  "strategy_node_id" varchar(64) DEFAULT '',
  "node_code" varchar(64) DEFAULT '',
  "datasource_code" varchar(64) NOT NULL,
  "billing_mode" varchar(32) DEFAULT 'PER_CALL',
  "request_key" varchar(128) DEFAULT '',
  "cache_hit" char(1) DEFAULT 'N',
  "duplicate_blocked" char(1) DEFAULT 'N',
  "fee_amount" numeric(18,6) DEFAULT 0,
  "saved_amount" numeric(18,6) DEFAULT 0,
  "currency" char(3) DEFAULT 'MXN',
  "call_time" timestamp(3) DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(3),
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(3),
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("cost_record_id")
);

CREATE INDEX IF NOT EXISTS "idx_risk_external_cost_time" ON "risk_external_cost_record" ("call_time", "datasource_code");

CREATE INDEX IF NOT EXISTS "idx_risk_external_cost_decision" ON "risk_external_cost_record" ("decision_id");

CREATE INDEX IF NOT EXISTS "idx_risk_external_cost_request" ON "risk_external_cost_record" ("request_key");
