-- ----------------------------
-- FolyPay-Plus 信贷系统（墨西哥海外个人信贷） PostgreSQL 版
-- 目标库: ry-credit (需先手工建库, 本脚本不含 CREATE DATABASE)
-- 建表标准: 与 postgres_ry_cloud.sql 一致 (int8 主键 + 审计字段 + del_flag + comment on)
-- 金额 numeric(18,2), 利率 numeric(10,6) 存小数(日利率=年利率/360), 币种 char(3) 默认 MXN
-- ----------------------------

-- ----------------------------
-- 1、信贷产品配置表
-- ----------------------------
create table if not exists credit_product
(
    product_id       int8,
    product_code     varchar(64)  not null,
    product_name     varchar(128) default ''::varchar,
    product_name_es  varchar(128) default ''::varchar,
    product_type     varchar(32)  default ''::varchar,
    currency         char(3)      default 'MXN'::bpchar,
    credit_mode      varchar(16)  default 'CYCLE'::varchar,
    min_amount       numeric(18,2) default 0.00,
    max_amount       numeric(18,2) default 0.00,
    min_term         int4         default 0,
    max_term         int4         default 0,
    term_unit        varchar(16)  default 'MONTH'::varchar,
    interest_rate    numeric(10,6) default 0.000000,
    cat_rate         numeric(10,6) default 0.000000,
    overdue_rate     numeric(10,6) default 0.000000,
    late_fee         numeric(18,2) default 0.00,
    tax_rate         numeric(10,6) default 0.000000,
    fee_rate         numeric(10,6) default 0.000000,
    repay_method     varchar(32)  default ''::varchar,
    support_channels varchar(128) default ''::varchar,
    grace_days       int4         default 0,
    effective_date   timestamp,
    expire_date      timestamp,
    biz_status       varchar(32)  default 'DRAFT'::varchar,
    create_dept      int8,
    create_by        int8,
    create_time      timestamp,
    update_by        int8,
    update_time      timestamp,
    remark           varchar(500) default null::varchar,
    del_flag         char         default '0'::bpchar,
    constraint credit_product_pk primary key (product_id)
);
create unique index uk_credit_product_code ON credit_product (product_code);
comment on table credit_product is '信贷产品配置表';
comment on column credit_product.product_id is '产品ID';
comment on column credit_product.product_code is '产品编码(唯一)';
comment on column credit_product.product_name is '产品名称(管理端)';
comment on column credit_product.product_name_es is '西班牙语产品名(面向客户)';
comment on column credit_product.product_type is '产品类型(CASH现金消费贷 INSTALLMENT消费分期 BUSINESS个人经营贷)';
comment on column credit_product.currency is '币种(默认MXN)';
comment on column credit_product.credit_mode is '额度模式(CYCLE循环 SINGLE单笔)';
comment on column credit_product.min_amount is '最小授信额度';
comment on column credit_product.max_amount is '最大授信额度';
comment on column credit_product.min_term is '最小期限(期数)';
comment on column credit_product.max_term is '最大期限(期数)';
comment on column credit_product.term_unit is '期限单位(MONTH月 DAY天)';
comment on column credit_product.interest_rate is '年利率(小数)';
comment on column credit_product.cat_rate is 'CAT总年化成本(墨西哥强制披露)';
comment on column credit_product.overdue_rate is '逾期罚息年利率';
comment on column credit_product.late_fee is '滞纳金(固定)';
comment on column credit_product.tax_rate is '税率(IVA增值税)';
comment on column credit_product.fee_rate is '服务/手续费率';
comment on column credit_product.repay_method is '还款方式';
comment on column credit_product.support_channels is '支持还款渠道(SPEI/OXXO/CARD)';
comment on column credit_product.grace_days is '宽限期(天)';
comment on column credit_product.effective_date is '产品生效日';
comment on column credit_product.expire_date is '产品失效日';
comment on column credit_product.biz_status is '产品状态(DRAFT草稿 ON_SHELF上架 OFF_SHELF下架 ARCHIVED归档)';

