-- ----------------------------
-- FolyPay-Plus 信贷风控增强：风险侧新增表、字段与索引（MySQL 8.4 增量）
-- 目标库: ry-risk（polypay_plus_risk），执行前请备份；可与现有数据共存
-- 回滚: ry-risk-enhancement-rollback.sql；重建脚本已同步
-- ----------------------------

-- risk_decision 扩展字段
alter table risk_decision add column decision_domain varchar(32) default '' comment '决策域(CREDIT LOAN LIMIT_ADJUST POSTLOAN FRAUD)';
alter table risk_decision add column disposition_json text default null comment '分层处置及建议值(JSON)';
alter table risk_decision add column suggest_down_payment_rate decimal(10,6) default null comment '建议首付比例';
alter table risk_decision add column suggest_down_payment_amount decimal(18,2) default null comment '建议首付金额';
alter table risk_decision add column earliest_disburse_time datetime(3) default null comment '建议最早放款时间(毫秒)';
alter table risk_decision add column latency_budget_ms bigint(20) default 0 comment '决策时延预算(毫秒)';
alter table risk_decision add column wait_reason varchar(64) default '' comment '等待原因编码';
-- risk_decision_rule_hit 扩展字段
alter table risk_decision_rule_hit add column disposition_json text default null comment '规则输出分层处置(JSON)';
alter table risk_decision_rule_hit add column rule_priority int(11) default 0 comment '规则优先级';
alter table risk_decision_rule_hit add column mutex_group varchar(64) default '' comment '互斥组编码';
-- risk_decision_model 扩展字段
alter table risk_decision_model add column contribution_json text default null comment '模型逐项贡献(JSON)';
alter table risk_decision_model add column degrade_code varchar(64) default '' comment '模型降级编码';
-- risk_strategy_version 扩展字段
alter table risk_strategy_version add column degrade_policy_json text default null comment '策略级异常降级路径配置(JSON)';
-- risk_strategy_node 扩展字段
alter table risk_strategy_node add column node_semantics_json text default null comment '节点语义扩展(矩阵默认行、子树版本等JSON)';
alter table risk_strategy_node add column degrade_path varchar(32) default '' comment '节点异常降级路径(FAIL/MANUAL/WAITING_DATA)';
alter table risk_strategy_node add column timeout_ms bigint(20) default 0 comment '节点超时预算(毫秒)';
-- risk_sample 扩展字段
alter table risk_sample add column auto_generated_flag char(1) default 'N' comment '是否自动回流生成(Y/N)';
alter table risk_sample add column source_decision_version varchar(32) default '' comment '来源决策策略版本';
-- risk_sample_label 扩展字段
alter table risk_sample_label add column auto_matured_flag char(1) default 'N' comment '是否自动成熟(Y/N)';
-- risk_list_entry 扩展字段
alter table risk_list_entry add column list_category varchar(32) default 'PERMANENT' comment '名单分级(PERMANENT永久 OBSERVATION观察 CHALLENGE挑战 WHITELIST白名单)';
alter table risk_list_entry add column appeal_status varchar(16) default 'NONE' comment '申诉状态(NONE无 PENDING待处理 APPROVED已纠正 REJECTED已驳回)';
alter table risk_list_entry add column evidence_fact_id bigint(20) default null comment '关联名单命中事实ID';
alter table risk_list_entry add column review_required_flag char(1) default 'N' comment '是否要求审批(Y/N)';
-- risk_action 扩展字段
alter table risk_action add column dispatch_mode varchar(16) default 'MANUAL' comment '派发模式(MANUAL人工 AUTO自动)';
alter table risk_action add column high_impact_flag char(1) default 'N' comment '高影响处置标志(Y/N)';
alter table risk_sample add unique index uk_risk_sample_decision_type (decision_id, sample_type);
alter table risk_decision add index idx_risk_decision_domain (decision_domain, decision_time);
alter table risk_list_entry add index idx_risk_list_entry_category (list_category, entry_status, expire_time);

