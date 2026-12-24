# Design

## 产品归属与解析位置

`credit_product` 位于 `polypay_plus_credit`，credit 是产品主数据的所有者；mall 与 credit 分库部署，因此由 credit 在受理分期授信时读取自身数据库，而不是 mall 跨库或通过 Nacos 注入产品 ID。

新增 `InstallmentProductResolver`（`com.folypay.credit.core`）：

- 过滤条件：`product_type = INSTALLMENT`、`biz_status = ON_SHELF`、币种一致（空值默认 MXN）、`effective_date` 为空或已生效、`expire_date` 为空或未过期、金额落在 `min_amount/max_amount`（空值不限制）、期数落在 `min_term/max_term`（空值不限制）。
- 排序规则：`update_time DESC, product_id DESC`。`CreditProductServiceImpl` 上架时会把 `update_time` 更新为上架时间，因此即“最近上架优先”，同一时间按产品 ID 倒序保证确定性。
- 没有符合条件的上架产品时抛出明确业务异常「未找到可用的消费分期授信产品」，由 Outbox 保留原命令重试/人工刷新恢复。

## 版本化授信流程

- `VersionedCreditGrantServiceImpl.createDraft`：
  - 先做请求要素与金额/期限校验（不再要求请求方携带 productId）。
  - 命中重复 `requestId` 时，从原申请回填 `productId` 后计算报文哈希并返回原结果，保证后续新上架产品不会破坏既有请求幂等。
  - 新草稿调用解析器取得产品并写入 `applyInfo.productId`，序列化为版本报文哈希并固化到 `credit_apply`。
- `saveDraft` / `submitVersion`：加载申请后用 `credit_apply.product_id` 回填报文，再校验商业条款与报文哈希；客户端传入的产品 ID 不生效，后续版本不能更换产品。
- 风险与方案阶段继续使用申请固化的产品，并由 `RiskSuggestionValidator` 复核上架、有效期、额度、期限、利率等约束。

## 旧版进件流程

- `CreditIntakeServiceImpl.applyCredit`：当请求 `productId` 缺失或非正数时，通过 `InstallmentProductResolver` 解析并写入报文快照，再构建 `credit_apply`。
- `submitInstallmentIntake`：`buildApply` 后恢复使用原申请的 `productId`，避免客户正式资料报文缺少或被伪造产品 ID 时覆盖原申请产品。

## 商城侧清理

- `MallCreditService`、`PurchaseOutboxDispatcher`、`PurchaseCreditJourneyService`、`AppInstallmentSubmissionServiceImpl` 不再写入 `ApplyInfo.productId`；会话正式提交首次报文显式清空产品 ID，已有提交流程重试沿用原报文哈希。
- 删除 `MallInstallmentProperties.productId`、`requireProductId()`、`PurchaseOrderService` 下单前产品配置校验及对应 Nacos 配置键；保留 `mall.installment.journey.enabled` 开关。
