-- ----------------------------
-- FolyPay-Plus 信贷系统（墨西哥海外个人信贷）
-- 目标库: ry-credit (需先手工建库, 本脚本不含 CREATE DATABASE)
-- 建表标准: 与 ry-cloud.sql 一致 (bigint 主键 + 审计字段 + del_flag + 注释)
-- 金额 decimal(18,2), 利率 decimal(10,6) 存小数(日利率=年利率/360), 币种 char(3) 默认 MXN
-- ----------------------------

-- ----------------------------
-- 1、信贷产品配置表
-- ----------------------------
create table credit_product (
  product_id        bigint(20)      not null                   comment '产品ID',
  product_code      varchar(64)     not null                   comment '产品编码(唯一)',
  product_name      varchar(128)    default ''                 comment '产品名称(管理端)',
  product_name_es   varchar(128)    default ''                 comment '西班牙语产品名(面向客户)',
  product_type      varchar(32)     default ''                 comment '产品类型(CASH现金消费贷 INSTALLMENT消费分期 BUSINESS个人经营贷)',
  currency          char(3)         default 'MXN'              comment '币种(默认MXN)',
  credit_mode       varchar(16)     default 'CYCLE'            comment '额度模式(CYCLE循环 SINGLE单笔)',
  min_amount        decimal(18,2)   default 0.00               comment '最小授信额度',
  max_amount        decimal(18,2)   default 0.00               comment '最大授信额度',
  min_term          int(11)         default 0                  comment '最小期限(期数)',
  max_term          int(11)         default 0                  comment '最大期限(期数)',
  term_unit         varchar(16)     default 'MONTH'            comment '期限单位(MONTH月 DAY天)',
  interest_rate     decimal(10,6)   default 0.000000           comment '年利率(小数)',
  cat_rate          decimal(10,6)   default 0.000000           comment 'CAT总年化成本(墨西哥强制披露)',
  overdue_rate      decimal(10,6)   default 0.000000           comment '逾期罚息年利率',
  late_fee          decimal(18,2)   default 0.00               comment '滞纳金(固定)',
  tax_rate          decimal(10,6)   default 0.000000           comment '税率(IVA增值税)',
  fee_rate          decimal(10,6)   default 0.000000           comment '服务/手续费率',
  repay_method      varchar(32)     default ''                 comment '还款方式(EQUAL_INSTALLMENT等额本息 EQUAL_PRINCIPAL等额本金 INTEREST_FIRST先息后本 DAILY随借随还)',
  support_channels  varchar(128)    default ''                 comment '支持还款渠道(SPEI/OXXO/CARD,逗号分隔)',
  grace_days        int(11)         default 0                  comment '宽限期(天)',
  effective_date    datetime                                 comment '产品生效日',
  expire_date       datetime                                 comment '产品失效日',
  biz_status        varchar(32)     default 'DRAFT'            comment '产品状态(DRAFT草稿 ON_SHELF上架 OFF_SHELF下架 ARCHIVED归档)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (product_id),
  unique key uk_credit_product_code (product_code)
) engine=innodb comment = '信贷产品配置表';

-- ----------------------------
-- 2、信贷客户信息表
-- ----------------------------
create table credit_customer (
  customer_id       bigint(20)      not null                   comment '客户ID',
  customer_no       varchar(64)     default ''                 comment '客户编号',
  user_id           bigint(20)      default null               comment '关联平台用户ID(sys_user)',
  customer_name     varchar(128)    default ''                 comment '姓名(脱敏)',
  curp              varchar(18)     default ''                 comment 'CURP人口登记唯一码(墨西哥主证件)',
  rfc               varchar(13)     default ''                 comment 'RFC税号',
  ine               varchar(20)     default ''                 comment 'INE选举身份证号',
  gender            char(1)         default '2'                comment '性别(0男 1女 2未知)',
  birthday          datetime                                 comment '出生日期',
  mobile            varchar(20)     default ''                 comment '手机号(含+52国家码)',
  email             varchar(64)     default ''                 comment '邮箱',
  state             varchar(64)     default ''                 comment '州(墨西哥地址)',
  municipality      varchar(64)     default ''                 comment '市(墨西哥地址)',
  colonia           varchar(64)     default ''                 comment '社区(墨西哥地址)',
  postal_code       varchar(10)     default ''                 comment '邮编CP',
  street            varchar(128)    default ''                 comment '街道门牌',
  clabe             varchar(18)     default ''                 comment 'CLABE银行标准账号(放款/扣款,18位)',
  bank_code         varchar(8)      default ''                 comment '银行代码',
  bank_name         varchar(64)     default ''                 comment '银行名称',
  occupation        varchar(64)     default ''                 comment '职业',
  monthly_income    decimal(18,2)   default 0.00               comment '月收入(还款能力)',
  buro_score        int(11)         default null               comment 'Buro de Credito征信评分(模拟)',
  kyc_level         varchar(16)     default ''                 comment 'KYC等级',
  ine_front_url     varchar(255)    default ''                 comment 'INE证件正面照(OSS)',
  ine_back_url      varchar(255)    default ''                 comment 'INE证件背面照(OSS)',
  selfie_url        varchar(255)    default ''                 comment '活体自拍照(OSS)',
  device_id         varchar(128)    default ''                 comment '设备指纹(反欺诈)',
  register_ip       varchar(128)    default ''                 comment '注册IP',
  register_channel  varchar(32)     default ''                 comment '进件渠道(App/Web/API)',
  lang              varchar(8)      default 'es'               comment '语言偏好(es西语 en英语)',
  process_status    varchar(32)     default 'PENDING'          comment 'KYC流程状态(PENDING待认证 PROCESSING认证中 SUCCESS成功 FAIL失败)',
  biz_status        varchar(32)     default 'POTENTIAL'        comment '客户状态(POTENTIAL潜在 NORMAL正常 FROZEN冻结 BLACKLIST黑名单 CANCELED注销)',
  partner_req_no    varchar(64)     default ''                 comment '合作方请求流水号(进件)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (customer_id),
  unique key uk_credit_customer_curp (curp),
  key idx_credit_customer_user_id (user_id),
  key idx_credit_customer_mobile (mobile)
) engine=innodb comment = '信贷客户信息表';

