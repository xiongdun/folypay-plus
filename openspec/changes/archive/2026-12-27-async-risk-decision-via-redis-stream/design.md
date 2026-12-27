# Design

## Context

见 `proposal.md - Why`。现有实现要点：

- credit 通过 `RiskService` / `DubboRiskServiceImpl` 调用 risk Dubbo `evaluate`、`getDecision`、`submitSupplement`、`getSupplement`、`ingestEventBatch`；`@DubboReference(timeout = 5000, retries = 0)`。主链路已在不同程度上落库/Outbox 化：进件与版本化授信、加验重评通过 `credit_outbox_event` + `CreditRiskDecisionService` 在虚拟线程触发 `evaluate`；用信审批在 `LoanApplyServiceImpl.approveInternal` 内同步 `evaluate`；额度调整在 `CreditLimitAdjustService.adjust` 内同步 `evaluate`；商城分期补件在 `InstallmentJourneyServiceImpl.submitSupplement` 内同步调用 `submitSupplement`。
- risk `DecisionApplicationService.evaluate` 同步完成参数校验、指纹幂等、`startAttempt` 抢占、LiteFlow `risk_decision_chain` 执行、证据持久化与 `completeAttempt`，失败调用 `failAttempt`（状态 `FAIL`，不写 Outbox）；`risk_outbox_event` 仅由成功证据持久化路径写入 `DECISION_FINAL` / `DECISION_ROUTE`，以及 `STEP_UP_REQUEST` / `SUPPLEMENT_REQUEST` / `REVIEW_CALLBACK`。Outbox 已有 `RiskOutboxDispatchService`（claim、退避重试、死信、人工重投）和可插拔 `RiskOutboxPublisher`，现有实现 `HttpRiskOutboxPublisher` 在 `risk.outbox.publish-url` 未配置时显式失败。
- credit `CreditRiskDecisionService.reconcile` 与 `creditRiskDecisionReconcileJob` 只覆盖 `CREDIT` / `LOAN` 申请，且授信固定按 `applyNo` 查询；版本化授信真实请求号为 `applyNo + "-V" + versionNo`，加验重评号为 `SU-{decisionId}-{applyId}-R`，存在查询错单缺口。无最小等待窗口，逐条远程查询。
- risk 管理端保留决策列表/详情/归档/回放、复审队列/详情/结论/补件/重评/恢复结果、Outbox 列表/详情/重投；credit 管理端保留进件/授信/用信详情风险摘要（`CreditRemoteSummaryService.riskSummary` 超时 1200ms、零重试）、审计风险证据、进件恢复、额度调整查询。
- 项目已有 Redis（Redisson 4.8.0，`folypay-common-redis` 已被 risk/credit 依赖）与 `folypay-common-bus` 的 `RedisMessageChannelBinder`（基于 Redisson `RStream` 的 Spring Cloud Bus Binder：`XADD` + trim maxLen、消费组、`autoClaim`、阻塞 `readGroup`、失败重投 `attempts+1`、超过 `maxAttempts` 写 DLQ、ack）；业务模块尚未接入 MQ，也没有业务级 `RStream` 使用。
- SnailJob 任务均已注册为 `@JobExecutor`；当前 Nacos 中 `snail-job.server.host` 为 `127.0.0.1:17888`，容器部署方式需核对任务实际可达性。

## Goals / Non-Goals

**Goals:**

- credit 主链路与 risk 对应主链路接口全部改为“受理即返回决策编号与处理状态”，执行与证据写入在 risk 异步完成。
- 风险结果经数据库 Outbox 可靠投递到 Redis Stream，credit 消费回写；消费支持确认、待处理认领、有限重试、死信与幂等。
- 不删除、不弱化任何既有定时任务与后管手动查询/恢复功能；对账任务补齐版本化请求号、额度调整、补件与扫描窗口。
- Redis Stream 只是通知通道，数据库 Outbox、风险决策事实与 credit 查询兜底始终是最终一致依据。

**Non-Goals:**

- 不引入 RocketMQ/Kafka 等新中间件；保留 `RiskOutboxPublisher` 抽象，后续可替换通道实现。
- 不改变 risk 策略执行语义、证据不可变、最终结论规则与 credit 账务/合同/额度职责边界。
- 不把贷后事件 `ingestEventBatch` 改为异步（其调用方已有 Outbox 补偿，不属于决策主链路）。
- 不重写客户旅程轮询协议；只确保处理中、补件与恢复状态在异步语义下正确返回。
- 不建设外部监控平台；指标复用现有 Micrometer/Prometheus 与日志告警。

