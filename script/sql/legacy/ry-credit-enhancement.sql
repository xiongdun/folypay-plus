-- ----------------------------
-- FolyPay-Plus 信贷风控增强：信贷侧新增表、字段与索引（MySQL 8.4 增量）
-- 目标库: ry-credit（polypay_plus_credit），执行前请备份；可与现有数据共存
-- 回滚: ry-credit-enhancement-rollback.sql；重建脚本已同步
-- ----------------------------

-- credit_product 扩展字段
alter table credit_product add column current_risk_config_id bigint(20) default null comment '当前生效风险配置版本ID';
-- credit_approved_offer 风险方案快照字段
alter table credit_approved_offer add column risk_grade varchar(32) default '' comment '风险等级';
alter table credit_approved_offer add column disposition_code varchar(64) default '' comment '风险处置码';
alter table credit_approved_offer add column risk_decision_id bigint(20) default null comment '风险决策ID';
alter table credit_approved_offer add column risk_suggest_amount decimal(18,2) default null comment '风险建议额度';
alter table credit_approved_offer add column risk_suggest_term int(11) default null comment '风险建议期限';
alter table credit_approved_offer add column risk_suggest_rate decimal(10,6) default null comment '风险建议利率';
alter table credit_approved_offer add column customer_message_key varchar(128) default '' comment '客户可见文案键';
alter table credit_approved_offer add column risk_config_id bigint(20) default null comment '采用的产品风险配置版本ID';
alter table credit_approved_offer add column risk_config_version int(11) default null comment '采用的产品风险配置版本号';
alter table credit_approved_offer add column cat_rate decimal(10,6) default null comment '重算后的CAT总年化成本';
alter table credit_approved_offer add column cat_calc_version varchar(32) default '' comment 'CAT计算口径版本';
alter table credit_approved_offer add column earliest_disburse_time datetime(3) default null comment '最早可放款时间(毫秒)';
alter table credit_approved_offer add column trial_flag char(1) default 'N' comment '低额试放标志';
alter table credit_approved_offer add column down_payment_amount decimal(18,2) default null comment '首付金额';
alter table credit_approved_offer add column down_payment_rate decimal(10,6) default null comment '首付比例';
-- collection_record 扩展字段
alter table collection_record add column case_id bigint(20) default null comment '关联催收案件ID';
alter table collection_record add column structured_result varchar(64) default '' comment '结构化催收结果';
alter table collection_record add column structured_payload text default null comment '结构化结果报文(JSON)';
alter table collection_record add column promise_amount decimal(18,2) default null comment '承诺还款金额';
alter table collection_record add column contact_channel varchar(32) default '' comment '触达渠道';
alter table collection_record add column receipt_no varchar(64) default '' comment '外部触达回执号';
-- credit_customer_device 扩展字段
alter table credit_customer_device add column device_hash varchar(64) default '' comment '设备标识哈希';
alter table credit_customer_device add column proxy_flag char(1) default '0' comment '是否代理/VPN(0否 1是)';
alter table credit_customer_device add column sensor_consistent char(1) default 'Y' comment '传感器一致性(Y一致 N异常)';
alter table credit_customer_device add column capture_version varchar(32) default '' comment '采集SDK版本';
alter table credit_customer_device add column device_risk_summary text default null comment '设备风险摘要(JSON)';
alter table credit_customer_device add column missing_reason varchar(64) default '' comment '设备标识缺失原因';
-- credit_identity_verification 扩展字段
alter table credit_identity_verification add column decision_id bigint(20) default null comment '关联风险决策ID';
alter table credit_identity_verification add column step_up_id bigint(20) default null comment '关联风险加验指令ID';
alter table credit_identity_verification add column attempt_limit int(11) default null comment '允许尝试次数';
alter table credit_identity_verification add column attempt_no int(11) default 0 comment '当前尝试序号';
-- credit_risk_action 扩展字段
alter table credit_risk_action add column decision_id bigint(20) default null comment '关联风险决策ID';
alter table credit_risk_action add column structured_result text default null comment '结构化处置结果(JSON)';
alter table credit_risk_action add column earliest_disburse_time datetime(3) default null comment '最早放款时间(毫秒)';
alter table credit_risk_action add column previous_amount decimal(18,2) default null comment '调整前额度或金额';
alter table credit_risk_action add column adjusted_amount decimal(18,2) default null comment '调整后额度或金额';
alter table credit_risk_action add column previous_term int(11) default null comment '调整前期限';
alter table credit_risk_action add column adjusted_term int(11) default null comment '调整后期限';
alter table credit_risk_action add column previous_rate decimal(10,6) default null comment '调整前利率';
alter table credit_risk_action add column adjusted_rate decimal(10,6) default null comment '调整后利率';
alter table credit_risk_action add column line_change_type varchar(32) default '' comment '额度变动类型';
alter table credit_risk_action add column collection_case_id bigint(20) default null comment '关联催收案件ID';
alter table credit_risk_action add column promise_id bigint(20) default null comment '关联还款承诺ID';
-- loan_apply 用信快照与批准条件字段
alter table loan_apply add column risk_snapshot longtext default null comment '风险决策开始时固定的用信快照(JSON)';
alter table loan_apply add column risk_snapshot_hash varchar(64) default '' comment '用信快照SHA-256';
alter table loan_apply add column risk_snapshot_time datetime(3) default null comment '用信快照固定时间';
alter table loan_apply add column risk_decision_expire_time datetime(3) default null comment '风险决策有效期截止时间';
alter table loan_apply add column approved_amount decimal(18,2) default null comment '风险最终批准金额';
alter table loan_apply add column approved_term int(11) default null comment '风险最终批准期限';
alter table loan_apply add column approved_rate decimal(10,6) default null comment '风险最终批准利率';
alter table collection_record add index idx_collection_record_case (case_id);
alter table credit_customer_device add index idx_credit_device_hash (device_hash);
alter table credit_identity_verification add index idx_credit_identity_decision (decision_id);
alter table credit_risk_action add index idx_credit_risk_action_decision (decision_id);

