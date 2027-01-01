# Design

## Context

动机见 `proposal.md`，行为契约见 `specs/`。当前状态与约束：

- 反欺诈是独立场景：`Scene.FRAUD`、独立 `FRAUD_DEFAULT` 策略/发布（当前 V3）、`FRAUD_DECISION_VARIABLES` 变量集、`FRAUD_SCORECARD` 模型；路由、发布、变量集、缓存预热全部按 `scene_code` 隔离。
- credit 在 `CreditRiskDecisionService.resolveCreditAfterFraud` 中把同一请求改造成 `FRAUD` 请求并承担门控、证据合并和跨场景对账；`CreditRiskEventService.handle` 只路由 `CREDIT`/`LOAN`/`LIMIT_ADJUST`，FRAUD 最终事件进死信；补偿与恢复依赖 SnailJob 任务。
- 风险引擎已有可复用基础：`StrategyAssessmentEvaluator` 按节点 `scoreTarget` 分别写入 `riskScore`/`fraudScore`，`AssessmentBuilder` 按优先级（`REJECT 70 > WAITING_DATA 60 > SUPPLEMENT 50 > MANUAL 40 > PASS 10`，`hardStop` 优先）累加结论、原因码与处置；credit 的 `RiskDecisionRequestFactory.creditSnapshot` 已经通过 `FraudSignalAssembler` 把身份核验、设备、行为与逾期信号放进授信请求快照。
- 约束：一个策略版本只绑定一个冻结变量集；`StrategyExecutor` 的边条件只能引用变量，无法按节点结论分支；`StrategyCompiler` 支持内联 `SUB_STRATEGY` 但没有 DB 级 `SubStrategyResolver`；`risk_decision` 的 `disposition_json` 已承载处置与建议 envelope；每次决策只有一个 `latency_budget_ms`（测试环境观察到 5000ms 预算偏紧）。

## Goals / Non-Goals

**Goals:**

- 每笔授信申请只有一个 `CREDIT` 决策、一份证据链、一组 Outbox/事件、一个复审/重评对象。
- `CREDIT_DEFAULT` 同一个策略版本内嵌反欺诈阶段（名单、六类剧本、反欺诈评分卡、反欺诈结论）和授信阶段（A 卡、额度、定价、准入规则），原子校验、回归、审批、发布与回滚。
- 保留“反欺诈最终通过后才执行授信阶段模型与规则”的门控语义，被门控跳过的节点不调用模型并在证据中可追溯。
- 反欺诈变量并入授信冻结变量集新版本；credit 请求快照继续由 `FraudSignalAssembler` 装配信号，不新增 RPC。
- credit 删除双场景编排与跨场景对账；反欺诈/授信结论在同一结果中按既有状态机推进。
- 在线停用独立 `FRAUD` 场景，历史 `FRAUD` 决策保持只读可查询。

**Non-Goals:**

- 不改反欺诈规则内容、剧本语义、评分卡模型公式与阈值；不改 A 卡、额度、定价和准入规则业务参数。
- 不做按阶段拆分变量解析/外部数据调用：变量准备仍处于策略执行之前、按决策整体解析（门控只作用于策略节点、模型、名单与规则执行）。阶段级变量裁剪留作后续优化。
- 不迁移历史 `risk_decision`/证据/复审数据，不改 `LOAN`、`LIMIT_ADJUST`、`POSTLOAN` 场景语义。
- 不改造贷后、催收、欺诈确认回流、样本标签中作为数据分类/告警类别的 `FRAUD` 语义。

## Decisions

### 1. 单策略版本内嵌两阶段（方案 A）

在 `StrategyDefinition` 增加可选的有序阶段声明，在 `StrategyNode` 增加可选 `stage` 归属；阶段按声明顺序执行，阶段内仍按既有 DAG 拓扑与变量条件路由，跨阶段通过门控声明连接（如 `CREDIT` 阶段 `gate = {fromStage: "FRAUD", allowedVerdicts: ["PASS"]}`）。不声明 `stages` 的历史定义按单一默认阶段执行，语义与今天一致。

