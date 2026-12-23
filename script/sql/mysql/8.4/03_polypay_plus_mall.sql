-- ============================================================
-- FolyPay-Plus full rebuild | dialect: mysql 8.4.9
-- Physical database: polypay_plus_mall
-- Logical module(s): ry-mall
-- DESTRUCTIVE / 破坏性初始化：会删除本脚本管理的全部对象及数据，然后从零重建。
-- 仅用于从零初始化；不可作为保留存量数据的升级脚本。执行前必须备份并连接正确目标库。
-- This rebuild script is intentionally destructive. It does not preserve existing data.
-- 使用 mysql --default-character-set=utf8mb4 连接声明目标库后执行。
-- ============================================================

-- 1. Reset managed objects
DROP TABLE IF EXISTS `mall_purchase_process`;
DROP TABLE IF EXISTS `mall_visit_pass`;
DROP TABLE IF EXISTS `mall_store_visit`;
DROP TABLE IF EXISTS `mall_purchase_process_event`;
DROP TABLE IF EXISTS `mall_collection_order`;
DROP TABLE IF EXISTS `mall_collection_refund`;
DROP TABLE IF EXISTS `mall_purchase_order_request`;
DROP TABLE IF EXISTS `mall_purchase_outbox`;
DROP TABLE IF EXISTS `mall_fulfillment_profile`;
DROP TABLE IF EXISTS `mall_order_delivery`;
DROP TABLE IF EXISTS `store_upload_ticket`;
DROP TABLE IF EXISTS `store_upload_session`;
DROP TABLE IF EXISTS `store_outbox`;
DROP TABLE IF EXISTS `store_order_request`;
DROP TABLE IF EXISTS `store_operation_audit`;
DROP TABLE IF EXISTS `store_evidence`;
DROP TABLE IF EXISTS `store_employee_store`;
DROP TABLE IF EXISTS `store_employee`;
DROP TABLE IF EXISTS `store_delivery_request`;
DROP TABLE IF EXISTS `mall_store`;
DROP TABLE IF EXISTS `mall_promotion_goods`;
DROP TABLE IF EXISTS `mall_promotion`;
DROP TABLE IF EXISTS `mall_order_item`;
DROP TABLE IF EXISTS `mall_order`;
DROP TABLE IF EXISTS `mall_member`;
DROP TABLE IF EXISTS `mall_installment_submission`;
DROP TABLE IF EXISTS `mall_installment_draft`;
DROP TABLE IF EXISTS `mall_goods`;
DROP TABLE IF EXISTS `mall_foal_sync_checkpoint`;
DROP TABLE IF EXISTS `mall_foal_reconcile_difference`;
DROP TABLE IF EXISTS `mall_foal_outbox_event`;
DROP TABLE IF EXISTS `mall_foal_inbound_event`;
DROP TABLE IF EXISTS `mall_foal_external_mapping`;
DROP TABLE IF EXISTS `mall_foal_channel_request`;
DROP TABLE IF EXISTS `mall_category`;
DROP TABLE IF EXISTS `mall_banner`;

