-- ============================================================
-- FolyPay-Plus full rebuild | dialect: postgres 13.6 / 14.2
-- Physical database: polypay_plus_system
-- Logical module(s): ry-cloud / ry-job / ry-ai / ry-workflow / all feature system seeds
-- DESTRUCTIVE / 破坏性初始化：会删除本脚本管理的全部对象及数据，然后从零重建。
-- 仅用于从零初始化；不可作为保留存量数据的升级脚本。执行前必须备份并连接正确目标库。
-- This rebuild script is intentionally destructive. It does not preserve existing data.
-- Compatible with PostgreSQL 13.6 and 14.2. 建议使用 psql -v ON_ERROR_STOP=1 执行。
-- ============================================================

-- 1. Reset managed objects
BEGIN;
DROP TABLE IF EXISTS "undo_log" CASCADE;
DROP TABLE IF EXISTS "test_tree" CASCADE;
DROP TABLE IF EXISTS "test_leave" CASCADE;
DROP TABLE IF EXISTS "test_demo" CASCADE;
DROP TABLE IF EXISTS "sys_user_role" CASCADE;
DROP TABLE IF EXISTS "sys_user_post" CASCADE;
DROP TABLE IF EXISTS "sys_user" CASCADE;
DROP TABLE IF EXISTS "sys_social" CASCADE;
DROP TABLE IF EXISTS "sys_role_menu" CASCADE;
DROP TABLE IF EXISTS "sys_role_dept" CASCADE;
DROP TABLE IF EXISTS "sys_role" CASCADE;
DROP TABLE IF EXISTS "sys_post" CASCADE;
DROP TABLE IF EXISTS "sys_oss_config" CASCADE;
DROP TABLE IF EXISTS "sys_oss" CASCADE;
DROP TABLE IF EXISTS "sys_oper_log" CASCADE;
DROP TABLE IF EXISTS "sys_notice" CASCADE;
DROP TABLE IF EXISTS "sys_message" CASCADE;
DROP TABLE IF EXISTS "sys_menu" CASCADE;
DROP TABLE IF EXISTS "sys_login_info" CASCADE;
DROP TABLE IF EXISTS "sys_dict_type" CASCADE;
DROP TABLE IF EXISTS "sys_dict_data" CASCADE;
DROP TABLE IF EXISTS "sys_dept" CASCADE;
DROP TABLE IF EXISTS "sys_config" CASCADE;
DROP TABLE IF EXISTS "sys_client" CASCADE;
DROP TABLE IF EXISTS "sj_workflow_task_batch" CASCADE;
DROP TABLE IF EXISTS "sj_workflow_node" CASCADE;
DROP TABLE IF EXISTS "sj_workflow" CASCADE;
DROP TABLE IF EXISTS "sj_system_user_permission" CASCADE;
DROP TABLE IF EXISTS "sj_system_user" CASCADE;
DROP TABLE IF EXISTS "sj_server_node" CASCADE;
DROP TABLE IF EXISTS "sj_retry_task_log_message" CASCADE;
DROP TABLE IF EXISTS "sj_retry_task" CASCADE;
DROP TABLE IF EXISTS "sj_retry_summary" CASCADE;
DROP TABLE IF EXISTS "sj_retry_scene_config" CASCADE;
DROP TABLE IF EXISTS "sj_retry_dead_letter" CASCADE;
DROP TABLE IF EXISTS "sj_retry" CASCADE;
DROP TABLE IF EXISTS "sj_notify_recipient" CASCADE;
DROP TABLE IF EXISTS "sj_notify_config" CASCADE;
DROP TABLE IF EXISTS "sj_namespace" CASCADE;
DROP TABLE IF EXISTS "sj_job_task_batch" CASCADE;
DROP TABLE IF EXISTS "sj_job_task" CASCADE;
DROP TABLE IF EXISTS "sj_job_summary" CASCADE;
DROP TABLE IF EXISTS "sj_job_log_message" CASCADE;
DROP TABLE IF EXISTS "sj_job_executor" CASCADE;
DROP TABLE IF EXISTS "sj_job" CASCADE;
DROP TABLE IF EXISTS "sj_group_config" CASCADE;
DROP TABLE IF EXISTS "sj_distributed_lock" CASCADE;
DROP TABLE IF EXISTS "sai_user_agent" CASCADE;
DROP TABLE IF EXISTS "sai_user" CASCADE;
DROP TABLE IF EXISTS "sai_store_instance" CASCADE;
DROP TABLE IF EXISTS "sai_skill_file" CASCADE;
DROP TABLE IF EXISTS "sai_skill" CASCADE;
DROP TABLE IF EXISTS "sai_resource" CASCADE;
DROP TABLE IF EXISTS "sai_rag_document_image" CASCADE;
DROP TABLE IF EXISTS "sai_rag_document" CASCADE;
DROP TABLE IF EXISTS "sai_rag_chunk" CASCADE;
DROP TABLE IF EXISTS "sai_rag" CASCADE;
DROP TABLE IF EXISTS "sai_openapi_user" CASCADE;
DROP TABLE IF EXISTS "sai_model_usage_stat" CASCADE;
DROP TABLE IF EXISTS "sai_model_provider" CASCADE;
DROP TABLE IF EXISTS "sai_model_config" CASCADE;
DROP TABLE IF EXISTS "sai_mcp_server" CASCADE;
DROP TABLE IF EXISTS "sai_client_node" CASCADE;
DROP TABLE IF EXISTS "sai_app" CASCADE;
DROP TABLE IF EXISTS "sai_agent_usage_stat" CASCADE;
DROP TABLE IF EXISTS "sai_agent_skill" CASCADE;
DROP TABLE IF EXISTS "sai_agent_mcp_server" CASCADE;
DROP TABLE IF EXISTS "sai_agent_conversation_record" CASCADE;
DROP TABLE IF EXISTS "sai_agent_conversation" CASCADE;
DROP TABLE IF EXISTS "sai_agent" CASCADE;
DROP TABLE IF EXISTS "gen_table_column" CASCADE;
DROP TABLE IF EXISTS "gen_table" CASCADE;
DROP TABLE IF EXISTS "flow_user" CASCADE;
DROP TABLE IF EXISTS "flow_task" CASCADE;
DROP TABLE IF EXISTS "flow_spel" CASCADE;
DROP TABLE IF EXISTS "flow_skip" CASCADE;
DROP TABLE IF EXISTS "flow_node" CASCADE;
DROP TABLE IF EXISTS "flow_instance_biz_ext" CASCADE;
DROP TABLE IF EXISTS "flow_instance" CASCADE;
DROP TABLE IF EXISTS "flow_his_task" CASCADE;
DROP TABLE IF EXISTS "flow_event_wait" CASCADE;
DROP TABLE IF EXISTS "flow_definition" CASCADE;
DROP TABLE IF EXISTS "flow_category" CASCADE;
COMMIT;


