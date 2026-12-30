# 外部接口与配置矩阵

## 使用规则

本矩阵按“供应商 + 接口操作”登记，不以供应商名称或旧目录代替具体操作。配置值、凭证和完整敏感报文不得写入本文；需要引用时只记录配置键、环境变量名和脱敏证据标识。

迁移分类：

- `ACTIVE`：目标墨西哥业务现行需要，且已有部署配置或运维确认；只有具备真实环境证据的条目才可使用此状态。
- `OPTIONAL`：为目标功能保留的可选兼容能力，默认不启用，不改变既有主链路。
- `ARCHIVE`：明确不属于目标范围的历史、一次性修复或非目标国家能力，不生成运行配置。
- `UNKNOWN`：代码存在但缺少部署或启用证据；必须记录待补充证据，不得直接进入生产配置。

`ACTIVE` 不能仅凭源码、默认地址或配置项存在判定。沙箱联通、生产可用和回滚验证分别记录，任何一层未验证都不得用代码存在代替。

## 字段说明

| 字段 | 填写要求 |
|---|---|
| 供应商 / 地区 | 外部系统或供应商名称，以及适用国家或地区 |
| 业务能力 / 操作 | 具体业务语义和单一操作，例如创建订单、查询订单或支付结果通知 |
| 旧调用证据 | 旧宿主、调用类、方法或配置文件的仓库相对路径 |
| 旧配置键 | 旧系统实际读取的属性名；多个键用逗号分隔，不记录属性值 |
| 分类 | `ACTIVE`、`OPTIONAL`、`ARCHIVE` 或 `UNKNOWN` |
| 目标归属 | 目标业务模块与 Nacos 配置文件 |
| 目标配置 / 环境变量 | 目标配置前缀或完整键，以及对应环境变量名；无实际调用方时标注“后续变更” |
| 鉴权 / 协议 | 鉴权方式、签名原文、编码、协议版本及关键兼容要求 |
| 回调 / 分流 | 回调相对路径、归属键、独立商户或共享入口分流策略 |
| 调用与恢复 | 连接/读取超时、重试边界、幂等键、状态查询和补偿责任 |
| 数据与审计 | 传输或回调中的敏感数据类型、授权要求、日志和审计约束 |
| 验证 / 后续 | 离线测试、沙箱、生产及回滚证据；未实现时指向后续变更 |

## 接口条目

以下条目按业务域分组维护。表内“待环境确认”表示必须取得环境覆盖、部署配置或运维确认，不表示可以默认启用。同组条目继承组前声明的目标归属、配置前缀、环境变量、数据约束和后续变更；表内继续列出操作级差异。

### FOAL / 墨西哥

- 旧证据根目录：`Folypay/Folypay.Server/sulu/`；主要调用类为 `sulu-biz/src/main/java/com/sulu/biz/foal/client/FoalCarHttpClient.java`，配置类为 `sulu-biz/src/main/java/com/sulu/biz/foal/config/FoalCarApiConfig.java`。
- 旧配置：`foal.car.api.base-url/client-id/client-secret/oauth2-client-id/oauth2-client-secret/connect-timeout/read-timeout/create-order-mock/create-order-path/query-order-path`。
- 目标归属：`folypay-mall` 的 `integration.foal` 包 + `script/config/nacos/folypay-mall.yml`；前缀 `mall.integration.foal.*`。`FOAL_ENABLED`、`FOAL_NEW_ORDERS_ENABLED` 默认关闭；`FOAL_CONFIG_VERSION` 标识成组发布/回滚，地址、普通/OAuth 凭证、全部路径、超时、回调密钥和时区分别由 `FOAL_*` 环境变量注入，无旧地址或凭证默认值。
- 分类仍为 `OPTIONAL`：当前只有离线协议与故障验证，沙箱、生产、真实回调和配置回滚均待 `verify-migrated-business-environments` 验收，不得标为 `ACTIVE`。`FOAL_NEW_ORDERS_ENABLED=false` 只关闭新单，在途查单、Outbox 和对账继续；生产/ `production` 禁止 `FOAL_CREATE_ORDER_MOCK=true`，地址、凭证、路径或时区不完整时服务拒绝启动。
- 普通/OAuth 出站签名原文为 `clientId|timestamp|nonce|METHOD|path|clientSecret`，HMAC-SHA256 密钥为对应 clientSecret；入站为 `channelCode LF apiKey LF timestamp LF nonce LF SHA256(rawBody)`。敏感请求/事件/Outbox 报文字段加密保存，日志仅记录操作、trace/request、attempt、耗时、结果和恢复类别，不记录密码、token、密钥、完整 VIN/手机号或报文。
- 2026-12-28 代客下单扩展：门店车型目录读取已同步 FOAL 商品投影（不返回库存）；代客订单在客户认领后以原门店稳定请求号延迟创建 FOAL 单，客户姓名缺失时以规范化手机号作为 `userName` 占位值且不伪造姓名；提车核销时先用本次手工录入 VIN 调用车辆信息查询，通过后回写订单 VIN、锁定证据并沿用既有交车/用信链路。VIN OCR 未接入（当前手工输入/修改）。FOAL 占位建单策略、受控附件短时 URL 与真实沙箱/真机验收仍未完成，详见 `docs/integration/store-assisted-order.md`。

