-- ============================================================
-- FolyPay-Plus full rebuild | dialect: mysql 8.4.9
-- Physical database: polypay_plus_credit
-- Logical module(s): ry-credit
-- DESTRUCTIVE / 破坏性初始化：会删除本脚本管理的全部对象及数据，然后从零重建。
-- 仅用于从零初始化；不可作为保留存量数据的升级脚本。执行前必须备份并连接正确目标库。
-- This rebuild script is intentionally destructive. It does not preserve existing data.
-- 使用 mysql --default-character-set=utf8mb4 连接声明目标库后执行。
-- ============================================================

-- 1. Reset managed objects
DROP TABLE IF EXISTS `repay_schedule`;
DROP TABLE IF EXISTS `repay_record`;
DROP TABLE IF EXISTS `repay_apply`;
DROP TABLE IF EXISTS `loan_contract`;
DROP TABLE IF EXISTS `loan_apply`;
DROP TABLE IF EXISTS `flow_node_log`;
DROP TABLE IF EXISTS `customer_info`;
DROP TABLE IF EXISTS `credit_risk_action`;
DROP TABLE IF EXISTS `credit_product`;
DROP TABLE IF EXISTS `credit_payment_recon_diff`;
DROP TABLE IF EXISTS `credit_payment_recon_batch`;
DROP TABLE IF EXISTS `credit_payment_recon_action`;
DROP TABLE IF EXISTS `credit_payment_order`;
DROP TABLE IF EXISTS `credit_payment_event`;
DROP TABLE IF EXISTS `credit_payment_attempt`;
DROP TABLE IF EXISTS `credit_outbox_event`;
DROP TABLE IF EXISTS `credit_line_log`;
DROP TABLE IF EXISTS `credit_line`;
DROP TABLE IF EXISTS `credit_installment_supplement`;
DROP TABLE IF EXISTS `credit_installment_intake`;
DROP TABLE IF EXISTS `credit_installment_command`;
DROP TABLE IF EXISTS `credit_identity_verification_result`;
DROP TABLE IF EXISTS `credit_identity_verification`;
DROP TABLE IF EXISTS `credit_identity_callback_event`;
DROP TABLE IF EXISTS `credit_customer_verification`;
DROP TABLE IF EXISTS `credit_customer_guarantor`;
DROP TABLE IF EXISTS `credit_customer_finance`;
DROP TABLE IF EXISTS `credit_customer_employment`;
DROP TABLE IF EXISTS `credit_customer_document`;
DROP TABLE IF EXISTS `credit_customer_device`;
DROP TABLE IF EXISTS `credit_customer_contact`;
DROP TABLE IF EXISTS `credit_customer_consent`;
DROP TABLE IF EXISTS `credit_customer_buro`;
DROP TABLE IF EXISTS `credit_customer_behavior_item`;
DROP TABLE IF EXISTS `credit_customer_behavior`;
DROP TABLE IF EXISTS `credit_customer_bank`;
DROP TABLE IF EXISTS `credit_customer_address`;
DROP TABLE IF EXISTS `credit_customer`;
DROP TABLE IF EXISTS `credit_contract`;
DROP TABLE IF EXISTS `credit_apply_payload`;
DROP TABLE IF EXISTS `credit_approved_offer`;
DROP TABLE IF EXISTS `credit_apply_version`;
DROP TABLE IF EXISTS `credit_apply`;
DROP TABLE IF EXISTS `credit_admin_review`;
DROP TABLE IF EXISTS `credit_admin_command`;
DROP TABLE IF EXISTS `credit_admin_collection_case`;
DROP TABLE IF EXISTS `credit_admin_access_log`;
DROP TABLE IF EXISTS `collection_record`;
DROP TABLE IF EXISTS `biz_status_log`;
DROP TABLE IF EXISTS `approve_log`;

--
-- risk control enhancement new tables
DROP TABLE IF EXISTS `credit_product_risk_config`;
DROP TABLE IF EXISTS `credit_collection_case`;
DROP TABLE IF EXISTS `credit_collection_assignment`;
DROP TABLE IF EXISTS `credit_collection_promise`;
DROP TABLE IF EXISTS `credit_behavior_event`;
DROP TABLE IF EXISTS `credit_risk_step_up`;

