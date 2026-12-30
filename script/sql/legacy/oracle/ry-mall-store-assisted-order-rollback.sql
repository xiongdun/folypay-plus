-- upgrade-store-assisted-order-flow Oracle 12c+ 回滚(可重复执行)；仅在无空 user_id 数据时恢复非空约束
declare
  v_count number;
begin
  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_GOODS' and column_name = 'MIN_DOWN_PAYMENT';
  if v_count > 0 then
    execute immediate 'alter table mall_goods drop column min_down_payment';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'STORE_EVIDENCE' and column_name = 'EMERGENCY_CONTACT_RELATIONSHIP';
  if v_count > 0 then
    execute immediate 'alter table store_evidence drop column emergency_contact_relationship';
  end if;

  select count(*) into v_count from user_tables where table_name = 'MALL_ORDER_CLAIM';
  if v_count > 0 then
    execute immediate 'drop table mall_order_claim cascade constraints purge';
  end if;

  select count(*) into v_count from user_indexes
    where table_name = 'MALL_ORDER' and index_name = 'IDX_MALL_ORDER_SOURCE_STATUS';
  if v_count > 0 then
    execute immediate 'drop index idx_mall_order_source_status';
  end if;

  select count(*) into v_count from user_indexes
    where table_name = 'MALL_ORDER' and index_name = 'IDX_MALL_ORDER_CLAIM_PHONE';
  if v_count > 0 then
    execute immediate 'drop index idx_mall_order_claim_phone';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_ORDER' and column_name = 'COLLECTION_SOURCE';
  if v_count > 0 then
    execute immediate 'alter table mall_order drop column collection_source';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_ORDER' and column_name = 'CONTACT_PHONE_REGION';
  if v_count > 0 then
    execute immediate 'alter table mall_order drop column contact_phone_region';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_ORDER' and column_name = 'CONTACT_PHONE_HASH';
  if v_count > 0 then
    execute immediate 'alter table mall_order drop column contact_phone_hash';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_ORDER' and column_name = 'CLAIM_STATUS';
  if v_count > 0 then
    execute immediate 'alter table mall_order drop column claim_status';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_ORDER' and column_name = 'USER_ID' and nullable = 'Y';
  if v_count > 0 then
    execute immediate 'alter table mall_order modify (user_id not null)';
  end if;
end;
/
