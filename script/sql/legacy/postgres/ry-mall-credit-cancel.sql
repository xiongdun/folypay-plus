-- ============================================================
-- 商城分期取消信贷关闭增量脚本(PostgreSQL)
-- 范围: OpenSpec mall-installment-linkage；取消请求幂等与补偿
-- 目标库: polypay_plus_mall (业务表)
-- ============================================================

alter table mall_order
  add column credit_cancel_request_id varchar(64) default '',
  add column credit_cancel_status varchar(16) default '';

comment on column mall_order.credit_cancel_request_id is '信贷取消请求编号(取消重试保持不变)';
comment on column mall_order.credit_cancel_status is '信贷取消处理状态(PENDING/SUCCESS/REJECTED)';

create index idx_mall_order_credit_cancel on mall_order (status, credit_cancel_status);
