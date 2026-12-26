-- ============================================================
-- 还款支付人工核对解除阻塞增量脚本(MySQL)
-- 范围: OpenSpec add-repayment-payment-manual-review
-- 目标库: polypay_plus_credit (业务库)
-- 全新初始化已并入三方言重建脚本，本脚本仅用于既有 MySQL 环境。
-- ============================================================

ALTER TABLE credit_payment_order
  ADD COLUMN manual_review_status VARCHAR(24) NOT NULL DEFAULT 'NONE' COMMENT '人工核对状态(NONE/RESOLVED)' AFTER posting_error;
ALTER TABLE credit_payment_order
  ADD COLUMN manual_reviewed_by VARCHAR(64) DEFAULT NULL COMMENT '人工核对操作人' AFTER manual_review_status;
ALTER TABLE credit_payment_order
  ADD COLUMN manual_reviewed_time DATETIME(3) DEFAULT NULL COMMENT '人工核对时间' AFTER manual_reviewed_by;
ALTER TABLE credit_payment_order
  ADD COLUMN manual_review_reason VARCHAR(500) DEFAULT NULL COMMENT '人工核对原因摘要' AFTER manual_reviewed_time;
