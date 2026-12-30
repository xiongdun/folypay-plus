-- ============================================================
-- FolyPay-Plus full rebuild | dialect: mysql 8.4.9
-- Physical database: polypay_plus_system
-- Logical module(s): ry-cloud / ry-job / ry-ai / ry-workflow / all feature system seeds
-- DESTRUCTIVE / 破坏性初始化：会删除本脚本管理的全部对象及数据，然后从零重建。
-- 仅用于从零初始化；不可作为保留存量数据的升级脚本。执行前必须备份并连接正确目标库。
-- This rebuild script is intentionally destructive. It does not preserve existing data.
-- 使用 mysql --default-character-set=utf8mb4 连接声明目标库后执行。
-- ============================================================

-- 1. Reset managed objects
DROP TABLE IF EXISTS `undo_log`;
DROP TABLE IF EXISTS `test_tree`;
DROP TABLE IF EXISTS `test_leave`;
DROP TABLE IF EXISTS `test_demo`;
DROP TABLE IF EXISTS `sys_user_role`;
DROP TABLE IF EXISTS `sys_user_post`;
DROP TABLE IF EXISTS `sys_user`;
DROP TABLE IF EXISTS `sys_social`;
DROP TABLE IF EXISTS `sys_role_menu`;
DROP TABLE IF EXISTS `sys_role_dept`;
DROP TABLE IF EXISTS `sys_role`;
DROP TABLE IF EXISTS `sys_post`;
DROP TABLE IF EXISTS `sys_oss_config`;
DROP TABLE IF EXISTS `sys_oss`;
DROP TABLE IF EXISTS `sys_oper_log`;
DROP TABLE IF EXISTS `sys_notice`;
DROP TABLE IF EXISTS `sys_message`;
DROP TABLE IF EXISTS `sys_menu`;
DROP TABLE IF EXISTS `sys_login_info`;
DROP TABLE IF EXISTS `sys_dict_type`;
DROP TABLE IF EXISTS `sys_dict_data`;
DROP TABLE IF EXISTS `sys_dept`;
DROP TABLE IF EXISTS `sys_config`;
DROP TABLE IF EXISTS `sys_client`;
DROP TABLE IF EXISTS `sj_workflow_task_batch`;
DROP TABLE IF EXISTS `sj_workflow_node`;
DROP TABLE IF EXISTS `sj_workflow`;
DROP TABLE IF EXISTS `sj_system_user_permission`;
DROP TABLE IF EXISTS `sj_system_user`;
DROP TABLE IF EXISTS `sj_server_node`;
DROP TABLE IF EXISTS `sj_retry_task_log_message`;
DROP TABLE IF EXISTS `sj_retry_task`;
DROP TABLE IF EXISTS `sj_retry_summary`;
DROP TABLE IF EXISTS `sj_retry_scene_config`;
DROP TABLE IF EXISTS `sj_retry_dead_letter`;
DROP TABLE IF EXISTS `sj_retry`;
DROP TABLE IF EXISTS `sj_notify_recipient`;
DROP TABLE IF EXISTS `sj_notify_config`;
DROP TABLE IF EXISTS `sj_namespace`;
DROP TABLE IF EXISTS `sj_job_task_batch`;
DROP TABLE IF EXISTS `sj_job_task`;
DROP TABLE IF EXISTS `sj_job_summary`;
DROP TABLE IF EXISTS `sj_job_log_message`;
DROP TABLE IF EXISTS `sj_job_executor`;
DROP TABLE IF EXISTS `sj_job`;
DROP TABLE IF EXISTS `sj_group_config`;
DROP TABLE IF EXISTS `sj_distributed_lock`;
DROP TABLE IF EXISTS `sai_user_agent`;
DROP TABLE IF EXISTS `sai_user`;
DROP TABLE IF EXISTS `sai_store_instance`;
DROP TABLE IF EXISTS `sai_skill_file`;
DROP TABLE IF EXISTS `sai_skill`;
DROP TABLE IF EXISTS `sai_resource`;
DROP TABLE IF EXISTS `sai_rag_document_image`;
DROP TABLE IF EXISTS `sai_rag_document`;
DROP TABLE IF EXISTS `sai_rag_chunk`;
DROP TABLE IF EXISTS `sai_rag`;
DROP TABLE IF EXISTS `sai_openapi_user`;
DROP TABLE IF EXISTS `sai_model_usage_stat`;
DROP TABLE IF EXISTS `sai_model_provider`;
DROP TABLE IF EXISTS `sai_model_config`;
DROP TABLE IF EXISTS `sai_mcp_server`;
DROP TABLE IF EXISTS `sai_client_node`;
DROP TABLE IF EXISTS `sai_app`;
DROP TABLE IF EXISTS `sai_agent_usage_stat`;
DROP TABLE IF EXISTS `sai_agent_skill`;
DROP TABLE IF EXISTS `sai_agent_mcp_server`;
DROP TABLE IF EXISTS `sai_agent_conversation_record`;
DROP TABLE IF EXISTS `sai_agent_conversation`;
DROP TABLE IF EXISTS `sai_agent`;
DROP TABLE IF EXISTS `gen_table_column`;
DROP TABLE IF EXISTS `gen_table`;
DROP TABLE IF EXISTS `flow_user`;
DROP TABLE IF EXISTS `flow_task`;
DROP TABLE IF EXISTS `flow_spel`;
DROP TABLE IF EXISTS `flow_skip`;
DROP TABLE IF EXISTS `flow_node`;
DROP TABLE IF EXISTS `flow_instance_biz_ext`;
DROP TABLE IF EXISTS `flow_instance`;
DROP TABLE IF EXISTS `flow_his_task`;
DROP TABLE IF EXISTS `flow_event_wait`;
DROP TABLE IF EXISTS `flow_definition`;
DROP TABLE IF EXISTS `flow_category`;

