-- upgrade-store-assisted-order-flow Oracle 12c+ 增量(可重复执行)
declare
  v_count number;
begin
  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_ORDER' and column_name = 'USER_ID' and nullable = 'N';
  if v_count > 0 then
    execute immediate 'alter table mall_order modify (user_id null)';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_ORDER' and column_name = 'CLAIM_STATUS';
  if v_count = 0 then
    execute immediate q'[alter table mall_order add (claim_status varchar2(16 char) default 'UNCLAIMED')]';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_ORDER' and column_name = 'CONTACT_PHONE_HASH';
  if v_count = 0 then
    execute immediate 'alter table mall_order add (contact_phone_hash char(64 char) default null)';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_ORDER' and column_name = 'CONTACT_PHONE_REGION';
  if v_count = 0 then
    execute immediate 'alter table mall_order add (contact_phone_region varchar2(8 char) default null)';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_ORDER' and column_name = 'COLLECTION_SOURCE';
  if v_count = 0 then
    execute immediate 'alter table mall_order add (collection_source varchar2(16 char) default null)';
  end if;

  select count(*) into v_count from user_indexes
    where table_name = 'MALL_ORDER' and index_name = 'IDX_MALL_ORDER_CLAIM_PHONE';
  if v_count = 0 then
    execute immediate 'create index idx_mall_order_claim_phone on mall_order (contact_phone_hash, source, status)';
  end if;

  select count(*) into v_count from user_indexes
    where table_name = 'MALL_ORDER' and index_name = 'IDX_MALL_ORDER_SOURCE_STATUS';
  if v_count = 0 then
    execute immediate 'create index idx_mall_order_source_status on mall_order (source, store_id, status)';
  end if;

  select count(*) into v_count from user_tables where table_name = 'MALL_ORDER_CLAIM';
  if v_count = 0 then
    execute immediate q'[create table mall_order_claim (
      claim_id number(19) not null,
      order_id number(19) not null,
      store_id number(19) not null,
      phone_hash char(64 char) not null,
      claimed_user_id number(19) not null,
      claim_request_id varchar2(64 char) not null,
      status varchar2(16 char) default 'CLAIMED' not null,
      create_dept number(19) default null,
      create_by number(19) default null,
      create_time timestamp default null,
      update_by number(19) default null,
      update_time timestamp default null,
      primary key (claim_id)
    )]';
    execute immediate 'create unique index uk_mall_order_claim_order on mall_order_claim (order_id)';
    execute immediate 'create unique index uk_mall_order_claim_request on mall_order_claim (claim_request_id)';
    execute immediate 'create index idx_mall_order_claim_user on mall_order_claim (claimed_user_id, create_time)';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'STORE_EVIDENCE' and column_name = 'EMERGENCY_CONTACT_RELATIONSHIP';
  if v_count = 0 then
    execute immediate 'alter table store_evidence add (emergency_contact_relationship varchar2(32 char) default null)';
  end if;

  select count(*) into v_count from user_tab_columns
    where table_name = 'MALL_GOODS' and column_name = 'MIN_DOWN_PAYMENT';
  if v_count = 0 then
    execute immediate 'alter table mall_goods add (min_down_payment number(18,2) default null)';
  end if;
end;
/
