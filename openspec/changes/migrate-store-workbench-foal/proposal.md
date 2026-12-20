# Proposal

## Why

旧 `Folypay.pc` 和 `sulu-mall` 已支持店员代客下单、手机扫码上传车辆证据和交车，但新项目只有后台订单管理，无法让门店完成真实交付闭环。与此同时，FOAL 的商品、门店、订单和车辆事件仍只登记在外部矩阵中，需要以独立工作台和可恢复渠道适配迁移，而不是把旧 PC 接口直接搬入后台。

## What Changes

- 在 `plus-ui` 单仓内建立独立门店工作区，复用组件和构建体系，但使用独立店员会话、门店上下文、路由和请求状态，不复用后台或客户会话。
- 实现员工登录、单/多门店选择、代客下单、订单/提车列表、状态进度和交付前校验，保留三语和移动端扫码拍照入口。
- 实现一次性上传 ticket、手机刷新恢复、VIN/钢印/四向图片、紧急联系人和交付证据，交付后进入既有分期用信/放款链，不直接伪造还款中。
- 建立 FOAL 渠道适配，按启用范围接入商品/门店/经销商同步、员工登录、渠道建单/查单、确认交车、车辆信息和事件通知，并提供每日对账。
- 对所有渠道副作用使用稳定业务请求号、状态查询和幂等恢复；结果未知不得盲目重建订单或重复交车。
- 本变更不实现客户 H5、真实资金渠道、Harvester、FOAL 锁车/安全设备控制、通用财务报表和存量数据迁移；客户 OAuth 由客户 H5 变更承接。

## Capabilities

### New Capabilities

- `mall/store-workbench`: 门店员工会话、代客下单、订单进度、扫码上传、车辆交付证据和交付恢复。
- `mall/foal-channel`: FOAL 主数据同步、渠道订单、车辆交付、入站事件和每日对账的兼容能力。

### Modified Capabilities

无。现有信贷、支付、供应商和回调规格继续定义其核心语义，本变更通过内部契约复用，不改变其需求。

## Impact

- 前端：`plus-ui/src/store/**` 或同等独立门店区域、公开手机上传页、门店会话、三语和受控上传组件。
- 后端：`folypay-mall`、`folypay-resource`、`folypay-gateway`、必要的 `folypay-api-mall/resource/credit` 契约及 SnailJob 对账任务。
- 数据与配置：门店会话/员工映射、交付证据、上传 ticket、渠道请求与事件、对账记录、Nacos 环境变量和最小回调白名单。
- 外部系统：FOAL；必须回写 `docs/integration/external-api-matrix.md` 的操作、配置、沙箱、生产和回滚证据。
- 依赖：以 `mall-installment-linkage` 修正后的交付/用信契约为准；真实放款与还款仍由 `migrate-real-payment-channels` 承接。

## 功能离线交付与环境验收边界

当前不执行真实外部环境。第 8 节 FOAL 沙箱、真实手机/PC、回调分流和门店灰度任务统一由 `verify-migrated-business-environments` 的 4.1–4.4 追踪并保持未执行；本变更仍须完成全部离线实现与测试，功能离线交付不得被描述为生产可用。
