# Design

## 授信草稿按订单恢复

- 入口放在客户读取版本化授信状态的 `PurchaseCreditJourneyService.state`：订单存在且归属当前客户、属于关联销售流程的分期订单但 `creditApplyNo` 为空时，调用 `PurchaseOutboxDispatcher.recoverCreditDraft(orderId)` 尝试按原订单恢复一次。
- 恢复规则沿用 Outbox 稳定请求号（订单号）与抢占更新：
  - `PENDING`：仅在 `nextRetryTime` 已到时投递，避免页面轮询绕过退避；
  - `DEAD`：允许客户手动刷新触发一次重置后重投，避免此前 20 次失败后永久卡死；
  - `PROCESSING`：仅当更新时间超过 2 分钟视为僵死并重置，正常在途时不并发投递；
  - `SUCCESS`：不再投递。
- 恢复失败时吞掉本次远端异常并保留 Outbox 的 `last_error`，`state` 返回 `null` 表示「草稿生成中」，由 H5 展示等待文案与刷新按钮；订单不存在、跨客户或非分期流程订单仍按无权访问拒绝。保存草稿、提交、确认、签约等命令继续严格要求 `creditApplyNo` 非空。
- 订单创建阶段增加 `mall.installment.product-id` 正数校验，避免配置缺失时批量生成无法推进的订单。配置读取统一收口到 `MallInstallmentProperties.requireProductId()`，替换分散的私有校验方法。

## 授信业务快照与 CURP

- `credit_customer` 已演进为按申请（`apply_id`）保存的业务档案快照，稳定自然人主档在 `customer_info`（按证件号码复用）。CURP 全局唯一索引与「同一客户多次申请各自生成快照」冲突，也会因数据库默认空串把多笔未填写 CURP 的快照判为重复。
- 实体 `CreditCustomer.curp` 使用 `insertStrategy = ALWAYS`，未填写时显式写入 `NULL`，即使存量库尚未迁移也不会触发空串唯一冲突。
- 重建 SQL 中 `credit_customer` 的 `uk_credit_customer_curp` 改为普通索引 `idx_credit_customer_curp`；存量库需执行 `ALTER TABLE ... DROP INDEX uk_credit_customer_curp`（各数据库对应语法）并建立普通索引。
- 未改动 `customer_info` 的证件号码唯一约束和 `reuseOrCreate` 复用逻辑，自然人主档唯一性保持不变。

## H5 等待态

- `credit.vue` 将服务端返回的空授信状态视为等待态而非异常：不设置错误提示，展示「等待处理」标题、草稿生成提示和刷新按钮；真实请求失败仍显示加载错误。成功加载后清理旧错误提示。

## 兼容性与风险

- 旧订单的 `creditApplyNo` 为空时，首次打开或刷新授信页会自动尝试恢复；若因产品 ID 缺失或信贷侧异常仍失败，客户看到可刷新等待态，管理员修正配置后刷新即可恢复。
- 存量数据库未执行索引迁移时，新建草稿的空 CURP 写入 `NULL` 可规避空串冲突；同一客户多次申请携带相同非空 CURP 时仍需执行索引迁移。
