# Proposal

## Why

现有门店工作台“代客下单”（`/store/orders/new`）沿用旧直连授信进件与全量表单：建单时员工必须录入姓名、证件、首付、期数和 VIN，订单客户归属却写成员工 ID，客户 H5 无法看到或继续办理，后续提车核销也被 VIN、紧急联系人和旧状态门禁卡住。产品原型“Foly Pay 门店工作台 · 代客下单原型”要求门店只做“选车型 → 两次手机号 → 推送客户”，客户事后用本单手机号在 Foly Pay App/H5 认领并完成资料、人脸、风控、选首付/期数、签约，到店提车时再采集 VIN、钢印与四向照片并校验核销。需要在不推翻现有到店成交流程的前提下，把现有代客下单升级为可端到端使用的轻量代客申请与提车核销闭环。

## What Changes

- 门店车型目录：工作台从 FOAL/本地主数据投影在售车型（配置、配色、含税车价、最低首付），不显示库存，作为代客下单第一步。
- 轻量代客建单：员工只选择车型并两次输入客户手机号即可生成代客分期订单并推送 Foly Pay；不再在门店环节收集姓名、证件、首付、期数、VIN。
- 手机号认领：订单在客户认领前不绑定客户账户；客户以与本单手机号一致的登录账号在 H5 发现并认领订单，认领幂等且并发安全；认领后绑定真实客户并进入版本化授信旅程。
- 客户自选方案：风控通过后由客户在 H5 选定首付与期数，服务端生成/替换对应核准方案版本并回写订单金额，门店只读。
- 订单进度与概览：工作台概览改为“今日代客下单、待客户办理、待到店提车、本月已交付”四项指标与进行中订单表；订单详情展示八节点只读时间线（已推送 → 客户提交资料 → 人脸核身 → 风控通过 → 客户选定方案 → 合同签署 → 待到店提车 → 提车完成）及方案金额；门店不可修改状态与金额。
- 提车核销：核销弹层核对客户身份（含 CURP 后四位）、首付款与身份/首付两项勾选；VIN 改到提车时采集，由手机拍照 OCR 回填且店员可改，跳过拍照时手输；紧急联系人选填（姓名、电话、关系），不阻断核销；确认时校验 VIN（FOAL 启用时按渠道记录核对），校验失败就地红字提示并允许改正重提；保留交付确认触发用信放款的既有语义。
- 手机上传：三步——VIN（可跳过）→ 钢印 → 四向前/后/左/右（四张齐全才可确认上传）；PC 出码、手机浏览器拍摄、PC 实时回显缩略图与 VIN 识别结果。
- 提车完成页：归档摘要（客户、车型/配色、VIN、首付、核销时间、经办人、紧急联系人）与“打印交车确认单”。
- 门店登录与选店：多门店账号登录后弹窗选店（展示门店名称与地址、预选上次门店）；统一登录失败提示；移除页内切换门店入口。
- 证据与门禁调整：VIN 图片按规则可跳过、紧急联系人/授权不再作为交付门禁；门店按业务需要展示完整手机号/姓名并记录审计。
- 保留现有到店成交流程（客户先建流程 + 到店码）与旧直接订单兼容，不改变其现有语义。

## Capabilities

### New Capabilities

- `mall/store-workbench`: 门店代客下单原型工作台——车型目录、三步代客下单、待客户办理页、概览与订单列表、八节点只读进度、提车核销弹层与完成页、手机三步上传、证据与预检规则、选店与敏感信息展示审计。
- `mall/foal-channel`: FOAL 渠道适配扩展——车型目录投影、仅手机号建单适配与提车时按录入 VIN 校验车辆。

### Modified Capabilities

- `mall/order`: 门店代客订单的创建边界、待认领归属与绑定，以及首付/期数后置。
- `mall/installment`: 门店代客分期订单的授信草稿延迟投递、客户选定首付与期数后形成/更新方案。
- `mall/installment-journey`: 手机号认领后的代客订单进入客户 H5 旅程、无流程订单路由与待填写状态。
- `credit/grant`: 风控核准后按客户选择的首付与期数生成/替换方案版本。

## Impact

- 前端：`plus-ui/src/store/**`（登录/选店、概览、代客下单向导、待客户办理、订单详情、提车核销弹层、提车完成页、手机上传页、上传面板、三语 i18n 与单测/E2E）；`plus-ui/src/shop/**`（我的分期列表、认领入口、授信页无草稿状态与选首付/期数步骤）。
- 后端：`folypay-mall` 门店 store 模块（StoreOrderService、StoreEvidenceService、StoreDeliveryService、StoreUploadService、StoreWorkbenchModels、StoreWorkbenchProperties、新增认领服务/接口）、purchase 模块（PurchaseCreditJourneyService、PurchaseOutboxDispatcher 适配代客单）、FOAL 适配（FoalMasterDataSyncService、FoalStoreChannelAdapter、FoalChannelService）；`folypay-credit`（VersionedCreditGrantServiceImpl、CreditApprovedOffer、远程契约）；`folypay-auth` 门店登录模型；`folypay-resource` 上传；可能涉及 system 远程用户手机号读取。
- 数据与配置：`mall_order`、`store_evidence` 字段调整与新增认领数据（MySQL/PostgreSQL/Oracle 全量脚本及 legacy 增量/回滚脚本）；新增代客下单流程开关；FOAL 环境变量与映射；部署前置 `MALL_MYBATIS_ENCRYPT_PASSWORD` 等。
- 外部系统：FOAL（车型目录、仅手机号建单、VIN 校验、交付附件）；真实 FOAL/手机/PC 环境验收另行追踪，不以本地 H2/Mock 通过宣称生产可用。
- 规格基线：`mall/store-workbench` 与 `mall/foal-channel` 的基线条目位于尚未归档的 `migrate-store-workbench-foal` 变更中，本变更增量需与其合并后归档，避免两套能力冲突。
