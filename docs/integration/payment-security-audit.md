# 真实支付渠道迁移：敏感配置与日志脱敏检查证据

检查日期：2026-12-20  
范围：`migrate-real-payment-channels` 新增/修改的支付代码、SQL、Nacos 模板、Gateway 过滤器和前端支付投影。本文只记录路径、配置键和结论，不记录任何实际密钥或敏感样本。

## 检查结果

| 检查项 | 结果 | 证据 |
|---|---|---|
| 回调原始报文落库 | 通过 | `PaymentCallbackServiceImpl` 仅在原始字节验签成功后，经 `PaymentPayloadCipher` 使用环境 `CREDIT_PAYMENT_PAYLOAD_KEY` 做 AES 加密后写入 `credit_payment_event.payload_data`；`CreditPaymentEventVo` 不返回该字段。`PaymentCoreIntegrationTest.signedCallback...` 断言密文不含支付单号且可用配置密钥还原原始报文。 |
| 技术尝试/API 报文 | 通过 | `credit_payment_attempt` 只落请求摘要、耗时、标准结果、脱敏渠道状态/错误；VO 不暴露请求/响应原文引用。`listEvents`/`listAttempts` 仅返回脱敏投影。 |
| 完整 CLABE / 卡号 | 通过 | 放款收款 CLABE 仅作为运行时 `PaymentChannelRequest.settlementClabe` 传给渠道，不写入 `credit_payment_order`、尝试、事件、Outbox 或日志；新放款主链不写 `LoanContract.disburseClabe`。`PaymentPrivacy.safe` 对异常/失败摘要中的 18 位 CLABE、16 位卡号及 secret/token 键值做遮盖。 |
| 支付指令展示 | 通过 | 渠道 `paymentInstruction` 入库前经过 `PaymentPrivacy.safe(…, 2000)`；`payUrl` 只接受带主机的 http/https 且长度受限，拒绝脚本/换行；前端另做 HTTPS/同源安全校验，不适用 `v-html`。 |
| 日志 | 通过 | 支付代码日志仅包含支付交易/事件主键、业务类型、状态、错误分类和耗时等脱敏字段；检索未发现记录 CLABE、卡号、token、secret、原始请求/响应 body 的日志调用。Gateway `GlobalLogFilter` 对精确支付回调路径跳过请求日志（与 FOAL 原始报文验签相同），避免代理层打印完整支付报文/账户信息。 |
| Nacos 支付配置 | 通过 | `folypay-credit.yml` 的 `credit.payment.*` 凭证、地址、商户、路径均无明文默认值：`${CREDIT_PAYMENT_*:}` 或安全的 false/空/时区/超时默认；缺失凭证/商户/路径由 `PaymentSafetyValidator` 拒绝。错误仅包含配置键，不含配置值。 |
| 生产 Mock 隔离 | 通过 | `MockPaymentChannelGateway` 与旧 `MockPaymentServiceImpl` 同时要求非 prod Profile + `credit.payment.mock.enabled=true`；`PaymentSafetyValidator` 在生产 Profile 拒绝 Mock/`SIM` provider 或启用 Mock/SIM 渠道。测试见 `CashierPaymentContractTest`、`NonProductionImplementationProfileTest`。 |
| 回调防重与越权 | 通过 | 签名字段 `eventId/merchantId/channel/version` 由原始 body 提供并校验头部一致性；时间窗、nonce、商户/渠道/版本校验在落事件前拒绝无效请求；`(channel,event_id)` 与 `(channel,merchant_id,nonce)` 数据库唯一约束；旧商户/旧版本只记录 LEGACY 不处理，归属不明进入 EXCEPTION。 |
| 金额与交易安全 | 通过 | 拒绝非 MXN、金额≤0 或超过最小货币单位精度；`PaymentPostingServiceImpl` 在最终成功时复核归属、金额、币种、渠道流水后再入账；回调明文里的篡改会被验签拒绝，合法签名后的金额/币种冲突仍被本地账务门禁阻断并留审计。 |

## 全仓扫描与范围外遗留

实际执行了全仓 `script/config/nacos` 的明文密码/密钥模式扫描以及支付 Java 日志/报文模式扫描。支付相关新增文件无硬编码凭证；但全仓扫描发现既有、非本次支付变更引入的明文数据库口令、OAuth client secret、监控/演示口令，位于 `script/config/nacos/datasource.yml`、`folypay-auth.yml`、`application-common.yml`、`folypay-monitor.yml` 等文件。按最小变更边界，本次未修改这些无关运行配置，也不在证据中复述其值；这些遗留项应由配置安全专项统一迁移到密钥管理系统并在相关环境轮换，不能据此认定全仓已无敏感配置风险。

本次未使用真实供应商样本、商户或生产凭证；上述结果是离线检查证据，不代表真实渠道已联通或已通过生产安全验收。