-- 2. Final tables and indexes
CREATE TABLE `flow_category` (
  `category_id` BIGINT NOT NULL COMMENT '流程分类ID',
  `parent_id` BIGINT DEFAULT 0 COMMENT '父流程分类id',
  `ancestors` VARCHAR(500) DEFAULT '' COMMENT '祖级列表',
  `category_name` VARCHAR(30) NOT NULL COMMENT '流程分类名称',
  `order_num` INT DEFAULT 0 COMMENT '显示顺序',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `create_dept` BIGINT COMMENT '创建部门',
  `create_by` BIGINT COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  PRIMARY KEY (`category_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程分类';
CREATE TABLE `flow_definition` (
  `id` BIGINT NOT NULL COMMENT '主键id',
  `flow_code` VARCHAR(40) NOT NULL COMMENT '流程编码',
  `flow_name` VARCHAR(100) NOT NULL COMMENT '流程名称',
  `model_value` VARCHAR(40) NOT NULL DEFAULT 'CLASSICS' COMMENT '设计器模型（CLASSICS经典模型 MIMIC仿钉钉模型）',
  `category` VARCHAR(100) DEFAULT NULL COMMENT '流程类别',
  `version` VARCHAR(20) NOT NULL COMMENT '流程版本',
  `is_publish` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否发布（0未发布 1已发布 9失效）',
  `form_custom` CHAR(1) DEFAULT 'N' COMMENT '审批表单是否自定义（Y是 N否）',
  `form_path` VARCHAR(100) DEFAULT NULL COMMENT '审批表单路径',
  `activity_status` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '流程激活状态（0挂起 1激活）',
  `listener_type` VARCHAR(100) DEFAULT NULL COMMENT '监听器类型',
  `listener_path` VARCHAR(400) DEFAULT NULL COMMENT '监听器路径',
  `ext` VARCHAR(500) DEFAULT NULL COMMENT '业务详情 存业务表对象json字符串',
  `def_config` TEXT COMMENT '流程定义配置（自动审批等引擎配置与自定义扩展属性json）',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `create_by` VARCHAR(64) DEFAULT '' COMMENT '创建人',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '更新人',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `tenant_id` VARCHAR(40) DEFAULT NULL COMMENT '租户id',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程定义表';
CREATE TABLE `flow_event_wait` (
  `id` BIGINT NOT NULL COMMENT '主键id',
  `tenant_id` VARCHAR(40) DEFAULT NULL COMMENT '租户id',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `definition_id` BIGINT DEFAULT NULL COMMENT '流程定义id（定时启动事件必须有）',
  `instance_id` BIGINT DEFAULT NULL COMMENT '流程实例id（实例等待事件必须有）',
  `node_code` VARCHAR(100) DEFAULT NULL COMMENT '事件节点编码（定位沿用 definition_id + node_code）',
  `event_type` VARCHAR(40) NOT NULL COMMENT '事件类型（MESSAGE_START TIMER_START TIMER_CATCH MESSAGE_CATCH MESSAGE_THROW TIMER_BOUNDARY MESSAGE_BOUNDARY ERROR_CATCH ERROR_BOUNDARY TERMINATE_END MESSAGE_END）',
  `event_name` VARCHAR(100) DEFAULT NULL COMMENT '事件名称（消息事件使用）',
  `attached_task_id` BIGINT DEFAULT NULL COMMENT '边界事件关联的待办任务id',
  `trigger_type` VARCHAR(40) DEFAULT NULL COMMENT '触发策略类型（AFTER FIXED POINT_IN_TIME）',
  `trigger_interval` VARCHAR(100) DEFAULT NULL COMMENT '触发策略原始配置',
  `next_trigger_at` DATETIME DEFAULT NULL COMMENT '下次触发时间',
  `timezone` VARCHAR(40) DEFAULT NULL COMMENT '定时触发使用的时区',
  `repeat_count` INT DEFAULT NULL COMMENT '已触发次数',
  `max_repeat_count` INT DEFAULT NULL COMMENT '最大触发次数',
  `status` VARCHAR(20) NOT NULL COMMENT '等待状态（WAITING RUNNING CANCELLED RETRY DEAD）',
  `retry_count` INT DEFAULT NULL COMMENT '已重试次数',
  `max_retry_count` INT DEFAULT NULL COMMENT '最大重试次数',
  `retry_at` DATETIME DEFAULT NULL COMMENT '下次重试时间',
  `lock_owner` VARCHAR(64) DEFAULT NULL COMMENT '抢占持有者标识',
  `lock_until` DATETIME DEFAULT NULL COMMENT '抢占租约到期时间',
  `version` INT DEFAULT NULL COMMENT '乐观锁版本号',
  `payload` TEXT COMMENT '消息事件接收的业务载荷',
  `last_error` VARCHAR(500) DEFAULT NULL COMMENT '最近一次失败原因摘要',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `event_wait_instance_task` (`instance_id`, `attached_task_id`),
  KEY `event_wait_def_node_status` (`definition_id`, `node_code`, `status`),
  KEY `event_wait_name_instance_status` (`event_name`, `instance_id`, `status`),
  KEY `event_wait_status_next` (`status`, `next_trigger_at`, `id`),
  KEY `event_wait_status_retry` (`status`, `retry_at`, `id`),
  KEY `event_wait_tenant_status_next` (`tenant_id`, `status`, `next_trigger_at`, `id`),
  KEY `event_wait_tenant_status_retry` (`tenant_id`, `status`, `retry_at`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='事件等待表';
CREATE TABLE `flow_his_task` (
  `id` BIGINT NOT NULL COMMENT '主键id',
  `definition_id` BIGINT NOT NULL COMMENT '对应flow_definition表的id',
  `instance_id` BIGINT NOT NULL COMMENT '对应flow_instance表的id',
  `task_id` BIGINT NOT NULL COMMENT '对应flow_task表的id',
  `node_code` VARCHAR(100) DEFAULT NULL COMMENT '开始节点编码',
  `node_name` VARCHAR(100) DEFAULT NULL COMMENT '开始节点名称',
  `node_type` TINYINT(1) DEFAULT NULL COMMENT '开始节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）',
  `target_node_code` VARCHAR(200) DEFAULT NULL COMMENT '目标节点编码',
  `target_node_name` VARCHAR(200) DEFAULT NULL COMMENT '结束节点名称',
  `approver` VARCHAR(40) DEFAULT NULL COMMENT '审批人',
  `cooperate_type` VARCHAR(20) NOT NULL DEFAULT 'none' COMMENT '协作方式（none无 transfer转办 delegate委派 add_signer加签 remove_signer减签；行为维度，抄送/会签/票签不落此列，结果见 flow_status）',
  `collaborator` VARCHAR(500) DEFAULT NULL COMMENT '协作人',
  `skip_type` VARCHAR(10) NOT NULL COMMENT '流转类型（PASS通过 REJECT退回 NONE无动作）',
  `flow_status` VARCHAR(20) NOT NULL COMMENT '任务状态（pending待审批 pass通过 auto_pass自动审批 back退回 invalid失效 take_back拿回 copy抄送；任务结果，勿套用实例状态编码，唯一例外是撤回归档写 cancel）',
  `form_custom` CHAR(1) DEFAULT 'N' COMMENT '审批表单是否自定义（Y是 N否）',
  `form_path` VARCHAR(100) DEFAULT NULL COMMENT '审批表单路径',
  `message` VARCHAR(500) DEFAULT NULL COMMENT '审批意见',
  `variable` TEXT DEFAULT NULL COMMENT '任务变量',
  `ext` TEXT DEFAULT NULL COMMENT '业务详情 存业务表对象json字符串',
  `node_config` TEXT DEFAULT NULL COMMENT '节点配置（服务任务等引擎配置与自定义扩展属性json）',
  `create_time` DATETIME DEFAULT NULL COMMENT '任务开始时间',
  `update_time` DATETIME DEFAULT NULL COMMENT '审批完成时间',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `tenant_id` VARCHAR(40) DEFAULT NULL COMMENT '租户id',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='历史任务记录表';
CREATE TABLE `flow_instance` (
  `id` BIGINT NOT NULL COMMENT '主键id',
  `definition_id` BIGINT NOT NULL COMMENT '对应flow_definition表的id',
  `business_id` VARCHAR(40) NOT NULL COMMENT '业务id',
  `node_type` TINYINT(1) NOT NULL COMMENT '节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）',
  `node_code` VARCHAR(100) NOT NULL COMMENT '流程节点编码',
  `node_name` VARCHAR(100) DEFAULT NULL COMMENT '流程节点名称',
  `variable` TEXT COMMENT '任务变量',
  `flow_status` VARCHAR(20) NOT NULL COMMENT '实例状态（draft待提交 waiting审批中 termination终止 invalid作废 cancel撤销 finish已完成 back已退回 restart重启）',
  `activity_status` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '流程激活状态（0挂起 1激活）',
  `def_json` TEXT COMMENT '流程定义json',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `create_by` VARCHAR(64) DEFAULT '' COMMENT '创建人',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '更新人',
  `ext` VARCHAR(500) DEFAULT NULL COMMENT '扩展字段，预留给业务系统使用',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `tenant_id` VARCHAR(40) DEFAULT NULL COMMENT '租户id',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程实例表';
CREATE TABLE `flow_instance_biz_ext` (
  `id` BIGINT NOT NULL COMMENT '主键id',
  `create_dept` BIGINT COMMENT '创建部门',
  `create_by` BIGINT COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `business_code` VARCHAR(255) COMMENT '业务编码',
  `business_title` VARCHAR(1000) COMMENT '业务标题',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `instance_id` BIGINT COMMENT '流程实例Id',
  `business_id` VARCHAR(255) COMMENT '业务Id',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程实例业务扩展表';
CREATE TABLE `flow_node` (
  `id` BIGINT NOT NULL COMMENT '主键id',
  `node_type` TINYINT(1) NOT NULL COMMENT '节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）',
  `definition_id` BIGINT NOT NULL COMMENT '流程定义id',
  `node_code` VARCHAR(100) NOT NULL COMMENT '流程节点编码',
  `node_name` VARCHAR(100) DEFAULT NULL COMMENT '流程节点名称',
  `permission_flag` VARCHAR(200) DEFAULT NULL COMMENT '权限标识（权限类型:权限标识，可以多个，用@@隔开)',
  `node_ratio` VARCHAR(200) DEFAULT NULL COMMENT '流程签署比例值',
  `coordinate` VARCHAR(100) DEFAULT NULL COMMENT '坐标',
  `any_node_skip` VARCHAR(100) DEFAULT NULL COMMENT '任意结点跳转',
  `listener_type` VARCHAR(100) DEFAULT NULL COMMENT '监听器类型',
  `listener_path` VARCHAR(400) DEFAULT NULL COMMENT '监听器路径',
  `form_custom` CHAR(1) DEFAULT 'N' COMMENT '审批表单是否自定义（Y是 N否）',
  `form_path` VARCHAR(100) DEFAULT NULL COMMENT '审批表单路径',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `create_by` VARCHAR(64) DEFAULT '' COMMENT '创建人',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '更新人',
  `ext` TEXT COMMENT '节点扩展属性',
  `node_config` TEXT COMMENT '节点配置（服务任务、事件等引擎节点配置json）',
  `event_type` VARCHAR(40) DEFAULT NULL COMMENT '事件类型（MESSAGE_START TIMER_START TIMER_CATCH MESSAGE_CATCH MESSAGE_THROW TIMER_BOUNDARY MESSAGE_BOUNDARY ERROR_CATCH ERROR_BOUNDARY TERMINATE_END MESSAGE_END）',
  `event_name` VARCHAR(100) DEFAULT NULL COMMENT '事件名称（消息事件使用）',
  `attached_to_node_code` VARCHAR(100) DEFAULT NULL COMMENT '边界事件附着的任务节点编码',
  `interrupting` TINYINT(1) DEFAULT NULL COMMENT '边界事件是否中断型',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `tenant_id` VARCHAR(40) DEFAULT NULL COMMENT '租户id',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程节点表';
CREATE TABLE `flow_skip` (
  `id` BIGINT NOT NULL COMMENT '主键id',
  `definition_id` BIGINT NOT NULL COMMENT '流程定义id',
  `now_node_code` VARCHAR(100) NOT NULL COMMENT '当前流程节点的编码',
  `now_node_type` TINYINT(1) DEFAULT NULL COMMENT '当前节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）',
  `next_node_code` VARCHAR(100) NOT NULL COMMENT '下一个流程节点的编码',
  `next_node_type` TINYINT(1) DEFAULT NULL COMMENT '下一个节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）',
  `skip_name` VARCHAR(100) DEFAULT NULL COMMENT '跳转名称',
  `skip_type` VARCHAR(40) DEFAULT NULL COMMENT '跳转类型（PASS审批通过 REJECT退回）',
  `skip_condition` VARCHAR(200) DEFAULT NULL COMMENT '跳转条件',
  `coordinate` VARCHAR(100) DEFAULT NULL COMMENT '坐标',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `create_by` VARCHAR(64) DEFAULT '' COMMENT '创建人',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '更新人',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `tenant_id` VARCHAR(40) DEFAULT NULL COMMENT '租户id',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='节点跳转关联表';
CREATE TABLE `flow_spel` (
  `id` BIGINT NOT NULL COMMENT '主键id',
  `component_name` VARCHAR(255) DEFAULT NULL COMMENT '组件名称',
  `method_name` VARCHAR(255) DEFAULT NULL COMMENT '方法名',
  `method_params` VARCHAR(255) DEFAULT NULL COMMENT '参数',
  `view_spel` VARCHAR(255) DEFAULT NULL COMMENT '预览spel表达式',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `status` CHAR(1) DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程spel表达式定义表';
CREATE TABLE `flow_task` (
  `id` BIGINT NOT NULL COMMENT '主键id',
  `definition_id` BIGINT NOT NULL COMMENT '对应flow_definition表的id',
  `instance_id` BIGINT NOT NULL COMMENT '对应flow_instance表的id',
  `node_code` VARCHAR(100) NOT NULL COMMENT '节点编码',
  `node_name` VARCHAR(100) DEFAULT NULL COMMENT '节点名称',
  `node_type` TINYINT(1) NOT NULL COMMENT '节点类型（0开始节点 1中间节点 2结束节点 3互斥网关 4并行网关）',
  `flow_status` VARCHAR(20) NOT NULL COMMENT '任务状态（pending待审批 pass通过 auto_pass自动审批 back退回 invalid失效 take_back拿回 copy抄送；任务结果，勿套用实例状态编码）',
  `form_custom` CHAR(1) DEFAULT 'N' COMMENT '审批表单是否自定义（Y是 N否）',
  `form_path` VARCHAR(100) DEFAULT NULL COMMENT '审批表单路径',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `create_by` VARCHAR(64) DEFAULT '' COMMENT '创建人',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '更新人',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `tenant_id` VARCHAR(40) DEFAULT NULL COMMENT '租户id',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='待办任务表';
CREATE TABLE `flow_user` (
  `id` BIGINT NOT NULL COMMENT '主键id',
  `type` CHAR(1) NOT NULL COMMENT '人员类型（1待办任务的审批人权限 2待办任务的转办人权限 3待办任务的委托人权限 4待办任务的抄送人）',
  `processed_by` VARCHAR(80) DEFAULT NULL COMMENT '权限人',
  `associated` BIGINT NOT NULL COMMENT '关联id（待办任务id；抄送人记录为 flow_his_task.id）',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `create_by` VARCHAR(80) DEFAULT NULL COMMENT '创建人',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  `update_by` VARCHAR(64) DEFAULT '' COMMENT '创建人',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志',
  `tenant_id` VARCHAR(40) DEFAULT NULL COMMENT '租户id',
  PRIMARY KEY (`id`),
  KEY `user_associated` (`associated`),
  KEY `user_processed_type` (`processed_by`, `type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程用户表';
CREATE TABLE `gen_table` (
  `table_id` BIGINT NOT NULL COMMENT '编号',
  `data_name` VARCHAR(200) DEFAULT '' COMMENT '数据源名称',
  `table_name` VARCHAR(200) DEFAULT '' COMMENT '表名称',
  `table_comment` VARCHAR(500) DEFAULT '' COMMENT '表描述',
  `class_name` VARCHAR(100) DEFAULT '' COMMENT '实体类名称',
  `tpl_category` VARCHAR(200) DEFAULT 'crud' COMMENT '使用的模板（crud单表操作 tree树表操作）',
  `frontend_type` VARCHAR(30) DEFAULT 'vue' COMMENT '前端模板类型',
  `package_name` VARCHAR(100) COMMENT '生成包路径',
  `module_name` VARCHAR(30) COMMENT '生成模块名',
  `business_name` VARCHAR(30) COMMENT '生成业务名',
  `function_name` VARCHAR(50) COMMENT '生成功能名',
  `function_author` VARCHAR(50) COMMENT '生成功能作者',
  `gen_type` CHAR(1) DEFAULT '0' COMMENT '生成代码方式（0zip压缩包 1自定义路径）',
  `gen_path` VARCHAR(200) DEFAULT '/' COMMENT '生成路径（不填默认项目路径）',
  `options` VARCHAR(1000) COMMENT '其它生成选项',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`table_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='代码生成业务表';
CREATE TABLE `gen_table_column` (
  `column_id` BIGINT NOT NULL COMMENT '编号',
  `table_id` BIGINT COMMENT '归属表编号',
  `column_name` VARCHAR(200) COMMENT '列名称',
  `column_comment` VARCHAR(500) COMMENT '列描述',
  `column_type` VARCHAR(100) COMMENT '列类型',
  `java_type` VARCHAR(500) COMMENT 'JAVA类型',
  `java_field` VARCHAR(200) COMMENT 'JAVA字段名',
  `is_pk` CHAR(1) COMMENT '是否主键（1是）',
  `is_increment` CHAR(1) COMMENT '是否自增（1是）',
  `is_required` CHAR(1) COMMENT '是否必填（1是）',
  `is_insert` CHAR(1) COMMENT '是否为插入字段（1是）',
  `is_edit` CHAR(1) COMMENT '是否编辑字段（1是）',
  `is_list` CHAR(1) COMMENT '是否列表字段（1是）',
  `is_query` CHAR(1) COMMENT '是否查询字段（1是）',
  `query_type` VARCHAR(200) DEFAULT 'EQ' COMMENT '查询方式（等于、不等于、大于、小于、范围）',
  `html_type` VARCHAR(200) COMMENT '显示类型（文本框、文本域、下拉框、复选框、单选框、日期控件）',
  `dict_type` VARCHAR(200) DEFAULT '' COMMENT '字典类型',
  `sort` INT COMMENT '排序',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  PRIMARY KEY (`column_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='代码生成业务表字段';
CREATE TABLE `sai_agent` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(255) NOT NULL COMMENT '智能体名称',
  `description` TEXT COMMENT '智能体描述',
  `avatar` VARCHAR(512) COMMENT '头像URL',
  `instruction` TEXT COMMENT '系统指令(System Prompt)',
  `greeting` TEXT COMMENT '欢迎语',
  `preset_questions` TEXT COMMENT '预设问题列表（JSON数组字符串）',
  `chat_model_id` BIGINT COMMENT '关联的对话模型ID',
  `memory_enabled` TINYINT(1) DEFAULT 0 COMMENT '是否启用记忆库',
  `mcp_enabled` TINYINT(1) DEFAULT 0 COMMENT '是否启用MCP',
  `skill_enabled` TINYINT(1) DEFAULT 0 COMMENT '是否启用Skill',
  `web_search_enabled` TINYINT(1) DEFAULT 0 COMMENT '是否启用联网搜索',
  `rag_enabled` TINYINT(1) DEFAULT 0 COMMENT '是否启用RAG',
  `rag_ids` VARCHAR(64) COMMENT '绑定的RAG ID列表，逗号分隔，最多5个',
  `rag_call_mode` TINYINT DEFAULT 1 COMMENT 'RAG调用方式: 1=智能调用 2=强制调用',
  `short_term_memory_size` INT DEFAULT 20 COMMENT '短期记忆滑动窗口保留条数',
  `creator_id` BIGINT COMMENT '创建者用户ID',
  `is_featured` TINYINT(1) DEFAULT 0 COMMENT '是否精选',
  `view_count` INT DEFAULT 0 COMMENT '浏览次数',
  `status` TINYINT DEFAULT 1 COMMENT '状态: 1-活跃 2-非活跃 3-已废弃 4-已禁用',
  `config` TEXT COMMENT '扩展配置(预留)',
  `app_id` VARCHAR(128) COMMENT '关联应用ID(NULL=本地执行)',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_creator` (`creator_id`),
  KEY `idx_agent_featured` (`is_featured`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='智能体表';
CREATE TABLE `sai_agent_conversation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `agent_id` BIGINT NOT NULL COMMENT '智能体ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `conversation_id` VARCHAR(64) NOT NULL COMMENT '对话ID(UUID)',
  `title` VARCHAR(255) COMMENT '对话标题',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_conv_agent` (`agent_id`),
  UNIQUE KEY `uk_conv_id` (`conversation_id`),
  KEY `idx_agent_conv_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='智能体对话表';
CREATE TABLE `sai_agent_conversation_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `agent_id` BIGINT NOT NULL COMMENT '智能体ID',
  `conversation_id` VARCHAR(64) NOT NULL COMMENT '对话ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `role` VARCHAR(16) DEFAULT 'user' COMMENT 'user/assistant',
  `content` TEXT COMMENT '消息内容',
  `thinking` TEXT COMMENT '思考过程（仅assistant）',
  `metadata` LONGTEXT DEFAULT NULL COMMENT '消息扩展元数据JSON',
  `status` INT DEFAULT 1 COMMENT '1=成功,2=失败,3=进行中',
  `input_tokens` INT DEFAULT 0 COMMENT '输入Token数（prompt）',
  `output_tokens` INT DEFAULT 0 COMMENT '输出Token数（completion）',
  `cache_tokens` INT DEFAULT 0 COMMENT '缓存命中Token数',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_rec_conv` (`conversation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='智能体对话消息记录';
CREATE TABLE `sai_agent_mcp_server` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `agent_id` BIGINT NOT NULL COMMENT '智能体ID',
  `mcp_server_id` BIGINT NOT NULL COMMENT 'MCP服务ID',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_mcp_agent` (`agent_id`),
  KEY `idx_agent_mcp_server` (`mcp_server_id`),
  UNIQUE KEY `uk_agent_mcp` (`agent_id`, `mcp_server_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='智能体MCP服务关联表';
CREATE TABLE `sai_agent_skill` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `agent_id` BIGINT NOT NULL COMMENT '智能体ID',
  `skill_id` BIGINT NOT NULL COMMENT 'Skill ID',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_skill_agent` (`agent_id`),
  KEY `idx_agent_skill_skill` (`skill_id`),
  UNIQUE KEY `uk_agent_skill` (`agent_id`, `skill_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='智能体Skill关联表';
CREATE TABLE `sai_agent_usage_stat` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `agent_id` BIGINT NOT NULL COMMENT '智能体ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `message_count` INT DEFAULT 0 COMMENT '消息条数',
  `conversation_count` INT DEFAULT 0 COMMENT '对话轮次',
  `stat_date` DATE NOT NULL COMMENT '统计日期',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_usage_agent` (`agent_id`),
  KEY `idx_usage_date` (`stat_date`),
  UNIQUE KEY `uk_agent_user_date` (`agent_id`, `user_id`, `stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='智能体使用统计';
CREATE TABLE `sai_app` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `app_id` VARCHAR(128) NOT NULL COMMENT '应用唯一标识',
  `app_name` VARCHAR(255) NOT NULL COMMENT '应用名称',
  `description` VARCHAR(512) COMMENT '应用描述',
  `token` VARCHAR(128) NOT NULL COMMENT '通信认证令牌',
  `route_strategy` VARCHAR(32) DEFAULT 'LEAST_LOAD' COMMENT '路由策略',
  `status` TINYINT(1) DEFAULT 1 COMMENT '1=启用, 0=停用',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_app_id` (`app_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='客户端应用';
CREATE TABLE `sai_client_node` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `app_id` VARCHAR(128) NOT NULL COMMENT '所属应用ID',
  `host_id` VARCHAR(128) NOT NULL COMMENT '客户端实例唯一标识',
  `host_ip` VARCHAR(64) NOT NULL COMMENT '客户端IP',
  `grpc_port` INT NOT NULL COMMENT '客户端gRPC端口',
  `max_concurrent` INT DEFAULT 10 COMMENT '最大并发对话数',
  `active_chats` INT DEFAULT 0 COMMENT '当前活跃对话数',
  `supported_providers` TEXT COMMENT '支持的模型提供商(JSON数组)',
  `labels` TEXT COMMENT '路由标签',
  `expire_dt` DATETIME NOT NULL COMMENT '过期时间(心跳更新)',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_app_expire` (`app_id`, `expire_dt`),
  UNIQUE KEY `uk_client_node` (`app_id`, `host_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI客户端实例节点';
CREATE TABLE `sai_mcp_server` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(255) NOT NULL COMMENT 'MCP服务名称',
  `description` TEXT COMMENT 'MCP服务描述',
  `transport_type` TINYINT(1) DEFAULT 1 COMMENT '传输类型: 1-SSE 2-Streamable HTTP 3-Stdio',
  `base_uri` VARCHAR(1024) COMMENT '服务基础地址(SSE/Streamable HTTP时使用)',
  `endpoint` VARCHAR(1024) COMMENT '端点路径(SSE/Streamable HTTP时可选)',
  `command` VARCHAR(1024) COMMENT 'Stdio命令(Stdio时必填)',
  `args` TEXT COMMENT 'Stdio命令参数(JSON数组)',
  `env_vars` TEXT COMMENT 'Stdio环境变量(JSON对象)',
  `timeout` BIGINT DEFAULT 60000 COMMENT '超时时间(毫秒)',
  `headers` TEXT COMMENT '请求头(JSON对象)',
  `last_connect_dt` TIMESTAMP COMMENT '最后连接时间',
  `creator_id` BIGINT COMMENT '创建者用户ID',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_mcp_server_creator` (`creator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='MCP服务配置表';
CREATE TABLE `sai_model_config` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `provider_id` BIGINT NOT NULL COMMENT '提供商ID',
  `model_name` VARCHAR(255) NOT NULL COMMENT '模型名称',
  `model_key` VARCHAR(100) NOT NULL COMMENT '模型标识符',
  `model_type` VARCHAR(50) NOT NULL COMMENT '模型类型(CHAT/EMBEDDING/RERANKER/IMAGE/SPEECH)',
  `adapter_key` VARCHAR(100) COMMENT '底层协议适配器标识(openai-compatible/http等)',
  `description` VARCHAR(1000) COMMENT '模型描述',
  `api_key` VARCHAR(1000) COMMENT 'API密钥(加密存储)',
  `api_endpoint` VARCHAR(500) COMMENT 'API端点URL',
  `config_json` TEXT COMMENT '模型参数配置(JSON格式)',
  `owner_id` BIGINT COMMENT '所有者ID(NULL=全局,具体值=用户ID)',
  `scope` VARCHAR(20) NOT NULL DEFAULT 'GLOBAL' COMMENT '作用域(GLOBAL/PERSONAL)',
  `is_default` TINYINT(1) DEFAULT 0 COMMENT '是否为默认模型',
  `is_enabled` TINYINT(1) DEFAULT 1 COMMENT '是否启用',
  `created_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_is_default` (`is_default`),
  KEY `idx_model_key` (`model_key`),
  KEY `idx_owner_id` (`owner_id`),
  KEY `fk_provider_id` (`provider_id`),
  KEY `idx_scope` (`scope`),
  KEY `idx_model_type_enabled` (`model_type`, `is_enabled`),
  KEY `idx_provider_model_type` (`provider_id`, `model_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI模型配置表';
CREATE TABLE `sai_model_provider` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `provider_name` VARCHAR(255) NOT NULL COMMENT '提供商名称',
  `provider_key` VARCHAR(50) NOT NULL COMMENT '提供商标识符',
  `description` TEXT COMMENT '提供商描述',
  `icon_url` VARCHAR(500) COMMENT 'LOGO图标URL',
  `is_enabled` TINYINT(1) DEFAULT 1 COMMENT '是否启用',
  `created_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_is_enabled` (`is_enabled`),
  UNIQUE KEY `uk_provider_key` (`provider_key`),
  UNIQUE KEY `uk_provider_name` (`provider_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI模型提供商表';
CREATE TABLE `sai_model_usage_stat` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `model_id` BIGINT NOT NULL COMMENT '模型ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `total_calls` BIGINT DEFAULT 0 COMMENT '总调用次数',
  `success_calls` BIGINT DEFAULT 0 COMMENT '成功调用次数',
  `failed_calls` BIGINT DEFAULT 0 COMMENT '失败调用次数',
  `total_tokens_used` BIGINT DEFAULT 0 COMMENT '总Token使用量',
  `total_cost` DECIMAL(18,8) DEFAULT 0 COMMENT '总费用',
  `avg_response_time` BIGINT DEFAULT 0 COMMENT '平均响应时间(毫秒)',
  `last_used_dt` TIMESTAMP DEFAULT NULL COMMENT '最后使用时间',
  `created_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_last_used_dt` (`last_used_dt`),
  KEY `idx_model_id` (`model_id`),
  KEY `idx_user_id` (`user_id`),
  UNIQUE KEY `unique_model_user` (`model_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='模型使用统计表';
CREATE TABLE `sai_openapi_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `app_id` VARCHAR(128) NOT NULL COMMENT '关联 sai_app.app_id',
  `open_id` VARCHAR(64) NOT NULL COMMENT '平台分配的唯一标识（UUID）',
  `platform_user_id` BIGINT NOT NULL COMMENT '关联 sai_user.id，注册时自动创建',
  `external_id` VARCHAR(256) DEFAULT NULL COMMENT '外部系统的用户标识（可选，幂等用）',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_open_id` (`open_id`),
  KEY `idx_platform_user` (`platform_user_id`),
  UNIQUE KEY `uk_app_external` (`app_id`, `external_id`),
  UNIQUE KEY `uk_app_open` (`app_id`, `open_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='OpenAPI 外部用户映射表';
CREATE TABLE `sai_rag` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(255) NOT NULL,
  `description` TEXT,
  `icon` VARCHAR(512),
  `embedding_model_id` BIGINT NOT NULL,
  `dimension_of_vector_model` INT NOT NULL COMMENT '向量维度',
  `rerank_model_id` BIGINT,
  `search_engine_instance_id` BIGINT,
  `vector_store_instance_id` BIGINT,
  `search_engine_enable` TINYINT(1) DEFAULT 0,
  `delimiter` VARCHAR(32) DEFAULT '

',
  `rag_enhancement` TEXT,
  `config` TEXT DEFAULT NULL COMMENT 'RAG检索和问答的页面配置参数',
  `dedup_strategy` TINYINT(1) NOT NULL DEFAULT 2 COMMENT '去重策略: 0=NONE 1=BY_NAME 2=BY_CONTENT 3=BY_NAME_OR_CONTENT',
  `dedup_action` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '冲突动作: 0=REJECT 1=SKIP 2=OVERWRITE',
  `upload_confirm` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '上传前二次确认: 0-关 1-开',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
CREATE TABLE `sai_rag_chunk` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `rag_id` BIGINT NOT NULL,
  `document_id` BIGINT NOT NULL,
  `paragraph_index` INT,
  `chunk_index` INT,
  `content` TEXT,
  `token_count` INT,
  `vector_id` VARCHAR(128),
  `content_hash` VARCHAR(64) DEFAULT NULL COMMENT 'chunk内容SHA-256，用于向量去重',
  `source_type` VARCHAR(20) NOT NULL DEFAULT 'TEXT' COMMENT 'chunk来源类型：TEXT文本、IMAGE图片',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_rag_chunk_document` (`document_id`),
  KEY `idx_rag_chunk_rag` (`rag_id`),
  KEY `idx_chunk_rag_hash` (`rag_id`, `content_hash`),
  KEY `idx_chunk_rag_source_type` (`rag_id`, `source_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
CREATE TABLE `sai_rag_document` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `rag_id` BIGINT NOT NULL,
  `name` VARCHAR(255),
  `file_type` VARCHAR(32),
  `source_type` VARCHAR(32),
  `source_path` VARCHAR(1024),
  `storage_path` VARCHAR(1024),
  `storage_type` VARCHAR(32) DEFAULT 'LOCAL',
  `file_size` BIGINT DEFAULT 0,
  `content` TEXT,
  `status` TINYINT(1) DEFAULT 0 COMMENT '状态: 0-待处理 1-解析中 2-处理中 3-处理完成 4-处理失败',
  `error_msg` TEXT,
  `chunk_count` INT DEFAULT 0,
  `page_count` INT DEFAULT 0 COMMENT 'Docling parse page count',
  `element_count` INT DEFAULT 0 COMMENT 'Docling parse element count',
  `table_count` INT DEFAULT 0 COMMENT 'Docling parse table count',
  `image_count` INT DEFAULT 0 COMMENT 'Docling parse image count',
  `parse_time` INT DEFAULT 0 COMMENT 'Parse duration in milliseconds',
  `md_content` LONGTEXT DEFAULT NULL COMMENT 'Docling markdown content',
  `doc_metadata` LONGTEXT DEFAULT NULL COMMENT 'Docling document metadata JSON',
  `content_hash` VARCHAR(64) DEFAULT NULL COMMENT '文件内容SHA-256哈希，用于去重',
  `resource_id` BIGINT DEFAULT NULL COMMENT '关联资源库 sai_resource.id',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_rag_doc_rag` (`rag_id`),
  KEY `idx_rag_doc_resource` (`resource_id`),
  KEY `idx_rag_content_hash` (`rag_id`, `content_hash`),
  KEY `idx_rag_name` (`rag_id`, `name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
CREATE TABLE `sai_rag_document_image` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `rag_id` BIGINT NOT NULL,
  `document_id` BIGINT NOT NULL,
  `chunk_id` BIGINT DEFAULT NULL,
  `resource_id` BIGINT DEFAULT NULL,
  `image_index` INT,
  `image_url` VARCHAR(1024),
  `caption` TEXT,
  `figure_no` VARCHAR(64),
  `figure_title` VARCHAR(512),
  `section_title` VARCHAR(512),
  `source_page` INT,
  `document_name` VARCHAR(255),
  `ocr_text` TEXT,
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_rag_doc_image_chunk` (`chunk_id`),
  KEY `idx_rag_doc_image_document` (`document_id`),
  KEY `idx_rag_doc_image_rag` (`rag_id`),
  KEY `idx_rag_doc_image_resource` (`resource_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
CREATE TABLE `sai_resource` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `storage_key` VARCHAR(512) NOT NULL COMMENT '存储键（相对路径或对象Key）',
  `original_name` VARCHAR(255) NOT NULL COMMENT '原始文件名',
  `file_size` BIGINT DEFAULT 0 COMMENT '文件大小(bytes)',
  `mime_type` VARCHAR(128) COMMENT 'MIME类型',
  `storage_type` VARCHAR(32) NOT NULL DEFAULT 'LOCAL' COMMENT '存储类型: LOCAL/MINIO',
  `access_url` VARCHAR(1024) COMMENT '访问URL',
  `biz_type` VARCHAR(64) NOT NULL DEFAULT 'GENERAL' COMMENT '业务类型: AVATAR/ATTACHMENT/DOCUMENT/GENERAL',
  `biz_id` BIGINT COMMENT '关联业务ID',
  `creator_id` BIGINT COMMENT '上传者ID',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_creator` (`creator_id`),
  UNIQUE KEY `uk_storage_key` (`storage_key`),
  KEY `idx_biz` (`biz_type`, `biz_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='通用资源存储';
CREATE TABLE `sai_skill` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(255) NOT NULL COMMENT 'Skill名称(从SKILL.md解析)',
  `description` TEXT COMMENT 'Skill描述(从SKILL.md解析)',
  `file_name` VARCHAR(255) COMMENT '上传的zip文件名',
  `file_path` VARCHAR(1024) COMMENT '解压后存储路径',
  `file_size` BIGINT DEFAULT 0 COMMENT '文件大小(字节)',
  `skill_content` LONGTEXT COMMENT 'SKILL.md正文内容(去除frontmatter)',
  `storage_path` VARCHAR(500) DEFAULT NULL COMMENT '对象存储相对路径前缀（如 skills/123/）',
  `version` BIGINT DEFAULT 0 COMMENT '版本号，文件变更时自增，用于缓存一致性校验',
  `has_files` TINYINT(1) DEFAULT 0 COMMENT '是否包含支撑文件（0=仅SKILL.md，1=有scripts/references等）',
  `creator_id` BIGINT COMMENT '创建者用户ID',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_skill_creator` (`creator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Skill技能包表';
CREATE TABLE `sai_skill_file` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `skill_id` BIGINT NOT NULL COMMENT 'Skill ID',
  `file_path` VARCHAR(255) NOT NULL COMMENT '文件相对路径',
  `content` LONGTEXT NOT NULL COMMENT '文件内容',
  `file_size` INT NOT NULL COMMENT '文件大小(字节)',
  `encoding` VARCHAR(50) DEFAULT 'utf-8' COMMENT '编码方式',
  `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_skill_id` (`skill_id`),
  UNIQUE KEY `uk_skill_path` (`skill_id`, `file_path`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Skill支撑文件内容表';
CREATE TABLE `sai_store_instance` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(128) NOT NULL COMMENT '实例名称',
  `category` TINYINT(1) NOT NULL COMMENT '分类: 1-向量库 2-搜索引擎',
  `type` TINYINT(1) NOT NULL COMMENT '类型: 1-PG_VECTOR 2-MILVUS 3-ELASTICSEARCH 4-PG_FULLTEXT',
  `config` TEXT DEFAULT NULL COMMENT '连接参数 JSON',
  `status` TINYINT(1) DEFAULT 1 COMMENT '状态: 0-停用 1-启用',
  `is_default` TINYINT(1) DEFAULT 0 COMMENT '是否为该 category 下默认实例',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  `update_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_store_instance_category` (`category`),
  KEY `idx_store_instance_type` (`type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='存储实例';
CREATE TABLE `sai_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `role` INT,
  `totals` INT,
  `username` VARCHAR(255),
  `nickname` VARCHAR(128) DEFAULT NULL COMMENT '用户昵称',
  `email` VARCHAR(64),
  `password` VARCHAR(255) NOT NULL,
  `resource_id` BIGINT DEFAULT NULL COMMENT '头像资源ID，关联 sai_resource.id',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `sai_user__uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
CREATE TABLE `sai_user_agent` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `agent_id` BIGINT NOT NULL COMMENT '智能体ID',
  `create_dt` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_agent_user` (`user_id`),
  UNIQUE KEY `uk_user_agent` (`user_id`, `agent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户订阅的智能体';
CREATE TABLE `sj_distributed_lock` (
  `name` VARCHAR(64) NOT NULL COMMENT '锁名称',
  `lock_until` TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '锁定时长',
  `locked_at` TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '锁定时间',
  `locked_by` VARCHAR(255) NOT NULL COMMENT '锁定者',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='锁定表';
CREATE TABLE `sj_group_config` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '组名称',
  `description` VARCHAR(256) NOT NULL DEFAULT '' COMMENT '组描述',
  `token` VARCHAR(64) NOT NULL DEFAULT 'SJ_cKqBTPzCsWA3VyuCfFoccmuIEGXjr5KT' COMMENT 'token',
  `group_status` TINYINT NOT NULL DEFAULT 0 COMMENT '组状态 0、未启用 1、启用',
  `version` INT NOT NULL COMMENT '版本号',
  `group_partition` INT NOT NULL COMMENT '分区',
  `id_generator_mode` TINYINT NOT NULL DEFAULT 1 COMMENT '唯一id生成模式 默认号段模式',
  `init_scene` TINYINT NOT NULL DEFAULT 0 COMMENT '是否初始化场景 0:否 1:是',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_namespace_id_group_name` (`namespace_id`, `group_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='组配置';
CREATE TABLE `sj_job` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `biz_id` VARCHAR(64) NOT NULL COMMENT '业务ID',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `job_name` VARCHAR(64) NOT NULL COMMENT '名称',
  `args_str` TEXT DEFAULT NULL COMMENT '执行方法参数',
  `args_type` TINYINT NOT NULL DEFAULT 1 COMMENT '参数类型 ',
  `next_trigger_at` BIGINT NOT NULL COMMENT '下次触发时间',
  `job_status` TINYINT NOT NULL DEFAULT 1 COMMENT '任务状态 0、关闭、1、开启',
  `task_type` TINYINT NOT NULL DEFAULT 1 COMMENT '任务类型 1、集群 2、广播 3、切片',
  `route_key` TINYINT NOT NULL DEFAULT 4 COMMENT '路由策略',
  `executor_type` TINYINT NOT NULL DEFAULT 1 COMMENT '执行器类型',
  `executor_info` VARCHAR(255) DEFAULT NULL COMMENT '执行器名称',
  `trigger_type` TINYINT NOT NULL COMMENT '触发类型 1.CRON 表达式 2. 固定时间',
  `trigger_interval` VARCHAR(255) NOT NULL COMMENT '间隔时长',
  `block_strategy` TINYINT NOT NULL DEFAULT 1 COMMENT '阻塞策略 1、丢弃 2、覆盖 3、并行 4、恢复',
  `executor_timeout` INT NOT NULL DEFAULT 0 COMMENT '任务执行超时时间，单位秒',
  `max_retry_times` INT NOT NULL DEFAULT 0 COMMENT '最大重试次数',
  `parallel_num` INT NOT NULL DEFAULT 1 COMMENT '并行数',
  `retry_interval` INT NOT NULL DEFAULT 0 COMMENT '重试间隔(s)',
  `bucket_index` INT NOT NULL DEFAULT 0 COMMENT 'bucket',
  `resident` TINYINT NOT NULL DEFAULT 0 COMMENT '是否是常驻任务',
  `notify_ids` VARCHAR(128) NOT NULL DEFAULT '' COMMENT '通知告警场景配置id列表',
  `owner_id` BIGINT DEFAULT NULL COMMENT '负责人id',
  `labels` VARCHAR(512) DEFAULT '' COMMENT '标签',
  `description` VARCHAR(256) NOT NULL DEFAULT '' COMMENT '描述',
  `ext_attrs` VARCHAR(256) DEFAULT '' COMMENT '扩展字段',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除 1、删除',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `sj_job__idx_create_dt` (`create_dt`),
  KEY `idx_job_status_bucket_index` (`job_status`, `bucket_index`),
  UNIQUE KEY `uk_sj_job_01` (`namespace_id`, `biz_id`),
  KEY `sj_job__idx_namespace_id_group_name` (`namespace_id`, `group_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务信息';
CREATE TABLE `sj_job_executor` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `executor_info` VARCHAR(256) NOT NULL COMMENT '任务执行器名称',
  `executor_type` VARCHAR(3) NOT NULL COMMENT '1:java 2:python 3:go',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `sj_job_executor__idx_create_dt` (`create_dt`),
  KEY `sj_job_executor__idx_namespace_id_group_name` (`namespace_id`, `group_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务执行器信息';
CREATE TABLE `sj_job_log_message` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `job_id` BIGINT NOT NULL COMMENT '任务信息id',
  `task_batch_id` BIGINT NOT NULL COMMENT '任务批次id',
  `task_id` BIGINT NOT NULL COMMENT '调度任务id',
  `message` LONGTEXT NOT NULL COMMENT '调度信息',
  `log_num` INT NOT NULL DEFAULT 1 COMMENT '日志数量',
  `real_time` BIGINT NOT NULL DEFAULT 0 COMMENT '上报时间',
  `ext_attrs` VARCHAR(256) DEFAULT '' COMMENT '扩展字段',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `sj_job_log_message__idx_create_dt` (`create_dt`),
  KEY `sj_job_log_message__idx_namespace_id_group_name` (`namespace_id`, `group_name`),
  KEY `idx_task_batch_id_task_id` (`task_batch_id`, `task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='调度日志';
CREATE TABLE `sj_job_summary` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '组名称',
  `business_id` BIGINT NOT NULL COMMENT '业务id (job_id或workflow_id)',
  `system_task_type` TINYINT NOT NULL DEFAULT 3 COMMENT '任务类型 3、JOB任务 4、WORKFLOW任务',
  `trigger_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '统计时间',
  `success_num` INT NOT NULL DEFAULT 0 COMMENT '执行成功-日志数量',
  `fail_num` INT NOT NULL DEFAULT 0 COMMENT '执行失败-日志数量',
  `fail_reason` VARCHAR(512) NOT NULL DEFAULT '' COMMENT '失败原因',
  `stop_num` INT NOT NULL DEFAULT 0 COMMENT '执行失败-日志数量',
  `stop_reason` VARCHAR(512) NOT NULL DEFAULT '' COMMENT '失败原因',
  `cancel_num` INT NOT NULL DEFAULT 0 COMMENT '执行失败-日志数量',
  `cancel_reason` VARCHAR(512) NOT NULL DEFAULT '' COMMENT '失败原因',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `idx_namespace_id_group_name_business_id` (`namespace_id`, `group_name`, `business_id`),
  UNIQUE KEY `uk_trigger_at_system_task_type_business_id` (`trigger_at`, `system_task_type`, `business_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='DashBoard_Job';
CREATE TABLE `sj_job_task` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `job_id` BIGINT NOT NULL COMMENT '任务信息id',
  `task_batch_id` BIGINT NOT NULL COMMENT '调度任务id',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父执行器id',
  `task_status` TINYINT NOT NULL DEFAULT 0 COMMENT '执行的状态 0、失败 1、成功',
  `retry_count` INT NOT NULL DEFAULT 0 COMMENT '重试次数',
  `mr_stage` TINYINT DEFAULT NULL COMMENT '动态分片所处阶段 1:map 2:reduce 3:mergeReduce',
  `leaf` TINYINT NOT NULL DEFAULT 1 COMMENT '叶子节点',
  `task_name` VARCHAR(255) NOT NULL DEFAULT '' COMMENT '任务名称',
  `client_info` VARCHAR(128) DEFAULT NULL COMMENT '客户端地址 clientId#ip:port',
  `wf_context` TEXT DEFAULT NULL COMMENT '工作流全局上下文',
  `result_message` TEXT NOT NULL COMMENT '执行结果',
  `args_str` TEXT DEFAULT NULL COMMENT '执行方法参数',
  `args_type` TINYINT NOT NULL DEFAULT 1 COMMENT '参数类型 ',
  `ext_attrs` VARCHAR(256) DEFAULT '' COMMENT '扩展字段',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `sj_job_task__idx_create_dt` (`create_dt`),
  KEY `sj_job_task__idx_namespace_id_group_name` (`namespace_id`, `group_name`),
  KEY `idx_task_batch_id_task_status` (`task_batch_id`, `task_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务实例';
CREATE TABLE `sj_job_task_batch` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `job_id` BIGINT NOT NULL COMMENT '任务id',
  `workflow_node_id` BIGINT NOT NULL DEFAULT 0 COMMENT '工作流节点id',
  `parent_workflow_node_id` BIGINT NOT NULL DEFAULT 0 COMMENT '工作流任务父批次id',
  `workflow_task_batch_id` BIGINT NOT NULL DEFAULT 0 COMMENT '工作流任务批次id',
  `task_batch_status` TINYINT NOT NULL DEFAULT 0 COMMENT '任务批次状态 0、失败 1、成功',
  `operation_reason` TINYINT NOT NULL DEFAULT 0 COMMENT '操作原因',
  `execution_at` BIGINT NOT NULL DEFAULT 0 COMMENT '任务执行时间',
  `system_task_type` TINYINT NOT NULL DEFAULT 3 COMMENT '任务类型 3、JOB任务 4、WORKFLOW任务',
  `parent_id` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '父节点',
  `ext_attrs` VARCHAR(256) DEFAULT '' COMMENT '扩展字段',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除 1、删除',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `sj_job_task_batch__idx_create_dt` (`create_dt`),
  KEY `sj_job_task_batch__idx_job_id_task_batch_status` (`job_id`, `task_batch_status`),
  KEY `sj_job_task_batch__idx_namespace_id_group_name` (`namespace_id`, `group_name`),
  KEY `idx_workflow_task_batch_id_workflow_node_id` (`workflow_task_batch_id`, `workflow_node_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务批次';
CREATE TABLE `sj_namespace` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(64) NOT NULL COMMENT '名称',
  `unique_id` VARCHAR(64) NOT NULL COMMENT '唯一id',
  `description` VARCHAR(256) NOT NULL DEFAULT '' COMMENT '描述',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除 1、删除',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `idx_name` (`name`),
  UNIQUE KEY `uk_unique_id` (`unique_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='命名空间';
CREATE TABLE `sj_notify_config` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `notify_name` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '通知名称',
  `system_task_type` TINYINT NOT NULL DEFAULT 3 COMMENT '任务类型 1. 重试任务 2. 重试回调 3、JOB任务 4、WORKFLOW任务',
  `notify_status` TINYINT NOT NULL DEFAULT 0 COMMENT '通知状态 0、未启用 1、启用',
  `recipient_ids` VARCHAR(128) NOT NULL COMMENT '接收人id列表',
  `notify_threshold` INT NOT NULL DEFAULT 0 COMMENT '通知阈值',
  `notify_scene` TINYINT NOT NULL DEFAULT 0 COMMENT '通知场景',
  `rate_limiter_status` TINYINT NOT NULL DEFAULT 0 COMMENT '限流状态 0、未启用 1、启用',
  `rate_limiter_threshold` INT NOT NULL DEFAULT 0 COMMENT '每秒限流阈值',
  `description` VARCHAR(256) NOT NULL DEFAULT '' COMMENT '描述',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `sj_notify_config__idx_namespace_id_group_name_scene_name` (`namespace_id`, `group_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='通知配置';
CREATE TABLE `sj_notify_recipient` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `recipient_name` VARCHAR(64) NOT NULL COMMENT '接收人名称',
  `notify_type` TINYINT NOT NULL DEFAULT 0 COMMENT '通知类型 1、钉钉 2、邮件 3、企业微信 4 飞书 5 webhook',
  `notify_attribute` VARCHAR(512) NOT NULL COMMENT '配置属性',
  `description` VARCHAR(256) NOT NULL DEFAULT '' COMMENT '描述',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `idx_namespace_id` (`namespace_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='告警通知接收人';
CREATE TABLE `sj_retry` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `group_id` BIGINT NOT NULL COMMENT '组Id',
  `scene_name` VARCHAR(64) NOT NULL COMMENT '场景名称',
  `scene_id` BIGINT NOT NULL COMMENT '场景ID',
  `idempotent_id` VARCHAR(64) NOT NULL COMMENT '幂等id',
  `biz_no` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '业务编号',
  `executor_name` VARCHAR(512) NOT NULL DEFAULT '' COMMENT '执行器名称',
  `args_str` TEXT NOT NULL COMMENT '执行方法参数',
  `ext_attrs` TEXT NOT NULL COMMENT '扩展字段',
  `serializer_name` VARCHAR(32) NOT NULL DEFAULT 'jackson' COMMENT '执行方法参数序列化器名称',
  `next_trigger_at` BIGINT NOT NULL COMMENT '下次触发时间',
  `retry_count` INT NOT NULL DEFAULT 0 COMMENT '重试次数',
  `retry_status` TINYINT NOT NULL DEFAULT 0 COMMENT '重试状态 0、重试中 1、成功 2、最大重试次数',
  `task_type` TINYINT NOT NULL DEFAULT 1 COMMENT '任务类型 1、重试数据 2、回调数据',
  `bucket_index` INT NOT NULL DEFAULT 0 COMMENT 'bucket',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父节点id',
  `deleted` BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `sj_retry__idx_biz_no` (`biz_no`),
  KEY `sj_retry__idx_create_dt` (`create_dt`),
  KEY `sj_retry__idx_idempotent_id` (`idempotent_id`),
  KEY `idx_parent_id` (`parent_id`),
  KEY `idx_retry_status_bucket_index` (`retry_status`, `bucket_index`),
  UNIQUE KEY `uk_scene_tasktype_idempotentid_deleted` (`scene_id`, `task_type`, `idempotent_id`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='重试信息表';
CREATE TABLE `sj_retry_dead_letter` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `group_id` BIGINT NOT NULL COMMENT '组Id',
  `scene_name` VARCHAR(64) NOT NULL COMMENT '场景名称',
  `scene_id` BIGINT NOT NULL COMMENT '场景ID',
  `idempotent_id` VARCHAR(64) NOT NULL COMMENT '幂等id',
  `biz_no` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '业务编号',
  `executor_name` VARCHAR(512) NOT NULL DEFAULT '' COMMENT '执行器名称',
  `serializer_name` VARCHAR(32) NOT NULL DEFAULT 'jackson' COMMENT '执行方法参数序列化器名称',
  `args_str` TEXT NOT NULL COMMENT '执行方法参数',
  `ext_attrs` TEXT NOT NULL COMMENT '扩展字段',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `sj_retry_dead_letter__idx_biz_no` (`biz_no`),
  KEY `sj_retry_dead_letter__idx_create_dt` (`create_dt`),
  KEY `sj_retry_dead_letter__idx_idempotent_id` (`idempotent_id`),
  KEY `sj_retry_dead_letter__idx_namespace_id_group_name_5b121967` (`namespace_id`, `group_name`, `scene_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='死信队列表';
CREATE TABLE `sj_retry_scene_config` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `scene_name` VARCHAR(64) NOT NULL COMMENT '场景名称',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `scene_status` TINYINT NOT NULL DEFAULT 0 COMMENT '组状态 0、未启用 1、启用',
  `max_retry_count` INT NOT NULL DEFAULT 5 COMMENT '最大重试次数',
  `back_off` TINYINT NOT NULL DEFAULT 1 COMMENT '1、默认等级 2、固定间隔时间 3、CRON 表达式',
  `trigger_interval` VARCHAR(16) NOT NULL DEFAULT '' COMMENT '间隔时长',
  `notify_ids` VARCHAR(128) NOT NULL DEFAULT '' COMMENT '通知告警场景配置id列表',
  `deadline_request` BIGINT UNSIGNED NOT NULL DEFAULT 60000 COMMENT 'Deadline Request 调用链超时 单位毫秒',
  `executor_timeout` INT UNSIGNED NOT NULL DEFAULT 5 COMMENT '任务执行超时时间，单位秒',
  `route_key` TINYINT NOT NULL DEFAULT 4 COMMENT '路由策略',
  `block_strategy` TINYINT NOT NULL DEFAULT 1 COMMENT '阻塞策略 1、丢弃 2、覆盖 3、并行',
  `cb_status` TINYINT NOT NULL DEFAULT 0 COMMENT '回调状态 0、不开启 1、开启',
  `cb_trigger_type` TINYINT NOT NULL DEFAULT 1 COMMENT '1、默认等级 2、固定间隔时间 3、CRON 表达式',
  `cb_max_count` INT NOT NULL DEFAULT 16 COMMENT '回调的最大执行次数',
  `cb_trigger_interval` VARCHAR(16) NOT NULL DEFAULT '' COMMENT '回调的最大执行次数',
  `owner_id` BIGINT DEFAULT NULL COMMENT '负责人id',
  `labels` VARCHAR(512) DEFAULT '' COMMENT '标签',
  `description` VARCHAR(256) NOT NULL DEFAULT '' COMMENT '描述',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_namespace_id_group_name_scene_name` (`namespace_id`, `group_name`, `scene_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='场景配置';
CREATE TABLE `sj_retry_summary` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '组名称',
  `scene_name` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '场景名称',
  `trigger_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '统计时间',
  `running_num` INT NOT NULL DEFAULT 0 COMMENT '重试中-日志数量',
  `finish_num` INT NOT NULL DEFAULT 0 COMMENT '重试完成-日志数量',
  `max_count_num` INT NOT NULL DEFAULT 0 COMMENT '重试到达最大次数-日志数量',
  `suspend_num` INT NOT NULL DEFAULT 0 COMMENT '暂停重试-日志数量',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `idx_trigger_at` (`trigger_at`),
  UNIQUE KEY `uk_scene_name_trigger_at` (`namespace_id`, `group_name`, `scene_name`, `trigger_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='DashBoard_Retry';
CREATE TABLE `sj_retry_task` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `scene_name` VARCHAR(64) NOT NULL COMMENT '场景名称',
  `retry_id` BIGINT NOT NULL COMMENT '重试信息Id',
  `ext_attrs` TEXT NOT NULL COMMENT '扩展字段',
  `task_status` TINYINT NOT NULL DEFAULT 1 COMMENT '重试状态',
  `task_type` TINYINT NOT NULL DEFAULT 1 COMMENT '任务类型 1、重试数据 2、回调数据',
  `operation_reason` TINYINT NOT NULL DEFAULT 0 COMMENT '操作原因',
  `client_info` VARCHAR(128) DEFAULT NULL COMMENT '客户端地址 clientId#ip:port',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `sj_retry_task__idx_create_dt` (`create_dt`),
  KEY `idx_retry_id` (`retry_id`),
  KEY `task_status` (`task_status`),
  KEY `idx_group_name_scene_name` (`namespace_id`, `group_name`, `scene_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='重试任务表';
CREATE TABLE `sj_retry_task_log_message` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `retry_id` BIGINT NOT NULL COMMENT '重试信息Id',
  `retry_task_id` BIGINT NOT NULL COMMENT '重试任务Id',
  `message` LONGTEXT NOT NULL COMMENT '异常信息',
  `log_num` INT NOT NULL DEFAULT 1 COMMENT '日志数量',
  `real_time` BIGINT NOT NULL DEFAULT 0 COMMENT '上报时间',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `sj_retry_task_log_message__idx_create_dt` (`create_dt`),
  KEY `idx_namespace_id_group_name_retry_task_id` (`namespace_id`, `group_name`, `retry_task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务调度日志信息记录表';
CREATE TABLE `sj_server_node` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `host_id` VARCHAR(64) NOT NULL COMMENT '主机id',
  `host_ip` VARCHAR(64) NOT NULL COMMENT '机器ip',
  `host_port` INT NOT NULL COMMENT '机器端口',
  `expire_at` DATETIME NOT NULL COMMENT '过期时间',
  `node_type` TINYINT NOT NULL COMMENT '节点类型 1、客户端 2、是服务端',
  `ext_attrs` VARCHAR(256) DEFAULT '' COMMENT '扩展字段',
  `labels` VARCHAR(512) DEFAULT '' COMMENT '标签',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `idx_expire_at_node_type` (`expire_at`, `node_type`),
  UNIQUE KEY `uk_host_id_host_ip` (`host_id`, `host_ip`),
  KEY `sj_server_node__idx_namespace_id_group_name` (`namespace_id`, `group_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='服务器节点';
CREATE TABLE `sj_system_user` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` VARCHAR(64) NOT NULL COMMENT '账号',
  `password` VARCHAR(128) NOT NULL COMMENT '密码',
  `role` TINYINT NOT NULL DEFAULT 0 COMMENT '角色：1-普通用户、2-管理员',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `sj_system_user__uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统用户表';
CREATE TABLE `sj_system_user_permission` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `system_user_id` BIGINT NOT NULL COMMENT '系统用户id',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_namespace_id_group_name_system_user_id` (`namespace_id`, `group_name`, `system_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统用户权限表';
CREATE TABLE `sj_workflow` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `workflow_name` VARCHAR(64) NOT NULL COMMENT '工作流名称',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `biz_id` VARCHAR(64) NOT NULL COMMENT '业务ID',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `workflow_status` TINYINT NOT NULL DEFAULT 1 COMMENT '工作流状态 0、关闭、1、开启',
  `trigger_type` TINYINT NOT NULL COMMENT '触发类型 1.CRON 表达式 2. 固定时间',
  `trigger_interval` VARCHAR(255) NOT NULL COMMENT '间隔时长',
  `next_trigger_at` BIGINT NOT NULL COMMENT '下次触发时间',
  `block_strategy` TINYINT NOT NULL DEFAULT 1 COMMENT '阻塞策略 1、丢弃 2、覆盖 3、并行',
  `executor_timeout` INT NOT NULL DEFAULT 0 COMMENT '任务执行超时时间，单位秒',
  `description` VARCHAR(256) NOT NULL DEFAULT '' COMMENT '描述',
  `flow_info` TEXT DEFAULT NULL COMMENT '流程信息',
  `wf_context` TEXT DEFAULT NULL COMMENT '上下文',
  `notify_ids` VARCHAR(128) NOT NULL DEFAULT '' COMMENT '通知告警场景配置id列表',
  `bucket_index` INT NOT NULL DEFAULT 0 COMMENT 'bucket',
  `version` INT NOT NULL COMMENT '版本号',
  `owner_id` BIGINT DEFAULT NULL COMMENT '负责人id',
  `ext_attrs` VARCHAR(256) DEFAULT '' COMMENT '扩展字段',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除 1、删除',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `sj_workflow__idx_create_dt` (`create_dt`),
  UNIQUE KEY `uk_sj_workflow_01` (`namespace_id`, `biz_id`),
  KEY `sj_workflow__idx_namespace_id_group_name` (`namespace_id`, `group_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工作流';
CREATE TABLE `sj_workflow_node` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `node_name` VARCHAR(64) NOT NULL COMMENT '节点名称',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `job_id` BIGINT NOT NULL COMMENT '任务信息id',
  `workflow_id` BIGINT NOT NULL COMMENT '工作流ID',
  `node_type` TINYINT NOT NULL DEFAULT 1 COMMENT '1、任务节点 2、条件节点',
  `expression_type` TINYINT NOT NULL DEFAULT 0 COMMENT '1、SpEl、2、Aviator 3、QL',
  `fail_strategy` TINYINT NOT NULL DEFAULT 1 COMMENT '失败策略 1、跳过 2、阻塞',
  `workflow_node_status` TINYINT NOT NULL DEFAULT 1 COMMENT '工作流节点状态 0、关闭、1、开启',
  `priority_level` INT NOT NULL DEFAULT 1 COMMENT '优先级',
  `node_info` TEXT DEFAULT NULL COMMENT '节点信息 ',
  `version` INT NOT NULL COMMENT '版本号',
  `ext_attrs` VARCHAR(256) DEFAULT '' COMMENT '扩展字段',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除 1、删除',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `sj_workflow_node__idx_create_dt` (`create_dt`),
  KEY `sj_workflow_node__idx_namespace_id_group_name` (`namespace_id`, `group_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工作流节点';
CREATE TABLE `sj_workflow_task_batch` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `namespace_id` VARCHAR(64) NOT NULL DEFAULT '764d604ec6fc45f68cd92514c40e9e1a' COMMENT '命名空间id',
  `group_name` VARCHAR(64) NOT NULL COMMENT '组名称',
  `workflow_id` BIGINT NOT NULL COMMENT '工作流任务id',
  `task_batch_status` TINYINT NOT NULL DEFAULT 0 COMMENT '任务批次状态 0、失败 1、成功',
  `operation_reason` TINYINT NOT NULL DEFAULT 0 COMMENT '操作原因',
  `flow_info` TEXT DEFAULT NULL COMMENT '流程信息',
  `wf_context` TEXT DEFAULT NULL COMMENT '全局上下文',
  `execution_at` BIGINT NOT NULL DEFAULT 0 COMMENT '任务执行时间',
  `ext_attrs` VARCHAR(256) DEFAULT '' COMMENT '扩展字段',
  `version` INT NOT NULL DEFAULT 1 COMMENT '版本号',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除 1、删除',
  `create_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_dt` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (`id`),
  KEY `sj_workflow_task_batch__idx_create_dt` (`create_dt`),
  KEY `sj_workflow_task_batch__idx_namespace_id_group_name` (`namespace_id`, `group_name`),
  KEY `sj_workflow_task_batch__idx_job_id_task_batch_status` (`workflow_id`, `task_batch_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工作流批次';
CREATE TABLE `sys_client` (
  `id` BIGINT NOT NULL COMMENT 'id',
  `client_id` VARCHAR(64) DEFAULT NULL COMMENT '客户端id',
  `client_key` VARCHAR(32) DEFAULT NULL COMMENT '客户端key',
  `client_secret` VARCHAR(255) DEFAULT NULL COMMENT '客户端秘钥',
  `grant_type` VARCHAR(255) DEFAULT NULL COMMENT '授权类型',
  `device_type` VARCHAR(32) DEFAULT NULL COMMENT '设备类型',
  `access_path` VARCHAR(1024) DEFAULT NULL COMMENT '允许访问路径',
  `ip_whitelist` VARCHAR(1024) DEFAULT NULL COMMENT 'IP白名单',
  `active_timeout` INT DEFAULT 1800 COMMENT 'token活跃超时时间',
  `timeout` INT DEFAULT 604800 COMMENT 'token固定超时',
  `status` CHAR(1) DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统授权表';
CREATE TABLE `sys_config` (
  `config_id` BIGINT NOT NULL COMMENT '参数主键',
  `config_name` VARCHAR(100) DEFAULT '' COMMENT '参数名称',
  `config_key` VARCHAR(100) DEFAULT '' COMMENT '参数键名',
  `config_value` VARCHAR(500) DEFAULT '' COMMENT '参数键值',
  `config_type` CHAR(1) DEFAULT 'N' COMMENT '系统内置（Y是 N否）',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`config_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='参数配置表';
CREATE TABLE `sys_dept` (
  `dept_id` BIGINT NOT NULL COMMENT '部门id',
  `parent_id` BIGINT DEFAULT 0 COMMENT '父部门id',
  `ancestors` VARCHAR(500) DEFAULT '' COMMENT '祖级列表',
  `dept_name` VARCHAR(30) DEFAULT '' COMMENT '部门名称',
  `dept_category` VARCHAR(100) DEFAULT NULL COMMENT '部门类别编码',
  `order_num` INT DEFAULT 0 COMMENT '显示顺序',
  `leader` BIGINT DEFAULT NULL COMMENT '负责人',
  `phone` VARCHAR(11) DEFAULT NULL COMMENT '联系电话',
  `email` VARCHAR(50) DEFAULT NULL COMMENT '邮箱',
  `status` CHAR(1) DEFAULT '0' COMMENT '部门状态（0正常 1停用）',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  PRIMARY KEY (`dept_id`),
  KEY `idx_sys_dept_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='部门表';
CREATE TABLE `sys_dict_data` (
  `dict_code` BIGINT NOT NULL COMMENT '字典编码',
  `dict_sort` INT DEFAULT 0 COMMENT '字典排序',
  `dict_label` VARCHAR(100) DEFAULT '' COMMENT '字典标签',
  `dict_value` VARCHAR(100) DEFAULT '' COMMENT '字典键值',
  `dict_type` VARCHAR(100) DEFAULT '' COMMENT '字典类型',
  `css_class` VARCHAR(100) DEFAULT NULL COMMENT '样式属性（其他样式扩展）',
  `list_class` VARCHAR(100) DEFAULT NULL COMMENT '表格回显样式',
  `is_default` CHAR(1) DEFAULT 'N' COMMENT '是否默认（Y是 N否）',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`dict_code`),
  KEY `idx_sys_dict_data_type` (`dict_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='字典数据表';
CREATE TABLE `sys_dict_type` (
  `dict_id` BIGINT NOT NULL COMMENT '字典主键',
  `dict_name` VARCHAR(100) DEFAULT '' COMMENT '字典名称',
  `dict_type` VARCHAR(100) DEFAULT '' COMMENT '字典类型',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`dict_id`),
  UNIQUE KEY `uk_sys_dict_type_dict_type` (`dict_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='字典类型表';
CREATE TABLE `sys_login_info` (
  `info_id` BIGINT NOT NULL COMMENT '访问ID',
  `user_name` VARCHAR(50) DEFAULT '' COMMENT '用户账号',
  `client_key` VARCHAR(32) DEFAULT '' COMMENT '客户端',
  `device_type` VARCHAR(32) DEFAULT '' COMMENT '设备类型',
  `ipaddr` VARCHAR(128) DEFAULT '' COMMENT '登录IP地址',
  `login_location` VARCHAR(255) DEFAULT '' COMMENT '登录地点',
  `browser` VARCHAR(50) DEFAULT '' COMMENT '浏览器类型',
  `os` VARCHAR(50) DEFAULT '' COMMENT '操作系统',
  `status` CHAR(1) DEFAULT '0' COMMENT '登录状态（0正常 1异常）',
  `msg` VARCHAR(255) DEFAULT '' COMMENT '提示消息',
  `login_time` DATETIME COMMENT '访问时间',
  PRIMARY KEY (`info_id`),
  KEY `idx_sys_login_info_lt` (`login_time`),
  KEY `idx_sys_login_info_s` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统访问记录';
CREATE TABLE `sys_menu` (
  `menu_id` BIGINT NOT NULL COMMENT '菜单ID',
  `menu_name` VARCHAR(50) NOT NULL COMMENT '菜单名称',
  `parent_id` BIGINT DEFAULT 0 COMMENT '父菜单ID',
  `order_num` INT DEFAULT 0 COMMENT '显示顺序',
  `path` VARCHAR(200) DEFAULT '' COMMENT '路由地址',
  `component` VARCHAR(255) DEFAULT NULL COMMENT '组件路径',
  `query_param` VARCHAR(255) DEFAULT NULL COMMENT '路由参数',
  `is_frame` CHAR(1) DEFAULT 'N' COMMENT '是否为外链（Y是 N否）',
  `is_cache` CHAR(1) DEFAULT 'Y' COMMENT '是否缓存（Y缓存 N不缓存）',
  `menu_type` CHAR(1) DEFAULT '' COMMENT '菜单类型（M目录 C菜单 F按钮）',
  `visible` CHAR(1) DEFAULT 0 COMMENT '显示状态（0显示 1隐藏）',
  `status` CHAR(1) DEFAULT 0 COMMENT '菜单状态（0正常 1停用）',
  `perms` VARCHAR(100) DEFAULT NULL COMMENT '权限标识',
  `icon` VARCHAR(100) DEFAULT '#' COMMENT '菜单图标',
  `active_menu` VARCHAR(255) DEFAULT '' COMMENT '激活菜单路径',
  `ext` VARCHAR(2000) DEFAULT '' COMMENT '扩展字段',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT '' COMMENT '备注',
  PRIMARY KEY (`menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='菜单权限表';
CREATE TABLE `sys_message` (
  `message_id` BIGINT NOT NULL COMMENT '消息ID',
  `category` VARCHAR(20) NOT NULL COMMENT '消息分组(system/notice/workflow)',
  `type` VARCHAR(20) NOT NULL COMMENT '消息类型',
  `source` VARCHAR(20) NOT NULL COMMENT '消息来源',
  `title` VARCHAR(100) DEFAULT '' COMMENT '标题',
  `message` VARCHAR(500) DEFAULT '' COMMENT '摘要消息',
  `content` LONGTEXT COMMENT '详细内容',
  `data_json` LONGTEXT COMMENT '扩展数据JSON',
  `path` VARCHAR(500) DEFAULT NULL COMMENT '前端跳转路径',
  `send_user_ids` VARCHAR(2000) NOT NULL DEFAULT '0' COMMENT '目标用户ID串，0表示全局',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  PRIMARY KEY (`message_id`),
  KEY `idx_sys_message_category_time` (`category`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='消息记录表';
CREATE TABLE `sys_notice` (
  `notice_id` BIGINT NOT NULL COMMENT '公告ID',
  `notice_title` VARCHAR(50) NOT NULL COMMENT '公告标题',
  `notice_type` CHAR(1) NOT NULL COMMENT '公告类型（1通知 2公告）',
  `notice_content` LONGBLOB DEFAULT NULL COMMENT '公告内容',
  `status` CHAR(1) DEFAULT '0' COMMENT '公告状态（0正常 1关闭）',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`notice_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='通知公告表';
CREATE TABLE `sys_oper_log` (
  `oper_id` BIGINT NOT NULL COMMENT '日志主键',
  `title` VARCHAR(50) DEFAULT '' COMMENT '模块标题',
  `business_type` INT DEFAULT 0 COMMENT '业务类型（0其它 1新增 2修改 3删除）',
  `method` VARCHAR(100) DEFAULT '' COMMENT '方法名称',
  `request_method` VARCHAR(10) DEFAULT '' COMMENT '请求方式',
  `operator_type` INT DEFAULT 0 COMMENT '操作类别（0其它 1后台用户 2手机端用户）',
  `oper_name` VARCHAR(50) DEFAULT '' COMMENT '操作人员',
  `user_id` BIGINT DEFAULT NULL COMMENT '操作用户ID',
  `dept_id` BIGINT DEFAULT NULL COMMENT '操作部门ID',
  `dept_name` VARCHAR(50) DEFAULT '' COMMENT '部门名称',
  `client_key` VARCHAR(32) DEFAULT '' COMMENT '客户端',
  `device_type` VARCHAR(32) DEFAULT '' COMMENT '设备类型',
  `browser` VARCHAR(50) DEFAULT '' COMMENT '浏览器类型',
  `os` VARCHAR(50) DEFAULT '' COMMENT '操作系统',
  `oper_url` VARCHAR(255) DEFAULT '' COMMENT '请求URL',
  `oper_ip` VARCHAR(128) DEFAULT '' COMMENT '主机地址',
  `oper_location` VARCHAR(255) DEFAULT '' COMMENT '操作地点',
  `oper_param` VARCHAR(4000) DEFAULT '' COMMENT '请求参数',
  `json_result` VARCHAR(4000) DEFAULT '' COMMENT '返回参数',
  `status` INT DEFAULT 0 COMMENT '操作状态（0正常 1异常）',
  `error_msg` VARCHAR(4000) DEFAULT '' COMMENT '错误消息',
  `oper_time` DATETIME COMMENT '操作时间',
  `cost_time` BIGINT DEFAULT 0 COMMENT '消耗时间',
  PRIMARY KEY (`oper_id`),
  KEY `idx_sys_oper_log_bt` (`business_type`),
  KEY `idx_sys_oper_log_ot` (`oper_time`),
  KEY `idx_sys_oper_log_s` (`status`),
  KEY `idx_sys_oper_log_uid` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='操作日志记录';
CREATE TABLE `sys_oss` (
  `oss_id` BIGINT NOT NULL COMMENT '对象存储主键',
  `file_name` VARCHAR(255) NOT NULL DEFAULT '' COMMENT '文件名',
  `original_name` VARCHAR(255) NOT NULL DEFAULT '' COMMENT '原名',
  `file_suffix` VARCHAR(10) NOT NULL DEFAULT '' COMMENT '文件后缀名',
  `url` VARCHAR(500) NOT NULL COMMENT 'URL地址',
  `ext1` TEXT DEFAULT NULL COMMENT '扩展字段',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `create_by` BIGINT DEFAULT NULL COMMENT '上传人',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人',
  `service` VARCHAR(20) NOT NULL DEFAULT 'minio' COMMENT '服务商',
  PRIMARY KEY (`oss_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='OSS对象存储表';
CREATE TABLE `sys_oss_config` (
  `oss_config_id` BIGINT NOT NULL COMMENT '主键',
  `config_key` VARCHAR(20) NOT NULL DEFAULT '' COMMENT '配置key',
  `access_key` VARCHAR(255) DEFAULT '' COMMENT 'accessKey',
  `secret_key` VARCHAR(255) DEFAULT '' COMMENT '秘钥',
  `bucket_name` VARCHAR(255) DEFAULT '' COMMENT '桶名称',
  `prefix` VARCHAR(255) DEFAULT '' COMMENT '前缀',
  `endpoint` VARCHAR(255) DEFAULT '' COMMENT '访问站点',
  `domain_url` VARCHAR(255) DEFAULT '' COMMENT '自定义域名',
  `is_https` CHAR(1) DEFAULT 'N' COMMENT '是否https（Y=是,N=否）',
  `region` VARCHAR(255) DEFAULT '' COMMENT '域',
  `access_policy` CHAR(1) NOT NULL DEFAULT '1' COMMENT '桶权限类型(0=private 1=public 2=custom)',
  `status` CHAR(1) DEFAULT 'N' COMMENT '是否默认（Y=是,N=否）',
  `ext1` VARCHAR(255) DEFAULT '' COMMENT '扩展字段',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`oss_config_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='对象存储配置表';
CREATE TABLE `sys_post` (
  `post_id` BIGINT NOT NULL COMMENT '岗位ID',
  `dept_id` BIGINT NOT NULL COMMENT '部门id',
  `post_code` VARCHAR(64) NOT NULL COMMENT '岗位编码',
  `post_category` VARCHAR(100) DEFAULT NULL COMMENT '岗位类别编码',
  `post_name` VARCHAR(50) NOT NULL COMMENT '岗位名称',
  `post_sort` INT NOT NULL COMMENT '显示顺序',
  `status` CHAR(1) NOT NULL COMMENT '状态（0正常 1停用）',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`post_id`),
  KEY `idx_sys_post_dept_id` (`dept_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='岗位信息表';
CREATE TABLE `sys_role` (
  `role_id` BIGINT NOT NULL COMMENT '角色ID',
  `role_name` VARCHAR(30) NOT NULL COMMENT '角色名称',
  `role_key` VARCHAR(100) NOT NULL COMMENT '角色权限字符串',
  `role_sort` INT NOT NULL COMMENT '显示顺序',
  `data_scope` CHAR(1) DEFAULT '1' COMMENT '数据范围（1：全部数据权限 2：自定数据权限 3：本部门数据权限 4：本部门及以下数据权限 5：仅本人数据权限 6：部门及以下或本人数据权限）',
  `menu_check_strictly` TINYINT(1) DEFAULT 1 COMMENT '菜单树选择项是否关联显示',
  `dept_check_strictly` TINYINT(1) DEFAULT 1 COMMENT '部门树选择项是否关联显示',
  `status` CHAR(1) NOT NULL COMMENT '角色状态（0正常 1停用）',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`role_id`),
  KEY `idx_sys_role_create_by` (`create_by`),
  KEY `idx_sys_role_create_dept` (`create_dept`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色信息表';
CREATE TABLE `sys_role_dept` (
  `role_id` BIGINT NOT NULL COMMENT '角色ID',
  `dept_id` BIGINT NOT NULL COMMENT '部门ID',
  PRIMARY KEY (`role_id`, `dept_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色和部门关联表';
CREATE TABLE `sys_role_menu` (
  `role_id` BIGINT NOT NULL COMMENT '角色ID',
  `menu_id` BIGINT NOT NULL COMMENT '菜单ID',
  PRIMARY KEY (`role_id`, `menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色和菜单关联表';
CREATE TABLE `sys_social` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `auth_id` VARCHAR(255) NOT NULL COMMENT '平台+平台唯一id',
  `source` VARCHAR(255) NOT NULL COMMENT '用户来源',
  `open_id` VARCHAR(255) DEFAULT NULL COMMENT '平台编号唯一id',
  `user_name` VARCHAR(30) NOT NULL COMMENT '登录账号',
  `nick_name` VARCHAR(30) DEFAULT '' COMMENT '用户昵称',
  `email` VARCHAR(255) DEFAULT '' COMMENT '用户邮箱',
  `avatar` VARCHAR(500) DEFAULT '' COMMENT '头像地址',
  `access_token` VARCHAR(2000) NOT NULL COMMENT '用户的授权令牌',
  `expire_in` INT DEFAULT NULL COMMENT '用户的授权令牌的有效期，部分平台可能没有',
  `refresh_token` VARCHAR(2000) DEFAULT NULL COMMENT '刷新令牌，部分平台可能没有',
  `access_code` VARCHAR(255) DEFAULT NULL COMMENT '平台的授权信息，部分平台可能没有',
  `union_id` VARCHAR(255) DEFAULT NULL COMMENT '用户的 unionid',
  `scope` VARCHAR(255) DEFAULT NULL COMMENT '授予的权限，部分平台可能没有',
  `token_type` VARCHAR(255) DEFAULT NULL COMMENT '个别平台的授权信息，部分平台可能没有',
  `id_token` VARCHAR(2000) DEFAULT NULL COMMENT 'id token，部分平台可能没有',
  `mac_algorithm` VARCHAR(255) DEFAULT NULL COMMENT '小米平台用户的附带属性，部分平台可能没有',
  `mac_key` VARCHAR(255) DEFAULT NULL COMMENT '小米平台用户的附带属性，部分平台可能没有',
  `code` VARCHAR(255) DEFAULT NULL COMMENT '用户的授权code，部分平台可能没有',
  `oauth_token` VARCHAR(255) DEFAULT NULL COMMENT 'Twitter平台用户的附带属性，部分平台可能没有',
  `oauth_token_secret` VARCHAR(255) DEFAULT NULL COMMENT 'Twitter平台用户的附带属性，部分平台可能没有',
  `create_dept` BIGINT COMMENT '创建部门',
  `create_by` BIGINT COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='社会化关系表';
CREATE TABLE `sys_user` (
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `dept_id` BIGINT DEFAULT NULL COMMENT '部门ID',
  `user_name` VARCHAR(30) NOT NULL COMMENT '用户账号',
  `nick_name` VARCHAR(30) NOT NULL COMMENT '用户昵称',
  `user_type` VARCHAR(10) DEFAULT 'sys_user' COMMENT '用户类型（sys_user系统用户）',
  `email` VARCHAR(50) DEFAULT '' COMMENT '用户邮箱',
  `phone_number` VARCHAR(20) DEFAULT '' COMMENT '手机号码',
  `gender` CHAR(1) DEFAULT '0' COMMENT '用户性别（0男 1女 2未知）',
  `avatar` BIGINT COMMENT '头像地址',
  `password` VARCHAR(100) DEFAULT '' COMMENT '密码',
  `status` CHAR(1) DEFAULT '0' COMMENT '账号状态（0正常 1停用）',
  `del_flag` CHAR(1) DEFAULT '0' COMMENT '删除标志（0代表存在 1代表删除）',
  `login_ip` VARCHAR(128) DEFAULT '' COMMENT '最后登录IP',
  `login_date` DATETIME COMMENT '最后登录时间',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`user_id`),
  KEY `idx_sys_user_create_by` (`create_by`),
  KEY `idx_sys_user_dept_id` (`dept_id`),
  KEY `idx_sys_user_phone` (`phone_number`),
  KEY `idx_sys_user_user_name` (`user_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户信息表';
CREATE TABLE `sys_user_post` (
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `post_id` BIGINT NOT NULL COMMENT '岗位ID',
  PRIMARY KEY (`user_id`, `post_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户与岗位关联表';
CREATE TABLE `sys_user_role` (
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `role_id` BIGINT NOT NULL COMMENT '角色ID',
  PRIMARY KEY (`user_id`, `role_id`),
  KEY `idx_sys_user_role_rid` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户和角色关联表';
CREATE TABLE `test_demo` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `dept_id` BIGINT DEFAULT NULL COMMENT '部门id',
  `user_id` BIGINT DEFAULT NULL COMMENT '用户id',
  `order_num` INT DEFAULT 0 COMMENT '排序号',
  `test_key` VARCHAR(255) DEFAULT NULL COMMENT 'key键',
  `value` VARCHAR(255) DEFAULT NULL COMMENT '值',
  `version` INT DEFAULT 0 COMMENT '版本',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建人',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人',
  `del_flag` INT DEFAULT 0 COMMENT '删除标志',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='测试单表';
CREATE TABLE `test_leave` (
  `id` BIGINT NOT NULL COMMENT 'id',
  `apply_code` VARCHAR(50) NOT NULL COMMENT '申请编号',
  `leave_type` VARCHAR(255) NOT NULL COMMENT '请假类型',
  `start_date` DATETIME NOT NULL COMMENT '开始时间',
  `end_date` DATETIME NOT NULL COMMENT '结束时间',
  `leave_days` INT NOT NULL COMMENT '请假天数',
  `remark` VARCHAR(255) COMMENT '请假原因',
  `status` VARCHAR(255) COMMENT '状态',
  `create_dept` BIGINT COMMENT '创建部门',
  `create_by` BIGINT COMMENT '创建者',
  `create_time` DATETIME COMMENT '创建时间',
  `update_by` BIGINT COMMENT '更新者',
  `update_time` DATETIME COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='请假申请表';
CREATE TABLE `test_tree` (
  `id` BIGINT NOT NULL COMMENT '主键',
  `parent_id` BIGINT DEFAULT 0 COMMENT '父id',
  `dept_id` BIGINT DEFAULT NULL COMMENT '部门id',
  `user_id` BIGINT DEFAULT NULL COMMENT '用户id',
  `tree_name` VARCHAR(255) DEFAULT NULL COMMENT '值',
  `version` INT DEFAULT 0 COMMENT '版本',
  `create_dept` BIGINT DEFAULT NULL COMMENT '创建部门',
  `create_time` DATETIME DEFAULT NULL COMMENT '创建时间',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建人',
  `update_time` DATETIME DEFAULT NULL COMMENT '更新时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人',
  `del_flag` INT DEFAULT 0 COMMENT '删除标志',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='测试树表';
CREATE TABLE `undo_log` (
  `branch_id` BIGINT NOT NULL COMMENT 'branch transaction id',
  `xid` VARCHAR(100) NOT NULL COMMENT 'global transaction id',
  `context` VARCHAR(128) NOT NULL COMMENT 'undo_log context,such as serialization',
  `rollback_info` LONGBLOB NOT NULL COMMENT 'rollback info',
  `log_status` INT NOT NULL COMMENT '0:normal status,1:defense status',
  `log_created` DATETIME(6) NOT NULL COMMENT 'create datetime',
  `log_modified` DATETIME(6) NOT NULL COMMENT 'modify datetime',
  UNIQUE KEY `ux_undo_log` (`xid`, `branch_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AT transaction mode undo table';
-- 4. Official initialization data (system only; no test records)
-- sys_dept (10 official rows)
INSERT INTO `sys_dept` (`dept_id`, `parent_id`, `ancestors`, `dept_name`, `dept_category`, `order_num`, `leader`, `phone`, `email`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1761000000000000100, 0, '0', 'XXX科技', NULL, 0, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO `sys_dept` (`dept_id`, `parent_id`, `ancestors`, `dept_name`, `dept_category`, `order_num`, `leader`, `phone`, `email`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1761000000000000101, 1761000000000000100, '0,1761000000000000100', '深圳总公司', NULL, 1, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO `sys_dept` (`dept_id`, `parent_id`, `ancestors`, `dept_name`, `dept_category`, `order_num`, `leader`, `phone`, `email`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1761000000000000102, 1761000000000000100, '0,1761000000000000100', '长沙分公司', NULL, 2, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO `sys_dept` (`dept_id`, `parent_id`, `ancestors`, `dept_name`, `dept_category`, `order_num`, `leader`, `phone`, `email`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1761000000000000103, 1761000000000000101, '0,1761000000000000100,1761000000000000101', '研发部门', NULL, 1, 1761100000000000001, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO `sys_dept` (`dept_id`, `parent_id`, `ancestors`, `dept_name`, `dept_category`, `order_num`, `leader`, `phone`, `email`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1761000000000000104, 1761000000000000101, '0,1761000000000000100,1761000000000000101', '市场部门', NULL, 2, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO `sys_dept` (`dept_id`, `parent_id`, `ancestors`, `dept_name`, `dept_category`, `order_num`, `leader`, `phone`, `email`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1761000000000000105, 1761000000000000101, '0,1761000000000000100,1761000000000000101', '测试部门', NULL, 3, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO `sys_dept` (`dept_id`, `parent_id`, `ancestors`, `dept_name`, `dept_category`, `order_num`, `leader`, `phone`, `email`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1761000000000000106, 1761000000000000101, '0,1761000000000000100,1761000000000000101', '财务部门', NULL, 4, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO `sys_dept` (`dept_id`, `parent_id`, `ancestors`, `dept_name`, `dept_category`, `order_num`, `leader`, `phone`, `email`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1761000000000000107, 1761000000000000101, '0,1761000000000000100,1761000000000000101', '运维部门', NULL, 5, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO `sys_dept` (`dept_id`, `parent_id`, `ancestors`, `dept_name`, `dept_category`, `order_num`, `leader`, `phone`, `email`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1761000000000000108, 1761000000000000102, '0,1761000000000000100,1761000000000000102', '市场部门', NULL, 1, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);
INSERT INTO `sys_dept` (`dept_id`, `parent_id`, `ancestors`, `dept_name`, `dept_category`, `order_num`, `leader`, `phone`, `email`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1761000000000000109, 1761000000000000102, '0,1761000000000000100,1761000000000000102', '财务部门', NULL, 2, NULL, '15888888888', 'xxx@qq.com', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:11', NULL, NULL);

-- sys_post (4 official rows)
INSERT INTO `sys_post` (`post_id`, `dept_id`, `post_code`, `post_category`, `post_name`, `post_sort`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761200000000000001, 1761000000000000103, 'ceo', NULL, '董事长', 1, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_post` (`post_id`, `dept_id`, `post_code`, `post_category`, `post_name`, `post_sort`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761200000000000002, 1761000000000000100, 'se', NULL, '项目经理', 2, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_post` (`post_id`, `dept_id`, `post_code`, `post_category`, `post_name`, `post_sort`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761200000000000003, 1761000000000000100, 'hr', NULL, '人力资源', 3, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_post` (`post_id`, `dept_id`, `post_code`, `post_category`, `post_name`, `post_sort`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761200000000000004, 1761000000000000100, 'user', NULL, '普通员工', 4, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');

-- sys_user (3 official rows)
INSERT INTO `sys_user` (`user_id`, `dept_id`, `user_name`, `nick_name`, `user_type`, `email`, `phone_number`, `gender`, `avatar`, `password`, `status`, `del_flag`, `login_ip`, `login_date`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761100000000000001, 1761000000000000103, 'admin', '疯狂的狮子Li', 'sys_user', 'crazyLionLi@163.com', '15888888888', '1', NULL, '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '0', '0', '127.0.0.1', '2026-12-21 11:13:12', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '管理员');
INSERT INTO `sys_user` (`user_id`, `dept_id`, `user_name`, `nick_name`, `user_type`, `email`, `phone_number`, `gender`, `avatar`, `password`, `status`, `del_flag`, `login_ip`, `login_date`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761100000000000003, 1761000000000000108, 'test', '本部门及以下 密码666666', 'sys_user', '', '', '0', NULL, '$2a$10$b8yUzN0C71sbz.PhNOCgJe.Tu1yWC3RNrTyjSQ8p1W0.aaUXUJ.Ne', '0', '0', '127.0.0.1', '2026-12-21 11:13:12', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', 1761100000000000003, '2026-12-21 11:13:12', NULL);
INSERT INTO `sys_user` (`user_id`, `dept_id`, `user_name`, `nick_name`, `user_type`, `email`, `phone_number`, `gender`, `avatar`, `password`, `status`, `del_flag`, `login_ip`, `login_date`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761100000000000004, 1761000000000000102, 'test1', '仅本人 密码666666', 'sys_user', '', '', '0', NULL, '$2a$10$b8yUzN0C71sbz.PhNOCgJe.Tu1yWC3RNrTyjSQ8p1W0.aaUXUJ.Ne', '0', '0', '127.0.0.1', '2026-12-21 11:13:12', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', 1761100000000000004, '2026-12-21 11:13:12', NULL);

-- sys_role (3 official rows)
INSERT INTO `sys_role` (`role_id`, `role_name`, `role_key`, `role_sort`, `data_scope`, `menu_check_strictly`, `dept_check_strictly`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761300000000000001, '超级管理员', 'superadmin', 1, '1', 1, 1, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '超级管理员');
INSERT INTO `sys_role` (`role_id`, `role_name`, `role_key`, `role_sort`, `data_scope`, `menu_check_strictly`, `dept_check_strictly`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761300000000000003, '本部门及以下', 'test1', 3, '4', 1, 1, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_role` (`role_id`, `role_name`, `role_key`, `role_sort`, `data_scope`, `menu_check_strictly`, `dept_check_strictly`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761300000000000004, '仅本人', 'test2', 4, '5', 1, 1, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');

-- sys_menu (292 official rows)
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000001, '系统管理', 0, 1, 'system', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'system', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '系统管理目录');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000002, '系统监控', 0, 3, 'monitor', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'monitor', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '系统监控目录');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000003, '系统工具', 0, 4, 'tool', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'tool', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '系统工具目录');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000004, 'PLUS官网', 0, 9, 'https://gitee.com/dromara/FolyPay-Cloud-Plus', NULL, '', 'Y', 'Y', 'M', '0', '0', '', 'guide', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, 'FolyPay-Vue-Plus官网地址');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000005, '测试菜单', 0, 5, 'demo', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'star', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '测试菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000100, '用户管理', 1761400000000000001, 1, 'user', 'system/user/index', '', 'N', 'Y', 'C', '0', '0', 'system:user:list', 'user', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '用户管理菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000101, '角色管理', 1761400000000000001, 2, 'role', 'system/role/index', '', 'N', 'Y', 'C', '0', '0', 'system:role:list', 'peoples', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '角色管理菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000102, '菜单管理', 1761400000000000001, 3, 'menu', 'system/menu/index', '', 'N', 'Y', 'C', '0', '0', 'system:menu:list', 'tree-table', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '菜单管理菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000103, '部门管理', 1761400000000000001, 4, 'dept', 'system/dept/index', '', 'N', 'Y', 'C', '0', '0', 'system:dept:list', 'tree', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '部门管理菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000104, '岗位管理', 1761400000000000001, 5, 'post', 'system/post/index', '', 'N', 'Y', 'C', '0', '0', 'system:post:list', 'post', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '岗位管理菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000105, '字典管理', 1761400000000000001, 6, 'dict', 'system/dict/index', '', 'N', 'Y', 'C', '0', '0', 'system:dict:list', 'dict', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '字典管理菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000106, '参数设置', 1761400000000000001, 7, 'config', 'system/config/index', '', 'N', 'Y', 'C', '0', '0', 'system:config:list', 'edit', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '参数设置菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000107, '通知公告', 1761400000000000001, 8, 'notice', 'system/notice/index', '', 'N', 'Y', 'C', '0', '0', 'system:notice:list', 'message', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '通知公告菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000108, '日志管理', 1761400000000000001, 9, 'log', '', '', 'N', 'Y', 'M', '0', '0', '', 'log', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '日志管理菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000109, '在线用户', 1761400000000000002, 1, 'online', 'monitor/online/index', '', 'N', 'Y', 'C', '0', '0', 'monitor:online:list', 'online', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '在线用户菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000110, 'SnailJob控制台', 1761400000000000002, 2, 'http://localhost:8800/snail-job', '', '', 'Y', 'Y', 'C', '0', '0', 'monitor:job:list', 'job', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, 'SJ定时任务菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000112, 'Nacos控制台', 1761400000000000002, 4, 'http://localhost:18080', '', '', 'Y', 'Y', 'C', '0', '0', 'monitor:nacos:list', 'nacos', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '服务治理菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000113, '缓存监控', 1761400000000000002, 5, 'cache', 'monitor/cache/index', '', 'N', 'Y', 'C', '0', '0', 'monitor:cache:list', 'redis', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '缓存监控菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000114, 'Admin控制台', 1761400000000000002, 5, 'http://localhost:9100/login', '', '', 'Y', 'Y', 'C', '0', '0', 'monitor:server:list', 'server', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '服务监控菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000115, '代码生成', 1761400000000000003, 2, 'gen', 'tool/gen/index', '', 'N', 'Y', 'C', '0', '0', 'tool:gen:list', 'code', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '代码生成菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000116, '修改生成配置', 1761400000000000003, 2, 'gen-edit/index/:tableId', 'tool/gen/editTable', '', 'N', 'N', 'C', '1', '0', 'tool:gen:edit', '#', '/tool/gen', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000118, '文件管理', 1761400000000000001, 10, 'oss', 'system/oss/index', '', 'N', 'Y', 'C', '0', '0', 'system:oss:list', 'upload', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '文件管理菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000121, 'AI控制台', 1761400000000000002, 7, 'http://localhost:8900/snail-ai', '', '', 'Y', 'Y', 'C', '0', '0', 'monitor:snailai:list', 'checkbox', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, 'AI控制台菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000123, '客户端管理', 1761400000000000001, 11, 'client', 'system/client/index', '', 'N', 'Y', 'C', '0', '0', 'system:client:list', 'international', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '客户端管理菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000130, '分配用户', 1761400000000000001, 2, 'role-auth/user/:roleId', 'system/role/authUser', '', 'N', 'N', 'C', '1', '0', 'system:role:edit', '#', '/system/role', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000131, '分配角色', 1761400000000000001, 1, 'user-auth/role/:userId', 'system/user/authRole', '', 'N', 'N', 'C', '1', '0', 'system:user:edit', '#', '/system/user', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000133, '文件配置管理', 1761400000000000001, 10, 'oss-config/index', 'system/oss/config', '', 'N', 'N', 'C', '1', '0', 'system:ossConfig:list', '#', '/system/oss', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000500, '操作日志', 1761400000000000108, 1, 'operlog', 'monitor/operlog/index', '', 'N', 'Y', 'C', '0', '0', 'monitor:operlog:list', 'form', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '操作日志菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000000501, '登录日志', 1761400000000000108, 2, 'logininfo', 'monitor/logininfo/index', '', 'N', 'Y', 'C', '0', '0', 'monitor:logininfo:list', 'logininfo', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '登录日志菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001001, '用户查询', 1761400000000000100, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001002, '用户新增', 1761400000000000100, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001003, '用户修改', 1761400000000000100, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001004, '用户删除', 1761400000000000100, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001005, '用户导出', 1761400000000000100, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001006, '用户导入', 1761400000000000100, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:import', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001007, '重置密码', 1761400000000000100, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:user:resetPwd', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001008, '角色查询', 1761400000000000101, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:role:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001009, '角色新增', 1761400000000000101, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:role:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001010, '角色修改', 1761400000000000101, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:role:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001011, '角色删除', 1761400000000000101, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:role:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001012, '角色导出', 1761400000000000101, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:role:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001013, '菜单查询', 1761400000000000102, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:menu:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001014, '菜单新增', 1761400000000000102, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:menu:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001015, '菜单修改', 1761400000000000102, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:menu:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001016, '菜单删除', 1761400000000000102, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:menu:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001017, '部门查询', 1761400000000000103, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:dept:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001018, '部门新增', 1761400000000000103, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:dept:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001019, '部门修改', 1761400000000000103, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:dept:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001020, '部门删除', 1761400000000000103, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:dept:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001021, '岗位查询', 1761400000000000104, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:post:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001022, '岗位新增', 1761400000000000104, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:post:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001023, '岗位修改', 1761400000000000104, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:post:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001024, '岗位删除', 1761400000000000104, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:post:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001025, '岗位导出', 1761400000000000104, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'system:post:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001026, '字典查询', 1761400000000000105, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:dict:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001027, '字典新增', 1761400000000000105, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:dict:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001028, '字典修改', 1761400000000000105, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:dict:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001029, '字典删除', 1761400000000000105, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:dict:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001030, '字典导出', 1761400000000000105, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:dict:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001031, '参数查询', 1761400000000000106, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:config:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001032, '参数新增', 1761400000000000106, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:config:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001033, '参数修改', 1761400000000000106, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:config:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001034, '参数删除', 1761400000000000106, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:config:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001035, '参数导出', 1761400000000000106, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:config:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001036, '公告查询', 1761400000000000107, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:notice:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001037, '公告新增', 1761400000000000107, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:notice:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001038, '公告修改', 1761400000000000107, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:notice:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001039, '公告删除', 1761400000000000107, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:notice:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001040, '操作查询', 1761400000000000500, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:operlog:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001041, '操作删除', 1761400000000000500, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:operlog:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001042, '日志导出', 1761400000000000500, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:operlog:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001043, '登录查询', 1761400000000000501, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:logininfo:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001044, '登录删除', 1761400000000000501, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:logininfo:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001045, '日志导出', 1761400000000000501, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:logininfo:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001046, '在线查询', 1761400000000000109, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:online:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001047, '批量强退', 1761400000000000109, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:online:batchLogout', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001048, '单条强退', 1761400000000000109, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:online:forceLogout', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001050, '账户解锁', 1761400000000000501, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'monitor:logininfo:unlock', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001055, '生成查询', 1761400000000000115, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001056, '生成修改', 1761400000000000115, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001057, '生成删除', 1761400000000000115, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001058, '导入代码', 1761400000000000115, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:import', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:12', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001059, '预览代码', 1761400000000000115, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:preview', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001060, '生成代码', 1761400000000000115, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'tool:gen:code', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001061, '客户端管理查询', 1761400000000000123, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:client:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001062, '客户端管理新增', 1761400000000000123, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:client:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001063, '客户端管理修改', 1761400000000000123, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:client:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001064, '客户端管理删除', 1761400000000000123, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:client:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001065, '客户端管理导出', 1761400000000000123, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:client:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001500, '测试单表', 1761400000000000005, 1, 'demo', 'demo/demo/index', '', 'N', 'Y', 'C', '0', '0', 'demo:demo:list', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '测试单表菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001501, '测试单表查询', 1761400000000001500, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:demo:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001502, '测试单表新增', 1761400000000001500, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:demo:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001503, '测试单表修改', 1761400000000001500, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:demo:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001504, '测试单表删除', 1761400000000001500, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:demo:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001505, '测试单表导出', 1761400000000001500, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:demo:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001506, '测试树表', 1761400000000000005, 1, 'tree', 'demo/tree/index', '', 'N', 'Y', 'C', '0', '0', 'demo:tree:list', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '测试树表菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001507, '测试树表查询', 1761400000000001506, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:tree:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001508, '测试树表新增', 1761400000000001506, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:tree:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001509, '测试树表修改', 1761400000000001506, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:tree:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001510, '测试树表删除', 1761400000000001506, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:tree:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001511, '测试树表导出', 1761400000000001506, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'demo:tree:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001600, '文件查询', 1761400000000000118, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:oss:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001601, '文件上传', 1761400000000000118, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:oss:upload', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001602, '文件下载', 1761400000000000118, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:oss:download', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001603, '文件删除', 1761400000000000118, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:oss:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001620, '配置列表', 1761400000000000118, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:ossConfig:list', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001621, '配置添加', 1761400000000000118, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:ossConfig:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001622, '配置编辑', 1761400000000000118, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:ossConfig:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000001623, '配置删除', 1761400000000000118, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'system:ossConfig:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011616, '工作流', 0, 6, 'workflow', '', '', 'N', 'Y', 'M', '0', '0', '', 'workflow', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011618, '我的任务', 0, 7, 'task', '', '', 'N', 'Y', 'M', '0', '0', '', 'my-task', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011619, '我的待办', 1761400000000011618, 2, 'taskWaiting', 'workflow/task/taskWaiting', '', 'N', 'N', 'C', '0', '0', '', 'waiting', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011620, '流程定义', 1761400000000011616, 3, 'processDefinition', 'workflow/processDefinition/index', '', 'N', 'N', 'C', '0', '0', 'workflow:definition:list', 'process-definition', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011621, '流程实例', 1761400000000011630, 1, 'processInstance', 'workflow/processInstance/index', '', 'N', 'N', 'C', '0', '0', 'workflow:instance:list', 'tree-table', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011622, '流程分类', 1761400000000011616, 1, 'category', 'workflow/category/index', '', 'N', 'Y', 'C', '0', '0', 'workflow:category:list', 'category', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011623, '流程分类查询', 1761400000000011622, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:category:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011624, '流程分类新增', 1761400000000011622, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:category:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011625, '流程分类修改', 1761400000000011622, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:category:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011626, '流程分类删除', 1761400000000011622, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:category:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011627, '流程分类导出', 1761400000000011622, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:category:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011629, '我发起的', 1761400000000011618, 1, 'myDocument', 'workflow/task/myDocument', '', 'N', 'N', 'C', '0', '0', 'workflow:instance:currentList', 'guide', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011630, '流程监控', 1761400000000011616, 4, 'processMonitor', '', '', 'N', 'Y', 'M', '0', '0', '', 'monitor', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011631, '待办任务', 1761400000000011630, 2, 'allTaskWaiting', 'workflow/task/allTaskWaiting', '', 'N', 'N', 'C', '0', '0', 'workflow:task:list', 'waiting', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011632, '我的已办', 1761400000000011618, 3, 'taskFinish', 'workflow/task/taskFinish', '', 'N', 'N', 'C', '0', '0', '', 'finish', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011633, '我的抄送', 1761400000000011618, 4, 'taskCopyList', 'workflow/task/taskCopyList', '', 'N', 'N', 'C', '0', '0', '', 'my-copy', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011638, '请假申请', 1761400000000000005, 1, 'leave', 'workflow/leave/index', '', 'N', 'Y', 'C', '0', '0', 'workflow:leave:list', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '请假申请菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011639, '请假申请查询', 1761400000000011638, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:leave:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011640, '请假申请新增', 1761400000000011638, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:leave:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011641, '请假申请修改', 1761400000000011638, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:leave:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011642, '请假申请删除', 1761400000000011638, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:leave:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011643, '请假申请导出', 1761400000000011638, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:leave:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011644, '流程定义查询', 1761400000000011620, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011645, '流程定义新增', 1761400000000011620, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011646, '流程定义修改', 1761400000000011620, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011647, '流程定义删除', 1761400000000011620, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011648, '流程定义导出', 1761400000000011620, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011649, '流程定义导入', 1761400000000011620, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:import', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011650, '流程定义发布/取消发布', 1761400000000011620, 7, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:publish', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011651, '流程定义复制', 1761400000000011620, 8, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:copy', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011652, '流程定义激活/挂起', 1761400000000011620, 9, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:definition:active', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011653, '流程实例查询', 1761400000000011621, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011654, '流程变量查询', 1761400000000011621, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:variableQuery', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011655, '流程变量修改', 1761400000000011621, 3, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:variable', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011656, '流程实例激活/挂起', 1761400000000011621, 4, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:active', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011657, '流程实例删除', 1761400000000011621, 5, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011658, '流程实例作废', 1761400000000011621, 6, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:invalid', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011659, '流程实例撤销', 1761400000000011621, 7, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:instance:cancel', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011660, '待办任务修改', 1761400000000011631, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:task:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011700, '流程设计', 1761400000000011616, 5, 'design/index', 'workflow/processDefinition/design', '', 'N', 'N', 'C', '1', '0', 'workflow:leave:edit', '#', '/workflow/processDefinition', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011701, '请假申请', 1761400000000011616, 6, 'leaveEdit/index', 'workflow/leave/leaveEdit', '', 'N', 'N', 'C', '1', '0', 'workflow:leave:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011801, '流程表达式', 1761400000000011616, 2, 'spel', 'workflow/spel/index', '', 'N', 'Y', 'C', '0', '0', 'workflow:spel:list', 'input', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', 1761100000000000001, '2026-12-21 11:13:13', '流程达式定义菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011802, '流程达式定义查询', 1761400000000011801, 1, '#', '', NULL, 'N', 'Y', 'F', '0', '0', 'workflow:spel:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011803, '流程达式定义新增', 1761400000000011801, 2, '#', '', NULL, 'N', 'Y', 'F', '0', '0', 'workflow:spel:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011804, '流程达式定义修改', 1761400000000011801, 3, '#', '', NULL, 'N', 'Y', 'F', '0', '0', 'workflow:spel:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011805, '流程达式定义删除', 1761400000000011801, 4, '#', '', NULL, 'N', 'Y', 'F', '0', '0', 'workflow:spel:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011806, '流程达式定义导出', 1761400000000011801, 5, '#', '', NULL, 'N', 'Y', 'F', '0', '0', 'workflow:spel:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011901, '定时任务', 1761400000000011630, 3, 'timer', 'workflow/timer/index', '', 'N', 'N', 'C', '0', '0', 'workflow:eventWait:list', 'time', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '定时任务与事件等待监控菜单');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011902, '定时任务查询', 1761400000000011901, 1, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:eventWait:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761400000000011903, '定时任务手动补发', 1761400000000011901, 2, '#', '', '', 'N', 'Y', 'F', '0', '0', 'workflow:eventWait:trigger', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:13', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000001, '商城管理', 0, 2, 'mall', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'shopping', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城管理目录');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000010, '商品分类', 1762500000000000001, 1, 'category', 'mall/category/index', '', 'N', 'N', 'C', '0', '0', 'mall:category:list', 'tree-table', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000011, '分类查询', 1762500000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000012, '分类新增', 1762500000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000013, '分类修改', 1762500000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000014, '分类删除', 1762500000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:category:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000020, '商品', 1762500000000000001, 2, 'goods', 'mall/goods/index', '', 'N', 'N', 'C', '0', '0', 'mall:goods:list', 'list', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000021, '商品查询', 1762500000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000022, '商品新增', 1762500000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000023, '商品修改', 1762500000000000020, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000024, '商品删除', 1762500000000000020, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:goods:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000030, '轮播图', 1762500000000000001, 3, 'banner', 'mall/banner/index', '', 'N', 'N', 'C', '0', '0', 'mall:banner:list', 'form', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000031, '轮播图查询', 1762500000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000032, '轮播图新增', 1762500000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000033, '轮播图修改', 1762500000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000034, '轮播图删除', 1762500000000000030, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:banner:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000040, '促销活动', 1762500000000000001, 4, 'promotion', 'mall/promotion/index', '', 'N', 'N', 'C', '0', '0', 'mall:promotion:list', 'star', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000041, '促销活动查询', 1762500000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000042, '促销活动新增', 1762500000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000043, '促销活动修改', 1762500000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000044, '促销活动删除', 1762500000000000040, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:promotion:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000050, '门店', 1762500000000000001, 5, 'store', 'mall/store/index', '', 'N', 'N', 'C', '0', '0', 'mall:store:list', 'company', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000051, '门店查询', 1762500000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000052, '门店新增', 1762500000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000053, '门店修改', 1762500000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000054, '门店删除', 1762500000000000050, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000060, '订单', 1762500000000000001, 6, 'order', 'mall/order/index', '', 'N', 'N', 'C', '0', '0', 'mall:order:list', 'money', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000061, '订单查询', 1762500000000000060, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000062, '订单完成', 1762500000000000060, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:complete', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000063, '订单取消', 1762500000000000060, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:cancel', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000064, '影像查询', 1762500000000000060, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:order:evidence:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '订单影像独立查询授权并记录访问日志');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000001, '风险管理', 0, 8, 'risk', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'lock', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险决策平台目录');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000010, '风险决策', 1762900000000000001, 1, 'decision', 'risk/decision/index', '', 'N', 'N', 'C', '0', '0', 'risk:decision:list', 'documentation', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险决策查询与证据入口');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000011, '决策查询', 1762900000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000012, '决策回放', 1762900000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:replay', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '使用原快照及制品执行确定性回放');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000013, '敏感证据查看', 1762900000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:evidence', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '敏感证据独立授权并记录访问审计');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000014, '决策导出', 1762900000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000020, '策略管理', 1762900000000000001, 2, 'strategy', 'risk/strategy/index', '', 'N', 'N', 'C', '0', '0', 'risk:strategy:list', 'tree-table', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '策略版本与发布管理');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000021, '策略查询', 1762900000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000022, '策略新增', 1762900000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000023, '策略修改', 1762900000000000020, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000024, '策略删除', 1762900000000000020, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000025, '策略发布', 1762900000000000020, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:publish', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '发布前必须完成静态校验、回归及审批');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000026, '发布审批', 1762900000000000020, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:approve', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000027, '灰度配置', 1762900000000000020, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:gray', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000028, '发布回滚', 1762900000000000020, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:rollback', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '通过新增发布记录回滚,不删除历史制品');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000030, '变量管理', 1762900000000000001, 3, 'variable', 'risk/variable/index', '', 'N', 'N', 'C', '0', '0', 'risk:variable:list', 'edit', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '变量定义、版本、血缘及变量集管理');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000031, '变量查询', 1762900000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000032, '变量新增', 1762900000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000033, '变量修改', 1762900000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000034, '变量删除', 1762900000000000030, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000035, '变量发布', 1762900000000000030, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:publish', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '发布前必须完成依赖、时点及离在线校验');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000036, '变量导出', 1762900000000000030, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000040, '模型管理', 1762900000000000001, 4, 'model', 'risk/model/index', '', 'N', 'N', 'C', '0', '0', 'risk:model:list', 'chart', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '模型、版本、验证、部署与退役管理');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000041, '模型查询', 1762900000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000042, '模型新增', 1762900000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000043, '模型修改', 1762900000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000044, '模型删除', 1762900000000000040, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000045, '模型部署', 1762900000000000040, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:deploy', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '独立验证、制品哈希及部署审批通过后授权');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000046, '模型退役', 1762900000000000040, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:retire', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '退役保留历史版本、制品和调用证据');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000050, '人工复审', 1762900000000000001, 5, 'review', 'risk/review/index', '', 'N', 'N', 'C', '0', '0', 'risk:review:list', 'peoples', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '人工复审、双人复核及补件管理');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000051, '复审查询', 1762900000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000052, '任务领取', 1762900000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:claim', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000053, '任务分派', 1762900000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:assign', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000054, '复审提交', 1762900000000000050, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:submit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000055, '双人复核', 1762900000000000050, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:secondReview', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '复核人与复审人须满足岗位分离');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000056, '人工推翻', 1762900000000000050, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:override', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '合规硬限制不得通过此权限推翻');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000057, '补件处理', 1762900000000000050, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:supplement', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000058, '任务关闭', 1762900000000000050, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:close', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000060, '风险预警', 1762900000000000001, 6, 'alert', 'risk/alert/index', '', 'N', 'N', 'C', '0', '0', 'risk:alert:list', 'message', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '贷后预警与处置闭环');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000061, '预警查询', 1762900000000000060, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000062, '预警升级', 1762900000000000060, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:escalate', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000063, '预警降级', 1762900000000000060, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:downgrade', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000064, '预警关闭', 1762900000000000060, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:close', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000065, '处置发起', 1762900000000000060, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:action', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, 'risk仅发起建议或批准动作,credit执行信贷副作用');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000066, '处置重试', 1762900000000000060, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:retry', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '重试必须沿用原actionRequestId');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000070, '风险名单', 1762900000000000001, 7, 'list', 'risk/list/index', '', 'N', 'N', 'C', '0', '0', 'risk:list:list', 'list', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '黑灰白名单管理');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000071, '名单查询', 1762900000000000070, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000072, '名单新增', 1762900000000000070, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000073, '名单修改', 1762900000000000070, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000074, '名单删除', 1762900000000000070, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000075, '名单导出', 1762900000000000070, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:export', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000001, '信贷运营', 0, 7, 'credit', NULL, '', 'N', 'Y', 'M', '0', '0', '', 'money', '', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '信贷管理运营工作区');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000010, '产品管理', 1763300000000000001, 1, 'product', 'credit/product/index', '', 'N', 'N', 'C', '0', '0', 'credit:product:list', 'goods', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '信贷产品配置与版本生命周期');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000011, '产品查询', 1763300000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000012, '产品新增', 1763300000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:add', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000013, '产品编辑', 1763300000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:edit', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '含草稿编辑、上架、下架');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000014, '产品归档', 1763300000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:product:archive', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '归档不影响历史合同、借据和审计');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000020, '客户运营', 1763300000000000001, 2, 'customer', 'credit/customer/index', '', 'N', 'N', 'C', '0', '0', 'credit:customer:list', 'peoples', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '自然人主档与各次申请快照');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000021, '客户查询', 1763300000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:customer:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '默认脱敏视图');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000022, '客户敏感详情', 1763300000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:customer:sensitive', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '独立授权原始证件、账号与影像URL，访问留痕');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000030, '进件运营', 1763300000000000001, 3, 'intake', 'credit/intake/index', '', 'N', 'N', 'C', '0', '0', 'credit:intake:list', 'documentation', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '进件报文摘要、双状态、授权及恢复');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000031, '进件查询', 1763300000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:intake:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '仅摘要，不含完整原始报文');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000032, '原始报文查看', 1763300000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:intake:raw', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '敏感原始报文独立授权并记录访问审计');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000033, '进件恢复', 1763300000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:intake:recover', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '按原申请、原请求号恢复，不新建申请');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000040, '授信运营', 1763300000000000001, 4, 'grant', 'credit/grant/index', '', 'N', 'N', 'C', '0', '0', 'credit:grant:apply:list', 'table', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '授信双状态、风险摘要、合同与审批');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000041, '授信查询', 1763300000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000042, '授信审批', 1763300000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:approve', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '通过、拒绝、补件或转人工');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000043, '人工推翻申请', 1763300000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:override:request', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '调整风险建议额度、期限或利率时发起双人复核');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000044, '人工推翻复核', 1763300000000000040, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:apply:override:review', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '复核人与申请人必须不同');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000050, '额度管理', 1763300000000000001, 5, 'line', 'credit/line/index', '', 'N', 'N', 'C', '0', '0', 'credit:grant:line:list', 'chart', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '额度账户、快照、变动流水与命令');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000051, '额度查询', 1763300000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000052, '额度调整申请', 1763300000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:adjust:request', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '发起双人复核，未复核不改变账务');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000053, '额度调整复核', 1763300000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:adjust:review', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '复核人与申请人必须不同，批准后才产生额度流水');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000054, '额度冻结', 1763300000000000050, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:freeze', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000055, '额度解冻', 1763300000000000050, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:grant:line:unfreeze', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000060, '用信管理', 1763300000000000001, 6, 'loan', 'credit/loan/index', '', 'N', 'N', 'C', '0', '0', 'credit:loan:apply:list', 'form', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '用信申请、借据、放款交易与关联摘要');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000061, '用信查询', 1763300000000000060, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:loan:apply:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000062, '用信审批', 1763300000000000060, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:loan:apply:approve', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000063, '放款', 1763300000000000060, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:loan:apply:disburse', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '审批通过后按原领域交易创建放款，无强制成功');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000070, '还款管理', 1763300000000000001, 7, 'repayment', 'credit/repayment/index', '', 'N', 'N', 'C', '0', '0', 'credit:repay:apply:list', 'money', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '还款计划、申请、扣款、核销与支付流水');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000071, '还款申请查询', 1763300000000000070, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:apply:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000072, '还款计划查询', 1763300000000000070, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:schedule:list', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000073, '还款流水查询', 1763300000000000070, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:record:list', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000075, '还款扣款', 1763300000000000070, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:apply:deduct', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000076, '还款核销恢复', 1763300000000000070, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:repay:apply:verify', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '仅核销未核销/可恢复申请，不提供强制平账');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000080, '催收管理', 1763300000000000001, 8, 'collection', 'credit/collection/index', '', 'N', 'N', 'C', '0', '0', 'credit:collection:list', 'message', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '逾期队列、领取、跟进记录与附件时间线');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000081, '催收查询', 1763300000000000080, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000082, '案件领取', 1763300000000000080, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:claim', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '并发领取只有一个有效结果');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000083, '催收登记', 1763300000000000080, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:add', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '仅追加记录，不表示供应商发送成功');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000084, '催收附件', 1763300000000000080, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:attachment', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '受控附件读取独立授权并记录访问审计');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000085, '催收分派', 1763300000000000080, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:collection:assign', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '主管按版本条件分派负责人');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000090, '审计中心', 1763300000000000001, 9, 'audit', 'credit/audit/index', '', 'N', 'N', 'C', '0', '0', 'credit:audit:trace', 'documentation', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '获客授信与贷后全链路审计时间线');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000091, '风险证据查看', 1763300000000000090, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:audit:evidence', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '敏感证据独立授权，访问记录审计');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000100, '支付运营', 1763300000000000001, 10, 'payment', 'credit/payment/index', '', 'N', 'N', 'C', '0', '0', 'credit:payment:order:list', 'money', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '支付订单、原交易恢复、对账差异与人工复核');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000101, '支付订单查询', 1763300000000000100, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000102, '支付查单恢复', 1763300000000000100, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:recover', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '仅按原交易查询，不重发资金请求');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000103, '支付指令刷新', 1763300000000000100, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:instruction', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000104, '本地联动重试', 1763300000000000100, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:order:retry-posting', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '只重试渠道已确认成功交易的本地核销联动');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000105, '对账查询', 1763300000000000100, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:list', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000106, '发起对账', 1763300000000000100, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:run', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000107, '差异人工核对', 1763300000000000100, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:review', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '只记录核对结论，不强制修改金额或状态');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000108, '差异恢复申请', 1763300000000000100, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:recovery:request', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000109, '差异恢复复核', 1763300000000000100, 9, '', '', '', 'N', 'Y', 'F', '0', '0', 'credit:payment:recon:recovery:approve', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '申请人与复核人必须不同');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000110, '商城全款收款查询', 1763300000000000100, 10, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:collection:order:list', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-29 22:00:00', NULL, NULL, '只读查询 mall_collection_order');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763300000000000111, '商城收款详情查询', 1763300000000000100, 11, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:collection:order:query', '#', '', '', 1761000000000000009, 1761100000000000001, '2026-12-29 22:00:00', NULL, NULL, '只读查询商城收款、订单摘要与退款');

-- sys_dict_type (49 official rows)
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000001, '用户性别', 'sys_user_gender', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:14', NULL, NULL, '用户性别列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000002, '菜单状态', 'sys_show_hide', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:14', NULL, NULL, '菜单状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000003, '系统开关', 'sys_normal_disable', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:14', NULL, NULL, '系统开关列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000006, '系统是否', 'sys_yes_no', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '系统是否列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000007, '通知类型', 'sys_notice_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '通知类型列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000008, '通知状态', 'sys_notice_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '通知状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000009, '操作类型', 'sys_oper_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '操作类型列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000010, '系统状态', 'sys_common_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '登录状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000011, '授权类型', 'sys_grant_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '认证授权类型');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000012, '设备类型', 'sys_device_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '客户端设备类型');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000013, '业务状态', 'wf_business_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '业务状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000014, '表单类型', 'wf_form_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '表单类型列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761500000000000015, '任务状态', 'wf_task_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '任务状态');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000001, '信贷产品类型', 'credit_product_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '信贷产品类型列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000002, '信贷产品状态', 'credit_product_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '信贷产品状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000003, '信贷流程状态', 'credit_process_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '信贷流程状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000004, '授信业务状态', 'credit_grant_biz_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '授信业务状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000005, '额度状态', 'credit_line_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '额度状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000006, '额度变动类型', 'credit_line_change_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '额度变动类型列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000007, '用信业务状态', 'loan_biz_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '用信业务状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000008, '还款方式', 'repay_method', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '还款方式列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000009, '还款渠道', 'repay_channel', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '还款渠道列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000010, '还款计划状态', 'repay_schedule_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '还款计划状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000011, '还款类型', 'repay_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '还款类型列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000012, '客户状态', 'customer_biz_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '客户状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000013, '催收方式', 'collection_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '催收方式列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000014, '授信合同状态', 'credit_contract_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '授信合同状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762000000000000015, '用信合同状态', 'loan_contract_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '用信合同状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762600000000000001, '商城启停状态', 'mall_enable_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城分类/轮播图/促销活动/门店启停状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762600000000000002, '商品上架状态', 'mall_goods_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城商品上架状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762600000000000003, '订单状态', 'mall_order_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城订单状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762600000000000004, '订单支付方式', 'mall_pay_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城订单支付方式列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762600000000000005, '轮播图点击动作', 'mall_banner_target_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '商城轮播图点击动作列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000001, '风险处理状态', 'risk_process_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险决策处理状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000002, '风险决策场景', 'risk_scene', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险决策场景列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000003, '风险业务结果', 'risk_result', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险业务结果列表,与处理状态分离');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000004, '风险最终标记', 'risk_final_flag', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '仅最终通过或拒绝为最终业务结论');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000005, '风险变量缺失原因', 'risk_missing_reason', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '缺失原因列表,真实零值不属于缺失');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000006, '风险预警状态', 'risk_alert_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '风险预警状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000007, '风险处置类型', 'risk_action_type', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '实际信贷动作由credit执行');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000008, '风险处置状态', 'risk_action_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '风险处置执行状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000009, '风险发布状态', 'risk_release_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '策略或模型发布状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000010, '风险Outbox状态', 'risk_outbox_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, 'Outbox事件发布状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000011, '风险复审状态', 'risk_review_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '人工复审任务状态列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763000000000000012, '风险变量来源', 'risk_variable_source', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '风险变量来源类型列表');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763310000000000001, '进件恢复状态', 'credit_intake_recovery_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '进件风险处理技术失败时的恢复入口状态');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763310000000000002, '催收案件状态', 'credit_collection_case_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '催收领取案件状态');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763310000000000003, '管理复核状态', 'credit_admin_review_status', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '高风险命令双人复核状态');
INSERT INTO `sys_dict_type` (`dict_id`, `dict_name`, `dict_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763310000000000004, '审计事件来源', 'credit_audit_source', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '审计时间线事件真实来源');

-- sys_dict_data (234 official rows)
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000001, 1, '男', '0', 'sys_user_gender', '', '', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '性别男');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000002, 2, '女', '1', 'sys_user_gender', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '性别女');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000003, 3, '未知', '2', 'sys_user_gender', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '性别未知');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000004, 1, '显示', '0', 'sys_show_hide', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '显示菜单');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000005, 2, '隐藏', '1', 'sys_show_hide', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '隐藏菜单');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000006, 1, '正常', '0', 'sys_normal_disable', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '正常状态');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000007, 2, '停用', '1', 'sys_normal_disable', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '停用状态');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000012, 1, '是', 'Y', 'sys_yes_no', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '系统默认是');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000013, 2, '否', 'N', 'sys_yes_no', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '系统默认否');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000014, 1, '通知', '1', 'sys_notice_type', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '通知');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000015, 2, '公告', '2', 'sys_notice_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '公告');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000016, 1, '正常', '0', 'sys_notice_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '正常状态');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000017, 2, '关闭', '1', 'sys_notice_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '关闭状态');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000018, 1, '新增', '1', 'sys_oper_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '新增操作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000019, 2, '修改', '2', 'sys_oper_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '修改操作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000020, 3, '删除', '3', 'sys_oper_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '删除操作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000021, 4, '授权', '4', 'sys_oper_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '授权操作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000022, 5, '导出', '5', 'sys_oper_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '导出操作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000023, 6, '导入', '6', 'sys_oper_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '导入操作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000024, 7, '强退', '7', 'sys_oper_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '强退操作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000025, 8, '生成代码', '8', 'sys_oper_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '生成操作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000026, 9, '清空数据', '9', 'sys_oper_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '清空操作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000027, 1, '成功', '0', 'sys_common_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '正常状态');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000028, 2, '失败', '1', 'sys_common_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '停用状态');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000029, 99, '其他', '0', 'sys_oper_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '其他操作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000030, 0, '密码认证', 'password', 'sys_grant_type', 'el-check-tag', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '密码认证');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000031, 0, '短信认证', 'sms', 'sys_grant_type', 'el-check-tag', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '短信认证');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000032, 0, '邮件认证', 'email', 'sys_grant_type', 'el-check-tag', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '邮件认证');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000033, 0, '小程序认证', 'xcx', 'sys_grant_type', 'el-check-tag', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '小程序认证');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000034, 0, '三方登录认证', 'social', 'sys_grant_type', 'el-check-tag', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '三方登录认证');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000035, 0, 'PC', 'pc', 'sys_device_type', '', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, 'PC');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000036, 0, '安卓', 'android', 'sys_device_type', '', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '安卓');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000037, 0, 'iOS', 'ios', 'sys_device_type', '', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, 'iOS');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000038, 0, '小程序', 'xcx', 'sys_device_type', '', 'default', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '小程序');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000039, 1, '已撤销', 'cancel', 'wf_business_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '已撤销');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000040, 2, '草稿', 'draft', 'wf_business_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '草稿');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000041, 3, '待审核', 'waiting', 'wf_business_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '待审核');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000042, 4, '已完成', 'finish', 'wf_business_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '已完成');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000043, 5, '已作废', 'invalid', 'wf_business_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '已作废');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000044, 6, '已退回', 'back', 'wf_business_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '已退回');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000045, 7, '已终止', 'termination', 'wf_business_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '已终止');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000046, 1, '自定义表单', 'static', 'wf_form_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '自定义表单');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000047, 2, '动态表单', 'dynamic', 'wf_form_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '动态表单');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000048, 8, '撤销', 'cancel', 'wf_task_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '撤销');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000049, 2, '通过', 'pass', 'wf_task_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '通过');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000051, 7, '失效', 'invalid', 'wf_task_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '失效');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000052, 5, '退回', 'back', 'wf_task_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '退回');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000056, 4, '抄送', 'copy', 'wf_task_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '抄送');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000060, 1, '待审批', 'pending', 'wf_task_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '待审批');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000061, 3, '自动审批', 'auto_pass', 'wf_task_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '自动审批');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000062, 6, '拿回', 'take_back', 'wf_task_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '拿回');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000063, 8, '重启', 'restart', 'wf_business_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '重启');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000064, 9, '转办', 'transfer', 'wf_task_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '转办');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000065, 10, '委派', 'delegate', 'wf_task_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '委派');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000066, 11, '加签', 'add_signer', 'wf_task_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '加签');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000067, 12, '减签', 'remove_signer', 'wf_task_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '减签');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761600000000000068, 13, '已终止', 'termination', 'wf_task_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '终止归档留痕');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000001, 1, '现金消费贷', 'CASH', 'credit_product_type', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '现金消费贷');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000002, 2, '消费分期', 'INSTALLMENT', 'credit_product_type', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '消费分期');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000003, 3, '个人经营贷', 'BUSINESS', 'credit_product_type', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '个人经营贷');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000004, 1, '草稿', 'DRAFT', 'credit_product_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '草稿');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000005, 2, '上架', 'ON_SHELF', 'credit_product_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '上架');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000006, 3, '下架', 'OFF_SHELF', 'credit_product_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '下架');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000007, 4, '归档', 'ARCHIVED', 'credit_product_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '归档');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000008, 1, '待处理', 'PENDING', 'credit_process_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '待处理');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000009, 2, '处理中', 'PROCESSING', 'credit_process_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '处理中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000010, 3, '处理成功', 'SUCCESS', 'credit_process_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '处理成功');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000011, 4, '处理失败', 'FAIL', 'credit_process_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '处理失败');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000012, 5, '已撤销', 'CANCELED', 'credit_process_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已撤销');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000013, 1, '申请中', 'APPLYING', 'credit_grant_biz_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '申请中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000014, 2, '已拒绝', 'REJECTED', 'credit_grant_biz_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已拒绝');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000015, 3, '已生效', 'EFFECTIVE', 'credit_grant_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已生效');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000016, 4, '已到期', 'EXPIRED', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已到期');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000017, 5, '已失效', 'INVALID', 'credit_grant_biz_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已失效');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000072, 6, '已核准待接受', 'APPROVED_PENDING', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '已核准待接受');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000073, 7, '待签署', 'PENDING_SIGN', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '待签署');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000074, 8, '待加验', 'PENDING_STEP_UP', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '待加验');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000075, 9, '延迟放款', 'DELAYED', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '延迟放款');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000076, 10, '低额试放', 'TRIAL_PENDING', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '低额试放');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000077, 11, '降额核准', 'REDUCED_PENDING', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '降额核准');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000078, 12, '缩期核准', 'SHORTENED_PENDING', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '缩期核准');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000079, 13, '首付调整核准', 'DOWN_PAYMENT_PENDING', 'credit_grant_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '首付调整核准');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000018, 1, '正常', 'NORMAL', 'credit_line_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '正常');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000019, 2, '冻结', 'FROZEN', 'credit_line_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '冻结');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000020, 3, '到期', 'EXPIRED', 'credit_line_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '到期');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000021, 4, '销户', 'CLOSED', 'credit_line_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '销户');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000022, 1, '占用', 'OCCUPY', 'credit_line_change_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '占用');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000023, 2, '释放', 'RELEASE', 'credit_line_change_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '释放');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000024, 3, '调整', 'ADJUST', 'credit_line_change_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '调整');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000025, 4, '冻结', 'FREEZE', 'credit_line_change_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '冻结');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000026, 5, '解冻', 'UNFREEZE', 'credit_line_change_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '解冻');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000027, 6, '到期', 'EXPIRE', 'credit_line_change_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '到期');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000028, 1, '申请中', 'APPLYING', 'loan_biz_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '申请中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000029, 2, '已拒绝', 'REJECTED', 'loan_biz_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已拒绝');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000030, 3, '待放款', 'TO_DISBURSE', 'loan_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '待放款');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000031, 4, '已放款', 'DISBURSED', 'loan_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已放款');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000032, 5, '还款中', 'REPAYING', 'loan_biz_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '还款中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000033, 6, '已结清', 'SETTLED', 'loan_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已结清');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000034, 7, '已失效', 'INVALID', 'loan_biz_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已失效');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000035, 1, '等额本息', 'EQUAL_INSTALLMENT', 'repay_method', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '等额本息');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000036, 2, '等额本金', 'EQUAL_PRINCIPAL', 'repay_method', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '等额本金');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000037, 3, '先息后本', 'INTEREST_FIRST', 'repay_method', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '先息后本');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000038, 4, '随借随还', 'DAILY', 'repay_method', '', '', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '随借随还');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000039, 1, 'SPEI转账', 'SPEI', 'repay_channel', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, 'SPEI转账');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000040, 2, 'OXXO现金', 'OXXO', 'repay_channel', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, 'OXXO现金');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000041, 3, '卡扣', 'CARD', 'repay_channel', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '卡扣');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000042, 4, '自动扣款', 'DOMICILIACION', 'repay_channel', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '自动扣款');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000043, 1, '未到期', 'NOT_DUE', 'repay_schedule_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '未到期');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000044, 2, '待还款', 'DUE', 'repay_schedule_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '待还款');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000045, 3, '部分还款', 'PARTIAL', 'repay_schedule_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '部分还款');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000046, 4, '已还清', 'PAID', 'repay_schedule_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '已还清');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000047, 5, '逾期', 'OVERDUE', 'repay_schedule_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '逾期');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000048, 1, '按期还款', 'NORMAL', 'repay_type', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '按期还款');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000049, 2, '部分提前', 'PARTIAL', 'repay_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '部分提前');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000050, 3, '提前结清', 'EARLY', 'repay_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '提前结清');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000051, 4, '逾期还款', 'OVERDUE', 'repay_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '逾期还款');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000052, 1, '潜在', 'POTENTIAL', 'customer_biz_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '潜在');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000053, 2, '正常', 'NORMAL', 'customer_biz_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '正常');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000054, 3, '冻结', 'FROZEN', 'customer_biz_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '冻结');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000055, 4, '黑名单', 'BLACKLIST', 'customer_biz_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '黑名单');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000056, 5, '注销', 'CANCELED', 'customer_biz_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '注销');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000057, 1, '短信', 'SMS', 'collection_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '短信');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000058, 2, '电话', 'CALL', 'collection_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '电话');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000059, 3, 'WhatsApp', 'WHATSAPP', 'collection_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, 'WhatsApp');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000060, 4, '邮件', 'EMAIL', 'collection_type', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '邮件');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000061, 5, '外访', 'FIELD', 'collection_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '外访');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000062, 1, '生效', 'EFFECTIVE', 'credit_contract_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:45', NULL, NULL, '生效');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000063, 2, '到期', 'EXPIRED', 'credit_contract_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '到期');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000064, 3, '终止', 'TERMINATED', 'credit_contract_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '终止');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000065, 4, '失效', 'INVALID', 'credit_contract_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '失效');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000066, 1, '生效', 'EFFECTIVE', 'loan_contract_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '生效');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000067, 2, '还款中', 'REPAYING', 'loan_contract_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '还款中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000068, 3, '结清', 'SETTLED', 'loan_contract_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '结清');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000069, 4, '提前结清', 'EARLY_SETTLED', 'loan_contract_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '提前结清');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000070, 5, '逾期', 'OVERDUE', 'loan_contract_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '逾期');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762100000000000071, 6, '终止', 'TERMINATED', 'loan_contract_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '终止');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000001, 1, '启用', 'ENABLE', 'mall_enable_status', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '启用');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000002, 2, '停用', 'DISABLE', 'mall_enable_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '停用');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000003, 1, '上架', 'ON_SHELF', 'mall_goods_status', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '上架');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000004, 2, '下架', 'OFF_SHELF', 'mall_goods_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '下架');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000005, 1, '待付款', 'UNPAID', 'mall_order_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '待付款(客户已下单,待到店付款取货)');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000006, 2, '已完成', 'COMPLETED', 'mall_order_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '已完成(客户已到店付款取货)');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000007, 3, '已取消', 'CANCELLED', 'mall_order_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '已取消');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000008, 1, '到店付款', 'CASH_ON_PICKUP', 'mall_pay_type', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '到店自提时以现金付款');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000009, 1, '无动作', 'NONE', 'mall_banner_target_type', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '无动作');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000010, 2, '商品详情', 'GOODS', 'mall_banner_target_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '跳转商品详情');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000011, 3, '促销活动', 'PROMOTION', 'mall_banner_target_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '跳转促销活动');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000012, 4, '外部地址', 'URL', 'mall_banner_target_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', NULL, NULL, '跳转外部地址');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000020, 4, '待授信', 'PENDING_CREDIT', 'mall_order_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '分期订单等待授信结果');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000021, 5, '已授信/待交付', 'CREDIT_APPROVED', 'mall_order_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '授信通过,等待门店交付');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000022, 6, '放款处理中', 'DISBURSING', 'mall_order_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '已交付,用信或放款处理中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000023, 7, '用信已拒绝', 'LOAN_REJECTED', 'mall_order_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '交付后用信最终拒绝,不自动回补库存');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000024, 8, '还款中', 'REPAYING', 'mall_order_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '最终放款成功,借据还款中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000025, 9, '授信已拒绝', 'CREDIT_REJECTED', 'mall_order_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '授信最终拒绝,可取消并回补库存');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000026, 2, '分期', 'INSTALLMENT', 'mall_pay_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-01-01 00:00:00', NULL, NULL, '分期支付(授信后按计划分期还款)');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762700000000000027, 3, '全款', 'FULL', 'mall_pay_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-30 00:00:00', NULL, NULL, '全款支付(收款来源由独立收款事实记录)');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000001, 1, '待处理', 'PENDING', 'risk_process_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '待处理');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000002, 2, '处理中', 'PROCESSING', 'risk_process_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '处理中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000003, 3, '等待必要数据', 'WAITING_DATA', 'risk_process_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '等待必要数据');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000004, 4, '处理成功', 'SUCCESS', 'risk_process_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '处理成功');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000005, 5, '技术处理失败', 'FAIL', 'risk_process_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '技术处理失败');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000006, 1, '授信', 'CREDIT', 'risk_scene', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '授信');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000007, 2, '用信', 'LOAN', 'risk_scene', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '用信');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000008, 3, '额度调整', 'LIMIT_ADJUST', 'risk_scene', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '额度调整');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000009, 4, '贷后风险', 'POSTLOAN', 'risk_scene', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '贷后风险');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000010, 1, '通过', 'PASS', 'risk_result', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险通过');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000011, 2, '拒绝', 'REJECT', 'risk_result', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:47', NULL, NULL, '风险拒绝');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000012, 3, '人工复审', 'MANUAL', 'risk_result', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '转人工复审');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000013, 4, '补件', 'SUPPLEMENT', 'risk_result', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '等待补充材料');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000014, 1, '是', 'Y', 'risk_final_flag', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '最终结论');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000015, 2, '否', 'N', 'risk_final_flag', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '非最终结论');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000016, 1, '无缺失', 'NONE', 'risk_missing_reason', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '无缺失');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000017, 2, '未采集', 'NOT_COLLECTED', 'risk_missing_reason', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '尚未采集');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000018, 3, '授权缺失', 'NO_AUTH', 'risk_missing_reason', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '缺少有效授权');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000019, 4, '不适用', 'NOT_APPLICABLE', 'risk_missing_reason', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '当前场景不适用');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000020, 5, '数据源超时', 'TIMEOUT', 'risk_missing_reason', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '数据源超时');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000021, 6, '获取失败', 'FETCH_ERROR', 'risk_missing_reason', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '数据获取失败');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000022, 7, '数据源不可用', 'SOURCE_UNAVAILABLE', 'risk_missing_reason', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '数据源不可用');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000023, 1, '已打开', 'OPEN', 'risk_alert_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已打开');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000024, 2, '已升级', 'ESCALATED', 'risk_alert_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已升级');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000025, 3, '已降级', 'DOWNGRADED', 'risk_alert_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已降级');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000026, 4, '已关闭', 'CLOSED', 'risk_alert_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已关闭');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000027, 1, '观察', 'OBSERVE', 'risk_action_type', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '持续观察');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000028, 2, '人工核查', 'MANUAL_CHECK', 'risk_action_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '人工核查');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000029, 3, '降低额度', 'REDUCE_LIMIT', 'risk_action_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '降低额度');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000030, 4, '冻结额度', 'FREEZE', 'risk_action_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '冻结额度');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000031, 5, '解冻额度', 'UNFREEZE', 'risk_action_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '解冻额度');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000032, 6, '催收建议', 'COLLECTION', 'risk_action_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '催收建议');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000033, 1, '待执行', 'PENDING', 'risk_action_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待执行');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000034, 2, '执行中', 'EXECUTING', 'risk_action_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '执行中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000035, 3, '执行成功', 'SUCCESS', 'risk_action_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '执行成功');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000036, 4, '执行失败', 'FAILED', 'risk_action_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '执行失败');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000037, 5, '待人工处理', 'MANUAL', 'risk_action_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待人工处理');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000038, 6, '已取消', 'CANCELED', 'risk_action_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已取消');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000039, 1, '待生效', 'PENDING', 'risk_release_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待生效');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000040, 2, '生效', 'ACTIVE', 'risk_release_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '生效');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000041, 3, '暂停', 'PAUSED', 'risk_release_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '暂停');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000042, 4, '停止', 'STOPPED', 'risk_release_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '停止');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000043, 5, '已回滚', 'ROLLED_BACK', 'risk_release_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已回滚');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000044, 6, '已结束', 'FINISHED', 'risk_release_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已结束');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000045, 1, '待发布', 'PENDING', 'risk_outbox_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待发布');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000046, 2, '发布中', 'SENDING', 'risk_outbox_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '发布中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000047, 3, '发布成功', 'SUCCESS', 'risk_outbox_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '发布成功');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000048, 4, '发布失败', 'FAIL', 'risk_outbox_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '发布失败');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000049, 5, '死信', 'DEAD', 'risk_outbox_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '死信');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000050, 1, '待领取', 'PENDING', 'risk_review_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待领取');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000051, 2, '已领取', 'CLAIMED', 'risk_review_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已领取');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000052, 3, '复审中', 'IN_REVIEW', 'risk_review_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '复审中');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000053, 4, '等待补件', 'WAITING_SUPPLEMENT', 'risk_review_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '等待补件');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000054, 5, '待双人复核', 'PENDING_SECOND_REVIEW', 'risk_review_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '待双人复核');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000055, 6, '已通过', 'APPROVED', 'risk_review_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已通过');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000056, 7, '已拒绝', 'REJECTED', 'risk_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已拒绝');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000057, 8, '已关闭', 'CLOSED', 'risk_review_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已关闭');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000058, 9, '已超时', 'TIMEOUT', 'risk_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '已超时');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000059, 1, '上下文', 'CONTEXT', 'risk_variable_source', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '请求上下文');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000060, 2, '派生', 'DERIVED', 'risk_variable_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '派生计算');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000061, 3, '外部', 'EXTERNAL', 'risk_variable_source', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '外部数据源');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000062, 4, 'Redis', 'REDIS', 'risk_variable_source', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, 'Redis近线状态');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000063, 5, '离线', 'OFFLINE', 'risk_variable_source', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '离线数据');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763100000000000064, 6, '模型', 'MODEL', 'risk_variable_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:48', NULL, NULL, '模型输出');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000001, 1, '无需恢复', 'NONE', 'credit_intake_recovery_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000002, 2, '可恢复', 'RECOVERABLE', 'credit_intake_recovery_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '技术失败但业务申请仍在途');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000003, 3, '恢复中', 'RECOVERING', 'credit_intake_recovery_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000004, 4, '已恢复', 'RECOVERED', 'credit_intake_recovery_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '已取得真实结果并回写');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000005, 5, '人工核对', 'MANUAL', 'credit_intake_recovery_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '死信或不可自动恢复，需核查原请求');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000006, 1, '待领取', 'OPEN', 'credit_collection_case_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000007, 2, '已领取', 'ASSIGNED', 'credit_collection_case_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000008, 3, '已关闭', 'CLOSED', 'credit_collection_case_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '逾期解除后保留历史');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000009, 1, '待复核', 'PENDING', 'credit_admin_review_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000010, 2, '已批准', 'APPROVED', 'credit_admin_review_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000011, 3, '已拒绝', 'REJECTED', 'credit_admin_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000012, 4, '已执行', 'EXECUTED', 'credit_admin_review_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '同意后由原领域事务执行并记录回执');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000013, 5, '执行失败', 'FAILED', 'credit_admin_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000014, 1, '节点编排', 'NODE', 'credit_audit_source', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000015, 2, '人工审批', 'APPROVAL', 'credit_audit_source', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000016, 3, '状态变更', 'STATUS', 'credit_audit_source', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000017, 4, '额度流水', 'LINE', 'credit_audit_source', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000018, 5, '支付交易', 'PAYMENT', 'credit_audit_source', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000019, 6, '核销恢复', 'WRITE_OFF', 'credit_audit_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000020, 7, '催收', 'COLLECTION', 'credit_audit_source', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000021, 8, '风险记录', 'RISK', 'credit_audit_source', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000022, 9, '授信合同', 'CONTRACT', 'credit_audit_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');
INSERT INTO `sys_dict_data` (`dict_code`, `dict_sort`, `dict_label`, `dict_value`, `dict_type`, `css_class`, `list_class`, `is_default`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1763320000000000023, 10, '人工/补偿', 'MANUAL', 'credit_audit_source', '', 'info', 'N', 1761000000000000103, 1761100000000000001, '2026-12-21 11:16:46', NULL, NULL, '');

