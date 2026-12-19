-- migrate-store-workbench-foal MySQL 回滚；仅用于明确的新增量回退
drop table if exists store_channel_reconciliation;
drop table if exists store_channel_event;
drop table if exists store_channel_request;
drop table if exists store_channel_mapping;
drop table if exists store_operation_audit;
drop table if exists store_outbox;
drop table if exists store_delivery_request;
drop table if exists store_evidence;
drop table if exists store_upload_session;
drop table if exists store_upload_ticket;
drop table if exists store_order_request;
drop table if exists store_employee_store;
drop table if exists store_employee;
alter table mall_order drop key uk_mall_order_store_request, drop key idx_mall_order_store_employee,
  drop column vehicle_vin, drop column store_request_id, drop column employee_id, drop column source;
