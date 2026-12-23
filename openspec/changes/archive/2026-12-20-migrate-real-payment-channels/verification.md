# migrate-real-payment-channels 验证与交付证据

日期：2026-12-20。范围：离线实现与测试；未连接真实供应商、未配置生产商户/凭证、未执行第 8 节环境验收，因此不得表述为真实资金渠道已联通。

## 已实现范围

- 统一支付域：`credit_payment_order/attempt/event/recon_batch/recon_diff/recon_action` 及 MySQL/PostgreSQL 增量、回滚脚本；支付过程、渠道结论、`finalFlag` 与本地联动状态分离。
- 放款：`LoanApplyServiceImpl.disburse` 只创建/恢复 `DISBURSEMENT` 交易；最终成功才由 `PaymentPostingServiceImpl` 同事务生成借据、额度流水/占用、还款计划、风险事件和商城回写 Outbox；未知只查原交易，确定失败保持可重试且不生成账务事实。
- 首付：客户入口/支付指令/实收事实/Outbox 回写 mall；处理中、金额/币种/归属不一致不满足交付门禁；渠道成功与订单交付状态独立。
- 还款：`RepayApplyServiceImpl.deduct` 接入统一交易；渠道成功后先独立持久化 `SUCCESS + TO_VERIFY`，`RepaymentPostingService` 复用顺序冲销/额度恢复/结清/风险事件；核销失败保留待核销并用原交易恢复。
- 回调：`PaymentCallbackController` 唯一精确路径 `/integration/payment/cashier/callback`，原始字节 HMAC 验签、时间窗/nonce/商户/版本校验、加密事件先行、重复幂等与乱序忽略、LEGACY/UNKNOWN 分流、本地失败可重试。
- 查单/对账/监控：SnailJob 原交易恢复作业、每日对账作业、状态/金额/币种/重复/归属/未分类分类、证据完整自动恢复、双人复核恢复审计；只读监控报告/人工 SLA 队列（扫描不改变交易状态）。
- 配置安全：`credit.payment.*` 默认关闭，`CREDIT_PAYMENT_*` 注入；生产启动拒绝 Mock/SIM，配置缺失只报配置键；Gateway 最小白名单并排除支付回调请求日志；安全审计证据见 [payment-security-audit.md](../../../docs/integration/payment-security-audit.md)。
- 前端：客户 H5 `PaymentPanel`（首付/还款、支付页/指令/参考号、过期、刷新/恢复查询、金额/手续费/税费/实收），只读运营页 `/credit/payment`（订单/尝试/事件监控、人工 SLA 队列、对账批次/差异/操作审计、双人复核，无强制成功）；API 与组件/Store 测试。

## 最终执行结果

| 命令/范围 | 结果 |
|---|---|
| `mvnw -pl folypay-modules/folypay-credit -am -Dtest=com.folypay.credit.**.*Test -Dsurefire.failIfNoSpecifiedTests=false test` | 113 tests，0 failures/errors/skips，BUILD SUCCESS |
| `mvnw -pl folypay-modules/folypay-mall -am -Dtest=com.folypay.mall.**.*Test -Dsurefire.failIfNoSpecifiedTests=false test` | 200 tests，0 failures/errors/skips，BUILD SUCCESS |
| `mvnw -pl folypay-modules/folypay-risk -am -Dtest=CreditRiskOfflineAcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test` | 4 tests，0 failures/errors/skips，BUILD SUCCESS（放款/还款/风险事件真实服务离线链路） |
| `mvnw -pl folypay-gateway -am -Dtest=GatewayIntegrationConfigTest -Dsurefire.failIfNoSpecifiedTests=false test` | 2 tests，0 failures/errors/skips，BUILD SUCCESS |
| `pnpm run lint`（plus-ui） | exit 0，0 warnings/errors |
| `pnpm exec vue-tsc --noEmit`（plus-ui） | exit 0 |
| `pnpm exec vitest run`（plus-ui） | 24 files / 224 tests passed（其中支付相关新增/扩展用例覆盖 H5 支付与运营页） |
| `pnpm run build`（plus-ui） | exit 0 |
| 前置 `MallCreditOfflineFaultIntegrationTest` 等（任务 1.1） | 24 tests，0 failures/errors/skips，BUILD SUCCESS |
| `openspec validate migrate-real-payment-channels --strict` | `Change 'migrate-real-payment-channels' is valid`（exit 0） |

各次 Maven Surefire/前端日志保存在工作区 `target/payment-*.log`，Surefire 报告位于各模块 `target/surefire-reports/`。日志内不含真实凭证或真实渠道报文。

## 规格与测试关联