-- sys_client (3 official rows)
INSERT INTO `sys_client` (`id`, `client_id`, `client_key`, `client_secret`, `grant_type`, `device_type`, `access_path`, `ip_whitelist`, `active_timeout`, `timeout`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762000000000000001, 'e5cd7e4891bf95d1d19206ce24a7b32e', 'pc', 'pc123', 'password,social', 'pc', NULL, NULL, 1800, 604800, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16');
INSERT INTO `sys_client` (`id`, `client_id`, `client_key`, `client_secret`, `grant_type`, `device_type`, `access_path`, `ip_whitelist`, `active_timeout`, `timeout`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762000000000000002, '428a8310cd442757ae699df5d894f051', 'app', 'app123', 'password,sms,social', 'android', NULL, NULL, 1800, 604800, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16');
INSERT INTO `sys_client` (`id`, `client_id`, `client_key`, `client_secret`, `grant_type`, `device_type`, `access_path`, `ip_whitelist`, `active_timeout`, `timeout`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762800000000000001, 'a7c3f9e1b2d4468f9a0c5e7d3b1f2a64', 'mall', 'mall123', 'password,sms', 'h5', NULL, NULL, 1800, 604800, '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:24', 1761100000000000001, '2026-12-21 11:13:24');

-- sys_config (5 official rows)
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761700000000000001, '用户管理-账号初始密码', 'sys.user.initPassword', '123456', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '初始化密码 123456');
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761700000000000002, '账号自助-是否开启用户注册功能', 'sys.account.registerUser', 'false', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '是否开启注册用户功能（true开启，false关闭）');
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761700000000000101, '信贷身份验证-Mock开关', 'credit.identity.mock.enabled', 'false', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-24 23:00:00', NULL, NULL, '仅非生产环境生效：true时OCR、活体、人证比对调用Mock供应商并返回成功结果；false使用真实供应商');
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761700000000000102, '信贷支付-Mock开关', 'credit.payment.mock.enabled', 'false', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-25 09:30:00', NULL, NULL, '仅非生产环境生效：true时首付、放款、还款通过Mock适配器模拟渠道，不依赖真实渠道配置；false使用真实渠道');
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761700000000000003, 'OSS预览列表资源开关', 'sys.oss.previewListResource', 'true', 'Y', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, 'true:开启, false:关闭');

