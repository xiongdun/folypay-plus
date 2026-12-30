# 门店代客下单与提车核销集成说明

本文记录 `upgrade-store-assisted-order-flow` 的配置、数据库迁移/回滚、新增 API 契约和环境依赖验收项。外部供应商登记仍以 [外部接口与配置矩阵](./external-api-matrix.md) 为准；配置总则见 [外部集成配置与运行指南](./configuration.md)。

## 范围与并行兼容

- 新流程仅作用于轻量代客下单、客户手机号认领、版本化授信选方案、门店八节点进度与提车核销。
- 旧 `/store/purchase`「到店成交」（客户先建流程 + 到店码）与旧直接订单继续保留并行；已有流程、旧分期旅程和存量订单不变语义。
- `mall.store.assisted-order.enabled` 控制新流程：开启时 `/store/orders/new` 走三步轻量建单；关闭时保留旧代客表单路径，不删除已创建订单、认领、证据或交付事实。
- FOAL 启用时，代客订单不阻塞建单：门店建单只落本地订单；客户认领后按原门店稳定请求号延迟创建 FOAL 单，客户姓名缺失时以规范化手机号作为 `userName` 占位值，不伪造姓名。FOAL 关闭时使用本地渠道流程。

## 配置与环境变量

配置模板：`script/config/nacos/folypay-mall.yml`。

| 配置键 | 环境变量 | 默认/要求 |
|---|---|---|
| `mall.store.assisted-order.enabled` | `MALL_STORE_ASSISTED_ORDER_ENABLED` | 模板默认 `true`；灰度或回滚可设为 `false` 切回旧代客表单 |
| `mall.store.business-zone-id` | `MALL_STORE_BUSINESS_ZONE_ID` | 默认 `America/Mexico_City`；用于概览“今日/本月”KPI 时间边界 |
| `mall.store.vin-image-required` | `MALL_STORE_VIN_IMAGE_REQUIRED` | 默认 `false`；VIN 图片可选，必传 `STAMP/FRONT/REAR/LEFT/RIGHT` |
| `mall.store.claim-base-url` | `MALL_STORE_CLAIM_BASE_URL` | 客户办理链接前缀（需保留尾部 `/`），只拼接订单号；生产替换为真实 H5 地址，本地联调可设为 `http://localhost:9300/shop/purchase/credit/` |
| `mall.store.app-download-url` | `MALL_STORE_APP_DOWNLOAD_URL` | 结果页 App/H5 下载入口；生产替换为真实地址 |
| `mall.store.assisted-default-term` | `MALL_STORE_ASSISTED_DEFAULT_TERM` | 默认 `12`；客户选方案前的暂行期数，不视为已确认方案 |
| `mall.store.employee-channel` | `MALL_STORE_EMPLOYEE_CHANNEL` | 默认 `INTERNAL`；启用 FOAL 门店员工映射时设为 `FOAL` |
| `mall.store.ticket-ttl` / `mall.store.upload-session-ttl` | `MALL_STORE_TICKET_TTL` / `MALL_STORE_UPLOAD_SESSION_TTL` | 一次性 ticket 与手机上传短会有效期 |
| `mybatis-encryptor.password` | `MALL_MYBATIS_ENCRYPT_PASSWORD` | 部署前置密钥；缺失时 mall 服务拒绝启动，不得写入仓库默认值 |

FOAL 相关 `mall.integration.foal.*` 与全部 `FOAL_*` 配置沿用既有矩阵；代客流程启用 FOAL 时还需完成真实沙箱的车型映射、门店/员工映射和受控附件验证。

## 数据库迁移与回滚

全量基线（从零初始化，破坏性，仅用于新库）：

- MySQL 8.4：`script/sql/mysql/8.4/03_polypay_plus_mall.sql`
- PostgreSQL 13.6–14.2：`script/sql/postgresql/13.6-14.2/03_polypay_plus_mall.sql`
- Oracle 12c：`script/sql/oracle/12c/03_polypay_plus_mall.sql`

存量库增量（可重复执行）：

| 数据库 | 增量脚本 | 回滚脚本 |
|---|---|---|
| MySQL | `script/sql/legacy/ry-mall-store-assisted-order.sql` | `script/sql/legacy/ry-mall-store-assisted-order-rollback.sql` |
| PostgreSQL | `script/sql/legacy/postgres/ry-mall-store-assisted-order.sql` | `script/sql/legacy/postgres/ry-mall-store-assisted-order-rollback.sql` |
| Oracle 12c+ | `script/sql/legacy/oracle/ry-mall-store-assisted-order.sql` | `script/sql/legacy/oracle/ry-mall-store-assisted-order-rollback.sql` |