-- 信贷产品风险配置版本表（credit_product_risk_config）
create table credit_product_risk_config (
  risk_config_id bigint(20) not null comment '风险配置版本ID',
  product_id bigint(20) not null comment '产品ID',
  version_no int(11) not null comment '配置版本号',
  config_status varchar(32) default 'DRAFT' comment '配置状态(DRAFT草稿 PENDING_APPROVAL待审批 APPROVED已批准 ACTIVE生效中 REJECTED已拒绝 ROLLED_BACK已回滚)',
  base_rate decimal(10,6) default null comment '基础年利率',
  min_interest_rate decimal(10,6) default null comment '允许最低执行年利率',
  max_interest_rate decimal(10,6) default null comment '允许最高执行年利率',
  risk_premium_cap decimal(10,6) default null comment '风险溢价上限',
  risk_grade_rates_json text default null comment '风险等级对应利率档位(JSON)',
  cat_calc_version varchar(32) default '' comment 'CAT计算口径版本',
  min_amount decimal(18,2) default null comment '风险建议最小额度',
  max_amount decimal(18,2) default null comment '风险建议最大额度',
  trial_min_amount decimal(18,2) default null comment '低额试放下限',
  term_options_json text default null comment '允许期限档位(JSON)',
  min_down_payment_rate decimal(10,6) default null comment '分期最低首付比例',
  max_dti_rate decimal(10,6) default null comment '月供收入比上限',
  auto_effective_flag char(1) default 'N' comment '风险通过后允许自动生效(Y/N)',
  change_summary varchar(1000) default '' comment '变更摘要',
  submitted_by varchar(128) default '' comment '提交人',
  submitted_time datetime(3) default null comment '提交时间(毫秒)',
  approved_by varchar(128) default '' comment '审批人',
  approved_time datetime(3) default null comment '审批时间(毫秒)',
  effective_time datetime(3) default null comment '生效时间(毫秒)',
  expire_time datetime(3) default null comment '失效时间(毫秒)',
  config_hash varchar(64) default '' comment '配置摘要SHA-256',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (risk_config_id),
  unique key uk_credit_product_risk_config (product_id, version_no),
  key idx_credit_product_risk_status (product_id, config_status, effective_time)
) engine=innodb comment = '信贷产品风险配置版本表';

