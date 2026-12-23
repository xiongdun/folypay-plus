-- migrate-real-payment-channels 1.2: 统一支付交易、通知与对账，PostgreSQL 增量脚本
CREATE TABLE IF NOT EXISTS credit_payment_order (
  payment_order_id bigint NOT NULL,
  payment_no varchar(64) NOT NULL,
  payment_type varchar(32) NOT NULL,
  business_request_no varchar(128) NOT NULL,
  business_no varchar(128) NOT NULL,
  business_id bigint,
  customer_id bigint,
  credit_contract_id bigint,
  loan_apply_id bigint,
  loan_contract_id bigint,
  repay_apply_id bigint,
  period_no integer,
  mall_order_no varchar(64),
  amount numeric(18,2) NOT NULL,
  currency varchar(8) NOT NULL,
  received_amount numeric(18,2),
  fee_amount numeric(18,2),
  tax_amount numeric(18,2),
  channel varchar(32) NOT NULL,
  provider varchar(32) NOT NULL,
  merchant_id varchar(64) NOT NULL,
  pay_url varchar(1000),
  payment_instruction varchar(2000),
  reference_no varchar(128),
  valid_until timestamp(3),
  status varchar(24) NOT NULL,
  channel_result varchar(24) NOT NULL DEFAULT 'NONE',
  final_flag char(1) NOT NULL DEFAULT 'N',
  channel_trade_no varchar(128),
  failure_code varchar(64),
  failure_message varchar(500),
  local_posting_status varchar(24) NOT NULL DEFAULT 'NONE',
  posting_error varchar(500),
  recovery_count integer NOT NULL DEFAULT 0,
  last_recovery_time timestamp(3),
  next_recovery_time timestamp(3),
  accepted_time timestamp(3),
  final_time timestamp(3),
  posted_time timestamp(3),
  retry_of_order_id bigint,
  version integer NOT NULL DEFAULT 0,
  remark varchar(500),
  del_flag char(1) DEFAULT '0',
  create_dept bigint,
  create_by bigint,
  create_time timestamp(3),
  update_by bigint,
  update_time timestamp(3),
  CONSTRAINT pk_credit_payment_order PRIMARY KEY (payment_order_id),
  CONSTRAINT uk_credit_payment_no UNIQUE (payment_no),
  CONSTRAINT uk_credit_payment_business_request UNIQUE (payment_type, business_request_no),
  CONSTRAINT uk_credit_payment_channel_trade UNIQUE (channel, merchant_id, channel_trade_no)
);
CREATE INDEX IF NOT EXISTS idx_credit_payment_recovery ON credit_payment_order (status, next_recovery_time);
CREATE INDEX IF NOT EXISTS idx_credit_payment_business ON credit_payment_order (payment_type, business_no);
CREATE INDEX IF NOT EXISTS idx_credit_payment_loan ON credit_payment_order (loan_contract_id, repay_apply_id);

CREATE TABLE IF NOT EXISTS credit_payment_attempt (
  attempt_id bigint NOT NULL,
  payment_order_id bigint NOT NULL,
  attempt_no integer NOT NULL,
  operation varchar(24) NOT NULL,
  request_no varchar(160) NOT NULL,
  request_digest char(64) NOT NULL,
  request_payload_ref varchar(500),
  response_payload_ref varchar(500),
  result_status varchar(32) NOT NULL,
  channel_status varchar(64),
  channel_trade_no varchar(128),
  error_code varchar(64),
  error_message varchar(500),
  http_status integer,
  duration_ms bigint,
  occurred_time timestamp(3) NOT NULL,
  remark varchar(500),
  del_flag char(1) DEFAULT '0',
  create_dept bigint,
  create_by bigint,
  create_time timestamp(3),
  update_by bigint,
  update_time timestamp(3),
  CONSTRAINT pk_credit_payment_attempt PRIMARY KEY (attempt_id),
  CONSTRAINT uk_credit_payment_attempt_no UNIQUE (payment_order_id, attempt_no),
  CONSTRAINT uk_credit_payment_attempt_request UNIQUE (request_no)
);
CREATE INDEX IF NOT EXISTS idx_credit_payment_attempt_order ON credit_payment_attempt (payment_order_id, occurred_time);