变更内容：

- `mall_order.user_id` 改为可空；新增 `claim_status`、`contact_phone_hash`、`contact_phone_region`、`collection_source` 与认领/状态索引。
- 新增 `mall_order_claim`（`order_id` 与 `claim_request_id` 唯一，记录认领幂等与归属）。
- `store_evidence` 新增 `emergency_contact_relationship`；`mall_goods` 新增 `min_down_payment`。

发布与回滚步骤：

1. 先备份目标 mall 库；确认执行环境为对应方言脚本。
2. 应用增量脚本前确认无依赖旧 `user_id NOT NULL` 的非代客写入路径；增量脚本可重复执行。
3. 按项目发布顺序部署 API 契约、credit、mall、auth、resource 与前端；先配置 `MALL_MYBATIS_ENCRYPT_PASSWORD`、业务时区与链接地址，再按门店开启 `MALL_STORE_ASSISTED_ORDER_ENABLED`。
4. FOAL 先关闭 `FOAL_ENABLED` / `FOAL_NEW_ORDERS_ENABLED` 验证内部门店闭环，再按配置组启用 FOAL 沙箱/生产映射。
5. 出现异常时优先关闭 `MALL_STORE_ASSISTED_ORDER_ENABLED` 或回退 FOAL 配置组，保留已生成订单/认领/证据/交付记录用于查单与恢复；数据库回滚脚本仅用于发布前回退。
6. 回滚脚本会删除认领表与新增列，并要求 `mall_order.user_id` 恢复非空；若已存在未认领代客订单（`user_id IS NULL`），必须先完成数据处置，否则非空约束恢复会失败。

本地验证边界：

- MySQL 动态守卫增量脚本已在本地真实 MySQL 9.2 空库执行两次并验证回滚；PostgreSQL 增量/回滚在 H2 `MODE=PostgreSQL` 中执行两次验证（`StoreAssistedOrderMigrationH2Test`）。
- Oracle 增量/回滚与全量基线已加入静态守卫和必填结构断言；当前环境无 Oracle 12c+ 实例，未在真实 Oracle 上执行，发布到 Oracle 环境前需在 12c+ 测试库完成一次基线与增量/回滚验证。
- 全量基线脚本的 MySQL/PostgreSQL/Oracle 方言差异需在各自目标数据库/CI 容器中做最终语法与执行确认。

## 新增 API 契约

所有响应沿用项目 `R<T>` 包装，错误统一返回业务消息；门店请求只携带门店会话，客户请求只携带商城客户会话，公开上传只携带 `X-Store-Upload-Session` 且不附带任何后台/客户/门店 Token。

### 门店工作台（`/mall/store/workbench`，门店会话）

- `GET /catalog`：在售车型目录（FOAL `PRODUCT` 投影或本地在售商品回退），返回车型、配置、配色、含税价、最低首付、快照时间与来源，不返回库存。
- `POST /orders`：轻量代客建单，请求 `{ requestId, goodsId, quantity: 1, payType: 'FULL'|'INSTALLMENT', customerPhone, customerPhoneConfirm }`；不接收/不要求姓名、证件、首付、期数、VIN。两次手机号必须一致；同一规范化手机号存在在途代客订单时拒绝创建，建单按手机号哈希持锁并在事务提交后释放锁，避免并发创建多笔在途订单；重复 `requestId` 幂等重放。
- `GET /orders/{orderNo}/result`：待客户办理结果 `{ order, claimUrl, appDownloadUrl }`，链接只携带 `orderNo`。
- `POST /orders/{orderNo}/pickup`：提车核销，请求 `{ deliveryRequestId, expectedVersion, vin, identityConfirmed, downPaymentConfirmed, emergencyContactName?, emergencyContactPhone?, emergencyContactRelationship? }`；校验 17 位 VIN（不含 I/O/Q）与两项确认，FOAL 启用时按渠道车辆记录核对，失败保持弹窗输入并允许修改 VIN 后以同一 `deliveryRequestId` 重试；通过后回写订单 VIN、锁定证据并进入既有交付/用信链路。代客订单不能绕过提车核销直接走旧 `/delivery` 交付入口，交付服务入口同样强制校验两项确认。
- 既有 `GET /overview`、`GET /orders`、`GET /orders/{orderNo}`、`GET /orders/{orderNo}/timeline`、证据/上传 ticket/交付与审计端点扩展代客订单投影：概览返回四项 KPI（今日代客下单、待客户办理、待到店提车、本月已交付）与进行中订单；详情返回八节点只读时间线、方案金额、CURP 后四位、完整姓名/手机号（按授权门店会话展示并写查看审计）、`deliverTime`、`updatedAt`。列表、概览进行中订单与详情中的敏感信息查看逐单写 `ORDER_VIEW_SENSITIVE` 审计。
- 敏感字段约束：门店摘要/详情不返回 `pickupCode`、不返回完整 CURP；读取敏感信息、认领、VIN 校验失败、提车确认、紧急联系人保存均写审计。

