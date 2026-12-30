# 外部集成配置与运行指南

## 适用范围

本文定义新功能使用的外部接口配置基线。存量客户、在贷借据和历史还款仍由旧系统管理，不做数据同步；新单只进入新系统。接口操作、旧代码证据和迁移状态统一在 [外部接口与配置矩阵](./external-api-matrix.md) 登记。

真实地址、账号、密钥、证书和完整敏感报文不得提交到仓库。本文与矩阵只保存配置键、环境变量名和脱敏验证证据。

## Nacos 加载与覆盖

业务服务沿用各自 `src/main/resources/application.yml` 的导入结构：

1. `optional:nacos:application-common.yml`：真正跨服务共享的默认值。
2. `optional:nacos:datasource.yml`：数据源定义；gateway 不导入该文件。
3. `optional:nacos:${spring.application.name}.yml`：当前服务的业务与供应商配置。

应用名对应 `folypay-mall.yml`、`folypay-credit.yml`、`folypay-risk.yml`、`folypay-resource.yml`、`folypay-gateway.yml`。禁止把同一外部供应商凭证复制到多个服务，内部协作继续使用 `folypay-api-*` 和 Dubbo 契约。

配置模板只使用 `${ENV_NAME:}` 或 `${ENV_NAME:安全非敏感默认值}`。环境变量由部署环境或密钥管理系统注入；生产环境禁止为真实密钥提供默认值的写法。

## 配置归属

| 能力 | 调用归属 | Nacos 文件 | 配置约定 |
|---|---|---|---|
| FOAL 商品、门店、订单、OAuth、交车和通知 | `folypay-mall` | `folypay-mall.yml` | `mall.integration.foal.*`，默认不启用，不改变 credit 分期主链 |
| KYC、OCR、活体、人脸和证件验证 | `folypay-credit` | `folypay-credit.yml` | `credit.integration.kyc.<provider>.*`，验证结果供内部风控使用 |
| 收银台、首付、放款、还款和支付渠道 | `folypay-credit` | `folypay-credit.yml` | `credit.payment.*`（`provider`、`channels`、`cashier`、`mock`、`reconcile`）；默认关闭 |
| 外部风控、征信、名单和采集供数 | `folypay-risk` | `folypay-risk.yml` | `risk.integration.<provider>.*`，credit 不持有外部风控凭证 |
| SMS、邮件、OSS、WhatsApp 和告警通知 | `folypay-resource` | `folypay-resource.yml` | 保留现有 `sms`、`mail` 和 common-oss 配置；新渠道使用有业务语义的配置前缀 |
| 公网回调基址、路由和白名单 | 共享配置与 `folypay-gateway` | `application-common.yml`、`folypay-gateway.yml` | `integration.public-gateway-base-url` 只保存公网基址；具体回调路径随真实处理方开放 |

## 当前配置与环境变量