-- ----------------------------
-- 3、授信申请表
-- ----------------------------
create table credit_apply (
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  apply_no          varchar(64)     default ''                 comment '授信申请编号',
  customer_id       bigint(20)      not null                   comment '客户ID',
  product_id        bigint(20)      not null                   comment '产品ID',
  apply_amount      decimal(18,2)   default 0.00               comment '申请额度',
  currency          char(3)         default 'MXN'              comment '币种',
  apply_term        int(11)         default 0                  comment '申请期限(期数)',
  purpose           varchar(255)    default ''                 comment '贷款用途',
  apply_channel     varchar(32)     default ''                 comment '进件渠道',
  apply_ip          varchar(128)    default ''                 comment '申请IP',
  device_id         varchar(128)    default ''                 comment '设备指纹',
  buro_score        int(11)         default null               comment '授信时征信评分',
  risk_score        int(11)         default null               comment '风控评分',
  risk_result       varchar(32)     default ''                 comment '风控结果',
  approve_amount    decimal(18,2)   default null               comment '核准额度',
  approve_term      int(11)         default null               comment '核准期限',
  approver          varchar(64)     default ''                 comment '审批人',
  approve_time      datetime                                 comment '审批时间',
  approve_opinion   varchar(500)    default ''                 comment '审批意见',
  expire_date       datetime                                 comment '授信到期日',
  partner_req_no    varchar(64)     default ''                 comment '合作方请求流水号',
  process_status    varchar(32)     default 'PENDING'          comment '流程状态(PENDING待审批 PROCESSING审批中 SUCCESS成功 FAIL失败 CANCELED撤销)',
  biz_status        varchar(32)     default 'APPLYING'         comment '业务状态(APPLYING申请中 REJECTED已拒绝 EFFECTIVE已生效 EXPIRED已到期 INVALID已失效)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (apply_id),
  key idx_credit_apply_customer (customer_id),
  key idx_credit_apply_product (product_id),
  key idx_credit_apply_partner_req (partner_req_no)
) engine=innodb comment = '授信申请表';

-- ----------------------------
-- 4、授信合同表
-- ----------------------------
create table credit_contract (
  contract_id       bigint(20)      not null                   comment '授信合同ID(credit_contract_id)',
  contract_no       varchar(64)     default ''                 comment '授信合同编号',
  apply_id          bigint(20)      not null                   comment '关联授信申请ID',
  customer_id       bigint(20)      not null                   comment '客户ID',
  product_id        bigint(20)      not null                   comment '产品ID',
  contract_amount   decimal(18,2)   default 0.00               comment '合同额度',
  currency          char(3)         default 'MXN'              comment '币种',
  interest_rate     decimal(10,6)   default 0.000000           comment '执行年利率',
  cat_rate          decimal(10,6)   default 0.000000           comment 'CAT总年化成本',
  sign_date         datetime                                 comment '签订日期',
  effective_date    datetime                                 comment '生效日期',
  expire_date       datetime                                 comment '到期日期',
  file_url          varchar(255)    default ''                 comment '西班牙语合同文件(OSS)',
  partner_req_no    varchar(64)     default ''                 comment '合作方请求流水号',
  process_status    varchar(32)     default 'SIGNED'           comment '签约流程状态(SIGNING签约中 SIGNED签约成功 SIGN_FAIL签约失败)',
  biz_status        varchar(32)     default 'EFFECTIVE'        comment '合同状态(EFFECTIVE生效 EXPIRED到期 TERMINATED终止 INVALID失效)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (contract_id),
  key idx_credit_contract_apply (apply_id),
  key idx_credit_contract_customer (customer_id)
) engine=innodb comment = '授信合同表';

-- ----------------------------
-- 5、额度账户表
-- ----------------------------
create table credit_line (
  line_id           bigint(20)      not null                   comment '额度账户ID',
  credit_contract_id bigint(20)     not null                   comment '关联授信合同ID',
  customer_id       bigint(20)      not null                   comment '客户ID',
  product_id        bigint(20)      not null                   comment '产品ID',
  total_amount      decimal(18,2)   default 0.00               comment '授信总额度',
  used_amount       decimal(18,2)   default 0.00               comment '已用额度',
  available_amount  decimal(18,2)   default 0.00               comment '可用额度',
  frozen_amount     decimal(18,2)   default 0.00               comment '冻结额度',
  currency          char(3)         default 'MXN'              comment '币种',
  effective_date    datetime                                 comment '生效日期',
  expire_date       datetime                                 comment '到期日期',
  version           int(11)         default 0                  comment '乐观锁(额度并发控制)',
  biz_status        varchar(32)     default 'NORMAL'           comment '额度状态(NORMAL正常 FROZEN冻结 EXPIRED到期 CLOSED销户)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (line_id),
  key idx_credit_line_contract (credit_contract_id),
  key idx_credit_line_customer (customer_id)
) engine=innodb comment = '额度账户表';