### 客户账号与短信验证码（`/auth`、`/resource/sms`）

客户账号手机号是代客订单认领的账号依据：只有通过短信验证码验证并写入 `sys_user.phone_number` 的规范化手机号才参与匹配；手机号格式支持墨西哥及国际号码，写入时统一规范化为国家码数字串（例如 `+52 512 123 3333`、`5121233333` 均保存为 `525121233333`），账号唯一性按规范化结果判断。

- `POST /auth/register`：请求 `{ clientId, grantType, phoneNumber, smsCode, password, userType: 'app_user', code?, uuid?, username? }`；手机号与短信验证码必填，`username` 可省略（省略或传入手机号时使用规范化手机号作为账号名），服务端先校验图形验证码（开启时）与短信验证码，再创建客户账号并写入规范化 `phone_number`；验证码错误/过期、号码或账号重复时拒绝且不创建账号。注册开关由系统参数 `sys.account.registerUser=true` 控制，关闭时返回“当前系统没有开启注册功能”。H5 注册页调用同一接口并在成功后把手机号回显到登录页账号栏；账号名与规范化手机号为同一值，后续可按手机号格式或账号名登录。
- `POST /auth/phone/bind`（需登录，请求体加密）：请求 `{ phoneNumber, smsCode }`，校验手机号格式、短信验证码与规范化唯一性后仅更新当前登录用户 `sys_user.phone_number`；不接收 `userId`，不修改订单归属或历史认领记录。`GET /auth/phone`（需登录）返回 `{ bound, maskedPhone }` 供个人中心展示绑定状态。
- 密码登录 `grantType=password` 的 `username` 字段接受账号名或已绑定手机号（带/不带国家码、含/不含分隔符）；先按账号名精确匹配，未命中时按规范化手机号候选查询，无法匹配或匹配到多个账号时拒绝。短信登录 `grantType=sms` 提交 `{ phoneNumber, smsCode }`，按规范化手机号查询账号并校验验证码。
- `GET /resource/sms/code?phoneNumber=...`：校验并规范化手机号，以 `global:captcha_codes:{规范化手机号}` 作为验证码缓存键，调用 SMS4J `config1` 配置发送；发送失败不写入验证码。登录、注册、绑定校验成功后消费验证码，验证码不可重复使用。本地未配置真实短信供应商时可注入开发环境测试凭证，或仅在本地/测试 Redis 中按该键写入验证码完成联调；真实供应商发送成功率属于环境验收项。
- 后台用户管理和个人资料手机号输入放宽为最多 20 字符，允许 `+`、空格、括号和连字符；保存时由 system 服务规范化并按规范化结果查重，不同格式的同一号码视为重复。

### 客户 H5（`/mall/app`，商城客户会话）

- `GET /assisted-orders/pending`：返回当前登录手机号匹配的待认领代客订单列表；“我的订单”页与“我的分期”页在普通订单/分期列表之外展示待认领区块，客户需显式点击认领，加载失败只提示重试、不影响普通列表。
- `POST /assisted-orders/{orderNo}/claim`：请求 `{ requestId }`；按登录手机号规范化哈希匹配并条件更新 `user_id IS NULL`，重复/并发认领幂等；不匹配或非本人一律返回统一“订单不存在或无权访问”语义，不泄露订单存在性；返回 `{ orderNo, payType, status, nextPath, idempotent }`。员工/未登录会话不可代客认领。
- 授信旅程复用 `/purchase-credit/{orderNo}/state|draft|submit|device|behavior/events|offer/confirm|offer/select|offer/renew|offer/sign`，对 `source=STORE_ASSISTED` 且 `user_id=当前客户`、无 `purchaseProcessId` 的订单开放：
  - 无草稿时 `state` 返回待填写（`nextStep=FILL_DRAFT` / `profileSaved=false`）；
  - `POST draft` 首次有效保存以 `orderNo` 为稳定请求号创建授信草稿，超时/未知按请求号查单恢复，不重复创建申请或不伪造自然人档案；
  - `POST offer/select` 请求 `{ requestId, downPayment, term }`：风控最终通过且未确认/未签署时才可调用，首付必须大于 0，校验最低首付/额度/期限约束；额度与期限上限沿用授信核准时的原始值，可在上限内反复重选，生成新方案版本并作废旧未确认方案，回写订单 `down_payment/installment_amount/installment_term`；
  - 未选择方案时确认接口拒绝；选择后方可确认、签署并继续首付/交付/放款状态；`state` 返回订单当前状态供放款中/异常/还款中/已结清展示与跳转。