-- ----------------------------
-- 2、信贷客户信息表
-- ----------------------------
create table if not exists credit_customer
(
    customer_id      int8,
    customer_no      varchar(64)  default ''::varchar,
    user_id          int8,
    customer_name    varchar(128) default ''::varchar,
    curp             varchar(18)  default ''::varchar,
    rfc              varchar(13)  default ''::varchar,
    ine              varchar(20)  default ''::varchar,
    gender           char         default '2'::bpchar,
    birthday         timestamp,
    mobile           varchar(20)  default ''::varchar,
    email            varchar(64)  default ''::varchar,
    state            varchar(64)  default ''::varchar,
    municipality     varchar(64)  default ''::varchar,
    colonia          varchar(64)  default ''::varchar,
    postal_code      varchar(10)  default ''::varchar,
    street           varchar(128) default ''::varchar,
    clabe            varchar(18)  default ''::varchar,
    bank_code        varchar(8)   default ''::varchar,
    bank_name        varchar(64)  default ''::varchar,
    occupation       varchar(64)  default ''::varchar,
    monthly_income   numeric(18,2) default 0.00,
    buro_score       int4,
    kyc_level        varchar(16)  default ''::varchar,
    ine_front_url    varchar(255) default ''::varchar,
    ine_back_url     varchar(255) default ''::varchar,
    selfie_url       varchar(255) default ''::varchar,
    device_id        varchar(128) default ''::varchar,
    register_ip      varchar(128) default ''::varchar,
    register_channel varchar(32)  default ''::varchar,
    lang             varchar(8)   default 'es'::varchar,
    process_status   varchar(32)  default 'PENDING'::varchar,
    biz_status       varchar(32)  default 'POTENTIAL'::varchar,
    partner_req_no   varchar(64)  default ''::varchar,
    create_dept      int8,
    create_by        int8,
    create_time      timestamp,
    update_by        int8,
    update_time      timestamp,
    remark           varchar(500) default null::varchar,
    del_flag         char         default '0'::bpchar,
    constraint credit_customer_pk primary key (customer_id)
);
create unique index uk_credit_customer_curp ON credit_customer (curp);
create index idx_credit_customer_user_id ON credit_customer (user_id);
create index idx_credit_customer_mobile ON credit_customer (mobile);
comment on table credit_customer is '信贷客户信息表';
comment on column credit_customer.customer_id is '客户ID';
comment on column credit_customer.customer_no is '客户编号';
comment on column credit_customer.user_id is '关联平台用户ID(sys_user)';
comment on column credit_customer.customer_name is '姓名(脱敏)';
comment on column credit_customer.curp is 'CURP人口登记唯一码(墨西哥主证件)';
comment on column credit_customer.rfc is 'RFC税号';
comment on column credit_customer.ine is 'INE选举身份证号';
comment on column credit_customer.gender is '性别(0男 1女 2未知)';
comment on column credit_customer.birthday is '出生日期';
comment on column credit_customer.mobile is '手机号(含+52国家码)';
comment on column credit_customer.email is '邮箱';
comment on column credit_customer.state is '州(墨西哥地址)';
comment on column credit_customer.municipality is '市(墨西哥地址)';
comment on column credit_customer.colonia is '社区(墨西哥地址)';
comment on column credit_customer.postal_code is '邮编CP';
comment on column credit_customer.street is '街道门牌';
comment on column credit_customer.clabe is 'CLABE银行标准账号(放款/扣款,18位)';
comment on column credit_customer.bank_code is '银行代码';
comment on column credit_customer.bank_name is '银行名称';
comment on column credit_customer.occupation is '职业';
comment on column credit_customer.monthly_income is '月收入(还款能力)';
comment on column credit_customer.buro_score is 'Buro de Credito征信评分(模拟)';
comment on column credit_customer.kyc_level is 'KYC等级';
comment on column credit_customer.ine_front_url is 'INE证件正面照(OSS)';
comment on column credit_customer.ine_back_url is 'INE证件背面照(OSS)';
comment on column credit_customer.selfie_url is '活体自拍照(OSS)';
comment on column credit_customer.device_id is '设备指纹(反欺诈)';
comment on column credit_customer.register_ip is '注册IP';
comment on column credit_customer.register_channel is '进件渠道(App/Web/API)';
comment on column credit_customer.lang is '语言偏好(es西语 en英语)';
comment on column credit_customer.process_status is 'KYC流程状态';
comment on column credit_customer.biz_status is '客户状态(POTENTIAL潜在 NORMAL正常 FROZEN冻结 BLACKLIST黑名单 CANCELED注销)';
comment on column credit_customer.partner_req_no is '合作方请求流水号(进件)';