-- ----------------------------
-- 6、用信申请表
-- ----------------------------
create table loan_apply (
  loan_apply_id     bigint(20)      not null                   comment '用信申请ID',
  apply_no          varchar(64)     default ''                 comment '用信申请编号',
  credit_contract_id bigint(20)     not null                   comment '关联授信合同ID',
  line_id           bigint(20)      not null                   comment '额度账户ID',
  customer_id       bigint(20)      not null                   comment '客户ID',
  product_id        bigint(20)      not null                   comment '产品ID',
  loan_amount       decimal(18,2)   default 0.00               comment '借款金额',
  currency          char(3)         default 'MXN'              comment '币种',
  loan_term         int(11)         default 0                  comment '借款期数',
  repay_method      varchar(32)     default ''                 comment '还款方式',
  interest_rate     decimal(10,6)   default 0.000000           comment '执行年利率',
  purpose           varchar(255)    default ''                 comment '借款用途',
  apply_channel     varchar(32)     default ''                 comment '进件渠道',
  device_id         varchar(128)    default ''                 comment '设备指纹',
  approver          varchar(64)     default ''                 comment '审批人',
  approve_time      datetime                                 comment '审批时间',
  approve_opinion   varchar(500)    default ''                 comment '审批意见',
  partner_req_no    varchar(64)     default ''                 comment '合作方请求流水号',
  process_status    varchar(32)     default 'PENDING'          comment '流程状态(PENDING待审批 PROCESSING审批中 SUCCESS成功 FAIL失败 CANCELED撤销)',
  biz_status        varchar(32)     default 'APPLYING'         comment '业务状态(APPLYING申请中 REJECTED已拒绝 TO_DISBURSE待放款 DISBURSED已放款 REPAYING还款中 SETTLED已结清 INVALID已失效)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (loan_apply_id),
  key idx_loan_apply_contract (credit_contract_id),
  key idx_loan_apply_customer (customer_id),
  key idx_loan_apply_partner_req (partner_req_no)
) engine=innodb comment = '用信申请表';

-- ----------------------------
-- 7、用信合同表(借据)
-- ----------------------------
create table loan_contract (
  loan_contract_id  bigint(20)      not null                   comment '用信合同ID',
  bill_no           varchar(64)     not null                   comment '借据编号(系统唯一,真正的借据号)',
  contract_no       varchar(64)     default ''                 comment '借款合同上的标志编号(合同文本编号)',
  credit_contract_id bigint(20)     not null                   comment '关联授信合同ID',
  loan_apply_id     bigint(20)      not null                   comment '关联用信申请ID',
  line_id           bigint(20)      not null                   comment '额度账户ID',
  customer_id       bigint(20)      not null                   comment '客户ID',
  product_id        bigint(20)      not null                   comment '产品ID',
  principal         decimal(18,2)   default 0.00               comment '放款本金',
  currency          char(3)         default 'MXN'              comment '币种',
  interest_rate     decimal(10,6)   default 0.000000           comment '执行年利率',
  cat_rate          decimal(10,6)   default 0.000000           comment 'CAT总年化成本',
  repay_method      varchar(32)     default ''                 comment '还款方式',
  loan_term         int(11)         default 0                  comment '借款期数',
  total_interest    decimal(18,2)   default 0.00               comment '总利息',
  total_tax         decimal(18,2)   default 0.00               comment '总税费(IVA)',
  total_amount      decimal(18,2)   default 0.00               comment '本息费合计',
  disburse_time     datetime                                 comment '放款时间',
  disburse_clabe    varchar(18)     default ''                 comment '放款CLABE账户',
  disburse_channel  varchar(32)     default ''                 comment '放款渠道(SPEI)',
  disburse_trans_no varchar(64)     default ''                 comment '放款通道流水号(SPEI参考号)',
  settle_time       datetime                                 comment '结清时间',
  partner_req_no    varchar(64)     default ''                 comment '合作方请求流水号',
  process_status    varchar(32)     default 'DISBURSING'       comment '放款流程状态(DISBURSING放款中 DISBURSED放款成功 DISBURSE_FAIL放款失败)',
  biz_status        varchar(32)     default 'EFFECTIVE'        comment '合同状态(EFFECTIVE生效 REPAYING还款中 SETTLED结清 EARLY_SETTLED提前结清 OVERDUE逾期 TERMINATED终止)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (loan_contract_id),
  unique key uk_loan_contract_bill_no (bill_no),
  key idx_loan_contract_credit (credit_contract_id),
  key idx_loan_contract_customer (customer_id)
) engine=innodb comment = '用信合同表(借据)';

-- ----------------------------
-- 8、还款计划表
-- ----------------------------
create table repay_schedule (
  schedule_id       bigint(20)      not null                   comment '还款计划ID',
  loan_contract_id  bigint(20)      not null                   comment '关联用信合同ID(借据)',
  credit_contract_id bigint(20)     not null                   comment '关联授信合同ID',
  period            int(11)         default 0                  comment '期次',
  due_date          datetime                                 comment '应还日期',
  principal         decimal(18,2)   default 0.00               comment '应还本金',
  interest          decimal(18,2)   default 0.00               comment '应还利息',
  fee               decimal(18,2)   default 0.00               comment '应还费用',
  tax               decimal(18,2)   default 0.00               comment '应还税费(IVA)',
  overdue_fee       decimal(18,2)   default 0.00               comment '罚息/滞纳金',
  paid_principal    decimal(18,2)   default 0.00               comment '已还本金',
  paid_interest     decimal(18,2)   default 0.00               comment '已还利息',
  paid_fee          decimal(18,2)   default 0.00               comment '已还费用',
  paid_tax          decimal(18,2)   default 0.00               comment '已还税费',
  remain_amount     decimal(18,2)   default 0.00               comment '剩余应还',
  oxxo_reference    varchar(32)     default ''                 comment '本期OXXO付款参考号',
  settle_date       datetime                                 comment '实际结清日',
  partner_req_no    varchar(64)     default ''                 comment '合作方请求流水号',
  biz_status        varchar(32)     default 'NOT_DUE'          comment '计划状态(NOT_DUE未到期 DUE待还款 PARTIAL部分还款 PAID已还清 OVERDUE逾期)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (schedule_id),
  key idx_repay_schedule_loan (loan_contract_id),
  key idx_repay_schedule_credit (credit_contract_id)
) engine=innodb comment = '还款计划表';

