-- async-risk-decision-via-redis-stream: credit 异步决策事件回写与定时对账增量索引(MySQL)
-- 仅补充查询索引，不修改既有数据与表结构。

ALTER TABLE credit_outbox_event
    ADD INDEX idx_credit_outbox_pending (event_type, publish_status, next_retry_time);

ALTER TABLE credit_apply
    ADD INDEX idx_credit_apply_reconcile (biz_status, process_status, create_time);

ALTER TABLE credit_apply_version
    ADD INDEX idx_credit_apply_version_apply_status (apply_id, status, risk_request_id);

ALTER TABLE loan_apply
    ADD INDEX idx_loan_apply_reconcile (biz_status, process_status, create_time);

ALTER TABLE credit_risk_action
    ADD INDEX idx_credit_risk_action_reconcile (action_type, action_status, create_time);

ALTER TABLE credit_installment_supplement
    ADD INDEX idx_credit_supplement_reassess_request (reassessment_request_id);
ALTER TABLE credit_installment_supplement
    ADD INDEX idx_credit_supplement_reconcile (status, create_time);