| 操作 | 旧调用证据 | 目标实现、协议与恢复 | 离线验证 / 环境状态 |
|---|---|---|---|
| 商品列表同步 | `FoalCarHttpClient#getCarList`，`/v1/product/list` | `FoalMasterDataSyncService` + `foalMasterDataSyncJob`；分页/时间窗、多实例锁、外部映射、断点页与一致版本分离 | `FoalMasterDataSyncServiceTest` 覆盖部分页失败、重复同步、时点/非实时缓存；门店目录投影由 `StoreCatalogServiceTest` 覆盖（配置/配色/含税价/最低首付/快照时间，无库存；FOAL 关闭回退本地在售商品）；沙箱待验证 |
| 门店列表同步 | `FoalCarHttpClient#getStoreList`，`/v1/store/list` | 同上；`STORE` 外部标识可映射内部门店，缓存只代表最后成功时点 | 同上；真实门店映射与沙箱待验证 |
| 经销商列表同步 | `FoalCarHttpClient#getDistributorList`，`/v1/distributor/list` | 同上；保留 `DISTRIBUTOR` 分页和地区原始加密映射 | 同上；沙箱待验证 |
| 员工登录 | `FoalCarHttpClient#staffLogin`，`/v1/foal/staff/login` | `FoalStoreChannelAdapter` 实现 `StoreChannelAdapter`，外部员工/门店须映射已启用内部 ID，token 不进入门店会话 | `FoalClientContractTest` 覆盖凭证失败、token 过期和脱敏日志；真实登录待沙箱 |
| 创建订单 | `FoalCarHttpClient#createOrder`，路径取 `create-order-path` | `FoalChannelService`：本地下单事务内先保存原始请求事实，提交后才派发；超时或未派发请求由原 requestId 查单/派发，成功回包缺失或不匹配请求号时绝不记成功 | `FoalChannelServiceTest` 覆盖未派发悬挂恢复、重复请求、超时、成功本地失败和错单拒绝；代客订单在认领事务内持久化请求事实后提交派发，原门店请求号恢复不重复建单（`StoreAssistedClaimServiceTest`、`StoreAssistedLifecycleH2Test`）；真实 FOAL 是否接受手机号占位 `userName`/延迟建单待沙箱确认 |
| 查询订单 | `FoalCarHttpClient#queryOrder`，路径取 `query-order-path` | `foalChannelRecoveryJob` 有预算查单并逐条隔离异常；不重新创建订单、不扣库存、不直接触发授信 | `FoalChannelServiceTest` 覆盖原请求号查单和部分失败隔离；真实 `RequestId` 查询支持待沙箱确认 |
| 确认交车 | `FoalCarHttpClient#deliverOrder`，`/v1/foal/order/delivery` | `FoalStoreChannelAdapter` 在本地交付事务内保存待派发请求，提交后使用同一 `deliveryRequestId`；先核对 FOAL 回包订单号、请求号和 VIN，取得确定成功才触发同一用信，未知只查单 | `FoalChannelServiceTest`、`StoreDeliveryOfflineFaultH2Test` 覆盖重复、超时、非终态查单恢复和事务后提交；代客订单在提车确认时写回手工 VIN 并锁定证据后沿用同一交付/用信链路（`StoreAssistedLifecycleH2Test`）；FOAL 证据附件只传受控引用，真实 FOAL 是否接受短时受控 URL 待沙箱确认 |
| 车辆信息查询 | `FoalCarHttpClient#getCarInfo`，`/v1/foal/finance/moto/{VIN}` | `FoalClient#vehicle` 在 `precheck` 和最终交付前核对 VIN、车型（订单 SKU 映射）与外部订单归属；不匹配不修改车辆信息 | `FoalChannelServiceTest`、`MallFoalDeliveryFactHandlerTest` 覆盖 VIN/车型/订单归属不匹配和证据锁定门禁；代客提车按本次手输 VIN 校验，失败返回可区分错误并允许修改 VIN 后原请求号重试（`StorePickupServiceTest`、`StoreAssistedLifecycleH2Test`）；VIN OCR 未接入，当前为编辑输入；沙箱待验证 |
| 车辆在线检测/控制 | `FoalCarHttpClient#ensureDeviceOnline`，`/v1/foal/finance/device/control` | 本变更未实现设备控制，不开放配置路径或回调 | 另行锁车变更；不得因交车适配存在而声明已迁移 |
| 安全控制申请 | `FoalCarHttpClient#secureApply`，`/v1/foal/finance/device/control/secure/apply` | 未实现 | 另行锁车变更 |
| 安全控制执行 | `FoalCarHttpClient#secureExecute`，`/v1/foal/finance/device/control/secure/execute` | 未实现 | 另行锁车变更 |
| 每日统计与对账 | `FoalCarHttpClient#getDailyStatistics`，`/v1/foal/statistics/daily` | `FoalReconcileService` + `foalDailyReconcileJob` 按业务日/时区核对商品、订单、交付和统计；证据不完整只转人工，统计不改交易 | `FoalReconcileServiceTest` 覆盖已交付未确认、口径差异、恢复门禁和人工不重复用信；沙箱待验证 |
| OAuth2 创建授权 | `FoalCarHttpClient#oauth2Authorize`，`/v1/foal/oauth2/authorize` | `FoalClient#oauthAuthorize` 使用独立 OAuth Client，state/code 不落日志 | `FoalClientContractTest` 合成契约；Deep Link 与真机仍属 H5 环境验收 |
| OAuth2 授权码换用户 | `FoalCarHttpClient#oauth2ExchangeCode`，`/v1/foal/oauth2/code/exchange` | `FoalClient#oauthExchange`；一次性 code 只由服务端使用 | 合成契约已覆盖；真机/时序待环境验收 |
| 签约完成 `PAY_DONE` 出站通知 | `FoalCheckoutNotifyClient#notifyPayDone`、`FoalCheckoutContractNotifyService` | `FoalOutboxService` 以 `FOAL:CONTRACT_SIGNED:orderNo:requestId` 持久化；FOAL 渠道订单授信通过回写在本地事务内入队，路径由 `FOAL_CONTRACT_NOTIFY_PATH` 注入 | `FoalOutboxServiceTest`、`RemoteMallServiceImplTest` 覆盖业务入队、稳定 eventId、失败重试和恢复；真实接收方待沙箱 |
| `vehicle.delivered` 出站通知 | `WebhookToFoalService`、`WebhookHttpClient` | `FoalOutboxService` 以 `FOAL:VEHICLE_DELIVERED:orderNo:deliveryRequestId` 持久化；FOAL 交车确认后在本地状态事务内入队并重试，字段加密、日志脱敏 | `FoalOutboxServiceTest`、`StoreDeliveryOfflineFaultH2Test` 覆盖业务入队和重试；真实接收方待沙箱 |
| FOAL 渠道订单查询入站 | `FoalChannelOrderController`、`FoalChannelAuthService` | 本变更没有实际查询处理方，未新增该白名单或路由 | 不提前开放；后续确有处理方再实现并测试 |
| FOAL 车辆事件入站 | `FoalNotifyService` | 唯一回调：Gateway `/mall/integration/foal/events` → mall `/integration/foal/events`；原始 body HMAC、请求与事件时间窗、nonce/eventId 唯一约束、NEW/LEGACY/UNKNOWN 分流、乱序不倒退；合法交付在同一事务完成本地渠道请求并再次核对锁定证据 | `FoalInboundEventServiceTest`、`FoalCallbackRouteContractTest`、`MallFoalDeliveryFactHandlerTest` 覆盖签名/重放/时间窗/归属/路由及证据门禁；共享入口真实分流待环境验收 |

### 外部 RiskEngine / 墨西哥分期

