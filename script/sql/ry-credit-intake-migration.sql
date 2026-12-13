-- ============================================================
-- credit-apply-intake 历史数据迁移脚本
-- 目标: credit_customer 宽表 -> customer_info(稳定自然人主档) + credit_customer_*(业务明细快照)
-- 前置: 先执行 ry-credit.sql 中的新表 DDL 与 credit_customer 改造(新增 id/apply_id)
-- 约定:
--   1. 证件号码以历史主证件 CURP 作为 document_number, document_type='CURP'
--   2. 明细快照以 credit_apply.apply_id 为业务维度; 同一客户多次申请各自生成独立快照
--   3. 主键使用 UUID_SHORT() 生成唯一 bigint(一次性迁移, 与应用雪花ID不冲突)
--   4. customer_info 全量去重回填; 明细仅迁移存在 credit_apply 的客户
-- 注意: 本脚本需在有库环境执行; 执行后请运行末尾抽样校验 SQL 核对数据一致
-- ============================================================

-- ------------------------------------------------------------
-- 0. 业务档案头回填代理主键 id, 并关联其最新一笔授信申请 apply_id
-- ------------------------------------------------------------
update credit_customer c set c.id = uuid_short() where c.id is null or c.id = 0;
update credit_customer c
join (select customer_id, max(apply_id) as apply_id from credit_apply group by customer_id) a
  on a.customer_id = c.customer_id
set c.apply_id = a.apply_id;

-- ------------------------------------------------------------
-- 1. 自然人主档去重回填(按证件号码 CURP 去重)
--    customer_info.customer_id 复用历史 credit_customer.customer_id, 保持各业务表外键一致
-- ------------------------------------------------------------
insert into customer_info (
  customer_id, document_type, document_number, customer_name, curp, rfc, ine,
  gender, birthday, mobile, email, lang, create_time, update_time, del_flag
)
select
  min(c.customer_id), 'CURP', c.curp, max(c.customer_name), c.curp, max(c.rfc), max(c.ine),
  max(c.gender), max(c.birthday), max(c.mobile), max(c.email), max(c.lang), now(), now(), '0'
from credit_customer c
where c.curp is not null and c.curp <> ''
group by c.curp;

-- ------------------------------------------------------------
-- 2. 工作信息下沉( occupation / monthly_income )
-- ------------------------------------------------------------
insert into credit_customer_employment (
  id, apply_id, customer_id, document_type, document_number, customer_name,
  occupation, monthly_income, create_time, update_time, del_flag
)
select
  uuid_short(), a.apply_id, c.customer_id, 'CURP', c.curp, c.customer_name,
  c.occupation, c.monthly_income, now(), now(), '0'
from credit_customer c
join credit_apply a on a.customer_id = c.customer_id
where (c.occupation is not null and c.occupation <> '') or c.monthly_income is not null;

-- ------------------------------------------------------------
-- 3. 地址信息下沉( state/municipality/colonia/street/postal_code )
-- ------------------------------------------------------------
insert into credit_customer_address (
  id, apply_id, customer_id, document_type, document_number, customer_name,
  address_type, state, municipality, colonia, street, postal_code, create_time, update_time, del_flag
)
select
  uuid_short(), a.apply_id, c.customer_id, 'CURP', c.curp, c.customer_name,
  'HOME', c.state, c.municipality, c.colonia, c.street, c.postal_code, now(), now(), '0'
from credit_customer c
join credit_apply a on a.customer_id = c.customer_id
where c.state is not null and c.state <> '';

-- ------------------------------------------------------------
-- 4. 银行账户下沉( clabe/bank_code/bank_name )
-- ------------------------------------------------------------
insert into credit_customer_bank (
  id, apply_id, customer_id, document_type, document_number, customer_name,
  clabe, bank_code, bank_name, create_time, update_time, del_flag
)
select
  uuid_short(), a.apply_id, c.customer_id, 'CURP', c.curp, c.customer_name,
  c.clabe, c.bank_code, c.bank_name, now(), now(), '0'
