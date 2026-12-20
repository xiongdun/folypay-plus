-- credit 双状态审计与支付流水增量脚本(PostgreSQL)
alter table biz_status_log add column if not exists from_process_status varchar(32);
alter table biz_status_log add column if not exists to_process_status varchar(32);
alter table biz_status_log add column if not exists from_biz_status varchar(32);
alter table biz_status_log add column if not exists to_biz_status varchar(32);
alter table biz_status_log add column if not exists action varchar(64) default '';
alter table biz_status_log add column if not exists risk_decision_id int8;
alter table biz_status_log add column if not exists event_id varchar(128);
alter table biz_status_log add column if not exists occurred_time timestamp;
alter table repay_apply add column if not exists payment_trans_no varchar(128);
