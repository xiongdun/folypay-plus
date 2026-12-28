# 离线实现与验证记录

日期：2026-12-28。范围：`upgrade-store-assisted-order-flow` 第 1–7 节离线实现与验证。真实 FOAL 沙箱/生产、真实手机摄像头/OSS、真实 Oracle 实例与生产 Nacos 灰度仍属环境验收项，记录在第 4 节，不能以本地 H2/Mock/Playwright 结果替代生产可用结论。

## 1. 实现摘要

### 1.1 数据库迁移与配置

- 全量基线更新：`script/sql/mysql/8.4/03_polypay_plus_mall.sql`、`script/sql/postgresql/13.6-14.2/03_polypay_plus_mall.sql`、`script/sql/oracle/12c/03_polypay_plus_mall.sql`，包含可空 `user_id`、`claim_status`、`contact_phone_hash`、`contact_phone_region`、`collection_source`、`mall_order_claim`、证据关系列和商品最低首付列。
- 存量库增量与回滚：`script/sql/legacy/ry-mall-store-assisted-order*.sql`（MySQL 动态守卫）、`script/sql/legacy/postgres/ry-mall-store-assisted-order*.sql`、`script/sql/legacy/oracle/ry-mall-store-assisted-order*.sql`（PL/SQL 守卫）。
- Nacos 模板新增 `mall.store.assisted-order.enabled`、`business-zone-id`、`vin-image-required`、`claim-base-url`、`app-download-url`、`assisted-default-term` 等配置；文档见 `docs/integration/store-assisted-order.md` 与 `docs/integration/configuration.md`。

### 1.2 后端代客订单、认领与目录

- `StorePhoneNormalizer` 统一 E.164 规范化与 SHA-256 哈希；同一规范化手机号存在在途代客订单时拒绝新建（终态释放），并按规范化手机号哈希在数据库事务提交前持有分布式锁，避免并发建单绕过在途校验。
- `StoreOrderService` / `AppOrderServiceImpl` 支持 `STORE_ASSISTED` 订单：`user_id IS NULL`、`claim_status`、全款/分期两种付款方式；建单不收集姓名/证件/首付/期数/VIN，不调用旧同步授信；全款订单记录收款来源并跳过授信。
- `StoreAssistedClaimService` + `AppAssistedOrderController` 实现待认领查询与手机号认领：条件更新 `user_id IS NULL`、请求号幂等、并发唯一、`mall_order_claim` 归属记录、统一不存在/无权访问错误；未认领订单对客户不可见。
- `StoreCatalogService` 提供车型目录投影：FOAL 启用时读取已同步 `PRODUCT`（配置/配色/含税价/最低首付/快照时间，不返回库存），关闭时回退本地在售 `mall_goods`。
- `StoreOrderService` 结果接口返回订单摘要、只携带 `orderNo` 的客户办理链接与下载地址；摘要/详情/列表/概览返回完整姓名手机号、车型多语言名、方案金额、更新时间与 CURP 后四位，不返回 `pickupCode` 或完整 CURP，并对列表、概览与详情中的敏感查看逐单写审计。

### 1.3 授信旅程与选方案

- `PurchaseCreditJourneyService` 放宽归属校验：流程订单或 `source=STORE_ASSISTED` 且已绑定当前客户的订单均可访问；未认领/非本人统一拒绝。
- `VersionedCreditGrantServiceImpl` 增加 `FILL_DRAFT` 状态与 `selectOffer`：无草稿返回待填写；首次有效保存以 `orderNo` 为稳定请求号创建授信草稿并支持超时恢复；选方案要求首付大于 0，校验风控最终通过、确认/签署状态、最低首付/额度/期限约束，使用授信核准时的原始额度/期限上限并保留风控通过时间，支持在核准上限内反复重选首付与期数后生成新方案版本并作废旧未确认版本，回写订单首付/分期金额/期数；未选方案时确认被阻断。
- `RemoteCreditService` / `RemoteCreditGrantStateVo` / `RemoteCreditOfferSelectBo` 暴露选方案资格、约束、只读摘要（含 CURP 后四位）与订单当前状态。

### 1.4 八节点、FOAL 与提车核销