- 旧证据：`Folypay/Folypay.Server/sulu/sulu-folypay/src/main/java/com/sulu/folypay/client/RiskEngineClient.java`、`sulu-folypay/src/main/java/com/sulu/folypay/util/RiskSignUtil.java`；默认配置同时出现在 `sulu-folypay` 与 `sulu-biz`，说明存在重复配置。
- 旧配置：`risk.engine.base-url/app-key/app-secret`。
- 目标归属：`folypay-risk` + `script/config/nacos/folypay-risk.yml`；预留 `risk.integration.risk-engine.*` 与 `RISK_ENGINE_BASE_URL`、`RISK_ENGINE_APP_KEY`、`RISK_ENGINE_APP_SECRET`、超时变量。当前 `credit` 仍只通过 `RiskService` + Dubbo 调用内部 `risk`，不得新增 `risk.engine.*` 到 credit。
- 分类为 `OPTIONAL`：只有后续选择该外部引擎时才实现适配器。签名须保持供应商规定的 appKey、秒级 timestamp、nonce、body 原文和 secret 组合；JSON 数值禁止科学计数法漂移。客户证件、地址、联系人、设备和行为数据须有授权且不得记录完整报文。

| 操作 | 旧调用证据 | 协议、回调与恢复差异 | 验证 / 后续 |
|---|---|---|---|
| 分期风险评估 | `RiskEngineClient#assess`，`/api/v1/risk/assessment` | 以申请号/合作方请求号幂等；技术失败保持可恢复状态，不能映射为通过或最终拒绝 | 后续外部风控适配变更；需签名、超时和结果映射契约测试 |
| 分期方案确认 | `RiskEngineClient#confirmPlan`，`/api/v1/risk/plan/confirm` | query 参数参与业务但签名的 body 为空串；以 applyNo 和选定方案幂等，不重复确认 | 后续外部风控适配变更；需重复方案和异常测试 |

### Cashier / 收银台与支付通知

- 旧证据根目录：`Folypay/Folypay.Server/sulu/`；`sulu-folypay/.../auth/CashierApiAuthInterceptor.java`、`sulu-biz/.../utils/CallbackSender.java`、`sulu-folypay/.../order/service/CustomerOrderService.java`、`sulu-folypay/.../contract/service/FolyPayContractService.java`。
- 旧配置：`cashier.api.secret/auth.enabled`、`webhook.clients.cashier.url/platform-code/app-secret`、`webhook.clients.paidSummary.url`。
- 目标归属：`folypay-credit` + `script/config/nacos/folypay-credit.yml`。旧预留键 `credit.integration.cashier.*` / `CASHIER_*` 已由本期 `credit.payment.cashier.*` / `CREDIT_PAYMENT_CASHIER_*` 替代，不自动回退旧配置。
- 分类为 `UNKNOWN`：需确认目标实际收银台供应商、商户号、回调版本及生产启用状态。签名原文为 `platformCode + LF + apiKey + LF + timestamp + LF + nonce + LF + SHA256(body 原文)`，再做 HMAC-SHA256；必须保留原始 body、时间戳窗口和 nonce 防重，不能重新序列化后验签。
- 2026-12-20 离线实现：归属改为 `credit.payment.*`（`cashier` 适配器为 `credit.payment.cashier.*`），环境变量见 `CREDIT_PAYMENT_*`。`CashierPaymentChannelGateway` 实现创建、支付指令、原单查单和每日对账快照读取；`CashierCallbackVerifier` 对原始字节验签并校验时间窗、nonce、商户、版本；事件先加密持久化再恢复。配置默认关闭，`provider=mock` 仅非生产且需 `credit.payment.mock.enabled=true`，生产启动校验拒绝 Mock/SIM。**业务尚未确认具体墨西哥供应商、独立商户、回调版本及财务/运营对账 SLA 审批，因此仍为 `UNKNOWN`，不标为 `ACTIVE`，也未执行沙箱/生产验收。**

| 操作 | 旧调用证据 | 协议、回调与恢复差异 | 验证 / 后续 |
|---|---|---|---|
| 收银台支付单创建/支付页/SPEI/OXXO指令 | `PaymentService`、旧收银台调用点 | `CashierPaymentChannelGateway#create/instruction` + `CashierPaymentClient`；请求号固定支付单号，金额用十进制原文，超时/5xx/未知映射 `UNKNOWN`；返回受理不记资金成功 | `CashierPaymentContractTest`、`PaymentCoreIntegrationTest` 合成契约；真实供应商待确认 |
| 收银台支付结果查单 | 旧 `LoanIssueService`/`RepaymentService` 查单任务 | `CashierPaymentChannelGateway#query` 只用原支付单号/流水，结果未知先查单，绝不重发创建；失败进入预算重试与人工 SLA 队列 | `PaymentCoreIntegrationTest` 覆盖未知→查单成功仅入账一次；沙箱待验证 |
| 支付通知入站（首付/放款/还款） | `CashierNotifyService`、`FoalNotifyService` 的支付回调语义 | 唯一开放 `/credit/integration/payment/cashier/callback`；原始 body 验签、时间戳/防重 nonce、商户/版本归属；事件加密先落库、重复幂等、乱序终态不倒退；旧商户/旧版本只记录为 LEGACY，归属不明 EXCEPTION | `CashierCallbackVerifier`、`PaymentCallbackController`、`PaymentCallbackServiceImpl` 与合成样本测试；真实回调待确认 |
| 每日支付对账 | 旧渠道对账/查单任务 | `PaymentReconciliationServiceImpl` 按渠道/商户/业务日/时区/类型冻结快照；分类本地缺失、渠道缺失、状态/金额/币种不一致、重复流水、归属异常、未分类；仅证据完整渠道成功/本地处理中自动恢复，其余人工双人审批；未分类差异阻止批次完成 | `PaymentCoreIntegrationTest` 覆盖自动恢复、金额差异、未分类、重复流水、双人审批；真实文件格式/SLA/容差审批待确认 |

### Kynect / ChromaLive 身份验证