| 业务项 | 配置键 | 环境变量 | 启用与验证要求 |
|---|---|---|---|
| 公网回调基址 | `integration.public-gateway-base-url` | `INTEGRATION_PUBLIC_GATEWAY_BASE_URL` | 必须是当前环境公网 HTTPS 基址，不包含具体回调路径 |
| 分期授信产品 | 无（由 `folypay-credit` 从 `credit_product` 表解析） | 无 | 不通过 Nacos 配置产品 ID；信贷产品库需存在上架且适用金额/期限的 `INSTALLMENT` 产品，近上架者优先 |
| 内部风控客户端 | `risk.client.mode` | 由部署环境覆盖 | 默认 `dubbo`；仅非生产可显式 `mock`，生产 Mock 必须被拒绝 |
| 身份验证 Mock 开关 | `sys_config`: `credit.identity.mock.enabled` | 无 | 默认 `false`；仅非生产生效，`true` 时 OCR、活体、人证比对走 `MOCK` 并返回成功，关闭时使用 `credit.identity.provider` 选定的真实供应商；每次发起动态读取 |
| 支付 Mock 开关 | `sys_config`: `credit.payment.mock.enabled` | 无 | 默认 `false`；仅非生产生效，`true` 时首付、放款、还款走 `MOCK` 适配器并返回模拟成功结果（含查单恢复），不依赖 `credit.payment.channels` 真实渠道配置；关闭时若显式启用 `credit.payment.mock.*` 则沿用其模拟结果配置；生产不加载 `MOCK` 适配器；每次创建/查询动态读取 |
| FOAL | `mall.integration.foal.*` | `FOAL_ENABLED`、`FOAL_BASE_URL`、`FOAL_CLIENT_ID`、`FOAL_CLIENT_SECRET`、`FOAL_OAUTH2_CLIENT_ID`、`FOAL_OAUTH2_CLIENT_SECRET`、`FOAL_CONNECT_TIMEOUT`、`FOAL_READ_TIMEOUT` 及路径/回调/对账变量 | 离线适配器、事件/Outbox/对账已实现并通过合成样本与 H2 验证；代客下单扩展见 `docs/integration/store-assisted-order.md`；真实沙箱、生产、回调与配置回滚未验收，仍非 ACTIVE |
| 门店工作台与代客订单 | `mall.store.employee-channel`、`mall.store.assisted-order.enabled`、`mall.store.business-zone-id`、`mall.store.vin-image-required`、`mall.store.claim-base-url`、`mall.store.app-download-url`、`mall.store.assisted-default-term`、`mall.store.ticket-ttl`、`mall.store.upload-session-ttl` | `MALL_STORE_EMPLOYEE_CHANNEL`、`MALL_STORE_ASSISTED_ORDER_ENABLED`、`MALL_STORE_BUSINESS_ZONE_ID`、`MALL_STORE_VIN_IMAGE_REQUIRED`、`MALL_STORE_CLAIM_BASE_URL`、`MALL_STORE_APP_DOWNLOAD_URL`、`MALL_STORE_ASSISTED_DEFAULT_TERM`、`MALL_STORE_TICKET_TTL`、`MALL_STORE_UPLOAD_SESSION_TTL` | 新代客下单开关关闭时保留旧表单与旧直接单；业务时区用于概览 KPI；VIN 照片默认非必传，必传钢印和四向；认领/办理链接只携带订单号，本地联调将 `MALL_STORE_CLAIM_BASE_URL` 设为 `http://localhost:9300/shop/purchase/credit/`；真实 FOAL、真机扫码和 OSS 环境验收待完成，详见 `docs/integration/store-assisted-order.md` |
| 客户账号手机号注册与绑定 | `sys_config`: `sys.account.registerUser`；`sms.blends.config1.*`；`/auth/register`、`/auth/phone*`、`/resource/sms/code` | 注册开关通过后台参数配置修改；短信凭证使用 `SMS_CONFIG1_*`，验证码模板使用 `SMS_CONFIG1_TEMPLATE_ID`；开发固定码使用 `SMS_DEV_FIXED_CODE`，必须同时存在于 `folypay-auth.yml`（注册校验）和 `folypay-resource.yml`（发送接口） | 开发配置默认固定码为 `1234`，无需先点发送即可注册，发送接口也会跳过供应商；生产必须对 `folypay-auth` 和 `folypay-resource` 设置 `SMS_DEV_FIXED_CODE=OFF`。关闭后注册/绑定手机号必须通过规范化手机号短信验证码一次性校验；模板或凭证缺失、短信发送失败时不缓存验证码，详见 `docs/integration/store-assisted-order.md` |
| 外部 RiskEngine | `risk.integration.risk-engine.*` | `RISK_ENGINE_BASE_URL`、`RISK_ENGINE_APP_KEY`、`RISK_ENGINE_APP_SECRET` 及超时变量 | 当前为可选外部适配，不改变内部 Dubbo 风控主链 |
| 风控决策时延预算与并行数据源 | `risk.latency.default-budget-ms/parallel-data-sources-enabled/parallel-max-threads` | `RISK_LATENCY_DEFAULT_BUDGET_MS`、`RISK_LATENCY_PARALLEL_DATA_SOURCES_ENABLED`、`RISK_LATENCY_PARALLEL_MAX_THREADS` | 默认全量请求预算 3000ms、并行开关只对可并行数据源生效；超预算进入 `WAITING_DATA` 并可原键恢复，不默认通过 |
| 外部数据源与风控供数 | `risk.external-data.*`、`risk.external-data.providers.<provider>.*` | `RISK_EXTERNAL_DATA_ENABLED`、`RISK_EXTERNAL_DATA_DEGRADE_PATH`、`RISK_EXTERNAL_DATA_MAX_CALLS_PER_DECISION`、`RISK_EXTERNAL_DATA_SUBJECT_CACHE_ENABLED`、`RISK_EXTERNAL_DATA_<PROVIDER>_ENABLED/PURPOSE/BASE_URL/API_KEY/API_SECRET/DAILY_QUOTA/DAILY_BUDGET/CACHE_TTL` | 默认关闭；启用后校验授权目的、URL、凭证、配额与阈值；生产拒绝 Mock；真实征信/名单/多头/设备/行为供应商未联通，不标 ACTIVE |
| 机器学习模型服务 | `risk.model-service.*` | `RISK_MODEL_SERVICE_ENABLED`、`RISK_MODEL_SERVICE_PROVIDER`、`RISK_MODEL_SERVICE_BASE_URL`、`RISK_MODEL_SERVICE_TOKEN`、`RISK_MODEL_SERVICE_PMML_ENABLED`、`RISK_MODEL_SERVICE_DEGRADE_PATH` | 默认关闭；启用需 provider、HTTPS 地址、token 与超时；超时/契约不匹配按批准降级路径处理，不采用默认分数；生产拒绝 Mock |
| 反欺诈与关系网络 | `risk.fraud.*` | `RISK_FRAUD_ENABLED`、`RISK_FRAUD_DEVICE_FINGERPRINT_ENABLED`、`RISK_FRAUD_BEHAVIOR_EVENT_ENABLED`、`RISK_FRAUD_RELATION_GRAPH_ENABLED`、`RISK_FRAUD_SCRIPT_STRATEGY_ENABLED`、`RISK_FRAUD_RELATION_MAX_DEPTH`、`RISK_FRAUD_RELATION_MAX_NODES`、`RISK_FRAUD_DEGRADE_PATH` | 默认关闭；子能力启用前必须有总开关；关系网络最大 2 跳并有节点上限；内部勾结阈值可配置；生产拒绝 Mock |
| 证据化名单与分级 | `risk.blacklist.*` | `RISK_BLACKLIST_ENABLED`、`RISK_BLACKLIST_EVIDENCE_ENABLED`、`RISK_BLACKLIST_IMPORT_ENABLED`、`RISK_BLACKLIST_SCORING_ENABLED`、`RISK_BLACKLIST_SCORING_VERSION`、`RISK_BLACKLIST_AUTO_EXPIRE_ENABLED`、`RISK_BLACKLIST_CHALLENGE_STEP_UP_ENABLED` | 默认关闭；永久名单审批强制开启；评分必须配置版本；生产拒绝 Mock |
| 贷后配置化策略与处置派发 | `risk.postloan.*` | `RISK_POSTLOAN_ENABLED`、`RISK_POSTLOAN_CONFIGURABLE_STRATEGY_ENABLED`、`RISK_POSTLOAN_AUTO_DISPATCH_ENABLED`、`RISK_POSTLOAN_HIGH_IMPACT_APPROVAL_REQUIRED`、`RISK_POSTLOAN_DISPATCH_MAX_ATTEMPTS`、`RISK_POSTLOAN_DISPATCH_BACKOFF`、`RISK_POSTLOAN_PENDING_ALERT_AFTER`、`RISK_POSTLOAN_OBSERVATION_DAYS` | 默认关闭；自动派发依赖配置化策略且高影响审批不可关闭；生产拒绝 Mock；真实处置接收方环境未验证 |
| 运营看板、批量回放与成本 | `risk.operations.*` | `RISK_OPERATIONS_DEFAULT_WINDOW_DAYS`、`RISK_OPERATIONS_MAX_WINDOW_DAYS`、`RISK_OPERATIONS_REVIEW_BACKLOG_COUNT_THRESHOLD`、`RISK_OPERATIONS_REVIEW_BACKLOG_WAIT_MINUTES`、`RISK_OPERATIONS_REPLAY_BATCH_LIMIT`、`RISK_OPERATIONS_BUDGET_ALERT_THRESHOLD` | 批量回放只使用历史时点变量与历史制品，不查询当前外部数据、不产生生产副作用 |
| 设备指纹采集 | `credit.device.*` | `CREDIT_DEVICE_ENABLED`、`CREDIT_DEVICE_PROVIDER`、`CREDIT_DEVICE_BASE_URL`、`CREDIT_DEVICE_API_KEY`、`CREDIT_DEVICE_API_SECRET`、`CREDIT_DEVICE_HASH_KEY`、`CREDIT_DEVICE_HASH_KEY_VERSION`、`CREDIT_DEVICE_REQUIRED_SDK_VERSION` | 默认关闭；启用时校验 provider、哈希密钥版本与凭证；生产拒绝 Mock；设备标识只存哈希与脱敏摘要 |
| 借据应用行为采集开关 | `credit.behavior.collect-switches.*`、`credit.behavior.file-encrypt-key/hash-key` | `CREDIT_BEHAVIOR_<TYPE>_ENABLED`、`CREDIT_BEHAVIOR_FILE_ENCRYPT_KEY`、`CREDIT_BEHAVIOR_HASH_KEY` | 通讯录/应用/位置/通话文件默认关闭；必须有效授权；文件正文加密且到期清理，日志不输出明文 |
| 催收案件、分案与自动触达 | `credit.collection.*` | `CREDIT_COLLECTION_ENABLED`、`CREDIT_COLLECTION_CONFIGURABLE_STRATEGY_ENABLED`、`CREDIT_COLLECTION_ASSIGNMENT_ENABLED`、`CREDIT_COLLECTION_OUTSOURCING_ENABLED`、`CREDIT_COLLECTION_OUTSOURCING_APPROVED`、`CREDIT_COLLECTION_APPROVAL_REFERENCE`、`CREDIT_COLLECTION_MAX_CASES_PER_COLLECTOR`、`CREDIT_COLLECTION_CONTACT_WINDOW_START/END`、`CREDIT_COLLECTION_CONTACT_TIMEZONE` | 默认关闭；委外必须审批与批准引用；自动触达受时段、时区、频次、退订与真实回执约束；生产拒绝 Mock |
| 风险加验尝试与人工复核 | `credit.risk-step-up.*` | `CREDIT_RISK_STEP_UP_DEFAULT_ATTEMPT_LIMIT`、`CREDIT_RISK_STEP_UP_MAX_ATTEMPTS_PER_WINDOW`、`CREDIT_RISK_STEP_UP_ATTEMPT_WINDOW`、`CREDIT_RISK_STEP_UP_COOLDOWN`、`CREDIT_RISK_STEP_UP_OVER_LIMIT_ACTION` | 加验超限/边界结果转人工复核；供应商失败保持真实状态并可恢复，不默认通过 |
| 放款前风险复检 | `credit.loan.*` | `CREDIT_LOAN_RISK_DECISION_VALIDITY_MINUTES`、`CREDIT_LOAN_RECHECK_CUSTOMER_STATUS` | 风险结果超过有效期、批准条件或冻结状态不一致时阻断放款；风险决策超时返回可恢复状态 |
| Kynect / ChromaLive | `credit.integration.kyc.kynect.*` | `KYNECT_BASE_URL`、`KYNECT_ACCOUNT_ID`、`KYNECT_APP_KEY`、`KYNECT_CHROMA_ACCOUNT_ID`、`KYNECT_CHROMA_APP_KEY`、`KYNECT_SIGN_INCLUDE_ALL_PARAMS` | 供应商和独立账号待确认；取得授权和环境证据后启用 |
| YLJZ | `credit.integration.kyc.yljz.*` | `YLJZ_BASE_URL`、`YLJZ_API_KEY`、`YLJZ_API_SECRET`、`YLJZ_OCR_BASE_URL`、`YLJZ_OCR_API_KEY`、`YLJZ_OCR_API_SECRET` | 备选供应商，不与 Kynect 同时默认启用 |
| 支付总开关/适配器 | `credit.payment.enabled/provider/payload-key/callback-version/legacy-*` | `CREDIT_PAYMENT_ENABLED`、`CREDIT_PAYMENT_PROVIDER`、`CREDIT_PAYMENT_PAYLOAD_KEY`、`CREDIT_PAYMENT_CALLBACK_VERSION`、`CREDIT_PAYMENT_LEGACY_MERCHANTS`、`CREDIT_PAYMENT_LEGACY_CALLBACK_VERSIONS` | 默认关闭；`provider=cashier` 或非生产显式 `provider=mock` + `CREDIT_PAYMENT_MOCK_ENABLED=true`；生产启动拒绝 Mock/SIM，密钥不得有仓库默认值 |
| 支付渠道路由/商户 | `credit.payment.channels[].code/provider/merchant-id/country/enabled/payment-types` | `CREDIT_PAYMENT_<CHANNEL>_MERCHANT_ID`、`CREDIT_PAYMENT_<CHANNEL>_ENABLED`、`CREDIT_PAYMENT_<CHANNEL>_TYPES`；支持 SPEI/OXXO/CARD/PAY_PAGE | 仅 MX；仅批准业务类型组合可启用，缺商户/类型/凭证时启动失败，报错不含配置值 |
| Cashier 协议地址/凭证/路径 | `credit.payment.cashier.*` | `CREDIT_PAYMENT_CASHIER_ENABLED`、`BASE_URL`、`API_KEY`、`API_SECRET`、`PLATFORM_CODE`、`CALLBACK_SECRET`、`CALLBACK_URL`、`CREATE_PATH`、`QUERY_PATH`、`INSTRUCTION_PATH`、`SETTLEMENT_PATH`、连接/请求超时 | 地址、商户、凭证和路径作为一组重启发布；回调 URL 默认由 `INTEGRATION_PUBLIC_GATEWAY_BASE_URL` 生成；生产要求 HTTPS，不公开具体供应商/商户确认 |
| 对账口径/SLA | `credit.payment.reconcile.*`、`recovery-*` | `CREDIT_PAYMENT_RECON_ZONE`、`APPROVED`、`AMOUNT_TOLERANCE`、`APPROVAL_REFERENCE`、`RECOVERY_SLA`、`RECOVERY_BACKOFF`、`RECOVERY_MAX_ATTEMPTS` | 默认业务时区 America/Mexico_City、容差0；批准时必须有批准引用；放款/还款本金差异禁止容差自动放行。真实财务/运营批准仍待确认 |
| SMS 多供应商 | `sms.blends.<id>.*` | 例如 `SMS_CONFIG1_ACCESS_KEY_ID`、`SMS_CONFIG1_ACCESS_KEY_SECRET`、`SMS_CONFIG1_SIGNATURE`、`SMS_CONFIG1_SDK_APP_ID` | 保留 SMS4J 结构；按实际启用供应商设置签名、限频和 OTP 隔离；客户注册/登录/绑定验证码固定使用 `config1`，键按规范化手机号生成，发送失败不缓存 |
| 邮件 | `mail.host/port/from/user/pass/timeout/connectionTimeout` 等 | `MAIL_HOST`、`MAIL_PORT`、`MAIL_FROM`、`MAIL_USER`、`MAIL_PASS`、`MAIL_TIMEOUT`、`MAIL_CONNECTION_TIMEOUT` | 验证 SSL/STARTTLS、发件人、认证和超时；不得记录密码 |
| WhatsApp | `resource.integration.whatsapp.*` | `RESOURCE_WHATSAPP_URL`、`RESOURCE_WHATSAPP_SIGN` | 后续催收通知变更实现；手机号不得明文进入日志 |
| Harvester | `risk.integration.harvester.*` | `HARVESTER_HTTP_URL`、`HARVESTER_API_TOKEN` 及超时变量 | 协议网关可独立保留；采集授权、保留周期和查询权限先验收 |
| 监控通知 | `resource.integration.notify.*` | `NOTIFY_WECHAT_*`、`NOTIFY_DINGTALK_*`、`NOTIFY_EMAIL_*`、`NOTIFY_CALLBACK_TOKEN` | 后续监控通知变更按业务组配置，凭证外置并限制告警频率 |

