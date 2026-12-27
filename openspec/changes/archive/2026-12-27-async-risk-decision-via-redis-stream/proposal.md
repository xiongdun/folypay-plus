# Proposal

## Why

授信、用信、版本化授信、额度调整和补件重评等主链路仍在同步等待 risk 的决策结果。当前环境下 risk 单次决策耗时约 13–14 秒（远程 MySQL 每次 SQL 往返约 240ms，单笔决策有数十次串行查询与证据写入），而 credit 的 Dubbo 超时为 5 秒且不重试，导致服务端已成功生成 `SUCCESS/PASS` 决策后，业务侧仍必然收到超时错误并按技术失败处理。需要将“提交决策”与“执行决策”解耦：调用方提交后立即获得决策编号与处理中状态，risk 异步执行并通过可靠事件通道通知，credit 消费回写；同时保留定时任务查询兜底与后管手动查询/恢复功能，并让 risk 侧对应主链路接口一并异步化，而不是只改造 credit。

## What Changes

- risk 决策主链路接口改为异步受理：`evaluate`、`submitSupplement` 及后管重评触发在完成参数校验、请求指纹幂等固化后立即返回 `decisionId`、`requestId` 与 `PENDING/PROCESSING`；最终结论、证据与 Outbox 在同一事务落库。
- 覆盖 risk 侧全部主链路场景：`CREDIT`、`LOAN`、`LIMIT_ADJUST`、补件/加验/新版本关联重评以及人工复审结论；对应地，credit 的授信进件、版本化授信提交、用信审批、额度调整、商城分期补件提交与加验重评统一改为受理即返回。
- risk Outbox 增加 Redis Stream 投递实现（基于既有 Redisson `RStream` 能力，可配置切换回 HTTP 实现），事件覆盖 `DECISION_FINAL`、`DECISION_ROUTE`、`DECISION_FAILED`、`SUPPLEMENT_REQUEST`、`STEP_UP_REQUEST`、`REVIEW_CALLBACK`。
- credit 新增 Redis Stream 消费者：消费组、确认、待处理消息认领、失败重试、死信流与本地事务幂等；按场景与 `requestId`/`decisionId` 回写授信、版本化授信、用信、额度调整、补件与加验状态。
- 保留并补强定时任务查询兜底：risk 新增异步决策恢复任务并保留 `riskOutboxPublishJob`；credit 保留 `creditRiskOutboxJob`、`creditRiskDecisionReconcileJob`，修正版本化请求号（`applyNo-V{n}`、加验重评号）查询口径并补充额度调整、补件与扫描时间窗口。不删除任何现有定时任务。
- 保留后管手动查询与恢复能力：risk 决策列表/详情/归档/回放、复审队列/详情/结论/补件/恢复结果、Outbox 列表/详情/重投；credit 进件/授信/用信详情风险摘要、审计风险证据、进件恢复、额度调整查询。只读查询接口保持同步；重评与恢复按钮改为异步受理后可按原业务键查询状态。
- 明确 Redis Stream 运行边界：流裁剪与积压监控、消费组初始水位、重复投递幂等、死信人工重放，以及 Redis 不作为事实源（数据库 Outbox 与定时查询兜底）。

**BREAKING**：`RemoteRiskService.evaluate` 与 `submitSupplement` 的返回语义由“等待执行完成返回最终结论”改为“幂等受理后立即返回决策编号与当前处理状态”，调用方必须通过事件回写或 `getDecision`/`getSupplement` 获取最终结果；`RemoteRiskDecisionVo.processStatus` 的 `PENDING/PROCESSING` 成为主链路正常返回状态。

## Capabilities

### New Capabilities

- `integration/event-stream`: 内部服务间可靠事件流能力，定义 Redis Stream 事件契约、Outbox 投递、消费组确认与待处理认领、重试/死信、幂等与可观测性要求。

### Modified Capabilities

- `risk/decision`: 决策受理与执行解耦、提交即返回处理状态、失败通知与恢复任务、同步只读查询保留及主链路场景覆盖。
- `risk/review`: 补件提交与人工重评异步受理、后管复审触发/恢复结果与查询入口保留、复审超时任务保留。
- `credit/intake`: 授信进件与版本化提交异步受理、事件回写与查询兜底、版本化请求号对账口径。
- `credit/loan`: 用信审批异步受理、事件与查询回写推进双状态机。
- `credit/grant`: 授信双状态机在异步决策下的处理中、技术失败可重试与最终结论语义。
- `credit/origination-operations`: 后管详情风险摘要/证据/恢复与额度调整入口保留，额度调整异步受理与查询恢复。
- `mall/installment-journey`: 补件提交异步受理、补件查单与旅程处理中恢复保留。

## Impact

- `folypay-api/folypay-api-risk`: `RemoteRiskService`、`RemoteRiskDecisionVo`、补件结果契约的异步受理语义与字段说明；保持既有字段兼容。
- `folypay-modules/folypay-risk`: 拆分为受理与执行两个阶段，新增执行工作线程与异步决策恢复任务；补件与重评服务异步化；新增 `DECISION_FAILED` Outbox 事件与 Redis Stream 投递实现；管理端详情摘要查询口径修正。
- `folypay-modules/folypay-credit`: 新增 Redis Stream 消费者与事件回写路由；进件、版本化授信、用信审批、额度调整、商城补件与加验重评改为受理即返回；对账任务与后管查询修复。
- 配置与运维：Redis Stream 名称、消费组、裁剪长度、重试与死信参数，`risk.outbox.channel` 通道选择；SnailJob 任务注册与容器内调度可达性；积压、待确认、死信和恢复任务指标告警。
- 不引入 MQ 新中间件，不新增数据库核心表约束，不改变 risk 策略执行、证据不可变与最终结论的业务语义。