-- ----------------------------
-- 3、授信申请表
-- ----------------------------
create table if not exists credit_apply
(
    apply_id         int8,
    apply_no         varchar(64)  default ''::varchar,
    customer_id      int8         not null,
    product_id       int8         not null,
    apply_amount     numeric(18,2) default 0.00,
    currency         char(3)      default 'MXN'::bpchar,
    apply_term       int4         default 0,
    purpose          varchar(255) default ''::varchar,
    apply_channel    varchar(32)  default ''::varchar,
    apply_ip         varchar(128) default ''::varchar,
    device_id        varchar(128) default ''::varchar,
    buro_score       int4,
    risk_score       int4,
    risk_result      varchar(32)  default ''::varchar,
    approve_amount   numeric(18,2),
    approve_term     int4,
    approver         varchar(64)  default ''::varchar,
    approve_time     timestamp,
    approve_opinion  varchar(500) default ''::varchar,
    expire_date      timestamp,
    partner_req_no   varchar(64)  default ''::varchar,
    process_status   varchar(32)  default 'PENDING'::varchar,
    biz_status       varchar(32)  default 'APPLYING'::varchar,
    create_dept      int8,
    create_by        int8,
    create_time      timestamp,
    update_by        int8,
    update_time      timestamp,
    remark           varchar(500) default null::varchar,
    del_flag         char         default '0'::bpchar,
    constraint credit_apply_pk primary key (apply_id)
);
create index idx_credit_apply_customer ON credit_apply (customer_id);
create index idx_credit_apply_product ON credit_apply (product_id);
create index idx_credit_apply_partner_req ON credit_apply (partner_req_no);
comment on table credit_apply is '授信申请表';
comment on column credit_apply.apply_id is '授信申请ID';
comment on column credit_apply.apply_no is '授信申请编号';
comment on column credit_apply.customer_id is '客户ID';
comment on column credit_apply.product_id is '产品ID';
comment on column credit_apply.apply_amount is '申请额度';
comment on column credit_apply.currency is '币种';
comment on column credit_apply.apply_term is '申请期限(期数)';
comment on column credit_apply.purpose is '贷款用途';
comment on column credit_apply.apply_channel is '进件渠道';
comment on column credit_apply.apply_ip is '申请IP';
comment on column credit_apply.device_id is '设备指纹';
comment on column credit_apply.buro_score is '授信时征信评分';
comment on column credit_apply.risk_score is '风控评分';
comment on column credit_apply.risk_result is '风控结果';
comment on column credit_apply.approve_amount is '核准额度';
comment on column credit_apply.approve_term is '核准期限';
comment on column credit_apply.approver is '审批人';
comment on column credit_apply.approve_time is '审批时间';
comment on column credit_apply.approve_opinion is '审批意见';
comment on column credit_apply.expire_date is '授信到期日';
comment on column credit_apply.partner_req_no is '合作方请求流水号';
comment on column credit_apply.process_status is '流程状态';
comment on column credit_apply.biz_status is '业务状态(APPLYING申请中 REJECTED已拒绝 EFFECTIVE已生效 EXPIRED已到期 INVALID已失效)';

-- ----------------------------
-- 4、授信合同表
-- ----------------------------
create table if not exists credit_contract
(
    contract_id      int8,
    contract_no      varchar(64)  default ''::varchar,
    apply_id         int8         not null,
    customer_id      int8         not null,
    product_id       int8         not null,
    contract_amount  numeric(18,2) default 0.00,
    currency         char(3)      default 'MXN'::bpchar,
    interest_rate    numeric(10,6) default 0.000000,
    cat_rate         numeric(10,6) default 0.000000,
    sign_date        timestamp,
    effective_date   timestamp,
    expire_date      timestamp,
    file_url         varchar(255) default ''::varchar,
    partner_req_no   varchar(64)  default ''::varchar,
    process_status   varchar(32)  default 'SIGNED'::varchar,
    biz_status       varchar(32)  default 'EFFECTIVE'::varchar,
    create_dept      int8,
    create_by        int8,
    create_time      timestamp,
    update_by        int8,
    update_time      timestamp,
    remark           varchar(500) default null::varchar,
    del_flag         char         default '0'::bpchar,
    constraint credit_contract_pk primary key (contract_id)
);
create index idx_credit_contract_apply ON credit_contract (apply_id);
create index idx_credit_contract_customer ON credit_contract (customer_id);
comment on table credit_contract is '授信合同表';
comment on column credit_contract.contract_id is '授信合同ID(credit_contract_id)';
comment on column credit_contract.contract_no is '授信合同编号';
comment on column credit_contract.apply_id is '关联授信申请ID';
comment on column credit_contract.customer_id is '客户ID';
comment on column credit_contract.product_id is '产品ID';
comment on column credit_contract.contract_amount is '合同额度';
comment on column credit_contract.currency is '币种';
comment on column credit_contract.interest_rate is '执行年利率';
comment on column credit_contract.cat_rate is 'CAT总年化成本';
comment on column credit_contract.sign_date is '签订日期';
comment on column credit_contract.effective_date is '生效日期';
comment on column credit_contract.expire_date is '到期日期';
comment on column credit_contract.file_url is '西班牙语合同文件(OSS)';
comment on column credit_contract.partner_req_no is '合作方请求流水号';
comment on column credit_contract.process_status is '签约流程状态';
comment on column credit_contract.biz_status is '合同状态(EFFECTIVE生效 EXPIRED到期 TERMINATED终止 INVALID失效)';

