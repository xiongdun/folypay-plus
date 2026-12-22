-- mall-online-offline-purchase 商城增量(PostgreSQL)；仅目标商城库离线发布
-- 流程单是销售主线，不复制收款、授信、放款事实；历史订单不回填流程。

create table mall_purchase_process (
  process_id bigint primary key,
  process_no varchar(40) not null unique,
  customer_user_id bigint not null,
  entry_type varchar(24) not null,
  source_channel varchar(16) not null default 'H5',
  target_store_id bigint not null,
  target_goods_id bigint not null,
  intended_pay_type varchar(24),
  create_request_id varchar(64) not null,
  create_request_hash char(64) not null,
  lifecycle_status varchar(16) not null default 'ACTIVE',
  current_stage varchar(24) not null default 'INTENT',
  visit_id bigint,
  arrived_store_id bigint,
  arrived_at timestamp,
  arrival_method varchar(24),
  verified_by_employee_id bigint,
  current_employee_id bigint,
  exception_code varchar(64),
  closed_reason varchar(500),
  won_order_id bigint,
  version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint uk_mall_purchase_process_request unique (customer_user_id, create_request_id),
  constraint ck_mall_purchase_process_version check (version >= 0)
);
create index idx_mall_purchase_process_customer on mall_purchase_process (customer_user_id, lifecycle_status, process_id);
create index idx_mall_purchase_process_store on mall_purchase_process (target_store_id, lifecycle_status, process_id);
create index idx_mall_purchase_process_visit on mall_purchase_process (visit_id);

create table mall_visit_pass (
  pass_id bigint primary key,
  process_id bigint not null unique,
  customer_user_id bigint not null,
  store_id bigint not null,
  pass_hash char(64) not null unique,
  generation integer not null default 1,
  status varchar(16) not null default 'ACTIVE',
  expires_at timestamp not null,
  consumed_at timestamp,
  consumed_by_employee_id bigint,
  version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint ck_mall_visit_pass_generation check (generation >= 1),
  constraint ck_mall_visit_pass_version check (version >= 0)
);
create index idx_mall_visit_pass_expire on mall_visit_pass (status, expires_at);

create table mall_store_visit (
  visit_id bigint primary key,
  process_id bigint not null unique,
  customer_user_id bigint not null,
  store_id bigint not null,
  employee_id bigint not null,
  pass_id bigint not null unique,
  arrival_method varchar(24) not null,
  verify_request_id varchar(64) not null,
  arrived_at timestamp not null,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0'
);
create index idx_mall_store_visit_store on mall_store_visit (store_id, arrived_at);
create index idx_mall_store_visit_employee on mall_store_visit (employee_id, arrived_at);

create table mall_purchase_process_event (
  event_id bigint primary key,
  process_id bigint not null,
  event_key varchar(128) not null,
  event_type varchar(48) not null,
  from_stage varchar(24), to_stage varchar(24), from_status varchar(16), to_status varchar(16),
  actor_type varchar(16) not null, actor_id bigint,
  evidence_type varchar(32), evidence_id varchar(128), detail_json text,
  occurred_at timestamp not null,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp,
  constraint uk_mall_purchase_event_key unique (process_id, event_key)
);
create index idx_mall_purchase_event_timeline on mall_purchase_process_event (process_id, occurred_at, event_id);

create table mall_collection_order (
  collection_id bigint primary key,
  collection_no varchar(40) not null unique,
  order_id bigint not null, order_no varchar(40) not null, purchase_process_id bigint,
  customer_user_id bigint not null, store_id bigint not null,
  source_type varchar(16) not null, channel varchar(32) not null,
  amount numeric(18,2) not null, currency char(3) not null, status varchar(24) not null, expires_at timestamp,
  request_id varchar(128) not null, provider varchar(32), channel_trade_no varchar(128),
  evidence_ref varchar(500), registered_by_employee_id bigint, registered_at timestamp,
  confirmed_by_customer_id bigint, confirmed_at timestamp, rejected_at timestamp, reject_reason varchar(500),
  failure_code varchar(64), failure_message varchar(500), paid_at timestamp, success_lock bigint unique,
  version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint uk_mall_collection_request unique (source_type, request_id),
  constraint ck_mall_collection_amount check (amount > 0),
  constraint ck_mall_collection_version check (version >= 0)
);
create index idx_mall_collection_order on mall_collection_order (order_id, status, collection_id);
create index idx_mall_collection_process on mall_collection_order (purchase_process_id, status);
create index idx_mall_collection_recovery on mall_collection_order (status, update_time);

