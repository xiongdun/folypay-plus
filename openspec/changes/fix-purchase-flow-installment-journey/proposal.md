# Proposal

## Why

门店员工在销售流程中为客户创建的分期订单（`MP` 开头）已出现在客户 H5 的「我的分期」列表中，但点击后统一进入旧分期旅程页。旧旅程按旧授信通道的客户 ID 查询信贷申请，无法识别流程订单使用的版本化授信申请，导致服务端降级为 `UNKNOWN`，客户看到「无法恢复申请 / 服务端尚未提供安全继续所需的金额或资源」，无法继续资料、核身、方案确认、签署或首付。

## What Changes

- 「我的分期」列表项补充关联的销售流程编号 `processNo` 和首付状态 `downPaymentStatus`。
- H5「我的分期」点击订单时按来源分流：无关联流程的订单继续进入旧分期旅程；有关联流程的订单，首付完成或已进入交付/终态后进入销售流程详情页，其余进入版本化授信申请页。
- 旧旅程接口识别流程订单：直接标记为流程订单并返回关联流程编号，不再误查旧信贷投影；旧旅程页面收到流程订单信息时自动跳转到对应的新流程入口，兼容旧链接与书签。
- 旅程不可恢复时的提示不再复用「缺少金额或资源」文案，改为可重试的通用提示。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `mall/installment-journey`: 补充流程订单在 H5「我的分期」列表和旧旅程入口的识别与分流要求，修正员工代客下单后客户继续旅程的入口行为，并明确不可恢复提示不得误导。

## Impact

- 后端：`AppInstallmentListItemVo`、`AppInstallmentJourneyVo`、`AppInstallmentJourneyServiceImpl`，无数据库变更。
- 前端：商城 H5 `installment/views/list.vue`、`installment/views/journey.vue`、`installment/routing.ts`、`installment/types.ts`、`installment/components/JourneyStatePanel.vue`、`installment/i18n.ts` 及对应单测/端到端用例。