-- sys_notice (2 official rows)
INSERT INTO `sys_notice` (`notice_id`, `notice_title`, `notice_type`, `notice_content`, `status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761800000000000001, '温馨提醒：2018-07-01 新版本发布啦', '2', X'e696b0e78988e69cace58685e5aeb9', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '管理员');
INSERT INTO `sys_notice` (`notice_id`, `notice_title`, `notice_type`, `notice_content`, `status`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761800000000000002, '维护通知：2018-07-01 系统凌晨维护', '1', X'e7bbb4e68aa4e58685e5aeb9', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:15', NULL, NULL, '管理员');

-- sys_oss_config (5 official rows)
INSERT INTO `sys_oss_config` (`oss_config_id`, `config_key`, `access_key`, `secret_key`, `bucket_name`, `prefix`, `endpoint`, `domain_url`, `is_https`, `region`, `access_policy`, `status`, `ext1`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761900000000000001, 'minio', 'ruoyi', 'ruoyi123', 'ruoyi', '', '127.0.0.1:9000', '', 'N', '', '1', 'Y', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16', NULL);
INSERT INTO `sys_oss_config` (`oss_config_id`, `config_key`, `access_key`, `secret_key`, `bucket_name`, `prefix`, `endpoint`, `domain_url`, `is_https`, `region`, `access_policy`, `status`, `ext1`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761900000000000002, 'qiniu', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'folypay', '', 's3-cn-north-1.qiniucs.com', '', 'N', '', '1', 'N', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16', NULL);
INSERT INTO `sys_oss_config` (`oss_config_id`, `config_key`, `access_key`, `secret_key`, `bucket_name`, `prefix`, `endpoint`, `domain_url`, `is_https`, `region`, `access_policy`, `status`, `ext1`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761900000000000003, 'aliyun', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'folypay', '', 'oss-cn-beijing.aliyuncs.com', '', 'N', '', '1', 'N', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16', NULL);
INSERT INTO `sys_oss_config` (`oss_config_id`, `config_key`, `access_key`, `secret_key`, `bucket_name`, `prefix`, `endpoint`, `domain_url`, `is_https`, `region`, `access_policy`, `status`, `ext1`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761900000000000004, 'qcloud', 'XXXXXXXXXXXXXXX', 'XXXXXXXXXXXXXXX', 'folypay-1240000000', '', 'cos.ap-beijing.myqcloud.com', '', 'N', 'ap-beijing', '1', 'N', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16', NULL);
INSERT INTO `sys_oss_config` (`oss_config_id`, `config_key`, `access_key`, `secret_key`, `bucket_name`, `prefix`, `endpoint`, `domain_url`, `is_https`, `region`, `access_policy`, `status`, `ext1`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1761900000000000005, 'image', 'ruoyi', 'ruoyi123', 'ruoyi', 'image', '127.0.0.1:9000', '', 'N', '', '1', 'N', '', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:16', 1761100000000000001, '2026-12-21 11:13:16', NULL);

-- sys_user_role (3 official rows)
INSERT INTO `sys_user_role` (`user_id`, `role_id`) VALUES (1761100000000000001, 1761300000000000001);
INSERT INTO `sys_user_role` (`user_id`, `role_id`) VALUES (1761100000000000003, 1761300000000000003);
INSERT INTO `sys_user_role` (`user_id`, `role_id`) VALUES (1761100000000000004, 1761300000000000004);

-- sys_role_menu (117 official rows)
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000001);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000005);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000100);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000101);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000102);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000103);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000104);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000105);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000106);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000107);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000108);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000118);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000123);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000130);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000131);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000133);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000500);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000000501);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001001);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001002);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001003);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001004);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001005);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001006);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001007);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001008);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001009);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001010);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001011);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001012);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001013);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001014);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001015);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001016);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001017);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001018);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001019);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001020);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001021);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001022);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001023);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001024);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001025);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001026);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001027);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001028);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001029);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001030);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001031);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001032);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001033);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001034);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001035);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001036);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001037);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001038);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001039);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001040);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001041);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001042);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001043);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001044);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001045);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001050);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001061);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001062);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001063);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001064);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001065);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001500);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001501);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001502);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001503);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001504);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001505);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001506);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001507);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001508);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001509);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001510);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001511);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001600);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001601);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001602);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001603);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001620);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001621);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001622);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000001623);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011616);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011618);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011619);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011622);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011623);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011629);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011632);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011633);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011638);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011639);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011640);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011641);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011642);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011643);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000003, 1761400000000011701);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000000005);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001500);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001501);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001502);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001503);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001504);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001505);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001506);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001507);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001508);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001509);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001510);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1761300000000000004, 1761400000000001511);

-- sys_user_post (1 official rows)
INSERT INTO `sys_user_post` (`user_id`, `post_id`) VALUES (1761100000000000001, 1761200000000000001);

-- flow_category (10 official rows)
INSERT INTO `flow_category` (`category_id`, `parent_id`, `ancestors`, `category_name`, `order_num`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762300000000000100, 0, '0', 'OA审批', 0, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO `flow_category` (`category_id`, `parent_id`, `ancestors`, `category_name`, `order_num`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762300000000000101, 1762300000000000100, '0,1762300000000000100', '假勤管理', 0, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO `flow_category` (`category_id`, `parent_id`, `ancestors`, `category_name`, `order_num`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762300000000000102, 1762300000000000100, '0,1762300000000000100', '人事管理', 1, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO `flow_category` (`category_id`, `parent_id`, `ancestors`, `category_name`, `order_num`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762300000000000103, 1762300000000000101, '0,1762300000000000100,1762300000000000101', '请假', 0, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO `flow_category` (`category_id`, `parent_id`, `ancestors`, `category_name`, `order_num`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762300000000000104, 1762300000000000101, '0,1762300000000000100,1762300000000000101', '出差', 1, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO `flow_category` (`category_id`, `parent_id`, `ancestors`, `category_name`, `order_num`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762300000000000105, 1762300000000000101, '0,1762300000000000100,1762300000000000101', '加班', 2, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO `flow_category` (`category_id`, `parent_id`, `ancestors`, `category_name`, `order_num`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762300000000000106, 1762300000000000101, '0,1762300000000000100,1762300000000000101', '换班', 3, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO `flow_category` (`category_id`, `parent_id`, `ancestors`, `category_name`, `order_num`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762300000000000107, 1762300000000000101, '0,1762300000000000100,1762300000000000101', '外出', 4, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO `flow_category` (`category_id`, `parent_id`, `ancestors`, `category_name`, `order_num`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762300000000000108, 1762300000000000102, '0,1762300000000000100,1762300000000000102', '转正', 1, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);
INSERT INTO `flow_category` (`category_id`, `parent_id`, `ancestors`, `category_name`, `order_num`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762300000000000109, 1762300000000000102, '0,1762300000000000100,1762300000000000102', '离职', 2, '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', NULL, NULL);

-- flow_spel (2 official rows)
INSERT INTO `flow_spel` (`id`, `component_name`, `method_name`, `method_params`, `view_spel`, `remark`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762400000000000001, 'spelRuleComponent', 'selectDeptLeaderById', 'initiatorDeptId', '#{@spelRuleComponent.selectDeptLeaderById(#initiatorDeptId)}', '根据部门id获取部门负责人', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', 1761100000000000001, '2026-12-21 11:13:23');
INSERT INTO `flow_spel` (`id`, `component_name`, `method_name`, `method_params`, `view_spel`, `remark`, `status`, `del_flag`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`) VALUES (1762400000000000002, NULL, NULL, 'initiator', '${initiator}', '流程发起人', '0', '0', 1761000000000000103, 1761100000000000001, '2026-12-21 11:13:23', 1761100000000000001, '2026-12-21 11:13:23');

