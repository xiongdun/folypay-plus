-- upgrade-store-assisted-order-flow PostgreSQL 回滚
alter table mall_goods drop column if exists min_down_payment;
alter table store_evidence drop column if exists emergency_contact_relationship;
drop table if exists mall_order_claim;
drop index if exists idx_mall_order_source_status;
drop index if exists idx_mall_order_claim_phone;
alter table mall_order drop column if exists collection_source;
alter table mall_order drop column if exists contact_phone_region;
alter table mall_order drop column if exists contact_phone_hash;
alter table mall_order drop column if exists claim_status;
alter table mall_order alter column user_id set not null;
