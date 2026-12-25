# Design

## Context

- 旧版分期旅程已具备完整客户还款视图：`/shop/installment/:orderNo/progress` 下的 `ProgressPanel` 展示借据号与逐期还款计划，`PaymentPanel` 负责首付/还款发起、支付记录和查单恢复；后端已有 `/mall/app/installment/{orderNo}/repayment-plan`、`/repayments`、`/payments` 接口。
- 版本化流程订单（`mall_order.purchase_process_id` 非空）目前从“我的分期”列表点击后总是回到流程详情页，而流程页只有状态与“我的分期与还款”入口，形成列表与流程页之间的循环。
- 版本化授信的信贷内部客户 ID 与商城用户 ID 不同；支付查询已经通过 `mallOrderNo + mallUserId` 映射到信贷客户 ID，但还款计划查询与发起还款尚未使用同一映射。
- 借据信息保存在 `loan_contract`，当前客户还款计划响应只有借据号和还款计划，没有借据摘要字段。

## Goals / Non-Goals

**Goals:**

- 版本化订单放款成功后，客户能从列表和流程页进入借据与还款页，查看借据摘要、逐期还款计划、还款记录并发起还款。
- 所有“我的分期”入口按阶段进入确定的目标页，不存在自动回跳形成的闭环。
- 版本化订单在还款计划查询、还款发起、支付查询/恢复中使用统一的商城客户到信贷客户归属解析。
- 复用现有 `ProgressPanel`、`PaymentPanel`、还款接口与支付恢复机制，不新增平行实现。

**Non-Goals:**

- 不改变信贷放款、额度占用、还款核销、逾期计算和渠道适配规则。
- 不新增还款渠道或改变首付支付链路。
- 不新增借据合同文件下载、发票或催收功能。
- 不改变无 `purchase_process_id` 的旧分期订单现有旅程与接口行为。
- 不修改管理端用信/还款页面。

## Decisions

### 1. 复用旧分期旅程的还款页作为版本化订单贷后页面

版本化订单在 `REPAYING` / `COMPLETED` 时进入现有旅程页 `/shop/installment/:orderNo/progress`，而不是新建专属页面。

路由契约：

| 订单阶段 | 列表项目标 | 说明 |
|---|---|---|
| 待授信 / 授信处理中 / 首付未完成（有 `processNo`） | `ShopPurchaseCredit` | 继续版本化授信与首付 |
| 放款处理中 / 放款拒绝 | `ShopPurchaseProcess` | 查看放款进度、失败原因与重试 |
| 还款中 / 已完成（有 `processNo`） | `ShopInstallmentEntry` | 借据与还款页 |
| 无 `processNo` 的旧订单 | `ShopInstallmentEntry` | 保持原有旅程 |

- `installmentEntryTarget` 只对版本化订单的 `REPAYING/COMPLETED` 返回 `ShopInstallmentEntry`，不再返回 `ShopPurchaseProcess`。
- `journey.vue` 的 `purchaseFlowTarget` 仅在放款前步骤跳回流程页；当旅程步骤为 `REPAYMENT` / `COMPLETED` 时不再自动重定向。
- 流程详情页在 `REPAYING/COMPLETED` 展示“查看借据与还款计划”按钮，目标为同一还款页；保留正常返回链接，不做自动回跳。
- 列表卡片增加箭头和与阶段匹配的“查看借据与还款 / 查看放款进度 / 继续办理授信”提示。
- 选择理由：现有 `ProgressPanel` / `PaymentPanel` 已覆盖还款表单、支付查单恢复、轮询终止和多语言，重新实现会重复已有能力；目标是让列表成为稳定索引，目标页不再反向重定向。

### 2. 版本化流程订单的旅程投影返回真实还款步骤

`AppInstallmentJourneyServiceImpl.getJourney` 对带 `purchaseProcessId` 的订单：

- 订单状态 `REPAYING`：`currentStep = REPAYMENT`，`allowedActions` 包含 `VIEW_REPAYMENT`；有 `billNo` 时包含 `START_REPAYMENT`。
- 订单状态 `COMPLETED`：`currentStep = COMPLETED`，`allowedActions` 包含 `VIEW_REPAYMENT`。
- 其余放款前或无借据状态维持 `PURCHASE_FLOW`、`UNKNOWN` 和空动作，继续由流程页承接。
- 保持 `creditAvailability = PURCHASE_FLOW`、`processNo`、`billNo`、`orderStatus` 等既有字段，避免再调用旧版信贷旅程接口。

