-- migrate-store-workbench-foal 1.2/1.3 PostgreSQL 增量；仅目标 mall 库离线发布
alter table mall_order add column source varchar(16) default 'CUSTOMER';
alter table mall_order add column employee_id bigint;
alter table mall_order add column store_request_id varchar(64);
alter table mall_order add column vehicle_vin varchar(17);
create unique index uk_mall_order_store_request on mall_order (store_id, store_request_id);
create index idx_mall_order_store_employee on mall_order (store_id, employee_id, status);

create table store_employee (
  employee_id bigint primary key, username varchar(64) not null unique, password_hash varchar(100) not null,
  employee_name varchar(100) not null, status varchar(16) not null, channel varchar(16) not null default 'INTERNAL',
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
create table store_employee_store (
  mapping_id bigint primary key, employee_id bigint not null, store_id bigint not null,
  status varchar(16) not null, permissions varchar(500) not null default '',
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp,
  constraint uk_store_employee_store unique (employee_id, store_id)
);
create index idx_store_employee_store_store on store_employee_store (store_id, status);
create table store_order_request (
  request_pk bigint primary key, request_id varchar(64) not null, employee_id bigint not null,
  store_id bigint not null, order_id bigint not null unique, source varchar(16) not null, payload_hash char(64) not null,
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp,
  constraint uk_store_order_request unique (store_id, request_id)
);
create index idx_store_order_employee on store_order_request (employee_id, store_id);
create table store_upload_ticket (
  ticket_id bigint primary key, order_id bigint not null, store_id bigint not null,
  ticket_hash char(64) not null unique, generation integer not null, status varchar(16) not null,
  expire_at timestamp not null, redeemed_at timestamp,
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp,
  constraint uk_store_upload_ticket_generation unique (order_id, generation)
);
create index idx_store_upload_ticket_exchange on store_upload_ticket (status, expire_at);
create index idx_store_upload_ticket_order on store_upload_ticket (order_id, status);
create table store_upload_session (
  session_id bigint primary key, ticket_id bigint not null, order_id bigint not null,
  session_hash char(64) not null unique, status varchar(16) not null, expire_at timestamp not null, actions varchar(200) not null,
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
create index idx_store_upload_session_order on store_upload_session (order_id, status, expire_at);
create table store_evidence (
  evidence_id bigint primary key, order_id bigint not null, version integer not null,
  previous_version integer, status varchar(16) not null, vin varchar(17),
  emergency_contact_name varchar(100), emergency_contact_phone varchar(32),
  authorization_confirmed boolean not null default false, images_json text,
  confirmation_token_hash char(64), correction_reason varchar(500),
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp,
  constraint uk_store_evidence_version unique (order_id, version)
);
create index idx_store_evidence_order on store_evidence (order_id, status, version);
create table store_delivery_request (
  delivery_id bigint primary key, order_id bigint not null unique, store_id bigint not null, employee_id bigint not null,
  delivery_request_id varchar(64) not null unique, evidence_version integer not null,
  before_status varchar(32) not null, current_status varchar(32) not null,
  loan_request_id varchar(64) not null, recovery_reason varchar(100), version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
create index idx_store_delivery_recovery on store_delivery_request (current_status, delivery_id);
create index idx_store_delivery_store on store_delivery_request (store_id, employee_id);
create table store_outbox (
  outbox_id bigint primary key, event_id varchar(100) not null unique, order_id bigint not null,
  event_type varchar(32) not null, payload text, status varchar(16) not null,
  attempts integer not null default 0, next_retry_at timestamp,
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
create index idx_store_outbox_retry on store_outbox (status, next_retry_at);
create index idx_store_outbox_order on store_outbox (order_id);
create table store_operation_audit (
  audit_id bigint primary key, employee_id bigint, store_id bigint, order_id bigint,
  request_id varchar(64), action varchar(40) not null, evidence_version integer,
  before_status varchar(32), after_status varchar(32), recovery_reason varchar(100), detail varchar(500),
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp
);
create index idx_store_audit_order on store_operation_audit (order_id, create_time);
create index idx_store_audit_request on store_operation_audit (request_id);
create index idx_store_audit_employee on store_operation_audit (employee_id, store_id, create_time);
create table store_channel_mapping (
  mapping_id bigint primary key, channel varchar(16) not null, mapping_type varchar(24) not null,
  external_id varchar(100) not null, internal_id varchar(100) not null, sync_version varchar(100),
  last_success_time timestamp, payload_hash char(64), create_time timestamp, update_time timestamp,
  constraint uk_store_channel_mapping unique (channel, mapping_type, external_id)
);
create index idx_store_channel_mapping_internal on store_channel_mapping (mapping_type, internal_id);
create table store_channel_request (
  request_pk bigint primary key, channel varchar(16) not null, operation varchar(32) not null,
  request_id varchar(64) not null, order_no varchar(32), external_order_no varchar(100),
  status varchar(24) not null, attempts integer not null default 0, last_error varchar(500),
  next_retry_time timestamp, create_time timestamp, update_time timestamp,
  constraint uk_store_channel_request unique (channel, operation, request_id)
);
create index idx_store_channel_request_order on store_channel_request (order_no, status);
create index idx_store_channel_request_retry on store_channel_request (status, next_retry_time);
create table store_channel_event (
  event_pk bigint primary key, channel varchar(16) not null, event_id varchar(100) not null,
  nonce varchar(100), order_no varchar(32), event_type varchar(32) not null,
  event_time timestamp, process_status varchar(24) not null, payload text,
  receive_time timestamp not null, create_time timestamp, update_time timestamp,
  constraint uk_store_channel_event unique (channel, event_id), constraint uk_store_channel_nonce unique (channel, nonce)
);
create index idx_store_channel_event_order on store_channel_event (order_no, event_time);
create table store_channel_reconciliation (
  reconciliation_id bigint primary key, channel varchar(16) not null, business_date date not null,
  time_zone varchar(64) not null, difference_type varchar(40) not null, order_no varchar(32),
  external_fact text, internal_fact text, status varchar(24) not null, recovery_reason varchar(500),
  create_time timestamp, update_time timestamp,
  constraint uk_store_channel_recon unique (channel, business_date, difference_type, order_no)
);
create index idx_store_channel_recon_status on store_channel_reconciliation (business_date, status);