-- risk_strategy_release 发布审批强化字段
alter table risk_strategy_release add column submitter varchar(64) default '' comment '提交人';
alter table risk_strategy_release add column required_approvals int(11) default 1 comment '所需审批人数(1单审 2双人复核)';
alter table risk_strategy_release add column second_approver varchar(64) default '' comment '第二审批人';
alter table risk_strategy_release add column second_approval_time datetime(3) default null comment '第二审批时间(毫秒)';
alter table risk_strategy_release add column second_approval_opinion varchar(500) default '' comment '第二审批意见';
alter table risk_strategy_release add column approval_history_json text default null comment '审批与违规尝试记录(JSON)';

-- 影子策略逐请求差异记录表（risk_strategy_shadow_diff）
create table risk_strategy_shadow_diff (
  diff_id bigint(20) not null comment '差异记录ID',
  release_id bigint(20) not null comment '影子发布ID',
  strategy_id bigint(20) default null comment '策略ID',
  strategy_version_id bigint(20) default null comment '策略版本ID',
  strategy_version varchar(32) default '' comment '策略版本号',
  champion_release_id bigint(20) default null comment '冠军发布ID',
  decision_id bigint(20) default null comment '决策ID',
  request_id varchar(128) default '' comment '请求流水或稳定路由键',
  product_id bigint(20) default null comment '产品ID',
  channel varchar(32) default '' comment '渠道',
  decision_time datetime(3) not null comment '决策时间(毫秒)',
  different_flag char(1) default 'N' comment '是否与冠军不同(Y/N)',
  failed_flag char(1) default 'N' comment '影子执行是否失败(Y/N)',
  failure_reason varchar(500) default '' comment '影子失败原因',
  impact_scope text default null comment '失败影响范围(JSON)',
  champion_nodes_json text default null comment '冠军执行节点(JSON)',
  shadow_nodes_json text default null comment '影子执行节点(JSON)',
  result_summary_json text default null comment '差异摘要(JSON)',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (diff_id),
  key idx_risk_shadow_diff_release_time (release_id, decision_time),
  key idx_risk_shadow_diff_group (strategy_version, product_id, channel, decision_time)
) engine=innodb comment = '影子策略逐请求差异记录表';

-- 风险特征事实表（risk_feature_fact）
create table risk_feature_fact (
  fact_id bigint(20) not null comment '事实ID',
  subject_type varchar(32) not null comment '主体类型(CUSTOMER客户 APPLY申请 DEVICE设备 PHONE手机号 IDENTITY证件 ACCOUNT银行账户)',
  subject_hash varchar(64) not null comment '主体哈希(HMAC-SHA256)',
  fact_type varchar(64) not null comment '事实类型(APPLICATION申请 DISBURSEMENT放款 REPAYMENT还款 OVERDUE逾期 BLACKLIST名单 BEHAVIOR行为 DEVICE_DEVICE设备 RELATION关系)',
  fact_code varchar(64) default '' comment '事实编码',
  event_time datetime(3) not null comment '事件发生时间(毫秒)',
  available_time datetime(3) not null comment '数据可用时间(毫秒)',
  source_type varchar(32) default '' comment '来源类型',
  source_id varchar(128) default '' comment '来源记录ID',
  biz_apply_id bigint(20) default null comment '关联申请ID',
  customer_id bigint(20) default null comment '客户ID',
  amount decimal(18,2) default null comment '金额',
  count_value decimal(18,6) default null comment '计数或权重值',
  value_number decimal(38,10) default null comment '数值',
  value_string varchar(500) default '' comment '字符串值',
  value_json text default null comment '扩展值(JSON)',
  currency char(3) default 'MXN' comment '币种',
  data_version varchar(64) default '' comment '数据版本',
  idempotency_key varchar(128) not null comment '幂等键',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (fact_id),
  unique key uk_risk_feature_fact_idem (idempotency_key),
  key idx_risk_feature_fact_subject (subject_type, subject_hash, fact_type, event_time),
  key idx_risk_feature_fact_available (available_time),
  key idx_risk_feature_fact_apply (biz_apply_id),
  key idx_risk_feature_fact_customer (customer_id)
) engine=innodb comment = '风险特征事实表';