-- ----------------------------
-- 5、额度账户表
-- ----------------------------
create table if not exists credit_line
(
    line_id           int8,
    credit_contract_id int8        not null,
    customer_id       int8         not null,
    product_id        int8         not null,
    total_amount      numeric(18,2) default 0.00,
    used_amount       numeric(18,2) default 0.00,
    available_amount  numeric(18,2) default 0.00,
    frozen_amount     numeric(18,2) default 0.00,
    currency          char(3)      default 'MXN'::bpchar,
    effective_date    timestamp,
    expire_date       timestamp,
    version           int4         default 0,
    biz_status        varchar(32)  default 'NORMAL'::varchar,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint credit_line_pk primary key (line_id)
);
create index idx_credit_line_contract ON credit_line (credit_contract_id);
create index idx_credit_line_customer ON credit_line (customer_id);
comment on table credit_line is '额度账户表';
comment on column credit_line.line_id is '额度账户ID';
comment on column credit_line.credit_contract_id is '关联授信合同ID';
comment on column credit_line.customer_id is '客户ID';
comment on column credit_line.product_id is '产品ID';
comment on column credit_line.total_amount is '授信总额度';
comment on column credit_line.used_amount is '已用额度';
comment on column credit_line.available_amount is '可用额度';
comment on column credit_line.frozen_amount is '冻结额度';
comment on column credit_line.currency is '币种';
comment on column credit_line.effective_date is '生效日期';
comment on column credit_line.expire_date is '到期日期';
comment on column credit_line.version is '乐观锁(额度并发控制)';
comment on column credit_line.biz_status is '额度状态(NORMAL正常 FROZEN冻结 EXPIRED到期 CLOSED销户)';

-- ----------------------------
-- 6、用信申请表
-- ----------------------------
create table if not exists loan_apply
(
    loan_apply_id     int8,
    apply_no          varchar(64)  default ''::varchar,
    credit_contract_id int8        not null,
    line_id           int8         not null,
    customer_id       int8         not null,
    product_id        int8         not null,
    loan_amount       numeric(18,2) default 0.00,
    currency          char(3)      default 'MXN'::bpchar,
    loan_term         int4         default 0,
    repay_method      varchar(32)  default ''::varchar,
    interest_rate     numeric(10,6) default 0.000000,
    purpose           varchar(255) default ''::varchar,
    apply_channel     varchar(32)  default ''::varchar,
    device_id         varchar(128) default ''::varchar,
    approver          varchar(64)  default ''::varchar,
    approve_time      timestamp,
    approve_opinion   varchar(500) default ''::varchar,
    partner_req_no    varchar(64)  default ''::varchar,
    process_status    varchar(32)  default 'PENDING'::varchar,
    biz_status        varchar(32)  default 'APPLYING'::varchar,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint loan_apply_pk primary key (loan_apply_id)
);
create index idx_loan_apply_contract ON loan_apply (credit_contract_id);
create index idx_loan_apply_customer ON loan_apply (customer_id);
create index idx_loan_apply_partner_req ON loan_apply (partner_req_no);
comment on table loan_apply is '用信申请表';
comment on column loan_apply.loan_apply_id is '用信申请ID';
comment on column loan_apply.apply_no is '用信申请编号';
comment on column loan_apply.credit_contract_id is '关联授信合同ID';
comment on column loan_apply.line_id is '额度账户ID';
comment on column loan_apply.customer_id is '客户ID';
comment on column loan_apply.product_id is '产品ID';
comment on column loan_apply.loan_amount is '借款金额';
comment on column loan_apply.currency is '币种';
comment on column loan_apply.loan_term is '借款期数';
comment on column loan_apply.repay_method is '还款方式';
comment on column loan_apply.interest_rate is '执行年利率';
comment on column loan_apply.purpose is '借款用途';
comment on column loan_apply.apply_channel is '进件渠道';
comment on column loan_apply.device_id is '设备指纹';
comment on column loan_apply.approver is '审批人';
comment on column loan_apply.approve_time is '审批时间';
comment on column loan_apply.approve_opinion is '审批意见';
comment on column loan_apply.partner_req_no is '合作方请求流水号';
comment on column loan_apply.process_status is '流程状态';
comment on column loan_apply.biz_status is '业务状态(APPLYING申请中 REJECTED已拒绝 TO_DISBURSE待放款 DISBURSED已放款 REPAYING还款中 SETTLED已结清 INVALID已失效)';