- 代客订单时间线由信贷状态与本地交付/证据事实推导八节点（已推送 → 客户提交资料 → 人脸核身 → 风控通过 → 客户选定方案 → 电子合同签署 → 待到店提车 → 提车完成），只读且不回退。
- 概览返回四项 KPI 与进行中订单（按更新时间倒序，业务时区配置控制今日/本月边界）。
- `StorePickupService` + `StoreWorkbenchController#pickup` 将 VIN 采集后置到提车：校验 17 位且不含 I/O/Q、两项确认；FOAL 启用时调用车辆信息查询校验 VIN/车型/归属，失败返回可区分错误并保留弹窗允许修改 VIN 后重试；通过后回写订单 VIN、锁定证据、调起既有交付/用信链路；旧 `/delivery` 入口拒绝代客订单，代客订单只能经提车核销确认流程进入交付，全款与分期提车后状态展示按实际放款状态区分。
- 代客订单时间线仅在客户实际选定首付与期数后标记方案完成，提车完成后保留“待到店提车”已达成节点；客户 H5 代客订单在放款成功/结清后进入借据与还款视图，放款中/放款异常展示实际订单状态。
- `StoreEvidenceService` 调整必传项为 `STAMP/FRONT/REAR/LEFT/RIGHT`，VIN 图片/紧急联系人/授权不再阻断，新增联系人关系字段与版本化证据；PC 出码面板在已有照片后切换为缩略图/VIN 展示。
- `StoreAssistedClaimService` 在认领事务内持久化 FOAL 待派发请求，提交后使用原门店稳定请求号延迟建 FOAL 单；姓名缺失时用规范化手机号作为 `userName` 占位值，不伪造姓名；超时/未派发由既有 FOAL 查单/Outbox 按原请求号恢复，不重复建单。
- FOAL 适配补全商品目录投影、按提车录入 VIN 校验/交车与证据映射；`StoreAuditService` 普通操作审计加入调用方事务，VIN 校验失败等失败审计使用 `recordIndependent` 独立事务确保回滚后仍留痕。

### 1.5 门店工作台前端

- 登录页支持多门店弹窗（门店名 + 地址）、按员工记忆上次门店、单店直进与统一“账号或密码不正确”；`StoreHeader` 移除切店入口，保留退出与安全重选逻辑。
- 三步轻量建单向导：车型/配置/配色目录卡、全款/分期选择、手机号两次校验、草稿恢复、幂等提交与在途拒绝提示；修复手机号步骤“下一步”未校验/未前进到确认步骤的问题。
- 待客户办理结果页展示订单摘要、可配置办理链接二维码/复制/打开/下载与三步说明，不预填首付/期数。
- 概览四项 KPI 与进行中订单表；订单详情八节点只读时间线、方案/金额、CURP 后四位、完整手机号姓名、复制办理链接与提车入口；提车核销弹层（身份/首付勾选、手工 VIN、可选紧急联系人关系、FOAL 错误就地修改原请求重试）；提车完成单按全款成功/放款处理中/放款成功/放款异常区分并支持打印。
- 手机上传页三步：VIN 可跳过/手工编辑（跳过时清空未完成输入） → 钢印与四向照片（缺项阻断）→ 核对与紧急联系人，PC 出码面板与手机缩略图回显；三语 i18n 与状态标签同步更新。

### 1.6 客户 H5 前端

- “我的分期”列表增加待认领代客订单提示与认领按钮（修复按钮点击参数名遮蔽函数的问题）；按登录手机号匹配，认领幂等并写稳定请求号；路由对 `STORE_ASSISTED` 无流程订单进入 `/shop/purchase/credit/:orderNo`，旧旅程遇到流程订单仍正确转跳；代客订单放款成功/结清后，分期列表、订单详情与旧旅程统一分流到借据与还款页。
- 授信页支持无流程号代客订单、`FILL_DRAFT` 资料表单、选首付/期数步骤与方案确认门禁（未选方案时禁用确认按钮与提示）；首付必须大于 0；提车后按订单状态展示放款中/放款异常/还款中/已结清并跳转还款视图；`confirmOffer` 门禁与按钮可用性共用 `canConfirmCreditOffer`，修复 mock 缺失 `offerVersion` 时的陈旧契约并补齐三语 `credit.title`。
- 登录安全回跳仅保留受控 `/shop/` 路径，不传播一次性 code/支付参数/令牌；手机号不匹配展示统一不存在页。

## 2. 验证命令与结果

### 后端

```bash
mvn -q -o -pl folypay-modules/folypay-mall -am test
mvn -q -o -pl folypay-modules/folypay-credit,folypay-auth -am test
mvn -q -o -pl folypay-modules/folypay-mall -am test -Dtest=StoreAssistedOrderMigrationH2Test -Dsurefire.failIfNoSpecifiedTests=false
```

结果：

