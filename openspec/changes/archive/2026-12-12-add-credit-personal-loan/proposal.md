# Proposal

## Why

项目面向墨西哥海外市场开展个人信贷业务（现金消费贷、消费分期、个人经营贷）。当前 `folypay-credit` 模块仅为可运行骨架（只有 `/health` 与 `ping`），没有领域模型、账务能力与数据源。需要在复用现有微服务底座的前提下，从零建设覆盖「产品配置 → 客户进件 → 授信 → 用信 → 还款 → 贷后」的全生命周期信贷核心，并保证全流程可追溯、可审计。

本变更采用「信贷核心跑通」定位：领域模型、双状态机、账务（还款计划/计息/核销/逾期）、可配置审批与审计留痕做真实；支付、风控、征信通过接口 + 本地模拟实现，预留真实通道对接，不阻塞于当前缺失的支付/风控模块。

## What Changes

- 新增信贷产品配置能力：以现金消费贷为 MVP，产品模型可扩展至消费分期、个人经营贷；含利率、CAT（墨西哥总年化成本）、IVA 税费、费用、期限、额度模式、还款渠道配置。
- 新增客户进件与 KYC 能力：墨西哥证件体系（CURP/RFC/INE）、墨西哥地址结构、CLABE 银行账号、+52 手机号、设备指纹与进件渠道等反欺诈要素。
- 新增授信能力：授信申请、审批、授信合同、额度账户（循环额度），授信与用信分离。
- 新增用信能力：用信申请、审批、用信合同（`bill_no` 借据号 / `contract_no` 合同标志编号分离）、放款。
- 新增还款能力：还款计划、还款申请、核销（本金/利息/费用/税/罚息）、还款流水、额度恢复与结清。
- 新增贷后能力：逾期判定与罚息、催收记录留存。
- 引入双状态机：`process_status`（流程/处理状态）与 `biz_status`（业务状态）分离，处理失败与审批拒绝解耦。
- 引入 LiteFlow 可配置审批节点：OCR、KYC、黑名单、征信、反欺诈、风控、额度测算、支付、核销等拆为可插拔 component，chain 支持配置化。
- 建立全链路可审计留痕：流程节点执行记录、审批记录、额度流水（含变更原因）、单据状态变更记录、催收记录。
- 所有业务表携带 `partner_req_no`（合作方请求流水号，建议配 `partner_code` 做幂等）；loan 域各表携带 `credit_contract_id` 贯通授信到借还全链路。
- `folypay-credit` 接入 `common-mybatis` 与独立数据源，扩展 `folypay-api-credit` Dubbo 契约，包结构与命名对齐 `folypay-system`。

## Capabilities

### New Capabilities

- `credit/product`: 信贷产品配置，定义产品类型、利率、CAT、税费、费用、期限、额度模式与还款渠道。
- `credit/customer`: 客户进件与 KYC，覆盖墨西哥证件、地址、银行账号、反欺诈与客户状态管理。
- `credit/grant`: 授信申请、审批、授信合同与额度账户（循环额度）管理。
- `credit/loan`: 用信申请、审批、用信合同（借据）与放款。
- `credit/repayment`: 还款计划、还款申请、核销、还款流水与结清。
- `credit/collection`: 贷后逾期判定、罚息与催收记录。
- `credit/audit`: LiteFlow 可配置审批节点与全链路可审计留痕（节点执行、审批、额度、状态变更、催收）。

### Modified Capabilities

（无：项目当前无既有 specs，全部为新增能力。）

## Impact

- **受影响代码**：`folypay-modules/folypay-credit` 新增 `domain/{bo,vo}`、`mapper`、`service/{impl}`、`controller`、`liteflow`、`core`（计息/核销引擎）、`enums` 等包；`folypay-api/folypay-api-credit` 扩展远程契约。
- **数据库**：新增独立 credit 业务库与建表脚本（遵循 `script/sql/postgres` 建表标准）；`script/config/nacos/folypay-credit.yml` 接入 `spring.datasource.dynamic`。
- **依赖**：`common-mybatis`、`common-liteflow`、`common-service-impl`、`common-sensitive`、`common-excel`、`folypay-api-system`；审批留痕复用 `sys_oper_log`。
- **外部系统（模拟 + 接口预留）**：支付通道（SPEI 放款、SPEI/OXXO/CARD 还款）、风控决策（`risk` 模块）、征信（Buró de Crédito）。
- **前端**：`plus-ui` 新增信贷管理页面（产品/客户/授信/用信/还款/贷后/审计），后续迭代接入。
- **非目标**：真实支付/风控/征信对接、多币种结算、真实资金清结算、共同借款人/担保、证券化与资产管理。