-- ----------------------------
-- 9、还款申请表
-- ----------------------------
create table repay_apply (
  repay_apply_id    bigint(20)      not null                   comment '还款申请ID',
  apply_no          varchar(64)     default ''                 comment '还款申请编号',
  loan_contract_id  bigint(20)      not null                   comment '关联用信合同ID(借据)',
  credit_contract_id bigint(20)     not null                   comment '关联授信合同ID',
  customer_id       bigint(20)      not null                   comment '客户ID',
  repay_type        varchar(32)     default 'NORMAL'           comment '还款类型(NORMAL按期 PARTIAL部分提前 EARLY提前结清 OVERDUE逾期还款)',
  repay_amount      decimal(18,2)   default 0.00               comment '还款金额',
  currency          char(3)         default 'MXN'              comment '币种',
  pay_channel       varchar(32)     default ''                 comment '还款渠道(SPEI转账 OXXO现金 CARD卡扣 DOMICILIACION自动扣款)',
  clabe             varchar(18)     default ''                 comment '扣款CLABE(卡扣时)',
  oxxo_reference    varchar(32)     default ''                 comment 'OXXO参考号(OXXO还款)',
  payment_trans_no  varchar(128)    default null               comment '支付通道扣款流水号',
  repay_time        datetime                                 comment '申请时间',
  verify_time       datetime                                 comment '核销时间',
  partner_req_no    varchar(64)     default ''                 comment '合作方请求流水号',
  process_status    varchar(32)     default 'PENDING'          comment '扣款流程状态(PENDING待扣款 PROCESSING扣款中 SUCCESS成功 FAIL失败)',
  biz_status        varchar(32)     default 'TO_VERIFY'        comment '核销状态(TO_VERIFY待核销 VERIFIED已核销 REVERSED已冲正)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (repay_apply_id),
  key idx_repay_apply_loan (loan_contract_id),
  key idx_repay_apply_credit (credit_contract_id),
  key idx_repay_apply_partner_req (partner_req_no)
) engine=innodb comment = '还款申请表';

-- ----------------------------
-- 10、还款流水表
-- ----------------------------
create table repay_record (
  record_id         bigint(20)      not null                   comment '还款流水ID',
  repay_apply_id    bigint(20)      not null                   comment '关联还款申请ID',
  loan_contract_id  bigint(20)      not null                   comment '关联用信合同ID(借据)',
  credit_contract_id bigint(20)     not null                   comment '关联授信合同ID',
  schedule_id       bigint(20)      default null               comment '关联还款计划ID(逐期核销)',
  customer_id       bigint(20)      not null                   comment '客户ID',
  amount            decimal(18,2)   default 0.00               comment '还款总额',
  currency          char(3)         default 'MXN'              comment '币种',
  principal_amount  decimal(18,2)   default 0.00               comment '核销本金',
  interest_amount   decimal(18,2)   default 0.00               comment '核销利息',
  fee_amount        decimal(18,2)   default 0.00               comment '核销费用',
  tax_amount        decimal(18,2)   default 0.00               comment '核销税费',
  overdue_amount    decimal(18,2)   default 0.00               comment '核销罚息',
  pay_channel       varchar(32)     default ''                 comment '还款渠道',
  trans_no          varchar(64)     default ''                 comment '通道流水号(SPEI/OXXO)',
  repay_time        datetime                                 comment '还款时间',
  partner_req_no    varchar(64)     default ''                 comment '合作方请求流水号',
  biz_status        varchar(32)     default 'SUCCESS'          comment '流水状态(SUCCESS成功 REVERSED已冲正)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (record_id),
  key idx_repay_record_loan (loan_contract_id),
  key idx_repay_record_credit (credit_contract_id),
  key idx_repay_record_apply (repay_apply_id)
) engine=innodb comment = '还款流水表';

-- ----------------------------
-- 11、流程节点执行记录表(可审计)
-- ----------------------------
create table flow_node_log (
  log_id            bigint(20)      not null                   comment '记录ID',
  chain_code        varchar(64)     default ''                 comment '流程链编码(credit_audit_chain等)',
  biz_type          varchar(32)     default ''                 comment '业务类型(CREDIT授信 LOAN用信 DISBURSE放款 REPAY还款 POSTLOAN贷后)',
  biz_id            bigint(20)      default null               comment '业务单据ID',
  biz_no            varchar(64)     default ''                 comment '业务单据号',
  node_id           varchar(64)     default ''                 comment '节点ID(component名)',
  node_name         varchar(128)    default ''                 comment '节点名称',
  node_seq          int(11)         default 0                  comment '节点执行顺序',
  node_status       varchar(16)     default ''                 comment '节点状态(SUCCESS成功 FAIL失败 SKIP跳过)',
  input_data        text                                     comment '入参快照(json)',
  output_data       text                                     comment '出参快照(json)',
  error_msg         varchar(1000)   default ''                 comment '失败原因',
  cost_time         bigint(20)      default 0                  comment '耗时(毫秒)',
  start_time        datetime                                 comment '开始时间',
  end_time          datetime                                 comment '结束时间',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (log_id),
  key idx_flow_node_log_biz (biz_type, biz_no),
  key idx_flow_node_log_chain (chain_code)
) engine=innodb comment = '流程节点执行记录表';