- 旧证据根目录：`Folypay/Folypay.Server/sulu/sulu-biz/src/main/java/com/sulu/biz/verify/kynect/`；核心为 `client/KynectClient.java`、`config/KynectProperties.java`、`service/KynectOcrService.java`、`KynectFaceCompareService.java`、`KynectLivenessService.java`。
- 旧配置：`kynect.base-url/account-id/app-key/chroma-account-id/chroma-app-key/return-url/return-rollover-url/lang/orientation-mode/sign-include-all-params`，以及 `liveness.kynect.chroma-enabled`、`liveness.supplier.kynect.enabled`、`kynect.face.compare.threshold`。
- 目标归属：`folypay-credit` + `script/config/nacos/folypay-credit.yml`；预留 `credit.integration.kyc.kynect.*` 与 `KYNECT_BASE_URL`、`KYNECT_ACCOUNT_ID`、`KYNECT_APP_KEY`、`KYNECT_CHROMA_ACCOUNT_ID`、`KYNECT_CHROMA_APP_KEY`、`KYNECT_SIGN_INCLUDE_ALL_PARAMS`。回跳页面使用新 H5 公网入口，不复制旧完整 URL。
- 分类为 `UNKNOWN`：需确认是否继续选择 Kynect、ChromaLive 独立账号和生产凭证。证件图像、CURP/RFC、人脸和活体检索均属于敏感数据；只在有效授权下调用，结果沿用 credit 验证记录，日志不保存图像或完整识别字段。
- 2026-12-20 业务已确认首个真实供应商为 Kynect / ChromaLive。`credit.identity.provider=kynect` 时加载 Kynect 适配器，配置位于 `credit.identity.kynect.*`，凭据只通过 `KYNECT_BASE_URL/KYNECT_ACCOUNT_ID/KYNECT_APP_KEY/KYNECT_CHROMA_ACCOUNT_ID/KYNECT_CHROMA_APP_KEY/KYNECT_RETURN_URL` 环境变量注入；默认不启用，缺必需配置拒绝启动，生产不会回落 Mock。离线契约已覆盖 OAuth token 缓存与过期、authorize/自然排序 sign、OCR multipart/base64、人脸比对 multipart/base64 和 ChromaLive 查单签名兼容重试；尚无真实凭据、供应商样本/沙箱或真机证据，`ACTIVE` 状态不得变更。
- 旅程新单开关归 `folypay-mall` + `folypay-mall.yml`：`mall.installment.journey.enabled` / `MALL_INSTALLMENT_JOURNEY_ENABLED` 默认关闭；关闭只阻止新单旅程，已有订单查询、原请求号恢复和只读证据不被回滚删除。商城草稿密钥使用 `MALL_MYBATIS_ENCRYPT_PASSWORD`；分期授信产品由 `folypay-credit` 从 `credit_product` 表读取，不再配置产品 ID。

| 操作 | 旧调用证据 | 协议、回调与恢复差异 | 验证 / 后续 |
|---|---|---|---|
| 获取访问令牌 | `KynectClient#fetchAccessToken`，`/api/oauth` | accountId/appKey 换取限时 token；缓存、续期与失败不得写敏感日志 | 后续 KYC 适配变更；需 token 过期与并发测试 |
| OCR 文件识别 | `KynectOcrService`，`/api/ocr` | Multipart 使用 authorize 但不计算 body sign；按 requestId 保存结果 | 后续分期 H5/KYC 变更；需图片格式和失败回退测试 |
| OCR Base64 识别 | `KynectOcrService`，`/api/ocr-base64` | JSON 按文档签名；不得因内部对象重排改变签名原文 | 后续分期 H5/KYC 变更；需签名契约测试 |
| 人脸文件比对 | `KynectFaceCompareService`，`/api/face-compare` | Multipart 鉴权；阈值配置需按供应商版本验证 | 后续 KYC 适配变更；需阈值边界测试 |
| 人脸 Base64 比对 | `KynectFaceCompareService`，`/api/face-compare-base64` | JSON 签名；失败不得自动判定身份通过 | 后续 KYC 适配变更；需异常映射测试 |
| 活体图片查询 | `KynectLivenessService`，`/api/liveness/get-images` | 只读查询；响应图片属于敏感数据，不进入日志 | 后续 KYC 适配变更；需访问权限测试 |
| ChromaLive H5/App 结果 | `KynectLivenessService`，`/api/chroma-liveness/h5-lite-result`、`/api/chroma-liveness/result` | `sign-include-all-params` 决定全报文或子集签名；仅允许只读结果查询的签名兼容重试，活体业务结果须按订单幂等 | 后续分期 H5/KYC 变更；需 4005 兼容和重复回调测试 |

### YLJZ 备选 OCR 与活体

- 旧证据：`Folypay/Folypay.Server/sulu/sulu-biz/src/main/java/com/sulu/biz/verify/yljz/client/YljzClient.java`、`config/YljzProperties.java`、`service/YljzOcrService.java`、`YljzLivenessService.java`。
- 旧配置：`yljz.base-url/api-key/api-secret/ocr-base-url/ocr-api-key/ocr-api-secret/return-url/return-rollover-url/notify-url/notify-rollover-url`。
- 目标归属：`folypay-credit` + `folypay-credit.yml`；预留 `credit.integration.kyc.yljz.*` 与 `YLJZ_BASE_URL`、`YLJZ_API_KEY`、`YLJZ_API_SECRET`、`YLJZ_OCR_BASE_URL`、`YLJZ_OCR_API_KEY`、`YLJZ_OCR_API_SECRET`。分类为 `UNKNOWN`，不得与 Kynect 同时默认启用；供应商选择、回跳和通知路径由后续 KYC 变更确认。

| 操作 | 旧调用证据 | 协议、回调与恢复差异 | 验证 / 后续 |
|---|---|---|---|
| OCR 识别 | `YljzClient#ocr`，`/finauth/v5/oversea_ocr` | 使用 OCR 独立凭证和过期签名；证件数据需授权与脱敏 | 后续 KYC 适配变更；需独立账号契约测试 |
| 活体获取令牌 | `YljzClient#getToken`，`/finauth/lite/get_token` | 按 bizNo/uuid 关联订单；回跳地址由新系统生成 | 后续 KYC 适配变更；需新单/展期隔离测试 |
| 活体结果查询 | `YljzClient#getResult`，`/finauth/lite/get_result` | 按 bizId 幂等查询；处理中不得映射为通过 | 后续 KYC 适配变更；需处理中与重复查询测试 |

### 支付、放款与还款渠道

- 旧证据根目录：`Folypay/Folypay.Server/sulu/sulu-biz/src/main/java/com/sulu/biz/`；核心包括 `pay/service/PayService.java`、`pay/config/PayConfig.java`、`installment/service/InstallmentRepaymentService.java`、`repayment/service/RepaymentService.java`、`loanapp/service/LoanIssueService.java`、`cashier/service/CashierNotifyService.java` 和 `foal/service/FoalNotifyService.java`。
- 目标归属统一为 `folypay-credit` + `script/config/nacos/folypay-credit.yml`；实际运行配置为 `credit.payment.*` 与 `CREDIT_PAYMENT_*`，旧 `CreditPaymentService` Mock 仅保留为非生产显式开关兼容点，不在新主链使用且生产不加载。
- 资金数据包括 CLABE、金额、订单号、渠道流水和回调报文；必须有稳定业务请求号、渠道状态查询和恢复记录，结果未知不得直接重试。生产 Mock 禁止，完整银行账号与报文不得进入日志。

