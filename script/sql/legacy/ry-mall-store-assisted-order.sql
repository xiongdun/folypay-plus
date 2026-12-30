-- upgrade-store-assisted-order-flow MySQL 增量(可重复执行)；仅目标 mall 库离线发布
set @sql = (select if(count(*) > 0,
  'alter table mall_order modify column user_id bigint null comment ''下单客户账号ID(代客订单认领前为空)''',
  'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_order' and column_name = 'user_id' and is_nullable = 'no');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) = 0,
  'alter table mall_order add column claim_status varchar(16) default ''UNCLAIMED'' comment ''代客订单认领状态(UNCLAIMED/CLAIMED)''',
  'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_order' and column_name = 'claim_status');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) = 0,
  'alter table mall_order add column contact_phone_hash char(64) default null comment ''规范化手机号SHA-256''',
  'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_order' and column_name = 'contact_phone_hash');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) = 0,
  'alter table mall_order add column contact_phone_region varchar(8) default null comment ''手机号区号''',
  'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_order' and column_name = 'contact_phone_region');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) = 0,
  'alter table mall_order add column collection_source varchar(16) default null comment ''全款收款来源(OFFLINE/ONLINE)''',
  'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_order' and column_name = 'collection_source');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) = 0,
  'alter table mall_order add key idx_mall_order_claim_phone (contact_phone_hash, source, status)',
  'select 1')
  from information_schema.statistics
  where table_schema = database() and table_name = 'mall_order' and index_name = 'idx_mall_order_claim_phone');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) = 0,
  'alter table mall_order add key idx_mall_order_source_status (source, store_id, status)',
  'select 1')
  from information_schema.statistics
  where table_schema = database() and table_name = 'mall_order' and index_name = 'idx_mall_order_source_status');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

create table if not exists mall_order_claim (
  claim_id bigint not null,
  order_id bigint not null,
  store_id bigint not null,
  phone_hash char(64) not null,
  claimed_user_id bigint not null,
  claim_request_id varchar(64) not null,
  status varchar(16) not null default 'CLAIMED',
  create_dept bigint default null,
  create_by bigint default null,
  create_time datetime default null,
  update_by bigint default null,
  update_time datetime default null,
  primary key (claim_id),
  unique key uk_mall_order_claim_order (order_id),
  unique key uk_mall_order_claim_request (claim_request_id),
  key idx_mall_order_claim_user (claimed_user_id, create_time)
) comment='门店代客订单认领记录';

set @sql = (select if(count(*) = 0,
  'alter table store_evidence add column emergency_contact_relationship varchar(32) default null comment ''紧急联系人关系''',
  'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'store_evidence' and column_name = 'emergency_contact_relationship');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) = 0,
  'alter table mall_goods add column min_down_payment decimal(18,2) default null comment ''最低首付金额(含税)''',
  'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_goods' and column_name = 'min_down_payment');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;