create table mall_collection_refund (
  refund_id bigint primary key,
  refund_no varchar(40) not null unique,
  collection_id bigint not null, order_id bigint not null,
  amount numeric(18,2) not null, currency char(3) not null,
  source_type varchar(16) not null, channel varchar(32) not null, status varchar(24) not null,
  request_id varchar(128) not null, evidence_ref varchar(500),
  registered_by_employee_id bigint, registered_at timestamp,
  confirmed_by_customer_id bigint, confirmed_at timestamp,
  channel_refund_no varchar(128), paid_at timestamp, failure_message varchar(500),
  version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint uk_mall_refund_request unique (source_type, request_id),
  constraint ck_mall_refund_amount check (amount > 0),
  constraint ck_mall_refund_version check (version >= 0)
);
create index idx_mall_refund_collection on mall_collection_refund (collection_id, status, refund_id);
create index idx_mall_refund_order on mall_collection_refund (order_id, status, refund_id);

create table mall_purchase_order_request (
  request_pk bigint primary key,
  request_id varchar(64) not null, process_id bigint not null, employee_id bigint not null,
  order_id bigint not null unique, payload_hash char(64) not null,
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp,
  constraint uk_mall_purchase_order_request unique (process_id, request_id)
);

create table mall_purchase_outbox (
  outbox_id bigint primary key,
  event_id varchar(160) not null unique,
  event_type varchar(48) not null, aggregate_type varchar(24) not null, aggregate_id bigint not null,
  request_id varchar(128) not null, payload_json text not null,
  status varchar(16) not null default 'PENDING', attempt_count integer not null default 0,
  next_retry_time timestamp, last_error varchar(500), version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp, update_by bigint, update_time timestamp,
  del_flag char(1) not null default '0',
  constraint uk_mall_purchase_outbox_request unique (event_type, request_id)
);
create index idx_mall_purchase_outbox_retry on mall_purchase_outbox (status, next_retry_time, outbox_id);
create index idx_mall_purchase_outbox_aggregate on mall_purchase_outbox (aggregate_type, aggregate_id);

create table mall_fulfillment_profile (
  profile_id bigint primary key,
  profile_code varchar(64) not null,
  profile_type varchar(24) not null,
  scope_type varchar(16) not null, scope_id bigint,
  version integer not null, status varchar(16) not null, requirements_json text not null,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint uk_mall_fulfillment_profile_version unique (profile_code, version)
);
create index idx_mall_fulfillment_profile_scope on mall_fulfillment_profile (scope_type, scope_id, status);

create table mall_order_delivery (
  delivery_id bigint primary key,
  delivery_no varchar(40) not null unique,
  order_id bigint not null, order_no varchar(40) not null, purchase_process_id bigint not null,
  customer_user_id bigint not null, store_id bigint not null, employee_id bigint not null,
  request_id varchar(64) not null,
  profile_id bigint not null, profile_code varchar(64) not null, profile_type varchar(24) not null,
  profile_version integer not null, recipient_name varchar(100) not null,
  item_identifiers_json text not null, evidence_refs_json text,
  vehicle_vin varchar(17), emergency_contact_name varchar(100), emergency_contact_phone varchar(32),
  authorization_confirmed boolean not null default false,
  status varchar(24) not null, registered_at timestamp not null,
  customer_confirmed_by bigint, confirmed_at timestamp, rejected_at timestamp, reject_reason varchar(500),
  version integer not null default 0,
  create_dept bigint, create_by bigint, create_time timestamp,
  update_by bigint, update_time timestamp, del_flag char(1) not null default '0',
  constraint uk_mall_delivery_order_request unique (order_id, request_id),
  constraint ck_mall_delivery_version check (version >= 0)
);
create index idx_mall_delivery_process on mall_order_delivery (purchase_process_id, status);
create index idx_mall_delivery_order on mall_order_delivery (order_id, status, delivery_id);

alter table mall_order add column purchase_process_id bigint;
create index idx_mall_order_purchase_process on mall_order (purchase_process_id, status);