- 反欺诈阶段节点由 `FraudScriptCatalog` 模板生成：欺诈名单 `LIST`、六类欺诈剧本 `RULE_SET`、`FRAUD_SCORE_MODEL`（`scoreTarget=FRAUD`，固定模型版本 `modelVersionId`）、`FRAUD_VERDICT`。
- 授信阶段节点沿用现有 A 卡 `MODEL`（`scoreTarget=RISK`）、`LIMIT`、`PRICING`、`ADMISSION_RULES`。
- 反欺诈规则/模型/阈值的任何调整都生成新的 `CREDIT` 策略版本，不再独立发布 `FRAUD_DEFAULT`。
- 备选：内联 `SUB_STRATEGY` 复用 `FRAUD_DEFAULT` 定义（无门控、无 DB resolver，仍需改引擎且治理仍分裂）；保留双场景（不能解决单决策与恢复问题）。选择显式阶段，编译器、校验器、回归、回放都能直接识别阶段与门控。

### 2. 单决策内阶段门控执行与结果结构

`ReleasedDecisionStrategyExecutor` 按阶段执行：

1. 每个阶段先在阶段内计算可达节点并执行（规则、名单、模型、额度、定价），评估结果写入同一个 `AssessmentBuilder`；同时维护阶段局部结论累加器，使用与全局相同的优先级与 `hardStop` 规则计算该阶段 `verdict`（`PASS`/`MANUAL`/`SUPPLEMENT`/`WAITING_DATA`/`REJECT`，无动作时按既有 `NO_RULE_HIT` 转 `MANUAL`）。
2. 进入下一阶段前检查门控：仅当被引用阶段的 `verdict` 属于 `allowedVerdicts` 时执行该阶段；否则不执行该阶段任何节点，为每个节点写入 `SKIPPED` 证据（错误/降级码 `STAGE_GATE_BLOCKED`，`impactScope` 记录门控阶段、实际结论与允许结论）。
3. 变量准备/等待数据/预算超时等既有前置或阶段失败仍按 `DecisionContext` 现有语义产生 `WAITING_DATA`/`FAIL`，此时门控不通过，后续阶段不执行，决策按原恢复任务机制重试同一决策。
4. 最终 `RiskAssessment` 仍由全局累加器产出（跨阶段按既有优先级与 `hardStop` 合并）；反欺诈阶段的拒绝/人工不会被授信阶段通过覆盖，授信阶段也不会因反欺诈通过而跳过自身拒绝规则或产品约束。
5. 阶段结论落库：复用 `decision.disposition_json` envelope 增加可选 `stages` 键（阶段编码、结论、原因码、被跳过节点、评分），并同步到 `RemoteRiskDecisionVo`/`RemoteRiskResult` 的 `extensions.stageVerdicts`；`RiskDecisionNode` 证据节点 ID 保持既有命名规则，阶段归属通过 `stages` 摘要与节点输出关联。history/credit 解析 `dispositions`/`suggestion` 的既有字段保持不变。
6. `StrategyExecutor` 保持纯变量路由；阶段过滤与门控放在 `ReleasedDecisionStrategyExecutor` 的阶段循环内，避免把结论偷渡成隐式变量。`StrategyCompiler` 校验：阶段编码唯一且节点均有合法归属、门控只能引用更早阶段、同阶段内无边跨阶段、`CREDIT` 场景声明阶段时必须存在 `FRAUD` 阶段。`StrategyRegressionService` 与 `DecisionReplayService` 复用同一阶段执行逻辑并输出阶段差异。

延迟预算与变量准备仍是决策级（见 Non-Goals）：阶段门控保证反欺诈拒绝/人工时不调用 A 卡与授信规则/定价节点，但 `variablePrepare` 仍会按合并变量集一次性准备全部变量。

### 3. 反欺诈资产并入授信资产与变量集

