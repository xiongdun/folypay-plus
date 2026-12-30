# Design

## Context

见 `proposal.md`。当前约束：

- 客户影像分两套加密存储：`credit/identity/{customerId}/{orderNo}/`、`credit/contract/{customerId}/{orderNo}/`（`resource.installment-file.encryption-key`）与 `store/evidence/{orderNo}/{type}/`（`resource.store-file.encryption-key`）。
- 客户证件照引用在 `credit_apply_version.payload_data.documents[*].fileUrl`（`INE_FRONT`/`INE_BACK`）；签名引用在 `credit_installment_command` 的 `OFFER_SIGN_*` 记录 `evidence_resource_ref`；活体引用在 `credit_identity_verification.capture_resource_ref`，模拟供应商只写占位串 `oss://credit/identity/mock/{customerId}/liveness-capture`，没有真实文件；人脸比对没有独立影像。
- 车辆照片在 `store_evidence.images_json`（VIN/STAMP/FRONT/REAR/LEFT/RIGHT），表内按版本留痕。
- `StoreEvidenceFileService` 已有「短期授权 key + 解密内容接口」模式（5 分钟 Redis key、`no-store`、按订单归属校验），但只允许 `store/evidence/` 前缀，且测试环境 `INTEGRATION_PUBLIC_GATEWAY_BASE_URL` 为空时返回相对地址，门店页在 9300 端口无法加载。
- 后台订单详情目前没有影像接口和权限点。

## Goals / Non-Goals

**Goals:**

- 一套聚合模型同时服务门店工作台与后台订单详情，按四类影像返回目录与可用状态。
- 复用短期授权 key + 内存解密思路覆盖 credit 与 store 两类加密影像，不暴露永久地址。
- 门店员工限本店订单、全部类别可看并写访问日志；后台需独立权限 `mall:order:evidence:query` 并写访问日志。
- 修复门店页预览 URL 在测试环境不可加载的问题。

**Non-Goals:**

- 不改变交付/提车门禁、证据版本与锁定流程。
- 不提供客户 H5 端查看已上传影像的新入口。
- 不展示供应商原始报文 `IDENTITY_PROVIDER_RESPONSE`，不支持非图片附件。
- 不新增影像编辑、下载打包、水印或人脸打码功能。

## Decisions

### 1. 影像证据聚合在 mall，credit 提供只读证据汇总

- 新增 `RemoteCreditService.getOrderEvidenceAssets(mallOrderNo)`，只读返回该订单的证件照、活体/人脸、签名证据（编码、引用、状态、时间），由 credit 内部按最新申请版本/有效验证/签署命令取数。
- mall 侧同时读取 `store_evidence` 最新版本车辆照片，合并为统一 `OrderEvidenceAsset` 列表。
- 备选：由前端分别调 credit 和 mall 接口拼装 —— 增加前端耦合与多次鉴权，不采用。

### 2. 可用性判定在服务端完成

- 只有符合真实存储前缀的引用（`oss://credit/identity|contract/{id}/{orderNo}/`、`oss://store/evidence/{orderNo}/`）才标记为可用并签发预览地址。
- 模拟活体占位 `oss://credit/identity/mock/...`、空引用、未上传项标记为 `UNAVAILABLE` 并带原因码（`MOCK_PLACEHOLDER`/`MISSING`），不签发地址。`FACE_MATCH` 无独立影像，复用同一订单的活体采集引用；若活体不可用则人脸项同样不可用。
- 备选：前端按字符串判断 mock 前缀 —— 规则泄漏到客户端，不采用。

### 3. 资源层短期授权扩展为通用订单影像访问

- 在 `folypay-resource` 将现有短期授权存储扩展为通用 `OrderEvidenceAccessStore`（或扩展 `StoreEvidenceAccess` 增加 area 字段）：保存 `{orderNo, resourceRef}`，TTL 5 分钟；内容端点新增 `/resource/order-evidence/files/content?orderNo=&key=`，按 `resourceRef` 前缀选择 decrypt key，内存解密并 `no-store` 返回；拒绝任何不在订单目录下的引用。
- 预览地址由 mall 完成授权后经 Dubbo 向 resource 申请（`createOrderEvidencePreviewUrl(orderNo, resourceRef)`），resource 只校验引用形态属于该订单；权限与订单归属判定留在拥有订单上下文的 mall。
- 备选：开放通用 OSS 下载接口 —— 违背加密存储与不暴露永久地址约束，不采用。