### 3. 信贷侧统一版本化客户归属解析

在信贷侧提取/复用现有“商城用户 ID -> 信贷客户 ID”的解析规则（按 `mallOrderNo + mallUserId` 查 `credit_apply` 得到 `customerId`，未找到时回退调用方 ID），用于：

- `getRepaymentPlan(mallOrderNo, customerId)`：用解析后的客户 ID 查询 `loan_apply` 和借据，保证版本化订单返回真实借据与还款计划。
- `InstallmentPaymentServiceImpl.start` 的 `REPAYMENT` 分支：所有权校验与 `RepayApply` 写入使用解析后的信贷客户 ID；`DOWN_PAYMENT` 分支继续使用商城用户 ID，避免破坏版本化首付的 `mallUserId` 校验。
- `get` / `recover` / `list` 继续使用同一解析规则。

归属不匹配时保持拒绝；商城侧“订单已还款中但信贷返回未放款”的状态冲突校验保持不变。

### 4. 扩展还款计划响应投影真实借据摘要

- 在 `RemoteRepayPlanVo` 和 `AppRepayPlanVo` 增加借据摘要字段：`principal`、`loanTerm`、`interestRate`、`catRate`、`repayMethod`、`disburseTime`、`totalInterest`、`totalTax`、`totalAmount`，沿用既有 `billNo` / `loanStatus` / `currency` / `schedules`。
- 数据来源为 `loan_contract` 真实字段；未放款或借据不存在时不填充摘要字段，避免伪造借据。
- 不暴露内部主键、审批意见、风险决策等客户无需要的字段。
- 前端类型同步扩展，在 `ProgressPanel` 增加“借据信息”区块，展示借据号、本金、期数、年利率、还款方式、放款时间、总利息、总税费、总应还和借据状态；下方继续展示现有逐期还款计划与 `PaymentPanel` 还款操作。

### 5. 防循环回归测试

- 前端单测覆盖 `installmentEntryTarget`：`REPAYING` / `COMPLETED` 版本化订单返回 `ShopInstallmentEntry` 而非 `ShopPurchaseProcess`；放款中仍返回流程页；旧订单行为不变。
- 前端页面测试覆盖 `journey.vue` 在 `REPAYMENT/COMPLETED` 下不触发流程页重定向，流程页按钮能进入还款页。
- 后端单测覆盖版本化流程订单旅程投影的步骤/允许动作、`getRepaymentPlan` 与发起还款的客户归属映射、借据摘要字段，以及跨客户拒绝和状态冲突。

## Risks / Trade-offs

- [复用旧旅程页面可能影响旧订单行为] → 版本化分支单独判断 `purchaseProcessId` 与当前步骤；旧订单现有旅程投影与路由测试保持通过。
- [客户 ID 映射错误可能放宽归属校验] → 映射必须同时匹配 `mallOrderNo` 和 `mallUserId`；映射失败时保持原拒绝语义，并补跨客户测试。
- [首付分支被误改导致版本化首付失败] → 仅在 `REPAYMENT` 分支解析客户 ID；`DOWN_PAYMENT` 保持 `mallUserId`，补首付回归测试。
- [借据摘要字段与客户端契约不一致] → 字段同时扩展信贷 API、商城 VO、前端类型，并用序列化/映射测试校验。
- [商城订单仍为 `REPAYING` 但借据已结清] → 页面以还款计划返回的 `loanStatus` 展示结清状态，不强制改写订单成交状态。

## Migration Plan

- 无数据库表结构变更，无历史数据迁移；部署后已有 `REPAYING` 版本化订单即可通过新路由与接口查看借据和还款计划。
- 上线顺序：先发布 `folypay-credit` 与 `folypay-mall`（响应字段为增量扩展，向后兼容），再发布 `plus-ui`；前端与后端之间无破坏性契约。
- 回滚：回退 `plus-ui` 路由与流程页入口即可恢复原展示；后端新增响应字段为可选字段，单独回退后端不影响旧页面。
