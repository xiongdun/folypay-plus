-- migrate-customer-installment-h5: 客户风险补件提交，PostgreSQL独立回滚
-- 已受理生产申请不得通过删除补件证据回滚。
DROP TABLE IF EXISTS credit_installment_supplement;
