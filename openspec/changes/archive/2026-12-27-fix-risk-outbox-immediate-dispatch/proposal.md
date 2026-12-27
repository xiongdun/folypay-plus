# Proposal

## Why

线上用信申请 `LA2137125258034434049` 的 risk 决策已是 `SUCCESS/PASS/Y`，但 `credit_outbox_event` 仍为 `PROCESSING`、`risk_outbox_event` 的 `DECISION_FINAL` 事件一直为 `PENDING`，Redis Stream `risk:decision:events` 长度为 0，导致 credit 事件消费者收不到通知，用信申请停留在 `PROCESSING/APPLYING`。根因是 risk 新写入的 Outbox 事件只依赖 SnailJob 的 `riskOutboxPublishJob` 首次投递；当 SnailJob 未调度或不可达时，事件不会进入 Redis Stream，且 `creditRiskDecisionReconcileJob` 同样未运行。

## What Changes

- 为 risk Outbox 增加事务提交后即时投递能力：证据持久化、失败事件、人工复审与补件等路径写入 Outbox 后，在当前事务提交完成后立即抢占并发布事件到 Redis Stream。
- 即时投递复用现有 Outbox 状态机、乐观锁抢占、退避重试、死信与人工重投；即时发布失败记录失败状态并保留补偿任务恢复路径，不影响已提交的决策结果。
- 保留现有 `riskOutboxPublishJob`、`riskDecisionRecoveryJob` 与 credit 对账任务作为兜底，不自动重放历史积压 Outbox，避免旧决策事件产生过时业务影响。
- 补充回归测试覆盖事务提交后即时发布、事务未提交前不发布、即时发布异常不破坏已提交决策以及失败事件/证据事件触发投递。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `risk/decision`: 决策结果事件写入 Outbox 后须在事务提交后立即尝试投递，定时发布任务仅作为失败重试与兜底恢复。

## Impact

- 后端：`RiskOutboxDispatchService`、`RiskDecisionEvidencePersistence`、`DecisionApplicationService`、`RiskReviewTransactionService` 及对应风险服务测试。
- 配置：无新增配置项；继续使用 `risk.outbox.channel=redis-stream` 与既有 Redis Stream 配置。
- 历史积压 `risk_outbox_event` 仍需通过管理端人工重投或既有恢复入口处理。
