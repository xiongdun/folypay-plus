-- ----------------------------
-- FolyPay-Plus 风险决策平台 PostgreSQL 回滚脚本
-- 仅删除 postgres_ry_risk.sql 创建的表, 按依赖使用逆序执行
-- 注意: 回滚将永久删除风险决策与证据数据, 执行前须完成审批和备份
-- ----------------------------

drop table if exists risk_decision_archive;
drop table if exists risk_outbox_event;
drop table if exists risk_collection_outcome;
drop table if exists risk_behavior_view;
drop table if exists risk_sample_label;
drop table if exists risk_sample;
drop table if exists risk_y_def;
drop table if exists risk_model_validation;
drop table if exists risk_model_version;
drop table if exists risk_model;
drop table if exists risk_action;
drop table if exists risk_alert;
drop table if exists risk_event;
drop table if exists risk_review_action;
drop table if exists risk_review_task;
drop table if exists risk_datasource_log;
drop table if exists risk_list_entry;
drop table if exists risk_variable_offline_value;
drop table if exists risk_variable_set_item;
drop table if exists risk_variable_set;
drop table if exists risk_variable_lineage;
drop table if exists risk_variable_version;
drop table if exists risk_variable;
drop table if exists risk_experiment;
drop table if exists risk_strategy_release;
drop table if exists risk_strategy_node;
drop table if exists risk_strategy_version;
drop table if exists risk_strategy;
drop table if exists risk_decision_model;
drop table if exists risk_decision_feature;
drop table if exists risk_decision_rule_hit;
drop table if exists risk_decision_node;
drop table if exists risk_decision_payload;
drop table if exists risk_decision;
