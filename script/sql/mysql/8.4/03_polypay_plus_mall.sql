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
DROP TABLE IF EXISTS `order_evidence_access_audit`;
DROP TABLE IF EXISTS `store_operation_audit`;
DROP TABLE IF EXISTS `store_evidence`;
DROP TABLE IF EXISTS `store_employee_store`;
DROP TABLE IF EXISTS `store_employee`;
DROP TABLE IF EXISTS `store_delivery_request`;
DROP TABLE IF EXISTS `mall_store`;
DROP TABLE IF EXISTS `mall_promotion_goods`;
DROP TABLE IF EXISTS `mall_promotion`;
DROP TABLE IF EXISTS `mall_order_claim`;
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
  `min_down_payment` DECIMAL(18,2) DEFAULT NULL COMMENT '最低首付金额(含税)',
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
  `user_id` BIGINT NULL COMMENT '下单客户账号ID(代客订单认领前为空)',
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
  `claim_status` VARCHAR(16) DEFAULT 'UNCLAIMED' COMMENT '代客订单认领状态(UNCLAIMED/CLAIMED)',
  `contact_phone_hash` CHAR(64) DEFAULT NULL COMMENT '规范化手机号SHA-256',
  `contact_phone_region` VARCHAR(8) DEFAULT NULL COMMENT '手机号区号',
  `collection_source` VARCHAR(16) DEFAULT NULL COMMENT '全款收款来源(OFFLINE/ONLINE)',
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
  KEY `idx_mall_order_claim_phone` (`contact_phone_hash`, `source`, `status`),
  KEY `idx_mall_order_source_status` (`source`, `store_id`, `status`),
  KEY `idx_mall_order_store_employee` (`store_id`, `employee_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='订单表';
CREATE TABLE `mall_order_claim` (
  `claim_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `store_id` BIGINT NOT NULL,
  `phone_hash` CHAR(64) NOT NULL,
  `claimed_user_id` BIGINT NOT NULL,
  `claim_request_id` VARCHAR(64) NOT NULL,
  `status` VARCHAR(16) NOT NULL DEFAULT 'CLAIMED',
  `create_dept` BIGINT DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT NULL,
  `update_by` BIGINT DEFAULT NULL,
  `update_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`claim_id`),
  UNIQUE KEY `uk_mall_order_claim_order` (`order_id`),
  UNIQUE KEY `uk_mall_order_claim_request` (`claim_request_id`),
  KEY `idx_mall_order_claim_user` (`claimed_user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='门店代客订单认领记录';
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
  `emergency_contact_relationship` VARCHAR(32) DEFAULT NULL,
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
CREATE TABLE `order_evidence_access_audit` (
  `audit_id` BIGINT NOT NULL COMMENT '审计ID',
  `actor_type` VARCHAR(16) NOT NULL COMMENT '操作主体类型(STORE门店员工 ADMIN后台用户)',
  `actor_id` BIGINT NOT NULL COMMENT '操作主体ID',
  `store_id` BIGINT DEFAULT NULL COMMENT '门店ID(后台访问为空)',
  `order_no` VARCHAR(40) NOT NULL COMMENT '订单编号',
  `category` VARCHAR(32) DEFAULT NULL COMMENT '影像分类',
  `evidence_code` VARCHAR(32) DEFAULT NULL COMMENT '影像编码',
  `action` VARCHAR(16) NOT NULL COMMENT '动作(LIST目录查询 PREVIEW预览地址签发)',
  `allowed` CHAR(1) NOT NULL COMMENT '是否允许(Y/N)',
  `reason` VARCHAR(500) DEFAULT NULL COMMENT '结果原因',
  `request_id` VARCHAR(128) DEFAULT NULL COMMENT '请求号',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`audit_id`),
  KEY `idx_order_evidence_audit_order` (`order_no`, `create_time`),
  KEY `idx_order_evidence_audit_actor` (`actor_type`, `actor_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='订单影像访问审计';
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
-- 4. Realistic catalog demo data: 10 categories, 10 products and 10 showrooms.
-- Local demonstration data; names, locations and products are examples, not real customers or transactions.
-- mall_category (10 realistic rows)
INSERT INTO `mall_category` (`category_id`, `parent_id`, `name_es`, `name_zh`, `name_en`, `sort_order`, `status`, `del_flag`) VALUES (910000000000005000, 0, 'Celulares y Smartphones', '智能手机', 'Smartphones', 10, 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `parent_id`, `name_es`, `name_zh`, `name_en`, `sort_order`, `status`, `del_flag`) VALUES (910000000000005001, 0, 'Laptops y Computadoras', '笔记本电脑', 'Laptops and Computers', 20, 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `parent_id`, `name_es`, `name_zh`, `name_en`, `sort_order`, `status`, `del_flag`) VALUES (910000000000005002, 0, 'Tablets y Lectores', '平板电脑', 'Tablets and eReaders', 30, 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `parent_id`, `name_es`, `name_zh`, `name_en`, `sort_order`, `status`, `del_flag`) VALUES (910000000000005003, 0, 'Audio y Audifonos', '影音耳机', 'Audio and Headphones', 40, 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `parent_id`, `name_es`, `name_zh`, `name_en`, `sort_order`, `status`, `del_flag`) VALUES (910000000000005004, 0, 'Televisores y Video', '电视与家庭影音', 'TV and Home Video', 50, 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `parent_id`, `name_es`, `name_zh`, `name_en`, `sort_order`, `status`, `del_flag`) VALUES (910000000000005005, 0, 'Electrodomesticos', '家用电器', 'Home Appliances', 60, 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `parent_id`, `name_es`, `name_zh`, `name_en`, `sort_order`, `status`, `del_flag`) VALUES (910000000000005006, 0, 'Accesorios de Computo', '电脑配件', 'Computer Accessories', 70, 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `parent_id`, `name_es`, `name_zh`, `name_en`, `sort_order`, `status`, `del_flag`) VALUES (910000000000005007, 0, 'Relojes Inteligentes', '智能手表', 'Smartwatches', 80, 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `parent_id`, `name_es`, `name_zh`, `name_en`, `sort_order`, `status`, `del_flag`) VALUES (910000000000005008, 0, 'Camaras y Accion', '相机与运动影像', 'Cameras and Action', 90, 'ENABLE', '0');
INSERT INTO `mall_category` (`category_id`, `parent_id`, `name_es`, `name_zh`, `name_en`, `sort_order`, `status`, `del_flag`) VALUES (910000000000005009, 0, 'Hogar Inteligente', '智能家居', 'Smart Home', 100, 'ENABLE', '0');

-- mall_goods (10 realistic rows)
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `goods_code`, `brand`, `model`, `name_es`, `name_zh`, `name_en`, `description_es`, `description_zh`, `description_en`, `price`, `original_price`, `currency`, `stock_quantity`, `warranty_months`, `cover_oss_id`, `image_oss_ids`, `status`, `is_hot`, `sort_order`, `del_flag`) VALUES (910000000000005700, 910000000000005000, 'FOL-SM-A55-256', 'Samsung', 'Galaxy A55 5G 256 GB', 'Samsung Galaxy A55 5G 256 GB', '三星 Galaxy A55 5G 256GB', 'Samsung Galaxy A55 5G 256GB', 'Smartphone con pantalla Super AMOLED de 6.6 pulgadas, camara de 50 MP y bateria de 5000 mAh.', '6.6英寸Super AMOLED屏幕，5000万像素主摄，5000mAh电池。', 'Smartphone with a 6.6-inch Super AMOLED display, 50 MP camera and 5000 mAh battery.', 12999, 14999, 'MXN', 32, 12, 1, '1', 'ON_SHELF', '1', 10, '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `goods_code`, `brand`, `model`, `name_es`, `name_zh`, `name_en`, `description_es`, `description_zh`, `description_en`, `price`, `original_price`, `currency`, `stock_quantity`, `warranty_months`, `cover_oss_id`, `image_oss_ids`, `status`, `is_hot`, `sort_order`, `del_flag`) VALUES (910000000000005701, 910000000000005000, 'FOL-MO-50F-256', 'Motorola', 'Edge 50 Fusion 256 GB', 'Motorola Edge 50 Fusion 256 GB', '摩托罗拉 Edge 50 Fusion 256GB', 'Motorola Edge 50 Fusion 256GB', 'Smartphone 5G con pantalla pOLED de 6.7 pulgadas, camara de 50 MP y carga TurboPower de 68 W.', '6.7英寸pOLED屏幕5G手机，5000万像素主摄，支持68W快充。', '5G smartphone with a 6.7-inch pOLED display, 50 MP camera and 68 W TurboPower charging.', 11499, 12999, 'MXN', 24, 12, 2, '2', 'ON_SHELF', '0', 20, '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `goods_code`, `brand`, `model`, `name_es`, `name_zh`, `name_en`, `description_es`, `description_zh`, `description_en`, `price`, `original_price`, `currency`, `stock_quantity`, `warranty_months`, `cover_oss_id`, `image_oss_ids`, `status`, `is_hot`, `sort_order`, `del_flag`) VALUES (910000000000005702, 910000000000005000, 'FOL-XM-RN14P-256', 'Xiaomi', 'Redmi Note 14 Pro 5G 256 GB', 'Xiaomi Redmi Note 14 Pro 5G 256 GB', '小米 Redmi Note 14 Pro 5G 256GB', 'Xiaomi Redmi Note 14 Pro 5G 256GB', 'Telefono 5G con pantalla AMOLED de 6.67 pulgadas, camara principal de 200 MP y bateria de 5500 mAh.', '6.67英寸AMOLED屏幕5G手机，2亿像素主摄，5500mAh电池。', '5G phone with a 6.67-inch AMOLED display, 200 MP main camera and 5500 mAh battery.', 9999, 11999, 'MXN', 40, 12, 3, '3', 'ON_SHELF', '1', 30, '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `goods_code`, `brand`, `model`, `name_es`, `name_zh`, `name_en`, `description_es`, `description_zh`, `description_en`, `price`, `original_price`, `currency`, `stock_quantity`, `warranty_months`, `cover_oss_id`, `image_oss_ids`, `status`, `is_hot`, `sort_order`, `del_flag`) VALUES (910000000000005703, 910000000000005000, 'FOL-AP-IP15-128', 'Apple', 'iPhone 15 128 GB', 'Apple iPhone 15 128 GB', '苹果 iPhone 15 128GB', 'Apple iPhone 15 128GB', 'iPhone 15 de 128 GB con pantalla Super Retina XDR de 6.1 pulgadas, chip A16 Bionic y camara principal de 48 MP.', '128GB iPhone 15，6.1英寸超视网膜XDR屏幕，A16仿生芯片，4800万像素主摄。', '128 GB iPhone 15 with a 6.1-inch Super Retina XDR display, A16 Bionic chip and 48 MP main camera.', 18999, 20999, 'MXN', 12, 12, 4, '4', 'ON_SHELF', '1', 40, '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `goods_code`, `brand`, `model`, `name_es`, `name_zh`, `name_en`, `description_es`, `description_zh`, `description_en`, `price`, `original_price`, `currency`, `stock_quantity`, `warranty_months`, `cover_oss_id`, `image_oss_ids`, `status`, `is_hot`, `sort_order`, `del_flag`) VALUES (910000000000005704, 910000000000005001, 'FOL-HP-PAV14-I5', 'HP', 'Pavilion 14 ew1055la', 'HP Pavilion 14 pulgadas Core i5 16 GB 512 GB', '惠普 Pavilion 14 英寸 i5 16GB 512GB', 'HP Pavilion 14-inch Core i5 16 GB 512 GB', 'Laptop HP Pavilion 14 con procesador Intel Core i5 de 13a generacion, 16 GB de RAM y SSD de 512 GB.', '惠普 Pavilion 14英寸笔记本，第13代英特尔酷睿i5处理器，16GB内存，512GB固态硬盘。', 'HP Pavilion 14 laptop with a 13th Gen Intel Core i5 processor, 16 GB RAM and 512 GB SSD.', 22999, 24999, 'MXN', 15, 12, 5, '5', 'ON_SHELF', '1', 50, '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `goods_code`, `brand`, `model`, `name_es`, `name_zh`, `name_en`, `description_es`, `description_zh`, `description_en`, `price`, `original_price`, `currency`, `stock_quantity`, `warranty_months`, `cover_oss_id`, `image_oss_ids`, `status`, `is_hot`, `sort_order`, `del_flag`) VALUES (910000000000005705, 910000000000005001, 'FOL-LN-IP3-R5', 'Lenovo', 'IdeaPad Slim 3 15IAH8', 'Lenovo IdeaPad Slim 3 Ryzen 5 8 GB 512 GB', '联想 IdeaPad Slim 3 锐龙5 8GB 512GB', 'Lenovo IdeaPad Slim 3 Ryzen 5 8 GB 512 GB', 'Laptop Lenovo IdeaPad Slim 3 con procesador AMD Ryzen 5, 8 GB de RAM y SSD de 512 GB para trabajo diario.', '联想 IdeaPad Slim 3 笔记本，AMD锐龙5处理器，8GB内存，512GB固态硬盘。', 'Lenovo IdeaPad Slim 3 laptop with AMD Ryzen 5 processor, 8 GB RAM and 512 GB SSD.', 15999, 17999, 'MXN', 18, 12, 6, '6', 'ON_SHELF', '0', 60, '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `goods_code`, `brand`, `model`, `name_es`, `name_zh`, `name_en`, `description_es`, `description_zh`, `description_en`, `price`, `original_price`, `currency`, `stock_quantity`, `warranty_months`, `cover_oss_id`, `image_oss_ids`, `status`, `is_hot`, `sort_order`, `del_flag`) VALUES (910000000000005706, 910000000000005004, 'FOL-LG-55UHD', 'LG', '55UR7800PSA', 'LG Smart TV 55 pulgadas UHD 4K', 'LG 55英寸 UHD 4K 智能电视', 'LG 55-inch UHD 4K Smart TV', 'Televisor LG UHD 4K de 55 pulgadas con procesador a5 Gen5 AI, webOS y HDR10 Pro.', 'LG 55英寸 UHD 4K智能电视，搭载a5 Gen5 AI处理器，webOS系统，支持HDR10 Pro。', 'LG 55-inch UHD 4K smart TV with a5 Gen5 AI processor, webOS and HDR10 Pro support.', 12999, 14999, 'MXN', 10, 12, 7, '7', 'ON_SHELF', '1', 70, '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `goods_code`, `brand`, `model`, `name_es`, `name_zh`, `name_en`, `description_es`, `description_zh`, `description_en`, `price`, `original_price`, `currency`, `stock_quantity`, `warranty_months`, `cover_oss_id`, `image_oss_ids`, `status`, `is_hot`, `sort_order`, `del_flag`) VALUES (910000000000005707, 910000000000005003, 'FOL-SO-WH1000XM5', 'Sony', 'WH-1000XM5', 'Sony WH-1000XM5 Audifonos inalambricos', '索尼 WH-1000XM5 无线降噪耳机', 'Sony WH-1000XM5 Wireless Headphones', 'Audifonos inalambricos con cancelacion de ruido, bateria de hasta 30 horas y conexion Bluetooth multipunto.', '支持主动降噪的无线耳机，续航最高30小时，支持蓝牙多点连接。', 'Wireless noise-canceling headphones with up to 30 hours of battery life and multipoint Bluetooth.', 7999, 8999, 'MXN', 14, 12, 8, '8', 'ON_SHELF', '0', 80, '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `goods_code`, `brand`, `model`, `name_es`, `name_zh`, `name_en`, `description_es`, `description_zh`, `description_en`, `price`, `original_price`, `currency`, `stock_quantity`, `warranty_months`, `cover_oss_id`, `image_oss_ids`, `status`, `is_hot`, `sort_order`, `del_flag`) VALUES (910000000000005708, 910000000000005007, 'FOL-XM-BAND9', 'Xiaomi', 'Smart Band 9', 'Xiaomi Smart Band 9', '小米手环 9', 'Xiaomi Smart Band 9', 'Pulsera de actividad con pantalla AMOLED de 1.62 pulgadas, monitoreo de frecuencia cardiaca y hasta 21 dias de bateria.', '1.62英寸AMOLED屏幕智能手环，支持心率监测，续航最高21天。', 'Fitness band with a 1.62-inch AMOLED display, heart rate monitoring and up to 21 days of battery life.', 999, 1199, 'MXN', 50, 12, 9, '9', 'ON_SHELF', '1', 90, '0');
INSERT INTO `mall_goods` (`goods_id`, `category_id`, `goods_code`, `brand`, `model`, `name_es`, `name_zh`, `name_en`, `description_es`, `description_zh`, `description_en`, `price`, `original_price`, `currency`, `stock_quantity`, `warranty_months`, `cover_oss_id`, `image_oss_ids`, `status`, `is_hot`, `sort_order`, `del_flag`) VALUES (910000000000005709, 910000000000005005, 'FOL-WP-LAV8KG', 'Whirlpool', '8MWTW2024WJM', 'Whirlpool Lavadora de carga frontal 8 kg', '惠而浦 8 公斤滚筒洗衣机', 'Whirlpool 8 kg Front Load Washing Machine', 'Lavadora de carga frontal Whirlpool de 8 kg con 16 ciclos de lavado y tecnologia 6th Sense.', '惠而浦8公斤滚筒洗衣机，提供16种洗涤程序，配备6th Sense智能感应技术。', 'Whirlpool 8 kg front-load washing machine with 16 wash cycles and 6th Sense technology.', 16999, 18999, 'MXN', 8, 24, 10, '10', 'ON_SHELF', '0', 100, '0');

-- mall_store (10 realistic rows)
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `phone`, `whatsapp`, `business_hours`, `state`, `municipality`, `colonia`, `street`, `num_exterior`, `num_interior`, `postal_code`, `address_reference`, `latitude`, `longitude`, `iva_rate`, `support_pickup`, `status`, `sort_order`, `del_flag`) VALUES (910000000000006500, 'FoalPay Centro Historico', 'FoalPay 历史中心店', 'FoalPay Centro Historico', '+525555010101', '+525555010101', 'Lun-Sab 10:00-20:00; Dom 11:00-18:00', 'Ciudad de Mexico', 'Cuauhtemoc', 'Centro Historico', 'Calle 5 de Febrero', '205', '', '06000', 'Frente a Plaza de la Tecnologia', 19.4319000, -99.1326000, 16.00, '1', 'ENABLE', 10, '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `phone`, `whatsapp`, `business_hours`, `state`, `municipality`, `colonia`, `street`, `num_exterior`, `num_interior`, `postal_code`, `address_reference`, `latitude`, `longitude`, `iva_rate`, `support_pickup`, `status`, `sort_order`, `del_flag`) VALUES (910000000000006501, 'FoalPay Polanco', 'FoalPay 波兰科店', 'FoalPay Polanco', '+525555010102', '+525555010102', 'Lun-Sab 11:00-21:00; Dom 12:00-19:00', 'Ciudad de Mexico', 'Miguel Hidalgo', 'Polanco', 'Av. Presidente Masaryk', '315', '', '11560', 'Cerca de Parque Lincoln', 19.4315000, -99.1965000, 16.00, '1', 'ENABLE', 20, '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `phone`, `whatsapp`, `business_hours`, `state`, `municipality`, `colonia`, `street`, `num_exterior`, `num_interior`, `postal_code`, `address_reference`, `latitude`, `longitude`, `iva_rate`, `support_pickup`, `status`, `sort_order`, `del_flag`) VALUES (910000000000006502, 'FoalPay Santa Fe', 'FoalPay 圣塔菲店', 'FoalPay Santa Fe', '+525555010103', '+525555010103', 'Lun-Dom 10:00-21:00', 'Ciudad de Mexico', 'Alvaro Obregon', 'Santa Fe', 'Av. Prolongacion Paseo de la Reforma', '400', '', '01219', 'Centro Comercial Santa Fe', 19.3664000, -99.2617000, 16.00, '1', 'ENABLE', 30, '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `phone`, `whatsapp`, `business_hours`, `state`, `municipality`, `colonia`, `street`, `num_exterior`, `num_interior`, `postal_code`, `address_reference`, `latitude`, `longitude`, `iva_rate`, `support_pickup`, `status`, `sort_order`, `del_flag`) VALUES (910000000000006503, 'FoalPay Guadalajara Chapalita', 'FoalPay 瓜达拉哈拉查帕利塔店', 'FoalPay Guadalajara Chapalita', '+523333010104', '+523333010104', 'Lun-Sab 10:00-20:00; Dom 11:00-18:00', 'Jalisco', 'Guadalajara', 'Chapalita', 'Av. Jose Guadalupe Gallo', '1200', '', '45040', 'A una cuadra de Glorieta Chapalita', 20.6744000, -103.3995000, 16.00, '1', 'ENABLE', 40, '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `phone`, `whatsapp`, `business_hours`, `state`, `municipality`, `colonia`, `street`, `num_exterior`, `num_interior`, `postal_code`, `address_reference`, `latitude`, `longitude`, `iva_rate`, `support_pickup`, `status`, `sort_order`, `del_flag`) VALUES (910000000000006504, 'FoalPay Monterrey Valle', 'FoalPay 蒙特雷瓦列店', 'FoalPay Monterrey Valle', '+528181010105', '+528181010105', 'Lun-Sab 11:00-21:00; Dom 12:00-19:00', 'Nuevo Leon', 'San Pedro Garza Garcia', 'Valle Oriente', 'Av. Manuel Gomez Morin', '350', '', '66260', 'Junto a Fashion Drive', 25.6450000, -100.3150000, 16.00, '1', 'ENABLE', 50, '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `phone`, `whatsapp`, `business_hours`, `state`, `municipality`, `colonia`, `street`, `num_exterior`, `num_interior`, `postal_code`, `address_reference`, `latitude`, `longitude`, `iva_rate`, `support_pickup`, `status`, `sort_order`, `del_flag`) VALUES (910000000000006505, 'FoalPay Puebla Angelopolis', 'FoalPay 普埃布拉安赫洛波利斯店', 'FoalPay Puebla Angelopolis', '+522222010106', '+522222010106', 'Lun-Dom 11:00-20:00', 'Puebla', 'San Andres Cholula', 'Reserva Territorial Atlixcayotl', 'Blvd. del Nino Poblano', '2900', '', '72810', 'Zona Angelopolis', 19.0200000, -98.2450000, 16.00, '1', 'ENABLE', 60, '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `phone`, `whatsapp`, `business_hours`, `state`, `municipality`, `colonia`, `street`, `num_exterior`, `num_interior`, `postal_code`, `address_reference`, `latitude`, `longitude`, `iva_rate`, `support_pickup`, `status`, `sort_order`, `del_flag`) VALUES (910000000000006506, 'FoalPay Queretaro Juriquilla', 'FoalPay 克雷塔罗胡里基利亚店', 'FoalPay Queretaro Juriquilla', '+524421010107', '+524421010107', 'Lun-Sab 10:00-20:00; Dom 11:00-18:00', 'Queretaro', 'Queretaro', 'Juriquilla', 'Blvd. Universidades', '560', '', '76226', 'Frente a Plaza Juriquilla', 20.6900000, -100.4500000, 16.00, '1', 'ENABLE', 70, '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `phone`, `whatsapp`, `business_hours`, `state`, `municipality`, `colonia`, `street`, `num_exterior`, `num_interior`, `postal_code`, `address_reference`, `latitude`, `longitude`, `iva_rate`, `support_pickup`, `status`, `sort_order`, `del_flag`) VALUES (910000000000006507, 'FoalPay Merida Altabrisa', 'FoalPay 梅里达阿尔塔布里萨店', 'FoalPay Merida Altabrisa', '+529991010108', '+529991010108', 'Lun-Sab 10:00-21:00; Dom 12:00-19:00', 'Yucatan', 'Merida', 'Altabrisa', 'Calle 7', '310', '', '97130', 'Zona Altabrisa', 21.0100000, -89.5900000, 16.00, '1', 'ENABLE', 80, '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `phone`, `whatsapp`, `business_hours`, `state`, `municipality`, `colonia`, `street`, `num_exterior`, `num_interior`, `postal_code`, `address_reference`, `latitude`, `longitude`, `iva_rate`, `support_pickup`, `status`, `sort_order`, `del_flag`) VALUES (910000000000006508, 'FoalPay Tijuana Rio', 'FoalPay 蒂华纳河区店', 'FoalPay Tijuana Rio', '+526641010109', '+526641010109', 'Lun-Sab 10:00-20:00; Dom 11:00-18:00', 'Baja California', 'Tijuana', 'Zona Rio', 'Paseo de los Heroes', '10550', '', '22010', 'Zona Rio', 32.5220000, -117.0200000, 16.00, '1', 'ENABLE', 90, '0');
INSERT INTO `mall_store` (`store_id`, `name_es`, `name_zh`, `name_en`, `phone`, `whatsapp`, `business_hours`, `state`, `municipality`, `colonia`, `street`, `num_exterior`, `num_interior`, `postal_code`, `address_reference`, `latitude`, `longitude`, `iva_rate`, `support_pickup`, `status`, `sort_order`, `del_flag`) VALUES (910000000000006509, 'FoalPay Cancun Puerto Cancun', 'FoalPay 坎昆坎昆港店', 'FoalPay Cancun Puerto Cancun', '+529981010110', '+529981010110', 'Lun-Dom 11:00-21:00', 'Quintana Roo', 'Benito Juarez', 'Puerto Cancun', 'Blvd. Kukulcan', '2.5', 'Km', '77500', 'Puerto Cancun Town Center', 21.1560000, -86.8040000, 16.00, '1', 'ENABLE', 100, '0');

-- Local demo staff for the Centro Historico showroom; change the password before any shared use.
INSERT INTO `store_employee` (`employee_id`, `username`, `password_hash`, `employee_name`, `status`, `channel`) VALUES (910000000000006700, 'mariana.centro', '$2a$10$5ug1ds2yI/OvT.MN.Lp2nu5xKDua5V1mU522sDSHKPsL6igM2RxvG', 'Mariana Lopez Vargas', 'ENABLE', 'INTERNAL');
INSERT INTO `store_employee_store` (`mapping_id`, `employee_id`, `store_id`, `status`, `permissions`) VALUES (910000000000006800, 910000000000006700, 910000000000006500, 'ENABLE', 'store:*');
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