- `FraudScriptCatalog` 从“生成独立策略定义”扩展为“生成反欺诈阶段节点集合”，供 `FirstBatchCreditAdmissionCatalog` 与新授信版本装配使用；`FRAUD_DEFAULT` 策略/发布停止新建与激活，保留只读。
- `FRAUD_SCORECARD` 仍作为独立审批的模型版本资产（`model_purpose=FRAUD`，模型分类而非决策场景），由策略节点固定 `modelVersionId` 引用；`FraudScorecardCatalog` 与 `FraudBaselineCandidateProvisioningService` 调整为只保障模型与定义，不再创建或发布 `FRAUD` 场景策略。
- 冻结变量集：为 `CREDIT_ADMISSION_VARIABLES` 创建新版本（如 V2），内容为原授信准入变量定义与 `FraudVariableCatalog.definitions()` 的并集，沿用各变量现有来源、精度、缺失策略（反欺诈变量保持 `CONTINUE`/非必填，由反欺诈阶段结论规则判定关键信号缺失）。新 `CREDIT` 策略版本绑定该合并版本；既有 `FRAUD_DECISION_VARIABLES` 与初始化接口保留幂等与权限约束，但不再被在线策略版本引用。
- 管理端初始化：新增/扩展“含反欺诈阶段的授信资产初始化”编排，按真实审批、独立验证、回归样本参数幂等创建合并变量集版本、反欺诈模型引用与含反欺诈阶段的 `CREDIT` 策略版本及影子发布，不自动替换冠军、不伪造证据。

### 4. 在线场景边界与历史兼容

- `Scene.FRAUD` 保留用于历史数据查询与字典展示；`DecisionRequestValidator` 对新的在线 `FRAUD` 场景 `accept`/`evaluate` 请求返回明确错误（通过配置开关 `risk.fraud-scene.online-enabled=false` 控制，切换窗口见迁移计划）。`getDecision("FRAUD", requestId)` 只读查询保持可用。
- `CreditRiskEventService` 路由逻辑不改：单决策后只会收到 `CREDIT` 事件，`FRAUD` 事件不再产生；历史死信不重放。
- 复审、补件、加验重评与资料新版本重评全部沿用既有机制：人工复审针对唯一 `CREDIT` 决策；`DecisionReassessmentService.validateRequest` 的场景一致性校验天然满足（同 `CREDIT`/同客户/同业务 ID/同产品）；credit 加验/补件的重评请求继续使用 `CREDIT` 场景与新请求号关联原决策。

### 5. 授信策略发布与回滚门禁

`RiskStrategyReleaseServiceImpl` 激活/回滚（回滚表现为新建指向目标版本的发布）及 `RiskStrategyVersionServiceImpl` 审批/发布校验增加授信反欺诈阶段保护（配置名如 `risk.strategy.credit.fraud-stage-required`，授权合并版本就绪后设为默认开启）：

- `CREDIT` 目标版本必须声明 `FRAUD` 阶段，包含反欺诈名单、规则、`scoreTarget=FRAUD` 模型与结论节点，并存在指向授信阶段的 `PASS` 门控；
- 不满足时拒绝审批/激活并返回缺少反欺诈阶段的具体错误，当前冠军保持不变；
- 回滚只能选择同策略下另一个已批准且含反欺诈阶段的版本；
- `FRAUD` 场景发布不再允许激活为在线冠军。

`RiskStrategyVersionServiceImpl` 的依赖校验与 `VariableQualityPublishGate` 同时校验阶段节点引用的变量都在版本绑定的合并变量集中、模型版本已批准；`StrategyRegressionService` 样本覆盖反欺诈拒绝/人工/通过 × 授信通过/拒绝/加验组合。

### 6. credit 单场景简化

- `CreditRiskDecisionService.process`：移除 `CREDIT` 专属的 `resolveCreditAfterFraud` 分支，`CREDIT` 与 `LOAN` 一样按 outbox 现有结果查询/`riskService.evaluate(request)` 正常执行；删除 `fraudRequest`、`linkCreditEvidence`、`markFraudStop`、`blockedFailure`、`ensureExtensions`、`isFinalPass`、`reconcileCreditAfterFraud` 及仅为跨场景服务的代码；`reconcile` 的授信部分改为按原 `CREDIT` 请求号 `getDecision` 并回写非 pending 结果。
- `RiskDecisionRequestFactory.creditSnapshot` 保持现状（继续装配 `FraudSignalAssembler` 信号与授信资料），保证变量名与合并变量集一致；不再产生 `decisionDomain=FRAUD` 的请求。
- `VersionedCreditGrantServiceImpl.applyRiskResult` 继续按单一结果处理：最终拒绝（含反欺诈阶段拒绝）→ 拒绝申请；非最终 `MANUAL`/`SUPPLEMENT`/含 `STEP_UP` 处置 → 人工复审或加验（不再区分来自哪个阶段）；最终通过且满足产品约束 → 生成核准方案，额度/定价取自授信阶段建议；`risk_score`/`buro_score` 与 `risk_suggest_*` 映射保持既有口径。`CreditRiskStepUpService` 与 `InstallmentJourneyServiceImpl` 继续以该决策 ID/请求号做加验与重评。
- `CreditRemoteSummaryService`、credit 后管详情展示单一授信决策；必要时读取 `stageVerdicts` 展示反欺诈阶段结论。

