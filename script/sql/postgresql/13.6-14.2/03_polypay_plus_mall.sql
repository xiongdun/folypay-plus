-- ============================================================
-- FolyPay-Plus full rebuild | dialect: postgres 13.6 / 14.2
-- Physical database: polypay_plus_mall
-- Logical module(s): ry-mall
-- DESTRUCTIVE / 破坏性初始化：会删除本脚本管理的全部对象及数据，然后从零重建。
-- 仅用于从零初始化；不可作为保留存量数据的升级脚本。执行前必须备份并连接正确目标库。
-- This rebuild script is intentionally destructive. It does not preserve existing data.
-- Compatible with PostgreSQL 13.6 and 14.2. 建议使用 psql -v ON_ERROR_STOP=1 执行。
-- ============================================================

-- 1. Reset managed objects
BEGIN;
DROP TABLE IF EXISTS "mall_purchase_process" CASCADE;
DROP TABLE IF EXISTS "mall_visit_pass" CASCADE;
DROP TABLE IF EXISTS "mall_store_visit" CASCADE;
DROP TABLE IF EXISTS "mall_purchase_process_event" CASCADE;
DROP TABLE IF EXISTS "mall_collection_order" CASCADE;
DROP TABLE IF EXISTS "mall_collection_refund" CASCADE;
DROP TABLE IF EXISTS "mall_purchase_order_request" CASCADE;
DROP TABLE IF EXISTS "mall_purchase_outbox" CASCADE;
DROP TABLE IF EXISTS "mall_fulfillment_profile" CASCADE;
DROP TABLE IF EXISTS "mall_order_delivery" CASCADE;
DROP TABLE IF EXISTS "store_upload_ticket" CASCADE;
DROP TABLE IF EXISTS "store_upload_session" CASCADE;
DROP TABLE IF EXISTS "store_outbox" CASCADE;
DROP TABLE IF EXISTS "store_order_request" CASCADE;
DROP TABLE IF EXISTS "store_operation_audit" CASCADE;
DROP TABLE IF EXISTS "store_evidence" CASCADE;
DROP TABLE IF EXISTS "store_employee_store" CASCADE;
DROP TABLE IF EXISTS "store_employee" CASCADE;
DROP TABLE IF EXISTS "store_delivery_request" CASCADE;
DROP TABLE IF EXISTS "mall_store" CASCADE;
DROP TABLE IF EXISTS "mall_promotion_goods" CASCADE;
DROP TABLE IF EXISTS "mall_promotion" CASCADE;
DROP TABLE IF EXISTS "mall_order_item" CASCADE;
DROP TABLE IF EXISTS "mall_order" CASCADE;
DROP TABLE IF EXISTS "mall_member" CASCADE;
DROP TABLE IF EXISTS "mall_installment_submission" CASCADE;
DROP TABLE IF EXISTS "mall_installment_draft" CASCADE;
DROP TABLE IF EXISTS "mall_goods" CASCADE;
DROP TABLE IF EXISTS "mall_foal_sync_checkpoint" CASCADE;
DROP TABLE IF EXISTS "mall_foal_reconcile_difference" CASCADE;
DROP TABLE IF EXISTS "mall_foal_outbox_event" CASCADE;
DROP TABLE IF EXISTS "mall_foal_inbound_event" CASCADE;
DROP TABLE IF EXISTS "mall_foal_external_mapping" CASCADE;
DROP TABLE IF EXISTS "mall_foal_channel_request" CASCADE;
DROP TABLE IF EXISTS "mall_category" CASCADE;
DROP TABLE IF EXISTS "mall_banner" CASCADE;
COMMIT;


