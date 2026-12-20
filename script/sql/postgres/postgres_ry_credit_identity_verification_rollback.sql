-- migrate-customer-installment-h5: PostgreSQL独立回滚脚本
-- 仅用于明确回滚未投入使用的增量；已受理生产申请不得通过删除证据回滚。
DROP TABLE IF EXISTS credit_identity_callback_event;
DROP TABLE IF EXISTS credit_installment_intake;
DROP TABLE IF EXISTS credit_installment_command;
DROP TABLE IF EXISTS credit_identity_verification_result;
DROP TABLE IF EXISTS credit_identity_verification;
ALTER TABLE credit_customer DROP COLUMN kyc_completed_time;
