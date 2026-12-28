# 验收记录与运维说明

对应 `tasks.md` 的 1.4、6.2、7.1–7.3。离线功能、配置、事务与故障路径已通过自动化测试；真实测试环境的 Redis、SnailJob 调度与端到端联通性仍需由目标环境负责人按本文清单执行并补录证据。

## 一、离线验证结果（2026-12-27）

- risk：`mvn -q -pl folypay-modules/folypay-risk,folypay-modules/folypay-credit test` 全部通过（512 条，0 失败 / 0 错误 / 0 跳过）。
- credit：同次执行全部通过（447 条，0 失败 / 0 错误 / 0 跳过）。
- 覆盖范围：
  - MySQL/PostgreSQL 增量索引与回滚脚本在 H2 对应模式实际执行回滚（`RiskAsyncDecisionStreamSchemaTest`、`CreditAsyncDecisionStreamSchemaTest`）。
  - risk/credit 异步决策配置绑定、缺省值、非法值显式失败（`RiskAsyncDecisionStreamConfigurationTest`、`CreditAsyncDecisionConfigurationTest`）。
  - 受理快速返回、后台执行、失败事件与恢复、补件/重评异步受理与事件回写、额度调整/用信审批/版本化授信提交型处理、事件路由与哈希校验、消费重试/死信、对账恢复、后管查询与超时降级、投递指标与告警规则校验。
  - SnailJob 任务登记清单（`RiskJobRegistrationTest`、`CreditJobRegistrationTest`）确认既有任务与 `riskDecisionRecoveryJob` 均保留 `@JobExecutor` 名称。
- 尚未执行：目标测试/生产环境的真实 Redis 淘汰策略与持久化核查、SnailJob 容器内调度地址可达性与注册调度执行记录、跨服务端到端联通和故障演练。

## 二、Redis Stream 运维说明

### 1. 部署前配置检查

- 共享 Redis 禁止 `allkeys-*` 淘汰策略；建议开启 RDB/AOF。事件流不作为事实存储，事实保存在 `risk_outbox_event`、`credit_outbox_event` 与业务表，丢失由 Outbox 重投与定时对账兜底。
- 检查命令（只读）：

```bash
redis-cli CONFIG GET maxmemory-policy
redis-cli CONFIG GET appendonly
redis-cli CONFIG GET save
```

- risk Nacos 配置：`risk.outbox.channel=redis-stream|http`、`risk.event-stream.key`、`risk.event-stream.max-len`、`risk.decision.recovery-batch-size`、`risk.decision.recovery-min-age-seconds`、`risk.decision.recovery-processing-timeout-seconds`、`risk.decision.recovery-max-attempts`。
- credit Nacos 配置：`credit.risk.event-stream.enabled/key/group/dlq-key/read-count/read-timeout/claim-idle-timeout/claim-count/max-attempts/max-len`、`credit.risk.reconcile-min-age-seconds`、`credit.remote-summary.timeout-ms`。

### 2. 事件流、消费组与死信排查

```bash
# 流长度与死信长度
redis-cli XLEN risk:decision:events
redis-cli XLEN risk:decision:events:dlq

# 消费组待确认、滞后与消费者
redis-cli XPENDING risk:decision:events credit-risk-decision
redis-cli XINFO GROUPS risk:decision:events
redis-cli XINFO CONSUMERS risk:decision:events credit-risk-decision

# 查看死信内容（最近 20 条）
redis-cli XREVRANGE risk:decision:events:dlq + - COUNT 20
```

- 指标：`credit_risk_event_stream_length{stream="events|dlq"}`、`credit_risk_event_stream_pending`、`credit_risk_event_stream_lag`、`credit_risk_event_consumer_pending`、`credit_risk_event_consume_total{result="success|retry|dlq"}`；risk 侧 `risk_outbox_publish_total{result,event_type}`、`risk_outbox_dispatch_total{result="delivered|retry|dead"}`。
- 告警规则位于 `folypay-modules/folypay-credit/src/main/resources/monitoring/credit-risk-event-stream-alert-rules.yml` 与 `folypay-modules/folypay-risk/src/main/resources/monitoring/risk-alert-rules.yml`。
- 健康检查：`RiskDecisionEventStreamHealthIndicator` 在消费线程启动失败、未运行或事件流不存在时报告 `DOWN` 并带 `startupError`。
- 死信处理：确认死信对应 `credit_outbox_event`/`risk_decision` 当前状态后，优先通过后管 Outbox 人工重投或业务键恢复触发重新处理；修复代码或数据后再将死信消息重新写入原流（保留原 `eventId`、`payloadData`、`payloadHash`、`message` 字段）。

### 3. 投递通道切换与回滚

- 默认 `risk.outbox.channel=redis-stream`；切换 HTTP 时设置 `risk.outbox.channel=http` 并配置 `risk.outbox.publish-url`，无需改库。
- `evaluate`/`submitSupplement` 的异步受理语义属于契约变更，整体回滚需按 risk 与 credit 服务版本同步执行；回滚前保留 `risk_decision`、`risk_outbox_event`、`credit_outbox_event` 与业务状态，不清理事件流。

### 4. 索引脚本与回滚

- MySQL：`script/sql/legacy/ry-risk-async-decision-stream.sql`、`ry-credit-async-decision-stream.sql`。
- PostgreSQL：`script/sql/legacy/postgres/postgres_ry_risk_async_decision_stream.sql`、`postgres_ry_credit_async_decision_stream.sql`。
- 回滚分别为同目录 `*-rollback.sql`；回滚仅删除本次新增索引，不删除表或业务数据。

### 5. SnailJob 检查

- risk 组 `folypay_group` 需注册并调度：`riskOutboxPublishJob`、`riskDecisionRecoveryJob` 及既有 `riskReviewTimeoutJob`、`riskActionReconcileJob`、`riskDecisionArchiveJob` 等。
- credit 同组需保留：`creditRiskOutboxJob`、`creditRiskDecisionReconcileJob`、`creditRiskEventOutboxJob` 等既有任务。
- 检查：确认 Nacos `snail-job.enabled=true`、`snail-job.server.host/port` 在容器内可达、后台任务状态非停止且最近有执行记录；`riskDecisionRecoveryJob` 未执行时仍可通过后管手动恢复与 credit 对账任务兜底。

## 三、待目标环境补录项

- 任务 1.4：记录目标环境 Redis 检查命令实际输出、SnailJob 地址可达性与任务调度截图/编号。
- 任务 6.2：记录 SnailJob 后台任务注册清单与最近执行记录。
- 任务 7.1/7.2：按上述配置执行主链路受理 → Stream 投递 → credit 消费回写、Redis 不可用对账恢复、消费中断认领、死信重放、重复/乱序/旧版本/哈希不一致/毒消息/消费者重启等演练，补录命令、环境、时间与脱敏结果。
