# Design

## Context

见 `proposal.md - Why`。当前实现的关键约束：

- 商品页 `goods.vue` 的“立即购买”跳转 `/shop/checkout/:goodsId`，提交调用 `POST /mall/app/order`；`AppOrderServiceImpl` 默认创建 `CASH_ON_PICKUP`、状态 `UNPAID`、无 `purchaseProcessId` 的 `MO...` 订单，只提供客户查看/取消和后台 `POST /mall/order/complete/{orderId}` 完成。
- 销售流程由 `POST /mall/app/purchase-process` 创建，员工从 `/store/purchase` 核验到店码并发起 `MP...` 订单；全款订单初始也是 `UNPAID`，通过 `mall_collection_order`、`mall_order_delivery` 两类独立事实推进，客户本人确认后才成交。
- `StoreOrderService` 的订单摘要只返回脱敏 VIN 和状态，`/store/workbench/orders/{orderNo}/timeline` 固定按旧分期阶段（待授信/已授信/放款处理中/还款中）构造且前端渲染了未到达节点；`StoreWorkbenchModels.OrderSummary` 不返回 `processNo`、`payType` 或商品名称。
- 旧工作台订单详情固定加载证据、上传凭证和旧交付面板，相关服务只接受旧分期/车辆交付；流程订单应使用 `PurchaseFulfillmentService` 的领取码、领取人、商品标识和客户确认。
- `PurchaseOrderVo` 同时用于员工创建订单响应和客户流程订单查询，当前不含 `pickupCode`；`PurchaseFulfillmentService.assertEvidence` 要求员工输入的领取码与订单 `pickupCode` 一致。
- 相关未归档变更 `fix-mall-store-selection`、`fix-store-workbench-stale-order-context`、`migrate-store-workbench-foal` 也修改了商城入口/工作台，需要保持其已修复行为。

## Goals / Non-Goals

**Goals:**

- 新商城购买入口只产生关联销售流程的订单；立即购买与到店购买共享登录、选店、建单和流程详情逻辑。
- 流程订单客户 H5 能看到取货码并按服务端事实看到下一步；门店工作台订单详情能识别流程订单/旧订单、显示正确商品与真实进度、跳转到到店成交继续办理。
- 进度与操作继续由现有服务端门禁决定，不改变收款、交付、授信、放款和客户确认语义。

**Non-Goals:**

- 不把存量 `MO...` 直接订单迁移或改造成销售流程订单。
- 不开放客户 H5 在流程中自主发起订单，不替换 Mock 支付通道，不新增数据库表或接口路径。
- 不改变旧分期旅程、FOAL 渠道、信贷授信/放款接口和后台旧订单管理能力。
- 不在门店工作台订单列表/详情返回客户取货码，不降低“客户本人确认收款/交付”的要求。

## Decisions

### 1. 立即购买复用销售流程入口，旧直链不再创建直接订单
- `goods.vue` 的 `handleBuy` 改为与“到店购买”调用同一 `startPurchase('BUY_IN_STORE')`：未登录跳转商城登录并携带回跳地址，未选目标门店跳转门店页后返回继续，已登录且有目标门店调用 `createPurchaseProcess` 并进入 `ShopPurchaseProcess`。`startPurchase` 捕获业务异常提示，不静默回退到 `POST /mall/app/order`。
- 商城路由中的 `/shop/checkout/:goodsId` 改为重定向到对应商品详情（或隐藏旧入口），避免旧书签继续产生无流程订单；`checkout.vue`、`/mall/app/order` 与后台 `/mall/order/complete` 保留用于旧客户端/旧订单回归。
- 不新增新的入口枚举，复用 `BUY_IN_STORE`；`intendedPayType` 保持可选，由员工在到店成交页确认全款或分期。
- 备选：把旧现金订单转到工作台完成——需要新增旧订单收款/交付事实并与现有流程门禁冲突，不采用。

### 2. 取货码使用客户专用响应，不向员工响应泄露
- 新增 `PurchaseOrderCustomerVo`（继承/复用 `PurchaseOrderVo` 字段），仅增加 `pickupCode`；`AppPurchaseQueryService.orders` 返回该类型供客户本人流程页读取。`PurchaseOrderService.create` 继续返回不含取货码的 `PurchaseOrderVo`，`StoreWorkbenchModels` 也不增加取货码字段。
- `plus-ui/src/shop/purchase/types.ts` 的 `PurchaseOrder` 增加可选 `pickupCode`；`process.vue` 在订单卡片展示取货码，并增加三语文案。客户从本人流程页向员工出示取货码，员工在到店成交页手工输入核验。
- 客户下一步提示由已获取的服务端订单、收款、交付事实计算（新增纯函数便于 Vitest 覆盖）：待确认收款、已收款待交付、待确认交付、已完成等；不新增“提前完成”本地状态。

### 3. 工作台订单摘要补齐来源信息，列表批量查询避免 N+1
- `StoreWorkbenchModels.OrderSummary` 增加：`purchaseProcessId`、`processNo`、`payType`、商品快照三语名称（`goodsNameZh/goodsNameEs/goodsNameEn`）及 `goodsQuantity`。`StoreOrderService.listOrders/getOrder` 按 `purchaseProcessId` 批量查 `mall_purchase_process`、按订单批量查 `mall_order_item` 填充；旧直接订单 `processNo` 为空，`payType` 取订单原值。
- 前端订单详情根据 `purchaseProcessId` 判断流程订单；根据 `payType` 区分旧现金订单与旧分期订单，商品展示优先使用语言对应的下单快照名称，不再用脱敏 VIN 代替商品名。

