-- ----------------------------
-- 信贷管理运营：命令幂等回执、双人复核、催收领取案件与敏感访问审计（MySQL）
-- 目标库: 信贷业务库（ry-credit），在 ry-credit.sql 及后续迁移之后执行
-- 只新增管理支撑表，不重写既有信贷业务表或历史审计数据
-- ----------------------------

create table if not exists credit_admin_command (
  command_id        bigint(20)      not null                  comment '命令回执ID',
  request_id        varchar(128)    not null                  comment '客户端业务请求号(幂等键)',
  command_type      varchar(64)     not null                  comment '专用命令类型',
  business_id       bigint(20)                               comment '业务主键',
  actor_id          varchar(128)    not null                  comment '申请人/操作者账号',
  request_hash      varchar(64)     not null                  comment '命令与参数SHA-256',
  status            varchar(24)     not null                  comment '执行结果状态',
  result_json       longtext                                  comment '首次执行结果快照',
  error_message     varchar(512)                              comment '失败原因(成功为空)',
  create_time       datetime                                  comment '创建时间',
  update_time       datetime                                  comment '更新时间',
  primary key (command_id),
  unique key uk_credit_admin_command_request (request_id),
  key idx_credit_admin_command_business (command_type, business_id)
) engine=innodb comment='信贷管理命令幂等回执';

create table if not exists credit_admin_review (
  review_id         bigint(20)      not null                  comment '复核申请ID',
  request_id        varchar(128)    not null                  comment '原业务请求号',
  command_type      varchar(64)     not null                  comment '被复核命令类型',
  business_id       bigint(20)      not null                  comment '业务主键',
  payload_json      longtext        not null                  comment '待复核参数快照',
  expected_version  varchar(128)                              comment '客户端读取版本',
  reason            varchar(500)    not null                  comment '申请原因',
  requested_by      varchar(128)    not null                  comment '申请人账号',
  requested_time    datetime        not null                  comment '申请时间',
  status            varchar(24)     not null                  comment 'PENDING/APPROVED/REJECTED/EXECUTED/FAILED',
  reviewed_by       varchar(128)                              comment '复核人账号',
  reviewed_time     datetime                                  comment '复核时间',
  review_note       varchar(500)                              comment '复核意见',
  result_json       longtext                                  comment '批准执行结果快照',
  result_message    varchar(512)                              comment '执行结果摘要',
  primary key (review_id),
  unique key uk_credit_admin_review_request (request_id),
  key idx_credit_admin_review_business (command_type, business_id),
  key idx_credit_admin_review_pending (status, requested_time)
) engine=innodb comment='信贷高风险命令双人复核';

create table if not exists credit_admin_collection_case (
  case_id           bigint(20)      not null                  comment '催收案件ID',
  loan_contract_id  bigint(20)      not null                  comment '借据ID',
  status            varchar(24)     not null                  comment 'OPEN/ASSIGNED/CLOSED',
  owner_id          varchar(128)                              comment '当前负责人账号',
  owner_name        varchar(128)                              comment '当前负责人名称',
  assigned_time     datetime                                  comment '领取/分派时间',
  next_follow_time  datetime                                  comment '计划下次跟进时间',
  version           int(11)         not null default 0        comment '乐观锁版本',
  create_time       datetime                                  comment '创建时间',
  update_time       datetime                                  comment '更新时间',
  primary key (case_id),
  unique key uk_credit_collection_case_loan (loan_contract_id),
  key idx_credit_collection_case_owner (status, owner_id, next_follow_time)
) engine=innodb comment='信贷催收领取案件';

create table if not exists credit_admin_access_log (
  access_id         bigint(20)      not null                  comment '访问审计ID',
  actor_id          varchar(128)    not null                  comment '访问者账号',
  action_type       varchar(64)     not null                  comment '动作(RAW_PAYLOAD/SENSITIVE_CUSTOMER/ATTACHMENT/RISK_EVIDENCE/OVERRIDE_DENIED)',
  resource_type     varchar(64)     not null                  comment '资源类型',
  resource_id       varchar(128)    not null                  comment '资源ID/业务号',
  allowed_flag      char(1)         not null                  comment '是否允许(Y/N)',
  reason            varchar(500)                              comment '原因/结论',
  request_id        varchar(128)                              comment '关联请求号',
  create_time       datetime                                  comment '访问时间',
  primary key (access_id),
  key idx_credit_admin_access_resource (resource_type, resource_id, create_time),
  key idx_credit_admin_access_actor (actor_id, create_time)
) engine=innodb comment='信贷管理敏感访问审计';

-- 管理列表 / 业务编号查询索引（以下仅补充基准/历史迁移尚未覆盖的索引；已存在同名索引会导致 MySQL 报错，请发布前查 information_schema）
-- idx_credit_apply_no / idx_credit_apply_customer_time / idx_credit_apply_risk_decision /
-- idx_credit_apply_mall_order / idx_repay_apply_partner_req 已由 ry-credit.sql、risk-integration、installment 脚本创建。
create index idx_credit_customer_master_apply on credit_customer (customer_id, apply_id);
create index idx_credit_customer_no on credit_customer (customer_no);
create index idx_loan_apply_no on loan_apply (apply_no);
create index idx_loan_apply_credit_contract on loan_apply (credit_contract_id, create_time);
create index idx_loan_apply_loan_request on loan_apply (loan_request_id);
create index idx_loan_contract_bill_no on loan_contract (bill_no);
create index idx_loan_contract_credit_contract on loan_contract (credit_contract_id);
create index idx_loan_contract_loan_apply on loan_contract (loan_apply_id);
create index idx_repay_apply_no on repay_apply (apply_no);
create index idx_repay_apply_loan_contract on repay_apply (loan_contract_id, create_time);
create index idx_repay_schedule_loan_period on repay_schedule (loan_contract_id, period);
create index idx_repay_schedule_due_status on repay_schedule (biz_status, due_date);
create index idx_collection_record_loan_time on collection_record (loan_contract_id, create_time);
create index idx_biz_status_log_biz_time on biz_status_log (biz_type, biz_no, occurred_time);
create index idx_flow_node_log_biz_time on flow_node_log (biz_type, biz_no, start_time);
