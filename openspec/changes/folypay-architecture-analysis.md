# Folypay 海外分期商城 — 架构与业务分析

> 分析范围：`/Users/Summer/Documents/works/codes/Folypay` 全仓库（Java 后端 4 个可部署服务族 + 3 个前端 + 1 个 Android 工程 + SQL/迁移）。
> 结论口径：**【事实】** 表示已在代码/SQL/配置中直接确认；**【推断】** 表示由命名、注释、调用关系推导，未获独立验证。
> 代码路径均相对于仓库根目录 `Folypay/`。

---

## 0. 一页结论

| 维度 | 结论 |
|---|---|
| 产品 | 墨西哥市场的「摩托车分期商城」：用户在线上/门店选定车辆与分期方案，完成实名人脸、风控授信、电子合同后，到店提车，之后按周（周五）还款。合作方为 **FOAL（foalcar.com，车源/订单/交车/车机控制的平台）**。 |
| 后端形态 | Gradle 多模块单体（`Folypay.Server/sulu`），按「可部署 war」切分：`sulu-folypay`（商城/H5/收银台/回调，8880）、`sulu-mall`（门店 PC 后台，8990）、`sulu-admin`（运营后台，8889）、`sulu-rest`（存量现金贷/通用 API）、`sulu-job`（定时任务）、`sulu-harvester`/`sulu-len`/`sulu-siren`（存量数据采集等）。 |
| 业务主表 | `t_loan_app`（订单+申请一体）、`t_lpay`（还款计划）、`t_repayment_record`（还款流水）、`t_loan_installment_risk`（分期风控任务）、`t_contract_loan_rel`（合同）、`mgmt_store`（门店）、`wms_product`（商品/车型）。 |
| 状态模型 | **两套并行状态**：`t_loan_app.order_status`（0–8，资金/履约状态）与 `t_loan_app.progress_status`（0–7，门店办理进度）。二者独立维护，是理解全链路的关键。 |
| 风控 | **外部风控引擎**（`risk.engine.base-url`，HMAC 风格 `App-Key/Timestamp/Nonce/Sign`），返回「首付档 + 分期方案集合」，Folypay 只做编排、落库、方案确认、失败重试（每 5 分钟）。 |
| 支付 | 通过 MUWE 支付网关接入 **OXXO 现金 / Kushki 卡 / Banorte 卡**；首付由 FOAL/收银台侧收取并回调；分期还款走 `t_repayment_record` + `t_pay_order` 双写。 |
| 前端 | `Folypay.html`（Vue3+Vant H5，用户自助）、`Folypay.pc`（Vue3 PC，门店店员代客下单/提车核销）、`Folypay.python`（ant-design-pro，运营后台，多国家构建）、`FolyPay.App`（Android 示例工程）。 |
| 主要风险 | 状态机存在多处「进度与订单状态不同步」；手续费/IVA 计算被注释死为 0；Kushki 无独立配置；仓库内明文密钥；`sulu-mall` 端口配置与 docker-compose 不一致；H5 与 PC 的部分接口语义重叠。详见 §10。 |

---

## 1. 业务全景

### 1.1 参与方

| 角色 | 载体 | 说明 |
|---|---|---|
| 购车用户 | H5（`Folypay.html`）/ FOAL 站点/App | 自主选车下单、提交资料、人脸核身、选方案、签合同、查看分期与还款。 |
| 门店店员 | PC 工作台（`Folypay.pc` → `sulu-mall`） | 代客下单、推送客户办理、查询进度、提车核销、上传交车照片。 |
| 运营/风控/催收 | 运营后台（`Folypay.python` → `sulu-admin`） | 订单、客户、还款、结算、坏账、催收、展期审批、报表。 |
| 车源/交付方 FOAL | 外部系统 | 商品/门店/经销商目录、下单、交车、车机在线检测、OAuth2 登录、经销商联合放款比例。 |
| 风控引擎 | 外部系统（独立部署） | 授信评估、返回方案集合、方案确认。 |
| 支付渠道 | MUWE 网关 → OXXO / Kushki / Banorte | 首付与还款收款。 |
| 实名/OCR | Kynect、易联捷（yljz） | 证件 OCR、活体检测、人脸比对。 |

### 1.2 端到端主流程（墨西哥摩托车分期）

```
H5 选车(/fp/mall/products, /fp/mall/store/nearby)
  → 创建订单(/fp/mall/order/create)                         [FOAL /v1/foal/order/create]
  → 提交资料(/cashier/app/submit-materials)                 [progress=1]
  → 人脸/OCR(/h5/liveness/*, /h5/ocr/*)                     [progress=2]
  → 风控评估(/cashier/risk/evaluatev2)                      [外部风控引擎，order_status=8→0 出方案]
  → 选择方案(/cashier/risk/returnoption)                    [progress=4，order_status=0]
  → 获取合同(/h5/folypay-contract/installment-contract-image)
  → 签名上传+签合同(/h5/folypay-contract/sign, /sign/contract) [progress=5→6，order_status=1→2]
  → 首付（FOAL/收银台收取）→ 回调(/notify/cashier/down-payment 或 FOAL 侧流程)
  → 到店提车：PC 提车核销(/pc/file/*, /pc/mall/order/delivery)
        → FOAL /v1/foal/order/delivery → 生成还款计划 t_lpay → order_status=3 REPAYING [progress=7]
  → 每周五还款：H5(/h5/repayment-plans/list, /h5/repayment/repay)
        → 支付(/notify/pay/callback/muwe) → 冲抵 t_lpay → 结清→COMPLETED
```

---

## 2. 仓库与模块地图

### 2.1 顶层结构

| 目录 | 类型 | 说明 |
|---|---|---|
| `Folypay.Server/` | Java 后端 | Gradle 多模块，根 `build.gradle` + `deps.gradle` + `lib/` 本地 jar；`sql/` 手工 DDL、`doc/` 对接文档。 |
| `Folypay.html/` | H5 | Vue 3 + Vite + Vant 4 + Pinia；`npm run dev/build`，产物 `dist/`。 |
| `Folypay.pc/` | PC 门店端 | Vue 3 + Vite；产物 `dist/`，node 代理 `/api → :8990`、`/fp-api → :8880`。 |
| `Folypay.python/` | 运营后台前端 | ant-design-pro + dva + webpack/roadhog；多平台构建（id/th/in/vi/ph/my/mx/pk），默认 API `http://112.13.90.15:8889`（`src/config.js`）。 |
| `FolyPay.App/` | Android | `applicationId net.coding.android_demo`，compileSdk 28 / minSdk 15，Gradle 3.3.2。**推断：脚手架/演示工程，非生产 App**（无业务 API 层、包名为 demo）。 |

