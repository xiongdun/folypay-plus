# Design

## Context

`folypay-credit` 当前为骨架（仅 `/health`、`ping`，无 domain/mapper，未引 `common-mybatis`，Nacos 注明未接库）。可复用底座：`common-mybatis`（BaseMapperPlus/QueryBuilder/多数据源/数据权限）、`common-liteflow`（基础组件 + LiteFlowUtils，workflow 已示范 `@LiteflowComponent` + `rule-source: classpath:liteflow/*.el.xml`）、`common-service-impl`（字典/权限本地调用经 Dubbo 到 system）、`common-sensitive`（脱敏/加密）、`folypay-api-system`。`risk`、`mall` 同为骨架，无现成支付模块。市场为墨西哥，业务动机见 proposal.md - Why。

## Goals / Non-Goals

**Goals:**
- 全生命周期信贷核心：产品/客户/授信/用信/还款/贷后，现金消费贷 MVP，产品模型可扩展。
- 双状态机解耦流程进度与业务语义；账务（计划/计息/核销/逾期）做真实。
- LiteFlow 可配置审批节点 + 全链路可审计留痕。
- 墨西哥本地化：CURP/RFC/INE、墨西哥地址、CLABE、OXXO/SPEI、CAT、IVA、MXN。
- 支付/风控/征信接口预留 + 本地模拟，真实通道可后接。

**Non-Goals:**
- 真实支付通道、真实风控引擎、真实征信对接。
- 多币种结算、资金清结算、共同借款人/担保、资产证券化。
- 复杂贷后报表与 BI、前端全量页面（前端后续迭代）。

## Decisions

### D1 分层与包结构（对齐 folypay-system）
沿用 system 的分层与命名约定，不新增分层：
```
org.dromara.credit
├── controller/          按域拆分 XxxController（继承 BaseController）
├── domain/              实体(扁平) + bo/ + vo/
├── mapper/              XxxMapper extends BaseMapperPlus<Entity, Vo>
├── service/             IXxxService
├── service/impl/        XxxServiceImpl
├── liteflow/            credit/loan/disburse/repay/postloan 各环节 component
├── core/                计息 + 还款计划生成 + 核销 引擎
├── enums/               产品/授信/用信/还款/计划 等状态枚举
└── dubbo/               RemoteCreditServiceImpl（扩展）
```
- 命名映射：`CreditProductController` / `ICreditProductService` / `CreditProductServiceImpl` / `CreditProduct` / `CreditProductBo` / `CreditProductVo` / `CreditProductMapper`。
- 编码约定沿用 system：`@RequiredArgsConstructor` + 业务短名注入、`selectPageXxxList/selectXxxById/insertXxx/updateXxx/deleteXxxByIds`、`QueryBuilder.lambda(...).likeIfText/eqIfText/betweenParams`、`MapstructUtils.convert`、`PageResult.build`、`ServiceException`。
- 权限标识：`credit:product:*`、`credit:customer:*`、`credit:grant:*`、`credit:loan:*`、`credit:repay:*`、`credit:collection:*`、`credit:audit:*`。
- 理由：与仓库强约定一致，降低学习与维护成本；备选"按信贷子域再建分层包"被否决（违背 project 约定）。

### D2 数据模型（遵循 script/sql/postgres 建表标准）
建表标准：`int8` 主键 + `constraint <表>_pk`；审计固定 `create_dept/create_by/create_time/update_by/update_time/remark`；`del_flag char default '0'`；金额 `numeric(18,2)`；利率 `numeric(10,6)` 存小数（日利率=年利率/360）；币种 `char(3)` 默认 `MXN`；状态 `varchar(32)` 配字典；`comment on table/column` + 必要 `create index`。

