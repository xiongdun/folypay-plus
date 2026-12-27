# Tasks

## 1. 契约、配置与数据准备

- [x] 1.1 更新 `folypay-api-risk` 契约与注释：明确 `RemoteRiskService.evaluate`、`submitSupplement` 为幂等异步受理并返回决策编号与 `PENDING/PROCESSING`，`getDecision`、`getSupplement` 为同步只读查询；补充失败事件、异步状态与后管查询语义；验证契约测试（`RemoteRiskServiceImplTest`、`RiskDecisionOpenApiContractTest`、`DubboRiskServiceImplTest`）更新并通过
- [x] 1.2 编写 MySQL/PostgreSQL 增量索引与回滚脚本：覆盖 `risk_decision` 状态/更新时间、`credit_outbox_event` 状态/下次重试、`credit_apply`、`credit_apply_version`、`loan_apply`、`credit_risk_action`、`credit_installment_supplement` 的异步状态与更新时间查询；验证脚本在测试库执行与回滚成功且现有测试通过
- [x] 1.3 为 risk/credit 新增并绑定异步决策配置：`risk.outbox.channel`、`risk.event-stream.*`、`risk.decision.recovery-*`、`credit.risk.event-stream.*`、`credit.risk.reconcile-min-age`、`credit.remote-summary.timeout-ms`，同步 Nacos 示例；验证配置绑定、缺省值与非法值测试通过
- [ ] 1.4 核查测试环境 Redis 淘汰策略/持久化与容器内 SnailJob 调度地址可达性，记录检查结果并修正 Nacos 调度配置；验证提供实际配置检查输出与任务可调度证据

## 2. risk 异步受理与执行

- [x] 2.1 拆分 `DecisionApplicationService` 为异步受理与执行两阶段：受理完成校验、请求指纹、幂等固化与待执行决策落库并立即返回决策编号和 `PENDING/PROCESSING`，不执行变量、策略、模型或证据写入；验证受理响应不等待决策链、重复/并发提交返回同一决策且不重复执行测试通过
- [x] 2.2 实现 `DecisionExecutionWorker` 与事务提交后虚拟线程触发（触发被拒绝时降级到恢复任务），执行沿用 LiteFlow 链、证据持久化与 `completeAttempt` 同事务，使用条件抢占保证同一决策只被一个执行者处理；验证受理快速返回、执行后最终结果与证据完整、并发抢占唯一执行测试通过
- [x] 2.3 完善异步执行失败路径：技术失败调用 `failAttempt` 保持可恢复 `FAIL`，并在同事务写入 `DECISION_FAILED` Outbox 事件（确定性事件编号含 `decisionId` 与 `attemptNo`、载荷与哈希）；验证失败不产生最终通过/拒绝、失败事件可投递且重试幂等测试通过
- [x] 2.4 实现 `DecisionApplicationService.recoverPending` 与 `RiskDecisionRecoveryJob`（SnailJob），按最小等待窗口扫描 `PENDING`、到期 `FAIL`、`WAITING_DATA` 与滞留 `PROCESSING` 并条件抢占恢复，受最大尝试次数约束；验证实例重启/触发丢失后恢复执行、重复调度不重复副作用、达到上限保持 `FAIL` 测试通过
- [x] 2.5 将 `submitSupplement` 及后管重评入口（`RiskSupplementCommandService.submit`、`DecisionReassessmentService.reassess`、`RiskReviewServiceImpl.reassess`、`RiskDecisionController.reassess`、`RiskReviewController.reassess`）改为异步受理：先固化补件/重评受理事实并返回处理中状态与关联决策编号；`getSupplement` 保持只读查询；验证补件异步受理、重评查询、重复提交幂等与后管接口契约测试通过
- [x] 2.6 保持 `getDecision`/`getSupplement` 只读查询不触发执行或创建决策，分别记录受理耗时与异步执行耗时指标；验证查询无副作用、状态返回完整与指标采集测试通过