-- 特征离线计算快照表（risk_feature_value）
create table risk_feature_value (
  value_id bigint(20) not null comment '特征值ID',
  variable_code varchar(64) not null comment '变量编码',
  variable_version varchar(32) not null comment '变量版本',
  subject_type varchar(32) not null comment '主体类型',
  subject_hash varchar(64) not null comment '主体哈希',
  observation_time datetime(3) not null comment '观察时点(毫秒)',
  available_time datetime(3) not null comment '可用时点(毫秒)',
  window_start_time datetime(3) default null comment '窗口开始时间(毫秒)',
  window_end_time datetime(3) default null comment '窗口结束时间(毫秒)',
  data_type varchar(16) not null comment '数据类型(STRING NUMBER BOOLEAN DATETIME JSON)',
  value_number decimal(38,10) default null comment '数值结果',
  value_string text default null comment '字符串结果',
  value_bool char(1) default null comment '布尔结果(Y/N)',
  value_json text default null comment 'JSON结果',
  count_value bigint(20) default 0 comment '窗口计数',
  avg_per_day decimal(18,6) default null comment '窗口日均值',
  baseline_value decimal(38,10) default null comment '自身历史基线',
  deviation_rate decimal(18,6) default null comment '相对基线偏离度',
  quality_status varchar(32) default 'NORMAL' comment '质量状态',
  missing_reason varchar(32) default 'NONE' comment '缺失原因',
  calc_logic_hash varchar(64) default '' comment '计算逻辑SHA-256',
  engine_version varchar(32) default '' comment '计算引擎版本',
  offline_data_version varchar(64) default '' comment '离线数据版本',
  calc_time datetime(3) default null comment '计算时间(毫秒)',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (value_id),
  unique key uk_risk_feature_value (variable_code, variable_version, subject_type, subject_hash, observation_time),
  key idx_risk_feature_value_subject (subject_type, subject_hash, observation_time),
  key idx_risk_feature_value_variable (variable_code, observation_time)
) engine=innodb comment = '特征离线计算快照表';

-- 风险关系网络节点表（risk_relation_node）
create table risk_relation_node (
  node_id bigint(20) not null comment '节点ID',
  node_type varchar(32) not null comment '节点类型(CUSTOMER DEVICE PHONE IDENTITY ADDRESS BANK_ACCOUNT CONTACT STORE)',
  node_hash varchar(64) not null comment '节点哈希值',
  first_seen_time datetime(3) default null comment '首次出现时间(毫秒)',
  last_seen_time datetime(3) default null comment '最近出现时间(毫秒)',
  risk_flag char(1) default 'N' comment '风险标记(Y/N)',
  risk_level varchar(16) default '' comment '节点风险等级',
  source_count int(11) default 0 comment '引用来源数',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (node_id),
  unique key uk_risk_relation_node (node_type, node_hash),
  key idx_risk_relation_node_seen (node_type, last_seen_time)
) engine=innodb comment = '风险关系网络节点表';

-- 风险关系网络边表（risk_relation_edge）
create table risk_relation_edge (
  edge_id bigint(20) not null comment '边ID',
  source_node_id bigint(20) not null comment '源节点ID',
  target_node_id bigint(20) not null comment '目标节点ID',
  relation_type varchar(32) not null comment '关系类型(SHARED_DEVICE SHARED_PHONE SHARED_ADDRESS CONTACT BANK_ACCOUNT STORE_VISIT)',
  weight decimal(10,6) default 1.000000 comment '关系权重',
  first_seen_time datetime(3) default null comment '首次出现时间(毫秒)',
  last_seen_time datetime(3) default null comment '最近出现时间(毫秒)',
  source_apply_id bigint(20) default null comment '来源申请ID',
  source_decision_id bigint(20) default null comment '来源决策ID',
  source_type varchar(32) default '' comment '来源类型',
  evidence_ref varchar(500) default '' comment '证据引用',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (edge_id),
  unique key uk_risk_relation_edge (source_node_id, target_node_id, relation_type),
  key idx_risk_relation_edge_target (target_node_id, relation_type),
  key idx_risk_relation_edge_seen (last_seen_time)
) engine=innodb comment = '风险关系网络边表';