核心表（10）与留痕表（5）：
- `credit_product` 产品：product_code(唯一)/product_name/product_name_es/product_type/currency/credit_mode/min~max_amount/min~max_term/term_unit/interest_rate/cat_rate/overdue_rate/late_fee/tax_rate/fee_rate/repay_method/support_channels/grace_days/effective~expire_date/biz_status。
- `credit_customer` 客户：customer_no/user_id/customer_name/curp(唯一)/rfc/ine/gender/birthday/mobile/email/state/municipality/colonia/postal_code/street/clabe/bank_code/bank_name/occupation/monthly_income/buro_score/kyc_level/ine_front_url/ine_back_url/selfie_url/device_id/register_ip/register_channel/lang/process_status/biz_status。
- `credit_apply` 授信申请：apply_no/customer_id/product_id/apply_amount/currency/apply_term/purpose/apply_channel/apply_ip/device_id/buro_score/risk_score/risk_result/approve_*/expire_date/partner_req_no/process_status/biz_status。
- `credit_contract` 授信合同：contract_no/apply_id/customer_id/product_id/contract_amount/currency/interest_rate/cat_rate/sign_date/effective_date/expire_date/file_url/partner_req_no/process_status/biz_status。
- `credit_line` 额度账户：contract_id/customer_id/product_id/total_amount/used_amount/available_amount/frozen_amount/currency/effective_date/expire_date/version(乐观锁)/biz_status。
- `loan_apply` 用信申请：apply_no/credit_contract_id/line_id/customer_id/product_id/loan_amount/currency/loan_term/repay_method/interest_rate/purpose/apply_channel/device_id/approve_*/partner_req_no/process_status/biz_status。
- `loan_contract` 用信合同：**bill_no(借据号,唯一)** / **contract_no(借款合同标志编号)** /credit_contract_id/loan_apply_id/line_id/customer_id/product_id/principal/currency/interest_rate/cat_rate/repay_method/loan_term/total_interest/total_tax/total_amount/disburse_time/disburse_clabe/disburse_channel/disburse_trans_no/settle_time/partner_req_no/process_status/biz_status。
- `repay_schedule` 还款计划：loan_contract_id/credit_contract_id/period/due_date/principal/interest/fee/tax/overdue_fee/paid_*/remain_amount/oxxo_reference/settle_date/biz_status。
- `repay_apply` 还款申请：apply_no/loan_contract_id/credit_contract_id/customer_id/repay_type/repay_amount/currency/pay_channel/clabe/oxxo_reference/repay_time/verify_time/partner_req_no/process_status/biz_status。
- `repay_record` 还款流水：repay_apply_id/loan_contract_id/credit_contract_id/schedule_id/customer_id/amount/currency/principal_amount/interest_amount/fee_amount/tax_amount/overdue_amount/pay_channel/trans_no/repay_time/biz_status。
- 留痕表：`flow_node_log`（节点执行）、`approve_log`（审批）、`credit_line_log`（额度流水含 change_reason 与前后快照）、`biz_status_log`（状态变迁）、`collection_record`（催收含附件）。

关键决策：
- **bill_no 与 contract_no 分离**：bill_no 为系统唯一借据号（业务主键），contract_no 为合同文本编号，避免"借据号=合同号"的歧义。
- **credit_contract_id 贯穿 loan 域**：loan_apply/loan_contract/repay_schedule/repay_apply/repay_record 均冗余 credit_contract_id，授信合同可直连全部借还单据，免多级 join。
- **partner_req_no 全业务单据携带**，建议补 `partner_code` 组成 `(partner_code, partner_req_no)` 幂等键；备选"仅 partner_req_no"在多合作方下会撞号。
- **额度并发用 version 乐观锁**：额度占用/释放高频并发，必须防超用。

### D3 双状态机
- `process_status`（流程/处理）：PENDING→PROCESSING→SUCCESS/FAIL(+CANCELED)，描述单据处理进度，FAIL 可重试。
- `biz_status`（业务）：各对象业务生命周期，REJECTED/EXPIRED/INVALID/SETTLED/CLOSED 为终态。
- 原则：**处理失败 ≠ 审批拒绝**；拒绝=流程 SUCCESS+业务 REJECTED；异常=流程 FAIL 可重试、不进业务终态。
- 单据（申请/合同）双状态；状态对象（额度/计划/流水）仅 biz_status。
- 理由：进度与业务解耦，重试与终态清晰；备选"单状态字段"无法区分技术失败与业务拒绝，否决。

### D4 LiteFlow 可配置审批节点
- 复用 `common-liteflow`，component 命名/分包对齐 workflow（`XxxComponent`，`liteflow/<环节>`）。
- chain：`credit_audit_chain`、`loan_audit_chain`、`disburse_chain`、`repay_chain`、`postloan_chain`。
  - credit_audit_chain：`ocr→kyc→blacklist→buro→antiFraud→risk→creditLimit→[manualAudit]→creditEffect`
  - loan_audit_chain：`lineCheck→blacklist→risk→loanRate→[manualAudit]→loanEffect`
  - disburse_chain：`accountCheck→payment→repayPlan→lineOccupy`
  - repay_chain：`channel→payment→writeOff→lineRelease→settle`
  - postloan_chain：`overdue→collection`