-- 2. Final tables and indexes
BEGIN;
CREATE TABLE "flow_category" (
  "category_id" bigint NOT NULL,
  "parent_id" bigint DEFAULT 0,
  "ancestors" varchar(500) DEFAULT '',
  "category_name" varchar(30) NOT NULL,
  "order_num" integer DEFAULT 0,
  "del_flag" char(1) DEFAULT '0',
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp,
  "update_by" bigint,
  "update_time" timestamp,
  PRIMARY KEY ("category_id")
);
COMMENT ON TABLE "flow_category" IS '流程分类';
COMMENT ON COLUMN "flow_category"."category_id" IS '流程分类ID';
COMMENT ON COLUMN "flow_category"."parent_id" IS '父流程分类id';
COMMENT ON COLUMN "flow_category"."ancestors" IS '祖级列表';
COMMENT ON COLUMN "flow_category"."category_name" IS '流程分类名称';
COMMENT ON COLUMN "flow_category"."order_num" IS '显示顺序';
COMMENT ON COLUMN "flow_category"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "flow_category"."create_dept" IS '创建部门';
COMMENT ON COLUMN "flow_category"."create_by" IS '创建者';
COMMENT ON COLUMN "flow_category"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_category"."update_by" IS '更新者';
COMMENT ON COLUMN "flow_category"."update_time" IS '更新时间';
CREATE TABLE "flow_definition" (
  "id" bigint NOT NULL,
  "flow_code" varchar(40) NOT NULL,
  "flow_name" varchar(100) NOT NULL,
  "model_value" varchar(40) NOT NULL DEFAULT 'CLASSICS',
  "category" varchar(100) DEFAULT NULL,
  "version" varchar(20) NOT NULL,
  "is_publish" smallint NOT NULL DEFAULT 0,
  "form_custom" char(1) DEFAULT 'N',
  "form_path" varchar(100) DEFAULT NULL,
  "activity_status" smallint NOT NULL DEFAULT 1,
  "listener_type" varchar(100) DEFAULT NULL,
  "listener_path" varchar(400) DEFAULT NULL,
  "ext" varchar(500) DEFAULT NULL,
  "def_config" text,
  "create_time" timestamp DEFAULT NULL,
  "create_by" varchar(64) DEFAULT '',
  "update_time" timestamp DEFAULT NULL,
  "update_by" varchar(64) DEFAULT '',
  "del_flag" char(1) DEFAULT '0',
  "tenant_id" varchar(40) DEFAULT NULL,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "flow_definition" IS '流程定义表';
COMMENT ON COLUMN "flow_definition"."id" IS '主键id';
COMMENT ON COLUMN "flow_definition"."flow_code" IS '流程编码';
COMMENT ON COLUMN "flow_definition"."flow_name" IS '流程名称';
COMMENT ON COLUMN "flow_definition"."model_value" IS '设计器模型（CLASSICS经典模型 MIMIC仿钉钉模型）';
COMMENT ON COLUMN "flow_definition"."category" IS '流程类别';
COMMENT ON COLUMN "flow_definition"."version" IS '流程版本';
COMMENT ON COLUMN "flow_definition"."is_publish" IS '是否发布（0未发布 1已发布 9失效）';
COMMENT ON COLUMN "flow_definition"."form_custom" IS '审批表单是否自定义（Y是 N否）';
COMMENT ON COLUMN "flow_definition"."form_path" IS '审批表单路径';
COMMENT ON COLUMN "flow_definition"."activity_status" IS '流程激活状态（0挂起 1激活）';
COMMENT ON COLUMN "flow_definition"."listener_type" IS '监听器类型';
COMMENT ON COLUMN "flow_definition"."listener_path" IS '监听器路径';
COMMENT ON COLUMN "flow_definition"."ext" IS '业务详情 存业务表对象json字符串';
COMMENT ON COLUMN "flow_definition"."def_config" IS '流程定义配置（自动审批等引擎配置与自定义扩展属性json）';
COMMENT ON COLUMN "flow_definition"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_definition"."create_by" IS '创建人';
COMMENT ON COLUMN "flow_definition"."update_time" IS '更新时间';
COMMENT ON COLUMN "flow_definition"."update_by" IS '更新人';
COMMENT ON COLUMN "flow_definition"."del_flag" IS '删除标志';
COMMENT ON COLUMN "flow_definition"."tenant_id" IS '租户id';
CREATE TABLE "flow_event_wait" (
  "id" bigint NOT NULL,
  "tenant_id" varchar(40) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "definition_id" bigint DEFAULT NULL,
  "instance_id" bigint DEFAULT NULL,
  "node_code" varchar(100) DEFAULT NULL,
  "event_type" varchar(40) NOT NULL,
  "event_name" varchar(100) DEFAULT NULL,
  "attached_task_id" bigint DEFAULT NULL,
  "trigger_type" varchar(40) DEFAULT NULL,
  "trigger_interval" varchar(100) DEFAULT NULL,
  "next_trigger_at" timestamp DEFAULT NULL,
  "timezone" varchar(40) DEFAULT NULL,
  "repeat_count" integer DEFAULT NULL,
  "max_repeat_count" integer DEFAULT NULL,
  "status" varchar(20) NOT NULL,
  "retry_count" integer DEFAULT NULL,
  "max_retry_count" integer DEFAULT NULL,
  "retry_at" timestamp DEFAULT NULL,
  "lock_owner" varchar(64) DEFAULT NULL,
  "lock_until" timestamp DEFAULT NULL,
  "version" integer DEFAULT NULL,
  "payload" text,
  "last_error" varchar(500) DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "flow_event_wait" IS '事件等待表';
COMMENT ON COLUMN "flow_event_wait"."id" IS '主键id';
COMMENT ON COLUMN "flow_event_wait"."tenant_id" IS '租户id';
COMMENT ON COLUMN "flow_event_wait"."del_flag" IS '删除标志';
COMMENT ON COLUMN "flow_event_wait"."definition_id" IS '流程定义id（定时启动事件必须有）';
COMMENT ON COLUMN "flow_event_wait"."instance_id" IS '流程实例id（实例等待事件必须有）';
COMMENT ON COLUMN "flow_event_wait"."node_code" IS '事件节点编码（定位沿用 definition_id + node_code）';
COMMENT ON COLUMN "flow_event_wait"."event_type" IS '事件类型（MESSAGE_START TIMER_START TIMER_CATCH MESSAGE_CATCH MESSAGE_THROW TIMER_BOUNDARY MESSAGE_BOUNDARY ERROR_CATCH ERROR_BOUNDARY TERMINATE_END MESSAGE_END）';
COMMENT ON COLUMN "flow_event_wait"."event_name" IS '事件名称（消息事件使用）';
COMMENT ON COLUMN "flow_event_wait"."attached_task_id" IS '边界事件关联的待办任务id';
COMMENT ON COLUMN "flow_event_wait"."trigger_type" IS '触发策略类型（AFTER FIXED POINT_IN_TIME）';
COMMENT ON COLUMN "flow_event_wait"."trigger_interval" IS '触发策略原始配置';
COMMENT ON COLUMN "flow_event_wait"."next_trigger_at" IS '下次触发时间';
COMMENT ON COLUMN "flow_event_wait"."timezone" IS '定时触发使用的时区';
COMMENT ON COLUMN "flow_event_wait"."repeat_count" IS '已触发次数';
COMMENT ON COLUMN "flow_event_wait"."max_repeat_count" IS '最大触发次数';
COMMENT ON COLUMN "flow_event_wait"."status" IS '等待状态（WAITING RUNNING CANCELLED RETRY DEAD）';
COMMENT ON COLUMN "flow_event_wait"."retry_count" IS '已重试次数';
COMMENT ON COLUMN "flow_event_wait"."max_retry_count" IS '最大重试次数';
COMMENT ON COLUMN "flow_event_wait"."retry_at" IS '下次重试时间';
COMMENT ON COLUMN "flow_event_wait"."lock_owner" IS '抢占持有者标识';
COMMENT ON COLUMN "flow_event_wait"."lock_until" IS '抢占租约到期时间';
COMMENT ON COLUMN "flow_event_wait"."version" IS '乐观锁版本号';
COMMENT ON COLUMN "flow_event_wait"."payload" IS '消息事件接收的业务载荷';
COMMENT ON COLUMN "flow_event_wait"."last_error" IS '最近一次失败原因摘要';
COMMENT ON COLUMN "flow_event_wait"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_event_wait"."update_time" IS '更新时间';
CREATE INDEX "event_wait_instance_task" ON "flow_event_wait" ("instance_id", "attached_task_id");
CREATE INDEX "event_wait_def_node_status" ON "flow_event_wait" ("definition_id", "node_code", "status");
CREATE INDEX "event_wait_name_instance_status" ON "flow_event_wait" ("event_name", "instance_id", "status");
CREATE INDEX "event_wait_status_next" ON "flow_event_wait" ("status", "next_trigger_at", "id");
CREATE INDEX "event_wait_status_retry" ON "flow_event_wait" ("status", "retry_at", "id");
CREATE INDEX "event_wait_tenant_status_next" ON "flow_event_wait" ("tenant_id", "status", "next_trigger_at", "id");
CREATE INDEX "event_wait_tenant_status_retry" ON "flow_event_wait" ("tenant_id", "status", "retry_at", "id");
CREATE TABLE "flow_his_task" (
  "id" bigint NOT NULL,
  "definition_id" bigint NOT NULL,
  "instance_id" bigint NOT NULL,
  "task_id" bigint NOT NULL,
  "node_code" varchar(100) DEFAULT NULL,
  "node_name" varchar(100) DEFAULT NULL,
  "node_type" smallint DEFAULT NULL,
  "target_node_code" varchar(200) DEFAULT NULL,
  "target_node_name" varchar(200) DEFAULT NULL,
  "approver" varchar(40) DEFAULT NULL,
  "cooperate_type" varchar(20) NOT NULL DEFAULT 'none',
  "collaborator" varchar(500) DEFAULT NULL,
  "skip_type" varchar(10) NOT NULL,
  "flow_status" varchar(20) NOT NULL,
  "form_custom" char(1) DEFAULT 'N',
  "form_path" varchar(100) DEFAULT NULL,
  "message" varchar(500) DEFAULT NULL,
  "variable" text DEFAULT NULL,
  "ext" text DEFAULT NULL,
  "node_config" text DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "tenant_id" varchar(40) DEFAULT NULL,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "flow_his_task" IS '历史任务记录表';
COMMENT ON COLUMN "flow_his_task"."id" IS '主键id';
COMMENT ON COLUMN "flow_his_task"."definition_id" IS '对应flow_definition表的id';
COMMENT ON COLUMN "flow_his_task"."instance_id" IS '对应flow_instance表的id';
COMMENT ON COLUMN "flow_his_task"."task_id" IS '对应flow_task表的id';
COMMENT ON COLUMN "flow_his_task"."node_code" IS '开始节点编码';
COMMENT ON COLUMN "flow_his_task"."node_name" IS '开始节点名称';
COMMENT ON COLUMN "flow_his_task"."node_type" IS '开始节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）';
COMMENT ON COLUMN "flow_his_task"."target_node_code" IS '目标节点编码';
COMMENT ON COLUMN "flow_his_task"."target_node_name" IS '结束节点名称';
COMMENT ON COLUMN "flow_his_task"."approver" IS '审批人';
COMMENT ON COLUMN "flow_his_task"."cooperate_type" IS '协作方式（none无 transfer转办 delegate委派 add_signer加签 remove_signer减签；行为维度，抄送/会签/票签不落此列，结果见 flow_status）';
COMMENT ON COLUMN "flow_his_task"."collaborator" IS '协作人';
COMMENT ON COLUMN "flow_his_task"."skip_type" IS '流转类型（PASS通过 REJECT退回 NONE无动作）';
COMMENT ON COLUMN "flow_his_task"."flow_status" IS '任务状态（pending待审批 pass通过 auto_pass自动审批 back退回 invalid失效 take_back拿回 copy抄送；任务结果，勿套用实例状态编码，唯一例外是撤回归档写 cancel）';
COMMENT ON COLUMN "flow_his_task"."form_custom" IS '审批表单是否自定义（Y是 N否）';
COMMENT ON COLUMN "flow_his_task"."form_path" IS '审批表单路径';
COMMENT ON COLUMN "flow_his_task"."message" IS '审批意见';
COMMENT ON COLUMN "flow_his_task"."variable" IS '任务变量';
COMMENT ON COLUMN "flow_his_task"."ext" IS '业务详情 存业务表对象json字符串';
COMMENT ON COLUMN "flow_his_task"."node_config" IS '节点配置（服务任务等引擎配置与自定义扩展属性json）';
COMMENT ON COLUMN "flow_his_task"."create_time" IS '任务开始时间';
COMMENT ON COLUMN "flow_his_task"."update_time" IS '审批完成时间';
COMMENT ON COLUMN "flow_his_task"."del_flag" IS '删除标志';
COMMENT ON COLUMN "flow_his_task"."tenant_id" IS '租户id';
CREATE TABLE "flow_instance" (
  "id" bigint NOT NULL,
  "definition_id" bigint NOT NULL,
  "business_id" varchar(40) NOT NULL,
  "node_type" smallint NOT NULL,
  "node_code" varchar(100) NOT NULL,
  "node_name" varchar(100) DEFAULT NULL,
  "variable" text,
  "flow_status" varchar(20) NOT NULL,
  "activity_status" smallint NOT NULL DEFAULT 1,
  "def_json" text,
  "create_time" timestamp DEFAULT NULL,
  "create_by" varchar(64) DEFAULT '',
  "update_time" timestamp DEFAULT NULL,
  "update_by" varchar(64) DEFAULT '',
  "ext" varchar(500) DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "tenant_id" varchar(40) DEFAULT NULL,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "flow_instance" IS '流程实例表';
COMMENT ON COLUMN "flow_instance"."id" IS '主键id';
COMMENT ON COLUMN "flow_instance"."definition_id" IS '对应flow_definition表的id';
COMMENT ON COLUMN "flow_instance"."business_id" IS '业务id';
COMMENT ON COLUMN "flow_instance"."node_type" IS '节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）';
COMMENT ON COLUMN "flow_instance"."node_code" IS '流程节点编码';
COMMENT ON COLUMN "flow_instance"."node_name" IS '流程节点名称';
COMMENT ON COLUMN "flow_instance"."variable" IS '任务变量';
COMMENT ON COLUMN "flow_instance"."flow_status" IS '实例状态（draft待提交 waiting审批中 termination终止 invalid作废 cancel撤销 finish已完成 back已退回 restart重启）';
COMMENT ON COLUMN "flow_instance"."activity_status" IS '流程激活状态（0挂起 1激活）';
COMMENT ON COLUMN "flow_instance"."def_json" IS '流程定义json';
COMMENT ON COLUMN "flow_instance"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_instance"."create_by" IS '创建人';
COMMENT ON COLUMN "flow_instance"."update_time" IS '更新时间';
COMMENT ON COLUMN "flow_instance"."update_by" IS '更新人';
COMMENT ON COLUMN "flow_instance"."ext" IS '扩展字段，预留给业务系统使用';
COMMENT ON COLUMN "flow_instance"."del_flag" IS '删除标志';
COMMENT ON COLUMN "flow_instance"."tenant_id" IS '租户id';
CREATE TABLE "flow_instance_biz_ext" (
  "id" bigint NOT NULL,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp,
  "update_by" bigint,
  "update_time" timestamp,
  "business_code" varchar(255),
  "business_title" varchar(1000),
  "del_flag" char(1) DEFAULT '0',
  "instance_id" bigint,
  "business_id" varchar(255),
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "flow_instance_biz_ext" IS '流程实例业务扩展表';
COMMENT ON COLUMN "flow_instance_biz_ext"."id" IS '主键id';
COMMENT ON COLUMN "flow_instance_biz_ext"."create_dept" IS '创建部门';
COMMENT ON COLUMN "flow_instance_biz_ext"."create_by" IS '创建者';
COMMENT ON COLUMN "flow_instance_biz_ext"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_instance_biz_ext"."update_by" IS '更新者';
COMMENT ON COLUMN "flow_instance_biz_ext"."update_time" IS '更新时间';
COMMENT ON COLUMN "flow_instance_biz_ext"."business_code" IS '业务编码';
COMMENT ON COLUMN "flow_instance_biz_ext"."business_title" IS '业务标题';
COMMENT ON COLUMN "flow_instance_biz_ext"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "flow_instance_biz_ext"."instance_id" IS '流程实例Id';
COMMENT ON COLUMN "flow_instance_biz_ext"."business_id" IS '业务Id';
CREATE TABLE "flow_node" (
  "id" bigint NOT NULL,
  "node_type" smallint NOT NULL,
  "definition_id" bigint NOT NULL,
  "node_code" varchar(100) NOT NULL,
  "node_name" varchar(100) DEFAULT NULL,
  "permission_flag" varchar(200) DEFAULT NULL,
  "node_ratio" varchar(200) DEFAULT NULL,
  "coordinate" varchar(100) DEFAULT NULL,
  "any_node_skip" varchar(100) DEFAULT NULL,
  "listener_type" varchar(100) DEFAULT NULL,
  "listener_path" varchar(400) DEFAULT NULL,
  "form_custom" char(1) DEFAULT 'N',
  "form_path" varchar(100) DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "create_by" varchar(64) DEFAULT '',
  "update_time" timestamp DEFAULT NULL,
  "update_by" varchar(64) DEFAULT '',
  "ext" text,
  "node_config" text,
  "event_type" varchar(40) DEFAULT NULL,
  "event_name" varchar(100) DEFAULT NULL,
  "attached_to_node_code" varchar(100) DEFAULT NULL,
  "interrupting" smallint DEFAULT NULL,
  "del_flag" char(1) DEFAULT '0',
  "tenant_id" varchar(40) DEFAULT NULL,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "flow_node" IS '流程节点表';
COMMENT ON COLUMN "flow_node"."id" IS '主键id';
COMMENT ON COLUMN "flow_node"."node_type" IS '节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）';
COMMENT ON COLUMN "flow_node"."definition_id" IS '流程定义id';
COMMENT ON COLUMN "flow_node"."node_code" IS '流程节点编码';
COMMENT ON COLUMN "flow_node"."node_name" IS '流程节点名称';
COMMENT ON COLUMN "flow_node"."permission_flag" IS '权限标识（权限类型:权限标识，可以多个，用@@隔开)';
COMMENT ON COLUMN "flow_node"."node_ratio" IS '流程签署比例值';
COMMENT ON COLUMN "flow_node"."coordinate" IS '坐标';
COMMENT ON COLUMN "flow_node"."any_node_skip" IS '任意结点跳转';
COMMENT ON COLUMN "flow_node"."listener_type" IS '监听器类型';
COMMENT ON COLUMN "flow_node"."listener_path" IS '监听器路径';
COMMENT ON COLUMN "flow_node"."form_custom" IS '审批表单是否自定义（Y是 N否）';
COMMENT ON COLUMN "flow_node"."form_path" IS '审批表单路径';
COMMENT ON COLUMN "flow_node"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_node"."create_by" IS '创建人';
COMMENT ON COLUMN "flow_node"."update_time" IS '更新时间';
COMMENT ON COLUMN "flow_node"."update_by" IS '更新人';
COMMENT ON COLUMN "flow_node"."ext" IS '节点扩展属性';
COMMENT ON COLUMN "flow_node"."node_config" IS '节点配置（服务任务、事件等引擎节点配置json）';
COMMENT ON COLUMN "flow_node"."event_type" IS '事件类型（MESSAGE_START TIMER_START TIMER_CATCH MESSAGE_CATCH MESSAGE_THROW TIMER_BOUNDARY MESSAGE_BOUNDARY ERROR_CATCH ERROR_BOUNDARY TERMINATE_END MESSAGE_END）';
COMMENT ON COLUMN "flow_node"."event_name" IS '事件名称（消息事件使用）';
COMMENT ON COLUMN "flow_node"."attached_to_node_code" IS '边界事件附着的任务节点编码';
COMMENT ON COLUMN "flow_node"."interrupting" IS '边界事件是否中断型';
COMMENT ON COLUMN "flow_node"."del_flag" IS '删除标志';
COMMENT ON COLUMN "flow_node"."tenant_id" IS '租户id';
CREATE TABLE "flow_skip" (
  "id" bigint NOT NULL,
  "definition_id" bigint NOT NULL,
  "now_node_code" varchar(100) NOT NULL,
  "now_node_type" smallint DEFAULT NULL,
  "next_node_code" varchar(100) NOT NULL,
  "next_node_type" smallint DEFAULT NULL,
  "skip_name" varchar(100) DEFAULT NULL,
  "skip_type" varchar(40) DEFAULT NULL,
  "skip_condition" varchar(200) DEFAULT NULL,
  "coordinate" varchar(100) DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "create_by" varchar(64) DEFAULT '',
  "update_time" timestamp DEFAULT NULL,
  "update_by" varchar(64) DEFAULT '',
  "del_flag" char(1) DEFAULT '0',
  "tenant_id" varchar(40) DEFAULT NULL,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "flow_skip" IS '节点跳转关联表';
COMMENT ON COLUMN "flow_skip"."id" IS '主键id';
COMMENT ON COLUMN "flow_skip"."definition_id" IS '流程定义id';
COMMENT ON COLUMN "flow_skip"."now_node_code" IS '当前流程节点的编码';
COMMENT ON COLUMN "flow_skip"."now_node_type" IS '当前节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）';
COMMENT ON COLUMN "flow_skip"."next_node_code" IS '下一个流程节点的编码';
COMMENT ON COLUMN "flow_skip"."next_node_type" IS '下一个节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）';
COMMENT ON COLUMN "flow_skip"."skip_name" IS '跳转名称';
COMMENT ON COLUMN "flow_skip"."skip_type" IS '跳转类型（PASS审批通过 REJECT退回）';
COMMENT ON COLUMN "flow_skip"."skip_condition" IS '跳转条件';
COMMENT ON COLUMN "flow_skip"."coordinate" IS '坐标';
COMMENT ON COLUMN "flow_skip"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_skip"."create_by" IS '创建人';
COMMENT ON COLUMN "flow_skip"."update_time" IS '更新时间';
COMMENT ON COLUMN "flow_skip"."update_by" IS '更新人';
COMMENT ON COLUMN "flow_skip"."del_flag" IS '删除标志';
COMMENT ON COLUMN "flow_skip"."tenant_id" IS '租户id';
CREATE TABLE "flow_spel" (
  "id" bigint NOT NULL,
  "component_name" varchar(255) DEFAULT NULL,
  "method_name" varchar(255) DEFAULT NULL,
  "method_params" varchar(255) DEFAULT NULL,
  "view_spel" varchar(255) DEFAULT NULL,
  "remark" varchar(255) DEFAULT NULL,
  "status" char(1) DEFAULT '0',
  "del_flag" char(1) DEFAULT '0',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "flow_spel" IS '流程spel表达式定义表';
COMMENT ON COLUMN "flow_spel"."id" IS '主键id';
COMMENT ON COLUMN "flow_spel"."component_name" IS '组件名称';
COMMENT ON COLUMN "flow_spel"."method_name" IS '方法名';
COMMENT ON COLUMN "flow_spel"."method_params" IS '参数';
COMMENT ON COLUMN "flow_spel"."view_spel" IS '预览spel表达式';
COMMENT ON COLUMN "flow_spel"."remark" IS '备注';
COMMENT ON COLUMN "flow_spel"."status" IS '状态（0正常 1停用）';
COMMENT ON COLUMN "flow_spel"."del_flag" IS '删除标志';
COMMENT ON COLUMN "flow_spel"."create_dept" IS '创建部门';
COMMENT ON COLUMN "flow_spel"."create_by" IS '创建者';
COMMENT ON COLUMN "flow_spel"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_spel"."update_by" IS '更新者';
COMMENT ON COLUMN "flow_spel"."update_time" IS '更新时间';
CREATE TABLE "flow_task" (
  "id" bigint NOT NULL,
  "definition_id" bigint NOT NULL,
  "instance_id" bigint NOT NULL,
  "node_code" varchar(100) NOT NULL,
  "node_name" varchar(100) DEFAULT NULL,
  "node_type" smallint NOT NULL,
  "flow_status" varchar(20) NOT NULL,
  "form_custom" char(1) DEFAULT 'N',
  "form_path" varchar(100) DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "create_by" varchar(64) DEFAULT '',
  "update_time" timestamp DEFAULT NULL,
  "update_by" varchar(64) DEFAULT '',
  "del_flag" char(1) DEFAULT '0',
  "tenant_id" varchar(40) DEFAULT NULL,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "flow_task" IS '待办任务表';
COMMENT ON COLUMN "flow_task"."id" IS '主键id';
COMMENT ON COLUMN "flow_task"."definition_id" IS '对应flow_definition表的id';
COMMENT ON COLUMN "flow_task"."instance_id" IS '对应flow_instance表的id';
COMMENT ON COLUMN "flow_task"."node_code" IS '节点编码';
COMMENT ON COLUMN "flow_task"."node_name" IS '节点名称';
COMMENT ON COLUMN "flow_task"."node_type" IS '节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）';
COMMENT ON COLUMN "flow_task"."flow_status" IS '任务状态（pending待审批 pass通过 auto_pass自动审批 back退回 invalid失效 take_back拿回 copy抄送；任务结果，勿套用实例状态编码）';
COMMENT ON COLUMN "flow_task"."form_custom" IS '审批表单是否自定义（Y是 N否）';
COMMENT ON COLUMN "flow_task"."form_path" IS '审批表单路径';
COMMENT ON COLUMN "flow_task"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_task"."create_by" IS '创建人';
COMMENT ON COLUMN "flow_task"."update_time" IS '更新时间';
COMMENT ON COLUMN "flow_task"."update_by" IS '更新人';
COMMENT ON COLUMN "flow_task"."del_flag" IS '删除标志';
COMMENT ON COLUMN "flow_task"."tenant_id" IS '租户id';
CREATE TABLE "flow_user" (
  "id" bigint NOT NULL,
  "type" char(1) NOT NULL,
  "processed_by" varchar(80) DEFAULT NULL,
  "associated" bigint NOT NULL,
  "create_time" timestamp DEFAULT NULL,
  "create_by" varchar(80) DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  "update_by" varchar(64) DEFAULT '',
  "del_flag" char(1) DEFAULT '0',
  "tenant_id" varchar(40) DEFAULT NULL,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "flow_user" IS '流程用户表';
COMMENT ON COLUMN "flow_user"."id" IS '主键id';
COMMENT ON COLUMN "flow_user"."type" IS '人员类型（1待办任务的审批人权限 2待办任务的转办人权限 3待办任务的委托人权限 4待办任务的抄送人）';
COMMENT ON COLUMN "flow_user"."processed_by" IS '权限人';
COMMENT ON COLUMN "flow_user"."associated" IS '关联id（待办任务id；抄送人记录为 flow_his_task.id）';
COMMENT ON COLUMN "flow_user"."create_time" IS '创建时间';
COMMENT ON COLUMN "flow_user"."create_by" IS '创建人';
COMMENT ON COLUMN "flow_user"."update_time" IS '更新时间';
COMMENT ON COLUMN "flow_user"."update_by" IS '创建人';
COMMENT ON COLUMN "flow_user"."del_flag" IS '删除标志';
COMMENT ON COLUMN "flow_user"."tenant_id" IS '租户id';
CREATE INDEX "user_associated" ON "flow_user" ("associated");
CREATE INDEX "user_processed_type" ON "flow_user" ("processed_by", "type");
CREATE TABLE "gen_table" (
  "table_id" bigint NOT NULL,
  "data_name" varchar(200) DEFAULT '',
  "table_name" varchar(200) DEFAULT '',
  "table_comment" varchar(500) DEFAULT '',
  "class_name" varchar(100) DEFAULT '',
  "tpl_category" varchar(200) DEFAULT 'crud',
  "frontend_type" varchar(30) DEFAULT 'vue',
  "package_name" varchar(100),
  "module_name" varchar(30),
  "business_name" varchar(30),
  "function_name" varchar(50),
  "function_author" varchar(50),
  "gen_type" char(1) DEFAULT '0',
  "gen_path" varchar(200) DEFAULT '/',
  "options" varchar(1000),
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  PRIMARY KEY ("table_id")
);
COMMENT ON TABLE "gen_table" IS '代码生成业务表';
COMMENT ON COLUMN "gen_table"."table_id" IS '编号';
COMMENT ON COLUMN "gen_table"."data_name" IS '数据源名称';
COMMENT ON COLUMN "gen_table"."table_name" IS '表名称';
COMMENT ON COLUMN "gen_table"."table_comment" IS '表描述';
COMMENT ON COLUMN "gen_table"."class_name" IS '实体类名称';
COMMENT ON COLUMN "gen_table"."tpl_category" IS '使用的模板（crud单表操作 tree树表操作）';
COMMENT ON COLUMN "gen_table"."frontend_type" IS '前端模板类型';
COMMENT ON COLUMN "gen_table"."package_name" IS '生成包路径';
COMMENT ON COLUMN "gen_table"."module_name" IS '生成模块名';
COMMENT ON COLUMN "gen_table"."business_name" IS '生成业务名';
COMMENT ON COLUMN "gen_table"."function_name" IS '生成功能名';
COMMENT ON COLUMN "gen_table"."function_author" IS '生成功能作者';
COMMENT ON COLUMN "gen_table"."gen_type" IS '生成代码方式（0zip压缩包 1自定义路径）';
COMMENT ON COLUMN "gen_table"."gen_path" IS '生成路径（不填默认项目路径）';
COMMENT ON COLUMN "gen_table"."options" IS '其它生成选项';
COMMENT ON COLUMN "gen_table"."create_dept" IS '创建部门';
COMMENT ON COLUMN "gen_table"."create_by" IS '创建者';
COMMENT ON COLUMN "gen_table"."create_time" IS '创建时间';
COMMENT ON COLUMN "gen_table"."update_by" IS '更新者';
COMMENT ON COLUMN "gen_table"."update_time" IS '更新时间';
COMMENT ON COLUMN "gen_table"."remark" IS '备注';
CREATE TABLE "gen_table_column" (
  "column_id" bigint NOT NULL,
  "table_id" bigint,
  "column_name" varchar(200),
  "column_comment" varchar(500),
  "column_type" varchar(100),
  "java_type" varchar(500),
  "java_field" varchar(200),
  "is_pk" char(1),
  "is_increment" char(1),
  "is_required" char(1),
  "is_insert" char(1),
  "is_edit" char(1),
  "is_list" char(1),
  "is_query" char(1),
  "query_type" varchar(200) DEFAULT 'EQ',
  "html_type" varchar(200),
  "dict_type" varchar(200) DEFAULT '',
  "sort" integer,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  PRIMARY KEY ("column_id")
);
COMMENT ON TABLE "gen_table_column" IS '代码生成业务表字段';
COMMENT ON COLUMN "gen_table_column"."column_id" IS '编号';
COMMENT ON COLUMN "gen_table_column"."table_id" IS '归属表编号';
COMMENT ON COLUMN "gen_table_column"."column_name" IS '列名称';
COMMENT ON COLUMN "gen_table_column"."column_comment" IS '列描述';
COMMENT ON COLUMN "gen_table_column"."column_type" IS '列类型';
COMMENT ON COLUMN "gen_table_column"."java_type" IS 'JAVA类型';
COMMENT ON COLUMN "gen_table_column"."java_field" IS 'JAVA字段名';
COMMENT ON COLUMN "gen_table_column"."is_pk" IS '是否主键（1是）';
COMMENT ON COLUMN "gen_table_column"."is_increment" IS '是否自增（1是）';
COMMENT ON COLUMN "gen_table_column"."is_required" IS '是否必填（1是）';
COMMENT ON COLUMN "gen_table_column"."is_insert" IS '是否为插入字段（1是）';
COMMENT ON COLUMN "gen_table_column"."is_edit" IS '是否编辑字段（1是）';
COMMENT ON COLUMN "gen_table_column"."is_list" IS '是否列表字段（1是）';
COMMENT ON COLUMN "gen_table_column"."is_query" IS '是否查询字段（1是）';
COMMENT ON COLUMN "gen_table_column"."query_type" IS '查询方式（等于、不等于、大于、小于、范围）';
COMMENT ON COLUMN "gen_table_column"."html_type" IS '显示类型（文本框、文本域、下拉框、复选框、单选框、日期控件）';
COMMENT ON COLUMN "gen_table_column"."dict_type" IS '字典类型';
COMMENT ON COLUMN "gen_table_column"."sort" IS '排序';
COMMENT ON COLUMN "gen_table_column"."create_dept" IS '创建部门';
COMMENT ON COLUMN "gen_table_column"."create_by" IS '创建者';
COMMENT ON COLUMN "gen_table_column"."create_time" IS '创建时间';
COMMENT ON COLUMN "gen_table_column"."update_by" IS '更新者';
COMMENT ON COLUMN "gen_table_column"."update_time" IS '更新时间';
CREATE TABLE "sai_agent" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 2) NOT NULL,
  "name" varchar(255) NOT NULL,
  "description" text,
  "avatar" varchar(512),
  "instruction" text,
  "greeting" text,
  "preset_questions" text,
  "chat_model_id" bigint,
  "memory_enabled" smallint DEFAULT 0,
  "mcp_enabled" smallint DEFAULT 0,
  "skill_enabled" smallint DEFAULT 0,
  "web_search_enabled" smallint DEFAULT 0,
  "rag_enabled" smallint DEFAULT 0,
  "rag_ids" varchar(64),
  "rag_call_mode" smallint DEFAULT 1,
  "short_term_memory_size" integer DEFAULT 20,
  "creator_id" bigint,
  "is_featured" smallint DEFAULT 0,
  "view_count" integer DEFAULT 0,
  "status" smallint DEFAULT 1,
  "config" text,
  "app_id" varchar(128),
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_agent" IS '智能体表';
COMMENT ON COLUMN "sai_agent"."name" IS '智能体名称';
COMMENT ON COLUMN "sai_agent"."description" IS '智能体描述';
COMMENT ON COLUMN "sai_agent"."avatar" IS '头像URL';
COMMENT ON COLUMN "sai_agent"."instruction" IS '系统指令(System Prompt)';
COMMENT ON COLUMN "sai_agent"."greeting" IS '欢迎语';
COMMENT ON COLUMN "sai_agent"."preset_questions" IS '预设问题列表（JSON数组字符串）';
COMMENT ON COLUMN "sai_agent"."chat_model_id" IS '关联的对话模型ID';
COMMENT ON COLUMN "sai_agent"."memory_enabled" IS '是否启用记忆库';
COMMENT ON COLUMN "sai_agent"."mcp_enabled" IS '是否启用MCP';
COMMENT ON COLUMN "sai_agent"."skill_enabled" IS '是否启用Skill';
COMMENT ON COLUMN "sai_agent"."web_search_enabled" IS '是否启用联网搜索';
COMMENT ON COLUMN "sai_agent"."rag_enabled" IS '是否启用RAG';
COMMENT ON COLUMN "sai_agent"."rag_ids" IS '绑定的RAG ID列表，逗号分隔，最多5个';
COMMENT ON COLUMN "sai_agent"."rag_call_mode" IS 'RAG调用方式: 1=智能调用 2=强制调用';
COMMENT ON COLUMN "sai_agent"."short_term_memory_size" IS '短期记忆滑动窗口保留条数';
COMMENT ON COLUMN "sai_agent"."creator_id" IS '创建者用户ID';
COMMENT ON COLUMN "sai_agent"."is_featured" IS '是否精选';
COMMENT ON COLUMN "sai_agent"."view_count" IS '浏览次数';
COMMENT ON COLUMN "sai_agent"."status" IS '状态: 1-活跃 2-非活跃 3-已废弃 4-已禁用';
COMMENT ON COLUMN "sai_agent"."config" IS '扩展配置(预留)';
COMMENT ON COLUMN "sai_agent"."app_id" IS '关联应用ID(NULL=本地执行)';
CREATE INDEX "idx_agent_creator" ON "sai_agent" ("creator_id");
CREATE INDEX "idx_agent_featured" ON "sai_agent" ("is_featured");
CREATE TABLE "sai_agent_conversation" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "agent_id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "conversation_id" varchar(64) NOT NULL,
  "title" varchar(255),
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_agent_conversation" IS '智能体对话表';
COMMENT ON COLUMN "sai_agent_conversation"."agent_id" IS '智能体ID';
COMMENT ON COLUMN "sai_agent_conversation"."user_id" IS '用户ID';
COMMENT ON COLUMN "sai_agent_conversation"."conversation_id" IS '对话ID(UUID)';
COMMENT ON COLUMN "sai_agent_conversation"."title" IS '对话标题';
CREATE INDEX "idx_agent_conv_agent" ON "sai_agent_conversation" ("agent_id");
CREATE UNIQUE INDEX "uk_conv_id" ON "sai_agent_conversation" ("conversation_id");
CREATE INDEX "idx_agent_conv_user" ON "sai_agent_conversation" ("user_id");
CREATE TABLE "sai_agent_conversation_record" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "agent_id" bigint NOT NULL,
  "conversation_id" varchar(64) NOT NULL,
  "user_id" bigint NOT NULL,
  "role" varchar(16) DEFAULT 'user',
  "content" text,
  "thinking" text,
  "metadata" text DEFAULT NULL,
  "status" integer DEFAULT 1,
  "input_tokens" integer DEFAULT 0,
  "output_tokens" integer DEFAULT 0,
  "cache_tokens" integer DEFAULT 0,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_agent_conversation_record" IS '智能体对话消息记录';
COMMENT ON COLUMN "sai_agent_conversation_record"."agent_id" IS '智能体ID';
COMMENT ON COLUMN "sai_agent_conversation_record"."conversation_id" IS '对话ID';
COMMENT ON COLUMN "sai_agent_conversation_record"."user_id" IS '用户ID';
COMMENT ON COLUMN "sai_agent_conversation_record"."role" IS 'user/assistant';
COMMENT ON COLUMN "sai_agent_conversation_record"."content" IS '消息内容';
COMMENT ON COLUMN "sai_agent_conversation_record"."thinking" IS '思考过程（仅assistant）';
COMMENT ON COLUMN "sai_agent_conversation_record"."metadata" IS '消息扩展元数据JSON';
COMMENT ON COLUMN "sai_agent_conversation_record"."status" IS '1=成功,2=失败,3=进行中';
COMMENT ON COLUMN "sai_agent_conversation_record"."input_tokens" IS '输入Token数（prompt）';
COMMENT ON COLUMN "sai_agent_conversation_record"."output_tokens" IS '输出Token数（completion）';
COMMENT ON COLUMN "sai_agent_conversation_record"."cache_tokens" IS '缓存命中Token数';
CREATE INDEX "idx_agent_rec_conv" ON "sai_agent_conversation_record" ("conversation_id");
CREATE TABLE "sai_agent_mcp_server" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "agent_id" bigint NOT NULL,
  "mcp_server_id" bigint NOT NULL,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_agent_mcp_server" IS '智能体MCP服务关联表';
COMMENT ON COLUMN "sai_agent_mcp_server"."agent_id" IS '智能体ID';
COMMENT ON COLUMN "sai_agent_mcp_server"."mcp_server_id" IS 'MCP服务ID';
CREATE INDEX "idx_agent_mcp_agent" ON "sai_agent_mcp_server" ("agent_id");
CREATE INDEX "idx_agent_mcp_server" ON "sai_agent_mcp_server" ("mcp_server_id");
CREATE UNIQUE INDEX "uk_agent_mcp" ON "sai_agent_mcp_server" ("agent_id", "mcp_server_id");
CREATE TABLE "sai_agent_skill" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "agent_id" bigint NOT NULL,
  "skill_id" bigint NOT NULL,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_agent_skill" IS '智能体Skill关联表';
COMMENT ON COLUMN "sai_agent_skill"."agent_id" IS '智能体ID';
COMMENT ON COLUMN "sai_agent_skill"."skill_id" IS 'Skill ID';
CREATE INDEX "idx_agent_skill_agent" ON "sai_agent_skill" ("agent_id");
CREATE INDEX "idx_agent_skill_skill" ON "sai_agent_skill" ("skill_id");
CREATE UNIQUE INDEX "uk_agent_skill" ON "sai_agent_skill" ("agent_id", "skill_id");
CREATE TABLE "sai_agent_usage_stat" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "agent_id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "message_count" integer DEFAULT 0,
  "conversation_count" integer DEFAULT 0,
  "stat_date" date NOT NULL,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_agent_usage_stat" IS '智能体使用统计';
COMMENT ON COLUMN "sai_agent_usage_stat"."agent_id" IS '智能体ID';
COMMENT ON COLUMN "sai_agent_usage_stat"."user_id" IS '用户ID';
COMMENT ON COLUMN "sai_agent_usage_stat"."message_count" IS '消息条数';
COMMENT ON COLUMN "sai_agent_usage_stat"."conversation_count" IS '对话轮次';
COMMENT ON COLUMN "sai_agent_usage_stat"."stat_date" IS '统计日期';
CREATE INDEX "idx_usage_agent" ON "sai_agent_usage_stat" ("agent_id");
CREATE INDEX "idx_usage_date" ON "sai_agent_usage_stat" ("stat_date");
CREATE UNIQUE INDEX "uk_agent_user_date" ON "sai_agent_usage_stat" ("agent_id", "user_id", "stat_date");
CREATE TABLE "sai_app" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 2) NOT NULL,
  "app_id" varchar(128) NOT NULL,
  "app_name" varchar(255) NOT NULL,
  "description" varchar(512),
  "token" varchar(128) NOT NULL,
  "route_strategy" varchar(32) DEFAULT 'LEAST_LOAD',
  "status" smallint DEFAULT 1,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_app" IS '客户端应用';
COMMENT ON COLUMN "sai_app"."app_id" IS '应用唯一标识';
COMMENT ON COLUMN "sai_app"."app_name" IS '应用名称';
COMMENT ON COLUMN "sai_app"."description" IS '应用描述';
COMMENT ON COLUMN "sai_app"."token" IS '通信认证令牌';
COMMENT ON COLUMN "sai_app"."route_strategy" IS '路由策略';
COMMENT ON COLUMN "sai_app"."status" IS '1=启用, 0=停用';
CREATE UNIQUE INDEX "uk_app_id" ON "sai_app" ("app_id");
CREATE TABLE "sai_client_node" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "app_id" varchar(128) NOT NULL,
  "host_id" varchar(128) NOT NULL,
  "host_ip" varchar(64) NOT NULL,
  "grpc_port" integer NOT NULL,
  "max_concurrent" integer DEFAULT 10,
  "active_chats" integer DEFAULT 0,
  "supported_providers" text,
  "labels" text,
  "expire_dt" timestamp NOT NULL,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_client_node" IS 'AI客户端实例节点';
COMMENT ON COLUMN "sai_client_node"."app_id" IS '所属应用ID';
COMMENT ON COLUMN "sai_client_node"."host_id" IS '客户端实例唯一标识';
COMMENT ON COLUMN "sai_client_node"."host_ip" IS '客户端IP';
COMMENT ON COLUMN "sai_client_node"."grpc_port" IS '客户端gRPC端口';
COMMENT ON COLUMN "sai_client_node"."max_concurrent" IS '最大并发对话数';
COMMENT ON COLUMN "sai_client_node"."active_chats" IS '当前活跃对话数';
COMMENT ON COLUMN "sai_client_node"."supported_providers" IS '支持的模型提供商(JSON数组)';
COMMENT ON COLUMN "sai_client_node"."labels" IS '路由标签';
COMMENT ON COLUMN "sai_client_node"."expire_dt" IS '过期时间(心跳更新)';
CREATE INDEX "idx_app_expire" ON "sai_client_node" ("app_id", "expire_dt");
CREATE UNIQUE INDEX "uk_client_node" ON "sai_client_node" ("app_id", "host_id");
CREATE TABLE "sai_mcp_server" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "name" varchar(255) NOT NULL,
  "description" text,
  "transport_type" smallint DEFAULT 1,
  "base_uri" varchar(1024),
  "endpoint" varchar(1024),
  "command" varchar(1024),
  "args" text,
  "env_vars" text,
  "timeout" bigint DEFAULT 60000,
  "headers" text,
  "last_connect_dt" timestamp,
  "creator_id" bigint,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_mcp_server" IS 'MCP服务配置表';
COMMENT ON COLUMN "sai_mcp_server"."name" IS 'MCP服务名称';
COMMENT ON COLUMN "sai_mcp_server"."description" IS 'MCP服务描述';
COMMENT ON COLUMN "sai_mcp_server"."transport_type" IS '传输类型: 1-SSE 2-Streamable HTTP 3-Stdio';
COMMENT ON COLUMN "sai_mcp_server"."base_uri" IS '服务基础地址(SSE/Streamable HTTP时使用)';
COMMENT ON COLUMN "sai_mcp_server"."endpoint" IS '端点路径(SSE/Streamable HTTP时可选)';
COMMENT ON COLUMN "sai_mcp_server"."command" IS 'Stdio命令(Stdio时必填)';
COMMENT ON COLUMN "sai_mcp_server"."args" IS 'Stdio命令参数(JSON数组)';
COMMENT ON COLUMN "sai_mcp_server"."env_vars" IS 'Stdio环境变量(JSON对象)';
COMMENT ON COLUMN "sai_mcp_server"."timeout" IS '超时时间(毫秒)';
COMMENT ON COLUMN "sai_mcp_server"."headers" IS '请求头(JSON对象)';
COMMENT ON COLUMN "sai_mcp_server"."last_connect_dt" IS '最后连接时间';
COMMENT ON COLUMN "sai_mcp_server"."creator_id" IS '创建者用户ID';
CREATE INDEX "idx_mcp_server_creator" ON "sai_mcp_server" ("creator_id");
CREATE TABLE "sai_model_config" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 2) NOT NULL,
  "provider_id" bigint NOT NULL,
  "model_name" varchar(255) NOT NULL,
  "model_key" varchar(100) NOT NULL,
  "model_type" varchar(50) NOT NULL,
  "adapter_key" varchar(100),
  "description" varchar(1000),
  "api_key" varchar(1000),
  "api_endpoint" varchar(500),
  "config_json" text,
  "owner_id" bigint,
  "scope" varchar(20) NOT NULL DEFAULT 'GLOBAL',
  "is_default" smallint DEFAULT 0,
  "is_enabled" smallint DEFAULT 1,
  "created_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "updated_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_model_config" IS 'AI模型配置表';
COMMENT ON COLUMN "sai_model_config"."provider_id" IS '提供商ID';
COMMENT ON COLUMN "sai_model_config"."model_name" IS '模型名称';
COMMENT ON COLUMN "sai_model_config"."model_key" IS '模型标识符';
COMMENT ON COLUMN "sai_model_config"."model_type" IS '模型类型(CHAT/EMBEDDING/RERANKER/IMAGE/SPEECH)';
COMMENT ON COLUMN "sai_model_config"."adapter_key" IS '底层协议适配器标识(openai-compatible/http等)';
COMMENT ON COLUMN "sai_model_config"."description" IS '模型描述';
COMMENT ON COLUMN "sai_model_config"."api_key" IS 'API密钥(加密存储)';
COMMENT ON COLUMN "sai_model_config"."api_endpoint" IS 'API端点URL';
COMMENT ON COLUMN "sai_model_config"."config_json" IS '模型参数配置(JSON格式)';
COMMENT ON COLUMN "sai_model_config"."owner_id" IS '所有者ID(NULL=全局,具体值=用户ID)';
COMMENT ON COLUMN "sai_model_config"."scope" IS '作用域(GLOBAL/PERSONAL)';
COMMENT ON COLUMN "sai_model_config"."is_default" IS '是否为默认模型';
COMMENT ON COLUMN "sai_model_config"."is_enabled" IS '是否启用';
COMMENT ON COLUMN "sai_model_config"."created_dt" IS '创建时间';
COMMENT ON COLUMN "sai_model_config"."updated_dt" IS '更新时间';
CREATE INDEX "idx_is_default" ON "sai_model_config" ("is_default");
CREATE INDEX "idx_model_key" ON "sai_model_config" ("model_key");
CREATE INDEX "idx_owner_id" ON "sai_model_config" ("owner_id");
CREATE INDEX "fk_provider_id" ON "sai_model_config" ("provider_id");
CREATE INDEX "idx_scope" ON "sai_model_config" ("scope");
CREATE INDEX "idx_model_type_enabled" ON "sai_model_config" ("model_type", "is_enabled");
CREATE INDEX "idx_provider_model_type" ON "sai_model_config" ("provider_id", "model_type");
CREATE TABLE "sai_model_provider" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 8) NOT NULL,
  "provider_name" varchar(255) NOT NULL,
  "provider_key" varchar(50) NOT NULL,
  "description" text,
  "icon_url" varchar(500),
  "is_enabled" smallint DEFAULT 1,
  "created_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "updated_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_model_provider" IS 'AI模型提供商表';
COMMENT ON COLUMN "sai_model_provider"."provider_name" IS '提供商名称';
COMMENT ON COLUMN "sai_model_provider"."provider_key" IS '提供商标识符';
COMMENT ON COLUMN "sai_model_provider"."description" IS '提供商描述';
COMMENT ON COLUMN "sai_model_provider"."icon_url" IS 'LOGO图标URL';
COMMENT ON COLUMN "sai_model_provider"."is_enabled" IS '是否启用';
COMMENT ON COLUMN "sai_model_provider"."created_dt" IS '创建时间';
COMMENT ON COLUMN "sai_model_provider"."updated_dt" IS '更新时间';
CREATE INDEX "idx_is_enabled" ON "sai_model_provider" ("is_enabled");
CREATE UNIQUE INDEX "uk_provider_key" ON "sai_model_provider" ("provider_key");
CREATE UNIQUE INDEX "uk_provider_name" ON "sai_model_provider" ("provider_name");
CREATE TABLE "sai_model_usage_stat" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "model_id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "total_calls" bigint DEFAULT 0,
  "success_calls" bigint DEFAULT 0,
  "failed_calls" bigint DEFAULT 0,
  "total_tokens_used" bigint DEFAULT 0,
  "total_cost" numeric(18,8) DEFAULT 0,
  "avg_response_time" bigint DEFAULT 0,
  "last_used_dt" timestamp DEFAULT NULL,
  "created_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "updated_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_model_usage_stat" IS '模型使用统计表';
COMMENT ON COLUMN "sai_model_usage_stat"."model_id" IS '模型ID';
COMMENT ON COLUMN "sai_model_usage_stat"."user_id" IS '用户ID';
COMMENT ON COLUMN "sai_model_usage_stat"."total_calls" IS '总调用次数';
COMMENT ON COLUMN "sai_model_usage_stat"."success_calls" IS '成功调用次数';
COMMENT ON COLUMN "sai_model_usage_stat"."failed_calls" IS '失败调用次数';
COMMENT ON COLUMN "sai_model_usage_stat"."total_tokens_used" IS '总Token使用量';
COMMENT ON COLUMN "sai_model_usage_stat"."total_cost" IS '总费用';
COMMENT ON COLUMN "sai_model_usage_stat"."avg_response_time" IS '平均响应时间(毫秒)';
COMMENT ON COLUMN "sai_model_usage_stat"."last_used_dt" IS '最后使用时间';
COMMENT ON COLUMN "sai_model_usage_stat"."created_dt" IS '创建时间';
COMMENT ON COLUMN "sai_model_usage_stat"."updated_dt" IS '更新时间';
CREATE INDEX "idx_last_used_dt" ON "sai_model_usage_stat" ("last_used_dt");
CREATE INDEX "idx_model_id" ON "sai_model_usage_stat" ("model_id");
CREATE INDEX "idx_user_id" ON "sai_model_usage_stat" ("user_id");
CREATE UNIQUE INDEX "unique_model_user" ON "sai_model_usage_stat" ("model_id", "user_id");
CREATE TABLE "sai_openapi_user" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 2) NOT NULL,
  "app_id" varchar(128) NOT NULL,
  "open_id" varchar(64) NOT NULL,
  "platform_user_id" bigint NOT NULL,
  "external_id" varchar(256) DEFAULT NULL,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_openapi_user" IS 'OpenAPI 外部用户映射表';
COMMENT ON COLUMN "sai_openapi_user"."app_id" IS '关联 sai_app.app_id';
COMMENT ON COLUMN "sai_openapi_user"."open_id" IS '平台分配的唯一标识（UUID）';
COMMENT ON COLUMN "sai_openapi_user"."platform_user_id" IS '关联 sai_user.id，注册时自动创建';
COMMENT ON COLUMN "sai_openapi_user"."external_id" IS '外部系统的用户标识（可选，幂等用）';
CREATE INDEX "idx_open_id" ON "sai_openapi_user" ("open_id");
CREATE INDEX "idx_platform_user" ON "sai_openapi_user" ("platform_user_id");
CREATE UNIQUE INDEX "uk_app_external" ON "sai_openapi_user" ("app_id", "external_id");
CREATE UNIQUE INDEX "uk_app_open" ON "sai_openapi_user" ("app_id", "open_id");
CREATE TABLE "sai_rag" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "name" varchar(255) NOT NULL,
  "description" text,
  "icon" varchar(512),
  "embedding_model_id" bigint NOT NULL,
  "dimension_of_vector_model" integer NOT NULL,
  "rerank_model_id" bigint,
  "search_engine_instance_id" bigint,
  "vector_store_instance_id" bigint,
  "search_engine_enable" smallint DEFAULT 0,
  "delimiter" varchar(32) DEFAULT '

',
  "rag_enhancement" text,
  "config" text DEFAULT NULL,
  "dedup_strategy" smallint NOT NULL DEFAULT 2,
  "dedup_action" smallint NOT NULL DEFAULT 0,
  "upload_confirm" smallint NOT NULL DEFAULT 1,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON COLUMN "sai_rag"."dimension_of_vector_model" IS '向量维度';
COMMENT ON COLUMN "sai_rag"."config" IS 'RAG检索和问答的页面配置参数';
COMMENT ON COLUMN "sai_rag"."dedup_strategy" IS '去重策略: 0=NONE 1=BY_NAME 2=BY_CONTENT 3=BY_NAME_OR_CONTENT';
COMMENT ON COLUMN "sai_rag"."dedup_action" IS '冲突动作: 0=REJECT 1=SKIP 2=OVERWRITE';
COMMENT ON COLUMN "sai_rag"."upload_confirm" IS '上传前二次确认: 0-关 1-开';
CREATE TABLE "sai_rag_chunk" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "rag_id" bigint NOT NULL,
  "document_id" bigint NOT NULL,
  "paragraph_index" integer,
  "chunk_index" integer,
  "content" text,
  "token_count" integer,
  "vector_id" varchar(128),
  "content_hash" varchar(64) DEFAULT NULL,
  "source_type" varchar(20) NOT NULL DEFAULT 'TEXT',
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON COLUMN "sai_rag_chunk"."content_hash" IS 'chunk内容SHA-256，用于向量去重';
COMMENT ON COLUMN "sai_rag_chunk"."source_type" IS 'chunk来源类型：TEXT文本、IMAGE图片';
CREATE INDEX "idx_rag_chunk_document" ON "sai_rag_chunk" ("document_id");
CREATE INDEX "idx_rag_chunk_rag" ON "sai_rag_chunk" ("rag_id");
CREATE INDEX "idx_chunk_rag_hash" ON "sai_rag_chunk" ("rag_id", "content_hash");
CREATE INDEX "idx_chunk_rag_source_type" ON "sai_rag_chunk" ("rag_id", "source_type");
CREATE TABLE "sai_rag_document" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "rag_id" bigint NOT NULL,
  "name" varchar(255),
  "file_type" varchar(32),
  "source_type" varchar(32),
  "source_path" varchar(1024),
  "storage_path" varchar(1024),
  "storage_type" varchar(32) DEFAULT 'LOCAL',
  "file_size" bigint DEFAULT 0,
  "content" text,
  "status" smallint DEFAULT 0,
  "error_msg" text,
  "chunk_count" integer DEFAULT 0,
  "page_count" integer DEFAULT 0,
  "element_count" integer DEFAULT 0,
  "table_count" integer DEFAULT 0,
  "image_count" integer DEFAULT 0,
  "parse_time" integer DEFAULT 0,
  "md_content" text DEFAULT NULL,
  "doc_metadata" text DEFAULT NULL,
  "content_hash" varchar(64) DEFAULT NULL,
  "resource_id" bigint DEFAULT NULL,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON COLUMN "sai_rag_document"."status" IS '状态: 0-待处理 1-解析中 2-处理中 3-处理完成 4-处理失败';
COMMENT ON COLUMN "sai_rag_document"."page_count" IS 'Docling parse page count';
COMMENT ON COLUMN "sai_rag_document"."element_count" IS 'Docling parse element count';
COMMENT ON COLUMN "sai_rag_document"."table_count" IS 'Docling parse table count';
COMMENT ON COLUMN "sai_rag_document"."image_count" IS 'Docling parse image count';
COMMENT ON COLUMN "sai_rag_document"."parse_time" IS 'Parse duration in milliseconds';
COMMENT ON COLUMN "sai_rag_document"."md_content" IS 'Docling markdown content';
COMMENT ON COLUMN "sai_rag_document"."doc_metadata" IS 'Docling document metadata JSON';
COMMENT ON COLUMN "sai_rag_document"."content_hash" IS '文件内容SHA-256哈希，用于去重';
COMMENT ON COLUMN "sai_rag_document"."resource_id" IS '关联资源库 sai_resource.id';
CREATE INDEX "idx_rag_doc_rag" ON "sai_rag_document" ("rag_id");
CREATE INDEX "idx_rag_doc_resource" ON "sai_rag_document" ("resource_id");
CREATE INDEX "idx_rag_content_hash" ON "sai_rag_document" ("rag_id", "content_hash");
CREATE INDEX "idx_rag_name" ON "sai_rag_document" ("rag_id", "name");
CREATE TABLE "sai_rag_document_image" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "rag_id" bigint NOT NULL,
  "document_id" bigint NOT NULL,
  "chunk_id" bigint DEFAULT NULL,
  "resource_id" bigint DEFAULT NULL,
  "image_index" integer,
  "image_url" varchar(1024),
  "caption" text,
  "figure_no" varchar(64),
  "figure_title" varchar(512),
  "section_title" varchar(512),
  "source_page" integer,
  "document_name" varchar(255),
  "ocr_text" text,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
CREATE INDEX "idx_rag_doc_image_chunk" ON "sai_rag_document_image" ("chunk_id");
CREATE INDEX "idx_rag_doc_image_document" ON "sai_rag_document_image" ("document_id");
CREATE INDEX "idx_rag_doc_image_rag" ON "sai_rag_document_image" ("rag_id");
CREATE INDEX "idx_rag_doc_image_resource" ON "sai_rag_document_image" ("resource_id");
CREATE TABLE "sai_resource" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "storage_key" varchar(512) NOT NULL,
  "original_name" varchar(255) NOT NULL,
  "file_size" bigint DEFAULT 0,
  "mime_type" varchar(128),
  "storage_type" varchar(32) NOT NULL DEFAULT 'LOCAL',
  "access_url" varchar(1024),
  "biz_type" varchar(64) NOT NULL DEFAULT 'GENERAL',
  "biz_id" bigint,
  "creator_id" bigint,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_resource" IS '通用资源存储';
COMMENT ON COLUMN "sai_resource"."storage_key" IS '存储键（相对路径或对象Key）';
COMMENT ON COLUMN "sai_resource"."original_name" IS '原始文件名';
COMMENT ON COLUMN "sai_resource"."file_size" IS '文件大小(bytes)';
COMMENT ON COLUMN "sai_resource"."mime_type" IS 'MIME类型';
COMMENT ON COLUMN "sai_resource"."storage_type" IS '存储类型: LOCAL/MINIO';
COMMENT ON COLUMN "sai_resource"."access_url" IS '访问URL';
COMMENT ON COLUMN "sai_resource"."biz_type" IS '业务类型: AVATAR/ATTACHMENT/DOCUMENT/GENERAL';
COMMENT ON COLUMN "sai_resource"."biz_id" IS '关联业务ID';
COMMENT ON COLUMN "sai_resource"."creator_id" IS '上传者ID';
CREATE INDEX "idx_creator" ON "sai_resource" ("creator_id");
CREATE UNIQUE INDEX "uk_storage_key" ON "sai_resource" ("storage_key");
CREATE INDEX "idx_biz" ON "sai_resource" ("biz_type", "biz_id");
CREATE TABLE "sai_skill" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "name" varchar(255) NOT NULL,
  "description" text,
  "file_name" varchar(255),
  "file_path" varchar(1024),
  "file_size" bigint DEFAULT 0,
  "skill_content" text,
  "storage_path" varchar(500) DEFAULT NULL,
  "version" bigint DEFAULT 0,
  "has_files" smallint DEFAULT 0,
  "creator_id" bigint,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_skill" IS 'Skill技能包表';
COMMENT ON COLUMN "sai_skill"."name" IS 'Skill名称(从SKILL.md解析)';
COMMENT ON COLUMN "sai_skill"."description" IS 'Skill描述(从SKILL.md解析)';
COMMENT ON COLUMN "sai_skill"."file_name" IS '上传的zip文件名';
COMMENT ON COLUMN "sai_skill"."file_path" IS '解压后存储路径';
COMMENT ON COLUMN "sai_skill"."file_size" IS '文件大小(字节)';
COMMENT ON COLUMN "sai_skill"."skill_content" IS 'SKILL.md正文内容(去除frontmatter)';
COMMENT ON COLUMN "sai_skill"."storage_path" IS '对象存储相对路径前缀（如 skills/123/）';
COMMENT ON COLUMN "sai_skill"."version" IS '版本号，文件变更时自增，用于缓存一致性校验';
COMMENT ON COLUMN "sai_skill"."has_files" IS '是否包含支撑文件（0=仅SKILL.md，1=有scripts/references等）';
COMMENT ON COLUMN "sai_skill"."creator_id" IS '创建者用户ID';
CREATE INDEX "idx_skill_creator" ON "sai_skill" ("creator_id");
CREATE TABLE "sai_skill_file" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "skill_id" bigint NOT NULL,
  "file_path" varchar(255) NOT NULL,
  "content" text NOT NULL,
  "file_size" integer NOT NULL,
  "encoding" varchar(50) DEFAULT 'utf-8',
  "created_at" timestamp DEFAULT CURRENT_TIMESTAMP,
  "updated_at" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_skill_file" IS 'Skill支撑文件内容表';
COMMENT ON COLUMN "sai_skill_file"."skill_id" IS 'Skill ID';
COMMENT ON COLUMN "sai_skill_file"."file_path" IS '文件相对路径';
COMMENT ON COLUMN "sai_skill_file"."content" IS '文件内容';
COMMENT ON COLUMN "sai_skill_file"."file_size" IS '文件大小(字节)';
COMMENT ON COLUMN "sai_skill_file"."encoding" IS '编码方式';
COMMENT ON COLUMN "sai_skill_file"."created_at" IS '创建时间';
COMMENT ON COLUMN "sai_skill_file"."updated_at" IS '更新时间';
CREATE INDEX "idx_skill_id" ON "sai_skill_file" ("skill_id");
CREATE UNIQUE INDEX "uk_skill_path" ON "sai_skill_file" ("skill_id", "file_path");
CREATE TABLE "sai_store_instance" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "name" varchar(128) NOT NULL,
  "category" smallint NOT NULL,
  "type" smallint NOT NULL,
  "config" text DEFAULT NULL,
  "status" smallint DEFAULT 1,
  "is_default" smallint DEFAULT 0,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_store_instance" IS '存储实例';
COMMENT ON COLUMN "sai_store_instance"."name" IS '实例名称';
COMMENT ON COLUMN "sai_store_instance"."category" IS '分类: 1-向量库 2-搜索引擎';
COMMENT ON COLUMN "sai_store_instance"."type" IS '类型: 1-PG_VECTOR 2-MILVUS 3-ELASTICSEARCH 4-PG_FULLTEXT';
COMMENT ON COLUMN "sai_store_instance"."config" IS '连接参数 JSON';
COMMENT ON COLUMN "sai_store_instance"."status" IS '状态: 0-停用 1-启用';
COMMENT ON COLUMN "sai_store_instance"."is_default" IS '是否为该 category 下默认实例';
CREATE INDEX "idx_store_instance_category" ON "sai_store_instance" ("category");
CREATE INDEX "idx_store_instance_type" ON "sai_store_instance" ("type");
CREATE TABLE "sai_user" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 2) NOT NULL,
  "role" integer,
  "totals" integer,
  "username" varchar(255),
  "nickname" varchar(128) DEFAULT NULL,
  "email" varchar(64),
  "password" varchar(255) NOT NULL,
  "resource_id" bigint DEFAULT NULL,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON COLUMN "sai_user"."nickname" IS '用户昵称';
COMMENT ON COLUMN "sai_user"."resource_id" IS '头像资源ID，关联 sai_resource.id';
CREATE UNIQUE INDEX "sai_user__uk_username" ON "sai_user" ("username");
CREATE TABLE "sai_user_agent" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "user_id" bigint NOT NULL,
  "agent_id" bigint NOT NULL,
  "create_dt" timestamp DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sai_user_agent" IS '用户订阅的智能体';
COMMENT ON COLUMN "sai_user_agent"."user_id" IS '用户ID';
COMMENT ON COLUMN "sai_user_agent"."agent_id" IS '智能体ID';
CREATE INDEX "idx_user_agent_user" ON "sai_user_agent" ("user_id");
CREATE UNIQUE INDEX "uk_user_agent" ON "sai_user_agent" ("user_id", "agent_id");
CREATE TABLE "sj_distributed_lock" (
  "name" varchar(64) NOT NULL,
  "lock_until" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  "locked_at" timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  "locked_by" varchar(255) NOT NULL,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("name")
);
COMMENT ON TABLE "sj_distributed_lock" IS '锁定表';
COMMENT ON COLUMN "sj_distributed_lock"."name" IS '锁名称';
COMMENT ON COLUMN "sj_distributed_lock"."lock_until" IS '锁定时长';
COMMENT ON COLUMN "sj_distributed_lock"."locked_at" IS '锁定时间';
COMMENT ON COLUMN "sj_distributed_lock"."locked_by" IS '锁定者';
COMMENT ON COLUMN "sj_distributed_lock"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_distributed_lock"."update_dt" IS '修改时间';
CREATE TABLE "sj_group_config" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 3) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL DEFAULT '',
  "description" varchar(256) NOT NULL DEFAULT '',
  "token" varchar(64) NOT NULL DEFAULT 'SJ_cKqBTPzCsWA3VyuCfFoccmuIEGXjr5KT',
  "group_status" smallint NOT NULL DEFAULT 0,
  "version" integer NOT NULL,
  "group_partition" integer NOT NULL,
  "id_generator_mode" smallint NOT NULL DEFAULT 1,
  "init_scene" smallint NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_group_config" IS '组配置';
COMMENT ON COLUMN "sj_group_config"."id" IS '主键';
COMMENT ON COLUMN "sj_group_config"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_group_config"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_group_config"."description" IS '组描述';
COMMENT ON COLUMN "sj_group_config"."token" IS 'token';
COMMENT ON COLUMN "sj_group_config"."group_status" IS '组状态 0、未启用 1、启用';
COMMENT ON COLUMN "sj_group_config"."version" IS '版本号';
COMMENT ON COLUMN "sj_group_config"."group_partition" IS '分区';
COMMENT ON COLUMN "sj_group_config"."id_generator_mode" IS '唯一id生成模式 默认号段模式';
COMMENT ON COLUMN "sj_group_config"."init_scene" IS '是否初始化场景 0:否 1:是';
COMMENT ON COLUMN "sj_group_config"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_group_config"."update_dt" IS '修改时间';
CREATE UNIQUE INDEX "uk_namespace_id_group_name" ON "sj_group_config" ("namespace_id", "group_name");
CREATE TABLE "sj_job" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 2) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "biz_id" varchar(64) NOT NULL,
  "group_name" varchar(64) NOT NULL,
  "job_name" varchar(64) NOT NULL,
  "args_str" text DEFAULT NULL,
  "args_type" smallint NOT NULL DEFAULT 1,
  "next_trigger_at" bigint NOT NULL,
  "job_status" smallint NOT NULL DEFAULT 1,
  "task_type" smallint NOT NULL DEFAULT 1,
  "route_key" smallint NOT NULL DEFAULT 4,
  "executor_type" smallint NOT NULL DEFAULT 1,
  "executor_info" varchar(255) DEFAULT NULL,
  "trigger_type" smallint NOT NULL,
  "trigger_interval" varchar(255) NOT NULL,
  "block_strategy" smallint NOT NULL DEFAULT 1,
  "executor_timeout" integer NOT NULL DEFAULT 0,
  "max_retry_times" integer NOT NULL DEFAULT 0,
  "parallel_num" integer NOT NULL DEFAULT 1,
  "retry_interval" integer NOT NULL DEFAULT 0,
  "bucket_index" integer NOT NULL DEFAULT 0,
  "resident" smallint NOT NULL DEFAULT 0,
  "notify_ids" varchar(128) NOT NULL DEFAULT '',
  "owner_id" bigint DEFAULT NULL,
  "labels" varchar(512) DEFAULT '',
  "description" varchar(256) NOT NULL DEFAULT '',
  "ext_attrs" varchar(256) DEFAULT '',
  "deleted" smallint NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_job" IS '任务信息';
COMMENT ON COLUMN "sj_job"."id" IS '主键';
COMMENT ON COLUMN "sj_job"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_job"."biz_id" IS '业务ID';
COMMENT ON COLUMN "sj_job"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_job"."job_name" IS '名称';
COMMENT ON COLUMN "sj_job"."args_str" IS '执行方法参数';
COMMENT ON COLUMN "sj_job"."args_type" IS '参数类型 ';
COMMENT ON COLUMN "sj_job"."next_trigger_at" IS '下次触发时间';
COMMENT ON COLUMN "sj_job"."job_status" IS '任务状态 0、关闭、1、开启';
COMMENT ON COLUMN "sj_job"."task_type" IS '任务类型 1、集群 2、广播 3、切片';
COMMENT ON COLUMN "sj_job"."route_key" IS '路由策略';
COMMENT ON COLUMN "sj_job"."executor_type" IS '执行器类型';
COMMENT ON COLUMN "sj_job"."executor_info" IS '执行器名称';
COMMENT ON COLUMN "sj_job"."trigger_type" IS '触发类型 1.CRON 表达式 2. 固定时间';
COMMENT ON COLUMN "sj_job"."trigger_interval" IS '间隔时长';
COMMENT ON COLUMN "sj_job"."block_strategy" IS '阻塞策略 1、丢弃 2、覆盖 3、并行 4、恢复';
COMMENT ON COLUMN "sj_job"."executor_timeout" IS '任务执行超时时间，单位秒';
COMMENT ON COLUMN "sj_job"."max_retry_times" IS '最大重试次数';
COMMENT ON COLUMN "sj_job"."parallel_num" IS '并行数';
COMMENT ON COLUMN "sj_job"."retry_interval" IS '重试间隔(s)';
COMMENT ON COLUMN "sj_job"."bucket_index" IS 'bucket';
COMMENT ON COLUMN "sj_job"."resident" IS '是否是常驻任务';
COMMENT ON COLUMN "sj_job"."notify_ids" IS '通知告警场景配置id列表';
COMMENT ON COLUMN "sj_job"."owner_id" IS '负责人id';
COMMENT ON COLUMN "sj_job"."labels" IS '标签';
COMMENT ON COLUMN "sj_job"."description" IS '描述';
COMMENT ON COLUMN "sj_job"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_job"."deleted" IS '逻辑删除 1、删除';
COMMENT ON COLUMN "sj_job"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_job"."update_dt" IS '修改时间';
CREATE INDEX "sj_job__idx_create_dt" ON "sj_job" ("create_dt");
CREATE INDEX "idx_job_status_bucket_index" ON "sj_job" ("job_status", "bucket_index");
CREATE UNIQUE INDEX "uk_sj_job_01" ON "sj_job" ("namespace_id", "biz_id");
CREATE INDEX "sj_job__idx_namespace_id_group_name" ON "sj_job" ("namespace_id", "group_name");
CREATE TABLE "sj_job_executor" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "executor_info" varchar(256) NOT NULL,
  "executor_type" varchar(3) NOT NULL,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_job_executor" IS '任务执行器信息';
COMMENT ON COLUMN "sj_job_executor"."id" IS '主键';
COMMENT ON COLUMN "sj_job_executor"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_job_executor"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_job_executor"."executor_info" IS '任务执行器名称';
COMMENT ON COLUMN "sj_job_executor"."executor_type" IS '1:java 2:python 3:go';
COMMENT ON COLUMN "sj_job_executor"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_job_executor"."update_dt" IS '修改时间';
CREATE INDEX "sj_job_executor__idx_create_dt" ON "sj_job_executor" ("create_dt");
CREATE INDEX "sj_job_executor__idx_namespace_id_group_name" ON "sj_job_executor" ("namespace_id", "group_name");
CREATE TABLE "sj_job_log_message" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "job_id" bigint NOT NULL,
  "task_batch_id" bigint NOT NULL,
  "task_id" bigint NOT NULL,
  "message" text NOT NULL,
  "log_num" integer NOT NULL DEFAULT 1,
  "real_time" bigint NOT NULL DEFAULT 0,
  "ext_attrs" varchar(256) DEFAULT '',
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_job_log_message" IS '调度日志';
COMMENT ON COLUMN "sj_job_log_message"."id" IS '主键';
COMMENT ON COLUMN "sj_job_log_message"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_job_log_message"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_job_log_message"."job_id" IS '任务信息id';
COMMENT ON COLUMN "sj_job_log_message"."task_batch_id" IS '任务批次id';
COMMENT ON COLUMN "sj_job_log_message"."task_id" IS '调度任务id';
COMMENT ON COLUMN "sj_job_log_message"."message" IS '调度信息';
COMMENT ON COLUMN "sj_job_log_message"."log_num" IS '日志数量';
COMMENT ON COLUMN "sj_job_log_message"."real_time" IS '上报时间';
COMMENT ON COLUMN "sj_job_log_message"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_job_log_message"."create_dt" IS '创建时间';
CREATE INDEX "sj_job_log_message__idx_create_dt" ON "sj_job_log_message" ("create_dt");
CREATE INDEX "sj_job_log_message__idx_namespace_id_group_name" ON "sj_job_log_message" ("namespace_id", "group_name");
CREATE INDEX "idx_task_batch_id_task_id" ON "sj_job_log_message" ("task_batch_id", "task_id");
CREATE TABLE "sj_job_summary" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL DEFAULT '',
  "business_id" bigint NOT NULL,
  "system_task_type" smallint NOT NULL DEFAULT 3,
  "trigger_at" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "success_num" integer NOT NULL DEFAULT 0,
  "fail_num" integer NOT NULL DEFAULT 0,
  "fail_reason" varchar(512) NOT NULL DEFAULT '',
  "stop_num" integer NOT NULL DEFAULT 0,
  "stop_reason" varchar(512) NOT NULL DEFAULT '',
  "cancel_num" integer NOT NULL DEFAULT 0,
  "cancel_reason" varchar(512) NOT NULL DEFAULT '',
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_job_summary" IS 'DashBoard_Job';
COMMENT ON COLUMN "sj_job_summary"."id" IS '主键';
COMMENT ON COLUMN "sj_job_summary"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_job_summary"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_job_summary"."business_id" IS '业务id (job_id或workflow_id)';
COMMENT ON COLUMN "sj_job_summary"."system_task_type" IS '任务类型 3、JOB任务 4、WORKFLOW任务';
COMMENT ON COLUMN "sj_job_summary"."trigger_at" IS '统计时间';
COMMENT ON COLUMN "sj_job_summary"."success_num" IS '执行成功-日志数量';
COMMENT ON COLUMN "sj_job_summary"."fail_num" IS '执行失败-日志数量';
COMMENT ON COLUMN "sj_job_summary"."fail_reason" IS '失败原因';
COMMENT ON COLUMN "sj_job_summary"."stop_num" IS '执行失败-日志数量';
COMMENT ON COLUMN "sj_job_summary"."stop_reason" IS '失败原因';
COMMENT ON COLUMN "sj_job_summary"."cancel_num" IS '执行失败-日志数量';
COMMENT ON COLUMN "sj_job_summary"."cancel_reason" IS '失败原因';
COMMENT ON COLUMN "sj_job_summary"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_job_summary"."update_dt" IS '修改时间';
CREATE INDEX "idx_namespace_id_group_name_business_id" ON "sj_job_summary" ("namespace_id", "group_name", "business_id");
CREATE UNIQUE INDEX "uk_trigger_at_system_task_type_business_id" ON "sj_job_summary" ("trigger_at", "system_task_type", "business_id");
CREATE TABLE "sj_job_task" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "job_id" bigint NOT NULL,
  "task_batch_id" bigint NOT NULL,
  "parent_id" bigint NOT NULL DEFAULT 0,
  "task_status" smallint NOT NULL DEFAULT 0,
  "retry_count" integer NOT NULL DEFAULT 0,
  "mr_stage" smallint DEFAULT NULL,
  "leaf" smallint NOT NULL DEFAULT 1,
  "task_name" varchar(255) NOT NULL DEFAULT '',
  "client_info" varchar(128) DEFAULT NULL,
  "wf_context" text DEFAULT NULL,
  "result_message" text NOT NULL,
  "args_str" text DEFAULT NULL,
  "args_type" smallint NOT NULL DEFAULT 1,
  "ext_attrs" varchar(256) DEFAULT '',
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_job_task" IS '任务实例';
COMMENT ON COLUMN "sj_job_task"."id" IS '主键';
COMMENT ON COLUMN "sj_job_task"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_job_task"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_job_task"."job_id" IS '任务信息id';
COMMENT ON COLUMN "sj_job_task"."task_batch_id" IS '调度任务id';
COMMENT ON COLUMN "sj_job_task"."parent_id" IS '父执行器id';
COMMENT ON COLUMN "sj_job_task"."task_status" IS '执行的状态 0、失败 1、成功';
COMMENT ON COLUMN "sj_job_task"."retry_count" IS '重试次数';
COMMENT ON COLUMN "sj_job_task"."mr_stage" IS '动态分片所处阶段 1:map 2:reduce 3:mergeReduce';
COMMENT ON COLUMN "sj_job_task"."leaf" IS '叶子节点';
COMMENT ON COLUMN "sj_job_task"."task_name" IS '任务名称';
COMMENT ON COLUMN "sj_job_task"."client_info" IS '客户端地址 clientId#ip:port';
COMMENT ON COLUMN "sj_job_task"."wf_context" IS '工作流全局上下文';
COMMENT ON COLUMN "sj_job_task"."result_message" IS '执行结果';
COMMENT ON COLUMN "sj_job_task"."args_str" IS '执行方法参数';
COMMENT ON COLUMN "sj_job_task"."args_type" IS '参数类型 ';
COMMENT ON COLUMN "sj_job_task"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_job_task"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_job_task"."update_dt" IS '修改时间';
CREATE INDEX "sj_job_task__idx_create_dt" ON "sj_job_task" ("create_dt");
CREATE INDEX "sj_job_task__idx_namespace_id_group_name" ON "sj_job_task" ("namespace_id", "group_name");
CREATE INDEX "idx_task_batch_id_task_status" ON "sj_job_task" ("task_batch_id", "task_status");
CREATE TABLE "sj_job_task_batch" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "job_id" bigint NOT NULL,
  "workflow_node_id" bigint NOT NULL DEFAULT 0,
  "parent_workflow_node_id" bigint NOT NULL DEFAULT 0,
  "workflow_task_batch_id" bigint NOT NULL DEFAULT 0,
  "task_batch_status" smallint NOT NULL DEFAULT 0,
  "operation_reason" smallint NOT NULL DEFAULT 0,
  "execution_at" bigint NOT NULL DEFAULT 0,
  "system_task_type" smallint NOT NULL DEFAULT 3,
  "parent_id" varchar(64) NOT NULL DEFAULT '',
  "ext_attrs" varchar(256) DEFAULT '',
  "deleted" smallint NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_job_task_batch" IS '任务批次';
COMMENT ON COLUMN "sj_job_task_batch"."id" IS '主键';
COMMENT ON COLUMN "sj_job_task_batch"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_job_task_batch"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_job_task_batch"."job_id" IS '任务id';
COMMENT ON COLUMN "sj_job_task_batch"."workflow_node_id" IS '工作流节点id';
COMMENT ON COLUMN "sj_job_task_batch"."parent_workflow_node_id" IS '工作流任务父批次id';
COMMENT ON COLUMN "sj_job_task_batch"."workflow_task_batch_id" IS '工作流任务批次id';
COMMENT ON COLUMN "sj_job_task_batch"."task_batch_status" IS '任务批次状态 0、失败 1、成功';
COMMENT ON COLUMN "sj_job_task_batch"."operation_reason" IS '操作原因';
COMMENT ON COLUMN "sj_job_task_batch"."execution_at" IS '任务执行时间';
COMMENT ON COLUMN "sj_job_task_batch"."system_task_type" IS '任务类型 3、JOB任务 4、WORKFLOW任务';
COMMENT ON COLUMN "sj_job_task_batch"."parent_id" IS '父节点';
COMMENT ON COLUMN "sj_job_task_batch"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_job_task_batch"."deleted" IS '逻辑删除 1、删除';
COMMENT ON COLUMN "sj_job_task_batch"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_job_task_batch"."update_dt" IS '修改时间';
CREATE INDEX "sj_job_task_batch__idx_create_dt" ON "sj_job_task_batch" ("create_dt");
CREATE INDEX "sj_job_task_batch__idx_job_id_task_batch_status" ON "sj_job_task_batch" ("job_id", "task_batch_status");
CREATE INDEX "sj_job_task_batch__idx_namespace_id_group_name" ON "sj_job_task_batch" ("namespace_id", "group_name");
CREATE INDEX "idx_workflow_task_batch_id_workflow_node_id" ON "sj_job_task_batch" ("workflow_task_batch_id", "workflow_node_id");
CREATE TABLE "sj_namespace" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 3) NOT NULL,
  "name" varchar(64) NOT NULL,
  "unique_id" varchar(64) NOT NULL,
  "description" varchar(256) NOT NULL DEFAULT '',
  "deleted" smallint NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_namespace" IS '命名空间';
COMMENT ON COLUMN "sj_namespace"."id" IS '主键';
COMMENT ON COLUMN "sj_namespace"."name" IS '名称';
COMMENT ON COLUMN "sj_namespace"."unique_id" IS '唯一id';
COMMENT ON COLUMN "sj_namespace"."description" IS '描述';
COMMENT ON COLUMN "sj_namespace"."deleted" IS '逻辑删除 1、删除';
COMMENT ON COLUMN "sj_namespace"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_namespace"."update_dt" IS '修改时间';
CREATE INDEX "idx_name" ON "sj_namespace" ("name");
CREATE UNIQUE INDEX "uk_unique_id" ON "sj_namespace" ("unique_id");
CREATE TABLE "sj_notify_config" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "notify_name" varchar(64) NOT NULL DEFAULT '',
  "system_task_type" smallint NOT NULL DEFAULT 3,
  "notify_status" smallint NOT NULL DEFAULT 0,
  "recipient_ids" varchar(128) NOT NULL,
  "notify_threshold" integer NOT NULL DEFAULT 0,
  "notify_scene" smallint NOT NULL DEFAULT 0,
  "rate_limiter_status" smallint NOT NULL DEFAULT 0,
  "rate_limiter_threshold" integer NOT NULL DEFAULT 0,
  "description" varchar(256) NOT NULL DEFAULT '',
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_notify_config" IS '通知配置';
COMMENT ON COLUMN "sj_notify_config"."id" IS '主键';
COMMENT ON COLUMN "sj_notify_config"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_notify_config"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_notify_config"."notify_name" IS '通知名称';
COMMENT ON COLUMN "sj_notify_config"."system_task_type" IS '任务类型 1. 重试任务 2. 重试回调 3、JOB任务 4、WORKFLOW任务';
COMMENT ON COLUMN "sj_notify_config"."notify_status" IS '通知状态 0、未启用 1、启用';
COMMENT ON COLUMN "sj_notify_config"."recipient_ids" IS '接收人id列表';
COMMENT ON COLUMN "sj_notify_config"."notify_threshold" IS '通知阈值';
COMMENT ON COLUMN "sj_notify_config"."notify_scene" IS '通知场景';
COMMENT ON COLUMN "sj_notify_config"."rate_limiter_status" IS '限流状态 0、未启用 1、启用';
COMMENT ON COLUMN "sj_notify_config"."rate_limiter_threshold" IS '每秒限流阈值';
COMMENT ON COLUMN "sj_notify_config"."description" IS '描述';
COMMENT ON COLUMN "sj_notify_config"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_notify_config"."update_dt" IS '修改时间';
CREATE INDEX "sj_notify_config__idx_namespace_id_group_name_scene_name" ON "sj_notify_config" ("namespace_id", "group_name");
CREATE TABLE "sj_notify_recipient" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "recipient_name" varchar(64) NOT NULL,
  "notify_type" smallint NOT NULL DEFAULT 0,
  "notify_attribute" varchar(512) NOT NULL,
  "description" varchar(256) NOT NULL DEFAULT '',
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_notify_recipient" IS '告警通知接收人';
COMMENT ON COLUMN "sj_notify_recipient"."id" IS '主键';
COMMENT ON COLUMN "sj_notify_recipient"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_notify_recipient"."recipient_name" IS '接收人名称';
COMMENT ON COLUMN "sj_notify_recipient"."notify_type" IS '通知类型 1、钉钉 2、邮件 3、企业微信 4 飞书 5 webhook';
COMMENT ON COLUMN "sj_notify_recipient"."notify_attribute" IS '配置属性';
COMMENT ON COLUMN "sj_notify_recipient"."description" IS '描述';
COMMENT ON COLUMN "sj_notify_recipient"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_notify_recipient"."update_dt" IS '修改时间';
CREATE INDEX "idx_namespace_id" ON "sj_notify_recipient" ("namespace_id");
CREATE TABLE "sj_retry" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "group_id" bigint NOT NULL,
  "scene_name" varchar(64) NOT NULL,
  "scene_id" bigint NOT NULL,
  "idempotent_id" varchar(64) NOT NULL,
  "biz_no" varchar(64) NOT NULL DEFAULT '',
  "executor_name" varchar(512) NOT NULL DEFAULT '',
  "args_str" text NOT NULL,
  "ext_attrs" text NOT NULL,
  "serializer_name" varchar(32) NOT NULL DEFAULT 'jackson',
  "next_trigger_at" bigint NOT NULL,
  "retry_count" integer NOT NULL DEFAULT 0,
  "retry_status" smallint NOT NULL DEFAULT 0,
  "task_type" smallint NOT NULL DEFAULT 1,
  "bucket_index" integer NOT NULL DEFAULT 0,
  "parent_id" bigint NOT NULL DEFAULT 0,
  "deleted" bigint NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_retry" IS '重试信息表';
COMMENT ON COLUMN "sj_retry"."id" IS '主键';
COMMENT ON COLUMN "sj_retry"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_retry"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_retry"."group_id" IS '组Id';
COMMENT ON COLUMN "sj_retry"."scene_name" IS '场景名称';
COMMENT ON COLUMN "sj_retry"."scene_id" IS '场景ID';
COMMENT ON COLUMN "sj_retry"."idempotent_id" IS '幂等id';
COMMENT ON COLUMN "sj_retry"."biz_no" IS '业务编号';
COMMENT ON COLUMN "sj_retry"."executor_name" IS '执行器名称';
COMMENT ON COLUMN "sj_retry"."args_str" IS '执行方法参数';
COMMENT ON COLUMN "sj_retry"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_retry"."serializer_name" IS '执行方法参数序列化器名称';
COMMENT ON COLUMN "sj_retry"."next_trigger_at" IS '下次触发时间';
COMMENT ON COLUMN "sj_retry"."retry_count" IS '重试次数';
COMMENT ON COLUMN "sj_retry"."retry_status" IS '重试状态 0、重试中 1、成功 2、最大重试次数';
COMMENT ON COLUMN "sj_retry"."task_type" IS '任务类型 1、重试数据 2、回调数据';
COMMENT ON COLUMN "sj_retry"."bucket_index" IS 'bucket';
COMMENT ON COLUMN "sj_retry"."parent_id" IS '父节点id';
COMMENT ON COLUMN "sj_retry"."deleted" IS '逻辑删除';
COMMENT ON COLUMN "sj_retry"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_retry"."update_dt" IS '修改时间';
CREATE INDEX "sj_retry__idx_biz_no" ON "sj_retry" ("biz_no");
CREATE INDEX "sj_retry__idx_create_dt" ON "sj_retry" ("create_dt");
CREATE INDEX "sj_retry__idx_idempotent_id" ON "sj_retry" ("idempotent_id");
CREATE INDEX "idx_parent_id" ON "sj_retry" ("parent_id");
CREATE INDEX "idx_retry_status_bucket_index" ON "sj_retry" ("retry_status", "bucket_index");
CREATE UNIQUE INDEX "uk_scene_tasktype_idempotentid_deleted" ON "sj_retry" ("scene_id", "task_type", "idempotent_id", "deleted");
CREATE TABLE "sj_retry_dead_letter" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "group_id" bigint NOT NULL,
  "scene_name" varchar(64) NOT NULL,
  "scene_id" bigint NOT NULL,
  "idempotent_id" varchar(64) NOT NULL,
  "biz_no" varchar(64) NOT NULL DEFAULT '',
  "executor_name" varchar(512) NOT NULL DEFAULT '',
  "serializer_name" varchar(32) NOT NULL DEFAULT 'jackson',
  "args_str" text NOT NULL,
  "ext_attrs" text NOT NULL,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_retry_dead_letter" IS '死信队列表';
COMMENT ON COLUMN "sj_retry_dead_letter"."id" IS '主键';
COMMENT ON COLUMN "sj_retry_dead_letter"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_retry_dead_letter"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_retry_dead_letter"."group_id" IS '组Id';
COMMENT ON COLUMN "sj_retry_dead_letter"."scene_name" IS '场景名称';
COMMENT ON COLUMN "sj_retry_dead_letter"."scene_id" IS '场景ID';
COMMENT ON COLUMN "sj_retry_dead_letter"."idempotent_id" IS '幂等id';
COMMENT ON COLUMN "sj_retry_dead_letter"."biz_no" IS '业务编号';
COMMENT ON COLUMN "sj_retry_dead_letter"."executor_name" IS '执行器名称';
COMMENT ON COLUMN "sj_retry_dead_letter"."serializer_name" IS '执行方法参数序列化器名称';
COMMENT ON COLUMN "sj_retry_dead_letter"."args_str" IS '执行方法参数';
COMMENT ON COLUMN "sj_retry_dead_letter"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_retry_dead_letter"."create_dt" IS '创建时间';
CREATE INDEX "sj_retry_dead_letter__idx_biz_no" ON "sj_retry_dead_letter" ("biz_no");
CREATE INDEX "sj_retry_dead_letter__idx_create_dt" ON "sj_retry_dead_letter" ("create_dt");
CREATE INDEX "sj_retry_dead_letter__idx_idempotent_id" ON "sj_retry_dead_letter" ("idempotent_id");
CREATE INDEX "sj_retry_dead_letter__idx_namespace_id_group_name_5b121967" ON "sj_retry_dead_letter" ("namespace_id", "group_name", "scene_name");
CREATE TABLE "sj_retry_scene_config" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "scene_name" varchar(64) NOT NULL,
  "group_name" varchar(64) NOT NULL,
  "scene_status" smallint NOT NULL DEFAULT 0,
  "max_retry_count" integer NOT NULL DEFAULT 5,
  "back_off" smallint NOT NULL DEFAULT 1,
  "trigger_interval" varchar(16) NOT NULL DEFAULT '',
  "notify_ids" varchar(128) NOT NULL DEFAULT '',
  "deadline_request" numeric(20,0) NOT NULL DEFAULT 60000,
  "executor_timeout" bigint NOT NULL DEFAULT 5,
  "route_key" smallint NOT NULL DEFAULT 4,
  "block_strategy" smallint NOT NULL DEFAULT 1,
  "cb_status" smallint NOT NULL DEFAULT 0,
  "cb_trigger_type" smallint NOT NULL DEFAULT 1,
  "cb_max_count" integer NOT NULL DEFAULT 16,
  "cb_trigger_interval" varchar(16) NOT NULL DEFAULT '',
  "owner_id" bigint DEFAULT NULL,
  "labels" varchar(512) DEFAULT '',
  "description" varchar(256) NOT NULL DEFAULT '',
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_retry_scene_config" IS '场景配置';
COMMENT ON COLUMN "sj_retry_scene_config"."id" IS '主键';
COMMENT ON COLUMN "sj_retry_scene_config"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_retry_scene_config"."scene_name" IS '场景名称';
COMMENT ON COLUMN "sj_retry_scene_config"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_retry_scene_config"."scene_status" IS '组状态 0、未启用 1、启用';
COMMENT ON COLUMN "sj_retry_scene_config"."max_retry_count" IS '最大重试次数';
COMMENT ON COLUMN "sj_retry_scene_config"."back_off" IS '1、默认等级 2、固定间隔时间 3、CRON 表达式';
COMMENT ON COLUMN "sj_retry_scene_config"."trigger_interval" IS '间隔时长';
COMMENT ON COLUMN "sj_retry_scene_config"."notify_ids" IS '通知告警场景配置id列表';
COMMENT ON COLUMN "sj_retry_scene_config"."deadline_request" IS 'Deadline Request 调用链超时 单位毫秒';
COMMENT ON COLUMN "sj_retry_scene_config"."executor_timeout" IS '任务执行超时时间，单位秒';
COMMENT ON COLUMN "sj_retry_scene_config"."route_key" IS '路由策略';
COMMENT ON COLUMN "sj_retry_scene_config"."block_strategy" IS '阻塞策略 1、丢弃 2、覆盖 3、并行';
COMMENT ON COLUMN "sj_retry_scene_config"."cb_status" IS '回调状态 0、不开启 1、开启';
COMMENT ON COLUMN "sj_retry_scene_config"."cb_trigger_type" IS '1、默认等级 2、固定间隔时间 3、CRON 表达式';
COMMENT ON COLUMN "sj_retry_scene_config"."cb_max_count" IS '回调的最大执行次数';
COMMENT ON COLUMN "sj_retry_scene_config"."cb_trigger_interval" IS '回调的最大执行次数';
COMMENT ON COLUMN "sj_retry_scene_config"."owner_id" IS '负责人id';
COMMENT ON COLUMN "sj_retry_scene_config"."labels" IS '标签';
COMMENT ON COLUMN "sj_retry_scene_config"."description" IS '描述';
COMMENT ON COLUMN "sj_retry_scene_config"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_retry_scene_config"."update_dt" IS '修改时间';
CREATE UNIQUE INDEX "uk_namespace_id_group_name_scene_name" ON "sj_retry_scene_config" ("namespace_id", "group_name", "scene_name");
CREATE TABLE "sj_retry_summary" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL DEFAULT '',
  "scene_name" varchar(64) NOT NULL DEFAULT '',
  "trigger_at" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "running_num" integer NOT NULL DEFAULT 0,
  "finish_num" integer NOT NULL DEFAULT 0,
  "max_count_num" integer NOT NULL DEFAULT 0,
  "suspend_num" integer NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_retry_summary" IS 'DashBoard_Retry';
COMMENT ON COLUMN "sj_retry_summary"."id" IS '主键';
COMMENT ON COLUMN "sj_retry_summary"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_retry_summary"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_retry_summary"."scene_name" IS '场景名称';
COMMENT ON COLUMN "sj_retry_summary"."trigger_at" IS '统计时间';
COMMENT ON COLUMN "sj_retry_summary"."running_num" IS '重试中-日志数量';
COMMENT ON COLUMN "sj_retry_summary"."finish_num" IS '重试完成-日志数量';
COMMENT ON COLUMN "sj_retry_summary"."max_count_num" IS '重试到达最大次数-日志数量';
COMMENT ON COLUMN "sj_retry_summary"."suspend_num" IS '暂停重试-日志数量';
COMMENT ON COLUMN "sj_retry_summary"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_retry_summary"."update_dt" IS '修改时间';
CREATE INDEX "idx_trigger_at" ON "sj_retry_summary" ("trigger_at");
CREATE UNIQUE INDEX "uk_scene_name_trigger_at" ON "sj_retry_summary" ("namespace_id", "group_name", "scene_name", "trigger_at");
CREATE TABLE "sj_retry_task" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "scene_name" varchar(64) NOT NULL,
  "retry_id" bigint NOT NULL,
  "ext_attrs" text NOT NULL,
  "task_status" smallint NOT NULL DEFAULT 1,
  "task_type" smallint NOT NULL DEFAULT 1,
  "operation_reason" smallint NOT NULL DEFAULT 0,
  "client_info" varchar(128) DEFAULT NULL,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_retry_task" IS '重试任务表';
COMMENT ON COLUMN "sj_retry_task"."id" IS '主键';
COMMENT ON COLUMN "sj_retry_task"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_retry_task"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_retry_task"."scene_name" IS '场景名称';
COMMENT ON COLUMN "sj_retry_task"."retry_id" IS '重试信息Id';
COMMENT ON COLUMN "sj_retry_task"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_retry_task"."task_status" IS '重试状态';
COMMENT ON COLUMN "sj_retry_task"."task_type" IS '任务类型 1、重试数据 2、回调数据';
COMMENT ON COLUMN "sj_retry_task"."operation_reason" IS '操作原因';
COMMENT ON COLUMN "sj_retry_task"."client_info" IS '客户端地址 clientId#ip:port';
COMMENT ON COLUMN "sj_retry_task"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_retry_task"."update_dt" IS '修改时间';
CREATE INDEX "sj_retry_task__idx_create_dt" ON "sj_retry_task" ("create_dt");
CREATE INDEX "idx_retry_id" ON "sj_retry_task" ("retry_id");
CREATE INDEX "task_status" ON "sj_retry_task" ("task_status");
CREATE INDEX "idx_group_name_scene_name" ON "sj_retry_task" ("namespace_id", "group_name", "scene_name");
CREATE TABLE "sj_retry_task_log_message" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "retry_id" bigint NOT NULL,
  "retry_task_id" bigint NOT NULL,
  "message" text NOT NULL,
  "log_num" integer NOT NULL DEFAULT 1,
  "real_time" bigint NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_retry_task_log_message" IS '任务调度日志信息记录表';
COMMENT ON COLUMN "sj_retry_task_log_message"."id" IS '主键';
COMMENT ON COLUMN "sj_retry_task_log_message"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_retry_task_log_message"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_retry_task_log_message"."retry_id" IS '重试信息Id';
COMMENT ON COLUMN "sj_retry_task_log_message"."retry_task_id" IS '重试任务Id';
COMMENT ON COLUMN "sj_retry_task_log_message"."message" IS '异常信息';
COMMENT ON COLUMN "sj_retry_task_log_message"."log_num" IS '日志数量';
COMMENT ON COLUMN "sj_retry_task_log_message"."real_time" IS '上报时间';
COMMENT ON COLUMN "sj_retry_task_log_message"."create_dt" IS '创建时间';
CREATE INDEX "sj_retry_task_log_message__idx_create_dt" ON "sj_retry_task_log_message" ("create_dt");
CREATE INDEX "idx_namespace_id_group_name_retry_task_id" ON "sj_retry_task_log_message" ("namespace_id", "group_name", "retry_task_id");
CREATE TABLE "sj_server_node" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "host_id" varchar(64) NOT NULL,
  "host_ip" varchar(64) NOT NULL,
  "host_port" integer NOT NULL,
  "expire_at" timestamp NOT NULL,
  "node_type" smallint NOT NULL,
  "ext_attrs" varchar(256) DEFAULT '',
  "labels" varchar(512) DEFAULT '',
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_server_node" IS '服务器节点';
COMMENT ON COLUMN "sj_server_node"."id" IS '主键';
COMMENT ON COLUMN "sj_server_node"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_server_node"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_server_node"."host_id" IS '主机id';
COMMENT ON COLUMN "sj_server_node"."host_ip" IS '机器ip';
COMMENT ON COLUMN "sj_server_node"."host_port" IS '机器端口';
COMMENT ON COLUMN "sj_server_node"."expire_at" IS '过期时间';
COMMENT ON COLUMN "sj_server_node"."node_type" IS '节点类型 1、客户端 2、是服务端';
COMMENT ON COLUMN "sj_server_node"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_server_node"."labels" IS '标签';
COMMENT ON COLUMN "sj_server_node"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_server_node"."update_dt" IS '修改时间';
CREATE INDEX "idx_expire_at_node_type" ON "sj_server_node" ("expire_at", "node_type");
CREATE UNIQUE INDEX "uk_host_id_host_ip" ON "sj_server_node" ("host_id", "host_ip");
CREATE INDEX "sj_server_node__idx_namespace_id_group_name" ON "sj_server_node" ("namespace_id", "group_name");
CREATE TABLE "sj_system_user" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 2) NOT NULL,
  "username" varchar(64) NOT NULL,
  "password" varchar(128) NOT NULL,
  "role" smallint NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_system_user" IS '系统用户表';
