# 离线实现与验证记录

日期：2026-12-20。范围：`migrate-store-workbench-foal` 第 1.2–7.4 项离线实现；第 8 节真实环境任务未执行，继续由 `verify-migrated-business-environments` 4.1–4.4 追踪。

## 1. 实现摘要

### 门店契约、会话与权限

- `folypay-api-mall` 提供员工验证、门店访问校验、公开上传会话、受控文件访问和 auth 审计远程契约；`folypay-api-resource` 提供受控文件契约，相关 API 模块随 reactor 一起编译。
- auth 第一阶段只签发 5 分钟一次性临时上下文（Redis 使用 GETDEL 原子消费）；选店再次由 mall 校验员工、门店映射和启用状态后签发 `STORE_PC` / `store_user` 会话。`@DubboReference` 使用字段注入，避免构造器注入失败。
- 门店请求每次重新检查员工启用状态、门店启用状态、员工门店映射和操作权限；公开上传会话每次检查订单、绑定动作和门店启用状态。
- 登录/选店、建单、出票/换票、证据保存、交付确认/失败/恢复写入 `store_operation_audit`，并提供需要 `store:audit:list` 的订单审计历史接口。
- 前端 `plus-ui/src/store/api/index.ts` 使用真实 Gateway 前缀：`/auth/store/auth/*`、`/mall/store/workbench/*`、`/mall/store/upload/*`、`/resource/store/workbench/files/*`、`/resource/store/upload/files/*`。

### 代客下单、上传证据与交付

- 代客下单用稳定请求号串行并落 `store_order_request` 唯一约束；请求指纹覆盖全部客户/车型/金融字段。门店订单号由 (`storeId`, `requestId`) 稳定派生，授信 `seqNo/partnerReqNo` 也使用同一稳定键，避免回滚重试重复进件或授信结果找不到本地订单。
- FOAL 下单前先校验入口开启和商品/门店/员工映射；FOAL 原始渠道请求在本地订单事务内先落库，提交后派发。
- 上传 ticket 只存 SHA-256，数据库条件更新实现原子兑换；重新出码/撤销失效旧 ticket 和短会；出码串行化防止重号。
- 交付证据不可变追加版本；VIN 与订单一致，必传钢印和四向图片、紧急联系人/授权、首付、授信合同和订单状态统一门禁；FOAL 订单在 precheck 和最终交付前再次查询并核对 VIN、车型和外部订单归属。图片 `resourceRef` 必须包含订单、证据类型和随机 object key。
- 图片 AES 加密存储；浏览器只获得 5 分钟随机访问 key 对应的 `/resource/store/upload/files/content` URL，由 resource 解密后按 PNG/JPEG 返回明文并设置 `no-store`/`nosniff`。
- 交付请求、证据版本、`deliveryRequestId`、Outbox 和确认审计在同一本地事务创建；afterCommit 本地状态使用 `REQUIRES_NEW` 提交。重复交付返回首次记录，不重复触发渠道或用信；渠道最终拒绝后可重新预检并生成新请求号重试，不再被 `order_id` 唯一约束卡死。
- FOAL 交车回包必须匹配外部订单号、原交付请求号和 VIN；2xx 但未终态保持待确认并查单，不直接记失败或触发用信。未派发/超时/悬挂请求由 SnailJob 使用原请求号查单或补发；单条异常不阻塞整批。

### FOAL 渠道、事件、通知与对账

