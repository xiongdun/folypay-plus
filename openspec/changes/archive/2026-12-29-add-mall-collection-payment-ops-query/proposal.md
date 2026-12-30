# Proposal

## Why

商城全款订单的线上、线下收款记录保存在 `mall_collection_order`，但后台“支付运营与对账”只查询信贷库 `credit_payment_order`。运营按订单查询时看不到真实存在的全款收款记录，容易误判为丢单或状态不同步。

## What Changes

- 在后台“支付运营与对账”页面增加“商城全款收款”只读视图，与信贷支付订单分开展示。
- 由商城模块提供 `mall_collection_order` 的分页查询与详情查询，支持按订单号、收款单号、渠道流水、状态、来源、渠道、供应商及时间筛选。
- 详情展示收款归属、订单摘要、渠道结果、失败信息和关联退款记录；敏感字段按后台安全规则脱敏。
- 新增商城收款查询权限；本变更只提供查询，不提供修改、删除、强制成功或渠道恢复操作。
- 保持商城全款收款与信贷支付交易相互独立，不复制、不合并资金事实。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `mall/payment`: 增加面向后台运营的商城全款收款只读查询能力，覆盖列表筛选、详情、退款查看、权限和敏感信息保护。

## Impact

- 后端：`folypay-mall` 增加后台收款查询接口、VO/查询对象、分页查询服务和测试；不修改现有收款、退款、恢复状态机。
- 前端：支付运营页面增加商城全款收款标签、筛选、表格和详情抽屉，调用商城查询接口。
- 权限：新增 `mall:collection:order:list`、`mall:collection:order:query`。
- 数据：直接读取现有 `mall_collection_order` 与 `mall_collection_refund`，不需要数据迁移，也不写入 `credit_payment_order`。