COMMENT ON COLUMN "sj_system_user"."id" IS '主键';
COMMENT ON COLUMN "sj_system_user"."username" IS '账号';
COMMENT ON COLUMN "sj_system_user"."password" IS '密码';
COMMENT ON COLUMN "sj_system_user"."role" IS '角色：1-普通用户、2-管理员';
COMMENT ON COLUMN "sj_system_user"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_system_user"."update_dt" IS '修改时间';
CREATE UNIQUE INDEX "sj_system_user__uk_username" ON "sj_system_user" ("username");
CREATE TABLE "sj_system_user_permission" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "group_name" varchar(64) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "system_user_id" bigint NOT NULL,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_system_user_permission" IS '系统用户权限表';
COMMENT ON COLUMN "sj_system_user_permission"."id" IS '主键';
COMMENT ON COLUMN "sj_system_user_permission"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_system_user_permission"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_system_user_permission"."system_user_id" IS '系统用户id';
COMMENT ON COLUMN "sj_system_user_permission"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_system_user_permission"."update_dt" IS '修改时间';
CREATE UNIQUE INDEX "uk_namespace_id_group_name_system_user_id" ON "sj_system_user_permission" ("namespace_id", "group_name", "system_user_id");
CREATE TABLE "sj_workflow" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "workflow_name" varchar(64) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "biz_id" varchar(64) NOT NULL,
  "group_name" varchar(64) NOT NULL,
  "workflow_status" smallint NOT NULL DEFAULT 1,
  "trigger_type" smallint NOT NULL,
  "trigger_interval" varchar(255) NOT NULL,
  "next_trigger_at" bigint NOT NULL,
  "block_strategy" smallint NOT NULL DEFAULT 1,
  "executor_timeout" integer NOT NULL DEFAULT 0,
  "description" varchar(256) NOT NULL DEFAULT '',
  "flow_info" text DEFAULT NULL,
  "wf_context" text DEFAULT NULL,
  "notify_ids" varchar(128) NOT NULL DEFAULT '',
  "bucket_index" integer NOT NULL DEFAULT 0,
  "version" integer NOT NULL,
  "owner_id" bigint DEFAULT NULL,
  "ext_attrs" varchar(256) DEFAULT '',
  "deleted" smallint NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_workflow" IS '工作流';