-- ----------------------------
-- 7、用信合同表(借据)
-- ----------------------------
create table if not exists loan_contract
(
    loan_contract_id  int8,
    bill_no           varchar(64)  not null,
    contract_no       varchar(64)  default ''::varchar,
    credit_contract_id int8        not null,
    loan_apply_id     int8         not null,
    line_id           int8         not null,
    customer_id       int8         not null,
    product_id        int8         not null,
    principal         numeric(18,2) default 0.00,
    currency          char(3)      default 'MXN'::bpchar,
    interest_rate     numeric(10,6) default 0.000000,
    cat_rate          numeric(10,6) default 0.000000,
    repay_method      varchar(32)  default ''::varchar,
    loan_term         int4         default 0,
    total_interest    numeric(18,2) default 0.00,
    total_tax         numeric(18,2) default 0.00,
    total_amount      numeric(18,2) default 0.00,
    disburse_time     timestamp,
    disburse_clabe    varchar(18)  default ''::varchar,
    disburse_channel  varchar(32)  default ''::varchar,
    disburse_trans_no varchar(64)  default ''::varchar,
    settle_time       timestamp,
    partner_req_no    varchar(64)  default ''::varchar,
    process_status    varchar(32)  default 'DISBURSING'::varchar,
    biz_status        varchar(32)  default 'EFFECTIVE'::varchar,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint loan_contract_pk primary key (loan_contract_id)
);
create unique index uk_loan_contract_bill_no ON loan_contract (bill_no);
create index idx_loan_contract_credit ON loan_contract (credit_contract_id);
create index idx_loan_contract_customer ON loan_contract (customer_id);
comment on table loan_contract is '用信合同表(借据)';
comment on column loan_contract.loan_contract_id is '用信合同ID';
comment on column loan_contract.bill_no is '借据编号(系统唯一,真正的借据号)';
comment on column loan_contract.contract_no is '借款合同上的标志编号(合同文本编号)';
comment on column loan_contract.credit_contract_id is '关联授信合同ID';
comment on column loan_contract.loan_apply_id is '关联用信申请ID';
comment on column loan_contract.line_id is '额度账户ID';
comment on column loan_contract.customer_id is '客户ID';
comment on column loan_contract.product_id is '产品ID';
comment on column loan_contract.principal is '放款本金';
comment on column loan_contract.currency is '币种';
comment on column loan_contract.interest_rate is '执行年利率';
comment on column loan_contract.cat_rate is 'CAT总年化成本';
comment on column loan_contract.repay_method is '还款方式';
comment on column loan_contract.loan_term is '借款期数';
comment on column loan_contract.total_interest is '总利息';
comment on column loan_contract.total_tax is '总税费(IVA)';
comment on column loan_contract.total_amount is '本息费合计';
comment on column loan_contract.disburse_time is '放款时间';
comment on column loan_contract.disburse_clabe is '放款CLABE账户';
comment on column loan_contract.disburse_channel is '放款渠道(SPEI)';
comment on column loan_contract.disburse_trans_no is '放款通道流水号(SPEI参考号)';
comment on column loan_contract.settle_time is '结清时间';
comment on column loan_contract.partner_req_no is '合作方请求流水号';
comment on column loan_contract.process_status is '放款流程状态(DISBURSING放款中 DISBURSED放款成功 DISBURSE_FAIL放款失败)';
comment on column loan_contract.biz_status is '合同状态(EFFECTIVE生效 REPAYING还款中 SETTLED结清 EARLY_SETTLED提前结清 OVERDUE逾期 TERMINATED终止)';

-- ----------------------------
-- 8、还款计划表
-- ----------------------------
create table if not exists repay_schedule
(
    schedule_id       int8,
    loan_contract_id  int8         not null,
    credit_contract_id int8        not null,
    period            int4         default 0,
    due_date          timestamp,
    principal         numeric(18,2) default 0.00,
    interest          numeric(18,2) default 0.00,
    fee               numeric(18,2) default 0.00,
    tax               numeric(18,2) default 0.00,
    overdue_fee       numeric(18,2) default 0.00,
    paid_principal    numeric(18,2) default 0.00,
    paid_interest     numeric(18,2) default 0.00,
    paid_fee          numeric(18,2) default 0.00,
    paid_tax          numeric(18,2) default 0.00,
    remain_amount     numeric(18,2) default 0.00,
    oxxo_reference    varchar(32)  default ''::varchar,
    settle_date       timestamp,
    partner_req_no    varchar(64)  default ''::varchar,
    biz_status        varchar(32)  default 'NOT_DUE'::varchar,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint repay_schedule_pk primary key (schedule_id)
);
create index idx_repay_schedule_loan ON repay_schedule (loan_contract_id);
create index idx_repay_schedule_credit ON repay_schedule (credit_contract_id);
comment on table repay_schedule is '还款计划表';
comment on column repay_schedule.schedule_id is '还款计划ID';
comment on column repay_schedule.loan_contract_id is '关联用信合同ID(借据)';
comment on column repay_schedule.credit_contract_id is '关联授信合同ID';
comment on column repay_schedule.period is '期次';
comment on column repay_schedule.due_date is '应还日期';
comment on column repay_schedule.principal is '应还本金';
comment on column repay_schedule.interest is '应还利息';
comment on column repay_schedule.fee is '应还费用';
comment on column repay_schedule.tax is '应还税费(IVA)';
comment on column repay_schedule.overdue_fee is '罚息/滞纳金';
comment on column repay_schedule.paid_principal is '已还本金';
comment on column repay_schedule.paid_interest is '已还利息';
comment on column repay_schedule.paid_fee is '已还费用';
comment on column repay_schedule.paid_tax is '已还税费';
comment on column repay_schedule.remain_amount is '剩余应还';
comment on column repay_schedule.oxxo_reference is '本期OXXO付款参考号';
comment on column repay_schedule.settle_date is '实际结清日';
comment on column repay_schedule.partner_req_no is '合作方请求流水号';
comment on column repay_schedule.biz_status is '计划状态(NOT_DUE未到期 DUE待还款 PARTIAL部分还款 PAID已还清 OVERDUE逾期)';

