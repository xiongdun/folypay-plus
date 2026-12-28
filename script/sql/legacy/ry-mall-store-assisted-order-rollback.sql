-- upgrade-store-assisted-order-flow MySQL 回滚(可重复执行)；仅用于明确的新增量回退
set @sql = (select if(count(*) > 0,
  'alter table mall_goods drop column min_down_payment', 'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_goods' and column_name = 'min_down_payment');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) > 0,
  'alter table store_evidence drop column emergency_contact_relationship', 'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'store_evidence' and column_name = 'emergency_contact_relationship');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

drop table if exists mall_order_claim;

set @sql = (select if(count(*) > 0,
  'alter table mall_order drop index idx_mall_order_source_status', 'select 1')
  from information_schema.statistics
  where table_schema = database() and table_name = 'mall_order' and index_name = 'idx_mall_order_source_status');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) > 0,
  'alter table mall_order drop index idx_mall_order_claim_phone', 'select 1')
  from information_schema.statistics
  where table_schema = database() and table_name = 'mall_order' and index_name = 'idx_mall_order_claim_phone');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) > 0,
  'alter table mall_order drop column collection_source', 'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_order' and column_name = 'collection_source');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) > 0,
  'alter table mall_order drop column contact_phone_region', 'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_order' and column_name = 'contact_phone_region');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) > 0,
  'alter table mall_order drop column contact_phone_hash', 'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_order' and column_name = 'contact_phone_hash');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) > 0,
  'alter table mall_order drop column claim_status', 'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_order' and column_name = 'claim_status');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;

set @sql = (select if(count(*) > 0,
  'alter table mall_order modify column user_id bigint not null comment ''下单客户账号ID''',
  'select 1')
  from information_schema.columns
  where table_schema = database() and table_name = 'mall_order' and column_name = 'user_id' and is_nullable = 'yes');
prepare fpy_stmt from @sql; execute fpy_stmt; deallocate prepare fpy_stmt;
