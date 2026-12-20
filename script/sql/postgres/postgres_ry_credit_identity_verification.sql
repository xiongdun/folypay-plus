-- migrate-customer-installment-h5: 申请级身份验证与客户旅程命令，PostgreSQL独立增量脚本
ALTER TABLE credit_customer ADD COLUMN kyc_completed_time TIMESTAMP(6) NULL;
COMMENT ON COLUMN credit_customer.kyc_completed_time IS '当前申请全部必需身份验证通过的完成时间';

CREATE TABLE credit_identity_verification (
    verification_id BIGINT NOT NULL,
    verification_request_id VARCHAR(128) NOT NULL,
    apply_id BIGINT NOT NULL,
    credit_apply_no VARCHAR(64) NOT NULL,
    mall_order_no VARCHAR(64) NOT NULL,
    customer_id BIGINT NOT NULL,
    verification_type VARCHAR(32) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    provider VARCHAR(32) NOT NULL,
    provider_request_id VARCHAR(128),
    status VARCHAR(32) NOT NULL,
    required_flag BOOLEAN NOT NULL,
    valid_flag CHAR(1) NOT NULL DEFAULT 'Y',
    active_key VARCHAR(96),
    invalidated_by VARCHAR(128),
    invalidated_time TIMESTAMP(6),
    document_hash CHAR(64) NOT NULL,
    evidence_resource_ref VARCHAR(512) NOT NULL,
    evidence_sha256 CHAR(64) NOT NULL,
    raw_response_ref VARCHAR(512),
    raw_response_sha256 CHAR(64),
    capture_resource_ref VARCHAR(512),
    capture_sha256 CHAR(64),
    score NUMERIC(10,6),
    threshold NUMERIC(10,6),
    threshold_version VARCHAR(64),
    provider_version VARCHAR(64),
    ocr_fields_json TEXT,
    manual_review_status VARCHAR(32),
    manual_reviewer VARCHAR(64),
    manual_review_time TIMESTAMP(6),
    manual_review_reason VARCHAR(512),
    evidence_retain_until TIMESTAMP(6) NOT NULL,
    failure_code VARCHAR(64),
    expire_time TIMESTAMP(6),
    completed_time TIMESTAMP(6),
    version INTEGER NOT NULL DEFAULT 0,
    create_dept BIGINT,
    create_by BIGINT,
    create_time TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT,
    update_time TIMESTAMP(6),
    CONSTRAINT pk_credit_identity_verification PRIMARY KEY (verification_id),
    CONSTRAINT uk_credit_identity_request UNIQUE (verification_request_id),
    CONSTRAINT uk_credit_identity_active UNIQUE (active_key)
);
COMMENT ON TABLE credit_identity_verification IS '申请级身份验证请求及当前投影';
COMMENT ON COLUMN credit_identity_verification.status IS 'PROCESSING/PENDING_REVIEW/PASS/REJECT/TECHNICAL_FAILURE/EXPIRED';
COMMENT ON COLUMN credit_identity_verification.active_key IS '有效唯一键applyId:type，作废后NULL，历史不覆盖';
COMMENT ON COLUMN credit_identity_verification.evidence_resource_ref IS '加密影像common-oss受控引用，禁止URL和正文';
COMMENT ON COLUMN credit_identity_verification.raw_response_ref IS '加密原始响应common-oss引用，禁止报文正文';
COMMENT ON COLUMN credit_identity_verification.capture_resource_ref IS 'Kynect/ChromaLive最佳帧加密受控引用，禁止URL和正文';
COMMENT ON COLUMN credit_identity_verification.ocr_fields_json IS '加密的OCR字段、字段值及逐字段置信度JSON';
COMMENT ON COLUMN credit_identity_verification.version IS '乐观锁版本';
CREATE INDEX idx_credit_identity_apply ON credit_identity_verification (apply_id, verification_type, valid_flag);
CREATE INDEX idx_credit_identity_order ON credit_identity_verification (mall_order_no, customer_id);
CREATE INDEX idx_credit_identity_provider ON credit_identity_verification (provider, provider_request_id);
CREATE INDEX idx_credit_identity_retention ON credit_identity_verification (evidence_retain_until);

