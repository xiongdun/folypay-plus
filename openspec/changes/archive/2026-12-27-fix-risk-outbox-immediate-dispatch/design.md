# Design

## Context

risk 决策异步执行完成后，`RiskDecisionEvidencePersistence` 在同一事务写入最终/路由 Outbox 以及补件、加验指令；技术失败由 `DecisionApplicationService` 写入 `DECISION_FAILED`；人工复审与补件由 `RiskReviewTransactionService` 写入 `SUPPLEMENT_REQUEST`、`REVIEW_CALLBACK`。当前没有任何写入点触发即时投递，只有 SnailJob `riskOutboxPublishJob` 扫描 `risk_outbox_event` 并调用 `RiskOutboxDispatchService.dispatchDue`。线上核查发现 24 条 risk Outbox 全部停留在 `PENDING`、Redis 流长度为 0，说明调度任务实际未运行，credit 消费者和信用对账均无法推进。

## Goals / Non-Goals

**Goals:**
- risk 正常完成决策后无需依赖 SnailJob 首投，事务提交后立即将事件写入 Redis Stream。
- 保留 Outbox 可靠性：发布失败仍按既有 claim/成功/失败退避/死信状态机记录，可由定时任务或人工重投恢复。
- 事务未提交前绝不发布事件，避免消费者查不到已提交的业务快照或决策状态。
- 覆盖所有 risk Outbox 写入路径，而不是只修复最终事件。

**Non-Goals:**
- 不改变 Redis Stream 消息格式、消费组协议、credit 消费幂等逻辑。
- 不删除或替换 SnailJob 任务；仍需要部署侧核对任务注册与调度以承担失败重试与恢复。
- 不自动重放历史积压事件；历史数据通过既有管理端重投或申请恢复入口处理。
- 不调整 credit 用信审批状态机、放款流程或支付逻辑。

## Decisions

1. **在 Outbox 服务提供事务提交后即时投递入口**
   - `RiskOutboxDispatchService` 新增 `dispatchAfterCommit(Long outboxId)`：事务同步激活且当前存在实际事务时注册 `TransactionSynchronization.afterCommit`；无实际事务时直接执行即时投递。
   - 即时投递通过 `dispatchEventNow` 读取事件，仅处理 `PENDING`/`FAIL` 且到达 `availableTime`、`nextRetryTime` 的事件，复用现有 `claim` 乐观锁与 `deliver` 流程（发布成功标记 `SUCCESS`，失败按指数退避标记 `FAIL`/`DEAD`）。
   - `dispatchAfterCommit` 对非事务异常捕获并记录告警，确保已提交的决策不会因事件投递异常反向失败；事件状态机仍保留待补偿记录。

2. **所有 risk Outbox 写入点统一触发**
   - `RiskDecisionEvidencePersistence.persistOutbox` 插入 `DECISION_FINAL`/`DECISION_ROUTE` 与 `STEP_UP_REQUEST` 后触发；因处于 `EvidencePersistComponent` 事务内，实际发布发生在事务提交后。
   - `DecisionApplicationService.publishFailureEvent` 插入或复用 `DECISION_FAILED` 后触发。
   - `RiskReviewTransactionService` 在补件指令插入、人工复审最终回调插入或恢复后触发。
   - 触发依赖使用可选注入字段，兼容现有离线单元测试构造器；未注入时不改变既有测试语义。

3. **补偿任务保持原状**
   - `riskOutboxPublishJob` 继续调用 `dispatchDue` 处理失败重试、服务重启遗留 `SENDING` 与未即时投递的事件；人工重投接口保持同步发布语义。
   - 不新增本地轮询线程，避免与 SnailJob 重复抢占；即时投递只解决主路径首投依赖。

## Risks / Trade-offs

- [即时发布与其他事务存在时序差异] → 仅在 risk 本地事务提交后发布；credit 侧消费失败仍保留现有尾部重投、对账与手动恢复兜底。
- [Redis 临时不可用导致即时发布失败] → `deliver` 捕获异常并记录 `FAIL` 退避，不影响决策事务；需确保 SnailJob 恢复任务可用或将事件人工重投。
- [历史积压 Outbox 不会被新逻辑自动补发] → 避免旧决策事件覆盖新状态；通过管理端按原事件重投或按原请求恢复当前申请。
- [可选注入为空] → 生产 Spring 容器自动注入；离线测试默认无投递行为，新增测试显式验证触发。

## Migration Plan

1. 发布包含 risk 即时投递的版本。
2. 对当前停留在 `PROCESSING/APPLYING` 的申请，确认 risk 最终决策后执行 credit 用信恢复或对 risk 管理端对应 Outbox 事件人工重投。
3. 核对 SnailJob 中 `riskOutboxPublishJob`、`riskDecisionRecoveryJob`、`creditRiskOutboxJob`、`creditRiskDecisionReconcileJob` 任务注册与调度地址，作为即时投递失败后的补偿保障。