-- 催收案件表（credit_collection_case）
create table credit_collection_case (
  case_id bigint(20) not null comment '催收案件ID',
  case_no varchar(64) not null comment '案件编号',
  loan_contract_id bigint(20) not null comment '借据ID',
  customer_id bigint(20) not null comment '客户ID',
  apply_id bigint(20) default null comment '授信申请ID',
  product_id bigint(20) default null comment '产品ID',
  admin_case_id bigint(20) default null comment '兼容既有催收领取案件ID',
  overdue_days int(11) default 0 comment '逾期天数',
  overdue_amount decimal(18,2) default 0.00 comment '逾期金额',
  remaining_periods int(11) default 0 comment '剩余期数',
  region_code varchar(32) default '' comment '地区编码',
  risk_level varchar(16) default '' comment '风险等级',
  behavior_score decimal(18,6) default null comment '行为评分',
  channel varchar(32) default '' comment '来源渠道',
  case_status varchar(32) default 'NEW' comment '案件状态(NEW新建 ASSIGNED已分派 IN_PROGRESS跟进中 PROMISED已承诺 CLOSED已结案 REASSIGNED已重分配)',
  priority int(11) default 0 comment '处理优先级',
  strategy_version varchar(32) default '' comment '分案策略版本',
  queue_code varchar(64) default '' comment '催收队列编码',
  owner_id varchar(128) default '' comment '当前负责人或委外机构编码',
  owner_type varchar(16) default '' comment '负责人类型(INTERNAL内部 OUTSOURCED委外)',
  assigned_time datetime(3) default null comment '分派时间(毫秒)',
  next_follow_time datetime(3) default null comment '下次跟进时间(毫秒)',
  closed_time datetime(3) default null comment '结案时间(毫秒)',
  version int(11) default 0 comment '乐观锁',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (case_id),
  unique key uk_credit_collection_case_no (case_no),
  key idx_credit_collection_case_loan (loan_contract_id),
  key idx_credit_collection_case_queue (case_status, queue_code, priority),
  key idx_credit_collection_case_owner (owner_id, case_status),
  key idx_credit_collection_case_overdue (overdue_days)
) engine=innodb comment = '催收案件表';

-- 催收案件分派记录表（credit_collection_assignment）
create table credit_collection_assignment (
  assignment_id bigint(20) not null comment '分派记录ID',
  case_id bigint(20) not null comment '催收案件ID',
  assignment_type varchar(16) default 'AUTO' comment '分派类型(AUTO自动 MANUAL手动 REASSIGN重分配)',
  from_owner_id varchar(128) default '' comment '原负责人',
  from_queue_code varchar(64) default '' comment '原队列',
  to_owner_id varchar(128) default '' comment '目标负责人或机构',
  to_queue_code varchar(64) default '' comment '目标队列',
  to_owner_type varchar(16) default '' comment '目标负责人类型(INTERNAL OUTSOURCED)',
  strategy_version varchar(32) default '' comment '分案策略版本',
  reason_code varchar(64) default '' comment '分派原因码',
  reason varchar(500) default '' comment '分派原因说明',
  assigned_by varchar(128) default '' comment '操作人或任务标识',
  assigned_time datetime(3) not null comment '分派时间(毫秒)',
  receipt_no varchar(64) default '' comment '分派回执号',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (assignment_id),
  key idx_credit_collection_assign_case (case_id, assigned_time),
  key idx_credit_collection_assign_owner (to_owner_id, assigned_time)
) engine=innodb comment = '催收案件分派记录表';

