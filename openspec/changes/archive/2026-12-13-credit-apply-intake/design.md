# Design

## Context

现状与动机见 `proposal.md`。与技术选型相关的现状约束：

- 信贷模块 `folypay-credit` 已有 `credit_customer`（扁平宽表，混入身份/工作/影像/设备/银行/地址）、`credit_apply`（申请主表）。
- 对外契约走 `folypay-api-credit` 的 `RemoteCreditService`（Dubbo），由 `RemoteCreditServiceImpl` 实现；REST 由网关（Spring Cloud Gateway，含 `AuthFilter`、`ApiDecryptProperties` 加解密）路由。
- 审批复用 LiteFlow `credit_audit_chain`（ocr→kyc→blacklist→buro→antiFraud→risk→creditLimit→creditEffect），进件落库后进入该链。
- 持久层 MyBatis-Plus：实体继承 `BaseEntity`（create_by/create_time 等），逻辑删除 `@TableLogic delFlag`，敏感字段 `@EncryptField` + 脱敏。

## Goals / Non-Goals

**Goals:**

- 定义统一的进件报文契约（REST 经网关 + Dubbo），承载墨西哥个人信贷全量采集分区。
- 数据模型分两层：稳定自然人主档 + 每次进件的业务快照；按数据类型拆分业务明细表。
- 进件幂等、原始报文 JSON 快照可回溯、按证件号码复用自然人。
- 明细表统一冗余身份字段，支撑免回表查询。

**Non-Goals:**

- 不改动授信审批链的节点逻辑（OCR/KYC/风控等仍为现有/mock 实现）。
- 不实现真实 Buro de Crédito / 支付渠道对接（沿用现有 mock）。
- 不做跨服务的客户 360 视图、标签体系等衍生能力。

## Decisions

### D1 报文传输：REST 经网关 + Dubbo 契约

新增 Dubbo 方法 `RemoteApplyResult applyCredit(RemoteApplyMessage message)`，报文 DTO（`RemoteApplyMessage` 及嵌套分区对象）放在 `folypay-api-credit`，与 `RemoteCreditService` 同层，供任意上游复用。REST 进件入口接收 JSON 报文（经网关 Auth/解密）后调用进件受理逻辑。

- 备选：仅 REST、仅 Dubbo、MQ 异步。选用 REST+Dubbo 是因进件需同步返回受理结果（applyNo/customerId），且要同时支持"外部 REST 进件"与"内部服务 Dubbo 进件"两类调用方。
- REST 入口默认落在信贷服务（经网关路由），与 Dubbo 实现共用同一进件受理服务；不强制新增独立进件微服务（见 Open Questions）。

报文结构：

```text
RemoteApplyMessage
├── header      报文头(seqNo/partnerReqNo/渠道/App版本/时间戳/签名)
├── applyInfo   申请要素(productId/applyAmount/applyTerm/purpose/currency)
├── customerInfo 基本信息(证件类型/证件号码/CURP/RFC/INE/姓名/性别/生日/国籍/婚姻/学历/手机/邮箱)
├── addresses[]   地址(住址/工作地址)
├── employments[] 工作
├── banks[]       收款账户
├── documents[]   影像(类型/URL/OCR结果/质量分)
├── device        设备/行为
└── buro          征信(可选)
```

### D2 两层数据模型：稳定主档 + 业务快照

将现有 `credit_customer` 宽表拆为"稳定自然人主档 + 业务级 1+N 主从"：

```text
customer_info (稳定, document_number UNIQUE, customer_id 跨申请复用)
   │ customer_id 1:N
credit_apply (业务, apply_id) ── credit_customer (业务客户档案头, apply_id + customer_id)
                                   │ 1+N (明细统一 apply_id + 冗余身份字段)
                                   ├─ credit_customer_employment / address / bank
                                   ├─ credit_customer_document / device / buro
credit_apply_payload (原始报文 JSON, apply_id)
```

- 备选 A：保留单宽表。否决——无法按次留痕，多次进件互相覆盖。
- 备选 B：明细挂 `customer_id`（只留当前值）。否决——丢失每次进件的工作/设备/影像历史快照。
- 选定：身份稳定信息入 `customer_info`，时点快照入 apply 维度明细，兼顾复用与留痕。

### D3 明细表统一业务主键与冗余字段

所有 `credit_customer_*` 明细表以 `apply_id` 为业务主键，并统一冗余 `customer_id`、`document_type`、`document_number`、`customer_name`。

- 理由：`credit_*` 表均为业务级别、每次进件不同；冗余身份字段使明细查询无需回表 join 主档。

### D4 自然人唯一与复用

`customer_info.document_number` 加唯一约束。进件时按证件号码查询：存在则复用 `customer_id`（可选更新主档联系信息），不存在则新建。以此替代原"重复 CURP 拒绝进件"。

### D5 幂等