- FOAL 配置启用时校验版本、环境、地址、普通/OAuth 凭证、全部路径、超时、回调和时区；生产拒绝 Mock、非 HTTPS 基础地址和关闭 HTTPS 回调门禁；旧默认地址拒绝。Nacos 模板无地址或凭证默认值。
- 主数据同步按类型锁、分页/时间窗、检查点断点页和一致版本分离；只在 FOAL 原始报文显式给出 `internalId`/`mallGoodsId`/`mallStoreId` 时保存内部映射，不按名称猜测绑定。
- 员工登录严格要求可用 token 和未来到期时间；普通/OAuth 签名、OAuth code 放 body、超时分类和日志脱敏由契约测试覆盖。
- 入站事件校验 HTTPS、时间窗（含事件内时间戳）、nonce/eventId 唯一和订单归属；合法新单交付事实进入统一门禁并防止重复用信；旧系统归属只记录分流，归属不明进入异常队列。
- 出站通知已在业务写入链接入：FOAL 订单授信通过入队签约通知，FOAL 交车确认后在交付状态事务内入队车辆交付通知；稳定 eventId、持久化重试和敏感报文加密沿用 `FoalOutboxService`。
- 对账按业务日和配置时区读取订单、商品和统计；只有外部交付事实、NEW 订单映射、本地交付请求、锁定证据和 VIN 全部匹配才自动恢复原请求，统计差异只保存证据转人工，人工处理不改交易状态。
- Gateway 仅对实际 `FoalEventController` 路径 `/mall/integration/foal/events` 增加最小匿名白名单；未开放不存在的渠道查询或通知路径。

### 门店前端

- `plus-ui/src/store/` 使用独立布局、懒加载路由、独立会话存储键、独立请求包装与 `STORE_PC` 客户端类型；公开上传不读取门店或客户 Token。
- 员工登录/单多店选择/停用门店过滤、切店注销旧 token 并清工作台内存缓存、会话过期清理、FAILED/UNKNOWN 交付重新预检和重试、表单变化换新下单请求号。
- 二维码在 USED 后继续轮询证据、刷新后无原始 ticket 不伪装可扫码；上传 session 吊销按业务消息清理并提示重新扫码；手机前后台恢复保留同版本本地未保存输入。
- 订单状态/进度/缺失项/阻塞项三语展示，概览文案对齐 `repaying` 指标；请求 `Content-Language` 使用门店语言且后台全局提示不污染门店请求。
- 触摸目标、移动布局和语言切换相关样式已补齐。

## 2. 离线验证命令与结果

### 后端全量受影响 reactor

```powershell
.\mvnw.cmd -pl folypay-modules/folypay-mall,folypay-auth,folypay-modules/folypay-resource,folypay-gateway -am test
```

结果：`BUILD SUCCESS`，38 个模块全部测试通过。保存的 Surefire 报告汇总：

| 模块 | 测试数 | 失败/错误/跳过 |
|---|---:|---:|
| `folypay-mall` | 223 | 0 / 0 / 0 |
| `folypay-auth` | 3 | 0 / 0 / 0 |
| `folypay-resource` | 21 | 0 / 0 / 0 |
| `folypay-gateway` | 2 | 0 / 0 / 0 |
| `folypay-credit`（依赖链回归） | 206 | 0 / 0 / 0 |

另执行定向联动命令（`Store*Test,*Foal*Test,StoreAuthServiceTest,RemoteMallServiceImplTest,GatewayIntegrationConfigTest`）：77 tests，0 failures/errors。

重点故障测试：

- `StoreDeliveryOfflineFaultH2Test`（3 tests）：真实 H2 + MyBatis + Spring 事务。覆盖内部交付 afterCommit 状态/订单/Outbox/审计提交、重复交付不再调用 credit、FOAL 先持久化待派发请求、交车在事务提交后确认并入队通知、FOAL 交车超时保持 PROCESSING/REMOTE_RESULT_UNKNOWN 后由 SnailJob 原请求查单恢复且只触发一次用信。
- `StoreWorkbenchMigrationH2Test`（2 tests）：PostgreSQL/MySQL 增量与回滚脚本、原子兑换唯一约束和 12 线程并发兑换仅 1 个成功。
- `FoalChannelMigrationH2Test`（2 tests）：FOAL PostgreSQL/MySQL 增量、唯一约束/快照幂等及回滚。
- `FoalChannelServiceTest`（9 tests）：未派发请求恢复、超时原号查单、2xx 非终态保持 PENDING、错单/缺请求号/VIN 拒绝、本地映射失败恢复、重复请求不重复 POST。
- `StoreEvidenceFileServiceTest`（6 tests）：加密存储、类型路径、短期授权 URL、PNG/JPEG 解密字节和响应头、过期/跨订单/篡改 key 拒绝。
- 其余 `Store*Test` / `*Foal*Test` 覆盖认证双阶段、门店权限、下单幂等、证据门禁、Outbox、同步、入站验签/时间窗/重放/分流、对账门禁、脱敏日志、网关配置与契约。

