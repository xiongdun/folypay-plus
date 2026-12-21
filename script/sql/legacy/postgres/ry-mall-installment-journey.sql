-- ============================================================
-- 商城客户分期旅程增量脚本(PostgreSQL)
-- 范围: migrate-customer-installment-h5 1.2/1.3/2.2/2.3
-- 目标库: polypay_plus_mall；独立执行,不修改credit库
-- 敏感JSON由mall的MyBatis AES字段加密处理器写入
-- ============================================================

create table mall_installment_draft (
  draft_id          bigint          not null,
  order_id          bigint          not null,
  user_id           bigint          not null,
  section           varchar(32)     not null,
  content           text            not null,
  version           integer         not null default 0,
  create_dept       bigint,
  create_by         bigint,
  create_time       timestamp,
  update_by         bigint,
  update_time       timestamp,
  del_flag          char(1)         not null default '0',
  primary key (draft_id),
  constraint uk_mall_installment_draft unique (order_id, user_id, section),
  constraint ck_mall_installment_draft_version check (version >= 0)
);
comment on table mall_installment_draft is '商城客户分期分步草稿表';
comment on column mall_installment_draft.draft_id is '草稿ID';
comment on column mall_installment_draft.order_id is '商城订单ID';
comment on column mall_installment_draft.user_id is '下单客户账号ID';
comment on column mall_installment_draft.section is '草稿分步(PERSONAL/ADDRESS/EMPLOYMENT/CONTACTS/BANK/DOCUMENTS/CONSENTS)';
comment on column mall_installment_draft.content is '分步JSON密文,空内容不得覆盖非空内容';
comment on column mall_installment_draft.version is '乐观锁版本,首次保存为1';
comment on column mall_installment_draft.create_dept is '创建部门';
comment on column mall_installment_draft.create_by is '创建者';
comment on column mall_installment_draft.create_time is '创建时间';
comment on column mall_installment_draft.update_by is '更新者';
comment on column mall_installment_draft.update_time is '更新时间';
comment on column mall_installment_draft.del_flag is '删除标志(0存在 1删除)';
create index idx_mall_installment_draft_user on mall_installment_draft (user_id, order_id, update_time);

create table mall_installment_submission (
  submission_id     bigint          not null,
  order_id          bigint          not null,
  order_no          varchar(32)     not null,
  user_id           bigint          not null,
  request_id        varchar(64)     not null,
  credit_apply_no   varchar(64)     not null,
  request_payload   text            not null,
  payload_hash      char(64)        not null,
  status            varchar(16)     not null,
  result_payload    text,
  result_message    varchar(500),
  accepted_time     timestamp,
  version           integer         not null default 0,
  create_dept       bigint,
  create_by         bigint,
  create_time       timestamp,
  update_by         bigint,
  update_time       timestamp,
  primary key (submission_id),
  constraint uk_mall_installment_submit_req unique (order_no, request_id),
  constraint ck_mall_installment_submit_version check (version >= 0)
);
comment on table mall_installment_submission is '商城客户正式资料提交幂等记录表';
comment on column mall_installment_submission.submission_id is '提交记录ID';
comment on column mall_installment_submission.order_id is '商城订单ID';
comment on column mall_installment_submission.order_no is '商城订单编号';
comment on column mall_installment_submission.user_id is '下单客户账号ID';
comment on column mall_installment_submission.request_id is '客户端请求流水号,与订单号组成幂等键';
comment on column mall_installment_submission.credit_apply_no is '原授信申请编号,禁止创建第二份申请';
comment on column mall_installment_submission.request_payload is '原始进件报文密文,用于原报文关联和超时恢复';
comment on column mall_installment_submission.payload_hash is '原始进件报文SHA-256,用于拒绝同键不同报文';
comment on column mall_installment_submission.status is '提交状态(PENDING/ACCEPTED/PROCESSING/REJECTED/UNKNOWN)';
comment on column mall_installment_submission.result_payload is 'credit受理回执摘要,不含敏感原始报文';
comment on column mall_installment_submission.result_message is '脱敏结果或错误摘要';
comment on column mall_installment_submission.accepted_time is '首次正式受理时间';
comment on column mall_installment_submission.version is '乐观锁版本';
comment on column mall_installment_submission.create_dept is '创建部门';
comment on column mall_installment_submission.create_by is '创建者';
comment on column mall_installment_submission.create_time is '创建时间';
comment on column mall_installment_submission.update_by is '更新者';
comment on column mall_installment_submission.update_time is '更新时间';
create index idx_mall_installment_submit_owner on mall_installment_submission (order_id, user_id, status, submission_id);
create index idx_mall_installment_submit_apply on mall_installment_submission (credit_apply_no, status);
