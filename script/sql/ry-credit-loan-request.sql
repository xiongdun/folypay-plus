-- ============================================================
-- 信贷分期用信恢复增量脚本(MySQL)
-- 范围: OpenSpec mall-installment-linkage；用信请求幂等与查单恢复
-- 目标库: ry-credit (业务表)
-- ============================================================

alter table loan_apply
  add column loan_request_id varchar(64) default null comment '用信请求编号(商城交付重试保持不变)' after partner_req_no,
  add unique key uk_loan_apply_request_id (loan_request_id);
