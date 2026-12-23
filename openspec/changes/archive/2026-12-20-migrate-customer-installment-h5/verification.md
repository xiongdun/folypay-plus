# 验证记录

## 验证范围

本记录对应 2026-12-19 当前工作区的实际代码与离线测试。没有真实身份供应商、真实 OSS、目标 MySQL/PostgreSQL、生产 Nacos、公网回调、真机或灰度证据；本变更不得据此声明生产可用。

## 后端最终回归

执行：

`mvn -pl folypay-modules/folypay-mall,folypay-modules/folypay-credit,folypay-modules/folypay-risk,folypay-modules/folypay-resource -am test`

结果：`BUILD SUCCESS`。当前 Surefire 报告：

| 模块 | 用例 | 失败 | 错误 | 跳过 |
|---|---:|---:|---:|---:|
| mall | 161 | 0 | 0 | 0 |
| credit | 194 | 0 | 0 | 0 |
| risk | 233 | 0 | 0 | 0 |
| resource | 15 | 0 | 0 | 0 |

`InstallmentH5OfflineFaultIntegrationTest` 实际发现并执行 5 个跨模块场景：

1. 进件超时及处理中在关闭新单后按原 requestId 恢复，不增加客户、申请或风险 Outbox。
2. 供应商成功但本地 KYC 保存失败后按原 verificationRequestId 恢复，供应商调用不重复，证据完整后才通过 KYC。
3. 风险补件、旧决策、重复/迟到结果和通知不重复产生合同、额度或状态回退。
4. risk 补件项目、截止时间、状态和 expired 经 credit 到 mall 一致传递，旧申请不串补件。
5. 重复签约无副作用；v1 修订 v2 后必须重新确认方案；当前合同按最新签署版本读取，v1 事实保留；关闭新单后合同和还款只读可用。

身份 H2 测试 `IdentityVerificationServiceImplH2Test` 实际执行 17 项，覆盖申请隔离、OCR 历史、证件变更、阈值边界、授权撤回、技术失败、供应商恢复、补件正常/重复/超时/过期/越权和重评关联。

## 前端最终回归

- `pnpm --dir plus-ui exec vitest run`：10 个测试文件、101 项用例全部通过。
- `pnpm --dir plus-ui exec vue-tsc --noEmit`：通过。
- `pnpm --dir plus-ui lint`：0 warnings、0 errors。
- `pnpm --dir plus-ui build:dev`：通过。
- 浏览器仅使用合成投影：375px 与 1440px 无横向溢出，主要目标至少 44px；未调用真实供应商、客户或交易。
- 代码扫描未发现后台 getInfo/getRouters 请求、敏感日志/analytics 或客户上传 customerId 参数。

## 规格与任务追踪

- `mall/installment-journey` 的旅程投影、归属、草稿、资料、授权、进件幂等、风险补件、方案合同、资金状态、会话和多语言要求均有上述后端或前端证据。
- `credit/identity-verification` 的申请隔离、OCR、活体/人脸、KYC、证据、受控存储和恢复要求均有离线测试证据；生产供应商和公网通知不在已完成证据内。
- `openspec validate migrate-customer-installment-h5 --strict` 已通过，但 7.4 保持未完成：真实供应商回跳/通知及其白名单尚无对应实现证据，不能用“规格结构通过”替代全部规格验收。

## 保持未完成的任务

- 1.3：草稿、提交、验证请求和验证结果的脚本及回滚已编写；2026-12-20 续作核对发现回调事件表缺失，已补充 `credit_identity_callback_event` 的 MySQL/PostgreSQL 增量及回滚语句。目标 MySQL/PostgreSQL 的唯一约束、版本、敏感字段和索引仍未在真实目标库验证，因此本任务保持未完成。
- 3.4：未选择 Kynect/ChromaLive 或 YLJZ 首个真实供应商，未实现或联通真实适配器。
- 4.1、4.2：未选择真实供应商，不创建空回调或假验签端点；实际回跳、一次性 code、通知重放和最小白名单待真实协议落地。
- 7.4：严格校验已通过，但完整规格证据核对仍有上述缺口。
- 8.1–8.4：真实环境、真机、联合支付和灰度统一延期到 `verify-migrated-business-environments`，当前均未执行。

## 2026-12-20 回调事件表续作

- 在 `script/sql/ry-credit-identity-verification.sql`、`script/sql/postgres/postgres_ry_credit_identity_verification.sql` 增加 `credit_identity_callback_event`，并在对应回滚脚本中增加删除语句。
- 表以 `provider + event_key_hash` 唯一约束阻止同一供应商的一次性 code 或事件重复入库，保存事件种类、验证/订单归属、接收和处理状态、加密报文及校验哈希、乐观锁版本和恢复索引。
- 已静态核对两种数据库脚本的列定义顺序一致，回滚均包含新表；没有可用的 MySQL/PostgreSQL 目标实例，尚未执行目标库验证。真实回跳/通知的验签、消费、补偿和白名单实现仍由 3.4/4.1/4.2 阻塞。