-- ----------------------------
-- 12、审批记录表
-- ----------------------------
create table approve_log (
  log_id            bigint(20)      not null                   comment '记录ID',
  biz_type          varchar(32)     default ''                 comment '业务类型(CREDIT授信 LOAN用信 REPAY还款)',
  biz_id            bigint(20)      default null               comment '业务单据ID',
  biz_no            varchar(64)     default ''                 comment '业务单据号',
  node              varchar(64)     default ''                 comment '审批节点',
  approver          varchar(64)     default ''                 comment '审批人',
  action            varchar(32)     default ''                 comment '审批动作(APPROVE通过 REJECT拒绝 RETURN退回)',
  opinion           varchar(500)    default ''                 comment '审批意见',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (log_id),
  key idx_approve_log_biz (biz_type, biz_no)
) engine=innodb comment = '审批记录表';

-- ----------------------------
-- 13、额度变动流水表
-- ----------------------------
create table credit_line_log (
  log_id            bigint(20)      not null                   comment '记录ID',
  line_id           bigint(20)      not null                   comment '额度账户ID',
  change_type       varchar(32)     default ''                 comment '变动类型(OCCUPY占用 RELEASE释放 ADJUST调整 FREEZE冻结 UNFREEZE解冻 EXPIRE到期)',
  change_amount     decimal(18,2)   default 0.00               comment '变动金额(正/负)',
  before_total      decimal(18,2)   default 0.00               comment '变动前总额度',
  after_total       decimal(18,2)   default 0.00               comment '变动后总额度',
  before_used       decimal(18,2)   default 0.00               comment '变动前已用额度',
  after_used        decimal(18,2)   default 0.00               comment '变动后已用额度',
  before_available  decimal(18,2)   default 0.00               comment '变动前可用额度',
  after_available   decimal(18,2)   default 0.00               comment '变动后可用额度',
  before_frozen     decimal(18,2)   default 0.00               comment '变动前冻结额度',
  after_frozen      decimal(18,2)   default 0.00               comment '变动后冻结额度',
  change_reason     varchar(255)    default ''                 comment '变更原因',
  ref_type          varchar(32)     default ''                 comment '关联单据类型(LOAN用信 REPAY还款 ADJUST调整)',
  ref_no            varchar(64)     default ''                 comment '关联单据号',
  operator          varchar(64)     default ''                 comment '操作人(系统/人工)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (log_id),
  key idx_credit_line_log_line (line_id)
) engine=innodb comment = '额度变动流水表';

-- ----------------------------
-- 14、单据状态变更记录表
-- ----------------------------
create table biz_status_log (
  log_id            bigint(20)      not null                   comment '记录ID',
  biz_type          varchar(32)     default ''                 comment '业务类型(CREDIT授信 LOAN用信 REPAY还款等)',
  biz_id            bigint(20)      default null               comment '业务单据ID',
  biz_no            varchar(64)     default ''                 comment '业务单据号',
  field             varchar(32)     default ''                 comment '状态字段(process_status/biz_status)',
  from_status       varchar(32)     default ''                 comment '变更前状态',
  to_status         varchar(32)     default ''                 comment '变更后状态(兼容业务状态)',
  from_process_status varchar(32)   default null               comment '变更前过程状态',
  to_process_status varchar(32)     default null               comment '变更后过程状态',
  from_biz_status   varchar(32)     default null               comment '变更前业务状态',
  to_biz_status     varchar(32)     default null               comment '变更后业务状态',
  action            varchar(64)     default ''                 comment '业务动作',
  risk_decision_id  bigint(20)      default null               comment '关联风险决策号',
  event_id          varchar(128)    default null               comment '关联事件或回写编号',
  occurred_time     datetime                                 comment '业务事实发生时间',
  change_reason     varchar(255)    default ''                 comment '变更原因',
  operator          varchar(64)     default ''                 comment '操作人',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (log_id),
  key idx_biz_status_log_biz (biz_type, biz_no)
) engine=innodb comment = '单据状态变更记录表';

-- ----------------------------
-- 15、催收记录表
-- ----------------------------
create table collection_record (
  record_id         bigint(20)      not null                   comment '催收记录ID',
  loan_contract_id  bigint(20)      not null                   comment '关联用信合同ID(借据)',
  customer_id       bigint(20)      not null                   comment '客户ID',
  schedule_id       bigint(20)      default null               comment '逾期还款计划ID',
  overdue_days      int(11)         default 0                  comment '逾期天数',
  collection_type   varchar(32)     default ''                 comment '催收方式(SMS短信 CALL电话 WHATSAPP EMAIL邮件 FIELD外访)',
  collector         varchar(64)     default ''                 comment '催收人/外包机构',
  collection_result varchar(32)     default ''                 comment '催收结果(承诺还款/失联/拒还等)',
  promise_date      datetime                                 comment '承诺还款日',
  content           varchar(500)    default ''                 comment '催收内容',
  attachment_url    varchar(255)    default ''                 comment '附件(通话录音/聊天截图,OSS)',
  next_follow_time  datetime                                 comment '下次跟进时间',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (record_id),
  key idx_collection_record_loan (loan_contract_id),
  key idx_collection_record_customer (customer_id)
) engine=innodb comment = '催收记录表';