## 类型化绑定与启用门禁

- 新增实际外部调用时，在调用方模块建立带业务语义的 `@ConfigurationProperties`，参考 `CreditBehaviorProperties` 和 `RiskEvidenceProperties` 的模块内模式。
- 新增供应商默认 `enabled=false`。关闭时不建立交易客户端、不发起业务请求。
- 启用时校验 URL 协议、凭证、业务引用、连接/读取超时和环境模式。错误信息只包含配置键，不包含配置值。
- 不通过 `@Value` 给产品 ID、供应商地址或密钥提供可误用的默认值。
- 新增工具类、HTTP 客户端或通用辅助方法前，必须检索同模块、`folypay-common` 和已有依赖；优先复用现有 `risk` 数据源网关、资源服务和项目工具。
- 没有真实业务调用方的供应商只登记矩阵与契约，不创建空 Java 适配器。

## 密钥、隐私与日志

- 密钥、密码、私钥和 token 通过环境变量或专用密钥管理机制注入；不得写入 Java、Nacos 仓库模板、前端工程或文档。
- 配置绑定失败、供应商异常和回调验签失败的日志只包含配置键、追踪号、供应商标识和脱敏原因。
- 请求与回调只处理当前业务所需且授权有效的数据；证件、银行账号、人脸、联系人、短信、定位和设备正文不得完整写入日志。
- 大型证据或行为数据沿用现有加密 OSS 和哈希索引能力，不新增明文文件存储。

