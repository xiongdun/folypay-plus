# Tasks

## 1. 风险策略阶段模型与静态校验

- [x] 1.1 扩展 `StrategyDefinition` / `StrategyNode`（新增可选有序阶段声明与节点阶段归属，保持无阶段历史定义兼容），并更新 `StrategyDefinitionCodec` 读写与规范化；验证：新增编解码测试覆盖含阶段/无阶段定义往返一致且历史定义编译结果不变。
- [x] 1.2 在 `StrategyCompiler` 校验阶段编码唯一、节点阶段归属合法、门控只引用更早阶段、同阶段内无跨阶段边，并让编译快照/制品哈希包含阶段与门控；验证：`StrategyCompiler` 单测覆盖合法两阶段、重复阶段、非法门控、跨阶段边和哈希稳定性。
- [x] 1.3 让 `StrategyDependencyValidator` 与 `VariableQualityPublishGate` 覆盖阶段节点引用的变量、名单与已批准模型版本；验证：单测验证缺失变量/未批准模型/非法引用被发布门禁拒绝并返回具体依赖错误。
- [x] 1.4 在 `RiskStrategyVersionServiceImpl` 策略校验、回归与发布审批路径接入阶段定义校验；验证：`RiskStrategyVersionServiceImplTest` 增加含阶段策略版本校验、回归、审批用例并通过。

## 2. 单决策阶段执行、门控与阶段证据

- [x] 2.1 在 `DecisionContext` / `StrategyAssessmentEvaluator` 增加阶段局部结论累加（复用既有优先级与 `hardStop` 规则），并保持全局累加器最终裁决语义不变；验证：单测覆盖阶段内 `PASS`/`MANUAL`/`REJECT`/`WAITING_DATA` 与 `hardStop` 组合。
- [x] 2.2 改造 `ReleasedDecisionStrategyExecutor` 按声明阶段顺序执行并在进入下一阶段前检查门控，门控不通过时跳过后续节点并写入 `SKIPPED` 证据及 `STAGE_GATE_BLOCKED` 说明；验证：单测验证反欺诈拒绝/人工时 A 卡/额度/定价/准入节点未执行、模型调用次数为 0、证据记录跳过原因。
- [x] 2.3 在 `DecisionArbitrator` 将各阶段结论明细写入 `disposition_json` 的 `stages` 字段并同步映射到响应 `extensions.stageVerdicts`，确认 credit 现有 `dispositions`/`suggestion` 解析兼容；验证：映射与序列化单测覆盖通过/拒绝/人工/等待数据与旧 envelope 兼容读取。
- [x] 2.4 让 `DecisionApplicationService` 的阶段失败、等待数据与恢复路径沿用同一决策编号/尝试次数/固定版本，确认阶段门控等待数据可恢复；验证：`DecisionApplicationService` 相关测试覆盖阶段 `WAITING_DATA` 后恢复执行并最终完成。
- [x] 2.5 改造 `StrategyRegressionService` 与 `DecisionReplayService` 执行阶段与门控并输出阶段差异/跳过节点；验证：回归与回放单测验证含阶段策略的结果、阶段结论与跳过节点可确定性重现。

## 3. 反欺诈阶段模板、合并变量集与初始化

- [x] 3.1 改造 `FraudScriptCatalog` 提供生成反欺诈阶段节点集合/阶段声明的入口（名单、六类剧本、`scoreTarget=FRAUD` 模型节点、结论规则），并在 `FirstBatchCreditAdmissionCatalog` 中提供把反欺诈阶段与授信阶段组合为单个 `CREDIT_DEFAULT` 策略定义的能力；验证：单测断言生成策略仅入口到授信阶段存在 `FRAUD -> PASS` 门控，节点与模型配置完整。
- [x] 3.2 扩展授信变量集初始化逻辑，为 `CREDIT_ADMISSION_VARIABLES` 创建包含原授信变量与 `FraudVariableCatalog` 反欺诈变量定义的合并新版本，保留各自来源、精度与缺失策略；验证：变量初始化测试断言合并版本包含两方全部变量、重复调用幂等且不覆盖已冻结版本。
- [x] 3.3 调整 `FraudVariableInitializationService` 与 `RiskProvisioningStatusService`：保留原反欺诈变量集初始化幂等与权限约束，状态检查反映合并变量集与反欺诈模型/阶段就绪情况；验证：初始化与权限测试通过，重复调用数量不变。
- [x] 3.4 调整 `FraudBaselineCandidateProvisioningService` 并新增/扩展“含反欺诈阶段的授信资产初始化”入口：幂等创建或复用反欺诈模型引用、合并变量集版本、含反欺诈阶段的 `CREDIT` 策略版本与受控影子发布，不创建独立 `FRAUD` 场景策略发布、不替换冠军；验证：初始化测试覆盖权限不足、参数缺失、回归不通过、重复调用幂等与不替换冠军。

