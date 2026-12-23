-- mall-online-offline-purchase: 信贷版本化草稿、核准方案、客户签署生效（PostgreSQL 增量）
ALTER TABLE credit_apply
    ADD COLUMN mall_user_id BIGINT,
    ADD COLUMN versioned_business_key VARCHAR(64);
CREATE UNIQUE INDEX uk_credit_apply_version_key ON credit_apply (versioned_business_key);
COMMENT ON COLUMN credit_apply.mall_user_id IS '商城登录客户账户ID(仅新版本化流程写入)';
COMMENT ON COLUMN credit_apply.versioned_business_key IS '版本化申请的商城订单稳定键(仅新流程写入)';

CREATE TABLE credit_apply_version (
    version_id BIGINT PRIMARY KEY,
    apply_id BIGINT NOT NULL,
    version_no INTEGER NOT NULL,
    status VARCHAR(32) NOT NULL,
    request_id VARCHAR(128) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    payload_data TEXT NOT NULL,
    payload_hash CHAR(64) NOT NULL,
    frozen_request_id VARCHAR(128),
    frozen_request_hash CHAR(64),
    frozen_at TIMESTAMP,
    risk_request_id VARCHAR(128),
    risk_decision_id BIGINT,
    risk_process_status VARCHAR(32),
    risk_result VARCHAR(32),
    risk_final_flag CHAR(1) NOT NULL DEFAULT 'N',
    risk_reason_summary VARCHAR(1000),
    risk_suggest_amount NUMERIC(18,2),
    risk_suggest_term INTEGER,
    risk_suggest_rate NUMERIC(10,6),
    create_dept BIGINT,
    create_by BIGINT,
    create_time TIMESTAMP,
    update_by BIGINT,
    update_time TIMESTAMP
);
CREATE UNIQUE INDEX uk_credit_apply_version_request ON credit_apply_version (request_id);
CREATE UNIQUE INDEX uk_credit_apply_version_no ON credit_apply_version (apply_id, version_no);
CREATE UNIQUE INDEX uk_credit_apply_version_frozen ON credit_apply_version (frozen_request_id);
CREATE UNIQUE INDEX uk_credit_apply_version_risk ON credit_apply_version (risk_request_id);
CREATE INDEX idx_credit_apply_version_apply ON credit_apply_version (apply_id, version_no);
COMMENT ON TABLE credit_apply_version IS '授信申请可编辑草稿、冻结正式版本及版本专属决定';

CREATE TABLE credit_approved_offer (
    offer_id BIGINT PRIMARY KEY,
    offer_no VARCHAR(64) NOT NULL,
    apply_id BIGINT NOT NULL,
    version_id BIGINT NOT NULL,
    version_no INTEGER NOT NULL,
    offer_version INTEGER NOT NULL,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    mall_order_no VARCHAR(64) NOT NULL,
    approved_amount NUMERIC(18,2) NOT NULL,
    term INTEGER NOT NULL,
    interest_rate NUMERIC(10,6) NOT NULL,
    fee_amount NUMERIC(18,2) NOT NULL DEFAULT 0,
    tax_amount NUMERIC(18,2) NOT NULL DEFAULT 0,
    total_amount NUMERIC(18,2) NOT NULL,
    currency VARCHAR(8) NOT NULL,
    repayment_preview_json TEXT,
    status VARCHAR(24) NOT NULL,
    valid_until TIMESTAMP NOT NULL,
    accepted_request_id VARCHAR(128),
    accepted_at TIMESTAMP,
    signed_request_id VARCHAR(128),
    signed_at TIMESTAMP,
    contract_id BIGINT NOT NULL,
    contract_version INTEGER NOT NULL,
    replaced_at TIMESTAMP,
    create_dept BIGINT,
    create_by BIGINT,
    create_time TIMESTAMP,
    update_by BIGINT,
    update_time TIMESTAMP
);
CREATE UNIQUE INDEX uk_credit_approved_offer_no ON credit_approved_offer (offer_no);
CREATE UNIQUE INDEX uk_credit_approved_offer_version ON credit_approved_offer (apply_id, offer_version);
CREATE INDEX idx_credit_approved_offer_status ON credit_approved_offer (apply_id, status, valid_until);
CREATE INDEX idx_credit_approved_offer_contract ON credit_approved_offer (contract_id);
COMMENT ON TABLE credit_approved_offer IS '版本化核准方案、客户确认、签署及合同额度激活依据';