## 配置刷新与重启

地址、凭证、证书、签名和超时是相互依赖的一组配置。默认按整组重启生效；只有具备原子刷新实现和测试证据的条目才可声明支持 Nacos 动态刷新。

需要重建 HTTP 客户端、连接池、SSL 上下文或供应商令牌的配置必须重启。禁止先更新地址、后更新凭证造成跨环境调用。矩阵必须逐项记录刷新或重启要求。

## 供应商适配契约

所有适配器必须遵守以下共同约束：配置连接/读取超时，保留供应商原始签名契约，使用稳定业务请求标识，区分技术失败与业务结论，并记录脱敏追踪信息。下表只定义职责边界；具体 Java 客户端必须在对应业务变更存在真实调用方后实现。

| 供应商/能力 | 归属与签名原文 | 超时、重试和幂等 | 状态查询与异常映射 | Mock 约束 |
|---|---|---|---|---|
| FOAL 建单、查单、交车和 OAuth | `folypay-mall`；普通接口使用 clientId、timestamp、nonce、HTTP method、path 和专用 secret，OAuth 使用独立 Client | 建单/交车以渠道订单号和事件 ID 幂等；只读查询有限重试，副作用请求结果未知时禁止直接重发 | 使用 FOAL 查单、交车回执和每日对账恢复；第三方成功本地失败进入悬挂补偿，鉴权失败不得推进订单 | `create-order-mock` 及交付 Mock 仅非生产显式使用；当前默认主链不经过 FOAL |
| 外部 RiskEngine | `folypay-risk`；使用 appKey、秒级 timestamp、nonce、body 原文和 secret，金额 JSON 不得科学计数法漂移 | 评估以申请号/合作方请求号幂等；方案确认以 applyNo 和方案幂等；网络重试只用于可恢复读取 | 通过供应商结果查询恢复；超时、限流和不可用保持技术处理状态，不生成 PASS/REJECT 最终结论 | 当前 credit 只走 Dubbo `RiskService`；外部引擎 Mock 不得进入生产 |
| Kynect/YLJZ OCR、活体和人脸 | `folypay-credit`；分别兼容 token、authorize、可选 body sign、Multipart 和独立 Chroma/OCR 账号 | 以 requestId/bizNo/bizId 关联申请；只允许只读结果查询的有限兼容重试，活体业务结果按订单幂等 | 保存 credit 验证记录；处理中、识别失败和技术异常分别映射，证件变更后旧 OCR 结果不可继续信任 | 仅非生产使用模拟结果；不得与备选供应商同时默认启用 |
| Cashier、首付、放款和还款 | `folypay-credit`；签名原文为 platformCode、apiKey、timestamp、nonce 和 body SHA256 的换行拼接，再做 HMAC-SHA256；回调原始字节验签 | 以 `payment_type+business_request_no`、商户+渠道流水、channel+eventId、nonce 唯一约束幂等；未知先原单查单，禁止重发资金请求 | 统一交易状态机；首付/放款/还款最终成功才进入对应本地事务；回调事件先加密落库，重复/乱序/本地失败可恢复；每日对账+人工双人审批 | 当前 `CashierPaymentChannelGateway` 为通用协议离线实现，仅非生产显式 Mock；真实供应商/商户/凭证待确认，生产拒绝 Mock/SIM |
| SMS、WhatsApp、邮件、OSS 和监控通知 | `folypay-resource`；保留 SMS4J、邮件和 S3 已有配置契约，新增 WhatsApp/告警适配时使用各自签名规范 | 通知以业务事件 ID 幂等；短信和告警限频；失败可降级但不能伪造业务交易状态 | 复用资源服务回执与日志；OSS 文件 ID、URL 翻译和权限边界保持现有语义 | 仅非生产使用 Mock/Stub；真实凭证只能注入 resource，业务模块不得复制 |

