# Design

## Context

见 `proposal.md - Why`。现状关键约束：

- 客户订单详情 `plus-ui/src/shop/views/order-detail.vue` 只展示取货码、商品、金额、发票、交付确认（存在 `WAIT_CUSTOMER_CONFIRM` 交付记录时）和中止于「取消订单」的待付款操作；仅分期订单有「查看分期申请」入口。
- 全款流程节点的既有事实分布在 `mall_order.status`、`mall_collection_order`（`WAIT_CONFIRM`/`SUCCESS`/线上处理中状态）和 `mall_order_delivery`（`WAIT_CUSTOMER_CONFIRM`/`CONFIRMED`）；门店侧 `StoreOrderService.flowFullTimeline` 已按这些事实投影全款节点，但客户侧没有对应展示投影。
- 收款服务目前按流程订单收紧：
  - `PurchaseOnlineCollectionService.requireOwnedFull` 要求 `purchaseProcessId != null`，代客全款订单无法发起线上支付。
  - `PurchaseCollectionService.requireFlowOrderForStaff` 要求 `purchaseProcessId != null`，门店无法为代客全款订单登记线下收款。
  - 客户侧 `decideCollection` / `listMine` 已按订单归属校验，可直接复用；`MallOrderServiceImpl.cancelByCustomer` 未检查收款事实。
- 代客全款订单的提车核销路径 `StorePickupService` → `StoreDeliveryService` 直接完成订单；`StoreEvidenceService.precheck`/`assertDeliverable` 对 `fullAssisted` 订单不校验收款，`StoreOrderService.assistedTimeline` 仍输出授信八节点语义。
- 代客认领结果 `StoreAssistedClaimService.result` 返回 `/shop/orders/{orderNo}`，而订单详情接口 `GET /mall/app/order/{orderId}` 接收数字 `orderId`，认领后直接跳转需要修正。
- 线上渠道仅有 `MallCollectionGateway` + `MALL_MOCK`（`mall.purchase.mock-online-enabled` 开关），没有真实渠道适配器。

## Goals / Non-Goals

**Goals:**

- 客户在全款订单详情看到由服务端投影的精简流程节点（四阶段），并按真实收款事实操作线下确认或线上支付。
- 门店可为代客全款订单登记线下收款、查看线上/线下收款结果，并仅在最终收款成功后才允许提车核销。
- 复用现有收款、退款、幂等和门禁能力；不改分期订单流程。

**Non-Goals:**

- 不接入新的真实支付渠道或支付 SDK；线上支付继续使用现有渠道适配接口与 Mock 开关。
- 不重做门店工作台整体结构或旧后台订单管理。
- 不修改退款、冲正、授信、用信、履约证据模型；不改变分期阶段定义。

## Decisions

### D1 全款展示阶段由服务端投影，前端复用阶段条组件

- 客户订单详情响应增加可空字段 `fullPayStage`（仅 `payType = FULL` 计算），取值 `PENDING_PAYMENT`（待付款）、`PAYMENT_CONFIRM`（付款确认）、`DELIVERY`（提车/交付）、`COMPLETED`（完成）。
- 投影只读取订单、收款、交付事实：
  - 订单 `CANCELLED` → 返回空阶段，页面展示已取消结果态；
  - `COMPLETED` 或交付已确认且存在成功收款 → `COMPLETED`；
  - 存在最终成功收款但未完成 → `DELIVERY`；
  - 存在待完成收款尝试（`WAIT_CONFIRM`、`CREATED`、`WAIT_PAY`、`PROCESSING`、`UNKNOWN`、`RECOVERING`）→ `PAYMENT_CONFIRM`；
  - 其余待付款 → `PENDING_PAYMENT`。
- 把现有 `InstallmentProgress.vue` 参数化为通用纯展示阶段条（默认仍为分期八阶段与现有文案），全款订单传入四阶段步骤和文案；不改变分期页面行为。备选“前端自行根据 status 推导”会与既有“服务端驱动进度”原则冲突，不采用。
- 订单详情加载时对所有全款订单查询收款记录（当前仅在 `UNPAID` 时查询），继续查询交付记录，用于按钮与阶段展示。

### D2 收款服务按“流程订单或有归属的全款订单”放开，不新建第二套收款逻辑