### 2.2 后端模块职责（`Folypay.Server/sulu`）

| 模块 | 规模（java 文件量级） | 职责 | 关键包 |
|---|---|---|---|
| `sulu-folypay` | ~107 | **商城分期主服务**：H5 API、收银台代客 API、合同、还款、银行卡、实名/OCR、风控编排、FOAL 回调、鉴权拦截器、定时重试。可独立部署（8880）。 | `api.installment.*`、`order`、`contract`、`repayment`、`bankcard`、`verify.{kynect,yljz,liveness}`、`auth`、`mall`、`notify`、`channel`、`loanapp`、`client`、`scheduler` |
| `sulu-mall` | ~12 | **PC 门店工作台后端**：店员登录/门店选择、今日概览、订单详情、代客下单、交车核销、图片/VIN、上传 ticket。部署 8990（`application.properties`），docker-compose 映射 8890 —— **不一致**。 | `com.sulu.mall.pc.{controller,service}` |
| `sulu-biz` | ~数千 | **业务能力层**（被 folypay/mall/admin/job 共享）：installment（还款计划/还款/放款生效）、pay（渠道 handler/回调）、mall（下单/交车编排）、foal（FOAL 客户端）、cashier、loanapp（实体/Mapper）、webhook、folyrisk.installment（方案计算）、credit/risk/advanceai（存量风控资产）。 | `com.sulu.biz.*` |
| `sulu-core` | 大 | 通用基础设施：实体基类、Redis、工具、配置、加密、分页、`ResponseBody`、i18n。 | `com.sulu.core.*` |
| `sulu-rest` | ~265 | **存量现金贷/通用对外 API**：v1/v2/v3、auth、kyc、contract、coupon、info、harvester、dynamicApi。商城 H5 **不走这里**（除少量通用能力）。 | `com.sulu.rest.*` |
| `sulu-admin` | ~245 | 运营后台后端：订单/客户/还款/结算/催收/报表/审批；商城相关有 `fp/LoanAppExtensionController`（`/overdue/extension` 展期）、review、report。 | `com.sulu.admin.*` |
| `sulu-job` | ~184 | 定时任务：分期还款结果同步、逾期状态刷新、批扣、催收、对账、快照、通知。 | `com.sulu.job.*` |
| `sulu-risk` | ~143 | 存量风控资产：`/review`、`/pmml`（PMML 模型计算）、信用分。**不是**商城调用的风控引擎（后者是独立部署，见 §7.2）。【推断】 |
| `sulu-harvester` / `sulu-len` / `sulu-siren` | — | 存量数据采集/推送/外部系统适配，与商城主链无直接依赖（【推断】，按包名与资源判断）。 | — |
| `sulu-generator` | — | 代码生成工具。 | — |

### 2.3 模块依赖方向（【事实】，按 import 与 Gradle 依赖）

```
sulu-rest / sulu-admin / sulu-mall / sulu-folypay / sulu-job
        └── sulu-biz ── sulu-core
sulu-harvester / sulu-len / sulu-siren ── sulu-core（+ biz 部分）
```

- **`sulu-folypay` 不直接写 SQL 业务**：订单、合同、还款的落库与编排大量下沉到 `sulu-biz`（`InstallmentApplicationService`、`InstallmentRepaymentService`、`MallOrderService`、`FolyPayLoanAppService`）。
- `sulu-mall` 只做 PC 端参数校验与 DTO 转换，核心复用 `sulu-biz` 的 `MallOrderService`、`FoalCarHttpClient`、`InstallmentApplicationService`。
- `sulu-folypay` 与 `sulu-mall` **共享同一数据库**（同一套 `t_loan_app` 等表），没有服务间 RPC。

---

## 3. 部署与运行

| 服务 | 端口（配置文件） | 实际对外 | 说明 |
|---|---|---|---|
| `sulu-folypay` | 8880 | 8880 | H5 同域经 Nginx `/api` 反代；PC 经 `/fp-api` 反代；FOAL/收银台回调用公网域名。 |
| `sulu-mall` | 8990 | docker-compose 映射 **8890:8890** | PC 前端 dev 代理指向 `47.96.67.105:8990`。compose 映射与 `server.port` 不一致，**上生产前需确认**。 |
| `sulu-admin` | 8889 | 8889 | 运营后台 API，前端 `src/config.js` 直连。 |
| `sulu-rest` | 8888【推断】 | — | 存量现金贷 API。 |
| 风控引擎 | 外部 `risk.engine.base-url`（配置为 `http://121.196.146.144:8881`） | — | 独立系统，签名鉴权。 |

配置来源：`sulu-*/src/main/resources/application.properties` + `sulu/biz/biz.properties`（外部化配置目录 `CONFIG_HOME`）。`app.environment=prod|test` 统一控制生产/测试分支（发短信、FOAL 测试单 mock、跳转域名等）。

---

## 4. 核心业务域详解

### 4.1 门店与商品

- **门店**：`mgmt_store`（门店主数据）、`mgmt_store_staff`、`mgmt_store_staff_relation`（店员与门店关系）。PC 登录时选定门店（`/pc/auth/saveSelectStore`），后续接口都带 `storeNo`。
- **商品/车型**：`wms_product`（`ProductNo`/`skuNo`/`BrandId`/`CategoryId`/`IsShelved`/`ProductType`）、`wms_product_category`。
- **实时车源以 FOAL 为准**：H5 `/fp/mall/products` 与 PC `/pc/auth/get-vehicle-real-time-info` 调 FOAL `/v1/product/list`，失败时 H5 兜底读本地 `wms_product`（【事实】`MallAppController` 注释与实现）；订单落库时 `t_loan_app.product_id` 关联本地商品，`product_unique_no`/`channel_order_no` 关联 FOAL。
- **门店附近查询**：H5 `/fp/mall/store/nearby`、PC `/pc/mall/store/nearby`（两个入口，同一语义）。

### 4.2 下单三入口（同一张订单表）

