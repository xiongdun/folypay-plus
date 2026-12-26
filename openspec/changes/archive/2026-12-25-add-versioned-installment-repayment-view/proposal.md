# Proposal

## Why

版本化分期订单放款成功后，客户在流程详情页只能看到“还款中”和“放款成功”，点击“我的分期与还款”进入列表后再点订单又被路由回原流程页，形成功能死循环；客户无法查看借据信息、还款计划，也无法继续发起还款。与此同时，版本化订单的还款计划查询和发起还款接口未完成商城用户到信贷客户的归属解析，即使有页面也会失败。

## What Changes

- 版本化流程订单放款成功后，在“我的分期”列表和流程详情页提供明确入口进入借据与还款页，展示借据摘要、逐期还款计划、还款记录，并复用已有还款表单支持客户发起还款。
- 明确“我的分期”列表到各目标页的无循环路由：授信阶段进入版本化授信页，放款中进入流程详情页，还款中/已完成进入借据与还款页，旧订单保持原旅程；任何目标页不得自动跳回列表或原页面形成闭环。
- 补齐版本化订单在客户还款链路中的归属解析：还款计划查询、发起还款统一把商城用户身份映射为信贷内部客户 ID，并按现有支付查询/恢复规则校验归属。
- 扩展客户还款计划响应，投影真实借据摘要（借据号、本金、期数、年利率、还款方式、放款时间、总利息、总税费、总应还、借据状态），不暴露内部审批和风险字段。
- 补充路由防循环、版本化订单借据/还款计划和还款发起的后端与前端回归测试。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `mall/installment-journey`: 增加版本化流程订单在还款阶段的客户借据/还款视图、无循环导航契约和版本化客户还款归属校验要求。

## Impact

- 前端：`plus-ui/src/shop/purchase/views/process.vue`、`plus-ui/src/shop/installment/routing.ts`、`plus-ui/src/shop/installment/views/journey.vue`、`plus-ui/src/shop/installment/components/ProgressPanel.vue`、相关类型、文案和测试。
- 商城后端：`AppInstallmentJourneyServiceImpl`、`AppRepayPlanVo`、版本化流程订单旅程投影与还款接口测试。
- 信贷后端：`InstallmentJourneyServiceImpl`、`InstallmentPaymentServiceImpl`、`RemoteRepayPlanVo` 及归属解析/借据摘要测试。
- 复用现有 `/mall/app/installment/{orderNo}/repayment-plan`、`/repayments`、`/payments` 接口和 `PaymentPanel` 还款/查单恢复能力，不新增重复还款通道。