## Decisions

### D1 风险决策契约：受理与执行分离

- **保留接口名，调整返回语义**：`RemoteRiskService.evaluate` 变为幂等受理入口：校验请求、计算指纹、按 `(sceneCode, requestId)` 查询或插入 `risk_decision`、校验指纹、已终态直接返回已有结果；否则将决策置为待执行（`processStatus = PENDING`、`finalFlag = N`，必要时记录 `start_time`/更新状态）并返回 `RemoteRiskDecisionVo`（含 `decisionId`、`requestId`、`processStatus`）。同接口名兼容序列化，但语义为 **BREAKING**，调用方必须改用事件或 `getDecision` 取最终结果。
- **`submitSupplement` 异步受理**：校验补件与原决策归属、登记补件受理事实（`RiskReviewTask`/`RiskReviewAction` 既有事务），以原决策 ID 关联创建待执行重评决策后立即返回 `RemoteRiskSupplementResultVo`（`requestId`、`decisionId`、`reassessmentRequestId`、`processStatus = PROCESSING`、`finalFlag = false`）；`getSupplement` 保持只读查询，返回补件事实、关联重评当前状态或最终结果。
- **后管重评入口复受理语义**：`RiskDecisionController.reassess`、`RiskReviewController.reassess`、`RiskReviewServiceImpl.reassess`、`DecisionReassessmentService.reassess`、`RiskSupplementCommandService.submit` 都走同一受理服务，返回处理中状态；结果在既有决策详情/列表/复审详情查询。
- **执行与抢占**：`DecisionApplicationService` 拆为 `accept(...)`（受理）与 `execute(decisionId)`（执行）。受理事务提交后通过虚拟线程执行器触发 `DecisionExecutionWorker.execute(decisionId)`；执行使用条件更新 `startAttempt`（`PENDING`/`FAIL`/`WAITING_DATA` 或滞留超过阈值的 `PROCESSING` → `PROCESSING`，`attempt_no + 1`）保证同一决策仅一个执行者；LiteFlow 链、证据持久化、`completeAttempt` 与成功 Outbox 事件仍在同一事务内完成。
- **受理最小 SQL**：受理阶段不做变量解析、策略/模型/外部数据调用、证据批量写入；目标返回耗时为若干本地 SQL。Dubbo 受理调用与查询调用超时应与现状解耦配置（建议受理/查询 ≥5000ms，只读摘要仍零重试且异常降级 `UNAVAILABLE`）。
- **备用**：新增 `submitDecision` 新方法并保留 `evaluate` 同步（契约分叉、调用方易误用，不采用）；由 credit 自建待执行队列直接调用 risk（破坏 risk 决策状态机归属，不采用）。

### D2 执行失败、重试与恢复任务

- 执行异常沿用 `failAttempt` 将本次尝试置为 `FAIL` 并记录原因；同时在同事务写入 `DECISION_FAILED` Outbox 事件（确定性事件编号 `DECISION_FAILED-{decisionId}-{attemptNo}`，载荷为失败状态决策 VO 与 `attemptNo`），由事件通道通知 credit 保持可恢复处理失败/处理中，而非业务拒绝。
- 新增 risk 定时任务 `riskDecisionRecoveryJob`（SnailJob）：调用 `DecisionApplicationService.recoverPending(now, batchSize)`，按配置最小等待窗口筛选 `PENDING`、到期 `FAIL`、`WAITING_DATA`、及 `start_time` 早于恢复阈值的 `PROCESSING`，逐条条件抢占执行；受最大尝试次数约束，达到上限后保持 `FAIL` 等待调用方按原请求号重新提交或后管恢复，不无限空转。
- 即时触发使用事务提交后回调 + 虚拟线程执行器；执行器拒绝或实例崩溃时由恢复任务接管，不阻塞受理响应。
- 现有 `riskOutboxPublishJob`、`riskReviewTimeoutJob`、`riskActionReconcileJob`、`riskDecisionArchiveJob` 等全部保留；发布任务仍按 Outbox 状态机退避、死信与人工重投。部署时核对并修正容器内 SnailJob 调度地址/注册，确保所有任务真实执行。

### D3 Redis Stream 事件通道

