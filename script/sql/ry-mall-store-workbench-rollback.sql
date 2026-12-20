-- migrate-store-workbench-foal MySQL 回滚；仅用于明确的新增量回退
drop table if exists store_operation_audit;
drop table if exists store_outbox;
drop table if exists store_delivery_request;
drop table if exists store_evidence;
drop table if exists store_upload_session;
drop table if exists store_upload_ticket;
drop table if exists store_order_request;
drop table if exists store_employee_store;
drop table if exists store_employee;
alter table mall_order drop index uk_mall_order_store_request;
alter table mall_order drop index idx_mall_order_store_employee;
alter table mall_order drop column vehicle_vin;
alter table mall_order drop column store_request_id;
alter table mall_order drop column employee_id;
alter table mall_order drop column source;
