-- ============================================================
-- 商城分期取消信贷关闭增量脚本(MySQL)
-- 范围: OpenSpec mall-installment-linkage；取消请求幂等与补偿
-- 目标库: ry-mall (业务表)
-- ============================================================

alter table mall_order
  add column credit_cancel_request_id varchar(64) default '' comment '信贷取消请求编号(取消重试保持不变)' after cancel_reason,
  add column credit_cancel_status varchar(16) default '' comment '信贷取消处理状态(PENDING/SUCCESS/REJECTED)' after credit_cancel_request_id,
  add key idx_mall_order_credit_cancel (status, credit_cancel_status);
