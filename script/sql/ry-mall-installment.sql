-- ============================================================
-- 商城分期联动增量脚本(MySQL)
-- 范围: OpenSpec mall-installment-linkage；商城订单增加分期字段
-- 目标库: ry-mall (业务表)
-- 字典「分期」见 ry-mall-installment-menu.sql (目标库 ry-cloud)
-- ============================================================

alter table mall_order
  add column down_payment decimal(18,2) default 0.00 comment '首付金额(分期,含增值税)' after pay_type,
  add column installment_amount decimal(18,2) default 0.00 comment '分期金额(商品价格减首付,含增值税)' after down_payment,
  add column installment_term int(11) default 0 comment '分期期数' after installment_amount,
  add column credit_apply_no varchar(64) default '' comment '授信申请编号' after installment_term,
  add column credit_contract_no varchar(64) default '' comment '授信合同编号' after credit_apply_no,
  add column bill_no varchar(64) default '' comment '借据编号' after credit_contract_no,
  add key idx_mall_order_credit_apply (credit_apply_no),
  add key idx_mall_order_bill_no (bill_no);
