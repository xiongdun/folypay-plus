# Tasks

## 1. 商城购买入口与旧直接订单边界

- [x] 1.1 将 `plus-ui/src/shop/views/goods.vue` 的“立即购买”改为复用销售流程入口 `startPurchase('BUY_IN_STORE')`，保留登录回跳与目标门店引导，流程未开启或创建失败时给出提示且不回退调用旧 `createOrder`；在 `plus-ui/src/shop/router.ts` 将旧 `/shop/checkout/:goodsId` 重定向到对应商品详情（保留旧 `checkout.vue` 供历史回归）；在 `plus-ui/src/shop/__tests__/` 增加断言覆盖按钮行为、旧路由重定向与不调用旧直接下单接口，运行 `pnpm vitest run src/shop/__tests__/store-selection.spec.ts src/shop/__tests__/purchase-routing.spec.ts` 通过
- [x] 1.2 更新 `docs/mall-online-offline-purchase.md` 说明“立即购买/到店购买”统一进入销售流程、旧直接订单与后台完成保留兼容；核对文档描述与 `specs/mall/storefront/spec.md`、`specs/mall/order/spec.md` 一致

## 2. 流程订单客户取货码与待办展示

- [x] 2.1 在 `folypay-mall` 增加客户流程订单响应 `PurchaseOrderCustomerVo`（含 `pickupCode`，仅由 `AppPurchaseQueryService.orders` 填充）；员工创建订单 `PurchaseOrderService` 继续返回不含取货码的 `PurchaseOrderVo`，工作台订单摘要也不返回取货码；补充测试验证归属客户可读取 `pickupCode`、其他客户被拒绝、员工创建与工作台响应不暴露取货码，运行 `mvn -pl folypay-modules/folypay-mall -am test -Dtest='com.folypay.mall.purchase.**.*Test,com.folypay.mall.store.StoreOrderServiceTest' -Dsurefire.failIfNoSpecifiedTests=false` 通过
- [x] 2.2 更新 `plus-ui/src/shop/purchase/types.ts`、`plus-ui/src/shop/purchase/views/process.vue` 展示流程订单取货码和基于服务端订单/收款/交付事实的下一步提示（新增可单测的纯函数），补齐 zh/en/es i18n；增加 Vitest 覆盖取货码展示、待确认收款/已收款待交付/待确认收货/已完成提示及 SFC 编译，运行 `pnpm vitest run src/shop/__tests__` 通过
- [x] 2.3 更新 `docs/mall-online-offline-purchase.md` 中“手机正常路径/客户帮助”说明客户流程页取货码展示、客户确认与员工不读取取货码约束；核对文档与 `specs/mall/purchase-process/spec.md` 场景一致

## 3. 门店工作台订单摘要与真实进度

