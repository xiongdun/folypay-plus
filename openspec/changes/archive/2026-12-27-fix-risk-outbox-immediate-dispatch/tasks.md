# Tasks

## 1. Risk Outbox 即时投递

- [x] 1.1 在 `RiskOutboxDispatchService` 增加事务提交后即时投递入口与单事件即时投递，复用现有抢占、发布成功和失败退避逻辑，异常不外抛
- [x] 1.2 在 `RiskDecisionEvidencePersistence` 的最终/路由/加验 Outbox 写入后触发即时投递
- [x] 1.3 在 `DecisionApplicationService` 的 `DECISION_FAILED` 事件写入后触发即时投递
- [x] 1.4 在 `RiskReviewTransactionService` 的补件指令、人工复审回调写入或恢复后触发即时投递

## 2. 回归测试

- [x] 2.1 在 `RiskOutboxDispatchServiceTest` 增加无事务即时投递、事务提交前不投递、提交后投递与异常保护测试
- [x] 2.2 更新风险证据持久化与失败事件测试，验证写入 Outbox 后调用即时投递入口

## 3. 验证与归档

- [x] 3.1 运行 `folypay-risk` 回归测试并确认通过
- [x] 3.2 运行 OpenSpec 严格校验并归档变更、同步主规格