from credit_customer c
join credit_apply a on a.customer_id = c.customer_id
where c.clabe is not null and c.clabe <> '';

-- ------------------------------------------------------------
-- 5. 影像信息下沉( ine_front_url/ine_back_url/selfie_url )
-- ------------------------------------------------------------
insert into credit_customer_document (
  id, apply_id, customer_id, document_type, document_number, customer_name,
  doc_type, file_url, create_time, update_time, del_flag
)
select uuid_short(), a.apply_id, c.customer_id, 'CURP', c.curp, c.customer_name,
       'INE_FRONT', c.ine_front_url, now(), now(), '0'
from credit_customer c join credit_apply a on a.customer_id = c.customer_id
where c.ine_front_url is not null and c.ine_front_url <> '';

insert into credit_customer_document (
  id, apply_id, customer_id, document_type, document_number, customer_name,
  doc_type, file_url, create_time, update_time, del_flag
)
select uuid_short(), a.apply_id, c.customer_id, 'CURP', c.curp, c.customer_name,
       'INE_BACK', c.ine_back_url, now(), now(), '0'
from credit_customer c join credit_apply a on a.customer_id = c.customer_id
where c.ine_back_url is not null and c.ine_back_url <> '';

insert into credit_customer_document (
  id, apply_id, customer_id, document_type, document_number, customer_name,
  doc_type, file_url, create_time, update_time, del_flag
)
select uuid_short(), a.apply_id, c.customer_id, 'CURP', c.curp, c.customer_name,
       'SELFIE', c.selfie_url, now(), now(), '0'
from credit_customer c join credit_apply a on a.customer_id = c.customer_id
where c.selfie_url is not null and c.selfie_url <> '';

-- ------------------------------------------------------------
-- 6. 设备信息下沉( device_id / register_ip )
-- ------------------------------------------------------------
insert into credit_customer_device (
  id, apply_id, customer_id, document_type, document_number, customer_name,
  device_id, ip, create_time, update_time, del_flag
)
select
  uuid_short(), a.apply_id, c.customer_id, 'CURP', c.curp, c.customer_name,
  c.device_id, c.register_ip, now(), now(), '0'
from credit_customer c
join credit_apply a on a.customer_id = c.customer_id
where c.device_id is not null and c.device_id <> '';

-- ------------------------------------------------------------
-- 7. 征信信息下沉( buro_score )
-- ------------------------------------------------------------
insert into credit_customer_buro (
  id, apply_id, customer_id, document_type, document_number, customer_name,
  buro_score, create_time, update_time, del_flag
)
select
  uuid_short(), a.apply_id, c.customer_id, 'CURP', c.curp, c.customer_name,
  c.buro_score, now(), now(), '0'
from credit_customer c
join credit_apply a on a.customer_id = c.customer_id
where c.buro_score is not null;

-- ============================================================
-- 抽样校验(执行后核对)
-- ============================================================

-- 校验1: 自然人主档数 应等于 历史去重证件数
select (select count(*) from customer_info) as info_cnt,
       (select count(distinct curp) from credit_customer where curp is not null and curp <> '') as legacy_doc_cnt;

-- 校验2: 明细快照数 与 申请维度抽样(工作/地址/银行/影像/设备/征信)
select (select count(*) from credit_customer_employment) as employment_cnt,
       (select count(*) from credit_customer_address)    as address_cnt,
       (select count(*) from credit_customer_bank)       as bank_cnt,
       (select count(*) from credit_customer_document)   as document_cnt,
       (select count(*) from credit_customer_device)     as device_cnt,
       (select count(*) from credit_customer_buro)       as buro_cnt;

-- 校验3: 抽样核对某客户的工作快照与历史一致(替换 :curp 为抽样证件号)
-- select e.apply_id, e.customer_id, e.document_number, e.occupation, e.monthly_income
-- from credit_customer_employment e where e.document_number = :curp;
