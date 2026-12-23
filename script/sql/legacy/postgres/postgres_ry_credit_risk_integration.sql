-- ============================================================
-- credit 与 risk 决策及贷后集成增量脚本(PostgreSQL)
-- 范围: OpenSpec 5.3-5.11、8.1-8.8；包含贷后Outbox、风险处置和催收关联
-- 执行前检查历史关联键重复，再创建唯一索引
-- ============================================================

alter table credit_product add column if not exists risk_auto_grant char default 'N'::bpchar not null;
comment on column credit_product.risk_auto_grant is '最终风险通过后允许自动授信生效(Y/N)';

alter table credit_apply add column if not exists risk_decision_id int8;
alter table credit_apply add column if not exists risk_process_status varchar(32);
alter table credit_apply add column if not exists risk_final_flag char default 'N'::bpchar;
alter table credit_apply add column if not exists risk_reason_summary varchar(1000);
alter table credit_apply add column if not exists risk_suggest_amount numeric(18,2);
alter table credit_apply add column if not exists risk_suggest_term int4;
alter table credit_apply add column if not exists risk_suggest_rate numeric(10,6);
alter table credit_apply add column if not exists approve_rate numeric(10,6);
comment on column credit_apply.risk_decision_id is '风险决策ID';
comment on column credit_apply.risk_process_status is '风险处理状态';
comment on column credit_apply.risk_final_flag is '风险最终结论标记(Y/N)';
comment on column credit_apply.risk_reason_summary is '必要风险原因摘要';
comment on column credit_apply.risk_suggest_amount is '风险建议额度';
comment on column credit_apply.risk_suggest_term is '风险建议期限(期数)';
comment on column credit_apply.risk_suggest_rate is '风险建议年利率';
comment on column credit_apply.approve_rate is '最终批准年利率';
create index if not exists idx_credit_apply_risk_decision ON credit_apply (risk_decision_id);
create index if not exists idx_credit_apply_risk_recovery ON credit_apply (biz_status, process_status, apply_no);

alter table loan_apply add column if not exists risk_decision_id int8;
alter table loan_apply add column if not exists risk_score int4;
alter table loan_apply add column if not exists risk_result varchar(32);
alter table loan_apply add column if not exists risk_process_status varchar(32);
alter table loan_apply add column if not exists risk_final_flag char default 'N'::bpchar;
alter table loan_apply add column if not exists risk_reason_summary varchar(1000);
comment on column loan_apply.risk_decision_id is '风险决策ID';
comment on column loan_apply.risk_score is '风险评分';
comment on column loan_apply.risk_result is '风险结果';
comment on column loan_apply.risk_process_status is '风险处理状态';
comment on column loan_apply.risk_final_flag is '风险最终结论标记(Y/N)';
comment on column loan_apply.risk_reason_summary is '必要风险原因摘要';
create index if not exists idx_loan_apply_risk_decision ON loan_apply (risk_decision_id);
create index if not exists idx_loan_apply_risk_recovery ON loan_apply (biz_status, process_status, apply_no);

alter table approve_log add column if not exists risk_decision_id int8;
comment on column approve_log.risk_decision_id is '关联风险决策ID';
create unique index if not exists uk_approve_log_risk_action ON approve_log (biz_type, biz_id, node, action, risk_decision_id);
create index if not exists idx_approve_log_risk_decision ON approve_log (risk_decision_id);
create unique index if not exists uk_credit_contract_apply ON credit_contract (apply_id);
create unique index if not exists uk_credit_line_contract ON credit_line (credit_contract_id);
create unique index if not exists uk_loan_contract_apply ON loan_contract (loan_apply_id);

create table if not exists credit_outbox_event
(
    outbox_id          int8          not null,
    event_id           varchar(160)  not null,
    event_type         varchar(64)   not null,
    aggregate_type     varchar(32)   not null,
    aggregate_id       varchar(64)   not null,
    scene_code         varchar(32)   not null,
    request_id         varchar(64)   not null,
    context_version    varchar(64)   not null,
    payload_data       text          not null,
    payload_hash       varchar(64)   not null,
    decision_id        int8,
    result_payload     text,
    publish_status     varchar(32)   not null default 'PENDING'::varchar,
    retry_count        int4          not null default 0,
    max_retry_count    int4          not null default 20,
    available_time     timestamp(3)  not null,
    next_retry_time    timestamp(3),
    last_retry_time    timestamp(3),
    published_time     timestamp(3),
    last_error         varchar(2000),
    version            int4          not null default 0,
    create_dept        int8,
    create_by          int8,
    create_time        timestamp(3),
    update_by          int8,
    update_time        timestamp(3),
    remark             varchar(500),
    del_flag           char          default '0'::bpchar,
    constraint credit_outbox_event_pk primary key (outbox_id)
);
create unique index if not exists uk_credit_outbox_event_id ON credit_outbox_event (event_id);
create unique index if not exists uk_credit_outbox_request ON credit_outbox_event (scene_code, request_id, event_type);
create index if not exists idx_credit_outbox_retry ON credit_outbox_event (publish_status, next_retry_time);
create index if not exists idx_credit_outbox_decision ON credit_outbox_event (decision_id);
comment on table credit_outbox_event is '信贷风险决策请求及贷后风险事件Outbox';
comment on column credit_outbox_event.payload_data is '固定风险决策请求或统一贷后事件JSON';
comment on column credit_outbox_event.payload_hash is '请求报文SHA-256';
comment on column credit_outbox_event.result_payload is '已取得的风险结果JSON';
comment on column credit_outbox_event.context_version is '风险上下文或贷后事件模式版本';

alter table collection_record add column if not exists risk_alert_id int8;
alter table collection_record add column if not exists risk_action_request_id varchar(64);
comment on column collection_record.risk_alert_id is 'risk预警关联ID';
comment on column collection_record.risk_action_request_id is 'risk处置请求编号';
create unique index if not exists uk_collection_risk_action ON collection_record (risk_action_request_id);
create index if not exists idx_collection_risk_alert ON collection_record (risk_alert_id);

create table if not exists credit_risk_action
(
    credit_action_id  int8          not null,
    action_request_id varchar(64)   not null,
    action_type       varchar(32)   not null,
    alert_id          int8,
    request_payload   text          not null,
    request_hash      varchar(64)   not null,
    receipt_no        varchar(64)   not null,
    action_status     varchar(32)   not null,
    response_payload  text,
    reject_reason     varchar(1000),
    create_dept       int8,
    create_by         int8,
    create_time       timestamp(3),
    update_by         int8,
    update_time       timestamp(3),
    remark            varchar(500),
    del_flag          char          default '0'::bpchar,
    constraint credit_risk_action_pk primary key (credit_action_id)
);
create unique index if not exists uk_credit_risk_action_request ON credit_risk_action (action_request_id);
create unique index if not exists uk_credit_risk_action_receipt ON credit_risk_action (receipt_no);
create index if not exists idx_credit_risk_action_alert ON credit_risk_action (alert_id);
comment on table credit_risk_action is 'credit风险处置幂等执行及回执表';
