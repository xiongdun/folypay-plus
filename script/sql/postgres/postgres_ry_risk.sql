-- ----------------------------
-- FolyPay-Plus 风险决策平台 PostgreSQL 版
-- 目标库: ry-risk (需先手工建库, 本脚本不含 CREATE DATABASE)
-- 建表标准: 与 postgres_ry_credit.sql 一致 (int8 主键 + 审计字段 + del_flag + comment on)
-- 金额 numeric(18,2), 比率 numeric(10,6), 业务时间 timestamp(3) 保留毫秒, 耗时 int8 毫秒
-- 状态字段使用字符串字典, 字典值见各字段注释
-- ----------------------------

-- ----------------------------
-- 1、风险决策主表
-- ----------------------------
create table if not exists risk_decision
(
    decision_id                 int8             not null,
    scene_code                  varchar(32)      not null,
    request_id                  varchar(64)      not null,
    original_decision_id        int8,
    biz_type                    varchar(32)      default ''::varchar,
    biz_id                      int8,
    biz_no                      varchar(64)      default ''::varchar,
    customer_id                 int8             not null,
    product_id                  int8,
    channel                     varchar(32)      default ''::varchar,
    customer_group              varchar(64)      default ''::varchar,
    request_time                timestamp(3),
    decision_time               timestamp(3),
    process_status              varchar(32)      default 'PENDING'::varchar,
    risk_result                 varchar(32)      default ''::varchar,
    final_flag                  char             default 'N'::bpchar,
    risk_score                  numeric(10,4),
    fraud_score                 numeric(10,4),
    risk_level                  varchar(16)      default ''::varchar,
    reason_codes                varchar(2000)    default ''::varchar,
    customer_message_key        varchar(128)     default ''::varchar,
    suggest_amount              numeric(18,2),
    currency                    char(3)          default 'MXN'::bpchar,
    suggest_term                int4,
    suggest_interest_rate       numeric(10,6),
    suggest_cat_rate            numeric(10,6),
    strategy_id                 int8,
    strategy_version            varchar(32)      default ''::varchar,
    release_id                  int8,
    variable_set_id             int8,
    variable_set_version        varchar(32)      default ''::varchar,
    offline_data_version        varchar(64)      default ''::varchar,
    engine_version              varchar(32)      default ''::varchar,
    rule_artifact_hash          varchar(64)      default ''::varchar,
    request_hash                varchar(64)      not null,
    snapshot_uri                varchar(500)     default ''::varchar,
    snapshot_hash               varchar(64)      default ''::varchar,
    sensitive_level             varchar(16)      default 'INTERNAL'::varchar,
    degrade_code                varchar(64)      default ''::varchar,
    degrade_detail              text,
    execution_mode              varchar(16)      default 'REAL'::varchar,
    attempt_no                  int4             default 0,
    error_code                  varchar(64)      default ''::varchar,
    error_msg                   varchar(1000)    default ''::varchar,
    start_time                  timestamp(3),
    end_time                    timestamp(3),
    cost_time                   int8             default 0,
    archive_status              varchar(16)      default 'ONLINE'::varchar,
    archive_uri                 varchar(500)     default ''::varchar,
    archive_time                timestamp(3),
    retention_until             timestamp(3),
    trace_id                    varchar(64)      default ''::varchar,
    version                     int4             default 0,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_decision_pk primary key (decision_id)
);
create unique index uk_risk_decision_request ON risk_decision (scene_code, request_id);
create index idx_risk_decision_biz ON risk_decision (biz_type, biz_id);
create index idx_risk_decision_customer_time ON risk_decision (customer_id, create_time);
create index idx_risk_decision_process ON risk_decision (process_status, update_time);
create index idx_risk_decision_release ON risk_decision (release_id);
create index idx_risk_decision_original ON risk_decision (original_decision_id);
comment on table risk_decision is '风险决策主表';
comment on column risk_decision.decision_id is '决策ID';
comment on column risk_decision.scene_code is '决策场景(CREDIT授信 LOAN用信 LIMIT_ADJUST调额 POSTLOAN贷后)';
comment on column risk_decision.request_id is '请求流水号(场景内幂等键)';
comment on column risk_decision.original_decision_id is '原决策ID(重新评估时关联)';
comment on column risk_decision.biz_type is '业务类型(CREDIT授信 LOAN用信 LIMIT_ADJUST调额 POSTLOAN贷后)';
comment on column risk_decision.biz_id is '业务单据ID';
comment on column risk_decision.biz_no is '业务单据号';
comment on column risk_decision.customer_id is '客户ID';
comment on column risk_decision.product_id is '产品ID';
comment on column risk_decision.channel is '业务渠道';
comment on column risk_decision.customer_group is '客群编码';
comment on column risk_decision.request_time is '请求接收时间(毫秒)';
comment on column risk_decision.decision_time is '业务决策时点(毫秒)';
comment on column risk_decision.process_status is '处理状态(PENDING待处理 PROCESSING处理中 WAITING_DATA等待数据 SUCCESS处理成功 FAIL处理失败)';
comment on column risk_decision.risk_result is '风险结果(空未出结果 PASS通过 REJECT拒绝 MANUAL人工复审 SUPPLEMENT补件)';
comment on column risk_decision.final_flag is '最终结论标志(Y最终 N非最终)';
comment on column risk_decision.risk_score is '综合风险评分';
comment on column risk_decision.fraud_score is '反欺诈评分';
comment on column risk_decision.risk_level is '风险等级(LOW低 MEDIUM中 HIGH高 CRITICAL严重)';
comment on column risk_decision.reason_codes is '内部原因码(JSON数组)';
comment on column risk_decision.customer_message_key is '客户本地化文案键(不保存内部原因)';
comment on column risk_decision.suggest_amount is '建议风险额度';
comment on column risk_decision.currency is '币种(默认MXN)';
comment on column risk_decision.suggest_term is '建议期限(期数)';
comment on column risk_decision.suggest_interest_rate is '建议年利率(小数)';
comment on column risk_decision.suggest_cat_rate is '建议CAT总年化成本(小数)';
comment on column risk_decision.strategy_id is '策略ID';
comment on column risk_decision.strategy_version is '固定的策略版本';
comment on column risk_decision.release_id is '固定的策略发布ID';
comment on column risk_decision.variable_set_id is '变量集ID';
comment on column risk_decision.variable_set_version is '固定的变量集版本';
comment on column risk_decision.offline_data_version is '固定的离线数据版本';
comment on column risk_decision.engine_version is '决策引擎版本';
comment on column risk_decision.rule_artifact_hash is '规则制品SHA-256哈希';
comment on column risk_decision.request_hash is '规范化请求报文SHA-256哈希';
comment on column risk_decision.snapshot_uri is '加密上下文快照URI';
comment on column risk_decision.snapshot_hash is '上下文快照SHA-256哈希';
comment on column risk_decision.sensitive_level is '密级(PUBLIC公开 INTERNAL内部 SENSITIVE敏感 HIGH_SENSITIVE高度敏感)';
comment on column risk_decision.degrade_code is '主要降级编码';
comment on column risk_decision.degrade_detail is '降级摘要(JSON)';
comment on column risk_decision.execution_mode is '执行模式(REAL真实 SHADOW影子 REPLAY回放 MOCK非生产模拟)';
comment on column risk_decision.attempt_no is '当前技术尝试序号';
comment on column risk_decision.error_code is '技术错误码';
comment on column risk_decision.error_msg is '技术错误信息';
comment on column risk_decision.start_time is '执行开始时间(毫秒)';
comment on column risk_decision.end_time is '执行结束时间(毫秒)';
comment on column risk_decision.cost_time is '总耗时(毫秒)';
comment on column risk_decision.archive_status is '归档状态(ONLINE在线 ARCHIVING归档中 ARCHIVED已归档 DESTROYED已销毁)';
comment on column risk_decision.archive_uri is '归档证据URI';
comment on column risk_decision.archive_time is '归档时间(毫秒)';
comment on column risk_decision.retention_until is '留存截止时间(毫秒)';
comment on column risk_decision.trace_id is '链路追踪ID';
comment on column risk_decision.version is '乐观锁';
comment on column risk_decision.create_dept is '创建部门';
comment on column risk_decision.create_by is '创建者';
comment on column risk_decision.create_time is '创建时间(毫秒)';
comment on column risk_decision.update_by is '更新者';
comment on column risk_decision.update_time is '更新时间(毫秒)';
comment on column risk_decision.remark is '备注';
comment on column risk_decision.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 2、风险决策报文证据表
-- ----------------------------
-- PostgreSQL 分区表的唯一约束同样必须包含分区键。为保持决策业务键跨月唯一，
-- 采用独立完整证据归档表及月度索引，不创建会放宽唯一约束的分区表。
create table if not exists risk_decision_archive
(
    decision_id            int8          not null,
    scene_code             varchar(32)   not null,
    request_id             varchar(64)   not null,
    archive_month          char(7)       not null,
    original_decision_time timestamp(3)  not null,
    archive_payload        text          not null,
    payload_hash           varchar(64)   not null,
    encryption_flag        char          not null default 'Y'::bpchar,
    sensitive_level        varchar(16)   not null default 'INTERNAL'::varchar,
    archive_time           timestamp(3)  not null,
    retention_until        timestamp(3)  not null,
    create_dept            int8,
    create_by              int8,
    create_time            timestamp(3),
    update_by              int8,
    update_time            timestamp(3),
    remark                 varchar(500),
    del_flag               char          default '0'::bpchar,
    constraint risk_decision_archive_pk primary key (decision_id)
);
create unique index uk_risk_decision_archive_request ON risk_decision_archive (scene_code, request_id);
create index idx_risk_decision_archive_month ON risk_decision_archive (archive_month, original_decision_time);
create index idx_risk_decision_archive_retention ON risk_decision_archive (retention_until);
comment on table risk_decision_archive is '风险决策完整证据归档表(月度索引保留全局业务唯一性)';
comment on column risk_decision_archive.archive_month is '按原决策时点确定的归档月份(YYYY-MM)';
comment on column risk_decision_archive.archive_payload is '完整证据快照AES密文';
comment on column risk_decision_archive.payload_hash is '完整证据快照明文SHA-256';