-- ----------------------------
-- 9、还款申请表
-- ----------------------------
create table if not exists repay_apply
(
    repay_apply_id    int8,
    apply_no          varchar(64)  default ''::varchar,
    loan_contract_id  int8         not null,
    credit_contract_id int8        not null,
    customer_id       int8         not null,
    repay_type        varchar(32)  default 'NORMAL'::varchar,
    repay_amount      numeric(18,2) default 0.00,
    currency          char(3)      default 'MXN'::bpchar,
    pay_channel       varchar(32)  default ''::varchar,
    clabe             varchar(18)  default ''::varchar,
    oxxo_reference    varchar(32)  default ''::varchar,
    payment_trans_no  varchar(128),
    repay_time        timestamp,
    verify_time       timestamp,
    partner_req_no    varchar(64)  default ''::varchar,
    process_status    varchar(32)  default 'PENDING'::varchar,
    biz_status        varchar(32)  default 'TO_VERIFY'::varchar,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint repay_apply_pk primary key (repay_apply_id)
);
create index idx_repay_apply_loan ON repay_apply (loan_contract_id);
create index idx_repay_apply_credit ON repay_apply (credit_contract_id);
create index idx_repay_apply_partner_req ON repay_apply (partner_req_no);
comment on table repay_apply is '还款申请表';
comment on column repay_apply.repay_apply_id is '还款申请ID';
comment on column repay_apply.apply_no is '还款申请编号';
comment on column repay_apply.loan_contract_id is '关联用信合同ID(借据)';
comment on column repay_apply.credit_contract_id is '关联授信合同ID';
comment on column repay_apply.customer_id is '客户ID';
comment on column repay_apply.repay_type is '还款类型(NORMAL按期 PARTIAL部分提前 EARLY提前结清 OVERDUE逾期还款)';
comment on column repay_apply.repay_amount is '还款金额';
comment on column repay_apply.currency is '币种';
comment on column repay_apply.pay_channel is '还款渠道(SPEI转账 OXXO现金 CARD卡扣 DOMICILIACION自动扣款)';
comment on column repay_apply.clabe is '扣款CLABE(卡扣时)';
comment on column repay_apply.oxxo_reference is 'OXXO参考号(OXXO还款)';
comment on column repay_apply.repay_time is '申请时间';
comment on column repay_apply.verify_time is '核销时间';
comment on column repay_apply.partner_req_no is '合作方请求流水号';
comment on column repay_apply.process_status is '扣款流程状态(PENDING待扣款 PROCESSING扣款中 SUCCESS成功 FAIL失败)';
comment on column repay_apply.biz_status is '核销状态(TO_VERIFY待核销 VERIFIED已核销 REVERSED已冲正)';

-- ----------------------------
-- 10、还款流水表
-- ----------------------------
create table if not exists repay_record
(
    record_id         int8,
    repay_apply_id    int8         not null,
    loan_contract_id  int8         not null,
    credit_contract_id int8        not null,
    schedule_id       int8,
    customer_id       int8         not null,
    amount            numeric(18,2) default 0.00,
    currency          char(3)      default 'MXN'::bpchar,
    principal_amount  numeric(18,2) default 0.00,
    interest_amount   numeric(18,2) default 0.00,
    fee_amount        numeric(18,2) default 0.00,
    tax_amount        numeric(18,2) default 0.00,
    overdue_amount    numeric(18,2) default 0.00,
    pay_channel       varchar(32)  default ''::varchar,
    trans_no          varchar(64)  default ''::varchar,
    repay_time        timestamp,
    partner_req_no    varchar(64)  default ''::varchar,
    biz_status        varchar(32)  default 'SUCCESS'::varchar,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint repay_record_pk primary key (record_id)
);
create index idx_repay_record_loan ON repay_record (loan_contract_id);
create index idx_repay_record_credit ON repay_record (credit_contract_id);
create index idx_repay_record_apply ON repay_record (repay_apply_id);
comment on table repay_record is '还款流水表';
comment on column repay_record.record_id is '还款流水ID';
comment on column repay_record.repay_apply_id is '关联还款申请ID';
comment on column repay_record.loan_contract_id is '关联用信合同ID(借据)';
comment on column repay_record.credit_contract_id is '关联授信合同ID';
comment on column repay_record.schedule_id is '关联还款计划ID(逐期核销)';
comment on column repay_record.customer_id is '客户ID';
comment on column repay_record.amount is '还款总额';
comment on column repay_record.currency is '币种';
comment on column repay_record.principal_amount is '核销本金';
comment on column repay_record.interest_amount is '核销利息';
comment on column repay_record.fee_amount is '核销费用';
comment on column repay_record.tax_amount is '核销税费';
comment on column repay_record.overdue_amount is '核销罚息';
comment on column repay_record.pay_channel is '还款渠道';
comment on column repay_record.trans_no is '通道流水号(SPEI/OXXO)';
comment on column repay_record.repay_time is '还款时间';
comment on column repay_record.partner_req_no is '合作方请求流水号';
comment on column repay_record.biz_status is '流水状态(SUCCESS成功 REVERSED已冲正)';

