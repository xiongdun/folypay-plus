# Tasks

## 1. 后端流程订单识别

- [x] 1.1 在 `AppInstallmentListItemVo` 增加 `processNo` 与 `downPaymentStatus`，在 `AppInstallmentJourneyServiceImpl.queryMyPage` 中按 `purchaseProcessId` 批量查询流程编号并填充；通过单元测试验证普通订单与流程订单字段
- [x] 1.2 在 `AppInstallmentJourneyVo` 增加 `processNo`，`getJourney` 对关联流程的订单跳过旧信贷旅程查询并返回 `PURCHASE_FLOW` 标记与基础投影；通过单元测试验证不调用旧信贷接口且保留归属校验

## 2. 前端列表分流与旧入口兜底

- [x] 2.1 在 `installment/types.ts` 补充字段类型，在 `installment/routing.ts` 增加 `installmentEntryTarget` 分流函数；通过单元测试覆盖旧订单、流程订单授信阶段、首付完成和终态场景
- [x] 2.2 `installment/views/list.vue` 点击订单改用分流函数跳转；通过源码断言与端到端用例验证流程订单进入版本化授信页
- [x] 2.3 `installment/views/journey.vue` 加载、刷新与同步路由时识别流程订单并跳转对应入口，避免旧旅程展示不可恢复面板；通过 SFC 编译测试与单元/端到端验证

## 3. 不可恢复提示修正

- [x] 3.1 在 `installment/i18n.ts` 增加中/英/西通用重试提示，`JourneyStatePanel.vue` 的 `UNKNOWN` 描述改用新键；通过三语文案断言验证

## 4. 集成验证

- [x] 4.1 运行商城前端 Vitest、SFC 编译检查、lint 与 Playwright 相关用例，运行后端 `folypay-mall` 相关单测，确认全部通过