CREATE TABLE IF NOT EXISTS credit_payment_event (
  event_pk bigint NOT NULL,
  event_id varchar(128) NOT NULL,
  channel varchar(32) NOT NULL,
  provider varchar(32) NOT NULL,
  merchant_id varchar(64) NOT NULL,
  nonce varchar(128) NOT NULL,
  event_type varchar(64) NOT NULL,
  channel_trade_no varchar(128),
  merchant_order_no varchar(128),
  business_request_no varchar(128),
  bill_no varchar(64),
  payload_data text NOT NULL,
  payload_hash char(64) NOT NULL,
  signature_hash char(64) NOT NULL,
  verified_flag char(1) NOT NULL DEFAULT 'N',
  event_status varchar(32) NOT NULL,
  event_time timestamp(3) NOT NULL,
  received_time timestamp(3) NOT NULL,
  processed_time timestamp(3),
  status varchar(24) NOT NULL,
  ownership varchar(16) NOT NULL,
  payment_order_id bigint,
  error_code varchar(64),
  error_message varchar(500),
  retry_count integer NOT NULL DEFAULT 0,
  version integer NOT NULL DEFAULT 0,
  remark varchar(500),
  del_flag char(1) DEFAULT '0',
  create_dept bigint,
  create_by bigint,
  create_time timestamp(3),
  update_by bigint,
  update_time timestamp(3),
  CONSTRAINT pk_credit_payment_event PRIMARY KEY (event_pk),
  CONSTRAINT uk_credit_payment_event_id UNIQUE (channel, event_id),
  CONSTRAINT uk_credit_payment_event_nonce UNIQUE (channel, merchant_id, nonce)
);
CREATE INDEX IF NOT EXISTS idx_credit_payment_event_order ON credit_payment_event (payment_order_id, received_time);
CREATE INDEX IF NOT EXISTS idx_credit_payment_event_recovery ON credit_payment_event (status, received_time);

CREATE TABLE IF NOT EXISTS credit_payment_recon_batch (
  batch_id bigint NOT NULL,
  batch_no varchar(80) NOT NULL,
  channel varchar(32) NOT NULL,
  provider varchar(32) NOT NULL,
  merchant_id varchar(64) NOT NULL,
  business_date date NOT NULL,
  timezone varchar(64) NOT NULL,
  payment_type varchar(32) NOT NULL,
  status varchar(24) NOT NULL,
  channel_file_ref varchar(500),
  channel_version varchar(128),
  local_snapshot_hash char(64),
  channel_snapshot_hash char(64),
  local_count integer NOT NULL DEFAULT 0,
  channel_count integer NOT NULL DEFAULT 0,
  matched_count integer NOT NULL DEFAULT 0,
  diff_count integer NOT NULL DEFAULT 0,
  unresolved_count integer NOT NULL DEFAULT 0,
  started_time timestamp(3) NOT NULL,
  completed_time timestamp(3),
  version integer NOT NULL DEFAULT 0,
  error_message varchar(500),
  remark varchar(500),
  create_dept bigint,
  create_by bigint,
  create_time timestamp(3),
  update_by bigint,
  update_time timestamp(3),
  CONSTRAINT pk_credit_payment_recon_batch PRIMARY KEY (batch_id),
  CONSTRAINT uk_credit_payment_recon_batch_no UNIQUE (batch_no),
  CONSTRAINT uk_credit_payment_recon_scope UNIQUE (channel, merchant_id, business_date, timezone, payment_type)
);
CREATE INDEX IF NOT EXISTS idx_credit_payment_recon_batch ON credit_payment_recon_batch (status, business_date);