-- ----------------------------
-- 16、自然人客户主档表(稳定, 证件号码唯一, 跨申请复用)
-- ----------------------------
create table customer_info (
  customer_id       bigint(20)      not null                   comment '自然人客户ID',
  document_type     varchar(16)     default ''                 comment '证件类型(INE/CURP/RFC/PASSPORT/NSS)',
  document_number   varchar(64)     default ''                 comment '证件号码(自然人唯一标识,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(脱敏)',
  curp              varchar(18)     default ''                 comment 'CURP人口登记唯一码(加密)',
  rfc               varchar(13)     default ''                 comment 'RFC税号',
  ine               varchar(20)     default ''                 comment 'INE选举身份证号',
  gender            char(1)         default '2'                comment '性别(0男 1女 2未知)',
  birthday          datetime                                 comment '出生日期',
  nationality       varchar(32)     default ''                 comment '国籍',
  birth_state       varchar(64)     default ''                 comment '出生州',
  marital_status    varchar(16)     default ''                 comment '婚姻状况',
  dependents        int(11)         default 0                  comment '赡养人数',
  education_level   varchar(32)     default ''                 comment '学历',
  mobile            varchar(20)     default ''                 comment '手机号(含+52,加密)',
  email             varchar(64)     default ''                 comment '邮箱',
  lang              varchar(8)      default 'es'               comment '语言偏好(es/en)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (customer_id),
  unique key uk_customer_info_doc (document_number)
) engine=innodb comment = '自然人客户主档表(稳定)';

-- ----------------------------
-- 17、进件原始报文快照表
-- ----------------------------
create table credit_apply_payload (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID',
  seq_no            varchar(64)     default ''                 comment '请求流水号(幂等键)',
  partner_req_no    varchar(64)     default ''                 comment '合作方请求流水号',
  payload           text                                     comment '原始进件报文JSON',
  receive_time      datetime                                 comment '接收时间',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  unique key uk_credit_apply_payload_seq (seq_no),
  key idx_credit_apply_payload_apply (apply_id)
) engine=innodb comment = '进件原始报文快照表';

-- ----------------------------
-- 18、进件工作信息表(业务级, 每次进件快照)
-- ----------------------------
create table credit_customer_employment (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  employment_type   varchar(32)     default ''                 comment '就业类型(formal/informal/independiente/jubilado)',
  employer_name     varchar(128)    default ''                 comment '雇主名称',
  employer_rfc      varchar(13)     default ''                 comment '雇主RFC税号',
  occupation        varchar(64)     default ''                 comment '职业',
  industry          varchar(64)     default ''                 comment '行业',
  monthly_income    decimal(18,2)   default 0.00               comment '月收入',
  income_proof_type varchar(32)     default ''                 comment '收入证明类型(nomina/efectivo/otros)',
  seniority_months  int(11)         default 0                  comment '工龄(月)',
  pay_frequency     varchar(16)     default ''                 comment '发薪频率(semanal/quincenal/mensual)',
  company_address   varchar(255)    default ''                 comment '公司地址',
  company_phone     varchar(20)     default ''                 comment '公司电话',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_emp_apply (apply_id),
  key idx_credit_emp_customer (customer_id)
) engine=innodb comment = '进件工作信息表';

-- ----------------------------
-- 19、进件地址信息表(业务级, 1:N)
-- ----------------------------
create table credit_customer_address (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  address_type      varchar(16)     default ''                 comment '地址类型(HOME住址 WORK工作地址)',
  state             varchar(64)     default ''                 comment '州',
  municipality      varchar(64)     default ''                 comment '市/区',
  colonia           varchar(64)     default ''                 comment '社区',
  street            varchar(128)    default ''                 comment '街道',
  num_exterior      varchar(16)     default ''                 comment '门牌号(外)',
  num_interior      varchar(16)     default ''                 comment '门牌号(内)',
  postal_code       varchar(10)     default ''                 comment '邮编CP',
  reference         varchar(255)    default ''                 comment '参考地标',
  years_at_address  int(11)         default 0                  comment '居住年限',
  residence_type    varchar(16)     default ''                 comment '房屋性质(propia/rentada/familiar)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_addr_apply (apply_id),
  key idx_credit_addr_customer (customer_id)
) engine=innodb comment = '进件地址信息表';

-- ----------------------------
-- 20、进件银行账户表(业务级, 1:N)
-- ----------------------------
create table credit_customer_bank (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  clabe             varchar(18)     default ''                 comment 'CLABE银行标准账号(18位,加密)',
  bank_code         varchar(8)      default ''                 comment '银行代码',
  bank_name         varchar(64)     default ''                 comment '银行名称',
  account_type      varchar(16)     default ''                 comment '账户类型(debito/nomina)',
  debit_card_no     varchar(20)     default ''                 comment '借记卡号(加密)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_bank_apply (apply_id),
  key idx_credit_bank_customer (customer_id)
) engine=innodb comment = '进件银行账户表';

-- ----------------------------
-- 21、进件影像/证件资料表(业务级, 1:N)
-- ----------------------------
create table credit_customer_document (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  doc_type          varchar(32)     default ''                 comment '影像类型(INE_FRONT/INE_BACK/CURP/ADDRESS_PROOF/INCOME_PROOF/SELFIE/BANK_CARD)',
  file_url          varchar(255)    default ''                 comment '文件URL(OSS)',
  ocr_result        text                                     comment 'OCR识别结果(json)',
  quality_score     decimal(5,2)    default null               comment '影像质量分',
  anti_fake_result  varchar(64)     default ''                 comment '防伪校验结果',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_doc_apply (apply_id),
  key idx_credit_doc_customer (customer_id)
) engine=innodb comment = '进件影像/证件资料表';