create table if not exists risk_decision_payload
(
    payload_id                  int8             not null,
    decision_id                 int8             not null,
    payload_type                varchar(32)      not null,
    attempt_no                  int4             default 0,
    schema_version              varchar(32)      default ''::varchar,
    payload_format              varchar(16)      default 'JSON'::varchar,
    payload_summary             text,
    storage_type                varchar(16)      default 'DB'::varchar,
    payload_uri                 varchar(500)     default ''::varchar,
    payload_hash                varchar(64)      not null,
    encryption_flag             char             default 'N'::bpchar,
    sensitive_level             varchar(16)      default 'INTERNAL'::varchar,
    retention_until             timestamp(3),
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_decision_payload_pk primary key (payload_id)
);
create unique index uk_risk_decision_payload ON risk_decision_payload (decision_id, payload_type, attempt_no);
create index idx_risk_decision_payload_hash ON risk_decision_payload (payload_hash);
comment on table risk_decision_payload is '风险决策报文证据表';
comment on column risk_decision_payload.payload_id is '报文证据ID';
comment on column risk_decision_payload.decision_id is '决策ID';
comment on column risk_decision_payload.payload_type is '报文类型(REQUEST请求 CONTEXT上下文 RESPONSE响应 REPLAY_DIFF回放差异 SUPPLEMENT补件)';
comment on column risk_decision_payload.attempt_no is '技术尝试序号';
comment on column risk_decision_payload.schema_version is '报文模式版本';
comment on column risk_decision_payload.payload_format is '报文格式(JSON)';
comment on column risk_decision_payload.payload_summary is '必要摘要或小型加密报文';
comment on column risk_decision_payload.storage_type is '存储类型(DB数据库 OSS对象存储)';
comment on column risk_decision_payload.payload_uri is '大型加密报文URI';
comment on column risk_decision_payload.payload_hash is '报文SHA-256哈希';
comment on column risk_decision_payload.encryption_flag is '加密标志(Y是 N否)';
comment on column risk_decision_payload.sensitive_level is '密级(PUBLIC INTERNAL SENSITIVE HIGH_SENSITIVE)';
comment on column risk_decision_payload.retention_until is '留存截止时间(毫秒)';
comment on column risk_decision_payload.create_dept is '创建部门';
comment on column risk_decision_payload.create_by is '创建者';
comment on column risk_decision_payload.create_time is '创建时间(毫秒)';
comment on column risk_decision_payload.update_by is '更新者';
comment on column risk_decision_payload.update_time is '更新时间(毫秒)';
comment on column risk_decision_payload.remark is '备注';
comment on column risk_decision_payload.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 3、风险决策节点执行表
-- ----------------------------
create table if not exists risk_decision_node
(
    node_record_id              int8             not null,
    decision_id                 int8             not null,
    attempt_no                  int4             not null,
    node_seq                    int4             not null,
    node_id                     varchar(64)      not null,
    node_name                   varchar(128)     default ''::varchar,
    node_type                   varchar(32)      not null,
    strategy_node_id            int8,
    strategy_version            varchar(32)      default ''::varchar,
    rule_artifact_hash          varchar(64)      default ''::varchar,
    execution_mode              varchar(16)      default 'ONLINE'::varchar,
    node_status                 varchar(16)      default 'PENDING'::varchar,
    input_summary               text,
    output_summary              text,
    input_uri                   varchar(500)     default ''::varchar,
    input_hash                  varchar(64)      default ''::varchar,
    output_uri                  varchar(500)     default ''::varchar,
    output_hash                 varchar(64)      default ''::varchar,
    degrade_code                varchar(64)      default ''::varchar,
    degrade_source              varchar(64)      default ''::varchar,
    degrade_reason              varchar(500)     default ''::varchar,
    impact_scope                varchar(500)     default ''::varchar,
    error_code                  varchar(64)      default ''::varchar,
    error_msg                   varchar(1000)    default ''::varchar,
    start_time                  timestamp(3),
    end_time                    timestamp(3),
    cost_time                   int8             default 0,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_decision_node_pk primary key (node_record_id)
);
create unique index uk_risk_decision_node_seq ON risk_decision_node (decision_id, attempt_no, node_seq);
create index idx_risk_decision_node_status ON risk_decision_node (decision_id, node_status);
create index idx_risk_decision_node_config ON risk_decision_node (strategy_node_id);
comment on table risk_decision_node is '风险决策节点执行表';
comment on column risk_decision_node.node_record_id is '节点执行记录ID';
comment on column risk_decision_node.decision_id is '决策ID';
comment on column risk_decision_node.attempt_no is '技术尝试序号';
comment on column risk_decision_node.node_seq is '节点执行顺序';
comment on column risk_decision_node.node_id is '节点编码';
comment on column risk_decision_node.node_name is '节点名称';
comment on column risk_decision_node.node_type is '节点类型(RULE_SET规则集 DECISION_TABLE决策表 SCORECARD评分卡 MODEL模型 LIMIT额度 PRICING定价 SUB_STRATEGY子策略)';
comment on column risk_decision_node.strategy_node_id is '策略节点配置ID';
comment on column risk_decision_node.strategy_version is '策略版本';
comment on column risk_decision_node.rule_artifact_hash is '节点规则制品SHA-256哈希';
comment on column risk_decision_node.execution_mode is '执行模式(ONLINE在线 SHADOW影子 REPLAY回放)';
comment on column risk_decision_node.node_status is '节点状态(PENDING待执行 RUNNING执行中 SUCCESS成功 FAIL失败 SKIP跳过 WAITING等待)';
comment on column risk_decision_node.input_summary is '输入摘要(JSON)';
comment on column risk_decision_node.output_summary is '输出摘要(JSON)';
comment on column risk_decision_node.input_uri is '完整加密输入URI';
comment on column risk_decision_node.input_hash is '完整输入SHA-256哈希';
comment on column risk_decision_node.output_uri is '完整输出URI';
comment on column risk_decision_node.output_hash is '完整输出SHA-256哈希';
comment on column risk_decision_node.degrade_code is '降级编码';
comment on column risk_decision_node.degrade_source is '降级来源';
comment on column risk_decision_node.degrade_reason is '降级原因';
comment on column risk_decision_node.impact_scope is '降级影响范围或变量清单(JSON)';
comment on column risk_decision_node.error_code is '错误码';
comment on column risk_decision_node.error_msg is '错误信息';
comment on column risk_decision_node.start_time is '开始时间(毫秒)';
comment on column risk_decision_node.end_time is '结束时间(毫秒)';
comment on column risk_decision_node.cost_time is '耗时(毫秒)';
comment on column risk_decision_node.create_dept is '创建部门';
comment on column risk_decision_node.create_by is '创建者';
comment on column risk_decision_node.create_time is '创建时间(毫秒)';
comment on column risk_decision_node.update_by is '更新者';
comment on column risk_decision_node.update_time is '更新时间(毫秒)';
comment on column risk_decision_node.remark is '备注';
comment on column risk_decision_node.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 4、风险决策规则命中表
-- ----------------------------
create table if not exists risk_decision_rule_hit
(
    rule_hit_id                 int8             not null,
    decision_id                 int8             not null,
    node_record_id              int8             not null,
    attempt_no                  int4             not null,
    rule_code                   varchar(64)      not null,
    rule_name                   varchar(128)     default ''::varchar,
    rule_version                varchar(32)      not null,
    rule_set_code               varchar(64)      default ''::varchar,
    rule_artifact_hash          varchar(64)      default ''::varchar,
    condition_expr              text,
    hit_flag                    char             default 'N'::bpchar,
    hit_result                  varchar(32)      default 'CONTINUE'::varchar,
    reason_code                 varchar(64)      default ''::varchar,
    customer_message_key        varchar(128)     default ''::varchar,
    evidence_data               text,
    hard_stop_flag              char             default 'N'::bpchar,
    override_allowed_flag       char             default 'Y'::bpchar,
    hit_time                    timestamp(3),
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_decision_rule_hit_pk primary key (rule_hit_id)
);
create unique index uk_risk_decision_rule_hit ON risk_decision_rule_hit (decision_id, attempt_no, node_record_id, rule_code);
create index idx_risk_decision_rule_reason ON risk_decision_rule_hit (decision_id, reason_code);
create index idx_risk_decision_rule_version ON risk_decision_rule_hit (rule_code, rule_version);
comment on table risk_decision_rule_hit is '风险决策规则命中表';
comment on column risk_decision_rule_hit.rule_hit_id is '规则命中记录ID';
comment on column risk_decision_rule_hit.decision_id is '决策ID';
comment on column risk_decision_rule_hit.node_record_id is '节点执行记录ID';
comment on column risk_decision_rule_hit.attempt_no is '技术尝试序号';
comment on column risk_decision_rule_hit.rule_code is '规则编码';
comment on column risk_decision_rule_hit.rule_name is '规则名称';
comment on column risk_decision_rule_hit.rule_version is '规则版本';
comment on column risk_decision_rule_hit.rule_set_code is '规则集编码';
comment on column risk_decision_rule_hit.rule_artifact_hash is '规则制品SHA-256哈希';
comment on column risk_decision_rule_hit.condition_expr is '结构化条件树(JSON,非SQL或脚本)';
comment on column risk_decision_rule_hit.hit_flag is '命中标志(Y命中 N未命中)';
comment on column risk_decision_rule_hit.hit_result is '规则结果(PASS通过 REJECT拒绝 MANUAL人工 SUPPLEMENT补件 CONTINUE继续)';
comment on column risk_decision_rule_hit.reason_code is '内部原因码';
comment on column risk_decision_rule_hit.customer_message_key is '客户本地化文案键';
comment on column risk_decision_rule_hit.evidence_data is '命中依据及操作数快照(JSON)';
comment on column risk_decision_rule_hit.hard_stop_flag is '合规硬限制标志(Y是 N否)';
comment on column risk_decision_rule_hit.override_allowed_flag is '允许人工推翻标志(Y允许 N禁止)';
comment on column risk_decision_rule_hit.hit_time is '命中计算时间(毫秒)';
comment on column risk_decision_rule_hit.create_dept is '创建部门';
comment on column risk_decision_rule_hit.create_by is '创建者';
comment on column risk_decision_rule_hit.create_time is '创建时间(毫秒)';
comment on column risk_decision_rule_hit.update_by is '更新者';
comment on column risk_decision_rule_hit.update_time is '更新时间(毫秒)';
comment on column risk_decision_rule_hit.remark is '备注';
comment on column risk_decision_rule_hit.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 5、风险决策变量快照表
-- ----------------------------
create table if not exists risk_decision_feature
(
    feature_id                  int8             not null,
    decision_id                 int8             not null,
    attempt_no                  int4             not null,
    variable_id                 int8,
    variable_code               varchar(64)      not null,
    variable_version            varchar(32)      not null,
    variable_set_id             int8,
    variable_set_version        varchar(32)      default ''::varchar,
    data_type                   varchar(16)      not null,
    value_string                text,
    value_number                numeric(38,10),
    value_bool                  char             default null::bpchar,
    value_time                  timestamp(3),
    source_type                 varchar(16)      not null,
    source_code                 varchar(64)      default ''::varchar,
    event_time                  timestamp(3),
    available_time              timestamp(3),
    calculate_time              timestamp(3),
    offline_data_version        varchar(64)      default ''::varchar,
    quality_status              varchar(32)      default 'NORMAL'::varchar,
    missing_reason              varchar(32)      default 'NONE'::varchar,
    required_flag               char             default 'N'::bpchar,
    sensitive_level             varchar(16)      default 'INTERNAL'::varchar,
    encryption_flag             char             default 'N'::bpchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_decision_feature_pk primary key (feature_id)
);
create unique index uk_risk_decision_feature ON risk_decision_feature (decision_id, attempt_no, variable_code);
create index idx_risk_decision_feature_variable ON risk_decision_feature (variable_code, variable_version);
create index idx_risk_decision_feature_time ON risk_decision_feature (event_time, available_time);
create index idx_risk_decision_feature_quality ON risk_decision_feature (quality_status, missing_reason);
comment on table risk_decision_feature is '风险决策变量快照表';
comment on column risk_decision_feature.feature_id is '变量快照ID';
comment on column risk_decision_feature.decision_id is '决策ID';
comment on column risk_decision_feature.attempt_no is '技术尝试序号';
comment on column risk_decision_feature.variable_id is '变量ID';
comment on column risk_decision_feature.variable_code is '变量编码';
comment on column risk_decision_feature.variable_version is '变量计算版本';
comment on column risk_decision_feature.variable_set_id is '变量集ID';
comment on column risk_decision_feature.variable_set_version is '变量集版本';
comment on column risk_decision_feature.data_type is '数据类型(STRING字符串 NUMBER数值 BOOLEAN布尔 DATETIME时间 JSON对象)';
comment on column risk_decision_feature.value_string is '字符串或加密值(真实空值与零值分开保存)';
comment on column risk_decision_feature.value_number is '数值';
comment on column risk_decision_feature.value_bool is '布尔值(Y真 N假)';
comment on column risk_decision_feature.value_time is '时间值(毫秒)';
comment on column risk_decision_feature.source_type is '来源类型(CONTEXT上下文 DERIVED派生 EXTERNAL外部 REDIS缓存 OFFLINE离线 MODEL模型)';
comment on column risk_decision_feature.source_code is '来源编码';
comment on column risk_decision_feature.event_time is '业务发生时间(毫秒)';
comment on column risk_decision_feature.available_time is '数据可用时间(毫秒)';
comment on column risk_decision_feature.calculate_time is '变量计算时间(毫秒)';
comment on column risk_decision_feature.offline_data_version is '离线数据版本';
comment on column risk_decision_feature.quality_status is '质量状态(NORMAL正常 ZERO真实零值 MISSING缺失 NOT_APPLICABLE不适用 UNAUTHORIZED未授权 FETCH_FAILED获取失败 STALE过期 INVALID无效)';
comment on column risk_decision_feature.missing_reason is '缺失原因(NONE无 NOT_COLLECTED未采集 NO_AUTH授权缺失 NOT_APPLICABLE不适用 TIMEOUT超时 FETCH_ERROR获取失败 SOURCE_UNAVAILABLE来源不可用)';
comment on column risk_decision_feature.required_flag is '必要变量标志(Y是 N否)';
comment on column risk_decision_feature.sensitive_level is '密级(PUBLIC INTERNAL SENSITIVE HIGH_SENSITIVE)';
comment on column risk_decision_feature.encryption_flag is '加密标志(Y是 N否)';
comment on column risk_decision_feature.create_dept is '创建部门';
comment on column risk_decision_feature.create_by is '创建者';
comment on column risk_decision_feature.create_time is '创建时间(毫秒)';
comment on column risk_decision_feature.update_by is '更新者';
comment on column risk_decision_feature.update_time is '更新时间(毫秒)';
comment on column risk_decision_feature.remark is '备注';
comment on column risk_decision_feature.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 6、风险决策模型调用表
-- ----------------------------
create table if not exists risk_decision_model
(
    decision_model_id           int8             not null,
    decision_id                 int8             not null,
    node_record_id              int8,
    attempt_no                  int4             not null,
    call_seq                    int4             not null,
    model_id                    int8             not null,
    model_version_id            int8             not null,
    model_code                  varchar(64)      not null,
    model_version               varchar(32)      not null,
    artifact_uri                varchar(500)     not null,
    artifact_hash               varchar(64)      not null,
    engine_version              varchar(32)      not null,
    input_summary               text,
    input_uri                   varchar(500)     default ''::varchar,
    input_hash                  varchar(64)      default ''::varchar,
    encryption_flag             char             default 'N'::bpchar,
    sensitive_level             varchar(16)      default 'INTERNAL'::varchar,
    output_data                 text,
    score                       numeric(18,6),
    risk_level                  varchar(16)      default ''::varchar,
    model_status                varchar(16)      default 'PENDING'::varchar,
    reason_code                 varchar(64)      default ''::varchar,
    error_msg                   varchar(1000)    default ''::varchar,
    start_time                  timestamp(3),
    end_time                    timestamp(3),
    cost_time                   int8             default 0,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_decision_model_pk primary key (decision_model_id)
);
create unique index uk_risk_decision_model_call ON risk_decision_model (decision_id, attempt_no, call_seq);
create index idx_risk_decision_model_version ON risk_decision_model (model_version_id, model_status);
create index idx_risk_decision_model_decision ON risk_decision_model (decision_id, model_code);
comment on table risk_decision_model is '风险决策模型调用表';
comment on column risk_decision_model.decision_model_id is '模型调用记录ID';
comment on column risk_decision_model.decision_id is '决策ID';
comment on column risk_decision_model.node_record_id is '节点执行记录ID';
comment on column risk_decision_model.attempt_no is '技术尝试序号';
comment on column risk_decision_model.call_seq is '模型调用顺序';
comment on column risk_decision_model.model_id is '模型ID';
comment on column risk_decision_model.model_version_id is '模型版本ID';
comment on column risk_decision_model.model_code is '模型编码';
comment on column risk_decision_model.model_version is '模型版本';
comment on column risk_decision_model.artifact_uri is '本次使用的模型制品URI';
comment on column risk_decision_model.artifact_hash is '本次使用的制品SHA-256哈希';
comment on column risk_decision_model.engine_version is '模型执行引擎版本';
comment on column risk_decision_model.input_summary is '必要输入摘要(JSON)';
comment on column risk_decision_model.input_uri is '完整加密输入快照URI';
comment on column risk_decision_model.input_hash is '输入快照SHA-256哈希';
comment on column risk_decision_model.encryption_flag is '输入加密标志(Y是 N否)';
comment on column risk_decision_model.sensitive_level is '输入密级(PUBLIC INTERNAL SENSITIVE HIGH_SENSITIVE)';
comment on column risk_decision_model.output_data is '模型输出(JSON)';
comment on column risk_decision_model.score is '模型评分';
comment on column risk_decision_model.risk_level is '模型风险等级(LOW MEDIUM HIGH CRITICAL)';
comment on column risk_decision_model.model_status is '调用状态(PENDING待调用 RUNNING执行中 SUCCESS成功 FAIL失败 TIMEOUT超时 SKIP跳过)';
comment on column risk_decision_model.reason_code is '模型原因码';
comment on column risk_decision_model.error_msg is '调用错误信息';
comment on column risk_decision_model.start_time is '开始时间(毫秒)';
comment on column risk_decision_model.end_time is '结束时间(毫秒)';
comment on column risk_decision_model.cost_time is '调用耗时(毫秒)';
comment on column risk_decision_model.create_dept is '创建部门';
comment on column risk_decision_model.create_by is '创建者';
comment on column risk_decision_model.create_time is '创建时间(毫秒)';
comment on column risk_decision_model.update_by is '更新者';
comment on column risk_decision_model.update_time is '更新时间(毫秒)';
comment on column risk_decision_model.remark is '备注';
comment on column risk_decision_model.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 7、风险策略表
-- ----------------------------
create table if not exists risk_strategy
(
    strategy_id                 int8             not null,
    strategy_code               varchar(64)      not null,
    strategy_name               varchar(128)     not null,
    scene_code                  varchar(32)      not null,
    strategy_type               varchar(32)      not null,
    current_version             varchar(32)      default ''::varchar,
    current_release_id          int8,
    owner_id                    int8,
    strategy_status             varchar(16)      default 'DRAFT'::varchar,
    description                 varchar(1000)    default ''::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_strategy_pk primary key (strategy_id)
);
create unique index uk_risk_strategy_code ON risk_strategy (strategy_code);
create index idx_risk_strategy_scene ON risk_strategy (scene_code, strategy_status);
comment on table risk_strategy is '风险策略表';
comment on column risk_strategy.strategy_id is '策略ID';
comment on column risk_strategy.strategy_code is '策略编码(唯一且不复用)';
comment on column risk_strategy.strategy_name is '策略名称';
comment on column risk_strategy.scene_code is '适用场景(CREDIT LOAN LIMIT_ADJUST POSTLOAN)';
comment on column risk_strategy.strategy_type is '策略类型(RULE_SET规则集 DECISION_TABLE决策表 DECISION_TREE决策树 DAG策略图)';
comment on column risk_strategy.current_version is '当前冠军版本';
comment on column risk_strategy.current_release_id is '当前生效发布ID';
comment on column risk_strategy.owner_id is '负责人用户ID';
comment on column risk_strategy.strategy_status is '策略状态(DRAFT草稿 ENABLED启用 DISABLED停用 ARCHIVED归档)';
comment on column risk_strategy.description is '策略说明';
comment on column risk_strategy.create_dept is '创建部门';
comment on column risk_strategy.create_by is '创建者';
comment on column risk_strategy.create_time is '创建时间(毫秒)';
comment on column risk_strategy.update_by is '更新者';
comment on column risk_strategy.update_time is '更新时间(毫秒)';
comment on column risk_strategy.remark is '备注';
comment on column risk_strategy.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 8、风险策略版本表
-- ----------------------------
create table if not exists risk_strategy_version
(
    strategy_version_id         int8             not null,
    strategy_id                 int8             not null,
    version_no                  varchar(32)      not null,
    version_status              varchar(32)      default 'DRAFT'::varchar,
    definition_json             text,
    artifact_uri                varchar(500)     default ''::varchar,
    artifact_hash               varchar(64)      default ''::varchar,
    engine_version              varchar(32)      not null,
    variable_set_id             int8,
    variable_set_version        varchar(32)      default ''::varchar,
    static_check_status         varchar(16)      default 'NOT_RUN'::varchar,
    dependency_check_status     varchar(16)      default 'NOT_RUN'::varchar,
    regression_status           varchar(16)      default 'NOT_RUN'::varchar,
    regression_report_uri       varchar(500)     default ''::varchar,
    regression_report_hash      varchar(64)      default ''::varchar,
    diff_summary                text,
    change_summary              varchar(1000)    default ''::varchar,
    published_time              timestamp(3),
    retired_time                timestamp(3),
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_strategy_version_pk primary key (strategy_version_id)
);
create unique index uk_risk_strategy_version ON risk_strategy_version (strategy_id, version_no);
create index idx_risk_strategy_version_status ON risk_strategy_version (version_status, published_time);
create index idx_risk_strategy_version_hash ON risk_strategy_version (artifact_hash);
comment on table risk_strategy_version is '风险策略版本表';
comment on column risk_strategy_version.strategy_version_id is '策略版本ID';
comment on column risk_strategy_version.strategy_id is '策略ID';
comment on column risk_strategy_version.version_no is '策略版本号';
comment on column risk_strategy_version.version_status is '版本状态(DRAFT草稿 VALIDATING验证中 PENDING_APPROVAL待审批 APPROVED已批准 PUBLISHED已发布 RETIRED退役 REJECTED已驳回)';
comment on column risk_strategy_version.definition_json is '不可变策略DAG及结构化规则定义(JSON)';
comment on column risk_strategy_version.artifact_uri is '编译制品URI';
comment on column risk_strategy_version.artifact_hash is '编译制品SHA-256哈希';
comment on column risk_strategy_version.engine_version is '兼容引擎版本';
comment on column risk_strategy_version.variable_set_id is '变量集ID';
comment on column risk_strategy_version.variable_set_version is '变量集版本';
comment on column risk_strategy_version.static_check_status is '静态校验状态(NOT_RUN未执行 PASSED通过 FAILED失败)';
comment on column risk_strategy_version.dependency_check_status is '依赖校验状态(NOT_RUN未执行 PASSED通过 FAILED失败)';
comment on column risk_strategy_version.regression_status is '历史样本回归状态(NOT_RUN未执行 PASSED通过 FAILED失败)';
comment on column risk_strategy_version.regression_report_uri is '回归报告URI';
comment on column risk_strategy_version.regression_report_hash is '回归报告SHA-256哈希';
comment on column risk_strategy_version.diff_summary is '回归差异及批准范围(JSON)';
comment on column risk_strategy_version.change_summary is '版本变更说明';
comment on column risk_strategy_version.published_time is '首次发布时间(毫秒)';
comment on column risk_strategy_version.retired_time is '退役时间(毫秒)';
comment on column risk_strategy_version.create_dept is '创建部门';
comment on column risk_strategy_version.create_by is '创建者';
comment on column risk_strategy_version.create_time is '创建时间(毫秒)';
comment on column risk_strategy_version.update_by is '更新者';
comment on column risk_strategy_version.update_time is '更新时间(毫秒)';
comment on column risk_strategy_version.remark is '备注';
comment on column risk_strategy_version.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 9、风险策略节点表
-- ----------------------------
create table if not exists risk_strategy_node
(
    strategy_node_id            int8             not null,
    strategy_version_id         int8             not null,
    node_code                   varchar(64)      not null,
    node_name                   varchar(128)     not null,
    node_type                   varchar(32)      not null,
    node_seq                    int4             default 0,
    upstream_codes              varchar(2000)    default ''::varchar,
    route_condition             text,
    config_json                 text,
    output_config               text,
    rule_artifact_hash          varchar(64)      default ''::varchar,
    node_status                 varchar(16)      default 'ENABLED'::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_strategy_node_pk primary key (strategy_node_id)
);
create unique index uk_risk_strategy_node ON risk_strategy_node (strategy_version_id, node_code);
create index idx_risk_strategy_node_seq ON risk_strategy_node (strategy_version_id, node_seq);
comment on table risk_strategy_node is '风险策略节点表';
comment on column risk_strategy_node.strategy_node_id is '策略节点ID';
comment on column risk_strategy_node.strategy_version_id is '策略版本ID';
comment on column risk_strategy_node.node_code is '节点编码';
comment on column risk_strategy_node.node_name is '节点名称';
comment on column risk_strategy_node.node_type is '节点类型(RULE_SET DECISION_TABLE DECISION_TREE SCORECARD MODEL LIMIT PRICING SUB_STRATEGY)';
comment on column risk_strategy_node.node_seq is '拓扑排序序号';
comment on column risk_strategy_node.upstream_codes is '上游节点编码(JSON数组)';
comment on column risk_strategy_node.route_condition is '受约束的结构化路由条件(JSON)';
comment on column risk_strategy_node.config_json is '节点结构化配置及规则条件树(JSON)';
comment on column risk_strategy_node.output_config is '节点输出及动作配置(JSON)';
comment on column risk_strategy_node.rule_artifact_hash is '规则制品SHA-256哈希';
comment on column risk_strategy_node.node_status is '节点状态(ENABLED启用 DISABLED停用)';
comment on column risk_strategy_node.create_dept is '创建部门';
comment on column risk_strategy_node.create_by is '创建者';
comment on column risk_strategy_node.create_time is '创建时间(毫秒)';
comment on column risk_strategy_node.update_by is '更新者';
comment on column risk_strategy_node.update_time is '更新时间(毫秒)';
comment on column risk_strategy_node.remark is '备注';
comment on column risk_strategy_node.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 10、风险策略发布表
-- ----------------------------
create table if not exists risk_strategy_release
(
    release_id                  int8             not null,
    release_no                  varchar(64)      not null,
    strategy_id                 int8             not null,
    strategy_version_id         int8             not null,
    scene_code                  varchar(32)      not null,
    release_type                varchar(16)      default 'NEW'::varchar,
    release_mode                varchar(16)      default 'ONLINE'::varchar,
    previous_release_id         int8,
    rollback_target_version_id  int8,
    product_id                  int8,
    channel                     varchar(32)      default ''::varchar,
    customer_group              varchar(64)      default ''::varchar,
    traffic_rate                numeric(5,2)     default 100.00,
    route_rule_json             text,
    guardrail_json              text,
    approval_status             varchar(16)      default 'PENDING'::varchar,
    approver                    varchar(64)      default ''::varchar,
    approval_time               timestamp(3),
    approval_opinion            varchar(500)     default ''::varchar,
    release_status              varchar(16)      default 'PENDING'::varchar,
    effective_time              timestamp(3),
    expire_time                 timestamp(3),
    actual_start_time           timestamp(3),
    actual_end_time             timestamp(3),
    shadow_diff_summary         text,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_strategy_release_pk primary key (release_id)
);
create unique index uk_risk_strategy_release_no ON risk_strategy_release (release_no);
create index idx_risk_strategy_release_route ON risk_strategy_release (scene_code, release_status, effective_time);
create index idx_risk_strategy_release_version ON risk_strategy_release (strategy_version_id);
create index idx_risk_strategy_release_previous ON risk_strategy_release (previous_release_id);
comment on table risk_strategy_release is '风险策略发布表';
comment on column risk_strategy_release.release_id is '发布ID';
comment on column risk_strategy_release.release_no is '发布单号(唯一)';
comment on column risk_strategy_release.strategy_id is '策略ID';
comment on column risk_strategy_release.strategy_version_id is '目标策略版本ID';
comment on column risk_strategy_release.scene_code is '发布场景';
comment on column risk_strategy_release.release_type is '发布类型(NEW新发布 ROLLBACK回滚)';
comment on column risk_strategy_release.release_mode is '运行模式(ONLINE在线 SHADOW影子 GRAY灰度)';
comment on column risk_strategy_release.previous_release_id is '上一发布ID';
comment on column risk_strategy_release.rollback_target_version_id is '回滚目标有效版本ID';
comment on column risk_strategy_release.product_id is '灰度产品ID(空为全部)';
comment on column risk_strategy_release.channel is '灰度渠道(空为全部)';
comment on column risk_strategy_release.customer_group is '灰度客群(空为全部)';
comment on column risk_strategy_release.traffic_rate is '流量比例(0至100)';
comment on column risk_strategy_release.route_rule_json is '产品渠道客群及流量路由规则(JSON)';
comment on column risk_strategy_release.guardrail_json is '通过率错误率时延等护栏(JSON)';
comment on column risk_strategy_release.approval_status is '审批状态(PENDING待审批 APPROVED已批准 REJECTED已拒绝)';
comment on column risk_strategy_release.approver is '审批人';
comment on column risk_strategy_release.approval_time is '审批时间(毫秒)';
comment on column risk_strategy_release.approval_opinion is '审批意见';
comment on column risk_strategy_release.release_status is '发布状态(PENDING待生效 ACTIVE生效 PAUSED暂停 STOPPED停止 ROLLED_BACK已回滚 FINISHED结束)';
comment on column risk_strategy_release.effective_time is '计划生效时间(毫秒)';
comment on column risk_strategy_release.expire_time is '计划失效时间(毫秒)';
comment on column risk_strategy_release.actual_start_time is '实际开始时间(毫秒)';
comment on column risk_strategy_release.actual_end_time is '实际结束时间(毫秒)';
comment on column risk_strategy_release.shadow_diff_summary is '影子运行模拟结果和差异摘要(JSON)';
comment on column risk_strategy_release.create_dept is '创建部门';
comment on column risk_strategy_release.create_by is '创建者';
comment on column risk_strategy_release.create_time is '创建时间(毫秒)';
comment on column risk_strategy_release.update_by is '更新者';
comment on column risk_strategy_release.update_time is '更新时间(毫秒)';
comment on column risk_strategy_release.remark is '备注';
comment on column risk_strategy_release.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 11、风险冠军挑战者实验表
-- ----------------------------
create table if not exists risk_experiment
(
    experiment_id               int8             not null,
    experiment_code             varchar(64)      not null,
    experiment_name             varchar(128)     not null,
    subject_type                varchar(16)      not null,
    scene_code                  varchar(32)      not null,
    champion_id                 int8             not null,
    champion_version_id         int8             not null,
    challenger_id               int8             not null,
    challenger_version_id       int8             not null,
    product_id                  int8,
    channel                     varchar(32)      default ''::varchar,
    customer_group              varchar(64)      default ''::varchar,
    traffic_rate                numeric(5,2)     default 0.00,
    start_time                  timestamp(3),
    end_time                    timestamp(3),
    observation_days            int4             default 0,
    metric_definition_json      text,
    guardrail_json              text,
    sample_count                int8             default 0,
    mature_sample_count         int8             default 0,
    result_summary              text,
    experiment_status           varchar(32)      default 'DRAFT'::varchar,
    promotion_approver          varchar(64)      default ''::varchar,
    promotion_time              timestamp(3),
    promotion_opinion           varchar(500)     default ''::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_experiment_pk primary key (experiment_id)
);
create unique index uk_risk_experiment_code ON risk_experiment (experiment_code);
create index idx_risk_experiment_scope ON risk_experiment (scene_code, experiment_status, start_time);
create index idx_risk_experiment_champion ON risk_experiment (champion_version_id);
create index idx_risk_experiment_challenger ON risk_experiment (challenger_version_id);
comment on table risk_experiment is '风险冠军挑战者实验表';
comment on column risk_experiment.experiment_id is '实验ID';
comment on column risk_experiment.experiment_code is '实验编码(唯一)';
comment on column risk_experiment.experiment_name is '实验名称';
comment on column risk_experiment.subject_type is '实验对象类型(STRATEGY策略 MODEL模型)';
comment on column risk_experiment.scene_code is '实验场景';
comment on column risk_experiment.champion_id is '冠军策略或模型ID';
comment on column risk_experiment.champion_version_id is '冠军版本ID';
comment on column risk_experiment.challenger_id is '挑战者策略或模型ID';
comment on column risk_experiment.challenger_version_id is '挑战者版本ID';
comment on column risk_experiment.product_id is '实验产品ID';
comment on column risk_experiment.channel is '实验渠道';
comment on column risk_experiment.customer_group is '实验客群';
comment on column risk_experiment.traffic_rate is '挑战者流量比例(0至100)';
comment on column risk_experiment.start_time is '实验开始时间(毫秒)';
comment on column risk_experiment.end_time is '实验结束时间(毫秒)';
comment on column risk_experiment.observation_days is '观察期(天)';
comment on column risk_experiment.metric_definition_json is '成熟样本评价口径及晋级条件(JSON)';
comment on column risk_experiment.guardrail_json is '实验护栏(JSON)';
comment on column risk_experiment.sample_count is '实验样本数';
comment on column risk_experiment.mature_sample_count is '成熟样本数';
comment on column risk_experiment.result_summary is '实验结果摘要(JSON)';
comment on column risk_experiment.experiment_status is '实验状态(DRAFT草稿 RUNNING运行中 PAUSED暂停 PENDING_APPROVAL待晋级审批 PROMOTED已晋级 REJECTED晋级拒绝 FINISHED结束)';
comment on column risk_experiment.promotion_approver is '晋级审批人';
comment on column risk_experiment.promotion_time is '晋级审批时间(毫秒)';
comment on column risk_experiment.promotion_opinion is '晋级审批意见';
comment on column risk_experiment.create_dept is '创建部门';
comment on column risk_experiment.create_by is '创建者';
comment on column risk_experiment.create_time is '创建时间(毫秒)';
comment on column risk_experiment.update_by is '更新者';
comment on column risk_experiment.update_time is '更新时间(毫秒)';
comment on column risk_experiment.remark is '备注';
comment on column risk_experiment.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 12、风险变量定义表
-- ----------------------------
create table if not exists risk_variable
(
    variable_id                 int8             not null,
    variable_code               varchar(64)      not null,
    variable_name               varchar(128)     not null,
    business_definition         varchar(1000)    not null,
    data_type                   varchar(16)      not null,
    numeric_precision           int4,
    numeric_scale               int4,
    unit                        varchar(32)      default ''::varchar,
    source_type                 varchar(16)      not null,
    source_code                 varchar(64)      default ''::varchar,
    owner_id                    int8,
    sensitive_level             varchar(16)      default 'INTERNAL'::varchar,
    current_version             varchar(32)      default ''::varchar,
    variable_status             varchar(16)      default 'DRAFT'::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_variable_pk primary key (variable_id)
);
create unique index uk_risk_variable_code ON risk_variable (variable_code);
create index idx_risk_variable_source ON risk_variable (source_type, source_code);
create index idx_risk_variable_status ON risk_variable (variable_status);
comment on table risk_variable is '风险变量定义表';
comment on column risk_variable.variable_id is '变量ID';
comment on column risk_variable.variable_code is '变量编码(唯一且不复用)';
comment on column risk_variable.variable_name is '变量名称';
comment on column risk_variable.business_definition is '业务定义';
comment on column risk_variable.data_type is '数据类型(STRING NUMBER BOOLEAN DATETIME JSON)';
comment on column risk_variable.numeric_precision is '数值总精度';
comment on column risk_variable.numeric_scale is '数值小数位';
comment on column risk_variable.unit is '计量单位';
comment on column risk_variable.source_type is '来源类型(CONTEXT DERIVED EXTERNAL REDIS OFFLINE MODEL)';
comment on column risk_variable.source_code is '默认来源编码';
comment on column risk_variable.owner_id is '责任人用户ID';
comment on column risk_variable.sensitive_level is '密级(PUBLIC INTERNAL SENSITIVE HIGH_SENSITIVE)';
comment on column risk_variable.current_version is '当前已发布版本';
comment on column risk_variable.variable_status is '变量状态(DRAFT草稿 ENABLED启用 DISABLED停用 DEPRECATED废弃)';
comment on column risk_variable.create_dept is '创建部门';
comment on column risk_variable.create_by is '创建者';
comment on column risk_variable.create_time is '创建时间(毫秒)';
comment on column risk_variable.update_by is '更新者';
comment on column risk_variable.update_time is '更新时间(毫秒)';
comment on column risk_variable.remark is '备注';
comment on column risk_variable.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 13、风险变量版本表
-- ----------------------------
create table if not exists risk_variable_version
(
    variable_version_id         int8             not null,
    variable_id                 int8             not null,
    version_no                  varchar(32)      not null,
    source_type                 varchar(16)      not null,
    source_code                 varchar(64)      default ''::varchar,
    data_type                   varchar(16)      not null,
    numeric_precision           int4,
    numeric_scale               int4,
    calc_logic                  text,
    window_type                 varchar(32)      default 'NONE'::varchar,
    window_value                int4             default 0,
    window_unit                 varchar(16)      default 'NONE'::varchar,
    engine_version              varchar(32)      not null,
    online_impl_hash            varchar(64)      default ''::varchar,
    offline_impl_hash           varchar(64)      default ''::varchar,
    consistency_tolerance       numeric(18,6)    default 0.000000,
    null_rate_threshold         numeric(10,6),
    freshness_threshold_ms      int8,
    drift_threshold             numeric(18,6),
    missing_policy              varchar(32)      default 'WAIT'::varchar,
    default_value               varchar(500)     default null::varchar,
    version_status              varchar(32)      default 'DRAFT'::varchar,
    validation_status           varchar(16)      default 'NOT_RUN'::varchar,
    validation_report           text,
    effective_time              timestamp(3),
    expire_time                 timestamp(3),
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_variable_version_pk primary key (variable_version_id)
);
create unique index uk_risk_variable_version ON risk_variable_version (variable_id, version_no);
create index idx_risk_variable_version_status ON risk_variable_version (version_status, validation_status);
create index idx_risk_variable_version_source ON risk_variable_version (source_type, source_code);
comment on table risk_variable_version is '风险变量版本表';
comment on column risk_variable_version.variable_version_id is '变量版本ID';
comment on column risk_variable_version.variable_id is '变量ID';
comment on column risk_variable_version.version_no is '变量版本号';
comment on column risk_variable_version.source_type is '来源类型(CONTEXT DERIVED EXTERNAL REDIS OFFLINE MODEL)';
comment on column risk_variable_version.source_code is '来源编码';
comment on column risk_variable_version.data_type is '数据类型(STRING NUMBER BOOLEAN DATETIME JSON)';
comment on column risk_variable_version.numeric_precision is '数值总精度';
comment on column risk_variable_version.numeric_scale is '数值小数位';
comment on column risk_variable_version.calc_logic is '受约束的计算口径及表达式(JSON,非SQL或脚本)';
comment on column risk_variable_version.window_type is '统计窗口类型(NONE无 FIXED固定 SLIDING滑动)';
comment on column risk_variable_version.window_value is '统计窗口长度';
comment on column risk_variable_version.window_unit is '窗口单位(NONE无 DAY天 HOUR小时 MINUTE分钟)';
comment on column risk_variable_version.engine_version is '计算引擎版本';
comment on column risk_variable_version.online_impl_hash is '在线实现SHA-256哈希';
comment on column risk_variable_version.offline_impl_hash is '离线实现SHA-256哈希';
comment on column risk_variable_version.consistency_tolerance is '离在线允许误差';
comment on column risk_variable_version.null_rate_threshold is '空值率护栏(小数)';
comment on column risk_variable_version.freshness_threshold_ms is '数据新鲜度护栏(毫秒)';
comment on column risk_variable_version.drift_threshold is '分布漂移护栏';
comment on column risk_variable_version.missing_policy is '批准的缺失路径(WAIT挂起 MANUAL转人工 DEGRADE降级 DEFAULT默认值 FAIL失败)';
comment on column risk_variable_version.default_value is '批准的缺失默认值(空表示不补零)';
comment on column risk_variable_version.version_status is '版本状态(DRAFT草稿 VALIDATING验证中 APPROVED已批准 PUBLISHED已发布 RETIRED退役 REJECTED已驳回)';
comment on column risk_variable_version.validation_status is '离在线及时点验证状态(NOT_RUN未执行 PASSED通过 FAILED失败)';
comment on column risk_variable_version.validation_report is '一致性空值率新鲜度漂移验证报告(JSON)';
comment on column risk_variable_version.effective_time is '生效时间(毫秒)';
comment on column risk_variable_version.expire_time is '失效时间(毫秒)';
comment on column risk_variable_version.create_dept is '创建部门';
comment on column risk_variable_version.create_by is '创建者';
comment on column risk_variable_version.create_time is '创建时间(毫秒)';
comment on column risk_variable_version.update_by is '更新者';
comment on column risk_variable_version.update_time is '更新时间(毫秒)';
comment on column risk_variable_version.remark is '备注';
comment on column risk_variable_version.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 14、风险变量血缘表
-- ----------------------------
create table if not exists risk_variable_lineage
(
    lineage_id                  int8             not null,
    variable_version_id         int8             not null,
    source_type                 varchar(32)      not null,
    source_id                   int8,
    source_code                 varchar(64)      not null,
    source_version              varchar(32)      default ''::varchar,
    target_type                 varchar(32)      not null,
    target_id                   int8,
    target_code                 varchar(64)      not null,
    target_version              varchar(32)      default ''::varchar,
    relation_type               varchar(16)      default 'INPUT'::varchar,
    dependency_path             text,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_variable_lineage_pk primary key (lineage_id)
);
create unique index uk_risk_variable_lineage ON risk_variable_lineage (source_type, source_code, source_version, target_type, target_code, target_version);
create index idx_risk_variable_lineage_version ON risk_variable_lineage (variable_version_id);
create index idx_risk_variable_lineage_target ON risk_variable_lineage (target_type, target_id);
comment on table risk_variable_lineage is '风险变量血缘表';
comment on column risk_variable_lineage.lineage_id is '血缘ID';
comment on column risk_variable_lineage.variable_version_id is '所属变量版本ID';
comment on column risk_variable_lineage.source_type is '上游类型(DATASOURCE数据源 VARIABLE变量 MODEL模型)';
comment on column risk_variable_lineage.source_id is '上游对象ID';
comment on column risk_variable_lineage.source_code is '上游对象编码';
comment on column risk_variable_lineage.source_version is '上游版本';
comment on column risk_variable_lineage.target_type is '下游类型(VARIABLE变量 STRATEGY策略 MODEL模型 VARIABLE_SET变量集)';
comment on column risk_variable_lineage.target_id is '下游对象ID';
comment on column risk_variable_lineage.target_code is '下游对象编码';
comment on column risk_variable_lineage.target_version is '下游版本';
comment on column risk_variable_lineage.relation_type is '关系类型(INPUT输入 DERIVE派生 TRAIN训练 REFERENCE引用)';
comment on column risk_variable_lineage.dependency_path is '依赖路径或循环路径(JSON)';
comment on column risk_variable_lineage.create_dept is '创建部门';
comment on column risk_variable_lineage.create_by is '创建者';
comment on column risk_variable_lineage.create_time is '创建时间(毫秒)';
comment on column risk_variable_lineage.update_by is '更新者';
comment on column risk_variable_lineage.update_time is '更新时间(毫秒)';
comment on column risk_variable_lineage.remark is '备注';
comment on column risk_variable_lineage.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 15、风险变量集表
-- ----------------------------
create table if not exists risk_variable_set
(
    variable_set_id             int8             not null,
    set_code                    varchar(64)      not null,
    set_name                    varchar(128)     not null,
    version_no                  varchar(32)      not null,
    purpose                     varchar(16)      not null,
    owner_id                    int8,
    version_status              varchar(16)      default 'DRAFT'::varchar,
    artifact_hash               varchar(64)      default ''::varchar,
    description                 varchar(1000)    default ''::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_variable_set_pk primary key (variable_set_id)
);
create unique index uk_risk_variable_set_version ON risk_variable_set (set_code, version_no);
create index idx_risk_variable_set_status ON risk_variable_set (purpose, version_status);
comment on table risk_variable_set is '风险变量集表';
comment on column risk_variable_set.variable_set_id is '变量集ID';
comment on column risk_variable_set.set_code is '变量集编码';
comment on column risk_variable_set.set_name is '变量集名称';
comment on column risk_variable_set.version_no is '变量集版本号';
comment on column risk_variable_set.purpose is '用途(RULE规则 STRATEGY策略 MODEL模型)';
comment on column risk_variable_set.owner_id is '负责人用户ID';
comment on column risk_variable_set.version_status is '版本状态(DRAFT草稿 APPROVED已批准 PUBLISHED已发布 RETIRED退役)';
comment on column risk_variable_set.artifact_hash is '冻结变量集SHA-256哈希';
comment on column risk_variable_set.description is '变量集说明';
comment on column risk_variable_set.create_dept is '创建部门';
comment on column risk_variable_set.create_by is '创建者';
comment on column risk_variable_set.create_time is '创建时间(毫秒)';
comment on column risk_variable_set.update_by is '更新者';
comment on column risk_variable_set.update_time is '更新时间(毫秒)';
comment on column risk_variable_set.remark is '备注';
comment on column risk_variable_set.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 16、风险变量集明细表
-- ----------------------------
create table if not exists risk_variable_set_item
(
    item_id                     int8             not null,
    variable_set_id             int8             not null,
    variable_id                 int8             not null,
    variable_version_id         int8             not null,
    variable_code               varchar(64)      not null,
    variable_version            varchar(32)      not null,
    alias_name                  varchar(64)      default ''::varchar,
    sort_no                     int4             default 0,
    required_flag               char             default 'N'::bpchar,
    missing_policy              varchar(32)      default ''::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_variable_set_item_pk primary key (item_id)
);
create unique index uk_risk_variable_set_item ON risk_variable_set_item (variable_set_id, variable_code);
create index idx_risk_variable_set_item_version ON risk_variable_set_item (variable_version_id);
create index idx_risk_variable_set_item_variable ON risk_variable_set_item (variable_id);
comment on table risk_variable_set_item is '风险变量集明细表';
comment on column risk_variable_set_item.item_id is '变量集明细ID';
comment on column risk_variable_set_item.variable_set_id is '变量集ID';
comment on column risk_variable_set_item.variable_id is '变量ID';
comment on column risk_variable_set_item.variable_version_id is '固定的变量版本ID';
comment on column risk_variable_set_item.variable_code is '变量编码';
comment on column risk_variable_set_item.variable_version is '固定的变量版本';
comment on column risk_variable_set_item.alias_name is '在规则或模型中的别名';
comment on column risk_variable_set_item.sort_no is '排序号';
comment on column risk_variable_set_item.required_flag is '必要变量标志(Y是 N否)';
comment on column risk_variable_set_item.missing_policy is '覆盖变量默认缺失路径(WAIT MANUAL DEGRADE DEFAULT FAIL,空为继承)';
comment on column risk_variable_set_item.create_dept is '创建部门';
comment on column risk_variable_set_item.create_by is '创建者';
comment on column risk_variable_set_item.create_time is '创建时间(毫秒)';
comment on column risk_variable_set_item.update_by is '更新者';
comment on column risk_variable_set_item.update_time is '更新时间(毫秒)';
comment on column risk_variable_set_item.remark is '备注';
comment on column risk_variable_set_item.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 17、风险离线变量值表
-- ----------------------------
create table if not exists risk_variable_offline_value
(
    offline_value_id            int8             not null,
    variable_id                 int8             not null,
    variable_version_id         int8             not null,
    variable_code               varchar(64)      not null,
    variable_version            varchar(32)      not null,
    subject_type                varchar(32)      not null,
    subject_key                 varchar(128)     not null,
    batch_no                    varchar(64)      not null,
    data_version                varchar(64)      not null,
    buffer_slot                 char             not null,
    value_string                text,
    value_number                numeric(38,10),
    value_bool                  char             default null::bpchar,
    value_time                  timestamp(3),
    event_time                  timestamp(3)     not null,
    available_time              timestamp(3)     not null,
    calculate_time              timestamp(3),
    quality_status              varchar(32)      default 'NORMAL'::varchar,
    missing_reason              varchar(32)      default 'NONE'::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_variable_offline_value_pk primary key (offline_value_id)
);
create unique index uk_risk_offline_value ON risk_variable_offline_value (variable_code, variable_version, subject_type, subject_key, data_version);
create index idx_risk_offline_value_subject ON risk_variable_offline_value (subject_type, subject_key, event_time);
create index idx_risk_offline_value_batch ON risk_variable_offline_value (batch_no, buffer_slot);
create index idx_risk_offline_value_available ON risk_variable_offline_value (available_time);
comment on table risk_variable_offline_value is '风险离线变量值表';
comment on column risk_variable_offline_value.offline_value_id is '离线变量值ID';
comment on column risk_variable_offline_value.variable_id is '变量ID';
comment on column risk_variable_offline_value.variable_version_id is '变量版本ID';
comment on column risk_variable_offline_value.variable_code is '变量编码';
comment on column risk_variable_offline_value.variable_version is '变量版本';
comment on column risk_variable_offline_value.subject_type is '主体类型(CUSTOMER客户 DEVICE设备 LOAN借据 ACCOUNT账户)';
comment on column risk_variable_offline_value.subject_key is '主体键或不可逆哈希';
comment on column risk_variable_offline_value.batch_no is '离线批次数号';
comment on column risk_variable_offline_value.data_version is '完整离线数据版本';
comment on column risk_variable_offline_value.buffer_slot is '双Buffer槽位(A槽 B槽)';
comment on column risk_variable_offline_value.value_string is '字符串或加密值';
comment on column risk_variable_offline_value.value_number is '数值(含真实零值)';
comment on column risk_variable_offline_value.value_bool is '布尔值(Y真 N假)';
comment on column risk_variable_offline_value.value_time is '时间值(毫秒)';
comment on column risk_variable_offline_value.event_time is '业务发生时间(毫秒)';
comment on column risk_variable_offline_value.available_time is '数据可用时间(毫秒)';
comment on column risk_variable_offline_value.calculate_time is '计算时间(毫秒)';
comment on column risk_variable_offline_value.quality_status is '质量状态(NORMAL ZERO MISSING NOT_APPLICABLE UNAUTHORIZED FETCH_FAILED STALE INVALID)';
comment on column risk_variable_offline_value.missing_reason is '缺失原因(NONE NOT_COLLECTED NO_AUTH NOT_APPLICABLE TIMEOUT FETCH_ERROR SOURCE_UNAVAILABLE)';
comment on column risk_variable_offline_value.create_dept is '创建部门';
comment on column risk_variable_offline_value.create_by is '创建者';
comment on column risk_variable_offline_value.create_time is '创建时间(毫秒)';
comment on column risk_variable_offline_value.update_by is '更新者';
comment on column risk_variable_offline_value.update_time is '更新时间(毫秒)';
comment on column risk_variable_offline_value.remark is '备注';
comment on column risk_variable_offline_value.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 18、风险名单记录表
-- ----------------------------
create table if not exists risk_list_entry
(
    entry_id                    int8             not null,
    list_type                   varchar(16)      not null,
    subject_type                varchar(32)      not null,
    subject_value               varchar(500)     default ''::varchar,
    subject_hash                varchar(64)      not null,
    source_type                 varchar(32)      not null,
    source_code                 varchar(64)      default ''::varchar,
    source_record_id            varchar(64)      default ''::varchar,
    reason_code                 varchar(64)      not null,
    reason                      varchar(500)     default ''::varchar,
    list_version                varchar(32)      not null,
    strategy_action             varchar(16)      default 'MANUAL'::varchar,
    effective_time              timestamp(3)     not null,
    expire_time                 timestamp(3),
    entry_status                varchar(16)      default 'ACTIVE'::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_list_entry_pk primary key (entry_id)
);
create unique index uk_risk_list_entry_version ON risk_list_entry (list_type, subject_type, subject_hash, list_version);
create index idx_risk_list_entry_lookup ON risk_list_entry (subject_type, subject_hash, entry_status, effective_time, expire_time);
create index idx_risk_list_entry_type ON risk_list_entry (list_type, entry_status);
create index idx_risk_list_entry_source ON risk_list_entry (source_type, source_record_id);
comment on table risk_list_entry is '风险名单记录表';
comment on column risk_list_entry.entry_id is '名单记录ID';
comment on column risk_list_entry.list_type is '名单类型(BLACK黑名单 WHITE白名单 GRAY灰名单)';
comment on column risk_list_entry.subject_type is '对象类型(CUSTOMER客户 DEVICE设备 PHONE手机号 DOCUMENT证件 IP地址 BANK_ACCOUNT银行账户)';
comment on column risk_list_entry.subject_value is '加密对象值(展示时按权限脱敏)';
comment on column risk_list_entry.subject_hash is '对象检索哈希(HMAC-SHA256)';
comment on column risk_list_entry.source_type is '来源类型(MANUAL人工 EXTERNAL外部 STRATEGY策略 REGULATORY监管)';
comment on column risk_list_entry.source_code is '来源编码';
comment on column risk_list_entry.source_record_id is '来源记录ID';
comment on column risk_list_entry.reason_code is '名单原因码';
comment on column risk_list_entry.reason is '名单原因说明';
comment on column risk_list_entry.list_version is '名单数据版本';
comment on column risk_list_entry.strategy_action is '绑定策略动作(PASS通过 REJECT拒绝 MANUAL人工 NONE仅记录)';
comment on column risk_list_entry.effective_time is '生效时间(毫秒)';
comment on column risk_list_entry.expire_time is '失效时间(毫秒)';
comment on column risk_list_entry.entry_status is '记录状态(ACTIVE有效 INACTIVE停用 EXPIRED失效)';
comment on column risk_list_entry.create_dept is '创建部门';
comment on column risk_list_entry.create_by is '创建者';
comment on column risk_list_entry.create_time is '创建时间(毫秒)';
comment on column risk_list_entry.update_by is '更新者';
comment on column risk_list_entry.update_time is '更新时间(毫秒)';
comment on column risk_list_entry.remark is '备注';
comment on column risk_list_entry.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 19、风险数据源调用日志表
-- ----------------------------
create table if not exists risk_datasource_log
(
    log_id                      int8             not null,
    decision_id                 int8,
    feature_id                  int8,
    datasource_code             varchar(64)      not null,
    provider_code               varchar(64)      not null,
    datasource_request_id       varchar(64)      not null,
    attempt_no                  int4             default 0,
    auth_id                     int8,
    auth_purpose                varchar(64)      default ''::varchar,
    auth_scope                  varchar(500)     default ''::varchar,
    auth_status                 varchar(16)      not null,
    called_flag                 char             default 'N'::bpchar,
    request_hash                varchar(64)      not null,
    request_summary             text,
    data_event_time             timestamp(3),
    data_available_time         timestamp(3),
    response_status             varchar(32)      default 'NOT_CALLED'::varchar,
    http_status                 int4,
    response_hash               varchar(64)      default ''::varchar,
    response_uri                varchar(500)     default ''::varchar,
    degrade_code                varchar(64)      default ''::varchar,
    degrade_reason              varchar(500)     default ''::varchar,
    error_code                  varchar(64)      default ''::varchar,
    error_msg                   varchar(1000)    default ''::varchar,
    fee_amount                  numeric(18,6)    default 0.000000,
    currency                    char(3)          default 'MXN'::bpchar,
    start_time                  timestamp(3),
    end_time                    timestamp(3),
    cost_time                   int8             default 0,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_datasource_log_pk primary key (log_id)
);
create unique index uk_risk_datasource_request ON risk_datasource_log (provider_code, datasource_request_id);
create index idx_risk_datasource_decision ON risk_datasource_log (decision_id, create_time);
create index idx_risk_datasource_auth ON risk_datasource_log (auth_id, auth_status);
create index idx_risk_datasource_status ON risk_datasource_log (datasource_code, response_status, create_time);
comment on table risk_datasource_log is '风险数据源调用日志表';
comment on column risk_datasource_log.log_id is '调用日志ID';
comment on column risk_datasource_log.decision_id is '决策ID';
comment on column risk_datasource_log.feature_id is '变量快照ID';
comment on column risk_datasource_log.datasource_code is '数据源编码';
comment on column risk_datasource_log.provider_code is '供应商编码';
comment on column risk_datasource_log.datasource_request_id is '数据源请求编号';
comment on column risk_datasource_log.attempt_no is '技术尝试序号';
comment on column risk_datasource_log.auth_id is '授权记录ID';
comment on column risk_datasource_log.auth_purpose is '授权目的';
comment on column risk_datasource_log.auth_scope is '授权数据范围(JSON)';
comment on column risk_datasource_log.auth_status is '授权状态(AUTHORIZED已授权 MISSING缺失 EXPIRED过期 INSUFFICIENT范围不足)';
comment on column risk_datasource_log.called_flag is '是否实际发起外部调用(Y是 N否)';
comment on column risk_datasource_log.request_hash is '请求摘要SHA-256哈希';
comment on column risk_datasource_log.request_summary is '脱敏请求摘要(JSON)';
comment on column risk_datasource_log.data_event_time is '数据业务时点(毫秒)';
comment on column risk_datasource_log.data_available_time is '数据可用时点(毫秒)';
comment on column risk_datasource_log.response_status is '响应状态(NOT_CALLED未调用 SUCCESS成功 TIMEOUT超时 FAIL失败 CIRCUIT_OPEN熔断 BLOCKED授权阻止)';
comment on column risk_datasource_log.http_status is 'HTTP状态码';
comment on column risk_datasource_log.response_hash is '响应SHA-256哈希';
comment on column risk_datasource_log.response_uri is '加密完整响应URI';
comment on column risk_datasource_log.degrade_code is '降级编码';
comment on column risk_datasource_log.degrade_reason is '降级原因';
comment on column risk_datasource_log.error_code is '错误码';
comment on column risk_datasource_log.error_msg is '错误信息';
comment on column risk_datasource_log.fee_amount is '本次调用费用';
comment on column risk_datasource_log.currency is '费用币种';
comment on column risk_datasource_log.start_time is '调用开始时间(毫秒)';
comment on column risk_datasource_log.end_time is '调用结束时间(毫秒)';
comment on column risk_datasource_log.cost_time is '调用耗时(毫秒)';
comment on column risk_datasource_log.create_dept is '创建部门';
comment on column risk_datasource_log.create_by is '创建者';
comment on column risk_datasource_log.create_time is '创建时间(毫秒)';
comment on column risk_datasource_log.update_by is '更新者';
comment on column risk_datasource_log.update_time is '更新时间(毫秒)';
comment on column risk_datasource_log.remark is '备注';
comment on column risk_datasource_log.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 20、风险人工复审任务表
-- ----------------------------
create table if not exists risk_review_task
(
    review_task_id              int8             not null,
    task_no                     varchar(64)      not null,
    decision_id                 int8             not null,
    biz_type                    varchar(32)      default ''::varchar,
    biz_id                      int8,
    customer_id                 int8             not null,
    product_id                  int8,
    apply_amount                numeric(18,2),
    currency                    char(3)          default 'MXN'::bpchar,
    risk_level                  varchar(16)      default ''::varchar,
    machine_result              varchar(32)      not null,
    machine_reason_codes        varchar(2000)    default ''::varchar,
    final_result                varchar(32)      default ''::varchar,
    review_type                 varchar(32)      default 'MANUAL'::varchar,
    task_status                 varchar(32)      default 'PENDING'::varchar,
    priority                    varchar(16)      default 'NORMAL'::varchar,
    skill_code                  varchar(64)      default ''::varchar,
    assignee_id                 int8,
    assignee_name               varchar(64)      default ''::varchar,
    first_reviewer_id           int8,
    second_reviewer_id          int8,
    claimed_time                timestamp(3),
    due_time                    timestamp(3),
    finish_time                 timestamp(3),
    hard_limit_flag             char             default 'N'::bpchar,
    override_flag               char             default 'N'::bpchar,
    reason_code                 varchar(64)      default ''::varchar,
    opinion                     varchar(1000)    default ''::varchar,
    version                     int4             default 0,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_review_task_pk primary key (review_task_id)
);
create unique index uk_risk_review_task_no ON risk_review_task (task_no);
create unique index uk_risk_review_task_decision ON risk_review_task (decision_id);
create index idx_risk_review_task_queue ON risk_review_task (task_status, priority, due_time);
create index idx_risk_review_task_assignee ON risk_review_task (assignee_id, task_status);
create index idx_risk_review_task_biz ON risk_review_task (biz_type, biz_id);
create index idx_risk_review_task_customer ON risk_review_task (customer_id, create_time);
comment on table risk_review_task is '风险人工复审任务表';
comment on column risk_review_task.review_task_id is '复审任务ID';
comment on column risk_review_task.task_no is '复审任务编号(唯一)';
comment on column risk_review_task.decision_id is '原决策ID(一个决策仅一个人工任务)';
comment on column risk_review_task.biz_type is '业务类型';
comment on column risk_review_task.biz_id is '业务单据ID';
comment on column risk_review_task.customer_id is '客户ID';
comment on column risk_review_task.product_id is '产品ID';
comment on column risk_review_task.apply_amount is '申请金额(用于分派和双人复核)';
comment on column risk_review_task.currency is '币种';
comment on column risk_review_task.risk_level is '机器风险等级(LOW MEDIUM HIGH CRITICAL)';
comment on column risk_review_task.machine_result is '机器原结论(PASS REJECT MANUAL SUPPLEMENT)';
comment on column risk_review_task.machine_reason_codes is '机器原因码(JSON数组)';
comment on column risk_review_task.final_result is '人工最终结论(PASS通过 REJECT拒绝,空为未决)';
comment on column risk_review_task.review_type is '复审类型(MANUAL人工 SUPPLEMENT补件 DOUBLE_CHECK双人复核)';
comment on column risk_review_task.task_status is '任务状态(PENDING待领取 CLAIMED已领取 IN_REVIEW复审中 WAITING_SUPPLEMENT等待补件 PENDING_SECOND_REVIEW待复核 APPROVED已通过 REJECTED已拒绝 CLOSED已关闭 TIMEOUT已超时)';
comment on column risk_review_task.priority is '优先级(LOW低 NORMAL普通 HIGH高 URGENT紧急)';
comment on column risk_review_task.skill_code is '所需人员技能编码';
comment on column risk_review_task.assignee_id is '当前处理人ID';
comment on column risk_review_task.assignee_name is '当前处理人姓名';
comment on column risk_review_task.first_reviewer_id is '第一复审人ID';
comment on column risk_review_task.second_reviewer_id is '第二复核人ID';
comment on column risk_review_task.claimed_time is '领取时间(毫秒)';
comment on column risk_review_task.due_time is '处理或补件截止时间(毫秒)';
comment on column risk_review_task.finish_time is '完成时间(毫秒)';
comment on column risk_review_task.hard_limit_flag is '包含不可推翻硬限制(Y是 N否)';
comment on column risk_review_task.override_flag is '是否发生人工推翻(Y是 N否)';
comment on column risk_review_task.reason_code is '最终或推翻理由码';
comment on column risk_review_task.opinion is '最终复审意见';
comment on column risk_review_task.version is '乐观锁(并发领取)';
comment on column risk_review_task.create_dept is '创建部门';
comment on column risk_review_task.create_by is '创建者';
comment on column risk_review_task.create_time is '创建时间(毫秒)';
comment on column risk_review_task.update_by is '更新者';
comment on column risk_review_task.update_time is '更新时间(毫秒)';
comment on column risk_review_task.remark is '备注';
comment on column risk_review_task.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 21、风险人工复审动作表
-- ----------------------------
create table if not exists risk_review_action
(
    action_id                   int8             not null,
    review_task_id              int8             not null,
    decision_id                 int8             not null,
    action_seq                  int4             not null,
    review_round                int4             default 1,
    action_type                 varchar(32)      not null,
    operator_id                 int8,
    operator_name               varchar(64)      default ''::varchar,
    operator_role               varchar(64)      default ''::varchar,
    before_status               varchar(32)      default ''::varchar,
    after_status                varchar(32)      default ''::varchar,
    before_result               varchar(32)      default ''::varchar,
    after_result                varchar(32)      default ''::varchar,
    reason_code                 varchar(64)      default ''::varchar,
    opinion                     varchar(1000)    default ''::varchar,
    supplement_items            text,
    supplement_uri              varchar(500)     default ''::varchar,
    supplement_deadline         timestamp(3),
    separation_check_status     varchar(16)      default 'NOT_REQUIRED'::varchar,
    hard_limit_check_status     varchar(16)      default 'NOT_REQUIRED'::varchar,
    action_status               varchar(16)      default 'SUCCESS'::varchar,
    action_time                 timestamp(3)     not null,
    error_msg                   varchar(1000)    default ''::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_review_action_pk primary key (action_id)
);
create unique index uk_risk_review_action_seq ON risk_review_action (review_task_id, action_seq);
create index idx_risk_review_action_decision ON risk_review_action (decision_id, action_time);
create index idx_risk_review_action_operator ON risk_review_action (operator_id, action_time);
create index idx_risk_review_action_type ON risk_review_action (action_type, action_status);
comment on table risk_review_action is '风险人工复审动作表';
comment on column risk_review_action.action_id is '复审动作ID';
comment on column risk_review_action.review_task_id is '复审任务ID';
comment on column risk_review_action.decision_id is '原决策ID';
comment on column risk_review_action.action_seq is '任务内动作序号';
comment on column risk_review_action.review_round is '复审轮次';
comment on column risk_review_action.action_type is '动作类型(CLAIM领取 ASSIGN分派 SUBMIT提交 SECOND_REVIEW复核 OVERRIDE推翻 REQUEST_SUPPLEMENT要求补件 SUBMIT_SUPPLEMENT提交补件 REASSESS重新评估 CLOSE关闭 TIMEOUT超时 CALLBACK结果回调)';
comment on column risk_review_action.operator_id is '操作人ID(系统动作为空)';
comment on column risk_review_action.operator_name is '操作人姓名';
comment on column risk_review_action.operator_role is '操作岗位';
comment on column risk_review_action.before_status is '动作前任务状态';
comment on column risk_review_action.after_status is '动作后任务状态';
comment on column risk_review_action.before_result is '推翻前风险结论';
comment on column risk_review_action.after_result is '推翻后风险结论';
comment on column risk_review_action.reason_code is '理由码';
comment on column risk_review_action.opinion is '复审或复核意见';
comment on column risk_review_action.supplement_items is '补件项目或提交材料清单(JSON)';
comment on column risk_review_action.supplement_uri is '加密补件材料URI';
comment on column risk_review_action.supplement_deadline is '补件截止时间(毫秒)';
comment on column risk_review_action.separation_check_status is '岗位分离校验(NOT_REQUIRED无需 PASSED通过 FAILED失败)';
comment on column risk_review_action.hard_limit_check_status is '硬限制校验(NOT_REQUIRED无需 PASSED通过 FAILED失败)';
comment on column risk_review_action.action_status is '动作状态(SUCCESS成功 REJECTED已拒绝 FAIL失败)';
comment on column risk_review_action.action_time is '动作时间(毫秒)';
comment on column risk_review_action.error_msg is '拒绝或失败原因';
comment on column risk_review_action.create_dept is '创建部门';
comment on column risk_review_action.create_by is '创建者';
comment on column risk_review_action.create_time is '创建时间(毫秒)';
comment on column risk_review_action.update_by is '更新者';
comment on column risk_review_action.update_time is '更新时间(毫秒)';
comment on column risk_review_action.remark is '备注';
comment on column risk_review_action.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 22、贷后风险事件表
-- ----------------------------
create table if not exists risk_event
(
    event_record_id             int8             not null,
    event_id                    varchar(64)      not null,
    event_type                  varchar(32)      not null,
    schema_version              varchar(32)      not null,
    trace_id                    varchar(64)      default ''::varchar,
    biz_type                    varchar(32)      not null,
    biz_id                      int8,
    biz_no                      varchar(64)      default ''::varchar,
    customer_id                 int8             not null,
    product_id                  int8,
    credit_contract_id          int8,
    loan_contract_id            int8,
    schedule_id                 int8,
    repay_apply_id              int8,
    collection_record_id        int8,
    occurred_time               timestamp(3)     not null,
    received_time               timestamp(3)     not null,
    available_time              timestamp(3),
    event_amount                numeric(18,2),
    currency                    char(3)          default 'MXN'::bpchar,
    overdue_days                int4,
    due_time                    timestamp(3),
    promise_time                timestamp(3),
    collection_type             varchar(32)      default ''::varchar,
    collection_result           varchar(32)      default ''::varchar,
    calculation_version         varchar(32)      default ''::varchar,
    payload_data                text,
    payload_hash                varchar(64)      not null,
    process_status              varchar(16)      default 'RECEIVED'::varchar,
    late_flag                   char             default 'N'::bpchar,
    recalc_flag                 char             default 'N'::bpchar,
    recalc_reason               varchar(500)     default ''::varchar,
    error_msg                   varchar(1000)    default ''::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_event_pk primary key (event_record_id)
);
create unique index uk_risk_event_event_id ON risk_event (event_id);
create index idx_risk_event_biz_time ON risk_event (biz_type, biz_id, occurred_time);
create index idx_risk_event_customer_time ON risk_event (customer_id, occurred_time);
create index idx_risk_event_loan_time ON risk_event (loan_contract_id, occurred_time);
create index idx_risk_event_process ON risk_event (process_status, received_time);
create index idx_risk_event_trace ON risk_event (trace_id);
comment on table risk_event is '贷后风险事件表';
comment on column risk_event.event_record_id is '风险事件记录ID';
comment on column risk_event.event_id is '全局事件编号(唯一去重键)';
comment on column risk_event.event_type is '事件类型(LOAN_DISBURSED放款 REPAY_VERIFIED核销 OVERDUE逾期 SETTLED结清 WRITTEN_OFF核销坏账 COLLECTION_RESULT催收结果 LINE_CHANGED额度变化)';
comment on column risk_event.schema_version is '事件模式版本';
comment on column risk_event.trace_id is '链路追踪ID';
comment on column risk_event.biz_type is '业务类型(LOAN用信 REPAY还款 COLLECTION催收 LIMIT额度)';
comment on column risk_event.biz_id is '业务单据ID';
comment on column risk_event.biz_no is '业务单据号';
comment on column risk_event.customer_id is '客户ID';
comment on column risk_event.product_id is '产品ID';
comment on column risk_event.credit_contract_id is 'credit授信合同ID(仅关联)';
comment on column risk_event.loan_contract_id is 'credit借据ID(仅关联)';
comment on column risk_event.schedule_id is 'credit还款计划ID(仅关联)';
comment on column risk_event.repay_apply_id is 'credit还款申请ID(仅关联)';
comment on column risk_event.collection_record_id is 'credit催收记录ID(仅关联)';
comment on column risk_event.occurred_time is '业务发生时间(毫秒)';
comment on column risk_event.received_time is '接收时间(毫秒)';
comment on column risk_event.available_time is '风险计算可用时间(毫秒)';
comment on column risk_event.event_amount is '事件金额';
comment on column risk_event.currency is '币种';
comment on column risk_event.overdue_days is '逾期天数';
comment on column risk_event.due_time is '应还时间(毫秒)';
comment on column risk_event.promise_time is '承诺还款时间(毫秒)';
comment on column risk_event.collection_type is '催收方式(SMS CALL WHATSAPP EMAIL FIELD)';
comment on column risk_event.collection_result is '催收结果(PROMISE_PAY承诺还款 LOST_CONTACT失联 REFUSE_PAY拒还等)';
comment on column risk_event.calculation_version is '逾期或事件计算口径版本';
comment on column risk_event.payload_data is '必要事件快照(JSON)';
comment on column risk_event.payload_hash is '事件报文SHA-256哈希';
comment on column risk_event.process_status is '处理状态(RECEIVED已接收 PROCESSING处理中 SUCCESS成功 FAILED失败 IGNORED忽略)';
comment on column risk_event.late_flag is '晚到事件标志(Y是 N否)';
comment on column risk_event.recalc_flag is '需要重算时点视图标志(Y是 N否)';
comment on column risk_event.recalc_reason is '重算依据';
comment on column risk_event.error_msg is '处理错误信息';
comment on column risk_event.create_dept is '创建部门';
comment on column risk_event.create_by is '创建者';
comment on column risk_event.create_time is '创建时间(毫秒)';
comment on column risk_event.update_by is '更新者';
comment on column risk_event.update_time is '更新时间(毫秒)';
comment on column risk_event.remark is '备注';
comment on column risk_event.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 23、贷后风险预警表
-- ----------------------------
create table if not exists risk_alert
(
    alert_id                    int8             not null,
    alert_no                    varchar(64)      not null,
    source_event_id             varchar(64)      default ''::varchar,
    decision_id                 int8,
    customer_id                 int8             not null,
    credit_contract_id          int8,
    loan_contract_id            int8,
    strategy_id                 int8,
    strategy_version_id         int8,
    strategy_version            varchar(32)      default ''::varchar,
    release_id                  int8,
    alert_type                  varchar(32)      not null,
    previous_level              varchar(16)      default ''::varchar,
    alert_level                 varchar(16)      not null,
    previous_status             varchar(16)      default ''::varchar,
    alert_status                varchar(16)      default 'OPEN'::varchar,
    risk_score                  numeric(18,6),
    behavior_score              numeric(18,6),
    evidence_data               text,
    level_history               text,
    status_history              text,
    assignee_id                 int8,
    first_alert_time            timestamp(3)     not null,
    last_alert_time             timestamp(3)     not null,
    closed_time                 timestamp(3),
    last_change_reason          varchar(500)     default ''::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_alert_pk primary key (alert_id)
);
create unique index uk_risk_alert_no ON risk_alert (alert_no);
create index idx_risk_alert_customer ON risk_alert (customer_id, alert_status, last_alert_time);
create index idx_risk_alert_loan ON risk_alert (loan_contract_id, alert_status);
create index idx_risk_alert_strategy ON risk_alert (strategy_version_id, alert_type);
create index idx_risk_alert_event ON risk_alert (source_event_id);
create index idx_risk_alert_decision ON risk_alert (decision_id);
comment on table risk_alert is '贷后风险预警表';
comment on column risk_alert.alert_id is '预警ID';
comment on column risk_alert.alert_no is '预警编号(唯一)';
comment on column risk_alert.source_event_id is '触发事件编号';
comment on column risk_alert.decision_id is '关联风险决策ID';
comment on column risk_alert.customer_id is '客户ID';
comment on column risk_alert.credit_contract_id is 'credit授信合同ID(仅关联)';
comment on column risk_alert.loan_contract_id is 'credit借据ID(仅关联)';
comment on column risk_alert.strategy_id is '贷后策略ID';
comment on column risk_alert.strategy_version_id is '贷后策略版本ID';
comment on column risk_alert.strategy_version is '贷后策略版本';
comment on column risk_alert.release_id is '策略发布ID';
comment on column risk_alert.alert_type is '预警类型(OVERDUE逾期 FRAUD欺诈 BEHAVIOR行为异常 COLLECTION催收 MODEL_DRIFT模型漂移)';
comment on column risk_alert.previous_level is '上一风险等级(LOW MEDIUM HIGH CRITICAL)';
comment on column risk_alert.alert_level is '当前风险等级(LOW MEDIUM HIGH CRITICAL)';
comment on column risk_alert.previous_status is '上一预警状态';
comment on column risk_alert.alert_status is '预警状态(OPEN打开 ESCALATED已升级 DOWNGRADED已降级 CLOSED已关闭)';
comment on column risk_alert.risk_score is '综合风险分';
comment on column risk_alert.behavior_score is '行为评分';
comment on column risk_alert.evidence_data is '命中规则变量及模型依据(JSON)';
comment on column risk_alert.level_history is '历史等级轨迹(JSON数组)';
comment on column risk_alert.status_history is '状态变化轨迹(JSON数组)';
comment on column risk_alert.assignee_id is '核查负责人ID';
comment on column risk_alert.first_alert_time is '首次预警时间(毫秒)';
comment on column risk_alert.last_alert_time is '最近预警时间(毫秒)';
comment on column risk_alert.closed_time is '关闭时间(毫秒)';
comment on column risk_alert.last_change_reason is '最近升级降级或关闭原因';
comment on column risk_alert.create_dept is '创建部门';
comment on column risk_alert.create_by is '创建者';
comment on column risk_alert.create_time is '创建时间(毫秒)';
comment on column risk_alert.update_by is '更新者';
comment on column risk_alert.update_time is '更新时间(毫秒)';
comment on column risk_alert.remark is '备注';
comment on column risk_alert.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 24、贷后风险处置表
-- ----------------------------
create table if not exists risk_action
(
    action_id                   int8             not null,
    action_request_id           varchar(64)      not null,
    alert_id                    int8,
    decision_id                 int8,
    source_event_id             varchar(64)      default ''::varchar,
    customer_id                 int8             not null,
    credit_contract_id          int8,
    loan_contract_id            int8,
    action_type                 varchar(32)      not null,
    action_mode                 varchar(16)      default 'SUGGESTION'::varchar,
    approval_status             varchar(16)      default 'NOT_REQUIRED'::varchar,
    approved_by                 int8,
    approved_time               timestamp(3),
    action_status               varchar(16)      default 'PENDING'::varchar,
    suggest_amount              numeric(18,2),
    currency                    char(3)          default 'MXN'::bpchar,
    request_payload             text,
    response_payload            text,
    attempt_no                  int4             default 0,
    retry_count                 int4             default 0,
    max_retry_count             int4             default 5,
    next_retry_time             timestamp(3),
    last_request_time           timestamp(3),
    timeout_time                timestamp(3),
    credit_receipt_no           varchar(64)      default ''::varchar,
    credit_status               varchar(32)      default ''::varchar,
    credit_reject_reason        varchar(1000)    default ''::varchar,
    last_error                  varchar(1000)    default ''::varchar,
    finished_time               timestamp(3),
    reconcile_status            varchar(16)      default 'PENDING'::varchar,
    reconcile_time              timestamp(3),
    effect_status               varchar(16)      default 'PENDING'::varchar,
    effect_observation_end      timestamp(3),
    effect_result               text,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_action_pk primary key (action_id)
);
create unique index uk_risk_action_request_id ON risk_action (action_request_id);
create index idx_risk_action_retry ON risk_action (action_status, next_retry_time);
create index idx_risk_action_alert ON risk_action (alert_id, action_status);
create index idx_risk_action_decision ON risk_action (decision_id);
create index idx_risk_action_reconcile ON risk_action (reconcile_status, last_request_time);
create index idx_risk_action_credit_receipt ON risk_action (credit_receipt_no);
comment on table risk_action is '贷后风险处置表';
comment on column risk_action.action_id is '风险处置ID';
comment on column risk_action.action_request_id is '处置请求编号(全局唯一,重试保持不变)';
comment on column risk_action.alert_id is '关联预警ID';
comment on column risk_action.decision_id is '关联决策ID';
comment on column risk_action.source_event_id is '来源风险事件编号';
comment on column risk_action.customer_id is '客户ID';
comment on column risk_action.credit_contract_id is 'credit授信合同ID(仅关联)';
comment on column risk_action.loan_contract_id is 'credit借据ID(仅关联)';
comment on column risk_action.action_type is '处置类型(OBSERVE观察 MANUAL_CHECK人工核查 REDUCE_LIMIT降额 FREEZE冻结 UNFREEZE解冻 COLLECTION催收建议)';
comment on column risk_action.action_mode is '动作模式(SUGGESTION仅建议 COMMAND可执行命令)';
comment on column risk_action.approval_status is '审批状态(NOT_REQUIRED无需 PENDING待审批 APPROVED已批准 REJECTED已拒绝)';
comment on column risk_action.approved_by is '批准人ID';
comment on column risk_action.approved_time is '批准时间(毫秒)';
comment on column risk_action.action_status is '处置状态(PENDING待执行 EXECUTING执行中 SUCCESS成功 FAILED失败 MANUAL待人工 CANCELED已取消)';
comment on column risk_action.suggest_amount is '建议调额或处置金额(不代表credit余额)';
comment on column risk_action.currency is '币种';
comment on column risk_action.request_payload is '发往credit的脱敏命令快照(JSON)';
comment on column risk_action.response_payload is 'credit回执快照(JSON)';
comment on column risk_action.attempt_no is '当前技术尝试序号';
comment on column risk_action.retry_count is '已重试次数';
comment on column risk_action.max_retry_count is '最大重试次数';
comment on column risk_action.next_retry_time is '下次重试时间(毫秒)';
comment on column risk_action.last_request_time is '最近请求时间(毫秒)';
comment on column risk_action.timeout_time is '本次执行超时时间(毫秒)';
comment on column risk_action.credit_receipt_no is 'credit执行回执号';
comment on column risk_action.credit_status is 'credit回执状态(SUCCESS成功 REJECTED拒绝 PROCESSING处理中 FAILED失败)';
comment on column risk_action.credit_reject_reason is 'credit拒绝执行原因';
comment on column risk_action.last_error is '最近技术错误';
comment on column risk_action.finished_time is '处置完成时间(毫秒)';
comment on column risk_action.reconcile_status is '对账状态(NOT_REQUIRED无需 PENDING待对账 MATCHED一致 MISMATCHED不一致)';
comment on column risk_action.reconcile_time is '最近对账时间(毫秒)';
comment on column risk_action.effect_status is '效果状态(PENDING待观察 OBSERVING观察中 MATURE已成熟 INVALID已失效)';
comment on column risk_action.effect_observation_end is '效果观察期结束时间(毫秒)';
comment on column risk_action.effect_result is '还款迁徙失联及催收效果(JSON)';
comment on column risk_action.create_dept is '创建部门';
comment on column risk_action.create_by is '创建者';
comment on column risk_action.create_time is '创建时间(毫秒)';
comment on column risk_action.update_by is '更新者';
comment on column risk_action.update_time is '更新时间(毫秒)';
comment on column risk_action.remark is '备注';
comment on column risk_action.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 24.1、借据行为时点视图
-- ----------------------------
create table if not exists risk_behavior_view
(
    behavior_id          int8             not null,
    customer_id          int8,
    loan_contract_id     int8             not null,
    as_of_time           timestamp(3)     not null,
    calculated_time      timestamp(3)     not null,
    event_count          int4             default 0,
    overdue_count        int4             default 0,
    repayment_count      int4             default 0,
    collection_count     int4             default 0,
    lost_contact_count   int4             default 0,
    current_overdue_flag char             default 'N'::bpchar,
    repaid_amount        numeric(18,2)    default 0.00,
    behavior_score       numeric(18,6),
    source_event_ids     text,
    recalc_reason        varchar(500)     default ''::varchar,
    version              int4             default 0,
    create_dept          int8,
    create_by            int8,
    create_time          timestamp(3),
    update_by            int8,
    update_time          timestamp(3),
    remark               varchar(500),
    del_flag             char             default '0'::bpchar,
    constraint risk_behavior_view_pk primary key (behavior_id)
);
create unique index if not exists uk_risk_behavior_time ON risk_behavior_view (loan_contract_id, as_of_time);
create index if not exists idx_risk_behavior_customer ON risk_behavior_view (customer_id, as_of_time);
comment on table risk_behavior_view is '借据行为时点视图';
comment on column risk_behavior_view.source_event_ids is '重算来源事件编号';
comment on column risk_behavior_view.recalc_reason is '晚到或补偿重算依据';

