-- async-risk-decision-via-redis-stream: credit 异步决策事件回写与定时对账索引回滚(MySQL)
ALTER TABLE credit_outbox_event DROP INDEX idx_credit_outbox_pending;
ALTER TABLE credit_apply DROP INDEX idx_credit_apply_reconcile;
ALTER TABLE credit_apply_version DROP INDEX idx_credit_apply_version_apply_status;
ALTER TABLE loan_apply DROP INDEX idx_loan_apply_reconcile;
ALTER TABLE credit_risk_action DROP INDEX idx_credit_risk_action_reconcile;
ALTER TABLE credit_installment_supplement DROP INDEX idx_credit_supplement_reassess_request;
ALTER TABLE credit_installment_supplement DROP INDEX idx_credit_supplement_reconcile;