| 入口 | 前端 | 后端入口 | 特点 |
|---|---|---|---|
| H5 自助 | `Folypay.html` `/checkout` | `POST /fp/mall/order/create`（`MallAppController`） | **先建单、后交资料**：创建时只有手机号/商品/门店，姓名证件在 `submit-materials` 回填。 |
| PC 代客 | `Folypay.pc` `/order/new/*` | `POST /pc/mall/order/create`（`MallOrderController`） | 店员代客下单，写入 `source=PC`、`operator_id`、`progress_status=0`，并记录初始推送流水。 |
| 收银台（外部渠道） | 收银台页面 | `POST /api/cashier/app/preevaluateapp`（`CashierApiController`） | 存量渠道迁移而来，`channel_source=CASHIER`，首付经收银台回调。 |

**建单链路（`MallOrderService.create`，【事实】）**：

1. 校验 `storeNo`/`productNo`/`skuNo`/手机号；手机号归一化为 `+52` + 10 位（去前导 0、去 52）。
2. 查本地 `mgmt_store`、`wms_product` 校验存在性与上架状态。
3. 调 `FoalCarHttpClient.createOrder`（`POST /v1/foal/order/create`，`financialType` 1 全款 / 2 分期，`orderMode` 1 代客 / 2 自主），**每次调用写入 `t_foal_create_order_log`**（含原始请求/响应）。
4. 幂等：按 `channelOrderNo` 查已有订单，命中则复用。
5. `CustmerInfoSaveFolyService.createCustomerFolypay` 建/更新 `t_customer`，`FpAuthService.ensureAccountForOrder` 建账号。
6. **复用收银台建单** `FolyPayLoanAppService.createCashierLoanApp`（刻意不新建订单表，见类注释）。
7. 回填 `source=PC|APP`、`operator_id`、`progress_status=0`，写进度流水。

> 注：商城单虽然复用 `createCashierLoanApp`，但靠 `t_loan_app.source=PC|APP` 区分「真收银台」，后续 webhook 走直连 FOAL（`WebhookToFoalService.shouldNotifyFoalDirect`）。

### 4.3 资料提交、实名与 OCR

| 能力 | 入口 | 实现 |
|---|---|---|
| 资料提交 | `POST /api/cashier/app/submit-materials`（`@NoFolypayAuth`） | 校验必填 → 映射 `InstallmentApplyRequest` → `dealCustomerInfo` → 回填订单姓名/证件 → 存申请快照 → `progress=1 MATERIALS_SUBMITTED`。 |
| 草稿 | `POST/GET /fp/mall/order/materials-draft` | 按 `loanAppId` 存/取资料草稿。 |
| 材料上传 | `/h5/loanapp/uploadFile`、`/uploadFiles`、`/uploadMaterial`（OSS 直传/签名 URL）。 | |
| 证件 OCR | `/h5/ocr/recognize/url`、`/recognize/form`、`/recognize/base64`（Kynect）；`/h5/ocr/yljz/*`（易联捷） | 两套供应商并存，H5 默认走 Kynect（`services.js`）。 |
| 活体 | `/h5/liveness/detect`、`/h5/liveness/result`（UnifiedLivenessController，统一封装）；`/h5/kynect/liveness/*`；`/h5/liveness/yljz/*` | 统一入口按配置路由到具体供应商【推断】。 |
| 人脸比对 | `/h5/kynect/face/compare`、`/compare_base64` | |
| 银行卡四要素 | `/h5/bankCardVerification/verify`、`/checkUserHasBankCard` | `BankCardVerificationServiceImpl`，落 `t_customer_bank_card` / `t_customer_bank_bind`；**验证失败允许跳过**（实现中捕获异常返回成功并记录），属于风控兜底策略【事实，代码行为】。 |

### 4.4 风控与授信（详见 skill `folypay-risk-credit`）

- **编排入口**：`POST /api/cashier/risk/evaluate`、`evaluatev2`、`evaluatev3`。当前 H5 页面调用 **evaluatev2**（`Folypay.html/src/services/services.js`），v3 是更新的实现（token subject 解析改用 `tokenProvider`），前端尚未接入；PC 不直接调风控。核心私有方法 `CashierApiController.doAssess()`。
- **流程**：读取第一步落库的申请快照 → 合并第二步补充信息 → 组装 DTO → `RiskEngineClient.assess()` → 成功则落风控结果并 `order_status=0`，失败保持 `order_status=8` 由 `RiskRetryScheduler` 每 5 分钟重放（`effectiveTime` 仅首次设置，作为重放 TTL）。
- **结果结构**：`RiskAssessmentResponse.data` 含 `downPayment`、`downPaymentRate`、`periods`、`periodUnit`、`interestRate`、`eachPeriodAmount`、`maxInstallmentAmount`、`planOptions[]`、`downPaymentOptions[]`；`planOptions` 带 `downPaymentSeq`/`planSeq`/`isPrimary`。
- **方案落库**：`t_loan_installment_risk` 及方案明细（按 `downPaymentSeq` 分组）；用户选定后 `POST /api/cashier/risk/returnoption` 回写 `t_loan_app`（`down_payment`、`period`、`interest_rate`、`installment_period_amount`），`order_status=0`，`progress=4`，并调风控 `confirmPlan`。
- **FolyPay 自有入口**：`POST /api/risk/assessment`（`FolyPayRiskcontroller`）与 `POST /api/risk/installment/info`。
- **风控反查接口**：`/api/riskEngine/recentOverdue`、`/maxOverdueDays`、`/unsettledOrders`。
- **方案计算（本地备用/门店展示）**：`sulu-biz/folyrisk/installment/config/InstallmentPlanBuilder`，基于 `t_installment_plan_config`（信用等级、首付比例、APR、月数/周数、金额区间）计算首付、贷款额、周供，`RoundingMode.HALF_UP`。

### 4.5 合同

- 表：`t_contract_loan_rel`（`contract_type=Installment|Extension`，`sign_status=UNSIGNED→SIGNED`，`contract_file_path` 存 OSS key）。
- 模板：`sulu-folypay/src/main/resources/templates/contract/motorcycle_contract.html`、`rollover_contract.html`（配置项 `contract.template.*`）。
- 生成：`FolyPayContractService.installmentContractInfo` → 查订单/客户/商品 → 填充模板 → `ContractWarmUpService.fillHtmlToPdfInstallment()` 转 PDF → 上传 OSS → 写合同关系表 → 返回签名 URL。
- 签署：两条路径【事实】——
  - **H5 当前路径**：只调 `POST /h5/folypay-contract/sign/contract`（`loanAppId`、`orderType`），后端 `signContract` 直接把 `Installment` 合同置 `SIGNED`、`order_status=PENDING_DELIVERY_REPAYMENT`，不做签名图合成；H5 通过 `/sign/contract/status` 轮询。
  - **签名图合成路径**：`POST /h5/folypay-contract/sign`（multipart `signatureFile` + `pdfOssPath`）→ `pdfSignUpload` 下载 PDF、PDFBox 叠加签名、重新上传 OSS、`sign_status=SIGNED`、`order_status=INSTALLMENT_PENDING_PAYMENT`、`progress=CONTRACT_SIGNED`。当前 H5 未调用，供其他端/历史流程使用。