- `folypay-mall` 全量 365 tests 通过（0 failures/errors/skipped；含评审修复回归：手机会话锁与事务提交顺序、旧交付入口拒绝代客订单、提车双确认门禁、时间线方案/待提车节点、列表/概览敏感查看审计、审计事务回滚语义、代客还款旅程投影、零首付拒绝；并含 `StoreAssistedLifecycleH2Test`、`StoreAssistedOrderServiceTest`、`StoreAssistedClaimServiceTest`、`StoreCatalogServiceTest`、`StorePhoneNormalizerTest`、`StorePickupServiceTest`、`StoreAuditServiceTest`、`StoreDeliveryAssistedTest`、`StoreAssistedOrderMigrationH2Test`、`FoalStoreChannelAdapterTest`、既有 `Store*`/`FOAL*` 回归）。其中修复了 `PurchaseProcessH2IntegrationTest` 并发幂等断言（原断言把幂等重读误计为失败，现验证仅落一条流程且所有成功结果指向同一流程；该测试此前在全量运行时偶发失败）。
- `folypay-credit` 461 tests 与 `folypay-auth` 3 tests 全量通过（0 failures/errors/skipped；含方案重选原始额度/期限上限与风控通过时间保留、状态约束回归）；修复 `VersionedCreditGrantDispositionTest` 因本机系统时区与业务时区不同导致的 `validUntil` 裸 `LocalDateTime` 比较误报（测试改为按同一绝对时刻比较，不改变业务代码）。
- `StoreAssistedLifecycleH2Test`（2 tests，真实 H2/MyBatis/Spring 事务）：覆盖全款代客订单建单→认领→证据→提车完成且无授信/FOAL 副作用；分期订单 FOAL 延迟建单/超时恢复、草稿首次保存超时恢复不重复创建、方案选择覆盖订单金额、确认/签署、VIN 校验失败审计持久化、修改 VIN 后提车、交付超时查单恢复、仅触发一次用信、最终放款成功与八节点时间线。
- `StoreAssistedOrderMigrationH2Test`（3 tests）：PostgreSQL 增量/回滚在 H2 PostgreSQL 模式重复执行并校验结构恢复；MySQL 动态守卫脚本静态检查与三套全量基线结构断言；Oracle 增量/回滚/基线守卫与结构断言。MySQL 增量脚本另在本地 MySQL 9.2 空库实际执行两次并验证回滚。

### 前端

```bash
cd plus-ui
npx vitest run src
npx vue-tsc --noEmit -p tsconfig.json
npm run build
npx playwright test
```

结果：

- Vitest：44 files / 450 tests passed（含新增 `assisted-flow.spec.ts`、`assisted-claim-credit.spec.ts` 及既有组件/逻辑回归，覆盖代客还款分流、授信页放款状态与零首付校验、跳过 VIN 清空输入）。
- TypeScript：`vue-tsc --noEmit` 通过。
- 生产构建：`npm run build` 成功。
- Playwright：32 tests passed（含新增 `e2e/store-assisted-flow.spec.ts` 4 tests：门店多店登录→三步建单→结果页二维码/链接→详情八节点→完成页；提车弹窗手输 VIN→校验失败保留输入原请求重试→完成；375px 手机上传页跳过 VIN→缺失钢印/四向阻断→上传后手动编辑 VIN；客户 H5 待认领→认领→选择首付/期数→确认授信方案；以及既有 28 tests 回归）。开发环境 `VITE_APP_ENCRYPT=true`，E2E 拦截接口时使用开发配置中的请求解密私钥解码门店加密写请求后校验命令要素；页面使用独立浏览器会话与 Mock API，不代表真实后端/FOAL 联通。

### OpenSpec

```bash
openspec validate "upgrade-store-assisted-order-flow" --strict
openspec status --change "upgrade-store-assisted-order-flow"
```

结果：`Change 'upgrade-store-assisted-order-flow' is valid`；`openspec status` 显示 4/4 artifacts complete；`openspec instructions apply` 为 `all_done`（33/33）。

## 3. 任务与证据对应