-- ----------------------------
-- 22、进件设备/行为信息表(业务级)
-- ----------------------------
create table credit_customer_device (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  device_id         varchar(128)    default ''                 comment '设备指纹(加密)',
  brand             varchar(32)     default ''                 comment '品牌',
  model             varchar(64)     default ''                 comment '型号',
  os                varchar(16)     default ''                 comment '操作系统(Android/iOS)',
  os_version        varchar(16)     default ''                 comment '操作系统版本',
  imei              varchar(32)     default ''                 comment 'IMEI(加密)',
  idfa              varchar(64)     default ''                 comment 'IDFA(iOS广告标识)',
  gaid              varchar(64)     default ''                 comment 'GAID(Android广告标识)',
  ip                varchar(128)    default ''                 comment 'IP地址',
  longitude         decimal(10,6)   default null               comment '经度',
  latitude          decimal(10,6)   default null               comment '纬度',
  sim_operator      varchar(32)     default ''                 comment 'SIM运营商(telcel/movistar/AT&T)',
  app_version       varchar(16)     default ''                 comment 'App版本',
  rooted            char(1)         default '0'                comment '是否root/越狱(0否 1是)',
  emulator          char(1)         default '0'                comment '是否模拟器(0否 1是)',
  network_type      varchar(16)     default ''                 comment '网络类型(wifi/4g)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_device_apply (apply_id),
  key idx_credit_device_customer (customer_id)
) engine=innodb comment = '进件设备/行为信息表';

-- ----------------------------
-- 23、进件征信信息表(业务级, 首期mock)
-- ----------------------------
create table credit_customer_buro (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  buro_score        int(11)         default null               comment 'Buro de Credito征信评分',
  mop               varchar(16)     default ''                 comment 'MOP逾期状态(Manner of Payment)',
  query_count       int(11)         default 0                  comment '查询次数',
  report_no         varchar(64)     default ''                 comment '报告编号',
  report_url        varchar(255)    default ''                 comment '报告原文URL',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_buro_apply (apply_id),
  key idx_credit_buro_customer (customer_id)
) engine=innodb comment = '进件征信信息表';

-- ----------------------------
-- 24、credit_customer 改造为业务客户档案头(1+N主从的"1")
--     新增代理主键 id 与 apply_id; customer_id 变为指向 customer_info 的普通外键列
--     旧宽表字段保留过渡期, 后续下沉到各 credit_customer_* 明细表
-- ----------------------------
alter table credit_customer
  add column id       bigint(20)  not null    comment '业务档案头主键' first,
  add column apply_id bigint(20)  default null comment '授信申请ID' after id;
alter table credit_customer drop primary key, add primary key (id);
alter table credit_customer
  add key idx_credit_customer_apply (apply_id),
  add key idx_credit_customer_customer (customer_id);

-- ----------------------------
-- 25、进件联系人表(推荐人/配偶, 业务级, 1:N)
-- ----------------------------
create table credit_customer_contact (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  contact_role      varchar(16)     default ''                 comment '类别(PERSONAL_REFERENCE推荐人 SPOUSE配偶)',
  first_name        varchar(64)     default ''                 comment '名',
  paternal_surname  varchar(64)     default ''                 comment '父姓',
  maternal_surname  varchar(64)     default ''                 comment '母姓',
  relationship      varchar(32)     default ''                 comment '与客户的关系',
  mobile            varchar(20)     default ''                 comment '手机号(加密)',
  alternate_phone   varchar(20)     default ''                 comment '备用电话(加密)',
  years_known       int(11)         default null               comment '认识年限',
  informed_flag     char(1)         default '0'                comment '推荐人是否已被告知(0否 1是)',
  existing_customer_flag char(1)    default '0'                comment '是否本平台存量客户(0否 1是)',
  marital_regime    varchar(32)     default ''                 comment '婚姻财产制(仅配偶)',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_contact_apply (apply_id),
  key idx_credit_contact_customer (customer_id)
) engine=innodb comment = '进件联系人表';

-- ----------------------------
-- 26、进件担保人表(aval/obligado solidario/共同借款人, 业务级, 1:N)
-- ----------------------------
create table credit_customer_guarantor (
  id                     bigint(20)   not null                   comment '主键',
  apply_id               bigint(20)   not null                   comment '授信申请ID',
  customer_id            bigint(20)   not null                   comment '借款人客户ID(冗余)',
  document_type          varchar(16)  default ''                 comment '借款人证件类型(冗余)',
  document_number        varchar(64)  default ''                 comment '借款人证件号码(冗余,加密)',
  customer_name          varchar(128) default ''                 comment '借款人姓名(冗余)',
  guarantor_role         varchar(32)  default ''                 comment '角色(AVAL OBLIGADO_SOLIDARIO COAPPLICANT)',
  guarantor_customer_id  bigint(20)   default null               comment '担保人自然人主档ID',
  guarantor_document_type varchar(16)  default ''                 comment '担保人证件类型',
  guarantor_document_number varchar(64) default ''               comment '担保人证件号码(加密)',
  guarantor_customer_name varchar(128) default ''               comment '担保人姓名',
  relationship           varchar(32)  default ''                 comment '与借款人的关系',
  guarantor_mobile       varchar(20)  default ''                 comment '担保人手机号(加密)',
  monthly_income         decimal(18,2) default null              comment '担保人月收入',
  consent_status         varchar(16)  default ''                 comment '授权状态(AUTHORIZED已授权 PENDING待补授权)',
  consent_id             bigint(20)   default null               comment '担保人授权记录ID',
  create_dept            bigint(20)   default null               comment '创建部门',
  create_by              bigint(20)   default null               comment '创建者',
  create_time            datetime                                comment '创建时间',
  update_by              bigint(20)   default null               comment '更新者',
  update_time            datetime                                comment '更新时间',
  remark                 varchar(500) default null               comment '备注',
  del_flag               char(1)      default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_guarantor_apply (apply_id),
  key idx_credit_guarantor_customer (customer_id),
  key idx_credit_guarantor_person (guarantor_customer_id)
) engine=innodb comment = '进件担保人表';