- 确认：`POST /h5/folypay-contract/sign/contract`（`orderType 0 分期 / 1 展期`）：
  - 分期：**不再二次签名**，直接 `sign_status=SIGNED`、`order_status=PENDING_DELIVERY_REPAYMENT`、`progress=CONTRACT_SIGNED→WAIT_PICKUP`，推 FOAL `contract.sign` webhook，返回 FOAL 订单详情页跳转 URL（生产 `www.foalcar.com`，测试 `test-www.foalcar.com`）。
  - 展期：先扣展期费（`repayRolloverFee`），再置 `Extension` 合同为 `SIGNED`。

### 4.6 首付与支付

| 环节 | 通道 | 关键代码 |
|---|---|---|
| 首付（收银台渠道） | 收银台 → 回调 `POST /notify/cashier/down-payment` | `CashierController` → `CashierNotifyService.handleDownPaymentNotify`：仅允许从 `INSTALLMENT_PENDING_PAYMENT` 迁到 `PENDING_DELIVERY_REPAYMENT`，非该状态直接抛错。 |
| 首付（PC/商城渠道） | 由 FOAL 站点收款，FP 只接收状态/回调 | `POST /notify/cashier/foal-event`、`POST /notify/foal`。 |
| 分期还款 | MUWE 网关：OXXO / Kushki / Banorte | `sulu-biz/pay`：`PayService` 统一编排，`(PayProviderEnum.MUWE, PayMethodEnum)` 定位 handler；`MuweOxxoPayHandler`（`/api/unified/collection/create`）、`MuweKushkiPayHandler`（`/api/card/pay`）。 |
| 还款回调 | `POST /notify/pay/callback/muwe` | `InstallmentPayController` → `InstallmentPayCallbackService` → `InstallmentRepaymentService.handleWithholdSuccess`。 |

**`PayService` 幂等**：`t_pay_order` 上 `(request_source, request_id)` 唯一；还款场景 `request_source="repayment"`、`request_id=还款记录ID`；商户号 `100000`；金额分单位（×100）。

### 4.7 交车（提车核销）

1. PC `GET /pc/file/confirm-delivery` 回显待确认信息 → 上传 7 类照片（front/back/left/right/other/vin/steelRim，`DELIVERY_IMAGE_TYPE`）→ `POST /pc/mall/order/delivery`。
2. `MallOrderService.deliver`：**仅 `PENDING_DELIVERY_REPAYMENT` 可交车**；先 `POST /v1/foal/finance/device/control`（`operateType=1` 响铃）确认车机在线（离线码 `60201`，提示「车辆不在线，请检查」），再 `POST /v1/foal/order/delivery`（成功码 **0**，历史 bug 曾误判为 1）。
3. 成功后 `InstallmentApplicationService.handleInstallmentSuccess`：生成还款计划 → `order_status=REPAYING`、`issueDate=now`、`product_status=NORMAL` → `progress=7 PICKUP_DONE` → 推 FOAL `vehicle.delivered` webhook。
4. 非生产环境且 VIN 以 `TEST` 开头：mock 成功，不打 FOAL。交钥匙的时候客户确认，后立即生成还款计划，但是如果客户退货则需要将首付款退回（收取一定的违约金）

### 4.8 还款（详见 skill `folypay-repayment-payment`）

- **计划生成**：固定每周五还款（`FIXWEEKDAY=FRIDAY`），首期取「生成日 + ≥4 天」后的第一个周五，之后每期 +7 天；每期利息 = 剩余本金 × 年利率 / 52（HALF_UP 2 位），每期本金 = 每期应还 − 利息（末期=剩余本金）；每期计息区间为「还款日 −6 天 ~ 还款日」。幂等：先查 `count`，`t_lpay(loan_app_id, current_period)` 唯一索引兜底。
- **计划表 `t_lpay`**：`status ACTIVE|PARTIAL|INACTIVE`、`current_period/total_period`、`principal_accr/paid`、`interest_accr/paid`、`service_fee_accr/paid`、`default_accr/paid`（罚息）、`damages_accr/paid`、`repayment_amount`、`adjust_amount`、`due_date`、`overdue_status`；`calcRemainAmount()` 为展示口径。
- **还款执行**：`POST /h5/repayment/repay` → `InstallmentRepaymentService.repay(loanAppId, payChannel, amount, source)`：Redis 锁 `repay:installment:{id}` 3s → 缺省金额取当前期剩余 → 写 `t_repayment_record(PROCESSING, feeType=1)` → `PayService.pay` 返回渠道 `payUrl`。
- **成功回调**：`handleWithholdSuccess` 按最早未还期顺序冲抵（先本金后利息），部分还款置 `PARTIAL`，结清置 `INACTIVE`，随后重算订单状态（`calculateOrderStatus`）。
- **逾期**：`sulu-job` 每日刷新 `t_lpay.overdue_status` 与订单 `OVERDUE`；罚息字段 `default_accr/paid`；H5 展示口径 `resolveDisplayAmount`：有逾期且当天为还款日 → 逾期额+当期；否则只显示逾期额。
- **展期**：`t_repayment_record.feeType=2`（展期费），成功后 `InstallmentApplicationService.handleRolloverSuccess` 复制订单为 `OrderType.ROLLOVER` 子单，使用 `t_loan_rollover_risk` 的金额/期数/利率/每期额。
- **手续费/IVA**：`t_repayment_record.fee`（预估手续费）与 `iva`（预估 IVA），实付金额由实体 `getTotalPayAmount() = repayment_amount + fee + iva` 计算（无独立列）；**当前计算逻辑被整体注释，恒为 0**（【事实】，`calculateFeeAndIva` 直接返回 0）。

### 4.9 订单状态机（两套状态，务必区分）

**A. `order_status`（`LoanAppEntity.OrderStatus`，资金/履约）**

