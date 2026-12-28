-- async-risk-decision-via-redis-stream: credit 异步决策事件回写与定时对账增量索引(PostgreSQL)
CREATE INDEX IF NOT EXISTS idx_credit_outbox_pending
    ON credit_outbox_event (event_type, publish_status, next_retry_time);
CREATE INDEX IF NOT EXISTS idx_credit_apply_reconcile
    ON credit_apply (biz_status, process_status, create_time);
CREATE INDEX IF NOT EXISTS idx_credit_apply_version_apply_status
    ON credit_apply_version (apply_id, status, risk_request_id);
CREATE INDEX IF NOT EXISTS idx_loan_apply_reconcile
    ON loan_apply (biz_status, process_status, create_time);
CREATE INDEX IF NOT EXISTS idx_credit_risk_action_reconcile
    ON credit_risk_action (action_type, action_status, create_time);
CREATE INDEX IF NOT EXISTS idx_credit_supplement_reassess_request
    ON credit_installment_supplement (reassessment_request_id);
CREATE INDEX IF NOT EXISTS idx_credit_supplement_reconcile
    ON credit_installment_supplement (status, create_time);