-- ----------------------------
-- 24.2、催收结果与策略效果关联表
-- ----------------------------
create table if not exists risk_collection_outcome
(
    outcome_id          int8             not null,
    event_id            varchar(64)      not null,
    alert_id            int8             not null,
    action_id           int8,
    sample_id           int8             not null,
    customer_id         int8             not null,
    loan_contract_id    int8             not null,
    strategy_version    varchar(32)      default ''::varchar,
    channel             varchar(32)      default ''::varchar,
    customer_group      varchar(64)      default ''::varchar,
    collection_type     varchar(32)      default ''::varchar,
    collection_result   varchar(32)      not null,
    promise_time        timestamp(3),
    occurred_time       timestamp(3)     not null,
    result_snapshot     text,
    create_dept         int8,
    create_by           int8,
    create_time         timestamp(3),
    update_by           int8,
    update_time         timestamp(3),
    remark              varchar(500),
    del_flag            char             default '0'::bpchar,
    constraint risk_collection_outcome_pk primary key (outcome_id)
);
create unique index if not exists uk_risk_collection_event_alert ON risk_collection_outcome (event_id, alert_id);
create index if not exists idx_risk_collection_performance ON risk_collection_outcome (strategy_version, customer_group, channel, occurred_time);
create index if not exists idx_risk_collection_sample ON risk_collection_outcome (sample_id);
create index if not exists idx_risk_collection_action ON risk_collection_outcome (action_id);
comment on table risk_collection_outcome is '催收结果与策略效果关联表';