- **投递端**：新增 `RedisStreamRiskOutboxPublisher implements RiskOutboxPublisher`，通过 `RedissonClient.getStream(streamKey)` 执行 `XADD`（字段化条目，`trimNonStrict().maxLen(maxLen)` 控制容量），投递成功才返回，任何 Redis 异常包装为 `ServiceException` 交由 `RiskOutboxDispatchService` 退避/死信/人工重投。保留 `HttpRiskOutboxPublisher`，由 `risk.outbox.channel`（`redis-stream` 默认 / `http`）选择实现，未配置或不可用显式失败。
- **事件字段**：`eventId`、`eventType`、`aggregateType`、`aggregateId`、`sceneCode`、`requestId`、`decisionId`、`attemptNo`、`schemaVersion`、`payloadData`、`payloadHash`、`headersJson`、`traceId`、`occurredAt`。事件类型：既有 `DECISION_FINAL`、`DECISION_ROUTE`、`SUPPLEMENT_REQUEST`、`STEP_UP_REQUEST`、`REVIEW_CALLBACK` 加新增 `DECISION_FAILED`。
- **流与消费组配置**：默认 stream `risk:decision:events`，死信 `risk:decision:events:dlq`，消费组 `credit-risk-decision`，消费者名 `${spring.application.name}:${instance}:${port}`。新消费组首次以 `$` 创建（避免重放历史）；上线前已存在但未消费的历史事件由定时查询兜底。
- **消费端** `RiskDecisionEventStreamConsumer`（credit）：
  - `SmartLifecycle` 启动单消费循环（专用虚拟线程/线程）：先按空闲阈值 `autoClaim` 认领待处理消息（`StreamMessageId.MIN` 起，批量 `claimCount`），再阻塞 `readGroup`（`neverDelivered`、`readCount`、`readTimeout`）。
  - 处理每条消息：解析字段、校验必要标识、用 `EncryptUtils.encryptBySha256(payloadData)` 校验 `payloadHash`；在本地事务内按 `eventId`/`requestId`/`decisionId` 幂等回写 credit 状态；提交成功后 `ack`。
  - 失败处理沿用 `RedisMessageChannelBinder` 模式：重新写入原流尾部并携带 `attempts+1` 字段后确认原消息，避免毒消息阻塞队首；达到 `maxAttempts` 写入死信流并确认原消息，保留字段供排查与人工重放（管理端/运维通过原业务键恢复或重放）。哈希不一致直接进死信，不改业务。
  - 与业务解耦：handler 只调用既有领域服务/幂等方法（`applyRiskResult`、补件回写、额度调整结果处理），不直接跨表修改。
- **事件路由**：
  - `DECISION_FINAL` / `DECISION_ROUTE` / `DECISION_FAILED` 按 `sceneCode` 路由：`CREDIT` 先按 `requestId` 匹配当前版本 `riskRequestId`、补件重评号 `reassessmentRequestId`、加验重评号 `SU-...-R` 或旧版 `applyNo`；`LOAN` 按 `applyNo`；`LIMIT_ADJUST` 按额度调整 `requestId` 匹配 `CreditRiskAction`。分别调用授信/版本化授信/用信/额度调整/补件既有幂等回写。非最终 `DECISION_ROUTE`（人工、补件、等待数据）只更新中间展示与处理状态，不形成最终业务终态。
  - `SUPPLEMENT_REQUEST` / `STEP_UP_REQUEST` 指令事件按确定性键更新/补齐补件项、加验指令（复用 `CreditRiskStepUpService` 等既有幂等入口，重复事件不重复创建）；`REVIEW_CALLBACK` 按人工复审最终结论事件处理。
  - 事件回写同时尝试更新对应 `credit_outbox_event`（按场景与请求号匹配）为已完成/记录决策，未匹配到 outbox 时仍直接按业务键回写。
- **容量与监控**：`XLEN`、`XPENDING`、消费滞后、死信数量、投递失败/重试/死信、处理失败计数接入 Micrometer 并配置阈值告警；部署前确认共享 Redis `maxmemory-policy` 非 `allkeys-*` 且建议开启持久化，事件流不作为事实存储。

### D4 credit 主链路异步化与对账修复

