-- async-risk-decision-via-redis-stream: risk 异步决策恢复与 Outbox 投递索引回滚(MySQL)
ALTER TABLE risk_decision DROP INDEX idx_risk_decision_recovery;
ALTER TABLE risk_outbox_event DROP INDEX idx_risk_outbox_claim;