CREATE TABLE IF NOT EXISTS credit_payment_recon_diff (
  diff_id bigint NOT NULL,
  batch_id bigint NOT NULL,
  payment_order_id bigint,
  channel_trade_no varchar(128),
  channel_business_request_no varchar(128),
  diff_type varchar(32) NOT NULL,
  channel_status varchar(64),
  local_status varchar(32),
  local_amount numeric(18,2),
  channel_amount numeric(18,2),
  local_currency varchar(8),
  channel_currency varchar(8),
  local_merchant_id varchar(64),
  channel_merchant_id varchar(64),
  ownership varchar(16) NOT NULL DEFAULT 'UNKNOWN',
  evidence_json text,
  status varchar(24) NOT NULL,
  resolution varchar(1000),
  requested_by varchar(64),
  approved_by varchar(64),
  recovery_request_id varchar(128),
  requested_time timestamp(3),
  approved_time timestamp(3),
  resolved_time timestamp(3),
  version integer NOT NULL DEFAULT 0,
  remark varchar(500),
  create_dept bigint,
  create_by bigint,
  create_time timestamp(3),
  update_by bigint,
  update_time timestamp(3),
  CONSTRAINT pk_credit_payment_recon_diff PRIMARY KEY (diff_id)
);
CREATE INDEX IF NOT EXISTS idx_credit_payment_recon_diff_batch ON credit_payment_recon_diff (batch_id, status);
CREATE INDEX IF NOT EXISTS idx_credit_payment_recon_diff_order ON credit_payment_recon_diff (payment_order_id, channel_trade_no);
CREATE INDEX IF NOT EXISTS idx_credit_payment_recon_diff_recovery ON credit_payment_recon_diff (recovery_request_id);

CREATE TABLE IF NOT EXISTS credit_payment_recon_action (
  action_id bigint NOT NULL,
  diff_id bigint NOT NULL,
  action_type varchar(32) NOT NULL,
  operator_id varchar(64) NOT NULL,
  operator_role varchar(64) NOT NULL,
  request_id varchar(128) NOT NULL,
  detail varchar(1000),
  result varchar(32) NOT NULL,
  action_time timestamp(3) NOT NULL,
  create_dept bigint,
  create_by bigint,
  create_time timestamp(3),
  update_by bigint,
  update_time timestamp(3),
  CONSTRAINT pk_credit_payment_recon_action PRIMARY KEY (action_id),
  CONSTRAINT uk_credit_payment_recon_action_request UNIQUE (request_id)
);
CREATE INDEX IF NOT EXISTS idx_credit_payment_recon_action_diff ON credit_payment_recon_action (diff_id, action_time);

ALTER TABLE repay_apply ADD COLUMN IF NOT EXISTS period_no integer;
COMMENT ON COLUMN repay_apply.period_no IS '指定核销期次(空表示按顺序冲销)';

ALTER TABLE mall_order ADD COLUMN IF NOT EXISTS down_payment_status varchar(24) DEFAULT 'NOT_STARTED';
ALTER TABLE mall_order ADD COLUMN IF NOT EXISTS down_payment_payment_no varchar(64);
ALTER TABLE mall_order ADD COLUMN IF NOT EXISTS down_payment_channel varchar(32);
ALTER TABLE mall_order ADD COLUMN IF NOT EXISTS down_payment_paid_time timestamp(3);
ALTER TABLE mall_order ADD COLUMN IF NOT EXISTS down_payment_receipt_amount numeric(18,2);
CREATE INDEX IF NOT EXISTS idx_mall_order_down_payment ON mall_order (down_payment_status, down_payment_payment_no);

COMMENT ON TABLE credit_payment_order IS '首付、放款、还款统一支付交易';
COMMENT ON TABLE credit_payment_attempt IS '渠道创建、查单和指令技术尝试';
COMMENT ON TABLE credit_payment_event IS '验签后支付通知、幂等与乱序审计';
COMMENT ON TABLE credit_payment_recon_batch IS '按业务时区/商户/类型冻结口径的支付对账批次';
COMMENT ON TABLE credit_payment_recon_diff IS '支付对账差异与批准恢复状态';
COMMENT ON TABLE credit_payment_recon_action IS '支付对账人工处理不可变审计';