CREATE TABLE credit_identity_verification_result (
    result_id BIGINT NOT NULL,
    verification_request_id VARCHAR(128) NOT NULL,
    apply_id BIGINT NOT NULL,
    observation_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    provider VARCHAR(32),
    provider_request_id VARCHAR(128),
    score NUMERIC(10,6),
    threshold NUMERIC(10,6),
    threshold_version VARCHAR(64),
    provider_version VARCHAR(64),
    ocr_fields_json TEXT,
    raw_response_ref VARCHAR(512),
    raw_response_sha256 CHAR(64),
    failure_code VARCHAR(64),
    operator_name VARCHAR(64),
    reason VARCHAR(512),
    create_dept BIGINT,
    create_by BIGINT,
    create_time TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT,
    update_time TIMESTAMP(6),
    CONSTRAINT pk_credit_identity_result PRIMARY KEY (result_id)
);
COMMENT ON TABLE credit_identity_verification_result IS '身份验证追加式历史结果，禁止更新或覆盖旧尝试';
COMMENT ON COLUMN credit_identity_verification_result.observation_type IS 'PROVIDER_START/PROVIDER_QUERY/MANUAL_REVIEW/INVALIDATED';
COMMENT ON COLUMN credit_identity_verification_result.ocr_fields_json IS '加密的本次OCR字段及置信度JSON';
COMMENT ON COLUMN credit_identity_verification_result.raw_response_ref IS '加密原始响应common-oss引用，不保存正文';
CREATE INDEX idx_credit_identity_result_request ON credit_identity_verification_result (verification_request_id, result_id);
CREATE INDEX idx_credit_identity_result_apply ON credit_identity_verification_result (apply_id, result_id);

CREATE TABLE credit_installment_command (
    command_id BIGINT NOT NULL,
    request_id VARCHAR(128) NOT NULL,
    command_type VARCHAR(32) NOT NULL,
    apply_id BIGINT NOT NULL,
    mall_order_no VARCHAR(64) NOT NULL,
    customer_id BIGINT NOT NULL,
    consent_type VARCHAR(64),
    plan_id VARCHAR(64),
    plan_version INTEGER,
    contract_id BIGINT,
    contract_version INTEGER,
    previous_contract_version INTEGER,
    revision_reason VARCHAR(512),
    evidence_resource_ref VARCHAR(512),
    evidence_sha256 CHAR(64),
    request_hash CHAR(64) NOT NULL,
    receipt_no VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    create_dept BIGINT,
    create_by BIGINT,
    create_time TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT,
    update_time TIMESTAMP(6),
    CONSTRAINT pk_credit_installment_command PRIMARY KEY (command_id),
    CONSTRAINT uk_credit_installment_request UNIQUE (request_id),
    CONSTRAINT uk_credit_installment_plan UNIQUE (apply_id, command_type, plan_id, plan_version, contract_version),
    CONSTRAINT uk_credit_installment_contract UNIQUE (command_type, contract_id, contract_version),
    CONSTRAINT uk_credit_installment_receipt UNIQUE (receipt_no)
);
COMMENT ON TABLE credit_installment_command IS '客户分期方案确认与合同签署幂等事实';
COMMENT ON COLUMN credit_installment_command.command_type IS 'PLAN_CONFIRM/CONTRACT_SIGN/CONTRACT_REVISION/CONSENT_REVOKE';
COMMENT ON COLUMN credit_installment_command.evidence_resource_ref IS '签约凭证common-oss受控引用，禁止正文';
COMMENT ON COLUMN credit_installment_command.version IS '乐观锁版本';
CREATE INDEX idx_credit_installment_apply ON credit_installment_command (apply_id, command_type, command_id);
CREATE INDEX idx_credit_installment_order ON credit_installment_command (mall_order_no, customer_id);