## 2026-12-20 Kynect 真实适配离线进展

- 业务确认首个真实供应商为 Kynect / ChromaLive；尚未提供真实凭据或沙箱环境，以下仅为本地 HTTP 桩契约结果。
- `KynectIdentityClientContractTest` 实际执行 6 项，覆盖自然排序签名向量、OCR multipart 的 authorize 无 body sign、base64 OCR/人脸比对的原文签名、ChromaLive 独立账号及 4005 签名口径单次重试、OAuth token 缓存与过期刷新、传输错误仅暴露脱敏错误码；0 失败。
- `IdentityVerificationServiceImplH2Test` 回归 17 项、`IdentityVerificationProviderProfileTest` 回归 3 项，0 失败。
- 已新增 Kynect 适配器：OCR、人脸比对、托管活体地址及 ChromaLive 原会话查单；新增最佳帧受控引用和供应商原始响应保存路径。尚缺真实供应商响应样本、真实 token/签名联调及托管回跳完整闭环，因此 3.4、7.4 仍不勾选。

## 2026-12-20 回跳持久化与最小网关白名单

- 新增 `credit_identity_callback_event` 的实体、Mapper 与 `IdentityCallbackService`：先以规范化 `request_id` 哈希落库，再核验稳定 `biz_num` 是否为当前有效 KYNECT 活体验证；首次核验调用供应商查单，同会话重放直接返回原事件，不同供应商请求号冲突与归属不明事件进入异常状态且不推进 KYC。
- 新增公开回跳控制器 `/integration/identity/kynect/return`；Gateway 只增加精确白名单 `/credit/integration/identity/kynect/return`。
- `IdentityVerificationServiceImplH2Test` 实际执行 18 项，新增测试证明首次回跳推进、重复回跳不再调用供应商、未知归属只落异常事件；0 失败。`GatewayIntegrationConfigTest` 2 项通过，确认未增加通用 callback/notify 或通配路径。
- 尚未实现 RECEIVED 事件的补单作业、真实本地故障恢复联调以及匿名/非法参数的独立 MVC 安全测试；4.1、4.2 仍不勾选。前端托管跳转和真实环境任务继续待办。

## 2026-12-20 回跳补偿、托管跳转与最佳帧传递

- 新增 `IdentityCallbackRecoveryJob` 与 `IdentityCallbackService.recoverPending`，有限批次恢复已持久化的 RECEIVED 事件，只按原供应商会话查单；H2 测试证明恢复不增加 `startCount`、沿用原 `requestId`，最终将事件转为 PROCESSED。
- 前端收到服务端一次性 `actionUrl` 后只保存在内存并立即消费；仅允许 HTTPS、无内嵌凭据、主机精确命中 `VITE_APP_SHOP_IDENTITY_PROVIDER_HOSTS` 的地址。不存在桥时浏览器走托管页，受信原生桥保持优先。
- LIVENESS 发起不再要求用户先上传影像；后续验证绑定同申请有效 OCR 的证件指纹。ChromaLive 成功查单保存的最佳帧受控引用经旅程回传，`FACE_MATCH` 自动使用该帧与 OCR 证件正面照，不接收客户端任意第二张照片。
- 当次测试：后端身份 H2 与回跳恢复 19 项、Kynect 协议 6 项、Gateway 白名单 2 项全部通过；`plus-ui` 分期 6 个测试文件 78 项全部通过，`vue-tsc --noEmit` 通过。
- 仍缺真实供应商样本、真实凭据/沙箱联调、独立匿名/非法参数 MVC 安全用例及真实环境证据；任务清单继续按真实完成度保持未勾选。

## 2026-12-20 离线安全验收与任务勾选

- `KynectIdentityVerificationProviderTest` 2 项通过：使用本地 HTTP 桩执行适配器，验证托管活体发起只返回一次性地址、ChromaLive 成功结果保存加密最佳帧引用和原始响应引用、OCR 读取受控解密影像并保存原始响应。
- `IdentityCallbackControllerSecurityTest` 2 项通过：精确 GET 路由、匿名业务核验、缺少必需参数在进入服务前返回400、扩展路径404；H2 回跳测试补充已终态验证收到新会话时只落异常事件、不重新查单，非法参数被拒绝。
- Kynect 协议测试覆盖签名错误4005单次签名口径重试、非法签名/错误响应脱敏、token过期刷新；Gateway 测试确认只开放两个精确集成路径且不含通用callback/notify。
- 因此勾选4.1、4.2；3.4仍需真实供应商样本、真实凭据和沙箱联调，7.4仍受3.4、1.3及真实环境证据缺口阻塞，保持未勾选。