| 操作 / 渠道 | 分类 | 旧配置与协议证据 | 回调、恢复与后续验证 |
|---|---|---|---|
| 新分期支付单创建与支付页/指令 | `UNKNOWN` | `PayService`、`InstallmentRepaymentService`、`pay.*`、`folypay.h5.base-url` | `credit_payment_order/attempt` + `PaymentApplicationServiceImpl` + `CashierPaymentChannelGateway`；受理/等待只返回支付页、SPEI 指令或 OXXO 参考号，最终成功以回调/查单为准；离线覆盖，未做真实供应商联通 |
| 新分期支付结果入站 | `UNKNOWN` | `CashierNotifyService`、`FoalNotifyService` | `/credit/integration/payment/cashier/callback` 是当前唯一支付匿名路径；原始字节验签、时间窗、nonce、商户/版本路由、加密事件、重复幂等/乱序/stale 处理、未知归属异常队列；测试见 `PaymentCoreIntegrationTest`，沙箱/旧系统联合待验证 |
| 首付结果与待交付推进 | `UNKNOWN` | `CashierNotifyService`、`FoalNotifyService`、`FolyPayContractService` | 首付交易关联订单/合同，实收事实与最终结果经 `MALL_DOWN_PAYMENT_RESULT` Outbox 回写；交付门禁要求最终成功，处理中/金额币种归属不符不推进；`MallCreditOfflineFaultIntegrationTest` 覆盖，沙箱待验证 |
| 新分期放款与结果恢复 | `UNKNOWN` | `LoanIssueService`、`payment/**` 的旧语义 | `LoanApplyServiceImpl.disburse` 只创建/恢复 `DISBURSEMENT` 统一交易；最终成功才在本地事务生成借据、占额、还款计划、风险事件及商城 Outbox；未知只按原交易查单，确定失败可换新请求号重试；`PaymentCoreIntegrationTest`/`LoanApplyServiceImplTest` 覆盖，真实渠道待验证 |
| 新分期还款与核销 | `UNKNOWN` | `RepaymentService`、`repayment/handler/**`、`t_lpay` | `RepayApplyServiceImpl.deduct` 接入统一交易，渠道成功先 `TO_VERIFY`，`RepaymentPostingService` 复用顺序冲销/额度恢复/结清/风险事件；重复恢复不重复核销；`PaymentCoreIntegrationTest` 覆盖，真实渠道待验证 |
| BluePay / DuitKu / EsPay / Xendit / NganLuong 等 | `ARCHIVE` | `payment`、`paymentPH`、`paymentVN`、`repayment/handler` 下的国家专用 Handler 与各自 `*.url/key/secret/token` | 非目标国家历史渠道，不生成目标运行配置；如未来确有墨西哥合同须另建变更重新评审 |
| DragonPay / FunPay / Paytm / PayU / DoxyPay / OdeoPay / MPurse / SkyPay / MySuperPay 等 | `ARCHIVE` | 同名业务包及 `biz.properties` 中的商户、加解密、回调配置 | 同上；不得因旧配置存在而加入 Nacos |
| 一次性数据修复和渠道补偿 `fix` 任务 | `ARCHIVE` | `sulu-job/src/main/java/com/sulu/job/fix/` | 属历史数据修复，不属于只迁功能范围；不迁移、不注册 SnailJob |

### SMS、WhatsApp、邮件与对象存储

- 目标统一由 `folypay-resource` 承接，业务模块使用 `folypay-api-resource` 的远程契约，不复制供应商配置。SMS/邮件配置位于 `script/config/nacos/folypay-resource.yml`；OSS 优先复用现有 `common-oss` 和 `sys_oss_config`。
- 本期客户影像上传为 `POST /resource/app/installment-files/upload`，要求现有客户登录和 credit 订单归属校验，参数仅 `file/mallOrderNo/evidenceType/documentHash`；复用 JPEG/PNG 魔数、5MiB 限制和 common-oss，返回受控 `oss://` 引用与 SHA-256，不返回永久 URL。`resource.installment-file.encryption-key` 使用 `RESOURCE_INSTALLMENT_FILE_ENCRYPT_KEY` 注入，缺失时拒绝接收；合同/证据短期 URL 由 mall/credit 在归属校验后获取。真实 OSS 环境验证保持未完成。
- SMS 保留 `sms.blends.<id>.*`，使用 `SMS_CONFIG1_ACCESS_KEY_ID`、`SMS_CONFIG1_ACCESS_KEY_SECRET`、`SMS_CONFIG1_SIGNATURE`、`SMS_CONFIG1_SDK_APP_ID` 等同结构环境变量；邮件使用 `MAIL_HOST`、`MAIL_PORT`、`MAIL_FROM`、`MAIL_USER`、`MAIL_PASS`、`MAIL_TIMEOUT`、`MAIL_CONNECTION_TIMEOUT`。真实启用项仍需部署确认。
- WhatsApp 预留 `resource.integration.whatsapp.*` 和 `RESOURCE_WHATSAPP_URL`、`RESOURCE_WHATSAPP_SIGN`；旧实现不是直接可用的资源服务契约，后续催收通知变更再实现。

| 操作 | 分类 | 旧调用证据与配置 | 目标与验证 |
|---|---|---|---|
| 多供应商 SMS 发送/OTP | `UNKNOWN` | `sulu-biz/.../msg/Sms253Service.java`、`sms/util/SmsUtil.java`、`biz.properties` 中各 `*.sms.*`；旧 `sms.channel` 选择供应商 | resource 复用 SMS4J 多配置；后续按目标供应商启用，验证限频、OTP 隔离和敏感日志 |
| WhatsApp 号码检查/通知 | `UNKNOWN` | `sulu-biz/.../whatsapp/WhatsAppService.java`，`check.whatsapp.url/sign` | resource 后续新增有业务语义的适配；不得把手机号明文写入日志 |
| 邮件通知 | `UNKNOWN` | `sulu-siren/.../support/EmailChannel.java`，`spring.mail.username`、`notify.email.enable` | resource 复用 `mail.*` 与 `RemoteMailService`；验证 SSL/STARTTLS、超时和发件人配置 |
| AWS S3 / 阿里云 OSS / 华为 OBS 文件读写 | `ARCHIVE` | `sulu-biz/.../config/AWSConfig.java`、`BizConfig.java`、`file/*Wrapper.java`，旧 `aws.s3.*`、`aliyun.oss.*`、`huawei.obs.*`、`storage.file.channel` | 旧多客户端实现不迁移；目标复用 common-oss/S3 和资源服务，需验证上传、下载、访问 URL 翻译与权限 |
| 文件公开 CDN/下载地址 | `UNKNOWN` | `AliyunOssWrapper`、`FileService`，旧 `aliyun.oss.cdn.url` 等 | 新系统只保存 OSS 文件 ID 和受控访问地址；公网 URL 由目标资源配置生成，需防止永久公开敏感文件 |

### 设备采集网关 `sulu-harvester`