CREATE TABLE credit_installment_intake (
    intake_id BIGINT NOT NULL,
    request_id VARCHAR(128) NOT NULL,
    apply_id BIGINT NOT NULL,
    mall_order_no VARCHAR(64) NOT NULL,
    customer_id BIGINT NOT NULL,
    request_hash CHAR(64) NOT NULL,
    payload_json TEXT NOT NULL,
    receive_time TIMESTAMP(6) NOT NULL,
    version INTEGER NOT NULL DEFAULT 0,
    create_dept BIGINT,
    create_by BIGINT,
    create_time TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT,
    update_time TIMESTAMP(6),
    CONSTRAINT pk_credit_installment_intake PRIMARY KEY (intake_id),
    CONSTRAINT uk_credit_installment_intake_request UNIQUE (request_id)
);
COMMENT ON TABLE credit_installment_intake IS '既有分期申请正式资料提交快照，不新建申请或风险请求';
COMMENT ON COLUMN credit_installment_intake.payload_json IS '加密的正式资料原始报文JSON';
COMMENT ON COLUMN credit_installment_intake.version IS '乐观锁版本';
CREATE INDEX idx_credit_installment_intake_apply ON credit_installment_intake (apply_id, receive_time);
CREATE INDEX idx_credit_installment_intake_order ON credit_installment_intake (mall_order_no, customer_id);

CREATE TABLE credit_identity_callback_event (
    event_pk BIGINT NOT NULL,
    provider VARCHAR(32) NOT NULL,
    event_kind VARCHAR(32) NOT NULL,
    event_key_hash CHAR(64) NOT NULL,
    event_type VARCHAR(64),
    verification_request_id VARCHAR(128),
    provider_request_id VARCHAR(128),
    apply_id BIGINT,
    mall_order_no VARCHAR(64),
    customer_id BIGINT,
    status VARCHAR(24) NOT NULL,
    payload_data TEXT,
    payload_hash CHAR(64) NOT NULL,
    received_time TIMESTAMP(6) NOT NULL,
    processed_time TIMESTAMP(6),
    error_code VARCHAR(64),
    version INTEGER NOT NULL DEFAULT 0,
    create_dept BIGINT,
    create_by BIGINT,
    create_time TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT,
    update_time TIMESTAMP(6),
    CONSTRAINT pk_credit_identity_callback_event PRIMARY KEY (event_pk),
    CONSTRAINT uk_credit_identity_callback_event UNIQUE (provider, event_key_hash)
);
COMMENT ON TABLE credit_identity_callback_event IS '身份验证回跳与通知去重、归属和处理状态；归属不明不推进业务';
COMMENT ON COLUMN credit_identity_callback_event.event_kind IS 'REDIRECT_CODE/PROVIDER_NOTIFICATION';
COMMENT ON COLUMN credit_identity_callback_event.event_key_hash IS '规范化事件键（一次性code或供应商事件号）的SHA-256，不保存原值';
COMMENT ON COLUMN credit_identity_callback_event.status IS 'RECEIVED/PROCESSING/PROCESSED/EXCEPTION';
COMMENT ON COLUMN credit_identity_callback_event.payload_data IS '原始回跳/通知密文，仅由credit加密字段处理器写入';
COMMENT ON COLUMN credit_identity_callback_event.payload_hash IS '原始回跳/通知SHA-256，用于完整性和重放核对';
COMMENT ON COLUMN credit_identity_callback_event.error_code IS '脱敏异常代码';
COMMENT ON COLUMN credit_identity_callback_event.version IS '乐观锁版本';
CREATE INDEX idx_credit_identity_callback_request ON credit_identity_callback_event (verification_request_id, received_time);
CREATE INDEX idx_credit_identity_callback_provider_request ON credit_identity_callback_event (provider, provider_request_id);
CREATE INDEX idx_credit_identity_callback_recovery ON credit_identity_callback_event (status, received_time);
