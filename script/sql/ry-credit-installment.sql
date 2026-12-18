-- ============================================================
-- 信贷分期联动增量脚本(MySQL)
-- 范围: OpenSpec mall-installment-linkage；授信申请增加分期字段
-- 目标库: ry-credit (业务表)
-- ============================================================

alter table credit_apply
  add column down_payment decimal(18,2) default 0.00 comment '首付金额(分期场景)' after purpose,
  add column goods_id bigint(20) default null comment '关联商品ID(分期场景)' after down_payment,
  add column goods_name varchar(255) default '' comment '关联商品名称快照(分期场景)' after goods_id,
  add column mall_order_no varchar(32) default '' comment '商城订单编号(分期场景)' after goods_name,
  add key idx_credit_apply_mall_order (mall_order_no);