### 4. URL 基址修复

- resource 返回的预览地址优先使用 `integration.public-gateway-base-url`；为空时返回网关相对路径 `/resource/order-evidence/files/content?...`。
- 前端拿到以 `/resource/` 开头的地址时自动拼接到 `VITE_APP_BASE_API` 对应的网关源（如 `/prod-api` 代理前缀或开发代理），不再直接把相对路径丢给 `<img src>`。部署环境同步配置 `INTEGRATION_PUBLIC_GATEWAY_BASE_URL`。

### 5. 入口与权限

- 门店：`GET /mall/store/workbench/orders/{orderNo}/evidence-assets`，沿用门店会话与 `StoreAccessService` 校验订单属于当前门店；返回分类目录和短期预览地址。门店员工可看全部四类。
- 后台：`GET /mall/order/{orderId}/evidence-assets`，`@SaCheckPermission("mall:order:evidence:query")`；无权限直接拒绝，不泄露目录。菜单权限种子数据新增 `mall:order:evidence:query`（订单管理下按钮权限）。
- 后台订单详情弹窗仅在具备权限时加载影像区，避免无权限用户触发 403 提示。

### 6. 访问日志

- mall 新增 `order_evidence_access_audit` 表：`audit_id, actor_type(STORE/ADMIN), actor_id, store_id, order_no, category, evidence_code, action(LIST/PREVIEW), allowed, reason, request_id, create_time`，成功与拒绝都异步独立落库，不记录影像内容、完整证件号或对象地址。
- 备选：复用 `store_operation_audit`（门店审计历史会混入后台访问且缺后台身份）或 `credit_admin_access_log`（不覆盖车辆影像、跨库写入）——语义与覆盖不全，不采用。

### 7. 前端共享组件

- 新增 `OrderEvidenceGallery` 组件：按四类分区/标签展示缩略图，点击用 `el-image-viewer` 放大；每张图懒加载，失败时显示不可用占位；无影像分类显示空态。
- 门店 `EvidenceSummary`/`order-detail.vue` 与后台 `views/mall/order/index.vue` 详情弹窗共用；文案进三语 i18n。
- 备选：两端各写一套 —— 重复且易漂移，不采用。

## Risks / Trade-offs

- [敏感影像扩大可见面] → 门店限本店订单、后台独立权限、短期 key 绑定订单、全量访问日志、不返回原始引用给前端展示层。
- [模拟环境活体/人脸无真实文件] → 服务端标记 `MOCK_PLACEHOLDER`，界面显示「未采集到影像」占位，不破图；生产 Kynect 真实帧自动可用。
- [每单多张图片签发多次 URL 带来延迟] → 只对可用项签发 5 分钟 URL，前端懒加载，列表接口一次返回目录与地址。
- [旧订单/非分期订单缺失文档结构] → 聚合对空数据返回完整目录与未上传状态；仅分期订单展示证件/活体/签名分类。
- [测试环境相对地址配置遗漏] → 前端统一重写相对 `/resource/` 地址，并补充测试覆盖。

## Migration Plan

1. 新增数据库增量脚本：`sys_menu` 权限点 `mall:order:evidence:query`（system 库）与 `order_evidence_access_audit` 表（mall 库）。
2. 配置部署环境 `INTEGRATION_PUBLIC_GATEWAY_BASE_URL` 为可访问的网关地址（可选，前端已兜底）。
3. 依次发布 folypay-resource、folypay-credit（新增 Dubbo 方法向后兼容）、folypay-mall、前端。
4. 回滚：前端隐藏影像区、撤销新权限点即可，不改变既有表与证据数据；新增表可保留。
