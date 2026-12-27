-- async-risk-decision-via-redis-stream: risk 异步决策恢复与 Outbox 投递索引回滚(PostgreSQL)
DROP INDEX IF EXISTS idx_risk_decision_recovery;
DROP INDEX IF EXISTS idx_risk_outbox_claim;