-- 催收还款承诺表（credit_collection_promise）
create table credit_collection_promise (
  promise_id bigint(20) not null comment '还款承诺ID',
  promise_no varchar(64) not null comment '承诺编号',
  case_id bigint(20) not null comment '催收案件ID',
  loan_contract_id bigint(20) not null comment '借据ID',
  customer_id bigint(20) not null comment '客户ID',
  promise_date date not null comment '承诺还款日期',
  promise_amount decimal(18,2) not null comment '承诺还款金额',
  currency char(3) default 'MXN' comment '币种',
  contact_channel varchar(32) default '' comment '承诺渠道',
  promise_status varchar(16) default 'ACTIVE' comment '承诺状态(ACTIVE履约中 KEPT已履约 BROKEN已违约 CANCELLED已取消)',
  collector_id varchar(128) default '' comment '催收员或机构编码',
  kept_time datetime(3) default null comment '履约时间(毫秒)',
  broken_time datetime(3) default null comment '违约时间(毫秒)',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (promise_id),
  unique key uk_credit_collection_promise_no (promise_no),
  key idx_credit_collection_promise_case (case_id, promise_status),
  key idx_credit_collection_promise_date (promise_status, promise_date)
) engine=innodb comment = '催收还款承诺表';

-- 结构化申请行为事件表（credit_behavior_event）
create table credit_behavior_event (
  event_id bigint(20) not null comment '事件ID',
  event_no varchar(128) not null comment '事件编号(幂等键)',
  batch_no varchar(128) default '' comment '批次号',
  apply_id bigint(20) default null comment '授信申请ID',
  customer_id bigint(20) default null comment '客户ID',
  session_id varchar(128) default '' comment '会话编号',
  event_type varchar(64) not null comment '事件类型',
  page_code varchar(128) default '' comment '页面编码',
  field_code varchar(128) default '' comment '字段编码',
  event_time datetime(3) not null comment '客户端事件发生时间(毫秒)',
  received_time datetime(3) not null comment '服务端接收时间(毫秒)',
  client_time datetime(3) default null comment '客户端原始时间(毫秒)',
  device_id_hash varchar(64) default '' comment '设备标识哈希',
  ip_hash varchar(64) default '' comment 'IP哈希',
  attributes_json text default null comment '脱敏事件属性(JSON)',
  consent_id bigint(20) default null comment '授权记录ID',
  source_platform varchar(32) default '' comment '来源平台(ANDROID IOS H5)',
  sdk_version varchar(32) default '' comment '采集SDK版本',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (event_id),
  unique key uk_credit_behavior_event_no (event_no),
  key idx_credit_behavior_event_apply (apply_id, event_time),
  key idx_credit_behavior_event_customer (customer_id, received_time),
  key idx_credit_behavior_event_type (event_type, event_time),
  key idx_credit_behavior_event_batch (batch_no)
) engine=innodb comment = '结构化申请行为事件表';

-- 风险触发加验指令表（credit_risk_step_up）
create table credit_risk_step_up (
  step_up_id bigint(20) not null comment '加验指令ID',
  step_up_no varchar(64) not null comment '加验单号',
  request_id varchar(128) not null comment '稳定加验请求号',
  decision_id bigint(20) not null comment '来源风险决策ID',
  apply_id bigint(20) not null comment '授信申请ID',
  customer_id bigint(20) not null comment '客户ID',
  risk_disposition_code varchar(64) default 'STEP_UP' comment '来源处置编码',
  verification_type varchar(32) not null comment '加验类型(OCR LIVENESS FACE_MATCH DEVICE_BIND MANUAL_REVIEW)',
  verification_order_id bigint(20) default null comment '关联身份验证记录ID',
  attempt_limit int(11) default 1 comment '最大尝试次数',
  attempt_count int(11) default 0 comment '已尝试次数',
  step_up_status varchar(32) default 'PENDING' comment '加验状态(PENDING待发起 SENT已发送 PASSED已通过 FAILED未通过 EXPIRED已过期 CANCELLED已取消 MANUAL_REVIEW待人工)',
  required_flag char(1) default 'Y' comment '业务推进必需标志(Y/N)',
  earliest_disburse_time datetime(3) default null comment '通过后最早放款时间(毫秒)',
  expire_time datetime(3) default null comment '加验过期时间(毫秒)',
  completed_time datetime(3) default null comment '完成时间(毫秒)',
  result_json text default null comment '加验结果摘要(JSON)',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (step_up_id),
  unique key uk_credit_risk_step_up_no (step_up_no),
  unique key uk_credit_risk_step_up_request (request_id),
  key idx_credit_risk_step_up_decision (decision_id),
  key idx_credit_risk_step_up_apply (apply_id, step_up_status),
  key idx_credit_risk_step_up_order (verification_order_id)
) engine=innodb comment = '风险触发加验指令表';