- 旧证据：`Folypay/Folypay.Server/sulu/sulu-harvester/src/main/java/com/sulu/harvester/server/NettyServer.java`、`handler/ProspectorChannelInitializer.java`、`ProspectorServerHandler.java`、`controller/HarvestCenterController.java`、`service/HarvestCenterService.java`；配置位于该服务的 `application.properties` 和 `nettyserver.properties`。
- 旧配置：`server.port`、`tcp.port`、`harvester.standalone`、`harvest.server.url`、`harvest.check.limit.min` 及 `t_api_token` 对应查询凭证；默认端口只作代码证据，部署时必须核对覆盖值。
- 目标风险数据消费归 `folypay-risk`，预留 `risk.integration.harvester.*` 与 `HARVESTER_HTTP_URL`、`HARVESTER_API_TOKEN`、超时变量。协议网关可先独立保留，采集开关与授权仍由 `credit/intake` 约束；只有后续采集兼容变更才迁移 Netty 服务。

| 操作 | 分类 | 协议与数据约束 | 验证 / 后续 |
|---|---|---|---|
| Protobuf TCP 采集与 ACK | `UNKNOWN` | Varint32 帧、旧版协议、version 2 session/GZIP/Base64、`ProtocolName` 路由均须兼容；联系人、短信、定位、应用和崩溃正文不得写日志 | 后续采集兼容变更；需新旧协议、压缩、ACK、重复和非法包测试 |
| HTTP 风控采集查询 | `UNKNOWN` | `HarvestCenterController` 使用 token；IMEI 查不到时 mobile 回退须重新评审隐私与权限 | 后续风险数据源适配变更；需非法 token、空结果和脱敏测试 |
| 采集数据清理任务 | `UNKNOWN` | `sulu-job/.../clean/CleanHarvestJob.java` 与真实 cron 配置 | 后续采集保留周期变更；需核对开关、保留期和多实例锁，不能默认执行清理 |

### 监控、告警与事件通知

- 旧证据：`Folypay/Folypay.Server/sulu/sulu-siren/src/main/java/com/sulu/siren/` 和 `sulu-len/src/main/java/com/sulu/`；动态任务证据另见 `sulu-job/.../config/JobScheduler.java`、`CronService.java`、`JobProperties.java`、`XxlJobConfig.java`。
- 目标监控归 `folypay-visual/folypay-monitor` 与各业务服务，通知发送归 `folypay-resource`；预留 `resource.integration.notify.*` 和 `NOTIFY_WECHAT_*`、`NOTIFY_DINGTALK_*`、`NOTIFY_EMAIL_*`、`NOTIFY_CALLBACK_TOKEN` 等变量。真实渠道和开关需环境确认，不复制旧密钥。
- 旧配置包括 `siren.enwechat.*`、`siren.dt.*`、`notify.email.enable`、`notify.token`、`sulu.monitor.report.url`、`sulu.monitor.environment.keywords`、`sulu.siren.enabled`、`sulu.monitor.enabled`、`siren.job.*`。配置和凭证变更要求重启，除非后续实现并验证原子刷新。

| 操作 | 分类 | 旧调用证据与风险 | 目标与验证 |
|---|---|---|---|
| 企业微信 token 获取与告警发送 | `UNKNOWN` | `siren/support/EnWeChatChannel.java`，`siren.enwechat.*`；旧实现会记录 token | 后续监控通知变更；必须外置凭证、脱敏并验证 token 缓存和限频 |
| 钉钉机器人告警 | `UNKNOWN` | `siren/support/DtChannel.java`，`siren.dt.*`；旧配置按多个国家/业务组分散 | 后续监控通知变更；只保留目标业务组，验证签名/token 和渠道失败 |
| 邮件告警 | `UNKNOWN` | `siren/support/EmailChannel.java` | 复用 resource 邮件能力；验证开关、超时、失败降级和告警脱敏 |
| 通用 `/notify` 入站通知 | `UNKNOWN` | `siren/monitor/NotifyController.java`，`notify.token` | 后续通知变更；未来路径须登记并改由网关接入，非法 token 不得触发通知 |
| EventBus 异常监控与外部上报 | `UNKNOWN` | `sulu-len/.../EventBusSubscriberBeanPostProcessor.java`、`NotificationService.java`、`MonitorService.java` | 目标优先复用日志、Prometheus 和 monitor；确有外部上报再配置 URL，不默认启用 |
| 指标 cron 与动态任务注册 | `UNKNOWN` | `SirenJobConfig`、`JobScheduler`、`CronService`、`XxlJobConfig`；存在共用 cron 键和未启用实现的历史记录 | 后续任务迁移逐项核对真实开关、实例数、锁和时区；源码存在不等于任务启用 |

### 信贷风控增强外部能力（默认关闭）

以下能力在 `folypay-risk` / `folypay-credit` 中提供适配器框架、配置门禁与离线测试，默认全部关闭；真实供应商地址、凭证、沙箱和生产联通均未验证，因此不做 `ACTIVE` 判定。

| 能力 / 操作 | 分类 | 旧调用/参考证据 | 目标配置与验证 / 后续 |
|---|---|---|---|
| 外部征信、名单、多头、设备指纹与行为数据查询 | `UNKNOWN` | 旧第三方风险数据与 `DataSourceGateway` 框架 | 归属 `folypay-risk` + `folypay-risk.yml`；前缀 `risk.external-data.providers.<provider>.*`，环境变量 `RISK_EXTERNAL_DATA_<PROVIDER>_*`；需 `RISK_EXTERNAL_DATA_ENABLED=true`；真实供应商未确认、未联通，未标 ACTIVE |
| 机器学习模型评分服务（PMML/ML 网关） | `UNKNOWN` | `ModelExecutor` / `risk.model-service.*` | 归属 `folypay-risk` + `folypay-risk.yml`；`RISK_MODEL_SERVICE_*`；默认关闭，启用需 provider/HTTPS/token/超时；超时不采用默认分数；生产拒绝 Mock |
| 设备指纹供应商采集 | `UNKNOWN` | 旧 Sulu Harvester 设备采集 | 归属 `folypay-credit` + `folypay-credit.yml`；前缀 `credit.device.*`；默认关闭，启用需 provider/哈希密钥/凭证；仅存哈希与脱敏摘要，未联通 |
| 催收自动触达（SMS/WhatsApp/电话/机器人） | `UNKNOWN` | 资源服务短信与历史催收触达 | 归属 `folypay-credit` + `folypay-credit.yml`；前缀 `credit.collection.*`；默认关闭，受时段、时区、频次、退订与真实回执约束；外部渠道联通待验证 |
| 催收委外服务与外部回执 | `UNKNOWN` | 历史委外流程 | 前缀 `credit.collection.outsourcing-enabled`；默认关闭，必须 `outsourcing-approved=true` 且填写批准引用；未确认外部委外目标，未标 ACTIVE |

