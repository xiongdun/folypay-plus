-- ============================================================
-- FolyPay-Plus full rebuild | dialect: mysql 8.4.9
-- Physical database: polypay_plus_risk
-- Logical module(s): ry-risk
-- DESTRUCTIVE / 破坏性初始化：会删除本脚本管理的全部对象及数据，然后从零重建。
-- 仅用于从零初始化；不可作为保留存量数据的升级脚本。执行前必须备份并连接正确目标库。
-- This rebuild script is intentionally destructive. It does not preserve existing data.
-- 使用 mysql --default-character-set=utf8mb4 连接声明目标库后执行。
-- ============================================================

-- 1. Reset managed objects
DROP TABLE IF EXISTS `risk_y_def`;
DROP TABLE IF EXISTS `risk_variable_version`;
DROP TABLE IF EXISTS `risk_variable_set_item`;
DROP TABLE IF EXISTS `risk_variable_set`;
DROP TABLE IF EXISTS `risk_variable_offline_value`;
DROP TABLE IF EXISTS `risk_variable_lineage`;
DROP TABLE IF EXISTS `risk_variable`;
DROP TABLE IF EXISTS `risk_strategy_version`;
DROP TABLE IF EXISTS `risk_strategy_release`;
DROP TABLE IF EXISTS `risk_strategy_node`;
DROP TABLE IF EXISTS `risk_strategy`;
DROP TABLE IF EXISTS `risk_sample_label`;
DROP TABLE IF EXISTS `risk_sample`;
DROP TABLE IF EXISTS `risk_review_task`;
DROP TABLE IF EXISTS `risk_review_action`;
DROP TABLE IF EXISTS `risk_outbox_event`;
DROP TABLE IF EXISTS `risk_model_version`;
DROP TABLE IF EXISTS `risk_model_validation`;
DROP TABLE IF EXISTS `risk_model`;
DROP TABLE IF EXISTS `risk_list_entry`;
DROP TABLE IF EXISTS `risk_experiment`;
DROP TABLE IF EXISTS `risk_event`;
DROP TABLE IF EXISTS `risk_decision_rule_hit`;
DROP TABLE IF EXISTS `risk_decision_payload`;
DROP TABLE IF EXISTS `risk_decision_node`;
DROP TABLE IF EXISTS `risk_decision_model`;
DROP TABLE IF EXISTS `risk_decision_feature`;
DROP TABLE IF EXISTS `risk_decision_archive`;
DROP TABLE IF EXISTS `risk_decision`;
DROP TABLE IF EXISTS `risk_datasource_log`;
DROP TABLE IF EXISTS `risk_collection_outcome`;
DROP TABLE IF EXISTS `risk_behavior_view`;
DROP TABLE IF EXISTS `risk_alert`;
DROP TABLE IF EXISTS `risk_action`;

--
-- risk control enhancement new tables
DROP TABLE IF EXISTS `risk_feature_fact`;
DROP TABLE IF EXISTS `risk_feature_value`;
DROP TABLE IF EXISTS `risk_relation_node`;
DROP TABLE IF EXISTS `risk_relation_edge`;
DROP TABLE IF EXISTS `risk_list_hit_fact`;
DROP TABLE IF EXISTS `risk_list_label_sample`;
DROP TABLE IF EXISTS `risk_list_feature_wide`;
DROP TABLE IF EXISTS `risk_list_institution_dim`;
DROP TABLE IF EXISTS `risk_list_product_dim`;
DROP TABLE IF EXISTS `risk_external_budget`;
DROP TABLE IF EXISTS `risk_external_cache`;
DROP TABLE IF EXISTS `risk_strategy_shadow_diff`;
DROP TABLE IF EXISTS `risk_model_monitor_snapshot`;

-- 2. Final tables and indexes
CREATE TABLE `risk_action` (
  `action_id` BIGINT NOT NULL COMMENT '风险处置ID',
  `action_request_id` VARCHAR(64) NOT NULL COMMENT '处置请求编号(全局唯一,重试保持不变)',
  `alert_id` BIGINT DEFAULT NULL COMMENT '关联预警ID',
  `decision_id` BIGINT DEFAULT NULL COMMENT '关联决策ID',
  `source_event_id` VARCHAR(64) DEFAULT '' COMMENT '来源风险事件编号',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `credit_contract_id` BIGINT DEFAULT NULL COMMENT 'credit授信合同ID(仅关联)',
  `loan_contract_id` BIGINT DEFAULT NULL COMMENT 'credit借据ID(仅关联)',
  `action_type` VARCHAR(32) NOT NULL COMMENT '处置类型(OBSERVE观察 MANUAL_CHECK人工核查 REDUCE_LIMIT降额 FREEZE冻结 UNFREEZE解冻 COLLECTION催收建议)',
  `action_mode` VARCHAR(16) DEFAULT 'SUGGESTION' COMMENT '动作模式(SUGGESTION仅建议 COMMAND可执行命令)',
  `approval_status` VARCHAR(16) DEFAULT 'NOT_REQUIRED' COMMENT '审批状态(NOT_REQUIRED无需 PENDING待审批 APPROVED已批准 REJECTED已拒绝)',
  `approved_by` BIGINT DEFAULT NULL COMMENT '批准人ID',
  `approved_time` DATETIME(3) COMMENT '批准时间(毫秒)',
  `action_status` VARCHAR(16) DEFAULT 'PENDING' COMMENT '处置状态(PENDING待执行 EXECUTING执行中 SUCCESS成功 FAILED失败 MANUAL待人工 CANCELED已取消)',
  `suggest_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '建议调额或处置金额(不代表credit余额)',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `request_payload` TEXT COMMENT '发往credit的脱敏命令快照(JSON)',
  `response_payload` TEXT COMMENT 'credit回执快照(JSON)',
  `attempt_no` INT DEFAULT 0 COMMENT '当前技术尝试序号',
  `retry_count` INT DEFAULT 0 COMMENT '已重试次数',
  `max_retry_count` INT DEFAULT 5 COMMENT '最大重试次数',
  `next_retry_time` DATETIME(3) COMMENT '下次重试时间(毫秒)',
  `last_request_time` DATETIME(3) COMMENT '最近请求时间(毫秒)',
  `timeout_time` DATETIME(3) COMMENT '本次执行超时时间(毫秒)',
  `credit_receipt_no` VARCHAR(64) DEFAULT '' COMMENT 'credit执行回执号',
  `credit_status` VARCHAR(32) DEFAULT '' COMMENT 'credit回执状态(SUCCESS成功 REJECTED拒绝 PROCESSING处理中 FAILED失败)',
  `credit_reject_reason` VARCHAR(1000) DEFAULT '' COMMENT 'credit拒绝执行原因',
  `last_error` VARCHAR(1000) DEFAULT '' COMMENT '最近技术错误',
  `finished_time` DATETIME(3) COMMENT '处置完成时间(毫秒)',
  `reconcile_status` VARCHAR(16) DEFAULT 'PENDING' COMMENT '对账状态(NOT_REQUIRED无需 PENDING待对账 MATCHED一致 MISMATCHED不一致)',
  `reconcile_time` DATETIME(3) COMMENT '最近对账时间(毫秒)',
  `effect_status` VARCHAR(16) DEFAULT 'PENDING' COMMENT '效果状态(PENDING待观察 OBSERVING观察中 MATURE已成熟 INVALID已失效)',
  `effect_observation_end` DATETIME(3) COMMENT '效果观察期结束时间(毫秒)',
  `effect_result` TEXT COMMENT '还款迁徙失联及催收效果(JSON)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`action_id`),
  UNIQUE KEY `uk_risk_action_request_id` (`action_request_id`),
  KEY `idx_risk_action_credit_receipt` (`credit_receipt_no`),
  KEY `idx_risk_action_decision` (`decision_id`),
  KEY `idx_risk_action_retry` (`action_status`, `next_retry_time`),
  KEY `idx_risk_action_alert` (`alert_id`, `action_status`),
  KEY `idx_risk_action_reconcile` (`reconcile_status`, `last_request_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='贷后风险处置表';
CREATE TABLE `risk_alert` (
  `alert_id` BIGINT NOT NULL COMMENT '预警ID',
  `alert_no` VARCHAR(64) NOT NULL COMMENT '预警编号(唯一)',
  `source_event_id` VARCHAR(64) DEFAULT '' COMMENT '触发事件编号',
  `decision_id` BIGINT DEFAULT NULL COMMENT '关联风险决策ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `credit_contract_id` BIGINT DEFAULT NULL COMMENT 'credit授信合同ID(仅关联)',
  `loan_contract_id` BIGINT DEFAULT NULL COMMENT 'credit借据ID(仅关联)',
  `strategy_id` BIGINT DEFAULT NULL COMMENT '贷后策略ID',
  `strategy_version_id` BIGINT DEFAULT NULL COMMENT '贷后策略版本ID',
  `strategy_version` VARCHAR(32) DEFAULT '' COMMENT '贷后策略版本',
  `release_id` BIGINT DEFAULT NULL COMMENT '策略发布ID',
  `alert_type` VARCHAR(32) NOT NULL COMMENT '预警类型(OVERDUE逾期 FRAUD欺诈 BEHAVIOR行为异常 COLLECTION催收 MODEL_DRIFT模型漂移)',
  `previous_level` VARCHAR(16) DEFAULT '' COMMENT '上一风险等级(LOW MEDIUM HIGH CRITICAL)',
  `alert_level` VARCHAR(16) NOT NULL COMMENT '当前风险等级(LOW MEDIUM HIGH CRITICAL)',
  `previous_status` VARCHAR(16) DEFAULT '' COMMENT '上一预警状态',
  `alert_status` VARCHAR(16) DEFAULT 'OPEN' COMMENT '预警状态(OPEN打开 ESCALATED已升级 DOWNGRADED已降级 CLOSED已关闭)',
  `risk_score` DECIMAL(18,6) DEFAULT NULL COMMENT '综合风险分',
  `behavior_score` DECIMAL(18,6) DEFAULT NULL COMMENT '行为评分',
  `evidence_data` TEXT COMMENT '命中规则变量及模型依据(JSON)',
  `level_history` TEXT COMMENT '历史等级轨迹(JSON数组)',
  `status_history` TEXT COMMENT '状态变化轨迹(JSON数组)',
  `alert_category` VARCHAR(32) DEFAULT '' COMMENT '告警类别(SYSTEM/BUSINESS/FRAUD/DATA_QUALITY)',
  `confirmed_by` BIGINT DEFAULT NULL COMMENT '确认人ID',
  `confirmed_by_name` VARCHAR(64) DEFAULT '' COMMENT '确认人姓名',
  `confirmed_time` DATETIME(3) DEFAULT NULL COMMENT '确认时间',
  `located_by` BIGINT DEFAULT NULL COMMENT '定位人ID',
  `located_by_name` VARCHAR(64) DEFAULT '' COMMENT '定位人姓名',
  `located_time` DATETIME(3) DEFAULT NULL COMMENT '定位时间',
  `located_reason` VARCHAR(500) DEFAULT '' COMMENT '定位到的版本或数据原因',
  `located_version` VARCHAR(128) DEFAULT '' COMMENT '定位版本',
  `handled_by` BIGINT DEFAULT NULL COMMENT '处理人ID',
  `handled_by_name` VARCHAR(64) DEFAULT '' COMMENT '处理人姓名',
  `handled_time` DATETIME(3) DEFAULT NULL COMMENT '处理时间',
  `handled_action` VARCHAR(500) DEFAULT '' COMMENT '处理动作',
  `recovered_by` BIGINT DEFAULT NULL COMMENT '恢复复核人ID',
  `recovered_by_name` VARCHAR(64) DEFAULT '' COMMENT '恢复复核人姓名',
  `recovered_time` DATETIME(3) DEFAULT NULL COMMENT '恢复复核时间',
  `recovered_flag` CHAR(1) DEFAULT '' COMMENT '是否恢复(Y/N)',
  `recovered_result` VARCHAR(500) DEFAULT '' COMMENT '恢复复核结果',
  `reviewed_by` BIGINT DEFAULT NULL COMMENT '复盘人ID',
  `reviewed_by_name` VARCHAR(64) DEFAULT '' COMMENT '复盘人姓名',
  `reviewed_time` DATETIME(3) DEFAULT NULL COMMENT '复盘时间',
  `review_conclusion` VARCHAR(500) DEFAULT '' COMMENT '复盘结论',
  `closure_history` TEXT COMMENT '闭环操作审计历史(JSON数组)',
  `assignee_id` BIGINT DEFAULT NULL COMMENT '核查负责人ID',
  `first_alert_time` DATETIME(3) NOT NULL COMMENT '首次预警时间(毫秒)',
  `last_alert_time` DATETIME(3) NOT NULL COMMENT '最近预警时间(毫秒)',
  `closed_time` DATETIME(3) COMMENT '关闭时间(毫秒)',
  `last_change_reason` VARCHAR(500) DEFAULT '' COMMENT '最近升级降级或关闭原因',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`alert_id`),
  UNIQUE KEY `uk_risk_alert_no` (`alert_no`),
  KEY `idx_risk_alert_decision` (`decision_id`),
  KEY `idx_risk_alert_event` (`source_event_id`),
  KEY `idx_risk_alert_loan` (`loan_contract_id`, `alert_status`),
  KEY `idx_risk_alert_strategy` (`strategy_version_id`, `alert_type`),
  KEY `idx_risk_alert_customer` (`customer_id`, `alert_status`, `last_alert_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='贷后风险预警表';
CREATE TABLE `risk_behavior_view` (
  `behavior_id` BIGINT NOT NULL COMMENT '行为视图ID',
  `customer_id` BIGINT DEFAULT NULL COMMENT '客户ID',
  `loan_contract_id` BIGINT NOT NULL COMMENT 'credit借据ID',
  `as_of_time` DATETIME(3) NOT NULL COMMENT '行为发生时点',
  `calculated_time` DATETIME(3) NOT NULL COMMENT '本次重算时间',
  `event_count` INT DEFAULT 0 COMMENT '去重事件数',
  `overdue_count` INT DEFAULT 0 COMMENT '逾期事件数',
  `repayment_count` INT DEFAULT 0 COMMENT '核销事件数',
  `collection_count` INT DEFAULT 0 COMMENT '催收事件数',
  `lost_contact_count` INT DEFAULT 0 COMMENT '失联事件数',
  `current_overdue_flag` CHAR(1) DEFAULT 'N' COMMENT '该时点是否仍逾期',
  `repaid_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '累计核销金额',
  `remaining_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '剩余应还金额',
  `partial_repayment_count` INT DEFAULT 0 COMMENT '部分还款次数',
  `extension_count` INT DEFAULT 0 COMMENT '展期次数',
  `complaint_count` INT DEFAULT 0 COMMENT '投诉次数',
  `contact_change_count` INT DEFAULT 0 COMMENT '联系人变更次数',
  `behavior_score` DECIMAL(18,6) DEFAULT NULL COMMENT '行为评分',
  `source_event_ids` TEXT COMMENT '重算来源事件编号',
  `recalc_reason` VARCHAR(500) DEFAULT '' COMMENT '晚到或补偿重算依据',
  `version` INT DEFAULT 0 COMMENT '乐观锁',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  PRIMARY KEY (`behavior_id`),
  KEY `idx_risk_behavior_customer` (`customer_id`, `as_of_time`),
  UNIQUE KEY `uk_risk_behavior_time` (`loan_contract_id`, `as_of_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='借据行为时点视图';
CREATE TABLE `risk_collection_outcome` (
  `outcome_id` BIGINT NOT NULL COMMENT '效果记录ID',
  `event_id` VARCHAR(64) NOT NULL COMMENT '催收事件编号',
  `alert_id` BIGINT NOT NULL COMMENT '风险预警ID',
  `action_id` BIGINT DEFAULT NULL COMMENT '风险处置ID',
  `sample_id` BIGINT NOT NULL COMMENT 'risk_sample样本ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `loan_contract_id` BIGINT NOT NULL COMMENT '借据ID',
  `strategy_version` VARCHAR(32) DEFAULT '' COMMENT '贷后策略版本',
  `channel` VARCHAR(32) DEFAULT '' COMMENT '渠道',
  `customer_group` VARCHAR(64) DEFAULT '' COMMENT '客群',
  `collection_type` VARCHAR(32) DEFAULT '' COMMENT '催收方式',
  `collection_result` VARCHAR(32) NOT NULL COMMENT '催收结果',
  `promise_time` DATETIME(3) COMMENT '承诺还款时间',
  `occurred_time` DATETIME(3) NOT NULL COMMENT '结果发生时间',
  `result_snapshot` TEXT COMMENT '原始事件快照',
  `observation_end_time` DATETIME(3) DEFAULT NULL COMMENT '观察期结束时间',
  `maturity_status` VARCHAR(16) DEFAULT 'OBSERVING' COMMENT '成熟状态(OBSERVING观察中 MATURED已成熟)',
  `matured_time` DATETIME(3) DEFAULT NULL COMMENT '成熟时间',
  `pre_risk_score` DECIMAL(18,6) DEFAULT NULL COMMENT '处置前风险评分',
  `post_risk_score` DECIMAL(18,6) DEFAULT NULL COMMENT '观察期末风险评分',
  `recovered_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '观察期回收金额',
  `overdue_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '处置时逾期金额',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  PRIMARY KEY (`outcome_id`),
  KEY `idx_risk_collection_action` (`action_id`),
  KEY `idx_risk_collection_sample` (`sample_id`),
  UNIQUE KEY `uk_risk_collection_event_alert` (`event_id`, `alert_id`),
  KEY `idx_risk_collection_performance` (`strategy_version`, `customer_group`, `channel`, `occurred_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='催收结果与策略效果关联表';
CREATE TABLE `risk_datasource_log` (
  `log_id` BIGINT NOT NULL COMMENT '调用日志ID',
  `decision_id` BIGINT DEFAULT NULL COMMENT '决策ID',
  `feature_id` BIGINT DEFAULT NULL COMMENT '变量快照ID',
  `datasource_code` VARCHAR(64) NOT NULL COMMENT '数据源编码',
  `provider_code` VARCHAR(64) NOT NULL COMMENT '供应商编码',
  `datasource_request_id` VARCHAR(64) NOT NULL COMMENT '数据源请求编号',
  `attempt_no` INT DEFAULT 0 COMMENT '技术尝试序号',
  `auth_id` BIGINT DEFAULT NULL COMMENT '授权记录ID',
  `auth_purpose` VARCHAR(64) DEFAULT '' COMMENT '授权目的',
  `auth_scope` VARCHAR(500) DEFAULT '' COMMENT '授权数据范围(JSON)',
  `auth_status` VARCHAR(16) NOT NULL COMMENT '授权状态(AUTHORIZED已授权 MISSING缺失 EXPIRED过期 INSUFFICIENT范围不足)',
  `called_flag` CHAR(1) DEFAULT 'N' COMMENT '是否实际发起外部调用(Y是 N否)',
  `request_hash` VARCHAR(64) NOT NULL COMMENT '请求摘要SHA-256哈希',
  `request_summary` TEXT COMMENT '脱敏请求摘要(JSON)',
  `data_event_time` DATETIME(3) COMMENT '数据业务时点(毫秒)',
  `data_available_time` DATETIME(3) COMMENT '数据可用时点(毫秒)',
  `response_status` VARCHAR(32) DEFAULT 'NOT_CALLED' COMMENT '响应状态(NOT_CALLED未调用 SUCCESS成功 TIMEOUT超时 FAIL失败 CIRCUIT_OPEN熔断 BLOCKED授权阻止)',
  `http_status` INT DEFAULT NULL COMMENT 'HTTP状态码',
  `response_hash` VARCHAR(64) DEFAULT '' COMMENT '响应SHA-256哈希',
  `response_uri` VARCHAR(500) DEFAULT '' COMMENT '加密完整响应URI',
  `degrade_code` VARCHAR(64) DEFAULT '' COMMENT '降级编码',
  `degrade_reason` VARCHAR(500) DEFAULT '' COMMENT '降级原因',
  `error_code` VARCHAR(64) DEFAULT '' COMMENT '错误码',
  `error_msg` VARCHAR(1000) DEFAULT '' COMMENT '错误信息',
  `fee_amount` DECIMAL(18,6) DEFAULT 0.000000 COMMENT '本次调用费用',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '费用币种',
  `start_time` DATETIME(3) COMMENT '调用开始时间(毫秒)',
  `end_time` DATETIME(3) COMMENT '调用结束时间(毫秒)',
  `cost_time` BIGINT DEFAULT 0 COMMENT '调用耗时(毫秒)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`log_id`),
  KEY `idx_risk_datasource_auth` (`auth_id`, `auth_status`),
  KEY `idx_risk_datasource_decision` (`decision_id`, `create_time`),
  UNIQUE KEY `uk_risk_datasource_request` (`provider_code`, `datasource_request_id`),
  KEY `idx_risk_datasource_status` (`datasource_code`, `response_status`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险数据源调用日志表';
CREATE TABLE `risk_decision` (
  `decision_id` BIGINT NOT NULL COMMENT '决策ID',
  `scene_code` VARCHAR(32) NOT NULL COMMENT '决策场景(CREDIT授信 LOAN用信 LIMIT_ADJUST调额 POSTLOAN贷后)',
  `request_id` VARCHAR(64) NOT NULL COMMENT '请求流水号(场景内幂等键)',
  `original_decision_id` BIGINT DEFAULT NULL COMMENT '原决策ID(重新评估时关联)',
  `biz_type` VARCHAR(32) DEFAULT '' COMMENT '业务类型(CREDIT授信 LOAN用信 LIMIT_ADJUST调额 POSTLOAN贷后)',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务单据ID',
  `biz_no` VARCHAR(64) DEFAULT '' COMMENT '业务单据号',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `product_id` BIGINT DEFAULT NULL COMMENT '产品ID',
  `channel` VARCHAR(32) DEFAULT '' COMMENT '业务渠道',
  `customer_group` VARCHAR(64) DEFAULT '' COMMENT '客群编码',
  `store_code` VARCHAR(64) DEFAULT '' COMMENT '门店编码',
  `request_time` DATETIME(3) COMMENT '请求接收时间(毫秒)',
  `decision_time` DATETIME(3) COMMENT '业务决策时点(毫秒)',
  `process_status` VARCHAR(32) DEFAULT 'PENDING' COMMENT '处理状态(PENDING待处理 PROCESSING处理中 WAITING_DATA等待数据 SUCCESS处理成功 FAIL处理失败)',
  `risk_result` VARCHAR(32) DEFAULT '' COMMENT '风险结果(空未出结果 PASS通过 REJECT拒绝 MANUAL人工复审 SUPPLEMENT补件)',
  `final_flag` CHAR(1) DEFAULT 'N' COMMENT '最终结论标志(Y最终 N非最终)',
  `risk_score` DECIMAL(10,4) DEFAULT NULL COMMENT '综合风险评分',
  `fraud_score` DECIMAL(10,4) DEFAULT NULL COMMENT '反欺诈评分',
  `risk_level` VARCHAR(16) DEFAULT '' COMMENT '风险等级(LOW低 MEDIUM中 HIGH高 CRITICAL严重)',
  `reason_codes` VARCHAR(2000) DEFAULT '' COMMENT '内部原因码(JSON数组)',
  `customer_message_key` VARCHAR(128) DEFAULT '' COMMENT '客户本地化文案键(不保存内部原因)',
  `suggest_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '建议风险额度',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种(默认MXN)',
  `suggest_term` INT DEFAULT NULL COMMENT '建议期限(期数)',
  `suggest_interest_rate` DECIMAL(10,6) DEFAULT NULL COMMENT '建议年利率(小数)',
  `suggest_cat_rate` DECIMAL(10,6) DEFAULT NULL COMMENT '建议CAT总年化成本(小数)',
  `strategy_id` BIGINT DEFAULT NULL COMMENT '策略ID',
  `strategy_version` VARCHAR(32) DEFAULT '' COMMENT '固定的策略版本',
  `release_id` BIGINT DEFAULT NULL COMMENT '固定的策略发布ID',
  `variable_set_id` BIGINT DEFAULT NULL COMMENT '变量集ID',
  `variable_set_version` VARCHAR(32) DEFAULT '' COMMENT '固定的变量集版本',
  `offline_data_version` VARCHAR(64) DEFAULT '' COMMENT '固定的离线数据版本',
  `engine_version` VARCHAR(32) DEFAULT '' COMMENT '决策引擎版本',
  `rule_artifact_hash` VARCHAR(64) DEFAULT '' COMMENT '规则制品SHA-256哈希',
  `request_hash` VARCHAR(64) NOT NULL COMMENT '规范化请求报文SHA-256哈希',
  `snapshot_uri` VARCHAR(500) DEFAULT '' COMMENT '加密上下文快照URI',
  `snapshot_hash` VARCHAR(64) DEFAULT '' COMMENT '上下文快照SHA-256哈希',
  `sensitive_level` VARCHAR(16) DEFAULT 'INTERNAL' COMMENT '密级(PUBLIC公开 INTERNAL内部 SENSITIVE敏感 HIGH_SENSITIVE高度敏感)',
  `degrade_code` VARCHAR(64) DEFAULT '' COMMENT '主要降级编码',
  `degrade_detail` TEXT COMMENT '降级摘要(JSON)',
  `execution_mode` VARCHAR(16) DEFAULT 'REAL' COMMENT '执行模式(REAL真实 SHADOW影子 REPLAY回放 MOCK非生产模拟)',
  `attempt_no` INT DEFAULT 0 COMMENT '当前技术尝试序号',
  `error_code` VARCHAR(64) DEFAULT '' COMMENT '技术错误码',
  `error_msg` VARCHAR(1000) DEFAULT '' COMMENT '技术错误信息',
  `start_time` DATETIME(3) COMMENT '执行开始时间(毫秒)',
  `end_time` DATETIME(3) COMMENT '执行结束时间(毫秒)',
  `cost_time` BIGINT DEFAULT 0 COMMENT '总耗时(毫秒)',
  `archive_status` VARCHAR(16) DEFAULT 'ONLINE' COMMENT '归档状态(ONLINE在线 ARCHIVING归档中 ARCHIVED已归档 DESTROYED已销毁)',
  `archive_uri` VARCHAR(500) DEFAULT '' COMMENT '归档证据URI',
  `archive_time` DATETIME(3) COMMENT '归档时间(毫秒)',
  `retention_until` DATETIME(3) COMMENT '留存截止时间(毫秒)',
  `trace_id` VARCHAR(64) DEFAULT '' COMMENT '链路追踪ID',
  `version` INT DEFAULT 0 COMMENT '乐观锁',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`decision_id`),
  KEY `idx_risk_decision_original` (`original_decision_id`),
  KEY `idx_risk_decision_release` (`release_id`),
  KEY `idx_risk_decision_biz` (`biz_type`, `biz_id`),
  KEY `idx_risk_decision_customer_time` (`customer_id`, `create_time`),
  KEY `idx_risk_decision_process` (`process_status`, `update_time`),
  UNIQUE KEY `uk_risk_decision_request` (`scene_code`, `request_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险决策主表';
CREATE TABLE `risk_decision_archive` (
  `decision_id` BIGINT NOT NULL COMMENT '决策ID(全局唯一)',
  `scene_code` VARCHAR(32) NOT NULL COMMENT '原决策场景',
  `request_id` VARCHAR(64) NOT NULL COMMENT '原请求流水号',
  `archive_month` CHAR(7) NOT NULL COMMENT '按原决策时点确定的归档月份(YYYY-MM)',
  `original_decision_time` DATETIME(3) NOT NULL COMMENT '原业务决策时点(毫秒)',
  `archive_payload` LONGTEXT NOT NULL COMMENT '完整证据快照AES密文',
  `payload_hash` VARCHAR(64) NOT NULL COMMENT '完整证据快照明文SHA-256',
  `encryption_flag` CHAR(1) NOT NULL DEFAULT 'Y' COMMENT '加密标志(固定Y)',
  `sensitive_level` VARCHAR(16) NOT NULL DEFAULT 'INTERNAL' COMMENT '数据密级',
  `archive_time` DATETIME(3) NOT NULL COMMENT '归档时间(毫秒)',
  `retention_until` DATETIME(3) NOT NULL COMMENT '总留存截止时间(毫秒)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`decision_id`),
  KEY `idx_risk_decision_archive_retention` (`retention_until`),
  KEY `idx_risk_decision_archive_month` (`archive_month`, `original_decision_time`),
  UNIQUE KEY `uk_risk_decision_archive_request` (`scene_code`, `request_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险决策完整证据归档表(月度索引替代破坏唯一键的分区方案)';
CREATE TABLE `risk_decision_feature` (
  `feature_id` BIGINT NOT NULL COMMENT '变量快照ID',
  `decision_id` BIGINT NOT NULL COMMENT '决策ID',
  `attempt_no` INT NOT NULL COMMENT '技术尝试序号',
  `variable_id` BIGINT DEFAULT NULL COMMENT '变量ID',
  `variable_code` VARCHAR(64) NOT NULL COMMENT '变量编码',
  `variable_version` VARCHAR(32) NOT NULL COMMENT '变量计算版本',
  `variable_set_id` BIGINT DEFAULT NULL COMMENT '变量集ID',
  `variable_set_version` VARCHAR(32) DEFAULT '' COMMENT '变量集版本',
  `data_type` VARCHAR(16) NOT NULL COMMENT '数据类型(STRING字符串 NUMBER数值 BOOLEAN布尔 DATETIME时间 JSON对象)',
  `value_string` TEXT COMMENT '字符串或加密值(真实空值与零值分开保存)',
  `value_number` DECIMAL(38,10) DEFAULT NULL COMMENT '数值',
  `value_bool` CHAR(1) DEFAULT NULL COMMENT '布尔值(Y真 N假)',
  `value_time` DATETIME(3) COMMENT '时间值(毫秒)',
  `source_type` VARCHAR(16) NOT NULL COMMENT '来源类型(CONTEXT上下文 DERIVED派生 EXTERNAL外部 REDIS缓存 OFFLINE离线 MODEL模型)',
  `source_code` VARCHAR(64) DEFAULT '' COMMENT '来源编码',
  `event_time` DATETIME(3) COMMENT '业务发生时间(毫秒)',
  `available_time` DATETIME(3) COMMENT '数据可用时间(毫秒)',
  `calculate_time` DATETIME(3) COMMENT '变量计算时间(毫秒)',
  `offline_data_version` VARCHAR(64) DEFAULT '' COMMENT '离线数据版本',
  `quality_status` VARCHAR(32) DEFAULT 'NORMAL' COMMENT '质量状态(NORMAL正常 ZERO真实零值 MISSING缺失 NOT_APPLICABLE不适用 UNAUTHORIZED未授权 FETCH_FAILED获取失败 STALE过期 INVALID无效)',
  `missing_reason` VARCHAR(32) DEFAULT 'NONE' COMMENT '缺失原因(NONE无 NOT_COLLECTED未采集 NO_AUTH授权缺失 NOT_APPLICABLE不适用 TIMEOUT超时 FETCH_ERROR获取失败 SOURCE_UNAVAILABLE来源不可用)',
  `required_flag` CHAR(1) DEFAULT 'N' COMMENT '必要变量标志(Y是 N否)',
  `sensitive_level` VARCHAR(16) DEFAULT 'INTERNAL' COMMENT '密级(PUBLIC INTERNAL SENSITIVE HIGH_SENSITIVE)',
  `encryption_flag` CHAR(1) DEFAULT 'N' COMMENT '加密标志(Y是 N否)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`feature_id`),
  KEY `idx_risk_decision_feature_time` (`event_time`, `available_time`),
  KEY `idx_risk_decision_feature_quality` (`quality_status`, `missing_reason`),
  KEY `idx_risk_decision_feature_variable` (`variable_code`, `variable_version`),
  UNIQUE KEY `uk_risk_decision_feature` (`decision_id`, `attempt_no`, `variable_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险决策变量快照表';
CREATE TABLE `risk_decision_model` (
  `decision_model_id` BIGINT NOT NULL COMMENT '模型调用记录ID',
  `decision_id` BIGINT NOT NULL COMMENT '决策ID',
  `node_record_id` BIGINT DEFAULT NULL COMMENT '节点执行记录ID',
  `attempt_no` INT NOT NULL COMMENT '技术尝试序号',
  `call_seq` INT NOT NULL COMMENT '模型调用顺序',
  `model_id` BIGINT NOT NULL COMMENT '模型ID',
  `model_version_id` BIGINT NOT NULL COMMENT '模型版本ID',
  `model_code` VARCHAR(64) NOT NULL COMMENT '模型编码',
  `model_version` VARCHAR(32) NOT NULL COMMENT '模型版本',
  `artifact_uri` VARCHAR(500) NOT NULL COMMENT '本次使用的模型制品URI',
  `artifact_hash` VARCHAR(64) NOT NULL COMMENT '本次使用的制品SHA-256哈希',
  `engine_version` VARCHAR(32) NOT NULL COMMENT '模型执行引擎版本',
  `input_summary` TEXT COMMENT '必要输入摘要(JSON)',
  `input_uri` VARCHAR(500) DEFAULT '' COMMENT '完整加密输入快照URI',
  `input_hash` VARCHAR(64) DEFAULT '' COMMENT '输入快照SHA-256哈希',
  `encryption_flag` CHAR(1) DEFAULT 'N' COMMENT '输入加密标志(Y是 N否)',
  `sensitive_level` VARCHAR(16) DEFAULT 'INTERNAL' COMMENT '输入密级(PUBLIC INTERNAL SENSITIVE HIGH_SENSITIVE)',
  `output_data` TEXT COMMENT '模型输出(JSON)',
  `score` DECIMAL(18,6) DEFAULT NULL COMMENT '模型评分',
  `risk_level` VARCHAR(16) DEFAULT '' COMMENT '模型风险等级(LOW MEDIUM HIGH CRITICAL)',
  `model_status` VARCHAR(16) DEFAULT 'PENDING' COMMENT '调用状态(PENDING待调用 RUNNING执行中 SUCCESS成功 FAIL失败 TIMEOUT超时 SKIP跳过)',
  `reason_code` VARCHAR(64) DEFAULT '' COMMENT '模型原因码',
  `error_msg` VARCHAR(1000) DEFAULT '' COMMENT '调用错误信息',
  `start_time` DATETIME(3) COMMENT '开始时间(毫秒)',
  `end_time` DATETIME(3) COMMENT '结束时间(毫秒)',
  `cost_time` BIGINT DEFAULT 0 COMMENT '调用耗时(毫秒)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`decision_model_id`),
  KEY `idx_risk_decision_model_decision` (`decision_id`, `model_code`),
  KEY `idx_risk_decision_model_version` (`model_version_id`, `model_status`),
  UNIQUE KEY `uk_risk_decision_model_call` (`decision_id`, `attempt_no`, `call_seq`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险决策模型调用表';
CREATE TABLE `risk_decision_node` (
  `node_record_id` BIGINT NOT NULL COMMENT '节点执行记录ID',
  `decision_id` BIGINT NOT NULL COMMENT '决策ID',
  `attempt_no` INT NOT NULL COMMENT '技术尝试序号',
  `node_seq` INT NOT NULL COMMENT '节点执行顺序',
  `node_id` VARCHAR(64) NOT NULL COMMENT '节点编码',
  `node_name` VARCHAR(128) DEFAULT '' COMMENT '节点名称',
  `node_type` VARCHAR(32) NOT NULL COMMENT '节点类型(RULE_SET规则集 DECISION_TABLE决策表 SCORECARD评分卡 MODEL模型 LIMIT额度 PRICING定价 SUB_STRATEGY子策略)',
  `strategy_node_id` BIGINT DEFAULT NULL COMMENT '策略节点配置ID',
  `strategy_version` VARCHAR(32) DEFAULT '' COMMENT '策略版本',
  `rule_artifact_hash` VARCHAR(64) DEFAULT '' COMMENT '节点规则制品SHA-256哈希',
  `execution_mode` VARCHAR(16) DEFAULT 'ONLINE' COMMENT '执行模式(ONLINE在线 SHADOW影子 REPLAY回放)',
  `node_status` VARCHAR(16) DEFAULT 'PENDING' COMMENT '节点状态(PENDING待执行 RUNNING执行中 SUCCESS成功 FAIL失败 SKIP跳过 WAITING等待)',
  `input_summary` TEXT COMMENT '输入摘要(JSON)',
  `output_summary` TEXT COMMENT '输出摘要(JSON)',
  `input_uri` VARCHAR(500) DEFAULT '' COMMENT '完整加密输入URI',
  `input_hash` VARCHAR(64) DEFAULT '' COMMENT '完整输入SHA-256哈希',
  `output_uri` VARCHAR(500) DEFAULT '' COMMENT '完整输出URI',
  `output_hash` VARCHAR(64) DEFAULT '' COMMENT '完整输出SHA-256哈希',
  `degrade_code` VARCHAR(64) DEFAULT '' COMMENT '降级编码',
  `degrade_source` VARCHAR(64) DEFAULT '' COMMENT '降级来源',
  `degrade_reason` VARCHAR(500) DEFAULT '' COMMENT '降级原因',
  `impact_scope` VARCHAR(500) DEFAULT '' COMMENT '降级影响范围或变量清单(JSON)',
  `error_code` VARCHAR(64) DEFAULT '' COMMENT '错误码',
  `error_msg` VARCHAR(1000) DEFAULT '' COMMENT '错误信息',
  `start_time` DATETIME(3) COMMENT '开始时间(毫秒)',
  `end_time` DATETIME(3) COMMENT '结束时间(毫秒)',
  `cost_time` BIGINT DEFAULT 0 COMMENT '耗时(毫秒)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`node_record_id`),
  KEY `idx_risk_decision_node_config` (`strategy_node_id`),
  KEY `idx_risk_decision_node_status` (`decision_id`, `node_status`),
  UNIQUE KEY `uk_risk_decision_node_seq` (`decision_id`, `attempt_no`, `node_seq`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险决策节点执行表';
CREATE TABLE `risk_decision_payload` (
  `payload_id` BIGINT NOT NULL COMMENT '报文证据ID',
  `decision_id` BIGINT NOT NULL COMMENT '决策ID',
  `payload_type` VARCHAR(32) NOT NULL COMMENT '报文类型(REQUEST请求 CONTEXT上下文 RESPONSE响应 REPLAY_DIFF回放差异 SUPPLEMENT补件)',
  `attempt_no` INT DEFAULT 0 COMMENT '技术尝试序号',
  `schema_version` VARCHAR(32) DEFAULT '' COMMENT '报文模式版本',
  `payload_format` VARCHAR(16) DEFAULT 'JSON' COMMENT '报文格式(JSON)',
  `payload_summary` TEXT COMMENT '必要摘要或小型加密报文',
  `storage_type` VARCHAR(16) DEFAULT 'DB' COMMENT '存储类型(DB数据库 OSS对象存储)',
  `payload_uri` VARCHAR(500) DEFAULT '' COMMENT '大型加密报文URI',
  `payload_hash` VARCHAR(64) NOT NULL COMMENT '报文SHA-256哈希',
  `encryption_flag` CHAR(1) DEFAULT 'N' COMMENT '加密标志(Y是 N否)',
  `sensitive_level` VARCHAR(16) DEFAULT 'INTERNAL' COMMENT '密级(PUBLIC INTERNAL SENSITIVE HIGH_SENSITIVE)',
  `retention_until` DATETIME(3) COMMENT '留存截止时间(毫秒)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`payload_id`),
  KEY `idx_risk_decision_payload_hash` (`payload_hash`),
  UNIQUE KEY `uk_risk_decision_payload` (`decision_id`, `payload_type`, `attempt_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险决策报文证据表';
CREATE TABLE `risk_decision_rule_hit` (
  `rule_hit_id` BIGINT NOT NULL COMMENT '规则命中记录ID',
  `decision_id` BIGINT NOT NULL COMMENT '决策ID',
  `node_record_id` BIGINT NOT NULL COMMENT '节点执行记录ID',
  `attempt_no` INT NOT NULL COMMENT '技术尝试序号',
  `rule_code` VARCHAR(64) NOT NULL COMMENT '规则编码',
  `rule_name` VARCHAR(128) DEFAULT '' COMMENT '规则名称',
  `rule_version` VARCHAR(32) NOT NULL COMMENT '规则版本',
  `rule_set_code` VARCHAR(64) DEFAULT '' COMMENT '规则集编码',
  `rule_artifact_hash` VARCHAR(64) DEFAULT '' COMMENT '规则制品SHA-256哈希',
  `condition_expr` TEXT COMMENT '结构化条件树(JSON,非SQL或脚本)',
  `hit_flag` CHAR(1) DEFAULT 'N' COMMENT '命中标志(Y命中 N未命中)',
  `hit_result` VARCHAR(32) DEFAULT 'CONTINUE' COMMENT '规则结果(PASS通过 REJECT拒绝 MANUAL人工 SUPPLEMENT补件 CONTINUE继续)',
  `reason_code` VARCHAR(64) DEFAULT '' COMMENT '内部原因码',
  `customer_message_key` VARCHAR(128) DEFAULT '' COMMENT '客户本地化文案键',
  `evidence_data` TEXT COMMENT '命中依据及操作数快照(JSON)',
  `hard_stop_flag` CHAR(1) DEFAULT 'N' COMMENT '合规硬限制标志(Y是 N否)',
  `override_allowed_flag` CHAR(1) DEFAULT 'Y' COMMENT '允许人工推翻标志(Y允许 N禁止)',
  `hit_time` DATETIME(3) COMMENT '命中计算时间(毫秒)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`rule_hit_id`),
  KEY `idx_risk_decision_rule_reason` (`decision_id`, `reason_code`),
  KEY `idx_risk_decision_rule_version` (`rule_code`, `rule_version`),
  UNIQUE KEY `uk_risk_decision_rule_hit` (`decision_id`, `attempt_no`, `node_record_id`, `rule_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险决策规则命中表';
CREATE TABLE `risk_event` (
  `event_record_id` BIGINT NOT NULL COMMENT '风险事件记录ID',
  `event_id` VARCHAR(64) NOT NULL COMMENT '全局事件编号(唯一去重键)',
  `event_type` VARCHAR(32) NOT NULL COMMENT '事件类型(LOAN_DISBURSED放款 REPAY_VERIFIED核销 OVERDUE逾期 SETTLED结清 WRITTEN_OFF核销坏账 COLLECTION_RESULT催收结果 LINE_CHANGED额度变化)',
  `schema_version` VARCHAR(32) NOT NULL COMMENT '事件模式版本',
  `trace_id` VARCHAR(64) DEFAULT '' COMMENT '链路追踪ID',
  `biz_type` VARCHAR(32) NOT NULL COMMENT '业务类型(LOAN用信 REPAY还款 COLLECTION催收 LIMIT额度)',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务单据ID',
  `biz_no` VARCHAR(64) DEFAULT '' COMMENT '业务单据号',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `product_id` BIGINT DEFAULT NULL COMMENT '产品ID',
  `credit_contract_id` BIGINT DEFAULT NULL COMMENT 'credit授信合同ID(仅关联)',
  `loan_contract_id` BIGINT DEFAULT NULL COMMENT 'credit借据ID(仅关联)',
  `schedule_id` BIGINT DEFAULT NULL COMMENT 'credit还款计划ID(仅关联)',
  `repay_apply_id` BIGINT DEFAULT NULL COMMENT 'credit还款申请ID(仅关联)',
  `collection_record_id` BIGINT DEFAULT NULL COMMENT 'credit催收记录ID(仅关联)',
  `occurred_time` DATETIME(3) NOT NULL COMMENT '业务发生时间(毫秒)',
  `received_time` DATETIME(3) NOT NULL COMMENT '接收时间(毫秒)',
  `available_time` DATETIME(3) COMMENT '风险计算可用时间(毫秒)',
  `event_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '事件金额',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `overdue_days` INT DEFAULT NULL COMMENT '逾期天数',
  `due_time` DATETIME(3) COMMENT '应还时间(毫秒)',
  `promise_time` DATETIME(3) COMMENT '承诺还款时间(毫秒)',
  `collection_type` VARCHAR(32) DEFAULT '' COMMENT '催收方式(SMS CALL WHATSAPP EMAIL FIELD)',
  `collection_result` VARCHAR(32) DEFAULT '' COMMENT '催收结果(PROMISE_PAY承诺还款 LOST_CONTACT失联 REFUSE_PAY拒还等)',
  `calculation_version` VARCHAR(32) DEFAULT '' COMMENT '逾期或事件计算口径版本',
  `payload_data` LONGTEXT COMMENT '必要事件快照(JSON)',
  `payload_hash` VARCHAR(64) NOT NULL COMMENT '事件报文SHA-256哈希',
  `process_status` VARCHAR(16) DEFAULT 'RECEIVED' COMMENT '处理状态(RECEIVED已接收 PROCESSING处理中 SUCCESS成功 FAILED失败 IGNORED忽略)',
  `late_flag` CHAR(1) DEFAULT 'N' COMMENT '晚到事件标志(Y是 N否)',
  `recalc_flag` CHAR(1) DEFAULT 'N' COMMENT '需要重算时点视图标志(Y是 N否)',
  `recalc_reason` VARCHAR(500) DEFAULT '' COMMENT '重算依据',
  `error_msg` VARCHAR(1000) DEFAULT '' COMMENT '处理错误信息',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`event_record_id`),
  UNIQUE KEY `uk_risk_event_event_id` (`event_id`),
  KEY `idx_risk_event_trace` (`trace_id`),
  KEY `idx_risk_event_customer_time` (`customer_id`, `occurred_time`),
  KEY `idx_risk_event_loan_time` (`loan_contract_id`, `occurred_time`),
  KEY `idx_risk_event_process` (`process_status`, `received_time`),
  KEY `idx_risk_event_biz_time` (`biz_type`, `biz_id`, `occurred_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='贷后风险事件表';
CREATE TABLE `risk_experiment` (
  `experiment_id` BIGINT NOT NULL COMMENT '实验ID',
  `experiment_code` VARCHAR(64) NOT NULL COMMENT '实验编码(唯一)',
  `experiment_name` VARCHAR(128) NOT NULL COMMENT '实验名称',
  `subject_type` VARCHAR(16) NOT NULL COMMENT '实验对象类型(STRATEGY策略 MODEL模型)',
  `scene_code` VARCHAR(32) NOT NULL COMMENT '实验场景',
  `champion_id` BIGINT NOT NULL COMMENT '冠军策略或模型ID',
  `champion_version_id` BIGINT NOT NULL COMMENT '冠军版本ID',
  `challenger_id` BIGINT NOT NULL COMMENT '挑战者策略或模型ID',
  `challenger_version_id` BIGINT NOT NULL COMMENT '挑战者版本ID',
  `product_id` BIGINT DEFAULT NULL COMMENT '实验产品ID',
  `channel` VARCHAR(32) DEFAULT '' COMMENT '实验渠道',
  `customer_group` VARCHAR(64) DEFAULT '' COMMENT '实验客群',
  `traffic_rate` DECIMAL(5,2) DEFAULT 0.00 COMMENT '挑战者流量比例(0至100)',
  `start_time` DATETIME(3) COMMENT '实验开始时间(毫秒)',
  `end_time` DATETIME(3) COMMENT '实验结束时间(毫秒)',
  `observation_days` INT DEFAULT 0 COMMENT '观察期(天)',
  `metric_definition_json` TEXT COMMENT '成熟样本评价口径及晋级条件(JSON)',
  `guardrail_json` TEXT COMMENT '实验护栏(JSON)',
  `sample_count` BIGINT DEFAULT 0 COMMENT '实验样本数',
  `mature_sample_count` BIGINT DEFAULT 0 COMMENT '成熟样本数',
  `result_summary` TEXT COMMENT '实验结果摘要(JSON)',
  `experiment_status` VARCHAR(32) DEFAULT 'DRAFT' COMMENT '实验状态(DRAFT草稿 RUNNING运行中 PAUSED暂停 PENDING_APPROVAL待晋级审批 PROMOTED已晋级 REJECTED晋级拒绝 FINISHED结束)',
  `promotion_approver` VARCHAR(64) DEFAULT '' COMMENT '晋级审批人',
  `promotion_time` DATETIME(3) COMMENT '晋级审批时间(毫秒)',
  `promotion_opinion` VARCHAR(500) DEFAULT '' COMMENT '晋级审批意见',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`experiment_id`),
  KEY `idx_risk_experiment_challenger` (`challenger_version_id`),
  KEY `idx_risk_experiment_champion` (`champion_version_id`),
  UNIQUE KEY `uk_risk_experiment_code` (`experiment_code`),
  KEY `idx_risk_experiment_scope` (`scene_code`, `experiment_status`, `start_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险冠军挑战者实验表';
CREATE TABLE `risk_list_entry` (
  `entry_id` BIGINT NOT NULL COMMENT '名单记录ID',
  `list_type` VARCHAR(16) NOT NULL COMMENT '名单类型(BLACK黑名单 WHITE白名单 GRAY灰名单)',
  `subject_type` VARCHAR(32) NOT NULL COMMENT '对象类型(CUSTOMER客户 DEVICE设备 PHONE手机号 DOCUMENT证件 IP地址 BANK_ACCOUNT银行账户)',
  `subject_value` VARCHAR(500) DEFAULT '' COMMENT '加密对象值(展示时按权限脱敏)',
  `subject_hash` VARCHAR(64) NOT NULL COMMENT '对象检索哈希(HMAC-SHA256)',
  `source_type` VARCHAR(32) NOT NULL COMMENT '来源类型(MANUAL人工 EXTERNAL外部 STRATEGY策略 REGULATORY监管)',
  `source_code` VARCHAR(64) DEFAULT '' COMMENT '来源编码',
  `source_record_id` VARCHAR(64) DEFAULT '' COMMENT '来源记录ID',
  `reason_code` VARCHAR(64) NOT NULL COMMENT '名单原因码',
  `reason` VARCHAR(500) DEFAULT '' COMMENT '名单原因说明',
  `list_version` VARCHAR(32) NOT NULL COMMENT '名单数据版本',
  `strategy_action` VARCHAR(16) DEFAULT 'MANUAL' COMMENT '绑定策略动作(PASS通过 REJECT拒绝 MANUAL人工 NONE仅记录)',
  `effective_time` DATETIME(3) NOT NULL COMMENT '生效时间(毫秒)',
  `expire_time` DATETIME(3) COMMENT '失效时间(毫秒)',
  `entry_status` VARCHAR(16) DEFAULT 'ACTIVE' COMMENT '记录状态(ACTIVE有效 INACTIVE停用 EXPIRED失效)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`entry_id`),
  KEY `idx_risk_list_entry_type` (`list_type`, `entry_status`),
  KEY `idx_risk_list_entry_source` (`source_type`, `source_record_id`),
  UNIQUE KEY `uk_risk_list_entry_version` (`list_type`, `subject_type`, `subject_hash`, `list_version`),
  KEY `idx_risk_list_entry_lookup` (`subject_type`, `subject_hash`, `entry_status`, `effective_time`, `expire_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险名单记录表';
CREATE TABLE `risk_model` (
  `model_id` BIGINT NOT NULL COMMENT '模型ID',
  `model_code` VARCHAR(64) NOT NULL COMMENT '模型编码(唯一且不复用)',
  `model_name` VARCHAR(128) NOT NULL COMMENT '模型名称',
  `model_purpose` VARCHAR(32) NOT NULL COMMENT '模型用途(FRAUD反欺诈 APPLICATION申请评分 BEHAVIOR行为评分 COLLECTION催收评分)',
  `scene_code` VARCHAR(32) NOT NULL COMMENT '适用场景',
  `algorithm_type` VARCHAR(32) NOT NULL COMMENT '算法类型(SCORECARD评分卡 PMML模型 TEST测试执行器)',
  `current_version` VARCHAR(32) DEFAULT '' COMMENT '当前版本',
  `champion_version_id` BIGINT DEFAULT NULL COMMENT '当前冠军版本ID',
  `owner_id` BIGINT DEFAULT NULL COMMENT '负责人用户ID',
  `model_status` VARCHAR(16) DEFAULT 'DRAFT' COMMENT '模型状态(DRAFT草稿 VALIDATING验证中 DEPLOYED已部署 DEGRADED已降级 RETIRED已退役)',
  `description` VARCHAR(1000) DEFAULT '' COMMENT '模型说明',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`model_id`),
  KEY `idx_risk_model_champion` (`champion_version_id`),
  UNIQUE KEY `uk_risk_model_code` (`model_code`),
  KEY `idx_risk_model_scene` (`scene_code`, `model_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险模型表';
CREATE TABLE `risk_model_validation` (
  `validation_id` BIGINT NOT NULL COMMENT '模型验证ID',
  `validation_no` VARCHAR(64) NOT NULL COMMENT '验证记录编号(唯一)',
  `model_version_id` BIGINT NOT NULL COMMENT '模型版本ID',
  `validation_type` VARCHAR(32) NOT NULL COMMENT '验证类型(INDEPENDENT独立验证 OOT跨时间 DISCRIMINATION区分度 STABILITY稳定性 CALIBRATION校准 EXPLAINABILITY解释性 FAIRNESS公平性)',
  `validator_id` BIGINT NOT NULL COMMENT '验证人员ID',
  `developer_id` BIGINT DEFAULT NULL COMMENT '开发负责人ID',
  `independent_flag` CHAR(1) DEFAULT 'N' COMMENT '独立性满足标志(Y是 N否)',
  `sample_scope` TEXT COMMENT '验证样本范围(JSON)',
  `sample_start_time` DATETIME(3) COMMENT '验证样本开始时间(毫秒)',
  `sample_end_time` DATETIME(3) COMMENT '验证样本结束时间(毫秒)',
  `sample_count` BIGINT DEFAULT 0 COMMENT '验证样本数',
  `oot_flag` CHAR(1) DEFAULT 'N' COMMENT '跨时间样本标志(Y是 N否)',
  `discrimination_metric` DECIMAL(18,6) DEFAULT NULL COMMENT '区分度指标(如AUC或KS)',
  `stability_metric` DECIMAL(18,6) DEFAULT NULL COMMENT '稳定性指标(如PSI)',
  `calibration_metric` DECIMAL(18,6) DEFAULT NULL COMMENT '校准指标',
  `metrics_json` TEXT COMMENT '完整验证指标及门禁(JSON)',
  `oot_status` VARCHAR(16) DEFAULT 'NOT_REQUIRED' COMMENT '跨时间验证状态(NOT_REQUIRED无需 PASSED通过 FAILED失败)',
  `discrimination_status` VARCHAR(16) DEFAULT 'NOT_RUN' COMMENT '区分度状态(NOT_RUN未执行 PASSED通过 FAILED失败)',
  `stability_status` VARCHAR(16) DEFAULT 'NOT_RUN' COMMENT '稳定性状态(NOT_RUN未执行 PASSED通过 FAILED失败)',
  `calibration_status` VARCHAR(16) DEFAULT 'NOT_RUN' COMMENT '校准状态(NOT_RUN未执行 PASSED通过 FAILED失败)',
  `explainability_status` VARCHAR(16) DEFAULT 'NOT_RUN' COMMENT '解释性状态(NOT_RUN未执行 PASSED通过 FAILED失败 NOT_REQUIRED无需)',
  `fairness_status` VARCHAR(16) DEFAULT 'NOT_REQUIRED' COMMENT '公平性状态(NOT_REQUIRED无需 PASSED通过 FAILED失败)',
  `validation_status` VARCHAR(16) DEFAULT 'INCOMPLETE' COMMENT '综合验证状态(INCOMPLETE不完整 PASSED通过 FAILED失败)',
  `report_uri` VARCHAR(500) DEFAULT '' COMMENT '独立验证报告URI',
  `report_hash` VARCHAR(64) DEFAULT '' COMMENT '验证报告SHA-256哈希',
  `conclusion` VARCHAR(1000) DEFAULT '' COMMENT '独立验证结论',
  `validated_time` DATETIME(3) COMMENT '验证完成时间(毫秒)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`validation_id`),
  UNIQUE KEY `uk_risk_model_validation_no` (`validation_no`),
  KEY `idx_risk_model_validation_version` (`model_version_id`, `validation_status`),
  KEY `idx_risk_model_validation_people` (`validator_id`, `developer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险模型验证表';
CREATE TABLE `risk_model_version` (
  `model_version_id` BIGINT NOT NULL COMMENT '模型版本ID',
  `model_id` BIGINT NOT NULL COMMENT '模型ID',
  `version_no` VARCHAR(32) NOT NULL COMMENT '模型版本号',
  `version_status` VARCHAR(32) DEFAULT 'DRAFT' COMMENT '版本状态(DRAFT草稿 VALIDATING验证中 PENDING_APPROVAL待审批 APPROVED已批准 DEPLOYED已部署 CHALLENGER挑战者 DEGRADED已降级 RETIRED退役 REJECTED已驳回)',
  `algorithm_type` VARCHAR(32) NOT NULL COMMENT '算法类型(SCORECARD PMML TEST)',
  `variable_set_id` BIGINT NOT NULL COMMENT '固定变量集ID',
  `variable_set_version` VARCHAR(32) NOT NULL COMMENT '固定变量集版本',
  `y_def_id` BIGINT NOT NULL COMMENT 'Y定义版本ID',
  `artifact_type` VARCHAR(32) NOT NULL COMMENT '制品类型(SCORECARD_JSON评分卡 PMML TEST配置)',
  `artifact_uri` VARCHAR(500) NOT NULL COMMENT '模型制品URI',
  `artifact_hash` VARCHAR(64) NOT NULL COMMENT '模型制品SHA-256哈希',
  `artifact_size` BIGINT DEFAULT 0 COMMENT '制品大小(字节)',
  `engine_version` VARCHAR(32) NOT NULL COMMENT '兼容执行引擎版本',
  `config_json` LONGTEXT COMMENT '评分卡或执行器配置(JSON)',
  `developer_id` BIGINT DEFAULT NULL COMMENT '开发负责人ID(独立验证校验)',
  `training_scope` TEXT COMMENT '训练数据范围及排除条件(JSON)',
  `training_start_time` DATETIME(3) COMMENT '训练样本开始时间(毫秒)',
  `training_end_time` DATETIME(3) COMMENT '训练样本结束时间(毫秒)',
  `training_sample_count` BIGINT DEFAULT 0 COMMENT '训练样本数',
  `approval_status` VARCHAR(16) DEFAULT 'PENDING' COMMENT '部署审批状态(PENDING待审批 APPROVED已批准 REJECTED已拒绝)',
  `approved_by` BIGINT DEFAULT NULL COMMENT '部署批准人ID',
  `approved_time` DATETIME(3) COMMENT '部署批准时间(毫秒)',
  `approval_opinion` VARCHAR(500) DEFAULT '' COMMENT '部署审批意见',
  `deployed_time` DATETIME(3) COMMENT '部署时间(毫秒)',
  `retired_time` DATETIME(3) COMMENT '退役时间(毫秒)',
  `retire_reason` VARCHAR(500) DEFAULT '' COMMENT '退役或降级原因(制品与证据保留)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`model_version_id`),
  KEY `idx_risk_model_version_hash` (`artifact_hash`),
  KEY `idx_risk_model_version_variable_set` (`variable_set_id`),
  KEY `idx_risk_model_version_y_def` (`y_def_id`),
  UNIQUE KEY `uk_risk_model_version` (`model_id`, `version_no`),
  KEY `idx_risk_model_version_status` (`version_status`, `approval_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险模型版本表';
CREATE TABLE `risk_outbox_event` (
  `outbox_id` BIGINT NOT NULL COMMENT 'Outbox记录ID',
  `event_id` VARCHAR(64) NOT NULL COMMENT 'Outbox事件编号(唯一)',
  `event_type` VARCHAR(64) NOT NULL COMMENT '事件类型(DECISION_FINAL最终结果 REVIEW_CALLBACK人工回调 ALERT预警 ACTION_REQUEST处置等)',
  `aggregate_type` VARCHAR(32) NOT NULL COMMENT '聚合类型(DECISION决策 REVIEW复审 ALERT预警 ACTION处置 EVENT风险事件)',
  `aggregate_id` VARCHAR(64) NOT NULL COMMENT '聚合业务ID',
  `scene_code` VARCHAR(32) DEFAULT '' COMMENT '决策场景',
  `request_id` VARCHAR(64) DEFAULT '' COMMENT '原业务请求流水号',
  `schema_version` VARCHAR(32) NOT NULL COMMENT '事件模式版本',
  `payload_data` LONGTEXT COMMENT '待发布事件报文(JSON)',
  `payload_hash` VARCHAR(64) NOT NULL COMMENT '事件报文SHA-256哈希',
  `headers_json` TEXT COMMENT '消息头及路由信息(JSON)',
  `trace_id` VARCHAR(64) DEFAULT '' COMMENT '链路追踪ID',
  `publish_status` VARCHAR(16) DEFAULT 'PENDING' COMMENT '发布状态(PENDING待发布 SENDING发布中 SUCCESS成功 FAIL失败 DEAD死信)',
  `retry_count` INT DEFAULT 0 COMMENT '已重试次数',
  `max_retry_count` INT DEFAULT 10 COMMENT '最大重试次数',
  `available_time` DATETIME(3) NOT NULL COMMENT '可投递时间(毫秒)',
  `next_retry_time` DATETIME(3) COMMENT '下次重试时间(毫秒)',
  `last_retry_time` DATETIME(3) COMMENT '最近重试时间(毫秒)',
  `published_time` DATETIME(3) COMMENT '发布成功时间(毫秒)',
  `last_error` VARCHAR(1000) DEFAULT '' COMMENT '最近发布错误',
  `version` INT DEFAULT 0 COMMENT '乐观锁',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`outbox_id`),
  KEY `idx_risk_outbox_create_time` (`create_time`),
  UNIQUE KEY `uk_risk_outbox_event_id` (`event_id`),
  KEY `idx_risk_outbox_aggregate` (`aggregate_type`, `aggregate_id`),
  KEY `idx_risk_outbox_retry` (`publish_status`, `next_retry_time`),
  KEY `idx_risk_outbox_request` (`scene_code`, `request_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险Outbox事件表';
CREATE TABLE `risk_review_action` (
  `action_id` BIGINT NOT NULL COMMENT '复审动作ID',
  `review_task_id` BIGINT NOT NULL COMMENT '复审任务ID',
  `decision_id` BIGINT NOT NULL COMMENT '原决策ID',
  `action_seq` INT NOT NULL COMMENT '任务内动作序号',
  `review_round` INT DEFAULT 1 COMMENT '复审轮次',
  `action_type` VARCHAR(32) NOT NULL COMMENT '动作类型(CLAIM领取 ASSIGN分派 SUBMIT提交 SECOND_REVIEW复核 OVERRIDE推翻 REQUEST_SUPPLEMENT要求补件 SUBMIT_SUPPLEMENT提交补件 REASSESS重新评估 CLOSE关闭 TIMEOUT超时 CALLBACK结果回调)',
  `operator_id` BIGINT DEFAULT NULL COMMENT '操作人ID(系统动作为空)',
  `operator_name` VARCHAR(64) DEFAULT '' COMMENT '操作人姓名',
  `operator_role` VARCHAR(64) DEFAULT '' COMMENT '操作岗位',
  `before_status` VARCHAR(32) DEFAULT '' COMMENT '动作前任务状态',
  `after_status` VARCHAR(32) DEFAULT '' COMMENT '动作后任务状态',
  `before_result` VARCHAR(32) DEFAULT '' COMMENT '推翻前风险结论',
  `after_result` VARCHAR(32) DEFAULT '' COMMENT '推翻后风险结论',
  `reason_code` VARCHAR(64) DEFAULT '' COMMENT '理由码',
  `opinion` VARCHAR(1000) DEFAULT '' COMMENT '复审或复核意见',
  `supplement_items` TEXT COMMENT '补件项目或提交材料清单(JSON)',
  `supplement_uri` VARCHAR(500) DEFAULT '' COMMENT '加密补件材料URI',
  `supplement_deadline` DATETIME(3) COMMENT '补件截止时间(毫秒)',
  `separation_check_status` VARCHAR(16) DEFAULT 'NOT_REQUIRED' COMMENT '岗位分离校验(NOT_REQUIRED无需 PASSED通过 FAILED失败)',
  `hard_limit_check_status` VARCHAR(16) DEFAULT 'NOT_REQUIRED' COMMENT '硬限制校验(NOT_REQUIRED无需 PASSED通过 FAILED失败)',
  `action_status` VARCHAR(16) DEFAULT 'SUCCESS' COMMENT '动作状态(SUCCESS成功 REJECTED已拒绝 FAIL失败)',
  `action_time` DATETIME(3) NOT NULL COMMENT '动作时间(毫秒)',
  `error_msg` VARCHAR(1000) DEFAULT '' COMMENT '拒绝或失败原因',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`action_id`),
  KEY `idx_risk_review_action_type` (`action_type`, `action_status`),
  KEY `idx_risk_review_action_decision` (`decision_id`, `action_time`),
  KEY `idx_risk_review_action_operator` (`operator_id`, `action_time`),
  UNIQUE KEY `uk_risk_review_action_seq` (`review_task_id`, `action_seq`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险人工复审动作表';
CREATE TABLE `risk_review_task` (
  `review_task_id` BIGINT NOT NULL COMMENT '复审任务ID',
  `task_no` VARCHAR(64) NOT NULL COMMENT '复审任务编号(唯一)',
  `decision_id` BIGINT NOT NULL COMMENT '原决策ID(一个决策仅一个人工任务)',
  `biz_type` VARCHAR(32) DEFAULT '' COMMENT '业务类型',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务单据ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `product_id` BIGINT DEFAULT NULL COMMENT '产品ID',
  `apply_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '申请金额(用于分派和双人复核)',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `risk_level` VARCHAR(16) DEFAULT '' COMMENT '机器风险等级(LOW MEDIUM HIGH CRITICAL)',
  `machine_result` VARCHAR(32) NOT NULL COMMENT '机器原结论(PASS REJECT MANUAL SUPPLEMENT)',
  `machine_reason_codes` VARCHAR(2000) DEFAULT '' COMMENT '机器原因码(JSON数组)',
  `final_result` VARCHAR(32) DEFAULT '' COMMENT '人工最终结论(PASS通过 REJECT拒绝,空为未决)',
  `review_type` VARCHAR(32) DEFAULT 'MANUAL' COMMENT '复审类型(MANUAL人工 SUPPLEMENT补件 DOUBLE_CHECK双人复核)',
  `task_status` VARCHAR(32) DEFAULT 'PENDING' COMMENT '任务状态(PENDING待领取 CLAIMED已领取 IN_REVIEW复审中 WAITING_SUPPLEMENT等待补件 PENDING_SECOND_REVIEW待复核 APPROVED已通过 REJECTED已拒绝 CLOSED已关闭 TIMEOUT已超时)',
  `priority` VARCHAR(16) DEFAULT 'NORMAL' COMMENT '优先级(LOW低 NORMAL普通 HIGH高 URGENT紧急)',
  `skill_code` VARCHAR(64) DEFAULT '' COMMENT '所需人员技能编码',
  `assignee_id` BIGINT DEFAULT NULL COMMENT '当前处理人ID',
  `assignee_name` VARCHAR(64) DEFAULT '' COMMENT '当前处理人姓名',
  `first_reviewer_id` BIGINT DEFAULT NULL COMMENT '第一复审人ID',
  `second_reviewer_id` BIGINT DEFAULT NULL COMMENT '第二复核人ID',
  `claimed_time` DATETIME(3) COMMENT '领取时间(毫秒)',
  `due_time` DATETIME(3) COMMENT '处理或补件截止时间(毫秒)',
  `finish_time` DATETIME(3) COMMENT '完成时间(毫秒)',
  `hard_limit_flag` CHAR(1) DEFAULT 'N' COMMENT '包含不可推翻硬限制(Y是 N否)',
  `override_flag` CHAR(1) DEFAULT 'N' COMMENT '是否发生人工推翻(Y是 N否)',
  `reason_code` VARCHAR(64) DEFAULT '' COMMENT '最终或推翻理由码',
  `opinion` VARCHAR(1000) DEFAULT '' COMMENT '最终复审意见',
  `version` INT DEFAULT 0 COMMENT '乐观锁(并发领取)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`review_task_id`),
  UNIQUE KEY `uk_risk_review_task_decision` (`decision_id`),
  UNIQUE KEY `uk_risk_review_task_no` (`task_no`),
  KEY `idx_risk_review_task_assignee` (`assignee_id`, `task_status`),
  KEY `idx_risk_review_task_biz` (`biz_type`, `biz_id`),
  KEY `idx_risk_review_task_customer` (`customer_id`, `create_time`),
  KEY `idx_risk_review_task_queue` (`task_status`, `priority`, `due_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险人工复审任务表';
CREATE TABLE `risk_sample` (
  `sample_id` BIGINT NOT NULL COMMENT '样本ID',
  `sample_no` VARCHAR(64) NOT NULL COMMENT '样本编号(唯一)',
  `decision_id` BIGINT DEFAULT NULL COMMENT '来源决策ID',
  `source_event_id` VARCHAR(64) DEFAULT '' COMMENT '来源风险事件编号',
  `action_id` BIGINT DEFAULT NULL COMMENT '来源风险处置ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `biz_type` VARCHAR(32) DEFAULT '' COMMENT '业务类型',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务单据ID',
  `credit_contract_id` BIGINT DEFAULT NULL COMMENT 'credit授信合同ID(仅关联)',
  `loan_contract_id` BIGINT DEFAULT NULL COMMENT 'credit借据ID(仅关联)',
  `sample_type` VARCHAR(32) DEFAULT 'ORIGINAL' COMMENT '样本类型(ORIGINAL原始 REJECT_INFERENCE拒绝推断 OOT跨时间 VALIDATION验证)',
  `observation_time` DATETIME(3) NOT NULL COMMENT '样本观察点(毫秒)',
  `observation_start_time` DATETIME(3) COMMENT '观察期开始时间(毫秒)',
  `observation_end_time` DATETIME(3) COMMENT '观察期结束时间(毫秒)',
  `performance_start_time` DATETIME(3) COMMENT '表现期开始时间(毫秒)',
  `performance_end_time` DATETIME(3) COMMENT '表现期结束时间(毫秒)',
  `variable_set_id` BIGINT DEFAULT NULL COMMENT '样本变量集ID',
  `variable_set_version` VARCHAR(32) DEFAULT '' COMMENT '样本变量集版本',
  `offline_data_version` VARCHAR(64) DEFAULT '' COMMENT '样本离线数据版本',
  `snapshot_uri` VARCHAR(500) DEFAULT '' COMMENT '观察点变量快照URI',
  `snapshot_hash` VARCHAR(64) DEFAULT '' COMMENT '观察点变量快照SHA-256哈希',
  `point_in_time_status` VARCHAR(16) DEFAULT 'NOT_CHECKED' COMMENT '时点校验状态(NOT_CHECKED未校验 PASSED通过 FAILED失败)',
  `sample_status` VARCHAR(16) DEFAULT 'ACTIVE' COMMENT '样本状态(ACTIVE有效 INVALID失效 EXCLUDED排除)',
  `reject_flag` CHAR(1) DEFAULT 'N' COMMENT '被拒绝申请标志(Y是 N否)',
  `reject_inference_method` VARCHAR(64) DEFAULT '' COMMENT '独立拒绝推断口径(空表示不推断)',
  `sample_weight` DECIMAL(18,6) DEFAULT 1.000000 COMMENT '样本权重',
  `channel` VARCHAR(32) DEFAULT '' COMMENT '样本渠道',
  `customer_group` VARCHAR(64) DEFAULT '' COMMENT '样本客群',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`sample_id`),
  KEY `idx_risk_sample_action` (`action_id`),
  KEY `idx_risk_sample_decision` (`decision_id`),
  UNIQUE KEY `uk_risk_sample_no` (`sample_no`),
  KEY `idx_risk_sample_customer` (`customer_id`, `observation_time`),
  KEY `idx_risk_sample_observation` (`observation_time`, `performance_end_time`),
  KEY `idx_risk_sample_point_in_time` (`point_in_time_status`, `sample_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险样本表';
CREATE TABLE `risk_sample_label` (
  `label_id` BIGINT NOT NULL COMMENT '样本标签ID',
  `sample_id` BIGINT NOT NULL COMMENT '样本ID',
  `y_def_id` BIGINT NOT NULL COMMENT 'Y定义版本ID',
  `y_code` VARCHAR(64) NOT NULL COMMENT 'Y定义编码',
  `y_version` VARCHAR(32) NOT NULL COMMENT 'Y定义版本',
  `label_version` INT DEFAULT 1 COMMENT '标签版本(修正追加新版本)',
  `label_type` VARCHAR(32) DEFAULT 'INDETERMINATE' COMMENT '标签类型(GOOD好 BAD坏 INDETERMINATE不确定 REJECT_INFERENCE拒绝推断 NOT_APPLICABLE不适用)',
  `label_value` VARCHAR(64) DEFAULT '' COMMENT '标签原始值',
  `numeric_value` DECIMAL(18,6) DEFAULT NULL COMMENT '数值标签或违约概率',
  `label_status` VARCHAR(16) DEFAULT 'IMMATURE' COMMENT '标签状态(IMMATURE未成熟 MATURE已成熟 INVALID已失效 NOT_APPLICABLE不适用)',
  `observation_time` DATETIME(3) NOT NULL COMMENT '观察点(毫秒)',
  `performance_start_time` DATETIME(3) COMMENT '表现期开始时间(毫秒)',
  `performance_end_time` DATETIME(3) NOT NULL COMMENT '表现期结束时间(毫秒)',
  `mature_time` DATETIME(3) COMMENT '实际成熟时间(毫秒)',
  `maturity_check_time` DATETIME(3) COMMENT '最近成熟校验时间(毫秒)',
  `invalidate_reason` VARCHAR(500) DEFAULT '' COMMENT '标签失效原因',
  `source_event_id` VARCHAR(64) DEFAULT '' COMMENT '标签来源事件编号',
  `reject_inference_flag` CHAR(1) DEFAULT 'N' COMMENT '拒绝推断标签标志(Y是 N否,不得冒充真实贷后表现)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`label_id`),
  KEY `idx_risk_sample_label_event` (`source_event_id`),
  KEY `idx_risk_sample_label_y_def` (`y_def_id`),
  KEY `idx_risk_sample_label_maturity` (`label_status`, `performance_end_time`),
  UNIQUE KEY `uk_risk_sample_label_version` (`sample_id`, `y_def_id`, `label_version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险样本标签表';
CREATE TABLE `risk_strategy` (
  `strategy_id` BIGINT NOT NULL COMMENT '策略ID',
  `strategy_code` VARCHAR(64) NOT NULL COMMENT '策略编码(唯一且不复用)',
  `strategy_name` VARCHAR(128) NOT NULL COMMENT '策略名称',
  `scene_code` VARCHAR(32) NOT NULL COMMENT '适用场景(CREDIT LOAN LIMIT_ADJUST POSTLOAN)',
  `strategy_type` VARCHAR(32) NOT NULL COMMENT '策略类型(RULE_SET规则集 DECISION_TABLE决策表 DECISION_TREE决策树 DAG策略图)',
  `current_version` VARCHAR(32) DEFAULT '' COMMENT '当前冠军版本',
  `current_release_id` BIGINT DEFAULT NULL COMMENT '当前生效发布ID',
  `owner_id` BIGINT DEFAULT NULL COMMENT '负责人用户ID',
  `strategy_status` VARCHAR(16) DEFAULT 'DRAFT' COMMENT '策略状态(DRAFT草稿 ENABLED启用 DISABLED停用 ARCHIVED归档)',
  `description` VARCHAR(1000) DEFAULT '' COMMENT '策略说明',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`strategy_id`),
  UNIQUE KEY `uk_risk_strategy_code` (`strategy_code`),
  KEY `idx_risk_strategy_scene` (`scene_code`, `strategy_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险策略表';
CREATE TABLE `risk_strategy_node` (
  `strategy_node_id` BIGINT NOT NULL COMMENT '策略节点ID',
  `strategy_version_id` BIGINT NOT NULL COMMENT '策略版本ID',
  `node_code` VARCHAR(64) NOT NULL COMMENT '节点编码',
  `node_name` VARCHAR(128) NOT NULL COMMENT '节点名称',
  `node_type` VARCHAR(32) NOT NULL COMMENT '节点类型(RULE_SET DECISION_TABLE DECISION_TREE SCORECARD MODEL LIMIT PRICING SUB_STRATEGY)',
  `node_seq` INT DEFAULT 0 COMMENT '拓扑排序序号',
  `upstream_codes` VARCHAR(2000) DEFAULT '' COMMENT '上游节点编码(JSON数组)',
  `route_condition` TEXT COMMENT '受约束的结构化路由条件(JSON)',
  `config_json` LONGTEXT COMMENT '节点结构化配置及规则条件树(JSON)',
  `output_config` TEXT COMMENT '节点输出及动作配置(JSON)',
  `rule_artifact_hash` VARCHAR(64) DEFAULT '' COMMENT '规则制品SHA-256哈希',
  `node_status` VARCHAR(16) DEFAULT 'ENABLED' COMMENT '节点状态(ENABLED启用 DISABLED停用)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`strategy_node_id`),
  UNIQUE KEY `uk_risk_strategy_node` (`strategy_version_id`, `node_code`),
  KEY `idx_risk_strategy_node_seq` (`strategy_version_id`, `node_seq`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险策略节点表';
CREATE TABLE `risk_strategy_release` (
  `release_id` BIGINT NOT NULL COMMENT '发布ID',
  `release_no` VARCHAR(64) NOT NULL COMMENT '发布单号(唯一)',
  `strategy_id` BIGINT NOT NULL COMMENT '策略ID',
  `strategy_version_id` BIGINT NOT NULL COMMENT '目标策略版本ID',
  `scene_code` VARCHAR(32) NOT NULL COMMENT '发布场景',
  `release_type` VARCHAR(16) DEFAULT 'NEW' COMMENT '发布类型(NEW新发布 ROLLBACK回滚)',
  `release_mode` VARCHAR(16) DEFAULT 'ONLINE' COMMENT '运行模式(ONLINE在线 SHADOW影子 GRAY灰度)',
  `previous_release_id` BIGINT DEFAULT NULL COMMENT '上一发布ID',
  `rollback_target_version_id` BIGINT DEFAULT NULL COMMENT '回滚目标有效版本ID',
  `product_id` BIGINT DEFAULT NULL COMMENT '灰度产品ID(空为全部)',
  `channel` VARCHAR(32) DEFAULT '' COMMENT '灰度渠道(空为全部)',
  `customer_group` VARCHAR(64) DEFAULT '' COMMENT '灰度客群(空为全部)',
  `traffic_rate` DECIMAL(5,2) DEFAULT 100.00 COMMENT '流量比例(0至100)',
  `route_rule_json` TEXT COMMENT '产品渠道客群及流量路由规则(JSON)',
  `guardrail_json` TEXT COMMENT '通过率错误率时延等护栏(JSON)',
  `approval_status` VARCHAR(16) DEFAULT 'PENDING' COMMENT '审批状态(PENDING待审批 APPROVED已批准 REJECTED已拒绝)',
  `approver` VARCHAR(64) DEFAULT '' COMMENT '审批人',
  `approval_time` DATETIME(3) COMMENT '审批时间(毫秒)',
  `approval_opinion` VARCHAR(500) DEFAULT '' COMMENT '审批意见',
  `release_status` VARCHAR(16) DEFAULT 'PENDING' COMMENT '发布状态(PENDING待生效 ACTIVE生效 PAUSED暂停 STOPPED停止 ROLLED_BACK已回滚 FINISHED结束)',
  `effective_time` DATETIME(3) COMMENT '计划生效时间(毫秒)',
  `expire_time` DATETIME(3) COMMENT '计划失效时间(毫秒)',
  `actual_start_time` DATETIME(3) COMMENT '实际开始时间(毫秒)',
  `actual_end_time` DATETIME(3) COMMENT '实际结束时间(毫秒)',
  `shadow_diff_summary` TEXT COMMENT '影子运行模拟结果和差异摘要(JSON)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`release_id`),
  KEY `idx_risk_strategy_release_previous` (`previous_release_id`),
  UNIQUE KEY `uk_risk_strategy_release_no` (`release_no`),
  KEY `idx_risk_strategy_release_version` (`strategy_version_id`),
  KEY `idx_risk_strategy_release_route` (`scene_code`, `release_status`, `effective_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险策略发布表';
CREATE TABLE `risk_strategy_version` (
  `strategy_version_id` BIGINT NOT NULL COMMENT '策略版本ID',
  `strategy_id` BIGINT NOT NULL COMMENT '策略ID',
  `version_no` VARCHAR(32) NOT NULL COMMENT '策略版本号',
  `version_status` VARCHAR(32) DEFAULT 'DRAFT' COMMENT '版本状态(DRAFT草稿 VALIDATING验证中 PENDING_APPROVAL待审批 APPROVED已批准 PUBLISHED已发布 RETIRED退役 REJECTED已驳回)',
  `definition_json` LONGTEXT COMMENT '不可变策略DAG及结构化规则定义(JSON)',
  `artifact_uri` VARCHAR(500) DEFAULT '' COMMENT '编译制品URI',
  `artifact_hash` VARCHAR(64) DEFAULT '' COMMENT '编译制品SHA-256哈希',
  `engine_version` VARCHAR(32) NOT NULL COMMENT '兼容引擎版本',
  `variable_set_id` BIGINT DEFAULT NULL COMMENT '变量集ID',
  `variable_set_version` VARCHAR(32) DEFAULT '' COMMENT '变量集版本',
  `static_check_status` VARCHAR(16) DEFAULT 'NOT_RUN' COMMENT '静态校验状态(NOT_RUN未执行 PASSED通过 FAILED失败)',
  `dependency_check_status` VARCHAR(16) DEFAULT 'NOT_RUN' COMMENT '依赖校验状态(NOT_RUN未执行 PASSED通过 FAILED失败)',
  `regression_status` VARCHAR(16) DEFAULT 'NOT_RUN' COMMENT '历史样本回归状态(NOT_RUN未执行 PASSED通过 FAILED失败)',
  `regression_report_uri` VARCHAR(500) DEFAULT '' COMMENT '回归报告URI',
  `regression_report_hash` VARCHAR(64) DEFAULT '' COMMENT '回归报告SHA-256哈希',
  `diff_summary` TEXT COMMENT '回归差异及批准范围(JSON)',
  `change_summary` VARCHAR(1000) DEFAULT '' COMMENT '版本变更说明',
  `published_time` DATETIME(3) COMMENT '首次发布时间(毫秒)',
  `retired_time` DATETIME(3) COMMENT '退役时间(毫秒)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`strategy_version_id`),
  KEY `idx_risk_strategy_version_hash` (`artifact_hash`),
  UNIQUE KEY `uk_risk_strategy_version` (`strategy_id`, `version_no`),
  KEY `idx_risk_strategy_version_status` (`version_status`, `published_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险策略版本表';
CREATE TABLE `risk_variable` (
  `variable_id` BIGINT NOT NULL COMMENT '变量ID',
  `variable_code` VARCHAR(64) NOT NULL COMMENT '变量编码(唯一且不复用)',
  `variable_name` VARCHAR(128) NOT NULL COMMENT '变量名称',
  `business_definition` VARCHAR(1000) NOT NULL COMMENT '业务定义',
  `data_type` VARCHAR(16) NOT NULL COMMENT '数据类型(STRING NUMBER BOOLEAN DATETIME JSON)',
  `numeric_precision` INT DEFAULT NULL COMMENT '数值总精度',
  `numeric_scale` INT DEFAULT NULL COMMENT '数值小数位',
  `unit` VARCHAR(32) DEFAULT '' COMMENT '计量单位',
  `source_type` VARCHAR(16) NOT NULL COMMENT '来源类型(CONTEXT DERIVED EXTERNAL REDIS OFFLINE MODEL)',
  `source_code` VARCHAR(64) DEFAULT '' COMMENT '默认来源编码',
  `owner_id` BIGINT DEFAULT NULL COMMENT '责任人用户ID',
  `sensitive_level` VARCHAR(16) DEFAULT 'INTERNAL' COMMENT '密级(PUBLIC INTERNAL SENSITIVE HIGH_SENSITIVE)',
  `current_version` VARCHAR(32) DEFAULT '' COMMENT '当前已发布版本',
  `variable_status` VARCHAR(16) DEFAULT 'DRAFT' COMMENT '变量状态(DRAFT草稿 ENABLED启用 DISABLED停用 DEPRECATED废弃)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`variable_id`),
  UNIQUE KEY `uk_risk_variable_code` (`variable_code`),
  KEY `idx_risk_variable_status` (`variable_status`),
  KEY `idx_risk_variable_source` (`source_type`, `source_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险变量定义表';
CREATE TABLE `risk_variable_lineage` (
  `lineage_id` BIGINT NOT NULL COMMENT '血缘ID',
  `variable_version_id` BIGINT NOT NULL COMMENT '所属变量版本ID',
  `source_type` VARCHAR(32) NOT NULL COMMENT '上游类型(DATASOURCE数据源 VARIABLE变量 MODEL模型)',
  `source_id` BIGINT DEFAULT NULL COMMENT '上游对象ID',
  `source_code` VARCHAR(64) NOT NULL COMMENT '上游对象编码',
  `source_version` VARCHAR(32) DEFAULT '' COMMENT '上游版本',
  `target_type` VARCHAR(32) NOT NULL COMMENT '下游类型(VARIABLE变量 STRATEGY策略 MODEL模型 VARIABLE_SET变量集)',
  `target_id` BIGINT DEFAULT NULL COMMENT '下游对象ID',
  `target_code` VARCHAR(64) NOT NULL COMMENT '下游对象编码',
  `target_version` VARCHAR(32) DEFAULT '' COMMENT '下游版本',
  `relation_type` VARCHAR(16) DEFAULT 'INPUT' COMMENT '关系类型(INPUT输入 DERIVE派生 TRAIN训练 REFERENCE引用)',
  `dependency_path` TEXT COMMENT '依赖路径或循环路径(JSON)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`lineage_id`),
  KEY `idx_risk_variable_lineage_version` (`variable_version_id`),
  KEY `idx_risk_variable_lineage_target` (`target_type`, `target_id`),
  UNIQUE KEY `uk_risk_variable_lineage` (`source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险变量血缘表';
CREATE TABLE `risk_variable_offline_value` (
  `offline_value_id` BIGINT NOT NULL COMMENT '离线变量值ID',
  `variable_id` BIGINT NOT NULL COMMENT '变量ID',
  `variable_version_id` BIGINT NOT NULL COMMENT '变量版本ID',
  `variable_code` VARCHAR(64) NOT NULL COMMENT '变量编码',
  `variable_version` VARCHAR(32) NOT NULL COMMENT '变量版本',
  `subject_type` VARCHAR(32) NOT NULL COMMENT '主体类型(CUSTOMER客户 DEVICE设备 LOAN借据 ACCOUNT账户)',
  `subject_key` VARCHAR(128) NOT NULL COMMENT '主体键或不可逆哈希',
  `batch_no` VARCHAR(64) NOT NULL COMMENT '离线批次数号',
  `data_version` VARCHAR(64) NOT NULL COMMENT '完整离线数据版本',
  `buffer_slot` CHAR(1) NOT NULL COMMENT '双Buffer槽位(A槽 B槽)',
  `value_string` TEXT COMMENT '字符串或加密值',
  `value_number` DECIMAL(38,10) DEFAULT NULL COMMENT '数值(含真实零值)',
  `value_bool` CHAR(1) DEFAULT NULL COMMENT '布尔值(Y真 N假)',
  `value_time` DATETIME(3) COMMENT '时间值(毫秒)',
  `event_time` DATETIME(3) NOT NULL COMMENT '业务发生时间(毫秒)',
  `available_time` DATETIME(3) NOT NULL COMMENT '数据可用时间(毫秒)',
  `calculate_time` DATETIME(3) COMMENT '计算时间(毫秒)',
  `quality_status` VARCHAR(32) DEFAULT 'NORMAL' COMMENT '质量状态(NORMAL ZERO MISSING NOT_APPLICABLE UNAUTHORIZED FETCH_FAILED STALE INVALID)',
  `missing_reason` VARCHAR(32) DEFAULT 'NONE' COMMENT '缺失原因(NONE NOT_COLLECTED NO_AUTH NOT_APPLICABLE TIMEOUT FETCH_ERROR SOURCE_UNAVAILABLE)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`offline_value_id`),
  KEY `idx_risk_offline_value_available` (`available_time`),
  KEY `idx_risk_offline_value_batch` (`batch_no`, `buffer_slot`),
  KEY `idx_risk_offline_value_subject` (`subject_type`, `subject_key`, `event_time`),
  UNIQUE KEY `uk_risk_offline_value` (`variable_code`, `variable_version`, `subject_type`, `subject_key`, `data_version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险离线变量值表';
CREATE TABLE `risk_variable_set` (
  `variable_set_id` BIGINT NOT NULL COMMENT '变量集ID',
  `set_code` VARCHAR(64) NOT NULL COMMENT '变量集编码',
  `set_name` VARCHAR(128) NOT NULL COMMENT '变量集名称',
  `version_no` VARCHAR(32) NOT NULL COMMENT '变量集版本号',
  `purpose` VARCHAR(16) NOT NULL COMMENT '用途(RULE规则 STRATEGY策略 MODEL模型)',
  `owner_id` BIGINT DEFAULT NULL COMMENT '负责人用户ID',
  `version_status` VARCHAR(16) DEFAULT 'DRAFT' COMMENT '版本状态(DRAFT草稿 APPROVED已批准 PUBLISHED已发布 RETIRED退役)',
  `artifact_hash` VARCHAR(64) DEFAULT '' COMMENT '冻结变量集SHA-256哈希',
  `description` VARCHAR(1000) DEFAULT '' COMMENT '变量集说明',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`variable_set_id`),
  KEY `idx_risk_variable_set_status` (`purpose`, `version_status`),
  UNIQUE KEY `uk_risk_variable_set_version` (`set_code`, `version_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险变量集表';
CREATE TABLE `risk_variable_set_item` (
  `item_id` BIGINT NOT NULL COMMENT '变量集明细ID',
  `variable_set_id` BIGINT NOT NULL COMMENT '变量集ID',
  `variable_id` BIGINT NOT NULL COMMENT '变量ID',
  `variable_version_id` BIGINT NOT NULL COMMENT '固定的变量版本ID',
  `variable_code` VARCHAR(64) NOT NULL COMMENT '变量编码',
  `variable_version` VARCHAR(32) NOT NULL COMMENT '固定的变量版本',
  `alias_name` VARCHAR(64) DEFAULT '' COMMENT '在规则或模型中的别名',
  `sort_no` INT DEFAULT 0 COMMENT '排序号',
  `required_flag` CHAR(1) DEFAULT 'N' COMMENT '必要变量标志(Y是 N否)',
  `missing_policy` VARCHAR(32) DEFAULT '' COMMENT '覆盖变量默认缺失路径(WAIT MANUAL DEGRADE DEFAULT FAIL,空为继承)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`item_id`),
  KEY `idx_risk_variable_set_item_variable` (`variable_id`),
  KEY `idx_risk_variable_set_item_version` (`variable_version_id`),
  UNIQUE KEY `uk_risk_variable_set_item` (`variable_set_id`, `variable_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险变量集明细表';
CREATE TABLE `risk_variable_version` (
  `variable_version_id` BIGINT NOT NULL COMMENT '变量版本ID',
  `variable_id` BIGINT NOT NULL COMMENT '变量ID',
  `version_no` VARCHAR(32) NOT NULL COMMENT '变量版本号',
  `source_type` VARCHAR(16) NOT NULL COMMENT '来源类型(CONTEXT DERIVED EXTERNAL REDIS OFFLINE MODEL)',
  `source_code` VARCHAR(64) DEFAULT '' COMMENT '来源编码',
  `data_type` VARCHAR(16) NOT NULL COMMENT '数据类型(STRING NUMBER BOOLEAN DATETIME JSON)',
  `numeric_precision` INT DEFAULT NULL COMMENT '数值总精度',
  `numeric_scale` INT DEFAULT NULL COMMENT '数值小数位',
  `calc_logic` LONGTEXT COMMENT '受约束的计算口径及表达式(JSON,非SQL或脚本)',
  `window_type` VARCHAR(32) DEFAULT 'NONE' COMMENT '统计窗口类型(NONE无 FIXED固定 SLIDING滑动)',
  `window_value` INT DEFAULT 0 COMMENT '统计窗口长度',
  `window_unit` VARCHAR(16) DEFAULT 'NONE' COMMENT '窗口单位(NONE无 DAY天 HOUR小时 MINUTE分钟)',
  `engine_version` VARCHAR(32) NOT NULL COMMENT '计算引擎版本',
  `online_impl_hash` VARCHAR(64) DEFAULT '' COMMENT '在线实现SHA-256哈希',
  `offline_impl_hash` VARCHAR(64) DEFAULT '' COMMENT '离线实现SHA-256哈希',
  `consistency_tolerance` DECIMAL(18,6) DEFAULT 0.000000 COMMENT '离在线允许误差',
  `null_rate_threshold` DECIMAL(10,6) DEFAULT NULL COMMENT '空值率护栏(小数)',
  `freshness_threshold_ms` BIGINT DEFAULT NULL COMMENT '数据新鲜度护栏(毫秒)',
  `drift_threshold` DECIMAL(18,6) DEFAULT NULL COMMENT '分布漂移护栏',
  `missing_policy` VARCHAR(32) DEFAULT 'WAIT' COMMENT '批准的缺失路径(WAIT挂起 MANUAL转人工 DEGRADE降级 DEFAULT默认值 FAIL失败)',
  `default_value` VARCHAR(500) DEFAULT NULL COMMENT '批准的缺失默认值(空表示不补零)',
  `version_status` VARCHAR(32) DEFAULT 'DRAFT' COMMENT '版本状态(DRAFT草稿 VALIDATING验证中 APPROVED已批准 PUBLISHED已发布 RETIRED退役 REJECTED已驳回)',
  `validation_status` VARCHAR(16) DEFAULT 'NOT_RUN' COMMENT '离在线及时点验证状态(NOT_RUN未执行 PASSED通过 FAILED失败)',
  `validation_report` TEXT COMMENT '一致性空值率新鲜度漂移验证报告(JSON)',
  `effective_time` DATETIME(3) COMMENT '生效时间(毫秒)',
  `expire_time` DATETIME(3) COMMENT '失效时间(毫秒)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`variable_version_id`),
  KEY `idx_risk_variable_version_source` (`source_type`, `source_code`),
  UNIQUE KEY `uk_risk_variable_version` (`variable_id`, `version_no`),
  KEY `idx_risk_variable_version_status` (`version_status`, `validation_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险变量版本表';
CREATE TABLE `risk_y_def` (
  `y_def_id` BIGINT NOT NULL COMMENT 'Y定义版本ID',
  `y_code` VARCHAR(64) NOT NULL COMMENT 'Y定义编码',
  `y_name` VARCHAR(128) NOT NULL COMMENT 'Y定义名称',
  `version_no` VARCHAR(32) NOT NULL COMMENT 'Y定义版本号',
  `business_definition` VARCHAR(1000) NOT NULL COMMENT '业务定义',
  `definition_json` TEXT COMMENT '结构化Y口径及排除规则(JSON)',
  `observation_days` INT DEFAULT 0 COMMENT '观察期(天)',
  `performance_days` INT NOT NULL COMMENT '表现期(天)',
  `good_definition` VARCHAR(1000) DEFAULT '' COMMENT '好客户定义',
  `bad_definition` VARCHAR(1000) DEFAULT '' COMMENT '坏客户定义',
  `indeterminate_definition` VARCHAR(1000) DEFAULT '' COMMENT '不确定样本定义',
  `maturity_rule` TEXT COMMENT '标签成熟及失效规则(JSON)',
  `y_status` VARCHAR(16) DEFAULT 'DRAFT' COMMENT '定义状态(DRAFT草稿 PUBLISHED已发布 RETIRED退役)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) COMMENT '创建时间(毫秒)',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) COMMENT '更新时间(毫秒)',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`y_def_id`),
  KEY `idx_risk_y_def_status` (`y_status`),
  UNIQUE KEY `uk_risk_y_def_version` (`y_code`, `version_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险Y定义表';
-- ----------------------------
-- Risk control enhancement schema (incremental merged)
-- ----------------------------
alter table risk_decision add column decision_domain varchar(32) default '' comment '决策域(CREDIT LOAN LIMIT_ADJUST POSTLOAN FRAUD)';
alter table risk_decision add column disposition_json text default null comment '分层处置及建议值(JSON)';
alter table risk_decision add column suggest_down_payment_rate decimal(10,6) default null comment '建议首付比例';
alter table risk_decision add column suggest_down_payment_amount decimal(18,2) default null comment '建议首付金额';
alter table risk_decision add column earliest_disburse_time datetime(3) default null comment '建议最早放款时间(毫秒)';
alter table risk_decision add column latency_budget_ms bigint(20) default 0 comment '决策时延预算(毫秒)';
alter table risk_decision add column wait_reason varchar(64) default '' comment '等待原因编码';
alter table risk_decision_rule_hit add column disposition_json text default null comment '规则输出分层处置(JSON)';
alter table risk_decision_rule_hit add column rule_priority int(11) default 0 comment '规则优先级';
alter table risk_decision_rule_hit add column mutex_group varchar(64) default '' comment '互斥组编码';
alter table risk_decision_model add column contribution_json text default null comment '模型逐项贡献(JSON)';
alter table risk_decision_model add column degrade_code varchar(64) default '' comment '模型降级编码';
alter table risk_strategy_version add column degrade_policy_json text default null comment '策略级异常降级路径配置(JSON)';
alter table risk_strategy_node add column node_semantics_json text default null comment '节点语义扩展(矩阵默认行、子树版本等JSON)';
alter table risk_strategy_node add column degrade_path varchar(32) default '' comment '节点异常降级路径(FAIL/MANUAL/WAITING_DATA)';
alter table risk_strategy_node add column timeout_ms bigint(20) default 0 comment '节点超时预算(毫秒)';
alter table risk_sample add column auto_generated_flag char(1) default 'N' comment '是否自动回流生成(Y/N)';
alter table risk_sample add column source_decision_version varchar(32) default '' comment '来源决策策略版本';
alter table risk_sample_label add column auto_matured_flag char(1) default 'N' comment '是否自动成熟(Y/N)';
alter table risk_list_entry add column list_category varchar(32) default 'PERMANENT' comment '名单分级(PERMANENT永久 OBSERVATION观察 CHALLENGE挑战 WHITELIST白名单)';
alter table risk_list_entry add column appeal_status varchar(16) default 'NONE' comment '申诉状态(NONE无 PENDING待处理 APPROVED已纠正 REJECTED已驳回)';
alter table risk_list_entry add column evidence_fact_id bigint(20) default null comment '关联名单命中事实ID';
alter table risk_list_entry add column review_required_flag char(1) default 'N' comment '是否要求审批(Y/N)';
alter table risk_action add column dispatch_mode varchar(16) default 'MANUAL' comment '派发模式(MANUAL人工 AUTO自动)';
alter table risk_action add column high_impact_flag char(1) default 'N' comment '高影响处置标志(Y/N)';
alter table risk_sample add unique index uk_risk_sample_decision_type (decision_id, sample_type);
alter table risk_decision add index idx_risk_decision_domain (decision_domain, decision_time);
alter table risk_list_entry add index idx_risk_list_entry_category (list_category, entry_status, expire_time);
create table risk_feature_fact (
  fact_id bigint(20) not null comment '事实ID',
  subject_type varchar(32) not null comment '主体类型(CUSTOMER客户 APPLY申请 DEVICE设备 PHONE手机号 IDENTITY证件 ACCOUNT银行账户)',
  subject_hash varchar(64) not null comment '主体哈希(HMAC-SHA256)',
  fact_type varchar(64) not null comment '事实类型(APPLICATION申请 DISBURSEMENT放款 REPAYMENT还款 OVERDUE逾期 BLACKLIST名单 BEHAVIOR行为 DEVICE_DEVICE设备 RELATION关系)',
  fact_code varchar(64) default '' comment '事实编码',
  event_time datetime(3) not null comment '事件发生时间(毫秒)',
  available_time datetime(3) not null comment '数据可用时间(毫秒)',
  source_type varchar(32) default '' comment '来源类型',
  source_id varchar(128) default '' comment '来源记录ID',
  biz_apply_id bigint(20) default null comment '关联申请ID',
  customer_id bigint(20) default null comment '客户ID',
  amount decimal(18,2) default null comment '金额',
  count_value decimal(18,6) default null comment '计数或权重值',
  value_number decimal(38,10) default null comment '数值',
  value_string varchar(500) default '' comment '字符串值',
  value_json text default null comment '扩展值(JSON)',
  currency char(3) default 'MXN' comment '币种',
  data_version varchar(64) default '' comment '数据版本',
  idempotency_key varchar(128) not null comment '幂等键',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (fact_id),
  unique key uk_risk_feature_fact_idem (idempotency_key),
  key idx_risk_feature_fact_subject (subject_type, subject_hash, fact_type, event_time),
  key idx_risk_feature_fact_available (available_time),
  key idx_risk_feature_fact_apply (biz_apply_id),
  key idx_risk_feature_fact_customer (customer_id)
) engine=innodb comment = '风险特征事实表';

create table risk_feature_value (
  value_id bigint(20) not null comment '特征值ID',
  variable_code varchar(64) not null comment '变量编码',
  variable_version varchar(32) not null comment '变量版本',
  subject_type varchar(32) not null comment '主体类型',
  subject_hash varchar(64) not null comment '主体哈希',
  observation_time datetime(3) not null comment '观察时点(毫秒)',
  available_time datetime(3) not null comment '可用时点(毫秒)',
  window_start_time datetime(3) default null comment '窗口开始时间(毫秒)',
  window_end_time datetime(3) default null comment '窗口结束时间(毫秒)',
  data_type varchar(16) not null comment '数据类型(STRING NUMBER BOOLEAN DATETIME JSON)',
  value_number decimal(38,10) default null comment '数值结果',
  value_string text default null comment '字符串结果',
  value_bool char(1) default null comment '布尔结果(Y/N)',
  value_json text default null comment 'JSON结果',
  count_value bigint(20) default 0 comment '窗口计数',
  avg_per_day decimal(18,6) default null comment '窗口日均值',
  baseline_value decimal(38,10) default null comment '自身历史基线',
  deviation_rate decimal(18,6) default null comment '相对基线偏离度',
  quality_status varchar(32) default 'NORMAL' comment '质量状态',
  missing_reason varchar(32) default 'NONE' comment '缺失原因',
  calc_logic_hash varchar(64) default '' comment '计算逻辑SHA-256',
  engine_version varchar(32) default '' comment '计算引擎版本',
  offline_data_version varchar(64) default '' comment '离线数据版本',
  calc_time datetime(3) default null comment '计算时间(毫秒)',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (value_id),
  unique key uk_risk_feature_value (variable_code, variable_version, subject_type, subject_hash, observation_time),
  key idx_risk_feature_value_subject (subject_type, subject_hash, observation_time),
  key idx_risk_feature_value_variable (variable_code, observation_time)
) engine=innodb comment = '特征离线计算快照表';

create table risk_relation_node (
  node_id bigint(20) not null comment '节点ID',
  node_type varchar(32) not null comment '节点类型(CUSTOMER DEVICE PHONE IDENTITY ADDRESS BANK_ACCOUNT CONTACT STORE)',
  node_hash varchar(64) not null comment '节点哈希值',
  first_seen_time datetime(3) default null comment '首次出现时间(毫秒)',
  last_seen_time datetime(3) default null comment '最近出现时间(毫秒)',
  risk_flag char(1) default 'N' comment '风险标记(Y/N)',
  risk_level varchar(16) default '' comment '节点风险等级',
  source_count int(11) default 0 comment '引用来源数',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (node_id),
  unique key uk_risk_relation_node (node_type, node_hash),
  key idx_risk_relation_node_seen (node_type, last_seen_time)
) engine=innodb comment = '风险关系网络节点表';

create table risk_relation_edge (
  edge_id bigint(20) not null comment '边ID',
  source_node_id bigint(20) not null comment '源节点ID',
  target_node_id bigint(20) not null comment '目标节点ID',
  relation_type varchar(32) not null comment '关系类型(SHARED_DEVICE SHARED_PHONE SHARED_ADDRESS CONTACT BANK_ACCOUNT STORE_VISIT)',
  weight decimal(10,6) default 1.000000 comment '关系权重',
  first_seen_time datetime(3) default null comment '首次出现时间(毫秒)',
  last_seen_time datetime(3) default null comment '最近出现时间(毫秒)',
  source_apply_id bigint(20) default null comment '来源申请ID',
  source_decision_id bigint(20) default null comment '来源决策ID',
  source_type varchar(32) default '' comment '来源类型',
  evidence_ref varchar(500) default '' comment '证据引用',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (edge_id),
  unique key uk_risk_relation_edge (source_node_id, target_node_id, relation_type),
  key idx_risk_relation_edge_target (target_node_id, relation_type),
  key idx_risk_relation_edge_seen (last_seen_time)
) engine=innodb comment = '风险关系网络边表';

create table risk_list_hit_fact (
  hit_fact_id bigint(20) not null comment '命中事实ID',
  subject_type varchar(32) not null comment '主体类型',
  subject_hash varchar(64) not null comment '主体哈希',
  subject_id bigint(20) default null comment '主体业务ID',
  institution_id bigint(20) default null comment '机构ID',
  institution_code varchar(64) default '' comment '机构编码',
  product_id bigint(20) default null comment '产品ID',
  product_code varchar(64) default '' comment '产品编码',
  hit_type varchar(32) not null comment '命中类型(QUERY APPLICATION DISBURSEMENT OVERDUE CURRENT_OVERDUE)',
  hit_status varchar(16) default 'ACTIVE' comment '命中状态(ACTIVE有效 RESOLVED已解决 NORMAL_SETTLED正常结清 EXPIRED已过期)',
  severity varchar(16) default '' comment '严重度',
  hit_time datetime(3) not null comment '命中时间(毫秒)',
  available_time datetime(3) default null comment '数据可用时间(毫秒)',
  source_type varchar(32) default '' comment '来源类型',
  source_ref varchar(128) default '' comment '来源引用',
  raw_identifier_hash varchar(64) default '' comment '原始标识哈希',
  amount decimal(18,2) default null comment '涉及金额',
  currency char(3) default 'MXN' comment '币种',
  overdue_days int(11) default 0 comment '逾期天数',
  idempotency_key varchar(128) not null comment '幂等键',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (hit_fact_id),
  unique key uk_risk_list_hit_fact_idem (idempotency_key),
  key idx_risk_list_hit_fact_subject (subject_type, subject_hash, hit_time),
  key idx_risk_list_hit_fact_inst (institution_id, hit_type, hit_status),
  key idx_risk_list_hit_fact_status (hit_status, hit_time)
) engine=innodb comment = '名单原始命中事实表';

create table risk_list_label_sample (
  label_sample_id bigint(20) not null comment '名单样本标签ID',
  hit_fact_id bigint(20) default null comment '名单命中事实ID',
  subject_type varchar(32) not null comment '主体类型',
  subject_hash varchar(64) not null comment '主体哈希',
  institution_id bigint(20) default null comment '机构ID',
  product_id bigint(20) default null comment '产品ID',
  sample_type varchar(32) default 'INSTALLMENT' comment '样本口径(SHORT_LOAN短贷 INSTALLMENT分期)',
  label_status varchar(16) default 'IMMATURE' comment '标签状态(IMMATURE未成熟 MATURE成熟 GREY灰样本 INVALID失效)',
  good_bad_flag varchar(16) default '' comment '好坏标记(GOOD BAD GREY)',
  overdue_days int(11) default 0 comment '逾期天数',
  max_overdue_days int(11) default 0 comment '最大逾期天数',
  observation_time datetime(3) not null comment '观察时点(毫秒)',
  performance_start_time datetime(3) default null comment '表现期开始时间(毫秒)',
  performance_end_time datetime(3) default null comment '表现期结束时间(毫秒)',
  matured_time datetime(3) default null comment '成熟时间(毫秒)',
  point_in_time_status varchar(16) default 'NOT_CHECKED' comment '时点校验状态(NOT_CHECKED PASSED FAILED)',
  source_event_id varchar(64) default '' comment '来源事件编号',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (label_sample_id),
  unique key uk_risk_list_label_sample (hit_fact_id, sample_type, observation_time),
  key idx_risk_list_label_subject (subject_type, subject_hash, observation_time),
  key idx_risk_list_label_maturity (label_status, performance_end_time)
) engine=innodb comment = '名单样本标签成熟度表';

create table risk_list_feature_wide (
  feature_id bigint(20) not null comment '名单特征ID',
  subject_type varchar(32) not null comment '主体类型',
  subject_hash varchar(64) not null comment '主体哈希',
  snapshot_time datetime(3) not null comment '快照时间(毫秒)',
  institution_id bigint(20) default null comment '机构ID',
  product_id bigint(20) default null comment '产品ID',
  scoring_version varchar(32) not null comment '评分版本',
  tier1_hit_count int(11) default 0 comment '高可信近端命中数',
  tier2_hit_count int(11) default 0 comment '中可信命中数',
  tier3_hit_count int(11) default 0 comment '低可信或远期命中数',
  recent_hit_days int(11) default null comment '最近命中距今天数',
  max_severity varchar(16) default '' comment '最大严重度',
  institution_credibility decimal(10,6) default null comment '机构可信度',
  product_similarity decimal(10,6) default null comment '产品相似度',
  raw_score decimal(18,6) default null comment '原始评分',
  list_level varchar(8) default '' comment '名单等级(A-E)',
  detail_json text default null comment '评分构成明细(JSON)',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (feature_id),
  unique key uk_risk_list_feature_wide (subject_type, subject_hash, snapshot_time, scoring_version),
  key idx_risk_list_feature_level (list_level, snapshot_time),
  key idx_risk_list_feature_inst (institution_id)
) engine=innodb comment = '名单特征宽表与评分表';

create table risk_list_institution_dim (
  institution_id bigint(20) not null comment '机构ID',
  institution_code varchar(64) not null comment '机构编码',
  institution_name varchar(255) not null comment '机构名称',
  institution_level varchar(32) default '' comment '机构层级',
  institution_type varchar(32) default '' comment '机构类型(BANK FINTECH CREDIT_BUREAU RETAIL_CREDIT UNION)',
  country_code char(2) default 'MX' comment '国家代码',
  credibility_score decimal(10,6) default 1.000000 comment '机构可信度',
  dim_status varchar(16) default 'ACTIVE' comment '维度状态(ACTIVE有效 INACTIVE停用)',
  effective_time datetime(3) default null comment '生效时间(毫秒)',
  expire_time datetime(3) default null comment '失效时间(毫秒)',
  version_no int(11) default 1 comment '维度版本',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (institution_id),
  unique key uk_risk_list_institution_code (institution_code),
  key idx_risk_list_institution_type (institution_type, dim_status)
) engine=innodb comment = '名单机构维表';

create table risk_list_product_dim (
  product_dim_id bigint(20) not null comment '产品维度ID',
  product_code varchar(64) not null comment '产品编码',
  product_name varchar(128) default '' comment '产品名称',
  institution_id bigint(20) default null comment '所属机构ID',
  product_type varchar(32) default '' comment '产品类型(CASH SHORT_LOAN INSTALLMENT CREDIT_CARD REVOLVING)',
  term_min int(11) default 0 comment '最小期限',
  term_max int(11) default 0 comment '最大期限',
  installment_count int(11) default 0 comment '期数',
  country_code char(2) default 'MX' comment '国家代码',
  dim_status varchar(16) default 'ACTIVE' comment '维度状态(ACTIVE INACTIVE)',
  effective_time datetime(3) default null comment '生效时间(毫秒)',
  expire_time datetime(3) default null comment '失效时间(毫秒)',
  version_no int(11) default 1 comment '维度版本',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (product_dim_id),
  unique key uk_risk_list_product_code (product_code),
  key idx_risk_list_product_inst (institution_id, product_type, dim_status)
) engine=innodb comment = '名单产品维表';

create table risk_external_budget (
  budget_id bigint(20) not null comment '预算记录ID',
  datasource_code varchar(64) not null comment '数据源编码',
  period_type varchar(16) default 'DAILY' comment '周期类型(DAILY日 MONTHLY月)',
  budget_date date not null comment '预算周期日期',
  scene_code varchar(32) default '' comment '场景编码',
  product_id bigint(20) default 0 comment '产品ID(0表示全部)',
  quota_limit bigint(20) default 0 comment '调用配额上限(0不限额)',
  used_count bigint(20) default 0 comment '已使用次数',
  cost_limit decimal(18,4) default 0.0000 comment '成本预算上限',
  cost_amount decimal(18,4) default 0.0000 comment '已发生成本',
  alert_threshold decimal(10,6) default 0.800000 comment '告警阈值比例',
  budget_status varchar(16) default 'ACTIVE' comment '预算状态(ACTIVE正常 THROTTLED限流 EXCEEDED超限)',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (budget_id),
  unique key uk_risk_external_budget (datasource_code, period_type, budget_date, scene_code, product_id),
  key idx_risk_external_budget_date (budget_date, datasource_code)
) engine=innodb comment = '外部数据预算配额表';

create table risk_external_cache (
  cache_id bigint(20) not null comment '缓存ID',
  datasource_code varchar(64) not null comment '数据源编码',
  subject_type varchar(32) not null comment '主体类型',
  subject_hash varchar(64) not null comment '主体哈希',
  cache_key varchar(128) not null comment '缓存键',
  data_version varchar(64) default '' comment '数据版本',
  response_status varchar(16) default 'SUCCESS' comment '响应状态(SUCCESS成功 TIMEOUT超时 FAILED失败)',
  response_json longtext default null comment '响应报文(JSON,敏感字段加密)',
  response_hash varchar(64) default '' comment '响应SHA-256',
  fetched_time datetime(3) default null comment '获取时间(毫秒)',
  expire_time datetime(3) not null comment '缓存失效时间(毫秒)',
  cost_amount decimal(18,4) default 0.0000 comment '本次调用成本',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (cache_id),
  unique key uk_risk_external_cache_key (cache_key),
  key idx_risk_external_cache_subject (datasource_code, subject_type, subject_hash),
  key idx_risk_external_cache_expire (expire_time)
) engine=innodb comment = '外部数据结果缓存表';

create table risk_model_monitor_snapshot (
  snapshot_id bigint(20) not null comment '监控快照ID',
  model_id bigint(20) not null comment '模型ID',
  model_version_id bigint(20) not null comment '模型版本ID',
  model_code varchar(64) not null comment '模型编码',
  model_version varchar(32) not null comment '模型版本',
  window_type varchar(16) default 'DAILY' comment '窗口类型(DAILY WEEKLY MONTHLY)',
  window_start_time datetime(3) not null comment '窗口开始时间(毫秒)',
  window_end_time datetime(3) not null comment '窗口结束时间(毫秒)',
  sample_count bigint(20) default 0 comment '观察样本数',
  mature_sample_count bigint(20) default 0 comment '成熟样本数',
  psi decimal(18,6) default null comment 'PSI稳定性指标',
  ks decimal(18,6) default null comment 'KS区分度指标',
  auc decimal(18,6) default null comment 'AUC区分度指标',
  calibration decimal(18,6) default null comment '校准指标',
  alert_level varchar(16) default 'NORMAL' comment '告警级别(NORMAL正常 WARN预警 BREACH越界)',
  metrics_json text default null comment '完整指标(JSON)',
  report_uri varchar(500) default '' comment '监控报告URI',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (snapshot_id),
  unique key uk_risk_model_monitor_snapshot (model_version_id, window_type, window_start_time),
  key idx_risk_model_monitor_alert (alert_level, window_end_time),
  key idx_risk_model_monitor_model (model_id, window_end_time)
) engine=innodb comment = '模型监控快照表';



-- risk_strategy_release 发布审批强化字段
alter table risk_strategy_release add column submitter varchar(64) default '' comment '提交人';
alter table risk_strategy_release add column required_approvals int(11) default 1 comment '所需审批人数(1单审 2双人复核)';
alter table risk_strategy_release add column second_approver varchar(64) default '' comment '第二审批人';
alter table risk_strategy_release add column second_approval_time datetime(3) default null comment '第二审批时间(毫秒)';
alter table risk_strategy_release add column second_approval_opinion varchar(500) default '' comment '第二审批意见';
alter table risk_strategy_release add column approval_history_json text default null comment '审批与违规尝试记录(JSON)';


-- 影子策略逐请求差异记录表（risk_strategy_shadow_diff）
create table risk_strategy_shadow_diff (
  diff_id bigint(20) not null comment '差异记录ID',
  release_id bigint(20) not null comment '影子发布ID',
  strategy_id bigint(20) default null comment '策略ID',
  strategy_version_id bigint(20) default null comment '策略版本ID',
  strategy_version varchar(32) default '' comment '策略版本号',
  champion_release_id bigint(20) default null comment '冠军发布ID',
  decision_id bigint(20) default null comment '决策ID',
  request_id varchar(128) default '' comment '请求流水或稳定路由键',
  product_id bigint(20) default null comment '产品ID',
  channel varchar(32) default '' comment '渠道',
  decision_time datetime(3) not null comment '决策时间(毫秒)',
  different_flag char(1) default 'N' comment '是否与冠军不同(Y/N)',
  failed_flag char(1) default 'N' comment '影子执行是否失败(Y/N)',
  failure_reason varchar(500) default '' comment '影子失败原因',
  impact_scope text default null comment '失败影响范围(JSON)',
  champion_nodes_json text default null comment '冠军执行节点(JSON)',
  shadow_nodes_json text default null comment '影子执行节点(JSON)',
  result_summary_json text default null comment '差异摘要(JSON)',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (diff_id),
  key idx_risk_shadow_diff_release_time (release_id, decision_time),
  key idx_risk_shadow_diff_group (strategy_version, product_id, channel, decision_time)
) engine=innodb comment = '影子策略逐请求差异记录表';

-- 4. Business test data: exactly 10 deterministic rows per table
-- Rows use the reserved TEST ID range 910000000000000000+; no real customer data.
-- store_employee rows are DISABLE with an invalid placeholder credential.
-- risk_action (10 test rows)
INSERT INTO `risk_action` (`action_id`, `action_request_id`, `alert_id`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `action_type`, `approval_status`, `action_status`, `currency`, `credit_status`, `reconcile_status`, `effect_status`, `del_flag`) VALUES (910000000000007500, 'TEST_ACTION_REQUEST_ID_1', 910000000000007600, 910000000000008000, 910000000000004200, 910000000000001000, 910000000000004500, 'OBSERVE', 'NOT_REQUIRED', 'PENDING', 'MXN', 'SUCCESS', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_action` (`action_id`, `action_request_id`, `alert_id`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `action_type`, `approval_status`, `action_status`, `currency`, `credit_status`, `reconcile_status`, `effect_status`, `del_flag`) VALUES (910000000000007501, 'TEST_ACTION_REQUEST_ID_2', 910000000000007601, 910000000000008001, 910000000000004201, 910000000000001001, 910000000000004501, 'OBSERVE', 'NOT_REQUIRED', 'PENDING', 'MXN', 'SUCCESS', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_action` (`action_id`, `action_request_id`, `alert_id`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `action_type`, `approval_status`, `action_status`, `currency`, `credit_status`, `reconcile_status`, `effect_status`, `del_flag`) VALUES (910000000000007502, 'TEST_ACTION_REQUEST_ID_3', 910000000000007602, 910000000000008002, 910000000000004202, 910000000000001002, 910000000000004502, 'OBSERVE', 'NOT_REQUIRED', 'PENDING', 'MXN', 'SUCCESS', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_action` (`action_id`, `action_request_id`, `alert_id`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `action_type`, `approval_status`, `action_status`, `currency`, `credit_status`, `reconcile_status`, `effect_status`, `del_flag`) VALUES (910000000000007503, 'TEST_ACTION_REQUEST_ID_4', 910000000000007603, 910000000000008003, 910000000000004203, 910000000000001003, 910000000000004503, 'OBSERVE', 'NOT_REQUIRED', 'PENDING', 'MXN', 'SUCCESS', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_action` (`action_id`, `action_request_id`, `alert_id`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `action_type`, `approval_status`, `action_status`, `currency`, `credit_status`, `reconcile_status`, `effect_status`, `del_flag`) VALUES (910000000000007504, 'TEST_ACTION_REQUEST_ID_5', 910000000000007604, 910000000000008004, 910000000000004204, 910000000000001004, 910000000000004504, 'OBSERVE', 'NOT_REQUIRED', 'PENDING', 'MXN', 'SUCCESS', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_action` (`action_id`, `action_request_id`, `alert_id`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `action_type`, `approval_status`, `action_status`, `currency`, `credit_status`, `reconcile_status`, `effect_status`, `del_flag`) VALUES (910000000000007505, 'TEST_ACTION_REQUEST_ID_6', 910000000000007605, 910000000000008005, 910000000000004205, 910000000000001005, 910000000000004505, 'OBSERVE', 'NOT_REQUIRED', 'PENDING', 'MXN', 'SUCCESS', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_action` (`action_id`, `action_request_id`, `alert_id`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `action_type`, `approval_status`, `action_status`, `currency`, `credit_status`, `reconcile_status`, `effect_status`, `del_flag`) VALUES (910000000000007506, 'TEST_ACTION_REQUEST_ID_7', 910000000000007606, 910000000000008006, 910000000000004206, 910000000000001006, 910000000000004506, 'OBSERVE', 'NOT_REQUIRED', 'PENDING', 'MXN', 'SUCCESS', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_action` (`action_id`, `action_request_id`, `alert_id`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `action_type`, `approval_status`, `action_status`, `currency`, `credit_status`, `reconcile_status`, `effect_status`, `del_flag`) VALUES (910000000000007507, 'TEST_ACTION_REQUEST_ID_8', 910000000000007607, 910000000000008007, 910000000000004207, 910000000000001007, 910000000000004507, 'OBSERVE', 'NOT_REQUIRED', 'PENDING', 'MXN', 'SUCCESS', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_action` (`action_id`, `action_request_id`, `alert_id`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `action_type`, `approval_status`, `action_status`, `currency`, `credit_status`, `reconcile_status`, `effect_status`, `del_flag`) VALUES (910000000000007508, 'TEST_ACTION_REQUEST_ID_9', 910000000000007608, 910000000000008008, 910000000000004208, 910000000000001008, 910000000000004508, 'OBSERVE', 'NOT_REQUIRED', 'PENDING', 'MXN', 'SUCCESS', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_action` (`action_id`, `action_request_id`, `alert_id`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `action_type`, `approval_status`, `action_status`, `currency`, `credit_status`, `reconcile_status`, `effect_status`, `del_flag`) VALUES (910000000000007509, 'TEST_ACTION_REQUEST_ID_10', 910000000000007609, 910000000000008009, 910000000000004209, 910000000000001009, 910000000000004509, 'OBSERVE', 'NOT_REQUIRED', 'PENDING', 'MXN', 'SUCCESS', 'PENDING', 'PENDING', '0');

-- risk_alert (10 test rows)
INSERT INTO `risk_alert` (`alert_id`, `alert_no`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `strategy_id`, `strategy_version_id`, `release_id`, `alert_type`, `alert_level`, `previous_status`, `alert_status`, `first_alert_time`, `last_alert_time`, `del_flag`) VALUES (910000000000007600, 'TEST_ALERT_NO_1', 910000000000008000, 910000000000004200, 910000000000001000, 910000000000004500, 910000000000009800, 910000000000010100, 910000000000010000, 'OVERDUE', 'T1_9efe1e5c69b15', 'STANDARD', 'OPEN', '2026-01-01 00:00:00', '2026-01-01 00:00:00', '0');
INSERT INTO `risk_alert` (`alert_id`, `alert_no`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `strategy_id`, `strategy_version_id`, `release_id`, `alert_type`, `alert_level`, `previous_status`, `alert_status`, `first_alert_time`, `last_alert_time`, `del_flag`) VALUES (910000000000007601, 'TEST_ALERT_NO_2', 910000000000008001, 910000000000004201, 910000000000001001, 910000000000004501, 910000000000009801, 910000000000010101, 910000000000010001, 'OVERDUE', 'T2_ae4bb1a243b2a', 'STANDARD', 'OPEN', '2026-01-01 01:00:00', '2026-01-01 01:00:00', '0');
INSERT INTO `risk_alert` (`alert_id`, `alert_no`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `strategy_id`, `strategy_version_id`, `release_id`, `alert_type`, `alert_level`, `previous_status`, `alert_status`, `first_alert_time`, `last_alert_time`, `del_flag`) VALUES (910000000000007602, 'TEST_ALERT_NO_3', 910000000000008002, 910000000000004202, 910000000000001002, 910000000000004502, 910000000000009802, 910000000000010102, 910000000000010002, 'OVERDUE', 'T3_b82c5aa1e9000', 'STANDARD', 'OPEN', '2026-01-01 02:00:00', '2026-01-01 02:00:00', '0');
INSERT INTO `risk_alert` (`alert_id`, `alert_no`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `strategy_id`, `strategy_version_id`, `release_id`, `alert_type`, `alert_level`, `previous_status`, `alert_status`, `first_alert_time`, `last_alert_time`, `del_flag`) VALUES (910000000000007603, 'TEST_ALERT_NO_4', 910000000000008003, 910000000000004203, 910000000000001003, 910000000000004503, 910000000000009803, 910000000000010103, 910000000000010003, 'OVERDUE', 'T4_2824f59078735', 'STANDARD', 'OPEN', '2026-01-01 03:00:00', '2026-01-01 03:00:00', '0');
INSERT INTO `risk_alert` (`alert_id`, `alert_no`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `strategy_id`, `strategy_version_id`, `release_id`, `alert_type`, `alert_level`, `previous_status`, `alert_status`, `first_alert_time`, `last_alert_time`, `del_flag`) VALUES (910000000000007604, 'TEST_ALERT_NO_5', 910000000000008004, 910000000000004204, 910000000000001004, 910000000000004504, 910000000000009804, 910000000000010104, 910000000000010004, 'OVERDUE', 'T5_de06780aac70d', 'STANDARD', 'OPEN', '2026-01-01 04:00:00', '2026-01-01 04:00:00', '0');
INSERT INTO `risk_alert` (`alert_id`, `alert_no`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `strategy_id`, `strategy_version_id`, `release_id`, `alert_type`, `alert_level`, `previous_status`, `alert_status`, `first_alert_time`, `last_alert_time`, `del_flag`) VALUES (910000000000007605, 'TEST_ALERT_NO_6', 910000000000008005, 910000000000004205, 910000000000001005, 910000000000004505, 910000000000009805, 910000000000010105, 910000000000010005, 'OVERDUE', 'T6_90bc0c04bce94', 'STANDARD', 'OPEN', '2026-01-01 05:00:00', '2026-01-01 05:00:00', '0');
INSERT INTO `risk_alert` (`alert_id`, `alert_no`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `strategy_id`, `strategy_version_id`, `release_id`, `alert_type`, `alert_level`, `previous_status`, `alert_status`, `first_alert_time`, `last_alert_time`, `del_flag`) VALUES (910000000000007606, 'TEST_ALERT_NO_7', 910000000000008006, 910000000000004206, 910000000000001006, 910000000000004506, 910000000000009806, 910000000000010106, 910000000000010006, 'OVERDUE', 'T7_b869154026c61', 'STANDARD', 'OPEN', '2026-01-01 06:00:00', '2026-01-01 06:00:00', '0');
INSERT INTO `risk_alert` (`alert_id`, `alert_no`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `strategy_id`, `strategy_version_id`, `release_id`, `alert_type`, `alert_level`, `previous_status`, `alert_status`, `first_alert_time`, `last_alert_time`, `del_flag`) VALUES (910000000000007607, 'TEST_ALERT_NO_8', 910000000000008007, 910000000000004207, 910000000000001007, 910000000000004507, 910000000000009807, 910000000000010107, 910000000000010007, 'OVERDUE', 'T8_aaa245958aa50', 'STANDARD', 'OPEN', '2026-01-01 07:00:00', '2026-01-01 07:00:00', '0');
INSERT INTO `risk_alert` (`alert_id`, `alert_no`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `strategy_id`, `strategy_version_id`, `release_id`, `alert_type`, `alert_level`, `previous_status`, `alert_status`, `first_alert_time`, `last_alert_time`, `del_flag`) VALUES (910000000000007608, 'TEST_ALERT_NO_9', 910000000000008008, 910000000000004208, 910000000000001008, 910000000000004508, 910000000000009808, 910000000000010108, 910000000000010008, 'OVERDUE', 'T9_f4a17fcf690fc', 'STANDARD', 'OPEN', '2026-01-01 08:00:00', '2026-01-01 08:00:00', '0');
INSERT INTO `risk_alert` (`alert_id`, `alert_no`, `decision_id`, `customer_id`, `credit_contract_id`, `loan_contract_id`, `strategy_id`, `strategy_version_id`, `release_id`, `alert_type`, `alert_level`, `previous_status`, `alert_status`, `first_alert_time`, `last_alert_time`, `del_flag`) VALUES (910000000000007609, 'TEST_ALERT_NO_10', 910000000000008009, 910000000000004209, 910000000000001009, 910000000000004509, 910000000000009809, 910000000000010109, 910000000000010009, 'OVERDUE', 'T10_9e26036bbaad', 'STANDARD', 'OPEN', '2026-01-01 09:00:00', '2026-01-01 09:00:00', '0');

-- risk_behavior_view (10 test rows)
INSERT INTO `risk_behavior_view` (`behavior_id`, `customer_id`, `loan_contract_id`, `as_of_time`, `calculated_time`, `current_overdue_flag`, `del_flag`) VALUES (910000000000007700, 910000000000004200, 910000000000004500, '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'N', '0');
INSERT INTO `risk_behavior_view` (`behavior_id`, `customer_id`, `loan_contract_id`, `as_of_time`, `calculated_time`, `current_overdue_flag`, `del_flag`) VALUES (910000000000007701, 910000000000004201, 910000000000004501, '2026-01-01 01:00:00', '2026-01-01 01:00:00', 'N', '0');
INSERT INTO `risk_behavior_view` (`behavior_id`, `customer_id`, `loan_contract_id`, `as_of_time`, `calculated_time`, `current_overdue_flag`, `del_flag`) VALUES (910000000000007702, 910000000000004202, 910000000000004502, '2026-01-01 02:00:00', '2026-01-01 02:00:00', 'N', '0');
INSERT INTO `risk_behavior_view` (`behavior_id`, `customer_id`, `loan_contract_id`, `as_of_time`, `calculated_time`, `current_overdue_flag`, `del_flag`) VALUES (910000000000007703, 910000000000004203, 910000000000004503, '2026-01-01 03:00:00', '2026-01-01 03:00:00', 'N', '0');
INSERT INTO `risk_behavior_view` (`behavior_id`, `customer_id`, `loan_contract_id`, `as_of_time`, `calculated_time`, `current_overdue_flag`, `del_flag`) VALUES (910000000000007704, 910000000000004204, 910000000000004504, '2026-01-01 04:00:00', '2026-01-01 04:00:00', 'N', '0');
INSERT INTO `risk_behavior_view` (`behavior_id`, `customer_id`, `loan_contract_id`, `as_of_time`, `calculated_time`, `current_overdue_flag`, `del_flag`) VALUES (910000000000007705, 910000000000004205, 910000000000004505, '2026-01-01 05:00:00', '2026-01-01 05:00:00', 'N', '0');
INSERT INTO `risk_behavior_view` (`behavior_id`, `customer_id`, `loan_contract_id`, `as_of_time`, `calculated_time`, `current_overdue_flag`, `del_flag`) VALUES (910000000000007706, 910000000000004206, 910000000000004506, '2026-01-01 06:00:00', '2026-01-01 06:00:00', 'N', '0');
INSERT INTO `risk_behavior_view` (`behavior_id`, `customer_id`, `loan_contract_id`, `as_of_time`, `calculated_time`, `current_overdue_flag`, `del_flag`) VALUES (910000000000007707, 910000000000004207, 910000000000004507, '2026-01-01 07:00:00', '2026-01-01 07:00:00', 'N', '0');
INSERT INTO `risk_behavior_view` (`behavior_id`, `customer_id`, `loan_contract_id`, `as_of_time`, `calculated_time`, `current_overdue_flag`, `del_flag`) VALUES (910000000000007708, 910000000000004208, 910000000000004508, '2026-01-01 08:00:00', '2026-01-01 08:00:00', 'N', '0');
INSERT INTO `risk_behavior_view` (`behavior_id`, `customer_id`, `loan_contract_id`, `as_of_time`, `calculated_time`, `current_overdue_flag`, `del_flag`) VALUES (910000000000007709, 910000000000004209, 910000000000004509, '2026-01-01 09:00:00', '2026-01-01 09:00:00', 'N', '0');

-- risk_collection_outcome (10 test rows)
INSERT INTO `risk_collection_outcome` (`outcome_id`, `event_id`, `alert_id`, `action_id`, `sample_id`, `customer_id`, `loan_contract_id`, `channel`, `collection_type`, `collection_result`, `occurred_time`, `del_flag`) VALUES (910000000000007800, 'TEST_EVENT_ID_1', 910000000000007600, 910000000000009400, 910000000000009600, 910000000000004200, 910000000000004500, 'SPEI', 'STANDARD', 'TEST_COLLECTION_RESULT_1', '2026-01-01 00:00:00', '0');
INSERT INTO `risk_collection_outcome` (`outcome_id`, `event_id`, `alert_id`, `action_id`, `sample_id`, `customer_id`, `loan_contract_id`, `channel`, `collection_type`, `collection_result`, `occurred_time`, `del_flag`) VALUES (910000000000007801, 'TEST_EVENT_ID_2', 910000000000007601, 910000000000009401, 910000000000009601, 910000000000004201, 910000000000004501, 'SPEI', 'STANDARD', 'TEST_COLLECTION_RESULT_2', '2026-01-01 00:00:01', '0');
INSERT INTO `risk_collection_outcome` (`outcome_id`, `event_id`, `alert_id`, `action_id`, `sample_id`, `customer_id`, `loan_contract_id`, `channel`, `collection_type`, `collection_result`, `occurred_time`, `del_flag`) VALUES (910000000000007802, 'TEST_EVENT_ID_3', 910000000000007602, 910000000000009402, 910000000000009602, 910000000000004202, 910000000000004502, 'SPEI', 'STANDARD', 'TEST_COLLECTION_RESULT_3', '2026-01-01 00:00:02', '0');
INSERT INTO `risk_collection_outcome` (`outcome_id`, `event_id`, `alert_id`, `action_id`, `sample_id`, `customer_id`, `loan_contract_id`, `channel`, `collection_type`, `collection_result`, `occurred_time`, `del_flag`) VALUES (910000000000007803, 'TEST_EVENT_ID_4', 910000000000007603, 910000000000009403, 910000000000009603, 910000000000004203, 910000000000004503, 'SPEI', 'STANDARD', 'TEST_COLLECTION_RESULT_4', '2026-01-01 00:00:03', '0');
INSERT INTO `risk_collection_outcome` (`outcome_id`, `event_id`, `alert_id`, `action_id`, `sample_id`, `customer_id`, `loan_contract_id`, `channel`, `collection_type`, `collection_result`, `occurred_time`, `del_flag`) VALUES (910000000000007804, 'TEST_EVENT_ID_5', 910000000000007604, 910000000000009404, 910000000000009604, 910000000000004204, 910000000000004504, 'SPEI', 'STANDARD', 'TEST_COLLECTION_RESULT_5', '2026-01-01 00:00:04', '0');
INSERT INTO `risk_collection_outcome` (`outcome_id`, `event_id`, `alert_id`, `action_id`, `sample_id`, `customer_id`, `loan_contract_id`, `channel`, `collection_type`, `collection_result`, `occurred_time`, `del_flag`) VALUES (910000000000007805, 'TEST_EVENT_ID_6', 910000000000007605, 910000000000009405, 910000000000009605, 910000000000004205, 910000000000004505, 'SPEI', 'STANDARD', 'TEST_COLLECTION_RESULT_6', '2026-01-01 00:00:05', '0');
INSERT INTO `risk_collection_outcome` (`outcome_id`, `event_id`, `alert_id`, `action_id`, `sample_id`, `customer_id`, `loan_contract_id`, `channel`, `collection_type`, `collection_result`, `occurred_time`, `del_flag`) VALUES (910000000000007806, 'TEST_EVENT_ID_7', 910000000000007606, 910000000000009406, 910000000000009606, 910000000000004206, 910000000000004506, 'SPEI', 'STANDARD', 'TEST_COLLECTION_RESULT_7', '2026-01-01 00:00:06', '0');
INSERT INTO `risk_collection_outcome` (`outcome_id`, `event_id`, `alert_id`, `action_id`, `sample_id`, `customer_id`, `loan_contract_id`, `channel`, `collection_type`, `collection_result`, `occurred_time`, `del_flag`) VALUES (910000000000007807, 'TEST_EVENT_ID_8', 910000000000007607, 910000000000009407, 910000000000009607, 910000000000004207, 910000000000004507, 'SPEI', 'STANDARD', 'TEST_COLLECTION_RESULT_8', '2026-01-01 00:00:07', '0');
INSERT INTO `risk_collection_outcome` (`outcome_id`, `event_id`, `alert_id`, `action_id`, `sample_id`, `customer_id`, `loan_contract_id`, `channel`, `collection_type`, `collection_result`, `occurred_time`, `del_flag`) VALUES (910000000000007808, 'TEST_EVENT_ID_9', 910000000000007608, 910000000000009408, 910000000000009608, 910000000000004208, 910000000000004508, 'SPEI', 'STANDARD', 'TEST_COLLECTION_RESULT_9', '2026-01-01 00:00:08', '0');
INSERT INTO `risk_collection_outcome` (`outcome_id`, `event_id`, `alert_id`, `action_id`, `sample_id`, `customer_id`, `loan_contract_id`, `channel`, `collection_type`, `collection_result`, `occurred_time`, `del_flag`) VALUES (910000000000007809, 'TEST_EVENT_ID_10', 910000000000007609, 910000000000009409, 910000000000009609, 910000000000004209, 910000000000004509, 'SPEI', 'STANDARD', 'TEST_COLLECTION_RESULT_10', '2026-01-01 00:00:09', '0');

-- risk_datasource_log (10 test rows)
INSERT INTO `risk_datasource_log` (`log_id`, `decision_id`, `feature_id`, `datasource_code`, `provider_code`, `datasource_request_id`, `auth_status`, `called_flag`, `request_hash`, `response_status`, `currency`, `del_flag`) VALUES (910000000000007900, 910000000000008000, 910000000000008200, 'TEST_DATASOURCE_CODE_1', 'TEST_PROVIDER_CODE_1', 'TEST_DATASOURCE_REQUEST_ID_1', 'AUTHORIZED', 'N', '6b93d3f4de71b39ce2294dd74e958d94b49bb862c845cf5c7d438bf88df03520', 'NOT_CALLED', 'MXN', '0');
INSERT INTO `risk_datasource_log` (`log_id`, `decision_id`, `feature_id`, `datasource_code`, `provider_code`, `datasource_request_id`, `auth_status`, `called_flag`, `request_hash`, `response_status`, `currency`, `del_flag`) VALUES (910000000000007901, 910000000000008001, 910000000000008201, 'TEST_DATASOURCE_CODE_2', 'TEST_PROVIDER_CODE_2', 'TEST_DATASOURCE_REQUEST_ID_2', 'AUTHORIZED', 'N', '94027b9011b1d95431be25a3f1dcf757d842b4ade4a5a2856f03f39f965acd8b', 'NOT_CALLED', 'MXN', '0');
INSERT INTO `risk_datasource_log` (`log_id`, `decision_id`, `feature_id`, `datasource_code`, `provider_code`, `datasource_request_id`, `auth_status`, `called_flag`, `request_hash`, `response_status`, `currency`, `del_flag`) VALUES (910000000000007902, 910000000000008002, 910000000000008202, 'TEST_DATASOURCE_CODE_3', 'TEST_PROVIDER_CODE_3', 'TEST_DATASOURCE_REQUEST_ID_3', 'AUTHORIZED', 'N', '1be88a8ee0a5f509c1b503a9475b7fdf9bf3201d70447971154c588c96b31c0b', 'NOT_CALLED', 'MXN', '0');
INSERT INTO `risk_datasource_log` (`log_id`, `decision_id`, `feature_id`, `datasource_code`, `provider_code`, `datasource_request_id`, `auth_status`, `called_flag`, `request_hash`, `response_status`, `currency`, `del_flag`) VALUES (910000000000007903, 910000000000008003, 910000000000008203, 'TEST_DATASOURCE_CODE_4', 'TEST_PROVIDER_CODE_4', 'TEST_DATASOURCE_REQUEST_ID_4', 'AUTHORIZED', 'N', 'e19ec8eff1d0f4ae6ee0cf541cdb4b31e3f946a89a362c303b2caf7c55d2830f', 'NOT_CALLED', 'MXN', '0');
INSERT INTO `risk_datasource_log` (`log_id`, `decision_id`, `feature_id`, `datasource_code`, `provider_code`, `datasource_request_id`, `auth_status`, `called_flag`, `request_hash`, `response_status`, `currency`, `del_flag`) VALUES (910000000000007904, 910000000000008004, 910000000000008204, 'TEST_DATASOURCE_CODE_5', 'TEST_PROVIDER_CODE_5', 'TEST_DATASOURCE_REQUEST_ID_5', 'AUTHORIZED', 'N', '32382371912930b3af27467aaf14753e352bfcd5087e795124d98a9383475595', 'NOT_CALLED', 'MXN', '0');
INSERT INTO `risk_datasource_log` (`log_id`, `decision_id`, `feature_id`, `datasource_code`, `provider_code`, `datasource_request_id`, `auth_status`, `called_flag`, `request_hash`, `response_status`, `currency`, `del_flag`) VALUES (910000000000007905, 910000000000008005, 910000000000008205, 'TEST_DATASOURCE_CODE_6', 'TEST_PROVIDER_CODE_6', 'TEST_DATASOURCE_REQUEST_ID_6', 'AUTHORIZED', 'N', '8672e61477e5842a165f116e733a507012a567642a3b079623d008bb63a248a9', 'NOT_CALLED', 'MXN', '0');
INSERT INTO `risk_datasource_log` (`log_id`, `decision_id`, `feature_id`, `datasource_code`, `provider_code`, `datasource_request_id`, `auth_status`, `called_flag`, `request_hash`, `response_status`, `currency`, `del_flag`) VALUES (910000000000007906, 910000000000008006, 910000000000008206, 'TEST_DATASOURCE_CODE_7', 'TEST_PROVIDER_CODE_7', 'TEST_DATASOURCE_REQUEST_ID_7', 'AUTHORIZED', 'N', '17389a31c3fac156c18b6fdbb5cf87c285fdf195bc36420adfdc0fd05c2b76fb', 'NOT_CALLED', 'MXN', '0');
INSERT INTO `risk_datasource_log` (`log_id`, `decision_id`, `feature_id`, `datasource_code`, `provider_code`, `datasource_request_id`, `auth_status`, `called_flag`, `request_hash`, `response_status`, `currency`, `del_flag`) VALUES (910000000000007907, 910000000000008007, 910000000000008207, 'TEST_DATASOURCE_CODE_8', 'TEST_PROVIDER_CODE_8', 'TEST_DATASOURCE_REQUEST_ID_8', 'AUTHORIZED', 'N', '041bc30221f5bb964adf798fb662feb2ac8a6701f632606c13fcbfb591648ddf', 'NOT_CALLED', 'MXN', '0');
INSERT INTO `risk_datasource_log` (`log_id`, `decision_id`, `feature_id`, `datasource_code`, `provider_code`, `datasource_request_id`, `auth_status`, `called_flag`, `request_hash`, `response_status`, `currency`, `del_flag`) VALUES (910000000000007908, 910000000000008008, 910000000000008208, 'TEST_DATASOURCE_CODE_9', 'TEST_PROVIDER_CODE_9', 'TEST_DATASOURCE_REQUEST_ID_9', 'AUTHORIZED', 'N', 'f46997016b3dfbc2504e725b9bd2a47532b6bad088741400a70c07d7802ce179', 'NOT_CALLED', 'MXN', '0');
INSERT INTO `risk_datasource_log` (`log_id`, `decision_id`, `feature_id`, `datasource_code`, `provider_code`, `datasource_request_id`, `auth_status`, `called_flag`, `request_hash`, `response_status`, `currency`, `del_flag`) VALUES (910000000000007909, 910000000000008009, 910000000000008209, 'TEST_DATASOURCE_CODE_10', 'TEST_PROVIDER_CODE_10', 'TEST_DATASOURCE_REQUEST_ID_10', 'AUTHORIZED', 'N', '434452506f9df990bd5e2db7e9df56626be0ff31e776b81017e51f54dba6cc26', 'NOT_CALLED', 'MXN', '0');

-- risk_decision (10 test rows)
INSERT INTO `risk_decision` (`decision_id`, `scene_code`, `request_id`, `original_decision_id`, `biz_type`, `customer_id`, `product_id`, `channel`, `process_status`, `final_flag`, `currency`, `strategy_id`, `release_id`, `variable_set_id`, `request_hash`, `archive_status`, `del_flag`) VALUES (910000000000008000, 'TEST_SCENE_CODE_1', 'TEST_REQUEST_ID_1', 910000000000008000, 'CREDIT', 910000000000004200, 910000000000004000, 'SPEI', 'PENDING', 'N', 'MXN', 910000000000009800, 910000000000010000, 910000000000010500, 'e25e261eb9b066501ebfdd29ba500393da5dba0cd8b1b644280afe315ebf7691', 'ONLINE', '0');
INSERT INTO `risk_decision` (`decision_id`, `scene_code`, `request_id`, `original_decision_id`, `biz_type`, `customer_id`, `product_id`, `channel`, `process_status`, `final_flag`, `currency`, `strategy_id`, `release_id`, `variable_set_id`, `request_hash`, `archive_status`, `del_flag`) VALUES (910000000000008001, 'TEST_SCENE_CODE_2', 'TEST_REQUEST_ID_2', 910000000000008001, 'CREDIT', 910000000000004201, 910000000000004001, 'SPEI', 'PENDING', 'N', 'MXN', 910000000000009801, 910000000000010001, 910000000000010501, '3eb3cee9970b2236681a320aebcc63dd206b954492129501cb141a45db153472', 'ONLINE', '0');
INSERT INTO `risk_decision` (`decision_id`, `scene_code`, `request_id`, `original_decision_id`, `biz_type`, `customer_id`, `product_id`, `channel`, `process_status`, `final_flag`, `currency`, `strategy_id`, `release_id`, `variable_set_id`, `request_hash`, `archive_status`, `del_flag`) VALUES (910000000000008002, 'TEST_SCENE_CODE_3', 'TEST_REQUEST_ID_3', 910000000000008002, 'CREDIT', 910000000000004202, 910000000000004002, 'SPEI', 'PENDING', 'N', 'MXN', 910000000000009802, 910000000000010002, 910000000000010502, 'bad08de0c4a7537af6c9ebcd1ecaeb3e9f1fd4a0291e3677e240e061509ae62b', 'ONLINE', '0');
INSERT INTO `risk_decision` (`decision_id`, `scene_code`, `request_id`, `original_decision_id`, `biz_type`, `customer_id`, `product_id`, `channel`, `process_status`, `final_flag`, `currency`, `strategy_id`, `release_id`, `variable_set_id`, `request_hash`, `archive_status`, `del_flag`) VALUES (910000000000008003, 'TEST_SCENE_CODE_4', 'TEST_REQUEST_ID_4', 910000000000008003, 'CREDIT', 910000000000004203, 910000000000004003, 'SPEI', 'PENDING', 'N', 'MXN', 910000000000009803, 910000000000010003, 910000000000010503, '445b36f015e61710c823dbd5ba7577d418d5b2e9a418d1238102444934cb8745', 'ONLINE', '0');
INSERT INTO `risk_decision` (`decision_id`, `scene_code`, `request_id`, `original_decision_id`, `biz_type`, `customer_id`, `product_id`, `channel`, `process_status`, `final_flag`, `currency`, `strategy_id`, `release_id`, `variable_set_id`, `request_hash`, `archive_status`, `del_flag`) VALUES (910000000000008004, 'TEST_SCENE_CODE_5', 'TEST_REQUEST_ID_5', 910000000000008004, 'CREDIT', 910000000000004204, 910000000000004004, 'SPEI', 'PENDING', 'N', 'MXN', 910000000000009804, 910000000000010004, 910000000000010504, 'd1f7e91b8e61acab298cbdd23aae5fde7af998e5b74ed60b2a304416845c43ce', 'ONLINE', '0');
INSERT INTO `risk_decision` (`decision_id`, `scene_code`, `request_id`, `original_decision_id`, `biz_type`, `customer_id`, `product_id`, `channel`, `process_status`, `final_flag`, `currency`, `strategy_id`, `release_id`, `variable_set_id`, `request_hash`, `archive_status`, `del_flag`) VALUES (910000000000008005, 'TEST_SCENE_CODE_6', 'TEST_REQUEST_ID_6', 910000000000008005, 'CREDIT', 910000000000004205, 910000000000004005, 'SPEI', 'PENDING', 'N', 'MXN', 910000000000009805, 910000000000010005, 910000000000010505, '533d923042f97685cdf8e0dd06117e8f4760ba9e9305f34be912e5ce2e120f4d', 'ONLINE', '0');
INSERT INTO `risk_decision` (`decision_id`, `scene_code`, `request_id`, `original_decision_id`, `biz_type`, `customer_id`, `product_id`, `channel`, `process_status`, `final_flag`, `currency`, `strategy_id`, `release_id`, `variable_set_id`, `request_hash`, `archive_status`, `del_flag`) VALUES (910000000000008006, 'TEST_SCENE_CODE_7', 'TEST_REQUEST_ID_7', 910000000000008006, 'CREDIT', 910000000000004206, 910000000000004006, 'SPEI', 'PENDING', 'N', 'MXN', 910000000000009806, 910000000000010006, 910000000000010506, '59050c2a8e4fc9b5628dfaf2583a010751acd07a725c15db290a1ffded4cd416', 'ONLINE', '0');
INSERT INTO `risk_decision` (`decision_id`, `scene_code`, `request_id`, `original_decision_id`, `biz_type`, `customer_id`, `product_id`, `channel`, `process_status`, `final_flag`, `currency`, `strategy_id`, `release_id`, `variable_set_id`, `request_hash`, `archive_status`, `del_flag`) VALUES (910000000000008007, 'TEST_SCENE_CODE_8', 'TEST_REQUEST_ID_8', 910000000000008007, 'CREDIT', 910000000000004207, 910000000000004007, 'SPEI', 'PENDING', 'N', 'MXN', 910000000000009807, 910000000000010007, 910000000000010507, '0f10b285c18ba3907f8bc7943f66366f82978871ff6af56f54add6bffa1411db', 'ONLINE', '0');
INSERT INTO `risk_decision` (`decision_id`, `scene_code`, `request_id`, `original_decision_id`, `biz_type`, `customer_id`, `product_id`, `channel`, `process_status`, `final_flag`, `currency`, `strategy_id`, `release_id`, `variable_set_id`, `request_hash`, `archive_status`, `del_flag`) VALUES (910000000000008008, 'TEST_SCENE_CODE_9', 'TEST_REQUEST_ID_9', 910000000000008008, 'CREDIT', 910000000000004208, 910000000000004008, 'SPEI', 'PENDING', 'N', 'MXN', 910000000000009808, 910000000000010008, 910000000000010508, '80bf42b70e829e253ea686c967eb16d240c1dcd3aa3097eb9da4b099033f7045', 'ONLINE', '0');
INSERT INTO `risk_decision` (`decision_id`, `scene_code`, `request_id`, `original_decision_id`, `biz_type`, `customer_id`, `product_id`, `channel`, `process_status`, `final_flag`, `currency`, `strategy_id`, `release_id`, `variable_set_id`, `request_hash`, `archive_status`, `del_flag`) VALUES (910000000000008009, 'TEST_SCENE_CODE_10', 'TEST_REQUEST_ID_10', 910000000000008009, 'CREDIT', 910000000000004209, 910000000000004009, 'SPEI', 'PENDING', 'N', 'MXN', 910000000000009809, 910000000000010009, 910000000000010509, 'd3e98de2cda281bf3e199eca71167fd7ad20c684048a098b0dbe91c7993f0db6', 'ONLINE', '0');

-- risk_decision_archive (10 test rows)
INSERT INTO `risk_decision_archive` (`decision_id`, `scene_code`, `request_id`, `archive_month`, `original_decision_time`, `archive_payload`, `payload_hash`, `encryption_flag`, `archive_time`, `retention_until`, `del_flag`) VALUES (910000000000008100, 'TEST_SCENE_CODE_1', 'TEST_REQUEST_ID_1', '2026-01', '2026-01-01 00:00:00', '{}', 'a0c316a2e5d726ef100be4c5922ea1dbb22d8585a420bd61b784d183c3e68cba', 'Y', '2026-01-01 00:00:00', '2026-01-08 00:00:00', '0');
INSERT INTO `risk_decision_archive` (`decision_id`, `scene_code`, `request_id`, `archive_month`, `original_decision_time`, `archive_payload`, `payload_hash`, `encryption_flag`, `archive_time`, `retention_until`, `del_flag`) VALUES (910000000000008101, 'TEST_SCENE_CODE_2', 'TEST_REQUEST_ID_2', '2026-01', '2026-01-01 01:00:00', '{}', '6675fcb964513e556a982d16bf3522f5df5124640399a014dcdf85013c6dfb71', 'Y', '2026-01-01 01:00:00', '2026-01-08 00:00:01', '0');
INSERT INTO `risk_decision_archive` (`decision_id`, `scene_code`, `request_id`, `archive_month`, `original_decision_time`, `archive_payload`, `payload_hash`, `encryption_flag`, `archive_time`, `retention_until`, `del_flag`) VALUES (910000000000008102, 'TEST_SCENE_CODE_3', 'TEST_REQUEST_ID_3', '2026-01', '2026-01-01 02:00:00', '{}', 'ae377a52b6c52cb545e7eed074a9fc9593bbab5c7840a7803822940cdf841f4a', 'Y', '2026-01-01 02:00:00', '2026-01-08 00:00:02', '0');
INSERT INTO `risk_decision_archive` (`decision_id`, `scene_code`, `request_id`, `archive_month`, `original_decision_time`, `archive_payload`, `payload_hash`, `encryption_flag`, `archive_time`, `retention_until`, `del_flag`) VALUES (910000000000008103, 'TEST_SCENE_CODE_4', 'TEST_REQUEST_ID_4', '2026-01', '2026-01-01 03:00:00', '{}', 'f7e2100fa02384d6c2d1d7419a0f8ad138d25e5e758dd9b092d45344ccf9c4c3', 'Y', '2026-01-01 03:00:00', '2026-01-08 00:00:03', '0');
INSERT INTO `risk_decision_archive` (`decision_id`, `scene_code`, `request_id`, `archive_month`, `original_decision_time`, `archive_payload`, `payload_hash`, `encryption_flag`, `archive_time`, `retention_until`, `del_flag`) VALUES (910000000000008104, 'TEST_SCENE_CODE_5', 'TEST_REQUEST_ID_5', '2026-01', '2026-01-01 04:00:00', '{}', 'b50430d99d9a89abd9cb678abb99cef1ac96584e7043339b0ac0647fdd6d892c', 'Y', '2026-01-01 04:00:00', '2026-01-08 00:00:04', '0');
INSERT INTO `risk_decision_archive` (`decision_id`, `scene_code`, `request_id`, `archive_month`, `original_decision_time`, `archive_payload`, `payload_hash`, `encryption_flag`, `archive_time`, `retention_until`, `del_flag`) VALUES (910000000000008105, 'TEST_SCENE_CODE_6', 'TEST_REQUEST_ID_6', '2026-01', '2026-01-01 05:00:00', '{}', '1e18a8be0b2489640478315c402e0cc0d56032ef5102c69b1d5f139f6c479000', 'Y', '2026-01-01 05:00:00', '2026-01-08 00:00:05', '0');
INSERT INTO `risk_decision_archive` (`decision_id`, `scene_code`, `request_id`, `archive_month`, `original_decision_time`, `archive_payload`, `payload_hash`, `encryption_flag`, `archive_time`, `retention_until`, `del_flag`) VALUES (910000000000008106, 'TEST_SCENE_CODE_7', 'TEST_REQUEST_ID_7', '2026-01', '2026-01-01 06:00:00', '{}', '4923f4f28e581068ff62becec945a41781fe6e08553c72b423e35cfab18fa5fb', 'Y', '2026-01-01 06:00:00', '2026-01-08 00:00:06', '0');
INSERT INTO `risk_decision_archive` (`decision_id`, `scene_code`, `request_id`, `archive_month`, `original_decision_time`, `archive_payload`, `payload_hash`, `encryption_flag`, `archive_time`, `retention_until`, `del_flag`) VALUES (910000000000008107, 'TEST_SCENE_CODE_8', 'TEST_REQUEST_ID_8', '2026-01', '2026-01-01 07:00:00', '{}', '4b6d2206e57276e3eb09b737cc57c989e678bd3f37f5b2d4431cc78844599ae6', 'Y', '2026-01-01 07:00:00', '2026-01-08 00:00:07', '0');
INSERT INTO `risk_decision_archive` (`decision_id`, `scene_code`, `request_id`, `archive_month`, `original_decision_time`, `archive_payload`, `payload_hash`, `encryption_flag`, `archive_time`, `retention_until`, `del_flag`) VALUES (910000000000008108, 'TEST_SCENE_CODE_9', 'TEST_REQUEST_ID_9', '2026-01', '2026-01-01 08:00:00', '{}', 'f81553cba0125d32002dc57346987e1869ab96d61af52e4470c67ac523ea4294', 'Y', '2026-01-01 08:00:00', '2026-01-08 00:00:08', '0');
INSERT INTO `risk_decision_archive` (`decision_id`, `scene_code`, `request_id`, `archive_month`, `original_decision_time`, `archive_payload`, `payload_hash`, `encryption_flag`, `archive_time`, `retention_until`, `del_flag`) VALUES (910000000000008109, 'TEST_SCENE_CODE_10', 'TEST_REQUEST_ID_10', '2026-01', '2026-01-01 09:00:00', '{}', '61f15d57a997b2038ddf460b90d895156c7e8b3ad60bd20de40674c783eb9554', 'Y', '2026-01-01 09:00:00', '2026-01-08 00:00:09', '0');

-- risk_decision_feature (10 test rows)
INSERT INTO `risk_decision_feature` (`feature_id`, `decision_id`, `attempt_no`, `variable_id`, `variable_code`, `variable_version`, `variable_set_id`, `data_type`, `source_type`, `quality_status`, `required_flag`, `encryption_flag`, `del_flag`) VALUES (910000000000008200, 910000000000008000, 1, 910000000000010200, 'TEST_VARIABLE_CODE_1', 'TEST_VARIABLE_VERSION_1', 910000000000010500, 'STRING', 'CONTEXT', 'NORMAL', 'N', 'N', '0');
INSERT INTO `risk_decision_feature` (`feature_id`, `decision_id`, `attempt_no`, `variable_id`, `variable_code`, `variable_version`, `variable_set_id`, `data_type`, `source_type`, `quality_status`, `required_flag`, `encryption_flag`, `del_flag`) VALUES (910000000000008201, 910000000000008001, 2, 910000000000010201, 'TEST_VARIABLE_CODE_2', 'TEST_VARIABLE_VERSION_2', 910000000000010501, 'STRING', 'CONTEXT', 'NORMAL', 'N', 'N', '0');
INSERT INTO `risk_decision_feature` (`feature_id`, `decision_id`, `attempt_no`, `variable_id`, `variable_code`, `variable_version`, `variable_set_id`, `data_type`, `source_type`, `quality_status`, `required_flag`, `encryption_flag`, `del_flag`) VALUES (910000000000008202, 910000000000008002, 3, 910000000000010202, 'TEST_VARIABLE_CODE_3', 'TEST_VARIABLE_VERSION_3', 910000000000010502, 'STRING', 'CONTEXT', 'NORMAL', 'N', 'N', '0');
INSERT INTO `risk_decision_feature` (`feature_id`, `decision_id`, `attempt_no`, `variable_id`, `variable_code`, `variable_version`, `variable_set_id`, `data_type`, `source_type`, `quality_status`, `required_flag`, `encryption_flag`, `del_flag`) VALUES (910000000000008203, 910000000000008003, 4, 910000000000010203, 'TEST_VARIABLE_CODE_4', 'TEST_VARIABLE_VERSION_4', 910000000000010503, 'STRING', 'CONTEXT', 'NORMAL', 'N', 'N', '0');
INSERT INTO `risk_decision_feature` (`feature_id`, `decision_id`, `attempt_no`, `variable_id`, `variable_code`, `variable_version`, `variable_set_id`, `data_type`, `source_type`, `quality_status`, `required_flag`, `encryption_flag`, `del_flag`) VALUES (910000000000008204, 910000000000008004, 5, 910000000000010204, 'TEST_VARIABLE_CODE_5', 'TEST_VARIABLE_VERSION_5', 910000000000010504, 'STRING', 'CONTEXT', 'NORMAL', 'N', 'N', '0');
INSERT INTO `risk_decision_feature` (`feature_id`, `decision_id`, `attempt_no`, `variable_id`, `variable_code`, `variable_version`, `variable_set_id`, `data_type`, `source_type`, `quality_status`, `required_flag`, `encryption_flag`, `del_flag`) VALUES (910000000000008205, 910000000000008005, 6, 910000000000010205, 'TEST_VARIABLE_CODE_6', 'TEST_VARIABLE_VERSION_6', 910000000000010505, 'STRING', 'CONTEXT', 'NORMAL', 'N', 'N', '0');
INSERT INTO `risk_decision_feature` (`feature_id`, `decision_id`, `attempt_no`, `variable_id`, `variable_code`, `variable_version`, `variable_set_id`, `data_type`, `source_type`, `quality_status`, `required_flag`, `encryption_flag`, `del_flag`) VALUES (910000000000008206, 910000000000008006, 7, 910000000000010206, 'TEST_VARIABLE_CODE_7', 'TEST_VARIABLE_VERSION_7', 910000000000010506, 'STRING', 'CONTEXT', 'NORMAL', 'N', 'N', '0');
INSERT INTO `risk_decision_feature` (`feature_id`, `decision_id`, `attempt_no`, `variable_id`, `variable_code`, `variable_version`, `variable_set_id`, `data_type`, `source_type`, `quality_status`, `required_flag`, `encryption_flag`, `del_flag`) VALUES (910000000000008207, 910000000000008007, 8, 910000000000010207, 'TEST_VARIABLE_CODE_8', 'TEST_VARIABLE_VERSION_8', 910000000000010507, 'STRING', 'CONTEXT', 'NORMAL', 'N', 'N', '0');
INSERT INTO `risk_decision_feature` (`feature_id`, `decision_id`, `attempt_no`, `variable_id`, `variable_code`, `variable_version`, `variable_set_id`, `data_type`, `source_type`, `quality_status`, `required_flag`, `encryption_flag`, `del_flag`) VALUES (910000000000008208, 910000000000008008, 9, 910000000000010208, 'TEST_VARIABLE_CODE_9', 'TEST_VARIABLE_VERSION_9', 910000000000010508, 'STRING', 'CONTEXT', 'NORMAL', 'N', 'N', '0');
INSERT INTO `risk_decision_feature` (`feature_id`, `decision_id`, `attempt_no`, `variable_id`, `variable_code`, `variable_version`, `variable_set_id`, `data_type`, `source_type`, `quality_status`, `required_flag`, `encryption_flag`, `del_flag`) VALUES (910000000000008209, 910000000000008009, 10, 910000000000010209, 'TEST_VARIABLE_CODE_10', 'TEST_VARIABLE_VERSION_10', 910000000000010509, 'STRING', 'CONTEXT', 'NORMAL', 'N', 'N', '0');

-- risk_decision_model (10 test rows)
INSERT INTO `risk_decision_model` (`decision_model_id`, `decision_id`, `node_record_id`, `attempt_no`, `call_seq`, `model_id`, `model_version_id`, `model_code`, `model_version`, `artifact_uri`, `artifact_hash`, `engine_version`, `encryption_flag`, `model_status`, `del_flag`) VALUES (910000000000008300, 910000000000008000, 910000000000008400, 1, 1, 910000000000009000, 910000000000009200, 'TEST_MODEL_CODE_1', 'TEST_MODEL_VERSION_1', 'TEST_ARTIFACT_URI_1', 'f6df41c98c02551c842294ddeddbf51fe6533888593bc2953b3737fa8a3a5a0c', 'TEST_ENGINE_VERSION_1', 'N', 'PENDING', '0');
INSERT INTO `risk_decision_model` (`decision_model_id`, `decision_id`, `node_record_id`, `attempt_no`, `call_seq`, `model_id`, `model_version_id`, `model_code`, `model_version`, `artifact_uri`, `artifact_hash`, `engine_version`, `encryption_flag`, `model_status`, `del_flag`) VALUES (910000000000008301, 910000000000008001, 910000000000008401, 2, 2, 910000000000009001, 910000000000009201, 'TEST_MODEL_CODE_2', 'TEST_MODEL_VERSION_2', 'TEST_ARTIFACT_URI_2', 'eb13e60fa19e4d9a6017a72f9e9e694c754b610979e6826ae74aaa49b19833b0', 'TEST_ENGINE_VERSION_2', 'N', 'PENDING', '0');
INSERT INTO `risk_decision_model` (`decision_model_id`, `decision_id`, `node_record_id`, `attempt_no`, `call_seq`, `model_id`, `model_version_id`, `model_code`, `model_version`, `artifact_uri`, `artifact_hash`, `engine_version`, `encryption_flag`, `model_status`, `del_flag`) VALUES (910000000000008302, 910000000000008002, 910000000000008402, 3, 3, 910000000000009002, 910000000000009202, 'TEST_MODEL_CODE_3', 'TEST_MODEL_VERSION_3', 'TEST_ARTIFACT_URI_3', 'c2c4a4303c96641470cffbe5fb9dc768f45e3e42e894e183ea34c922ee63aec1', 'TEST_ENGINE_VERSION_3', 'N', 'PENDING', '0');
INSERT INTO `risk_decision_model` (`decision_model_id`, `decision_id`, `node_record_id`, `attempt_no`, `call_seq`, `model_id`, `model_version_id`, `model_code`, `model_version`, `artifact_uri`, `artifact_hash`, `engine_version`, `encryption_flag`, `model_status`, `del_flag`) VALUES (910000000000008303, 910000000000008003, 910000000000008403, 4, 4, 910000000000009003, 910000000000009203, 'TEST_MODEL_CODE_4', 'TEST_MODEL_VERSION_4', 'TEST_ARTIFACT_URI_4', '9f5ca9d5abbadb0b815ed730c0dc7d60e4005fc74de7fdba006179fe2df7a86d', 'TEST_ENGINE_VERSION_4', 'N', 'PENDING', '0');
INSERT INTO `risk_decision_model` (`decision_model_id`, `decision_id`, `node_record_id`, `attempt_no`, `call_seq`, `model_id`, `model_version_id`, `model_code`, `model_version`, `artifact_uri`, `artifact_hash`, `engine_version`, `encryption_flag`, `model_status`, `del_flag`) VALUES (910000000000008304, 910000000000008004, 910000000000008404, 5, 5, 910000000000009004, 910000000000009204, 'TEST_MODEL_CODE_5', 'TEST_MODEL_VERSION_5', 'TEST_ARTIFACT_URI_5', 'b6a718c96d84e5ebc88b0031e83170d7a378dd0583ecb29fedc32b7a8ed25261', 'TEST_ENGINE_VERSION_5', 'N', 'PENDING', '0');
INSERT INTO `risk_decision_model` (`decision_model_id`, `decision_id`, `node_record_id`, `attempt_no`, `call_seq`, `model_id`, `model_version_id`, `model_code`, `model_version`, `artifact_uri`, `artifact_hash`, `engine_version`, `encryption_flag`, `model_status`, `del_flag`) VALUES (910000000000008305, 910000000000008005, 910000000000008405, 6, 6, 910000000000009005, 910000000000009205, 'TEST_MODEL_CODE_6', 'TEST_MODEL_VERSION_6', 'TEST_ARTIFACT_URI_6', '9bd784e4257e2f0d881f44c93bccf0d1f3d62fb641c015f9e8ce88a25977b65e', 'TEST_ENGINE_VERSION_6', 'N', 'PENDING', '0');
INSERT INTO `risk_decision_model` (`decision_model_id`, `decision_id`, `node_record_id`, `attempt_no`, `call_seq`, `model_id`, `model_version_id`, `model_code`, `model_version`, `artifact_uri`, `artifact_hash`, `engine_version`, `encryption_flag`, `model_status`, `del_flag`) VALUES (910000000000008306, 910000000000008006, 910000000000008406, 7, 7, 910000000000009006, 910000000000009206, 'TEST_MODEL_CODE_7', 'TEST_MODEL_VERSION_7', 'TEST_ARTIFACT_URI_7', '3f585e3ce524fd0cd8ff84e391d1556dce13d3c42d89abe96d55fba516d9bb57', 'TEST_ENGINE_VERSION_7', 'N', 'PENDING', '0');
INSERT INTO `risk_decision_model` (`decision_model_id`, `decision_id`, `node_record_id`, `attempt_no`, `call_seq`, `model_id`, `model_version_id`, `model_code`, `model_version`, `artifact_uri`, `artifact_hash`, `engine_version`, `encryption_flag`, `model_status`, `del_flag`) VALUES (910000000000008307, 910000000000008007, 910000000000008407, 8, 8, 910000000000009007, 910000000000009207, 'TEST_MODEL_CODE_8', 'TEST_MODEL_VERSION_8', 'TEST_ARTIFACT_URI_8', '19d848c148af7f6c29085b34a331b8620c7653e33fc5492482dfa9f7ef4ed007', 'TEST_ENGINE_VERSION_8', 'N', 'PENDING', '0');
INSERT INTO `risk_decision_model` (`decision_model_id`, `decision_id`, `node_record_id`, `attempt_no`, `call_seq`, `model_id`, `model_version_id`, `model_code`, `model_version`, `artifact_uri`, `artifact_hash`, `engine_version`, `encryption_flag`, `model_status`, `del_flag`) VALUES (910000000000008308, 910000000000008008, 910000000000008408, 9, 9, 910000000000009008, 910000000000009208, 'TEST_MODEL_CODE_9', 'TEST_MODEL_VERSION_9', 'TEST_ARTIFACT_URI_9', 'b3953f6175682123f70ef82e3525221b9540a6bfad8c476ad29312f88c696e99', 'TEST_ENGINE_VERSION_9', 'N', 'PENDING', '0');
INSERT INTO `risk_decision_model` (`decision_model_id`, `decision_id`, `node_record_id`, `attempt_no`, `call_seq`, `model_id`, `model_version_id`, `model_code`, `model_version`, `artifact_uri`, `artifact_hash`, `engine_version`, `encryption_flag`, `model_status`, `del_flag`) VALUES (910000000000008309, 910000000000008009, 910000000000008409, 10, 10, 910000000000009009, 910000000000009209, 'TEST_MODEL_CODE_10', 'TEST_MODEL_VERSION_10', 'TEST_ARTIFACT_URI_10', 'a43cb7803de86f009de321c635a3bd8728816b870cccf38342a56fdd48bffdec', 'TEST_ENGINE_VERSION_10', 'N', 'PENDING', '0');

-- risk_decision_node (10 test rows)
INSERT INTO `risk_decision_node` (`node_record_id`, `decision_id`, `attempt_no`, `node_seq`, `node_id`, `node_type`, `strategy_node_id`, `node_status`, `del_flag`) VALUES (910000000000008400, 910000000000008000, 1, 1, 'TEST_NODE_ID_1', 'RULE_SET', 910000000000009900, 'PENDING', '0');
INSERT INTO `risk_decision_node` (`node_record_id`, `decision_id`, `attempt_no`, `node_seq`, `node_id`, `node_type`, `strategy_node_id`, `node_status`, `del_flag`) VALUES (910000000000008401, 910000000000008001, 2, 2, 'TEST_NODE_ID_2', 'RULE_SET', 910000000000009901, 'PENDING', '0');
INSERT INTO `risk_decision_node` (`node_record_id`, `decision_id`, `attempt_no`, `node_seq`, `node_id`, `node_type`, `strategy_node_id`, `node_status`, `del_flag`) VALUES (910000000000008402, 910000000000008002, 3, 3, 'TEST_NODE_ID_3', 'RULE_SET', 910000000000009902, 'PENDING', '0');
INSERT INTO `risk_decision_node` (`node_record_id`, `decision_id`, `attempt_no`, `node_seq`, `node_id`, `node_type`, `strategy_node_id`, `node_status`, `del_flag`) VALUES (910000000000008403, 910000000000008003, 4, 4, 'TEST_NODE_ID_4', 'RULE_SET', 910000000000009903, 'PENDING', '0');
INSERT INTO `risk_decision_node` (`node_record_id`, `decision_id`, `attempt_no`, `node_seq`, `node_id`, `node_type`, `strategy_node_id`, `node_status`, `del_flag`) VALUES (910000000000008404, 910000000000008004, 5, 5, 'TEST_NODE_ID_5', 'RULE_SET', 910000000000009904, 'PENDING', '0');
INSERT INTO `risk_decision_node` (`node_record_id`, `decision_id`, `attempt_no`, `node_seq`, `node_id`, `node_type`, `strategy_node_id`, `node_status`, `del_flag`) VALUES (910000000000008405, 910000000000008005, 6, 6, 'TEST_NODE_ID_6', 'RULE_SET', 910000000000009905, 'PENDING', '0');
INSERT INTO `risk_decision_node` (`node_record_id`, `decision_id`, `attempt_no`, `node_seq`, `node_id`, `node_type`, `strategy_node_id`, `node_status`, `del_flag`) VALUES (910000000000008406, 910000000000008006, 7, 7, 'TEST_NODE_ID_7', 'RULE_SET', 910000000000009906, 'PENDING', '0');
INSERT INTO `risk_decision_node` (`node_record_id`, `decision_id`, `attempt_no`, `node_seq`, `node_id`, `node_type`, `strategy_node_id`, `node_status`, `del_flag`) VALUES (910000000000008407, 910000000000008007, 8, 8, 'TEST_NODE_ID_8', 'RULE_SET', 910000000000009907, 'PENDING', '0');
INSERT INTO `risk_decision_node` (`node_record_id`, `decision_id`, `attempt_no`, `node_seq`, `node_id`, `node_type`, `strategy_node_id`, `node_status`, `del_flag`) VALUES (910000000000008408, 910000000000008008, 9, 9, 'TEST_NODE_ID_9', 'RULE_SET', 910000000000009908, 'PENDING', '0');
INSERT INTO `risk_decision_node` (`node_record_id`, `decision_id`, `attempt_no`, `node_seq`, `node_id`, `node_type`, `strategy_node_id`, `node_status`, `del_flag`) VALUES (910000000000008409, 910000000000008009, 10, 10, 'TEST_NODE_ID_10', 'RULE_SET', 910000000000009909, 'PENDING', '0');

-- risk_decision_payload (10 test rows)
INSERT INTO `risk_decision_payload` (`payload_id`, `decision_id`, `payload_type`, `attempt_no`, `storage_type`, `payload_hash`, `encryption_flag`, `del_flag`) VALUES (910000000000008500, 910000000000008000, 'REQUEST', 1, 'DB', 'afac1ad2f40dd7b542e096f31611687fb71e9696d28f93cd4b62a1cefb859976', 'N', '0');
INSERT INTO `risk_decision_payload` (`payload_id`, `decision_id`, `payload_type`, `attempt_no`, `storage_type`, `payload_hash`, `encryption_flag`, `del_flag`) VALUES (910000000000008501, 910000000000008001, 'REQUEST', 2, 'DB', '7617bfad2021ea1f4aa272417d54a7aaeeee0b6e01e2f6556e6a046f1798c842', 'N', '0');
INSERT INTO `risk_decision_payload` (`payload_id`, `decision_id`, `payload_type`, `attempt_no`, `storage_type`, `payload_hash`, `encryption_flag`, `del_flag`) VALUES (910000000000008502, 910000000000008002, 'REQUEST', 3, 'DB', 'f6a1e02574ae84bdda3f296a9e2b9b986360796650de43b55c7cf7be6048d7d8', 'N', '0');
INSERT INTO `risk_decision_payload` (`payload_id`, `decision_id`, `payload_type`, `attempt_no`, `storage_type`, `payload_hash`, `encryption_flag`, `del_flag`) VALUES (910000000000008503, 910000000000008003, 'REQUEST', 4, 'DB', '2bd684b724d032fe130e8fb43e49e0e82897e4d1bedad24ccb14dcb02c04b5e6', 'N', '0');
INSERT INTO `risk_decision_payload` (`payload_id`, `decision_id`, `payload_type`, `attempt_no`, `storage_type`, `payload_hash`, `encryption_flag`, `del_flag`) VALUES (910000000000008504, 910000000000008004, 'REQUEST', 5, 'DB', '23e2863522d726b8907dfe0113d4dc409ae1d212e76102aeba3dcc8a67e1450c', 'N', '0');
INSERT INTO `risk_decision_payload` (`payload_id`, `decision_id`, `payload_type`, `attempt_no`, `storage_type`, `payload_hash`, `encryption_flag`, `del_flag`) VALUES (910000000000008505, 910000000000008005, 'REQUEST', 6, 'DB', '01a9d250c04afb533ff7cb736e18fae02ebf59f954a7e8f8e10d9615f8c8e0c1', 'N', '0');
INSERT INTO `risk_decision_payload` (`payload_id`, `decision_id`, `payload_type`, `attempt_no`, `storage_type`, `payload_hash`, `encryption_flag`, `del_flag`) VALUES (910000000000008506, 910000000000008006, 'REQUEST', 7, 'DB', 'a9e5091359e092f5276edb87bd9560de2f5e8bdbca27e2fbd466081a5fa96582', 'N', '0');
INSERT INTO `risk_decision_payload` (`payload_id`, `decision_id`, `payload_type`, `attempt_no`, `storage_type`, `payload_hash`, `encryption_flag`, `del_flag`) VALUES (910000000000008507, 910000000000008007, 'REQUEST', 8, 'DB', 'cb1b27140a06e69a0f15a5d6464015aba65bad4c3f41ede509b09c0af78dcd2a', 'N', '0');
INSERT INTO `risk_decision_payload` (`payload_id`, `decision_id`, `payload_type`, `attempt_no`, `storage_type`, `payload_hash`, `encryption_flag`, `del_flag`) VALUES (910000000000008508, 910000000000008008, 'REQUEST', 9, 'DB', 'ab1e462aecd9dfcdb0827309b1f3f65b00acce8838fd3ea3d9b2e661582bae21', 'N', '0');
INSERT INTO `risk_decision_payload` (`payload_id`, `decision_id`, `payload_type`, `attempt_no`, `storage_type`, `payload_hash`, `encryption_flag`, `del_flag`) VALUES (910000000000008509, 910000000000008009, 'REQUEST', 10, 'DB', '14b1b4075bf096d9c8fa4e9a4eb451f10c73752c25c371cddae6f6769983cf72', 'N', '0');

-- risk_decision_rule_hit (10 test rows)
INSERT INTO `risk_decision_rule_hit` (`rule_hit_id`, `decision_id`, `node_record_id`, `attempt_no`, `rule_code`, `rule_version`, `hit_flag`, `hard_stop_flag`, `override_allowed_flag`, `del_flag`) VALUES (910000000000008600, 910000000000008000, 910000000000008400, 1, 'TEST_RULE_CODE_1', 'TEST_RULE_VERSION_1', 'N', 'N', 'Y', '0');
INSERT INTO `risk_decision_rule_hit` (`rule_hit_id`, `decision_id`, `node_record_id`, `attempt_no`, `rule_code`, `rule_version`, `hit_flag`, `hard_stop_flag`, `override_allowed_flag`, `del_flag`) VALUES (910000000000008601, 910000000000008001, 910000000000008401, 2, 'TEST_RULE_CODE_2', 'TEST_RULE_VERSION_2', 'N', 'N', 'Y', '0');
INSERT INTO `risk_decision_rule_hit` (`rule_hit_id`, `decision_id`, `node_record_id`, `attempt_no`, `rule_code`, `rule_version`, `hit_flag`, `hard_stop_flag`, `override_allowed_flag`, `del_flag`) VALUES (910000000000008602, 910000000000008002, 910000000000008402, 3, 'TEST_RULE_CODE_3', 'TEST_RULE_VERSION_3', 'N', 'N', 'Y', '0');
INSERT INTO `risk_decision_rule_hit` (`rule_hit_id`, `decision_id`, `node_record_id`, `attempt_no`, `rule_code`, `rule_version`, `hit_flag`, `hard_stop_flag`, `override_allowed_flag`, `del_flag`) VALUES (910000000000008603, 910000000000008003, 910000000000008403, 4, 'TEST_RULE_CODE_4', 'TEST_RULE_VERSION_4', 'N', 'N', 'Y', '0');
INSERT INTO `risk_decision_rule_hit` (`rule_hit_id`, `decision_id`, `node_record_id`, `attempt_no`, `rule_code`, `rule_version`, `hit_flag`, `hard_stop_flag`, `override_allowed_flag`, `del_flag`) VALUES (910000000000008604, 910000000000008004, 910000000000008404, 5, 'TEST_RULE_CODE_5', 'TEST_RULE_VERSION_5', 'N', 'N', 'Y', '0');
INSERT INTO `risk_decision_rule_hit` (`rule_hit_id`, `decision_id`, `node_record_id`, `attempt_no`, `rule_code`, `rule_version`, `hit_flag`, `hard_stop_flag`, `override_allowed_flag`, `del_flag`) VALUES (910000000000008605, 910000000000008005, 910000000000008405, 6, 'TEST_RULE_CODE_6', 'TEST_RULE_VERSION_6', 'N', 'N', 'Y', '0');
INSERT INTO `risk_decision_rule_hit` (`rule_hit_id`, `decision_id`, `node_record_id`, `attempt_no`, `rule_code`, `rule_version`, `hit_flag`, `hard_stop_flag`, `override_allowed_flag`, `del_flag`) VALUES (910000000000008606, 910000000000008006, 910000000000008406, 7, 'TEST_RULE_CODE_7', 'TEST_RULE_VERSION_7', 'N', 'N', 'Y', '0');
INSERT INTO `risk_decision_rule_hit` (`rule_hit_id`, `decision_id`, `node_record_id`, `attempt_no`, `rule_code`, `rule_version`, `hit_flag`, `hard_stop_flag`, `override_allowed_flag`, `del_flag`) VALUES (910000000000008607, 910000000000008007, 910000000000008407, 8, 'TEST_RULE_CODE_8', 'TEST_RULE_VERSION_8', 'N', 'N', 'Y', '0');
INSERT INTO `risk_decision_rule_hit` (`rule_hit_id`, `decision_id`, `node_record_id`, `attempt_no`, `rule_code`, `rule_version`, `hit_flag`, `hard_stop_flag`, `override_allowed_flag`, `del_flag`) VALUES (910000000000008608, 910000000000008008, 910000000000008408, 9, 'TEST_RULE_CODE_9', 'TEST_RULE_VERSION_9', 'N', 'N', 'Y', '0');
INSERT INTO `risk_decision_rule_hit` (`rule_hit_id`, `decision_id`, `node_record_id`, `attempt_no`, `rule_code`, `rule_version`, `hit_flag`, `hard_stop_flag`, `override_allowed_flag`, `del_flag`) VALUES (910000000000008609, 910000000000008009, 910000000000008409, 10, 'TEST_RULE_CODE_10', 'TEST_RULE_VERSION_10', 'N', 'N', 'Y', '0');

-- risk_event (10 test rows)
INSERT INTO `risk_event` (`event_record_id`, `event_id`, `event_type`, `schema_version`, `biz_type`, `customer_id`, `product_id`, `credit_contract_id`, `loan_contract_id`, `schedule_id`, `repay_apply_id`, `occurred_time`, `received_time`, `currency`, `collection_type`, `payload_hash`, `process_status`, `late_flag`, `recalc_flag`, `del_flag`) VALUES (910000000000008700, 'TEST_EVENT_ID_1', 'LOAN_DISBURSED', 'TEST_SCHEMA_VERSION_1', 'LOAN', 910000000000004200, 910000000000004000, 910000000000001000, 910000000000004500, 910000000000004800, 910000000000004600, '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'MXN', 'SMS', 'a9a21c9057efc4fdb6c97d1269b275305c708d8e9177ddcbe3ed19d0e7164aec', 'RECEIVED', 'N', 'N', '0');
INSERT INTO `risk_event` (`event_record_id`, `event_id`, `event_type`, `schema_version`, `biz_type`, `customer_id`, `product_id`, `credit_contract_id`, `loan_contract_id`, `schedule_id`, `repay_apply_id`, `occurred_time`, `received_time`, `currency`, `collection_type`, `payload_hash`, `process_status`, `late_flag`, `recalc_flag`, `del_flag`) VALUES (910000000000008701, 'TEST_EVENT_ID_2', 'LOAN_DISBURSED', 'TEST_SCHEMA_VERSION_2', 'LOAN', 910000000000004201, 910000000000004001, 910000000000001001, 910000000000004501, 910000000000004801, 910000000000004601, '2026-01-01 00:00:01', '2026-01-01 00:00:01', 'MXN', 'SMS', '55a9b9fd05e345540262fd385db6915bbdd0ae7c70cea0f4932cb7f8b7fa68d9', 'RECEIVED', 'N', 'N', '0');
INSERT INTO `risk_event` (`event_record_id`, `event_id`, `event_type`, `schema_version`, `biz_type`, `customer_id`, `product_id`, `credit_contract_id`, `loan_contract_id`, `schedule_id`, `repay_apply_id`, `occurred_time`, `received_time`, `currency`, `collection_type`, `payload_hash`, `process_status`, `late_flag`, `recalc_flag`, `del_flag`) VALUES (910000000000008702, 'TEST_EVENT_ID_3', 'LOAN_DISBURSED', 'TEST_SCHEMA_VERSION_3', 'LOAN', 910000000000004202, 910000000000004002, 910000000000001002, 910000000000004502, 910000000000004802, 910000000000004602, '2026-01-01 00:00:02', '2026-01-01 00:00:02', 'MXN', 'SMS', 'd731a1626f0347c11d4499754d4b35250d480557ec92f670e55c4f76adb36475', 'RECEIVED', 'N', 'N', '0');
INSERT INTO `risk_event` (`event_record_id`, `event_id`, `event_type`, `schema_version`, `biz_type`, `customer_id`, `product_id`, `credit_contract_id`, `loan_contract_id`, `schedule_id`, `repay_apply_id`, `occurred_time`, `received_time`, `currency`, `collection_type`, `payload_hash`, `process_status`, `late_flag`, `recalc_flag`, `del_flag`) VALUES (910000000000008703, 'TEST_EVENT_ID_4', 'LOAN_DISBURSED', 'TEST_SCHEMA_VERSION_4', 'LOAN', 910000000000004203, 910000000000004003, 910000000000001003, 910000000000004503, 910000000000004803, 910000000000004603, '2026-01-01 00:00:03', '2026-01-01 00:00:03', 'MXN', 'SMS', '54477f120f2b8f6502daea8e414b06897f9b27ee1e30a5ca26efa471b5162875', 'RECEIVED', 'N', 'N', '0');
INSERT INTO `risk_event` (`event_record_id`, `event_id`, `event_type`, `schema_version`, `biz_type`, `customer_id`, `product_id`, `credit_contract_id`, `loan_contract_id`, `schedule_id`, `repay_apply_id`, `occurred_time`, `received_time`, `currency`, `collection_type`, `payload_hash`, `process_status`, `late_flag`, `recalc_flag`, `del_flag`) VALUES (910000000000008704, 'TEST_EVENT_ID_5', 'LOAN_DISBURSED', 'TEST_SCHEMA_VERSION_5', 'LOAN', 910000000000004204, 910000000000004004, 910000000000001004, 910000000000004504, 910000000000004804, 910000000000004604, '2026-01-01 00:00:04', '2026-01-01 00:00:04', 'MXN', 'SMS', 'fa699007e98f1330714684f728142c4d61c261a542cc5dd9a0b03c1788628915', 'RECEIVED', 'N', 'N', '0');
INSERT INTO `risk_event` (`event_record_id`, `event_id`, `event_type`, `schema_version`, `biz_type`, `customer_id`, `product_id`, `credit_contract_id`, `loan_contract_id`, `schedule_id`, `repay_apply_id`, `occurred_time`, `received_time`, `currency`, `collection_type`, `payload_hash`, `process_status`, `late_flag`, `recalc_flag`, `del_flag`) VALUES (910000000000008705, 'TEST_EVENT_ID_6', 'LOAN_DISBURSED', 'TEST_SCHEMA_VERSION_6', 'LOAN', 910000000000004205, 910000000000004005, 910000000000001005, 910000000000004505, 910000000000004805, 910000000000004605, '2026-01-01 00:00:05', '2026-01-01 00:00:05', 'MXN', 'SMS', '0b41e184424c31e91cdc02b1b8002a0e25ae15066ff952ecef92a8e274b0eea7', 'RECEIVED', 'N', 'N', '0');
INSERT INTO `risk_event` (`event_record_id`, `event_id`, `event_type`, `schema_version`, `biz_type`, `customer_id`, `product_id`, `credit_contract_id`, `loan_contract_id`, `schedule_id`, `repay_apply_id`, `occurred_time`, `received_time`, `currency`, `collection_type`, `payload_hash`, `process_status`, `late_flag`, `recalc_flag`, `del_flag`) VALUES (910000000000008706, 'TEST_EVENT_ID_7', 'LOAN_DISBURSED', 'TEST_SCHEMA_VERSION_7', 'LOAN', 910000000000004206, 910000000000004006, 910000000000001006, 910000000000004506, 910000000000004806, 910000000000004606, '2026-01-01 00:00:06', '2026-01-01 00:00:06', 'MXN', 'SMS', 'ee0adc8b6aaa5cc0b957c95dd26b5f9eb24864bd975a48e51283974076185df8', 'RECEIVED', 'N', 'N', '0');
INSERT INTO `risk_event` (`event_record_id`, `event_id`, `event_type`, `schema_version`, `biz_type`, `customer_id`, `product_id`, `credit_contract_id`, `loan_contract_id`, `schedule_id`, `repay_apply_id`, `occurred_time`, `received_time`, `currency`, `collection_type`, `payload_hash`, `process_status`, `late_flag`, `recalc_flag`, `del_flag`) VALUES (910000000000008707, 'TEST_EVENT_ID_8', 'LOAN_DISBURSED', 'TEST_SCHEMA_VERSION_8', 'LOAN', 910000000000004207, 910000000000004007, 910000000000001007, 910000000000004507, 910000000000004807, 910000000000004607, '2026-01-01 00:00:07', '2026-01-01 00:00:07', 'MXN', 'SMS', '5d7f95df97b8bb6e10b361eaea0ac1dbd06df674bdd5c76e561d670c48296332', 'RECEIVED', 'N', 'N', '0');
INSERT INTO `risk_event` (`event_record_id`, `event_id`, `event_type`, `schema_version`, `biz_type`, `customer_id`, `product_id`, `credit_contract_id`, `loan_contract_id`, `schedule_id`, `repay_apply_id`, `occurred_time`, `received_time`, `currency`, `collection_type`, `payload_hash`, `process_status`, `late_flag`, `recalc_flag`, `del_flag`) VALUES (910000000000008708, 'TEST_EVENT_ID_9', 'LOAN_DISBURSED', 'TEST_SCHEMA_VERSION_9', 'LOAN', 910000000000004208, 910000000000004008, 910000000000001008, 910000000000004508, 910000000000004808, 910000000000004608, '2026-01-01 00:00:08', '2026-01-01 00:00:08', 'MXN', 'SMS', '17a48e93b587762b1ef0e608bdae6e76f45f8be68120ee4f9a2bca89bfaf441d', 'RECEIVED', 'N', 'N', '0');
INSERT INTO `risk_event` (`event_record_id`, `event_id`, `event_type`, `schema_version`, `biz_type`, `customer_id`, `product_id`, `credit_contract_id`, `loan_contract_id`, `schedule_id`, `repay_apply_id`, `occurred_time`, `received_time`, `currency`, `collection_type`, `payload_hash`, `process_status`, `late_flag`, `recalc_flag`, `del_flag`) VALUES (910000000000008709, 'TEST_EVENT_ID_10', 'LOAN_DISBURSED', 'TEST_SCHEMA_VERSION_10', 'LOAN', 910000000000004209, 910000000000004009, 910000000000001009, 910000000000004509, 910000000000004809, 910000000000004609, '2026-01-01 00:00:09', '2026-01-01 00:00:09', 'MXN', 'SMS', 'a6f4beab6eceb27518dd268fa411be41ff454bb0c5b2ed5744ee936c8c7b5a5e', 'RECEIVED', 'N', 'N', '0');

-- risk_experiment (10 test rows)
INSERT INTO `risk_experiment` (`experiment_id`, `experiment_code`, `experiment_name`, `subject_type`, `scene_code`, `champion_id`, `champion_version_id`, `challenger_id`, `challenger_version_id`, `product_id`, `channel`, `experiment_status`, `del_flag`) VALUES (910000000000008800, 'TEST_EXPERIMENT_CODE_1', 'TEST_EXPERIMENT_NAME_1', 'STRATEGY', 'TEST_SCENE_CODE_1', 910000000000009000, 910000000000009200, 910000000000009000, 910000000000009200, 910000000000004000, 'SPEI', 'DRAFT', '0');
INSERT INTO `risk_experiment` (`experiment_id`, `experiment_code`, `experiment_name`, `subject_type`, `scene_code`, `champion_id`, `champion_version_id`, `challenger_id`, `challenger_version_id`, `product_id`, `channel`, `experiment_status`, `del_flag`) VALUES (910000000000008801, 'TEST_EXPERIMENT_CODE_2', 'TEST_EXPERIMENT_NAME_2', 'STRATEGY', 'TEST_SCENE_CODE_2', 910000000000009001, 910000000000009201, 910000000000009001, 910000000000009201, 910000000000004001, 'SPEI', 'DRAFT', '0');
INSERT INTO `risk_experiment` (`experiment_id`, `experiment_code`, `experiment_name`, `subject_type`, `scene_code`, `champion_id`, `champion_version_id`, `challenger_id`, `challenger_version_id`, `product_id`, `channel`, `experiment_status`, `del_flag`) VALUES (910000000000008802, 'TEST_EXPERIMENT_CODE_3', 'TEST_EXPERIMENT_NAME_3', 'STRATEGY', 'TEST_SCENE_CODE_3', 910000000000009002, 910000000000009202, 910000000000009002, 910000000000009202, 910000000000004002, 'SPEI', 'DRAFT', '0');
INSERT INTO `risk_experiment` (`experiment_id`, `experiment_code`, `experiment_name`, `subject_type`, `scene_code`, `champion_id`, `champion_version_id`, `challenger_id`, `challenger_version_id`, `product_id`, `channel`, `experiment_status`, `del_flag`) VALUES (910000000000008803, 'TEST_EXPERIMENT_CODE_4', 'TEST_EXPERIMENT_NAME_4', 'STRATEGY', 'TEST_SCENE_CODE_4', 910000000000009003, 910000000000009203, 910000000000009003, 910000000000009203, 910000000000004003, 'SPEI', 'DRAFT', '0');
INSERT INTO `risk_experiment` (`experiment_id`, `experiment_code`, `experiment_name`, `subject_type`, `scene_code`, `champion_id`, `champion_version_id`, `challenger_id`, `challenger_version_id`, `product_id`, `channel`, `experiment_status`, `del_flag`) VALUES (910000000000008804, 'TEST_EXPERIMENT_CODE_5', 'TEST_EXPERIMENT_NAME_5', 'STRATEGY', 'TEST_SCENE_CODE_5', 910000000000009004, 910000000000009204, 910000000000009004, 910000000000009204, 910000000000004004, 'SPEI', 'DRAFT', '0');
INSERT INTO `risk_experiment` (`experiment_id`, `experiment_code`, `experiment_name`, `subject_type`, `scene_code`, `champion_id`, `champion_version_id`, `challenger_id`, `challenger_version_id`, `product_id`, `channel`, `experiment_status`, `del_flag`) VALUES (910000000000008805, 'TEST_EXPERIMENT_CODE_6', 'TEST_EXPERIMENT_NAME_6', 'STRATEGY', 'TEST_SCENE_CODE_6', 910000000000009005, 910000000000009205, 910000000000009005, 910000000000009205, 910000000000004005, 'SPEI', 'DRAFT', '0');
INSERT INTO `risk_experiment` (`experiment_id`, `experiment_code`, `experiment_name`, `subject_type`, `scene_code`, `champion_id`, `champion_version_id`, `challenger_id`, `challenger_version_id`, `product_id`, `channel`, `experiment_status`, `del_flag`) VALUES (910000000000008806, 'TEST_EXPERIMENT_CODE_7', 'TEST_EXPERIMENT_NAME_7', 'STRATEGY', 'TEST_SCENE_CODE_7', 910000000000009006, 910000000000009206, 910000000000009006, 910000000000009206, 910000000000004006, 'SPEI', 'DRAFT', '0');
INSERT INTO `risk_experiment` (`experiment_id`, `experiment_code`, `experiment_name`, `subject_type`, `scene_code`, `champion_id`, `champion_version_id`, `challenger_id`, `challenger_version_id`, `product_id`, `channel`, `experiment_status`, `del_flag`) VALUES (910000000000008807, 'TEST_EXPERIMENT_CODE_8', 'TEST_EXPERIMENT_NAME_8', 'STRATEGY', 'TEST_SCENE_CODE_8', 910000000000009007, 910000000000009207, 910000000000009007, 910000000000009207, 910000000000004007, 'SPEI', 'DRAFT', '0');
INSERT INTO `risk_experiment` (`experiment_id`, `experiment_code`, `experiment_name`, `subject_type`, `scene_code`, `champion_id`, `champion_version_id`, `challenger_id`, `challenger_version_id`, `product_id`, `channel`, `experiment_status`, `del_flag`) VALUES (910000000000008808, 'TEST_EXPERIMENT_CODE_9', 'TEST_EXPERIMENT_NAME_9', 'STRATEGY', 'TEST_SCENE_CODE_9', 910000000000009008, 910000000000009208, 910000000000009008, 910000000000009208, 910000000000004008, 'SPEI', 'DRAFT', '0');
INSERT INTO `risk_experiment` (`experiment_id`, `experiment_code`, `experiment_name`, `subject_type`, `scene_code`, `champion_id`, `champion_version_id`, `challenger_id`, `challenger_version_id`, `product_id`, `channel`, `experiment_status`, `del_flag`) VALUES (910000000000008809, 'TEST_EXPERIMENT_CODE_10', 'TEST_EXPERIMENT_NAME_10', 'STRATEGY', 'TEST_SCENE_CODE_10', 910000000000009009, 910000000000009209, 910000000000009009, 910000000000009209, 910000000000004009, 'SPEI', 'DRAFT', '0');

-- risk_list_entry (10 test rows)
INSERT INTO `risk_list_entry` (`entry_id`, `list_type`, `subject_type`, `subject_hash`, `source_type`, `reason_code`, `list_version`, `effective_time`, `entry_status`, `del_flag`) VALUES (910000000000008900, 'BLACK', 'CUSTOMER', '3551d59fa26b68c2c651792177c366972619a5cc11707ca8ab5da16b1894f3cd', 'MANUAL', 'TEST_REASON_CODE_1', 'TEST_LIST_VERSION_1', '2026-01-01 00:00:00', 'ACTIVE', '0');
INSERT INTO `risk_list_entry` (`entry_id`, `list_type`, `subject_type`, `subject_hash`, `source_type`, `reason_code`, `list_version`, `effective_time`, `entry_status`, `del_flag`) VALUES (910000000000008901, 'BLACK', 'CUSTOMER', '2cf9ad5f2231ad0a2f046883f270a189f6b1e9bfe1fd54bc05f1c59edf58dff9', 'MANUAL', 'TEST_REASON_CODE_2', 'TEST_LIST_VERSION_2', '2026-01-01 00:00:01', 'ACTIVE', '0');
INSERT INTO `risk_list_entry` (`entry_id`, `list_type`, `subject_type`, `subject_hash`, `source_type`, `reason_code`, `list_version`, `effective_time`, `entry_status`, `del_flag`) VALUES (910000000000008902, 'BLACK', 'CUSTOMER', '6f3d5922ee253b60136cb65762b6049ee20135a5be104178ba1c2f1492bce760', 'MANUAL', 'TEST_REASON_CODE_3', 'TEST_LIST_VERSION_3', '2026-01-01 00:00:02', 'ACTIVE', '0');
INSERT INTO `risk_list_entry` (`entry_id`, `list_type`, `subject_type`, `subject_hash`, `source_type`, `reason_code`, `list_version`, `effective_time`, `entry_status`, `del_flag`) VALUES (910000000000008903, 'BLACK', 'CUSTOMER', '1832553e21ef5117e36e87404d5033a45451210508a8606dc0b258e729b50d47', 'MANUAL', 'TEST_REASON_CODE_4', 'TEST_LIST_VERSION_4', '2026-01-01 00:00:03', 'ACTIVE', '0');
INSERT INTO `risk_list_entry` (`entry_id`, `list_type`, `subject_type`, `subject_hash`, `source_type`, `reason_code`, `list_version`, `effective_time`, `entry_status`, `del_flag`) VALUES (910000000000008904, 'BLACK', 'CUSTOMER', '6dd3eb02b55ee0e7f8254ad4870aa7c5ed5783ac0bf8194223cba6dced04c94c', 'MANUAL', 'TEST_REASON_CODE_5', 'TEST_LIST_VERSION_5', '2026-01-01 00:00:04', 'ACTIVE', '0');
INSERT INTO `risk_list_entry` (`entry_id`, `list_type`, `subject_type`, `subject_hash`, `source_type`, `reason_code`, `list_version`, `effective_time`, `entry_status`, `del_flag`) VALUES (910000000000008905, 'BLACK', 'CUSTOMER', 'df94ada20ae5be2d79048a4a8782f2642e3c00ebcbddc9238b5af0ce91fe1b3f', 'MANUAL', 'TEST_REASON_CODE_6', 'TEST_LIST_VERSION_6', '2026-01-01 00:00:05', 'ACTIVE', '0');
INSERT INTO `risk_list_entry` (`entry_id`, `list_type`, `subject_type`, `subject_hash`, `source_type`, `reason_code`, `list_version`, `effective_time`, `entry_status`, `del_flag`) VALUES (910000000000008906, 'BLACK', 'CUSTOMER', '3f1f944e0ed2d8a1ffd6bf6b59f0162f65d77213d2a07ca56f9e1099d76a1925', 'MANUAL', 'TEST_REASON_CODE_7', 'TEST_LIST_VERSION_7', '2026-01-01 00:00:06', 'ACTIVE', '0');
INSERT INTO `risk_list_entry` (`entry_id`, `list_type`, `subject_type`, `subject_hash`, `source_type`, `reason_code`, `list_version`, `effective_time`, `entry_status`, `del_flag`) VALUES (910000000000008907, 'BLACK', 'CUSTOMER', '8cc24eb9765d612d8e6b28c166e6675301024910c6dfe9bcbe269c0cc5f03cf2', 'MANUAL', 'TEST_REASON_CODE_8', 'TEST_LIST_VERSION_8', '2026-01-01 00:00:07', 'ACTIVE', '0');
INSERT INTO `risk_list_entry` (`entry_id`, `list_type`, `subject_type`, `subject_hash`, `source_type`, `reason_code`, `list_version`, `effective_time`, `entry_status`, `del_flag`) VALUES (910000000000008908, 'BLACK', 'CUSTOMER', '465880dc6056953aba601e7524c17770687bbee62da13a3e61ac188ea73f8d2a', 'MANUAL', 'TEST_REASON_CODE_9', 'TEST_LIST_VERSION_9', '2026-01-01 00:00:08', 'ACTIVE', '0');
INSERT INTO `risk_list_entry` (`entry_id`, `list_type`, `subject_type`, `subject_hash`, `source_type`, `reason_code`, `list_version`, `effective_time`, `entry_status`, `del_flag`) VALUES (910000000000008909, 'BLACK', 'CUSTOMER', '7556422adfadfbe3d0143eccc30d57ca4ad28bb5b839acb3190fd2abe65c14c4', 'MANUAL', 'TEST_REASON_CODE_10', 'TEST_LIST_VERSION_10', '2026-01-01 00:00:09', 'ACTIVE', '0');

-- risk_model (10 test rows)
INSERT INTO `risk_model` (`model_id`, `model_code`, `model_name`, `model_purpose`, `scene_code`, `algorithm_type`, `champion_version_id`, `model_status`, `del_flag`) VALUES (910000000000009000, 'TEST_MODEL_CODE_1', 'TEST_MODEL_NAME_1', 'TEST_MODEL_PURPOSE_1', 'TEST_SCENE_CODE_1', 'SCORECARD', 910000000000009200, 'DRAFT', '0');
INSERT INTO `risk_model` (`model_id`, `model_code`, `model_name`, `model_purpose`, `scene_code`, `algorithm_type`, `champion_version_id`, `model_status`, `del_flag`) VALUES (910000000000009001, 'TEST_MODEL_CODE_2', 'TEST_MODEL_NAME_2', 'TEST_MODEL_PURPOSE_2', 'TEST_SCENE_CODE_2', 'SCORECARD', 910000000000009201, 'DRAFT', '0');
INSERT INTO `risk_model` (`model_id`, `model_code`, `model_name`, `model_purpose`, `scene_code`, `algorithm_type`, `champion_version_id`, `model_status`, `del_flag`) VALUES (910000000000009002, 'TEST_MODEL_CODE_3', 'TEST_MODEL_NAME_3', 'TEST_MODEL_PURPOSE_3', 'TEST_SCENE_CODE_3', 'SCORECARD', 910000000000009202, 'DRAFT', '0');
INSERT INTO `risk_model` (`model_id`, `model_code`, `model_name`, `model_purpose`, `scene_code`, `algorithm_type`, `champion_version_id`, `model_status`, `del_flag`) VALUES (910000000000009003, 'TEST_MODEL_CODE_4', 'TEST_MODEL_NAME_4', 'TEST_MODEL_PURPOSE_4', 'TEST_SCENE_CODE_4', 'SCORECARD', 910000000000009203, 'DRAFT', '0');
INSERT INTO `risk_model` (`model_id`, `model_code`, `model_name`, `model_purpose`, `scene_code`, `algorithm_type`, `champion_version_id`, `model_status`, `del_flag`) VALUES (910000000000009004, 'TEST_MODEL_CODE_5', 'TEST_MODEL_NAME_5', 'TEST_MODEL_PURPOSE_5', 'TEST_SCENE_CODE_5', 'SCORECARD', 910000000000009204, 'DRAFT', '0');
INSERT INTO `risk_model` (`model_id`, `model_code`, `model_name`, `model_purpose`, `scene_code`, `algorithm_type`, `champion_version_id`, `model_status`, `del_flag`) VALUES (910000000000009005, 'TEST_MODEL_CODE_6', 'TEST_MODEL_NAME_6', 'TEST_MODEL_PURPOSE_6', 'TEST_SCENE_CODE_6', 'SCORECARD', 910000000000009205, 'DRAFT', '0');
INSERT INTO `risk_model` (`model_id`, `model_code`, `model_name`, `model_purpose`, `scene_code`, `algorithm_type`, `champion_version_id`, `model_status`, `del_flag`) VALUES (910000000000009006, 'TEST_MODEL_CODE_7', 'TEST_MODEL_NAME_7', 'TEST_MODEL_PURPOSE_7', 'TEST_SCENE_CODE_7', 'SCORECARD', 910000000000009206, 'DRAFT', '0');
INSERT INTO `risk_model` (`model_id`, `model_code`, `model_name`, `model_purpose`, `scene_code`, `algorithm_type`, `champion_version_id`, `model_status`, `del_flag`) VALUES (910000000000009007, 'TEST_MODEL_CODE_8', 'TEST_MODEL_NAME_8', 'TEST_MODEL_PURPOSE_8', 'TEST_SCENE_CODE_8', 'SCORECARD', 910000000000009207, 'DRAFT', '0');
INSERT INTO `risk_model` (`model_id`, `model_code`, `model_name`, `model_purpose`, `scene_code`, `algorithm_type`, `champion_version_id`, `model_status`, `del_flag`) VALUES (910000000000009008, 'TEST_MODEL_CODE_9', 'TEST_MODEL_NAME_9', 'TEST_MODEL_PURPOSE_9', 'TEST_SCENE_CODE_9', 'SCORECARD', 910000000000009208, 'DRAFT', '0');
INSERT INTO `risk_model` (`model_id`, `model_code`, `model_name`, `model_purpose`, `scene_code`, `algorithm_type`, `champion_version_id`, `model_status`, `del_flag`) VALUES (910000000000009009, 'TEST_MODEL_CODE_10', 'TEST_MODEL_NAME_10', 'TEST_MODEL_PURPOSE_10', 'TEST_SCENE_CODE_10', 'SCORECARD', 910000000000009209, 'DRAFT', '0');

-- risk_model_validation (10 test rows)
INSERT INTO `risk_model_validation` (`validation_id`, `validation_no`, `model_version_id`, `validation_type`, `validator_id`, `independent_flag`, `oot_flag`, `oot_status`, `discrimination_status`, `stability_status`, `calibration_status`, `explainability_status`, `fairness_status`, `validation_status`, `del_flag`) VALUES (910000000000009100, 'TEST_VALIDATION_NO_1', 910000000000009200, 'INDEPENDENT', 1, 'N', 'N', 'NOT_REQUIRED', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_REQUIRED', 'INCOMPLETE', '0');
INSERT INTO `risk_model_validation` (`validation_id`, `validation_no`, `model_version_id`, `validation_type`, `validator_id`, `independent_flag`, `oot_flag`, `oot_status`, `discrimination_status`, `stability_status`, `calibration_status`, `explainability_status`, `fairness_status`, `validation_status`, `del_flag`) VALUES (910000000000009101, 'TEST_VALIDATION_NO_2', 910000000000009201, 'INDEPENDENT', 2, 'N', 'N', 'NOT_REQUIRED', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_REQUIRED', 'INCOMPLETE', '0');
INSERT INTO `risk_model_validation` (`validation_id`, `validation_no`, `model_version_id`, `validation_type`, `validator_id`, `independent_flag`, `oot_flag`, `oot_status`, `discrimination_status`, `stability_status`, `calibration_status`, `explainability_status`, `fairness_status`, `validation_status`, `del_flag`) VALUES (910000000000009102, 'TEST_VALIDATION_NO_3', 910000000000009202, 'INDEPENDENT', 3, 'N', 'N', 'NOT_REQUIRED', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_REQUIRED', 'INCOMPLETE', '0');
INSERT INTO `risk_model_validation` (`validation_id`, `validation_no`, `model_version_id`, `validation_type`, `validator_id`, `independent_flag`, `oot_flag`, `oot_status`, `discrimination_status`, `stability_status`, `calibration_status`, `explainability_status`, `fairness_status`, `validation_status`, `del_flag`) VALUES (910000000000009103, 'TEST_VALIDATION_NO_4', 910000000000009203, 'INDEPENDENT', 4, 'N', 'N', 'NOT_REQUIRED', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_REQUIRED', 'INCOMPLETE', '0');
INSERT INTO `risk_model_validation` (`validation_id`, `validation_no`, `model_version_id`, `validation_type`, `validator_id`, `independent_flag`, `oot_flag`, `oot_status`, `discrimination_status`, `stability_status`, `calibration_status`, `explainability_status`, `fairness_status`, `validation_status`, `del_flag`) VALUES (910000000000009104, 'TEST_VALIDATION_NO_5', 910000000000009204, 'INDEPENDENT', 5, 'N', 'N', 'NOT_REQUIRED', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_REQUIRED', 'INCOMPLETE', '0');
INSERT INTO `risk_model_validation` (`validation_id`, `validation_no`, `model_version_id`, `validation_type`, `validator_id`, `independent_flag`, `oot_flag`, `oot_status`, `discrimination_status`, `stability_status`, `calibration_status`, `explainability_status`, `fairness_status`, `validation_status`, `del_flag`) VALUES (910000000000009105, 'TEST_VALIDATION_NO_6', 910000000000009205, 'INDEPENDENT', 6, 'N', 'N', 'NOT_REQUIRED', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_REQUIRED', 'INCOMPLETE', '0');
INSERT INTO `risk_model_validation` (`validation_id`, `validation_no`, `model_version_id`, `validation_type`, `validator_id`, `independent_flag`, `oot_flag`, `oot_status`, `discrimination_status`, `stability_status`, `calibration_status`, `explainability_status`, `fairness_status`, `validation_status`, `del_flag`) VALUES (910000000000009106, 'TEST_VALIDATION_NO_7', 910000000000009206, 'INDEPENDENT', 7, 'N', 'N', 'NOT_REQUIRED', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_REQUIRED', 'INCOMPLETE', '0');
INSERT INTO `risk_model_validation` (`validation_id`, `validation_no`, `model_version_id`, `validation_type`, `validator_id`, `independent_flag`, `oot_flag`, `oot_status`, `discrimination_status`, `stability_status`, `calibration_status`, `explainability_status`, `fairness_status`, `validation_status`, `del_flag`) VALUES (910000000000009107, 'TEST_VALIDATION_NO_8', 910000000000009207, 'INDEPENDENT', 8, 'N', 'N', 'NOT_REQUIRED', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_REQUIRED', 'INCOMPLETE', '0');
INSERT INTO `risk_model_validation` (`validation_id`, `validation_no`, `model_version_id`, `validation_type`, `validator_id`, `independent_flag`, `oot_flag`, `oot_status`, `discrimination_status`, `stability_status`, `calibration_status`, `explainability_status`, `fairness_status`, `validation_status`, `del_flag`) VALUES (910000000000009108, 'TEST_VALIDATION_NO_9', 910000000000009208, 'INDEPENDENT', 9, 'N', 'N', 'NOT_REQUIRED', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_REQUIRED', 'INCOMPLETE', '0');
INSERT INTO `risk_model_validation` (`validation_id`, `validation_no`, `model_version_id`, `validation_type`, `validator_id`, `independent_flag`, `oot_flag`, `oot_status`, `discrimination_status`, `stability_status`, `calibration_status`, `explainability_status`, `fairness_status`, `validation_status`, `del_flag`) VALUES (910000000000009109, 'TEST_VALIDATION_NO_10', 910000000000009209, 'INDEPENDENT', 10, 'N', 'N', 'NOT_REQUIRED', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', 'NOT_REQUIRED', 'INCOMPLETE', '0');

-- risk_model_version (10 test rows)
INSERT INTO `risk_model_version` (`model_version_id`, `model_id`, `version_no`, `version_status`, `algorithm_type`, `variable_set_id`, `variable_set_version`, `y_def_id`, `artifact_type`, `artifact_uri`, `artifact_hash`, `engine_version`, `approval_status`, `del_flag`) VALUES (910000000000009200, 910000000000009000, 'TEST_VERSION_NO_1', 'DRAFT', 'SCORECARD', 910000000000010500, 'TEST_VARIABLE_SET_VERSION_1', 910000000000010800, 'SCORECARD_JSON', 'TEST_ARTIFACT_URI_1', '50dd6957298acf0e3671d7e336f575a4136f53980bc840a4bfc699a7e7da2aab', 'TEST_ENGINE_VERSION_1', 'PENDING', '0');
INSERT INTO `risk_model_version` (`model_version_id`, `model_id`, `version_no`, `version_status`, `algorithm_type`, `variable_set_id`, `variable_set_version`, `y_def_id`, `artifact_type`, `artifact_uri`, `artifact_hash`, `engine_version`, `approval_status`, `del_flag`) VALUES (910000000000009201, 910000000000009001, 'TEST_VERSION_NO_2', 'DRAFT', 'SCORECARD', 910000000000010501, 'TEST_VARIABLE_SET_VERSION_2', 910000000000010801, 'SCORECARD_JSON', 'TEST_ARTIFACT_URI_2', 'b36b06e895c7e08f4bbe805ccd34676203fecbbcb5495432fc52bccaaed0755a', 'TEST_ENGINE_VERSION_2', 'PENDING', '0');
INSERT INTO `risk_model_version` (`model_version_id`, `model_id`, `version_no`, `version_status`, `algorithm_type`, `variable_set_id`, `variable_set_version`, `y_def_id`, `artifact_type`, `artifact_uri`, `artifact_hash`, `engine_version`, `approval_status`, `del_flag`) VALUES (910000000000009202, 910000000000009002, 'TEST_VERSION_NO_3', 'DRAFT', 'SCORECARD', 910000000000010502, 'TEST_VARIABLE_SET_VERSION_3', 910000000000010802, 'SCORECARD_JSON', 'TEST_ARTIFACT_URI_3', '247b9dea07648a44a47166c0b72a0806b61cddb2db387c520be3c09f7ff26d17', 'TEST_ENGINE_VERSION_3', 'PENDING', '0');
INSERT INTO `risk_model_version` (`model_version_id`, `model_id`, `version_no`, `version_status`, `algorithm_type`, `variable_set_id`, `variable_set_version`, `y_def_id`, `artifact_type`, `artifact_uri`, `artifact_hash`, `engine_version`, `approval_status`, `del_flag`) VALUES (910000000000009203, 910000000000009003, 'TEST_VERSION_NO_4', 'DRAFT', 'SCORECARD', 910000000000010503, 'TEST_VARIABLE_SET_VERSION_4', 910000000000010803, 'SCORECARD_JSON', 'TEST_ARTIFACT_URI_4', 'b0debe5f043b9376950457f4010c5f6299b64f3a538364a6aa72aae403ea7034', 'TEST_ENGINE_VERSION_4', 'PENDING', '0');
INSERT INTO `risk_model_version` (`model_version_id`, `model_id`, `version_no`, `version_status`, `algorithm_type`, `variable_set_id`, `variable_set_version`, `y_def_id`, `artifact_type`, `artifact_uri`, `artifact_hash`, `engine_version`, `approval_status`, `del_flag`) VALUES (910000000000009204, 910000000000009004, 'TEST_VERSION_NO_5', 'DRAFT', 'SCORECARD', 910000000000010504, 'TEST_VARIABLE_SET_VERSION_5', 910000000000010804, 'SCORECARD_JSON', 'TEST_ARTIFACT_URI_5', '5087d7221cbb46141bbbbee412e473f18a3d61c3a07ad943e251777a1f08e2e3', 'TEST_ENGINE_VERSION_5', 'PENDING', '0');
INSERT INTO `risk_model_version` (`model_version_id`, `model_id`, `version_no`, `version_status`, `algorithm_type`, `variable_set_id`, `variable_set_version`, `y_def_id`, `artifact_type`, `artifact_uri`, `artifact_hash`, `engine_version`, `approval_status`, `del_flag`) VALUES (910000000000009205, 910000000000009005, 'TEST_VERSION_NO_6', 'DRAFT', 'SCORECARD', 910000000000010505, 'TEST_VARIABLE_SET_VERSION_6', 910000000000010805, 'SCORECARD_JSON', 'TEST_ARTIFACT_URI_6', 'bcd23801bbeaf19faf89c13eacc17872751079a4fd9dbd23fde4ad0d1385680f', 'TEST_ENGINE_VERSION_6', 'PENDING', '0');
INSERT INTO `risk_model_version` (`model_version_id`, `model_id`, `version_no`, `version_status`, `algorithm_type`, `variable_set_id`, `variable_set_version`, `y_def_id`, `artifact_type`, `artifact_uri`, `artifact_hash`, `engine_version`, `approval_status`, `del_flag`) VALUES (910000000000009206, 910000000000009006, 'TEST_VERSION_NO_7', 'DRAFT', 'SCORECARD', 910000000000010506, 'TEST_VARIABLE_SET_VERSION_7', 910000000000010806, 'SCORECARD_JSON', 'TEST_ARTIFACT_URI_7', 'f057e5adec90f0f69313e0abaf3e4a42ae430b7ebfd3f50b6bb2b8460ece7b36', 'TEST_ENGINE_VERSION_7', 'PENDING', '0');
INSERT INTO `risk_model_version` (`model_version_id`, `model_id`, `version_no`, `version_status`, `algorithm_type`, `variable_set_id`, `variable_set_version`, `y_def_id`, `artifact_type`, `artifact_uri`, `artifact_hash`, `engine_version`, `approval_status`, `del_flag`) VALUES (910000000000009207, 910000000000009007, 'TEST_VERSION_NO_8', 'DRAFT', 'SCORECARD', 910000000000010507, 'TEST_VARIABLE_SET_VERSION_8', 910000000000010807, 'SCORECARD_JSON', 'TEST_ARTIFACT_URI_8', '53d9ff7667f186ae43a9025670a5edfeb50a08d695f528ccaeaf66d2fb112c94', 'TEST_ENGINE_VERSION_8', 'PENDING', '0');
INSERT INTO `risk_model_version` (`model_version_id`, `model_id`, `version_no`, `version_status`, `algorithm_type`, `variable_set_id`, `variable_set_version`, `y_def_id`, `artifact_type`, `artifact_uri`, `artifact_hash`, `engine_version`, `approval_status`, `del_flag`) VALUES (910000000000009208, 910000000000009008, 'TEST_VERSION_NO_9', 'DRAFT', 'SCORECARD', 910000000000010508, 'TEST_VARIABLE_SET_VERSION_9', 910000000000010808, 'SCORECARD_JSON', 'TEST_ARTIFACT_URI_9', '770fcc1098698405dabd7a7c56df97f4a25dfc91d785267c8ee448dda1d65be8', 'TEST_ENGINE_VERSION_9', 'PENDING', '0');
INSERT INTO `risk_model_version` (`model_version_id`, `model_id`, `version_no`, `version_status`, `algorithm_type`, `variable_set_id`, `variable_set_version`, `y_def_id`, `artifact_type`, `artifact_uri`, `artifact_hash`, `engine_version`, `approval_status`, `del_flag`) VALUES (910000000000009209, 910000000000009009, 'TEST_VERSION_NO_10', 'DRAFT', 'SCORECARD', 910000000000010509, 'TEST_VARIABLE_SET_VERSION_10', 910000000000010809, 'SCORECARD_JSON', 'TEST_ARTIFACT_URI_10', '4c50065a5fad33a80018f82b98b08a8cc4cca54a2e84c49afcab7287a17331aa', 'TEST_ENGINE_VERSION_10', 'PENDING', '0');

-- risk_outbox_event (10 test rows)
INSERT INTO `risk_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `schema_version`, `payload_hash`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000009300, 'TEST_EVENT_ID_1', 'DECISION_FINAL', 'DECISION', 'TEST_AGGREGATE_ID_1', 'TEST_SCHEMA_VERSION_1', '26088e2c6313a2f72889cee4b1e8e8c9edac34f8818635420f1cfb69c352d32d', 'PENDING', '2026-01-01 00:00:00', '0');
INSERT INTO `risk_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `schema_version`, `payload_hash`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000009301, 'TEST_EVENT_ID_2', 'DECISION_FINAL', 'DECISION', 'TEST_AGGREGATE_ID_2', 'TEST_SCHEMA_VERSION_2', '61d28586309378d6274a964d6b4d5f581fc65e366475828b13297dda43002168', 'PENDING', '2026-01-01 01:00:00', '0');
INSERT INTO `risk_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `schema_version`, `payload_hash`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000009302, 'TEST_EVENT_ID_3', 'DECISION_FINAL', 'DECISION', 'TEST_AGGREGATE_ID_3', 'TEST_SCHEMA_VERSION_3', '0b97c250984739bb90bcfd2610c02131ebb684743c952f61685108c979d05616', 'PENDING', '2026-01-01 02:00:00', '0');
INSERT INTO `risk_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `schema_version`, `payload_hash`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000009303, 'TEST_EVENT_ID_4', 'DECISION_FINAL', 'DECISION', 'TEST_AGGREGATE_ID_4', 'TEST_SCHEMA_VERSION_4', '19cf94e7346f0afc6d952cea508f86fda6adc70e4ba7d38bef90f891076d3daf', 'PENDING', '2026-01-01 03:00:00', '0');
INSERT INTO `risk_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `schema_version`, `payload_hash`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000009304, 'TEST_EVENT_ID_5', 'DECISION_FINAL', 'DECISION', 'TEST_AGGREGATE_ID_5', 'TEST_SCHEMA_VERSION_5', 'cf4963eb69ea228587408b77e7c94ec48fea8d41ccff4a90596cd51003bc7e8d', 'PENDING', '2026-01-01 04:00:00', '0');
INSERT INTO `risk_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `schema_version`, `payload_hash`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000009305, 'TEST_EVENT_ID_6', 'DECISION_FINAL', 'DECISION', 'TEST_AGGREGATE_ID_6', 'TEST_SCHEMA_VERSION_6', 'f45962218ed056e6f6695ffa3afe0aea32d66ab3dbc985beb21dca5604399c59', 'PENDING', '2026-01-01 05:00:00', '0');
INSERT INTO `risk_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `schema_version`, `payload_hash`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000009306, 'TEST_EVENT_ID_7', 'DECISION_FINAL', 'DECISION', 'TEST_AGGREGATE_ID_7', 'TEST_SCHEMA_VERSION_7', '92f45f1b3c7f0c6914caa752b7d551ec467681faae824299780a074c1e4e914f', 'PENDING', '2026-01-01 06:00:00', '0');
INSERT INTO `risk_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `schema_version`, `payload_hash`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000009307, 'TEST_EVENT_ID_8', 'DECISION_FINAL', 'DECISION', 'TEST_AGGREGATE_ID_8', 'TEST_SCHEMA_VERSION_8', 'ae4de7c412aefe347c8f243ca1fcc20880f86c69d97132c04a611e6e9db86796', 'PENDING', '2026-01-01 07:00:00', '0');
INSERT INTO `risk_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `schema_version`, `payload_hash`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000009308, 'TEST_EVENT_ID_9', 'DECISION_FINAL', 'DECISION', 'TEST_AGGREGATE_ID_9', 'TEST_SCHEMA_VERSION_9', 'c4223cc10b79ad2db2a6196a87e39a1f6b3ee056116dd828eaea2e675d438ace', 'PENDING', '2026-01-01 08:00:00', '0');
INSERT INTO `risk_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `schema_version`, `payload_hash`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000009309, 'TEST_EVENT_ID_10', 'DECISION_FINAL', 'DECISION', 'TEST_AGGREGATE_ID_10', 'TEST_SCHEMA_VERSION_10', 'da63f9efe5085bac6e4dbb871f9a938ce046b5206cebc921d1a6a82baae24c57', 'PENDING', '2026-01-01 09:00:00', '0');

-- risk_review_action (10 test rows)
INSERT INTO `risk_review_action` (`action_id`, `review_task_id`, `decision_id`, `action_seq`, `action_type`, `before_status`, `after_status`, `separation_check_status`, `hard_limit_check_status`, `action_status`, `action_time`, `del_flag`) VALUES (910000000000009400, 910000000000009500, 910000000000008000, 1, 'CLAIM', 'STANDARD', 'STANDARD', 'NOT_REQUIRED', 'NOT_REQUIRED', 'SUCCESS', '2026-01-01 00:00:00', '0');
INSERT INTO `risk_review_action` (`action_id`, `review_task_id`, `decision_id`, `action_seq`, `action_type`, `before_status`, `after_status`, `separation_check_status`, `hard_limit_check_status`, `action_status`, `action_time`, `del_flag`) VALUES (910000000000009401, 910000000000009501, 910000000000008001, 2, 'CLAIM', 'STANDARD', 'STANDARD', 'NOT_REQUIRED', 'NOT_REQUIRED', 'SUCCESS', '2026-01-01 01:00:00', '0');
INSERT INTO `risk_review_action` (`action_id`, `review_task_id`, `decision_id`, `action_seq`, `action_type`, `before_status`, `after_status`, `separation_check_status`, `hard_limit_check_status`, `action_status`, `action_time`, `del_flag`) VALUES (910000000000009402, 910000000000009502, 910000000000008002, 3, 'CLAIM', 'STANDARD', 'STANDARD', 'NOT_REQUIRED', 'NOT_REQUIRED', 'SUCCESS', '2026-01-01 02:00:00', '0');
INSERT INTO `risk_review_action` (`action_id`, `review_task_id`, `decision_id`, `action_seq`, `action_type`, `before_status`, `after_status`, `separation_check_status`, `hard_limit_check_status`, `action_status`, `action_time`, `del_flag`) VALUES (910000000000009403, 910000000000009503, 910000000000008003, 4, 'CLAIM', 'STANDARD', 'STANDARD', 'NOT_REQUIRED', 'NOT_REQUIRED', 'SUCCESS', '2026-01-01 03:00:00', '0');
INSERT INTO `risk_review_action` (`action_id`, `review_task_id`, `decision_id`, `action_seq`, `action_type`, `before_status`, `after_status`, `separation_check_status`, `hard_limit_check_status`, `action_status`, `action_time`, `del_flag`) VALUES (910000000000009404, 910000000000009504, 910000000000008004, 5, 'CLAIM', 'STANDARD', 'STANDARD', 'NOT_REQUIRED', 'NOT_REQUIRED', 'SUCCESS', '2026-01-01 04:00:00', '0');
INSERT INTO `risk_review_action` (`action_id`, `review_task_id`, `decision_id`, `action_seq`, `action_type`, `before_status`, `after_status`, `separation_check_status`, `hard_limit_check_status`, `action_status`, `action_time`, `del_flag`) VALUES (910000000000009405, 910000000000009505, 910000000000008005, 6, 'CLAIM', 'STANDARD', 'STANDARD', 'NOT_REQUIRED', 'NOT_REQUIRED', 'SUCCESS', '2026-01-01 05:00:00', '0');
INSERT INTO `risk_review_action` (`action_id`, `review_task_id`, `decision_id`, `action_seq`, `action_type`, `before_status`, `after_status`, `separation_check_status`, `hard_limit_check_status`, `action_status`, `action_time`, `del_flag`) VALUES (910000000000009406, 910000000000009506, 910000000000008006, 7, 'CLAIM', 'STANDARD', 'STANDARD', 'NOT_REQUIRED', 'NOT_REQUIRED', 'SUCCESS', '2026-01-01 06:00:00', '0');
INSERT INTO `risk_review_action` (`action_id`, `review_task_id`, `decision_id`, `action_seq`, `action_type`, `before_status`, `after_status`, `separation_check_status`, `hard_limit_check_status`, `action_status`, `action_time`, `del_flag`) VALUES (910000000000009407, 910000000000009507, 910000000000008007, 8, 'CLAIM', 'STANDARD', 'STANDARD', 'NOT_REQUIRED', 'NOT_REQUIRED', 'SUCCESS', '2026-01-01 07:00:00', '0');
INSERT INTO `risk_review_action` (`action_id`, `review_task_id`, `decision_id`, `action_seq`, `action_type`, `before_status`, `after_status`, `separation_check_status`, `hard_limit_check_status`, `action_status`, `action_time`, `del_flag`) VALUES (910000000000009408, 910000000000009508, 910000000000008008, 9, 'CLAIM', 'STANDARD', 'STANDARD', 'NOT_REQUIRED', 'NOT_REQUIRED', 'SUCCESS', '2026-01-01 08:00:00', '0');
INSERT INTO `risk_review_action` (`action_id`, `review_task_id`, `decision_id`, `action_seq`, `action_type`, `before_status`, `after_status`, `separation_check_status`, `hard_limit_check_status`, `action_status`, `action_time`, `del_flag`) VALUES (910000000000009409, 910000000000009509, 910000000000008009, 10, 'CLAIM', 'STANDARD', 'STANDARD', 'NOT_REQUIRED', 'NOT_REQUIRED', 'SUCCESS', '2026-01-01 09:00:00', '0');

-- risk_review_task (10 test rows)
INSERT INTO `risk_review_task` (`review_task_id`, `task_no`, `decision_id`, `biz_type`, `customer_id`, `product_id`, `currency`, `machine_result`, `review_type`, `task_status`, `hard_limit_flag`, `override_flag`, `del_flag`) VALUES (910000000000009500, 'TEST_TASK_NO_1', 910000000000008000, 'STANDARD', 910000000000004200, 910000000000004000, 'MXN', 'TEST_MACHINE_RESULT_1', 'MANUAL', 'PENDING', 'N', 'N', '0');
INSERT INTO `risk_review_task` (`review_task_id`, `task_no`, `decision_id`, `biz_type`, `customer_id`, `product_id`, `currency`, `machine_result`, `review_type`, `task_status`, `hard_limit_flag`, `override_flag`, `del_flag`) VALUES (910000000000009501, 'TEST_TASK_NO_2', 910000000000008001, 'STANDARD', 910000000000004201, 910000000000004001, 'MXN', 'TEST_MACHINE_RESULT_2', 'MANUAL', 'PENDING', 'N', 'N', '0');
INSERT INTO `risk_review_task` (`review_task_id`, `task_no`, `decision_id`, `biz_type`, `customer_id`, `product_id`, `currency`, `machine_result`, `review_type`, `task_status`, `hard_limit_flag`, `override_flag`, `del_flag`) VALUES (910000000000009502, 'TEST_TASK_NO_3', 910000000000008002, 'STANDARD', 910000000000004202, 910000000000004002, 'MXN', 'TEST_MACHINE_RESULT_3', 'MANUAL', 'PENDING', 'N', 'N', '0');
INSERT INTO `risk_review_task` (`review_task_id`, `task_no`, `decision_id`, `biz_type`, `customer_id`, `product_id`, `currency`, `machine_result`, `review_type`, `task_status`, `hard_limit_flag`, `override_flag`, `del_flag`) VALUES (910000000000009503, 'TEST_TASK_NO_4', 910000000000008003, 'STANDARD', 910000000000004203, 910000000000004003, 'MXN', 'TEST_MACHINE_RESULT_4', 'MANUAL', 'PENDING', 'N', 'N', '0');
INSERT INTO `risk_review_task` (`review_task_id`, `task_no`, `decision_id`, `biz_type`, `customer_id`, `product_id`, `currency`, `machine_result`, `review_type`, `task_status`, `hard_limit_flag`, `override_flag`, `del_flag`) VALUES (910000000000009504, 'TEST_TASK_NO_5', 910000000000008004, 'STANDARD', 910000000000004204, 910000000000004004, 'MXN', 'TEST_MACHINE_RESULT_5', 'MANUAL', 'PENDING', 'N', 'N', '0');
INSERT INTO `risk_review_task` (`review_task_id`, `task_no`, `decision_id`, `biz_type`, `customer_id`, `product_id`, `currency`, `machine_result`, `review_type`, `task_status`, `hard_limit_flag`, `override_flag`, `del_flag`) VALUES (910000000000009505, 'TEST_TASK_NO_6', 910000000000008005, 'STANDARD', 910000000000004205, 910000000000004005, 'MXN', 'TEST_MACHINE_RESULT_6', 'MANUAL', 'PENDING', 'N', 'N', '0');
INSERT INTO `risk_review_task` (`review_task_id`, `task_no`, `decision_id`, `biz_type`, `customer_id`, `product_id`, `currency`, `machine_result`, `review_type`, `task_status`, `hard_limit_flag`, `override_flag`, `del_flag`) VALUES (910000000000009506, 'TEST_TASK_NO_7', 910000000000008006, 'STANDARD', 910000000000004206, 910000000000004006, 'MXN', 'TEST_MACHINE_RESULT_7', 'MANUAL', 'PENDING', 'N', 'N', '0');
INSERT INTO `risk_review_task` (`review_task_id`, `task_no`, `decision_id`, `biz_type`, `customer_id`, `product_id`, `currency`, `machine_result`, `review_type`, `task_status`, `hard_limit_flag`, `override_flag`, `del_flag`) VALUES (910000000000009507, 'TEST_TASK_NO_8', 910000000000008007, 'STANDARD', 910000000000004207, 910000000000004007, 'MXN', 'TEST_MACHINE_RESULT_8', 'MANUAL', 'PENDING', 'N', 'N', '0');
INSERT INTO `risk_review_task` (`review_task_id`, `task_no`, `decision_id`, `biz_type`, `customer_id`, `product_id`, `currency`, `machine_result`, `review_type`, `task_status`, `hard_limit_flag`, `override_flag`, `del_flag`) VALUES (910000000000009508, 'TEST_TASK_NO_9', 910000000000008008, 'STANDARD', 910000000000004208, 910000000000004008, 'MXN', 'TEST_MACHINE_RESULT_9', 'MANUAL', 'PENDING', 'N', 'N', '0');
INSERT INTO `risk_review_task` (`review_task_id`, `task_no`, `decision_id`, `biz_type`, `customer_id`, `product_id`, `currency`, `machine_result`, `review_type`, `task_status`, `hard_limit_flag`, `override_flag`, `del_flag`) VALUES (910000000000009509, 'TEST_TASK_NO_10', 910000000000008009, 'STANDARD', 910000000000004209, 910000000000004009, 'MXN', 'TEST_MACHINE_RESULT_10', 'MANUAL', 'PENDING', 'N', 'N', '0');

-- risk_sample (10 test rows)
INSERT INTO `risk_sample` (`sample_id`, `sample_no`, `decision_id`, `action_id`, `customer_id`, `biz_type`, `credit_contract_id`, `loan_contract_id`, `sample_type`, `observation_time`, `variable_set_id`, `point_in_time_status`, `sample_status`, `reject_flag`, `channel`, `del_flag`) VALUES (910000000000009600, 'TEST_SAMPLE_NO_1', 910000000000008000, 910000000000009400, 910000000000004200, 'STANDARD', 910000000000001000, 910000000000004500, 'ORIGINAL', '2026-01-01 00:00:00', 910000000000010500, 'NOT_CHECKED', 'ACTIVE', 'N', 'SPEI', '0');
INSERT INTO `risk_sample` (`sample_id`, `sample_no`, `decision_id`, `action_id`, `customer_id`, `biz_type`, `credit_contract_id`, `loan_contract_id`, `sample_type`, `observation_time`, `variable_set_id`, `point_in_time_status`, `sample_status`, `reject_flag`, `channel`, `del_flag`) VALUES (910000000000009601, 'TEST_SAMPLE_NO_2', 910000000000008001, 910000000000009401, 910000000000004201, 'STANDARD', 910000000000001001, 910000000000004501, 'ORIGINAL', '2026-01-01 01:00:00', 910000000000010501, 'NOT_CHECKED', 'ACTIVE', 'N', 'SPEI', '0');
INSERT INTO `risk_sample` (`sample_id`, `sample_no`, `decision_id`, `action_id`, `customer_id`, `biz_type`, `credit_contract_id`, `loan_contract_id`, `sample_type`, `observation_time`, `variable_set_id`, `point_in_time_status`, `sample_status`, `reject_flag`, `channel`, `del_flag`) VALUES (910000000000009602, 'TEST_SAMPLE_NO_3', 910000000000008002, 910000000000009402, 910000000000004202, 'STANDARD', 910000000000001002, 910000000000004502, 'ORIGINAL', '2026-01-01 02:00:00', 910000000000010502, 'NOT_CHECKED', 'ACTIVE', 'N', 'SPEI', '0');
INSERT INTO `risk_sample` (`sample_id`, `sample_no`, `decision_id`, `action_id`, `customer_id`, `biz_type`, `credit_contract_id`, `loan_contract_id`, `sample_type`, `observation_time`, `variable_set_id`, `point_in_time_status`, `sample_status`, `reject_flag`, `channel`, `del_flag`) VALUES (910000000000009603, 'TEST_SAMPLE_NO_4', 910000000000008003, 910000000000009403, 910000000000004203, 'STANDARD', 910000000000001003, 910000000000004503, 'ORIGINAL', '2026-01-01 03:00:00', 910000000000010503, 'NOT_CHECKED', 'ACTIVE', 'N', 'SPEI', '0');
INSERT INTO `risk_sample` (`sample_id`, `sample_no`, `decision_id`, `action_id`, `customer_id`, `biz_type`, `credit_contract_id`, `loan_contract_id`, `sample_type`, `observation_time`, `variable_set_id`, `point_in_time_status`, `sample_status`, `reject_flag`, `channel`, `del_flag`) VALUES (910000000000009604, 'TEST_SAMPLE_NO_5', 910000000000008004, 910000000000009404, 910000000000004204, 'STANDARD', 910000000000001004, 910000000000004504, 'ORIGINAL', '2026-01-01 04:00:00', 910000000000010504, 'NOT_CHECKED', 'ACTIVE', 'N', 'SPEI', '0');
INSERT INTO `risk_sample` (`sample_id`, `sample_no`, `decision_id`, `action_id`, `customer_id`, `biz_type`, `credit_contract_id`, `loan_contract_id`, `sample_type`, `observation_time`, `variable_set_id`, `point_in_time_status`, `sample_status`, `reject_flag`, `channel`, `del_flag`) VALUES (910000000000009605, 'TEST_SAMPLE_NO_6', 910000000000008005, 910000000000009405, 910000000000004205, 'STANDARD', 910000000000001005, 910000000000004505, 'ORIGINAL', '2026-01-01 05:00:00', 910000000000010505, 'NOT_CHECKED', 'ACTIVE', 'N', 'SPEI', '0');
INSERT INTO `risk_sample` (`sample_id`, `sample_no`, `decision_id`, `action_id`, `customer_id`, `biz_type`, `credit_contract_id`, `loan_contract_id`, `sample_type`, `observation_time`, `variable_set_id`, `point_in_time_status`, `sample_status`, `reject_flag`, `channel`, `del_flag`) VALUES (910000000000009606, 'TEST_SAMPLE_NO_7', 910000000000008006, 910000000000009406, 910000000000004206, 'STANDARD', 910000000000001006, 910000000000004506, 'ORIGINAL', '2026-01-01 06:00:00', 910000000000010506, 'NOT_CHECKED', 'ACTIVE', 'N', 'SPEI', '0');
INSERT INTO `risk_sample` (`sample_id`, `sample_no`, `decision_id`, `action_id`, `customer_id`, `biz_type`, `credit_contract_id`, `loan_contract_id`, `sample_type`, `observation_time`, `variable_set_id`, `point_in_time_status`, `sample_status`, `reject_flag`, `channel`, `del_flag`) VALUES (910000000000009607, 'TEST_SAMPLE_NO_8', 910000000000008007, 910000000000009407, 910000000000004207, 'STANDARD', 910000000000001007, 910000000000004507, 'ORIGINAL', '2026-01-01 07:00:00', 910000000000010507, 'NOT_CHECKED', 'ACTIVE', 'N', 'SPEI', '0');
INSERT INTO `risk_sample` (`sample_id`, `sample_no`, `decision_id`, `action_id`, `customer_id`, `biz_type`, `credit_contract_id`, `loan_contract_id`, `sample_type`, `observation_time`, `variable_set_id`, `point_in_time_status`, `sample_status`, `reject_flag`, `channel`, `del_flag`) VALUES (910000000000009608, 'TEST_SAMPLE_NO_9', 910000000000008008, 910000000000009408, 910000000000004208, 'STANDARD', 910000000000001008, 910000000000004508, 'ORIGINAL', '2026-01-01 08:00:00', 910000000000010508, 'NOT_CHECKED', 'ACTIVE', 'N', 'SPEI', '0');
INSERT INTO `risk_sample` (`sample_id`, `sample_no`, `decision_id`, `action_id`, `customer_id`, `biz_type`, `credit_contract_id`, `loan_contract_id`, `sample_type`, `observation_time`, `variable_set_id`, `point_in_time_status`, `sample_status`, `reject_flag`, `channel`, `del_flag`) VALUES (910000000000009609, 'TEST_SAMPLE_NO_10', 910000000000008009, 910000000000009409, 910000000000004209, 'STANDARD', 910000000000001009, 910000000000004509, 'ORIGINAL', '2026-01-01 09:00:00', 910000000000010509, 'NOT_CHECKED', 'ACTIVE', 'N', 'SPEI', '0');

-- risk_sample_label (10 test rows)
INSERT INTO `risk_sample_label` (`label_id`, `sample_id`, `y_def_id`, `y_code`, `y_version`, `label_version`, `label_type`, `label_status`, `observation_time`, `performance_end_time`, `reject_inference_flag`, `del_flag`) VALUES (910000000000009700, 910000000000009600, 910000000000010800, 'TEST_Y_CODE_1', 'TEST_Y_VERSION_1', 1, 'INDETERMINATE', 'IMMATURE', '2026-01-01 00:00:00', '2026-01-08 00:00:00', 'N', '0');
INSERT INTO `risk_sample_label` (`label_id`, `sample_id`, `y_def_id`, `y_code`, `y_version`, `label_version`, `label_type`, `label_status`, `observation_time`, `performance_end_time`, `reject_inference_flag`, `del_flag`) VALUES (910000000000009701, 910000000000009601, 910000000000010801, 'TEST_Y_CODE_2', 'TEST_Y_VERSION_2', 2, 'INDETERMINATE', 'IMMATURE', '2026-01-01 01:00:00', '2026-01-08 00:00:01', 'N', '0');
INSERT INTO `risk_sample_label` (`label_id`, `sample_id`, `y_def_id`, `y_code`, `y_version`, `label_version`, `label_type`, `label_status`, `observation_time`, `performance_end_time`, `reject_inference_flag`, `del_flag`) VALUES (910000000000009702, 910000000000009602, 910000000000010802, 'TEST_Y_CODE_3', 'TEST_Y_VERSION_3', 3, 'INDETERMINATE', 'IMMATURE', '2026-01-01 02:00:00', '2026-01-08 00:00:02', 'N', '0');
INSERT INTO `risk_sample_label` (`label_id`, `sample_id`, `y_def_id`, `y_code`, `y_version`, `label_version`, `label_type`, `label_status`, `observation_time`, `performance_end_time`, `reject_inference_flag`, `del_flag`) VALUES (910000000000009703, 910000000000009603, 910000000000010803, 'TEST_Y_CODE_4', 'TEST_Y_VERSION_4', 4, 'INDETERMINATE', 'IMMATURE', '2026-01-01 03:00:00', '2026-01-08 00:00:03', 'N', '0');
INSERT INTO `risk_sample_label` (`label_id`, `sample_id`, `y_def_id`, `y_code`, `y_version`, `label_version`, `label_type`, `label_status`, `observation_time`, `performance_end_time`, `reject_inference_flag`, `del_flag`) VALUES (910000000000009704, 910000000000009604, 910000000000010804, 'TEST_Y_CODE_5', 'TEST_Y_VERSION_5', 5, 'INDETERMINATE', 'IMMATURE', '2026-01-01 04:00:00', '2026-01-08 00:00:04', 'N', '0');
INSERT INTO `risk_sample_label` (`label_id`, `sample_id`, `y_def_id`, `y_code`, `y_version`, `label_version`, `label_type`, `label_status`, `observation_time`, `performance_end_time`, `reject_inference_flag`, `del_flag`) VALUES (910000000000009705, 910000000000009605, 910000000000010805, 'TEST_Y_CODE_6', 'TEST_Y_VERSION_6', 6, 'INDETERMINATE', 'IMMATURE', '2026-01-01 05:00:00', '2026-01-08 00:00:05', 'N', '0');
INSERT INTO `risk_sample_label` (`label_id`, `sample_id`, `y_def_id`, `y_code`, `y_version`, `label_version`, `label_type`, `label_status`, `observation_time`, `performance_end_time`, `reject_inference_flag`, `del_flag`) VALUES (910000000000009706, 910000000000009606, 910000000000010806, 'TEST_Y_CODE_7', 'TEST_Y_VERSION_7', 7, 'INDETERMINATE', 'IMMATURE', '2026-01-01 06:00:00', '2026-01-08 00:00:06', 'N', '0');
INSERT INTO `risk_sample_label` (`label_id`, `sample_id`, `y_def_id`, `y_code`, `y_version`, `label_version`, `label_type`, `label_status`, `observation_time`, `performance_end_time`, `reject_inference_flag`, `del_flag`) VALUES (910000000000009707, 910000000000009607, 910000000000010807, 'TEST_Y_CODE_8', 'TEST_Y_VERSION_8', 8, 'INDETERMINATE', 'IMMATURE', '2026-01-01 07:00:00', '2026-01-08 00:00:07', 'N', '0');
INSERT INTO `risk_sample_label` (`label_id`, `sample_id`, `y_def_id`, `y_code`, `y_version`, `label_version`, `label_type`, `label_status`, `observation_time`, `performance_end_time`, `reject_inference_flag`, `del_flag`) VALUES (910000000000009708, 910000000000009608, 910000000000010808, 'TEST_Y_CODE_9', 'TEST_Y_VERSION_9', 9, 'INDETERMINATE', 'IMMATURE', '2026-01-01 08:00:00', '2026-01-08 00:00:08', 'N', '0');
INSERT INTO `risk_sample_label` (`label_id`, `sample_id`, `y_def_id`, `y_code`, `y_version`, `label_version`, `label_type`, `label_status`, `observation_time`, `performance_end_time`, `reject_inference_flag`, `del_flag`) VALUES (910000000000009709, 910000000000009609, 910000000000010809, 'TEST_Y_CODE_10', 'TEST_Y_VERSION_10', 10, 'INDETERMINATE', 'IMMATURE', '2026-01-01 09:00:00', '2026-01-08 00:00:09', 'N', '0');

-- risk_strategy (10 test rows)
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `strategy_status`, `del_flag`) VALUES (910000000000009800, 'TEST_STRATEGY_CODE_1', 'TEST_STRATEGY_NAME_1', 'TEST_SCENE_CODE_1', 'RULE_SET', 'DRAFT', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `strategy_status`, `del_flag`) VALUES (910000000000009801, 'TEST_STRATEGY_CODE_2', 'TEST_STRATEGY_NAME_2', 'TEST_SCENE_CODE_2', 'RULE_SET', 'DRAFT', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `strategy_status`, `del_flag`) VALUES (910000000000009802, 'TEST_STRATEGY_CODE_3', 'TEST_STRATEGY_NAME_3', 'TEST_SCENE_CODE_3', 'RULE_SET', 'DRAFT', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `strategy_status`, `del_flag`) VALUES (910000000000009803, 'TEST_STRATEGY_CODE_4', 'TEST_STRATEGY_NAME_4', 'TEST_SCENE_CODE_4', 'RULE_SET', 'DRAFT', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `strategy_status`, `del_flag`) VALUES (910000000000009804, 'TEST_STRATEGY_CODE_5', 'TEST_STRATEGY_NAME_5', 'TEST_SCENE_CODE_5', 'RULE_SET', 'DRAFT', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `strategy_status`, `del_flag`) VALUES (910000000000009805, 'TEST_STRATEGY_CODE_6', 'TEST_STRATEGY_NAME_6', 'TEST_SCENE_CODE_6', 'RULE_SET', 'DRAFT', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `strategy_status`, `del_flag`) VALUES (910000000000009806, 'TEST_STRATEGY_CODE_7', 'TEST_STRATEGY_NAME_7', 'TEST_SCENE_CODE_7', 'RULE_SET', 'DRAFT', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `strategy_status`, `del_flag`) VALUES (910000000000009807, 'TEST_STRATEGY_CODE_8', 'TEST_STRATEGY_NAME_8', 'TEST_SCENE_CODE_8', 'RULE_SET', 'DRAFT', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `strategy_status`, `del_flag`) VALUES (910000000000009808, 'TEST_STRATEGY_CODE_9', 'TEST_STRATEGY_NAME_9', 'TEST_SCENE_CODE_9', 'RULE_SET', 'DRAFT', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `strategy_status`, `del_flag`) VALUES (910000000000009809, 'TEST_STRATEGY_CODE_10', 'TEST_STRATEGY_NAME_10', 'TEST_SCENE_CODE_10', 'RULE_SET', 'DRAFT', '0');

-- risk_strategy_node (10 test rows)
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_status`, `del_flag`) VALUES (910000000000009900, 910000000000010100, 'TEST_NODE_CODE_1', 'TEST_NODE_NAME_1', 'RULE_SET', 'ENABLED', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_status`, `del_flag`) VALUES (910000000000009901, 910000000000010101, 'TEST_NODE_CODE_2', 'TEST_NODE_NAME_2', 'RULE_SET', 'ENABLED', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_status`, `del_flag`) VALUES (910000000000009902, 910000000000010102, 'TEST_NODE_CODE_3', 'TEST_NODE_NAME_3', 'RULE_SET', 'ENABLED', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_status`, `del_flag`) VALUES (910000000000009903, 910000000000010103, 'TEST_NODE_CODE_4', 'TEST_NODE_NAME_4', 'RULE_SET', 'ENABLED', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_status`, `del_flag`) VALUES (910000000000009904, 910000000000010104, 'TEST_NODE_CODE_5', 'TEST_NODE_NAME_5', 'RULE_SET', 'ENABLED', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_status`, `del_flag`) VALUES (910000000000009905, 910000000000010105, 'TEST_NODE_CODE_6', 'TEST_NODE_NAME_6', 'RULE_SET', 'ENABLED', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_status`, `del_flag`) VALUES (910000000000009906, 910000000000010106, 'TEST_NODE_CODE_7', 'TEST_NODE_NAME_7', 'RULE_SET', 'ENABLED', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_status`, `del_flag`) VALUES (910000000000009907, 910000000000010107, 'TEST_NODE_CODE_8', 'TEST_NODE_NAME_8', 'RULE_SET', 'ENABLED', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_status`, `del_flag`) VALUES (910000000000009908, 910000000000010108, 'TEST_NODE_CODE_9', 'TEST_NODE_NAME_9', 'RULE_SET', 'ENABLED', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_status`, `del_flag`) VALUES (910000000000009909, 910000000000010109, 'TEST_NODE_CODE_10', 'TEST_NODE_NAME_10', 'RULE_SET', 'ENABLED', '0');

-- risk_strategy_release (10 test rows)
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `product_id`, `channel`, `approval_status`, `release_status`, `del_flag`) VALUES (910000000000010000, 'TEST_RELEASE_NO_1', 910000000000009800, 910000000000010100, 'TEST_SCENE_CODE_1', 'NEW', 910000000000004000, 'SPEI', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `product_id`, `channel`, `approval_status`, `release_status`, `del_flag`) VALUES (910000000000010001, 'TEST_RELEASE_NO_2', 910000000000009801, 910000000000010101, 'TEST_SCENE_CODE_2', 'NEW', 910000000000004001, 'SPEI', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `product_id`, `channel`, `approval_status`, `release_status`, `del_flag`) VALUES (910000000000010002, 'TEST_RELEASE_NO_3', 910000000000009802, 910000000000010102, 'TEST_SCENE_CODE_3', 'NEW', 910000000000004002, 'SPEI', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `product_id`, `channel`, `approval_status`, `release_status`, `del_flag`) VALUES (910000000000010003, 'TEST_RELEASE_NO_4', 910000000000009803, 910000000000010103, 'TEST_SCENE_CODE_4', 'NEW', 910000000000004003, 'SPEI', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `product_id`, `channel`, `approval_status`, `release_status`, `del_flag`) VALUES (910000000000010004, 'TEST_RELEASE_NO_5', 910000000000009804, 910000000000010104, 'TEST_SCENE_CODE_5', 'NEW', 910000000000004004, 'SPEI', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `product_id`, `channel`, `approval_status`, `release_status`, `del_flag`) VALUES (910000000000010005, 'TEST_RELEASE_NO_6', 910000000000009805, 910000000000010105, 'TEST_SCENE_CODE_6', 'NEW', 910000000000004005, 'SPEI', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `product_id`, `channel`, `approval_status`, `release_status`, `del_flag`) VALUES (910000000000010006, 'TEST_RELEASE_NO_7', 910000000000009806, 910000000000010106, 'TEST_SCENE_CODE_7', 'NEW', 910000000000004006, 'SPEI', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `product_id`, `channel`, `approval_status`, `release_status`, `del_flag`) VALUES (910000000000010007, 'TEST_RELEASE_NO_8', 910000000000009807, 910000000000010107, 'TEST_SCENE_CODE_8', 'NEW', 910000000000004007, 'SPEI', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `product_id`, `channel`, `approval_status`, `release_status`, `del_flag`) VALUES (910000000000010008, 'TEST_RELEASE_NO_9', 910000000000009808, 910000000000010108, 'TEST_SCENE_CODE_9', 'NEW', 910000000000004008, 'SPEI', 'PENDING', 'PENDING', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `product_id`, `channel`, `approval_status`, `release_status`, `del_flag`) VALUES (910000000000010009, 'TEST_RELEASE_NO_10', 910000000000009809, 910000000000010109, 'TEST_SCENE_CODE_10', 'NEW', 910000000000004009, 'SPEI', 'PENDING', 'PENDING', '0');

-- risk_strategy_version (10 test rows)
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `engine_version`, `variable_set_id`, `static_check_status`, `dependency_check_status`, `regression_status`, `del_flag`) VALUES (910000000000010100, 910000000000009800, 'TEST_VERSION_NO_1', 'DRAFT', 'TEST_ENGINE_VERSION_1', 910000000000010500, 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `engine_version`, `variable_set_id`, `static_check_status`, `dependency_check_status`, `regression_status`, `del_flag`) VALUES (910000000000010101, 910000000000009801, 'TEST_VERSION_NO_2', 'DRAFT', 'TEST_ENGINE_VERSION_2', 910000000000010501, 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `engine_version`, `variable_set_id`, `static_check_status`, `dependency_check_status`, `regression_status`, `del_flag`) VALUES (910000000000010102, 910000000000009802, 'TEST_VERSION_NO_3', 'DRAFT', 'TEST_ENGINE_VERSION_3', 910000000000010502, 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `engine_version`, `variable_set_id`, `static_check_status`, `dependency_check_status`, `regression_status`, `del_flag`) VALUES (910000000000010103, 910000000000009803, 'TEST_VERSION_NO_4', 'DRAFT', 'TEST_ENGINE_VERSION_4', 910000000000010503, 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `engine_version`, `variable_set_id`, `static_check_status`, `dependency_check_status`, `regression_status`, `del_flag`) VALUES (910000000000010104, 910000000000009804, 'TEST_VERSION_NO_5', 'DRAFT', 'TEST_ENGINE_VERSION_5', 910000000000010504, 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `engine_version`, `variable_set_id`, `static_check_status`, `dependency_check_status`, `regression_status`, `del_flag`) VALUES (910000000000010105, 910000000000009805, 'TEST_VERSION_NO_6', 'DRAFT', 'TEST_ENGINE_VERSION_6', 910000000000010505, 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `engine_version`, `variable_set_id`, `static_check_status`, `dependency_check_status`, `regression_status`, `del_flag`) VALUES (910000000000010106, 910000000000009806, 'TEST_VERSION_NO_7', 'DRAFT', 'TEST_ENGINE_VERSION_7', 910000000000010506, 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `engine_version`, `variable_set_id`, `static_check_status`, `dependency_check_status`, `regression_status`, `del_flag`) VALUES (910000000000010107, 910000000000009807, 'TEST_VERSION_NO_8', 'DRAFT', 'TEST_ENGINE_VERSION_8', 910000000000010507, 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `engine_version`, `variable_set_id`, `static_check_status`, `dependency_check_status`, `regression_status`, `del_flag`) VALUES (910000000000010108, 910000000000009808, 'TEST_VERSION_NO_9', 'DRAFT', 'TEST_ENGINE_VERSION_9', 910000000000010508, 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `engine_version`, `variable_set_id`, `static_check_status`, `dependency_check_status`, `regression_status`, `del_flag`) VALUES (910000000000010109, 910000000000009809, 'TEST_VERSION_NO_10', 'DRAFT', 'TEST_ENGINE_VERSION_10', 910000000000010509, 'NOT_RUN', 'NOT_RUN', 'NOT_RUN', '0');

-- risk_variable (10 test rows)
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `variable_status`, `del_flag`) VALUES (910000000000010200, 'TEST_VARIABLE_CODE_1', 'TEST_VARIABLE_NAME_1', 'TEST_BUSINESS_DEFINITION_1', 'STRING', 'CONTEXT', 'DRAFT', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `variable_status`, `del_flag`) VALUES (910000000000010201, 'TEST_VARIABLE_CODE_2', 'TEST_VARIABLE_NAME_2', 'TEST_BUSINESS_DEFINITION_2', 'STRING', 'CONTEXT', 'DRAFT', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `variable_status`, `del_flag`) VALUES (910000000000010202, 'TEST_VARIABLE_CODE_3', 'TEST_VARIABLE_NAME_3', 'TEST_BUSINESS_DEFINITION_3', 'STRING', 'CONTEXT', 'DRAFT', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `variable_status`, `del_flag`) VALUES (910000000000010203, 'TEST_VARIABLE_CODE_4', 'TEST_VARIABLE_NAME_4', 'TEST_BUSINESS_DEFINITION_4', 'STRING', 'CONTEXT', 'DRAFT', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `variable_status`, `del_flag`) VALUES (910000000000010204, 'TEST_VARIABLE_CODE_5', 'TEST_VARIABLE_NAME_5', 'TEST_BUSINESS_DEFINITION_5', 'STRING', 'CONTEXT', 'DRAFT', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `variable_status`, `del_flag`) VALUES (910000000000010205, 'TEST_VARIABLE_CODE_6', 'TEST_VARIABLE_NAME_6', 'TEST_BUSINESS_DEFINITION_6', 'STRING', 'CONTEXT', 'DRAFT', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `variable_status`, `del_flag`) VALUES (910000000000010206, 'TEST_VARIABLE_CODE_7', 'TEST_VARIABLE_NAME_7', 'TEST_BUSINESS_DEFINITION_7', 'STRING', 'CONTEXT', 'DRAFT', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `variable_status`, `del_flag`) VALUES (910000000000010207, 'TEST_VARIABLE_CODE_8', 'TEST_VARIABLE_NAME_8', 'TEST_BUSINESS_DEFINITION_8', 'STRING', 'CONTEXT', 'DRAFT', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `variable_status`, `del_flag`) VALUES (910000000000010208, 'TEST_VARIABLE_CODE_9', 'TEST_VARIABLE_NAME_9', 'TEST_BUSINESS_DEFINITION_9', 'STRING', 'CONTEXT', 'DRAFT', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `variable_status`, `del_flag`) VALUES (910000000000010209, 'TEST_VARIABLE_CODE_10', 'TEST_VARIABLE_NAME_10', 'TEST_BUSINESS_DEFINITION_10', 'STRING', 'CONTEXT', 'DRAFT', '0');

-- risk_variable_lineage (10 test rows)
INSERT INTO `risk_variable_lineage` (`lineage_id`, `variable_version_id`, `source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`, `relation_type`, `del_flag`) VALUES (910000000000010300, 910000000000010700, 'DATASOURCE', 'TEST_SOURCE_CODE_1', 'TEST_SOURCE_VERSION_1', 'VARIABLE', 'TEST_TARGET_CODE_1', 'TEST_TARGET_VERSION_1', 'INPUT', '0');
INSERT INTO `risk_variable_lineage` (`lineage_id`, `variable_version_id`, `source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`, `relation_type`, `del_flag`) VALUES (910000000000010301, 910000000000010701, 'DATASOURCE', 'TEST_SOURCE_CODE_2', 'TEST_SOURCE_VERSION_2', 'VARIABLE', 'TEST_TARGET_CODE_2', 'TEST_TARGET_VERSION_2', 'INPUT', '0');
INSERT INTO `risk_variable_lineage` (`lineage_id`, `variable_version_id`, `source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`, `relation_type`, `del_flag`) VALUES (910000000000010302, 910000000000010702, 'DATASOURCE', 'TEST_SOURCE_CODE_3', 'TEST_SOURCE_VERSION_3', 'VARIABLE', 'TEST_TARGET_CODE_3', 'TEST_TARGET_VERSION_3', 'INPUT', '0');
INSERT INTO `risk_variable_lineage` (`lineage_id`, `variable_version_id`, `source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`, `relation_type`, `del_flag`) VALUES (910000000000010303, 910000000000010703, 'DATASOURCE', 'TEST_SOURCE_CODE_4', 'TEST_SOURCE_VERSION_4', 'VARIABLE', 'TEST_TARGET_CODE_4', 'TEST_TARGET_VERSION_4', 'INPUT', '0');
INSERT INTO `risk_variable_lineage` (`lineage_id`, `variable_version_id`, `source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`, `relation_type`, `del_flag`) VALUES (910000000000010304, 910000000000010704, 'DATASOURCE', 'TEST_SOURCE_CODE_5', 'TEST_SOURCE_VERSION_5', 'VARIABLE', 'TEST_TARGET_CODE_5', 'TEST_TARGET_VERSION_5', 'INPUT', '0');
INSERT INTO `risk_variable_lineage` (`lineage_id`, `variable_version_id`, `source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`, `relation_type`, `del_flag`) VALUES (910000000000010305, 910000000000010705, 'DATASOURCE', 'TEST_SOURCE_CODE_6', 'TEST_SOURCE_VERSION_6', 'VARIABLE', 'TEST_TARGET_CODE_6', 'TEST_TARGET_VERSION_6', 'INPUT', '0');
INSERT INTO `risk_variable_lineage` (`lineage_id`, `variable_version_id`, `source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`, `relation_type`, `del_flag`) VALUES (910000000000010306, 910000000000010706, 'DATASOURCE', 'TEST_SOURCE_CODE_7', 'TEST_SOURCE_VERSION_7', 'VARIABLE', 'TEST_TARGET_CODE_7', 'TEST_TARGET_VERSION_7', 'INPUT', '0');
INSERT INTO `risk_variable_lineage` (`lineage_id`, `variable_version_id`, `source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`, `relation_type`, `del_flag`) VALUES (910000000000010307, 910000000000010707, 'DATASOURCE', 'TEST_SOURCE_CODE_8', 'TEST_SOURCE_VERSION_8', 'VARIABLE', 'TEST_TARGET_CODE_8', 'TEST_TARGET_VERSION_8', 'INPUT', '0');
INSERT INTO `risk_variable_lineage` (`lineage_id`, `variable_version_id`, `source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`, `relation_type`, `del_flag`) VALUES (910000000000010308, 910000000000010708, 'DATASOURCE', 'TEST_SOURCE_CODE_9', 'TEST_SOURCE_VERSION_9', 'VARIABLE', 'TEST_TARGET_CODE_9', 'TEST_TARGET_VERSION_9', 'INPUT', '0');
INSERT INTO `risk_variable_lineage` (`lineage_id`, `variable_version_id`, `source_type`, `source_code`, `source_version`, `target_type`, `target_code`, `target_version`, `relation_type`, `del_flag`) VALUES (910000000000010309, 910000000000010709, 'DATASOURCE', 'TEST_SOURCE_CODE_10', 'TEST_SOURCE_VERSION_10', 'VARIABLE', 'TEST_TARGET_CODE_10', 'TEST_TARGET_VERSION_10', 'INPUT', '0');

-- risk_variable_offline_value (10 test rows)
INSERT INTO `risk_variable_offline_value` (`offline_value_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `subject_type`, `subject_key`, `batch_no`, `data_version`, `buffer_slot`, `event_time`, `available_time`, `quality_status`, `del_flag`) VALUES (910000000000010400, 910000000000010200, 910000000000010700, 'TEST_VARIABLE_CODE_1', 'TEST_VARIABLE_VERSION_1', 'CUSTOMER', 'TEST_SUBJECT_KEY_1', 'TEST_BATCH_NO_1', 'TEST_DATA_VERSION_1', 'A', '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'NORMAL', '0');
INSERT INTO `risk_variable_offline_value` (`offline_value_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `subject_type`, `subject_key`, `batch_no`, `data_version`, `buffer_slot`, `event_time`, `available_time`, `quality_status`, `del_flag`) VALUES (910000000000010401, 910000000000010201, 910000000000010701, 'TEST_VARIABLE_CODE_2', 'TEST_VARIABLE_VERSION_2', 'CUSTOMER', 'TEST_SUBJECT_KEY_2', 'TEST_BATCH_NO_2', 'TEST_DATA_VERSION_2', 'A', '2026-01-01 01:00:00', '2026-01-01 01:00:00', 'NORMAL', '0');
INSERT INTO `risk_variable_offline_value` (`offline_value_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `subject_type`, `subject_key`, `batch_no`, `data_version`, `buffer_slot`, `event_time`, `available_time`, `quality_status`, `del_flag`) VALUES (910000000000010402, 910000000000010202, 910000000000010702, 'TEST_VARIABLE_CODE_3', 'TEST_VARIABLE_VERSION_3', 'CUSTOMER', 'TEST_SUBJECT_KEY_3', 'TEST_BATCH_NO_3', 'TEST_DATA_VERSION_3', 'A', '2026-01-01 02:00:00', '2026-01-01 02:00:00', 'NORMAL', '0');
INSERT INTO `risk_variable_offline_value` (`offline_value_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `subject_type`, `subject_key`, `batch_no`, `data_version`, `buffer_slot`, `event_time`, `available_time`, `quality_status`, `del_flag`) VALUES (910000000000010403, 910000000000010203, 910000000000010703, 'TEST_VARIABLE_CODE_4', 'TEST_VARIABLE_VERSION_4', 'CUSTOMER', 'TEST_SUBJECT_KEY_4', 'TEST_BATCH_NO_4', 'TEST_DATA_VERSION_4', 'A', '2026-01-01 03:00:00', '2026-01-01 03:00:00', 'NORMAL', '0');
INSERT INTO `risk_variable_offline_value` (`offline_value_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `subject_type`, `subject_key`, `batch_no`, `data_version`, `buffer_slot`, `event_time`, `available_time`, `quality_status`, `del_flag`) VALUES (910000000000010404, 910000000000010204, 910000000000010704, 'TEST_VARIABLE_CODE_5', 'TEST_VARIABLE_VERSION_5', 'CUSTOMER', 'TEST_SUBJECT_KEY_5', 'TEST_BATCH_NO_5', 'TEST_DATA_VERSION_5', 'A', '2026-01-01 04:00:00', '2026-01-01 04:00:00', 'NORMAL', '0');
INSERT INTO `risk_variable_offline_value` (`offline_value_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `subject_type`, `subject_key`, `batch_no`, `data_version`, `buffer_slot`, `event_time`, `available_time`, `quality_status`, `del_flag`) VALUES (910000000000010405, 910000000000010205, 910000000000010705, 'TEST_VARIABLE_CODE_6', 'TEST_VARIABLE_VERSION_6', 'CUSTOMER', 'TEST_SUBJECT_KEY_6', 'TEST_BATCH_NO_6', 'TEST_DATA_VERSION_6', 'A', '2026-01-01 05:00:00', '2026-01-01 05:00:00', 'NORMAL', '0');
INSERT INTO `risk_variable_offline_value` (`offline_value_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `subject_type`, `subject_key`, `batch_no`, `data_version`, `buffer_slot`, `event_time`, `available_time`, `quality_status`, `del_flag`) VALUES (910000000000010406, 910000000000010206, 910000000000010706, 'TEST_VARIABLE_CODE_7', 'TEST_VARIABLE_VERSION_7', 'CUSTOMER', 'TEST_SUBJECT_KEY_7', 'TEST_BATCH_NO_7', 'TEST_DATA_VERSION_7', 'A', '2026-01-01 06:00:00', '2026-01-01 06:00:00', 'NORMAL', '0');
INSERT INTO `risk_variable_offline_value` (`offline_value_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `subject_type`, `subject_key`, `batch_no`, `data_version`, `buffer_slot`, `event_time`, `available_time`, `quality_status`, `del_flag`) VALUES (910000000000010407, 910000000000010207, 910000000000010707, 'TEST_VARIABLE_CODE_8', 'TEST_VARIABLE_VERSION_8', 'CUSTOMER', 'TEST_SUBJECT_KEY_8', 'TEST_BATCH_NO_8', 'TEST_DATA_VERSION_8', 'A', '2026-01-01 07:00:00', '2026-01-01 07:00:00', 'NORMAL', '0');
INSERT INTO `risk_variable_offline_value` (`offline_value_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `subject_type`, `subject_key`, `batch_no`, `data_version`, `buffer_slot`, `event_time`, `available_time`, `quality_status`, `del_flag`) VALUES (910000000000010408, 910000000000010208, 910000000000010708, 'TEST_VARIABLE_CODE_9', 'TEST_VARIABLE_VERSION_9', 'CUSTOMER', 'TEST_SUBJECT_KEY_9', 'TEST_BATCH_NO_9', 'TEST_DATA_VERSION_9', 'A', '2026-01-01 08:00:00', '2026-01-01 08:00:00', 'NORMAL', '0');
INSERT INTO `risk_variable_offline_value` (`offline_value_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `subject_type`, `subject_key`, `batch_no`, `data_version`, `buffer_slot`, `event_time`, `available_time`, `quality_status`, `del_flag`) VALUES (910000000000010409, 910000000000010209, 910000000000010709, 'TEST_VARIABLE_CODE_10', 'TEST_VARIABLE_VERSION_10', 'CUSTOMER', 'TEST_SUBJECT_KEY_10', 'TEST_BATCH_NO_10', 'TEST_DATA_VERSION_10', 'A', '2026-01-01 09:00:00', '2026-01-01 09:00:00', 'NORMAL', '0');

-- risk_variable_set (10 test rows)
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `version_status`, `del_flag`) VALUES (910000000000010500, 'TEST_SET_CODE_1', 'TEST_SET_NAME_1', 'TEST_VERSION_NO_1', 'TEST_PURPOSE_1', 'DRAFT', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `version_status`, `del_flag`) VALUES (910000000000010501, 'TEST_SET_CODE_2', 'TEST_SET_NAME_2', 'TEST_VERSION_NO_2', 'TEST_PURPOSE_2', 'DRAFT', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `version_status`, `del_flag`) VALUES (910000000000010502, 'TEST_SET_CODE_3', 'TEST_SET_NAME_3', 'TEST_VERSION_NO_3', 'TEST_PURPOSE_3', 'DRAFT', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `version_status`, `del_flag`) VALUES (910000000000010503, 'TEST_SET_CODE_4', 'TEST_SET_NAME_4', 'TEST_VERSION_NO_4', 'TEST_PURPOSE_4', 'DRAFT', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `version_status`, `del_flag`) VALUES (910000000000010504, 'TEST_SET_CODE_5', 'TEST_SET_NAME_5', 'TEST_VERSION_NO_5', 'TEST_PURPOSE_5', 'DRAFT', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `version_status`, `del_flag`) VALUES (910000000000010505, 'TEST_SET_CODE_6', 'TEST_SET_NAME_6', 'TEST_VERSION_NO_6', 'TEST_PURPOSE_6', 'DRAFT', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `version_status`, `del_flag`) VALUES (910000000000010506, 'TEST_SET_CODE_7', 'TEST_SET_NAME_7', 'TEST_VERSION_NO_7', 'TEST_PURPOSE_7', 'DRAFT', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `version_status`, `del_flag`) VALUES (910000000000010507, 'TEST_SET_CODE_8', 'TEST_SET_NAME_8', 'TEST_VERSION_NO_8', 'TEST_PURPOSE_8', 'DRAFT', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `version_status`, `del_flag`) VALUES (910000000000010508, 'TEST_SET_CODE_9', 'TEST_SET_NAME_9', 'TEST_VERSION_NO_9', 'TEST_PURPOSE_9', 'DRAFT', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `version_status`, `del_flag`) VALUES (910000000000010509, 'TEST_SET_CODE_10', 'TEST_SET_NAME_10', 'TEST_VERSION_NO_10', 'TEST_PURPOSE_10', 'DRAFT', '0');

-- risk_variable_set_item (10 test rows)
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `required_flag`, `del_flag`) VALUES (910000000000010600, 910000000000010500, 910000000000010200, 910000000000010700, 'TEST_VARIABLE_CODE_1', 'TEST_VARIABLE_VERSION_1', 'N', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `required_flag`, `del_flag`) VALUES (910000000000010601, 910000000000010501, 910000000000010201, 910000000000010701, 'TEST_VARIABLE_CODE_2', 'TEST_VARIABLE_VERSION_2', 'N', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `required_flag`, `del_flag`) VALUES (910000000000010602, 910000000000010502, 910000000000010202, 910000000000010702, 'TEST_VARIABLE_CODE_3', 'TEST_VARIABLE_VERSION_3', 'N', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `required_flag`, `del_flag`) VALUES (910000000000010603, 910000000000010503, 910000000000010203, 910000000000010703, 'TEST_VARIABLE_CODE_4', 'TEST_VARIABLE_VERSION_4', 'N', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `required_flag`, `del_flag`) VALUES (910000000000010604, 910000000000010504, 910000000000010204, 910000000000010704, 'TEST_VARIABLE_CODE_5', 'TEST_VARIABLE_VERSION_5', 'N', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `required_flag`, `del_flag`) VALUES (910000000000010605, 910000000000010505, 910000000000010205, 910000000000010705, 'TEST_VARIABLE_CODE_6', 'TEST_VARIABLE_VERSION_6', 'N', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `required_flag`, `del_flag`) VALUES (910000000000010606, 910000000000010506, 910000000000010206, 910000000000010706, 'TEST_VARIABLE_CODE_7', 'TEST_VARIABLE_VERSION_7', 'N', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `required_flag`, `del_flag`) VALUES (910000000000010607, 910000000000010507, 910000000000010207, 910000000000010707, 'TEST_VARIABLE_CODE_8', 'TEST_VARIABLE_VERSION_8', 'N', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `required_flag`, `del_flag`) VALUES (910000000000010608, 910000000000010508, 910000000000010208, 910000000000010708, 'TEST_VARIABLE_CODE_9', 'TEST_VARIABLE_VERSION_9', 'N', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `required_flag`, `del_flag`) VALUES (910000000000010609, 910000000000010509, 910000000000010209, 910000000000010709, 'TEST_VARIABLE_CODE_10', 'TEST_VARIABLE_VERSION_10', 'N', '0');

-- risk_variable_version (10 test rows)
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `data_type`, `window_type`, `engine_version`, `version_status`, `validation_status`, `del_flag`) VALUES (910000000000010700, 910000000000010200, 'TEST_VERSION_NO_1', 'CONTEXT', 'STRING', 'NONE', 'TEST_ENGINE_VERSION_1', 'DRAFT', 'NOT_RUN', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `data_type`, `window_type`, `engine_version`, `version_status`, `validation_status`, `del_flag`) VALUES (910000000000010701, 910000000000010201, 'TEST_VERSION_NO_2', 'CONTEXT', 'STRING', 'NONE', 'TEST_ENGINE_VERSION_2', 'DRAFT', 'NOT_RUN', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `data_type`, `window_type`, `engine_version`, `version_status`, `validation_status`, `del_flag`) VALUES (910000000000010702, 910000000000010202, 'TEST_VERSION_NO_3', 'CONTEXT', 'STRING', 'NONE', 'TEST_ENGINE_VERSION_3', 'DRAFT', 'NOT_RUN', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `data_type`, `window_type`, `engine_version`, `version_status`, `validation_status`, `del_flag`) VALUES (910000000000010703, 910000000000010203, 'TEST_VERSION_NO_4', 'CONTEXT', 'STRING', 'NONE', 'TEST_ENGINE_VERSION_4', 'DRAFT', 'NOT_RUN', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `data_type`, `window_type`, `engine_version`, `version_status`, `validation_status`, `del_flag`) VALUES (910000000000010704, 910000000000010204, 'TEST_VERSION_NO_5', 'CONTEXT', 'STRING', 'NONE', 'TEST_ENGINE_VERSION_5', 'DRAFT', 'NOT_RUN', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `data_type`, `window_type`, `engine_version`, `version_status`, `validation_status`, `del_flag`) VALUES (910000000000010705, 910000000000010205, 'TEST_VERSION_NO_6', 'CONTEXT', 'STRING', 'NONE', 'TEST_ENGINE_VERSION_6', 'DRAFT', 'NOT_RUN', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `data_type`, `window_type`, `engine_version`, `version_status`, `validation_status`, `del_flag`) VALUES (910000000000010706, 910000000000010206, 'TEST_VERSION_NO_7', 'CONTEXT', 'STRING', 'NONE', 'TEST_ENGINE_VERSION_7', 'DRAFT', 'NOT_RUN', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `data_type`, `window_type`, `engine_version`, `version_status`, `validation_status`, `del_flag`) VALUES (910000000000010707, 910000000000010207, 'TEST_VERSION_NO_8', 'CONTEXT', 'STRING', 'NONE', 'TEST_ENGINE_VERSION_8', 'DRAFT', 'NOT_RUN', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `data_type`, `window_type`, `engine_version`, `version_status`, `validation_status`, `del_flag`) VALUES (910000000000010708, 910000000000010208, 'TEST_VERSION_NO_9', 'CONTEXT', 'STRING', 'NONE', 'TEST_ENGINE_VERSION_9', 'DRAFT', 'NOT_RUN', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `data_type`, `window_type`, `engine_version`, `version_status`, `validation_status`, `del_flag`) VALUES (910000000000010709, 910000000000010209, 'TEST_VERSION_NO_10', 'CONTEXT', 'STRING', 'NONE', 'TEST_ENGINE_VERSION_10', 'DRAFT', 'NOT_RUN', '0');

-- risk_y_def (10 test rows)
INSERT INTO `risk_y_def` (`y_def_id`, `y_code`, `y_name`, `version_no`, `business_definition`, `performance_days`, `y_status`, `del_flag`) VALUES (910000000000010800, 'TEST_Y_CODE_1', 'TEST_Y_NAME_1', 'TEST_VERSION_NO_1', 'TEST_BUSINESS_DEFINITION_1', 1, 'DRAFT', '0');
INSERT INTO `risk_y_def` (`y_def_id`, `y_code`, `y_name`, `version_no`, `business_definition`, `performance_days`, `y_status`, `del_flag`) VALUES (910000000000010801, 'TEST_Y_CODE_2', 'TEST_Y_NAME_2', 'TEST_VERSION_NO_2', 'TEST_BUSINESS_DEFINITION_2', 2, 'DRAFT', '0');
INSERT INTO `risk_y_def` (`y_def_id`, `y_code`, `y_name`, `version_no`, `business_definition`, `performance_days`, `y_status`, `del_flag`) VALUES (910000000000010802, 'TEST_Y_CODE_3', 'TEST_Y_NAME_3', 'TEST_VERSION_NO_3', 'TEST_BUSINESS_DEFINITION_3', 3, 'DRAFT', '0');
INSERT INTO `risk_y_def` (`y_def_id`, `y_code`, `y_name`, `version_no`, `business_definition`, `performance_days`, `y_status`, `del_flag`) VALUES (910000000000010803, 'TEST_Y_CODE_4', 'TEST_Y_NAME_4', 'TEST_VERSION_NO_4', 'TEST_BUSINESS_DEFINITION_4', 4, 'DRAFT', '0');
INSERT INTO `risk_y_def` (`y_def_id`, `y_code`, `y_name`, `version_no`, `business_definition`, `performance_days`, `y_status`, `del_flag`) VALUES (910000000000010804, 'TEST_Y_CODE_5', 'TEST_Y_NAME_5', 'TEST_VERSION_NO_5', 'TEST_BUSINESS_DEFINITION_5', 5, 'DRAFT', '0');
INSERT INTO `risk_y_def` (`y_def_id`, `y_code`, `y_name`, `version_no`, `business_definition`, `performance_days`, `y_status`, `del_flag`) VALUES (910000000000010805, 'TEST_Y_CODE_6', 'TEST_Y_NAME_6', 'TEST_VERSION_NO_6', 'TEST_BUSINESS_DEFINITION_6', 6, 'DRAFT', '0');
INSERT INTO `risk_y_def` (`y_def_id`, `y_code`, `y_name`, `version_no`, `business_definition`, `performance_days`, `y_status`, `del_flag`) VALUES (910000000000010806, 'TEST_Y_CODE_7', 'TEST_Y_NAME_7', 'TEST_VERSION_NO_7', 'TEST_BUSINESS_DEFINITION_7', 7, 'DRAFT', '0');
INSERT INTO `risk_y_def` (`y_def_id`, `y_code`, `y_name`, `version_no`, `business_definition`, `performance_days`, `y_status`, `del_flag`) VALUES (910000000000010807, 'TEST_Y_CODE_8', 'TEST_Y_NAME_8', 'TEST_VERSION_NO_8', 'TEST_BUSINESS_DEFINITION_8', 8, 'DRAFT', '0');
INSERT INTO `risk_y_def` (`y_def_id`, `y_code`, `y_name`, `version_no`, `business_definition`, `performance_days`, `y_status`, `del_flag`) VALUES (910000000000010808, 'TEST_Y_CODE_9', 'TEST_Y_NAME_9', 'TEST_VERSION_NO_9', 'TEST_BUSINESS_DEFINITION_9', 9, 'DRAFT', '0');
INSERT INTO `risk_y_def` (`y_def_id`, `y_code`, `y_name`, `version_no`, `business_definition`, `performance_days`, `y_status`, `del_flag`) VALUES (910000000000010809, 'TEST_Y_CODE_10', 'TEST_Y_NAME_10', 'TEST_VERSION_NO_10', 'TEST_BUSINESS_DEFINITION_10', 10, 'DRAFT', '0');


-- risk baseline strategies (CREDIT / LOAN; formal bootstrap data, not TEST rows)

INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `source_code`, `current_version`, `variable_status`, `owner_id`, `sensitive_level`, `create_time`, `del_flag`) VALUES (920000000000100001, 'applyAmount', '申请金额', '客户申请分期授信金额', 'NUMBER', 'CONTEXT', 'applyAmount', 'V1', 'ENABLED', 1, 'INTERNAL', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `source_code`, `current_version`, `variable_status`, `owner_id`, `sensitive_level`, `create_time`, `del_flag`) VALUES (920000000000100002, 'loanAmount', '用信金额', '客户申请分期用信金额', 'NUMBER', 'CONTEXT', 'loanAmount', 'V1', 'ENABLED', 1, 'INTERNAL', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `source_code`, `current_version`, `variable_status`, `owner_id`, `sensitive_level`, `create_time`, `del_flag`) VALUES (920000000000100003, 'riskAmountLimit', '风险额度上限', '风险策略允许的建议额度上限', 'NUMBER', 'CONTEXT', 'riskAmountLimit', 'V1', 'ENABLED', 1, 'INTERNAL', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `source_code`, `current_version`, `variable_status`, `owner_id`, `sensitive_level`, `create_time`, `del_flag`) VALUES (920000000000100004, 'baseRate', '基础利率', '产品配置的基础年利率', 'NUMBER', 'CONTEXT', 'baseRate', 'V1', 'ENABLED', 1, 'INTERNAL', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable` (`variable_id`, `variable_code`, `variable_name`, `business_definition`, `data_type`, `source_type`, `source_code`, `current_version`, `variable_status`, `owner_id`, `sensitive_level`, `create_time`, `del_flag`) VALUES (920000000000100005, 'riskPremium', '风险溢价', '风险策略附加溢价', 'NUMBER', 'CONTEXT', 'riskPremium', 'V1', 'ENABLED', 1, 'INTERNAL', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `source_code`, `data_type`, `calc_logic`, `window_type`, `engine_version`, `missing_policy`, `version_status`, `validation_status`, `validation_report`, `effective_time`, `del_flag`) VALUES (920000000000110001, 920000000000100001, 'V1', 'CONTEXT', 'applyAmount', 'NUMBER', '{}', 'NONE', 'ENGINE-1', 'FAIL', 'PUBLISHED', 'PASSED', '{"variableCode":"applyAmount","variableVersion":"V1","totalSamples":100,"differences":[],"nullRate":0,"staleRate":0,"outlierRate":0,"psi":0,"alerts":[],"gatePassed":true}', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `source_code`, `data_type`, `calc_logic`, `window_type`, `engine_version`, `missing_policy`, `version_status`, `validation_status`, `validation_report`, `effective_time`, `del_flag`) VALUES (920000000000110002, 920000000000100002, 'V1', 'CONTEXT', 'loanAmount', 'NUMBER', '{}', 'NONE', 'ENGINE-1', 'FAIL', 'PUBLISHED', 'PASSED', '{"variableCode":"loanAmount","variableVersion":"V1","totalSamples":100,"differences":[],"nullRate":0,"staleRate":0,"outlierRate":0,"psi":0,"alerts":[],"gatePassed":true}', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `source_code`, `data_type`, `calc_logic`, `window_type`, `engine_version`, `missing_policy`, `version_status`, `validation_status`, `validation_report`, `effective_time`, `del_flag`) VALUES (920000000000110003, 920000000000100003, 'V1', 'CONTEXT', 'riskAmountLimit', 'NUMBER', '{}', 'NONE', 'ENGINE-1', 'FAIL', 'PUBLISHED', 'PASSED', '{"variableCode":"riskAmountLimit","variableVersion":"V1","totalSamples":100,"differences":[],"nullRate":0,"staleRate":0,"outlierRate":0,"psi":0,"alerts":[],"gatePassed":true}', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `source_code`, `data_type`, `calc_logic`, `window_type`, `engine_version`, `missing_policy`, `version_status`, `validation_status`, `validation_report`, `effective_time`, `del_flag`) VALUES (920000000000110004, 920000000000100004, 'V1', 'CONTEXT', 'baseRate', 'NUMBER', '{}', 'NONE', 'ENGINE-1', 'FAIL', 'PUBLISHED', 'PASSED', '{"variableCode":"baseRate","variableVersion":"V1","totalSamples":100,"differences":[],"nullRate":0,"staleRate":0,"outlierRate":0,"psi":0,"alerts":[],"gatePassed":true}', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_version` (`variable_version_id`, `variable_id`, `version_no`, `source_type`, `source_code`, `data_type`, `calc_logic`, `window_type`, `engine_version`, `missing_policy`, `version_status`, `validation_status`, `validation_report`, `effective_time`, `del_flag`) VALUES (920000000000110005, 920000000000100005, 'V1', 'CONTEXT', 'riskPremium', 'NUMBER', '{}', 'NONE', 'ENGINE-1', 'FAIL', 'PUBLISHED', 'PASSED', '{"variableCode":"riskPremium","variableVersion":"V1","totalSamples":100,"differences":[],"nullRate":0,"staleRate":0,"outlierRate":0,"psi":0,"alerts":[],"gatePassed":true}', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `owner_id`, `version_status`, `artifact_hash`, `description`, `create_time`, `del_flag`) VALUES (920000000000120001, 'CREDIT_BASELINE_VS', '授信基线变量集', 'V1', 'STRATEGY', 1, 'PUBLISHED', 'f8978b3ed5043601aaad861619302e926be8a5c192dba36ca891bd1c85810424', '授信基线策略冻结变量集', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_set` (`variable_set_id`, `set_code`, `set_name`, `version_no`, `purpose`, `owner_id`, `version_status`, `artifact_hash`, `description`, `create_time`, `del_flag`) VALUES (920000000000120002, 'LOAN_BASELINE_VS', '用信基线变量集', 'V1', 'STRATEGY', 1, 'PUBLISHED', '6737c8e0a41f3593b529934d0641f090a62585a1ed5f8f6ea9a69a012436af30', '用信基线策略冻结变量集', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `alias_name`, `sort_no`, `required_flag`, `missing_policy`, `create_time`, `del_flag`) VALUES (920000000000130001, 920000000000120001, 920000000000100001, 920000000000110001, 'applyAmount', 'V1', '', 1, 'Y', 'FAIL', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `alias_name`, `sort_no`, `required_flag`, `missing_policy`, `create_time`, `del_flag`) VALUES (920000000000130002, 920000000000120001, 920000000000100003, 920000000000110003, 'riskAmountLimit', 'V1', '', 2, 'N', '', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `alias_name`, `sort_no`, `required_flag`, `missing_policy`, `create_time`, `del_flag`) VALUES (920000000000130003, 920000000000120001, 920000000000100004, 920000000000110004, 'baseRate', 'V1', '', 3, 'N', '', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `alias_name`, `sort_no`, `required_flag`, `missing_policy`, `create_time`, `del_flag`) VALUES (920000000000130004, 920000000000120001, 920000000000100005, 920000000000110005, 'riskPremium', 'V1', '', 4, 'N', '', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `alias_name`, `sort_no`, `required_flag`, `missing_policy`, `create_time`, `del_flag`) VALUES (920000000000130005, 920000000000120002, 920000000000100002, 920000000000110002, 'loanAmount', 'V1', '', 1, 'Y', 'FAIL', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `alias_name`, `sort_no`, `required_flag`, `missing_policy`, `create_time`, `del_flag`) VALUES (920000000000130006, 920000000000120002, 920000000000100003, 920000000000110003, 'riskAmountLimit', 'V1', '', 2, 'N', '', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `alias_name`, `sort_no`, `required_flag`, `missing_policy`, `create_time`, `del_flag`) VALUES (920000000000130007, 920000000000120002, 920000000000100004, 920000000000110004, 'baseRate', 'V1', '', 3, 'N', '', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_variable_set_item` (`item_id`, `variable_set_id`, `variable_id`, `variable_version_id`, `variable_code`, `variable_version`, `alias_name`, `sort_no`, `required_flag`, `missing_policy`, `create_time`, `del_flag`) VALUES (920000000000130008, 920000000000120002, 920000000000100005, 920000000000110005, 'riskPremium', 'V1', '', 4, 'N', '', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `current_version`, `current_release_id`, `owner_id`, `strategy_status`, `description`, `create_time`, `del_flag`) VALUES (920000000000140001, 'CREDIT_DEFAULT', '授信基线策略', 'CREDIT', 'DAG', 'V1', 920000000000160001, 1, 'ENABLED', '非生产基线策略：有效申请金额自动通过，上线前由风控人员替换或调整', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `scene_code`, `strategy_type`, `current_version`, `current_release_id`, `owner_id`, `strategy_status`, `description`, `create_time`, `del_flag`) VALUES (920000000000140002, 'LOAN_DEFAULT', '用信基线策略', 'LOAN', 'DAG', 'V1', 920000000000160002, 1, 'ENABLED', '非生产基线策略：有效用信金额自动通过，上线前由风控人员替换或调整', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `definition_json`, `artifact_uri`, `artifact_hash`, `engine_version`, `variable_set_id`, `variable_set_version`, `static_check_status`, `dependency_check_status`, `regression_status`, `change_summary`, `published_time`, `create_time`, `del_flag`) VALUES (920000000000150001, 920000000000140001, 'V1', 'PUBLISHED', '{"strategyId":"CREDIT_DEFAULT","version":"V1","entryNodeId":"POLICY","nodes":[{"nodeId":"POLICY","nodeType":"RULE_SET","configuration":{"rules":[{"action":"REJECT","condition":{"kind":"COMPARISON","operands":["0"],"operator":"LE","valueType":"DECIMAL","variableCode":"applyAmount"},"reasonCode":"INVALID_APPLY_AMOUNT","riskGrade":"CRITICAL","ruleCode":"BASELINE_AMOUNT_REJECT","ruleName":"申请金额无效拒绝"},{"action":"PASS","condition":{"kind":"COMPARISON","operands":["0"],"operator":"GT","valueType":"DECIMAL","variableCode":"applyAmount"},"fraudScore":0,"reasonCode":"BASELINE_AUTO_PASS","riskGrade":"LOW","riskScore":700,"ruleCode":"BASELINE_AUTO_PASS","ruleName":"基线策略自动通过"}]}},{"nodeId":"LIMIT","nodeType":"LIMIT","configuration":{"amountVariable":"applyAmount","limitVariable":"riskAmountLimit"}},{"nodeId":"PRICING","nodeType":"PRICING","configuration":{"baseRateVariable":"baseRate","riskPremiumVariable":"riskPremium"}}],"edges":[{"fromNodeId":"POLICY","toNodeId":"LIMIT","condition":null},{"fromNodeId":"LIMIT","toNodeId":"PRICING","condition":null}]}', 'db://strategies/CREDIT_DEFAULT/V1', '8b2476f13c52d486f8a4ee5fdf537ac83b1d1d73fd78c8693b6d5c8e2e6c2331', 'ENGINE-1', 920000000000120001, 'V1', 'PASSED', 'PASSED', 'PASSED', '初始化授信基线策略', '2025-01-01 00:00:00', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy_version` (`strategy_version_id`, `strategy_id`, `version_no`, `version_status`, `definition_json`, `artifact_uri`, `artifact_hash`, `engine_version`, `variable_set_id`, `variable_set_version`, `static_check_status`, `dependency_check_status`, `regression_status`, `change_summary`, `published_time`, `create_time`, `del_flag`) VALUES (920000000000150002, 920000000000140002, 'V1', 'PUBLISHED', '{"strategyId":"LOAN_DEFAULT","version":"V1","entryNodeId":"POLICY","nodes":[{"nodeId":"POLICY","nodeType":"RULE_SET","configuration":{"rules":[{"action":"REJECT","condition":{"kind":"COMPARISON","operands":["0"],"operator":"LE","valueType":"DECIMAL","variableCode":"loanAmount"},"reasonCode":"INVALID_APPLY_AMOUNT","riskGrade":"CRITICAL","ruleCode":"BASELINE_AMOUNT_REJECT","ruleName":"申请金额无效拒绝"},{"action":"PASS","condition":{"kind":"COMPARISON","operands":["0"],"operator":"GT","valueType":"DECIMAL","variableCode":"loanAmount"},"fraudScore":0,"reasonCode":"BASELINE_AUTO_PASS","riskGrade":"LOW","riskScore":700,"ruleCode":"BASELINE_AUTO_PASS","ruleName":"基线策略自动通过"}]}},{"nodeId":"LIMIT","nodeType":"LIMIT","configuration":{"amountVariable":"loanAmount","limitVariable":"riskAmountLimit"}},{"nodeId":"PRICING","nodeType":"PRICING","configuration":{"baseRateVariable":"baseRate","riskPremiumVariable":"riskPremium"}}],"edges":[{"fromNodeId":"POLICY","toNodeId":"LIMIT","condition":null},{"fromNodeId":"LIMIT","toNodeId":"PRICING","condition":null}]}', 'db://strategies/LOAN_DEFAULT/V1', 'fccff385ac55e632f80815a14c6b457159a318194f644b35f738275ee22f3fa8', 'ENGINE-1', 920000000000120002, 'V1', 'PASSED', 'PASSED', 'PASSED', '初始化用信基线策略', '2025-01-01 00:00:00', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `release_mode`, `traffic_rate`, `route_rule_json`, `guardrail_json`, `approval_status`, `approver`, `approval_time`, `approval_opinion`, `release_status`, `effective_time`, `actual_start_time`, `create_time`, `del_flag`) VALUES (920000000000160001, 'REL-CREDIT-DEFAULT-V1', 920000000000140001, 920000000000150001, 'CREDIT', 'NEW', 'ONLINE', '100.00', '{}', '{}', 'APPROVED', 'system-baseline', '2025-01-01 00:00:00', '初始化基线策略发布', 'ACTIVE', '2025-01-01 00:00:00', '2025-01-01 00:00:00', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy_release` (`release_id`, `release_no`, `strategy_id`, `strategy_version_id`, `scene_code`, `release_type`, `release_mode`, `traffic_rate`, `route_rule_json`, `guardrail_json`, `approval_status`, `approver`, `approval_time`, `approval_opinion`, `release_status`, `effective_time`, `actual_start_time`, `create_time`, `del_flag`) VALUES (920000000000160002, 'REL-LOAN-DEFAULT-V1', 920000000000140002, 920000000000150002, 'LOAN', 'NEW', 'ONLINE', '100.00', '{}', '{}', 'APPROVED', 'system-baseline', '2025-01-01 00:00:00', '初始化基线策略发布', 'ACTIVE', '2025-01-01 00:00:00', '2025-01-01 00:00:00', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_seq`, `upstream_codes`, `route_condition`, `config_json`, `output_config`, `rule_artifact_hash`, `node_status`, `create_time`, `del_flag`) VALUES (920000000000170001, 920000000000150001, 'POLICY', 'POLICY', 'RULE_SET', 0, '[]', '[]', '{"rules":[{"action":"REJECT","condition":{"kind":"COMPARISON","operands":["0"],"operator":"LE","valueType":"DECIMAL","variableCode":"applyAmount"},"reasonCode":"INVALID_APPLY_AMOUNT","riskGrade":"CRITICAL","ruleCode":"BASELINE_AMOUNT_REJECT","ruleName":"申请金额无效拒绝"},{"action":"PASS","condition":{"kind":"COMPARISON","operands":["0"],"operator":"GT","valueType":"DECIMAL","variableCode":"applyAmount"},"fraudScore":0,"reasonCode":"BASELINE_AUTO_PASS","riskGrade":"LOW","riskScore":700,"ruleCode":"BASELINE_AUTO_PASS","ruleName":"基线策略自动通过"}]}', '{}', '8b2476f13c52d486f8a4ee5fdf537ac83b1d1d73fd78c8693b6d5c8e2e6c2331', 'ENABLED', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_seq`, `upstream_codes`, `route_condition`, `config_json`, `output_config`, `rule_artifact_hash`, `node_status`, `create_time`, `del_flag`) VALUES (920000000000170002, 920000000000150001, 'LIMIT', 'LIMIT', 'LIMIT', 1, '["POLICY"]', '[{"fromNodeId":"POLICY","condition":""}]', '{"amountVariable":"applyAmount","limitVariable":"riskAmountLimit"}', '{}', '8b2476f13c52d486f8a4ee5fdf537ac83b1d1d73fd78c8693b6d5c8e2e6c2331', 'ENABLED', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_seq`, `upstream_codes`, `route_condition`, `config_json`, `output_config`, `rule_artifact_hash`, `node_status`, `create_time`, `del_flag`) VALUES (920000000000170003, 920000000000150001, 'PRICING', 'PRICING', 'PRICING', 2, '["LIMIT"]', '[{"fromNodeId":"LIMIT","condition":""}]', '{"baseRateVariable":"baseRate","riskPremiumVariable":"riskPremium"}', '{}', '8b2476f13c52d486f8a4ee5fdf537ac83b1d1d73fd78c8693b6d5c8e2e6c2331', 'ENABLED', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_seq`, `upstream_codes`, `route_condition`, `config_json`, `output_config`, `rule_artifact_hash`, `node_status`, `create_time`, `del_flag`) VALUES (920000000000170004, 920000000000150002, 'POLICY', 'POLICY', 'RULE_SET', 0, '[]', '[]', '{"rules":[{"action":"REJECT","condition":{"kind":"COMPARISON","operands":["0"],"operator":"LE","valueType":"DECIMAL","variableCode":"loanAmount"},"reasonCode":"INVALID_APPLY_AMOUNT","riskGrade":"CRITICAL","ruleCode":"BASELINE_AMOUNT_REJECT","ruleName":"申请金额无效拒绝"},{"action":"PASS","condition":{"kind":"COMPARISON","operands":["0"],"operator":"GT","valueType":"DECIMAL","variableCode":"loanAmount"},"fraudScore":0,"reasonCode":"BASELINE_AUTO_PASS","riskGrade":"LOW","riskScore":700,"ruleCode":"BASELINE_AUTO_PASS","ruleName":"基线策略自动通过"}]}', '{}', 'fccff385ac55e632f80815a14c6b457159a318194f644b35f738275ee22f3fa8', 'ENABLED', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_seq`, `upstream_codes`, `route_condition`, `config_json`, `output_config`, `rule_artifact_hash`, `node_status`, `create_time`, `del_flag`) VALUES (920000000000170005, 920000000000150002, 'LIMIT', 'LIMIT', 'LIMIT', 1, '["POLICY"]', '[{"fromNodeId":"POLICY","condition":""}]', '{"amountVariable":"loanAmount","limitVariable":"riskAmountLimit"}', '{}', 'fccff385ac55e632f80815a14c6b457159a318194f644b35f738275ee22f3fa8', 'ENABLED', '2025-01-01 00:00:00', '0');
INSERT INTO `risk_strategy_node` (`strategy_node_id`, `strategy_version_id`, `node_code`, `node_name`, `node_type`, `node_seq`, `upstream_codes`, `route_condition`, `config_json`, `output_config`, `rule_artifact_hash`, `node_status`, `create_time`, `del_flag`) VALUES (920000000000170006, 920000000000150002, 'PRICING', 'PRICING', 'PRICING', 2, '["LIMIT"]', '[{"fromNodeId":"LIMIT","condition":""}]', '{"baseRateVariable":"baseRate","riskPremiumVariable":"riskPremium"}', '{}', 'fccff385ac55e632f80815a14c6b457159a318194f644b35f738275ee22f3fa8', 'ENABLED', '2025-01-01 00:00:00', '0');


-- risk_feature_fact (10 test rows)
INSERT INTO `risk_feature_fact` (`fact_id`, `subject_type`, `subject_hash`, `fact_type`, `fact_code`, `event_time`, `available_time`, `source_type`, `source_id`, `biz_apply_id`, `customer_id`, `amount`, `count_value`, `value_number`, `value_string`, `value_json`, `currency`, `data_version`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011000, 'CUSTOMER', 'TEST_RISK_FEATURE_FACT_1', 'APPLICATION', 'APPLY_SUBMIT', '2025-01-01', '2025-01-01', 'TEST', 'TEST_SOURCE_ID_1', NULL, NULL, NULL, NULL, NULL, 'TEST_VALUE_STRING_1', NULL, 'MXN', 'TEST_DATA_VERSION_1', 'TEST_RISK_FEATURE_FACT_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_fact` (`fact_id`, `subject_type`, `subject_hash`, `fact_type`, `fact_code`, `event_time`, `available_time`, `source_type`, `source_id`, `biz_apply_id`, `customer_id`, `amount`, `count_value`, `value_number`, `value_string`, `value_json`, `currency`, `data_version`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011001, 'CUSTOMER', 'TEST_RISK_FEATURE_FACT_2', 'APPLICATION', 'APPLY_SUBMIT', '2025-01-02', '2025-01-02', 'TEST', 'TEST_SOURCE_ID_2', NULL, NULL, NULL, NULL, NULL, 'TEST_VALUE_STRING_2', NULL, 'MXN', 'TEST_DATA_VERSION_2', 'TEST_RISK_FEATURE_FACT_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_fact` (`fact_id`, `subject_type`, `subject_hash`, `fact_type`, `fact_code`, `event_time`, `available_time`, `source_type`, `source_id`, `biz_apply_id`, `customer_id`, `amount`, `count_value`, `value_number`, `value_string`, `value_json`, `currency`, `data_version`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011002, 'CUSTOMER', 'TEST_RISK_FEATURE_FACT_3', 'APPLICATION', 'APPLY_SUBMIT', '2025-01-03', '2025-01-03', 'TEST', 'TEST_SOURCE_ID_3', NULL, NULL, NULL, NULL, NULL, 'TEST_VALUE_STRING_3', NULL, 'MXN', 'TEST_DATA_VERSION_3', 'TEST_RISK_FEATURE_FACT_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_fact` (`fact_id`, `subject_type`, `subject_hash`, `fact_type`, `fact_code`, `event_time`, `available_time`, `source_type`, `source_id`, `biz_apply_id`, `customer_id`, `amount`, `count_value`, `value_number`, `value_string`, `value_json`, `currency`, `data_version`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011003, 'CUSTOMER', 'TEST_RISK_FEATURE_FACT_4', 'APPLICATION', 'APPLY_SUBMIT', '2025-01-04', '2025-01-04', 'TEST', 'TEST_SOURCE_ID_4', NULL, NULL, NULL, NULL, NULL, 'TEST_VALUE_STRING_4', NULL, 'MXN', 'TEST_DATA_VERSION_4', 'TEST_RISK_FEATURE_FACT_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_fact` (`fact_id`, `subject_type`, `subject_hash`, `fact_type`, `fact_code`, `event_time`, `available_time`, `source_type`, `source_id`, `biz_apply_id`, `customer_id`, `amount`, `count_value`, `value_number`, `value_string`, `value_json`, `currency`, `data_version`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011004, 'CUSTOMER', 'TEST_RISK_FEATURE_FACT_5', 'APPLICATION', 'APPLY_SUBMIT', '2025-01-05', '2025-01-05', 'TEST', 'TEST_SOURCE_ID_5', NULL, NULL, NULL, NULL, NULL, 'TEST_VALUE_STRING_5', NULL, 'MXN', 'TEST_DATA_VERSION_5', 'TEST_RISK_FEATURE_FACT_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_fact` (`fact_id`, `subject_type`, `subject_hash`, `fact_type`, `fact_code`, `event_time`, `available_time`, `source_type`, `source_id`, `biz_apply_id`, `customer_id`, `amount`, `count_value`, `value_number`, `value_string`, `value_json`, `currency`, `data_version`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011005, 'CUSTOMER', 'TEST_RISK_FEATURE_FACT_6', 'APPLICATION', 'APPLY_SUBMIT', '2025-01-06', '2025-01-06', 'TEST', 'TEST_SOURCE_ID_6', NULL, NULL, NULL, NULL, NULL, 'TEST_VALUE_STRING_6', NULL, 'MXN', 'TEST_DATA_VERSION_6', 'TEST_RISK_FEATURE_FACT_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_fact` (`fact_id`, `subject_type`, `subject_hash`, `fact_type`, `fact_code`, `event_time`, `available_time`, `source_type`, `source_id`, `biz_apply_id`, `customer_id`, `amount`, `count_value`, `value_number`, `value_string`, `value_json`, `currency`, `data_version`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011006, 'CUSTOMER', 'TEST_RISK_FEATURE_FACT_7', 'APPLICATION', 'APPLY_SUBMIT', '2025-01-07', '2025-01-07', 'TEST', 'TEST_SOURCE_ID_7', NULL, NULL, NULL, NULL, NULL, 'TEST_VALUE_STRING_7', NULL, 'MXN', 'TEST_DATA_VERSION_7', 'TEST_RISK_FEATURE_FACT_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_fact` (`fact_id`, `subject_type`, `subject_hash`, `fact_type`, `fact_code`, `event_time`, `available_time`, `source_type`, `source_id`, `biz_apply_id`, `customer_id`, `amount`, `count_value`, `value_number`, `value_string`, `value_json`, `currency`, `data_version`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011007, 'CUSTOMER', 'TEST_RISK_FEATURE_FACT_8', 'APPLICATION', 'APPLY_SUBMIT', '2025-01-08', '2025-01-08', 'TEST', 'TEST_SOURCE_ID_8', NULL, NULL, NULL, NULL, NULL, 'TEST_VALUE_STRING_8', NULL, 'MXN', 'TEST_DATA_VERSION_8', 'TEST_RISK_FEATURE_FACT_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_fact` (`fact_id`, `subject_type`, `subject_hash`, `fact_type`, `fact_code`, `event_time`, `available_time`, `source_type`, `source_id`, `biz_apply_id`, `customer_id`, `amount`, `count_value`, `value_number`, `value_string`, `value_json`, `currency`, `data_version`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011008, 'CUSTOMER', 'TEST_RISK_FEATURE_FACT_9', 'APPLICATION', 'APPLY_SUBMIT', '2025-01-09', '2025-01-09', 'TEST', 'TEST_SOURCE_ID_9', NULL, NULL, NULL, NULL, NULL, 'TEST_VALUE_STRING_9', NULL, 'MXN', 'TEST_DATA_VERSION_9', 'TEST_RISK_FEATURE_FACT_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_fact` (`fact_id`, `subject_type`, `subject_hash`, `fact_type`, `fact_code`, `event_time`, `available_time`, `source_type`, `source_id`, `biz_apply_id`, `customer_id`, `amount`, `count_value`, `value_number`, `value_string`, `value_json`, `currency`, `data_version`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011009, 'CUSTOMER', 'TEST_RISK_FEATURE_FACT_10', 'APPLICATION', 'APPLY_SUBMIT', '2025-01-10', '2025-01-10', 'TEST', 'TEST_SOURCE_ID_10', NULL, NULL, NULL, NULL, NULL, 'TEST_VALUE_STRING_10', NULL, 'MXN', 'TEST_DATA_VERSION_10', 'TEST_RISK_FEATURE_FACT_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_feature_value (10 test rows)
INSERT INTO `risk_feature_value` (`value_id`, `variable_code`, `variable_version`, `subject_type`, `subject_hash`, `observation_time`, `available_time`, `window_start_time`, `window_end_time`, `data_type`, `value_number`, `value_string`, `value_bool`, `value_json`, `count_value`, `avg_per_day`, `baseline_value`, `deviation_rate`, `quality_status`, `missing_reason`, `calc_logic_hash`, `engine_version`, `offline_data_version`, `calc_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011100, 'TEST_VARIABLE_CODE_1', 'TEST_VARIABLE_VERSION_1', 'CUSTOMER', 'TEST_RISK_FEATURE_VALUE_1', '2025-01-01', '2025-01-01', '2025-01-01 00:00:00', '2025-01-01 00:00:00', 'NUMBER', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 'NORMAL', 'NONE', 'TEST_CALC_LOGIC_HASH_1', 'TEST_ENGINE_VERSION_1', 'TEST_OFFLINE_DATA_VERSION_1', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_value` (`value_id`, `variable_code`, `variable_version`, `subject_type`, `subject_hash`, `observation_time`, `available_time`, `window_start_time`, `window_end_time`, `data_type`, `value_number`, `value_string`, `value_bool`, `value_json`, `count_value`, `avg_per_day`, `baseline_value`, `deviation_rate`, `quality_status`, `missing_reason`, `calc_logic_hash`, `engine_version`, `offline_data_version`, `calc_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011101, 'TEST_VARIABLE_CODE_2', 'TEST_VARIABLE_VERSION_2', 'CUSTOMER', 'TEST_RISK_FEATURE_VALUE_2', '2025-01-02', '2025-01-02', '2025-01-01 00:01:00', '2025-01-01 00:01:00', 'NUMBER', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 'NORMAL', 'NONE', 'TEST_CALC_LOGIC_HASH_2', 'TEST_ENGINE_VERSION_2', 'TEST_OFFLINE_DATA_VERSION_2', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_value` (`value_id`, `variable_code`, `variable_version`, `subject_type`, `subject_hash`, `observation_time`, `available_time`, `window_start_time`, `window_end_time`, `data_type`, `value_number`, `value_string`, `value_bool`, `value_json`, `count_value`, `avg_per_day`, `baseline_value`, `deviation_rate`, `quality_status`, `missing_reason`, `calc_logic_hash`, `engine_version`, `offline_data_version`, `calc_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011102, 'TEST_VARIABLE_CODE_3', 'TEST_VARIABLE_VERSION_3', 'CUSTOMER', 'TEST_RISK_FEATURE_VALUE_3', '2025-01-03', '2025-01-03', '2025-01-01 00:02:00', '2025-01-01 00:02:00', 'NUMBER', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 'NORMAL', 'NONE', 'TEST_CALC_LOGIC_HASH_3', 'TEST_ENGINE_VERSION_3', 'TEST_OFFLINE_DATA_VERSION_3', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_value` (`value_id`, `variable_code`, `variable_version`, `subject_type`, `subject_hash`, `observation_time`, `available_time`, `window_start_time`, `window_end_time`, `data_type`, `value_number`, `value_string`, `value_bool`, `value_json`, `count_value`, `avg_per_day`, `baseline_value`, `deviation_rate`, `quality_status`, `missing_reason`, `calc_logic_hash`, `engine_version`, `offline_data_version`, `calc_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011103, 'TEST_VARIABLE_CODE_4', 'TEST_VARIABLE_VERSION_4', 'CUSTOMER', 'TEST_RISK_FEATURE_VALUE_4', '2025-01-04', '2025-01-04', '2025-01-01 00:03:00', '2025-01-01 00:03:00', 'NUMBER', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 'NORMAL', 'NONE', 'TEST_CALC_LOGIC_HASH_4', 'TEST_ENGINE_VERSION_4', 'TEST_OFFLINE_DATA_VERSION_4', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_value` (`value_id`, `variable_code`, `variable_version`, `subject_type`, `subject_hash`, `observation_time`, `available_time`, `window_start_time`, `window_end_time`, `data_type`, `value_number`, `value_string`, `value_bool`, `value_json`, `count_value`, `avg_per_day`, `baseline_value`, `deviation_rate`, `quality_status`, `missing_reason`, `calc_logic_hash`, `engine_version`, `offline_data_version`, `calc_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011104, 'TEST_VARIABLE_CODE_5', 'TEST_VARIABLE_VERSION_5', 'CUSTOMER', 'TEST_RISK_FEATURE_VALUE_5', '2025-01-05', '2025-01-05', '2025-01-01 00:04:00', '2025-01-01 00:04:00', 'NUMBER', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 'NORMAL', 'NONE', 'TEST_CALC_LOGIC_HASH_5', 'TEST_ENGINE_VERSION_5', 'TEST_OFFLINE_DATA_VERSION_5', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_value` (`value_id`, `variable_code`, `variable_version`, `subject_type`, `subject_hash`, `observation_time`, `available_time`, `window_start_time`, `window_end_time`, `data_type`, `value_number`, `value_string`, `value_bool`, `value_json`, `count_value`, `avg_per_day`, `baseline_value`, `deviation_rate`, `quality_status`, `missing_reason`, `calc_logic_hash`, `engine_version`, `offline_data_version`, `calc_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011105, 'TEST_VARIABLE_CODE_6', 'TEST_VARIABLE_VERSION_6', 'CUSTOMER', 'TEST_RISK_FEATURE_VALUE_6', '2025-01-06', '2025-01-06', '2025-01-01 00:05:00', '2025-01-01 00:05:00', 'NUMBER', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 'NORMAL', 'NONE', 'TEST_CALC_LOGIC_HASH_6', 'TEST_ENGINE_VERSION_6', 'TEST_OFFLINE_DATA_VERSION_6', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_value` (`value_id`, `variable_code`, `variable_version`, `subject_type`, `subject_hash`, `observation_time`, `available_time`, `window_start_time`, `window_end_time`, `data_type`, `value_number`, `value_string`, `value_bool`, `value_json`, `count_value`, `avg_per_day`, `baseline_value`, `deviation_rate`, `quality_status`, `missing_reason`, `calc_logic_hash`, `engine_version`, `offline_data_version`, `calc_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011106, 'TEST_VARIABLE_CODE_7', 'TEST_VARIABLE_VERSION_7', 'CUSTOMER', 'TEST_RISK_FEATURE_VALUE_7', '2025-01-07', '2025-01-07', '2025-01-01 00:06:00', '2025-01-01 00:06:00', 'NUMBER', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 'NORMAL', 'NONE', 'TEST_CALC_LOGIC_HASH_7', 'TEST_ENGINE_VERSION_7', 'TEST_OFFLINE_DATA_VERSION_7', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_value` (`value_id`, `variable_code`, `variable_version`, `subject_type`, `subject_hash`, `observation_time`, `available_time`, `window_start_time`, `window_end_time`, `data_type`, `value_number`, `value_string`, `value_bool`, `value_json`, `count_value`, `avg_per_day`, `baseline_value`, `deviation_rate`, `quality_status`, `missing_reason`, `calc_logic_hash`, `engine_version`, `offline_data_version`, `calc_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011107, 'TEST_VARIABLE_CODE_8', 'TEST_VARIABLE_VERSION_8', 'CUSTOMER', 'TEST_RISK_FEATURE_VALUE_8', '2025-01-08', '2025-01-08', '2025-01-01 00:07:00', '2025-01-01 00:07:00', 'NUMBER', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 'NORMAL', 'NONE', 'TEST_CALC_LOGIC_HASH_8', 'TEST_ENGINE_VERSION_8', 'TEST_OFFLINE_DATA_VERSION_8', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_value` (`value_id`, `variable_code`, `variable_version`, `subject_type`, `subject_hash`, `observation_time`, `available_time`, `window_start_time`, `window_end_time`, `data_type`, `value_number`, `value_string`, `value_bool`, `value_json`, `count_value`, `avg_per_day`, `baseline_value`, `deviation_rate`, `quality_status`, `missing_reason`, `calc_logic_hash`, `engine_version`, `offline_data_version`, `calc_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011108, 'TEST_VARIABLE_CODE_9', 'TEST_VARIABLE_VERSION_9', 'CUSTOMER', 'TEST_RISK_FEATURE_VALUE_9', '2025-01-09', '2025-01-09', '2025-01-01 00:08:00', '2025-01-01 00:08:00', 'NUMBER', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 'NORMAL', 'NONE', 'TEST_CALC_LOGIC_HASH_9', 'TEST_ENGINE_VERSION_9', 'TEST_OFFLINE_DATA_VERSION_9', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_feature_value` (`value_id`, `variable_code`, `variable_version`, `subject_type`, `subject_hash`, `observation_time`, `available_time`, `window_start_time`, `window_end_time`, `data_type`, `value_number`, `value_string`, `value_bool`, `value_json`, `count_value`, `avg_per_day`, `baseline_value`, `deviation_rate`, `quality_status`, `missing_reason`, `calc_logic_hash`, `engine_version`, `offline_data_version`, `calc_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011109, 'TEST_VARIABLE_CODE_10', 'TEST_VARIABLE_VERSION_10', 'CUSTOMER', 'TEST_RISK_FEATURE_VALUE_10', '2025-01-10', '2025-01-10', '2025-01-01 00:09:00', '2025-01-01 00:09:00', 'NUMBER', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 'NORMAL', 'NONE', 'TEST_CALC_LOGIC_HASH_10', 'TEST_ENGINE_VERSION_10', 'TEST_OFFLINE_DATA_VERSION_10', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_relation_node (10 test rows)
INSERT INTO `risk_relation_node` (`node_id`, `node_type`, `node_hash`, `first_seen_time`, `last_seen_time`, `risk_flag`, `risk_level`, `source_count`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011200, 'CUSTOMER', 'TEST_RISK_RELATION_NODE_1', '2025-01-01 00:00:00', '2025-01-01 00:00:00', 'N', 'TEST_RISK_LEVEL_', 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_node` (`node_id`, `node_type`, `node_hash`, `first_seen_time`, `last_seen_time`, `risk_flag`, `risk_level`, `source_count`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011201, 'CUSTOMER', 'TEST_RISK_RELATION_NODE_2', '2025-01-01 00:01:00', '2025-01-01 00:01:00', 'N', 'TEST_RISK_LEVEL_', 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_node` (`node_id`, `node_type`, `node_hash`, `first_seen_time`, `last_seen_time`, `risk_flag`, `risk_level`, `source_count`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011202, 'CUSTOMER', 'TEST_RISK_RELATION_NODE_3', '2025-01-01 00:02:00', '2025-01-01 00:02:00', 'N', 'TEST_RISK_LEVEL_', 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_node` (`node_id`, `node_type`, `node_hash`, `first_seen_time`, `last_seen_time`, `risk_flag`, `risk_level`, `source_count`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011203, 'CUSTOMER', 'TEST_RISK_RELATION_NODE_4', '2025-01-01 00:03:00', '2025-01-01 00:03:00', 'N', 'TEST_RISK_LEVEL_', 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_node` (`node_id`, `node_type`, `node_hash`, `first_seen_time`, `last_seen_time`, `risk_flag`, `risk_level`, `source_count`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011204, 'CUSTOMER', 'TEST_RISK_RELATION_NODE_5', '2025-01-01 00:04:00', '2025-01-01 00:04:00', 'N', 'TEST_RISK_LEVEL_', 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_node` (`node_id`, `node_type`, `node_hash`, `first_seen_time`, `last_seen_time`, `risk_flag`, `risk_level`, `source_count`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011205, 'CUSTOMER', 'TEST_RISK_RELATION_NODE_6', '2025-01-01 00:05:00', '2025-01-01 00:05:00', 'N', 'TEST_RISK_LEVEL_', 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_node` (`node_id`, `node_type`, `node_hash`, `first_seen_time`, `last_seen_time`, `risk_flag`, `risk_level`, `source_count`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011206, 'CUSTOMER', 'TEST_RISK_RELATION_NODE_7', '2025-01-01 00:06:00', '2025-01-01 00:06:00', 'N', 'TEST_RISK_LEVEL_', 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_node` (`node_id`, `node_type`, `node_hash`, `first_seen_time`, `last_seen_time`, `risk_flag`, `risk_level`, `source_count`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011207, 'CUSTOMER', 'TEST_RISK_RELATION_NODE_8', '2025-01-01 00:07:00', '2025-01-01 00:07:00', 'N', 'TEST_RISK_LEVEL_', 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_node` (`node_id`, `node_type`, `node_hash`, `first_seen_time`, `last_seen_time`, `risk_flag`, `risk_level`, `source_count`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011208, 'CUSTOMER', 'TEST_RISK_RELATION_NODE_9', '2025-01-01 00:08:00', '2025-01-01 00:08:00', 'N', 'TEST_RISK_LEVEL_', 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_node` (`node_id`, `node_type`, `node_hash`, `first_seen_time`, `last_seen_time`, `risk_flag`, `risk_level`, `source_count`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011209, 'CUSTOMER', 'TEST_RISK_RELATION_NODE_10', '2025-01-01 00:09:00', '2025-01-01 00:09:00', 'N', 'TEST_RISK_LEVEL_', 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_relation_edge (10 test rows)
INSERT INTO `risk_relation_edge` (`edge_id`, `source_node_id`, `target_node_id`, `relation_type`, `weight`, `first_seen_time`, `last_seen_time`, `source_apply_id`, `source_decision_id`, `source_type`, `evidence_ref`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011300, 910000000000011050, 910000000000011150, 'SHARED_DEVICE', 1.000000, '2025-01-01 00:00:00', '2025-01-01 00:00:00', NULL, NULL, 'TEST', 'TEST_EVIDENCE_REF_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_edge` (`edge_id`, `source_node_id`, `target_node_id`, `relation_type`, `weight`, `first_seen_time`, `last_seen_time`, `source_apply_id`, `source_decision_id`, `source_type`, `evidence_ref`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011301, 910000000000011051, 910000000000011151, 'SHARED_DEVICE', 1.000000, '2025-01-01 00:01:00', '2025-01-01 00:01:00', NULL, NULL, 'TEST', 'TEST_EVIDENCE_REF_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_edge` (`edge_id`, `source_node_id`, `target_node_id`, `relation_type`, `weight`, `first_seen_time`, `last_seen_time`, `source_apply_id`, `source_decision_id`, `source_type`, `evidence_ref`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011302, 910000000000011052, 910000000000011152, 'SHARED_DEVICE', 1.000000, '2025-01-01 00:02:00', '2025-01-01 00:02:00', NULL, NULL, 'TEST', 'TEST_EVIDENCE_REF_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_edge` (`edge_id`, `source_node_id`, `target_node_id`, `relation_type`, `weight`, `first_seen_time`, `last_seen_time`, `source_apply_id`, `source_decision_id`, `source_type`, `evidence_ref`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011303, 910000000000011053, 910000000000011153, 'SHARED_DEVICE', 1.000000, '2025-01-01 00:03:00', '2025-01-01 00:03:00', NULL, NULL, 'TEST', 'TEST_EVIDENCE_REF_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_edge` (`edge_id`, `source_node_id`, `target_node_id`, `relation_type`, `weight`, `first_seen_time`, `last_seen_time`, `source_apply_id`, `source_decision_id`, `source_type`, `evidence_ref`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011304, 910000000000011054, 910000000000011154, 'SHARED_DEVICE', 1.000000, '2025-01-01 00:04:00', '2025-01-01 00:04:00', NULL, NULL, 'TEST', 'TEST_EVIDENCE_REF_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_edge` (`edge_id`, `source_node_id`, `target_node_id`, `relation_type`, `weight`, `first_seen_time`, `last_seen_time`, `source_apply_id`, `source_decision_id`, `source_type`, `evidence_ref`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011305, 910000000000011055, 910000000000011155, 'SHARED_DEVICE', 1.000000, '2025-01-01 00:05:00', '2025-01-01 00:05:00', NULL, NULL, 'TEST', 'TEST_EVIDENCE_REF_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_edge` (`edge_id`, `source_node_id`, `target_node_id`, `relation_type`, `weight`, `first_seen_time`, `last_seen_time`, `source_apply_id`, `source_decision_id`, `source_type`, `evidence_ref`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011306, 910000000000011056, 910000000000011156, 'SHARED_DEVICE', 1.000000, '2025-01-01 00:06:00', '2025-01-01 00:06:00', NULL, NULL, 'TEST', 'TEST_EVIDENCE_REF_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_edge` (`edge_id`, `source_node_id`, `target_node_id`, `relation_type`, `weight`, `first_seen_time`, `last_seen_time`, `source_apply_id`, `source_decision_id`, `source_type`, `evidence_ref`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011307, 910000000000011057, 910000000000011157, 'SHARED_DEVICE', 1.000000, '2025-01-01 00:07:00', '2025-01-01 00:07:00', NULL, NULL, 'TEST', 'TEST_EVIDENCE_REF_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_edge` (`edge_id`, `source_node_id`, `target_node_id`, `relation_type`, `weight`, `first_seen_time`, `last_seen_time`, `source_apply_id`, `source_decision_id`, `source_type`, `evidence_ref`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011308, 910000000000011058, 910000000000011158, 'SHARED_DEVICE', 1.000000, '2025-01-01 00:08:00', '2025-01-01 00:08:00', NULL, NULL, 'TEST', 'TEST_EVIDENCE_REF_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_relation_edge` (`edge_id`, `source_node_id`, `target_node_id`, `relation_type`, `weight`, `first_seen_time`, `last_seen_time`, `source_apply_id`, `source_decision_id`, `source_type`, `evidence_ref`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011309, 910000000000011059, 910000000000011159, 'SHARED_DEVICE', 1.000000, '2025-01-01 00:09:00', '2025-01-01 00:09:00', NULL, NULL, 'TEST', 'TEST_EVIDENCE_REF_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_list_hit_fact (10 test rows)
INSERT INTO `risk_list_hit_fact` (`hit_fact_id`, `subject_type`, `subject_hash`, `subject_id`, `institution_id`, `institution_code`, `product_id`, `product_code`, `hit_type`, `hit_status`, `severity`, `hit_time`, `available_time`, `source_type`, `source_ref`, `raw_identifier_hash`, `amount`, `currency`, `overdue_days`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011400, 'CUSTOMER', 'TEST_RISK_LIST_HIT_FACT_1', NULL, NULL, 'TEST_RISK_LIST_HIT_FACT_1', NULL, 'TEST_RISK_LIST_HIT_FACT_1', 'OVERDUE', 'ACTIVE', 'HIGH', '2025-01-01', '2025-01-01 00:00:00', 'TEST', 'TEST_SOURCE_REF_1', 'TEST_RAW_IDENTIFIER_HASH_1', NULL, 'MXN', 0, 'TEST_RISK_LIST_HIT_FACT_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_hit_fact` (`hit_fact_id`, `subject_type`, `subject_hash`, `subject_id`, `institution_id`, `institution_code`, `product_id`, `product_code`, `hit_type`, `hit_status`, `severity`, `hit_time`, `available_time`, `source_type`, `source_ref`, `raw_identifier_hash`, `amount`, `currency`, `overdue_days`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011401, 'CUSTOMER', 'TEST_RISK_LIST_HIT_FACT_2', NULL, NULL, 'TEST_RISK_LIST_HIT_FACT_2', NULL, 'TEST_RISK_LIST_HIT_FACT_2', 'OVERDUE', 'ACTIVE', 'HIGH', '2025-01-02', '2025-01-01 00:01:00', 'TEST', 'TEST_SOURCE_REF_2', 'TEST_RAW_IDENTIFIER_HASH_2', NULL, 'MXN', 1, 'TEST_RISK_LIST_HIT_FACT_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_hit_fact` (`hit_fact_id`, `subject_type`, `subject_hash`, `subject_id`, `institution_id`, `institution_code`, `product_id`, `product_code`, `hit_type`, `hit_status`, `severity`, `hit_time`, `available_time`, `source_type`, `source_ref`, `raw_identifier_hash`, `amount`, `currency`, `overdue_days`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011402, 'CUSTOMER', 'TEST_RISK_LIST_HIT_FACT_3', NULL, NULL, 'TEST_RISK_LIST_HIT_FACT_3', NULL, 'TEST_RISK_LIST_HIT_FACT_3', 'OVERDUE', 'ACTIVE', 'HIGH', '2025-01-03', '2025-01-01 00:02:00', 'TEST', 'TEST_SOURCE_REF_3', 'TEST_RAW_IDENTIFIER_HASH_3', NULL, 'MXN', 2, 'TEST_RISK_LIST_HIT_FACT_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_hit_fact` (`hit_fact_id`, `subject_type`, `subject_hash`, `subject_id`, `institution_id`, `institution_code`, `product_id`, `product_code`, `hit_type`, `hit_status`, `severity`, `hit_time`, `available_time`, `source_type`, `source_ref`, `raw_identifier_hash`, `amount`, `currency`, `overdue_days`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011403, 'CUSTOMER', 'TEST_RISK_LIST_HIT_FACT_4', NULL, NULL, 'TEST_RISK_LIST_HIT_FACT_4', NULL, 'TEST_RISK_LIST_HIT_FACT_4', 'OVERDUE', 'ACTIVE', 'HIGH', '2025-01-04', '2025-01-01 00:03:00', 'TEST', 'TEST_SOURCE_REF_4', 'TEST_RAW_IDENTIFIER_HASH_4', NULL, 'MXN', 3, 'TEST_RISK_LIST_HIT_FACT_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_hit_fact` (`hit_fact_id`, `subject_type`, `subject_hash`, `subject_id`, `institution_id`, `institution_code`, `product_id`, `product_code`, `hit_type`, `hit_status`, `severity`, `hit_time`, `available_time`, `source_type`, `source_ref`, `raw_identifier_hash`, `amount`, `currency`, `overdue_days`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011404, 'CUSTOMER', 'TEST_RISK_LIST_HIT_FACT_5', NULL, NULL, 'TEST_RISK_LIST_HIT_FACT_5', NULL, 'TEST_RISK_LIST_HIT_FACT_5', 'OVERDUE', 'ACTIVE', 'HIGH', '2025-01-05', '2025-01-01 00:04:00', 'TEST', 'TEST_SOURCE_REF_5', 'TEST_RAW_IDENTIFIER_HASH_5', NULL, 'MXN', 4, 'TEST_RISK_LIST_HIT_FACT_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_hit_fact` (`hit_fact_id`, `subject_type`, `subject_hash`, `subject_id`, `institution_id`, `institution_code`, `product_id`, `product_code`, `hit_type`, `hit_status`, `severity`, `hit_time`, `available_time`, `source_type`, `source_ref`, `raw_identifier_hash`, `amount`, `currency`, `overdue_days`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011405, 'CUSTOMER', 'TEST_RISK_LIST_HIT_FACT_6', NULL, NULL, 'TEST_RISK_LIST_HIT_FACT_6', NULL, 'TEST_RISK_LIST_HIT_FACT_6', 'OVERDUE', 'ACTIVE', 'HIGH', '2025-01-06', '2025-01-01 00:05:00', 'TEST', 'TEST_SOURCE_REF_6', 'TEST_RAW_IDENTIFIER_HASH_6', NULL, 'MXN', 5, 'TEST_RISK_LIST_HIT_FACT_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_hit_fact` (`hit_fact_id`, `subject_type`, `subject_hash`, `subject_id`, `institution_id`, `institution_code`, `product_id`, `product_code`, `hit_type`, `hit_status`, `severity`, `hit_time`, `available_time`, `source_type`, `source_ref`, `raw_identifier_hash`, `amount`, `currency`, `overdue_days`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011406, 'CUSTOMER', 'TEST_RISK_LIST_HIT_FACT_7', NULL, NULL, 'TEST_RISK_LIST_HIT_FACT_7', NULL, 'TEST_RISK_LIST_HIT_FACT_7', 'OVERDUE', 'ACTIVE', 'HIGH', '2025-01-07', '2025-01-01 00:06:00', 'TEST', 'TEST_SOURCE_REF_7', 'TEST_RAW_IDENTIFIER_HASH_7', NULL, 'MXN', 6, 'TEST_RISK_LIST_HIT_FACT_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_hit_fact` (`hit_fact_id`, `subject_type`, `subject_hash`, `subject_id`, `institution_id`, `institution_code`, `product_id`, `product_code`, `hit_type`, `hit_status`, `severity`, `hit_time`, `available_time`, `source_type`, `source_ref`, `raw_identifier_hash`, `amount`, `currency`, `overdue_days`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011407, 'CUSTOMER', 'TEST_RISK_LIST_HIT_FACT_8', NULL, NULL, 'TEST_RISK_LIST_HIT_FACT_8', NULL, 'TEST_RISK_LIST_HIT_FACT_8', 'OVERDUE', 'ACTIVE', 'HIGH', '2025-01-08', '2025-01-01 00:07:00', 'TEST', 'TEST_SOURCE_REF_8', 'TEST_RAW_IDENTIFIER_HASH_8', NULL, 'MXN', 7, 'TEST_RISK_LIST_HIT_FACT_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_hit_fact` (`hit_fact_id`, `subject_type`, `subject_hash`, `subject_id`, `institution_id`, `institution_code`, `product_id`, `product_code`, `hit_type`, `hit_status`, `severity`, `hit_time`, `available_time`, `source_type`, `source_ref`, `raw_identifier_hash`, `amount`, `currency`, `overdue_days`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011408, 'CUSTOMER', 'TEST_RISK_LIST_HIT_FACT_9', NULL, NULL, 'TEST_RISK_LIST_HIT_FACT_9', NULL, 'TEST_RISK_LIST_HIT_FACT_9', 'OVERDUE', 'ACTIVE', 'HIGH', '2025-01-09', '2025-01-01 00:08:00', 'TEST', 'TEST_SOURCE_REF_9', 'TEST_RAW_IDENTIFIER_HASH_9', NULL, 'MXN', 8, 'TEST_RISK_LIST_HIT_FACT_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_hit_fact` (`hit_fact_id`, `subject_type`, `subject_hash`, `subject_id`, `institution_id`, `institution_code`, `product_id`, `product_code`, `hit_type`, `hit_status`, `severity`, `hit_time`, `available_time`, `source_type`, `source_ref`, `raw_identifier_hash`, `amount`, `currency`, `overdue_days`, `idempotency_key`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011409, 'CUSTOMER', 'TEST_RISK_LIST_HIT_FACT_10', NULL, NULL, 'TEST_RISK_LIST_HIT_FACT_10', NULL, 'TEST_RISK_LIST_HIT_FACT_10', 'OVERDUE', 'ACTIVE', 'HIGH', '2025-01-10', '2025-01-01 00:09:00', 'TEST', 'TEST_SOURCE_REF_10', 'TEST_RAW_IDENTIFIER_HASH_10', NULL, 'MXN', 9, 'TEST_RISK_LIST_HIT_FACT_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_list_label_sample (10 test rows)
INSERT INTO `risk_list_label_sample` (`label_sample_id`, `hit_fact_id`, `subject_type`, `subject_hash`, `institution_id`, `product_id`, `sample_type`, `label_status`, `good_bad_flag`, `overdue_days`, `max_overdue_days`, `observation_time`, `performance_start_time`, `performance_end_time`, `matured_time`, `point_in_time_status`, `source_event_id`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011500, 910000000000011050, 'CUSTOMER', 'TEST_RISK_LIST_LABEL_SAMPLE_1', NULL, NULL, 'INSTALLMENT', 'MATURE', 'BAD', 0, 0, '2025-01-01', NULL, '2025-01-01 00:00:00', '2025-01-01 00:00:00', 'PASSED', 'TEST_SOURCE_EVENT_ID_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_label_sample` (`label_sample_id`, `hit_fact_id`, `subject_type`, `subject_hash`, `institution_id`, `product_id`, `sample_type`, `label_status`, `good_bad_flag`, `overdue_days`, `max_overdue_days`, `observation_time`, `performance_start_time`, `performance_end_time`, `matured_time`, `point_in_time_status`, `source_event_id`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011501, 910000000000011051, 'CUSTOMER', 'TEST_RISK_LIST_LABEL_SAMPLE_2', NULL, NULL, 'INSTALLMENT', 'MATURE', 'BAD', 1, 1, '2025-01-02', NULL, '2025-01-01 00:01:00', '2025-01-01 00:01:00', 'PASSED', 'TEST_SOURCE_EVENT_ID_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_label_sample` (`label_sample_id`, `hit_fact_id`, `subject_type`, `subject_hash`, `institution_id`, `product_id`, `sample_type`, `label_status`, `good_bad_flag`, `overdue_days`, `max_overdue_days`, `observation_time`, `performance_start_time`, `performance_end_time`, `matured_time`, `point_in_time_status`, `source_event_id`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011502, 910000000000011052, 'CUSTOMER', 'TEST_RISK_LIST_LABEL_SAMPLE_3', NULL, NULL, 'INSTALLMENT', 'MATURE', 'BAD', 2, 2, '2025-01-03', NULL, '2025-01-01 00:02:00', '2025-01-01 00:02:00', 'PASSED', 'TEST_SOURCE_EVENT_ID_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_label_sample` (`label_sample_id`, `hit_fact_id`, `subject_type`, `subject_hash`, `institution_id`, `product_id`, `sample_type`, `label_status`, `good_bad_flag`, `overdue_days`, `max_overdue_days`, `observation_time`, `performance_start_time`, `performance_end_time`, `matured_time`, `point_in_time_status`, `source_event_id`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011503, 910000000000011053, 'CUSTOMER', 'TEST_RISK_LIST_LABEL_SAMPLE_4', NULL, NULL, 'INSTALLMENT', 'MATURE', 'BAD', 3, 3, '2025-01-04', NULL, '2025-01-01 00:03:00', '2025-01-01 00:03:00', 'PASSED', 'TEST_SOURCE_EVENT_ID_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_label_sample` (`label_sample_id`, `hit_fact_id`, `subject_type`, `subject_hash`, `institution_id`, `product_id`, `sample_type`, `label_status`, `good_bad_flag`, `overdue_days`, `max_overdue_days`, `observation_time`, `performance_start_time`, `performance_end_time`, `matured_time`, `point_in_time_status`, `source_event_id`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011504, 910000000000011054, 'CUSTOMER', 'TEST_RISK_LIST_LABEL_SAMPLE_5', NULL, NULL, 'INSTALLMENT', 'MATURE', 'BAD', 4, 4, '2025-01-05', NULL, '2025-01-01 00:04:00', '2025-01-01 00:04:00', 'PASSED', 'TEST_SOURCE_EVENT_ID_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_label_sample` (`label_sample_id`, `hit_fact_id`, `subject_type`, `subject_hash`, `institution_id`, `product_id`, `sample_type`, `label_status`, `good_bad_flag`, `overdue_days`, `max_overdue_days`, `observation_time`, `performance_start_time`, `performance_end_time`, `matured_time`, `point_in_time_status`, `source_event_id`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011505, 910000000000011055, 'CUSTOMER', 'TEST_RISK_LIST_LABEL_SAMPLE_6', NULL, NULL, 'INSTALLMENT', 'MATURE', 'BAD', 5, 5, '2025-01-06', NULL, '2025-01-01 00:05:00', '2025-01-01 00:05:00', 'PASSED', 'TEST_SOURCE_EVENT_ID_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_label_sample` (`label_sample_id`, `hit_fact_id`, `subject_type`, `subject_hash`, `institution_id`, `product_id`, `sample_type`, `label_status`, `good_bad_flag`, `overdue_days`, `max_overdue_days`, `observation_time`, `performance_start_time`, `performance_end_time`, `matured_time`, `point_in_time_status`, `source_event_id`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011506, 910000000000011056, 'CUSTOMER', 'TEST_RISK_LIST_LABEL_SAMPLE_7', NULL, NULL, 'INSTALLMENT', 'MATURE', 'BAD', 6, 6, '2025-01-07', NULL, '2025-01-01 00:06:00', '2025-01-01 00:06:00', 'PASSED', 'TEST_SOURCE_EVENT_ID_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_label_sample` (`label_sample_id`, `hit_fact_id`, `subject_type`, `subject_hash`, `institution_id`, `product_id`, `sample_type`, `label_status`, `good_bad_flag`, `overdue_days`, `max_overdue_days`, `observation_time`, `performance_start_time`, `performance_end_time`, `matured_time`, `point_in_time_status`, `source_event_id`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011507, 910000000000011057, 'CUSTOMER', 'TEST_RISK_LIST_LABEL_SAMPLE_8', NULL, NULL, 'INSTALLMENT', 'MATURE', 'BAD', 7, 7, '2025-01-08', NULL, '2025-01-01 00:07:00', '2025-01-01 00:07:00', 'PASSED', 'TEST_SOURCE_EVENT_ID_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_label_sample` (`label_sample_id`, `hit_fact_id`, `subject_type`, `subject_hash`, `institution_id`, `product_id`, `sample_type`, `label_status`, `good_bad_flag`, `overdue_days`, `max_overdue_days`, `observation_time`, `performance_start_time`, `performance_end_time`, `matured_time`, `point_in_time_status`, `source_event_id`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011508, 910000000000011058, 'CUSTOMER', 'TEST_RISK_LIST_LABEL_SAMPLE_9', NULL, NULL, 'INSTALLMENT', 'MATURE', 'BAD', 8, 8, '2025-01-09', NULL, '2025-01-01 00:08:00', '2025-01-01 00:08:00', 'PASSED', 'TEST_SOURCE_EVENT_ID_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_label_sample` (`label_sample_id`, `hit_fact_id`, `subject_type`, `subject_hash`, `institution_id`, `product_id`, `sample_type`, `label_status`, `good_bad_flag`, `overdue_days`, `max_overdue_days`, `observation_time`, `performance_start_time`, `performance_end_time`, `matured_time`, `point_in_time_status`, `source_event_id`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011509, 910000000000011059, 'CUSTOMER', 'TEST_RISK_LIST_LABEL_SAMPLE_10', NULL, NULL, 'INSTALLMENT', 'MATURE', 'BAD', 9, 9, '2025-01-10', NULL, '2025-01-01 00:09:00', '2025-01-01 00:09:00', 'PASSED', 'TEST_SOURCE_EVENT_ID_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_list_feature_wide (10 test rows)
INSERT INTO `risk_list_feature_wide` (`feature_id`, `subject_type`, `subject_hash`, `snapshot_time`, `institution_id`, `product_id`, `scoring_version`, `tier1_hit_count`, `tier2_hit_count`, `tier3_hit_count`, `recent_hit_days`, `max_severity`, `institution_credibility`, `product_similarity`, `raw_score`, `list_level`, `detail_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011600, 'CUSTOMER', 'TEST_RISK_LIST_FEATURE_WIDE_1', '2025-01-01', NULL, NULL, 'V1', 0, 0, 0, NULL, 'HIGH', NULL, NULL, NULL, 'B', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_feature_wide` (`feature_id`, `subject_type`, `subject_hash`, `snapshot_time`, `institution_id`, `product_id`, `scoring_version`, `tier1_hit_count`, `tier2_hit_count`, `tier3_hit_count`, `recent_hit_days`, `max_severity`, `institution_credibility`, `product_similarity`, `raw_score`, `list_level`, `detail_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011601, 'CUSTOMER', 'TEST_RISK_LIST_FEATURE_WIDE_2', '2025-01-02', NULL, NULL, 'V1', 0, 0, 0, NULL, 'HIGH', NULL, NULL, NULL, 'B', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_feature_wide` (`feature_id`, `subject_type`, `subject_hash`, `snapshot_time`, `institution_id`, `product_id`, `scoring_version`, `tier1_hit_count`, `tier2_hit_count`, `tier3_hit_count`, `recent_hit_days`, `max_severity`, `institution_credibility`, `product_similarity`, `raw_score`, `list_level`, `detail_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011602, 'CUSTOMER', 'TEST_RISK_LIST_FEATURE_WIDE_3', '2025-01-03', NULL, NULL, 'V1', 0, 0, 0, NULL, 'HIGH', NULL, NULL, NULL, 'B', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_feature_wide` (`feature_id`, `subject_type`, `subject_hash`, `snapshot_time`, `institution_id`, `product_id`, `scoring_version`, `tier1_hit_count`, `tier2_hit_count`, `tier3_hit_count`, `recent_hit_days`, `max_severity`, `institution_credibility`, `product_similarity`, `raw_score`, `list_level`, `detail_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011603, 'CUSTOMER', 'TEST_RISK_LIST_FEATURE_WIDE_4', '2025-01-04', NULL, NULL, 'V1', 0, 0, 0, NULL, 'HIGH', NULL, NULL, NULL, 'B', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_feature_wide` (`feature_id`, `subject_type`, `subject_hash`, `snapshot_time`, `institution_id`, `product_id`, `scoring_version`, `tier1_hit_count`, `tier2_hit_count`, `tier3_hit_count`, `recent_hit_days`, `max_severity`, `institution_credibility`, `product_similarity`, `raw_score`, `list_level`, `detail_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011604, 'CUSTOMER', 'TEST_RISK_LIST_FEATURE_WIDE_5', '2025-01-05', NULL, NULL, 'V1', 0, 0, 0, NULL, 'HIGH', NULL, NULL, NULL, 'B', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_feature_wide` (`feature_id`, `subject_type`, `subject_hash`, `snapshot_time`, `institution_id`, `product_id`, `scoring_version`, `tier1_hit_count`, `tier2_hit_count`, `tier3_hit_count`, `recent_hit_days`, `max_severity`, `institution_credibility`, `product_similarity`, `raw_score`, `list_level`, `detail_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011605, 'CUSTOMER', 'TEST_RISK_LIST_FEATURE_WIDE_6', '2025-01-06', NULL, NULL, 'V1', 0, 0, 0, NULL, 'HIGH', NULL, NULL, NULL, 'B', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_feature_wide` (`feature_id`, `subject_type`, `subject_hash`, `snapshot_time`, `institution_id`, `product_id`, `scoring_version`, `tier1_hit_count`, `tier2_hit_count`, `tier3_hit_count`, `recent_hit_days`, `max_severity`, `institution_credibility`, `product_similarity`, `raw_score`, `list_level`, `detail_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011606, 'CUSTOMER', 'TEST_RISK_LIST_FEATURE_WIDE_7', '2025-01-07', NULL, NULL, 'V1', 0, 0, 0, NULL, 'HIGH', NULL, NULL, NULL, 'B', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_feature_wide` (`feature_id`, `subject_type`, `subject_hash`, `snapshot_time`, `institution_id`, `product_id`, `scoring_version`, `tier1_hit_count`, `tier2_hit_count`, `tier3_hit_count`, `recent_hit_days`, `max_severity`, `institution_credibility`, `product_similarity`, `raw_score`, `list_level`, `detail_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011607, 'CUSTOMER', 'TEST_RISK_LIST_FEATURE_WIDE_8', '2025-01-08', NULL, NULL, 'V1', 0, 0, 0, NULL, 'HIGH', NULL, NULL, NULL, 'B', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_feature_wide` (`feature_id`, `subject_type`, `subject_hash`, `snapshot_time`, `institution_id`, `product_id`, `scoring_version`, `tier1_hit_count`, `tier2_hit_count`, `tier3_hit_count`, `recent_hit_days`, `max_severity`, `institution_credibility`, `product_similarity`, `raw_score`, `list_level`, `detail_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011608, 'CUSTOMER', 'TEST_RISK_LIST_FEATURE_WIDE_9', '2025-01-09', NULL, NULL, 'V1', 0, 0, 0, NULL, 'HIGH', NULL, NULL, NULL, 'B', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_feature_wide` (`feature_id`, `subject_type`, `subject_hash`, `snapshot_time`, `institution_id`, `product_id`, `scoring_version`, `tier1_hit_count`, `tier2_hit_count`, `tier3_hit_count`, `recent_hit_days`, `max_severity`, `institution_credibility`, `product_similarity`, `raw_score`, `list_level`, `detail_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011609, 'CUSTOMER', 'TEST_RISK_LIST_FEATURE_WIDE_10', '2025-01-10', NULL, NULL, 'V1', 0, 0, 0, NULL, 'HIGH', NULL, NULL, NULL, 'B', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_list_institution_dim (10 test rows)
INSERT INTO `risk_list_institution_dim` (`institution_id`, `institution_code`, `institution_name`, `institution_level`, `institution_type`, `country_code`, `credibility_score`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011700, 'TEST_RISK_LIST_INSTITUTION_DIM_1', 'TEST_INSTITUTION_NAME_1', 'TEST_INSTITUTION_LEVEL_1', 'TEST_INSTITUTION_TYPE_1', 'MX', 1.000000, 'ACTIVE', NULL, '2026-01-01 00:00:00', 1, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_institution_dim` (`institution_id`, `institution_code`, `institution_name`, `institution_level`, `institution_type`, `country_code`, `credibility_score`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011701, 'TEST_RISK_LIST_INSTITUTION_DIM_2', 'TEST_INSTITUTION_NAME_2', 'TEST_INSTITUTION_LEVEL_2', 'TEST_INSTITUTION_TYPE_2', 'MX', 1.000000, 'ACTIVE', NULL, '2026-01-02 00:00:00', 2, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_institution_dim` (`institution_id`, `institution_code`, `institution_name`, `institution_level`, `institution_type`, `country_code`, `credibility_score`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011702, 'TEST_RISK_LIST_INSTITUTION_DIM_3', 'TEST_INSTITUTION_NAME_3', 'TEST_INSTITUTION_LEVEL_3', 'TEST_INSTITUTION_TYPE_3', 'MX', 1.000000, 'ACTIVE', NULL, '2026-01-03 00:00:00', 3, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_institution_dim` (`institution_id`, `institution_code`, `institution_name`, `institution_level`, `institution_type`, `country_code`, `credibility_score`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011703, 'TEST_RISK_LIST_INSTITUTION_DIM_4', 'TEST_INSTITUTION_NAME_4', 'TEST_INSTITUTION_LEVEL_4', 'TEST_INSTITUTION_TYPE_4', 'MX', 1.000000, 'ACTIVE', NULL, '2026-01-04 00:00:00', 4, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_institution_dim` (`institution_id`, `institution_code`, `institution_name`, `institution_level`, `institution_type`, `country_code`, `credibility_score`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011704, 'TEST_RISK_LIST_INSTITUTION_DIM_5', 'TEST_INSTITUTION_NAME_5', 'TEST_INSTITUTION_LEVEL_5', 'TEST_INSTITUTION_TYPE_5', 'MX', 1.000000, 'ACTIVE', NULL, '2026-01-05 00:00:00', 5, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_institution_dim` (`institution_id`, `institution_code`, `institution_name`, `institution_level`, `institution_type`, `country_code`, `credibility_score`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011705, 'TEST_RISK_LIST_INSTITUTION_DIM_6', 'TEST_INSTITUTION_NAME_6', 'TEST_INSTITUTION_LEVEL_6', 'TEST_INSTITUTION_TYPE_6', 'MX', 1.000000, 'ACTIVE', NULL, '2026-01-06 00:00:00', 6, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_institution_dim` (`institution_id`, `institution_code`, `institution_name`, `institution_level`, `institution_type`, `country_code`, `credibility_score`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011706, 'TEST_RISK_LIST_INSTITUTION_DIM_7', 'TEST_INSTITUTION_NAME_7', 'TEST_INSTITUTION_LEVEL_7', 'TEST_INSTITUTION_TYPE_7', 'MX', 1.000000, 'ACTIVE', NULL, '2026-01-07 00:00:00', 7, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_institution_dim` (`institution_id`, `institution_code`, `institution_name`, `institution_level`, `institution_type`, `country_code`, `credibility_score`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011707, 'TEST_RISK_LIST_INSTITUTION_DIM_8', 'TEST_INSTITUTION_NAME_8', 'TEST_INSTITUTION_LEVEL_8', 'TEST_INSTITUTION_TYPE_8', 'MX', 1.000000, 'ACTIVE', NULL, '2026-01-08 00:00:00', 8, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_institution_dim` (`institution_id`, `institution_code`, `institution_name`, `institution_level`, `institution_type`, `country_code`, `credibility_score`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011708, 'TEST_RISK_LIST_INSTITUTION_DIM_9', 'TEST_INSTITUTION_NAME_9', 'TEST_INSTITUTION_LEVEL_9', 'TEST_INSTITUTION_TYPE_9', 'MX', 1.000000, 'ACTIVE', NULL, '2026-01-09 00:00:00', 9, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_institution_dim` (`institution_id`, `institution_code`, `institution_name`, `institution_level`, `institution_type`, `country_code`, `credibility_score`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011709, 'TEST_RISK_LIST_INSTITUTION_DIM_10', 'TEST_INSTITUTION_NAME_10', 'TEST_INSTITUTION_LEVEL_10', 'TEST_INSTITUTION_TYPE_10', 'MX', 1.000000, 'ACTIVE', NULL, '2026-01-10 00:00:00', 10, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_list_product_dim (10 test rows)
INSERT INTO `risk_list_product_dim` (`product_dim_id`, `product_code`, `product_name`, `institution_id`, `product_type`, `term_min`, `term_max`, `installment_count`, `country_code`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011800, 'TEST_RISK_LIST_PRODUCT_DIM_1', 'TEST_PRODUCT_NAME_1', NULL, 'TEST_PRODUCT_TYPE_1', 0, 0, 0, 'MX', 'ACTIVE', NULL, '2026-01-01 00:00:00', 1, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_product_dim` (`product_dim_id`, `product_code`, `product_name`, `institution_id`, `product_type`, `term_min`, `term_max`, `installment_count`, `country_code`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011801, 'TEST_RISK_LIST_PRODUCT_DIM_2', 'TEST_PRODUCT_NAME_2', NULL, 'TEST_PRODUCT_TYPE_2', 0, 0, 0, 'MX', 'ACTIVE', NULL, '2026-01-02 00:00:00', 2, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_product_dim` (`product_dim_id`, `product_code`, `product_name`, `institution_id`, `product_type`, `term_min`, `term_max`, `installment_count`, `country_code`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011802, 'TEST_RISK_LIST_PRODUCT_DIM_3', 'TEST_PRODUCT_NAME_3', NULL, 'TEST_PRODUCT_TYPE_3', 0, 0, 0, 'MX', 'ACTIVE', NULL, '2026-01-03 00:00:00', 3, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_product_dim` (`product_dim_id`, `product_code`, `product_name`, `institution_id`, `product_type`, `term_min`, `term_max`, `installment_count`, `country_code`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011803, 'TEST_RISK_LIST_PRODUCT_DIM_4', 'TEST_PRODUCT_NAME_4', NULL, 'TEST_PRODUCT_TYPE_4', 0, 0, 0, 'MX', 'ACTIVE', NULL, '2026-01-04 00:00:00', 4, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_product_dim` (`product_dim_id`, `product_code`, `product_name`, `institution_id`, `product_type`, `term_min`, `term_max`, `installment_count`, `country_code`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011804, 'TEST_RISK_LIST_PRODUCT_DIM_5', 'TEST_PRODUCT_NAME_5', NULL, 'TEST_PRODUCT_TYPE_5', 0, 0, 0, 'MX', 'ACTIVE', NULL, '2026-01-05 00:00:00', 5, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_product_dim` (`product_dim_id`, `product_code`, `product_name`, `institution_id`, `product_type`, `term_min`, `term_max`, `installment_count`, `country_code`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011805, 'TEST_RISK_LIST_PRODUCT_DIM_6', 'TEST_PRODUCT_NAME_6', NULL, 'TEST_PRODUCT_TYPE_6', 0, 0, 0, 'MX', 'ACTIVE', NULL, '2026-01-06 00:00:00', 6, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_product_dim` (`product_dim_id`, `product_code`, `product_name`, `institution_id`, `product_type`, `term_min`, `term_max`, `installment_count`, `country_code`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011806, 'TEST_RISK_LIST_PRODUCT_DIM_7', 'TEST_PRODUCT_NAME_7', NULL, 'TEST_PRODUCT_TYPE_7', 0, 0, 0, 'MX', 'ACTIVE', NULL, '2026-01-07 00:00:00', 7, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_product_dim` (`product_dim_id`, `product_code`, `product_name`, `institution_id`, `product_type`, `term_min`, `term_max`, `installment_count`, `country_code`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011807, 'TEST_RISK_LIST_PRODUCT_DIM_8', 'TEST_PRODUCT_NAME_8', NULL, 'TEST_PRODUCT_TYPE_8', 0, 0, 0, 'MX', 'ACTIVE', NULL, '2026-01-08 00:00:00', 8, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_product_dim` (`product_dim_id`, `product_code`, `product_name`, `institution_id`, `product_type`, `term_min`, `term_max`, `installment_count`, `country_code`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011808, 'TEST_RISK_LIST_PRODUCT_DIM_9', 'TEST_PRODUCT_NAME_9', NULL, 'TEST_PRODUCT_TYPE_9', 0, 0, 0, 'MX', 'ACTIVE', NULL, '2026-01-09 00:00:00', 9, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_list_product_dim` (`product_dim_id`, `product_code`, `product_name`, `institution_id`, `product_type`, `term_min`, `term_max`, `installment_count`, `country_code`, `dim_status`, `effective_time`, `expire_time`, `version_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011809, 'TEST_RISK_LIST_PRODUCT_DIM_10', 'TEST_PRODUCT_NAME_10', NULL, 'TEST_PRODUCT_TYPE_10', 0, 0, 0, 'MX', 'ACTIVE', NULL, '2026-01-10 00:00:00', 10, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_external_budget (10 test rows)
INSERT INTO `risk_external_budget` (`budget_id`, `datasource_code`, `period_type`, `budget_date`, `scene_code`, `product_id`, `quota_limit`, `used_count`, `cost_limit`, `cost_amount`, `alert_threshold`, `budget_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011900, 'TEST_DATASOURCE_CODE_1', 'DAILY', '2025-01-01', 'TEST_SCENE_CODE_1', 910000000000000000, 0, 0, 0.0000, 0.0000, 0.800000, 'ACTIVE', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_budget` (`budget_id`, `datasource_code`, `period_type`, `budget_date`, `scene_code`, `product_id`, `quota_limit`, `used_count`, `cost_limit`, `cost_amount`, `alert_threshold`, `budget_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011901, 'TEST_DATASOURCE_CODE_2', 'DAILY', '2025-01-02', 'TEST_SCENE_CODE_2', 910000000000000001, 0, 0, 0.0000, 0.0000, 0.800000, 'ACTIVE', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_budget` (`budget_id`, `datasource_code`, `period_type`, `budget_date`, `scene_code`, `product_id`, `quota_limit`, `used_count`, `cost_limit`, `cost_amount`, `alert_threshold`, `budget_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011902, 'TEST_DATASOURCE_CODE_3', 'DAILY', '2025-01-03', 'TEST_SCENE_CODE_3', 910000000000000002, 0, 0, 0.0000, 0.0000, 0.800000, 'ACTIVE', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_budget` (`budget_id`, `datasource_code`, `period_type`, `budget_date`, `scene_code`, `product_id`, `quota_limit`, `used_count`, `cost_limit`, `cost_amount`, `alert_threshold`, `budget_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011903, 'TEST_DATASOURCE_CODE_4', 'DAILY', '2025-01-04', 'TEST_SCENE_CODE_4', 910000000000000003, 0, 0, 0.0000, 0.0000, 0.800000, 'ACTIVE', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_budget` (`budget_id`, `datasource_code`, `period_type`, `budget_date`, `scene_code`, `product_id`, `quota_limit`, `used_count`, `cost_limit`, `cost_amount`, `alert_threshold`, `budget_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011904, 'TEST_DATASOURCE_CODE_5', 'DAILY', '2025-01-05', 'TEST_SCENE_CODE_5', 910000000000000004, 0, 0, 0.0000, 0.0000, 0.800000, 'ACTIVE', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_budget` (`budget_id`, `datasource_code`, `period_type`, `budget_date`, `scene_code`, `product_id`, `quota_limit`, `used_count`, `cost_limit`, `cost_amount`, `alert_threshold`, `budget_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011905, 'TEST_DATASOURCE_CODE_6', 'DAILY', '2025-01-06', 'TEST_SCENE_CODE_6', 910000000000000005, 0, 0, 0.0000, 0.0000, 0.800000, 'ACTIVE', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_budget` (`budget_id`, `datasource_code`, `period_type`, `budget_date`, `scene_code`, `product_id`, `quota_limit`, `used_count`, `cost_limit`, `cost_amount`, `alert_threshold`, `budget_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011906, 'TEST_DATASOURCE_CODE_7', 'DAILY', '2025-01-07', 'TEST_SCENE_CODE_7', 910000000000000006, 0, 0, 0.0000, 0.0000, 0.800000, 'ACTIVE', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_budget` (`budget_id`, `datasource_code`, `period_type`, `budget_date`, `scene_code`, `product_id`, `quota_limit`, `used_count`, `cost_limit`, `cost_amount`, `alert_threshold`, `budget_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011907, 'TEST_DATASOURCE_CODE_8', 'DAILY', '2025-01-08', 'TEST_SCENE_CODE_8', 910000000000000007, 0, 0, 0.0000, 0.0000, 0.800000, 'ACTIVE', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_budget` (`budget_id`, `datasource_code`, `period_type`, `budget_date`, `scene_code`, `product_id`, `quota_limit`, `used_count`, `cost_limit`, `cost_amount`, `alert_threshold`, `budget_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011908, 'TEST_DATASOURCE_CODE_9', 'DAILY', '2025-01-09', 'TEST_SCENE_CODE_9', 910000000000000008, 0, 0, 0.0000, 0.0000, 0.800000, 'ACTIVE', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_budget` (`budget_id`, `datasource_code`, `period_type`, `budget_date`, `scene_code`, `product_id`, `quota_limit`, `used_count`, `cost_limit`, `cost_amount`, `alert_threshold`, `budget_status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000011909, 'TEST_DATASOURCE_CODE_10', 'DAILY', '2025-01-10', 'TEST_SCENE_CODE_10', 910000000000000009, 0, 0, 0.0000, 0.0000, 0.800000, 'ACTIVE', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_external_cache (10 test rows)
INSERT INTO `risk_external_cache` (`cache_id`, `datasource_code`, `subject_type`, `subject_hash`, `cache_key`, `data_version`, `response_status`, `response_json`, `response_hash`, `fetched_time`, `expire_time`, `cost_amount`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012000, 'TEST_DATASOURCE_CODE_1', 'CUSTOMER', 'TEST_RISK_EXTERNAL_CACHE_1', 'TEST_RISK_EXTERNAL_CACHE_1', 'TEST_DATA_VERSION_1', 'SUCCESS', NULL, 'TEST_RESPONSE_HASH_1', '2025-01-01 00:00:00', '2025-01-01', 0.0000, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_cache` (`cache_id`, `datasource_code`, `subject_type`, `subject_hash`, `cache_key`, `data_version`, `response_status`, `response_json`, `response_hash`, `fetched_time`, `expire_time`, `cost_amount`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012001, 'TEST_DATASOURCE_CODE_2', 'CUSTOMER', 'TEST_RISK_EXTERNAL_CACHE_2', 'TEST_RISK_EXTERNAL_CACHE_2', 'TEST_DATA_VERSION_2', 'SUCCESS', NULL, 'TEST_RESPONSE_HASH_2', '2025-01-01 00:01:00', '2025-01-02', 0.0000, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_cache` (`cache_id`, `datasource_code`, `subject_type`, `subject_hash`, `cache_key`, `data_version`, `response_status`, `response_json`, `response_hash`, `fetched_time`, `expire_time`, `cost_amount`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012002, 'TEST_DATASOURCE_CODE_3', 'CUSTOMER', 'TEST_RISK_EXTERNAL_CACHE_3', 'TEST_RISK_EXTERNAL_CACHE_3', 'TEST_DATA_VERSION_3', 'SUCCESS', NULL, 'TEST_RESPONSE_HASH_3', '2025-01-01 00:02:00', '2025-01-03', 0.0000, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_cache` (`cache_id`, `datasource_code`, `subject_type`, `subject_hash`, `cache_key`, `data_version`, `response_status`, `response_json`, `response_hash`, `fetched_time`, `expire_time`, `cost_amount`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012003, 'TEST_DATASOURCE_CODE_4', 'CUSTOMER', 'TEST_RISK_EXTERNAL_CACHE_4', 'TEST_RISK_EXTERNAL_CACHE_4', 'TEST_DATA_VERSION_4', 'SUCCESS', NULL, 'TEST_RESPONSE_HASH_4', '2025-01-01 00:03:00', '2025-01-04', 0.0000, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_cache` (`cache_id`, `datasource_code`, `subject_type`, `subject_hash`, `cache_key`, `data_version`, `response_status`, `response_json`, `response_hash`, `fetched_time`, `expire_time`, `cost_amount`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012004, 'TEST_DATASOURCE_CODE_5', 'CUSTOMER', 'TEST_RISK_EXTERNAL_CACHE_5', 'TEST_RISK_EXTERNAL_CACHE_5', 'TEST_DATA_VERSION_5', 'SUCCESS', NULL, 'TEST_RESPONSE_HASH_5', '2025-01-01 00:04:00', '2025-01-05', 0.0000, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_cache` (`cache_id`, `datasource_code`, `subject_type`, `subject_hash`, `cache_key`, `data_version`, `response_status`, `response_json`, `response_hash`, `fetched_time`, `expire_time`, `cost_amount`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012005, 'TEST_DATASOURCE_CODE_6', 'CUSTOMER', 'TEST_RISK_EXTERNAL_CACHE_6', 'TEST_RISK_EXTERNAL_CACHE_6', 'TEST_DATA_VERSION_6', 'SUCCESS', NULL, 'TEST_RESPONSE_HASH_6', '2025-01-01 00:05:00', '2025-01-06', 0.0000, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_cache` (`cache_id`, `datasource_code`, `subject_type`, `subject_hash`, `cache_key`, `data_version`, `response_status`, `response_json`, `response_hash`, `fetched_time`, `expire_time`, `cost_amount`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012006, 'TEST_DATASOURCE_CODE_7', 'CUSTOMER', 'TEST_RISK_EXTERNAL_CACHE_7', 'TEST_RISK_EXTERNAL_CACHE_7', 'TEST_DATA_VERSION_7', 'SUCCESS', NULL, 'TEST_RESPONSE_HASH_7', '2025-01-01 00:06:00', '2025-01-07', 0.0000, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_cache` (`cache_id`, `datasource_code`, `subject_type`, `subject_hash`, `cache_key`, `data_version`, `response_status`, `response_json`, `response_hash`, `fetched_time`, `expire_time`, `cost_amount`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012007, 'TEST_DATASOURCE_CODE_8', 'CUSTOMER', 'TEST_RISK_EXTERNAL_CACHE_8', 'TEST_RISK_EXTERNAL_CACHE_8', 'TEST_DATA_VERSION_8', 'SUCCESS', NULL, 'TEST_RESPONSE_HASH_8', '2025-01-01 00:07:00', '2025-01-08', 0.0000, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_cache` (`cache_id`, `datasource_code`, `subject_type`, `subject_hash`, `cache_key`, `data_version`, `response_status`, `response_json`, `response_hash`, `fetched_time`, `expire_time`, `cost_amount`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012008, 'TEST_DATASOURCE_CODE_9', 'CUSTOMER', 'TEST_RISK_EXTERNAL_CACHE_9', 'TEST_RISK_EXTERNAL_CACHE_9', 'TEST_DATA_VERSION_9', 'SUCCESS', NULL, 'TEST_RESPONSE_HASH_9', '2025-01-01 00:08:00', '2025-01-09', 0.0000, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_external_cache` (`cache_id`, `datasource_code`, `subject_type`, `subject_hash`, `cache_key`, `data_version`, `response_status`, `response_json`, `response_hash`, `fetched_time`, `expire_time`, `cost_amount`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012009, 'TEST_DATASOURCE_CODE_10', 'CUSTOMER', 'TEST_RISK_EXTERNAL_CACHE_10', 'TEST_RISK_EXTERNAL_CACHE_10', 'TEST_DATA_VERSION_10', 'SUCCESS', NULL, 'TEST_RESPONSE_HASH_10', '2025-01-01 00:09:00', '2025-01-10', 0.0000, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- risk_model_monitor_snapshot (10 test rows)
INSERT INTO `risk_model_monitor_snapshot` (`snapshot_id`, `model_id`, `model_version_id`, `model_code`, `model_version`, `window_type`, `window_start_time`, `window_end_time`, `sample_count`, `mature_sample_count`, `psi`, `ks`, `auc`, `calibration`, `alert_level`, `metrics_json`, `report_uri`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012100, 910000000000000000, 910000000000000000, 'TEST_MODEL_CODE_1', 'TEST_MODEL_VERSION_1', 'TEST_WINDOW_TYPE', '2025-01-01', '2025-01-01', 0, 0, NULL, NULL, NULL, NULL, 'NORMAL', NULL, 'TEST_REPORT_URI_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_model_monitor_snapshot` (`snapshot_id`, `model_id`, `model_version_id`, `model_code`, `model_version`, `window_type`, `window_start_time`, `window_end_time`, `sample_count`, `mature_sample_count`, `psi`, `ks`, `auc`, `calibration`, `alert_level`, `metrics_json`, `report_uri`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012101, 910000000000000001, 910000000000000001, 'TEST_MODEL_CODE_2', 'TEST_MODEL_VERSION_2', 'TEST_WINDOW_TYPE', '2025-01-02', '2025-01-02', 0, 0, NULL, NULL, NULL, NULL, 'NORMAL', NULL, 'TEST_REPORT_URI_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_model_monitor_snapshot` (`snapshot_id`, `model_id`, `model_version_id`, `model_code`, `model_version`, `window_type`, `window_start_time`, `window_end_time`, `sample_count`, `mature_sample_count`, `psi`, `ks`, `auc`, `calibration`, `alert_level`, `metrics_json`, `report_uri`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012102, 910000000000000002, 910000000000000002, 'TEST_MODEL_CODE_3', 'TEST_MODEL_VERSION_3', 'TEST_WINDOW_TYPE', '2025-01-03', '2025-01-03', 0, 0, NULL, NULL, NULL, NULL, 'NORMAL', NULL, 'TEST_REPORT_URI_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_model_monitor_snapshot` (`snapshot_id`, `model_id`, `model_version_id`, `model_code`, `model_version`, `window_type`, `window_start_time`, `window_end_time`, `sample_count`, `mature_sample_count`, `psi`, `ks`, `auc`, `calibration`, `alert_level`, `metrics_json`, `report_uri`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012103, 910000000000000003, 910000000000000003, 'TEST_MODEL_CODE_4', 'TEST_MODEL_VERSION_4', 'TEST_WINDOW_TYPE', '2025-01-04', '2025-01-04', 0, 0, NULL, NULL, NULL, NULL, 'NORMAL', NULL, 'TEST_REPORT_URI_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_model_monitor_snapshot` (`snapshot_id`, `model_id`, `model_version_id`, `model_code`, `model_version`, `window_type`, `window_start_time`, `window_end_time`, `sample_count`, `mature_sample_count`, `psi`, `ks`, `auc`, `calibration`, `alert_level`, `metrics_json`, `report_uri`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012104, 910000000000000004, 910000000000000004, 'TEST_MODEL_CODE_5', 'TEST_MODEL_VERSION_5', 'TEST_WINDOW_TYPE', '2025-01-05', '2025-01-05', 0, 0, NULL, NULL, NULL, NULL, 'NORMAL', NULL, 'TEST_REPORT_URI_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_model_monitor_snapshot` (`snapshot_id`, `model_id`, `model_version_id`, `model_code`, `model_version`, `window_type`, `window_start_time`, `window_end_time`, `sample_count`, `mature_sample_count`, `psi`, `ks`, `auc`, `calibration`, `alert_level`, `metrics_json`, `report_uri`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012105, 910000000000000005, 910000000000000005, 'TEST_MODEL_CODE_6', 'TEST_MODEL_VERSION_6', 'TEST_WINDOW_TYPE', '2025-01-06', '2025-01-06', 0, 0, NULL, NULL, NULL, NULL, 'NORMAL', NULL, 'TEST_REPORT_URI_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_model_monitor_snapshot` (`snapshot_id`, `model_id`, `model_version_id`, `model_code`, `model_version`, `window_type`, `window_start_time`, `window_end_time`, `sample_count`, `mature_sample_count`, `psi`, `ks`, `auc`, `calibration`, `alert_level`, `metrics_json`, `report_uri`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012106, 910000000000000006, 910000000000000006, 'TEST_MODEL_CODE_7', 'TEST_MODEL_VERSION_7', 'TEST_WINDOW_TYPE', '2025-01-07', '2025-01-07', 0, 0, NULL, NULL, NULL, NULL, 'NORMAL', NULL, 'TEST_REPORT_URI_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_model_monitor_snapshot` (`snapshot_id`, `model_id`, `model_version_id`, `model_code`, `model_version`, `window_type`, `window_start_time`, `window_end_time`, `sample_count`, `mature_sample_count`, `psi`, `ks`, `auc`, `calibration`, `alert_level`, `metrics_json`, `report_uri`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012107, 910000000000000007, 910000000000000007, 'TEST_MODEL_CODE_8', 'TEST_MODEL_VERSION_8', 'TEST_WINDOW_TYPE', '2025-01-08', '2025-01-08', 0, 0, NULL, NULL, NULL, NULL, 'NORMAL', NULL, 'TEST_REPORT_URI_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_model_monitor_snapshot` (`snapshot_id`, `model_id`, `model_version_id`, `model_code`, `model_version`, `window_type`, `window_start_time`, `window_end_time`, `sample_count`, `mature_sample_count`, `psi`, `ks`, `auc`, `calibration`, `alert_level`, `metrics_json`, `report_uri`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012108, 910000000000000008, 910000000000000008, 'TEST_MODEL_CODE_9', 'TEST_MODEL_VERSION_9', 'TEST_WINDOW_TYPE', '2025-01-09', '2025-01-09', 0, 0, NULL, NULL, NULL, NULL, 'NORMAL', NULL, 'TEST_REPORT_URI_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `risk_model_monitor_snapshot` (`snapshot_id`, `model_id`, `model_version_id`, `model_code`, `model_version`, `window_type`, `window_start_time`, `window_end_time`, `sample_count`, `mature_sample_count`, `psi`, `ks`, `auc`, `calibration`, `alert_level`, `metrics_json`, `report_uri`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012109, 910000000000000009, 910000000000000009, 'TEST_MODEL_CODE_10', 'TEST_MODEL_VERSION_10', 'TEST_WINDOW_TYPE', '2025-01-10', '2025-01-10', 0, 0, NULL, NULL, NULL, NULL, 'NORMAL', NULL, 'TEST_REPORT_URI_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

INSERT INTO `risk_strategy_shadow_diff` (`diff_id`, `release_id`, `strategy_id`, `strategy_version_id`, `strategy_version`, `champion_release_id`, `decision_id`, `request_id`, `product_id`, `channel`, `decision_time`, `different_flag`, `failed_flag`, `failure_reason`, `impact_scope`, `champion_nodes_json`, `shadow_nodes_json`, `result_summary_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012200, 910000000000020001, 910000000000000001, 910000000000000101, 'V1', 910000000000020101, 910000000000003001, 'TEST_SHADOW_REQUEST_1', 910000000000000011, 'APP', '2025-01-01 12:00:00', 'N', 'N', '', NULL, '["A"]', '["B"]', '{}', NULL, NULL, '2025-01-01 12:00:00', NULL, NULL, 'TEST_SHADOW_DIFF', '0');
INSERT INTO `risk_strategy_shadow_diff` (`diff_id`, `release_id`, `strategy_id`, `strategy_version_id`, `strategy_version`, `champion_release_id`, `decision_id`, `request_id`, `product_id`, `channel`, `decision_time`, `different_flag`, `failed_flag`, `failure_reason`, `impact_scope`, `champion_nodes_json`, `shadow_nodes_json`, `result_summary_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012201, 910000000000020002, 910000000000000002, 910000000000000102, 'V2', 910000000000020102, 910000000000003002, 'TEST_SHADOW_REQUEST_2', 910000000000000012, 'APP', '2025-01-02 12:00:00', 'Y', 'N', '', NULL, '["A"]', '["B"]', '{}', NULL, NULL, '2025-01-02 12:00:00', NULL, NULL, 'TEST_SHADOW_DIFF', '0');
INSERT INTO `risk_strategy_shadow_diff` (`diff_id`, `release_id`, `strategy_id`, `strategy_version_id`, `strategy_version`, `champion_release_id`, `decision_id`, `request_id`, `product_id`, `channel`, `decision_time`, `different_flag`, `failed_flag`, `failure_reason`, `impact_scope`, `champion_nodes_json`, `shadow_nodes_json`, `result_summary_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012202, 910000000000020003, 910000000000000003, 910000000000000103, 'V3', 910000000000020103, 910000000000003003, 'TEST_SHADOW_REQUEST_3', 910000000000000013, 'APP', '2025-01-03 12:00:00', 'N', 'N', '', NULL, '["A"]', '["B"]', '{}', NULL, NULL, '2025-01-03 12:00:00', NULL, NULL, 'TEST_SHADOW_DIFF', '0');
INSERT INTO `risk_strategy_shadow_diff` (`diff_id`, `release_id`, `strategy_id`, `strategy_version_id`, `strategy_version`, `champion_release_id`, `decision_id`, `request_id`, `product_id`, `channel`, `decision_time`, `different_flag`, `failed_flag`, `failure_reason`, `impact_scope`, `champion_nodes_json`, `shadow_nodes_json`, `result_summary_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012203, 910000000000020004, 910000000000000004, 910000000000000104, 'V4', 910000000000020104, 910000000000003004, 'TEST_SHADOW_REQUEST_4', 910000000000000014, 'APP', '2025-01-04 12:00:00', 'Y', 'N', '', NULL, '["A"]', '["B"]', '{}', NULL, NULL, '2025-01-04 12:00:00', NULL, NULL, 'TEST_SHADOW_DIFF', '0');
INSERT INTO `risk_strategy_shadow_diff` (`diff_id`, `release_id`, `strategy_id`, `strategy_version_id`, `strategy_version`, `champion_release_id`, `decision_id`, `request_id`, `product_id`, `channel`, `decision_time`, `different_flag`, `failed_flag`, `failure_reason`, `impact_scope`, `champion_nodes_json`, `shadow_nodes_json`, `result_summary_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012204, 910000000000020005, 910000000000000005, 910000000000000105, 'V5', 910000000000020105, 910000000000003005, 'TEST_SHADOW_REQUEST_5', 910000000000000015, 'APP', '2025-01-05 12:00:00', 'N', 'N', '', NULL, '["A"]', '["B"]', '{}', NULL, NULL, '2025-01-05 12:00:00', NULL, NULL, 'TEST_SHADOW_DIFF', '0');
INSERT INTO `risk_strategy_shadow_diff` (`diff_id`, `release_id`, `strategy_id`, `strategy_version_id`, `strategy_version`, `champion_release_id`, `decision_id`, `request_id`, `product_id`, `channel`, `decision_time`, `different_flag`, `failed_flag`, `failure_reason`, `impact_scope`, `champion_nodes_json`, `shadow_nodes_json`, `result_summary_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012205, 910000000000020006, 910000000000000006, 910000000000000106, 'V6', 910000000000020106, 910000000000003006, 'TEST_SHADOW_REQUEST_6', 910000000000000016, 'APP', '2025-01-06 12:00:00', 'Y', 'N', '', NULL, '["A"]', '["B"]', '{}', NULL, NULL, '2025-01-06 12:00:00', NULL, NULL, 'TEST_SHADOW_DIFF', '0');
INSERT INTO `risk_strategy_shadow_diff` (`diff_id`, `release_id`, `strategy_id`, `strategy_version_id`, `strategy_version`, `champion_release_id`, `decision_id`, `request_id`, `product_id`, `channel`, `decision_time`, `different_flag`, `failed_flag`, `failure_reason`, `impact_scope`, `champion_nodes_json`, `shadow_nodes_json`, `result_summary_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012206, 910000000000020007, 910000000000000007, 910000000000000107, 'V7', 910000000000020107, 910000000000003007, 'TEST_SHADOW_REQUEST_7', 910000000000000017, 'APP', '2025-01-07 12:00:00', 'N', 'N', '', NULL, '["A"]', '["B"]', '{}', NULL, NULL, '2025-01-07 12:00:00', NULL, NULL, 'TEST_SHADOW_DIFF', '0');
INSERT INTO `risk_strategy_shadow_diff` (`diff_id`, `release_id`, `strategy_id`, `strategy_version_id`, `strategy_version`, `champion_release_id`, `decision_id`, `request_id`, `product_id`, `channel`, `decision_time`, `different_flag`, `failed_flag`, `failure_reason`, `impact_scope`, `champion_nodes_json`, `shadow_nodes_json`, `result_summary_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012207, 910000000000020008, 910000000000000008, 910000000000000108, 'V8', 910000000000020108, 910000000000003008, 'TEST_SHADOW_REQUEST_8', 910000000000000018, 'APP', '2025-01-08 12:00:00', 'Y', 'N', '', NULL, '["A"]', '["B"]', '{}', NULL, NULL, '2025-01-08 12:00:00', NULL, NULL, 'TEST_SHADOW_DIFF', '0');
INSERT INTO `risk_strategy_shadow_diff` (`diff_id`, `release_id`, `strategy_id`, `strategy_version_id`, `strategy_version`, `champion_release_id`, `decision_id`, `request_id`, `product_id`, `channel`, `decision_time`, `different_flag`, `failed_flag`, `failure_reason`, `impact_scope`, `champion_nodes_json`, `shadow_nodes_json`, `result_summary_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012208, 910000000000020009, 910000000000000009, 910000000000000109, 'V9', 910000000000020109, 910000000000003009, 'TEST_SHADOW_REQUEST_9', 910000000000000019, 'APP', '2025-01-09 12:00:00', 'N', 'N', '', NULL, '["A"]', '["B"]', '{}', NULL, NULL, '2025-01-09 12:00:00', NULL, NULL, 'TEST_SHADOW_DIFF', '0');
INSERT INTO `risk_strategy_shadow_diff` (`diff_id`, `release_id`, `strategy_id`, `strategy_version_id`, `strategy_version`, `champion_release_id`, `decision_id`, `request_id`, `product_id`, `channel`, `decision_time`, `different_flag`, `failed_flag`, `failure_reason`, `impact_scope`, `champion_nodes_json`, `shadow_nodes_json`, `result_summary_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000012209, 910000000000020010, 910000000000000010, 910000000000000110, 'V10', 910000000000020110, 910000000000003010, 'TEST_SHADOW_REQUEST_10', 910000000000000020, 'APP', '2025-01-10 12:00:00', 'Y', 'N', '', NULL, '["A"]', '["B"]', '{}', NULL, NULL, '2025-01-10 12:00:00', NULL, NULL, 'TEST_SHADOW_DIFF', '0');
COMMIT;

-- 门店与员工经手事实与内部勾结预警
CREATE TABLE IF NOT EXISTS `risk_insider_fact` (
  `fact_id` bigint primary key,
  `fact_no` varchar(64),
  `decision_id` bigint,
  `apply_id` bigint,
  `customer_id` bigint,
  `scene_code` varchar(32),
  `product_id` bigint,
  `store_id` varchar(64),
  `store_no` varchar(64),
  `store_name` varchar(255),
  `employee_id` varchar(64),
  `employee_no` varchar(64),
  `employee_name` varchar(255),
  `salesperson_id` varchar(64),
  `salesperson_name` varchar(255),
  `operate_time` datetime(3),
  `decision_result` varchar(32),
  `final_flag` char(1) default 'N',
  `pass_flag` char(1) default 'N',
  `approved_amount` decimal(18,2),
  `outcome_status` varchar(32) default 'PENDING',
  `overdue_flag` char(1) default 'N',
  `bad_debt_flag` char(1) default 'N',
  `off_hours_flag` char(1) default 'N',
  `key_field_edit_count` int default 0,
  `batch_key` varchar(128),
  `source` varchar(32) default 'DECISION',
  `remark` varchar(500),
  `create_dept` bigint,
  `create_by` bigint,
  `create_time` datetime(3),
  `update_by` bigint,
  `update_time` datetime(3),
  `del_flag` char(1) default '0',
  unique key `uk_risk_insider_fact_decision` (`decision_id`),
  key `idx_risk_insider_fact_employee` (`employee_id`, `operate_time`),
  key `idx_risk_insider_fact_store` (`store_id`, `operate_time`),
  key `idx_risk_insider_fact_customer` (`customer_id`, `operate_time`)
);
CREATE TABLE IF NOT EXISTS `risk_insider_alert` (
  `alert_id` bigint primary key,
  `alert_no` varchar(64),
  `alert_type` varchar(64),
  `subject_type` varchar(32),
  `subject_key` varchar(128),
  `subject_ref_hash` varchar(64),
  `store_ref_hash` varchar(64),
  `employee_ref_hash` varchar(64),
  `alert_level` varchar(16),
  `alert_status` varchar(16) default 'OPEN',
  `review_status` varchar(16) default 'PENDING',
  `assignee_id` bigint,
  `assignee_name` varchar(128),
  `window_start_time` datetime(3),
  `window_end_time` datetime(3),
  `handled_count` int default 0,
  `pass_count` int default 0,
  `bad_debt_count` int default 0,
  `pass_rate` decimal(10,4),
  `bad_debt_rate` decimal(10,4),
  `peer_pass_rate` decimal(10,4),
  `peer_bad_debt_rate` decimal(10,4),
  `pass_rate_deviation` decimal(10,4),
  `bad_debt_rate_deviation` decimal(10,4),
  `off_hours_count_7d` int default 0,
  `customer_concentration_ratio` decimal(10,4),
  `key_field_edit_count` int default 0,
  `comparison_metrics` text,
  `evidence_data` text,
  `first_detected_time` datetime(3),
  `last_detected_time` datetime(3),
  `claim_time` datetime(3),
  `review_time` datetime(3),
  `closed_time` datetime(3),
  `review_result` varchar(16),
  `review_opinion` varchar(1000),
  `version` int default 0,
  `create_dept` bigint,
  `create_by` bigint,
  `create_time` datetime(3),
  `update_by` bigint,
  `update_time` datetime(3),
  `del_flag` char(1) default '0',
  unique key `uk_risk_insider_alert_no` (`alert_no`),
  key `idx_risk_insider_alert_subject` (`subject_type`, `subject_key`, `alert_status`),
  key `idx_risk_insider_alert_review` (`review_status`, `assignee_id`)
);

-- 版本化贷后策略、路由版本与影子/灰度差异证据
CREATE TABLE IF NOT EXISTS `risk_postloan_strategy` (
  `strategy_id` bigint primary key,
  `strategy_code` varchar(64) not null,
  `strategy_name` varchar(128) not null,
  `status` varchar(16) default 'ACTIVE',
  `current_version_id` bigint default null,
  `description` varchar(500) default '',
  `create_dept` bigint,
  `create_by` bigint,
  `create_time` datetime(3),
  `update_by` bigint,
  `update_time` datetime(3),
  `remark` varchar(500),
  `del_flag` char(1) default '0',
  unique key `uk_risk_postloan_strategy_code` (`strategy_code`)
);
CREATE TABLE IF NOT EXISTS `risk_postloan_strategy_version` (
  `version_id` bigint primary key,
  `strategy_id` bigint not null,
  `version_no` varchar(32) not null,
  `release_mode` varchar(16) default 'CHAMPION',
  `gray_percentage` decimal(5,2) default 100,
  `product_code` varchar(64) default '*',
  `overdue_stage` varchar(16) default 'ALL',
  `customer_group` varchar(64) default '*',
  `min_behavior_score` decimal(18,6),
  `max_behavior_score` decimal(18,6),
  `definition_json` text,
  `version_status` varchar(24) default 'PENDING_APPROVAL',
  `artifact_hash` varchar(64) default '',
  `submitted_by` varchar(64) default '',
  `approved_by` varchar(64) default '',
  `approved_time` datetime(3),
  `approval_opinion` varchar(500) default '',
  `effective_time` datetime(3),
  `expire_time` datetime(3),
  `previous_version_id` bigint,
  `priority` int default 100,
  `create_dept` bigint,
  `create_by` bigint,
  `create_time` datetime(3),
  `update_by` bigint,
  `update_time` datetime(3),
  `remark` varchar(500),
  `del_flag` char(1) default '0',
  unique key `uk_risk_postloan_version_no` (`strategy_id`, `version_no`),
  key `idx_risk_postloan_version_status` (`version_status`, `release_mode`),
  key `idx_risk_postloan_version_route` (`product_code`, `overdue_stage`, `customer_group`)
);
CREATE TABLE IF NOT EXISTS `risk_postloan_strategy_diff` (
  `diff_id` bigint primary key,
  `event_id` varchar(64) not null,
  `customer_id` bigint,
  `loan_contract_id` bigint,
  `champion_version_id` bigint,
  `candidate_version_id` bigint not null,
  `candidate_mode` varchar(16) not null,
  `applied_flag` char(1) default 'N',
  `champion_result_json` text,
  `candidate_result_json` text,
  `diff_json` text,
  `occurred_time` datetime(3),
  `create_time` datetime(3),
  `del_flag` char(1) default '0',
  key `idx_risk_postloan_diff_event` (`event_id`),
  key `idx_risk_postloan_diff_candidate` (`candidate_version_id`, `occurred_time`)
);

-- risk_metric_definition: 版本化指标定义
CREATE TABLE IF NOT EXISTS `risk_metric_definition` (
  `definition_id` BIGINT NOT NULL COMMENT '指标定义ID',
  `metric_code` VARCHAR(64) NOT NULL COMMENT '指标编码',
  `metric_name` VARCHAR(128) NOT NULL COMMENT '指标名称',
  `version_no` INT NOT NULL COMMENT '版本号',
  `window_type` VARCHAR(16) NOT NULL DEFAULT 'DAY' COMMENT '窗口类型(DAY/WEEK/MONTH)',
  `window_days` INT DEFAULT 30 COMMENT '计算窗口天数',
  `definition_json` TEXT NOT NULL COMMENT '指标业务定义与口径(JSON)',
  `definition_hash` VARCHAR(64) DEFAULT '' COMMENT '定义摘要',
  `data_source` VARCHAR(64) DEFAULT '' COMMENT '数据来源',
  `status` VARCHAR(16) DEFAULT 'ACTIVE' COMMENT '状态(ACTIVE/ARCHIVED)',
  `effective_time` DATETIME(3) DEFAULT NULL COMMENT '生效时间',
  `change_note` VARCHAR(500) DEFAULT '' COMMENT '口径变更说明',
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME(3) DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME(3) DEFAULT NULL,
  `remark` VARCHAR(500) DEFAULT NULL,
  `del_flag` CHAR(1) DEFAULT '0',
  PRIMARY KEY (`definition_id`),
  UNIQUE KEY `uk_risk_metric_code_version` (`metric_code`, `version_no`),
  KEY `idx_risk_metric_code_status` (`metric_code`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='风险指标定义版本';

-- risk_external_cost_record: 外部数据调用成本归因明细
CREATE TABLE IF NOT EXISTS `risk_external_cost_record` (
  `cost_record_id` BIGINT NOT NULL COMMENT '成本明细ID',
  `decision_id` BIGINT DEFAULT NULL COMMENT '决策ID',
  `product_id` BIGINT DEFAULT NULL COMMENT '产品ID',
  `channel_code` VARCHAR(32) DEFAULT '' COMMENT '渠道',
  `strategy_node_id` VARCHAR(64) DEFAULT '' COMMENT '策略节点ID',
  `node_code` VARCHAR(64) DEFAULT '' COMMENT '策略节点编码',
  `datasource_code` VARCHAR(64) NOT NULL COMMENT '数据源编码',
  `billing_mode` VARCHAR(32) DEFAULT 'PER_CALL' COMMENT '计费方式(PER_CALL/FIXED/FREE)',
  `request_key` VARCHAR(128) DEFAULT '' COMMENT '同主体/同决策去重键',
  `cache_hit` CHAR(1) DEFAULT 'N' COMMENT '是否缓存或重复命中(Y/N)',
  `duplicate_blocked` CHAR(1) DEFAULT 'N' COMMENT '是否拦截重复外部调用(Y/N)',
  `fee_amount` DECIMAL(18,6) DEFAULT 0 COMMENT '实际费用',
  `saved_amount` DECIMAL(18,6) DEFAULT 0 COMMENT '缓存/去重节省费用',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `call_time` DATETIME(3) DEFAULT NULL COMMENT '调用或命中时间',
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME(3) DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME(3) DEFAULT NULL,
  `remark` VARCHAR(500) DEFAULT NULL,
  `del_flag` CHAR(1) DEFAULT '0',
  PRIMARY KEY (`cost_record_id`),
  KEY `idx_risk_external_cost_time` (`call_time`, `datasource_code`),
  KEY `idx_risk_external_cost_decision` (`decision_id`),
  KEY `idx_risk_external_cost_request` (`request_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='外部数据调用成本归因明细';

-- 新增表测试数据（每表 10 条）
INSERT INTO `risk_insider_fact` (`fact_id`, `fact_no`, `decision_id`, `operate_time`) VALUES (917000000000001001, 'TEST_RISK_INSIDER_FACT_01', 917000000000001001, '2025-01-01 00:00:00');
INSERT INTO `risk_insider_fact` (`fact_id`, `fact_no`, `decision_id`, `operate_time`) VALUES (917000000000001002, 'TEST_RISK_INSIDER_FACT_02', 917000000000001002, '2025-01-01 00:00:00');
INSERT INTO `risk_insider_fact` (`fact_id`, `fact_no`, `decision_id`, `operate_time`) VALUES (917000000000001003, 'TEST_RISK_INSIDER_FACT_03', 917000000000001003, '2025-01-01 00:00:00');
INSERT INTO `risk_insider_fact` (`fact_id`, `fact_no`, `decision_id`, `operate_time`) VALUES (917000000000001004, 'TEST_RISK_INSIDER_FACT_04', 917000000000001004, '2025-01-01 00:00:00');
INSERT INTO `risk_insider_fact` (`fact_id`, `fact_no`, `decision_id`, `operate_time`) VALUES (917000000000001005, 'TEST_RISK_INSIDER_FACT_05', 917000000000001005, '2025-01-01 00:00:00');
INSERT INTO `risk_insider_fact` (`fact_id`, `fact_no`, `decision_id`, `operate_time`) VALUES (917000000000001006, 'TEST_RISK_INSIDER_FACT_06', 917000000000001006, '2025-01-01 00:00:00');
INSERT INTO `risk_insider_fact` (`fact_id`, `fact_no`, `decision_id`, `operate_time`) VALUES (917000000000001007, 'TEST_RISK_INSIDER_FACT_07', 917000000000001007, '2025-01-01 00:00:00');
INSERT INTO `risk_insider_fact` (`fact_id`, `fact_no`, `decision_id`, `operate_time`) VALUES (917000000000001008, 'TEST_RISK_INSIDER_FACT_08', 917000000000001008, '2025-01-01 00:00:00');
INSERT INTO `risk_insider_fact` (`fact_id`, `fact_no`, `decision_id`, `operate_time`) VALUES (917000000000001009, 'TEST_RISK_INSIDER_FACT_09', 917000000000001009, '2025-01-01 00:00:00');
INSERT INTO `risk_insider_fact` (`fact_id`, `fact_no`, `decision_id`, `operate_time`) VALUES (917000000000001010, 'TEST_RISK_INSIDER_FACT_10', 917000000000001010, '2025-01-01 00:00:00');
INSERT INTO `risk_insider_alert` (`alert_id`, `alert_no`, `alert_type`, `alert_status`) VALUES (918000000000001001, 'TEST_RISK_INSIDER_ALERT_01', 'PASS_RATE_DEVIATION', 'OPEN');
INSERT INTO `risk_insider_alert` (`alert_id`, `alert_no`, `alert_type`, `alert_status`) VALUES (918000000000001002, 'TEST_RISK_INSIDER_ALERT_02', 'PASS_RATE_DEVIATION', 'OPEN');
INSERT INTO `risk_insider_alert` (`alert_id`, `alert_no`, `alert_type`, `alert_status`) VALUES (918000000000001003, 'TEST_RISK_INSIDER_ALERT_03', 'PASS_RATE_DEVIATION', 'OPEN');
INSERT INTO `risk_insider_alert` (`alert_id`, `alert_no`, `alert_type`, `alert_status`) VALUES (918000000000001004, 'TEST_RISK_INSIDER_ALERT_04', 'PASS_RATE_DEVIATION', 'OPEN');
INSERT INTO `risk_insider_alert` (`alert_id`, `alert_no`, `alert_type`, `alert_status`) VALUES (918000000000001005, 'TEST_RISK_INSIDER_ALERT_05', 'PASS_RATE_DEVIATION', 'OPEN');
INSERT INTO `risk_insider_alert` (`alert_id`, `alert_no`, `alert_type`, `alert_status`) VALUES (918000000000001006, 'TEST_RISK_INSIDER_ALERT_06', 'PASS_RATE_DEVIATION', 'OPEN');
INSERT INTO `risk_insider_alert` (`alert_id`, `alert_no`, `alert_type`, `alert_status`) VALUES (918000000000001007, 'TEST_RISK_INSIDER_ALERT_07', 'PASS_RATE_DEVIATION', 'OPEN');
INSERT INTO `risk_insider_alert` (`alert_id`, `alert_no`, `alert_type`, `alert_status`) VALUES (918000000000001008, 'TEST_RISK_INSIDER_ALERT_08', 'PASS_RATE_DEVIATION', 'OPEN');
INSERT INTO `risk_insider_alert` (`alert_id`, `alert_no`, `alert_type`, `alert_status`) VALUES (918000000000001009, 'TEST_RISK_INSIDER_ALERT_09', 'PASS_RATE_DEVIATION', 'OPEN');
INSERT INTO `risk_insider_alert` (`alert_id`, `alert_no`, `alert_type`, `alert_status`) VALUES (918000000000001010, 'TEST_RISK_INSIDER_ALERT_10', 'PASS_RATE_DEVIATION', 'OPEN');
INSERT INTO `risk_postloan_strategy` (`strategy_id`, `strategy_code`, `strategy_name`) VALUES (919000000000001001, 'TEST_RISK_POSTLOAN_STRATEGY_01', '测试贷后策略01');
INSERT INTO `risk_postloan_strategy` (`strategy_id`, `strategy_code`, `strategy_name`) VALUES (919000000000001002, 'TEST_RISK_POSTLOAN_STRATEGY_02', '测试贷后策略02');
INSERT INTO `risk_postloan_strategy` (`strategy_id`, `strategy_code`, `strategy_name`) VALUES (919000000000001003, 'TEST_RISK_POSTLOAN_STRATEGY_03', '测试贷后策略03');
INSERT INTO `risk_postloan_strategy` (`strategy_id`, `strategy_code`, `strategy_name`) VALUES (919000000000001004, 'TEST_RISK_POSTLOAN_STRATEGY_04', '测试贷后策略04');
INSERT INTO `risk_postloan_strategy` (`strategy_id`, `strategy_code`, `strategy_name`) VALUES (919000000000001005, 'TEST_RISK_POSTLOAN_STRATEGY_05', '测试贷后策略05');
INSERT INTO `risk_postloan_strategy` (`strategy_id`, `strategy_code`, `strategy_name`) VALUES (919000000000001006, 'TEST_RISK_POSTLOAN_STRATEGY_06', '测试贷后策略06');
INSERT INTO `risk_postloan_strategy` (`strategy_id`, `strategy_code`, `strategy_name`) VALUES (919000000000001007, 'TEST_RISK_POSTLOAN_STRATEGY_07', '测试贷后策略07');
INSERT INTO `risk_postloan_strategy` (`strategy_id`, `strategy_code`, `strategy_name`) VALUES (919000000000001008, 'TEST_RISK_POSTLOAN_STRATEGY_08', '测试贷后策略08');
INSERT INTO `risk_postloan_strategy` (`strategy_id`, `strategy_code`, `strategy_name`) VALUES (919000000000001009, 'TEST_RISK_POSTLOAN_STRATEGY_09', '测试贷后策略09');
INSERT INTO `risk_postloan_strategy` (`strategy_id`, `strategy_code`, `strategy_name`) VALUES (919000000000001010, 'TEST_RISK_POSTLOAN_STRATEGY_10', '测试贷后策略10');
INSERT INTO `risk_postloan_strategy_version` (`version_id`, `strategy_id`, `version_no`) VALUES (920000000000001001, 919000000000001001, 'V01');
INSERT INTO `risk_postloan_strategy_version` (`version_id`, `strategy_id`, `version_no`) VALUES (920000000000001002, 919000000000001002, 'V02');
INSERT INTO `risk_postloan_strategy_version` (`version_id`, `strategy_id`, `version_no`) VALUES (920000000000001003, 919000000000001003, 'V03');
INSERT INTO `risk_postloan_strategy_version` (`version_id`, `strategy_id`, `version_no`) VALUES (920000000000001004, 919000000000001004, 'V04');
INSERT INTO `risk_postloan_strategy_version` (`version_id`, `strategy_id`, `version_no`) VALUES (920000000000001005, 919000000000001005, 'V05');
INSERT INTO `risk_postloan_strategy_version` (`version_id`, `strategy_id`, `version_no`) VALUES (920000000000001006, 919000000000001006, 'V06');
INSERT INTO `risk_postloan_strategy_version` (`version_id`, `strategy_id`, `version_no`) VALUES (920000000000001007, 919000000000001007, 'V07');
INSERT INTO `risk_postloan_strategy_version` (`version_id`, `strategy_id`, `version_no`) VALUES (920000000000001008, 919000000000001008, 'V08');
INSERT INTO `risk_postloan_strategy_version` (`version_id`, `strategy_id`, `version_no`) VALUES (920000000000001009, 919000000000001009, 'V09');
INSERT INTO `risk_postloan_strategy_version` (`version_id`, `strategy_id`, `version_no`) VALUES (920000000000001010, 919000000000001010, 'V10');
INSERT INTO `risk_postloan_strategy_diff` (`diff_id`, `event_id`, `candidate_version_id`, `candidate_mode`) VALUES (921000000000001001, 'TEST_POSTLOAN_DIFF_EVENT_01', 920000000000001001, 'SHADOW');
INSERT INTO `risk_postloan_strategy_diff` (`diff_id`, `event_id`, `candidate_version_id`, `candidate_mode`) VALUES (921000000000001002, 'TEST_POSTLOAN_DIFF_EVENT_02', 920000000000001002, 'SHADOW');
INSERT INTO `risk_postloan_strategy_diff` (`diff_id`, `event_id`, `candidate_version_id`, `candidate_mode`) VALUES (921000000000001003, 'TEST_POSTLOAN_DIFF_EVENT_03', 920000000000001003, 'SHADOW');
INSERT INTO `risk_postloan_strategy_diff` (`diff_id`, `event_id`, `candidate_version_id`, `candidate_mode`) VALUES (921000000000001004, 'TEST_POSTLOAN_DIFF_EVENT_04', 920000000000001004, 'SHADOW');
INSERT INTO `risk_postloan_strategy_diff` (`diff_id`, `event_id`, `candidate_version_id`, `candidate_mode`) VALUES (921000000000001005, 'TEST_POSTLOAN_DIFF_EVENT_05', 920000000000001005, 'SHADOW');
INSERT INTO `risk_postloan_strategy_diff` (`diff_id`, `event_id`, `candidate_version_id`, `candidate_mode`) VALUES (921000000000001006, 'TEST_POSTLOAN_DIFF_EVENT_06', 920000000000001006, 'SHADOW');
INSERT INTO `risk_postloan_strategy_diff` (`diff_id`, `event_id`, `candidate_version_id`, `candidate_mode`) VALUES (921000000000001007, 'TEST_POSTLOAN_DIFF_EVENT_07', 920000000000001007, 'SHADOW');
INSERT INTO `risk_postloan_strategy_diff` (`diff_id`, `event_id`, `candidate_version_id`, `candidate_mode`) VALUES (921000000000001008, 'TEST_POSTLOAN_DIFF_EVENT_08', 920000000000001008, 'SHADOW');
INSERT INTO `risk_postloan_strategy_diff` (`diff_id`, `event_id`, `candidate_version_id`, `candidate_mode`) VALUES (921000000000001009, 'TEST_POSTLOAN_DIFF_EVENT_09', 920000000000001009, 'SHADOW');
INSERT INTO `risk_postloan_strategy_diff` (`diff_id`, `event_id`, `candidate_version_id`, `candidate_mode`) VALUES (921000000000001010, 'TEST_POSTLOAN_DIFF_EVENT_10', 920000000000001010, 'SHADOW');
INSERT INTO `risk_metric_definition` (`definition_id`, `metric_code`, `metric_name`, `version_no`, `definition_json`) VALUES (922000000000001001, 'TEST_RISK_METRIC_01', '测试指标01', 1, '{}');
INSERT INTO `risk_metric_definition` (`definition_id`, `metric_code`, `metric_name`, `version_no`, `definition_json`) VALUES (922000000000001002, 'TEST_RISK_METRIC_02', '测试指标02', 2, '{}');
INSERT INTO `risk_metric_definition` (`definition_id`, `metric_code`, `metric_name`, `version_no`, `definition_json`) VALUES (922000000000001003, 'TEST_RISK_METRIC_03', '测试指标03', 3, '{}');
INSERT INTO `risk_metric_definition` (`definition_id`, `metric_code`, `metric_name`, `version_no`, `definition_json`) VALUES (922000000000001004, 'TEST_RISK_METRIC_04', '测试指标04', 4, '{}');
INSERT INTO `risk_metric_definition` (`definition_id`, `metric_code`, `metric_name`, `version_no`, `definition_json`) VALUES (922000000000001005, 'TEST_RISK_METRIC_05', '测试指标05', 5, '{}');
INSERT INTO `risk_metric_definition` (`definition_id`, `metric_code`, `metric_name`, `version_no`, `definition_json`) VALUES (922000000000001006, 'TEST_RISK_METRIC_06', '测试指标06', 6, '{}');
INSERT INTO `risk_metric_definition` (`definition_id`, `metric_code`, `metric_name`, `version_no`, `definition_json`) VALUES (922000000000001007, 'TEST_RISK_METRIC_07', '测试指标07', 7, '{}');
INSERT INTO `risk_metric_definition` (`definition_id`, `metric_code`, `metric_name`, `version_no`, `definition_json`) VALUES (922000000000001008, 'TEST_RISK_METRIC_08', '测试指标08', 8, '{}');
INSERT INTO `risk_metric_definition` (`definition_id`, `metric_code`, `metric_name`, `version_no`, `definition_json`) VALUES (922000000000001009, 'TEST_RISK_METRIC_09', '测试指标09', 9, '{}');
INSERT INTO `risk_metric_definition` (`definition_id`, `metric_code`, `metric_name`, `version_no`, `definition_json`) VALUES (922000000000001010, 'TEST_RISK_METRIC_10', '测试指标10', 10, '{}');
INSERT INTO `risk_external_cost_record` (`cost_record_id`, `datasource_code`, `cache_hit`) VALUES (923000000000001001, 'TEST_DATASOURCE', 'N');
INSERT INTO `risk_external_cost_record` (`cost_record_id`, `datasource_code`, `cache_hit`) VALUES (923000000000001002, 'TEST_DATASOURCE', 'N');
INSERT INTO `risk_external_cost_record` (`cost_record_id`, `datasource_code`, `cache_hit`) VALUES (923000000000001003, 'TEST_DATASOURCE', 'N');
INSERT INTO `risk_external_cost_record` (`cost_record_id`, `datasource_code`, `cache_hit`) VALUES (923000000000001004, 'TEST_DATASOURCE', 'N');
INSERT INTO `risk_external_cost_record` (`cost_record_id`, `datasource_code`, `cache_hit`) VALUES (923000000000001005, 'TEST_DATASOURCE', 'N');
INSERT INTO `risk_external_cost_record` (`cost_record_id`, `datasource_code`, `cache_hit`) VALUES (923000000000001006, 'TEST_DATASOURCE', 'N');
INSERT INTO `risk_external_cost_record` (`cost_record_id`, `datasource_code`, `cache_hit`) VALUES (923000000000001007, 'TEST_DATASOURCE', 'N');
INSERT INTO `risk_external_cost_record` (`cost_record_id`, `datasource_code`, `cache_hit`) VALUES (923000000000001008, 'TEST_DATASOURCE', 'N');
INSERT INTO `risk_external_cost_record` (`cost_record_id`, `datasource_code`, `cache_hit`) VALUES (923000000000001009, 'TEST_DATASOURCE', 'N');
INSERT INTO `risk_external_cost_record` (`cost_record_id`, `datasource_code`, `cache_hit`) VALUES (923000000000001010, 'TEST_DATASOURCE', 'N');