-- 2. Final tables and indexes
CREATE TABLE `approve_log` (
  `log_id` BIGINT NOT NULL COMMENT '记录ID',
  `biz_type` VARCHAR(32) DEFAULT '' COMMENT '业务类型(CREDIT授信 LOAN用信 REPAY还款)',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务单据ID',
  `biz_no` VARCHAR(64) DEFAULT '' COMMENT '业务单据号',
  `node` VARCHAR(64) DEFAULT '' COMMENT '审批节点',
  `approver` VARCHAR(64) DEFAULT '' COMMENT '审批人',
  `action` VARCHAR(32) DEFAULT '' COMMENT '审批动作(APPROVE通过 REJECT拒绝 RETURN退回)',
  `opinion` VARCHAR(500) DEFAULT '' COMMENT '审批意见',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  `risk_decision_id` BIGINT DEFAULT NULL COMMENT '关联风险决策ID',
  PRIMARY KEY (`log_id`),
  KEY `idx_approve_log_risk_decision` (`risk_decision_id`),
  KEY `idx_approve_log_biz` (`biz_type`, `biz_no`),
  UNIQUE KEY `uk_approve_log_risk_action` (`biz_type`, `biz_id`, `node`, `action`, `risk_decision_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='审批记录表';
CREATE TABLE `biz_status_log` (
  `log_id` BIGINT NOT NULL COMMENT '记录ID',
  `biz_type` VARCHAR(32) DEFAULT '' COMMENT '业务类型(CREDIT授信 LOAN用信 REPAY还款等)',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务单据ID',
  `biz_no` VARCHAR(64) DEFAULT '' COMMENT '业务单据号',
  `field` VARCHAR(32) DEFAULT '' COMMENT '状态字段(process_status/biz_status)',
  `from_status` VARCHAR(32) DEFAULT '' COMMENT '变更前状态',
  `to_status` VARCHAR(32) DEFAULT '' COMMENT '变更后状态(兼容业务状态)',
  `from_process_status` VARCHAR(32) DEFAULT NULL COMMENT '变更前过程状态',
  `to_process_status` VARCHAR(32) DEFAULT NULL COMMENT '变更后过程状态',
  `from_biz_status` VARCHAR(32) DEFAULT NULL COMMENT '变更前业务状态',
  `to_biz_status` VARCHAR(32) DEFAULT NULL COMMENT '变更后业务状态',
  `action` VARCHAR(64) DEFAULT '' COMMENT '业务动作',
  `risk_decision_id` BIGINT DEFAULT NULL COMMENT '关联风险决策号',
  `event_id` VARCHAR(128) DEFAULT NULL COMMENT '关联事件或回写编号',
  `occurred_time` DATETIME COMMENT '业务事实发生时间',
  `change_reason` VARCHAR(255) DEFAULT '' COMMENT '变更原因',
  `operator` VARCHAR(64) DEFAULT '' COMMENT '操作人',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`log_id`),
  KEY `idx_biz_status_log_biz` (`biz_type`, `biz_no`),
  KEY `idx_biz_status_log_biz_time` (`biz_type`, `biz_no`, `occurred_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='单据状态变更记录表';
CREATE TABLE `collection_record` (
  `record_id` BIGINT NOT NULL COMMENT '催收记录ID',
  `loan_contract_id` BIGINT NOT NULL COMMENT '关联用信合同ID(借据)',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `schedule_id` BIGINT DEFAULT NULL COMMENT '逾期还款计划ID',
  `overdue_days` INT DEFAULT 0 COMMENT '逾期天数',
  `collection_type` VARCHAR(32) DEFAULT '' COMMENT '催收方式(SMS短信 CALL电话 WHATSAPP EMAIL邮件 FIELD外访)',
  `collector` VARCHAR(64) DEFAULT '' COMMENT '催收人/外包机构',
  `collection_result` VARCHAR(32) DEFAULT '' COMMENT '催收结果(承诺还款/失联/拒还等)',
  `promise_date` DATETIME COMMENT '承诺还款日',
  `content` VARCHAR(500) DEFAULT '' COMMENT '催收内容',
  `attachment_url` VARCHAR(255) DEFAULT '' COMMENT '附件(通话录音/聊天截图,OSS)',
  `next_follow_time` DATETIME COMMENT '下次跟进时间',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  `risk_alert_id` BIGINT DEFAULT NULL COMMENT 'risk预警关联ID',
  `risk_action_request_id` VARCHAR(64) DEFAULT NULL COMMENT 'risk处置请求编号',
  PRIMARY KEY (`record_id`),
  KEY `idx_collection_record_customer` (`customer_id`),
  KEY `idx_collection_record_loan` (`loan_contract_id`),
  UNIQUE KEY `uk_collection_risk_action` (`risk_action_request_id`),
  KEY `idx_collection_risk_alert` (`risk_alert_id`),
  KEY `idx_collection_record_loan_time` (`loan_contract_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='催收记录表';
CREATE TABLE `credit_admin_access_log` (
  `access_id` BIGINT NOT NULL COMMENT '访问审计ID',
  `actor_id` VARCHAR(128) NOT NULL COMMENT '访问者账号',
  `action_type` VARCHAR(64) NOT NULL COMMENT '动作(RAW_PAYLOAD/SENSITIVE_CUSTOMER/ATTACHMENT/RISK_EVIDENCE/OVERRIDE_DENIED)',
  `resource_type` VARCHAR(64) NOT NULL COMMENT '资源类型',
  `resource_id` VARCHAR(128) NOT NULL COMMENT '资源ID/业务号',
  `allowed_flag` CHAR(1) NOT NULL COMMENT '是否允许(Y/N)',
  `reason` VARCHAR(500) COMMENT '原因/结论',
  `request_id` VARCHAR(128) COMMENT '关联请求号',
  `create_time` DATETIME COMMENT '访问时间',
  PRIMARY KEY (`access_id`),
  KEY `idx_credit_admin_access_actor` (`actor_id`, `create_time`),
  KEY `idx_credit_admin_access_resource` (`resource_type`, `resource_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='信贷管理敏感访问审计';
CREATE TABLE `credit_admin_collection_case` (
  `case_id` BIGINT NOT NULL COMMENT '催收案件ID',
  `loan_contract_id` BIGINT NOT NULL COMMENT '借据ID',
  `status` VARCHAR(24) NOT NULL COMMENT 'OPEN/ASSIGNED/CLOSED',
  `owner_id` VARCHAR(128) COMMENT '当前负责人账号',
  `owner_name` VARCHAR(128) COMMENT '当前负责人名称',
  `assigned_time` DATETIME COMMENT '领取/分派时间',
  `next_follow_time` DATETIME COMMENT '计划下次跟进时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_time` DATETIME COMMENT '创建时间',
  `update_time` DATETIME COMMENT '更新时间',
  PRIMARY KEY (`case_id`),
  UNIQUE KEY `uk_credit_collection_case_loan` (`loan_contract_id`),
  KEY `idx_credit_collection_case_owner` (`status`, `owner_id`, `next_follow_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='信贷催收领取案件';
CREATE TABLE `credit_admin_command` (
  `command_id` BIGINT NOT NULL COMMENT '命令回执ID',
  `request_id` VARCHAR(128) NOT NULL COMMENT '客户端业务请求号(幂等键)',
  `command_type` VARCHAR(64) NOT NULL COMMENT '专用命令类型',
  `business_id` BIGINT COMMENT '业务主键',
  `actor_id` VARCHAR(128) NOT NULL COMMENT '申请人/操作者账号',
  `request_hash` VARCHAR(64) NOT NULL COMMENT '命令与参数SHA-256',
  `status` VARCHAR(24) NOT NULL COMMENT '执行结果状态',
  `result_json` LONGTEXT COMMENT '首次执行结果快照',
  `error_message` VARCHAR(512) COMMENT '失败原因(成功为空)',
  `create_time` DATETIME COMMENT '创建时间',
  `update_time` DATETIME COMMENT '更新时间',
  PRIMARY KEY (`command_id`),
  UNIQUE KEY `uk_credit_admin_command_request` (`request_id`),
  KEY `idx_credit_admin_command_business` (`command_type`, `business_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='信贷管理命令幂等回执';
CREATE TABLE `credit_admin_review` (
  `review_id` BIGINT NOT NULL COMMENT '复核申请ID',
  `request_id` VARCHAR(128) NOT NULL COMMENT '原业务请求号',
  `command_type` VARCHAR(64) NOT NULL COMMENT '被复核命令类型',
  `business_id` BIGINT NOT NULL COMMENT '业务主键',
  `payload_json` LONGTEXT NOT NULL COMMENT '待复核参数快照',
  `expected_version` VARCHAR(128) COMMENT '客户端读取版本',
  `reason` VARCHAR(500) NOT NULL COMMENT '申请原因',
  `requested_by` VARCHAR(128) NOT NULL COMMENT '申请人账号',
  `requested_time` DATETIME NOT NULL COMMENT '申请时间',
  `status` VARCHAR(24) NOT NULL COMMENT 'PENDING/APPROVED/REJECTED/EXECUTED/FAILED',
  `reviewed_by` VARCHAR(128) COMMENT '复核人账号',
  `reviewed_time` DATETIME COMMENT '复核时间',
  `review_note` VARCHAR(500) COMMENT '复核意见',
  `result_json` LONGTEXT COMMENT '批准执行结果快照',
  `result_message` VARCHAR(512) COMMENT '执行结果摘要',
  PRIMARY KEY (`review_id`),
  UNIQUE KEY `uk_credit_admin_review_request` (`request_id`),
  KEY `idx_credit_admin_review_business` (`command_type`, `business_id`),
  KEY `idx_credit_admin_review_pending` (`status`, `requested_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='信贷高风险命令双人复核';
CREATE TABLE `credit_apply` (
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `apply_no` VARCHAR(64) DEFAULT '' COMMENT '授信申请编号',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `mall_user_id` BIGINT DEFAULT NULL COMMENT '商城登录客户账户ID(仅新版本化流程写入)',
  `versioned_business_key` VARCHAR(64) DEFAULT NULL COMMENT '版本化申请的商城订单稳定键(仅新流程写入)',
  `product_id` BIGINT NOT NULL COMMENT '产品ID',
  `apply_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '申请额度',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `apply_term` INT DEFAULT 0 COMMENT '申请期限(期数)',
  `purpose` VARCHAR(255) DEFAULT '' COMMENT '贷款用途',
  `apply_channel` VARCHAR(32) DEFAULT '' COMMENT '进件渠道',
  `apply_ip` VARCHAR(128) DEFAULT '' COMMENT '申请IP',
  `device_id` VARCHAR(128) DEFAULT '' COMMENT '设备指纹',
  `buro_score` INT DEFAULT NULL COMMENT '授信时征信评分',
  `risk_score` INT DEFAULT NULL COMMENT '风控评分',
  `risk_result` VARCHAR(32) DEFAULT '' COMMENT '风控结果',
  `approve_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '核准额度',
  `approve_term` INT DEFAULT NULL COMMENT '核准期限',
  `approver` VARCHAR(64) DEFAULT '' COMMENT '审批人',
  `approve_time` DATETIME COMMENT '审批时间',
  `approve_opinion` VARCHAR(500) DEFAULT '' COMMENT '审批意见',
  `expire_date` DATETIME COMMENT '授信到期日',
  `partner_req_no` VARCHAR(64) DEFAULT '' COMMENT '合作方请求流水号',
  `process_status` VARCHAR(32) DEFAULT 'PENDING' COMMENT '流程状态(PENDING待审批 PROCESSING审批中 SUCCESS成功 FAIL失败 CANCELED撤销)',
  `biz_status` VARCHAR(32) DEFAULT 'APPLYING' COMMENT '业务状态(APPLYING申请中 REJECTED已拒绝 EFFECTIVE已生效 EXPIRED已到期 INVALID已失效)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  `down_payment` DECIMAL(18,2) DEFAULT 0.00 COMMENT '首付金额(分期场景)',
  `goods_id` BIGINT DEFAULT NULL COMMENT '关联商品ID(分期场景)',
  `goods_name` VARCHAR(255) DEFAULT '' COMMENT '关联商品名称快照(分期场景)',
  `mall_order_no` VARCHAR(32) DEFAULT '' COMMENT '商城订单编号(分期场景)',
  `cancel_request_id` VARCHAR(64) DEFAULT NULL COMMENT '取消请求编号(商城订单取消重试保持不变)',
  `cancel_time` DATETIME(3) DEFAULT NULL COMMENT '授信取消时间',
  `cancel_reason` VARCHAR(500) DEFAULT NULL COMMENT '授信取消原因',
  `risk_decision_id` BIGINT DEFAULT NULL COMMENT '风险决策ID',
  `risk_process_status` VARCHAR(32) DEFAULT NULL COMMENT '风险处理状态',
  `risk_final_flag` CHAR(1) DEFAULT 'N' COMMENT '风险最终结论标记(Y/N)',
  `risk_reason_summary` VARCHAR(1000) DEFAULT NULL COMMENT '必要风险原因摘要',
  `risk_suggest_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '风险建议额度',
  `risk_suggest_term` INT DEFAULT NULL COMMENT '风险建议期限(期数)',
  `risk_suggest_rate` DECIMAL(10,6) DEFAULT NULL COMMENT '风险建议年利率',
  `approve_rate` DECIMAL(10,6) DEFAULT NULL COMMENT '最终批准年利率',
  PRIMARY KEY (`apply_id`),
  KEY `idx_credit_apply_customer` (`customer_id`),
  KEY `idx_credit_apply_mall_order` (`mall_order_no`),
  KEY `idx_credit_apply_partner_req` (`partner_req_no`),
  KEY `idx_credit_apply_product` (`product_id`),
  KEY `idx_credit_apply_risk_decision` (`risk_decision_id`),
  KEY `idx_credit_apply_risk_recovery` (`biz_status`, `process_status`, `apply_no`),
  UNIQUE KEY `uk_credit_apply_version_key` (`versioned_business_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='授信申请表';
CREATE TABLE `credit_apply_payload` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID',
  `seq_no` VARCHAR(64) DEFAULT '' COMMENT '请求流水号(幂等键)',
  `partner_req_no` VARCHAR(64) DEFAULT '' COMMENT '合作方请求流水号',
  `payload` TEXT COMMENT '原始进件报文JSON',
  `receive_time` DATETIME COMMENT '接收时间',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_apply_payload_apply` (`apply_id`),
  UNIQUE KEY `uk_credit_apply_payload_seq` (`seq_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件原始报文快照表';
CREATE TABLE `credit_apply_version` (
  `version_id` BIGINT NOT NULL COMMENT '申请版本ID',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `version_no` INT NOT NULL COMMENT '版本序号',
  `status` VARCHAR(32) NOT NULL COMMENT 'DRAFT/FROZEN/OFFERED/REJECTED/BLOCKED/SUPERSEDED/CONFIRMED/SIGNED',
  `request_id` VARCHAR(128) NOT NULL COMMENT '最近草稿创建/保存请求号',
  `request_hash` CHAR(64) NOT NULL COMMENT '草稿请求归属与报文SHA-256',
  `payload_data` LONGTEXT NOT NULL COMMENT '最近草稿或冻结正式报文JSON',
  `payload_hash` CHAR(64) NOT NULL COMMENT '当前报文SHA-256',
  `frozen_request_id` VARCHAR(128) DEFAULT NULL COMMENT '正式提交请求号',
  `frozen_request_hash` CHAR(64) DEFAULT NULL COMMENT '正式提交请求归属与冻结内容SHA-256',
  `frozen_at` DATETIME(6) DEFAULT NULL COMMENT '正式冻结时间',
  `risk_request_id` VARCHAR(128) DEFAULT NULL COMMENT '该版本专属最终风控请求号',
  `risk_decision_id` BIGINT DEFAULT NULL COMMENT '该版本最终风险决策ID',
  `risk_process_status` VARCHAR(32) DEFAULT NULL COMMENT '该版本风险流程状态',
  `risk_result` VARCHAR(32) DEFAULT NULL COMMENT '该版本风险业务结果',
  `risk_final_flag` CHAR(1) NOT NULL DEFAULT 'N' COMMENT '该版本是否最终结论(Y/N)',
  `risk_reason_summary` VARCHAR(1000) DEFAULT NULL COMMENT '该版本必要风险原因或产品约束摘要',
  `risk_suggest_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '该版本风险建议额度',
  `risk_suggest_term` INT DEFAULT NULL COMMENT '该版本风险建议期数',
  `risk_suggest_rate` DECIMAL(10,6) DEFAULT NULL COMMENT '该版本风险建议利率',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`version_id`),
  UNIQUE KEY `uk_credit_apply_version_request` (`request_id`),
  UNIQUE KEY `uk_credit_apply_version_no` (`apply_id`, `version_no`),
  UNIQUE KEY `uk_credit_apply_version_frozen` (`frozen_request_id`),
  UNIQUE KEY `uk_credit_apply_version_risk` (`risk_request_id`),
  KEY `idx_credit_apply_version_apply` (`apply_id`, `version_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='授信申请可编辑草稿、冻结正式版本及版本专属决定';
CREATE TABLE `credit_approved_offer` (
  `offer_id` BIGINT NOT NULL COMMENT '核准方案ID',
  `offer_no` VARCHAR(64) NOT NULL COMMENT '核准方案编号',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `version_id` BIGINT NOT NULL COMMENT '来源正式申请版本ID',
  `version_no` INT NOT NULL COMMENT '来源申请版本序号',
  `offer_version` INT NOT NULL COMMENT '方案版本',
  `customer_id` BIGINT NOT NULL COMMENT 'credit内部自然人客户ID',
  `product_id` BIGINT NOT NULL COMMENT '授信产品ID',
  `mall_order_no` VARCHAR(64) NOT NULL COMMENT '商城订单编号',
  `approved_amount` DECIMAL(18,2) NOT NULL COMMENT '核准额度',
  `term` INT NOT NULL COMMENT '核准期数',
  `interest_rate` DECIMAL(10,6) NOT NULL COMMENT '核准年利率',
  `fee_amount` DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '总手续费',
  `tax_amount` DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '总税费',
  `total_amount` DECIMAL(18,2) NOT NULL COMMENT '总应还预览金额',
  `currency` VARCHAR(8) NOT NULL COMMENT '币种',
  `repayment_preview_json` LONGTEXT DEFAULT NULL COMMENT '还款预览JSON，不写实际还款计划',
  `status` VARCHAR(24) NOT NULL COMMENT 'ACTIVE/CONFIRMED/SIGNED/EXPIRED/REPLACED/CANCELLED',
  `valid_until` DATETIME(6) NOT NULL COMMENT '方案有效期',
  `valid_until_zone` VARCHAR(64) DEFAULT NULL COMMENT '新方案有效期业务时区；历史空值按部署系统时区解释',
  `sign_valid_until` DATETIME(6) DEFAULT NULL COMMENT '客户确认后的独立签署截止时间',
  `accepted_request_id` VARCHAR(128) DEFAULT NULL COMMENT '客户确认请求号',
  `accepted_at` DATETIME(6) DEFAULT NULL COMMENT '客户确认时间',
  `signed_request_id` VARCHAR(128) DEFAULT NULL COMMENT '客户签署请求号',
  `signed_at` DATETIME(6) DEFAULT NULL COMMENT '客户签署时间',
  `contract_id` BIGINT NOT NULL COMMENT '待签/生效授信合同ID',
  `contract_version` INT NOT NULL COMMENT '合同版本',
  `replaced_at` DATETIME(6) DEFAULT NULL COMMENT '被替换或取消时间',

  `risk_grade` varchar(32) default '' COMMENT '风险等级',
  `disposition_code` varchar(64) default '' COMMENT '风险处置码',
  `risk_decision_id` bigint(20) default null COMMENT '风险决策ID',
  `risk_suggest_amount` decimal(18,2) default null COMMENT '风险建议额度',
  `risk_suggest_term` int(11) default null COMMENT '风险建议期限',
  `risk_suggest_rate` decimal(10,6) default null COMMENT '风险建议利率',
  `customer_message_key` varchar(128) default '' COMMENT '客户可见文案键',
  `risk_config_id` bigint(20) default null COMMENT '采用的产品风险配置版本ID',
  `risk_config_version` int(11) default null COMMENT '采用的产品风险配置版本号',
  `cat_rate` decimal(10,6) default null COMMENT '重算后的CAT总年化成本',
  `cat_calc_version` varchar(32) default '' COMMENT 'CAT计算口径版本',
  `earliest_disburse_time` datetime(3) default null COMMENT '最早可放款时间(毫秒)',
  `trial_flag` char(1) default 'N' COMMENT '低额试放标志',
  `down_payment_amount` decimal(18,2) default null COMMENT '首付金额',
  `down_payment_rate` decimal(10,6) default null COMMENT '首付比例',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`offer_id`),
  UNIQUE KEY `uk_credit_approved_offer_no` (`offer_no`),
  UNIQUE KEY `uk_credit_approved_offer_version` (`apply_id`, `offer_version`),
  KEY `idx_credit_approved_offer_status` (`apply_id`, `status`, `valid_until`),
  KEY `idx_credit_approved_offer_contract` (`contract_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='版本化核准方案、客户确认、签署及合同额度激活依据';
CREATE TABLE `credit_contract` (
  `contract_id` BIGINT NOT NULL COMMENT '授信合同ID(credit_contract_id)',
  `contract_no` VARCHAR(64) DEFAULT '' COMMENT '授信合同编号',
  `apply_id` BIGINT NOT NULL COMMENT '关联授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `product_id` BIGINT NOT NULL COMMENT '产品ID',
  `contract_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '合同额度',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `interest_rate` DECIMAL(10,6) DEFAULT 0.000000 COMMENT '执行年利率',
  `cat_rate` DECIMAL(10,6) DEFAULT 0.000000 COMMENT 'CAT总年化成本',
  `sign_date` DATETIME COMMENT '签订日期',
  `effective_date` DATETIME COMMENT '生效日期',
  `expire_date` DATETIME COMMENT '到期日期',
  `file_url` VARCHAR(255) DEFAULT '' COMMENT '西班牙语合同文件(OSS)',
  `partner_req_no` VARCHAR(64) DEFAULT '' COMMENT '合作方请求流水号',
  `process_status` VARCHAR(32) DEFAULT 'SIGNED' COMMENT '签约流程状态(SIGNING签约中 SIGNED签约成功 SIGN_FAIL签约失败)',
  `biz_status` VARCHAR(32) DEFAULT 'EFFECTIVE' COMMENT '合同状态(EFFECTIVE生效 EXPIRED到期 TERMINATED终止 INVALID失效)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`contract_id`),
  UNIQUE KEY `uk_credit_contract_apply` (`apply_id`),
  KEY `idx_credit_contract_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='授信合同表';
CREATE TABLE `credit_customer` (
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `customer_no` VARCHAR(64) DEFAULT '' COMMENT '客户编号',
  `user_id` BIGINT DEFAULT NULL COMMENT '关联平台用户ID(sys_user)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '姓名(脱敏)',
  `curp` VARCHAR(18) DEFAULT '' COMMENT 'CURP人口登记唯一码(墨西哥主证件)',
  `rfc` VARCHAR(13) DEFAULT '' COMMENT 'RFC税号',
  `ine` VARCHAR(20) DEFAULT '' COMMENT 'INE选举身份证号',
  `gender` CHAR(1) DEFAULT '2' COMMENT '性别(0男 1女 2未知)',
  `birthday` DATETIME COMMENT '出生日期',
  `mobile` VARCHAR(20) DEFAULT '' COMMENT '手机号(含+52国家码)',
  `email` VARCHAR(64) DEFAULT '' COMMENT '邮箱',
  `state` VARCHAR(64) DEFAULT '' COMMENT '州(墨西哥地址)',
  `municipality` VARCHAR(64) DEFAULT '' COMMENT '市(墨西哥地址)',
  `colonia` VARCHAR(64) DEFAULT '' COMMENT '社区(墨西哥地址)',
  `postal_code` VARCHAR(10) DEFAULT '' COMMENT '邮编CP',
  `street` VARCHAR(128) DEFAULT '' COMMENT '街道门牌',
  `clabe` VARCHAR(18) DEFAULT '' COMMENT 'CLABE银行标准账号(放款/扣款,18位)',
  `bank_code` VARCHAR(8) DEFAULT '' COMMENT '银行代码',
  `bank_name` VARCHAR(64) DEFAULT '' COMMENT '银行名称',
  `occupation` VARCHAR(64) DEFAULT '' COMMENT '职业',
  `monthly_income` DECIMAL(18,2) DEFAULT 0.00 COMMENT '月收入(还款能力)',
  `buro_score` INT DEFAULT NULL COMMENT 'Buro de Credito征信评分(模拟)',
  `kyc_level` VARCHAR(16) DEFAULT '' COMMENT 'KYC等级',
  `ine_front_url` VARCHAR(255) DEFAULT '' COMMENT 'INE证件正面照(OSS)',
  `ine_back_url` VARCHAR(255) DEFAULT '' COMMENT 'INE证件背面照(OSS)',
  `selfie_url` VARCHAR(255) DEFAULT '' COMMENT '活体自拍照(OSS)',
  `device_id` VARCHAR(128) DEFAULT '' COMMENT '设备指纹(反欺诈)',
  `register_ip` VARCHAR(128) DEFAULT '' COMMENT '注册IP',
  `register_channel` VARCHAR(32) DEFAULT '' COMMENT '进件渠道(App/Web/API)',
  `lang` VARCHAR(8) DEFAULT 'es' COMMENT '语言偏好(es西语 en英语)',
  `process_status` VARCHAR(32) DEFAULT 'PENDING' COMMENT 'KYC流程状态(PENDING待认证 PROCESSING认证中 SUCCESS成功 FAIL失败)',
  `biz_status` VARCHAR(32) DEFAULT 'POTENTIAL' COMMENT '客户状态(POTENTIAL潜在 NORMAL正常 FROZEN冻结 BLACKLIST黑名单 CANCELED注销)',
  `partner_req_no` VARCHAR(64) DEFAULT '' COMMENT '合作方请求流水号(进件)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  `id` BIGINT NOT NULL COMMENT '业务档案头主键',
  `apply_id` BIGINT DEFAULT NULL COMMENT '授信申请ID',
  `kyc_completed_time` DATETIME(6) COMMENT '当前申请全部必需身份验证通过的完成时间',
  PRIMARY KEY (`id`),
  KEY `idx_credit_customer_apply` (`apply_id`),
  KEY `idx_credit_customer_curp` (`curp`),
  KEY `idx_credit_customer_customer` (`customer_id`),
  KEY `idx_credit_customer_no` (`customer_no`),
  KEY `idx_credit_customer_mobile` (`mobile`),
  KEY `idx_credit_customer_user_id` (`user_id`),
  KEY `idx_credit_customer_master_apply` (`customer_id`, `apply_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='信贷客户信息表';
CREATE TABLE `credit_customer_address` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `address_type` VARCHAR(16) DEFAULT '' COMMENT '地址类型(HOME住址 WORK工作地址)',
  `state` VARCHAR(64) DEFAULT '' COMMENT '州',
  `municipality` VARCHAR(64) DEFAULT '' COMMENT '市/区',
  `colonia` VARCHAR(64) DEFAULT '' COMMENT '社区',
  `street` VARCHAR(128) DEFAULT '' COMMENT '街道',
  `num_exterior` VARCHAR(16) DEFAULT '' COMMENT '门牌号(外)',
  `num_interior` VARCHAR(16) DEFAULT '' COMMENT '门牌号(内)',
  `postal_code` VARCHAR(10) DEFAULT '' COMMENT '邮编CP',
  `reference` VARCHAR(255) DEFAULT '' COMMENT '参考地标',
  `years_at_address` INT DEFAULT 0 COMMENT '居住年限',
  `residence_type` VARCHAR(16) DEFAULT '' COMMENT '房屋性质(propia/rentada/familiar)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_addr_apply` (`apply_id`),
  KEY `idx_credit_addr_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件地址信息表';
CREATE TABLE `credit_customer_bank` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `clabe` VARCHAR(18) DEFAULT '' COMMENT 'CLABE银行标准账号(18位,加密)',
  `bank_code` VARCHAR(8) DEFAULT '' COMMENT '银行代码',
  `bank_name` VARCHAR(64) DEFAULT '' COMMENT '银行名称',
  `account_type` VARCHAR(16) DEFAULT '' COMMENT '账户类型(debito/nomina)',
  `debit_card_no` VARCHAR(20) DEFAULT '' COMMENT '借记卡号(加密)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_bank_apply` (`apply_id`),
  KEY `idx_credit_bank_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件银行账户表';
CREATE TABLE `credit_customer_behavior` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `behavior_type` VARCHAR(32) DEFAULT '' COMMENT '数据类型(CONTACT_BOOK INSTALLED_APPS LOCATION_HISTORY CALL_LOG)',
  `record_count` INT DEFAULT 0 COMMENT '条数',
  `file_url` VARCHAR(255) DEFAULT '' COMMENT '加密文件地址(OSS)',
  `file_key` VARCHAR(255) DEFAULT '' COMMENT '加密文件存储键(OSS对象键,删除文件时使用)',
  `file_hash` VARCHAR(64) DEFAULT '' COMMENT '文件哈希(SHA-256)',
  `file_size` BIGINT DEFAULT 0 COMMENT '加密文件大小(字节)',
  `consent_id` BIGINT NOT NULL COMMENT '授权记录ID',
  `source` VARCHAR(32) DEFAULT '' COMMENT '来源',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_behavior_apply` (`apply_id`),
  KEY `idx_credit_behavior_consent` (`consent_id`),
  KEY `idx_credit_behavior_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件行为数据摘要表';
CREATE TABLE `credit_customer_behavior_item` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `behavior_id` BIGINT NOT NULL COMMENT '行为数据摘要ID',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `hash_type` VARCHAR(32) DEFAULT '' COMMENT '哈希对象类型(PHONE PACKAGE LOCATION_GRID)',
  `hash_value` VARCHAR(64) DEFAULT '' COMMENT '哈希值(HMAC-SHA256,十六进制)',
  `key_version` VARCHAR(16) DEFAULT '' COMMENT '计算哈希所用密钥的版本',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_behavior_item_behavior` (`behavior_id`),
  KEY `idx_credit_behavior_item_hash` (`hash_type`, `hash_value`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件行为数据哈希索引表';
CREATE TABLE `credit_customer_buro` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `buro_score` INT DEFAULT NULL COMMENT 'Buro de Credito征信评分',
  `mop` VARCHAR(16) DEFAULT '' COMMENT 'MOP逾期状态(Manner of Payment)',
  `query_count` INT DEFAULT 0 COMMENT '查询次数',
  `report_no` VARCHAR(64) DEFAULT '' COMMENT '报告编号',
  `report_url` VARCHAR(255) DEFAULT '' COMMENT '报告原文URL',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_buro_apply` (`apply_id`),
  KEY `idx_credit_buro_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件征信信息表';
CREATE TABLE `credit_customer_consent` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `consent_type` VARCHAR(32) DEFAULT '' COMMENT '授权类型',
  `notice_version` VARCHAR(32) DEFAULT '' COMMENT '告知版本',
  `consent_method` VARCHAR(16) DEFAULT '' COMMENT '授权方式(TACIT默示 EXPRESS明示 EXPRESS_WRITTEN明示书面)',
  `evidence` TEXT COMMENT '授权证据(签名/验证码编号等)',
  `consent_time` DATETIME COMMENT '授权时间',
  `revoked_time` DATETIME COMMENT '撤回时间',
  `ip` VARCHAR(128) DEFAULT '' COMMENT '授权时IP',
  `device_id` VARCHAR(128) DEFAULT '' COMMENT '授权时设备',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_consent_apply` (`apply_id`),
  KEY `idx_credit_consent_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件授权记录表';
CREATE TABLE `credit_customer_contact` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `contact_role` VARCHAR(32) DEFAULT '' COMMENT '类别(PERSONAL_REFERENCE推荐人 SPOUSE配偶)',
  `first_name` VARCHAR(64) DEFAULT '' COMMENT '名',
  `paternal_surname` VARCHAR(64) DEFAULT '' COMMENT '父姓',
  `maternal_surname` VARCHAR(64) DEFAULT '' COMMENT '母姓',
  `relationship` VARCHAR(32) DEFAULT '' COMMENT '与客户的关系',
  `mobile` VARCHAR(20) DEFAULT '' COMMENT '手机号(加密)',
  `alternate_phone` VARCHAR(20) DEFAULT '' COMMENT '备用电话(加密)',
  `years_known` INT DEFAULT NULL COMMENT '认识年限',
  `informed_flag` CHAR(1) DEFAULT '0' COMMENT '推荐人是否已被告知(0否 1是)',
  `existing_customer_flag` CHAR(1) DEFAULT '0' COMMENT '是否本平台存量客户(0否 1是)',
  `marital_regime` VARCHAR(32) DEFAULT '' COMMENT '婚姻财产制(仅配偶)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_contact_apply` (`apply_id`),
  KEY `idx_credit_contact_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件联系人表';
CREATE TABLE `credit_customer_device` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `device_id` VARCHAR(128) DEFAULT '' COMMENT '设备指纹(加密)',
  `brand` VARCHAR(32) DEFAULT '' COMMENT '品牌',
  `model` VARCHAR(64) DEFAULT '' COMMENT '型号',
  `os` VARCHAR(16) DEFAULT '' COMMENT '操作系统(Android/iOS)',
  `os_version` VARCHAR(16) DEFAULT '' COMMENT '操作系统版本',
  `imei` VARCHAR(32) DEFAULT '' COMMENT 'IMEI(加密)',
  `idfa` VARCHAR(64) DEFAULT '' COMMENT 'IDFA(iOS广告标识)',
  `gaid` VARCHAR(64) DEFAULT '' COMMENT 'GAID(Android广告标识)',
  `ip` VARCHAR(128) DEFAULT '' COMMENT 'IP地址',
  `longitude` DECIMAL(10,6) DEFAULT NULL COMMENT '经度',
  `latitude` DECIMAL(10,6) DEFAULT NULL COMMENT '纬度',
  `sim_operator` VARCHAR(32) DEFAULT '' COMMENT 'SIM运营商(telcel/movistar/AT&T)',
  `app_version` VARCHAR(16) DEFAULT '' COMMENT 'App版本',
  `rooted` CHAR(1) DEFAULT '0' COMMENT '是否root/越狱(0否 1是)',
  `emulator` CHAR(1) DEFAULT '0' COMMENT '是否模拟器(0否 1是)',
  `network_type` VARCHAR(16) DEFAULT '' COMMENT '网络类型(wifi/4g)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_device_apply` (`apply_id`),
  KEY `idx_credit_device_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件设备/行为信息表';
CREATE TABLE `credit_customer_document` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `doc_type` VARCHAR(32) DEFAULT '' COMMENT '影像类型(INE_FRONT/INE_BACK/CURP/ADDRESS_PROOF/INCOME_PROOF/SELFIE/BANK_CARD)',
  `file_url` VARCHAR(255) DEFAULT '' COMMENT '文件URL(OSS)',
  `ocr_result` TEXT COMMENT 'OCR识别结果(json)',
  `quality_score` DECIMAL(5,2) DEFAULT NULL COMMENT '影像质量分',
  `anti_fake_result` VARCHAR(64) DEFAULT '' COMMENT '防伪校验结果',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_doc_apply` (`apply_id`),
  KEY `idx_credit_doc_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件影像/证件资料表';
CREATE TABLE `credit_customer_employment` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `employment_type` VARCHAR(32) DEFAULT '' COMMENT '就业类型(formal/informal/independiente/jubilado)',
  `employer_name` VARCHAR(128) DEFAULT '' COMMENT '雇主名称',
  `employer_rfc` VARCHAR(13) DEFAULT '' COMMENT '雇主RFC税号',
  `occupation` VARCHAR(64) DEFAULT '' COMMENT '职业',
  `industry` VARCHAR(64) DEFAULT '' COMMENT '行业',
  `monthly_income` DECIMAL(18,2) DEFAULT 0.00 COMMENT '月收入',
  `income_proof_type` VARCHAR(32) DEFAULT '' COMMENT '收入证明类型(nomina/efectivo/otros)',
  `seniority_months` INT DEFAULT 0 COMMENT '工龄(月)',
  `pay_frequency` VARCHAR(16) DEFAULT '' COMMENT '发薪频率(semanal/quincenal/mensual)',
  `company_address` VARCHAR(255) DEFAULT '' COMMENT '公司地址',
  `company_phone` VARCHAR(20) DEFAULT '' COMMENT '公司电话',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_emp_apply` (`apply_id`),
  KEY `idx_credit_emp_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件工作信息表';
CREATE TABLE `credit_customer_finance` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `finance_type` VARCHAR(16) DEFAULT '' COMMENT '类型(INCOME收入 OBLIGATION负债)',
  `category` VARCHAR(32) DEFAULT '' COMMENT '类别(NOMINA REMESA RENTA NEGOCIO PENSION等)',
  `amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '收入金额或月供',
  `frequency` VARCHAR(16) DEFAULT '' COMMENT '频率(仅收入)',
  `institution` VARCHAR(128) DEFAULT '' COMMENT '机构(仅负债)',
  `balance` DECIMAL(18,2) DEFAULT NULL COMMENT '余额(仅负债)',
  `remaining_term` INT DEFAULT NULL COMMENT '剩余期数(仅负债)',
  `proof_type` VARCHAR(32) DEFAULT '' COMMENT '证明类型',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_finance_apply` (`apply_id`),
  KEY `idx_credit_finance_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件收入与负债表';
CREATE TABLE `credit_customer_guarantor` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '借款人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '借款人证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '借款人证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '借款人姓名(冗余)',
  `guarantor_role` VARCHAR(32) DEFAULT '' COMMENT '角色(AVAL OBLIGADO_SOLIDARIO COAPPLICANT)',
  `guarantor_customer_id` BIGINT DEFAULT NULL COMMENT '担保人自然人主档ID',
  `guarantor_document_type` VARCHAR(16) DEFAULT '' COMMENT '担保人证件类型',
  `guarantor_document_number` VARCHAR(64) DEFAULT '' COMMENT '担保人证件号码(加密)',
  `guarantor_customer_name` VARCHAR(128) DEFAULT '' COMMENT '担保人姓名',
  `relationship` VARCHAR(32) DEFAULT '' COMMENT '与借款人的关系',
  `guarantor_mobile` VARCHAR(20) DEFAULT '' COMMENT '担保人手机号(加密)',
  `monthly_income` DECIMAL(18,2) DEFAULT NULL COMMENT '担保人月收入',
  `consent_status` VARCHAR(16) DEFAULT '' COMMENT '授权状态(AUTHORIZED已授权 PENDING待补授权)',
  `consent_id` BIGINT DEFAULT NULL COMMENT '担保人授权记录ID',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_guarantor_apply` (`apply_id`),
  KEY `idx_credit_guarantor_customer` (`customer_id`),
  KEY `idx_credit_guarantor_person` (`guarantor_customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件担保人表';
CREATE TABLE `credit_customer_verification` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID(冗余)',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(冗余)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(冗余,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(冗余)',
  `check_type` VARCHAR(32) DEFAULT '' COMMENT '验证类型',
  `result` VARCHAR(16) DEFAULT '' COMMENT '结果(PASS FAIL REVIEW)',
  `score` DECIMAL(10,4) DEFAULT NULL COMMENT '分数',
  `source` VARCHAR(64) DEFAULT '' COMMENT '来源',
  `raw_response` TEXT COMMENT '原始响应',
  `checked_time` DATETIME COMMENT '验证时间',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`id`),
  KEY `idx_credit_verification_apply` (`apply_id`),
  KEY `idx_credit_verification_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='进件验证结果表';
CREATE TABLE `credit_identity_callback_event` (
  `event_pk` BIGINT NOT NULL COMMENT '身份回调事件ID',
  `provider` VARCHAR(32) NOT NULL COMMENT '供应商标识',
  `event_kind` VARCHAR(32) NOT NULL COMMENT 'REDIRECT_CODE/PROVIDER_NOTIFICATION',
  `event_key_hash` CHAR(64) NOT NULL COMMENT '规范化事件键（一次性code或供应商事件号）的SHA-256，不保存原值',
  `event_type` VARCHAR(64) DEFAULT NULL COMMENT '脱敏后的供应商事件类型',
  `verification_request_id` VARCHAR(128) DEFAULT NULL COMMENT '映射到的验证请求号，归属不明时为空',
  `provider_request_id` VARCHAR(128) DEFAULT NULL COMMENT '供应商请求号',
  `apply_id` BIGINT DEFAULT NULL COMMENT '映射到的授信申请ID，归属不明时为空',
  `mall_order_no` VARCHAR(64) DEFAULT NULL COMMENT '映射到的商城订单编号，归属不明时为空',
  `customer_id` BIGINT DEFAULT NULL COMMENT '映射到的客户ID，归属不明时为空',
  `status` VARCHAR(24) NOT NULL COMMENT 'RECEIVED/PROCESSING/PROCESSED/EXCEPTION',
  `payload_data` MEDIUMTEXT DEFAULT NULL COMMENT '原始回跳/通知密文，仅由credit加密字段处理器写入',
  `payload_hash` CHAR(64) NOT NULL COMMENT '原始回跳/通知SHA-256，用于完整性和重放核对',
  `received_time` DATETIME(6) NOT NULL COMMENT '首次持久化接收时间',
  `processed_time` DATETIME(6) DEFAULT NULL COMMENT '进入最终处理状态的时间',
  `error_code` VARCHAR(64) DEFAULT NULL COMMENT '脱敏异常代码',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`event_pk`),
  UNIQUE KEY `uk_credit_identity_callback_event` (`provider`, `event_key_hash`),
  KEY `idx_credit_identity_callback_provider_request` (`provider`, `provider_request_id`),
  KEY `idx_credit_identity_callback_recovery` (`status`, `received_time`),
  KEY `idx_credit_identity_callback_request` (`verification_request_id`, `received_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='身份验证回跳与通知去重、归属和处理状态；归属不明不推进业务';
CREATE TABLE `credit_identity_verification` (
  `verification_id` BIGINT NOT NULL COMMENT '身份验证记录ID',
  `verification_request_id` VARCHAR(128) NOT NULL COMMENT '稳定验证请求号',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `credit_apply_no` VARCHAR(64) NOT NULL COMMENT '授信申请编号',
  `mall_order_no` VARCHAR(64) NOT NULL COMMENT '商城订单编号',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `verification_type` VARCHAR(32) NOT NULL COMMENT 'OCR/LIVENESS/FACE_MATCH',
  `request_hash` CHAR(64) NOT NULL COMMENT '幂等请求要素SHA-256',
  `provider` VARCHAR(32) NOT NULL COMMENT '供应商标识，Mock结果明确为MOCK',
  `provider_request_id` VARCHAR(128) DEFAULT NULL COMMENT '供应商原请求号',
  `status` VARCHAR(32) NOT NULL COMMENT 'PROCESSING/PENDING_REVIEW/PASS/REJECT/TECHNICAL_FAILURE/EXPIRED',
  `required_flag` BIT(1) NOT NULL COMMENT '是否为当前产品必需验证项',
  `valid_flag` CHAR(1) NOT NULL DEFAULT 'Y' COMMENT '当前有效Y/已作废N',
  `active_key` VARCHAR(96) DEFAULT NULL COMMENT '有效唯一键applyId:type，作废后NULL',
  `invalidated_by` VARCHAR(128) DEFAULT NULL COMMENT '导致作废的新验证请求号',
  `invalidated_time` DATETIME(6) DEFAULT NULL COMMENT '作废时间',
  `document_hash` CHAR(64) NOT NULL COMMENT '证件版本指纹',
  `evidence_resource_ref` VARCHAR(512) DEFAULT NULL COMMENT '加密影像common-oss受控引用，托管活体发起时为空',
  `evidence_sha256` CHAR(64) DEFAULT NULL COMMENT '影像SHA-256，托管活体发起时为空',
  `raw_response_ref` VARCHAR(512) DEFAULT NULL COMMENT '加密原始响应common-oss引用',
  `raw_response_sha256` CHAR(64) DEFAULT NULL COMMENT '原始响应SHA-256',
  `capture_resource_ref` VARCHAR(512) DEFAULT NULL COMMENT 'Kynect/ChromaLive最佳帧加密受控引用，禁止URL和正文',
  `capture_sha256` CHAR(64) DEFAULT NULL COMMENT '最佳帧SHA-256',
  `score` DECIMAL(10,6) DEFAULT NULL COMMENT '供应商分数',
  `threshold` DECIMAL(10,6) DEFAULT NULL COMMENT 'credit批准阈值',
  `threshold_version` VARCHAR(64) DEFAULT NULL COMMENT '阈值规则版本',
  `provider_version` VARCHAR(64) DEFAULT NULL COMMENT '供应商/适配器版本',
  `ocr_fields_json` TEXT COMMENT '加密的OCR字段、字段值和逐字段置信度JSON',
  `manual_review_status` VARCHAR(32) DEFAULT NULL COMMENT 'PENDING/PASS/FAIL/NOT_REQUIRED',
  `manual_reviewer` VARCHAR(64) DEFAULT NULL COMMENT '人工核对人',
  `manual_review_time` DATETIME(6) DEFAULT NULL COMMENT '人工核对时间',
  `manual_review_reason` VARCHAR(512) DEFAULT NULL COMMENT '人工核对必要摘要',
  `evidence_retain_until` DATETIME(6) NOT NULL COMMENT '证据保留截止时间',
  `failure_code` VARCHAR(64) DEFAULT NULL COMMENT '脱敏技术/业务失败代码',
  `expire_time` DATETIME(6) DEFAULT NULL COMMENT '供应商验证过期时间',
  `completed_time` DATETIME(6) DEFAULT NULL COMMENT '最终业务结论时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`verification_id`),
  UNIQUE KEY `uk_credit_identity_active` (`active_key`),
  KEY `idx_credit_identity_retention` (`evidence_retain_until`),
  UNIQUE KEY `uk_credit_identity_request` (`verification_request_id`),
  KEY `idx_credit_identity_order` (`mall_order_no`, `customer_id`),
  KEY `idx_credit_identity_provider` (`provider`, `provider_request_id`),
  KEY `idx_credit_identity_apply` (`apply_id`, `verification_type`, `valid_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='申请级身份验证请求及当前投影';
CREATE TABLE `credit_identity_verification_result` (
  `result_id` BIGINT NOT NULL COMMENT '追加式结果ID',
  `verification_request_id` VARCHAR(128) NOT NULL COMMENT '稳定验证请求号',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `observation_type` VARCHAR(32) NOT NULL COMMENT 'PROVIDER_START/PROVIDER_QUERY/MANUAL_REVIEW/INVALIDATED',
  `status` VARCHAR(32) NOT NULL COMMENT '本次观察状态，不回写旧历史',
  `provider` VARCHAR(32) DEFAULT NULL COMMENT '供应商标识',
  `provider_request_id` VARCHAR(128) DEFAULT NULL COMMENT '供应商原请求号',
  `score` DECIMAL(10,6) DEFAULT NULL COMMENT '本次分数',
  `threshold` DECIMAL(10,6) DEFAULT NULL COMMENT '本次阈值',
  `threshold_version` VARCHAR(64) DEFAULT NULL COMMENT '本次阈值版本',
  `provider_version` VARCHAR(64) DEFAULT NULL COMMENT '本次供应商版本',
  `ocr_fields_json` TEXT COMMENT '加密的本次OCR字段及置信度JSON',
  `raw_response_ref` VARCHAR(512) DEFAULT NULL COMMENT '加密原始响应common-oss引用',
  `raw_response_sha256` CHAR(64) DEFAULT NULL COMMENT '原始响应SHA-256',
  `failure_code` VARCHAR(64) DEFAULT NULL COMMENT '脱敏失败代码',
  `operator_name` VARCHAR(64) DEFAULT NULL COMMENT '观察或核对操作人',
  `reason` VARCHAR(512) DEFAULT NULL COMMENT '必要非敏感摘要',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者，历史结果正常不更新',
  `update_time` DATETIME(6) DEFAULT NULL COMMENT '更新时间，历史结果正常不更新',
  PRIMARY KEY (`result_id`),
  KEY `idx_credit_identity_result_apply` (`apply_id`, `result_id`),
  KEY `idx_credit_identity_result_request` (`verification_request_id`, `result_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='身份验证追加式历史结果，禁止覆盖旧尝试';
CREATE TABLE `credit_installment_command` (
  `command_id` BIGINT NOT NULL COMMENT '客户命令ID',
  `request_id` VARCHAR(128) NOT NULL COMMENT '稳定命令请求号',
  `command_type` VARCHAR(32) NOT NULL COMMENT 'PLAN_CONFIRM/CONTRACT_SIGN/CONTRACT_REVISION/CONSENT_REVOKE',
  `apply_id` BIGINT NOT NULL COMMENT '授信申请ID',
  `mall_order_no` VARCHAR(64) NOT NULL COMMENT '商城订单编号',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `consent_type` VARCHAR(64) DEFAULT NULL COMMENT '授权撤回类型',
  `plan_id` VARCHAR(64) DEFAULT NULL COMMENT '方案ID',
  `plan_version` INT DEFAULT NULL COMMENT '方案版本',
  `contract_id` BIGINT DEFAULT NULL COMMENT '合同ID',
  `contract_version` INT DEFAULT NULL COMMENT '合同版本',
  `previous_contract_version` INT DEFAULT NULL COMMENT '修订前已签版本',
  `revision_reason` VARCHAR(512) DEFAULT NULL COMMENT '受控修订原因',
  `evidence_resource_ref` VARCHAR(512) DEFAULT NULL COMMENT '签约凭证common-oss受控引用',
  `evidence_sha256` CHAR(64) DEFAULT NULL COMMENT '签约凭证SHA-256',
  `request_hash` CHAR(64) NOT NULL COMMENT '命令要素SHA-256',
  `receipt_no` VARCHAR(64) NOT NULL COMMENT '首次受理回执号',
  `status` VARCHAR(32) NOT NULL COMMENT '命令处理状态',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`command_id`),
  UNIQUE KEY `uk_credit_installment_receipt` (`receipt_no`),
  UNIQUE KEY `uk_credit_installment_request` (`request_id`),
  KEY `idx_credit_installment_order` (`mall_order_no`, `customer_id`),
  KEY `idx_credit_installment_apply` (`apply_id`, `command_type`, `command_id`),
  UNIQUE KEY `uk_credit_installment_contract` (`command_type`, `contract_id`, `contract_version`),
  UNIQUE KEY `uk_credit_installment_plan` (`apply_id`, `command_type`, `plan_id`, `plan_version`, `contract_version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='客户分期方案确认与合同签署幂等事实';
CREATE TABLE `credit_installment_intake` (
  `intake_id` BIGINT NOT NULL COMMENT '正式提交快照ID',
  `request_id` VARCHAR(128) NOT NULL COMMENT '稳定正式提交请求号',
  `apply_id` BIGINT NOT NULL COMMENT '既有授信申请ID',
  `mall_order_no` VARCHAR(64) NOT NULL COMMENT '商城订单编号',
  `customer_id` BIGINT NOT NULL COMMENT '既有客户ID',
  `request_hash` CHAR(64) NOT NULL COMMENT '归属及完整报文SHA-256',
  `payload_json` TEXT NOT NULL COMMENT '加密的正式资料原始报文JSON',
  `receive_time` DATETIME(6) NOT NULL COMMENT '首次接收时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`intake_id`),
  UNIQUE KEY `uk_credit_installment_intake_request` (`request_id`),
  KEY `idx_credit_installment_intake_apply` (`apply_id`, `receive_time`),
  KEY `idx_credit_installment_intake_order` (`mall_order_no`, `customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='既有分期申请正式资料提交快照，不新建申请或风险请求';
CREATE TABLE `credit_installment_supplement` (
  `supplement_id` BIGINT NOT NULL COMMENT '补件事实ID',
  `request_id` VARCHAR(128) NOT NULL COMMENT '稳定补件请求号',
  `apply_id` BIGINT NOT NULL COMMENT '既有授信申请ID',
  `mall_order_no` VARCHAR(64) NOT NULL COMMENT '商城订单编号',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `risk_decision_id` BIGINT NOT NULL COMMENT '原风险补件决策ID',
  `item_code` VARCHAR(64) NOT NULL COMMENT '当前补件项目编码',
  `content_json` TEXT COMMENT '加密的结构化补件内容',
  `evidence_refs_json` TEXT COMMENT '加密的受控证据引用与SHA-256列表',
  `request_hash` CHAR(64) NOT NULL COMMENT '请求归属与内容SHA-256',
  `receipt_no` VARCHAR(64) NOT NULL COMMENT '首次补件回执号',
  `status` VARCHAR(32) NOT NULL COMMENT 'PROCESSING/SUCCESS/UNKNOWN/REJECTED',
  `reassessment_decision_id` BIGINT DEFAULT NULL COMMENT 'risk重评决策ID',
  `reassessment_request_id` VARCHAR(128) DEFAULT NULL COMMENT 'risk确定生成的重评请求号',
  `risk_result` VARCHAR(32) DEFAULT NULL COMMENT '重评风险结论',
  `review_status` VARCHAR(64) DEFAULT NULL COMMENT '重评审核状态',
  `result_message` VARCHAR(512) DEFAULT NULL COMMENT '必要非敏感结果摘要',
  `submitted_time` DATETIME(6) NOT NULL COMMENT '首次提交时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(6) DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
  PRIMARY KEY (`supplement_id`),
  KEY `idx_credit_supplement_reassessment` (`reassessment_decision_id`),
  UNIQUE KEY `uk_credit_supplement_receipt` (`receipt_no`),
  UNIQUE KEY `uk_credit_supplement_request` (`request_id`),
  KEY `idx_credit_supplement_apply` (`apply_id`, `submitted_time`),
  UNIQUE KEY `uk_credit_supplement_decision_item` (`risk_decision_id`, `item_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='客户补件事实及原风险决策重评关联，不新建客户或申请';
CREATE TABLE `credit_line` (
  `line_id` BIGINT NOT NULL COMMENT '额度账户ID',
  `credit_contract_id` BIGINT NOT NULL COMMENT '关联授信合同ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `product_id` BIGINT NOT NULL COMMENT '产品ID',
  `total_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '授信总额度',
  `used_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '已用额度',
  `available_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '可用额度',
  `frozen_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '冻结额度',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `effective_date` DATETIME COMMENT '生效日期',
  `expire_date` DATETIME COMMENT '到期日期',
  `version` INT DEFAULT 0 COMMENT '乐观锁(额度并发控制)',
  `biz_status` VARCHAR(32) DEFAULT 'NORMAL' COMMENT '额度状态(NORMAL正常 FROZEN冻结 EXPIRED到期 CLOSED销户)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`line_id`),
  UNIQUE KEY `uk_credit_line_contract` (`credit_contract_id`),
  KEY `idx_credit_line_customer` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='额度账户表';
CREATE TABLE `credit_line_log` (
  `log_id` BIGINT NOT NULL COMMENT '记录ID',
  `line_id` BIGINT NOT NULL COMMENT '额度账户ID',
  `change_type` VARCHAR(32) DEFAULT '' COMMENT '变动类型(OCCUPY占用 RELEASE释放 ADJUST调整 FREEZE冻结 UNFREEZE解冻 EXPIRE到期)',
  `change_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '变动金额(正/负)',
  `before_total` DECIMAL(18,2) DEFAULT 0.00 COMMENT '变动前总额度',
  `after_total` DECIMAL(18,2) DEFAULT 0.00 COMMENT '变动后总额度',
  `before_used` DECIMAL(18,2) DEFAULT 0.00 COMMENT '变动前已用额度',
  `after_used` DECIMAL(18,2) DEFAULT 0.00 COMMENT '变动后已用额度',
  `before_available` DECIMAL(18,2) DEFAULT 0.00 COMMENT '变动前可用额度',
  `after_available` DECIMAL(18,2) DEFAULT 0.00 COMMENT '变动后可用额度',
  `before_frozen` DECIMAL(18,2) DEFAULT 0.00 COMMENT '变动前冻结额度',
  `after_frozen` DECIMAL(18,2) DEFAULT 0.00 COMMENT '变动后冻结额度',
  `change_reason` VARCHAR(255) DEFAULT '' COMMENT '变更原因',
  `ref_type` VARCHAR(32) DEFAULT '' COMMENT '关联单据类型(LOAN用信 REPAY还款 ADJUST调整)',
  `ref_no` VARCHAR(64) DEFAULT '' COMMENT '关联单据号',
  `operator` VARCHAR(64) DEFAULT '' COMMENT '操作人(系统/人工)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`log_id`),
  KEY `idx_credit_line_log_line` (`line_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='额度变动流水表';
CREATE TABLE `credit_outbox_event` (
  `outbox_id` BIGINT NOT NULL COMMENT 'Outbox记录ID',
  `event_id` VARCHAR(160) NOT NULL COMMENT '全局事件编号',
  `event_type` VARCHAR(64) NOT NULL COMMENT '事件类型(RISK_DECISION_REQUEST/LOAN_DISBURSED/REPAY_VERIFIED/OVERDUE/SETTLED/COLLECTION_RESULT)',
  `aggregate_type` VARCHAR(32) NOT NULL COMMENT '聚合类型(CREDIT/LOAN)',
  `aggregate_id` VARCHAR(64) NOT NULL COMMENT '聚合业务ID',
  `scene_code` VARCHAR(32) NOT NULL COMMENT '决策场景编码',
  `request_id` VARCHAR(64) NOT NULL COMMENT '稳定业务请求流水号',
  `context_version` VARCHAR(64) NOT NULL COMMENT '风险上下文模式版本',
  `payload_data` LONGTEXT NOT NULL COMMENT '固定风险决策请求或统一贷后事件JSON',
  `payload_hash` VARCHAR(64) NOT NULL COMMENT '请求报文SHA-256',
  `decision_id` BIGINT DEFAULT NULL COMMENT '风险决策ID',
  `result_payload` LONGTEXT COMMENT '已取得的风险结果JSON',
  `publish_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '投递状态(PENDING/PROCESSING/DECIDED/RETRY/SUCCESS/DEAD)',
  `retry_count` INT NOT NULL DEFAULT 0 COMMENT '已重试次数',
  `max_retry_count` INT NOT NULL DEFAULT 20 COMMENT '最大重试次数',
  `available_time` DATETIME(3) NOT NULL COMMENT '可投递时间',
  `next_retry_time` DATETIME(3) DEFAULT NULL COMMENT '下次重试时间',
  `last_retry_time` DATETIME(3) DEFAULT NULL COMMENT '最近投递时间',
  `published_time` DATETIME(3) DEFAULT NULL COMMENT '完成时间',
  `last_error` VARCHAR(2000) DEFAULT NULL COMMENT '最近错误',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) DEFAULT NULL COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`outbox_id`),
  KEY `idx_credit_outbox_decision` (`decision_id`),
  UNIQUE KEY `uk_credit_outbox_event_id` (`event_id`),
  KEY `idx_credit_outbox_retry` (`publish_status`, `next_retry_time`),
  UNIQUE KEY `uk_credit_outbox_request` (`scene_code`, `request_id`, `event_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='信贷风险决策请求及贷后风险事件Outbox';
CREATE TABLE `credit_payment_attempt` (
  `attempt_id` BIGINT NOT NULL COMMENT '技术尝试ID',
  `payment_order_id` BIGINT NOT NULL COMMENT '支付交易ID',
  `attempt_no` INT NOT NULL COMMENT '交易内递增尝试号',
  `operation` VARCHAR(24) NOT NULL COMMENT 'CREATE/QUERY/INSTRUCTION/CANCEL',
  `request_no` VARCHAR(160) NOT NULL COMMENT '外部调用稳定幂等键',
  `request_digest` CHAR(64) NOT NULL COMMENT '脱敏请求摘要SHA-256',
  `request_payload_ref` VARCHAR(500) DEFAULT NULL COMMENT '受控加密请求引用，不保存完整报文',
  `response_payload_ref` VARCHAR(500) DEFAULT NULL COMMENT '受控加密响应引用',
  `result_status` VARCHAR(32) NOT NULL COMMENT 'CALL_SUCCEEDED/CALL_FAILED/UNKNOWN，不代表资金终态',
  `channel_status` VARCHAR(64) DEFAULT NULL COMMENT '脱敏渠道原始状态',
  `channel_trade_no` VARCHAR(128) DEFAULT NULL COMMENT '渠道交易号',
  `error_code` VARCHAR(64) DEFAULT NULL COMMENT '脱敏错误码',
  `error_message` VARCHAR(500) DEFAULT NULL COMMENT '脱敏错误摘要',
  `http_status` INT DEFAULT NULL COMMENT '渠道HTTP状态',
  `duration_ms` BIGINT DEFAULT NULL COMMENT '调用耗时毫秒',
  `occurred_time` DATETIME(3) NOT NULL COMMENT '尝试时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME(3) DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME(3) DEFAULT NULL,
  PRIMARY KEY (`attempt_id`),
  UNIQUE KEY `uk_credit_payment_attempt_request` (`request_no`),
  UNIQUE KEY `uk_credit_payment_attempt_no` (`payment_order_id`, `attempt_no`),
  KEY `idx_credit_payment_attempt_order` (`payment_order_id`, `occurred_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='渠道创建、查单和指令技术尝试';
CREATE TABLE `credit_payment_event` (
  `event_pk` BIGINT NOT NULL COMMENT '通知事件主键',
  `event_id` VARCHAR(128) NOT NULL COMMENT '渠道事件号',
  `channel` VARCHAR(32) NOT NULL COMMENT '渠道编码',
  `provider` VARCHAR(32) NOT NULL COMMENT '适配器编码',
  `merchant_id` VARCHAR(64) NOT NULL COMMENT '渠道商户号',
  `nonce` VARCHAR(128) NOT NULL COMMENT '通知nonce',
  `event_type` VARCHAR(64) NOT NULL COMMENT '标准化事件类型',
  `channel_trade_no` VARCHAR(128) DEFAULT NULL COMMENT '渠道流水号',
  `merchant_order_no` VARCHAR(128) DEFAULT NULL COMMENT '渠道商户订单号',
  `business_request_no` VARCHAR(128) DEFAULT NULL COMMENT '业务请求号',
  `bill_no` VARCHAR(64) DEFAULT NULL COMMENT '借据号',
  `payload_data` TEXT NOT NULL COMMENT '受控加密的原始报文',
  `payload_hash` CHAR(64) NOT NULL COMMENT '原始报文SHA-256',
  `signature_hash` CHAR(64) NOT NULL COMMENT '验签摘要，不含密钥',
  `verified_flag` CHAR(1) NOT NULL DEFAULT 'N' COMMENT '验签状态',
  `event_status` VARCHAR(32) NOT NULL COMMENT '渠道原始状态',
  `event_time` DATETIME(3) NOT NULL COMMENT '渠道事件发生时间',
  `received_time` DATETIME(3) NOT NULL COMMENT '接收时间',
  `processed_time` DATETIME(3) DEFAULT NULL COMMENT '处理完成时间',
  `status` VARCHAR(24) NOT NULL COMMENT 'RECEIVED/PROCESSING/PROCESSED/IGNORED_STALE/EXCEPTION',
  `ownership` VARCHAR(16) NOT NULL COMMENT 'NEW/LEGACY/UNKNOWN',
  `payment_order_id` BIGINT DEFAULT NULL COMMENT '命中的支付交易ID',
  `error_code` VARCHAR(64) DEFAULT NULL COMMENT '异常分类',
  `error_message` VARCHAR(500) DEFAULT NULL COMMENT '脱敏异常摘要',
  `retry_count` INT NOT NULL DEFAULT 0 COMMENT '本地恢复次数',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `remark` VARCHAR(500) DEFAULT NULL,
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME(3) DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME(3) DEFAULT NULL,
  PRIMARY KEY (`event_pk`),
  UNIQUE KEY `uk_credit_payment_event_id` (`channel`, `event_id`),
  KEY `idx_credit_payment_event_order` (`payment_order_id`, `received_time`),
  KEY `idx_credit_payment_event_recovery` (`status`, `received_time`),
  UNIQUE KEY `uk_credit_payment_event_nonce` (`channel`, `merchant_id`, `nonce`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='验签后支付通知、幂等与乱序审计';
CREATE TABLE `credit_payment_order` (
  `payment_order_id` BIGINT NOT NULL COMMENT '支付交易ID',
  `payment_no` VARCHAR(64) NOT NULL COMMENT '对外支付单号',
  `payment_type` VARCHAR(32) NOT NULL COMMENT 'DOWN_PAYMENT/DISBURSEMENT/REPAYMENT',
  `business_request_no` VARCHAR(128) NOT NULL COMMENT '业务类型内稳定请求号',
  `business_no` VARCHAR(128) NOT NULL COMMENT '订单号/用信申请号/还款申请号',
  `business_id` BIGINT DEFAULT NULL COMMENT '业务记录ID',
  `customer_id` BIGINT DEFAULT NULL COMMENT '客户ID',
  `credit_contract_id` BIGINT DEFAULT NULL COMMENT '授信合同ID',
  `loan_apply_id` BIGINT DEFAULT NULL COMMENT '用信申请ID',
  `loan_contract_id` BIGINT DEFAULT NULL COMMENT '借据ID',
  `repay_apply_id` BIGINT DEFAULT NULL COMMENT '还款申请ID',
  `period_no` INT DEFAULT NULL COMMENT '还款期次',
  `mall_order_no` VARCHAR(64) DEFAULT NULL COMMENT '商城订单号',
  `amount` DECIMAL(18,2) NOT NULL COMMENT '业务应付/应放金额',
  `currency` VARCHAR(8) NOT NULL COMMENT 'ISO 4217币种',
  `received_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '渠道确认实收/实付金额',
  `fee_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '手续费',
  `tax_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '税费IVA',
  `channel` VARCHAR(32) NOT NULL COMMENT 'SPEI/OXXO/CARD/PAY_PAGE',
  `provider` VARCHAR(32) NOT NULL COMMENT '渠道适配器编码',
  `merchant_id` VARCHAR(64) NOT NULL COMMENT '渠道商户号',
  `pay_url` VARCHAR(1000) DEFAULT NULL COMMENT '经批准的支付页地址',
  `payment_instruction` VARCHAR(2000) DEFAULT NULL COMMENT '脱敏支付指令',
  `reference_no` VARCHAR(128) DEFAULT NULL COMMENT 'OXXO/SPEI参考号',
  `valid_until` DATETIME(3) DEFAULT NULL COMMENT '支付指令有效期',
  `status` VARCHAR(24) NOT NULL COMMENT 'CREATED/WAIT_PAY/PROCESSING/UNKNOWN/RECOVERING/SUCCESS/FAILED/EXPIRED',
  `channel_result` VARCHAR(24) NOT NULL DEFAULT 'NONE' COMMENT 'NONE/PROCESSING/SUCCESS/FAILED/EXPIRED',
  `final_flag` CHAR(1) NOT NULL DEFAULT 'N' COMMENT '渠道最终结论(Y/N)',
  `channel_trade_no` VARCHAR(128) DEFAULT NULL COMMENT '渠道交易/流水号',
  `failure_code` VARCHAR(64) DEFAULT NULL COMMENT '脱敏失败码',
  `failure_message` VARCHAR(500) DEFAULT NULL COMMENT '脱敏失败摘要',
  `local_posting_status` VARCHAR(24) NOT NULL DEFAULT 'NONE' COMMENT 'NONE/PENDING/PROCESSING/POSTED/FAILED',
  `posting_error` VARCHAR(500) DEFAULT NULL COMMENT '本地账务/核销/交付失败摘要',
  `manual_review_status` VARCHAR(24) NOT NULL DEFAULT 'NONE' COMMENT '人工核对状态(NONE/RESOLVED)',
  `manual_reviewed_by` VARCHAR(64) DEFAULT NULL COMMENT '人工核对操作人',
  `manual_reviewed_time` DATETIME(3) DEFAULT NULL COMMENT '人工核对时间',
  `manual_review_reason` VARCHAR(500) DEFAULT NULL COMMENT '人工核对原因摘要',
  `recovery_count` INT NOT NULL DEFAULT 0 COMMENT '查单恢复次数',
  `last_recovery_time` DATETIME(3) DEFAULT NULL COMMENT '最近查单时间',
  `next_recovery_time` DATETIME(3) DEFAULT NULL COMMENT '下次查单时间',
  `accepted_time` DATETIME(3) DEFAULT NULL COMMENT '渠道受理时间',
  `final_time` DATETIME(3) DEFAULT NULL COMMENT '渠道最终时间',
  `posted_time` DATETIME(3) DEFAULT NULL COMMENT '本地联动完成时间',
  `retry_of_order_id` BIGINT DEFAULT NULL COMMENT '受控重试关联的原支付交易ID',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`payment_order_id`),
  UNIQUE KEY `uk_credit_payment_no` (`payment_no`),
  KEY `idx_credit_payment_loan` (`loan_contract_id`, `repay_apply_id`),
  KEY `idx_credit_payment_business` (`payment_type`, `business_no`),
  UNIQUE KEY `uk_credit_payment_business_request` (`payment_type`, `business_request_no`),
  KEY `idx_credit_payment_recovery` (`status`, `next_recovery_time`),
  UNIQUE KEY `uk_credit_payment_channel_trade` (`channel`, `merchant_id`, `channel_trade_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='首付、放款、还款统一支付交易';
CREATE TABLE `credit_payment_recon_action` (
  `action_id` BIGINT NOT NULL COMMENT '审计动作ID',
  `diff_id` BIGINT NOT NULL COMMENT '差异ID',
  `action_type` VARCHAR(32) NOT NULL COMMENT 'COMPARE/REQUEST_RECOVERY/APPROVE/REJECT/EXECUTE',
  `operator_id` VARCHAR(64) NOT NULL COMMENT '操作人',
  `operator_role` VARCHAR(64) NOT NULL COMMENT '操作角色/权限',
  `request_id` VARCHAR(128) NOT NULL COMMENT '幂等操作命令号',
  `detail` VARCHAR(1000) DEFAULT NULL COMMENT '脱敏核对/恢复摘要',
  `result` VARCHAR(32) NOT NULL COMMENT '动作结果',
  `action_time` DATETIME(3) NOT NULL COMMENT '操作时间',
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME(3) DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME(3) DEFAULT NULL,
  PRIMARY KEY (`action_id`),
  UNIQUE KEY `uk_credit_payment_recon_action_request` (`request_id`),
  KEY `idx_credit_payment_recon_action_diff` (`diff_id`, `action_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='支付对账人工处理不可变审计';
CREATE TABLE `credit_payment_recon_batch` (
  `batch_id` BIGINT NOT NULL COMMENT '对账批次ID',
  `batch_no` VARCHAR(80) NOT NULL COMMENT '对账批次号',
  `channel` VARCHAR(32) NOT NULL COMMENT '渠道',
  `provider` VARCHAR(32) NOT NULL COMMENT '适配器编码',
  `merchant_id` VARCHAR(64) NOT NULL COMMENT '商户号',
  `business_date` DATE NOT NULL COMMENT '批准业务时区业务日',
  `timezone` VARCHAR(64) NOT NULL COMMENT '业务时区IANA标识',
  `payment_type` VARCHAR(32) NOT NULL COMMENT '交易类型',
  `status` VARCHAR(24) NOT NULL COMMENT 'RUNNING/READY_FOR_REVIEW/COMPLETED/FAILED',
  `channel_file_ref` VARCHAR(500) DEFAULT NULL COMMENT '渠道文件受控引用',
  `channel_version` VARCHAR(128) DEFAULT NULL COMMENT '渠道查询/文件版本',
  `local_snapshot_hash` CHAR(64) DEFAULT NULL COMMENT '本地快照SHA-256',
  `channel_snapshot_hash` CHAR(64) DEFAULT NULL COMMENT '渠道快照SHA-256',
  `local_count` INT NOT NULL DEFAULT 0 COMMENT '本地记录数',
  `channel_count` INT NOT NULL DEFAULT 0 COMMENT '渠道记录数',
  `matched_count` INT NOT NULL DEFAULT 0 COMMENT '匹配数',
  `diff_count` INT NOT NULL DEFAULT 0 COMMENT '差异数',
  `unresolved_count` INT NOT NULL DEFAULT 0 COMMENT '未分类/未处理差异数',
  `started_time` DATETIME(3) NOT NULL COMMENT '开始时间',
  `completed_time` DATETIME(3) DEFAULT NULL COMMENT '完成时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `error_message` VARCHAR(500) DEFAULT NULL COMMENT '失败摘要',
  `remark` VARCHAR(500) DEFAULT NULL,
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME(3) DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME(3) DEFAULT NULL,
  PRIMARY KEY (`batch_id`),
  UNIQUE KEY `uk_credit_payment_recon_batch_no` (`batch_no`),
  KEY `idx_credit_payment_recon_batch` (`status`, `business_date`),
  UNIQUE KEY `uk_credit_payment_recon_scope` (`channel`, `merchant_id`, `business_date`, `timezone`, `payment_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='按业务时区/商户/类型冻结口径的支付对账批次';
CREATE TABLE `credit_payment_recon_diff` (
  `diff_id` BIGINT NOT NULL COMMENT '差异ID',
  `batch_id` BIGINT NOT NULL COMMENT '对账批次ID',
  `payment_order_id` BIGINT DEFAULT NULL COMMENT '本地支付交易ID',
  `channel_trade_no` VARCHAR(128) DEFAULT NULL COMMENT '渠道流水号',
  `channel_business_request_no` VARCHAR(128) DEFAULT NULL COMMENT '渠道商户订单号/业务请求号',
  `diff_type` VARCHAR(32) NOT NULL COMMENT 'LOCAL_MISSING/CHANNEL_MISSING/STATUS_MISMATCH/AMOUNT_MISMATCH/CURRENCY_MISMATCH/DUPLICATE_CHANNEL_TRADE/OWNERSHIP_ANOMALY/UNCLASSIFIED',
  `channel_status` VARCHAR(64) DEFAULT NULL COMMENT '渠道状态',
  `local_status` VARCHAR(32) DEFAULT NULL COMMENT '本地状态',
  `local_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '本地金额',
  `channel_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '渠道金额',
  `local_currency` VARCHAR(8) DEFAULT NULL COMMENT '本地币种',
  `channel_currency` VARCHAR(8) DEFAULT NULL COMMENT '渠道币种',
  `local_merchant_id` VARCHAR(64) DEFAULT NULL COMMENT '本地商户',
  `channel_merchant_id` VARCHAR(64) DEFAULT NULL COMMENT '渠道商户',
  `ownership` VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN' COMMENT 'NEW/LEGACY/UNKNOWN',
  `evidence_json` TEXT DEFAULT NULL COMMENT '脱敏证据JSON',
  `status` VARCHAR(24) NOT NULL COMMENT 'OPEN/AUTO_RECOVERING/AUTO_RECOVERED/MANUAL_REQUIRED/APPROVED/RESOLVED/REJECTED',
  `resolution` VARCHAR(1000) DEFAULT NULL COMMENT '核对结论/处理结果',
  `requested_by` VARCHAR(64) DEFAULT NULL COMMENT '发起恢复人员或AUTO',
  `approved_by` VARCHAR(64) DEFAULT NULL COMMENT '复核批准人员(不得与申请人相同)',
  `recovery_request_id` VARCHAR(128) DEFAULT NULL COMMENT '人工批准恢复命令号',
  `requested_time` DATETIME(3) DEFAULT NULL COMMENT '申请时间',
  `approved_time` DATETIME(3) DEFAULT NULL COMMENT '批准时间',
  `resolved_time` DATETIME(3) DEFAULT NULL COMMENT '恢复/核对完成时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `remark` VARCHAR(500) DEFAULT NULL,
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME(3) DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME(3) DEFAULT NULL,
  PRIMARY KEY (`diff_id`),
  KEY `idx_credit_payment_recon_diff_recovery` (`recovery_request_id`),
  KEY `idx_credit_payment_recon_diff_batch` (`batch_id`, `status`),
  KEY `idx_credit_payment_recon_diff_order` (`payment_order_id`, `channel_trade_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='支付对账差异与批准恢复状态';
CREATE TABLE `credit_product` (
  `product_id` BIGINT NOT NULL COMMENT '产品ID',
  `product_code` VARCHAR(64) NOT NULL COMMENT '产品编码(唯一)',
  `product_name` VARCHAR(128) DEFAULT '' COMMENT '产品名称(管理端)',
  `product_name_es` VARCHAR(128) DEFAULT '' COMMENT '西班牙语产品名(面向客户)',
  `product_type` VARCHAR(32) DEFAULT '' COMMENT '产品类型(CASH现金消费贷 INSTALLMENT消费分期 BUSINESS个人经营贷)',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种(默认MXN)',
  `credit_mode` VARCHAR(16) DEFAULT 'CYCLE' COMMENT '额度模式(CYCLE循环 SINGLE单笔)',
  `min_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '最小授信额度',
  `max_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '最大授信额度',
  `min_term` INT DEFAULT 0 COMMENT '最小期限(期数)',
  `max_term` INT DEFAULT 0 COMMENT '最大期限(期数)',
  `term_unit` VARCHAR(16) DEFAULT 'MONTH' COMMENT '期限单位(MONTH月 DAY天)',
  `interest_rate` DECIMAL(10,6) DEFAULT 0.000000 COMMENT '年利率(小数)',
  `cat_rate` DECIMAL(10,6) DEFAULT 0.000000 COMMENT 'CAT总年化成本(墨西哥强制披露)',
  `overdue_rate` DECIMAL(10,6) DEFAULT 0.000000 COMMENT '逾期罚息年利率',
  `late_fee` DECIMAL(18,2) DEFAULT 0.00 COMMENT '滞纳金(固定)',
  `tax_rate` DECIMAL(10,6) DEFAULT 0.000000 COMMENT '税率(IVA增值税)',
  `fee_rate` DECIMAL(10,6) DEFAULT 0.000000 COMMENT '服务/手续费率',
  `repay_method` VARCHAR(32) DEFAULT '' COMMENT '还款方式(EQUAL_INSTALLMENT等额本息 EQUAL_PRINCIPAL等额本金 INTEREST_FIRST先息后本 DAILY随借随还)',
  `support_channels` VARCHAR(128) DEFAULT '' COMMENT '支持还款渠道(SPEI/OXXO/CARD,逗号分隔)',
  `grace_days` INT DEFAULT 0 COMMENT '宽限期(天)',
  `effective_date` DATETIME COMMENT '产品生效日',
  `expire_date` DATETIME COMMENT '产品失效日',
  `biz_status` VARCHAR(32) DEFAULT 'DRAFT' COMMENT '产品状态(DRAFT草稿 ON_SHELF上架 OFF_SHELF下架 ARCHIVED归档)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  `risk_auto_grant` CHAR(1) NOT NULL DEFAULT 'N' COMMENT '最终风险通过后允许自动授信生效(Y/N)',
  PRIMARY KEY (`product_id`),
  UNIQUE KEY `uk_credit_product_code` (`product_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='信贷产品配置表';
CREATE TABLE `credit_risk_action` (
  `credit_action_id` BIGINT NOT NULL COMMENT 'credit处置记录ID',
  `action_request_id` VARCHAR(64) NOT NULL COMMENT 'risk处置请求编号(唯一)',
  `action_type` VARCHAR(32) NOT NULL COMMENT '处置类型',
  `alert_id` BIGINT DEFAULT NULL COMMENT 'risk预警关联ID',
  `request_payload` LONGTEXT NOT NULL COMMENT '固定处置命令JSON',
  `request_hash` VARCHAR(64) NOT NULL COMMENT '处置命令SHA-256',
  `receipt_no` VARCHAR(64) NOT NULL COMMENT 'credit回执编号',
  `action_status` VARCHAR(32) NOT NULL COMMENT '回执状态(PROCESSING/SUCCESS/REJECTED/FAILED)',
  `response_payload` LONGTEXT COMMENT '完整回执JSON',
  `reject_reason` VARCHAR(1000) DEFAULT NULL COMMENT '业务拒绝原因',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME(3) DEFAULT NULL COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME(3) DEFAULT NULL COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`credit_action_id`),
  UNIQUE KEY `uk_credit_risk_action_request` (`action_request_id`),
  KEY `idx_credit_risk_action_alert` (`alert_id`),
  UNIQUE KEY `uk_credit_risk_action_receipt` (`receipt_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='credit风险处置幂等执行及回执表';
CREATE TABLE `customer_info` (
  `customer_id` BIGINT NOT NULL COMMENT '自然人客户ID',
  `document_type` VARCHAR(16) DEFAULT '' COMMENT '证件类型(INE/CURP/RFC/PASSPORT/NSS)',
  `document_number` VARCHAR(64) DEFAULT '' COMMENT '证件号码(自然人唯一标识,加密)',
  `customer_name` VARCHAR(128) DEFAULT '' COMMENT '客户姓名(脱敏)',
  `curp` VARCHAR(18) DEFAULT '' COMMENT 'CURP人口登记唯一码(加密)',
  `rfc` VARCHAR(13) DEFAULT '' COMMENT 'RFC税号',
  `ine` VARCHAR(20) DEFAULT '' COMMENT 'INE选举身份证号',
  `gender` CHAR(1) DEFAULT '2' COMMENT '性别(0男 1女 2未知)',
  `birthday` DATETIME COMMENT '出生日期',
  `nationality` VARCHAR(32) DEFAULT '' COMMENT '国籍',
  `birth_state` VARCHAR(64) DEFAULT '' COMMENT '出生州',
  `marital_status` VARCHAR(16) DEFAULT '' COMMENT '婚姻状况',
  `dependents` INT DEFAULT 0 COMMENT '赡养人数',
  `education_level` VARCHAR(32) DEFAULT '' COMMENT '学历',
  `mobile` VARCHAR(20) DEFAULT '' COMMENT '手机号(含+52,加密)',
  `email` VARCHAR(64) DEFAULT '' COMMENT '邮箱',
  `lang` VARCHAR(8) DEFAULT 'es' COMMENT '语言偏好(es/en)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`customer_id`),
  UNIQUE KEY `uk_customer_info_doc` (`document_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='自然人客户主档表(稳定)';
CREATE TABLE `flow_node_log` (
  `log_id` BIGINT NOT NULL COMMENT '记录ID',
  `chain_code` VARCHAR(64) DEFAULT '' COMMENT '流程链编码(credit_audit_chain等)',
  `biz_type` VARCHAR(32) DEFAULT '' COMMENT '业务类型(CREDIT授信 LOAN用信 DISBURSE放款 REPAY还款 POSTLOAN贷后)',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务单据ID',
  `biz_no` VARCHAR(64) DEFAULT '' COMMENT '业务单据号',
  `node_id` VARCHAR(64) DEFAULT '' COMMENT '节点ID(component名)',
  `node_name` VARCHAR(128) DEFAULT '' COMMENT '节点名称',
  `node_seq` INT DEFAULT 0 COMMENT '节点执行顺序',
  `node_status` VARCHAR(16) DEFAULT '' COMMENT '节点状态(SUCCESS成功 FAIL失败 SKIP跳过)',
  `input_data` TEXT COMMENT '入参快照(json)',
  `output_data` TEXT COMMENT '出参快照(json)',
  `error_msg` VARCHAR(1000) DEFAULT '' COMMENT '失败原因',
  `cost_time` BIGINT DEFAULT 0 COMMENT '耗时(毫秒)',
  `start_time` DATETIME COMMENT '开始时间',
  `end_time` DATETIME COMMENT '结束时间',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`log_id`),
  KEY `idx_flow_node_log_chain` (`chain_code`),
  KEY `idx_flow_node_log_biz` (`biz_type`, `biz_no`),
  KEY `idx_flow_node_log_biz_time` (`biz_type`, `biz_no`, `start_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程节点执行记录表';
CREATE TABLE `loan_apply` (
  `loan_apply_id` BIGINT NOT NULL COMMENT '用信申请ID',
  `apply_no` VARCHAR(64) DEFAULT '' COMMENT '用信申请编号',
  `credit_contract_id` BIGINT NOT NULL COMMENT '关联授信合同ID',
  `line_id` BIGINT NOT NULL COMMENT '额度账户ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `product_id` BIGINT NOT NULL COMMENT '产品ID',
  `loan_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '借款金额',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `loan_term` INT DEFAULT 0 COMMENT '借款期数',
  `repay_method` VARCHAR(32) DEFAULT '' COMMENT '还款方式',
  `interest_rate` DECIMAL(10,6) DEFAULT 0.000000 COMMENT '执行年利率',
  `purpose` VARCHAR(255) DEFAULT '' COMMENT '借款用途',
  `apply_channel` VARCHAR(32) DEFAULT '' COMMENT '进件渠道',
  `device_id` VARCHAR(128) DEFAULT '' COMMENT '设备指纹',
  `approver` VARCHAR(64) DEFAULT '' COMMENT '审批人',
  `approve_time` DATETIME COMMENT '审批时间',
  `approve_opinion` VARCHAR(500) DEFAULT '' COMMENT '审批意见',
  `partner_req_no` VARCHAR(64) DEFAULT '' COMMENT '合作方请求流水号',
  `process_status` VARCHAR(32) DEFAULT 'PENDING' COMMENT '流程状态(PENDING待审批 PROCESSING审批中 SUCCESS成功 FAIL失败 CANCELED撤销)',
  `biz_status` VARCHAR(32) DEFAULT 'APPLYING' COMMENT '业务状态(APPLYING申请中 REJECTED已拒绝 TO_DISBURSE待放款 DISBURSED已放款 REPAYING还款中 SETTLED已结清 INVALID已失效)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  `loan_request_id` VARCHAR(64) DEFAULT NULL COMMENT '用信请求编号(商城交付重试保持不变)',
  `risk_decision_id` BIGINT DEFAULT NULL COMMENT '风险决策ID',
  `risk_score` INT DEFAULT NULL COMMENT '风险评分',
  `risk_result` VARCHAR(32) DEFAULT NULL COMMENT '风险结果',
  `risk_process_status` VARCHAR(32) DEFAULT NULL COMMENT '风险处理状态',
  `risk_final_flag` CHAR(1) DEFAULT 'N' COMMENT '风险最终结论标记(Y/N)',
  `risk_reason_summary` VARCHAR(1000) DEFAULT NULL COMMENT '必要风险原因摘要',
  `risk_snapshot` LONGTEXT DEFAULT NULL COMMENT '风险决策开始时固定的用信快照(JSON)',
  `risk_snapshot_hash` VARCHAR(64) DEFAULT '' COMMENT '用信快照SHA-256',
  `risk_snapshot_time` DATETIME(3) DEFAULT NULL COMMENT '用信快照固定时间',
  `risk_decision_expire_time` DATETIME(3) DEFAULT NULL COMMENT '风险决策有效期截止时间',
  `approved_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '风险最终批准金额',
  `approved_term` INT DEFAULT NULL COMMENT '风险最终批准期限',
  `approved_rate` DECIMAL(10,6) DEFAULT NULL COMMENT '风险最终批准利率',
  PRIMARY KEY (`loan_apply_id`),
  KEY `idx_loan_apply_no` (`apply_no`),
  KEY `idx_loan_apply_contract` (`credit_contract_id`),
  KEY `idx_loan_apply_customer` (`customer_id`),
  UNIQUE KEY `uk_loan_apply_request_id` (`loan_request_id`),
  KEY `idx_loan_apply_partner_req` (`partner_req_no`),
  KEY `idx_loan_apply_risk_decision` (`risk_decision_id`),
  KEY `idx_loan_apply_credit_contract` (`credit_contract_id`, `create_time`),
  KEY `idx_loan_apply_risk_recovery` (`biz_status`, `process_status`, `apply_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用信申请表';
CREATE TABLE `loan_contract` (
  `loan_contract_id` BIGINT NOT NULL COMMENT '用信合同ID',
  `bill_no` VARCHAR(64) NOT NULL COMMENT '借据编号(系统唯一,真正的借据号)',
  `contract_no` VARCHAR(64) DEFAULT '' COMMENT '借款合同上的标志编号(合同文本编号)',
  `credit_contract_id` BIGINT NOT NULL COMMENT '关联授信合同ID',
  `loan_apply_id` BIGINT NOT NULL COMMENT '关联用信申请ID',
  `line_id` BIGINT NOT NULL COMMENT '额度账户ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `product_id` BIGINT NOT NULL COMMENT '产品ID',
  `principal` DECIMAL(18,2) DEFAULT 0.00 COMMENT '放款本金',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `interest_rate` DECIMAL(10,6) DEFAULT 0.000000 COMMENT '执行年利率',
  `cat_rate` DECIMAL(10,6) DEFAULT 0.000000 COMMENT 'CAT总年化成本',
  `repay_method` VARCHAR(32) DEFAULT '' COMMENT '还款方式',
  `loan_term` INT DEFAULT 0 COMMENT '借款期数',
  `total_interest` DECIMAL(18,2) DEFAULT 0.00 COMMENT '总利息',
  `total_tax` DECIMAL(18,2) DEFAULT 0.00 COMMENT '总税费(IVA)',
  `total_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '本息费合计',
  `disburse_time` DATETIME COMMENT '放款时间',
  `disburse_clabe` VARCHAR(18) DEFAULT '' COMMENT '放款CLABE账户',
  `disburse_channel` VARCHAR(32) DEFAULT '' COMMENT '放款渠道(SPEI)',
  `disburse_trans_no` VARCHAR(64) DEFAULT '' COMMENT '放款通道流水号(SPEI参考号)',
  `settle_time` DATETIME COMMENT '结清时间',
  `partner_req_no` VARCHAR(64) DEFAULT '' COMMENT '合作方请求流水号',
  `process_status` VARCHAR(32) DEFAULT 'DISBURSING' COMMENT '放款流程状态(DISBURSING放款中 DISBURSED放款成功 DISBURSE_FAIL放款失败)',
  `biz_status` VARCHAR(32) DEFAULT 'EFFECTIVE' COMMENT '合同状态(EFFECTIVE生效 REPAYING还款中 SETTLED结清 EARLY_SETTLED提前结清 OVERDUE逾期 TERMINATED终止)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`loan_contract_id`),
  UNIQUE KEY `uk_loan_contract_bill_no` (`bill_no`),
  KEY `idx_loan_contract_credit` (`credit_contract_id`),
  KEY `idx_loan_contract_customer` (`customer_id`),
  UNIQUE KEY `uk_loan_contract_apply` (`loan_apply_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用信合同表(借据)';
CREATE TABLE `repay_apply` (
  `repay_apply_id` BIGINT NOT NULL COMMENT '还款申请ID',
  `apply_no` VARCHAR(64) DEFAULT '' COMMENT '还款申请编号',
  `loan_contract_id` BIGINT NOT NULL COMMENT '关联用信合同ID(借据)',
  `credit_contract_id` BIGINT NOT NULL COMMENT '关联授信合同ID',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `repay_type` VARCHAR(32) DEFAULT 'NORMAL' COMMENT '还款类型(NORMAL按期 PARTIAL部分提前 EARLY提前结清 OVERDUE逾期还款)',
  `repay_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '还款金额',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `pay_channel` VARCHAR(32) DEFAULT '' COMMENT '还款渠道(SPEI转账 OXXO现金 CARD卡扣 DOMICILIACION自动扣款)',
  `clabe` VARCHAR(18) DEFAULT '' COMMENT '扣款CLABE(卡扣时)',
  `oxxo_reference` VARCHAR(32) DEFAULT '' COMMENT 'OXXO参考号(OXXO还款)',
  `payment_trans_no` VARCHAR(128) DEFAULT NULL COMMENT '支付通道扣款流水号',
  `repay_time` DATETIME COMMENT '申请时间',
  `verify_time` DATETIME COMMENT '核销时间',
  `partner_req_no` VARCHAR(64) DEFAULT '' COMMENT '合作方请求流水号',
  `process_status` VARCHAR(32) DEFAULT 'PENDING' COMMENT '扣款流程状态(PENDING待扣款 PROCESSING扣款中 SUCCESS成功 FAIL失败)',
  `biz_status` VARCHAR(32) DEFAULT 'TO_VERIFY' COMMENT '核销状态(TO_VERIFY待核销 VERIFIED已核销 REVERSED已冲正)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  `period_no` INT DEFAULT NULL COMMENT '指定核销期次(空表示按顺序冲销)',
  PRIMARY KEY (`repay_apply_id`),
  KEY `idx_repay_apply_no` (`apply_no`),
  KEY `idx_repay_apply_credit` (`credit_contract_id`),
  KEY `idx_repay_apply_loan` (`loan_contract_id`),
  KEY `idx_repay_apply_partner_req` (`partner_req_no`),
  KEY `idx_repay_apply_loan_contract` (`loan_contract_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='还款申请表';
CREATE TABLE `repay_record` (
  `record_id` BIGINT NOT NULL COMMENT '还款流水ID',
  `repay_apply_id` BIGINT NOT NULL COMMENT '关联还款申请ID',
  `loan_contract_id` BIGINT NOT NULL COMMENT '关联用信合同ID(借据)',
  `credit_contract_id` BIGINT NOT NULL COMMENT '关联授信合同ID',
  `schedule_id` BIGINT DEFAULT NULL COMMENT '关联还款计划ID(逐期核销)',
  `customer_id` BIGINT NOT NULL COMMENT '客户ID',
  `amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '还款总额',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种',
  `principal_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '核销本金',
  `interest_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '核销利息',
  `fee_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '核销费用',
  `tax_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '核销税费',
  `overdue_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '核销罚息',
  `pay_channel` VARCHAR(32) DEFAULT '' COMMENT '还款渠道',
  `trans_no` VARCHAR(64) DEFAULT '' COMMENT '通道流水号(SPEI/OXXO)',
  `repay_time` DATETIME COMMENT '还款时间',
  `partner_req_no` VARCHAR(64) DEFAULT '' COMMENT '合作方请求流水号',
  `biz_status` VARCHAR(32) DEFAULT 'SUCCESS' COMMENT '流水状态(SUCCESS成功 REVERSED已冲正)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`record_id`),
  KEY `idx_repay_record_credit` (`credit_contract_id`),
  KEY `idx_repay_record_loan` (`loan_contract_id`),
  KEY `idx_repay_record_apply` (`repay_apply_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='还款流水表';
CREATE TABLE `repay_schedule` (
  `schedule_id` BIGINT NOT NULL COMMENT '还款计划ID',
  `loan_contract_id` BIGINT NOT NULL COMMENT '关联用信合同ID(借据)',
  `credit_contract_id` BIGINT NOT NULL COMMENT '关联授信合同ID',
  `period` INT DEFAULT 0 COMMENT '期次',
  `due_date` DATETIME COMMENT '应还日期',
  `principal` DECIMAL(18,2) DEFAULT 0.00 COMMENT '应还本金',
  `interest` DECIMAL(18,2) DEFAULT 0.00 COMMENT '应还利息',
  `fee` DECIMAL(18,2) DEFAULT 0.00 COMMENT '应还费用',
  `tax` DECIMAL(18,2) DEFAULT 0.00 COMMENT '应还税费(IVA)',
  `overdue_fee` DECIMAL(18,2) DEFAULT 0.00 COMMENT '罚息/滞纳金',
  `paid_principal` DECIMAL(18,2) DEFAULT 0.00 COMMENT '已还本金',
  `paid_interest` DECIMAL(18,2) DEFAULT 0.00 COMMENT '已还利息',
  `paid_fee` DECIMAL(18,2) DEFAULT 0.00 COMMENT '已还费用',
  `paid_tax` DECIMAL(18,2) DEFAULT 0.00 COMMENT '已还税费',
  `remain_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '剩余应还',
  `oxxo_reference` VARCHAR(32) DEFAULT '' COMMENT '本期OXXO付款参考号',
  `settle_date` DATETIME COMMENT '实际结清日',
  `partner_req_no` VARCHAR(64) DEFAULT '' COMMENT '合作方请求流水号',
  `biz_status` VARCHAR(32) DEFAULT 'NOT_DUE' COMMENT '计划状态(NOT_DUE未到期 DUE待还款 PARTIAL部分还款 PAID已还清 OVERDUE逾期)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`schedule_id`),
  KEY `idx_repay_schedule_credit` (`credit_contract_id`),
  KEY `idx_repay_schedule_loan` (`loan_contract_id`),
  KEY `idx_repay_schedule_due_status` (`biz_status`, `due_date`),
  KEY `idx_repay_schedule_loan_period` (`loan_contract_id`, `period`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='还款计划表';
-- ----------------------------
-- Risk control enhancement schema (incremental merged)
-- ----------------------------
alter table credit_product add column current_risk_config_id bigint(20) default null comment '当前生效风险配置版本ID';
alter table collection_record add column case_id bigint(20) default null comment '关联催收案件ID';
alter table collection_record add column structured_result varchar(64) default '' comment '结构化催收结果';
alter table collection_record add column structured_payload text default null comment '结构化结果报文(JSON)';
alter table collection_record add column promise_amount decimal(18,2) default null comment '承诺还款金额';
alter table collection_record add column contact_channel varchar(32) default '' comment '触达渠道';
alter table collection_record add column receipt_no varchar(64) default '' comment '外部触达回执号';
alter table credit_customer_device add column device_hash varchar(64) default '' comment '设备标识哈希';
alter table credit_customer_device add column proxy_flag char(1) default '0' comment '是否代理/VPN(0否 1是)';
alter table credit_customer_device add column sensor_consistent char(1) default 'Y' comment '传感器一致性(Y一致 N异常)';
alter table credit_customer_device add column capture_version varchar(32) default '' comment '采集SDK版本';
alter table credit_customer_device add column device_risk_summary text default null comment '设备风险摘要(JSON)';
alter table credit_customer_device add column missing_reason varchar(64) default '' comment '设备标识缺失原因';
alter table credit_identity_verification add column decision_id bigint(20) default null comment '关联风险决策ID';
alter table credit_identity_verification add column step_up_id bigint(20) default null comment '关联风险加验指令ID';
alter table credit_identity_verification add column attempt_limit int(11) default null comment '允许尝试次数';
alter table credit_identity_verification add column attempt_no int(11) default 0 comment '当前尝试序号';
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
alter table collection_record add index idx_collection_record_case (case_id);
alter table credit_customer_device add index idx_credit_device_hash (device_hash);
alter table credit_identity_verification add index idx_credit_identity_decision (decision_id);
alter table credit_risk_action add index idx_credit_risk_action_decision (decision_id);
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


-- 4. Business test data: exactly 10 deterministic rows per table
-- Rows use the reserved TEST ID range 910000000000000000+; no real customer data.
-- store_employee rows are DISABLE with an invalid placeholder credential.
-- approve_log (10 test rows)
INSERT INTO `approve_log` (`log_id`, `biz_type`, `biz_id`, `node`, `action`, `del_flag`, `risk_decision_id`) VALUES (910000000000000100, 'CREDIT', 1, 'TEST_NODE_1', 'TEST_ACTION_1', '0', 910000000000008000);
INSERT INTO `approve_log` (`log_id`, `biz_type`, `biz_id`, `node`, `action`, `del_flag`, `risk_decision_id`) VALUES (910000000000000101, 'CREDIT', 2, 'TEST_NODE_2', 'TEST_ACTION_2', '0', 910000000000008001);
INSERT INTO `approve_log` (`log_id`, `biz_type`, `biz_id`, `node`, `action`, `del_flag`, `risk_decision_id`) VALUES (910000000000000102, 'CREDIT', 3, 'TEST_NODE_3', 'TEST_ACTION_3', '0', 910000000000008002);
INSERT INTO `approve_log` (`log_id`, `biz_type`, `biz_id`, `node`, `action`, `del_flag`, `risk_decision_id`) VALUES (910000000000000103, 'CREDIT', 4, 'TEST_NODE_4', 'TEST_ACTION_4', '0', 910000000000008003);
INSERT INTO `approve_log` (`log_id`, `biz_type`, `biz_id`, `node`, `action`, `del_flag`, `risk_decision_id`) VALUES (910000000000000104, 'CREDIT', 5, 'TEST_NODE_5', 'TEST_ACTION_5', '0', 910000000000008004);
INSERT INTO `approve_log` (`log_id`, `biz_type`, `biz_id`, `node`, `action`, `del_flag`, `risk_decision_id`) VALUES (910000000000000105, 'CREDIT', 6, 'TEST_NODE_6', 'TEST_ACTION_6', '0', 910000000000008005);
INSERT INTO `approve_log` (`log_id`, `biz_type`, `biz_id`, `node`, `action`, `del_flag`, `risk_decision_id`) VALUES (910000000000000106, 'CREDIT', 7, 'TEST_NODE_7', 'TEST_ACTION_7', '0', 910000000000008006);
INSERT INTO `approve_log` (`log_id`, `biz_type`, `biz_id`, `node`, `action`, `del_flag`, `risk_decision_id`) VALUES (910000000000000107, 'CREDIT', 8, 'TEST_NODE_8', 'TEST_ACTION_8', '0', 910000000000008007);
INSERT INTO `approve_log` (`log_id`, `biz_type`, `biz_id`, `node`, `action`, `del_flag`, `risk_decision_id`) VALUES (910000000000000108, 'CREDIT', 9, 'TEST_NODE_9', 'TEST_ACTION_9', '0', 910000000000008008);
INSERT INTO `approve_log` (`log_id`, `biz_type`, `biz_id`, `node`, `action`, `del_flag`, `risk_decision_id`) VALUES (910000000000000109, 'CREDIT', 10, 'TEST_NODE_10', 'TEST_ACTION_10', '0', 910000000000008009);

-- biz_status_log (10 test rows)
INSERT INTO `biz_status_log` (`log_id`, `biz_type`, `from_status`, `to_status`, `from_process_status`, `to_process_status`, `from_biz_status`, `to_biz_status`, `risk_decision_id`, `del_flag`) VALUES (910000000000000200, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008000, '0');
INSERT INTO `biz_status_log` (`log_id`, `biz_type`, `from_status`, `to_status`, `from_process_status`, `to_process_status`, `from_biz_status`, `to_biz_status`, `risk_decision_id`, `del_flag`) VALUES (910000000000000201, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008001, '0');
INSERT INTO `biz_status_log` (`log_id`, `biz_type`, `from_status`, `to_status`, `from_process_status`, `to_process_status`, `from_biz_status`, `to_biz_status`, `risk_decision_id`, `del_flag`) VALUES (910000000000000202, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008002, '0');
INSERT INTO `biz_status_log` (`log_id`, `biz_type`, `from_status`, `to_status`, `from_process_status`, `to_process_status`, `from_biz_status`, `to_biz_status`, `risk_decision_id`, `del_flag`) VALUES (910000000000000203, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008003, '0');
INSERT INTO `biz_status_log` (`log_id`, `biz_type`, `from_status`, `to_status`, `from_process_status`, `to_process_status`, `from_biz_status`, `to_biz_status`, `risk_decision_id`, `del_flag`) VALUES (910000000000000204, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008004, '0');
INSERT INTO `biz_status_log` (`log_id`, `biz_type`, `from_status`, `to_status`, `from_process_status`, `to_process_status`, `from_biz_status`, `to_biz_status`, `risk_decision_id`, `del_flag`) VALUES (910000000000000205, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008005, '0');
INSERT INTO `biz_status_log` (`log_id`, `biz_type`, `from_status`, `to_status`, `from_process_status`, `to_process_status`, `from_biz_status`, `to_biz_status`, `risk_decision_id`, `del_flag`) VALUES (910000000000000206, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008006, '0');
INSERT INTO `biz_status_log` (`log_id`, `biz_type`, `from_status`, `to_status`, `from_process_status`, `to_process_status`, `from_biz_status`, `to_biz_status`, `risk_decision_id`, `del_flag`) VALUES (910000000000000207, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008007, '0');
INSERT INTO `biz_status_log` (`log_id`, `biz_type`, `from_status`, `to_status`, `from_process_status`, `to_process_status`, `from_biz_status`, `to_biz_status`, `risk_decision_id`, `del_flag`) VALUES (910000000000000208, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008008, '0');
INSERT INTO `biz_status_log` (`log_id`, `biz_type`, `from_status`, `to_status`, `from_process_status`, `to_process_status`, `from_biz_status`, `to_biz_status`, `risk_decision_id`, `del_flag`) VALUES (910000000000000209, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008009, '0');

-- collection_record (10 test rows)
INSERT INTO `collection_record` (`record_id`, `loan_contract_id`, `customer_id`, `schedule_id`, `collection_type`, `del_flag`, `risk_alert_id`, `risk_action_request_id`) VALUES (910000000000000300, 910000000000004500, 910000000000004200, 910000000000004800, 'SMS', '0', 910000000000007600, 'TEST_RISK_ACTION_REQUEST_ID_1');
INSERT INTO `collection_record` (`record_id`, `loan_contract_id`, `customer_id`, `schedule_id`, `collection_type`, `del_flag`, `risk_alert_id`, `risk_action_request_id`) VALUES (910000000000000301, 910000000000004501, 910000000000004201, 910000000000004801, 'SMS', '0', 910000000000007601, 'TEST_RISK_ACTION_REQUEST_ID_2');
INSERT INTO `collection_record` (`record_id`, `loan_contract_id`, `customer_id`, `schedule_id`, `collection_type`, `del_flag`, `risk_alert_id`, `risk_action_request_id`) VALUES (910000000000000302, 910000000000004502, 910000000000004202, 910000000000004802, 'SMS', '0', 910000000000007602, 'TEST_RISK_ACTION_REQUEST_ID_3');
INSERT INTO `collection_record` (`record_id`, `loan_contract_id`, `customer_id`, `schedule_id`, `collection_type`, `del_flag`, `risk_alert_id`, `risk_action_request_id`) VALUES (910000000000000303, 910000000000004503, 910000000000004203, 910000000000004803, 'SMS', '0', 910000000000007603, 'TEST_RISK_ACTION_REQUEST_ID_4');
INSERT INTO `collection_record` (`record_id`, `loan_contract_id`, `customer_id`, `schedule_id`, `collection_type`, `del_flag`, `risk_alert_id`, `risk_action_request_id`) VALUES (910000000000000304, 910000000000004504, 910000000000004204, 910000000000004804, 'SMS', '0', 910000000000007604, 'TEST_RISK_ACTION_REQUEST_ID_5');
INSERT INTO `collection_record` (`record_id`, `loan_contract_id`, `customer_id`, `schedule_id`, `collection_type`, `del_flag`, `risk_alert_id`, `risk_action_request_id`) VALUES (910000000000000305, 910000000000004505, 910000000000004205, 910000000000004805, 'SMS', '0', 910000000000007605, 'TEST_RISK_ACTION_REQUEST_ID_6');
INSERT INTO `collection_record` (`record_id`, `loan_contract_id`, `customer_id`, `schedule_id`, `collection_type`, `del_flag`, `risk_alert_id`, `risk_action_request_id`) VALUES (910000000000000306, 910000000000004506, 910000000000004206, 910000000000004806, 'SMS', '0', 910000000000007606, 'TEST_RISK_ACTION_REQUEST_ID_7');
INSERT INTO `collection_record` (`record_id`, `loan_contract_id`, `customer_id`, `schedule_id`, `collection_type`, `del_flag`, `risk_alert_id`, `risk_action_request_id`) VALUES (910000000000000307, 910000000000004507, 910000000000004207, 910000000000004807, 'SMS', '0', 910000000000007607, 'TEST_RISK_ACTION_REQUEST_ID_8');
INSERT INTO `collection_record` (`record_id`, `loan_contract_id`, `customer_id`, `schedule_id`, `collection_type`, `del_flag`, `risk_alert_id`, `risk_action_request_id`) VALUES (910000000000000308, 910000000000004508, 910000000000004208, 910000000000004808, 'SMS', '0', 910000000000007608, 'TEST_RISK_ACTION_REQUEST_ID_9');
INSERT INTO `collection_record` (`record_id`, `loan_contract_id`, `customer_id`, `schedule_id`, `collection_type`, `del_flag`, `risk_alert_id`, `risk_action_request_id`) VALUES (910000000000000309, 910000000000004509, 910000000000004209, 910000000000004809, 'SMS', '0', 910000000000007609, 'TEST_RISK_ACTION_REQUEST_ID_10');

-- credit_admin_access_log (10 test rows)
INSERT INTO `credit_admin_access_log` (`access_id`, `actor_id`, `action_type`, `resource_type`, `resource_id`, `allowed_flag`) VALUES (910000000000000400, 'TEST_ACTOR_ID_1', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_1', 'Y');
INSERT INTO `credit_admin_access_log` (`access_id`, `actor_id`, `action_type`, `resource_type`, `resource_id`, `allowed_flag`) VALUES (910000000000000401, 'TEST_ACTOR_ID_2', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_2', 'Y');
INSERT INTO `credit_admin_access_log` (`access_id`, `actor_id`, `action_type`, `resource_type`, `resource_id`, `allowed_flag`) VALUES (910000000000000402, 'TEST_ACTOR_ID_3', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_3', 'Y');
INSERT INTO `credit_admin_access_log` (`access_id`, `actor_id`, `action_type`, `resource_type`, `resource_id`, `allowed_flag`) VALUES (910000000000000403, 'TEST_ACTOR_ID_4', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_4', 'Y');
INSERT INTO `credit_admin_access_log` (`access_id`, `actor_id`, `action_type`, `resource_type`, `resource_id`, `allowed_flag`) VALUES (910000000000000404, 'TEST_ACTOR_ID_5', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_5', 'Y');
INSERT INTO `credit_admin_access_log` (`access_id`, `actor_id`, `action_type`, `resource_type`, `resource_id`, `allowed_flag`) VALUES (910000000000000405, 'TEST_ACTOR_ID_6', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_6', 'Y');
INSERT INTO `credit_admin_access_log` (`access_id`, `actor_id`, `action_type`, `resource_type`, `resource_id`, `allowed_flag`) VALUES (910000000000000406, 'TEST_ACTOR_ID_7', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_7', 'Y');
INSERT INTO `credit_admin_access_log` (`access_id`, `actor_id`, `action_type`, `resource_type`, `resource_id`, `allowed_flag`) VALUES (910000000000000407, 'TEST_ACTOR_ID_8', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_8', 'Y');
INSERT INTO `credit_admin_access_log` (`access_id`, `actor_id`, `action_type`, `resource_type`, `resource_id`, `allowed_flag`) VALUES (910000000000000408, 'TEST_ACTOR_ID_9', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_9', 'Y');
INSERT INTO `credit_admin_access_log` (`access_id`, `actor_id`, `action_type`, `resource_type`, `resource_id`, `allowed_flag`) VALUES (910000000000000409, 'TEST_ACTOR_ID_10', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_10', 'Y');

-- credit_admin_collection_case (10 test rows)
INSERT INTO `credit_admin_collection_case` (`case_id`, `loan_contract_id`, `status`) VALUES (910000000000000500, 910000000000004500, 'OPEN');
INSERT INTO `credit_admin_collection_case` (`case_id`, `loan_contract_id`, `status`) VALUES (910000000000000501, 910000000000004501, 'OPEN');
INSERT INTO `credit_admin_collection_case` (`case_id`, `loan_contract_id`, `status`) VALUES (910000000000000502, 910000000000004502, 'OPEN');
INSERT INTO `credit_admin_collection_case` (`case_id`, `loan_contract_id`, `status`) VALUES (910000000000000503, 910000000000004503, 'OPEN');
INSERT INTO `credit_admin_collection_case` (`case_id`, `loan_contract_id`, `status`) VALUES (910000000000000504, 910000000000004504, 'OPEN');
INSERT INTO `credit_admin_collection_case` (`case_id`, `loan_contract_id`, `status`) VALUES (910000000000000505, 910000000000004505, 'OPEN');
INSERT INTO `credit_admin_collection_case` (`case_id`, `loan_contract_id`, `status`) VALUES (910000000000000506, 910000000000004506, 'OPEN');
INSERT INTO `credit_admin_collection_case` (`case_id`, `loan_contract_id`, `status`) VALUES (910000000000000507, 910000000000004507, 'OPEN');
INSERT INTO `credit_admin_collection_case` (`case_id`, `loan_contract_id`, `status`) VALUES (910000000000000508, 910000000000004508, 'OPEN');
INSERT INTO `credit_admin_collection_case` (`case_id`, `loan_contract_id`, `status`) VALUES (910000000000000509, 910000000000004509, 'OPEN');

-- credit_admin_command (10 test rows)
INSERT INTO `credit_admin_command` (`command_id`, `request_id`, `command_type`, `actor_id`, `request_hash`, `status`) VALUES (910000000000000600, 'TEST_REQUEST_ID_1', 'STANDARD', 'TEST_ACTOR_ID_1', 'ce5aa01b3cc728fd2275c47d087874e2a9f657c511a0bbc072401276d107cca9', 'SUCCESS');
INSERT INTO `credit_admin_command` (`command_id`, `request_id`, `command_type`, `actor_id`, `request_hash`, `status`) VALUES (910000000000000601, 'TEST_REQUEST_ID_2', 'STANDARD', 'TEST_ACTOR_ID_2', '41ab396232f46a8c1f331d2da4d60887bf58fa20e76044594a5b4173818c61ba', 'SUCCESS');
INSERT INTO `credit_admin_command` (`command_id`, `request_id`, `command_type`, `actor_id`, `request_hash`, `status`) VALUES (910000000000000602, 'TEST_REQUEST_ID_3', 'STANDARD', 'TEST_ACTOR_ID_3', '707257efec8f4cd538dc662eed7ee5dc60ab4c3d4eacfb556a558d98370d3df2', 'SUCCESS');
INSERT INTO `credit_admin_command` (`command_id`, `request_id`, `command_type`, `actor_id`, `request_hash`, `status`) VALUES (910000000000000603, 'TEST_REQUEST_ID_4', 'STANDARD', 'TEST_ACTOR_ID_4', '1371d570d4e21cbb07da140871d5bfaa81512cf69a203232193491dc110c2586', 'SUCCESS');
INSERT INTO `credit_admin_command` (`command_id`, `request_id`, `command_type`, `actor_id`, `request_hash`, `status`) VALUES (910000000000000604, 'TEST_REQUEST_ID_5', 'STANDARD', 'TEST_ACTOR_ID_5', '067e6dc21b5323ac222ab4885d8745f10eadafdd762f4a9e31a5fb06be74dcd8', 'SUCCESS');
INSERT INTO `credit_admin_command` (`command_id`, `request_id`, `command_type`, `actor_id`, `request_hash`, `status`) VALUES (910000000000000605, 'TEST_REQUEST_ID_6', 'STANDARD', 'TEST_ACTOR_ID_6', '3ce939bdb3363e2f4f2926ef88cb6ce8bde7e78b8da88618748e69a2a2cc994d', 'SUCCESS');
INSERT INTO `credit_admin_command` (`command_id`, `request_id`, `command_type`, `actor_id`, `request_hash`, `status`) VALUES (910000000000000606, 'TEST_REQUEST_ID_7', 'STANDARD', 'TEST_ACTOR_ID_7', '3f02a6ef8d54878f2c591deae2691913064a498619adb5c3aadde5d9193738b8', 'SUCCESS');
INSERT INTO `credit_admin_command` (`command_id`, `request_id`, `command_type`, `actor_id`, `request_hash`, `status`) VALUES (910000000000000607, 'TEST_REQUEST_ID_8', 'STANDARD', 'TEST_ACTOR_ID_8', 'e9f0df25f2da9843090be4df67103d38aeab498e396ffac994087af9ddb70d9d', 'SUCCESS');
INSERT INTO `credit_admin_command` (`command_id`, `request_id`, `command_type`, `actor_id`, `request_hash`, `status`) VALUES (910000000000000608, 'TEST_REQUEST_ID_9', 'STANDARD', 'TEST_ACTOR_ID_9', '2d619dd8611bcea0a2fb7cb3e35f61dd17278cd44c778cee36d4a6d94d4c1e64', 'SUCCESS');
INSERT INTO `credit_admin_command` (`command_id`, `request_id`, `command_type`, `actor_id`, `request_hash`, `status`) VALUES (910000000000000609, 'TEST_REQUEST_ID_10', 'STANDARD', 'TEST_ACTOR_ID_10', 'a3694718e06ae58bcee4c94ff075dc00f6197418c42e4be03a231f33fd5adb66', 'SUCCESS');

-- credit_admin_review (10 test rows)
INSERT INTO `credit_admin_review` (`review_id`, `request_id`, `command_type`, `business_id`, `payload_json`, `reason`, `requested_by`, `requested_time`, `status`) VALUES (910000000000000700, 'TEST_REQUEST_ID_1', 'STANDARD', 1, '{}', 'TEST_REASON_1', 'TEST_REQUESTED_BY_1', '2026-01-01 00:00:00', 'PENDING');
INSERT INTO `credit_admin_review` (`review_id`, `request_id`, `command_type`, `business_id`, `payload_json`, `reason`, `requested_by`, `requested_time`, `status`) VALUES (910000000000000701, 'TEST_REQUEST_ID_2', 'STANDARD', 2, '{}', 'TEST_REASON_2', 'TEST_REQUESTED_BY_2', '2026-01-01 00:00:01', 'PENDING');
INSERT INTO `credit_admin_review` (`review_id`, `request_id`, `command_type`, `business_id`, `payload_json`, `reason`, `requested_by`, `requested_time`, `status`) VALUES (910000000000000702, 'TEST_REQUEST_ID_3', 'STANDARD', 3, '{}', 'TEST_REASON_3', 'TEST_REQUESTED_BY_3', '2026-01-01 00:00:02', 'PENDING');
INSERT INTO `credit_admin_review` (`review_id`, `request_id`, `command_type`, `business_id`, `payload_json`, `reason`, `requested_by`, `requested_time`, `status`) VALUES (910000000000000703, 'TEST_REQUEST_ID_4', 'STANDARD', 4, '{}', 'TEST_REASON_4', 'TEST_REQUESTED_BY_4', '2026-01-01 00:00:03', 'PENDING');
INSERT INTO `credit_admin_review` (`review_id`, `request_id`, `command_type`, `business_id`, `payload_json`, `reason`, `requested_by`, `requested_time`, `status`) VALUES (910000000000000704, 'TEST_REQUEST_ID_5', 'STANDARD', 5, '{}', 'TEST_REASON_5', 'TEST_REQUESTED_BY_5', '2026-01-01 00:00:04', 'PENDING');
INSERT INTO `credit_admin_review` (`review_id`, `request_id`, `command_type`, `business_id`, `payload_json`, `reason`, `requested_by`, `requested_time`, `status`) VALUES (910000000000000705, 'TEST_REQUEST_ID_6', 'STANDARD', 6, '{}', 'TEST_REASON_6', 'TEST_REQUESTED_BY_6', '2026-01-01 00:00:05', 'PENDING');
INSERT INTO `credit_admin_review` (`review_id`, `request_id`, `command_type`, `business_id`, `payload_json`, `reason`, `requested_by`, `requested_time`, `status`) VALUES (910000000000000706, 'TEST_REQUEST_ID_7', 'STANDARD', 7, '{}', 'TEST_REASON_7', 'TEST_REQUESTED_BY_7', '2026-01-01 00:00:06', 'PENDING');
INSERT INTO `credit_admin_review` (`review_id`, `request_id`, `command_type`, `business_id`, `payload_json`, `reason`, `requested_by`, `requested_time`, `status`) VALUES (910000000000000707, 'TEST_REQUEST_ID_8', 'STANDARD', 8, '{}', 'TEST_REASON_8', 'TEST_REQUESTED_BY_8', '2026-01-01 00:00:07', 'PENDING');
INSERT INTO `credit_admin_review` (`review_id`, `request_id`, `command_type`, `business_id`, `payload_json`, `reason`, `requested_by`, `requested_time`, `status`) VALUES (910000000000000708, 'TEST_REQUEST_ID_9', 'STANDARD', 9, '{}', 'TEST_REASON_9', 'TEST_REQUESTED_BY_9', '2026-01-01 00:00:08', 'PENDING');
INSERT INTO `credit_admin_review` (`review_id`, `request_id`, `command_type`, `business_id`, `payload_json`, `reason`, `requested_by`, `requested_time`, `status`) VALUES (910000000000000709, 'TEST_REQUEST_ID_10', 'STANDARD', 10, '{}', 'TEST_REASON_10', 'TEST_REQUESTED_BY_10', '2026-01-01 00:00:09', 'PENDING');

-- credit_apply (10 test rows)
INSERT INTO `credit_apply` (`apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `goods_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000000800, 910000000000004200, 910000000000004000, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005700, 910000000000008000, 'STANDARD', 'N');
INSERT INTO `credit_apply` (`apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `goods_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000000801, 910000000000004201, 910000000000004001, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005701, 910000000000008001, 'STANDARD', 'N');
INSERT INTO `credit_apply` (`apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `goods_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000000802, 910000000000004202, 910000000000004002, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005702, 910000000000008002, 'STANDARD', 'N');
INSERT INTO `credit_apply` (`apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `goods_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000000803, 910000000000004203, 910000000000004003, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005703, 910000000000008003, 'STANDARD', 'N');
INSERT INTO `credit_apply` (`apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `goods_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000000804, 910000000000004204, 910000000000004004, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005704, 910000000000008004, 'STANDARD', 'N');
INSERT INTO `credit_apply` (`apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `goods_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000000805, 910000000000004205, 910000000000004005, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005705, 910000000000008005, 'STANDARD', 'N');
INSERT INTO `credit_apply` (`apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `goods_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000000806, 910000000000004206, 910000000000004006, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005706, 910000000000008006, 'STANDARD', 'N');
INSERT INTO `credit_apply` (`apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `goods_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000000807, 910000000000004207, 910000000000004007, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005707, 910000000000008007, 'STANDARD', 'N');
INSERT INTO `credit_apply` (`apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `goods_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000000808, 910000000000004208, 910000000000004008, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005708, 910000000000008008, 'STANDARD', 'N');
INSERT INTO `credit_apply` (`apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `goods_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000000809, 910000000000004209, 910000000000004009, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005709, 910000000000008009, 'STANDARD', 'N');

-- credit_apply_payload (10 test rows)
INSERT INTO `credit_apply_payload` (`id`, `apply_id`, `customer_id`, `seq_no`, `del_flag`) VALUES (910000000000000900, 910000000000000800, 910000000000004200, 'TEST_SEQ_NO_1', '0');
INSERT INTO `credit_apply_payload` (`id`, `apply_id`, `customer_id`, `seq_no`, `del_flag`) VALUES (910000000000000901, 910000000000000801, 910000000000004201, 'TEST_SEQ_NO_2', '0');
INSERT INTO `credit_apply_payload` (`id`, `apply_id`, `customer_id`, `seq_no`, `del_flag`) VALUES (910000000000000902, 910000000000000802, 910000000000004202, 'TEST_SEQ_NO_3', '0');
INSERT INTO `credit_apply_payload` (`id`, `apply_id`, `customer_id`, `seq_no`, `del_flag`) VALUES (910000000000000903, 910000000000000803, 910000000000004203, 'TEST_SEQ_NO_4', '0');
INSERT INTO `credit_apply_payload` (`id`, `apply_id`, `customer_id`, `seq_no`, `del_flag`) VALUES (910000000000000904, 910000000000000804, 910000000000004204, 'TEST_SEQ_NO_5', '0');
INSERT INTO `credit_apply_payload` (`id`, `apply_id`, `customer_id`, `seq_no`, `del_flag`) VALUES (910000000000000905, 910000000000000805, 910000000000004205, 'TEST_SEQ_NO_6', '0');
INSERT INTO `credit_apply_payload` (`id`, `apply_id`, `customer_id`, `seq_no`, `del_flag`) VALUES (910000000000000906, 910000000000000806, 910000000000004206, 'TEST_SEQ_NO_7', '0');
INSERT INTO `credit_apply_payload` (`id`, `apply_id`, `customer_id`, `seq_no`, `del_flag`) VALUES (910000000000000907, 910000000000000807, 910000000000004207, 'TEST_SEQ_NO_8', '0');
INSERT INTO `credit_apply_payload` (`id`, `apply_id`, `customer_id`, `seq_no`, `del_flag`) VALUES (910000000000000908, 910000000000000808, 910000000000004208, 'TEST_SEQ_NO_9', '0');
INSERT INTO `credit_apply_payload` (`id`, `apply_id`, `customer_id`, `seq_no`, `del_flag`) VALUES (910000000000000909, 910000000000000809, 910000000000004209, 'TEST_SEQ_NO_10', '0');

-- credit_contract (10 test rows)
INSERT INTO `credit_contract` (`contract_id`, `apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000001000, 910000000000000800, 910000000000004200, 910000000000004000, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO `credit_contract` (`contract_id`, `apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000001001, 910000000000000801, 910000000000004201, 910000000000004001, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO `credit_contract` (`contract_id`, `apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000001002, 910000000000000802, 910000000000004202, 910000000000004002, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO `credit_contract` (`contract_id`, `apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000001003, 910000000000000803, 910000000000004203, 910000000000004003, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO `credit_contract` (`contract_id`, `apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000001004, 910000000000000804, 910000000000004204, 910000000000004004, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO `credit_contract` (`contract_id`, `apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000001005, 910000000000000805, 910000000000004205, 910000000000004005, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO `credit_contract` (`contract_id`, `apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000001006, 910000000000000806, 910000000000004206, 910000000000004006, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO `credit_contract` (`contract_id`, `apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000001007, 910000000000000807, 910000000000004207, 910000000000004007, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO `credit_contract` (`contract_id`, `apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000001008, 910000000000000808, 910000000000004208, 910000000000004008, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO `credit_contract` (`contract_id`, `apply_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000001009, 910000000000000809, 910000000000004209, 910000000000004009, 'MXN', 'SIGNED', 'EFFECTIVE', '0');

-- credit_customer (10 test rows)
INSERT INTO `credit_customer` (`customer_id`, `curp`, `lang`, `process_status`, `biz_status`, `del_flag`, `id`, `apply_id`) VALUES (910000000000004200, 'TEST_CURP_1', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001100, 910000000000000800);
INSERT INTO `credit_customer` (`customer_id`, `curp`, `lang`, `process_status`, `biz_status`, `del_flag`, `id`, `apply_id`) VALUES (910000000000004201, 'TEST_CURP_2', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001101, 910000000000000801);
INSERT INTO `credit_customer` (`customer_id`, `curp`, `lang`, `process_status`, `biz_status`, `del_flag`, `id`, `apply_id`) VALUES (910000000000004202, 'TEST_CURP_3', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001102, 910000000000000802);
INSERT INTO `credit_customer` (`customer_id`, `curp`, `lang`, `process_status`, `biz_status`, `del_flag`, `id`, `apply_id`) VALUES (910000000000004203, 'TEST_CURP_4', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001103, 910000000000000803);
INSERT INTO `credit_customer` (`customer_id`, `curp`, `lang`, `process_status`, `biz_status`, `del_flag`, `id`, `apply_id`) VALUES (910000000000004204, 'TEST_CURP_5', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001104, 910000000000000804);
INSERT INTO `credit_customer` (`customer_id`, `curp`, `lang`, `process_status`, `biz_status`, `del_flag`, `id`, `apply_id`) VALUES (910000000000004205, 'TEST_CURP_6', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001105, 910000000000000805);
INSERT INTO `credit_customer` (`customer_id`, `curp`, `lang`, `process_status`, `biz_status`, `del_flag`, `id`, `apply_id`) VALUES (910000000000004206, 'TEST_CURP_7', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001106, 910000000000000806);
INSERT INTO `credit_customer` (`customer_id`, `curp`, `lang`, `process_status`, `biz_status`, `del_flag`, `id`, `apply_id`) VALUES (910000000000004207, 'TEST_CURP_8', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001107, 910000000000000807);
INSERT INTO `credit_customer` (`customer_id`, `curp`, `lang`, `process_status`, `biz_status`, `del_flag`, `id`, `apply_id`) VALUES (910000000000004208, 'TEST_CURP_9', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001108, 910000000000000808);
INSERT INTO `credit_customer` (`customer_id`, `curp`, `lang`, `process_status`, `biz_status`, `del_flag`, `id`, `apply_id`) VALUES (910000000000004209, 'TEST_CURP_10', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001109, 910000000000000809);

-- credit_customer_address (10 test rows)
INSERT INTO `credit_customer_address` (`id`, `apply_id`, `customer_id`, `document_type`, `address_type`, `residence_type`, `del_flag`) VALUES (910000000000001200, 910000000000000800, 910000000000004200, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO `credit_customer_address` (`id`, `apply_id`, `customer_id`, `document_type`, `address_type`, `residence_type`, `del_flag`) VALUES (910000000000001201, 910000000000000801, 910000000000004201, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO `credit_customer_address` (`id`, `apply_id`, `customer_id`, `document_type`, `address_type`, `residence_type`, `del_flag`) VALUES (910000000000001202, 910000000000000802, 910000000000004202, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO `credit_customer_address` (`id`, `apply_id`, `customer_id`, `document_type`, `address_type`, `residence_type`, `del_flag`) VALUES (910000000000001203, 910000000000000803, 910000000000004203, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO `credit_customer_address` (`id`, `apply_id`, `customer_id`, `document_type`, `address_type`, `residence_type`, `del_flag`) VALUES (910000000000001204, 910000000000000804, 910000000000004204, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO `credit_customer_address` (`id`, `apply_id`, `customer_id`, `document_type`, `address_type`, `residence_type`, `del_flag`) VALUES (910000000000001205, 910000000000000805, 910000000000004205, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO `credit_customer_address` (`id`, `apply_id`, `customer_id`, `document_type`, `address_type`, `residence_type`, `del_flag`) VALUES (910000000000001206, 910000000000000806, 910000000000004206, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO `credit_customer_address` (`id`, `apply_id`, `customer_id`, `document_type`, `address_type`, `residence_type`, `del_flag`) VALUES (910000000000001207, 910000000000000807, 910000000000004207, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO `credit_customer_address` (`id`, `apply_id`, `customer_id`, `document_type`, `address_type`, `residence_type`, `del_flag`) VALUES (910000000000001208, 910000000000000808, 910000000000004208, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO `credit_customer_address` (`id`, `apply_id`, `customer_id`, `document_type`, `address_type`, `residence_type`, `del_flag`) VALUES (910000000000001209, 910000000000000809, 910000000000004209, 'STANDARD', 'HOME', 'STANDARD', '0');

-- credit_customer_bank (10 test rows)
INSERT INTO `credit_customer_bank` (`id`, `apply_id`, `customer_id`, `document_type`, `account_type`, `del_flag`) VALUES (910000000000001300, 910000000000000800, 910000000000004200, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_bank` (`id`, `apply_id`, `customer_id`, `document_type`, `account_type`, `del_flag`) VALUES (910000000000001301, 910000000000000801, 910000000000004201, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_bank` (`id`, `apply_id`, `customer_id`, `document_type`, `account_type`, `del_flag`) VALUES (910000000000001302, 910000000000000802, 910000000000004202, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_bank` (`id`, `apply_id`, `customer_id`, `document_type`, `account_type`, `del_flag`) VALUES (910000000000001303, 910000000000000803, 910000000000004203, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_bank` (`id`, `apply_id`, `customer_id`, `document_type`, `account_type`, `del_flag`) VALUES (910000000000001304, 910000000000000804, 910000000000004204, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_bank` (`id`, `apply_id`, `customer_id`, `document_type`, `account_type`, `del_flag`) VALUES (910000000000001305, 910000000000000805, 910000000000004205, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_bank` (`id`, `apply_id`, `customer_id`, `document_type`, `account_type`, `del_flag`) VALUES (910000000000001306, 910000000000000806, 910000000000004206, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_bank` (`id`, `apply_id`, `customer_id`, `document_type`, `account_type`, `del_flag`) VALUES (910000000000001307, 910000000000000807, 910000000000004207, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_bank` (`id`, `apply_id`, `customer_id`, `document_type`, `account_type`, `del_flag`) VALUES (910000000000001308, 910000000000000808, 910000000000004208, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_bank` (`id`, `apply_id`, `customer_id`, `document_type`, `account_type`, `del_flag`) VALUES (910000000000001309, 910000000000000809, 910000000000004209, 'STANDARD', 'STANDARD', '0');

-- credit_customer_behavior (10 test rows)
INSERT INTO `credit_customer_behavior` (`id`, `apply_id`, `customer_id`, `document_type`, `behavior_type`, `consent_id`, `del_flag`) VALUES (910000000000001400, 910000000000000800, 910000000000004200, 'STANDARD', 'CONTACT_BOOK', 910000000000001700, '0');
INSERT INTO `credit_customer_behavior` (`id`, `apply_id`, `customer_id`, `document_type`, `behavior_type`, `consent_id`, `del_flag`) VALUES (910000000000001401, 910000000000000801, 910000000000004201, 'STANDARD', 'CONTACT_BOOK', 910000000000001701, '0');
INSERT INTO `credit_customer_behavior` (`id`, `apply_id`, `customer_id`, `document_type`, `behavior_type`, `consent_id`, `del_flag`) VALUES (910000000000001402, 910000000000000802, 910000000000004202, 'STANDARD', 'CONTACT_BOOK', 910000000000001702, '0');
INSERT INTO `credit_customer_behavior` (`id`, `apply_id`, `customer_id`, `document_type`, `behavior_type`, `consent_id`, `del_flag`) VALUES (910000000000001403, 910000000000000803, 910000000000004203, 'STANDARD', 'CONTACT_BOOK', 910000000000001703, '0');
INSERT INTO `credit_customer_behavior` (`id`, `apply_id`, `customer_id`, `document_type`, `behavior_type`, `consent_id`, `del_flag`) VALUES (910000000000001404, 910000000000000804, 910000000000004204, 'STANDARD', 'CONTACT_BOOK', 910000000000001704, '0');
INSERT INTO `credit_customer_behavior` (`id`, `apply_id`, `customer_id`, `document_type`, `behavior_type`, `consent_id`, `del_flag`) VALUES (910000000000001405, 910000000000000805, 910000000000004205, 'STANDARD', 'CONTACT_BOOK', 910000000000001705, '0');
INSERT INTO `credit_customer_behavior` (`id`, `apply_id`, `customer_id`, `document_type`, `behavior_type`, `consent_id`, `del_flag`) VALUES (910000000000001406, 910000000000000806, 910000000000004206, 'STANDARD', 'CONTACT_BOOK', 910000000000001706, '0');
INSERT INTO `credit_customer_behavior` (`id`, `apply_id`, `customer_id`, `document_type`, `behavior_type`, `consent_id`, `del_flag`) VALUES (910000000000001407, 910000000000000807, 910000000000004207, 'STANDARD', 'CONTACT_BOOK', 910000000000001707, '0');
INSERT INTO `credit_customer_behavior` (`id`, `apply_id`, `customer_id`, `document_type`, `behavior_type`, `consent_id`, `del_flag`) VALUES (910000000000001408, 910000000000000808, 910000000000004208, 'STANDARD', 'CONTACT_BOOK', 910000000000001708, '0');
INSERT INTO `credit_customer_behavior` (`id`, `apply_id`, `customer_id`, `document_type`, `behavior_type`, `consent_id`, `del_flag`) VALUES (910000000000001409, 910000000000000809, 910000000000004209, 'STANDARD', 'CONTACT_BOOK', 910000000000001709, '0');

-- credit_customer_behavior_item (10 test rows)
INSERT INTO `credit_customer_behavior_item` (`id`, `behavior_id`, `apply_id`, `customer_id`, `hash_type`, `del_flag`) VALUES (910000000000001500, 910000000000001400, 910000000000000800, 910000000000004200, 'PHONE', '0');
INSERT INTO `credit_customer_behavior_item` (`id`, `behavior_id`, `apply_id`, `customer_id`, `hash_type`, `del_flag`) VALUES (910000000000001501, 910000000000001401, 910000000000000801, 910000000000004201, 'PHONE', '0');
INSERT INTO `credit_customer_behavior_item` (`id`, `behavior_id`, `apply_id`, `customer_id`, `hash_type`, `del_flag`) VALUES (910000000000001502, 910000000000001402, 910000000000000802, 910000000000004202, 'PHONE', '0');
INSERT INTO `credit_customer_behavior_item` (`id`, `behavior_id`, `apply_id`, `customer_id`, `hash_type`, `del_flag`) VALUES (910000000000001503, 910000000000001403, 910000000000000803, 910000000000004203, 'PHONE', '0');
INSERT INTO `credit_customer_behavior_item` (`id`, `behavior_id`, `apply_id`, `customer_id`, `hash_type`, `del_flag`) VALUES (910000000000001504, 910000000000001404, 910000000000000804, 910000000000004204, 'PHONE', '0');
INSERT INTO `credit_customer_behavior_item` (`id`, `behavior_id`, `apply_id`, `customer_id`, `hash_type`, `del_flag`) VALUES (910000000000001505, 910000000000001405, 910000000000000805, 910000000000004205, 'PHONE', '0');
INSERT INTO `credit_customer_behavior_item` (`id`, `behavior_id`, `apply_id`, `customer_id`, `hash_type`, `del_flag`) VALUES (910000000000001506, 910000000000001406, 910000000000000806, 910000000000004206, 'PHONE', '0');
INSERT INTO `credit_customer_behavior_item` (`id`, `behavior_id`, `apply_id`, `customer_id`, `hash_type`, `del_flag`) VALUES (910000000000001507, 910000000000001407, 910000000000000807, 910000000000004207, 'PHONE', '0');
INSERT INTO `credit_customer_behavior_item` (`id`, `behavior_id`, `apply_id`, `customer_id`, `hash_type`, `del_flag`) VALUES (910000000000001508, 910000000000001408, 910000000000000808, 910000000000004208, 'PHONE', '0');
INSERT INTO `credit_customer_behavior_item` (`id`, `behavior_id`, `apply_id`, `customer_id`, `hash_type`, `del_flag`) VALUES (910000000000001509, 910000000000001409, 910000000000000809, 910000000000004209, 'PHONE', '0');

-- credit_customer_buro (10 test rows)
INSERT INTO `credit_customer_buro` (`id`, `apply_id`, `customer_id`, `document_type`, `del_flag`) VALUES (910000000000001600, 910000000000000800, 910000000000004200, 'STANDARD', '0');
INSERT INTO `credit_customer_buro` (`id`, `apply_id`, `customer_id`, `document_type`, `del_flag`) VALUES (910000000000001601, 910000000000000801, 910000000000004201, 'STANDARD', '0');
INSERT INTO `credit_customer_buro` (`id`, `apply_id`, `customer_id`, `document_type`, `del_flag`) VALUES (910000000000001602, 910000000000000802, 910000000000004202, 'STANDARD', '0');
INSERT INTO `credit_customer_buro` (`id`, `apply_id`, `customer_id`, `document_type`, `del_flag`) VALUES (910000000000001603, 910000000000000803, 910000000000004203, 'STANDARD', '0');
INSERT INTO `credit_customer_buro` (`id`, `apply_id`, `customer_id`, `document_type`, `del_flag`) VALUES (910000000000001604, 910000000000000804, 910000000000004204, 'STANDARD', '0');
INSERT INTO `credit_customer_buro` (`id`, `apply_id`, `customer_id`, `document_type`, `del_flag`) VALUES (910000000000001605, 910000000000000805, 910000000000004205, 'STANDARD', '0');
INSERT INTO `credit_customer_buro` (`id`, `apply_id`, `customer_id`, `document_type`, `del_flag`) VALUES (910000000000001606, 910000000000000806, 910000000000004206, 'STANDARD', '0');
INSERT INTO `credit_customer_buro` (`id`, `apply_id`, `customer_id`, `document_type`, `del_flag`) VALUES (910000000000001607, 910000000000000807, 910000000000004207, 'STANDARD', '0');
INSERT INTO `credit_customer_buro` (`id`, `apply_id`, `customer_id`, `document_type`, `del_flag`) VALUES (910000000000001608, 910000000000000808, 910000000000004208, 'STANDARD', '0');
INSERT INTO `credit_customer_buro` (`id`, `apply_id`, `customer_id`, `document_type`, `del_flag`) VALUES (910000000000001609, 910000000000000809, 910000000000004209, 'STANDARD', '0');

-- credit_customer_consent (10 test rows)
INSERT INTO `credit_customer_consent` (`id`, `apply_id`, `customer_id`, `document_type`, `consent_type`, `del_flag`) VALUES (910000000000001700, 910000000000000800, 910000000000004200, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_consent` (`id`, `apply_id`, `customer_id`, `document_type`, `consent_type`, `del_flag`) VALUES (910000000000001701, 910000000000000801, 910000000000004201, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_consent` (`id`, `apply_id`, `customer_id`, `document_type`, `consent_type`, `del_flag`) VALUES (910000000000001702, 910000000000000802, 910000000000004202, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_consent` (`id`, `apply_id`, `customer_id`, `document_type`, `consent_type`, `del_flag`) VALUES (910000000000001703, 910000000000000803, 910000000000004203, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_consent` (`id`, `apply_id`, `customer_id`, `document_type`, `consent_type`, `del_flag`) VALUES (910000000000001704, 910000000000000804, 910000000000004204, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_consent` (`id`, `apply_id`, `customer_id`, `document_type`, `consent_type`, `del_flag`) VALUES (910000000000001705, 910000000000000805, 910000000000004205, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_consent` (`id`, `apply_id`, `customer_id`, `document_type`, `consent_type`, `del_flag`) VALUES (910000000000001706, 910000000000000806, 910000000000004206, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_consent` (`id`, `apply_id`, `customer_id`, `document_type`, `consent_type`, `del_flag`) VALUES (910000000000001707, 910000000000000807, 910000000000004207, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_consent` (`id`, `apply_id`, `customer_id`, `document_type`, `consent_type`, `del_flag`) VALUES (910000000000001708, 910000000000000808, 910000000000004208, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_consent` (`id`, `apply_id`, `customer_id`, `document_type`, `consent_type`, `del_flag`) VALUES (910000000000001709, 910000000000000809, 910000000000004209, 'STANDARD', 'STANDARD', '0');

-- credit_customer_contact (10 test rows)
INSERT INTO `credit_customer_contact` (`id`, `apply_id`, `customer_id`, `document_type`, `informed_flag`, `existing_customer_flag`, `del_flag`) VALUES (910000000000001800, 910000000000000800, 910000000000004200, 'STANDARD', '0', '0', '0');
INSERT INTO `credit_customer_contact` (`id`, `apply_id`, `customer_id`, `document_type`, `informed_flag`, `existing_customer_flag`, `del_flag`) VALUES (910000000000001801, 910000000000000801, 910000000000004201, 'STANDARD', '0', '0', '0');
INSERT INTO `credit_customer_contact` (`id`, `apply_id`, `customer_id`, `document_type`, `informed_flag`, `existing_customer_flag`, `del_flag`) VALUES (910000000000001802, 910000000000000802, 910000000000004202, 'STANDARD', '0', '0', '0');
INSERT INTO `credit_customer_contact` (`id`, `apply_id`, `customer_id`, `document_type`, `informed_flag`, `existing_customer_flag`, `del_flag`) VALUES (910000000000001803, 910000000000000803, 910000000000004203, 'STANDARD', '0', '0', '0');
INSERT INTO `credit_customer_contact` (`id`, `apply_id`, `customer_id`, `document_type`, `informed_flag`, `existing_customer_flag`, `del_flag`) VALUES (910000000000001804, 910000000000000804, 910000000000004204, 'STANDARD', '0', '0', '0');
INSERT INTO `credit_customer_contact` (`id`, `apply_id`, `customer_id`, `document_type`, `informed_flag`, `existing_customer_flag`, `del_flag`) VALUES (910000000000001805, 910000000000000805, 910000000000004205, 'STANDARD', '0', '0', '0');
INSERT INTO `credit_customer_contact` (`id`, `apply_id`, `customer_id`, `document_type`, `informed_flag`, `existing_customer_flag`, `del_flag`) VALUES (910000000000001806, 910000000000000806, 910000000000004206, 'STANDARD', '0', '0', '0');
INSERT INTO `credit_customer_contact` (`id`, `apply_id`, `customer_id`, `document_type`, `informed_flag`, `existing_customer_flag`, `del_flag`) VALUES (910000000000001807, 910000000000000807, 910000000000004207, 'STANDARD', '0', '0', '0');
INSERT INTO `credit_customer_contact` (`id`, `apply_id`, `customer_id`, `document_type`, `informed_flag`, `existing_customer_flag`, `del_flag`) VALUES (910000000000001808, 910000000000000808, 910000000000004208, 'STANDARD', '0', '0', '0');
INSERT INTO `credit_customer_contact` (`id`, `apply_id`, `customer_id`, `document_type`, `informed_flag`, `existing_customer_flag`, `del_flag`) VALUES (910000000000001809, 910000000000000809, 910000000000004209, 'STANDARD', '0', '0', '0');

-- credit_customer_device (10 test rows)
INSERT INTO `credit_customer_device` (`id`, `apply_id`, `customer_id`, `document_type`, `network_type`, `del_flag`) VALUES (910000000000001900, 910000000000000800, 910000000000004200, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_device` (`id`, `apply_id`, `customer_id`, `document_type`, `network_type`, `del_flag`) VALUES (910000000000001901, 910000000000000801, 910000000000004201, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_device` (`id`, `apply_id`, `customer_id`, `document_type`, `network_type`, `del_flag`) VALUES (910000000000001902, 910000000000000802, 910000000000004202, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_device` (`id`, `apply_id`, `customer_id`, `document_type`, `network_type`, `del_flag`) VALUES (910000000000001903, 910000000000000803, 910000000000004203, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_device` (`id`, `apply_id`, `customer_id`, `document_type`, `network_type`, `del_flag`) VALUES (910000000000001904, 910000000000000804, 910000000000004204, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_device` (`id`, `apply_id`, `customer_id`, `document_type`, `network_type`, `del_flag`) VALUES (910000000000001905, 910000000000000805, 910000000000004205, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_device` (`id`, `apply_id`, `customer_id`, `document_type`, `network_type`, `del_flag`) VALUES (910000000000001906, 910000000000000806, 910000000000004206, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_device` (`id`, `apply_id`, `customer_id`, `document_type`, `network_type`, `del_flag`) VALUES (910000000000001907, 910000000000000807, 910000000000004207, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_device` (`id`, `apply_id`, `customer_id`, `document_type`, `network_type`, `del_flag`) VALUES (910000000000001908, 910000000000000808, 910000000000004208, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_device` (`id`, `apply_id`, `customer_id`, `document_type`, `network_type`, `del_flag`) VALUES (910000000000001909, 910000000000000809, 910000000000004209, 'STANDARD', 'STANDARD', '0');

-- credit_customer_document (10 test rows)
INSERT INTO `credit_customer_document` (`id`, `apply_id`, `customer_id`, `document_type`, `doc_type`, `del_flag`) VALUES (910000000000002000, 910000000000000800, 910000000000004200, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO `credit_customer_document` (`id`, `apply_id`, `customer_id`, `document_type`, `doc_type`, `del_flag`) VALUES (910000000000002001, 910000000000000801, 910000000000004201, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO `credit_customer_document` (`id`, `apply_id`, `customer_id`, `document_type`, `doc_type`, `del_flag`) VALUES (910000000000002002, 910000000000000802, 910000000000004202, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO `credit_customer_document` (`id`, `apply_id`, `customer_id`, `document_type`, `doc_type`, `del_flag`) VALUES (910000000000002003, 910000000000000803, 910000000000004203, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO `credit_customer_document` (`id`, `apply_id`, `customer_id`, `document_type`, `doc_type`, `del_flag`) VALUES (910000000000002004, 910000000000000804, 910000000000004204, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO `credit_customer_document` (`id`, `apply_id`, `customer_id`, `document_type`, `doc_type`, `del_flag`) VALUES (910000000000002005, 910000000000000805, 910000000000004205, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO `credit_customer_document` (`id`, `apply_id`, `customer_id`, `document_type`, `doc_type`, `del_flag`) VALUES (910000000000002006, 910000000000000806, 910000000000004206, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO `credit_customer_document` (`id`, `apply_id`, `customer_id`, `document_type`, `doc_type`, `del_flag`) VALUES (910000000000002007, 910000000000000807, 910000000000004207, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO `credit_customer_document` (`id`, `apply_id`, `customer_id`, `document_type`, `doc_type`, `del_flag`) VALUES (910000000000002008, 910000000000000808, 910000000000004208, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO `credit_customer_document` (`id`, `apply_id`, `customer_id`, `document_type`, `doc_type`, `del_flag`) VALUES (910000000000002009, 910000000000000809, 910000000000004209, 'STANDARD', 'INE_FRONT', '0');

-- credit_customer_employment (10 test rows)
INSERT INTO `credit_customer_employment` (`id`, `apply_id`, `customer_id`, `document_type`, `employment_type`, `income_proof_type`, `del_flag`) VALUES (910000000000002100, 910000000000000800, 910000000000004200, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_employment` (`id`, `apply_id`, `customer_id`, `document_type`, `employment_type`, `income_proof_type`, `del_flag`) VALUES (910000000000002101, 910000000000000801, 910000000000004201, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_employment` (`id`, `apply_id`, `customer_id`, `document_type`, `employment_type`, `income_proof_type`, `del_flag`) VALUES (910000000000002102, 910000000000000802, 910000000000004202, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_employment` (`id`, `apply_id`, `customer_id`, `document_type`, `employment_type`, `income_proof_type`, `del_flag`) VALUES (910000000000002103, 910000000000000803, 910000000000004203, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_employment` (`id`, `apply_id`, `customer_id`, `document_type`, `employment_type`, `income_proof_type`, `del_flag`) VALUES (910000000000002104, 910000000000000804, 910000000000004204, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_employment` (`id`, `apply_id`, `customer_id`, `document_type`, `employment_type`, `income_proof_type`, `del_flag`) VALUES (910000000000002105, 910000000000000805, 910000000000004205, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_employment` (`id`, `apply_id`, `customer_id`, `document_type`, `employment_type`, `income_proof_type`, `del_flag`) VALUES (910000000000002106, 910000000000000806, 910000000000004206, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_employment` (`id`, `apply_id`, `customer_id`, `document_type`, `employment_type`, `income_proof_type`, `del_flag`) VALUES (910000000000002107, 910000000000000807, 910000000000004207, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_employment` (`id`, `apply_id`, `customer_id`, `document_type`, `employment_type`, `income_proof_type`, `del_flag`) VALUES (910000000000002108, 910000000000000808, 910000000000004208, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_employment` (`id`, `apply_id`, `customer_id`, `document_type`, `employment_type`, `income_proof_type`, `del_flag`) VALUES (910000000000002109, 910000000000000809, 910000000000004209, 'STANDARD', 'STANDARD', 'STANDARD', '0');

-- credit_customer_finance (10 test rows)
INSERT INTO `credit_customer_finance` (`id`, `apply_id`, `customer_id`, `document_type`, `finance_type`, `proof_type`, `del_flag`) VALUES (910000000000002200, 910000000000000800, 910000000000004200, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO `credit_customer_finance` (`id`, `apply_id`, `customer_id`, `document_type`, `finance_type`, `proof_type`, `del_flag`) VALUES (910000000000002201, 910000000000000801, 910000000000004201, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO `credit_customer_finance` (`id`, `apply_id`, `customer_id`, `document_type`, `finance_type`, `proof_type`, `del_flag`) VALUES (910000000000002202, 910000000000000802, 910000000000004202, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO `credit_customer_finance` (`id`, `apply_id`, `customer_id`, `document_type`, `finance_type`, `proof_type`, `del_flag`) VALUES (910000000000002203, 910000000000000803, 910000000000004203, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO `credit_customer_finance` (`id`, `apply_id`, `customer_id`, `document_type`, `finance_type`, `proof_type`, `del_flag`) VALUES (910000000000002204, 910000000000000804, 910000000000004204, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO `credit_customer_finance` (`id`, `apply_id`, `customer_id`, `document_type`, `finance_type`, `proof_type`, `del_flag`) VALUES (910000000000002205, 910000000000000805, 910000000000004205, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO `credit_customer_finance` (`id`, `apply_id`, `customer_id`, `document_type`, `finance_type`, `proof_type`, `del_flag`) VALUES (910000000000002206, 910000000000000806, 910000000000004206, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO `credit_customer_finance` (`id`, `apply_id`, `customer_id`, `document_type`, `finance_type`, `proof_type`, `del_flag`) VALUES (910000000000002207, 910000000000000807, 910000000000004207, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO `credit_customer_finance` (`id`, `apply_id`, `customer_id`, `document_type`, `finance_type`, `proof_type`, `del_flag`) VALUES (910000000000002208, 910000000000000808, 910000000000004208, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO `credit_customer_finance` (`id`, `apply_id`, `customer_id`, `document_type`, `finance_type`, `proof_type`, `del_flag`) VALUES (910000000000002209, 910000000000000809, 910000000000004209, 'STANDARD', 'INCOME', 'STANDARD', '0');

-- credit_customer_guarantor (10 test rows)
INSERT INTO `credit_customer_guarantor` (`id`, `apply_id`, `customer_id`, `document_type`, `guarantor_customer_id`, `guarantor_document_type`, `consent_status`, `consent_id`, `del_flag`) VALUES (910000000000002300, 910000000000000800, 910000000000004200, 'STANDARD', 910000000000004200, 'STANDARD', 'AUTHORIZED', 910000000000001700, '0');
INSERT INTO `credit_customer_guarantor` (`id`, `apply_id`, `customer_id`, `document_type`, `guarantor_customer_id`, `guarantor_document_type`, `consent_status`, `consent_id`, `del_flag`) VALUES (910000000000002301, 910000000000000801, 910000000000004201, 'STANDARD', 910000000000004201, 'STANDARD', 'AUTHORIZED', 910000000000001701, '0');
INSERT INTO `credit_customer_guarantor` (`id`, `apply_id`, `customer_id`, `document_type`, `guarantor_customer_id`, `guarantor_document_type`, `consent_status`, `consent_id`, `del_flag`) VALUES (910000000000002302, 910000000000000802, 910000000000004202, 'STANDARD', 910000000000004202, 'STANDARD', 'AUTHORIZED', 910000000000001702, '0');
INSERT INTO `credit_customer_guarantor` (`id`, `apply_id`, `customer_id`, `document_type`, `guarantor_customer_id`, `guarantor_document_type`, `consent_status`, `consent_id`, `del_flag`) VALUES (910000000000002303, 910000000000000803, 910000000000004203, 'STANDARD', 910000000000004203, 'STANDARD', 'AUTHORIZED', 910000000000001703, '0');
INSERT INTO `credit_customer_guarantor` (`id`, `apply_id`, `customer_id`, `document_type`, `guarantor_customer_id`, `guarantor_document_type`, `consent_status`, `consent_id`, `del_flag`) VALUES (910000000000002304, 910000000000000804, 910000000000004204, 'STANDARD', 910000000000004204, 'STANDARD', 'AUTHORIZED', 910000000000001704, '0');
INSERT INTO `credit_customer_guarantor` (`id`, `apply_id`, `customer_id`, `document_type`, `guarantor_customer_id`, `guarantor_document_type`, `consent_status`, `consent_id`, `del_flag`) VALUES (910000000000002305, 910000000000000805, 910000000000004205, 'STANDARD', 910000000000004205, 'STANDARD', 'AUTHORIZED', 910000000000001705, '0');
INSERT INTO `credit_customer_guarantor` (`id`, `apply_id`, `customer_id`, `document_type`, `guarantor_customer_id`, `guarantor_document_type`, `consent_status`, `consent_id`, `del_flag`) VALUES (910000000000002306, 910000000000000806, 910000000000004206, 'STANDARD', 910000000000004206, 'STANDARD', 'AUTHORIZED', 910000000000001706, '0');
INSERT INTO `credit_customer_guarantor` (`id`, `apply_id`, `customer_id`, `document_type`, `guarantor_customer_id`, `guarantor_document_type`, `consent_status`, `consent_id`, `del_flag`) VALUES (910000000000002307, 910000000000000807, 910000000000004207, 'STANDARD', 910000000000004207, 'STANDARD', 'AUTHORIZED', 910000000000001707, '0');
INSERT INTO `credit_customer_guarantor` (`id`, `apply_id`, `customer_id`, `document_type`, `guarantor_customer_id`, `guarantor_document_type`, `consent_status`, `consent_id`, `del_flag`) VALUES (910000000000002308, 910000000000000808, 910000000000004208, 'STANDARD', 910000000000004208, 'STANDARD', 'AUTHORIZED', 910000000000001708, '0');
INSERT INTO `credit_customer_guarantor` (`id`, `apply_id`, `customer_id`, `document_type`, `guarantor_customer_id`, `guarantor_document_type`, `consent_status`, `consent_id`, `del_flag`) VALUES (910000000000002309, 910000000000000809, 910000000000004209, 'STANDARD', 910000000000004209, 'STANDARD', 'AUTHORIZED', 910000000000001709, '0');

-- credit_customer_verification (10 test rows)
INSERT INTO `credit_customer_verification` (`id`, `apply_id`, `customer_id`, `document_type`, `check_type`, `del_flag`) VALUES (910000000000002400, 910000000000000800, 910000000000004200, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_verification` (`id`, `apply_id`, `customer_id`, `document_type`, `check_type`, `del_flag`) VALUES (910000000000002401, 910000000000000801, 910000000000004201, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_verification` (`id`, `apply_id`, `customer_id`, `document_type`, `check_type`, `del_flag`) VALUES (910000000000002402, 910000000000000802, 910000000000004202, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_verification` (`id`, `apply_id`, `customer_id`, `document_type`, `check_type`, `del_flag`) VALUES (910000000000002403, 910000000000000803, 910000000000004203, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_verification` (`id`, `apply_id`, `customer_id`, `document_type`, `check_type`, `del_flag`) VALUES (910000000000002404, 910000000000000804, 910000000000004204, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_verification` (`id`, `apply_id`, `customer_id`, `document_type`, `check_type`, `del_flag`) VALUES (910000000000002405, 910000000000000805, 910000000000004205, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_verification` (`id`, `apply_id`, `customer_id`, `document_type`, `check_type`, `del_flag`) VALUES (910000000000002406, 910000000000000806, 910000000000004206, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_verification` (`id`, `apply_id`, `customer_id`, `document_type`, `check_type`, `del_flag`) VALUES (910000000000002407, 910000000000000807, 910000000000004207, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_verification` (`id`, `apply_id`, `customer_id`, `document_type`, `check_type`, `del_flag`) VALUES (910000000000002408, 910000000000000808, 910000000000004208, 'STANDARD', 'STANDARD', '0');
INSERT INTO `credit_customer_verification` (`id`, `apply_id`, `customer_id`, `document_type`, `check_type`, `del_flag`) VALUES (910000000000002409, 910000000000000809, 910000000000004209, 'STANDARD', 'STANDARD', '0');

-- credit_identity_callback_event (10 test rows)
INSERT INTO `credit_identity_callback_event` (`event_pk`, `provider`, `event_kind`, `event_key_hash`, `event_type`, `apply_id`, `customer_id`, `status`, `payload_hash`, `received_time`) VALUES (910000000000002500, 'TEST_PROVIDER_1', 'TEST_EVENT_KIND_1', 'd8ec2a1dc0743b93ba41006c7b9da9a4808bdfb28c0f0c93110376bdac19a236', 'STANDARD', 910000000000000800, 910000000000004200, 'RECEIVED', '0535e32d7b3b7c77e7b25a38d2b4f184f818a3e86912d603c70216342bdb5dcf', '2026-01-01 00:00:00');
INSERT INTO `credit_identity_callback_event` (`event_pk`, `provider`, `event_kind`, `event_key_hash`, `event_type`, `apply_id`, `customer_id`, `status`, `payload_hash`, `received_time`) VALUES (910000000000002501, 'TEST_PROVIDER_2', 'TEST_EVENT_KIND_2', '7e58461c4821b2e489677a87f91a6619226238b7aa341eb9bce8979f684c927f', 'STANDARD', 910000000000000801, 910000000000004201, 'RECEIVED', 'e437dbf2d0727e4c79115f0435445d375b751a5047f563626e7cd956177e5a32', '2026-01-01 00:00:01');
INSERT INTO `credit_identity_callback_event` (`event_pk`, `provider`, `event_kind`, `event_key_hash`, `event_type`, `apply_id`, `customer_id`, `status`, `payload_hash`, `received_time`) VALUES (910000000000002502, 'TEST_PROVIDER_3', 'TEST_EVENT_KIND_3', '4a2d14951b50a70aef28a78228a143daef7101141181d74dabe292eb34c4f8ab', 'STANDARD', 910000000000000802, 910000000000004202, 'RECEIVED', '616b50f5a4e7e386e6918fe24bd11d783a62c194c1fcc9cace69402a1ce8e014', '2026-01-01 00:00:02');
INSERT INTO `credit_identity_callback_event` (`event_pk`, `provider`, `event_kind`, `event_key_hash`, `event_type`, `apply_id`, `customer_id`, `status`, `payload_hash`, `received_time`) VALUES (910000000000002503, 'TEST_PROVIDER_4', 'TEST_EVENT_KIND_4', 'aa6a5234ace196f43516ac8fa5af86e9e098042a1cde1e978a1d4f7c72e8addc', 'STANDARD', 910000000000000803, 910000000000004203, 'RECEIVED', 'abcbc8ce7b6af4b0f56ce55a91407939f3246f6649861db230648a0383ba3647', '2026-01-01 00:00:03');
INSERT INTO `credit_identity_callback_event` (`event_pk`, `provider`, `event_kind`, `event_key_hash`, `event_type`, `apply_id`, `customer_id`, `status`, `payload_hash`, `received_time`) VALUES (910000000000002504, 'TEST_PROVIDER_5', 'TEST_EVENT_KIND_5', 'cc65262e1fd412f9df7aeec65402275529d1dc81b7390a7efc4062e57f3da84a', 'STANDARD', 910000000000000804, 910000000000004204, 'RECEIVED', 'f227c96f0a1f70fc1a1c970aace4af8b097989bf2522f6d82d7884db3c55aa32', '2026-01-01 00:00:04');
INSERT INTO `credit_identity_callback_event` (`event_pk`, `provider`, `event_kind`, `event_key_hash`, `event_type`, `apply_id`, `customer_id`, `status`, `payload_hash`, `received_time`) VALUES (910000000000002505, 'TEST_PROVIDER_6', 'TEST_EVENT_KIND_6', 'ea9a43dee63883a1d1d7ddb5f5d19a4af5a12aa8c8014bb301210aa1a5dd59dc', 'STANDARD', 910000000000000805, 910000000000004205, 'RECEIVED', 'c47a712ffae88c35d23df9c2f2c16b01709aa3b588959180cb355f806f4344cc', '2026-01-01 00:00:05');
INSERT INTO `credit_identity_callback_event` (`event_pk`, `provider`, `event_kind`, `event_key_hash`, `event_type`, `apply_id`, `customer_id`, `status`, `payload_hash`, `received_time`) VALUES (910000000000002506, 'TEST_PROVIDER_7', 'TEST_EVENT_KIND_7', '330b562019467a8b1d4d584ca0246910050cdbc1b7b108bd055e5c3552dd53d2', 'STANDARD', 910000000000000806, 910000000000004206, 'RECEIVED', '591c146b8ef4af95fc44f543148e8ef13ec60c9b8967bf59712291da165ea6ab', '2026-01-01 00:00:06');
INSERT INTO `credit_identity_callback_event` (`event_pk`, `provider`, `event_kind`, `event_key_hash`, `event_type`, `apply_id`, `customer_id`, `status`, `payload_hash`, `received_time`) VALUES (910000000000002507, 'TEST_PROVIDER_8', 'TEST_EVENT_KIND_8', '82bdb0c66db4c4470f11a08d1172fd067021b20c4e7a4b22cfc5f839ab749754', 'STANDARD', 910000000000000807, 910000000000004207, 'RECEIVED', '7198f3d280e55b61fc047f1a076328d0db1cb21ba2f5f91779337d5b7a17c527', '2026-01-01 00:00:07');
INSERT INTO `credit_identity_callback_event` (`event_pk`, `provider`, `event_kind`, `event_key_hash`, `event_type`, `apply_id`, `customer_id`, `status`, `payload_hash`, `received_time`) VALUES (910000000000002508, 'TEST_PROVIDER_9', 'TEST_EVENT_KIND_9', 'fc11d0a3a5b0d1500d3ef94307fd436cf2988cab340faf177f712bc3b888768d', 'STANDARD', 910000000000000808, 910000000000004208, 'RECEIVED', 'dfc9b748d3eb5a661bbeff361224ced98bd9ba089ae84797a9d8385ef74645d0', '2026-01-01 00:00:08');
INSERT INTO `credit_identity_callback_event` (`event_pk`, `provider`, `event_kind`, `event_key_hash`, `event_type`, `apply_id`, `customer_id`, `status`, `payload_hash`, `received_time`) VALUES (910000000000002509, 'TEST_PROVIDER_10', 'TEST_EVENT_KIND_10', '30548de1f77b7517391571da0fd21b4f0fca78392ebcd0c76a529e48fe2e7d7c', 'STANDARD', 910000000000000809, 910000000000004209, 'RECEIVED', '58b485c193b2e6e56795320106e9e685e0527079b5e3b9e9de2e38b9c4301efa', '2026-01-01 00:00:09');

-- credit_identity_verification (10 test rows)
INSERT INTO `credit_identity_verification` (`verification_id`, `verification_request_id`, `apply_id`, `credit_apply_no`, `mall_order_no`, `customer_id`, `verification_type`, `request_hash`, `provider`, `status`, `required_flag`, `valid_flag`, `active_key`, `document_hash`, `manual_review_status`, `evidence_retain_until`) VALUES (910000000000002600, 'TEST_VERIFICATION_REQUEST_ID_1', 910000000000000800, 'TEST_CREDIT_APPLY_NO_1', 'TEST_MALL_ORDER_NO_1', 910000000000004200, 'OCR', 'b1232d40c18c71a635f7aac22593c22a02dd25d65a5df6d08189ab395b2b5534', 'TEST_PROVIDER_1', 'PROCESSING', 1, 'Y', 'TEST_ACTIVE_KEY_1', '959c133ee74839b3ea081182f9514ee81fce7e945251d4a3ff95396f57263c53', 'PENDING', '2026-01-08 00:00:00');
INSERT INTO `credit_identity_verification` (`verification_id`, `verification_request_id`, `apply_id`, `credit_apply_no`, `mall_order_no`, `customer_id`, `verification_type`, `request_hash`, `provider`, `status`, `required_flag`, `valid_flag`, `active_key`, `document_hash`, `manual_review_status`, `evidence_retain_until`) VALUES (910000000000002601, 'TEST_VERIFICATION_REQUEST_ID_2', 910000000000000801, 'TEST_CREDIT_APPLY_NO_2', 'TEST_MALL_ORDER_NO_2', 910000000000004201, 'OCR', '29880d7b1030a7892cdebdfc641ca3e17fef65854e3b941a4fe0339003e6a5b8', 'TEST_PROVIDER_2', 'PROCESSING', 1, 'Y', 'TEST_ACTIVE_KEY_2', '26c68f08ba0d1b42bb868cc39ec50d4f081ad40f7ece7d0986ac5452202b85f5', 'PENDING', '2026-01-08 00:00:01');
INSERT INTO `credit_identity_verification` (`verification_id`, `verification_request_id`, `apply_id`, `credit_apply_no`, `mall_order_no`, `customer_id`, `verification_type`, `request_hash`, `provider`, `status`, `required_flag`, `valid_flag`, `active_key`, `document_hash`, `manual_review_status`, `evidence_retain_until`) VALUES (910000000000002602, 'TEST_VERIFICATION_REQUEST_ID_3', 910000000000000802, 'TEST_CREDIT_APPLY_NO_3', 'TEST_MALL_ORDER_NO_3', 910000000000004202, 'OCR', '06edc518a52b646640cb1c7655884e9a8a76b35e406cedda96910a44a1a75b70', 'TEST_PROVIDER_3', 'PROCESSING', 1, 'Y', 'TEST_ACTIVE_KEY_3', '8147ebf2a727b8f9a2e1af559a3c8e089d089966be12c56a5c881bb7440758f0', 'PENDING', '2026-01-08 00:00:02');
INSERT INTO `credit_identity_verification` (`verification_id`, `verification_request_id`, `apply_id`, `credit_apply_no`, `mall_order_no`, `customer_id`, `verification_type`, `request_hash`, `provider`, `status`, `required_flag`, `valid_flag`, `active_key`, `document_hash`, `manual_review_status`, `evidence_retain_until`) VALUES (910000000000002603, 'TEST_VERIFICATION_REQUEST_ID_4', 910000000000000803, 'TEST_CREDIT_APPLY_NO_4', 'TEST_MALL_ORDER_NO_4', 910000000000004203, 'OCR', 'b1ac6469aa1a8bdae66c543b7d8bcc6b95d568c5653c89cdd5a4f4b1dcd50494', 'TEST_PROVIDER_4', 'PROCESSING', 1, 'Y', 'TEST_ACTIVE_KEY_4', 'd810b6e06c3e26ece630ce27b4155312427f0379ccb182e675094c6c34ffafaf', 'PENDING', '2026-01-08 00:00:03');
INSERT INTO `credit_identity_verification` (`verification_id`, `verification_request_id`, `apply_id`, `credit_apply_no`, `mall_order_no`, `customer_id`, `verification_type`, `request_hash`, `provider`, `status`, `required_flag`, `valid_flag`, `active_key`, `document_hash`, `manual_review_status`, `evidence_retain_until`) VALUES (910000000000002604, 'TEST_VERIFICATION_REQUEST_ID_5', 910000000000000804, 'TEST_CREDIT_APPLY_NO_5', 'TEST_MALL_ORDER_NO_5', 910000000000004204, 'OCR', '3c7f499a76a7b929a0e10d3312767d1fff16142d42ed6cc0929032b318a04da7', 'TEST_PROVIDER_5', 'PROCESSING', 1, 'Y', 'TEST_ACTIVE_KEY_5', 'e58cc8c7859fc1d9eb3bab62a517c17cd41dc6737fde9241eaf0ccfa9fc8d6d6', 'PENDING', '2026-01-08 00:00:04');
INSERT INTO `credit_identity_verification` (`verification_id`, `verification_request_id`, `apply_id`, `credit_apply_no`, `mall_order_no`, `customer_id`, `verification_type`, `request_hash`, `provider`, `status`, `required_flag`, `valid_flag`, `active_key`, `document_hash`, `manual_review_status`, `evidence_retain_until`) VALUES (910000000000002605, 'TEST_VERIFICATION_REQUEST_ID_6', 910000000000000805, 'TEST_CREDIT_APPLY_NO_6', 'TEST_MALL_ORDER_NO_6', 910000000000004205, 'OCR', 'c58dadef1b1c93fd760cc6a2c06c376b57b6cd60577164df6cc3ca81fc9b55a2', 'TEST_PROVIDER_6', 'PROCESSING', 1, 'Y', 'TEST_ACTIVE_KEY_6', '500748bc7dbe7a15459630548821c275314a8517fd51f910ac2217b775334712', 'PENDING', '2026-01-08 00:00:05');
INSERT INTO `credit_identity_verification` (`verification_id`, `verification_request_id`, `apply_id`, `credit_apply_no`, `mall_order_no`, `customer_id`, `verification_type`, `request_hash`, `provider`, `status`, `required_flag`, `valid_flag`, `active_key`, `document_hash`, `manual_review_status`, `evidence_retain_until`) VALUES (910000000000002606, 'TEST_VERIFICATION_REQUEST_ID_7', 910000000000000806, 'TEST_CREDIT_APPLY_NO_7', 'TEST_MALL_ORDER_NO_7', 910000000000004206, 'OCR', '2f26b2443e1129ec799037b6527ad276990f7a5e441ab8cc1aea73ac88eb55f2', 'TEST_PROVIDER_7', 'PROCESSING', 1, 'Y', 'TEST_ACTIVE_KEY_7', '2025cb63feb42b76b063c6953ebfa43ea5378c0ddc6f0ce4dffa46d232fc284c', 'PENDING', '2026-01-08 00:00:06');
INSERT INTO `credit_identity_verification` (`verification_id`, `verification_request_id`, `apply_id`, `credit_apply_no`, `mall_order_no`, `customer_id`, `verification_type`, `request_hash`, `provider`, `status`, `required_flag`, `valid_flag`, `active_key`, `document_hash`, `manual_review_status`, `evidence_retain_until`) VALUES (910000000000002607, 'TEST_VERIFICATION_REQUEST_ID_8', 910000000000000807, 'TEST_CREDIT_APPLY_NO_8', 'TEST_MALL_ORDER_NO_8', 910000000000004207, 'OCR', '7131819b4c179afd9723b87aa7ebdc0beec4061446eb33f08842dbdbaad6b067', 'TEST_PROVIDER_8', 'PROCESSING', 1, 'Y', 'TEST_ACTIVE_KEY_8', '8b6a8496a866ed0b31ee322ff404d365f437a2ee4dc02a3600e74063de1d65db', 'PENDING', '2026-01-08 00:00:07');
INSERT INTO `credit_identity_verification` (`verification_id`, `verification_request_id`, `apply_id`, `credit_apply_no`, `mall_order_no`, `customer_id`, `verification_type`, `request_hash`, `provider`, `status`, `required_flag`, `valid_flag`, `active_key`, `document_hash`, `manual_review_status`, `evidence_retain_until`) VALUES (910000000000002608, 'TEST_VERIFICATION_REQUEST_ID_9', 910000000000000808, 'TEST_CREDIT_APPLY_NO_9', 'TEST_MALL_ORDER_NO_9', 910000000000004208, 'OCR', '288c65a0ae307c818b21209b16f7820d436df6ecb5b7ef2d447bc8f9cb71181f', 'TEST_PROVIDER_9', 'PROCESSING', 1, 'Y', 'TEST_ACTIVE_KEY_9', '5b9f838da1adc3127c2c642cbab6d921915c09de48678682c311a61f7e7f7c6d', 'PENDING', '2026-01-08 00:00:08');
INSERT INTO `credit_identity_verification` (`verification_id`, `verification_request_id`, `apply_id`, `credit_apply_no`, `mall_order_no`, `customer_id`, `verification_type`, `request_hash`, `provider`, `status`, `required_flag`, `valid_flag`, `active_key`, `document_hash`, `manual_review_status`, `evidence_retain_until`) VALUES (910000000000002609, 'TEST_VERIFICATION_REQUEST_ID_10', 910000000000000809, 'TEST_CREDIT_APPLY_NO_10', 'TEST_MALL_ORDER_NO_10', 910000000000004209, 'OCR', 'cce52cb48aab0674f7105bf5b31669d982f0f53a03895e824c0c3e20121cb4e7', 'TEST_PROVIDER_10', 'PROCESSING', 1, 'Y', 'TEST_ACTIVE_KEY_10', '2824056b3841c7d8ca31e8bc7b0f11df2e308c7c2a959180755b332b300b9f73', 'PENDING', '2026-01-08 00:00:09');

-- credit_identity_verification_result (10 test rows)
INSERT INTO `credit_identity_verification_result` (`result_id`, `verification_request_id`, `apply_id`, `observation_type`, `status`) VALUES (910000000000002700, 'TEST_VERIFICATION_REQUEST_ID_1', 910000000000000800, 'PROVIDER_START', 'PASS');
INSERT INTO `credit_identity_verification_result` (`result_id`, `verification_request_id`, `apply_id`, `observation_type`, `status`) VALUES (910000000000002701, 'TEST_VERIFICATION_REQUEST_ID_2', 910000000000000801, 'PROVIDER_START', 'PASS');
INSERT INTO `credit_identity_verification_result` (`result_id`, `verification_request_id`, `apply_id`, `observation_type`, `status`) VALUES (910000000000002702, 'TEST_VERIFICATION_REQUEST_ID_3', 910000000000000802, 'PROVIDER_START', 'PASS');
INSERT INTO `credit_identity_verification_result` (`result_id`, `verification_request_id`, `apply_id`, `observation_type`, `status`) VALUES (910000000000002703, 'TEST_VERIFICATION_REQUEST_ID_4', 910000000000000803, 'PROVIDER_START', 'PASS');
INSERT INTO `credit_identity_verification_result` (`result_id`, `verification_request_id`, `apply_id`, `observation_type`, `status`) VALUES (910000000000002704, 'TEST_VERIFICATION_REQUEST_ID_5', 910000000000000804, 'PROVIDER_START', 'PASS');
INSERT INTO `credit_identity_verification_result` (`result_id`, `verification_request_id`, `apply_id`, `observation_type`, `status`) VALUES (910000000000002705, 'TEST_VERIFICATION_REQUEST_ID_6', 910000000000000805, 'PROVIDER_START', 'PASS');
INSERT INTO `credit_identity_verification_result` (`result_id`, `verification_request_id`, `apply_id`, `observation_type`, `status`) VALUES (910000000000002706, 'TEST_VERIFICATION_REQUEST_ID_7', 910000000000000806, 'PROVIDER_START', 'PASS');
INSERT INTO `credit_identity_verification_result` (`result_id`, `verification_request_id`, `apply_id`, `observation_type`, `status`) VALUES (910000000000002707, 'TEST_VERIFICATION_REQUEST_ID_8', 910000000000000807, 'PROVIDER_START', 'PASS');
INSERT INTO `credit_identity_verification_result` (`result_id`, `verification_request_id`, `apply_id`, `observation_type`, `status`) VALUES (910000000000002708, 'TEST_VERIFICATION_REQUEST_ID_9', 910000000000000808, 'PROVIDER_START', 'PASS');
INSERT INTO `credit_identity_verification_result` (`result_id`, `verification_request_id`, `apply_id`, `observation_type`, `status`) VALUES (910000000000002709, 'TEST_VERIFICATION_REQUEST_ID_10', 910000000000000809, 'PROVIDER_START', 'PASS');

-- credit_installment_command (10 test rows)
INSERT INTO `credit_installment_command` (`command_id`, `request_id`, `command_type`, `apply_id`, `mall_order_no`, `customer_id`, `consent_type`, `plan_id`, `plan_version`, `contract_id`, `contract_version`, `request_hash`, `receipt_no`, `status`) VALUES (910000000000002800, 'TEST_REQUEST_ID_1', 'PLAN_CONFIRM', 910000000000000800, 'TEST_MALL_ORDER_NO_1', 910000000000004200, 'STANDARD', 'TEST_PLAN_ID_1', 1, 910000000000001000, 1, '11f4ecdca680ed6eaf61b96f3267acf93fe2c842623a78b19dadb0a0c46f94e7', 'TEST_RECEIPT_NO_1', 'SUCCESS');
INSERT INTO `credit_installment_command` (`command_id`, `request_id`, `command_type`, `apply_id`, `mall_order_no`, `customer_id`, `consent_type`, `plan_id`, `plan_version`, `contract_id`, `contract_version`, `request_hash`, `receipt_no`, `status`) VALUES (910000000000002801, 'TEST_REQUEST_ID_2', 'PLAN_CONFIRM', 910000000000000801, 'TEST_MALL_ORDER_NO_2', 910000000000004201, 'STANDARD', 'TEST_PLAN_ID_2', 2, 910000000000001001, 2, 'b9b66e545fe0598872e60350f57f0dc3bf73e4e40b65bb4d8d0463f5625b1044', 'TEST_RECEIPT_NO_2', 'SUCCESS');
INSERT INTO `credit_installment_command` (`command_id`, `request_id`, `command_type`, `apply_id`, `mall_order_no`, `customer_id`, `consent_type`, `plan_id`, `plan_version`, `contract_id`, `contract_version`, `request_hash`, `receipt_no`, `status`) VALUES (910000000000002802, 'TEST_REQUEST_ID_3', 'PLAN_CONFIRM', 910000000000000802, 'TEST_MALL_ORDER_NO_3', 910000000000004202, 'STANDARD', 'TEST_PLAN_ID_3', 3, 910000000000001002, 3, '0815ebc09533371c8edb639244c551d2b4547bb045be478d45a055e58c9e03c3', 'TEST_RECEIPT_NO_3', 'SUCCESS');
INSERT INTO `credit_installment_command` (`command_id`, `request_id`, `command_type`, `apply_id`, `mall_order_no`, `customer_id`, `consent_type`, `plan_id`, `plan_version`, `contract_id`, `contract_version`, `request_hash`, `receipt_no`, `status`) VALUES (910000000000002803, 'TEST_REQUEST_ID_4', 'PLAN_CONFIRM', 910000000000000803, 'TEST_MALL_ORDER_NO_4', 910000000000004203, 'STANDARD', 'TEST_PLAN_ID_4', 4, 910000000000001003, 4, 'f96f3929f3bbbf1def3bd2cf8034b4a42736782b3829294765bac75625082a77', 'TEST_RECEIPT_NO_4', 'SUCCESS');
INSERT INTO `credit_installment_command` (`command_id`, `request_id`, `command_type`, `apply_id`, `mall_order_no`, `customer_id`, `consent_type`, `plan_id`, `plan_version`, `contract_id`, `contract_version`, `request_hash`, `receipt_no`, `status`) VALUES (910000000000002804, 'TEST_REQUEST_ID_5', 'PLAN_CONFIRM', 910000000000000804, 'TEST_MALL_ORDER_NO_5', 910000000000004204, 'STANDARD', 'TEST_PLAN_ID_5', 5, 910000000000001004, 5, '138a242b37791213f4f2f3ed932544f88a9cf5b9e3c89ea9d9601131c3c6129a', 'TEST_RECEIPT_NO_5', 'SUCCESS');
INSERT INTO `credit_installment_command` (`command_id`, `request_id`, `command_type`, `apply_id`, `mall_order_no`, `customer_id`, `consent_type`, `plan_id`, `plan_version`, `contract_id`, `contract_version`, `request_hash`, `receipt_no`, `status`) VALUES (910000000000002805, 'TEST_REQUEST_ID_6', 'PLAN_CONFIRM', 910000000000000805, 'TEST_MALL_ORDER_NO_6', 910000000000004205, 'STANDARD', 'TEST_PLAN_ID_6', 6, 910000000000001005, 6, 'c7d59a83a1347948b9cf17f7a4433e0ae52e889e4ea36701cfc6a95bce87abe7', 'TEST_RECEIPT_NO_6', 'SUCCESS');
INSERT INTO `credit_installment_command` (`command_id`, `request_id`, `command_type`, `apply_id`, `mall_order_no`, `customer_id`, `consent_type`, `plan_id`, `plan_version`, `contract_id`, `contract_version`, `request_hash`, `receipt_no`, `status`) VALUES (910000000000002806, 'TEST_REQUEST_ID_7', 'PLAN_CONFIRM', 910000000000000806, 'TEST_MALL_ORDER_NO_7', 910000000000004206, 'STANDARD', 'TEST_PLAN_ID_7', 7, 910000000000001006, 7, '61beee2995ebb7f13d0faa4ef91fdf5a840727b82385daf7c694f81be1f62ab4', 'TEST_RECEIPT_NO_7', 'SUCCESS');
INSERT INTO `credit_installment_command` (`command_id`, `request_id`, `command_type`, `apply_id`, `mall_order_no`, `customer_id`, `consent_type`, `plan_id`, `plan_version`, `contract_id`, `contract_version`, `request_hash`, `receipt_no`, `status`) VALUES (910000000000002807, 'TEST_REQUEST_ID_8', 'PLAN_CONFIRM', 910000000000000807, 'TEST_MALL_ORDER_NO_8', 910000000000004207, 'STANDARD', 'TEST_PLAN_ID_8', 8, 910000000000001007, 8, '974d2a52cbc3a6d5a6176bfe4e59895168efc9648dc854f19fddad90bb639180', 'TEST_RECEIPT_NO_8', 'SUCCESS');
INSERT INTO `credit_installment_command` (`command_id`, `request_id`, `command_type`, `apply_id`, `mall_order_no`, `customer_id`, `consent_type`, `plan_id`, `plan_version`, `contract_id`, `contract_version`, `request_hash`, `receipt_no`, `status`) VALUES (910000000000002808, 'TEST_REQUEST_ID_9', 'PLAN_CONFIRM', 910000000000000808, 'TEST_MALL_ORDER_NO_9', 910000000000004208, 'STANDARD', 'TEST_PLAN_ID_9', 9, 910000000000001008, 9, 'bfb9a9618e301f0f497a2b0e3dc3acf7afaa23c47adba158adb6f181f4df1c21', 'TEST_RECEIPT_NO_9', 'SUCCESS');
INSERT INTO `credit_installment_command` (`command_id`, `request_id`, `command_type`, `apply_id`, `mall_order_no`, `customer_id`, `consent_type`, `plan_id`, `plan_version`, `contract_id`, `contract_version`, `request_hash`, `receipt_no`, `status`) VALUES (910000000000002809, 'TEST_REQUEST_ID_10', 'PLAN_CONFIRM', 910000000000000809, 'TEST_MALL_ORDER_NO_10', 910000000000004209, 'STANDARD', 'TEST_PLAN_ID_10', 10, 910000000000001009, 10, 'bc9d7bd009b81d1bae6fa4aacecdd242207ef6d90661d304d993529ca2f43561', 'TEST_RECEIPT_NO_10', 'SUCCESS');

-- credit_installment_intake (10 test rows)
INSERT INTO `credit_installment_intake` (`intake_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `request_hash`, `payload_json`, `receive_time`) VALUES (910000000000002900, 'TEST_REQUEST_ID_1', 910000000000000800, 'TEST_MALL_ORDER_NO_1', 910000000000004200, '022333ebdc58999b525a938eae52d134129bccff09284a1f21f7196f0c2df1d6', '{}', '2026-01-01 00:00:00');
INSERT INTO `credit_installment_intake` (`intake_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `request_hash`, `payload_json`, `receive_time`) VALUES (910000000000002901, 'TEST_REQUEST_ID_2', 910000000000000801, 'TEST_MALL_ORDER_NO_2', 910000000000004201, '1ce6ebb991ab7059a7f75470df2be5123b5da5e3f745ea236cfb2fc59a66a4f3', '{}', '2026-01-01 01:00:00');
INSERT INTO `credit_installment_intake` (`intake_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `request_hash`, `payload_json`, `receive_time`) VALUES (910000000000002902, 'TEST_REQUEST_ID_3', 910000000000000802, 'TEST_MALL_ORDER_NO_3', 910000000000004202, '90ed7ceec93d3a8f30fc55f3e5047793153aeb213ab04c1115e8237743f36035', '{}', '2026-01-01 02:00:00');
INSERT INTO `credit_installment_intake` (`intake_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `request_hash`, `payload_json`, `receive_time`) VALUES (910000000000002903, 'TEST_REQUEST_ID_4', 910000000000000803, 'TEST_MALL_ORDER_NO_4', 910000000000004203, 'a6aab93eb406e9d87f4f1fe81d957cc204f99cc712c90d7167bdfd520db7651c', '{}', '2026-01-01 03:00:00');
INSERT INTO `credit_installment_intake` (`intake_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `request_hash`, `payload_json`, `receive_time`) VALUES (910000000000002904, 'TEST_REQUEST_ID_5', 910000000000000804, 'TEST_MALL_ORDER_NO_5', 910000000000004204, '03c4e34f177f48afdbe2310663224186e7361c8ea96cf107743617f36b904da6', '{}', '2026-01-01 04:00:00');
INSERT INTO `credit_installment_intake` (`intake_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `request_hash`, `payload_json`, `receive_time`) VALUES (910000000000002905, 'TEST_REQUEST_ID_6', 910000000000000805, 'TEST_MALL_ORDER_NO_6', 910000000000004205, '714caa6dc65d0863aeb216b33755840b491cecc143f65440bce184af3e7a311c', '{}', '2026-01-01 05:00:00');
INSERT INTO `credit_installment_intake` (`intake_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `request_hash`, `payload_json`, `receive_time`) VALUES (910000000000002906, 'TEST_REQUEST_ID_7', 910000000000000806, 'TEST_MALL_ORDER_NO_7', 910000000000004206, 'b3b2d7fc1b00adae3913dac25267cf07795ee46136af17203f021cb7807536e5', '{}', '2026-01-01 06:00:00');
INSERT INTO `credit_installment_intake` (`intake_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `request_hash`, `payload_json`, `receive_time`) VALUES (910000000000002907, 'TEST_REQUEST_ID_8', 910000000000000807, 'TEST_MALL_ORDER_NO_8', 910000000000004207, 'ab32fdc6968bfe7f02a42a748a24a9143e420b31aecef05034df900cf7fe8ac2', '{}', '2026-01-01 07:00:00');
INSERT INTO `credit_installment_intake` (`intake_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `request_hash`, `payload_json`, `receive_time`) VALUES (910000000000002908, 'TEST_REQUEST_ID_9', 910000000000000808, 'TEST_MALL_ORDER_NO_9', 910000000000004208, 'fbaeb533d814b471f43a1035300b3f822db0ff1bd0a190f4add16bcf4ad49e27', '{}', '2026-01-01 08:00:00');
INSERT INTO `credit_installment_intake` (`intake_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `request_hash`, `payload_json`, `receive_time`) VALUES (910000000000002909, 'TEST_REQUEST_ID_10', 910000000000000809, 'TEST_MALL_ORDER_NO_10', 910000000000004209, '8ad07d35c447b2269be088ffcb4b08e84701ca04e18a4efb29e572bb1ef679a3', '{}', '2026-01-01 09:00:00');

-- credit_installment_supplement (10 test rows)
INSERT INTO `credit_installment_supplement` (`supplement_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `risk_decision_id`, `item_code`, `request_hash`, `receipt_no`, `status`, `reassessment_decision_id`, `review_status`, `submitted_time`) VALUES (910000000000003000, 'TEST_REQUEST_ID_1', 910000000000000800, 'TEST_MALL_ORDER_NO_1', 910000000000004200, 910000000000008000, 'TEST_ITEM_CODE_1', 'be240aa7346b69f8ea77cbc605e4bef0e437a43f0dcee49b703d3f244b596ee1', 'TEST_RECEIPT_NO_1', 'PROCESSING', 910000000000008000, 'STANDARD', '2026-01-01 00:00:00');
INSERT INTO `credit_installment_supplement` (`supplement_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `risk_decision_id`, `item_code`, `request_hash`, `receipt_no`, `status`, `reassessment_decision_id`, `review_status`, `submitted_time`) VALUES (910000000000003001, 'TEST_REQUEST_ID_2', 910000000000000801, 'TEST_MALL_ORDER_NO_2', 910000000000004201, 910000000000008001, 'TEST_ITEM_CODE_2', '3406f8472ce32f6a997703127aa66bb978d2a79154c6aa2bb86644724d01eb8c', 'TEST_RECEIPT_NO_2', 'PROCESSING', 910000000000008001, 'STANDARD', '2026-01-01 00:00:01');
INSERT INTO `credit_installment_supplement` (`supplement_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `risk_decision_id`, `item_code`, `request_hash`, `receipt_no`, `status`, `reassessment_decision_id`, `review_status`, `submitted_time`) VALUES (910000000000003002, 'TEST_REQUEST_ID_3', 910000000000000802, 'TEST_MALL_ORDER_NO_3', 910000000000004202, 910000000000008002, 'TEST_ITEM_CODE_3', 'bfb370d286f9e79aca3acd8b992c3ecb9362cab49e8fdaa03113a46df51db681', 'TEST_RECEIPT_NO_3', 'PROCESSING', 910000000000008002, 'STANDARD', '2026-01-01 00:00:02');
INSERT INTO `credit_installment_supplement` (`supplement_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `risk_decision_id`, `item_code`, `request_hash`, `receipt_no`, `status`, `reassessment_decision_id`, `review_status`, `submitted_time`) VALUES (910000000000003003, 'TEST_REQUEST_ID_4', 910000000000000803, 'TEST_MALL_ORDER_NO_4', 910000000000004203, 910000000000008003, 'TEST_ITEM_CODE_4', '718001a102d15e0966de9f9f41257085bd402ea695b1a0a13bf7e56f3e23c5b2', 'TEST_RECEIPT_NO_4', 'PROCESSING', 910000000000008003, 'STANDARD', '2026-01-01 00:00:03');
INSERT INTO `credit_installment_supplement` (`supplement_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `risk_decision_id`, `item_code`, `request_hash`, `receipt_no`, `status`, `reassessment_decision_id`, `review_status`, `submitted_time`) VALUES (910000000000003004, 'TEST_REQUEST_ID_5', 910000000000000804, 'TEST_MALL_ORDER_NO_5', 910000000000004204, 910000000000008004, 'TEST_ITEM_CODE_5', 'd74d36badd43d442c1d895dcf319ce8b7a0f8defcde40292e506aacda6d1f67a', 'TEST_RECEIPT_NO_5', 'PROCESSING', 910000000000008004, 'STANDARD', '2026-01-01 00:00:04');
INSERT INTO `credit_installment_supplement` (`supplement_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `risk_decision_id`, `item_code`, `request_hash`, `receipt_no`, `status`, `reassessment_decision_id`, `review_status`, `submitted_time`) VALUES (910000000000003005, 'TEST_REQUEST_ID_6', 910000000000000805, 'TEST_MALL_ORDER_NO_6', 910000000000004205, 910000000000008005, 'TEST_ITEM_CODE_6', '02c21bbe4228aa2bdebfd6dfb5f43b9bdbfcd9236e5a64d2beb630d351c4d987', 'TEST_RECEIPT_NO_6', 'PROCESSING', 910000000000008005, 'STANDARD', '2026-01-01 00:00:05');
INSERT INTO `credit_installment_supplement` (`supplement_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `risk_decision_id`, `item_code`, `request_hash`, `receipt_no`, `status`, `reassessment_decision_id`, `review_status`, `submitted_time`) VALUES (910000000000003006, 'TEST_REQUEST_ID_7', 910000000000000806, 'TEST_MALL_ORDER_NO_7', 910000000000004206, 910000000000008006, 'TEST_ITEM_CODE_7', '3526689aefb77932153e0abdd7ef7834e5393dc85432b49501ac3d811577b2df', 'TEST_RECEIPT_NO_7', 'PROCESSING', 910000000000008006, 'STANDARD', '2026-01-01 00:00:06');
INSERT INTO `credit_installment_supplement` (`supplement_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `risk_decision_id`, `item_code`, `request_hash`, `receipt_no`, `status`, `reassessment_decision_id`, `review_status`, `submitted_time`) VALUES (910000000000003007, 'TEST_REQUEST_ID_8', 910000000000000807, 'TEST_MALL_ORDER_NO_8', 910000000000004207, 910000000000008007, 'TEST_ITEM_CODE_8', 'c5f43b4be05a1cb11a4cd4d7c832802ca2411564da040f8b144ae2f72f4985f7', 'TEST_RECEIPT_NO_8', 'PROCESSING', 910000000000008007, 'STANDARD', '2026-01-01 00:00:07');
INSERT INTO `credit_installment_supplement` (`supplement_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `risk_decision_id`, `item_code`, `request_hash`, `receipt_no`, `status`, `reassessment_decision_id`, `review_status`, `submitted_time`) VALUES (910000000000003008, 'TEST_REQUEST_ID_9', 910000000000000808, 'TEST_MALL_ORDER_NO_9', 910000000000004208, 910000000000008008, 'TEST_ITEM_CODE_9', 'f7e4f88620fa0af5715c1505307bb319e295b5e4fae307495d11c69b422f1d9c', 'TEST_RECEIPT_NO_9', 'PROCESSING', 910000000000008008, 'STANDARD', '2026-01-01 00:00:08');
INSERT INTO `credit_installment_supplement` (`supplement_id`, `request_id`, `apply_id`, `mall_order_no`, `customer_id`, `risk_decision_id`, `item_code`, `request_hash`, `receipt_no`, `status`, `reassessment_decision_id`, `review_status`, `submitted_time`) VALUES (910000000000003009, 'TEST_REQUEST_ID_10', 910000000000000809, 'TEST_MALL_ORDER_NO_10', 910000000000004209, 910000000000008009, 'TEST_ITEM_CODE_10', 'dc9aec49ea8b4bd1f24c70c5fa9a8a9db4c16844da0a8013a93fcb3e52267049', 'TEST_RECEIPT_NO_10', 'PROCESSING', 910000000000008009, 'STANDARD', '2026-01-01 00:00:09');

-- credit_line (10 test rows)
INSERT INTO `credit_line` (`line_id`, `credit_contract_id`, `customer_id`, `product_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000003100, 910000000000001000, 910000000000004200, 910000000000004000, 'MXN', 'NORMAL', '0');
INSERT INTO `credit_line` (`line_id`, `credit_contract_id`, `customer_id`, `product_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000003101, 910000000000001001, 910000000000004201, 910000000000004001, 'MXN', 'NORMAL', '0');
INSERT INTO `credit_line` (`line_id`, `credit_contract_id`, `customer_id`, `product_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000003102, 910000000000001002, 910000000000004202, 910000000000004002, 'MXN', 'NORMAL', '0');
INSERT INTO `credit_line` (`line_id`, `credit_contract_id`, `customer_id`, `product_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000003103, 910000000000001003, 910000000000004203, 910000000000004003, 'MXN', 'NORMAL', '0');
INSERT INTO `credit_line` (`line_id`, `credit_contract_id`, `customer_id`, `product_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000003104, 910000000000001004, 910000000000004204, 910000000000004004, 'MXN', 'NORMAL', '0');
INSERT INTO `credit_line` (`line_id`, `credit_contract_id`, `customer_id`, `product_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000003105, 910000000000001005, 910000000000004205, 910000000000004005, 'MXN', 'NORMAL', '0');
INSERT INTO `credit_line` (`line_id`, `credit_contract_id`, `customer_id`, `product_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000003106, 910000000000001006, 910000000000004206, 910000000000004006, 'MXN', 'NORMAL', '0');
INSERT INTO `credit_line` (`line_id`, `credit_contract_id`, `customer_id`, `product_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000003107, 910000000000001007, 910000000000004207, 910000000000004007, 'MXN', 'NORMAL', '0');
INSERT INTO `credit_line` (`line_id`, `credit_contract_id`, `customer_id`, `product_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000003108, 910000000000001008, 910000000000004208, 910000000000004008, 'MXN', 'NORMAL', '0');
INSERT INTO `credit_line` (`line_id`, `credit_contract_id`, `customer_id`, `product_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000003109, 910000000000001009, 910000000000004209, 910000000000004009, 'MXN', 'NORMAL', '0');

-- credit_line_log (10 test rows)
INSERT INTO `credit_line_log` (`log_id`, `line_id`, `change_type`, `ref_type`, `del_flag`) VALUES (910000000000003200, 910000000000003100, 'OCCUPY', 'LOAN', '0');
INSERT INTO `credit_line_log` (`log_id`, `line_id`, `change_type`, `ref_type`, `del_flag`) VALUES (910000000000003201, 910000000000003101, 'OCCUPY', 'LOAN', '0');
INSERT INTO `credit_line_log` (`log_id`, `line_id`, `change_type`, `ref_type`, `del_flag`) VALUES (910000000000003202, 910000000000003102, 'OCCUPY', 'LOAN', '0');
INSERT INTO `credit_line_log` (`log_id`, `line_id`, `change_type`, `ref_type`, `del_flag`) VALUES (910000000000003203, 910000000000003103, 'OCCUPY', 'LOAN', '0');
INSERT INTO `credit_line_log` (`log_id`, `line_id`, `change_type`, `ref_type`, `del_flag`) VALUES (910000000000003204, 910000000000003104, 'OCCUPY', 'LOAN', '0');
INSERT INTO `credit_line_log` (`log_id`, `line_id`, `change_type`, `ref_type`, `del_flag`) VALUES (910000000000003205, 910000000000003105, 'OCCUPY', 'LOAN', '0');
INSERT INTO `credit_line_log` (`log_id`, `line_id`, `change_type`, `ref_type`, `del_flag`) VALUES (910000000000003206, 910000000000003106, 'OCCUPY', 'LOAN', '0');
INSERT INTO `credit_line_log` (`log_id`, `line_id`, `change_type`, `ref_type`, `del_flag`) VALUES (910000000000003207, 910000000000003107, 'OCCUPY', 'LOAN', '0');
INSERT INTO `credit_line_log` (`log_id`, `line_id`, `change_type`, `ref_type`, `del_flag`) VALUES (910000000000003208, 910000000000003108, 'OCCUPY', 'LOAN', '0');
INSERT INTO `credit_line_log` (`log_id`, `line_id`, `change_type`, `ref_type`, `del_flag`) VALUES (910000000000003209, 910000000000003109, 'OCCUPY', 'LOAN', '0');

-- credit_outbox_event (10 test rows)
INSERT INTO `credit_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `scene_code`, `request_id`, `context_version`, `payload_data`, `payload_hash`, `decision_id`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000003300, 'TEST_EVENT_ID_1', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_1', 'TEST_SCENE_CODE_1', 'TEST_REQUEST_ID_1', 'TEST_CONTEXT_VERSION_1', '{}', '208964d2758a7701917783121ba62eaeee8aea3d43a18a4ce071027cb1d6d714', 910000000000008000, 'PENDING', '2026-01-01 00:00:00', '0');
INSERT INTO `credit_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `scene_code`, `request_id`, `context_version`, `payload_data`, `payload_hash`, `decision_id`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000003301, 'TEST_EVENT_ID_2', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_2', 'TEST_SCENE_CODE_2', 'TEST_REQUEST_ID_2', 'TEST_CONTEXT_VERSION_2', '{}', '3d0e245bb9852e0d3c37c8e2d72b602eac271b014a73485df5d41ca32940aa6e', 910000000000008001, 'PENDING', '2026-01-01 01:00:00', '0');
INSERT INTO `credit_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `scene_code`, `request_id`, `context_version`, `payload_data`, `payload_hash`, `decision_id`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000003302, 'TEST_EVENT_ID_3', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_3', 'TEST_SCENE_CODE_3', 'TEST_REQUEST_ID_3', 'TEST_CONTEXT_VERSION_3', '{}', 'ce91e8c67f34ed29ef1a180b55f28bc4abf1eeb895acf87f6d5541d77edf3573', 910000000000008002, 'PENDING', '2026-01-01 02:00:00', '0');
INSERT INTO `credit_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `scene_code`, `request_id`, `context_version`, `payload_data`, `payload_hash`, `decision_id`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000003303, 'TEST_EVENT_ID_4', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_4', 'TEST_SCENE_CODE_4', 'TEST_REQUEST_ID_4', 'TEST_CONTEXT_VERSION_4', '{}', 'b08b3dc3bb1121fbd7a064c27bdd6aa636cc32f012379e823a4d90d861b58479', 910000000000008003, 'PENDING', '2026-01-01 03:00:00', '0');
INSERT INTO `credit_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `scene_code`, `request_id`, `context_version`, `payload_data`, `payload_hash`, `decision_id`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000003304, 'TEST_EVENT_ID_5', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_5', 'TEST_SCENE_CODE_5', 'TEST_REQUEST_ID_5', 'TEST_CONTEXT_VERSION_5', '{}', '66f1a908a6f9478c79baaf631ebc61b30bd18f723047787e4a0d6bd8b6fc191e', 910000000000008004, 'PENDING', '2026-01-01 04:00:00', '0');
INSERT INTO `credit_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `scene_code`, `request_id`, `context_version`, `payload_data`, `payload_hash`, `decision_id`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000003305, 'TEST_EVENT_ID_6', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_6', 'TEST_SCENE_CODE_6', 'TEST_REQUEST_ID_6', 'TEST_CONTEXT_VERSION_6', '{}', 'dda83b11bfb51db237a9ff362d9fb9c218f06f758b5981bc23628bcf2e54da1d', 910000000000008005, 'PENDING', '2026-01-01 05:00:00', '0');
INSERT INTO `credit_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `scene_code`, `request_id`, `context_version`, `payload_data`, `payload_hash`, `decision_id`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000003306, 'TEST_EVENT_ID_7', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_7', 'TEST_SCENE_CODE_7', 'TEST_REQUEST_ID_7', 'TEST_CONTEXT_VERSION_7', '{}', 'f142b4ad93faf6467a3317c5b99311146abca2acf03ee2e8f46f02270c617166', 910000000000008006, 'PENDING', '2026-01-01 06:00:00', '0');
INSERT INTO `credit_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `scene_code`, `request_id`, `context_version`, `payload_data`, `payload_hash`, `decision_id`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000003307, 'TEST_EVENT_ID_8', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_8', 'TEST_SCENE_CODE_8', 'TEST_REQUEST_ID_8', 'TEST_CONTEXT_VERSION_8', '{}', '6ef13cec66c68cd50d769231b0dd9d4d17a8177c0c4d6d7f0f06e5e2a29f6adf', 910000000000008007, 'PENDING', '2026-01-01 07:00:00', '0');
INSERT INTO `credit_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `scene_code`, `request_id`, `context_version`, `payload_data`, `payload_hash`, `decision_id`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000003308, 'TEST_EVENT_ID_9', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_9', 'TEST_SCENE_CODE_9', 'TEST_REQUEST_ID_9', 'TEST_CONTEXT_VERSION_9', '{}', '1246ffc67018c9edecd1d199b8b7b3ee1d536e7b1c1e61b72dbdf66583e6e4f3', 910000000000008008, 'PENDING', '2026-01-01 08:00:00', '0');
INSERT INTO `credit_outbox_event` (`outbox_id`, `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `scene_code`, `request_id`, `context_version`, `payload_data`, `payload_hash`, `decision_id`, `publish_status`, `available_time`, `del_flag`) VALUES (910000000000003309, 'TEST_EVENT_ID_10', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_10', 'TEST_SCENE_CODE_10', 'TEST_REQUEST_ID_10', 'TEST_CONTEXT_VERSION_10', '{}', 'da171df0bbf7ce2717321b91771420205a82f310eec6398c11e0beb1bff198b1', 910000000000008009, 'PENDING', '2026-01-01 09:00:00', '0');

-- credit_payment_attempt (10 test rows)
INSERT INTO `credit_payment_attempt` (`attempt_id`, `payment_order_id`, `attempt_no`, `operation`, `request_no`, `request_digest`, `result_status`, `channel_status`, `occurred_time`, `del_flag`) VALUES (910000000000003400, 910000000000003600, 1, 'CREATE', 'TEST_REQUEST_NO_1', '3f02bd0d070739bd29519aa3af001238ce93d1da1f61d3187aa06dac182a5056', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:00', '0');
INSERT INTO `credit_payment_attempt` (`attempt_id`, `payment_order_id`, `attempt_no`, `operation`, `request_no`, `request_digest`, `result_status`, `channel_status`, `occurred_time`, `del_flag`) VALUES (910000000000003401, 910000000000003601, 2, 'CREATE', 'TEST_REQUEST_NO_2', '0459e495d7bb928bc83df31a184c5694de950b9d6e507f21cf056048aa75dce9', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:01', '0');
INSERT INTO `credit_payment_attempt` (`attempt_id`, `payment_order_id`, `attempt_no`, `operation`, `request_no`, `request_digest`, `result_status`, `channel_status`, `occurred_time`, `del_flag`) VALUES (910000000000003402, 910000000000003602, 3, 'CREATE', 'TEST_REQUEST_NO_3', 'b3d970b60cb54d990aa2bf3989a7e19452ff5447199fdd11a72e2135483260ed', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:02', '0');
INSERT INTO `credit_payment_attempt` (`attempt_id`, `payment_order_id`, `attempt_no`, `operation`, `request_no`, `request_digest`, `result_status`, `channel_status`, `occurred_time`, `del_flag`) VALUES (910000000000003403, 910000000000003603, 4, 'CREATE', 'TEST_REQUEST_NO_4', 'bdce8ec61d5ca9ee556046d26995d6be1f140a7e57937d8afb7f7ab8f048be5c', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:03', '0');
INSERT INTO `credit_payment_attempt` (`attempt_id`, `payment_order_id`, `attempt_no`, `operation`, `request_no`, `request_digest`, `result_status`, `channel_status`, `occurred_time`, `del_flag`) VALUES (910000000000003404, 910000000000003604, 5, 'CREATE', 'TEST_REQUEST_NO_5', '827115274e58cb08a366902128995317cfb13d55d7ff8142e5216dbbabf1c8e3', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:04', '0');
INSERT INTO `credit_payment_attempt` (`attempt_id`, `payment_order_id`, `attempt_no`, `operation`, `request_no`, `request_digest`, `result_status`, `channel_status`, `occurred_time`, `del_flag`) VALUES (910000000000003405, 910000000000003605, 6, 'CREATE', 'TEST_REQUEST_NO_6', '3a3480995a7bee8b5749c08653e7225f75e6500ebdc1be74e98965c0c59abfe5', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:05', '0');
INSERT INTO `credit_payment_attempt` (`attempt_id`, `payment_order_id`, `attempt_no`, `operation`, `request_no`, `request_digest`, `result_status`, `channel_status`, `occurred_time`, `del_flag`) VALUES (910000000000003406, 910000000000003606, 7, 'CREATE', 'TEST_REQUEST_NO_7', '1c2fc970c585952df98294527d5ca7fd78b46f338ba3c04571fb3281fca538db', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:06', '0');
INSERT INTO `credit_payment_attempt` (`attempt_id`, `payment_order_id`, `attempt_no`, `operation`, `request_no`, `request_digest`, `result_status`, `channel_status`, `occurred_time`, `del_flag`) VALUES (910000000000003407, 910000000000003607, 8, 'CREATE', 'TEST_REQUEST_NO_8', '20a0e3b84c3e3ca60ea62e06b9f0f6b98aeeefc2aeafa1bb03878968f467e56c', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:07', '0');
INSERT INTO `credit_payment_attempt` (`attempt_id`, `payment_order_id`, `attempt_no`, `operation`, `request_no`, `request_digest`, `result_status`, `channel_status`, `occurred_time`, `del_flag`) VALUES (910000000000003408, 910000000000003608, 9, 'CREATE', 'TEST_REQUEST_NO_9', 'bbd924d59234855fa9247f1977c9b3f0ca18891dd4539651d023fd7d63bb964a', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:08', '0');
INSERT INTO `credit_payment_attempt` (`attempt_id`, `payment_order_id`, `attempt_no`, `operation`, `request_no`, `request_digest`, `result_status`, `channel_status`, `occurred_time`, `del_flag`) VALUES (910000000000003409, 910000000000003609, 10, 'CREATE', 'TEST_REQUEST_NO_10', '200013276d985844fe0187a79b61ecb60d226246ab9da6bfec920afb2973c973', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:09', '0');

-- credit_payment_event (10 test rows)
INSERT INTO `credit_payment_event` (`event_pk`, `event_id`, `channel`, `provider`, `merchant_id`, `nonce`, `event_type`, `payload_data`, `payload_hash`, `signature_hash`, `verified_flag`, `event_status`, `event_time`, `received_time`, `status`, `ownership`, `payment_order_id`, `del_flag`) VALUES (910000000000003500, 'TEST_EVENT_ID_1', 'SPEI', 'TEST_PROVIDER_1', 'TEST_MERCHANT_ID_1', 'TEST_NONCE_1', 'STANDARD', '{}', '214dcaa0da8e50c937e7b5022585d0327887297d0d639e8725ab67300f836f79', '0317efaa3b4f30b8c76ba276a9993fe7045c3bda2cf5690cbb537bda4d4d02e5', 'N', 'STANDARD', '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'RECEIVED', 'NEW', 910000000000003600, '0');
INSERT INTO `credit_payment_event` (`event_pk`, `event_id`, `channel`, `provider`, `merchant_id`, `nonce`, `event_type`, `payload_data`, `payload_hash`, `signature_hash`, `verified_flag`, `event_status`, `event_time`, `received_time`, `status`, `ownership`, `payment_order_id`, `del_flag`) VALUES (910000000000003501, 'TEST_EVENT_ID_2', 'SPEI', 'TEST_PROVIDER_2', 'TEST_MERCHANT_ID_2', 'TEST_NONCE_2', 'STANDARD', '{}', 'ab76d1eec18d026f5bd5b6f0d272a7d5804f1bef336aef90a88045a65f33d38b', 'e6c07fd5084c2d0502ed6d04e68340d544774edac932349705ec2ff6944e6c4b', 'N', 'STANDARD', '2026-01-01 01:00:00', '2026-01-01 00:00:01', 'RECEIVED', 'NEW', 910000000000003601, '0');
INSERT INTO `credit_payment_event` (`event_pk`, `event_id`, `channel`, `provider`, `merchant_id`, `nonce`, `event_type`, `payload_data`, `payload_hash`, `signature_hash`, `verified_flag`, `event_status`, `event_time`, `received_time`, `status`, `ownership`, `payment_order_id`, `del_flag`) VALUES (910000000000003502, 'TEST_EVENT_ID_3', 'SPEI', 'TEST_PROVIDER_3', 'TEST_MERCHANT_ID_3', 'TEST_NONCE_3', 'STANDARD', '{}', 'c8735788048de7dd8971aba2cec417f671bfdde1c9e7ac2b410e96a6259204cb', 'fb62a2e7d9e2a5b3334da40947345dbf744508ddf84a82505875407dfd027990', 'N', 'STANDARD', '2026-01-01 02:00:00', '2026-01-01 00:00:02', 'RECEIVED', 'NEW', 910000000000003602, '0');
INSERT INTO `credit_payment_event` (`event_pk`, `event_id`, `channel`, `provider`, `merchant_id`, `nonce`, `event_type`, `payload_data`, `payload_hash`, `signature_hash`, `verified_flag`, `event_status`, `event_time`, `received_time`, `status`, `ownership`, `payment_order_id`, `del_flag`) VALUES (910000000000003503, 'TEST_EVENT_ID_4', 'SPEI', 'TEST_PROVIDER_4', 'TEST_MERCHANT_ID_4', 'TEST_NONCE_4', 'STANDARD', '{}', 'd897613c2a9251be2f10ff509f26d4610e8c4ba7bf76e286a77ddbaaf436753d', '10ba1be1eec668ecbf313abf72419851803ffdd197b1267c5b81c81d172fcd72', 'N', 'STANDARD', '2026-01-01 03:00:00', '2026-01-01 00:00:03', 'RECEIVED', 'NEW', 910000000000003603, '0');
INSERT INTO `credit_payment_event` (`event_pk`, `event_id`, `channel`, `provider`, `merchant_id`, `nonce`, `event_type`, `payload_data`, `payload_hash`, `signature_hash`, `verified_flag`, `event_status`, `event_time`, `received_time`, `status`, `ownership`, `payment_order_id`, `del_flag`) VALUES (910000000000003504, 'TEST_EVENT_ID_5', 'SPEI', 'TEST_PROVIDER_5', 'TEST_MERCHANT_ID_5', 'TEST_NONCE_5', 'STANDARD', '{}', '0b70fe4e5569fe1193107cdfec0bc456eda24f6db3215c0ea98a7782990e8c00', 'be6545a2d44c058c39701c14591513285aa11fccf97cfa370a03862691bd8e1f', 'N', 'STANDARD', '2026-01-01 04:00:00', '2026-01-01 00:00:04', 'RECEIVED', 'NEW', 910000000000003604, '0');
INSERT INTO `credit_payment_event` (`event_pk`, `event_id`, `channel`, `provider`, `merchant_id`, `nonce`, `event_type`, `payload_data`, `payload_hash`, `signature_hash`, `verified_flag`, `event_status`, `event_time`, `received_time`, `status`, `ownership`, `payment_order_id`, `del_flag`) VALUES (910000000000003505, 'TEST_EVENT_ID_6', 'SPEI', 'TEST_PROVIDER_6', 'TEST_MERCHANT_ID_6', 'TEST_NONCE_6', 'STANDARD', '{}', 'db7cde86d8f5e2ceb9888ea8a6ce61c73089d0a3028395bc6cc22db9afbf664c', '388af31f05c8edd299bd2b2f9e85fd3183de166823b8d8afa236bc2e25a5788a', 'N', 'STANDARD', '2026-01-01 05:00:00', '2026-01-01 00:00:05', 'RECEIVED', 'NEW', 910000000000003605, '0');
INSERT INTO `credit_payment_event` (`event_pk`, `event_id`, `channel`, `provider`, `merchant_id`, `nonce`, `event_type`, `payload_data`, `payload_hash`, `signature_hash`, `verified_flag`, `event_status`, `event_time`, `received_time`, `status`, `ownership`, `payment_order_id`, `del_flag`) VALUES (910000000000003506, 'TEST_EVENT_ID_7', 'SPEI', 'TEST_PROVIDER_7', 'TEST_MERCHANT_ID_7', 'TEST_NONCE_7', 'STANDARD', '{}', '38458e30420318f00496d797b1774b0c7ad9d5f09444d65649a7459771f352d1', '78380637c2318e48c088e6619b5f2a731bebfe855c6c7e32a2e228688318d79b', 'N', 'STANDARD', '2026-01-01 06:00:00', '2026-01-01 00:00:06', 'RECEIVED', 'NEW', 910000000000003606, '0');
INSERT INTO `credit_payment_event` (`event_pk`, `event_id`, `channel`, `provider`, `merchant_id`, `nonce`, `event_type`, `payload_data`, `payload_hash`, `signature_hash`, `verified_flag`, `event_status`, `event_time`, `received_time`, `status`, `ownership`, `payment_order_id`, `del_flag`) VALUES (910000000000003507, 'TEST_EVENT_ID_8', 'SPEI', 'TEST_PROVIDER_8', 'TEST_MERCHANT_ID_8', 'TEST_NONCE_8', 'STANDARD', '{}', 'e774941b1dcc5f4d4181f9decdf614a7b45cc07957d40adba79101a75598a620', '94328574b9b327ded2f3b828fac3137985f98274c834fd12f80abd97722561f5', 'N', 'STANDARD', '2026-01-01 07:00:00', '2026-01-01 00:00:07', 'RECEIVED', 'NEW', 910000000000003607, '0');
INSERT INTO `credit_payment_event` (`event_pk`, `event_id`, `channel`, `provider`, `merchant_id`, `nonce`, `event_type`, `payload_data`, `payload_hash`, `signature_hash`, `verified_flag`, `event_status`, `event_time`, `received_time`, `status`, `ownership`, `payment_order_id`, `del_flag`) VALUES (910000000000003508, 'TEST_EVENT_ID_9', 'SPEI', 'TEST_PROVIDER_9', 'TEST_MERCHANT_ID_9', 'TEST_NONCE_9', 'STANDARD', '{}', '516c54cfe75b287e6ffd514623ec8ab6be226ae6cee69db78abe627778b95ef1', '7496e158cf9278f87869fa7716660e7fc681d0d7e65f87435c5a48da69dc7f26', 'N', 'STANDARD', '2026-01-01 08:00:00', '2026-01-01 00:00:08', 'RECEIVED', 'NEW', 910000000000003608, '0');
INSERT INTO `credit_payment_event` (`event_pk`, `event_id`, `channel`, `provider`, `merchant_id`, `nonce`, `event_type`, `payload_data`, `payload_hash`, `signature_hash`, `verified_flag`, `event_status`, `event_time`, `received_time`, `status`, `ownership`, `payment_order_id`, `del_flag`) VALUES (910000000000003509, 'TEST_EVENT_ID_10', 'SPEI', 'TEST_PROVIDER_10', 'TEST_MERCHANT_ID_10', 'TEST_NONCE_10', 'STANDARD', '{}', '2350a813adbe7af00cd23fcc0db8b8168c006af1678de9128088e197faf94c94', '233db4e152c8361b5fb0ae6640b8812972bcd922404cdd555f5a1224bb982e4f', 'N', 'STANDARD', '2026-01-01 09:00:00', '2026-01-01 00:00:09', 'RECEIVED', 'NEW', 910000000000003609, '0');

-- credit_payment_order (10 test rows)
INSERT INTO `credit_payment_order` (`payment_order_id`, `payment_no`, `payment_type`, `business_request_no`, `business_no`, `customer_id`, `credit_contract_id`, `loan_apply_id`, `loan_contract_id`, `repay_apply_id`, `amount`, `currency`, `channel`, `provider`, `merchant_id`, `status`, `final_flag`, `channel_trade_no`, `local_posting_status`, `del_flag`) VALUES (910000000000003600, 'TEST_PAYMENT_NO_1', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_1', 'TEST_BUSINESS_NO_1', 910000000000004200, 910000000000001000, 910000000000004400, 910000000000004500, 910000000000004600, 1000.00, 'MXN', 'SPEI', 'TEST_PROVIDER_1', 'TEST_MERCHANT_ID_1', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_1', 'NONE', '0');
INSERT INTO `credit_payment_order` (`payment_order_id`, `payment_no`, `payment_type`, `business_request_no`, `business_no`, `customer_id`, `credit_contract_id`, `loan_apply_id`, `loan_contract_id`, `repay_apply_id`, `amount`, `currency`, `channel`, `provider`, `merchant_id`, `status`, `final_flag`, `channel_trade_no`, `local_posting_status`, `del_flag`) VALUES (910000000000003601, 'TEST_PAYMENT_NO_2', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_2', 'TEST_BUSINESS_NO_2', 910000000000004201, 910000000000001001, 910000000000004401, 910000000000004501, 910000000000004601, 1010.00, 'MXN', 'SPEI', 'TEST_PROVIDER_2', 'TEST_MERCHANT_ID_2', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_2', 'NONE', '0');
INSERT INTO `credit_payment_order` (`payment_order_id`, `payment_no`, `payment_type`, `business_request_no`, `business_no`, `customer_id`, `credit_contract_id`, `loan_apply_id`, `loan_contract_id`, `repay_apply_id`, `amount`, `currency`, `channel`, `provider`, `merchant_id`, `status`, `final_flag`, `channel_trade_no`, `local_posting_status`, `del_flag`) VALUES (910000000000003602, 'TEST_PAYMENT_NO_3', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_3', 'TEST_BUSINESS_NO_3', 910000000000004202, 910000000000001002, 910000000000004402, 910000000000004502, 910000000000004602, 1020.00, 'MXN', 'SPEI', 'TEST_PROVIDER_3', 'TEST_MERCHANT_ID_3', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_3', 'NONE', '0');
INSERT INTO `credit_payment_order` (`payment_order_id`, `payment_no`, `payment_type`, `business_request_no`, `business_no`, `customer_id`, `credit_contract_id`, `loan_apply_id`, `loan_contract_id`, `repay_apply_id`, `amount`, `currency`, `channel`, `provider`, `merchant_id`, `status`, `final_flag`, `channel_trade_no`, `local_posting_status`, `del_flag`) VALUES (910000000000003603, 'TEST_PAYMENT_NO_4', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_4', 'TEST_BUSINESS_NO_4', 910000000000004203, 910000000000001003, 910000000000004403, 910000000000004503, 910000000000004603, 1030.00, 'MXN', 'SPEI', 'TEST_PROVIDER_4', 'TEST_MERCHANT_ID_4', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_4', 'NONE', '0');
INSERT INTO `credit_payment_order` (`payment_order_id`, `payment_no`, `payment_type`, `business_request_no`, `business_no`, `customer_id`, `credit_contract_id`, `loan_apply_id`, `loan_contract_id`, `repay_apply_id`, `amount`, `currency`, `channel`, `provider`, `merchant_id`, `status`, `final_flag`, `channel_trade_no`, `local_posting_status`, `del_flag`) VALUES (910000000000003604, 'TEST_PAYMENT_NO_5', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_5', 'TEST_BUSINESS_NO_5', 910000000000004204, 910000000000001004, 910000000000004404, 910000000000004504, 910000000000004604, 1040.00, 'MXN', 'SPEI', 'TEST_PROVIDER_5', 'TEST_MERCHANT_ID_5', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_5', 'NONE', '0');
INSERT INTO `credit_payment_order` (`payment_order_id`, `payment_no`, `payment_type`, `business_request_no`, `business_no`, `customer_id`, `credit_contract_id`, `loan_apply_id`, `loan_contract_id`, `repay_apply_id`, `amount`, `currency`, `channel`, `provider`, `merchant_id`, `status`, `final_flag`, `channel_trade_no`, `local_posting_status`, `del_flag`) VALUES (910000000000003605, 'TEST_PAYMENT_NO_6', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_6', 'TEST_BUSINESS_NO_6', 910000000000004205, 910000000000001005, 910000000000004405, 910000000000004505, 910000000000004605, 1050.00, 'MXN', 'SPEI', 'TEST_PROVIDER_6', 'TEST_MERCHANT_ID_6', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_6', 'NONE', '0');
INSERT INTO `credit_payment_order` (`payment_order_id`, `payment_no`, `payment_type`, `business_request_no`, `business_no`, `customer_id`, `credit_contract_id`, `loan_apply_id`, `loan_contract_id`, `repay_apply_id`, `amount`, `currency`, `channel`, `provider`, `merchant_id`, `status`, `final_flag`, `channel_trade_no`, `local_posting_status`, `del_flag`) VALUES (910000000000003606, 'TEST_PAYMENT_NO_7', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_7', 'TEST_BUSINESS_NO_7', 910000000000004206, 910000000000001006, 910000000000004406, 910000000000004506, 910000000000004606, 1060.00, 'MXN', 'SPEI', 'TEST_PROVIDER_7', 'TEST_MERCHANT_ID_7', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_7', 'NONE', '0');
INSERT INTO `credit_payment_order` (`payment_order_id`, `payment_no`, `payment_type`, `business_request_no`, `business_no`, `customer_id`, `credit_contract_id`, `loan_apply_id`, `loan_contract_id`, `repay_apply_id`, `amount`, `currency`, `channel`, `provider`, `merchant_id`, `status`, `final_flag`, `channel_trade_no`, `local_posting_status`, `del_flag`) VALUES (910000000000003607, 'TEST_PAYMENT_NO_8', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_8', 'TEST_BUSINESS_NO_8', 910000000000004207, 910000000000001007, 910000000000004407, 910000000000004507, 910000000000004607, 1070.00, 'MXN', 'SPEI', 'TEST_PROVIDER_8', 'TEST_MERCHANT_ID_8', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_8', 'NONE', '0');
INSERT INTO `credit_payment_order` (`payment_order_id`, `payment_no`, `payment_type`, `business_request_no`, `business_no`, `customer_id`, `credit_contract_id`, `loan_apply_id`, `loan_contract_id`, `repay_apply_id`, `amount`, `currency`, `channel`, `provider`, `merchant_id`, `status`, `final_flag`, `channel_trade_no`, `local_posting_status`, `del_flag`) VALUES (910000000000003608, 'TEST_PAYMENT_NO_9', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_9', 'TEST_BUSINESS_NO_9', 910000000000004208, 910000000000001008, 910000000000004408, 910000000000004508, 910000000000004608, 1080.00, 'MXN', 'SPEI', 'TEST_PROVIDER_9', 'TEST_MERCHANT_ID_9', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_9', 'NONE', '0');
INSERT INTO `credit_payment_order` (`payment_order_id`, `payment_no`, `payment_type`, `business_request_no`, `business_no`, `customer_id`, `credit_contract_id`, `loan_apply_id`, `loan_contract_id`, `repay_apply_id`, `amount`, `currency`, `channel`, `provider`, `merchant_id`, `status`, `final_flag`, `channel_trade_no`, `local_posting_status`, `del_flag`) VALUES (910000000000003609, 'TEST_PAYMENT_NO_10', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_10', 'TEST_BUSINESS_NO_10', 910000000000004209, 910000000000001009, 910000000000004409, 910000000000004509, 910000000000004609, 1090.00, 'MXN', 'SPEI', 'TEST_PROVIDER_10', 'TEST_MERCHANT_ID_10', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_10', 'NONE', '0');

-- credit_payment_recon_action (10 test rows)
INSERT INTO `credit_payment_recon_action` (`action_id`, `diff_id`, `action_type`, `operator_id`, `operator_role`, `request_id`, `result`, `action_time`) VALUES (910000000000003700, 910000000000003900, 'COMPARE', 'TEST_OPERATOR_ID_1', 'TEST_OPERATOR_ROLE_1', 'TEST_REQUEST_ID_1', 'TEST_RESULT_1', '2026-01-01 00:00:00');
INSERT INTO `credit_payment_recon_action` (`action_id`, `diff_id`, `action_type`, `operator_id`, `operator_role`, `request_id`, `result`, `action_time`) VALUES (910000000000003701, 910000000000003901, 'COMPARE', 'TEST_OPERATOR_ID_2', 'TEST_OPERATOR_ROLE_2', 'TEST_REQUEST_ID_2', 'TEST_RESULT_2', '2026-01-01 01:00:00');
INSERT INTO `credit_payment_recon_action` (`action_id`, `diff_id`, `action_type`, `operator_id`, `operator_role`, `request_id`, `result`, `action_time`) VALUES (910000000000003702, 910000000000003902, 'COMPARE', 'TEST_OPERATOR_ID_3', 'TEST_OPERATOR_ROLE_3', 'TEST_REQUEST_ID_3', 'TEST_RESULT_3', '2026-01-01 02:00:00');
INSERT INTO `credit_payment_recon_action` (`action_id`, `diff_id`, `action_type`, `operator_id`, `operator_role`, `request_id`, `result`, `action_time`) VALUES (910000000000003703, 910000000000003903, 'COMPARE', 'TEST_OPERATOR_ID_4', 'TEST_OPERATOR_ROLE_4', 'TEST_REQUEST_ID_4', 'TEST_RESULT_4', '2026-01-01 03:00:00');
INSERT INTO `credit_payment_recon_action` (`action_id`, `diff_id`, `action_type`, `operator_id`, `operator_role`, `request_id`, `result`, `action_time`) VALUES (910000000000003704, 910000000000003904, 'COMPARE', 'TEST_OPERATOR_ID_5', 'TEST_OPERATOR_ROLE_5', 'TEST_REQUEST_ID_5', 'TEST_RESULT_5', '2026-01-01 04:00:00');
INSERT INTO `credit_payment_recon_action` (`action_id`, `diff_id`, `action_type`, `operator_id`, `operator_role`, `request_id`, `result`, `action_time`) VALUES (910000000000003705, 910000000000003905, 'COMPARE', 'TEST_OPERATOR_ID_6', 'TEST_OPERATOR_ROLE_6', 'TEST_REQUEST_ID_6', 'TEST_RESULT_6', '2026-01-01 05:00:00');
INSERT INTO `credit_payment_recon_action` (`action_id`, `diff_id`, `action_type`, `operator_id`, `operator_role`, `request_id`, `result`, `action_time`) VALUES (910000000000003706, 910000000000003906, 'COMPARE', 'TEST_OPERATOR_ID_7', 'TEST_OPERATOR_ROLE_7', 'TEST_REQUEST_ID_7', 'TEST_RESULT_7', '2026-01-01 06:00:00');
INSERT INTO `credit_payment_recon_action` (`action_id`, `diff_id`, `action_type`, `operator_id`, `operator_role`, `request_id`, `result`, `action_time`) VALUES (910000000000003707, 910000000000003907, 'COMPARE', 'TEST_OPERATOR_ID_8', 'TEST_OPERATOR_ROLE_8', 'TEST_REQUEST_ID_8', 'TEST_RESULT_8', '2026-01-01 07:00:00');
INSERT INTO `credit_payment_recon_action` (`action_id`, `diff_id`, `action_type`, `operator_id`, `operator_role`, `request_id`, `result`, `action_time`) VALUES (910000000000003708, 910000000000003908, 'COMPARE', 'TEST_OPERATOR_ID_9', 'TEST_OPERATOR_ROLE_9', 'TEST_REQUEST_ID_9', 'TEST_RESULT_9', '2026-01-01 08:00:00');
INSERT INTO `credit_payment_recon_action` (`action_id`, `diff_id`, `action_type`, `operator_id`, `operator_role`, `request_id`, `result`, `action_time`) VALUES (910000000000003709, 910000000000003909, 'COMPARE', 'TEST_OPERATOR_ID_10', 'TEST_OPERATOR_ROLE_10', 'TEST_REQUEST_ID_10', 'TEST_RESULT_10', '2026-01-01 09:00:00');

-- credit_payment_recon_batch (10 test rows)
INSERT INTO `credit_payment_recon_batch` (`batch_id`, `batch_no`, `channel`, `provider`, `merchant_id`, `business_date`, `timezone`, `payment_type`, `status`, `started_time`) VALUES (910000000000003800, 'TEST_BATCH_NO_1', 'SPEI', 'TEST_PROVIDER_1', 'TEST_MERCHANT_ID_1', '2026-01-01', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:00');
INSERT INTO `credit_payment_recon_batch` (`batch_id`, `batch_no`, `channel`, `provider`, `merchant_id`, `business_date`, `timezone`, `payment_type`, `status`, `started_time`) VALUES (910000000000003801, 'TEST_BATCH_NO_2', 'SPEI', 'TEST_PROVIDER_2', 'TEST_MERCHANT_ID_2', '2025-12-31', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:01');
INSERT INTO `credit_payment_recon_batch` (`batch_id`, `batch_no`, `channel`, `provider`, `merchant_id`, `business_date`, `timezone`, `payment_type`, `status`, `started_time`) VALUES (910000000000003802, 'TEST_BATCH_NO_3', 'SPEI', 'TEST_PROVIDER_3', 'TEST_MERCHANT_ID_3', '2025-12-30', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:02');
INSERT INTO `credit_payment_recon_batch` (`batch_id`, `batch_no`, `channel`, `provider`, `merchant_id`, `business_date`, `timezone`, `payment_type`, `status`, `started_time`) VALUES (910000000000003803, 'TEST_BATCH_NO_4', 'SPEI', 'TEST_PROVIDER_4', 'TEST_MERCHANT_ID_4', '2025-12-29', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:03');
INSERT INTO `credit_payment_recon_batch` (`batch_id`, `batch_no`, `channel`, `provider`, `merchant_id`, `business_date`, `timezone`, `payment_type`, `status`, `started_time`) VALUES (910000000000003804, 'TEST_BATCH_NO_5', 'SPEI', 'TEST_PROVIDER_5', 'TEST_MERCHANT_ID_5', '2025-12-28', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:04');
INSERT INTO `credit_payment_recon_batch` (`batch_id`, `batch_no`, `channel`, `provider`, `merchant_id`, `business_date`, `timezone`, `payment_type`, `status`, `started_time`) VALUES (910000000000003805, 'TEST_BATCH_NO_6', 'SPEI', 'TEST_PROVIDER_6', 'TEST_MERCHANT_ID_6', '2025-12-27', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:05');
INSERT INTO `credit_payment_recon_batch` (`batch_id`, `batch_no`, `channel`, `provider`, `merchant_id`, `business_date`, `timezone`, `payment_type`, `status`, `started_time`) VALUES (910000000000003806, 'TEST_BATCH_NO_7', 'SPEI', 'TEST_PROVIDER_7', 'TEST_MERCHANT_ID_7', '2025-12-26', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:06');
INSERT INTO `credit_payment_recon_batch` (`batch_id`, `batch_no`, `channel`, `provider`, `merchant_id`, `business_date`, `timezone`, `payment_type`, `status`, `started_time`) VALUES (910000000000003807, 'TEST_BATCH_NO_8', 'SPEI', 'TEST_PROVIDER_8', 'TEST_MERCHANT_ID_8', '2025-12-25', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:07');
INSERT INTO `credit_payment_recon_batch` (`batch_id`, `batch_no`, `channel`, `provider`, `merchant_id`, `business_date`, `timezone`, `payment_type`, `status`, `started_time`) VALUES (910000000000003808, 'TEST_BATCH_NO_9', 'SPEI', 'TEST_PROVIDER_9', 'TEST_MERCHANT_ID_9', '2025-12-24', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:08');
INSERT INTO `credit_payment_recon_batch` (`batch_id`, `batch_no`, `channel`, `provider`, `merchant_id`, `business_date`, `timezone`, `payment_type`, `status`, `started_time`) VALUES (910000000000003809, 'TEST_BATCH_NO_10', 'SPEI', 'TEST_PROVIDER_10', 'TEST_MERCHANT_ID_10', '2025-12-23', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:09');

-- credit_payment_recon_diff (10 test rows)
INSERT INTO `credit_payment_recon_diff` (`diff_id`, `batch_id`, `payment_order_id`, `diff_type`, `channel_status`, `local_status`, `ownership`, `status`) VALUES (910000000000003900, 910000000000003800, 910000000000003600, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO `credit_payment_recon_diff` (`diff_id`, `batch_id`, `payment_order_id`, `diff_type`, `channel_status`, `local_status`, `ownership`, `status`) VALUES (910000000000003901, 910000000000003801, 910000000000003601, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO `credit_payment_recon_diff` (`diff_id`, `batch_id`, `payment_order_id`, `diff_type`, `channel_status`, `local_status`, `ownership`, `status`) VALUES (910000000000003902, 910000000000003802, 910000000000003602, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO `credit_payment_recon_diff` (`diff_id`, `batch_id`, `payment_order_id`, `diff_type`, `channel_status`, `local_status`, `ownership`, `status`) VALUES (910000000000003903, 910000000000003803, 910000000000003603, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO `credit_payment_recon_diff` (`diff_id`, `batch_id`, `payment_order_id`, `diff_type`, `channel_status`, `local_status`, `ownership`, `status`) VALUES (910000000000003904, 910000000000003804, 910000000000003604, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO `credit_payment_recon_diff` (`diff_id`, `batch_id`, `payment_order_id`, `diff_type`, `channel_status`, `local_status`, `ownership`, `status`) VALUES (910000000000003905, 910000000000003805, 910000000000003605, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO `credit_payment_recon_diff` (`diff_id`, `batch_id`, `payment_order_id`, `diff_type`, `channel_status`, `local_status`, `ownership`, `status`) VALUES (910000000000003906, 910000000000003806, 910000000000003606, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO `credit_payment_recon_diff` (`diff_id`, `batch_id`, `payment_order_id`, `diff_type`, `channel_status`, `local_status`, `ownership`, `status`) VALUES (910000000000003907, 910000000000003807, 910000000000003607, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO `credit_payment_recon_diff` (`diff_id`, `batch_id`, `payment_order_id`, `diff_type`, `channel_status`, `local_status`, `ownership`, `status`) VALUES (910000000000003908, 910000000000003808, 910000000000003608, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO `credit_payment_recon_diff` (`diff_id`, `batch_id`, `payment_order_id`, `diff_type`, `channel_status`, `local_status`, `ownership`, `status`) VALUES (910000000000003909, 910000000000003809, 910000000000003609, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');

-- credit_product (10 test rows)
INSERT INTO `credit_product` (`product_id`, `product_code`, `product_name`, `product_type`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004000, 'TEST_PRODUCT_CODE_1', 'TEST_PRODUCT_NAME_1', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO `credit_product` (`product_id`, `product_code`, `product_name`, `product_type`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004001, 'TEST_PRODUCT_CODE_2', 'TEST_PRODUCT_NAME_2', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO `credit_product` (`product_id`, `product_code`, `product_name`, `product_type`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004002, 'TEST_PRODUCT_CODE_3', 'TEST_PRODUCT_NAME_3', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO `credit_product` (`product_id`, `product_code`, `product_name`, `product_type`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004003, 'TEST_PRODUCT_CODE_4', 'TEST_PRODUCT_NAME_4', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO `credit_product` (`product_id`, `product_code`, `product_name`, `product_type`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004004, 'TEST_PRODUCT_CODE_5', 'TEST_PRODUCT_NAME_5', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO `credit_product` (`product_id`, `product_code`, `product_name`, `product_type`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004005, 'TEST_PRODUCT_CODE_6', 'TEST_PRODUCT_NAME_6', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO `credit_product` (`product_id`, `product_code`, `product_name`, `product_type`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004006, 'TEST_PRODUCT_CODE_7', 'TEST_PRODUCT_NAME_7', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO `credit_product` (`product_id`, `product_code`, `product_name`, `product_type`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004007, 'TEST_PRODUCT_CODE_8', 'TEST_PRODUCT_NAME_8', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO `credit_product` (`product_id`, `product_code`, `product_name`, `product_type`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004008, 'TEST_PRODUCT_CODE_9', 'TEST_PRODUCT_NAME_9', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO `credit_product` (`product_id`, `product_code`, `product_name`, `product_type`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004009, 'TEST_PRODUCT_CODE_10', 'TEST_PRODUCT_NAME_10', 'CASH', 'MXN', 'DRAFT', '0');

-- credit_risk_action (10 test rows)
INSERT INTO `credit_risk_action` (`credit_action_id`, `action_request_id`, `action_type`, `alert_id`, `request_payload`, `request_hash`, `receipt_no`, `action_status`, `del_flag`) VALUES (910000000000004100, 'TEST_ACTION_REQUEST_ID_1', 'STANDARD', 910000000000007600, '{}', '1768d2abf7cdc2da878e7eae4436c15a3ad98e140a29903b345e2a26414ee32c', 'TEST_RECEIPT_NO_1', 'PROCESSING', '0');
INSERT INTO `credit_risk_action` (`credit_action_id`, `action_request_id`, `action_type`, `alert_id`, `request_payload`, `request_hash`, `receipt_no`, `action_status`, `del_flag`) VALUES (910000000000004101, 'TEST_ACTION_REQUEST_ID_2', 'STANDARD', 910000000000007601, '{}', 'ef42ee5a1696521bf8f9a2b6addab46bb3fe4ed8690c8b83d8e2b0b2515eee1e', 'TEST_RECEIPT_NO_2', 'PROCESSING', '0');
INSERT INTO `credit_risk_action` (`credit_action_id`, `action_request_id`, `action_type`, `alert_id`, `request_payload`, `request_hash`, `receipt_no`, `action_status`, `del_flag`) VALUES (910000000000004102, 'TEST_ACTION_REQUEST_ID_3', 'STANDARD', 910000000000007602, '{}', 'aaafbf522121d5bc7bc86b7bfde00739b82eb7d00b2652f2909dc8572a622fa7', 'TEST_RECEIPT_NO_3', 'PROCESSING', '0');
INSERT INTO `credit_risk_action` (`credit_action_id`, `action_request_id`, `action_type`, `alert_id`, `request_payload`, `request_hash`, `receipt_no`, `action_status`, `del_flag`) VALUES (910000000000004103, 'TEST_ACTION_REQUEST_ID_4', 'STANDARD', 910000000000007603, '{}', 'dcc43deb7eaf7a2344683767fbd928047e6b54e43ec386497c71dc44a7db342f', 'TEST_RECEIPT_NO_4', 'PROCESSING', '0');
INSERT INTO `credit_risk_action` (`credit_action_id`, `action_request_id`, `action_type`, `alert_id`, `request_payload`, `request_hash`, `receipt_no`, `action_status`, `del_flag`) VALUES (910000000000004104, 'TEST_ACTION_REQUEST_ID_5', 'STANDARD', 910000000000007604, '{}', 'db8f8630d709f2750b1c0bf8db43798fa66824a747c8aeede765d7ba8e38170b', 'TEST_RECEIPT_NO_5', 'PROCESSING', '0');
INSERT INTO `credit_risk_action` (`credit_action_id`, `action_request_id`, `action_type`, `alert_id`, `request_payload`, `request_hash`, `receipt_no`, `action_status`, `del_flag`) VALUES (910000000000004105, 'TEST_ACTION_REQUEST_ID_6', 'STANDARD', 910000000000007605, '{}', '7774ca649bb43829cd0f9854807880113c96efbcecf335bd810bf66eac5beddd', 'TEST_RECEIPT_NO_6', 'PROCESSING', '0');
INSERT INTO `credit_risk_action` (`credit_action_id`, `action_request_id`, `action_type`, `alert_id`, `request_payload`, `request_hash`, `receipt_no`, `action_status`, `del_flag`) VALUES (910000000000004106, 'TEST_ACTION_REQUEST_ID_7', 'STANDARD', 910000000000007606, '{}', '0abc3d64b59ba52da050b5a99eb25b8ac6434a8990cf97f1e267adbaa31c86c8', 'TEST_RECEIPT_NO_7', 'PROCESSING', '0');
INSERT INTO `credit_risk_action` (`credit_action_id`, `action_request_id`, `action_type`, `alert_id`, `request_payload`, `request_hash`, `receipt_no`, `action_status`, `del_flag`) VALUES (910000000000004107, 'TEST_ACTION_REQUEST_ID_8', 'STANDARD', 910000000000007607, '{}', '7ae4a7806315583fc6ad9002355327b04205cfe807b88ef6fb74452634939677', 'TEST_RECEIPT_NO_8', 'PROCESSING', '0');
INSERT INTO `credit_risk_action` (`credit_action_id`, `action_request_id`, `action_type`, `alert_id`, `request_payload`, `request_hash`, `receipt_no`, `action_status`, `del_flag`) VALUES (910000000000004108, 'TEST_ACTION_REQUEST_ID_9', 'STANDARD', 910000000000007608, '{}', 'c387780ca37042bc8cbf0fa17d27562b8e5608255fb58f1a775bf0159f3668ca', 'TEST_RECEIPT_NO_9', 'PROCESSING', '0');
INSERT INTO `credit_risk_action` (`credit_action_id`, `action_request_id`, `action_type`, `alert_id`, `request_payload`, `request_hash`, `receipt_no`, `action_status`, `del_flag`) VALUES (910000000000004109, 'TEST_ACTION_REQUEST_ID_10', 'STANDARD', 910000000000007609, '{}', '5e51c29c69f7d40223d97d52a54dfcaac35d4a4f5210ecff277d28afd908a1d8', 'TEST_RECEIPT_NO_10', 'PROCESSING', '0');

-- customer_info (10 test rows)
INSERT INTO `customer_info` (`customer_id`, `document_type`, `document_number`, `marital_status`, `lang`, `del_flag`) VALUES (910000000000004200, 'INE', 'TEST_DOCUMENT_NUMBER_1', 'STANDARD', 'es', '0');
INSERT INTO `customer_info` (`customer_id`, `document_type`, `document_number`, `marital_status`, `lang`, `del_flag`) VALUES (910000000000004201, 'INE', 'TEST_DOCUMENT_NUMBER_2', 'STANDARD', 'es', '0');
INSERT INTO `customer_info` (`customer_id`, `document_type`, `document_number`, `marital_status`, `lang`, `del_flag`) VALUES (910000000000004202, 'INE', 'TEST_DOCUMENT_NUMBER_3', 'STANDARD', 'es', '0');
INSERT INTO `customer_info` (`customer_id`, `document_type`, `document_number`, `marital_status`, `lang`, `del_flag`) VALUES (910000000000004203, 'INE', 'TEST_DOCUMENT_NUMBER_4', 'STANDARD', 'es', '0');
INSERT INTO `customer_info` (`customer_id`, `document_type`, `document_number`, `marital_status`, `lang`, `del_flag`) VALUES (910000000000004204, 'INE', 'TEST_DOCUMENT_NUMBER_5', 'STANDARD', 'es', '0');
INSERT INTO `customer_info` (`customer_id`, `document_type`, `document_number`, `marital_status`, `lang`, `del_flag`) VALUES (910000000000004205, 'INE', 'TEST_DOCUMENT_NUMBER_6', 'STANDARD', 'es', '0');
INSERT INTO `customer_info` (`customer_id`, `document_type`, `document_number`, `marital_status`, `lang`, `del_flag`) VALUES (910000000000004206, 'INE', 'TEST_DOCUMENT_NUMBER_7', 'STANDARD', 'es', '0');
INSERT INTO `customer_info` (`customer_id`, `document_type`, `document_number`, `marital_status`, `lang`, `del_flag`) VALUES (910000000000004207, 'INE', 'TEST_DOCUMENT_NUMBER_8', 'STANDARD', 'es', '0');
INSERT INTO `customer_info` (`customer_id`, `document_type`, `document_number`, `marital_status`, `lang`, `del_flag`) VALUES (910000000000004208, 'INE', 'TEST_DOCUMENT_NUMBER_9', 'STANDARD', 'es', '0');
INSERT INTO `customer_info` (`customer_id`, `document_type`, `document_number`, `marital_status`, `lang`, `del_flag`) VALUES (910000000000004209, 'INE', 'TEST_DOCUMENT_NUMBER_10', 'STANDARD', 'es', '0');

-- flow_node_log (10 test rows)
INSERT INTO `flow_node_log` (`log_id`, `biz_type`, `node_status`, `del_flag`) VALUES (910000000000004300, 'CREDIT', 'SUCCESS', '0');
INSERT INTO `flow_node_log` (`log_id`, `biz_type`, `node_status`, `del_flag`) VALUES (910000000000004301, 'CREDIT', 'SUCCESS', '0');
INSERT INTO `flow_node_log` (`log_id`, `biz_type`, `node_status`, `del_flag`) VALUES (910000000000004302, 'CREDIT', 'SUCCESS', '0');
INSERT INTO `flow_node_log` (`log_id`, `biz_type`, `node_status`, `del_flag`) VALUES (910000000000004303, 'CREDIT', 'SUCCESS', '0');
INSERT INTO `flow_node_log` (`log_id`, `biz_type`, `node_status`, `del_flag`) VALUES (910000000000004304, 'CREDIT', 'SUCCESS', '0');
INSERT INTO `flow_node_log` (`log_id`, `biz_type`, `node_status`, `del_flag`) VALUES (910000000000004305, 'CREDIT', 'SUCCESS', '0');
INSERT INTO `flow_node_log` (`log_id`, `biz_type`, `node_status`, `del_flag`) VALUES (910000000000004306, 'CREDIT', 'SUCCESS', '0');
INSERT INTO `flow_node_log` (`log_id`, `biz_type`, `node_status`, `del_flag`) VALUES (910000000000004307, 'CREDIT', 'SUCCESS', '0');
INSERT INTO `flow_node_log` (`log_id`, `biz_type`, `node_status`, `del_flag`) VALUES (910000000000004308, 'CREDIT', 'SUCCESS', '0');
INSERT INTO `flow_node_log` (`log_id`, `biz_type`, `node_status`, `del_flag`) VALUES (910000000000004309, 'CREDIT', 'SUCCESS', '0');

-- loan_apply (10 test rows)
INSERT INTO `loan_apply` (`loan_apply_id`, `credit_contract_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `loan_request_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000004400, 910000000000001000, 910000000000003100, 910000000000004200, 910000000000004000, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_1', 910000000000008000, 'STANDARD', 'N');
INSERT INTO `loan_apply` (`loan_apply_id`, `credit_contract_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `loan_request_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000004401, 910000000000001001, 910000000000003101, 910000000000004201, 910000000000004001, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_2', 910000000000008001, 'STANDARD', 'N');
INSERT INTO `loan_apply` (`loan_apply_id`, `credit_contract_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `loan_request_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000004402, 910000000000001002, 910000000000003102, 910000000000004202, 910000000000004002, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_3', 910000000000008002, 'STANDARD', 'N');
INSERT INTO `loan_apply` (`loan_apply_id`, `credit_contract_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `loan_request_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000004403, 910000000000001003, 910000000000003103, 910000000000004203, 910000000000004003, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_4', 910000000000008003, 'STANDARD', 'N');
INSERT INTO `loan_apply` (`loan_apply_id`, `credit_contract_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `loan_request_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000004404, 910000000000001004, 910000000000003104, 910000000000004204, 910000000000004004, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_5', 910000000000008004, 'STANDARD', 'N');
INSERT INTO `loan_apply` (`loan_apply_id`, `credit_contract_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `loan_request_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000004405, 910000000000001005, 910000000000003105, 910000000000004205, 910000000000004005, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_6', 910000000000008005, 'STANDARD', 'N');
INSERT INTO `loan_apply` (`loan_apply_id`, `credit_contract_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `loan_request_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000004406, 910000000000001006, 910000000000003106, 910000000000004206, 910000000000004006, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_7', 910000000000008006, 'STANDARD', 'N');
INSERT INTO `loan_apply` (`loan_apply_id`, `credit_contract_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `loan_request_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000004407, 910000000000001007, 910000000000003107, 910000000000004207, 910000000000004007, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_8', 910000000000008007, 'STANDARD', 'N');
INSERT INTO `loan_apply` (`loan_apply_id`, `credit_contract_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `loan_request_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000004408, 910000000000001008, 910000000000003108, 910000000000004208, 910000000000004008, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_9', 910000000000008008, 'STANDARD', 'N');
INSERT INTO `loan_apply` (`loan_apply_id`, `credit_contract_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`, `loan_request_id`, `risk_decision_id`, `risk_process_status`, `risk_final_flag`) VALUES (910000000000004409, 910000000000001009, 910000000000003109, 910000000000004209, 910000000000004009, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_10', 910000000000008009, 'STANDARD', 'N');

-- loan_contract (10 test rows)
INSERT INTO `loan_contract` (`loan_contract_id`, `bill_no`, `credit_contract_id`, `loan_apply_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004500, 'TEST_BILL_NO_1', 910000000000001000, 910000000000004400, 910000000000003100, 910000000000004200, 910000000000004000, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO `loan_contract` (`loan_contract_id`, `bill_no`, `credit_contract_id`, `loan_apply_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004501, 'TEST_BILL_NO_2', 910000000000001001, 910000000000004401, 910000000000003101, 910000000000004201, 910000000000004001, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO `loan_contract` (`loan_contract_id`, `bill_no`, `credit_contract_id`, `loan_apply_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004502, 'TEST_BILL_NO_3', 910000000000001002, 910000000000004402, 910000000000003102, 910000000000004202, 910000000000004002, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO `loan_contract` (`loan_contract_id`, `bill_no`, `credit_contract_id`, `loan_apply_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004503, 'TEST_BILL_NO_4', 910000000000001003, 910000000000004403, 910000000000003103, 910000000000004203, 910000000000004003, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO `loan_contract` (`loan_contract_id`, `bill_no`, `credit_contract_id`, `loan_apply_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004504, 'TEST_BILL_NO_5', 910000000000001004, 910000000000004404, 910000000000003104, 910000000000004204, 910000000000004004, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO `loan_contract` (`loan_contract_id`, `bill_no`, `credit_contract_id`, `loan_apply_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004505, 'TEST_BILL_NO_6', 910000000000001005, 910000000000004405, 910000000000003105, 910000000000004205, 910000000000004005, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO `loan_contract` (`loan_contract_id`, `bill_no`, `credit_contract_id`, `loan_apply_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004506, 'TEST_BILL_NO_7', 910000000000001006, 910000000000004406, 910000000000003106, 910000000000004206, 910000000000004006, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO `loan_contract` (`loan_contract_id`, `bill_no`, `credit_contract_id`, `loan_apply_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004507, 'TEST_BILL_NO_8', 910000000000001007, 910000000000004407, 910000000000003107, 910000000000004207, 910000000000004007, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO `loan_contract` (`loan_contract_id`, `bill_no`, `credit_contract_id`, `loan_apply_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004508, 'TEST_BILL_NO_9', 910000000000001008, 910000000000004408, 910000000000003108, 910000000000004208, 910000000000004008, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO `loan_contract` (`loan_contract_id`, `bill_no`, `credit_contract_id`, `loan_apply_id`, `line_id`, `customer_id`, `product_id`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004509, 'TEST_BILL_NO_10', 910000000000001009, 910000000000004409, 910000000000003109, 910000000000004209, 910000000000004009, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');

-- repay_apply (10 test rows)
INSERT INTO `repay_apply` (`repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `customer_id`, `repay_type`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004600, 910000000000004500, 910000000000001000, 910000000000004200, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO `repay_apply` (`repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `customer_id`, `repay_type`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004601, 910000000000004501, 910000000000001001, 910000000000004201, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO `repay_apply` (`repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `customer_id`, `repay_type`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004602, 910000000000004502, 910000000000001002, 910000000000004202, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO `repay_apply` (`repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `customer_id`, `repay_type`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004603, 910000000000004503, 910000000000001003, 910000000000004203, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO `repay_apply` (`repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `customer_id`, `repay_type`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004604, 910000000000004504, 910000000000001004, 910000000000004204, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO `repay_apply` (`repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `customer_id`, `repay_type`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004605, 910000000000004505, 910000000000001005, 910000000000004205, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO `repay_apply` (`repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `customer_id`, `repay_type`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004606, 910000000000004506, 910000000000001006, 910000000000004206, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO `repay_apply` (`repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `customer_id`, `repay_type`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004607, 910000000000004507, 910000000000001007, 910000000000004207, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO `repay_apply` (`repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `customer_id`, `repay_type`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004608, 910000000000004508, 910000000000001008, 910000000000004208, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO `repay_apply` (`repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `customer_id`, `repay_type`, `currency`, `process_status`, `biz_status`, `del_flag`) VALUES (910000000000004609, 910000000000004509, 910000000000001009, 910000000000004209, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');

-- repay_record (10 test rows)
INSERT INTO `repay_record` (`record_id`, `repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `schedule_id`, `customer_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004700, 910000000000004600, 910000000000004500, 910000000000001000, 910000000000004800, 910000000000004200, 'MXN', 'SUCCESS', '0');
INSERT INTO `repay_record` (`record_id`, `repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `schedule_id`, `customer_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004701, 910000000000004601, 910000000000004501, 910000000000001001, 910000000000004801, 910000000000004201, 'MXN', 'SUCCESS', '0');
INSERT INTO `repay_record` (`record_id`, `repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `schedule_id`, `customer_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004702, 910000000000004602, 910000000000004502, 910000000000001002, 910000000000004802, 910000000000004202, 'MXN', 'SUCCESS', '0');
INSERT INTO `repay_record` (`record_id`, `repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `schedule_id`, `customer_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004703, 910000000000004603, 910000000000004503, 910000000000001003, 910000000000004803, 910000000000004203, 'MXN', 'SUCCESS', '0');
INSERT INTO `repay_record` (`record_id`, `repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `schedule_id`, `customer_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004704, 910000000000004604, 910000000000004504, 910000000000001004, 910000000000004804, 910000000000004204, 'MXN', 'SUCCESS', '0');
INSERT INTO `repay_record` (`record_id`, `repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `schedule_id`, `customer_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004705, 910000000000004605, 910000000000004505, 910000000000001005, 910000000000004805, 910000000000004205, 'MXN', 'SUCCESS', '0');
INSERT INTO `repay_record` (`record_id`, `repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `schedule_id`, `customer_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004706, 910000000000004606, 910000000000004506, 910000000000001006, 910000000000004806, 910000000000004206, 'MXN', 'SUCCESS', '0');
INSERT INTO `repay_record` (`record_id`, `repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `schedule_id`, `customer_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004707, 910000000000004607, 910000000000004507, 910000000000001007, 910000000000004807, 910000000000004207, 'MXN', 'SUCCESS', '0');
INSERT INTO `repay_record` (`record_id`, `repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `schedule_id`, `customer_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004708, 910000000000004608, 910000000000004508, 910000000000001008, 910000000000004808, 910000000000004208, 'MXN', 'SUCCESS', '0');
INSERT INTO `repay_record` (`record_id`, `repay_apply_id`, `loan_contract_id`, `credit_contract_id`, `schedule_id`, `customer_id`, `currency`, `biz_status`, `del_flag`) VALUES (910000000000004709, 910000000000004609, 910000000000004509, 910000000000001009, 910000000000004809, 910000000000004209, 'MXN', 'SUCCESS', '0');

-- repay_schedule (10 test rows)
INSERT INTO `repay_schedule` (`schedule_id`, `loan_contract_id`, `credit_contract_id`, `biz_status`, `del_flag`) VALUES (910000000000004800, 910000000000004500, 910000000000001000, 'NOT_DUE', '0');
INSERT INTO `repay_schedule` (`schedule_id`, `loan_contract_id`, `credit_contract_id`, `biz_status`, `del_flag`) VALUES (910000000000004801, 910000000000004501, 910000000000001001, 'NOT_DUE', '0');
INSERT INTO `repay_schedule` (`schedule_id`, `loan_contract_id`, `credit_contract_id`, `biz_status`, `del_flag`) VALUES (910000000000004802, 910000000000004502, 910000000000001002, 'NOT_DUE', '0');
INSERT INTO `repay_schedule` (`schedule_id`, `loan_contract_id`, `credit_contract_id`, `biz_status`, `del_flag`) VALUES (910000000000004803, 910000000000004503, 910000000000001003, 'NOT_DUE', '0');
INSERT INTO `repay_schedule` (`schedule_id`, `loan_contract_id`, `credit_contract_id`, `biz_status`, `del_flag`) VALUES (910000000000004804, 910000000000004504, 910000000000001004, 'NOT_DUE', '0');
INSERT INTO `repay_schedule` (`schedule_id`, `loan_contract_id`, `credit_contract_id`, `biz_status`, `del_flag`) VALUES (910000000000004805, 910000000000004505, 910000000000001005, 'NOT_DUE', '0');
INSERT INTO `repay_schedule` (`schedule_id`, `loan_contract_id`, `credit_contract_id`, `biz_status`, `del_flag`) VALUES (910000000000004806, 910000000000004506, 910000000000001006, 'NOT_DUE', '0');
INSERT INTO `repay_schedule` (`schedule_id`, `loan_contract_id`, `credit_contract_id`, `biz_status`, `del_flag`) VALUES (910000000000004807, 910000000000004507, 910000000000001007, 'NOT_DUE', '0');
INSERT INTO `repay_schedule` (`schedule_id`, `loan_contract_id`, `credit_contract_id`, `biz_status`, `del_flag`) VALUES (910000000000004808, 910000000000004508, 910000000000001008, 'NOT_DUE', '0');
INSERT INTO `repay_schedule` (`schedule_id`, `loan_contract_id`, `credit_contract_id`, `biz_status`, `del_flag`) VALUES (910000000000004809, 910000000000004509, 910000000000001009, 'NOT_DUE', '0');


-- credit_product_risk_config (10 test rows)
INSERT INTO `credit_product_risk_config` (`risk_config_id`, `product_id`, `version_no`, `config_status`, `base_rate`, `min_interest_rate`, `max_interest_rate`, `risk_premium_cap`, `risk_grade_rates_json`, `cat_calc_version`, `min_amount`, `max_amount`, `trial_min_amount`, `term_options_json`, `min_down_payment_rate`, `max_dti_rate`, `auto_effective_flag`, `change_summary`, `submitted_by`, `submitted_time`, `approved_by`, `approved_time`, `effective_time`, `expire_time`, `config_hash`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009000, 910000000000004000, 1, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_1', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_1', 'TEST_SUBMITTED_BY_1', NULL, 'TEST_APPROVED_BY_1', NULL, NULL, '2026-01-01 00:00:00', 'TEST_CONFIG_HASH_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_product_risk_config` (`risk_config_id`, `product_id`, `version_no`, `config_status`, `base_rate`, `min_interest_rate`, `max_interest_rate`, `risk_premium_cap`, `risk_grade_rates_json`, `cat_calc_version`, `min_amount`, `max_amount`, `trial_min_amount`, `term_options_json`, `min_down_payment_rate`, `max_dti_rate`, `auto_effective_flag`, `change_summary`, `submitted_by`, `submitted_time`, `approved_by`, `approved_time`, `effective_time`, `expire_time`, `config_hash`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009001, 910000000000004001, 2, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_2', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_2', 'TEST_SUBMITTED_BY_2', NULL, 'TEST_APPROVED_BY_2', NULL, NULL, '2026-01-02 00:00:00', 'TEST_CONFIG_HASH_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_product_risk_config` (`risk_config_id`, `product_id`, `version_no`, `config_status`, `base_rate`, `min_interest_rate`, `max_interest_rate`, `risk_premium_cap`, `risk_grade_rates_json`, `cat_calc_version`, `min_amount`, `max_amount`, `trial_min_amount`, `term_options_json`, `min_down_payment_rate`, `max_dti_rate`, `auto_effective_flag`, `change_summary`, `submitted_by`, `submitted_time`, `approved_by`, `approved_time`, `effective_time`, `expire_time`, `config_hash`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009002, 910000000000004002, 3, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_3', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_3', 'TEST_SUBMITTED_BY_3', NULL, 'TEST_APPROVED_BY_3', NULL, NULL, '2026-01-03 00:00:00', 'TEST_CONFIG_HASH_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_product_risk_config` (`risk_config_id`, `product_id`, `version_no`, `config_status`, `base_rate`, `min_interest_rate`, `max_interest_rate`, `risk_premium_cap`, `risk_grade_rates_json`, `cat_calc_version`, `min_amount`, `max_amount`, `trial_min_amount`, `term_options_json`, `min_down_payment_rate`, `max_dti_rate`, `auto_effective_flag`, `change_summary`, `submitted_by`, `submitted_time`, `approved_by`, `approved_time`, `effective_time`, `expire_time`, `config_hash`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009003, 910000000000004003, 4, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_4', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_4', 'TEST_SUBMITTED_BY_4', NULL, 'TEST_APPROVED_BY_4', NULL, NULL, '2026-01-04 00:00:00', 'TEST_CONFIG_HASH_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_product_risk_config` (`risk_config_id`, `product_id`, `version_no`, `config_status`, `base_rate`, `min_interest_rate`, `max_interest_rate`, `risk_premium_cap`, `risk_grade_rates_json`, `cat_calc_version`, `min_amount`, `max_amount`, `trial_min_amount`, `term_options_json`, `min_down_payment_rate`, `max_dti_rate`, `auto_effective_flag`, `change_summary`, `submitted_by`, `submitted_time`, `approved_by`, `approved_time`, `effective_time`, `expire_time`, `config_hash`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009004, 910000000000004004, 5, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_5', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_5', 'TEST_SUBMITTED_BY_5', NULL, 'TEST_APPROVED_BY_5', NULL, NULL, '2026-01-05 00:00:00', 'TEST_CONFIG_HASH_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_product_risk_config` (`risk_config_id`, `product_id`, `version_no`, `config_status`, `base_rate`, `min_interest_rate`, `max_interest_rate`, `risk_premium_cap`, `risk_grade_rates_json`, `cat_calc_version`, `min_amount`, `max_amount`, `trial_min_amount`, `term_options_json`, `min_down_payment_rate`, `max_dti_rate`, `auto_effective_flag`, `change_summary`, `submitted_by`, `submitted_time`, `approved_by`, `approved_time`, `effective_time`, `expire_time`, `config_hash`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009005, 910000000000004005, 6, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_6', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_6', 'TEST_SUBMITTED_BY_6', NULL, 'TEST_APPROVED_BY_6', NULL, NULL, '2026-01-06 00:00:00', 'TEST_CONFIG_HASH_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_product_risk_config` (`risk_config_id`, `product_id`, `version_no`, `config_status`, `base_rate`, `min_interest_rate`, `max_interest_rate`, `risk_premium_cap`, `risk_grade_rates_json`, `cat_calc_version`, `min_amount`, `max_amount`, `trial_min_amount`, `term_options_json`, `min_down_payment_rate`, `max_dti_rate`, `auto_effective_flag`, `change_summary`, `submitted_by`, `submitted_time`, `approved_by`, `approved_time`, `effective_time`, `expire_time`, `config_hash`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009006, 910000000000004006, 7, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_7', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_7', 'TEST_SUBMITTED_BY_7', NULL, 'TEST_APPROVED_BY_7', NULL, NULL, '2026-01-07 00:00:00', 'TEST_CONFIG_HASH_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_product_risk_config` (`risk_config_id`, `product_id`, `version_no`, `config_status`, `base_rate`, `min_interest_rate`, `max_interest_rate`, `risk_premium_cap`, `risk_grade_rates_json`, `cat_calc_version`, `min_amount`, `max_amount`, `trial_min_amount`, `term_options_json`, `min_down_payment_rate`, `max_dti_rate`, `auto_effective_flag`, `change_summary`, `submitted_by`, `submitted_time`, `approved_by`, `approved_time`, `effective_time`, `expire_time`, `config_hash`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009007, 910000000000004007, 8, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_8', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_8', 'TEST_SUBMITTED_BY_8', NULL, 'TEST_APPROVED_BY_8', NULL, NULL, '2026-01-08 00:00:00', 'TEST_CONFIG_HASH_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_product_risk_config` (`risk_config_id`, `product_id`, `version_no`, `config_status`, `base_rate`, `min_interest_rate`, `max_interest_rate`, `risk_premium_cap`, `risk_grade_rates_json`, `cat_calc_version`, `min_amount`, `max_amount`, `trial_min_amount`, `term_options_json`, `min_down_payment_rate`, `max_dti_rate`, `auto_effective_flag`, `change_summary`, `submitted_by`, `submitted_time`, `approved_by`, `approved_time`, `effective_time`, `expire_time`, `config_hash`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009008, 910000000000004008, 9, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_9', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_9', 'TEST_SUBMITTED_BY_9', NULL, 'TEST_APPROVED_BY_9', NULL, NULL, '2026-01-09 00:00:00', 'TEST_CONFIG_HASH_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_product_risk_config` (`risk_config_id`, `product_id`, `version_no`, `config_status`, `base_rate`, `min_interest_rate`, `max_interest_rate`, `risk_premium_cap`, `risk_grade_rates_json`, `cat_calc_version`, `min_amount`, `max_amount`, `trial_min_amount`, `term_options_json`, `min_down_payment_rate`, `max_dti_rate`, `auto_effective_flag`, `change_summary`, `submitted_by`, `submitted_time`, `approved_by`, `approved_time`, `effective_time`, `expire_time`, `config_hash`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009009, 910000000000004009, 10, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_10', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_10', 'TEST_SUBMITTED_BY_10', NULL, 'TEST_APPROVED_BY_10', NULL, NULL, '2026-01-10 00:00:00', 'TEST_CONFIG_HASH_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- credit_collection_case (10 test rows)
INSERT INTO `credit_collection_case` (`case_id`, `case_no`, `loan_contract_id`, `customer_id`, `apply_id`, `product_id`, `admin_case_id`, `overdue_days`, `overdue_amount`, `remaining_periods`, `region_code`, `risk_level`, `behavior_score`, `channel`, `case_status`, `priority`, `strategy_version`, `queue_code`, `owner_id`, `owner_type`, `assigned_time`, `next_follow_time`, `closed_time`, `version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009100, 'TEST_CREDIT_COLLECTION_CASE_1', 910000000000000000, 910000000000000000, NULL, NULL, NULL, 0, 0.00, 0, 'TEST_REGION_CODE_1', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_1', 'NEW', 0, 'TEST_STRATEGY_VERSION_1', 'QUEUE_1', 'TEST_OWNER_ID_1', 'TEST_OWNER_TYPE_', '2025-01-01 00:00:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_case` (`case_id`, `case_no`, `loan_contract_id`, `customer_id`, `apply_id`, `product_id`, `admin_case_id`, `overdue_days`, `overdue_amount`, `remaining_periods`, `region_code`, `risk_level`, `behavior_score`, `channel`, `case_status`, `priority`, `strategy_version`, `queue_code`, `owner_id`, `owner_type`, `assigned_time`, `next_follow_time`, `closed_time`, `version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009101, 'TEST_CREDIT_COLLECTION_CASE_2', 910000000000000001, 910000000000000001, NULL, NULL, NULL, 1, 0.00, 0, 'TEST_REGION_CODE_2', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_2', 'NEW', 0, 'TEST_STRATEGY_VERSION_2', 'QUEUE_1', 'TEST_OWNER_ID_2', 'TEST_OWNER_TYPE_', '2025-01-01 00:01:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_case` (`case_id`, `case_no`, `loan_contract_id`, `customer_id`, `apply_id`, `product_id`, `admin_case_id`, `overdue_days`, `overdue_amount`, `remaining_periods`, `region_code`, `risk_level`, `behavior_score`, `channel`, `case_status`, `priority`, `strategy_version`, `queue_code`, `owner_id`, `owner_type`, `assigned_time`, `next_follow_time`, `closed_time`, `version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009102, 'TEST_CREDIT_COLLECTION_CASE_3', 910000000000000002, 910000000000000002, NULL, NULL, NULL, 2, 0.00, 0, 'TEST_REGION_CODE_3', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_3', 'NEW', 0, 'TEST_STRATEGY_VERSION_3', 'QUEUE_1', 'TEST_OWNER_ID_3', 'TEST_OWNER_TYPE_', '2025-01-01 00:02:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_case` (`case_id`, `case_no`, `loan_contract_id`, `customer_id`, `apply_id`, `product_id`, `admin_case_id`, `overdue_days`, `overdue_amount`, `remaining_periods`, `region_code`, `risk_level`, `behavior_score`, `channel`, `case_status`, `priority`, `strategy_version`, `queue_code`, `owner_id`, `owner_type`, `assigned_time`, `next_follow_time`, `closed_time`, `version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009103, 'TEST_CREDIT_COLLECTION_CASE_4', 910000000000000003, 910000000000000003, NULL, NULL, NULL, 3, 0.00, 0, 'TEST_REGION_CODE_4', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_4', 'NEW', 0, 'TEST_STRATEGY_VERSION_4', 'QUEUE_1', 'TEST_OWNER_ID_4', 'TEST_OWNER_TYPE_', '2025-01-01 00:03:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_case` (`case_id`, `case_no`, `loan_contract_id`, `customer_id`, `apply_id`, `product_id`, `admin_case_id`, `overdue_days`, `overdue_amount`, `remaining_periods`, `region_code`, `risk_level`, `behavior_score`, `channel`, `case_status`, `priority`, `strategy_version`, `queue_code`, `owner_id`, `owner_type`, `assigned_time`, `next_follow_time`, `closed_time`, `version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009104, 'TEST_CREDIT_COLLECTION_CASE_5', 910000000000000004, 910000000000000004, NULL, NULL, NULL, 4, 0.00, 0, 'TEST_REGION_CODE_5', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_5', 'NEW', 0, 'TEST_STRATEGY_VERSION_5', 'QUEUE_1', 'TEST_OWNER_ID_5', 'TEST_OWNER_TYPE_', '2025-01-01 00:04:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_case` (`case_id`, `case_no`, `loan_contract_id`, `customer_id`, `apply_id`, `product_id`, `admin_case_id`, `overdue_days`, `overdue_amount`, `remaining_periods`, `region_code`, `risk_level`, `behavior_score`, `channel`, `case_status`, `priority`, `strategy_version`, `queue_code`, `owner_id`, `owner_type`, `assigned_time`, `next_follow_time`, `closed_time`, `version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009105, 'TEST_CREDIT_COLLECTION_CASE_6', 910000000000000005, 910000000000000005, NULL, NULL, NULL, 5, 0.00, 0, 'TEST_REGION_CODE_6', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_6', 'NEW', 0, 'TEST_STRATEGY_VERSION_6', 'QUEUE_1', 'TEST_OWNER_ID_6', 'TEST_OWNER_TYPE_', '2025-01-01 00:05:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_case` (`case_id`, `case_no`, `loan_contract_id`, `customer_id`, `apply_id`, `product_id`, `admin_case_id`, `overdue_days`, `overdue_amount`, `remaining_periods`, `region_code`, `risk_level`, `behavior_score`, `channel`, `case_status`, `priority`, `strategy_version`, `queue_code`, `owner_id`, `owner_type`, `assigned_time`, `next_follow_time`, `closed_time`, `version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009106, 'TEST_CREDIT_COLLECTION_CASE_7', 910000000000000006, 910000000000000006, NULL, NULL, NULL, 6, 0.00, 0, 'TEST_REGION_CODE_7', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_7', 'NEW', 0, 'TEST_STRATEGY_VERSION_7', 'QUEUE_1', 'TEST_OWNER_ID_7', 'TEST_OWNER_TYPE_', '2025-01-01 00:06:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_case` (`case_id`, `case_no`, `loan_contract_id`, `customer_id`, `apply_id`, `product_id`, `admin_case_id`, `overdue_days`, `overdue_amount`, `remaining_periods`, `region_code`, `risk_level`, `behavior_score`, `channel`, `case_status`, `priority`, `strategy_version`, `queue_code`, `owner_id`, `owner_type`, `assigned_time`, `next_follow_time`, `closed_time`, `version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009107, 'TEST_CREDIT_COLLECTION_CASE_8', 910000000000000007, 910000000000000007, NULL, NULL, NULL, 7, 0.00, 0, 'TEST_REGION_CODE_8', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_8', 'NEW', 0, 'TEST_STRATEGY_VERSION_8', 'QUEUE_1', 'TEST_OWNER_ID_8', 'TEST_OWNER_TYPE_', '2025-01-01 00:07:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_case` (`case_id`, `case_no`, `loan_contract_id`, `customer_id`, `apply_id`, `product_id`, `admin_case_id`, `overdue_days`, `overdue_amount`, `remaining_periods`, `region_code`, `risk_level`, `behavior_score`, `channel`, `case_status`, `priority`, `strategy_version`, `queue_code`, `owner_id`, `owner_type`, `assigned_time`, `next_follow_time`, `closed_time`, `version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009108, 'TEST_CREDIT_COLLECTION_CASE_9', 910000000000000008, 910000000000000008, NULL, NULL, NULL, 8, 0.00, 0, 'TEST_REGION_CODE_9', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_9', 'NEW', 0, 'TEST_STRATEGY_VERSION_9', 'QUEUE_1', 'TEST_OWNER_ID_9', 'TEST_OWNER_TYPE_', '2025-01-01 00:08:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_case` (`case_id`, `case_no`, `loan_contract_id`, `customer_id`, `apply_id`, `product_id`, `admin_case_id`, `overdue_days`, `overdue_amount`, `remaining_periods`, `region_code`, `risk_level`, `behavior_score`, `channel`, `case_status`, `priority`, `strategy_version`, `queue_code`, `owner_id`, `owner_type`, `assigned_time`, `next_follow_time`, `closed_time`, `version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009109, 'TEST_CREDIT_COLLECTION_CASE_10', 910000000000000009, 910000000000000009, NULL, NULL, NULL, 9, 0.00, 0, 'TEST_REGION_CODE_10', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_10', 'NEW', 0, 'TEST_STRATEGY_VERSION_10', 'QUEUE_1', 'TEST_OWNER_ID_10', 'TEST_OWNER_TYPE_', '2025-01-01 00:09:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- credit_collection_assignment (10 test rows)
INSERT INTO `credit_collection_assignment` (`assignment_id`, `case_id`, `assignment_type`, `from_owner_id`, `from_queue_code`, `to_owner_id`, `to_queue_code`, `to_owner_type`, `strategy_version`, `reason_code`, `reason`, `assigned_by`, `assigned_time`, `receipt_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009200, 910000000000000000, 'AUTO', 'TEST_FROM_OWNER_ID_1', 'TEST_FROM_QUEUE_CODE_1', 'TEST_TO_OWNER_ID_1', 'TEST_TO_QUEUE_CODE_1', 'INTERNAL', 'TEST_STRATEGY_VERSION_1', 'TEST_REASON_CODE_1', 'TEST_REASON_1', 'TEST_ASSIGNED_BY_1', '2025-01-01', 'TEST_RECEIPT_NO_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_assignment` (`assignment_id`, `case_id`, `assignment_type`, `from_owner_id`, `from_queue_code`, `to_owner_id`, `to_queue_code`, `to_owner_type`, `strategy_version`, `reason_code`, `reason`, `assigned_by`, `assigned_time`, `receipt_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009201, 910000000000000001, 'AUTO', 'TEST_FROM_OWNER_ID_2', 'TEST_FROM_QUEUE_CODE_2', 'TEST_TO_OWNER_ID_2', 'TEST_TO_QUEUE_CODE_2', 'INTERNAL', 'TEST_STRATEGY_VERSION_2', 'TEST_REASON_CODE_2', 'TEST_REASON_2', 'TEST_ASSIGNED_BY_2', '2025-01-02', 'TEST_RECEIPT_NO_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_assignment` (`assignment_id`, `case_id`, `assignment_type`, `from_owner_id`, `from_queue_code`, `to_owner_id`, `to_queue_code`, `to_owner_type`, `strategy_version`, `reason_code`, `reason`, `assigned_by`, `assigned_time`, `receipt_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009202, 910000000000000002, 'AUTO', 'TEST_FROM_OWNER_ID_3', 'TEST_FROM_QUEUE_CODE_3', 'TEST_TO_OWNER_ID_3', 'TEST_TO_QUEUE_CODE_3', 'INTERNAL', 'TEST_STRATEGY_VERSION_3', 'TEST_REASON_CODE_3', 'TEST_REASON_3', 'TEST_ASSIGNED_BY_3', '2025-01-03', 'TEST_RECEIPT_NO_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_assignment` (`assignment_id`, `case_id`, `assignment_type`, `from_owner_id`, `from_queue_code`, `to_owner_id`, `to_queue_code`, `to_owner_type`, `strategy_version`, `reason_code`, `reason`, `assigned_by`, `assigned_time`, `receipt_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009203, 910000000000000003, 'AUTO', 'TEST_FROM_OWNER_ID_4', 'TEST_FROM_QUEUE_CODE_4', 'TEST_TO_OWNER_ID_4', 'TEST_TO_QUEUE_CODE_4', 'INTERNAL', 'TEST_STRATEGY_VERSION_4', 'TEST_REASON_CODE_4', 'TEST_REASON_4', 'TEST_ASSIGNED_BY_4', '2025-01-04', 'TEST_RECEIPT_NO_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_assignment` (`assignment_id`, `case_id`, `assignment_type`, `from_owner_id`, `from_queue_code`, `to_owner_id`, `to_queue_code`, `to_owner_type`, `strategy_version`, `reason_code`, `reason`, `assigned_by`, `assigned_time`, `receipt_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009204, 910000000000000004, 'AUTO', 'TEST_FROM_OWNER_ID_5', 'TEST_FROM_QUEUE_CODE_5', 'TEST_TO_OWNER_ID_5', 'TEST_TO_QUEUE_CODE_5', 'INTERNAL', 'TEST_STRATEGY_VERSION_5', 'TEST_REASON_CODE_5', 'TEST_REASON_5', 'TEST_ASSIGNED_BY_5', '2025-01-05', 'TEST_RECEIPT_NO_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_assignment` (`assignment_id`, `case_id`, `assignment_type`, `from_owner_id`, `from_queue_code`, `to_owner_id`, `to_queue_code`, `to_owner_type`, `strategy_version`, `reason_code`, `reason`, `assigned_by`, `assigned_time`, `receipt_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009205, 910000000000000005, 'AUTO', 'TEST_FROM_OWNER_ID_6', 'TEST_FROM_QUEUE_CODE_6', 'TEST_TO_OWNER_ID_6', 'TEST_TO_QUEUE_CODE_6', 'INTERNAL', 'TEST_STRATEGY_VERSION_6', 'TEST_REASON_CODE_6', 'TEST_REASON_6', 'TEST_ASSIGNED_BY_6', '2025-01-06', 'TEST_RECEIPT_NO_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_assignment` (`assignment_id`, `case_id`, `assignment_type`, `from_owner_id`, `from_queue_code`, `to_owner_id`, `to_queue_code`, `to_owner_type`, `strategy_version`, `reason_code`, `reason`, `assigned_by`, `assigned_time`, `receipt_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009206, 910000000000000006, 'AUTO', 'TEST_FROM_OWNER_ID_7', 'TEST_FROM_QUEUE_CODE_7', 'TEST_TO_OWNER_ID_7', 'TEST_TO_QUEUE_CODE_7', 'INTERNAL', 'TEST_STRATEGY_VERSION_7', 'TEST_REASON_CODE_7', 'TEST_REASON_7', 'TEST_ASSIGNED_BY_7', '2025-01-07', 'TEST_RECEIPT_NO_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_assignment` (`assignment_id`, `case_id`, `assignment_type`, `from_owner_id`, `from_queue_code`, `to_owner_id`, `to_queue_code`, `to_owner_type`, `strategy_version`, `reason_code`, `reason`, `assigned_by`, `assigned_time`, `receipt_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009207, 910000000000000007, 'AUTO', 'TEST_FROM_OWNER_ID_8', 'TEST_FROM_QUEUE_CODE_8', 'TEST_TO_OWNER_ID_8', 'TEST_TO_QUEUE_CODE_8', 'INTERNAL', 'TEST_STRATEGY_VERSION_8', 'TEST_REASON_CODE_8', 'TEST_REASON_8', 'TEST_ASSIGNED_BY_8', '2025-01-08', 'TEST_RECEIPT_NO_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_assignment` (`assignment_id`, `case_id`, `assignment_type`, `from_owner_id`, `from_queue_code`, `to_owner_id`, `to_queue_code`, `to_owner_type`, `strategy_version`, `reason_code`, `reason`, `assigned_by`, `assigned_time`, `receipt_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009208, 910000000000000008, 'AUTO', 'TEST_FROM_OWNER_ID_9', 'TEST_FROM_QUEUE_CODE_9', 'TEST_TO_OWNER_ID_9', 'TEST_TO_QUEUE_CODE_9', 'INTERNAL', 'TEST_STRATEGY_VERSION_9', 'TEST_REASON_CODE_9', 'TEST_REASON_9', 'TEST_ASSIGNED_BY_9', '2025-01-09', 'TEST_RECEIPT_NO_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_assignment` (`assignment_id`, `case_id`, `assignment_type`, `from_owner_id`, `from_queue_code`, `to_owner_id`, `to_queue_code`, `to_owner_type`, `strategy_version`, `reason_code`, `reason`, `assigned_by`, `assigned_time`, `receipt_no`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009209, 910000000000000009, 'AUTO', 'TEST_FROM_OWNER_ID_10', 'TEST_FROM_QUEUE_CODE_10', 'TEST_TO_OWNER_ID_10', 'TEST_TO_QUEUE_CODE_10', 'INTERNAL', 'TEST_STRATEGY_VERSION_10', 'TEST_REASON_CODE_10', 'TEST_REASON_10', 'TEST_ASSIGNED_BY_10', '2025-01-10', 'TEST_RECEIPT_NO_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- credit_collection_promise (10 test rows)
INSERT INTO `credit_collection_promise` (`promise_id`, `promise_no`, `case_id`, `loan_contract_id`, `customer_id`, `promise_date`, `promise_amount`, `currency`, `contact_channel`, `promise_status`, `collector_id`, `kept_time`, `broken_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009300, 'TEST_CREDIT_COLLECTION_PROMISE_1', 910000000000000000, 910000000000000000, 910000000000000000, '2025-01-01', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_promise` (`promise_id`, `promise_no`, `case_id`, `loan_contract_id`, `customer_id`, `promise_date`, `promise_amount`, `currency`, `contact_channel`, `promise_status`, `collector_id`, `kept_time`, `broken_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009301, 'TEST_CREDIT_COLLECTION_PROMISE_2', 910000000000000001, 910000000000000001, 910000000000000001, '2025-01-02', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_promise` (`promise_id`, `promise_no`, `case_id`, `loan_contract_id`, `customer_id`, `promise_date`, `promise_amount`, `currency`, `contact_channel`, `promise_status`, `collector_id`, `kept_time`, `broken_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009302, 'TEST_CREDIT_COLLECTION_PROMISE_3', 910000000000000002, 910000000000000002, 910000000000000002, '2025-01-03', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_promise` (`promise_id`, `promise_no`, `case_id`, `loan_contract_id`, `customer_id`, `promise_date`, `promise_amount`, `currency`, `contact_channel`, `promise_status`, `collector_id`, `kept_time`, `broken_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009303, 'TEST_CREDIT_COLLECTION_PROMISE_4', 910000000000000003, 910000000000000003, 910000000000000003, '2025-01-04', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_promise` (`promise_id`, `promise_no`, `case_id`, `loan_contract_id`, `customer_id`, `promise_date`, `promise_amount`, `currency`, `contact_channel`, `promise_status`, `collector_id`, `kept_time`, `broken_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009304, 'TEST_CREDIT_COLLECTION_PROMISE_5', 910000000000000004, 910000000000000004, 910000000000000004, '2025-01-05', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_promise` (`promise_id`, `promise_no`, `case_id`, `loan_contract_id`, `customer_id`, `promise_date`, `promise_amount`, `currency`, `contact_channel`, `promise_status`, `collector_id`, `kept_time`, `broken_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009305, 'TEST_CREDIT_COLLECTION_PROMISE_6', 910000000000000005, 910000000000000005, 910000000000000005, '2025-01-06', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_promise` (`promise_id`, `promise_no`, `case_id`, `loan_contract_id`, `customer_id`, `promise_date`, `promise_amount`, `currency`, `contact_channel`, `promise_status`, `collector_id`, `kept_time`, `broken_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009306, 'TEST_CREDIT_COLLECTION_PROMISE_7', 910000000000000006, 910000000000000006, 910000000000000006, '2025-01-07', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_promise` (`promise_id`, `promise_no`, `case_id`, `loan_contract_id`, `customer_id`, `promise_date`, `promise_amount`, `currency`, `contact_channel`, `promise_status`, `collector_id`, `kept_time`, `broken_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009307, 'TEST_CREDIT_COLLECTION_PROMISE_8', 910000000000000007, 910000000000000007, 910000000000000007, '2025-01-08', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_promise` (`promise_id`, `promise_no`, `case_id`, `loan_contract_id`, `customer_id`, `promise_date`, `promise_amount`, `currency`, `contact_channel`, `promise_status`, `collector_id`, `kept_time`, `broken_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009308, 'TEST_CREDIT_COLLECTION_PROMISE_9', 910000000000000008, 910000000000000008, 910000000000000008, '2025-01-09', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_collection_promise` (`promise_id`, `promise_no`, `case_id`, `loan_contract_id`, `customer_id`, `promise_date`, `promise_amount`, `currency`, `contact_channel`, `promise_status`, `collector_id`, `kept_time`, `broken_time`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009309, 'TEST_CREDIT_COLLECTION_PROMISE_10', 910000000000000009, 910000000000000009, 910000000000000009, '2025-01-10', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- credit_behavior_event (10 test rows)
INSERT INTO `credit_behavior_event` (`event_id`, `event_no`, `batch_no`, `apply_id`, `customer_id`, `session_id`, `event_type`, `page_code`, `field_code`, `event_time`, `received_time`, `client_time`, `device_id_hash`, `ip_hash`, `attributes_json`, `consent_id`, `source_platform`, `sdk_version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009400, 'TEST_CREDIT_BEHAVIOR_EVENT_1', 'TEST_BATCH_NO_1', NULL, NULL, 'TEST_SESSION_ID_1', 'APP_FORM', 'TEST_PAGE_CODE_1', 'TEST_FIELD_CODE_1', '2025-01-01', '2025-01-01', '2025-01-01 00:00:00', 'TEST_DEVICE_ID_HASH_1', 'TEST_IP_HASH_1', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_behavior_event` (`event_id`, `event_no`, `batch_no`, `apply_id`, `customer_id`, `session_id`, `event_type`, `page_code`, `field_code`, `event_time`, `received_time`, `client_time`, `device_id_hash`, `ip_hash`, `attributes_json`, `consent_id`, `source_platform`, `sdk_version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009401, 'TEST_CREDIT_BEHAVIOR_EVENT_2', 'TEST_BATCH_NO_2', NULL, NULL, 'TEST_SESSION_ID_2', 'APP_FORM', 'TEST_PAGE_CODE_2', 'TEST_FIELD_CODE_2', '2025-01-02', '2025-01-02', '2025-01-01 00:01:00', 'TEST_DEVICE_ID_HASH_2', 'TEST_IP_HASH_2', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_behavior_event` (`event_id`, `event_no`, `batch_no`, `apply_id`, `customer_id`, `session_id`, `event_type`, `page_code`, `field_code`, `event_time`, `received_time`, `client_time`, `device_id_hash`, `ip_hash`, `attributes_json`, `consent_id`, `source_platform`, `sdk_version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009402, 'TEST_CREDIT_BEHAVIOR_EVENT_3', 'TEST_BATCH_NO_3', NULL, NULL, 'TEST_SESSION_ID_3', 'APP_FORM', 'TEST_PAGE_CODE_3', 'TEST_FIELD_CODE_3', '2025-01-03', '2025-01-03', '2025-01-01 00:02:00', 'TEST_DEVICE_ID_HASH_3', 'TEST_IP_HASH_3', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_behavior_event` (`event_id`, `event_no`, `batch_no`, `apply_id`, `customer_id`, `session_id`, `event_type`, `page_code`, `field_code`, `event_time`, `received_time`, `client_time`, `device_id_hash`, `ip_hash`, `attributes_json`, `consent_id`, `source_platform`, `sdk_version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009403, 'TEST_CREDIT_BEHAVIOR_EVENT_4', 'TEST_BATCH_NO_4', NULL, NULL, 'TEST_SESSION_ID_4', 'APP_FORM', 'TEST_PAGE_CODE_4', 'TEST_FIELD_CODE_4', '2025-01-04', '2025-01-04', '2025-01-01 00:03:00', 'TEST_DEVICE_ID_HASH_4', 'TEST_IP_HASH_4', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_behavior_event` (`event_id`, `event_no`, `batch_no`, `apply_id`, `customer_id`, `session_id`, `event_type`, `page_code`, `field_code`, `event_time`, `received_time`, `client_time`, `device_id_hash`, `ip_hash`, `attributes_json`, `consent_id`, `source_platform`, `sdk_version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009404, 'TEST_CREDIT_BEHAVIOR_EVENT_5', 'TEST_BATCH_NO_5', NULL, NULL, 'TEST_SESSION_ID_5', 'APP_FORM', 'TEST_PAGE_CODE_5', 'TEST_FIELD_CODE_5', '2025-01-05', '2025-01-05', '2025-01-01 00:04:00', 'TEST_DEVICE_ID_HASH_5', 'TEST_IP_HASH_5', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_behavior_event` (`event_id`, `event_no`, `batch_no`, `apply_id`, `customer_id`, `session_id`, `event_type`, `page_code`, `field_code`, `event_time`, `received_time`, `client_time`, `device_id_hash`, `ip_hash`, `attributes_json`, `consent_id`, `source_platform`, `sdk_version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009405, 'TEST_CREDIT_BEHAVIOR_EVENT_6', 'TEST_BATCH_NO_6', NULL, NULL, 'TEST_SESSION_ID_6', 'APP_FORM', 'TEST_PAGE_CODE_6', 'TEST_FIELD_CODE_6', '2025-01-06', '2025-01-06', '2025-01-01 00:05:00', 'TEST_DEVICE_ID_HASH_6', 'TEST_IP_HASH_6', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_behavior_event` (`event_id`, `event_no`, `batch_no`, `apply_id`, `customer_id`, `session_id`, `event_type`, `page_code`, `field_code`, `event_time`, `received_time`, `client_time`, `device_id_hash`, `ip_hash`, `attributes_json`, `consent_id`, `source_platform`, `sdk_version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009406, 'TEST_CREDIT_BEHAVIOR_EVENT_7', 'TEST_BATCH_NO_7', NULL, NULL, 'TEST_SESSION_ID_7', 'APP_FORM', 'TEST_PAGE_CODE_7', 'TEST_FIELD_CODE_7', '2025-01-07', '2025-01-07', '2025-01-01 00:06:00', 'TEST_DEVICE_ID_HASH_7', 'TEST_IP_HASH_7', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_behavior_event` (`event_id`, `event_no`, `batch_no`, `apply_id`, `customer_id`, `session_id`, `event_type`, `page_code`, `field_code`, `event_time`, `received_time`, `client_time`, `device_id_hash`, `ip_hash`, `attributes_json`, `consent_id`, `source_platform`, `sdk_version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009407, 'TEST_CREDIT_BEHAVIOR_EVENT_8', 'TEST_BATCH_NO_8', NULL, NULL, 'TEST_SESSION_ID_8', 'APP_FORM', 'TEST_PAGE_CODE_8', 'TEST_FIELD_CODE_8', '2025-01-08', '2025-01-08', '2025-01-01 00:07:00', 'TEST_DEVICE_ID_HASH_8', 'TEST_IP_HASH_8', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_behavior_event` (`event_id`, `event_no`, `batch_no`, `apply_id`, `customer_id`, `session_id`, `event_type`, `page_code`, `field_code`, `event_time`, `received_time`, `client_time`, `device_id_hash`, `ip_hash`, `attributes_json`, `consent_id`, `source_platform`, `sdk_version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009408, 'TEST_CREDIT_BEHAVIOR_EVENT_9', 'TEST_BATCH_NO_9', NULL, NULL, 'TEST_SESSION_ID_9', 'APP_FORM', 'TEST_PAGE_CODE_9', 'TEST_FIELD_CODE_9', '2025-01-09', '2025-01-09', '2025-01-01 00:08:00', 'TEST_DEVICE_ID_HASH_9', 'TEST_IP_HASH_9', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_behavior_event` (`event_id`, `event_no`, `batch_no`, `apply_id`, `customer_id`, `session_id`, `event_type`, `page_code`, `field_code`, `event_time`, `received_time`, `client_time`, `device_id_hash`, `ip_hash`, `attributes_json`, `consent_id`, `source_platform`, `sdk_version`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009409, 'TEST_CREDIT_BEHAVIOR_EVENT_10', 'TEST_BATCH_NO_10', NULL, NULL, 'TEST_SESSION_ID_10', 'APP_FORM', 'TEST_PAGE_CODE_10', 'TEST_FIELD_CODE_10', '2025-01-10', '2025-01-10', '2025-01-01 00:09:00', 'TEST_DEVICE_ID_HASH_10', 'TEST_IP_HASH_10', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- credit_risk_step_up (10 test rows)
INSERT INTO `credit_risk_step_up` (`step_up_id`, `step_up_no`, `request_id`, `decision_id`, `apply_id`, `customer_id`, `risk_disposition_code`, `verification_type`, `verification_order_id`, `attempt_limit`, `attempt_count`, `step_up_status`, `required_flag`, `earliest_disburse_time`, `expire_time`, `completed_time`, `result_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009500, 'TEST_CREDIT_RISK_STEP_UP_1', 'TEST_CREDIT_RISK_STEP_UP_1', 910000000000000000, 910000000000000000, 910000000000000000, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:00:00', '2026-01-01 00:00:00', '2025-01-01 00:00:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_risk_step_up` (`step_up_id`, `step_up_no`, `request_id`, `decision_id`, `apply_id`, `customer_id`, `risk_disposition_code`, `verification_type`, `verification_order_id`, `attempt_limit`, `attempt_count`, `step_up_status`, `required_flag`, `earliest_disburse_time`, `expire_time`, `completed_time`, `result_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009501, 'TEST_CREDIT_RISK_STEP_UP_2', 'TEST_CREDIT_RISK_STEP_UP_2', 910000000000000001, 910000000000000001, 910000000000000001, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:01:00', '2026-01-02 00:00:00', '2025-01-01 00:01:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_risk_step_up` (`step_up_id`, `step_up_no`, `request_id`, `decision_id`, `apply_id`, `customer_id`, `risk_disposition_code`, `verification_type`, `verification_order_id`, `attempt_limit`, `attempt_count`, `step_up_status`, `required_flag`, `earliest_disburse_time`, `expire_time`, `completed_time`, `result_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009502, 'TEST_CREDIT_RISK_STEP_UP_3', 'TEST_CREDIT_RISK_STEP_UP_3', 910000000000000002, 910000000000000002, 910000000000000002, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:02:00', '2026-01-03 00:00:00', '2025-01-01 00:02:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_risk_step_up` (`step_up_id`, `step_up_no`, `request_id`, `decision_id`, `apply_id`, `customer_id`, `risk_disposition_code`, `verification_type`, `verification_order_id`, `attempt_limit`, `attempt_count`, `step_up_status`, `required_flag`, `earliest_disburse_time`, `expire_time`, `completed_time`, `result_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009503, 'TEST_CREDIT_RISK_STEP_UP_4', 'TEST_CREDIT_RISK_STEP_UP_4', 910000000000000003, 910000000000000003, 910000000000000003, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:03:00', '2026-01-04 00:00:00', '2025-01-01 00:03:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_risk_step_up` (`step_up_id`, `step_up_no`, `request_id`, `decision_id`, `apply_id`, `customer_id`, `risk_disposition_code`, `verification_type`, `verification_order_id`, `attempt_limit`, `attempt_count`, `step_up_status`, `required_flag`, `earliest_disburse_time`, `expire_time`, `completed_time`, `result_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009504, 'TEST_CREDIT_RISK_STEP_UP_5', 'TEST_CREDIT_RISK_STEP_UP_5', 910000000000000004, 910000000000000004, 910000000000000004, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:04:00', '2026-01-05 00:00:00', '2025-01-01 00:04:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_risk_step_up` (`step_up_id`, `step_up_no`, `request_id`, `decision_id`, `apply_id`, `customer_id`, `risk_disposition_code`, `verification_type`, `verification_order_id`, `attempt_limit`, `attempt_count`, `step_up_status`, `required_flag`, `earliest_disburse_time`, `expire_time`, `completed_time`, `result_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009505, 'TEST_CREDIT_RISK_STEP_UP_6', 'TEST_CREDIT_RISK_STEP_UP_6', 910000000000000005, 910000000000000005, 910000000000000005, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:05:00', '2026-01-06 00:00:00', '2025-01-01 00:05:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_risk_step_up` (`step_up_id`, `step_up_no`, `request_id`, `decision_id`, `apply_id`, `customer_id`, `risk_disposition_code`, `verification_type`, `verification_order_id`, `attempt_limit`, `attempt_count`, `step_up_status`, `required_flag`, `earliest_disburse_time`, `expire_time`, `completed_time`, `result_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009506, 'TEST_CREDIT_RISK_STEP_UP_7', 'TEST_CREDIT_RISK_STEP_UP_7', 910000000000000006, 910000000000000006, 910000000000000006, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:06:00', '2026-01-07 00:00:00', '2025-01-01 00:06:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_risk_step_up` (`step_up_id`, `step_up_no`, `request_id`, `decision_id`, `apply_id`, `customer_id`, `risk_disposition_code`, `verification_type`, `verification_order_id`, `attempt_limit`, `attempt_count`, `step_up_status`, `required_flag`, `earliest_disburse_time`, `expire_time`, `completed_time`, `result_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009507, 'TEST_CREDIT_RISK_STEP_UP_8', 'TEST_CREDIT_RISK_STEP_UP_8', 910000000000000007, 910000000000000007, 910000000000000007, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:07:00', '2026-01-08 00:00:00', '2025-01-01 00:07:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_risk_step_up` (`step_up_id`, `step_up_no`, `request_id`, `decision_id`, `apply_id`, `customer_id`, `risk_disposition_code`, `verification_type`, `verification_order_id`, `attempt_limit`, `attempt_count`, `step_up_status`, `required_flag`, `earliest_disburse_time`, `expire_time`, `completed_time`, `result_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009508, 'TEST_CREDIT_RISK_STEP_UP_9', 'TEST_CREDIT_RISK_STEP_UP_9', 910000000000000008, 910000000000000008, 910000000000000008, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:08:00', '2026-01-09 00:00:00', '2025-01-01 00:08:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO `credit_risk_step_up` (`step_up_id`, `step_up_no`, `request_id`, `decision_id`, `apply_id`, `customer_id`, `risk_disposition_code`, `verification_type`, `verification_order_id`, `attempt_limit`, `attempt_count`, `step_up_status`, `required_flag`, `earliest_disburse_time`, `expire_time`, `completed_time`, `result_json`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`, `del_flag`) VALUES (910000000000009509, 'TEST_CREDIT_RISK_STEP_UP_10', 'TEST_CREDIT_RISK_STEP_UP_10', 910000000000000009, 910000000000000009, 910000000000000009, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:09:00', '2026-01-10 00:00:00', '2025-01-01 00:09:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

COMMIT;

-- 版本化催收分案策略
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

-- 新增表测试数据（每表 10 条）
INSERT INTO `credit_collection_assign_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `version_no`) VALUES (924000000000001001, 'TEST_COLLECTION_STRATEGY_01', '测试分案策略01', 'V1');
INSERT INTO `credit_collection_assign_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `version_no`) VALUES (924000000000001002, 'TEST_COLLECTION_STRATEGY_02', '测试分案策略02', 'V1');
INSERT INTO `credit_collection_assign_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `version_no`) VALUES (924000000000001003, 'TEST_COLLECTION_STRATEGY_03', '测试分案策略03', 'V1');
INSERT INTO `credit_collection_assign_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `version_no`) VALUES (924000000000001004, 'TEST_COLLECTION_STRATEGY_04', '测试分案策略04', 'V1');
INSERT INTO `credit_collection_assign_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `version_no`) VALUES (924000000000001005, 'TEST_COLLECTION_STRATEGY_05', '测试分案策略05', 'V1');
INSERT INTO `credit_collection_assign_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `version_no`) VALUES (924000000000001006, 'TEST_COLLECTION_STRATEGY_06', '测试分案策略06', 'V1');
INSERT INTO `credit_collection_assign_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `version_no`) VALUES (924000000000001007, 'TEST_COLLECTION_STRATEGY_07', '测试分案策略07', 'V1');
INSERT INTO `credit_collection_assign_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `version_no`) VALUES (924000000000001008, 'TEST_COLLECTION_STRATEGY_08', '测试分案策略08', 'V1');
INSERT INTO `credit_collection_assign_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `version_no`) VALUES (924000000000001009, 'TEST_COLLECTION_STRATEGY_09', '测试分案策略09', 'V1');
INSERT INTO `credit_collection_assign_strategy` (`strategy_id`, `strategy_code`, `strategy_name`, `version_no`) VALUES (924000000000001010, 'TEST_COLLECTION_STRATEGY_10', '测试分案策略10', 'V1');
INSERT INTO `credit_collection_contact_task` (`task_id`, `task_no`, `request_no`, `customer_id`, `channel`, `recipient_hash`, `scheduled_time`) VALUES (925000000000001001, 'TEST_CONTACT_TASK_01', 'TEST_CONTACT_REQ_01', 925000000000001001, 'SMS', 'HASH_01', '2025-01-01 00:00:00');
INSERT INTO `credit_collection_contact_task` (`task_id`, `task_no`, `request_no`, `customer_id`, `channel`, `recipient_hash`, `scheduled_time`) VALUES (925000000000001002, 'TEST_CONTACT_TASK_02', 'TEST_CONTACT_REQ_02', 925000000000001002, 'SMS', 'HASH_02', '2025-01-01 00:00:00');
INSERT INTO `credit_collection_contact_task` (`task_id`, `task_no`, `request_no`, `customer_id`, `channel`, `recipient_hash`, `scheduled_time`) VALUES (925000000000001003, 'TEST_CONTACT_TASK_03', 'TEST_CONTACT_REQ_03', 925000000000001003, 'SMS', 'HASH_03', '2025-01-01 00:00:00');
INSERT INTO `credit_collection_contact_task` (`task_id`, `task_no`, `request_no`, `customer_id`, `channel`, `recipient_hash`, `scheduled_time`) VALUES (925000000000001004, 'TEST_CONTACT_TASK_04', 'TEST_CONTACT_REQ_04', 925000000000001004, 'SMS', 'HASH_04', '2025-01-01 00:00:00');
INSERT INTO `credit_collection_contact_task` (`task_id`, `task_no`, `request_no`, `customer_id`, `channel`, `recipient_hash`, `scheduled_time`) VALUES (925000000000001005, 'TEST_CONTACT_TASK_05', 'TEST_CONTACT_REQ_05', 925000000000001005, 'SMS', 'HASH_05', '2025-01-01 00:00:00');
INSERT INTO `credit_collection_contact_task` (`task_id`, `task_no`, `request_no`, `customer_id`, `channel`, `recipient_hash`, `scheduled_time`) VALUES (925000000000001006, 'TEST_CONTACT_TASK_06', 'TEST_CONTACT_REQ_06', 925000000000001006, 'SMS', 'HASH_06', '2025-01-01 00:00:00');
INSERT INTO `credit_collection_contact_task` (`task_id`, `task_no`, `request_no`, `customer_id`, `channel`, `recipient_hash`, `scheduled_time`) VALUES (925000000000001007, 'TEST_CONTACT_TASK_07', 'TEST_CONTACT_REQ_07', 925000000000001007, 'SMS', 'HASH_07', '2025-01-01 00:00:00');
INSERT INTO `credit_collection_contact_task` (`task_id`, `task_no`, `request_no`, `customer_id`, `channel`, `recipient_hash`, `scheduled_time`) VALUES (925000000000001008, 'TEST_CONTACT_TASK_08', 'TEST_CONTACT_REQ_08', 925000000000001008, 'SMS', 'HASH_08', '2025-01-01 00:00:00');
INSERT INTO `credit_collection_contact_task` (`task_id`, `task_no`, `request_no`, `customer_id`, `channel`, `recipient_hash`, `scheduled_time`) VALUES (925000000000001009, 'TEST_CONTACT_TASK_09', 'TEST_CONTACT_REQ_09', 925000000000001009, 'SMS', 'HASH_09', '2025-01-01 00:00:00');
INSERT INTO `credit_collection_contact_task` (`task_id`, `task_no`, `request_no`, `customer_id`, `channel`, `recipient_hash`, `scheduled_time`) VALUES (925000000000001010, 'TEST_CONTACT_TASK_10', 'TEST_CONTACT_REQ_10', 925000000000001010, 'SMS', 'HASH_10', '2025-01-01 00:00:00');
INSERT INTO `credit_collection_contact_consent` (`consent_id`, `customer_id`, `channel`, `consent_status`) VALUES (926000000000001001, 926000000000001001, 'SMS', 'ACTIVE');
INSERT INTO `credit_collection_contact_consent` (`consent_id`, `customer_id`, `channel`, `consent_status`) VALUES (926000000000001002, 926000000000001002, 'SMS', 'ACTIVE');
INSERT INTO `credit_collection_contact_consent` (`consent_id`, `customer_id`, `channel`, `consent_status`) VALUES (926000000000001003, 926000000000001003, 'SMS', 'ACTIVE');
INSERT INTO `credit_collection_contact_consent` (`consent_id`, `customer_id`, `channel`, `consent_status`) VALUES (926000000000001004, 926000000000001004, 'SMS', 'ACTIVE');
INSERT INTO `credit_collection_contact_consent` (`consent_id`, `customer_id`, `channel`, `consent_status`) VALUES (926000000000001005, 926000000000001005, 'SMS', 'ACTIVE');
INSERT INTO `credit_collection_contact_consent` (`consent_id`, `customer_id`, `channel`, `consent_status`) VALUES (926000000000001006, 926000000000001006, 'SMS', 'ACTIVE');
INSERT INTO `credit_collection_contact_consent` (`consent_id`, `customer_id`, `channel`, `consent_status`) VALUES (926000000000001007, 926000000000001007, 'SMS', 'ACTIVE');
INSERT INTO `credit_collection_contact_consent` (`consent_id`, `customer_id`, `channel`, `consent_status`) VALUES (926000000000001008, 926000000000001008, 'SMS', 'ACTIVE');
INSERT INTO `credit_collection_contact_consent` (`consent_id`, `customer_id`, `channel`, `consent_status`) VALUES (926000000000001009, 926000000000001009, 'SMS', 'ACTIVE');
INSERT INTO `credit_collection_contact_consent` (`consent_id`, `customer_id`, `channel`, `consent_status`) VALUES (926000000000001010, 926000000000001010, 'SMS', 'ACTIVE');