### 目标项目现有调用与配置修正

这些条目用于连接当前实现与后续迁移，不代表外部供应商已经联通。

| 调用 / 配置 | 分类 | 当前证据 | 目标配置与验证 / 后续 |
|---|---|---|---|
| mall 发起分期授信与交付后用信 | `UNKNOWN` | `folypay-modules/folypay-mall/.../credit/MallCreditService.java` 使用 `RemoteCreditService` | 保持 Dubbo，不配置 credit HTTP 地址；由现有商城分期变更完成环境端到端验证 |
| 分期授信产品 ID | `UNKNOWN` | `folypay-credit` 需要从产品库选择分期产品 | 不使用 Nacos 或环境变量；由 `folypay-credit` 按 `product_type=INSTALLMENT`、上架状态、币种、有效期和金额/期限区间从 `credit_product` 解析，近上架者优先并固化到授信申请 |
| credit 调用内部风险决策 | `UNKNOWN` | `folypay-modules/folypay-credit/.../core/RiskService.java`、`DubboRiskServiceImpl.java`、`MockRiskServiceImpl.java` | 保持 `risk.client.mode=dubbo` 默认；生产禁止 Mock，由现有风控平台变更完成环境验收 |
| 资源服务远程文件、短信和邮件能力 | `UNKNOWN` | `folypay-api/folypay-api-resource/.../RemoteFileService.java`、`RemoteSmsService.java`、`RemoteMailService.java` | 复用 `folypay-resource`；本变更只环境化 SMS/邮件配置，实际供应商启用与联通待部署确认 |

### 统一生效、回调和回滚规则

- 除矩阵条目有明确的原子刷新实现与测试证据外，外部接口地址、凭证、证书、签名和超时配置默认作为一组重启生效；不得只更新其中一项造成跨环境混用。
- 新单只进入新系统，旧在贷订单只由旧系统处理。FOAL、Cashier/首付、放款、还款和监控通知优先使用新商户或独立回调地址；供应商仅支持单一地址时，由旧入口或专门路由层按订单号、商户号、请求流水或事件版本分流。
- 回调归属不明时进入异常核对，不允许新旧系统同时核销。具体回调实现由后续业务变更交付，届时才可增加匿名白名单；白名单不替代供应商验签。
- 回滚只关闭新功能并恢复上一组配置，不修改旧系统存量数据。生产可用必须具有独立凭证、限额、告警、回调隔离和回滚证据。
- 代客订单迁移/回滚脚本、配置键与新 API 契约见 `docs/integration/store-assisted-order.md`；关闭 `MALL_STORE_ASSISTED_ORDER_ENABLED` 仅切回旧代客表单与旧直接单，不删除已生成认领、证据和交付记录。

### 后续变更入口

| 后续变更主题 | 必须引用的矩阵分组 | 交付前新增证据 |
|---|---|---|
| 分期 H5 与 KYC | Kynect、YLJZ、Cashier、FOAL OAuth | 页面回跳、原生桥、授权、供应商契约和真机结果 |
| 门店工作台与 FOAL 兼容 | FOAL 商品/门店/建单/查单/交车/OAuth/通知 | 门店会话、悬挂建单、交付幂等、FOAL 沙箱与对账、代客订单手机号占位/延迟建单、提车 VIN 校验、FOAL 受控附件 URL、VIN OCR 与真实环境证据 |
| 真实支付渠道 | 支付、首付、放款、还款、Cashier | 供应商选择、资金幂等、渠道查单、回调分流、沙箱和对账 |
| 外部风控适配 | RiskEngine、Harvester、旧第三方风险数据 | 签名、变量映射、技术异常、数据授权和决策回放 |
| 采集协议与监控通知 | Harvester、Siren、Len、动态任务 | 协议兼容、保留周期、告警脱敏、真实启用配置与多实例验证 |

## 环境确认记录

当前矩阵没有把旧外部供应商直接列为 `ACTIVE`。所有 `UNKNOWN` 项均需补充对应环境的覆盖配置、实际开关、商户/回调归属和供应商负责人；获得证据后更新下表并保留脱敏记录。

| 环境 | 条目 | 部署/运维证据 | 确认人 / 时间 | 结论 |
|---|---|---|---|---|
| 待确认 | 全部 `UNKNOWN` 项 | 待补充环境覆盖、实际开关及商户配置 | 待确认 | 未启用 |

## 目标实现、测试与观测关联

| 当前调用方 | 配置与矩阵关联 | 离线测试 | 审计、指标与恢复语义 | 当前结论 |
|---|---|---|---|---|
| `folypay-risk` 的 `DataSourceGateway`、`DataSourceExternalVariableProvider` | `risk.integration.<provider>.*`；关联外部 RiskEngine、Harvester 和未来风险数据源条目 | `DataSourceGatewayTest` 覆盖授权、超时、异常、熔断、脱敏摘要、耗时和费用 | `RiskDatasourceLog` 保存 requestId、provider、datasource、attempt、耗时、结果和费用；`RiskOperationalMetrics` 记录数据源指标；失败变量进入风险缺失语义，后续由决策 Outbox/对账恢复 | 离线已验证；未声明任何真实供应商联通 |
| `folypay-resource` 的 `RemoteSmsServiceImpl` | `sms.blends.<id>.*` 与 `SMS_<ID>_*`；关联 SMS/OTP 条目 | `ResourceIntegrationConfigTest` 覆盖环境变量、结构和字面密钥拒绝 | 使用现有 Dubbo 追踪与资源回执；同步失败直接返回调用方，无“待恢复”中间态，不得伪造发送成功 | 仅配置与契约验证；供应商待环境确认 |
| `folypay-resource` 的 `RemoteMailServiceImpl` | `mail.*` 与 `MAIL_*`；关联邮件和告警条目 | `ResourceIntegrationConfigTest` 覆盖绑定及配置异常不泄露合成密钥 | 使用现有 Dubbo 追踪；同步失败由调用方处理，告警通知不得反向改变交易状态 | 仅配置与契约验证；供应商待环境确认 |
| `folypay-resource` 的 `RemoteFileServiceImpl` 与 common-oss | `sys_oss_config`、common-oss；关联文件上传、下载和 URL 翻译条目 | `ResourceIntegrationConfigTest` 及既有 common-oss 测试覆盖契约和配置边界 | 文件 ID、访问 URL 和调用追踪沿用现有能力；失败无待恢复状态，敏感文件不得使用永久公开地址 | 复用现有能力；实际 OSS 配置与联通待环境确认 |
| mall/credit/risk 内部调用 | `RemoteCreditService`、`RemoteMallService`、`RemoteRiskService`，不配置外部 HTTP 地址 | `ExternalIntegrationBoundaryTest`、`RiskClientModeConfigurationTest`、`DubboRiskServiceImplTest` | 现有 Dubbo 追踪、Outbox 和 SnailJob 保持职责；生产 Mock 被拒绝 | 仅内部契约，不计为外部供应商联通证据 |
| `folypay-mall` 的 `integration.foal` 包 | `mall.integration.foal.*` 与全部 `FOAL_*`；关联本节商品/门店/员工/订单/交付/OAuth/通知/事件/对账 | `FoalIntegrationPropertiesTest`、`FoalClientContractTest`、`FoalChannelServiceTest`、`FoalMasterDataSyncServiceTest`、`FoalInboundEventServiceTest`、`FoalOutboxServiceTest`、`FoalReconcileServiceTest`、H2 约束测试 | 请求事实、外部映射、事件、Outbox、对账差异和 SnailJob 恢复；配置组版本、操作、trace/request、attempt、耗时、结果、恢复类别可审计，报文字段加密且日志脱敏 | 仅离线实现与合成样本验证；默认关闭，沙箱/生产未验证、非 ACTIVE |
| `folypay-credit` 的 `core.payment`/`service.impl.Payment*`/`RepaymentPostingService` | `credit.payment.*` 与 `CREDIT_PAYMENT_*`；关联 Cashier/首付/放款/还款/通知/对账条目 | `PaymentStateMachineTest`、`CashierPaymentContractTest`、`PaymentCoreIntegrationTest`、`MallCreditOfflineFaultIntegrationTest`、`LoanApplyServiceImplTest`、`RepayApplyServiceImplTest`、`MallNotifyServiceTest`、`MallNotifyDeliveryServiceTest` | 统一交易/技术尝试/通知/对账批次差异/双人恢复审计；金额/币种/归属门禁、终态不可倒退、加密事件、脱敏日志、只读监控与 SLA 队列/告警；SnailJob 查单与每日对账入口 | 仅离线实现与合成样本；provider/商户/真实凭证待确认，默认关闭，非 ACTIVE |