| 值 | 枚举 | 含义 | 进入点 |
|---|---|---|---|
| 8 | `PENDING_APPLICATION` | 待申请/待风控出方案 | 建单、风控未出方案 |
| 0 | `NOT_INSTALLMENT` | 非分期（已出方案待签） | 风控出方案、选定方案 |
| 1 | `INSTALLMENT_PENDING_PAYMENT` | 已签约待首付 | `pdfSignUpload`、收银台签署 |
| 2 | `PENDING_DELIVERY_REPAYMENT` | 已首付待交车 | 收银台首付回调、`signContract(分期)` |
| 3 | `REPAYING` | 还款中 | 交车成功 `handleInstallmentSuccess` |
| 4 | `OVERDUE` | 逾期 | 逾期任务 |
| 5 | `COMPLETED` | 已结清 | 末期 `INACTIVE` |
| 6 | `BAD_DEBT` | 坏账 | 车辆已入库且有未结清 |
| 7 | `CANCELLED` | 已取消 | 取消流程 |

**B. `progress_status`（`LoanAppEntity.ProgressStatus`，门店 8 步办理进度，与 order_status 独立）**

| 值 | 枚举 | PC 文案 |
|---|---|---|
| 0 | `PUSHED_FOLYPAY` | 已推送 Foly Pay |
| 1 | `MATERIALS_SUBMITTED` | 客户提交资料 |
| 2 | `FACE_VERIFIED` | 客户人脸核身 |
| 3 | `RISK_REVIEW` | 风控审核通过 |
| 4 | `PLAN_SELECTED` | 客户选定方案 |
| 5 | `CONTRACT_SIGNED` | 电子合同签署 |
| 6 | `WAIT_PICKUP` | 待到店提车 |
| 7 | `PICKUP_DONE` | 提车完成 |

> 进度只增不减（`LoanProgressService.advanceTo` 应保证单调），订单状态可回退（如金额/首付变更后风控重置）。**任何状态改动都必须同时考虑这两条线**，前端 PC 用 `max(progress_status, 流水)` 推导展示（`resolveProgressStatus`）。

### 4.10 账务口径

- 无严格复式记账。系统的「账」由三层构成：
  1. **应收**：`t_lpay`（本金/利息/服务费/罚息 的 accr 与 paid 累计）。
  2. **实收流水**：`t_repayment_record`（含 fee/iva）+ `t_repayment_payment`（渠道尝试）。
  3. **支付单**：`t_pay_order` + `t_pay_order_record`（MUWE 请求/回调原文，`mch_order_no`）。
- 结算/对账：`sulu-admin` finance/report 与 `sulu-job` 对账任务；FOAL 侧每日经营数据 `GET /v1/foal/statistics/daily` 与订单查询 `/v1/foal/order/query` 用于对账。
- **缺口（事实）**：手续费/IVA 恒 0；无科目表/凭证表；退款无独立流程（未见 refund 表与 service）。

---

## 5. 数据模型

### 5.1 Schema 管理现状

- **多套并存**：`sulu-biz/src/main/resources/db/migration/V*.sql`（Flyway 命名）+ 仓库根 `sql/*.sql`（手工执行）+ `sulu-folypay/src/main/resources/db/*.sql`（中文命名脚本，如 `商城项目表修改V1.2.sql`、`商城代客下单source_operator_progress.sql`）。
- 结论：**没有单一可信的 schema 源**。新增字段时需同时检查 Flyway 与手工脚本，部署依赖人工执行【事实】。
- 分国家/平台数据：`sulu-*/src/main/resources/db/migration/*_id|th|mx...` 与多份 `data.sql`（依据目录名与 platform 配置）【推断】。

### 5.2 表清单（商城相关，按域）

| 域 | 表 | 说明/关键列 |
|---|---|---|
| 客户/账号 | `t_customer`、`t_customer_bank_card`、`t_customer_bank_bind` | 银行卡：`customer_id`+`card_number` 唯一，`card_type`、`validity_time`；绑卡：`bind_status`、代扣协议号、绑定渠道。 |
| 门店/商户 | `mgmt_store`、`mgmt_store_staff`、`mgmt_store_staff_relation` | 门店地址/联系人/状态/经销商/审核信息。 |
| 商品/车型 | `wms_product`、`wms_product_category` | `ProductNo`/`skuno`/`BrandId`/`CategoryId`/`IsShelved`/`ProductType`。 |
| 订单/申请 | `t_loan_app` | 见 §5.3；`apply_no`、`channel_order_no`（FOAL 订单号）、`channel_pay_order_id`、`source`、`operator_id`、`store_id`、`product_id`、`product_unique_no`、`down_payment`、`installment_period_amount`、`progress_status`、`effective_time`。 |
| 申请快照 | `cashier_installment_apply`（`t_cashier_installment_apply`【推断表名】） | 首步提交的完整 `InstallmentApplyRequest` JSON，风控重放依赖它。 |
| 风控 | `t_loan_installment_risk`、`t_loan_installment_risk_plan`（方案明细）、`t_loan_rollover_risk`、`t_risk_control_order`、`t_installment_plan_config`、`t_alternative_installment` | `t_risk_control_order.order_no` 唯一，`risk_status/machine_status/manual_status`。 |
| 合同 | `t_contract_loan_rel` | `contract_type`、`sign_status`、`contract_file_path`。 |
| 还款 | `t_lpay`、`t_repayment_record`、`t_repayment_payment` | 见 §4.8。 |
| 支付 | `t_pay_order`、`t_pay_order_record` | `(request_source, request_id)` 唯一；`mch_order_no` 为渠道单号。 |
| 通知/集成 | `t_webhook_message`、`t_webhook_failure_record`、`t_foal_create_order_log`、`t_sms` | webhook：`event_id`+`event_type` 唯一，失败重试表。 |
| 车辆状态 | `t_vehicle_state_transition` | 车辆状态流转记录。 |

### 5.3 `t_loan_app` 关键字段（订单与申请一体）

- 标识：`id`、`apply_no`、`channel_order_no`、`channel_pay_order_id`、`channel_source`、`source`、`order_type`（`INSTALLMENT|ROLLOVER`）
- 金额：`amount`、`down_payment`、`down_payment_amount`、`installment_period_amount`、`service_fee`、`interest_rate`、`period`、`period_unit`、`repayment_type`、`overdue_rate`、`grace_period_days`
- 状态：`order_status`、`sub_order_status`、`progress_status`、`product_status`（`NORMAL|WAREHOUSED`）、`rollover_status`
- 归属：`customer_id`、`store_id`、`operator_id`、`dealer_id`、`joint_loan_flag`、`allocate_ratio`、`foal_service_fee_rate`
- 时间：`create_time`、`effective_time`（风控重放 TTL）、`issue_date`（放款/交车时间）、`clear_date`
- 历史遗留：大量现金贷字段（`loan_list_id`、`harvest_info_valid`、`collector_id`、`reject_type`）仍复用。

