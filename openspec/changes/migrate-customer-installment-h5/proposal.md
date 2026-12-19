# Proposal

## Why

新项目已有商城现金订单、后端分期授信和风险能力，但客户侧只有现金商城页面，旧 `Folypay.html` 中的资料、授权、OCR/活体、风险等待、方案、合同和我的分期尚未迁移。需要以新信贷状态机重建客户分期旅程，使墨西哥客户能够从商城订单进入可恢复的申请流程，而不是继续依赖旧 H5 和旧订单状态。

## What Changes

- 在现有 `plus-ui/src/shop/` 独立客户区域内扩展分期页面、API、类型和状态恢复，不搬入旧 Vue 2/旧请求封装，也不混入后台会话。
- 建立以 `mallOrderNo/creditApplyNo` 关联的服务端旅程状态，页面路由只根据服务端进度进入，覆盖草稿、提交、风险处理中、通过、拒绝、人工和补件。
- 复用 credit 进件、授权、客户、授信和还款契约，新增客户侧草稿、进度、方案选择、合同签署及受控文件上传能力。
- 建立身份验证适配边界，按实际供应商选择接入 Kynect/ChromaLive 或 YLJZ 的 OCR、活体、人脸比对与结果查询；技术处理中不得映射为认证成功。
- 保留墨西哥手机号、CURP/RFC/INE、CLABE、图片和授权约束，并覆盖浏览器降级、原生桥不可用、刷新、回退、重复提交和订单隔离。
- 本变更不实现真实首付/放款/还款渠道、门店工作台、FOAL、Android 原生壳、展期和存量数据迁移；相关能力由后续变更承接。

## Capabilities

### New Capabilities

- `mall/installment-journey`: 客户在商城完成分期资料、授权、风险等待、方案、合同、进度和还款入口的可恢复旅程。
- `credit/identity-verification`: 按申请执行 OCR、活体、人脸比对及结果查询，保存供应商、版本、时点和验证证据，并驱动 KYC 状态。

### Modified Capabilities

无。既有 `credit/customer`、`credit/intake`、`credit/grant`、`credit/repayment`、`integration/provider` 和 `integration/callback` 继续拥有其核心语义，本变更只补充客户旅程和身份验证能力。

## Impact

- 前端：`plus-ui/src/shop/**`、商城路由/请求/会话、多语言、受控上传及原生桥适配。
- 后端：`folypay-mall`、`folypay-credit`、`folypay-auth`、`folypay-gateway`、`folypay-resource` 及必要的 `folypay-api-*` 契约。
- 数据与配置：客户草稿/进度、身份验证记录、回调事件、Nacos 环境变量、商城客户端和最小网关白名单。
- 外部系统：Kynect/ChromaLive 或 YLJZ；使用 `docs/integration/external-api-matrix.md` 登记真实配置、回调和验收证据。
- 依赖：实施前须完成 `mall-installment-linkage` 的编号、状态与交付断点纠偏；真实支付页面验收依赖 `migrate-real-payment-channels`。

## 功能离线交付与环境验收边界

当前不执行真实外部环境。第 8 节沙箱、真机、联合支付和灰度任务统一由 `verify-migrated-business-environments` 的 3.1–3.4 追踪并保持未执行；本变更仍须完成全部离线实现与测试，功能离线交付不得被描述为生产可用。