- **进件/版本化授信/加验重评**：`CreditOutboxEventServiceImpl` 仍按原请求入队 `credit_outbox_event`；`CreditRiskDecisionService.process` 改为提交型处理：哈希校验、加载请求、调用 `riskService.evaluate(request)` 取得 `decisionId` 与 `PENDING/PROCESSING` 后记录决策号并保持 outbox 为 `PROCESSING`/可重试等待态，不再等待最终结果，也不因处理中标记失败；已存在最终结果时直接路由。结果由事件或对账推进，`triggerAfterCommit` 与补偿任务保持。
- **用信审批**：`LoanApplyServiceImpl.approveInternal` 在事务内完成校验、固定快照、创建/复用 `credit_outbox_event`（`sceneCode=LOAN`、`requestId=applyNo`、聚合为用信申请），将流程状态置为处理中并提交；事务提交后异步提交 risk，返回值改为受理/处理中；最终结论由事件或 `CreditLoanAdminService.approve` 的命令幂等结果与对账推进，复用既有 `routeRiskResult` 与商城用信自动放款后置逻辑。管理端审批按钮与状态查询保留。
- **额度调整**：`CreditLimitAdjustService.adjust` 在创建/复用 `CreditRiskAction` 后入队并异步提交 `LIMIT_ADJUST` 决策，立即返回处理中回执与决策号；新增幂等 `applyRiskResult`/结果处理入口复用既有 `handleResult` 逻辑，由事件与对账调用，仅最终通过时更新额度与流水；`CreditRiskDecisionService` 路由支持 `LIMIT_ADJUST`（按 `requestId` 定位 `CreditRiskAction`）。既有 `query(requestId)` 保留。
- **商城分期补件**：`InstallmentJourneyServiceImpl.submitSupplement` 落库补件受理事实后调用异步 `submitSupplement` 受理并保存 `reassessmentRequestId`/`reassessmentDecisionId`/处理中状态后返回；事件按重评请求号或决策号回写既有 `applySupplementResult`；`getSupplement` 继续按补件请求号查询并更新；`currentSupplements` 等只读查询保留（异常隔离）。
- **对账兜底** `CreditRiskDecisionService.reconcile` 与 `creditRiskDecisionReconcileJob` 保留并增强：
  - 按状态与最小等待窗口（避免与事件并发、减少无效远程查询）取有限批次；
  - 授信：旧版用 `applyNo`，版本化/加验重评使用有效版本 `CreditApplyVersion.riskRequestId`（或最近 outbox 的非旧请求号），不再固定 `applyNo`；
  - 用信：`LOAN + applyNo`；
  - 额度调整：`LIMIT_ADJUST + action.requestId` 对处理中/到期的 `CreditRiskAction`；
  - 补件：处理中/未知补件按 `getSupplement` 或关联重评请求号 `getDecision`；
  - 结果统一走既有幂等回写，记录 `RECONCILE:` 来源；`getDecision` 返回 `PENDING/PROCESSING` 视为等待不标记失败；受单批上限与任务频率约束，若批次耗时超阈值再评估扩展批量查询契约。
- **credit 查询口径修复**：复用统一方法解析有效风险请求号（旧申请 `applyNo`、版本化 `applyNo-V{n}`、加验重评号），替换 `CreditGrantAdminService.detail`、`CreditAuditAdminService.riskEvidence`、`VersionedCreditGrantServiceImpl.fillRiskReview`、`InstallmentJourneyServiceImpl` 中固定按 `applyNo` 查询的摘要/复审查询，确保后管手动查询与版本化结果一致。

### D5 后管手动查询与恢复能力清单（保持可用）

- risk：`GET /decision/list`、`/decision/{id}`、`/decision/archive/{id}`、`POST /decision/{id}/replay`、`POST /review/{taskId}/recover-result`、`POST /outbox/{outboxId}/replay`、`/outbox/list`、`/outbox/{id}`、`/review/list`、`/review/{taskId}`、复审结论/补件接口全部保留；`/decision/{id}/reassess`、`/review/{taskId}/reassess` 改为异步受理并返回处理中，结果通过既有查询查看。
- credit：授信/用信/进件详情风险摘要（`CreditRemoteSummaryService` 保留短超时、零重试与 `UNAVAILABLE` 降级，超时阈值可配置）、审计风险证据与处置查询、进件恢复（`CreditIntakeAdminService.recover`）、额度调整查询、详情中的复审/补件只读查询全部保留。
- 上述查询均为同步只读，不触发决策执行、不写风险状态；恢复/重评/重投按钮仍使用原业务请求号或原 Outbox 事件编号保持幂等。

### D6 配置、发布顺序与回滚