-- ----------------------------
-- 25、风险模型表
-- ----------------------------
create table if not exists risk_model
(
    model_id                    int8             not null,
    model_code                  varchar(64)      not null,
    model_name                  varchar(128)     not null,
    model_purpose               varchar(32)      not null,
    scene_code                  varchar(32)      not null,
    algorithm_type              varchar(32)      not null,
    current_version             varchar(32)      default ''::varchar,
    champion_version_id         int8,
    owner_id                    int8,
    model_status                varchar(16)      default 'DRAFT'::varchar,
    description                 varchar(1000)    default ''::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_model_pk primary key (model_id)
);
create unique index uk_risk_model_code ON risk_model (model_code);
create index idx_risk_model_scene ON risk_model (scene_code, model_status);
create index idx_risk_model_champion ON risk_model (champion_version_id);
comment on table risk_model is '风险模型表';
comment on column risk_model.model_id is '模型ID';
comment on column risk_model.model_code is '模型编码(唯一且不复用)';
comment on column risk_model.model_name is '模型名称';
comment on column risk_model.model_purpose is '模型用途(FRAUD反欺诈 APPLICATION申请评分 BEHAVIOR行为评分 COLLECTION催收评分)';
comment on column risk_model.scene_code is '适用场景';
comment on column risk_model.algorithm_type is '算法类型(SCORECARD评分卡 PMML模型 TEST测试执行器)';
comment on column risk_model.current_version is '当前版本';
comment on column risk_model.champion_version_id is '当前冠军版本ID';
comment on column risk_model.owner_id is '负责人用户ID';
comment on column risk_model.model_status is '模型状态(DRAFT草稿 VALIDATING验证中 DEPLOYED已部署 DEGRADED已降级 RETIRED已退役)';
comment on column risk_model.description is '模型说明';
comment on column risk_model.create_dept is '创建部门';
comment on column risk_model.create_by is '创建者';
comment on column risk_model.create_time is '创建时间(毫秒)';
comment on column risk_model.update_by is '更新者';
comment on column risk_model.update_time is '更新时间(毫秒)';
comment on column risk_model.remark is '备注';
comment on column risk_model.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 26、风险模型版本表
-- ----------------------------
create table if not exists risk_model_version
(
    model_version_id            int8             not null,
    model_id                    int8             not null,
    version_no                  varchar(32)      not null,
    version_status              varchar(32)      default 'DRAFT'::varchar,
    algorithm_type              varchar(32)      not null,
    variable_set_id             int8             not null,
    variable_set_version        varchar(32)      not null,
    y_def_id                    int8             not null,
    artifact_type               varchar(32)      not null,
    artifact_uri                varchar(500)     not null,
    artifact_hash               varchar(64)      not null,
    artifact_size               int8             default 0,
    engine_version              varchar(32)      not null,
    config_json                 text,
    developer_id                int8,
    training_scope              text,
    training_start_time         timestamp(3),
    training_end_time           timestamp(3),
    training_sample_count       int8             default 0,
    approval_status             varchar(16)      default 'PENDING'::varchar,
    approved_by                 int8,
    approved_time               timestamp(3),
    approval_opinion            varchar(500)     default ''::varchar,
    deployed_time               timestamp(3),
    retired_time                timestamp(3),
    retire_reason               varchar(500)     default ''::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_model_version_pk primary key (model_version_id)
);
create unique index uk_risk_model_version ON risk_model_version (model_id, version_no);
create index idx_risk_model_version_status ON risk_model_version (version_status, approval_status);
create index idx_risk_model_version_hash ON risk_model_version (artifact_hash);
create index idx_risk_model_version_variable_set ON risk_model_version (variable_set_id);
create index idx_risk_model_version_y_def ON risk_model_version (y_def_id);
comment on table risk_model_version is '风险模型版本表';
comment on column risk_model_version.model_version_id is '模型版本ID';
comment on column risk_model_version.model_id is '模型ID';
comment on column risk_model_version.version_no is '模型版本号';
comment on column risk_model_version.version_status is '版本状态(DRAFT草稿 VALIDATING验证中 PENDING_APPROVAL待审批 APPROVED已批准 DEPLOYED已部署 CHALLENGER挑战者 DEGRADED已降级 RETIRED退役 REJECTED已驳回)';
comment on column risk_model_version.algorithm_type is '算法类型(SCORECARD PMML TEST)';
comment on column risk_model_version.variable_set_id is '固定变量集ID';
comment on column risk_model_version.variable_set_version is '固定变量集版本';
comment on column risk_model_version.y_def_id is 'Y定义版本ID';
comment on column risk_model_version.artifact_type is '制品类型(SCORECARD_JSON评分卡 PMML TEST配置)';
comment on column risk_model_version.artifact_uri is '模型制品URI';
comment on column risk_model_version.artifact_hash is '模型制品SHA-256哈希';
comment on column risk_model_version.artifact_size is '制品大小(字节)';
comment on column risk_model_version.engine_version is '兼容执行引擎版本';
comment on column risk_model_version.config_json is '评分卡或执行器配置(JSON)';
comment on column risk_model_version.developer_id is '开发负责人ID(独立验证校验)';
comment on column risk_model_version.training_scope is '训练数据范围及排除条件(JSON)';
comment on column risk_model_version.training_start_time is '训练样本开始时间(毫秒)';
comment on column risk_model_version.training_end_time is '训练样本结束时间(毫秒)';
comment on column risk_model_version.training_sample_count is '训练样本数';
comment on column risk_model_version.approval_status is '部署审批状态(PENDING待审批 APPROVED已批准 REJECTED已拒绝)';
comment on column risk_model_version.approved_by is '部署批准人ID';
comment on column risk_model_version.approved_time is '部署批准时间(毫秒)';
comment on column risk_model_version.approval_opinion is '部署审批意见';
comment on column risk_model_version.deployed_time is '部署时间(毫秒)';
comment on column risk_model_version.retired_time is '退役时间(毫秒)';
comment on column risk_model_version.retire_reason is '退役或降级原因(制品与证据保留)';
comment on column risk_model_version.create_dept is '创建部门';
comment on column risk_model_version.create_by is '创建者';
comment on column risk_model_version.create_time is '创建时间(毫秒)';
comment on column risk_model_version.update_by is '更新者';
comment on column risk_model_version.update_time is '更新时间(毫秒)';
comment on column risk_model_version.remark is '备注';
comment on column risk_model_version.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 27、风险模型验证表
-- ----------------------------
create table if not exists risk_model_validation
(
    validation_id               int8             not null,
    validation_no               varchar(64)      not null,
    model_version_id            int8             not null,
    validation_type             varchar(32)      not null,
    validator_id                int8             not null,
    developer_id                int8,
    independent_flag            char             default 'N'::bpchar,
    sample_scope                text,
    sample_start_time           timestamp(3),
    sample_end_time             timestamp(3),
    sample_count                int8             default 0,
    oot_flag                    char             default 'N'::bpchar,
    discrimination_metric       numeric(18,6),
    stability_metric            numeric(18,6),
    calibration_metric          numeric(18,6),
    metrics_json                text,
    oot_status                  varchar(16)      default 'NOT_REQUIRED'::varchar,
    discrimination_status       varchar(16)      default 'NOT_RUN'::varchar,
    stability_status            varchar(16)      default 'NOT_RUN'::varchar,
    calibration_status          varchar(16)      default 'NOT_RUN'::varchar,
    explainability_status       varchar(16)      default 'NOT_RUN'::varchar,
    fairness_status             varchar(16)      default 'NOT_REQUIRED'::varchar,
    validation_status           varchar(16)      default 'INCOMPLETE'::varchar,
    report_uri                  varchar(500)     default ''::varchar,
    report_hash                 varchar(64)      default ''::varchar,
    conclusion                  varchar(1000)    default ''::varchar,
    validated_time              timestamp(3),
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_model_validation_pk primary key (validation_id)
);
create unique index uk_risk_model_validation_no ON risk_model_validation (validation_no);
create index idx_risk_model_validation_version ON risk_model_validation (model_version_id, validation_status);
create index idx_risk_model_validation_people ON risk_model_validation (validator_id, developer_id);
comment on table risk_model_validation is '风险模型验证表';
comment on column risk_model_validation.validation_id is '模型验证ID';
comment on column risk_model_validation.validation_no is '验证记录编号(唯一)';
comment on column risk_model_validation.model_version_id is '模型版本ID';
comment on column risk_model_validation.validation_type is '验证类型(INDEPENDENT独立验证 OOT跨时间 DISCRIMINATION区分度 STABILITY稳定性 CALIBRATION校准 EXPLAINABILITY解释性 FAIRNESS公平性)';
comment on column risk_model_validation.validator_id is '验证人员ID';
comment on column risk_model_validation.developer_id is '开发负责人ID';
comment on column risk_model_validation.independent_flag is '独立性满足标志(Y是 N否)';
comment on column risk_model_validation.sample_scope is '验证样本范围(JSON)';
comment on column risk_model_validation.sample_start_time is '验证样本开始时间(毫秒)';
comment on column risk_model_validation.sample_end_time is '验证样本结束时间(毫秒)';
comment on column risk_model_validation.sample_count is '验证样本数';
comment on column risk_model_validation.oot_flag is '跨时间样本标志(Y是 N否)';
comment on column risk_model_validation.discrimination_metric is '区分度指标(如AUC或KS)';
comment on column risk_model_validation.stability_metric is '稳定性指标(如PSI)';
comment on column risk_model_validation.calibration_metric is '校准指标';
comment on column risk_model_validation.metrics_json is '完整验证指标及门禁(JSON)';
comment on column risk_model_validation.oot_status is '跨时间验证状态(NOT_REQUIRED无需 PASSED通过 FAILED失败)';
comment on column risk_model_validation.discrimination_status is '区分度状态(NOT_RUN未执行 PASSED通过 FAILED失败)';
comment on column risk_model_validation.stability_status is '稳定性状态(NOT_RUN未执行 PASSED通过 FAILED失败)';
comment on column risk_model_validation.calibration_status is '校准状态(NOT_RUN未执行 PASSED通过 FAILED失败)';
comment on column risk_model_validation.explainability_status is '解释性状态(NOT_RUN未执行 PASSED通过 FAILED失败 NOT_REQUIRED无需)';
comment on column risk_model_validation.fairness_status is '公平性状态(NOT_REQUIRED无需 PASSED通过 FAILED失败)';
comment on column risk_model_validation.validation_status is '综合验证状态(INCOMPLETE不完整 PASSED通过 FAILED失败)';
comment on column risk_model_validation.report_uri is '独立验证报告URI';
comment on column risk_model_validation.report_hash is '验证报告SHA-256哈希';
comment on column risk_model_validation.conclusion is '独立验证结论';
comment on column risk_model_validation.validated_time is '验证完成时间(毫秒)';
comment on column risk_model_validation.create_dept is '创建部门';
comment on column risk_model_validation.create_by is '创建者';
comment on column risk_model_validation.create_time is '创建时间(毫秒)';
comment on column risk_model_validation.update_by is '更新者';
comment on column risk_model_validation.update_time is '更新时间(毫秒)';
comment on column risk_model_validation.remark is '备注';
comment on column risk_model_validation.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 28、风险Y定义表
-- ----------------------------
create table if not exists risk_y_def
(
    y_def_id                    int8             not null,
    y_code                      varchar(64)      not null,
    y_name                      varchar(128)     not null,
    version_no                  varchar(32)      not null,
    business_definition         varchar(1000)    not null,
    definition_json             text,
    observation_days            int4             default 0,
    performance_days            int4             not null,
    good_definition             varchar(1000)    default ''::varchar,
    bad_definition              varchar(1000)    default ''::varchar,
    indeterminate_definition    varchar(1000)    default ''::varchar,
    maturity_rule               text,
    y_status                    varchar(16)      default 'DRAFT'::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_y_def_pk primary key (y_def_id)
);
create unique index uk_risk_y_def_version ON risk_y_def (y_code, version_no);
create index idx_risk_y_def_status ON risk_y_def (y_status);
comment on table risk_y_def is '风险Y定义表';
comment on column risk_y_def.y_def_id is 'Y定义版本ID';
comment on column risk_y_def.y_code is 'Y定义编码';
comment on column risk_y_def.y_name is 'Y定义名称';
comment on column risk_y_def.version_no is 'Y定义版本号';
comment on column risk_y_def.business_definition is '业务定义';
comment on column risk_y_def.definition_json is '结构化Y口径及排除规则(JSON)';
comment on column risk_y_def.observation_days is '观察期(天)';
comment on column risk_y_def.performance_days is '表现期(天)';
comment on column risk_y_def.good_definition is '好客户定义';
comment on column risk_y_def.bad_definition is '坏客户定义';
comment on column risk_y_def.indeterminate_definition is '不确定样本定义';
comment on column risk_y_def.maturity_rule is '标签成熟及失效规则(JSON)';
comment on column risk_y_def.y_status is '定义状态(DRAFT草稿 PUBLISHED已发布 RETIRED退役)';
comment on column risk_y_def.create_dept is '创建部门';
comment on column risk_y_def.create_by is '创建者';
comment on column risk_y_def.create_time is '创建时间(毫秒)';
comment on column risk_y_def.update_by is '更新者';
comment on column risk_y_def.update_time is '更新时间(毫秒)';
comment on column risk_y_def.remark is '备注';
comment on column risk_y_def.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 29、风险样本表
-- ----------------------------
create table if not exists risk_sample
(
    sample_id                   int8             not null,
    sample_no                   varchar(64)      not null,
    decision_id                 int8,
    source_event_id             varchar(64)      default ''::varchar,
    action_id                   int8,
    customer_id                 int8             not null,
    biz_type                    varchar(32)      default ''::varchar,
    biz_id                      int8,
    credit_contract_id          int8,
    loan_contract_id            int8,
    sample_type                 varchar(32)      default 'ORIGINAL'::varchar,
    observation_time            timestamp(3)     not null,
    observation_start_time      timestamp(3),
    observation_end_time        timestamp(3),
    performance_start_time      timestamp(3),
    performance_end_time        timestamp(3),
    variable_set_id             int8,
    variable_set_version        varchar(32)      default ''::varchar,
    offline_data_version        varchar(64)      default ''::varchar,
    snapshot_uri                varchar(500)     default ''::varchar,
    snapshot_hash               varchar(64)      default ''::varchar,
    point_in_time_status        varchar(16)      default 'NOT_CHECKED'::varchar,
    sample_status               varchar(16)      default 'ACTIVE'::varchar,
    reject_flag                 char             default 'N'::bpchar,
    reject_inference_method     varchar(64)      default ''::varchar,
    sample_weight               numeric(18,6)    default 1.000000,
    channel                     varchar(32)      default ''::varchar,
    customer_group              varchar(64)      default ''::varchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_sample_pk primary key (sample_id)
);
create unique index uk_risk_sample_no ON risk_sample (sample_no);
create index idx_risk_sample_observation ON risk_sample (observation_time, performance_end_time);
create index idx_risk_sample_customer ON risk_sample (customer_id, observation_time);
create index idx_risk_sample_decision ON risk_sample (decision_id);
create index idx_risk_sample_point_in_time ON risk_sample (point_in_time_status, sample_status);
create index idx_risk_sample_action ON risk_sample (action_id);
comment on table risk_sample is '风险样本表';
comment on column risk_sample.sample_id is '样本ID';
comment on column risk_sample.sample_no is '样本编号(唯一)';
comment on column risk_sample.decision_id is '来源决策ID';
comment on column risk_sample.source_event_id is '来源风险事件编号';
comment on column risk_sample.action_id is '来源风险处置ID';
comment on column risk_sample.customer_id is '客户ID';
comment on column risk_sample.biz_type is '业务类型';
comment on column risk_sample.biz_id is '业务单据ID';
comment on column risk_sample.credit_contract_id is 'credit授信合同ID(仅关联)';
comment on column risk_sample.loan_contract_id is 'credit借据ID(仅关联)';
comment on column risk_sample.sample_type is '样本类型(ORIGINAL原始 REJECT_INFERENCE拒绝推断 OOT跨时间 VALIDATION验证)';
comment on column risk_sample.observation_time is '样本观察点(毫秒)';
comment on column risk_sample.observation_start_time is '观察期开始时间(毫秒)';
comment on column risk_sample.observation_end_time is '观察期结束时间(毫秒)';
comment on column risk_sample.performance_start_time is '表现期开始时间(毫秒)';
comment on column risk_sample.performance_end_time is '表现期结束时间(毫秒)';
comment on column risk_sample.variable_set_id is '样本变量集ID';
comment on column risk_sample.variable_set_version is '样本变量集版本';
comment on column risk_sample.offline_data_version is '样本离线数据版本';
comment on column risk_sample.snapshot_uri is '观察点变量快照URI';
comment on column risk_sample.snapshot_hash is '观察点变量快照SHA-256哈希';
comment on column risk_sample.point_in_time_status is '时点校验状态(NOT_CHECKED未校验 PASSED通过 FAILED失败)';
comment on column risk_sample.sample_status is '样本状态(ACTIVE有效 INVALID失效 EXCLUDED排除)';
comment on column risk_sample.reject_flag is '被拒绝申请标志(Y是 N否)';
comment on column risk_sample.reject_inference_method is '独立拒绝推断口径(空表示不推断)';
comment on column risk_sample.sample_weight is '样本权重';
comment on column risk_sample.channel is '样本渠道';
comment on column risk_sample.customer_group is '样本客群';
comment on column risk_sample.create_dept is '创建部门';
comment on column risk_sample.create_by is '创建者';
comment on column risk_sample.create_time is '创建时间(毫秒)';
comment on column risk_sample.update_by is '更新者';
comment on column risk_sample.update_time is '更新时间(毫秒)';
comment on column risk_sample.remark is '备注';
comment on column risk_sample.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 30、风险样本标签表
-- ----------------------------
create table if not exists risk_sample_label
(
    label_id                    int8             not null,
    sample_id                   int8             not null,
    y_def_id                    int8             not null,
    y_code                      varchar(64)      not null,
    y_version                   varchar(32)      not null,
    label_version               int4             default 1,
    label_type                  varchar(32)      default 'INDETERMINATE'::varchar,
    label_value                 varchar(64)      default ''::varchar,
    numeric_value               numeric(18,6),
    label_status                varchar(16)      default 'IMMATURE'::varchar,
    observation_time            timestamp(3)     not null,
    performance_start_time      timestamp(3),
    performance_end_time        timestamp(3)     not null,
    mature_time                 timestamp(3),
    maturity_check_time         timestamp(3),
    invalidate_reason           varchar(500)     default ''::varchar,
    source_event_id             varchar(64)      default ''::varchar,
    reject_inference_flag       char             default 'N'::bpchar,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_sample_label_pk primary key (label_id)
);
create unique index uk_risk_sample_label_version ON risk_sample_label (sample_id, y_def_id, label_version);
create index idx_risk_sample_label_maturity ON risk_sample_label (label_status, performance_end_time);
create index idx_risk_sample_label_y_def ON risk_sample_label (y_def_id);
create index idx_risk_sample_label_event ON risk_sample_label (source_event_id);
comment on table risk_sample_label is '风险样本标签表';
comment on column risk_sample_label.label_id is '样本标签ID';
comment on column risk_sample_label.sample_id is '样本ID';
comment on column risk_sample_label.y_def_id is 'Y定义版本ID';
comment on column risk_sample_label.y_code is 'Y定义编码';
comment on column risk_sample_label.y_version is 'Y定义版本';
comment on column risk_sample_label.label_version is '标签版本(修正追加新版本)';
comment on column risk_sample_label.label_type is '标签类型(GOOD好 BAD坏 INDETERMINATE不确定 REJECT_INFERENCE拒绝推断 NOT_APPLICABLE不适用)';
comment on column risk_sample_label.label_value is '标签原始值';
comment on column risk_sample_label.numeric_value is '数值标签或违约概率';
comment on column risk_sample_label.label_status is '标签状态(IMMATURE未成熟 MATURE已成熟 INVALID已失效 NOT_APPLICABLE不适用)';
comment on column risk_sample_label.observation_time is '观察点(毫秒)';
comment on column risk_sample_label.performance_start_time is '表现期开始时间(毫秒)';
comment on column risk_sample_label.performance_end_time is '表现期结束时间(毫秒)';
comment on column risk_sample_label.mature_time is '实际成熟时间(毫秒)';
comment on column risk_sample_label.maturity_check_time is '最近成熟校验时间(毫秒)';
comment on column risk_sample_label.invalidate_reason is '标签失效原因';
comment on column risk_sample_label.source_event_id is '标签来源事件编号';
comment on column risk_sample_label.reject_inference_flag is '拒绝推断标签标志(Y是 N否,不得冒充真实贷后表现)';
comment on column risk_sample_label.create_dept is '创建部门';
comment on column risk_sample_label.create_by is '创建者';
comment on column risk_sample_label.create_time is '创建时间(毫秒)';
comment on column risk_sample_label.update_by is '更新者';
comment on column risk_sample_label.update_time is '更新时间(毫秒)';
comment on column risk_sample_label.remark is '备注';
comment on column risk_sample_label.del_flag is '删除标志(0存在 1删除)';

