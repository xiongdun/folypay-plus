-- async-risk-decision-via-redis-stream: risk 异步决策恢复与 Outbox 投递增量索引(PostgreSQL)
CREATE INDEX IF NOT EXISTS idx_risk_decision_recovery
    ON risk_decision (archive_status, final_flag, process_status, request_time);
CREATE INDEX IF NOT EXISTS idx_risk_outbox_claim
    ON risk_outbox_event (publish_status, available_time, next_retry_time);