- 客户 H5 路由 `/shop/purchase/credit/:orderNo` 支持无流程号代客订单；办理链接要求登录并安全回跳，仅允许 `/shop/` 站内路径；手机号不匹配展示统一不存在页。
- `GET /purchase-credit/{orderNo}/state` 增加选方案资格/约束字段（`canSelectPlan`、`planSelectionRequired`、`minDownPayment`、`minApplyAmount`、`maxApplyAmount`、`minTerm`、`maxTerm`、`orderStatus` 等）供 H5 选择步骤与放款/还款展示使用。

## 本地联调与既有账号补齐

1. 配置 `MALL_STORE_CLAIM_BASE_URL=http://localhost:9300/shop/purchase/credit/`（保留尾部 `/`），使门店结果页生成的认领链接指向本地 H5；H5 地址与网关端口按实际环境调整。
2. 确认系统参数 `sys.account.registerUser=true`，并配置 `sms.blends.config1` 的真实或测试短信凭证；本地验证也可在 Redis 写入 `global:captcha_codes:{规范化手机号}`（例如 `global:captcha_codes:525121233333`）作为测试验证码，接口校验成功后该键会被删除。
3. 新客户在 `/shop/register` 填写手机号、短信验证码、密码和图形验证码完成注册；已登录但未绑定手机号的老账号在 `/shop/account` 点击“绑定手机号”输入手机号与短信验证码。绑定成功后无需重新登录即可刷新 `/shop/orders` 或 `/shop/installments` 查看待认领订单。
4. 既有后台账号（例如 `user_name=5121233333` 但 `phone_number` 为空）由管理员在“系统管理 → 用户管理”编辑该用户，填写手机号（`5121233333` 或 `+52 512 123 3333`）并保存，后端会保存为 `525121233333`；客户即可用密码加该手机号任一常见格式登录。客户本人登录后也可在个人中心完成验证码绑定。若手机号已被其他账号占用，保存/绑定会被拒绝，需先核对并处理原账号，不能通过换绑改变已认领订单归属。
5. 使用门店结果页的办理链接进入 `/shop/purchase/credit/{orderNo}`，或直接访问 `/shop/orders` 点击“认领订单”。未绑定手机号或手机号不匹配时不会展示待认领订单，办理链接统一返回“订单不存在或无权访问”。

## 验证记录与环境依赖项

本地离线验证详见 `openspec/changes/upgrade-store-assisted-order-flow/verification.md`。以下项目仍需真实环境或后续变更完成：

- 真实 FOAL 沙箱/生产：车型目录实时字段、手机号占位 `userName`/延迟建单接受度、提车 VIN 校验、交车证据附件（FOAL 是否接受受控短时 URL 或需要其他受控引用）、回调与对账。
- VIN OCR：本期未接入 OCR 供应商，上传/提车 VIN 均为可编辑手工输入；后续接入时只回填并保留人工修改能力。
- 真实手机浏览器摄像头拍摄、真实 OSS 加密上传与短时访问 URL、真实 iPad/PC 门店布局验收。
- 真实 MySQL/PostgreSQL/Oracle 执行基线/增量/回滚脚本（当前 MySQL、PostgreSQL 兼容模式已测，Oracle 仅静态断言）。
- 生产 Nacos 配置成组发布/回滚及门店灰度；关闭新开关后旧 `/store/purchase` 与旧直接单回归由环境阶段确认。
- 与未归档变更 `migrate-store-workbench-foal` 的规格合并：本变更对 `mall/store-workbench` 与 `mall/foal-channel` 的新增能力均为增量需求，不修改该变更既有需求项；归档前需按两份变更共同同步主规格，避免覆盖旧门店工作台/FOAL 基线条目。
