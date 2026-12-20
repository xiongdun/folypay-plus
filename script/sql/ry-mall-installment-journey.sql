-- ============================================================
-- 商城客户分期旅程增量脚本(MySQL)
-- 范围: migrate-customer-installment-h5 1.2/1.3/2.2/2.3
-- 目标库: ry-mall；独立执行,不修改credit库
-- 敏感JSON由mall的MyBatis AES字段加密处理器写入,禁止关闭加密后写入新数据
-- ============================================================

create table mall_installment_draft (
  draft_id          bigint(20)      not null                   comment '草稿ID',
  order_id          bigint(20)      not null                   comment '商城订单ID',
  user_id           bigint(20)      not null                   comment '下单客户账号ID',
  section           varchar(32)     not null                   comment '草稿分步(PERSONAL/ADDRESS/EMPLOYMENT/CONTACTS/BANK/DOCUMENTS/CONSENTS)',
  content           longtext        not null                   comment '分步JSON密文,空内容不得覆盖非空内容',
  version           int(11)         not null default 0         comment '乐观锁版本,首次保存为1',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  del_flag          char(1)         not null default '0'       comment '删除标志(0存在 1删除)',
  primary key (draft_id),
  unique key uk_mall_installment_draft (order_id, user_id, section),
  key idx_mall_installment_draft_user (user_id, order_id, update_time),
  constraint ck_mall_installment_draft_version check (version >= 0)
) engine=innodb comment = '商城客户分期分步草稿表';

create table mall_installment_submission (
  submission_id     bigint(20)      not null                   comment '提交记录ID',
  order_id          bigint(20)      not null                   comment '商城订单ID',
  order_no          varchar(32)     not null                   comment '商城订单编号',
  user_id           bigint(20)      not null                   comment '下单客户账号ID',
  request_id        varchar(64)     not null                   comment '客户端请求流水号,与订单号组成幂等键',
  credit_apply_no   varchar(64)     not null                   comment '原授信申请编号,禁止创建第二份申请',
  request_payload   longtext        not null                   comment '原始进件报文密文,用于原报文关联和超时恢复',
  payload_hash      char(64)        not null                   comment '原始进件报文SHA-256,用于拒绝同键不同报文',
  status            varchar(16)     not null                   comment '提交状态(PENDING/ACCEPTED/PROCESSING/REJECTED/UNKNOWN)',
  result_payload    text                                       comment 'credit受理回执摘要,不含敏感原始报文',
  result_message    varchar(500)                               comment '脱敏结果或错误摘要',
  accepted_time     datetime                                   comment '首次正式受理时间',
  version           int(11)         not null default 0         comment '乐观锁版本',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                   comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                   comment '更新时间',
  primary key (submission_id),
  unique key uk_mall_installment_submit_req (order_no, request_id),
  key idx_mall_installment_submit_owner (order_id, user_id, status, submission_id),
  key idx_mall_installment_submit_apply (credit_apply_no, status),
  constraint ck_mall_installment_submit_version check (version >= 0)
) engine=innodb comment = '商城客户正式资料提交幂等记录表';