### 前端检查与构建

```powershell
pnpm exec vitest run src/store
pnpm exec vue-tsc --noEmit --pretty false
pnpm run lint
pnpm run build:dev
```

结果：

- Vitest：9 files，70 tests passed，0 failed。
- TypeScript：exit 0。
- lint：0 warnings / 0 errors。
- build:dev：成功，3597 modules transformed，生成产物。
- 覆盖独立会话/切换门店清理、登录两阶段、下单幂等与改表单换请求号、交付超时查单/失败重试/乱序不回退、ticket 生命周期/倒计时/USED 续轮询、手机恢复脏输入/空草稿/短会吊销、三语展示标签、API 路径与请求头隔离。

### OpenSpec 结构校验

```powershell
openspec validate migrate-store-workbench-foal --strict
```

结果：`Change 'migrate-store-workbench-foal' is valid`。

## 3. 规格、实现与测试对应

| 任务组 | 主要实现/证据 |
|---|---|
| 1.2–1.3 | API `RemoteStoreEmployeeService`、`RemoteStoreUploadSessionVo`、`RemoteStoreFileService`；`StoreAuthServiceTest`、`StoreWorkbenchMigrationH2Test`、`FoalChannelMigrationH2Test` |
| 2.1–2.4 | `folypay-auth/.../store/*`、`StoreEmployeeService`、`StoreAccessService`、`StoreOrderService`、`StoreUploadService`；`StoreAuthServiceTest`、`StoreAccessServiceTest`、`StoreOrderServiceTest`、`StoreUploadServiceTest`、前端 progress/session 测试 |
| 3.1–3.4 | ticket/session/evidence 服务与 Mapper、`StoreWorkbenchFileController`、resource `StoreEvidenceFileService/Controller`；上传/证据/资源/Migration 测试 |
| 4.1–4.4 | `StoreDeliveryService`、`StoreAuditService`、`StoreDeliveryReconcileJob`、`MallOrderServiceImpl`；`StoreDeliveryOfflineFaultH2Test` 与 delivery 单测 |
| 5.1–5.7 | `integration/foal/**`、`RemoteMallServiceImpl` 通知入队、Nacos/Gateway 配置；`Foal*Test`、`MallFoalDeliveryFactHandlerTest`、`GatewayIntegrationConfigTest`、`docs/integration/external-api-matrix.md` |
| 6.1–6.6 | `plus-ui/src/store/**`、`permission.ts`、`store/utils/request.ts`；70 个 Vitest 用例、vue-tsc、lint、build:dev |
| 7.1–7.4 | 上述后端全量 reactor、前端四项检查、故障测试组合和严格 OpenSpec 校验；本条记录 |

## 4. 未执行的环境验收与边界

- 第 8 节 8.1–8.4 保持 `[ ]`：没有发布开发/测试 Nacos，没有真实 FOAL 沙箱凭证、真实手机/PC、真实共享回调分流、门店灰度或生产回滚证据。这些仍由 `verify-migrated-business-environments` 统一追踪，不能把本记录或离线 Mock/H2 测试表述为生产可用。
- 没有连接真实 MySQL/PostgreSQL 实例；脚本通过 H2 兼容模式执行验证，真实数据库驱动/DDL 差异、Redis、Nacos、SnailJob 调度和实际多实例竞争仍需环境验收。
- FOAL 客户端签名样本为合成样本；供应商真实报文、RequestId 查单过滤、回调头/HTTPS 终止方式和真实凭证需沙箱验收。
- 生产映像 URL 需配置 `INTEGRATION_PUBLIC_GATEWAY_BASE_URL`；未配置时 resource 返回相对 `/resource/...` 地址，要求在网关同源部署。
- 前端测试在 Node 环境执行 store/纯逻辑/编译与源码契约断言，不等同真实浏览器组件生命周期、视觉布局、真机扫码或浏览器兼容性验收。
- FOAL 渠道调用审计目前聚合记录在渠道请求/Outbox/事件表及脱敏日志，未新增逐尝试独立审计表；真实环境验收需结合日志平台复核调用次数与耗时。