-- ----------------------------
-- 31、风险Outbox事件表
-- ----------------------------
create table if not exists risk_outbox_event
(
    outbox_id                   int8             not null,
    event_id                    varchar(64)      not null,
    event_type                  varchar(64)      not null,
    aggregate_type              varchar(32)      not null,
    aggregate_id                varchar(64)      not null,
    scene_code                  varchar(32)      default ''::varchar,
    request_id                  varchar(64)      default ''::varchar,
    schema_version              varchar(32)      not null,
    payload_data                text,
    payload_hash                varchar(64)      not null,
    headers_json                text,
    trace_id                    varchar(64)      default ''::varchar,
    publish_status              varchar(16)      default 'PENDING'::varchar,
    retry_count                 int4             default 0,
    max_retry_count             int4             default 10,
    available_time              timestamp(3)     not null,
    next_retry_time             timestamp(3),
    last_retry_time             timestamp(3),
    published_time              timestamp(3),
    last_error                  varchar(1000)    default ''::varchar,
    version                     int4             default 0,
    create_dept                 int8,
    create_by                   int8,
    create_time                 timestamp(3),
    update_by                   int8,
    update_time                 timestamp(3),
    remark                      varchar(500)     default null::varchar,
    del_flag                    char             default '0'::bpchar,
    constraint risk_outbox_event_pk primary key (outbox_id)
);
create unique index uk_risk_outbox_event_id ON risk_outbox_event (event_id);
create index idx_risk_outbox_retry ON risk_outbox_event (publish_status, next_retry_time);
create index idx_risk_outbox_aggregate ON risk_outbox_event (aggregate_type, aggregate_id);
create index idx_risk_outbox_request ON risk_outbox_event (scene_code, request_id);
create index idx_risk_outbox_create_time ON risk_outbox_event (create_time);
comment on table risk_outbox_event is '风险Outbox事件表';
comment on column risk_outbox_event.outbox_id is 'Outbox记录ID';
comment on column risk_outbox_event.event_id is 'Outbox事件编号(唯一)';
comment on column risk_outbox_event.event_type is '事件类型(DECISION_FINAL最终结果 REVIEW_CALLBACK人工回调 ALERT预警 ACTION_REQUEST处置等)';
comment on column risk_outbox_event.aggregate_type is '聚合类型(DECISION决策 REVIEW复审 ALERT预警 ACTION处置 EVENT风险事件)';
comment on column risk_outbox_event.aggregate_id is '聚合业务ID';
comment on column risk_outbox_event.scene_code is '决策场景';
comment on column risk_outbox_event.request_id is '原业务请求流水号';
comment on column risk_outbox_event.schema_version is '事件模式版本';
comment on column risk_outbox_event.payload_data is '待发布事件报文(JSON)';
comment on column risk_outbox_event.payload_hash is '事件报文SHA-256哈希';
comment on column risk_outbox_event.headers_json is '消息头及路由信息(JSON)';
comment on column risk_outbox_event.trace_id is '链路追踪ID';
comment on column risk_outbox_event.publish_status is '发布状态(PENDING待发布 SENDING发布中 SUCCESS成功 FAIL失败 DEAD死信)';
comment on column risk_outbox_event.retry_count is '已重试次数';
comment on column risk_outbox_event.max_retry_count is '最大重试次数';
comment on column risk_outbox_event.available_time is '可投递时间(毫秒)';
comment on column risk_outbox_event.next_retry_time is '下次重试时间(毫秒)';
comment on column risk_outbox_event.last_retry_time is '最近重试时间(毫秒)';
comment on column risk_outbox_event.published_time is '发布成功时间(毫秒)';
comment on column risk_outbox_event.last_error is '最近发布错误';
comment on column risk_outbox_event.version is '乐观锁';
comment on column risk_outbox_event.create_dept is '创建部门';
comment on column risk_outbox_event.create_by is '创建者';
comment on column risk_outbox_event.create_time is '创建时间(毫秒)';
comment on column risk_outbox_event.update_by is '更新者';
comment on column risk_outbox_event.update_time is '更新时间(毫秒)';
comment on column risk_outbox_event.remark is '备注';
comment on column risk_outbox_event.del_flag is '删除标志(0存在 1删除)';