| `folypay-risk` 增强适配层 | `risk.latency.*`、`risk.external-data.*`、`risk.model-service.*`、`risk.fraud.*`、`risk.blacklist.*`、`risk.postloan.*`、`risk.operations.*` 与对应 `RISK_*` | `ExternalVariableAdapterContractTest`、`ExternalBudgetCacheDedupeTest`、`RemoteModelServiceExecutorTest`、`DecisionSceneLatencyTest`、`RelationNetworkQueryServiceTest`、`RiskEnhancementConfigurationTest`、`RiskEnhancementSchemaTest` | 外部数据缺失/超时进入缺失语义，模型超时按批准降级，关系查询有界，Outbox/回放/预算可审计；脱敏日志且生产拒绝 Mock | 仅离线框架与合成数据验证；真实外部供应商未联通，默认关闭，非 ACTIVE |
| `folypay-credit` 增强采集与催收 | `credit.device.*`、`credit.behavior.*`、`credit.collection.*`、`credit.risk-step-up.*`、`credit.loan.*` 与对应 `CREDIT_*` | `CreditEnhancementConfigurationTest`、`CreditEnhancementSchemaTest`、`CreditCollectionCaseServiceTest`、`CreditCollectionPromiseAndStructuredServiceTest`、`CreditCollectionPerformanceServiceTest`、`CreditProductRiskConfigServiceTest` | 设备/行为只存哈希与加密证据，催收触达校验授权/时段/频次与真实回执，加验失败不默认通过，放款前复检阻断失效/不一致 | 仅离线与合成数据验证；真实设备/触达供应商未联通，默认关闭，非 ACTIVE |

FOAL 与支付 domain 已有上述离线调用方，但没有真实供应商联通证据。Kynect/YLJZ 的既有离线契约、WhatsApp、Harvester 协议及监控渠道仍按各自变更处理；不得创建空适配器，也不得在验收记录中写成“已联通”。

## 新旧系统回调分流策略

默认策略是为新系统申请独立商户或独立回调地址；供应商不支持时，保留旧入口或专门路由层作为唯一接收方，再按下列归属键分流。实际能力与配置必须在后续业务变更中确认，不允许双系统同时处理。

| 回调类别 | 优先隔离方式 | 共享入口时的归属键与处理 | 归属不明处理 |
|---|---|---|---|
| FOAL 渠道、签约与车辆事件 | 新系统独立 FOAL Client、商户和回调版本 | 按 `channelOrderNo/orderNo + merchant/clientId`；事件版本用于兼容，eventId 只负责去重 | 写异常记录并人工核对，不推进订单、交付或用信 |
| Cashier 与首付 | 新系统独立平台商户和回调地址 | 按 `cashierPayNo/channelOrderNo/applyNo + merchant`；回调版本决定验签和报文适配 | 不更新首付或合同状态，进入待核对队列 |
| 放款结果 | 新系统独立放款商户、请求流水前缀和回调地址 | 按 `billNo + partnerReqNo + merchant` 定位新借据；旧借据号不在新系统直接核销 | 保持待核对，不重复放款、不更新额度 |
| 还款结果 | 新系统独立还款商户和回调地址 | 按 `applyNo/paymentOrderNo/billNo + merchant`，eventId 用于重复识别 | 不核销任何期次，进入异常对账 |
| 监控与通用通知 | 新环境独立机器人、通知 token 和业务组 | 按 `environment + eventId + businessGroup`；旧 token 不得在新环境复用 | 拒绝触发通知并记录脱敏告警 |

### 回调合成验收用例

以下用例为后续实现的最低验收集合；本期只固化用例，不表示真实回调已实现。

| 用例 | 输入条件 | 预期结果 |
|---|---|---|
| 新系统新单通知 | 商户、订单号和请求流水均属于新系统，签名有效 | 仅新系统持久化并执行一次合法状态迁移 |
| 旧在贷订单通知 | 订单号和商户映射属于旧系统 | 仅旧系统处理；新系统不修改业务、不核销、不占用额度 |
| 重复事件 | 同一 eventId、渠道流水和业务单号重复到达 | 返回首次处理结果，不产生第二次资金或状态副作用 |
| 乱序事件 | 已处理成功终态后又收到较早的处理中通知 | 保留较新状态，记录被忽略的乱序事件，可按事件历史审计 |
| 归属不明事件 | 商户、订单号或版本不能映射到任一系统 | 不直接处理资金或状态，进入异常核对并按供应商契约决定是否允许重试 |
| 本地处理失败 | 有效新单通知在本地事务提交时失败 | 不伪报最终成功；保留可恢复事件，通过重试或补偿恢复同一业务结果 |