- 线上收款 `PurchaseOnlineCollectionService.requireOwnedFull` 放宽为：订单属于当前客户、`payType = FULL`、未取消，且满足 `purchaseProcessId != null` 或 `source = STORE_ASSISTED` 且 `userId = 当前客户`。
- 线下登记 `PurchaseCollectionService.requireFlowOrderForStaff` 放宽为：订单属于当前门店，且满足 `purchaseProcessId != null` 或 `source = STORE_ASSISTED`；员工权限和门店归属校验保留。
- 继续复用现有“同一订单最多一笔待完成收款尝试”与成功唯一约束，不新增收款表或状态枚举。
- 客户普通取消入口增加收款闸门：全款订单存在待完成或成功收款时拒绝普通取消，必须走退款/冲正路径。

### D3 客户订单详情支付区按收款事实呈现动作

- 新建共享收款交互逻辑（优先抽到 `plus-ui/src/shop/purchase` 下的 composable/辅助函数，供 `process.vue` 与 `order-detail.vue` 复用）：
  - 无处理中或成功收款时展示线下/线上两种支付方式选择；
  - 线下：展示到店付款指引与取货码；存在 `OFFLINE + WAIT_CONFIRM` 收款时展示金额、门店、渠道及「确认已收款 / 拒绝」按钮，调用现有 `decideCollection` 并使用稳定请求号；
  - 线上：调用现有 `createOnlineCollection` / `recoverOnlineCollection` / `mockOnlineCollectionSuccess`，处理中可刷新恢复；复用原 `process.vue` 的“已有活跃尝试不新建”与 Mock 分支逻辑；
  - 成功收款后展示已付款待提车/交付；存在 `WAIT_CUSTOMER_CONFIRM` 交付时保留现有确认交付/拒绝；
  - 收款处理中或成功时隐藏普通取消按钮（服务端 D2 同步拒绝）。
- 保持三语文案同步（`shop.order` 命名空间）。

### D4 门店侧补收款可见性与提车门禁

- 门店工作台新增按订单查询收款列表的只读能力（复用 `MallCollectionOrderMapper`，校验门店归属），在代客全款订单详情展示收款状态（未支付 / 线下待客户确认 / 线上处理中 / 已收款及来源渠道时间）；线下收款登记复用现有 `POST /store/workbench/purchase-collections/orders/{orderNo}/offline`。
- `StoreEvidenceService.precheck` 与 `assertDeliverable` 对全款订单增加硬门禁：必须存在 `mall_collection_order.status = SUCCESS` 的记录，否则返回阻塞码（如 `FULL_PAYMENT_NOT_CONFIRMED`）；提车弹层勾选不替代该事实。`StorePickupService` 继续使用 `precheck`/`assertDeliverable`，不在提车接口内自行写成功收款。
- `StoreOrderService.assistedTimeline` 对代客全款订单改为全款节点投影（已创建 / 待付款或待确认收款 / 已收款待提车 / 提车完成，含取消），不再套用授信八节点。
- 门店刷新订单详情即可看到线上支付回调/查单后的收款结果；真实渠道主动查单沿用客户侧恢复或回调更新，不新增后台代查接口。

### D5 认领跳转对齐订单详情标识

- `StoreAssistedClaimService.result` 的全款订单 `nextPath` 改用订单详情接口可识别的 `orderId`（与我的订单列表跳转参数一致），并同步更新认领相关后端/前端测试。备选让详情接口同时接受 `orderNo` 需要放宽接口入参类型并新增查询分支，改动面更大，不采用。

## Risks / Trade-offs

- [代客全款订单从直接完成改为收款后提车，既有依赖直接提车完成的流程/测试会失败] → 同步调整门店提车门禁、后端单测与 e2e；线下登记 + 客户确认或线上成功后再提车，符合 `mall/fulfillment`。
- [客户切换支付方式产生并发/重复收款] → 复用现有唯一成功约束和“同一订单最多一笔待完成尝试”；线上创建/恢复保持原请求号；前端只按服务端允许状态展示按钮。
- [全款阶段投影误显示已收款] → 阶段只由最终成功收款事实推进；未知/处理中仍停留在付款确认节点。
- [认领跳转改为 orderId 可能与既有前端/测试期待 orderNo 不一致] → 统一修改后端返回、e2e mock 与断言，详情页路由参数仍为 `orderId`。
- [真实线上支付渠道未接入] → 本次仅复用现有网关与 Mock 配置；真实渠道上线只需新增 `MallCollectionGateway` 适配器。

## Migration Plan

- 无数据库变更；新增响应字段可空，旧客户端忽略即可。
- 部署顺序：后端（收款范围放开、门禁、阶段投影、认领路径）→ 前端（客户订单详情、门店订单详情/提车弹层）。
- 回滚：前后端可独立回滚；已产生的收款记录保持有效，门禁回滚前需确认无绕过收款完成的提车操作。
