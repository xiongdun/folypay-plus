# Proposal

## Why

反欺诈目前在风险系统里是一个独立决策场景：独立的策略主档/发布、冻结变量集和模型资产，由 credit 在 `CreditRiskDecisionService.resolveCreditAfterFraud` 里把同一笔授信请求改造成 `FRAUD` 请求、先查/执行反欺诈决策、通过后再执行 `CREDIT` 决策，并在调用方重复维护门控与对账逻辑。结果是同一笔申请产生两条 `risk_decision`、两套证据/复审对象和两次异步链路：FRAUD 的最终事件不被 credit 事件消费者支持而进入死信，反欺诈完成后只能依赖补偿任务或人工 `recover` 才能续跑授信，反欺诈与授信策略也无法作为同一版本原子审批、发布和回滚。

反欺诈实质上是授信准入决策的第一阶段，而不是与授信并列的独立业务场景。本次改造将反欺诈规则、剧本、名单与反欺诈评分卡合并进 `CREDIT_DEFAULT` 同一个策略版本，与授信规则、A 卡、额度、定价一起审批发布，由 risk 在一次 `CREDIT` 决策内完成反欺诈阶段到授信阶段的顺序执行和门控，credit 只提交并消费一次授信决策结果。

## What Changes

- **BREAKING** `CREDIT_DEFAULT` 授信策略版本内嵌反欺诈阶段：同一策略定义依次包含反欺诈名单、六类欺诈剧本规则集、输出 `fraudScore` 的反欺诈评分卡及反欺诈结论合并，门控后进入 A 卡评分、额度、定价与准入规则；反欺诈规则、模型与授信规则作为同一版本统一校验、回归、审批、发布与回滚。
- **BREAKING** 风险引擎支持策略阶段与结论门控：策略 DAG 可按阶段执行，前一阶段最终结论不满足门控时跳过后续授信阶段节点并在证据中记录跳过原因；单次决策仍共用固定策略版本、冻结变量集、尝试次数、证据链和最终事件，最终结果保留 `riskScore`、`fraudScore`、合并原因码与处置，并记录各阶段结论明细。
- **BREAKING** 冻结变量集合并：授信策略使用的冻结变量集新版本同时包含原授信准入变量与反欺诈信号/名单变量定义；credit 请求快照继续装配反欺诈信号，不新增跨服务调用。
- **BREAKING** 在线入口停用独立 `FRAUD` 决策场景：risk 不再受理新的 `FRAUD` 场景在线决策请求，历史 `FRAUD` 决策保留只读查询；`FRAUD_DEFAULT` 策略、发布及反欺诈独立初始化入口不再用于在线决策。
- **BREAKING** credit 只提交并消费一次 `CREDIT` 决策：移除 credit 侧反欺诈请求改造、反欺诈门控、FRAUD 结论合并与跨场景对账逻辑；授信最终状态、人工复审、加验、补件和重评全部基于同一 `CREDIT` 决策与同一请求号。
- 发布门禁增加授信反欺诈阶段保护：授信策略激活或回滚目标版本缺少反欺诈阶段时拒绝生效，避免旧版授信策略回滚导致反欺诈门禁静默消失。

## Capabilities

### New Capabilities

（无新增能力；反欺诈并入既有授信决策与策略能力。）

### Modified Capabilities

- `risk/decision`: 新增反欺诈阶段内嵌授信单决策、阶段门控与阶段结论证据要求；新增在线不再接受独立 `FRAUD` 场景、历史反欺诈决策只读兼容要求。
- `risk/strategy`: 新增授信策略版本包含反欺诈阶段、阶段门控与合并变量集发布门禁、发布/回滚不得绕过反欺诈阶段、首批准入资产初始化改为生成含反欺诈阶段的授信版本等要求。
- `risk/variable`: 新增授信冻结变量集新版本包含反欺诈信号与名单变量定义的要求，保留原反欺诈变量初始化入口的幂等与权限约束。
- `credit/intake`: 新增授信风险请求单场景覆盖反欺诈与授信、不创建独立反欺诈请求/决策、重评与补件沿用同一 `CREDIT` 决策的要求。
- `credit/grant`: 新增单决策融合结果驱动授信状态机的要求，明确反欺诈拒绝/人工/加验与授信通过/拒绝/额度定价建议在同一结果中按既有状态机推进。

## Impact

- **risk 核心**：`Scene`/`DecisionRequestValidator`、`StrategyDefinition`/`StrategyNode`/`StrategyEdge`/`StrategyDefinitionCodec`/`StrategyCompiler`/`StrategyDependencyValidator`、`StrategyExecutor`/`ReleasedDecisionStrategyExecutor`、`StrategyAssessmentEvaluator`、`DecisionContext`/`DecisionArbitrator`/`DecisionEvidencePersistence`、`StrategyRegressionService`、`DecisionReplayService`、`RiskStrategyVersionServiceImpl`、`RiskStrategyReleaseServiceImpl`、`DecisionVersionResolver`/`DecisionRouteSnapshotService`/`RiskDecisionCacheReadiness`。
- **risk 资产初始化与目录**：`FraudScriptCatalog`（转为授信策略反欺诈阶段节点模板）、`FraudScorecardCatalog`、`FraudVariableCatalog`/`FraudVariableInitializationService`、`FraudBaselineCandidateProvisioningService`、`FirstBatchCreditAdmissionCatalog`、`RiskProvisioningStatusService`。
- **credit**：`CreditRiskDecisionService`（移除 `resolveCreditAfterFraud`/`fraudRequest`/`linkCreditEvidence`/`markFraudStop`/`blockedFailure`/`reconcileCreditAfterFraud`）、`RiskDecisionRequestFactory`（保留 `FraudSignalAssembler` 快照信号）、`VersionedCreditGrantServiceImpl.applyRiskResult`、`CreditRiskStepUpService`、`InstallmentJourneyServiceImpl`、`CreditRemoteSummaryService` 及对应测试。
- **数据与后台**：历史 `FRAUD` `risk_decision` 只读保留；`FRAUD_DEFAULT` 策略/版本/发布停用；`risk_scene` 字典、策略/决策/复审/监控后台中的 FRAUD 场景展示与筛选按历史只读处理；`risk_feature_fact`、欺诈确认回流与样本 FRAUD 标签不受影响。
- **规格与在途变更**：同步修订 `risk/decision`、`risk/strategy`、`risk/variable`、`credit/intake`、`credit/grant`；进行中的 `define-mx-installment-production-risk-policy` 变更中把 `FRAUD_DEFAULT` 与 `CREDIT_DEFAULT` 作为两个独立影子候选的描述需在实施时对齐。