-- 2. Final tables and indexes
BEGIN;
CREATE TABLE "mall_banner" (
  "banner_id" bigint NOT NULL,
  "title_es" varchar(128) DEFAULT '',
  "title_zh" varchar(128) DEFAULT '',
  "title_en" varchar(128) DEFAULT '',
  "image_oss_id" bigint NOT NULL,
  "target_type" varchar(16) DEFAULT 'NONE',
  "target_value" varchar(255) DEFAULT '',
  "sort_order" integer DEFAULT 0,
  "status" varchar(16) DEFAULT 'ENABLE',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("banner_id")
);
COMMENT ON TABLE "mall_banner" IS '轮播图表';
COMMENT ON COLUMN "mall_banner"."banner_id" IS '轮播图ID';
COMMENT ON COLUMN "mall_banner"."title_es" IS '西班牙语标题';
COMMENT ON COLUMN "mall_banner"."title_zh" IS '中文标题';
COMMENT ON COLUMN "mall_banner"."title_en" IS '英文标题';
COMMENT ON COLUMN "mall_banner"."image_oss_id" IS '图片OSS文件编号';
COMMENT ON COLUMN "mall_banner"."target_type" IS '点击动作(NONE无 GOODS商品详情 PROMOTION促销活动 URL外部地址)';
COMMENT ON COLUMN "mall_banner"."target_value" IS '点击目标值(商品ID/活动ID/地址)';
COMMENT ON COLUMN "mall_banner"."sort_order" IS '显示顺序(越小越靠前)';
COMMENT ON COLUMN "mall_banner"."status" IS '状态(ENABLE启用 DISABLE停用)';
COMMENT ON COLUMN "mall_banner"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_banner"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_banner"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_banner"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_banner"."update_time" IS '更新时间';
COMMENT ON COLUMN "mall_banner"."remark" IS '备注';
COMMENT ON COLUMN "mall_banner"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_mall_banner_status" ON "mall_banner" ("status", "sort_order");
CREATE TABLE "mall_category" (
  "category_id" bigint NOT NULL,
  "parent_id" bigint DEFAULT 0,
  "name_es" varchar(64) DEFAULT '',
  "name_zh" varchar(64) DEFAULT '',
  "name_en" varchar(64) DEFAULT '',
  "icon_oss_id" bigint,
  "sort_order" integer DEFAULT 0,
  "status" varchar(16) DEFAULT 'ENABLE',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("category_id")
);
COMMENT ON TABLE "mall_category" IS '商品分类表';
COMMENT ON COLUMN "mall_category"."category_id" IS '分类ID';
COMMENT ON COLUMN "mall_category"."parent_id" IS '上级分类ID(0为一级分类,最多两级)';
COMMENT ON COLUMN "mall_category"."name_es" IS '西班牙语分类名(必填)';
COMMENT ON COLUMN "mall_category"."name_zh" IS '中文分类名';
COMMENT ON COLUMN "mall_category"."name_en" IS '英文分类名';
COMMENT ON COLUMN "mall_category"."icon_oss_id" IS '分类图标OSS文件编号';
COMMENT ON COLUMN "mall_category"."sort_order" IS '显示顺序(越小越靠前)';
COMMENT ON COLUMN "mall_category"."status" IS '状态(ENABLE启用 DISABLE停用)';
COMMENT ON COLUMN "mall_category"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_category"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_category"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_category"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_category"."update_time" IS '更新时间';
COMMENT ON COLUMN "mall_category"."remark" IS '备注';
COMMENT ON COLUMN "mall_category"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_mall_category_parent" ON "mall_category" ("parent_id", "status", "sort_order");
CREATE TABLE "mall_foal_channel_request" (
  "request_pk" bigint NOT NULL,
  "request_id" varchar(128) NOT NULL,
  "operation" varchar(32) NOT NULL,
  "internal_order_no" varchar(64) NOT NULL,
  "external_order_no" varchar(128),
  "customer_no" varchar(128),
  "store_no" varchar(128),
  "request_payload" text,
  "payload_hash" char(64) NOT NULL,
  "status" varchar(24) NOT NULL,
  "attempt_count" integer NOT NULL DEFAULT 0,
  "trace_id" varchar(192),
  "cost_ms" bigint,
  "error_category" varchar(64),
  "recovery_status" varchar(32),
  "channel_status" integer,
  "event_time" timestamp(3),
  "next_retry_time" timestamp(3),
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  "update_by" bigint,
  "update_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY ("request_pk")
);
COMMENT ON TABLE "mall_foal_channel_request" IS 'FOAL本地请求事实及查单恢复';
CREATE INDEX "idx_mall_foal_request_internal" ON "mall_foal_channel_request" ("internal_order_no", "operation");
CREATE INDEX "idx_mall_foal_request_event" ON "mall_foal_channel_request" ("operation", "event_time");
CREATE UNIQUE INDEX "uk_mall_foal_request_external" ON "mall_foal_channel_request" ("operation", "external_order_no");
CREATE UNIQUE INDEX "uk_mall_foal_request_biz" ON "mall_foal_channel_request" ("operation", "request_id");
CREATE INDEX "idx_mall_foal_request_recovery" ON "mall_foal_channel_request" ("status", "next_retry_time");
CREATE TABLE "mall_foal_external_mapping" (
  "mapping_id" bigint NOT NULL,
  "mapping_type" varchar(32) NOT NULL,
  "external_id" varchar(128) NOT NULL,
  "internal_id" varchar(128),
  "owner_system" varchar(16) NOT NULL,
  "payload_data" text,
  "payload_hash" char(64),
  "external_updated_time" varchar(64),
  "sync_version" varchar(64),
  "last_event_time" timestamp(3),
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  "update_by" bigint,
  "update_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY ("mapping_id")
);
COMMENT ON TABLE "mall_foal_external_mapping" IS 'FOAL外部标识与内部映射';
CREATE UNIQUE INDEX "uk_mall_foal_mapping_external" ON "mall_foal_external_mapping" ("mapping_type", "external_id");
CREATE UNIQUE INDEX "uk_mall_foal_mapping_internal" ON "mall_foal_external_mapping" ("mapping_type", "internal_id");
CREATE INDEX "idx_mall_foal_mapping_sync" ON "mall_foal_external_mapping" ("mapping_type", "sync_version");
CREATE INDEX "idx_mall_foal_mapping_owner" ON "mall_foal_external_mapping" ("owner_system", "internal_id");
CREATE TABLE "mall_foal_inbound_event" (
  "event_pk" bigint NOT NULL,
  "event_id" varchar(128) NOT NULL,
  "nonce" varchar(128) NOT NULL,
  "channel_code" varchar(64) NOT NULL,
  "event_type" varchar(64) NOT NULL,
  "event_timestamp" bigint NOT NULL,
  "received_time" timestamp(3) NOT NULL,
  "order_no" varchar(128) NOT NULL,
  "vin" varchar(32),
  "owner_system" varchar(16) NOT NULL,
  "status" varchar(32) NOT NULL,
  "payload_data" text,
  "payload_hash" char(64) NOT NULL,
  "error_reason" varchar(128),
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  "update_by" bigint,
  "update_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY ("event_pk")
);
COMMENT ON TABLE "mall_foal_inbound_event" IS 'FOAL入站事件防重归属和异常队列';
CREATE UNIQUE INDEX "uk_mall_foal_event_id" ON "mall_foal_inbound_event" ("event_id");
CREATE UNIQUE INDEX "uk_mall_foal_event_nonce" ON "mall_foal_inbound_event" ("channel_code", "nonce");
CREATE INDEX "idx_mall_foal_event_order" ON "mall_foal_inbound_event" ("order_no", "event_timestamp");
CREATE INDEX "idx_mall_foal_event_exception" ON "mall_foal_inbound_event" ("status", "received_time");
CREATE TABLE "mall_foal_outbox_event" (
  "outbox_id" bigint NOT NULL,
  "event_id" varchar(256) NOT NULL,
  "event_type" varchar(64) NOT NULL,
  "order_no" varchar(128) NOT NULL,
  "request_id" varchar(128) NOT NULL,
  "payload_data" text,
  "payload_hash" char(64) NOT NULL,
  "status" varchar(24) NOT NULL,
  "retry_count" integer NOT NULL DEFAULT 0,
  "max_retry_count" integer NOT NULL DEFAULT 20,
  "next_retry_time" timestamp(3),
  "last_attempt_time" timestamp(3),
  "published_time" timestamp(3),
  "cost_ms" bigint,
  "last_error" varchar(128),
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  "update_by" bigint,
  "update_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY ("outbox_id")
);
COMMENT ON TABLE "mall_foal_outbox_event" IS 'FOAL签约和交付通知Outbox';
CREATE UNIQUE INDEX "uk_mall_foal_outbox_event" ON "mall_foal_outbox_event" ("event_id");
CREATE INDEX "idx_mall_foal_outbox_order" ON "mall_foal_outbox_event" ("order_no", "event_type");
CREATE INDEX "idx_mall_foal_outbox_retry" ON "mall_foal_outbox_event" ("status", "next_retry_time");
CREATE TABLE "mall_foal_reconcile_difference" (
  "difference_id" bigint NOT NULL,
  "business_date" date NOT NULL,
  "zone_id" varchar(64) NOT NULL,
  "difference_type" varchar(64) NOT NULL,
  "order_no" varchar(128) NOT NULL,
  "external_evidence" text,
  "snapshot_hash" char(64) NOT NULL,
  "status" varchar(32) NOT NULL,
  "resolution" varchar(1024),
  "operator_name" varchar(128),
  "recovery_request_id" varchar(128),
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  "update_by" bigint,
  "update_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY ("difference_id")
);
COMMENT ON TABLE "mall_foal_reconcile_difference" IS 'FOAL按业务日对账差异和恢复证据';
CREATE INDEX "idx_mall_foal_reconcile_order" ON "mall_foal_reconcile_difference" ("order_no", "business_date");
CREATE INDEX "idx_mall_foal_reconcile_status" ON "mall_foal_reconcile_difference" ("status", "business_date");
CREATE UNIQUE INDEX "uk_mall_foal_reconcile_snapshot" ON "mall_foal_reconcile_difference" ("business_date", "difference_type", "order_no", "snapshot_hash");
CREATE TABLE "mall_foal_sync_checkpoint" (
  "checkpoint_id" bigint NOT NULL,
  "sync_type" varchar(32) NOT NULL,
  "sync_version" varchar(64) NOT NULL,
  "consistent_version" varchar(64),
  "next_page" integer NOT NULL DEFAULT 1,
  "status" varchar(24) NOT NULL,
  "window_start" timestamp(3),
  "window_end" timestamp(3),
  "checkpoint_time" timestamp(3),
  "last_success_time" timestamp(3),
  "item_count" bigint NOT NULL DEFAULT 0,
  "last_error" varchar(128),
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  "update_by" bigint,
  "update_time" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY ("checkpoint_id")
);
COMMENT ON TABLE "mall_foal_sync_checkpoint" IS 'FOAL增量同步检查点和最后一致版本';
CREATE UNIQUE INDEX "uk_mall_foal_checkpoint_type" ON "mall_foal_sync_checkpoint" ("sync_type");
CREATE INDEX "idx_mall_foal_checkpoint_status" ON "mall_foal_sync_checkpoint" ("status", "checkpoint_time");
CREATE TABLE "mall_goods" (
  "goods_id" bigint NOT NULL,
  "category_id" bigint NOT NULL,
  "goods_code" varchar(64) DEFAULT '',
  "brand" varchar(64) DEFAULT '',
  "model" varchar(128) DEFAULT '',
  "name_es" varchar(128) DEFAULT '',
  "name_zh" varchar(128) DEFAULT '',
  "name_en" varchar(128) DEFAULT '',
  "description_es" text,
  "description_zh" text,
  "description_en" text,
  "price" numeric(18,2) DEFAULT 0.00,
  "original_price" numeric(18,2),
  "currency" char(3) DEFAULT 'MXN',
  "stock_quantity" integer DEFAULT 0,
  "warranty_months" integer DEFAULT 0,
  "cover_oss_id" bigint NOT NULL,
  "image_oss_ids" varchar(500) DEFAULT '',
  "status" varchar(16) DEFAULT 'OFF_SHELF',
  "is_hot" char(1) DEFAULT '0',
  "sort_order" integer DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("goods_id")
);
COMMENT ON TABLE "mall_goods" IS '商品表';
COMMENT ON COLUMN "mall_goods"."goods_id" IS '商品ID';
COMMENT ON COLUMN "mall_goods"."category_id" IS '所属分类ID';
COMMENT ON COLUMN "mall_goods"."goods_code" IS '商品编码(唯一)';
COMMENT ON COLUMN "mall_goods"."brand" IS '品牌';
COMMENT ON COLUMN "mall_goods"."model" IS '型号';
COMMENT ON COLUMN "mall_goods"."name_es" IS '西班牙语商品名(必填)';
COMMENT ON COLUMN "mall_goods"."name_zh" IS '中文商品名';
COMMENT ON COLUMN "mall_goods"."name_en" IS '英文商品名';
COMMENT ON COLUMN "mall_goods"."description_es" IS '西班牙语商品描述';
COMMENT ON COLUMN "mall_goods"."description_zh" IS '中文商品描述';
COMMENT ON COLUMN "mall_goods"."description_en" IS '英文商品描述';
COMMENT ON COLUMN "mall_goods"."price" IS '售价(含增值税)';
COMMENT ON COLUMN "mall_goods"."original_price" IS '划线价(仅用于展示折扣,不低于售价)';
COMMENT ON COLUMN "mall_goods"."currency" IS '币种(默认MXN)';
COMMENT ON COLUMN "mall_goods"."stock_quantity" IS '库存数量(商品总库存,不按门店区分)';
COMMENT ON COLUMN "mall_goods"."warranty_months" IS '保修月数';
COMMENT ON COLUMN "mall_goods"."cover_oss_id" IS '封面图OSS文件编号';
COMMENT ON COLUMN "mall_goods"."image_oss_ids" IS '详情图OSS文件编号(逗号分隔)';
COMMENT ON COLUMN "mall_goods"."status" IS '上架状态(ON_SHELF上架 OFF_SHELF下架)';
COMMENT ON COLUMN "mall_goods"."is_hot" IS '是否热门商品(0否 1是)';
COMMENT ON COLUMN "mall_goods"."sort_order" IS '显示顺序(越小越靠前)';
COMMENT ON COLUMN "mall_goods"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_goods"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_goods"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_goods"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_goods"."update_time" IS '更新时间';
COMMENT ON COLUMN "mall_goods"."remark" IS '备注';
COMMENT ON COLUMN "mall_goods"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_mall_goods_code" ON "mall_goods" ("goods_code");
CREATE INDEX "idx_mall_goods_category" ON "mall_goods" ("category_id", "status", "sort_order");
CREATE INDEX "idx_mall_goods_hot" ON "mall_goods" ("is_hot", "status", "sort_order");
CREATE TABLE "mall_installment_draft" (
  "draft_id" bigint NOT NULL,
  "order_id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "section" varchar(32) NOT NULL,
  "content" text NOT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "del_flag" char(1) NOT NULL DEFAULT '0',
  PRIMARY KEY ("draft_id"),
  CONSTRAINT "ck_mall_installment_draft_version" CHECK (version >= 0)
);
COMMENT ON TABLE "mall_installment_draft" IS '商城客户分期分步草稿表';
COMMENT ON COLUMN "mall_installment_draft"."draft_id" IS '草稿ID';
COMMENT ON COLUMN "mall_installment_draft"."order_id" IS '商城订单ID';
COMMENT ON COLUMN "mall_installment_draft"."user_id" IS '下单客户账号ID';
COMMENT ON COLUMN "mall_installment_draft"."section" IS '草稿分步(PERSONAL/ADDRESS/EMPLOYMENT/CONTACTS/BANK/DOCUMENTS/CONSENTS)';
COMMENT ON COLUMN "mall_installment_draft"."content" IS '分步JSON密文,空内容不得覆盖非空内容';
COMMENT ON COLUMN "mall_installment_draft"."version" IS '乐观锁版本,首次保存为1';
COMMENT ON COLUMN "mall_installment_draft"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_installment_draft"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_installment_draft"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_installment_draft"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_installment_draft"."update_time" IS '更新时间';
COMMENT ON COLUMN "mall_installment_draft"."del_flag" IS '删除标志(0存在 1删除)';
CREATE UNIQUE INDEX "uk_mall_installment_draft" ON "mall_installment_draft" ("order_id", "user_id", "section");
CREATE INDEX "idx_mall_installment_draft_user" ON "mall_installment_draft" ("user_id", "order_id", "update_time");
CREATE TABLE "mall_installment_submission" (
  "submission_id" bigint NOT NULL,
  "order_id" bigint NOT NULL,
  "order_no" varchar(32) NOT NULL,
  "user_id" bigint NOT NULL,
  "request_id" varchar(64) NOT NULL,
  "credit_apply_no" varchar(64) NOT NULL,
  "request_payload" text NOT NULL,
  "payload_hash" char(64) NOT NULL,
  "status" varchar(16) NOT NULL,
  "result_payload" text,
  "result_message" varchar(500),
  "accepted_time" timestamp,
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  PRIMARY KEY ("submission_id"),
  CONSTRAINT "ck_mall_installment_submit_version" CHECK (version >= 0)
);
COMMENT ON TABLE "mall_installment_submission" IS '商城客户正式资料提交幂等记录表';
COMMENT ON COLUMN "mall_installment_submission"."submission_id" IS '提交记录ID';
COMMENT ON COLUMN "mall_installment_submission"."order_id" IS '商城订单ID';
COMMENT ON COLUMN "mall_installment_submission"."order_no" IS '商城订单编号';
COMMENT ON COLUMN "mall_installment_submission"."user_id" IS '下单客户账号ID';
COMMENT ON COLUMN "mall_installment_submission"."request_id" IS '客户端请求流水号,与订单号组成幂等键';
COMMENT ON COLUMN "mall_installment_submission"."credit_apply_no" IS '原授信申请编号,禁止创建第二份申请';
COMMENT ON COLUMN "mall_installment_submission"."request_payload" IS '原始进件报文密文,用于原报文关联和超时恢复';
COMMENT ON COLUMN "mall_installment_submission"."payload_hash" IS '原始进件报文SHA-256,用于拒绝同键不同报文';
COMMENT ON COLUMN "mall_installment_submission"."status" IS '提交状态(PENDING/ACCEPTED/PROCESSING/REJECTED/UNKNOWN)';
COMMENT ON COLUMN "mall_installment_submission"."result_payload" IS 'credit受理回执摘要,不含敏感原始报文';
COMMENT ON COLUMN "mall_installment_submission"."result_message" IS '脱敏结果或错误摘要';
COMMENT ON COLUMN "mall_installment_submission"."accepted_time" IS '首次正式受理时间';
COMMENT ON COLUMN "mall_installment_submission"."version" IS '乐观锁版本';
COMMENT ON COLUMN "mall_installment_submission"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_installment_submission"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_installment_submission"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_installment_submission"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_installment_submission"."update_time" IS '更新时间';
CREATE INDEX "idx_mall_installment_submit_apply" ON "mall_installment_submission" ("credit_apply_no", "status");
CREATE UNIQUE INDEX "uk_mall_installment_submit_req" ON "mall_installment_submission" ("order_no", "request_id");
CREATE INDEX "idx_mall_installment_submit_owner" ON "mall_installment_submission" ("order_id", "user_id", "status", "submission_id");
CREATE TABLE "mall_member" (
  "member_id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "lang" varchar(8) DEFAULT 'es',
  "default_store_id" bigint,
  "last_latitude" numeric(10,7),
  "last_longitude" numeric(11,7),
  "last_locate_time" timestamp,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("member_id")
);
COMMENT ON TABLE "mall_member" IS '客户商城偏好表';
COMMENT ON COLUMN "mall_member"."member_id" IS '主键';
COMMENT ON COLUMN "mall_member"."user_id" IS '客户账号ID(关联sys_user.user_id)';
COMMENT ON COLUMN "mall_member"."lang" IS '界面语言(es西班牙语 zh中文 en英文)';
COMMENT ON COLUMN "mall_member"."default_store_id" IS '常用门店ID';
COMMENT ON COLUMN "mall_member"."last_latitude" IS '最近一次定位纬度';
COMMENT ON COLUMN "mall_member"."last_longitude" IS '最近一次定位经度';
COMMENT ON COLUMN "mall_member"."last_locate_time" IS '最近一次定位时间';
COMMENT ON COLUMN "mall_member"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_member"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_member"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_member"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_member"."update_time" IS '更新时间';
COMMENT ON COLUMN "mall_member"."del_flag" IS '删除标志(0存在 1删除)';
CREATE UNIQUE INDEX "uk_mall_member_user" ON "mall_member" ("user_id");
CREATE TABLE "mall_order" (
  "order_id" bigint NOT NULL,
  "order_no" varchar(32) DEFAULT '',
  "pickup_code" varchar(16) DEFAULT '',
  "user_id" bigint NOT NULL,
  "store_id" bigint NOT NULL,
  "store_name_es" varchar(128) DEFAULT '',
  "store_name_zh" varchar(128) DEFAULT '',
  "store_name_en" varchar(128) DEFAULT '',
  "contact_name" varchar(64) DEFAULT '',
  "contact_phone" varchar(20) DEFAULT '',
  "total_amount" numeric(18,2) DEFAULT 0.00,
  "iva_rate" numeric(5,2) DEFAULT 16.00,
  "iva_amount" numeric(18,2) DEFAULT 0.00,
  "subtotal_amount" numeric(18,2) DEFAULT 0.00,
  "currency" char(3) DEFAULT 'MXN',
  "invoice_required" char(1) DEFAULT '0',
  "invoice_rfc" varchar(13) DEFAULT '',
  "invoice_name" varchar(255) DEFAULT '',
  "invoice_tax_regime" varchar(8) DEFAULT '',
  "invoice_postal_code" varchar(10) DEFAULT '',
  "pay_type" varchar(32) DEFAULT 'CASH_ON_PICKUP',
  "status" varchar(16) DEFAULT 'UNPAID',
  "finish_time" timestamp,
  "cancel_time" timestamp,
  "cancel_by" varchar(16) DEFAULT '',
  "cancel_reason" varchar(255) DEFAULT '',
  "user_remark" varchar(500) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "down_payment_status" varchar(24) DEFAULT 'NOT_STARTED',
  "down_payment_payment_no" varchar(64) DEFAULT NULL,
  "down_payment_channel" varchar(32) DEFAULT NULL,
  "down_payment_paid_time" timestamp(3) DEFAULT NULL,
  "down_payment_receipt_amount" numeric(18,2) DEFAULT NULL,
  "credit_cancel_request_id" varchar(64) DEFAULT '',
  "credit_cancel_status" varchar(16) DEFAULT '',
  "down_payment" numeric(18,2) DEFAULT 0.00,
  "installment_amount" numeric(18,2) DEFAULT 0.00,
  "installment_term" integer DEFAULT 0,
  "credit_apply_no" varchar(64) DEFAULT '',
  "credit_contract_no" varchar(64) DEFAULT '',
  "bill_no" varchar(64) DEFAULT '',
  "loan_request_id" varchar(64) DEFAULT NULL,
  "deliver_time" timestamp DEFAULT NULL,
  "repay_start_time" timestamp DEFAULT NULL,
  "loan_result_message" varchar(500) DEFAULT '',
  "source" varchar(16) DEFAULT 'CUSTOMER',
  "employee_id" bigint DEFAULT NULL,
  "store_request_id" varchar(64) DEFAULT NULL,
  "vehicle_vin" varchar(17) DEFAULT NULL,
  PRIMARY KEY ("order_id")
);
COMMENT ON TABLE "mall_order" IS '订单表';
COMMENT ON COLUMN "mall_order"."order_id" IS '订单ID';
COMMENT ON COLUMN "mall_order"."order_no" IS '订单编号(唯一)';
COMMENT ON COLUMN "mall_order"."pickup_code" IS '取货码(到店出示,唯一)';
COMMENT ON COLUMN "mall_order"."user_id" IS '下单客户账号ID';
COMMENT ON COLUMN "mall_order"."store_id" IS '自提门店ID';
COMMENT ON COLUMN "mall_order"."store_name_es" IS '下单时西班牙语门店名(冗余)';
COMMENT ON COLUMN "mall_order"."store_name_zh" IS '下单时中文门店名(冗余)';
COMMENT ON COLUMN "mall_order"."store_name_en" IS '下单时英文门店名(冗余)';
COMMENT ON COLUMN "mall_order"."contact_name" IS '联系人姓名';
COMMENT ON COLUMN "mall_order"."contact_phone" IS '联系电话(含+52国家码)';
COMMENT ON COLUMN "mall_order"."total_amount" IS '应付总金额(含增值税)';
COMMENT ON COLUMN "mall_order"."iva_rate" IS '增值税率IVA(百分比,取自自提门店)';
COMMENT ON COLUMN "mall_order"."iva_amount" IS '增值税额IVA';
COMMENT ON COLUMN "mall_order"."subtotal_amount" IS '税前金额';
COMMENT ON COLUMN "mall_order"."currency" IS '币种(默认MXN)';
COMMENT ON COLUMN "mall_order"."invoice_required" IS '是否需要发票CFDI(0否 1是)';
COMMENT ON COLUMN "mall_order"."invoice_rfc" IS '发票购方税号RFC';
COMMENT ON COLUMN "mall_order"."invoice_name" IS '发票购方名称';
COMMENT ON COLUMN "mall_order"."invoice_tax_regime" IS '发票购方税务身份(SAT税务身份代码)';
COMMENT ON COLUMN "mall_order"."invoice_postal_code" IS '发票购方税务地址邮编';
COMMENT ON COLUMN "mall_order"."pay_type" IS '支付方式(CASH_ON_PICKUP到店付款,为分期预留)';
COMMENT ON COLUMN "mall_order"."status" IS '订单状态(UNPAID待付款 COMPLETED已完成 CANCELLED已取消)';
COMMENT ON COLUMN "mall_order"."finish_time" IS '完成时间';
COMMENT ON COLUMN "mall_order"."cancel_time" IS '取消时间';
COMMENT ON COLUMN "mall_order"."cancel_by" IS '取消方(CUSTOMER客户 ADMIN后台)';
COMMENT ON COLUMN "mall_order"."cancel_reason" IS '取消原因';
COMMENT ON COLUMN "mall_order"."user_remark" IS '客户下单留言';
COMMENT ON COLUMN "mall_order"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_order"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_order"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_order"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_order"."update_time" IS '更新时间';
COMMENT ON COLUMN "mall_order"."remark" IS '备注';
COMMENT ON COLUMN "mall_order"."del_flag" IS '删除标志(0存在 1删除)';
COMMENT ON COLUMN "mall_order"."down_payment_status" IS '首付状态(NOT_STARTED/WAIT_PAY/PROCESSING/UNKNOWN/SUCCESS/FAILED/EXPIRED)';
COMMENT ON COLUMN "mall_order"."down_payment_payment_no" IS '最近首付支付单号';
COMMENT ON COLUMN "mall_order"."down_payment_channel" IS '首付渠道';
COMMENT ON COLUMN "mall_order"."down_payment_paid_time" IS '首付最终成功时间';
COMMENT ON COLUMN "mall_order"."down_payment_receipt_amount" IS '首付渠道实收金额';
COMMENT ON COLUMN "mall_order"."credit_cancel_request_id" IS '信贷取消请求编号(取消重试保持不变)';
COMMENT ON COLUMN "mall_order"."credit_cancel_status" IS '信贷取消处理状态(PENDING/SUCCESS/REJECTED)';
COMMENT ON COLUMN "mall_order"."down_payment" IS '首付金额(分期,含增值税)';
COMMENT ON COLUMN "mall_order"."installment_amount" IS '分期金额(商品价格减首付,含增值税)';
COMMENT ON COLUMN "mall_order"."installment_term" IS '分期期数';
COMMENT ON COLUMN "mall_order"."credit_apply_no" IS '授信申请编号';
COMMENT ON COLUMN "mall_order"."credit_contract_no" IS '授信合同编号';
COMMENT ON COLUMN "mall_order"."bill_no" IS '借据编号';
COMMENT ON COLUMN "mall_order"."loan_request_id" IS '用信请求编号(交付重试保持不变)';
COMMENT ON COLUMN "mall_order"."deliver_time" IS '门店交付确认时间';
COMMENT ON COLUMN "mall_order"."repay_start_time" IS '最终放款成功/还款开始时间';
COMMENT ON COLUMN "mall_order"."loan_result_message" IS '最近用信结果或失败原因';
COMMENT ON COLUMN "mall_order"."source" IS '订单来源';
COMMENT ON COLUMN "mall_order"."employee_id" IS '代客下单员工';
COMMENT ON COLUMN "mall_order"."store_request_id" IS '门店稳定请求号';
COMMENT ON COLUMN "mall_order"."vehicle_vin" IS '订单约定车辆VIN';
CREATE INDEX "idx_mall_order_bill_no" ON "mall_order" ("bill_no");
CREATE INDEX "idx_mall_order_credit_apply" ON "mall_order" ("credit_apply_no");
CREATE INDEX "idx_mall_order_loan_request" ON "mall_order" ("loan_request_id");
CREATE UNIQUE INDEX "uk_mall_order_no" ON "mall_order" ("order_no");
CREATE UNIQUE INDEX "uk_mall_order_pickup_code" ON "mall_order" ("pickup_code");
CREATE INDEX "idx_mall_order_status" ON "mall_order" ("status");
CREATE INDEX "idx_mall_order_down_payment" ON "mall_order" ("down_payment_status", "down_payment_payment_no");
CREATE INDEX "idx_mall_order_credit_cancel" ON "mall_order" ("status", "credit_cancel_status");
CREATE INDEX "idx_mall_order_store" ON "mall_order" ("store_id", "status");
CREATE UNIQUE INDEX "uk_mall_order_store_request" ON "mall_order" ("store_id", "store_request_id");
CREATE INDEX "idx_mall_order_user" ON "mall_order" ("user_id", "status");
CREATE INDEX "idx_mall_order_store_employee" ON "mall_order" ("store_id", "employee_id", "status");
CREATE TABLE "mall_order_item" (
  "order_item_id" bigint NOT NULL,
  "order_id" bigint NOT NULL,
  "goods_id" bigint NOT NULL,
  "goods_name_es" varchar(128) DEFAULT '',
  "goods_name_zh" varchar(128) DEFAULT '',
  "goods_name_en" varchar(128) DEFAULT '',
  "image_oss_id" bigint,
  "price" numeric(18,2) DEFAULT 0.00,
  "quantity" integer DEFAULT 0,
  "subtotal_amount" numeric(18,2) DEFAULT 0.00,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("order_item_id")
);
COMMENT ON TABLE "mall_order_item" IS '订单明细表';
COMMENT ON COLUMN "mall_order_item"."order_item_id" IS '订单明细ID';
COMMENT ON COLUMN "mall_order_item"."order_id" IS '订单ID';
COMMENT ON COLUMN "mall_order_item"."goods_id" IS '商品ID';
COMMENT ON COLUMN "mall_order_item"."goods_name_es" IS '下单时西班牙语商品名(冗余)';
COMMENT ON COLUMN "mall_order_item"."goods_name_zh" IS '下单时中文商品名(冗余)';
COMMENT ON COLUMN "mall_order_item"."goods_name_en" IS '下单时英文商品名(冗余)';
COMMENT ON COLUMN "mall_order_item"."image_oss_id" IS '下单时商品封面图OSS文件编号';
COMMENT ON COLUMN "mall_order_item"."price" IS '下单时单价(含增值税)';
COMMENT ON COLUMN "mall_order_item"."quantity" IS '购买数量';
COMMENT ON COLUMN "mall_order_item"."subtotal_amount" IS '小计金额(含增值税,等于单价乘以数量)';
COMMENT ON COLUMN "mall_order_item"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_order_item"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_order_item"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_order_item"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_order_item"."update_time" IS '更新时间';
COMMENT ON COLUMN "mall_order_item"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_mall_order_item_order" ON "mall_order_item" ("order_id");
CREATE TABLE "mall_promotion" (
  "promotion_id" bigint NOT NULL,
  "title_es" varchar(128) DEFAULT '',
  "title_zh" varchar(128) DEFAULT '',
  "title_en" varchar(128) DEFAULT '',
  "description_es" varchar(1000) DEFAULT '',
  "description_zh" varchar(1000) DEFAULT '',
  "description_en" varchar(1000) DEFAULT '',
  "cover_oss_id" bigint NOT NULL,
  "start_time" timestamp NOT NULL,
  "end_time" timestamp NOT NULL,
  "sort_order" integer DEFAULT 0,
  "status" varchar(16) DEFAULT 'ENABLE',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("promotion_id")
);
COMMENT ON TABLE "mall_promotion" IS '促销活动表';
COMMENT ON COLUMN "mall_promotion"."promotion_id" IS '促销活动ID';
COMMENT ON COLUMN "mall_promotion"."title_es" IS '西班牙语活动标题(必填)';
COMMENT ON COLUMN "mall_promotion"."title_zh" IS '中文活动标题';
COMMENT ON COLUMN "mall_promotion"."title_en" IS '英文活动标题';
COMMENT ON COLUMN "mall_promotion"."description_es" IS '西班牙语活动描述';
COMMENT ON COLUMN "mall_promotion"."description_zh" IS '中文活动描述';
COMMENT ON COLUMN "mall_promotion"."description_en" IS '英文活动描述';
COMMENT ON COLUMN "mall_promotion"."cover_oss_id" IS '封面图OSS文件编号';
COMMENT ON COLUMN "mall_promotion"."start_time" IS '活动开始时间(墨西哥城时间)';
COMMENT ON COLUMN "mall_promotion"."end_time" IS '活动结束时间(墨西哥城时间,须晚于开始时间)';
COMMENT ON COLUMN "mall_promotion"."sort_order" IS '显示顺序(越小越靠前)';
COMMENT ON COLUMN "mall_promotion"."status" IS '状态(ENABLE启用 DISABLE停用)';
COMMENT ON COLUMN "mall_promotion"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_promotion"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_promotion"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_promotion"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_promotion"."update_time" IS '更新时间';
COMMENT ON COLUMN "mall_promotion"."remark" IS '备注';
COMMENT ON COLUMN "mall_promotion"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_mall_promotion_time" ON "mall_promotion" ("status", "start_time", "end_time");
CREATE TABLE "mall_promotion_goods" (
  "promotion_goods_id" bigint NOT NULL,
  "promotion_id" bigint NOT NULL,
  "goods_id" bigint NOT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  PRIMARY KEY ("promotion_goods_id")
);
COMMENT ON TABLE "mall_promotion_goods" IS '促销活动商品关联表';
COMMENT ON COLUMN "mall_promotion_goods"."promotion_goods_id" IS '主键';
COMMENT ON COLUMN "mall_promotion_goods"."promotion_id" IS '促销活动ID';
COMMENT ON COLUMN "mall_promotion_goods"."goods_id" IS '商品ID';
COMMENT ON COLUMN "mall_promotion_goods"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_promotion_goods"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_promotion_goods"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_promotion_goods"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_promotion_goods"."update_time" IS '更新时间';
CREATE UNIQUE INDEX "uk_mall_promotion_goods" ON "mall_promotion_goods" ("promotion_id", "goods_id");
CREATE TABLE "mall_store" (
  "store_id" bigint NOT NULL,
  "name_es" varchar(128) DEFAULT '',
  "name_zh" varchar(128) DEFAULT '',
  "name_en" varchar(128) DEFAULT '',
  "phone" varchar(20) DEFAULT '',
  "whatsapp" varchar(20) DEFAULT '',
  "business_hours" varchar(255) DEFAULT '',
  "state" varchar(64) DEFAULT '',
  "municipality" varchar(64) DEFAULT '',
  "colonia" varchar(64) DEFAULT '',
  "street" varchar(128) DEFAULT '',
  "num_exterior" varchar(16) DEFAULT '',
  "num_interior" varchar(16) DEFAULT '',
  "postal_code" varchar(10) DEFAULT '',
  "address_reference" varchar(255) DEFAULT '',
  "latitude" numeric(10,7) NOT NULL,
  "longitude" numeric(11,7) NOT NULL,
  "iva_rate" numeric(5,2) DEFAULT 16.00,
  "support_pickup" char(1) DEFAULT '1',
  "status" varchar(16) DEFAULT 'ENABLE',
  "sort_order" integer DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("store_id")
);
COMMENT ON TABLE "mall_store" IS '门店表';
COMMENT ON COLUMN "mall_store"."store_id" IS '门店ID';
COMMENT ON COLUMN "mall_store"."name_es" IS '西班牙语门店名(必填)';
COMMENT ON COLUMN "mall_store"."name_zh" IS '中文门店名';
COMMENT ON COLUMN "mall_store"."name_en" IS '英文门店名';
COMMENT ON COLUMN "mall_store"."phone" IS '联系电话(含+52国家码)';
COMMENT ON COLUMN "mall_store"."whatsapp" IS '即时通讯号码(WhatsApp,含+52国家码)';
COMMENT ON COLUMN "mall_store"."business_hours" IS '营业时间';
COMMENT ON COLUMN "mall_store"."state" IS '州(必填)';
COMMENT ON COLUMN "mall_store"."municipality" IS '市/区(必填,城市筛选用)';
COMMENT ON COLUMN "mall_store"."colonia" IS '社区';
COMMENT ON COLUMN "mall_store"."street" IS '街道(必填)';
COMMENT ON COLUMN "mall_store"."num_exterior" IS '门牌号(外)';
COMMENT ON COLUMN "mall_store"."num_interior" IS '门牌号(内)';
COMMENT ON COLUMN "mall_store"."postal_code" IS '邮编CP';
COMMENT ON COLUMN "mall_store"."address_reference" IS '参考地标';
COMMENT ON COLUMN "mall_store"."latitude" IS '纬度(-90至90)';
COMMENT ON COLUMN "mall_store"."longitude" IS '经度(-180至180)';
COMMENT ON COLUMN "mall_store"."iva_rate" IS '适用增值税率IVA(百分比,默认16,边境优惠地区可为8)';
COMMENT ON COLUMN "mall_store"."support_pickup" IS '是否支持到店自提(0否 1是)';
COMMENT ON COLUMN "mall_store"."status" IS '状态(ENABLE启用 DISABLE停用)';
COMMENT ON COLUMN "mall_store"."sort_order" IS '显示顺序(越小越靠前)';
COMMENT ON COLUMN "mall_store"."create_dept" IS '创建部门';
COMMENT ON COLUMN "mall_store"."create_by" IS '创建者';
COMMENT ON COLUMN "mall_store"."create_time" IS '创建时间';
COMMENT ON COLUMN "mall_store"."update_by" IS '更新者';
COMMENT ON COLUMN "mall_store"."update_time" IS '更新时间';
COMMENT ON COLUMN "mall_store"."remark" IS '备注';
COMMENT ON COLUMN "mall_store"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_mall_store_municipality" ON "mall_store" ("status", "municipality");
CREATE INDEX "idx_mall_store_postal_code" ON "mall_store" ("status", "postal_code");
CREATE TABLE "store_delivery_request" (
  "delivery_id" bigint NOT NULL,
  "order_id" bigint NOT NULL,
  "store_id" bigint NOT NULL,
  "employee_id" bigint NOT NULL,
  "delivery_request_id" varchar(64) NOT NULL,
  "evidence_version" integer NOT NULL,
  "before_status" varchar(32) NOT NULL,
  "current_status" varchar(32) NOT NULL,
  "loan_request_id" varchar(64) NOT NULL,
  "recovery_reason" varchar(100) DEFAULT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("delivery_id")
);
COMMENT ON TABLE "store_delivery_request" IS '交付请求与恢复状态';
CREATE UNIQUE INDEX "uk_store_delivery_request_id" ON "store_delivery_request" ("delivery_request_id");
CREATE INDEX "idx_store_delivery_recovery" ON "store_delivery_request" ("current_status", "delivery_id");
CREATE UNIQUE INDEX "uk_store_delivery_order_request" ON "store_delivery_request" ("order_id", "delivery_request_id");
CREATE INDEX "idx_store_delivery_store" ON "store_delivery_request" ("store_id", "employee_id");
CREATE TABLE "store_employee" (
  "employee_id" bigint NOT NULL,
  "username" varchar(64) NOT NULL,
  "password_hash" varchar(100) NOT NULL,
  "employee_name" varchar(100) NOT NULL,
  "status" varchar(16) NOT NULL,
  "channel" varchar(16) NOT NULL DEFAULT 'INTERNAL',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("employee_id")
);
COMMENT ON TABLE "store_employee" IS '内部门店员工';
CREATE UNIQUE INDEX "uk_store_employee_username" ON "store_employee" ("username");
CREATE TABLE "store_employee_store" (
  "mapping_id" bigint NOT NULL,
  "employee_id" bigint NOT NULL,
  "store_id" bigint NOT NULL,
  "status" varchar(16) NOT NULL,
  "permissions" varchar(500) NOT NULL DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("mapping_id")
);
COMMENT ON TABLE "store_employee_store" IS '员工门店授权';
CREATE UNIQUE INDEX "uk_store_employee_store" ON "store_employee_store" ("employee_id", "store_id");
CREATE INDEX "idx_store_employee_store_store" ON "store_employee_store" ("store_id", "status");
CREATE TABLE "store_evidence" (
  "evidence_id" bigint NOT NULL,
  "order_id" bigint NOT NULL,
  "version" integer NOT NULL,
  "previous_version" integer DEFAULT NULL,
  "status" varchar(16) NOT NULL,
  "vin" varchar(17) DEFAULT NULL,
  "emergency_contact_name" varchar(100) DEFAULT NULL,
  "emergency_contact_phone" varchar(32) DEFAULT NULL,
  "authorization_confirmed" smallint NOT NULL DEFAULT 0,
  "images_json" text,
  "confirmation_token_hash" char(64) DEFAULT NULL,
  "correction_reason" varchar(500) DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("evidence_id")
);
COMMENT ON TABLE "store_evidence" IS '不可变交付证据版本';
CREATE UNIQUE INDEX "uk_store_evidence_version" ON "store_evidence" ("order_id", "version");
CREATE INDEX "idx_store_evidence_order" ON "store_evidence" ("order_id", "status", "version");
CREATE TABLE "store_operation_audit" (
  "audit_id" bigint NOT NULL,
  "employee_id" bigint DEFAULT NULL,
  "store_id" bigint DEFAULT NULL,
  "order_id" bigint DEFAULT NULL,
  "request_id" varchar(64) DEFAULT NULL,
  "action" varchar(40) NOT NULL,
  "evidence_version" integer DEFAULT NULL,
  "before_status" varchar(32) DEFAULT NULL,
  "after_status" varchar(32) DEFAULT NULL,
  "recovery_reason" varchar(100) DEFAULT NULL,
  "detail" varchar(500) DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("audit_id")
);
COMMENT ON TABLE "store_operation_audit" IS '门店操作审计';
CREATE INDEX "idx_store_audit_request" ON "store_operation_audit" ("request_id");
CREATE INDEX "idx_store_audit_order" ON "store_operation_audit" ("order_id", "create_time");
CREATE INDEX "idx_store_audit_employee" ON "store_operation_audit" ("employee_id", "store_id", "create_time");
CREATE TABLE "store_order_request" (
  "request_pk" bigint NOT NULL,
  "request_id" varchar(64) NOT NULL,
  "employee_id" bigint NOT NULL,
  "store_id" bigint NOT NULL,
  "order_id" bigint NOT NULL,
  "source" varchar(16) NOT NULL,
  "payload_hash" char(64) NOT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("request_pk")
);
COMMENT ON TABLE "store_order_request" IS '代客下单幂等请求';
CREATE UNIQUE INDEX "uk_store_order_request_order" ON "store_order_request" ("order_id");
CREATE INDEX "idx_store_order_employee" ON "store_order_request" ("employee_id", "store_id");
CREATE UNIQUE INDEX "uk_store_order_request" ON "store_order_request" ("store_id", "request_id");
CREATE TABLE "store_outbox" (
  "outbox_id" bigint NOT NULL,
  "event_id" varchar(100) NOT NULL,
  "order_id" bigint NOT NULL,
  "event_type" varchar(32) NOT NULL,
  "payload" text,
  "status" varchar(16) NOT NULL,
  "attempts" integer NOT NULL DEFAULT 0,
  "next_retry_at" timestamp DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("outbox_id")
);
COMMENT ON TABLE "store_outbox" IS '门店交付Outbox';
CREATE UNIQUE INDEX "uk_store_outbox_event" ON "store_outbox" ("event_id");
CREATE INDEX "idx_store_outbox_order" ON "store_outbox" ("order_id");
CREATE INDEX "idx_store_outbox_retry" ON "store_outbox" ("status", "next_retry_at");
CREATE TABLE "store_upload_session" (
  "session_id" bigint NOT NULL,
  "ticket_id" bigint NOT NULL,
  "order_id" bigint NOT NULL,
  "session_hash" char(64) NOT NULL,
  "status" varchar(16) NOT NULL,
  "expire_at" timestamp NOT NULL,
  "actions" varchar(200) NOT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("session_id")
);
COMMENT ON TABLE "store_upload_session" IS '单订单短会上传会话';
CREATE UNIQUE INDEX "uk_store_upload_session_hash" ON "store_upload_session" ("session_hash");
CREATE INDEX "idx_store_upload_session_order" ON "store_upload_session" ("order_id", "status", "expire_at");
CREATE TABLE "store_upload_ticket" (
  "ticket_id" bigint NOT NULL,
  "order_id" bigint NOT NULL,
  "store_id" bigint NOT NULL,
  "ticket_hash" char(64) NOT NULL,
  "generation" integer NOT NULL,
  "status" varchar(16) NOT NULL,
  "expire_at" timestamp NOT NULL,
  "redeemed_at" timestamp DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("ticket_id")
);
COMMENT ON TABLE "store_upload_ticket" IS '一次性上传凭证哈希';
CREATE UNIQUE INDEX "uk_store_upload_ticket_hash" ON "store_upload_ticket" ("ticket_hash");
CREATE UNIQUE INDEX "uk_store_upload_ticket_generation" ON "store_upload_ticket" ("order_id", "generation");
CREATE INDEX "idx_store_upload_ticket_order" ON "store_upload_ticket" ("order_id", "status");
CREATE INDEX "idx_store_upload_ticket_exchange" ON "store_upload_ticket" ("status", "expire_at");
COMMIT;