COMMENT ON COLUMN "sj_workflow"."id" IS '主键';
COMMENT ON COLUMN "sj_workflow"."workflow_name" IS '工作流名称';
COMMENT ON COLUMN "sj_workflow"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_workflow"."biz_id" IS '业务ID';
COMMENT ON COLUMN "sj_workflow"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_workflow"."workflow_status" IS '工作流状态 0、关闭、1、开启';
COMMENT ON COLUMN "sj_workflow"."trigger_type" IS '触发类型 1.CRON 表达式 2. 固定时间';
COMMENT ON COLUMN "sj_workflow"."trigger_interval" IS '间隔时长';
COMMENT ON COLUMN "sj_workflow"."next_trigger_at" IS '下次触发时间';
COMMENT ON COLUMN "sj_workflow"."block_strategy" IS '阻塞策略 1、丢弃 2、覆盖 3、并行';
COMMENT ON COLUMN "sj_workflow"."executor_timeout" IS '任务执行超时时间，单位秒';
COMMENT ON COLUMN "sj_workflow"."description" IS '描述';
COMMENT ON COLUMN "sj_workflow"."flow_info" IS '流程信息';
COMMENT ON COLUMN "sj_workflow"."wf_context" IS '上下文';
COMMENT ON COLUMN "sj_workflow"."notify_ids" IS '通知告警场景配置id列表';
COMMENT ON COLUMN "sj_workflow"."bucket_index" IS 'bucket';
COMMENT ON COLUMN "sj_workflow"."version" IS '版本号';
COMMENT ON COLUMN "sj_workflow"."owner_id" IS '负责人id';
COMMENT ON COLUMN "sj_workflow"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_workflow"."deleted" IS '逻辑删除 1、删除';
COMMENT ON COLUMN "sj_workflow"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_workflow"."update_dt" IS '修改时间';
CREATE INDEX "sj_workflow__idx_create_dt" ON "sj_workflow" ("create_dt");
CREATE UNIQUE INDEX "uk_sj_workflow_01" ON "sj_workflow" ("namespace_id", "biz_id");
CREATE INDEX "sj_workflow__idx_namespace_id_group_name" ON "sj_workflow" ("namespace_id", "group_name");
CREATE TABLE "sj_workflow_node" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "node_name" varchar(64) NOT NULL,
  "group_name" varchar(64) NOT NULL,
  "job_id" bigint NOT NULL,
  "workflow_id" bigint NOT NULL,
  "node_type" smallint NOT NULL DEFAULT 1,
  "expression_type" smallint NOT NULL DEFAULT 0,
  "fail_strategy" smallint NOT NULL DEFAULT 1,
  "workflow_node_status" smallint NOT NULL DEFAULT 1,
  "priority_level" integer NOT NULL DEFAULT 1,
  "node_info" text DEFAULT NULL,
  "version" integer NOT NULL,
  "ext_attrs" varchar(256) DEFAULT '',
  "deleted" smallint NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_workflow_node" IS '工作流节点';