-- 名单原始命中事实表（risk_list_hit_fact）
create table risk_list_hit_fact (
  hit_fact_id bigint(20) not null comment '命中事实ID',
  subject_type varchar(32) not null comment '主体类型',
  subject_hash varchar(64) not null comment '主体哈希',
  subject_id bigint(20) default null comment '主体业务ID',
  institution_id bigint(20) default null comment '机构ID',
  institution_code varchar(64) default '' comment '机构编码',
  product_id bigint(20) default null comment '产品ID',
  product_code varchar(64) default '' comment '产品编码',
  hit_type varchar(32) not null comment '命中类型(QUERY APPLICATION DISBURSEMENT OVERDUE CURRENT_OVERDUE)',
  hit_status varchar(16) default 'ACTIVE' comment '命中状态(ACTIVE有效 RESOLVED已解决 NORMAL_SETTLED正常结清 EXPIRED已过期)',
  severity varchar(16) default '' comment '严重度',
  hit_time datetime(3) not null comment '命中时间(毫秒)',
  available_time datetime(3) default null comment '数据可用时间(毫秒)',
  source_type varchar(32) default '' comment '来源类型',
  source_ref varchar(128) default '' comment '来源引用',
  raw_identifier_hash varchar(64) default '' comment '原始标识哈希',
  amount decimal(18,2) default null comment '涉及金额',
  currency char(3) default 'MXN' comment '币种',
  overdue_days int(11) default 0 comment '逾期天数',
  idempotency_key varchar(128) not null comment '幂等键',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (hit_fact_id),
  unique key uk_risk_list_hit_fact_idem (idempotency_key),
  key idx_risk_list_hit_fact_subject (subject_type, subject_hash, hit_time),
  key idx_risk_list_hit_fact_inst (institution_id, hit_type, hit_status),
  key idx_risk_list_hit_fact_status (hit_status, hit_time)
) engine=innodb comment = '名单原始命中事实表';

-- 名单样本标签成熟度表（risk_list_label_sample）
create table risk_list_label_sample (
  label_sample_id bigint(20) not null comment '名单样本标签ID',
  hit_fact_id bigint(20) default null comment '名单命中事实ID',
  subject_type varchar(32) not null comment '主体类型',
  subject_hash varchar(64) not null comment '主体哈希',
  institution_id bigint(20) default null comment '机构ID',
  product_id bigint(20) default null comment '产品ID',
  sample_type varchar(32) default 'INSTALLMENT' comment '样本口径(SHORT_LOAN短贷 INSTALLMENT分期)',
  label_status varchar(16) default 'IMMATURE' comment '标签状态(IMMATURE未成熟 MATURE成熟 GREY灰样本 INVALID失效)',
  good_bad_flag varchar(16) default '' comment '好坏标记(GOOD BAD GREY)',
  overdue_days int(11) default 0 comment '逾期天数',
  max_overdue_days int(11) default 0 comment '最大逾期天数',
  observation_time datetime(3) not null comment '观察时点(毫秒)',
  performance_start_time datetime(3) default null comment '表现期开始时间(毫秒)',
  performance_end_time datetime(3) default null comment '表现期结束时间(毫秒)',
  matured_time datetime(3) default null comment '成熟时间(毫秒)',
  point_in_time_status varchar(16) default 'NOT_CHECKED' comment '时点校验状态(NOT_CHECKED PASSED FAILED)',
  source_event_id varchar(64) default '' comment '来源事件编号',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (label_sample_id),
  unique key uk_risk_list_label_sample (hit_fact_id, sample_type, observation_time),
  key idx_risk_list_label_subject (subject_type, subject_hash, observation_time),
  key idx_risk_list_label_maturity (label_status, performance_end_time)
) engine=innodb comment = '名单样本标签成熟度表';