- 新增配置（Nacos 示例与本地默认值）：`risk.outbox.channel=redis-stream`、`risk.event-stream.key=risk:decision:events`、`risk.event-stream.max-len=10000`；`risk.decision.recovery-batch-size=50`、`risk.decision.recovery-min-age-seconds=30`、`risk.decision.recovery-processing-timeout-seconds=300`、`risk.decision.recovery-max-attempts=5`；`credit.risk.event-stream.enabled=true`、`credit.risk.event-stream.key/group/dlq-key/read-count/read-timeout/claim-idle-timeout/claim-count/max-attempts/max-len`；`credit.risk.reconcile-min-age-seconds=30`；`credit.remote-summary.timeout-ms=1200`。
- 发布顺序：先部署 risk（兼容读取旧请求，新增异步受理、恢复任务、Redis Stream 发布与 Outbox 新事件；`evaluate` 语义切换需与 credit 同步窗口）；再部署 credit（消费者、受理型 outbox、主链路异步化、对账与查询修复）；最后核对 SnailJob 任务与 Redis 策略并开启临时告警观察。
- 数据库仅按需补充查询索引（`risk_decision` 状态/创建或更新时间、`credit_outbox_event` 状态/下次重试、`credit_apply`/`credit_apply_version`/`loan_apply`/`credit_risk_action`/`credit_installment_supplement` 状态与更新时间），不新增业务表。
- 回滚：可通过 `risk.outbox.channel=http` 切回 HTTP 发布，但 `evaluate` 异步语义为契约变更，需按服务版本整体回滚；回滚前保留 `risk_decision`、Outbox 与 credit 状态，不丢事实。

## Risks / Trade-offs

- [BREAKING：`evaluate`/`submitSupplement` 返回语义变化] → 仓库内调用点全部同步改造并更新契约 javadoc/测试；发布窗口协调 risk 与 credit，版本不匹配时调用方按 `PROCESSING` 处理不会误判最终结论，但旧 credit 可能将处理中当技术失败，要求同步发布。
- [Redis 共享实例淘汰或重启丢消息] → 确认 `maxmemory-policy` 与持久化策略，事件流设专用前缀与裁剪；Outbox 保留重试与人工重投，credit 对账任务兜底。
- [单条毒消息或消费失败阻塞] → 失败重投尾部、限制尝试次数、超限进死信，持久化 `attempts`，避免阻塞同批后续消息。
- [事件重复与乱序] → 事件编号确定性、载荷哈希校验、credit 各回写方法按状态机/版本/决策号幂等；旧版本与迟到事件只记审计不改当前有效状态。
- [受理阶段仍受远程 MySQL RTT 影响] → 受理仅保留必要 SQL 并精简查询路径，调用超时提升到可覆盖若干次 SQL 往返；受理超时可安全重试（幂等）。
- [SnailJob 调度不可达导致恢复任务不执行] → 作为验收项核对容器网络与调度地址，检查任务执行记录与恢复指标；关键兜底同时提供后管手动恢复入口。
- [对账逐条远程查询成本高] → 最小等待窗口、批次上限、任务频率与耗时指标控制；必要时再评估批量查询契约。
- [版本化请求号遗漏] → 统一风险请求号解析方法并由契约测试覆盖版本化、加验重评、补件重评三条路径的提交、事件路由与对账。

## Migration Plan

1. 前置检查：索引脚本与回滚脚本；Redis 策略/持久化确认；SnailJob 调度可达性确认；契约测试覆盖新异步返回与查询。
2. risk 侧：拆受理/执行、新增执行触发与 `riskDecisionRecoveryJob`、`DECISION_FAILED`、Redis Stream 发布与通道开关、补件/重评/复审后管入口异步化、失败与证据事务一致性测试。
3. credit 侧：新增消费者与处理器、outbox 提交型处理、进件/版本化授信/用信审批/额度调整/商城补件/加验重评异步化、reconcile 修复、查询口径与超时配置、后管查询回归测试。
4. 端到端与故障验收：正常主链路受理时延与最终回写；事件重复、乱序、哈希不一致、消费中断认领、连续失败死信与人工重放；Redis 不可用与恢复；定时对账与后管手动恢复；risk/credit 两组定时任务实际执行证据。

## Open Questions

- 无阻断性未决项；`risk.outbox.channel` 的默认值、重试/扫描窗口与超时数值按测试环境实测后写入 Nacos 配置，不改变本设计的语义。
