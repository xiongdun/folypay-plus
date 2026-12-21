-- credit 双状态审计与支付流水增量脚本(MySQL)
alter table biz_status_log
  add column from_process_status varchar(32) default null comment '变更前过程状态' after to_status,
  add column to_process_status varchar(32) default null comment '变更后过程状态' after from_process_status,
  add column from_biz_status varchar(32) default null comment '变更前业务状态' after to_process_status,
  add column to_biz_status varchar(32) default null comment '变更后业务状态' after from_biz_status,
  add column action varchar(64) default '' comment '业务动作' after to_biz_status,
  add column risk_decision_id bigint(20) default null comment '关联风险决策号' after action,
  add column event_id varchar(128) default null comment '关联事件或回写编号' after risk_decision_id,
  add column occurred_time datetime default null comment '业务事实发生时间' after event_id;

alter table repay_apply
  add column payment_trans_no varchar(128) default null comment '支付通道扣款流水号' after oxxo_reference;