## 3. risk 可靠事件投递

- [x] 3.1 实现 `RedisStreamRiskOutboxPublisher`（Redisson `RStream` 字段化 `XADD`、按配置裁剪 `maxLen`、投递异常显式抛出交由 Outbox 退避/死信/人工重投），并按 `risk.outbox.channel` 选择 Redis Stream 或既有 HTTP 实现；验证发布成功、Redis 异常进入重试/死信、通道配置切换测试通过
- [x] 3.2 固化事件字段契约与六类事件构造：`eventId`、`eventType`、`aggregateType`、`aggregateId`、`sceneCode`、`requestId`、`decisionId`、`attemptNo`、`schemaVersion`、`payloadData`、`payloadHash`、`headersJson`、`traceId`、`occurredAt`，覆盖 `DECISION_FINAL`、`DECISION_ROUTE`、`DECISION_FAILED`、`SUPPLEMENT_REQUEST`、`STEP_UP_REQUEST`、`REVIEW_CALLBACK`；验证各事件字段完整、重复投递事件编号与载荷一致、哈希校验测试通过
- [x] 3.3 增加事件流容量与可观测性：流长度/待确认/消费滞后/死信指标、投递失败/重试/死信指标与告警配置，并保留人工重投入口；验证指标注册、告警阈值配置与 Outbox 人工重投测试通过
- [x] 3.4 更新 risk 运维配置示例与说明（stream key、DLQ key、maxLen、通道开关、恢复任务参数与 SnailJob 注册）；验证配置项与设计文档一致且缺失配置时显式失败测试通过

## 4. credit 事件消费与提交适配

- [x] 4.1 实现 `RiskDecisionEventStreamConsumer`：消费组首次以 `$` 创建、`autoClaim` 认领超时待处理、阻塞 `readGroup`、事务提交后 `ack`、失败以 `attempts+1` 重投尾部、超过最大尝试次数进入 DLQ、载荷哈希不一致进 DLQ；验证消费确认、实例中断认领、失败重试、死信与哈希不一致测试通过
- [x] 4.2 实现事件路由处理器：按 `sceneCode` 与 `requestId` 路由 `CREDIT`（旧 `applyNo`、版本化 `applyNo-V{n}`、加验重评 `SU-...-R`、补件 `reassessmentRequestId`）、`LOAN`、`LIMIT_ADJUST`（`CreditRiskAction`）以及 `SUPPLEMENT_REQUEST`/`STEP_UP_REQUEST`/`REVIEW_CALLBACK`，统一调用既有领域幂等回写并更新匹配的 `credit_outbox_event`；验证各场景路由、重复/乱序/迟到旧版本忽略测试通过
- [x] 4.3 为消费端增加消费成功/失败/重试/死信/待确认指标与启动失败日志/健康检查；验证指标与异常处理测试通过
- [x] 4.4 适配 `CreditRiskDecisionService.process` 为提交型处理：调用 `evaluate` 后记录决策编号并保持处理中等待事件，不因 `PENDING/PROCESSING` 标记失败，失败按退避重试，支持 `LIMIT_ADJUST` 场景路由；验证提交型 Outbox、处理中不误判、重试与幂等测试通过

## 5. credit 主链路异步化

