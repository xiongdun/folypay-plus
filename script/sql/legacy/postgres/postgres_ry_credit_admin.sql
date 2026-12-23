-- ----------------------------
-- 信贷管理运营：命令幂等回执、双人复核、催收领取案件与敏感访问审计（PostgreSQL）
-- 目标库: 信贷业务库（ry-credit），在 ry-credit.sql 及后续迁移之后执行
-- 只新增管理支撑表，不重写既有信贷业务表或历史审计数据
-- ----------------------------

create table if not exists credit_admin_command (
  command_id        bigint        not null,
  request_id        varchar(128)  not null,
  command_type      varchar(64)   not null,
  business_id       bigint,
  actor_id          varchar(128)  not null,
  request_hash      varchar(64)   not null,
  status            varchar(24)   not null,
  result_json       text,
  error_message     varchar(512),
  create_time       timestamp,
  update_time       timestamp,
  primary key (command_id)
);
create unique index if not exists uk_credit_admin_command_request on credit_admin_command (request_id);
create index if not exists idx_credit_admin_command_business on credit_admin_command (command_type, business_id);
comment on table credit_admin_command is '信贷管理命令幂等回执';

create table if not exists credit_admin_review (
  review_id         bigint        not null,
  request_id        varchar(128)  not null,
  command_type      varchar(64)   not null,
  business_id       bigint        not null,
  payload_json      text          not null,
  expected_version  varchar(128),
  reason            varchar(500)  not null,
  requested_by      varchar(128)  not null,
  requested_time    timestamp     not null,
  status            varchar(24)   not null,
  reviewed_by       varchar(128),
  reviewed_time     timestamp,
  review_note       varchar(500),
  result_json       text,
  result_message    varchar(512),
  primary key (review_id)
);
create unique index if not exists uk_credit_admin_review_request on credit_admin_review (request_id);
create index if not exists idx_credit_admin_review_business on credit_admin_review (command_type, business_id);
create index if not exists idx_credit_admin_review_pending on credit_admin_review (status, requested_time);
comment on table credit_admin_review is '信贷高风险命令双人复核';

create table if not exists credit_admin_collection_case (
  case_id           bigint        not null,
  loan_contract_id  bigint        not null,
  status            varchar(24)   not null,
  owner_id          varchar(128),
  owner_name        varchar(128),
  assigned_time     timestamp,
  next_follow_time  timestamp,
  version           int           not null default 0,
  create_time       timestamp,
  update_time       timestamp,
  primary key (case_id)
);
create unique index if not exists uk_credit_collection_case_loan on credit_admin_collection_case (loan_contract_id);
create index if not exists idx_credit_collection_case_owner on credit_admin_collection_case (status, owner_id, next_follow_time);
comment on table credit_admin_collection_case is '信贷催收领取案件';

create table if not exists credit_admin_access_log (
  access_id         bigint        not null,
  actor_id          varchar(128)  not null,
  action_type       varchar(64)   not null,
  resource_type     varchar(64)   not null,
  resource_id       varchar(128)  not null,
  allowed_flag      char(1)       not null,
  reason            varchar(500),
  request_id        varchar(128),
  create_time       timestamp,
  primary key (access_id)
);
create index if not exists idx_credit_admin_access_resource on credit_admin_access_log (resource_type, resource_id, create_time);
create index if not exists idx_credit_admin_access_actor on credit_admin_access_log (actor_id, create_time);
comment on table credit_admin_access_log is '信贷管理敏感访问审计';

create index if not exists idx_credit_apply_no on credit_apply (apply_no);
create index if not exists idx_credit_apply_customer_time on credit_apply (customer_id, create_time);
create index if not exists idx_credit_apply_risk_decision on credit_apply (risk_decision_id);
create index if not exists idx_credit_apply_mall_order on credit_apply (mall_order_no);
create index if not exists idx_credit_customer_master_apply on credit_customer (customer_id, apply_id);
create index if not exists idx_credit_customer_no on credit_customer (customer_no);
create index if not exists idx_loan_apply_no on loan_apply (apply_no);
create index if not exists idx_loan_apply_credit_contract on loan_apply (credit_contract_id, create_time);
create index if not exists idx_loan_apply_loan_request on loan_apply (loan_request_id);
create index if not exists idx_loan_contract_bill_no on loan_contract (bill_no);
create index if not exists idx_loan_contract_credit_contract on loan_contract (credit_contract_id);
create index if not exists idx_loan_contract_loan_apply on loan_contract (loan_apply_id);
create index if not exists idx_repay_apply_no on repay_apply (apply_no);
create index if not exists idx_repay_apply_loan_contract on repay_apply (loan_contract_id, create_time);
create index if not exists idx_repay_apply_partner_req on repay_apply (partner_req_no);
create index if not exists idx_repay_schedule_loan_period on repay_schedule (loan_contract_id, period);
create index if not exists idx_repay_schedule_due_status on repay_schedule (biz_status, due_date);
create index if not exists idx_collection_record_loan_time on collection_record (loan_contract_id, create_time);
create index if not exists idx_biz_status_log_biz_time on biz_status_log (biz_type, biz_no, occurred_time);
create index if not exists idx_flow_node_log_biz_time on flow_node_log (biz_type, biz_no, start_time);