-- 催收分案策略与自动触达表
CREATE TABLE IF NOT EXISTS `credit_collection_assign_strategy` (
  `strategy_id` bigint primary key,
  `strategy_code` varchar(64) not null,
  `strategy_name` varchar(128) not null,
  `version_no` varchar(32) not null,
  `condition_json` text,
  `target_owner_type` varchar(16) default 'INTERNAL',
  `target_queue_code` varchar(64) default '',
  `target_owner_id` varchar(128) default '',
  `max_capacity` int default 0,
  `priority` int default 100,
  `strategy_status` varchar(16) default 'DRAFT',
  `effective_time` datetime(3),
  `remark` varchar(500) default '',
  `create_dept` bigint,
  `create_by` bigint,
  `create_time` datetime(3),
  `update_by` bigint,
  `update_time` datetime(3),
  `del_flag` char(1) default '0',
  unique key `uk_credit_collection_assign_strategy` (`strategy_code`, `version_no`),
  key `idx_credit_collection_assign_strategy_status` (`strategy_status`, `priority`)
);

CREATE TABLE IF NOT EXISTS `credit_collection_contact_task` (
  `task_id` bigint primary key,
  `task_no` varchar(64) not null,
  `request_no` varchar(64) not null,
  `case_id` bigint,
  `loan_contract_id` bigint,
  `customer_id` bigint not null,
  `channel` varchar(16) not null,
  `recipient_hash` varchar(64) not null,
  `recipient_value` text,
  `recipient_masked` varchar(64) default '',
  `template_code` varchar(64) default '',
  `content` varchar(500) default '',
  `timezone` varchar(64) default 'America/Mexico_City',
  `scheduled_time` datetime(3) not null,
  `task_status` varchar(16) default 'PENDING',
  `attempt_count` int default 0,
  `last_attempt_time` datetime(3),
  `external_request_no` varchar(64) default '',
  `external_message_id` varchar(128) default '',
  `receipt_status` varchar(32) default '',
  `receipt_code` varchar(64) default '',
  `receipt_message` varchar(500) default '',
  `receipt_time` datetime(3),
  `delay_reason` varchar(64) default '',
  `stop_reason` varchar(64) default '',
  `payload_json` text,
  `create_dept` bigint,
  `create_by` bigint,
  `create_time` datetime(3),
  `update_by` bigint,
  `update_time` datetime(3),
  `del_flag` char(1) default '0',
  unique key `uk_credit_collection_contact_request` (`request_no`),
  key `idx_credit_collection_contact_due` (`task_status`, `scheduled_time`),
  key `idx_credit_collection_contact_frequency` (`customer_id`, `recipient_hash`, `create_time`)
);

CREATE TABLE IF NOT EXISTS `credit_collection_contact_consent` (
  `consent_id` bigint primary key,
  `customer_id` bigint not null,
  `channel` varchar(16) not null,
  `recipient_hash` varchar(64) default '',
  `consent_status` varchar(16) not null,
  `source` varchar(64) default '',
  `effective_time` datetime(3),
  `expire_time` datetime(3),
  `remark` varchar(500) default '',
  `create_dept` bigint,
  `create_by` bigint,
  `create_time` datetime(3),
  `update_by` bigint,
  `update_time` datetime(3),
  `del_flag` char(1) default '0',
  key `idx_credit_collection_consent_lookup` (`customer_id`, `channel`, `recipient_hash`)
);
