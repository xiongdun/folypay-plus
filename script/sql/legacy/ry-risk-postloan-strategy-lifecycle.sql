-- add-postloan-strategy-admin: 贷后策略追加式生命周期记录（MySQL）
-- 目标库: polypay_plus_risk；只新增表，不修改历史版本或 definition_json。
CREATE TABLE IF NOT EXISTS risk_postloan_strategy_lifecycle (
    lifecycle_id BIGINT NOT NULL PRIMARY KEY,
    strategy_id BIGINT NOT NULL,
    version_id BIGINT NOT NULL,
    related_version_id BIGINT NULL,
    action VARCHAR(32) NOT NULL,
    actor VARCHAR(128) NOT NULL DEFAULT '',
    reason VARCHAR(500) NOT NULL DEFAULT '',
    before_status VARCHAR(32) NOT NULL DEFAULT '',
    after_status VARCHAR(32) NOT NULL DEFAULT '',
    request_id VARCHAR(64) NOT NULL,
    detail_json TEXT NULL,
    occurred_time DATETIME(3) NOT NULL,
    KEY idx_postloan_lifecycle_version (version_id, occurred_time),
    KEY idx_postloan_lifecycle_strategy (strategy_id, occurred_time),
    UNIQUE KEY uk_postloan_lifecycle_request (request_id, version_id, action)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='贷后策略追加式生命周期记录';
