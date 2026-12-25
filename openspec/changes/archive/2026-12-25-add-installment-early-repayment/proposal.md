# Proposal

## Why

客户在 H5 借据与还款页只能手工选择期次或输入金额发起还款，没有明确的“提前还款”入口；客户想一次性结清全部剩余欠款时难以发现和正确填写金额。同时后端目前仅根据金额是否等于全部未还总额推断提前结清，缺少显式意图，页面数据过期或同时传入期次时语义不够清晰。

## What Changes

- 在客户 H5 借据与还款页的还款操作区新增“提前还款”按钮，仅在订单仍处于还款中、服务端允许 `START_REPAYMENT`、借据未结清、存在可还期次且没有处理中或待入账的还款支付时可用。
- 点击按钮弹出确认框，展示当前全部未还合计与所选还款渠道；确认后仍通过现有还款发起接口提交，并显式携带 `earlySettlement=true`，不指定期次，使用现有幂等请求号规则和支付查询轮询。
- 在客户还款支付请求中增加可选 `earlySettlement` 字段，由商城透传到信贷；信贷侧以当前全部未还计划合计作为权威还款金额，标记 `repayType=EARLY_SETTLEMENT` 且不绑定期次。
- 提前结清请求拒绝同时指定期次或复用既有还款申请；若客户端携带金额，必须等于服务端当前全部未还合计，否则拒绝并要求刷新，避免页面过期导致错误金额。
- 复用既有核销、额度恢复、借据结清和通知链路，不新增接口路径、数据库结构或支付渠道行为。
- 补充前后端单元测试、H5 静态页面契约测试与三种语言文案。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `credit/repayment`: 增加显式提前结清请求的金额权威计算、期次互斥、金额漂移拒绝与结清语义。
- `mall/installment-journey`: 增加客户 H5 一次性提前结清按钮、确认展示、状态门禁与请求透传要求。

## Impact

- 信贷后端：`InstallmentPaymentServiceImpl`、`RemoteInstallmentPaymentBo` 及测试。
- 商城后端：`AppInstallmentPaymentBo`、`AppInstallmentJourneyServiceImpl`、`RemoteInstallmentPaymentBo` 透传及测试。
- 客户 H5：`PaymentPanel.vue`、`types.ts`、`store/installment.ts`、`presentation.ts`、`i18n.ts` 及支付相关测试。
- 无数据库变更、无新增接口路径、无支付渠道或核销规则变更。