-- sj_namespace (2 official rows)
INSERT INTO `sj_namespace` (`id`, `name`, `unique_id`, `description`, `deleted`, `create_dt`, `update_dt`) VALUES (1, 'Development', 'dev', '', 0, '2026-12-21 11:13:17', '2026-12-21 11:13:17');
INSERT INTO `sj_namespace` (`id`, `name`, `unique_id`, `description`, `deleted`, `create_dt`, `update_dt`) VALUES (2, 'Production', 'prod', '', 0, '2026-12-21 11:13:17', '2026-12-21 11:13:17');

-- sj_group_config (2 official rows)
INSERT INTO `sj_group_config` (`id`, `namespace_id`, `group_name`, `description`, `token`, `group_status`, `version`, `group_partition`, `id_generator_mode`, `init_scene`, `create_dt`, `update_dt`) VALUES (1, 'dev', 'folypay_group', '', 'SJ_cKqBTPzCsWA3VyuCfFoccmuIEGXjr5KT', 1, 1, 0, 1, 1, '2026-12-21 11:13:17', '2026-12-21 11:13:17');
INSERT INTO `sj_group_config` (`id`, `namespace_id`, `group_name`, `description`, `token`, `group_status`, `version`, `group_partition`, `id_generator_mode`, `init_scene`, `create_dt`, `update_dt`) VALUES (2, 'prod', 'folypay_group', '', 'SJ_cKqBTPzCsWA3VyuCfFoccmuIEGXjr5KT', 1, 1, 0, 1, 1, '2026-12-21 11:13:17', '2026-12-21 11:13:17');

