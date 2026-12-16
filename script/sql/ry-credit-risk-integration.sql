-- ============================================================
-- credit 与 risk 决策及贷后集成增量脚本(MySQL)
-- 范围: OpenSpec 5.3-5.11、8.1-8.8；包含贷后Outbox、风险处置和催收关联
-- 执行前检查历史credit_contract.apply_id、credit_line.credit_contract_id、
-- loan_contract.loan_apply_id是否存在重复；存在时须先按业务审批清理再添加唯一索引
-- ============================================================

alter table credit_product
  add column risk_auto_grant char(1) not null default 'N' comment '最终风险通过后允许自动授信生效(Y/N)' after biz_status;

alter table credit_apply
  add column risk_decision_id bigint(20) default null comment '风险决策ID' after risk_result,
  add column risk_process_status varchar(32) default null comment '风险处理状态' after risk_decision_id,
  add column risk_final_flag char(1) default 'N' comment '风险最终结论标记(Y/N)' after risk_process_status,
  add column risk_reason_summary varchar(1000) default null comment '必要风险原因摘要' after risk_final_flag,
  add column risk_suggest_amount decimal(18,2) default null comment '风险建议额度' after risk_reason_summary,
  add column risk_suggest_term int(11) default null comment '风险建议期限(期数)' after risk_suggest_amount,
  add column risk_suggest_rate decimal(10,6) default null comment '风险建议年利率' after risk_suggest_term,
  add column approve_rate decimal(10,6) default null comment '最终批准年利率' after risk_suggest_rate,
  add key idx_credit_apply_risk_decision (risk_decision_id),
  add key idx_credit_apply_risk_recovery (biz_status, process_status, apply_no);

alter table loan_apply
  add column risk_decision_id bigint(20) default null comment '风险决策ID' after device_id,
  add column risk_score int(11) default null comment '风险评分' after risk_decision_id,
  add column risk_result varchar(32) default null comment '风险结果' after risk_score,
  add column risk_process_status varchar(32) default null comment '风险处理状态' after risk_result,
  add column risk_final_flag char(1) default 'N' comment '风险最终结论标记(Y/N)' after risk_process_status,
  add column risk_reason_summary varchar(1000) default null comment '必要风险原因摘要' after risk_final_flag,
  add key idx_loan_apply_risk_decision (risk_decision_id),
  add key idx_loan_apply_risk_recovery (biz_status, process_status, apply_no);

alter table approve_log
  add column risk_decision_id bigint(20) default null comment '关联风险决策ID' after action,
  add unique key uk_approve_log_risk_action (biz_type, biz_id, node, action, risk_decision_id),
  add key idx_approve_log_risk_decision (risk_decision_id);

alter table credit_contract add unique key uk_credit_contract_apply (apply_id);
alter table credit_line add unique key uk_credit_line_contract (credit_contract_id);
alter table loan_contract add unique key uk_loan_contract_apply (loan_apply_id);

create table credit_outbox_event (
  outbox_id          bigint(20)     not null                   comment 'Outbox记录ID',
  event_id           varchar(160)   not null                   comment '全局事件编号',
  event_type         varchar(64)    not null                   comment '事件类型(RISK_DECISION_REQUEST/LOAN_DISBURSED/REPAY_VERIFIED/OVERDUE/SETTLED/COLLECTION_RESULT)',
  aggregate_type     varchar(32)    not null                   comment '聚合类型(CREDIT/LOAN)',
  aggregate_id       varchar(64)    not null                   comment '聚合业务ID',
  scene_code         varchar(32)    not null                   comment '决策场景编码',
  request_id         varchar(64)    not null                   comment '稳定业务请求流水号',
  context_version    varchar(64)    not null                   comment '风险上下文模式版本',
  payload_data       longtext       not null                   comment '固定风险决策请求或统一贷后事件JSON',
  payload_hash       varchar(64)    not null                   comment '请求报文SHA-256',
  decision_id        bigint(20)     default null               comment '风险决策ID',
  result_payload     longtext                                comment '已取得的风险结果JSON',
  publish_status     varchar(32)    not null default 'PENDING' comment '投递状态(PENDING/PROCESSING/DECIDED/RETRY/SUCCESS/DEAD)',
  retry_count        int(11)        not null default 0         comment '已重试次数',
  max_retry_count    int(11)        not null default 20        comment '最大重试次数',
  available_time     datetime(3)    not null                   comment '可投递时间',
  next_retry_time    datetime(3)    default null               comment '下次重试时间',
  last_retry_time    datetime(3)    default null               comment '最近投递时间',
  published_time     datetime(3)    default null               comment '完成时间',
  last_error         varchar(2000)  default null               comment '最近错误',
  version            int(11)        not null default 0         comment '乐观锁',
  create_dept        bigint(20)     default null               comment '创建部门',
  create_by          bigint(20)     default null               comment '创建者',
  create_time        datetime(3)    default null               comment '创建时间',
  update_by          bigint(20)     default null               comment '更新者',
  update_time        datetime(3)    default null               comment '更新时间',
  remark             varchar(500)   default null               comment '备注',
  del_flag           char(1)        default '0'                comment '删除标志(0存在 1删除)',
  primary key (outbox_id),
  unique key uk_credit_outbox_event_id (event_id),
  unique key uk_credit_outbox_request (scene_code, request_id, event_type),
  key idx_credit_outbox_retry (publish_status, next_retry_time),
  key idx_credit_outbox_decision (decision_id)
) engine=innodb comment = '信贷风险决策请求及贷后风险事件Outbox';

alter table collection_record
  add column risk_alert_id bigint(20) default null comment 'risk预警关联ID' after next_follow_time,
  add column risk_action_request_id varchar(64) default null comment 'risk处置请求编号' after risk_alert_id,
  add unique key uk_collection_risk_action (risk_action_request_id),
  add key idx_collection_risk_alert (risk_alert_id);

create table credit_risk_action (
  credit_action_id  bigint(20)     not null                   comment 'credit处置记录ID',
  action_request_id varchar(64)    not null                   comment 'risk处置请求编号(唯一)',
  action_type       varchar(32)    not null                   comment '处置类型',
  alert_id          bigint(20)     default null               comment 'risk预警关联ID',
  request_payload   longtext       not null                   comment '固定处置命令JSON',
  request_hash      varchar(64)    not null                   comment '处置命令SHA-256',
  receipt_no        varchar(64)    not null                   comment 'credit回执编号',
  action_status     varchar(32)    not null                   comment '回执状态(PROCESSING/SUCCESS/REJECTED/FAILED)',
  response_payload  longtext                                 comment '完整回执JSON',
  reject_reason     varchar(1000)  default null               comment '业务拒绝原因',
  create_dept       bigint(20)     default null               comment '创建部门',
  create_by         bigint(20)     default null               comment '创建者',
  create_time       datetime(3)    default null               comment '创建时间',
  update_by         bigint(20)     default null               comment '更新者',
  update_time       datetime(3)    default null               comment '更新时间',
  remark            varchar(500)   default null               comment '备注',
  del_flag          char(1)        default '0'                comment '删除标志(0存在 1删除)',
  primary key (credit_action_id),
  unique key uk_credit_risk_action_request (action_request_id),
  unique key uk_credit_risk_action_receipt (receipt_no),
  key idx_credit_risk_action_alert (alert_id)
) engine=innodb comment = 'credit风险处置幂等执行及回执表';