### 5.4 金额约定

- Java 侧统一 `BigDecimal`，DB `numeric`；展示 2 位小数，`ROUND_HALF_UP`。
- 币种固定 MXN（无 currency 字段；多国家靠部署隔离）【推断】。
- 合同金额大写：`FolyPayContractService.montoEnLetras`（墨西哥比索西语大写）。
- 支付网关金额单位为分（`amount × 100`）。

---

## 6. 关键调用链路（时序）

### 6.1 PC 代客下单

```
Folypay.pc /order/new/product
  → POST /pc/auth/get-vehicle-real-time-info → FoalCarHttpClient.getCarList → FOAL /v1/product/list
  → POST /pc/mall/order/create
      MallOrderController → MallOrderService.create
        → mgmt_store / wms_product 校验
        → FOAL /v1/foal/order/create（t_foal_create_order_log）
        → t_customer + 账号（ensureAccountForOrder）
        → FolyPayLoanAppService.createCashierLoanApp → t_loan_app(order_status=8, progress=0)
        → LoanProgressService.recordInitialPushed
```

### 6.2 H5 风控 → 方案 → 合同 → 首付

```
H5 /fill-materials → /cashier/app/submit-materials（进度 1）
   → /h5/liveness/* 、/h5/ocr/*（进度 2）
   → /cashier/risk/evaluatev2 → doAssess → RiskEngineClient.assess（外部风控）
        成功：t_loan_installment_risk（+方案明细），order_status=0
        失败：order_status=8，RiskRetryScheduler 5 分钟重放（effective_time TTL）
   → /cashier/risk/returnoption（选方案）→ 回写 t_loan_app，进度 4，风控 confirmPlan
   → /h5/folypay-contract/installment-contract-image（生成/取 PDF）
   → /h5/folypay-contract/sign/contract（H5：直接置 SIGNED，order_status=2，进度 5→6，FOAL webhook）
   → 首付回调 /notify/cashier/down-payment（收银台渠道）；商城渠道由 FOAL 侧推进
```

### 6.3 提车核销

```
PC /pickup → /pc/file/confirm-delivery、/pc/file/loan-image-url、/pc/file/vin-image-vin
  → POST /pc/mall/order/delivery
      MallOrderService.deliver
        → 校验 order_status=2、图片 7 类、VIN
        → FOAL /v1/foal/finance/device/control（响铃验在线）
        → FOAL /v1/foal/order/delivery（code=0）
        → syncProductFromDeliveryResponse
        → InstallmentApplicationService.handleInstallmentSuccess
             → InstallmentLpayService.initInstallmentRepaymentPlan → t_lpay
             → order_status=REPAYING、issue_date
        → progress=7，FOAL webhook vehicle.delivered
```

### 6.4 还款

```
H5 /repayment-plan → GET /h5/repayment-plans/list → InstallmentLpayService 组装
H5 立即还款 → POST /h5/repayment/repay
   → InstallmentRepaymentService.repay
        Redis 锁 → t_repayment_record(PROCESSING)
        → PayService.pay → MuweOxxoPayHandler / MuweKushkiPayHandler / MuweBanortePayHandler
        → 返回 payUrl / OXXO reference
   → 渠道回调 POST /notify/pay/callback/muwe
        → InstallmentPayCallbackService → handleWithholdSuccess
             → 冲抵 t_lpay（本金→利息）→ PARTIAL/INACTIVE
             → calculateOrderStatus → REPAYING/OVERDUE/COMPLETED
```

### 6.5 逾期与批扣（`sulu-job`）

```
OverdueStatusChangeJob → StatusChangeJobService.updateLoanAppAndLPayToOverdue
   → t_lpay.overdue_status=true、t_loan_app.order_status=OVERDUE
InstallmentPayResultJob → InstallmentPayResultJobService（查渠道支付结果，补单）
批扣任务 → t_repayment_record(AUTO_DEDUCTION)
```

---

## 7. 外部集成

### 7.1 FOAL（车源/交付平台）— 最核心外部依赖

- 客户端：`sulu-biz/.../foal/client/FoalCarHttpClient`（签名 `X-Client-Id/X-Timestamp/X-Nonce/X-Signature`，`FoalCarApiSignUtil`）。
- 接口：`/v1/foal/order/create`、`/v1/foal/order/delivery`、`/v1/foal/order/query`、`/v1/product/list`、`/v1/store/list`、`/v1/distributor/list`、`/v1/foal/finance/moto/{vin}`、`/v1/foal/finance/device/control`（+ `/secure/apply|execute`）、`/v1/foal/staff/login`、`/v1/foal/statistics/daily`、`/v1/foal/oauth2/authorize`、`/v1/foal/oauth2/code/exchange`。
- 回调方向：FOAL → FP 的 webhook 入口 `POST /notify/foal`、`/notify/cashier/foal-event`；FP → FOAL 的事件 `contract.sign`、`vehicle.delivered`、`dealer.ratio`（`WebhookToFoalService`，经 `t_webhook_message` 落库重试）。
- 注意：各接口成功码不统一（下单/交车 `code=0`，查询订单 `code=1`），代码里已有注释踩坑记录。

### 7.2 风控引擎（外部）

- 地址/凭证：`risk.engine.base-url`、`risk.engine.app-key`、`risk.engine.app-secret`。
- 接口：`POST /api/v1/risk/assessment`（JSON body）、`POST /api/v1/risk/plan/confirm?applyNo&periods&downPayment`。
- 签名：`RiskSignUtil`（HMAC-SHA256，原文 `appKey + timestamp + nonce + bodyJson`，小写 hex；`App-Key/Timestamp/Nonce/Sign` 头；confirm 时 body 为空串）。

### 7.3 实名校验

| 供应商 | 用途 | 入口 | 配置 |
|---|---|---|---|
| Kynect | 证件 OCR、活体、人脸比对 | `/h5/ocr/*`、`/h5/kynect/*` | `sulu/biz/biz.properties` |
| 易联捷 yljz | OCR、活体（备选） | `/h5/ocr/yljz/*`、`/h5/liveness/yljz/*` | 同上 |
| UnifiedLiveness | 统一活体入口，路由到上述供应商 | `/h5/liveness/detect|result` | — |
| AdvanceAI | 信用分/多平台检测（存量风控资产） | `t_advanceai_credit_score` 等 | `sql/create_advanceai_*.sql` |

