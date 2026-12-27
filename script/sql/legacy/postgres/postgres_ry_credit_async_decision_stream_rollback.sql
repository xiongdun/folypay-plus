-- async-risk-decision-via-redis-stream: credit 异步决策事件回写与定时对账索引回滚(PostgreSQL)
DROP INDEX IF EXISTS idx_credit_outbox_pending;
DROP INDEX IF EXISTS idx_credit_apply_reconcile;
DROP INDEX IF EXISTS idx_credit_apply_version_apply_status;
DROP INDEX IF EXISTS idx_loan_apply_reconcile;
DROP INDEX IF EXISTS idx_credit_risk_action_reconcile;
DROP INDEX IF EXISTS idx_credit_supplement_reassess_request;
DROP INDEX IF EXISTS idx_credit_supplement_reconcile;