- 配置化：MVP 用 `classpath:liteflow/*.el.xml`（同 workflow），预留 LiteFlow 数据库 `rule-source`（chain EL 存表）实现节点可插拔/排序/开关。
- 节点留痕：LiteFlow 全局监听器（ExecutorListener/切面）在每个 component 前后自动写 `flow_node_log`（入参/出参快照、结果、耗时、失败原因），节点无需各自记录。
- 理由：节点可编排、可插拔、可审计；备选"硬编码审批流程"不可配置且难留痕，否决。

### D5 计息与核销引擎（core）
- 计息：日利率=年利率/360；支持等额本息、等额本金、先息后本、随借随还；放款时生成还款计划（本金/利息/费用/税/到期日）。
- 核销：按「费用→罚息→利息→本金」顺序冲抵，写 `repay_record` 明细，更新 `repay_schedule`（PARTIAL/PAID）。
- 额度：循环额度核销后恢复可用并记 `credit_line_log`；全部期次还清则借据 SETTLED。
- 逾期：到期未还转 OVERDUE，按 overdue_rate 计罚息、可加 late_fee。
- 金额精度：`numeric(18,2)` 统一两位小数，舍入规则集中定义（末期尾差调整）。
- 理由：账务是信贷心脏，必须真实且可对账；支付/风控模拟不影响账务真实性。

### D6 全链路可审计留痕
- `flow_node_log`（节点执行）、`approve_log`（人工审批）、`credit_line_log`（额度变动含原因+快照）、`biz_status_log`（状态变迁）、`collection_record`（催收含附件 OSS），叠加框架 `sys_oper_log`。
- 任一单据可按 biz_no 回放"走了哪些节点、谁批的、额度怎么变、状态怎么迁、催收怎么做"。
- 理由：满足"可追溯可审计"硬性要求；留痕与业务写入同事务或可靠异步，保证不丢。

### D7 外部接口预留与本地模拟
- 支付：定义放款/扣款接口，本地模拟实现（直接成功 + 写模拟通道流水号），预留 SPEI 放款、SPEI/OXXO/CARD 还款真实通道扩展点。
- 风控：定义授信/用信决策接口，本地模拟（默认通过 + 可配规则），预留 `risk` 模块 Dubbo 对接。
- 征信：定义 Buró 查询接口，本地模拟返回评分，仅落 `buro_score` 字段。
- 理由：B 定位下不阻塞于缺失模块；接口抽象使真实对接不推翻领域模型。

### D8 数据源与 Dubbo 接线
- `folypay-credit/pom.xml` 增加 `common-mybatis`；新建独立 credit 库，`script/config/nacos/folypay-credit.yml` 配 `spring.datasource.dynamic`（参考 `folypay-system.yml`）。
- `folypay-api-credit` 扩展远程契约（如额度查询、借据查询），`credit/dubbo` 实现；跨服务一律走 Dubbo，不直接注入他模块 mapper。
- 建表脚本遵循 `script/sql/postgres` 风格，同时提供 MySQL 版本（与现有 `ry-*.sql` 双轨一致）。

## Risks / Trade-offs
- 计息/核销精度与尾差 → 统一两位小数与舍入规则、末期尾差调整、以对账用例覆盖。
- 额度并发超用 → `version` 乐观锁 + 占用/释放同事务 + 流水留痕。
- 节点留痕写库量较大 → 异步批量落 `flow_node_log`，失败不阻断主流程，关键节点同步。
- 模拟支付/风控与真实行为差异 → 接口契约先行，模拟仅替代实现，接入时回归全链路。
- 多状态字段一致性 → 状态迁移集中在 service 层并统一写 `biz_status_log`，禁止散落赋值。

## Migration Plan
1. 建 credit 库并执行建表脚本；Nacos 配置数据源与字典（状态/渠道/还款方式/变动类型）。
2. credit 模块接 mybatis，按域实现 CRUD 与状态机。
3. 接入 LiteFlow chain 与节点、账务引擎、留痕体系。
4. 接支付/风控/征信模拟实现并联调全链路。
5. 回滚：新业务库独立，可整库下线；骨架 `/health`、`ping` 保持兼容。

## Open Questions
- 是否启用 `partner_code` 与 `(partner_code, partner_req_no)` 幂等键（默认建议启用，单合作方可先仅 `partner_req_no`）。
- 默认还款渠道优先级：放款 SPEI、还款首推 OXXO 是否符合运营预期。
- 催收是否本期即提供登记界面，或先建表预留、功能后做。
