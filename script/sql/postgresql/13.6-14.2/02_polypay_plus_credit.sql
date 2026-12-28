-- ============================================================
-- FolyPay-Plus full rebuild | dialect: postgres 13.6 / 14.2
-- Physical database: polypay_plus_credit
-- Logical module(s): ry-credit
-- DESTRUCTIVE / 破坏性初始化：会删除本脚本管理的全部对象及数据，然后从零重建。
-- 仅用于从零初始化；不可作为保留存量数据的升级脚本。执行前必须备份并连接正确目标库。
-- This rebuild script is intentionally destructive. It does not preserve existing data.
-- Compatible with PostgreSQL 13.6 and 14.2. 建议使用 psql -v ON_ERROR_STOP=1 执行。
-- ============================================================

-- 1. Reset managed objects
BEGIN;
DROP TABLE IF EXISTS "repay_schedule" CASCADE;
DROP TABLE IF EXISTS "repay_record" CASCADE;
DROP TABLE IF EXISTS "repay_apply" CASCADE;
DROP TABLE IF EXISTS "loan_contract" CASCADE;
DROP TABLE IF EXISTS "loan_apply" CASCADE;
DROP TABLE IF EXISTS "flow_node_log" CASCADE;
DROP TABLE IF EXISTS "customer_info" CASCADE;
DROP TABLE IF EXISTS "credit_risk_action" CASCADE;
DROP TABLE IF EXISTS "credit_product" CASCADE;
DROP TABLE IF EXISTS "credit_payment_recon_diff" CASCADE;
DROP TABLE IF EXISTS "credit_payment_recon_batch" CASCADE;
DROP TABLE IF EXISTS "credit_payment_recon_action" CASCADE;
DROP TABLE IF EXISTS "credit_payment_order" CASCADE;
DROP TABLE IF EXISTS "credit_payment_event" CASCADE;
DROP TABLE IF EXISTS "credit_payment_attempt" CASCADE;
DROP TABLE IF EXISTS "credit_outbox_event" CASCADE;
DROP TABLE IF EXISTS "credit_line_log" CASCADE;
DROP TABLE IF EXISTS "credit_line" CASCADE;
DROP TABLE IF EXISTS "credit_installment_supplement" CASCADE;
DROP TABLE IF EXISTS "credit_installment_intake" CASCADE;
DROP TABLE IF EXISTS "credit_installment_command" CASCADE;
DROP TABLE IF EXISTS "credit_identity_verification_result" CASCADE;
DROP TABLE IF EXISTS "credit_identity_verification" CASCADE;
DROP TABLE IF EXISTS "credit_identity_callback_event" CASCADE;
DROP TABLE IF EXISTS "credit_customer_verification" CASCADE;
DROP TABLE IF EXISTS "credit_customer_guarantor" CASCADE;
DROP TABLE IF EXISTS "credit_customer_finance" CASCADE;
DROP TABLE IF EXISTS "credit_customer_employment" CASCADE;
DROP TABLE IF EXISTS "credit_customer_document" CASCADE;
DROP TABLE IF EXISTS "credit_customer_device" CASCADE;
DROP TABLE IF EXISTS "credit_customer_contact" CASCADE;
DROP TABLE IF EXISTS "credit_customer_consent" CASCADE;
DROP TABLE IF EXISTS "credit_customer_buro" CASCADE;
DROP TABLE IF EXISTS "credit_customer_behavior_item" CASCADE;
DROP TABLE IF EXISTS "credit_customer_behavior" CASCADE;
DROP TABLE IF EXISTS "credit_customer_bank" CASCADE;
DROP TABLE IF EXISTS "credit_customer_address" CASCADE;
DROP TABLE IF EXISTS "credit_customer" CASCADE;
DROP TABLE IF EXISTS "credit_contract" CASCADE;
DROP TABLE IF EXISTS "credit_apply_payload" CASCADE;
DROP TABLE IF EXISTS "credit_approved_offer" CASCADE;
DROP TABLE IF EXISTS "credit_apply_version" CASCADE;
DROP TABLE IF EXISTS "credit_apply" CASCADE;
DROP TABLE IF EXISTS "credit_admin_review" CASCADE;
DROP TABLE IF EXISTS "credit_admin_command" CASCADE;
DROP TABLE IF EXISTS "credit_admin_collection_case" CASCADE;
DROP TABLE IF EXISTS "credit_admin_access_log" CASCADE;
DROP TABLE IF EXISTS "collection_record" CASCADE;
DROP TABLE IF EXISTS "biz_status_log" CASCADE;
DROP TABLE IF EXISTS "approve_log" CASCADE;
COMMIT;


--
-- risk control enhancement new tables
DROP TABLE IF EXISTS "credit_product_risk_config" CASCADE;
DROP TABLE IF EXISTS "credit_collection_case" CASCADE;
DROP TABLE IF EXISTS "credit_collection_assignment" CASCADE;
DROP TABLE IF EXISTS "credit_collection_promise" CASCADE;
DROP TABLE IF EXISTS "credit_behavior_event" CASCADE;
DROP TABLE IF EXISTS "credit_risk_step_up" CASCADE;

-- 2. Final tables and indexes
BEGIN;
CREATE TABLE "approve_log" (
  "log_id" bigint NOT NULL,
  "biz_type" varchar(32) DEFAULT '',
  "biz_id" bigint DEFAULT NULL,
  "biz_no" varchar(64) DEFAULT '',
  "node" varchar(64) DEFAULT '',
  "approver" varchar(64) DEFAULT '',
  "action" varchar(32) DEFAULT '',
  "opinion" varchar(500) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "risk_decision_id" bigint DEFAULT NULL,
  PRIMARY KEY ("log_id")
);
COMMENT ON TABLE "approve_log" IS '审批记录表';
COMMENT ON COLUMN "approve_log"."log_id" IS '记录ID';
COMMENT ON COLUMN "approve_log"."biz_type" IS '业务类型(CREDIT授信 LOAN用信 REPAY还款)';
COMMENT ON COLUMN "approve_log"."biz_id" IS '业务单据ID';
COMMENT ON COLUMN "approve_log"."biz_no" IS '业务单据号';
COMMENT ON COLUMN "approve_log"."node" IS '审批节点';
COMMENT ON COLUMN "approve_log"."approver" IS '审批人';
COMMENT ON COLUMN "approve_log"."action" IS '审批动作(APPROVE通过 REJECT拒绝 RETURN退回)';
COMMENT ON COLUMN "approve_log"."opinion" IS '审批意见';
COMMENT ON COLUMN "approve_log"."create_dept" IS '创建部门';
COMMENT ON COLUMN "approve_log"."create_by" IS '创建者';
COMMENT ON COLUMN "approve_log"."create_time" IS '创建时间';
COMMENT ON COLUMN "approve_log"."update_by" IS '更新者';
COMMENT ON COLUMN "approve_log"."update_time" IS '更新时间';
COMMENT ON COLUMN "approve_log"."remark" IS '备注';
COMMENT ON COLUMN "approve_log"."del_flag" IS '删除标志(0存在 1删除)';
COMMENT ON COLUMN "approve_log"."risk_decision_id" IS '关联风险决策ID';
CREATE INDEX "idx_approve_log_risk_decision" ON "approve_log" ("risk_decision_id");
CREATE INDEX "idx_approve_log_biz" ON "approve_log" ("biz_type", "biz_no");
CREATE UNIQUE INDEX "uk_approve_log_risk_action" ON "approve_log" ("biz_type", "biz_id", "node", "action", "risk_decision_id");
CREATE TABLE "biz_status_log" (
  "log_id" bigint NOT NULL,
  "biz_type" varchar(32) DEFAULT '',
  "biz_id" bigint DEFAULT NULL,
  "biz_no" varchar(64) DEFAULT '',
  "field" varchar(32) DEFAULT '',
  "from_status" varchar(32) DEFAULT '',
  "to_status" varchar(32) DEFAULT '',
  "from_process_status" varchar(32) DEFAULT NULL,
  "to_process_status" varchar(32) DEFAULT NULL,
  "from_biz_status" varchar(32) DEFAULT NULL,
  "to_biz_status" varchar(32) DEFAULT NULL,
  "action" varchar(64) DEFAULT '',
  "risk_decision_id" bigint DEFAULT NULL,
  "event_id" varchar(128) DEFAULT NULL,
  "occurred_time" timestamp,
  "change_reason" varchar(255) DEFAULT '',
  "operator" varchar(64) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("log_id")
);
COMMENT ON TABLE "biz_status_log" IS '单据状态变更记录表';
COMMENT ON COLUMN "biz_status_log"."log_id" IS '记录ID';
COMMENT ON COLUMN "biz_status_log"."biz_type" IS '业务类型(CREDIT授信 LOAN用信 REPAY还款等)';
COMMENT ON COLUMN "biz_status_log"."biz_id" IS '业务单据ID';
COMMENT ON COLUMN "biz_status_log"."biz_no" IS '业务单据号';
COMMENT ON COLUMN "biz_status_log"."field" IS '状态字段(process_status/biz_status)';
COMMENT ON COLUMN "biz_status_log"."from_status" IS '变更前状态';
COMMENT ON COLUMN "biz_status_log"."to_status" IS '变更后状态(兼容业务状态)';
COMMENT ON COLUMN "biz_status_log"."from_process_status" IS '变更前过程状态';
COMMENT ON COLUMN "biz_status_log"."to_process_status" IS '变更后过程状态';
COMMENT ON COLUMN "biz_status_log"."from_biz_status" IS '变更前业务状态';
COMMENT ON COLUMN "biz_status_log"."to_biz_status" IS '变更后业务状态';
COMMENT ON COLUMN "biz_status_log"."action" IS '业务动作';
COMMENT ON COLUMN "biz_status_log"."risk_decision_id" IS '关联风险决策号';
COMMENT ON COLUMN "biz_status_log"."event_id" IS '关联事件或回写编号';
COMMENT ON COLUMN "biz_status_log"."occurred_time" IS '业务事实发生时间';
COMMENT ON COLUMN "biz_status_log"."change_reason" IS '变更原因';
COMMENT ON COLUMN "biz_status_log"."operator" IS '操作人';
COMMENT ON COLUMN "biz_status_log"."create_dept" IS '创建部门';
COMMENT ON COLUMN "biz_status_log"."create_by" IS '创建者';
COMMENT ON COLUMN "biz_status_log"."create_time" IS '创建时间';
COMMENT ON COLUMN "biz_status_log"."update_by" IS '更新者';
COMMENT ON COLUMN "biz_status_log"."update_time" IS '更新时间';
COMMENT ON COLUMN "biz_status_log"."remark" IS '备注';
COMMENT ON COLUMN "biz_status_log"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_biz_status_log_biz" ON "biz_status_log" ("biz_type", "biz_no");
CREATE INDEX "idx_biz_status_log_biz_time" ON "biz_status_log" ("biz_type", "biz_no", "occurred_time");
CREATE TABLE "collection_record" (
  "record_id" bigint NOT NULL,
  "loan_contract_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "schedule_id" bigint DEFAULT NULL,
  "overdue_days" integer DEFAULT 0,
  "collection_type" varchar(32) DEFAULT '',
  "collector" varchar(64) DEFAULT '',
  "collection_result" varchar(32) DEFAULT '',
  "promise_date" timestamp,
  "content" varchar(500) DEFAULT '',
  "attachment_url" varchar(255) DEFAULT '',
  "next_follow_time" timestamp,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "risk_alert_id" bigint DEFAULT NULL,
  "risk_action_request_id" varchar(64) DEFAULT NULL,
  PRIMARY KEY ("record_id")
);
COMMENT ON TABLE "collection_record" IS '催收记录表';
COMMENT ON COLUMN "collection_record"."record_id" IS '催收记录ID';
COMMENT ON COLUMN "collection_record"."loan_contract_id" IS '关联用信合同ID(借据)';
COMMENT ON COLUMN "collection_record"."customer_id" IS '客户ID';
COMMENT ON COLUMN "collection_record"."schedule_id" IS '逾期还款计划ID';
COMMENT ON COLUMN "collection_record"."overdue_days" IS '逾期天数';
COMMENT ON COLUMN "collection_record"."collection_type" IS '催收方式(SMS短信 CALL电话 WHATSAPP EMAIL邮件 FIELD外访)';
COMMENT ON COLUMN "collection_record"."collector" IS '催收人/外包机构';
COMMENT ON COLUMN "collection_record"."collection_result" IS '催收结果(承诺还款/失联/拒还等)';
COMMENT ON COLUMN "collection_record"."promise_date" IS '承诺还款日';
COMMENT ON COLUMN "collection_record"."content" IS '催收内容';
COMMENT ON COLUMN "collection_record"."attachment_url" IS '附件(通话录音/聊天截图,OSS)';
COMMENT ON COLUMN "collection_record"."next_follow_time" IS '下次跟进时间';
COMMENT ON COLUMN "collection_record"."create_dept" IS '创建部门';
COMMENT ON COLUMN "collection_record"."create_by" IS '创建者';
COMMENT ON COLUMN "collection_record"."create_time" IS '创建时间';
COMMENT ON COLUMN "collection_record"."update_by" IS '更新者';
COMMENT ON COLUMN "collection_record"."update_time" IS '更新时间';
COMMENT ON COLUMN "collection_record"."remark" IS '备注';
COMMENT ON COLUMN "collection_record"."del_flag" IS '删除标志(0存在 1删除)';
COMMENT ON COLUMN "collection_record"."risk_alert_id" IS 'risk预警关联ID';
COMMENT ON COLUMN "collection_record"."risk_action_request_id" IS 'risk处置请求编号';
CREATE INDEX "idx_collection_record_customer" ON "collection_record" ("customer_id");
CREATE INDEX "idx_collection_record_loan" ON "collection_record" ("loan_contract_id");
CREATE UNIQUE INDEX "uk_collection_risk_action" ON "collection_record" ("risk_action_request_id");
CREATE INDEX "idx_collection_risk_alert" ON "collection_record" ("risk_alert_id");
CREATE INDEX "idx_collection_record_loan_time" ON "collection_record" ("loan_contract_id", "create_time");
CREATE TABLE "credit_admin_access_log" (
  "access_id" bigint NOT NULL,
  "actor_id" varchar(128) NOT NULL,
  "action_type" varchar(64) NOT NULL,
  "resource_type" varchar(64) NOT NULL,
  "resource_id" varchar(128) NOT NULL,
  "allowed_flag" char(1) NOT NULL,
  "reason" varchar(500),
  "request_id" varchar(128),
  "create_time" timestamp,
  PRIMARY KEY ("access_id")
);
COMMENT ON TABLE "credit_admin_access_log" IS '信贷管理敏感访问审计';
COMMENT ON COLUMN "credit_admin_access_log"."access_id" IS '访问审计ID';
COMMENT ON COLUMN "credit_admin_access_log"."actor_id" IS '访问者账号';
COMMENT ON COLUMN "credit_admin_access_log"."action_type" IS '动作(RAW_PAYLOAD/SENSITIVE_CUSTOMER/ATTACHMENT/RISK_EVIDENCE/OVERRIDE_DENIED)';
COMMENT ON COLUMN "credit_admin_access_log"."resource_type" IS '资源类型';
COMMENT ON COLUMN "credit_admin_access_log"."resource_id" IS '资源ID/业务号';
COMMENT ON COLUMN "credit_admin_access_log"."allowed_flag" IS '是否允许(Y/N)';
COMMENT ON COLUMN "credit_admin_access_log"."reason" IS '原因/结论';
COMMENT ON COLUMN "credit_admin_access_log"."request_id" IS '关联请求号';
COMMENT ON COLUMN "credit_admin_access_log"."create_time" IS '访问时间';
CREATE INDEX "idx_credit_admin_access_actor" ON "credit_admin_access_log" ("actor_id", "create_time");
CREATE INDEX "idx_credit_admin_access_resource" ON "credit_admin_access_log" ("resource_type", "resource_id", "create_time");
CREATE TABLE "credit_admin_collection_case" (
  "case_id" bigint NOT NULL,
  "loan_contract_id" bigint NOT NULL,
  "status" varchar(24) NOT NULL,
  "owner_id" varchar(128),
  "owner_name" varchar(128),
  "assigned_time" timestamp,
  "next_follow_time" timestamp,
  "version" integer NOT NULL DEFAULT 0,
  "create_time" timestamp,
  "update_time" timestamp,
  PRIMARY KEY ("case_id")
);
COMMENT ON TABLE "credit_admin_collection_case" IS '信贷催收领取案件';
COMMENT ON COLUMN "credit_admin_collection_case"."case_id" IS '催收案件ID';
COMMENT ON COLUMN "credit_admin_collection_case"."loan_contract_id" IS '借据ID';
COMMENT ON COLUMN "credit_admin_collection_case"."status" IS 'OPEN/ASSIGNED/CLOSED';
COMMENT ON COLUMN "credit_admin_collection_case"."owner_id" IS '当前负责人账号';
COMMENT ON COLUMN "credit_admin_collection_case"."owner_name" IS '当前负责人名称';
COMMENT ON COLUMN "credit_admin_collection_case"."assigned_time" IS '领取/分派时间';
COMMENT ON COLUMN "credit_admin_collection_case"."next_follow_time" IS '计划下次跟进时间';
COMMENT ON COLUMN "credit_admin_collection_case"."version" IS '乐观锁版本';
COMMENT ON COLUMN "credit_admin_collection_case"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_admin_collection_case"."update_time" IS '更新时间';
CREATE UNIQUE INDEX "uk_credit_collection_case_loan" ON "credit_admin_collection_case" ("loan_contract_id");
CREATE INDEX "idx_credit_collection_case_owner" ON "credit_admin_collection_case" ("status", "owner_id", "next_follow_time");
CREATE TABLE "credit_admin_command" (
  "command_id" bigint NOT NULL,
  "request_id" varchar(128) NOT NULL,
  "command_type" varchar(64) NOT NULL,
  "business_id" bigint,
  "actor_id" varchar(128) NOT NULL,
  "request_hash" varchar(64) NOT NULL,
  "status" varchar(24) NOT NULL,
  "result_json" text,
  "error_message" varchar(512),
  "create_time" timestamp,
  "update_time" timestamp,
  PRIMARY KEY ("command_id")
);
COMMENT ON TABLE "credit_admin_command" IS '信贷管理命令幂等回执';
COMMENT ON COLUMN "credit_admin_command"."command_id" IS '命令回执ID';
COMMENT ON COLUMN "credit_admin_command"."request_id" IS '客户端业务请求号(幂等键)';
COMMENT ON COLUMN "credit_admin_command"."command_type" IS '专用命令类型';
COMMENT ON COLUMN "credit_admin_command"."business_id" IS '业务主键';
COMMENT ON COLUMN "credit_admin_command"."actor_id" IS '申请人/操作者账号';
COMMENT ON COLUMN "credit_admin_command"."request_hash" IS '命令与参数SHA-256';
COMMENT ON COLUMN "credit_admin_command"."status" IS '执行结果状态';
COMMENT ON COLUMN "credit_admin_command"."result_json" IS '首次执行结果快照';
COMMENT ON COLUMN "credit_admin_command"."error_message" IS '失败原因(成功为空)';
COMMENT ON COLUMN "credit_admin_command"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_admin_command"."update_time" IS '更新时间';
CREATE UNIQUE INDEX "uk_credit_admin_command_request" ON "credit_admin_command" ("request_id");
CREATE INDEX "idx_credit_admin_command_business" ON "credit_admin_command" ("command_type", "business_id");
CREATE TABLE "credit_admin_review" (
  "review_id" bigint NOT NULL,
  "request_id" varchar(128) NOT NULL,
  "command_type" varchar(64) NOT NULL,
  "business_id" bigint NOT NULL,
  "payload_json" text NOT NULL,
  "expected_version" varchar(128),
  "reason" varchar(500) NOT NULL,
  "requested_by" varchar(128) NOT NULL,
  "requested_time" timestamp NOT NULL,
  "status" varchar(24) NOT NULL,
  "reviewed_by" varchar(128),
  "reviewed_time" timestamp,
  "review_note" varchar(500),
  "result_json" text,
  "result_message" varchar(512),
  PRIMARY KEY ("review_id")
);
COMMENT ON TABLE "credit_admin_review" IS '信贷高风险命令双人复核';
COMMENT ON COLUMN "credit_admin_review"."review_id" IS '复核申请ID';
COMMENT ON COLUMN "credit_admin_review"."request_id" IS '原业务请求号';
COMMENT ON COLUMN "credit_admin_review"."command_type" IS '被复核命令类型';
COMMENT ON COLUMN "credit_admin_review"."business_id" IS '业务主键';
COMMENT ON COLUMN "credit_admin_review"."payload_json" IS '待复核参数快照';
COMMENT ON COLUMN "credit_admin_review"."expected_version" IS '客户端读取版本';
COMMENT ON COLUMN "credit_admin_review"."reason" IS '申请原因';
COMMENT ON COLUMN "credit_admin_review"."requested_by" IS '申请人账号';
COMMENT ON COLUMN "credit_admin_review"."requested_time" IS '申请时间';
COMMENT ON COLUMN "credit_admin_review"."status" IS 'PENDING/APPROVED/REJECTED/EXECUTED/FAILED';
COMMENT ON COLUMN "credit_admin_review"."reviewed_by" IS '复核人账号';
COMMENT ON COLUMN "credit_admin_review"."reviewed_time" IS '复核时间';
COMMENT ON COLUMN "credit_admin_review"."review_note" IS '复核意见';
COMMENT ON COLUMN "credit_admin_review"."result_json" IS '批准执行结果快照';
COMMENT ON COLUMN "credit_admin_review"."result_message" IS '执行结果摘要';
CREATE UNIQUE INDEX "uk_credit_admin_review_request" ON "credit_admin_review" ("request_id");
CREATE INDEX "idx_credit_admin_review_business" ON "credit_admin_review" ("command_type", "business_id");
CREATE INDEX "idx_credit_admin_review_pending" ON "credit_admin_review" ("status", "requested_time");
CREATE TABLE "credit_apply" (
  "apply_id" bigint NOT NULL,
  "apply_no" varchar(64) DEFAULT '',
  "customer_id" bigint NOT NULL,
  "mall_user_id" bigint DEFAULT NULL,
  "versioned_business_key" varchar(64) DEFAULT NULL,
  "product_id" bigint NOT NULL,
  "apply_amount" numeric(18,2) DEFAULT 0.00,
  "currency" char(3) DEFAULT 'MXN',
  "apply_term" integer DEFAULT 0,
  "purpose" varchar(255) DEFAULT '',
  "apply_channel" varchar(32) DEFAULT '',
  "apply_ip" varchar(128) DEFAULT '',
  "device_id" varchar(128) DEFAULT '',
  "buro_score" integer DEFAULT NULL,
  "risk_score" integer DEFAULT NULL,
  "risk_result" varchar(32) DEFAULT '',
  "approve_amount" numeric(18,2) DEFAULT NULL,
  "approve_term" integer DEFAULT NULL,
  "approver" varchar(64) DEFAULT '',
  "approve_time" timestamp,
  "approve_opinion" varchar(500) DEFAULT '',
  "expire_date" timestamp,
  "partner_req_no" varchar(64) DEFAULT '',
  "process_status" varchar(32) DEFAULT 'PENDING',
  "biz_status" varchar(32) DEFAULT 'APPLYING',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "down_payment" numeric(18,2) DEFAULT 0.00,
  "goods_id" bigint DEFAULT NULL,
  "goods_name" varchar(255) DEFAULT '',
  "mall_order_no" varchar(32) DEFAULT '',
  "cancel_request_id" varchar(64) DEFAULT NULL,
  "cancel_time" timestamp(3) DEFAULT NULL,
  "cancel_reason" varchar(500) DEFAULT NULL,
  "risk_decision_id" bigint DEFAULT NULL,
  "risk_process_status" varchar(32) DEFAULT NULL,
  "risk_final_flag" char(1) DEFAULT 'N',
  "risk_reason_summary" varchar(1000) DEFAULT NULL,
  "risk_suggest_amount" numeric(18,2) DEFAULT NULL,
  "risk_suggest_term" integer DEFAULT NULL,
  "risk_suggest_rate" numeric(10,6) DEFAULT NULL,
  "approve_rate" numeric(10,6) DEFAULT NULL,
  PRIMARY KEY ("apply_id")
);
COMMENT ON TABLE "credit_apply" IS '授信申请表';
COMMENT ON COLUMN "credit_apply"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_apply"."apply_no" IS '授信申请编号';
COMMENT ON COLUMN "credit_apply"."customer_id" IS '客户ID';
COMMENT ON COLUMN "credit_apply"."product_id" IS '产品ID';
COMMENT ON COLUMN "credit_apply"."apply_amount" IS '申请额度';
COMMENT ON COLUMN "credit_apply"."currency" IS '币种';
COMMENT ON COLUMN "credit_apply"."apply_term" IS '申请期限(期数)';
COMMENT ON COLUMN "credit_apply"."purpose" IS '贷款用途';
COMMENT ON COLUMN "credit_apply"."apply_channel" IS '进件渠道';
COMMENT ON COLUMN "credit_apply"."apply_ip" IS '申请IP';
COMMENT ON COLUMN "credit_apply"."device_id" IS '设备指纹';
COMMENT ON COLUMN "credit_apply"."buro_score" IS '授信时征信评分';
COMMENT ON COLUMN "credit_apply"."risk_score" IS '风控评分';
COMMENT ON COLUMN "credit_apply"."risk_result" IS '风控结果';
COMMENT ON COLUMN "credit_apply"."approve_amount" IS '核准额度';
COMMENT ON COLUMN "credit_apply"."approve_term" IS '核准期限';
COMMENT ON COLUMN "credit_apply"."approver" IS '审批人';
COMMENT ON COLUMN "credit_apply"."approve_time" IS '审批时间';
COMMENT ON COLUMN "credit_apply"."approve_opinion" IS '审批意见';
COMMENT ON COLUMN "credit_apply"."expire_date" IS '授信到期日';
COMMENT ON COLUMN "credit_apply"."partner_req_no" IS '合作方请求流水号';
COMMENT ON COLUMN "credit_apply"."process_status" IS '流程状态(PENDING待审批 PROCESSING审批中 SUCCESS成功 FAIL失败 CANCELED撤销)';
COMMENT ON COLUMN "credit_apply"."biz_status" IS '业务状态(APPLYING申请中 REJECTED已拒绝 EFFECTIVE已生效 EXPIRED已到期 INVALID已失效)';
COMMENT ON COLUMN "credit_apply"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_apply"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_apply"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_apply"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_apply"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_apply"."remark" IS '备注';
COMMENT ON COLUMN "credit_apply"."del_flag" IS '删除标志(0存在 1删除)';
COMMENT ON COLUMN "credit_apply"."down_payment" IS '首付金额(分期场景)';
COMMENT ON COLUMN "credit_apply"."goods_id" IS '关联商品ID(分期场景)';
COMMENT ON COLUMN "credit_apply"."goods_name" IS '关联商品名称快照(分期场景)';
COMMENT ON COLUMN "credit_apply"."mall_order_no" IS '商城订单编号(分期场景)';
COMMENT ON COLUMN "credit_apply"."cancel_request_id" IS '取消请求编号(商城订单取消重试保持不变)';
COMMENT ON COLUMN "credit_apply"."cancel_time" IS '授信取消时间';
COMMENT ON COLUMN "credit_apply"."cancel_reason" IS '授信取消原因';
COMMENT ON COLUMN "credit_apply"."risk_decision_id" IS '风险决策ID';
COMMENT ON COLUMN "credit_apply"."risk_process_status" IS '风险处理状态';
COMMENT ON COLUMN "credit_apply"."risk_final_flag" IS '风险最终结论标记(Y/N)';
COMMENT ON COLUMN "credit_apply"."risk_reason_summary" IS '必要风险原因摘要';
COMMENT ON COLUMN "credit_apply"."risk_suggest_amount" IS '风险建议额度';
COMMENT ON COLUMN "credit_apply"."risk_suggest_term" IS '风险建议期限(期数)';
COMMENT ON COLUMN "credit_apply"."risk_suggest_rate" IS '风险建议年利率';
COMMENT ON COLUMN "credit_apply"."approve_rate" IS '最终批准年利率';
CREATE INDEX "idx_credit_apply_customer" ON "credit_apply" ("customer_id");
CREATE INDEX "idx_credit_apply_mall_order" ON "credit_apply" ("mall_order_no");
CREATE INDEX "idx_credit_apply_partner_req" ON "credit_apply" ("partner_req_no");
CREATE INDEX "idx_credit_apply_product" ON "credit_apply" ("product_id");
CREATE INDEX "idx_credit_apply_risk_decision" ON "credit_apply" ("risk_decision_id");
CREATE INDEX "idx_credit_apply_risk_recovery" ON "credit_apply" ("biz_status", "process_status", "apply_no");
CREATE UNIQUE INDEX "uk_credit_apply_version_key" ON "credit_apply" ("versioned_business_key");
COMMENT ON COLUMN "credit_apply"."mall_user_id" IS '商城登录客户账户ID(仅新版本化流程写入)';
COMMENT ON COLUMN "credit_apply"."versioned_business_key" IS '版本化申请的商城订单稳定键(仅新流程写入)';
CREATE TABLE "credit_apply_version" (
  "version_id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "version_no" integer NOT NULL,
  "status" varchar(32) NOT NULL,
  "request_id" varchar(128) NOT NULL,
  "request_hash" char(64) NOT NULL,
  "payload_data" text NOT NULL,
  "payload_hash" char(64) NOT NULL,
  "frozen_request_id" varchar(128) DEFAULT NULL,
  "frozen_request_hash" char(64) DEFAULT NULL,
  "frozen_at" timestamp,
  "risk_request_id" varchar(128) DEFAULT NULL,
  "risk_decision_id" bigint DEFAULT NULL,
  "risk_process_status" varchar(32) DEFAULT NULL,
  "risk_result" varchar(32) DEFAULT NULL,
  "risk_final_flag" char(1) DEFAULT 'N',
  "risk_reason_summary" varchar(1000) DEFAULT NULL,
  "risk_suggest_amount" numeric(18,2) DEFAULT NULL,
  "risk_suggest_term" integer DEFAULT NULL,
  "risk_suggest_rate" numeric(10,6) DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  PRIMARY KEY ("version_id")
);
CREATE UNIQUE INDEX "uk_credit_apply_version_request" ON "credit_apply_version" ("request_id");
CREATE UNIQUE INDEX "uk_credit_apply_version_no" ON "credit_apply_version" ("apply_id", "version_no");
CREATE UNIQUE INDEX "uk_credit_apply_version_frozen" ON "credit_apply_version" ("frozen_request_id");
CREATE UNIQUE INDEX "uk_credit_apply_version_risk" ON "credit_apply_version" ("risk_request_id");
CREATE INDEX "idx_credit_apply_version_apply" ON "credit_apply_version" ("apply_id", "version_no");
COMMENT ON TABLE "credit_apply_version" IS '授信申请可编辑草稿、冻结正式版本及版本专属决定';
CREATE TABLE "credit_approved_offer" (
  "offer_id" bigint NOT NULL,
  "offer_no" varchar(64) NOT NULL,
  "apply_id" bigint NOT NULL,
  "version_id" bigint NOT NULL,
  "version_no" integer NOT NULL,
  "offer_version" integer NOT NULL,
  "customer_id" bigint NOT NULL,
  "product_id" bigint NOT NULL,
  "mall_order_no" varchar(64) NOT NULL,
  "approved_amount" numeric(18,2) NOT NULL,
  "term" integer NOT NULL,
  "interest_rate" numeric(10,6) NOT NULL,
  "fee_amount" numeric(18,2) DEFAULT 0,
  "tax_amount" numeric(18,2) DEFAULT 0,
  "total_amount" numeric(18,2) NOT NULL,
  "currency" varchar(8) NOT NULL,
  "repayment_preview_json" text,
  "status" varchar(24) NOT NULL,
  "valid_until" timestamp NOT NULL,
  "valid_until_zone" varchar(64) DEFAULT NULL,
  "sign_valid_until" timestamp(3) DEFAULT NULL,
  "accepted_request_id" varchar(128) DEFAULT NULL,
  "accepted_at" timestamp,
  "signed_request_id" varchar(128) DEFAULT NULL,
  "signed_at" timestamp,
  "contract_id" bigint NOT NULL,
  "contract_version" integer NOT NULL,
  "replaced_at" timestamp,
  "risk_grade" varchar(32) DEFAULT '',
  "disposition_code" varchar(64) DEFAULT '',
  "risk_decision_id" bigint DEFAULT null,
  "risk_suggest_amount" numeric(18,2) DEFAULT null,
  "risk_suggest_term" integer DEFAULT null,
  "risk_suggest_rate" numeric(10,6) DEFAULT null,
  "customer_message_key" varchar(128) DEFAULT '',
  "risk_config_id" bigint DEFAULT null,
  "risk_config_version" integer DEFAULT null,
  "cat_rate" numeric(10,6) DEFAULT null,
  "cat_calc_version" varchar(32) DEFAULT '',
  "earliest_disburse_time" timestamp(3) DEFAULT null,
  "trial_flag" char(1) DEFAULT 'N',
  "down_payment_amount" numeric(18,2) DEFAULT null,
  "down_payment_rate" numeric(10,6) DEFAULT null,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  PRIMARY KEY ("offer_id")
);
CREATE UNIQUE INDEX "uk_credit_approved_offer_no" ON "credit_approved_offer" ("offer_no");
CREATE UNIQUE INDEX "uk_credit_approved_offer_version" ON "credit_approved_offer" ("apply_id", "offer_version");
CREATE INDEX "idx_credit_approved_offer_status" ON "credit_approved_offer" ("apply_id", "status", "valid_until");
CREATE INDEX "idx_credit_approved_offer_contract" ON "credit_approved_offer" ("contract_id");
COMMENT ON TABLE "credit_approved_offer" IS '版本化核准方案、客户确认、签署及合同额度激活依据';
CREATE TABLE "credit_apply_payload" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "seq_no" varchar(64) DEFAULT '',
  "partner_req_no" varchar(64) DEFAULT '',
  "payload" text,
  "receive_time" timestamp,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_apply_payload" IS '进件原始报文快照表';
COMMENT ON COLUMN "credit_apply_payload"."id" IS '主键';
COMMENT ON COLUMN "credit_apply_payload"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_apply_payload"."customer_id" IS '自然人客户ID';
COMMENT ON COLUMN "credit_apply_payload"."seq_no" IS '请求流水号(幂等键)';
COMMENT ON COLUMN "credit_apply_payload"."partner_req_no" IS '合作方请求流水号';
COMMENT ON COLUMN "credit_apply_payload"."payload" IS '原始进件报文JSON';
COMMENT ON COLUMN "credit_apply_payload"."receive_time" IS '接收时间';
COMMENT ON COLUMN "credit_apply_payload"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_apply_payload"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_apply_payload"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_apply_payload"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_apply_payload"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_apply_payload"."remark" IS '备注';
COMMENT ON COLUMN "credit_apply_payload"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_apply_payload_apply" ON "credit_apply_payload" ("apply_id");
CREATE UNIQUE INDEX "uk_credit_apply_payload_seq" ON "credit_apply_payload" ("seq_no");
CREATE TABLE "credit_contract" (
  "contract_id" bigint NOT NULL,
  "contract_no" varchar(64) DEFAULT '',
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "product_id" bigint NOT NULL,
  "contract_amount" numeric(18,2) DEFAULT 0.00,
  "currency" char(3) DEFAULT 'MXN',
  "interest_rate" numeric(10,6) DEFAULT 0.000000,
  "cat_rate" numeric(10,6) DEFAULT 0.000000,
  "sign_date" timestamp,
  "effective_date" timestamp,
  "expire_date" timestamp,
  "file_url" varchar(255) DEFAULT '',
  "partner_req_no" varchar(64) DEFAULT '',
  "process_status" varchar(32) DEFAULT 'SIGNED',
  "biz_status" varchar(32) DEFAULT 'EFFECTIVE',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("contract_id")
);
COMMENT ON TABLE "credit_contract" IS '授信合同表';
COMMENT ON COLUMN "credit_contract"."contract_id" IS '授信合同ID(credit_contract_id)';
COMMENT ON COLUMN "credit_contract"."contract_no" IS '授信合同编号';
COMMENT ON COLUMN "credit_contract"."apply_id" IS '关联授信申请ID';
COMMENT ON COLUMN "credit_contract"."customer_id" IS '客户ID';
COMMENT ON COLUMN "credit_contract"."product_id" IS '产品ID';
COMMENT ON COLUMN "credit_contract"."contract_amount" IS '合同额度';
COMMENT ON COLUMN "credit_contract"."currency" IS '币种';
COMMENT ON COLUMN "credit_contract"."interest_rate" IS '执行年利率';
COMMENT ON COLUMN "credit_contract"."cat_rate" IS 'CAT总年化成本';
COMMENT ON COLUMN "credit_contract"."sign_date" IS '签订日期';
COMMENT ON COLUMN "credit_contract"."effective_date" IS '生效日期';
COMMENT ON COLUMN "credit_contract"."expire_date" IS '到期日期';
COMMENT ON COLUMN "credit_contract"."file_url" IS '西班牙语合同文件(OSS)';
COMMENT ON COLUMN "credit_contract"."partner_req_no" IS '合作方请求流水号';
COMMENT ON COLUMN "credit_contract"."process_status" IS '签约流程状态(SIGNING签约中 SIGNED签约成功 SIGN_FAIL签约失败)';
COMMENT ON COLUMN "credit_contract"."biz_status" IS '合同状态(EFFECTIVE生效 EXPIRED到期 TERMINATED终止 INVALID失效)';
COMMENT ON COLUMN "credit_contract"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_contract"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_contract"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_contract"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_contract"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_contract"."remark" IS '备注';
COMMENT ON COLUMN "credit_contract"."del_flag" IS '删除标志(0存在 1删除)';
CREATE UNIQUE INDEX "uk_credit_contract_apply" ON "credit_contract" ("apply_id");
CREATE INDEX "idx_credit_contract_customer" ON "credit_contract" ("customer_id");
CREATE TABLE "credit_customer" (
  "customer_id" bigint NOT NULL,
  "customer_no" varchar(64) DEFAULT '',
  "user_id" bigint DEFAULT NULL,
  "customer_name" varchar(128) DEFAULT '',
  "curp" varchar(18) DEFAULT '',
  "rfc" varchar(13) DEFAULT '',
  "ine" varchar(20) DEFAULT '',
  "gender" char(1) DEFAULT '2',
  "birthday" timestamp,
  "mobile" varchar(20) DEFAULT '',
  "email" varchar(64) DEFAULT '',
  "state" varchar(64) DEFAULT '',
  "municipality" varchar(64) DEFAULT '',
  "colonia" varchar(64) DEFAULT '',
  "postal_code" varchar(10) DEFAULT '',
  "street" varchar(128) DEFAULT '',
  "clabe" varchar(18) DEFAULT '',
  "bank_code" varchar(8) DEFAULT '',
  "bank_name" varchar(64) DEFAULT '',
  "occupation" varchar(64) DEFAULT '',
  "monthly_income" numeric(18,2) DEFAULT 0.00,
  "buro_score" integer DEFAULT NULL,
  "kyc_level" varchar(16) DEFAULT '',
  "ine_front_url" varchar(255) DEFAULT '',
  "ine_back_url" varchar(255) DEFAULT '',
  "selfie_url" varchar(255) DEFAULT '',
  "device_id" varchar(128) DEFAULT '',
  "register_ip" varchar(128) DEFAULT '',
  "register_channel" varchar(32) DEFAULT '',
  "lang" varchar(8) DEFAULT 'es',
  "process_status" varchar(32) DEFAULT 'PENDING',
  "biz_status" varchar(32) DEFAULT 'POTENTIAL',
  "partner_req_no" varchar(64) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "id" bigint NOT NULL,
  "apply_id" bigint DEFAULT NULL,
  "kyc_completed_time" timestamp(6),
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer" IS '信贷客户信息表';
COMMENT ON COLUMN "credit_customer"."customer_id" IS '客户ID';
COMMENT ON COLUMN "credit_customer"."customer_no" IS '客户编号';
COMMENT ON COLUMN "credit_customer"."user_id" IS '关联平台用户ID(sys_user)';
COMMENT ON COLUMN "credit_customer"."customer_name" IS '姓名(脱敏)';
COMMENT ON COLUMN "credit_customer"."curp" IS 'CURP人口登记唯一码(墨西哥主证件)';
COMMENT ON COLUMN "credit_customer"."rfc" IS 'RFC税号';
COMMENT ON COLUMN "credit_customer"."ine" IS 'INE选举身份证号';
COMMENT ON COLUMN "credit_customer"."gender" IS '性别(0男 1女 2未知)';
COMMENT ON COLUMN "credit_customer"."birthday" IS '出生日期';
COMMENT ON COLUMN "credit_customer"."mobile" IS '手机号(含+52国家码)';
COMMENT ON COLUMN "credit_customer"."email" IS '邮箱';
COMMENT ON COLUMN "credit_customer"."state" IS '州(墨西哥地址)';
COMMENT ON COLUMN "credit_customer"."municipality" IS '市(墨西哥地址)';
COMMENT ON COLUMN "credit_customer"."colonia" IS '社区(墨西哥地址)';
COMMENT ON COLUMN "credit_customer"."postal_code" IS '邮编CP';
COMMENT ON COLUMN "credit_customer"."street" IS '街道门牌';
COMMENT ON COLUMN "credit_customer"."clabe" IS 'CLABE银行标准账号(放款/扣款,18位)';
COMMENT ON COLUMN "credit_customer"."bank_code" IS '银行代码';
COMMENT ON COLUMN "credit_customer"."bank_name" IS '银行名称';
COMMENT ON COLUMN "credit_customer"."occupation" IS '职业';
COMMENT ON COLUMN "credit_customer"."monthly_income" IS '月收入(还款能力)';
COMMENT ON COLUMN "credit_customer"."buro_score" IS 'Buro de Credito征信评分(模拟)';
COMMENT ON COLUMN "credit_customer"."kyc_level" IS 'KYC等级';
COMMENT ON COLUMN "credit_customer"."ine_front_url" IS 'INE证件正面照(OSS)';
COMMENT ON COLUMN "credit_customer"."ine_back_url" IS 'INE证件背面照(OSS)';
COMMENT ON COLUMN "credit_customer"."selfie_url" IS '活体自拍照(OSS)';
COMMENT ON COLUMN "credit_customer"."device_id" IS '设备指纹(反欺诈)';
COMMENT ON COLUMN "credit_customer"."register_ip" IS '注册IP';
COMMENT ON COLUMN "credit_customer"."register_channel" IS '进件渠道(App/Web/API)';
COMMENT ON COLUMN "credit_customer"."lang" IS '语言偏好(es西语 en英语)';
COMMENT ON COLUMN "credit_customer"."process_status" IS 'KYC流程状态(PENDING待认证 PROCESSING认证中 SUCCESS成功 FAIL失败)';
COMMENT ON COLUMN "credit_customer"."biz_status" IS '客户状态(POTENTIAL潜在 NORMAL正常 FROZEN冻结 BLACKLIST黑名单 CANCELED注销)';
COMMENT ON COLUMN "credit_customer"."partner_req_no" IS '合作方请求流水号(进件)';
COMMENT ON COLUMN "credit_customer"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer"."del_flag" IS '删除标志(0存在 1删除)';
COMMENT ON COLUMN "credit_customer"."id" IS '业务档案头主键';
COMMENT ON COLUMN "credit_customer"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer"."kyc_completed_time" IS '当前申请全部必需身份验证通过的完成时间';
CREATE INDEX "idx_credit_customer_apply" ON "credit_customer" ("apply_id");
CREATE INDEX "idx_credit_customer_curp" ON "credit_customer" ("curp");
CREATE INDEX "idx_credit_customer_customer" ON "credit_customer" ("customer_id");
CREATE INDEX "idx_credit_customer_no" ON "credit_customer" ("customer_no");
CREATE INDEX "idx_credit_customer_mobile" ON "credit_customer" ("mobile");
CREATE INDEX "idx_credit_customer_user_id" ON "credit_customer" ("user_id");
CREATE INDEX "idx_credit_customer_master_apply" ON "credit_customer" ("customer_id", "apply_id");
CREATE TABLE "credit_customer_address" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "address_type" varchar(16) DEFAULT '',
  "state" varchar(64) DEFAULT '',
  "municipality" varchar(64) DEFAULT '',
  "colonia" varchar(64) DEFAULT '',
  "street" varchar(128) DEFAULT '',
  "num_exterior" varchar(16) DEFAULT '',
  "num_interior" varchar(16) DEFAULT '',
  "postal_code" varchar(10) DEFAULT '',
  "reference" varchar(255) DEFAULT '',
  "years_at_address" integer DEFAULT 0,
  "residence_type" varchar(16) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_address" IS '进件地址信息表';
COMMENT ON COLUMN "credit_customer_address"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_address"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_address"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_address"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_address"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_address"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_address"."address_type" IS '地址类型(HOME住址 WORK工作地址)';
COMMENT ON COLUMN "credit_customer_address"."state" IS '州';
COMMENT ON COLUMN "credit_customer_address"."municipality" IS '市/区';
COMMENT ON COLUMN "credit_customer_address"."colonia" IS '社区';
COMMENT ON COLUMN "credit_customer_address"."street" IS '街道';
COMMENT ON COLUMN "credit_customer_address"."num_exterior" IS '门牌号(外)';
COMMENT ON COLUMN "credit_customer_address"."num_interior" IS '门牌号(内)';
COMMENT ON COLUMN "credit_customer_address"."postal_code" IS '邮编CP';
COMMENT ON COLUMN "credit_customer_address"."reference" IS '参考地标';
COMMENT ON COLUMN "credit_customer_address"."years_at_address" IS '居住年限';
COMMENT ON COLUMN "credit_customer_address"."residence_type" IS '房屋性质(propia/rentada/familiar)';
COMMENT ON COLUMN "credit_customer_address"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_address"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_address"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_address"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_address"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_address"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_address"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_addr_apply" ON "credit_customer_address" ("apply_id");
CREATE INDEX "idx_credit_addr_customer" ON "credit_customer_address" ("customer_id");
CREATE TABLE "credit_customer_bank" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "clabe" varchar(18) DEFAULT '',
  "bank_code" varchar(8) DEFAULT '',
  "bank_name" varchar(64) DEFAULT '',
  "account_type" varchar(16) DEFAULT '',
  "debit_card_no" varchar(20) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_bank" IS '进件银行账户表';
COMMENT ON COLUMN "credit_customer_bank"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_bank"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_bank"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_bank"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_bank"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_bank"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_bank"."clabe" IS 'CLABE银行标准账号(18位,加密)';
COMMENT ON COLUMN "credit_customer_bank"."bank_code" IS '银行代码';
COMMENT ON COLUMN "credit_customer_bank"."bank_name" IS '银行名称';
COMMENT ON COLUMN "credit_customer_bank"."account_type" IS '账户类型(debito/nomina)';
COMMENT ON COLUMN "credit_customer_bank"."debit_card_no" IS '借记卡号(加密)';
COMMENT ON COLUMN "credit_customer_bank"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_bank"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_bank"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_bank"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_bank"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_bank"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_bank"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_bank_apply" ON "credit_customer_bank" ("apply_id");
CREATE INDEX "idx_credit_bank_customer" ON "credit_customer_bank" ("customer_id");
CREATE TABLE "credit_customer_behavior" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "behavior_type" varchar(32) DEFAULT '',
  "record_count" integer DEFAULT 0,
  "file_url" varchar(255) DEFAULT '',
  "file_key" varchar(255) DEFAULT '',
  "file_hash" varchar(64) DEFAULT '',
  "file_size" bigint DEFAULT 0,
  "consent_id" bigint NOT NULL,
  "source" varchar(32) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_behavior" IS '进件行为数据摘要表';
COMMENT ON COLUMN "credit_customer_behavior"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_behavior"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_behavior"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_behavior"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_behavior"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_behavior"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_behavior"."behavior_type" IS '数据类型(CONTACT_BOOK INSTALLED_APPS LOCATION_HISTORY CALL_LOG)';
COMMENT ON COLUMN "credit_customer_behavior"."record_count" IS '条数';
COMMENT ON COLUMN "credit_customer_behavior"."file_url" IS '加密文件地址(OSS)';
COMMENT ON COLUMN "credit_customer_behavior"."file_key" IS '加密文件存储键(OSS对象键,删除文件时使用)';
COMMENT ON COLUMN "credit_customer_behavior"."file_hash" IS '文件哈希(SHA-256)';
COMMENT ON COLUMN "credit_customer_behavior"."file_size" IS '加密文件大小(字节)';
COMMENT ON COLUMN "credit_customer_behavior"."consent_id" IS '授权记录ID';
COMMENT ON COLUMN "credit_customer_behavior"."source" IS '来源';
COMMENT ON COLUMN "credit_customer_behavior"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_behavior"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_behavior"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_behavior"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_behavior"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_behavior"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_behavior"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_behavior_apply" ON "credit_customer_behavior" ("apply_id");
CREATE INDEX "idx_credit_behavior_consent" ON "credit_customer_behavior" ("consent_id");
CREATE INDEX "idx_credit_behavior_customer" ON "credit_customer_behavior" ("customer_id");
CREATE TABLE "credit_customer_behavior_item" (
  "id" bigint NOT NULL,
  "behavior_id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "hash_type" varchar(32) DEFAULT '',
  "hash_value" varchar(64) DEFAULT '',
  "key_version" varchar(16) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_behavior_item" IS '进件行为数据哈希索引表';
COMMENT ON COLUMN "credit_customer_behavior_item"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_behavior_item"."behavior_id" IS '行为数据摘要ID';
COMMENT ON COLUMN "credit_customer_behavior_item"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_behavior_item"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_behavior_item"."hash_type" IS '哈希对象类型(PHONE PACKAGE LOCATION_GRID)';
COMMENT ON COLUMN "credit_customer_behavior_item"."hash_value" IS '哈希值(HMAC-SHA256,十六进制)';
COMMENT ON COLUMN "credit_customer_behavior_item"."key_version" IS '计算哈希所用密钥的版本';
COMMENT ON COLUMN "credit_customer_behavior_item"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_behavior_item"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_behavior_item"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_behavior_item"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_behavior_item"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_behavior_item"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_behavior_item"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_behavior_item_behavior" ON "credit_customer_behavior_item" ("behavior_id");
CREATE INDEX "idx_credit_behavior_item_hash" ON "credit_customer_behavior_item" ("hash_type", "hash_value");
CREATE TABLE "credit_customer_buro" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "buro_score" integer DEFAULT NULL,
  "mop" varchar(16) DEFAULT '',
  "query_count" integer DEFAULT 0,
  "report_no" varchar(64) DEFAULT '',
  "report_url" varchar(255) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_buro" IS '进件征信信息表';
COMMENT ON COLUMN "credit_customer_buro"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_buro"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_buro"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_buro"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_buro"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_buro"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_buro"."buro_score" IS 'Buro de Credito征信评分';
COMMENT ON COLUMN "credit_customer_buro"."mop" IS 'MOP逾期状态(Manner of Payment)';
COMMENT ON COLUMN "credit_customer_buro"."query_count" IS '查询次数';
COMMENT ON COLUMN "credit_customer_buro"."report_no" IS '报告编号';
COMMENT ON COLUMN "credit_customer_buro"."report_url" IS '报告原文URL';
COMMENT ON COLUMN "credit_customer_buro"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_buro"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_buro"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_buro"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_buro"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_buro"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_buro"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_buro_apply" ON "credit_customer_buro" ("apply_id");
CREATE INDEX "idx_credit_buro_customer" ON "credit_customer_buro" ("customer_id");
CREATE TABLE "credit_customer_consent" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "consent_type" varchar(32) DEFAULT '',
  "notice_version" varchar(32) DEFAULT '',
  "consent_method" varchar(16) DEFAULT '',
  "evidence" text,
  "consent_time" timestamp,
  "revoked_time" timestamp,
  "ip" varchar(128) DEFAULT '',
  "device_id" varchar(128) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_consent" IS '进件授权记录表';
COMMENT ON COLUMN "credit_customer_consent"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_consent"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_consent"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_consent"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_consent"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_consent"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_consent"."consent_type" IS '授权类型';
COMMENT ON COLUMN "credit_customer_consent"."notice_version" IS '告知版本';
COMMENT ON COLUMN "credit_customer_consent"."consent_method" IS '授权方式(TACIT默示 EXPRESS明示 EXPRESS_WRITTEN明示书面)';
COMMENT ON COLUMN "credit_customer_consent"."evidence" IS '授权证据(签名/验证码编号等)';
COMMENT ON COLUMN "credit_customer_consent"."consent_time" IS '授权时间';
COMMENT ON COLUMN "credit_customer_consent"."revoked_time" IS '撤回时间';
COMMENT ON COLUMN "credit_customer_consent"."ip" IS '授权时IP';
COMMENT ON COLUMN "credit_customer_consent"."device_id" IS '授权时设备';
COMMENT ON COLUMN "credit_customer_consent"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_consent"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_consent"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_consent"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_consent"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_consent"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_consent"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_consent_apply" ON "credit_customer_consent" ("apply_id");
CREATE INDEX "idx_credit_consent_customer" ON "credit_customer_consent" ("customer_id");
CREATE TABLE "credit_customer_contact" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "contact_role" varchar(32) DEFAULT '',
  "first_name" varchar(64) DEFAULT '',
  "paternal_surname" varchar(64) DEFAULT '',
  "maternal_surname" varchar(64) DEFAULT '',
  "relationship" varchar(32) DEFAULT '',
  "mobile" varchar(20) DEFAULT '',
  "alternate_phone" varchar(20) DEFAULT '',
  "years_known" integer DEFAULT NULL,
  "informed_flag" char(1) DEFAULT '0',
  "existing_customer_flag" char(1) DEFAULT '0',
  "marital_regime" varchar(32) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_contact" IS '进件联系人表';
COMMENT ON COLUMN "credit_customer_contact"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_contact"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_contact"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_contact"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_contact"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_contact"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_contact"."contact_role" IS '类别(PERSONAL_REFERENCE推荐人 SPOUSE配偶)';
COMMENT ON COLUMN "credit_customer_contact"."first_name" IS '名';
COMMENT ON COLUMN "credit_customer_contact"."paternal_surname" IS '父姓';
COMMENT ON COLUMN "credit_customer_contact"."maternal_surname" IS '母姓';
COMMENT ON COLUMN "credit_customer_contact"."relationship" IS '与客户的关系';
COMMENT ON COLUMN "credit_customer_contact"."mobile" IS '手机号(加密)';
COMMENT ON COLUMN "credit_customer_contact"."alternate_phone" IS '备用电话(加密)';
COMMENT ON COLUMN "credit_customer_contact"."years_known" IS '认识年限';
COMMENT ON COLUMN "credit_customer_contact"."informed_flag" IS '推荐人是否已被告知(0否 1是)';
COMMENT ON COLUMN "credit_customer_contact"."existing_customer_flag" IS '是否本平台存量客户(0否 1是)';
COMMENT ON COLUMN "credit_customer_contact"."marital_regime" IS '婚姻财产制(仅配偶)';
COMMENT ON COLUMN "credit_customer_contact"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_contact"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_contact"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_contact"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_contact"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_contact"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_contact"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_contact_apply" ON "credit_customer_contact" ("apply_id");
CREATE INDEX "idx_credit_contact_customer" ON "credit_customer_contact" ("customer_id");
CREATE TABLE "credit_customer_device" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "device_id" varchar(128) DEFAULT '',
  "brand" varchar(32) DEFAULT '',
  "model" varchar(64) DEFAULT '',
  "os" varchar(16) DEFAULT '',
  "os_version" varchar(16) DEFAULT '',
  "imei" varchar(32) DEFAULT '',
  "idfa" varchar(64) DEFAULT '',
  "gaid" varchar(64) DEFAULT '',
  "ip" varchar(128) DEFAULT '',
  "longitude" numeric(10,6) DEFAULT NULL,
  "latitude" numeric(10,6) DEFAULT NULL,
  "sim_operator" varchar(32) DEFAULT '',
  "app_version" varchar(16) DEFAULT '',
  "rooted" char(1) DEFAULT '0',
  "emulator" char(1) DEFAULT '0',
  "network_type" varchar(16) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_device" IS '进件设备/行为信息表';
COMMENT ON COLUMN "credit_customer_device"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_device"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_device"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_device"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_device"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_device"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_device"."device_id" IS '设备指纹(加密)';
COMMENT ON COLUMN "credit_customer_device"."brand" IS '品牌';
COMMENT ON COLUMN "credit_customer_device"."model" IS '型号';
COMMENT ON COLUMN "credit_customer_device"."os" IS '操作系统(Android/iOS)';
COMMENT ON COLUMN "credit_customer_device"."os_version" IS '操作系统版本';
COMMENT ON COLUMN "credit_customer_device"."imei" IS 'IMEI(加密)';
COMMENT ON COLUMN "credit_customer_device"."idfa" IS 'IDFA(iOS广告标识)';
COMMENT ON COLUMN "credit_customer_device"."gaid" IS 'GAID(Android广告标识)';
COMMENT ON COLUMN "credit_customer_device"."ip" IS 'IP地址';
COMMENT ON COLUMN "credit_customer_device"."longitude" IS '经度';
COMMENT ON COLUMN "credit_customer_device"."latitude" IS '纬度';
COMMENT ON COLUMN "credit_customer_device"."sim_operator" IS 'SIM运营商(telcel/movistar/AT&T)';
COMMENT ON COLUMN "credit_customer_device"."app_version" IS 'App版本';
COMMENT ON COLUMN "credit_customer_device"."rooted" IS '是否root/越狱(0否 1是)';
COMMENT ON COLUMN "credit_customer_device"."emulator" IS '是否模拟器(0否 1是)';
COMMENT ON COLUMN "credit_customer_device"."network_type" IS '网络类型(wifi/4g)';
COMMENT ON COLUMN "credit_customer_device"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_device"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_device"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_device"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_device"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_device"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_device"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_device_apply" ON "credit_customer_device" ("apply_id");
CREATE INDEX "idx_credit_device_customer" ON "credit_customer_device" ("customer_id");
CREATE TABLE "credit_customer_document" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "doc_type" varchar(32) DEFAULT '',
  "file_url" varchar(255) DEFAULT '',
  "ocr_result" text,
  "quality_score" numeric(5,2) DEFAULT NULL,
  "anti_fake_result" varchar(64) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_document" IS '进件影像/证件资料表';
COMMENT ON COLUMN "credit_customer_document"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_document"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_document"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_document"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_document"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_document"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_document"."doc_type" IS '影像类型(INE_FRONT/INE_BACK/CURP/ADDRESS_PROOF/INCOME_PROOF/SELFIE/BANK_CARD)';
COMMENT ON COLUMN "credit_customer_document"."file_url" IS '文件URL(OSS)';
COMMENT ON COLUMN "credit_customer_document"."ocr_result" IS 'OCR识别结果(json)';
COMMENT ON COLUMN "credit_customer_document"."quality_score" IS '影像质量分';
COMMENT ON COLUMN "credit_customer_document"."anti_fake_result" IS '防伪校验结果';
COMMENT ON COLUMN "credit_customer_document"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_document"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_document"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_document"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_document"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_document"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_document"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_doc_apply" ON "credit_customer_document" ("apply_id");
CREATE INDEX "idx_credit_doc_customer" ON "credit_customer_document" ("customer_id");
CREATE TABLE "credit_customer_employment" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "employment_type" varchar(32) DEFAULT '',
  "employer_name" varchar(128) DEFAULT '',
  "employer_rfc" varchar(13) DEFAULT '',
  "occupation" varchar(64) DEFAULT '',
  "industry" varchar(64) DEFAULT '',
  "monthly_income" numeric(18,2) DEFAULT 0.00,
  "income_proof_type" varchar(32) DEFAULT '',
  "seniority_months" integer DEFAULT 0,
  "pay_frequency" varchar(16) DEFAULT '',
  "company_address" varchar(255) DEFAULT '',
  "company_phone" varchar(20) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_employment" IS '进件工作信息表';
COMMENT ON COLUMN "credit_customer_employment"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_employment"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_employment"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_employment"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_employment"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_employment"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_employment"."employment_type" IS '就业类型(formal/informal/independiente/jubilado)';
COMMENT ON COLUMN "credit_customer_employment"."employer_name" IS '雇主名称';
COMMENT ON COLUMN "credit_customer_employment"."employer_rfc" IS '雇主RFC税号';
COMMENT ON COLUMN "credit_customer_employment"."occupation" IS '职业';
COMMENT ON COLUMN "credit_customer_employment"."industry" IS '行业';
COMMENT ON COLUMN "credit_customer_employment"."monthly_income" IS '月收入';
COMMENT ON COLUMN "credit_customer_employment"."income_proof_type" IS '收入证明类型(nomina/efectivo/otros)';
COMMENT ON COLUMN "credit_customer_employment"."seniority_months" IS '工龄(月)';
COMMENT ON COLUMN "credit_customer_employment"."pay_frequency" IS '发薪频率(semanal/quincenal/mensual)';
COMMENT ON COLUMN "credit_customer_employment"."company_address" IS '公司地址';
COMMENT ON COLUMN "credit_customer_employment"."company_phone" IS '公司电话';
COMMENT ON COLUMN "credit_customer_employment"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_employment"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_employment"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_employment"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_employment"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_employment"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_employment"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_emp_apply" ON "credit_customer_employment" ("apply_id");
CREATE INDEX "idx_credit_emp_customer" ON "credit_customer_employment" ("customer_id");
CREATE TABLE "credit_customer_finance" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "finance_type" varchar(16) DEFAULT '',
  "category" varchar(32) DEFAULT '',
  "amount" numeric(18,2) DEFAULT 0.00,
  "frequency" varchar(16) DEFAULT '',
  "institution" varchar(128) DEFAULT '',
  "balance" numeric(18,2) DEFAULT NULL,
  "remaining_term" integer DEFAULT NULL,
  "proof_type" varchar(32) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_finance" IS '进件收入与负债表';
COMMENT ON COLUMN "credit_customer_finance"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_finance"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_finance"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_finance"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_finance"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_finance"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_finance"."finance_type" IS '类型(INCOME收入 OBLIGATION负债)';
COMMENT ON COLUMN "credit_customer_finance"."category" IS '类别(NOMINA REMESA RENTA NEGOCIO PENSION等)';
COMMENT ON COLUMN "credit_customer_finance"."amount" IS '收入金额或月供';
COMMENT ON COLUMN "credit_customer_finance"."frequency" IS '频率(仅收入)';
COMMENT ON COLUMN "credit_customer_finance"."institution" IS '机构(仅负债)';
COMMENT ON COLUMN "credit_customer_finance"."balance" IS '余额(仅负债)';
COMMENT ON COLUMN "credit_customer_finance"."remaining_term" IS '剩余期数(仅负债)';
COMMENT ON COLUMN "credit_customer_finance"."proof_type" IS '证明类型';
COMMENT ON COLUMN "credit_customer_finance"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_finance"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_finance"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_finance"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_finance"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_finance"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_finance"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_finance_apply" ON "credit_customer_finance" ("apply_id");
CREATE INDEX "idx_credit_finance_customer" ON "credit_customer_finance" ("customer_id");
CREATE TABLE "credit_customer_guarantor" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "guarantor_role" varchar(32) DEFAULT '',
  "guarantor_customer_id" bigint DEFAULT NULL,
  "guarantor_document_type" varchar(16) DEFAULT '',
  "guarantor_document_number" varchar(64) DEFAULT '',
  "guarantor_customer_name" varchar(128) DEFAULT '',
  "relationship" varchar(32) DEFAULT '',
  "guarantor_mobile" varchar(20) DEFAULT '',
  "monthly_income" numeric(18,2) DEFAULT NULL,
  "consent_status" varchar(16) DEFAULT '',
  "consent_id" bigint DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_guarantor" IS '进件担保人表';
COMMENT ON COLUMN "credit_customer_guarantor"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_guarantor"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_guarantor"."customer_id" IS '借款人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_guarantor"."document_type" IS '借款人证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_guarantor"."document_number" IS '借款人证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_guarantor"."customer_name" IS '借款人姓名(冗余)';
COMMENT ON COLUMN "credit_customer_guarantor"."guarantor_role" IS '角色(AVAL OBLIGADO_SOLIDARIO COAPPLICANT)';
COMMENT ON COLUMN "credit_customer_guarantor"."guarantor_customer_id" IS '担保人自然人主档ID';
COMMENT ON COLUMN "credit_customer_guarantor"."guarantor_document_type" IS '担保人证件类型';
COMMENT ON COLUMN "credit_customer_guarantor"."guarantor_document_number" IS '担保人证件号码(加密)';
COMMENT ON COLUMN "credit_customer_guarantor"."guarantor_customer_name" IS '担保人姓名';
COMMENT ON COLUMN "credit_customer_guarantor"."relationship" IS '与借款人的关系';
COMMENT ON COLUMN "credit_customer_guarantor"."guarantor_mobile" IS '担保人手机号(加密)';
COMMENT ON COLUMN "credit_customer_guarantor"."monthly_income" IS '担保人月收入';
COMMENT ON COLUMN "credit_customer_guarantor"."consent_status" IS '授权状态(AUTHORIZED已授权 PENDING待补授权)';
COMMENT ON COLUMN "credit_customer_guarantor"."consent_id" IS '担保人授权记录ID';
COMMENT ON COLUMN "credit_customer_guarantor"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_guarantor"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_guarantor"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_guarantor"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_guarantor"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_guarantor"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_guarantor"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_guarantor_apply" ON "credit_customer_guarantor" ("apply_id");
CREATE INDEX "idx_credit_guarantor_customer" ON "credit_customer_guarantor" ("customer_id");
CREATE INDEX "idx_credit_guarantor_person" ON "credit_customer_guarantor" ("guarantor_customer_id");
CREATE TABLE "credit_customer_verification" (
  "id" bigint NOT NULL,
  "apply_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "check_type" varchar(32) DEFAULT '',
  "result" varchar(16) DEFAULT '',
  "score" numeric(10,4) DEFAULT NULL,
  "source" varchar(64) DEFAULT '',
  "raw_response" text,
  "checked_time" timestamp,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "credit_customer_verification" IS '进件验证结果表';
COMMENT ON COLUMN "credit_customer_verification"."id" IS '主键';
COMMENT ON COLUMN "credit_customer_verification"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_customer_verification"."customer_id" IS '自然人客户ID(冗余)';
COMMENT ON COLUMN "credit_customer_verification"."document_type" IS '证件类型(冗余)';
COMMENT ON COLUMN "credit_customer_verification"."document_number" IS '证件号码(冗余,加密)';
COMMENT ON COLUMN "credit_customer_verification"."customer_name" IS '客户姓名(冗余)';
COMMENT ON COLUMN "credit_customer_verification"."check_type" IS '验证类型';
COMMENT ON COLUMN "credit_customer_verification"."result" IS '结果(PASS FAIL REVIEW)';
COMMENT ON COLUMN "credit_customer_verification"."score" IS '分数';
COMMENT ON COLUMN "credit_customer_verification"."source" IS '来源';
COMMENT ON COLUMN "credit_customer_verification"."raw_response" IS '原始响应';
COMMENT ON COLUMN "credit_customer_verification"."checked_time" IS '验证时间';
COMMENT ON COLUMN "credit_customer_verification"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_customer_verification"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_customer_verification"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_customer_verification"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_customer_verification"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_customer_verification"."remark" IS '备注';
COMMENT ON COLUMN "credit_customer_verification"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_verification_apply" ON "credit_customer_verification" ("apply_id");
CREATE INDEX "idx_credit_verification_customer" ON "credit_customer_verification" ("customer_id");
CREATE TABLE "credit_identity_callback_event" (
  "event_pk" bigint NOT NULL,
  "provider" varchar(32) NOT NULL,
  "event_kind" varchar(32) NOT NULL,
  "event_key_hash" char(64) NOT NULL,
  "event_type" varchar(64) DEFAULT NULL,
  "verification_request_id" varchar(128) DEFAULT NULL,
  "provider_request_id" varchar(128) DEFAULT NULL,
  "apply_id" bigint DEFAULT NULL,
  "mall_order_no" varchar(64) DEFAULT NULL,
  "customer_id" bigint DEFAULT NULL,
  "status" varchar(24) NOT NULL,
  "payload_data" text DEFAULT NULL,
  "payload_hash" char(64) NOT NULL,
  "received_time" timestamp(6) NOT NULL,
  "processed_time" timestamp(6) DEFAULT NULL,
  "error_code" varchar(64) DEFAULT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(6) DEFAULT NULL,
  PRIMARY KEY ("event_pk")
);
COMMENT ON TABLE "credit_identity_callback_event" IS '身份验证回跳与通知去重、归属和处理状态；归属不明不推进业务';
COMMENT ON COLUMN "credit_identity_callback_event"."event_pk" IS '身份回调事件ID';
COMMENT ON COLUMN "credit_identity_callback_event"."provider" IS '供应商标识';
COMMENT ON COLUMN "credit_identity_callback_event"."event_kind" IS 'REDIRECT_CODE/PROVIDER_NOTIFICATION';
COMMENT ON COLUMN "credit_identity_callback_event"."event_key_hash" IS '规范化事件键（一次性code或供应商事件号）的SHA-256，不保存原值';
COMMENT ON COLUMN "credit_identity_callback_event"."event_type" IS '脱敏后的供应商事件类型';
COMMENT ON COLUMN "credit_identity_callback_event"."verification_request_id" IS '映射到的验证请求号，归属不明时为空';
COMMENT ON COLUMN "credit_identity_callback_event"."provider_request_id" IS '供应商请求号';
COMMENT ON COLUMN "credit_identity_callback_event"."apply_id" IS '映射到的授信申请ID，归属不明时为空';
COMMENT ON COLUMN "credit_identity_callback_event"."mall_order_no" IS '映射到的商城订单编号，归属不明时为空';
COMMENT ON COLUMN "credit_identity_callback_event"."customer_id" IS '映射到的客户ID，归属不明时为空';
COMMENT ON COLUMN "credit_identity_callback_event"."status" IS 'RECEIVED/PROCESSING/PROCESSED/EXCEPTION';
COMMENT ON COLUMN "credit_identity_callback_event"."payload_data" IS '原始回跳/通知密文，仅由credit加密字段处理器写入';
COMMENT ON COLUMN "credit_identity_callback_event"."payload_hash" IS '原始回跳/通知SHA-256，用于完整性和重放核对';
COMMENT ON COLUMN "credit_identity_callback_event"."received_time" IS '首次持久化接收时间';
COMMENT ON COLUMN "credit_identity_callback_event"."processed_time" IS '进入最终处理状态的时间';
COMMENT ON COLUMN "credit_identity_callback_event"."error_code" IS '脱敏异常代码';
COMMENT ON COLUMN "credit_identity_callback_event"."version" IS '乐观锁版本';
COMMENT ON COLUMN "credit_identity_callback_event"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_identity_callback_event"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_identity_callback_event"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_identity_callback_event"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_identity_callback_event"."update_time" IS '更新时间';
CREATE UNIQUE INDEX "uk_credit_identity_callback_event" ON "credit_identity_callback_event" ("provider", "event_key_hash");
CREATE INDEX "idx_credit_identity_callback_provider_request" ON "credit_identity_callback_event" ("provider", "provider_request_id");
CREATE INDEX "idx_credit_identity_callback_recovery" ON "credit_identity_callback_event" ("status", "received_time");
CREATE INDEX "idx_credit_identity_callback_request" ON "credit_identity_callback_event" ("verification_request_id", "received_time");
CREATE TABLE "credit_identity_verification" (
  "verification_id" bigint NOT NULL,
  "verification_request_id" varchar(128) NOT NULL,
  "apply_id" bigint NOT NULL,
  "credit_apply_no" varchar(64) NOT NULL,
  "mall_order_no" varchar(64) NOT NULL,
  "customer_id" bigint NOT NULL,
  "verification_type" varchar(32) NOT NULL,
  "request_hash" char(64) NOT NULL,
  "provider" varchar(32) NOT NULL,
  "provider_request_id" varchar(128) DEFAULT NULL,
  "status" varchar(32) NOT NULL,
  "required_flag" boolean NOT NULL,
  "valid_flag" char(1) NOT NULL DEFAULT 'Y',
  "active_key" varchar(96) DEFAULT NULL,
  "invalidated_by" varchar(128) DEFAULT NULL,
  "invalidated_time" timestamp(6) DEFAULT NULL,
  "document_hash" char(64) NOT NULL,
  "evidence_resource_ref" varchar(512) DEFAULT NULL,
  "evidence_sha256" char(64) DEFAULT NULL,
  "raw_response_ref" varchar(512) DEFAULT NULL,
  "raw_response_sha256" char(64) DEFAULT NULL,
  "capture_resource_ref" varchar(512) DEFAULT NULL,
  "capture_sha256" char(64) DEFAULT NULL,
  "score" numeric(10,6) DEFAULT NULL,
  "threshold" numeric(10,6) DEFAULT NULL,
  "threshold_version" varchar(64) DEFAULT NULL,
  "provider_version" varchar(64) DEFAULT NULL,
  "ocr_fields_json" text,
  "manual_review_status" varchar(32) DEFAULT NULL,
  "manual_reviewer" varchar(64) DEFAULT NULL,
  "manual_review_time" timestamp(6) DEFAULT NULL,
  "manual_review_reason" varchar(512) DEFAULT NULL,
  "evidence_retain_until" timestamp(6) NOT NULL,
  "failure_code" varchar(64) DEFAULT NULL,
  "expire_time" timestamp(6) DEFAULT NULL,
  "completed_time" timestamp(6) DEFAULT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(6) DEFAULT NULL,
  PRIMARY KEY ("verification_id")
);
COMMENT ON TABLE "credit_identity_verification" IS '申请级身份验证请求及当前投影';
COMMENT ON COLUMN "credit_identity_verification"."verification_id" IS '身份验证记录ID';
COMMENT ON COLUMN "credit_identity_verification"."verification_request_id" IS '稳定验证请求号';
COMMENT ON COLUMN "credit_identity_verification"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_identity_verification"."credit_apply_no" IS '授信申请编号';
COMMENT ON COLUMN "credit_identity_verification"."mall_order_no" IS '商城订单编号';
COMMENT ON COLUMN "credit_identity_verification"."customer_id" IS '客户ID';
COMMENT ON COLUMN "credit_identity_verification"."verification_type" IS 'OCR/LIVENESS/FACE_MATCH';
COMMENT ON COLUMN "credit_identity_verification"."request_hash" IS '幂等请求要素SHA-256';
COMMENT ON COLUMN "credit_identity_verification"."provider" IS '供应商标识，Mock结果明确为MOCK';
COMMENT ON COLUMN "credit_identity_verification"."provider_request_id" IS '供应商原请求号';
COMMENT ON COLUMN "credit_identity_verification"."status" IS 'PROCESSING/PENDING_REVIEW/PASS/REJECT/TECHNICAL_FAILURE/EXPIRED';
COMMENT ON COLUMN "credit_identity_verification"."required_flag" IS '是否为当前产品必需验证项';
COMMENT ON COLUMN "credit_identity_verification"."valid_flag" IS '当前有效Y/已作废N';
COMMENT ON COLUMN "credit_identity_verification"."active_key" IS '有效唯一键applyId:type，作废后NULL';
COMMENT ON COLUMN "credit_identity_verification"."invalidated_by" IS '导致作废的新验证请求号';
COMMENT ON COLUMN "credit_identity_verification"."invalidated_time" IS '作废时间';
COMMENT ON COLUMN "credit_identity_verification"."document_hash" IS '证件版本指纹';
COMMENT ON COLUMN "credit_identity_verification"."evidence_resource_ref" IS '加密影像common-oss受控引用，托管活体发起时为空';
COMMENT ON COLUMN "credit_identity_verification"."evidence_sha256" IS '影像SHA-256，托管活体发起时为空';
COMMENT ON COLUMN "credit_identity_verification"."raw_response_ref" IS '加密原始响应common-oss引用';
COMMENT ON COLUMN "credit_identity_verification"."raw_response_sha256" IS '原始响应SHA-256';
COMMENT ON COLUMN "credit_identity_verification"."capture_resource_ref" IS 'Kynect/ChromaLive最佳帧加密受控引用，禁止URL和正文';
COMMENT ON COLUMN "credit_identity_verification"."capture_sha256" IS '最佳帧SHA-256';
COMMENT ON COLUMN "credit_identity_verification"."score" IS '供应商分数';
COMMENT ON COLUMN "credit_identity_verification"."threshold" IS 'credit批准阈值';
COMMENT ON COLUMN "credit_identity_verification"."threshold_version" IS '阈值规则版本';
COMMENT ON COLUMN "credit_identity_verification"."provider_version" IS '供应商/适配器版本';
COMMENT ON COLUMN "credit_identity_verification"."ocr_fields_json" IS '加密的OCR字段、字段值和逐字段置信度JSON';
COMMENT ON COLUMN "credit_identity_verification"."manual_review_status" IS 'PENDING/PASS/FAIL/NOT_REQUIRED';
COMMENT ON COLUMN "credit_identity_verification"."manual_reviewer" IS '人工核对人';
COMMENT ON COLUMN "credit_identity_verification"."manual_review_time" IS '人工核对时间';
COMMENT ON COLUMN "credit_identity_verification"."manual_review_reason" IS '人工核对必要摘要';
COMMENT ON COLUMN "credit_identity_verification"."evidence_retain_until" IS '证据保留截止时间';
COMMENT ON COLUMN "credit_identity_verification"."failure_code" IS '脱敏技术/业务失败代码';
COMMENT ON COLUMN "credit_identity_verification"."expire_time" IS '供应商验证过期时间';
COMMENT ON COLUMN "credit_identity_verification"."completed_time" IS '最终业务结论时间';
COMMENT ON COLUMN "credit_identity_verification"."version" IS '乐观锁版本';
COMMENT ON COLUMN "credit_identity_verification"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_identity_verification"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_identity_verification"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_identity_verification"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_identity_verification"."update_time" IS '更新时间';
CREATE UNIQUE INDEX "uk_credit_identity_active" ON "credit_identity_verification" ("active_key");
CREATE INDEX "idx_credit_identity_retention" ON "credit_identity_verification" ("evidence_retain_until");
CREATE UNIQUE INDEX "uk_credit_identity_request" ON "credit_identity_verification" ("verification_request_id");
CREATE INDEX "idx_credit_identity_order" ON "credit_identity_verification" ("mall_order_no", "customer_id");
CREATE INDEX "idx_credit_identity_provider" ON "credit_identity_verification" ("provider", "provider_request_id");
CREATE INDEX "idx_credit_identity_apply" ON "credit_identity_verification" ("apply_id", "verification_type", "valid_flag");
CREATE TABLE "credit_identity_verification_result" (
  "result_id" bigint NOT NULL,
  "verification_request_id" varchar(128) NOT NULL,
  "apply_id" bigint NOT NULL,
  "observation_type" varchar(32) NOT NULL,
  "status" varchar(32) NOT NULL,
  "provider" varchar(32) DEFAULT NULL,
  "provider_request_id" varchar(128) DEFAULT NULL,
  "score" numeric(10,6) DEFAULT NULL,
  "threshold" numeric(10,6) DEFAULT NULL,
  "threshold_version" varchar(64) DEFAULT NULL,
  "provider_version" varchar(64) DEFAULT NULL,
  "ocr_fields_json" text,
  "raw_response_ref" varchar(512) DEFAULT NULL,
  "raw_response_sha256" char(64) DEFAULT NULL,
  "failure_code" varchar(64) DEFAULT NULL,
  "operator_name" varchar(64) DEFAULT NULL,
  "reason" varchar(512) DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(6) DEFAULT NULL,
  PRIMARY KEY ("result_id")
);
COMMENT ON TABLE "credit_identity_verification_result" IS '身份验证追加式历史结果，禁止覆盖旧尝试';
COMMENT ON COLUMN "credit_identity_verification_result"."result_id" IS '追加式结果ID';
COMMENT ON COLUMN "credit_identity_verification_result"."verification_request_id" IS '稳定验证请求号';
COMMENT ON COLUMN "credit_identity_verification_result"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_identity_verification_result"."observation_type" IS 'PROVIDER_START/PROVIDER_QUERY/MANUAL_REVIEW/INVALIDATED';
COMMENT ON COLUMN "credit_identity_verification_result"."status" IS '本次观察状态，不回写旧历史';
COMMENT ON COLUMN "credit_identity_verification_result"."provider" IS '供应商标识';
COMMENT ON COLUMN "credit_identity_verification_result"."provider_request_id" IS '供应商原请求号';
COMMENT ON COLUMN "credit_identity_verification_result"."score" IS '本次分数';
COMMENT ON COLUMN "credit_identity_verification_result"."threshold" IS '本次阈值';
COMMENT ON COLUMN "credit_identity_verification_result"."threshold_version" IS '本次阈值版本';
COMMENT ON COLUMN "credit_identity_verification_result"."provider_version" IS '本次供应商版本';
COMMENT ON COLUMN "credit_identity_verification_result"."ocr_fields_json" IS '加密的本次OCR字段及置信度JSON';
COMMENT ON COLUMN "credit_identity_verification_result"."raw_response_ref" IS '加密原始响应common-oss引用';
COMMENT ON COLUMN "credit_identity_verification_result"."raw_response_sha256" IS '原始响应SHA-256';
COMMENT ON COLUMN "credit_identity_verification_result"."failure_code" IS '脱敏失败代码';
COMMENT ON COLUMN "credit_identity_verification_result"."operator_name" IS '观察或核对操作人';
COMMENT ON COLUMN "credit_identity_verification_result"."reason" IS '必要非敏感摘要';
COMMENT ON COLUMN "credit_identity_verification_result"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_identity_verification_result"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_identity_verification_result"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_identity_verification_result"."update_by" IS '更新者，历史结果正常不更新';
COMMENT ON COLUMN "credit_identity_verification_result"."update_time" IS '更新时间，历史结果正常不更新';
CREATE INDEX "idx_credit_identity_result_apply" ON "credit_identity_verification_result" ("apply_id", "result_id");
CREATE INDEX "idx_credit_identity_result_request" ON "credit_identity_verification_result" ("verification_request_id", "result_id");
CREATE TABLE "credit_installment_command" (
  "command_id" bigint NOT NULL,
  "request_id" varchar(128) NOT NULL,
  "command_type" varchar(32) NOT NULL,
  "apply_id" bigint NOT NULL,
  "mall_order_no" varchar(64) NOT NULL,
  "customer_id" bigint NOT NULL,
  "consent_type" varchar(64) DEFAULT NULL,
  "plan_id" varchar(64) DEFAULT NULL,
  "plan_version" integer DEFAULT NULL,
  "contract_id" bigint DEFAULT NULL,
  "contract_version" integer DEFAULT NULL,
  "previous_contract_version" integer DEFAULT NULL,
  "revision_reason" varchar(512) DEFAULT NULL,
  "evidence_resource_ref" varchar(512) DEFAULT NULL,
  "evidence_sha256" char(64) DEFAULT NULL,
  "request_hash" char(64) NOT NULL,
  "receipt_no" varchar(64) NOT NULL,
  "status" varchar(32) NOT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(6) DEFAULT NULL,
  PRIMARY KEY ("command_id")
);
COMMENT ON TABLE "credit_installment_command" IS '客户分期方案确认与合同签署幂等事实';
COMMENT ON COLUMN "credit_installment_command"."command_id" IS '客户命令ID';
COMMENT ON COLUMN "credit_installment_command"."request_id" IS '稳定命令请求号';
COMMENT ON COLUMN "credit_installment_command"."command_type" IS 'PLAN_CONFIRM/CONTRACT_SIGN/CONTRACT_REVISION/CONSENT_REVOKE';
COMMENT ON COLUMN "credit_installment_command"."apply_id" IS '授信申请ID';
COMMENT ON COLUMN "credit_installment_command"."mall_order_no" IS '商城订单编号';
COMMENT ON COLUMN "credit_installment_command"."customer_id" IS '客户ID';
COMMENT ON COLUMN "credit_installment_command"."consent_type" IS '授权撤回类型';
COMMENT ON COLUMN "credit_installment_command"."plan_id" IS '方案ID';
COMMENT ON COLUMN "credit_installment_command"."plan_version" IS '方案版本';
COMMENT ON COLUMN "credit_installment_command"."contract_id" IS '合同ID';
COMMENT ON COLUMN "credit_installment_command"."contract_version" IS '合同版本';
COMMENT ON COLUMN "credit_installment_command"."previous_contract_version" IS '修订前已签版本';
COMMENT ON COLUMN "credit_installment_command"."revision_reason" IS '受控修订原因';
COMMENT ON COLUMN "credit_installment_command"."evidence_resource_ref" IS '签约凭证common-oss受控引用';
COMMENT ON COLUMN "credit_installment_command"."evidence_sha256" IS '签约凭证SHA-256';
COMMENT ON COLUMN "credit_installment_command"."request_hash" IS '命令要素SHA-256';
COMMENT ON COLUMN "credit_installment_command"."receipt_no" IS '首次受理回执号';
COMMENT ON COLUMN "credit_installment_command"."status" IS '命令处理状态';
COMMENT ON COLUMN "credit_installment_command"."version" IS '乐观锁版本';
COMMENT ON COLUMN "credit_installment_command"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_installment_command"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_installment_command"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_installment_command"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_installment_command"."update_time" IS '更新时间';
CREATE UNIQUE INDEX "uk_credit_installment_receipt" ON "credit_installment_command" ("receipt_no");
CREATE UNIQUE INDEX "uk_credit_installment_request" ON "credit_installment_command" ("request_id");
CREATE INDEX "idx_credit_installment_order" ON "credit_installment_command" ("mall_order_no", "customer_id");
CREATE INDEX "idx_credit_installment_apply" ON "credit_installment_command" ("apply_id", "command_type", "command_id");
CREATE UNIQUE INDEX "uk_credit_installment_contract" ON "credit_installment_command" ("command_type", "contract_id", "contract_version");
CREATE UNIQUE INDEX "uk_credit_installment_plan" ON "credit_installment_command" ("apply_id", "command_type", "plan_id", "plan_version", "contract_version");
CREATE TABLE "credit_installment_intake" (
  "intake_id" bigint NOT NULL,
  "request_id" varchar(128) NOT NULL,
  "apply_id" bigint NOT NULL,
  "mall_order_no" varchar(64) NOT NULL,
  "customer_id" bigint NOT NULL,
  "request_hash" char(64) NOT NULL,
  "payload_json" text NOT NULL,
  "receive_time" timestamp(6) NOT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(6) DEFAULT NULL,
  PRIMARY KEY ("intake_id")
);
COMMENT ON TABLE "credit_installment_intake" IS '既有分期申请正式资料提交快照，不新建申请或风险请求';
COMMENT ON COLUMN "credit_installment_intake"."intake_id" IS '正式提交快照ID';
COMMENT ON COLUMN "credit_installment_intake"."request_id" IS '稳定正式提交请求号';
COMMENT ON COLUMN "credit_installment_intake"."apply_id" IS '既有授信申请ID';
COMMENT ON COLUMN "credit_installment_intake"."mall_order_no" IS '商城订单编号';
COMMENT ON COLUMN "credit_installment_intake"."customer_id" IS '既有客户ID';
COMMENT ON COLUMN "credit_installment_intake"."request_hash" IS '归属及完整报文SHA-256';
COMMENT ON COLUMN "credit_installment_intake"."payload_json" IS '加密的正式资料原始报文JSON';
COMMENT ON COLUMN "credit_installment_intake"."receive_time" IS '首次接收时间';
COMMENT ON COLUMN "credit_installment_intake"."version" IS '乐观锁版本';
COMMENT ON COLUMN "credit_installment_intake"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_installment_intake"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_installment_intake"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_installment_intake"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_installment_intake"."update_time" IS '更新时间';
CREATE UNIQUE INDEX "uk_credit_installment_intake_request" ON "credit_installment_intake" ("request_id");
CREATE INDEX "idx_credit_installment_intake_apply" ON "credit_installment_intake" ("apply_id", "receive_time");
CREATE INDEX "idx_credit_installment_intake_order" ON "credit_installment_intake" ("mall_order_no", "customer_id");
CREATE TABLE "credit_installment_supplement" (
  "supplement_id" bigint NOT NULL,
  "request_id" varchar(128) NOT NULL,
  "apply_id" bigint NOT NULL,
  "mall_order_no" varchar(64) NOT NULL,
  "customer_id" bigint NOT NULL,
  "risk_decision_id" bigint NOT NULL,
  "item_code" varchar(64) NOT NULL,
  "content_json" text,
  "evidence_refs_json" text,
  "request_hash" char(64) NOT NULL,
  "receipt_no" varchar(64) NOT NULL,
  "status" varchar(32) NOT NULL,
  "reassessment_decision_id" bigint DEFAULT NULL,
  "reassessment_request_id" varchar(128) DEFAULT NULL,
  "risk_result" varchar(32) DEFAULT NULL,
  "review_status" varchar(64) DEFAULT NULL,
  "result_message" varchar(512) DEFAULT NULL,
  "submitted_time" timestamp(6) NOT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(6) DEFAULT NULL,
  PRIMARY KEY ("supplement_id")
);
COMMENT ON TABLE "credit_installment_supplement" IS '客户补件事实及原风险决策重评关联，不新建客户或申请';
COMMENT ON COLUMN "credit_installment_supplement"."supplement_id" IS '补件事实ID';
COMMENT ON COLUMN "credit_installment_supplement"."request_id" IS '稳定补件请求号';
COMMENT ON COLUMN "credit_installment_supplement"."apply_id" IS '既有授信申请ID';
COMMENT ON COLUMN "credit_installment_supplement"."mall_order_no" IS '商城订单编号';
COMMENT ON COLUMN "credit_installment_supplement"."customer_id" IS '客户ID';
COMMENT ON COLUMN "credit_installment_supplement"."risk_decision_id" IS '原风险补件决策ID';
COMMENT ON COLUMN "credit_installment_supplement"."item_code" IS '当前补件项目编码';
COMMENT ON COLUMN "credit_installment_supplement"."content_json" IS '加密的结构化补件内容';
COMMENT ON COLUMN "credit_installment_supplement"."evidence_refs_json" IS '加密的受控证据引用与SHA-256列表';
COMMENT ON COLUMN "credit_installment_supplement"."request_hash" IS '请求归属与内容SHA-256';
COMMENT ON COLUMN "credit_installment_supplement"."receipt_no" IS '首次补件回执号';
COMMENT ON COLUMN "credit_installment_supplement"."status" IS 'PROCESSING/SUCCESS/UNKNOWN/REJECTED';
COMMENT ON COLUMN "credit_installment_supplement"."reassessment_decision_id" IS 'risk重评决策ID';
COMMENT ON COLUMN "credit_installment_supplement"."reassessment_request_id" IS 'risk确定生成的重评请求号';
COMMENT ON COLUMN "credit_installment_supplement"."risk_result" IS '重评风险结论';
COMMENT ON COLUMN "credit_installment_supplement"."review_status" IS '重评审核状态';
COMMENT ON COLUMN "credit_installment_supplement"."result_message" IS '必要非敏感结果摘要';
COMMENT ON COLUMN "credit_installment_supplement"."submitted_time" IS '首次提交时间';
COMMENT ON COLUMN "credit_installment_supplement"."version" IS '乐观锁版本';
COMMENT ON COLUMN "credit_installment_supplement"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_installment_supplement"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_installment_supplement"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_installment_supplement"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_installment_supplement"."update_time" IS '更新时间';
CREATE INDEX "idx_credit_supplement_reassessment" ON "credit_installment_supplement" ("reassessment_decision_id");
CREATE UNIQUE INDEX "uk_credit_supplement_receipt" ON "credit_installment_supplement" ("receipt_no");
CREATE UNIQUE INDEX "uk_credit_supplement_request" ON "credit_installment_supplement" ("request_id");
CREATE INDEX "idx_credit_supplement_apply" ON "credit_installment_supplement" ("apply_id", "submitted_time");
CREATE UNIQUE INDEX "uk_credit_supplement_decision_item" ON "credit_installment_supplement" ("risk_decision_id", "item_code");
CREATE TABLE "credit_line" (
  "line_id" bigint NOT NULL,
  "credit_contract_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "product_id" bigint NOT NULL,
  "total_amount" numeric(18,2) DEFAULT 0.00,
  "used_amount" numeric(18,2) DEFAULT 0.00,
  "available_amount" numeric(18,2) DEFAULT 0.00,
  "frozen_amount" numeric(18,2) DEFAULT 0.00,
  "currency" char(3) DEFAULT 'MXN',
  "effective_date" timestamp,
  "expire_date" timestamp,
  "version" integer DEFAULT 0,
  "biz_status" varchar(32) DEFAULT 'NORMAL',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("line_id")
);
COMMENT ON TABLE "credit_line" IS '额度账户表';
COMMENT ON COLUMN "credit_line"."line_id" IS '额度账户ID';
COMMENT ON COLUMN "credit_line"."credit_contract_id" IS '关联授信合同ID';
COMMENT ON COLUMN "credit_line"."customer_id" IS '客户ID';
COMMENT ON COLUMN "credit_line"."product_id" IS '产品ID';
COMMENT ON COLUMN "credit_line"."total_amount" IS '授信总额度';
COMMENT ON COLUMN "credit_line"."used_amount" IS '已用额度';
COMMENT ON COLUMN "credit_line"."available_amount" IS '可用额度';
COMMENT ON COLUMN "credit_line"."frozen_amount" IS '冻结额度';
COMMENT ON COLUMN "credit_line"."currency" IS '币种';
COMMENT ON COLUMN "credit_line"."effective_date" IS '生效日期';
COMMENT ON COLUMN "credit_line"."expire_date" IS '到期日期';
COMMENT ON COLUMN "credit_line"."version" IS '乐观锁(额度并发控制)';
COMMENT ON COLUMN "credit_line"."biz_status" IS '额度状态(NORMAL正常 FROZEN冻结 EXPIRED到期 CLOSED销户)';
COMMENT ON COLUMN "credit_line"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_line"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_line"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_line"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_line"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_line"."remark" IS '备注';
COMMENT ON COLUMN "credit_line"."del_flag" IS '删除标志(0存在 1删除)';
CREATE UNIQUE INDEX "uk_credit_line_contract" ON "credit_line" ("credit_contract_id");
CREATE INDEX "idx_credit_line_customer" ON "credit_line" ("customer_id");
CREATE TABLE "credit_line_log" (
  "log_id" bigint NOT NULL,
  "line_id" bigint NOT NULL,
  "change_type" varchar(32) DEFAULT '',
  "change_amount" numeric(18,2) DEFAULT 0.00,
  "before_total" numeric(18,2) DEFAULT 0.00,
  "after_total" numeric(18,2) DEFAULT 0.00,
  "before_used" numeric(18,2) DEFAULT 0.00,
  "after_used" numeric(18,2) DEFAULT 0.00,
  "before_available" numeric(18,2) DEFAULT 0.00,
  "after_available" numeric(18,2) DEFAULT 0.00,
  "before_frozen" numeric(18,2) DEFAULT 0.00,
  "after_frozen" numeric(18,2) DEFAULT 0.00,
  "change_reason" varchar(255) DEFAULT '',
  "ref_type" varchar(32) DEFAULT '',
  "ref_no" varchar(64) DEFAULT '',
  "operator" varchar(64) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("log_id")
);
COMMENT ON TABLE "credit_line_log" IS '额度变动流水表';
COMMENT ON COLUMN "credit_line_log"."log_id" IS '记录ID';
COMMENT ON COLUMN "credit_line_log"."line_id" IS '额度账户ID';
COMMENT ON COLUMN "credit_line_log"."change_type" IS '变动类型(OCCUPY占用 RELEASE释放 ADJUST调整 FREEZE冻结 UNFREEZE解冻 EXPIRE到期)';
COMMENT ON COLUMN "credit_line_log"."change_amount" IS '变动金额(正/负)';
COMMENT ON COLUMN "credit_line_log"."before_total" IS '变动前总额度';
COMMENT ON COLUMN "credit_line_log"."after_total" IS '变动后总额度';
COMMENT ON COLUMN "credit_line_log"."before_used" IS '变动前已用额度';
COMMENT ON COLUMN "credit_line_log"."after_used" IS '变动后已用额度';
COMMENT ON COLUMN "credit_line_log"."before_available" IS '变动前可用额度';
COMMENT ON COLUMN "credit_line_log"."after_available" IS '变动后可用额度';
COMMENT ON COLUMN "credit_line_log"."before_frozen" IS '变动前冻结额度';
COMMENT ON COLUMN "credit_line_log"."after_frozen" IS '变动后冻结额度';
COMMENT ON COLUMN "credit_line_log"."change_reason" IS '变更原因';
COMMENT ON COLUMN "credit_line_log"."ref_type" IS '关联单据类型(LOAN用信 REPAY还款 ADJUST调整)';
COMMENT ON COLUMN "credit_line_log"."ref_no" IS '关联单据号';
COMMENT ON COLUMN "credit_line_log"."operator" IS '操作人(系统/人工)';
COMMENT ON COLUMN "credit_line_log"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_line_log"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_line_log"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_line_log"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_line_log"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_line_log"."remark" IS '备注';
COMMENT ON COLUMN "credit_line_log"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_line_log_line" ON "credit_line_log" ("line_id");
CREATE TABLE "credit_outbox_event" (
  "outbox_id" bigint NOT NULL,
  "event_id" varchar(160) NOT NULL,
  "event_type" varchar(64) NOT NULL,
  "aggregate_type" varchar(32) NOT NULL,
  "aggregate_id" varchar(64) NOT NULL,
  "scene_code" varchar(32) NOT NULL,
  "request_id" varchar(64) NOT NULL,
  "context_version" varchar(64) NOT NULL,
  "payload_data" text NOT NULL,
  "payload_hash" varchar(64) NOT NULL,
  "decision_id" bigint DEFAULT NULL,
  "result_payload" text,
  "publish_status" varchar(32) NOT NULL DEFAULT 'PENDING',
  "retry_count" integer NOT NULL DEFAULT 0,
  "max_retry_count" integer NOT NULL DEFAULT 20,
  "available_time" timestamp(3) NOT NULL,
  "next_retry_time" timestamp(3) DEFAULT NULL,
  "last_retry_time" timestamp(3) DEFAULT NULL,
  "published_time" timestamp(3) DEFAULT NULL,
  "last_error" varchar(2000) DEFAULT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(3) DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(3) DEFAULT NULL,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("outbox_id")
);
COMMENT ON TABLE "credit_outbox_event" IS '信贷风险决策请求及贷后风险事件Outbox';
COMMENT ON COLUMN "credit_outbox_event"."outbox_id" IS 'Outbox记录ID';
COMMENT ON COLUMN "credit_outbox_event"."event_id" IS '全局事件编号';
COMMENT ON COLUMN "credit_outbox_event"."event_type" IS '事件类型(RISK_DECISION_REQUEST/LOAN_DISBURSED/REPAY_VERIFIED/OVERDUE/SETTLED/COLLECTION_RESULT)';
COMMENT ON COLUMN "credit_outbox_event"."aggregate_type" IS '聚合类型(CREDIT/LOAN)';
COMMENT ON COLUMN "credit_outbox_event"."aggregate_id" IS '聚合业务ID';
COMMENT ON COLUMN "credit_outbox_event"."scene_code" IS '决策场景编码';
COMMENT ON COLUMN "credit_outbox_event"."request_id" IS '稳定业务请求流水号';
COMMENT ON COLUMN "credit_outbox_event"."context_version" IS '风险上下文模式版本';
COMMENT ON COLUMN "credit_outbox_event"."payload_data" IS '固定风险决策请求或统一贷后事件JSON';
COMMENT ON COLUMN "credit_outbox_event"."payload_hash" IS '请求报文SHA-256';
COMMENT ON COLUMN "credit_outbox_event"."decision_id" IS '风险决策ID';
COMMENT ON COLUMN "credit_outbox_event"."result_payload" IS '已取得的风险结果JSON';
COMMENT ON COLUMN "credit_outbox_event"."publish_status" IS '投递状态(PENDING/PROCESSING/DECIDED/RETRY/SUCCESS/DEAD)';
COMMENT ON COLUMN "credit_outbox_event"."retry_count" IS '已重试次数';
COMMENT ON COLUMN "credit_outbox_event"."max_retry_count" IS '最大重试次数';
COMMENT ON COLUMN "credit_outbox_event"."available_time" IS '可投递时间';
COMMENT ON COLUMN "credit_outbox_event"."next_retry_time" IS '下次重试时间';
COMMENT ON COLUMN "credit_outbox_event"."last_retry_time" IS '最近投递时间';
COMMENT ON COLUMN "credit_outbox_event"."published_time" IS '完成时间';
COMMENT ON COLUMN "credit_outbox_event"."last_error" IS '最近错误';
COMMENT ON COLUMN "credit_outbox_event"."version" IS '乐观锁';
COMMENT ON COLUMN "credit_outbox_event"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_outbox_event"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_outbox_event"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_outbox_event"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_outbox_event"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_outbox_event"."remark" IS '备注';
COMMENT ON COLUMN "credit_outbox_event"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_credit_outbox_decision" ON "credit_outbox_event" ("decision_id");
CREATE UNIQUE INDEX "uk_credit_outbox_event_id" ON "credit_outbox_event" ("event_id");
CREATE INDEX "idx_credit_outbox_retry" ON "credit_outbox_event" ("publish_status", "next_retry_time");
CREATE UNIQUE INDEX "uk_credit_outbox_request" ON "credit_outbox_event" ("scene_code", "request_id", "event_type");
CREATE TABLE "credit_payment_attempt" (
  "attempt_id" bigint NOT NULL,
  "payment_order_id" bigint NOT NULL,
  "attempt_no" integer NOT NULL,
  "operation" varchar(24) NOT NULL,
  "request_no" varchar(160) NOT NULL,
  "request_digest" char(64) NOT NULL,
  "request_payload_ref" varchar(500) DEFAULT NULL,
  "response_payload_ref" varchar(500) DEFAULT NULL,
  "result_status" varchar(32) NOT NULL,
  "channel_status" varchar(64) DEFAULT NULL,
  "channel_trade_no" varchar(128) DEFAULT NULL,
  "error_code" varchar(64) DEFAULT NULL,
  "error_message" varchar(500) DEFAULT NULL,
  "http_status" integer DEFAULT NULL,
  "duration_ms" bigint DEFAULT NULL,
  "occurred_time" timestamp(3) NOT NULL,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(3) DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(3) DEFAULT NULL,
  PRIMARY KEY ("attempt_id")
);
COMMENT ON TABLE "credit_payment_attempt" IS '渠道创建、查单和指令技术尝试';
COMMENT ON COLUMN "credit_payment_attempt"."attempt_id" IS '技术尝试ID';
COMMENT ON COLUMN "credit_payment_attempt"."payment_order_id" IS '支付交易ID';
COMMENT ON COLUMN "credit_payment_attempt"."attempt_no" IS '交易内递增尝试号';
COMMENT ON COLUMN "credit_payment_attempt"."operation" IS 'CREATE/QUERY/INSTRUCTION/CANCEL';
COMMENT ON COLUMN "credit_payment_attempt"."request_no" IS '外部调用稳定幂等键';
COMMENT ON COLUMN "credit_payment_attempt"."request_digest" IS '脱敏请求摘要SHA-256';
COMMENT ON COLUMN "credit_payment_attempt"."request_payload_ref" IS '受控加密请求引用，不保存完整报文';
COMMENT ON COLUMN "credit_payment_attempt"."response_payload_ref" IS '受控加密响应引用';
COMMENT ON COLUMN "credit_payment_attempt"."result_status" IS 'CALL_SUCCEEDED/CALL_FAILED/UNKNOWN，不代表资金终态';
COMMENT ON COLUMN "credit_payment_attempt"."channel_status" IS '脱敏渠道原始状态';
COMMENT ON COLUMN "credit_payment_attempt"."channel_trade_no" IS '渠道交易号';
COMMENT ON COLUMN "credit_payment_attempt"."error_code" IS '脱敏错误码';
COMMENT ON COLUMN "credit_payment_attempt"."error_message" IS '脱敏错误摘要';
COMMENT ON COLUMN "credit_payment_attempt"."http_status" IS '渠道HTTP状态';
COMMENT ON COLUMN "credit_payment_attempt"."duration_ms" IS '调用耗时毫秒';
COMMENT ON COLUMN "credit_payment_attempt"."occurred_time" IS '尝试时间';
COMMENT ON COLUMN "credit_payment_attempt"."remark" IS '备注';
COMMENT ON COLUMN "credit_payment_attempt"."del_flag" IS '删除标志';
CREATE UNIQUE INDEX "uk_credit_payment_attempt_request" ON "credit_payment_attempt" ("request_no");
CREATE UNIQUE INDEX "uk_credit_payment_attempt_no" ON "credit_payment_attempt" ("payment_order_id", "attempt_no");
CREATE INDEX "idx_credit_payment_attempt_order" ON "credit_payment_attempt" ("payment_order_id", "occurred_time");
CREATE TABLE "credit_payment_event" (
  "event_pk" bigint NOT NULL,
  "event_id" varchar(128) NOT NULL,
  "channel" varchar(32) NOT NULL,
  "provider" varchar(32) NOT NULL,
  "merchant_id" varchar(64) NOT NULL,
  "nonce" varchar(128) NOT NULL,
  "event_type" varchar(64) NOT NULL,
  "channel_trade_no" varchar(128) DEFAULT NULL,
  "merchant_order_no" varchar(128) DEFAULT NULL,
  "business_request_no" varchar(128) DEFAULT NULL,
  "bill_no" varchar(64) DEFAULT NULL,
  "payload_data" text NOT NULL,
  "payload_hash" char(64) NOT NULL,
  "signature_hash" char(64) NOT NULL,
  "verified_flag" char(1) NOT NULL DEFAULT 'N',
  "event_status" varchar(32) NOT NULL,
  "event_time" timestamp(3) NOT NULL,
  "received_time" timestamp(3) NOT NULL,
  "processed_time" timestamp(3) DEFAULT NULL,
  "status" varchar(24) NOT NULL,
  "ownership" varchar(16) NOT NULL,
  "payment_order_id" bigint DEFAULT NULL,
  "error_code" varchar(64) DEFAULT NULL,
  "error_message" varchar(500) DEFAULT NULL,
  "retry_count" integer NOT NULL DEFAULT 0,
  "version" integer NOT NULL DEFAULT 0,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(3) DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(3) DEFAULT NULL,
  PRIMARY KEY ("event_pk")
);
COMMENT ON TABLE "credit_payment_event" IS '验签后支付通知、幂等与乱序审计';
COMMENT ON COLUMN "credit_payment_event"."event_pk" IS '通知事件主键';
COMMENT ON COLUMN "credit_payment_event"."event_id" IS '渠道事件号';
COMMENT ON COLUMN "credit_payment_event"."channel" IS '渠道编码';
COMMENT ON COLUMN "credit_payment_event"."provider" IS '适配器编码';
COMMENT ON COLUMN "credit_payment_event"."merchant_id" IS '渠道商户号';
COMMENT ON COLUMN "credit_payment_event"."nonce" IS '通知nonce';
COMMENT ON COLUMN "credit_payment_event"."event_type" IS '标准化事件类型';
COMMENT ON COLUMN "credit_payment_event"."channel_trade_no" IS '渠道流水号';
COMMENT ON COLUMN "credit_payment_event"."merchant_order_no" IS '渠道商户订单号';
COMMENT ON COLUMN "credit_payment_event"."business_request_no" IS '业务请求号';
COMMENT ON COLUMN "credit_payment_event"."bill_no" IS '借据号';
COMMENT ON COLUMN "credit_payment_event"."payload_data" IS '受控加密的原始报文';
COMMENT ON COLUMN "credit_payment_event"."payload_hash" IS '原始报文SHA-256';
COMMENT ON COLUMN "credit_payment_event"."signature_hash" IS '验签摘要，不含密钥';
COMMENT ON COLUMN "credit_payment_event"."verified_flag" IS '验签状态';
COMMENT ON COLUMN "credit_payment_event"."event_status" IS '渠道原始状态';
COMMENT ON COLUMN "credit_payment_event"."event_time" IS '渠道事件发生时间';
COMMENT ON COLUMN "credit_payment_event"."received_time" IS '接收时间';
COMMENT ON COLUMN "credit_payment_event"."processed_time" IS '处理完成时间';
COMMENT ON COLUMN "credit_payment_event"."status" IS 'RECEIVED/PROCESSING/PROCESSED/IGNORED_STALE/EXCEPTION';
COMMENT ON COLUMN "credit_payment_event"."ownership" IS 'NEW/LEGACY/UNKNOWN';
COMMENT ON COLUMN "credit_payment_event"."payment_order_id" IS '命中的支付交易ID';
COMMENT ON COLUMN "credit_payment_event"."error_code" IS '异常分类';
COMMENT ON COLUMN "credit_payment_event"."error_message" IS '脱敏异常摘要';
COMMENT ON COLUMN "credit_payment_event"."retry_count" IS '本地恢复次数';
COMMENT ON COLUMN "credit_payment_event"."version" IS '乐观锁版本';
COMMENT ON COLUMN "credit_payment_event"."del_flag" IS '删除标志';
CREATE UNIQUE INDEX "uk_credit_payment_event_id" ON "credit_payment_event" ("channel", "event_id");
CREATE INDEX "idx_credit_payment_event_order" ON "credit_payment_event" ("payment_order_id", "received_time");
CREATE INDEX "idx_credit_payment_event_recovery" ON "credit_payment_event" ("status", "received_time");
CREATE UNIQUE INDEX "uk_credit_payment_event_nonce" ON "credit_payment_event" ("channel", "merchant_id", "nonce");
CREATE TABLE "credit_payment_order" (
  "payment_order_id" bigint NOT NULL,
  "payment_no" varchar(64) NOT NULL,
  "payment_type" varchar(32) NOT NULL,
  "business_request_no" varchar(128) NOT NULL,
  "business_no" varchar(128) NOT NULL,
  "business_id" bigint DEFAULT NULL,
  "customer_id" bigint DEFAULT NULL,
  "credit_contract_id" bigint DEFAULT NULL,
  "loan_apply_id" bigint DEFAULT NULL,
  "loan_contract_id" bigint DEFAULT NULL,
  "repay_apply_id" bigint DEFAULT NULL,
  "period_no" integer DEFAULT NULL,
  "mall_order_no" varchar(64) DEFAULT NULL,
  "amount" numeric(18,2) NOT NULL,
  "currency" varchar(8) NOT NULL,
  "received_amount" numeric(18,2) DEFAULT NULL,
  "fee_amount" numeric(18,2) DEFAULT NULL,
  "tax_amount" numeric(18,2) DEFAULT NULL,
  "channel" varchar(32) NOT NULL,
  "provider" varchar(32) NOT NULL,
  "merchant_id" varchar(64) NOT NULL,
  "pay_url" varchar(1000) DEFAULT NULL,
  "payment_instruction" varchar(2000) DEFAULT NULL,
  "reference_no" varchar(128) DEFAULT NULL,
  "valid_until" timestamp(3) DEFAULT NULL,
  "status" varchar(24) NOT NULL,
  "channel_result" varchar(24) NOT NULL DEFAULT 'NONE',
  "final_flag" char(1) NOT NULL DEFAULT 'N',
  "channel_trade_no" varchar(128) DEFAULT NULL,
  "failure_code" varchar(64) DEFAULT NULL,
  "failure_message" varchar(500) DEFAULT NULL,
  "local_posting_status" varchar(24) NOT NULL DEFAULT 'NONE',
  "posting_error" varchar(500) DEFAULT NULL,
  "manual_review_status" varchar(24) NOT NULL DEFAULT 'NONE',
  "manual_reviewed_by" varchar(64) DEFAULT NULL,
  "manual_reviewed_time" timestamp(3) DEFAULT NULL,
  "manual_review_reason" varchar(500) DEFAULT NULL,
  "recovery_count" integer NOT NULL DEFAULT 0,
  "last_recovery_time" timestamp(3) DEFAULT NULL,
  "next_recovery_time" timestamp(3) DEFAULT NULL,
  "accepted_time" timestamp(3) DEFAULT NULL,
  "final_time" timestamp(3) DEFAULT NULL,
  "posted_time" timestamp(3) DEFAULT NULL,
  "retry_of_order_id" bigint DEFAULT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(3) DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(3) DEFAULT NULL,
  PRIMARY KEY ("payment_order_id")
);
COMMENT ON TABLE "credit_payment_order" IS '首付、放款、还款统一支付交易';
COMMENT ON COLUMN "credit_payment_order"."payment_order_id" IS '支付交易ID';
COMMENT ON COLUMN "credit_payment_order"."payment_no" IS '对外支付单号';
COMMENT ON COLUMN "credit_payment_order"."payment_type" IS 'DOWN_PAYMENT/DISBURSEMENT/REPAYMENT';
COMMENT ON COLUMN "credit_payment_order"."business_request_no" IS '业务类型内稳定请求号';
COMMENT ON COLUMN "credit_payment_order"."business_no" IS '订单号/用信申请号/还款申请号';
COMMENT ON COLUMN "credit_payment_order"."business_id" IS '业务记录ID';
COMMENT ON COLUMN "credit_payment_order"."customer_id" IS '客户ID';
COMMENT ON COLUMN "credit_payment_order"."credit_contract_id" IS '授信合同ID';
COMMENT ON COLUMN "credit_payment_order"."loan_apply_id" IS '用信申请ID';
COMMENT ON COLUMN "credit_payment_order"."loan_contract_id" IS '借据ID';
COMMENT ON COLUMN "credit_payment_order"."repay_apply_id" IS '还款申请ID';
COMMENT ON COLUMN "credit_payment_order"."period_no" IS '还款期次';
COMMENT ON COLUMN "credit_payment_order"."mall_order_no" IS '商城订单号';
COMMENT ON COLUMN "credit_payment_order"."amount" IS '业务应付/应放金额';
COMMENT ON COLUMN "credit_payment_order"."currency" IS 'ISO 4217币种';
COMMENT ON COLUMN "credit_payment_order"."received_amount" IS '渠道确认实收/实付金额';
COMMENT ON COLUMN "credit_payment_order"."fee_amount" IS '手续费';
COMMENT ON COLUMN "credit_payment_order"."tax_amount" IS '税费IVA';
COMMENT ON COLUMN "credit_payment_order"."channel" IS 'SPEI/OXXO/CARD/PAY_PAGE';
COMMENT ON COLUMN "credit_payment_order"."provider" IS '渠道适配器编码';
COMMENT ON COLUMN "credit_payment_order"."merchant_id" IS '渠道商户号';
COMMENT ON COLUMN "credit_payment_order"."pay_url" IS '经批准的支付页地址';
COMMENT ON COLUMN "credit_payment_order"."payment_instruction" IS '脱敏支付指令';
COMMENT ON COLUMN "credit_payment_order"."reference_no" IS 'OXXO/SPEI参考号';
COMMENT ON COLUMN "credit_payment_order"."valid_until" IS '支付指令有效期';
COMMENT ON COLUMN "credit_payment_order"."status" IS 'CREATED/WAIT_PAY/PROCESSING/UNKNOWN/RECOVERING/SUCCESS/FAILED/EXPIRED';
COMMENT ON COLUMN "credit_payment_order"."channel_result" IS 'NONE/PROCESSING/SUCCESS/FAILED/EXPIRED';
COMMENT ON COLUMN "credit_payment_order"."final_flag" IS '渠道最终结论(Y/N)';
COMMENT ON COLUMN "credit_payment_order"."channel_trade_no" IS '渠道交易/流水号';
COMMENT ON COLUMN "credit_payment_order"."failure_code" IS '脱敏失败码';
COMMENT ON COLUMN "credit_payment_order"."failure_message" IS '脱敏失败摘要';
COMMENT ON COLUMN "credit_payment_order"."local_posting_status" IS 'NONE/PENDING/PROCESSING/POSTED/FAILED';
COMMENT ON COLUMN "credit_payment_order"."posting_error" IS '本地账务/核销/交付失败摘要';
COMMENT ON COLUMN "credit_payment_order"."manual_review_status" IS '人工核对状态(NONE/RESOLVED)';
COMMENT ON COLUMN "credit_payment_order"."manual_reviewed_by" IS '人工核对操作人';
COMMENT ON COLUMN "credit_payment_order"."manual_reviewed_time" IS '人工核对时间';
COMMENT ON COLUMN "credit_payment_order"."manual_review_reason" IS '人工核对原因摘要';
COMMENT ON COLUMN "credit_payment_order"."recovery_count" IS '查单恢复次数';
COMMENT ON COLUMN "credit_payment_order"."last_recovery_time" IS '最近查单时间';
COMMENT ON COLUMN "credit_payment_order"."next_recovery_time" IS '下次查单时间';
COMMENT ON COLUMN "credit_payment_order"."accepted_time" IS '渠道受理时间';
COMMENT ON COLUMN "credit_payment_order"."final_time" IS '渠道最终时间';
COMMENT ON COLUMN "credit_payment_order"."posted_time" IS '本地联动完成时间';
COMMENT ON COLUMN "credit_payment_order"."retry_of_order_id" IS '受控重试关联的原支付交易ID';
COMMENT ON COLUMN "credit_payment_order"."version" IS '乐观锁版本';
COMMENT ON COLUMN "credit_payment_order"."remark" IS '备注';
COMMENT ON COLUMN "credit_payment_order"."del_flag" IS '删除标志(0存在 1删除)';
COMMENT ON COLUMN "credit_payment_order"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_payment_order"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_payment_order"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_payment_order"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_payment_order"."update_time" IS '更新时间';
CREATE UNIQUE INDEX "uk_credit_payment_no" ON "credit_payment_order" ("payment_no");
CREATE INDEX "idx_credit_payment_loan" ON "credit_payment_order" ("loan_contract_id", "repay_apply_id");
CREATE INDEX "idx_credit_payment_business" ON "credit_payment_order" ("payment_type", "business_no");
CREATE UNIQUE INDEX "uk_credit_payment_business_request" ON "credit_payment_order" ("payment_type", "business_request_no");
CREATE INDEX "idx_credit_payment_recovery" ON "credit_payment_order" ("status", "next_recovery_time");
CREATE UNIQUE INDEX "uk_credit_payment_channel_trade" ON "credit_payment_order" ("channel", "merchant_id", "channel_trade_no");
CREATE TABLE "credit_payment_recon_action" (
  "action_id" bigint NOT NULL,
  "diff_id" bigint NOT NULL,
  "action_type" varchar(32) NOT NULL,
  "operator_id" varchar(64) NOT NULL,
  "operator_role" varchar(64) NOT NULL,
  "request_id" varchar(128) NOT NULL,
  "detail" varchar(1000) DEFAULT NULL,
  "result" varchar(32) NOT NULL,
  "action_time" timestamp(3) NOT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(3) DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(3) DEFAULT NULL,
  PRIMARY KEY ("action_id")
);
COMMENT ON TABLE "credit_payment_recon_action" IS '支付对账人工处理不可变审计';
COMMENT ON COLUMN "credit_payment_recon_action"."action_id" IS '审计动作ID';
COMMENT ON COLUMN "credit_payment_recon_action"."diff_id" IS '差异ID';
COMMENT ON COLUMN "credit_payment_recon_action"."action_type" IS 'COMPARE/REQUEST_RECOVERY/APPROVE/REJECT/EXECUTE';
COMMENT ON COLUMN "credit_payment_recon_action"."operator_id" IS '操作人';
COMMENT ON COLUMN "credit_payment_recon_action"."operator_role" IS '操作角色/权限';
COMMENT ON COLUMN "credit_payment_recon_action"."request_id" IS '幂等操作命令号';
COMMENT ON COLUMN "credit_payment_recon_action"."detail" IS '脱敏核对/恢复摘要';
COMMENT ON COLUMN "credit_payment_recon_action"."result" IS '动作结果';
COMMENT ON COLUMN "credit_payment_recon_action"."action_time" IS '操作时间';
CREATE UNIQUE INDEX "uk_credit_payment_recon_action_request" ON "credit_payment_recon_action" ("request_id");
CREATE INDEX "idx_credit_payment_recon_action_diff" ON "credit_payment_recon_action" ("diff_id", "action_time");
CREATE TABLE "credit_payment_recon_batch" (
  "batch_id" bigint NOT NULL,
  "batch_no" varchar(80) NOT NULL,
  "channel" varchar(32) NOT NULL,
  "provider" varchar(32) NOT NULL,
  "merchant_id" varchar(64) NOT NULL,
  "business_date" date NOT NULL,
  "timezone" varchar(64) NOT NULL,
  "payment_type" varchar(32) NOT NULL,
  "status" varchar(24) NOT NULL,
  "channel_file_ref" varchar(500) DEFAULT NULL,
  "channel_version" varchar(128) DEFAULT NULL,
  "local_snapshot_hash" char(64) DEFAULT NULL,
  "channel_snapshot_hash" char(64) DEFAULT NULL,
  "local_count" integer NOT NULL DEFAULT 0,
  "channel_count" integer NOT NULL DEFAULT 0,
  "matched_count" integer NOT NULL DEFAULT 0,
  "diff_count" integer NOT NULL DEFAULT 0,
  "unresolved_count" integer NOT NULL DEFAULT 0,
  "started_time" timestamp(3) NOT NULL,
  "completed_time" timestamp(3) DEFAULT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "error_message" varchar(500) DEFAULT NULL,
  "remark" varchar(500) DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(3) DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(3) DEFAULT NULL,
  PRIMARY KEY ("batch_id")
);
COMMENT ON TABLE "credit_payment_recon_batch" IS '按业务时区/商户/类型冻结口径的支付对账批次';
COMMENT ON COLUMN "credit_payment_recon_batch"."batch_id" IS '对账批次ID';
COMMENT ON COLUMN "credit_payment_recon_batch"."batch_no" IS '对账批次号';
COMMENT ON COLUMN "credit_payment_recon_batch"."channel" IS '渠道';
COMMENT ON COLUMN "credit_payment_recon_batch"."provider" IS '适配器编码';
COMMENT ON COLUMN "credit_payment_recon_batch"."merchant_id" IS '商户号';
COMMENT ON COLUMN "credit_payment_recon_batch"."business_date" IS '批准业务时区业务日';
COMMENT ON COLUMN "credit_payment_recon_batch"."timezone" IS '业务时区IANA标识';
COMMENT ON COLUMN "credit_payment_recon_batch"."payment_type" IS '交易类型';
COMMENT ON COLUMN "credit_payment_recon_batch"."status" IS 'RUNNING/READY_FOR_REVIEW/COMPLETED/FAILED';
COMMENT ON COLUMN "credit_payment_recon_batch"."channel_file_ref" IS '渠道文件受控引用';
COMMENT ON COLUMN "credit_payment_recon_batch"."channel_version" IS '渠道查询/文件版本';
COMMENT ON COLUMN "credit_payment_recon_batch"."local_snapshot_hash" IS '本地快照SHA-256';
COMMENT ON COLUMN "credit_payment_recon_batch"."channel_snapshot_hash" IS '渠道快照SHA-256';
COMMENT ON COLUMN "credit_payment_recon_batch"."local_count" IS '本地记录数';
COMMENT ON COLUMN "credit_payment_recon_batch"."channel_count" IS '渠道记录数';
COMMENT ON COLUMN "credit_payment_recon_batch"."matched_count" IS '匹配数';
COMMENT ON COLUMN "credit_payment_recon_batch"."diff_count" IS '差异数';
COMMENT ON COLUMN "credit_payment_recon_batch"."unresolved_count" IS '未分类/未处理差异数';
COMMENT ON COLUMN "credit_payment_recon_batch"."started_time" IS '开始时间';
COMMENT ON COLUMN "credit_payment_recon_batch"."completed_time" IS '完成时间';
COMMENT ON COLUMN "credit_payment_recon_batch"."version" IS '乐观锁版本';
COMMENT ON COLUMN "credit_payment_recon_batch"."error_message" IS '失败摘要';
CREATE UNIQUE INDEX "uk_credit_payment_recon_batch_no" ON "credit_payment_recon_batch" ("batch_no");
CREATE INDEX "idx_credit_payment_recon_batch" ON "credit_payment_recon_batch" ("status", "business_date");
CREATE UNIQUE INDEX "uk_credit_payment_recon_scope" ON "credit_payment_recon_batch" ("channel", "merchant_id", "business_date", "timezone", "payment_type");
CREATE TABLE "credit_payment_recon_diff" (
  "diff_id" bigint NOT NULL,
  "batch_id" bigint NOT NULL,
  "payment_order_id" bigint DEFAULT NULL,
  "channel_trade_no" varchar(128) DEFAULT NULL,
  "channel_business_request_no" varchar(128) DEFAULT NULL,
  "diff_type" varchar(32) NOT NULL,
  "channel_status" varchar(64) DEFAULT NULL,
  "local_status" varchar(32) DEFAULT NULL,
  "local_amount" numeric(18,2) DEFAULT NULL,
  "channel_amount" numeric(18,2) DEFAULT NULL,
  "local_currency" varchar(8) DEFAULT NULL,
  "channel_currency" varchar(8) DEFAULT NULL,
  "local_merchant_id" varchar(64) DEFAULT NULL,
  "channel_merchant_id" varchar(64) DEFAULT NULL,
  "ownership" varchar(16) NOT NULL DEFAULT 'UNKNOWN',
  "evidence_json" text DEFAULT NULL,
  "status" varchar(24) NOT NULL,
  "resolution" varchar(1000) DEFAULT NULL,
  "requested_by" varchar(64) DEFAULT NULL,
  "approved_by" varchar(64) DEFAULT NULL,
  "recovery_request_id" varchar(128) DEFAULT NULL,
  "requested_time" timestamp(3) DEFAULT NULL,
  "approved_time" timestamp(3) DEFAULT NULL,
  "resolved_time" timestamp(3) DEFAULT NULL,
  "version" integer NOT NULL DEFAULT 0,
  "remark" varchar(500) DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(3) DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(3) DEFAULT NULL,
  PRIMARY KEY ("diff_id")
);
COMMENT ON TABLE "credit_payment_recon_diff" IS '支付对账差异与批准恢复状态';
COMMENT ON COLUMN "credit_payment_recon_diff"."diff_id" IS '差异ID';
COMMENT ON COLUMN "credit_payment_recon_diff"."batch_id" IS '对账批次ID';
COMMENT ON COLUMN "credit_payment_recon_diff"."payment_order_id" IS '本地支付交易ID';
COMMENT ON COLUMN "credit_payment_recon_diff"."channel_trade_no" IS '渠道流水号';
COMMENT ON COLUMN "credit_payment_recon_diff"."channel_business_request_no" IS '渠道商户订单号/业务请求号';
COMMENT ON COLUMN "credit_payment_recon_diff"."diff_type" IS 'LOCAL_MISSING/CHANNEL_MISSING/STATUS_MISMATCH/AMOUNT_MISMATCH/CURRENCY_MISMATCH/DUPLICATE_CHANNEL_TRADE/OWNERSHIP_ANOMALY/UNCLASSIFIED';
COMMENT ON COLUMN "credit_payment_recon_diff"."channel_status" IS '渠道状态';
COMMENT ON COLUMN "credit_payment_recon_diff"."local_status" IS '本地状态';
COMMENT ON COLUMN "credit_payment_recon_diff"."local_amount" IS '本地金额';
COMMENT ON COLUMN "credit_payment_recon_diff"."channel_amount" IS '渠道金额';
COMMENT ON COLUMN "credit_payment_recon_diff"."local_currency" IS '本地币种';
COMMENT ON COLUMN "credit_payment_recon_diff"."channel_currency" IS '渠道币种';
COMMENT ON COLUMN "credit_payment_recon_diff"."local_merchant_id" IS '本地商户';
COMMENT ON COLUMN "credit_payment_recon_diff"."channel_merchant_id" IS '渠道商户';
COMMENT ON COLUMN "credit_payment_recon_diff"."ownership" IS 'NEW/LEGACY/UNKNOWN';
COMMENT ON COLUMN "credit_payment_recon_diff"."evidence_json" IS '脱敏证据JSON';
COMMENT ON COLUMN "credit_payment_recon_diff"."status" IS 'OPEN/AUTO_RECOVERING/AUTO_RECOVERED/MANUAL_REQUIRED/APPROVED/RESOLVED/REJECTED';
COMMENT ON COLUMN "credit_payment_recon_diff"."resolution" IS '核对结论/处理结果';
COMMENT ON COLUMN "credit_payment_recon_diff"."requested_by" IS '发起恢复人员或AUTO';
COMMENT ON COLUMN "credit_payment_recon_diff"."approved_by" IS '复核批准人员(不得与申请人相同)';
COMMENT ON COLUMN "credit_payment_recon_diff"."recovery_request_id" IS '人工批准恢复命令号';
COMMENT ON COLUMN "credit_payment_recon_diff"."requested_time" IS '申请时间';
COMMENT ON COLUMN "credit_payment_recon_diff"."approved_time" IS '批准时间';
COMMENT ON COLUMN "credit_payment_recon_diff"."resolved_time" IS '恢复/核对完成时间';
COMMENT ON COLUMN "credit_payment_recon_diff"."version" IS '乐观锁版本';
CREATE INDEX "idx_credit_payment_recon_diff_recovery" ON "credit_payment_recon_diff" ("recovery_request_id");
CREATE INDEX "idx_credit_payment_recon_diff_batch" ON "credit_payment_recon_diff" ("batch_id", "status");
CREATE INDEX "idx_credit_payment_recon_diff_order" ON "credit_payment_recon_diff" ("payment_order_id", "channel_trade_no");
CREATE TABLE "credit_product" (
  "product_id" bigint NOT NULL,
  "product_code" varchar(64) NOT NULL,
  "product_name" varchar(128) DEFAULT '',
  "product_name_es" varchar(128) DEFAULT '',
  "product_type" varchar(32) DEFAULT '',
  "currency" char(3) DEFAULT 'MXN',
  "credit_mode" varchar(16) DEFAULT 'CYCLE',
  "min_amount" numeric(18,2) DEFAULT 0.00,
  "max_amount" numeric(18,2) DEFAULT 0.00,
  "min_term" integer DEFAULT 0,
  "max_term" integer DEFAULT 0,
  "term_unit" varchar(16) DEFAULT 'MONTH',
  "interest_rate" numeric(10,6) DEFAULT 0.000000,
  "cat_rate" numeric(10,6) DEFAULT 0.000000,
  "overdue_rate" numeric(10,6) DEFAULT 0.000000,
  "late_fee" numeric(18,2) DEFAULT 0.00,
  "tax_rate" numeric(10,6) DEFAULT 0.000000,
  "fee_rate" numeric(10,6) DEFAULT 0.000000,
  "repay_method" varchar(32) DEFAULT '',
  "support_channels" varchar(128) DEFAULT '',
  "grace_days" integer DEFAULT 0,
  "effective_date" timestamp,
  "expire_date" timestamp,
  "biz_status" varchar(32) DEFAULT 'DRAFT',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "risk_auto_grant" char(1) NOT NULL DEFAULT 'N',
  PRIMARY KEY ("product_id")
);
COMMENT ON TABLE "credit_product" IS '信贷产品配置表';
COMMENT ON COLUMN "credit_product"."product_id" IS '产品ID';
COMMENT ON COLUMN "credit_product"."product_code" IS '产品编码(唯一)';
COMMENT ON COLUMN "credit_product"."product_name" IS '产品名称(管理端)';
COMMENT ON COLUMN "credit_product"."product_name_es" IS '西班牙语产品名(面向客户)';
COMMENT ON COLUMN "credit_product"."product_type" IS '产品类型(CASH现金消费贷 INSTALLMENT消费分期 BUSINESS个人经营贷)';
COMMENT ON COLUMN "credit_product"."currency" IS '币种(默认MXN)';
COMMENT ON COLUMN "credit_product"."credit_mode" IS '额度模式(CYCLE循环 SINGLE单笔)';
COMMENT ON COLUMN "credit_product"."min_amount" IS '最小授信额度';
COMMENT ON COLUMN "credit_product"."max_amount" IS '最大授信额度';
COMMENT ON COLUMN "credit_product"."min_term" IS '最小期限(期数)';
COMMENT ON COLUMN "credit_product"."max_term" IS '最大期限(期数)';
COMMENT ON COLUMN "credit_product"."term_unit" IS '期限单位(MONTH月 DAY天)';
COMMENT ON COLUMN "credit_product"."interest_rate" IS '年利率(小数)';
COMMENT ON COLUMN "credit_product"."cat_rate" IS 'CAT总年化成本(墨西哥强制披露)';
COMMENT ON COLUMN "credit_product"."overdue_rate" IS '逾期罚息年利率';
COMMENT ON COLUMN "credit_product"."late_fee" IS '滞纳金(固定)';
COMMENT ON COLUMN "credit_product"."tax_rate" IS '税率(IVA增值税)';
COMMENT ON COLUMN "credit_product"."fee_rate" IS '服务/手续费率';
COMMENT ON COLUMN "credit_product"."repay_method" IS '还款方式(EQUAL_INSTALLMENT等额本息 EQUAL_PRINCIPAL等额本金 INTEREST_FIRST先息后本 DAILY随借随还)';
COMMENT ON COLUMN "credit_product"."support_channels" IS '支持还款渠道(SPEI/OXXO/CARD,逗号分隔)';
COMMENT ON COLUMN "credit_product"."grace_days" IS '宽限期(天)';
COMMENT ON COLUMN "credit_product"."effective_date" IS '产品生效日';
COMMENT ON COLUMN "credit_product"."expire_date" IS '产品失效日';
COMMENT ON COLUMN "credit_product"."biz_status" IS '产品状态(DRAFT草稿 ON_SHELF上架 OFF_SHELF下架 ARCHIVED归档)';
COMMENT ON COLUMN "credit_product"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_product"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_product"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_product"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_product"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_product"."remark" IS '备注';
COMMENT ON COLUMN "credit_product"."del_flag" IS '删除标志(0存在 1删除)';
COMMENT ON COLUMN "credit_product"."risk_auto_grant" IS '最终风险通过后允许自动授信生效(Y/N)';
CREATE UNIQUE INDEX "uk_credit_product_code" ON "credit_product" ("product_code");
CREATE TABLE "credit_risk_action" (
  "credit_action_id" bigint NOT NULL,
  "action_request_id" varchar(64) NOT NULL,
  "action_type" varchar(32) NOT NULL,
  "alert_id" bigint DEFAULT NULL,
  "request_payload" text NOT NULL,
  "request_hash" varchar(64) NOT NULL,
  "receipt_no" varchar(64) NOT NULL,
  "action_status" varchar(32) NOT NULL,
  "response_payload" text,
  "reject_reason" varchar(1000) DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp(3) DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp(3) DEFAULT NULL,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("credit_action_id")
);
COMMENT ON TABLE "credit_risk_action" IS 'credit风险处置幂等执行及回执表';
COMMENT ON COLUMN "credit_risk_action"."credit_action_id" IS 'credit处置记录ID';
COMMENT ON COLUMN "credit_risk_action"."action_request_id" IS 'risk处置请求编号(唯一)';
COMMENT ON COLUMN "credit_risk_action"."action_type" IS '处置类型';
COMMENT ON COLUMN "credit_risk_action"."alert_id" IS 'risk预警关联ID';
COMMENT ON COLUMN "credit_risk_action"."request_payload" IS '固定处置命令JSON';
COMMENT ON COLUMN "credit_risk_action"."request_hash" IS '处置命令SHA-256';
COMMENT ON COLUMN "credit_risk_action"."receipt_no" IS 'credit回执编号';
COMMENT ON COLUMN "credit_risk_action"."action_status" IS '回执状态(PROCESSING/SUCCESS/REJECTED/FAILED)';
COMMENT ON COLUMN "credit_risk_action"."response_payload" IS '完整回执JSON';
COMMENT ON COLUMN "credit_risk_action"."reject_reason" IS '业务拒绝原因';
COMMENT ON COLUMN "credit_risk_action"."create_dept" IS '创建部门';
COMMENT ON COLUMN "credit_risk_action"."create_by" IS '创建者';
COMMENT ON COLUMN "credit_risk_action"."create_time" IS '创建时间';
COMMENT ON COLUMN "credit_risk_action"."update_by" IS '更新者';
COMMENT ON COLUMN "credit_risk_action"."update_time" IS '更新时间';
COMMENT ON COLUMN "credit_risk_action"."remark" IS '备注';
COMMENT ON COLUMN "credit_risk_action"."del_flag" IS '删除标志(0存在 1删除)';
CREATE UNIQUE INDEX "uk_credit_risk_action_request" ON "credit_risk_action" ("action_request_id");
CREATE INDEX "idx_credit_risk_action_alert" ON "credit_risk_action" ("alert_id");
CREATE UNIQUE INDEX "uk_credit_risk_action_receipt" ON "credit_risk_action" ("receipt_no");
CREATE TABLE "customer_info" (
  "customer_id" bigint NOT NULL,
  "document_type" varchar(16) DEFAULT '',
  "document_number" varchar(64) DEFAULT '',
  "customer_name" varchar(128) DEFAULT '',
  "curp" varchar(18) DEFAULT '',
  "rfc" varchar(13) DEFAULT '',
  "ine" varchar(20) DEFAULT '',
  "gender" char(1) DEFAULT '2',
  "birthday" timestamp,
  "nationality" varchar(32) DEFAULT '',
  "birth_state" varchar(64) DEFAULT '',
  "marital_status" varchar(16) DEFAULT '',
  "dependents" integer DEFAULT 0,
  "education_level" varchar(32) DEFAULT '',
  "mobile" varchar(20) DEFAULT '',
  "email" varchar(64) DEFAULT '',
  "lang" varchar(8) DEFAULT 'es',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("customer_id")
);
COMMENT ON TABLE "customer_info" IS '自然人客户主档表(稳定)';
COMMENT ON COLUMN "customer_info"."customer_id" IS '自然人客户ID';
COMMENT ON COLUMN "customer_info"."document_type" IS '证件类型(INE/CURP/RFC/PASSPORT/NSS)';
COMMENT ON COLUMN "customer_info"."document_number" IS '证件号码(自然人唯一标识,加密)';
COMMENT ON COLUMN "customer_info"."customer_name" IS '客户姓名(脱敏)';
COMMENT ON COLUMN "customer_info"."curp" IS 'CURP人口登记唯一码(加密)';
COMMENT ON COLUMN "customer_info"."rfc" IS 'RFC税号';
COMMENT ON COLUMN "customer_info"."ine" IS 'INE选举身份证号';
COMMENT ON COLUMN "customer_info"."gender" IS '性别(0男 1女 2未知)';
COMMENT ON COLUMN "customer_info"."birthday" IS '出生日期';
COMMENT ON COLUMN "customer_info"."nationality" IS '国籍';
COMMENT ON COLUMN "customer_info"."birth_state" IS '出生州';
COMMENT ON COLUMN "customer_info"."marital_status" IS '婚姻状况';
COMMENT ON COLUMN "customer_info"."dependents" IS '赡养人数';
COMMENT ON COLUMN "customer_info"."education_level" IS '学历';
COMMENT ON COLUMN "customer_info"."mobile" IS '手机号(含+52,加密)';
COMMENT ON COLUMN "customer_info"."email" IS '邮箱';
COMMENT ON COLUMN "customer_info"."lang" IS '语言偏好(es/en)';
COMMENT ON COLUMN "customer_info"."create_dept" IS '创建部门';
COMMENT ON COLUMN "customer_info"."create_by" IS '创建者';
COMMENT ON COLUMN "customer_info"."create_time" IS '创建时间';
COMMENT ON COLUMN "customer_info"."update_by" IS '更新者';
COMMENT ON COLUMN "customer_info"."update_time" IS '更新时间';
COMMENT ON COLUMN "customer_info"."remark" IS '备注';
COMMENT ON COLUMN "customer_info"."del_flag" IS '删除标志(0存在 1删除)';
CREATE UNIQUE INDEX "uk_customer_info_doc" ON "customer_info" ("document_number");
CREATE TABLE "flow_node_log" (
  "log_id" bigint NOT NULL,
  "chain_code" varchar(64) DEFAULT '',
  "biz_type" varchar(32) DEFAULT '',
  "biz_id" bigint DEFAULT NULL,
  "biz_no" varchar(64) DEFAULT '',
  "node_id" varchar(64) DEFAULT '',
  "node_name" varchar(128) DEFAULT '',
  "node_seq" integer DEFAULT 0,
  "node_status" varchar(16) DEFAULT '',
  "input_data" text,
  "output_data" text,
  "error_msg" varchar(1000) DEFAULT '',
  "cost_time" bigint DEFAULT 0,
  "start_time" timestamp,
  "end_time" timestamp,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("log_id")
);
COMMENT ON TABLE "flow_node_log" IS '流程节点执行记录表';
COMMENT ON COLUMN "flow_node_log"."log_id" IS '记录ID';
COMMENT ON COLUMN "flow_node_log"."chain_code" IS '流程链编码(credit_audit_chain等)';
COMMENT ON COLUMN "flow_node_log"."biz_type" IS '业务类型(CREDIT授信 LOAN用信 DISBURSE放款 REPAY还款 POSTLOAN贷后)';
COMMENT ON COLUMN "flow_node_log"."biz_id" IS '业务单据ID';
COMMENT ON COLUMN "flow_node_log"."biz_no" IS '业务单据号';
COMMENT ON COLUMN "flow_node_log"."node_id" IS '节点ID(component名)';
COMMENT ON COLUMN "flow_node_log"."node_name" IS '节点名称';
COMMENT ON COLUMN "flow_node_log"."node_seq" IS '节点执行顺序';
COMMENT ON COLUMN "flow_node_log"."node_status" IS '节点状态(SUCCESS成功 FAIL失败 SKIP跳过)';
COMMENT ON COLUMN "flow_node_log"."input_data" IS '入参快照(json)';
COMMENT ON COLUMN "flow_node_log"."output_data" IS '出参快照(json)';
COMMENT ON COLUMN "flow_node_log"."error_msg" IS '失败原因';
COMMENT ON COLUMN "flow_node_log"."cost_time" IS '耗时(毫秒)';
COMMENT ON COLUMN "flow_node_log"."start_time" IS '开始时间';
COMMENT ON COLUMN "flow_node_log"."end_time" IS '结束时间';
COMMENT ON COLUMN "flow_node_log"."create_dept" IS '创建部门';
COMMENT ON COLUMN "flow_node_log"."create_by" IS '创建者';
COMMENT ON COLUMN "flow_node_log"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_node_log"."update_by" IS '更新者';
COMMENT ON COLUMN "flow_node_log"."update_time" IS '更新时间';
COMMENT ON COLUMN "flow_node_log"."remark" IS '备注';
COMMENT ON COLUMN "flow_node_log"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_flow_node_log_chain" ON "flow_node_log" ("chain_code");
CREATE INDEX "idx_flow_node_log_biz" ON "flow_node_log" ("biz_type", "biz_no");
CREATE INDEX "idx_flow_node_log_biz_time" ON "flow_node_log" ("biz_type", "biz_no", "start_time");
CREATE TABLE "loan_apply" (
  "loan_apply_id" bigint NOT NULL,
  "apply_no" varchar(64) DEFAULT '',
  "credit_contract_id" bigint NOT NULL,
  "line_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "product_id" bigint NOT NULL,
  "loan_amount" numeric(18,2) DEFAULT 0.00,
  "currency" char(3) DEFAULT 'MXN',
  "loan_term" integer DEFAULT 0,
  "repay_method" varchar(32) DEFAULT '',
  "interest_rate" numeric(10,6) DEFAULT 0.000000,
  "purpose" varchar(255) DEFAULT '',
  "apply_channel" varchar(32) DEFAULT '',
  "device_id" varchar(128) DEFAULT '',
  "approver" varchar(64) DEFAULT '',
  "approve_time" timestamp,
  "approve_opinion" varchar(500) DEFAULT '',
  "partner_req_no" varchar(64) DEFAULT '',
  "process_status" varchar(32) DEFAULT 'PENDING',
  "biz_status" varchar(32) DEFAULT 'APPLYING',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "loan_request_id" varchar(64) DEFAULT NULL,
  "risk_decision_id" bigint DEFAULT NULL,
  "risk_score" integer DEFAULT NULL,
  "risk_result" varchar(32) DEFAULT NULL,
  "risk_process_status" varchar(32) DEFAULT NULL,
  "risk_final_flag" char(1) DEFAULT 'N',
  "risk_reason_summary" varchar(1000) DEFAULT NULL,
  "risk_snapshot" text DEFAULT NULL,
  "risk_snapshot_hash" varchar(64) DEFAULT '',
  "risk_snapshot_time" timestamp(3) DEFAULT NULL,
  "risk_decision_expire_time" timestamp(3) DEFAULT NULL,
  "approved_amount" numeric(18,2) DEFAULT NULL,
  "approved_term" integer DEFAULT NULL,
  "approved_rate" numeric(10,6) DEFAULT NULL,
  PRIMARY KEY ("loan_apply_id")
);
COMMENT ON TABLE "loan_apply" IS '用信申请表';
COMMENT ON COLUMN "loan_apply"."loan_apply_id" IS '用信申请ID';
COMMENT ON COLUMN "loan_apply"."apply_no" IS '用信申请编号';
COMMENT ON COLUMN "loan_apply"."credit_contract_id" IS '关联授信合同ID';
COMMENT ON COLUMN "loan_apply"."line_id" IS '额度账户ID';
COMMENT ON COLUMN "loan_apply"."customer_id" IS '客户ID';
COMMENT ON COLUMN "loan_apply"."product_id" IS '产品ID';
COMMENT ON COLUMN "loan_apply"."loan_amount" IS '借款金额';
COMMENT ON COLUMN "loan_apply"."currency" IS '币种';
COMMENT ON COLUMN "loan_apply"."loan_term" IS '借款期数';
COMMENT ON COLUMN "loan_apply"."repay_method" IS '还款方式';
COMMENT ON COLUMN "loan_apply"."interest_rate" IS '执行年利率';
COMMENT ON COLUMN "loan_apply"."purpose" IS '借款用途';
COMMENT ON COLUMN "loan_apply"."apply_channel" IS '进件渠道';
COMMENT ON COLUMN "loan_apply"."device_id" IS '设备指纹';
COMMENT ON COLUMN "loan_apply"."approver" IS '审批人';
COMMENT ON COLUMN "loan_apply"."approve_time" IS '审批时间';
COMMENT ON COLUMN "loan_apply"."approve_opinion" IS '审批意见';
COMMENT ON COLUMN "loan_apply"."partner_req_no" IS '合作方请求流水号';
COMMENT ON COLUMN "loan_apply"."process_status" IS '流程状态(PENDING待审批 PROCESSING审批中 SUCCESS成功 FAIL失败 CANCELED撤销)';
COMMENT ON COLUMN "loan_apply"."biz_status" IS '业务状态(APPLYING申请中 REJECTED已拒绝 TO_DISBURSE待放款 DISBURSED已放款 REPAYING还款中 SETTLED已结清 INVALID已失效)';
COMMENT ON COLUMN "loan_apply"."create_dept" IS '创建部门';
COMMENT ON COLUMN "loan_apply"."create_by" IS '创建者';
COMMENT ON COLUMN "loan_apply"."create_time" IS '创建时间';
COMMENT ON COLUMN "loan_apply"."update_by" IS '更新者';
COMMENT ON COLUMN "loan_apply"."update_time" IS '更新时间';
COMMENT ON COLUMN "loan_apply"."remark" IS '备注';
COMMENT ON COLUMN "loan_apply"."del_flag" IS '删除标志(0存在 1删除)';
COMMENT ON COLUMN "loan_apply"."loan_request_id" IS '用信请求编号(商城交付重试保持不变)';
COMMENT ON COLUMN "loan_apply"."risk_decision_id" IS '风险决策ID';
COMMENT ON COLUMN "loan_apply"."risk_score" IS '风险评分';
COMMENT ON COLUMN "loan_apply"."risk_result" IS '风险结果';
COMMENT ON COLUMN "loan_apply"."risk_process_status" IS '风险处理状态';
COMMENT ON COLUMN "loan_apply"."risk_final_flag" IS '风险最终结论标记(Y/N)';
COMMENT ON COLUMN "loan_apply"."risk_reason_summary" IS '必要风险原因摘要';
COMMENT ON COLUMN "loan_apply"."risk_snapshot" IS '风险决策开始时固定的用信快照(JSON)';
COMMENT ON COLUMN "loan_apply"."risk_snapshot_hash" IS '用信快照SHA-256';
COMMENT ON COLUMN "loan_apply"."risk_snapshot_time" IS '用信快照固定时间';
COMMENT ON COLUMN "loan_apply"."risk_decision_expire_time" IS '风险决策有效期截止时间';
COMMENT ON COLUMN "loan_apply"."approved_amount" IS '风险最终批准金额';
COMMENT ON COLUMN "loan_apply"."approved_term" IS '风险最终批准期限';
COMMENT ON COLUMN "loan_apply"."approved_rate" IS '风险最终批准利率';
CREATE INDEX "idx_loan_apply_no" ON "loan_apply" ("apply_no");
CREATE INDEX "idx_loan_apply_contract" ON "loan_apply" ("credit_contract_id");
CREATE INDEX "idx_loan_apply_customer" ON "loan_apply" ("customer_id");
CREATE UNIQUE INDEX "uk_loan_apply_request_id" ON "loan_apply" ("loan_request_id");
CREATE INDEX "idx_loan_apply_partner_req" ON "loan_apply" ("partner_req_no");
CREATE INDEX "idx_loan_apply_risk_decision" ON "loan_apply" ("risk_decision_id");
CREATE INDEX "idx_loan_apply_credit_contract" ON "loan_apply" ("credit_contract_id", "create_time");
CREATE INDEX "idx_loan_apply_risk_recovery" ON "loan_apply" ("biz_status", "process_status", "apply_no");
CREATE TABLE "loan_contract" (
  "loan_contract_id" bigint NOT NULL,
  "bill_no" varchar(64) NOT NULL,
  "contract_no" varchar(64) DEFAULT '',
  "credit_contract_id" bigint NOT NULL,
  "loan_apply_id" bigint NOT NULL,
  "line_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "product_id" bigint NOT NULL,
  "principal" numeric(18,2) DEFAULT 0.00,
  "currency" char(3) DEFAULT 'MXN',
  "interest_rate" numeric(10,6) DEFAULT 0.000000,
  "cat_rate" numeric(10,6) DEFAULT 0.000000,
  "repay_method" varchar(32) DEFAULT '',
  "loan_term" integer DEFAULT 0,
  "total_interest" numeric(18,2) DEFAULT 0.00,
  "total_tax" numeric(18,2) DEFAULT 0.00,
  "total_amount" numeric(18,2) DEFAULT 0.00,
  "disburse_time" timestamp,
  "disburse_clabe" varchar(18) DEFAULT '',
  "disburse_channel" varchar(32) DEFAULT '',
  "disburse_trans_no" varchar(64) DEFAULT '',
  "settle_time" timestamp,
  "partner_req_no" varchar(64) DEFAULT '',
  "process_status" varchar(32) DEFAULT 'DISBURSING',
  "biz_status" varchar(32) DEFAULT 'EFFECTIVE',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("loan_contract_id")
);
COMMENT ON TABLE "loan_contract" IS '用信合同表(借据)';
COMMENT ON COLUMN "loan_contract"."loan_contract_id" IS '用信合同ID';
COMMENT ON COLUMN "loan_contract"."bill_no" IS '借据编号(系统唯一,真正的借据号)';
COMMENT ON COLUMN "loan_contract"."contract_no" IS '借款合同上的标志编号(合同文本编号)';
COMMENT ON COLUMN "loan_contract"."credit_contract_id" IS '关联授信合同ID';
COMMENT ON COLUMN "loan_contract"."loan_apply_id" IS '关联用信申请ID';
COMMENT ON COLUMN "loan_contract"."line_id" IS '额度账户ID';
COMMENT ON COLUMN "loan_contract"."customer_id" IS '客户ID';
COMMENT ON COLUMN "loan_contract"."product_id" IS '产品ID';
COMMENT ON COLUMN "loan_contract"."principal" IS '放款本金';
COMMENT ON COLUMN "loan_contract"."currency" IS '币种';
COMMENT ON COLUMN "loan_contract"."interest_rate" IS '执行年利率';
COMMENT ON COLUMN "loan_contract"."cat_rate" IS 'CAT总年化成本';
COMMENT ON COLUMN "loan_contract"."repay_method" IS '还款方式';
COMMENT ON COLUMN "loan_contract"."loan_term" IS '借款期数';
COMMENT ON COLUMN "loan_contract"."total_interest" IS '总利息';
COMMENT ON COLUMN "loan_contract"."total_tax" IS '总税费(IVA)';
COMMENT ON COLUMN "loan_contract"."total_amount" IS '本息费合计';
COMMENT ON COLUMN "loan_contract"."disburse_time" IS '放款时间';
COMMENT ON COLUMN "loan_contract"."disburse_clabe" IS '放款CLABE账户';
COMMENT ON COLUMN "loan_contract"."disburse_channel" IS '放款渠道(SPEI)';
COMMENT ON COLUMN "loan_contract"."disburse_trans_no" IS '放款通道流水号(SPEI参考号)';
COMMENT ON COLUMN "loan_contract"."settle_time" IS '结清时间';
COMMENT ON COLUMN "loan_contract"."partner_req_no" IS '合作方请求流水号';
COMMENT ON COLUMN "loan_contract"."process_status" IS '放款流程状态(DISBURSING放款中 DISBURSED放款成功 DISBURSE_FAIL放款失败)';
COMMENT ON COLUMN "loan_contract"."biz_status" IS '合同状态(EFFECTIVE生效 REPAYING还款中 SETTLED结清 EARLY_SETTLED提前结清 OVERDUE逾期 TERMINATED终止)';
COMMENT ON COLUMN "loan_contract"."create_dept" IS '创建部门';
COMMENT ON COLUMN "loan_contract"."create_by" IS '创建者';
COMMENT ON COLUMN "loan_contract"."create_time" IS '创建时间';
COMMENT ON COLUMN "loan_contract"."update_by" IS '更新者';
COMMENT ON COLUMN "loan_contract"."update_time" IS '更新时间';
COMMENT ON COLUMN "loan_contract"."remark" IS '备注';
COMMENT ON COLUMN "loan_contract"."del_flag" IS '删除标志(0存在 1删除)';
CREATE UNIQUE INDEX "uk_loan_contract_bill_no" ON "loan_contract" ("bill_no");
CREATE INDEX "idx_loan_contract_credit" ON "loan_contract" ("credit_contract_id");
CREATE INDEX "idx_loan_contract_customer" ON "loan_contract" ("customer_id");
CREATE UNIQUE INDEX "uk_loan_contract_apply" ON "loan_contract" ("loan_apply_id");
CREATE TABLE "repay_apply" (
  "repay_apply_id" bigint NOT NULL,
  "apply_no" varchar(64) DEFAULT '',
  "loan_contract_id" bigint NOT NULL,
  "credit_contract_id" bigint NOT NULL,
  "customer_id" bigint NOT NULL,
  "repay_type" varchar(32) DEFAULT 'NORMAL',
  "repay_amount" numeric(18,2) DEFAULT 0.00,
  "currency" char(3) DEFAULT 'MXN',
  "pay_channel" varchar(32) DEFAULT '',
  "clabe" varchar(18) DEFAULT '',
  "oxxo_reference" varchar(32) DEFAULT '',
  "payment_trans_no" varchar(128) DEFAULT NULL,
  "repay_time" timestamp,
  "verify_time" timestamp,
  "partner_req_no" varchar(64) DEFAULT '',
  "process_status" varchar(32) DEFAULT 'PENDING',
  "biz_status" varchar(32) DEFAULT 'TO_VERIFY',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "period_no" integer DEFAULT NULL,
  PRIMARY KEY ("repay_apply_id")
);
COMMENT ON TABLE "repay_apply" IS '还款申请表';
COMMENT ON COLUMN "repay_apply"."repay_apply_id" IS '还款申请ID';
COMMENT ON COLUMN "repay_apply"."apply_no" IS '还款申请编号';
COMMENT ON COLUMN "repay_apply"."loan_contract_id" IS '关联用信合同ID(借据)';
COMMENT ON COLUMN "repay_apply"."credit_contract_id" IS '关联授信合同ID';
COMMENT ON COLUMN "repay_apply"."customer_id" IS '客户ID';
COMMENT ON COLUMN "repay_apply"."repay_type" IS '还款类型(NORMAL按期 PARTIAL部分提前 EARLY提前结清 OVERDUE逾期还款)';
COMMENT ON COLUMN "repay_apply"."repay_amount" IS '还款金额';
COMMENT ON COLUMN "repay_apply"."currency" IS '币种';
COMMENT ON COLUMN "repay_apply"."pay_channel" IS '还款渠道(SPEI转账 OXXO现金 CARD卡扣 DOMICILIACION自动扣款)';
COMMENT ON COLUMN "repay_apply"."clabe" IS '扣款CLABE(卡扣时)';
COMMENT ON COLUMN "repay_apply"."oxxo_reference" IS 'OXXO参考号(OXXO还款)';
COMMENT ON COLUMN "repay_apply"."payment_trans_no" IS '支付通道扣款流水号';
COMMENT ON COLUMN "repay_apply"."repay_time" IS '申请时间';
COMMENT ON COLUMN "repay_apply"."verify_time" IS '核销时间';
COMMENT ON COLUMN "repay_apply"."partner_req_no" IS '合作方请求流水号';
COMMENT ON COLUMN "repay_apply"."process_status" IS '扣款流程状态(PENDING待扣款 PROCESSING扣款中 SUCCESS成功 FAIL失败)';
COMMENT ON COLUMN "repay_apply"."biz_status" IS '核销状态(TO_VERIFY待核销 VERIFIED已核销 REVERSED已冲正)';
COMMENT ON COLUMN "repay_apply"."create_dept" IS '创建部门';
COMMENT ON COLUMN "repay_apply"."create_by" IS '创建者';
COMMENT ON COLUMN "repay_apply"."create_time" IS '创建时间';
COMMENT ON COLUMN "repay_apply"."update_by" IS '更新者';
COMMENT ON COLUMN "repay_apply"."update_time" IS '更新时间';
COMMENT ON COLUMN "repay_apply"."remark" IS '备注';
COMMENT ON COLUMN "repay_apply"."del_flag" IS '删除标志(0存在 1删除)';
COMMENT ON COLUMN "repay_apply"."period_no" IS '指定核销期次(空表示按顺序冲销)';
CREATE INDEX "idx_repay_apply_no" ON "repay_apply" ("apply_no");
CREATE INDEX "idx_repay_apply_credit" ON "repay_apply" ("credit_contract_id");
CREATE INDEX "idx_repay_apply_loan" ON "repay_apply" ("loan_contract_id");
CREATE INDEX "idx_repay_apply_partner_req" ON "repay_apply" ("partner_req_no");
CREATE INDEX "idx_repay_apply_loan_contract" ON "repay_apply" ("loan_contract_id", "create_time");
CREATE TABLE "repay_record" (
  "record_id" bigint NOT NULL,
  "repay_apply_id" bigint NOT NULL,
  "loan_contract_id" bigint NOT NULL,
  "credit_contract_id" bigint NOT NULL,
  "schedule_id" bigint DEFAULT NULL,
  "customer_id" bigint NOT NULL,
  "amount" numeric(18,2) DEFAULT 0.00,
  "currency" char(3) DEFAULT 'MXN',
  "principal_amount" numeric(18,2) DEFAULT 0.00,
  "interest_amount" numeric(18,2) DEFAULT 0.00,
  "fee_amount" numeric(18,2) DEFAULT 0.00,
  "tax_amount" numeric(18,2) DEFAULT 0.00,
  "overdue_amount" numeric(18,2) DEFAULT 0.00,
  "pay_channel" varchar(32) DEFAULT '',
  "trans_no" varchar(64) DEFAULT '',
  "repay_time" timestamp,
  "partner_req_no" varchar(64) DEFAULT '',
  "biz_status" varchar(32) DEFAULT 'SUCCESS',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("record_id")
);
COMMENT ON TABLE "repay_record" IS '还款流水表';
COMMENT ON COLUMN "repay_record"."record_id" IS '还款流水ID';
COMMENT ON COLUMN "repay_record"."repay_apply_id" IS '关联还款申请ID';
COMMENT ON COLUMN "repay_record"."loan_contract_id" IS '关联用信合同ID(借据)';
COMMENT ON COLUMN "repay_record"."credit_contract_id" IS '关联授信合同ID';
COMMENT ON COLUMN "repay_record"."schedule_id" IS '关联还款计划ID(逐期核销)';
COMMENT ON COLUMN "repay_record"."customer_id" IS '客户ID';
COMMENT ON COLUMN "repay_record"."amount" IS '还款总额';
COMMENT ON COLUMN "repay_record"."currency" IS '币种';
COMMENT ON COLUMN "repay_record"."principal_amount" IS '核销本金';
COMMENT ON COLUMN "repay_record"."interest_amount" IS '核销利息';
COMMENT ON COLUMN "repay_record"."fee_amount" IS '核销费用';
COMMENT ON COLUMN "repay_record"."tax_amount" IS '核销税费';
COMMENT ON COLUMN "repay_record"."overdue_amount" IS '核销罚息';
COMMENT ON COLUMN "repay_record"."pay_channel" IS '还款渠道';
COMMENT ON COLUMN "repay_record"."trans_no" IS '通道流水号(SPEI/OXXO)';
COMMENT ON COLUMN "repay_record"."repay_time" IS '还款时间';
COMMENT ON COLUMN "repay_record"."partner_req_no" IS '合作方请求流水号';
COMMENT ON COLUMN "repay_record"."biz_status" IS '流水状态(SUCCESS成功 REVERSED已冲正)';
COMMENT ON COLUMN "repay_record"."create_dept" IS '创建部门';
COMMENT ON COLUMN "repay_record"."create_by" IS '创建者';
COMMENT ON COLUMN "repay_record"."create_time" IS '创建时间';
COMMENT ON COLUMN "repay_record"."update_by" IS '更新者';
COMMENT ON COLUMN "repay_record"."update_time" IS '更新时间';
COMMENT ON COLUMN "repay_record"."remark" IS '备注';
COMMENT ON COLUMN "repay_record"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_repay_record_credit" ON "repay_record" ("credit_contract_id");
CREATE INDEX "idx_repay_record_loan" ON "repay_record" ("loan_contract_id");
CREATE INDEX "idx_repay_record_apply" ON "repay_record" ("repay_apply_id");
CREATE TABLE "repay_schedule" (
  "schedule_id" bigint NOT NULL,
  "loan_contract_id" bigint NOT NULL,
  "credit_contract_id" bigint NOT NULL,
  "period" integer DEFAULT 0,
  "due_date" timestamp,
  "principal" numeric(18,2) DEFAULT 0.00,
  "interest" numeric(18,2) DEFAULT 0.00,
  "fee" numeric(18,2) DEFAULT 0.00,
  "tax" numeric(18,2) DEFAULT 0.00,
  "overdue_fee" numeric(18,2) DEFAULT 0.00,
  "paid_principal" numeric(18,2) DEFAULT 0.00,
  "paid_interest" numeric(18,2) DEFAULT 0.00,
  "paid_fee" numeric(18,2) DEFAULT 0.00,
  "paid_tax" numeric(18,2) DEFAULT 0.00,
  "remain_amount" numeric(18,2) DEFAULT 0.00,
  "oxxo_reference" varchar(32) DEFAULT '',
  "settle_date" timestamp,
  "partner_req_no" varchar(64) DEFAULT '',
  "biz_status" varchar(32) DEFAULT 'NOT_DUE',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("schedule_id")
);
COMMENT ON TABLE "repay_schedule" IS '还款计划表';
COMMENT ON COLUMN "repay_schedule"."schedule_id" IS '还款计划ID';
COMMENT ON COLUMN "repay_schedule"."loan_contract_id" IS '关联用信合同ID(借据)';
COMMENT ON COLUMN "repay_schedule"."credit_contract_id" IS '关联授信合同ID';
COMMENT ON COLUMN "repay_schedule"."period" IS '期次';
COMMENT ON COLUMN "repay_schedule"."due_date" IS '应还日期';
COMMENT ON COLUMN "repay_schedule"."principal" IS '应还本金';
COMMENT ON COLUMN "repay_schedule"."interest" IS '应还利息';
COMMENT ON COLUMN "repay_schedule"."fee" IS '应还费用';
COMMENT ON COLUMN "repay_schedule"."tax" IS '应还税费(IVA)';
COMMENT ON COLUMN "repay_schedule"."overdue_fee" IS '罚息/滞纳金';
COMMENT ON COLUMN "repay_schedule"."paid_principal" IS '已还本金';
COMMENT ON COLUMN "repay_schedule"."paid_interest" IS '已还利息';
COMMENT ON COLUMN "repay_schedule"."paid_fee" IS '已还费用';
COMMENT ON COLUMN "repay_schedule"."paid_tax" IS '已还税费';
COMMENT ON COLUMN "repay_schedule"."remain_amount" IS '剩余应还';
COMMENT ON COLUMN "repay_schedule"."oxxo_reference" IS '本期OXXO付款参考号';
COMMENT ON COLUMN "repay_schedule"."settle_date" IS '实际结清日';
COMMENT ON COLUMN "repay_schedule"."partner_req_no" IS '合作方请求流水号';
COMMENT ON COLUMN "repay_schedule"."biz_status" IS '计划状态(NOT_DUE未到期 DUE待还款 PARTIAL部分还款 PAID已还清 OVERDUE逾期)';
COMMENT ON COLUMN "repay_schedule"."create_dept" IS '创建部门';
COMMENT ON COLUMN "repay_schedule"."create_by" IS '创建者';
COMMENT ON COLUMN "repay_schedule"."create_time" IS '创建时间';
COMMENT ON COLUMN "repay_schedule"."update_by" IS '更新者';
COMMENT ON COLUMN "repay_schedule"."update_time" IS '更新时间';
COMMENT ON COLUMN "repay_schedule"."remark" IS '备注';
COMMENT ON COLUMN "repay_schedule"."del_flag" IS '删除标志(0存在 1删除)';
CREATE INDEX "idx_repay_schedule_credit" ON "repay_schedule" ("credit_contract_id");
CREATE INDEX "idx_repay_schedule_loan" ON "repay_schedule" ("loan_contract_id");
CREATE INDEX "idx_repay_schedule_due_status" ON "repay_schedule" ("biz_status", "due_date");
CREATE INDEX "idx_repay_schedule_loan_period" ON "repay_schedule" ("loan_contract_id", "period");
COMMIT;

-- 3. ON UPDATE timestamp triggers
DROP FUNCTION IF EXISTS "folypay_set_update_time"() CASCADE;
CREATE FUNCTION "folypay_set_update_time"() RETURNS TRIGGER AS $$
BEGIN
    NEW."update_time" := CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER "trg_credit_identity_callback_event_update_time" BEFORE UPDATE ON "credit_identity_callback_event"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();
CREATE TRIGGER "trg_credit_identity_verification_update_time" BEFORE UPDATE ON "credit_identity_verification"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();
CREATE TRIGGER "trg_credit_installment_command_update_time" BEFORE UPDATE ON "credit_installment_command"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();
CREATE TRIGGER "trg_credit_installment_intake_update_time" BEFORE UPDATE ON "credit_installment_intake"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();
CREATE TRIGGER "trg_credit_installment_supplement_update_time" BEFORE UPDATE ON "credit_installment_supplement"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_update_time"();

-- ----------------------------
-- Risk control enhancement schema (incremental merged)
-- ----------------------------
alter table if exists "credit_product" add column if not exists "current_risk_config_id" bigint default null;
alter table if exists "collection_record" add column if not exists "case_id" bigint default null;
alter table if exists "collection_record" add column if not exists "structured_result" varchar(64) default '';
alter table if exists "collection_record" add column if not exists "structured_payload" text default null;
alter table if exists "collection_record" add column if not exists "promise_amount" numeric(18,2) default null;
alter table if exists "collection_record" add column if not exists "contact_channel" varchar(32) default '';
alter table if exists "collection_record" add column if not exists "receipt_no" varchar(64) default '';
alter table if exists "credit_customer_device" add column if not exists "device_hash" varchar(64) default '';
alter table if exists "credit_customer_device" add column if not exists "proxy_flag" char(1) default '0';
alter table if exists "credit_customer_device" add column if not exists "sensor_consistent" char(1) default 'Y';
alter table if exists "credit_customer_device" add column if not exists "capture_version" varchar(32) default '';
alter table if exists "credit_customer_device" add column if not exists "device_risk_summary" text default null;
alter table if exists "credit_customer_device" add column if not exists "missing_reason" varchar(64) default '';
alter table if exists "credit_identity_verification" add column if not exists "decision_id" bigint default null;
alter table if exists "credit_identity_verification" add column if not exists "step_up_id" bigint default null;
alter table if exists "credit_identity_verification" add column if not exists "attempt_limit" integer default null;
alter table if exists "credit_identity_verification" add column if not exists "attempt_no" integer default 0;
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
create index if not exists idx_collection_record_case on collection_record (case_id);
create index if not exists idx_credit_device_hash on credit_customer_device (device_hash);
create index if not exists idx_credit_identity_decision on credit_identity_verification (decision_id);
create index if not exists idx_credit_risk_action_decision on credit_risk_action (decision_id);
create table "credit_product_risk_config" (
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
create unique index uk_credit_product_risk_config on credit_product_risk_config (product_id, version_no);
create index idx_credit_product_risk_status on credit_product_risk_config (product_id, config_status, effective_time);

create table "credit_collection_case" (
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
create unique index uk_credit_collection_case_no on credit_collection_case (case_no);
create index idx_credit_collection_case_loan on credit_collection_case (loan_contract_id);
create index idx_credit_collection_case_queue on credit_collection_case (case_status, queue_code, priority);
create index idx_credit_collection_case_owner on credit_collection_case (owner_id, case_status);
create index idx_credit_collection_case_overdue on credit_collection_case (overdue_days);

create table "credit_collection_assignment" (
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
create index idx_credit_collection_assign_case on credit_collection_assignment (case_id, assigned_time);
create index idx_credit_collection_assign_owner on credit_collection_assignment (to_owner_id, assigned_time);

create table "credit_collection_promise" (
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
create unique index uk_credit_collection_promise_no on credit_collection_promise (promise_no);
create index idx_credit_collection_promise_case on credit_collection_promise (case_id, promise_status);
create index idx_credit_collection_promise_date on credit_collection_promise (promise_status, promise_date);

create table "credit_behavior_event" (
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
create unique index uk_credit_behavior_event_no on credit_behavior_event (event_no);
create index idx_credit_behavior_event_apply on credit_behavior_event (apply_id, event_time);
create index idx_credit_behavior_event_customer on credit_behavior_event (customer_id, received_time);
create index idx_credit_behavior_event_type on credit_behavior_event (event_type, event_time);
create index idx_credit_behavior_event_batch on credit_behavior_event (batch_no);

create table "credit_risk_step_up" (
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
create unique index uk_credit_risk_step_up_no on credit_risk_step_up (step_up_no);
create unique index uk_credit_risk_step_up_request on credit_risk_step_up (request_id);
create index idx_credit_risk_step_up_decision on credit_risk_step_up (decision_id);
create index idx_credit_risk_step_up_apply on credit_risk_step_up (apply_id, step_up_status);
create index idx_credit_risk_step_up_order on credit_risk_step_up (verification_order_id);


-- 4. Business test data: exactly 10 deterministic rows per table
-- Rows use the reserved TEST ID range 910000000000000000+; no real customer data.
-- store_employee rows are DISABLE with an invalid placeholder credential.
-- approve_log (10 test rows)
INSERT INTO "approve_log" ("log_id", "biz_type", "biz_id", "node", "action", "del_flag", "risk_decision_id") VALUES (910000000000000100, 'CREDIT', 1, 'TEST_NODE_1', 'TEST_ACTION_1', '0', 910000000000008000);
INSERT INTO "approve_log" ("log_id", "biz_type", "biz_id", "node", "action", "del_flag", "risk_decision_id") VALUES (910000000000000101, 'CREDIT', 2, 'TEST_NODE_2', 'TEST_ACTION_2', '0', 910000000000008001);
INSERT INTO "approve_log" ("log_id", "biz_type", "biz_id", "node", "action", "del_flag", "risk_decision_id") VALUES (910000000000000102, 'CREDIT', 3, 'TEST_NODE_3', 'TEST_ACTION_3', '0', 910000000000008002);
INSERT INTO "approve_log" ("log_id", "biz_type", "biz_id", "node", "action", "del_flag", "risk_decision_id") VALUES (910000000000000103, 'CREDIT', 4, 'TEST_NODE_4', 'TEST_ACTION_4', '0', 910000000000008003);
INSERT INTO "approve_log" ("log_id", "biz_type", "biz_id", "node", "action", "del_flag", "risk_decision_id") VALUES (910000000000000104, 'CREDIT', 5, 'TEST_NODE_5', 'TEST_ACTION_5', '0', 910000000000008004);
INSERT INTO "approve_log" ("log_id", "biz_type", "biz_id", "node", "action", "del_flag", "risk_decision_id") VALUES (910000000000000105, 'CREDIT', 6, 'TEST_NODE_6', 'TEST_ACTION_6', '0', 910000000000008005);
INSERT INTO "approve_log" ("log_id", "biz_type", "biz_id", "node", "action", "del_flag", "risk_decision_id") VALUES (910000000000000106, 'CREDIT', 7, 'TEST_NODE_7', 'TEST_ACTION_7', '0', 910000000000008006);
INSERT INTO "approve_log" ("log_id", "biz_type", "biz_id", "node", "action", "del_flag", "risk_decision_id") VALUES (910000000000000107, 'CREDIT', 8, 'TEST_NODE_8', 'TEST_ACTION_8', '0', 910000000000008007);
INSERT INTO "approve_log" ("log_id", "biz_type", "biz_id", "node", "action", "del_flag", "risk_decision_id") VALUES (910000000000000108, 'CREDIT', 9, 'TEST_NODE_9', 'TEST_ACTION_9', '0', 910000000000008008);
INSERT INTO "approve_log" ("log_id", "biz_type", "biz_id", "node", "action", "del_flag", "risk_decision_id") VALUES (910000000000000109, 'CREDIT', 10, 'TEST_NODE_10', 'TEST_ACTION_10', '0', 910000000000008009);

-- biz_status_log (10 test rows)
INSERT INTO "biz_status_log" ("log_id", "biz_type", "from_status", "to_status", "from_process_status", "to_process_status", "from_biz_status", "to_biz_status", "risk_decision_id", "del_flag") VALUES (910000000000000200, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008000, '0');
INSERT INTO "biz_status_log" ("log_id", "biz_type", "from_status", "to_status", "from_process_status", "to_process_status", "from_biz_status", "to_biz_status", "risk_decision_id", "del_flag") VALUES (910000000000000201, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008001, '0');
INSERT INTO "biz_status_log" ("log_id", "biz_type", "from_status", "to_status", "from_process_status", "to_process_status", "from_biz_status", "to_biz_status", "risk_decision_id", "del_flag") VALUES (910000000000000202, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008002, '0');
INSERT INTO "biz_status_log" ("log_id", "biz_type", "from_status", "to_status", "from_process_status", "to_process_status", "from_biz_status", "to_biz_status", "risk_decision_id", "del_flag") VALUES (910000000000000203, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008003, '0');
INSERT INTO "biz_status_log" ("log_id", "biz_type", "from_status", "to_status", "from_process_status", "to_process_status", "from_biz_status", "to_biz_status", "risk_decision_id", "del_flag") VALUES (910000000000000204, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008004, '0');
INSERT INTO "biz_status_log" ("log_id", "biz_type", "from_status", "to_status", "from_process_status", "to_process_status", "from_biz_status", "to_biz_status", "risk_decision_id", "del_flag") VALUES (910000000000000205, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008005, '0');
INSERT INTO "biz_status_log" ("log_id", "biz_type", "from_status", "to_status", "from_process_status", "to_process_status", "from_biz_status", "to_biz_status", "risk_decision_id", "del_flag") VALUES (910000000000000206, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008006, '0');
INSERT INTO "biz_status_log" ("log_id", "biz_type", "from_status", "to_status", "from_process_status", "to_process_status", "from_biz_status", "to_biz_status", "risk_decision_id", "del_flag") VALUES (910000000000000207, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008007, '0');
INSERT INTO "biz_status_log" ("log_id", "biz_type", "from_status", "to_status", "from_process_status", "to_process_status", "from_biz_status", "to_biz_status", "risk_decision_id", "del_flag") VALUES (910000000000000208, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008008, '0');
INSERT INTO "biz_status_log" ("log_id", "biz_type", "from_status", "to_status", "from_process_status", "to_process_status", "from_biz_status", "to_biz_status", "risk_decision_id", "del_flag") VALUES (910000000000000209, 'CREDIT', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 'STANDARD', 910000000000008009, '0');

-- collection_record (10 test rows)
INSERT INTO "collection_record" ("record_id", "loan_contract_id", "customer_id", "schedule_id", "collection_type", "del_flag", "risk_alert_id", "risk_action_request_id") VALUES (910000000000000300, 910000000000004500, 910000000000004200, 910000000000004800, 'SMS', '0', 910000000000007600, 'TEST_RISK_ACTION_REQUEST_ID_1');
INSERT INTO "collection_record" ("record_id", "loan_contract_id", "customer_id", "schedule_id", "collection_type", "del_flag", "risk_alert_id", "risk_action_request_id") VALUES (910000000000000301, 910000000000004501, 910000000000004201, 910000000000004801, 'SMS', '0', 910000000000007601, 'TEST_RISK_ACTION_REQUEST_ID_2');
INSERT INTO "collection_record" ("record_id", "loan_contract_id", "customer_id", "schedule_id", "collection_type", "del_flag", "risk_alert_id", "risk_action_request_id") VALUES (910000000000000302, 910000000000004502, 910000000000004202, 910000000000004802, 'SMS', '0', 910000000000007602, 'TEST_RISK_ACTION_REQUEST_ID_3');
INSERT INTO "collection_record" ("record_id", "loan_contract_id", "customer_id", "schedule_id", "collection_type", "del_flag", "risk_alert_id", "risk_action_request_id") VALUES (910000000000000303, 910000000000004503, 910000000000004203, 910000000000004803, 'SMS', '0', 910000000000007603, 'TEST_RISK_ACTION_REQUEST_ID_4');
INSERT INTO "collection_record" ("record_id", "loan_contract_id", "customer_id", "schedule_id", "collection_type", "del_flag", "risk_alert_id", "risk_action_request_id") VALUES (910000000000000304, 910000000000004504, 910000000000004204, 910000000000004804, 'SMS', '0', 910000000000007604, 'TEST_RISK_ACTION_REQUEST_ID_5');
INSERT INTO "collection_record" ("record_id", "loan_contract_id", "customer_id", "schedule_id", "collection_type", "del_flag", "risk_alert_id", "risk_action_request_id") VALUES (910000000000000305, 910000000000004505, 910000000000004205, 910000000000004805, 'SMS', '0', 910000000000007605, 'TEST_RISK_ACTION_REQUEST_ID_6');
INSERT INTO "collection_record" ("record_id", "loan_contract_id", "customer_id", "schedule_id", "collection_type", "del_flag", "risk_alert_id", "risk_action_request_id") VALUES (910000000000000306, 910000000000004506, 910000000000004206, 910000000000004806, 'SMS', '0', 910000000000007606, 'TEST_RISK_ACTION_REQUEST_ID_7');
INSERT INTO "collection_record" ("record_id", "loan_contract_id", "customer_id", "schedule_id", "collection_type", "del_flag", "risk_alert_id", "risk_action_request_id") VALUES (910000000000000307, 910000000000004507, 910000000000004207, 910000000000004807, 'SMS', '0', 910000000000007607, 'TEST_RISK_ACTION_REQUEST_ID_8');
INSERT INTO "collection_record" ("record_id", "loan_contract_id", "customer_id", "schedule_id", "collection_type", "del_flag", "risk_alert_id", "risk_action_request_id") VALUES (910000000000000308, 910000000000004508, 910000000000004208, 910000000000004808, 'SMS', '0', 910000000000007608, 'TEST_RISK_ACTION_REQUEST_ID_9');
INSERT INTO "collection_record" ("record_id", "loan_contract_id", "customer_id", "schedule_id", "collection_type", "del_flag", "risk_alert_id", "risk_action_request_id") VALUES (910000000000000309, 910000000000004509, 910000000000004209, 910000000000004809, 'SMS', '0', 910000000000007609, 'TEST_RISK_ACTION_REQUEST_ID_10');

-- credit_admin_access_log (10 test rows)
INSERT INTO "credit_admin_access_log" ("access_id", "actor_id", "action_type", "resource_type", "resource_id", "allowed_flag") VALUES (910000000000000400, 'TEST_ACTOR_ID_1', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_1', 'Y');
INSERT INTO "credit_admin_access_log" ("access_id", "actor_id", "action_type", "resource_type", "resource_id", "allowed_flag") VALUES (910000000000000401, 'TEST_ACTOR_ID_2', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_2', 'Y');
INSERT INTO "credit_admin_access_log" ("access_id", "actor_id", "action_type", "resource_type", "resource_id", "allowed_flag") VALUES (910000000000000402, 'TEST_ACTOR_ID_3', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_3', 'Y');
INSERT INTO "credit_admin_access_log" ("access_id", "actor_id", "action_type", "resource_type", "resource_id", "allowed_flag") VALUES (910000000000000403, 'TEST_ACTOR_ID_4', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_4', 'Y');
INSERT INTO "credit_admin_access_log" ("access_id", "actor_id", "action_type", "resource_type", "resource_id", "allowed_flag") VALUES (910000000000000404, 'TEST_ACTOR_ID_5', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_5', 'Y');
INSERT INTO "credit_admin_access_log" ("access_id", "actor_id", "action_type", "resource_type", "resource_id", "allowed_flag") VALUES (910000000000000405, 'TEST_ACTOR_ID_6', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_6', 'Y');
INSERT INTO "credit_admin_access_log" ("access_id", "actor_id", "action_type", "resource_type", "resource_id", "allowed_flag") VALUES (910000000000000406, 'TEST_ACTOR_ID_7', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_7', 'Y');
INSERT INTO "credit_admin_access_log" ("access_id", "actor_id", "action_type", "resource_type", "resource_id", "allowed_flag") VALUES (910000000000000407, 'TEST_ACTOR_ID_8', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_8', 'Y');
INSERT INTO "credit_admin_access_log" ("access_id", "actor_id", "action_type", "resource_type", "resource_id", "allowed_flag") VALUES (910000000000000408, 'TEST_ACTOR_ID_9', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_9', 'Y');
INSERT INTO "credit_admin_access_log" ("access_id", "actor_id", "action_type", "resource_type", "resource_id", "allowed_flag") VALUES (910000000000000409, 'TEST_ACTOR_ID_10', 'RAW_PAYLOAD', 'STANDARD', 'TEST_RESOURCE_ID_10', 'Y');

-- credit_admin_collection_case (10 test rows)
INSERT INTO "credit_admin_collection_case" ("case_id", "loan_contract_id", "status") VALUES (910000000000000500, 910000000000004500, 'OPEN');
INSERT INTO "credit_admin_collection_case" ("case_id", "loan_contract_id", "status") VALUES (910000000000000501, 910000000000004501, 'OPEN');
INSERT INTO "credit_admin_collection_case" ("case_id", "loan_contract_id", "status") VALUES (910000000000000502, 910000000000004502, 'OPEN');
INSERT INTO "credit_admin_collection_case" ("case_id", "loan_contract_id", "status") VALUES (910000000000000503, 910000000000004503, 'OPEN');
INSERT INTO "credit_admin_collection_case" ("case_id", "loan_contract_id", "status") VALUES (910000000000000504, 910000000000004504, 'OPEN');
INSERT INTO "credit_admin_collection_case" ("case_id", "loan_contract_id", "status") VALUES (910000000000000505, 910000000000004505, 'OPEN');
INSERT INTO "credit_admin_collection_case" ("case_id", "loan_contract_id", "status") VALUES (910000000000000506, 910000000000004506, 'OPEN');
INSERT INTO "credit_admin_collection_case" ("case_id", "loan_contract_id", "status") VALUES (910000000000000507, 910000000000004507, 'OPEN');
INSERT INTO "credit_admin_collection_case" ("case_id", "loan_contract_id", "status") VALUES (910000000000000508, 910000000000004508, 'OPEN');
INSERT INTO "credit_admin_collection_case" ("case_id", "loan_contract_id", "status") VALUES (910000000000000509, 910000000000004509, 'OPEN');

-- credit_admin_command (10 test rows)
INSERT INTO "credit_admin_command" ("command_id", "request_id", "command_type", "actor_id", "request_hash", "status") VALUES (910000000000000600, 'TEST_REQUEST_ID_1', 'STANDARD', 'TEST_ACTOR_ID_1', 'ce5aa01b3cc728fd2275c47d087874e2a9f657c511a0bbc072401276d107cca9', 'SUCCESS');
INSERT INTO "credit_admin_command" ("command_id", "request_id", "command_type", "actor_id", "request_hash", "status") VALUES (910000000000000601, 'TEST_REQUEST_ID_2', 'STANDARD', 'TEST_ACTOR_ID_2', '41ab396232f46a8c1f331d2da4d60887bf58fa20e76044594a5b4173818c61ba', 'SUCCESS');
INSERT INTO "credit_admin_command" ("command_id", "request_id", "command_type", "actor_id", "request_hash", "status") VALUES (910000000000000602, 'TEST_REQUEST_ID_3', 'STANDARD', 'TEST_ACTOR_ID_3', '707257efec8f4cd538dc662eed7ee5dc60ab4c3d4eacfb556a558d98370d3df2', 'SUCCESS');
INSERT INTO "credit_admin_command" ("command_id", "request_id", "command_type", "actor_id", "request_hash", "status") VALUES (910000000000000603, 'TEST_REQUEST_ID_4', 'STANDARD', 'TEST_ACTOR_ID_4', '1371d570d4e21cbb07da140871d5bfaa81512cf69a203232193491dc110c2586', 'SUCCESS');
INSERT INTO "credit_admin_command" ("command_id", "request_id", "command_type", "actor_id", "request_hash", "status") VALUES (910000000000000604, 'TEST_REQUEST_ID_5', 'STANDARD', 'TEST_ACTOR_ID_5', '067e6dc21b5323ac222ab4885d8745f10eadafdd762f4a9e31a5fb06be74dcd8', 'SUCCESS');
INSERT INTO "credit_admin_command" ("command_id", "request_id", "command_type", "actor_id", "request_hash", "status") VALUES (910000000000000605, 'TEST_REQUEST_ID_6', 'STANDARD', 'TEST_ACTOR_ID_6', '3ce939bdb3363e2f4f2926ef88cb6ce8bde7e78b8da88618748e69a2a2cc994d', 'SUCCESS');
INSERT INTO "credit_admin_command" ("command_id", "request_id", "command_type", "actor_id", "request_hash", "status") VALUES (910000000000000606, 'TEST_REQUEST_ID_7', 'STANDARD', 'TEST_ACTOR_ID_7', '3f02a6ef8d54878f2c591deae2691913064a498619adb5c3aadde5d9193738b8', 'SUCCESS');
INSERT INTO "credit_admin_command" ("command_id", "request_id", "command_type", "actor_id", "request_hash", "status") VALUES (910000000000000607, 'TEST_REQUEST_ID_8', 'STANDARD', 'TEST_ACTOR_ID_8', 'e9f0df25f2da9843090be4df67103d38aeab498e396ffac994087af9ddb70d9d', 'SUCCESS');
INSERT INTO "credit_admin_command" ("command_id", "request_id", "command_type", "actor_id", "request_hash", "status") VALUES (910000000000000608, 'TEST_REQUEST_ID_9', 'STANDARD', 'TEST_ACTOR_ID_9', '2d619dd8611bcea0a2fb7cb3e35f61dd17278cd44c778cee36d4a6d94d4c1e64', 'SUCCESS');
INSERT INTO "credit_admin_command" ("command_id", "request_id", "command_type", "actor_id", "request_hash", "status") VALUES (910000000000000609, 'TEST_REQUEST_ID_10', 'STANDARD', 'TEST_ACTOR_ID_10', 'a3694718e06ae58bcee4c94ff075dc00f6197418c42e4be03a231f33fd5adb66', 'SUCCESS');

-- credit_admin_review (10 test rows)
INSERT INTO "credit_admin_review" ("review_id", "request_id", "command_type", "business_id", "payload_json", "reason", "requested_by", "requested_time", "status") VALUES (910000000000000700, 'TEST_REQUEST_ID_1', 'STANDARD', 1, '{}', 'TEST_REASON_1', 'TEST_REQUESTED_BY_1', '2026-01-01 00:00:00', 'PENDING');
INSERT INTO "credit_admin_review" ("review_id", "request_id", "command_type", "business_id", "payload_json", "reason", "requested_by", "requested_time", "status") VALUES (910000000000000701, 'TEST_REQUEST_ID_2', 'STANDARD', 2, '{}', 'TEST_REASON_2', 'TEST_REQUESTED_BY_2', '2026-01-01 00:00:01', 'PENDING');
INSERT INTO "credit_admin_review" ("review_id", "request_id", "command_type", "business_id", "payload_json", "reason", "requested_by", "requested_time", "status") VALUES (910000000000000702, 'TEST_REQUEST_ID_3', 'STANDARD', 3, '{}', 'TEST_REASON_3', 'TEST_REQUESTED_BY_3', '2026-01-01 00:00:02', 'PENDING');
INSERT INTO "credit_admin_review" ("review_id", "request_id", "command_type", "business_id", "payload_json", "reason", "requested_by", "requested_time", "status") VALUES (910000000000000703, 'TEST_REQUEST_ID_4', 'STANDARD', 4, '{}', 'TEST_REASON_4', 'TEST_REQUESTED_BY_4', '2026-01-01 00:00:03', 'PENDING');
INSERT INTO "credit_admin_review" ("review_id", "request_id", "command_type", "business_id", "payload_json", "reason", "requested_by", "requested_time", "status") VALUES (910000000000000704, 'TEST_REQUEST_ID_5', 'STANDARD', 5, '{}', 'TEST_REASON_5', 'TEST_REQUESTED_BY_5', '2026-01-01 00:00:04', 'PENDING');
INSERT INTO "credit_admin_review" ("review_id", "request_id", "command_type", "business_id", "payload_json", "reason", "requested_by", "requested_time", "status") VALUES (910000000000000705, 'TEST_REQUEST_ID_6', 'STANDARD', 6, '{}', 'TEST_REASON_6', 'TEST_REQUESTED_BY_6', '2026-01-01 00:00:05', 'PENDING');
INSERT INTO "credit_admin_review" ("review_id", "request_id", "command_type", "business_id", "payload_json", "reason", "requested_by", "requested_time", "status") VALUES (910000000000000706, 'TEST_REQUEST_ID_7', 'STANDARD', 7, '{}', 'TEST_REASON_7', 'TEST_REQUESTED_BY_7', '2026-01-01 00:00:06', 'PENDING');
INSERT INTO "credit_admin_review" ("review_id", "request_id", "command_type", "business_id", "payload_json", "reason", "requested_by", "requested_time", "status") VALUES (910000000000000707, 'TEST_REQUEST_ID_8', 'STANDARD', 8, '{}', 'TEST_REASON_8', 'TEST_REQUESTED_BY_8', '2026-01-01 00:00:07', 'PENDING');
INSERT INTO "credit_admin_review" ("review_id", "request_id", "command_type", "business_id", "payload_json", "reason", "requested_by", "requested_time", "status") VALUES (910000000000000708, 'TEST_REQUEST_ID_9', 'STANDARD', 9, '{}', 'TEST_REASON_9', 'TEST_REQUESTED_BY_9', '2026-01-01 00:00:08', 'PENDING');
INSERT INTO "credit_admin_review" ("review_id", "request_id", "command_type", "business_id", "payload_json", "reason", "requested_by", "requested_time", "status") VALUES (910000000000000709, 'TEST_REQUEST_ID_10', 'STANDARD', 10, '{}', 'TEST_REASON_10', 'TEST_REQUESTED_BY_10', '2026-01-01 00:00:09', 'PENDING');

-- credit_apply (10 test rows)
INSERT INTO "credit_apply" ("apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "goods_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000000800, 910000000000004200, 910000000000004000, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005700, 910000000000008000, 'STANDARD', 'N');
INSERT INTO "credit_apply" ("apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "goods_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000000801, 910000000000004201, 910000000000004001, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005701, 910000000000008001, 'STANDARD', 'N');
INSERT INTO "credit_apply" ("apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "goods_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000000802, 910000000000004202, 910000000000004002, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005702, 910000000000008002, 'STANDARD', 'N');
INSERT INTO "credit_apply" ("apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "goods_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000000803, 910000000000004203, 910000000000004003, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005703, 910000000000008003, 'STANDARD', 'N');
INSERT INTO "credit_apply" ("apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "goods_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000000804, 910000000000004204, 910000000000004004, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005704, 910000000000008004, 'STANDARD', 'N');
INSERT INTO "credit_apply" ("apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "goods_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000000805, 910000000000004205, 910000000000004005, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005705, 910000000000008005, 'STANDARD', 'N');
INSERT INTO "credit_apply" ("apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "goods_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000000806, 910000000000004206, 910000000000004006, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005706, 910000000000008006, 'STANDARD', 'N');
INSERT INTO "credit_apply" ("apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "goods_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000000807, 910000000000004207, 910000000000004007, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005707, 910000000000008007, 'STANDARD', 'N');
INSERT INTO "credit_apply" ("apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "goods_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000000808, 910000000000004208, 910000000000004008, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005708, 910000000000008008, 'STANDARD', 'N');
INSERT INTO "credit_apply" ("apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "goods_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000000809, 910000000000004209, 910000000000004009, 'MXN', 'PENDING', 'APPLYING', '0', 910000000000005709, 910000000000008009, 'STANDARD', 'N');

-- credit_apply_payload (10 test rows)
INSERT INTO "credit_apply_payload" ("id", "apply_id", "customer_id", "seq_no", "del_flag") VALUES (910000000000000900, 910000000000000800, 910000000000004200, 'TEST_SEQ_NO_1', '0');
INSERT INTO "credit_apply_payload" ("id", "apply_id", "customer_id", "seq_no", "del_flag") VALUES (910000000000000901, 910000000000000801, 910000000000004201, 'TEST_SEQ_NO_2', '0');
INSERT INTO "credit_apply_payload" ("id", "apply_id", "customer_id", "seq_no", "del_flag") VALUES (910000000000000902, 910000000000000802, 910000000000004202, 'TEST_SEQ_NO_3', '0');
INSERT INTO "credit_apply_payload" ("id", "apply_id", "customer_id", "seq_no", "del_flag") VALUES (910000000000000903, 910000000000000803, 910000000000004203, 'TEST_SEQ_NO_4', '0');
INSERT INTO "credit_apply_payload" ("id", "apply_id", "customer_id", "seq_no", "del_flag") VALUES (910000000000000904, 910000000000000804, 910000000000004204, 'TEST_SEQ_NO_5', '0');
INSERT INTO "credit_apply_payload" ("id", "apply_id", "customer_id", "seq_no", "del_flag") VALUES (910000000000000905, 910000000000000805, 910000000000004205, 'TEST_SEQ_NO_6', '0');
INSERT INTO "credit_apply_payload" ("id", "apply_id", "customer_id", "seq_no", "del_flag") VALUES (910000000000000906, 910000000000000806, 910000000000004206, 'TEST_SEQ_NO_7', '0');
INSERT INTO "credit_apply_payload" ("id", "apply_id", "customer_id", "seq_no", "del_flag") VALUES (910000000000000907, 910000000000000807, 910000000000004207, 'TEST_SEQ_NO_8', '0');
INSERT INTO "credit_apply_payload" ("id", "apply_id", "customer_id", "seq_no", "del_flag") VALUES (910000000000000908, 910000000000000808, 910000000000004208, 'TEST_SEQ_NO_9', '0');
INSERT INTO "credit_apply_payload" ("id", "apply_id", "customer_id", "seq_no", "del_flag") VALUES (910000000000000909, 910000000000000809, 910000000000004209, 'TEST_SEQ_NO_10', '0');

-- credit_contract (10 test rows)
INSERT INTO "credit_contract" ("contract_id", "apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000001000, 910000000000000800, 910000000000004200, 910000000000004000, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO "credit_contract" ("contract_id", "apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000001001, 910000000000000801, 910000000000004201, 910000000000004001, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO "credit_contract" ("contract_id", "apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000001002, 910000000000000802, 910000000000004202, 910000000000004002, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO "credit_contract" ("contract_id", "apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000001003, 910000000000000803, 910000000000004203, 910000000000004003, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO "credit_contract" ("contract_id", "apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000001004, 910000000000000804, 910000000000004204, 910000000000004004, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO "credit_contract" ("contract_id", "apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000001005, 910000000000000805, 910000000000004205, 910000000000004005, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO "credit_contract" ("contract_id", "apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000001006, 910000000000000806, 910000000000004206, 910000000000004006, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO "credit_contract" ("contract_id", "apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000001007, 910000000000000807, 910000000000004207, 910000000000004007, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO "credit_contract" ("contract_id", "apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000001008, 910000000000000808, 910000000000004208, 910000000000004008, 'MXN', 'SIGNED', 'EFFECTIVE', '0');
INSERT INTO "credit_contract" ("contract_id", "apply_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000001009, 910000000000000809, 910000000000004209, 910000000000004009, 'MXN', 'SIGNED', 'EFFECTIVE', '0');

-- credit_customer (10 test rows)
INSERT INTO "credit_customer" ("customer_id", "curp", "lang", "process_status", "biz_status", "del_flag", "id", "apply_id") VALUES (910000000000004200, 'TEST_CURP_1', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001100, 910000000000000800);
INSERT INTO "credit_customer" ("customer_id", "curp", "lang", "process_status", "biz_status", "del_flag", "id", "apply_id") VALUES (910000000000004201, 'TEST_CURP_2', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001101, 910000000000000801);
INSERT INTO "credit_customer" ("customer_id", "curp", "lang", "process_status", "biz_status", "del_flag", "id", "apply_id") VALUES (910000000000004202, 'TEST_CURP_3', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001102, 910000000000000802);
INSERT INTO "credit_customer" ("customer_id", "curp", "lang", "process_status", "biz_status", "del_flag", "id", "apply_id") VALUES (910000000000004203, 'TEST_CURP_4', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001103, 910000000000000803);
INSERT INTO "credit_customer" ("customer_id", "curp", "lang", "process_status", "biz_status", "del_flag", "id", "apply_id") VALUES (910000000000004204, 'TEST_CURP_5', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001104, 910000000000000804);
INSERT INTO "credit_customer" ("customer_id", "curp", "lang", "process_status", "biz_status", "del_flag", "id", "apply_id") VALUES (910000000000004205, 'TEST_CURP_6', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001105, 910000000000000805);
INSERT INTO "credit_customer" ("customer_id", "curp", "lang", "process_status", "biz_status", "del_flag", "id", "apply_id") VALUES (910000000000004206, 'TEST_CURP_7', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001106, 910000000000000806);
INSERT INTO "credit_customer" ("customer_id", "curp", "lang", "process_status", "biz_status", "del_flag", "id", "apply_id") VALUES (910000000000004207, 'TEST_CURP_8', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001107, 910000000000000807);
INSERT INTO "credit_customer" ("customer_id", "curp", "lang", "process_status", "biz_status", "del_flag", "id", "apply_id") VALUES (910000000000004208, 'TEST_CURP_9', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001108, 910000000000000808);
INSERT INTO "credit_customer" ("customer_id", "curp", "lang", "process_status", "biz_status", "del_flag", "id", "apply_id") VALUES (910000000000004209, 'TEST_CURP_10', 'es', 'PENDING', 'POTENTIAL', '0', 910000000000001109, 910000000000000809);

-- credit_customer_address (10 test rows)
INSERT INTO "credit_customer_address" ("id", "apply_id", "customer_id", "document_type", "address_type", "residence_type", "del_flag") VALUES (910000000000001200, 910000000000000800, 910000000000004200, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO "credit_customer_address" ("id", "apply_id", "customer_id", "document_type", "address_type", "residence_type", "del_flag") VALUES (910000000000001201, 910000000000000801, 910000000000004201, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO "credit_customer_address" ("id", "apply_id", "customer_id", "document_type", "address_type", "residence_type", "del_flag") VALUES (910000000000001202, 910000000000000802, 910000000000004202, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO "credit_customer_address" ("id", "apply_id", "customer_id", "document_type", "address_type", "residence_type", "del_flag") VALUES (910000000000001203, 910000000000000803, 910000000000004203, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO "credit_customer_address" ("id", "apply_id", "customer_id", "document_type", "address_type", "residence_type", "del_flag") VALUES (910000000000001204, 910000000000000804, 910000000000004204, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO "credit_customer_address" ("id", "apply_id", "customer_id", "document_type", "address_type", "residence_type", "del_flag") VALUES (910000000000001205, 910000000000000805, 910000000000004205, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO "credit_customer_address" ("id", "apply_id", "customer_id", "document_type", "address_type", "residence_type", "del_flag") VALUES (910000000000001206, 910000000000000806, 910000000000004206, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO "credit_customer_address" ("id", "apply_id", "customer_id", "document_type", "address_type", "residence_type", "del_flag") VALUES (910000000000001207, 910000000000000807, 910000000000004207, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO "credit_customer_address" ("id", "apply_id", "customer_id", "document_type", "address_type", "residence_type", "del_flag") VALUES (910000000000001208, 910000000000000808, 910000000000004208, 'STANDARD', 'HOME', 'STANDARD', '0');
INSERT INTO "credit_customer_address" ("id", "apply_id", "customer_id", "document_type", "address_type", "residence_type", "del_flag") VALUES (910000000000001209, 910000000000000809, 910000000000004209, 'STANDARD', 'HOME', 'STANDARD', '0');

-- credit_customer_bank (10 test rows)
INSERT INTO "credit_customer_bank" ("id", "apply_id", "customer_id", "document_type", "account_type", "del_flag") VALUES (910000000000001300, 910000000000000800, 910000000000004200, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_bank" ("id", "apply_id", "customer_id", "document_type", "account_type", "del_flag") VALUES (910000000000001301, 910000000000000801, 910000000000004201, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_bank" ("id", "apply_id", "customer_id", "document_type", "account_type", "del_flag") VALUES (910000000000001302, 910000000000000802, 910000000000004202, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_bank" ("id", "apply_id", "customer_id", "document_type", "account_type", "del_flag") VALUES (910000000000001303, 910000000000000803, 910000000000004203, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_bank" ("id", "apply_id", "customer_id", "document_type", "account_type", "del_flag") VALUES (910000000000001304, 910000000000000804, 910000000000004204, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_bank" ("id", "apply_id", "customer_id", "document_type", "account_type", "del_flag") VALUES (910000000000001305, 910000000000000805, 910000000000004205, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_bank" ("id", "apply_id", "customer_id", "document_type", "account_type", "del_flag") VALUES (910000000000001306, 910000000000000806, 910000000000004206, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_bank" ("id", "apply_id", "customer_id", "document_type", "account_type", "del_flag") VALUES (910000000000001307, 910000000000000807, 910000000000004207, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_bank" ("id", "apply_id", "customer_id", "document_type", "account_type", "del_flag") VALUES (910000000000001308, 910000000000000808, 910000000000004208, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_bank" ("id", "apply_id", "customer_id", "document_type", "account_type", "del_flag") VALUES (910000000000001309, 910000000000000809, 910000000000004209, 'STANDARD', 'STANDARD', '0');

-- credit_customer_behavior (10 test rows)
INSERT INTO "credit_customer_behavior" ("id", "apply_id", "customer_id", "document_type", "behavior_type", "consent_id", "del_flag") VALUES (910000000000001400, 910000000000000800, 910000000000004200, 'STANDARD', 'CONTACT_BOOK', 910000000000001700, '0');
INSERT INTO "credit_customer_behavior" ("id", "apply_id", "customer_id", "document_type", "behavior_type", "consent_id", "del_flag") VALUES (910000000000001401, 910000000000000801, 910000000000004201, 'STANDARD', 'CONTACT_BOOK', 910000000000001701, '0');
INSERT INTO "credit_customer_behavior" ("id", "apply_id", "customer_id", "document_type", "behavior_type", "consent_id", "del_flag") VALUES (910000000000001402, 910000000000000802, 910000000000004202, 'STANDARD', 'CONTACT_BOOK', 910000000000001702, '0');
INSERT INTO "credit_customer_behavior" ("id", "apply_id", "customer_id", "document_type", "behavior_type", "consent_id", "del_flag") VALUES (910000000000001403, 910000000000000803, 910000000000004203, 'STANDARD', 'CONTACT_BOOK', 910000000000001703, '0');
INSERT INTO "credit_customer_behavior" ("id", "apply_id", "customer_id", "document_type", "behavior_type", "consent_id", "del_flag") VALUES (910000000000001404, 910000000000000804, 910000000000004204, 'STANDARD', 'CONTACT_BOOK', 910000000000001704, '0');
INSERT INTO "credit_customer_behavior" ("id", "apply_id", "customer_id", "document_type", "behavior_type", "consent_id", "del_flag") VALUES (910000000000001405, 910000000000000805, 910000000000004205, 'STANDARD', 'CONTACT_BOOK', 910000000000001705, '0');
INSERT INTO "credit_customer_behavior" ("id", "apply_id", "customer_id", "document_type", "behavior_type", "consent_id", "del_flag") VALUES (910000000000001406, 910000000000000806, 910000000000004206, 'STANDARD', 'CONTACT_BOOK', 910000000000001706, '0');
INSERT INTO "credit_customer_behavior" ("id", "apply_id", "customer_id", "document_type", "behavior_type", "consent_id", "del_flag") VALUES (910000000000001407, 910000000000000807, 910000000000004207, 'STANDARD', 'CONTACT_BOOK', 910000000000001707, '0');
INSERT INTO "credit_customer_behavior" ("id", "apply_id", "customer_id", "document_type", "behavior_type", "consent_id", "del_flag") VALUES (910000000000001408, 910000000000000808, 910000000000004208, 'STANDARD', 'CONTACT_BOOK', 910000000000001708, '0');
INSERT INTO "credit_customer_behavior" ("id", "apply_id", "customer_id", "document_type", "behavior_type", "consent_id", "del_flag") VALUES (910000000000001409, 910000000000000809, 910000000000004209, 'STANDARD', 'CONTACT_BOOK', 910000000000001709, '0');

-- credit_customer_behavior_item (10 test rows)
INSERT INTO "credit_customer_behavior_item" ("id", "behavior_id", "apply_id", "customer_id", "hash_type", "del_flag") VALUES (910000000000001500, 910000000000001400, 910000000000000800, 910000000000004200, 'PHONE', '0');
INSERT INTO "credit_customer_behavior_item" ("id", "behavior_id", "apply_id", "customer_id", "hash_type", "del_flag") VALUES (910000000000001501, 910000000000001401, 910000000000000801, 910000000000004201, 'PHONE', '0');
INSERT INTO "credit_customer_behavior_item" ("id", "behavior_id", "apply_id", "customer_id", "hash_type", "del_flag") VALUES (910000000000001502, 910000000000001402, 910000000000000802, 910000000000004202, 'PHONE', '0');
INSERT INTO "credit_customer_behavior_item" ("id", "behavior_id", "apply_id", "customer_id", "hash_type", "del_flag") VALUES (910000000000001503, 910000000000001403, 910000000000000803, 910000000000004203, 'PHONE', '0');
INSERT INTO "credit_customer_behavior_item" ("id", "behavior_id", "apply_id", "customer_id", "hash_type", "del_flag") VALUES (910000000000001504, 910000000000001404, 910000000000000804, 910000000000004204, 'PHONE', '0');
INSERT INTO "credit_customer_behavior_item" ("id", "behavior_id", "apply_id", "customer_id", "hash_type", "del_flag") VALUES (910000000000001505, 910000000000001405, 910000000000000805, 910000000000004205, 'PHONE', '0');
INSERT INTO "credit_customer_behavior_item" ("id", "behavior_id", "apply_id", "customer_id", "hash_type", "del_flag") VALUES (910000000000001506, 910000000000001406, 910000000000000806, 910000000000004206, 'PHONE', '0');
INSERT INTO "credit_customer_behavior_item" ("id", "behavior_id", "apply_id", "customer_id", "hash_type", "del_flag") VALUES (910000000000001507, 910000000000001407, 910000000000000807, 910000000000004207, 'PHONE', '0');
INSERT INTO "credit_customer_behavior_item" ("id", "behavior_id", "apply_id", "customer_id", "hash_type", "del_flag") VALUES (910000000000001508, 910000000000001408, 910000000000000808, 910000000000004208, 'PHONE', '0');
INSERT INTO "credit_customer_behavior_item" ("id", "behavior_id", "apply_id", "customer_id", "hash_type", "del_flag") VALUES (910000000000001509, 910000000000001409, 910000000000000809, 910000000000004209, 'PHONE', '0');

-- credit_customer_buro (10 test rows)
INSERT INTO "credit_customer_buro" ("id", "apply_id", "customer_id", "document_type", "del_flag") VALUES (910000000000001600, 910000000000000800, 910000000000004200, 'STANDARD', '0');
INSERT INTO "credit_customer_buro" ("id", "apply_id", "customer_id", "document_type", "del_flag") VALUES (910000000000001601, 910000000000000801, 910000000000004201, 'STANDARD', '0');
INSERT INTO "credit_customer_buro" ("id", "apply_id", "customer_id", "document_type", "del_flag") VALUES (910000000000001602, 910000000000000802, 910000000000004202, 'STANDARD', '0');
INSERT INTO "credit_customer_buro" ("id", "apply_id", "customer_id", "document_type", "del_flag") VALUES (910000000000001603, 910000000000000803, 910000000000004203, 'STANDARD', '0');
INSERT INTO "credit_customer_buro" ("id", "apply_id", "customer_id", "document_type", "del_flag") VALUES (910000000000001604, 910000000000000804, 910000000000004204, 'STANDARD', '0');
INSERT INTO "credit_customer_buro" ("id", "apply_id", "customer_id", "document_type", "del_flag") VALUES (910000000000001605, 910000000000000805, 910000000000004205, 'STANDARD', '0');
INSERT INTO "credit_customer_buro" ("id", "apply_id", "customer_id", "document_type", "del_flag") VALUES (910000000000001606, 910000000000000806, 910000000000004206, 'STANDARD', '0');
INSERT INTO "credit_customer_buro" ("id", "apply_id", "customer_id", "document_type", "del_flag") VALUES (910000000000001607, 910000000000000807, 910000000000004207, 'STANDARD', '0');
INSERT INTO "credit_customer_buro" ("id", "apply_id", "customer_id", "document_type", "del_flag") VALUES (910000000000001608, 910000000000000808, 910000000000004208, 'STANDARD', '0');
INSERT INTO "credit_customer_buro" ("id", "apply_id", "customer_id", "document_type", "del_flag") VALUES (910000000000001609, 910000000000000809, 910000000000004209, 'STANDARD', '0');

-- credit_customer_consent (10 test rows)
INSERT INTO "credit_customer_consent" ("id", "apply_id", "customer_id", "document_type", "consent_type", "del_flag") VALUES (910000000000001700, 910000000000000800, 910000000000004200, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_consent" ("id", "apply_id", "customer_id", "document_type", "consent_type", "del_flag") VALUES (910000000000001701, 910000000000000801, 910000000000004201, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_consent" ("id", "apply_id", "customer_id", "document_type", "consent_type", "del_flag") VALUES (910000000000001702, 910000000000000802, 910000000000004202, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_consent" ("id", "apply_id", "customer_id", "document_type", "consent_type", "del_flag") VALUES (910000000000001703, 910000000000000803, 910000000000004203, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_consent" ("id", "apply_id", "customer_id", "document_type", "consent_type", "del_flag") VALUES (910000000000001704, 910000000000000804, 910000000000004204, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_consent" ("id", "apply_id", "customer_id", "document_type", "consent_type", "del_flag") VALUES (910000000000001705, 910000000000000805, 910000000000004205, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_consent" ("id", "apply_id", "customer_id", "document_type", "consent_type", "del_flag") VALUES (910000000000001706, 910000000000000806, 910000000000004206, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_consent" ("id", "apply_id", "customer_id", "document_type", "consent_type", "del_flag") VALUES (910000000000001707, 910000000000000807, 910000000000004207, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_consent" ("id", "apply_id", "customer_id", "document_type", "consent_type", "del_flag") VALUES (910000000000001708, 910000000000000808, 910000000000004208, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_consent" ("id", "apply_id", "customer_id", "document_type", "consent_type", "del_flag") VALUES (910000000000001709, 910000000000000809, 910000000000004209, 'STANDARD', 'STANDARD', '0');

-- credit_customer_contact (10 test rows)
INSERT INTO "credit_customer_contact" ("id", "apply_id", "customer_id", "document_type", "informed_flag", "existing_customer_flag", "del_flag") VALUES (910000000000001800, 910000000000000800, 910000000000004200, 'STANDARD', '0', '0', '0');
INSERT INTO "credit_customer_contact" ("id", "apply_id", "customer_id", "document_type", "informed_flag", "existing_customer_flag", "del_flag") VALUES (910000000000001801, 910000000000000801, 910000000000004201, 'STANDARD', '0', '0', '0');
INSERT INTO "credit_customer_contact" ("id", "apply_id", "customer_id", "document_type", "informed_flag", "existing_customer_flag", "del_flag") VALUES (910000000000001802, 910000000000000802, 910000000000004202, 'STANDARD', '0', '0', '0');
INSERT INTO "credit_customer_contact" ("id", "apply_id", "customer_id", "document_type", "informed_flag", "existing_customer_flag", "del_flag") VALUES (910000000000001803, 910000000000000803, 910000000000004203, 'STANDARD', '0', '0', '0');
INSERT INTO "credit_customer_contact" ("id", "apply_id", "customer_id", "document_type", "informed_flag", "existing_customer_flag", "del_flag") VALUES (910000000000001804, 910000000000000804, 910000000000004204, 'STANDARD', '0', '0', '0');
INSERT INTO "credit_customer_contact" ("id", "apply_id", "customer_id", "document_type", "informed_flag", "existing_customer_flag", "del_flag") VALUES (910000000000001805, 910000000000000805, 910000000000004205, 'STANDARD', '0', '0', '0');
INSERT INTO "credit_customer_contact" ("id", "apply_id", "customer_id", "document_type", "informed_flag", "existing_customer_flag", "del_flag") VALUES (910000000000001806, 910000000000000806, 910000000000004206, 'STANDARD', '0', '0', '0');
INSERT INTO "credit_customer_contact" ("id", "apply_id", "customer_id", "document_type", "informed_flag", "existing_customer_flag", "del_flag") VALUES (910000000000001807, 910000000000000807, 910000000000004207, 'STANDARD', '0', '0', '0');
INSERT INTO "credit_customer_contact" ("id", "apply_id", "customer_id", "document_type", "informed_flag", "existing_customer_flag", "del_flag") VALUES (910000000000001808, 910000000000000808, 910000000000004208, 'STANDARD', '0', '0', '0');
INSERT INTO "credit_customer_contact" ("id", "apply_id", "customer_id", "document_type", "informed_flag", "existing_customer_flag", "del_flag") VALUES (910000000000001809, 910000000000000809, 910000000000004209, 'STANDARD', '0', '0', '0');

-- credit_customer_device (10 test rows)
INSERT INTO "credit_customer_device" ("id", "apply_id", "customer_id", "document_type", "network_type", "del_flag") VALUES (910000000000001900, 910000000000000800, 910000000000004200, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_device" ("id", "apply_id", "customer_id", "document_type", "network_type", "del_flag") VALUES (910000000000001901, 910000000000000801, 910000000000004201, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_device" ("id", "apply_id", "customer_id", "document_type", "network_type", "del_flag") VALUES (910000000000001902, 910000000000000802, 910000000000004202, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_device" ("id", "apply_id", "customer_id", "document_type", "network_type", "del_flag") VALUES (910000000000001903, 910000000000000803, 910000000000004203, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_device" ("id", "apply_id", "customer_id", "document_type", "network_type", "del_flag") VALUES (910000000000001904, 910000000000000804, 910000000000004204, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_device" ("id", "apply_id", "customer_id", "document_type", "network_type", "del_flag") VALUES (910000000000001905, 910000000000000805, 910000000000004205, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_device" ("id", "apply_id", "customer_id", "document_type", "network_type", "del_flag") VALUES (910000000000001906, 910000000000000806, 910000000000004206, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_device" ("id", "apply_id", "customer_id", "document_type", "network_type", "del_flag") VALUES (910000000000001907, 910000000000000807, 910000000000004207, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_device" ("id", "apply_id", "customer_id", "document_type", "network_type", "del_flag") VALUES (910000000000001908, 910000000000000808, 910000000000004208, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_device" ("id", "apply_id", "customer_id", "document_type", "network_type", "del_flag") VALUES (910000000000001909, 910000000000000809, 910000000000004209, 'STANDARD', 'STANDARD', '0');

-- credit_customer_document (10 test rows)
INSERT INTO "credit_customer_document" ("id", "apply_id", "customer_id", "document_type", "doc_type", "del_flag") VALUES (910000000000002000, 910000000000000800, 910000000000004200, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO "credit_customer_document" ("id", "apply_id", "customer_id", "document_type", "doc_type", "del_flag") VALUES (910000000000002001, 910000000000000801, 910000000000004201, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO "credit_customer_document" ("id", "apply_id", "customer_id", "document_type", "doc_type", "del_flag") VALUES (910000000000002002, 910000000000000802, 910000000000004202, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO "credit_customer_document" ("id", "apply_id", "customer_id", "document_type", "doc_type", "del_flag") VALUES (910000000000002003, 910000000000000803, 910000000000004203, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO "credit_customer_document" ("id", "apply_id", "customer_id", "document_type", "doc_type", "del_flag") VALUES (910000000000002004, 910000000000000804, 910000000000004204, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO "credit_customer_document" ("id", "apply_id", "customer_id", "document_type", "doc_type", "del_flag") VALUES (910000000000002005, 910000000000000805, 910000000000004205, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO "credit_customer_document" ("id", "apply_id", "customer_id", "document_type", "doc_type", "del_flag") VALUES (910000000000002006, 910000000000000806, 910000000000004206, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO "credit_customer_document" ("id", "apply_id", "customer_id", "document_type", "doc_type", "del_flag") VALUES (910000000000002007, 910000000000000807, 910000000000004207, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO "credit_customer_document" ("id", "apply_id", "customer_id", "document_type", "doc_type", "del_flag") VALUES (910000000000002008, 910000000000000808, 910000000000004208, 'STANDARD', 'INE_FRONT', '0');
INSERT INTO "credit_customer_document" ("id", "apply_id", "customer_id", "document_type", "doc_type", "del_flag") VALUES (910000000000002009, 910000000000000809, 910000000000004209, 'STANDARD', 'INE_FRONT', '0');

-- credit_customer_employment (10 test rows)
INSERT INTO "credit_customer_employment" ("id", "apply_id", "customer_id", "document_type", "employment_type", "income_proof_type", "del_flag") VALUES (910000000000002100, 910000000000000800, 910000000000004200, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_employment" ("id", "apply_id", "customer_id", "document_type", "employment_type", "income_proof_type", "del_flag") VALUES (910000000000002101, 910000000000000801, 910000000000004201, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_employment" ("id", "apply_id", "customer_id", "document_type", "employment_type", "income_proof_type", "del_flag") VALUES (910000000000002102, 910000000000000802, 910000000000004202, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_employment" ("id", "apply_id", "customer_id", "document_type", "employment_type", "income_proof_type", "del_flag") VALUES (910000000000002103, 910000000000000803, 910000000000004203, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_employment" ("id", "apply_id", "customer_id", "document_type", "employment_type", "income_proof_type", "del_flag") VALUES (910000000000002104, 910000000000000804, 910000000000004204, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_employment" ("id", "apply_id", "customer_id", "document_type", "employment_type", "income_proof_type", "del_flag") VALUES (910000000000002105, 910000000000000805, 910000000000004205, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_employment" ("id", "apply_id", "customer_id", "document_type", "employment_type", "income_proof_type", "del_flag") VALUES (910000000000002106, 910000000000000806, 910000000000004206, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_employment" ("id", "apply_id", "customer_id", "document_type", "employment_type", "income_proof_type", "del_flag") VALUES (910000000000002107, 910000000000000807, 910000000000004207, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_employment" ("id", "apply_id", "customer_id", "document_type", "employment_type", "income_proof_type", "del_flag") VALUES (910000000000002108, 910000000000000808, 910000000000004208, 'STANDARD', 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_employment" ("id", "apply_id", "customer_id", "document_type", "employment_type", "income_proof_type", "del_flag") VALUES (910000000000002109, 910000000000000809, 910000000000004209, 'STANDARD', 'STANDARD', 'STANDARD', '0');

-- credit_customer_finance (10 test rows)
INSERT INTO "credit_customer_finance" ("id", "apply_id", "customer_id", "document_type", "finance_type", "proof_type", "del_flag") VALUES (910000000000002200, 910000000000000800, 910000000000004200, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO "credit_customer_finance" ("id", "apply_id", "customer_id", "document_type", "finance_type", "proof_type", "del_flag") VALUES (910000000000002201, 910000000000000801, 910000000000004201, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO "credit_customer_finance" ("id", "apply_id", "customer_id", "document_type", "finance_type", "proof_type", "del_flag") VALUES (910000000000002202, 910000000000000802, 910000000000004202, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO "credit_customer_finance" ("id", "apply_id", "customer_id", "document_type", "finance_type", "proof_type", "del_flag") VALUES (910000000000002203, 910000000000000803, 910000000000004203, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO "credit_customer_finance" ("id", "apply_id", "customer_id", "document_type", "finance_type", "proof_type", "del_flag") VALUES (910000000000002204, 910000000000000804, 910000000000004204, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO "credit_customer_finance" ("id", "apply_id", "customer_id", "document_type", "finance_type", "proof_type", "del_flag") VALUES (910000000000002205, 910000000000000805, 910000000000004205, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO "credit_customer_finance" ("id", "apply_id", "customer_id", "document_type", "finance_type", "proof_type", "del_flag") VALUES (910000000000002206, 910000000000000806, 910000000000004206, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO "credit_customer_finance" ("id", "apply_id", "customer_id", "document_type", "finance_type", "proof_type", "del_flag") VALUES (910000000000002207, 910000000000000807, 910000000000004207, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO "credit_customer_finance" ("id", "apply_id", "customer_id", "document_type", "finance_type", "proof_type", "del_flag") VALUES (910000000000002208, 910000000000000808, 910000000000004208, 'STANDARD', 'INCOME', 'STANDARD', '0');
INSERT INTO "credit_customer_finance" ("id", "apply_id", "customer_id", "document_type", "finance_type", "proof_type", "del_flag") VALUES (910000000000002209, 910000000000000809, 910000000000004209, 'STANDARD', 'INCOME', 'STANDARD', '0');

-- credit_customer_guarantor (10 test rows)
INSERT INTO "credit_customer_guarantor" ("id", "apply_id", "customer_id", "document_type", "guarantor_customer_id", "guarantor_document_type", "consent_status", "consent_id", "del_flag") VALUES (910000000000002300, 910000000000000800, 910000000000004200, 'STANDARD', 910000000000004200, 'STANDARD', 'AUTHORIZED', 910000000000001700, '0');
INSERT INTO "credit_customer_guarantor" ("id", "apply_id", "customer_id", "document_type", "guarantor_customer_id", "guarantor_document_type", "consent_status", "consent_id", "del_flag") VALUES (910000000000002301, 910000000000000801, 910000000000004201, 'STANDARD', 910000000000004201, 'STANDARD', 'AUTHORIZED', 910000000000001701, '0');
INSERT INTO "credit_customer_guarantor" ("id", "apply_id", "customer_id", "document_type", "guarantor_customer_id", "guarantor_document_type", "consent_status", "consent_id", "del_flag") VALUES (910000000000002302, 910000000000000802, 910000000000004202, 'STANDARD', 910000000000004202, 'STANDARD', 'AUTHORIZED', 910000000000001702, '0');
INSERT INTO "credit_customer_guarantor" ("id", "apply_id", "customer_id", "document_type", "guarantor_customer_id", "guarantor_document_type", "consent_status", "consent_id", "del_flag") VALUES (910000000000002303, 910000000000000803, 910000000000004203, 'STANDARD', 910000000000004203, 'STANDARD', 'AUTHORIZED', 910000000000001703, '0');
INSERT INTO "credit_customer_guarantor" ("id", "apply_id", "customer_id", "document_type", "guarantor_customer_id", "guarantor_document_type", "consent_status", "consent_id", "del_flag") VALUES (910000000000002304, 910000000000000804, 910000000000004204, 'STANDARD', 910000000000004204, 'STANDARD', 'AUTHORIZED', 910000000000001704, '0');
INSERT INTO "credit_customer_guarantor" ("id", "apply_id", "customer_id", "document_type", "guarantor_customer_id", "guarantor_document_type", "consent_status", "consent_id", "del_flag") VALUES (910000000000002305, 910000000000000805, 910000000000004205, 'STANDARD', 910000000000004205, 'STANDARD', 'AUTHORIZED', 910000000000001705, '0');
INSERT INTO "credit_customer_guarantor" ("id", "apply_id", "customer_id", "document_type", "guarantor_customer_id", "guarantor_document_type", "consent_status", "consent_id", "del_flag") VALUES (910000000000002306, 910000000000000806, 910000000000004206, 'STANDARD', 910000000000004206, 'STANDARD', 'AUTHORIZED', 910000000000001706, '0');
INSERT INTO "credit_customer_guarantor" ("id", "apply_id", "customer_id", "document_type", "guarantor_customer_id", "guarantor_document_type", "consent_status", "consent_id", "del_flag") VALUES (910000000000002307, 910000000000000807, 910000000000004207, 'STANDARD', 910000000000004207, 'STANDARD', 'AUTHORIZED', 910000000000001707, '0');
INSERT INTO "credit_customer_guarantor" ("id", "apply_id", "customer_id", "document_type", "guarantor_customer_id", "guarantor_document_type", "consent_status", "consent_id", "del_flag") VALUES (910000000000002308, 910000000000000808, 910000000000004208, 'STANDARD', 910000000000004208, 'STANDARD', 'AUTHORIZED', 910000000000001708, '0');
INSERT INTO "credit_customer_guarantor" ("id", "apply_id", "customer_id", "document_type", "guarantor_customer_id", "guarantor_document_type", "consent_status", "consent_id", "del_flag") VALUES (910000000000002309, 910000000000000809, 910000000000004209, 'STANDARD', 910000000000004209, 'STANDARD', 'AUTHORIZED', 910000000000001709, '0');

-- credit_customer_verification (10 test rows)
INSERT INTO "credit_customer_verification" ("id", "apply_id", "customer_id", "document_type", "check_type", "del_flag") VALUES (910000000000002400, 910000000000000800, 910000000000004200, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_verification" ("id", "apply_id", "customer_id", "document_type", "check_type", "del_flag") VALUES (910000000000002401, 910000000000000801, 910000000000004201, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_verification" ("id", "apply_id", "customer_id", "document_type", "check_type", "del_flag") VALUES (910000000000002402, 910000000000000802, 910000000000004202, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_verification" ("id", "apply_id", "customer_id", "document_type", "check_type", "del_flag") VALUES (910000000000002403, 910000000000000803, 910000000000004203, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_verification" ("id", "apply_id", "customer_id", "document_type", "check_type", "del_flag") VALUES (910000000000002404, 910000000000000804, 910000000000004204, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_verification" ("id", "apply_id", "customer_id", "document_type", "check_type", "del_flag") VALUES (910000000000002405, 910000000000000805, 910000000000004205, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_verification" ("id", "apply_id", "customer_id", "document_type", "check_type", "del_flag") VALUES (910000000000002406, 910000000000000806, 910000000000004206, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_verification" ("id", "apply_id", "customer_id", "document_type", "check_type", "del_flag") VALUES (910000000000002407, 910000000000000807, 910000000000004207, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_verification" ("id", "apply_id", "customer_id", "document_type", "check_type", "del_flag") VALUES (910000000000002408, 910000000000000808, 910000000000004208, 'STANDARD', 'STANDARD', '0');
INSERT INTO "credit_customer_verification" ("id", "apply_id", "customer_id", "document_type", "check_type", "del_flag") VALUES (910000000000002409, 910000000000000809, 910000000000004209, 'STANDARD', 'STANDARD', '0');

-- credit_identity_callback_event (10 test rows)
INSERT INTO "credit_identity_callback_event" ("event_pk", "provider", "event_kind", "event_key_hash", "event_type", "apply_id", "customer_id", "status", "payload_hash", "received_time") VALUES (910000000000002500, 'TEST_PROVIDER_1', 'TEST_EVENT_KIND_1', 'd8ec2a1dc0743b93ba41006c7b9da9a4808bdfb28c0f0c93110376bdac19a236', 'STANDARD', 910000000000000800, 910000000000004200, 'RECEIVED', '0535e32d7b3b7c77e7b25a38d2b4f184f818a3e86912d603c70216342bdb5dcf', '2026-01-01 00:00:00');
INSERT INTO "credit_identity_callback_event" ("event_pk", "provider", "event_kind", "event_key_hash", "event_type", "apply_id", "customer_id", "status", "payload_hash", "received_time") VALUES (910000000000002501, 'TEST_PROVIDER_2', 'TEST_EVENT_KIND_2', '7e58461c4821b2e489677a87f91a6619226238b7aa341eb9bce8979f684c927f', 'STANDARD', 910000000000000801, 910000000000004201, 'RECEIVED', 'e437dbf2d0727e4c79115f0435445d375b751a5047f563626e7cd956177e5a32', '2026-01-01 00:00:01');
INSERT INTO "credit_identity_callback_event" ("event_pk", "provider", "event_kind", "event_key_hash", "event_type", "apply_id", "customer_id", "status", "payload_hash", "received_time") VALUES (910000000000002502, 'TEST_PROVIDER_3', 'TEST_EVENT_KIND_3', '4a2d14951b50a70aef28a78228a143daef7101141181d74dabe292eb34c4f8ab', 'STANDARD', 910000000000000802, 910000000000004202, 'RECEIVED', '616b50f5a4e7e386e6918fe24bd11d783a62c194c1fcc9cace69402a1ce8e014', '2026-01-01 00:00:02');
INSERT INTO "credit_identity_callback_event" ("event_pk", "provider", "event_kind", "event_key_hash", "event_type", "apply_id", "customer_id", "status", "payload_hash", "received_time") VALUES (910000000000002503, 'TEST_PROVIDER_4', 'TEST_EVENT_KIND_4', 'aa6a5234ace196f43516ac8fa5af86e9e098042a1cde1e978a1d4f7c72e8addc', 'STANDARD', 910000000000000803, 910000000000004203, 'RECEIVED', 'abcbc8ce7b6af4b0f56ce55a91407939f3246f6649861db230648a0383ba3647', '2026-01-01 00:00:03');
INSERT INTO "credit_identity_callback_event" ("event_pk", "provider", "event_kind", "event_key_hash", "event_type", "apply_id", "customer_id", "status", "payload_hash", "received_time") VALUES (910000000000002504, 'TEST_PROVIDER_5', 'TEST_EVENT_KIND_5', 'cc65262e1fd412f9df7aeec65402275529d1dc81b7390a7efc4062e57f3da84a', 'STANDARD', 910000000000000804, 910000000000004204, 'RECEIVED', 'f227c96f0a1f70fc1a1c970aace4af8b097989bf2522f6d82d7884db3c55aa32', '2026-01-01 00:00:04');
INSERT INTO "credit_identity_callback_event" ("event_pk", "provider", "event_kind", "event_key_hash", "event_type", "apply_id", "customer_id", "status", "payload_hash", "received_time") VALUES (910000000000002505, 'TEST_PROVIDER_6', 'TEST_EVENT_KIND_6', 'ea9a43dee63883a1d1d7ddb5f5d19a4af5a12aa8c8014bb301210aa1a5dd59dc', 'STANDARD', 910000000000000805, 910000000000004205, 'RECEIVED', 'c47a712ffae88c35d23df9c2f2c16b01709aa3b588959180cb355f806f4344cc', '2026-01-01 00:00:05');
INSERT INTO "credit_identity_callback_event" ("event_pk", "provider", "event_kind", "event_key_hash", "event_type", "apply_id", "customer_id", "status", "payload_hash", "received_time") VALUES (910000000000002506, 'TEST_PROVIDER_7', 'TEST_EVENT_KIND_7', '330b562019467a8b1d4d584ca0246910050cdbc1b7b108bd055e5c3552dd53d2', 'STANDARD', 910000000000000806, 910000000000004206, 'RECEIVED', '591c146b8ef4af95fc44f543148e8ef13ec60c9b8967bf59712291da165ea6ab', '2026-01-01 00:00:06');
INSERT INTO "credit_identity_callback_event" ("event_pk", "provider", "event_kind", "event_key_hash", "event_type", "apply_id", "customer_id", "status", "payload_hash", "received_time") VALUES (910000000000002507, 'TEST_PROVIDER_8', 'TEST_EVENT_KIND_8', '82bdb0c66db4c4470f11a08d1172fd067021b20c4e7a4b22cfc5f839ab749754', 'STANDARD', 910000000000000807, 910000000000004207, 'RECEIVED', '7198f3d280e55b61fc047f1a076328d0db1cb21ba2f5f91779337d5b7a17c527', '2026-01-01 00:00:07');
INSERT INTO "credit_identity_callback_event" ("event_pk", "provider", "event_kind", "event_key_hash", "event_type", "apply_id", "customer_id", "status", "payload_hash", "received_time") VALUES (910000000000002508, 'TEST_PROVIDER_9', 'TEST_EVENT_KIND_9', 'fc11d0a3a5b0d1500d3ef94307fd436cf2988cab340faf177f712bc3b888768d', 'STANDARD', 910000000000000808, 910000000000004208, 'RECEIVED', 'dfc9b748d3eb5a661bbeff361224ced98bd9ba089ae84797a9d8385ef74645d0', '2026-01-01 00:00:08');
INSERT INTO "credit_identity_callback_event" ("event_pk", "provider", "event_kind", "event_key_hash", "event_type", "apply_id", "customer_id", "status", "payload_hash", "received_time") VALUES (910000000000002509, 'TEST_PROVIDER_10', 'TEST_EVENT_KIND_10', '30548de1f77b7517391571da0fd21b4f0fca78392ebcd0c76a529e48fe2e7d7c', 'STANDARD', 910000000000000809, 910000000000004209, 'RECEIVED', '58b485c193b2e6e56795320106e9e685e0527079b5e3b9e9de2e38b9c4301efa', '2026-01-01 00:00:09');

-- credit_identity_verification (10 test rows)
INSERT INTO "credit_identity_verification" ("verification_id", "verification_request_id", "apply_id", "credit_apply_no", "mall_order_no", "customer_id", "verification_type", "request_hash", "provider", "status", "required_flag", "valid_flag", "active_key", "document_hash", "manual_review_status", "evidence_retain_until") VALUES (910000000000002600, 'TEST_VERIFICATION_REQUEST_ID_1', 910000000000000800, 'TEST_CREDIT_APPLY_NO_1', 'TEST_MALL_ORDER_NO_1', 910000000000004200, 'OCR', 'b1232d40c18c71a635f7aac22593c22a02dd25d65a5df6d08189ab395b2b5534', 'TEST_PROVIDER_1', 'PROCESSING', TRUE, 'Y', 'TEST_ACTIVE_KEY_1', '959c133ee74839b3ea081182f9514ee81fce7e945251d4a3ff95396f57263c53', 'PENDING', '2026-01-08 00:00:00');
INSERT INTO "credit_identity_verification" ("verification_id", "verification_request_id", "apply_id", "credit_apply_no", "mall_order_no", "customer_id", "verification_type", "request_hash", "provider", "status", "required_flag", "valid_flag", "active_key", "document_hash", "manual_review_status", "evidence_retain_until") VALUES (910000000000002601, 'TEST_VERIFICATION_REQUEST_ID_2', 910000000000000801, 'TEST_CREDIT_APPLY_NO_2', 'TEST_MALL_ORDER_NO_2', 910000000000004201, 'OCR', '29880d7b1030a7892cdebdfc641ca3e17fef65854e3b941a4fe0339003e6a5b8', 'TEST_PROVIDER_2', 'PROCESSING', TRUE, 'Y', 'TEST_ACTIVE_KEY_2', '26c68f08ba0d1b42bb868cc39ec50d4f081ad40f7ece7d0986ac5452202b85f5', 'PENDING', '2026-01-08 00:00:01');
INSERT INTO "credit_identity_verification" ("verification_id", "verification_request_id", "apply_id", "credit_apply_no", "mall_order_no", "customer_id", "verification_type", "request_hash", "provider", "status", "required_flag", "valid_flag", "active_key", "document_hash", "manual_review_status", "evidence_retain_until") VALUES (910000000000002602, 'TEST_VERIFICATION_REQUEST_ID_3', 910000000000000802, 'TEST_CREDIT_APPLY_NO_3', 'TEST_MALL_ORDER_NO_3', 910000000000004202, 'OCR', '06edc518a52b646640cb1c7655884e9a8a76b35e406cedda96910a44a1a75b70', 'TEST_PROVIDER_3', 'PROCESSING', TRUE, 'Y', 'TEST_ACTIVE_KEY_3', '8147ebf2a727b8f9a2e1af559a3c8e089d089966be12c56a5c881bb7440758f0', 'PENDING', '2026-01-08 00:00:02');
INSERT INTO "credit_identity_verification" ("verification_id", "verification_request_id", "apply_id", "credit_apply_no", "mall_order_no", "customer_id", "verification_type", "request_hash", "provider", "status", "required_flag", "valid_flag", "active_key", "document_hash", "manual_review_status", "evidence_retain_until") VALUES (910000000000002603, 'TEST_VERIFICATION_REQUEST_ID_4', 910000000000000803, 'TEST_CREDIT_APPLY_NO_4', 'TEST_MALL_ORDER_NO_4', 910000000000004203, 'OCR', 'b1ac6469aa1a8bdae66c543b7d8bcc6b95d568c5653c89cdd5a4f4b1dcd50494', 'TEST_PROVIDER_4', 'PROCESSING', TRUE, 'Y', 'TEST_ACTIVE_KEY_4', 'd810b6e06c3e26ece630ce27b4155312427f0379ccb182e675094c6c34ffafaf', 'PENDING', '2026-01-08 00:00:03');
INSERT INTO "credit_identity_verification" ("verification_id", "verification_request_id", "apply_id", "credit_apply_no", "mall_order_no", "customer_id", "verification_type", "request_hash", "provider", "status", "required_flag", "valid_flag", "active_key", "document_hash", "manual_review_status", "evidence_retain_until") VALUES (910000000000002604, 'TEST_VERIFICATION_REQUEST_ID_5', 910000000000000804, 'TEST_CREDIT_APPLY_NO_5', 'TEST_MALL_ORDER_NO_5', 910000000000004204, 'OCR', '3c7f499a76a7b929a0e10d3312767d1fff16142d42ed6cc0929032b318a04da7', 'TEST_PROVIDER_5', 'PROCESSING', TRUE, 'Y', 'TEST_ACTIVE_KEY_5', 'e58cc8c7859fc1d9eb3bab62a517c17cd41dc6737fde9241eaf0ccfa9fc8d6d6', 'PENDING', '2026-01-08 00:00:04');
INSERT INTO "credit_identity_verification" ("verification_id", "verification_request_id", "apply_id", "credit_apply_no", "mall_order_no", "customer_id", "verification_type", "request_hash", "provider", "status", "required_flag", "valid_flag", "active_key", "document_hash", "manual_review_status", "evidence_retain_until") VALUES (910000000000002605, 'TEST_VERIFICATION_REQUEST_ID_6', 910000000000000805, 'TEST_CREDIT_APPLY_NO_6', 'TEST_MALL_ORDER_NO_6', 910000000000004205, 'OCR', 'c58dadef1b1c93fd760cc6a2c06c376b57b6cd60577164df6cc3ca81fc9b55a2', 'TEST_PROVIDER_6', 'PROCESSING', TRUE, 'Y', 'TEST_ACTIVE_KEY_6', '500748bc7dbe7a15459630548821c275314a8517fd51f910ac2217b775334712', 'PENDING', '2026-01-08 00:00:05');
INSERT INTO "credit_identity_verification" ("verification_id", "verification_request_id", "apply_id", "credit_apply_no", "mall_order_no", "customer_id", "verification_type", "request_hash", "provider", "status", "required_flag", "valid_flag", "active_key", "document_hash", "manual_review_status", "evidence_retain_until") VALUES (910000000000002606, 'TEST_VERIFICATION_REQUEST_ID_7', 910000000000000806, 'TEST_CREDIT_APPLY_NO_7', 'TEST_MALL_ORDER_NO_7', 910000000000004206, 'OCR', '2f26b2443e1129ec799037b6527ad276990f7a5e441ab8cc1aea73ac88eb55f2', 'TEST_PROVIDER_7', 'PROCESSING', TRUE, 'Y', 'TEST_ACTIVE_KEY_7', '2025cb63feb42b76b063c6953ebfa43ea5378c0ddc6f0ce4dffa46d232fc284c', 'PENDING', '2026-01-08 00:00:06');
INSERT INTO "credit_identity_verification" ("verification_id", "verification_request_id", "apply_id", "credit_apply_no", "mall_order_no", "customer_id", "verification_type", "request_hash", "provider", "status", "required_flag", "valid_flag", "active_key", "document_hash", "manual_review_status", "evidence_retain_until") VALUES (910000000000002607, 'TEST_VERIFICATION_REQUEST_ID_8', 910000000000000807, 'TEST_CREDIT_APPLY_NO_8', 'TEST_MALL_ORDER_NO_8', 910000000000004207, 'OCR', '7131819b4c179afd9723b87aa7ebdc0beec4061446eb33f08842dbdbaad6b067', 'TEST_PROVIDER_8', 'PROCESSING', TRUE, 'Y', 'TEST_ACTIVE_KEY_8', '8b6a8496a866ed0b31ee322ff404d365f437a2ee4dc02a3600e74063de1d65db', 'PENDING', '2026-01-08 00:00:07');
INSERT INTO "credit_identity_verification" ("verification_id", "verification_request_id", "apply_id", "credit_apply_no", "mall_order_no", "customer_id", "verification_type", "request_hash", "provider", "status", "required_flag", "valid_flag", "active_key", "document_hash", "manual_review_status", "evidence_retain_until") VALUES (910000000000002608, 'TEST_VERIFICATION_REQUEST_ID_9', 910000000000000808, 'TEST_CREDIT_APPLY_NO_9', 'TEST_MALL_ORDER_NO_9', 910000000000004208, 'OCR', '288c65a0ae307c818b21209b16f7820d436df6ecb5b7ef2d447bc8f9cb71181f', 'TEST_PROVIDER_9', 'PROCESSING', TRUE, 'Y', 'TEST_ACTIVE_KEY_9', '5b9f838da1adc3127c2c642cbab6d921915c09de48678682c311a61f7e7f7c6d', 'PENDING', '2026-01-08 00:00:08');
INSERT INTO "credit_identity_verification" ("verification_id", "verification_request_id", "apply_id", "credit_apply_no", "mall_order_no", "customer_id", "verification_type", "request_hash", "provider", "status", "required_flag", "valid_flag", "active_key", "document_hash", "manual_review_status", "evidence_retain_until") VALUES (910000000000002609, 'TEST_VERIFICATION_REQUEST_ID_10', 910000000000000809, 'TEST_CREDIT_APPLY_NO_10', 'TEST_MALL_ORDER_NO_10', 910000000000004209, 'OCR', 'cce52cb48aab0674f7105bf5b31669d982f0f53a03895e824c0c3e20121cb4e7', 'TEST_PROVIDER_10', 'PROCESSING', TRUE, 'Y', 'TEST_ACTIVE_KEY_10', '2824056b3841c7d8ca31e8bc7b0f11df2e308c7c2a959180755b332b300b9f73', 'PENDING', '2026-01-08 00:00:09');

-- credit_identity_verification_result (10 test rows)
INSERT INTO "credit_identity_verification_result" ("result_id", "verification_request_id", "apply_id", "observation_type", "status") VALUES (910000000000002700, 'TEST_VERIFICATION_REQUEST_ID_1', 910000000000000800, 'PROVIDER_START', 'PASS');
INSERT INTO "credit_identity_verification_result" ("result_id", "verification_request_id", "apply_id", "observation_type", "status") VALUES (910000000000002701, 'TEST_VERIFICATION_REQUEST_ID_2', 910000000000000801, 'PROVIDER_START', 'PASS');
INSERT INTO "credit_identity_verification_result" ("result_id", "verification_request_id", "apply_id", "observation_type", "status") VALUES (910000000000002702, 'TEST_VERIFICATION_REQUEST_ID_3', 910000000000000802, 'PROVIDER_START', 'PASS');
INSERT INTO "credit_identity_verification_result" ("result_id", "verification_request_id", "apply_id", "observation_type", "status") VALUES (910000000000002703, 'TEST_VERIFICATION_REQUEST_ID_4', 910000000000000803, 'PROVIDER_START', 'PASS');
INSERT INTO "credit_identity_verification_result" ("result_id", "verification_request_id", "apply_id", "observation_type", "status") VALUES (910000000000002704, 'TEST_VERIFICATION_REQUEST_ID_5', 910000000000000804, 'PROVIDER_START', 'PASS');
INSERT INTO "credit_identity_verification_result" ("result_id", "verification_request_id", "apply_id", "observation_type", "status") VALUES (910000000000002705, 'TEST_VERIFICATION_REQUEST_ID_6', 910000000000000805, 'PROVIDER_START', 'PASS');
INSERT INTO "credit_identity_verification_result" ("result_id", "verification_request_id", "apply_id", "observation_type", "status") VALUES (910000000000002706, 'TEST_VERIFICATION_REQUEST_ID_7', 910000000000000806, 'PROVIDER_START', 'PASS');
INSERT INTO "credit_identity_verification_result" ("result_id", "verification_request_id", "apply_id", "observation_type", "status") VALUES (910000000000002707, 'TEST_VERIFICATION_REQUEST_ID_8', 910000000000000807, 'PROVIDER_START', 'PASS');
INSERT INTO "credit_identity_verification_result" ("result_id", "verification_request_id", "apply_id", "observation_type", "status") VALUES (910000000000002708, 'TEST_VERIFICATION_REQUEST_ID_9', 910000000000000808, 'PROVIDER_START', 'PASS');
INSERT INTO "credit_identity_verification_result" ("result_id", "verification_request_id", "apply_id", "observation_type", "status") VALUES (910000000000002709, 'TEST_VERIFICATION_REQUEST_ID_10', 910000000000000809, 'PROVIDER_START', 'PASS');

-- credit_installment_command (10 test rows)
INSERT INTO "credit_installment_command" ("command_id", "request_id", "command_type", "apply_id", "mall_order_no", "customer_id", "consent_type", "plan_id", "plan_version", "contract_id", "contract_version", "request_hash", "receipt_no", "status") VALUES (910000000000002800, 'TEST_REQUEST_ID_1', 'PLAN_CONFIRM', 910000000000000800, 'TEST_MALL_ORDER_NO_1', 910000000000004200, 'STANDARD', 'TEST_PLAN_ID_1', 1, 910000000000001000, 1, '11f4ecdca680ed6eaf61b96f3267acf93fe2c842623a78b19dadb0a0c46f94e7', 'TEST_RECEIPT_NO_1', 'SUCCESS');
INSERT INTO "credit_installment_command" ("command_id", "request_id", "command_type", "apply_id", "mall_order_no", "customer_id", "consent_type", "plan_id", "plan_version", "contract_id", "contract_version", "request_hash", "receipt_no", "status") VALUES (910000000000002801, 'TEST_REQUEST_ID_2', 'PLAN_CONFIRM', 910000000000000801, 'TEST_MALL_ORDER_NO_2', 910000000000004201, 'STANDARD', 'TEST_PLAN_ID_2', 2, 910000000000001001, 2, 'b9b66e545fe0598872e60350f57f0dc3bf73e4e40b65bb4d8d0463f5625b1044', 'TEST_RECEIPT_NO_2', 'SUCCESS');
INSERT INTO "credit_installment_command" ("command_id", "request_id", "command_type", "apply_id", "mall_order_no", "customer_id", "consent_type", "plan_id", "plan_version", "contract_id", "contract_version", "request_hash", "receipt_no", "status") VALUES (910000000000002802, 'TEST_REQUEST_ID_3', 'PLAN_CONFIRM', 910000000000000802, 'TEST_MALL_ORDER_NO_3', 910000000000004202, 'STANDARD', 'TEST_PLAN_ID_3', 3, 910000000000001002, 3, '0815ebc09533371c8edb639244c551d2b4547bb045be478d45a055e58c9e03c3', 'TEST_RECEIPT_NO_3', 'SUCCESS');
INSERT INTO "credit_installment_command" ("command_id", "request_id", "command_type", "apply_id", "mall_order_no", "customer_id", "consent_type", "plan_id", "plan_version", "contract_id", "contract_version", "request_hash", "receipt_no", "status") VALUES (910000000000002803, 'TEST_REQUEST_ID_4', 'PLAN_CONFIRM', 910000000000000803, 'TEST_MALL_ORDER_NO_4', 910000000000004203, 'STANDARD', 'TEST_PLAN_ID_4', 4, 910000000000001003, 4, 'f96f3929f3bbbf1def3bd2cf8034b4a42736782b3829294765bac75625082a77', 'TEST_RECEIPT_NO_4', 'SUCCESS');
INSERT INTO "credit_installment_command" ("command_id", "request_id", "command_type", "apply_id", "mall_order_no", "customer_id", "consent_type", "plan_id", "plan_version", "contract_id", "contract_version", "request_hash", "receipt_no", "status") VALUES (910000000000002804, 'TEST_REQUEST_ID_5', 'PLAN_CONFIRM', 910000000000000804, 'TEST_MALL_ORDER_NO_5', 910000000000004204, 'STANDARD', 'TEST_PLAN_ID_5', 5, 910000000000001004, 5, '138a242b37791213f4f2f3ed932544f88a9cf5b9e3c89ea9d9601131c3c6129a', 'TEST_RECEIPT_NO_5', 'SUCCESS');
INSERT INTO "credit_installment_command" ("command_id", "request_id", "command_type", "apply_id", "mall_order_no", "customer_id", "consent_type", "plan_id", "plan_version", "contract_id", "contract_version", "request_hash", "receipt_no", "status") VALUES (910000000000002805, 'TEST_REQUEST_ID_6', 'PLAN_CONFIRM', 910000000000000805, 'TEST_MALL_ORDER_NO_6', 910000000000004205, 'STANDARD', 'TEST_PLAN_ID_6', 6, 910000000000001005, 6, 'c7d59a83a1347948b9cf17f7a4433e0ae52e889e4ea36701cfc6a95bce87abe7', 'TEST_RECEIPT_NO_6', 'SUCCESS');
INSERT INTO "credit_installment_command" ("command_id", "request_id", "command_type", "apply_id", "mall_order_no", "customer_id", "consent_type", "plan_id", "plan_version", "contract_id", "contract_version", "request_hash", "receipt_no", "status") VALUES (910000000000002806, 'TEST_REQUEST_ID_7', 'PLAN_CONFIRM', 910000000000000806, 'TEST_MALL_ORDER_NO_7', 910000000000004206, 'STANDARD', 'TEST_PLAN_ID_7', 7, 910000000000001006, 7, '61beee2995ebb7f13d0faa4ef91fdf5a840727b82385daf7c694f81be1f62ab4', 'TEST_RECEIPT_NO_7', 'SUCCESS');
INSERT INTO "credit_installment_command" ("command_id", "request_id", "command_type", "apply_id", "mall_order_no", "customer_id", "consent_type", "plan_id", "plan_version", "contract_id", "contract_version", "request_hash", "receipt_no", "status") VALUES (910000000000002807, 'TEST_REQUEST_ID_8', 'PLAN_CONFIRM', 910000000000000807, 'TEST_MALL_ORDER_NO_8', 910000000000004207, 'STANDARD', 'TEST_PLAN_ID_8', 8, 910000000000001007, 8, '974d2a52cbc3a6d5a6176bfe4e59895168efc9648dc854f19fddad90bb639180', 'TEST_RECEIPT_NO_8', 'SUCCESS');
INSERT INTO "credit_installment_command" ("command_id", "request_id", "command_type", "apply_id", "mall_order_no", "customer_id", "consent_type", "plan_id", "plan_version", "contract_id", "contract_version", "request_hash", "receipt_no", "status") VALUES (910000000000002808, 'TEST_REQUEST_ID_9', 'PLAN_CONFIRM', 910000000000000808, 'TEST_MALL_ORDER_NO_9', 910000000000004208, 'STANDARD', 'TEST_PLAN_ID_9', 9, 910000000000001008, 9, 'bfb9a9618e301f0f497a2b0e3dc3acf7afaa23c47adba158adb6f181f4df1c21', 'TEST_RECEIPT_NO_9', 'SUCCESS');
INSERT INTO "credit_installment_command" ("command_id", "request_id", "command_type", "apply_id", "mall_order_no", "customer_id", "consent_type", "plan_id", "plan_version", "contract_id", "contract_version", "request_hash", "receipt_no", "status") VALUES (910000000000002809, 'TEST_REQUEST_ID_10', 'PLAN_CONFIRM', 910000000000000809, 'TEST_MALL_ORDER_NO_10', 910000000000004209, 'STANDARD', 'TEST_PLAN_ID_10', 10, 910000000000001009, 10, 'bc9d7bd009b81d1bae6fa4aacecdd242207ef6d90661d304d993529ca2f43561', 'TEST_RECEIPT_NO_10', 'SUCCESS');

-- credit_installment_intake (10 test rows)
INSERT INTO "credit_installment_intake" ("intake_id", "request_id", "apply_id", "mall_order_no", "customer_id", "request_hash", "payload_json", "receive_time") VALUES (910000000000002900, 'TEST_REQUEST_ID_1', 910000000000000800, 'TEST_MALL_ORDER_NO_1', 910000000000004200, '022333ebdc58999b525a938eae52d134129bccff09284a1f21f7196f0c2df1d6', '{}', '2026-01-01 00:00:00');
INSERT INTO "credit_installment_intake" ("intake_id", "request_id", "apply_id", "mall_order_no", "customer_id", "request_hash", "payload_json", "receive_time") VALUES (910000000000002901, 'TEST_REQUEST_ID_2', 910000000000000801, 'TEST_MALL_ORDER_NO_2', 910000000000004201, '1ce6ebb991ab7059a7f75470df2be5123b5da5e3f745ea236cfb2fc59a66a4f3', '{}', '2026-01-01 01:00:00');
INSERT INTO "credit_installment_intake" ("intake_id", "request_id", "apply_id", "mall_order_no", "customer_id", "request_hash", "payload_json", "receive_time") VALUES (910000000000002902, 'TEST_REQUEST_ID_3', 910000000000000802, 'TEST_MALL_ORDER_NO_3', 910000000000004202, '90ed7ceec93d3a8f30fc55f3e5047793153aeb213ab04c1115e8237743f36035', '{}', '2026-01-01 02:00:00');
INSERT INTO "credit_installment_intake" ("intake_id", "request_id", "apply_id", "mall_order_no", "customer_id", "request_hash", "payload_json", "receive_time") VALUES (910000000000002903, 'TEST_REQUEST_ID_4', 910000000000000803, 'TEST_MALL_ORDER_NO_4', 910000000000004203, 'a6aab93eb406e9d87f4f1fe81d957cc204f99cc712c90d7167bdfd520db7651c', '{}', '2026-01-01 03:00:00');
INSERT INTO "credit_installment_intake" ("intake_id", "request_id", "apply_id", "mall_order_no", "customer_id", "request_hash", "payload_json", "receive_time") VALUES (910000000000002904, 'TEST_REQUEST_ID_5', 910000000000000804, 'TEST_MALL_ORDER_NO_5', 910000000000004204, '03c4e34f177f48afdbe2310663224186e7361c8ea96cf107743617f36b904da6', '{}', '2026-01-01 04:00:00');
INSERT INTO "credit_installment_intake" ("intake_id", "request_id", "apply_id", "mall_order_no", "customer_id", "request_hash", "payload_json", "receive_time") VALUES (910000000000002905, 'TEST_REQUEST_ID_6', 910000000000000805, 'TEST_MALL_ORDER_NO_6', 910000000000004205, '714caa6dc65d0863aeb216b33755840b491cecc143f65440bce184af3e7a311c', '{}', '2026-01-01 05:00:00');
INSERT INTO "credit_installment_intake" ("intake_id", "request_id", "apply_id", "mall_order_no", "customer_id", "request_hash", "payload_json", "receive_time") VALUES (910000000000002906, 'TEST_REQUEST_ID_7', 910000000000000806, 'TEST_MALL_ORDER_NO_7', 910000000000004206, 'b3b2d7fc1b00adae3913dac25267cf07795ee46136af17203f021cb7807536e5', '{}', '2026-01-01 06:00:00');
INSERT INTO "credit_installment_intake" ("intake_id", "request_id", "apply_id", "mall_order_no", "customer_id", "request_hash", "payload_json", "receive_time") VALUES (910000000000002907, 'TEST_REQUEST_ID_8', 910000000000000807, 'TEST_MALL_ORDER_NO_8', 910000000000004207, 'ab32fdc6968bfe7f02a42a748a24a9143e420b31aecef05034df900cf7fe8ac2', '{}', '2026-01-01 07:00:00');
INSERT INTO "credit_installment_intake" ("intake_id", "request_id", "apply_id", "mall_order_no", "customer_id", "request_hash", "payload_json", "receive_time") VALUES (910000000000002908, 'TEST_REQUEST_ID_9', 910000000000000808, 'TEST_MALL_ORDER_NO_9', 910000000000004208, 'fbaeb533d814b471f43a1035300b3f822db0ff1bd0a190f4add16bcf4ad49e27', '{}', '2026-01-01 08:00:00');
INSERT INTO "credit_installment_intake" ("intake_id", "request_id", "apply_id", "mall_order_no", "customer_id", "request_hash", "payload_json", "receive_time") VALUES (910000000000002909, 'TEST_REQUEST_ID_10', 910000000000000809, 'TEST_MALL_ORDER_NO_10', 910000000000004209, '8ad07d35c447b2269be088ffcb4b08e84701ca04e18a4efb29e572bb1ef679a3', '{}', '2026-01-01 09:00:00');

-- credit_installment_supplement (10 test rows)
INSERT INTO "credit_installment_supplement" ("supplement_id", "request_id", "apply_id", "mall_order_no", "customer_id", "risk_decision_id", "item_code", "request_hash", "receipt_no", "status", "reassessment_decision_id", "review_status", "submitted_time") VALUES (910000000000003000, 'TEST_REQUEST_ID_1', 910000000000000800, 'TEST_MALL_ORDER_NO_1', 910000000000004200, 910000000000008000, 'TEST_ITEM_CODE_1', 'be240aa7346b69f8ea77cbc605e4bef0e437a43f0dcee49b703d3f244b596ee1', 'TEST_RECEIPT_NO_1', 'PROCESSING', 910000000000008000, 'STANDARD', '2026-01-01 00:00:00');
INSERT INTO "credit_installment_supplement" ("supplement_id", "request_id", "apply_id", "mall_order_no", "customer_id", "risk_decision_id", "item_code", "request_hash", "receipt_no", "status", "reassessment_decision_id", "review_status", "submitted_time") VALUES (910000000000003001, 'TEST_REQUEST_ID_2', 910000000000000801, 'TEST_MALL_ORDER_NO_2', 910000000000004201, 910000000000008001, 'TEST_ITEM_CODE_2', '3406f8472ce32f6a997703127aa66bb978d2a79154c6aa2bb86644724d01eb8c', 'TEST_RECEIPT_NO_2', 'PROCESSING', 910000000000008001, 'STANDARD', '2026-01-01 00:00:01');
INSERT INTO "credit_installment_supplement" ("supplement_id", "request_id", "apply_id", "mall_order_no", "customer_id", "risk_decision_id", "item_code", "request_hash", "receipt_no", "status", "reassessment_decision_id", "review_status", "submitted_time") VALUES (910000000000003002, 'TEST_REQUEST_ID_3', 910000000000000802, 'TEST_MALL_ORDER_NO_3', 910000000000004202, 910000000000008002, 'TEST_ITEM_CODE_3', 'bfb370d286f9e79aca3acd8b992c3ecb9362cab49e8fdaa03113a46df51db681', 'TEST_RECEIPT_NO_3', 'PROCESSING', 910000000000008002, 'STANDARD', '2026-01-01 00:00:02');
INSERT INTO "credit_installment_supplement" ("supplement_id", "request_id", "apply_id", "mall_order_no", "customer_id", "risk_decision_id", "item_code", "request_hash", "receipt_no", "status", "reassessment_decision_id", "review_status", "submitted_time") VALUES (910000000000003003, 'TEST_REQUEST_ID_4', 910000000000000803, 'TEST_MALL_ORDER_NO_4', 910000000000004203, 910000000000008003, 'TEST_ITEM_CODE_4', '718001a102d15e0966de9f9f41257085bd402ea695b1a0a13bf7e56f3e23c5b2', 'TEST_RECEIPT_NO_4', 'PROCESSING', 910000000000008003, 'STANDARD', '2026-01-01 00:00:03');
INSERT INTO "credit_installment_supplement" ("supplement_id", "request_id", "apply_id", "mall_order_no", "customer_id", "risk_decision_id", "item_code", "request_hash", "receipt_no", "status", "reassessment_decision_id", "review_status", "submitted_time") VALUES (910000000000003004, 'TEST_REQUEST_ID_5', 910000000000000804, 'TEST_MALL_ORDER_NO_5', 910000000000004204, 910000000000008004, 'TEST_ITEM_CODE_5', 'd74d36badd43d442c1d895dcf319ce8b7a0f8defcde40292e506aacda6d1f67a', 'TEST_RECEIPT_NO_5', 'PROCESSING', 910000000000008004, 'STANDARD', '2026-01-01 00:00:04');
INSERT INTO "credit_installment_supplement" ("supplement_id", "request_id", "apply_id", "mall_order_no", "customer_id", "risk_decision_id", "item_code", "request_hash", "receipt_no", "status", "reassessment_decision_id", "review_status", "submitted_time") VALUES (910000000000003005, 'TEST_REQUEST_ID_6', 910000000000000805, 'TEST_MALL_ORDER_NO_6', 910000000000004205, 910000000000008005, 'TEST_ITEM_CODE_6', '02c21bbe4228aa2bdebfd6dfb5f43b9bdbfcd9236e5a64d2beb630d351c4d987', 'TEST_RECEIPT_NO_6', 'PROCESSING', 910000000000008005, 'STANDARD', '2026-01-01 00:00:05');
INSERT INTO "credit_installment_supplement" ("supplement_id", "request_id", "apply_id", "mall_order_no", "customer_id", "risk_decision_id", "item_code", "request_hash", "receipt_no", "status", "reassessment_decision_id", "review_status", "submitted_time") VALUES (910000000000003006, 'TEST_REQUEST_ID_7', 910000000000000806, 'TEST_MALL_ORDER_NO_7', 910000000000004206, 910000000000008006, 'TEST_ITEM_CODE_7', '3526689aefb77932153e0abdd7ef7834e5393dc85432b49501ac3d811577b2df', 'TEST_RECEIPT_NO_7', 'PROCESSING', 910000000000008006, 'STANDARD', '2026-01-01 00:00:06');
INSERT INTO "credit_installment_supplement" ("supplement_id", "request_id", "apply_id", "mall_order_no", "customer_id", "risk_decision_id", "item_code", "request_hash", "receipt_no", "status", "reassessment_decision_id", "review_status", "submitted_time") VALUES (910000000000003007, 'TEST_REQUEST_ID_8', 910000000000000807, 'TEST_MALL_ORDER_NO_8', 910000000000004207, 910000000000008007, 'TEST_ITEM_CODE_8', 'c5f43b4be05a1cb11a4cd4d7c832802ca2411564da040f8b144ae2f72f4985f7', 'TEST_RECEIPT_NO_8', 'PROCESSING', 910000000000008007, 'STANDARD', '2026-01-01 00:00:07');
INSERT INTO "credit_installment_supplement" ("supplement_id", "request_id", "apply_id", "mall_order_no", "customer_id", "risk_decision_id", "item_code", "request_hash", "receipt_no", "status", "reassessment_decision_id", "review_status", "submitted_time") VALUES (910000000000003008, 'TEST_REQUEST_ID_9', 910000000000000808, 'TEST_MALL_ORDER_NO_9', 910000000000004208, 910000000000008008, 'TEST_ITEM_CODE_9', 'f7e4f88620fa0af5715c1505307bb319e295b5e4fae307495d11c69b422f1d9c', 'TEST_RECEIPT_NO_9', 'PROCESSING', 910000000000008008, 'STANDARD', '2026-01-01 00:00:08');
INSERT INTO "credit_installment_supplement" ("supplement_id", "request_id", "apply_id", "mall_order_no", "customer_id", "risk_decision_id", "item_code", "request_hash", "receipt_no", "status", "reassessment_decision_id", "review_status", "submitted_time") VALUES (910000000000003009, 'TEST_REQUEST_ID_10', 910000000000000809, 'TEST_MALL_ORDER_NO_10', 910000000000004209, 910000000000008009, 'TEST_ITEM_CODE_10', 'dc9aec49ea8b4bd1f24c70c5fa9a8a9db4c16844da0a8013a93fcb3e52267049', 'TEST_RECEIPT_NO_10', 'PROCESSING', 910000000000008009, 'STANDARD', '2026-01-01 00:00:09');

-- credit_line (10 test rows)
INSERT INTO "credit_line" ("line_id", "credit_contract_id", "customer_id", "product_id", "currency", "biz_status", "del_flag") VALUES (910000000000003100, 910000000000001000, 910000000000004200, 910000000000004000, 'MXN', 'NORMAL', '0');
INSERT INTO "credit_line" ("line_id", "credit_contract_id", "customer_id", "product_id", "currency", "biz_status", "del_flag") VALUES (910000000000003101, 910000000000001001, 910000000000004201, 910000000000004001, 'MXN', 'NORMAL', '0');
INSERT INTO "credit_line" ("line_id", "credit_contract_id", "customer_id", "product_id", "currency", "biz_status", "del_flag") VALUES (910000000000003102, 910000000000001002, 910000000000004202, 910000000000004002, 'MXN', 'NORMAL', '0');
INSERT INTO "credit_line" ("line_id", "credit_contract_id", "customer_id", "product_id", "currency", "biz_status", "del_flag") VALUES (910000000000003103, 910000000000001003, 910000000000004203, 910000000000004003, 'MXN', 'NORMAL', '0');
INSERT INTO "credit_line" ("line_id", "credit_contract_id", "customer_id", "product_id", "currency", "biz_status", "del_flag") VALUES (910000000000003104, 910000000000001004, 910000000000004204, 910000000000004004, 'MXN', 'NORMAL', '0');
INSERT INTO "credit_line" ("line_id", "credit_contract_id", "customer_id", "product_id", "currency", "biz_status", "del_flag") VALUES (910000000000003105, 910000000000001005, 910000000000004205, 910000000000004005, 'MXN', 'NORMAL', '0');
INSERT INTO "credit_line" ("line_id", "credit_contract_id", "customer_id", "product_id", "currency", "biz_status", "del_flag") VALUES (910000000000003106, 910000000000001006, 910000000000004206, 910000000000004006, 'MXN', 'NORMAL', '0');
INSERT INTO "credit_line" ("line_id", "credit_contract_id", "customer_id", "product_id", "currency", "biz_status", "del_flag") VALUES (910000000000003107, 910000000000001007, 910000000000004207, 910000000000004007, 'MXN', 'NORMAL', '0');
INSERT INTO "credit_line" ("line_id", "credit_contract_id", "customer_id", "product_id", "currency", "biz_status", "del_flag") VALUES (910000000000003108, 910000000000001008, 910000000000004208, 910000000000004008, 'MXN', 'NORMAL', '0');
INSERT INTO "credit_line" ("line_id", "credit_contract_id", "customer_id", "product_id", "currency", "biz_status", "del_flag") VALUES (910000000000003109, 910000000000001009, 910000000000004209, 910000000000004009, 'MXN', 'NORMAL', '0');

-- credit_line_log (10 test rows)
INSERT INTO "credit_line_log" ("log_id", "line_id", "change_type", "ref_type", "del_flag") VALUES (910000000000003200, 910000000000003100, 'OCCUPY', 'LOAN', '0');
INSERT INTO "credit_line_log" ("log_id", "line_id", "change_type", "ref_type", "del_flag") VALUES (910000000000003201, 910000000000003101, 'OCCUPY', 'LOAN', '0');
INSERT INTO "credit_line_log" ("log_id", "line_id", "change_type", "ref_type", "del_flag") VALUES (910000000000003202, 910000000000003102, 'OCCUPY', 'LOAN', '0');
INSERT INTO "credit_line_log" ("log_id", "line_id", "change_type", "ref_type", "del_flag") VALUES (910000000000003203, 910000000000003103, 'OCCUPY', 'LOAN', '0');
INSERT INTO "credit_line_log" ("log_id", "line_id", "change_type", "ref_type", "del_flag") VALUES (910000000000003204, 910000000000003104, 'OCCUPY', 'LOAN', '0');
INSERT INTO "credit_line_log" ("log_id", "line_id", "change_type", "ref_type", "del_flag") VALUES (910000000000003205, 910000000000003105, 'OCCUPY', 'LOAN', '0');
INSERT INTO "credit_line_log" ("log_id", "line_id", "change_type", "ref_type", "del_flag") VALUES (910000000000003206, 910000000000003106, 'OCCUPY', 'LOAN', '0');
INSERT INTO "credit_line_log" ("log_id", "line_id", "change_type", "ref_type", "del_flag") VALUES (910000000000003207, 910000000000003107, 'OCCUPY', 'LOAN', '0');
INSERT INTO "credit_line_log" ("log_id", "line_id", "change_type", "ref_type", "del_flag") VALUES (910000000000003208, 910000000000003108, 'OCCUPY', 'LOAN', '0');
INSERT INTO "credit_line_log" ("log_id", "line_id", "change_type", "ref_type", "del_flag") VALUES (910000000000003209, 910000000000003109, 'OCCUPY', 'LOAN', '0');

-- credit_outbox_event (10 test rows)
INSERT INTO "credit_outbox_event" ("outbox_id", "event_id", "event_type", "aggregate_type", "aggregate_id", "scene_code", "request_id", "context_version", "payload_data", "payload_hash", "decision_id", "publish_status", "available_time", "del_flag") VALUES (910000000000003300, 'TEST_EVENT_ID_1', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_1', 'TEST_SCENE_CODE_1', 'TEST_REQUEST_ID_1', 'TEST_CONTEXT_VERSION_1', '{}', '208964d2758a7701917783121ba62eaeee8aea3d43a18a4ce071027cb1d6d714', 910000000000008000, 'PENDING', '2026-01-01 00:00:00', '0');
INSERT INTO "credit_outbox_event" ("outbox_id", "event_id", "event_type", "aggregate_type", "aggregate_id", "scene_code", "request_id", "context_version", "payload_data", "payload_hash", "decision_id", "publish_status", "available_time", "del_flag") VALUES (910000000000003301, 'TEST_EVENT_ID_2', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_2', 'TEST_SCENE_CODE_2', 'TEST_REQUEST_ID_2', 'TEST_CONTEXT_VERSION_2', '{}', '3d0e245bb9852e0d3c37c8e2d72b602eac271b014a73485df5d41ca32940aa6e', 910000000000008001, 'PENDING', '2026-01-01 01:00:00', '0');
INSERT INTO "credit_outbox_event" ("outbox_id", "event_id", "event_type", "aggregate_type", "aggregate_id", "scene_code", "request_id", "context_version", "payload_data", "payload_hash", "decision_id", "publish_status", "available_time", "del_flag") VALUES (910000000000003302, 'TEST_EVENT_ID_3', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_3', 'TEST_SCENE_CODE_3', 'TEST_REQUEST_ID_3', 'TEST_CONTEXT_VERSION_3', '{}', 'ce91e8c67f34ed29ef1a180b55f28bc4abf1eeb895acf87f6d5541d77edf3573', 910000000000008002, 'PENDING', '2026-01-01 02:00:00', '0');
INSERT INTO "credit_outbox_event" ("outbox_id", "event_id", "event_type", "aggregate_type", "aggregate_id", "scene_code", "request_id", "context_version", "payload_data", "payload_hash", "decision_id", "publish_status", "available_time", "del_flag") VALUES (910000000000003303, 'TEST_EVENT_ID_4', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_4', 'TEST_SCENE_CODE_4', 'TEST_REQUEST_ID_4', 'TEST_CONTEXT_VERSION_4', '{}', 'b08b3dc3bb1121fbd7a064c27bdd6aa636cc32f012379e823a4d90d861b58479', 910000000000008003, 'PENDING', '2026-01-01 03:00:00', '0');
INSERT INTO "credit_outbox_event" ("outbox_id", "event_id", "event_type", "aggregate_type", "aggregate_id", "scene_code", "request_id", "context_version", "payload_data", "payload_hash", "decision_id", "publish_status", "available_time", "del_flag") VALUES (910000000000003304, 'TEST_EVENT_ID_5', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_5', 'TEST_SCENE_CODE_5', 'TEST_REQUEST_ID_5', 'TEST_CONTEXT_VERSION_5', '{}', '66f1a908a6f9478c79baaf631ebc61b30bd18f723047787e4a0d6bd8b6fc191e', 910000000000008004, 'PENDING', '2026-01-01 04:00:00', '0');
INSERT INTO "credit_outbox_event" ("outbox_id", "event_id", "event_type", "aggregate_type", "aggregate_id", "scene_code", "request_id", "context_version", "payload_data", "payload_hash", "decision_id", "publish_status", "available_time", "del_flag") VALUES (910000000000003305, 'TEST_EVENT_ID_6', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_6', 'TEST_SCENE_CODE_6', 'TEST_REQUEST_ID_6', 'TEST_CONTEXT_VERSION_6', '{}', 'dda83b11bfb51db237a9ff362d9fb9c218f06f758b5981bc23628bcf2e54da1d', 910000000000008005, 'PENDING', '2026-01-01 05:00:00', '0');
INSERT INTO "credit_outbox_event" ("outbox_id", "event_id", "event_type", "aggregate_type", "aggregate_id", "scene_code", "request_id", "context_version", "payload_data", "payload_hash", "decision_id", "publish_status", "available_time", "del_flag") VALUES (910000000000003306, 'TEST_EVENT_ID_7', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_7', 'TEST_SCENE_CODE_7', 'TEST_REQUEST_ID_7', 'TEST_CONTEXT_VERSION_7', '{}', 'f142b4ad93faf6467a3317c5b99311146abca2acf03ee2e8f46f02270c617166', 910000000000008006, 'PENDING', '2026-01-01 06:00:00', '0');
INSERT INTO "credit_outbox_event" ("outbox_id", "event_id", "event_type", "aggregate_type", "aggregate_id", "scene_code", "request_id", "context_version", "payload_data", "payload_hash", "decision_id", "publish_status", "available_time", "del_flag") VALUES (910000000000003307, 'TEST_EVENT_ID_8', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_8', 'TEST_SCENE_CODE_8', 'TEST_REQUEST_ID_8', 'TEST_CONTEXT_VERSION_8', '{}', '6ef13cec66c68cd50d769231b0dd9d4d17a8177c0c4d6d7f0f06e5e2a29f6adf', 910000000000008007, 'PENDING', '2026-01-01 07:00:00', '0');
INSERT INTO "credit_outbox_event" ("outbox_id", "event_id", "event_type", "aggregate_type", "aggregate_id", "scene_code", "request_id", "context_version", "payload_data", "payload_hash", "decision_id", "publish_status", "available_time", "del_flag") VALUES (910000000000003308, 'TEST_EVENT_ID_9', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_9', 'TEST_SCENE_CODE_9', 'TEST_REQUEST_ID_9', 'TEST_CONTEXT_VERSION_9', '{}', '1246ffc67018c9edecd1d199b8b7b3ee1d536e7b1c1e61b72dbdf66583e6e4f3', 910000000000008008, 'PENDING', '2026-01-01 08:00:00', '0');
INSERT INTO "credit_outbox_event" ("outbox_id", "event_id", "event_type", "aggregate_type", "aggregate_id", "scene_code", "request_id", "context_version", "payload_data", "payload_hash", "decision_id", "publish_status", "available_time", "del_flag") VALUES (910000000000003309, 'TEST_EVENT_ID_10', 'RISK_DECISION_REQUEST', 'CREDIT', 'TEST_AGGREGATE_ID_10', 'TEST_SCENE_CODE_10', 'TEST_REQUEST_ID_10', 'TEST_CONTEXT_VERSION_10', '{}', 'da171df0bbf7ce2717321b91771420205a82f310eec6398c11e0beb1bff198b1', 910000000000008009, 'PENDING', '2026-01-01 09:00:00', '0');

-- credit_payment_attempt (10 test rows)
INSERT INTO "credit_payment_attempt" ("attempt_id", "payment_order_id", "attempt_no", "operation", "request_no", "request_digest", "result_status", "channel_status", "occurred_time", "del_flag") VALUES (910000000000003400, 910000000000003600, 1, 'CREATE', 'TEST_REQUEST_NO_1', '3f02bd0d070739bd29519aa3af001238ce93d1da1f61d3187aa06dac182a5056', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:00', '0');
INSERT INTO "credit_payment_attempt" ("attempt_id", "payment_order_id", "attempt_no", "operation", "request_no", "request_digest", "result_status", "channel_status", "occurred_time", "del_flag") VALUES (910000000000003401, 910000000000003601, 2, 'CREATE', 'TEST_REQUEST_NO_2', '0459e495d7bb928bc83df31a184c5694de950b9d6e507f21cf056048aa75dce9', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:01', '0');
INSERT INTO "credit_payment_attempt" ("attempt_id", "payment_order_id", "attempt_no", "operation", "request_no", "request_digest", "result_status", "channel_status", "occurred_time", "del_flag") VALUES (910000000000003402, 910000000000003602, 3, 'CREATE', 'TEST_REQUEST_NO_3', 'b3d970b60cb54d990aa2bf3989a7e19452ff5447199fdd11a72e2135483260ed', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:02', '0');
INSERT INTO "credit_payment_attempt" ("attempt_id", "payment_order_id", "attempt_no", "operation", "request_no", "request_digest", "result_status", "channel_status", "occurred_time", "del_flag") VALUES (910000000000003403, 910000000000003603, 4, 'CREATE', 'TEST_REQUEST_NO_4', 'bdce8ec61d5ca9ee556046d26995d6be1f140a7e57937d8afb7f7ab8f048be5c', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:03', '0');
INSERT INTO "credit_payment_attempt" ("attempt_id", "payment_order_id", "attempt_no", "operation", "request_no", "request_digest", "result_status", "channel_status", "occurred_time", "del_flag") VALUES (910000000000003404, 910000000000003604, 5, 'CREATE', 'TEST_REQUEST_NO_5', '827115274e58cb08a366902128995317cfb13d55d7ff8142e5216dbbabf1c8e3', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:04', '0');
INSERT INTO "credit_payment_attempt" ("attempt_id", "payment_order_id", "attempt_no", "operation", "request_no", "request_digest", "result_status", "channel_status", "occurred_time", "del_flag") VALUES (910000000000003405, 910000000000003605, 6, 'CREATE', 'TEST_REQUEST_NO_6', '3a3480995a7bee8b5749c08653e7225f75e6500ebdc1be74e98965c0c59abfe5', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:05', '0');
INSERT INTO "credit_payment_attempt" ("attempt_id", "payment_order_id", "attempt_no", "operation", "request_no", "request_digest", "result_status", "channel_status", "occurred_time", "del_flag") VALUES (910000000000003406, 910000000000003606, 7, 'CREATE', 'TEST_REQUEST_NO_7', '1c2fc970c585952df98294527d5ca7fd78b46f338ba3c04571fb3281fca538db', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:06', '0');
INSERT INTO "credit_payment_attempt" ("attempt_id", "payment_order_id", "attempt_no", "operation", "request_no", "request_digest", "result_status", "channel_status", "occurred_time", "del_flag") VALUES (910000000000003407, 910000000000003607, 8, 'CREATE', 'TEST_REQUEST_NO_8', '20a0e3b84c3e3ca60ea62e06b9f0f6b98aeeefc2aeafa1bb03878968f467e56c', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:07', '0');
INSERT INTO "credit_payment_attempt" ("attempt_id", "payment_order_id", "attempt_no", "operation", "request_no", "request_digest", "result_status", "channel_status", "occurred_time", "del_flag") VALUES (910000000000003408, 910000000000003608, 9, 'CREATE', 'TEST_REQUEST_NO_9', 'bbd924d59234855fa9247f1977c9b3f0ca18891dd4539651d023fd7d63bb964a', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:08', '0');
INSERT INTO "credit_payment_attempt" ("attempt_id", "payment_order_id", "attempt_no", "operation", "request_no", "request_digest", "result_status", "channel_status", "occurred_time", "del_flag") VALUES (910000000000003409, 910000000000003609, 10, 'CREATE', 'TEST_REQUEST_NO_10', '200013276d985844fe0187a79b61ecb60d226246ab9da6bfec920afb2973c973', 'CALL_SUCCEEDED', 'STANDARD', '2026-01-01 00:00:09', '0');

-- credit_payment_event (10 test rows)
INSERT INTO "credit_payment_event" ("event_pk", "event_id", "channel", "provider", "merchant_id", "nonce", "event_type", "payload_data", "payload_hash", "signature_hash", "verified_flag", "event_status", "event_time", "received_time", "status", "ownership", "payment_order_id", "del_flag") VALUES (910000000000003500, 'TEST_EVENT_ID_1', 'SPEI', 'TEST_PROVIDER_1', 'TEST_MERCHANT_ID_1', 'TEST_NONCE_1', 'STANDARD', '{}', '214dcaa0da8e50c937e7b5022585d0327887297d0d639e8725ab67300f836f79', '0317efaa3b4f30b8c76ba276a9993fe7045c3bda2cf5690cbb537bda4d4d02e5', 'N', 'STANDARD', '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'RECEIVED', 'NEW', 910000000000003600, '0');
INSERT INTO "credit_payment_event" ("event_pk", "event_id", "channel", "provider", "merchant_id", "nonce", "event_type", "payload_data", "payload_hash", "signature_hash", "verified_flag", "event_status", "event_time", "received_time", "status", "ownership", "payment_order_id", "del_flag") VALUES (910000000000003501, 'TEST_EVENT_ID_2', 'SPEI', 'TEST_PROVIDER_2', 'TEST_MERCHANT_ID_2', 'TEST_NONCE_2', 'STANDARD', '{}', 'ab76d1eec18d026f5bd5b6f0d272a7d5804f1bef336aef90a88045a65f33d38b', 'e6c07fd5084c2d0502ed6d04e68340d544774edac932349705ec2ff6944e6c4b', 'N', 'STANDARD', '2026-01-01 01:00:00', '2026-01-01 00:00:01', 'RECEIVED', 'NEW', 910000000000003601, '0');
INSERT INTO "credit_payment_event" ("event_pk", "event_id", "channel", "provider", "merchant_id", "nonce", "event_type", "payload_data", "payload_hash", "signature_hash", "verified_flag", "event_status", "event_time", "received_time", "status", "ownership", "payment_order_id", "del_flag") VALUES (910000000000003502, 'TEST_EVENT_ID_3', 'SPEI', 'TEST_PROVIDER_3', 'TEST_MERCHANT_ID_3', 'TEST_NONCE_3', 'STANDARD', '{}', 'c8735788048de7dd8971aba2cec417f671bfdde1c9e7ac2b410e96a6259204cb', 'fb62a2e7d9e2a5b3334da40947345dbf744508ddf84a82505875407dfd027990', 'N', 'STANDARD', '2026-01-01 02:00:00', '2026-01-01 00:00:02', 'RECEIVED', 'NEW', 910000000000003602, '0');
INSERT INTO "credit_payment_event" ("event_pk", "event_id", "channel", "provider", "merchant_id", "nonce", "event_type", "payload_data", "payload_hash", "signature_hash", "verified_flag", "event_status", "event_time", "received_time", "status", "ownership", "payment_order_id", "del_flag") VALUES (910000000000003503, 'TEST_EVENT_ID_4', 'SPEI', 'TEST_PROVIDER_4', 'TEST_MERCHANT_ID_4', 'TEST_NONCE_4', 'STANDARD', '{}', 'd897613c2a9251be2f10ff509f26d4610e8c4ba7bf76e286a77ddbaaf436753d', '10ba1be1eec668ecbf313abf72419851803ffdd197b1267c5b81c81d172fcd72', 'N', 'STANDARD', '2026-01-01 03:00:00', '2026-01-01 00:00:03', 'RECEIVED', 'NEW', 910000000000003603, '0');
INSERT INTO "credit_payment_event" ("event_pk", "event_id", "channel", "provider", "merchant_id", "nonce", "event_type", "payload_data", "payload_hash", "signature_hash", "verified_flag", "event_status", "event_time", "received_time", "status", "ownership", "payment_order_id", "del_flag") VALUES (910000000000003504, 'TEST_EVENT_ID_5', 'SPEI', 'TEST_PROVIDER_5', 'TEST_MERCHANT_ID_5', 'TEST_NONCE_5', 'STANDARD', '{}', '0b70fe4e5569fe1193107cdfec0bc456eda24f6db3215c0ea98a7782990e8c00', 'be6545a2d44c058c39701c14591513285aa11fccf97cfa370a03862691bd8e1f', 'N', 'STANDARD', '2026-01-01 04:00:00', '2026-01-01 00:00:04', 'RECEIVED', 'NEW', 910000000000003604, '0');
INSERT INTO "credit_payment_event" ("event_pk", "event_id", "channel", "provider", "merchant_id", "nonce", "event_type", "payload_data", "payload_hash", "signature_hash", "verified_flag", "event_status", "event_time", "received_time", "status", "ownership", "payment_order_id", "del_flag") VALUES (910000000000003505, 'TEST_EVENT_ID_6', 'SPEI', 'TEST_PROVIDER_6', 'TEST_MERCHANT_ID_6', 'TEST_NONCE_6', 'STANDARD', '{}', 'db7cde86d8f5e2ceb9888ea8a6ce61c73089d0a3028395bc6cc22db9afbf664c', '388af31f05c8edd299bd2b2f9e85fd3183de166823b8d8afa236bc2e25a5788a', 'N', 'STANDARD', '2026-01-01 05:00:00', '2026-01-01 00:00:05', 'RECEIVED', 'NEW', 910000000000003605, '0');
INSERT INTO "credit_payment_event" ("event_pk", "event_id", "channel", "provider", "merchant_id", "nonce", "event_type", "payload_data", "payload_hash", "signature_hash", "verified_flag", "event_status", "event_time", "received_time", "status", "ownership", "payment_order_id", "del_flag") VALUES (910000000000003506, 'TEST_EVENT_ID_7', 'SPEI', 'TEST_PROVIDER_7', 'TEST_MERCHANT_ID_7', 'TEST_NONCE_7', 'STANDARD', '{}', '38458e30420318f00496d797b1774b0c7ad9d5f09444d65649a7459771f352d1', '78380637c2318e48c088e6619b5f2a731bebfe855c6c7e32a2e228688318d79b', 'N', 'STANDARD', '2026-01-01 06:00:00', '2026-01-01 00:00:06', 'RECEIVED', 'NEW', 910000000000003606, '0');
INSERT INTO "credit_payment_event" ("event_pk", "event_id", "channel", "provider", "merchant_id", "nonce", "event_type", "payload_data", "payload_hash", "signature_hash", "verified_flag", "event_status", "event_time", "received_time", "status", "ownership", "payment_order_id", "del_flag") VALUES (910000000000003507, 'TEST_EVENT_ID_8', 'SPEI', 'TEST_PROVIDER_8', 'TEST_MERCHANT_ID_8', 'TEST_NONCE_8', 'STANDARD', '{}', 'e774941b1dcc5f4d4181f9decdf614a7b45cc07957d40adba79101a75598a620', '94328574b9b327ded2f3b828fac3137985f98274c834fd12f80abd97722561f5', 'N', 'STANDARD', '2026-01-01 07:00:00', '2026-01-01 00:00:07', 'RECEIVED', 'NEW', 910000000000003607, '0');
INSERT INTO "credit_payment_event" ("event_pk", "event_id", "channel", "provider", "merchant_id", "nonce", "event_type", "payload_data", "payload_hash", "signature_hash", "verified_flag", "event_status", "event_time", "received_time", "status", "ownership", "payment_order_id", "del_flag") VALUES (910000000000003508, 'TEST_EVENT_ID_9', 'SPEI', 'TEST_PROVIDER_9', 'TEST_MERCHANT_ID_9', 'TEST_NONCE_9', 'STANDARD', '{}', '516c54cfe75b287e6ffd514623ec8ab6be226ae6cee69db78abe627778b95ef1', '7496e158cf9278f87869fa7716660e7fc681d0d7e65f87435c5a48da69dc7f26', 'N', 'STANDARD', '2026-01-01 08:00:00', '2026-01-01 00:00:08', 'RECEIVED', 'NEW', 910000000000003608, '0');
INSERT INTO "credit_payment_event" ("event_pk", "event_id", "channel", "provider", "merchant_id", "nonce", "event_type", "payload_data", "payload_hash", "signature_hash", "verified_flag", "event_status", "event_time", "received_time", "status", "ownership", "payment_order_id", "del_flag") VALUES (910000000000003509, 'TEST_EVENT_ID_10', 'SPEI', 'TEST_PROVIDER_10', 'TEST_MERCHANT_ID_10', 'TEST_NONCE_10', 'STANDARD', '{}', '2350a813adbe7af00cd23fcc0db8b8168c006af1678de9128088e197faf94c94', '233db4e152c8361b5fb0ae6640b8812972bcd922404cdd555f5a1224bb982e4f', 'N', 'STANDARD', '2026-01-01 09:00:00', '2026-01-01 00:00:09', 'RECEIVED', 'NEW', 910000000000003609, '0');

-- credit_payment_order (10 test rows)
INSERT INTO "credit_payment_order" ("payment_order_id", "payment_no", "payment_type", "business_request_no", "business_no", "customer_id", "credit_contract_id", "loan_apply_id", "loan_contract_id", "repay_apply_id", "amount", "currency", "channel", "provider", "merchant_id", "status", "final_flag", "channel_trade_no", "local_posting_status", "del_flag") VALUES (910000000000003600, 'TEST_PAYMENT_NO_1', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_1', 'TEST_BUSINESS_NO_1', 910000000000004200, 910000000000001000, 910000000000004400, 910000000000004500, 910000000000004600, 1000.00, 'MXN', 'SPEI', 'TEST_PROVIDER_1', 'TEST_MERCHANT_ID_1', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_1', 'NONE', '0');
INSERT INTO "credit_payment_order" ("payment_order_id", "payment_no", "payment_type", "business_request_no", "business_no", "customer_id", "credit_contract_id", "loan_apply_id", "loan_contract_id", "repay_apply_id", "amount", "currency", "channel", "provider", "merchant_id", "status", "final_flag", "channel_trade_no", "local_posting_status", "del_flag") VALUES (910000000000003601, 'TEST_PAYMENT_NO_2', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_2', 'TEST_BUSINESS_NO_2', 910000000000004201, 910000000000001001, 910000000000004401, 910000000000004501, 910000000000004601, 1010.00, 'MXN', 'SPEI', 'TEST_PROVIDER_2', 'TEST_MERCHANT_ID_2', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_2', 'NONE', '0');
INSERT INTO "credit_payment_order" ("payment_order_id", "payment_no", "payment_type", "business_request_no", "business_no", "customer_id", "credit_contract_id", "loan_apply_id", "loan_contract_id", "repay_apply_id", "amount", "currency", "channel", "provider", "merchant_id", "status", "final_flag", "channel_trade_no", "local_posting_status", "del_flag") VALUES (910000000000003602, 'TEST_PAYMENT_NO_3', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_3', 'TEST_BUSINESS_NO_3', 910000000000004202, 910000000000001002, 910000000000004402, 910000000000004502, 910000000000004602, 1020.00, 'MXN', 'SPEI', 'TEST_PROVIDER_3', 'TEST_MERCHANT_ID_3', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_3', 'NONE', '0');
INSERT INTO "credit_payment_order" ("payment_order_id", "payment_no", "payment_type", "business_request_no", "business_no", "customer_id", "credit_contract_id", "loan_apply_id", "loan_contract_id", "repay_apply_id", "amount", "currency", "channel", "provider", "merchant_id", "status", "final_flag", "channel_trade_no", "local_posting_status", "del_flag") VALUES (910000000000003603, 'TEST_PAYMENT_NO_4', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_4', 'TEST_BUSINESS_NO_4', 910000000000004203, 910000000000001003, 910000000000004403, 910000000000004503, 910000000000004603, 1030.00, 'MXN', 'SPEI', 'TEST_PROVIDER_4', 'TEST_MERCHANT_ID_4', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_4', 'NONE', '0');
INSERT INTO "credit_payment_order" ("payment_order_id", "payment_no", "payment_type", "business_request_no", "business_no", "customer_id", "credit_contract_id", "loan_apply_id", "loan_contract_id", "repay_apply_id", "amount", "currency", "channel", "provider", "merchant_id", "status", "final_flag", "channel_trade_no", "local_posting_status", "del_flag") VALUES (910000000000003604, 'TEST_PAYMENT_NO_5', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_5', 'TEST_BUSINESS_NO_5', 910000000000004204, 910000000000001004, 910000000000004404, 910000000000004504, 910000000000004604, 1040.00, 'MXN', 'SPEI', 'TEST_PROVIDER_5', 'TEST_MERCHANT_ID_5', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_5', 'NONE', '0');
INSERT INTO "credit_payment_order" ("payment_order_id", "payment_no", "payment_type", "business_request_no", "business_no", "customer_id", "credit_contract_id", "loan_apply_id", "loan_contract_id", "repay_apply_id", "amount", "currency", "channel", "provider", "merchant_id", "status", "final_flag", "channel_trade_no", "local_posting_status", "del_flag") VALUES (910000000000003605, 'TEST_PAYMENT_NO_6', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_6', 'TEST_BUSINESS_NO_6', 910000000000004205, 910000000000001005, 910000000000004405, 910000000000004505, 910000000000004605, 1050.00, 'MXN', 'SPEI', 'TEST_PROVIDER_6', 'TEST_MERCHANT_ID_6', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_6', 'NONE', '0');
INSERT INTO "credit_payment_order" ("payment_order_id", "payment_no", "payment_type", "business_request_no", "business_no", "customer_id", "credit_contract_id", "loan_apply_id", "loan_contract_id", "repay_apply_id", "amount", "currency", "channel", "provider", "merchant_id", "status", "final_flag", "channel_trade_no", "local_posting_status", "del_flag") VALUES (910000000000003606, 'TEST_PAYMENT_NO_7', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_7', 'TEST_BUSINESS_NO_7', 910000000000004206, 910000000000001006, 910000000000004406, 910000000000004506, 910000000000004606, 1060.00, 'MXN', 'SPEI', 'TEST_PROVIDER_7', 'TEST_MERCHANT_ID_7', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_7', 'NONE', '0');
INSERT INTO "credit_payment_order" ("payment_order_id", "payment_no", "payment_type", "business_request_no", "business_no", "customer_id", "credit_contract_id", "loan_apply_id", "loan_contract_id", "repay_apply_id", "amount", "currency", "channel", "provider", "merchant_id", "status", "final_flag", "channel_trade_no", "local_posting_status", "del_flag") VALUES (910000000000003607, 'TEST_PAYMENT_NO_8', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_8', 'TEST_BUSINESS_NO_8', 910000000000004207, 910000000000001007, 910000000000004407, 910000000000004507, 910000000000004607, 1070.00, 'MXN', 'SPEI', 'TEST_PROVIDER_8', 'TEST_MERCHANT_ID_8', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_8', 'NONE', '0');
INSERT INTO "credit_payment_order" ("payment_order_id", "payment_no", "payment_type", "business_request_no", "business_no", "customer_id", "credit_contract_id", "loan_apply_id", "loan_contract_id", "repay_apply_id", "amount", "currency", "channel", "provider", "merchant_id", "status", "final_flag", "channel_trade_no", "local_posting_status", "del_flag") VALUES (910000000000003608, 'TEST_PAYMENT_NO_9', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_9', 'TEST_BUSINESS_NO_9', 910000000000004208, 910000000000001008, 910000000000004408, 910000000000004508, 910000000000004608, 1080.00, 'MXN', 'SPEI', 'TEST_PROVIDER_9', 'TEST_MERCHANT_ID_9', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_9', 'NONE', '0');
INSERT INTO "credit_payment_order" ("payment_order_id", "payment_no", "payment_type", "business_request_no", "business_no", "customer_id", "credit_contract_id", "loan_apply_id", "loan_contract_id", "repay_apply_id", "amount", "currency", "channel", "provider", "merchant_id", "status", "final_flag", "channel_trade_no", "local_posting_status", "del_flag") VALUES (910000000000003609, 'TEST_PAYMENT_NO_10', 'DOWN_PAYMENT', 'TEST_BUSINESS_REQUEST_NO_10', 'TEST_BUSINESS_NO_10', 910000000000004209, 910000000000001009, 910000000000004409, 910000000000004509, 910000000000004609, 1090.00, 'MXN', 'SPEI', 'TEST_PROVIDER_10', 'TEST_MERCHANT_ID_10', 'CREATED', 'N', 'TEST_CHANNEL_TRADE_NO_10', 'NONE', '0');

-- credit_payment_recon_action (10 test rows)
INSERT INTO "credit_payment_recon_action" ("action_id", "diff_id", "action_type", "operator_id", "operator_role", "request_id", "result", "action_time") VALUES (910000000000003700, 910000000000003900, 'COMPARE', 'TEST_OPERATOR_ID_1', 'TEST_OPERATOR_ROLE_1', 'TEST_REQUEST_ID_1', 'TEST_RESULT_1', '2026-01-01 00:00:00');
INSERT INTO "credit_payment_recon_action" ("action_id", "diff_id", "action_type", "operator_id", "operator_role", "request_id", "result", "action_time") VALUES (910000000000003701, 910000000000003901, 'COMPARE', 'TEST_OPERATOR_ID_2', 'TEST_OPERATOR_ROLE_2', 'TEST_REQUEST_ID_2', 'TEST_RESULT_2', '2026-01-01 01:00:00');
INSERT INTO "credit_payment_recon_action" ("action_id", "diff_id", "action_type", "operator_id", "operator_role", "request_id", "result", "action_time") VALUES (910000000000003702, 910000000000003902, 'COMPARE', 'TEST_OPERATOR_ID_3', 'TEST_OPERATOR_ROLE_3', 'TEST_REQUEST_ID_3', 'TEST_RESULT_3', '2026-01-01 02:00:00');
INSERT INTO "credit_payment_recon_action" ("action_id", "diff_id", "action_type", "operator_id", "operator_role", "request_id", "result", "action_time") VALUES (910000000000003703, 910000000000003903, 'COMPARE', 'TEST_OPERATOR_ID_4', 'TEST_OPERATOR_ROLE_4', 'TEST_REQUEST_ID_4', 'TEST_RESULT_4', '2026-01-01 03:00:00');
INSERT INTO "credit_payment_recon_action" ("action_id", "diff_id", "action_type", "operator_id", "operator_role", "request_id", "result", "action_time") VALUES (910000000000003704, 910000000000003904, 'COMPARE', 'TEST_OPERATOR_ID_5', 'TEST_OPERATOR_ROLE_5', 'TEST_REQUEST_ID_5', 'TEST_RESULT_5', '2026-01-01 04:00:00');
INSERT INTO "credit_payment_recon_action" ("action_id", "diff_id", "action_type", "operator_id", "operator_role", "request_id", "result", "action_time") VALUES (910000000000003705, 910000000000003905, 'COMPARE', 'TEST_OPERATOR_ID_6', 'TEST_OPERATOR_ROLE_6', 'TEST_REQUEST_ID_6', 'TEST_RESULT_6', '2026-01-01 05:00:00');
INSERT INTO "credit_payment_recon_action" ("action_id", "diff_id", "action_type", "operator_id", "operator_role", "request_id", "result", "action_time") VALUES (910000000000003706, 910000000000003906, 'COMPARE', 'TEST_OPERATOR_ID_7', 'TEST_OPERATOR_ROLE_7', 'TEST_REQUEST_ID_7', 'TEST_RESULT_7', '2026-01-01 06:00:00');
INSERT INTO "credit_payment_recon_action" ("action_id", "diff_id", "action_type", "operator_id", "operator_role", "request_id", "result", "action_time") VALUES (910000000000003707, 910000000000003907, 'COMPARE', 'TEST_OPERATOR_ID_8', 'TEST_OPERATOR_ROLE_8', 'TEST_REQUEST_ID_8', 'TEST_RESULT_8', '2026-01-01 07:00:00');
INSERT INTO "credit_payment_recon_action" ("action_id", "diff_id", "action_type", "operator_id", "operator_role", "request_id", "result", "action_time") VALUES (910000000000003708, 910000000000003908, 'COMPARE', 'TEST_OPERATOR_ID_9', 'TEST_OPERATOR_ROLE_9', 'TEST_REQUEST_ID_9', 'TEST_RESULT_9', '2026-01-01 08:00:00');
INSERT INTO "credit_payment_recon_action" ("action_id", "diff_id", "action_type", "operator_id", "operator_role", "request_id", "result", "action_time") VALUES (910000000000003709, 910000000000003909, 'COMPARE', 'TEST_OPERATOR_ID_10', 'TEST_OPERATOR_ROLE_10', 'TEST_REQUEST_ID_10', 'TEST_RESULT_10', '2026-01-01 09:00:00');

-- credit_payment_recon_batch (10 test rows)
INSERT INTO "credit_payment_recon_batch" ("batch_id", "batch_no", "channel", "provider", "merchant_id", "business_date", "timezone", "payment_type", "status", "started_time") VALUES (910000000000003800, 'TEST_BATCH_NO_1', 'SPEI', 'TEST_PROVIDER_1', 'TEST_MERCHANT_ID_1', '2026-01-01', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:00');
INSERT INTO "credit_payment_recon_batch" ("batch_id", "batch_no", "channel", "provider", "merchant_id", "business_date", "timezone", "payment_type", "status", "started_time") VALUES (910000000000003801, 'TEST_BATCH_NO_2', 'SPEI', 'TEST_PROVIDER_2', 'TEST_MERCHANT_ID_2', '2025-12-31', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:01');
INSERT INTO "credit_payment_recon_batch" ("batch_id", "batch_no", "channel", "provider", "merchant_id", "business_date", "timezone", "payment_type", "status", "started_time") VALUES (910000000000003802, 'TEST_BATCH_NO_3', 'SPEI', 'TEST_PROVIDER_3', 'TEST_MERCHANT_ID_3', '2025-12-30', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:02');
INSERT INTO "credit_payment_recon_batch" ("batch_id", "batch_no", "channel", "provider", "merchant_id", "business_date", "timezone", "payment_type", "status", "started_time") VALUES (910000000000003803, 'TEST_BATCH_NO_4', 'SPEI', 'TEST_PROVIDER_4', 'TEST_MERCHANT_ID_4', '2025-12-29', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:03');
INSERT INTO "credit_payment_recon_batch" ("batch_id", "batch_no", "channel", "provider", "merchant_id", "business_date", "timezone", "payment_type", "status", "started_time") VALUES (910000000000003804, 'TEST_BATCH_NO_5', 'SPEI', 'TEST_PROVIDER_5', 'TEST_MERCHANT_ID_5', '2025-12-28', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:04');
INSERT INTO "credit_payment_recon_batch" ("batch_id", "batch_no", "channel", "provider", "merchant_id", "business_date", "timezone", "payment_type", "status", "started_time") VALUES (910000000000003805, 'TEST_BATCH_NO_6', 'SPEI', 'TEST_PROVIDER_6', 'TEST_MERCHANT_ID_6', '2025-12-27', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:05');
INSERT INTO "credit_payment_recon_batch" ("batch_id", "batch_no", "channel", "provider", "merchant_id", "business_date", "timezone", "payment_type", "status", "started_time") VALUES (910000000000003806, 'TEST_BATCH_NO_7', 'SPEI', 'TEST_PROVIDER_7', 'TEST_MERCHANT_ID_7', '2025-12-26', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:06');
INSERT INTO "credit_payment_recon_batch" ("batch_id", "batch_no", "channel", "provider", "merchant_id", "business_date", "timezone", "payment_type", "status", "started_time") VALUES (910000000000003807, 'TEST_BATCH_NO_8', 'SPEI', 'TEST_PROVIDER_8', 'TEST_MERCHANT_ID_8', '2025-12-25', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:07');
INSERT INTO "credit_payment_recon_batch" ("batch_id", "batch_no", "channel", "provider", "merchant_id", "business_date", "timezone", "payment_type", "status", "started_time") VALUES (910000000000003808, 'TEST_BATCH_NO_9', 'SPEI', 'TEST_PROVIDER_9', 'TEST_MERCHANT_ID_9', '2025-12-24', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:08');
INSERT INTO "credit_payment_recon_batch" ("batch_id", "batch_no", "channel", "provider", "merchant_id", "business_date", "timezone", "payment_type", "status", "started_time") VALUES (910000000000003809, 'TEST_BATCH_NO_10', 'SPEI', 'TEST_PROVIDER_10', 'TEST_MERCHANT_ID_10', '2025-12-23', 'America/Mexico_City', 'STANDARD', 'RUNNING', '2026-01-01 00:00:09');

-- credit_payment_recon_diff (10 test rows)
INSERT INTO "credit_payment_recon_diff" ("diff_id", "batch_id", "payment_order_id", "diff_type", "channel_status", "local_status", "ownership", "status") VALUES (910000000000003900, 910000000000003800, 910000000000003600, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO "credit_payment_recon_diff" ("diff_id", "batch_id", "payment_order_id", "diff_type", "channel_status", "local_status", "ownership", "status") VALUES (910000000000003901, 910000000000003801, 910000000000003601, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO "credit_payment_recon_diff" ("diff_id", "batch_id", "payment_order_id", "diff_type", "channel_status", "local_status", "ownership", "status") VALUES (910000000000003902, 910000000000003802, 910000000000003602, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO "credit_payment_recon_diff" ("diff_id", "batch_id", "payment_order_id", "diff_type", "channel_status", "local_status", "ownership", "status") VALUES (910000000000003903, 910000000000003803, 910000000000003603, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO "credit_payment_recon_diff" ("diff_id", "batch_id", "payment_order_id", "diff_type", "channel_status", "local_status", "ownership", "status") VALUES (910000000000003904, 910000000000003804, 910000000000003604, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO "credit_payment_recon_diff" ("diff_id", "batch_id", "payment_order_id", "diff_type", "channel_status", "local_status", "ownership", "status") VALUES (910000000000003905, 910000000000003805, 910000000000003605, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO "credit_payment_recon_diff" ("diff_id", "batch_id", "payment_order_id", "diff_type", "channel_status", "local_status", "ownership", "status") VALUES (910000000000003906, 910000000000003806, 910000000000003606, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO "credit_payment_recon_diff" ("diff_id", "batch_id", "payment_order_id", "diff_type", "channel_status", "local_status", "ownership", "status") VALUES (910000000000003907, 910000000000003807, 910000000000003607, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO "credit_payment_recon_diff" ("diff_id", "batch_id", "payment_order_id", "diff_type", "channel_status", "local_status", "ownership", "status") VALUES (910000000000003908, 910000000000003808, 910000000000003608, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');
INSERT INTO "credit_payment_recon_diff" ("diff_id", "batch_id", "payment_order_id", "diff_type", "channel_status", "local_status", "ownership", "status") VALUES (910000000000003909, 910000000000003809, 910000000000003609, 'LOCAL_MISSING', 'STANDARD', 'STANDARD', 'UNKNOWN', 'OPEN');

-- credit_product (10 test rows)
INSERT INTO "credit_product" ("product_id", "product_code", "product_name", "product_type", "currency", "biz_status", "del_flag") VALUES (910000000000004000, 'TEST_PRODUCT_CODE_1', 'TEST_PRODUCT_NAME_1', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO "credit_product" ("product_id", "product_code", "product_name", "product_type", "currency", "biz_status", "del_flag") VALUES (910000000000004001, 'TEST_PRODUCT_CODE_2', 'TEST_PRODUCT_NAME_2', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO "credit_product" ("product_id", "product_code", "product_name", "product_type", "currency", "biz_status", "del_flag") VALUES (910000000000004002, 'TEST_PRODUCT_CODE_3', 'TEST_PRODUCT_NAME_3', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO "credit_product" ("product_id", "product_code", "product_name", "product_type", "currency", "biz_status", "del_flag") VALUES (910000000000004003, 'TEST_PRODUCT_CODE_4', 'TEST_PRODUCT_NAME_4', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO "credit_product" ("product_id", "product_code", "product_name", "product_type", "currency", "biz_status", "del_flag") VALUES (910000000000004004, 'TEST_PRODUCT_CODE_5', 'TEST_PRODUCT_NAME_5', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO "credit_product" ("product_id", "product_code", "product_name", "product_type", "currency", "biz_status", "del_flag") VALUES (910000000000004005, 'TEST_PRODUCT_CODE_6', 'TEST_PRODUCT_NAME_6', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO "credit_product" ("product_id", "product_code", "product_name", "product_type", "currency", "biz_status", "del_flag") VALUES (910000000000004006, 'TEST_PRODUCT_CODE_7', 'TEST_PRODUCT_NAME_7', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO "credit_product" ("product_id", "product_code", "product_name", "product_type", "currency", "biz_status", "del_flag") VALUES (910000000000004007, 'TEST_PRODUCT_CODE_8', 'TEST_PRODUCT_NAME_8', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO "credit_product" ("product_id", "product_code", "product_name", "product_type", "currency", "biz_status", "del_flag") VALUES (910000000000004008, 'TEST_PRODUCT_CODE_9', 'TEST_PRODUCT_NAME_9', 'CASH', 'MXN', 'DRAFT', '0');
INSERT INTO "credit_product" ("product_id", "product_code", "product_name", "product_type", "currency", "biz_status", "del_flag") VALUES (910000000000004009, 'TEST_PRODUCT_CODE_10', 'TEST_PRODUCT_NAME_10', 'CASH', 'MXN', 'DRAFT', '0');

-- credit_risk_action (10 test rows)
INSERT INTO "credit_risk_action" ("credit_action_id", "action_request_id", "action_type", "alert_id", "request_payload", "request_hash", "receipt_no", "action_status", "del_flag") VALUES (910000000000004100, 'TEST_ACTION_REQUEST_ID_1', 'STANDARD', 910000000000007600, '{}', '1768d2abf7cdc2da878e7eae4436c15a3ad98e140a29903b345e2a26414ee32c', 'TEST_RECEIPT_NO_1', 'PROCESSING', '0');
INSERT INTO "credit_risk_action" ("credit_action_id", "action_request_id", "action_type", "alert_id", "request_payload", "request_hash", "receipt_no", "action_status", "del_flag") VALUES (910000000000004101, 'TEST_ACTION_REQUEST_ID_2', 'STANDARD', 910000000000007601, '{}', 'ef42ee5a1696521bf8f9a2b6addab46bb3fe4ed8690c8b83d8e2b0b2515eee1e', 'TEST_RECEIPT_NO_2', 'PROCESSING', '0');
INSERT INTO "credit_risk_action" ("credit_action_id", "action_request_id", "action_type", "alert_id", "request_payload", "request_hash", "receipt_no", "action_status", "del_flag") VALUES (910000000000004102, 'TEST_ACTION_REQUEST_ID_3', 'STANDARD', 910000000000007602, '{}', 'aaafbf522121d5bc7bc86b7bfde00739b82eb7d00b2652f2909dc8572a622fa7', 'TEST_RECEIPT_NO_3', 'PROCESSING', '0');
INSERT INTO "credit_risk_action" ("credit_action_id", "action_request_id", "action_type", "alert_id", "request_payload", "request_hash", "receipt_no", "action_status", "del_flag") VALUES (910000000000004103, 'TEST_ACTION_REQUEST_ID_4', 'STANDARD', 910000000000007603, '{}', 'dcc43deb7eaf7a2344683767fbd928047e6b54e43ec386497c71dc44a7db342f', 'TEST_RECEIPT_NO_4', 'PROCESSING', '0');
INSERT INTO "credit_risk_action" ("credit_action_id", "action_request_id", "action_type", "alert_id", "request_payload", "request_hash", "receipt_no", "action_status", "del_flag") VALUES (910000000000004104, 'TEST_ACTION_REQUEST_ID_5', 'STANDARD', 910000000000007604, '{}', 'db8f8630d709f2750b1c0bf8db43798fa66824a747c8aeede765d7ba8e38170b', 'TEST_RECEIPT_NO_5', 'PROCESSING', '0');
INSERT INTO "credit_risk_action" ("credit_action_id", "action_request_id", "action_type", "alert_id", "request_payload", "request_hash", "receipt_no", "action_status", "del_flag") VALUES (910000000000004105, 'TEST_ACTION_REQUEST_ID_6', 'STANDARD', 910000000000007605, '{}', '7774ca649bb43829cd0f9854807880113c96efbcecf335bd810bf66eac5beddd', 'TEST_RECEIPT_NO_6', 'PROCESSING', '0');
INSERT INTO "credit_risk_action" ("credit_action_id", "action_request_id", "action_type", "alert_id", "request_payload", "request_hash", "receipt_no", "action_status", "del_flag") VALUES (910000000000004106, 'TEST_ACTION_REQUEST_ID_7', 'STANDARD', 910000000000007606, '{}', '0abc3d64b59ba52da050b5a99eb25b8ac6434a8990cf97f1e267adbaa31c86c8', 'TEST_RECEIPT_NO_7', 'PROCESSING', '0');
INSERT INTO "credit_risk_action" ("credit_action_id", "action_request_id", "action_type", "alert_id", "request_payload", "request_hash", "receipt_no", "action_status", "del_flag") VALUES (910000000000004107, 'TEST_ACTION_REQUEST_ID_8', 'STANDARD', 910000000000007607, '{}', '7ae4a7806315583fc6ad9002355327b04205cfe807b88ef6fb74452634939677', 'TEST_RECEIPT_NO_8', 'PROCESSING', '0');
INSERT INTO "credit_risk_action" ("credit_action_id", "action_request_id", "action_type", "alert_id", "request_payload", "request_hash", "receipt_no", "action_status", "del_flag") VALUES (910000000000004108, 'TEST_ACTION_REQUEST_ID_9', 'STANDARD', 910000000000007608, '{}', 'c387780ca37042bc8cbf0fa17d27562b8e5608255fb58f1a775bf0159f3668ca', 'TEST_RECEIPT_NO_9', 'PROCESSING', '0');
INSERT INTO "credit_risk_action" ("credit_action_id", "action_request_id", "action_type", "alert_id", "request_payload", "request_hash", "receipt_no", "action_status", "del_flag") VALUES (910000000000004109, 'TEST_ACTION_REQUEST_ID_10', 'STANDARD', 910000000000007609, '{}', '5e51c29c69f7d40223d97d52a54dfcaac35d4a4f5210ecff277d28afd908a1d8', 'TEST_RECEIPT_NO_10', 'PROCESSING', '0');

-- customer_info (10 test rows)
INSERT INTO "customer_info" ("customer_id", "document_type", "document_number", "marital_status", "lang", "del_flag") VALUES (910000000000004200, 'INE', 'TEST_DOCUMENT_NUMBER_1', 'STANDARD', 'es', '0');
INSERT INTO "customer_info" ("customer_id", "document_type", "document_number", "marital_status", "lang", "del_flag") VALUES (910000000000004201, 'INE', 'TEST_DOCUMENT_NUMBER_2', 'STANDARD', 'es', '0');
INSERT INTO "customer_info" ("customer_id", "document_type", "document_number", "marital_status", "lang", "del_flag") VALUES (910000000000004202, 'INE', 'TEST_DOCUMENT_NUMBER_3', 'STANDARD', 'es', '0');
INSERT INTO "customer_info" ("customer_id", "document_type", "document_number", "marital_status", "lang", "del_flag") VALUES (910000000000004203, 'INE', 'TEST_DOCUMENT_NUMBER_4', 'STANDARD', 'es', '0');
INSERT INTO "customer_info" ("customer_id", "document_type", "document_number", "marital_status", "lang", "del_flag") VALUES (910000000000004204, 'INE', 'TEST_DOCUMENT_NUMBER_5', 'STANDARD', 'es', '0');
INSERT INTO "customer_info" ("customer_id", "document_type", "document_number", "marital_status", "lang", "del_flag") VALUES (910000000000004205, 'INE', 'TEST_DOCUMENT_NUMBER_6', 'STANDARD', 'es', '0');
INSERT INTO "customer_info" ("customer_id", "document_type", "document_number", "marital_status", "lang", "del_flag") VALUES (910000000000004206, 'INE', 'TEST_DOCUMENT_NUMBER_7', 'STANDARD', 'es', '0');
INSERT INTO "customer_info" ("customer_id", "document_type", "document_number", "marital_status", "lang", "del_flag") VALUES (910000000000004207, 'INE', 'TEST_DOCUMENT_NUMBER_8', 'STANDARD', 'es', '0');
INSERT INTO "customer_info" ("customer_id", "document_type", "document_number", "marital_status", "lang", "del_flag") VALUES (910000000000004208, 'INE', 'TEST_DOCUMENT_NUMBER_9', 'STANDARD', 'es', '0');
INSERT INTO "customer_info" ("customer_id", "document_type", "document_number", "marital_status", "lang", "del_flag") VALUES (910000000000004209, 'INE', 'TEST_DOCUMENT_NUMBER_10', 'STANDARD', 'es', '0');

-- flow_node_log (10 test rows)
INSERT INTO "flow_node_log" ("log_id", "biz_type", "node_status", "del_flag") VALUES (910000000000004300, 'CREDIT', 'SUCCESS', '0');
INSERT INTO "flow_node_log" ("log_id", "biz_type", "node_status", "del_flag") VALUES (910000000000004301, 'CREDIT', 'SUCCESS', '0');
INSERT INTO "flow_node_log" ("log_id", "biz_type", "node_status", "del_flag") VALUES (910000000000004302, 'CREDIT', 'SUCCESS', '0');
INSERT INTO "flow_node_log" ("log_id", "biz_type", "node_status", "del_flag") VALUES (910000000000004303, 'CREDIT', 'SUCCESS', '0');
INSERT INTO "flow_node_log" ("log_id", "biz_type", "node_status", "del_flag") VALUES (910000000000004304, 'CREDIT', 'SUCCESS', '0');
INSERT INTO "flow_node_log" ("log_id", "biz_type", "node_status", "del_flag") VALUES (910000000000004305, 'CREDIT', 'SUCCESS', '0');
INSERT INTO "flow_node_log" ("log_id", "biz_type", "node_status", "del_flag") VALUES (910000000000004306, 'CREDIT', 'SUCCESS', '0');
INSERT INTO "flow_node_log" ("log_id", "biz_type", "node_status", "del_flag") VALUES (910000000000004307, 'CREDIT', 'SUCCESS', '0');
INSERT INTO "flow_node_log" ("log_id", "biz_type", "node_status", "del_flag") VALUES (910000000000004308, 'CREDIT', 'SUCCESS', '0');
INSERT INTO "flow_node_log" ("log_id", "biz_type", "node_status", "del_flag") VALUES (910000000000004309, 'CREDIT', 'SUCCESS', '0');

-- loan_apply (10 test rows)
INSERT INTO "loan_apply" ("loan_apply_id", "credit_contract_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "loan_request_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000004400, 910000000000001000, 910000000000003100, 910000000000004200, 910000000000004000, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_1', 910000000000008000, 'STANDARD', 'N');
INSERT INTO "loan_apply" ("loan_apply_id", "credit_contract_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "loan_request_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000004401, 910000000000001001, 910000000000003101, 910000000000004201, 910000000000004001, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_2', 910000000000008001, 'STANDARD', 'N');
INSERT INTO "loan_apply" ("loan_apply_id", "credit_contract_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "loan_request_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000004402, 910000000000001002, 910000000000003102, 910000000000004202, 910000000000004002, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_3', 910000000000008002, 'STANDARD', 'N');
INSERT INTO "loan_apply" ("loan_apply_id", "credit_contract_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "loan_request_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000004403, 910000000000001003, 910000000000003103, 910000000000004203, 910000000000004003, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_4', 910000000000008003, 'STANDARD', 'N');
INSERT INTO "loan_apply" ("loan_apply_id", "credit_contract_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "loan_request_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000004404, 910000000000001004, 910000000000003104, 910000000000004204, 910000000000004004, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_5', 910000000000008004, 'STANDARD', 'N');
INSERT INTO "loan_apply" ("loan_apply_id", "credit_contract_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "loan_request_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000004405, 910000000000001005, 910000000000003105, 910000000000004205, 910000000000004005, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_6', 910000000000008005, 'STANDARD', 'N');
INSERT INTO "loan_apply" ("loan_apply_id", "credit_contract_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "loan_request_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000004406, 910000000000001006, 910000000000003106, 910000000000004206, 910000000000004006, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_7', 910000000000008006, 'STANDARD', 'N');
INSERT INTO "loan_apply" ("loan_apply_id", "credit_contract_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "loan_request_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000004407, 910000000000001007, 910000000000003107, 910000000000004207, 910000000000004007, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_8', 910000000000008007, 'STANDARD', 'N');
INSERT INTO "loan_apply" ("loan_apply_id", "credit_contract_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "loan_request_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000004408, 910000000000001008, 910000000000003108, 910000000000004208, 910000000000004008, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_9', 910000000000008008, 'STANDARD', 'N');
INSERT INTO "loan_apply" ("loan_apply_id", "credit_contract_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag", "loan_request_id", "risk_decision_id", "risk_process_status", "risk_final_flag") VALUES (910000000000004409, 910000000000001009, 910000000000003109, 910000000000004209, 910000000000004009, 'MXN', 'PENDING', 'APPLYING', '0', 'TEST_LOAN_REQUEST_ID_10', 910000000000008009, 'STANDARD', 'N');

-- loan_contract (10 test rows)
INSERT INTO "loan_contract" ("loan_contract_id", "bill_no", "credit_contract_id", "loan_apply_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004500, 'TEST_BILL_NO_1', 910000000000001000, 910000000000004400, 910000000000003100, 910000000000004200, 910000000000004000, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO "loan_contract" ("loan_contract_id", "bill_no", "credit_contract_id", "loan_apply_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004501, 'TEST_BILL_NO_2', 910000000000001001, 910000000000004401, 910000000000003101, 910000000000004201, 910000000000004001, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO "loan_contract" ("loan_contract_id", "bill_no", "credit_contract_id", "loan_apply_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004502, 'TEST_BILL_NO_3', 910000000000001002, 910000000000004402, 910000000000003102, 910000000000004202, 910000000000004002, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO "loan_contract" ("loan_contract_id", "bill_no", "credit_contract_id", "loan_apply_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004503, 'TEST_BILL_NO_4', 910000000000001003, 910000000000004403, 910000000000003103, 910000000000004203, 910000000000004003, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO "loan_contract" ("loan_contract_id", "bill_no", "credit_contract_id", "loan_apply_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004504, 'TEST_BILL_NO_5', 910000000000001004, 910000000000004404, 910000000000003104, 910000000000004204, 910000000000004004, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO "loan_contract" ("loan_contract_id", "bill_no", "credit_contract_id", "loan_apply_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004505, 'TEST_BILL_NO_6', 910000000000001005, 910000000000004405, 910000000000003105, 910000000000004205, 910000000000004005, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO "loan_contract" ("loan_contract_id", "bill_no", "credit_contract_id", "loan_apply_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004506, 'TEST_BILL_NO_7', 910000000000001006, 910000000000004406, 910000000000003106, 910000000000004206, 910000000000004006, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO "loan_contract" ("loan_contract_id", "bill_no", "credit_contract_id", "loan_apply_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004507, 'TEST_BILL_NO_8', 910000000000001007, 910000000000004407, 910000000000003107, 910000000000004207, 910000000000004007, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO "loan_contract" ("loan_contract_id", "bill_no", "credit_contract_id", "loan_apply_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004508, 'TEST_BILL_NO_9', 910000000000001008, 910000000000004408, 910000000000003108, 910000000000004208, 910000000000004008, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');
INSERT INTO "loan_contract" ("loan_contract_id", "bill_no", "credit_contract_id", "loan_apply_id", "line_id", "customer_id", "product_id", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004509, 'TEST_BILL_NO_10', 910000000000001009, 910000000000004409, 910000000000003109, 910000000000004209, 910000000000004009, 'MXN', 'DISBURSING', 'EFFECTIVE', '0');

-- repay_apply (10 test rows)
INSERT INTO "repay_apply" ("repay_apply_id", "loan_contract_id", "credit_contract_id", "customer_id", "repay_type", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004600, 910000000000004500, 910000000000001000, 910000000000004200, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO "repay_apply" ("repay_apply_id", "loan_contract_id", "credit_contract_id", "customer_id", "repay_type", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004601, 910000000000004501, 910000000000001001, 910000000000004201, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO "repay_apply" ("repay_apply_id", "loan_contract_id", "credit_contract_id", "customer_id", "repay_type", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004602, 910000000000004502, 910000000000001002, 910000000000004202, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO "repay_apply" ("repay_apply_id", "loan_contract_id", "credit_contract_id", "customer_id", "repay_type", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004603, 910000000000004503, 910000000000001003, 910000000000004203, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO "repay_apply" ("repay_apply_id", "loan_contract_id", "credit_contract_id", "customer_id", "repay_type", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004604, 910000000000004504, 910000000000001004, 910000000000004204, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO "repay_apply" ("repay_apply_id", "loan_contract_id", "credit_contract_id", "customer_id", "repay_type", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004605, 910000000000004505, 910000000000001005, 910000000000004205, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO "repay_apply" ("repay_apply_id", "loan_contract_id", "credit_contract_id", "customer_id", "repay_type", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004606, 910000000000004506, 910000000000001006, 910000000000004206, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO "repay_apply" ("repay_apply_id", "loan_contract_id", "credit_contract_id", "customer_id", "repay_type", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004607, 910000000000004507, 910000000000001007, 910000000000004207, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO "repay_apply" ("repay_apply_id", "loan_contract_id", "credit_contract_id", "customer_id", "repay_type", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004608, 910000000000004508, 910000000000001008, 910000000000004208, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');
INSERT INTO "repay_apply" ("repay_apply_id", "loan_contract_id", "credit_contract_id", "customer_id", "repay_type", "currency", "process_status", "biz_status", "del_flag") VALUES (910000000000004609, 910000000000004509, 910000000000001009, 910000000000004209, 'NORMAL', 'MXN', 'PENDING', 'TO_VERIFY', '0');

-- repay_record (10 test rows)
INSERT INTO "repay_record" ("record_id", "repay_apply_id", "loan_contract_id", "credit_contract_id", "schedule_id", "customer_id", "currency", "biz_status", "del_flag") VALUES (910000000000004700, 910000000000004600, 910000000000004500, 910000000000001000, 910000000000004800, 910000000000004200, 'MXN', 'SUCCESS', '0');
INSERT INTO "repay_record" ("record_id", "repay_apply_id", "loan_contract_id", "credit_contract_id", "schedule_id", "customer_id", "currency", "biz_status", "del_flag") VALUES (910000000000004701, 910000000000004601, 910000000000004501, 910000000000001001, 910000000000004801, 910000000000004201, 'MXN', 'SUCCESS', '0');
INSERT INTO "repay_record" ("record_id", "repay_apply_id", "loan_contract_id", "credit_contract_id", "schedule_id", "customer_id", "currency", "biz_status", "del_flag") VALUES (910000000000004702, 910000000000004602, 910000000000004502, 910000000000001002, 910000000000004802, 910000000000004202, 'MXN', 'SUCCESS', '0');
INSERT INTO "repay_record" ("record_id", "repay_apply_id", "loan_contract_id", "credit_contract_id", "schedule_id", "customer_id", "currency", "biz_status", "del_flag") VALUES (910000000000004703, 910000000000004603, 910000000000004503, 910000000000001003, 910000000000004803, 910000000000004203, 'MXN', 'SUCCESS', '0');
INSERT INTO "repay_record" ("record_id", "repay_apply_id", "loan_contract_id", "credit_contract_id", "schedule_id", "customer_id", "currency", "biz_status", "del_flag") VALUES (910000000000004704, 910000000000004604, 910000000000004504, 910000000000001004, 910000000000004804, 910000000000004204, 'MXN', 'SUCCESS', '0');
INSERT INTO "repay_record" ("record_id", "repay_apply_id", "loan_contract_id", "credit_contract_id", "schedule_id", "customer_id", "currency", "biz_status", "del_flag") VALUES (910000000000004705, 910000000000004605, 910000000000004505, 910000000000001005, 910000000000004805, 910000000000004205, 'MXN', 'SUCCESS', '0');
INSERT INTO "repay_record" ("record_id", "repay_apply_id", "loan_contract_id", "credit_contract_id", "schedule_id", "customer_id", "currency", "biz_status", "del_flag") VALUES (910000000000004706, 910000000000004606, 910000000000004506, 910000000000001006, 910000000000004806, 910000000000004206, 'MXN', 'SUCCESS', '0');
INSERT INTO "repay_record" ("record_id", "repay_apply_id", "loan_contract_id", "credit_contract_id", "schedule_id", "customer_id", "currency", "biz_status", "del_flag") VALUES (910000000000004707, 910000000000004607, 910000000000004507, 910000000000001007, 910000000000004807, 910000000000004207, 'MXN', 'SUCCESS', '0');
INSERT INTO "repay_record" ("record_id", "repay_apply_id", "loan_contract_id", "credit_contract_id", "schedule_id", "customer_id", "currency", "biz_status", "del_flag") VALUES (910000000000004708, 910000000000004608, 910000000000004508, 910000000000001008, 910000000000004808, 910000000000004208, 'MXN', 'SUCCESS', '0');
INSERT INTO "repay_record" ("record_id", "repay_apply_id", "loan_contract_id", "credit_contract_id", "schedule_id", "customer_id", "currency", "biz_status", "del_flag") VALUES (910000000000004709, 910000000000004609, 910000000000004509, 910000000000001009, 910000000000004809, 910000000000004209, 'MXN', 'SUCCESS', '0');

-- repay_schedule (10 test rows)
INSERT INTO "repay_schedule" ("schedule_id", "loan_contract_id", "credit_contract_id", "biz_status", "del_flag") VALUES (910000000000004800, 910000000000004500, 910000000000001000, 'NOT_DUE', '0');
INSERT INTO "repay_schedule" ("schedule_id", "loan_contract_id", "credit_contract_id", "biz_status", "del_flag") VALUES (910000000000004801, 910000000000004501, 910000000000001001, 'NOT_DUE', '0');
INSERT INTO "repay_schedule" ("schedule_id", "loan_contract_id", "credit_contract_id", "biz_status", "del_flag") VALUES (910000000000004802, 910000000000004502, 910000000000001002, 'NOT_DUE', '0');
INSERT INTO "repay_schedule" ("schedule_id", "loan_contract_id", "credit_contract_id", "biz_status", "del_flag") VALUES (910000000000004803, 910000000000004503, 910000000000001003, 'NOT_DUE', '0');
INSERT INTO "repay_schedule" ("schedule_id", "loan_contract_id", "credit_contract_id", "biz_status", "del_flag") VALUES (910000000000004804, 910000000000004504, 910000000000001004, 'NOT_DUE', '0');
INSERT INTO "repay_schedule" ("schedule_id", "loan_contract_id", "credit_contract_id", "biz_status", "del_flag") VALUES (910000000000004805, 910000000000004505, 910000000000001005, 'NOT_DUE', '0');
INSERT INTO "repay_schedule" ("schedule_id", "loan_contract_id", "credit_contract_id", "biz_status", "del_flag") VALUES (910000000000004806, 910000000000004506, 910000000000001006, 'NOT_DUE', '0');
INSERT INTO "repay_schedule" ("schedule_id", "loan_contract_id", "credit_contract_id", "biz_status", "del_flag") VALUES (910000000000004807, 910000000000004507, 910000000000001007, 'NOT_DUE', '0');
INSERT INTO "repay_schedule" ("schedule_id", "loan_contract_id", "credit_contract_id", "biz_status", "del_flag") VALUES (910000000000004808, 910000000000004508, 910000000000001008, 'NOT_DUE', '0');
INSERT INTO "repay_schedule" ("schedule_id", "loan_contract_id", "credit_contract_id", "biz_status", "del_flag") VALUES (910000000000004809, 910000000000004509, 910000000000001009, 'NOT_DUE', '0');


-- credit_product_risk_config (10 test rows)
INSERT INTO "credit_product_risk_config" ("risk_config_id", "product_id", "version_no", "config_status", "base_rate", "min_interest_rate", "max_interest_rate", "risk_premium_cap", "risk_grade_rates_json", "cat_calc_version", "min_amount", "max_amount", "trial_min_amount", "term_options_json", "min_down_payment_rate", "max_dti_rate", "auto_effective_flag", "change_summary", "submitted_by", "submitted_time", "approved_by", "approved_time", "effective_time", "expire_time", "config_hash", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009000, 910000000000004000, 1, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_1', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_1', 'TEST_SUBMITTED_BY_1', NULL, 'TEST_APPROVED_BY_1', NULL, NULL, '2026-01-01 00:00:00', 'TEST_CONFIG_HASH_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_product_risk_config" ("risk_config_id", "product_id", "version_no", "config_status", "base_rate", "min_interest_rate", "max_interest_rate", "risk_premium_cap", "risk_grade_rates_json", "cat_calc_version", "min_amount", "max_amount", "trial_min_amount", "term_options_json", "min_down_payment_rate", "max_dti_rate", "auto_effective_flag", "change_summary", "submitted_by", "submitted_time", "approved_by", "approved_time", "effective_time", "expire_time", "config_hash", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009001, 910000000000004001, 2, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_2', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_2', 'TEST_SUBMITTED_BY_2', NULL, 'TEST_APPROVED_BY_2', NULL, NULL, '2026-01-02 00:00:00', 'TEST_CONFIG_HASH_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_product_risk_config" ("risk_config_id", "product_id", "version_no", "config_status", "base_rate", "min_interest_rate", "max_interest_rate", "risk_premium_cap", "risk_grade_rates_json", "cat_calc_version", "min_amount", "max_amount", "trial_min_amount", "term_options_json", "min_down_payment_rate", "max_dti_rate", "auto_effective_flag", "change_summary", "submitted_by", "submitted_time", "approved_by", "approved_time", "effective_time", "expire_time", "config_hash", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009002, 910000000000004002, 3, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_3', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_3', 'TEST_SUBMITTED_BY_3', NULL, 'TEST_APPROVED_BY_3', NULL, NULL, '2026-01-03 00:00:00', 'TEST_CONFIG_HASH_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_product_risk_config" ("risk_config_id", "product_id", "version_no", "config_status", "base_rate", "min_interest_rate", "max_interest_rate", "risk_premium_cap", "risk_grade_rates_json", "cat_calc_version", "min_amount", "max_amount", "trial_min_amount", "term_options_json", "min_down_payment_rate", "max_dti_rate", "auto_effective_flag", "change_summary", "submitted_by", "submitted_time", "approved_by", "approved_time", "effective_time", "expire_time", "config_hash", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009003, 910000000000004003, 4, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_4', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_4', 'TEST_SUBMITTED_BY_4', NULL, 'TEST_APPROVED_BY_4', NULL, NULL, '2026-01-04 00:00:00', 'TEST_CONFIG_HASH_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_product_risk_config" ("risk_config_id", "product_id", "version_no", "config_status", "base_rate", "min_interest_rate", "max_interest_rate", "risk_premium_cap", "risk_grade_rates_json", "cat_calc_version", "min_amount", "max_amount", "trial_min_amount", "term_options_json", "min_down_payment_rate", "max_dti_rate", "auto_effective_flag", "change_summary", "submitted_by", "submitted_time", "approved_by", "approved_time", "effective_time", "expire_time", "config_hash", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009004, 910000000000004004, 5, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_5', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_5', 'TEST_SUBMITTED_BY_5', NULL, 'TEST_APPROVED_BY_5', NULL, NULL, '2026-01-05 00:00:00', 'TEST_CONFIG_HASH_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_product_risk_config" ("risk_config_id", "product_id", "version_no", "config_status", "base_rate", "min_interest_rate", "max_interest_rate", "risk_premium_cap", "risk_grade_rates_json", "cat_calc_version", "min_amount", "max_amount", "trial_min_amount", "term_options_json", "min_down_payment_rate", "max_dti_rate", "auto_effective_flag", "change_summary", "submitted_by", "submitted_time", "approved_by", "approved_time", "effective_time", "expire_time", "config_hash", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009005, 910000000000004005, 6, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_6', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_6', 'TEST_SUBMITTED_BY_6', NULL, 'TEST_APPROVED_BY_6', NULL, NULL, '2026-01-06 00:00:00', 'TEST_CONFIG_HASH_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_product_risk_config" ("risk_config_id", "product_id", "version_no", "config_status", "base_rate", "min_interest_rate", "max_interest_rate", "risk_premium_cap", "risk_grade_rates_json", "cat_calc_version", "min_amount", "max_amount", "trial_min_amount", "term_options_json", "min_down_payment_rate", "max_dti_rate", "auto_effective_flag", "change_summary", "submitted_by", "submitted_time", "approved_by", "approved_time", "effective_time", "expire_time", "config_hash", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009006, 910000000000004006, 7, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_7', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_7', 'TEST_SUBMITTED_BY_7', NULL, 'TEST_APPROVED_BY_7', NULL, NULL, '2026-01-07 00:00:00', 'TEST_CONFIG_HASH_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_product_risk_config" ("risk_config_id", "product_id", "version_no", "config_status", "base_rate", "min_interest_rate", "max_interest_rate", "risk_premium_cap", "risk_grade_rates_json", "cat_calc_version", "min_amount", "max_amount", "trial_min_amount", "term_options_json", "min_down_payment_rate", "max_dti_rate", "auto_effective_flag", "change_summary", "submitted_by", "submitted_time", "approved_by", "approved_time", "effective_time", "expire_time", "config_hash", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009007, 910000000000004007, 8, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_8', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_8', 'TEST_SUBMITTED_BY_8', NULL, 'TEST_APPROVED_BY_8', NULL, NULL, '2026-01-08 00:00:00', 'TEST_CONFIG_HASH_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_product_risk_config" ("risk_config_id", "product_id", "version_no", "config_status", "base_rate", "min_interest_rate", "max_interest_rate", "risk_premium_cap", "risk_grade_rates_json", "cat_calc_version", "min_amount", "max_amount", "trial_min_amount", "term_options_json", "min_down_payment_rate", "max_dti_rate", "auto_effective_flag", "change_summary", "submitted_by", "submitted_time", "approved_by", "approved_time", "effective_time", "expire_time", "config_hash", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009008, 910000000000004008, 9, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_9', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_9', 'TEST_SUBMITTED_BY_9', NULL, 'TEST_APPROVED_BY_9', NULL, NULL, '2026-01-09 00:00:00', 'TEST_CONFIG_HASH_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_product_risk_config" ("risk_config_id", "product_id", "version_no", "config_status", "base_rate", "min_interest_rate", "max_interest_rate", "risk_premium_cap", "risk_grade_rates_json", "cat_calc_version", "min_amount", "max_amount", "trial_min_amount", "term_options_json", "min_down_payment_rate", "max_dti_rate", "auto_effective_flag", "change_summary", "submitted_by", "submitted_time", "approved_by", "approved_time", "effective_time", "expire_time", "config_hash", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009009, 910000000000004009, 10, 'DRAFT', NULL, NULL, NULL, NULL, NULL, 'TEST_CAT_CALC_VERSION_10', NULL, NULL, NULL, NULL, NULL, NULL, 'N', 'TEST_CHANGE_SUMMARY_10', 'TEST_SUBMITTED_BY_10', NULL, 'TEST_APPROVED_BY_10', NULL, NULL, '2026-01-10 00:00:00', 'TEST_CONFIG_HASH_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- credit_collection_case (10 test rows)
INSERT INTO "credit_collection_case" ("case_id", "case_no", "loan_contract_id", "customer_id", "apply_id", "product_id", "admin_case_id", "overdue_days", "overdue_amount", "remaining_periods", "region_code", "risk_level", "behavior_score", "channel", "case_status", "priority", "strategy_version", "queue_code", "owner_id", "owner_type", "assigned_time", "next_follow_time", "closed_time", "version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009100, 'TEST_CREDIT_COLLECTION_CASE_1', 910000000000000000, 910000000000000000, NULL, NULL, NULL, 0, 0.00, 0, 'TEST_REGION_CODE_1', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_1', 'NEW', 0, 'TEST_STRATEGY_VERSION_1', 'QUEUE_1', 'TEST_OWNER_ID_1', 'TEST_OWNER_TYPE_', '2025-01-01 00:00:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_case" ("case_id", "case_no", "loan_contract_id", "customer_id", "apply_id", "product_id", "admin_case_id", "overdue_days", "overdue_amount", "remaining_periods", "region_code", "risk_level", "behavior_score", "channel", "case_status", "priority", "strategy_version", "queue_code", "owner_id", "owner_type", "assigned_time", "next_follow_time", "closed_time", "version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009101, 'TEST_CREDIT_COLLECTION_CASE_2', 910000000000000001, 910000000000000001, NULL, NULL, NULL, 1, 0.00, 0, 'TEST_REGION_CODE_2', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_2', 'NEW', 0, 'TEST_STRATEGY_VERSION_2', 'QUEUE_1', 'TEST_OWNER_ID_2', 'TEST_OWNER_TYPE_', '2025-01-01 00:01:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_case" ("case_id", "case_no", "loan_contract_id", "customer_id", "apply_id", "product_id", "admin_case_id", "overdue_days", "overdue_amount", "remaining_periods", "region_code", "risk_level", "behavior_score", "channel", "case_status", "priority", "strategy_version", "queue_code", "owner_id", "owner_type", "assigned_time", "next_follow_time", "closed_time", "version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009102, 'TEST_CREDIT_COLLECTION_CASE_3', 910000000000000002, 910000000000000002, NULL, NULL, NULL, 2, 0.00, 0, 'TEST_REGION_CODE_3', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_3', 'NEW', 0, 'TEST_STRATEGY_VERSION_3', 'QUEUE_1', 'TEST_OWNER_ID_3', 'TEST_OWNER_TYPE_', '2025-01-01 00:02:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_case" ("case_id", "case_no", "loan_contract_id", "customer_id", "apply_id", "product_id", "admin_case_id", "overdue_days", "overdue_amount", "remaining_periods", "region_code", "risk_level", "behavior_score", "channel", "case_status", "priority", "strategy_version", "queue_code", "owner_id", "owner_type", "assigned_time", "next_follow_time", "closed_time", "version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009103, 'TEST_CREDIT_COLLECTION_CASE_4', 910000000000000003, 910000000000000003, NULL, NULL, NULL, 3, 0.00, 0, 'TEST_REGION_CODE_4', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_4', 'NEW', 0, 'TEST_STRATEGY_VERSION_4', 'QUEUE_1', 'TEST_OWNER_ID_4', 'TEST_OWNER_TYPE_', '2025-01-01 00:03:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_case" ("case_id", "case_no", "loan_contract_id", "customer_id", "apply_id", "product_id", "admin_case_id", "overdue_days", "overdue_amount", "remaining_periods", "region_code", "risk_level", "behavior_score", "channel", "case_status", "priority", "strategy_version", "queue_code", "owner_id", "owner_type", "assigned_time", "next_follow_time", "closed_time", "version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009104, 'TEST_CREDIT_COLLECTION_CASE_5', 910000000000000004, 910000000000000004, NULL, NULL, NULL, 4, 0.00, 0, 'TEST_REGION_CODE_5', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_5', 'NEW', 0, 'TEST_STRATEGY_VERSION_5', 'QUEUE_1', 'TEST_OWNER_ID_5', 'TEST_OWNER_TYPE_', '2025-01-01 00:04:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_case" ("case_id", "case_no", "loan_contract_id", "customer_id", "apply_id", "product_id", "admin_case_id", "overdue_days", "overdue_amount", "remaining_periods", "region_code", "risk_level", "behavior_score", "channel", "case_status", "priority", "strategy_version", "queue_code", "owner_id", "owner_type", "assigned_time", "next_follow_time", "closed_time", "version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009105, 'TEST_CREDIT_COLLECTION_CASE_6', 910000000000000005, 910000000000000005, NULL, NULL, NULL, 5, 0.00, 0, 'TEST_REGION_CODE_6', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_6', 'NEW', 0, 'TEST_STRATEGY_VERSION_6', 'QUEUE_1', 'TEST_OWNER_ID_6', 'TEST_OWNER_TYPE_', '2025-01-01 00:05:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_case" ("case_id", "case_no", "loan_contract_id", "customer_id", "apply_id", "product_id", "admin_case_id", "overdue_days", "overdue_amount", "remaining_periods", "region_code", "risk_level", "behavior_score", "channel", "case_status", "priority", "strategy_version", "queue_code", "owner_id", "owner_type", "assigned_time", "next_follow_time", "closed_time", "version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009106, 'TEST_CREDIT_COLLECTION_CASE_7', 910000000000000006, 910000000000000006, NULL, NULL, NULL, 6, 0.00, 0, 'TEST_REGION_CODE_7', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_7', 'NEW', 0, 'TEST_STRATEGY_VERSION_7', 'QUEUE_1', 'TEST_OWNER_ID_7', 'TEST_OWNER_TYPE_', '2025-01-01 00:06:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_case" ("case_id", "case_no", "loan_contract_id", "customer_id", "apply_id", "product_id", "admin_case_id", "overdue_days", "overdue_amount", "remaining_periods", "region_code", "risk_level", "behavior_score", "channel", "case_status", "priority", "strategy_version", "queue_code", "owner_id", "owner_type", "assigned_time", "next_follow_time", "closed_time", "version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009107, 'TEST_CREDIT_COLLECTION_CASE_8', 910000000000000007, 910000000000000007, NULL, NULL, NULL, 7, 0.00, 0, 'TEST_REGION_CODE_8', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_8', 'NEW', 0, 'TEST_STRATEGY_VERSION_8', 'QUEUE_1', 'TEST_OWNER_ID_8', 'TEST_OWNER_TYPE_', '2025-01-01 00:07:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_case" ("case_id", "case_no", "loan_contract_id", "customer_id", "apply_id", "product_id", "admin_case_id", "overdue_days", "overdue_amount", "remaining_periods", "region_code", "risk_level", "behavior_score", "channel", "case_status", "priority", "strategy_version", "queue_code", "owner_id", "owner_type", "assigned_time", "next_follow_time", "closed_time", "version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009108, 'TEST_CREDIT_COLLECTION_CASE_9', 910000000000000008, 910000000000000008, NULL, NULL, NULL, 8, 0.00, 0, 'TEST_REGION_CODE_9', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_9', 'NEW', 0, 'TEST_STRATEGY_VERSION_9', 'QUEUE_1', 'TEST_OWNER_ID_9', 'TEST_OWNER_TYPE_', '2025-01-01 00:08:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_case" ("case_id", "case_no", "loan_contract_id", "customer_id", "apply_id", "product_id", "admin_case_id", "overdue_days", "overdue_amount", "remaining_periods", "region_code", "risk_level", "behavior_score", "channel", "case_status", "priority", "strategy_version", "queue_code", "owner_id", "owner_type", "assigned_time", "next_follow_time", "closed_time", "version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009109, 'TEST_CREDIT_COLLECTION_CASE_10', 910000000000000009, 910000000000000009, NULL, NULL, NULL, 9, 0.00, 0, 'TEST_REGION_CODE_10', 'TEST_RISK_LEVEL_', NULL, 'TEST_CHANNEL_10', 'NEW', 0, 'TEST_STRATEGY_VERSION_10', 'QUEUE_1', 'TEST_OWNER_ID_10', 'TEST_OWNER_TYPE_', '2025-01-01 00:09:00', NULL, NULL, 0, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- credit_collection_assignment (10 test rows)
INSERT INTO "credit_collection_assignment" ("assignment_id", "case_id", "assignment_type", "from_owner_id", "from_queue_code", "to_owner_id", "to_queue_code", "to_owner_type", "strategy_version", "reason_code", "reason", "assigned_by", "assigned_time", "receipt_no", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009200, 910000000000000000, 'AUTO', 'TEST_FROM_OWNER_ID_1', 'TEST_FROM_QUEUE_CODE_1', 'TEST_TO_OWNER_ID_1', 'TEST_TO_QUEUE_CODE_1', 'INTERNAL', 'TEST_STRATEGY_VERSION_1', 'TEST_REASON_CODE_1', 'TEST_REASON_1', 'TEST_ASSIGNED_BY_1', '2025-01-01', 'TEST_RECEIPT_NO_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_assignment" ("assignment_id", "case_id", "assignment_type", "from_owner_id", "from_queue_code", "to_owner_id", "to_queue_code", "to_owner_type", "strategy_version", "reason_code", "reason", "assigned_by", "assigned_time", "receipt_no", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009201, 910000000000000001, 'AUTO', 'TEST_FROM_OWNER_ID_2', 'TEST_FROM_QUEUE_CODE_2', 'TEST_TO_OWNER_ID_2', 'TEST_TO_QUEUE_CODE_2', 'INTERNAL', 'TEST_STRATEGY_VERSION_2', 'TEST_REASON_CODE_2', 'TEST_REASON_2', 'TEST_ASSIGNED_BY_2', '2025-01-02', 'TEST_RECEIPT_NO_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_assignment" ("assignment_id", "case_id", "assignment_type", "from_owner_id", "from_queue_code", "to_owner_id", "to_queue_code", "to_owner_type", "strategy_version", "reason_code", "reason", "assigned_by", "assigned_time", "receipt_no", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009202, 910000000000000002, 'AUTO', 'TEST_FROM_OWNER_ID_3', 'TEST_FROM_QUEUE_CODE_3', 'TEST_TO_OWNER_ID_3', 'TEST_TO_QUEUE_CODE_3', 'INTERNAL', 'TEST_STRATEGY_VERSION_3', 'TEST_REASON_CODE_3', 'TEST_REASON_3', 'TEST_ASSIGNED_BY_3', '2025-01-03', 'TEST_RECEIPT_NO_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_assignment" ("assignment_id", "case_id", "assignment_type", "from_owner_id", "from_queue_code", "to_owner_id", "to_queue_code", "to_owner_type", "strategy_version", "reason_code", "reason", "assigned_by", "assigned_time", "receipt_no", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009203, 910000000000000003, 'AUTO', 'TEST_FROM_OWNER_ID_4', 'TEST_FROM_QUEUE_CODE_4', 'TEST_TO_OWNER_ID_4', 'TEST_TO_QUEUE_CODE_4', 'INTERNAL', 'TEST_STRATEGY_VERSION_4', 'TEST_REASON_CODE_4', 'TEST_REASON_4', 'TEST_ASSIGNED_BY_4', '2025-01-04', 'TEST_RECEIPT_NO_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_assignment" ("assignment_id", "case_id", "assignment_type", "from_owner_id", "from_queue_code", "to_owner_id", "to_queue_code", "to_owner_type", "strategy_version", "reason_code", "reason", "assigned_by", "assigned_time", "receipt_no", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009204, 910000000000000004, 'AUTO', 'TEST_FROM_OWNER_ID_5', 'TEST_FROM_QUEUE_CODE_5', 'TEST_TO_OWNER_ID_5', 'TEST_TO_QUEUE_CODE_5', 'INTERNAL', 'TEST_STRATEGY_VERSION_5', 'TEST_REASON_CODE_5', 'TEST_REASON_5', 'TEST_ASSIGNED_BY_5', '2025-01-05', 'TEST_RECEIPT_NO_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_assignment" ("assignment_id", "case_id", "assignment_type", "from_owner_id", "from_queue_code", "to_owner_id", "to_queue_code", "to_owner_type", "strategy_version", "reason_code", "reason", "assigned_by", "assigned_time", "receipt_no", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009205, 910000000000000005, 'AUTO', 'TEST_FROM_OWNER_ID_6', 'TEST_FROM_QUEUE_CODE_6', 'TEST_TO_OWNER_ID_6', 'TEST_TO_QUEUE_CODE_6', 'INTERNAL', 'TEST_STRATEGY_VERSION_6', 'TEST_REASON_CODE_6', 'TEST_REASON_6', 'TEST_ASSIGNED_BY_6', '2025-01-06', 'TEST_RECEIPT_NO_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_assignment" ("assignment_id", "case_id", "assignment_type", "from_owner_id", "from_queue_code", "to_owner_id", "to_queue_code", "to_owner_type", "strategy_version", "reason_code", "reason", "assigned_by", "assigned_time", "receipt_no", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009206, 910000000000000006, 'AUTO', 'TEST_FROM_OWNER_ID_7', 'TEST_FROM_QUEUE_CODE_7', 'TEST_TO_OWNER_ID_7', 'TEST_TO_QUEUE_CODE_7', 'INTERNAL', 'TEST_STRATEGY_VERSION_7', 'TEST_REASON_CODE_7', 'TEST_REASON_7', 'TEST_ASSIGNED_BY_7', '2025-01-07', 'TEST_RECEIPT_NO_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_assignment" ("assignment_id", "case_id", "assignment_type", "from_owner_id", "from_queue_code", "to_owner_id", "to_queue_code", "to_owner_type", "strategy_version", "reason_code", "reason", "assigned_by", "assigned_time", "receipt_no", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009207, 910000000000000007, 'AUTO', 'TEST_FROM_OWNER_ID_8', 'TEST_FROM_QUEUE_CODE_8', 'TEST_TO_OWNER_ID_8', 'TEST_TO_QUEUE_CODE_8', 'INTERNAL', 'TEST_STRATEGY_VERSION_8', 'TEST_REASON_CODE_8', 'TEST_REASON_8', 'TEST_ASSIGNED_BY_8', '2025-01-08', 'TEST_RECEIPT_NO_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_assignment" ("assignment_id", "case_id", "assignment_type", "from_owner_id", "from_queue_code", "to_owner_id", "to_queue_code", "to_owner_type", "strategy_version", "reason_code", "reason", "assigned_by", "assigned_time", "receipt_no", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009208, 910000000000000008, 'AUTO', 'TEST_FROM_OWNER_ID_9', 'TEST_FROM_QUEUE_CODE_9', 'TEST_TO_OWNER_ID_9', 'TEST_TO_QUEUE_CODE_9', 'INTERNAL', 'TEST_STRATEGY_VERSION_9', 'TEST_REASON_CODE_9', 'TEST_REASON_9', 'TEST_ASSIGNED_BY_9', '2025-01-09', 'TEST_RECEIPT_NO_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_assignment" ("assignment_id", "case_id", "assignment_type", "from_owner_id", "from_queue_code", "to_owner_id", "to_queue_code", "to_owner_type", "strategy_version", "reason_code", "reason", "assigned_by", "assigned_time", "receipt_no", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009209, 910000000000000009, 'AUTO', 'TEST_FROM_OWNER_ID_10', 'TEST_FROM_QUEUE_CODE_10', 'TEST_TO_OWNER_ID_10', 'TEST_TO_QUEUE_CODE_10', 'INTERNAL', 'TEST_STRATEGY_VERSION_10', 'TEST_REASON_CODE_10', 'TEST_REASON_10', 'TEST_ASSIGNED_BY_10', '2025-01-10', 'TEST_RECEIPT_NO_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- credit_collection_promise (10 test rows)
INSERT INTO "credit_collection_promise" ("promise_id", "promise_no", "case_id", "loan_contract_id", "customer_id", "promise_date", "promise_amount", "currency", "contact_channel", "promise_status", "collector_id", "kept_time", "broken_time", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009300, 'TEST_CREDIT_COLLECTION_PROMISE_1', 910000000000000000, 910000000000000000, 910000000000000000, '2025-01-01', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_promise" ("promise_id", "promise_no", "case_id", "loan_contract_id", "customer_id", "promise_date", "promise_amount", "currency", "contact_channel", "promise_status", "collector_id", "kept_time", "broken_time", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009301, 'TEST_CREDIT_COLLECTION_PROMISE_2', 910000000000000001, 910000000000000001, 910000000000000001, '2025-01-02', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_promise" ("promise_id", "promise_no", "case_id", "loan_contract_id", "customer_id", "promise_date", "promise_amount", "currency", "contact_channel", "promise_status", "collector_id", "kept_time", "broken_time", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009302, 'TEST_CREDIT_COLLECTION_PROMISE_3', 910000000000000002, 910000000000000002, 910000000000000002, '2025-01-03', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_promise" ("promise_id", "promise_no", "case_id", "loan_contract_id", "customer_id", "promise_date", "promise_amount", "currency", "contact_channel", "promise_status", "collector_id", "kept_time", "broken_time", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009303, 'TEST_CREDIT_COLLECTION_PROMISE_4', 910000000000000003, 910000000000000003, 910000000000000003, '2025-01-04', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_promise" ("promise_id", "promise_no", "case_id", "loan_contract_id", "customer_id", "promise_date", "promise_amount", "currency", "contact_channel", "promise_status", "collector_id", "kept_time", "broken_time", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009304, 'TEST_CREDIT_COLLECTION_PROMISE_5', 910000000000000004, 910000000000000004, 910000000000000004, '2025-01-05', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_promise" ("promise_id", "promise_no", "case_id", "loan_contract_id", "customer_id", "promise_date", "promise_amount", "currency", "contact_channel", "promise_status", "collector_id", "kept_time", "broken_time", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009305, 'TEST_CREDIT_COLLECTION_PROMISE_6', 910000000000000005, 910000000000000005, 910000000000000005, '2025-01-06', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_promise" ("promise_id", "promise_no", "case_id", "loan_contract_id", "customer_id", "promise_date", "promise_amount", "currency", "contact_channel", "promise_status", "collector_id", "kept_time", "broken_time", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009306, 'TEST_CREDIT_COLLECTION_PROMISE_7', 910000000000000006, 910000000000000006, 910000000000000006, '2025-01-07', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_promise" ("promise_id", "promise_no", "case_id", "loan_contract_id", "customer_id", "promise_date", "promise_amount", "currency", "contact_channel", "promise_status", "collector_id", "kept_time", "broken_time", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009307, 'TEST_CREDIT_COLLECTION_PROMISE_8', 910000000000000007, 910000000000000007, 910000000000000007, '2025-01-08', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_promise" ("promise_id", "promise_no", "case_id", "loan_contract_id", "customer_id", "promise_date", "promise_amount", "currency", "contact_channel", "promise_status", "collector_id", "kept_time", "broken_time", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009308, 'TEST_CREDIT_COLLECTION_PROMISE_9', 910000000000000008, 910000000000000008, 910000000000000008, '2025-01-09', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_collection_promise" ("promise_id", "promise_no", "case_id", "loan_contract_id", "customer_id", "promise_date", "promise_amount", "currency", "contact_channel", "promise_status", "collector_id", "kept_time", "broken_time", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009309, 'TEST_CREDIT_COLLECTION_PROMISE_10', 910000000000000009, 910000000000000009, 910000000000000009, '2025-01-10', 100.00, 'MXN', 'CALL', 'ACTIVE', 'COLLECTOR_1', NULL, NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- credit_behavior_event (10 test rows)
INSERT INTO "credit_behavior_event" ("event_id", "event_no", "batch_no", "apply_id", "customer_id", "session_id", "event_type", "page_code", "field_code", "event_time", "received_time", "client_time", "device_id_hash", "ip_hash", "attributes_json", "consent_id", "source_platform", "sdk_version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009400, 'TEST_CREDIT_BEHAVIOR_EVENT_1', 'TEST_BATCH_NO_1', NULL, NULL, 'TEST_SESSION_ID_1', 'APP_FORM', 'TEST_PAGE_CODE_1', 'TEST_FIELD_CODE_1', '2025-01-01', '2025-01-01', '2025-01-01 00:00:00', 'TEST_DEVICE_ID_HASH_1', 'TEST_IP_HASH_1', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_1', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_behavior_event" ("event_id", "event_no", "batch_no", "apply_id", "customer_id", "session_id", "event_type", "page_code", "field_code", "event_time", "received_time", "client_time", "device_id_hash", "ip_hash", "attributes_json", "consent_id", "source_platform", "sdk_version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009401, 'TEST_CREDIT_BEHAVIOR_EVENT_2', 'TEST_BATCH_NO_2', NULL, NULL, 'TEST_SESSION_ID_2', 'APP_FORM', 'TEST_PAGE_CODE_2', 'TEST_FIELD_CODE_2', '2025-01-02', '2025-01-02', '2025-01-01 00:01:00', 'TEST_DEVICE_ID_HASH_2', 'TEST_IP_HASH_2', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_2', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_behavior_event" ("event_id", "event_no", "batch_no", "apply_id", "customer_id", "session_id", "event_type", "page_code", "field_code", "event_time", "received_time", "client_time", "device_id_hash", "ip_hash", "attributes_json", "consent_id", "source_platform", "sdk_version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009402, 'TEST_CREDIT_BEHAVIOR_EVENT_3', 'TEST_BATCH_NO_3', NULL, NULL, 'TEST_SESSION_ID_3', 'APP_FORM', 'TEST_PAGE_CODE_3', 'TEST_FIELD_CODE_3', '2025-01-03', '2025-01-03', '2025-01-01 00:02:00', 'TEST_DEVICE_ID_HASH_3', 'TEST_IP_HASH_3', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_3', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_behavior_event" ("event_id", "event_no", "batch_no", "apply_id", "customer_id", "session_id", "event_type", "page_code", "field_code", "event_time", "received_time", "client_time", "device_id_hash", "ip_hash", "attributes_json", "consent_id", "source_platform", "sdk_version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009403, 'TEST_CREDIT_BEHAVIOR_EVENT_4', 'TEST_BATCH_NO_4', NULL, NULL, 'TEST_SESSION_ID_4', 'APP_FORM', 'TEST_PAGE_CODE_4', 'TEST_FIELD_CODE_4', '2025-01-04', '2025-01-04', '2025-01-01 00:03:00', 'TEST_DEVICE_ID_HASH_4', 'TEST_IP_HASH_4', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_4', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_behavior_event" ("event_id", "event_no", "batch_no", "apply_id", "customer_id", "session_id", "event_type", "page_code", "field_code", "event_time", "received_time", "client_time", "device_id_hash", "ip_hash", "attributes_json", "consent_id", "source_platform", "sdk_version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009404, 'TEST_CREDIT_BEHAVIOR_EVENT_5', 'TEST_BATCH_NO_5', NULL, NULL, 'TEST_SESSION_ID_5', 'APP_FORM', 'TEST_PAGE_CODE_5', 'TEST_FIELD_CODE_5', '2025-01-05', '2025-01-05', '2025-01-01 00:04:00', 'TEST_DEVICE_ID_HASH_5', 'TEST_IP_HASH_5', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_5', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_behavior_event" ("event_id", "event_no", "batch_no", "apply_id", "customer_id", "session_id", "event_type", "page_code", "field_code", "event_time", "received_time", "client_time", "device_id_hash", "ip_hash", "attributes_json", "consent_id", "source_platform", "sdk_version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009405, 'TEST_CREDIT_BEHAVIOR_EVENT_6', 'TEST_BATCH_NO_6', NULL, NULL, 'TEST_SESSION_ID_6', 'APP_FORM', 'TEST_PAGE_CODE_6', 'TEST_FIELD_CODE_6', '2025-01-06', '2025-01-06', '2025-01-01 00:05:00', 'TEST_DEVICE_ID_HASH_6', 'TEST_IP_HASH_6', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_6', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_behavior_event" ("event_id", "event_no", "batch_no", "apply_id", "customer_id", "session_id", "event_type", "page_code", "field_code", "event_time", "received_time", "client_time", "device_id_hash", "ip_hash", "attributes_json", "consent_id", "source_platform", "sdk_version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009406, 'TEST_CREDIT_BEHAVIOR_EVENT_7', 'TEST_BATCH_NO_7', NULL, NULL, 'TEST_SESSION_ID_7', 'APP_FORM', 'TEST_PAGE_CODE_7', 'TEST_FIELD_CODE_7', '2025-01-07', '2025-01-07', '2025-01-01 00:06:00', 'TEST_DEVICE_ID_HASH_7', 'TEST_IP_HASH_7', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_7', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_behavior_event" ("event_id", "event_no", "batch_no", "apply_id", "customer_id", "session_id", "event_type", "page_code", "field_code", "event_time", "received_time", "client_time", "device_id_hash", "ip_hash", "attributes_json", "consent_id", "source_platform", "sdk_version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009407, 'TEST_CREDIT_BEHAVIOR_EVENT_8', 'TEST_BATCH_NO_8', NULL, NULL, 'TEST_SESSION_ID_8', 'APP_FORM', 'TEST_PAGE_CODE_8', 'TEST_FIELD_CODE_8', '2025-01-08', '2025-01-08', '2025-01-01 00:07:00', 'TEST_DEVICE_ID_HASH_8', 'TEST_IP_HASH_8', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_8', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_behavior_event" ("event_id", "event_no", "batch_no", "apply_id", "customer_id", "session_id", "event_type", "page_code", "field_code", "event_time", "received_time", "client_time", "device_id_hash", "ip_hash", "attributes_json", "consent_id", "source_platform", "sdk_version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009408, 'TEST_CREDIT_BEHAVIOR_EVENT_9', 'TEST_BATCH_NO_9', NULL, NULL, 'TEST_SESSION_ID_9', 'APP_FORM', 'TEST_PAGE_CODE_9', 'TEST_FIELD_CODE_9', '2025-01-09', '2025-01-09', '2025-01-01 00:08:00', 'TEST_DEVICE_ID_HASH_9', 'TEST_IP_HASH_9', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_9', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_behavior_event" ("event_id", "event_no", "batch_no", "apply_id", "customer_id", "session_id", "event_type", "page_code", "field_code", "event_time", "received_time", "client_time", "device_id_hash", "ip_hash", "attributes_json", "consent_id", "source_platform", "sdk_version", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009409, 'TEST_CREDIT_BEHAVIOR_EVENT_10', 'TEST_BATCH_NO_10', NULL, NULL, 'TEST_SESSION_ID_10', 'APP_FORM', 'TEST_PAGE_CODE_10', 'TEST_FIELD_CODE_10', '2025-01-10', '2025-01-10', '2025-01-01 00:09:00', 'TEST_DEVICE_ID_HASH_10', 'TEST_IP_HASH_10', NULL, NULL, 'ANDROID', 'TEST_SDK_VERSION_10', NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

-- credit_risk_step_up (10 test rows)
INSERT INTO "credit_risk_step_up" ("step_up_id", "step_up_no", "request_id", "decision_id", "apply_id", "customer_id", "risk_disposition_code", "verification_type", "verification_order_id", "attempt_limit", "attempt_count", "step_up_status", "required_flag", "earliest_disburse_time", "expire_time", "completed_time", "result_json", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009500, 'TEST_CREDIT_RISK_STEP_UP_1', 'TEST_CREDIT_RISK_STEP_UP_1', 910000000000000000, 910000000000000000, 910000000000000000, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:00:00', '2026-01-01 00:00:00', '2025-01-01 00:00:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_risk_step_up" ("step_up_id", "step_up_no", "request_id", "decision_id", "apply_id", "customer_id", "risk_disposition_code", "verification_type", "verification_order_id", "attempt_limit", "attempt_count", "step_up_status", "required_flag", "earliest_disburse_time", "expire_time", "completed_time", "result_json", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009501, 'TEST_CREDIT_RISK_STEP_UP_2', 'TEST_CREDIT_RISK_STEP_UP_2', 910000000000000001, 910000000000000001, 910000000000000001, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:01:00', '2026-01-02 00:00:00', '2025-01-01 00:01:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_risk_step_up" ("step_up_id", "step_up_no", "request_id", "decision_id", "apply_id", "customer_id", "risk_disposition_code", "verification_type", "verification_order_id", "attempt_limit", "attempt_count", "step_up_status", "required_flag", "earliest_disburse_time", "expire_time", "completed_time", "result_json", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009502, 'TEST_CREDIT_RISK_STEP_UP_3', 'TEST_CREDIT_RISK_STEP_UP_3', 910000000000000002, 910000000000000002, 910000000000000002, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:02:00', '2026-01-03 00:00:00', '2025-01-01 00:02:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_risk_step_up" ("step_up_id", "step_up_no", "request_id", "decision_id", "apply_id", "customer_id", "risk_disposition_code", "verification_type", "verification_order_id", "attempt_limit", "attempt_count", "step_up_status", "required_flag", "earliest_disburse_time", "expire_time", "completed_time", "result_json", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009503, 'TEST_CREDIT_RISK_STEP_UP_4', 'TEST_CREDIT_RISK_STEP_UP_4', 910000000000000003, 910000000000000003, 910000000000000003, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:03:00', '2026-01-04 00:00:00', '2025-01-01 00:03:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_risk_step_up" ("step_up_id", "step_up_no", "request_id", "decision_id", "apply_id", "customer_id", "risk_disposition_code", "verification_type", "verification_order_id", "attempt_limit", "attempt_count", "step_up_status", "required_flag", "earliest_disburse_time", "expire_time", "completed_time", "result_json", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009504, 'TEST_CREDIT_RISK_STEP_UP_5', 'TEST_CREDIT_RISK_STEP_UP_5', 910000000000000004, 910000000000000004, 910000000000000004, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:04:00', '2026-01-05 00:00:00', '2025-01-01 00:04:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_risk_step_up" ("step_up_id", "step_up_no", "request_id", "decision_id", "apply_id", "customer_id", "risk_disposition_code", "verification_type", "verification_order_id", "attempt_limit", "attempt_count", "step_up_status", "required_flag", "earliest_disburse_time", "expire_time", "completed_time", "result_json", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009505, 'TEST_CREDIT_RISK_STEP_UP_6', 'TEST_CREDIT_RISK_STEP_UP_6', 910000000000000005, 910000000000000005, 910000000000000005, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:05:00', '2026-01-06 00:00:00', '2025-01-01 00:05:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_risk_step_up" ("step_up_id", "step_up_no", "request_id", "decision_id", "apply_id", "customer_id", "risk_disposition_code", "verification_type", "verification_order_id", "attempt_limit", "attempt_count", "step_up_status", "required_flag", "earliest_disburse_time", "expire_time", "completed_time", "result_json", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009506, 'TEST_CREDIT_RISK_STEP_UP_7', 'TEST_CREDIT_RISK_STEP_UP_7', 910000000000000006, 910000000000000006, 910000000000000006, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:06:00', '2026-01-07 00:00:00', '2025-01-01 00:06:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_risk_step_up" ("step_up_id", "step_up_no", "request_id", "decision_id", "apply_id", "customer_id", "risk_disposition_code", "verification_type", "verification_order_id", "attempt_limit", "attempt_count", "step_up_status", "required_flag", "earliest_disburse_time", "expire_time", "completed_time", "result_json", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009507, 'TEST_CREDIT_RISK_STEP_UP_8', 'TEST_CREDIT_RISK_STEP_UP_8', 910000000000000007, 910000000000000007, 910000000000000007, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:07:00', '2026-01-08 00:00:00', '2025-01-01 00:07:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_risk_step_up" ("step_up_id", "step_up_no", "request_id", "decision_id", "apply_id", "customer_id", "risk_disposition_code", "verification_type", "verification_order_id", "attempt_limit", "attempt_count", "step_up_status", "required_flag", "earliest_disburse_time", "expire_time", "completed_time", "result_json", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009508, 'TEST_CREDIT_RISK_STEP_UP_9', 'TEST_CREDIT_RISK_STEP_UP_9', 910000000000000008, 910000000000000008, 910000000000000008, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:08:00', '2026-01-09 00:00:00', '2025-01-01 00:08:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');
INSERT INTO "credit_risk_step_up" ("step_up_id", "step_up_no", "request_id", "decision_id", "apply_id", "customer_id", "risk_disposition_code", "verification_type", "verification_order_id", "attempt_limit", "attempt_count", "step_up_status", "required_flag", "earliest_disburse_time", "expire_time", "completed_time", "result_json", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark", "del_flag") VALUES (910000000000009509, 'TEST_CREDIT_RISK_STEP_UP_10', 'TEST_CREDIT_RISK_STEP_UP_10', 910000000000000009, 910000000000000009, 910000000000000009, 'STEP_UP', 'OCR', NULL, 1, 0, 'PENDING', 'Y', '2025-01-01 00:09:00', '2026-01-10 00:00:00', '2025-01-01 00:09:00', NULL, NULL, NULL, '2025-01-01 00:00:00', NULL, NULL, NULL, '0');

COMMIT;

-- 版本化催收分案策略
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

-- 新增表测试数据（每表 10 条）
INSERT INTO "credit_collection_assign_strategy" ("strategy_id", "strategy_code", "strategy_name", "version_no") VALUES (924000000000001001, 'TEST_COLLECTION_STRATEGY_01', '测试分案策略01', 'V1');
INSERT INTO "credit_collection_assign_strategy" ("strategy_id", "strategy_code", "strategy_name", "version_no") VALUES (924000000000001002, 'TEST_COLLECTION_STRATEGY_02', '测试分案策略02', 'V1');
INSERT INTO "credit_collection_assign_strategy" ("strategy_id", "strategy_code", "strategy_name", "version_no") VALUES (924000000000001003, 'TEST_COLLECTION_STRATEGY_03', '测试分案策略03', 'V1');
INSERT INTO "credit_collection_assign_strategy" ("strategy_id", "strategy_code", "strategy_name", "version_no") VALUES (924000000000001004, 'TEST_COLLECTION_STRATEGY_04', '测试分案策略04', 'V1');
INSERT INTO "credit_collection_assign_strategy" ("strategy_id", "strategy_code", "strategy_name", "version_no") VALUES (924000000000001005, 'TEST_COLLECTION_STRATEGY_05', '测试分案策略05', 'V1');
INSERT INTO "credit_collection_assign_strategy" ("strategy_id", "strategy_code", "strategy_name", "version_no") VALUES (924000000000001006, 'TEST_COLLECTION_STRATEGY_06', '测试分案策略06', 'V1');
INSERT INTO "credit_collection_assign_strategy" ("strategy_id", "strategy_code", "strategy_name", "version_no") VALUES (924000000000001007, 'TEST_COLLECTION_STRATEGY_07', '测试分案策略07', 'V1');
INSERT INTO "credit_collection_assign_strategy" ("strategy_id", "strategy_code", "strategy_name", "version_no") VALUES (924000000000001008, 'TEST_COLLECTION_STRATEGY_08', '测试分案策略08', 'V1');
INSERT INTO "credit_collection_assign_strategy" ("strategy_id", "strategy_code", "strategy_name", "version_no") VALUES (924000000000001009, 'TEST_COLLECTION_STRATEGY_09', '测试分案策略09', 'V1');
INSERT INTO "credit_collection_assign_strategy" ("strategy_id", "strategy_code", "strategy_name", "version_no") VALUES (924000000000001010, 'TEST_COLLECTION_STRATEGY_10', '测试分案策略10', 'V1');
INSERT INTO "credit_collection_contact_task" ("task_id", "task_no", "request_no", "customer_id", "channel", "recipient_hash", "scheduled_time") VALUES (925000000000001001, 'TEST_CONTACT_TASK_01', 'TEST_CONTACT_REQ_01', 925000000000001001, 'SMS', 'HASH_01', TIMESTAMP '2025-01-01 00:00:00');
INSERT INTO "credit_collection_contact_task" ("task_id", "task_no", "request_no", "customer_id", "channel", "recipient_hash", "scheduled_time") VALUES (925000000000001002, 'TEST_CONTACT_TASK_02', 'TEST_CONTACT_REQ_02', 925000000000001002, 'SMS', 'HASH_02', TIMESTAMP '2025-01-01 00:00:00');
INSERT INTO "credit_collection_contact_task" ("task_id", "task_no", "request_no", "customer_id", "channel", "recipient_hash", "scheduled_time") VALUES (925000000000001003, 'TEST_CONTACT_TASK_03', 'TEST_CONTACT_REQ_03', 925000000000001003, 'SMS', 'HASH_03', TIMESTAMP '2025-01-01 00:00:00');
INSERT INTO "credit_collection_contact_task" ("task_id", "task_no", "request_no", "customer_id", "channel", "recipient_hash", "scheduled_time") VALUES (925000000000001004, 'TEST_CONTACT_TASK_04', 'TEST_CONTACT_REQ_04', 925000000000001004, 'SMS', 'HASH_04', TIMESTAMP '2025-01-01 00:00:00');
INSERT INTO "credit_collection_contact_task" ("task_id", "task_no", "request_no", "customer_id", "channel", "recipient_hash", "scheduled_time") VALUES (925000000000001005, 'TEST_CONTACT_TASK_05', 'TEST_CONTACT_REQ_05', 925000000000001005, 'SMS', 'HASH_05', TIMESTAMP '2025-01-01 00:00:00');
INSERT INTO "credit_collection_contact_task" ("task_id", "task_no", "request_no", "customer_id", "channel", "recipient_hash", "scheduled_time") VALUES (925000000000001006, 'TEST_CONTACT_TASK_06', 'TEST_CONTACT_REQ_06', 925000000000001006, 'SMS', 'HASH_06', TIMESTAMP '2025-01-01 00:00:00');
INSERT INTO "credit_collection_contact_task" ("task_id", "task_no", "request_no", "customer_id", "channel", "recipient_hash", "scheduled_time") VALUES (925000000000001007, 'TEST_CONTACT_TASK_07', 'TEST_CONTACT_REQ_07', 925000000000001007, 'SMS', 'HASH_07', TIMESTAMP '2025-01-01 00:00:00');
INSERT INTO "credit_collection_contact_task" ("task_id", "task_no", "request_no", "customer_id", "channel", "recipient_hash", "scheduled_time") VALUES (925000000000001008, 'TEST_CONTACT_TASK_08', 'TEST_CONTACT_REQ_08', 925000000000001008, 'SMS', 'HASH_08', TIMESTAMP '2025-01-01 00:00:00');
INSERT INTO "credit_collection_contact_task" ("task_id", "task_no", "request_no", "customer_id", "channel", "recipient_hash", "scheduled_time") VALUES (925000000000001009, 'TEST_CONTACT_TASK_09', 'TEST_CONTACT_REQ_09', 925000000000001009, 'SMS', 'HASH_09', TIMESTAMP '2025-01-01 00:00:00');
INSERT INTO "credit_collection_contact_task" ("task_id", "task_no", "request_no", "customer_id", "channel", "recipient_hash", "scheduled_time") VALUES (925000000000001010, 'TEST_CONTACT_TASK_10', 'TEST_CONTACT_REQ_10', 925000000000001010, 'SMS', 'HASH_10', TIMESTAMP '2025-01-01 00:00:00');
INSERT INTO "credit_collection_contact_consent" ("consent_id", "customer_id", "channel", "consent_status") VALUES (926000000000001001, 926000000000001001, 'SMS', 'ACTIVE');
INSERT INTO "credit_collection_contact_consent" ("consent_id", "customer_id", "channel", "consent_status") VALUES (926000000000001002, 926000000000001002, 'SMS', 'ACTIVE');
INSERT INTO "credit_collection_contact_consent" ("consent_id", "customer_id", "channel", "consent_status") VALUES (926000000000001003, 926000000000001003, 'SMS', 'ACTIVE');
INSERT INTO "credit_collection_contact_consent" ("consent_id", "customer_id", "channel", "consent_status") VALUES (926000000000001004, 926000000000001004, 'SMS', 'ACTIVE');
INSERT INTO "credit_collection_contact_consent" ("consent_id", "customer_id", "channel", "consent_status") VALUES (926000000000001005, 926000000000001005, 'SMS', 'ACTIVE');
INSERT INTO "credit_collection_contact_consent" ("consent_id", "customer_id", "channel", "consent_status") VALUES (926000000000001006, 926000000000001006, 'SMS', 'ACTIVE');
INSERT INTO "credit_collection_contact_consent" ("consent_id", "customer_id", "channel", "consent_status") VALUES (926000000000001007, 926000000000001007, 'SMS', 'ACTIVE');
INSERT INTO "credit_collection_contact_consent" ("consent_id", "customer_id", "channel", "consent_status") VALUES (926000000000001008, 926000000000001008, 'SMS', 'ACTIVE');
INSERT INTO "credit_collection_contact_consent" ("consent_id", "customer_id", "channel", "consent_status") VALUES (926000000000001009, 926000000000001009, 'SMS', 'ACTIVE');
INSERT INTO "credit_collection_contact_consent" ("consent_id", "customer_id", "channel", "consent_status") VALUES (926000000000001010, 926000000000001010, 'SMS', 'ACTIVE');
