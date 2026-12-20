-- migrate-customer-installment-h5: 客户风险补件提交，PostgreSQL独立增量
CREATE TABLE credit_installment_supplement (
    supplement_id BIGINT NOT NULL,
    request_id VARCHAR(128) NOT NULL,
    apply_id BIGINT NOT NULL,
    mall_order_no VARCHAR(64) NOT NULL,
    customer_id BIGINT NOT NULL,
    risk_decision_id BIGINT NOT NULL,
    item_code VARCHAR(64) NOT NULL,
    content_json TEXT,
    evidence_refs_json TEXT,
    request_hash CHAR(64) NOT NULL,
    receipt_no VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    reassessment_decision_id BIGINT,
    reassessment_request_id VARCHAR(128),
    risk_result VARCHAR(32),
    review_status VARCHAR(64),
    result_message VARCHAR(512),
    submitted_time TIMESTAMP(6) NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    create_dept BIGINT,
    create_by BIGINT,
    create_time TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT,
    update_time TIMESTAMP(6),
    CONSTRAINT pk_credit_installment_supplement PRIMARY KEY (supplement_id),
    CONSTRAINT uk_credit_supplement_request UNIQUE (request_id),
    CONSTRAINT uk_credit_supplement_decision_item UNIQUE (risk_decision_id, item_code),
    CONSTRAINT uk_credit_supplement_receipt UNIQUE (receipt_no)
);
COMMENT ON TABLE credit_installment_supplement IS '客户补件事实及原风险决策重评关联，不新建客户或申请';
COMMENT ON COLUMN credit_installment_supplement.content_json IS '加密的结构化补件内容';
COMMENT ON COLUMN credit_installment_supplement.evidence_refs_json IS '加密的受控证据引用与SHA-256列表';
COMMENT ON COLUMN credit_installment_supplement.status IS 'PROCESSING/SUCCESS/UNKNOWN/REJECTED';
COMMENT ON COLUMN credit_installment_supplement.version IS '乐观锁版本';
CREATE INDEX idx_credit_supplement_apply ON credit_installment_supplement (apply_id, submitted_time);
CREATE INDEX idx_credit_supplement_reassessment ON credit_installment_supplement (reassessment_decision_id);