| 规格/任务要点 | 自动化证据 |
|---|---|
| 状态、非法倒退、受理≠成功、过期/未知 | `PaymentStateMachineTest`、`PaymentCoreIntegrationTest.expiredOxxoReferenceCreatesIndependentNewAttemptAndOldAttemptCanNeverAdvance` |
| 幂等并发、金额精度、唯一约束、安全审计 | `PaymentCoreIntegrationTest.concurrentDuplicateRequestCreatesOneChannelOrderAndConflictIsAudited`、`h2UniqueConstraintsRejectDuplicatePaymentRequestTradeAttemptAndEvent` |
| 原始字节签名/字段顺序/时间戳/商户/nonce/重放 | `CashierPaymentContractTest`、`PaymentCoreIntegrationTest.signedCallbackIsIdempotentRejectsTamperingAndRecordsStaleOrLegacyEvents`、`PaymentCallbackControllerSecurityTest` |
| 通知/同步竞争、本地失败恢复、不重复账务 | `PaymentCoreIntegrationTest.notificationAndSynchronousResponseRaceProducesSingleAccountingFact`、`channelSuccessLocalFailureRollsBackAndRecoversOnceWithSamePaymentOrder` |
| 放款：未知查原单、确定失败不建账、最终成功一次生成借据/计划/额度 | `PaymentCoreIntegrationTest.unknownAndFailureNeverPostFactsAndOnlyOriginalTransactionCanRecover`、`LoanApplyServiceImplTest`、`CreditRiskOfflineAcceptanceTest` |
| 首付：受理/未知/成功、金额币种归属门禁、交付门禁与 Outbox | `PaymentCoreIntegrationTest.downPaymentOnlyReportsSuccessAfterExactOwnershipAmountAndCurrencyValidation`、`MallCreditOfflineFaultIntegrationTest.downPaymentMustBeFinallyConfirmedBeforeDeliveryAndLateResultsCannotOverwrite`、`MallNotifyServiceTest`、`MallNotifyDeliveryServiceTest` |
| 还款：成功待核销、核销失败原交易恢复、一次核销/结清/风险事件关联 | `PaymentCoreIntegrationTest.repaymentSuccessWritesOffOnceAndRiskEventsReferenceOriginalPayment`、`repaymentLocalWriteOffFailureKeepsToVerifyFactAndRecoversWithoutSecondCharge`、`RepayApplyServiceImplTest`、`RepaymentPostingService` |
| 手续费/IVA 分项与实付一致性 | `PaymentCoreIntegrationTest.downPaymentOnlyReportsSuccessAfterExactOwnershipAmountAndCurrencyValidation`（amount 200 + fee 10 + tax 1.60 = received 211.60）、`CashierPaymentContractTest`、H5 `payment-view.spec.ts` |
| 对账分类、自动恢复、人工批准、未分类/重复阻止完成、双人审计 | `PaymentCoreIntegrationTest.reconciliationAutoRecoversOnlyCompleteEvidence`、`reconciliationAmountMismatchCannotAutoReleaseAndManualConclusionDoesNotPost`、`reconciliationUnclassifiedDiffKeepsBatchIncomplete`、`reconciliationDuplicateChannelTradeIsManualAndCannotAutoRecover`、`manualRecoveryRequiresDifferentApproverIsAuditedIdempotentAndMonitoringIsReadOnly` |
| 监控/SLA 只读 | `PaymentCoreIntegrationTest.manualRecoveryRequiresDifferentApproverIsAuditedIdempotentAndMonitoringIsReadOnly`、`PaymentMonitoringService` |
| 配置生产隔离/缺失报错/脱敏/白名单 | `CashierPaymentContractTest`、`NonProductionImplementationProfileTest`、`GatewayIntegrationConfigTest`、`payment-security-audit.md` |
| H5/运营 UI 不提前显示成功、恢复查询、过期、双人权限、无强制成功 | plus-ui `payment-api.spec.ts`、`payment-store.spec.ts`、`payment-view.spec.ts`、`paymentApi.spec.ts`、`paymentPages.spec.ts`；全量 224 tests |

## 未完成/需业务确认（未勾选）

- **5.1 首个供应商与财务/运营口径确认**：当前实现的是矩阵/设计约定的通用 Cashier HTTP 协议适配器，供应商法定名称、真实域名、独立商户号、回调版本、凭证和生产启用均未提供；对账时区 `America/Mexico_City`、SLA `30m`、零容差为离线默认值，缺少财务/运营批准凭据。没有真实供应商与批准记录，不能把该渠道写入 `ACTIVE`。
- **5.2 选定供应商真实契约样本验证**：通用 Cashier 适配器已完成签名、金额十进制原文、创建/指令/查单/错误/超时映射的离线合成契约测试，但没有经确认供应商的真实契约样本/沙箱响应，故不宣称完成“选定供应商”适配器验收。
- 第 8 节 8.1–8.5 按变更边界保持未执行，由 `verify-migrated-business-environments` 统一追踪。需要业务方提供供应商/商户/凭证与财务口径，并在隔离环境完成沙箱、联合端到端、灰度与回滚证据后再推进归档。
