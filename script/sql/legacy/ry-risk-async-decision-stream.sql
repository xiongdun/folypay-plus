-- async-risk-decision-via-redis-stream: risk 异步决策恢复与 Outbox 投递增量索引(MySQL)
-- 仅补充查询索引，不修改既有数据与表结构。

ALTER TABLE risk_decision
    ADD INDEX idx_risk_decision_recovery (archive_status, final_flag, process_status, request_time);

ALTER TABLE risk_outbox_event
    ADD INDEX idx_risk_outbox_claim (publish_status, available_time, next_retry_time);
