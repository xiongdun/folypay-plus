-- ============================================================
-- 回滚还款支付人工核对解除阻塞字段(MySQL)
-- 执行前须确认人工核对审计信息不再需要保留。
-- ============================================================

ALTER TABLE credit_payment_order DROP COLUMN manual_review_reason;
ALTER TABLE credit_payment_order DROP COLUMN manual_reviewed_time;
ALTER TABLE credit_payment_order DROP COLUMN manual_reviewed_by;
ALTER TABLE credit_payment_order DROP COLUMN manual_review_status;
