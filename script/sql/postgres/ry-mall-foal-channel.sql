-- FOAL 渠道独立增量（PostgreSQL）。配置回滚只关闭新单，不删除在途证据。

create table if not exists mall_foal_external_mapping (
  mapping_id bigint not null primary key,
  mapping_type varchar(32) not null,
  external_id varchar(128) not null,
  internal_id varchar(128) null,
  owner_system varchar(16) not null,
  payload_data text null,
  payload_hash char(64) null,
  external_updated_time varchar(64) null,
  sync_version varchar(64) null,
  last_event_time timestamp(3) null,
  create_dept bigint null,
  create_by bigint null,
  create_time timestamp(3) not null default current_timestamp,
  update_by bigint null,
  update_time timestamp(3) not null default current_timestamp,
  constraint uk_mall_foal_mapping_external unique (mapping_type, external_id),
  constraint uk_mall_foal_mapping_internal unique (mapping_type, internal_id)
);
create index if not exists idx_mall_foal_mapping_owner on mall_foal_external_mapping(owner_system, internal_id);
create index if not exists idx_mall_foal_mapping_sync on mall_foal_external_mapping(mapping_type, sync_version);

create table if not exists mall_foal_sync_checkpoint (
  checkpoint_id bigint not null primary key,
  sync_type varchar(32) not null,
  sync_version varchar(64) not null,
  consistent_version varchar(64) null,
  next_page integer not null default 1,
  status varchar(24) not null,
  window_start timestamp(3) null,
  window_end timestamp(3) null,
  checkpoint_time timestamp(3) null,
  last_success_time timestamp(3) null,
  item_count bigint not null default 0,
  last_error varchar(128) null,
  create_dept bigint null,
  create_by bigint null,
  create_time timestamp(3) not null default current_timestamp,
  update_by bigint null,
  update_time timestamp(3) not null default current_timestamp,
  constraint uk_mall_foal_checkpoint_type unique (sync_type)
);
create index if not exists idx_mall_foal_checkpoint_status on mall_foal_sync_checkpoint(status, checkpoint_time);

create table if not exists mall_foal_channel_request (
  request_pk bigint not null primary key,
  request_id varchar(128) not null,
  operation varchar(32) not null,
  internal_order_no varchar(64) not null,
  external_order_no varchar(128) null,
  customer_no varchar(128) null,
  store_no varchar(128) null,
  request_payload text null,
  payload_hash char(64) not null,
  status varchar(24) not null,
  attempt_count integer not null default 0,
  trace_id varchar(192) null,
  cost_ms bigint null,
  error_category varchar(64) null,
  recovery_status varchar(32) null,
  channel_status integer null,
  event_time timestamp(3) null,
  next_retry_time timestamp(3) null,
  version integer not null default 0,
  create_dept bigint null,
  create_by bigint null,
  create_time timestamp(3) not null default current_timestamp,
  update_by bigint null,
  update_time timestamp(3) not null default current_timestamp,
  constraint uk_mall_foal_request_biz unique (operation, request_id),
  constraint uk_mall_foal_request_external unique (operation, external_order_no)
);
create index if not exists idx_mall_foal_request_recovery on mall_foal_channel_request(status, next_retry_time);
create index if not exists idx_mall_foal_request_internal on mall_foal_channel_request(internal_order_no, operation);
create index if not exists idx_mall_foal_request_event on mall_foal_channel_request(operation, event_time);

create table if not exists mall_foal_inbound_event (
  event_pk bigint not null primary key,
  event_id varchar(128) not null,
  nonce varchar(128) not null,
  channel_code varchar(64) not null,
  event_type varchar(64) not null,
  event_timestamp bigint not null,
  received_time timestamp(3) not null,
  order_no varchar(128) not null,
  vin varchar(32) null,
  owner_system varchar(16) not null,
  status varchar(32) not null,
  payload_data text null,
  payload_hash char(64) not null,
  error_reason varchar(128) null,
  version integer not null default 0,
  create_dept bigint null,
  create_by bigint null,
  create_time timestamp(3) not null default current_timestamp,
  update_by bigint null,
  update_time timestamp(3) not null default current_timestamp,
  constraint uk_mall_foal_event_id unique (event_id),
  constraint uk_mall_foal_event_nonce unique (channel_code, nonce)
);
create index if not exists idx_mall_foal_event_order on mall_foal_inbound_event(order_no, event_timestamp);
create index if not exists idx_mall_foal_event_exception on mall_foal_inbound_event(status, received_time);

create table if not exists mall_foal_outbox_event (
  outbox_id bigint not null primary key,
  event_id varchar(256) not null,
  event_type varchar(64) not null,
  order_no varchar(128) not null,
  request_id varchar(128) not null,
  payload_data text null,
  payload_hash char(64) not null,
  status varchar(24) not null,
  retry_count integer not null default 0,
  max_retry_count integer not null default 20,
  next_retry_time timestamp(3) null,
  last_attempt_time timestamp(3) null,
  published_time timestamp(3) null,
  cost_ms bigint null,
  last_error varchar(128) null,
  version integer not null default 0,
  create_dept bigint null,
  create_by bigint null,
  create_time timestamp(3) not null default current_timestamp,
  update_by bigint null,
  update_time timestamp(3) not null default current_timestamp,
  constraint uk_mall_foal_outbox_event unique (event_id)
);
create index if not exists idx_mall_foal_outbox_retry on mall_foal_outbox_event(status, next_retry_time);
create index if not exists idx_mall_foal_outbox_order on mall_foal_outbox_event(order_no, event_type);

create table if not exists mall_foal_reconcile_difference (
  difference_id bigint not null primary key,
  business_date date not null,
  zone_id varchar(64) not null,
  difference_type varchar(64) not null,
  order_no varchar(128) not null,
  external_evidence text null,
  snapshot_hash char(64) not null,
  status varchar(32) not null,
  resolution varchar(1024) null,
  operator_name varchar(128) null,
  recovery_request_id varchar(128) null,
  create_dept bigint null,
  create_by bigint null,
  create_time timestamp(3) not null default current_timestamp,
  update_by bigint null,
  update_time timestamp(3) not null default current_timestamp,
  constraint uk_mall_foal_reconcile_snapshot unique (business_date, difference_type, order_no, snapshot_hash)
);
create index if not exists idx_mall_foal_reconcile_status on mall_foal_reconcile_difference(status, business_date);
create index if not exists idx_mall_foal_reconcile_order on mall_foal_reconcile_difference(order_no, business_date);
