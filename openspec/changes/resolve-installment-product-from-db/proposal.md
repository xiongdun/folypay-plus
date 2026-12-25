# Proposal

## Why

分期授信产品属于信贷域业务主数据，存放在 `credit_product` 表，不应通过 Nacos 环境变量或 `mall.installment.product-id` 配置传入商城。此前缺少该配置会直接阻断分期下单，也无法保证所选产品确实属于消费分期、已上架且适用于当前金额、期限和币种。

## What Changes

- 移除 Nacos 与 mall 中的 `MALL_INSTALLMENT_PRODUCT_ID` / `mall.installment.product-id` 配置及相关校验，mall 发起分期授信时不再填写产品 ID。
- `folypay-credit` 新增分期产品数据库解析：从 `credit_product` 按 `product_type=INSTALLMENT`、`biz_status=ON_SHELF`、币种、有效期及金额/期限区间筛选，多个候选时按最近上架优先（`update_time` 倒序、`product_id` 倒序）自动选择。
- 版本化授信草稿创建时将解析出的产品固化到 `credit_apply`；后续保存草稿、正式提交沿用申请已固化的产品，不允许客户端更换，重复草稿请求仍按原申请产品校验幂等。
- 旧版分期进件在产品 ID 缺失时同样由 credit 从数据库解析；正式资料补全保留原申请产品，不被报文覆盖。
- 同步更新配置文档、Nacos 模板与 OpenSpec 记录。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `mall/installment`: 移除商城产品 ID 配置要求，明确分期授信产品由信贷域从数据库解析。
- `credit/product`: 增加消费分期产品自动选择、最近上架优先与申请内产品固化的要求。

## Impact

- 后端：`folypay-credit` 新增 `InstallmentProductResolver`，调整 `VersionedCreditGrantServiceImpl`、`CreditIntakeServiceImpl`；`folypay-mall` 调整 `MallCreditService`、`PurchaseOutboxDispatcher`、`PurchaseCreditJourneyService`、`PurchaseOrderService`、`AppInstallmentSubmissionServiceImpl`、`MallInstallmentProperties`。
- 配置：移除 `script/config/nacos/folypay-mall.yml` 的 `product-id` 项，部署环境不再需要 `MALL_INSTALLMENT_PRODUCT_ID`。
- 数据库：无表结构变更，需在 `credit_product` 中维护上架且适用金额/期限的消费分期产品。
