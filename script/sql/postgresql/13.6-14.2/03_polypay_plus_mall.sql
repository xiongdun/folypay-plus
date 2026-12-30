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
DROP TABLE IF EXISTS "order_evidence_access_audit" CASCADE;
DROP TABLE IF EXISTS "store_operation_audit" CASCADE;
DROP TABLE IF EXISTS "store_evidence" CASCADE;
DROP TABLE IF EXISTS "store_employee_store" CASCADE;
DROP TABLE IF EXISTS "store_employee" CASCADE;
DROP TABLE IF EXISTS "store_delivery_request" CASCADE;
DROP TABLE IF EXISTS "mall_store" CASCADE;
DROP TABLE IF EXISTS "mall_promotion_goods" CASCADE;
DROP TABLE IF EXISTS "mall_promotion" CASCADE;
DROP TABLE IF EXISTS "mall_order_claim" CASCADE;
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
  "min_down_payment" numeric(18,2) DEFAULT NULL,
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
  "user_id" bigint DEFAULT NULL,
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
  "claim_status" varchar(16) DEFAULT 'UNCLAIMED',
  "contact_phone_hash" char(64) DEFAULT NULL,
  "contact_phone_region" varchar(8) DEFAULT NULL,
  "collection_source" varchar(16) DEFAULT NULL,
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
CREATE INDEX "idx_mall_order_claim_phone" ON "mall_order" ("contact_phone_hash", "source", "status");
CREATE INDEX "idx_mall_order_source_status" ON "mall_order" ("source", "store_id", "status");
CREATE TABLE "mall_order_claim" (
  "claim_id" bigint NOT NULL,
  "order_id" bigint NOT NULL,
  "store_id" bigint NOT NULL,
  "phone_hash" char(64) NOT NULL,
  "claimed_user_id" bigint NOT NULL,
  "claim_request_id" varchar(64) NOT NULL,
  "status" varchar(16) NOT NULL DEFAULT 'CLAIMED',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("claim_id")
);
COMMENT ON TABLE "mall_order_claim" IS '门店代客订单认领记录';
CREATE UNIQUE INDEX "uk_mall_order_claim_order" ON "mall_order_claim" ("order_id");
CREATE UNIQUE INDEX "uk_mall_order_claim_request" ON "mall_order_claim" ("claim_request_id");
CREATE INDEX "idx_mall_order_claim_user" ON "mall_order_claim" ("claimed_user_id", "create_time");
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
  "emergency_contact_relationship" varchar(32) DEFAULT NULL,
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
CREATE TABLE "order_evidence_access_audit" (
  "audit_id" bigint NOT NULL,
  "actor_type" varchar(16) NOT NULL,
  "actor_id" bigint NOT NULL,
  "store_id" bigint DEFAULT NULL,
  "order_no" varchar(40) NOT NULL,
  "category" varchar(32) DEFAULT NULL,
  "evidence_code" varchar(32) DEFAULT NULL,
  "action" varchar(16) NOT NULL,
  "allowed" char(1) NOT NULL,
  "reason" varchar(500) DEFAULT NULL,
  "request_id" varchar(128) DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("audit_id")
);
COMMENT ON TABLE "order_evidence_access_audit" IS '订单影像访问审计';
COMMENT ON COLUMN "order_evidence_access_audit"."actor_type" IS '操作主体类型(STORE门店员工 ADMIN后台用户)';
CREATE INDEX "idx_order_evidence_audit_order" ON "order_evidence_access_audit" ("order_no", "create_time");
CREATE INDEX "idx_order_evidence_audit_actor" ON "order_evidence_access_audit" ("actor_type", "actor_id", "create_time");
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