-- 3. ON UPDATE timestamp triggers
DROP FUNCTION IF EXISTS "folypay_set_update_time"() CASCADE;
CREATE FUNCTION "folypay_set_update_time"() RETURNS TRIGGER AS $$
BEGIN
    NEW."update_time" := CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER "trg_mall_foal_channel_request_update_time" BEFORE UPDATE ON "mall_foal_channel_request"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();
CREATE TRIGGER "trg_mall_foal_external_mapping_update_time" BEFORE UPDATE ON "mall_foal_external_mapping"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();
CREATE TRIGGER "trg_mall_foal_inbound_event_update_time" BEFORE UPDATE ON "mall_foal_inbound_event"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();
CREATE TRIGGER "trg_mall_foal_outbox_event_update_time" BEFORE UPDATE ON "mall_foal_outbox_event"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();
CREATE TRIGGER "trg_mall_foal_reconcile_difference_update_time" BEFORE UPDATE ON "mall_foal_reconcile_difference"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();
CREATE TRIGGER "trg_mall_foal_sync_checkpoint_update_time" BEFORE UPDATE ON "mall_foal_sync_checkpoint"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();

-- 4. Business test data: exactly 10 deterministic rows per table
-- Rows use the reserved TEST ID range 910000000000000000+; no real customer data.
-- store_employee rows are DISABLE with an invalid placeholder credential.
-- mall_banner (10 test rows)
INSERT INTO "mall_banner" ("banner_id", "image_oss_id", "target_type", "status", "del_flag") VALUES (910000000000004900, 1, 'NONE', 'ENABLE', '0');
INSERT INTO "mall_banner" ("banner_id", "image_oss_id", "target_type", "status", "del_flag") VALUES (910000000000004901, 2, 'NONE', 'ENABLE', '0');
INSERT INTO "mall_banner" ("banner_id", "image_oss_id", "target_type", "status", "del_flag") VALUES (910000000000004902, 3, 'NONE', 'ENABLE', '0');
INSERT INTO "mall_banner" ("banner_id", "image_oss_id", "target_type", "status", "del_flag") VALUES (910000000000004903, 4, 'NONE', 'ENABLE', '0');
INSERT INTO "mall_banner" ("banner_id", "image_oss_id", "target_type", "status", "del_flag") VALUES (910000000000004904, 5, 'NONE', 'ENABLE', '0');
INSERT INTO "mall_banner" ("banner_id", "image_oss_id", "target_type", "status", "del_flag") VALUES (910000000000004905, 6, 'NONE', 'ENABLE', '0');
INSERT INTO "mall_banner" ("banner_id", "image_oss_id", "target_type", "status", "del_flag") VALUES (910000000000004906, 7, 'NONE', 'ENABLE', '0');
INSERT INTO "mall_banner" ("banner_id", "image_oss_id", "target_type", "status", "del_flag") VALUES (910000000000004907, 8, 'NONE', 'ENABLE', '0');
INSERT INTO "mall_banner" ("banner_id", "image_oss_id", "target_type", "status", "del_flag") VALUES (910000000000004908, 9, 'NONE', 'ENABLE', '0');
INSERT INTO "mall_banner" ("banner_id", "image_oss_id", "target_type", "status", "del_flag") VALUES (910000000000004909, 10, 'NONE', 'ENABLE', '0');