-- 2. Final tables and indexes
CREATE TABLE `mall_banner` (
  `banner_id` BIGINT NOT NULL COMMENT '轮播图ID',
  `title_es` VARCHAR(128) DEFAULT '' COMMENT '西班牙语标题',
  `title_zh` VARCHAR(128) DEFAULT '' COMMENT '中文标题',
  `title_en` VARCHAR(128) DEFAULT '' COMMENT '英文标题',
  `image_oss_id` BIGINT NOT NULL COMMENT '图片OSS文件编号',
  `target_type` VARCHAR(16) DEFAULT 'NONE' COMMENT '点击动作(NONE无 GOODS商品详情 PROMOTION促销活动 URL外部地址)',
  `target_value` VARCHAR(255) DEFAULT '' COMMENT '点击目标值(商品ID/活动ID/地址)',
  `sort_order` INT DEFAULT 0 COMMENT '显示顺序(越小越靠前)',
  `status` VARCHAR(16) DEFAULT 'ENABLE' COMMENT '状态(ENABLE启用 DISABLE停用)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`banner_id`),
  KEY `idx_mall_banner_status` (`status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='轮播图表';
CREATE TABLE `mall_category` (
  `category_id` BIGINT NOT NULL COMMENT '分类ID',
  `parent_id` BIGINT DEFAULT 0 COMMENT '上级分类ID(0为一级分类,最多两级)',
  `name_es` VARCHAR(64) DEFAULT '' COMMENT '西班牙语分类名(必填)',
  `name_zh` VARCHAR(64) DEFAULT '' COMMENT '中文分类名',
  `name_en` VARCHAR(64) DEFAULT '' COMMENT '英文分类名',
  `icon_oss_id` BIGINT COMMENT '分类图标OSS文件编号',
  `sort_order` INT DEFAULT 0 COMMENT '显示顺序(越小越靠前)',
  `status` VARCHAR(16) DEFAULT 'ENABLE' COMMENT '状态(ENABLE启用 DISABLE停用)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`category_id`),
  KEY `idx_mall_category_parent` (`parent_id`, `status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='商品分类表';
CREATE TABLE `mall_foal_channel_request` (
  `request_pk` BIGINT NOT NULL,
  `request_id` VARCHAR(128) NOT NULL,
  `operation` VARCHAR(32) NOT NULL,
  `internal_order_no` VARCHAR(64) NOT NULL,
  `external_order_no` VARCHAR(128),
  `customer_no` VARCHAR(128),
  `store_no` VARCHAR(128),
  `request_payload` MEDIUMTEXT,
  `payload_hash` CHAR(64) NOT NULL,
  `status` VARCHAR(24) NOT NULL,
  `attempt_count` INT NOT NULL DEFAULT 0,
  `trace_id` VARCHAR(192),
  `cost_ms` BIGINT,
  `error_category` VARCHAR(64),
  `recovery_status` VARCHAR(32),
  `channel_status` INT,
  `event_time` DATETIME(3),
  `next_retry_time` DATETIME(3),
  `version` INT NOT NULL DEFAULT 0,
  `create_dept` BIGINT,
  `create_by` BIGINT,
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `update_by` BIGINT,
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`request_pk`),
  KEY `idx_mall_foal_request_internal` (`internal_order_no`, `operation`),
  KEY `idx_mall_foal_request_event` (`operation`, `event_time`),
  UNIQUE KEY `uk_mall_foal_request_external` (`operation`, `external_order_no`),
  UNIQUE KEY `uk_mall_foal_request_biz` (`operation`, `request_id`),
  KEY `idx_mall_foal_request_recovery` (`status`, `next_retry_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='FOAL本地请求事实及查单恢复';
CREATE TABLE `mall_foal_external_mapping` (
  `mapping_id` BIGINT NOT NULL,
  `mapping_type` VARCHAR(32) NOT NULL,
  `external_id` VARCHAR(128) NOT NULL,
  `internal_id` VARCHAR(128),
  `owner_system` VARCHAR(16) NOT NULL,
  `payload_data` MEDIUMTEXT,
  `payload_hash` CHAR(64),
  `external_updated_time` VARCHAR(64),
  `sync_version` VARCHAR(64),
  `last_event_time` DATETIME(3),
  `create_dept` BIGINT,
  `create_by` BIGINT,
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `update_by` BIGINT,
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`mapping_id`),
  UNIQUE KEY `uk_mall_foal_mapping_external` (`mapping_type`, `external_id`),
  UNIQUE KEY `uk_mall_foal_mapping_internal` (`mapping_type`, `internal_id`),
  KEY `idx_mall_foal_mapping_sync` (`mapping_type`, `sync_version`),
  KEY `idx_mall_foal_mapping_owner` (`owner_system`, `internal_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='FOAL外部标识与内部映射';
CREATE TABLE `mall_foal_inbound_event` (
  `event_pk` BIGINT NOT NULL,
  `event_id` VARCHAR(128) NOT NULL,
  `nonce` VARCHAR(128) NOT NULL,
  `channel_code` VARCHAR(64) NOT NULL,
  `event_type` VARCHAR(64) NOT NULL,
  `event_timestamp` BIGINT NOT NULL,
  `received_time` DATETIME(3) NOT NULL,
  `order_no` VARCHAR(128) NOT NULL,
  `vin` VARCHAR(32),
  `owner_system` VARCHAR(16) NOT NULL,
  `status` VARCHAR(32) NOT NULL,
  `payload_data` MEDIUMTEXT,
  `payload_hash` CHAR(64) NOT NULL,
  `error_reason` VARCHAR(128),
  `version` INT NOT NULL DEFAULT 0,
  `create_dept` BIGINT,
  `create_by` BIGINT,
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `update_by` BIGINT,
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`event_pk`),
  UNIQUE KEY `uk_mall_foal_event_id` (`event_id`),
  UNIQUE KEY `uk_mall_foal_event_nonce` (`channel_code`, `nonce`),
  KEY `idx_mall_foal_event_order` (`order_no`, `event_timestamp`),
  KEY `idx_mall_foal_event_exception` (`status`, `received_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='FOAL入站事件防重归属和异常队列';
CREATE TABLE `mall_foal_outbox_event` (
  `outbox_id` BIGINT NOT NULL,
  `event_id` VARCHAR(256) NOT NULL,
  `event_type` VARCHAR(64) NOT NULL,
  `order_no` VARCHAR(128) NOT NULL,
  `request_id` VARCHAR(128) NOT NULL,
  `payload_data` MEDIUMTEXT,
  `payload_hash` CHAR(64) NOT NULL,
  `status` VARCHAR(24) NOT NULL,
  `retry_count` INT NOT NULL DEFAULT 0,
  `max_retry_count` INT NOT NULL DEFAULT 20,
  `next_retry_time` DATETIME(3),
  `last_attempt_time` DATETIME(3),
  `published_time` DATETIME(3),
  `cost_ms` BIGINT,
  `last_error` VARCHAR(128),
  `version` INT NOT NULL DEFAULT 0,
  `create_dept` BIGINT,
  `create_by` BIGINT,
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `update_by` BIGINT,
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`outbox_id`),
  UNIQUE KEY `uk_mall_foal_outbox_event` (`event_id`),
  KEY `idx_mall_foal_outbox_order` (`order_no`, `event_type`),
  KEY `idx_mall_foal_outbox_retry` (`status`, `next_retry_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='FOAL签约和交付通知Outbox';
CREATE TABLE `mall_foal_reconcile_difference` (
  `difference_id` BIGINT NOT NULL,
  `business_date` DATE NOT NULL,
  `zone_id` VARCHAR(64) NOT NULL,
  `difference_type` VARCHAR(64) NOT NULL,
  `order_no` VARCHAR(128) NOT NULL,
  `external_evidence` MEDIUMTEXT,
  `snapshot_hash` CHAR(64) NOT NULL,
  `status` VARCHAR(32) NOT NULL,
  `resolution` VARCHAR(1024),
  `operator_name` VARCHAR(128),
  `recovery_request_id` VARCHAR(128),
  `create_dept` BIGINT,
  `create_by` BIGINT,
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `update_by` BIGINT,
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`difference_id`),
  KEY `idx_mall_foal_reconcile_order` (`order_no`, `business_date`),
  KEY `idx_mall_foal_reconcile_status` (`status`, `business_date`),
  UNIQUE KEY `uk_mall_foal_reconcile_snapshot` (`business_date`, `difference_type`, `order_no`, `snapshot_hash`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='FOAL按业务日对账差异和恢复证据';
CREATE TABLE `mall_foal_sync_checkpoint` (
  `checkpoint_id` BIGINT NOT NULL,
  `sync_type` VARCHAR(32) NOT NULL,
  `sync_version` VARCHAR(64) NOT NULL,
  `consistent_version` VARCHAR(64),
  `next_page` INT NOT NULL DEFAULT 1,
  `status` VARCHAR(24) NOT NULL,
  `window_start` DATETIME(3),
  `window_end` DATETIME(3),
  `checkpoint_time` DATETIME(3),
  `last_success_time` DATETIME(3),
  `item_count` BIGINT NOT NULL DEFAULT 0,
  `last_error` VARCHAR(128),
  `create_dept` BIGINT,
  `create_by` BIGINT,
  `create_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `update_by` BIGINT,
  `update_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`checkpoint_id`),
  UNIQUE KEY `uk_mall_foal_checkpoint_type` (`sync_type`),
  KEY `idx_mall_foal_checkpoint_status` (`status`, `checkpoint_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='FOAL增量同步检查点和最后一致版本';
CREATE TABLE `mall_goods` (
  `goods_id` BIGINT NOT NULL COMMENT '商品ID',
  `category_id` BIGINT NOT NULL COMMENT '所属分类ID',
  `goods_code` VARCHAR(64) DEFAULT '' COMMENT '商品编码(唯一)',
  `brand` VARCHAR(64) DEFAULT '' COMMENT '品牌',
  `model` VARCHAR(128) DEFAULT '' COMMENT '型号',
  `name_es` VARCHAR(128) DEFAULT '' COMMENT '西班牙语商品名(必填)',
  `name_zh` VARCHAR(128) DEFAULT '' COMMENT '中文商品名',
  `name_en` VARCHAR(128) DEFAULT '' COMMENT '英文商品名',
  `description_es` TEXT COMMENT '西班牙语商品描述',
  `description_zh` TEXT COMMENT '中文商品描述',
  `description_en` TEXT COMMENT '英文商品描述',
  `price` DECIMAL(18,2) DEFAULT 0.00 COMMENT '售价(含增值税)',
  `original_price` DECIMAL(18,2) COMMENT '划线价(仅用于展示折扣,不低于售价)',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种(默认MXN)',
  `stock_quantity` INT DEFAULT 0 COMMENT '库存数量(商品总库存,不按门店区分)',
  `warranty_months` INT DEFAULT 0 COMMENT '保修月数',
  `cover_oss_id` BIGINT NOT NULL COMMENT '封面图OSS文件编号',
  `image_oss_ids` VARCHAR(500) DEFAULT '' COMMENT '详情图OSS文件编号(逗号分隔)',
  `status` VARCHAR(16) DEFAULT 'OFF_SHELF' COMMENT '上架状态(ON_SHELF上架 OFF_SHELF下架)',
  `is_hot` CHAR(1) DEFAULT '0' COMMENT '是否热门商品(0否 1是)',
  `sort_order` INT DEFAULT 0 COMMENT '显示顺序(越小越靠前)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`goods_id`),
  KEY `idx_mall_goods_code` (`goods_code`),
  KEY `idx_mall_goods_category` (`category_id`, `status`, `sort_order`),
  KEY `idx_mall_goods_hot` (`is_hot`, `status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='商品表';
CREATE TABLE `mall_installment_draft` (
  `draft_id` BIGINT NOT NULL COMMENT '草稿ID',
  `order_id` BIGINT NOT NULL COMMENT '商城订单ID',
  `user_id` BIGINT NOT NULL COMMENT '下单客户账号ID',
  `section` VARCHAR(32) NOT NULL COMMENT '草稿分步(PERSONAL/ADDRESS/EMPLOYMENT/CONTACTS/BANK/DOCUMENTS/CONSENTS)',
  `content` LONGTEXT NOT NULL COMMENT '分步JSON密文,空内容不得覆盖非空内容',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本,首次保存为1',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `del_flag` CHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`draft_id`),
  UNIQUE KEY `uk_mall_installment_draft` (`order_id`, `user_id`, `section`),
  KEY `idx_mall_installment_draft_user` (`user_id`, `order_id`, `update_time`),
  CONSTRAINT `ck_mall_installment_draft_version` CHECK (version >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='商城客户分期分步草稿表';
CREATE TABLE `mall_installment_submission` (
  `submission_id` BIGINT NOT NULL COMMENT '提交记录ID',
  `order_id` BIGINT NOT NULL COMMENT '商城订单ID',
  `order_no` VARCHAR(32) NOT NULL COMMENT '商城订单编号',
  `user_id` BIGINT NOT NULL COMMENT '下单客户账号ID',
  `request_id` VARCHAR(64) NOT NULL COMMENT '客户端请求流水号,与订单号组成幂等键',
  `credit_apply_no` VARCHAR(64) NOT NULL COMMENT '原授信申请编号,禁止创建第二份申请',
  `request_payload` LONGTEXT NOT NULL COMMENT '原始进件报文密文,用于原报文关联和超时恢复',
  `payload_hash` CHAR(64) NOT NULL COMMENT '原始进件报文SHA-256,用于拒绝同键不同报文',
  `status` VARCHAR(16) NOT NULL COMMENT '提交状态(PENDING/ACCEPTED/PROCESSING/REJECTED/UNKNOWN)',
  `result_payload` TEXT COMMENT 'credit受理回执摘要,不含敏感原始报文',
  `result_message` VARCHAR(500) COMMENT '脱敏结果或错误摘要',
  `accepted_time` DATETIME COMMENT '首次正式受理时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  PRIMARY KEY (`submission_id`),
  KEY `idx_mall_installment_submit_apply` (`credit_apply_no`, `status`),
  UNIQUE KEY `uk_mall_installment_submit_req` (`order_no`, `request_id`),
  KEY `idx_mall_installment_submit_owner` (`order_id`, `user_id`, `status`, `submission_id`),
  CONSTRAINT `ck_mall_installment_submit_version` CHECK (version >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='商城客户正式资料提交幂等记录表';
CREATE TABLE `mall_member` (
  `member_id` BIGINT NOT NULL COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '客户账号ID(关联sys_user.user_id)',
  `lang` VARCHAR(8) DEFAULT 'es' COMMENT '界面语言(es西班牙语 zh中文 en英文)',
  `default_store_id` BIGINT COMMENT '常用门店ID',
  `last_latitude` DECIMAL(10,7) COMMENT '最近一次定位纬度',
  `last_longitude` DECIMAL(11,7) COMMENT '最近一次定位经度',
  `last_locate_time` DATETIME COMMENT '最近一次定位时间',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`member_id`),
  UNIQUE KEY `uk_mall_member_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='客户商城偏好表';
CREATE TABLE `mall_order` (
  `order_id` BIGINT NOT NULL COMMENT '订单ID',
  `order_no` VARCHAR(32) DEFAULT '' COMMENT '订单编号(唯一)',
  `pickup_code` VARCHAR(16) DEFAULT '' COMMENT '取货码(到店出示,唯一)',
  `user_id` BIGINT NOT NULL COMMENT '下单客户账号ID',
  `store_id` BIGINT NOT NULL COMMENT '自提门店ID',
  `store_name_es` VARCHAR(128) DEFAULT '' COMMENT '下单时西班牙语门店名(冗余)',
  `store_name_zh` VARCHAR(128) DEFAULT '' COMMENT '下单时中文门店名(冗余)',
  `store_name_en` VARCHAR(128) DEFAULT '' COMMENT '下单时英文门店名(冗余)',
  `contact_name` VARCHAR(64) DEFAULT '' COMMENT '联系人姓名',
  `contact_phone` VARCHAR(20) DEFAULT '' COMMENT '联系电话(含+52国家码)',
  `total_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '应付总金额(含增值税)',
  `iva_rate` DECIMAL(5,2) DEFAULT 16.00 COMMENT '增值税率IVA(百分比,取自自提门店)',
  `iva_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '增值税额IVA',
  `subtotal_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '税前金额',
  `currency` CHAR(3) DEFAULT 'MXN' COMMENT '币种(默认MXN)',
  `invoice_required` CHAR(1) DEFAULT '0' COMMENT '是否需要发票CFDI(0否 1是)',
  `invoice_rfc` VARCHAR(13) DEFAULT '' COMMENT '发票购方税号RFC',
  `invoice_name` VARCHAR(255) DEFAULT '' COMMENT '发票购方名称',
  `invoice_tax_regime` VARCHAR(8) DEFAULT '' COMMENT '发票购方税务身份(SAT税务身份代码)',
  `invoice_postal_code` VARCHAR(10) DEFAULT '' COMMENT '发票购方税务地址邮编',
  `pay_type` VARCHAR(32) DEFAULT 'CASH_ON_PICKUP' COMMENT '支付方式(CASH_ON_PICKUP到店付款,为分期预留)',
  `status` VARCHAR(16) DEFAULT 'UNPAID' COMMENT '订单状态(UNPAID待付款 COMPLETED已完成 CANCELLED已取消)',
  `finish_time` DATETIME COMMENT '完成时间',
  `cancel_time` DATETIME COMMENT '取消时间',
  `cancel_by` VARCHAR(16) DEFAULT '' COMMENT '取消方(CUSTOMER客户 ADMIN后台)',
  `cancel_reason` VARCHAR(255) DEFAULT '' COMMENT '取消原因',
  `user_remark` VARCHAR(500) DEFAULT '' COMMENT '客户下单留言',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  `down_payment_status` VARCHAR(24) DEFAULT 'NOT_STARTED' COMMENT '首付状态(NOT_STARTED/WAIT_PAY/PROCESSING/UNKNOWN/SUCCESS/FAILED/EXPIRED)',
  `down_payment_payment_no` VARCHAR(64) DEFAULT NULL COMMENT '最近首付支付单号',
  `down_payment_channel` VARCHAR(32) DEFAULT NULL COMMENT '首付渠道',
  `down_payment_paid_time` DATETIME(3) DEFAULT NULL COMMENT '首付最终成功时间',
  `down_payment_receipt_amount` DECIMAL(18,2) DEFAULT NULL COMMENT '首付渠道实收金额',
  `credit_cancel_request_id` VARCHAR(64) DEFAULT '' COMMENT '信贷取消请求编号(取消重试保持不变)',
  `credit_cancel_status` VARCHAR(16) DEFAULT '' COMMENT '信贷取消处理状态(PENDING/SUCCESS/REJECTED)',
  `down_payment` DECIMAL(18,2) DEFAULT 0.00 COMMENT '首付金额(分期,含增值税)',
  `installment_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '分期金额(商品价格减首付,含增值税)',
  `installment_term` INT DEFAULT 0 COMMENT '分期期数',
  `credit_apply_no` VARCHAR(64) DEFAULT '' COMMENT '授信申请编号',
  `credit_contract_no` VARCHAR(64) DEFAULT '' COMMENT '授信合同编号',
  `bill_no` VARCHAR(64) DEFAULT '' COMMENT '借据编号',
  `loan_request_id` VARCHAR(64) DEFAULT NULL COMMENT '用信请求编号(交付重试保持不变)',
  `deliver_time` DATETIME DEFAULT NULL COMMENT '门店交付确认时间',
  `repay_start_time` DATETIME DEFAULT NULL COMMENT '最终放款成功/还款开始时间',
  `loan_result_message` VARCHAR(500) DEFAULT '' COMMENT '最近用信结果或失败原因',
  `source` VARCHAR(16) DEFAULT 'CUSTOMER' COMMENT '订单来源',
  `employee_id` BIGINT DEFAULT NULL COMMENT '代客下单员工',
  `store_request_id` VARCHAR(64) DEFAULT NULL COMMENT '门店稳定请求号',
  `vehicle_vin` VARCHAR(17) DEFAULT NULL COMMENT '订单约定车辆VIN',
  PRIMARY KEY (`order_id`),
  KEY `idx_mall_order_bill_no` (`bill_no`),
  KEY `idx_mall_order_credit_apply` (`credit_apply_no`),
  KEY `idx_mall_order_loan_request` (`loan_request_id`),
  UNIQUE KEY `uk_mall_order_no` (`order_no`),
  UNIQUE KEY `uk_mall_order_pickup_code` (`pickup_code`),
  KEY `idx_mall_order_status` (`status`),
  KEY `idx_mall_order_down_payment` (`down_payment_status`, `down_payment_payment_no`),
  KEY `idx_mall_order_credit_cancel` (`status`, `credit_cancel_status`),
  KEY `idx_mall_order_store` (`store_id`, `status`),
  UNIQUE KEY `uk_mall_order_store_request` (`store_id`, `store_request_id`),
  KEY `idx_mall_order_user` (`user_id`, `status`),
  KEY `idx_mall_order_store_employee` (`store_id`, `employee_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='订单表';
CREATE TABLE `mall_order_item` (
  `order_item_id` BIGINT NOT NULL COMMENT '订单明细ID',
  `order_id` BIGINT NOT NULL COMMENT '订单ID',
  `goods_id` BIGINT NOT NULL COMMENT '商品ID',
  `goods_name_es` VARCHAR(128) DEFAULT '' COMMENT '下单时西班牙语商品名(冗余)',
  `goods_name_zh` VARCHAR(128) DEFAULT '' COMMENT '下单时中文商品名(冗余)',
  `goods_name_en` VARCHAR(128) DEFAULT '' COMMENT '下单时英文商品名(冗余)',
  `image_oss_id` BIGINT COMMENT '下单时商品封面图OSS文件编号',
  `price` DECIMAL(18,2) DEFAULT 0.00 COMMENT '下单时单价(含增值税)',
  `quantity` INT DEFAULT 0 COMMENT '购买数量',
  `subtotal_amount` DECIMAL(18,2) DEFAULT 0.00 COMMENT '小计金额(含增值税,等于单价乘以数量)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`order_item_id`),
  KEY `idx_mall_order_item_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='订单明细表';
CREATE TABLE `mall_promotion` (
  `promotion_id` BIGINT NOT NULL COMMENT '促销活动ID',
  `title_es` VARCHAR(128) DEFAULT '' COMMENT '西班牙语活动标题(必填)',
  `title_zh` VARCHAR(128) DEFAULT '' COMMENT '中文活动标题',
  `title_en` VARCHAR(128) DEFAULT '' COMMENT '英文活动标题',
  `description_es` VARCHAR(1000) DEFAULT '' COMMENT '西班牙语活动描述',
  `description_zh` VARCHAR(1000) DEFAULT '' COMMENT '中文活动描述',
  `description_en` VARCHAR(1000) DEFAULT '' COMMENT '英文活动描述',
  `cover_oss_id` BIGINT NOT NULL COMMENT '封面图OSS文件编号',
  `start_time` DATETIME NOT NULL COMMENT '活动开始时间(墨西哥城时间)',
  `end_time` DATETIME NOT NULL COMMENT '活动结束时间(墨西哥城时间,须晚于开始时间)',
  `sort_order` INT DEFAULT 0 COMMENT '显示顺序(越小越靠前)',
  `status` VARCHAR(16) DEFAULT 'ENABLE' COMMENT '状态(ENABLE启用 DISABLE停用)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`promotion_id`),
  KEY `idx_mall_promotion_time` (`status`, `start_time`, `end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='促销活动表';
CREATE TABLE `mall_promotion_goods` (
  `promotion_goods_id` BIGINT NOT NULL COMMENT '主键',
  `promotion_id` BIGINT NOT NULL COMMENT '促销活动ID',
  `goods_id` BIGINT NOT NULL COMMENT '商品ID',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  PRIMARY KEY (`promotion_goods_id`),
  UNIQUE KEY `uk_mall_promotion_goods` (`promotion_id`, `goods_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='促销活动商品关联表';
CREATE TABLE `mall_store` (
  `store_id` BIGINT NOT NULL COMMENT '门店ID',
  `name_es` VARCHAR(128) DEFAULT '' COMMENT '西班牙语门店名(必填)',
  `name_zh` VARCHAR(128) DEFAULT '' COMMENT '中文门店名',
  `name_en` VARCHAR(128) DEFAULT '' COMMENT '英文门店名',
  `phone` VARCHAR(20) DEFAULT '' COMMENT '联系电话(含+52国家码)',
  `whatsapp` VARCHAR(20) DEFAULT '' COMMENT '即时通讯号码(WhatsApp,含+52国家码)',
  `business_hours` VARCHAR(255) DEFAULT '' COMMENT '营业时间',
  `state` VARCHAR(64) DEFAULT '' COMMENT '州(必填)',
  `municipality` VARCHAR(64) DEFAULT '' COMMENT '市/区(必填,城市筛选用)',
  `colonia` VARCHAR(64) DEFAULT '' COMMENT '社区',
  `street` VARCHAR(128) DEFAULT '' COMMENT '街道(必填)',
  `num_exterior` VARCHAR(16) DEFAULT '' COMMENT '门牌号(外)',
  `num_interior` VARCHAR(16) DEFAULT '' COMMENT '门牌号(内)',
  `postal_code` VARCHAR(10) DEFAULT '' COMMENT '邮编CP',
  `address_reference` VARCHAR(255) DEFAULT '' COMMENT '参考地标',
  `latitude` DECIMAL(10,7) NOT NULL COMMENT '纬度(-90至90)',
  `longitude` DECIMAL(11,7) NOT NULL COMMENT '经度(-180至180)',
  `iva_rate` DECIMAL(5,2) DEFAULT 16.00 COMMENT '适用增值税率IVA(百分比,默认16,边境优惠地区可为8)',
  `support_pickup` CHAR(1) DEFAULT '1' COMMENT '是否支持到店自提(0否 1是)',
  `status` VARCHAR(16) DEFAULT 'ENABLE' COMMENT '状态(ENABLE启用 DISABLE停用)',
  `sort_order` INT DEFAULT 0 COMMENT '显示顺序(越小越靠前)',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志(0存在 1删除)',
  PRIMARY KEY (`store_id`),
  KEY `idx_mall_store_municipality` (`status`, `municipality`),
  KEY `idx_mall_store_postal_code` (`status`, `postal_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='门店表';
CREATE TABLE `store_delivery_request` (
  `delivery_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `store_id` BIGINT NOT NULL,
  `employee_id` BIGINT NOT NULL,
  `delivery_request_id` VARCHAR(64) NOT NULL,
  `evidence_version` INT NOT NULL,
  `before_status` VARCHAR(32) NOT NULL,
  `current_status` VARCHAR(32) NOT NULL,
  `loan_request_id` VARCHAR(64) NOT NULL,
  `recovery_reason` VARCHAR(100) DEFAULT NULL,
  `version` INT NOT NULL DEFAULT 0,
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`delivery_id`),
  UNIQUE KEY `uk_store_delivery_request_id` (`delivery_request_id`),
  KEY `idx_store_delivery_recovery` (`current_status`, `delivery_id`),
  UNIQUE KEY `uk_store_delivery_order_request` (`order_id`, `delivery_request_id`),
  KEY `idx_store_delivery_store` (`store_id`, `employee_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='交付请求与恢复状态';
CREATE TABLE `store_employee` (
  `employee_id` BIGINT NOT NULL,
  `username` VARCHAR(64) NOT NULL,
  `password_hash` VARCHAR(100) NOT NULL,
  `employee_name` VARCHAR(100) NOT NULL,
  `status` VARCHAR(16) NOT NULL,
  `channel` VARCHAR(16) NOT NULL DEFAULT 'INTERNAL',
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`employee_id`),
  UNIQUE KEY `uk_store_employee_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='内部门店员工';
CREATE TABLE `store_employee_store` (
  `mapping_id` BIGINT NOT NULL,
  `employee_id` BIGINT NOT NULL,
  `store_id` BIGINT NOT NULL,
  `status` VARCHAR(16) NOT NULL,
  `permissions` VARCHAR(500) NOT NULL DEFAULT '',
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`mapping_id`),
  UNIQUE KEY `uk_store_employee_store` (`employee_id`, `store_id`),
  KEY `idx_store_employee_store_store` (`store_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='员工门店授权';
CREATE TABLE `store_evidence` (
  `evidence_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `version` INT NOT NULL,
  `previous_version` INT DEFAULT NULL,
  `status` VARCHAR(16) NOT NULL,
  `vin` VARCHAR(17) DEFAULT NULL,
  `emergency_contact_name` VARCHAR(100) DEFAULT NULL,
  `emergency_contact_phone` VARCHAR(32) DEFAULT NULL,
  `authorization_confirmed` TINYINT(1) NOT NULL DEFAULT 0,
  `images_json` TEXT,
  `confirmation_token_hash` CHAR(64) DEFAULT NULL,
  `correction_reason` VARCHAR(500) DEFAULT NULL,
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`evidence_id`),
  UNIQUE KEY `uk_store_evidence_version` (`order_id`, `version`),
  KEY `idx_store_evidence_order` (`order_id`, `status`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='不可变交付证据版本';
CREATE TABLE `store_operation_audit` (
  `audit_id` BIGINT NOT NULL,
  `employee_id` BIGINT DEFAULT NULL,
  `store_id` BIGINT DEFAULT NULL,
  `order_id` BIGINT DEFAULT NULL,
  `request_id` VARCHAR(64) DEFAULT NULL,
  `action` VARCHAR(40) NOT NULL,
  `evidence_version` INT DEFAULT NULL,
  `before_status` VARCHAR(32) DEFAULT NULL,
  `after_status` VARCHAR(32) DEFAULT NULL,
  `recovery_reason` VARCHAR(100) DEFAULT NULL,
  `detail` VARCHAR(500) DEFAULT NULL,
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`audit_id`),
  KEY `idx_store_audit_request` (`request_id`),
  KEY `idx_store_audit_order` (`order_id`, `create_time`),
  KEY `idx_store_audit_employee` (`employee_id`, `store_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='门店操作审计';
CREATE TABLE `store_order_request` (
  `request_pk` BIGINT NOT NULL,
  `request_id` VARCHAR(64) NOT NULL,
  `employee_id` BIGINT NOT NULL,
  `store_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `source` VARCHAR(16) NOT NULL,
  `payload_hash` CHAR(64) NOT NULL,
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`request_pk`),
  UNIQUE KEY `uk_store_order_request_order` (`order_id`),
  KEY `idx_store_order_employee` (`employee_id`, `store_id`),
  UNIQUE KEY `uk_store_order_request` (`store_id`, `request_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='代客下单幂等请求';
CREATE TABLE `store_outbox` (
  `outbox_id` BIGINT NOT NULL,
  `event_id` VARCHAR(100) NOT NULL,
  `order_id` BIGINT NOT NULL,
  `event_type` VARCHAR(32) NOT NULL,
  `payload` TEXT,
  `status` VARCHAR(16) NOT NULL,
  `attempts` INT NOT NULL DEFAULT 0,
  `next_retry_at` DATETIME DEFAULT NULL,
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`outbox_id`),
  UNIQUE KEY `uk_store_outbox_event` (`event_id`),
  KEY `idx_store_outbox_order` (`order_id`),
  KEY `idx_store_outbox_retry` (`status`, `next_retry_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='门店交付Outbox';
CREATE TABLE `store_upload_session` (
  `session_id` BIGINT NOT NULL,
  `ticket_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `session_hash` CHAR(64) NOT NULL,
  `status` VARCHAR(16) NOT NULL,
  `expire_at` DATETIME NOT NULL,
  `actions` VARCHAR(200) NOT NULL,
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`session_id`),
  UNIQUE KEY `uk_store_upload_session_hash` (`session_hash`),
  KEY `idx_store_upload_session_order` (`order_id`, `status`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='单订单短会上传会话';
CREATE TABLE `store_upload_ticket` (
  `ticket_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `store_id` BIGINT NOT NULL,
  `ticket_hash` CHAR(64) NOT NULL,
  `generation` INT NOT NULL,
  `status` VARCHAR(16) NOT NULL,
  `expire_at` DATETIME NOT NULL,
  `redeemed_at` DATETIME DEFAULT NULL,
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`ticket_id`),
  UNIQUE KEY `uk_store_upload_ticket_hash` (`ticket_hash`),
  UNIQUE KEY `uk_store_upload_ticket_generation` (`order_id`, `generation`),
  KEY `idx_store_upload_ticket_order` (`order_id`, `status`),
  KEY `idx_store_upload_ticket_exchange` (`status`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='一次性上传凭证哈希';
-- 4. Business test data: exactly 10 deterministic rows per table
-- Rows use the reserved TEST ID range 910000000000000000+; no real customer data.
-- store_employee rows are DISABLE with an invalid placeholder credential.
-- mall_banner (10 test rows)
INSERT INTO `mall_banner` (`banner_id`, `image_oss_id`, `target_type`, `status`, `del_flag`) VALUES (910000000000004900, 1, 'NONE', 'ENABLE', '0');
INSERT INTO `mall_banner` (`banner_id`, `image_oss_id`, `target_type`, `status`, `del_flag`) VALUES (910000000000004901, 2, 'NONE', 'ENABLE', '0');
INSERT INTO `mall_banner` (`banner_id`, `image_oss_id`, `target_type`, `status`, `del_flag`) VALUES (910000000000004902, 3, 'NONE', 'ENABLE', '0');
INSERT INTO `mall_banner` (`banner_id`, `image_oss_id`, `target_type`, `status`, `del_flag`) VALUES (910000000000004903, 4, 'NONE', 'ENABLE', '0');
INSERT INTO `mall_banner` (`banner_id`, `image_oss_id`, `target_type`, `status`, `del_flag`) VALUES (910000000000004904, 5, 'NONE', 'ENABLE', '0');
INSERT INTO `mall_banner` (`banner_id`, `image_oss_id`, `target_type`, `status`, `del_flag`) VALUES (910000000000004905, 6, 'NONE', 'ENABLE', '0');
INSERT INTO `mall_banner` (`banner_id`, `image_oss_id`, `target_type`, `status`, `del_flag`) VALUES (910000000000004906, 7, 'NONE', 'ENABLE', '0');
INSERT INTO `mall_banner` (`banner_id`, `image_oss_id`, `target_type`, `status`, `del_flag`) VALUES (910000000000004907, 8, 'NONE', 'ENABLE', '0');
INSERT INTO `mall_banner` (`banner_id`, `image_oss_id`, `target_type`, `status`, `del_flag`) VALUES (910000000000004908, 9, 'NONE', 'ENABLE', '0');
INSERT INTO `mall_banner` (`banner_id`, `image_oss_id`, `target_type`, `status`, `del_flag`) VALUES (910000000000004909, 10, 'NONE', 'ENABLE', '0');

-- mall_category (10 test rows)
INSERT INTO `mall_category` (`category_id`, `name_es`, `name_zh`, `name_en`, `status`, `del_flag`) VALUES (910000000000005000, 'TEST_NAME_ES_1', 'TEST_NAME_ZH_1', 'TEST_NAME_EN_1', 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `name_es`, `name_zh`, `name_en`, `status`, `del_flag`) VALUES (910000000000005001, 'TEST_NAME_ES_2', 'TEST_NAME_ZH_2', 'TEST_NAME_EN_2', 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `name_es`, `name_zh`, `name_en`, `status`, `del_flag`) VALUES (910000000000005002, 'TEST_NAME_ES_3', 'TEST_NAME_ZH_3', 'TEST_NAME_EN_3', 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `name_es`, `name_zh`, `name_en`, `status`, `del_flag`) VALUES (910000000000005003, 'TEST_NAME_ES_4', 'TEST_NAME_ZH_4', 'TEST_NAME_EN_4', 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `name_es`, `name_zh`, `name_en`, `status`, `del_flag`) VALUES (910000000000005004, 'TEST_NAME_ES_5', 'TEST_NAME_ZH_5', 'TEST_NAME_EN_5', 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `name_es`, `name_zh`, `name_en`, `status`, `del_flag`) VALUES (910000000000005005, 'TEST_NAME_ES_6', 'TEST_NAME_ZH_6', 'TEST_NAME_EN_6', 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `name_es`, `name_zh`, `name_en`, `status`, `del_flag`) VALUES (910000000000005006, 'TEST_NAME_ES_7', 'TEST_NAME_ZH_7', 'TEST_NAME_EN_7', 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `name_es`, `name_zh`, `name_en`, `status`, `del_flag`) VALUES (910000000000005007, 'TEST_NAME_ES_8', 'TEST_NAME_ZH_8', 'TEST_NAME_EN_8', 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `name_es`, `name_zh`, `name_en`, `status`, `del_flag`) VALUES (910000000000005008, 'TEST_NAME_ES_9', 'TEST_NAME_ZH_9', 'TEST_NAME_EN_9', 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `name_es`, `name_zh`, `name_en`, `status`, `del_flag`) VALUES (910000000000005009, 'TEST_NAME_ES_10', 'TEST_NAME_ZH_10', 'TEST_NAME_EN_10', 'ENABLE', '0');

-- mall_foal_channel_request (10 test rows)
INSERT INTO `mall_foal_channel_request` (`request_pk`, `request_id`, `operation`, `internal_order_no`, `external_order_no`, `payload_hash`, `status`, `recovery_status`) VALUES (910000000000005100, 'TEST_REQUEST_ID_1', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_1', 'TEST_EXTERNAL_ORDER_NO_1', '85f2b1af0af3222ba7f774985b4cc507f50d83c812060ecfe85854c3031b9463', 'SUCCESS', 'STANDARD');
INSERT INTO `mall_foal_channel_request` (`request_pk`, `request_id`, `operation`, `internal_order_no`, `external_order_no`, `payload_hash`, `status`, `recovery_status`) VALUES (910000000000005101, 'TEST_REQUEST_ID_2', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_2', 'TEST_EXTERNAL_ORDER_NO_2', 'a53711f441a2070f0380a440574d6c3cdc530c612fd21e9e1231b8d141ec7f74', 'SUCCESS', 'STANDARD');
INSERT INTO `mall_foal_channel_request` (`request_pk`, `request_id`, `operation`, `internal_order_no`, `external_order_no`, `payload_hash`, `status`, `recovery_status`) VALUES (910000000000005102, 'TEST_REQUEST_ID_3', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_3', 'TEST_EXTERNAL_ORDER_NO_3', '3facdcd1483944ff98818a78eaf110f4a1a171e064bf89d70c84096c623a6527', 'SUCCESS', 'STANDARD');
INSERT INTO `mall_foal_channel_request` (`request_pk`, `request_id`, `operation`, `internal_order_no`, `external_order_no`, `payload_hash`, `status`, `recovery_status`) VALUES (910000000000005103, 'TEST_REQUEST_ID_4', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_4', 'TEST_EXTERNAL_ORDER_NO_4', '1e17a5541b55dcaa1bb08e185f481a2c05ce3df05f84b84f2f3529562897335b', 'SUCCESS', 'STANDARD');
INSERT INTO `mall_foal_channel_request` (`request_pk`, `request_id`, `operation`, `internal_order_no`, `external_order_no`, `payload_hash`, `status`, `recovery_status`) VALUES (910000000000005104, 'TEST_REQUEST_ID_5', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_5', 'TEST_EXTERNAL_ORDER_NO_5', '5ef9c10789def0e30f1278f9b7ba7a7eab9954905a9b1f17779753b748e58687', 'SUCCESS', 'STANDARD');
INSERT INTO `mall_foal_channel_request` (`request_pk`, `request_id`, `operation`, `internal_order_no`, `external_order_no`, `payload_hash`, `status`, `recovery_status`) VALUES (910000000000005105, 'TEST_REQUEST_ID_6', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_6', 'TEST_EXTERNAL_ORDER_NO_6', 'd3a1cfa5c2ce86608353acd7a329c8ec899dbeab201b1a347b52663f2ca4a230', 'SUCCESS', 'STANDARD');
INSERT INTO `mall_foal_channel_request` (`request_pk`, `request_id`, `operation`, `internal_order_no`, `external_order_no`, `payload_hash`, `status`, `recovery_status`) VALUES (910000000000005106, 'TEST_REQUEST_ID_7', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_7', 'TEST_EXTERNAL_ORDER_NO_7', '26f94889104e18fc23f5557078141190a076a2c93322446bf39afc1548afa805', 'SUCCESS', 'STANDARD');
INSERT INTO `mall_foal_channel_request` (`request_pk`, `request_id`, `operation`, `internal_order_no`, `external_order_no`, `payload_hash`, `status`, `recovery_status`) VALUES (910000000000005107, 'TEST_REQUEST_ID_8', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_8', 'TEST_EXTERNAL_ORDER_NO_8', '9e13e810718683a23afcc30367b0d3a3db6f5ee7ae5a234a04d755a757e4293b', 'SUCCESS', 'STANDARD');
INSERT INTO `mall_foal_channel_request` (`request_pk`, `request_id`, `operation`, `internal_order_no`, `external_order_no`, `payload_hash`, `status`, `recovery_status`) VALUES (910000000000005108, 'TEST_REQUEST_ID_9', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_9', 'TEST_EXTERNAL_ORDER_NO_9', '8e073110eb0e36fd63a3067e647445b68be963a79862b70b35cda1f132d3195d', 'SUCCESS', 'STANDARD');
INSERT INTO `mall_foal_channel_request` (`request_pk`, `request_id`, `operation`, `internal_order_no`, `external_order_no`, `payload_hash`, `status`, `recovery_status`) VALUES (910000000000005109, 'TEST_REQUEST_ID_10', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_10', 'TEST_EXTERNAL_ORDER_NO_10', 'e31be6d609645ff0e770d93985caef27a011c2a756d3519e4442b7601c1b9eb4', 'SUCCESS', 'STANDARD');

-- mall_foal_external_mapping (10 test rows)
INSERT INTO `mall_foal_external_mapping` (`mapping_id`, `mapping_type`, `external_id`, `internal_id`, `owner_system`) VALUES (910000000000005200, 'STANDARD', 'TEST_EXTERNAL_ID_1', 'TEST_INTERNAL_ID_1', 'T1_af2ce27f1047d');
INSERT INTO `mall_foal_external_mapping` (`mapping_id`, `mapping_type`, `external_id`, `internal_id`, `owner_system`) VALUES (910000000000005201, 'STANDARD', 'TEST_EXTERNAL_ID_2', 'TEST_INTERNAL_ID_2', 'T2_a360b2ef190bd');
INSERT INTO `mall_foal_external_mapping` (`mapping_id`, `mapping_type`, `external_id`, `internal_id`, `owner_system`) VALUES (910000000000005202, 'STANDARD', 'TEST_EXTERNAL_ID_3', 'TEST_INTERNAL_ID_3', 'T3_dd12931a443bd');
INSERT INTO `mall_foal_external_mapping` (`mapping_id`, `mapping_type`, `external_id`, `internal_id`, `owner_system`) VALUES (910000000000005203, 'STANDARD', 'TEST_EXTERNAL_ID_4', 'TEST_INTERNAL_ID_4', 'T4_24b409609181a');
INSERT INTO `mall_foal_external_mapping` (`mapping_id`, `mapping_type`, `external_id`, `internal_id`, `owner_system`) VALUES (910000000000005204, 'STANDARD', 'TEST_EXTERNAL_ID_5', 'TEST_INTERNAL_ID_5', 'T5_68cb91e460fa5');
INSERT INTO `mall_foal_external_mapping` (`mapping_id`, `mapping_type`, `external_id`, `internal_id`, `owner_system`) VALUES (910000000000005205, 'STANDARD', 'TEST_EXTERNAL_ID_6', 'TEST_INTERNAL_ID_6', 'T6_37445152439af');
INSERT INTO `mall_foal_external_mapping` (`mapping_id`, `mapping_type`, `external_id`, `internal_id`, `owner_system`) VALUES (910000000000005206, 'STANDARD', 'TEST_EXTERNAL_ID_7', 'TEST_INTERNAL_ID_7', 'T7_0a025e67a7178');
INSERT INTO `mall_foal_external_mapping` (`mapping_id`, `mapping_type`, `external_id`, `internal_id`, `owner_system`) VALUES (910000000000005207, 'STANDARD', 'TEST_EXTERNAL_ID_8', 'TEST_INTERNAL_ID_8', 'T8_63ac821dd4a2a');
INSERT INTO `mall_foal_external_mapping` (`mapping_id`, `mapping_type`, `external_id`, `internal_id`, `owner_system`) VALUES (910000000000005208, 'STANDARD', 'TEST_EXTERNAL_ID_9', 'TEST_INTERNAL_ID_9', 'T9_2f3f333cb6c93');
INSERT INTO `mall_foal_external_mapping` (`mapping_id`, `mapping_type`, `external_id`, `internal_id`, `owner_system`) VALUES (910000000000005209, 'STANDARD', 'TEST_EXTERNAL_ID_10', 'TEST_INTERNAL_ID_10', 'T10_88c733abba3a');

-- mall_foal_inbound_event (10 test rows)
INSERT INTO `mall_foal_inbound_event` (`event_pk`, `event_id`, `nonce`, `channel_code`, `event_type`, `event_timestamp`, `received_time`, `order_no`, `owner_system`, `status`, `payload_hash`) VALUES (910000000000005300, 'TEST_EVENT_ID_1', 'TEST_NONCE_1', 'TEST_CHANNEL_CODE_1', 'STANDARD', 1, '2026-01-01 00:00:00', 'TEST_ORDER_NO_1', 'T1_af2ce27f1047d', 'PROCESSED', 'd6f36010790e793e4326b9c35bbaa6068940dec94c0dc3a707c6e93e3b9d827f');
INSERT INTO `mall_foal_inbound_event` (`event_pk`, `event_id`, `nonce`, `channel_code`, `event_type`, `event_timestamp`, `received_time`, `order_no`, `owner_system`, `status`, `payload_hash`) VALUES (910000000000005301, 'TEST_EVENT_ID_2', 'TEST_NONCE_2', 'TEST_CHANNEL_CODE_2', 'STANDARD', 2, '2026-01-01 00:00:01', 'TEST_ORDER_NO_2', 'T2_a360b2ef190bd', 'PROCESSED', '498e56085193a930fe856d5f9a8b1c908b5f4bc95e5a8d025b620a37f7020a17');
INSERT INTO `mall_foal_inbound_event` (`event_pk`, `event_id`, `nonce`, `channel_code`, `event_type`, `event_timestamp`, `received_time`, `order_no`, `owner_system`, `status`, `payload_hash`) VALUES (910000000000005302, 'TEST_EVENT_ID_3', 'TEST_NONCE_3', 'TEST_CHANNEL_CODE_3', 'STANDARD', 3, '2026-01-01 00:00:02', 'TEST_ORDER_NO_3', 'T3_dd12931a443bd', 'PROCESSED', 'bf1e6757fde690e81bf88e6c0c6e5911b87bc5a42d208b838224cb0c6fca99e9');
INSERT INTO `mall_foal_inbound_event` (`event_pk`, `event_id`, `nonce`, `channel_code`, `event_type`, `event_timestamp`, `received_time`, `order_no`, `owner_system`, `status`, `payload_hash`) VALUES (910000000000005303, 'TEST_EVENT_ID_4', 'TEST_NONCE_4', 'TEST_CHANNEL_CODE_4', 'STANDARD', 4, '2026-01-01 00:00:03', 'TEST_ORDER_NO_4', 'T4_24b409609181a', 'PROCESSED', 'd87120999276de0248361b997ed20023db1500cb6024b62f0206b757b555d120');
INSERT INTO `mall_foal_inbound_event` (`event_pk`, `event_id`, `nonce`, `channel_code`, `event_type`, `event_timestamp`, `received_time`, `order_no`, `owner_system`, `status`, `payload_hash`) VALUES (910000000000005304, 'TEST_EVENT_ID_5', 'TEST_NONCE_5', 'TEST_CHANNEL_CODE_5', 'STANDARD', 5, '2026-01-01 00:00:04', 'TEST_ORDER_NO_5', 'T5_68cb91e460fa5', 'PROCESSED', '8981c1bf9cbb11a0b0fedad575d055b2d3a1a71ad232782be84a247e11b06098');
INSERT INTO `mall_foal_inbound_event` (`event_pk`, `event_id`, `nonce`, `channel_code`, `event_type`, `event_timestamp`, `received_time`, `order_no`, `owner_system`, `status`, `payload_hash`) VALUES (910000000000005305, 'TEST_EVENT_ID_6', 'TEST_NONCE_6', 'TEST_CHANNEL_CODE_6', 'STANDARD', 6, '2026-01-01 00:00:05', 'TEST_ORDER_NO_6', 'T6_37445152439af', 'PROCESSED', '4f8bb32093d68cae3f7c73322c2da2cb9223544d661d09383120544a21846caf');
INSERT INTO `mall_foal_inbound_event` (`event_pk`, `event_id`, `nonce`, `channel_code`, `event_type`, `event_timestamp`, `received_time`, `order_no`, `owner_system`, `status`, `payload_hash`) VALUES (910000000000005306, 'TEST_EVENT_ID_7', 'TEST_NONCE_7', 'TEST_CHANNEL_CODE_7', 'STANDARD', 7, '2026-01-01 00:00:06', 'TEST_ORDER_NO_7', 'T7_0a025e67a7178', 'PROCESSED', '523bb5529bd8c97bb76729651e49b457a90d431914b21d981b0a33535c2eff96');
INSERT INTO `mall_foal_inbound_event` (`event_pk`, `event_id`, `nonce`, `channel_code`, `event_type`, `event_timestamp`, `received_time`, `order_no`, `owner_system`, `status`, `payload_hash`) VALUES (910000000000005307, 'TEST_EVENT_ID_8', 'TEST_NONCE_8', 'TEST_CHANNEL_CODE_8', 'STANDARD', 8, '2026-01-01 00:00:07', 'TEST_ORDER_NO_8', 'T8_63ac821dd4a2a', 'PROCESSED', '051844d52c581c00a187a4c19763c1fc48b27e6955e97a2f5990f72b29e991c1');
INSERT INTO `mall_foal_inbound_event` (`event_pk`, `event_id`, `nonce`, `channel_code`, `event_type`, `event_timestamp`, `received_time`, `order_no`, `owner_system`, `status`, `payload_hash`) VALUES (910000000000005308, 'TEST_EVENT_ID_9', 'TEST_NONCE_9', 'TEST_CHANNEL_CODE_9', 'STANDARD', 9, '2026-01-01 00:00:08', 'TEST_ORDER_NO_9', 'T9_2f3f333cb6c93', 'PROCESSED', '164a8dfd476d6f6215bbb66229e2e4c463d2e07fcef93e3c1acc855df9cc7523');
INSERT INTO `mall_foal_inbound_event` (`event_pk`, `event_id`, `nonce`, `channel_code`, `event_type`, `event_timestamp`, `received_time`, `order_no`, `owner_system`, `status`, `payload_hash`) VALUES (910000000000005309, 'TEST_EVENT_ID_10', 'TEST_NONCE_10', 'TEST_CHANNEL_CODE_10', 'STANDARD', 10, '2026-01-01 00:00:09', 'TEST_ORDER_NO_10', 'T10_88c733abba3a', 'PROCESSED', 'ddd835bf79f1d9beeda7464c79276a89f18d2b66be4a667ea84b3d8fcc075e34');

-- mall_foal_outbox_event (10 test rows)
INSERT INTO `mall_foal_outbox_event` (`outbox_id`, `event_id`, `event_type`, `order_no`, `request_id`, `payload_hash`, `status`) VALUES (910000000000005400, 'TEST_EVENT_ID_1', 'STANDARD', 'TEST_ORDER_NO_1', 'TEST_REQUEST_ID_1', '9ab42d1258ef40a27ecbcee222168098e6b3a4796e80f7768c1b87eadffe1b24', 'PENDING');
INSERT INTO `mall_foal_outbox_event` (`outbox_id`, `event_id`, `event_type`, `order_no`, `request_id`, `payload_hash`, `status`) VALUES (910000000000005401, 'TEST_EVENT_ID_2', 'STANDARD', 'TEST_ORDER_NO_2', 'TEST_REQUEST_ID_2', '6a36eb80536ddcdeafdc0f3a3d38fa1c093e4da98b0c57c8ec5990ca92cc44cd', 'PENDING');
INSERT INTO `mall_foal_outbox_event` (`outbox_id`, `event_id`, `event_type`, `order_no`, `request_id`, `payload_hash`, `status`) VALUES (910000000000005402, 'TEST_EVENT_ID_3', 'STANDARD', 'TEST_ORDER_NO_3', 'TEST_REQUEST_ID_3', 'eec12c56df94d6054896547bd3544ee1078110f8d269e7d65c6b7baf8acfb914', 'PENDING');
INSERT INTO `mall_foal_outbox_event` (`outbox_id`, `event_id`, `event_type`, `order_no`, `request_id`, `payload_hash`, `status`) VALUES (910000000000005403, 'TEST_EVENT_ID_4', 'STANDARD', 'TEST_ORDER_NO_4', 'TEST_REQUEST_ID_4', '2aaca1b0912c1eb78ff2be6b75a1bbb5949575605abeb96eab793f1a31b2a696', 'PENDING');
INSERT INTO `mall_foal_outbox_event` (`outbox_id`, `event_id`, `event_type`, `order_no`, `request_id`, `payload_hash`, `status`) VALUES (910000000000005404, 'TEST_EVENT_ID_5', 'STANDARD', 'TEST_ORDER_NO_5', 'TEST_REQUEST_ID_5', '384e504eb03f2cb0543cde5504493192cbb9ee59d101eb86da1a8a265efc1b9f', 'PENDING');
INSERT INTO `mall_foal_outbox_event` (`outbox_id`, `event_id`, `event_type`, `order_no`, `request_id`, `payload_hash`, `status`) VALUES (910000000000005405, 'TEST_EVENT_ID_6', 'STANDARD', 'TEST_ORDER_NO_6', 'TEST_REQUEST_ID_6', 'fb550ce05977adcecd8a84c3c4055451a6c85520323b90004f637804173ee9c0', 'PENDING');
INSERT INTO `mall_foal_outbox_event` (`outbox_id`, `event_id`, `event_type`, `order_no`, `request_id`, `payload_hash`, `status`) VALUES (910000000000005406, 'TEST_EVENT_ID_7', 'STANDARD', 'TEST_ORDER_NO_7', 'TEST_REQUEST_ID_7', '5fd65b9fd3d83656d59a3bd362d0a8af793408df9be8943539a29ca27af04097', 'PENDING');
INSERT INTO `mall_foal_outbox_event` (`outbox_id`, `event_id`, `event_type`, `order_no`, `request_id`, `payload_hash`, `status`) VALUES (910000000000005407, 'TEST_EVENT_ID_8', 'STANDARD', 'TEST_ORDER_NO_8', 'TEST_REQUEST_ID_8', '20469bbe42f4d816a546c4cefa40505e7cd9e9aca7fe758f931a81417355917c', 'PENDING');
INSERT INTO `mall_foal_outbox_event` (`outbox_id`, `event_id`, `event_type`, `order_no`, `request_id`, `payload_hash`, `status`) VALUES (910000000000005408, 'TEST_EVENT_ID_9', 'STANDARD', 'TEST_ORDER_NO_9', 'TEST_REQUEST_ID_9', 'ad980d9610a6ad33f19d0ca1251029cec0e7d45b841179823fb507aae451ffdd', 'PENDING');
INSERT INTO `mall_foal_outbox_event` (`outbox_id`, `event_id`, `event_type`, `order_no`, `request_id`, `payload_hash`, `status`) VALUES (910000000000005409, 'TEST_EVENT_ID_10', 'STANDARD', 'TEST_ORDER_NO_10', 'TEST_REQUEST_ID_10', '83be3619af2002ec04621c90f88b1bd8a3c68f64dbe8a535dc99e136d7fc484d', 'PENDING');

-- mall_foal_reconcile_difference (10 test rows)
INSERT INTO `mall_foal_reconcile_difference` (`difference_id`, `business_date`, `zone_id`, `difference_type`, `order_no`, `snapshot_hash`, `status`) VALUES (910000000000005500, '2026-01-01', 'TEST_ZONE_ID_1', 'STANDARD', 'TEST_ORDER_NO_1', '16f6038d483d31bf63888f0bfdc412cc4201d1072833aaed768b78803d885ffa', 'OPEN');
INSERT INTO `mall_foal_reconcile_difference` (`difference_id`, `business_date`, `zone_id`, `difference_type`, `order_no`, `snapshot_hash`, `status`) VALUES (910000000000005501, '2025-12-31', 'TEST_ZONE_ID_2', 'STANDARD', 'TEST_ORDER_NO_2', 'a9cf793d6154ece967cf2ebd1b00bb87bd006a6592b91661e7dfc29054e06cdf', 'OPEN');
INSERT INTO `mall_foal_reconcile_difference` (`difference_id`, `business_date`, `zone_id`, `difference_type`, `order_no`, `snapshot_hash`, `status`) VALUES (910000000000005502, '2025-12-30', 'TEST_ZONE_ID_3', 'STANDARD', 'TEST_ORDER_NO_3', '6d9779c91f2781a483ea0c5b6d05846d180bc3f4064b101e338368153dfdad2b', 'OPEN');
INSERT INTO `mall_foal_reconcile_difference` (`difference_id`, `business_date`, `zone_id`, `difference_type`, `order_no`, `snapshot_hash`, `status`) VALUES (910000000000005503, '2025-12-29', 'TEST_ZONE_ID_4', 'STANDARD', 'TEST_ORDER_NO_4', 'dabe66de9a52b3f9db2ddd60c78a8955e39074bdf4d7f3e16c3a70a85d2e804a', 'OPEN');
INSERT INTO `mall_foal_reconcile_difference` (`difference_id`, `business_date`, `zone_id`, `difference_type`, `order_no`, `snapshot_hash`, `status`) VALUES (910000000000005504, '2025-12-28', 'TEST_ZONE_ID_5', 'STANDARD', 'TEST_ORDER_NO_5', 'ff6ec860f0238a78beb27eb44007fca4dc9d01a6f5e5e26302a9f735cec410eb', 'OPEN');
INSERT INTO `mall_foal_reconcile_difference` (`difference_id`, `business_date`, `zone_id`, `difference_type`, `order_no`, `snapshot_hash`, `status`) VALUES (910000000000005505, '2025-12-27', 'TEST_ZONE_ID_6', 'STANDARD', 'TEST_ORDER_NO_6', '779ef3f693656416d003031604fa0ce16b29476e02cec84b687b423b2ae1b136', 'OPEN');
INSERT INTO `mall_foal_reconcile_difference` (`difference_id`, `business_date`, `zone_id`, `difference_type`, `order_no`, `snapshot_hash`, `status`) VALUES (910000000000005506, '2025-12-26', 'TEST_ZONE_ID_7', 'STANDARD', 'TEST_ORDER_NO_7', '6bc61cbeec5d5d34b7eeaa3d6c8a1548f0bdfc310dfbdbb751933ed6a4dc3d8b', 'OPEN');
INSERT INTO `mall_foal_reconcile_difference` (`difference_id`, `business_date`, `zone_id`, `difference_type`, `order_no`, `snapshot_hash`, `status`) VALUES (910000000000005507, '2025-12-25', 'TEST_ZONE_ID_8', 'STANDARD', 'TEST_ORDER_NO_8', 'd29b6acf7e4f14c5847eba5019cf862728b040c72683ce44ba6c0b5b8c96ed08', 'OPEN');
INSERT INTO `mall_foal_reconcile_difference` (`difference_id`, `business_date`, `zone_id`, `difference_type`, `order_no`, `snapshot_hash`, `status`) VALUES (910000000000005508, '2025-12-24', 'TEST_ZONE_ID_9', 'STANDARD', 'TEST_ORDER_NO_9', '61fff3aea08c314becd7e66f25ef94d72af748f41d8774ec6155d79a3009754b', 'OPEN');
INSERT INTO `mall_foal_reconcile_difference` (`difference_id`, `business_date`, `zone_id`, `difference_type`, `order_no`, `snapshot_hash`, `status`) VALUES (910000000000005509, '2025-12-23', 'TEST_ZONE_ID_10', 'STANDARD', 'TEST_ORDER_NO_10', 'ee94df5102033661dfe5c658db5581aba752d12ca92063353942cc8eb69e586e', 'OPEN');

-- mall_foal_sync_checkpoint (10 test rows)
INSERT INTO `mall_foal_sync_checkpoint` (`checkpoint_id`, `sync_type`, `sync_version`, `status`) VALUES (910000000000005600, 'TEST_SYNC_TYPE_1', 'TEST_SYNC_VERSION_1', 'SUCCESS');
INSERT INTO `mall_foal_sync_checkpoint` (`checkpoint_id`, `sync_type`, `sync_version`, `status`) VALUES (910000000000005601, 'TEST_SYNC_TYPE_2', 'TEST_SYNC_VERSION_2', 'SUCCESS');
INSERT INTO `mall_foal_sync_checkpoint` (`checkpoint_id`, `sync_type`, `sync_version`, `status`) VALUES (910000000000005602, 'TEST_SYNC_TYPE_3', 'TEST_SYNC_VERSION_3', 'SUCCESS');
INSERT INTO `mall_foal_sync_checkpoint` (`checkpoint_id`, `sync_type`, `sync_version`, `status`) VALUES (910000000000005603, 'TEST_SYNC_TYPE_4', 'TEST_SYNC_VERSION_4', 'SUCCESS');
INSERT INTO `mall_foal_sync_checkpoint` (`checkpoint_id`, `sync_type`, `sync_version`, `status`) VALUES (910000000000005604, 'TEST_SYNC_TYPE_5', 'TEST_SYNC_VERSION_5', 'SUCCESS');
INSERT INTO `mall_foal_sync_checkpoint` (`checkpoint_id`, `sync_type`, `sync_version`, `status`) VALUES (910000000000005605, 'TEST_SYNC_TYPE_6', 'TEST_SYNC_VERSION_6', 'SUCCESS');
INSERT INTO `mall_foal_sync_checkpoint` (`checkpoint_id`, `sync_type`, `sync_version`, `status`) VALUES (910000000000005606, 'TEST_SYNC_TYPE_7', 'TEST_SYNC_VERSION_7', 'SUCCESS');
INSERT INTO `mall_foal_sync_checkpoint` (`checkpoint_id`, `sync_type`, `sync_version`, `status`) VALUES (910000000000005607, 'TEST_SYNC_TYPE_8', 'TEST_SYNC_VERSION_8', 'SUCCESS');
INSERT INTO `mall_foal_sync_checkpoint` (`checkpoint_id`, `sync_type`, `sync_version`, `status`) VALUES (910000000000005608, 'TEST_SYNC_TYPE_9', 'TEST_SYNC_VERSION_9', 'SUCCESS');
INSERT INTO `mall_foal_sync_checkpoint` (`checkpoint_id`, `sync_type`, `sync_version`, `status`) VALUES (910000000000005609, 'TEST_SYNC_TYPE_10', 'TEST_SYNC_VERSION_10', 'SUCCESS');

-- mall_goods (10 test rows)
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `name_es`, `name_zh`, `name_en`, `currency`, `cover_oss_id`, `status`, `is_hot`, `del_flag`) VALUES (910000000000005700, 910000000000005000, 'TEST_NAME_ES_1', 'TEST_NAME_ZH_1', 'TEST_NAME_EN_1', 'MXN', 1, 'ON_SHELF', '0', '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `name_es`, `name_zh`, `name_en`, `currency`, `cover_oss_id`, `status`, `is_hot`, `del_flag`) VALUES (910000000000005701, 910000000000005001, 'TEST_NAME_ES_2', 'TEST_NAME_ZH_2', 'TEST_NAME_EN_2', 'MXN', 2, 'ON_SHELF', '1', '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `name_es`, `name_zh`, `name_en`, `currency`, `cover_oss_id`, `status`, `is_hot`, `del_flag`) VALUES (910000000000005702, 910000000000005002, 'TEST_NAME_ES_3', 'TEST_NAME_ZH_3', 'TEST_NAME_EN_3', 'MXN', 3, 'ON_SHELF', '2', '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `name_es`, `name_zh`, `name_en`, `currency`, `cover_oss_id`, `status`, `is_hot`, `del_flag`) VALUES (910000000000005703, 910000000000005003, 'TEST_NAME_ES_4', 'TEST_NAME_ZH_4', 'TEST_NAME_EN_4', 'MXN', 4, 'ON_SHELF', '3', '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `name_es`, `name_zh`, `name_en`, `currency`, `cover_oss_id`, `status`, `is_hot`, `del_flag`) VALUES (910000000000005704, 910000000000005004, 'TEST_NAME_ES_5', 'TEST_NAME_ZH_5', 'TEST_NAME_EN_5', 'MXN', 5, 'ON_SHELF', '4', '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `name_es`, `name_zh`, `name_en`, `currency`, `cover_oss_id`, `status`, `is_hot`, `del_flag`) VALUES (910000000000005705, 910000000000005005, 'TEST_NAME_ES_6', 'TEST_NAME_ZH_6', 'TEST_NAME_EN_6', 'MXN', 6, 'ON_SHELF', '5', '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `name_es`, `name_zh`, `name_en`, `currency`, `cover_oss_id`, `status`, `is_hot`, `del_flag`) VALUES (910000000000005706, 910000000000005006, 'TEST_NAME_ES_7', 'TEST_NAME_ZH_7', 'TEST_NAME_EN_7', 'MXN', 7, 'ON_SHELF', '6', '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `name_es`, `name_zh`, `name_en`, `currency`, `cover_oss_id`, `status`, `is_hot`, `del_flag`) VALUES (910000000000005707, 910000000000005007, 'TEST_NAME_ES_8', 'TEST_NAME_ZH_8', 'TEST_NAME_EN_8', 'MXN', 8, 'ON_SHELF', '7', '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `name_es`, `name_zh`, `name_en`, `currency`, `cover_oss_id`, `status`, `is_hot`, `del_flag`) VALUES (910000000000005708, 910000000000005008, 'TEST_NAME_ES_9', 'TEST_NAME_ZH_9', 'TEST_NAME_EN_9', 'MXN', 9, 'ON_SHELF', '8', '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `name_es`, `name_zh`, `name_en`, `currency`, `cover_oss_id`, `status`, `is_hot`, `del_flag`) VALUES (910000000000005709, 910000000000005009, 'TEST_NAME_ES_10', 'TEST_NAME_ZH_10', 'TEST_NAME_EN_10', 'MXN', 10, 'ON_SHELF', '9', '0');

-- mall_installment_draft (10 test rows)
INSERT INTO `mall_installment_draft` (`draft_id`, `order_id`, `user_id`, `section`, `content`, `del_flag`) VALUES (910000000000005800, 910000000000006100, 1, 'PERSONAL', '{}', '0');
INSERT INTO `mall_installment_draft` (`draft_id`, `order_id`, `user_id`, `section`, `content`, `del_flag`) VALUES (910000000000005801, 910000000000006101, 2, 'PERSONAL', '{}', '0');
INSERT INTO `mall_installment_draft` (`draft_id`, `order_id`, `user_id`, `section`, `content`, `del_flag`) VALUES (910000000000005802, 910000000000006102, 3, 'PERSONAL', '{}', '0');
INSERT INTO `mall_installment_draft` (`draft_id`, `order_id`, `user_id`, `section`, `content`, `del_flag`) VALUES (910000000000005803, 910000000000006103, 4, 'PERSONAL', '{}', '0');
INSERT INTO `mall_installment_draft` (`draft_id`, `order_id`, `user_id`, `section`, `content`, `del_flag`) VALUES (910000000000005804, 910000000000006104, 5, 'PERSONAL', '{}', '0');
INSERT INTO `mall_installment_draft` (`draft_id`, `order_id`, `user_id`, `section`, `content`, `del_flag`) VALUES (910000000000005805, 910000000000006105, 6, 'PERSONAL', '{}', '0');
INSERT INTO `mall_installment_draft` (`draft_id`, `order_id`, `user_id`, `section`, `content`, `del_flag`) VALUES (910000000000005806, 910000000000006106, 7, 'PERSONAL', '{}', '0');
INSERT INTO `mall_installment_draft` (`draft_id`, `order_id`, `user_id`, `section`, `content`, `del_flag`) VALUES (910000000000005807, 910000000000006107, 8, 'PERSONAL', '{}', '0');
INSERT INTO `mall_installment_draft` (`draft_id`, `order_id`, `user_id`, `section`, `content`, `del_flag`) VALUES (910000000000005808, 910000000000006108, 9, 'PERSONAL', '{}', '0');
INSERT INTO `mall_installment_draft` (`draft_id`, `order_id`, `user_id`, `section`, `content`, `del_flag`) VALUES (910000000000005809, 910000000000006109, 10, 'PERSONAL', '{}', '0');

-- mall_installment_submission (10 test rows)
INSERT INTO `mall_installment_submission` (`submission_id`, `order_id`, `order_no`, `user_id`, `request_id`, `credit_apply_no`, `request_payload`, `payload_hash`, `status`) VALUES (910000000000005900, 910000000000006100, 'TEST_ORDER_NO_1', 1, 'TEST_REQUEST_ID_1', 'TEST_CREDIT_APPLY_NO_1', '{}', 'c4cf0733528b3127df6fb9bcbd4323b3f444e938ee901f3914b2471bb5fb9a3c', 'PENDING');
INSERT INTO `mall_installment_submission` (`submission_id`, `order_id`, `order_no`, `user_id`, `request_id`, `credit_apply_no`, `request_payload`, `payload_hash`, `status`) VALUES (910000000000005901, 910000000000006101, 'TEST_ORDER_NO_2', 2, 'TEST_REQUEST_ID_2', 'TEST_CREDIT_APPLY_NO_2', '{}', '306c0051f7836d9723069eed46043ab9ec1adf9c072f80dd22cf2d741a6dcdc4', 'PENDING');
INSERT INTO `mall_installment_submission` (`submission_id`, `order_id`, `order_no`, `user_id`, `request_id`, `credit_apply_no`, `request_payload`, `payload_hash`, `status`) VALUES (910000000000005902, 910000000000006102, 'TEST_ORDER_NO_3', 3, 'TEST_REQUEST_ID_3', 'TEST_CREDIT_APPLY_NO_3', '{}', 'e39ee9aaf53d7c0a98103b9f01d46a90c54daf5c00545cdbb963a954aee5607a', 'PENDING');
INSERT INTO `mall_installment_submission` (`submission_id`, `order_id`, `order_no`, `user_id`, `request_id`, `credit_apply_no`, `request_payload`, `payload_hash`, `status`) VALUES (910000000000005903, 910000000000006103, 'TEST_ORDER_NO_4', 4, 'TEST_REQUEST_ID_4', 'TEST_CREDIT_APPLY_NO_4', '{}', '41b02f936064cba4e5f210ae6b1f4bd1d4df581cd4f9476be4bc5ecb982a72fe', 'PENDING');
INSERT INTO `mall_installment_submission` (`submission_id`, `order_id`, `order_no`, `user_id`, `request_id`, `credit_apply_no`, `request_payload`, `payload_hash`, `status`) VALUES (910000000000005904, 910000000000006104, 'TEST_ORDER_NO_5', 5, 'TEST_REQUEST_ID_5', 'TEST_CREDIT_APPLY_NO_5', '{}', '8d890ce710489d7308b8f698ab20d9006ebc85e7467915a20ceda118eb2fc05e', 'PENDING');
INSERT INTO `mall_installment_submission` (`submission_id`, `order_id`, `order_no`, `user_id`, `request_id`, `credit_apply_no`, `request_payload`, `payload_hash`, `status`) VALUES (910000000000005905, 910000000000006105, 'TEST_ORDER_NO_6', 6, 'TEST_REQUEST_ID_6', 'TEST_CREDIT_APPLY_NO_6', '{}', '9628ab54ca5fdf3e3baa698fd023622e9103361140fe2ef694c0904263f56ca9', 'PENDING');
INSERT INTO `mall_installment_submission` (`submission_id`, `order_id`, `order_no`, `user_id`, `request_id`, `credit_apply_no`, `request_payload`, `payload_hash`, `status`) VALUES (910000000000005906, 910000000000006106, 'TEST_ORDER_NO_7', 7, 'TEST_REQUEST_ID_7', 'TEST_CREDIT_APPLY_NO_7', '{}', 'ab701658e397b098fbf16f0c3a49ebf24612ce81d6b108db02452641bfc997d4', 'PENDING');
INSERT INTO `mall_installment_submission` (`submission_id`, `order_id`, `order_no`, `user_id`, `request_id`, `credit_apply_no`, `request_payload`, `payload_hash`, `status`) VALUES (910000000000005907, 910000000000006107, 'TEST_ORDER_NO_8', 8, 'TEST_REQUEST_ID_8', 'TEST_CREDIT_APPLY_NO_8', '{}', '5daf8f40db97efe1b215ce3677c289167ec17571834c16528d33e40c9aed21d8', 'PENDING');
INSERT INTO `mall_installment_submission` (`submission_id`, `order_id`, `order_no`, `user_id`, `request_id`, `credit_apply_no`, `request_payload`, `payload_hash`, `status`) VALUES (910000000000005908, 910000000000006108, 'TEST_ORDER_NO_9', 9, 'TEST_REQUEST_ID_9', 'TEST_CREDIT_APPLY_NO_9', '{}', '66456b1333284db273f189238007eb46bdc3207d062442b29a1e236195ffe496', 'PENDING');
INSERT INTO `mall_installment_submission` (`submission_id`, `order_id`, `order_no`, `user_id`, `request_id`, `credit_apply_no`, `request_payload`, `payload_hash`, `status`) VALUES (910000000000005909, 910000000000006109, 'TEST_ORDER_NO_10', 10, 'TEST_REQUEST_ID_10', 'TEST_CREDIT_APPLY_NO_10', '{}', '5f3f51ad926fbd196a635327ac42fb01cbb6060fabd3dc92f87d963fda6c1946', 'PENDING');

-- mall_member (10 test rows)
INSERT INTO `mall_member` (`member_id`, `user_id`, `lang`, `default_store_id`, `del_flag`) VALUES (910000000000006000, 1, 'es', 910000000000006500, '0');
INSERT INTO `mall_member` (`member_id`, `user_id`, `lang`, `default_store_id`, `del_flag`) VALUES (910000000000006001, 2, 'es', 910000000000006501, '0');
INSERT INTO `mall_member` (`member_id`, `user_id`, `lang`, `default_store_id`, `del_flag`) VALUES (910000000000006002, 3, 'es', 910000000000006502, '0');
INSERT INTO `mall_member` (`member_id`, `user_id`, `lang`, `default_store_id`, `del_flag`) VALUES (910000000000006003, 4, 'es', 910000000000006503, '0');
INSERT INTO `mall_member` (`member_id`, `user_id`, `lang`, `default_store_id`, `del_flag`) VALUES (910000000000006004, 5, 'es', 910000000000006504, '0');
INSERT INTO `mall_member` (`member_id`, `user_id`, `lang`, `default_store_id`, `del_flag`) VALUES (910000000000006005, 6, 'es', 910000000000006505, '0');
INSERT INTO `mall_member` (`member_id`, `user_id`, `lang`, `default_store_id`, `del_flag`) VALUES (910000000000006006, 7, 'es', 910000000000006506, '0');
INSERT INTO `mall_member` (`member_id`, `user_id`, `lang`, `default_store_id`, `del_flag`) VALUES (910000000000006007, 8, 'es', 910000000000006507, '0');
INSERT INTO `mall_member` (`member_id`, `user_id`, `lang`, `default_store_id`, `del_flag`) VALUES (910000000000006008, 9, 'es', 910000000000006508, '0');
INSERT INTO `mall_member` (`member_id`, `user_id`, `lang`, `default_store_id`, `del_flag`) VALUES (910000000000006009, 10, 'es', 910000000000006509, '0');

-- mall_order (10 test rows)
INSERT INTO `mall_order` (`order_id`, `order_no`, `pickup_code`, `user_id`, `store_id`, `currency`, `pay_type`, `status`, `del_flag`, `down_payment_status`, `credit_cancel_status`, `employee_id`, `store_request_id`) VALUES (910000000000006100, 'TEST_ORDER_NO_1', 'T1_5ac1ded4dddb1', 1, 910000000000006500, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006700, 'TEST_STORE_REQUEST_ID_1');
INSERT INTO `mall_order` (`order_id`, `order_no`, `pickup_code`, `user_id`, `store_id`, `currency`, `pay_type`, `status`, `del_flag`, `down_payment_status`, `credit_cancel_status`, `employee_id`, `store_request_id`) VALUES (910000000000006101, 'TEST_ORDER_NO_2', 'T2_849d7f90d3dc9', 2, 910000000000006501, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006701, 'TEST_STORE_REQUEST_ID_2');
INSERT INTO `mall_order` (`order_id`, `order_no`, `pickup_code`, `user_id`, `store_id`, `currency`, `pay_type`, `status`, `del_flag`, `down_payment_status`, `credit_cancel_status`, `employee_id`, `store_request_id`) VALUES (910000000000006102, 'TEST_ORDER_NO_3', 'T3_c8ae56216ca26', 3, 910000000000006502, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006702, 'TEST_STORE_REQUEST_ID_3');
INSERT INTO `mall_order` (`order_id`, `order_no`, `pickup_code`, `user_id`, `store_id`, `currency`, `pay_type`, `status`, `del_flag`, `down_payment_status`, `credit_cancel_status`, `employee_id`, `store_request_id`) VALUES (910000000000006103, 'TEST_ORDER_NO_4', 'T4_4785f02067951', 4, 910000000000006503, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006703, 'TEST_STORE_REQUEST_ID_4');
INSERT INTO `mall_order` (`order_id`, `order_no`, `pickup_code`, `user_id`, `store_id`, `currency`, `pay_type`, `status`, `del_flag`, `down_payment_status`, `credit_cancel_status`, `employee_id`, `store_request_id`) VALUES (910000000000006104, 'TEST_ORDER_NO_5', 'T5_87305e2164bb8', 5, 910000000000006504, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006704, 'TEST_STORE_REQUEST_ID_5');
INSERT INTO `mall_order` (`order_id`, `order_no`, `pickup_code`, `user_id`, `store_id`, `currency`, `pay_type`, `status`, `del_flag`, `down_payment_status`, `credit_cancel_status`, `employee_id`, `store_request_id`) VALUES (910000000000006105, 'TEST_ORDER_NO_6', 'T6_30008504bf28b', 6, 910000000000006505, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006705, 'TEST_STORE_REQUEST_ID_6');
INSERT INTO `mall_order` (`order_id`, `order_no`, `pickup_code`, `user_id`, `store_id`, `currency`, `pay_type`, `status`, `del_flag`, `down_payment_status`, `credit_cancel_status`, `employee_id`, `store_request_id`) VALUES (910000000000006106, 'TEST_ORDER_NO_7', 'T7_96b97dd5c22d1', 7, 910000000000006506, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006706, 'TEST_STORE_REQUEST_ID_7');
INSERT INTO `mall_order` (`order_id`, `order_no`, `pickup_code`, `user_id`, `store_id`, `currency`, `pay_type`, `status`, `del_flag`, `down_payment_status`, `credit_cancel_status`, `employee_id`, `store_request_id`) VALUES (910000000000006107, 'TEST_ORDER_NO_8', 'T8_4fbf197b9412f', 8, 910000000000006507, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006707, 'TEST_STORE_REQUEST_ID_8');
INSERT INTO `mall_order` (`order_id`, `order_no`, `pickup_code`, `user_id`, `store_id`, `currency`, `pay_type`, `status`, `del_flag`, `down_payment_status`, `credit_cancel_status`, `employee_id`, `store_request_id`) VALUES (910000000000006108, 'TEST_ORDER_NO_9', 'T9_cc9e9a63c0e3e', 9, 910000000000006508, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006708, 'TEST_STORE_REQUEST_ID_9');
INSERT INTO `mall_order` (`order_id`, `order_no`, `pickup_code`, `user_id`, `store_id`, `currency`, `pay_type`, `status`, `del_flag`, `down_payment_status`, `credit_cancel_status`, `employee_id`, `store_request_id`) VALUES (910000000000006109, 'TEST_ORDER_NO_10', 'T10_626e9cc04249', 10, 910000000000006509, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006709, 'TEST_STORE_REQUEST_ID_10');

-- mall_order_item (10 test rows)
INSERT INTO `mall_order_item` (`order_item_id`, `order_id`, `goods_id`, `del_flag`) VALUES (910000000000006200, 910000000000006100, 910000000000005700, '0');
INSERT INTO `mall_order_item` (`order_item_id`, `order_id`, `goods_id`, `del_flag`) VALUES (910000000000006201, 910000000000006101, 910000000000005701, '0');
INSERT INTO `mall_order_item` (`order_item_id`, `order_id`, `goods_id`, `del_flag`) VALUES (910000000000006202, 910000000000006102, 910000000000005702, '0');
INSERT INTO `mall_order_item` (`order_item_id`, `order_id`, `goods_id`, `del_flag`) VALUES (910000000000006203, 910000000000006103, 910000000000005703, '0');
INSERT INTO `mall_order_item` (`order_item_id`, `order_id`, `goods_id`, `del_flag`) VALUES (910000000000006204, 910000000000006104, 910000000000005704, '0');
INSERT INTO `mall_order_item` (`order_item_id`, `order_id`, `goods_id`, `del_flag`) VALUES (910000000000006205, 910000000000006105, 910000000000005705, '0');
INSERT INTO `mall_order_item` (`order_item_id`, `order_id`, `goods_id`, `del_flag`) VALUES (910000000000006206, 910000000000006106, 910000000000005706, '0');
INSERT INTO `mall_order_item` (`order_item_id`, `order_id`, `goods_id`, `del_flag`) VALUES (910000000000006207, 910000000000006107, 910000000000005707, '0');
INSERT INTO `mall_order_item` (`order_item_id`, `order_id`, `goods_id`, `del_flag`) VALUES (910000000000006208, 910000000000006108, 910000000000005708, '0');
INSERT INTO `mall_order_item` (`order_item_id`, `order_id`, `goods_id`, `del_flag`) VALUES (910000000000006209, 910000000000006109, 910000000000005709, '0');

-- mall_promotion (10 test rows)
INSERT INTO `mall_promotion` (`promotion_id`, `cover_oss_id`, `start_time`, `end_time`, `status`, `del_flag`) VALUES (910000000000006300, 1, '2026-01-01 00:00:00', '2026-01-08 00:00:00', 'ENABLE', '0');
INSERT INTO `mall_promotion` (`promotion_id`, `cover_oss_id`, `start_time`, `end_time`, `status`, `del_flag`) VALUES (910000000000006301, 2, '2026-01-01 00:00:01', '2026-01-08 00:00:01', 'ENABLE', '0');
INSERT INTO `mall_promotion` (`promotion_id`, `cover_oss_id`, `start_time`, `end_time`, `status`, `del_flag`) VALUES (910000000000006302, 3, '2026-01-01 00:00:02', '2026-01-08 00:00:02', 'ENABLE', '0');
INSERT INTO `mall_promotion` (`promotion_id`, `cover_oss_id`, `start_time`, `end_time`, `status`, `del_flag`) VALUES (910000000000006303, 4, '2026-01-01 00:00:03', '2026-01-08 00:00:03', 'ENABLE', '0');
INSERT INTO `mall_promotion` (`promotion_id`, `cover_oss_id`, `start_time`, `end_time`, `status`, `del_flag`) VALUES (910000000000006304, 5, '2026-01-01 00:00:04', '2026-01-08 00:00:04', 'ENABLE', '0');
INSERT INTO `mall_promotion` (`promotion_id`, `cover_oss_id`, `start_time`, `end_time`, `status`, `del_flag`) VALUES (910000000000006305, 6, '2026-01-01 00:00:05', '2026-01-08 00:00:05', 'ENABLE', '0');
INSERT INTO `mall_promotion` (`promotion_id`, `cover_oss_id`, `start_time`, `end_time`, `status`, `del_flag`) VALUES (910000000000006306, 7, '2026-01-01 00:00:06', '2026-01-08 00:00:06', 'ENABLE', '0');
INSERT INTO `mall_promotion` (`promotion_id`, `cover_oss_id`, `start_time`, `end_time`, `status`, `del_flag`) VALUES (910000000000006307, 8, '2026-01-01 00:00:07', '2026-01-08 00:00:07', 'ENABLE', '0');
INSERT INTO `mall_promotion` (`promotion_id`, `cover_oss_id`, `start_time`, `end_time`, `status`, `del_flag`) VALUES (910000000000006308, 9, '2026-01-01 00:00:08', '2026-01-08 00:00:08', 'ENABLE', '0');
INSERT INTO `mall_promotion` (`promotion_id`, `cover_oss_id`, `start_time`, `end_time`, `status`, `del_flag`) VALUES (910000000000006309, 10, '2026-01-01 00:00:09', '2026-01-08 00:00:09', 'ENABLE', '0');

-- mall_promotion_goods (10 test rows)
INSERT INTO `mall_promotion_goods` (`promotion_goods_id`, `promotion_id`, `goods_id`) VALUES (910000000000006400, 910000000000006300, 910000000000005700);
INSERT INTO `mall_promotion_goods` (`promotion_goods_id`, `promotion_id`, `goods_id`) VALUES (910000000000006401, 910000000000006301, 910000000000005701);
INSERT INTO `mall_promotion_goods` (`promotion_goods_id`, `promotion_id`, `goods_id`) VALUES (910000000000006402, 910000000000006302, 910000000000005702);
INSERT INTO `mall_promotion_goods` (`promotion_goods_id`, `promotion_id`, `goods_id`) VALUES (910000000000006403, 910000000000006303, 910000000000005703);
INSERT INTO `mall_promotion_goods` (`promotion_goods_id`, `promotion_id`, `goods_id`) VALUES (910000000000006404, 910000000000006304, 910000000000005704);
INSERT INTO `mall_promotion_goods` (`promotion_goods_id`, `promotion_id`, `goods_id`) VALUES (910000000000006405, 910000000000006305, 910000000000005705);
INSERT INTO `mall_promotion_goods` (`promotion_goods_id`, `promotion_id`, `goods_id`) VALUES (910000000000006406, 910000000000006306, 910000000000005706);
INSERT INTO `mall_promotion_goods` (`promotion_goods_id`, `promotion_id`, `goods_id`) VALUES (910000000000006407, 910000000000006307, 910000000000005707);
INSERT INTO `mall_promotion_goods` (`promotion_goods_id`, `promotion_id`, `goods_id`) VALUES (910000000000006408, 910000000000006308, 910000000000005708);
INSERT INTO `mall_promotion_goods` (`promotion_goods_id`, `promotion_id`, `goods_id`) VALUES (910000000000006409, 910000000000006309, 910000000000005709);

-- mall_store (10 test rows)
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `latitude`, `longitude`, `status`, `del_flag`) VALUES (910000000000006500, 'TEST_NAME_ES_1', 'TEST_NAME_ZH_1', 'TEST_NAME_EN_1', 19.4326000, -99.1332000, 'ENABLE', '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `latitude`, `longitude`, `status`, `del_flag`) VALUES (910000000000006501, 'TEST_NAME_ES_2', 'TEST_NAME_ZH_2', 'TEST_NAME_EN_2', 19.4336000, -99.1342000, 'ENABLE', '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `latitude`, `longitude`, `status`, `del_flag`) VALUES (910000000000006502, 'TEST_NAME_ES_3', 'TEST_NAME_ZH_3', 'TEST_NAME_EN_3', 19.4346000, -99.1352000, 'ENABLE', '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `latitude`, `longitude`, `status`, `del_flag`) VALUES (910000000000006503, 'TEST_NAME_ES_4', 'TEST_NAME_ZH_4', 'TEST_NAME_EN_4', 19.4356000, -99.1362000, 'ENABLE', '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `latitude`, `longitude`, `status`, `del_flag`) VALUES (910000000000006504, 'TEST_NAME_ES_5', 'TEST_NAME_ZH_5', 'TEST_NAME_EN_5', 19.4366000, -99.1372000, 'ENABLE', '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `latitude`, `longitude`, `status`, `del_flag`) VALUES (910000000000006505, 'TEST_NAME_ES_6', 'TEST_NAME_ZH_6', 'TEST_NAME_EN_6', 19.4376000, -99.1382000, 'ENABLE', '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `latitude`, `longitude`, `status`, `del_flag`) VALUES (910000000000006506, 'TEST_NAME_ES_7', 'TEST_NAME_ZH_7', 'TEST_NAME_EN_7', 19.4386000, -99.1392000, 'ENABLE', '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `latitude`, `longitude`, `status`, `del_flag`) VALUES (910000000000006507, 'TEST_NAME_ES_8', 'TEST_NAME_ZH_8', 'TEST_NAME_EN_8', 19.4396000, -99.1402000, 'ENABLE', '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `latitude`, `longitude`, `status`, `del_flag`) VALUES (910000000000006508, 'TEST_NAME_ES_9', 'TEST_NAME_ZH_9', 'TEST_NAME_EN_9', 19.4406000, -99.1412000, 'ENABLE', '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `latitude`, `longitude`, `status`, `del_flag`) VALUES (910000000000006509, 'TEST_NAME_ES_10', 'TEST_NAME_ZH_10', 'TEST_NAME_EN_10', 19.4416000, -99.1422000, 'ENABLE', '0');

-- store_delivery_request (10 test rows)
INSERT INTO `store_delivery_request` (`delivery_id`, `order_id`, `store_id`, `employee_id`, `delivery_request_id`, `evidence_version`, `before_status`, `current_status`, `loan_request_id`) VALUES (910000000000006600, 910000000000006100, 910000000000006500, 910000000000006700, 'TEST_DELIVERY_REQUEST_ID_1', 1, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_1');
INSERT INTO `store_delivery_request` (`delivery_id`, `order_id`, `store_id`, `employee_id`, `delivery_request_id`, `evidence_version`, `before_status`, `current_status`, `loan_request_id`) VALUES (910000000000006601, 910000000000006101, 910000000000006501, 910000000000006701, 'TEST_DELIVERY_REQUEST_ID_2', 2, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_2');
INSERT INTO `store_delivery_request` (`delivery_id`, `order_id`, `store_id`, `employee_id`, `delivery_request_id`, `evidence_version`, `before_status`, `current_status`, `loan_request_id`) VALUES (910000000000006602, 910000000000006102, 910000000000006502, 910000000000006702, 'TEST_DELIVERY_REQUEST_ID_3', 3, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_3');
INSERT INTO `store_delivery_request` (`delivery_id`, `order_id`, `store_id`, `employee_id`, `delivery_request_id`, `evidence_version`, `before_status`, `current_status`, `loan_request_id`) VALUES (910000000000006603, 910000000000006103, 910000000000006503, 910000000000006703, 'TEST_DELIVERY_REQUEST_ID_4', 4, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_4');
INSERT INTO `store_delivery_request` (`delivery_id`, `order_id`, `store_id`, `employee_id`, `delivery_request_id`, `evidence_version`, `before_status`, `current_status`, `loan_request_id`) VALUES (910000000000006604, 910000000000006104, 910000000000006504, 910000000000006704, 'TEST_DELIVERY_REQUEST_ID_5', 5, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_5');
INSERT INTO `store_delivery_request` (`delivery_id`, `order_id`, `store_id`, `employee_id`, `delivery_request_id`, `evidence_version`, `before_status`, `current_status`, `loan_request_id`) VALUES (910000000000006605, 910000000000006105, 910000000000006505, 910000000000006705, 'TEST_DELIVERY_REQUEST_ID_6', 6, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_6');
INSERT INTO `store_delivery_request` (`delivery_id`, `order_id`, `store_id`, `employee_id`, `delivery_request_id`, `evidence_version`, `before_status`, `current_status`, `loan_request_id`) VALUES (910000000000006606, 910000000000006106, 910000000000006506, 910000000000006706, 'TEST_DELIVERY_REQUEST_ID_7', 7, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_7');
INSERT INTO `store_delivery_request` (`delivery_id`, `order_id`, `store_id`, `employee_id`, `delivery_request_id`, `evidence_version`, `before_status`, `current_status`, `loan_request_id`) VALUES (910000000000006607, 910000000000006107, 910000000000006507, 910000000000006707, 'TEST_DELIVERY_REQUEST_ID_8', 8, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_8');
INSERT INTO `store_delivery_request` (`delivery_id`, `order_id`, `store_id`, `employee_id`, `delivery_request_id`, `evidence_version`, `before_status`, `current_status`, `loan_request_id`) VALUES (910000000000006608, 910000000000006108, 910000000000006508, 910000000000006708, 'TEST_DELIVERY_REQUEST_ID_9', 9, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_9');
INSERT INTO `store_delivery_request` (`delivery_id`, `order_id`, `store_id`, `employee_id`, `delivery_request_id`, `evidence_version`, `before_status`, `current_status`, `loan_request_id`) VALUES (910000000000006609, 910000000000006109, 910000000000006509, 910000000000006709, 'TEST_DELIVERY_REQUEST_ID_10', 10, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_10');

-- store_employee (10 test rows)
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006700, 'TEST_USERNAME_1', '!disabled-test-account!', 'TEST_EMPLOYEE_01', 'DISABLE', 'SPEI');
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006701, 'TEST_USERNAME_2', '!disabled-test-account!', 'TEST_EMPLOYEE_02', 'DISABLE', 'SPEI');
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006702, 'TEST_USERNAME_3', '!disabled-test-account!', 'TEST_EMPLOYEE_03', 'DISABLE', 'SPEI');
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006703, 'TEST_USERNAME_4', '!disabled-test-account!', 'TEST_EMPLOYEE_04', 'DISABLE', 'SPEI');
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006704, 'TEST_USERNAME_5', '!disabled-test-account!', 'TEST_EMPLOYEE_05', 'DISABLE', 'SPEI');
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006705, 'TEST_USERNAME_6', '!disabled-test-account!', 'TEST_EMPLOYEE_06', 'DISABLE', 'SPEI');
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006706, 'TEST_USERNAME_7', '!disabled-test-account!', 'TEST_EMPLOYEE_07', 'DISABLE', 'SPEI');
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006707, 'TEST_USERNAME_8', '!disabled-test-account!', 'TEST_EMPLOYEE_08', 'DISABLE', 'SPEI');
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006708, 'TEST_USERNAME_9', '!disabled-test-account!', 'TEST_EMPLOYEE_09', 'DISABLE', 'SPEI');
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006709, 'TEST_USERNAME_10', '!disabled-test-account!', 'TEST_EMPLOYEE_10', 'DISABLE', 'SPEI');

-- store_employee_store (10 test rows)
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`) VALUES (910000000000006800, 910000000000006700, 910000000000006500, 'ENABLE');
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`) VALUES (910000000000006801, 910000000000006701, 910000000000006501, 'ENABLE');
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`) VALUES (910000000000006802, 910000000000006702, 910000000000006502, 'ENABLE');
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`) VALUES (910000000000006803, 910000000000006703, 910000000000006503, 'ENABLE');
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`) VALUES (910000000000006804, 910000000000006704, 910000000000006504, 'ENABLE');
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`) VALUES (910000000000006805, 910000000000006705, 910000000000006505, 'ENABLE');
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`) VALUES (910000000000006806, 910000000000006706, 910000000000006506, 'ENABLE');
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`) VALUES (910000000000006807, 910000000000006707, 910000000000006507, 'ENABLE');
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`) VALUES (910000000000006808, 910000000000006708, 910000000000006508, 'ENABLE');
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`) VALUES (910000000000006809, 910000000000006709, 910000000000006509, 'ENABLE');

-- store_evidence (10 test rows)
INSERT INTO `store_evidence` (`evidence_id`, `order_id`, `version`, `status`) VALUES (910000000000006900, 910000000000006100, 1, 'LOCKED');
INSERT INTO `store_evidence` (`evidence_id`, `order_id`, `version`, `status`) VALUES (910000000000006901, 910000000000006101, 2, 'LOCKED');
INSERT INTO `store_evidence` (`evidence_id`, `order_id`, `version`, `status`) VALUES (910000000000006902, 910000000000006102, 3, 'LOCKED');
INSERT INTO `store_evidence` (`evidence_id`, `order_id`, `version`, `status`) VALUES (910000000000006903, 910000000000006103, 4, 'LOCKED');
INSERT INTO `store_evidence` (`evidence_id`, `order_id`, `version`, `status`) VALUES (910000000000006904, 910000000000006104, 5, 'LOCKED');
INSERT INTO `store_evidence` (`evidence_id`, `order_id`, `version`, `status`) VALUES (910000000000006905, 910000000000006105, 6, 'LOCKED');
INSERT INTO `store_evidence` (`evidence_id`, `order_id`, `version`, `status`) VALUES (910000000000006906, 910000000000006106, 7, 'LOCKED');
INSERT INTO `store_evidence` (`evidence_id`, `order_id`, `version`, `status`) VALUES (910000000000006907, 910000000000006107, 8, 'LOCKED');
INSERT INTO `store_evidence` (`evidence_id`, `order_id`, `version`, `status`) VALUES (910000000000006908, 910000000000006108, 9, 'LOCKED');
INSERT INTO `store_evidence` (`evidence_id`, `order_id`, `version`, `status`) VALUES (910000000000006909, 910000000000006109, 10, 'LOCKED');

-- store_operation_audit (10 test rows)
INSERT INTO `store_operation_audit` (`audit_id`, `employee_id`, `store_id`, `order_id`, `action`, `before_status`, `after_status`) VALUES (910000000000007000, 910000000000006700, 910000000000006500, 910000000000006100, 'TEST_ACTION_1', 'STANDARD', 'STANDARD');
INSERT INTO `store_operation_audit` (`audit_id`, `employee_id`, `store_id`, `order_id`, `action`, `before_status`, `after_status`) VALUES (910000000000007001, 910000000000006701, 910000000000006501, 910000000000006101, 'TEST_ACTION_2', 'STANDARD', 'STANDARD');
INSERT INTO `store_operation_audit` (`audit_id`, `employee_id`, `store_id`, `order_id`, `action`, `before_status`, `after_status`) VALUES (910000000000007002, 910000000000006702, 910000000000006502, 910000000000006102, 'TEST_ACTION_3', 'STANDARD', 'STANDARD');
INSERT INTO `store_operation_audit` (`audit_id`, `employee_id`, `store_id`, `order_id`, `action`, `before_status`, `after_status`) VALUES (910000000000007003, 910000000000006703, 910000000000006503, 910000000000006103, 'TEST_ACTION_4', 'STANDARD', 'STANDARD');
INSERT INTO `store_operation_audit` (`audit_id`, `employee_id`, `store_id`, `order_id`, `action`, `before_status`, `after_status`) VALUES (910000000000007004, 910000000000006704, 910000000000006504, 910000000000006104, 'TEST_ACTION_5', 'STANDARD', 'STANDARD');
INSERT INTO `store_operation_audit` (`audit_id`, `employee_id`, `store_id`, `order_id`, `action`, `before_status`, `after_status`) VALUES (910000000000007005, 910000000000006705, 910000000000006505, 910000000000006105, 'TEST_ACTION_6', 'STANDARD', 'STANDARD');
INSERT INTO `store_operation_audit` (`audit_id`, `employee_id`, `store_id`, `order_id`, `action`, `before_status`, `after_status`) VALUES (910000000000007006, 910000000000006706, 910000000000006506, 910000000000006106, 'TEST_ACTION_7', 'STANDARD', 'STANDARD');
INSERT INTO `store_operation_audit` (`audit_id`, `employee_id`, `store_id`, `order_id`, `action`, `before_status`, `after_status`) VALUES (910000000000007007, 910000000000006707, 910000000000006507, 910000000000006107, 'TEST_ACTION_8', 'STANDARD', 'STANDARD');
INSERT INTO `store_operation_audit` (`audit_id`, `employee_id`, `store_id`, `order_id`, `action`, `before_status`, `after_status`) VALUES (910000000000007008, 910000000000006708, 910000000000006508, 910000000000006108, 'TEST_ACTION_9', 'STANDARD', 'STANDARD');
INSERT INTO `store_operation_audit` (`audit_id`, `employee_id`, `store_id`, `order_id`, `action`, `before_status`, `after_status`) VALUES (910000000000007009, 910000000000006709, 910000000000006509, 910000000000006109, 'TEST_ACTION_10', 'STANDARD', 'STANDARD');

-- store_order_request (10 test rows)
INSERT INTO `store_order_request` (`request_pk`, `request_id`, `employee_id`, `store_id`, `order_id`, `source`, `payload_hash`) VALUES (910000000000007100, 'TEST_REQUEST_ID_1', 910000000000006700, 910000000000006500, 910000000000006100, 'TEST_SOURCE_1', '3d8dc1a47611035774214398d10050053d7252d807247f6585699c7771d8d10e');
INSERT INTO `store_order_request` (`request_pk`, `request_id`, `employee_id`, `store_id`, `order_id`, `source`, `payload_hash`) VALUES (910000000000007101, 'TEST_REQUEST_ID_2', 910000000000006701, 910000000000006501, 910000000000006101, 'TEST_SOURCE_2', 'aeecaa90adcef15061a34a19ba10a389216f3268b9d57094485b08a56cdac258');
INSERT INTO `store_order_request` (`request_pk`, `request_id`, `employee_id`, `store_id`, `order_id`, `source`, `payload_hash`) VALUES (910000000000007102, 'TEST_REQUEST_ID_3', 910000000000006702, 910000000000006502, 910000000000006102, 'TEST_SOURCE_3', '8a4439173866bebb61808ea735be45a08d9e2036d43ac5d0f67c797f67d28db1');
INSERT INTO `store_order_request` (`request_pk`, `request_id`, `employee_id`, `store_id`, `order_id`, `source`, `payload_hash`) VALUES (910000000000007103, 'TEST_REQUEST_ID_4', 910000000000006703, 910000000000006503, 910000000000006103, 'TEST_SOURCE_4', 'ddd51d246ddd9fe730774dc0c1a24774d678f5a28aa2e712bac00307f460245e');
INSERT INTO `store_order_request` (`request_pk`, `request_id`, `employee_id`, `store_id`, `order_id`, `source`, `payload_hash`) VALUES (910000000000007104, 'TEST_REQUEST_ID_5', 910000000000006704, 910000000000006504, 910000000000006104, 'TEST_SOURCE_5', '215d8a0a6bfd9a536f94ab7e4f4efce647ae6b9761660d311d556edc3ca022f9');
INSERT INTO `store_order_request` (`request_pk`, `request_id`, `employee_id`, `store_id`, `order_id`, `source`, `payload_hash`) VALUES (910000000000007105, 'TEST_REQUEST_ID_6', 910000000000006705, 910000000000006505, 910000000000006105, 'TEST_SOURCE_6', '10e30b1c58ad9e39f5ee55c4cb2d85ae4d82e46675fecf1f8750f315a500eb75');
INSERT INTO `store_order_request` (`request_pk`, `request_id`, `employee_id`, `store_id`, `order_id`, `source`, `payload_hash`) VALUES (910000000000007106, 'TEST_REQUEST_ID_7', 910000000000006706, 910000000000006506, 910000000000006106, 'TEST_SOURCE_7', '11af8b5c8cb710325ae12326cda6dc8f9c0841c14c0526f3a64604358197a4f0');
INSERT INTO `store_order_request` (`request_pk`, `request_id`, `employee_id`, `store_id`, `order_id`, `source`, `payload_hash`) VALUES (910000000000007107, 'TEST_REQUEST_ID_8', 910000000000006707, 910000000000006507, 910000000000006107, 'TEST_SOURCE_8', 'bc91b04751ee3ff1aa46f1c8a25e7d9c32da7ffcadb2c4e6043734dd4177fbdc');
INSERT INTO `store_order_request` (`request_pk`, `request_id`, `employee_id`, `store_id`, `order_id`, `source`, `payload_hash`) VALUES (910000000000007108, 'TEST_REQUEST_ID_9', 910000000000006708, 910000000000006508, 910000000000006108, 'TEST_SOURCE_9', 'a029450ad92e9b4e330c6f7b7f9ec0a49ae3728d2a82e6a8c9a3ef5cb6b1d50c');
INSERT INTO `store_order_request` (`request_pk`, `request_id`, `employee_id`, `store_id`, `order_id`, `source`, `payload_hash`) VALUES (910000000000007109, 'TEST_REQUEST_ID_10', 910000000000006709, 910000000000006509, 910000000000006109, 'TEST_SOURCE_10', 'cf3e1566202bf8cf0cacbb428be961b8f5e0ba103c82b1412ce0029e8a71e570');

-- store_outbox (10 test rows)
INSERT INTO `store_outbox` (`outbox_id`, `event_id`, `order_id`, `event_type`, `status`) VALUES (910000000000007200, 'TEST_EVENT_ID_1', 910000000000006100, 'STANDARD', 'PENDING');
INSERT INTO `store_outbox` (`outbox_id`, `event_id`, `order_id`, `event_type`, `status`) VALUES (910000000000007201, 'TEST_EVENT_ID_2', 910000000000006101, 'STANDARD', 'PENDING');
INSERT INTO `store_outbox` (`outbox_id`, `event_id`, `order_id`, `event_type`, `status`) VALUES (910000000000007202, 'TEST_EVENT_ID_3', 910000000000006102, 'STANDARD', 'PENDING');
INSERT INTO `store_outbox` (`outbox_id`, `event_id`, `order_id`, `event_type`, `status`) VALUES (910000000000007203, 'TEST_EVENT_ID_4', 910000000000006103, 'STANDARD', 'PENDING');
INSERT INTO `store_outbox` (`outbox_id`, `event_id`, `order_id`, `event_type`, `status`) VALUES (910000000000007204, 'TEST_EVENT_ID_5', 910000000000006104, 'STANDARD', 'PENDING');
INSERT INTO `store_outbox` (`outbox_id`, `event_id`, `order_id`, `event_type`, `status`) VALUES (910000000000007205, 'TEST_EVENT_ID_6', 910000000000006105, 'STANDARD', 'PENDING');
INSERT INTO `store_outbox` (`outbox_id`, `event_id`, `order_id`, `event_type`, `status`) VALUES (910000000000007206, 'TEST_EVENT_ID_7', 910000000000006106, 'STANDARD', 'PENDING');
INSERT INTO `store_outbox` (`outbox_id`, `event_id`, `order_id`, `event_type`, `status`) VALUES (910000000000007207, 'TEST_EVENT_ID_8', 910000000000006107, 'STANDARD', 'PENDING');
INSERT INTO `store_outbox` (`outbox_id`, `event_id`, `order_id`, `event_type`, `status`) VALUES (910000000000007208, 'TEST_EVENT_ID_9', 910000000000006108, 'STANDARD', 'PENDING');
INSERT INTO `store_outbox` (`outbox_id`, `event_id`, `order_id`, `event_type`, `status`) VALUES (910000000000007209, 'TEST_EVENT_ID_10', 910000000000006109, 'STANDARD', 'PENDING');

-- store_upload_session (10 test rows)
INSERT INTO `store_upload_session` (`session_id`, `ticket_id`, `order_id`, `session_hash`, `status`, `expire_at`, `actions`) VALUES (910000000000007300, 910000000000007400, 910000000000006100, 'TEST_SESSION_HASH_1', 'ACTIVE', '2026-01-08 00:00:00', 'TEST_ACTIONS_1');
INSERT INTO `store_upload_session` (`session_id`, `ticket_id`, `order_id`, `session_hash`, `status`, `expire_at`, `actions`) VALUES (910000000000007301, 910000000000007401, 910000000000006101, 'TEST_SESSION_HASH_2', 'ACTIVE', '2026-01-08 00:00:01', 'TEST_ACTIONS_2');
INSERT INTO `store_upload_session` (`session_id`, `ticket_id`, `order_id`, `session_hash`, `status`, `expire_at`, `actions`) VALUES (910000000000007302, 910000000000007402, 910000000000006102, 'TEST_SESSION_HASH_3', 'ACTIVE', '2026-01-08 00:00:02', 'TEST_ACTIONS_3');
INSERT INTO `store_upload_session` (`session_id`, `ticket_id`, `order_id`, `session_hash`, `status`, `expire_at`, `actions`) VALUES (910000000000007303, 910000000000007403, 910000000000006103, 'TEST_SESSION_HASH_4', 'ACTIVE', '2026-01-08 00:00:03', 'TEST_ACTIONS_4');
INSERT INTO `store_upload_session` (`session_id`, `ticket_id`, `order_id`, `session_hash`, `status`, `expire_at`, `actions`) VALUES (910000000000007304, 910000000000007404, 910000000000006104, 'TEST_SESSION_HASH_5', 'ACTIVE', '2026-01-08 00:00:04', 'TEST_ACTIONS_5');
INSERT INTO `store_upload_session` (`session_id`, `ticket_id`, `order_id`, `session_hash`, `status`, `expire_at`, `actions`) VALUES (910000000000007305, 910000000000007405, 910000000000006105, 'TEST_SESSION_HASH_6', 'ACTIVE', '2026-01-08 00:00:05', 'TEST_ACTIONS_6');
INSERT INTO `store_upload_session` (`session_id`, `ticket_id`, `order_id`, `session_hash`, `status`, `expire_at`, `actions`) VALUES (910000000000007306, 910000000000007406, 910000000000006106, 'TEST_SESSION_HASH_7', 'ACTIVE', '2026-01-08 00:00:06', 'TEST_ACTIONS_7');
INSERT INTO `store_upload_session` (`session_id`, `ticket_id`, `order_id`, `session_hash`, `status`, `expire_at`, `actions`) VALUES (910000000000007307, 910000000000007407, 910000000000006107, 'TEST_SESSION_HASH_8', 'ACTIVE', '2026-01-08 00:00:07', 'TEST_ACTIONS_8');
INSERT INTO `store_upload_session` (`session_id`, `ticket_id`, `order_id`, `session_hash`, `status`, `expire_at`, `actions`) VALUES (910000000000007308, 910000000000007408, 910000000000006108, 'TEST_SESSION_HASH_9', 'ACTIVE', '2026-01-08 00:00:08', 'TEST_ACTIONS_9');
INSERT INTO `store_upload_session` (`session_id`, `ticket_id`, `order_id`, `session_hash`, `status`, `expire_at`, `actions`) VALUES (910000000000007309, 910000000000007409, 910000000000006109, 'TEST_SESSION_HASH_10', 'ACTIVE', '2026-01-08 00:00:09', 'TEST_ACTIONS_10');

-- store_upload_ticket (10 test rows)
INSERT INTO `store_upload_ticket` (`ticket_id`, `order_id`, `store_id`, `ticket_hash`, `generation`, `status`, `expire_at`) VALUES (910000000000007400, 910000000000006100, 910000000000006500, 'TEST_TICKET_HASH_1', 1, 'NEW', '2026-01-08 00:00:00');
INSERT INTO `store_upload_ticket` (`ticket_id`, `order_id`, `store_id`, `ticket_hash`, `generation`, `status`, `expire_at`) VALUES (910000000000007401, 910000000000006101, 910000000000006501, 'TEST_TICKET_HASH_2', 2, 'NEW', '2026-01-08 00:00:01');
INSERT INTO `store_upload_ticket` (`ticket_id`, `order_id`, `store_id`, `ticket_hash`, `generation`, `status`, `expire_at`) VALUES (910000000000007402, 910000000000006102, 910000000000006502, 'TEST_TICKET_HASH_3', 3, 'NEW', '2026-01-08 00:00:02');
INSERT INTO `store_upload_ticket` (`ticket_id`, `order_id`, `store_id`, `ticket_hash`, `generation`, `status`, `expire_at`) VALUES (910000000000007403, 910000000000006103, 910000000000006503, 'TEST_TICKET_HASH_4', 4, 'NEW', '2026-01-08 00:00:03');
INSERT INTO `store_upload_ticket` (`ticket_id`, `order_id`, `store_id`, `ticket_hash`, `generation`, `status`, `expire_at`) VALUES (910000000000007404, 910000000000006104, 910000000000006504, 'TEST_TICKET_HASH_5', 5, 'NEW', '2026-01-08 00:00:04');
INSERT INTO `store_upload_ticket` (`ticket_id`, `order_id`, `store_id`, `ticket_hash`, `generation`, `status`, `expire_at`) VALUES (910000000000007405, 910000000000006105, 910000000000006505, 'TEST_TICKET_HASH_6', 6, 'NEW', '2026-01-08 00:00:05');
INSERT INTO `store_upload_ticket` (`ticket_id`, `order_id`, `store_id`, `ticket_hash`, `generation`, `status`, `expire_at`) VALUES (910000000000007406, 910000000000006106, 910000000000006506, 'TEST_TICKET_HASH_7', 7, 'NEW', '2026-01-08 00:00:06');
INSERT INTO `store_upload_ticket` (`ticket_id`, `order_id`, `store_id`, `ticket_hash`, `generation`, `status`, `expire_at`) VALUES (910000000000007407, 910000000000006107, 910000000000006507, 'TEST_TICKET_HASH_8', 8, 'NEW', '2026-01-08 00:00:07');
INSERT INTO `store_upload_ticket` (`ticket_id`, `order_id`, `store_id`, `ticket_hash`, `generation`, `status`, `expire_at`) VALUES (910000000000007408, 910000000000006108, 910000000000006508, 'TEST_TICKET_HASH_9', 9, 'NEW', '2026-01-08 00:00:08');
INSERT INTO `store_upload_ticket` (`ticket_id`, `order_id`, `store_id`, `ticket_hash`, `generation`, `status`, `expire_at`) VALUES (910000000000007409, 910000000000006109, 910000000000006509, 'TEST_TICKET_HASH_10', 10, 'NEW', '2026-01-08 00:00:09');

COMMIT;

-- mall-online-offline-purchase full schema sync
-- mall-online-offline-purchase 商城增量(MySQL)；仅目标商城库离线发布
-- 流程单是销售主线，不复制收款、授信、放款事实；历史订单不回填流程。

create table mall_purchase_process (
  process_id bigint not null comment '销售流程ID',
  process_no varchar(40) not null comment '销售流程编号',
  customer_user_id bigint not null comment '真实客户账号ID',
  entry_type varchar(24) not null comment '入口(APPOINTMENT_VISIT预约到店/BUY_IN_STORE到店购买)',
  source_channel varchar(16) not null default 'H5' comment '来源渠道',
  target_store_id bigint not null comment '目标门店ID',
  target_goods_id bigint not null comment '意向商品ID(归属快照,不是订单承诺)',
  intended_pay_type varchar(24) default null comment '意向付款方式(FULL/INSTALLMENT,非订单真相)',
  create_request_id varchar(64) not null comment '客户建单请求号',
  create_request_hash char(64) not null comment '建单请求内容哈希',
  lifecycle_status varchar(16) not null default 'ACTIVE' comment '生命周期(ACTIVE/WON/CLOSED)',
  current_stage varchar(24) not null default 'INTENT' comment '阶段(INTENT/AT_STORE/IN_TRADE/EXCEPTION)',
  visit_id bigint default null comment '当前到店记录ID',
  arrived_store_id bigint default null comment '实际到店门店ID',
  arrived_at datetime default null comment '到店确认时间',
  arrival_method varchar(24) default null comment '到店核验方式(STAFF_CODE等)',
  verified_by_employee_id bigint default null comment '核验到店员工ID',
  current_employee_id bigint default null comment '当前经办员工ID',
  exception_code varchar(64) default null comment '异常待处理编码',
  closed_reason varchar(500) default null comment '关闭原因',
  won_order_id bigint default null comment '成交订单ID',
  version int not null default 0 comment '乐观锁版本',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  del_flag char(1) not null default '0',
  primary key (process_id),
  unique key uk_mall_purchase_process_no (process_no),
  unique key uk_mall_purchase_process_request (customer_user_id, create_request_id),
  key idx_mall_purchase_process_customer (customer_user_id, lifecycle_status, process_id),
  key idx_mall_purchase_process_store (target_store_id, lifecycle_status, process_id),
  key idx_mall_purchase_process_visit (visit_id),
  constraint ck_mall_purchase_process_version check (version >= 0)
) engine=innodb comment='线上线下销售流程表';

create table mall_visit_pass (
  pass_id bigint not null comment '到店凭证ID',
  process_id bigint not null comment '销售流程ID',
  customer_user_id bigint not null comment '凭证归属客户账号ID',
  store_id bigint not null comment '凭证目标门店ID',
  pass_hash char(64) not null comment '一次性到店凭证SHA-256摘要',
  generation int not null default 1 comment '重新生成次数',
  status varchar(16) not null default 'ACTIVE' comment '状态(ACTIVE/CONSUMED/SUPERSEDED)',
  expires_at datetime not null comment '过期时间',
  consumed_at datetime default null comment '核验消费时间',
  consumed_by_employee_id bigint default null comment '核验员工ID',
  version int not null default 0 comment '乐观锁版本',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  del_flag char(1) not null default '0',
  primary key (pass_id),
  unique key uk_mall_visit_pass_process (process_id),
  unique key uk_mall_visit_pass_hash (pass_hash),
  key idx_mall_visit_pass_expire (status, expires_at),
  constraint ck_mall_visit_pass_generation check (generation >= 1),
  constraint ck_mall_visit_pass_version check (version >= 0)
) engine=innodb comment='客户一次性到店凭证(仅摘要)';

create table mall_store_visit (
  visit_id bigint not null comment '到店记录ID',
  process_id bigint not null comment '销售流程ID',
  customer_user_id bigint not null comment '真实客户账号ID',
  store_id bigint not null comment '实际到店门店ID',
  employee_id bigint not null comment '核验接待员工ID',
  pass_id bigint not null comment '消费的到店凭证ID',
  arrival_method varchar(24) not null comment '核验方式(第一版STAFF_CODE)',
  verify_request_id varchar(64) not null comment '核验请求号',
  arrived_at datetime not null comment '核验成功时间',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  del_flag char(1) not null default '0',
  primary key (visit_id),
  unique key uk_mall_store_visit_process (process_id),
  unique key uk_mall_store_visit_pass (pass_id),
  key idx_mall_store_visit_store (store_id, arrived_at),
  key idx_mall_store_visit_employee (employee_id, arrived_at)
) engine=innodb comment='客户到店核验事实';

create table mall_purchase_process_event (
  event_id bigint not null comment '流程事件ID',
  process_id bigint not null comment '销售流程ID',
  event_key varchar(128) not null comment '事件幂等键',
  event_type varchar(48) not null comment '事件类型',
  from_stage varchar(24) default null comment '变更前阶段',
  to_stage varchar(24) default null comment '变更后阶段',
  from_status varchar(16) default null comment '变更前生命周期',
  to_status varchar(16) default null comment '变更后生命周期',
  actor_type varchar(16) not null comment '操作方(CUSTOMER/EMPLOYEE/SYSTEM)',
  actor_id bigint default null comment '操作方ID',
  evidence_type varchar(32) default null comment '证据类型',
  evidence_id varchar(128) default null comment '证据或关联业务标识',
  detail_json text comment '事件补充信息(不含凭证明文或敏感资料)',
  occurred_at datetime not null comment '事件时间',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (event_id),
  unique key uk_mall_purchase_event_key (process_id, event_key),
  key idx_mall_purchase_event_timeline (process_id, occurred_at, event_id)
) engine=innodb comment='销售流程只增不改时间线';

create table mall_collection_order (
  collection_id bigint not null comment '全款收款尝试ID',
  collection_no varchar(40) not null comment '收款单号',
  order_id bigint not null comment '商城订单ID',
  order_no varchar(40) not null comment '商城订单编号',
  purchase_process_id bigint default null comment '销售流程ID',
  customer_user_id bigint not null comment '订单客户账号ID',
  store_id bigint not null comment '订单门店ID',
  source_type varchar(16) not null comment '来源(OFFLINE线下/ONLINE线上)',
  channel varchar(32) not null comment '收款渠道(CASH/EXTERNAL_POS/CARD/SPEI/OXXO/PAY_PAGE等)',
  amount decimal(18,2) not null comment '订单应付全款金额',
  currency char(3) not null comment '币种',
  status varchar(24) not null comment 'WAIT_CONFIRM/CREATED/WAIT_PAY/PROCESSING/UNKNOWN/RECOVERING/SUCCESS/FAILED/EXPIRED/VOID',
  expires_at datetime default null comment '待确认收款尝试的过期时间',
  request_id varchar(128) not null comment '来源内稳定请求号',
  provider varchar(32) default null comment '线上支付适配器',
  channel_trade_no varchar(128) default null comment '渠道交易流水',
  evidence_ref varchar(500) default null comment '线下凭证或受控引用',
  registered_by_employee_id bigint default null comment '线下实收登记员工ID',
  registered_at datetime default null comment '线下实收登记时间',
  confirmed_by_customer_id bigint default null comment '客户确认账号ID',
  confirmed_at datetime default null comment '客户确认时间',
  rejected_at datetime default null comment '客户拒绝时间',
  reject_reason varchar(500) default null comment '客户拒绝或争议说明',
  failure_code varchar(64) default null comment '失败或未知结果编码',
  failure_message varchar(500) default null comment '脱敏失败摘要',
  paid_at datetime default null comment '渠道或线下两方确认的最终成功时间',
  success_lock bigint default null comment '成功占位=order_id,唯一约束确保单订单单成功',
  version int not null default 0 comment '乐观锁版本',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  del_flag char(1) not null default '0',
  primary key (collection_id),
  unique key uk_mall_collection_no (collection_no),
  unique key uk_mall_collection_request (source_type, request_id),
  unique key uk_mall_collection_success_lock (success_lock),
  key idx_mall_collection_order (order_id, status, collection_id),
  key idx_mall_collection_process (purchase_process_id, status),
  key idx_mall_collection_recovery (status, update_time),
  constraint ck_mall_collection_amount check (amount > 0),
  constraint ck_mall_collection_version check (version >= 0)
) engine=innodb comment='商城全款回收款尝试(独立于信贷支付)';

create table mall_collection_refund (
  refund_id bigint not null comment '退款冲正ID',
  refund_no varchar(40) not null comment '退款单号',
  collection_id bigint not null comment '原成功收款ID',
  order_id bigint not null comment '商城订单ID',
  amount decimal(18,2) not null comment '退款金额',
  currency char(3) not null comment '币种',
  source_type varchar(16) not null comment '原收款来源(OFFLINE/ONLINE)',
  channel varchar(32) not null comment '退款渠道',
  status varchar(24) not null comment 'REGISTERED/PROCESSING/SUCCESS/FAILED/CANCELLED',
  request_id varchar(128) not null comment '退款来源内稳定请求号',
  evidence_ref varchar(500) default null comment '退款凭证或受控引用',
  registered_by_employee_id bigint default null comment '退款登记员工ID',
  registered_at datetime default null comment '退款登记时间',
  confirmed_by_customer_id bigint default null comment '客户退款确认账号ID',
  confirmed_at datetime default null comment '客户退款确认时间',
  channel_refund_no varchar(128) default null comment '渠道退款流水',
  paid_at datetime default null comment '最终退款成功时间',
  failure_message varchar(500) default null comment '失败摘要',
  version int not null default 0 comment '乐观锁版本',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  del_flag char(1) not null default '0',
  primary key (refund_id),
  unique key uk_mall_refund_no (refund_no),
  unique key uk_mall_refund_request (source_type, request_id),
  key idx_mall_refund_collection (collection_id, status, refund_id),
  key idx_mall_refund_order (order_id, status, refund_id),
  constraint ck_mall_refund_amount check (amount > 0),
  constraint ck_mall_refund_version check (version >= 0)
) engine=innodb comment='商城全款退款与冲正事实';

create table mall_purchase_order_request (
  request_pk bigint not null comment '下单请求主键',
  request_id varchar(64) not null comment '流程内下单请求号',
  process_id bigint not null comment '销售流程ID',
  employee_id bigint not null comment '发起员工ID',
  order_id bigint not null comment '已创建订单ID',
  payload_hash char(64) not null comment '下单要素摘要',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (request_pk),
  unique key uk_mall_purchase_order_request (process_id, request_id),
  unique key uk_mall_purchase_order_request_order (order_id)
) engine=innodb comment='流程订单创建幂等记录';

create table mall_purchase_outbox (
  outbox_id bigint not null comment 'Outbox记录ID',
  event_id varchar(160) not null comment '全局事件编号',
  event_type varchar(48) not null comment '事件类型',
  aggregate_type varchar(24) not null comment '聚合类型(PROCESS/ORDER/COLLECTION)',
  aggregate_id bigint not null comment '聚合业务ID',
  request_id varchar(128) not null comment '下游稳定幂等请求号',
  payload_json longtext not null comment '待投递报文(不含凭证明文)',
  status varchar(16) not null default 'PENDING' comment 'PENDING/PROCESSING/SUCCESS/DEAD',
  attempt_count int not null default 0 comment '投递尝试次数',
  next_retry_time datetime default null comment '下次重试时间',
  last_error varchar(500) default null comment '脱敏失败摘要',
  version int not null default 0 comment '乐观锁版本',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  del_flag char(1) not null default '0',
  primary key (outbox_id),
  unique key uk_mall_purchase_outbox_event (event_id),
  unique key uk_mall_purchase_outbox_request (event_type, request_id),
  key idx_mall_purchase_outbox_retry (status, next_retry_time, outbox_id),
  key idx_mall_purchase_outbox_aggregate (aggregate_type, aggregate_id)
) engine=innodb comment='商城成交流程可靠命令Outbox';

create table mall_fulfillment_profile (
  profile_id bigint not null comment '履约配置ID',
  profile_code varchar(64) not null comment '履约配置编码',
  profile_type varchar(24) not null comment 'STANDARD普通商品/VEHICLE车辆',
  scope_type varchar(16) not null comment 'DEFAULT/CATEGORY/GOODS',
  scope_id bigint default null comment '类别或商品ID,默认范围为空',
  version int not null comment '配置版本',
  status varchar(16) not null comment 'ENABLE/DISABLE',
  requirements_json text not null comment '启用所需材料编码清单',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null, del_flag char(1) not null default '0',
  primary key (profile_id),
  unique key uk_mall_fulfillment_profile_version (profile_code, version),
  key idx_mall_fulfillment_profile_scope (scope_type, scope_id, status)
) engine=innodb comment='按范围生效的履约材料配置版本';

create table mall_order_delivery (
  delivery_id bigint not null comment '交付事实ID',
  delivery_no varchar(40) not null comment '交付单号',
  order_id bigint not null comment '商城订单ID',
  order_no varchar(40) not null comment '商城订单编号',
  purchase_process_id bigint not null comment '销售流程ID',
  customer_user_id bigint not null comment '真实客户账号ID',
  store_id bigint not null comment '交付门店ID',
  employee_id bigint not null comment '登记员工ID',
  request_id varchar(64) not null comment '交付登记稳定请求号',
  profile_id bigint not null comment '使用的履约配置ID',
  profile_code varchar(64) not null comment '履约配置编码快照',
  profile_type varchar(24) not null comment '履约配置类型快照',
  profile_version int not null comment '履约配置版本快照',
  recipient_name varchar(100) not null comment '实际领取人',
  item_identifiers_json text not null comment '实际交付设备序列号/IMEI清单JSON',
  evidence_refs_json text comment '受控证据引用JSON',
  vehicle_vin varchar(17) default null comment '车辆VIN(仅车辆配置)',
  emergency_contact_name varchar(100) default null comment '紧急联系人(仅车辆配置)',
  emergency_contact_phone varchar(32) default null comment '紧急联系电话(仅车辆配置)',
  authorization_confirmed tinyint(1) not null default 0 comment '车辆授权确认(仅车辆配置)',
  status varchar(24) not null comment 'WAIT_CUSTOMER_CONFIRM/CONFIRMED/FAILED/CANCELLED',
  registered_at datetime not null comment '登记时间',
  customer_confirmed_by bigint default null comment '确认收到商品的客户账号ID',
  confirmed_at datetime default null comment '客户确认时间',
  rejected_at datetime default null comment '客户拒绝时间',
  reject_reason varchar(500) default null comment '客户拒绝说明',
  version int not null default 0 comment '乐观锁版本',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null, del_flag char(1) not null default '0',
  primary key (delivery_id),
  unique key uk_mall_delivery_no (delivery_no),
  unique key uk_mall_delivery_order_request (order_id, request_id),
  key idx_mall_delivery_process (purchase_process_id, status),
  key idx_mall_delivery_order (order_id, status, delivery_id),
  constraint ck_mall_delivery_version check (version >= 0)
) engine=innodb comment='通用交付事实与证据快照';

alter table mall_order add column purchase_process_id bigint default null comment '线上线下销售流程ID(旧订单为空)';
create index idx_mall_order_purchase_process on mall_order (purchase_process_id, status);
