-- ============================================================
-- 信贷分期授信取消增量脚本(MySQL)
-- 范围: OpenSpec mall-installment-linkage；授信申请取消幂等与审计事实
-- 目标库: ry-credit (业务表)
-- ============================================================

alter table credit_apply
  add column cancel_request_id varchar(64) default null comment '取消请求编号(商城订单取消重试保持不变)' after partner_req_no,
  add column cancel_time datetime(3) default null comment '授信取消时间' after cancel_request_id,
  add column cancel_reason varchar(500) default null comment '授信取消原因' after cancel_time;