-- 4. Realistic catalog demo data: 10 categories, 10 products and 10 showrooms.
-- Local demonstration data; names, locations and products are examples, not real customers or transactions.
-- mall_category (10 realistic rows)
INSERT INTO "mall_category" ("category_id", "parent_id", "name_es", "name_zh", "name_en", "sort_order", "status", "del_flag") VALUES (910000000000005000, 0, 'Celulares y Smartphones', '智能手机', 'Smartphones', 10, 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "parent_id", "name_es", "name_zh", "name_en", "sort_order", "status", "del_flag") VALUES (910000000000005001, 0, 'Laptops y Computadoras', '笔记本电脑', 'Laptops and Computers', 20, 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "parent_id", "name_es", "name_zh", "name_en", "sort_order", "status", "del_flag") VALUES (910000000000005002, 0, 'Tablets y Lectores', '平板电脑', 'Tablets and eReaders', 30, 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "parent_id", "name_es", "name_zh", "name_en", "sort_order", "status", "del_flag") VALUES (910000000000005003, 0, 'Audio y Audifonos', '影音耳机', 'Audio and Headphones', 40, 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "parent_id", "name_es", "name_zh", "name_en", "sort_order", "status", "del_flag") VALUES (910000000000005004, 0, 'Televisores y Video', '电视与家庭影音', 'TV and Home Video', 50, 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "parent_id", "name_es", "name_zh", "name_en", "sort_order", "status", "del_flag") VALUES (910000000000005005, 0, 'Electrodomesticos', '家用电器', 'Home Appliances', 60, 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "parent_id", "name_es", "name_zh", "name_en", "sort_order", "status", "del_flag") VALUES (910000000000005006, 0, 'Accesorios de Computo', '电脑配件', 'Computer Accessories', 70, 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "parent_id", "name_es", "name_zh", "name_en", "sort_order", "status", "del_flag") VALUES (910000000000005007, 0, 'Relojes Inteligentes', '智能手表', 'Smartwatches', 80, 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "parent_id", "name_es", "name_zh", "name_en", "sort_order", "status", "del_flag") VALUES (910000000000005008, 0, 'Camaras y Accion', '相机与运动影像', 'Cameras and Action', 90, 'ENABLE', '0');
INSERT INTO "mall_category" ("category_id", "parent_id", "name_es", "name_zh", "name_en", "sort_order", "status", "del_flag") VALUES (910000000000005009, 0, 'Hogar Inteligente', '智能家居', 'Smart Home', 100, 'ENABLE', '0');