-- 名单特征宽表与评分表（risk_list_feature_wide）
create table risk_list_feature_wide (
  feature_id bigint(20) not null comment '名单特征ID',
  subject_type varchar(32) not null comment '主体类型',
  subject_hash varchar(64) not null comment '主体哈希',
  snapshot_time datetime(3) not null comment '快照时间(毫秒)',
  institution_id bigint(20) default null comment '机构ID',
  product_id bigint(20) default null comment '产品ID',
  scoring_version varchar(32) not null comment '评分版本',
  tier1_hit_count int(11) default 0 comment '高可信近端命中数',
  tier2_hit_count int(11) default 0 comment '中可信命中数',
  tier3_hit_count int(11) default 0 comment '低可信或远期命中数',
  recent_hit_days int(11) default null comment '最近命中距今天数',
  max_severity varchar(16) default '' comment '最大严重度',
  institution_credibility decimal(10,6) default null comment '机构可信度',
  product_similarity decimal(10,6) default null comment '产品相似度',
  raw_score decimal(18,6) default null comment '原始评分',
  list_level varchar(8) default '' comment '名单等级(A-E)',
  detail_json text default null comment '评分构成明细(JSON)',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (feature_id),
  unique key uk_risk_list_feature_wide (subject_type, subject_hash, snapshot_time, scoring_version),
  key idx_risk_list_feature_level (list_level, snapshot_time),
  key idx_risk_list_feature_inst (institution_id)
) engine=innodb comment = '名单特征宽表与评分表';

-- 名单机构维表（risk_list_institution_dim）
create table risk_list_institution_dim (
  institution_id bigint(20) not null comment '机构ID',
  institution_code varchar(64) not null comment '机构编码',
  institution_name varchar(255) not null comment '机构名称',
  institution_level varchar(32) default '' comment '机构层级',
  institution_type varchar(32) default '' comment '机构类型(BANK FINTECH CREDIT_BUREAU RETAIL_CREDIT UNION)',
  country_code char(2) default 'MX' comment '国家代码',
  credibility_score decimal(10,6) default 1.000000 comment '机构可信度',
  dim_status varchar(16) default 'ACTIVE' comment '维度状态(ACTIVE有效 INACTIVE停用)',
  effective_time datetime(3) default null comment '生效时间(毫秒)',
  expire_time datetime(3) default null comment '失效时间(毫秒)',
  version_no int(11) default 1 comment '维度版本',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (institution_id),
  unique key uk_risk_list_institution_code (institution_code),
  key idx_risk_list_institution_type (institution_type, dim_status)
) engine=innodb comment = '名单机构维表';

-- 名单产品维表（risk_list_product_dim）
create table risk_list_product_dim (
  product_dim_id bigint(20) not null comment '产品维度ID',
  product_code varchar(64) not null comment '产品编码',
  product_name varchar(128) default '' comment '产品名称',
  institution_id bigint(20) default null comment '所属机构ID',
  product_type varchar(32) default '' comment '产品类型(CASH SHORT_LOAN INSTALLMENT CREDIT_CARD REVOLVING)',
  term_min int(11) default 0 comment '最小期限',
  term_max int(11) default 0 comment '最大期限',
  installment_count int(11) default 0 comment '期数',
  country_code char(2) default 'MX' comment '国家代码',
  dim_status varchar(16) default 'ACTIVE' comment '维度状态(ACTIVE INACTIVE)',
  effective_time datetime(3) default null comment '生效时间(毫秒)',
  expire_time datetime(3) default null comment '失效时间(毫秒)',
  version_no int(11) default 1 comment '维度版本',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (product_dim_id),
  unique key uk_risk_list_product_code (product_code),
  key idx_risk_list_product_inst (institution_id, product_type, dim_status)
) engine=innodb comment = '名单产品维表';

