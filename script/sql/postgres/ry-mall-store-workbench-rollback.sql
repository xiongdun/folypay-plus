-- migrate-store-workbench-foal PostgreSQL 回滚；仅用于明确的新增量回退
drop table if exists store_operation_audit;
drop table if exists store_outbox;
drop table if exists store_delivery_request;
drop table if exists store_evidence;
drop table if exists store_upload_session;
drop table if exists store_upload_ticket;
drop table if exists store_order_request;
drop table if exists store_employee_store;
drop table if exists store_employee;
drop index if exists uk_mall_order_store_request;
drop index if exists idx_mall_order_store_employee;
alter table mall_order drop column if exists vehicle_vin;
alter table mall_order drop column if exists store_request_id;
alter table mall_order drop column if exists employee_id;
alter table mall_order drop column if exists source;