## 回调与新旧系统并行

- 回调完整地址由 `integration.public-gateway-base-url` 加已登记的相对路径生成，不使用旧域名、内部服务地址或本地回环地址。
- 网关只负责路由、必要限流和最小白名单；业务服务仍须验证供应商签名、令牌、时间戳和证书。
- 只有实际回调处理方存在时才能开放匿名路径。业务处理成功或可恢复事件持久化后才返回供应商成功确认。
- 重复事件返回首次处理结果，乱序事件按状态机处理；归属不明事件进入异常核对。
- 新单与旧在贷订单优先通过独立商户或回调地址隔离；供应商只支持单一地址时，由旧入口或专门路由层按订单号、商户号、请求流水或事件版本分流。
- 不得让新旧系统同时核销同一通知，不得因只迁功能而忽略旧订单回调。

## 回调登记与处理责任

| 回调类别 | 公网与网关责任 | 业务处理方 | 验签、持久化与恢复责任 | 本期状态 |
|---|---|---|---|---|
| FOAL 渠道与车辆事件 | 后续使用公网基址和 `mall` 的具体回调路径；无处理方时不得加入白名单 | 后续门店/FOAL 兼容变更在 `folypay-mall` 实现 | 验证 `X-Channel-*`、时间戳和 nonce；按 eventId 持久化，重复/乱序只读处理，失败由 SnailJob 补偿 | 仅登记，未开放 |
| Cashier 与首付/放款/还款结果 | Gateway 白名单仅 `/credit/integration/payment/cashier/callback`，公网地址由 `INTEGRATION_PUBLIC_GATEWAY_BASE_URL` + 相对路径生成 | `PaymentCallbackController` + `PaymentCallbackServiceImpl`（`folypay-credit`） | 原始字节验签、时间窗/nonce/商户/版本校验、加密事件先行、重复幂等、乱序忽略、LEGACY/UNKNOWN 异常队列；本地失败返回可重试；SnailJob 用原单查单/对账恢复 | 离线实现并验证；默认关闭，尚无确认的真实供应商和环境证据，未标 ACTIVE |
| 监控与通用通知 | 后续使用 `resource` 的具体通知路径 | 后续监控通知变更在 `folypay-resource` 实现 | 验证通知 token 或供应商签名；按事件 ID 去重并限频，通知失败不得改变业务交易 | 仅登记，未开放 |

每个回调在实现时必须同时更新矩阵、Nacos 配置、网关白名单、事件/业务记录、补偿任务和测试。网关匿名放行与业务验签不可互相替代。

## 验收与回滚

验收分为三层：

1. 离线：配置绑定、缺失校验、签名、报文、幂等、乱序、超时和恢复测试。
2. 沙箱：真实供应商地址与凭证、回调可达性、状态查询、旧订单隔离和补偿验证。
3. 生产：独立凭证、商户与回调分流、限额、告警、回滚和旧系统边界检查。

没有对应环境证据时，接口保持未启用，不能用“代码存在”替代联通结论。回滚时关闭新增功能并恢复上一组配置；旧系统和旧在贷数据不被修改。