-- ----------------------------
-- 11、流程节点执行记录表(可审计)
-- ----------------------------
create table if not exists flow_node_log
(
    log_id            int8,
    chain_code        varchar(64)  default ''::varchar,
    biz_type          varchar(32)  default ''::varchar,
    biz_id            int8,
    biz_no            varchar(64)  default ''::varchar,
    node_id           varchar(64)  default ''::varchar,
    node_name         varchar(128) default ''::varchar,
    node_seq          int4         default 0,
    node_status       varchar(16)  default ''::varchar,
    input_data        text,
    output_data       text,
    error_msg         varchar(1000) default ''::varchar,
    cost_time         int8         default 0,
    start_time        timestamp,
    end_time          timestamp,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint flow_node_log_pk primary key (log_id)
);
create index idx_flow_node_log_biz ON flow_node_log (biz_type, biz_no);
create index idx_flow_node_log_chain ON flow_node_log (chain_code);
comment on table flow_node_log is '流程节点执行记录表';
comment on column flow_node_log.log_id is '记录ID';
comment on column flow_node_log.chain_code is '流程链编码(credit_audit_chain等)';
comment on column flow_node_log.biz_type is '业务类型(CREDIT授信 LOAN用信 DISBURSE放款 REPAY还款 POSTLOAN贷后)';
comment on column flow_node_log.biz_id is '业务单据ID';
comment on column flow_node_log.biz_no is '业务单据号';
comment on column flow_node_log.node_id is '节点ID(component名)';
comment on column flow_node_log.node_name is '节点名称';
comment on column flow_node_log.node_seq is '节点执行顺序';
comment on column flow_node_log.node_status is '节点状态(SUCCESS成功 FAIL失败 SKIP跳过)';
comment on column flow_node_log.input_data is '入参快照(json)';
comment on column flow_node_log.output_data is '出参快照(json)';
comment on column flow_node_log.error_msg is '失败原因';
comment on column flow_node_log.cost_time is '耗时(毫秒)';
comment on column flow_node_log.start_time is '开始时间';
comment on column flow_node_log.end_time is '结束时间';

-- ----------------------------
-- 12、审批记录表
-- ----------------------------
create table if not exists approve_log
(
    log_id            int8,
    biz_type          varchar(32)  default ''::varchar,
    biz_id            int8,
    biz_no            varchar(64)  default ''::varchar,
    node              varchar(64)  default ''::varchar,
    approver          varchar(64)  default ''::varchar,
    action            varchar(32)  default ''::varchar,
    opinion           varchar(500) default ''::varchar,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint approve_log_pk primary key (log_id)
);
create index idx_approve_log_biz ON approve_log (biz_type, biz_no);
comment on table approve_log is '审批记录表';
comment on column approve_log.log_id is '记录ID';
comment on column approve_log.biz_type is '业务类型(CREDIT授信 LOAN用信 REPAY还款)';
comment on column approve_log.biz_id is '业务单据ID';
comment on column approve_log.biz_no is '业务单据号';
comment on column approve_log.node is '审批节点';
comment on column approve_log.approver is '审批人';
comment on column approve_log.action is '审批动作(APPROVE通过 REJECT拒绝 RETURN退回)';
comment on column approve_log.opinion is '审批意见';

