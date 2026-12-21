-- ============================================================
-- 信贷分期授信取消增量脚本(PostgreSQL)
-- 范围: OpenSpec mall-installment-linkage；授信申请取消幂等与审计事实
-- 目标库: ry-credit (业务表)
-- ============================================================

alter table credit_apply add column if not exists cancel_request_id varchar(64);
alter table credit_apply add column if not exists cancel_time timestamp(3);
alter table credit_apply add column if not exists cancel_reason varchar(500);
comment on column credit_apply.cancel_request_id is '取消请求编号(商城订单取消重试保持不变)';
comment on column credit_apply.cancel_time is '授信取消时间';
comment on column credit_apply.cancel_reason is '授信取消原因';