### 7.4 支付

- 网关：MUWE（`PayProviderEnum.MUWE`），商户 `100000`。
- 方式：`OXXO`（现金，`/api/unified/collection/create`，返回 reference/barcode）、`KUSHKI`（卡，`/api/card/pay`）、`BANORTE`（卡）。
- 回调：`/notify/pay/callback/muwe`（`PayService` 校验签名、金额、状态后幂等更新）。
- 配置：`sulu/biz/biz.properties` 中 `pay.*`（`app-id`、`key`、`callback-url` 等）。

### 7.5 基础设施

| 能力 | 实现 |
|---|---|
| 对象存储 | 阿里云 OSS（`FileService`，上传/下载 base64/签名 URL） |
| 短信 | 253 短信网关（`/api/send-sms`、`FpSmsCodeService`，`app.environment` 区分真实发送） |
| Webhook 可靠投递 | `t_webhook_message`（`event_id+event_type` 唯一）+ `t_webhook_failure_record` 重试 |
| 缓存/锁 | Redis（token、还款锁、幂等） |
| 鉴权 | 自研 token（H5/PC 各自 token）；`FolypayApiAuthInterceptor` 校验 `App-Key/Timestamp/Nonce/Sign`，`@NoFolypayAuth` 白名单 |

---

## 8. 前端地图与 API 对照

### 8.1 H5（`Folypay.html`）

- 路由（`src/router/index.js`）：`/`（重定向 `/home`）、`/official`（落地官网，重定向 `/`）、`/login`、`/login/verify-code`、`/login/set-password`、`/login/forgot-password`、`/login/change-password`、`/home`、`/mall`、`/mall/confirm`、`/checkout`、`/fill-materials`、`/risk-result`、`/installment-info`、`/bankcard-verify`、`/contract-sign`、`/success`、`/my-installment`、`/order-detail`、`/repayment-plan`、`/mine`、`/mine/contracts`、`/mine/referral`、`/mine/coupons`、`/mine/language`、`/mine/support`、`/mine/doc`。
- 请求层 `src/utils/request.js`：`VITE_APP_BASE_API=/api`，自动带 `X-AUTH-TOKEN`/`AUTH_TOKEN`/`Authorization`。
- 主要 API（`src/services/services.js`）：`/fp/mall/products`、`/fp/mall/store/nearby`、`/fp/mall/order/create`、`/cashier/app/submit-materials`、`/cashier/risk/evaluatev2`、`/cashier/risk/result`、`/cashier/risk/returnoption`、`/cashier/order/detail`、`/h5/folypay-contract/*`、`/h5/repayment-plans/list`、`/h5/repayment/repay`、`/h5/repayment/pay-channels`、`/h5/bankCardVerification/*`、`/h5/liveness/*`、`/h5/ocr/*`、`/h5/order/*`、`/user/info/*`。
- 环境：`.env.development|production|official`；`VITE_LANDING_AS_ROOT=true` 时根路径渲染官网页（`build:official`）。

### 8.2 PC 门店端（`Folypay.pc`）

- 路由：`/login`、`/dashboard`、`/order/new/product`、`/order/new/mobile`、`/order/:applyNo/waiting`、`/orders`、`/order/:applyNo`、`/pickup`、`/order/:applyNo/done`、`/order/:applyNo/vin`、`/upload-url`。
- 代理：`/api → :8990`（`sulu-mall`），`/fp-api → :8880`（`sulu-folypay`，用于 `app-version` 等）。
- Token：`localStorage.fp_pc_token` → `X-AUTH-TOKEN`。
- API（`src/api/pc.js`）：`/pc/auth/login|validate|refresh|logout|saveSelectStore|get-today-overview|get-order-detail|get-vehicle-real-time-info`、`/pc/mall/order/create|delivery|emergency-contact/add`、`/pc/mall/store/nearby`、`/pc/file/upload-url|upload-url/reissue|ticket/exchange|ticket/status|upload|save-image|loan-image-url|vin-image-vin|confirm-delivery`。
- 进度展示：`PROGRESS_LABEL` 与 `buildProgressTimeline`（8 节点，取 `max(progressStatus, 流水 orderStatus)`）。

### 8.3 运营后台（`Folypay.python`）

- ant-design-pro 多国家版本，`build:{id,th,in,vi,ph,my,mx,pk}`；API 基址 `src/config.js` → `http://112.13.90.15:8889`（`sulu-admin`）。
- 菜单（`src/common/menu.js`）：Application Management（审核案件、分案、信用配置、风控白名单、跳过人脸）、Customer Management、Order Management（订单/还款/结算/坏账）、Finance Management（存款/余额）、Collection Management（催收）、Store Management（门店/经销商联合贷）、报表与导出、验证码管理。
- 与商城新流程的重叠度低：多为存量现金贷运营能力，商城订单在其中的入口以「订单/还款/展期」为主【推断】。

### 8.4 Android（`FolyPay.App`）

- 仅 Gradle 骨架 + 基础 Activity（`applicationId net.coding.android_demo`），无业务网络层与页面，**判断为演示/废弃工程**（【推断】）。

---

## 9. 鉴权与跨端约定

| 端 | 方案 |
|---|---|
| H5 | 自研 token（`FpAuthService`），`X-AUTH-TOKEN`/`Authorization: Bearer`；`FpAuthController /fp/auth/*` 提供短信登录、密码登录、刷新、校验、登出、OAuth2（FOAL 授权）、`app-version`。 |
| PC | JWT（subject=staffNo）+ Redis 白名单，1 天有效期，单点登录语义（`PcStaffTokenService`）；`X-AUTH-TOKEN`/`token`/`Authorization` 三种头均支持。 |
| 服务间 | `FolypayApiAuthInterceptor`：`App-Key/Timestamp/Nonce/Sign`（`FolypaySignUtil`），`@NoFolypayAuth` 白名单（H5 的 shop/cashier 接口大量使用）。 |
| FOAL → FP | webhook 签名/白名单（`/notify/**`）；`WebhookService` 落库去重。 |
| 风控 → FP | `/api/riskEngine/*` 走 App-Key 签名。 |
| 响应体 | `ResponseBody{code, message, data}`，`code=0` 成功；PC 前端 `requestBody` 以 `code===0` 判定。 |

---

## 10. 已确认问题、风险与技术债

