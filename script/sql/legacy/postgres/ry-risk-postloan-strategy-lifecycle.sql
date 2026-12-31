-- add-postloan-strategy-admin: 贷后策略追加式生命周期记录（PostgreSQL）
CREATE TABLE IF NOT EXISTS risk_postloan_strategy_lifecycle (
    lifecycle_id BIGINT PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    version_id BIGINT NOT NULL,
    related_version_id BIGINT,
    action VARCHAR(32) NOT NULL,
    actor VARCHAR(128) NOT NULL DEFAULT '',
    reason VARCHAR(500) NOT NULL DEFAULT '',
    before_status VARCHAR(32) NOT NULL DEFAULT '',
    after_status VARCHAR(32) NOT NULL DEFAULT '',
    request_id VARCHAR(64) NOT NULL,
    detail_json TEXT,
    occurred_time TIMESTAMP(3) NOT NULL,
    CONSTRAINT uk_postloan_lifecycle_request UNIQUE (request_id, version_id, action)
);
CREATE INDEX IF NOT EXISTS idx_postloan_lifecycle_version ON risk_postloan_strategy_lifecycle (version_id, occurred_time);
CREATE INDEX IF NOT EXISTS idx_postloan_lifecycle_strategy ON risk_postloan_strategy_lifecycle (strategy_id, occurred_time);
COMMENT ON TABLE risk_postloan_strategy_lifecycle IS '贷后策略追加式生命周期记录';