-- ----------------------------
-- 27、进件收入与负债表(业务级, 1:N)
-- ----------------------------
create table credit_customer_finance (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  finance_type      varchar(16)     default ''                 comment '类型(INCOME收入 OBLIGATION负债)',
  category          varchar(32)     default ''                 comment '类别(NOMINA REMESA RENTA NEGOCIO PENSION等)',
  amount            decimal(18,2)   default 0.00               comment '收入金额或月供',
  frequency         varchar(16)     default ''                 comment '频率(仅收入)',
  institution       varchar(128)    default ''                 comment '机构(仅负债)',
  balance           decimal(18,2)   default null               comment '余额(仅负债)',
  remaining_term    int(11)         default null               comment '剩余期数(仅负债)',
  proof_type        varchar(32)     default ''                 comment '证明类型',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_finance_apply (apply_id),
  key idx_credit_finance_customer (customer_id)
) engine=innodb comment = '进件收入与负债表';

-- ----------------------------
-- 28、进件验证结果表(业务级, 1:N)
-- ----------------------------
create table credit_customer_verification (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  check_type        varchar(32)     default ''                 comment '验证类型',
  result            varchar(16)     default ''                 comment '结果(PASS FAIL REVIEW)',
  score             decimal(10,4)   default null               comment '分数',
  source            varchar(64)     default ''                 comment '来源',
  raw_response      text                                     comment '原始响应',
  checked_time      datetime                                 comment '验证时间',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_verification_apply (apply_id),
  key idx_credit_verification_customer (customer_id)
) engine=innodb comment = '进件验证结果表';

-- ----------------------------
-- 29、进件授权记录表(业务级, 1:N)
-- ----------------------------
create table credit_customer_consent (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  consent_type      varchar(32)     default ''                 comment '授权类型',
  notice_version    varchar(32)     default ''                 comment '告知版本',
  consent_method    varchar(16)     default ''                 comment '授权方式(TACIT默示 EXPRESS明示 EXPRESS_WRITTEN明示书面)',
  evidence          text                                     comment '授权证据(签名/验证码编号等)',
  consent_time      datetime                                 comment '授权时间',
  revoked_time      datetime                                 comment '撤回时间',
  ip                varchar(128)    default ''                 comment '授权时IP',
  device_id         varchar(128)    default ''                 comment '授权时设备',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_consent_apply (apply_id),
  key idx_credit_consent_customer (customer_id)
) engine=innodb comment = '进件授权记录表';

-- ----------------------------
-- 30、进件行为数据摘要表(通讯录/已装应用/位置轨迹/通话记录, 业务级, 1:N)
-- ----------------------------
create table credit_customer_behavior (
  id                bigint(20)      not null                   comment '主键',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  document_type     varchar(16)     default ''                 comment '证件类型(冗余)',
  document_number   varchar(64)     default ''                 comment '证件号码(冗余,加密)',
  customer_name     varchar(128)    default ''                 comment '客户姓名(冗余)',
  behavior_type     varchar(32)     default ''                 comment '数据类型(CONTACT_BOOK INSTALLED_APPS LOCATION_HISTORY CALL_LOG)',
  record_count      int(11)         default 0                  comment '条数',
  file_url          varchar(255)    default ''                 comment '加密文件地址(OSS)',
  file_key          varchar(255)    default ''                 comment '加密文件存储键(OSS对象键,删除文件时使用)',
  file_hash         varchar(64)     default ''                 comment '文件哈希(SHA-256)',
  file_size         bigint(20)      default 0                  comment '加密文件大小(字节)',
  consent_id        bigint(20)      not null                   comment '授权记录ID',
  source            varchar(32)     default ''                 comment '来源',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_behavior_apply (apply_id),
  key idx_credit_behavior_customer (customer_id),
  key idx_credit_behavior_consent (consent_id)
) engine=innodb comment = '进件行为数据摘要表';

-- ----------------------------
-- 31、进件行为数据哈希索引表(不存明文)
-- ----------------------------
create table credit_customer_behavior_item (
  id                bigint(20)      not null                   comment '主键',
  behavior_id       bigint(20)      not null                   comment '行为数据摘要ID',
  apply_id          bigint(20)      not null                   comment '授信申请ID',
  customer_id       bigint(20)      not null                   comment '自然人客户ID(冗余)',
  hash_type         varchar(32)     default ''                 comment '哈希对象类型(PHONE PACKAGE LOCATION_GRID)',
  hash_value        varchar(64)     default ''                 comment '哈希值(HMAC-SHA256,十六进制)',
  key_version       varchar(16)     default ''                 comment '计算哈希所用密钥的版本',
  create_dept       bigint(20)      default null               comment '创建部门',
  create_by         bigint(20)      default null               comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         bigint(20)      default null               comment '更新者',
  update_time       datetime                                 comment '更新时间',
  remark            varchar(500)    default null               comment '备注',
  del_flag          char(1)         default '0'                comment '删除标志(0存在 1删除)',
  primary key (id),
  key idx_credit_behavior_item_behavior (behavior_id),
  key idx_credit_behavior_item_hash (hash_type, hash_value)
) engine=innodb comment = '进件行为数据哈希索引表';
