# Design

## Context

- 客户 H5 借据与还款页由 `ProgressPanel.vue` 展示借据摘要和逐期还款计划，由 `PaymentPanel.vue` 在还款阶段展示还款记录与还款发起表单。
- 现有 `startRepayment` 前端动作会把 `amount`、`channel`、可选 `periodNo`、`billNo` 和客户端幂等 `requestId` 发往商城 `/mall/app/installment/{orderNo}/repayments`，商城透传至信贷 `RemoteCreditService.startInstallmentPayment`。
- 信贷 `InstallmentPaymentServiceImpl.createRepaymentApply` 目前按 `repay_schedule` 未还期次合计计算 `outstanding`，当申请金额大于等于 `outstanding` 时把 `repayType` 记为 `EARLY_SETTLEMENT`，未指定期次时 `RepaymentPostingService.verify` 已能一次性冲销全部未还期次并把借据置为 `SETTLED`。
- 当前缺少显式“提前还款”入口与意图字段，客户必须手动输入全部未还金额；若页面数据陈旧或同时选择期次，后端只能依赖金额推断，语义不够明确。

## Goals / Non-Goals

**Goals:**

- 在 H5 借据与还款页提供明确的“提前还款”按钮，一次点击完成全部剩余欠款结清。
- 提前结清请求显式携带 `earlySettlement=true`，由信贷侧按当前全部未还计划合计计算权威金额并标记 `EARLY_SETTLEMENT`。
- 对过期金额、指定期次、复用既有申请、已结清或无可还计划等冲突明确拒绝，避免创建错误支付。
- 复用现有支付、核销、额度恢复、借据结清和通知链路，保持正常按期还款与部分还款行为不变。

**Non-Goals:**

- 不改变贷款利率、还款计划生成、费用/罚息计算或提前结清费用规则。
- 不新增支付渠道、外部支付页或新的还款接口路径。
- 不改变普通按期还款/部分还款的期次选择与金额校验语义。
- 不增加数据库表、字段或历史数据迁移。

## Decisions

### 1. 使用显式 `earlySettlement` 意图而非仅靠金额推断

在 `AppInstallmentPaymentBo`、`RemoteInstallmentPaymentBo`、前端 `StartRepaymentCommand` 和 `RepaymentInput` 增加可选布尔字段 `earlySettlement`，商城 `AppInstallmentJourneyServiceImpl.startRepayment` 原样透传到信贷。

- 前端“提前还款”按钮仅发送 `earlySettlement: true`、全部未还合计和渠道，不发送 `periodNo`。
- 后端仅在 `Boolean.TRUE.equals(earlySettlement)` 时走提前结清分支；旧客户端不传该字段时维持原有按期/部分还款逻辑，兼容现有接口。
- 客户端请求幂等签名纳入提前结清标识，避免同一金额的普通还款与提前结清复用同一个 `requestId`。

### 2. 信贷侧权威计算金额并拒绝漂移

在 `InstallmentPaymentServiceImpl.createRepaymentApply` 中抽取提前结清处理：

- 提前结清时要求 `billNo` 存在，拒绝 `periodNo != null`，并拒绝在 `repayment` 中同时传入 `repayApplyId` 复用既有申请。
- 校验借据存在、归属当前客户和商城订单且未结清；查询状态为 `NOT_DUE`、`DUE`、`PARTIAL`、`OVERDUE` 的未还计划并计算 `outstanding`。
- `outstanding <= 0` 时以“借据无待还计划,不能提前结清”拒绝。
- 若请求携带 `amount` 且与 `outstanding` 不相等，以“还款金额与当前全部未还金额不一致,请刷新后重试”拒绝；未携带金额时直接使用 `outstanding`。
- 创建 `RepayApply` 时固定 `repayType=EARLY_SETTLEMENT`、`repayAmount=outstanding`（保留两位小数）、`periodNo=null`，随后沿用现有 `PaymentCreateBo` 创建统一支付交易。
- 核销继续复用 `RepaymentPostingService.verify` 在 `periodNo == null` 时冲销全部未还期次并结清借据的既有行为；上一变更已保证核销读取最新扣款事实和完整金额校验，无需新增核销分支。

### 3. H5 按钮门禁与确认交互

- 在 `presentation.ts` 增加 `payableOutstanding(schedules)`：复用 `isPeriodPayable` 汇总可还期次 `remainAmount` 并按分四舍五入。
- `PaymentPanel.vue` 在还款操作区“发起还款支付”旁增加“提前还款”按钮；按钮位置位于 `canStartRepayment` 的还款表单内，不可用时禁用。
- 可用条件：`canStartRepayment` 为真、`journey.orderStatus === 'REPAYING'`、还款计划借据状态不为 `SETTLED/EARLY_SETTLED/TERMINATED`、可还合计大于 0、不存在处理中的还款支付，也不存在渠道成功但本地入账仍为 `PENDING/PROCESSING/FAILED` 的还款支付，且当前没有正在发起的支付动作。
- 点击后使用 `ElMessageBox.confirm` 弹窗，文案包含全部未还合计与当前选择的渠道；确认后调用 `store.startRepayment({ amount, channel, billNo, earlySettlement: true })`。取消或关闭弹窗不发起请求。
- `store.startRepayment` 校验提前结清不得携带 `periodNo`，在签名和命令中纳入 `earlySettlement`；受理后沿用既有逻辑刷新旅程、加载还款计划并同步支付轮询。支付结果仍以服务端最终确认和核销状态为准。

## Risks / Trade-offs

- [客户确认后借据金额发生变化] → 前端提交确认时的合计作为请求金额，后端发现与服务端最新全部未还合计不一致时直接拒绝，提示刷新后重试，不会按旧金额少扣或多扣。
- [渠道成功但本地入账处理中重复发起] → 前端对未终态或待入账还款支付禁用提前还款按钮；后端仍按既有支付幂等与渠道查单规则处理。
- [已存在普通还款支付未完成] → 提前还款按钮禁用，客户可继续完成或查单恢复原支付，不影响原有支付流程。
- [旧客户端兼容] → `earlySettlement` 为可选字段，缺省维持原有按金额推断的还款行为；不影响现有接口路径与支付渠道。

## Migration Plan

- 无数据库结构和历史数据迁移。
- 前后端可独立发布：后端先发布时旧前端仍按原请求工作；前端发布后通过可选 `earlySettlement` 字段启用新入口。
- 回滚：回退本次前后端代码即可，无需数据修复。