- [x] 3.1 扩展 `StoreWorkbenchModels.OrderSummary` 与 `StoreOrderService.listOrders/getOrder`，批量补充 `purchaseProcessId`、`processNo`、`payType`、商品快照三语名称及数量（旧直接订单 `processNo` 为空）；更新 `StoreOrderServiceTest` 覆盖流程订单/旧现金订单/商品名称填充与不返回取货码，运行 `mvn -pl folypay-modules/folypay-mall -am test -Dtest=com.folypay.mall.store.StoreOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false` 通过
- [x] 3.2 重写 `StoreOrderService.timeline` 按订单来源与真实事实输出：流程全款订单（到店→建单→收款待确认/成功→交付待确认/确认→完成）、流程分期订单已到达状态、旧直接订单待付款/已完成/已取消；响应增加 `currentStep` 且只返回已发生或当前待确认节点；扩展 `StoreOrderServiceTest` 及相关 H2 测试覆盖全款各阶段、旧现金订单、旧分期、乱序刷新与跨店拒绝，运行 `mvn -pl folypay-modules/folypay-mall -am test -Dtest='com.folypay.mall.store.StoreOrderServiceTest,com.folypay.mall.purchase.service.PurchaseOrderAndCollectionH2Test' -Dsurefire.failIfNoSpecifiedTests=false` 通过
- [x] 3.3 更新前端 `StoreOrderSummary`、`StoreTimelineResponse`、`StoreProgressStep` 类型与 `store/utils/progress.ts`，支持 `currentStep` 和 `PENDING_PAYMENT/COLLECTION_PENDING/PAID/DELIVERY_PENDING/DELIVERY_CONFIRMED/EXCEPTION`，过滤未到达节点；补齐 store zh/en/es 阶段文案；更新 `progress-delivery.spec.ts` 覆盖流程全款阶段与旧 `UNPAID` 映射并运行 `pnpm vitest run src/store/__tests__/progress-delivery.spec.ts` 通过
- [x] 3.4 调整 `store/stores/workbench.ts` 的 `loadOrder`：仅旧分期订单加载证据、上传凭证、旧交付预检与旧交付，流程订单只加载订单摘要和时间线；同步更新 `StoreOrder` 类型与测试工具；扩展 `workbench.spec.ts` 断言流程订单不调用旧接口、旧分期仍按原流程加载，运行 `pnpm vitest run src/store/__tests__/workbench.spec.ts` 通过
- [x] 3.5 改造 `store/views/order-detail.vue` 与 `store/views/orders.vue`：流程订单展示商品快照名称、付款方式、流程号、真实进度和“继续办理”跳转，隐藏旧上传/证据/旧交付面板；旧现金订单显示旧订单与后台完成提示且无流程操作；旧分期保留旧面板；订单列表状态筛选补充 `UNPAID` 并展示商品名称；补充组件编译/静态测试，运行 `pnpm vitest run src/store/__tests__ src/shop/__tests__` 通过

## 4. 到店成交跨会话恢复与引导

- [x] 4.1 改造 `store/views/purchase.vue`：从 `route.query.processNo` 初始化并优先于 `sessionStorage`，按服务端 `getFlowStatus` 恢复已核验状态与当前有效订单号；切换流程号时清理旧核验状态、订单号和请求号并同步地址参数，保留 `fix-store-workbench-stale-order-context` 的清理语义；增加单元/源码测试与 Playwright 场景验证刷新、换设备入口和旧缓存清理，运行 `pnpm vitest run src/store/__tests__` 与对应 Playwright 用例通过
- [x] 4.2 增加/更新 Playwright E2E：商城商品页“立即购买”经登录/门店进入 `/shop/purchase/:processNo` 且不调用旧直接下单；客户流程页显示取货码；门店工作台流程订单详情显示正确进度和“继续办理”并跳转 `/store/purchase?processNo=...`，旧现金订单显示降级提示；运行 `pnpm exec playwright test e2e/store-selection.spec.ts e2e/purchase-workflow.spec.ts` 及新增用例通过
- [x] 4.3 更新 `docs/mall-online-offline-purchase.md` 的门店作业/工作台说明，记录流程订单详情、旧订单降级和跨会话恢复行为；核对文档与 `specs/mall/store-workbench/spec.md` 场景一致

## 5. 集成验证

- [x] 5.1 执行受影响的商城后端测试（`mvn -pl folypay-modules/folypay-mall -am test -Dtest='com.folypay.mall.store.**.*Test,com.folypay.mall.purchase.**.*Test,com.folypay.mall.service.impl.AppOrderServiceImplTest,com.folypay.mall.service.impl.MallOrderServiceImplTest' -Dsurefire.failIfNoSpecifiedTests=false`），确认新增及既有相关测试通过并记录已有无关失败（已记录：仅既有 `PurchaseProcessH2IntegrationTest.concurrentCreateForSameRequestLeavesOnlyOneProcess` 并发去重断言失败，其余 75/76 通过）
- [x] 5.2 执行前端校验：`pnpm exec vue-tsc --noEmit`、`pnpm lint`、`pnpm vitest run src`、`pnpm build:dev` 全部通过，并执行相关 Playwright 回归确认商城、门店和后台首页不受影响（均通过；完整 Playwright 28/28 通过）

## Workflow follow-up

- 归档前确认 `mall/store-workbench` 能力与 `migrate-store-workbench-foal` 的既有需求合并方式。
- 与未归档的 `fix-mall-store-selection`、`fix-store-workbench-stale-order-context` 合并时复核入口和缓存清理逻辑不互相回退。