-- mall_goods (10 realistic rows)
INSERT INTO "mall_goods" ("goods_id", "category_id", "goods_code", "brand", "model", "name_es", "name_zh", "name_en", "description_es", "description_zh", "description_en", "price", "original_price", "currency", "stock_quantity", "warranty_months", "cover_oss_id", "image_oss_ids", "status", "is_hot", "sort_order", "del_flag") VALUES (910000000000005700, 910000000000005000, 'FOL-SM-A55-256', 'Samsung', 'Galaxy A55 5G 256 GB', 'Samsung Galaxy A55 5G 256 GB', '三星 Galaxy A55 5G 256GB', 'Samsung Galaxy A55 5G 256GB', 'Smartphone con pantalla Super AMOLED de 6.6 pulgadas, camara de 50 MP y bateria de 5000 mAh.', '6.6英寸Super AMOLED屏幕，5000万像素主摄，5000mAh电池。', 'Smartphone with a 6.6-inch Super AMOLED display, 50 MP camera and 5000 mAh battery.', 12999, 14999, 'MXN', 32, 12, 1, '1', 'ON_SHELF', '1', 10, '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "goods_code", "brand", "model", "name_es", "name_zh", "name_en", "description_es", "description_zh", "description_en", "price", "original_price", "currency", "stock_quantity", "warranty_months", "cover_oss_id", "image_oss_ids", "status", "is_hot", "sort_order", "del_flag") VALUES (910000000000005701, 910000000000005000, 'FOL-MO-50F-256', 'Motorola', 'Edge 50 Fusion 256 GB', 'Motorola Edge 50 Fusion 256 GB', '摩托罗拉 Edge 50 Fusion 256GB', 'Motorola Edge 50 Fusion 256GB', 'Smartphone 5G con pantalla pOLED de 6.7 pulgadas, camara de 50 MP y carga TurboPower de 68 W.', '6.7英寸pOLED屏幕5G手机，5000万像素主摄，支持68W快充。', '5G smartphone with a 6.7-inch pOLED display, 50 MP camera and 68 W TurboPower charging.', 11499, 12999, 'MXN', 24, 12, 2, '2', 'ON_SHELF', '0', 20, '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "goods_code", "brand", "model", "name_es", "name_zh", "name_en", "description_es", "description_zh", "description_en", "price", "original_price", "currency", "stock_quantity", "warranty_months", "cover_oss_id", "image_oss_ids", "status", "is_hot", "sort_order", "del_flag") VALUES (910000000000005702, 910000000000005000, 'FOL-XM-RN14P-256', 'Xiaomi', 'Redmi Note 14 Pro 5G 256 GB', 'Xiaomi Redmi Note 14 Pro 5G 256 GB', '小米 Redmi Note 14 Pro 5G 256GB', 'Xiaomi Redmi Note 14 Pro 5G 256GB', 'Telefono 5G con pantalla AMOLED de 6.67 pulgadas, camara principal de 200 MP y bateria de 5500 mAh.', '6.67英寸AMOLED屏幕5G手机，2亿像素主摄，5500mAh电池。', '5G phone with a 6.67-inch AMOLED display, 200 MP main camera and 5500 mAh battery.', 9999, 11999, 'MXN', 40, 12, 3, '3', 'ON_SHELF', '1', 30, '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "goods_code", "brand", "model", "name_es", "name_zh", "name_en", "description_es", "description_zh", "description_en", "price", "original_price", "currency", "stock_quantity", "warranty_months", "cover_oss_id", "image_oss_ids", "status", "is_hot", "sort_order", "del_flag") VALUES (910000000000005703, 910000000000005000, 'FOL-AP-IP15-128', 'Apple', 'iPhone 15 128 GB', 'Apple iPhone 15 128 GB', '苹果 iPhone 15 128GB', 'Apple iPhone 15 128GB', 'iPhone 15 de 128 GB con pantalla Super Retina XDR de 6.1 pulgadas, chip A16 Bionic y camara principal de 48 MP.', '128GB iPhone 15，6.1英寸超视网膜XDR屏幕，A16仿生芯片，4800万像素主摄。', '128 GB iPhone 15 with a 6.1-inch Super Retina XDR display, A16 Bionic chip and 48 MP main camera.', 18999, 20999, 'MXN', 12, 12, 4, '4', 'ON_SHELF', '1', 40, '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "goods_code", "brand", "model", "name_es", "name_zh", "name_en", "description_es", "description_zh", "description_en", "price", "original_price", "currency", "stock_quantity", "warranty_months", "cover_oss_id", "image_oss_ids", "status", "is_hot", "sort_order", "del_flag") VALUES (910000000000005704, 910000000000005001, 'FOL-HP-PAV14-I5', 'HP', 'Pavilion 14 ew1055la', 'HP Pavilion 14 pulgadas Core i5 16 GB 512 GB', '惠普 Pavilion 14 英寸 i5 16GB 512GB', 'HP Pavilion 14-inch Core i5 16 GB 512 GB', 'Laptop HP Pavilion 14 con procesador Intel Core i5 de 13a generacion, 16 GB de RAM y SSD de 512 GB.', '惠普 Pavilion 14英寸笔记本，第13代英特尔酷睿i5处理器，16GB内存，512GB固态硬盘。', 'HP Pavilion 14 laptop with a 13th Gen Intel Core i5 processor, 16 GB RAM and 512 GB SSD.', 22999, 24999, 'MXN', 15, 12, 5, '5', 'ON_SHELF', '1', 50, '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "goods_code", "brand", "model", "name_es", "name_zh", "name_en", "description_es", "description_zh", "description_en", "price", "original_price", "currency", "stock_quantity", "warranty_months", "cover_oss_id", "image_oss_ids", "status", "is_hot", "sort_order", "del_flag") VALUES (910000000000005705, 910000000000005001, 'FOL-LN-IP3-R5', 'Lenovo', 'IdeaPad Slim 3 15IAH8', 'Lenovo IdeaPad Slim 3 Ryzen 5 8 GB 512 GB', '联想 IdeaPad Slim 3 锐龙5 8GB 512GB', 'Lenovo IdeaPad Slim 3 Ryzen 5 8 GB 512 GB', 'Laptop Lenovo IdeaPad Slim 3 con procesador AMD Ryzen 5, 8 GB de RAM y SSD de 512 GB para trabajo diario.', '联想 IdeaPad Slim 3 笔记本，AMD锐龙5处理器，8GB内存，512GB固态硬盘。', 'Lenovo IdeaPad Slim 3 laptop with AMD Ryzen 5 processor, 8 GB RAM and 512 GB SSD.', 15999, 17999, 'MXN', 18, 12, 6, '6', 'ON_SHELF', '0', 60, '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "goods_code", "brand", "model", "name_es", "name_zh", "name_en", "description_es", "description_zh", "description_en", "price", "original_price", "currency", "stock_quantity", "warranty_months", "cover_oss_id", "image_oss_ids", "status", "is_hot", "sort_order", "del_flag") VALUES (910000000000005706, 910000000000005004, 'FOL-LG-55UHD', 'LG', '55UR7800PSA', 'LG Smart TV 55 pulgadas UHD 4K', 'LG 55英寸 UHD 4K 智能电视', 'LG 55-inch UHD 4K Smart TV', 'Televisor LG UHD 4K de 55 pulgadas con procesador a5 Gen5 AI, webOS y HDR10 Pro.', 'LG 55英寸 UHD 4K智能电视，搭载a5 Gen5 AI处理器，webOS系统，支持HDR10 Pro。', 'LG 55-inch UHD 4K smart TV with a5 Gen5 AI processor, webOS and HDR10 Pro support.', 12999, 14999, 'MXN', 10, 12, 7, '7', 'ON_SHELF', '1', 70, '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "goods_code", "brand", "model", "name_es", "name_zh", "name_en", "description_es", "description_zh", "description_en", "price", "original_price", "currency", "stock_quantity", "warranty_months", "cover_oss_id", "image_oss_ids", "status", "is_hot", "sort_order", "del_flag") VALUES (910000000000005707, 910000000000005003, 'FOL-SO-WH1000XM5', 'Sony', 'WH-1000XM5', 'Sony WH-1000XM5 Audifonos inalambricos', '索尼 WH-1000XM5 无线降噪耳机', 'Sony WH-1000XM5 Wireless Headphones', 'Audifonos inalambricos con cancelacion de ruido, bateria de hasta 30 horas y conexion Bluetooth multipunto.', '支持主动降噪的无线耳机，续航最高30小时，支持蓝牙多点连接。', 'Wireless noise-canceling headphones with up to 30 hours of battery life and multipoint Bluetooth.', 7999, 8999, 'MXN', 14, 12, 8, '8', 'ON_SHELF', '0', 80, '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "goods_code", "brand", "model", "name_es", "name_zh", "name_en", "description_es", "description_zh", "description_en", "price", "original_price", "currency", "stock_quantity", "warranty_months", "cover_oss_id", "image_oss_ids", "status", "is_hot", "sort_order", "del_flag") VALUES (910000000000005708, 910000000000005007, 'FOL-XM-BAND9', 'Xiaomi', 'Smart Band 9', 'Xiaomi Smart Band 9', '小米手环 9', 'Xiaomi Smart Band 9', 'Pulsera de actividad con pantalla AMOLED de 1.62 pulgadas, monitoreo de frecuencia cardiaca y hasta 21 dias de bateria.', '1.62英寸AMOLED屏幕智能手环，支持心率监测，续航最高21天。', 'Fitness band with a 1.62-inch AMOLED display, heart rate monitoring and up to 21 days of battery life.', 999, 1199, 'MXN', 50, 12, 9, '9', 'ON_SHELF', '1', 90, '0');
INSERT INTO "mall_goods" ("goods_id", "category_id", "goods_code", "brand", "model", "name_es", "name_zh", "name_en", "description_es", "description_zh", "description_en", "price", "original_price", "currency", "stock_quantity", "warranty_months", "cover_oss_id", "image_oss_ids", "status", "is_hot", "sort_order", "del_flag") VALUES (910000000000005709, 910000000000005005, 'FOL-WP-LAV8KG', 'Whirlpool', '8MWTW2024WJM', 'Whirlpool Lavadora de carga frontal 8 kg', '惠而浦 8 公斤滚筒洗衣机', 'Whirlpool 8 kg Front Load Washing Machine', 'Lavadora de carga frontal Whirlpool de 8 kg con 16 ciclos de lavado y tecnologia 6th Sense.', '惠而浦8公斤滚筒洗衣机，提供16种洗涤程序，配备6th Sense智能感应技术。', 'Whirlpool 8 kg front-load washing machine with 16 wash cycles and 6th Sense technology.', 16999, 18999, 'MXN', 8, 24, 10, '10', 'ON_SHELF', '0', 100, '0');

