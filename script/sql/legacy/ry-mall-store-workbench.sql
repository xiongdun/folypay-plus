-- migrate-store-workbench-foal 1.2/1.3 MySQL 增量；仅目标 mall 库离线发布
alter table mall_order add column source varchar(16) default 'CUSTOMER' comment '订单来源';
alter table mall_order add column employee_id bigint default null comment '代客下单员工';
alter table mall_order add column store_request_id varchar(64) default null comment '门店稳定请求号';
alter table mall_order add column vehicle_vin varchar(17) default null comment '订单约定车辆VIN';
alter table mall_order add unique key uk_mall_order_store_request (store_id, store_request_id);
alter table mall_order add key idx_mall_order_store_employee (store_id, employee_id, status);

create table store_employee (
  employee_id bigint not null, username varchar(64) not null, password_hash varchar(100) not null,
  employee_name varchar(100) not null, status varchar(16) not null, channel varchar(16) not null default 'INTERNAL',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (employee_id), unique key uk_store_employee_username (username)
) comment='内部门店员工';

create table store_employee_store (
  mapping_id bigint not null, employee_id bigint not null, store_id bigint not null,
  status varchar(16) not null, permissions varchar(500) not null default '',
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (mapping_id), unique key uk_store_employee_store (employee_id, store_id),
  key idx_store_employee_store_store (store_id, status)
) comment='员工门店授权';

create table store_order_request (
  request_pk bigint not null, request_id varchar(64) not null, employee_id bigint not null,
  store_id bigint not null, order_id bigint not null, source varchar(16) not null,
  payload_hash char(64) not null,
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (request_pk), unique key uk_store_order_request (store_id, request_id),
  unique key uk_store_order_request_order (order_id), key idx_store_order_employee (employee_id, store_id)
) comment='代客下单幂等请求';

create table store_upload_ticket (
  ticket_id bigint not null, order_id bigint not null, store_id bigint not null,
  ticket_hash char(64) not null, generation int not null, status varchar(16) not null,
  expire_at datetime not null, redeemed_at datetime default null,
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (ticket_id), unique key uk_store_upload_ticket_hash (ticket_hash),
  unique key uk_store_upload_ticket_generation (order_id, generation),
  key idx_store_upload_ticket_exchange (status, expire_at), key idx_store_upload_ticket_order (order_id, status)
) comment='一次性上传凭证哈希';

create table store_upload_session (
  session_id bigint not null, ticket_id bigint not null, order_id bigint not null,
  session_hash char(64) not null, status varchar(16) not null, expire_at datetime not null,
  actions varchar(200) not null,
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (session_id), unique key uk_store_upload_session_hash (session_hash),
  key idx_store_upload_session_order (order_id, status, expire_at)
) comment='单订单短会上传会话';

create table store_evidence (
  evidence_id bigint not null, order_id bigint not null, version int not null,
  previous_version int default null, status varchar(16) not null, vin varchar(17) default null,
  emergency_contact_name varchar(100) default null, emergency_contact_phone varchar(32) default null,
  authorization_confirmed tinyint(1) not null default 0, images_json text,
  confirmation_token_hash char(64) default null, correction_reason varchar(500) default null,
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (evidence_id), unique key uk_store_evidence_version (order_id, version),
  key idx_store_evidence_order (order_id, status, version)
) comment='不可变交付证据版本';

create table store_delivery_request (
  delivery_id bigint not null, order_id bigint not null, store_id bigint not null, employee_id bigint not null,
  delivery_request_id varchar(64) not null, evidence_version int not null,
  before_status varchar(32) not null, current_status varchar(32) not null,
  loan_request_id varchar(64) not null, recovery_reason varchar(100) default null, version int not null default 0,
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (delivery_id), unique key uk_store_delivery_order_request (order_id, delivery_request_id),
  unique key uk_store_delivery_request_id (delivery_request_id),
  key idx_store_delivery_recovery (current_status, delivery_id), key idx_store_delivery_store (store_id, employee_id)
) comment='交付请求与恢复状态';

create table store_outbox (
  outbox_id bigint not null, event_id varchar(100) not null, order_id bigint not null,
  event_type varchar(32) not null, payload text, status varchar(16) not null,
  attempts int not null default 0, next_retry_at datetime default null,
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (outbox_id), unique key uk_store_outbox_event (event_id),
  key idx_store_outbox_retry (status, next_retry_at), key idx_store_outbox_order (order_id)
) comment='门店交付Outbox';

create table store_operation_audit (
  audit_id bigint not null, employee_id bigint default null, store_id bigint default null,
  order_id bigint default null, request_id varchar(64) default null, action varchar(40) not null,
  evidence_version int default null, before_status varchar(32) default null, after_status varchar(32) default null,
  recovery_reason varchar(100) default null, detail varchar(500) default null,
  create_dept bigint default null, create_by bigint default null, create_time datetime default null,
  update_by bigint default null, update_time datetime default null,
  primary key (audit_id), key idx_store_audit_order (order_id, create_time),
  key idx_store_audit_request (request_id), key idx_store_audit_employee (employee_id, store_id, create_time)
) comment='门店操作审计';
