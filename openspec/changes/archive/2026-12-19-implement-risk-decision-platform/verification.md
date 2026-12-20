# 验证记录

## 验证范围

本记录对应 2026-12-19 当前工作区的实际代码与测试。离线验收不替代真实 Nacos、MySQL/PostgreSQL、供应商、公网回调、生产压测或灰度证据。

## 最终命令与结果

- `openspec validate implement-risk-decision-platform --strict`：通过。
- `mvn -pl folypay-modules/folypay-mall,folypay-modules/folypay-credit,folypay-modules/folypay-risk,folypay-modules/folypay-resource,folypay-gateway -am test`：`BUILD SUCCESS`。
- Surefire 当前报告：mall 103、credit 172、risk 218、resource 4、gateway 2；各模块均为 Failures=0、Errors=0、Skipped=0。
- `pnpm --dir plus-ui exec vitest run`：4 个测试文件、24 个用例通过。
- `pnpm --dir plus-ui lint`：0 warnings、0 errors。
- `pnpm --dir plus-ui build:dev`：通过。

## 第 10 节验收证据

| 任务 | 当次执行证据 | 结论 |
|---|---|---|
| 10.1 | `CreditRiskOfflineAcceptanceTest#shouldCompleteLifecycleAndRecoverDuplicateEventAndActionTimeout` 使用 H2/MyBatis 执行进件授信、支用放款、还款逾期、预警和处置；断言 credit/risk 决策编号、合同、额度、12 期计划、业务状态日志与风险证据关联 | 通过 |
| 10.2 | `#shouldRecoverPostCommitIntakeFailureAndDuplicateDecisionOutbox`、`#shouldRecoverCreditWritebackFailureThroughDecisionReconcile` 及生命周期中的重复事件、处置超时场景，验证原 Outbox 补偿、决策复用、事件/预警/动作/催收记录不重复 | 通过 |
| 10.3 | 已移交 `verify-migrated-business-environments` 2.4 | 未执行真实 30 TPS 压测，移交不等于验收通过 |
| 10.4 | `#shouldProtectArchivedEvidenceAndSensitiveAccess`、`DecisionReplayEvidenceAcceptanceTest#shouldReplayRealOnlineEvidenceAcrossVersionsAndRejectTamperedArtifactAfterArchive` 覆盖真实 V1/V2 在线证据、跨版本回放、制品篡改、归档回放、匿名拒绝和敏感字段授权 | 通过；回放使用真实策略和模型制品，不是固定评分重算 |
| 10.5 | 已移交 `verify-migrated-business-environments` 2.5 | 未执行真实影子和灰度，历史制品保留要求不变 |
| 10.6 | 本文件记录上述 OpenSpec、Maven、Vitest、lint 和 build 的当次结果；`tasks.md` 提供任务来源和状态 | 通过 |

关键 Surefire 文件：

- `folypay-modules/folypay-risk/target/surefire-reports/TEST-com.folypay.risk.service.CreditRiskOfflineAcceptanceTest.xml`：4 个用例，0 失败、0 错误。
- `folypay-modules/folypay-risk/target/surefire-reports/TEST-com.folypay.risk.service.DecisionReplayEvidenceAcceptanceTest.xml`：1 个用例，0 失败、0 错误。
- `folypay-modules/folypay-credit/target/surefire-reports/TEST-com.folypay.credit.integration.MallCreditOfflineFaultIntegrationTest.xml`：6 个用例，0 失败、0 错误。

## 第 11 节主链证据

| 任务 | 实现与防回退证据 | 验证 |
|---|---|---|
| 11.1 | `DecisionVersionResolver` 调用 `beginDecision` 并固定执行会话；`ReleasedDecisionStrategyExecutor` 调用 `executeDecision`；`DecisionVersionResolverTest` 覆盖冠军、灰度、影子、回滚、无批准发布和单笔版本固定 | 通过 |
| 11.2 | `DecisionVariablePreparer` 按冻结变量集调用 `VariableResolutionEngine`；`DecisionVariablePreparerTest` 覆盖声明字段隔离、派生、外部、Redis、离线和模型变量 | 通过 |
| 11.3 | `ReleasedDecisionStrategyExecutor` 在不可变 DAG 中调用有效名单服务并执行黑/白/灰动作及不可用降级；`ReleasedDecisionStrategyExecutorTest` 覆盖决策时点和证据版本 | 通过 |
| 11.4 | 模型节点经 `ModelInvocationService` 和批准的 `ModelExecutor` 执行；成功状态仅在真实执行成功后写入，失败保留独立证据；测试覆盖多模型、制品、超时与降级 | 通过 |
| 11.5 | `RiskDecisionEvidencePersistence` 不再生成无真实命中的合成规则证据，模型无状态时拒绝默认成功；`DecisionReplayService` 使用真实历史策略和模型制品 | 通过 |
| 11.6 | 两套验收测试及 H2 支持已恢复为可编译、可由 Surefire 发现的代码，不再整文件注释 | 通过 |
| 11.7 | `OnlineDecisionMainlineContractTest` 固定发布路由、变量集、策略执行器、名单、模型和回放调用关系，并阻止固定计算器成为生产替代 | 通过 |
| 11.8 | `MockPaymentServiceImpl`、`MockBuroServiceImpl`、`MockRiskServiceImpl` 均禁止在 `prod/production` 加载；生产异常不自动转 Mock；行为采集与敏感配置由环境控制 | 通过 |
| 11.9 | 本文件逐项关联第 10、11 节任务、当次测试和延期环境证据 | 通过 |

补充：`CreditLiteFlowExecutionTest` 实际执行授信、用信、放款、扣款、核销、逾期和催收七条链；`BizStatusLogServiceImpl.recordTransition` 持久化前后双状态及关联标识。对应任务 5.11 已完成。

## 上线限制

- 当前没有真实支付或征信供应商实现；生产环境不会回退到 Mock。真实支付由 `migrate-real-payment-channels` 承接。
- 新增 MySQL/PostgreSQL 增量脚本和环境变量仍须在目标环境执行与核验。
- PMML 条件性评估已完成：旧仓库和当前仓库均无实际 PMML 制品，本期不实现执行器；引入真实制品时另立任务。
