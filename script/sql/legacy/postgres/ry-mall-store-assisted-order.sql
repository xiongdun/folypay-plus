-- upgrade-store-assisted-order-flow PostgreSQL 增量(可重复执行)
alter table mall_order alter column user_id drop not null;
alter table mall_order add column if not exists claim_status varchar(16) default 'UNCLAIMED';
alter table mall_order add column if not exists contact_phone_hash char(64) default null;
alter table mall_order add column if not exists contact_phone_region varchar(8) default null;
alter table mall_order add column if not exists collection_source varchar(16) default null;
create index if not exists idx_mall_order_claim_phone on mall_order (contact_phone_hash, source, status);
create index if not exists idx_mall_order_source_status on mall_order (source, store_id, status);

create table if not exists mall_order_claim (
  claim_id bigint not null primary key,
  order_id bigint not null,
  store_id bigint not null,
  phone_hash char(64) not null,
  claimed_user_id bigint not null,
  claim_request_id varchar(64) not null,
  status varchar(16) not null default 'CLAIMED',
  create_dept bigint default null,
  create_by bigint default null,
  create_time timestamp default null,
  update_by bigint default null,
  update_time timestamp default null
);
create unique index if not exists uk_mall_order_claim_order on mall_order_claim (order_id);
create unique index if not exists uk_mall_order_claim_request on mall_order_claim (claim_request_id);
create index if not exists idx_mall_order_claim_user on mall_order_claim (claimed_user_id, create_time);

alter table store_evidence add column if not exists emergency_contact_relationship varchar(32) default null;
alter table mall_goods add column if not exists min_down_payment numeric(18,2) default null;