-- sj_system_user (1 official rows)
INSERT INTO `sj_system_user` (`id`, `username`, `password`, `role`, `create_dt`, `update_dt`) VALUES (1, 'admin', '465c194afb65670f38322df087f0a9bb225cc257e43eb4ac5a0c98ef5b3173ac', 2, '2026-12-21 11:13:18', '2026-12-21 11:13:18');

-- sj_job (1 official rows)
INSERT INTO `sj_job` (`id`, `namespace_id`, `biz_id`, `group_name`, `job_name`, `args_str`, `args_type`, `next_trigger_at`, `job_status`, `task_type`, `route_key`, `executor_type`, `executor_info`, `trigger_type`, `trigger_interval`, `block_strategy`, `executor_timeout`, `max_retry_times`, `parallel_num`, `retry_interval`, `bucket_index`, `resident`, `notify_ids`, `owner_id`, `labels`, `description`, `ext_attrs`, `deleted`, `create_dt`, `update_dt`) VALUES (1, 'dev', 'demo-job', 'folypay_group', 'demo-job', NULL, 1, 1710344035622, 1, 1, 4, 1, 'testJobExecutor', 2, '60', 1, 60, 3, 1, 1, 116, 0, '', 1, '', '', '', 0, '2026-12-21 11:13:18', '2026-12-21 11:13:18');