| 级别 | 问题 | 证据/影响 |
|---|---|---|
| 高 | **两套状态机易失配**：`order_status` 与 `progress_status` 由不同代码路径推进，`signContract` 一次跳 `CONTRACT_SIGNED→WAIT_PICKUP`，而 `pdfSignUpload` 只到 `CONTRACT_SIGNED`；首付回调要求 `INSTALLMENT_PENDING_PAYMENT`，但商城分期签署后直接 `PENDING_DELIVERY_REPAYMENT`。 | `FolyPayContractService:433-508/622-698`、`CashierNotifyService:31`。收银台渠道与商城渠道必须区分，否则回调抛「订单状态不符」。 |
| 高 | **手续费/IVA 恒为 0**：`InstallmentRepaymentService.calculateFeeAndIva` 被注释。 | 所有还款流水 `fee=iva=0`，账务口径与合同展示可能不一致。 |
| 高 | **FOAL 成功码不统一**且曾有 bug（交车成功码误写 1，导致不生成还款计划）。 | `FoalCarHttpClient:45-56` 注释已记录。 |
| 中 | **仓库内明文凭证**（DB、OSS、FOAL client-secret、短信、支付 key 等）。 | `sulu/biz/biz.properties`、`application.properties`。 |
| 中 | **端口不一致**：`sulu-mall` `server.port=8990`，docker-compose 映射 8890。 | `docker-compose.yml` vs `sulu-mall/src/main/resources/application.properties`。 |
| 中 | **Schema 无单一来源**：Flyway + 根 `sql/` + 模块中文 SQL 并存，部署靠人工执行。 | `sulu-biz/src/main/resources/db/migration`、`sql/`、`sulu-folypay/src/main/resources/db`。 |
| 中 | **测试/调试痕迹残留**：`System.out.println` 打印签约请求、`loanAppId==100555` 硬编码跳检、`TEST` VIN mock。 | `FolyPayContractController:80-84`、`FoalCarHttpClient:424`。 |
| 中 | **Kushki 无独立配置**，与 OXXO/Banorte 共用 MUWE；`PayMethodEnum.KUSHKI` 走 `/api/card/pay`。 | 【推断】新增/切换渠道需确认 MUWE 侧是否已开通。 |
| 低 | 收银台接口与商城接口语义重叠（`/cashier/*` 同时服务 H5 与门店），命名历史包袱重。 | `CashierApiController` 2100+ 行。 |
| 低 | `sulu-folypay` 与 `sulu-mall` 共享 DB，跨服务直接读写同表，边界模糊。 | 两个服务都注入 `LoanAppMapper`。 |
| 低 | 部分接口 `@NoFolypayAuth` + 手工 token 解析，鉴权策略分散。 | `CashierApiController.order/list|detail`。 |

---

## 11. 改动指引（需求 → 落点）

| 需求类型 | 先看 | 通常要改 |
|---|---|---|
| H5 页面/交互 | `Folypay.html/src/views/*`、`router/index.js`、`services/services.js` | 视图 + service；新接口需同步 §12 |
| PC 门店流程 | `Folypay.pc/src/views/*`、`api/pc.js` | 同上；跨域走 `/fp-api` |
| 新增/调整 H5 接口 | `sulu-folypay/.../mall/MallAppController`、`api/installment/controller/CashierApiController` | Controller + 复用 `sulu-biz` service |
| 新增/调整 PC 接口 | `sulu-mall/.../pc/controller/*` | 参数校验 → `MallOrderService`/`PcLoginService` |
| 订单状态/进度 | `LoanAppEntity.OrderStatus/ProgressStatus`、`LoanProgressService`、`InstallmentApplicationService.calculateOrderStatus` | 状态迁移点必须同时改：建单、选方案、签约、首付回调、交车、还款、逾期 |
| 分期方案/定价 | `t_installment_plan_config`、`InstallmentPlanBuilder`、风控引擎方案 | 本地配置 + 风控侧配置双改 |
| 风控规则/阈值 | 外部风控引擎；本仓只改 `RiskEngineClient`/`doAssess`/重试 | `RiskRetryScheduler`、`effective_time` |
| 合同模板/字段 | `templates/contract/*.html`、`FolyPayContractService` | 模板 + 填充逻辑 + PDF 生成 |
| 还款计划算法 | `InstallmentLpayService.initInstallmentRepaymentPlan`、`getCurrentRepaymentPlan` | 注意 `t_lpay` 唯一索引与历史数据重算 |
| 还款/支付渠道 | `PayMethodEnum`、`PayProviderEnum`、`sulu-biz/pay/*/handler`、`biz.properties pay.*` | 新增 handler + 配置 + 回调路由 + H5 `pay-channels` |
| 手续费/IVA | `InstallmentRepaymentService.calculateFeeAndIva`（当前被注释） | 恢复计算 + `t_repayment_record` 字段 + 对账口径 |
| 交车/提车核销 | `MallOrderService.deliver`、`FoalCarHttpClient.deliverOrder`、`PcFileOperateController` | 图片类型、车机检测、FOAL 回执字段 |
| 对账/报表 | `sulu-job` 对账任务、`sulu-admin/report`、FOAL `/v1/foal/statistics/daily` | — |
| 新增国家/品牌 | 多平台构建脚本 + `platform` 配置 + 商户/渠道配置 | 注意所有硬编码 MXN/西语合同模板 |

---

## 12. 待确认清单（推断项）

1. 风控引擎归属：是同一套 `sulu-risk` 的独立部署，还是第三方系统？(`risk.engine.base-url=121.196.146.144:8881` 与 `sulu-risk` 端口 8891 不同)
2. `sulu-rest` / `sulu-harvester` / `sulu-len` / `sulu-siren` 是否仍承载线上流量（商城链路未依赖）。
3. 商城渠道首付的最终状态推进方：FOAL 收款后由谁调 `/notify/cashier/foal-event`、是否要求 `INSTALLMENT_PENDING_PAYMENT`。
4. `t_cashier_installment_apply` 真实表名（Mapper 注解未逐条核对）。
5. Kushki 是否已在 MUWE 侧开通，是否需要独立密钥。
6. `FolyPay.App` 是否为废弃工程。
7. 多国家（th/in/vi/ph/my/id/pk）是否共用同一套商城表与同一套部署。

---

## 附录 A：接口全量清单

完整端点（含文件与行号）见 skill `folypay-api-map` 的 `references/endpoints.md`。

## 附录 B：表字典

完整表清单与字段见 skill `folypay-data-model` 的 `references/table-dictionary.md`。
