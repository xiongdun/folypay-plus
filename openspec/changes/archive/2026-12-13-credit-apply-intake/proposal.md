# Proposal

## Why

当前授信进件缺少统一的"申请授信报文"契约与配套的采集数据落库模型：客户各类信息（基本/工作/影像/设备等）混在 `credit_customer` 一张扁平宽表中，自然人身份与每次进件的业务快照未分离，无法支撑按次留痕、审计回溯与风控重放。需要面向墨西哥个人信贷市场定义标准进件报文，并按数据类型建立业务表，区分"稳定自然人主档"与"业务级进件快照"。

## What Changes

- 新增进件报文契约：REST（经网关，Auth/解密）→ Dubbo `RemoteCreditService.applyCredit(报文)`；报文含报文头、申请要素、客户基本信息、地址、工作、银行、影像、设备、征信等分区。
- 新增进件受理能力：报文幂等校验、原始报文 JSON 快照落库、按证件号码复用/新建自然人主档、拆解报文落业务表后进入既有 LiteFlow 授信审批链。
- 客户数据模型重构为两层：
  - 新增稳定自然人主档 `customer_info`：证件号码唯一，`customer_id` 跨申请复用，只存主要基本信息。
  - `credit_customer` 改造为业务级客户档案头（1+N 主从的"1"），按 `apply_id` 维度，承载业务状态。
  - 新增分类型业务明细表：工作、地址、银行、影像、设备、征信，统一以 `apply_id` 为业务主键，并冗余 `customer_id`、证件类型、证件号码、客户名称。
- **BREAKING**：`credit_customer` 由原扁平宽表改为业务级档案头，原工作/影像/设备/银行等字段下沉到对应明细表；重复证件进件由"拒绝"改为"复用自然人主档"。

## Capabilities

### New Capabilities

- `credit/intake`: 授信申请进件受理——定义进件报文契约（REST 经网关 + Dubbo），负责报文幂等、原始报文快照、自然人复用/建档与分类型落库。

### Modified Capabilities

- `credit/customer`: 客户数据模型由单表宽表重构为"稳定自然人主档 `customer_info` + 业务级 `credit_customer` 1+N 主从"；主证件唯一性由"拒绝重复"改为"复用主档"；按数据类型拆分工作/地址/银行/影像/设备/征信明细表并统一冗余字段。

## Impact

- 代码：`folypay-api-credit`（新增进件报文 DTO 与 Dubbo 方法）、`folypay-credit`（进件受理服务、领域模型、Mapper、落库逻辑）、`CreditCustomer`/`CreditApply` 相关 domain/service。
- 数据表：新增 `customer_info`、`credit_apply_payload`、`credit_customer_employment`/`address`/`bank`/`document`/`device`/`buro`；改造 `credit_customer`。
- 流程：复用现有 LiteFlow `credit_audit_chain`，进件落库后进入审批。
- 安全：证件号、CURP、手机号、CLABE、设备指纹、IMEI 等敏感字段沿用 `@EncryptField` + 脱敏展示。
