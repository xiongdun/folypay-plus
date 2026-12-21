-- migrate-real-payment-channels 1.2: 仅用于未发生真实资金交易的回滚，PostgreSQL
-- 已发生真实资金、通知或对账事实的环境不得删除审计与在途查单数据。
DROP INDEX IF EXISTS idx_mall_order_down_payment;
ALTER TABLE mall_order DROP COLUMN IF EXISTS down_payment_receipt_amount;
ALTER TABLE mall_order DROP COLUMN IF EXISTS down_payment_paid_time;
ALTER TABLE mall_order DROP COLUMN IF EXISTS down_payment_channel;
ALTER TABLE mall_order DROP COLUMN IF EXISTS down_payment_payment_no;
ALTER TABLE mall_order DROP COLUMN IF EXISTS down_payment_status;
ALTER TABLE repay_apply DROP COLUMN IF EXISTS period_no;
DROP TABLE IF EXISTS credit_payment_recon_action;
DROP TABLE IF EXISTS credit_payment_recon_diff;
DROP TABLE IF EXISTS credit_payment_recon_batch;
DROP TABLE IF EXISTS credit_payment_event;
DROP TABLE IF EXISTS credit_payment_attempt;
DROP TABLE IF EXISTS credit_payment_order;