-- mall_category (10 test rows)
INSERT INTO "mall_category" ("category_id", "name_es", "name_zh", "name_en", "status", "del_flag") VALUES (910000000000005000, 'TEST_NAME_ES_1', 'TEST_NAME_ZH_1', 'TEST_NAME_EN_1', 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "name_es", "name_zh", "name_en", "status", "del_flag") VALUES (910000000000005001, 'TEST_NAME_ES_2', 'TEST_NAME_ZH_2', 'TEST_NAME_EN_2', 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "name_es", "name_zh", "name_en", "status", "del_flag") VALUES (910000000000005002, 'TEST_NAME_ES_3', 'TEST_NAME_ZH_3', 'TEST_NAME_EN_3', 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "name_es", "name_zh", "name_en", "status", "del_flag") VALUES (910000000000005003, 'TEST_NAME_ES_4', 'TEST_NAME_ZH_4', 'TEST_NAME_EN_4', 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "name_es", "name_zh", "name_en", "status", "del_flag") VALUES (910000000000005004, 'TEST_NAME_ES_5', 'TEST_NAME_ZH_5', 'TEST_NAME_EN_5', 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "name_es", "name_zh", "name_en", "status", "del_flag") VALUES (910000000000005005, 'TEST_NAME_ES_6', 'TEST_NAME_ZH_6', 'TEST_NAME_EN_6', 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "name_es", "name_zh", "name_en", "status", "del_flag") VALUES (910000000000005006, 'TEST_NAME_ES_7', 'TEST_NAME_ZH_7', 'TEST_NAME_EN_7', 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "name_es", "name_zh", "name_en", "status", "del_flag") VALUES (910000000000005007, 'TEST_NAME_ES_8', 'TEST_NAME_ZH_8', 'TEST_NAME_EN_8', 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "name_es", "name_zh", "name_en", "status", "del_flag") VALUES (910000000000005008, 'TEST_NAME_ES_9', 'TEST_NAME_ZH_9', 'TEST_NAME_EN_9', 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "name_es", "name_zh", "name_en", "status", "del_flag") VALUES (910000000000005009, 'TEST_NAME_ES_10', 'TEST_NAME_ZH_10', 'TEST_NAME_EN_10', 'ENABLE', '0');