## 4. 发布回滚门禁与独立场景下线开关

- [x] 4.1 在 `RiskStrategyReleaseServiceImpl` 与 `RiskStrategyVersionServiceImpl` 实现授信反欺诈阶段保护（配置 `risk.strategy.credit.fraud-stage-required`）：审批/激活/回滚目标 `CREDIT` 版本缺少反欺诈阶段或 `FRAUD` 场景在线发布时拒绝并保持冠军不变；验证：发布服务测试覆盖拒绝旧版授信版本回滚、允许含阶段版本回滚、拒绝 `FRAUD` 在线发布。
- [x] 4.2 在 `DecisionApplicationService`/`DecisionRequestValidator` 增加 `risk.fraud-scene.online-enabled` 开关：关闭时拒绝新的在线 `FRAUD` 决策受理/执行，`getDecision("FRAUD", requestId)` 历史只读查询与证据查询保持可用；验证：单测覆盖开关关闭拒绝新请求、历史 FRAUD 查询正常返回、其他场景不受影响。

## 5. credit 单场景简化与结果消费

- [x] 5.1 简化 `CreditRiskDecisionService`：`CREDIT` 走通用查询/评估路径，移除 `resolveCreditAfterFraud`、`fraudRequest`、`linkCreditEvidence`、`markFraudStop`、`blockedFailure`、`reconcileCreditAfterFraud` 等双场景与跨场景对账逻辑，`reconcile` 按原 `CREDIT` 请求号查询并幂等回写；验证：重写后的 `CreditRiskDecisionServiceTest` 覆盖受理、处理中、WAITING_DATA 恢复、最终通过/拒绝、对账与手动恢复且无 `FRAUD` 调用。
- [x] 5.2 调整 `VersionedCreditGrantServiceImpl.applyRiskResult`、`CreditRiskStepUpService` 与 `InstallmentJourneyServiceImpl` 消费单决策融合结果：反欺诈阶段最终拒绝/人工、任一阶段 `STEP_UP`、融合通过生成方案与产品约束校验均按既有状态机推进，申请仅关联该 `CREDIT` 决策；验证：授信状态机、加验重评与版本化方案测试覆盖矩阵用例并通过。
- [x] 5.3 核对 `RiskDecisionRequestFactory.creditSnapshot` 的变量装配与合并后变量集变量名一致，保留 `FraudSignalAssembler` 信号且不再产生 `decisionDomain=FRAUD` 请求；更新 `CreditRemoteSummaryService` 只展示单一授信决策（可含阶段结论）；验证：请求工厂测试断言快照含反欺诈信号且变量名均可在合并变量集中解析，管理端摘要测试通过。

## 6. 回归矩阵、文档同步与端到端验收

- [x] 6.1 补充覆盖“反欺诈 PASS/MANUAL/REJECT/WAITING_DATA × 授信 PASS/MANUAL/REJECT/STEP_UP”的回归样本与端到端测试，断言阶段跳过时不泄漏授信建议/处置且最终原因码、`fraudScore`、`riskScore` 与既有语义一致；验证：风险与授信相关测试套件通过。
- [x] 6.2 同步更新 `openspec/specs/` 受影响规格（实施后归档本变更时校验）以及进行中的 `define-mx-installment-production-risk-policy` 变更中把反欺诈与授信描述为两个独立场景/候选的段落；验证：`openspec validate merge-fraud-into-credit-strategy --strict` 通过且检索文档无残留“独立 FRAUD 在线场景/双决策”过时描述。
- [ ] 6.3 在测试环境按迁移顺序执行：部署 risk 引擎 → 初始化合并变量集、反欺诈模型引用、含反欺诈阶段的 `CREDIT` 策略版本并完成校验/回归/审批/发布 → 停用 `FRAUD_DEFAULT` 在线发布 → 部署 credit 简化版本 → 关闭 `risk.fraud-scene.online-enabled`；验证：通过后管接口/DB 确认 `CREDIT` 冠军版本定义含反欺诈阶段、`FRAUD` 在线发布停用且历史 `FRAUD` 决策仍可查询。
- [ ] 6.4 在测试环境完成一笔代客下单授信全流程验证：正式提交后仅生成一条 `CREDIT` 决策（含 FRAUD 阶段结论与授信结论）、无独立 `FRAUD` 决策，事件回写、加验/重评、方案确认与后续用信流程正常；构造反欺诈拒绝/人工样本验证阶段门控跳过授信阶段并正确推进授信状态；验证：DB 决策记录、事件消费日志与接口状态符合预期。

## Workflow follow-up

- 实施完成后按项目流程归档本变更并同步规格。