以报文头 `seqNo`/`partnerReqNo` 作为幂等键，进件受理前先查重；重复提交返回首次受理结果。`credit_apply_payload` 记录幂等键，配合唯一索引防并发重复建档。

### D6 原始报文快照

`credit_apply_payload` 保存报文原文 JSON、报文头、接收时间、幂等键，用于审计、补数据、纠纷回溯与风控重放。

### D7 敏感字段

CURP、证件号码、手机号、CLABE、借记卡号、设备指纹、IMEI 等沿用 `@EncryptField` 加密存储 + 脱敏展示，与现有 `credit_customer` 一致。

## 表结构设计

公共：各表继承 `BaseEntity`（create_dept/create_by/create_time/update_by/update_time）+ `@TableLogic delFlag`；下表仅列业务字段。标注 `(冗余)` 的为 D3 统一冗余字段，标注 `(加密)` 的使用 `@EncryptField`。

**customer_info（稳定自然人主档）**

| 字段 | 说明 |
|---|---|
| customer_id | 主键，自然人客户ID |
| document_type / document_number(加密) | 证件类型(INE/CURP/RFC/PASSPORT/NSS)/证件号码，document_number 唯一 |
| customer_name | 客户姓名 |
| curp(加密) / rfc / ine | 墨西哥证件 |
| gender / birthday / nationality / birth_state | 性别/生日/国籍/出生州 |
| marital_status / dependents / education_level | 婚姻/赡养人数/学历 |
| mobile(加密) / email / lang | 手机/邮箱/语言偏好 |

**credit_customer（业务客户档案头，1）**

| 字段 | 说明 |
|---|---|
| id | 主键 |
| apply_id | 业务主键，关联 credit_apply |
| customer_id | 关联 customer_info |
| kyc_level / buro_score / process_status / biz_status | 本次进件业务状态 |

**credit_customer_employment（工作）**：`(apply_id, customer_id, document_type, document_number, customer_name 冗余)` + employment_type、employer_name、employer_rfc、occupation、industry、monthly_income、income_proof_type、seniority_months、pay_frequency、company_address、company_phone。

**credit_customer_address（地址，1:N）**：冗余字段 + address_type(HOME/WORK)、state、municipality、colonia、street、num_exterior、num_interior、postal_code、reference、years_at_address、residence_type。

**credit_customer_bank（银行，1:N）**：冗余字段 + clabe(加密)、bank_code、bank_name、account_type、debit_card_no(加密)。

**credit_customer_document（影像，1:N）**：冗余字段 + doc_type(INE_FRONT/INE_BACK/CURP/ADDRESS_PROOF/INCOME_PROOF/SELFIE/BANK_CARD)、file_url、ocr_result(JSON)、quality_score、anti_fake_result。

**credit_customer_device（设备）**：冗余字段 + device_id(加密)、brand、model、os、os_version、imei(加密)、idfa、gaid、ip、longitude、latitude、sim_operator、app_version、rooted、emulator、network_type。

**credit_customer_buro（征信，可选）**：冗余字段 + buro_score、mop、query_count、report_no、report_url。

**credit_apply_payload（原始报文快照）**：apply_id、customer_id、seq_no(幂等键)、partner_req_no、payload(原始报文JSON)、receive_time。

**credit_apply**：沿用现有，仅确认 `customer_id` 指向 `customer_info`，保留申请要素与业务/流程状态。

## Risks / Trade-offs

- [现有 credit_customer 为宽表，改造影响现有查询/接口] → 通过迁移计划先建新表并回填，旧字段保留一个过渡期，接口逐步切换到新模型。
- [冗余身份字段可能与主档不一致] → 冗余字段仅在进件时写入快照，主档变更不回刷历史快照（快照本就代表进件时点）。
- [报文分区多、字段量大，校验复杂] → 报文 DTO 用 Bean Validation 分组校验，必填子集按产品配置。
- [document_number 唯一与加密存储冲突（加密后难做等值查询）] → 对证件号码额外存哈希列用于等值/唯一查询，密文列用于展示脱敏。

## Migration Plan

1. 新建 `customer_info`、`credit_apply_payload` 及各 `credit_customer_*` 明细表。
2. 历史 `credit_customer` 数据按证件号码去重回填 `customer_info`；工作/地址/银行/影像/设备字段分别回填到对应明细表。
3. `credit_customer` 改造为业务档案头（保留 apply 关联与业务状态），旧宽表字段保留一个过渡期后下线。
4. 回滚：保留旧表备份，切换前可通过特性开关回退到旧读写路径。

## 已确认决策（原 Open Questions）

- REST 进件入口暂放在信贷服务中（经网关路由），后续可能独立为单独的进件微服务；Dubbo 契约保持不变。
- 征信分区首期使用 mock，沿用 `MockBuroServiceImpl`，后续再接入真实 Buro de Crédito。