COMMENT ON COLUMN "sj_workflow_node"."id" IS '主键';
COMMENT ON COLUMN "sj_workflow_node"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_workflow_node"."node_name" IS '节点名称';
COMMENT ON COLUMN "sj_workflow_node"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_workflow_node"."job_id" IS '任务信息id';
COMMENT ON COLUMN "sj_workflow_node"."workflow_id" IS '工作流ID';
COMMENT ON COLUMN "sj_workflow_node"."node_type" IS '1、任务节点 2、条件节点';
COMMENT ON COLUMN "sj_workflow_node"."expression_type" IS '1、SpEl、2、Aviator 3、QL';
COMMENT ON COLUMN "sj_workflow_node"."fail_strategy" IS '失败策略 1、跳过 2、阻塞';
COMMENT ON COLUMN "sj_workflow_node"."workflow_node_status" IS '工作流节点状态 0、关闭、1、开启';
COMMENT ON COLUMN "sj_workflow_node"."priority_level" IS '优先级';
COMMENT ON COLUMN "sj_workflow_node"."node_info" IS '节点信息 ';
COMMENT ON COLUMN "sj_workflow_node"."version" IS '版本号';
COMMENT ON COLUMN "sj_workflow_node"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_workflow_node"."deleted" IS '逻辑删除 1、删除';
COMMENT ON COLUMN "sj_workflow_node"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_workflow_node"."update_dt" IS '修改时间';
CREATE INDEX "sj_workflow_node__idx_create_dt" ON "sj_workflow_node" ("create_dt");
CREATE INDEX "sj_workflow_node__idx_namespace_id_group_name" ON "sj_workflow_node" ("namespace_id", "group_name");
CREATE TABLE "sj_workflow_task_batch" (
  "id" bigint GENERATED BY DEFAULT AS IDENTITY (START WITH 1) NOT NULL,
  "namespace_id" varchar(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a',
  "group_name" varchar(64) NOT NULL,
  "workflow_id" bigint NOT NULL,
  "task_batch_status" smallint NOT NULL DEFAULT 0,
  "operation_reason" smallint NOT NULL DEFAULT 0,
  "flow_info" text DEFAULT NULL,
  "wf_context" text DEFAULT NULL,
  "execution_at" bigint NOT NULL DEFAULT 0,
  "ext_attrs" varchar(256) DEFAULT '',
  "version" integer NOT NULL DEFAULT 1,
  "deleted" smallint NOT NULL DEFAULT 0,
  "create_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "update_dt" timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sj_workflow_task_batch" IS '工作流批次';
COMMENT ON COLUMN "sj_workflow_task_batch"."id" IS '主键';
COMMENT ON COLUMN "sj_workflow_task_batch"."namespace_id" IS '命名空间id';
COMMENT ON COLUMN "sj_workflow_task_batch"."group_name" IS '组名称';
COMMENT ON COLUMN "sj_workflow_task_batch"."workflow_id" IS '工作流任务id';
COMMENT ON COLUMN "sj_workflow_task_batch"."task_batch_status" IS '任务批次状态 0、失败 1、成功';
COMMENT ON COLUMN "sj_workflow_task_batch"."operation_reason" IS '操作原因';
COMMENT ON COLUMN "sj_workflow_task_batch"."flow_info" IS '流程信息';
COMMENT ON COLUMN "sj_workflow_task_batch"."wf_context" IS '全局上下文';
COMMENT ON COLUMN "sj_workflow_task_batch"."execution_at" IS '任务执行时间';
COMMENT ON COLUMN "sj_workflow_task_batch"."ext_attrs" IS '扩展字段';
COMMENT ON COLUMN "sj_workflow_task_batch"."version" IS '版本号';
COMMENT ON COLUMN "sj_workflow_task_batch"."deleted" IS '逻辑删除 1、删除';
COMMENT ON COLUMN "sj_workflow_task_batch"."create_dt" IS '创建时间';
COMMENT ON COLUMN "sj_workflow_task_batch"."update_dt" IS '修改时间';
CREATE INDEX "sj_workflow_task_batch__idx_create_dt" ON "sj_workflow_task_batch" ("create_dt");
CREATE INDEX "sj_workflow_task_batch__idx_namespace_id_group_name" ON "sj_workflow_task_batch" ("namespace_id", "group_name");
CREATE INDEX "sj_workflow_task_batch__idx_job_id_task_batch_status" ON "sj_workflow_task_batch" ("workflow_id", "task_batch_status");
CREATE TABLE "sys_client" (
  "id" bigint NOT NULL,
  "client_id" varchar(64) DEFAULT NULL,
  "client_key" varchar(32) DEFAULT NULL,
  "client_secret" varchar(255) DEFAULT NULL,
  "grant_type" varchar(255) DEFAULT NULL,
  "device_type" varchar(32) DEFAULT NULL,
  "access_path" varchar(1024) DEFAULT NULL,
  "ip_whitelist" varchar(1024) DEFAULT NULL,
  "active_timeout" integer DEFAULT 1800,
  "timeout" integer DEFAULT 604800,
  "status" char(1) DEFAULT '0',
  "del_flag" char(1) DEFAULT '0',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sys_client" IS '系统授权表';
COMMENT ON COLUMN "sys_client"."id" IS 'id';
COMMENT ON COLUMN "sys_client"."client_id" IS '客户端id';
COMMENT ON COLUMN "sys_client"."client_key" IS '客户端key';
COMMENT ON COLUMN "sys_client"."client_secret" IS '客户端秘钥';
COMMENT ON COLUMN "sys_client"."grant_type" IS '授权类型';
COMMENT ON COLUMN "sys_client"."device_type" IS '设备类型';
COMMENT ON COLUMN "sys_client"."access_path" IS '允许访问路径';
COMMENT ON COLUMN "sys_client"."ip_whitelist" IS 'IP白名单';
COMMENT ON COLUMN "sys_client"."active_timeout" IS 'token活跃超时时间';
COMMENT ON COLUMN "sys_client"."timeout" IS 'token固定超时';
COMMENT ON COLUMN "sys_client"."status" IS '状态（0正常 1停用）';
COMMENT ON COLUMN "sys_client"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "sys_client"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_client"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_client"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_client"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_client"."update_time" IS '更新时间';
CREATE TABLE "sys_config" (
  "config_id" bigint NOT NULL,
  "config_name" varchar(100) DEFAULT '',
  "config_key" varchar(100) DEFAULT '',
  "config_value" varchar(500) DEFAULT '',
  "config_type" char(1) DEFAULT 'N',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  PRIMARY KEY ("config_id")
);
COMMENT ON TABLE "sys_config" IS '参数配置表';
COMMENT ON COLUMN "sys_config"."config_id" IS '参数主键';
COMMENT ON COLUMN "sys_config"."config_name" IS '参数名称';
COMMENT ON COLUMN "sys_config"."config_key" IS '参数键名';
COMMENT ON COLUMN "sys_config"."config_value" IS '参数键值';
COMMENT ON COLUMN "sys_config"."config_type" IS '系统内置（Y是 N否）';
COMMENT ON COLUMN "sys_config"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_config"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_config"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_config"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_config"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_config"."remark" IS '备注';
CREATE TABLE "sys_dept" (
  "dept_id" bigint NOT NULL,
  "parent_id" bigint DEFAULT 0,
  "ancestors" varchar(500) DEFAULT '',
  "dept_name" varchar(30) DEFAULT '',
  "dept_category" varchar(100) DEFAULT NULL,
  "order_num" integer DEFAULT 0,
  "leader" bigint DEFAULT NULL,
  "phone" varchar(11) DEFAULT NULL,
  "email" varchar(50) DEFAULT NULL,
  "status" char(1) DEFAULT '0',
  "del_flag" char(1) DEFAULT '0',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  PRIMARY KEY ("dept_id")
);
COMMENT ON TABLE "sys_dept" IS '部门表';
COMMENT ON COLUMN "sys_dept"."dept_id" IS '部门id';
COMMENT ON COLUMN "sys_dept"."parent_id" IS '父部门id';
COMMENT ON COLUMN "sys_dept"."ancestors" IS '祖级列表';
COMMENT ON COLUMN "sys_dept"."dept_name" IS '部门名称';
COMMENT ON COLUMN "sys_dept"."dept_category" IS '部门类别编码';
COMMENT ON COLUMN "sys_dept"."order_num" IS '显示顺序';
COMMENT ON COLUMN "sys_dept"."leader" IS '负责人';
COMMENT ON COLUMN "sys_dept"."phone" IS '联系电话';
COMMENT ON COLUMN "sys_dept"."email" IS '邮箱';
COMMENT ON COLUMN "sys_dept"."status" IS '部门状态（0正常 1停用）';
COMMENT ON COLUMN "sys_dept"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "sys_dept"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_dept"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_dept"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_dept"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_dept"."update_time" IS '更新时间';
CREATE INDEX "idx_sys_dept_parent_id" ON "sys_dept" ("parent_id");
CREATE TABLE "sys_dict_data" (
  "dict_code" bigint NOT NULL,
  "dict_sort" integer DEFAULT 0,
  "dict_label" varchar(100) DEFAULT '',
  "dict_value" varchar(100) DEFAULT '',
  "dict_type" varchar(100) DEFAULT '',
  "css_class" varchar(100) DEFAULT NULL,
  "list_class" varchar(100) DEFAULT NULL,
  "is_default" char(1) DEFAULT 'N',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  PRIMARY KEY ("dict_code")
);
COMMENT ON TABLE "sys_dict_data" IS '字典数据表';
COMMENT ON COLUMN "sys_dict_data"."dict_code" IS '字典编码';
COMMENT ON COLUMN "sys_dict_data"."dict_sort" IS '字典排序';
COMMENT ON COLUMN "sys_dict_data"."dict_label" IS '字典标签';
COMMENT ON COLUMN "sys_dict_data"."dict_value" IS '字典键值';
COMMENT ON COLUMN "sys_dict_data"."dict_type" IS '字典类型';
COMMENT ON COLUMN "sys_dict_data"."css_class" IS '样式属性（其他样式扩展）';
COMMENT ON COLUMN "sys_dict_data"."list_class" IS '表格回显样式';
COMMENT ON COLUMN "sys_dict_data"."is_default" IS '是否默认（Y是 N否）';
COMMENT ON COLUMN "sys_dict_data"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_dict_data"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_dict_data"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_dict_data"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_dict_data"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_dict_data"."remark" IS '备注';
CREATE INDEX "idx_sys_dict_data_type" ON "sys_dict_data" ("dict_type");
CREATE TABLE "sys_dict_type" (
  "dict_id" bigint NOT NULL,
  "dict_name" varchar(100) DEFAULT '',
  "dict_type" varchar(100) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  PRIMARY KEY ("dict_id")
);
COMMENT ON TABLE "sys_dict_type" IS '字典类型表';
COMMENT ON COLUMN "sys_dict_type"."dict_id" IS '字典主键';
COMMENT ON COLUMN "sys_dict_type"."dict_name" IS '字典名称';
COMMENT ON COLUMN "sys_dict_type"."dict_type" IS '字典类型';
COMMENT ON COLUMN "sys_dict_type"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_dict_type"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_dict_type"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_dict_type"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_dict_type"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_dict_type"."remark" IS '备注';
CREATE UNIQUE INDEX "uk_sys_dict_type_dict_type" ON "sys_dict_type" ("dict_type");
CREATE TABLE "sys_login_info" (
  "info_id" bigint NOT NULL,
  "user_name" varchar(50) DEFAULT '',
  "client_key" varchar(32) DEFAULT '',
  "device_type" varchar(32) DEFAULT '',
  "ipaddr" varchar(128) DEFAULT '',
  "login_location" varchar(255) DEFAULT '',
  "browser" varchar(50) DEFAULT '',
  "os" varchar(50) DEFAULT '',
  "status" char(1) DEFAULT '0',
  "msg" varchar(255) DEFAULT '',
  "login_time" timestamp,
  PRIMARY KEY ("info_id")
);
COMMENT ON TABLE "sys_login_info" IS '系统访问记录';
COMMENT ON COLUMN "sys_login_info"."info_id" IS '访问ID';
COMMENT ON COLUMN "sys_login_info"."user_name" IS '用户账号';
COMMENT ON COLUMN "sys_login_info"."client_key" IS '客户端';
COMMENT ON COLUMN "sys_login_info"."device_type" IS '设备类型';
COMMENT ON COLUMN "sys_login_info"."ipaddr" IS '登录IP地址';
COMMENT ON COLUMN "sys_login_info"."login_location" IS '登录地点';
COMMENT ON COLUMN "sys_login_info"."browser" IS '浏览器类型';
COMMENT ON COLUMN "sys_login_info"."os" IS '操作系统';
COMMENT ON COLUMN "sys_login_info"."status" IS '登录状态（0正常 1异常）';
COMMENT ON COLUMN "sys_login_info"."msg" IS '提示消息';
COMMENT ON COLUMN "sys_login_info"."login_time" IS '访问时间';
CREATE INDEX "idx_sys_login_info_lt" ON "sys_login_info" ("login_time");
CREATE INDEX "idx_sys_login_info_s" ON "sys_login_info" ("status");
CREATE TABLE "sys_menu" (
  "menu_id" bigint NOT NULL,
  "menu_name" varchar(50) NOT NULL,
  "parent_id" bigint DEFAULT 0,
  "order_num" integer DEFAULT 0,
  "path" varchar(200) DEFAULT '',
  "component" varchar(255) DEFAULT NULL,
  "query_param" varchar(255) DEFAULT NULL,
  "is_frame" char(1) DEFAULT 'N',
  "is_cache" char(1) DEFAULT 'Y',
  "menu_type" char(1) DEFAULT '',
  "visible" char(1) DEFAULT 0,
  "status" char(1) DEFAULT 0,
  "perms" varchar(100) DEFAULT NULL,
  "icon" varchar(100) DEFAULT '#',
  "active_menu" varchar(255) DEFAULT '',
  "ext" varchar(2000) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT '',
  PRIMARY KEY ("menu_id")
);
COMMENT ON TABLE "sys_menu" IS '菜单权限表';
COMMENT ON COLUMN "sys_menu"."menu_id" IS '菜单ID';
COMMENT ON COLUMN "sys_menu"."menu_name" IS '菜单名称';
COMMENT ON COLUMN "sys_menu"."parent_id" IS '父菜单ID';
COMMENT ON COLUMN "sys_menu"."order_num" IS '显示顺序';
COMMENT ON COLUMN "sys_menu"."path" IS '路由地址';
COMMENT ON COLUMN "sys_menu"."component" IS '组件路径';
COMMENT ON COLUMN "sys_menu"."query_param" IS '路由参数';
COMMENT ON COLUMN "sys_menu"."is_frame" IS '是否为外链（Y是 N否）';
COMMENT ON COLUMN "sys_menu"."is_cache" IS '是否缓存（Y缓存 N不缓存）';
COMMENT ON COLUMN "sys_menu"."menu_type" IS '菜单类型（M目录 C菜单 F按钮）';
COMMENT ON COLUMN "sys_menu"."visible" IS '显示状态（0显示 1隐藏）';
COMMENT ON COLUMN "sys_menu"."status" IS '菜单状态（0正常 1停用）';
COMMENT ON COLUMN "sys_menu"."perms" IS '权限标识';
COMMENT ON COLUMN "sys_menu"."icon" IS '菜单图标';
COMMENT ON COLUMN "sys_menu"."active_menu" IS '激活菜单路径';
COMMENT ON COLUMN "sys_menu"."ext" IS '扩展字段';
COMMENT ON COLUMN "sys_menu"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_menu"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_menu"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_menu"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_menu"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_menu"."remark" IS '备注';
CREATE TABLE "sys_message" (
  "message_id" bigint NOT NULL,
  "category" varchar(20) NOT NULL,
  "type" varchar(20) NOT NULL,
  "source" varchar(20) NOT NULL,
  "title" varchar(100) DEFAULT '',
  "message" varchar(500) DEFAULT '',
  "content" text,
  "data_json" text,
  "path" varchar(500) DEFAULT NULL,
  "send_user_ids" varchar(2000) NOT NULL DEFAULT '0',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  PRIMARY KEY ("message_id")
);
COMMENT ON TABLE "sys_message" IS '消息记录表';
COMMENT ON COLUMN "sys_message"."message_id" IS '消息ID';
COMMENT ON COLUMN "sys_message"."category" IS '消息分组(system/notice/workflow)';
COMMENT ON COLUMN "sys_message"."type" IS '消息类型';
COMMENT ON COLUMN "sys_message"."source" IS '消息来源';
COMMENT ON COLUMN "sys_message"."title" IS '标题';
COMMENT ON COLUMN "sys_message"."message" IS '摘要消息';
COMMENT ON COLUMN "sys_message"."content" IS '详细内容';
COMMENT ON COLUMN "sys_message"."data_json" IS '扩展数据JSON';
COMMENT ON COLUMN "sys_message"."path" IS '前端跳转路径';
COMMENT ON COLUMN "sys_message"."send_user_ids" IS '目标用户ID串，0表示全局';
COMMENT ON COLUMN "sys_message"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_message"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_message"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_message"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_message"."update_time" IS '更新时间';
CREATE INDEX "idx_sys_message_category_time" ON "sys_message" ("category", "create_time");
CREATE TABLE "sys_notice" (
  "notice_id" bigint NOT NULL,
  "notice_title" varchar(50) NOT NULL,
  "notice_type" char(1) NOT NULL,
  "notice_content" bytea DEFAULT NULL,
  "status" char(1) DEFAULT '0',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(255) DEFAULT NULL,
  PRIMARY KEY ("notice_id")
);
COMMENT ON TABLE "sys_notice" IS '通知公告表';
COMMENT ON COLUMN "sys_notice"."notice_id" IS '公告ID';
COMMENT ON COLUMN "sys_notice"."notice_title" IS '公告标题';
COMMENT ON COLUMN "sys_notice"."notice_type" IS '公告类型（1通知 2公告）';
COMMENT ON COLUMN "sys_notice"."notice_content" IS '公告内容';
COMMENT ON COLUMN "sys_notice"."status" IS '公告状态（0正常 1关闭）';
COMMENT ON COLUMN "sys_notice"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_notice"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_notice"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_notice"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_notice"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_notice"."remark" IS '备注';
CREATE TABLE "sys_oper_log" (
  "oper_id" bigint NOT NULL,
  "title" varchar(50) DEFAULT '',
  "business_type" integer DEFAULT 0,
  "method" varchar(100) DEFAULT '',
  "request_method" varchar(10) DEFAULT '',
  "operator_type" integer DEFAULT 0,
  "oper_name" varchar(50) DEFAULT '',
  "user_id" bigint DEFAULT NULL,
  "dept_id" bigint DEFAULT NULL,
  "dept_name" varchar(50) DEFAULT '',
  "client_key" varchar(32) DEFAULT '',
  "device_type" varchar(32) DEFAULT '',
  "browser" varchar(50) DEFAULT '',
  "os" varchar(50) DEFAULT '',
  "oper_url" varchar(255) DEFAULT '',
  "oper_ip" varchar(128) DEFAULT '',
  "oper_location" varchar(255) DEFAULT '',
  "oper_param" varchar(4000) DEFAULT '',
  "json_result" varchar(4000) DEFAULT '',
  "status" integer DEFAULT 0,
  "error_msg" varchar(4000) DEFAULT '',
  "oper_time" timestamp,
  "cost_time" bigint DEFAULT 0,
  PRIMARY KEY ("oper_id")
);
COMMENT ON TABLE "sys_oper_log" IS '操作日志记录';
COMMENT ON COLUMN "sys_oper_log"."oper_id" IS '日志主键';
COMMENT ON COLUMN "sys_oper_log"."title" IS '模块标题';
COMMENT ON COLUMN "sys_oper_log"."business_type" IS '业务类型（0其它 1新增 2修改 3删除）';
COMMENT ON COLUMN "sys_oper_log"."method" IS '方法名称';
COMMENT ON COLUMN "sys_oper_log"."request_method" IS '请求方式';
COMMENT ON COLUMN "sys_oper_log"."operator_type" IS '操作类别（0其它 1后台用户 2手机端用户）';
COMMENT ON COLUMN "sys_oper_log"."oper_name" IS '操作人员';
COMMENT ON COLUMN "sys_oper_log"."user_id" IS '操作用户ID';
COMMENT ON COLUMN "sys_oper_log"."dept_id" IS '操作部门ID';
COMMENT ON COLUMN "sys_oper_log"."dept_name" IS '部门名称';
COMMENT ON COLUMN "sys_oper_log"."client_key" IS '客户端';
COMMENT ON COLUMN "sys_oper_log"."device_type" IS '设备类型';
COMMENT ON COLUMN "sys_oper_log"."browser" IS '浏览器类型';
COMMENT ON COLUMN "sys_oper_log"."os" IS '操作系统';
COMMENT ON COLUMN "sys_oper_log"."oper_url" IS '请求URL';
COMMENT ON COLUMN "sys_oper_log"."oper_ip" IS '主机地址';
COMMENT ON COLUMN "sys_oper_log"."oper_location" IS '操作地点';
COMMENT ON COLUMN "sys_oper_log"."oper_param" IS '请求参数';
COMMENT ON COLUMN "sys_oper_log"."json_result" IS '返回参数';
COMMENT ON COLUMN "sys_oper_log"."status" IS '操作状态（0正常 1异常）';
COMMENT ON COLUMN "sys_oper_log"."error_msg" IS '错误消息';
COMMENT ON COLUMN "sys_oper_log"."oper_time" IS '操作时间';
COMMENT ON COLUMN "sys_oper_log"."cost_time" IS '消耗时间';
CREATE INDEX "idx_sys_oper_log_bt" ON "sys_oper_log" ("business_type");
CREATE INDEX "idx_sys_oper_log_ot" ON "sys_oper_log" ("oper_time");
CREATE INDEX "idx_sys_oper_log_s" ON "sys_oper_log" ("status");
CREATE INDEX "idx_sys_oper_log_uid" ON "sys_oper_log" ("user_id");
CREATE TABLE "sys_oss" (
  "oss_id" bigint NOT NULL,
  "file_name" varchar(255) NOT NULL DEFAULT '',
  "original_name" varchar(255) NOT NULL DEFAULT '',
  "file_suffix" varchar(10) NOT NULL DEFAULT '',
  "url" varchar(500) NOT NULL,
  "ext1" text DEFAULT NULL,
  "create_dept" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "service" varchar(20) NOT NULL DEFAULT 'minio',
  PRIMARY KEY ("oss_id")
);
COMMENT ON TABLE "sys_oss" IS 'OSS对象存储表';
COMMENT ON COLUMN "sys_oss"."oss_id" IS '对象存储主键';
COMMENT ON COLUMN "sys_oss"."file_name" IS '文件名';
COMMENT ON COLUMN "sys_oss"."original_name" IS '原名';
COMMENT ON COLUMN "sys_oss"."file_suffix" IS '文件后缀名';
COMMENT ON COLUMN "sys_oss"."url" IS 'URL地址';
COMMENT ON COLUMN "sys_oss"."ext1" IS '扩展字段';
COMMENT ON COLUMN "sys_oss"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_oss"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_oss"."create_by" IS '上传人';
COMMENT ON COLUMN "sys_oss"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_oss"."update_by" IS '更新人';
COMMENT ON COLUMN "sys_oss"."service" IS '服务商';
CREATE TABLE "sys_oss_config" (
  "oss_config_id" bigint NOT NULL,
  "config_key" varchar(20) NOT NULL DEFAULT '',
  "access_key" varchar(255) DEFAULT '',
  "secret_key" varchar(255) DEFAULT '',
  "bucket_name" varchar(255) DEFAULT '',
  "prefix" varchar(255) DEFAULT '',
  "endpoint" varchar(255) DEFAULT '',
  "domain_url" varchar(255) DEFAULT '',
  "is_https" char(1) DEFAULT 'N',
  "region" varchar(255) DEFAULT '',
  "access_policy" char(1) NOT NULL DEFAULT '1',
  "status" char(1) DEFAULT 'N',
  "ext1" varchar(255) DEFAULT '',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  "remark" varchar(500) DEFAULT NULL,
  PRIMARY KEY ("oss_config_id")
);
COMMENT ON TABLE "sys_oss_config" IS '对象存储配置表';
COMMENT ON COLUMN "sys_oss_config"."oss_config_id" IS '主键';
COMMENT ON COLUMN "sys_oss_config"."config_key" IS '配置key';
COMMENT ON COLUMN "sys_oss_config"."access_key" IS 'accessKey';
COMMENT ON COLUMN "sys_oss_config"."secret_key" IS '秘钥';
COMMENT ON COLUMN "sys_oss_config"."bucket_name" IS '桶名称';
COMMENT ON COLUMN "sys_oss_config"."prefix" IS '前缀';
COMMENT ON COLUMN "sys_oss_config"."endpoint" IS '访问站点';
COMMENT ON COLUMN "sys_oss_config"."domain_url" IS '自定义域名';
COMMENT ON COLUMN "sys_oss_config"."is_https" IS '是否https（Y=是,N=否）';
COMMENT ON COLUMN "sys_oss_config"."region" IS '域';
COMMENT ON COLUMN "sys_oss_config"."access_policy" IS '桶权限类型(0=private 1=public 2=custom)';
COMMENT ON COLUMN "sys_oss_config"."status" IS '是否默认（Y=是,N=否）';
COMMENT ON COLUMN "sys_oss_config"."ext1" IS '扩展字段';
COMMENT ON COLUMN "sys_oss_config"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_oss_config"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_oss_config"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_oss_config"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_oss_config"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_oss_config"."remark" IS '备注';
CREATE TABLE "sys_post" (
  "post_id" bigint NOT NULL,
  "dept_id" bigint NOT NULL,
  "post_code" varchar(64) NOT NULL,
  "post_category" varchar(100) DEFAULT NULL,
  "post_name" varchar(50) NOT NULL,
  "post_sort" integer NOT NULL,
  "status" char(1) NOT NULL,
  "del_flag" char(1) DEFAULT '0',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  PRIMARY KEY ("post_id")
);
COMMENT ON TABLE "sys_post" IS '岗位信息表';
COMMENT ON COLUMN "sys_post"."post_id" IS '岗位ID';
COMMENT ON COLUMN "sys_post"."dept_id" IS '部门id';
COMMENT ON COLUMN "sys_post"."post_code" IS '岗位编码';
COMMENT ON COLUMN "sys_post"."post_category" IS '岗位类别编码';
COMMENT ON COLUMN "sys_post"."post_name" IS '岗位名称';
COMMENT ON COLUMN "sys_post"."post_sort" IS '显示顺序';
COMMENT ON COLUMN "sys_post"."status" IS '状态（0正常 1停用）';
COMMENT ON COLUMN "sys_post"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "sys_post"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_post"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_post"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_post"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_post"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_post"."remark" IS '备注';
CREATE INDEX "idx_sys_post_dept_id" ON "sys_post" ("dept_id");
CREATE TABLE "sys_role" (
  "role_id" bigint NOT NULL,
  "role_name" varchar(30) NOT NULL,
  "role_key" varchar(100) NOT NULL,
  "role_sort" integer NOT NULL,
  "data_scope" char(1) DEFAULT '1',
  "menu_check_strictly" smallint DEFAULT 1,
  "dept_check_strictly" smallint DEFAULT 1,
  "status" char(1) NOT NULL,
  "del_flag" char(1) DEFAULT '0',
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  PRIMARY KEY ("role_id")
);
COMMENT ON TABLE "sys_role" IS '角色信息表';
COMMENT ON COLUMN "sys_role"."role_id" IS '角色ID';
COMMENT ON COLUMN "sys_role"."role_name" IS '角色名称';
COMMENT ON COLUMN "sys_role"."role_key" IS '角色权限字符串';
COMMENT ON COLUMN "sys_role"."role_sort" IS '显示顺序';
COMMENT ON COLUMN "sys_role"."data_scope" IS '数据范围（1：全部数据权限 2：自定数据权限 3：本部门数据权限 4：本部门及以下数据权限 5：仅本人数据权限 6：部门及以下或本人数据权限）';
COMMENT ON COLUMN "sys_role"."menu_check_strictly" IS '菜单树选择项是否关联显示';
COMMENT ON COLUMN "sys_role"."dept_check_strictly" IS '部门树选择项是否关联显示';
COMMENT ON COLUMN "sys_role"."status" IS '角色状态（0正常 1停用）';
COMMENT ON COLUMN "sys_role"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "sys_role"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_role"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_role"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_role"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_role"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_role"."remark" IS '备注';
CREATE INDEX "idx_sys_role_create_by" ON "sys_role" ("create_by");
CREATE INDEX "idx_sys_role_create_dept" ON "sys_role" ("create_dept");
CREATE TABLE "sys_role_dept" (
  "role_id" bigint NOT NULL,
  "dept_id" bigint NOT NULL,
  PRIMARY KEY ("role_id", "dept_id")
);
COMMENT ON TABLE "sys_role_dept" IS '角色和部门关联表';
COMMENT ON COLUMN "sys_role_dept"."role_id" IS '角色ID';
COMMENT ON COLUMN "sys_role_dept"."dept_id" IS '部门ID';
CREATE TABLE "sys_role_menu" (
  "role_id" bigint NOT NULL,
  "menu_id" bigint NOT NULL,
  PRIMARY KEY ("role_id", "menu_id")
);
COMMENT ON TABLE "sys_role_menu" IS '角色和菜单关联表';
COMMENT ON COLUMN "sys_role_menu"."role_id" IS '角色ID';
COMMENT ON COLUMN "sys_role_menu"."menu_id" IS '菜单ID';
CREATE TABLE "sys_social" (
  "id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "auth_id" varchar(255) NOT NULL,
  "source" varchar(255) NOT NULL,
  "open_id" varchar(255) DEFAULT NULL,
  "user_name" varchar(30) NOT NULL,
  "nick_name" varchar(30) DEFAULT '',
  "email" varchar(255) DEFAULT '',
  "avatar" varchar(500) DEFAULT '',
  "access_token" varchar(2000) NOT NULL,
  "expire_in" integer DEFAULT NULL,
  "refresh_token" varchar(2000) DEFAULT NULL,
  "access_code" varchar(255) DEFAULT NULL,
  "union_id" varchar(255) DEFAULT NULL,
  "scope" varchar(255) DEFAULT NULL,
  "token_type" varchar(255) DEFAULT NULL,
  "id_token" varchar(2000) DEFAULT NULL,
  "mac_algorithm" varchar(255) DEFAULT NULL,
  "mac_key" varchar(255) DEFAULT NULL,
  "code" varchar(255) DEFAULT NULL,
  "oauth_token" varchar(255) DEFAULT NULL,
  "oauth_token_secret" varchar(255) DEFAULT NULL,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp,
  "update_by" bigint,
  "update_time" timestamp,
  "del_flag" char(1) DEFAULT '0',
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "sys_social" IS '社会化关系表';
COMMENT ON COLUMN "sys_social"."id" IS '主键';
COMMENT ON COLUMN "sys_social"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_social"."auth_id" IS '平台+平台唯一id';
COMMENT ON COLUMN "sys_social"."source" IS '用户来源';
COMMENT ON COLUMN "sys_social"."open_id" IS '平台编号唯一id';
COMMENT ON COLUMN "sys_social"."user_name" IS '登录账号';
COMMENT ON COLUMN "sys_social"."nick_name" IS '用户昵称';
COMMENT ON COLUMN "sys_social"."email" IS '用户邮箱';
COMMENT ON COLUMN "sys_social"."avatar" IS '头像地址';
COMMENT ON COLUMN "sys_social"."access_token" IS '用户的授权令牌';
COMMENT ON COLUMN "sys_social"."expire_in" IS '用户的授权令牌的有效期，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."refresh_token" IS '刷新令牌，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."access_code" IS '平台的授权信息，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."union_id" IS '用户的 unionid';
COMMENT ON COLUMN "sys_social"."scope" IS '授予的权限，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."token_type" IS '个别平台的授权信息，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."id_token" IS 'id token，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."mac_algorithm" IS '小米平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."mac_key" IS '小米平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."code" IS '用户的授权code，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."oauth_token" IS 'Twitter平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."oauth_token_secret" IS 'Twitter平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_social"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_social"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_social"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_social"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_social"."del_flag" IS '删除标志（0代表存在 1代表删除）';
CREATE TABLE "sys_user" (
  "user_id" bigint NOT NULL,
  "dept_id" bigint DEFAULT NULL,
  "user_name" varchar(30) NOT NULL,
  "nick_name" varchar(30) NOT NULL,
  "user_type" varchar(10) DEFAULT 'sys_user',
  "email" varchar(50) DEFAULT '',
  "phone_number" varchar(20) DEFAULT '',
  "gender" char(1) DEFAULT '0',
  "avatar" bigint,
  "password" varchar(100) DEFAULT '',
  "status" char(1) DEFAULT '0',
  "del_flag" char(1) DEFAULT '0',
  "login_ip" varchar(128) DEFAULT '',
  "login_date" timestamp,
  "create_dept" bigint DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "create_time" timestamp,
  "update_by" bigint DEFAULT NULL,
  "update_time" timestamp,
  "remark" varchar(500) DEFAULT NULL,
  PRIMARY KEY ("user_id")
);
COMMENT ON TABLE "sys_user" IS '用户信息表';
COMMENT ON COLUMN "sys_user"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_user"."dept_id" IS '部门ID';
COMMENT ON COLUMN "sys_user"."user_name" IS '用户账号';
COMMENT ON COLUMN "sys_user"."nick_name" IS '用户昵称';
COMMENT ON COLUMN "sys_user"."user_type" IS '用户类型（sys_user系统用户）';
COMMENT ON COLUMN "sys_user"."email" IS '用户邮箱';
COMMENT ON COLUMN "sys_user"."phone_number" IS '手机号码';
COMMENT ON COLUMN "sys_user"."gender" IS '用户性别（0男 1女 2未知）';
COMMENT ON COLUMN "sys_user"."avatar" IS '头像地址';
COMMENT ON COLUMN "sys_user"."password" IS '密码';
COMMENT ON COLUMN "sys_user"."status" IS '账号状态（0正常 1停用）';
COMMENT ON COLUMN "sys_user"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "sys_user"."login_ip" IS '最后登录IP';
COMMENT ON COLUMN "sys_user"."login_date" IS '最后登录时间';
COMMENT ON COLUMN "sys_user"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_user"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_user"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_user"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_user"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_user"."remark" IS '备注';
CREATE INDEX "idx_sys_user_create_by" ON "sys_user" ("create_by");
CREATE INDEX "idx_sys_user_dept_id" ON "sys_user" ("dept_id");
CREATE INDEX "idx_sys_user_phone" ON "sys_user" ("phone_number");
CREATE INDEX "idx_sys_user_user_name" ON "sys_user" ("user_name");
CREATE TABLE "sys_user_post" (
  "user_id" bigint NOT NULL,
  "post_id" bigint NOT NULL,
  PRIMARY KEY ("user_id", "post_id")
);
COMMENT ON TABLE "sys_user_post" IS '用户与岗位关联表';
COMMENT ON COLUMN "sys_user_post"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_user_post"."post_id" IS '岗位ID';
CREATE TABLE "sys_user_role" (
  "user_id" bigint NOT NULL,
  "role_id" bigint NOT NULL,
  PRIMARY KEY ("user_id", "role_id")
);
COMMENT ON TABLE "sys_user_role" IS '用户和角色关联表';
COMMENT ON COLUMN "sys_user_role"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_user_role"."role_id" IS '角色ID';
CREATE INDEX "idx_sys_user_role_rid" ON "sys_user_role" ("role_id");
CREATE TABLE "test_demo" (
  "id" bigint NOT NULL,
  "dept_id" bigint DEFAULT NULL,
  "user_id" bigint DEFAULT NULL,
  "order_num" integer DEFAULT 0,
  "test_key" varchar(255) DEFAULT NULL,
  "value" varchar(255) DEFAULT NULL,
  "version" integer DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "del_flag" integer DEFAULT 0,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "test_demo" IS '测试单表';
COMMENT ON COLUMN "test_demo"."id" IS '主键';
COMMENT ON COLUMN "test_demo"."dept_id" IS '部门id';
COMMENT ON COLUMN "test_demo"."user_id" IS '用户id';
COMMENT ON COLUMN "test_demo"."order_num" IS '排序号';
COMMENT ON COLUMN "test_demo"."test_key" IS 'key键';
COMMENT ON COLUMN "test_demo"."value" IS '值';
COMMENT ON COLUMN "test_demo"."version" IS '版本';
COMMENT ON COLUMN "test_demo"."create_dept" IS '创建部门';
COMMENT ON COLUMN "test_demo"."create_time" IS '创建时间';
COMMENT ON COLUMN "test_demo"."create_by" IS '创建人';
COMMENT ON COLUMN "test_demo"."update_time" IS '更新时间';
COMMENT ON COLUMN "test_demo"."update_by" IS '更新人';
COMMENT ON COLUMN "test_demo"."del_flag" IS '删除标志';
CREATE TABLE "test_leave" (
  "id" bigint NOT NULL,
  "apply_code" varchar(50) NOT NULL,
  "leave_type" varchar(255) NOT NULL,
  "start_date" timestamp NOT NULL,
  "end_date" timestamp NOT NULL,
  "leave_days" integer NOT NULL,
  "remark" varchar(255),
  "status" varchar(255),
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp,
  "update_by" bigint,
  "update_time" timestamp,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "test_leave" IS '请假申请表';
COMMENT ON COLUMN "test_leave"."id" IS 'id';
COMMENT ON COLUMN "test_leave"."apply_code" IS '申请编号';
COMMENT ON COLUMN "test_leave"."leave_type" IS '请假类型';
COMMENT ON COLUMN "test_leave"."start_date" IS '开始时间';
COMMENT ON COLUMN "test_leave"."end_date" IS '结束时间';
COMMENT ON COLUMN "test_leave"."leave_days" IS '请假天数';
COMMENT ON COLUMN "test_leave"."remark" IS '请假原因';
COMMENT ON COLUMN "test_leave"."status" IS '状态';
COMMENT ON COLUMN "test_leave"."create_dept" IS '创建部门';
COMMENT ON COLUMN "test_leave"."create_by" IS '创建者';
COMMENT ON COLUMN "test_leave"."create_time" IS '创建时间';
COMMENT ON COLUMN "test_leave"."update_by" IS '更新者';
COMMENT ON COLUMN "test_leave"."update_time" IS '更新时间';
CREATE TABLE "test_tree" (
  "id" bigint NOT NULL,
  "parent_id" bigint DEFAULT 0,
  "dept_id" bigint DEFAULT NULL,
  "user_id" bigint DEFAULT NULL,
  "tree_name" varchar(255) DEFAULT NULL,
  "version" integer DEFAULT 0,
  "create_dept" bigint DEFAULT NULL,
  "create_time" timestamp DEFAULT NULL,
  "create_by" bigint DEFAULT NULL,
  "update_time" timestamp DEFAULT NULL,
  "update_by" bigint DEFAULT NULL,
  "del_flag" integer DEFAULT 0,
  PRIMARY KEY ("id")
);
COMMENT ON TABLE "test_tree" IS '测试树表';
COMMENT ON COLUMN "test_tree"."id" IS '主键';
COMMENT ON COLUMN "test_tree"."parent_id" IS '父id';
COMMENT ON COLUMN "test_tree"."dept_id" IS '部门id';
COMMENT ON COLUMN "test_tree"."user_id" IS '用户id';
COMMENT ON COLUMN "test_tree"."tree_name" IS '值';
COMMENT ON COLUMN "test_tree"."version" IS '版本';
COMMENT ON COLUMN "test_tree"."create_dept" IS '创建部门';
COMMENT ON COLUMN "test_tree"."create_time" IS '创建时间';
COMMENT ON COLUMN "test_tree"."create_by" IS '创建人';
COMMENT ON COLUMN "test_tree"."update_time" IS '更新时间';
COMMENT ON COLUMN "test_tree"."update_by" IS '更新人';
COMMENT ON COLUMN "test_tree"."del_flag" IS '删除标志';
CREATE TABLE "undo_log" (
  "branch_id" bigint NOT NULL,
  "xid" varchar(100) NOT NULL,
  "context" varchar(128) NOT NULL,
  "rollback_info" bytea NOT NULL,
  "log_status" integer NOT NULL,
  "log_created" timestamp(6) NOT NULL,
  "log_modified" timestamp(6) NOT NULL
);
COMMENT ON TABLE "undo_log" IS 'AT transaction mode undo table';
COMMENT ON COLUMN "undo_log"."branch_id" IS 'branch transaction id';
COMMENT ON COLUMN "undo_log"."xid" IS 'global transaction id';
COMMENT ON COLUMN "undo_log"."context" IS 'undo_log context,such as serialization';
COMMENT ON COLUMN "undo_log"."rollback_info" IS 'rollback info';
COMMENT ON COLUMN "undo_log"."log_status" IS '0:normal status,1:defense status';
COMMENT ON COLUMN "undo_log"."log_created" IS 'create datetime';
COMMENT ON COLUMN "undo_log"."log_modified" IS 'modify datetime';
CREATE UNIQUE INDEX "ux_undo_log" ON "undo_log" ("xid", "branch_id");
COMMIT;

-- 3. ON UPDATE timestamp triggers
DROP FUNCTION IF EXISTS "update_timestamp"() CASCADE;
CREATE FUNCTION "update_timestamp"() RETURNS TRIGGER AS $$
BEGIN
    NEW."update_dt" := CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP FUNCTION IF EXISTS "update_timestamp_updated"() CASCADE;
CREATE FUNCTION "update_timestamp_updated"() RETURNS TRIGGER AS $$
BEGIN
    NEW."updated_dt" := CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP FUNCTION IF EXISTS "update_timestamp_updated_at"() CASCADE;
CREATE FUNCTION "update_timestamp_updated_at"() RETURNS TRIGGER AS $$
BEGIN
    NEW."updated_at" := CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP FUNCTION IF EXISTS "folypay_set_lock_until"() CASCADE;
CREATE FUNCTION "folypay_set_lock_until"() RETURNS TRIGGER AS $$
BEGIN
    NEW."lock_until" := CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER "trg_sai_agent_update_dt" BEFORE UPDATE ON "sai_agent"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_agent_conversation_update_dt" BEFORE UPDATE ON "sai_agent_conversation"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_agent_usage_stat_update_dt" BEFORE UPDATE ON "sai_agent_usage_stat"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_app_update_dt" BEFORE UPDATE ON "sai_app"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_client_node_update_dt" BEFORE UPDATE ON "sai_client_node"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_mcp_server_update_dt" BEFORE UPDATE ON "sai_mcp_server"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_model_config_updated_dt" BEFORE UPDATE ON "sai_model_config"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp_updated"();
CREATE TRIGGER "trg_sai_model_provider_updated_dt" BEFORE UPDATE ON "sai_model_provider"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp_updated"();
CREATE TRIGGER "trg_sai_model_usage_stat_updated_dt" BEFORE UPDATE ON "sai_model_usage_stat"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp_updated"();
CREATE TRIGGER "trg_sai_openapi_user_update_dt" BEFORE UPDATE ON "sai_openapi_user"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_rag_update_dt" BEFORE UPDATE ON "sai_rag"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_rag_chunk_update_dt" BEFORE UPDATE ON "sai_rag_chunk"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_rag_document_update_dt" BEFORE UPDATE ON "sai_rag_document"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_rag_document_image_update_dt" BEFORE UPDATE ON "sai_rag_document_image"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_resource_update_dt" BEFORE UPDATE ON "sai_resource"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_skill_update_dt" BEFORE UPDATE ON "sai_skill"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_skill_file_updated_at" BEFORE UPDATE ON "sai_skill_file"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp_updated_at"();
CREATE TRIGGER "trg_sai_store_instance_update_dt" BEFORE UPDATE ON "sai_store_instance"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sai_user_update_dt" BEFORE UPDATE ON "sai_user"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_distributed_lock_lock_until" BEFORE UPDATE ON "sj_distributed_lock"
FOR EACH ROW EXECUTE FUNCTION "folypay_set_lock_until"();
CREATE TRIGGER "trg_sj_group_config_update_dt" BEFORE UPDATE ON "sj_group_config"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_job_update_dt" BEFORE UPDATE ON "sj_job"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_job_executor_update_dt" BEFORE UPDATE ON "sj_job_executor"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_job_summary_update_dt" BEFORE UPDATE ON "sj_job_summary"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_job_task_update_dt" BEFORE UPDATE ON "sj_job_task"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_job_task_batch_update_dt" BEFORE UPDATE ON "sj_job_task_batch"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_namespace_update_dt" BEFORE UPDATE ON "sj_namespace"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_notify_config_update_dt" BEFORE UPDATE ON "sj_notify_config"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_notify_recipient_update_dt" BEFORE UPDATE ON "sj_notify_recipient"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_retry_update_dt" BEFORE UPDATE ON "sj_retry"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_retry_scene_config_update_dt" BEFORE UPDATE ON "sj_retry_scene_config"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_retry_summary_update_dt" BEFORE UPDATE ON "sj_retry_summary"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_retry_task_update_dt" BEFORE UPDATE ON "sj_retry_task"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_server_node_update_dt" BEFORE UPDATE ON "sj_server_node"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_system_user_update_dt" BEFORE UPDATE ON "sj_system_user"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_system_user_permission_update_dt" BEFORE UPDATE ON "sj_system_user_permission"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_workflow_update_dt" BEFORE UPDATE ON "sj_workflow"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_workflow_node_update_dt" BEFORE UPDATE ON "sj_workflow_node"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();
CREATE TRIGGER "trg_sj_workflow_task_batch_update_dt" BEFORE UPDATE ON "sj_workflow_task_batch"
FOR EACH ROW EXECUTE FUNCTION "update_timestamp"();

-- 4. Official initialization data (system only; no test records)
-- sys_dept (10 official rows)
INSERT INTO "sys_dept" ("dept_id", "parent_id", "ancestors", "dept_name", "dept_category", "order_num", "leader", "phone", "email", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1761000000000000100, 0, '0', 'XXX科技', NULL, 0, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO "sys_dept" ("dept_id", "parent_id", "ancestors", "dept_name", "dept_category", "order_num", "leader", "phone", "email", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1761000000000000101, 1761000000000000100, '0,1761000000000000100', '深圳总公司', NULL, 1, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO "sys_dept" ("dept_id", "parent_id", "ancestors", "dept_name", "dept_category", "order_num", "leader", "phone", "email", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1761000000000000102, 1761000000000000100, '0,1761000000000000100', '长沙分公司', NULL, 2, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO "sys_dept" ("dept_id", "parent_id", "ancestors", "dept_name", "dept_category", "order_num", "leader", "phone", "email", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1761000000000000103, 1761000000000000101, '0,1761000000000000100,1761000000000000101', '研发部门', NULL, 1, 1761100000000000001, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO "sys_dept" ("dept_id", "parent_id", "ancestors", "dept_name", "dept_category", "order_num", "leader", "phone", "email", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1761000000000000104, 1761000000000000101, '0,1761000000000000100,1761000000000000101', '市场部门', NULL, 2, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO "sys_dept" ("dept_id", "parent_id", "ancestors", "dept_name", "dept_category", "order_num", "leader", "phone", "email", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1761000000000000105, 1761000000000000101, '0,1761000000000000100,1761000000000000101', '测试部门', NULL, 3, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO "sys_dept" ("dept_id", "parent_id", "ancestors", "dept_name", "dept_category", "order_num", "leader", "phone", "email", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1761000000000000106, 1761000000000000101, '0,1761000000000000100,1761000000000000101', '财务部门', NULL, 4, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO "sys_dept" ("dept_id", "parent_id", "ancestors", "dept_name", "dept_category", "order_num", "leader", "phone", "email", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1761000000000000107, 1761000000000000101, '0,1761000000000000100,1761000000000000101', '运维部门', NULL, 5, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO "sys_dept" ("dept_id", "parent_id", "ancestors", "dept_name", "dept_category", "order_num", "leader", "phone", "email", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1761000000000000108, 1761000000000000102, '0,1761000000000000100,1761000000000000102', '市场部门', NULL, 1, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO "sys_dept" ("dept_id", "parent_id", "ancestors", "dept_name", "dept_category", "order_num", "leader", "phone", "email", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1761000000000000109, 1761000000000000102, '0,1761000000000000100,1761000000000000102', '财务部门', NULL, 2, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);

-- sys_post (4 official rows)
INSERT INTO "sys_post" ("post_id", "dept_id", "post_code", "post_category", "post_name", "post_sort", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761200000000000001, 1761000000000000103, 'ceo', NULL, '董事长', 1, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_post" ("post_id", "dept_id", "post_code", "post_category", "post_name", "post_sort", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761200000000000002, 1761000000000000100, 'se', NULL, '项目经理', 2, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_post" ("post_id", "dept_id", "post_code", "post_category", "post_name", "post_sort", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761200000000000003, 1761000000000000100, 'hr', NULL, '人力资源', 3, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_post" ("post_id", "dept_id", "post_code", "post_category", "post_name", "post_sort", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761200000000000004, 1761000000000000100, 'user', NULL, '普通员工', 4, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');

-- sys_user (3 official rows)
INSERT INTO "sys_user" ("user_id", "dept_id", "user_name", "nick_name", "user_type", "email", "phone_number", "gender", "avatar", "password", "status", "del_flag", "login_ip", "login_date", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761100000000000001, 1761000000000000103, 'admin', '疯狂的狮子Li', 'sys_user', 'crazyLionLi@163.com', '15888888888', '1', NULL, '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '0', '0', '127.0.0.1', '2026-12-21 11:13:12', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '管理员');
INSERT INTO "sys_user" ("user_id", "dept_id", "user_name", "nick_name", "user_type", "email", "phone_number", "gender", "avatar", "password", "status", "del_flag", "login_ip", "login_date", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761100000000000003, 1761000000000000108, 'test', '本部门及以下 密码666666', 'sys_user', '', '', '0', NULL, '$2a$10$b8yUzN0C71sbz.PhNOCgJe.Tu1yWC3RNrTyjSQ8p1W0.aaUXUJ.Ne', '0', '0', '127.0.0.1', '2026-12-21 11:13:12', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', 1761100000000000003, '2026-12-21 11:13:12', NULL);
INSERT INTO "sys_user" ("user_id", "dept_id", "user_name", "nick_name", "user_type", "email", "phone_number", "gender", "avatar", "password", "status", "del_flag", "login_ip", "login_date", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761100000000000004, 1761000000000000102, 'test1', '仅本人 密码666666', 'sys_user', '', '', '0', NULL, '$2a$10$b8yUzN0C71sbz.PhNOCgJe.Tu1yWC3RNrTyjSQ8p1W0.aaUXUJ.Ne', '0', '0', '127.0.0.1', '2026-12-21 11:13:12', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', 1761100000000000004, '2026-12-21 11:13:12', NULL);

-- sys_role (3 official rows)
INSERT INTO "sys_role" ("role_id", "role_name", "role_key", "role_sort", "data_scope", "menu_check_strictly", "dept_check_strictly", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761300000000000001, '超级管理员', 'superadmin', 1, '1', 1, 1, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '超级管理员');
INSERT INTO "sys_role" ("role_id", "role_name", "role_key", "role_sort", "data_scope", "menu_check_strictly", "dept_check_strictly", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761300000000000003, '本部门及以下', 'test1', 3, '4', 1, 1, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_role" ("role_id", "role_name", "role_key", "role_sort", "data_scope", "menu_check_strictly", "dept_check_strictly", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761300000000000004, '仅本人', 'test2', 4, '5', 1, 1, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');

-- sys_menu (292 official rows)
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000001, '系统管理', 0, 1, 'system', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'system', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '系统管理目录');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000002, '系统监控', 0, 3, 'monitor', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'monitor', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '系统监控目录');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000003, '系统工具', 0, 4, 'tool', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'tool', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '系统工具目录');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000004, 'PLUS官网', 0, 9, 'https://gitee.com/dromara/FolyPay-Cloud-Plus', NULL, '', 'Y', 'Y', 'M', '0', '0', '', 'guide', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, 'FolyPay-Vue-Plus官网地址');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000005, '测试菜单', 0, 5, 'demo', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'star', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '测试菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000100, '用户管理', 1761400000000000001, 1, 'user', 'system/user/index', '', 'N', 'Y', 'C', '0', '0', 'system:user:list', 'user', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '用户管理菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000101, '角色管理', 1761400000000000001, 2, 'role', 'system/role/index', '', 'N', 'Y', 'C', '0', '0', 'system:role:list', 'peoples', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '角色管理菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000102, '菜单管理', 1761400000000000001, 3, 'menu', 'system/menu/index', '', 'N', 'Y', 'C', '0', '0', 'system:menu:list', 'tree-table', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '菜单管理菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000103, '部门管理', 1761400000000000001, 4, 'dept', 'system/dept/index', '', 'N', 'Y', 'C', '0', '0', 'system:dept:list', 'tree', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '部门管理菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000104, '岗位管理', 1761400000000000001, 5, 'post', 'system/post/index', '', 'N', 'Y', 'C', '0', '0', 'system:post:list', 'post', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '岗位管理菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000105, '字典管理', 1761400000000000001, 6, 'dict', 'system/dict/index', '', 'N', 'Y', 'C', '0', '0', 'system:dict:list', 'dict', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '字典管理菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000106, '参数设置', 1761400000000000001, 7, 'config', 'system/config/index', '', 'N', 'Y', 'C', '0', '0', 'system:config:list', 'edit', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '参数设置菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000107, '通知公告', 1761400000000000001, 8, 'notice', 'system/notice/index', '', 'N', 'Y', 'C', '0', '0', 'system:notice:list', 'message', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '通知公告菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000108, '日志管理', 1761400000000000001, 9, 'log', '', '', 'N', 'Y', 'M', '0', '0', '', 'log', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '日志管理菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000109, '在线用户', 1761400000000000002, 1, 'online', 'monitor/online/index', '', 'N', 'Y', 'C', '0', '0', 'monitor:online:list', 'online', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '在线用户菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000110, 'SnailJob控制台', 1761400000000000002, 2, 'http://localhost:8800/snail-job', '', '', 'Y', 'Y', 'C', '0', '0', 'monitor:job:list', 'job', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, 'SJ定时任务菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000112, 'Nacos控制台', 1761400000000000002, 4, 'http://localhost:18080', '', '', 'Y', 'Y', 'C', '0', '0', 'monitor:nacos:list', 'nacos', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '服务治理菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000113, '缓存监控', 1761400000000000002, 5, 'cache', 'monitor/cache/index', '', 'N', 'Y', 'C', '0', '0', 'monitor:cache:list', 'redis', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '缓存监控菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000114, 'Admin控制台', 1761400000000000002, 5, 'http://localhost:9100/login', '', '', 'Y', 'Y', 'C', '0', '0', 'monitor:server:list', 'server', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '服务监控菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000115, '代码生成', 1761400000000000003, 2, 'gen', 'tool/gen/index', '', 'N', 'Y', 'C', '0', '0', 'tool:gen:list', 'code', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '代码生成菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000116, '修改生成配置', 1761400000000000003, 2, 'gen-edit/index/:tableId', 'tool/gen/editTable', '', 'N', 'N', 'C', '1', '0', 'tool:gen:edit', '#', '/tool/gen', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000118, '文件管理', 1761400000000000001, 10, 'oss', 'system/oss/index', '', 'N', 'Y', 'C', '0', '0', 'system:oss:list', 'upload', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '文件管理菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000121, 'AI控制台', 1761400000000000002, 7, 'http://localhost:8900/snail-ai', '', '', 'Y', 'Y', 'C', '0', '0', 'monitor:snailai:list', 'checkbox', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, 'AI控制台菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000123, '客户端管理', 1761400000000000001, 11, 'client', 'system/client/index', '', 'N', 'Y', 'C', '0', '0', 'system:client:list', 'international', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '客户端管理菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000130, '分配用户', 1761400000000000001, 2, 'role-auth/user/:roleId', 'system/role/authUser', '', 'N', 'N', 'C', '1', '0', 'system:role:edit', '#', '/system/role', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000131, '分配角色', 1761400000000000001, 1, 'user-auth/role/:userId', 'system/user/authRole', '', 'N', 'N', 'C', '1', '0', 'system:user:edit', '#', '/system/user', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000133, '文件配置管理', 1761400000000000001, 10, 'oss-config/index', 'system/oss/config', '', 'N', 'N', 'C', '1', '0', 'system:ossConfig:list', '#', '/system/oss', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000500, '操作日志', 1761400000000000108, 1, 'operlog', 'monitor/operlog/index', '', 'N', 'Y', 'C', '0', '0', 'monitor:operlog:list', 'form', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '操作日志菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000000501, '登录日志', 1761400000000000108, 2, 'logininfo', 'monitor/logininfo/index', '', 'N', 'Y', 'C', '0', '0', 'monitor:logininfo:list', 'logininfo', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '登录日志菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001001, '用户查询', 1761400000000000100, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001002, '用户新增', 1761400000000000100, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001003, '用户修改', 1761400000000000100, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001004, '用户删除', 1761400000000000100, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001005, '用户导出', 1761400000000000100, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001006, '用户导入', 1761400000000000100, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:import', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001007, '重置密码', 1761400000000000100, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:resetPwd', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001008, '角色查询', 1761400000000000101, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:role:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001009, '角色新增', 1761400000000000101, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:role:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001010, '角色修改', 1761400000000000101, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:role:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001011, '角色删除', 1761400000000000101, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:role:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001012, '角色导出', 1761400000000000101, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:role:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001013, '菜单查询', 1761400000000000102, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:menu:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001014, '菜单新增', 1761400000000000102, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:menu:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001015, '菜单修改', 1761400000000000102, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:menu:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001016, '菜单删除', 1761400000000000102, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:menu:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001017, '部门查询', 1761400000000000103, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:dept:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001018, '部门新增', 1761400000000000103, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:dept:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001019, '部门修改', 1761400000000000103, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:dept:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001020, '部门删除', 1761400000000000103, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:dept:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001021, '岗位查询', 1761400000000000104, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:post:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001022, '岗位新增', 1761400000000000104, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:post:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001023, '岗位修改', 1761400000000000104, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:post:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001024, '岗位删除', 1761400000000000104, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:post:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001025, '岗位导出', 1761400000000000104, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:post:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001026, '字典查询', 1761400000000000105, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:dict:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001027, '字典新增', 1761400000000000105, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:dict:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001028, '字典修改', 1761400000000000105, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:dict:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001029, '字典删除', 1761400000000000105, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:dict:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001030, '字典导出', 1761400000000000105, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:dict:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001031, '参数查询', 1761400000000000106, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:config:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001032, '参数新增', 1761400000000000106, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:config:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001033, '参数修改', 1761400000000000106, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:config:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001034, '参数删除', 1761400000000000106, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:config:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001035, '参数导出', 1761400000000000106, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:config:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001036, '公告查询', 1761400000000000107, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:notice:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001037, '公告新增', 1761400000000000107, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:notice:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001038, '公告修改', 1761400000000000107, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:notice:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001039, '公告删除', 1761400000000000107, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:notice:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001040, '操作查询', 1761400000000000500, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:operlog:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001041, '操作删除', 1761400000000000500, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:operlog:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001042, '日志导出', 1761400000000000500, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:operlog:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001043, '登录查询', 1761400000000000501, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:logininfo:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001044, '登录删除', 1761400000000000501, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:logininfo:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001045, '日志导出', 1761400000000000501, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:logininfo:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001046, '在线查询', 1761400000000000109, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:online:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001047, '批量强退', 1761400000000000109, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:online:batchLogout', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001048, '单条强退', 1761400000000000109, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:online:forceLogout', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001050, '账户解锁', 1761400000000000501, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:logininfo:unlock', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001055, '生成查询', 1761400000000000115, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001056, '生成修改', 1761400000000000115, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001057, '生成删除', 1761400000000000115, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001058, '导入代码', 1761400000000000115, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:import', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001059, '预览代码', 1761400000000000115, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:preview', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001060, '生成代码', 1761400000000000115, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:code', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001061, '客户端管理查询', 1761400000000000123, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:client:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001062, '客户端管理新增', 1761400000000000123, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:client:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001063, '客户端管理修改', 1761400000000000123, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:client:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001064, '客户端管理删除', 1761400000000000123, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:client:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001065, '客户端管理导出', 1761400000000000123, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:client:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001500, '测试单表', 1761400000000000005, 1, 'demo', 'demo/demo/index', '', 'N', 'Y', 'C', '0', '0', 'demo:demo:list', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '测试单表菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001501, '测试单表查询', 1761400000000001500, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:demo:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001502, '测试单表新增', 1761400000000001500, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:demo:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001503, '测试单表修改', 1761400000000001500, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:demo:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001504, '测试单表删除', 1761400000000001500, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:demo:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001505, '测试单表导出', 1761400000000001500, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:demo:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001506, '测试树表', 1761400000000000005, 1, 'tree', 'demo/tree/index', '', 'N', 'Y', 'C', '0', '0', 'demo:tree:list', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '测试树表菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001507, '测试树表查询', 1761400000000001506, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:tree:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001508, '测试树表新增', 1761400000000001506, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:tree:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001509, '测试树表修改', 1761400000000001506, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:tree:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001510, '测试树表删除', 1761400000000001506, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:tree:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001511, '测试树表导出', 1761400000000001506, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:tree:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001600, '文件查询', 1761400000000000118, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:oss:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001601, '文件上传', 1761400000000000118, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:oss:upload', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001602, '文件下载', 1761400000000000118, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:oss:download', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001603, '文件删除', 1761400000000000118, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:oss:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001620, '配置列表', 1761400000000000118, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:ossConfig:list', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001621, '配置添加', 1761400000000000118, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:ossConfig:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001622, '配置编辑', 1761400000000000118, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:ossConfig:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000001623, '配置删除', 1761400000000000118, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:ossConfig:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011616, '工作流', 0, 6, 'workflow', '', '', 'N', 'Y', 'M', '0', '0', '', 'workflow', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011618, '我的任务', 0, 7, 'task', '', '', 'N', 'Y', 'M', '0', '0', '', 'my-task', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011619, '我的待办', 1761400000000011618, 2, 'taskWaiting', 'workflow/task/taskWaiting', '', 'N', 'N', 'C', '0', '0', '', 'waiting', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011620, '流程定义', 1761400000000011616, 3, 'processDefinition', 'workflow/processDefinition/index', '', 'N', 'N', 'C', '0', '0', 'workflow:definition:list', 'process-definition', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011621, '流程实例', 1761400000000011630, 1, 'processInstance', 'workflow/processInstance/index', '', 'N', 'N', 'C', '0', '0', 'workflow:instance:list', 'tree-table', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011622, '流程分类', 1761400000000011616, 1, 'category', 'workflow/category/index', '', 'N', 'Y', 'C', '0', '0', 'workflow:category:list', 'category', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011623, '流程分类查询', 1761400000000011622, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:category:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011624, '流程分类新增', 1761400000000011622, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:category:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011625, '流程分类修改', 1761400000000011622, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:category:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011626, '流程分类删除', 1761400000000011622, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:category:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011627, '流程分类导出', 1761400000000011622, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:category:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011629, '我发起的', 1761400000000011618, 1, 'myDocument', 'workflow/task/myDocument', '', 'N', 'N', 'C', '0', '0', 'workflow:instance:currentList', 'guide', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011630, '流程监控', 1761400000000011616, 4, 'processMonitor', '', '', 'N', 'Y', 'M', '0', '0', '', 'monitor', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011631, '待办任务', 1761400000000011630, 2, 'allTaskWaiting', 'workflow/task/allTaskWaiting', '', 'N', 'N', 'C', '0', '0', 'workflow:task:list', 'waiting', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011632, '我的已办', 1761400000000011618, 3, 'taskFinish', 'workflow/task/taskFinish', '', 'N', 'N', 'C', '0', '0', '', 'finish', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011633, '我的抄送', 1761400000000011618, 4, 'taskCopyList', 'workflow/task/taskCopyList', '', 'N', 'N', 'C', '0', '0', '', 'my-copy', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011638, '请假申请', 1761400000000000005, 1, 'leave', 'workflow/leave/index', '', 'N', 'Y', 'C', '0', '0', 'workflow:leave:list', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '请假申请菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011639, '请假申请查询', 1761400000000011638, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:leave:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011640, '请假申请新增', 1761400000000011638, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:leave:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011641, '请假申请修改', 1761400000000011638, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:leave:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011642, '请假申请删除', 1761400000000011638, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:leave:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011643, '请假申请导出', 1761400000000011638, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:leave:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011644, '流程定义查询', 1761400000000011620, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011645, '流程定义新增', 1761400000000011620, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011646, '流程定义修改', 1761400000000011620, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011647, '流程定义删除', 1761400000000011620, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011648, '流程定义导出', 1761400000000011620, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011649, '流程定义导入', 1761400000000011620, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:import', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011650, '流程定义发布/取消发布', 1761400000000011620, 7, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:publish', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011651, '流程定义复制', 1761400000000011620, 8, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:copy', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011652, '流程定义激活/挂起', 1761400000000011620, 9, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:active', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011653, '流程实例查询', 1761400000000011621, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011654, '流程变量查询', 1761400000000011621, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:variableQuery', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011655, '流程变量修改', 1761400000000011621, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:variable', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011656, '流程实例激活/挂起', 1761400000000011621, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:active', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011657, '流程实例删除', 1761400000000011621, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011658, '流程实例作废', 1761400000000011621, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:invalid', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011659, '流程实例撤销', 1761400000000011621, 7, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:cancel', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011660, '待办任务修改', 1761400000000011631, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:task:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011700, '流程设计', 1761400000000011616, 5, 'design/index', 'workflow/processDefinition/design', '', 'N', 'N', 'C', '1', '0', 'workflow:leave:edit', '#', '/workflow/processDefinition', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011701, '请假申请', 1761400000000011616, 6, 'leaveEdit/index', 'workflow/leave/leaveEdit', '', 'N', 'N', 'C', '1', '0', 'workflow:leave:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011801, '流程表达式', 1761400000000011616, 2, 'spel', 'workflow/spel/index', '', 'N', 'Y', 'C', '0', '0', 'workflow:spel:list', 'input', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', 1761100000000000001, '2026-12-21 11:13:13', '流程达式定义菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011802, '流程达式定义查询', 1761400000000011801, 1, '#', '', NULL, 'N', 'Y', 'F', '0', '0', 'workflow:spel:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011803, '流程达式定义新增', 1761400000000011801, 2, '#', '', NULL, 'N', 'Y', 'F', '0', '0', 'workflow:spel:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011804, '流程达式定义修改', 1761400000000011801, 3, '#', '', NULL, 'N', 'Y', 'F', '0', '0', 'workflow:spel:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011805, '流程达式定义删除', 1761400000000011801, 4, '#', '', NULL, 'N', 'Y', 'F', '0', '0', 'workflow:spel:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011806, '流程达式定义导出', 1761400000000011801, 5, '#', '', NULL, 'N', 'Y', 'F', '0', '0', 'workflow:spel:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011901, '定时任务', 1761400000000011630, 3, 'timer', 'workflow/timer/index', '', 'N', 'N', 'C', '0', '0', 'workflow:eventWait:list', 'time', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '定时任务与事件等待监控菜单');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011902, '定时任务查询', 1761400000000011901, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:eventWait:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761400000000011903, '定时任务手动补发', 1761400000000011901, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:eventWait:trigger', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000001, '商城管理', 0, 2, 'mall', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'shopping', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城管理目录');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000010, '商品分类', 1762500000000000001, 1, 'category', 'mall/category/index', '', 'N', 'N', 'C', '0', '0', 'mall:category:list', 'tree-table', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000011, '分类查询', 1762500000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000012, '分类新增', 1762500000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000013, '分类修改', 1762500000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000014, '分类删除', 1762500000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000020, '商品', 1762500000000000001, 2, 'goods', 'mall/goods/index', '', 'N', 'N', 'C', '0', '0', 'mall:goods:list', 'list', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000021, '商品查询', 1762500000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000022, '商品新增', 1762500000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000023, '商品修改', 1762500000000000020, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000024, '商品删除', 1762500000000000020, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000030, '轮播图', 1762500000000000001, 3, 'banner', 'mall/banner/index', '', 'N', 'N', 'C', '0', '0', 'mall:banner:list', 'form', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000031, '轮播图查询', 1762500000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000032, '轮播图新增', 1762500000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000033, '轮播图修改', 1762500000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000034, '轮播图删除', 1762500000000000030, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000040, '促销活动', 1762500000000000001, 4, 'promotion', 'mall/promotion/index', '', 'N', 'N', 'C', '0', '0', 'mall:promotion:list', 'star', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000041, '促销活动查询', 1762500000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000042, '促销活动新增', 1762500000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000043, '促销活动修改', 1762500000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000044, '促销活动删除', 1762500000000000040, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000050, '门店', 1762500000000000001, 5, 'store', 'mall/store/index', '', 'N', 'N', 'C', '0', '0', 'mall:store:list', 'company', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000051, '门店查询', 1762500000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000052, '门店新增', 1762500000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000053, '门店修改', 1762500000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000054, '门店删除', 1762500000000000050, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000060, '订单', 1762500000000000001, 6, 'order', 'mall/order/index', '', 'N', 'N', 'C', '0', '0', 'mall:order:list', 'money', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000061, '订单查询', 1762500000000000060, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000062, '订单完成', 1762500000000000060, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:complete', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000063, '订单取消', 1762500000000000060, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:cancel', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000064, '影像查询', 1762500000000000060, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:evidence:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '订单影像独立查询授权并记录访问日志');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000001, '风险管理', 0, 8, 'risk', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'lock', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险决策平台目录');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000010, '风险决策', 1762900000000000001, 1, 'decision', 'risk/decision/index', '', 'N', 'N', 'C', '0', '0', 'risk:decision:list', 'documentation', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险决策查询与证据入口');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000011, '决策查询', 1762900000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000012, '决策回放', 1762900000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:replay', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '使用原快照及制品执行确定性回放');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000013, '敏感证据查看', 1762900000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:evidence', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '敏感证据独立授权并记录访问审计');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000014, '决策导出', 1762900000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000020, '策略管理', 1762900000000000001, 2, 'strategy', 'risk/strategy/index', '', 'N', 'N', 'C', '0', '0', 'risk:strategy:list', 'tree-table', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '策略版本与发布管理');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000021, '策略查询', 1762900000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000022, '策略新增', 1762900000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000023, '策略修改', 1762900000000000020, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000024, '策略删除', 1762900000000000020, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000025, '策略发布', 1762900000000000020, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:publish', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '发布前必须完成静态校验、回归及审批');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000026, '发布审批', 1762900000000000020, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:approve', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000027, '灰度配置', 1762900000000000020, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:gray', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000028, '发布回滚', 1762900000000000020, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:rollback', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '通过新增发布记录回滚,不删除历史制品');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000030, '变量管理', 1762900000000000001, 3, 'variable', 'risk/variable/index', '', 'N', 'N', 'C', '0', '0', 'risk:variable:list', 'edit', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '变量定义、版本、血缘及变量集管理');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000031, '变量查询', 1762900000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000032, '变量新增', 1762900000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000033, '变量修改', 1762900000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000034, '变量删除', 1762900000000000030, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000035, '变量发布', 1762900000000000030, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:publish', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '发布前必须完成依赖、时点及离在线校验');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000036, '变量导出', 1762900000000000030, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000040, '模型管理', 1762900000000000001, 4, 'model', 'risk/model/index', '', 'N', 'N', 'C', '0', '0', 'risk:model:list', 'chart', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '模型、版本、验证、部署与退役管理');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000041, '模型查询', 1762900000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000042, '模型新增', 1762900000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000043, '模型修改', 1762900000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000044, '模型删除', 1762900000000000040, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000045, '模型部署', 1762900000000000040, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:deploy', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '独立验证、制品哈希及部署审批通过后授权');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000046, '模型退役', 1762900000000000040, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:retire', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '退役保留历史版本、制品和调用证据');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000050, '人工复审', 1762900000000000001, 5, 'review', 'risk/review/index', '', 'N', 'N', 'C', '0', '0', 'risk:review:list', 'peoples', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '人工复审、双人复核及补件管理');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000051, '复审查询', 1762900000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000052, '任务领取', 1762900000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:claim', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000053, '任务分派', 1762900000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:assign', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000054, '复审提交', 1762900000000000050, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:submit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000055, '双人复核', 1762900000000000050, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:secondReview', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '复核人与复审人须满足岗位分离');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000056, '人工推翻', 1762900000000000050, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:override', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '合规硬限制不得通过此权限推翻');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000057, '补件处理', 1762900000000000050, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:supplement', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000058, '任务关闭', 1762900000000000050, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:close', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000060, '风险预警', 1762900000000000001, 6, 'alert', 'risk/alert/index', '', 'N', 'N', 'C', '0', '0', 'risk:alert:list', 'message', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '贷后预警与处置闭环');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000061, '预警查询', 1762900000000000060, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000062, '预警升级', 1762900000000000060, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:escalate', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000063, '预警降级', 1762900000000000060, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:downgrade', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000064, '预警关闭', 1762900000000000060, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:close', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000065, '处置发起', 1762900000000000060, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:action', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, 'risk仅发起建议或批准动作,credit执行信贷副作用');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000066, '处置重试', 1762900000000000060, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:retry', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '重试必须沿用原actionRequestId');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000070, '风险名单', 1762900000000000001, 7, 'list', 'risk/list/index', '', 'N', 'N', 'C', '0', '0', 'risk:list:list', 'list', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '黑灰白名单管理');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000071, '名单查询', 1762900000000000070, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000072, '名单新增', 1762900000000000070, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000073, '名单修改', 1762900000000000070, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000074, '名单删除', 1762900000000000070, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000075, '名单导出', 1762900000000000070, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000001, '信贷运营', 0, 7, 'credit', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'money', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '信贷管理运营工作区');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000010, '产品管理', 1763300000000000001, 1, 'product', 'credit/product/index', '', 'N', 'N', 'C', '0', '0', 'credit:product:list', 'goods', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '信贷产品配置与版本生命周期');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000011, '产品查询', 1763300000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000012, '产品新增', 1763300000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:add', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000013, '产品编辑', 1763300000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:edit', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '含草稿编辑、上架、下架');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000014, '产品归档', 1763300000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:archive', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '归档不影响历史合同、借据和审计');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000020, '客户运营', 1763300000000000001, 2, 'customer', 'credit/customer/index', '', 'N', 'N', 'C', '0', '0', 'credit:customer:list', 'peoples', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '自然人主档与各次申请快照');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000021, '客户查询', 1763300000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:customer:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '默认脱敏视图');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000022, '客户敏感详情', 1763300000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:customer:sensitive', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '独立授权原始证件、账号与影像URL，访问留痕');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000030, '进件运营', 1763300000000000001, 3, 'intake', 'credit/intake/index', '', 'N', 'N', 'C', '0', '0', 'credit:intake:list', 'documentation', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '进件报文摘要、双状态、授权及恢复');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000031, '进件查询', 1763300000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:intake:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '仅摘要，不含完整原始报文');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000032, '原始报文查看', 1763300000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:intake:raw', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '敏感原始报文独立授权并记录访问审计');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000033, '进件恢复', 1763300000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:intake:recover', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '按原申请、原请求号恢复，不新建申请');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000040, '授信运营', 1763300000000000001, 4, 'grant', 'credit/grant/index', '', 'N', 'N', 'C', '0', '0', 'credit:grant:apply:list', 'table', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '授信双状态、风险摘要、合同与审批');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000041, '授信查询', 1763300000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000042, '授信审批', 1763300000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:approve', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '通过、拒绝、补件或转人工');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000043, '人工推翻申请', 1763300000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:override:request', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '调整风险建议额度、期限或利率时发起双人复核');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000044, '人工推翻复核', 1763300000000000040, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:override:review', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '复核人与申请人必须不同');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000050, '额度管理', 1763300000000000001, 5, 'line', 'credit/line/index', '', 'N', 'N', 'C', '0', '0', 'credit:grant:line:list', 'chart', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '额度账户、快照、变动流水与命令');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000051, '额度查询', 1763300000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000052, '额度调整申请', 1763300000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:adjust:request', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '发起双人复核，未复核不改变账务');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000053, '额度调整复核', 1763300000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:adjust:review', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '复核人与申请人必须不同，批准后才产生额度流水');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000054, '额度冻结', 1763300000000000050, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:freeze', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000055, '额度解冻', 1763300000000000050, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:unfreeze', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000060, '用信管理', 1763300000000000001, 6, 'loan', 'credit/loan/index', '', 'N', 'N', 'C', '0', '0', 'credit:loan:apply:list', 'form', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '用信申请、借据、放款交易与关联摘要');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000061, '用信查询', 1763300000000000060, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:loan:apply:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000062, '用信审批', 1763300000000000060, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:loan:apply:approve', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000063, '放款', 1763300000000000060, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:loan:apply:disburse', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '审批通过后按原领域交易创建放款，无强制成功');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000070, '还款管理', 1763300000000000001, 7, 'repayment', 'credit/repayment/index', '', 'N', 'N', 'C', '0', '0', 'credit:repay:apply:list', 'money', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '还款计划、申请、扣款、核销与支付流水');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000071, '还款申请查询', 1763300000000000070, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:apply:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000072, '还款计划查询', 1763300000000000070, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:schedule:list', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000073, '还款流水查询', 1763300000000000070, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:record:list', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000075, '还款扣款', 1763300000000000070, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:apply:deduct', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000076, '还款核销恢复', 1763300000000000070, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:apply:verify', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '仅核销未核销/可恢复申请，不提供强制平账');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000080, '催收管理', 1763300000000000001, 8, 'collection', 'credit/collection/index', '', 'N', 'N', 'C', '0', '0', 'credit:collection:list', 'message', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '逾期队列、领取、跟进记录与附件时间线');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000081, '催收查询', 1763300000000000080, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000082, '案件领取', 1763300000000000080, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:claim', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '并发领取只有一个有效结果');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000083, '催收登记', 1763300000000000080, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:add', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '仅追加记录，不表示供应商发送成功');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000084, '催收附件', 1763300000000000080, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:attachment', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '受控附件读取独立授权并记录访问审计');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000085, '催收分派', 1763300000000000080, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:assign', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '主管按版本条件分派负责人');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000090, '审计中心', 1763300000000000001, 9, 'audit', 'credit/audit/index', '', 'N', 'N', 'C', '0', '0', 'credit:audit:trace', 'documentation', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '获客授信与贷后全链路审计时间线');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000091, '风险证据查看', 1763300000000000090, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:audit:evidence', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '敏感证据独立授权，访问记录审计');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000100, '支付运营', 1763300000000000001, 10, 'payment', 'credit/payment/index', '', 'N', 'N', 'C', '0', '0', 'credit:payment:order:list', 'money', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '支付订单、原交易恢复、对账差异与人工复核');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000101, '支付订单查询', 1763300000000000100, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000102, '支付查单恢复', 1763300000000000100, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:recover', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '仅按原交易查询，不重发资金请求');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000103, '支付指令刷新', 1763300000000000100, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:instruction', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000104, '本地联动重试', 1763300000000000100, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:retry-posting', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '只重试渠道已确认成功交易的本地核销联动');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000105, '对账查询', 1763300000000000100, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:list', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000106, '发起对账', 1763300000000000100, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:run', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000107, '差异人工核对', 1763300000000000100, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:review', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '只记录核对结论，不强制修改金额或状态');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000108, '差异恢复申请', 1763300000000000100, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:recovery:request', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000109, '差异恢复复核', 1763300000000000100, 9, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:recovery:approve', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '申请人与复核人必须不同');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000110, '商城全款收款查询', 1763300000000000100, 10, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:collection:order:list', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-29 22:00:00', NULL, NULL, '只读查询 mall_collection_order');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763300000000000111, '商城收款详情查询', 1763300000000000100, 11, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:collection:order:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-29 22:00:00', NULL, NULL, '只读查询商城收款、订单摘要与退款');

-- sys_dict_type (49 official rows)
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000001, '用户性别', 'sys_user_gender', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:14', NULL, NULL, '用户性别列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000002, '菜单状态', 'sys_show_hide', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:14', NULL, NULL, '菜单状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000003, '系统开关', 'sys_normal_disable', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:14', NULL, NULL, '系统开关列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000006, '系统是否', 'sys_yes_no', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '系统是否列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000007, '通知类型', 'sys_notice_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '通知类型列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000008, '通知状态', 'sys_notice_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '通知状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000009, '操作类型', 'sys_oper_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '操作类型列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000010, '系统状态', 'sys_common_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '登录状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000011, '授权类型', 'sys_grant_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '认证授权类型');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000012, '设备类型', 'sys_device_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '客户端设备类型');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000013, '业务状态', 'wf_business_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '业务状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000014, '表单类型', 'wf_form_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '表单类型列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761500000000000015, '任务状态', 'wf_task_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '任务状态');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000001, '信贷产品类型', 'credit_product_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '信贷产品类型列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000002, '信贷产品状态', 'credit_product_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '信贷产品状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000003, '信贷流程状态', 'credit_process_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '信贷流程状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000004, '授信业务状态', 'credit_grant_biz_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '授信业务状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000005, '额度状态', 'credit_line_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '额度状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000006, '额度变动类型', 'credit_line_change_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '额度变动类型列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000007, '用信业务状态', 'loan_biz_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '用信业务状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000008, '还款方式', 'repay_method', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '还款方式列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000009, '还款渠道', 'repay_channel', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '还款渠道列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000010, '还款计划状态', 'repay_schedule_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '还款计划状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000011, '还款类型', 'repay_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '还款类型列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000012, '客户状态', 'customer_biz_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '客户状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000013, '催收方式', 'collection_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '催收方式列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000014, '授信合同状态', 'credit_contract_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '授信合同状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762000000000000015, '用信合同状态', 'loan_contract_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '用信合同状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762600000000000001, '商城启停状态', 'mall_enable_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城分类/轮播图/促销活动/门店启停状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762600000000000002, '商品上架状态', 'mall_goods_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城商品上架状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762600000000000003, '订单状态', 'mall_order_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城订单状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762600000000000004, '订单支付方式', 'mall_pay_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城订单支付方式列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762600000000000005, '轮播图点击动作', 'mall_banner_target_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城轮播图点击动作列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000001, '风险处理状态', 'risk_process_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险决策处理状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000002, '风险决策场景', 'risk_scene', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险决策场景列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000003, '风险业务结果', 'risk_result', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险业务结果列表,与处理状态分离');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000004, '风险最终标记', 'risk_final_flag', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '仅最终通过或拒绝为最终业务结论');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000005, '风险变量缺失原因', 'risk_missing_reason', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '缺失原因列表,真实零值不属于缺失');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000006, '风险预警状态', 'risk_alert_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '风险预警状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000007, '风险处置类型', 'risk_action_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '实际信贷动作由credit执行');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000008, '风险处置状态', 'risk_action_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '风险处置执行状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000009, '风险发布状态', 'risk_release_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '策略或模型发布状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000010, '风险Outbox状态', 'risk_outbox_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, 'Outbox事件发布状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000011, '风险复审状态', 'risk_review_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '人工复审任务状态列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763000000000000012, '风险变量来源', 'risk_variable_source', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '风险变量来源类型列表');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763310000000000001, '进件恢复状态', 'credit_intake_recovery_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '进件风险处理技术失败时的恢复入口状态');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763310000000000002, '催收案件状态', 'credit_collection_case_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '催收领取案件状态');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763310000000000003, '管理复核状态', 'credit_admin_review_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '高风险命令双人复核状态');
INSERT INTO "sys_dict_type" ("dict_id", "dict_name", "dict_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763310000000000004, '审计事件来源', 'credit_audit_source', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '审计时间线事件真实来源');

-- sys_dict_data (234 official rows)
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000001, 1, '男', '0', 'sys_user_gender', '', '', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '性别男');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000002, 2, '女', '1', 'sys_user_gender', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '性别女');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000003, 3, '未知', '2', 'sys_user_gender', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '性别未知');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000004, 1, '显示', '0', 'sys_show_hide', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '显示菜单');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000005, 2, '隐藏', '1', 'sys_show_hide', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '隐藏菜单');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000006, 1, '正常', '0', 'sys_normal_disable', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '正常状态');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000007, 2, '停用', '1', 'sys_normal_disable', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '停用状态');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000012, 1, '是', 'Y', 'sys_yes_no', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '系统默认是');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000013, 2, '否', 'N', 'sys_yes_no', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '系统默认否');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000014, 1, '通知', '1', 'sys_notice_type', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '通知');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000015, 2, '公告', '2', 'sys_notice_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '公告');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000016, 1, '正常', '0', 'sys_notice_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '正常状态');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000017, 2, '关闭', '1', 'sys_notice_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '关闭状态');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000018, 1, '新增', '1', 'sys_oper_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '新增操作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000019, 2, '修改', '2', 'sys_oper_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '修改操作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000020, 3, '删除', '3', 'sys_oper_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '删除操作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000021, 4, '授权', '4', 'sys_oper_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '授权操作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000022, 5, '导出', '5', 'sys_oper_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '导出操作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000023, 6, '导入', '6', 'sys_oper_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '导入操作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000024, 7, '强退', '7', 'sys_oper_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '强退操作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000025, 8, '生成代码', '8', 'sys_oper_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '生成操作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000026, 9, '清空数据', '9', 'sys_oper_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '清空操作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000027, 1, '成功', '0', 'sys_common_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '正常状态');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000028, 2, '失败', '1', 'sys_common_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '停用状态');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000029, 99, '其他', '0', 'sys_oper_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '其他操作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000030, 0, '密码认证', 'password', 'sys_grant_type', 'el-check-tag', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '密码认证');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000031, 0, '短信认证', 'sms', 'sys_grant_type', 'el-check-tag', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '短信认证');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000032, 0, '邮件认证', 'email', 'sys_grant_type', 'el-check-tag', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '邮件认证');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000033, 0, '小程序认证', 'xcx', 'sys_grant_type', 'el-check-tag', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '小程序认证');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000034, 0, '三方登录认证', 'social', 'sys_grant_type', 'el-check-tag', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '三方登录认证');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000035, 0, 'PC', 'pc', 'sys_device_type', '', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, 'PC');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000036, 0, '安卓', 'android', 'sys_device_type', '', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '安卓');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000037, 0, 'iOS', 'ios', 'sys_device_type', '', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, 'iOS');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000038, 0, '小程序', 'xcx', 'sys_device_type', '', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '小程序');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000039, 1, '已撤销', 'cancel', 'wf_business_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '已撤销');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000040, 2, '草稿', 'draft', 'wf_business_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '草稿');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000041, 3, '待审核', 'waiting', 'wf_business_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '待审核');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000042, 4, '已完成', 'finish', 'wf_business_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '已完成');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000043, 5, '已作废', 'invalid', 'wf_business_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '已作废');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000044, 6, '已退回', 'back', 'wf_business_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '已退回');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000045, 7, '已终止', 'termination', 'wf_business_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '已终止');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000046, 1, '自定义表单', 'static', 'wf_form_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '自定义表单');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000047, 2, '动态表单', 'dynamic', 'wf_form_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '动态表单');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000048, 8, '撤销', 'cancel', 'wf_task_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '撤销');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000049, 2, '通过', 'pass', 'wf_task_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '通过');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000051, 7, '失效', 'invalid', 'wf_task_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '失效');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000052, 5, '退回', 'back', 'wf_task_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '退回');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000056, 4, '抄送', 'copy', 'wf_task_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '抄送');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000060, 1, '待审批', 'pending', 'wf_task_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '待审批');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000061, 3, '自动审批', 'auto_pass', 'wf_task_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '自动审批');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000062, 6, '拿回', 'take_back', 'wf_task_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '拿回');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000063, 8, '重启', 'restart', 'wf_business_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '重启');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000064, 9, '转办', 'transfer', 'wf_task_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '转办');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000065, 10, '委派', 'delegate', 'wf_task_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '委派');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000066, 11, '加签', 'add_signer', 'wf_task_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '加签');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000067, 12, '减签', 'remove_signer', 'wf_task_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '减签');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761600000000000068, 13, '已终止', 'termination', 'wf_task_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '终止归档留痕');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000001, 1, '现金消费贷', 'CASH', 'credit_product_type', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '现金消费贷');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000002, 2, '消费分期', 'INSTALLMENT', 'credit_product_type', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '消费分期');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000003, 3, '个人经营贷', 'BUSINESS', 'credit_product_type', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '个人经营贷');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000004, 1, '草稿', 'DRAFT', 'credit_product_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '草稿');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000005, 2, '上架', 'ON_SHELF', 'credit_product_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '上架');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000006, 3, '下架', 'OFF_SHELF', 'credit_product_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '下架');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000007, 4, '归档', 'ARCHIVED', 'credit_product_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '归档');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000008, 1, '待处理', 'PENDING', 'credit_process_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '待处理');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000009, 2, '处理中', 'PROCESSING', 'credit_process_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '处理中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000010, 3, '处理成功', 'SUCCESS', 'credit_process_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '处理成功');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000011, 4, '处理失败', 'FAIL', 'credit_process_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '处理失败');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000012, 5, '已撤销', 'CANCELED', 'credit_process_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已撤销');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000013, 1, '申请中', 'APPLYING', 'credit_grant_biz_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '申请中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000014, 2, '已拒绝', 'REJECTED', 'credit_grant_biz_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已拒绝');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000015, 3, '已生效', 'EFFECTIVE', 'credit_grant_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已生效');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000016, 4, '已到期', 'EXPIRED', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已到期');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000017, 5, '已失效', 'INVALID', 'credit_grant_biz_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已失效');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000072, 6, '已核准待接受', 'APPROVED_PENDING', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '已核准待接受');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000073, 7, '待签署', 'PENDING_SIGN', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '待签署');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000074, 8, '待加验', 'PENDING_STEP_UP', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '待加验');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000075, 9, '延迟放款', 'DELAYED', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '延迟放款');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000076, 10, '低额试放', 'TRIAL_PENDING', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '低额试放');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000077, 11, '降额核准', 'REDUCED_PENDING', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '降额核准');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000078, 12, '缩期核准', 'SHORTENED_PENDING', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '缩期核准');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000079, 13, '首付调整核准', 'DOWN_PAYMENT_PENDING', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '首付调整核准');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000018, 1, '正常', 'NORMAL', 'credit_line_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '正常');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000019, 2, '冻结', 'FROZEN', 'credit_line_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '冻结');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000020, 3, '到期', 'EXPIRED', 'credit_line_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '到期');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000021, 4, '销户', 'CLOSED', 'credit_line_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '销户');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000022, 1, '占用', 'OCCUPY', 'credit_line_change_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '占用');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000023, 2, '释放', 'RELEASE', 'credit_line_change_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '释放');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000024, 3, '调整', 'ADJUST', 'credit_line_change_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '调整');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000025, 4, '冻结', 'FREEZE', 'credit_line_change_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '冻结');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000026, 5, '解冻', 'UNFREEZE', 'credit_line_change_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '解冻');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000027, 6, '到期', 'EXPIRE', 'credit_line_change_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '到期');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000028, 1, '申请中', 'APPLYING', 'loan_biz_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '申请中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000029, 2, '已拒绝', 'REJECTED', 'loan_biz_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已拒绝');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000030, 3, '待放款', 'TO_DISBURSE', 'loan_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '待放款');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000031, 4, '已放款', 'DISBURSED', 'loan_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已放款');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000032, 5, '还款中', 'REPAYING', 'loan_biz_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '还款中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000033, 6, '已结清', 'SETTLED', 'loan_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已结清');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000034, 7, '已失效', 'INVALID', 'loan_biz_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已失效');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000035, 1, '等额本息', 'EQUAL_INSTALLMENT', 'repay_method', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '等额本息');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000036, 2, '等额本金', 'EQUAL_PRINCIPAL', 'repay_method', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '等额本金');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000037, 3, '先息后本', 'INTEREST_FIRST', 'repay_method', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '先息后本');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000038, 4, '随借随还', 'DAILY', 'repay_method', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '随借随还');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000039, 1, 'SPEI转账', 'SPEI', 'repay_channel', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, 'SPEI转账');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000040, 2, 'OXXO现金', 'OXXO', 'repay_channel', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, 'OXXO现金');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000041, 3, '卡扣', 'CARD', 'repay_channel', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '卡扣');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000042, 4, '自动扣款', 'DOMICILIACION', 'repay_channel', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '自动扣款');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000043, 1, '未到期', 'NOT_DUE', 'repay_schedule_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '未到期');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000044, 2, '待还款', 'DUE', 'repay_schedule_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '待还款');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000045, 3, '部分还款', 'PARTIAL', 'repay_schedule_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '部分还款');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000046, 4, '已还清', 'PAID', 'repay_schedule_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已还清');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000047, 5, '逾期', 'OVERDUE', 'repay_schedule_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '逾期');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000048, 1, '按期还款', 'NORMAL', 'repay_type', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '按期还款');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000049, 2, '部分提前', 'PARTIAL', 'repay_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '部分提前');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000050, 3, '提前结清', 'EARLY', 'repay_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '提前结清');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000051, 4, '逾期还款', 'OVERDUE', 'repay_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '逾期还款');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000052, 1, '潜在', 'POTENTIAL', 'customer_biz_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '潜在');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000053, 2, '正常', 'NORMAL', 'customer_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '正常');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000054, 3, '冻结', 'FROZEN', 'customer_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '冻结');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000055, 4, '黑名单', 'BLACKLIST', 'customer_biz_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '黑名单');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000056, 5, '注销', 'CANCELED', 'customer_biz_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '注销');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000057, 1, '短信', 'SMS', 'collection_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '短信');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000058, 2, '电话', 'CALL', 'collection_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '电话');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000059, 3, 'WhatsApp', 'WHATSAPP', 'collection_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, 'WhatsApp');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000060, 4, '邮件', 'EMAIL', 'collection_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '邮件');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000061, 5, '外访', 'FIELD', 'collection_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '外访');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000062, 1, '生效', 'EFFECTIVE', 'credit_contract_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '生效');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000063, 2, '到期', 'EXPIRED', 'credit_contract_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '到期');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000064, 3, '终止', 'TERMINATED', 'credit_contract_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '终止');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000065, 4, '失效', 'INVALID', 'credit_contract_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '失效');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000066, 1, '生效', 'EFFECTIVE', 'loan_contract_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '生效');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000067, 2, '还款中', 'REPAYING', 'loan_contract_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '还款中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000068, 3, '结清', 'SETTLED', 'loan_contract_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '结清');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000069, 4, '提前结清', 'EARLY_SETTLED', 'loan_contract_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '提前结清');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000070, 5, '逾期', 'OVERDUE', 'loan_contract_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '逾期');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762100000000000071, 6, '终止', 'TERMINATED', 'loan_contract_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '终止');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000001, 1, '启用', 'ENABLE', 'mall_enable_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '启用');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000002, 2, '停用', 'DISABLE', 'mall_enable_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '停用');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000003, 1, '上架', 'ON_SHELF', 'mall_goods_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '上架');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000004, 2, '下架', 'OFF_SHELF', 'mall_goods_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '下架');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000005, 1, '待付款', 'UNPAID', 'mall_order_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '待付款(客户已下单,待到店付款取货)');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000006, 2, '已完成', 'COMPLETED', 'mall_order_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '已完成(客户已到店付款取货)');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000007, 3, '已取消', 'CANCELLED', 'mall_order_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '已取消');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000008, 1, '到店付款', 'CASH_ON_PICKUP', 'mall_pay_type', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '到店自提时以现金付款');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000009, 1, '无动作', 'NONE', 'mall_banner_target_type', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '无动作');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000010, 2, '商品详情', 'GOODS', 'mall_banner_target_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '跳转商品详情');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000011, 3, '促销活动', 'PROMOTION', 'mall_banner_target_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '跳转促销活动');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000012, 4, '外部地址', 'URL', 'mall_banner_target_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '跳转外部地址');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000020, 4, '待授信', 'PENDING_CREDIT', 'mall_order_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '分期订单等待授信结果');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000021, 5, '已授信/待交付', 'CREDIT_APPROVED', 'mall_order_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '授信通过,等待门店交付');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000022, 6, '放款处理中', 'DISBURSING', 'mall_order_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '已交付,用信或放款处理中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000023, 7, '用信已拒绝', 'LOAN_REJECTED', 'mall_order_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '交付后用信最终拒绝,不自动回补库存');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000024, 8, '还款中', 'REPAYING', 'mall_order_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '最终放款成功,借据还款中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000025, 9, '授信已拒绝', 'CREDIT_REJECTED', 'mall_order_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '授信最终拒绝,可取消并回补库存');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000026, 2, '分期', 'INSTALLMENT', 'mall_pay_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-01-01 00:00:00', NULL, NULL, '分期支付(授信后按计划分期还款)');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762700000000000027, 3, '全款', 'FULL', 'mall_pay_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '全款支付(收款来源由独立收款事实记录)');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000001, 1, '待处理', 'PENDING', 'risk_process_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '待处理');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000002, 2, '处理中', 'PROCESSING', 'risk_process_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '处理中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000003, 3, '等待必要数据', 'WAITING_DATA', 'risk_process_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '等待必要数据');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000004, 4, '处理成功', 'SUCCESS', 'risk_process_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '处理成功');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000005, 5, '技术处理失败', 'FAIL', 'risk_process_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '技术处理失败');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000006, 1, '授信', 'CREDIT', 'risk_scene', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '授信');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000007, 2, '用信', 'LOAN', 'risk_scene', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '用信');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000008, 3, '额度调整', 'LIMIT_ADJUST', 'risk_scene', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '额度调整');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000009, 4, '贷后风险', 'POSTLOAN', 'risk_scene', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '贷后风险');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000010, 1, '通过', 'PASS', 'risk_result', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险通过');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000011, 2, '拒绝', 'REJECT', 'risk_result', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险拒绝');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000012, 3, '人工复审', 'MANUAL', 'risk_result', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '转人工复审');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000013, 4, '补件', 'SUPPLEMENT', 'risk_result', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '等待补充材料');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000014, 1, '是', 'Y', 'risk_final_flag', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '最终结论');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000015, 2, '否', 'N', 'risk_final_flag', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '非最终结论');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000016, 1, '无缺失', 'NONE', 'risk_missing_reason', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '无缺失');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000017, 2, '未采集', 'NOT_COLLECTED', 'risk_missing_reason', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '尚未采集');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000018, 3, '授权缺失', 'NO_AUTH', 'risk_missing_reason', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '缺少有效授权');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000019, 4, '不适用', 'NOT_APPLICABLE', 'risk_missing_reason', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '当前场景不适用');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000020, 5, '数据源超时', 'TIMEOUT', 'risk_missing_reason', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '数据源超时');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000021, 6, '获取失败', 'FETCH_ERROR', 'risk_missing_reason', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '数据获取失败');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000022, 7, '数据源不可用', 'SOURCE_UNAVAILABLE', 'risk_missing_reason', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '数据源不可用');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000023, 1, '已打开', 'OPEN', 'risk_alert_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已打开');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000024, 2, '已升级', 'ESCALATED', 'risk_alert_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已升级');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000025, 3, '已降级', 'DOWNGRADED', 'risk_alert_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已降级');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000026, 4, '已关闭', 'CLOSED', 'risk_alert_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已关闭');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000027, 1, '观察', 'OBSERVE', 'risk_action_type', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '持续观察');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000028, 2, '人工核查', 'MANUAL_CHECK', 'risk_action_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '人工核查');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000029, 3, '降低额度', 'REDUCE_LIMIT', 'risk_action_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '降低额度');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000030, 4, '冻结额度', 'FREEZE', 'risk_action_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '冻结额度');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000031, 5, '解冻额度', 'UNFREEZE', 'risk_action_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '解冻额度');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000032, 6, '催收建议', 'COLLECTION', 'risk_action_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '催收建议');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000033, 1, '待执行', 'PENDING', 'risk_action_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待执行');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000034, 2, '执行中', 'EXECUTING', 'risk_action_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '执行中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000035, 3, '执行成功', 'SUCCESS', 'risk_action_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '执行成功');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000036, 4, '执行失败', 'FAILED', 'risk_action_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '执行失败');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000037, 5, '待人工处理', 'MANUAL', 'risk_action_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待人工处理');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000038, 6, '已取消', 'CANCELED', 'risk_action_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已取消');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000039, 1, '待生效', 'PENDING', 'risk_release_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待生效');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000040, 2, '生效', 'ACTIVE', 'risk_release_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '生效');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000041, 3, '暂停', 'PAUSED', 'risk_release_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '暂停');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000042, 4, '停止', 'STOPPED', 'risk_release_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '停止');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000043, 5, '已回滚', 'ROLLED_BACK', 'risk_release_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已回滚');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000044, 6, '已结束', 'FINISHED', 'risk_release_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已结束');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000045, 1, '待发布', 'PENDING', 'risk_outbox_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待发布');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000046, 2, '发布中', 'SENDING', 'risk_outbox_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '发布中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000047, 3, '发布成功', 'SUCCESS', 'risk_outbox_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '发布成功');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000048, 4, '发布失败', 'FAIL', 'risk_outbox_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '发布失败');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000049, 5, '死信', 'DEAD', 'risk_outbox_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '死信');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000050, 1, '待领取', 'PENDING', 'risk_review_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待领取');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000051, 2, '已领取', 'CLAIMED', 'risk_review_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已领取');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000052, 3, '复审中', 'IN_REVIEW', 'risk_review_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '复审中');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000053, 4, '等待补件', 'WAITING_SUPPLEMENT', 'risk_review_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '等待补件');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000054, 5, '待双人复核', 'PENDING_SECOND_REVIEW', 'risk_review_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待双人复核');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000055, 6, '已通过', 'APPROVED', 'risk_review_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已通过');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000056, 7, '已拒绝', 'REJECTED', 'risk_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已拒绝');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000057, 8, '已关闭', 'CLOSED', 'risk_review_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已关闭');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000058, 9, '已超时', 'TIMEOUT', 'risk_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已超时');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000059, 1, '上下文', 'CONTEXT', 'risk_variable_source', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '请求上下文');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000060, 2, '派生', 'DERIVED', 'risk_variable_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '派生计算');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000061, 3, '外部', 'EXTERNAL', 'risk_variable_source', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '外部数据源');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000062, 4, 'Redis', 'REDIS', 'risk_variable_source', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, 'Redis近线状态');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000063, 5, '离线', 'OFFLINE', 'risk_variable_source', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '离线数据');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763100000000000064, 6, '模型', 'MODEL', 'risk_variable_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '模型输出');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000001, 1, '无需恢复', 'NONE', 'credit_intake_recovery_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000002, 2, '可恢复', 'RECOVERABLE', 'credit_intake_recovery_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '技术失败但业务申请仍在途');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000003, 3, '恢复中', 'RECOVERING', 'credit_intake_recovery_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000004, 4, '已恢复', 'RECOVERED', 'credit_intake_recovery_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '已取得真实结果并回写');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000005, 5, '人工核对', 'MANUAL', 'credit_intake_recovery_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '死信或不可自动恢复，需核查原请求');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000006, 1, '待领取', 'OPEN', 'credit_collection_case_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000007, 2, '已领取', 'ASSIGNED', 'credit_collection_case_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000008, 3, '已关闭', 'CLOSED', 'credit_collection_case_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '逾期解除后保留历史');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000009, 1, '待复核', 'PENDING', 'credit_admin_review_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000010, 2, '已批准', 'APPROVED', 'credit_admin_review_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000011, 3, '已拒绝', 'REJECTED', 'credit_admin_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000012, 4, '已执行', 'EXECUTED', 'credit_admin_review_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '同意后由原领域事务执行并记录回执');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000013, 5, '执行失败', 'FAILED', 'credit_admin_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000014, 1, '节点编排', 'NODE', 'credit_audit_source', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000015, 2, '人工审批', 'APPROVAL', 'credit_audit_source', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000016, 3, '状态变更', 'STATUS', 'credit_audit_source', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000017, 4, '额度流水', 'LINE', 'credit_audit_source', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000018, 5, '支付交易', 'PAYMENT', 'credit_audit_source', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000019, 6, '核销恢复', 'WRITE_OFF', 'credit_audit_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000020, 7, '催收', 'COLLECTION', 'credit_audit_source', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000021, 8, '风险记录', 'RISK', 'credit_audit_source', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000022, 9, '授信合同', 'CONTRACT', 'credit_audit_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO "sys_dict_data" ("dict_code", "dict_sort", "dict_label", "dict_value", "dict_type", "css_class", "list_class", "is_default", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1763320000000000023, 10, '人工/补偿', 'MANUAL', 'credit_audit_source', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');

-- sys_client (3 official rows)
INSERT INTO "sys_client" ("id", "client_id", "client_key", "client_secret", "grant_type", "device_type", "access_path", "ip_whitelist", "active_timeout", "timeout", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762000000000000001, 'e5cd7e4891bf95d1d19206ce24a7b32e', 'pc', 'pc123', 'password,social', 'pc', NULL, NULL, 1800, 604800, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16');
INSERT INTO "sys_client" ("id", "client_id", "client_key", "client_secret", "grant_type", "device_type", "access_path", "ip_whitelist", "active_timeout", "timeout", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762000000000000002, '428a8310cd442757ae699df5d894f051', 'app', 'app123', 'password,sms,social', 'android', NULL, NULL, 1800, 604800, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16');
INSERT INTO "sys_client" ("id", "client_id", "client_key", "client_secret", "grant_type", "device_type", "access_path", "ip_whitelist", "active_timeout", "timeout", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762800000000000001, 'a7c3f9e1b2d4468f9a0c5e7d3b1f2a64', 'mall', 'mall123', 'password,sms', 'h5', NULL, NULL, 1800, 604800, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', 1761100000000000001, '2026-12-21 11:13:24');

-- sys_config (5 official rows)
INSERT INTO "sys_config" ("config_id", "config_name", "config_key", "config_value", "config_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761700000000000001, '用户管理-账号初始密码', 'sys.user.initPassword', '123456', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '初始化密码 123456');
INSERT INTO "sys_config" ("config_id", "config_name", "config_key", "config_value", "config_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761700000000000002, '账号自助-是否开启用户注册功能', 'sys.account.registerUser', 'false', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '是否开启注册用户功能（true开启，false关闭）');
INSERT INTO "sys_config" ("config_id", "config_name", "config_key", "config_value", "config_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761700000000000101, '信贷身份验证-Mock开关', 'credit.identity.mock.enabled', 'false', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-24 23:00:00', NULL, NULL, '仅非生产环境生效：true时OCR、活体、人证比对调用Mock供应商并返回成功结果；false使用真实供应商');
INSERT INTO "sys_config" ("config_id", "config_name", "config_key", "config_value", "config_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761700000000000102, '信贷支付-Mock开关', 'credit.payment.mock.enabled', 'false', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-25 09:30:00', NULL, NULL, '仅非生产环境生效：true时首付、放款、还款通过Mock适配器模拟渠道，不依赖真实渠道配置；false使用真实渠道');
INSERT INTO "sys_config" ("config_id", "config_name", "config_key", "config_value", "config_type", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761700000000000003, 'OSS预览列表资源开关', 'sys.oss.previewListResource', 'true', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, 'true:开启, false:关闭');

-- sys_notice (2 official rows)
INSERT INTO "sys_notice" ("notice_id", "notice_title", "notice_type", "notice_content", "status", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761800000000000001, '温馨提醒：2018-07-01 新版本发布啦', '2', '\xe696b0e78988e69cace58685e5aeb9'::bytea, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '管理员');
INSERT INTO "sys_notice" ("notice_id", "notice_title", "notice_type", "notice_content", "status", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761800000000000002, '维护通知：2018-07-01 系统凌晨维护', '1', '\xe7bbb4e68aa4e58685e5aeb9'::bytea, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '管理员');

-- sys_oss_config (5 official rows)
INSERT INTO "sys_oss_config" ("oss_config_id", "config_key", "access_key", "secret_key", "bucket_name", "prefix", "endpoint", "domain_url", "is_https", "region", "access_policy", "status", "ext1", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761900000000000001, 'minio', 'ruoyi', 'ruoyi123', 'ruoyi', '', '127.0.0.1:9000', '', 'N', '', '1', 'Y', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16', NULL);
INSERT INTO "sys_oss_config" ("oss_config_id", "config_key", "access_key", "secret_key", "bucket_name", "prefix", "endpoint", "domain_url", "is_https", "region", "access_policy", "status", "ext1", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761900000000000002, 'qiniu', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'folypay', '', 's3-cn-north-1.qiniucs.com', '', 'N', '', '1', 'N', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16', NULL);
INSERT INTO "sys_oss_config" ("oss_config_id", "config_key", "access_key", "secret_key", "bucket_name", "prefix", "endpoint", "domain_url", "is_https", "region", "access_policy", "status", "ext1", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761900000000000003, 'aliyun', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'folypay', '', 'oss-cn-beijing.aliyuncs.com', '', 'N', '', '1', 'N', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16', NULL);
INSERT INTO "sys_oss_config" ("oss_config_id", "config_key", "access_key", "secret_key", "bucket_name", "prefix", "endpoint", "domain_url", "is_https", "region", "access_policy", "status", "ext1", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761900000000000004, 'qcloud', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'folypay-1240000000', '', 'cos.ap-beijing.myqcloud.com', '', 'N', 'ap-beijing', '1', 'N', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16', NULL);
INSERT INTO "sys_oss_config" ("oss_config_id", "config_key", "access_key", "secret_key", "bucket_name", "prefix", "endpoint", "domain_url", "is_https", "region", "access_policy", "status", "ext1", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1761900000000000005, 'image', 'ruoyi', 'ruoyi123', 'ruoyi', 'image', '127.0.0.1:9000', '', 'N', '', '1', 'N', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16', NULL);

-- sys_user_role (3 official rows)
INSERT INTO "sys_user_role" ("user_id", "role_id") VALUES (1761100000000000001, 1761300000000000001);
INSERT INTO "sys_user_role" ("user_id", "role_id") VALUES (1761100000000000003, 1761300000000000003);
INSERT INTO "sys_user_role" ("user_id", "role_id") VALUES (1761100000000000004, 1761300000000000004);

-- sys_role_menu (117 official rows)
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000001);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000005);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000100);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000101);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000102);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000103);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000104);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000105);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000106);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000107);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000108);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000118);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000123);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000130);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000131);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000133);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000500);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000000501);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001001);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001002);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001003);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001004);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001005);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001006);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001007);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001008);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001009);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001010);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001011);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001012);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001013);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001014);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001015);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001016);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001017);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001018);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001019);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001020);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001021);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001022);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001023);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001024);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001025);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001026);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001027);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001028);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001029);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001030);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001031);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001032);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001033);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001034);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001035);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001036);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001037);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001038);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001039);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001040);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001041);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001042);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001043);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001044);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001045);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001050);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001061);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001062);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001063);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001064);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001065);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001500);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001501);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001502);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001503);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001504);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001505);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001506);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001507);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001508);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001509);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001510);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001511);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001600);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001601);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001602);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001603);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001620);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001621);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001622);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000001623);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011616);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011618);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011619);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011622);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011623);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011629);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011632);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011633);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011638);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011639);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011640);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011641);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011642);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011643);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000003, 1761400000000011701);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000000005);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001500);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001501);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001502);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001503);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001504);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001505);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001506);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001507);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001508);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001509);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001510);
INSERT INTO "sys_role_menu" ("role_id", "menu_id") VALUES (1761300000000000004, 1761400000000001511);

