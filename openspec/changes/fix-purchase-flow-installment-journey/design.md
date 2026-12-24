# Design

## Context

商城存在两套分期授信链路：

- 旧链路：客户在商城下单（`MO` 订单），`AppOrderServiceImpl` 调用 `applyCredit` 创建传统 `CreditApply`，`customer_id` 为商城客户 ID；H5 通过 `/mall/app/installment/{orderNo}/journey` 进入旧旅程。
- 流程链路：员工从销售流程下单（`MP` 订单），`PurchaseOrderService` 投递 outbox 后由信贷 `createDraft` 创建版本化授信申请，`CreditApply.customer_id` 是信贷内部客户 ID、`mall_user_id` 是商城客户 ID；客户通过 `/mall/app/purchase-credit/{orderNo}/state` 与 `/shop/purchase/:processNo/credit/:orderNo` 推进授信。

`AppInstallmentJourneyServiceImpl.queryMyPage` 不区分两者，`list.vue` 一律跳 `ShopInstallmentEntry`；旧旅程按 `customer_id = 商城客户 ID` 查询版本化申请必然失败并降级为 `UNKNOWN`。详见 proposal.md - Why。

## Goals / Non-Goals

**Goals:**

- 「我的分期」列表与旧旅程入口能识别流程订单并分流到已有版本化授信页或流程详情页。
- 不改变普通商城分期订单的旧旅程行为。
- 不误导的不可恢复提示。

**Non-Goals:**

- 不合并旧授信通道与版本化授信通道，不改动信贷侧旧旅程查询逻辑。
- 不改变版本化授信页内部交互与销售流程页既有动作。
- 不新增数据库表或字段。

## Decisions

1. **列表项与旧旅程投影补充来源字段**
   - `AppInstallmentListItemVo` 增加 `processNo`（订单 `purchaseProcessId` 非空时查询销售流程表得到）与 `downPaymentStatus`。
   - `AppInstallmentJourneyVo` 增加 `processNo`；`getJourney` 对关联流程的订单直接返回基础投影（首付状态、流程编号等），设置 `creditAvailability = "PURCHASE_FLOW"`，跳过旧信贷旅程调用，避免无意义降级日志。
   - 备选方案是在前端通过订单号前缀 `MP` 猜来源；不可靠且违反服务端事实驱动原则，不采用。

2. **前端统一分流函数**
   - 在 `installment/routing.ts` 增加 `installmentEntryTarget(item)`：无 `processNo` → `ShopInstallmentEntry`（旧旅程）；有 `processNo` 且 `downPaymentStatus === 'SUCCESS'` 或 `orderStatus` 已进入 `COMPLETED/DISBURSING/REPAYING/LOAN_REJECTED/CANCELLED/CREDIT_REJECTED` → `ShopPurchaseProcess`；其余 → `ShopPurchaseCredit`（`processNo + orderNo`）。
   - `list.vue` 点击列表项与 `journey.vue` 加载到流程订单时共用该函数，保证列表入口和旧链接兜底行为一致。
   - `journey.vue` 在 `load/refresh/synchronizeRoute` 先检查 `store.journey?.processNo`，有则直接 `router.replace` 目标入口，不加载旧旅程支付/还款面板。

3. **不可恢复文案独立**
   - 新增 i18n 键 `shop.installment.errors.JOURNEY_RETRY_REQUIRED`（中/英/西），`JourneyStatePanel` 的 `UNKNOWN` 描述改为该键，保留 `CONTRACT_UNAVAILABLE` 给具体错误码使用。

## Risks / Trade-offs

- [版本化授信草稿异步生成前查询] → `ShopPurchaseCredit` 已有等待与刷新状态，路由不依赖草稿是否已落库。
- [`orderStatus` 在版本化流程中可能滞后] → 首付完成优先以 `downPaymentStatus === 'SUCCESS'` 判断，其次才看终态订单状态。
- [列表查询新增流程表查询] → 仅对 `purchaseProcessId` 非空的订单按 ID 批量查询流程编号，普通订单无额外查询。