-- mall_foal_channel_request (10 test rows)
INSERT INTO "mall_foal_channel_request" ("request_pk", "request_id", "operation", "internal_order_no", "external_order_no", "payload_hash", "status", "recovery_status") VALUES (910000000000005100, 'TEST_REQUEST_ID_1', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_1', 'TEST_EXTERNAL_ORDER_NO_1', '85f2b1af0af3222ba7f774985b4cc507f50d83c812060ecfe85854c3031b9463', 'SUCCESS', 'STANDARD');
INSERT INTO "mall_foal_channel_request" ("request_pk", "request_id", "operation", "internal_order_no", "external_order_no", "payload_hash", "status", "recovery_status") VALUES (910000000000005101, 'TEST_REQUEST_ID_2', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_2', 'TEST_EXTERNAL_ORDER_NO_2', 'a53711f441a2070f0380a440574d6c3cdc530c612fd21e9e1231b8d141ec7f74', 'SUCCESS', 'STANDARD');
INSERT INTO "mall_foal_channel_request" ("request_pk", "request_id", "operation", "internal_order_no", "external_order_no", "payload_hash", "status", "recovery_status") VALUES (910000000000005102, 'TEST_REQUEST_ID_3', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_3', 'TEST_EXTERNAL_ORDER_NO_3', '3facdcd1483944ff98818a78eaf110f4a1a171e064bf89d70c84096c623a6527', 'SUCCESS', 'STANDARD');
INSERT INTO "mall_foal_channel_request" ("request_pk", "request_id", "operation", "internal_order_no", "external_order_no", "payload_hash", "status", "recovery_status") VALUES (910000000000005103, 'TEST_REQUEST_ID_4', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_4', 'TEST_EXTERNAL_ORDER_NO_4', '1e17a5541b55dcaa1bb08e185f481a2c05ce3df05f84b84f2f3529562897335b', 'SUCCESS', 'STANDARD');
INSERT INTO "mall_foal_channel_request" ("request_pk", "request_id", "operation", "internal_order_no", "external_order_no", "payload_hash", "status", "recovery_status") VALUES (910000000000005104, 'TEST_REQUEST_ID_5', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_5', 'TEST_EXTERNAL_ORDER_NO_5', '5ef9c10789def0e30f1278f9b7ba7a7eab9954905a9b1f17779753b748e58687', 'SUCCESS', 'STANDARD');
INSERT INTO "mall_foal_channel_request" ("request_pk", "request_id", "operation", "internal_order_no", "external_order_no", "payload_hash", "status", "recovery_status") VALUES (910000000000005105, 'TEST_REQUEST_ID_6', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_6', 'TEST_EXTERNAL_ORDER_NO_6', 'd3a1cfa5c2ce86608353acd7a329c8ec899dbeab201b1a347b52663f2ca4a230', 'SUCCESS', 'STANDARD');
INSERT INTO "mall_foal_channel_request" ("request_pk", "request_id", "operation", "internal_order_no", "external_order_no", "payload_hash", "status", "recovery_status") VALUES (910000000000005106, 'TEST_REQUEST_ID_7', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_7', 'TEST_EXTERNAL_ORDER_NO_7', '26f94889104e18fc23f5557078141190a076a2c93322446bf39afc1548afa805', 'SUCCESS', 'STANDARD');
INSERT INTO "mall_foal_channel_request" ("request_pk", "request_id", "operation", "internal_order_no", "external_order_no", "payload_hash", "status", "recovery_status") VALUES (910000000000005107, 'TEST_REQUEST_ID_8', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_8', 'TEST_EXTERNAL_ORDER_NO_8', '9e13e810718683a23afcc30367b0d3a3db6f5ee7ae5a234a04d755a757e4293b', 'SUCCESS', 'STANDARD');
INSERT INTO "mall_foal_channel_request" ("request_pk", "request_id", "operation", "internal_order_no", "external_order_no", "payload_hash", "status", "recovery_status") VALUES (910000000000005108, 'TEST_REQUEST_ID_9', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_9', 'TEST_EXTERNAL_ORDER_NO_9', '8e073110eb0e36fd63a3067e647445b68be963a79862b70b35cda1f132d3195d', 'SUCCESS', 'STANDARD');
INSERT INTO "mall_foal_channel_request" ("request_pk", "request_id", "operation", "internal_order_no", "external_order_no", "payload_hash", "status", "recovery_status") VALUES (910000000000005109, 'TEST_REQUEST_ID_10', 'STANDARD', 'TEST_INTERNAL_ORDER_NO_10', 'TEST_EXTERNAL_ORDER_NO_10', 'e31be6d609645ff0e770d93985caef27a011c2a756d3519e4442b7601c1b9eb4', 'SUCCESS', 'STANDARD');

-- mall_foal_external_mapping (10 test rows)
INSERT INTO "mall_foal_external_mapping" ("mapping_id", "mapping_type", "external_id", "internal_id", "owner_system") VALUES (910000000000005200, 'STANDARD', 'TEST_EXTERNAL_ID_1', 'TEST_INTERNAL_ID_1', 'T1_af2ce27f1047d');
INSERT INTO "mall_foal_external_mapping" ("mapping_id", "mapping_type", "external_id", "internal_id", "owner_system") VALUES (910000000000005201, 'STANDARD', 'TEST_EXTERNAL_ID_2', 'TEST_INTERNAL_ID_2', 'T2_a360b2ef190bd');
INSERT INTO "mall_foal_external_mapping" ("mapping_id", "mapping_type", "external_id", "internal_id", "owner_system") VALUES (910000000000005202, 'STANDARD', 'TEST_EXTERNAL_ID_3', 'TEST_INTERNAL_ID_3', 'T3_dd12931a443bd');
INSERT INTO "mall_foal_external_mapping" ("mapping_id", "mapping_type", "external_id", "internal_id", "owner_system") VALUES (910000000000005203, 'STANDARD', 'TEST_EXTERNAL_ID_4', 'TEST_INTERNAL_ID_4', 'T4_24b409609181a');
INSERT INTO "mall_foal_external_mapping" ("mapping_id", "mapping_type", "external_id", "internal_id", "owner_system") VALUES (910000000000005204, 'STANDARD', 'TEST_EXTERNAL_ID_5', 'TEST_INTERNAL_ID_5', 'T5_68cb91e460fa5');
INSERT INTO "mall_foal_external_mapping" ("mapping_id", "mapping_type", "external_id", "internal_id", "owner_system") VALUES (910000000000005205, 'STANDARD', 'TEST_EXTERNAL_ID_6', 'TEST_INTERNAL_ID_6', 'T6_37445152439af');
INSERT INTO "mall_foal_external_mapping" ("mapping_id", "mapping_type", "external_id", "internal_id", "owner_system") VALUES (910000000000005206, 'STANDARD', 'TEST_EXTERNAL_ID_7', 'TEST_INTERNAL_ID_7', 'T7_0a025e67a7178');
INSERT INTO "mall_foal_external_mapping" ("mapping_id", "mapping_type", "external_id", "internal_id", "owner_system") VALUES (910000000000005207, 'STANDARD', 'TEST_EXTERNAL_ID_8', 'TEST_INTERNAL_ID_8', 'T8_63ac821dd4a2a');
INSERT INTO "mall_foal_external_mapping" ("mapping_id", "mapping_type", "external_id", "internal_id", "owner_system") VALUES (910000000000005208, 'STANDARD', 'TEST_EXTERNAL_ID_9', 'TEST_INTERNAL_ID_9', 'T9_2f3f333cb6c93');
INSERT INTO "mall_foal_external_mapping" ("mapping_id", "mapping_type", "external_id", "internal_id", "owner_system") VALUES (910000000000005209, 'STANDARD', 'TEST_EXTERNAL_ID_10', 'TEST_INTERNAL_ID_10', 'T10_88c733abba3a');

-- mall_foal_inbound_event (10 test rows)
INSERT INTO "mall_foal_inbound_event" ("event_pk", "event_id", "nonce", "channel_code", "event_type", "event_timestamp", "received_time", "order_no", "owner_system", "status", "payload_hash") VALUES (910000000000005300, 'TEST_EVENT_ID_1', 'TEST_NONCE_1', 'TEST_CHANNEL_CODE_1', 'STANDARD', 1, '2026-01-01 00:00:00', 'TEST_ORDER_NO_1', 'T1_af2ce27f1047d', 'PROCESSED', 'd6f36010790e793e4326b9c35bbaa6068940dec94c0dc3a707c6e93e3b9d827f');
INSERT INTO "mall_foal_inbound_event" ("event_pk", "event_id", "nonce", "channel_code", "event_type", "event_timestamp", "received_time", "order_no", "owner_system", "status", "payload_hash") VALUES (910000000000005301, 'TEST_EVENT_ID_2', 'TEST_NONCE_2', 'TEST_CHANNEL_CODE_2', 'STANDARD', 2, '2026-01-01 00:00:01', 'TEST_ORDER_NO_2', 'T2_a360b2ef190bd', 'PROCESSED', '498e56085193a930fe856d5f9a8b1c908b5f4bc95e5a8d025b620a37f7020a17');
INSERT INTO "mall_foal_inbound_event" ("event_pk", "event_id", "nonce", "channel_code", "event_type", "event_timestamp", "received_time", "order_no", "owner_system", "status", "payload_hash") VALUES (910000000000005302, 'TEST_EVENT_ID_3', 'TEST_NONCE_3', 'TEST_CHANNEL_CODE_3', 'STANDARD', 3, '2026-01-01 00:00:02', 'TEST_ORDER_NO_3', 'T3_dd12931a443bd', 'PROCESSED', 'bf1e6757fde690e81bf88e6c0c6e5911b87bc5a42d208b838224cb0c6fca99e9');
INSERT INTO "mall_foal_inbound_event" ("event_pk", "event_id", "nonce", "channel_code", "event_type", "event_timestamp", "received_time", "order_no", "owner_system", "status", "payload_hash") VALUES (910000000000005303, 'TEST_EVENT_ID_4', 'TEST_NONCE_4', 'TEST_CHANNEL_CODE_4', 'STANDARD', 4, '2026-01-01 00:00:03', 'TEST_ORDER_NO_4', 'T4_24b409609181a', 'PROCESSED', 'd87120999276de0248361b997ed20023db1500cb6024b62f0206b757b555d120');
INSERT INTO "mall_foal_inbound_event" ("event_pk", "event_id", "nonce", "channel_code", "event_type", "event_timestamp", "received_time", "order_no", "owner_system", "status", "payload_hash") VALUES (910000000000005304, 'TEST_EVENT_ID_5', 'TEST_NONCE_5', 'TEST_CHANNEL_CODE_5', 'STANDARD', 5, '2026-01-01 00:00:04', 'TEST_ORDER_NO_5', 'T5_68cb91e460fa5', 'PROCESSED', '8981c1bf9cbb11a0b0fedad575d055b2d3a1a71ad232782be84a247e11b06098');
INSERT INTO "mall_foal_inbound_event" ("event_pk", "event_id", "nonce", "channel_code", "event_type", "event_timestamp", "received_time", "order_no", "owner_system", "status", "payload_hash") VALUES (910000000000005305, 'TEST_EVENT_ID_6', 'TEST_NONCE_6', 'TEST_CHANNEL_CODE_6', 'STANDARD', 6, '2026-01-01 00:00:05', 'TEST_ORDER_NO_6', 'T6_37445152439af', 'PROCESSED', '4f8bb32093d68cae3f7c73322c2da2cb9223544d661d09383120544a21846caf');
INSERT INTO "mall_foal_inbound_event" ("event_pk", "event_id", "nonce", "channel_code", "event_type", "event_timestamp", "received_time", "order_no", "owner_system", "status", "payload_hash") VALUES (910000000000005306, 'TEST_EVENT_ID_7', 'TEST_NONCE_7', 'TEST_CHANNEL_CODE_7', 'STANDARD', 7, '2026-01-01 00:00:06', 'TEST_ORDER_NO_7', 'T7_0a025e67a7178', 'PROCESSED', '523bb5529bd8c97bb76729651e49b457a90d431914b21d981b0a33535c2eff96');
INSERT INTO "mall_foal_inbound_event" ("event_pk", "event_id", "nonce", "channel_code", "event_type", "event_timestamp", "received_time", "order_no", "owner_system", "status", "payload_hash") VALUES (910000000000005307, 'TEST_EVENT_ID_8', 'TEST_NONCE_8', 'TEST_CHANNEL_CODE_8', 'STANDARD', 8, '2026-01-01 00:00:07', 'TEST_ORDER_NO_8', 'T8_63ac821dd4a2a', 'PROCESSED', '051844d52c581c00a187a4c19763c1fc48b27e6955e97a2f5990f72b29e991c1');
INSERT INTO "mall_foal_inbound_event" ("event_pk", "event_id", "nonce", "channel_code", "event_type", "event_timestamp", "received_time", "order_no", "owner_system", "status", "payload_hash") VALUES (910000000000005308, 'TEST_EVENT_ID_9', 'TEST_NONCE_9', 'TEST_CHANNEL_CODE_9', 'STANDARD', 9, '2026-01-01 00:00:08', 'TEST_ORDER_NO_9', 'T9_2f3f333cb6c93', 'PROCESSED', '164a8dfd476d6f6215bbb66229e2e4c463d2e07fcef93e3c1acc855df9cc7523');
INSERT INTO "mall_foal_inbound_event" ("event_pk", "event_id", "nonce", "channel_code", "event_type", "event_timestamp", "received_time", "order_no", "owner_system", "status", "payload_hash") VALUES (910000000000005309, 'TEST_EVENT_ID_10', 'TEST_NONCE_10', 'TEST_CHANNEL_CODE_10', 'STANDARD', 10, '2026-01-01 00:00:09', 'TEST_ORDER_NO_10', 'T10_88c733abba3a', 'PROCESSED', 'ddd835bf79f1d9beeda7464c79276a89f18d2b66be4a667ea84b3d8fcc075e34');

-- mall_foal_outbox_event (10 test rows)
INSERT INTO "mall_foal_outbox_event" ("outbox_id", "event_id", "event_type", "order_no", "request_id", "payload_hash", "status") VALUES (910000000000005400, 'TEST_EVENT_ID_1', 'STANDARD', 'TEST_ORDER_NO_1', 'TEST_REQUEST_ID_1', '9ab42d1258ef40a27ecbcee222168098e6b3a4796e80f7768c1b87eadffe1b24', 'PENDING');
INSERT INTO "mall_foal_outbox_event" ("outbox_id", "event_id", "event_type", "order_no", "request_id", "payload_hash", "status") VALUES (910000000000005401, 'TEST_EVENT_ID_2', 'STANDARD', 'TEST_ORDER_NO_2', 'TEST_REQUEST_ID_2', '6a36eb80536ddcdeafdc0f3a3d38fa1c093e4da98b0c57c8ec5990ca92cc44cd', 'PENDING');
INSERT INTO "mall_foal_outbox_event" ("outbox_id", "event_id", "event_type", "order_no", "request_id", "payload_hash", "status") VALUES (910000000000005402, 'TEST_EVENT_ID_3', 'STANDARD', 'TEST_ORDER_NO_3', 'TEST_REQUEST_ID_3', 'eec12c56df94d6054896547bd3544ee1078110f8d269e7d65c6b7baf8acfb914', 'PENDING');
INSERT INTO "mall_foal_outbox_event" ("outbox_id", "event_id", "event_type", "order_no", "request_id", "payload_hash", "status") VALUES (910000000000005403, 'TEST_EVENT_ID_4', 'STANDARD', 'TEST_ORDER_NO_4', 'TEST_REQUEST_ID_4', '2aaca1b0912c1eb78ff2be6b75a1bbb5949575605abeb96eab793f1a31b2a696', 'PENDING');
INSERT INTO "mall_foal_outbox_event" ("outbox_id", "event_id", "event_type", "order_no", "request_id", "payload_hash", "status") VALUES (910000000000005404, 'TEST_EVENT_ID_5', 'STANDARD', 'TEST_ORDER_NO_5', 'TEST_REQUEST_ID_5', '384e504eb03f2cb0543cde5504493192cbb9ee59d101eb86da1a8a265efc1b9f', 'PENDING');
INSERT INTO "mall_foal_outbox_event" ("outbox_id", "event_id", "event_type", "order_no", "request_id", "payload_hash", "status") VALUES (910000000000005405, 'TEST_EVENT_ID_6', 'STANDARD', 'TEST_ORDER_NO_6', 'TEST_REQUEST_ID_6', 'fb550ce05977adcecd8a84c3c4055451a6c85520323b90004f637804173ee9c0', 'PENDING');
INSERT INTO "mall_foal_outbox_event" ("outbox_id", "event_id", "event_type", "order_no", "request_id", "payload_hash", "status") VALUES (910000000000005406, 'TEST_EVENT_ID_7', 'STANDARD', 'TEST_ORDER_NO_7', 'TEST_REQUEST_ID_7', '5fd65b9fd3d83656d59a3bd362d0a8af793408df9be8943539a29ca27af04097', 'PENDING');
INSERT INTO "mall_foal_outbox_event" ("outbox_id", "event_id", "event_type", "order_no", "request_id", "payload_hash", "status") VALUES (910000000000005407, 'TEST_EVENT_ID_8', 'STANDARD', 'TEST_ORDER_NO_8', 'TEST_REQUEST_ID_8', '20469bbe42f4d816a546c4cefa40505e7cd9e9aca7fe758f931a81417355917c', 'PENDING');
INSERT INTO "mall_foal_outbox_event" ("outbox_id", "event_id", "event_type", "order_no", "request_id", "payload_hash", "status") VALUES (910000000000005408, 'TEST_EVENT_ID_9', 'STANDARD', 'TEST_ORDER_NO_9', 'TEST_REQUEST_ID_9', 'ad980d9610a6ad33f19d0ca1251029cec0e7d45b841179823fb507aae451ffdd', 'PENDING');
INSERT INTO "mall_foal_outbox_event" ("outbox_id", "event_id", "event_type", "order_no", "request_id", "payload_hash", "status") VALUES (910000000000005409, 'TEST_EVENT_ID_10', 'STANDARD', 'TEST_ORDER_NO_10', 'TEST_REQUEST_ID_10', '83be3619af2002ec04621c90f88b1bd8a3c68f64dbe8a535dc99e136d7fc484d', 'PENDING');

-- mall_foal_reconcile_difference (10 test rows)
INSERT INTO "mall_foal_reconcile_difference" ("difference_id", "business_date", "zone_id", "difference_type", "order_no", "snapshot_hash", "status") VALUES (910000000000005500, '2026-01-01', 'TEST_ZONE_ID_1', 'STANDARD', 'TEST_ORDER_NO_1', '16f6038d483d31bf63888f0bfdc412cc4201d1072833aaed768b78803d885ffa', 'OPEN');
INSERT INTO "mall_foal_reconcile_difference" ("difference_id", "business_date", "zone_id", "difference_type", "order_no", "snapshot_hash", "status") VALUES (910000000000005501, '2025-12-31', 'TEST_ZONE_ID_2', 'STANDARD', 'TEST_ORDER_NO_2', 'a9cf793d6154ece967cf2ebd1b00bb87bd006a6592b91661e7dfc29054e06cdf', 'OPEN');
INSERT INTO "mall_foal_reconcile_difference" ("difference_id", "business_date", "zone_id", "difference_type", "order_no", "snapshot_hash", "status") VALUES (910000000000005502, '2025-12-30', 'TEST_ZONE_ID_3', 'STANDARD', 'TEST_ORDER_NO_3', '6d9779c91f2781a483ea0c5b6d05846d180bc3f4064b101e338368153dfdad2b', 'OPEN');
INSERT INTO "mall_foal_reconcile_difference" ("difference_id", "business_date", "zone_id", "difference_type", "order_no", "snapshot_hash", "status") VALUES (910000000000005503, '2025-12-29', 'TEST_ZONE_ID_4', 'STANDARD', 'TEST_ORDER_NO_4', 'dabe66de9a52b3f9db2ddd60c78a8955e39074bdf4d7f3e16c3a70a85d2e804a', 'OPEN');
INSERT INTO "mall_foal_reconcile_difference" ("difference_id", "business_date", "zone_id", "difference_type", "order_no", "snapshot_hash", "status") VALUES (910000000000005504, '2025-12-28', 'TEST_ZONE_ID_5', 'STANDARD', 'TEST_ORDER_NO_5', 'ff6ec860f0238a78beb27eb44007fca4dc9d01a6f5e5e26302a9f735cec410eb', 'OPEN');
INSERT INTO "mall_foal_reconcile_difference" ("difference_id", "business_date", "zone_id", "difference_type", "order_no", "snapshot_hash", "status") VALUES (910000000000005505, '2025-12-27', 'TEST_ZONE_ID_6', 'STANDARD', 'TEST_ORDER_NO_6', '779ef3f693656416d003031604fa0ce16b29476e02cec84b687b423b2ae1b136', 'OPEN');
INSERT INTO "mall_foal_reconcile_difference" ("difference_id", "business_date", "zone_id", "difference_type", "order_no", "snapshot_hash", "status") VALUES (910000000000005506, '2025-12-26', 'TEST_ZONE_ID_7', 'STANDARD', 'TEST_ORDER_NO_7', '6bc61cbeec5d5d34b7eeaa3d6c8a1548f0bdfc310dfbdbb751933ed6a4dc3d8b', 'OPEN');
INSERT INTO "mall_foal_reconcile_difference" ("difference_id", "business_date", "zone_id", "difference_type", "order_no", "snapshot_hash", "status") VALUES (910000000000005507, '2025-12-25', 'TEST_ZONE_ID_8', 'STANDARD', 'TEST_ORDER_NO_8', 'd29b6acf7e4f14c5847eba5019cf862728b040c72683ce44ba6c0b5b8c96ed08', 'OPEN');
INSERT INTO "mall_foal_reconcile_difference" ("difference_id", "business_date", "zone_id", "difference_type", "order_no", "snapshot_hash", "status") VALUES (910000000000005508, '2025-12-24', 'TEST_ZONE_ID_9', 'STANDARD', 'TEST_ORDER_NO_9', '61fff3aea08c314becd7e66f25ef94d72af748f41d8774ec6155d79a3009754b', 'OPEN');
INSERT INTO "mall_foal_reconcile_difference" ("difference_id", "business_date", "zone_id", "difference_type", "order_no", "snapshot_hash", "status") VALUES (910000000000005509, '2025-12-23', 'TEST_ZONE_ID_10', 'STANDARD', 'TEST_ORDER_NO_10', 'ee94df5102033661dfe5c658db5581aba752d12ca92063353942cc8eb69e586e', 'OPEN');

-- mall_foal_sync_checkpoint (10 test rows)
INSERT INTO "mall_foal_sync_checkpoint" ("checkpoint_id", "sync_type", "sync_version", "status") VALUES (910000000000005600, 'TEST_SYNC_TYPE_1', 'TEST_SYNC_VERSION_1', 'SUCCESS');
INSERT INTO "mall_foal_sync_checkpoint" ("checkpoint_id", "sync_type", "sync_version", "status") VALUES (910000000000005601, 'TEST_SYNC_TYPE_2', 'TEST_SYNC_VERSION_2', 'SUCCESS');
INSERT INTO "mall_foal_sync_checkpoint" ("checkpoint_id", "sync_type", "sync_version", "status") VALUES (910000000000005602, 'TEST_SYNC_TYPE_3', 'TEST_SYNC_VERSION_3', 'SUCCESS');
INSERT INTO "mall_foal_sync_checkpoint" ("checkpoint_id", "sync_type", "sync_version", "status") VALUES (910000000000005603, 'TEST_SYNC_TYPE_4', 'TEST_SYNC_VERSION_4', 'SUCCESS');
INSERT INTO "mall_foal_sync_checkpoint" ("checkpoint_id", "sync_type", "sync_version", "status") VALUES (910000000000005604, 'TEST_SYNC_TYPE_5', 'TEST_SYNC_VERSION_5', 'SUCCESS');
INSERT INTO "mall_foal_sync_checkpoint" ("checkpoint_id", "sync_type", "sync_version", "status") VALUES (910000000000005605, 'TEST_SYNC_TYPE_6', 'TEST_SYNC_VERSION_6', 'SUCCESS');
INSERT INTO "mall_foal_sync_checkpoint" ("checkpoint_id", "sync_type", "sync_version", "status") VALUES (910000000000005606, 'TEST_SYNC_TYPE_7', 'TEST_SYNC_VERSION_7', 'SUCCESS');
INSERT INTO "mall_foal_sync_checkpoint" ("checkpoint_id", "sync_type", "sync_version", "status") VALUES (910000000000005607, 'TEST_SYNC_TYPE_8', 'TEST_SYNC_VERSION_8', 'SUCCESS');
INSERT INTO "mall_foal_sync_checkpoint" ("checkpoint_id", "sync_type", "sync_version", "status") VALUES (910000000000005608, 'TEST_SYNC_TYPE_9', 'TEST_SYNC_VERSION_9', 'SUCCESS');
INSERT INTO "mall_foal_sync_checkpoint" ("checkpoint_id", "sync_type", "sync_version", "status") VALUES (910000000000005609, 'TEST_SYNC_TYPE_10', 'TEST_SYNC_VERSION_10', 'SUCCESS');

-- mall_goods (10 test rows)
INSERT INTO "mall_goods" ("goods_id", "category_id", "name_es", "name_zh", "name_en", "currency", "cover_oss_id", "status", "is_hot", "del_flag") VALUES (910000000000005700, 910000000000005000, 'TEST_NAME_ES_1', 'TEST_NAME_ZH_1', 'TEST_NAME_EN_1', 'MXN', 1, 'ON_SHELF', '0', '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "name_es", "name_zh", "name_en", "currency", "cover_oss_id", "status", "is_hot", "del_flag") VALUES (910000000000005701, 910000000000005001, 'TEST_NAME_ES_2', 'TEST_NAME_ZH_2', 'TEST_NAME_EN_2', 'MXN', 2, 'ON_SHELF', '1', '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "name_es", "name_zh", "name_en", "currency", "cover_oss_id", "status", "is_hot", "del_flag") VALUES (910000000000005702, 910000000000005002, 'TEST_NAME_ES_3', 'TEST_NAME_ZH_3', 'TEST_NAME_EN_3', 'MXN', 3, 'ON_SHELF', '2', '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "name_es", "name_zh", "name_en", "currency", "cover_oss_id", "status", "is_hot", "del_flag") VALUES (910000000000005703, 910000000000005003, 'TEST_NAME_ES_4', 'TEST_NAME_ZH_4', 'TEST_NAME_EN_4', 'MXN', 4, 'ON_SHELF', '3', '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "name_es", "name_zh", "name_en", "currency", "cover_oss_id", "status", "is_hot", "del_flag") VALUES (910000000000005704, 910000000000005004, 'TEST_NAME_ES_5', 'TEST_NAME_ZH_5', 'TEST_NAME_EN_5', 'MXN', 5, 'ON_SHELF', '4', '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "name_es", "name_zh", "name_en", "currency", "cover_oss_id", "status", "is_hot", "del_flag") VALUES (910000000000005705, 910000000000005005, 'TEST_NAME_ES_6', 'TEST_NAME_ZH_6', 'TEST_NAME_EN_6', 'MXN', 6, 'ON_SHELF', '5', '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "name_es", "name_zh", "name_en", "currency", "cover_oss_id", "status", "is_hot", "del_flag") VALUES (910000000000005706, 910000000000005006, 'TEST_NAME_ES_7', 'TEST_NAME_ZH_7', 'TEST_NAME_EN_7', 'MXN', 7, 'ON_SHELF', '6', '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "name_es", "name_zh", "name_en", "currency", "cover_oss_id", "status", "is_hot", "del_flag") VALUES (910000000000005707, 910000000000005007, 'TEST_NAME_ES_8', 'TEST_NAME_ZH_8', 'TEST_NAME_EN_8', 'MXN', 8, 'ON_SHELF', '7', '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "name_es", "name_zh", "name_en", "currency", "cover_oss_id", "status", "is_hot", "del_flag") VALUES (910000000000005708, 910000000000005008, 'TEST_NAME_ES_9', 'TEST_NAME_ZH_9', 'TEST_NAME_EN_9', 'MXN', 9, 'ON_SHELF', '8', '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "name_es", "name_zh", "name_en", "currency", "cover_oss_id", "status", "is_hot", "del_flag") VALUES (910000000000005709, 910000000000005009, 'TEST_NAME_ES_10', 'TEST_NAME_ZH_10', 'TEST_NAME_EN_10', 'MXN', 10, 'ON_SHELF', '9', '0');

-- mall_installment_draft (10 test rows)
INSERT INTO "mall_installment_draft" ("draft_id", "order_id", "user_id", "section", "content", "del_flag") VALUES (910000000000005800, 910000000000006100, 1, 'PERSONAL', '{}', '0');
INSERT INTO "mall_installment_draft" ("draft_id", "order_id", "user_id", "section", "content", "del_flag") VALUES (910000000000005801, 910000000000006101, 2, 'PERSONAL', '{}', '0');
INSERT INTO "mall_installment_draft" ("draft_id", "order_id", "user_id", "section", "content", "del_flag") VALUES (910000000000005802, 910000000000006102, 3, 'PERSONAL', '{}', '0');
INSERT INTO "mall_installment_draft" ("draft_id", "order_id", "user_id", "section", "content", "del_flag") VALUES (910000000000005803, 910000000000006103, 4, 'PERSONAL', '{}', '0');
INSERT INTO "mall_installment_draft" ("draft_id", "order_id", "user_id", "section", "content", "del_flag") VALUES (910000000000005804, 910000000000006104, 5, 'PERSONAL', '{}', '0');
INSERT INTO "mall_installment_draft" ("draft_id", "order_id", "user_id", "section", "content", "del_flag") VALUES (910000000000005805, 910000000000006105, 6, 'PERSONAL', '{}', '0');
INSERT INTO "mall_installment_draft" ("draft_id", "order_id", "user_id", "section", "content", "del_flag") VALUES (910000000000005806, 910000000000006106, 7, 'PERSONAL', '{}', '0');
INSERT INTO "mall_installment_draft" ("draft_id", "order_id", "user_id", "section", "content", "del_flag") VALUES (910000000000005807, 910000000000006107, 8, 'PERSONAL', '{}', '0');
INSERT INTO "mall_installment_draft" ("draft_id", "order_id", "user_id", "section", "content", "del_flag") VALUES (910000000000005808, 910000000000006108, 9, 'PERSONAL', '{}', '0');
INSERT INTO "mall_installment_draft" ("draft_id", "order_id", "user_id", "section", "content", "del_flag") VALUES (910000000000005809, 910000000000006109, 10, 'PERSONAL', '{}', '0');

-- mall_installment_submission (10 test rows)
INSERT INTO "mall_installment_submission" ("submission_id", "order_id", "order_no", "user_id", "request_id", "credit_apply_no", "request_payload", "payload_hash", "status") VALUES (910000000000005900, 910000000000006100, 'TEST_ORDER_NO_1', 1, 'TEST_REQUEST_ID_1', 'TEST_CREDIT_APPLY_NO_1', '{}', 'c4cf0733528b3127df6fb9bcbd4323b3f444e938ee901f3914b2471bb5fb9a3c', 'PENDING');
INSERT INTO "mall_installment_submission" ("submission_id", "order_id", "order_no", "user_id", "request_id", "credit_apply_no", "request_payload", "payload_hash", "status") VALUES (910000000000005901, 910000000000006101, 'TEST_ORDER_NO_2', 2, 'TEST_REQUEST_ID_2', 'TEST_CREDIT_APPLY_NO_2', '{}', '306c0051f7836d9723069eed46043ab9ec1adf9c072f80dd22cf2d741a6dcdc4', 'PENDING');
INSERT INTO "mall_installment_submission" ("submission_id", "order_id", "order_no", "user_id", "request_id", "credit_apply_no", "request_payload", "payload_hash", "status") VALUES (910000000000005902, 910000000000006102, 'TEST_ORDER_NO_3', 3, 'TEST_REQUEST_ID_3', 'TEST_CREDIT_APPLY_NO_3', '{}', 'e39ee9aaf53d7c0a98103b9f01d46a90c54daf5c00545cdbb963a954aee5607a', 'PENDING');
INSERT INTO "mall_installment_submission" ("submission_id", "order_id", "order_no", "user_id", "request_id", "credit_apply_no", "request_payload", "payload_hash", "status") VALUES (910000000000005903, 910000000000006103, 'TEST_ORDER_NO_4', 4, 'TEST_REQUEST_ID_4', 'TEST_CREDIT_APPLY_NO_4', '{}', '41b02f936064cba4e5f210ae6b1f4bd1d4df581cd4f9476be4bc5ecb982a72fe', 'PENDING');
INSERT INTO "mall_installment_submission" ("submission_id", "order_id", "order_no", "user_id", "request_id", "credit_apply_no", "request_payload", "payload_hash", "status") VALUES (910000000000005904, 910000000000006104, 'TEST_ORDER_NO_5', 5, 'TEST_REQUEST_ID_5', 'TEST_CREDIT_APPLY_NO_5', '{}', '8d890ce710489d7308b8f698ab20d9006ebc85e7467915a20ceda118eb2fc05e', 'PENDING');
INSERT INTO "mall_installment_submission" ("submission_id", "order_id", "order_no", "user_id", "request_id", "credit_apply_no", "request_payload", "payload_hash", "status") VALUES (910000000000005905, 910000000000006105, 'TEST_ORDER_NO_6', 6, 'TEST_REQUEST_ID_6', 'TEST_CREDIT_APPLY_NO_6', '{}', '9628ab54ca5fdf3e3baa698fd023622e9103361140fe2ef694c0904263f56ca9', 'PENDING');
INSERT INTO "mall_installment_submission" ("submission_id", "order_id", "order_no", "user_id", "request_id", "credit_apply_no", "request_payload", "payload_hash", "status") VALUES (910000000000005906, 910000000000006106, 'TEST_ORDER_NO_7', 7, 'TEST_REQUEST_ID_7', 'TEST_CREDIT_APPLY_NO_7', '{}', 'ab701658e397b098fbf16f0c3a49ebf24612ce81d6b108db02452641bfc997d4', 'PENDING');
INSERT INTO "mall_installment_submission" ("submission_id", "order_id", "order_no", "user_id", "request_id", "credit_apply_no", "request_payload", "payload_hash", "status") VALUES (910000000000005907, 910000000000006107, 'TEST_ORDER_NO_8', 8, 'TEST_REQUEST_ID_8', 'TEST_CREDIT_APPLY_NO_8', '{}', '5daf8f40db97efe1b215ce3677c289167ec17571834c16528d33e40c9aed21d8', 'PENDING');
INSERT INTO "mall_installment_submission" ("submission_id", "order_id", "order_no", "user_id", "request_id", "credit_apply_no", "request_payload", "payload_hash", "status") VALUES (910000000000005908, 910000000000006108, 'TEST_ORDER_NO_9', 9, 'TEST_REQUEST_ID_9', 'TEST_CREDIT_APPLY_NO_9', '{}', '66456b1333284db273f189238007eb46bdc3207d062442b29a1e236195ffe496', 'PENDING');
INSERT INTO "mall_installment_submission" ("submission_id", "order_id", "order_no", "user_id", "request_id", "credit_apply_no", "request_payload", "payload_hash", "status") VALUES (910000000000005909, 910000000000006109, 'TEST_ORDER_NO_10', 10, 'TEST_REQUEST_ID_10', 'TEST_CREDIT_APPLY_NO_10', '{}', '5f3f51ad926fbd196a635327ac42fb01cbb6060fabd3dc92f87d963fda6c1946', 'PENDING');

-- mall_member (10 test rows)
INSERT INTO "mall_member" ("member_id", "user_id", "lang", "default_store_id", "del_flag") VALUES (910000000000006000, 1, 'es', 910000000000006500, '0');
INSERT INTO "mall_member" ("member_id", "user_id", "lang", "default_store_id", "del_flag") VALUES (910000000000006001, 2, 'es', 910000000000006501, '0');
INSERT INTO "mall_member" ("member_id", "user_id", "lang", "default_store_id", "del_flag") VALUES (910000000000006002, 3, 'es', 910000000000006502, '0');
INSERT INTO "mall_member" ("member_id", "user_id", "lang", "default_store_id", "del_flag") VALUES (910000000000006003, 4, 'es', 910000000000006503, '0');
INSERT INTO "mall_member" ("member_id", "user_id", "lang", "default_store_id", "del_flag") VALUES (910000000000006004, 5, 'es', 910000000000006504, '0');
INSERT INTO "mall_member" ("member_id", "user_id", "lang", "default_store_id", "del_flag") VALUES (910000000000006005, 6, 'es', 910000000000006505, '0');
INSERT INTO "mall_member" ("member_id", "user_id", "lang", "default_store_id", "del_flag") VALUES (910000000000006006, 7, 'es', 910000000000006506, '0');
INSERT INTO "mall_member" ("member_id", "user_id", "lang", "default_store_id", "del_flag") VALUES (910000000000006007, 8, 'es', 910000000000006507, '0');
INSERT INTO "mall_member" ("member_id", "user_id", "lang", "default_store_id", "del_flag") VALUES (910000000000006008, 9, 'es', 910000000000006508, '0');
INSERT INTO "mall_member" ("member_id", "user_id", "lang", "default_store_id", "del_flag") VALUES (910000000000006009, 10, 'es', 910000000000006509, '0');

-- mall_order (10 test rows)
INSERT INTO "mall_order" ("order_id", "order_no", "pickup_code", "user_id", "store_id", "currency", "pay_type", "status", "del_flag", "down_payment_status", "credit_cancel_status", "employee_id", "store_request_id") VALUES (910000000000006100, 'TEST_ORDER_NO_1', 'T1_5ac1ded4dddb1', 1, 910000000000006500, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006700, 'TEST_STORE_REQUEST_ID_1');
INSERT INTO "mall_order" ("order_id", "order_no", "pickup_code", "user_id", "store_id", "currency", "pay_type", "status", "del_flag", "down_payment_status", "credit_cancel_status", "employee_id", "store_request_id") VALUES (910000000000006101, 'TEST_ORDER_NO_2', 'T2_849d7f90d3dc9', 2, 910000000000006501, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006701, 'TEST_STORE_REQUEST_ID_2');
INSERT INTO "mall_order" ("order_id", "order_no", "pickup_code", "user_id", "store_id", "currency", "pay_type", "status", "del_flag", "down_payment_status", "credit_cancel_status", "employee_id", "store_request_id") VALUES (910000000000006102, 'TEST_ORDER_NO_3', 'T3_c8ae56216ca26', 3, 910000000000006502, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006702, 'TEST_STORE_REQUEST_ID_3');
INSERT INTO "mall_order" ("order_id", "order_no", "pickup_code", "user_id", "store_id", "currency", "pay_type", "status", "del_flag", "down_payment_status", "credit_cancel_status", "employee_id", "store_request_id") VALUES (910000000000006103, 'TEST_ORDER_NO_4', 'T4_4785f02067951', 4, 910000000000006503, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006703, 'TEST_STORE_REQUEST_ID_4');
INSERT INTO "mall_order" ("order_id", "order_no", "pickup_code", "user_id", "store_id", "currency", "pay_type", "status", "del_flag", "down_payment_status", "credit_cancel_status", "employee_id", "store_request_id") VALUES (910000000000006104, 'TEST_ORDER_NO_5', 'T5_87305e2164bb8', 5, 910000000000006504, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006704, 'TEST_STORE_REQUEST_ID_5');
INSERT INTO "mall_order" ("order_id", "order_no", "pickup_code", "user_id", "store_id", "currency", "pay_type", "status", "del_flag", "down_payment_status", "credit_cancel_status", "employee_id", "store_request_id") VALUES (910000000000006105, 'TEST_ORDER_NO_6', 'T6_30008504bf28b', 6, 910000000000006505, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006705, 'TEST_STORE_REQUEST_ID_6');
INSERT INTO "mall_order" ("order_id", "order_no", "pickup_code", "user_id", "store_id", "currency", "pay_type", "status", "del_flag", "down_payment_status", "credit_cancel_status", "employee_id", "store_request_id") VALUES (910000000000006106, 'TEST_ORDER_NO_7', 'T7_96b97dd5c22d1', 7, 910000000000006506, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006706, 'TEST_STORE_REQUEST_ID_7');
INSERT INTO "mall_order" ("order_id", "order_no", "pickup_code", "user_id", "store_id", "currency", "pay_type", "status", "del_flag", "down_payment_status", "credit_cancel_status", "employee_id", "store_request_id") VALUES (910000000000006107, 'TEST_ORDER_NO_8', 'T8_4fbf197b9412f', 8, 910000000000006507, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006707, 'TEST_STORE_REQUEST_ID_8');
INSERT INTO "mall_order" ("order_id", "order_no", "pickup_code", "user_id", "store_id", "currency", "pay_type", "status", "del_flag", "down_payment_status", "credit_cancel_status", "employee_id", "store_request_id") VALUES (910000000000006108, 'TEST_ORDER_NO_9', 'T9_cc9e9a63c0e3e', 9, 910000000000006508, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006708, 'TEST_STORE_REQUEST_ID_9');
INSERT INTO "mall_order" ("order_id", "order_no", "pickup_code", "user_id", "store_id", "currency", "pay_type", "status", "del_flag", "down_payment_status", "credit_cancel_status", "employee_id", "store_request_id") VALUES (910000000000006109, 'TEST_ORDER_NO_10', 'T10_626e9cc04249', 10, 910000000000006509, 'MXN', 'CASH_ON_PICKUP', 'UNPAID', '0', 'NOT_STARTED', 'PENDING', 910000000000006709, 'TEST_STORE_REQUEST_ID_10');

-- mall_order_item (10 test rows)
INSERT INTO "mall_order_item" ("order_item_id", "order_id", "goods_id", "del_flag") VALUES (910000000000006200, 910000000000006100, 910000000000005700, '0');
INSERT INTO "mall_order_item" ("order_item_id", "order_id", "goods_id", "del_flag") VALUES (910000000000006201, 910000000000006101, 910000000000005701, '0');
INSERT INTO "mall_order_item" ("order_item_id", "order_id", "goods_id", "del_flag") VALUES (910000000000006202, 910000000000006102, 910000000000005702, '0');
INSERT INTO "mall_order_item" ("order_item_id", "order_id", "goods_id", "del_flag") VALUES (910000000000006203, 910000000000006103, 910000000000005703, '0');
INSERT INTO "mall_order_item" ("order_item_id", "order_id", "goods_id", "del_flag") VALUES (910000000000006204, 910000000000006104, 910000000000005704, '0');
INSERT INTO "mall_order_item" ("order_item_id", "order_id", "goods_id", "del_flag") VALUES (910000000000006205, 910000000000006105, 910000000000005705, '0');
INSERT INTO "mall_order_item" ("order_item_id", "order_id", "goods_id", "del_flag") VALUES (910000000000006206, 910000000000006106, 910000000000005706, '0');
INSERT INTO "mall_order_item" ("order_item_id", "order_id", "goods_id", "del_flag") VALUES (910000000000006207, 910000000000006107, 910000000000005707, '0');
INSERT INTO "mall_order_item" ("order_item_id", "order_id", "goods_id", "del_flag") VALUES (910000000000006208, 910000000000006108, 910000000000005708, '0');
INSERT INTO "mall_order_item" ("order_item_id", "order_id", "goods_id", "del_flag") VALUES (910000000000006209, 910000000000006109, 910000000000005709, '0');

-- mall_promotion (10 test rows)
INSERT INTO "mall_promotion" ("promotion_id", "cover_oss_id", "start_time", "end_time", "status", "del_flag") VALUES (910000000000006300, 1, '2026-01-01 00:00:00', '2026-01-08 00:00:00', 'ENABLE', '0');
INSERT INTO "mall_promotion" ("promotion_id", "cover_oss_id", "start_time", "end_time", "status", "del_flag") VALUES (910000000000006301, 2, '2026-01-01 00:00:01', '2026-01-08 00:00:01', 'ENABLE', '0');
INSERT INTO "mall_promotion" ("promotion_id", "cover_oss_id", "start_time", "end_time", "status", "del_flag") VALUES (910000000000006302, 3, '2026-01-01 00:00:02', '2026-01-08 00:00:02', 'ENABLE', '0');
INSERT INTO "mall_promotion" ("promotion_id", "cover_oss_id", "start_time", "end_time", "status", "del_flag") VALUES (910000000000006303, 4, '2026-01-01 00:00:03', '2026-01-08 00:00:03', 'ENABLE', '0');
INSERT INTO "mall_promotion" ("promotion_id", "cover_oss_id", "start_time", "end_time", "status", "del_flag") VALUES (910000000000006304, 5, '2026-01-01 00:00:04', '2026-01-08 00:00:04', 'ENABLE', '0');
INSERT INTO "mall_promotion" ("promotion_id", "cover_oss_id", "start_time", "end_time", "status", "del_flag") VALUES (910000000000006305, 6, '2026-01-01 00:00:05', '2026-01-08 00:00:05', 'ENABLE', '0');
INSERT INTO "mall_promotion" ("promotion_id", "cover_oss_id", "start_time", "end_time", "status", "del_flag") VALUES (910000000000006306, 7, '2026-01-01 00:00:06', '2026-01-08 00:00:06', 'ENABLE', '0');
INSERT INTO "mall_promotion" ("promotion_id", "cover_oss_id", "start_time", "end_time", "status", "del_flag") VALUES (910000000000006307, 8, '2026-01-01 00:00:07', '2026-01-08 00:00:07', 'ENABLE', '0');
INSERT INTO "mall_promotion" ("promotion_id", "cover_oss_id", "start_time", "end_time", "status", "del_flag") VALUES (910000000000006308, 9, '2026-01-01 00:00:08', '2026-01-08 00:00:08', 'ENABLE', '0');
INSERT INTO "mall_promotion" ("promotion_id", "cover_oss_id", "start_time", "end_time", "status", "del_flag") VALUES (910000000000006309, 10, '2026-01-01 00:00:09', '2026-01-08 00:00:09', 'ENABLE', '0');

-- mall_promotion_goods (10 test rows)
INSERT INTO "mall_promotion_goods" ("promotion_goods_id", "promotion_id", "goods_id") VALUES (910000000000006400, 910000000000006300, 910000000000005700);
INSERT INTO "mall_promotion_goods" ("promotion_goods_id", "promotion_id", "goods_id") VALUES (910000000000006401, 910000000000006301, 910000000000005701);
INSERT INTO "mall_promotion_goods" ("promotion_goods_id", "promotion_id", "goods_id") VALUES (910000000000006402, 910000000000006302, 910000000000005702);
INSERT INTO "mall_promotion_goods" ("promotion_goods_id", "promotion_id", "goods_id") VALUES (910000000000006403, 910000000000006303, 910000000000005703);
INSERT INTO "mall_promotion_goods" ("promotion_goods_id", "promotion_id", "goods_id") VALUES (910000000000006404, 910000000000006304, 910000000000005704);
INSERT INTO "mall_promotion_goods" ("promotion_goods_id", "promotion_id", "goods_id") VALUES (910000000000006405, 910000000000006305, 910000000000005705);
INSERT INTO "mall_promotion_goods" ("promotion_goods_id", "promotion_id", "goods_id") VALUES (910000000000006406, 910000000000006306, 910000000000005706);
INSERT INTO "mall_promotion_goods" ("promotion_goods_id", "promotion_id", "goods_id") VALUES (910000000000006407, 910000000000006307, 910000000000005707);
INSERT INTO "mall_promotion_goods" ("promotion_goods_id", "promotion_id", "goods_id") VALUES (910000000000006408, 910000000000006308, 910000000000005708);
INSERT INTO "mall_promotion_goods" ("promotion_goods_id", "promotion_id", "goods_id") VALUES (910000000000006409, 910000000000006309, 910000000000005709);

-- mall_store (10 test rows)
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "latitude", "longitude", "status", "del_flag") VALUES (910000000000006500, 'TEST_NAME_ES_1', 'TEST_NAME_ZH_1', 'TEST_NAME_EN_1', 19.4326000, -99.1332000, 'ENABLE', '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "latitude", "longitude", "status", "del_flag") VALUES (910000000000006501, 'TEST_NAME_ES_2', 'TEST_NAME_ZH_2', 'TEST_NAME_EN_2', 19.4336000, -99.1342000, 'ENABLE', '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "latitude", "longitude", "status", "del_flag") VALUES (910000000000006502, 'TEST_NAME_ES_3', 'TEST_NAME_ZH_3', 'TEST_NAME_EN_3', 19.4346000, -99.1352000, 'ENABLE', '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "latitude", "longitude", "status", "del_flag") VALUES (910000000000006503, 'TEST_NAME_ES_4', 'TEST_NAME_ZH_4', 'TEST_NAME_EN_4', 19.4356000, -99.1362000, 'ENABLE', '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "latitude", "longitude", "status", "del_flag") VALUES (910000000000006504, 'TEST_NAME_ES_5', 'TEST_NAME_ZH_5', 'TEST_NAME_EN_5', 19.4366000, -99.1372000, 'ENABLE', '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "latitude", "longitude", "status", "del_flag") VALUES (910000000000006505, 'TEST_NAME_ES_6', 'TEST_NAME_ZH_6', 'TEST_NAME_EN_6', 19.4376000, -99.1382000, 'ENABLE', '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "latitude", "longitude", "status", "del_flag") VALUES (910000000000006506, 'TEST_NAME_ES_7', 'TEST_NAME_ZH_7', 'TEST_NAME_EN_7', 19.4386000, -99.1392000, 'ENABLE', '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "latitude", "longitude", "status", "del_flag") VALUES (910000000000006507, 'TEST_NAME_ES_8', 'TEST_NAME_ZH_8', 'TEST_NAME_EN_8', 19.4396000, -99.1402000, 'ENABLE', '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "latitude", "longitude", "status", "del_flag") VALUES (910000000000006508, 'TEST_NAME_ES_9', 'TEST_NAME_ZH_9', 'TEST_NAME_EN_9', 19.4406000, -99.1412000, 'ENABLE', '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "latitude", "longitude", "status", "del_flag") VALUES (910000000000006509, 'TEST_NAME_ES_10', 'TEST_NAME_ZH_10', 'TEST_NAME_EN_10', 19.4416000, -99.1422000, 'ENABLE', '0');

-- store_delivery_request (10 test rows)
INSERT INTO "store_delivery_request" ("delivery_id", "order_id", "store_id", "employee_id", "delivery_request_id", "evidence_version", "before_status", "current_status", "loan_request_id") VALUES (910000000000006600, 910000000000006100, 910000000000006500, 910000000000006700, 'TEST_DELIVERY_REQUEST_ID_1', 1, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_1');
INSERT INTO "store_delivery_request" ("delivery_id", "order_id", "store_id", "employee_id", "delivery_request_id", "evidence_version", "before_status", "current_status", "loan_request_id") VALUES (910000000000006601, 910000000000006101, 910000000000006501, 910000000000006701, 'TEST_DELIVERY_REQUEST_ID_2', 2, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_2');
INSERT INTO "store_delivery_request" ("delivery_id", "order_id", "store_id", "employee_id", "delivery_request_id", "evidence_version", "before_status", "current_status", "loan_request_id") VALUES (910000000000006602, 910000000000006102, 910000000000006502, 910000000000006702, 'TEST_DELIVERY_REQUEST_ID_3', 3, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_3');
INSERT INTO "store_delivery_request" ("delivery_id", "order_id", "store_id", "employee_id", "delivery_request_id", "evidence_version", "before_status", "current_status", "loan_request_id") VALUES (910000000000006603, 910000000000006103, 910000000000006503, 910000000000006703, 'TEST_DELIVERY_REQUEST_ID_4', 4, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_4');
INSERT INTO "store_delivery_request" ("delivery_id", "order_id", "store_id", "employee_id", "delivery_request_id", "evidence_version", "before_status", "current_status", "loan_request_id") VALUES (910000000000006604, 910000000000006104, 910000000000006504, 910000000000006704, 'TEST_DELIVERY_REQUEST_ID_5', 5, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_5');
INSERT INTO "store_delivery_request" ("delivery_id", "order_id", "store_id", "employee_id", "delivery_request_id", "evidence_version", "before_status", "current_status", "loan_request_id") VALUES (910000000000006605, 910000000000006105, 910000000000006505, 910000000000006705, 'TEST_DELIVERY_REQUEST_ID_6', 6, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_6');
INSERT INTO "store_delivery_request" ("delivery_id", "order_id", "store_id", "employee_id", "delivery_request_id", "evidence_version", "before_status", "current_status", "loan_request_id") VALUES (910000000000006606, 910000000000006106, 910000000000006506, 910000000000006706, 'TEST_DELIVERY_REQUEST_ID_7', 7, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_7');
INSERT INTO "store_delivery_request" ("delivery_id", "order_id", "store_id", "employee_id", "delivery_request_id", "evidence_version", "before_status", "current_status", "loan_request_id") VALUES (910000000000006607, 910000000000006107, 910000000000006507, 910000000000006707, 'TEST_DELIVERY_REQUEST_ID_8', 8, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_8');
INSERT INTO "store_delivery_request" ("delivery_id", "order_id", "store_id", "employee_id", "delivery_request_id", "evidence_version", "before_status", "current_status", "loan_request_id") VALUES (910000000000006608, 910000000000006108, 910000000000006508, 910000000000006708, 'TEST_DELIVERY_REQUEST_ID_9', 9, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_9');
INSERT INTO "store_delivery_request" ("delivery_id", "order_id", "store_id", "employee_id", "delivery_request_id", "evidence_version", "before_status", "current_status", "loan_request_id") VALUES (910000000000006609, 910000000000006109, 910000000000006509, 910000000000006709, 'TEST_DELIVERY_REQUEST_ID_10', 10, 'STANDARD', 'STANDARD', 'TEST_LOAN_REQUEST_ID_10');

-- store_employee (10 test rows)
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006700, 'TEST_USERNAME_1', '!disabled-test-account!', 'TEST_EMPLOYEE_01', 'DISABLE', 'SPEI');
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006701, 'TEST_USERNAME_2', '!disabled-test-account!', 'TEST_EMPLOYEE_02', 'DISABLE', 'SPEI');
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006702, 'TEST_USERNAME_3', '!disabled-test-account!', 'TEST_EMPLOYEE_03', 'DISABLE', 'SPEI');
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006703, 'TEST_USERNAME_4', '!disabled-test-account!', 'TEST_EMPLOYEE_04', 'DISABLE', 'SPEI');
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006704, 'TEST_USERNAME_5', '!disabled-test-account!', 'TEST_EMPLOYEE_05', 'DISABLE', 'SPEI');
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006705, 'TEST_USERNAME_6', '!disabled-test-account!', 'TEST_EMPLOYEE_06', 'DISABLE', 'SPEI');
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006706, 'TEST_USERNAME_7', '!disabled-test-account!', 'TEST_EMPLOYEE_07', 'DISABLE', 'SPEI');
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006707, 'TEST_USERNAME_8', '!disabled-test-account!', 'TEST_EMPLOYEE_08', 'DISABLE', 'SPEI');
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006708, 'TEST_USERNAME_9', '!disabled-test-account!', 'TEST_EMPLOYEE_09', 'DISABLE', 'SPEI');
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006709, 'TEST_USERNAME_10', '!disabled-test-account!', 'TEST_EMPLOYEE_10', 'DISABLE', 'SPEI');

-- store_employee_store (10 test rows)
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status") VALUES (910000000000006800, 910000000000006700, 910000000000006500, 'ENABLE');
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status") VALUES (910000000000006801, 910000000000006701, 910000000000006501, 'ENABLE');
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status") VALUES (910000000000006802, 910000000000006702, 910000000000006502, 'ENABLE');
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status") VALUES (910000000000006803, 910000000000006703, 910000000000006503, 'ENABLE');
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status") VALUES (910000000000006804, 910000000000006704, 910000000000006504, 'ENABLE');
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status") VALUES (910000000000006805, 910000000000006705, 910000000000006505, 'ENABLE');
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status") VALUES (910000000000006806, 910000000000006706, 910000000000006506, 'ENABLE');
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status") VALUES (910000000000006807, 910000000000006707, 910000000000006507, 'ENABLE');
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status") VALUES (910000000000006808, 910000000000006708, 910000000000006508, 'ENABLE');
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status") VALUES (910000000000006809, 910000000000006709, 910000000000006509, 'ENABLE');

-- store_evidence (10 test rows)
INSERT INTO "store_evidence" ("evidence_id", "order_id", "version", "status") VALUES (910000000000006900, 910000000000006100, 1, 'LOCKED');
INSERT INTO "store_evidence" ("evidence_id", "order_id", "version", "status") VALUES (910000000000006901, 910000000000006101, 2, 'LOCKED');
INSERT INTO "store_evidence" ("evidence_id", "order_id", "version", "status") VALUES (910000000000006902, 910000000000006102, 3, 'LOCKED');
INSERT INTO "store_evidence" ("evidence_id", "order_id", "version", "status") VALUES (910000000000006903, 910000000000006103, 4, 'LOCKED');
INSERT INTO "store_evidence" ("evidence_id", "order_id", "version", "status") VALUES (910000000000006904, 910000000000006104, 5, 'LOCKED');
INSERT INTO "store_evidence" ("evidence_id", "order_id", "version", "status") VALUES (910000000000006905, 910000000000006105, 6, 'LOCKED');
INSERT INTO "store_evidence" ("evidence_id", "order_id", "version", "status") VALUES (910000000000006906, 910000000000006106, 7, 'LOCKED');
INSERT INTO "store_evidence" ("evidence_id", "order_id", "version", "status") VALUES (910000000000006907, 910000000000006107, 8, 'LOCKED');
INSERT INTO "store_evidence" ("evidence_id", "order_id", "version", "status") VALUES (910000000000006908, 910000000000006108, 9, 'LOCKED');
INSERT INTO "store_evidence" ("evidence_id", "order_id", "version", "status") VALUES (910000000000006909, 910000000000006109, 10, 'LOCKED');

-- store_operation_audit (10 test rows)
INSERT INTO "store_operation_audit" ("audit_id", "employee_id", "store_id", "order_id", "action", "before_status", "after_status") VALUES (910000000000007000, 910000000000006700, 910000000000006500, 910000000000006100, 'TEST_ACTION_1', 'STANDARD', 'STANDARD');
INSERT INTO "store_operation_audit" ("audit_id", "employee_id", "store_id", "order_id", "action", "before_status", "after_status") VALUES (910000000000007001, 910000000000006701, 910000000000006501, 910000000000006101, 'TEST_ACTION_2', 'STANDARD', 'STANDARD');
INSERT INTO "store_operation_audit" ("audit_id", "employee_id", "store_id", "order_id", "action", "before_status", "after_status") VALUES (910000000000007002, 910000000000006702, 910000000000006502, 910000000000006102, 'TEST_ACTION_3', 'STANDARD', 'STANDARD');
INSERT INTO "store_operation_audit" ("audit_id", "employee_id", "store_id", "order_id", "action", "before_status", "after_status") VALUES (910000000000007003, 910000000000006703, 910000000000006503, 910000000000006103, 'TEST_ACTION_4', 'STANDARD', 'STANDARD');
INSERT INTO "store_operation_audit" ("audit_id", "employee_id", "store_id", "order_id", "action", "before_status", "after_status") VALUES (910000000000007004, 910000000000006704, 910000000000006504, 910000000000006104, 'TEST_ACTION_5', 'STANDARD', 'STANDARD');
INSERT INTO "store_operation_audit" ("audit_id", "employee_id", "store_id", "order_id", "action", "before_status", "after_status") VALUES (910000000000007005, 910000000000006705, 910000000000006505, 910000000000006105, 'TEST_ACTION_6', 'STANDARD', 'STANDARD');
INSERT INTO "store_operation_audit" ("audit_id", "employee_id", "store_id", "order_id", "action", "before_status", "after_status") VALUES (910000000000007006, 910000000000006706, 910000000000006506, 910000000000006106, 'TEST_ACTION_7', 'STANDARD', 'STANDARD');
INSERT INTO "store_operation_audit" ("audit_id", "employee_id", "store_id", "order_id", "action", "before_status", "after_status") VALUES (910000000000007007, 910000000000006707, 910000000000006507, 910000000000006107, 'TEST_ACTION_8', 'STANDARD', 'STANDARD');
INSERT INTO "store_operation_audit" ("audit_id", "employee_id", "store_id", "order_id", "action", "before_status", "after_status") VALUES (910000000000007008, 910000000000006708, 910000000000006508, 910000000000006108, 'TEST_ACTION_9', 'STANDARD', 'STANDARD');
INSERT INTO "store_operation_audit" ("audit_id", "employee_id", "store_id", "order_id", "action", "before_status", "after_status") VALUES (910000000000007009, 910000000000006709, 910000000000006509, 910000000000006109, 'TEST_ACTION_10', 'STANDARD', 'STANDARD');

-- store_order_request (10 test rows)
INSERT INTO "store_order_request" ("request_pk", "request_id", "employee_id", "store_id", "order_id", "source", "payload_hash") VALUES (910000000000007100, 'TEST_REQUEST_ID_1', 910000000000006700, 910000000000006500, 910000000000006100, 'TEST_SOURCE_1', '3d8dc1a47611035774214398d10050053d7252d807247f6585699c7771d8d10e');
INSERT INTO "store_order_request" ("request_pk", "request_id", "employee_id", "store_id", "order_id", "source", "payload_hash") VALUES (910000000000007101, 'TEST_REQUEST_ID_2', 910000000000006701, 910000000000006501, 910000000000006101, 'TEST_SOURCE_2', 'aeecaa90adcef15061a34a19ba10a389216f3268b9d57094485b08a56cdac258');
INSERT INTO "store_order_request" ("request_pk", "request_id", "employee_id", "store_id", "order_id", "source", "payload_hash") VALUES (910000000000007102, 'TEST_REQUEST_ID_3', 910000000000006702, 910000000000006502, 910000000000006102, 'TEST_SOURCE_3', '8a4439173866bebb61808ea735be45a08d9e2036d43ac5d0f67c797f67d28db1');
INSERT INTO "store_order_request" ("request_pk", "request_id", "employee_id", "store_id", "order_id", "source", "payload_hash") VALUES (910000000000007103, 'TEST_REQUEST_ID_4', 910000000000006703, 910000000000006503, 910000000000006103, 'TEST_SOURCE_4', 'ddd51d246ddd9fe730774dc0c1a24774d678f5a28aa2e712bac00307f460245e');
INSERT INTO "store_order_request" ("request_pk", "request_id", "employee_id", "store_id", "order_id", "source", "payload_hash") VALUES (910000000000007104, 'TEST_REQUEST_ID_5', 910000000000006704, 910000000000006504, 910000000000006104, 'TEST_SOURCE_5', '215d8a0a6bfd9a536f94ab7e4f4efce647ae6b9761660d311d556edc3ca022f9');
INSERT INTO "store_order_request" ("request_pk", "request_id", "employee_id", "store_id", "order_id", "source", "payload_hash") VALUES (910000000000007105, 'TEST_REQUEST_ID_6', 910000000000006705, 910000000000006505, 910000000000006105, 'TEST_SOURCE_6', '10e30b1c58ad9e39f5ee55c4cb2d85ae4d82e46675fecf1f8750f315a500eb75');
INSERT INTO "store_order_request" ("request_pk", "request_id", "employee_id", "store_id", "order_id", "source", "payload_hash") VALUES (910000000000007106, 'TEST_REQUEST_ID_7', 910000000000006706, 910000000000006506, 910000000000006106, 'TEST_SOURCE_7', '11af8b5c8cb710325ae12326cda6dc8f9c0841c14c0526f3a64604358197a4f0');
INSERT INTO "store_order_request" ("request_pk", "request_id", "employee_id", "store_id", "order_id", "source", "payload_hash") VALUES (910000000000007107, 'TEST_REQUEST_ID_8', 910000000000006707, 910000000000006507, 910000000000006107, 'TEST_SOURCE_8', 'bc91b04751ee3ff1aa46f1c8a25e7d9c32da7ffcadb2c4e6043734dd4177fbdc');
INSERT INTO "store_order_request" ("request_pk", "request_id", "employee_id", "store_id", "order_id", "source", "payload_hash") VALUES (910000000000007108, 'TEST_REQUEST_ID_9', 910000000000006708, 910000000000006508, 910000000000006108, 'TEST_SOURCE_9', 'a029450ad92e9b4e330c6f7b7f9ec0a49ae3728d2a82e6a8c9a3ef5cb6b1d50c');
INSERT INTO "store_order_request" ("request_pk", "request_id", "employee_id", "store_id", "order_id", "source", "payload_hash") VALUES (910000000000007109, 'TEST_REQUEST_ID_10', 910000000000006709, 910000000000006509, 910000000000006109, 'TEST_SOURCE_10', 'cf3e1566202bf8cf0cacbb428be961b8f5e0ba103c82b1412ce0029e8a71e570');

-- store_outbox (10 test rows)
INSERT INTO "store_outbox" ("outbox_id", "event_id", "order_id", "event_type", "status") VALUES (910000000000007200, 'TEST_EVENT_ID_1', 910000000000006100, 'STANDARD', 'PENDING');
INSERT INTO "store_outbox" ("outbox_id", "event_id", "order_id", "event_type", "status") VALUES (910000000000007201, 'TEST_EVENT_ID_2', 910000000000006101, 'STANDARD', 'PENDING');
INSERT INTO "store_outbox" ("outbox_id", "event_id", "order_id", "event_type", "status") VALUES (910000000000007202, 'TEST_EVENT_ID_3', 910000000000006102, 'STANDARD', 'PENDING');
INSERT INTO "store_outbox" ("outbox_id", "event_id", "order_id", "event_type", "status") VALUES (910000000000007203, 'TEST_EVENT_ID_4', 910000000000006103, 'STANDARD', 'PENDING');
INSERT INTO "store_outbox" ("outbox_id", "event_id", "order_id", "event_type", "status") VALUES (910000000000007204, 'TEST_EVENT_ID_5', 910000000000006104, 'STANDARD', 'PENDING');
INSERT INTO "store_outbox" ("outbox_id", "event_id", "order_id", "event_type", "status") VALUES (910000000000007205, 'TEST_EVENT_ID_6', 910000000000006105, 'STANDARD', 'PENDING');
INSERT INTO "store_outbox" ("outbox_id", "event_id", "order_id", "event_type", "status") VALUES (910000000000007206, 'TEST_EVENT_ID_7', 910000000000006106, 'STANDARD', 'PENDING');
INSERT INTO "store_outbox" ("outbox_id", "event_id", "order_id", "event_type", "status") VALUES (910000000000007207, 'TEST_EVENT_ID_8', 910000000000006107, 'STANDARD', 'PENDING');
INSERT INTO "store_outbox" ("outbox_id", "event_id", "order_id", "event_type", "status") VALUES (910000000000007208, 'TEST_EVENT_ID_9', 910000000000006108, 'STANDARD', 'PENDING');
INSERT INTO "store_outbox" ("outbox_id", "event_id", "order_id", "event_type", "status") VALUES (910000000000007209, 'TEST_EVENT_ID_10', 910000000000006109, 'STANDARD', 'PENDING');

-- store_upload_session (10 test rows)
INSERT INTO "store_upload_session" ("session_id", "ticket_id", "order_id", "session_hash", "status", "expire_at", "actions") VALUES (910000000000007300, 910000000000007400, 910000000000006100, 'TEST_SESSION_HASH_1', 'ACTIVE', '2026-01-08 00:00:00', 'TEST_ACTIONS_1');
INSERT INTO "store_upload_session" ("session_id", "ticket_id", "order_id", "session_hash", "status", "expire_at", "actions") VALUES (910000000000007301, 910000000000007401, 910000000000006101, 'TEST_SESSION_HASH_2', 'ACTIVE', '2026-01-08 00:00:01', 'TEST_ACTIONS_2');
INSERT INTO "store_upload_session" ("session_id", "ticket_id", "order_id", "session_hash", "status", "expire_at", "actions") VALUES (910000000000007302, 910000000000007402, 910000000000006102, 'TEST_SESSION_HASH_3', 'ACTIVE', '2026-01-08 00:00:02', 'TEST_ACTIONS_3');
INSERT INTO "store_upload_session" ("session_id", "ticket_id", "order_id", "session_hash", "status", "expire_at", "actions") VALUES (910000000000007303, 910000000000007403, 910000000000006103, 'TEST_SESSION_HASH_4', 'ACTIVE', '2026-01-08 00:00:03', 'TEST_ACTIONS_4');
INSERT INTO "store_upload_session" ("session_id", "ticket_id", "order_id", "session_hash", "status", "expire_at", "actions") VALUES (910000000000007304, 910000000000007404, 910000000000006104, 'TEST_SESSION_HASH_5', 'ACTIVE', '2026-01-08 00:00:04', 'TEST_ACTIONS_5');
INSERT INTO "store_upload_session" ("session_id", "ticket_id", "order_id", "session_hash", "status", "expire_at", "actions") VALUES (910000000000007305, 910000000000007405, 910000000000006105, 'TEST_SESSION_HASH_6', 'ACTIVE', '2026-01-08 00:00:05', 'TEST_ACTIONS_6');
INSERT INTO "store_upload_session" ("session_id", "ticket_id", "order_id", "session_hash", "status", "expire_at", "actions") VALUES (910000000000007306, 910000000000007406, 910000000000006106, 'TEST_SESSION_HASH_7', 'ACTIVE', '2026-01-08 00:00:06', 'TEST_ACTIONS_7');
INSERT INTO "store_upload_session" ("session_id", "ticket_id", "order_id", "session_hash", "status", "expire_at", "actions") VALUES (910000000000007307, 910000000000007407, 910000000000006107, 'TEST_SESSION_HASH_8', 'ACTIVE', '2026-01-08 00:00:07', 'TEST_ACTIONS_8');
INSERT INTO "store_upload_session" ("session_id", "ticket_id", "order_id", "session_hash", "status", "expire_at", "actions") VALUES (910000000000007308, 910000000000007408, 910000000000006108, 'TEST_SESSION_HASH_9', 'ACTIVE', '2026-01-08 00:00:08', 'TEST_ACTIONS_9');
INSERT INTO "store_upload_session" ("session_id", "ticket_id", "order_id", "session_hash", "status", "expire_at", "actions") VALUES (910000000000007309, 910000000000007409, 910000000000006109, 'TEST_SESSION_HASH_10', 'ACTIVE', '2026-01-08 00:00:09', 'TEST_ACTIONS_10');

-- store_upload_ticket (10 test rows)
INSERT INTO "store_upload_ticket" ("ticket_id", "order_id", "store_id", "ticket_hash", "generation", "status", "expire_at") VALUES (910000000000007400, 910000000000006100, 910000000000006500, 'TEST_TICKET_HASH_1', 1, 'NEW', '2026-01-08 00:00:00');
INSERT INTO "store_upload_ticket" ("ticket_id", "order_id", "store_id", "ticket_hash", "generation", "status", "expire_at") VALUES (910000000000007401, 910000000000006101, 910000000000006501, 'TEST_TICKET_HASH_2', 2, 'NEW', '2026-01-08 00:00:01');
INSERT INTO "store_upload_ticket" ("ticket_id", "order_id", "store_id", "ticket_hash", "generation", "status", "expire_at") VALUES (910000000000007402, 910000000000006102, 910000000000006502, 'TEST_TICKET_HASH_3', 3, 'NEW', '2026-01-08 00:00:02');
INSERT INTO "store_upload_ticket" ("ticket_id", "order_id", "store_id", "ticket_hash", "generation", "status", "expire_at") VALUES (910000000000007403, 910000000000006103, 910000000000006503, 'TEST_TICKET_HASH_4', 4, 'NEW', '2026-01-08 00:00:03');
INSERT INTO "store_upload_ticket" ("ticket_id", "order_id", "store_id", "ticket_hash", "generation", "status", "expire_at") VALUES (910000000000007404, 910000000000006104, 910000000000006504, 'TEST_TICKET_HASH_5', 5, 'NEW', '2026-01-08 00:00:04');
INSERT INTO "store_upload_ticket" ("ticket_id", "order_id", "store_id", "ticket_hash", "generation", "status", "expire_at") VALUES (910000000000007405, 910000000000006105, 910000000000006505, 'TEST_TICKET_HASH_6', 6, 'NEW', '2026-01-08 00:00:05');
INSERT INTO "store_upload_ticket" ("ticket_id", "order_id", "store_id", "ticket_hash", "generation", "status", "expire_at") VALUES (910000000000007406, 910000000000006106, 910000000000006506, 'TEST_TICKET_HASH_7', 7, 'NEW', '2026-01-08 00:00:06');
INSERT INTO "store_upload_ticket" ("ticket_id", "order_id", "store_id", "ticket_hash", "generation", "status", "expire_at") VALUES (910000000000007407, 910000000000006107, 910000000000006507, 'TEST_TICKET_HASH_8', 8, 'NEW', '2026-01-08 00:00:07');
INSERT INTO "store_upload_ticket" ("ticket_id", "order_id", "store_id", "ticket_hash", "generation", "status", "expire_at") VALUES (910000000000007408, 910000000000006108, 910000000000006508, 'TEST_TICKET_HASH_9', 9, 'NEW', '2026-01-08 00:00:08');
INSERT INTO "store_upload_ticket" ("ticket_id", "order_id", "store_id", "ticket_hash", "generation", "status", "expire_at") VALUES (910000000000007409, 910000000000006109, 910000000000006509, 'TEST_TICKET_HASH_10', 10, 'NEW', '2026-01-08 00:00:09');

COMMIT;

-- mall-online-offline-purchase full schema sync
-- mall-online-offline-purchase 商城增量(PostgreSQL)；仅目标商城库离线发布
-- 流程单是销售主线，不复制收款、授信、放款事实；历史订单不回填流程。

create table mall_purchase_process (
  process_id bigint primary key,
  process_no varchar(40) not null unique,
  customer_user_id bigint not null,
  entry_type varchar(24) not null,
  source_channel varchar(16) not null default 'H5',
  target_store_id bigint not null,
  target_goods_id bigint not null,
  intended_pay_type varchar(24),
  create_request_id varchar(64) not null,
  create_request_hash char(64) not null,
  lifecycle_status varchar(16) not null default 'ACTIVE',
  current_stage varchar(24) not null default 'INTENT',
  visit_id bigint,
  arrived_store_id bigint,
  arrived_at timestamp,
  arrival_method varchar(24),
  verified_by_employee_id bigint,
  current_employee_id bigint,
  exception_code varchar(64),
  closed_reason varchar(500),
  won_order_id bigint,
  version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint uk_mall_purchase_process_request unique (customer_user_id, create_request_id),
  constraint ck_mall_purchase_process_version check (version >= 0)
);
create index idx_mall_purchase_process_customer on mall_purchase_process (customer_user_id, lifecycle_status, process_id);
create index idx_mall_purchase_process_store on mall_purchase_process (target_store_id, lifecycle_status, process_id);
create index idx_mall_purchase_process_visit on mall_purchase_process (visit_id);

create table mall_visit_pass (
  pass_id bigint primary key,
  process_id bigint not null unique,
  customer_user_id bigint not null,
  store_id bigint not null,
  pass_hash char(64) not null unique,
  generation integer not null default 1,
  status varchar(16) not null default 'ACTIVE',
  expires_at timestamp not null,
  consumed_at timestamp,
  consumed_by_employee_id bigint,
  version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint ck_mall_visit_pass_generation check (generation >= 1),
  constraint ck_mall_visit_pass_version check (version >= 0)
);
create index idx_mall_visit_pass_expire on mall_visit_pass (status, expires_at);

create table mall_store_visit (
  visit_id bigint primary key,
  process_id bigint not null unique,
  customer_user_id bigint not null,
  store_id bigint not null,
  employee_id bigint not null,
  pass_id bigint not null unique,
  arrival_method varchar(24) not null,
  verify_request_id varchar(64) not null,
  arrived_at timestamp not null,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0'
);
create index idx_mall_store_visit_store on mall_store_visit (store_id, arrived_at);
create index idx_mall_store_visit_employee on mall_store_visit (employee_id, arrived_at);

create table mall_purchase_process_event (
  event_id bigint primary key,
  process_id bigint not null,
  event_key varchar(128) not null,
  event_type varchar(48) not null,
  from_stage varchar(24), to_stage varchar(24), from_status varchar(16), to_status varchar(16),
  actor_type varchar(16) not null, actor_id bigint,
  evidence_type varchar(32), evidence_id varchar(128), detail_json text,
  occurred_at timestamp not null,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp,
  constraint uk_mall_purchase_event_key unique (process_id, event_key)
);
create index idx_mall_purchase_event_timeline on mall_purchase_process_event (process_id, occurred_at, event_id);

create table mall_collection_order (
  collection_id bigint primary key,
  collection_no varchar(40) not null unique,
  order_id bigint not null, order_no varchar(40) not null, purchase_process_id bigint,
  customer_user_id bigint not null, store_id bigint not null,
  source_type varchar(16) not null, channel varchar(32) not null,
  amount numeric(18,2) not null, currency char(3) not null, status varchar(24) not null, expires_at timestamp,
  request_id varchar(128) not null, provider varchar(32), channel_trade_no varchar(128),
  evidence_ref varchar(500), registered_by_employee_id bigint, registered_at timestamp,
  confirmed_by_customer_id bigint, confirmed_at timestamp, rejected_at timestamp, reject_reason varchar(500),
  failure_code varchar(64), failure_message varchar(500), paid_at timestamp, success_lock bigint unique,
  version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint uk_mall_collection_request unique (source_type, request_id),
  constraint ck_mall_collection_amount check (amount > 0),
  constraint ck_mall_collection_version check (version >= 0)
);
create index idx_mall_collection_order on mall_collection_order (order_id, status, collection_id);
create index idx_mall_collection_process on mall_collection_order (purchase_process_id, status);
create index idx_mall_collection_recovery on mall_collection_order (status, update_time);

create table mall_collection_refund (
  refund_id bigint primary key,
  refund_no varchar(40) not null unique,
  collection_id bigint not null, order_id bigint not null,
  amount numeric(18,2) not null, currency char(3) not null,
  source_type varchar(16) not null, channel varchar(32) not null, status varchar(24) not null,
  request_id varchar(128) not null, evidence_ref varchar(500),
  registered_by_employee_id bigint, registered_at timestamp,
  confirmed_by_customer_id bigint, confirmed_at timestamp,
  channel_refund_no varchar(128), paid_at timestamp, failure_message varchar(500),
  version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint uk_mall_refund_request unique (source_type, request_id),
  constraint ck_mall_refund_amount check (amount > 0),
  constraint ck_mall_refund_version check (version >= 0)
);
create index idx_mall_refund_collection on mall_collection_refund (collection_id, status, refund_id);
create index idx_mall_refund_order on mall_collection_refund (order_id, status, refund_id);

create table mall_purchase_order_request (
  request_pk bigint primary key,
  request_id varchar(64) not null, process_id bigint not null, employee_id bigint not null,
  order_id bigint not null unique, payload_hash char(64) not null,
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp,
  constraint uk_mall_purchase_order_request unique (process_id, request_id)
);

create table mall_purchase_outbox (
  outbox_id bigint primary key,
  event_id varchar(160) not null unique,
  event_type varchar(48) not null, aggregate_type varchar(24) not null, aggregate_id bigint not null,
  request_id varchar(128) not null, payload_json text not null,
  status varchar(16) not null default 'PENDING', attempt_count integer not null default 0,
  next_retry_time timestamp, last_error varchar(500), version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp,
  del_flag char(1) not null default '0',
  constraint uk_mall_purchase_outbox_request unique (event_type, request_id)
);
create index idx_mall_purchase_outbox_retry on mall_purchase_outbox (status, next_retry_time, outbox_id);
create index idx_mall_purchase_outbox_aggregate on mall_purchase_outbox (aggregate_type, aggregate_id);

create table mall_fulfillment_profile (
  profile_id bigint primary key,
  profile_code varchar(64) not null,
  profile_type varchar(24) not null,
  scope_type varchar(16) not null, scope_id bigint,
  version integer not null, status varchar(16) not null, requirements_json text not null,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint uk_mall_fulfillment_profile_version unique (profile_code, version)
);
create index idx_mall_fulfillment_profile_scope on mall_fulfillment_profile (scope_type, scope_id, status);

create table mall_order_delivery (
  delivery_id bigint primary key,
  delivery_no varchar(40) not null unique,
  order_id bigint not null, order_no varchar(40) not null, purchase_process_id bigint not null,
  customer_user_id bigint not null, store_id bigint not null, employee_id bigint not null,
  request_id varchar(64) not null,
  profile_id bigint not null, profile_code varchar(64) not null, profile_type varchar(24) not null,
  profile_version integer not null, recipient_name varchar(100) not null,
  item_identifiers_json text not null, evidence_refs_json text,
  vehicle_vin varchar(17), emergency_contact_name varchar(100), emergency_contact_phone varchar(32),
  authorization_confirmed boolean not null default false,
  status varchar(24) not null, registered_at timestamp not null,
  customer_confirmed_by bigint, confirmed_at timestamp, rejected_at timestamp, reject_reason varchar(500),
  version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint uk_mall_delivery_order_request unique (order_id, request_id),
  constraint ck_mall_delivery_version check (version >= 0)
);
create index idx_mall_delivery_process on mall_order_delivery (purchase_process_id, status);
create index idx_mall_delivery_order on mall_order_delivery (order_id, status, delivery_id);

alter table mall_order add column purchase_process_id bigint;
create index idx_mall_order_purchase_process on mall_order (purchase_process_id, status);