### 4. 服务端时间线按订单来源重建，只输出已发生/当前待办节点
- `StoreOrderService.timeline` 保留 `StoreTimelineResponse` 兼容字段并新增 `currentStep`；所有入口在返回前过滤 `reached=false` 的未来节点（`entries` 仅包含已发生和当前真实待确认步骤），前端同时防御性过滤。
- 流程全款订单：按 `mall_purchase_process.visitId` → 订单创建 → 最新收款尝试（`WAIT_CONFIRM` 或 `SUCCESS`）→ 最新交付记录（`WAIT_CUSTOMER_CONFIRM`/`CONFIRMED`）→ 订单 `COMPLETED`/流程 `WON` 生成节点与 `currentStep`；存在取消/拒绝/异常时按实际终态输出。
- 流程分期订单：按现有订单状态（`PENDING_CREDIT`、`CREDIT_APPROVED`、`DISBURSING`、`REPAYING`、`COMPLETED`、`CREDIT_REJECTED`、`LOAN_REJECTED`）只追加已到达节点，不出现虚构成交/放款阶段。
- 旧直接订单：`UNPAID` 输出待付款（`currentStep=PENDING_PAYMENT`），`COMPLETED` 输出待付款和已完成，`CANCELLED` 输出待付款和已取消；旧分期继续沿用旧状态映射但同样只输出已到达节点。
- 扩展前端 `StoreProgressStep` 和 `storeWorkbench.step.*` 文案：`PENDING_PAYMENT`、`COLLECTION_PENDING`、`PAID`、`DELIVERY_PENDING`、`DELIVERY_CONFIRMED`、`EXCEPTION`。时间线条目优先展示服务端 `label`，避免为自定义流程节点维护重复状态文案。

### 5. 工作台详情按订单来源分支，到店成交页按流程号跨会话恢复
- `workbench.loadOrder`：始终加载订单摘要和时间线；仅当旧分期订单（`purchaseProcessId == null && payType === 'INSTALLMENT'`）时加载证据、上传凭证和旧交付预检；流程订单跳过旧车辆接口，避免无意义阻塞和误报。
- `order-detail.vue`：流程订单显示流程号、商品、付款方式、真实进度与“继续办理”按钮，点击跳转 `/store/purchase?processNo=...`；隐藏 `UploadTicketPanel`、`EvidenceSummary`、`DeliveryPanel`。旧现金订单显示待付款与“请到后台商城订单管理完成”的提示；旧分期订单保留原有旧交付面板。
- `purchase.vue`：读取 `route.query.processNo` 作为初始流程号并优先于 `sessionStorage`；调用现有 `getFlowStatus` 从服务端恢复已核验状态和当前有效订单号；流程号变化或进入不同查询参数时清理旧核验状态、订单号和请求号，保持 `fix-store-workbench-stale-order-context` 的清理规则。核验/建单后同步更新地址查询参数，便于刷新与分享。

### 6. 兼容与开关
- 不新增数据库脚本；旧订单数据原样保留。`StoreOrderService.listOrders` 的 `pickupOnly` 过滤继续只包含旧分期待交付条件，不把现金/流程订单混入提车列表。
- `mall.purchase.enabled=false` 时，立即购买与新流程入口返回“暂未开放”提示，不回退创建旧直接订单；部署需保持模板默认开启状态。
- 现有 `PurchaseFulfillmentService`、`PurchaseCollectionService`、`PurchaseProcessLifecycleService` 不改业务状态机和门禁。

## Risks / Trade-offs

- [共享 VO 导致取货码泄露给员工] → 客户专用 VO + 服务端测试断言员工创建响应与工作台摘要无取货码字段/值。
- [列表批量填充商品/流程信息产生 N+1] → 按流程 ID、订单 ID 批量查询组装 Map，并补充列表路径测试。
- [旧订单详情行为回归] → 按 `purchaseProcessId/payType` 精确分支，旧分期仍走原接口；保留旧直接订单后台完成入口。
- [未归档变更冲突] → `fix-mall-store-selection` 修改 storefront 入口、`fix-store-workbench-stale-order-context` 修改到店成交上下文的逻辑需合并保留；新增测试覆盖旧缓存清理与新查询参数恢复。
- [前端只依赖 `sessionStorage` 恢复流程导致换设备不可继续] → 工作台订单摘要返回 `processNo`，到店成交页以路由参数 + 服务端状态为准。
- [客户未确认就显示完成] → 所有显示由服务端订单/收款/交付事实计算，确认按钮继续调用现有客户确认接口，失败按服务端结果刷新。

## Migration Plan

- 不需要数据库迁移。先发布后端查询响应扩展（字段向后兼容），再发布前端入口与详情页。
- 历史直接订单保持原接口和后台完成流程；上线后商品页不再产生新的 `MO...` 现金订单，流程订单从“到店成交”或统一后的“立即购买”产生。
- 回滚时回退前端入口与后端只读投影即可恢复旧页面；已创建的流程订单仍可通过 `mall.purchase.enabled` 保持查询与既有恢复能力。