| 任务组 | 主要实现/验证证据 |
|---|---|
| 1.1–1.2 | 三套全量基线 + MySQL/PostgreSQL/Oracle legacy 增量与回滚；`StoreAssistedOrderMigrationH2Test`；本地 MySQL 9.2 实跑两次与回滚；`docs/integration/store-assisted-order.md` 迁移/回滚步骤 |
| 2.1–2.5 | `StorePhoneNormalizer`、`StoreOrderService`、`AppOrderServiceImpl`、`StoreAssistedClaimService`、`AppAssistedOrderController`、`StoreCatalogService`、`StoreWorkbenchController`；`StoreAssistedOrderServiceTest`、`StoreAssistedClaimServiceTest`、`StorePhoneNormalizerTest`、`StoreCatalogServiceTest`、`StoreOrderServiceTest`、`AppOrderServiceImplTest`、`StoreAssistedLifecycleH2Test` |
| 3.1–3.5 | `PurchaseCreditJourneyService`、`VersionedCreditGrantServiceImpl#state/saveDraft/selectOffer`、`RemoteCreditService`、`AppPurchaseCreditController`；`PurchaseCreditJourneyServiceTest`、`VersionedCreditGrantServiceImplDraftTest`、`StoreAssistedLifecycleH2Test`、既有分期授信回归、前端 `assisted-claim-credit.spec.ts` |
| 4.1–4.6 | `StoreOrderService` 八节点/概览/敏感投影、`StorePickupService`、`StoreEvidenceService`、`StoreAssistedClaimService` FOAL 延迟建单、`FoalStoreChannelAdapter`、`StoreAuditService`；`StorePickupServiceTest`、`StoreEvidenceServiceTest`、`StoreDeliveryAssistedTest`、`StoreAuditServiceTest`、`FoalStoreChannelAdapterTest`、`StoreAssistedLifecycleH2Test`、`StorePhoneNormalizerTest` |
| 5.1–5.7 | `plus-ui/src/store/**`（登录/选店、建单向导、结果页、概览、详情、提车弹层、完成页、上传页、出码面板、三语）；`assisted-flow.spec.ts`、Playwright `store-assisted-flow.spec.ts`、`vue-tsc`、`npm run build` |
| 6.1–6.3 | `plus-ui/src/shop/**`（认领列表、路由、授信页选方案/FILL_DRAFT、登录安全回跳、三语）；`assisted-claim-credit.spec.ts`、Playwright 认领到确认方案用例、既有 `installment-purchase-flow.spec.ts` 回归 |
| 7.1–7.5 | Nacos 模板与属性类；修复 `PurchaseProcessH2IntegrationTest` 偶发并发断言；`StoreAssistedLifecycleH2Test`；Vitest/TypeScript/build/Playwright 全套；`docs/integration/store-assisted-order.md`、`docs/integration/configuration.md`、`docs/integration/external-api-matrix.md`；`openspec validate --strict` 与 `openspec status` |

## 4. 未执行的环境验收与边界

- 未连接真实 Oracle 12c+ 实例：Oracle 增量/回滚与基线只做静态守卫/结构断言和语法审阅；发布前需在 Oracle 12c+ 测试库执行一次基线与增量/回滚并保留输出。PostgreSQL 增量/回滚在 H2 PostgreSQL 模式验证，真实 PostgreSQL 驱动/DDL 差异建议在 CI/测试库复核；MySQL 增量与回滚已在本地 MySQL 9.2 验证。
- 未连接真实 FOAL 沙箱/生产：手机号占位 `userName`/延迟建单是否被接受、提车 VIN 查询的真实返回、FOAL 是否接受受控短时附件 URL、真实门店/员工映射、回调与对账均待环境验收；真实 `FOAL_ENABLED` 保持默认关闭，不标 `ACTIVE`。
- VIN OCR 本期未接入，PC 提车弹层与手机上传页均按人工输入/编辑实现；后续接供应商时保留人工可改。
- 未在真实手机摄像头/真实 OSS 环境验证拍照上传、加密文件回显与短时访问 URL；Playwright 使用合成 PNG 与 Mock 上传/URL 接口。
- 未发布真实 Nacos 做门店灰度与开关回滚演练；关闭 `MALL_STORE_ASSISTED_ORDER_ENABLED` 的行为由代码与单测/静态契约覆盖，仍需发布环境确认旧 `/store/purchase`、旧直接单与存量订单回归。
- 与未归档变更 `migrate-store-workbench-foal` 的规格协调：本变更新增 `mall/store-workbench`、`mall/foal-channel` 需求项且修改 `mall/order`、`mall/installment`、`mall/installment-journey`、`credit/grant`；未修改 `migrate-store-workbench-foal` 文件。两份变更归档前需将各自增量合并到主规格，保留 `migrate-store-workbench-foal` 既有门店会话/上传/证据/FOAL 能力与本变更的新代客流程要求；真实 FOAL 环境项仍由既有环境验收变更追踪。