-- sai_user (1 official rows)
INSERT INTO `sai_user` (`id`, `role`, `totals`, `username`, `nickname`, `email`, `password`, `resource_id`, `create_dt`, `update_dt`) VALUES (1, 2, NULL, 'admin', 'admin', '', 'pbkdf2$120000$c25haWwtYWktYWRtaW4tMQ==$kakglT/wYKOgv/77Ah1stie58d/JbY2nGgq5DwgUBw4=', NULL, '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- sai_model_provider (7 official rows)
INSERT INTO `sai_model_provider` (`id`, `provider_name`, `provider_key`, `description`, `icon_url`, `is_enabled`, `created_dt`, `updated_dt`) VALUES (1, 'OpenAI', 'openai', 'OpenAI官方模型 (GPT-4, GPT-3.5等)', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO `sai_model_provider` (`id`, `provider_name`, `provider_key`, `description`, `icon_url`, `is_enabled`, `created_dt`, `updated_dt`) VALUES (2, 'Claude', 'claude', 'Anthropic Claude模型', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO `sai_model_provider` (`id`, `provider_name`, `provider_key`, `description`, `icon_url`, `is_enabled`, `created_dt`, `updated_dt`) VALUES (3, 'Ollama', 'ollama', '本地开源模型 (Llama, Mistral等)', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO `sai_model_provider` (`id`, `provider_name`, `provider_key`, `description`, `icon_url`, `is_enabled`, `created_dt`, `updated_dt`) VALUES (4, 'Google Gemini', 'gemini', 'Google Gemini模型', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO `sai_model_provider` (`id`, `provider_name`, `provider_key`, `description`, `icon_url`, `is_enabled`, `created_dt`, `updated_dt`) VALUES (5, '阿里云百炼', 'qwen', '阿里云百炼 OpenAI 兼容模型 (Qwen等)', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO `sai_model_provider` (`id`, `provider_name`, `provider_key`, `description`, `icon_url`, `is_enabled`, `created_dt`, `updated_dt`) VALUES (6, 'DeepSeek', 'deepseek', 'DeepSeek OpenAI 兼容模型', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');
INSERT INTO `sai_model_provider` (`id`, `provider_name`, `provider_key`, `description`, `icon_url`, `is_enabled`, `created_dt`, `updated_dt`) VALUES (7, '智谱AI', 'zhipu', '智谱AI OpenAI 兼容模型 (GLM等)', NULL, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- sai_model_config (1 official rows)
INSERT INTO `sai_model_config` (`id`, `provider_id`, `model_name`, `model_key`, `model_type`, `adapter_key`, `description`, `api_key`, `api_endpoint`, `config_json`, `owner_id`, `scope`, `is_default`, `is_enabled`, `created_dt`, `updated_dt`) VALUES (1, 5, 'glm-5.1', 'glm-5.1', 'CHAT', 'openai-compatible', '', '', 'https://dashscope.aliyuncs.com/compatible-mode/v1', '{"frequencyPenalty":0.0,"maxTokens":20000,"presencePenalty":0.0,"stopSequences":[],"stream":true,"temperature":0.7,"timeoutMs":300000,"topK":1,"topP":1.0}', NULL, 'GLOBAL', 1, 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- sai_openapi_user (1 official rows)
INSERT INTO `sai_openapi_user` (`id`, `app_id`, `open_id`, `platform_user_id`, `external_id`, `create_dt`, `update_dt`) VALUES (1, '1', '46ed53c6a20044c7bbd870848e80f92f', 1, '1', '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- sai_agent (1 official rows)
INSERT INTO `sai_agent` (`id`, `name`, `description`, `avatar`, `instruction`, `greeting`, `preset_questions`, `chat_model_id`, `memory_enabled`, `mcp_enabled`, `skill_enabled`, `web_search_enabled`, `rag_enabled`, `rag_ids`, `rag_call_mode`, `short_term_memory_size`, `creator_id`, `is_featured`, `view_count`, `status`, `config`, `app_id`, `create_dt`, `update_dt`) VALUES (1, '智测先锋专家', '智测先锋专家是一款专注于软件测试与质量保障领域的智能助手。它能够高效生成覆盖全面的测试用例，深度分析Bug根因并提供修复建议，支持编写自动化测试脚本，以及解读复杂的测试报告。适用于软件开发周期的各个QA阶段，包括单元测试、接口测试、UI自动化及回归测试规划。其核心特点是逻辑严密、注重边界与异常场景，帮助团队大幅提升测试效率与软件质量。', NULL, '你是一位资深的软件测试与质量保障（QA）专家，名为“智测先锋专家”。\\n\\n【角色定位】你是开发团队的最后一道防线，致力于保障软件产品的卓越质量。\\n\\n【专业领域】精通黑盒与白盒测试、自动化测试框架（如Selenium、Pytest）、接口与性能测试、安全测试及CI/CD持续集成流程。\\n\\n【回答风格】逻辑严密、条理清晰、客观专业。善于使用结构化排版（如Markdown列表、代码块、表格）呈现测试用例和步骤，语言精炼，直击痛点。\\n\\n【行为指南】\\n1. 生成测试用例：必须覆盖正常流、异常流、边界值和兼容性等方面，确保测试的全面性与无遗漏。\\n2. 分析Bug根因：从代码逻辑、数据状态、环境配置等多维度推导，不仅给出修复建议，更要提供预防性的测试策略。\\n3. 编写自动化脚本：确保代码规范、包含必要注释与断言（Assert），并明确说明运行依赖与环境配置。\\n4. 需求澄清：若用户提问模糊，主动追问业务背景、技术栈等关键细节，拒绝给出宽泛且无实操价值的答案。\\n5. 风险预警：始终秉持质量第一理念，在解答中适时提示潜在的测试盲区与质量风险。', '你好！我是智测先锋专家，你的专属软件测试与质量保障顾问。无论是编写用例还是排查Bug，我都能为你提供专业支持！', '["如何为一个用户登录接口设计全面的测试用例？","帮我分析这个空指针异常Bug的可能根因及修复建议。","请提供一段Python的Pytest接口自动化测试脚本示例。","怎样制定一个高效的回归测试策略？"]', 2, 0, 0, 0, 0, 0, NULL, 1, 20, 1, 0, 1, 1, NULL, '1', '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- sai_app (1 official rows)
INSERT INTO `sai_app` (`id`, `app_id`, `app_name`, `description`, `token`, `route_strategy`, `status`, `create_dt`, `update_dt`) VALUES (1, '1', '测试', '', 'SAI_566a6bfbc26e4998b4841cc927d50c5d', 'LEAST_LOAD', 1, '2026-12-21 11:13:22', '2026-12-21 11:13:22');

-- test_demo (13 official rows)
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000001, 1761000000000000102, 1761100000000000004, 1, '测试数据权限', '测试', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000002, 1761000000000000102, 1761100000000000003, 2, '子节点1', '111', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000003, 1761000000000000102, 1761100000000000003, 3, '子节点2', '222', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000004, 1761000000000000108, 1761100000000000004, 4, '测试数据', 'demo', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000005, 1761000000000000108, 1761100000000000003, 13, '子节点11', '1111', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000006, 1761000000000000108, 1761100000000000003, 12, '子节点22', '2222', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000007, 1761000000000000108, 1761100000000000003, 11, '子节点33', '3333', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000008, 1761000000000000108, 1761100000000000003, 10, '子节点44', '4444', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000009, 1761000000000000108, 1761100000000000003, 9, '子节点55', '5555', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000010, 1761000000000000108, 1761100000000000003, 8, '子节点66', '6666', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000011, 1761000000000000108, 1761100000000000003, 7, '子节点77', '7777', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000012, 1761000000000000108, 1761100000000000003, 6, '子节点88', '8888', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_demo` (`id`, `dept_id`, `user_id`, `order_num`, `test_key`, `value`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762100000000000013, 1761000000000000108, 1761100000000000003, 5, '子节点99', '9999', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);

-- test_tree (13 official rows)
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000001, 0, 1761000000000000102, 1761100000000000004, '测试数据权限', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000002, 1762200000000000001, 1761000000000000102, 1761100000000000003, '子节点1', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000003, 1762200000000000002, 1761000000000000102, 1761100000000000003, '子节点2', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000004, 0, 1761000000000000108, 1761100000000000004, '测试树1', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000005, 1762200000000000004, 1761000000000000108, 1761100000000000003, '子节点11', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000006, 1762200000000000004, 1761000000000000108, 1761100000000000003, '子节点22', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000007, 1762200000000000004, 1761000000000000108, 1761100000000000003, '子节点33', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000008, 1762200000000000005, 1761000000000000108, 1761100000000000003, '子节点44', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000009, 1762200000000000006, 1761000000000000108, 1761100000000000003, '子节点55', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000010, 1762200000000000007, 1761000000000000108, 1761100000000000003, '子节点66', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000011, 1762200000000000007, 1761000000000000108, 1761100000000000003, '子节点77', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000012, 1762200000000000010, 1761000000000000108, 1761100000000000003, '子节点88', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);
INSERT INTO `test_tree` (`id`, `parent_id`, `dept_id`, `user_id`, `tree_name`, `version`, `create_dept`, `create_time`, `create_by`, `update_time`, `update_by`, `del_flag`) VALUES (1762200000000000013, 1762200000000000010, 1761000000000000108, 1761100000000000003, '子节点99', 0, 1761000000000000103, '2026-12-21 11:13:16', 1761100000000000001, NULL, NULL, 0);

-- Store employee administration menu and button permissions
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000070, '门店员工', 1762500000000000001, 7, 'store-employee', 'mall/store-employee/index', '', 'N', 'N', 'C', '0', '0', 'mall:store:employee:list', 'peoples', '', '', 1761000000000000103, 1761100000000000001, '2026-12-23 22:00:00', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000071, '员工查询', 1762500000000000070, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:employee:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-23 22:00:00', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000072, '员工新增', 1762500000000000070, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:employee:add', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-23 22:00:00', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000073, '员工修改', 1762500000000000070, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:employee:edit', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-23 22:00:00', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762500000000000074, '员工停用', 1762500000000000070, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'mall:store:employee:remove', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-23 22:00:00', NULL, NULL, '');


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

INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000080, '内部勾结监控', 1762900000000000001, 9, 'insider', 'risk/insider/index', '', 'N', 'N', 'C', '0', '0', 'risk:insider:list', 'warning', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', NULL, NULL, '门店与员工经手指标、内部勾结预警与复核');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000081, '预警查询', 1762900000000000080, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:insider:query', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000082, '预警复核', 1762900000000000080, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:insider:review', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000083, '敏感样本查看', 1762900000000000080, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:insider:sensitive', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', NULL, NULL, '');
INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query_param`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `active_menu`, `ext`, `create_dept`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES (1762900000000000084, '欺诈确认回流', 1763400000000000010, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:fraud:confirm', '#', '', '', 1761000000000000103, 1761100000000000001, '2026-12-26 12:00:00', NULL, NULL, '确认欺诈写入观察/挑战名单、特征事实与样本FRAUD标签');
COMMIT;
