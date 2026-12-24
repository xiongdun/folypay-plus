# Proposal

## Why

门店员工为到店客户创建分期订单（`MP` 开头）后，授信草稿由 `mall_purchase_outbox` 在事务提交后异步投递。若首次投递失败（例如未注入 `MALL_INSTALLMENT_PRODUCT_ID`、信贷不可用）或补偿作业未运行，订单的 `creditApplyNo` 保持为空，客户打开 H5 版本化授信页时服务端直接抛出「订单不存在或授信草稿尚未建立」，页面显示加载失败且无法自行恢复；同时客户刷新也不会重新投递原命令。

另一个失败点是信贷业务档案快照 `credit_customer` 的 `curp` 全局唯一索引：员工侧草稿本就不含 CURP，实体按非空字段插入时由数据库默认成空串，第二笔申请或已有空 CURP 数据会触发唯一键冲突，导致授信草稿创建失败。

## What Changes

- 客户查询版本化授信状态时，若订单存在但尚无 `creditApplyNo`，按订单恢复未完成的 `CREDIT_DRAFT_REQUESTED` Outbox 命令（沿用原订单号请求号），恢复成功后返回真实授信状态；仍不可用时返回等待态而不是「订单不存在」错误。
- 恢复仅处理已到期 `PENDING`、`DEAD` 和超时 `PROCESSING` 命令，不改写稳定请求号、不新建第二份授信申请；Outbox 失败日志保留具体错误信息便于定位配置或远程失败原因。
- 创建分期订单前校验 `mall.installment.product-id` 已配置为正数，配置缺失时直接拒绝下单，避免生成无法恢复的订单。
- 信贷 `credit_customer` 业务快照不再依赖 CURP 全局唯一；CREATE/INSERT 显式写入空值，初始化和升级脚本将唯一索引改为普通索引，自然人唯一性继续由 `customer_info` 的证件号码保证。
- H5 授信页在授信状态为空（草稿生成中）时展示等待提示与刷新入口，不再显示加载失败。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `mall/installment`: 补充授信草稿可靠投递的客户入口恢复、等待态语义和下单前产品配置校验要求。
- `mall/installment-journey`: 补充版本化授信页在草稿生成期间的等待展示与刷新恢复要求。
- `credit/customer`: 明确业务档案快照不受 CURP 全局唯一约束，同一客户多次申请与空 CURP 均可独立建档。

## Impact

- 后端：`PurchaseOutboxDispatcher`、`PurchaseCreditJourneyService`、`PurchaseOrderService`、`MallInstallmentProperties`、`CreditCustomer` 及对应测试。
- 数据库：`script/sql/{mysql,postgresql,oracle}` 中 `credit_customer` 的 `curp` 唯一索引改为普通索引；存量数据库需同步执行去唯一化迁移。
- 前端：`plus-ui/src/shop/purchase/views/credit.vue`、`plus-ui/src/shop/purchase/i18n.ts` 及对应单测/端到端用例。