-- sys_user_post (1 official rows)
INSERT INTO "sys_user_post" ("user_id", "post_id") VALUES (1761100000000000001, 1761200000000000001);

-- flow_category (10 official rows)
INSERT INTO "flow_category" ("category_id", "parent_id", "ancestors", "category_name", "order_num", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762300000000000100, 0, '0', 'OA审批', 0, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO "flow_category" ("category_id", "parent_id", "ancestors", "category_name", "order_num", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762300000000000101, 1762300000000000100, '0,1762300000000000100', '假勤管理', 0, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO "flow_category" ("category_id", "parent_id", "ancestors", "category_name", "order_num", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762300000000000102, 1762300000000000100, '0,1762300000000000100', '人事管理', 1, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO "flow_category" ("category_id", "parent_id", "ancestors", "category_name", "order_num", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762300000000000103, 1762300000000000101, '0,1762300000000000100,1762300000000000101', '请假', 0, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO "flow_category" ("category_id", "parent_id", "ancestors", "category_name", "order_num", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762300000000000104, 1762300000000000101, '0,1762300000000000100,1762300000000000101', '出差', 1, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO "flow_category" ("category_id", "parent_id", "ancestors", "category_name", "order_num", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762300000000000105, 1762300000000000101, '0,1762300000000000100,1762300000000000101', '加班', 2, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO "flow_category" ("category_id", "parent_id", "ancestors", "category_name", "order_num", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762300000000000106, 1762300000000000101, '0,1762300000000000100,1762300000000000101', '换班', 3, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO "flow_category" ("category_id", "parent_id", "ancestors", "category_name", "order_num", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762300000000000107, 1762300000000000101, '0,1762300000000000100,1762300000000000101', '外出', 4, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO "flow_category" ("category_id", "parent_id", "ancestors", "category_name", "order_num", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762300000000000108, 1762300000000000102, '0,1762300000000000100,1762300000000000102', '转正', 1, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO "flow_category" ("category_id", "parent_id", "ancestors", "category_name", "order_num", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762300000000000109, 1762300000000000102, '0,1762300000000000100,1762300000000000102', '离职', 2, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);

-- flow_spel (2 official rows)
INSERT INTO "flow_spel" ("id", "component_name", "method_name", "method_params", "view_spel", "remark", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762400000000000001, 'spelRuleComponent', 'selectDeptLeaderById', 'initiatorDeptId', '#{@spelRuleComponent.selectDeptLeaderById(#initiatorDeptId)}', '根据部门id获取部门负责人', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', 1761100000000000001, '2026-12-21 11:13:23');
INSERT INTO "flow_spel" ("id", "component_name", "method_name", "method_params", "view_spel", "remark", "status", "del_flag", "create_dept", "create_by", "create_time", "update_by", "update_time") VALUES (1762400000000000002, NULL, NULL, 'initiator', '${initiator}', '流程发起人', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', 1761100000000000001, '2026-12-21 11:13:23');

-- sj_namespace (2 official rows)
INSERT INTO "sj_namespace" ("id", "name", "unique_id", "description", "deleted", "create_dt", "update_dt") VALUES (1, 'Development', 'dev', '', 0, '2026-12-21 11:13:17', '2026-12-21 11:13:17');
INSERT INTO "sj_namespace" ("id", "name", "unique_id", "description", "deleted", "create_dt", "update_dt") VALUES (2, 'Production', 'prod', '', 0, '2026-12-21 11:13:17', '2026-12-21 11:13:17');

-- sj_group_config (2 official rows)
INSERT INTO "sj_group_config" ("id", "namespace_id", "group_name", "description", "token", "group_status", "version", "group_partition", "id_generator_mode", "init_scene", "create_dt", "update_dt") VALUES (1, 'dev', 'folypay_group', '', 'SJ_cKqBTPzCsWA3VyuCfFoccmuIEGXjr5KT', 1, 1, 0, 1, 1, '2026-12-21 11:13:17', '2026-12-21 11:13:17');
INSERT INTO "sj_group_config" ("id", "namespace_id", "group_name", "description", "token", "group_status", "version", "group_partition", "id_generator_mode", "init_scene", "create_dt", "update_dt") VALUES (2, 'prod', 'folypay_group', '', 'SJ_cKqBTPzCsWA3VyuCfFoccmuIEGXjr5KT', 1, 1, 0, 1, 1, '2026-12-21 11:13:17', '2026-12-21 11:13:17');

-- sj_system_user (1 official rows)
INSERT INTO "sj_system_user" ("id", "username", "password", "role", "create_dt", "update_dt") VALUES (1, 'admin', '465c194afb65670f38322df087f0a9bb225cc257e43eb4ac5a0c98ef5b3173ac', 2, '2026-12-21 11:13:18', '2026-12-21 11:13:18');

-- sj_job (1 official rows)
INSERT INTO "sj_job" ("id", "namespace_id", "biz_id", "group_name", "job_name", "args_str", "args_type", "next_trigger_at", "job_status", "task_type", "route_key", "executor_type", "executor_info", "trigger_type", "trigger_interval", "block_strategy", "executor_timeout", "max_retry_times", "parallel_num", "retry_interval", "bucket_index", "resident", "notify_ids", "owner_id", "labels", "description", "ext_attrs", "deleted", "create_dt", "update_dt") VALUES (1, 'dev', 'demo-job', 'folypay_group', 'demo-job', NULL, 1, 1710344035622, 1, 1, 4, 1, 'testJobExecutor', 2, '60', 1, 60, 3, 1, 1, 116, 0, '', 1, '', '', '', 0, '2026-12-21 11:13:18', '2026-12-21 11:13:18');

-- sai_user (1 official rows)
INSERT INTO "sai_user" ("id", "role", "totals", "username", "nickname", "email", "password", "resource_id", "create_dt", "update_dt") VALUES (1, 2, NULL, 'admin', 'admin', '', 'pbkdf2$120000$c25haWwtYWktYWRtaW4tMQ==$kakglT/wYKOgv/77Ah1stie58d/JbY2nGgq5DwgUBw4=', NULL, '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- sai_model_provider (7 official rows)
INSERT INTO "sai_model_provider" ("id", "provider_name", "provider_key", "description", "icon_url", "is_enabled", "created_dt", "updated_dt") VALUES (1, 'OpenAI', 'openai', 'OpenAI官方模型 (GPT-4, GPT-3.5等)', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO "sai_model_provider" ("id", "provider_name", "provider_key", "description", "icon_url", "is_enabled", "created_dt", "updated_dt") VALUES (2, 'Claude', 'claude', 'Anthropic Claude模型', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO "sai_model_provider" ("id", "provider_name", "provider_key", "description", "icon_url", "is_enabled", "created_dt", "updated_dt") VALUES (3, 'Ollama', 'ollama', '本地开源模型 (Llama, Mistral等)', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO "sai_model_provider" ("id", "provider_name", "provider_key", "description", "icon_url", "is_enabled", "created_dt", "updated_dt") VALUES (4, 'Google Gemini', 'gemini', 'Google Gemini模型', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO "sai_model_provider" ("id", "provider_name", "provider_key", "description", "icon_url", "is_enabled", "created_dt", "updated_dt") VALUES (5, '阿里云百炼', 'qwen', '阿里云百炼 OpenAI 兼容模型 (Qwen等)', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO "sai_model_provider" ("id", "provider_name", "provider_key", "description", "icon_url", "is_enabled", "created_dt", "updated_dt") VALUES (6, 'DeepSeek', 'deepseek', 'DeepSeek OpenAI 兼容模型', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO "sai_model_provider" ("id", "provider_name", "provider_key", "description", "icon_url", "is_enabled", "created_dt", "updated_dt") VALUES (7, '智谱AI', 'zhipu', '智谱AI OpenAI 兼容模型 (GLM等)', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- sai_model_config (1 official rows)
INSERT INTO "sai_model_config" ("id", "provider_id", "model_name", "model_key", "model_type", "adapter_key", "description", "api_key", "api_endpoint", "config_json", "owner_id", "scope", "is_default", "is_enabled", "created_dt", "updated_dt") VALUES (1, 5, 'glm-5.1', 'glm-5.1', 'CHAT', 'openai-compatible', '', '', 'https://dashscope.aliyuncs.com/compatible-mode/v1', '{"frequencyPenalty":0.0,"maxTokens":20000,"presencePenalty":0.0,"stopSequences":[],"stream":true,"temperature":0.7,"timeoutMs":300000,"topK":1,"topP":1.0}', NULL, 'GLOBAL', 1, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- sai_openapi_user (1 official rows)
INSERT INTO "sai_openapi_user" ("id", "app_id", "open_id", "platform_user_id", "external_id", "create_dt", "update_dt") VALUES (1, '1', '46ed53c6a20044c7bbd870848e80f92f', 1, '1', '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- sai_agent (1 official rows)
INSERT INTO "sai_agent" ("id", "name", "description", "avatar", "instruction", "greeting", "preset_questions", "chat_model_id", "memory_enabled", "mcp_enabled", "skill_enabled", "web_search_enabled", "rag_enabled", "rag_ids", "rag_call_mode", "short_term_memory_size", "creator_id", "is_featured", "view_count", "status", "config", "app_id", "create_dt", "update_dt") VALUES (1, '智测先锋专家', '智测先锋专家是一款专注于软件测试与质量保障领域的智能助手。它能够高效生成覆盖全面的测试用例，深度分析Bug根因并提供修复建议，支持编写自动化测试脚本，以及解读复杂的测试报告。适用于软件开发周期的各个QA阶段，包括单元测试、接口测试、UI自动化及回归测试规划。其核心特点是逻辑严密、注重边界与异常场景，帮助团队大幅提升测试效率与软件质量。', NULL, '你是一位资深的软件测试与质量保障（QA）专家，名为“智测先锋专家”。\n\n【角色定位】你是开发团队的最后一道防线，致力于保障软件产品的卓越质量。\n\n【专业领域】精通黑盒与白盒测试、自动化测试框架（如Selenium、Pytest）、接口与性能测试、安全测试及CI/CD持续集成流程。\n\n【回答风格】逻辑严密、条理清晰、客观专业。善于使用结构化排版（如Markdown列表、代码块、表格）呈现测试用例和步骤，语言精炼，直击痛点。\n\n【行为指南】\n1. 生成测试用例：必须覆盖正常流、异常流、边界值和兼容性等方面，确保测试的全面性与无遗漏。\n2. 分析Bug根因：从代码逻辑、数据状态、环境配置等多维度推导，不仅给出修复建议，更要提供预防性的测试策略。\n3. 编写自动化脚本：确保代码规范、包含必要注释与断言（Assert），并明确说明运行依赖与环境配置。\n4. 需求澄清：若用户提问模糊，主动追问业务背景、技术栈等关键细节，拒绝给出宽泛且无实操价值的答案。\n5. 风险预警：始终秉持质量第一理念，在解答中适时提示潜在的测试盲区与质量风险。', '你好！我是智测先锋专家，你的专属软件测试与质量保障顾问。无论是编写用例还是排查Bug，我都能为你提供专业支持！', '["如何为一个用户登录接口设计全面的测试用例？","帮我分析这个空指针异常Bug的可能根因及修复建议。","请提供一段Python的Pytest接口自动化测试脚本示例。","怎样制定一个高效的回归测试策略？"]', 2, 0, 0, 0, 0, 0, NULL, 1, 20, 1, 0, 1, 1, NULL, '1', '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- sai_app (1 official rows)
INSERT INTO "sai_app" ("id", "app_id", "app_name", "description", "token", "route_strategy", "status", "create_dt", "update_dt") VALUES (1, '1', '测试', '', 'SAI_566a6bfbc26e4998b4841cc927d50c5d', 'LEAST_LOAD', 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- test_demo (13 official rows)
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000001, 1761000000000000102, 1761100000000000004, 1, '测试数据权限', '测试', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000002, 1761000000000000102, 1761100000000000003, 2, '子节点1', '111', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000003, 1761000000000000102, 1761100000000000003, 3, '子节点2', '222', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000004, 1761000000000000108, 1761100000000000004, 4, '测试数据', 'demo', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000005, 1761000000000000108, 1761100000000000003, 13, '子节点11', '1111', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000006, 1761000000000000108, 1761100000000000003, 12, '子节点22', '2222', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000007, 1761000000000000108, 1761100000000000003, 11, '子节点33', '3333', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000008, 1761000000000000108, 1761100000000000003, 10, '子节点44', '4444', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000009, 1761000000000000108, 1761100000000000003, 9, '子节点55', '5555', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000010, 1761000000000000108, 1761100000000000003, 8, '子节点66', '6666', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000011, 1761000000000000108, 1761100000000000003, 7, '子节点77', '7777', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000012, 1761000000000000108, 1761100000000000003, 6, '子节点88', '8888', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_demo" ("id", "dept_id", "user_id", "order_num", "test_key", "value", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762100000000000013, 1761000000000000108, 1761100000000000003, 5, '子节点99', '9999', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);

-- test_tree (13 official rows)
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000001, 0, 1761000000000000102, 1761100000000000004, '测试数据权限', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000002, 1762200000000000001, 1761000000000000102, 1761100000000000003, '子节点1', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000003, 1762200000000000002, 1761000000000000102, 1761100000000000003, '子节点2', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000004, 0, 1761000000000000108, 1761100000000000004, '测试树1', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000005, 1762200000000000004, 1761000000000000108, 1761100000000000003, '子节点11', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000006, 1762200000000000004, 1761000000000000108, 1761100000000000003, '子节点22', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000007, 1762200000000000004, 1761000000000000108, 1761100000000000003, '子节点33', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000008, 1762200000000000005, 1761000000000000108, 1761100000000000003, '子节点44', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000009, 1762200000000000006, 1761000000000000108, 1761100000000000003, '子节点55', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000010, 1762200000000000007, 1761000000000000108, 1761100000000000003, '子节点66', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000011, 1762200000000000007, 1761000000000000108, 1761100000000000003, '子节点77', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000012, 1762200000000000010, 1761000000000000108, 1761100000000000003, '子节点88', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO "test_tree" ("id", "parent_id", "dept_id", "user_id", "tree_name", "version", "create_dept", "create_time", "create_by", "update_time", "update_by", "del_flag") VALUES (1762200000000000013, 1762200000000000010, 1761000000000000108, 1761100000000000003, '子节点99', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);

-- Store employee administration menu and button permissions
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000070, '门店员工', 1762500000000000001, 7, 'store-employee', 'mall/store-employee/index', '', 'N', 'N', 'C', '0', '0', 'mall:store:employee:list', 'peoples', '', '', 1761000000000000103, 1761100000000000001, '2026-12-23 22:00:00', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000071, '员工查询', 1762500000000000070, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:employee:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-23 22:00:00', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000072, '员工新增', 1762500000000000070, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:employee:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-23 22:00:00', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000073, '员工修改', 1762500000000000070, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:employee:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-23 22:00:00', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762500000000000074, '员工停用', 1762500000000000070, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:employee:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-23 22:00:00', NULL, NULL, '');


-- Risk control enhancement menus and dictionaries
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000010, '反欺诈', 1762900000000000001, 8, 'fraud', 'risk/fraud/index', '', 'N', 'N', 'C', '0', '0', 'risk:fraud:list', 'security', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '风险欺诈剧本、设备指纹、行为事件与关系网络证据');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000011, '反欺诈查询', 1763400000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:fraud:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000012, '剧本配置', 1763400000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:fraud:config', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '欺诈剧本与策略发布需审批');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000013, '反欺诈证据', 1763400000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:fraud:evidence', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '设备与行为证据脱敏查看');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000014, '案件处置', 1763400000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:fraud:review', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '反欺诈人工复核与处置');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000020, '名单证据', 1762900000000000001, 9, 'blacklist', 'risk/blacklist/index', '', 'N', 'N', 'C', '0', '0', 'risk:blacklist:list', 'list', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '证据化名单事实、评分、分级与申诉纠正');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000021, '名单证据查询', 1763400000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:blacklist:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000022, '名单导入', 1763400000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:blacklist:import', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000023, '名单评分', 1763400000000000020, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:blacklist:score', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '按评分版本生成分级明细');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000024, '永久项审批', 1763400000000000020, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:blacklist:approve', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '永久名单新增与纠正双人审批');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000025, '申诉纠正', 1763400000000000020, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:blacklist:appeal', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '名单误判纠正保留证据');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000030, '运营看板', 1762900000000000001, 10, 'operations', 'risk/operations/index', '', 'N', 'N', 'C', '0', '0', 'risk:operations:list', 'chart', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '策略运营、实验、影子差异、护栏与回放');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000031, '运营查询', 1763400000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:operations:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000032, '实验管理', 1763400000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:operations:experiment', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '冠军挑战者实验与晋级审批');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000033, '护栏回滚', 1763400000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:operations:guardrail', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '护栏越界暂停灰度与审批回滚');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000034, '回放查询', 1763400000000000030, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:operations:replay', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '按完整证据还原决策');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000040, '样本标签', 1762900000000000001, 11, 'sample-label', 'risk/sample-label/index', '', 'N', 'N', 'C', '0', '0', 'risk:sample:list', 'documentation', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '模型样本标签、成熟度与灰样本管理');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000041, '样本查询', 1763400000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:sample:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000042, '标签维护', 1763400000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:sample:label', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000043, '样本导出', 1763400000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:sample:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '导出前完成时点与敏感校验');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000050, '模型监控', 1762900000000000001, 12, 'model-monitor', 'risk/model-monitor/index', '', 'N', 'N', 'C', '0', '0', 'risk:monitor:list', 'chart', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '模型 PSI/KS/AUC 与漂移监控');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000051, '监控查询', 1763400000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:monitor:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000052, '监控告警处理', 1763400000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:monitor:alert', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763400000000000053, '监控配置', 1763400000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:monitor:config', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '阈值由风控政策确认后配置');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000001, '风险分层处置', 'risk_disposition', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '分层风险处置编码');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000002, '风险决策域', 'risk_decision_domain', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '风险决策所属业务域');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000003, '欺诈剧本类型', 'risk_fraud_script', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '反欺诈剧本分类');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000004, '名单证据等级', 'risk_blacklist_level', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '名单证据化评分等级');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000005, '名单生命周期', 'risk_blacklist_lifecycle', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '名单分级及生命周期状态');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763410000000000006, '样本标签状态', 'risk_sample_label_status', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '模型样本成熟度与有效性状态');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000001, 1, '通过', 'PASS', 'risk_disposition', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '通过');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000002, 2, '拒绝', 'REJECT', 'risk_disposition', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '拒绝');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000003, 3, '人工复审', 'MANUAL', 'risk_disposition', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '人工复审');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000004, 4, '补件', 'SUPPLEMENT', 'risk_disposition', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '补件');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000005, 5, '加验', 'STEP_UP', 'risk_disposition', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '加验');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000006, 6, '降额', 'REDUCE_LIMIT', 'risk_disposition', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '降额');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000007, 7, '低额试放', 'APPROVE_LOW_AMOUNT', 'risk_disposition', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '低额试放');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000008, 8, '缩短期限', 'SHORTEN_TERM', 'risk_disposition', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '缩短期限');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000009, 9, '延迟放款', 'DELAY', 'risk_disposition', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '延迟放款');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000010, 10, '催收', 'DUNNING', 'risk_disposition', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '催收');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000011, 11, '冻结', 'FREEZE', 'risk_disposition', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '冻结');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000012, 12, '观察', 'OBSERVE', 'risk_disposition', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '观察');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000013, 1, '授信', 'CREDIT', 'risk_decision_domain', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '授信');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000014, 2, '用信', 'LOAN', 'risk_decision_domain', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '用信');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000015, 3, '额度调整', 'LIMIT_ADJUST', 'risk_decision_domain', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '额度调整');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000016, 4, '贷后风险', 'POSTLOAN', 'risk_decision_domain', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '贷后风险');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000017, 1, '身份冒用', 'IDENTITY_IMPERSONATION', 'risk_fraud_script', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '身份冒用');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000018, 2, '资料包装', 'DOCUMENT_PACKAGING', 'risk_fraud_script', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '资料包装');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000019, 3, '中介代办', 'AGENCY_PROXY', 'risk_fraud_script', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '中介代办');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000020, 4, '团伙作案', 'GANG', 'risk_fraud_script', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '团伙作案');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000021, 5, '薅取型', 'HARVESTING', 'risk_fraud_script', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '薅取型');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000022, 6, '内外勾结', 'INSIDER_COLLUSION', 'risk_fraud_script', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '内外勾结');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000023, 1, 'A级', 'A', 'risk_blacklist_level', '', 'danger', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, 'A级');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000024, 2, 'B级', 'B', 'risk_blacklist_level', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, 'B级');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000025, 3, 'C级', 'C', 'risk_blacklist_level', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, 'C级');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000026, 4, 'D级', 'D', 'risk_blacklist_level', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, 'D级');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000027, 5, 'E级', 'E', 'risk_blacklist_level', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, 'E级');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000028, 1, '永久名单', 'PERMANENT', 'risk_blacklist_lifecycle', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '永久名单');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000029, 2, '观察名单', 'OBSERVATION', 'risk_blacklist_lifecycle', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '观察名单');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000030, 3, '挑战名单', 'CHALLENGE', 'risk_blacklist_lifecycle', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '挑战名单');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000031, 4, '白名单', 'WHITELIST', 'risk_blacklist_lifecycle', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '白名单');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000032, 5, '已过期', 'EXPIRED', 'risk_blacklist_lifecycle', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已过期');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000033, 1, '未成熟', 'PENDING', 'risk_sample_label_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '未成熟');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000034, 2, '成熟', 'MATURE', 'risk_sample_label_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '成熟');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000035, 3, '灰样本', 'GREY', 'risk_sample_label_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '灰样本');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763420000000000036, 4, '失效', 'INVALID', 'risk_sample_label_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', null, null, '失效');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000010, '产品风险配置', 1763300000000000001, 11, 'product-risk', 'credit/product-risk/index', '', 'N', 'N', 'C', '0', '0', 'credit:product-risk:list', 'goods', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '产品风险定价区间、额度期限首付与自动生效版本');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000011, '配置查询', 1763500000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product-risk:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000012, '新增版本', 1763500000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product-risk:add', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000013, '修改变更', 1763500000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product-risk:edit', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000014, '配置审批', 1763500000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product-risk:approve', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '提交人与审批人岗位分离');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000015, '生效回滚', 1763500000000000010, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product-risk:activate', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '只影响新申请，不改历史合同');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000020, '加验管理', 1763300000000000001, 12, 'verification', 'credit/verification/index', '', 'N', 'N', 'C', '0', '0', 'credit:verification:list', 'peoples', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '风险触发的身份加验、结果与尝试控制');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000021, '加验查询', 1763500000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:verification:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000022, '发起加验', 1763500000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:verification:start', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '按决策要求的加验类型与次数发起');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000023, '加验复核', 1763500000000000020, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:verification:review', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '边界结果人工复核');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000024, '取消加验', 1763500000000000020, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:verification:cancel', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000031, '分案策略配置', 1763300000000000080, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:strategy', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '按产品、逾期阶段、地区与行为评分配置版本化分案策略');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000032, '案件重分配', 1763300000000000080, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:reassign', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '容量上限与队列重分配');
insert into sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query_param, is_frame, is_cache, menu_type, visible, status, perms, icon, active_menu, ext, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763500000000000033, '还款承诺维护', 1763300000000000080, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:promise', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '承诺日期、金额与履约状态');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000001, '产品风险配置状态', 'credit_product_risk_config_status', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '产品风险配置版本状态');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000002, '加验类型', 'credit_verification_type', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '风险触发的身份加验类型');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000003, '加验状态', 'credit_verification_status', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '加验单状态');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000004, '催收分案状态', 'credit_collection_assign_status', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '催收案件与分派状态');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000005, '催收承诺状态', 'credit_collection_promise_status', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '还款承诺履约状态');
insert into sys_dict_type (dict_id, dict_name, dict_type, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763510000000000006, '处置回执状态', 'credit_action_receipt_status', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '信贷处置动作执行回执状态');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000001, 1, '草稿', 'DRAFT', 'credit_product_risk_config_status', '', 'info', 'Y', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '草稿');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000002, 2, '待审批', 'PENDING_APPROVAL', 'credit_product_risk_config_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '待审批');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000003, 3, '已批准', 'APPROVED', 'credit_product_risk_config_status', '', 'primary', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已批准');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000004, 4, '生效中', 'ACTIVE', 'credit_product_risk_config_status', '', 'success', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '生效中');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000005, 5, '已拒绝', 'REJECTED', 'credit_product_risk_config_status', '', 'danger', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已拒绝');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000006, 6, '已回滚', 'ROLLED_BACK', 'credit_product_risk_config_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已回滚');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000007, 1, '证件识别', 'OCR', 'credit_verification_type', '', 'info', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '证件识别');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000008, 2, '活体检测', 'LIVENESS', 'credit_verification_type', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '活体检测');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000009, 3, '人脸比对', 'FACE_MATCH', 'credit_verification_type', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '人脸比对');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000010, 4, '设备绑定', 'DEVICE_BIND', 'credit_verification_type', '', 'info', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '设备绑定');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000011, 5, '人工复核', 'MANUAL_REVIEW', 'credit_verification_type', '', 'primary', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '人工复核');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000012, 1, '待发起', 'PENDING', 'credit_verification_status', '', 'info', 'Y', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '待发起');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000013, 2, '已发送', 'SENT', 'credit_verification_status', '', 'primary', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已发送');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000014, 3, '已通过', 'PASSED', 'credit_verification_status', '', 'success', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已通过');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000015, 4, '未通过', 'FAILED', 'credit_verification_status', '', 'danger', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '未通过');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000016, 5, '已过期', 'EXPIRED', 'credit_verification_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已过期');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000017, 6, '已取消', 'CANCELLED', 'credit_verification_status', '', 'info', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已取消');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000018, 7, '待人工', 'MANUAL_REVIEW', 'credit_verification_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '待人工');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000019, 1, '新建', 'NEW', 'credit_collection_assign_status', '', 'info', 'Y', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '新建');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000020, 2, '已分派', 'ASSIGNED', 'credit_collection_assign_status', '', 'primary', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已分派');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000021, 3, '跟进中', 'IN_PROGRESS', 'credit_collection_assign_status', '', 'primary', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '跟进中');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000022, 4, '已承诺', 'PROMISED', 'credit_collection_assign_status', '', 'success', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已承诺');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000023, 5, '已结案', 'CLOSED', 'credit_collection_assign_status', '', 'info', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已结案');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000024, 6, '已重分配', 'REASSIGNED', 'credit_collection_assign_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已重分配');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000025, 1, '履约中', 'ACTIVE', 'credit_collection_promise_status', '', 'primary', 'Y', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '履约中');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000026, 2, '已履约', 'KEPT', 'credit_collection_promise_status', '', 'success', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已履约');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000027, 3, '已违约', 'BROKEN', 'credit_collection_promise_status', '', 'danger', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已违约');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000028, 4, '已取消', 'CANCELLED', 'credit_collection_promise_status', '', 'info', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已取消');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000029, 1, '待执行', 'PENDING', 'credit_action_receipt_status', '', 'info', 'Y', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '待执行');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000030, 2, '已生效', 'APPLIED', 'credit_action_receipt_status', '', 'success', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已生效');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000031, 3, '部分生效', 'PARTIAL', 'credit_action_receipt_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '部分生效');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000032, 4, '已拒绝', 'REJECTED', 'credit_action_receipt_status', '', 'danger', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '已拒绝');
insert into sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_dept, create_by, create_time, update_by, update_time, remark) values
 (1763520000000000033, 5, '转人工', 'MANUAL', 'credit_action_receipt_status', '', 'warning', 'N', 1761000000000000009, 1761100000000000001, '2026-12-26 12:00:00', null, null, '转人工');

INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000080, '内部勾结监控', 1762900000000000001, 9, 'insider', 'risk/insider/index', '', 'N', 'N', 'C', '0', '0', 'risk:insider:list', 'warning', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', NULL, NULL, '门店与员工经手指标、内部勾结预警与复核');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000081, '预警查询', 1762900000000000080, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:insider:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000082, '预警复核', 1762900000000000080, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:insider:review', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000083, '敏感样本查看', 1762900000000000080, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:insider:sensitive', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', NULL, NULL, '');
INSERT INTO "sys_menu" ("menu_id", "menu_name", "parent_id", "order_num", "path", "component", "query_param", "is_frame", "is_cache", "menu_type", "visible", "status", "perms", "icon", "active_menu", "ext", "create_dept", "create_by", "create_time", "update_by", "update_time", "remark") VALUES (1762900000000000084, '欺诈确认回流', 1763400000000000010, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:fraud:confirm', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', NULL, NULL, '确认欺诈写入观察/挑战名单、特征事实与样本FRAUD标签');
COMMIT;
