-- ============================================================
-- 商城分期交付与放款恢复增量脚本(MySQL)
-- 范围: OpenSpec mall-installment-linkage；交付事实、请求幂等和状态恢复
-- 目标库: ry-mall (业务表)
-- ============================================================

alter table mall_order
  add column loan_request_id varchar(64) default null comment '用信请求编号(交付重试保持不变)' after bill_no,
  add column deliver_time datetime default null comment '门店交付确认时间' after finish_time,
  add column repay_start_time datetime default null comment '最终放款成功/还款开始时间' after deliver_time,
  add column loan_result_message varchar(500) default '' comment '最近用信结果或失败原因' after repay_start_time,
  add key idx_mall_order_loan_request (loan_request_id),
  add key idx_mall_order_status (status);