-- ----------------------------
-- 13、额度变动流水表
-- ----------------------------
create table if not exists credit_line_log
(
    log_id            int8,
    line_id           int8         not null,
    change_type       varchar(32)  default ''::varchar,
    change_amount     numeric(18,2) default 0.00,
    before_total      numeric(18,2) default 0.00,
    after_total       numeric(18,2) default 0.00,
    before_used       numeric(18,2) default 0.00,
    after_used        numeric(18,2) default 0.00,
    before_available  numeric(18,2) default 0.00,
    after_available   numeric(18,2) default 0.00,
    before_frozen     numeric(18,2) default 0.00,
    after_frozen      numeric(18,2) default 0.00,
    change_reason     varchar(255) default ''::varchar,
    ref_type          varchar(32)  default ''::varchar,
    ref_no            varchar(64)  default ''::varchar,
    operator          varchar(64)  default ''::varchar,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint credit_line_log_pk primary key (log_id)
);
create index idx_credit_line_log_line ON credit_line_log (line_id);
comment on table credit_line_log is '额度变动流水表';
comment on column credit_line_log.log_id is '记录ID';
comment on column credit_line_log.line_id is '额度账户ID';
comment on column credit_line_log.change_type is '变动类型(OCCUPY占用 RELEASE释放 ADJUST调整 FREEZE冻结 UNFREEZE解冻 EXPIRE到期)';
comment on column credit_line_log.change_amount is '变动金额(正/负)';
comment on column credit_line_log.before_total is '变动前总额度';
comment on column credit_line_log.after_total is '变动后总额度';
comment on column credit_line_log.before_used is '变动前已用额度';
comment on column credit_line_log.after_used is '变动后已用额度';
comment on column credit_line_log.before_available is '变动前可用额度';
comment on column credit_line_log.after_available is '变动后可用额度';
comment on column credit_line_log.before_frozen is '变动前冻结额度';
comment on column credit_line_log.after_frozen is '变动后冻结额度';
comment on column credit_line_log.change_reason is '变更原因';
comment on column credit_line_log.ref_type is '关联单据类型(LOAN用信 REPAY还款 ADJUST调整)';
comment on column credit_line_log.ref_no is '关联单据号';
comment on column credit_line_log.operator is '操作人(系统/人工)';

-- ----------------------------
-- 14、单据状态变更记录表
-- ----------------------------
create table if not exists biz_status_log
(
    log_id            int8,
    biz_type          varchar(32)  default ''::varchar,
    biz_id            int8,
    biz_no            varchar(64)  default ''::varchar,
    field             varchar(32)  default ''::varchar,
    from_status       varchar(32)  default ''::varchar,
    to_status         varchar(32)  default ''::varchar,
    from_process_status varchar(32),
    to_process_status varchar(32),
    from_biz_status   varchar(32),
    to_biz_status     varchar(32),
    action            varchar(64)  default ''::varchar,
    risk_decision_id  int8,
    event_id          varchar(128),
    occurred_time     timestamp,
    change_reason     varchar(255) default ''::varchar,
    operator          varchar(64)  default ''::varchar,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint biz_status_log_pk primary key (log_id)
);
create index idx_biz_status_log_biz ON biz_status_log (biz_type, biz_no);
comment on table biz_status_log is '单据状态变更记录表';
comment on column biz_status_log.log_id is '记录ID';
comment on column biz_status_log.biz_type is '业务类型(CREDIT授信 LOAN用信 REPAY还款等)';
comment on column biz_status_log.biz_id is '业务单据ID';
comment on column biz_status_log.biz_no is '业务单据号';
comment on column biz_status_log.field is '状态字段(process_status/biz_status)';
comment on column biz_status_log.from_status is '变更前状态';
comment on column biz_status_log.to_status is '变更后状态';
comment on column biz_status_log.change_reason is '变更原因';
comment on column biz_status_log.operator is '操作人';

-- ----------------------------
-- 15、催收记录表
-- ----------------------------
create table if not exists collection_record
(
    record_id         int8,
    loan_contract_id  int8         not null,
    customer_id       int8         not null,
    schedule_id       int8,
    overdue_days      int4         default 0,
    collection_type   varchar(32)  default ''::varchar,
    collector         varchar(64)  default ''::varchar,
    collection_result varchar(32)  default ''::varchar,
    promise_date      timestamp,
    content           varchar(500) default ''::varchar,
    attachment_url    varchar(255) default ''::varchar,
    next_follow_time  timestamp,
    create_dept       int8,
    create_by         int8,
    create_time       timestamp,
    update_by         int8,
    update_time       timestamp,
    remark            varchar(500) default null::varchar,
    del_flag          char         default '0'::bpchar,
    constraint collection_record_pk primary key (record_id)
);
create index idx_collection_record_loan ON collection_record (loan_contract_id);
create index idx_collection_record_customer ON collection_record (customer_id);
comment on table collection_record is '催收记录表';
comment on column collection_record.record_id is '催收记录ID';
comment on column collection_record.loan_contract_id is '关联用信合同ID(借据)';
comment on column collection_record.customer_id is '客户ID';
comment on column collection_record.schedule_id is '逾期还款计划ID';
comment on column collection_record.overdue_days is '逾期天数';
comment on column collection_record.collection_type is '催收方式(SMS短信 CALL电话 WHATSAPP EMAIL邮件 FIELD外访)';
comment on column collection_record.collector is '催收人/外包机构';
comment on column collection_record.collection_result is '催收结果(承诺还款/失联/拒还等)';
comment on column collection_record.promise_date is '承诺还款日';
comment on column collection_record.content is '催收内容';
comment on column collection_record.attachment_url is '附件(通话录音/聊天截图,OSS)';
comment on column collection_record.next_follow_time is '下次跟进时间';