## Risks / Trade-offs

- [单决策耗时增加导致延迟预算超时 `WAITING_DATA`] → 合并后版本解析与变量准备仍为一次，但顺序执行反欺诈+授信两个模型；上线前在测试环境测量冷/热 P99，调整 `CREDIT` 场景 `latency_budget_ms` 配置并依赖缓存预热，证据中记录阶段耗时；回归样本覆盖超时降级路径。
- [变量准备仍整体执行，反欺诈拒绝时仍准备授信变量，外部数据成本未节省] → 当前反欺诈信号主要来自 credit 快照；如需跳过外部数据，后续单独做阶段级变量计划，本期明确不承诺成本下降。
- [回滚门禁阻止回退到不含反欺诈阶段的旧版本] → 保留最近一个同样含反欺诈阶段的已批准版本作为回滚目标；在发布指引与后管错误提示中明确说明。
- [历史/在途申请与灰度发布窗口兼容] → 先部署 stage-capable 的 risk，并在窗口内保持 `risk.fraud-scene.online-enabled=true` 让旧 credit 实例仍可调用 FRAUD；再部署单场景 credit；确认无旧实例与在途 FRAUD 依赖后关闭开关。旧的 pending CREDIT Outbox 由新 credit 按原 `CREDIT` 请求号重新评估合并版本即可完成，历史 FRAUD 决策保留审计。
- [阶段门控与既有 `hardStop`/优先级组合产生非预期结论] → 为“反欺诈 PASS/MANUAL/REJECT/WAITING_DATA × 授信 PASS/MANUAL/REJECT/STEP_UP”建立矩阵测试与回归样本，验证阶段跳过时不会出现授信处置或建议泄漏。
- [现有测试与夹具大量依赖双场景] → 重写 `CreditRiskDecisionServiceTest` 与风险引擎阶段/门控测试；保留 `FraudDecisionIntegrationTest` 中针对历史 FRAUD 只读兼容或改为阶段内测试。
- [在途 OpenSpec 变更 `define-mx-installment-production-risk-policy` 仍按双场景描述] → 实施阶段同步更新其策略包描述，避免后续按旧结构配置。

## Migration Plan

1. **risk 引擎升级**：实现阶段定义/门控、阶段证据与结果、编译校验、回归/回放、发布与回滚门禁（门禁开关可配置）、`FRAUD` 在线接收开关；确保无 `stages` 的旧版本执行与历史 `FRAUD` 决策查询不受影响。部署 risk。
2. **资产生成与发布**：初始化/复用反欺诈模型与合并后的授信变量集新版本；创建包含反欺诈阶段与授信阶段的 `CREDIT_DEFAULT` 新版本，完成校验、回归、审批与影子/测试环境发布；在测试环境验证阶段门控、拒绝/人工/加验/通过组合及延迟预算；停用 `FRAUD_DEFAULT` 在线发布。
3. **credit 单场景上线**：部署删除双场景编排与跨场景对账的 credit；验证新申请只产生一条 `CREDIT` 决策、事件回写与加验/补件重评正常、无独立 FRAUD 决策产生。
4. **关闭独立反欺诈场景与清理**：将 `risk.fraud-scene.online-enabled` 设为 `false`；下线或禁用 `FRAUD` 场景初始化/发布入口（保留历史只读与管理端历史查询）；更新规格文档与在途变更说明、后台字典与提示。
5. **回滚策略**：策略发布回滚仅允许通过新建发布切换到另一个含反欺诈阶段的已批准 `CREDIT` 版本；应用层回滚需保持 risk 引擎为 stage-capable 且在回滚窗口内保持 `FRAUD` 在线开关可用（若同时回退 credit 到双场景版本），确认稳定后再关闭开关。