- [x] 5.1 用信审批异步化：`LoanApplyServiceImpl.approveInternal` 在事务内固定快照、创建/复用 `LOAN` Outbox 与处理中状态并返回受理，提交后触发异步 risk 受理，结果由事件或对账经既有 `applyRiskResult` 推进双状态机与商城自动放款后置逻辑；验证审批受理响应、最终通过/拒绝/技术失败回写、重复点击幂等测试通过
- [x] 5.2 额度调整异步化：`CreditLimitAdjustService.adjust` 创建/复用 `CreditRiskAction` 后入队并异步受理 `LIMIT_ADJUST` 决策返回处理中回执，抽取幂等结果处理供事件与对账复用，仅最终通过时更新额度与流水；验证处理中回执、通过/拒绝/失败分支、重复请求幂等与 `query` 只读测试通过
- [x] 5.3 商城分期补件异步化：`InstallmentJourneyServiceImpl.submitSupplement` 落库受理事实并异步受理补件/重评，保存 `reassessmentRequestId`、`reassessmentDecisionId` 与处理中状态后立即返回，事件按重评标识回写 `applySupplementResult`，`getSupplement` 与只读补件查询保留；验证补件受理/查单恢复/事件回写/重复提交幂等及相关旅程契约测试通过
- [x] 5.4 版本化授信与加验重评走提交型异步路径：`submitVersion`、`CreditRiskStepUpService.maybeTriggerReevaluation` 的 Outbox 只提交受理，结果事件按版本真实 `riskRequestId` 与加验重评号回写，旧版本结果迟到不推进当前版本；验证版本化提交受理、加验重评关联、旧版本结果忽略测试通过
- [x] 5.5 授信进件 `CreditIntakeServiceImpl.applyCredit` 与 `CreditRiskDecisionService` 既有路径适配异步受理，进件返回受理与处理中状态，最终结果由事件或对账回写且幂等；验证进件受理不等待风险执行、最终回写、重复提交幂等测试通过

## 6. 定时任务与后管手动查询保留

- [x] 6.1 修复 `CreditRiskDecisionService.reconcile`：增加最小等待窗口与有限批次、按有效版本真实风险请求号查询版本化/加验重评授信、覆盖 `LIMIT_ADJUST` 与处理中/未知补件、将 `PENDING/PROCESSING` 视为等待；验证各场景对账恢复、窗口过滤、批次上限与幂等测试通过
- [ ] 6.2 核对并保留全部既有定时任务及新增恢复任务：risk 的 `riskOutboxPublishJob`、`riskReviewTimeoutJob`、`riskActionReconcileJob`、`riskDecisionArchiveJob` 等，credit 的 `creditRiskOutboxJob`、`creditRiskDecisionReconcileJob`、`creditRiskEventOutboxJob` 等，以及 `riskDecisionRecoveryJob` 的 SnailJob 注册与调度配置；验证任务清单完整、执行记录与回归测试通过
- [x] 6.3 统一解析有效风险请求号并修复后管查询口径：`CreditGrantAdminService.detail`、`CreditAuditAdminService.riskEvidence`、`VersionedCreditGrantServiceImpl.fillRiskReview`、`InstallmentJourneyServiceImpl` 使用真实请求号查询，`CreditRemoteSummaryService` 保留零重试与 `UNAVAILABLE` 降级并支持可配置超时；验证版本化详情摘要、审计风险证据、只读查询降级测试通过
- [x] 6.4 后管手动恢复/重评/重投入口回归：`CreditIntakeAdminService.recover`、`CreditLimitAdjustService.query`、risk 决策列表/详情/归档/回放、复审队列/详情/结论/补件/恢复结果、Outbox 列表/详情/重投、`/decision/{id}/reassess` 与 `/review/{taskId}/reassess` 异步受理返回；验证权限、幂等与接口契约测试通过

## 7. 集成验证与交付

- [ ] 7.1 编写并执行端到端集成测试：主链路受理快速返回 → Redis Stream 投递 → credit 消费回写最终状态；事件丢失或 Redis 不可用后定时对账恢复；消费中断认领与死信人工重放；后管手动查询与恢复可用
- [ ] 7.2 执行故障与边界验收：重复事件、乱序与旧版本、载荷哈希不一致、单条毒消息、消费者重启、SnailJob 未执行时的后管恢复与人工重投；记录实际命令、环境与结果，不得以注释或跳过测试作为通过证据
- [x] 7.3 按项目惯例补充验收记录与运维说明（Redis Stream、消费组与死信排查、通道切换、索引回滚、SnailJob 检查），验证文档与配置一致