-- 外部数据预算配额表（risk_external_budget）
create table risk_external_budget (
  budget_id bigint(20) not null comment '预算记录ID',
  datasource_code varchar(64) not null comment '数据源编码',
  period_type varchar(16) default 'DAILY' comment '周期类型(DAILY日 MONTHLY月)',
  budget_date date not null comment '预算周期日期',
  scene_code varchar(32) default '' comment '场景编码',
  product_id bigint(20) default 0 comment '产品ID(0表示全部)',
  quota_limit bigint(20) default 0 comment '调用配额上限(0不限额)',
  used_count bigint(20) default 0 comment '已使用次数',
  cost_limit decimal(18,4) default 0.0000 comment '成本预算上限',
  cost_amount decimal(18,4) default 0.0000 comment '已发生成本',
  alert_threshold decimal(10,6) default 0.800000 comment '告警阈值比例',
  budget_status varchar(16) default 'ACTIVE' comment '预算状态(ACTIVE正常 THROTTLED限流 EXCEEDED超限)',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (budget_id),
  unique key uk_risk_external_budget (datasource_code, period_type, budget_date, scene_code, product_id),
  key idx_risk_external_budget_date (budget_date, datasource_code)
) engine=innodb comment = '外部数据预算配额表';

-- 外部数据结果缓存表（risk_external_cache）
create table risk_external_cache (
  cache_id bigint(20) not null comment '缓存ID',
  datasource_code varchar(64) not null comment '数据源编码',
  subject_type varchar(32) not null comment '主体类型',
  subject_hash varchar(64) not null comment '主体哈希',
  cache_key varchar(128) not null comment '缓存键',
  data_version varchar(64) default '' comment '数据版本',
  response_status varchar(16) default 'SUCCESS' comment '响应状态(SUCCESS成功 TIMEOUT超时 FAILED失败)',
  response_json longtext default null comment '响应报文(JSON,敏感字段加密)',
  response_hash varchar(64) default '' comment '响应SHA-256',
  fetched_time datetime(3) default null comment '获取时间(毫秒)',
  expire_time datetime(3) not null comment '缓存失效时间(毫秒)',
  cost_amount decimal(18,4) default 0.0000 comment '本次调用成本',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (cache_id),
  unique key uk_risk_external_cache_key (cache_key),
  key idx_risk_external_cache_subject (datasource_code, subject_type, subject_hash),
  key idx_risk_external_cache_expire (expire_time)
) engine=innodb comment = '外部数据结果缓存表';

-- 模型监控快照表（risk_model_monitor_snapshot）
create table risk_model_monitor_snapshot (
  snapshot_id bigint(20) not null comment '监控快照ID',
  model_id bigint(20) not null comment '模型ID',
  model_version_id bigint(20) not null comment '模型版本ID',
  model_code varchar(64) not null comment '模型编码',
  model_version varchar(32) not null comment '模型版本',
  window_type varchar(16) default 'DAILY' comment '窗口类型(DAILY WEEKLY MONTHLY)',
  window_start_time datetime(3) not null comment '窗口开始时间(毫秒)',
  window_end_time datetime(3) not null comment '窗口结束时间(毫秒)',
  sample_count bigint(20) default 0 comment '观察样本数',
  mature_sample_count bigint(20) default 0 comment '成熟样本数',
  psi decimal(18,6) default null comment 'PSI稳定性指标',
  ks decimal(18,6) default null comment 'KS区分度指标',
  auc decimal(18,6) default null comment 'AUC区分度指标',
  calibration decimal(18,6) default null comment '校准指标',
  alert_level varchar(16) default 'NORMAL' comment '告警级别(NORMAL正常 WARN预警 BREACH越界)',
  metrics_json text default null comment '完整指标(JSON)',
  report_uri varchar(500) default '' comment '监控报告URI',
  create_dept bigint(20) default null comment '创建部门',
  create_by bigint(20) default null comment '创建者',
  create_time datetime(3) default null comment '创建时间(毫秒)',
  update_by bigint(20) default null comment '更新者',
  update_time datetime(3) default null comment '更新时间(毫秒)',
  remark varchar(500) default null comment '备注',
  del_flag char(1) default '0' comment '删除标志(0存在 1删除)',
  primary key (snapshot_id),
  unique key uk_risk_model_monitor_snapshot (model_version_id, window_type, window_start_time),
  key idx_risk_model_monitor_alert (alert_level, window_end_time),
  key idx_risk_model_monitor_model (model_id, window_end_time)
) engine=innodb comment = '模型监控快照表';