-- mall_store (10 realistic rows)
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "phone", "whatsapp", "business_hours", "state", "municipality", "colonia", "street", "num_exterior", "num_interior", "postal_code", "address_reference", "latitude", "longitude", "iva_rate", "support_pickup", "status", "sort_order", "del_flag") VALUES (910000000000006500, 'FoalPay Centro Historico', 'FoalPay 历史中心店', 'FoalPay Centro Historico', '+525555010101', '+525555010101', 'Lun-Sab 10:00-20:00; Dom 11:00-18:00', 'Ciudad de Mexico', 'Cuauhtemoc', 'Centro Historico', 'Calle 5 de Febrero', '205', '', '06000', 'Frente a Plaza de la Tecnologia', 19.4319000, -99.1326000, 16.00, '1', 'ENABLE', 10, '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "phone", "whatsapp", "business_hours", "state", "municipality", "colonia", "street", "num_exterior", "num_interior", "postal_code", "address_reference", "latitude", "longitude", "iva_rate", "support_pickup", "status", "sort_order", "del_flag") VALUES (910000000000006501, 'FoalPay Polanco', 'FoalPay 波兰科店', 'FoalPay Polanco', '+525555010102', '+525555010102', 'Lun-Sab 11:00-21:00; Dom 12:00-19:00', 'Ciudad de Mexico', 'Miguel Hidalgo', 'Polanco', 'Av. Presidente Masaryk', '315', '', '11560', 'Cerca de Parque Lincoln', 19.4315000, -99.1965000, 16.00, '1', 'ENABLE', 20, '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "phone", "whatsapp", "business_hours", "state", "municipality", "colonia", "street", "num_exterior", "num_interior", "postal_code", "address_reference", "latitude", "longitude", "iva_rate", "support_pickup", "status", "sort_order", "del_flag") VALUES (910000000000006502, 'FoalPay Santa Fe', 'FoalPay 圣塔菲店', 'FoalPay Santa Fe', '+525555010103', '+525555010103', 'Lun-Dom 10:00-21:00', 'Ciudad de Mexico', 'Alvaro Obregon', 'Santa Fe', 'Av. Prolongacion Paseo de la Reforma', '400', '', '01219', 'Centro Comercial Santa Fe', 19.3664000, -99.2617000, 16.00, '1', 'ENABLE', 30, '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "phone", "whatsapp", "business_hours", "state", "municipality", "colonia", "street", "num_exterior", "num_interior", "postal_code", "address_reference", "latitude", "longitude", "iva_rate", "support_pickup", "status", "sort_order", "del_flag") VALUES (910000000000006503, 'FoalPay Guadalajara Chapalita', 'FoalPay 瓜达拉哈拉查帕利塔店', 'FoalPay Guadalajara Chapalita', '+523333010104', '+523333010104', 'Lun-Sab 10:00-20:00; Dom 11:00-18:00', 'Jalisco', 'Guadalajara', 'Chapalita', 'Av. Jose Guadalupe Gallo', '1200', '', '45040', 'A una cuadra de Glorieta Chapalita', 20.6744000, -103.3995000, 16.00, '1', 'ENABLE', 40, '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "phone", "whatsapp", "business_hours", "state", "municipality", "colonia", "street", "num_exterior", "num_interior", "postal_code", "address_reference", "latitude", "longitude", "iva_rate", "support_pickup", "status", "sort_order", "del_flag") VALUES (910000000000006504, 'FoalPay Monterrey Valle', 'FoalPay 蒙特雷瓦列店', 'FoalPay Monterrey Valle', '+528181010105', '+528181010105', 'Lun-Sab 11:00-21:00; Dom 12:00-19:00', 'Nuevo Leon', 'San Pedro Garza Garcia', 'Valle Oriente', 'Av. Manuel Gomez Morin', '350', '', '66260', 'Junto a Fashion Drive', 25.6450000, -100.3150000, 16.00, '1', 'ENABLE', 50, '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "phone", "whatsapp", "business_hours", "state", "municipality", "colonia", "street", "num_exterior", "num_interior", "postal_code", "address_reference", "latitude", "longitude", "iva_rate", "support_pickup", "status", "sort_order", "del_flag") VALUES (910000000000006505, 'FoalPay Puebla Angelopolis', 'FoalPay 普埃布拉安赫洛波利斯店', 'FoalPay Puebla Angelopolis', '+522222010106', '+522222010106', 'Lun-Dom 11:00-20:00', 'Puebla', 'San Andres Cholula', 'Reserva Territorial Atlixcayotl', 'Blvd. del Nino Poblano', '2900', '', '72810', 'Zona Angelopolis', 19.0200000, -98.2450000, 16.00, '1', 'ENABLE', 60, '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "phone", "whatsapp", "business_hours", "state", "municipality", "colonia", "street", "num_exterior", "num_interior", "postal_code", "address_reference", "latitude", "longitude", "iva_rate", "support_pickup", "status", "sort_order", "del_flag") VALUES (910000000000006506, 'FoalPay Queretaro Juriquilla', 'FoalPay 克雷塔罗胡里基利亚店', 'FoalPay Queretaro Juriquilla', '+524421010107', '+524421010107', 'Lun-Sab 10:00-20:00; Dom 11:00-18:00', 'Queretaro', 'Queretaro', 'Juriquilla', 'Blvd. Universidades', '560', '', '76226', 'Frente a Plaza Juriquilla', 20.6900000, -100.4500000, 16.00, '1', 'ENABLE', 70, '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "phone", "whatsapp", "business_hours", "state", "municipality", "colonia", "street", "num_exterior", "num_interior", "postal_code", "address_reference", "latitude", "longitude", "iva_rate", "support_pickup", "status", "sort_order", "del_flag") VALUES (910000000000006507, 'FoalPay Merida Altabrisa', 'FoalPay 梅里达阿尔塔布里萨店', 'FoalPay Merida Altabrisa', '+529991010108', '+529991010108', 'Lun-Sab 10:00-21:00; Dom 12:00-19:00', 'Yucatan', 'Merida', 'Altabrisa', 'Calle 7', '310', '', '97130', 'Zona Altabrisa', 21.0100000, -89.5900000, 16.00, '1', 'ENABLE', 80, '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "phone", "whatsapp", "business_hours", "state", "municipality", "colonia", "street", "num_exterior", "num_interior", "postal_code", "address_reference", "latitude", "longitude", "iva_rate", "support_pickup", "status", "sort_order", "del_flag") VALUES (910000000000006508, 'FoalPay Tijuana Rio', 'FoalPay 蒂华纳河区店', 'FoalPay Tijuana Rio', '+526641010109', '+526641010109', 'Lun-Sab 10:00-20:00; Dom 11:00-18:00', 'Baja California', 'Tijuana', 'Zona Rio', 'Paseo de los Heroes', '10550', '', '22010', 'Zona Rio', 32.5220000, -117.0200000, 16.00, '1', 'ENABLE', 90, '0');
INSERT INTO "mall_store" ("store_id", "name_es", "name_zh", "name_en", "phone", "whatsapp", "business_hours", "state", "municipality", "colonia", "street", "num_exterior", "num_interior", "postal_code", "address_reference", "latitude", "longitude", "iva_rate", "support_pickup", "status", "sort_order", "del_flag") VALUES (910000000000006509, 'FoalPay Cancun Puerto Cancun', 'FoalPay 坎昆坎昆港店', 'FoalPay Cancun Puerto Cancun', '+529981010110', '+529981010110', 'Lun-Dom 11:00-21:00', 'Quintana Roo', 'Benito Juarez', 'Puerto Cancun', 'Blvd. Kukulcan', '2.5', 'Km', '77500', 'Puerto Cancun Town Center', 21.1560000, -86.8040000, 16.00, '1', 'ENABLE', 100, '0');

-- Local demo staff for the Centro Historico showroom; change the password before any shared use.
INSERT INTO "store_employee" ("employee_id", "username", "password_hash", "employee_name", "status", "channel") VALUES (910000000000006700, 'mariana.centro', '$2a$10$5ug1ds2yI/OvT.MN.Lp2nu5xKDua5V1mU522sDSHKPsL6igM2RxvG', 'Mariana Lopez Vargas', 'ENABLE', 'INTERNAL');
INSERT INTO "store_employee_store" ("mapping_id", "employee_id", "store_id", "status", "permissions") VALUES (910000000000006800, 910000000000006700, 910000000000006500, 'ENABLE', 'store:*');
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
